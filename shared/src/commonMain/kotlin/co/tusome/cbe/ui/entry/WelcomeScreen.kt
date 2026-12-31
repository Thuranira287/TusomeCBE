package co.tusome.cbe.ui.entry

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.tusome.cbe.LearnerContext
import co.tusome.cbe.i18n.AppLanguage
import co.tusome.cbe.ui.components.TusomeBrandHeader
import co.tusome.cbe.ui.components.TusomeCard
import co.tusome.cbe.ui.components.TusomeStatusPill
import co.tusome.cbe.ui.theme.LocalAppLanguage
import co.tusome.cbe.ui.theme.TusomePalette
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
    val isSwahili = lang == AppLanguage.KISWAHILI

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(scrollState).padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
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

            Spacer(Modifier.height(24.dp))
            TusomeBrandHeader(logoSize = 88.dp)
            Spacer(Modifier.height(26.dp))

            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        TusomeStatusPill(
                            label = if (isSwahili) "Jifunze. Kua. Fanikiwa." else "LEARN • GROW • THRIVE",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isSwahili) "Karibu Tusome" else "Learning starts here.",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = if (isSwahili) "Chagua lango lako ili kuendelea." else "Choose your portal to continue to your learning space.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    RoleCard(
                        title = if (isSwahili) "Mwanafunzi" else "Learner",
                        description = if (isSwahili) "Gundua masomo, mwalimu wa AI na mazoezi ya CBC." else "Explore CBC lessons, your AI Tutor and engaging practice for Grades 2–12.",
                        icon = Icons.Default.School,
                        accent = TusomePalette.PrimaryBlue,
                        featured = true,
                        onClick = {
                            if (resumedLearnerContext != null) showLearnerResumeDialog = true
                            else onNewLearner()
                        }
                    )
                    RoleCard(
                        title = if (isSwahili) "Mwalimu" else "Teacher",
                        description = if (isSwahili) "Panga kazi za masomo na simamia tathmini." else "Plan learning, manage assessments and support your classes.",
                        icon = Icons.Default.SupervisorAccount,
                        accent = TusomePalette.Teal,
                        onClick = onTeacherSelected
                    )
                    RoleCard(
                        title = if (isSwahili) "Mzazi / Mlezi" else "Parent / Guardian",
                        description = if (isSwahili) "Fuatilia maendeleo na mahitaji ya mwanafunzi." else "Follow learner progress, review updates and manage consent.",
                        icon = Icons.Default.FamilyRestroom,
                        accent = Color(0xFF8B5CF6),
                        onClick = onGuardianSelected
                    )
                    RoleCard(
                        title = if (isSwahili) "Msimamizi" else "Administrator / Staff",
                        description = if (isSwahili) "Simamia mtaala na shughuli za mfumo." else "Manage curriculum, subscriptions and system operations.",
                        icon = Icons.Default.AdminPanelSettings,
                        accent = Color(0xFF64748B),
                        onClick = onAdminSelected
                    )
                }
            }

            Spacer(Modifier.height(22.dp))
            Text(
                text = if (isSwahili) "Jukwaa la kujifunza la Tusome CBE" else "Tusome CBE • Your learning companion",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(TusomeSpacing.lg))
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
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Resume Learning")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showLearnerResumeDialog = false
                    onNewLearner()
                }) { Text("Set up New Profile") }
            }
        )
    }
}

@Composable
private fun RoleCard(
    title: String,
    description: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    featured: Boolean = false
) {
    TusomeCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        containerColor = if (featured) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f) else MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = MaterialTheme.shapes.medium,
                color = accent.copy(alpha = 0.12f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                Icons.Default.ArrowForward,
                contentDescription = "Open $title",
                tint = if (featured) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}
