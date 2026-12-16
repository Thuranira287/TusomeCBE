package co.tusome.cbe.ui.teacher

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.tusome.cbe.domain.model.SchemeOfWork
import co.tusome.cbe.domain.model.SchemeOfWorkEntry
import co.tusome.cbe.platform.saveTextFile
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * SCOPE NOTE, same shape as Dashboard's: this assumes an already-identified teacher —
 * there's no teacher-specific auth/role gate yet (see PRE_PUBLISH_CHECKLIST.md's auth
 * gap). Reachable for now as a standalone entry point, not wired into the
 * learner-facing bottom nav in App.kt — a teacher tool showing up in a child's
 * navigation would be its own mistake to avoid.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SchemeOfWorkScreen() {
    val viewModel: SchemeOfWorkViewModel = koinInject()
    val state by viewModel.state.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    var exportStatus by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { viewModel.loadGrades() }

    Scaffold(topBar = { TopAppBar(title = { Text("Scheme of Work Generator") }) }) { padding ->
        Column(Modifier.padding(padding).padding(16.dp).fillMaxSize()) {

            SelectionRow("Grade", state.availableGrades, state.selectedGrade) { viewModel.selectGrade(it) }
            if (state.selectedGrade != null) {
                SelectionRow("Subject", state.availableSubjects, state.selectedSubject) { viewModel.selectSubject(it) }
            }
            if (state.selectedSubject != null) {
                Text("Strand (optional — leave unselected for every strand)", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    FilterChip(selected = state.selectedStrand == null, onClick = { viewModel.selectStrand(null) }, label = { Text("All strands") })
                    state.availableStrands.forEach { strand ->
                        FilterChip(selected = state.selectedStrand == strand, onClick = { viewModel.selectStrand(strand) }, label = { Text(strand) })
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = state.term, onValueChange = viewModel::setTerm,
                    label = { Text("Term (e.g. Term 2 2026)") }, modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = state.weeks.toString(),
                    onValueChange = { it.toIntOrNull()?.let(viewModel::setWeeks) },
                    label = { Text("Weeks") }, modifier = Modifier.width(100.dp)
                )
                OutlinedTextField(
                    value = state.lessonsPerWeek.toString(),
                    onValueChange = { it.toIntOrNull()?.let(viewModel::setLessonsPerWeek) },
                    label = { Text("Lessons/wk") }, modifier = Modifier.width(110.dp)
                )
            }
            Text(
                "Term length varies by school calendar and by candidate-class assessment " +
                "windows (Grade 6, Grade 9) — confirm actual teaching weeks against your " +
                "school's calendar rather than assuming a fixed number.",
                style = MaterialTheme.typography.bodySmall
            )

            Spacer(Modifier.height(12.dp))
            Button(
                enabled = state.selectedGrade != null && state.selectedSubject != null && !state.isLoading,
                onClick = { viewModel.generate() }
            ) { Text(if (state.isLoading) "Generating..." else "Generate scheme") }

            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }

            state.generatedScheme?.let { scheme ->
                Spacer(Modifier.height(16.dp))
                scheme.capacityWarning?.let {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Text(it, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("${scheme.entries.size} lessons generated", style = MaterialTheme.typography.titleSmall)
                    Button(onClick = {
                        coroutineScope.launch {
                            val csv = schemeToCsv(scheme)
                            val filename = "scheme_${scheme.grade}_${scheme.subject}.csv".replace(" ", "_")
                            exportStatus = saveTextFile(filename, csv) ?: "Export failed — try again."
                        }
                    }) { Text("Export CSV") }
                }
                exportStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

                LazyColumn(Modifier.weight(1f).padding(top = 8.dp)) {
                    items(scheme.entries) { entry -> SchemeEntryCard(entry) }
                }
            }
        }
    }
}

@Composable
private fun SelectionRow(label: String, options: List<String>, selected: String?, onSelect: (String) -> Unit) {
    Text(label, style = MaterialTheme.typography.labelMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp)) {
        options.forEach { option ->
            FilterChip(selected = selected == option, onClick = { onSelect(option) }, label = { Text(option) })
        }
    }
}

@Composable
private fun SchemeEntryCard(entry: SchemeOfWorkEntry) {
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text("Week ${entry.week}, Lesson ${entry.lessonInWeek} (overall #${entry.overallLessonNumber})", style = MaterialTheme.typography.titleSmall)
            Text("${entry.strand} / ${entry.subStrand}", style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(4.dp))
            entry.specificLearningOutcomes.forEach { Text("• By the end of the lesson, the learner should be able to: $it", style = MaterialTheme.typography.bodySmall) }
            Text("KIQ: ${entry.keyInquiryQuestion}", style = MaterialTheme.typography.bodySmall)
            Text("Experience: ${entry.learningExperience}", style = MaterialTheme.typography.bodySmall)
            Text("Resources: ${entry.learningResources}", style = MaterialTheme.typography.bodySmall)
            Text("Assessment: ${entry.assessmentMethods}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun schemeToCsv(scheme: SchemeOfWork): String {
    val header = "Week,Lesson,Strand,Sub-Strand,Specific Learning Outcomes,Key Inquiry Question,Learning Experience,Learning Resources,Assessment Methods,Reflection"
    fun esc(s: String) = "\"${s.replace("\"", "\"\"")}\""
    val rows = scheme.entries.joinToString("\n") { e ->
        listOf(
            e.week.toString(), e.lessonInWeek.toString(), esc(e.strand), esc(e.subStrand),
            esc(e.specificLearningOutcomes.joinToString("; ")), esc(e.keyInquiryQuestion),
            esc(e.learningExperience), esc(e.learningResources), esc(e.assessmentMethods), esc(e.reflection)
        ).joinToString(",")
    }
    return "$header\n$rows"
}
