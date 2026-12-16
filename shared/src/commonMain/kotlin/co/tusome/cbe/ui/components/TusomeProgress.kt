package co.tusome.cbe.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import co.tusome.cbe.ui.theme.TusomePalette
import co.tusome.cbe.ui.theme.TusomeShapes
import co.tusome.cbe.ui.theme.TusomeSpacing
import co.tusome.cbe.ui.theme.TusomeTheme

@Composable
fun TusomeStepIndicator(
    currentStep: Int,
    totalSteps: Int,
    stepLabel: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stepLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text("Step $currentStep of $totalSteps", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { currentStep.toFloat() / totalSteps.coerceAtLeast(1) },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(TusomeShapes.extraLarge),
            color = MaterialTheme.colorScheme.primary,
            trackColor = TusomeTheme.colors.softBlueSurface
        )
    }
}

@Composable
fun TusomeSubjectCard(
    subjectName: String,
    lessonCount: Int,
    completedCount: Int,
    isAvailableOffline: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = if (lessonCount > 0) (completedCount.toFloat() / lessonCount).coerceIn(0f, 1f) else 0f
    val icon = when {
        subjectName.contains("Math", ignoreCase = true) -> Icons.Outlined.Calculate
        subjectName.contains("Science", ignoreCase = true) || subjectName.contains("Bio", true) ||
            subjectName.contains("Chem", true) || subjectName.contains("Phys", true) -> Icons.Outlined.Science
        subjectName.contains("Eng", ignoreCase = true) || subjectName.contains("Kisw", true) ||
            subjectName.contains("Lit", true) -> Icons.Outlined.MenuBook
        subjectName.contains("Tech", ignoreCase = true) || subjectName.contains("Comp", true) -> Icons.Outlined.Computer
        subjectName.contains("Art", ignoreCase = true) || subjectName.contains("Music", true) -> Icons.Outlined.Palette
        subjectName.contains("Sport", ignoreCase = true) -> Icons.Outlined.SportsSoccer
        else -> Icons.Outlined.AutoStories
    }

    TusomeCard(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(TusomeShapes.small)
                    .background(TusomeTheme.colors.softBlueSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(subjectName, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(
                    "$completedCount / $lessonCount lessons completed",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TusomeSyncStatusChip(
                state = if (isAvailableOffline) SyncBadgeState.AVAILABLE_OFFLINE else SyncBadgeState.ONLINE_ONLY
            )
        }
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(TusomeShapes.extraLarge)
                .semantics { contentDescription = "$subjectName progress ${(progress * 100).toInt()} percent" },
            color = TusomePalette.SecondaryBlue,
            trackColor = TusomeTheme.colors.neutralSurface
        )
    }
}

data class ChartBarItem(val label: String, val valuePercent: Float, val valueText: String, val color: Color? = null)

@Composable
fun TusomeAccessibleBarChart(
    title: String,
    items: List<ChartBarItem>,
    modifier: Modifier = Modifier
) {
    TusomeCard(modifier = modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(TusomeSpacing.md))
        if (items.isEmpty()) {
            Text(
                "No recorded assessment data yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items.forEach { item ->
                    val fraction = (item.valuePercent / 100f).coerceIn(0f, 1f)
                    val barColor = item.color ?: MaterialTheme.colorScheme.primary
                    Column(
                        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                            contentDescription = "${item.label}: ${item.valueText}"
                        }
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(item.label, style = MaterialTheme.typography.bodyMedium)
                            Text(item.valueText, style = MaterialTheme.typography.labelMedium, color = barColor)
                        }
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(CircleShape)
                                .background(TusomeTheme.colors.neutralSurface)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(barColor)
                            )
                        }
                    }
                }
            }
        }
    }
}
