# Cross-Learning-Area Follow-up Review — 30 December 2026

## Purpose and scope

This report records a follow-up source review after the initial search-led screen in `CROSS_LEARNING_AREA_ASSESSMENT_SCREEN_2026-12-30.md`.

This was a targeted review of flagged assessment and practice-question candidates. It was **not** a full editorial audit of all 342 non-Science authored lessons, and it does not certify alignment to official KICD strands, sub-strands or specific learning outcomes.

No production records were changed. All reviewed authored lessons remain subject to the existing administrator review process; this work does not approve or publish lessons.

## Follow-up findings

### 1. Eight generic answer-template candidates

The eight non-Science lessons initially flagged for generic answer templates were rechecked in the current `main` branch. Their assessment tasks now use lesson-specific scenarios, data, calculations or observable criteria:

- G10 Home Science — balanced meals with local foods
- G11 Home Science — textile-care symbols
- G11 Agriculture — crop-water scheduling
- G11 Building Construction — material quantity estimates
- G12 Agriculture — farm enterprise records
- G11 Metalwork — metal properties and selection
- G10 Media Technology — audio recording levels
- G10 Marine and Fisheries Technology — aquatic habitat observation

Each was found to have two specific assessment prompts totalling 10 marks. These were not duplicated in another content PR during this follow-up.

### 2. Twelve generic marking-guide candidates

All twelve flagged lessons were inspected at the assessment-question and expected-answer level. The current versions contain question-specific scoring criteria, examples or evidence requirements. A generic phrase in a search result or a broad question stem was not treated as a defect where the rubric itself gave transparent, topic-relevant criteria.

The inspected set covered Pre-Technical Studies, Social Studies and related humanities topics: metallic materials; population growth and migration; African coordinates; East African coastal civilisation; freehand sketching; topographical maps; technical drawing conventions; national values; community poverty reduction; peaceful conflict resolution; indigenous knowledge systems; and early civilisations.

No additional content change was justified solely on the basis of the original search flag.

### 3. Twenty-two generic third-practice-question candidates

The third practice question in each of the 22 originally flagged lessons was inspected. Most already contained a topic-specific prompt and expected answer when checked against current source files. They were search candidates, not 22 confirmed defects.

One genuine remaining generic prompt was found in G7 English — *Summarising an informational text*. PR #90 replaces it with an original short paragraph and a specific summary task, alongside a second assessment prompt with explicit marking criteria. PR #90 is still awaiting CI at the time of this report; do not treat it as merged until all required checks pass.

### 4. Remaining Senior School Science lessons

The nine Senior School Science lessons previously flagged for stronger assessment design were rechecked on current `main`. All nine now have topic-specific practice and assessment questions, worked data or calculations where appropriate, and question-specific marking guidance totalling 10 marks:

- G10 Biology — observing variation and fair sampling
- G10 Chemistry — separating mixtures
- G10 General Science — water-quality indicators
- G11 Biology — ecosystem sampling and population data
- G11 Chemistry — particle model and conservation in chemical change
- G11 General Science — heat transfer and insulation
- G11 Physics — energy transfer and efficiency
- G12 General Science — environmental investigation evidence
- G12 Physics — electrical power and household energy

For all nine, canonical SHA-256 content hashes were recomputed and matched the stored hashes. Each retains three practice questions, two assessment questions and `PENDING_REVIEW` status. No duplicate revision was created in this follow-up.

### 5. Vocabulary search candidates

A phrase search for the suspected definition template returned 48 authored-lesson files (the search also returned the earlier report itself). The actual `key_vocabulary` fields in all 48 lesson files were inspected on current `main`. No placeholder definition matching the suspected template remains in those fields. The three earlier confirmed cases — G11 Agriculture crop-water scheduling, G12 Agriculture farm-enterprise records and G10 Media Technology audio-recording levels — now contain subject-specific definitions.

The search also matched ordinary lesson-body text and legitimate contextual definitions. Those matches were not classified as glossary defects. Some concise definitions may still benefit from subject-specialist enrichment, but no remaining template placeholder was confirmed by this check.

## Content PRs merged during this follow-up

The following content PRs were merged after their required CI checks passed. The counts are changed lesson files, not production approvals:

| PR | Main content area | Lesson files |
|---|---|---:|
| #79 | Applied Grade 4–12 practical assessments | 8 |
| #80 | Arabic, French, German and Mandarin language assessments | 11 |
| #81 | Literature, Media Technology, CRE, Indigenous Languages and English evidence assessments | 5 |
| #82 | Theatre, Sports and Pre-Technical assessments | 3 |
| #83 | Literature and source-synthesis assessments | 4 |
| #84 | Religious Education assessments | 6 |
| #85 | Creative Arts assessment rubrics | 2 |
| #86 | Primary and Junior Secondary applied assessments | 10 |
| #87 | Digital data safety and integrated farming | 2 |
| #88 | Fine Arts, Geography and Power Mechanics assessments | 4 |
| #89 | Junior Secondary English, Mathematics and Integrated Science assessments | 8 |
| **Total** |  | **63** |

PR #90 adds one more Grade 7 English lesson but remains open pending CI. Its lesson must remain `PENDING_REVIEW`.

## Quality and safety safeguards

- All authored content continues to be supplementary Tusome material; no official KICD endorsement or complete curriculum alignment is claimed.
- All content revisions preserve the review workflow and do not approve, publish or modify production lesson records.
- Fictional datasets are labelled as such. Calculations and marking criteria should be checked by subject specialists.
- Practical Science, workshop, agriculture, media and sports activities must follow teacher supervision, school risk assessments and appropriate safety procedures.
- Cultural and religious material requires subject-specialist review, respectful context and community permissions where relevant.
- Accessibility, grade suitability, language quality and assessment validity remain part of the administrator's academic review.

## Remaining work

1. Complete the source-level audit of the remaining non-Science authored lessons by learning area; the targeted checks above do not constitute a complete review of all 342 files.
2. Finish field-level inspection of the vocabulary candidates rather than relying on phrase-search counts.
3. Await all required CI checks on PR #90 before merging.
4. Keep all affected production lessons in `PENDING_REVIEW` until authorised human academic review is completed.
