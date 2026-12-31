package co.tusome.cbe.ui.learner

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.tusome.cbe.LearnerContext
import co.tusome.cbe.data.remote.TusomeApiClient
import co.tusome.cbe.ui.components.*
import co.tusome.cbe.ui.theme.TusomePalette
import co.tusome.cbe.ui.theme.TusomeSpacing
import coil3.compose.AsyncImage
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearnerHomeScreen(
    ctx: LearnerContext,
    onOpenTutor: () -> Unit,
    onOpenSubject: (subjectName: String) -> Unit,
    onOpenExam: (term: String) -> Unit,
    onOpenCareers: () -> Unit,
    onOpenOfflineDownloads: () -> Unit
) {
    val lang = ctx.appLanguage()
    var showAllSubjectsDialog by remember { mutableStateOf(false) }
    var showExamTermPicker by remember { mutableStateOf(false) }
    var selectedExamTerm by remember { mutableStateOf("Term 1") }
    var academicYear by remember { mutableStateOf("2027") }
    val apiClient: TusomeApiClient = koinInject()
    var subjects by remember(ctx.learnerProfileId) { mutableStateOf(ctx.enrolledSubjects().distinct()) }
    var totalPoints by remember(ctx.learnerProfileId) { mutableStateOf<Int?>(null) }
    var currentStreakDays by remember(ctx.learnerProfileId) { mutableStateOf<Int?>(null) }
    var gamificationLoadFailed by remember(ctx.learnerProfileId) { mutableStateOf(false) }

    LaunchedEffect(ctx.learnerProfileId, ctx.grade) {
        try {
            val units = apiClient.listCurriculumUnits(grade = ctx.grade)
            val curriculumSubjects = units.map { it.learningArea.trim() }.filter { it.isNotEmpty() }.distinct()
            if (curriculumSubjects.isNotEmpty()) subjects = curriculumSubjects
        } catch (_: Exception) {
            if (subjects.isEmpty()) subjects = emptyList()
        }
        try {
            val state = apiClient.getGamificationState(ctx.learnerProfileId)
            totalPoints = state.totalPoints
            currentStreakDays = state.currentStreakDays
            gamificationLoadFailed = false
        } catch (_: Exception) {
            gamificationLoadFailed = true
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Jambo, ${ctx.displayHandle} 👋",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        TusomeStatusPill(
                            label = "GRADE ${ctx.grade}",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                        ctx.pathway?.takeIf { it.isNotBlank() }?.let {
                            Text(
                                it.replace("_", " "),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
                Surface(
                    modifier = Modifier.size(46.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    IconButton(onClick = onOpenOfflineDownloads) {
                        Icon(
                            Icons.Default.CloudDownload,
                            contentDescription = "Offline Downloads & Storage",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item {
            TusomeHeroBannerCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        TusomeStatusPill(
                            label = "YOUR LEARNING SPACE",
                            containerColor = Color.White.copy(alpha = 0.14f),
                            contentColor = Color.White
                        )
                        Text(
                            "Ready for your next lesson?",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            "Build your skills one step at a time with your AI learning companion.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.84f)
                        )
                    }
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onOpenTutor,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = TusomePalette.DeepNavy
                    ),
                    shape = MaterialTheme.shapes.large
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("Continue with AI Tutor", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TusomeMetricTile(
                    label = "Learning streak",
                    value = currentStreakDays?.let { "$it days" } ?: if (gamificationLoadFailed) "Unavailable" else "—",
                    icon = Icons.Default.LocalFireDepartment,
                    tint = Color(0xFFD97706),
                    containerColor = Color(0xFFFFF1D6),
                    modifier = Modifier.weight(1f)
                )
                TusomeMetricTile(
                    label = "Total points",
                    value = totalPoints?.let { "$it XP" } ?: if (gamificationLoadFailed) "Unavailable" else "—",
                    icon = Icons.Default.Star,
                    tint = TusomePalette.PrimaryBlue,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                TusomeSectionHeader(title = "Quick access")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QuickActionCard(
                        title = "Exams & Terms",
                        subtitle = "Test your progress",
                        icon = Icons.Default.Assignment,
                        accent = TusomePalette.PrimaryBlue,
                        modifier = Modifier.weight(1f),
                        onClick = { showExamTermPicker = true }
                    )
                    QuickActionCard(
                        title = "Career paths",
                        subtitle = "Explore your future",
                        icon = Icons.Default.Explore,
                        accent = TusomePalette.Teal,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenCareers
                    )
                }
            }
        }

        item {
            TusomeSectionHeader(
                title = if (lang.name == "KISWAHILI") "Masomo Yako" else "Explore subjects",
                actionLabel = "View all",
                onActionClick = { showAllSubjectsDialog = true }
            )
        }

        if (subjects.isEmpty()) {
            item {
                TusomeCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Your subjects will appear here", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Your grade curriculum subjects will appear when curriculum content is available.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        items(subjects.chunked(2)) { rowSubjects ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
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
                if (rowSubjects.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }

    if (showExamTermPicker) {
        AlertDialog(
            onDismissRequest = { showExamTermPicker = false },
            title = { Text("Choose assessment term") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Term 1", "Term 2", "Term 3").forEach { term ->
                            FilterChip(
                                selected = selectedExamTerm == term,
                                onClick = { selectedExamTerm = term },
                                label = { Text(term) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = academicYear,
                        onValueChange = { academicYear = it.filter(Char::isDigit).take(4) },
                        label = { Text("Academic year") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = academicYear.toIntOrNull()?.let { it in 2020..2100 } == true,
                    onClick = {
                        val term = "$selectedExamTerm $academicYear"
                        showExamTermPicker = false
                        onOpenExam(term)
                    }
                ) { Text("Start assessment") }
            },
            dismissButton = {
                TextButton(onClick = { showExamTermPicker = false }) { Text("Cancel") }
            }
        )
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
private fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    TusomeCard(modifier = modifier, onClick = onClick) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = MaterialTheme.shapes.medium,
                color = accent.copy(alpha = 0.12f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(21.dp))
                }
            }
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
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
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().height(112.dp),
                shape = MaterialTheme.shapes.medium,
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
                maxLines = 2,
                minLines = 1
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Grade $grade",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    Icons.Default.ArrowForward,
                    contentDescription = "Open $subjectName",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
