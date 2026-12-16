
import unittest
import re
from volume_splitter import GRADE_WORD

class TestVolumeSplitter(unittest.TestCase):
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
