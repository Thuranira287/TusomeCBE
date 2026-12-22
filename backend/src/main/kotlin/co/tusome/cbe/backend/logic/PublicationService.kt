package co.tusome.cbe.backend.logic

import co.tusome.cbe.backend.db.ApprovedCurriculumSourcesTable
import co.tusome.cbe.backend.db.PublishedAuditTable
import co.tusome.cbe.backend.db.PublishedUnitsTable
import co.tusome.cbe.backend.db.UsersTable
import co.tusome.cbe.domain.model.CurriculumUnit
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.transaction
import java.net.URI
import java.time.Instant
import java.util.UUID

data class CurriculumSourceRegistration(
    val sourceUrl: String,
    val sourceTitle: String,
    val sourceSha256: String,
    val publisher: String,
    val grade: String,
    val learningArea: String,
    val rightsEvidenceReference: String
)

@kotlinx.serialization.Serializable
data class CurriculumSourceRecord(
    val sourceId: String,
    val sourceUrl: String,
    val sourceTitle: String,
    val sourceSha256: String,
    val publisher: String,
    val grade: String,
    val learningArea: String,
    val rightsEvidenceReference: String,
    val submittedBy: String,
    val submittedAt: Long,
    val approvedBy: String?,
    val approvedAt: Long?,
    val active: Boolean
)

class PublicationService {

    fun listSources(): List<CurriculumSourceRecord> = transaction {
        ApprovedCurriculumSourcesTable.selectAll()
            .orderBy(ApprovedCurriculumSourcesTable.submittedAt to SortOrder.DESC)
            .map { row ->
                CurriculumSourceRecord(
                    sourceId = row[ApprovedCurriculumSourcesTable.sourceId].toString(),
                    sourceUrl = row[ApprovedCurriculumSourcesTable.sourceUrl],
                    sourceTitle = row[ApprovedCurriculumSourcesTable.sourceTitle],
                    sourceSha256 = row[ApprovedCurriculumSourcesTable.sourceSha256],
                    publisher = row[ApprovedCurriculumSourcesTable.publisher],
                    grade = row[ApprovedCurriculumSourcesTable.grade],
                    learningArea = row[ApprovedCurriculumSourcesTable.learningArea],
                    rightsEvidenceReference = row[ApprovedCurriculumSourcesTable.rightsEvidenceReference],
                    submittedBy = row[ApprovedCurriculumSourcesTable.submittedBy].toString(),
                    submittedAt = row[ApprovedCurriculumSourcesTable.submittedAt],
                    approvedBy = row[ApprovedCurriculumSourcesTable.approvedBy]?.toString(),
                    approvedAt = row[ApprovedCurriculumSourcesTable.approvedAt],
                    active = row[ApprovedCurriculumSourcesTable.active]
                )
            }
    }

    fun loadPublishedUnits(): List<CurriculumUnit> = transaction {
        val activeAdmins = UsersTable.selectAll()
            .where { UsersTable.role eq "ADMIN" }
            .toList()
        val activeAdminIds = activeAdmins.map { it[UsersTable.id] }.toSet()
        val activeAdminEmailsById = activeAdmins.associate {
            it[UsersTable.id] to it[UsersTable.email].orEmpty().lowercase()
        }
        val activeAdminEmails = activeAdminEmailsById.values.toSet()
        val approvedSources = ApprovedCurriculumSourcesTable.selectAll().where {
            (ApprovedCurriculumSourcesTable.active eq true) and
                ApprovedCurriculumSourcesTable.approvedAt.isNotNull() and
                ApprovedCurriculumSourcesTable.approvedBy.isNotNull()
        }.associateBy { it[ApprovedCurriculumSourcesTable.sourceId] }

        PublishedUnitsTable.selectAll().where { PublishedUnitsTable.revoked eq false }
            .mapNotNull { publication ->
                val sourceId = publication[PublishedUnitsTable.sourceId] ?: return@mapNotNull null
                val source = approvedSources[sourceId] ?: return@mapNotNull null
                val publisherId = publication[PublishedUnitsTable.publisherUserId]
                val submitterId = source[ApprovedCurriculumSourcesTable.submittedBy]
                val approverId = source[ApprovedCurriculumSourcesTable.approvedBy] ?: return@mapNotNull null
                if (
                    publisherId !in activeAdminIds ||
                    submitterId !in activeAdminIds ||
                    approverId !in activeAdminIds ||
                    publisherId == submitterId ||
                    publisherId == approverId
                ) {
                    return@mapNotNull null
                }
                val rawJson = publication[PublishedUnitsTable.contentJson] ?: return@mapNotNull null
                val unit = runCatching {
                    Json { ignoreUnknownKeys = true }.decodeFromString(CurriculumUnit.serializer(), rawJson)
                }.getOrNull() ?: return@mapNotNull null
                val reviewerEmail = unit.reviewStatus?.reviewedBy?.lowercase() ?: return@mapNotNull null
                val publisherEmail = activeAdminEmailsById[publisherId] ?: return@mapNotNull null
                if (reviewerEmail == publisherEmail) return@mapNotNull null
                val provenance = unit.provenance
                val sourceMatches = source[ApprovedCurriculumSourcesTable.sourceUrl] == provenance.sourceUrl &&
                    source[ApprovedCurriculumSourcesTable.sourceTitle] == provenance.sourceTitle &&
                    source[ApprovedCurriculumSourcesTable.sourceSha256].equals(provenance.sourceSha256, ignoreCase = true) &&
                    source[ApprovedCurriculumSourcesTable.publisher] == provenance.publisher &&
                    source[ApprovedCurriculumSourcesTable.grade] == unit.grade &&
                    source[ApprovedCurriculumSourcesTable.learningArea] == unit.learningArea &&
                    source[ApprovedCurriculumSourcesTable.rightsEvidenceReference] == provenance.rightsEvidenceReference
                if (
                    sourceMatches &&
                    reviewerEmail in activeAdminEmails &&
                    unit.unitId == publication[PublishedUnitsTable.unitId] &&
                    unit.contentHash.equals(publication[PublishedUnitsTable.contentHash], ignoreCase = true) &&
                    CurriculumVerifier.verifyUnit(rawJson, unit)
                ) unit else null
            }
    }

    fun isPublished(unitId: String, contentHash: String): Boolean =
        loadPublishedUnits().any {
            it.unitId == unitId && it.contentHash.equals(contentHash, ignoreCase = true)
        }

    fun registerSource(source: CurriculumSourceRegistration, admin: UserAccount): Result<String> {
        val adminId = activeAdminId(admin) ?: return unauthorized()
        if (source.sourceUrl.length > 2048 || !isKicdSourceUrl(source.sourceUrl)) return failure("sourceUrl must use the official HTTPS KICD domain")
        if (source.sourceTitle.isBlank() || source.sourceTitle.length > 500) return failure("sourceTitle is required")
        if (!source.sourceSha256.matches(Regex("[0-9a-fA-F]{64}"))) return failure("sourceSha256 must be a SHA-256 digest")
        if (source.publisher != KICD_PUBLISHER) return failure("publisher must identify KICD")
        if (source.grade !in SUPPORTED_GRADES) return failure("grade is not supported")
        if (source.learningArea.isBlank() || source.learningArea.length > 150) return failure("learningArea is required")
        if (source.rightsEvidenceReference.isBlank() || source.rightsEvidenceReference.length > 4000) {
            return failure("rightsEvidenceReference is required")
        }

        val sourceId = UUID.randomUUID()
        val now = System.currentTimeMillis()
        return runCatching {
            transaction {
                val duplicate = ApprovedCurriculumSourcesTable.selectAll().where {
                    (ApprovedCurriculumSourcesTable.sourceUrl eq source.sourceUrl) and
                        (ApprovedCurriculumSourcesTable.sourceSha256 eq source.sourceSha256.lowercase()) and
                        (ApprovedCurriculumSourcesTable.grade eq source.grade) and
                        (ApprovedCurriculumSourcesTable.learningArea eq source.learningArea)
                }.singleOrNull()
                require(duplicate == null) { "Source registration already exists" }
                ApprovedCurriculumSourcesTable.insert {
                    it[ApprovedCurriculumSourcesTable.sourceId] = sourceId
                    it[ApprovedCurriculumSourcesTable.sourceUrl] = source.sourceUrl
                    it[ApprovedCurriculumSourcesTable.sourceTitle] = source.sourceTitle
                    it[ApprovedCurriculumSourcesTable.sourceSha256] = source.sourceSha256.lowercase()
                    it[ApprovedCurriculumSourcesTable.publisher] = source.publisher
                    it[ApprovedCurriculumSourcesTable.grade] = source.grade
                    it[ApprovedCurriculumSourcesTable.learningArea] = source.learningArea
                    it[ApprovedCurriculumSourcesTable.rightsEvidenceReference] = source.rightsEvidenceReference
                    it[ApprovedCurriculumSourcesTable.submittedBy] = adminId
                    it[ApprovedCurriculumSourcesTable.submittedAt] = now
                    it[ApprovedCurriculumSourcesTable.approvedBy] = null
                    it[ApprovedCurriculumSourcesTable.approvedAt] = null
                    it[ApprovedCurriculumSourcesTable.active] = true
                }
                insertAudit("SOURCE_SUBMITTED", "SOURCE:$sourceId", admin, now, source.sourceUrl)
            }
            sourceId.toString()
        }
    }

    fun approveSource(sourceId: String, admin: UserAccount): Result<Unit> {
        val adminId = activeAdminId(admin) ?: return unauthorized()
        val id = runCatching { UUID.fromString(sourceId) }.getOrNull()
            ?: return failure("sourceId must be a UUID")
        return runCatching {
            transaction {
                val source = ApprovedCurriculumSourcesTable.selectAll().where {
                    ApprovedCurriculumSourcesTable.sourceId eq id
                }.singleOrNull() ?: throw IllegalArgumentException("Source registration not found")
                require(source[ApprovedCurriculumSourcesTable.active]) { "Source registration is inactive" }
                require(source[ApprovedCurriculumSourcesTable.approvedAt] == null) { "Source registration is already approved" }
                require(source[ApprovedCurriculumSourcesTable.submittedBy] != adminId) {
                    "Source approval requires a different administrator"
                }
                val now = System.currentTimeMillis()
                val updated = ApprovedCurriculumSourcesTable.update({
                    (ApprovedCurriculumSourcesTable.sourceId eq id) and
                        ApprovedCurriculumSourcesTable.approvedAt.isNull()
                }) {
                    it[ApprovedCurriculumSourcesTable.approvedBy] = adminId
                    it[ApprovedCurriculumSourcesTable.approvedAt] = now
                }
                require(updated == 1) { "Source approval state changed concurrently" }
                insertAudit("SOURCE_APPROVED", "SOURCE:$sourceId", admin, now, source[ApprovedCurriculumSourcesTable.sourceUrl])
            }
        }
    }

    fun deactivateSource(sourceId: String, reason: String, admin: UserAccount): Result<Unit> {
        if (activeAdminId(admin) == null) return unauthorized()
        val id = runCatching { UUID.fromString(sourceId) }.getOrNull()
            ?: return failure("sourceId must be a UUID")
        if (reason.isBlank() || reason.length > 1000) return failure("reason must contain 1 to 1000 characters")
        return runCatching {
            transaction {
                val source = ApprovedCurriculumSourcesTable.selectAll().where {
                    ApprovedCurriculumSourcesTable.sourceId eq id
                }.singleOrNull() ?: error("Source registration not found")
                require(source[ApprovedCurriculumSourcesTable.active]) { "Source registration is already inactive" }
                val updated = ApprovedCurriculumSourcesTable.update({
                    (ApprovedCurriculumSourcesTable.sourceId eq id) and
                        (ApprovedCurriculumSourcesTable.active eq true)
                }) {
                    it[ApprovedCurriculumSourcesTable.active] = false
                }
                require(updated == 1) { "Source state changed concurrently" }
                insertAudit("SOURCE_DEACTIVATED", "SOURCE:$sourceId", admin, System.currentTimeMillis(), reason)
            }
        }
    }

    fun publishUnit(
        unitId: String,
        contentHash: String,
        corpusVersion: String,
        rawJsonText: String,
        adminAccount: UserAccount
    ): Result<Unit> {
        val adminId = activeAdminId(adminAccount) ?: return unauthorized()
        if (!unitId.matches(Regex("[a-z0-9][a-z0-9._-]{0,119}"))) return failure("unitId format is invalid")
        if (rawJsonText.length > 1_000_000) return failure("curriculum unit payload exceeds the maximum size")
        if (!contentHash.matches(Regex("[0-9a-fA-F]{64}"))) return failure("contentHash must be a SHA-256 digest")
        if (corpusVersion.isBlank() || corpusVersion.length > 50) return failure("corpusVersion is required")

        val unit = runCatching {
            Json { ignoreUnknownKeys = true }.decodeFromString(CurriculumUnit.serializer(), rawJsonText)
        }.getOrNull() ?: return failure("Invalid curriculum unit JSON structure")

        if (unitId != unit.unitId || !contentHash.equals(unit.contentHash, ignoreCase = true)) {
            return failure("unitId or contentHash does not match the curriculum payload")
        }
        if (unit.grade !in SUPPORTED_GRADES || unit.learningArea.isBlank() || unit.learningArea.length > 150) {
            return failure("Curriculum grade or learning area is invalid")
        }
        if (unit.strand.title.isBlank() || unit.subStrand.title.isBlank() || unit.learningOutcomes.isEmpty()) {
            return failure("Curriculum strand, sub-strand and learning outcomes are required")
        }
        if (!CurriculumVerifier.verifyUnit(rawJsonText, unit)) {
            return failure("Curriculum content hash or publication metadata is invalid")
        }

        val review = unit.reviewStatus ?: return failure("Curriculum review record is required")
        val reviewEmail = review.reviewedBy?.trim()?.lowercase()
            ?: return failure("Curriculum reviewer identity is required")
        val reviewedAtText = review.reviewedAt
            ?: return failure("Curriculum review timestamp is required")
        val reviewedAt = runCatching { Instant.parse(reviewedAtText) }.getOrNull()
            ?: return failure("Curriculum review timestamp must be ISO-8601")
        if (reviewedAt.isAfter(Instant.now())) return failure("Curriculum review timestamp cannot be in the future")
        val reviewerId = transaction {
            UsersTable.selectAll().where {
                (UsersTable.email eq reviewEmail) and (UsersTable.role eq "ADMIN")
            }.singleOrNull()?.get(UsersTable.id)
        } ?: return failure("Curriculum reviewer must be an active administrator")
        if (reviewerId == adminId) return failure("Publication requires a different administrator from the content reviewer")

        val source = transaction {
            ApprovedCurriculumSourcesTable.selectAll().where {
                (ApprovedCurriculumSourcesTable.sourceUrl eq unit.provenance.sourceUrl) and
                    (ApprovedCurriculumSourcesTable.sourceTitle eq unit.provenance.sourceTitle) and
                    (ApprovedCurriculumSourcesTable.sourceSha256 eq unit.provenance.sourceSha256!!.lowercase()) and
                    (ApprovedCurriculumSourcesTable.publisher eq unit.provenance.publisher) and
                    (ApprovedCurriculumSourcesTable.grade eq unit.grade) and
                    (ApprovedCurriculumSourcesTable.learningArea eq unit.learningArea) and
                    (ApprovedCurriculumSourcesTable.rightsEvidenceReference eq unit.provenance.rightsEvidenceReference!!)
            }.singleOrNull()
        } ?: return failure("Curriculum source has not been independently verified and approved")

        if (!source[ApprovedCurriculumSourcesTable.active] ||
            source[ApprovedCurriculumSourcesTable.approvedAt] == null ||
            source[ApprovedCurriculumSourcesTable.approvedBy] == null
        ) return failure("Curriculum source approval is inactive")

        val submitterId = source[ApprovedCurriculumSourcesTable.submittedBy]
        val sourceApproverId = source[ApprovedCurriculumSourcesTable.approvedBy]
            ?: return failure("Curriculum source approval is incomplete")
        if (adminId == submitterId || adminId == sourceApproverId) {
            return failure("Publication requires an administrator independent of source registration and approval")
        }
        val activeSourceReviewers = transaction {
            UsersTable.selectAll().where {
                (UsersTable.id inList listOf(submitterId, sourceApproverId)) and
                    (UsersTable.role eq "ADMIN")
            }.count()
        }
        if (activeSourceReviewers != 2L) return failure("Source submitter and approver must remain active administrators")

        val now = System.currentTimeMillis()
        return runCatching {
            transaction {
                val existing = PublishedUnitsTable.selectAll().where {
                    PublishedUnitsTable.unitId eq unitId
                }.singleOrNull()
                if (existing != null) {
                    PublishedUnitsTable.update({ PublishedUnitsTable.unitId eq unitId }) {
                        it[PublishedUnitsTable.contentHash] = contentHash.lowercase()
                        it[PublishedUnitsTable.sourceId] = source[ApprovedCurriculumSourcesTable.sourceId]
                        it[PublishedUnitsTable.contentJson] = rawJsonText
                        it[PublishedUnitsTable.corpusVersion] = corpusVersion
                        it[publisherUserId] = adminId
                        it[publisherEmail] = adminAccount.email
                        it[publishedAt] = now
                        it[revoked] = false
                        it[revokedAt] = null
                        it[revokeReason] = null
                    }
                } else {
                    PublishedUnitsTable.insert {
                        it[PublishedUnitsTable.unitId] = unitId
                        it[PublishedUnitsTable.contentHash] = contentHash.lowercase()
                        it[PublishedUnitsTable.sourceId] = source[ApprovedCurriculumSourcesTable.sourceId]
                        it[PublishedUnitsTable.contentJson] = rawJsonText
                        it[PublishedUnitsTable.corpusVersion] = corpusVersion
                        it[publisherUserId] = adminId
                        it[publisherEmail] = adminAccount.email
                        it[publishedAt] = now
                        it[revoked] = false
                    }
                }
                insertAudit("PUBLISHED", unitId, adminAccount, now, "Published version $corpusVersion with hash $contentHash")
            }
        }
    }

    fun revokeUnit(unitId: String, reason: String, adminAccount: UserAccount): Result<Unit> {
        if (activeAdminId(adminAccount) == null) return unauthorized()
        if (!unitId.matches(Regex("[a-z0-9][a-z0-9._-]{0,119}"))) return failure("unitId format is invalid")
        if (reason.isBlank() || reason.length > 1000) return failure("reason must contain 1 to 1000 characters")
        val now = System.currentTimeMillis()
        return runCatching {
            transaction {
                val updated = PublishedUnitsTable.update({
                    (PublishedUnitsTable.unitId eq unitId) and (PublishedUnitsTable.revoked eq false)
                }) {
                    it[revoked] = true
                    it[revokedAt] = now
                    it[revokeReason] = reason
                }
                require(updated == 1) { "Active publication record not found" }
                insertAudit("REVOKED", unitId, adminAccount, now, reason)
            }
        }
    }

    private fun activeAdminId(account: UserAccount): UUID? {
        if (account.role != "ADMIN") return null
        val id = runCatching { UUID.fromString(account.userId) }.getOrNull() ?: return null
        return transaction {
            UsersTable.selectAll().where {
                (UsersTable.id eq id) and
                    (UsersTable.role eq "ADMIN") and
                    (UsersTable.email eq account.email)
            }.singleOrNull()?.get(UsersTable.id)
        }
    }

    private fun insertAudit(action: String, targetId: String, admin: UserAccount, timestamp: Long, details: String) {
        PublishedAuditTable.insert {
            it[auditId] = UUID.randomUUID()
            it[PublishedAuditTable.unitId] = targetId
            it[PublishedAuditTable.action] = action
            it[actorUserId] = UUID.fromString(admin.userId)
            it[actorEmail] = admin.email
            it[PublishedAuditTable.timestamp] = timestamp
            it[PublishedAuditTable.details] = details
        }
    }

    private fun isKicdSourceUrl(value: String): Boolean = runCatching {
        val uri = URI(value)
        val host = uri.host?.lowercase() ?: return@runCatching false
        uri.scheme.equals("https", ignoreCase = true) &&
            (host == "kicd.ac.ke" || host.endsWith(".kicd.ac.ke")) &&
            uri.port in setOf(-1, 443) &&
            uri.userInfo == null && uri.fragment == null
    }.getOrDefault(false)

    private fun <T> failure(message: String): Result<T> = Result.failure(IllegalArgumentException(message))
    private fun <T> unauthorized(): Result<T> = failure("Active administrator authorization is required")

    companion object {
        private const val KICD_PUBLISHER = "Kenya Institute of Curriculum Development (KICD)"
        private val SUPPORTED_GRADES = (2..12).map(Int::toString).toSet()
    }
}
