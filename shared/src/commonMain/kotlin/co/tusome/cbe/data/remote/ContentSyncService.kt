package co.tusome.cbe.data.remote

import co.tusome.cbe.data.local.CurriculumDao
import co.tusome.cbe.data.local.CurriculumUnitEntity
import co.tusome.cbe.data.local.PendingSyncDao
import co.tusome.cbe.domain.model.CurriculumUnit
import co.tusome.cbe.platform.currentTimeMillis
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.request.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

sealed class ContentSyncStatus {
    data object Idle : ContentSyncStatus()
    data object Syncing : ContentSyncStatus()
    data class Complete(val updatedCount: Int, val totalCount: Int, val lastSyncedAt: Long, val contentVersion: String = "") : ContentSyncStatus()
    data class Failed(val message: String, val cachedCount: Int = 0, val accessDenied: Boolean = false) : ContentSyncStatus()
}

class ContentSyncService(
    private val contentBaseUrl: String,
    engine: HttpClientEngine,
    private val curriculumDao: CurriculumDao,
    private val authoredLessonDao: co.tusome.cbe.data.local.AuthoredLessonDao
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val client = HttpClient(engine) {
        install(ContentNegotiation) { json(json) }
    }

    private val _status = MutableStateFlow<ContentSyncStatus>(ContentSyncStatus.Idle)
    val status: StateFlow<ContentSyncStatus> = _status.asStateFlow()

    suspend fun syncIfNeeded(apiClient: TusomeApiClient? = null) {
        _status.value = ContentSyncStatus.Syncing
        try {
            if (apiClient != null) {
                val backendResult = runCatching { apiClient.listCurriculumUnits() }
                if (backendResult.isSuccess) {
                    val publishedUnits = backendResult.getOrThrow().filter { it.isPublishedEligible() }
                    curriculumDao.clearAll()
                    if (publishedUnits.isNotEmpty()) {
                        curriculumDao.upsertAll(
                            publishedUnits.map { unit ->
                                CurriculumUnitEntity(
                                    unitId = unit.unitId,
                                    grade = unit.grade,
                                    learningArea = unit.learningArea,
                                    strandTitle = unit.strand.title,
                                    subStrandTitle = unit.subStrand.title,
                                    pathway = unit.seniorSchoolPathway,
                                    isCompulsoryCore = unit.seniorSchoolCompulsoryCore,
                                    rawJson = json.encodeToString(CurriculumUnit.serializer(), unit),
                                    syncedAt = currentTimeMillis()
                                )
                            }
                        )
                    }
                    _status.value = ContentSyncStatus.Complete(
                        updatedCount = publishedUnits.size,
                        totalCount = publishedUnits.size,
                        lastSyncedAt = currentTimeMillis(),
                        contentVersion = "backend-live"
                    )
                    return
                }

                val failure = backendResult.exceptionOrNull()
                val status = (failure as? ClientRequestException)?.response?.status?.value
                if (status in setOf(401, 402, 403)) {
                    curriculumDao.clearAll()
                    authoredLessonDao.clearAll()
                    _status.value = ContentSyncStatus.Failed(
                        message = when (status) {
                            401 -> "Sign in to access curriculum content."
                            402 -> "Your subscription is required to access curriculum content."
                            else -> "This account is not authorized to access curriculum content."
                        },
                        cachedCount = 0,
                        accessDenied = true
                    )
                    return
                }

                _status.value = ContentSyncStatus.Failed(
                    message = "Curriculum sync is unavailable. Existing offline content has been preserved.",
                    cachedCount = curriculumDao.countAll()
                )
                return
            }

            if (contentBaseUrl.isBlank()) {
                _status.value = ContentSyncStatus.Failed(
                    message = "Static curriculum content distribution is not configured.",
                    cachedCount = curriculumDao.countAll()
                )
                return
            }

            val manifest: ContentManifest = client.get("$contentBaseUrl/manifest.json").body()
            val activeUnitIds = manifest.units.map { it.unitId }.toSet()
            curriculumDao.getAll()
                .filterNot { it.unitId in activeUnitIds }
                .forEach { curriculumDao.deleteByUnitId(it.unitId) }
            var updated = 0

            for (entry in manifest.units) {
                val existing = curriculumDao.getByUnitId(entry.unitId)
                val cachedUnit = existing?.let {
                    runCatching { json.decodeFromString(CurriculumUnit.serializer(), it.rawJson) }.getOrNull()
                }
                if (cachedUnit != null && cachedUnit.contentHash == entry.contentHash && cachedUnit.isPublishedEligible()) {
                    continue
                }
                if (existing != null) curriculumDao.deleteByUnitId(entry.unitId)

                val unit: CurriculumUnit = client.get("$contentBaseUrl/${entry.path}").body()
                if (unit.contentHash != entry.contentHash || !unit.isPublishedEligible()) continue
                curriculumDao.upsertAll(
                    listOf(
                        CurriculumUnitEntity(
                            unitId = unit.unitId,
                            grade = unit.grade,
                            learningArea = unit.learningArea,
                            strandTitle = unit.strand.title,
                            subStrandTitle = unit.subStrand.title,
                            pathway = unit.seniorSchoolPathway,
                            isCompulsoryCore = unit.seniorSchoolCompulsoryCore,
                            rawJson = json.encodeToString(CurriculumUnit.serializer(), unit),
                            syncedAt = currentTimeMillis()
                        )
                    )
                )
                updated++
            }

            _status.value = ContentSyncStatus.Complete(
                updatedCount = updated,
                totalCount = manifest.units.size,
                lastSyncedAt = currentTimeMillis(),
                contentVersion = manifest.contentVersion
            )
        } catch (e: Exception) {
            val cached = curriculumDao.countAll()
            _status.value = ContentSyncStatus.Failed(
                e.message ?: "Offline mode — using local cache",
                cachedCount = cached
            )
        }
    }

    suspend fun flushPendingSync(pendingSyncDao: PendingSyncDao, apiClient: TusomeApiClient): Int {
        val pending = pendingSyncDao.allPending()
        if (pending.isEmpty() || apiClient.sessionToken.isNullOrBlank()) return 0
        val batch = pending.map {
            SyncEventItem(
                eventId = it.eventId,
                learnerProfileId = it.learnerProfileId,
                eventType = it.eventType,
                unitId = runCatching {
                    json.parseToJsonElement(it.payloadJson).jsonObject["unitId"]?.jsonPrimitive?.content
                }.getOrNull(),
                createdAt = it.createdAt
            )
        }
        return try {
            val response = apiClient.syncOfflineEvents(batch)
            (response.acceptedEventIds + response.skippedDuplicateIds).forEach { id ->
                pendingSyncDao.markSynced(id)
            }
            response.acceptedEventIds.size
        } catch (_: Exception) {
            pending.forEach { pendingSyncDao.incrementRetry(it.eventId) }
            0
        }
    }
}
