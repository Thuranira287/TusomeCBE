package co.tusome.cbe.ui.onboarding

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.tusome.cbe.domain.model.SeniorSchoolCurriculum
import co.tusome.cbe.domain.model.SeniorSchoolPathway
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(onComplete: (learnerProfileId: String, grade: String, pathway: String?, electives: List<String>, language: String, displayHandle: String) -> Unit) {
    val viewModel: OnboardingViewModel = koinInject()
    val state by viewModel.state.collectAsState()

    LaunchedEffect(Unit) { viewModel.loadExistingProfile() }

    LaunchedEffect(state.completedProfileId) {
        state.completedProfileId?.let {
            onComplete(it, state.grade, state.selectedPathway?.name, state.selectedElectives, state.language, state.displayHandle)
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Welcome to Tusome") }) }) { padding ->
        Column(Modifier.padding(padding).padding(16.dp).fillMaxSize()) {
            state.error?.let { err ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Setup Error", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onErrorContainer)
                        Spacer(Modifier.height(4.dp))
                        Text(err, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }

            when (state.step) {
                OnboardingStep.CHOOSE_HANDLE -> ChooseHandleStep(state.displayHandle, viewModel::setHandle) {}
                OnboardingStep.CHOOSE_GRADE -> {}
                OnboardingStep.CHOOSE_PATHWAY -> ChoosePathwayStep(viewModel::choosePathway)
                OnboardingStep.CONFIRM -> ConfirmStep(state, viewModel::submit, viewModel::submit)
            }

            if (state.step == OnboardingStep.CHOOSE_HANDLE) {
                Spacer(Modifier.height(16.dp))
                Text("Language / Lugha", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = state.language == "en", onClick = { viewModel.setLanguage("en") }, label = { Text("English") })
                    FilterChip(selected = state.language == "sw", onClick = { viewModel.setLanguage("sw") }, label = { Text("Kiswahili") })
                }
                Spacer(Modifier.height(16.dp))
                Text(if (state.language == "sw") "Uko darasa gani?" else "What's your grade?", style = MaterialTheme.typography.titleMedium)
                GradePicker(onSelect = viewModel::setGrade)
            }
        }
    }
}

@Composable
private fun ChooseHandleStep(handle: String, onChange: (String) -> Unit, onNext: () -> Unit) {
    Text("Pick a nickname other learners will see", style = MaterialTheme.typography.titleMedium)
    Text(
        "This isn't your real name — it's how you'll show up in discussions and the leaderboard.",
        style = MaterialTheme.typography.bodySmall
    )
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(value = handle, onValueChange = onChange, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun GradePicker(onSelect: (String) -> Unit) {
    val grades = (1..12).map { it.toString() }
    LazyColumn(Modifier.heightIn(max = 300.dp)) {
        items(grades) { grade ->
            OutlinedButton(onClick = { onSelect(grade) }, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                Text(if (grade.toInt() >= 10) "Grade $grade (Senior School)" else "Grade $grade")
            }
        }
    }
}

@Composable
private fun ChoosePathwayStep(
    onChoose: (SeniorSchoolPathway, List<String>) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var selectedPathway by remember { mutableStateOf<SeniorSchoolPathway?>(null) }

    val chosenSubjectIds = remember { mutableStateListOf<String>() }

    val allCatalogue = SeniorSchoolCurriculum.electiveCatalogue
    val categories = listOf(
        "All",
        "Languages",
        "Sciences",
        "Humanities",
        "Arts",
        "Technical"
    )

    val pathways = listOf(
        SeniorSchoolPathway.STEM,
        SeniorSchoolPathway.SOCIAL_SCIENCES,
        SeniorSchoolPathway.ARTS_AND_SPORTS_SCIENCE
    )

    fun pathwayLabel(pathway: SeniorSchoolPathway): String =
        when (pathway) {
            SeniorSchoolPathway.STEM -> "STEM"
            SeniorSchoolPathway.SOCIAL_SCIENCES -> "Social Sciences"
            SeniorSchoolPathway.ARTS_AND_SPORTS_SCIENCE -> "Arts and Sports Science"
            SeniorSchoolPathway.TECHNICAL -> "Technical Studies"
            SeniorSchoolPathway.GENERAL -> "General"
        }

    val filtered = allCatalogue.filter { subject ->
        (selectedCategory == "All" ||
                subject.category.equals(selectedCategory, ignoreCase = true)) &&
                (
                        searchQuery.isBlank() ||
                                subject.name.contains(searchQuery, ignoreCase = true) ||
                                subject.description.contains(searchQuery, ignoreCase = true)
                        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            "Build Your Senior School Subject Combination",
            style = MaterialTheme.typography.titleMedium
        )

        Spacer(Modifier.height(8.dp))

        Text(
            "First select your Senior School pathway, then choose the subjects you are taking.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(12.dp))

        Text(
            "1. Select your pathway",
            style = MaterialTheme.typography.titleSmall
        )

        Spacer(Modifier.height(6.dp))

        pathways.forEach { pathway ->
            val selected = selectedPathway == pathway

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .clickable {
                        selectedPathway = pathway
                    },
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selected,
                        onClick = {
                            selectedPathway = pathway
                        }
                    )

                    Text(
                        pathwayLabel(pathway),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Text(
            "2. Select your subjects",
            style = MaterialTheme.typography.titleSmall
        )

        Spacer(Modifier.height(6.dp))

        selectedPathway?.let { pathway ->
            val coreNames = SeniorSchoolCurriculum.coreSubjectsFor(pathway).joinToString(", ") { it.name }
            Text(
                "Compulsory core (included automatically): $coreNames",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
        Text(
            "Choose exactly three electives. At least two must be from your selected pathway; one may be from another pathway.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(6.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text("Search subjects...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEach { category ->
                FilterChip(
                    selected = selectedCategory == category,
                    onClick = {
                        selectedCategory = category
                    },
                    label = { Text(category) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Text(
            "Selected: ${chosenSubjectIds.size} subjects",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.height(4.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered) { subject ->
                    val checked = chosenSubjectIds.contains(subject.id)

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (checked) {
                                    chosenSubjectIds.remove(subject.id)
                                } else if (chosenSubjectIds.size < 3) {
                                    chosenSubjectIds.add(subject.id)
                                }
                            },
                        colors = CardDefaults.cardColors(
                            containerColor = if (checked) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(12.dp)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        subject.name,
                                        style = MaterialTheme.typography.titleSmall
                                    )

                                    Surface(
                                        shape = MaterialTheme.shapes.extraSmall,
                                        color = if (subject.isCore) {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        }
                                    ) {
                                        Text(
                                            text = if (subject.isCore) {
                                                "Core"
                                            } else {
                                                subject.category
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(
                                                horizontal = 6.dp,
                                                vertical = 2.dp
                                            )
                                        )
                                    }

                                    if (!subject.hasContent) {
                                        Surface(
                                            shape = MaterialTheme.shapes.extraSmall,
                                            color = MaterialTheme.colorScheme.errorContainer
                                        ) {
                                            Text(
                                                "Coming Soon",
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(
                                                    horizontal = 6.dp,
                                                    vertical = 2.dp
                                                ),
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(2.dp))

                                Text(
                                    subject.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    if (isChecked) {
                                        if (!chosenSubjectIds.contains(subject.id) && chosenSubjectIds.size < 3) {
                                            chosenSubjectIds.add(subject.id)
                                        }
                                    } else {
                                        chosenSubjectIds.remove(subject.id)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Button(
            enabled = selectedPathway != null && chosenSubjectIds.size == 3,
            onClick = {
                selectedPathway?.let { pathway ->
                    onChoose(pathway, chosenSubjectIds.toList())
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Confirm Selection (${chosenSubjectIds.size} subjects)")
        }
    }
}

@Composable
private fun ConfirmStep(state: OnboardingUiState, onSubmit: () -> Unit, onRetry: () -> Unit) {
    val displayName = state.displayHandle.ifBlank { "Learner" }
    Text("Ready to start learning, $displayName?", style = MaterialTheme.typography.titleMedium)
    Text("Grade ${state.grade} · Learner-Driven Subject Selection")
    if (state.selectedElectives.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        Text("Selected Subjects (${state.selectedElectives.size}): ${state.selectedElectives.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Spacer(Modifier.height(16.dp))

    if (state.error != null) {
        Button(onClick = onRetry) {
            Text("Retry Setup")
        }
    } else {
        Button(enabled = !state.isSubmitting, onClick = onSubmit) {
            Text(if (state.isSubmitting) "Setting up..." else "Start learning")
        }
    }
}
