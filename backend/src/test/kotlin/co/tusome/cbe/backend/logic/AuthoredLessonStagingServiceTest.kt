package co.tusome.cbe.backend.logic

import co.tusome.cbe.backend.db.DatabaseFactory
import co.tusome.cbe.backend.db.UsersTable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.transactions.transaction
import java.util.UUID
import kotlin.test.*

class AuthoredLessonStagingServiceTest {
    private val adminId = UUID.randomUUID()
    private val admin = UserAccount(
        userId = adminId.toString(),
        email = "authored-reviewer-$adminId@tusome.co.ke",
        passwordHash = "test-hash",
        role = "ADMIN",
        createdAt = System.currentTimeMillis()
    )

    companion object {
        init { DatabaseFactory.init() }
    }

    init {
        transaction {
            UsersTable.insert {
                it[UsersTable.id] = adminId
                it[UsersTable.email] = admin.email
                it[UsersTable.passwordHash] = admin.passwordHash
                it[UsersTable.role] = "ADMIN"
                it[UsersTable.createdAt] = admin.createdAt
            }
        }
    }

    private fun lessonJson(): Pair<String, String> {
        val draft = """{"schema_version":1,"lesson_id":"g4-math-test-place-value","grade":"4","learning_area":"Mathematics","topic":"Place value","sequence":1,"language":"en","estimated_minutes":30,"learning_intentions":["Explain place value using tens and ones."],"success_criteria":["I can identify tens and ones."],"sections":[{"section_type":"introduction","heading":"Start","body":"This is a sufficiently detailed introduction to place value for a learner."},{"section_type":"explanation","heading":"Learn","body":"This is a sufficiently detailed explanation of place value and how tens and ones represent a number."},{"section_type":"reflection","heading":"Reflect","body":"Explain how you would check your understanding of tens and ones."}],"practice_questions":[{"question_id":"place-value-p1","prompt":"What is the value of 3 in 34?","expected_answer":"30","explanation":"The 3 is in the tens place, so its value is thirty.","difficulty":"FOUNDATION"},{"question_id":"place-value-p2","prompt":"What is the value of 4 in 34?","expected_answer":"4","explanation":"The 4 is in the ones place, so its value is four.","difficulty":"FOUNDATION"},{"question_id":"place-value-p3","prompt":"Write 47 in expanded form.","expected_answer":"40 + 7","explanation":"Four tens are forty and seven ones are seven.","difficulty":"DEVELOPING"}],"assessment_questions":[{"question_id":"place-value-a1","prompt":"Write 47 in expanded form.","expected_answer":"40 + 7","mark_allocation":2}],"provenance":{"content_origin":"original_tusome","authorship_statement":"Original Tusome-authored material with independent examples and assessment questions.","created_by":"Tusome Content Team","created_at":"2026-12-29T10:00:00Z","rights_owner":"Tusome","third_party_material_used":false,"internal_references":[]},"content_hash":"PLACEHOLDER","review_status":{"state":"PENDING_REVIEW","reviewed_by":null,"reviewed_at":null,"reviewed_content_hash":null,"notes":"Awaiting administrator review."}}"""
        val root = kotlinx.serialization.json.Json.parseToJsonElement(draft).jsonObject.toMutableMap()
        val hash = AuthoredLessonVerifier.sha256(AuthoredLessonVerifier.canonicalContent(kotlinx.serialization.json.JsonObject(root)))
        root["content_hash"] = kotlinx.serialization.json.JsonPrimitive(hash)
        return kotlinx.serialization.json.JsonObject(root).toString() to hash
    }

    @Test
    fun pendingLessonCanBeStagedIdempotentlyAndApprovedByActiveAdmin() {
        val service = AuthoredLessonStagingService()
        val (json, hash) = lessonJson()
        val staged = service.stage(json, "g4-math-test-place-value", hash, admin).getOrThrow()
        assertEquals("PENDING_REVIEW", staged.status)
        assertTrue(service.reviewQueue(admin).getOrThrow().any { it.lessonId == staged.lessonId })
        assertFalse(service.published(admin).getOrThrow().any { it.lessonId == staged.lessonId })
        val approved = service.approve(staged.lessonId, hash, "Reviewed for learner accuracy.", admin).getOrThrow()
        assertEquals("APPROVED", approved.status)
        assertTrue(service.published(admin).getOrThrow().any { it.lessonId == staged.lessonId })

        val revisedRoot = kotlinx.serialization.json.Json.parseToJsonElement(json).jsonObject.toMutableMap()
        revisedRoot["topic"] = JsonPrimitive("Place value revised")
        val revisedHash = AuthoredLessonVerifier.sha256(
            AuthoredLessonVerifier.canonicalContent(JsonObject(revisedRoot))
        )
        revisedRoot["content_hash"] = JsonPrimitive(revisedHash)
        val revisedJson = JsonObject(revisedRoot).toString()
        assertEquals("PENDING_REVIEW", service.stage(
            revisedJson, staged.lessonId, revisedHash, admin
        ).getOrThrow().status)
        assertEquals(1, service.published(admin).getOrThrow().count { it.lessonId == staged.lessonId })
        service.approve(staged.lessonId, revisedHash, "Reviewed updated revision.", admin).getOrThrow()
        val publishedRevisions = service.published(admin).getOrThrow().filter { it.lessonId == staged.lessonId }
        assertEquals(1, publishedRevisions.size)
        assertEquals(revisedHash, publishedRevisions.single().contentHash)

        val duplicate = service.stage(json, staged.lessonId, hash, admin).getOrThrow()
        assertEquals("APPROVED", duplicate.status)
    }

    @Test
    fun invalidHashAndNonAdminAreRejected() {
        val service = AuthoredLessonStagingService()
        val (json, _) = lessonJson()
        val bad = service.stage(json, "g4-math-test-place-value", "0".repeat(64), admin)
        assertTrue(bad.isFailure)
        val learner = admin.copy(role = "LEARNER")
        assertTrue(service.stage(json, "g4-math-test-place-value", "0".repeat(64), learner).isFailure)
    }
}
