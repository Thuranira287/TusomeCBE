package co.tusome.cbe.ui.exam

import co.tusome.cbe.data.remote.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ExamTakingUiState(
    val exam: ChallengeExam? = null,
    val currentQuestionIndex: Int = 0,
    val currentAnswerText: String = "",
    val answeredQuestionIds: Set<String> = emptySet(),
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val finalResult: ExamResult? = null
) {
    val currentQuestion get() = exam?.questions?.getOrNull(currentQuestionIndex)
    val isLastQuestion get() = exam != null && currentQuestionIndex == exam.questions.lastIndex
    val progressFraction get() = exam?.let { (currentQuestionIndex.toFloat()) / it.questions.size } ?: 0f
}

class ExamTakingViewModel(private val apiClient: TusomeApiClient) {
    private val scope = CoroutineScope(SupervisorJob())
    private val _state = MutableStateFlow(ExamTakingUiState())
    val state: StateFlow<ExamTakingUiState> = _state.asStateFlow()

    fun start(learnerProfileId: String, grade: String, term: String) {
        _state.value = ExamTakingUiState(isLoading = true)
        scope.launch {
            try {
                val exam = apiClient.startChallengeExam(StartExamRequest(learnerProfileId, grade, term))
                _state.value = _state.value.copy(exam = exam, isLoading = false)
            } catch (e: Exception) {
                if (co.tusome.cbe.ui.subscription.PaywallSignal.handleIfPaymentRequired(e)) {
                    _state.value = _state.value.copy(isLoading = false)
                } else {
                    _state.value = _state.value.copy(isLoading = false, error = "Couldn't start the exam — check your connection.")
                }
            }
        }
    }

    fun updateCurrentAnswer(text: String) {
        _state.value = _state.value.copy(currentAnswerText = text)
    }

    /** Submits the current answer, then either advances or (on the last question) finalizes. */
    fun submitCurrentAndAdvance(onFinished: (ExamResult) -> Unit) {
        val s = _state.value
        val question = s.currentQuestion ?: return
        val exam = s.exam ?: return

        _state.value = s.copy(isSubmitting = true)
        scope.launch {
            try {
                apiClient.submitAnswer(exam.examId, SubmitAnswerRequest(question.questionId, s.currentAnswerText))
                val updatedAnswered = s.answeredQuestionIds + question.questionId

                if (s.isLastQuestion) {
                    val result = apiClient.finalizeExam(exam.examId)
                    _state.value = s.copy(isSubmitting = false, answeredQuestionIds = updatedAnswered, finalResult = result)
                    onFinished(result)
                } else {
                    _state.value = s.copy(
                        isSubmitting = false,
                        answeredQuestionIds = updatedAnswered,
                        currentQuestionIndex = s.currentQuestionIndex + 1,
                        currentAnswerText = ""
                    )
                }
            } catch (e: Exception) {
                if (co.tusome.cbe.ui.subscription.PaywallSignal.handleIfPaymentRequired(e)) {
                    _state.value = s.copy(isSubmitting = false)
                } else {
                    _state.value = s.copy(isSubmitting = false, error = "Couldn't submit that answer — try again.")
                }
            }
        }
    }
}
