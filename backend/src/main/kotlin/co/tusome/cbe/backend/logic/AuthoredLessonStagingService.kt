package co.tusome.cbe.backend.logic

import co.tusome.cbe.backend.db.AuthoredCurriculumLessonsTable
import co.tusome.cbe.backend.db.AuditLogsTable
import co.tusome.cbe.backend.db.UsersTable
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.transaction
import java.util.UUID

@Serializable
data class AuthoredLessonQueueItem(
    val lessonId: String,
    val contentHash: String,
    val grade: String,
    val learningArea: String,
    val topic: String,
    val status: String,
    val submittedAt: Long,
    val contentJson: String
)

@Serializable
data class AuthoredLessonStageResult(
    val lessonId: String,
    val contentHash: String,
    val status: String
)

class AuthoredLessonStagingService {
    fun stage(rawJsonText: String, lessonId: String, contentHash: String, admin: UserAccount): Result<AuthoredLessonStageResult> {
        val adminId = activeAdminId(admin) ?: return Result.failure(IllegalAccessException("Active administrator account required"))
        val validated = AuthoredLessonVerifier.validatePending(rawJsonText, lessonId, contentHash)
            .getOrElse { return Result.failure(it) }
        val now = System.currentTimeMillis()
        return runCatching {
            transaction {
                val existing = AuthoredCurriculumLessonsTable.selectAll().where {
                    (AuthoredCurriculumLessonsTable.lessonId eq validated.lessonId) and
                        (AuthoredCurriculumLessonsTable.contentHash eq validated.contentHash)
                }.singleOrNull()
                if (existing != null) {
                    return@transaction AuthoredLessonStageResult(
                        validated.lessonId,
                        validated.contentHash,
                        existing[AuthoredCurriculumLessonsTable.status]
                    )
                }
                AuthoredCurriculumLessonsTable.insert {
                    it[AuthoredCurriculumLessonsTable.lessonId] = validated.lessonId
                    it[AuthoredCurriculumLessonsTable.contentHash] = validated.contentHash
                    it[AuthoredCurriculumLessonsTable.grade] = validated.grade
                    it[AuthoredCurriculumLessonsTable.learningArea] = validated.learningArea
                    it[AuthoredCurriculumLessonsTable.topic] = validated.topic
                    it[AuthoredCurriculumLessonsTable.contentJson] = rawJsonText
                    it[AuthoredCurriculumLessonsTable.status] = "PENDING_REVIEW"
                    it[AuthoredCurriculumLessonsTable.isPublished] = false
                    it[AuthoredCurriculumLessonsTable.submittedBy] = adminId
                    it[AuthoredCurriculumLessonsTable.submittedAt] = now
                    it[AuthoredCurriculumLessonsTable.reviewNotes] = ""
                }
                insertAudit(adminId, "AUTHORED_LESSON_STAGED", validated.lessonId, now)
                AuthoredLessonStageResult(validated.lessonId, validated.contentHash, "PENDING_REVIEW")
            }
        }
    }

    fun reviewQueue(admin: UserAccount): Result<List<AuthoredLessonQueueItem>> {
        if (activeAdminId(admin) == null) return Result.failure(IllegalAccessException("Active administrator account required"))
        return runCatching {
            transaction {
                AuthoredCurriculumLessonsTable.selectAll()
                    .where { AuthoredCurriculumLessonsTable.status eq "PENDING_REVIEW" }
                    .orderBy(AuthoredCurriculumLessonsTable.submittedAt to SortOrder.ASC)
                    .map { row ->
                        AuthoredLessonQueueItem(
                            row[AuthoredCurriculumLessonsTable.lessonId],
                            row[AuthoredCurriculumLessonsTable.contentHash],
                            row[AuthoredCurriculumLessonsTable.grade],
                            row[AuthoredCurriculumLessonsTable.learningArea],
                            row[AuthoredCurriculumLessonsTable.topic],
                            row[AuthoredCurriculumLessonsTable.status],
                            row[AuthoredCurriculumLessonsTable.submittedAt],
                            row[AuthoredCurriculumLessonsTable.contentJson]
                        )
                    }
            }
        }
    }

    fun approve(lessonId: String, contentHash: String, notes: String, admin: UserAccount): Result<AuthoredLessonStageResult> {
        val adminId = activeAdminId(admin) ?: return Result.failure(IllegalAccessException("Active administrator account required"))
        if (notes.length > 2000) return Result.failure(IllegalArgumentException("review notes must not exceed 2000 characters"))
        val reviewerEmail = admin.email?.trim()?.lowercase()
            ?: return Result.failure(IllegalArgumentException("administrator email is required for the review record"))
        return runCatching {
            transaction {
                val row = AuthoredCurriculumLessonsTable.selectAll().where {
                    (AuthoredCurriculumLessonsTable.lessonId eq lessonId) and
                        (AuthoredCurriculumLessonsTable.contentHash eq contentHash)
                }.singleOrNull() ?: error("Staged lesson revision not found")
                require(row[AuthoredCurriculumLessonsTable.status] == "PENDING_REVIEW") {
                    "Only pending lesson revisions can be approved"
                }
                val raw = row[AuthoredCurriculumLessonsTable.contentJson]
                val validated = AuthoredLessonVerifier.validatePending(raw, lessonId, contentHash).getOrThrow()
                val now = System.currentTimeMillis()
                val reviewedAt = java.time.Instant.ofEpochMilli(now).toString()
                val approvedJson = AuthoredLessonVerifier.approvedJson(
                    validated.json, reviewerEmail, reviewedAt, notes.trim()
                )
                AuthoredCurriculumLessonsTable.update({
                    (AuthoredCurriculumLessonsTable.lessonId eq lessonId) and
                        (AuthoredCurriculumLessonsTable.contentHash neq contentHash) and
                        (AuthoredCurriculumLessonsTable.isPublished eq true)
                }) {
                    it[AuthoredCurriculumLessonsTable.isPublished] = false
                }

                AuthoredCurriculumLessonsTable.update({
                    (AuthoredCurriculumLessonsTable.lessonId eq lessonId) and
                        (AuthoredCurriculumLessonsTable.contentHash eq contentHash) and
                        (AuthoredCurriculumLessonsTable.status eq "PENDING_REVIEW")
                }) {
                    it[AuthoredCurriculumLessonsTable.status] = "APPROVED"
                    it[AuthoredCurriculumLessonsTable.contentJson] = approvedJson
                    it[AuthoredCurriculumLessonsTable.isPublished] = true
                    it[AuthoredCurriculumLessonsTable.reviewedBy] = adminId
                    it[AuthoredCurriculumLessonsTable.reviewedAt] = now
                    it[AuthoredCurriculumLessonsTable.reviewNotes] = notes.trim()
                }.also { require(it == 1) { "Lesson review state changed concurrently" } }
                insertAudit(adminId, "AUTHORED_LESSON_APPROVED", lessonId, now)
                AuthoredLessonStageResult(lessonId, contentHash, "APPROVED")
            }
        }
    }

    fun published(admin: UserAccount): Result<List<AuthoredLessonQueueItem>> {
        if (activeAdminId(admin) == null) return Result.failure(IllegalAccessException("Active administrator account required"))
        return runCatching {
            transaction {
                val activeAdmins = UsersTable.selectAll().where { UsersTable.role eq "ADMIN" }.toList()
                val activeAdminEmails = activeAdmins.associate {
                    it[UsersTable.id] to it[UsersTable.email].orEmpty().lowercase()
                }
                AuthoredCurriculumLessonsTable.selectAll()
                    .where { AuthoredCurriculumLessonsTable.isPublished eq true }
                    .mapNotNull { row ->
                        val reviewer = row[AuthoredCurriculumLessonsTable.reviewedBy] ?: return@mapNotNull null
                        if (reviewer !in activeAdminEmails || row[AuthoredCurriculumLessonsTable.status] != "APPROVED") return@mapNotNull null
                        val validated = AuthoredLessonVerifier.validateApproved(
                            row[AuthoredCurriculumLessonsTable.contentJson],
                            row[AuthoredCurriculumLessonsTable.lessonId],
                            row[AuthoredCurriculumLessonsTable.contentHash]
                        ) ?: return@mapNotNull null
                        val review = validated["review_status"] as? JsonObject ?: return@mapNotNull null
                        val reviewerEmail = (review["reviewed_by"] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull
                            ?: return@mapNotNull null
                        if (reviewerEmail != activeAdminEmails[reviewer]) return@mapNotNull null
                        AuthoredLessonQueueItem(
                            row[AuthoredCurriculumLessonsTable.lessonId],
                            row[AuthoredCurriculumLessonsTable.contentHash],
                            row[AuthoredCurriculumLessonsTable.grade],
                            row[AuthoredCurriculumLessonsTable.learningArea],
                            row[AuthoredCurriculumLessonsTable.topic],
                            "APPROVED",
                            row[AuthoredCurriculumLessonsTable.submittedAt],
                            validated.toString()
                        )
                    }
            }
        }
    }

    private fun activeAdminId(admin: UserAccount): UUID? {
        if (admin.role != "ADMIN") return null
        val id = runCatching { UUID.fromString(admin.userId) }.getOrNull() ?: return null
        return transaction {
            UsersTable.selectAll().where {
                (UsersTable.id eq id) and (UsersTable.role eq "ADMIN")
            }.singleOrNull()?.get(UsersTable.id)
        }
    }

    private fun insertAudit(actorId: UUID, action: String, target: String, timestamp: Long) {
        AuditLogsTable.insert {
            it[AuditLogsTable.id] = UUID.randomUUID()
            it[AuditLogsTable.actorUserId] = actorId
            it[AuditLogsTable.actorRole] = "ADMIN"
            it[AuditLogsTable.action] = action
            it[AuditLogsTable.targetId] = target
            it[AuditLogsTable.createdAt] = timestamp
        }
    }
}
