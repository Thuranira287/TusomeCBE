package co.tusome.cbe.ui.gamification

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.tusome.cbe.domain.model.CareerGuidanceCatalog
import co.tusome.cbe.domain.model.PathwayCareerGuidance
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import org.koin.compose.koinInject

/**
 * Fetched from the same static content pipeline as curriculum units (contentBaseUrl +
 * "/career-guidance/career-paths.json") — reuses publish-content.yml rather than a
 * separate distribution mechanism. Career guidance doesn't go through the same formal
 * ingest.py human-approval gate as assessed curriculum content (it isn't graded
 * content), but changes still go through a normal PR review before merge to main.
 */
class CareerGuidanceService(private val contentBaseUrl: String, engine: HttpClientEngine) {
    private val client = HttpClient(engine) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true; isLenient = true }) }
    }

    suspend fun fetchCatalog(): CareerGuidanceCatalog =
        client.get("$contentBaseUrl/career-guidance/career-paths.json").body()
}

data class CareerGuidanceUiState(
    val catalog: CareerGuidanceCatalog? = null,
    val learnerPathway: String? = null,
    val learnerElectives: List<String> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
)

class CareerGuidanceViewModel(private val service: CareerGuidanceService) {
    private val scope = CoroutineScope(SupervisorJob())
    private val _state = MutableStateFlow(CareerGuidanceUiState())
    val state: StateFlow<CareerGuidanceUiState> = _state.asStateFlow()

    fun load(learnerPathway: String?, learnerElectives: List<String>) {
        _state.value = _state.value.copy(learnerPathway = learnerPathway, learnerElectives = learnerElectives)
        scope.launch {
            try {
                val catalog = service.fetchCatalog()
                _state.value = _state.value.copy(catalog = catalog, isLoading = false)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = "Couldn't load career guidance right now.")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CareerGuidanceScreen(learnerPathway: String?, learnerElectives: List<String> = emptyList()) {
    val viewModel: CareerGuidanceViewModel = koinInject()
    val state by viewModel.state.collectAsState()
    LaunchedEffect(learnerPathway, learnerElectives) { viewModel.load(learnerPathway, learnerElectives) }

    Scaffold(topBar = { TopAppBar(title = { Text("Career Paths") }) }) { padding ->
        if (state.isLoading) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp)) }

        val catalog = state.catalog ?: return@Scaffold
        val ordered = catalog.pathways.sortedByDescending { it.pathway == state.learnerPathway }

        Column(Modifier.padding(padding).fillMaxSize()) {
            Text(
                "Explore what different pathways can lead to — talk to a teacher or " +
                "career counsellor before making a final decision.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(16.dp)
            )
            LazyColumn(Modifier.padding(horizontal = 16.dp)) {
                items(ordered) { pathwayGuidance ->
                    PathwayCareerCard(
                        pathwayGuidance,
                        isLearnersPathway = pathwayGuidance.pathway == state.learnerPathway,
                        learnerElectives = state.learnerElectives
                    )
                }
            }
        }
    }
}

@Composable
private fun PathwayCareerCard(guidance: PathwayCareerGuidance, isLearnersPathway: Boolean, learnerElectives: List<String>) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        colors = if (isLearnersPathway) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                 else CardDefaults.cardColors()
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text(guidance.pathway.replace("_", " "), style = MaterialTheme.typography.titleMedium)
                if (isLearnersPathway) AssistChip(onClick = {}, label = { Text("Your pathway") })
            }
            Text(guidance.description, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            Text("Possible careers", style = MaterialTheme.typography.labelLarge)
            Text(guidance.exampleCareers.joinToString(", "))

            val relevantNotes = guidance.subjectCareerNotes.filter { it.subject in learnerElectives }
            if (relevantNotes.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("Based on your subjects", style = MaterialTheme.typography.labelLarge)
                relevantNotes.forEach { note ->
                    Text("${note.subject}: ${note.careers.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
