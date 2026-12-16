package co.tusome.cbe.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * See curriculum-corpus/career-guidance/career-paths.json's "_provenance" field —
 * this is illustrative guidance grounded in KICD's published pathway descriptions, not
 * an official exhaustive KICD career catalog. Present accordingly in the UI: as
 * possibilities to explore with a school career counsellor, not a definitive verdict.
 */
@Serializable
data class CareerGuidanceCatalog(
    @SerialName("_provenance") val provenance: String,
    val pathways: List<PathwayCareerGuidance>
)

@Serializable
data class PathwayCareerGuidance(
    val pathway: String,
    val description: String,
    @SerialName("example_careers") val exampleCareers: List<String>,
    @SerialName("subject_career_notes") val subjectCareerNotes: List<SubjectCareerNote>
)

@Serializable
data class SubjectCareerNote(val subject: String, val careers: List<String>)
