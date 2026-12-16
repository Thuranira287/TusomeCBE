package co.tusome.cbe.ui.practice

import co.tusome.cbe.data.remote.*
import co.tusome.cbe.domain.model.DifficultyBand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PracticeUiState(
    val unitId: String = "",
    val learnerProfileId: String = "",
    val questions: List<ExerciseQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val currentAnswerText: String = "",
    val lastFeedback: ExerciseAnswerResponse? = null,
    val isCheckingAnswer: Boolean = false,
    val isLoadingQuestions: Boolean = true,
    val correctCount: Int = 0,
    val error: String? = null
) {
    val currentQuestion get() = questions.getOrNull(currentIndex)
    val isComplete get() = questions.isNotEmpty() && currentIndex >= questions.size
}

/**
 * "Practice a topic right now" — deliberately distinct from Challenge Exam
 * (ExamTakingViewModel): this is single-subject, ungraded-for-rank, instant-feedback-
 * per-question, and can be started any time from the Tutor screen rather than being a
 * termly all-subject event. Both ultimately award gamification points for the same
 * underlying reasons (verifiable learning activity), but they serve different moments
 * in a learner's day.
 */
class PracticeViewModel(private val apiClient: TusomeApiClient) {
    private val scope = CoroutineScope(SupervisorJob())
    private val _state = MutableStateFlow(PracticeUiState())
    val state: StateFlow<PracticeUiState> = _state.asStateFlow()

    fun start(unitId: String, learnerProfileId: String, band: DifficultyBand = DifficultyBand.MEETING, count: Int = 5) {
        _state.value = PracticeUiState(unitId = unitId, learnerProfileId = learnerProfileId, isLoadingQuestions = true)
        scope.launch {
            try {
                val response = apiClient.generateExercise(ExerciseRequest(unitId, band.name, count))
                _state.value = _state.value.copy(questions = response.questions, isLoadingQuestions = false)
            } catch (e: Exception) {
                if (co.tusome.cbe.ui.subscription.PaywallSignal.handleIfPaymentRequired(e)) {
                    _state.value = _state.value.copy(isLoadingQuestions = false)
                } else {
                    _state.value = _state.value.copy(isLoadingQuestions = false, error = "Couldn't load practice questions — check your connection.")
                }
            }
        }
    }

    fun updateAnswer(text: String) {
        _state.value = _state.value.copy(currentAnswerText = text)
    }

    fun submitAnswer() {
        val s = _state.value
        val question = s.currentQuestion ?: return
        _state.value = s.copy(isCheckingAnswer = true)

        scope.launch {
            try {
                val feedback = apiClient.checkExerciseAnswer(
                    ExerciseAnswerRequest(s.unitId, question, s.currentAnswerText, s.learnerProfileId)
                )
                _state.value = _state.value.copy(
                    isCheckingAnswer = false,
                    lastFeedback = ExerciseAnswerResponse(feedback.correct, feedback.message),
                    correctCount = s.correctCount + if (feedback.correct) 1 else 0
                )
            } catch (e: Exception) {
                if (co.tusome.cbe.ui.subscription.PaywallSignal.handleIfPaymentRequired(e)) {
                    _state.value = s.copy(isCheckingAnswer = false)
                } else {
                    _state.value = s.copy(isCheckingAnswer = false, error = "Couldn't check that answer — try again.")
                }
            }
        }
    }

    /** Called after the learner has read the feedback and taps "Next question." */
    fun nextQuestion() {
        _state.value = _state.value.copy(
            currentIndex = _state.value.currentIndex + 1,
            currentAnswerText = "",
            lastFeedback = null
        )
    }
}
