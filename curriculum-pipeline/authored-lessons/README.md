# Tusome authored lesson staging

This directory contains original Tusome supplementary lesson packages. Files under `staging/` are not learner-published merely because they pass structural or curriculum validation.

## Review and publication controls

- Every new lesson must have a canonical SHA-256 `content_hash` and explicit provenance.
- New material starts with `review_status.state = PENDING_REVIEW`.
- Only an authorized administrator may approve a lesson after checking the content, source references, grade/learning-area eligibility, strand/sub-strand mapping, accuracy, assessment suitability and accessibility.
- Publication tooling must exclude pending, invalid, hash-tampered or otherwise unapproved lessons.
- Never change a review status or approve content as part of an authoring-only content wave.

## Junior School Religious Education baseline

The current staged baseline includes original supplementary lessons for:

- Grade 7: Christian Religious Education, Hindu Religious Education and Islamic Religious Education.
- Grade 8: Christian Religious Education and Hindu Religious Education.
- Grade 9: Christian Religious Education, Hindu Religious Education and Islamic Religious Education.

Grade 8 Islamic Religious Education remains a source-inspection gap. KICD's official online reader confirms the grade-specific design exists, and the KICD 2026 broadcast timetable lists IRE Grade 8, but the design text was not available for strand/sub-strand inspection during this authoring wave. Do not create a mapped Grade 8 IRE lesson until the design is reviewed.

## KICD source rights

Store official source metadata and canonical links only unless written, source-specific permission authorizes copying, caching, indexing or redistribution. The lessons are independently authored Tusome supplements; they are not official KICD publications and must not reproduce protected design or textbook passages.


## Production database staging

Original authored lesson packages can be transferred to PostgreSQL without making them public:

1. Deploy the backend migration and admin staging endpoints.
2. Set `TUSOME_API_BASE_URL` and `TUSOME_ADMIN_TOKEN` in the local shell; never commit or share the token.
3. Run `python curriculum-pipeline/import_authored_lessons.py` for a full read-only schema/hash preflight.
4. Review the dry-run count and file list.
5. Run the same command with `--apply` to insert the packages into `authored_curriculum_lessons` with status `PENDING_REVIEW`.
6. An administrator reviews each exact lesson revision through `GET /v1/admin/authored-lessons/review-queue` and approves it with `POST /v1/admin/authored-lessons/{lessonId}/approve`, supplying the reviewed content hash.

The importer never approves content. The backend independently verifies the lesson's canonical hash, original Tusome ownership metadata, third-party-material declaration, and pending review state. The database keeps revisions immutable by lesson ID and content hash. Approval is an audited administrator action, and only an approved revision whose reviewer remains an active administrator is included in the admin-published result.

This staging API does not yet replace the learner app's existing curriculum reader. Learner-facing integration must use only the backend's approved/published view and enforce the learner's grade and subject/pathway access rules.
