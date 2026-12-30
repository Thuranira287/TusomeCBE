import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import import_authored_lessons as importer


class FakeResponse:
    def __init__(self, status_code=201, payload=None, text=""):
        self.status_code = status_code
        self._payload = payload or {}
        self.text = text

    @property
    def ok(self):
        return 200 <= self.status_code < 300

    def json(self):
        return self._payload


class FakeSession:
    def __init__(self, response=None):
        self.headers = {}
        self.response = response or FakeResponse(payload={
            "lessonId": "g4-math-test-place-value",
            "contentHash": "a" * 64,
            "status": "PENDING_REVIEW",
        })
        self.calls = []

    def post(self, url, **kwargs):
        self.calls.append((url, kwargs))
        return self.response


class AuthoredLessonImportTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.directory = Path(self.temp.name)
        self.lesson = {
            "schema_version": 1,
            "lesson_id": "g4-math-test-place-value",
            "grade": "4",
            "learning_area": "Mathematics",
            "topic": "Place value",
            "sequence": 1,
            "language": "en",
            "estimated_minutes": 30,
            "learning_intentions": ["Explain place value using tens and ones."],
            "success_criteria": ["I can identify tens and ones."],
            "sections": [
                {"section_type": "introduction", "heading": "Start", "body": "This is a sufficiently detailed introduction to place value for a learner."},
                {"section_type": "explanation", "heading": "Learn", "body": "This is a sufficiently detailed explanation of place value and how tens and ones represent a number."},
                {"section_type": "reflection", "heading": "Reflect", "body": "Explain how you would check your understanding of tens and ones."},
            ],
            "practice_questions": [
                {"question_id": "place-value-p1", "prompt": "What is the value of 3 in 34?", "expected_answer": "30", "explanation": "The 3 is in the tens place, so its value is thirty.", "difficulty": "FOUNDATION"},
                {"question_id": "place-value-p2", "prompt": "What is the value of 4 in 34?", "expected_answer": "4", "explanation": "The 4 is in the ones place, so its value is four.", "difficulty": "FOUNDATION"},
                {"question_id": "place-value-p3", "prompt": "Write 47 in expanded form.", "expected_answer": "40 + 7", "explanation": "Four tens are forty and seven ones are seven.", "difficulty": "DEVELOPING"},
            ],
            "assessment_questions": [{"question_id": "place-value-a1", "prompt": "Write 47 in expanded form.", "expected_answer": "40 + 7", "mark_allocation": 2}],
            "provenance": {
                "content_origin": "original_tusome",
                "authorship_statement": "Original Tusome-authored material with independent examples and assessment questions.",
                "created_by": "Tusome Content Team",
                "created_at": "2026-12-29T10:00:00Z",
                "rights_owner": "Tusome",
                "third_party_material_used": False,
                "internal_references": [],
            },
            "content_hash": "",
            "review_status": {
                "state": "PENDING_REVIEW",
                "reviewed_by": None,
                "reviewed_at": None,
                "reviewed_content_hash": None,
                "notes": "Awaiting administrator review.",
            },
        }
        self.lesson["content_hash"] = importer.canonical_content_hash(self.lesson)
        self.path = self.directory / f"{self.lesson['lesson_id']}.json"
        self.path.write_text(json.dumps(self.lesson), encoding="utf-8")

    def tearDown(self):
        self.temp.cleanup()

    @patch.object(importer, "validate_lesson", return_value=[])
    def test_preflight_accepts_valid_pending_lesson(self, _validator):
        loaded = importer.load_pending_lessons(self.directory)
        self.assertEqual(1, len(loaded))
        self.assertEqual(self.lesson["lesson_id"], loaded[0][1]["lesson_id"])

    @patch.object(importer, "validate_lesson", return_value=["invalid"])
    def test_preflight_rejects_invalid_lesson(self, _validator):
        with self.assertRaisesRegex(ValueError, "validation failed"):
            importer.load_pending_lessons(self.directory)

    @patch.object(importer, "validate_lesson", return_value=[])
    def test_preflight_rejects_approved_lesson(self, _validator):
        self.lesson["review_status"]["state"] = "APPROVED"
        self.path.write_text(json.dumps(self.lesson), encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "Only PENDING_REVIEW"):
            importer.load_pending_lessons(self.directory)

    @patch.object(importer, "validate_lesson", return_value=[])
    def test_dry_run_never_posts(self, _validator):
        loaded = importer.load_pending_lessons(self.directory)
        session = FakeSession()
        importer.import_lessons(loaded, session, "https://api.example.org", False)
        self.assertEqual([], session.calls)

    @patch.object(importer, "validate_lesson", return_value=[])
    def test_apply_posts_exact_content_and_hash(self, _validator):
        loaded = importer.load_pending_lessons(self.directory)
        session = FakeSession(response=FakeResponse(payload={
            "lessonId": self.lesson["lesson_id"],
            "contentHash": self.lesson["content_hash"],
            "status": "PENDING_REVIEW",
        }))
        importer.import_lessons(loaded, session, "https://api.example.org", True)
        self.assertEqual(1, len(session.calls))
        url, kwargs = session.calls[0]
        self.assertEqual("https://api.example.org/v1/admin/authored-lessons/staging", url)
        self.assertEqual(self.path.read_text(encoding="utf-8"), kwargs["json"]["rawJsonText"])
        self.assertEqual(self.lesson["content_hash"], kwargs["json"]["contentHash"])


if __name__ == "__main__":
    unittest.main()
