import copy
import contextlib
import io
import hashlib
import json
import unittest
import tempfile
from pathlib import Path
from datetime import datetime, timezone

import validate_authored_lessons as lessons


def make_lesson():
    lesson = {
        "schema_version": 1,
        "lesson_id": "g1-mathematics-counting-objects",
        "grade": "1",
        "learning_area": "Mathematical Activities",
        "topic": "Counting objects in a group",
        "sequence": 1,
        "language": "en",
        "estimated_minutes": 25,
        "learning_intentions": ["Count a group of objects using one number for each object."],
        "success_criteria": ["I can count objects once each and say the total."],
        "key_vocabulary": [{"term": "total", "meaning": "The number of objects in the whole group."}],
        "sections": [
            {"section_type": "introduction", "heading": "Look and count", "body": "Look at a small group of objects. Touch or point to one object at a time as you count. Say one number for each object so that none is missed or counted twice."},
            {"section_type": "explanation", "heading": "Count each object once", "body": "Arrange objects so that you can see each one. Point to the first object and say one. Move to the next object and say two. Continue until every object has been counted. The last number you say tells how many objects are in the group."},
            {"section_type": "worked_example", "heading": "Count four bottle tops", "body": "Place four bottle tops in a line. Point to them from left to right while saying one, two, three, four. There are four bottle tops. Move them into a circle and count again. The total remains four because the group has not gained or lost an object."},
            {"section_type": "guided_practice", "heading": "Count together", "body": "Ask a learner to arrange five safe classroom objects. Count them together, pointing to each object once. Rearrange the same objects and count again. Discuss why the total does not change when only the arrangement changes."},
            {"section_type": "independent_practice", "heading": "Try it yourself", "body": "Collect a group of between one and ten safe objects. Arrange them in a row, count each object once, and tell a partner the total. Rearrange the objects and check that the total is still the same."}
        ],
        "practice_questions": [
            {"question_id": "count-01", "prompt": "Count three objects. What number do you say last?", "expected_answer": "3", "explanation": "The last number names the total number of objects.", "difficulty": "FOUNDATION"},
            {"question_id": "count-02", "prompt": "Why should you point to each object only once?", "expected_answer": "So that no object is missed or counted twice.", "explanation": "One-to-one counting matches one number word to one object.", "difficulty": "DEVELOPING"},
            {"question_id": "count-03", "prompt": "A group of six objects is moved into a different arrangement. How many objects are there now?", "expected_answer": "6", "explanation": "Changing the arrangement does not add or remove objects.", "difficulty": "PROFICIENT"}
        ],
        "assessment_questions": [
            {"question_id": "assess-01", "prompt": "Arrange and count seven objects. State the total.", "expected_answer": "7", "mark_allocation": 2}
        ],
        "teacher_notes": ["Use safe, familiar objects and supervise learners during the activity."],
        "provenance": {
            "content_origin": "original_tusome",
            "authorship_statement": "Written independently for Tusome without copying protected textbook wording, images or exercises.",
            "created_by": "author@tusome.example",
            "created_at": "2026-12-23T10:00:00Z",
            "rights_owner": "Tusome",
            "third_party_material_used": False,
            "internal_references": []
        },
        "review_status": {
            "state": "PENDING_REVIEW",
            "reviewed_by": None,
            "reviewed_at": None,
            "reviewed_content_hash": None,
            "notes": "Awaiting independent academic review."
        }
    }
    lesson["content_hash"] = lessons.canonical_content_hash(lesson)
    return lesson


class AuthoredLessonValidationTests(unittest.TestCase):
    def test_original_lesson_passes_structural_validation_but_is_not_publishable(self):
        lesson = make_lesson()
        self.assertEqual([], lessons.validate_lesson(lesson))
        self.assertFalse(lessons.is_publishable_lesson(lesson))

    def test_content_tampering_invalidates_hash(self):
        lesson = make_lesson()
        lesson["sections"][1]["body"] += " Changed after hashing."
        self.assertIn("content_hash: does not match canonical lesson content", lessons.validate_lesson(lesson))

    def test_third_party_material_cannot_be_declared_as_original_tusome(self):
        lesson = make_lesson()
        lesson["provenance"]["third_party_material_used"] = True
        lesson["content_hash"] = lessons.canonical_content_hash(lesson)
        self.assertTrue(lessons.validate_lesson(lesson))

    def test_publication_requires_independent_reviewer_and_valid_timestamp(self):
        lesson = make_lesson()
        lesson["review_status"] = {
            "state": "APPROVED",
            "reviewed_by": "reviewer@tusome.example",
            "reviewed_at": datetime.now(timezone.utc).isoformat(),
            "reviewed_content_hash": None,
            "notes": "Reviewed for accuracy and learner suitability."
        }
        lesson["content_hash"] = lessons.canonical_content_hash(lesson)
        lesson["review_status"]["reviewed_content_hash"] = lesson["content_hash"]
        self.assertTrue(lessons.is_publishable_lesson(lesson))

    def test_author_cannot_approve_own_lesson(self):
        lesson = make_lesson()
        lesson["review_status"] = {
            "state": "APPROVED",
            "reviewed_by": lesson["provenance"]["created_by"],
            "reviewed_at": datetime.now(timezone.utc).isoformat(),
            "reviewed_content_hash": None,
            "notes": "Self approval must be rejected."
        }
        lesson["content_hash"] = lessons.canonical_content_hash(lesson)
        lesson["review_status"]["reviewed_content_hash"] = lesson["content_hash"]
        self.assertFalse(lessons.is_publishable_lesson(lesson))
        self.assertTrue(lessons.validate_lesson(lesson))

    def test_approval_is_invalidated_when_lesson_content_changes(self):
        lesson = make_lesson()
        lesson["review_status"] = {
            "state": "APPROVED",
            "reviewed_by": "independent-reviewer@tusome.example",
            "reviewed_at": datetime.now(timezone.utc).isoformat(),
            "reviewed_content_hash": None,
            "notes": "Approved original version."
        }
        lesson["content_hash"] = lessons.canonical_content_hash(lesson)
        lesson["review_status"]["reviewed_content_hash"] = lesson["content_hash"]
        lesson["sections"][0]["body"] += " Editorial change after approval."
        lesson["content_hash"] = lessons.canonical_content_hash(lesson)
        self.assertFalse(lessons.is_publishable_lesson(lesson))
        self.assertTrue(lessons.validate_lesson(lesson))

    def test_future_review_timestamp_is_rejected(self):
        lesson = make_lesson()
        lesson["review_status"] = {
            "state": "APPROVED",
            "reviewed_by": "independent-reviewer@tusome.example",
            "reviewed_at": "2999-01-01T00:00:00Z",
            "reviewed_content_hash": None,
            "notes": "Invalid future review."
        }
        lesson["content_hash"] = lessons.canonical_content_hash(lesson)
        lesson["review_status"]["reviewed_content_hash"] = lesson["content_hash"]
        self.assertFalse(lessons.is_publishable_lesson(lesson))

    def test_approval_command_records_independent_reviewer_and_exact_hash(self):
        lesson = make_lesson()
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "lesson.json"
            path.write_text(json.dumps(lesson), encoding="utf-8")
            approved = lessons.approve_lesson(path, "academic-reviewer@tusome.example")
            self.assertTrue(lessons.is_publishable_lesson(approved))
            self.assertEqual(approved["content_hash"], approved["review_status"]["reviewed_content_hash"])
            self.assertEqual("academic-reviewer@tusome.example", approved["review_status"]["reviewed_by"])

    def test_approval_command_rejects_author_identity(self):
        lesson = make_lesson()
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "lesson.json"
            path.write_text(json.dumps(lesson), encoding="utf-8")
            with self.assertRaises(ValueError):
                lessons.approve_lesson(path, lesson["provenance"]["created_by"])

    def test_review_state_does_not_change_content_hash(self):
        lesson = make_lesson()
        original_hash = lesson["content_hash"]
        lesson["review_status"]["notes"] = "Editorial workflow update."
        self.assertEqual(original_hash, lessons.canonical_content_hash(lesson))

    def test_schema_rejects_missing_practice_and_assessment_content(self):
        lesson = make_lesson()
        lesson["practice_questions"] = []
        lesson["assessment_questions"] = []
        lesson["content_hash"] = lessons.canonical_content_hash(lesson)
        errors = lessons.validate_lesson(lesson)
        self.assertTrue(any("practice_questions" in error for error in errors))
        self.assertTrue(any("assessment_questions" in error for error in errors))

    def test_duplicate_lesson_ids_fail_directory_validation_even_when_pending(self):
        lesson = make_lesson()
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            (root / "first.json").write_text(json.dumps(lesson), encoding="utf-8")
            (root / "second.json").write_text(json.dumps(lesson), encoding="utf-8")
            output = io.StringIO()
            with contextlib.redirect_stdout(output):
                total, failures = lessons.validate_directory(root)
            self.assertEqual(2, total)
            self.assertEqual(2, failures)
            self.assertEqual(2, output.getvalue().count("duplicate staged identifier"))

    def test_duplicate_id_in_pending_file_blocks_publication_of_approved_copy(self):
        approved = make_lesson()
        approved["review_status"] = {
            "state": "APPROVED",
            "reviewed_by": "independent-reviewer@tusome.example",
            "reviewed_at": datetime.now(timezone.utc).isoformat(),
            "reviewed_content_hash": None,
            "notes": "Academic review completed."
        }
        approved["content_hash"] = lessons.canonical_content_hash(approved)
        approved["review_status"]["reviewed_content_hash"] = approved["content_hash"]
        pending = make_lesson()
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            staging = root / "staging"
            output = root / "published"
            staging.mkdir()
            (staging / "approved.json").write_text(json.dumps(approved), encoding="utf-8")
            (staging / "pending.json").write_text(json.dumps(pending), encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "Duplicate staged authored lesson_id"):
                lessons.build_published_index(staging, output)

    def test_published_manifest_contains_only_independently_approved_lessons(self):
        pending = make_lesson()
        approved = make_lesson()
        approved["lesson_id"] = "g1-mathematical-activities-counting-approved"
        approved["review_status"] = {
            "state": "APPROVED",
            "reviewed_by": "independent-reviewer@tusome.example",
            "reviewed_at": datetime.now(timezone.utc).isoformat(),
            "reviewed_content_hash": None,
            "notes": "Academic review completed."
        }
        approved["content_hash"] = lessons.canonical_content_hash(approved)
        approved["review_status"]["reviewed_content_hash"] = approved["content_hash"]

        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            staging = root / "staging"
            output = root / "published"
            staging.mkdir()
            (staging / "pending.json").write_text(json.dumps(pending), encoding="utf-8")
            (staging / "approved.json").write_text(json.dumps(approved), encoding="utf-8")

            count = lessons.build_published_index(staging, output)
            manifest = json.loads((output / "manifest.json").read_text(encoding="utf-8"))

            self.assertEqual(1, count)
            self.assertEqual(1, len(manifest["lessons"]))
            self.assertEqual(approved["lesson_id"], manifest["lessons"][0]["lesson_id"])
            self.assertTrue((output / f"{approved['lesson_id']}.json").exists())
            self.assertFalse((output / f"{pending['lesson_id']}.json").exists())


if __name__ == "__main__":
    unittest.main()
