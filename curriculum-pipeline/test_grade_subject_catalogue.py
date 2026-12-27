import unittest

from validate_grade_subject_mapping import load_catalogue, subjects_for_grade, validate_authored_staging


class GradeSubjectCatalogueTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.catalogue = load_catalogue()

    def test_upper_primary_grade_four_subjects_are_grade_specific(self):
        subjects = subjects_for_grade("4", self.catalogue)
        self.assertIn("Science and Technology", subjects)
        self.assertIn("Social Studies", subjects)
        self.assertIn("Creative Arts", subjects)
        self.assertNotIn("Integrated Science", subjects)

    def test_grade_five_catalogue_contains_all_four_verified_learning_areas(self):
        subjects = subjects_for_grade("5", self.catalogue)
        for subject in ("Science and Technology", "Social Studies", "Creative Arts", "Agriculture"):
            self.assertIn(subject, subjects)

    def test_junior_school_uses_integrated_science_and_pre_technical_studies(self):
        for grade in ("7", "8", "9"):
            subjects = subjects_for_grade(grade, self.catalogue)
            self.assertIn("Integrated Science", subjects)
            self.assertIn("Pre-Technical Studies", subjects)
            self.assertNotIn("Science and Technology", subjects)

    def test_grade_nine_cre_is_supported_by_direct_design_evidence(self):
        subjects = subjects_for_grade("9", self.catalogue)
        self.assertIn("Christian Religious Education", subjects)
        self.assertIn(
            "Christian Religious Education",
            self.catalogue["grades"]["9"]["catalogue_page_omissions"],
        )
        evidence = self.catalogue["grades"]["9"]["grade_specific_design_evidence"]
        self.assertTrue(any(item["learning_area"] == "Christian Religious Education" for item in evidence))

    def test_senior_school_core_and_electives_are_separate(self):
        senior = self.catalogue["senior_school"]
        core = {item["subject"] for item in senior["compulsory_core"]}
        electives = {subject for values in senior["pathway_electives"].values() for subject in values}
        self.assertIn("Community Service Learning", core)
        self.assertIn("Core Mathematics", core)
        self.assertIn("Essential Mathematics", core)
        self.assertIn("Computer Studies", electives)
        self.assertNotIn("Computer Studies", core)
        self.assertEqual(3, senior["selection_rule"]["total_electives"])

    def test_mathematics_core_options_are_mutually_exclusive(self):
        rule = self.catalogue["senior_school"]["mathematics_selection_rule"]
        self.assertIn("exactly one", rule)
        self.assertIn("do not enrol learners in both", rule.lower())

    def test_all_staged_senior_lessons_have_valid_core_or_pathway_roles(self):
        self.assertEqual([], validate_authored_staging(self.catalogue))


if __name__ == "__main__":
    unittest.main()
