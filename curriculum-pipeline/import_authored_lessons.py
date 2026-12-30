#!/usr/bin/env python3
"""Import original Tusome lesson packages into production staging, never directly to learners.

Default mode is a complete read-only preflight. Use --apply only after reviewing
the count and validation summary. Every imported lesson remains PENDING_REVIEW.
"""
from __future__ import annotations

import argparse
import json
import os
import sys
from pathlib import Path
from urllib.parse import urlparse

import requests

from validate_authored_lessons import canonical_content_hash, validate_lesson

ROOT = Path(__file__).resolve().parent
DEFAULT_DIRECTORY = ROOT / "authored-lessons" / "staging"


def load_pending_lessons(directory: Path, selected_lesson_id: str | None = None) -> list[tuple[Path, dict]]:
    if not directory.is_dir():
        raise ValueError(f"Lesson directory does not exist: {directory}")
    files = sorted(directory.rglob("*.json"))
    lessons: list[tuple[Path, dict]] = []
    seen: set[str] = set()
    for path in files:
        try:
            lesson = json.loads(path.read_text(encoding="utf-8"))
        except (OSError, json.JSONDecodeError) as error:
            raise ValueError(f"Cannot read valid JSON from {path}: {error}") from error
        if not isinstance(lesson, dict):
            raise ValueError(f"Lesson must be a JSON object: {path}")
        lesson_id = lesson.get("lesson_id")
        if not isinstance(lesson_id, str) or not lesson_id:
            raise ValueError(f"Missing lesson_id: {path}")
        if selected_lesson_id and lesson_id != selected_lesson_id:
            continue
        if lesson_id in seen:
            raise ValueError(f"Duplicate lesson_id in import selection: {lesson_id}")
        errors = validate_lesson(lesson)
        if errors:
            raise ValueError(f"Lesson validation failed for {lesson_id}: {'; '.join(errors)}")
        if lesson.get("review_status", {}).get("state") != "PENDING_REVIEW":
            raise ValueError(f"Only PENDING_REVIEW lessons may be imported: {lesson_id}")
        if canonical_content_hash(lesson) != lesson.get("content_hash"):
            raise ValueError(f"Canonical hash mismatch: {lesson_id}")
        if path.stem != lesson_id:
            raise ValueError(f"Filename must match lesson_id: {path.name}")
        seen.add(lesson_id)
        lessons.append((path, lesson))

    if selected_lesson_id and not lessons:
        raise ValueError(f"Lesson not found: {selected_lesson_id}")
    if not lessons:
        raise ValueError("No pending authored lessons found; nothing to import")
    return lessons


def import_lessons(
    lessons: list[tuple[Path, dict]],
    session: requests.Session,
    api_base_url: str,
    apply: bool,
) -> int:
    for path, lesson in lessons:
        lesson_id = lesson["lesson_id"]
        content_hash = lesson["content_hash"]
        if not apply:
            print(f"DRY RUN  {lesson_id}  grade={lesson['grade']}  area={lesson['learning_area']}  sha256={content_hash}")
            continue
        response = session.post(
            f"{api_base_url.rstrip('/')}/v1/admin/authored-lessons/staging",
            json={
                "lessonId": lesson_id,
                "contentHash": content_hash,
                "rawJsonText": path.read_text(encoding="utf-8"),
            },
            timeout=(10, 60),
        )
        if not response.ok:
            raise RuntimeError(
                f"Staging failed for {lesson_id} (HTTP {response.status_code}): {response.text[:500]}"
            )
        result = response.json()
        if result.get("lessonId") != lesson_id or result.get("contentHash") != content_hash:
            raise RuntimeError(f"Backend returned an unexpected staging receipt for {lesson_id}")
        print(f"{result.get('status', 'STAGED')}  {lesson_id}")
    return len(lessons)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--directory", type=Path, default=DEFAULT_DIRECTORY)
    parser.add_argument("--lesson-id", help="Preflight or import one exact lesson")
    parser.add_argument("--api-base-url", default=os.getenv("TUSOME_API_BASE_URL", ""))
    parser.add_argument("--apply", action="store_true", help="Write validated lessons to database staging; never publishes")
    args = parser.parse_args()

    if args.apply:
        if not args.api_base_url:
            parser.error("Set TUSOME_API_BASE_URL to the deployed API base URL")
        token = os.getenv("TUSOME_ADMIN_TOKEN", "").strip()
        if not token:
            parser.error("Set TUSOME_ADMIN_TOKEN; never pass credentials as command-line arguments")
        parsed = urlparse(args.api_base_url)
        if parsed.scheme != "https" and parsed.hostname not in {"localhost", "127.0.0.1"}:
            parser.error("API base URL must use HTTPS (HTTP is permitted only for localhost)")
    else:
        token = ""

    try:
        lessons = load_pending_lessons(args.directory, args.lesson_id)
        session = requests.Session()
        if args.apply:
            session.headers.update({
                "Authorization": f"Bearer {token}",
                "Accept": "application/json",
                "Content-Type": "application/json",
            })
        count = import_lessons(lessons, session, args.api_base_url, args.apply)
        mode = "imported into PENDING_REVIEW database staging" if args.apply else "validated; no database writes performed"
        print(f"SUCCESS: {count} authored lesson(s) {mode}.")
        if not args.apply:
            print("Review the dry-run output, then rerun with --apply to stage them. This does not approve or publish lessons.")
        return 0
    except (OSError, ValueError, requests.RequestException, RuntimeError) as error:
        print(f"ERROR: {error}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
