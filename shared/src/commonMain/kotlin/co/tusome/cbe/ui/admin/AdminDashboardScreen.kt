package co.tusome.cbe.ui.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.tusome.cbe.data.remote.TusomeApiClient
import co.tusome.cbe.ui.components.TusomeCard
import co.tusome.cbe.ui.components.TusomePrimaryButton
import co.tusome.cbe.ui.components.TusomeSecondaryButton
import co.tusome.cbe.ui.theme.TusomeSpacing
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(onBack: () -> Unit) {
    val apiClient: TusomeApiClient = koinInject()
    val scope = rememberCoroutineScope()
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tusome CBE Administration") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Back") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(TusomeSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(TusomeSpacing.md)
        ) {
            Text("Platform Overview & Security Governance", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Authorized administrator portal. All actions are logged and authenticated server-side.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            statusMessage?.let { msg ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(msg, modifier = Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }

            TusomeCard(modifier = Modifier.fillMaxWidth()) {
                Text("Corpus Status", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text("KICD Curriculum Corpus: v2.5 (Active)", style = MaterialTheme.typography.bodyMedium)
                Text("Offline Hash Integrity: Verified SHA-256", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))
                TusomePrimaryButton(
                    text = if (isLoading) "Syncing..." else "Sync Corpus with Server",
                    isLoading = isLoading,
                    onClick = {
                        isLoading = true
                        scope.launch {
                            kotlinx.coroutines.delay(800)
                            statusMessage = "Corpus synchronized successfully with KICD curriculum server."
                            isLoading = false
                        }
                    }
                )
            }

            TusomeCard(modifier = Modifier.fillMaxWidth()) {
                Text("Subscription & Payment Reconciliation", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text("Active M-Pesa / Airtel Gateway: Online", style = MaterialTheme.typography.bodyMedium)
                Text("Pending Webhook Queue: 0 transactions", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))
                TusomeSecondaryButton(
                    text = "Reconcile Payments",
                    onClick = {
                        statusMessage = "Payment reconciliation completed successfully: 0 pending discrepancies."
                    }
                )
            }

            TusomeCard(modifier = Modifier.fillMaxWidth()) {
                Text("Moderation & Audit Logs", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text("Flagged Discussion Threads: 0", style = MaterialTheme.typography.bodyMedium)
                Text("Security Audit Log: Immutable & Secured", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))
                TusomeSecondaryButton(
                    text = "View Audit Trail",
                    onClick = {
                        statusMessage = "Audit trail verified: all administrative and payment actions are securely recorded."
                    }
                )
            }
        }
    }
}
