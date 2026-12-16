package co.tusome.cbe.ui.discussion

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.tusome.cbe.data.remote.DiscussionMessage
import co.tusome.cbe.data.remote.PostMessageRequest
import co.tusome.cbe.data.remote.ReportRequest
import co.tusome.cbe.data.remote.TusomeApiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

data class ThreadUiState(
    val threadId: String = "",
    val grade: String = "",
    // Only "approved" messages are ever loaded here — see TusomeApiClient's safety contract.
    val messages: List<DiscussionMessage> = emptyList(),
    val isPosting: Boolean = false,
    val error: String? = null
)

class ThreadViewModel(private val apiClient: TusomeApiClient) {
    private val scope = CoroutineScope(SupervisorJob())
    private val _state = MutableStateFlow(ThreadUiState())
    val state: StateFlow<ThreadUiState> = _state.asStateFlow()

    fun load(threadId: String, grade: String) {
        _state.value = _state.value.copy(threadId = threadId, grade = grade)
        scope.launch {
            try {
                val msgs = apiClient.listMessages(threadId)
                _state.value = _state.value.copy(messages = msgs.filter { it.moderationStatus == "approved" })
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = "Couldn't load the discussion.")
            }
        }
    }

    fun post(text: String) {
        if (text.isBlank()) return
        _state.value = _state.value.copy(isPosting = true)
        scope.launch {
            try {
                apiClient.postMessage(_state.value.threadId, PostMessageRequest(text))
                // Newly posted message is "pending" — do NOT append it yet; show a toast instead.
                _state.value = _state.value.copy(isPosting = false)
            } catch (e: Exception) {
                if (co.tusome.cbe.ui.subscription.PaywallSignal.handleIfPaymentRequired(e)) {
                    _state.value = _state.value.copy(isPosting = false)
                } else {
                    _state.value = _state.value.copy(isPosting = false, error = "Couldn't post — try again.")
                }
            }
        }
    }

    fun report(messageId: String, reason: String) {
        scope.launch { runCatching { apiClient.reportMessage(messageId, ReportRequest(reason)) } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadScreen(threadId: String, grade: String) {
    val viewModel: ThreadViewModel = koinInject()
    val state by viewModel.state.collectAsState()
    var input by remember { mutableStateOf("") }

    LaunchedEffect(threadId) { viewModel.load(threadId, grade) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Grade $grade Discussion") }) },
        bottomBar = {
            Row(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                OutlinedTextField(
                    value = input, onValueChange = { input = it },
                    modifier = Modifier.weight(1f), placeholder = { Text("Share your idea...") }
                )
                Spacer(Modifier.width(8.dp))
                Button(enabled = !state.isPosting, onClick = { viewModel.post(input); input = "" }) { Text("Post") }
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Text(
                "Posts are checked before others can see them, to keep this space friendly and safe.",
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp)
            )
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(8.dp)) }
            LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                items(state.messages) { msg ->
                    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(msg.authorHandle, style = MaterialTheme.typography.labelMedium)
                                Text(msg.text)
                            }
                            TextButton(onClick = { viewModel.report(msg.messageId, "inappropriate") }) { Text("Report") }
                        }
                    }
                }
            }
        }
    }
}
