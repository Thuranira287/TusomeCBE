package co.tusome.cbe.ui.curriculum

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.tusome.cbe.data.local.AuthoredLessonDao
import co.tusome.cbe.domain.model.AuthoredLesson
import co.tusome.cbe.domain.model.isEligibleForLearner
import co.tusome.cbe.ui.components.TusomeCard
import kotlinx.serialization.json.Json
import org.koin.compose.koinInject

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AuthoredLessonScreen(
    grade: String,
    learningArea: String,
    onBack: () -> Unit
) {
    val lessonDao: AuthoredLessonDao = koinInject()
    var lessons by remember { mutableStateOf<List<AuthoredLesson>>(emptyList()) }
    var selectedLesson by remember { mutableStateOf<AuthoredLesson?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(grade, learningArea) {
        isLoading = true
        lessons = runCatching {
            lessonDao.getForGradeAndLearningArea(grade.filter(Char::isDigit), learningArea)
                .mapNotNull { entity ->
                    runCatching {
                        Json.decodeFromString<AuthoredLesson>(entity.contentJson)
                    }.getOrNull()
                }
                .filter { it.isEligibleForLearner() }
                .sortedBy { it.sequence }
        }.getOrDefault(emptyList())
        isLoading = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(selectedLesson?.topic ?: "${learningArea} · Grade ${grade}") },
                navigationIcon = {
                    TextButton(onClick = { if (selectedLesson == null) onBack() else selectedLesson = null }) {
                        Text("Back")
                    }
                }
            )
        }
    ) { padding ->
        if (selectedLesson == null) {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Lessons", style = MaterialTheme.typography.headlineSmall)
                if (isLoading) {
                    CircularProgressIndicator()
                } else if (lessons.isEmpty()) {
                    TusomeCard(modifier = Modifier.fillMaxWidth()) {
                        Text("No reviewed lessons are available for this learning area yet.")
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(lessons, key = { it.lessonId }) { lesson ->
                            Card(
                                onClick = { selectedLesson = lesson },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(16.dp)) {
                                    Text(lesson.topic, style = MaterialTheme.typography.titleMedium)
                                    Text("${lesson.estimatedMinutes} minutes", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            AuthoredLessonReader(lesson = selectedLesson!!, modifier = Modifier.padding(padding))
        }
    }
}

@Composable
private fun AuthoredLessonReader(lesson: AuthoredLesson, modifier: Modifier = Modifier) {
    var revealedAnswers by remember(lesson.lessonId) { mutableStateOf(setOf<String>()) }
    LazyColumn(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(lesson.topic, style = MaterialTheme.typography.headlineSmall)
            Text("${lesson.learningArea} · Grade ${lesson.grade} · ${lesson.estimatedMinutes} min", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(12.dp))
            Text("What you will learn", style = MaterialTheme.typography.titleMedium)
            lesson.learningIntentions.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
            Spacer(Modifier.height(8.dp))
            Text("You will know you can do it when", style = MaterialTheme.typography.titleMedium)
            lesson.successCriteria.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
        }
        if (lesson.keyVocabulary.isNotEmpty()) {
            item {
                Text("Key words", style = MaterialTheme.typography.titleMedium)
                lesson.keyVocabulary.forEach { word ->
                    Text("${word.term}: ${word.meaning}", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        items(lesson.sections, key = { "${lesson.lessonId}-${it.sectionType}-${it.heading}" }) { section ->
            TusomeCard(modifier = Modifier.fillMaxWidth()) {
                Text(section.heading, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(section.body, style = MaterialTheme.typography.bodyMedium)
            }
        }
        item { Text("Check your understanding", style = MaterialTheme.typography.titleLarge) }
        items(lesson.practiceQuestions, key = { it.questionId }) { question ->
            TusomeCard(modifier = Modifier.fillMaxWidth()) {
                Text(question.prompt, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                if (question.questionId in revealedAnswers) {
                    Text("Answer: ${question.expectedAnswer}", style = MaterialTheme.typography.bodyMedium)
                    Text(question.explanation, style = MaterialTheme.typography.bodySmall)
                } else {
                    Button(onClick = { revealedAnswers = revealedAnswers + question.questionId }) {
                        Text("Reveal answer")
                    }
                }
            }
        }
    }
}
