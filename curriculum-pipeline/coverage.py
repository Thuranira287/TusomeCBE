"""Generate a rights-aware Grade 1–12 content coverage inventory.

The report distinguishes combined Lower Primary catalogue references from grade-specific
subject listings in Grades 4–12. It does not infer strand or outcome alignment from a
subject listing and separates authored lesson workflow states from publishable units. It never treats a catalogue candidate as an official
grade mapping and never counts pending or unauthorized material as learner content.
"""
import json
from collections import defaultdict
from pathlib import Path

from domain_subjects import KNOWN_SENIOR_SCHOOL_SUBJECTS
from ingest import is_publishable_unit
from validate_authored_lessons import (
    LESSON_ROOT,
    PUBLISHED_ROOT,
    is_publishable_lesson,
    validate_lesson,
)

ROOT = Path(__file__).parent
SOURCES_PATH = ROOT / "sources.json"
CORPUS_DIR = ROOT.parent / "curriculum-corpus"
REPORT_PATH = ROOT / "output" / "coverage_report.json"
KEC_CATALOGUE_PATH = ROOT / "kec_resource_catalogue.json"
GRADE_SUBJECT_CATALOGUE_PATH = ROOT / "grade_subject_catalogue.json"

LOWER_PRIMARY_REFERENCE_AREAS = [
    "English", "Kiswahili", "Mathematical Activities", "Environmental Activities",
    "Creative Activities", "CRE", "IRE", "HRE", "Christian Religious Education",
    "Islamic Religious Education", "Hindu Religious Education", "Indigenous Language",
    "Indigenous Languages",
]


def _grade_reference(grade: str) -> dict:
    number = int(grade)
    if number <= 3:
        return {
            "catalogue_group": "lower_primary_grades_1_3",
            "learning_area_reference": LOWER_PRIMARY_REFERENCE_AREAS,
            "mapping_confidence": "GROUP_REFERENCE_NOT_GRADE_SPECIFIC",
            "mapping_scope": "combined_grade_group_subject_listing_only",
        }

    catalogue = _load_json(GRADE_SUBJECT_CATALOGUE_PATH)
    if number <= 9:
        item = catalogue["grades"][grade]
        areas = (
            item.get("required_learning_areas", [])
            + item.get("religious_education_choices", [])
            + item.get("optional_languages", [])
        )
        return {
            "catalogue_group": item["level"].lower().replace(" ", "_"),
            "learning_area_reference": sorted(set(areas)),
            "mapping_confidence": "GRADE_SPECIFIC_KICD_CATALOGUE_SUBJECT_LISTING",
            "mapping_scope": "grade_specific_subject_availability_only_not_strand_or_outcome_alignment",
            "catalogue_source_url": item["source_url"],
            "unresolved_subjects": item.get("unresolved_subjects", []),
            "catalogue_page_omissions": item.get("catalogue_page_omissions", []),
            "grade_specific_design_evidence": item.get("grade_specific_design_evidence", []),
        }

    senior = catalogue["senior_school"]
    return {
        "catalogue_group": "senior_school_grade_specific_subject_catalogue",
        "learning_area_reference": senior["catalogue_subjects_by_grade"][grade],
        "mapping_confidence": "GRADE_SPECIFIC_SENIOR_CATALOGUE_CORE_AND_ELECTIVE_CLASSIFICATION",
        "mapping_scope": "grade_specific_subject_listing_with_core_elective_and_pathway_rules_recorded_separately",
        "catalogue_source_url": senior["catalogue_url"],
        "compulsory_core": senior["compulsory_core"],
        "pathway_electives": senior["pathway_electives"],
        "universal_programmes": senior["universal_programmes"],
    }


def _load_json(path: Path):
    return json.loads(path.read_text(encoding="utf-8"))


def _published_authored_lessons(published_dir: Path) -> dict[str, dict]:
    manifest_path = published_dir / "manifest.json"
    if not manifest_path.is_file():
        return {}
    manifest = _load_json(manifest_path)
    published = {}
    for entry in manifest.get("lessons", []):
        relative = Path(str(entry.get("path", "")))
        if relative.is_absolute() or ".." in relative.parts or not relative.parts:
            continue
        lesson_path = published_dir / relative
        if not lesson_path.is_file():
            continue
        try:
            lesson = _load_json(lesson_path)
        except (OSError, json.JSONDecodeError):
            continue
        if (
            is_publishable_lesson(lesson)
            and lesson.get("lesson_id") == entry.get("lesson_id")
            and lesson.get("grade") == entry.get("grade")
            and lesson.get("learning_area") == entry.get("learning_area")
            and lesson.get("content_hash") == entry.get("content_hash")
        ):
            published[lesson["lesson_id"]] = lesson
    return published


def _authored_inventory(lesson_root: Path, published_dir: Path) -> dict:
    counts = defaultdict(lambda: {
        "authored_files": 0,
        "structurally_valid": 0,
        "pending_review": 0,
        "approved_in_staging": 0,
        "published": 0,
        "invalid": 0,
    })
    seen_ids = set()
    if lesson_root.exists():
        for path in sorted(lesson_root.rglob("*.json")):
            try:
                lesson = _load_json(path)
                grade = str(lesson.get("grade", ""))
                area = str(lesson.get("learning_area", ""))
                if grade not in {str(n) for n in range(1, 13)} or not area:
                    continue
                item = counts[(grade, area)]
                item["authored_files"] += 1
                errors = validate_lesson(lesson)
                if errors:
                    item["invalid"] += 1
                    continue
                item["structurally_valid"] += 1
                state = lesson.get("review_status", {}).get("state")
                if state == "PENDING_REVIEW":
                    item["pending_review"] += 1
                if state == "APPROVED" and is_publishable_lesson(lesson):
                    item["approved_in_staging"] += 1
                seen_ids.add(lesson.get("lesson_id"))
            except (OSError, json.JSONDecodeError, TypeError, AttributeError):
                continue

    published = _published_authored_lessons(published_dir)
    for lesson_id, lesson in published.items():
        key = (str(lesson["grade"]), str(lesson["learning_area"]))
        counts[key]["published"] += 1
        if lesson_id not in seen_ids:
            counts[key]["approved_in_staging"] += 0

    return {
        grade: {
            area: dict(values)
            for (item_grade, area), values in sorted(counts.items())
            if item_grade == grade
        }
        for grade in (str(n) for n in range(1, 13))
    }


def _curriculum_unit_inventory(corpus_dir: Path) -> dict:
    counts = defaultdict(lambda: {
        "corpus_files": 0,
        "rights_and_review_approved_units": 0,
        "excluded_units": 0,
    })
    if not corpus_dir.exists():
        return {}
    for path in sorted(corpus_dir.glob("*.json")):
        if path.name in {"index.json", "manifest.json"}:
            continue
        try:
            unit = _load_json(path)
            grade = str(unit.get("grade", ""))
            area = str(unit.get("learning_area", ""))
            if grade not in {str(n) for n in range(1, 13)} or not area:
                continue
            item = counts[(grade, area)]
            item["corpus_files"] += 1
            if is_publishable_unit(unit):
                item["rights_and_review_approved_units"] += 1
            else:
                item["excluded_units"] += 1
        except (OSError, json.JSONDecodeError, TypeError, AttributeError):
            continue
    return {
        grade: {
            area: dict(values)
            for (item_grade, area), values in sorted(counts.items())
            if item_grade == grade
        }
        for grade in (str(n) for n in range(1, 13))
    }


def build_coverage_report(
    sources: dict,
    lesson_root: Path = LESSON_ROOT,
    published_dir: Path = PUBLISHED_ROOT,
    corpus_dir: Path = CORPUS_DIR,
    ebook_catalogue: dict | None = None,
) -> dict:
    authored = _authored_inventory(lesson_root, published_dir)
    curriculum_units = _curriculum_unit_inventory(corpus_dir)
    if ebook_catalogue is None:
        ebook_catalogue = _load_json(KEC_CATALOGUE_PATH) if KEC_CATALOGUE_PATH.is_file() else {}
    ebook_entries = ebook_catalogue.get("verified_ebook_inventory", [])
    grades = {}

    for grade in (str(n) for n in range(1, 13)):
        reference = _grade_reference(grade)
        source = sources.get("grades", {}).get(grade, {})
        authored_areas = authored.get(grade, {})
        curriculum_areas = curriculum_units.get(grade, {})
        grade_ebooks = [
            item for item in ebook_entries
            if str(item.get("grade", "")) == grade
        ]
        rights_cleared_ebooks = [
            item for item in grade_ebooks
            if item.get("rights_status") in {"cleared", "licensed", "open_licence_verified"}
        ]
        reference_areas = set(reference["learning_area_reference"])
        area_names = sorted(reference_areas | set(authored_areas) | set(curriculum_areas))
        content_by_area = {}
        for area in area_names:
            lesson_counts = authored_areas.get(area, {
                "authored_files": 0, "structurally_valid": 0, "pending_review": 0,
                "approved_in_staging": 0, "published": 0, "invalid": 0,
            })
            unit_counts = curriculum_areas.get(area, {
                "corpus_files": 0, "rights_and_review_approved_units": 0,
                "excluded_units": 0,
            })
            content_by_area[area] = {
                "catalogue_reference_only": area in reference_areas,
                "mapping_confidence": reference["mapping_confidence"],
                "authored_lessons": lesson_counts,
                "curriculum_units": unit_counts,
                "learner_content_available": (
                    lesson_counts["published"] > 0
                    or unit_counts["rights_and_review_approved_units"] > 0
                ),
            }

        grades[grade] = {
            "source_catalogue": {
                "listing_url": source.get("listing_url"),
                "access_mode": source.get("access_mode", "not_recorded"),
                "redistribution_status": source.get("redistribution_status", "not_recorded"),
            },
            **reference,
            "grade_specific_learning_area_mapping_confirmed": 4 <= int(grade) <= 12,
            "grade_specific_mapping_scope": reference["mapping_scope"],
            "ebook_inventory": {
                "status": (
                    "RIGHTS_CLEARED_RESOURCE_LISTED" if rights_cleared_ebooks
                    else "LISTED_RIGHTS_NOT_CLEARED" if grade_ebooks
                    else "NO_GRADE_SPECIFIC_LISTING_VERIFIED"
                ),
                "listed_resource_count": len(grade_ebooks),
                "rights_cleared_resource_count": len(rights_cleared_ebooks),
                "resources": grade_ebooks,
            },
            "content_by_learning_area": content_by_area,
            "totals": {
                "authored_lesson_files": sum(v["authored_lessons"]["authored_files"] for v in content_by_area.values()),
                "pending_review_lessons": sum(v["authored_lessons"]["pending_review"] for v in content_by_area.values()),
                "published_authored_lessons": sum(v["authored_lessons"]["published"] for v in content_by_area.values()),
                "rights_and_review_approved_curriculum_units": sum(v["curriculum_units"]["rights_and_review_approved_units"] for v in content_by_area.values()),
                "excluded_curriculum_units": sum(v["curriculum_units"]["excluded_units"] for v in content_by_area.values()),
            },
        }

    return {
        "schema_version": 3,
        "report_scope": "internal_content_coverage_inventory",
        "policy": {
            "lower_primary_catalogue_references_are_combined_grade_group_not_grade_specific": True,
            "grades_4_to_12_have_grade_specific_catalogue_subject_listings_only": True,
            "catalogue_subject_listing_does_not_assert_strand_or_outcome_alignment": True,
            "senior_school_core_subjects_are_separate_from_pathway_electives": True,
            "pending_or_unreviewed_lessons_are_not_learner_content": True,
            "curriculum_units_require_verified_redistribution_rights_and_independent_review": True,
            "ebook_catalogue_entries_are_metadata_only_until_resource_specific_rights_are_cleared": True,
            "no_missing_content_is_filled_with_placeholders": True,
        },
        "grades": grades,
    }


def main():
    sources = _load_json(SOURCES_PATH)
    report = build_coverage_report(sources)
    REPORT_PATH.parent.mkdir(parents=True, exist_ok=True)
    REPORT_PATH.write_text(json.dumps(report, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

    print("TUSOME CBE — GRADE 1–12 CONTENT COVERAGE")
    print("=" * 72)
    for grade, item in report["grades"].items():
        totals = item["totals"]
        print(
            f"Grade {grade:>2}: published lessons={totals['published_authored_lessons']}, "
            f"pending review={totals['pending_review_lessons']}, "
            f"rights-cleared curriculum units={totals['rights_and_review_approved_curriculum_units']}, "
            f"excluded legacy/unverified units={totals['excluded_curriculum_units']}"
        )
        print(f"          learning-area mapping: {item['mapping_confidence']}")
    print("-" * 72)
    print(f"Report: {REPORT_PATH}")


if __name__ == "__main__":
    main()
