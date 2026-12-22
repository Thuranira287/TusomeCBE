package co.tusome.cbe.backend.logic

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SeniorSchoolSelectionValidatorTest {
    @Test
    fun acceptsKnownElectiveInSelectedPathway() {
        assertNull(
            SeniorSchoolSelectionValidator.validate(
                grade = "10",
                pathway = "STEM",
                electiveSubjectIds = listOf("elec-comp", "elec-bio")
            )
        )
    }

    @Test
    fun rejectsPathwayForJuniorGrade() {
        assertEquals(
            "Pathway selection is only available for Grades 10–12.",
            SeniorSchoolSelectionValidator.validate("9", "STEM", listOf("elec-comp"))
        )
    }

    @Test
    fun rejectsUnknownPathway() {
        assertEquals(
            "The selected pathway is not supported.",
            SeniorSchoolSelectionValidator.validate("10", "UNKNOWN", emptyList())
        )
    }

    @Test
    fun rejectsCoreSubjectAsElective() {
        assertEquals(
            "One or more selected subjects are not available in the selected pathway catalogue.",
            SeniorSchoolSelectionValidator.validate("10", "STEM", listOf("core-eng"))
        )
    }

    @Test
    fun rejectsDuplicateElectives() {
        assertEquals(
            "Duplicate elective subjects are not allowed.",
            SeniorSchoolSelectionValidator.validate("10", "STEM", listOf("elec-comp", "elec-comp"))
        )
    }

    @Test
    fun rejectsElectiveOutsideSelectedPathwayCatalogue() {
        assertEquals(
            "One or more selected subjects are not available in the selected pathway catalogue.",
            SeniorSchoolSelectionValidator.validate("10", "STEM", listOf("elec-hist"))
        )
    }
}
