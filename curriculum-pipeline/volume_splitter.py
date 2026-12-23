"""
Tusome CBE — Lower Primary (Grades 1-3) Volume Splitter
==========================================================
Grades 1-3 ship as 4 combined volume PDFs, each containing multiple subjects AND all
three grades sequentially inside one document — confirmed directly against
Volume 4 (Movement and Creative Activities): Grade One starts at page 2, Grade Two at
page 67, Grade Three at page 127, repeated per subject within the volume.

This is a genuinely different extraction problem from sync.py's other two paths:
- Grades 4-9: one PDF per subject (discover_subjects)
- Grades 10-12: category-grouped, subject identified from each PDF's own content (discover_senior_school_links + identify_pdf_subject)
- Grades 1-3 (this file): ONE PDF per volume, containing MULTIPLE subjects and MULTIPLE
  grades, split by table-of-contents page ranges.

Usage:
    python volume_splitter.py --volume-url <url> --volume-name "Volume 4" --grade 2
    python volume_splitter.py --volume-url <url> --volume-name "Volume 4" --grade 3
"""
import argparse
import re
from pathlib import Path

import pdfplumber
import requests

from ingest import parse_pdf

ROOT = Path(__file__).parent
RAW_DIR = ROOT / "raw_pdfs" / "lower_primary_volumes"
HEADERS = {"User-Agent": "TusomeCBE-CurriculumSync/1.0"}

GRADE_WORD = {"2": "GRADE TWO", "3": "GRADE THREE", "1": "GRADE ONE"}


def download_volume(url: str, volume_name: str) -> Path:
    RAW_DIR.mkdir(parents=True, exist_ok=True)
    dest = RAW_DIR / f"{volume_name.lower().replace(' ', '-')}.pdf"
    if not dest.exists():
        resp = requests.get(url, headers=HEADERS, timeout=120)
        resp.raise_for_status()
        dest.write_bytes(resp.content)
        print(f"[download] {volume_name} -> {dest}")
    else:
        print(f"[skip] {dest} already downloaded")
    return dest


def find_grade_page_ranges(pdf_path: Path) -> dict[str, tuple[int, int]]:
    """
    Scans every page for a 'GRADE <WORD>' heading (these repeat once per subject within
    the volume, not just once in the table of contents) and returns the page range for
    each requested grade's FIRST occurrence — the primary section — plus logs all
    occurrences, since a volume with multiple subjects has multiple Grade Two sections
    (one per subject), not just one.
    """
    occurrences: dict[str, list[int]] = {}
    with pdfplumber.open(pdf_path) as pdf:
        total_pages = len(pdf.pages)
        for page_num, page in enumerate(pdf.pages, start=1):
            text = (page.extract_text() or "").upper()
            for grade, word in GRADE_WORD.items():
                # Match as a standalone heading, not incidentally inside a sentence —
                # KICD headings are short, isolated lines (see the confirmed real text:
                # "GRADE TWO" alone on its own line).
                if re.search(rf"^\s*{word}\s*$", text, re.MULTILINE):
                    occurrences.setdefault(grade, []).append(page_num)

    print("[find] grade heading occurrences per grade (one per subject section in this volume):")
    for grade, pages in occurrences.items():
        print(f"  Grade {grade}: pages {pages}")

    # Each occurrence starts a section that runs until the next occurrence of ANY grade
    # heading (since subjects alternate Grade One -> Two -> Three sequentially, per the
    # confirmed table of contents pattern) or end of document.
    all_boundaries = sorted(
        (page, grade) for grade, pages in occurrences.items() for page in pages
    )
    ranges: dict[str, list[tuple[int, int]]] = {}
    for i, (start_page, grade) in enumerate(all_boundaries):
        end_page = all_boundaries[i + 1][0] - 1 if i + 1 < len(all_boundaries) else total_pages
        ranges.setdefault(grade, []).append((start_page, end_page))
    return ranges


def extract_page_range_text(pdf_path: Path, start_page: int, end_page: int) -> str:
    with pdfplumber.open(pdf_path) as pdf:
        pages = pdf.pages[start_page - 1:end_page]
        return "\n".join((p.extract_text() or "") for p in pages)


def split_volume_for_grade(volume_url: str, volume_name: str, grade: str, learning_area: str):
    pdf_path = download_volume(volume_url, volume_name)
    ranges = find_grade_page_ranges(pdf_path)

    if grade not in ranges:
        print(f"[split] no '{GRADE_WORD.get(grade, grade)}' heading found in {volume_name} — "
              f"check the volume actually covers this grade, or that the heading regex "
              f"still matches KICD's current formatting.")
        return

    staging_dir = ROOT / "output" / "staging"
    staging_dir.mkdir(parents=True, exist_ok=True)
    raw_blocks = []
    for section_num, (start, end) in enumerate(ranges[grade], start=1):
        text = extract_page_range_text(pdf_path, start, end)
        raw_blocks.append({
            "grade": grade,
            "learning_area": learning_area,
            "volume": volume_name,
            "page_range": f"{start}-{end}",
            "raw_section_text": text,
        })
        print(f"[split] Grade {grade} section {section_num}: pages {start}-{end} ({len(text)} chars)")

    out_file = staging_dir / f"g{grade}-{learning_area.lower().replace(' ', '-')}-raw.json"
    import json
    out_file.write_text(json.dumps(raw_blocks, indent=2, ensure_ascii=False))
    print(f"[split] wrote {len(raw_blocks)} raw section(s) -> {out_file}")
    print("[split] NEXT STEP: same as sync.py's other paths — a curriculum editor turns")
    print("        raw_section_text into structured units with tutor_grounding fields,")
    print("        then ingest.py review/approve as usual.")


if __name__ == "__main__":
    ap = argparse.ArgumentParser(description="Split a Grade 1-3 combined volume PDF by grade")
    ap.add_argument("--volume-url", required=True)
    ap.add_argument("--volume-name", required=True, help='e.g. "Volume 4"')
    ap.add_argument("--grade", required=True, choices=["1", "2", "3"])
    ap.add_argument("--learning-area", required=True,
                     help="Subject name within this volume, e.g. 'Movement Activities' — "
                          "a volume PDF covers 2-3 subjects; run once per subject.")
    args = ap.parse_args()
    split_volume_for_grade(args.volume_url, args.volume_name, args.grade, args.learning_area)
