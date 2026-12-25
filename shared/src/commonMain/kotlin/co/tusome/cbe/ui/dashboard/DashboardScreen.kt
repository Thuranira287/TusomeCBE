package co.tusome.cbe.ui.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.tusome.cbe.data.remote.DashboardSummary
import co.tusome.cbe.data.remote.LinkedLearnerSummary
import co.tusome.cbe.data.remote.TusomeApiClient
import io.ktor.client.plugins.ClientRequestException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * SCOPE NOTE: this screen assumes the caller is already an authenticated parent/teacher
 * with learners linked to their account. Access control for "which learners can this
 * account see" is enforced server-side by getLinkedLearners/getDashboardSummary, never
 * assumed client-side. As of the payments pass: a linked learner whose OWN
 * subscription has lapsed locks the guardian out of THAT learner's dashboard
 * specifically (server returns 402) — this is a confirmed, intentional design (see
 * docs/PAYMENTS.md's guardian model), not a bug. `lockedLearnerProfileId` tracks which
 * one so the UI can offer "pay for this learner" rather than a bare error.
 */
data class DashboardUiState(
    val linkedLearners: List<LinkedLearnerSummary> = emptyList(),
    val selectedLearnerId: String? = null,
    val summary: DashboardSummary? = null,
    val lockedLearnerProfileId: String? = null,
    val isLoading: Boolean = true,
    val error: String? = null
)

class DashboardViewModel(private val apiClient: TusomeApiClient) {
    private val scope = CoroutineScope(SupervisorJob())
    private val _state = MutableStateFlow(DashboardUiState())
    val state: StateFlow<DashboardUiState> = _state.asStateFlow()

    fun load(guardianProfileId: String) {
        scope.launch {
            try {
                val learners = apiClient.getLinkedLearners(guardianProfileId)
                _state.value = _state.value.copy(linkedLearners = learners, isLoading = false)
                learners.firstOrNull()?.let { selectLearner(it.learnerProfileId) }
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = "Couldn't load your learners.")
            }
        }
    }

    fun selectLearner(learnerProfileId: String) {
        _state.value = _state.value.copy(selectedLearnerId = learnerProfileId, summary = null, lockedLearnerProfileId = null, error = null)
        scope.launch {
            try {
                val summary = apiClient.getDashboardSummary(learnerProfileId)
                _state.value = _state.value.copy(summary = summary)
            } catch (e: Exception) {
                val status = (e as? ClientRequestException)?.response?.status
                if (status?.value == 402) {
                    _state.value = _state.value.copy(lockedLearnerProfileId = learnerProfileId)
                } else {
                    _state.value = _state.value.copy(error = "Couldn't load progress for this learner.")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(guardianProfileId: String, onPayForLearner: (learnerProfileId: String) -> Unit = {}) {
    val viewModel: DashboardViewModel = koinInject()
    val state by viewModel.state.collectAsState()
    LaunchedEffect(guardianProfileId) { viewModel.load(guardianProfileId) }

    Scaffold(topBar = { TopAppBar(title = { Text("Progress Dashboard") }) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(8.dp)) }

            if (state.isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                return@Scaffold
            }

            if (state.linkedLearners.size > 1) {
                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.linkedLearners.forEach { learner ->
                        FilterChip(
                            selected = learner.learnerProfileId == state.selectedLearnerId,
                            onClick = { viewModel.selectLearner(learner.learnerProfileId) },
                            label = { Text(learner.displayHandle) }
                        )
                    }
                }
            }

            state.lockedLearnerProfileId?.let { learnerId ->
                Card(
                    modifier = Modifier.padding(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("This learner's subscription has ended", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Their dashboard is locked until it's renewed.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { onPayForLearner(learnerId) }) { Text("Pay for this learner") }
                    }
                }
                return@Scaffold
            }

            state.summary?.let { summary ->
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "Grade ${summary.grade} — ${summary.overallProgressBand}",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        "${summary.completedLessonsCount} approved curriculum lessons completed",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(16.dp))
                    Text("By subject", style = MaterialTheme.typography.titleMedium)
                    LazyColumn(Modifier.heightIn(max = 240.dp)) {
                        items(summary.subjectBreakdown) { subj ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(subj.subject)
                                Text("${subj.band} · ${subj.exercisesCompleted} exercises")
                            }
                        }
                    }

                    if (summary.recommendedFocusAreas.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        Text("Recommended focus areas", style = MaterialTheme.typography.titleMedium)
                        summary.recommendedFocusAreas.forEach { area -> Text("• $area") }
                    }

                    if (summary.recentExamResults.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        Text("Recent exam results", style = MaterialTheme.typography.titleMedium)
                        summary.recentExamResults.forEach { r ->
                            Text("${r.term}: ${r.overallScorePercent}% (${r.overallBand})")
                        }
                    }
                }
            }
        }
    }
}
