package co.tusome.cbe.ui.teacher

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.tusome.cbe.data.remote.DiscussionMessage
import co.tusome.cbe.data.remote.TusomeApiClient
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * Requires the caller's session to have role == "TEACHER" — enforced server-side (see
 * Application.kt's /moderation routes), not by this screen. A teacher who isn't
 * logged in (no real auth UI exists yet — see PRE_PUBLISH_CHECKLIST.md) will get a 403
 * from the backend and see the error state below, which is the correct behavior even
 * though the login screen itself isn't built yet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModerationQueueScreen(grade: String) {
    val apiClient: TusomeApiClient = koinInject()
    val coroutineScope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<List<DiscussionMessage>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun reload() {
        isLoading = true
        coroutineScope.launch {
            try {
                pending = apiClient.listPendingMessages(grade)
                error = null
            } catch (e: Exception) {
                error = "Couldn't load the moderation queue — are you signed in as a teacher?"
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(grade) { reload() }

    Scaffold(topBar = { TopAppBar(title = { Text("Moderation Queue — Grade $grade") }) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp)) }
            if (isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                return@Scaffold
            }
            if (pending.isEmpty() && error == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Nothing pending review.") }
                return@Scaffold
            }
            LazyColumn(Modifier.padding(horizontal = 12.dp)) {
                items(pending, key = { it.messageId }) { msg ->
                    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(msg.authorHandle, style = MaterialTheme.typography.labelMedium)
                            Text(msg.text)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    coroutineScope.launch {
                                        runCatching { apiClient.approveMessage(msg.messageId) }
                                        reload()
                                    }
                                }) { Text("Approve") }
                                OutlinedButton(onClick = {
                                    coroutineScope.launch {
                                        runCatching { apiClient.rejectMessage(msg.messageId) }
                                        reload()
                                    }
                                }) { Text("Reject") }
                            }
                        }
                    }
                }
            }
        }
    }
}
