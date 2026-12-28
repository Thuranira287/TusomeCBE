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
import shutil
from datetime import datetime, timezone
from pathlib import Path

import jsonschema

ROOT = Path(__file__).parent
SCHEMA_PATH = ROOT / "authored_lesson_schema.json"
LESSON_ROOT = ROOT / "authored-lessons"
PUBLISHED_ROOT = ROOT.parent / "curriculum-corpus" / "authored-lessons"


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
        return (
            parsed.tzinfo is not None
            and parsed.utcoffset() is not None
            and parsed <= datetime.now(timezone.utc)
        )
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
    if review.get("reviewed_content_hash") != supplied_hash:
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


def _lesson_id_occurrences(directory: Path) -> dict[str, list[Path]]:
    """Return every staged file declaring each lesson ID, regardless of review state."""
    occurrences: dict[str, list[Path]] = {}
    if not directory.exists():
        return occurrences
    for path in sorted(directory.rglob("*.json")):
        try:
            lesson = json.loads(path.read_text(encoding="utf-8"))
        except (OSError, json.JSONDecodeError):
            continue
        if not isinstance(lesson, dict):
            continue
        lesson_id = lesson.get("lesson_id")
        if isinstance(lesson_id, str) and lesson_id.strip():
            occurrences.setdefault(lesson_id, []).append(path)
    return occurrences


def validate_directory(directory: Path) -> tuple[int, int]:
    files = sorted(directory.rglob("*.json")) if directory.exists() else []
    occurrences = _lesson_id_occurrences(directory)
    failures = 0
    for path in files:
        try:
            lesson = json.loads(path.read_text(encoding="utf-8"))
            errors = validate_lesson(lesson)
            if isinstance(lesson, dict):
                lesson_id = lesson.get("lesson_id")
                if isinstance(lesson_id, str) and len(occurrences.get(lesson_id, [])) > 1:
                    errors.append(
                        f"lesson_id: duplicate staged identifier declared by "
                        f"{len(occurrences[lesson_id])} files"
                    )
        except (OSError, json.JSONDecodeError) as error:
            errors = [str(error)]
        if errors:
            failures += 1
            print(f"FAIL {path.relative_to(directory)}")
            for error in errors:
                print(f"  - {error}")
            if isinstance(lesson, dict) and any(
                error.startswith("content_hash: does not match canonical lesson content")
                for error in errors
            ):
                print(f"  - expected canonical hash: {canonical_content_hash(lesson)}")
        else:
            state = lesson.get("review_status", {}).get("state", "UNKNOWN")
            publication = "PUBLISHABLE" if is_publishable_lesson(lesson) else "NOT PUBLISHED"
            print(f"PASS {path.relative_to(directory)} [{state}; {publication}]")
    print(f"Validated {len(files)} authored lesson file(s); {failures} invalid.")
    return len(files), failures



def build_published_index(directory: Path = LESSON_ROOT, output: Path = PUBLISHED_ROOT) -> int:
    """Publish only independently approved, hash-valid original Tusome lessons."""
    entries = []
    seen_lesson_ids = set()
    occurrences = _lesson_id_occurrences(directory)
    if output.exists():
        shutil.rmtree(output)
    output.mkdir(parents=True, exist_ok=True)

    for path in sorted(directory.rglob("*.json")):
        lesson = json.loads(path.read_text(encoding="utf-8"))
        errors = validate_lesson(lesson)
        if errors or not is_publishable_lesson(lesson):
            continue
        if len(occurrences.get(lesson["lesson_id"], [])) > 1:
            raise ValueError(
                f"Duplicate staged authored lesson_id: {lesson['lesson_id']}"
            )
        if lesson["lesson_id"] in seen_lesson_ids:
            raise ValueError(f"Duplicate authored lesson_id: {lesson['lesson_id']}")
        seen_lesson_ids.add(lesson["lesson_id"])
        relative_path = Path(lesson["lesson_id"] + ".json")
        shutil.copyfile(path, output / relative_path)
        entries.append({
            "lesson_id": lesson["lesson_id"],
            "grade": lesson["grade"],
            "learning_area": lesson["learning_area"],
            "content_hash": lesson["content_hash"],
            "path": relative_path.as_posix()
        })

    manifest = {
        "schema_version": 1,
        "content_version": hashlib.sha256(
            json.dumps(entries, sort_keys=True, separators=(",", ":")).encode("utf-8")
        ).hexdigest(),
        "lessons": entries
    }
    (output / "manifest.json").write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8"
    )
    print(f"Published {len(entries)} approved original lesson(s) to {output}")
    return len(entries)



def approve_lesson(path: Path, reviewer: str) -> dict:
    """Record independent approval against the exact current lesson hash."""
    lesson = json.loads(path.read_text(encoding="utf-8"))
    errors = validate_lesson(lesson)
    if errors:
        raise ValueError("Lesson is not structurally valid: " + "; ".join(errors))

    reviewer = reviewer.strip()
    author = str(lesson.get("provenance", {}).get("created_by", "")).strip()
    if not reviewer:
        raise ValueError("Reviewer identity is required.")
    if reviewer.casefold() == author.casefold():
        raise ValueError("Lesson authors cannot approve their own content.")

    lesson["review_status"] = {
        "state": "APPROVED",
        "reviewed_by": reviewer,
        "reviewed_at": datetime.now(timezone.utc).isoformat().replace("+00:00", "Z"),
        "reviewed_content_hash": lesson["content_hash"],
        "notes": "Approved independently against the recorded content hash."
    }
    errors = validate_lesson(lesson)
    if errors or not is_publishable_lesson(lesson):
        raise ValueError("Lesson approval failed validation: " + "; ".join(errors))

    path.write_text(
        json.dumps(lesson, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8"
    )
    return lesson



if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--directory", type=Path, default=LESSON_ROOT)
    parser.add_argument("--build-index", action="store_true")
    parser.add_argument("--approve", type=Path)
    parser.add_argument("--reviewer")
    args = parser.parse_args()
    if args.approve:
        if not args.reviewer:
            parser.error("--reviewer is required with --approve")
        approve_lesson(args.approve, args.reviewer)
    _, failures = validate_directory(args.directory)
    if failures:
        sys.exit(1)
    if args.build_index:
        build_published_index(args.directory)
    sys.exit(0)
