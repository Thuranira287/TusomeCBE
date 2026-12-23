package co.tusome.cbe.data.remote

import co.tusome.cbe.data.local.AuthoredLessonDao
import co.tusome.cbe.data.local.AuthoredLessonEntity
import co.tusome.cbe.domain.model.AuthoredLesson
import co.tusome.cbe.domain.model.isEligibleForLearner
import co.tusome.cbe.platform.currentTimeMillis
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class AuthoredLessonManifest(
    @SerialName("schema_version") val schemaVersion: Int,
    @SerialName("content_version") val contentVersion: String,
    val lessons: List<AuthoredLessonManifestEntry>
)

@Serializable
data class AuthoredLessonManifestEntry(
    @SerialName("lesson_id") val lessonId: String,
    val grade: String,
    @SerialName("learning_area") val learningArea: String,
    @SerialName("content_hash") val contentHash: String,
    val path: String
)

sealed class AuthoredLessonSyncResult {
    data object Idle : AuthoredLessonSyncResult()
    data object Syncing : AuthoredLessonSyncResult()
    data class Complete(val updatedCount: Int, val availableCount: Int, val contentVersion: String) : AuthoredLessonSyncResult()
    data class Failed(val message: String, val cachedCount: Int) : AuthoredLessonSyncResult()
}

class AuthoredLessonSyncService(
    contentBaseUrl: String,
    engine: HttpClientEngine,
    private val lessonDao: AuthoredLessonDao
) {
    private val baseUrl = contentBaseUrl.trimEnd('/')
    private val json = Json { ignoreUnknownKeys = true }
    private val client = HttpClient(engine) {
        install(ContentNegotiation) { json(json) }
    }

    suspend fun sync(): AuthoredLessonSyncResult {
        if (baseUrl.isBlank()) {
            return AuthoredLessonSyncResult.Failed(
                "Lesson content distribution is not configured.",
                cachedCount = lessonDao.countAll()
            )
        }

        return try {
            val manifest: AuthoredLessonManifest =
                client.get("$baseUrl/authored-lessons/manifest.json").body()

            require(manifest.schemaVersion == 1)
            require(manifest.contentVersion.matches(Regex("[0-9a-f]{64}")))
            require(manifest.lessons.map { it.lessonId }.distinct().size == manifest.lessons.size)

            val downloaded = manifest.lessons.map { entry ->
                require(entry.path.matches(Regex("^[a-z0-9][a-z0-9-]{2,119}\\.json$")))
                require(entry.lessonId.matches(Regex("^[a-z0-9][a-z0-9-]{2,119}$")))
                require(entry.grade in (1..12).map(Int::toString))
                require(entry.contentHash.matches(Regex("[0-9a-f]{64}")))

                val lesson: AuthoredLesson =
                    client.get("$baseUrl/authored-lessons/${entry.path}").body()

                require(lesson.lessonId == entry.lessonId)
                require(lesson.grade == entry.grade)
                require(lesson.learningArea == entry.learningArea)
                require(lesson.contentHash == entry.contentHash)
                require(lesson.isEligibleForLearner())

                AuthoredLessonEntity(
                    lessonId = lesson.lessonId,
                    grade = lesson.grade,
                    learningArea = lesson.learningArea,
                    topic = lesson.topic,
                    language = lesson.language,
                    contentHash = lesson.contentHash,
                    reviewState = lesson.reviewStatus.state,
                    contentJson = json.encodeToString(AuthoredLesson.serializer(), lesson),
                    syncedAt = currentTimeMillis()
                )
            }

            if (downloaded.isNotEmpty()) {
                lessonDao.upsertAll(downloaded)
                lessonDao.deleteExcept(downloaded.map { it.lessonId })
            } else {
                lessonDao.clearAll()
            }

            AuthoredLessonSyncResult.Complete(
                updatedCount = downloaded.size,
                availableCount = downloaded.size,
                contentVersion = manifest.contentVersion
            )
        } catch (error: Exception) {
            AuthoredLessonSyncResult.Failed(
                message = "Original lessons could not be synchronised. Existing offline lessons have been preserved.",
                cachedCount = lessonDao.countAll()
            )
        }
    }
}
