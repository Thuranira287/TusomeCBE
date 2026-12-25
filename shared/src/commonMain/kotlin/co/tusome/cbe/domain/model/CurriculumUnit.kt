package co.tusome.cbe.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CurriculumUnit(
    @SerialName("unit_id") val unitId: String,
    val grade: String,
    @SerialName("learning_area") val learningArea: String,
    val strand: Strand,
    @SerialName("sub_strand") val subStrand: SubStrand,
    @SerialName("learning_outcomes") val learningOutcomes: List<String>,
    @SerialName("key_inquiry_questions") val keyInquiryQuestions: List<String>,
    @SerialName("core_competencies") val coreCompetencies: List<String>,
    val values: List<String>,
    val pcis: List<String>,
    @SerialName("tutor_grounding") val tutorGrounding: TutorGrounding,
    val language: String,
    @SerialName("senior_school_pathway") val seniorSchoolPathway: String? = null,
    @SerialName("senior_school_compulsory_core") val seniorSchoolCompulsoryCore: Boolean = false,
    val provenance: Provenance,
    @SerialName("content_hash") val contentHash: String,
    @SerialName("review_status") val reviewStatus: ReviewStatus? = null
) {
    fun verifyHashFormat(): Boolean {
        if (contentHash.isBlank() || contentHash.startsWith("hash-")) return false
        return contentHash.length == 64 && contentHash.all { it in "0123456789abcdefABCDEF" }
    }

    fun isPublishedEligible(): Boolean {
        if (!verifyHashFormat()) return false
        if (provenance.sourceTitle.isBlank() || provenance.publisher.isBlank() || provenance.sourceUrl.isBlank() || provenance.pageRange.isBlank()) return false
        if (provenance.sourceSha256?.matches(Regex("[0-9a-fA-F]{64}")) != true) return false
        if (provenance.rightsEvidenceReference.isNullOrBlank()) return false
        val status = reviewStatus ?: return false
        if (!status.approved || status.revoked) return false
        if (status.contentHash != null && !status.contentHash.equals(contentHash, ignoreCase = true)) return false
        if (status.reviewedBy.isNullOrBlank() || status.reviewedAt.isNullOrBlank()) return false
        return true
    }
}

@Serializable
data class ReviewStatus(
    val approved: Boolean = false,
    @SerialName("content_hash") val contentHash: String? = null,
    @SerialName("reviewed_by") val reviewedBy: String? = null,
    @SerialName("reviewed_at") val reviewedAt: String? = null,
    val revoked: Boolean = false
)

@Serializable
data class Strand(val code: String, val title: String)

@Serializable
data class SubStrand(val code: String, val title: String, @SerialName("suggested_lessons") val suggestedLessons: Int)

@Serializable
data class TutorGrounding(
    @SerialName("plain_explanation_seed") val plainExplanationSeed: String,
    @SerialName("worked_example_templates") val workedExampleTemplates: List<String>,
    @SerialName("exercise_generation_rules") val exerciseGenerationRules: List<String>,
    @SerialName("common_misconceptions") val commonMisconceptions: List<String>,
    @SerialName("difficulty_ladder") val difficultyLadder: List<String>
)

@Serializable
data class Provenance(
    @SerialName("source_title") val sourceTitle: String,
    @SerialName("source_url") val sourceUrl: String,
    val publisher: String,
    @SerialName("page_range") val pageRange: String,
    @SerialName("source_sha256") val sourceSha256: String? = null,
    @SerialName("rights_evidence_reference") val rightsEvidenceReference: String? = null
)

data class GroundedContext(
    val unit: CurriculumUnit,
    val learnerGrade: String,
    val recentPerformanceBand: DifficultyBand
)

enum class DifficultyBand { BELOW, APPROACHING, MEETING, EXCEEDING }
