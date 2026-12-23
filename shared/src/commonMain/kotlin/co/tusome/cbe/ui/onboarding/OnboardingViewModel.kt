package co.tusome.cbe.ui.onboarding

import co.tusome.cbe.data.local.LearnerPathwaySelectionEntity
import co.tusome.cbe.data.local.PathwaySelectionDao
import co.tusome.cbe.data.remote.CreateProfileRequest
import co.tusome.cbe.data.remote.SelectPathwayRequest
import co.tusome.cbe.data.remote.TusomeApiClient
import co.tusome.cbe.domain.model.SeniorSchoolCurriculum
import co.tusome.cbe.domain.model.SeniorSchoolPathway
import co.tusome.cbe.platform.currentTimeMillis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class OnboardingUiState(
    val step: OnboardingStep = OnboardingStep.CHOOSE_HANDLE,
    val displayHandle: String = "",
    val grade: String = "",
    val language: String = "en",
    val selectedPathway: SeniorSchoolPathway? = null,
    val selectedElectives: List<String> = emptyList(), // subject IDs
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val completedProfileId: String? = null,
    val createdProfileId: String? = null
)

enum class OnboardingStep { CHOOSE_HANDLE, CHOOSE_GRADE, CHOOSE_PATHWAY, CONFIRM }

class OnboardingViewModel(
    private val apiClient: TusomeApiClient,
    private val pathwaySelectionDao: PathwaySelectionDao,
    private val sessionStorage: co.tusome.cbe.platform.SecureSessionStorage
) {
    private val scope = CoroutineScope(SupervisorJob())
    private val _state = MutableStateFlow(OnboardingUiState())
    val state: StateFlow<OnboardingUiState> = _state.asStateFlow()

    fun loadExistingProfile() {
        if (apiClient.sessionToken.isNullOrBlank()) return
        scope.launch {
            try {
                val account = apiClient.getMe()
                if (account.role != "LEARNER") return@launch
                val profileId = account.learnerProfileId ?: return@launch
                val handle = account.displayHandle.ifBlank { "Learner" }
                val grade = account.grade
                if (grade.isNullOrBlank()) {
                    _state.value = _state.value.copy(displayHandle = handle)
                    return@launch
                }

                val pathway = account.pathway?.let {
                    runCatching { SeniorSchoolPathway.valueOf(it) }.getOrNull()
                }
                val savedSelection = pathwaySelectionDao.get(profileId)
                val electives = savedSelection?.electiveSubjectsCsv
                    ?.split(",")
                    ?.map(String::trim)
                    ?.filter(String::isNotBlank)
                    .orEmpty()
                val language = account.language.takeIf { it in setOf("en", "sw") } ?: "en"

                sessionStorage.save(co.tusome.cbe.platform.SessionCodec.encode(
                    co.tusome.cbe.platform.SessionPayload(
                        sessionToken = apiClient.sessionToken.orEmpty(),
                        learnerProfileId = profileId,
                        grade = grade,
                        language = language,
                        pathway = pathway?.name,
                        electives = electives,
                        displayHandle = handle
                    )
                ))

                val requiresPathwaySelection = SeniorSchoolCurriculum.isSeniorSchool(grade) && pathway == null
                _state.value = OnboardingUiState(
                    step = if (requiresPathwaySelection) OnboardingStep.CHOOSE_PATHWAY else OnboardingStep.CONFIRM,
                    displayHandle = handle,
                    grade = grade,
                    language = language,
                    selectedPathway = pathway,
                    selectedElectives = electives,
                    createdProfileId = profileId.takeIf { requiresPathwaySelection },
                    completedProfileId = profileId.takeUnless { requiresPathwaySelection }
                )
            } catch (_: Exception) {
                _state.value = _state.value.copy(
                    error = "We couldn't verify your learner account. Check your connection and try again."
                )
            }
        }
    }

    fun setHandle(handle: String) { _state.value = _state.value.copy(displayHandle = handle) }

    fun setGrade(grade: String) {
        val nextStep = if (SeniorSchoolCurriculum.isSeniorSchool(grade)) OnboardingStep.CHOOSE_PATHWAY else OnboardingStep.CONFIRM
        _state.value = _state.value.copy(grade = grade, step = nextStep)
    }

    fun setLanguage(lang: String) { _state.value = _state.value.copy(language = lang) }

    fun choosePathway(pathway: SeniorSchoolPathway, electives: List<String>) {
        _state.value = _state.value.copy(
            selectedPathway = pathway, selectedElectives = electives, step = OnboardingStep.CONFIRM
        )
    }

    fun submit() {
        val s = _state.value
        if (s.completedProfileId != null) return
        _state.value = s.copy(isSubmitting = true, error = null)
        scope.launch {
            try {
                val profileId = s.createdProfileId ?: run {
                    require(s.displayHandle.isNotBlank()) { "Enter your full name to continue" }
                    require(apiClient.sessionToken != null) { "Sign in is required before learner setup" }
                    val account = apiClient.getMe()
                    require(account.role == "LEARNER" && !account.learnerProfileId.isNullOrBlank()) {
                        "A registered learner account is required"
                    }
                    val id = account.learnerProfileId!!
                    apiClient.completeLearnerProfile(
                        CreateProfileRequest(displayHandle = s.displayHandle.trim(), grade = s.grade, language = s.language)
                    )
                    _state.value = _state.value.copy(createdProfileId = id)
                    id
                }

                sessionStorage.save(co.tusome.cbe.platform.SessionCodec.encode(
                    co.tusome.cbe.platform.SessionPayload(
                        sessionToken = apiClient.sessionToken ?: "", learnerProfileId = profileId,
                        grade = s.grade, language = s.language,
                        pathway = s.selectedPathway?.name, electives = s.selectedElectives,
                        displayHandle = s.displayHandle.ifBlank { "Learner" }
                    )
                ))

                s.selectedPathway?.let { pathway ->
                    apiClient.selectPathway(
                        profileId,
                        SelectPathwayRequest(pathway.name, s.selectedElectives)
                    )
                    pathwaySelectionDao.upsert(
                        LearnerPathwaySelectionEntity(
                            learnerProfileId = profileId,
                            pathway = pathway.name,
                            electiveSubjectsCsv = s.selectedElectives.joinToString(","),
                            lockedAt = currentTimeMillis()
                        )
                    )
                }
                _state.value = s.copy(isSubmitting = false, completedProfileId = profileId)
            } catch (e: Exception) {
                val msg = e.message ?: "Unknown network error"
                val errorDetails = if (msg.contains("CLEARTEXT") || msg.contains("refused") || msg.contains("failed to connect")) {
                    "Unable to reach backend server. Please check that your backend is running and network security config permits cleartext for your dev IP."
                } else {
                    "Couldn't finish setup — check your connection and try again ($msg)."
                }
                _state.value = s.copy(isSubmitting = false, error = errorDetails)
            }
        }
    }
}
