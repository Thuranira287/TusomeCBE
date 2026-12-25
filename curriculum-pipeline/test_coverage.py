import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import coverage as coverage_report


class CoverageReportTests(unittest.TestCase):
    def test_reports_all_twelve_grades_without_claiming_grade_specific_mappings(self):
        report = coverage_report.build_coverage_report({"grades": {}})
        self.assertEqual({str(n) for n in range(1, 13)}, set(report["grades"]))
        for grade in report["grades"].values():
            self.assertFalse(grade["grade_specific_learning_area_mapping_confirmed"])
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

    def test_grade_mapping_reference_is_explicitly_not_grade_specific(self):
        report = coverage_report.build_coverage_report({"grades": {}})
        self.assertEqual(
            "MAXIMUM_SET_NOT_GRADE_SPECIFIC",
            report["grades"]["6"]["mapping_confidence"],
        )
        self.assertEqual(
            "CATALOGUE_CANDIDATES_NOT_GRADE_SPECIFIC",
            report["grades"]["10"]["mapping_confidence"],
        )


if __name__ == "__main__":
    unittest.main()
