package co.tusome.cbe.ui.discussion

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.koin.compose.koinInject

/**
 * enrolledSubjects: for Senior School (Grade 10+), this is the calling learner's
 * compulsory core + their locked pathway electives — see LearnerContext.enrolledSubjects()
 * in App.kt. Passing a non-empty list constrains the new-thread subject picker to a
 * dropdown of ONLY those subjects, so e.g. a Grade 10 STEM learner can't post under
 * "Fine Art" (a subject they aren't even taking). For grades 2-9, pass an empty list —
 * the picker falls back to free text, since the exact subject set for a grade varies by
 * what's been ingested into the curriculum corpus rather than a fixed list here.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadListScreen(grade: String, enrolledSubjects: List<String> = emptyList(), onOpenThread: (threadId: String) -> Unit) {
    val viewModel: ThreadListViewModel = koinInject()
    val state by viewModel.state.collectAsState()
    var showNewThreadDialog by remember { mutableStateOf(false) }

    LaunchedEffect(grade) { viewModel.load(grade) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Grade $grade Discussions") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showNewThreadDialog = true }) { Text("+") }
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(8.dp)) }
            if (state.isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                LazyColumn(Modifier.padding(horizontal = 12.dp)) {
                    items(state.threads) { thread ->
                        Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Column(Modifier.padding(12.dp).fillMaxWidth()) {
                                Text(thread.title, style = MaterialTheme.typography.titleSmall)
                                Text(thread.subject, style = MaterialTheme.typography.labelSmall)
                                Text("${thread.messageCount} replies · started by ${thread.authorHandle}", style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = { onOpenThread(thread.threadId) }) { Text("Open") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewThreadDialog) {
        NewThreadDialog(
            enrolledSubjects = enrolledSubjects,
            onDismiss = { showNewThreadDialog = false },
            onCreate = { subject, title, message ->
                viewModel.createThread(subject, title, message) { threadId ->
                    showNewThreadDialog = false
                    onOpenThread(threadId)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewThreadDialog(
    enrolledSubjects: List<String>,
    onDismiss: () -> Unit,
    onCreate: (subject: String, title: String, message: String) -> Unit
) {
    var subject by remember { mutableStateOf(enrolledSubjects.firstOrNull() ?: "") }
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var subjectMenuExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Start a new discussion") },
        text = {
            Column {
                if (enrolledSubjects.isNotEmpty()) {
                    // Senior School — constrained to this learner's actual enrolled subjects
                    ExposedDropdownMenuBox(expanded = subjectMenuExpanded, onExpandedChange = { subjectMenuExpanded = it }) {
                        OutlinedTextField(
                            value = subject, onValueChange = {}, readOnly = true,
                            label = { Text("Subject (your enrolled subjects)") },
                            modifier = Modifier.fillMaxWidth().menuAnchor()
                        )
                        ExposedDropdownMenu(expanded = subjectMenuExpanded, onDismissRequest = { subjectMenuExpanded = false }) {
                            enrolledSubjects.forEach { s ->
                                DropdownMenuItem(text = { Text(s) }, onClick = { subject = s; subjectMenuExpanded = false })
                            }
                        }
                    }
                } else {
                    // Grades 2-9 — free text, since the exact subject set per grade
                    // varies by what's been ingested, not a fixed list here.
                    OutlinedTextField(subject, { subject = it }, label = { Text("Subject") }, modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(message, { message = it }, label = { Text("Your idea") }, modifier = Modifier.fillMaxWidth())
                Text("Your post will be checked before others can see it.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { Button(onClick = { onCreate(subject, title, message) }) { Text("Post") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
