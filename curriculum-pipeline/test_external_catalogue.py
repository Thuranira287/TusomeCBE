import json
import unittest
from pathlib import Path


ROOT = Path(__file__).parent


class KecEbookInventoryTests(unittest.TestCase):
    def setUp(self):
        self.catalogue = json.loads(
            (ROOT / "kec_resource_catalogue.json").read_text(encoding="utf-8")
        )

    def test_scope_is_limited_to_grade_one_to_twelve_subject_ebooks(self):
        scope = self.catalogue["product_scope"]
        self.assertEqual(scope["grades"], list(range(1, 13)))
        self.assertEqual(
            scope["content_types"],
            ["learner_textbooks", "subject_ebooks", "open_licensed_textbooks"],
        )
        self.assertIn("video_lessons", scope["excluded_content_types"])
        self.assertIn("radio_lessons", scope["excluded_content_types"])

    def test_inventory_contains_only_subject_learner_books(self):
        for resource in self.catalogue["verified_ebook_inventory"]:
            with self.subTest(title=resource["title"]):
                self.assertIn(resource["grade"], range(1, 13))
                self.assertIn(resource["learning_area"], {
                    "English", "Kiswahili", "Mathematical Activities"
                })
                self.assertIn(resource["resource_type"], {
                    "learner_textbook", "learner_textbook_series"
                })
                self.assertEqual(resource["rights_status"], "not_cleared")

    def test_third_party_content_is_not_integrated_or_linked_in_learner_app(self):
        scope = self.catalogue["product_scope"]
        self.assertFalse(scope["learner_external_links"])
        self.assertFalse(scope["third_party_content_embedded_in_app"])
        self.assertFalse(scope["third_party_content_downloaded"])

    def test_rights_clearance_is_required_before_ingestion(self):
        policy = self.catalogue["rights_policy"]
        self.assertEqual(policy["default_status"], "not_cleared")
        self.assertTrue(policy["no_copying_or_ingestion_without_resource_specific_permission"])
        self.assertTrue(policy["commercial_subscription_reuse_requires_explicit_commercial_rights"])

    def test_senior_school_is_not_inferred_from_legacy_secondary_books(self):
        coverage = self.catalogue["catalogue_coverage"]
        for grade in ("grades_10_to_12",):
            self.assertIn("does not establish Grade 10–12", coverage[grade])


if __name__ == "__main__":
    unittest.main()
