package co.tusome.cbe.ui.exam

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.tusome.cbe.data.remote.ExamResult
import co.tusome.cbe.data.remote.Leaderboard
import co.tusome.cbe.data.remote.TusomeApiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

data class ExamResultUiState(
    val result: ExamResult? = null,
    val leaderboard: Leaderboard? = null,
    val reportUrl: String? = null,
    val isLoading: Boolean = true,
    val error: String? = null
)

class ExamResultViewModel(private val apiClient: TusomeApiClient) {
    private val scope = CoroutineScope(SupervisorJob())
    private val _state = MutableStateFlow(ExamResultUiState())
    val state: StateFlow<ExamResultUiState> = _state.asStateFlow()

    fun load(examId: String, grade: String, term: String, learnerProfileId: String? = null) {
        scope.launch {
            try {
                val result = apiClient.getResult(examId)
                val leaderboard = apiClient.getLeaderboard(grade, term, learnerProfileId)  // grade-scoped server-side — see LEADERBOARD_PRIVACY.md
                _state.value = _state.value.copy(result = result, leaderboard = leaderboard, isLoading = false)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = "Couldn't load your results.")
            }
        }
    }

    fun downloadReport(examId: String) {
        scope.launch {
            try {
                val response = apiClient.getReportDownloadUrl(examId)
                _state.value = _state.value.copy(reportUrl = response.url)
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = "Couldn't prepare the report right now.")
            }
        }
    }
}

@Composable
fun ExamResultScreen(examId: String, grade: String, term: String, onOpenReportUrl: (String) -> Unit, learnerProfileId: String? = null) {
    val viewModel: ExamResultViewModel = koinInject()
    val state by viewModel.state.collectAsState()
    LaunchedEffect(examId) { viewModel.load(examId, grade, term, learnerProfileId) }

    if (state.isLoading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp)) }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        state.result?.let { result ->
            Text("Overall: ${result.overallBand}", style = MaterialTheme.typography.headlineSmall)
            Text("${result.overallScorePercent}%", style = MaterialTheme.typography.bodyLarge)
            result.rankThisTerm?.let { rank -> Text("Rank in your grade this term: $rank of ${result.totalLearnersRanked}") }

            Spacer(Modifier.height(16.dp))
            Text("By subject", style = MaterialTheme.typography.titleMedium)
            LazyColumn(Modifier.weight(1f)) {
                items(result.subjectResults) { subj ->
                    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(subj.subject, style = MaterialTheme.typography.titleSmall)
                            Text("Content mastery: ${subj.contentMasteryBand}")
                            Text("Understanding: ${subj.understandingBand}")
                            Text("Expression: ${subj.expressionBand}")
                            Spacer(Modifier.height(4.dp))
                            Text(subj.feedback, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Button(
                enabled = result.reportAvailable,
                onClick = { if (state.reportUrl != null) onOpenReportUrl(state.reportUrl!!) else viewModel.downloadReport(examId) }
            ) { Text(if (state.reportUrl != null) "Open your report" else "Download report") }
        }

        Spacer(Modifier.height(20.dp))
        state.leaderboard?.let { board ->
            Text("Grade ${board.grade} leaderboard — ${board.term}", style = MaterialTheme.typography.titleMedium)
            LazyColumn {
                items(board.entries) { entry ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${entry.rank}. ${entry.displayHandle}${if (entry.isCurrentLearner) " (you)" else ""}")
                        Text("${entry.scorePercent}% — ${entry.band}")
                    }
                }
            }
        }
    }
}
