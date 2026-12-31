# Religious Education Editorial and Technical Screen — 31 December 2026

## Scope and method

Screened 20 staged authored lesson packages on the current `main` branch:

- Junior School: eight lessons across Grades 7–9 (CRE, HRE and IRE where the staged baseline currently exists).
- Senior School: twelve lessons across Grades 10–12 (four CRE, four HRE and four IRE lesson records across the three grades, including the paired Grade 10 sequence).

The review inspected lesson metadata, learning intentions, success criteria, section completeness, practice and assessment prompts, mark allocations, expected answers, language metadata, teacher notes, provenance and review state. It is an editorial and technical screen only. It is not a substitute for qualified CRE, HRE or IRE subject-specialist review, nor does it certify KICD alignment.

No KICD curriculum-design document was downloaded, parsed, cached, indexed or reproduced. Existing repository source metadata and lesson notes were inspected only.

## Overall findings

1. All 20 inspected lesson records are staged as `PENDING_REVIEW`; reviewer identity, timestamp and reviewed-content hash are null. No lesson was approved or published.
2. The Junior School lessons generally contain all six instructional sections: introduction, explanation, worked example, guided practice, independent practice and reflection.
3. Three Grade 10 Senior School supplementary lessons — `g10-cre-parable-interpretation-evidence`, `g10-hre-purusharthas-life-choices` and `g10-ire-shura-consultation-decisions` — omit a `worked_example` section. Their remaining instructional sequence is present. Add a worked example or document why the selected lesson format intentionally omits one before approval.
4. Four Grade 10/11 HRE assessment prompts contain a mark-total mismatch against their explicit rubric allocations. The rubric allocations are internally clear; the prompt totals should be corrected to match them, subject to the relevant subject specialist's confirmation:
   - `g10-hindu-religious-education-dharma-responsible-action`: assessment 1 says 5 marks but allocates 4; assessment 2 says 5 marks but allocates 6.
   - `g11-hindu-religious-education-ahimsa-conflict-resolution`: assessment 1 says 5 marks but allocates 4; assessment 2 says 5 marks but allocates 6.
5. `g12-hindu-religious-education-seva-community-service` declares `language: en`, but both assessment prompts and expected answers are in Kiswahili. Confirm whether the intended package is bilingual or Kiswahili. Align the language metadata and instructional/assessment language consistently; do not silently translate without a language reviewer.
6. Six Junior School lessons use the same broad, non-measurable success-criteria template rather than criteria tied to the specific learning intention:
   - G7 HRE `g7-hre-enlightened-beings-ahimsa`
   - G9 HRE `g9-hre-enlightened-beings-contributions`
   - G7 IRE `g7-ire-ulumul-quran-revelation-guidance`
   - G9 IRE `g9-ire-virtues-modesty-contentment-trustworthiness`
   - G8 HRE `g8-hre-scriptures-guidance-peace-harmony`
   - G9 CRE `g9-cre-work-responsibility-christian-ethics`
   These should be rewritten as observable, topic-specific criteria after specialist confirmation. The Grade 8 CRE healing lesson has the same broad template and should also be refined. This makes seven Junior School records needing criteria refinement.
7. Some expected answers are broad summaries rather than question-by-question marking guidance. In particular, G9 HRE assessment answers should specify observable evidence for each allocated mark, and G10 CRE/HRE/IRE extended responses should be checked for rubric sufficiency and consistent marker guidance.
8. The reviewed content includes useful safeguarding and inclusion practices: do not force religious disclosure or devotional participation; distinguish religious traditions; use approved sources; avoid unsafe wildlife handling; protect recipient privacy and dignity; do not force reconciliation; and escalate threats or safeguarding concerns rather than relying on peer mediation. Preserve these safeguards in any later edits.

## Lesson-by-lesson screening record

| Grade | Learning area | Lesson ID | Screening outcome |
|---|---|---|---|
| 7 | CRE | `g7-cre-stewardship-over-animals-fish-birds` | Complete six-section sequence; topic-specific criteria and safe wildlife guidance. Specialist review still required. |
| 7 | HRE | `g7-hre-enlightened-beings-ahimsa` | Complete sequence and respectful tradition distinctions; success criteria generic. |
| 7 | IRE | `g7-ire-ulumul-quran-revelation-guidance` | Complete sequence; success criteria generic; verify religious/historical terminology with IRE specialist. |
| 8 | CRE | `g8-cre-healing-blind-bartimaeus` | Complete sequence; strong accessibility and learner-preference considerations; success criteria generic. |
| 8 | HRE | `g8-hre-scriptures-guidance-peace-harmony` | Complete sequence; selected Sanatan/Vedic, Jain, Buddhist and Sikh texts are distinguished; success criteria generic and source attribution needs specialist confirmation. |
| 9 | CRE | `g9-cre-work-responsibility-christian-ethics` | Complete sequence; success criteria generic; Grade 9 CRE catalogue status requires reconciliation (see below). |
| 9 | HRE | `g9-hre-enlightened-beings-contributions` | Complete sequence; criteria generic; assessment answers need stronger mark-by-mark guidance; confirm design references with HRE specialist. |
| 9 | IRE | `g9-ire-virtues-modesty-contentment-trustworthiness` | Complete sequence; criteria generic; confirm terminology and strand/sub-strand mapping with IRE specialist. |
| 10 | CRE | `g10-christian-religious-education-ethical-choices` | Complete sequence; topic-specific criteria; check expected-answer rubric detail with CRE specialist. |
| 10 | CRE | `g10-cre-parable-interpretation-evidence` | Worked-example section absent; other sections present; specialist review needed for interpretation and evidence expectations. |
| 10 | HRE | `g10-hindu-religious-education-dharma-responsible-action` | Topic-specific criteria; assessment 1/2 prompt totals mismatch rubric allocations (5 vs 4; 5 vs 6). |
| 10 | HRE | `g10-hre-purusharthas-life-choices` | Worked-example section absent; other sections present; check accurate contextual treatment of the four aims and internal diversity. |
| 10 | IRE | `g10-islamic-religious-education-amanah-accountability` | Topic-specific criteria and practical accountability examples; check terminology and assessment with IRE specialist. |
| 10 | IRE | `g10-ire-shura-consultation-decisions` | Worked-example section absent; other sections present; safeguard note appropriately recognises that safety issues may require more than a group vote. |
| 11 | CRE | `g11-christian-religious-education-stewardship` | Topic-specific criteria and evidence-based resource stewardship; check assessment sufficiency with CRE specialist. |
| 11 | HRE | `g11-hindu-religious-education-ahimsa-conflict-resolution` | Topic-specific criteria and appropriate escalation for threats; assessment 1/2 prompt totals mismatch rubric allocations (5 vs 4; 5 vs 6). |
| 11 | IRE | `g11-islamic-religious-education-adl-justice` | Topic-specific criteria; good distinction between identical treatment and fair adjustments; check subject-specific framing with IRE specialist. |
| 12 | CRE | `g12-christian-religious-education-forgiveness-reconciliation` | Topic-specific criteria; strong boundary, consent and non-coercion safeguards. |
| 12 | HRE | `g12-hindu-religious-education-seva-community-service` | Topic-specific criteria and community-consultation safeguards; Kiswahili assessments conflict with English language metadata. |
| 12 | IRE | `g12-islamic-religious-education-charity-social-responsibility` | Topic-specific criteria; strong privacy, consent, dignity and accounting safeguards; distinguish voluntary support from specific religious obligations. |

## Curriculum-source and coverage gates

- Grade 8 IRE is a known source-inspection gap. The repository authorization queue records the Grade 8 IRE design as metadata-only, with content retrieval prohibited pending source-specific written rights-holder authorization. Do not create or claim a mapped Grade 8 IRE lesson until the design is lawfully reviewed.
- Grade 9 CRE needs a repository metadata reconciliation. `grade_subject_catalogue.json` records official KICD-hosted Grade 9 CRE design-cover evidence, while `CONTENT_PACK_G1_G12.md` states that the current online catalogue section does not list Grade 9 CRE and marks it unresolved. The staged Grade 9 CRE lesson and authored-lessons README do not resolve this inconsistency by themselves. Confirm the applicable official listing/design and update the registry and documentation consistently before claiming eligibility.
- Junior School HRE and IRE source references must be checked by the respective subject specialists. A public URL or catalogue listing is not permission to retrieve, store or reproduce protected curriculum-design content.
- Senior School CRE, HRE and IRE lessons are registered as Social Sciences pathway electives in `senior_school_content_map.json`. This role assignment is separate from lesson approval and does not make pending lessons learner-visible.
- These 20 lessons are a staged baseline, not complete CRE/HRE/IRE grade coverage or a complete KICD sequence.

## Recommended next actions

1. Correct the four HRE prompt/rubric mark-total mismatches while preserving the explicit rubric allocations, then re-run canonical hash and curriculum CI validation.
2. Resolve the G12 HRE language metadata/assessment language mismatch with a Kiswahili/English language reviewer.
3. Add worked examples to the three Grade 10 lessons that omit them, or document an approved format exception.
4. Rewrite the seven Junior School generic success-criteria sets as observable, topic-specific criteria.
5. Strengthen mark-by-mark expected answers where the assessment uses allocated marks but the answer is currently only a broad summary.
6. Obtain CRE, HRE and IRE subject-specialist review and reconcile the Grade 9 CRE evidence before any administrator approval.
7. Keep all lessons `PENDING_REVIEW` until each exact revision has been independently reviewed and approved through the authorized workflow.

## Safeguards

This report changes no lesson package, database row, approval state, publication state or learner visibility. It does not certify KICD alignment. All 20 inspected lesson records remain `PENDING_REVIEW`.
