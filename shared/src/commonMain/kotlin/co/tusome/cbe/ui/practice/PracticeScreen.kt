package co.tusome.cbe.ui.practice

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeScreen(unitId: String, learnerProfileId: String, onDone: (correctCount: Int, total: Int) -> Unit) {
    val viewModel: PracticeViewModel = koinInject()
    val state by viewModel.state.collectAsState()

    LaunchedEffect(unitId) { viewModel.start(unitId, learnerProfileId) }

    LaunchedEffect(state.isComplete) {
        if (state.isComplete) onDone(state.correctCount, state.questions.size)
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Practice") }) }) { padding ->
        if (state.isLoadingQuestions) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        state.error?.let {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(it, color = MaterialTheme.colorScheme.error)
            }
            return@Scaffold
        }
        val question = state.currentQuestion ?: return@Scaffold

        Column(Modifier.padding(padding).padding(16.dp).fillMaxSize()) {
            LinearProgressIndicator(
                progress = { state.currentIndex.toFloat() / state.questions.size },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Text("Question ${state.currentIndex + 1} of ${state.questions.size}", style = MaterialTheme.typography.labelLarge)
            Text("Correct so far: ${state.correctCount}", style = MaterialTheme.typography.labelSmall)

            Spacer(Modifier.height(16.dp))
            Text(question.prompt, style = MaterialTheme.typography.titleMedium)

            Spacer(Modifier.height(16.dp))
            val feedback = state.lastFeedback
            if (feedback == null) {
                OutlinedTextField(
                    value = state.currentAnswerText, onValueChange = viewModel::updateAnswer,
                    modifier = Modifier.fillMaxWidth(), placeholder = { Text("Type your answer...") }
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    enabled = !state.isCheckingAnswer && state.currentAnswerText.isNotBlank(),
                    onClick = { viewModel.submitAnswer() },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (state.isCheckingAnswer) "Checking..." else "Check answer") }
            } else {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (feedback.correct) MaterialTheme.colorScheme.primaryContainer
                                         else MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(if (feedback.correct) "Correct!" else "Not quite", style = MaterialTheme.typography.titleSmall)
                        Text(feedback.message, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(onClick = { viewModel.nextQuestion() }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (state.currentIndex + 1 < state.questions.size) "Next question" else "Finish")
                }
            }
        }
    }
}
