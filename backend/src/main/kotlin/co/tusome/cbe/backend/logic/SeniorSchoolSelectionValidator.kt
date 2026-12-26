package co.tusome.cbe.backend.logic

import co.tusome.cbe.domain.model.SeniorSchoolCurriculum
import co.tusome.cbe.domain.model.SeniorSchoolPathway

object SeniorSchoolSelectionValidator {
    fun validate(grade: String, pathway: String, electiveSubjectIds: List<String>): String? {
        val numericGrade = grade.toIntOrNull()
            ?: return "A valid Senior School grade is required."
        if (numericGrade !in 10..12) {
            return "Pathway selection is only available for Grades 10–12."
        }

        val selectedPathway = runCatching { SeniorSchoolPathway.valueOf(pathway) }.getOrNull()
            ?: return "The selected pathway is not supported."
        if (selectedPathway !in setOf(
                SeniorSchoolPathway.STEM,
                SeniorSchoolPathway.SOCIAL_SCIENCES,
                SeniorSchoolPathway.ARTS_AND_SPORTS_SCIENCE
            )
        ) {
            return "The selected pathway is not supported."
        }

        if (electiveSubjectIds.any { it.isBlank() }) {
            return "Subject IDs cannot be blank."
        }
        if (electiveSubjectIds.size != electiveSubjectIds.distinct().size) {
            return "Duplicate elective subjects are not allowed."
        }
        if (electiveSubjectIds.size != 3) {
            return "Exactly three pathway elective subjects must be selected."
        }

        val electivesById = SeniorSchoolCurriculum.electiveCatalogue.associateBy { it.id }
        val selected = electiveSubjectIds.mapNotNull(electivesById::get)
        if (selected.size != electiveSubjectIds.size) {
            return "One or more selected subjects are not available in the Senior School elective catalogue."
        }

        val fromSelectedPathway = selected.count {
            SeniorSchoolCurriculum.isElectiveInPathway(it, selectedPathway)
        }
        if (fromSelectedPathway < 2) {
            return "At least two selected electives must come from the chosen pathway."
        }

        return null
    }
}
