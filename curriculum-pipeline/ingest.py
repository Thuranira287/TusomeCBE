"""
Tusome CBE — Curriculum Ingestion Pipeline
============================================
Implements the pipeline:

  KICD PDF -> parse (pdfplumber) -> normalize -> schema validate
  -> dedup/conflict hash -> curriculum_review queue -> approve
  -> corpus write -> (downstream) retrieval index build

Run stages independently so a human curriculum reviewer sits in the loop
before anything reaches the app. Nothing is auto-approved.

Usage:
    python ingest.py parse    --pdf raw_pdfs/grade4_vol1.pdf --grade 4 --area Mathematics
    python ingest.py validate --grade 4 --area Mathematics
    python ingest.py review   --grade 4 --area Mathematics      # prints queue for a human
    python ingest.py approve  --unit-id g4-math-1.6-fractions --reviewer "J. Wanjiru"
    python ingest.py build-index                                 # writes retrieval index for the app
"""
import argparse
import hashlib
import json
import re
import sys
from datetime import datetime, timezone
from pathlib import Path
from urllib.parse import urlparse

import jsonschema

ROOT = Path(__file__).parent
SCHEMA_PATH = ROOT / "schema.json"
OUTPUT_DIR = ROOT / "output"
STAGING_DIR = OUTPUT_DIR / "staging"       # parsed, not yet reviewed
APPROVED_DIR = OUTPUT_DIR / "approved"     # reviewed + approved -> feeds the corpus
CORPUS_DIR = ROOT.parent / "curriculum-corpus"
INDEX_PATH = CORPUS_DIR / "index.json"
APPROVED_SOURCES_PATH = ROOT / "approved_sources.json"

for d in (STAGING_DIR, APPROVED_DIR, CORPUS_DIR):
    d.mkdir(parents=True, exist_ok=True)


# ---------------------------------------------------------------------------
# STAGE 1: PARSE  (PDF -> raw strand/sub-strand blocks)
# ---------------------------------------------------------------------------
def parse_pdf(pdf_path: Path, grade: str, learning_area: str) -> list[dict]:
    """
    Extracts strand/sub-strand table blocks from a KICD curriculum design PDF.

    KICD designs are laid out as a wide table with columns:
    Strand | Sub-Strand | Specific Learning Outcomes | Suggested Learning
    Experiences | Key Inquiry Questions  -- followed by prose blocks for
    Core Competencies / PCIs / Values / Assessment Rubrics.

    pdfplumber's table extraction handles the tabular part; the prose
    sections after each table are picked up by regex on labelled headers.
    This is intentionally a *first pass* — table layouts vary slightly
    across volumes/years, so every parsed unit lands in STAGING for a
    human curriculum reviewer, never directly in the approved corpus.
    """
    import pdfplumber

    raw_blocks = []
    with pdfplumber.open(pdf_path) as pdf:
        current_strand = None
        for page_num, page in enumerate(pdf.pages, start=1):
            text = page.extract_text() or ""

            strand_match = re.search(r"(\d+\.0)\s+([A-Z][A-Z &]+)", text)
            if strand_match:
                current_strand = {"code": strand_match.group(1), "title": strand_match.group(2).title()}

            substrand_match = re.search(r"(\d+\.\d+)\s+([A-Z][A-Za-z &]+?)\s*\((\d+)\s*Lessons?\)", text)
            if substrand_match and current_strand:
                raw_blocks.append({
                    "grade": grade,
                    "learning_area": learning_area,
                    "strand": current_strand,
                    "sub_strand": {
                        "code": substrand_match.group(1),
                        "title": substrand_match.group(2).strip().title(),
                        "suggested_lessons": int(substrand_match.group(3)),
                    },
                    "raw_page_text": text,
                    "page_number": page_num,
                })

    print(f"[parse] found {len(raw_blocks)} candidate sub-strand blocks in {pdf_path.name}")

    staging_file = STAGING_DIR / f"g{grade}-{learning_area.lower().replace(' ', '-')}-raw.json"
    staging_file.write_text(json.dumps(raw_blocks, indent=2, ensure_ascii=False))
    print(f"[parse] wrote raw blocks -> {staging_file}")
    print("[parse] NEXT STEP: a curriculum editor must convert raw_page_text into structured")
    print("        learning_outcomes/competencies/PCIs/values fields by hand or with an")
    print("        assisted-authoring pass — do not auto-populate tutor_grounding from raw OCR text.")
    return raw_blocks


# ---------------------------------------------------------------------------
# STAGE 2: NORMALIZE + VALIDATE
# ---------------------------------------------------------------------------
def normalize_unit(unit: dict) -> dict:
    """Trim whitespace, title-case headings, sort arrays for stable hashing."""
    def clean(s):
        return re.sub(r"\s+", " ", s).strip() if isinstance(s, str) else s

    for key in ("learning_outcomes", "key_inquiry_questions", "core_competencies", "values", "pcis"):
        if key in unit and isinstance(unit[key], list):
            unit[key] = sorted(clean(x) for x in unit[key])

    if "strand" in unit:
        unit["strand"]["title"] = clean(unit["strand"]["title"])
    if "sub_strand" in unit:
        unit["sub_strand"]["title"] = clean(unit["sub_strand"]["title"])

    return unit


def content_hash(unit: dict) -> str:
    """Hash normalized curriculum content using the shared canonical JSON format."""
    hashable = {k: v for k, v in unit.items() if k not in ("content_hash", "review_status")}
    hashable_copy = json.loads(json.dumps(hashable, sort_keys=True))
    if "provenance" in hashable_copy:
        hashable_copy["provenance"].pop("extracted_at", None)
    blob = json.dumps(hashable_copy, sort_keys=True, separators=(",", ":")).encode("utf-8")
    return hashlib.sha256(blob).hexdigest()


def validate_unit(unit: dict) -> list[str]:
    schema = json.loads(SCHEMA_PATH.read_text())
    validator = jsonschema.Draft7Validator(schema)
    return [f"{'/'.join(str(p) for p in e.path)}: {e.message}" for e in validator.iter_errors(unit)]


def dedup_check(unit: dict, existing_hashes: set[str]) -> bool:
    """Returns True if this is a duplicate of an already-approved unit."""
    return unit["content_hash"] in existing_hashes


def is_verified_source_record(source: dict) -> bool:
    if not isinstance(source, dict):
        return False
    reviewer = str(source.get("reviewed_by", "")).strip().lower()
    if not re.fullmatch(r"[^@\s]+@[^@\s]+\.[^@\s]+", reviewer):
        return False
    try:
        reviewed_at = datetime.fromisoformat(str(source.get("reviewed_at", "")).replace("Z", "+00:00"))
        return (
            reviewed_at.tzinfo is not None
            and reviewed_at.utcoffset() is not None
            and reviewed_at <= datetime.now(timezone.utc)
        )
    except ValueError:
        return False


def is_publishable_unit(unit: dict) -> bool:
    """Validate curriculum publication prerequisites."""
    if not isinstance(unit, dict):
        return False
    if not isinstance(unit.get("unit_id"), str) or not re.fullmatch(r"[a-z0-9][a-z0-9._-]{0,119}", unit["unit_id"]):
        return False
    if not isinstance(unit.get("grade"), str) or unit["grade"] not in {str(value) for value in range(1, 13)}:
        return False
    if not isinstance(unit.get("learning_area"), str):
        return False
    strand = unit.get("strand")
    sub_strand = unit.get("sub_strand")
    if not isinstance(strand, dict) or not isinstance(strand.get("title"), str) or not strand["title"].strip():
        return False
    if not isinstance(sub_strand, dict) or not isinstance(sub_strand.get("title"), str) or not sub_strand["title"].strip():
        return False
    if not isinstance(unit.get("learning_outcomes"), list) or not unit["learning_outcomes"]:
        return False
    review = unit.get("review_status")
    provenance = unit.get("provenance")
    if not isinstance(review, dict) or review.get("approved") is not True or review.get("revoked") is not False:
        return False
    reviewer_email = str(review.get("reviewed_by", "")).strip().lower()
    if not re.fullmatch(r"[^@\s]+@[^@\s]+\.[^@\s]+", reviewer_email):
        return False
    try:
        review_time = datetime.fromisoformat(str(review.get("reviewed_at", "")).replace("Z", "+00:00"))
        if review_time.tzinfo is None or review_time.utcoffset() is None:
            return False
        if review_time > datetime.now(timezone.utc):
            return False
    except ValueError:
        return False
    if not isinstance(provenance, dict):
        return False
    provenance_fields = ("source_title", "source_url", "publisher", "page_range", "source_sha256", "rights_evidence_reference")
    if not all(isinstance(provenance.get(key), str) and provenance[key].strip() for key in provenance_fields):
        return False
    if provenance.get("publisher") != "Kenya Institute of Curriculum Development (KICD)":
        return False
    try:
        parsed_url = urlparse(provenance["source_url"])
        host = parsed_url.hostname or ""
    except ValueError:
        return False
    if parsed_url.scheme != "https" or (host != "kicd.ac.ke" and not host.endswith(".kicd.ac.ke")):
        return False
    if parsed_url.username is not None or parsed_url.fragment:
        return False
    if not re.fullmatch(r"[0-9a-fA-F]{64}", provenance.get("source_sha256", "")):
        return False
    try:
        registry = json.loads(APPROVED_SOURCES_PATH.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError):
        return False
    source_url = provenance.get("source_url")
    grade = str(unit.get("grade", ""))
    learning_area = unit.get("learning_area")
    approved_sources = registry.get("sources", []) if isinstance(registry, dict) else []
    source_is_authorized = any(
        is_verified_source_record(source)
        and source.get("source_url") == source_url
        and source.get("source_title") == provenance.get("source_title")
        and str(source.get("source_sha256", "")).lower() == provenance.get("source_sha256", "").lower()
        and source.get("rights_evidence_reference") == provenance.get("rights_evidence_reference")
        and str(source.get("grade", "")) == grade
        and source.get("learning_area") == learning_area
        and source.get("source_verified") is True
        and source.get("grade_subject_match_verified") is True
        and source.get("redistribution_authorized") is True
        and str(source.get("reviewed_by", "")).strip().lower() != reviewer_email
        for source in approved_sources
    )
    if not source_is_authorized:
        return False

    supplied_hash = unit.get("content_hash")
    if not isinstance(supplied_hash, str) or not re.fullmatch(r"[0-9a-fA-F]{64}", supplied_hash):
        return False
    review_hash = review.get("content_hash")
    if review_hash is not None and str(review_hash).lower() != supplied_hash.lower():
        return False
    return content_hash(unit).lower() == supplied_hash.lower()


# ---------------------------------------------------------------------------
# STAGE 3: REVIEW QUEUE
# ---------------------------------------------------------------------------
def review_queue(grade: str, learning_area: str):
    staging_file = STAGING_DIR / f"g{grade}-{learning_area.lower().replace(' ', '-')}-structured.json"
    if not staging_file.exists():
        print(f"[review] no structured staging file at {staging_file}")
        print("         a curriculum editor must first produce a *-structured.json from *-raw.json")
        return
    units = json.loads(staging_file.read_text())
    print(f"[review] {len(units)} units awaiting curriculum-editor approval for Grade {grade} {learning_area}:\n")
    for u in units:
        errors = validate_unit(u)
        status = "SCHEMA OK" if not errors else f"SCHEMA ERRORS: {errors}"
        print(f"  - {u.get('unit_id', '(no id)')}: {u.get('sub_strand', {}).get('title')}  [{status}]")


# ---------------------------------------------------------------------------
# STAGE 4: APPROVE -> write into the corpus
# ---------------------------------------------------------------------------
def approve_unit(unit_id: str, reviewer: str, staging_glob: str = "*-structured.json"):
    reviewer = reviewer.strip().lower()
    if not re.fullmatch(r"[^@\s]+@[^@\s]+\.[^@\s]+", reviewer):
        raise ValueError("reviewer must be an administrator email address")
    for staging_file in STAGING_DIR.glob(staging_glob):
        units = json.loads(staging_file.read_text())
        for unit in units:
            if unit.get("unit_id") == unit_id:
                unit = normalize_unit(unit)
                unit["content_hash"] = content_hash(unit)
                unit["review_status"] = {
                    "approved": True,
                    "revoked": False,
                    "reviewed_by": reviewer,
                    "reviewed_at": datetime.now(timezone.utc).isoformat(),
                }
                errors = validate_unit(unit)
                if errors:
                    print(f"[approve] REJECTED — schema errors for {unit_id}:")
                    for e in errors:
                        print(f"    - {e}")
                    sys.exit(1)

                existing_hashes = {
                    json.loads(f.read_text())["content_hash"]
                    for f in APPROVED_DIR.glob("*.json")
                }
                if dedup_check(unit, existing_hashes):
                    print(f"[approve] REJECTED — duplicate content_hash, likely already ingested")
                    sys.exit(1)

                if not is_publishable_unit(unit):
                    print(f"[approve] REJECTED — source verification or redistribution authorization missing for {unit_id}")
                    sys.exit(1)

                out_path = APPROVED_DIR / f"{unit_id}.json"
                out_path.write_text(json.dumps(unit, indent=2, ensure_ascii=False))

                corpus_path = CORPUS_DIR / f"{unit_id}.json"
                corpus_path.write_text(json.dumps(unit, indent=2, ensure_ascii=False))
                print(f"[approve] {unit_id} approved by {reviewer} -> {corpus_path}")
                return
    print(f"[approve] unit_id '{unit_id}' not found in any staging file")
    sys.exit(1)


# ---------------------------------------------------------------------------
# STAGE 5: BUILD RETRIEVAL INDEX for the Android app
# ---------------------------------------------------------------------------
def build_index():
    entries = []
    for f in sorted(CORPUS_DIR.glob("*.json")):
        if f.name in {"index.json", "manifest.json"}:
            continue
        unit = json.loads(f.read_text(encoding="utf-8"))
        if not isinstance(unit, dict) or not unit.get("unit_id"):
            raise ValueError(f"{f}: missing required unit_id; refusing to build an incomplete index")
        if not is_publishable_unit(unit):
            print(f"[build-index] SKIP unapproved, incomplete, or hash-invalid unit: {f.name}")
            continue
        required = ("grade", "learning_area", "strand", "sub_strand")
        missing = [key for key in required if key not in unit]
        if missing:
            raise ValueError(f"{f}: missing required fields: {', '.join(missing)}")
        entries.append({
            "unit_id": unit["unit_id"],
            "grade": unit["grade"],
            "learning_area": unit["learning_area"],
            "strand": unit["strand"]["title"],
            "sub_strand": unit["sub_strand"]["title"],
            "keywords": unit.get("learning_outcomes", [])[:3],
            "file": f.name,
        })
    INDEX_PATH.write_text(json.dumps(entries, indent=2, ensure_ascii=False), encoding="utf-8")
    print(f"[build-index] wrote {len(entries)} approved, integrity-checked entries -> {INDEX_PATH}")


def main():
    ap = argparse.ArgumentParser(description="Tusome CBE curriculum ingestion pipeline")
    sub = ap.add_subparsers(dest="cmd", required=True)

    p_parse = sub.add_parser("parse")
    p_parse.add_argument("--pdf", required=True, type=Path)
    p_parse.add_argument("--grade", required=True)
    p_parse.add_argument("--area", required=True)

    p_review = sub.add_parser("review")
    p_review.add_argument("--grade", required=True)
    p_review.add_argument("--area", required=True)

    p_approve = sub.add_parser("approve")
    p_approve.add_argument("--unit-id", required=True)
    p_approve.add_argument("--reviewer", required=True)

    sub.add_parser("build-index")

    args = ap.parse_args()
    if args.cmd == "parse":
        parse_pdf(args.pdf, args.grade, args.area)
    elif args.cmd == "review":
        review_queue(args.grade, args.area)
    elif args.cmd == "approve":
        approve_unit(args.unit_id, args.reviewer)
    elif args.cmd == "build-index":
        build_index()


if __name__ == "__main__":
    main()
