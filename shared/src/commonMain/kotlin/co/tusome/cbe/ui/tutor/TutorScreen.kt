package co.tusome.cbe.ui.tutor

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.tusome.cbe.data.remote.TusomeApiClient
import co.tusome.cbe.data.remote.TutorTurnRequest
import co.tusome.cbe.domain.model.DifficultyBand
import co.tusome.cbe.platform.TextToSpeech
import co.tusome.cbe.platform.pickImageBase64
import co.tusome.cbe.ui.gamification.GamificationBar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

data class ChatMessage(val text: String, val fromLearner: Boolean, val hasImage: Boolean = false)

data class TutorUiState(
    val learnerProfileId: String = "",
    val unitId: String = "g4-math-1.6-fractions",
    val grade: String = "4",
    val language: String = "en",
    val messages: List<ChatMessage> = emptyList(),
    val isSending: Boolean = false,
    val errorMessage: String? = null,
    val band: DifficultyBand = DifficultyBand.MEETING,
    val attachedImageBase64: String? = null
)

class TutorViewModel(private val apiClient: TusomeApiClient) {
    private val scope = CoroutineScope(SupervisorJob())
    private val _uiState = MutableStateFlow(TutorUiState())
    val uiState: StateFlow<TutorUiState> = _uiState.asStateFlow()

    fun configure(learnerProfileId: String, grade: String, language: String) {
        _uiState.value = _uiState.value.copy(learnerProfileId = learnerProfileId, grade = grade, language = language)
    }

    fun attachImage(base64: String?) {
        _uiState.value = _uiState.value.copy(attachedImageBase64 = base64)
    }

    fun sendMessage(text: String) {
        val state = _uiState.value
        if (text.isBlank() && state.attachedImageBase64 == null) return
        val updatedMessages = state.messages + ChatMessage(text, fromLearner = true, hasImage = state.attachedImageBase64 != null)
        _uiState.value = state.copy(messages = updatedMessages, isSending = true, errorMessage = null, attachedImageBase64 = null)

        scope.launch {
            try {
                val response = apiClient.sendTutorTurn(
                    TutorTurnRequest(
                        unitId = state.unitId, learnerGrade = state.grade, language = state.language,
                        learnerMessage = text.ifBlank { "I've attached a photo — can you help with this?" },
                        recentTurns = updatedMessages.map { it.text }.takeLast(6),
                        difficultyBand = state.band.name,
                        attachedImageBase64 = state.attachedImageBase64
                    )
                )
                val replyText = if (response.flaggedForReview) response.reply else response.reply
                _uiState.value = _uiState.value.copy(
                    messages = _uiState.value.messages + ChatMessage(replyText, fromLearner = false),
                    isSending = false
                )
            } catch (e: Exception) {
                if (co.tusome.cbe.ui.subscription.PaywallSignal.handleIfPaymentRequired(e)) {
                    _uiState.value = _uiState.value.copy(isSending = false)
                } else {
                    _uiState.value = _uiState.value.copy(isSending = false, errorMessage = "Couldn't reach the tutor — check your connection and try again.")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TutorScreen(learnerProfileId: String, grade: String, language: String, onPracticeThisTopic: (unitId: String) -> Unit = {}) {
    val viewModel: TutorViewModel = koinInject()
    val tts = remember { TextToSpeech() }
    val state by viewModel.uiState.collectAsState()
    var input by remember { mutableStateOf("") }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(learnerProfileId) { viewModel.configure(learnerProfileId, grade, language) }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Tusome Tutor") },
                    actions = {
                        TextButton(onClick = { onPracticeThisTopic(state.unitId) }) { Text("Practice this topic") }
                    }
                )
                GamificationBar(learnerProfileId)
            }
        },
        bottomBar = {
            Column {
                state.attachedImageBase64?.let {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        AssistChip(onClick = { viewModel.attachImage(null) }, label = { Text("Photo attached — tap to remove") })
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        coroutineScope.launch {
                            val base64 = pickImageBase64() // null on iOS today, or if the learner cancels — see ImagePicker.kt
                            if (base64 != null) viewModel.attachImage(base64)
                        }
                    }) { Text("📷") }
                    OutlinedTextField(
                        value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f),
                        placeholder = { Text(if (language == "sw") "Uliza chochote..." else "Ask me anything...") },
                        shape = RoundedCornerShape(24.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(enabled = !state.isSending, onClick = { viewModel.sendMessage(input); input = "" }) { Text("Send") }
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            state.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(8.dp)) }
            LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.messages) { msg -> ChatBubble(msg, tts, language) }
                if (state.isSending) item { Text("Tutor is thinking…", modifier = Modifier.padding(8.dp)) }
            }
        }
    }
}

@Composable
private fun ChatBubble(msg: ChatMessage, tts: TextToSpeech, language: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = if (msg.fromLearner) Arrangement.End else Arrangement.Start) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (msg.fromLearner) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.padding(12.dp)) {
                    if (msg.hasImage) Text("📷 [photo attached]", style = MaterialTheme.typography.labelSmall)
                    Text(msg.text)
                }
                if (!msg.fromLearner && tts.isAvailable()) {
                    IconButton(onClick = { tts.speak(msg.text, language) }) {
                        Text("🔊") // literal glyph avoids pulling in the full material-icons-extended set for one icon
                    }
                }
            }
        }
    }
}
