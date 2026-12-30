import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import sync_published_units as sync


class FakeResponse:
    def __init__(self, status_code=200, text="{}", payload=None):
        self.status_code = status_code
        self.text = text
        self._payload = payload if payload is not None else {}

    @property
    def ok(self):
        return 200 <= self.status_code < 300

    def json(self):
        return self._payload

    def raise_for_status(self):
        if not self.ok:
            raise RuntimeError(f"HTTP {self.status_code}")


class FakeSession:
    def __init__(self, sources=None, post_response=None):
        self.headers = {}
        self.sources = sources or []
        self.post_response = post_response or FakeResponse(payload={"ok": True})
        self.get_calls = []
        self.post_calls = []

    def get(self, url, **kwargs):
        self.get_calls.append((url, kwargs))
        return FakeResponse(payload=self.sources)

    def post(self, url, **kwargs):
        self.post_calls.append((url, kwargs))
        return self.post_response


class CurriculumSyncTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.corpus = Path(self.temp.name)
        self.unit = {
            "unit_id": "g4-math-test-unit",
            "grade": "4",
            "learning_area": "Mathematics",
            "content_hash": "a" * 64,
            "provenance": {
                "source_url": "https://kicd.ac.ke/test.pdf",
                "source_title": "KICD Mathematics Grade 4",
                "source_sha256": "b" * 64,
                "publisher": sync.PUBLISHER,
                "rights_evidence_reference": "https://kicd.ac.ke/rights/test",
            },
            "review_status": {
                "approved": True,
                "revoked": False,
                "reviewed_by": "content-reviewer@example.org",
                "reviewed_at": "2026-12-01T10:00:00Z",
            },
        }
        self.path = self.corpus / f"{self.unit['unit_id']}.json"
        self.path.write_text(json.dumps(self.unit), encoding="utf-8")
        self.approved_source = {
            "sourceId": "f1d0b2d4-7e16-4b9e-a4e0-c9b4aab91f11",
            "sourceUrl": self.unit["provenance"]["source_url"],
            "sourceTitle": self.unit["provenance"]["source_title"],
            "sourceSha256": self.unit["provenance"]["source_sha256"],
            "publisher": sync.PUBLISHER,
            "grade": "4",
            "learningArea": "Mathematics",
            "rightsEvidenceReference": self.unit["provenance"]["rights_evidence_reference"],
            "approvedBy": "source-approver-user-id",
            "approvedAt": 1796120000000,
            "active": True,
        }

    def tearDown(self):
        self.temp.cleanup()

    @patch.object(sync, "is_publishable_unit", return_value=True)
    def test_load_units_accepts_only_exact_unit_file(self, _validator):
        loaded = sync.load_units(self.corpus)
        self.assertEqual(1, len(loaded))
        self.assertEqual(self.unit["unit_id"], loaded[0][1]["unit_id"])

    @patch.object(sync, "is_publishable_unit", return_value=False)
    def test_load_units_rejects_unapproved_or_invalid_unit(self, _validator):
        with self.assertRaisesRegex(ValueError, "not approved"):
            sync.load_units(self.corpus)

    def test_source_match_requires_active_approved_backend_record(self):
        units = [(self.path, self.unit)]
        sync.validate_source_matches(units, [self.approved_source])
        with self.assertRaisesRegex(ValueError, "no matching active"):
            sync.validate_source_matches(units, [])

    def test_source_key_does_not_ignore_hash_or_rights_evidence(self):
        changed = dict(self.approved_source, sourceSha256="c" * 64)
        with self.assertRaisesRegex(ValueError, "no matching active"):
            sync.validate_source_matches([(self.path, self.unit)], [changed])

    def test_dry_run_never_posts_publication(self):
        session = FakeSession()
        count = sync.synchronize([(self.path, self.unit)], session, "https://api.example.org", "v-test", False)
        self.assertEqual(1, count)
        self.assertEqual([], session.post_calls)

    def test_apply_posts_exact_reviewed_file_and_hash(self):
        session = FakeSession()
        sync.synchronize([(self.path, self.unit)], session, "https://api.example.org", "v-test", True)
        self.assertEqual(1, len(session.post_calls))
        url, kwargs = session.post_calls[0]
        self.assertEqual("https://api.example.org/v1/admin/curriculum/publish", url)
        self.assertEqual(self.path.read_text(encoding="utf-8"), kwargs["json"]["rawJsonText"])
        self.assertEqual(self.unit["content_hash"], kwargs["json"]["contentHash"])
        self.assertEqual(self.unit["unit_id"], kwargs["json"]["unitId"])

    def test_apply_stops_on_backend_publication_failure(self):
        session = FakeSession(post_response=FakeResponse(status_code=403, text="forbidden"))
        with self.assertRaisesRegex(RuntimeError, "HTTP 403"):
            sync.synchronize([(self.path, self.unit)], session, "https://api.example.org", "v-test", True)


if __name__ == "__main__":
    unittest.main()
