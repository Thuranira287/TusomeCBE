package co.tusome.cbe.ui.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.tusome.cbe.data.remote.TusomeApiClient
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * SCOPE NOTE: the guardian side has a real authenticated account (GuardianAuthScreen),
 * and the backend verifies the caller's session before creating or reading any link.
 * Consent from the LEARNER's side is now real too: this no longer creates an active
 * link directly — it sends a PENDING request that the learner must approve (see
 * GuardianRequestsScreen.kt, shown on the learner's own device) before this guardian
 * can see anything. onLinked fires once the REQUEST is sent, not once access is
 * granted — this screen's copy reflects that honestly rather than implying success.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuardianLinkScreen(guardianProfileId: String, onRequestSent: () -> Unit) {
    val apiClient: TusomeApiClient = koinInject()
    val coroutineScope = rememberCoroutineScope()
    var learnerIdInput by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    Scaffold(topBar = { TopAppBar(title = { Text("Add a Learner") }) }) { padding ->
        Column(Modifier.padding(padding).padding(16.dp).fillMaxSize()) {
            Text(
                "Ask your learner for their Profile ID (they can find it in their app settings). " +
                "They'll need to approve your request on their own device before you can see their progress.",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = learnerIdInput, onValueChange = { learnerIdInput = it },
                label = { Text("Learner Profile ID") }, modifier = Modifier.fillMaxWidth()
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
            Spacer(Modifier.height(16.dp))
            Button(
                enabled = learnerIdInput.isNotBlank() && !isSubmitting,
                onClick = {
                    isSubmitting = true
                    coroutineScope.launch {
                        try {
                            apiClient.linkLearner(guardianProfileId, learnerIdInput.trim())
                            onRequestSent()
                        } catch (e: Exception) {
                            error = "Couldn't find a learner with that ID — check it and try again."
                        } finally {
                            isSubmitting = false
                        }
                    }
                }
            ) { Text(if (isSubmitting) "Sending request..." else "Send Request") }
        }
    }
}
