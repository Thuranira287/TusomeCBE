"""Validate grade-specific KICD catalogue subject eligibility.

Catalogue checks establish subject availability only. They do not claim strand,
sub-strand, learning-outcome, sequence or assessment alignment.
"""
import json
import sys
from pathlib import Path

from ingest import is_publishable_unit

ROOT = Path(__file__).parent
CORPUS_DIR = ROOT.parent / "curriculum-corpus"
LESSON_STAGING_DIR = ROOT / "authored-lessons" / "staging"
CATALOGUE_PATH = ROOT / "grade_subject_catalogue.json"

LOWER_PRIMARY_SUBJECTS = {
    "English", "Kiswahili", "Mathematical Activities", "Environmental Activities",
    "Creative Activities", "CRE", "IRE", "HRE", "Christian Religious Education",
    "Islamic Religious Education", "Hindu Religious Education",
    "Indigenous Language", "Indigenous Languages",
}


def load_catalogue() -> dict:
    return json.loads(CATALOGUE_PATH.read_text(encoding="utf-8"))


def subjects_for_grade(grade: str, catalogue: dict) -> set[str]:
    number = int(grade)
    if number <= 3:
        return LOWER_PRIMARY_SUBJECTS
    if number <= 9:
        item = catalogue["grades"][grade]
        return set(
            item.get("required_learning_areas", [])
            + item.get("religious_education_choices", [])
            + item.get("optional_languages", [])
        )
    senior = catalogue["senior_school"]
    return set(senior["catalogue_subjects_by_grade"][grade])


def validate_authored_staging(catalogue: dict) -> list[str]:
    errors = []
    if not LESSON_STAGING_DIR.exists():
        return errors
    senior = catalogue["senior_school"]
    senior_core = {item["subject"] for item in senior["compulsory_core"]}
    senior_electives = {
        subject
        for subjects in senior["pathway_electives"].values()
        for subject in subjects
    }
    universal = {item["name"] for item in senior["universal_programmes"]}

    for path in sorted(LESSON_STAGING_DIR.glob("*.json")):
        try:
            lesson = json.loads(path.read_text(encoding="utf-8"))
        except (OSError, json.JSONDecodeError) as error:
            errors.append(f"{path.name}: invalid JSON ({error})")
            continue
        grade = str(lesson.get("grade", ""))
        subject = lesson.get("learning_area")
        if grade not in {str(n) for n in range(1, 13)} or not subject:
            errors.append(f"{path.name}: missing or invalid grade/learning_area")
            continue
        if subject not in subjects_for_grade(grade, catalogue):
            errors.append(
                f"{lesson.get('lesson_id', path.name)}: '{subject}' is not listed "
                f"for Grade {grade} in the grade-specific KICD catalogue snapshot"
            )
            continue
        if int(grade) >= 10:
            if subject in senior_core:
                continue
            if subject in senior_electives:
                # Elective role and eligible pathway are explicit in the canonical
                # Senior School catalogue registry; never reclassify as core.
                continue
            if subject in universal:
                errors.append(
                    f"{lesson.get('lesson_id', path.name)}: '{subject}' is a universal "
                    "programme, not a learner-selected elective lesson subject"
                )
    return errors


def validate_corpus(catalogue: dict) -> list[str]:
    errors = []
    if not CORPUS_DIR.exists():
        return errors
    senior = catalogue["senior_school"]
    core_subjects = {item["subject"] for item in senior["compulsory_core"]}
    pathways = senior["pathway_electives"]

    for path in sorted(CORPUS_DIR.glob("*.json")):
        if path.name in {"index.json", "manifest.json"}:
            continue
        unit = json.loads(path.read_text(encoding="utf-8"))
        if not is_publishable_unit(unit):
            continue
        grade = str(unit.get("grade", ""))
        subject = unit.get("learning_area")
        unit_id = unit.get("unit_id", path.name)
        if grade not in {str(n) for n in range(1, 13)} or not subject:
            errors.append(f"{unit_id}: missing or invalid grade/learning_area")
            continue

        if subject not in subjects_for_grade(grade, catalogue):
            errors.append(f"{unit_id}: '{subject}' is not listed for Grade {grade}")
            continue

        if int(grade) >= 10:
            pathway = unit.get("senior_school_pathway")
            is_core = unit.get("senior_school_compulsory_core", False)
            if is_core:
                if subject not in core_subjects:
                    errors.append(f"{unit_id}: elective or non-core subject marked as compulsory core")
                if pathway is not None:
                    errors.append(f"{unit_id}: compulsory core unit must not carry a pathway tag")
            else:
                if pathway not in pathways:
                    errors.append(f"{unit_id}: Senior School elective requires a recognised pathway tag")
                elif subject not in pathways[pathway]:
                    errors.append(f"{unit_id}: subject '{subject}' is not eligible for pathway '{pathway}'")

        if not unit.get("review_status", {}).get("approved"):
            errors.append(f"{unit_id}: corpus unit is not approved")
    return errors


def validate() -> list[str]:
    catalogue = load_catalogue()
    return validate_corpus(catalogue) + validate_authored_staging(catalogue)


if __name__ == "__main__":
    errors = validate()
    if errors:
        print(f"FOUND {len(errors)} grade/subject mapping issue(s):\n")
        for error in errors:
            print(f"  ✗ {error}")
        sys.exit(1)
    print("All corpus units and staged authored lessons match their grade-specific KICD catalogue subject listings.")
    print("Senior School core subjects, universal programmes and pathway electives remain separately classified.")
    print("No strand or learning-outcome alignment is inferred from catalogue listings.")
    sys.exit(0)
