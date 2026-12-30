package co.tusome.cbe.ui.admin

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import co.tusome.cbe.ui.components.TusomeCard
import co.tusome.cbe.ui.theme.TusomeSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    onBack: () -> Unit,
    onLogout: () -> Unit = {}
) {
    var showLogoutConfirmation by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tusome CBE Administration") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Back") }
                },
                actions = {
                    TextButton(onClick = { showLogoutConfirmation = true }) {
                        Text("Sign out")
                    }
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
                "Administrative actions must be backed by authenticated server operations. " +
                    "The sections below are shown as unavailable until their live data and APIs are connected.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            AdminCapabilityCard(
                title = "Curriculum corpus",
                description = "Live corpus version, approval state, deployment status, and hash verification are not yet available in this dashboard.",
                nextStep = "Connect to read-only curriculum publication and integrity endpoints."
            )

            AdminCapabilityCard(
                title = "Subscriptions and payment reconciliation",
                description = "Gateway health, pending webhook counts, and reconciliation results are not currently retrieved from payment providers.",
                nextStep = "Connect authenticated provider-health and reconciliation APIs before displaying operational status or offering actions."
            )

            AdminCapabilityCard(
                title = "Moderation and security audit",
                description = "Flagged-content totals and audit events are not currently loaded from the backend.",
                nextStep = "Connect role-protected moderation queues and append-only audit queries."
            )
        }
    }

    if (showLogoutConfirmation) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirmation = false },
            title = { Text("Sign out of administration?") },
            text = { Text("Your administrator session will be ended on this device.") },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutConfirmation = false
                    onLogout()
                }) { Text("Sign out") }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirmation = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminCapabilityCard(
    title: String,
    description: String,
    nextStep: String
) {
    TusomeCard(modifier = Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(TusomeSpacing.sm))
        Text(
            "Live integration unavailable",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.error
        )
        Spacer(Modifier.height(TusomeSpacing.xs))
        Text(description, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(TusomeSpacing.sm))
        Text(nextStep, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
