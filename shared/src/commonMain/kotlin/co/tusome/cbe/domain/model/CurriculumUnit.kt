package co.tusome.cbe.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Field names here are mapped via @SerialName to schema.json's actual snake_case keys
 * (unit_id, learning_area, etc.) — the corpus JSON files written by ingest.py use that
 * convention throughout, and this model previously assumed camelCase with no mapping,
 * which would have silently failed to deserialize any real corpus content the first
 * time ContentSyncService actually ran against it.
 */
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
    @SerialName("content_hash") val contentHash: String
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
    @SerialName("page_range") val pageRange: String
)

data class GroundedContext(
    val unit: CurriculumUnit,
    val learnerGrade: String,
    val recentPerformanceBand: DifficultyBand
)

enum class DifficultyBand { BELOW, APPROACHING, MEETING, EXCEEDING }
