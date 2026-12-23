import json
import unittest
from pathlib import Path


ROOT = Path(__file__).parent


class ExternalLearningResourceCatalogueTests(unittest.TestCase):
    def setUp(self):
        self.catalogue = json.loads(
            (ROOT / "kec_resource_catalogue.json").read_text(encoding="utf-8")
        )

    def test_grade_catalogue_covers_grade_one_to_nine(self):
        grades = [item["grade"] for item in self.catalogue["grade_catalogues"]]
        self.assertEqual(grades, list(range(1, 10)))

    def test_grade_resources_are_external_link_only(self):
        for item in self.catalogue["grade_catalogues"]:
            with self.subTest(grade=item["grade"]):
                self.assertEqual(item["access_mode"], "external_link_only")
                self.assertTrue(item["url"].startswith("https://lms.kec.ac.ke/"))

    def test_reuse_is_denied_by_default(self):
        policy = self.catalogue["integration_policy"]
        self.assertFalse(policy["download_allowed_by_default"])
        self.assertFalse(policy["embedding_allowed_by_default"])
        self.assertFalse(policy["caching_allowed_by_default"])
        self.assertFalse(policy["ai_ingestion_allowed_by_default"])
        self.assertFalse(policy["redistribution_allowed_by_default"])

    def test_oer_catalogue_requires_resource_specific_license_review(self):
        oer = next(
            item for item in self.catalogue["additional_catalogues"]
            if item["title"] == "KEC Open Educational Resources catalogue"
        )
        self.assertEqual(oer["access_mode"], "resource_specific_license_review")


if __name__ == "__main__":
    unittest.main()
