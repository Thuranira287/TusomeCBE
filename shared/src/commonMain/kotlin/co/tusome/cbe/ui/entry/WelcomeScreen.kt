package co.tusome.cbe.ui.entry

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.tusome.cbe.LearnerContext
import co.tusome.cbe.i18n.AppLanguage
import co.tusome.cbe.i18n.Strings
import co.tusome.cbe.ui.components.TusomeBrandHeader
import co.tusome.cbe.ui.components.TusomeCard
import co.tusome.cbe.ui.theme.LocalAppLanguage
import co.tusome.cbe.ui.theme.TusomeSpacing

@Composable
fun WelcomeScreen(
    resumedLearnerContext: LearnerContext?,
    onResumeLearner: () -> Unit,
    onNewLearner: () -> Unit,
    onTeacherSelected: () -> Unit,
    onGuardianSelected: () -> Unit,
    onAdminSelected: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit
) {
    val lang = LocalAppLanguage.current
    val scrollState = rememberScrollState()
    var showLearnerResumeDialog by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(TusomeSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Language selector top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = lang == AppLanguage.ENGLISH,
                    onClick = { onLanguageChange(AppLanguage.ENGLISH) },
                    label = { Text("English") }
                )
                Spacer(Modifier.width(8.dp))
                FilterChip(
                    selected = lang == AppLanguage.KISWAHILI,
                    onClick = { onLanguageChange(AppLanguage.KISWAHILI) },
                    label = { Text("Kiswahili") }
                )
            }

            Spacer(Modifier.height(TusomeSpacing.lg))
            TusomeBrandHeader(logoSize = 96.dp)

            Spacer(Modifier.height(TusomeSpacing.xxl))

            Text(
                text = if (lang == AppLanguage.KISWAHILI) "Chagua wasifu wako" else "Choose your portal",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(Modifier.height(TusomeSpacing.lg))

            // Learner Card — if session exists, offer resume vs new profile
            RoleCard(
                title = if (lang == AppLanguage.KISWAHILI) "Mwanafunzi (Learner)" else "I am a Learner",
                description = if (lang == AppLanguage.KISWAHILI) "Gundua masomo, mwalimu wa AI, na mazoezi ya CBC (Darasa la 2–12)." else "Explore CBC lessons, AI Tutor, practice exercises, and gamified progress for Grades 2–12.",
                icon = Icons.Default.School,
                onClick = {
                    if (resumedLearnerContext != null) {
                        showLearnerResumeDialog = true
                    } else {
                        onNewLearner()
                    }
                }
            )

            Spacer(Modifier.height(TusomeSpacing.md))

            // Teacher Card
            RoleCard(
                title = if (lang == AppLanguage.KISWAHILI) "Mwalimu (Teacher)" else "I am a Teacher",
                description = if (lang == AppLanguage.KISWAHILI) "Tengeneza mipango ya kazi, simamia mijadala na tathmini." else "Generate Schemes of Work, moderate class discussions, and manage student assessments.",
                icon = Icons.Default.SupervisorAccount,
                onClick = onTeacherSelected
            )

            Spacer(Modifier.height(TusomeSpacing.md))

            // Guardian Card
            RoleCard(
                title = if (lang == AppLanguage.KISWAHILI) "Mzazi / Mlezi (Parent/Guardian)" else "I am a Parent / Guardian",
                description = if (lang == AppLanguage.KISWAHILI) "Fuatilia maendeleo ya mwanafunzi na udhibiti idhini." else "Monitor linked learner progress, review AI summaries, manage consent, and handle subscriptions.",
                icon = Icons.Default.FamilyRestroom,
                onClick = onGuardianSelected
            )

            Spacer(Modifier.height(TusomeSpacing.md))

            // Admin Card
            RoleCard(
                title = if (lang == AppLanguage.KISWAHILI) "Msimamizi (Administrator)" else "Administrator / Staff",
                description = if (lang == AppLanguage.KISWAHILI) "Simamia mtaala, malipo, na kumbukumbu za mfumo." else "Manage curriculum corpus versions, subscription reconciliation, and system audit logs.",
                icon = Icons.Default.AdminPanelSettings,
                onClick = onAdminSelected
            )

            Spacer(Modifier.height(TusomeSpacing.xxl))
        }
    }

    if (showLearnerResumeDialog && resumedLearnerContext != null) {
        AlertDialog(
            onDismissRequest = { showLearnerResumeDialog = false },
            title = { Text("Welcome back, ${resumedLearnerContext.displayHandle}!") },
            text = {
                Text("Would you like to resume your learning session in Grade ${resumedLearnerContext.grade}${resumedLearnerContext.pathway?.let { " (${it.replace("_", " ")})" } ?: ""}, or set up a new learner profile?")
            },
            confirmButton = {
                Button(onClick = {
                    showLearnerResumeDialog = false
                    onResumeLearner()
                }) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Resume Learning")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showLearnerResumeDialog = false
                    onNewLearner()
                }) {
                    Text("Set up New Profile")
                }
            }
        )
    }
}

@Composable
private fun RoleCard(
    title: String,
    description: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    TusomeCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
