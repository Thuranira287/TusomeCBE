"""
Tusome CBE — Coverage Report
==============================
Answers "is the curriculum actually populated yet?" truthfully, per grade and subject,
instead of leaving that implicit. Run after any sync/approve cycle:

    python coverage.py

Reads sources.json (what SHOULD exist, per KICD's own site) against curriculum-corpus/
(what's actually been reviewed and approved) and prints/writes a gap report. This is
deliberately boring and literal — it doesn't try to guess or fill gaps, only report them.
"""
import json
from pathlib import Path

from ingest import is_publishable_unit

ROOT = Path(__file__).parent
SOURCES_PATH = ROOT / "sources.json"
CORPUS_DIR = ROOT.parent / "curriculum-corpus"
REPORT_PATH = ROOT / "output" / "coverage_report.json"


def main():
    sources = json.loads(SOURCES_PATH.read_text())
    approved_by_grade: dict[str, set[str]] = {}

    for f in CORPUS_DIR.glob("*.json"):
        if f.name == "index.json":
            continue
        unit = json.loads(f.read_text())
        if not is_publishable_unit(unit):
            continue  # requires human approval, source authorization and integrity validation
        approved_by_grade.setdefault(unit["grade"], set()).add(unit["learning_area"])

    report = {"grades": {}}
    total_approved = 0
    for grade, cfg in sources["grades"].items():
        approved_subjects = sorted(approved_by_grade.get(grade, set()))
        total_approved += len(approved_subjects)
        report["grades"][grade] = {
            "listing_url": cfg["listing_url"],
            "page_layout": cfg.get("page_layout", "grades_4_9_standard"),
            "approved_subjects": approved_subjects,
            "approved_count": len(approved_subjects),
            "status": "NOT STARTED" if not approved_subjects else "PARTIAL — run sync.py and approve remaining units",
        }

    REPORT_PATH.parent.mkdir(parents=True, exist_ok=True)
    REPORT_PATH.write_text(json.dumps(report, indent=2, ensure_ascii=False))

    print("=" * 70)
    print("TUSOME CBE — CURRICULUM COVERAGE REPORT")
    print("=" * 70)
    for grade, data in report["grades"].items():
        print(f"Grade {grade:>3}  [{data['status']}]")
        if data["approved_subjects"]:
            print(f"           approved: {', '.join(data['approved_subjects'])}")
    print("-" * 70)
    print(f"Total approved subject-units across all grades: {total_approved}")
    print(f"Full report written to {REPORT_PATH}")
    print()
    print("This number should be near-zero until sync.py has been run against real")
    print("network access and a curriculum reviewer has approved real content — a low")
    print("count here is expected and correct at this stage, not a bug.")


if __name__ == "__main__":
    main()
