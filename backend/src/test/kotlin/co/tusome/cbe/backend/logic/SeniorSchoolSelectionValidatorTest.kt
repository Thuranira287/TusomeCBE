package co.tusome.cbe.backend.logic

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SeniorSchoolSelectionValidatorTest {
    @Test
    fun acceptsThreeElectivesWithAtLeastTwoFromSelectedPathway() {
        assertNull(
            SeniorSchoolSelectionValidator.validate(
                grade = "10",
                pathway = "STEM",
                electiveSubjectIds = listOf("elec-comp", "elec-bio", "elec-hist")
            )
        )
    }

    @Test
    fun rejectsPathwayForJuniorGrade() {
        assertEquals(
            "Pathway selection is only available for Grades 10–12.",
            SeniorSchoolSelectionValidator.validate("9", "STEM", listOf("elec-comp", "elec-bio", "elec-chem"))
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
    fun rejectsLegacyNonKicdPathwayValuesForNewSelections() {
        assertEquals(
            "The selected pathway is not supported.",
            SeniorSchoolSelectionValidator.validate("10", "TECHNICAL", listOf("elec-comp", "elec-bio", "elec-chem"))
        )
    }

    @Test
    fun rejectsCoreSubjectAsElective() {
        assertEquals(
            "One or more selected subjects are not available in the Senior School elective catalogue.",
            SeniorSchoolSelectionValidator.validate("10", "STEM", listOf("core-eng", "elec-comp", "elec-bio"))
        )
    }

    @Test
    fun rejectsDuplicateElectives() {
        assertEquals(
            "Duplicate elective subjects are not allowed.",
            SeniorSchoolSelectionValidator.validate("10", "STEM", listOf("elec-comp", "elec-comp", "elec-bio"))
        )
    }

    @Test
    fun rejectsFewerThanThreeElectives() {
        assertEquals(
            "Exactly three pathway elective subjects must be selected.",
            SeniorSchoolSelectionValidator.validate("10", "STEM", listOf("elec-comp", "elec-bio"))
        )
    }

    @Test
    fun rejectsCombinationWithFewerThanTwoElectivesFromSelectedPathway() {
        assertEquals(
            "At least two selected electives must come from the chosen pathway.",
            SeniorSchoolSelectionValidator.validate("10", "STEM", listOf("elec-hist", "elec-geog", "elec-bus"))
        )
    }

    @Test
    fun rejectsMoreThanThreeElectives() {
        assertEquals(
            "Exactly three pathway elective subjects must be selected.",
            SeniorSchoolSelectionValidator.validate("10", "STEM", listOf("elec-comp", "elec-bio", "elec-chem", "elec-phys"))
        )
    }
}
