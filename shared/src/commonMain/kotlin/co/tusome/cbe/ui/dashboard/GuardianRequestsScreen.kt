package co.tusome.cbe.ui.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.tusome.cbe.data.remote.GuardianRequestSummary
import co.tusome.cbe.data.remote.TusomeApiClient
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * The actual consent step: a learner sees any pending guardian link requests and
 * decides whether to approve or deny each one. Nothing grants a guardian dashboard
 * access without the learner acting here — see Application.kt's dashboard route,
 * which checks GuardianLink.status == APPROVED, never just "a link record exists."
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuardianRequestsScreen(learnerProfileId: String) {
    val apiClient: TusomeApiClient = koinInject()
    val coroutineScope = rememberCoroutineScope()
    var requests by remember { mutableStateOf<List<GuardianRequestSummary>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun reload() {
        isLoading = true
        coroutineScope.launch {
            try {
                requests = apiClient.listPendingGuardianRequests(learnerProfileId)
                error = null
            } catch (e: Exception) {
                error = "Couldn't load requests right now."
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(learnerProfileId) { reload() }

    Scaffold(topBar = { TopAppBar(title = { Text("Parent/Guardian Requests") }) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp)) }
            if (isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                return@Scaffold
            }
            if (requests.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No pending requests. If a parent or guardian wants to see your progress, " +
                         "they'll need your Profile ID, and a request will show up here.")
                }
                return@Scaffold
            }
            LazyColumn(Modifier.padding(horizontal = 12.dp)) {
                items(requests, key = { it.guardianProfileId }) { request ->
                    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(
                                "Someone wants to see your progress and results.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                "Only approve this if you know who it is — a parent, guardian, or someone " +
                                "you trust. You can always ask a teacher if you're not sure.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    coroutineScope.launch {
                                        runCatching { apiClient.respondToGuardianRequest(learnerProfileId, request.guardianProfileId, approve = true) }
                                        reload()
                                    }
                                }) { Text("Approve") }
                                OutlinedButton(onClick = {
                                    coroutineScope.launch {
                                        runCatching { apiClient.respondToGuardianRequest(learnerProfileId, request.guardianProfileId, approve = false) }
                                        reload()
                                    }
                                }) { Text("Deny") }
                            }
                        }
                    }
                }
            }
        }
    }
}
