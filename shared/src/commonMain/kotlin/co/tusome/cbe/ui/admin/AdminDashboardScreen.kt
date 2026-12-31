package co.tusome.cbe.ui.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.tusome.cbe.data.remote.AdminOverviewDto
import co.tusome.cbe.data.remote.AdminModerationMessageDto
import co.tusome.cbe.data.remote.AdminUserDto
import co.tusome.cbe.data.remote.AdminCorpusItemDto
import co.tusome.cbe.data.remote.AuditLogEntryDto
import co.tusome.cbe.data.remote.PaymentHistoryItem
import co.tusome.cbe.data.remote.TusomeApiClient
import co.tusome.cbe.ui.theme.TusomeSpacing
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    apiClient: TusomeApiClient,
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
        overview = null
        users = emptyList()
        corpus = emptyList()
        payments = emptyList()
        auditLogs = emptyList()
        moderationQueue = emptyList()
        moderationError = null
        moderationActionError = null
        try {
            // All operational data continues to come from ADMIN-protected endpoints.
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
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text("Admin console", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Tusome CBE · Platform management",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = { scope.launch { refreshDashboard() } },
                        enabled = !isLoading
                    ) { Text("Refresh") }
                    TextButton(onClick = { showLogoutConfirmation = true }) { Text("Sign out") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "SECURE ADMIN WORKSPACE",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Platform overview",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        "Monitor live platform activity, learning content, payments and safety.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            if (isLoading) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("Loading secure administrator records…", style = MaterialTheme.typography.bodySmall)
                }
            }

            loadError?.let { message ->
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Live data unavailable", style = MaterialTheme.typography.titleMedium)
                        Text(message, color = MaterialTheme.colorScheme.onErrorContainer)
                        Text(
                            "No sample figures are displayed. Retry after checking the administrator session and connection.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        OutlinedButton(onClick = { scope.launch { refreshDashboard() } }) { Text("Try again") }
                    }
                }
            }

            overview?.let { data ->
                AdminSection(
                    title = "Platform at a glance",
                    subtitle = "Live totals from the authenticated admin API"
                ) {
                    MetricRow(
                        AdminMetric("Accounts", data.totalUsers.toString()),
                        AdminMetric("Learners", data.learnerCount.toString())
                    )
                    MetricRow(
                        AdminMetric("Teachers", data.teacherCount.toString()),
                        AdminMetric("Guardians", data.guardianCount.toString())
                    )
                    MetricRow(
                        AdminMetric("Published units", data.approvedUnitsCount.toString()),
                        AdminMetric("Pending moderation", data.pendingModerationCount.toString())
                    )
                    MetricRow(
                        AdminMetric("Completed payments", data.completedPaymentsCount.toString()),
                        AdminMetric("Recorded value", "KES \${data.totalRevenueKes}")
                    )
                }
            }

            if (overview != null) {
                AdminSection("Curriculum library", "\${corpus.size} published records") {
                    if (corpus.isEmpty()) EmptyState("No published curriculum records were returned by the backend.")
                    corpus.take(8).forEach { unit ->
                        RecordItem(
                            title = "\${unit.grade} · \${unit.learningArea}",
                            detail = "\${unit.strandTitle} / \${unit.subStrandTitle}",
                            supporting = "Source: \${unit.sourceTitle}"
                        )
                        Text(
                            "SHA-256 · \${unit.contentHash}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    if (corpus.size > 8) SectionFootnote("Showing 8 of \${corpus.size} records.")
                }

                AdminSection("Payment activity", "\${payments.size} records") {
                    if (payments.isEmpty()) EmptyState("No payment records were returned by the backend.")
                    payments.take(8).forEach { payment ->
                        RecordItem(
                            title = "\${payment.provider} · KES \${payment.amountKes}",
                            detail = "Status: \${payment.status}",
                            supporting = "Transaction: \${payment.transactionId}"
                        )
                        Text(
                            "Receipt: \${payment.receiptNumber ?: "Not recorded"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    if (payments.size > 8) SectionFootnote("Showing 8 of \${payments.size} records.")
                    SectionFootnote("Payment history does not indicate provider connectivity or webhook health.")
                }

                AdminSection("Account directory", "\${users.size} records") {
                    if (users.isEmpty()) EmptyState("No user records were returned by the backend.")
                    users.take(8).forEach { user ->
                        RecordItem(
                            title = user.email.ifBlank { "Phone-registered account" },
                            detail = "Role: \${user.role}",
                            supporting = "Account ID: \${user.userId}"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    if (users.size > 8) SectionFootnote("Showing 8 of \${users.size} records.")
                }

                AdminSection("Discussion moderation", "\${moderationQueue.size} pending") {
                    moderationActionError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    moderationError?.let { error ->
                        Text("Moderation queue unavailable: $error", color = MaterialTheme.colorScheme.error)
                    }
                    if (moderationError == null && moderationQueue.isEmpty()) {
                        EmptyState("There are no pending discussion messages.")
                    }
                    moderationQueue.forEach { item ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "\${item.grade} · \${item.subject}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(item.threadTitle, style = MaterialTheme.typography.titleSmall)
                            Text("By \${item.authorHandle}", style = MaterialTheme.typography.bodySmall)
                            Text(item.text, style = MaterialTheme.typography.bodyMedium)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    modifier = Modifier.weight(1f),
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
                                ) {
                                    Text(if (processingMessageId == item.messageId) "Saving…" else "Approve")
                                }
                                OutlinedButton(
                                    modifier = Modifier.weight(1f),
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
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    SectionFootnote("Moderation decisions use authenticated endpoints and are recorded in the backend audit trail.")
                }

                AdminSection("Security audit trail", "\${auditLogs.size} records") {
                    if (auditLogs.isEmpty()) EmptyState("No audit events were returned by the backend.")
                    auditLogs.take(10).forEach { event ->
                        RecordItem(
                            title = event.action,
                            detail = "Actor role: \${event.actorRole}",
                            supporting = "Target: \${event.targetId}"
                        )
                        Text(
                            "Event ID: \${event.logId}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    if (auditLogs.size > 10) SectionFootnote("Showing 10 of \${auditLogs.size} records.")
                }
            }
            Spacer(Modifier.height(8.dp))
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

private data class AdminMetric(val label: String, val value: String)

@Composable
private fun MetricRow(first: AdminMetric, second: AdminMetric) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        listOf(first, second).forEach { metric ->
            ElevatedCard(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        metric.value,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        metric.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminSection(
    title: String,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                subtitle?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            content()
        }
    }
}

@Composable
private fun RecordItem(title: String, detail: String, supporting: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(detail, style = MaterialTheme.typography.bodySmall)
        Text(supporting, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EmptyState(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Text(
            message,
            modifier = Modifier.padding(12.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SectionFootnote(message: String) {
    Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
