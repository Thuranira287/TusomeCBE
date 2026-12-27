import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import coverage as coverage_report


class CoverageReportTests(unittest.TestCase):
    def test_reports_all_twelve_grades_with_explicit_mapping_scope(self):
        report = coverage_report.build_coverage_report({"grades": {}})
        self.assertEqual({str(n) for n in range(1, 13)}, set(report["grades"]))
        for number, grade in report["grades"].items():
            self.assertEqual(number in {str(n) for n in range(4, 13)}, grade["grade_specific_learning_area_mapping_confirmed"])
            self.assertEqual(0, grade["totals"]["published_authored_lessons"])
            self.assertEqual(0, grade["totals"]["rights_and_review_approved_curriculum_units"])

    def test_pending_original_lesson_is_counted_but_not_as_available_content(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            staging = root / "staging"
            published = root / "published"
            corpus = root / "corpus"
            staging.mkdir()
            published.mkdir()
            corpus.mkdir()
            lesson = {
                "lesson_id": "g1-mathematical-activities-counting-objects",
                "grade": "1",
                "learning_area": "Mathematical Activities",
                "review_status": {"state": "PENDING_REVIEW"},
            }
            (staging / "lesson.json").write_text(json.dumps(lesson), encoding="utf-8")
            with patch.object(coverage_report, "validate_lesson", return_value=[]), patch.object(
                coverage_report, "is_publishable_lesson", return_value=False
            ):
                report = coverage_report.build_coverage_report(
                    {"grades": {}}, staging, published, corpus
                )
            area = report["grades"]["1"]["content_by_learning_area"]["Mathematical Activities"]
            self.assertEqual(1, area["authored_lessons"]["authored_files"])
            self.assertEqual(1, area["authored_lessons"]["pending_review"])
            self.assertFalse(area["learner_content_available"])

    def test_unapproved_curriculum_corpus_file_is_excluded(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            staging = root / "staging"
            published = root / "published"
            corpus = root / "corpus"
            staging.mkdir()
            published.mkdir()
            corpus.mkdir()
            (corpus / "legacy.json").write_text(json.dumps({
                "unit_id": "legacy-g2-math",
                "grade": "2",
                "learning_area": "Mathematics",
            }), encoding="utf-8")
            with patch.object(coverage_report, "is_publishable_unit", return_value=False):
                report = coverage_report.build_coverage_report(
                    {"grades": {}}, staging, published, corpus
                )
            area = report["grades"]["2"]["content_by_learning_area"]["Mathematics"]
            self.assertEqual(1, area["curriculum_units"]["excluded_units"])
            self.assertFalse(area["learner_content_available"])

    def test_published_manifest_requires_matching_identity_and_content_hash(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            published = root / "published"
            published.mkdir()
            lesson = {
                "lesson_id": "g1-math-counting",
                "grade": "1",
                "learning_area": "Mathematical Activities",
                "content_hash": "a" * 64,
            }
            (published / "lesson.json").write_text(json.dumps(lesson), encoding="utf-8")
            (published / "manifest.json").write_text(json.dumps({
                "lessons": [
                    {
                        "lesson_id": "g1-math-counting",
                        "grade": "1",
                        "learning_area": "Mathematical Activities",
                        "content_hash": "b" * 64,
                        "path": "lesson.json",
                    },
                    {
                        "lesson_id": "g1-math-counting",
                        "grade": "1",
                        "learning_area": "Mathematical Activities",
                        "content_hash": "a" * 64,
                        "path": "../lesson.json",
                    },
                ]
            }), encoding="utf-8")
            with patch.object(coverage_report, "is_publishable_lesson", return_value=True):
                self.assertEqual({}, coverage_report._published_authored_lessons(published))

    def test_catalogue_reference_areas_are_visible_as_missing_content(self):
        report = coverage_report.build_coverage_report({"grades": {}})
        grade_one = report["grades"]["1"]["content_by_learning_area"]
        self.assertIn("Mathematical Activities", grade_one)
        area = grade_one["Mathematical Activities"]
        self.assertTrue(area["catalogue_reference_only"])
        self.assertFalse(area["learner_content_available"])
        self.assertEqual(0, area["authored_lessons"]["published"])
        self.assertEqual(0, area["curriculum_units"]["rights_and_review_approved_units"])

    def test_grade_mapping_reference_reports_catalogue_listing_scope(self):
        report = coverage_report.build_coverage_report({"grades": {}})
        self.assertEqual(
            "GRADE_SPECIFIC_KICD_CATALOGUE_SUBJECT_LISTING",
            report["grades"]["6"]["mapping_confidence"],
        )
        self.assertEqual(
            "GRADE_SPECIFIC_SENIOR_CATALOGUE_CORE_AND_ELECTIVE_CLASSIFICATION",
            report["grades"]["10"]["mapping_confidence"],
        )

    def test_ebook_inventory_distinguishes_listing_from_rights_clearance(self):
        report = coverage_report.build_coverage_report(
            {"grades": {}},
            ebook_catalogue={
                "verified_ebook_inventory": [
                    {
                        "grade": 2,
                        "learning_area": "English",
                        "title": "English Grade 2 Pupils Book",
                        "availability": "listed",
                        "rights_status": "not_cleared",
                    }
                ]
            },
        )
        grade_two = report["grades"]["2"]["ebook_inventory"]
        self.assertEqual("LISTED_RIGHTS_NOT_CLEARED", grade_two["status"])
        self.assertEqual(1, grade_two["listed_resource_count"])
        self.assertEqual(0, grade_two["rights_cleared_resource_count"])
        self.assertEqual(
            "NO_GRADE_SPECIFIC_LISTING_VERIFIED",
            report["grades"]["8"]["ebook_inventory"]["status"],
        )

    def test_ebook_rights_clearance_is_counted_only_for_explicit_approved_status(self):
        report = coverage_report.build_coverage_report(
            {"grades": {}},
            ebook_catalogue={
                "verified_ebook_inventory": [
                    {
                        "grade": 10,
                        "learning_area": "English",
                        "title": "Candidate resource",
                        "availability": "listed",
                        "rights_status": "not_cleared",
                    },
                    {
                        "grade": 10,
                        "learning_area": "Kiswahili",
                        "title": "Licensed resource",
                        "availability": "listed",
                        "rights_status": "licensed",
                    },
                ]
            },
        )
        inventory = report["grades"]["10"]["ebook_inventory"]
        self.assertEqual("RIGHTS_CLEARED_RESOURCE_LISTED", inventory["status"])
        self.assertEqual(2, inventory["listed_resource_count"])
        self.assertEqual(1, inventory["rights_cleared_resource_count"])

    def test_grade_nine_cre_design_evidence_and_catalogue_page_omission_are_both_explicit(self):
        report = coverage_report.build_coverage_report({"grades": {}})
        grade_nine = report["grades"]["9"]
        self.assertIn("Christian Religious Education", grade_nine["learning_area_reference"])
        self.assertIn("Christian Religious Education", grade_nine["catalogue_page_omissions"])
        self.assertTrue(grade_nine["grade_specific_design_evidence"])
        self.assertEqual(
            "grade_specific_subject_availability_only_not_strand_or_outcome_alignment",
            grade_nine["grade_specific_mapping_scope"],
        )

    def test_senior_school_report_keeps_core_and_pathway_electives_separate(self):
        report = coverage_report.build_coverage_report({"grades": {}})
        senior = report["grades"]["10"]
        core_names = {item["subject"] for item in senior["compulsory_core"]}
        self.assertIn("Community Service Learning", core_names)
        self.assertIn("Core Mathematics", core_names)
        self.assertIn("Essential Mathematics", core_names)
        self.assertIn("Computer Studies", senior["pathway_electives"]["STEM"])
        self.assertNotIn("Computer Studies", core_names)
        self.assertTrue(senior["universal_programmes"])


if __name__ == "__main__":
    unittest.main()
