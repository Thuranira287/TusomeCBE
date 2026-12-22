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
    onAskAiTutor: (unitTitle: String) -> Unit
) {
    val curriculumDao: CurriculumDao = koinInject()
    val lessonCompletionDao: LessonCompletionDao = koinInject()
    var units by remember { mutableStateOf<List<CurriculumUnit>>(emptyList()) }
    var selectedUnit by remember { mutableStateOf<CurriculumUnit?>(null) }
    var isCompleted by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(selectedUnit?.unitId, learnerProfileId) {
        selectedUnit?.let { unit ->
            if (learnerProfileId.isNotBlank()) {
                isCompleted = lessonCompletionDao.isCompleted(learnerProfileId, unit.unitId)
            }
        }
    }

    LaunchedEffect(grade, subject) {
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
        } catch (e: Exception) {
            units = emptyList()
        } finally {
            isLoading = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("$subject — Grade $grade") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Back") }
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
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .padding(TusomeSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(TusomeSpacing.md)
            ) {
                val visual = SubjectImageResolver.resolve(subject)
                Surface(
                    modifier = Modifier.fillMaxWidth().height(120.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Box(contentAlignment = Alignment.BottomStart) {
                        AsyncImage(
                            model = visual.imageUrl,
                            contentDescription = visual.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.5f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(subject, style = MaterialTheme.typography.titleLarge, color = Color.White)
                                Text(visual.description, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
                            }
                        }
                    }
                }

                if (isLoading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (units.isEmpty()) {
                    TusomeCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Learning materials for this subject are not yet available. Please check again later.", style = MaterialTheme.typography.bodyLarge)
                    }
                } else {
                    Text("Select a Strand / Lesson Unit", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(TusomeSpacing.md))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(TusomeSpacing.md)) {
                        items(units) { unit ->
                            TusomeCard(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { selectedUnit = unit }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(text = unit.strand.title, style = MaterialTheme.typography.titleMedium)
                                        Spacer(Modifier.height(4.dp))
                                        Text(text = "Sub-strand: ${unit.subStrand.title}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.height(2.dp))
                                        Text(text = "${unit.learningOutcomes.size} Learning Outcomes · ${unit.subStrand.suggestedLessons} Lessons", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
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
        modifier = Modifier
            .fillMaxSize()
            .padding(TusomeSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(TusomeSpacing.md)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("← Back to List") }
                // Publisher text is supplied by the curriculum payload and is not
                // proof of official KICD verification. Show provenance without a
                // trust badge until the API supplies a trusted publication attestation.
                TusomeStatusPill(
                    label = "Source: ${unit.provenance.publisher.ifBlank { "Unspecified" }}",
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(text = unit.strand.title, style = MaterialTheme.typography.headlineSmall)
            Text(text = "Sub-strand: ${unit.subStrand.title}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }

        item {
            TusomeCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Lesson Progress", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (isCompleted) "Completed ✓" else "Tap button when you finish studying this lesson",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isCompleted) materialThemeSecondaryColor() else MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Text(if (isCompleted) "Completed ✓" else "Mark Complete")
                    }
                }
            }
        }

        item {
            TusomeCard(modifier = Modifier.fillMaxWidth()) {
                Text("Plain Explanation & Teaching Seed", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text(unit.tutorGrounding.plainExplanationSeed, style = MaterialTheme.typography.bodyMedium)
            }
        }

        item {
            TusomeCard(modifier = Modifier.fillMaxWidth()) {
                Text("Learning Outcomes", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                unit.learningOutcomes.forEach { outcome ->
                    Text("• $outcome", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(4.dp))
                }
            }
        }

        item {
            TusomeCard(modifier = Modifier.fillMaxWidth()) {
                Text("Key Inquiry Questions (KIQs)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                unit.keyInquiryQuestions.forEach { kiq ->
                    Text("? $kiq", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.height(4.dp))
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TusomeSpacing.lg)) {
                TusomePrimaryButton(text = "Practice Exercises", onClick = onStartPractice, modifier = Modifier.weight(1f))
                TusomeSecondaryButton(text = "Ask AI Tutor", onClick = onAskAiTutor, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun materialThemeSecondaryColor() = MaterialTheme.colorScheme.secondary
