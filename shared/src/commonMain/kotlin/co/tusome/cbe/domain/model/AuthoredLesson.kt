package co.tusome.cbe.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AuthoredLesson(
    @SerialName("schema_version") val schemaVersion: Int,
    @SerialName("lesson_id") val lessonId: String,
    val grade: String,
    @SerialName("learning_area") val learningArea: String,
    val topic: String,
    val sequence: Int,
    val language: String,
    @SerialName("estimated_minutes") val estimatedMinutes: Int,
    @SerialName("learning_intentions") val learningIntentions: List<String>,
    @SerialName("success_criteria") val successCriteria: List<String>,
    @SerialName("key_vocabulary") val keyVocabulary: List<LessonVocabulary> = emptyList(),
    val sections: List<LessonSection>,
    @SerialName("practice_questions") val practiceQuestions: List<LessonQuestion>,
    @SerialName("assessment_questions") val assessmentQuestions: List<LessonAssessmentQuestion>,
    @SerialName("teacher_notes") val teacherNotes: List<String> = emptyList(),
    val provenance: LessonProvenance,
    @SerialName("content_hash") val contentHash: String,
    @SerialName("review_status") val reviewStatus: LessonReviewStatus
)

@Serializable
data class LessonVocabulary(val term: String, val meaning: String)

@Serializable
data class LessonSection(
    @SerialName("section_type") val sectionType: String,
    val heading: String,
    val body: String,
    @SerialName("illustration_brief") val illustrationBrief: String? = null
)

@Serializable
data class LessonQuestion(
    @SerialName("question_id") val questionId: String,
    val prompt: String,
    @SerialName("expected_answer") val expectedAnswer: String,
    val explanation: String,
    val difficulty: String
)

@Serializable
data class LessonAssessmentQuestion(
    @SerialName("question_id") val questionId: String,
    val prompt: String,
    @SerialName("expected_answer") val expectedAnswer: String,
    @SerialName("mark_allocation") val markAllocation: Int
)

@Serializable
data class LessonProvenance(
    @SerialName("content_origin") val contentOrigin: String,
    @SerialName("authorship_statement") val authorshipStatement: String,
    @SerialName("created_by") val createdBy: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("rights_owner") val rightsOwner: String,
    @SerialName("third_party_material_used") val thirdPartyMaterialUsed: Boolean,
    @SerialName("internal_references") val internalReferences: List<String> = emptyList()
)

@Serializable
data class LessonReviewStatus(
    val state: String,
    @SerialName("reviewed_by") val reviewedBy: String? = null,
    @SerialName("reviewed_at") val reviewedAt: String? = null,
    @SerialName("reviewed_content_hash") val reviewedContentHash: String? = null,
    val notes: String = ""
) {
    fun isApproved(): Boolean = state == "APPROVED" &&
        !reviewedBy.isNullOrBlank() &&
        !reviewedAt.isNullOrBlank()
}

fun AuthoredLesson.isEligibleForLearner(): Boolean =
    schemaVersion == 1 &&
        lessonId.isNotBlank() &&
        grade in (1..12).map { it.toString() } &&
        learningArea.isNotBlank() &&
        contentHash.matches(Regex("[0-9a-f]{64}")) &&
        provenance.contentOrigin == "original_tusome" &&
        provenance.rightsOwner == "Tusome" &&
        !provenance.thirdPartyMaterialUsed &&
        reviewStatus.isApproved() &&
        !reviewStatus.reviewedBy.equals(provenance.createdBy, ignoreCase = true) &&
        reviewStatus.reviewedContentHash == contentHash
