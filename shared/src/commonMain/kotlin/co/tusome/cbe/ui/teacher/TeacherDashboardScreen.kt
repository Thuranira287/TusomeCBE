package co.tusome.cbe.ui.teacher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.tusome.cbe.data.remote.TeacherAssignmentDto
import co.tusome.cbe.data.remote.TeacherOverviewDto
import co.tusome.cbe.data.remote.TusomeApiClient
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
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
        } catch (exception: Exception) {
            error = "Teacher workspace could not be loaded. Check your connection and try again."
        } finally {
            isLoading = false
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) { refresh() }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Teacher Workspace") })
        }
    ) { padding ->
        if (isLoading) {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                error?.let {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text(it, color = MaterialTheme.colorScheme.onErrorContainer)
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                enabled = !isRefreshing,
                                onClick = { scope.launch { refresh() } }
                            ) { Text(if (isRefreshing) "Refreshing..." else "Retry") }
                        }
                    }
                }
            }

            overview?.let { data ->
                item {
                    Text("Teaching overview", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OverviewMetric("Assigned grades", data.availableGrades.size.toString(), Modifier.weight(1f))
                        OverviewMetric("Subjects", data.availableSubjects.size.toString(), Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OverviewMetric("Assignments", data.assignmentCount.toString(), Modifier.weight(1f))
                        OverviewMetric("Pending moderation", data.pendingModerationCount.toString(), Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    OverviewMetric("Recent exam submissions", data.recentExamCount.toString(), Modifier.fillMaxWidth())
                }

                item {
                    Text("Teacher tools", style = MaterialTheme.typography.titleLarge)
                    Button(onClick = onSchemeOfWork, modifier = Modifier.fillMaxWidth()) {
                        Text("Scheme of Work Generator")
                    }
                    if (data.availableGrades.isEmpty()) {
                        Text(
                            "No grade assignments are linked to this account yet.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        Text("Moderate learner discussions", style = MaterialTheme.typography.titleMedium)
                        data.availableGrades.forEach { grade ->
                            OutlinedButton(
                                onClick = { onModerateGrade(grade) },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Grade $grade discussion queue") }
                        }
                    }
                }
            }

            item {
                Text("Assigned work", style = MaterialTheme.typography.titleLarge)
                if (assignments.isEmpty()) {
                    Text(
                        "There are no assignments available for this account.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(assignments, key = { it.assignmentId }) { assignment ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(assignment.title, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text("Grade ${assignment.grade} · ${assignment.subject}")
                        Text("Due: ${assignment.dueDateText}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
