# Original Tusome lesson publishing

Original Tusome-authored lessons are stored separately from licensed curriculum-source records.

## Authoring

1. Add a JSON lesson under `authored-lessons/staging/`.
2. Validate against `authored_lesson_schema.json`.
3. Calculate `content_hash` as SHA-256 of canonical UTF-8 JSON: sort object keys, use compact separators, preserve Unicode, and exclude only `content_hash` and `review_status`.
4. Set `review_status.state` to `PENDING_REVIEW` while awaiting review. Keep `reviewed_by`, `reviewed_at`, and `reviewed_content_hash` null.
5. An independent academic reviewer must review the exact content and set `state=APPROVED`, their reviewer identity, an offset-aware timestamp, and `reviewed_content_hash` equal to the lesson's current `content_hash`.

Any edit to lesson content changes the hash and invalidates the previous approval. The author cannot approve their own lesson. Use the explicit CLI approval command after independent review:

```bash
python curriculum-pipeline/validate_authored_lessons.py --approve curriculum-pipeline/authored-lessons/staging/lesson-file.json --reviewer reviewer@example.org
```

The command records the reviewer identity, UTC timestamp and exact reviewed content hash. It rejects self-approval and invalid lesson content.

## Validation and publishing

Run:

```bash
pip install -r curriculum-pipeline/requirements.txt
python curriculum-pipeline/validate_authored_lessons.py --build-index
python -m unittest discover -s curriculum-pipeline -p 'test_*.py' -v
```

The publisher writes `curriculum-corpus/authored-lessons/manifest.json` and copies only independently approved, hash-valid lessons into that directory. Pending, rejected, revoked, malformed, third-party, or hash-mismatched content is excluded.

The CI workflow uploads this directory as the `tusome-approved-authored-lessons` artifact. The Pages publishing workflow rebuilds the approved package from the reviewed staging source and deploys it under `/authored-lessons/` alongside the approved curriculum package. It is triggered on the main branch when authored lesson sources or the publication validator change. The app does not expose links to third-party websites.

The static content origin must be configured at application build/launch time. Android uses the Gradle `CONTENT_BASE_URL` property or `content.base.url` in `local.properties`; desktop uses `TUSOME_CONTENT_URL` or `-Dtusome.content.url`; iOS reads `TUSOME_CONTENT_URL` from Info.plist. The repository intentionally has no fabricated default origin: an empty value disables static content requests and reports that distribution is not configured. Set this value to the deployed GitHub Pages site root before distributing a client build.

## Learner delivery

The app synchronises this package only after the authenticated curriculum endpoint confirms learner access. A denied entitlement clears the authored lesson cache; temporary network failure preserves previously downloaded content for offline study. The reader displays only approved lessons matching the learner's grade, learning area, and selected language.

## Grade 1–12 coverage inventory

Generate the internal coverage report with:

```bash
python curriculum-pipeline/coverage.py
```

The report is written to `curriculum-pipeline/output/coverage_report.json`. CI also uploads it as the `tusome-grade-coverage-report` artifact.

The report keeps four evidence levels separate:

- Catalogue learning-area references are candidates only. Lower Primary and Grades 4–9 reference lists are group-level lists, while Senior School entries are catalogue candidates. None is represented as a confirmed grade-specific offering or pathway eligibility rule.
- Original Tusome lessons are counted separately by structural validity, review state, and verified publication manifest membership.
- Curriculum units count as learner-available only when `is_publishable_unit` confirms source-specific redistribution authorization, review, provenance, and content integrity. Legacy or unverified corpus files are reported as excluded.
- E-book catalogue entries are metadata-only candidates. The report separately counts listed resources and resources with an explicitly recorded rights-cleared status; a catalogue listing never grants permission to download, host, cache, index, or redistribute a book.

A missing subject/grade content entry is a coverage gap, not a placeholder to be filled with generated or assumed curriculum. The report does not infer official learning outcomes, grade-specific subject availability, Senior School pathway rules, or commercial reuse rights.
