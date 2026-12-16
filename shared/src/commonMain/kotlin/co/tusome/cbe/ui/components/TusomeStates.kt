package co.tusome.cbe.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import co.tusome.cbe.i18n.Strings
import co.tusome.cbe.ui.theme.LocalAppLanguage
import co.tusome.cbe.ui.theme.TusomeShapes
import co.tusome.cbe.ui.theme.TusomeSpacing
import co.tusome.cbe.ui.theme.TusomeTheme

@Composable
fun TusomeLoadingSkeleton(
    modifier: Modifier = Modifier,
    cardCount: Int = 3
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(TusomeSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(TusomeSpacing.md)
    ) {
        repeat(cardCount) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(TusomeShapes.medium)
                    .background(TusomeTheme.colors.neutralSurface)
            )
        }
    }
}

@Composable
fun TusomeEmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Outlined.Inbox,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(TusomeSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(TusomeShapes.large)
                .background(TusomeTheme.colors.softBlueSurface),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(TusomeSpacing.md))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(TusomeSpacing.xs))
        Text(
            description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(TusomeSpacing.lg))
            TusomePrimaryButton(text = actionLabel, onClick = onAction)
        }
    }
}

@Composable
fun TusomeErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Something went wrong"
) {
    val lang = LocalAppLanguage.current
    Column(
        modifier = modifier.fillMaxWidth().padding(TusomeSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(TusomeShapes.large)
                .background(MaterialTheme.colorScheme.errorContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(Modifier.height(TusomeSpacing.md))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(TusomeSpacing.xs))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(TusomeSpacing.lg))
        TusomePrimaryButton(text = Strings.get("retry", lang), onClick = onRetry, icon = Icons.Outlined.Refresh)
    }
}

@Composable
fun TusomeOfflineBanner(
    modifier: Modifier = Modifier,
    customMessage: String? = null
) {
    val lang = LocalAppLanguage.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = TusomeTheme.colors.warningContainer,
        shape = TusomeShapes.small
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = TusomeTheme.colors.warning, modifier = Modifier.size(18.dp))
            Text(
                text = customMessage ?: Strings.get("offline_banner", lang),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

enum class SyncBadgeState { AVAILABLE_OFFLINE, WAITING_SYNC, SYNCHRONIZED, ONLINE_ONLY }

@Composable
fun TusomeSyncStatusChip(state: SyncBadgeState, modifier: Modifier = Modifier) {
    val lang = LocalAppLanguage.current
    val (label, icon, container, content) = when (state) {
        SyncBadgeState.AVAILABLE_OFFLINE -> Quad(
            Strings.get("available_offline", lang),
            Icons.Outlined.OfflinePin,
            TusomeTheme.colors.successContainer,
            TusomeTheme.colors.success
        )
        SyncBadgeState.WAITING_SYNC -> Quad(
            Strings.get("waiting_sync", lang),
            Icons.Outlined.SyncProblem,
            TusomeTheme.colors.warningContainer,
            TusomeTheme.colors.warning
        )
        SyncBadgeState.SYNCHRONIZED -> Quad(
            Strings.get("synced", lang),
            Icons.Outlined.CloudDone,
            TusomeTheme.colors.infoContainer,
            MaterialTheme.colorScheme.primary
        )
        SyncBadgeState.ONLINE_ONLY -> Quad(
            Strings.get("online_only", lang),
            Icons.Outlined.Wifi,
            TusomeTheme.colors.neutralSurface,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    TusomeStatusPill(label = label, containerColor = container, contentColor = content, icon = icon, modifier = modifier)
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
