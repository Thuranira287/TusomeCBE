
import unittest
import re
from volume_splitter import GRADE_WORD
from sync import discover_lower_primary_subjects

class TestVolumeSplitter(unittest.TestCase):
    def test_grade_one_is_supported_by_lower_primary_splitter(self):
        self.assertEqual("GRADE ONE", GRADE_WORD["1"])
        self.assertEqual({"1", "2", "3"}, set(GRADE_WORD))

    def test_lower_primary_catalogue_discovers_grade_one_to_three_subjects(self):
        html = """
        <a href="https://drive.google.com/file/d/english-id/view">Grade 1-3 English Curriculum</a>
        <a href="https://drive.google.com/file/d/math-id/view">Grade 1-3 Mathematical Activities</a>
        <a href="https://drive.google.com/file/d/ire-id/view">Grade 1-3 Islamic Religious Education</a>
        """
        subjects = discover_lower_primary_subjects(html)
        self.assertEqual(
            {
                "English": "https://drive.google.com/uc?export=download&id=english-id",
                "Mathematical Activities": "https://drive.google.com/uc?export=download&id=math-id",
                "Islamic Religious Education": "https://drive.google.com/uc?export=download&id=ire-id",
            },
            subjects,
        )

    def test_lower_primary_catalogue_rejects_ambiguous_shared_source(self):
        html = """
        <a href="https://drive.google.com/file/d/shared-id/view">Grade 1-3 Creative Activities</a>
        <a href="https://drive.google.com/file/d/shared-id/view">Grade 1-3 Indigenous Languages</a>
        """
        self.assertEqual(
            {
                "Combined Learning Areas - Creative Activities and Indigenous Languages":
                    "https://drive.google.com/uc?export=download&id=shared-id"
            },
            discover_lower_primary_subjects(html),
        )

    def test_grade_heading_regex(self):
        sample_text = """
MOVEMENT ACTIVITIES
2
Property of the Government of Kenya
GRADE ONE
Basic movement skills: Locomotor skill: walking
Strand Sub - strand Specific learning outcomes
"""
        word = GRADE_WORD["1"]
        # The regex from volume_splitter.py
        regex = rf"^\s*{word}\s*$"
        match = re.search(regex, sample_text, re.MULTILINE)
        self.assertIsNotNone(match, "Should match 'GRADE ONE' heading")

        # Test failure case
        fail_text = "This is not GRADE ONE heading"
        match = re.search(regex, fail_text, re.MULTILINE)
        self.assertIsNone(match)

if __name__ == "__main__":
    unittest.main()
