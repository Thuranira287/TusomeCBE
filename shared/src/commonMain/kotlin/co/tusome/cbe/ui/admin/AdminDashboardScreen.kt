package co.tusome.cbe.ui.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import co.tusome.cbe.data.remote.AdminOverviewDto
import co.tusome.cbe.data.remote.AdminModerationMessageDto
import co.tusome.cbe.data.remote.AdminUserDto
import co.tusome.cbe.data.remote.AdminCorpusItemDto
import co.tusome.cbe.data.remote.AuditLogEntryDto
import co.tusome.cbe.data.remote.PaymentHistoryItem
import co.tusome.cbe.data.remote.TusomeApiClient
import co.tusome.cbe.ui.components.TusomeCard
import co.tusome.cbe.ui.theme.TusomeSpacing
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    apiClient: TusomeApiClient,
    onBack: () -> Unit,
    onLogout: () -> Unit = {}
) {
    var showLogoutConfirmation by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var overview by remember { mutableStateOf<AdminOverviewDto?>(null) }
    var users by remember { mutableStateOf<List<AdminUserDto>>(emptyList()) }
    var corpus by remember { mutableStateOf<List<AdminCorpusItemDto>>(emptyList()) }
    var payments by remember { mutableStateOf<List<PaymentHistoryItem>>(emptyList()) }
    var auditLogs by remember { mutableStateOf<List<AuditLogEntryDto>>(emptyList()) }
    var moderationQueue by remember { mutableStateOf<List<AdminModerationMessageDto>>(emptyList()) }
    var moderationError by remember { mutableStateOf<String?>(null) }
    var moderationActionError by remember { mutableStateOf<String?>(null) }
    var processingMessageId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun refreshDashboard() {
        isLoading = true
        loadError = null
        // Never leave stale administrator records visible after a refresh starts or fails.
        overview = null
        users = emptyList()
        corpus = emptyList()
        payments = emptyList()
        auditLogs = emptyList()
        moderationQueue = emptyList()
        moderationError = null
        moderationActionError = null
        try {
            // Each result is fetched from an ADMIN-protected backend route.
            overview = apiClient.getAdminOverview()
            users = apiClient.listAdminUsers()
            corpus = apiClient.listAdminCorpus()
            payments = apiClient.listAdminPayments()
            auditLogs = apiClient.listAdminAuditLogs()
            try {
                moderationQueue = apiClient.listAdminModerationMessages()
            } catch (error: Exception) {
                moderationError = error.message?.takeIf { it.isNotBlank() }
                    ?: "The moderation queue could not be loaded."
            }
        } catch (error: Exception) {
            loadError = error.message?.takeIf { it.isNotBlank() }
                ?: "Administrator data could not be loaded. Check the connection and session."
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(apiClient) { refreshDashboard() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tusome CBE Administration") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Back") }
                },
                actions = {
                    TextButton(
                        onClick = { scope.launch { refreshDashboard() } },
                        enabled = !isLoading
                    ) { Text("Refresh") }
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
                .verticalScroll(rememberScrollState())
                .padding(TusomeSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(TusomeSpacing.md)
        ) {
            Text("Platform Overview & Security Governance", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Live records are loaded from authenticated administrator endpoints. " +
                    "A failed request is shown as an error; it is never replaced with sample data.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isLoading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text("Loading administrator records…", style = MaterialTheme.typography.bodyMedium)
            }

            loadError?.let { message ->
                TusomeCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Administrator data unavailable", style = MaterialTheme.typography.titleMedium)
                    Text(message, color = MaterialTheme.colorScheme.error)
                    Text(
                        "No operational status is inferred from this failed request.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = { scope.launch { refreshDashboard() } }) { Text("Try again") }
                }
            }

            overview?.let { data ->
                AdminSection("Live platform totals") {
                    MetricLine("Registered accounts", data.totalUsers.toString())
                    MetricLine("Learners", data.learnerCount.toString())
                    MetricLine("Teachers", data.teacherCount.toString())
                    MetricLine("Guardians", data.guardianCount.toString())
                    MetricLine("Published curriculum units", data.approvedUnitsCount.toString())
                    MetricLine("Pending moderation items", data.pendingModerationCount.toString())
                    MetricLine("Completed payments", data.completedPaymentsCount.toString())
                    MetricLine("Recorded payment value", "KES ${data.totalRevenueKes}")
                }
            }

            if (overview != null) {
                AdminSection("Curriculum corpus · ${corpus.size} published records") {
                    if (corpus.isEmpty()) Text("The backend returned no published curriculum records.")
                    corpus.take(8).forEach { unit ->
                        Text("${unit.grade} · ${unit.learningArea}", style = MaterialTheme.typography.titleSmall)
                        Text("${unit.strandTitle} / ${unit.subStrandTitle}", style = MaterialTheme.typography.bodySmall)
                        Text("Source: ${unit.sourceTitle}", style = MaterialTheme.typography.bodySmall)
                        Text("SHA-256: ${unit.contentHash}", style = MaterialTheme.typography.labelSmall)
                        HorizontalDivider()
                    }
                    if (corpus.size > 8) Text("Showing 8 of ${corpus.size} records.")
                }

                AdminSection("Payment history · ${payments.size} records") {
                    if (payments.isEmpty()) Text("The backend returned no payment records.")
                    payments.take(8).forEach { payment ->
                        Text("${payment.provider} · KES ${payment.amountKes}", style = MaterialTheme.typography.titleSmall)
                        Text("Status: ${payment.status} · Transaction: ${payment.transactionId}", style = MaterialTheme.typography.bodySmall)
                        Text("Receipt: ${payment.receiptNumber ?: "Not recorded"}", style = MaterialTheme.typography.bodySmall)
                        HorizontalDivider()
                    }
                    if (payments.size > 8) Text("Showing 8 of ${payments.size} records.")
                    Text(
                        "Provider connectivity and webhook health are not represented by payment history.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                AdminSection("Account directory · ${users.size} records") {
                    if (users.isEmpty()) Text("The backend returned no user records.")
                    users.take(8).forEach { user ->
                        Text(user.email.ifBlank { "Phone-registered account" }, style = MaterialTheme.typography.titleSmall)
                        Text("Role: ${user.role} · ID: ${user.userId}", style = MaterialTheme.typography.bodySmall)
                        HorizontalDivider()
                    }
                    if (users.size > 8) Text("Showing 8 of ${users.size} records.")
                }

                AdminSection("Discussion moderation queue · ${moderationQueue.size} pending") {
                    moderationActionError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    moderationError?.let { error ->
                        Text("Moderation queue unavailable: $error", color = MaterialTheme.colorScheme.error)
                    }
                    if (moderationError == null && moderationQueue.isEmpty()) {
                        Text("There are no pending discussion messages.")
                    }
                    moderationQueue.forEach { item ->
                        Text("${item.grade} · ${item.subject} · ${item.threadTitle}", style = MaterialTheme.typography.titleSmall)
                        Text("By ${item.authorHandle} · Message ID: ${item.messageId}", style = MaterialTheme.typography.bodySmall)
                        Text(item.text, style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(TusomeSpacing.sm)) {
                            TextButton(
                                enabled = processingMessageId == null,
                                onClick = {
                                    scope.launch {
                                        processingMessageId = item.messageId
                                        moderationActionError = null
                                        try {
                                            apiClient.approveMessage(item.messageId)
                                            moderationQueue = apiClient.listAdminModerationMessages()
                                        } catch (error: Exception) {
                                            moderationActionError = error.message?.takeIf { it.isNotBlank() }
                                                ?: "Approval failed. The server did not confirm the action."
                                        } finally {
                                            processingMessageId = null
                                        }
                                    }
                                }
                            ) { Text(if (processingMessageId == item.messageId) "Saving…" else "Approve") }
                            TextButton(
                                enabled = processingMessageId == null,
                                onClick = {
                                    scope.launch {
                                        processingMessageId = item.messageId
                                        moderationActionError = null
                                        try {
                                            apiClient.rejectMessage(item.messageId)
                                            moderationQueue = apiClient.listAdminModerationMessages()
                                        } catch (error: Exception) {
                                            moderationActionError = error.message?.takeIf { it.isNotBlank() }
                                                ?: "Removal failed. The server did not confirm the action."
                                        } finally {
                                            processingMessageId = null
                                        }
                                    }
                                }
                            ) { Text("Remove") }
                        }
                        HorizontalDivider()
                    }
                    Text(
                        "Decisions use the authenticated moderation endpoints and are recorded in the backend audit trail.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                AdminSection("Security audit trail · ${auditLogs.size} records") {
                    if (auditLogs.isEmpty()) Text("The backend returned no audit events.")
                    auditLogs.take(10).forEach { event ->
                        Text(event.action, style = MaterialTheme.typography.titleSmall)
                        Text("Actor role: ${event.actorRole} · Target: ${event.targetId}", style = MaterialTheme.typography.bodySmall)
                        Text("Event ID: ${event.logId}", style = MaterialTheme.typography.labelSmall)
                        HorizontalDivider()
                    }
                    if (auditLogs.size > 10) Text("Showing 10 of ${auditLogs.size} records.")
                }
            }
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
private fun AdminSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    TusomeCard(modifier = Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(TusomeSpacing.sm))
        content()
    }
}

@Composable
private fun MetricLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}
