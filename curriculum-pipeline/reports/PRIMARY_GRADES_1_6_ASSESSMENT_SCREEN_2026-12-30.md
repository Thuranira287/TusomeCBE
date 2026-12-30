# Primary Grades 1–6 Assessment Screen — 30 December 2026

## Scope

A source-level screen was completed for all 73 authored lesson JSON files currently present for Grades 1–6:

- Grades 1–3: 18 lessons
- Grades 4–6: 55 lessons

The screen inspected each lesson's practice questions and assessment questions for topic relevance, repeated or generic prompts, question coverage and mark allocation. Where a lesson showed a clear assessment-specificity or coverage concern, the relevant lesson sections and expected answers were also reviewed before editing.

This was a targeted quality screen of the current authored source set. It is not a formal KICD curriculum audit, a subject-specialist sign-off or a claim that all learning outcomes have been comprehensively assessed.

## Findings and remediation

### Early Primary: Grades 1–3

Four lessons had only one short recall assessment item. They now have a second applied item that checks whether learners can use the idea in a simple, familiar situation:

- G2 Environmental Activities — caring for plants: safe, gentle watering and recognising that plant water needs differ.
- G3 Environmental Activities — observing weather: interpreting a dated three-day record without overgeneralising.
- G2 Kiswahili — naming and describing familiar objects: describing an observed object and its use in complete sentences.
- G3 Kiswahili — writing a short friendly message: greeting, clear message, sender name and privacy awareness.

Changes are in PR #109, merged after curriculum, migration and backend CI passed.

### Upper Primary: Grades 4–6

The screen found three clear assessment issues:

1. G4 Kiswahili — narrating a story in sequence: one assessment prompt was generic. It now checks a concrete sequence using an original four-sentence example and explicit marking guidance.
2. G4 Kiswahili — using punctuation marks: one assessment prompt was generic. It now asks learners to correct a specific sentence using capitalisation, a full stop and a question mark.
3. G4 Kiswahili — reading and understanding a short passage: the lesson had only one assessment item. A second question now uses an original short passage and asks for the main idea and two supporting details.

These changes are in PR #110, merged after all three CI checks passed.

Two further single-item assessment lessons were identified:

- G5 Kiswahili — writing a coherent paragraph: a second item asks learners to identify an unrelated sentence and explain why it interrupts paragraph coherence.
- G5 Social Studies — caring for shared community resources: a second item asks learners to respond safely to a leaking public tap by reporting it rather than attempting an unsafe repair.

These changes are in PR #112. Curriculum and migration checks have passed; backend CI is still running. Do not treat PR #112 as merged until its backend check succeeds and the PR is confirmed merged.

## Checks that did not require changes

The remaining reviewed lesson files generally contained topic-specific practice and assessment tasks with explicit mark allocations. A varied total mark count across lessons is not itself a defect; the important check is that each question's marking guidance agrees with its allocated marks and the task being assessed.

A separate cross-grade check found eight Senior School language and communication lessons whose embedded generic 25-mark rubric did not match the total allocated to their two assessment questions. These were corrected with task-specific rubrics in PR #108, which merged after all CI checks passed. The corrected totals are 20, 22, 24 or 26 marks depending on the existing tasks; the assessment questions themselves were not changed.

## Safeguards

- All edited lessons retain `PENDING_REVIEW`.
- No production database records, approvals or published curriculum indexes were changed.
- New examples are original supplementary teaching material, not copied or represented as official KICD text.
- Safety-sensitive scenarios emphasise teacher/adult guidance, appropriate reporting and avoiding unsupervised repairs or hazardous activities.
- Formal curriculum alignment, language quality and assessment validity remain subject to authorised human academic review.

## Remaining work

1. Complete PR #112 after all required CI checks pass.
2. Continue the same structured source-level screen for Grades 7–9 and Senior School learning areas, keeping review findings separate from formal curriculum approval.
3. Continue specialist review of language accuracy, cultural context, accessibility and practical safety before any lesson is approved or published.
