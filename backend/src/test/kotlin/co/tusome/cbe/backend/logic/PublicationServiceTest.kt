package co.tusome.cbe.backend.logic

import co.tusome.cbe.backend.db.DatabaseFactory
import co.tusome.cbe.backend.db.ApprovedCurriculumSourcesTable
import co.tusome.cbe.backend.db.PublishedAuditTable
import co.tusome.cbe.backend.db.UsersTable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import java.io.File
import java.util.UUID
import kotlin.test.*

class PublicationServiceTest {

    private val adminUserId = UUID.randomUUID()
    private val learnerUserId = UUID.randomUUID()
    private val sourceSubmitterId = UUID.randomUUID()
    private val sourceReviewerId = UUID.randomUUID()
    private val sourceRecordId = UUID.randomUUID()
    private val sourceUrl = "https://kicd.ac.ke/test-sources/${UUID.randomUUID()}.pdf"
    private val sourceSha256 = "a".repeat(64)
    private val rightsEvidenceReference = "https://kicd.ac.ke/rights/verified-test-record"

    private val adminAccount = UserAccount(
        userId = adminUserId.toString(),
        email = "admin_${adminUserId}@tusome.co.ke",
        passwordHash = "hash",
        role = "ADMIN",
        createdAt = System.currentTimeMillis()
    )

    private val sourceSubmitterAccount = UserAccount(
        userId = sourceSubmitterId.toString(),
        email = "source_submitter_${sourceSubmitterId}@tusome.co.ke",
        passwordHash = "hash",
        role = "ADMIN"
    )

    private val sourceReviewerAccount = UserAccount(
        userId = sourceReviewerId.toString(),
        email = "source_reviewer_${sourceReviewerId}@tusome.co.ke",
        passwordHash = "hash",
        role = "ADMIN"
    )

    private val learnerAccount = UserAccount(
        userId = learnerUserId.toString(),
        email = "learner_${learnerUserId}@tusome.co.ke",
        passwordHash = "hash",
        role = "LEARNER",
        createdAt = System.currentTimeMillis()
    )

    private val sampleJson = File("../curriculum-corpus/g4-math-1.6-fractions.json").readText()
    private val publicationJson: String by lazy {
        val root = Json.parseToJsonElement(sampleJson).jsonObject.toMutableMap()
        val provenance = root.getValue("provenance").jsonObject.toMutableMap()
        val review = root.getValue("review_status").jsonObject.toMutableMap()
        review["approved"] = JsonPrimitive(true)
        review["revoked"] = JsonPrimitive(false)
        review["reviewed_by"] = JsonPrimitive(adminAccount.email)
        review["reviewed_at"] = JsonPrimitive(java.time.Instant.now().toString())
        root["review_status"] = JsonObject(review)
        provenance["source_title"] = JsonPrimitive("KICD verified curriculum source test fixture")
        provenance["source_url"] = JsonPrimitive(sourceUrl)
        provenance["publisher"] = JsonPrimitive("Kenya Institute of Curriculum Development (KICD)")
        provenance["source_sha256"] = JsonPrimitive(sourceSha256)
        provenance["rights_evidence_reference"] = JsonPrimitive(rightsEvidenceReference)
        root["provenance"] = JsonObject(provenance)
        val draft = JsonObject(root).toString()
        val hash = CurriculumVerifier.sha256Hex(CurriculumVerifier.canonicalJson(draft))
        root["content_hash"] = JsonPrimitive(hash)
        review["content_hash"] = JsonPrimitive(hash)
        root["review_status"] = JsonObject(review)
        JsonObject(root).toString()
    }
    private val publicationHash: String by lazy {
        Json.parseToJsonElement(publicationJson).jsonObject.getValue("content_hash").jsonPrimitive.content
    }

    companion object {
        init {
            DatabaseFactory.init()
        }
    }

    init {
        transaction {
            listOf(adminAccount, learnerAccount, sourceSubmitterAccount, sourceReviewerAccount).forEach { account ->
                UsersTable.insert {
                    it[UsersTable.id] = UUID.fromString(account.userId)
                    it[UsersTable.email] = account.email
                    it[UsersTable.passwordHash] = account.passwordHash
                    it[UsersTable.role] = account.role
                    it[UsersTable.createdAt] = account.createdAt
                }
            }
            ApprovedCurriculumSourcesTable.insert {
                it[ApprovedCurriculumSourcesTable.sourceId] = sourceRecordId
                it[ApprovedCurriculumSourcesTable.sourceUrl] = this@PublicationServiceTest.sourceUrl
                it[ApprovedCurriculumSourcesTable.sourceTitle] = "KICD verified curriculum source test fixture"
                it[ApprovedCurriculumSourcesTable.sourceSha256] = this@PublicationServiceTest.sourceSha256
                it[ApprovedCurriculumSourcesTable.publisher] = "Kenya Institute of Curriculum Development (KICD)"
                it[ApprovedCurriculumSourcesTable.grade] = "4"
                it[ApprovedCurriculumSourcesTable.learningArea] = "Mathematics"
                it[ApprovedCurriculumSourcesTable.rightsEvidenceReference] = this@PublicationServiceTest.rightsEvidenceReference
                it[ApprovedCurriculumSourcesTable.submittedBy] = sourceSubmitterId
                it[ApprovedCurriculumSourcesTable.submittedAt] = System.currentTimeMillis()
                it[ApprovedCurriculumSourcesTable.approvedBy] = sourceReviewerId
                it[ApprovedCurriculumSourcesTable.approvedAt] = System.currentTimeMillis()
                it[ApprovedCurriculumSourcesTable.active] = true
            }
        }
    }

    @Test
    fun learnerCannotPublishCurriculum() {
        val pubService = PublicationService()
        val result = pubService.publishUnit("g4-math-1.6-fractions", publicationHash, "v1", publicationJson, learnerAccount)
        assertTrue(result.isFailure, "Learner role must be rejected from publishing")
    }

    @Test
    fun invalidHashFormatIsRejectedBeforeTransaction() {
        val pubService = PublicationService()
        val result = pubService.publishUnit("g4-math-1.6-fractions", "invalid-short-hash", "v1", publicationJson, adminAccount)
        assertTrue(result.isFailure, "Invalid 64-char hex hash must fail validation")
    }

    @Test
    fun mismatchedHashIsRejected() {
        val pubService = PublicationService()
        val wrongHash = "0000000000000000000000000000000000000000000000000000000000000000"
        val result = pubService.publishUnit("g4-math-1.6-fractions", wrongHash, "v1", publicationJson, adminAccount)
        assertTrue(result.isFailure, "Mismatched hash must fail publication")
    }
    @Test
    fun contentReviewerMustBeIndependentFromSourceApprover() {
        val root = Json.parseToJsonElement(publicationJson).jsonObject.toMutableMap()
        val review = root.getValue("review_status").jsonObject.toMutableMap()
        review["reviewed_by"] = JsonPrimitive(sourceReviewerAccount.email)
        root["review_status"] = JsonObject(review)

        val draft = JsonObject(root).toString()
        val hash = CurriculumVerifier.sha256Hex(CurriculumVerifier.canonicalJson(draft))
        root["content_hash"] = JsonPrimitive(hash)
        review["content_hash"] = JsonPrimitive(hash)
        root["review_status"] = JsonObject(review)
        val independentlyInvalidatedReview = JsonObject(root).toString()

        val result = PublicationService().publishUnit(
            "g4-math-1.6-fractions",
            hash,
            "v1",
            independentlyInvalidatedReview,
            adminAccount
        )

        assertTrue(result.isFailure)
        assertEquals(
            "Curriculum content reviewer must be a different administrator from the source approver",
            result.exceptionOrNull()?.message
        )
    }

    @Test
    fun sourceRegistrationRejectsNonstandardHttpsPorts() {
        val service = PublicationService()
        val source = CurriculumSourceRegistration(
            sourceUrl = "https://kicd.ac.ke:8443/test-sources/nonstandard-port.pdf",
            sourceTitle = "Nonstandard port test",
            sourceSha256 = "c".repeat(64),
            publisher = "Kenya Institute of Curriculum Development (KICD)",
            grade = "8",
            learningArea = "Mathematics",
            rightsEvidenceReference = "KICD rights record"
        )

        assertTrue(service.registerSource(source, sourceSubmitterAccount).isFailure)
    }

    @Test
    fun gradeOneSourceRegistrationIsSupported() {
        val service = PublicationService()
        val source = CurriculumSourceRegistration(
            sourceUrl = "https://kicd.ac.ke/test-sources/grade-one-${UUID.randomUUID()}.pdf",
            sourceTitle = "Grade 1 English source",
            sourceSha256 = "d".repeat(64),
            publisher = "Kenya Institute of Curriculum Development (KICD)",
            grade = "1",
            learningArea = "English",
            rightsEvidenceReference = "Verified Grade 1 rights record"
        )

        assertTrue(service.registerSource(source, sourceSubmitterAccount).isSuccess)
    }

    @Test
    fun administratorCanApproveSubmittedSource() {
        val service = PublicationService()
        val source = CurriculumSourceRegistration(
            sourceUrl = "https://kicd.ac.ke/test-sources/${UUID.randomUUID()}.pdf",
            sourceTitle = "Independent approval test",
            sourceSha256 = "b".repeat(64),
            publisher = "Kenya Institute of Curriculum Development (KICD)",
            grade = "8",
            learningArea = "Mathematics",
            rightsEvidenceReference = "KICD rights record"
        )
        val submitted = service.registerSource(source, sourceSubmitterAccount)
        assertTrue(submitted.isSuccess, "Source registration must succeed")
        val sourceId = submitted.getOrThrow()
        assertTrue(service.listSources().any { it.sourceId == sourceId && it.approvedBy == null })
        assertTrue(service.approveSource(sourceId, sourceSubmitterAccount).isSuccess)
        assertTrue(service.listSources().any { it.sourceId == sourceId && it.approvedBy == sourceSubmitterAccount.userId })
    }

    @Test
    fun adminCanPublishRevokeAndAuditPersist() {
        val pubService = PublicationService()
        val hash = publicationHash

        val pubResult = pubService.publishUnit("g4-math-1.6-fractions", hash, "v1", publicationJson, adminAccount)
        assertTrue(pubResult.isSuccess, "Admin publication failed: ${pubResult.exceptionOrNull()?.message}")

        assertTrue(pubService.isPublished("g4-math-1.6-fractions", hash), "Unit must be reported as published")
        assertTrue(pubService.loadPublishedUnits().any { it.unitId == "g4-math-1.6-fractions" })

        assertTrue(pubService.deactivateSource(sourceRecordId.toString(), "Rights evidence withdrawn", sourceReviewerAccount).isSuccess)
        assertFalse(pubService.isPublished("g4-math-1.6-fractions", hash), "Inactive source must block curriculum reads")
        assertFalse(pubService.loadPublishedUnits().any { it.unitId == "g4-math-1.6-fractions" })

        val auditCount = transaction {
            PublishedAuditTable.selectAll().where { PublishedAuditTable.unitId eq "g4-math-1.6-fractions" }.count()
        }
        assertTrue(auditCount > 0, "Audit event must be persisted transactionally")

        val revokeResult = pubService.revokeUnit("g4-math-1.6-fractions", "Content outdated", adminAccount)
        assertTrue(revokeResult.isSuccess, "Admin must be able to revoke published unit")

        assertFalse(pubService.isPublished("g4-math-1.6-fractions", hash), "Revoked unit must no longer be published")
    }
}
