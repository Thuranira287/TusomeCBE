#!/usr/bin/env python3
"""Synchronize already-approved curriculum units to the Tusome admin API.

Safe by default: without --apply this performs validation and a read-only
source-registry check. It never registers or approves a source or lesson.
"""
from __future__ import annotations

import argparse
import json
import os
import re
import sys
from pathlib import Path
from urllib.parse import urlparse

import requests

from ingest import is_publishable_unit

PUBLISHER = "Kenya Institute of Curriculum Development (KICD)"
HEX_SHA256 = re.compile(r"^[0-9a-fA-F]{64}$")


def load_units(corpus_dir: Path, selected_unit_id: str | None = None) -> list[tuple[Path, dict]]:
    if not corpus_dir.is_dir():
        raise ValueError(f"Curriculum corpus directory does not exist: {corpus_dir}")
    files = sorted(
        path for path in corpus_dir.glob("*.json")
        if path.name not in {"index.json", "manifest.json"}
    )
    if selected_unit_id:
        files = [path for path in files if path.stem == selected_unit_id]
        if not files:
            raise ValueError(f"Curriculum unit not found: {selected_unit_id}")

    units = []
    seen_ids: set[str] = set()
    for path in files:
        try:
            unit = json.loads(path.read_text(encoding="utf-8"))
        except (OSError, json.JSONDecodeError) as error:
            raise ValueError(f"Cannot read valid JSON from {path}: {error}") from error
        if not isinstance(unit, dict) or not is_publishable_unit(unit):
            raise ValueError(f"Unit is not approved, source-authorized, schema-valid and hash-valid: {path.name}")
        unit_id = unit.get("unit_id")
        if path.stem != unit_id:
            raise ValueError(f"Filename must match unit_id for {path.name}")
        if unit_id in seen_ids:
            raise ValueError(f"Duplicate unit_id in corpus: {unit_id}")
        if not HEX_SHA256.fullmatch(str(unit.get("content_hash", ""))):
            raise ValueError(f"Invalid SHA-256 content hash for {unit_id}")
        provenance = unit.get("provenance", {})
        if provenance.get("publisher") != PUBLISHER:
            raise ValueError(f"Unsupported publisher for {unit_id}")
        seen_ids.add(unit_id)
        units.append((path, unit))

    if not units:
        raise ValueError("No eligible curriculum units found; nothing to synchronize")
    return units


def source_key(source: dict) -> tuple[str, str, str, str, str, str, str]:
    return (
        str(source.get("sourceUrl", source.get("source_url", ""))),
        str(source.get("sourceTitle", source.get("source_title", ""))),
        str(source.get("sourceSha256", source.get("source_sha256", ""))).lower(),
        str(source.get("publisher", "")),
        str(source.get("grade", "")),
        str(source.get("learningArea", source.get("learning_area", ""))),
        str(source.get("rightsEvidenceReference", source.get("rights_evidence_reference", ""))),
    )


def unit_source_key(unit: dict) -> tuple[str, str, str, str, str, str, str]:
    provenance = unit["provenance"]
    return (
        provenance["source_url"],
        provenance["source_title"],
        provenance["source_sha256"].lower(),
        provenance["publisher"],
        str(unit["grade"]),
        unit["learning_area"],
        provenance["rights_evidence_reference"],
    )


def fetch_approved_sources(session: requests.Session, api_base_url: str) -> list[dict]:
    response = session.get(f"{api_base_url.rstrip('/')}/v1/admin/curriculum/sources", timeout=(10, 30))
    response.raise_for_status()
    records = response.json()
    if not isinstance(records, list):
        raise ValueError("Admin curriculum sources endpoint returned an unexpected response")
    return [
        record for record in records
        if isinstance(record, dict)
        and record.get("active") is True
        and record.get("approvedBy")
        and record.get("approvedAt") is not None
    ]


def validate_source_matches(units: list[tuple[Path, dict]], approved_sources: list[dict]) -> None:
    approved_keys = {source_key(source) for source in approved_sources}
    for path, unit in units:
        if unit_source_key(unit) not in approved_keys:
            raise ValueError(
                f"{unit['unit_id']} has no matching active, administrator-approved "
                f"source record in the backend: {path.name}"
            )


def synchronize(
    units: list[tuple[Path, dict]],
    session: requests.Session,
    api_base_url: str,
    corpus_version: str,
    apply: bool,
) -> int:
    if not corpus_version.strip() or len(corpus_version) > 50:
        raise ValueError("corpus version must contain 1 to 50 characters")

    for path, unit in units:
        if not apply:
            print(f"DRY RUN  {unit['unit_id']}  sha256={unit['content_hash']}  file={path.name}")
            continue

        payload = {
            "unitId": unit["unit_id"],
            "contentHash": unit["content_hash"],
            "corpusVersion": corpus_version,
            "rawJsonText": path.read_text(encoding="utf-8"),
        }
        response = session.post(
            f"{api_base_url.rstrip('/')}/v1/admin/curriculum/publish",
            json=payload,
            timeout=(10, 60),
        )
        if not response.ok:
            detail = response.text[:500]
            raise RuntimeError(
                f"Publication failed for {unit['unit_id']} (HTTP {response.status_code}): {detail}"
            )
        print(f"PUBLISHED  {unit['unit_id']}  sha256={unit['content_hash']}")
    return len(units)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--corpus-dir", type=Path, default=Path("../curriculum-corpus"))
    parser.add_argument("--unit-id", help="Synchronize only this exact unit ID")
    parser.add_argument("--corpus-version", default=os.getenv("TUSOME_CORPUS_VERSION", ""))
    parser.add_argument("--api-base-url", default=os.getenv("TUSOME_API_BASE_URL", ""))
    parser.add_argument("--apply", action="store_true", help="Publish after all preflight checks pass; default is dry-run")
    args = parser.parse_args()

    token = os.getenv("TUSOME_ADMIN_TOKEN", "").strip()
    if not args.api_base_url:
        parser.error("Set TUSOME_API_BASE_URL to the deployed API base URL")
    if not token:
        parser.error("Set TUSOME_ADMIN_TOKEN to an administrator bearer token; never pass it as a command-line argument")
    parsed = urlparse(args.api_base_url)
    if parsed.scheme != "https" and parsed.hostname not in {"localhost", "127.0.0.1"}:
        parser.error("API base URL must use HTTPS (HTTP is permitted only for localhost)")

    try:
        units = load_units(args.corpus_dir, args.unit_id)
        session = requests.Session()
        session.headers.update({
            "Authorization": f"Bearer {token}",
            "Accept": "application/json",
            "Content-Type": "application/json",
        })
        approved_sources = fetch_approved_sources(session, args.api_base_url)
        validate_source_matches(units, approved_sources)
        count = synchronize(units, session, args.api_base_url, args.corpus_version, args.apply)
        mode = "published" if args.apply else "validated; no writes performed"
        print(f"SUCCESS: {count} curriculum unit(s) {mode}.")
        if not args.apply:
            print("Review the dry-run output, then rerun with --apply to publish.")
        return 0
    except (OSError, ValueError, requests.RequestException, RuntimeError) as error:
        print(f"ERROR: {error}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
