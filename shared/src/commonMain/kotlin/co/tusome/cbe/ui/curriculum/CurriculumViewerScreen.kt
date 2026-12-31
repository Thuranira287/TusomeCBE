package co.tusome.cbe.ui.curriculum

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.tusome.cbe.data.local.CurriculumDao
import co.tusome.cbe.data.local.LessonCompletionDao
import co.tusome.cbe.data.local.LessonCompletionEntity
import co.tusome.cbe.data.local.PendingSyncDao
import co.tusome.cbe.data.local.PendingSyncEventEntity
import co.tusome.cbe.domain.model.CurriculumUnit
import co.tusome.cbe.ui.components.*
import co.tusome.cbe.ui.theme.TusomeSpacing
import co.tusome.cbe.platform.currentTimeMillis
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurriculumViewerScreen(
    grade: String,
    subject: String,
    learnerProfileId: String,
    onBack: () -> Unit,
    onStartPractice: (unitId: String) -> Unit,
    onAskAiTutor: (unitTitle: String) -> Unit,
    onOpenAuthoredLessons: () -> Unit
) {
    val curriculumDao: CurriculumDao = koinInject()
    val lessonCompletionDao: LessonCompletionDao = koinInject()
    var units by remember { mutableStateOf<List<CurriculumUnit>>(emptyList()) }
    var selectedUnit by remember { mutableStateOf<CurriculumUnit?>(null) }
    var isCompleted by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedUnit?.unitId, learnerProfileId) {
        selectedUnit?.let { unit ->
            if (learnerProfileId.isNotBlank()) {
                isCompleted = lessonCompletionDao.isCompleted(learnerProfileId, unit.unitId)
            }
        }
    }

    LaunchedEffect(grade, subject) {
        isLoading = true
        loadError = null
        try {
            val cleanGrade = grade.replace("Grade ", "").trim()
            val entities = curriculumDao.getForGrade(cleanGrade).ifEmpty { curriculumDao.getAll() }
            units = entities.mapNotNull { entity ->
                runCatching {
                    kotlinx.serialization.json.Json.decodeFromString<CurriculumUnit>(entity.rawJson)
                }.getOrNull()
            }.filter {
                it.grade == cleanGrade &&
                    (it.learningArea.equals(subject, ignoreCase = true) || subject.isBlank()) &&
                    it.isPublishedEligible()
            }
        } catch (_: Exception) {
            units = emptyList()
            loadError = "Learning materials could not be loaded from this device. Please try again."
        } finally {
            isLoading = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(subject.ifBlank { "Curriculum" }, style = MaterialTheme.typography.titleLarge)
                        Text("Grade ${grade.removePrefix("Grade ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = onOpenAuthoredLessons) {
                        Text("Tusome lessons")
                    }
                }
            )
        }
    ) { padding ->
        if (selectedUnit != null) {
            LessonDetailView(
                unit = selectedUnit!!,
                learnerProfileId = learnerProfileId,
                isCompleted = isCompleted,
                onCompleteChanged = { isCompleted = it },
                onBack = { selectedUnit = null },
                onStartPractice = { onStartPractice(selectedUnit!!.unitId) },
                onAskAiTutor = { onAskAiTutor(selectedUnit!!.strand.title) }
            )
        } else {
            val visual = SubjectImageResolver.resolve(subject)
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth().height(174.dp),
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Box {
                            AsyncImage(
                                model = visual.imageUrl,
                                contentDescription = visual.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                modifier = Modifier.fillMaxSize(),
                                color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.48f)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(18.dp),
                                    verticalArrangement = Arrangement.Bottom
                                ) {
                                    TusomeStatusPill(
                                        label = "LEARNING AREA",
                                        containerColor = Color.White.copy(alpha = 0.18f),
                                        contentColor = Color.White
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(subject, style = MaterialTheme.typography.headlineSmall,
                                        color = Color.White, fontWeight = FontWeight.Bold)
                                    Text(visual.description, style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.9f))
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            TusomeSectionHeader(title = "Explore learning units")
                            Text("Choose a strand to view its lesson content and activities.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (!isLoading && loadError == null) {
                            TusomeStatusPill(
                                label = "${units.size} units",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                if (isLoading) {
                    item {
                        TusomeCard(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                                Text("Loading curriculum units…", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                } else if (loadError != null) {
                    item {
                        TusomeCard(Modifier.fillMaxWidth(),
                            containerColor = MaterialTheme.colorScheme.errorContainer) {
                            Icon(Icons.Default.CloudOff, contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer)
                            Spacer(Modifier.height(8.dp))
                            Text("Curriculum unavailable", style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer)
                            Text(loadError!!, color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                } else if (units.isEmpty()) {
                    item {
                        TusomeCard(Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.MenuBook, contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(8.dp))
                            Text("No published units available", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "There are currently no published learning units for this subject and grade on this device.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(units, key = { it.unitId }) { unit ->
                        TusomeCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { selectedUnit = unit }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = MaterialTheme.shapes.medium
                                ) {
                                    Icon(Icons.Default.MenuBook, contentDescription = null,
                                        modifier = Modifier.padding(12.dp),
                                        tint = MaterialTheme.colorScheme.primary)
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(unit.strand.title, style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold)
                                    Text("Sub-strand · ${unit.subStrand.title}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary)
                                    Text(
                                        "${unit.learningOutcomes.size} learning outcomes · ${unit.subStrand.suggestedLessons} suggested lessons",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(Icons.Default.ChevronRight, contentDescription = "Open ${unit.strand.title}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonDetailView(
    unit: CurriculumUnit,
    learnerProfileId: String,
    isCompleted: Boolean,
    onCompleteChanged: (Boolean) -> Unit,
    onBack: () -> Unit,
    onStartPractice: () -> Unit,
    onAskAiTutor: () -> Unit
) {
    val lessonCompletionDao: LessonCompletionDao = koinInject()
    val pendingSyncDao: PendingSyncDao = koinInject()
    val scope = rememberCoroutineScope()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(TusomeSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(TusomeSpacing.md),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = null)
                    Spacer(Modifier.width(5.dp))
                    Text("All learning units")
                }
            }
            Text(unit.strand.title, style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold)
            Text(unit.subStrand.title, style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(5.dp))
            TusomeStatusPill(
                label = "Source · ${unit.provenance.publisher.ifBlank { "Unspecified" }}",
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            TusomeCard(Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Lesson progress", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (isCompleted) "You have marked this lesson as complete." else "Mark this lesson complete when you finish studying.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TusomeStatusPill(
                        label = if (isCompleted) "Completed" else "In progress",
                        containerColor = if (isCompleted) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.primaryContainer,
                        contentColor = if (isCompleted) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        scope.launch {
                            val now = currentTimeMillis()
                            val nextCompleted = !isCompleted
                            if (nextCompleted && learnerProfileId.isNotBlank()) {
                                lessonCompletionDao.upsert(
                                    LessonCompletionEntity(
                                        learnerProfileId = learnerProfileId,
                                        unitId = unit.unitId,
                                        completedAt = now,
                                        synced = false
                                    )
                                )
                                val payloadJson = """{"schemaVersion":1,"learnerProfileId":"$learnerProfileId","unitId":"${unit.unitId}","completedAt":$now}"""
                                pendingSyncDao.enqueue(
                                    PendingSyncEventEntity(
                                        eventId = "completion-${unit.unitId}-$now",
                                        learnerProfileId = learnerProfileId,
                                        eventType = "LESSON_COMPLETION",
                                        payloadJson = payloadJson,
                                        createdAt = now
                                    )
                                )
                            }
                            onCompleteChanged(nextCompleted)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(if (isCompleted) Icons.Default.CheckCircle else Icons.Default.CheckCircleOutline,
                        contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isCompleted) "Completed" else "Mark lesson complete")
                }
            }
        }

        item {
            LessonContentSection(title = "Explanation", subtitle = "Plain explanation and teaching seed") {
                Text(unit.tutorGrounding.plainExplanationSeed, style = MaterialTheme.typography.bodyLarge)
            }
        }

        item {
            LessonContentSection(title = "Learning outcomes", subtitle = "What you should be able to do") {
                unit.learningOutcomes.forEachIndexed { index, outcome ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                        Text("${index + 1}.", color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold)
                        Text(outcome, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        item {
            LessonContentSection(title = "Key inquiry questions", subtitle = "Think, investigate and discuss") {
                unit.keyInquiryQuestions.forEach { question ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Default.HelpOutline, contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                        Text(question, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TusomePrimaryButton(text = "Practice exercises", onClick = onStartPractice,
                    modifier = Modifier.fillMaxWidth())
                TusomeSecondaryButton(text = "Ask AI tutor", onClick = onAskAiTutor,
                    modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun LessonContentSection(
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit
) {
    TusomeCard(Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}
