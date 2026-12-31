package co.tusome.cbe.ui.teacher

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.tusome.cbe.data.remote.TeacherAssignmentDto
import co.tusome.cbe.data.remote.TeacherOverviewDto
import co.tusome.cbe.data.remote.TusomeApiClient
import co.tusome.cbe.ui.components.TusomeCard
import co.tusome.cbe.ui.components.TusomeHeroBannerCard
import co.tusome.cbe.ui.components.TusomeMetricTile
import co.tusome.cbe.ui.components.TusomeSectionHeader
import co.tusome.cbe.ui.theme.TusomePalette
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import androidx.compose.ui.graphics.Color

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherDashboardScreen(
    onSchemeOfWork: () -> Unit,
    onModerateGrade: (grade: String) -> Unit
) {
    val apiClient: TusomeApiClient = koinInject()
    val scope = rememberCoroutineScope()
    var overview by remember { mutableStateOf<TeacherOverviewDto?>(null) }
    var assignments by remember { mutableStateOf<List<TeacherAssignmentDto>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun refresh() {
        isRefreshing = true
        error = null
        try {
            val dashboard = apiClient.getTeacherOverview()
            val teacherAssignments = apiClient.listTeacherAssignments()
            overview = dashboard
            assignments = teacherAssignments
        } catch (_: Exception) {
            error = "Teacher workspace could not be refreshed. Check your connection and try again."
        } finally {
            isLoading = false
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) { refresh() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text("Teacher workspace", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Plan, support and track learning",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { scope.launch { refresh() } }, enabled = !isRefreshing) {
                        if (isRefreshing) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh teacher workspace")
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                TusomeHeroBannerCard {
                    Text(
                        "YOUR TEACHING HUB",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.78f),
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Make every lesson count.",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        "Prepare learning plans, support classroom discussions and keep track of assigned work.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onSchemeOfWork,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = TusomePalette.DeepNavy
                        )
                    ) {
                        Icon(Icons.Default.MenuBook, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Create scheme of work")
                    }
                }
            }

            if (isLoading) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text("Loading your teaching data…", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            error?.let { message ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Workspace data unavailable", style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer)
                            Text(message, color = MaterialTheme.colorScheme.onErrorContainer)
                            OutlinedButton(
                                onClick = { scope.launch { refresh() } },
                                enabled = !isRefreshing
                            ) { Text("Try again") }
                        }
                    }
                }
            }

            overview?.let { data ->
                item {
                    TusomeSectionHeader(title = "Teaching overview")
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        TusomeMetricTile(
                            label = "Assigned grades",
                            value = data.availableGrades.size.toString(),
                            icon = Icons.Default.School,
                            tint = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TusomeMetricTile(
                            label = "Subjects",
                            value = data.availableSubjects.size.toString(),
                            icon = Icons.Default.MenuBook,
                            tint = MaterialTheme.colorScheme.tertiary,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        TusomeMetricTile(
                            label = "Assignments",
                            value = data.assignmentCount.toString(),
                            icon = Icons.Default.Assignment,
                            tint = MaterialTheme.colorScheme.secondary,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TusomeMetricTile(
                            label = "Pending moderation",
                            value = data.pendingModerationCount.toString(),
                            icon = Icons.Default.Forum,
                            tint = MaterialTheme.colorScheme.error,
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    TusomeSectionHeader(title = "Discussion moderation")
                    if (data.availableGrades.isEmpty()) {
                        TusomeCard(Modifier.fillMaxWidth()) {
                            Text("No grade assignments are linked to this account yet.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            data.availableGrades.forEach { grade ->
                                TusomeCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { onModerateGrade(grade) }
                                ) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text("Grade $grade", style = MaterialTheme.typography.titleMedium)
                                            Text("Open learner discussion queue",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Icon(Icons.Default.ChevronRight, contentDescription = "Open Grade $grade moderation")
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    TusomeSectionHeader(title = "Recent assessment activity")
                    TusomeCard(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("Exam submissions", style = MaterialTheme.typography.titleMedium)
                                Text("Recent submissions recorded for your teaching workspace",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(data.recentExamCount.toString(), style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item {
                TusomeSectionHeader(title = "Assigned work")
            }

            if (!isLoading && overview != null && assignments.isEmpty()) {
                item {
                    TusomeCard(Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Assignment, contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(8.dp))
                        Text("No assignments yet", style = MaterialTheme.typography.titleMedium)
                        Text("Assignments linked to your account will appear here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            items(assignments, key = { it.assignmentId }) { assignment ->
                TusomeCard(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(Icons.Default.Assignment, contentDescription = null,
                                modifier = Modifier.padding(11.dp),
                                tint = MaterialTheme.colorScheme.primary)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(assignment.title, style = MaterialTheme.typography.titleMedium)
                            Text("Grade ${assignment.grade} · ${assignment.subject}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Icon(Icons.Default.CalendarToday, contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.secondary)
                                Text("Due: ${assignment.dueDateText}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }
                }
            }

            if (overview == null && !isLoading && error == null) {
                item {
                    TusomeCard(Modifier.fillMaxWidth()) {
                        Text("Teaching data is not available yet.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
