package co.tusome.cbe.ui.learner

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import co.tusome.cbe.LearnerContext
import co.tusome.cbe.ui.components.TusomeCard
import co.tusome.cbe.ui.components.TusomePrimaryButton
import co.tusome.cbe.ui.components.TusomeSecondaryButton
import co.tusome.cbe.ui.theme.TusomeSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearnerProfileScreen(
    ctx: LearnerContext,
    onBack: () -> Unit,
    onLogout: () -> Unit = {}
) {
    val clipboardManager: ClipboardManager = LocalClipboardManager.current
    var copiedNotice by remember { mutableStateOf(false) }
    var showLogoutConfirmation by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Learner Profile & Settings") },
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
            TusomeCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Surface(
                        modifier = Modifier.size(56.dp),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                        }
                    }
                    Column {
                        Text(text = ctx.displayHandle, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Grade ${ctx.grade}" + (ctx.pathway?.let { " · ${it.replace("_", " ")}" } ?: ""),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            TusomeCard(modifier = Modifier.fillMaxWidth()) {
                Text("Unique Learner Profile ID", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Share this stable, unguessable public identifier with your parent or guardian so they can securely request access to your learning progress.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = ctx.learnerProfileId.ifBlank { "PRO_LNR_PENDING_SYNC" },
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(TusomeSpacing.md)
                ) {
                    TusomePrimaryButton(
                        text = "Copy Profile ID",
                        icon = Icons.Default.ContentCopy,
                        onClick = {
                            clipboardManager.setText(AnnotatedString(ctx.learnerProfileId))
                            copiedNotice = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                    TusomeSecondaryButton(
                        text = "Guardian Linking Help",
                        icon = Icons.Default.VerifiedUser,
                        onClick = {
                            copiedNotice = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (copiedNotice) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "✓ Profile ID copied to clipboard successfully!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            TusomeCard(modifier = Modifier.fillMaxWidth()) {
                Text("Account & Privacy", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text("Language / Lugha: ${if (ctx.language == "sw") "Kiswahili" else "English"}", style = MaterialTheme.typography.bodyMedium)
                Text("Leaderboard Privacy: Public nickname displayed", style = MaterialTheme.typography.bodyMedium)
                Text("Backend Authorization: Enforced server-side", style = MaterialTheme.typography.bodyMedium)
            }

            OutlinedButton(
                onClick = { showLogoutConfirmation = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Sign out")
            }
        }
    }

    if (showLogoutConfirmation) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirmation = false },
            title = { Text("Sign out of Tusome?") },
            text = { Text("Your learning progress is saved to your account. You will need to sign in again to continue.") },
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
