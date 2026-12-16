package co.tusome.cbe.ui.gamification

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.tusome.cbe.data.local.GamificationDao
import co.tusome.cbe.data.local.GamificationEntity
import co.tusome.cbe.data.remote.TusomeApiClient
import co.tusome.cbe.domain.model.BadgeCatalog
import co.tusome.cbe.platform.currentTimeMillis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

data class GamificationUiState(
    val totalPoints: Int = 0,
    val currentStreakDays: Int = 0,
    val earnedBadgeTitles: List<String> = emptyList()
)

class GamificationViewModel(
    private val apiClient: TusomeApiClient,
    private val dao: GamificationDao
) {
    private val scope = CoroutineScope(SupervisorJob())
    private val _state = MutableStateFlow(GamificationUiState())
    val state: StateFlow<GamificationUiState> = _state.asStateFlow()

    fun load(learnerProfileId: String) {
        scope.launch {
            try {
                val dto = apiClient.getGamificationState(learnerProfileId)
                dao.upsert(GamificationEntity(
                    dto.learnerProfileId, dto.totalPoints, dto.currentStreakDays,
                    maxOf(dto.currentStreakDays, dao.get(dto.learnerProfileId)?.longestStreakDays ?: 0),
                    dto.earnedBadgeIds.joinToString(","), currentTimeMillis()
                ))
                _state.value = GamificationUiState(
                    dto.totalPoints, dto.currentStreakDays,
                    dto.earnedBadgeIds.mapNotNull { id -> BadgeCatalog.definitions.find { it.badgeId == id }?.title }
                )
            } catch (e: Exception) {
                // Offline fallback to cache — points/streak are motivational display, not
                // safety-critical, so a stale cached number beats a blank/error state here.
                dao.get(learnerProfileId)?.let { cached ->
                    _state.value = GamificationUiState(
                        cached.totalPoints, cached.currentStreakDays,
                        cached.earnedBadgeIdsCsv.split(",").filter { it.isNotBlank() }
                            .mapNotNull { id -> BadgeCatalog.definitions.find { it.badgeId == id }?.title }
                    )
                }
            }
        }
    }
}

@Composable
fun GamificationBar(learnerProfileId: String) {
    val viewModel: GamificationViewModel = koinInject()
    val state by viewModel.state.collectAsState()
    LaunchedEffect(learnerProfileId) { viewModel.load(learnerProfileId) }

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("⭐ ${state.totalPoints} pts", style = MaterialTheme.typography.labelLarge)
        if (state.currentStreakDays > 0) {
            Text("🔥 ${state.currentStreakDays}-day streak", style = MaterialTheme.typography.labelLarge)
        }
    }
    if (state.earnedBadgeTitles.isNotEmpty()) {
        LazyRow(modifier = Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.earnedBadgeTitles) { title ->
                AssistChip(onClick = {}, label = { Text(title) })
            }
        }
    }
}
