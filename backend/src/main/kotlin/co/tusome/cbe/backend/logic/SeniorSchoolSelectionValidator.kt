package co.tusome.cbe.backend.logic

import co.tusome.cbe.domain.model.SeniorSchoolCurriculum
import co.tusome.cbe.domain.model.SeniorSchoolPathway

/**
 * Validates the shape of a learner's Senior School selection against the
 * subject catalogue shipped by this application. This is an integrity check,
 * not a claim that the catalogue is an authoritative KICD subject-placement
 * matrix; official pathway eligibility must be sourced and versioned separately.
 */
object SeniorSchoolSelectionValidator {
    fun validate(grade: String, pathway: String, electiveSubjectIds: List<String>): String? {
        val numericGrade = grade.toIntOrNull()
            ?: return "A valid Senior School grade is required."
        if (numericGrade !in 10..12) {
            return "Pathway selection is only available for Grades 10–12."
        }

        val selectedPathway = runCatching { SeniorSchoolPathway.valueOf(pathway) }.getOrNull()
            ?: return "The selected pathway is not supported."

        if (electiveSubjectIds.any { it.isBlank() }) {
            return "Subject IDs cannot be blank."
        }
        if (electiveSubjectIds.size != electiveSubjectIds.distinct().size) {
            return "Duplicate elective subjects are not allowed."
        }

        val allowedElectives = SeniorSchoolCurriculum.subjectsFor(selectedPathway)
            .filterNot { it.isCore }
            .map { it.id }
            .toSet()
        if (electiveSubjectIds.any { it !in allowedElectives }) {
            return "One or more selected subjects are not available in the selected pathway catalogue."
        }

        return null
    }
}
