"""
Tusome CBE — Grade/Subject Mapping Validator
================================================
Checks that every unit in curriculum-corpus/ is tagged with a grade+subject
combination that actually exists in KICD's structure for that grade — catching
mis-tagged content (wrong grade, misspelled subject, Senior School unit missing its
pathway tag) before it ever reaches a learner's device via the publish pipeline.

Run this in CI (see .github/workflows/publish-content.yml — add a step calling this
before the publish step, so a mis-tagged unit blocks publishing rather than reaching
learners) and locally after every approve batch:

    python3 validate_grade_subject_mapping.py
"""
import json
import sys
from pathlib import Path

from domain_subjects import KNOWN_SENIOR_SCHOOL_SUBJECTS
from ingest import is_publishable_unit

ROOT = Path(__file__).parent
CORPUS_DIR = ROOT.parent / "curriculum-corpus"

# Confirmed directly against KICD's Grade 5 listing page (fetched 2026-08-17) — the
# canonical subject list for Grades 4-9. Individual grades may not offer every subject
# (e.g. foreign languages vary by school), so this is a MAXIMUM set — a unit's subject
# not being in this list is a real error; a grade not offering every subject in this
# list is normal and not flagged.
UPPER_PRIMARY_JSS_SUBJECTS = {
    "Agriculture", "Arabic", "Creative Arts", "CRE", "English", "French", "German",
    "HRE", "Indigenous Language", "IRE", "Kiswahili", "Mandarin", "Mathematics",
    "Science and Technology", "Social Studies",
}

LOWER_PRIMARY_SUBJECTS = {
    "English", "Kiswahili", "Mathematical Activities", "Environmental Activities",
    "Creative Activities", "CRE", "IRE", "HRE", "Christian Religious Education",
    "Islamic Religious Education", "Hindu Religious Education",
    "Indigenous Language", "Indigenous Languages",
}

SENIOR_SCHOOL_SUBJECTS = set(KNOWN_SENIOR_SCHOOL_SUBJECTS)


def validate() -> list[str]:
    errors = []
    for f in CORPUS_DIR.glob("*.json"):
        if f.name in ("index.json", "manifest.json"):
            continue
        unit = json.loads(f.read_text())
        if not is_publishable_unit(unit):
            continue  # only publication-eligible units can reach learners
        grade = unit.get("grade")
        subject = unit.get("learning_area")
        unit_id = unit.get("unit_id", f.name)

        if grade is None or subject is None:
            errors.append(f"{unit_id}: missing grade or learning_area field")
            continue

        grade_num = int(grade)

        if grade_num <= 3:
            if subject not in LOWER_PRIMARY_SUBJECTS:
                errors.append(
                    f"{unit_id}: grade {grade} subject '{subject}' is not in the known "
                    f"Grade 1-3 Lower Primary learning-area list — verify the exact "
                    f"learning-area name against the grade-specific KICD source"
                )
        elif grade_num < 10:
            if subject not in UPPER_PRIMARY_JSS_SUBJECTS:
                errors.append(
                    f"{unit_id}: grade {grade} subject '{subject}' is not in the known "
                    f"Grade 4-9 subject list — check for a typo or a subject this list "
                    f"needs updating to include"
                )
        else:
            if subject not in SENIOR_SCHOOL_SUBJECTS:
                errors.append(
                    f"{unit_id}: grade {grade} subject '{subject}' is not in the known "
                    f"Senior School subject list (domain_subjects.py) — check spelling "
                    f"against SeniorSchoolPathway.kt's canonical list"
                )
            pathway = unit.get("senior_school_pathway")
            is_core = unit.get("senior_school_compulsory_core", False)
            if pathway is None and not is_core:
                errors.append(
                    f"{unit_id}: grade {grade} unit has neither senior_school_pathway "
                    f"nor senior_school_compulsory_core=true — a Senior School unit "
                    f"must be one or the other, or a learner's pathway-filtered "
                    f"curriculum screen will silently never show it"
                )

        if not unit.get("review_status", {}).get("approved"):
            errors.append(f"{unit_id}: present in curriculum-corpus/ but review_status.approved is not true")

    return errors


if __name__ == "__main__":
    errors = validate()
    if errors:
        print(f"FOUND {len(errors)} grade/subject mapping issue(s):\n")
        for e in errors:
            print(f"  ✗ {e}")
        sys.exit(1)
    else:
        print("All corpus units have valid, correctly-tagged grade/subject combinations.")
        sys.exit(0)
