package co.tusome.cbe.ui.learner

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import co.tusome.cbe.LearnerContext
import co.tusome.cbe.ui.components.*
import co.tusome.cbe.ui.theme.TusomeSpacing
import coil3.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearnerHomeScreen(
    ctx: LearnerContext,
    onOpenTutor: () -> Unit,
    onOpenSubject: (subjectName: String) -> Unit,
    onOpenExam: () -> Unit,
    onOpenCareers: () -> Unit,
    onOpenOfflineDownloads: () -> Unit
) {
    val lang = ctx.appLanguage()
    var showAllSubjectsDialog by remember { mutableStateOf(false) }

    val subjects = if (ctx.enrolledSubjects().isNotEmpty()) {
        ctx.enrolledSubjects().distinct()
    } else {
        listOf("Mathematics", "English", "Kiswahili", "Integrated Science", "Social Studies", "Creative Arts").distinct()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(TusomeSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(TusomeSpacing.lg)
    ) {
        // Welcome Header & Offline sync indicator
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Jambo, ${ctx.displayHandle}! 👋",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Grade ${ctx.grade}" + (ctx.pathway?.let { " · ${it.replace("_", " ")}" } ?: ""),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onOpenOfflineDownloads) {
                    Icon(Icons.Default.CloudDownload, contentDescription = "Offline Downloads & Storage", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Hero Continue Learning Card
        item {
            TusomeHeroBannerCard {
                Text(
                    text = "Continue Learning",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Pick up right where you left off in Grade ${ctx.grade}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                )
                Spacer(Modifier.height(TusomeSpacing.md))
                Button(
                    onClick = onOpenTutor,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary, contentColor = MaterialTheme.colorScheme.onTertiary)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ask AI Tutor / Resume")
                }
            }
        }

        // Gamification Metrics Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(TusomeSpacing.md)
            ) {
                TusomeMetricTile(
                    label = "Learning Streak",
                    value = "🔥 5 Days",
                    icon = Icons.Default.LocalFireDepartment,
                    tint = MaterialTheme.colorScheme.tertiary,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.weight(1f)
                )
                TusomeMetricTile(
                    label = "Total Points",
                    value = "⭐ 340 XP",
                    icon = Icons.Default.Star,
                    tint = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Quick Actions Section
        item {
            TusomeSectionHeader(title = "Quick Access")
            Spacer(Modifier.height(TusomeSpacing.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(TusomeSpacing.md)
            ) {
                TusomeSecondaryButton(
                    text = "Exams & Terms",
                    onClick = onOpenExam,
                    icon = Icons.Default.Assignment,
                    modifier = Modifier.weight(1f)
                )
                TusomeSecondaryButton(
                    text = "Career Paths",
                    onClick = onOpenCareers,
                    icon = Icons.Default.Explore,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Enrolled Subjects Grid Section
        item {
            TusomeSectionHeader(
                title = if (lang.name == "KISWAHILI") "Masomo Yako" else "My Enrolled Subjects",
                actionLabel = "View All",
                onActionClick = { showAllSubjectsDialog = true }
            )
            Spacer(Modifier.height(TusomeSpacing.sm))
        }

        items(subjects.chunked(2)) { rowSubjects ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(TusomeSpacing.md)
            ) {
                rowSubjects.forEach { subject ->
                    Box(modifier = Modifier.weight(1f)) {
                        SubjectCardVisual(
                            subjectName = subject,
                            grade = ctx.grade,
                            onClick = { onOpenSubject(subject) }
                        )
                    }
                }
                if (rowSubjects.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showAllSubjectsDialog) {
        AlertDialog(
            onDismissRequest = { showAllSubjectsDialog = false },
            title = { Text("All Enrolled Subjects — Grade ${ctx.grade}") },
            text = {
                Column {
                    subjects.forEach { subj ->
                        TextButton(
                            onClick = {
                                showAllSubjectsDialog = false
                                onOpenSubject(subj)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("• $subj", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAllSubjectsDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun SubjectCardVisual(
    subjectName: String,
    grade: String,
    onClick: () -> Unit
) {
    val visual = SubjectImageResolver.resolve(subjectName)
    TusomeCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().height(100.dp),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AsyncImage(
                        model = visual.imageUrl,
                        contentDescription = visual.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Text(
                text = subjectName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = "Grade $grade · Learning Hub",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TusomeStatusPill(
                label = "Explore",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.primary
            )
        }
    }
}
