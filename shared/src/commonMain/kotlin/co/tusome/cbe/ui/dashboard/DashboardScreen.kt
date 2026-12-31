package co.tusome.cbe.ui.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.tusome.cbe.data.remote.DashboardSummary
import co.tusome.cbe.data.remote.LinkedLearnerSummary
import co.tusome.cbe.data.remote.TusomeApiClient
import co.tusome.cbe.ui.components.TusomeCard
import co.tusome.cbe.ui.components.TusomeSectionHeader
import co.tusome.cbe.ui.components.TusomeStatusPill
import co.tusome.cbe.ui.theme.TusomePalette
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text("Progress dashboard", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "A clear view of learning progress",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        if (state.isLoading) {
            Box(
                Modifier.padding(padding).fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator()
                    Text("Loading learner progress…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        "Track every step forward.",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        "Review completed lessons, subject progress and suggested focus areas.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (state.linkedLearners.size > 1) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        TusomeSectionHeader("Linked learners")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.linkedLearners.forEach { learner ->
                                FilterChip(
                                    selected = learner.learnerProfileId == state.selectedLearnerId,
                                    onClick = { viewModel.selectLearner(learner.learnerProfileId) },
                                    label = { Text(learner.displayHandle) }
                                )
                            }
                        }
                    }
                }
            }

            state.error?.let { message ->
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            message,
                            modifier = Modifier.padding(14.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            state.lockedLearnerProfileId?.let { learnerId ->
                item {
                    TusomeCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.25f)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(10.dp))
                        Text("This learner's subscription has ended", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Their dashboard is locked until it is renewed.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { onPayForLearner(learnerId) }) { Text("Pay for this learner") }
                    }
                }
            }

            state.summary?.let { summary ->
                item { ProgressOverviewCard(summary) }

                item { TusomeSectionHeader("Progress by subject") }
                items(summary.subjectBreakdown) { subject ->
                    TusomeCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(subject.subject, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${subject.exercisesCompleted} exercises completed",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TusomeStatusPill(
                                label = subject.band,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (summary.recommendedFocusAreas.isNotEmpty()) {
                    item { TusomeSectionHeader("Recommended focus areas") }
                    items(summary.recommendedFocusAreas) { area ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.TrendingUp, contentDescription = null, tint = TusomePalette.Teal)
                            Text(area, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                if (summary.recentExamResults.isNotEmpty()) {
                    item { TusomeSectionHeader("Recent exam results") }
                    items(summary.recentExamResults) { result ->
                        TusomeCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(result.term, style = MaterialTheme.typography.titleSmall)
                                    Text(result.overallBand, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    "${result.overallScorePercent}%",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressOverviewCard(summary: DashboardSummary) {
    TusomeCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.58f),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    ) {
        TusomeStatusPill(
            label = "LEARNING OVERVIEW",
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
            contentColor = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "Grade ${summary.grade}",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            summary.overallProgressBand,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Default.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column {
                Text(
                    summary.completedLessonsCount.toString(),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "Approved curriculum lessons completed",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
