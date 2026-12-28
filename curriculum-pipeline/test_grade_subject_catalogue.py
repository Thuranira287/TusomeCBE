import json
import unittest

from validate_grade_subject_mapping import (
    load_catalogue,
    subjects_for_grade,
    validate_authored_staging,
    SENIOR_CONTENT_MAP_PATH,
)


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
        senior = self.catalogue["senior_school"]
        groups = {item["group_id"]: item for item in senior["core_selection_groups"]}
        group = groups["mathematics_core"]
        self.assertEqual("EXACTLY_ONE", group["requirement"])
        self.assertEqual(
            {"Core Mathematics", "Essential Mathematics"},
            {item["subject"] for item in group["options"]},
        )
        self.assertEqual(
            {"CORE_MATHEMATICS", "ESSENTIAL_MATHEMATICS"},
            {item["option_id"] for item in group["options"]},
        )
        self.assertEqual(
            {"STEM", "SOCIAL_SCIENCES", "ARTS_AND_SPORTS_SCIENCE"},
            {pathway for item in group["options"] for pathway in item["eligible_pathways"]},
        )

    def test_each_senior_grade_has_both_math_options_available(self):
        registry = json.loads(SENIOR_CONTENT_MAP_PATH.read_text(encoding="utf-8"))
        for grade in ("10", "11", "12"):
            options = {
                entry["selection_option"]
                for entry in registry["entries"]
                if entry["grade"] == grade and entry["role"] == "CORE_SELECTION_OPTION"
            }
            self.assertEqual({"CORE_MATHEMATICS", "ESSENTIAL_MATHEMATICS"}, options)

    def test_sign_language_is_separate_and_may_be_taken_alongside_kiswahili(self):
        senior = self.catalogue["senior_school"]
        readiness = senior["sign_language_readiness"]
        self.assertEqual("Sign Language", readiness["subject"])
        self.assertEqual("Kiswahili", readiness["may_be_studied_alongside"])
        self.assertFalse(readiness["is_kiswahili_replacement"])
        self.assertEqual("METADATA_ONLY_PENDING_SPECIALIST_REVIEW", readiness["availability"])
        self.assertIn("Sign Language", senior["pathway_electives"]["SOCIAL_SCIENCES"])

    def test_all_staged_senior_lessons_have_valid_core_or_pathway_roles(self):
        self.assertEqual([], validate_authored_staging(self.catalogue))


if __name__ == "__main__":
    unittest.main()
