import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import sync


class KicdRedistributionRightsTests(unittest.TestCase):
    def record(self):
        return {
            "source_url": "https://drive.google.com/uc?export=download&id=licensed-source",
            "source_title": "Grade 1 English Curriculum Design",
            "source_sha256": "a" * 64,
            "rights_evidence_reference": "https://example.org/permission/LIC-001",
            "grade": "1",
            "learning_area": "English",
            "source_verified": True,
            "grade_subject_match_verified": True,
            "redistribution_authorized": True,
            "reviewed_by": "rights.reviewer@example.org",
            "reviewed_at": "2026-12-20T10:00:00+03:00",
        }

    def test_download_is_denied_when_registry_is_empty(self):
        with tempfile.TemporaryDirectory() as directory:
            registry = Path(directory) / "approved_sources.json"
            registry.write_text(json.dumps({"schema_version": 1, "sources": []}))
            with patch.object(sync, "APPROVED_SOURCES_PATH", registry):
                self.assertFalse(sync.has_redistribution_authorization(
                    self.record()["source_url"], "1", "English"
                ))

    def test_download_requires_exact_source_grade_and_learning_area(self):
        with tempfile.TemporaryDirectory() as directory:
            registry = Path(directory) / "approved_sources.json"
            registry.write_text(json.dumps({"schema_version": 1, "sources": [self.record()]}))
            with patch.object(sync, "APPROVED_SOURCES_PATH", registry):
                source = self.record()["source_url"]
                self.assertTrue(sync.has_redistribution_authorization(source, "1", "English"))
                self.assertFalse(sync.has_redistribution_authorization(source, "2", "English"))
                self.assertFalse(sync.has_redistribution_authorization(source, "1", "Kiswahili"))
                self.assertFalse(sync.has_redistribution_authorization(source + "-other", "1", "English"))

    def test_source_preflight_requires_a_verified_exact_source_permission(self):
        with tempfile.TemporaryDirectory() as directory:
            registry = Path(directory) / "approved_sources.json"
            record = self.record()
            registry.write_text(json.dumps({"schema_version": 1, "sources": [record]}))
            with patch.object(sync, "APPROVED_SOURCES_PATH", registry):
                self.assertTrue(sync.has_source_redistribution_authorization(
                    record["source_url"], "1"
                ))
                self.assertFalse(sync.has_source_redistribution_authorization(
                    record["source_url"], "2"
                ))

    def test_download_is_denied_without_redistribution_permission(self):
        with tempfile.TemporaryDirectory() as directory:
            registry = Path(directory) / "approved_sources.json"
            record = self.record()
            record["redistribution_authorized"] = False
            registry.write_text(json.dumps({"schema_version": 1, "sources": [record]}))
            with patch.object(sync, "APPROVED_SOURCES_PATH", registry):
                self.assertFalse(sync.has_redistribution_authorization(
                    record["source_url"], "1", "English"
                ))


if __name__ == "__main__":
    unittest.main()
