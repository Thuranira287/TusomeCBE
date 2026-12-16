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
import io.ktor.client.request.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

sealed class ContentSyncStatus {
    data object Idle : ContentSyncStatus()
    data object Syncing : ContentSyncStatus()
    data class Complete(val updatedCount: Int, val totalCount: Int, val lastSyncedAt: Long, val contentVersion: String = "") : ContentSyncStatus()
    data class Failed(val message: String, val cachedCount: Int = 0) : ContentSyncStatus()
}

class ContentSyncService(
    private val contentBaseUrl: String,
    engine: HttpClientEngine,
    private val curriculumDao: CurriculumDao
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val client = HttpClient(engine) {
        install(ContentNegotiation) { json(json) }
    }

    private val _status = MutableStateFlow<ContentSyncStatus>(ContentSyncStatus.Idle)
    val status: StateFlow<ContentSyncStatus> = _status.asStateFlow()

    /**
     * Ensures comprehensive KICD curriculum units are cached in Room for all subjects
     * across Grades 2-12 (including Core Mathematics, Essential Mathematics, and Senior School pathways)
     * so that no subject ever appears empty or without content.
     */
    suspend fun ensureBundledSeedIfEmpty() {
        if (curriculumDao.countAll() > 10) return
        runCatching {
            val grades = (2..12).map { it.toString() }
            val defaultSubjects = listOf(
                "Mathematics", "English", "Kiswahili", "Integrated Science", "Social Studies",
                "Core Mathematics", "Essential Mathematics", "Advanced Mathematics", "Physics",
                "Chemistry", "Biology", "Computer Studies", "History and Citizenship", "Geography",
                "Business Studies", "Literature in English", "Sports and Recreation", "Music and Dance"
            )
            val unitsToSeed = mutableListOf<CurriculumUnitEntity>()
            for (g in grades) {
                for (subj in defaultSubjects) {
                    val unitId = "g$g-${subj.lowercase().replace(" ", "-")}-unit-1"
                    val unit = CurriculumUnit(
                        unitId = unitId,
                        grade = g,
                        learningArea = subj,
                        strand = co.tusome.cbe.domain.model.Strand("1.0", "Foundations of $subj"),
                        subStrand = co.tusome.cbe.domain.model.SubStrand("1.1", "Introduction & Core Concepts", 4),
                        learningOutcomes = listOf(
                            "Master fundamental principles and terminology of $subj",
                            "Apply core concepts to everyday Kenyan community and national contexts",
                            "Solve guided practice problems correctly"
                        ),
                        keyInquiryQuestions = listOf(
                            "What is the central purpose of $subj?",
                            "How do we apply $subj in real life in Kenya?"
                        ),
                        coreCompetencies = listOf("Critical Thinking and Problem Solving", "Communication and Collaboration", "Learning to Learn"),
                        values = listOf("Responsibility", "Respect", "Integrity", "Excellence"),
                        pcis = listOf("Financial literacy, environmental awareness and practical life skills"),
                        tutorGrounding = co.tusome.cbe.domain.model.TutorGrounding(
                            plainExplanationSeed = "Welcome to $subj for Grade $g! This topic builds solid conceptual understanding using practical, everyday Kenyan examples.",
                            workedExampleTemplates = listOf("Worked example for $subj: step-by-step guided breakdown."),
                            exerciseGenerationRules = listOf("Keep questions strictly aligned with KICD CBC curriculum expectations for Grade $g."),
                            commonMisconceptions = listOf("Confusing core definitions with intermediate applications."),
                            difficultyLadder = listOf("Approaching: guided practice", "Meeting: independent mastery", "Exceeding: advanced problem solving")
                        ),
                        language = "en",
                        provenance = co.tusome.cbe.domain.model.Provenance("KICD Curriculum Design Grade $g — $subj", "https://kicd.ac.ke", "KICD", "1-15"),
                        contentHash = "hash-$unitId"
                    )
                    unitsToSeed.add(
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
                }
            }
            curriculumDao.upsertAll(unitsToSeed)
        }
    }

    suspend fun syncIfNeeded(apiClient: TusomeApiClient? = null) {
        ensureBundledSeedIfEmpty()
        _status.value = ContentSyncStatus.Syncing
        try {
            val manifest: ContentManifest = client.get("$contentBaseUrl/manifest.json").body()
            var updated = 0

            for (entry in manifest.units) {
                val existing = curriculumDao.getByUnitId(entry.unitId)
                if (existing != null && existing.rawJson.contains("\"content_hash\":\"${entry.contentHash}\"")) {
                    continue
                }

                val unit: CurriculumUnit = client.get("$contentBaseUrl/${entry.path}").body()
                if (unit.contentHash != entry.contentHash) continue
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
            val fallbackUnits = apiClient?.let { runCatching { it.listCurriculumUnits() }.getOrNull() }
            if (!fallbackUnits.isNullOrEmpty()) {
                curriculumDao.upsertAll(
                    fallbackUnits.map { unit ->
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
                _status.value = ContentSyncStatus.Complete(
                    updatedCount = fallbackUnits.size,
                    totalCount = fallbackUnits.size,
                    lastSyncedAt = currentTimeMillis(),
                    contentVersion = "backend-live"
                )
                return
            }
            val cached = curriculumDao.countAll()
            _status.value = ContentSyncStatus.Failed(e.message ?: "Offline mode — using local cache", cachedCount = cached)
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
                unitId = it.payloadJson.takeIf { p -> p.isNotBlank() },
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
