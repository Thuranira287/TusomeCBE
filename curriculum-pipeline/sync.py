"""
Tusome CBE — KICD Source Sync
================================
Replaces manual "download one PDF, upload it, repeat per subject per grade" with a
single sync step per grade:

    python sync.py sync --grade 5
    python sync.py sync --all              # every grade in sources.json

What it does:
  1. Fetches the grade's listing page from sources.json (one page lists every subject
     for that grade on kicd.ac.ke).
  2. Parses out each "### <Subject>" heading + its link. KICD hosts these as Google
     Drive preview links, not direct PDFs on kicd.ac.ke — this normalizes those into
     direct-download URLs.
  3. Records official catalogue links and source metadata.
  4. Does not download, reproduce, extract, or store KICD curriculum documents unless
     a source-specific redistribution authorization is recorded in approved_sources.json.
  5. After permission is verified, an authorized workflow may stage the exact licensed
     document for curriculum review.

Rights note: KICD curriculum PDFs state that reproduction or storage in a retrieval
system requires prior written permission. Public online viewing is not a redistribution
license. Until a source-specific permission record is verified, sync is metadata-only.
Run `python sync.py discover --grade 5` to inspect catalogue links without downloading.
"""
import argparse
import hashlib
import json
import re
import sys
from pathlib import Path
from urllib.parse import urlparse, parse_qs

import requests
from bs4 import BeautifulSoup

from ingest import parse_pdf, is_verified_source_record

ROOT = Path(__file__).parent
SOURCES_PATH = ROOT / "sources.json"
STATE_PATH = ROOT / "sync_state.json"
RAW_DIR = ROOT / "raw_pdfs"
APPROVED_SOURCES_PATH = ROOT / "approved_sources.json"

HEADERS = {"User-Agent": "TusomeCBE-CurriculumSync/1.0 (contact: curriculum-team@tusome.example)"}


def has_source_redistribution_authorization(source_url: str, grade: str) -> bool:
    """Check whether a source-specific permission record exists before fetching bytes."""
    registry = load_json(APPROVED_SOURCES_PATH, {"sources": []})
    records = registry.get("sources", []) if isinstance(registry, dict) else []
    return any(
        is_verified_source_record(record)
        and record.get("source_url") == source_url
        and str(record.get("grade", "")) == str(grade)
        and record.get("source_verified") is True
        and record.get("grade_subject_match_verified") is True
        and record.get("redistribution_authorized") is True
        and isinstance(record.get("rights_evidence_reference"), str)
        and bool(record["rights_evidence_reference"].strip())
        and re.fullmatch(r"[0-9a-fA-F]{64}", str(record.get("source_sha256", "")))
        for record in records
    )


def has_redistribution_authorization(source_url: str, grade: str, learning_area: str) -> bool:
    """Fail closed unless written redistribution rights are independently recorded."""
    registry = load_json(APPROVED_SOURCES_PATH, {"sources": []})
    records = registry.get("sources", []) if isinstance(registry, dict) else []
    return any(
        is_verified_source_record(record)
        and record.get("source_url") == source_url
        and str(record.get("grade", "")) == str(grade)
        and record.get("learning_area") == learning_area
        and record.get("source_verified") is True
        and record.get("grade_subject_match_verified") is True
        and record.get("redistribution_authorized") is True
        and isinstance(record.get("rights_evidence_reference"), str)
        and bool(record["rights_evidence_reference"].strip())
        and re.fullmatch(r"[0-9a-fA-F]{64}", str(record.get("source_sha256", "")))
        for record in records
    )


def load_json(path: Path, default):
    return json.loads(path.read_text()) if path.exists() else default


def save_json(path: Path, data):
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False))


def slugify(subject: str) -> str:
    return re.sub(r"[^a-z0-9]+", "-", subject.lower()).strip("-")


def normalize_drive_link(url: str) -> str:
    """Google Drive '.../file/d/<ID>/preview' -> a direct-download URL."""
    m = re.search(r"/file/d/([^/]+)/", url)
    if m:
        file_id = m.group(1)
        return f"https://drive.google.com/uc?export=download&id={file_id}"
    return url


def discover_subjects(listing_html: str) -> dict[str, str]:
    """
    Parses a Grades 4-9 style KICD listing page.
    Attempts two strategies:
    1. New Layout: Nested <details> and <iframe> structure (discovered 2026-08).
    2. Legacy Layout: '### <Subject>' headings + direct links.
    """
    subjects = discover_nested_subjects(listing_html)
    if subjects:
        return subjects

    # Fallback to legacy regex-based discovery
    pattern = re.compile(r"###\s+([A-Za-z &]+?)\s*\n+\s*\[?(https?://\S+?)\]?\s*(?:\(|\n|$)")
    for match in pattern.finditer(listing_html):
        subject, url = match.group(1).strip(), match.group(2).strip()
        subjects[subject] = normalize_drive_link(url)
    return subjects


def discover_nested_subjects(listing_html: str) -> dict[str, str]:
    """
    Parses the new KICD layout using <details> and <iframe>.
    Typical structure: <details><summary>Subject Name</summary>...<iframe src=".../preview"></iframe></details>
    Also handles nesting where subjects might be grouped under category <details>.
    """
    soup = BeautifulSoup(listing_html, "html.parser")
    subjects = {}

    # Look for all <details> tags that contain an <iframe>
    for details in soup.find_all("details"):
        summary = details.find("summary")
        if not summary:
            continue

        subject = summary.get_text(strip=True)
        # Some summary tags might have nested tags, get_text(strip=True) is safest.

        # Look for iframe inside THIS details block (not in its children's details blocks)
        # but find() is recursive. We want the one closest to this summary.
        iframe = details.find("iframe", recursive=True)
        if iframe and iframe.get("src"):
            url = iframe["src"]
            # Check if this is a Drive link
            if "drive.google.com" in url:
                subjects[subject] = normalize_drive_link(url)

    return subjects


def discover_senior_school_links(listing_html: str) -> dict[str, list[str]]:
    """
    Grade 10-12 pages use a DIFFERENT layout: '### <Category>' (e.g. "Pure Sciences",
    "Technical Studies") followed by SEVERAL links with no per-subject name in the page
    text at all — the individual subject names only exist inside each PDF itself.
    Returns {category_name: [url, url, ...]}.

    This is a real structural difference from the Grade 4-9 pages, confirmed against
    the live Grade 10 page (fetched 2026-08-17) — e.g. "Pure Sciences" grouped 6 links,
    "Applied Sciences" grouped 4, with zero subject names in the surrounding text.
    Do not assume link order maps predictably to any subject list — identify each PDF
    from its own content (see identify_pdf_subject) rather than positional guessing.
    """
    categories: dict[str, list[str]] = {}
    # Split on "### Heading" blocks, capture every URL until the next heading
    blocks = re.split(r"###\s+([A-Za-z &]+?)\s*\n", listing_html)[1:]  # drop preamble
    for i in range(0, len(blocks) - 1, 2):
        category, body = blocks[i].strip(), blocks[i + 1]
        urls = re.findall(r"https?://\S+", body.split("###")[0])
        # dedupe while preserving order (markdown link syntax repeats the URL twice)
        seen = []
        for u in urls:
            u = u.rstrip(")]")
            norm = normalize_drive_link(u)
            if norm not in seen:
                seen.append(norm)
        categories[category] = seen
    return categories


def identify_pdf_subject(pdf_path: Path, known_subjects: list[str]) -> str | None:
    """
    Senior School PDFs aren't named by the listing page, so identify each one from its
    own first-page text (KICD design PDFs carry the subject name in a title/header).
    Matches against `known_subjects` (pull this from SeniorSchoolCurriculum.pathwaySubjects
    names on the Kotlin side, kept in sync manually — see domain/model/SeniorSchoolPathway.kt).

    Returns the matched subject name, or None if no confident match — in which case
    the file MUST be routed to manual curriculum-reviewer tagging (see
    raw_pdfs/<grade>/_unidentified/ in sync_senior_school_grade), never guessed.
    """
    import pdfplumber

    with pdfplumber.open(pdf_path) as pdf:
        first_page_text = (pdf.pages[0].extract_text() or "") if pdf.pages else ""

    normalized = first_page_text.upper()
    matches = [s for s in known_subjects if s.upper() in normalized]
    if len(matches) == 1:
        return matches[0]
    # Zero or ambiguous (multiple) matches both fail closed — no guessing.
    return None


def sync_senior_school_grade(grade: str, known_subjects: list[str], dry_run: bool = False):
    """
    Grade 10-12 sync: download every link per category, then identify each PDF from
    its own content. Confidently identified files feed straight into parse_pdf with the
    correct learning_area; everything else lands in _unidentified/ for a human to tag —
    never auto-approved with a guessed subject name.
    """
    sources = load_json(SOURCES_PATH, {"grades": {}})
    grade_cfg = sources["grades"].get(grade)
    if not grade_cfg:
        print(f"[sync] no source configured for grade {grade}")
        return

    state = load_json(STATE_PATH, {})
    grade_dir = RAW_DIR / grade
    unidentified_dir = grade_dir / "_unidentified"
    grade_dir.mkdir(parents=True, exist_ok=True)
    unidentified_dir.mkdir(parents=True, exist_ok=True)

    html = fetch_listing_page(grade_cfg["listing_url"])
    categories = discover_senior_school_links(html)
    total_links = sum(len(v) for v in categories.values())
    print(f"[sync] grade {grade}: {len(categories)} categories, {total_links} PDF links discovered")

    if dry_run:
        for cat, urls in categories.items():
            print(f"  [discover] {cat}: {len(urls)} link(s)")
        return

    for category, urls in categories.items():
        for idx, url in enumerate(urls, start=1):
            key = f"{grade}:{category}:{idx}"
            if not has_source_redistribution_authorization(url, grade):
                print(f"  [rights required] {category} #{idx} — document download disabled")
                continue
            resp = requests.get(url, headers=HEADERS, timeout=60, stream=True)
            resp.raise_for_status()
            body = resp.content
            sig = f"sha256:{hashlib.sha256(body).hexdigest()}"

            if state.get(key, {}).get("signature") == sig:
                print(f"  [skip] {category} #{idx} — unchanged")
                continue

            tmp_path = unidentified_dir / f"{slugify(category)}-{idx}.pdf"
            tmp_path.write_bytes(body)

            subject = identify_pdf_subject(tmp_path, known_subjects)
            if subject and has_redistribution_authorization(url, grade, subject):
                dest = grade_dir / f"{slugify(subject)}.pdf"
                tmp_path.rename(dest)
                state[key] = {"url": url, "signature": sig, "local_path": str(dest), "subject": subject}
                print(f"  [identified] {category} #{idx} -> {subject} -> {dest}")
                parse_pdf(dest, grade=grade, learning_area=subject)
            else:
                tmp_path.unlink(missing_ok=True)
                print(
                    f"  [NOT STAGED] {category} #{idx} — subject identification or "
                    "subject-specific redistribution authorization is missing"
                )

    save_json(STATE_PATH, state)
    unidentified_remaining = list(unidentified_dir.glob("*.pdf"))
    if unidentified_remaining:
        print(f"[sync] {len(unidentified_remaining)} file(s) in {unidentified_dir} need manual subject tagging before they can be parsed.")



def fetch_listing_page(url: str) -> str:
    resp = requests.get(url, headers=HEADERS, timeout=30)
    resp.raise_for_status()
    return resp.text


def content_signature(resp: requests.Response) -> str:
    """Prefer a server-provided change signal; fall back to hashing the body."""
    if etag := resp.headers.get("ETag"):
        return f"etag:{etag}"
    if last_mod := resp.headers.get("Last-Modified"):
        return f"lastmod:{last_mod}"
    return f"sha256:{hashlib.sha256(resp.content).hexdigest()}"



def discover_lower_primary_subjects(listing_html: str) -> dict[str, str]:
    """
    Discovers Grade 1-3 combined learning-area documents from the official KICD
    Lower Primary catalogue. Each document covers Grades 1, 2 and 3; the dedicated
    volume splitter extracts the requested grade before any editor normalization.
    A URL shared by multiple learning-area labels is staged once under an explicit
    combined-area label; a reviewer must split and tag its content before approval.
    """
    soup = BeautifulSoup(listing_html, "html.parser")
    expected = {
        "english": "English",
        "kiswahili": "Kiswahili",
        "mathematical activities": "Mathematical Activities",
        "environmental activities": "Environmental Activities",
        "creative activities": "Creative Activities",
        "christian religious education": "Christian Religious Education",
        "hindu religious education": "Hindu Religious Education",
        "islamic religious education": "Islamic Religious Education",
        "indigenous languages": "Indigenous Languages",
    }
    discovered: dict[str, str] = {}
    url_owners: dict[str, list[str]] = {}
    for anchor in soup.find_all("a", href=True):
        label = re.sub(r"\s+", " ", anchor.get_text(" ", strip=True)).strip()
        normalized = label.lower()
        if "grade 1-3" not in normalized:
            continue
        subject = next((area for key, area in expected.items() if key in normalized), None)
        if not subject:
            continue
        url = normalize_drive_link(anchor["href"])
        if "drive.google.com" not in url:
            continue
        discovered[subject] = url
        url_owners.setdefault(url, []).append(subject)

    ambiguous_urls = {url for url, owners in url_owners.items() if len(set(owners)) > 1}
    for url in ambiguous_urls:
        owners = sorted({subject for subject, source_url in discovered.items() if source_url == url})
        for subject in owners:
            discovered.pop(subject, None)
        combined_label = "Combined Learning Areas - " + " and ".join(owners)
        discovered[combined_label] = url
        print(
            f"  [MANUAL SUBJECT SEGMENTATION REQUIRED] {combined_label} "
            "shares one official source document"
        )

    return discovered


def sync_lower_primary_grade(grade: str, dry_run: bool = False):
    """
    Grade 1-3 sync: discover combined learning-area PDFs from KICD's Lower Primary
    catalogue, then split each document by the exact grade heading. Raw extracted
    sections remain in staging for curriculum-editor normalization and approval.
    """
    sources = load_json(SOURCES_PATH, {"grades": {}})
    grade_cfg = sources["grades"].get(grade)
    if not grade_cfg:
        print(f"[sync] no Lower Primary source configured for grade {grade}")
        return

    html = fetch_listing_page(grade_cfg["listing_url"])
    subjects = discover_lower_primary_subjects(html)
    print(f"[sync] Lower Primary grade {grade}: {len(subjects)} learning-area documents discovered")

    if not subjects:
        print("[sync] no unambiguous Grade 1-3 source links found; no files were downloaded")
        return

    from volume_splitter import split_volume_for_grade
    for subject, url in subjects.items():
        if dry_run:
            print(f"  [discover] {subject} -> {url}")
            continue
        if not has_redistribution_authorization(url, grade, subject):
            print(f"  [rights required] {subject} — catalogue link recorded; document download disabled")
            continue
        volume_name = f"grade-1-3-{slugify(subject)}"
        if subject.startswith("Combined Learning Areas - "):
            print(f"  [MANUAL SUBJECT SEGMENTATION REQUIRED] {subject}")
        split_volume_for_grade(url, volume_name, grade, subject)


def sync_grade(grade: str, dry_run: bool = False):
    if int(grade) <= 3:
        sync_lower_primary_grade(grade, dry_run=dry_run)
        return
    if int(grade) >= 10:
        from domain_subjects import KNOWN_SENIOR_SCHOOL_SUBJECTS  # kept in sync with SeniorSchoolPathway.kt
        sync_senior_school_grade(grade, KNOWN_SENIOR_SCHOOL_SUBJECTS, dry_run=dry_run)
        return

    sources = load_json(SOURCES_PATH, {"grades": {}})
    grade_cfg = sources["grades"].get(grade)
    if not grade_cfg:
        print(f"[sync] no source configured for grade {grade} in sources.json")
        return

    state = load_json(STATE_PATH, {})
    grade_dir = RAW_DIR / grade
    grade_dir.mkdir(parents=True, exist_ok=True)

    print(f"[sync] fetching listing page for grade {grade}: {grade_cfg['listing_url']}")
    html = fetch_listing_page(grade_cfg["listing_url"])
    subjects = discover_subjects(html)
    print(f"[sync] discovered {len(subjects)} subjects: {', '.join(subjects) or '(none — check page template)'}")

    for subject, url in subjects.items():
        key = f"{grade}:{subject}"
        dest = grade_dir / f"{slugify(subject)}.pdf"

        if dry_run:
            print(f"  [discover] {subject} -> {url}")
            continue
        if not has_redistribution_authorization(url, grade, subject):
            print(f"  [rights required] {subject} — catalogue link recorded; document download disabled")
            continue

        # HEAD first where possible to check for changes cheaply; Google Drive doesn't
        # always cooperate with HEAD, so fall back to a streamed GET either way.
        resp = requests.get(url, headers=HEADERS, timeout=60, stream=True)
        resp.raise_for_status()
        body = resp.content
        sig = f"sha256:{hashlib.sha256(body).hexdigest()}"  # hash actual bytes — most reliable across Drive/KICD

        if state.get(key, {}).get("signature") == sig:
            print(f"  [skip] {subject} — unchanged since last sync")
            continue

        dest.write_bytes(body)
        state[key] = {"url": url, "signature": sig, "local_path": str(dest)}
        print(f"  [downloaded] {subject} -> {dest} ({len(body)} bytes)")

        # Feed straight into the existing parse stage — no manual upload step.
        parse_pdf(dest, grade=grade, learning_area=subject)

    if not dry_run:
        save_json(STATE_PATH, state)
        print(f"[sync] state saved -> {STATE_PATH}")


def main():
    ap = argparse.ArgumentParser(description="Sync KICD curriculum design PDFs by grade")
    sub = ap.add_subparsers(dest="cmd", required=True)

    p_sync = sub.add_parser("sync", help="sync only sources with verified redistribution authorization")
    p_sync.add_argument("--grade")
    p_sync.add_argument("--all", action="store_true")

    p_discover = sub.add_parser("discover", help="dry-run: show what would be synced, download nothing")
    p_discover.add_argument("--grade", required=True)

    args = ap.parse_args()
    sources = load_json(SOURCES_PATH, {"grades": {}})

    if args.cmd == "discover":
        sync_grade(args.grade, dry_run=True)
    elif args.cmd == "sync":
        grades = sources["grades"].keys() if args.all else [args.grade]
        for g in grades:
            sync_grade(g, dry_run=False)


if __name__ == "__main__":
    main()
