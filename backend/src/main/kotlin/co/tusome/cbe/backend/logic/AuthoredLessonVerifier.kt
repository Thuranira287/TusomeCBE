package co.tusome.cbe.backend.logic

import kotlinx.serialization.json.*
import java.security.MessageDigest

object AuthoredLessonVerifier {
    private val json = Json { ignoreUnknownKeys = false; isLenient = false }
    private val supportedGrades = (1..12).map(Int::toString).toSet()

    data class ValidatedLesson(
        val lessonId: String,
        val contentHash: String,
        val grade: String,
        val learningArea: String,
        val topic: String,
        val json: JsonObject
    )

    fun validatePending(rawJsonText: String, expectedLessonId: String, expectedHash: String): Result<ValidatedLesson> =
        runCatching {
            require(rawJsonText.isNotBlank() && rawJsonText.length <= 1_000_000) { "Lesson payload must contain 1 to 1,000,000 characters" }
            require(expectedHash.matches(Regex("[0-9a-f]{64}"))) { "contentHash must be a lowercase SHA-256 digest" }
            val root = json.parseToJsonElement(rawJsonText) as? JsonObject
                ?: error("Lesson payload must be a JSON object")
            val lessonId = root.string("lesson_id")
            val contentHash = root.string("content_hash")
            val grade = root.string("grade")
            val learningArea = root.string("learning_area")
            val topic = root.string("topic")
            require(lessonId.matches(Regex("[a-z0-9][a-z0-9-]{2,119}"))) { "lesson_id format is invalid" }
            require(lessonId == expectedLessonId) { "lessonId does not match the payload" }
            require(grade in supportedGrades) { "grade is not supported" }
            require(learningArea.length in 2..100) { "learning_area is invalid" }
            require(topic.length in 3..160) { "topic is invalid" }
            require(root.int("schema_version") == 1) { "schema_version must be 1" }
            require(root.array("learning_intentions").isNotEmpty()) { "learning_intentions are required" }
            require(root.array("success_criteria").isNotEmpty()) { "success_criteria are required" }
            require(root.array("sections").size >= 3) { "at least three lesson sections are required" }
            require(root.array("practice_questions").size >= 3) { "at least three practice questions are required" }
            require(root.array("assessment_questions").isNotEmpty()) { "assessment_questions are required" }

            val provenance = root.obj("provenance")
            require(provenance.string("content_origin") == "original_tusome") { "only original Tusome lessons can enter this staging workflow" }
            require(provenance.string("rights_owner") == "Tusome") { "rights_owner must be Tusome" }
            require(provenance.boolean("third_party_material_used") == false) { "third-party material must not be included in this import" }
            require(provenance.string("authorship_statement").length >= 30) { "authorship_statement is required" }
            require(provenance.string("created_by").isNotBlank()) { "created_by is required" }
            require(provenance.string("created_at").isNotBlank()) { "created_at is required" }

            val review = root.obj("review_status")
            require(review.string("state") == "PENDING_REVIEW") { "only PENDING_REVIEW lessons can be staged" }
            require(review["reviewed_by"] == JsonNull && review["reviewed_at"] == JsonNull) { "pending lessons cannot contain reviewer metadata" }
            require(review["reviewed_content_hash"] == JsonNull) { "pending lessons cannot contain an approved content hash" }

            require(contentHash == expectedHash) { "contentHash does not match the payload" }
            require(sha256(canonicalContent(root)) == contentHash) { "canonical content hash verification failed" }
            ValidatedLesson(lessonId, contentHash, grade, learningArea, topic, root)
        }

    fun canonicalContent(root: JsonObject): String {
        val content = root.toMutableMap()
        content.remove("content_hash")
        content.remove("review_status")
        return canonical(JsonObject(content))
    }

    fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }


    fun validateApproved(rawJsonText: String, expectedLessonId: String, expectedHash: String): JsonObject? =
        runCatching {
            require(rawJsonText.isNotBlank() && rawJsonText.length <= 1_000_000)
            val root = json.parseToJsonElement(rawJsonText) as? JsonObject ?: error("invalid JSON object")
            require(root.string("lesson_id") == expectedLessonId)
            require(root.string("content_hash") == expectedHash)
            require(sha256(canonicalContent(root)) == expectedHash)
            val provenance = root.obj("provenance")
            require(provenance.string("content_origin") == "original_tusome")
            require(provenance.string("rights_owner") == "Tusome")
            require(provenance.boolean("third_party_material_used") == false)
            val review = root.obj("review_status")
            require(review.string("state") == "APPROVED")
            require(review.string("reviewed_content_hash") == expectedHash)
            require(review.string("reviewed_by").isNotBlank())
            require(review.string("reviewed_at").isNotBlank())
            root
        }.getOrNull()

    fun approvedJson(root: JsonObject, reviewerEmail: String, reviewedAt: String, notes: String): String {
        val review = root.obj("review_status").toMutableMap()
        review["state"] = JsonPrimitive("APPROVED")
        review["reviewed_by"] = JsonPrimitive(reviewerEmail)
        review["reviewed_at"] = JsonPrimitive(reviewedAt)
        review["reviewed_content_hash"] = JsonPrimitive(root.string("content_hash"))
        review["notes"] = JsonPrimitive(notes)
        val updated = root.toMutableMap()
        updated["review_status"] = JsonObject(review)
        return JsonObject(updated).toString()
    }

    private fun canonical(element: JsonElement): String = when (element) {
        is JsonObject -> element.entries.sortedBy { it.key }.joinToString(",", "{", "}") {
            "${JsonPrimitive(it.key)}:${canonical(it.value)}"
        }
        is JsonArray -> element.joinToString(",", "[", "]") { canonical(it) }
        is JsonPrimitive -> element.toString()
    }

    private fun JsonObject.string(key: String): String =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
            ?: error("$key must be a string")

    private fun JsonObject.int(key: String): Int =
        (this[key] as? JsonPrimitive)?.intOrNull ?: error("$key must be an integer")

    private fun JsonObject.boolean(key: String): Boolean =
        (this[key] as? JsonPrimitive)?.booleanOrNull ?: error("$key must be a boolean")

    private fun JsonObject.obj(key: String): JsonObject =
        this[key] as? JsonObject ?: error("$key must be an object")

    private fun JsonObject.array(key: String): JsonArray =
        this[key] as? JsonArray ?: error("$key must be an array")
}
