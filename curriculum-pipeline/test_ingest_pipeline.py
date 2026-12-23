import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import ingest


class BuildIndexTests(unittest.TestCase):

    def test_content_hash_matches_shared_canonical_json_fixture(self):
        unit = {"z": [True, None, "x"], "b": "text", "a": 1}
        self.assertEqual(
            "68f677337c586dbb9f6830b3e8e1b1f13241a7797ec356952f6dab33d8906a5c",
            ingest.content_hash(unit),
        )

    def make_unit(self):
        unit = {
            "unit_id": "g10-stem-computer-studies-test",
            "grade": "10",
            "learning_area": "Computer Studies",
            "strand": {"title": "Programming"},
            "sub_strand": {"title": "Algorithms"},
            "learning_outcomes": ["Explain algorithms"],
            "provenance": {
                "source_title": "Curriculum Design",
                "source_url": "https://kicd.ac.ke/example.pdf",
                "publisher": "Kenya Institute of Curriculum Development (KICD)",
                "page_range": "10-12",
                "source_sha256": "a" * 64,
                "rights_evidence_reference": "https://kicd.ac.ke/rights/verification-record",
                "extracted_at": "2026-01-01T00:00:00Z",
            },
            "review_status": {"approved": True, "revoked": False, "reviewed_by": "content.reviewer@tusome.co.ke", "reviewed_at": "2026-01-01T00:00:00Z"},
        }
        unit["content_hash"] = ingest.content_hash(unit)
        return unit

    def write_authorized_source_registry(self, root, unit):
        provenance = unit["provenance"]
        registry = {
            "schema_version": 1,
            "sources": [{
                "source_url": provenance["source_url"],
                "source_title": provenance["source_title"],
                "source_sha256": provenance["source_sha256"],
                "rights_evidence_reference": provenance["rights_evidence_reference"],
                "grade": unit["grade"],
                "learning_area": unit["learning_area"],
                "source_verified": True,
                "grade_subject_match_verified": True,
                "redistribution_authorized": True,
                "reviewed_by": "source.reviewer@tusome.co.ke",
                "reviewed_at": "2026-01-01T00:00:00Z",
            }],
        }
        registry_dir = root / "registry"
        registry_dir.mkdir(exist_ok=True)
        path = registry_dir / "approved_sources.json"
        path.write_text(json.dumps(registry), encoding="utf-8")
        return path

    def test_grade_one_units_pass_publication_grade_validation(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            unit = self.make_unit()
            unit["grade"] = "1"
            unit["learning_area"] = "Mathematical Activities"
            unit["strand"]["code"] = "1.0"
            unit["sub_strand"].update({"code": "1.1", "suggested_lessons": 3})
            unit["core_competencies"] = []
            unit["values"] = []
            unit["pcis"] = []
            unit["key_inquiry_questions"] = []
            unit["assessment"] = {}
            unit["language"] = "en"
            unit["content_hash"] = ingest.content_hash(unit)
            registry = self.write_authorized_source_registry(root, unit)
            with patch.object(ingest, "APPROVED_SOURCES_PATH", registry):
                self.assertTrue(ingest.is_publishable_unit(unit))
                errors = ingest.validate_unit(unit)
                self.assertEqual([], errors)

    def test_build_index_ignores_manifest_and_index_metadata(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            (root / "manifest.json").write_text(json.dumps({"units": []}), encoding="utf-8")
            (root / "index.json").write_text("[]", encoding="utf-8")
            valid = self.make_unit()
            (root / "approved.json").write_text(json.dumps(valid), encoding="utf-8")
            output = root / "index.json"
            source_registry = self.write_authorized_source_registry(root, valid)
            with patch.object(ingest, "CORPUS_DIR", root), patch.object(ingest, "INDEX_PATH", output), patch.object(ingest, "APPROVED_SOURCES_PATH", source_registry):
                ingest.build_index()
            entries = json.loads(output.read_text(encoding="utf-8"))
            self.assertEqual([valid["unit_id"]], [entry["unit_id"] for entry in entries])

    def test_build_index_excludes_unapproved_and_hash_tampered_units(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            valid = self.make_unit()
            unapproved = self.make_unit()
            unapproved["unit_id"] = "unapproved"
            unapproved["review_status"]["approved"] = False
            tampered = self.make_unit()
            tampered["unit_id"] = "tampered"
            tampered["learning_outcomes"] = ["Changed after approval"]
            for name, unit in (("valid.json", valid), ("unapproved.json", unapproved), ("tampered.json", tampered)):
                (root / name).write_text(json.dumps(unit), encoding="utf-8")
            output = root / "index.json"
            source_registry = self.write_authorized_source_registry(root, valid)
            with patch.object(ingest, "CORPUS_DIR", root), patch.object(ingest, "INDEX_PATH", output), patch.object(ingest, "APPROVED_SOURCES_PATH", source_registry):
                ingest.build_index()
            entries = json.loads(output.read_text(encoding="utf-8"))
            self.assertEqual([valid["unit_id"]], [entry["unit_id"] for entry in entries])

    def test_build_index_excludes_units_without_explicit_source_authorization(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            unit = self.make_unit()
            (root / "unit.json").write_text(json.dumps(unit), encoding="utf-8")
            output = root / "index.json"
            missing_registry = root / "registry" / "missing-approved-sources.json"
            with patch.object(ingest, "CORPUS_DIR", root), patch.object(ingest, "INDEX_PATH", output), patch.object(ingest, "APPROVED_SOURCES_PATH", missing_registry):
                ingest.build_index()
            self.assertEqual([], json.loads(output.read_text(encoding="utf-8")))


if __name__ == "__main__":
    unittest.main()
