"""Validate original Tusome-authored lesson packages.

Structural validation is separate from publication eligibility. A lesson can be
well-formed and still remain unavailable to learners until an independent reviewer
approves the exact content hash.
"""
import argparse
import hashlib
import json
import re
import sys
from datetime import datetime
from pathlib import Path

import jsonschema

ROOT = Path(__file__).parent
SCHEMA_PATH = ROOT / "authored_lesson_schema.json"
LESSON_ROOT = ROOT / "authored-lessons"


def canonical_content_hash(lesson: dict) -> str:
    payload = {
        key: value
        for key, value in lesson.items()
        if key not in {"content_hash", "review_status"}
    }
    encoded = json.dumps(
        payload, ensure_ascii=False, sort_keys=True, separators=(",", ":")
    ).encode("utf-8")
    return hashlib.sha256(encoded).hexdigest()


def _valid_timestamp(value: object) -> bool:
    if not isinstance(value, str) or not value.strip():
        return False
    try:
        parsed = datetime.fromisoformat(value.replace("Z", "+00:00"))
        return parsed.tzinfo is not None and parsed.utcoffset() is not None
    except ValueError:
        return False


def is_publishable_lesson(lesson: dict) -> bool:
    if not isinstance(lesson, dict):
        return False
    if lesson.get("provenance", {}).get("content_origin") != "original_tusome":
        return False
    if lesson.get("provenance", {}).get("rights_owner") != "Tusome":
        return False
    if lesson.get("provenance", {}).get("third_party_material_used") is not False:
        return False
    supplied_hash = lesson.get("content_hash")
    if not isinstance(supplied_hash, str) or not re.fullmatch(r"[0-9a-f]{64}", supplied_hash):
        return False
    if canonical_content_hash(lesson) != supplied_hash:
        return False
    review = lesson.get("review_status")
    if not isinstance(review, dict) or review.get("state") != "APPROVED":
        return False
    reviewer = str(review.get("reviewed_by") or "").strip()
    author = str(lesson.get("provenance", {}).get("created_by") or "").strip()
    if not reviewer or reviewer.casefold() == author.casefold():
        return False
    if not _valid_timestamp(review.get("reviewed_at")):
        return False
    if not _valid_timestamp(lesson.get("provenance", {}).get("created_at")):
        return False
    return True


def validate_lesson(lesson: dict) -> list[str]:
    schema = json.loads(SCHEMA_PATH.read_text(encoding="utf-8"))
    validator = jsonschema.Draft7Validator(
        schema, format_checker=jsonschema.FormatChecker()
    )
    errors = [
        f"{'/'.join(str(part) for part in error.path)}: {error.message}"
        for error in validator.iter_errors(lesson)
    ]
    if not errors and lesson.get("content_hash") != canonical_content_hash(lesson):
        errors.append("content_hash: does not match canonical lesson content")
    if not errors and lesson.get("review_status", {}).get("state") == "APPROVED":
        if not is_publishable_lesson(lesson):
            errors.append(
                "review_status: approved lessons require an independent reviewer, "
                "valid timestamps, Tusome ownership and an unchanged content hash"
            )
    return errors


def validate_directory(directory: Path) -> tuple[int, int]:
    files = sorted(directory.rglob("*.json")) if directory.exists() else []
    failures = 0
    for path in files:
        try:
            lesson = json.loads(path.read_text(encoding="utf-8"))
            errors = validate_lesson(lesson)
        except (OSError, json.JSONDecodeError) as error:
            errors = [str(error)]
        if errors:
            failures += 1
            print(f"FAIL {path.relative_to(directory)}")
            for error in errors:
                print(f"  - {error}")
        else:
            state = lesson.get("review_status", {}).get("state", "UNKNOWN")
            publication = "PUBLISHABLE" if is_publishable_lesson(lesson) else "NOT PUBLISHED"
            print(f"PASS {path.relative_to(directory)} [{state}; {publication}]")
    print(f"Validated {len(files)} authored lesson file(s); {failures} invalid.")
    return len(files), failures


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--directory", type=Path, default=LESSON_ROOT)
    args = parser.parse_args()
    _, failures = validate_directory(args.directory)
    sys.exit(1 if failures else 0)
