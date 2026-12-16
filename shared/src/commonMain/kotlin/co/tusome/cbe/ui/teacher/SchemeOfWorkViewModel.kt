package co.tusome.cbe.ui.teacher

import co.tusome.cbe.data.local.CurriculumDao
import co.tusome.cbe.data.remote.GenerateSchemeRequest
import co.tusome.cbe.data.remote.TusomeApiClient
import co.tusome.cbe.domain.model.SchemeOfWork
import co.tusome.cbe.ui.subscription.PaywallSignal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SchemeOfWorkUiState(
    val availableGrades: List<String> = emptyList(),
    val availableSubjects: List<String> = emptyList(),
    val availableStrands: List<String> = emptyList(),
    val selectedGrade: String? = null,
    val selectedSubject: String? = null,
    val selectedStrand: String? = null, // null = every strand for this subject/grade
    val term: String = "",
    val weeks: Int = 13,
    val lessonsPerWeek: Int = 5, // per the requested default; teacher can adjust
    val generatedScheme: SchemeOfWork? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

/**
 * IMPORTANT: as of the payments pass, actual scheme GENERATION happens server-side
 * (apiClient.generateSchemeOfWork), gated by the teacher's subscription — see
 * Application.kt's /teacher/scheme/generate route doc comment for exactly why a
 * client-side-only generator couldn't be gated meaningfully at all (the curriculum
 * corpus is fully synced to the device for offline tutor access, so a modified
 * client could just skip any client-side check and generate anyway). The local
 * CurriculumDao is still used here, but ONLY for populating the grade/subject/strand
 * dropdowns — that's browsing metadata, not the gated content, and gating it too
 * would just be friction with no security benefit.
 */
class SchemeOfWorkViewModel(
    private val curriculumDao: CurriculumDao,
    private val apiClient: TusomeApiClient
) {
    private val scope = CoroutineScope(SupervisorJob())
    private val _state = MutableStateFlow(SchemeOfWorkUiState())
    val state: StateFlow<SchemeOfWorkUiState> = _state.asStateFlow()

    fun loadGrades() {
        scope.launch {
            val grades = curriculumDao.distinctGrades()
            _state.value = _state.value.copy(availableGrades = grades)
        }
    }

    fun selectGrade(grade: String) {
        _state.value = _state.value.copy(
            selectedGrade = grade, selectedSubject = null, selectedStrand = null,
            availableSubjects = emptyList(), availableStrands = emptyList(), generatedScheme = null
        )
        scope.launch {
            val subjects = curriculumDao.distinctSubjectsForGrade(grade)
            _state.value = _state.value.copy(availableSubjects = subjects)
        }
    }

    fun selectSubject(subject: String) {
        val grade = _state.value.selectedGrade ?: return
        _state.value = _state.value.copy(selectedSubject = subject, selectedStrand = null, generatedScheme = null)
        scope.launch {
            val strands = curriculumDao.distinctStrandsForSubject(grade, subject)
            _state.value = _state.value.copy(availableStrands = strands)
        }
    }

    fun selectStrand(strand: String?) { _state.value = _state.value.copy(selectedStrand = strand, generatedScheme = null) }
    fun setTerm(term: String) { _state.value = _state.value.copy(term = term) }
    fun setWeeks(weeks: Int) { _state.value = _state.value.copy(weeks = weeks.coerceAtLeast(1)) }
    fun setLessonsPerWeek(count: Int) { _state.value = _state.value.copy(lessonsPerWeek = count.coerceAtLeast(1)) }

    fun generate() {
        val s = _state.value
        val grade = s.selectedGrade ?: return
        val subject = s.selectedSubject ?: return
        _state.value = s.copy(isLoading = true, error = null)

        scope.launch {
            try {
                val scheme = apiClient.generateSchemeOfWork(
                    GenerateSchemeRequest(
                        grade = grade, subject = subject, strand = s.selectedStrand,
                        term = s.term, weeksRequested = s.weeks, lessonsPerWeek = s.lessonsPerWeek
                    )
                )
                _state.value = _state.value.copy(isLoading = false, generatedScheme = scheme)
            } catch (e: Exception) {
                if (PaywallSignal.handleIfPaymentRequired(e)) {
                    _state.value = _state.value.copy(isLoading = false)
                } else {
                    _state.value = _state.value.copy(isLoading = false, error = "Couldn't generate the scheme: ${e.message}")
                }
            }
        }
    }
}
