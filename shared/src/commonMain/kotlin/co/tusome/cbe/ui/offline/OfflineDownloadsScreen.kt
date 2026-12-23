package co.tusome.cbe.ui.offline

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.tusome.cbe.data.local.CurriculumDao
import co.tusome.cbe.data.remote.ContentSyncService
import co.tusome.cbe.data.remote.ContentSyncStatus
import co.tusome.cbe.data.remote.TusomeApiClient
import co.tusome.cbe.ui.components.TusomeCard
import co.tusome.cbe.ui.components.TusomePrimaryButton
import co.tusome.cbe.ui.theme.TusomeSpacing
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflineDownloadsScreen(onBack: () -> Unit) {
    val curriculumDao: CurriculumDao = koinInject()
    val contentSync: ContentSyncService = koinInject()
    val apiClient: TusomeApiClient = koinInject()
    val scope = rememberCoroutineScope()
    var unitCount by remember { mutableStateOf(0) }
    var isSyncing by remember { mutableStateOf(false) }
    var syncMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        unitCount = curriculumDao.countAll()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Offline Downloads & Storage") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(TusomeSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(TusomeSpacing.md)
        ) {
            TusomeCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Default.CloudDone, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                    Column {
                        Text("Cached Curriculum Units", style = MaterialTheme.typography.titleMedium)
                        Text("$unitCount units available offline in local Room database", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(16.dp))
                TusomePrimaryButton(
                    text = if (isSyncing) "Syncing Content..." else "Sync & Download Latest Units",
                    isLoading = isSyncing,
                    icon = Icons.Default.Sync,
                    onClick = {
                        isSyncing = true
                        syncMessage = null
                        scope.launch {
                            runCatching {
                                contentSync.syncIfNeeded(apiClient)
                                unitCount = curriculumDao.countAll()
                                syncMessage = when (val status = contentSync.status.value) {
                                    is ContentSyncStatus.Complete -> "Curriculum sync complete: ${status.totalCount} published units available."
                                    is ContentSyncStatus.Failed -> status.message
                                    else -> "Curriculum sync status is unavailable."
                                }
                            }.onFailure {
                                syncMessage = "Sync failed. Previously cached curriculum remains available."
                            }
                            isSyncing = false
                        }
                    }
                )
            }

            syncMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
