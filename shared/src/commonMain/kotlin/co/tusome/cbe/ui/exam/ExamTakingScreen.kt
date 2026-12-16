package co.tusome.cbe.ui.exam

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamTakingScreen(
    learnerProfileId: String,
    grade: String,
    term: String,
    onFinished: (examId: String) -> Unit
) {
    val viewModel: ExamTakingViewModel = koinInject()
    val state by viewModel.state.collectAsState()

    LaunchedEffect(learnerProfileId, grade, term) { viewModel.start(learnerProfileId, grade, term) }

    if (state.isLoading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    state.error?.let {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(it, color = MaterialTheme.colorScheme.error)
        }
        return
    }

    val question = state.currentQuestion ?: return
    val exam = state.exam ?: return

    Scaffold(topBar = {
        Column {
            TopAppBar(title = { Text("Challenge Exam — Grade $grade") })
            LinearProgressIndicator(progress = { state.progressFraction }, modifier = Modifier.fillMaxWidth())
        }
    }) { padding ->
        Column(Modifier.padding(padding).padding(16.dp).fillMaxSize()) {
            Text(
                "Question ${state.currentQuestionIndex + 1} of ${exam.questions.size} — ${question.subject}",
                style = MaterialTheme.typography.labelLarge
            )
            Spacer(Modifier.height(8.dp))
            Text(question.prompt, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = state.currentAnswerText,
                onValueChange = viewModel::updateCurrentAnswer,
                modifier = Modifier.fillMaxWidth().weight(1f),
                placeholder = { Text("Write your answer — explain your thinking, not just the final answer.") }
            )
            Spacer(Modifier.height(16.dp))
            Button(
                enabled = !state.isSubmitting && state.currentAnswerText.isNotBlank(),
                onClick = {
                    viewModel.submitCurrentAndAdvance { result -> onFinished(result.examId) }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    when {
                        state.isSubmitting -> "Submitting..."
                        state.isLastQuestion -> "Finish exam"
                        else -> "Next question"
                    }
                )
            }
        }
    }
}
