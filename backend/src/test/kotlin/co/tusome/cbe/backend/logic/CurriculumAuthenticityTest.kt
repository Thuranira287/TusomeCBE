package co.tusome.cbe.backend.logic

import co.tusome.cbe.domain.model.*
import kotlinx.serialization.json.Json
import kotlin.test.*

class CurriculumAuthenticityTest {

    private val json = Json { ignoreUnknownKeys = true }

    private val rawJsonSample = """
        {
          "unit_id": "test-unit-1",
          "grade": "4",
          "learning_area": "Mathematics",
          "strand": { "code": "1.0", "title": "Numbers" },
          "sub_strand": { "code": "1.6", "title": "Fractions", "suggested_lessons": 6 },
          "learning_outcomes": ["Convert between improper fractions and mixed numbers"],
          "key_inquiry_questions": ["How can you represent a fraction?"],
          "core_competencies": ["Critical Thinking"],
          "values": ["Respect"],
          "pcis": ["Financial literacy"],
          "tutor_grounding": {
            "plain_explanation_seed": "A fraction shows a part of something whole.",
            "worked_example_templates": [],
            "exercise_generation_rules": [],
            "common_misconceptions": [],
            "difficulty_ladder": []
          },
          "language": "en",
          "provenance": {
            "source_title": "Upper Primary Curriculum Designs",
            "source_url": "https://kicd.ac.ke",
            "publisher": "Kenya Institute of Curriculum Development (KICD)",
            "page_range": "25-29",
            "extracted_at": "2026-08-16T00:00:00+00:00"
          },
          "content_hash": "b0486b30f77ae7f89e1425cb171188f7c6a55af588ea322be10375321caafe72",
          "review_status": {
            "approved": true,
            "reviewed_by": "Reviewer",
            "reviewed_at": "2026-08-16"
          }
        }
    """.trimIndent()


    @Test
    fun canonicalFormatMatchesPipelineFixture() {
        val raw = """{"z":[true,null,"x"],"b":"text","a":1}"""
        val canonical = """{"a":1,"b":"text","z":[true,null,"x"]}"""
        assertEquals(canonical, CurriculumVerifier.canonicalJson(raw))
        assertEquals(
            "68f677337c586dbb9f6830b3e8e1b1f13241a7797ec356952f6dab33d8906a5c",
            CurriculumVerifier.sha256Hex(CurriculumVerifier.canonicalJson(raw))
        )
    }

    @Test
    fun testCanonicalHashInvariants() {
        val unit = json.decodeFromString(CurriculumUnit.serializer(), rawJsonSample)

        // Compute canonical hash for sample
        val canonical = CurriculumVerifier.canonicalJson(rawJsonSample)
        val computedHash = CurriculumVerifier.sha256Hex(canonical)

        // 1. Identical semantic content produces identical hashes
        val computedHash2 = CurriculumVerifier.sha256Hex(CurriculumVerifier.canonicalJson(rawJsonSample))
        assertEquals(computedHash, computedHash2)

        // 5. Changing review_status does not change the content hash
        val modifiedReviewStatusJson = rawJsonSample.replace("Reviewer", "NewReviewer")
        val canonicalModifiedReview = CurriculumVerifier.canonicalJson(modifiedReviewStatusJson)
        assertEquals(computedHash, CurriculumVerifier.sha256Hex(canonicalModifiedReview))

        // 6. Changing extracted_at does not change the content hash
        val modifiedExtractedAtJson = rawJsonSample.replace("2026-08-16T00:00:00+00:00", "2030-01-01T00:00:00+00:00")
        val canonicalModifiedExtractedAt = CurriculumVerifier.canonicalJson(modifiedExtractedAtJson)
        assertEquals(computedHash, CurriculumVerifier.sha256Hex(canonicalModifiedExtractedAt))

        // 2. Changing a learning outcome invalidates the hash
        val modifiedOutcomeJson = rawJsonSample.replace("Convert between improper fractions and mixed numbers", "Modified outcome")
        val canonicalModifiedOutcome = CurriculumVerifier.canonicalJson(modifiedOutcomeJson)
        assertNotEquals(computedHash, CurriculumVerifier.sha256Hex(canonicalModifiedOutcome))

        // 3. Changing tutor grounding invalidates the hash
        val modifiedGroundingJson = rawJsonSample.replace("A fraction shows a part of something whole.", "Modified grounding text.")
        val canonicalModifiedGrounding = CurriculumVerifier.canonicalJson(modifiedGroundingJson)
        assertNotEquals(computedHash, CurriculumVerifier.sha256Hex(canonicalModifiedGrounding))

        // 4. Changing provenance source URL invalidates the hash
        val modifiedUrlJson = rawJsonSample.replace("https://kicd.ac.ke", "https://malicious.example.com")
        val canonicalModifiedUrl = CurriculumVerifier.canonicalJson(modifiedUrlJson)
        assertNotEquals(computedHash, CurriculumVerifier.sha256Hex(canonicalModifiedUrl))

        // 7. Invalid or mismatched hashes are rejected
        val invalidUnit = unit.copy(contentHash = "0000000000000000000000000000000000000000000000000000000000000000")
        assertFalse(CurriculumVerifier.verifyUnit(rawJsonSample, invalidUnit))
    }
}
