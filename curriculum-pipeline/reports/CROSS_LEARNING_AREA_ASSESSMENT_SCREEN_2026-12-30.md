# Cross-learning-area assessment quality screen
**Review date:** 30 December 2026  
**Baseline:** `main` at `3749df2c36a070fca24ee10ea9a68338e5d806e1`  
**Scope:** Initial repository-wide search-led screen of non-Science authored lessons. This is not yet a full subject-by-subject review of all 342 non-Science lesson files.

## Method and limits
Searched authored lesson JSON files for repeated generic expected-answer and marking-guide templates, then fetched and inspected matching lesson question sets. A generic marking guide does not automatically make a question invalid: where the prompt is specific, it can still be answered by a learner. However, it gives teachers insufficient guidance for consistent, transparent marking. Findings below are screening candidates requiring subject-level review, not final judgments on whole lessons.

No KICD strand, sub-strand or learning-outcome alignment is certified. No lessons were edited, approved or published. All reviewed records remain `PENDING_REVIEW`.

## A. Eight lessons with generic practice and assessment answer templates

The following eight non-Science lessons use near-identical generic expected answers in the practice and assessment sets. Their lesson topics and question prompts differ, but the answer keys do not provide topic-specific success evidence.

| Grade / learning area | Lesson ID | Main issue |
|---|---|---|
| G10 Home Science | `g10-home-science-balanced-meals-local-foods` | Practice answers do not identify food groups, meal balance or a concrete local-food example; assessment answers are generic rather than a meal-planning rubric. |
| G11 Home Science | `g11-home-science-textile-care-symbols` | No symbol-specific interpretation, fabric-care decision or explanation of consequences in answer guidance. |
| G11 Agriculture | `g11-agriculture-crop-water-scheduling` | No worked irrigation-scheduling calculation or crop/soil/weather evidence in the expected answers. |
| G11 Building Construction | `g11-building-construction-material-quantity-estimates` | No measurement, quantity calculation, units, wastage allowance or checking method in the expected answers. |
| G12 Agriculture | `g12-agriculture-farm-enterprise-records` | No record-based calculation or interpretation (e.g. costs, revenue, gross margin, yield or trend) in the answer guidance. |
| G11 Metalwork | `g11-metalwork-metal-properties-selection` | No property-to-use justification, material-selection criteria or workshop-safety evidence in the answer guidance. |
| G10 Media Technology | `g10-media-technology-audio-recording-levels` | No specific recording-level, clipping/noise, signal-meter or monitoring evidence in the answer guidance. |
| G10 Marine and Fisheries Technology | `g10-marine-fisheries-aquatic-habitat-observation` | No structured field observations, habitat indicators, sampling method or ecological limitation in the answer guidance. |

**Recommended action:** revise answer keys and marking points to match the exact question. Include worked calculations, labelled outputs, decision criteria, expected terminology, acceptable alternatives and safety controls where relevant. Do not invent official KICD content or claims.

## B. Twelve lessons with topic-specific questions but generic assessment marking guidance

These lessons have identifiable subject-specific prompts, but both assessment expected answers repeat a generic statement: “A strong response should be accurate, use relevant examples or evidence, explain the reasoning and acknowledge any important limitation.” This does not tell a teacher which evidence earns each mark.

| Grade / learning area | Lesson ID | Assessment focus requiring a usable marking guide |
|---|---|---|
| G7 Pre-Technical Studies | `g7-pre-technical-metallic-materials-properties-and-uses` | Compare steel, aluminium and copper; explain why colour alone is unreliable. |
| G8 Social Studies | `g8-social-studies-population-growth-and-migration` | Explain population-change factors and effects of migration. |
| G7 Social Studies | `g7-social-studies-locating-african-places-with-coordinates` | Distinguish latitude/longitude and interpret coordinates. |
| G8 Social Studies | `g8-social-studies-east-african-coastal-civilisation` | Explain coastal interaction and cultural/commercial exchange. |
| G7 Pre-Technical Studies | `g7-pre-technical-freehand-sketching-lines-and-shapes` | Sketch labelled 2D shapes and explain proportion checks. |
| G9 Social Studies | `g9-social-studies-topographical-maps-human-activities` | Interpret relief/land-use evidence from a map extract. |
| G7 Pre-Technical Studies | `g7-pre-technical-purpose-and-conventions-of-technical-drawing` | Produce a labelled drawing with dimensions and units. |
| G7 Social Studies | `g7-social-studies-constitution-and-national-values-in-daily-life` | Explain constitutional purposes and apply national values. |
| G9 Social Studies | `g9-social-studies-community-poverty-reduction` | Explain factors/responses and propose measurable sustainable action. |
| G8 Social Studies | `g8-social-studies-peaceful-conflict-resolution` | Describe a resolution process and recognise safeguarding cases. |
| G9 Social Studies | `g9-social-studies-indigenous-knowledge-systems` | Describe knowledge forms and respectful community research. |
| G7 Social Studies | `g7-social-studies-understanding-early-civilisations` | Describe civilisation features and distinguish observation from interpretation. |

**Recommended action:** create a question-specific marking scheme. For each question, allocate marks to distinct facts, examples, calculations, map/diagram accuracy, evidence use, explanation and valid limitations. For practical drawing tasks, use observable criteria rather than a prose-only generic answer. For sensitive Social Studies/community topics, accept evidence-based local examples without stereotyping communities.

## C. Broader screening observations
- Search also found repeated generic success-criteria wording in Creative Arts and Sports, Social Studies, Agriculture and Pre-Technical Studies. Some common criteria are appropriate as general learner behaviours, but subject-specific criteria should additionally describe the actual performance or product expected.
- Search matches can occur in lesson body text as well as question fields; every candidate must be inspected in context before classifying it as a defect.
- This pass is search-led and therefore cannot establish that unflagged files are free of generic questions, inaccurate answers, weak pedagogy or language issues.

## Next review sequence
1. Complete a full source-level review of the eight answer-template lessons, then correct them in a separate content PR.
2. Improve the twelve question-specific marking guides with explicit mark-by-mark criteria.
3. Audit all other non-Science lessons by learning area, starting with Social Studies, Pre-Technical Studies, Agriculture, Home Science, Creative Arts and Sports, languages, and technical pathways.
4. Maintain independent subject-specialist review and authorised administrator approval as separate gates.

## Safeguards
- Documentation-only screen; no lesson JSON or production data changed.
- All records remain `PENDING_REVIEW`.
- No curriculum content was approved or published.
- No formal KICD alignment is claimed.


## D. Twenty-two additional lessons with a boilerplate third practice item

A separate source inspection found a repeated third practice question in the form “Explain one important idea from [lesson title] and support it with a relevant example,” paired with a generated answer that simply repeats the lesson title and asks for an accurate explanation. In isolation this is not as serious as a generic assessment marking guide, and it does not invalidate the first two topic-specific practice questions. However, it is low-value practice: it does not specify the concept, evidence, task or expected response.

| Grade / learning area | Lesson ID | Recommended replacement focus |
|---|---|---|
| G7 Pre-Technical Studies | `g7-pre-technical-purpose-and-conventions-of-technical-drawing` | Identify and correct dimensioning/line-convention errors in a simple drawing. |
| G8 Creative Arts and Sports | `g8-creative-arts-and-sports-elements-of-a-verse` | Quote a specific verse detail and explain how it supports a theme. |
| G9 Creative Arts and Sports | `g9-creative-arts-and-sports-elements-of-a-play` | Explain how conflict, character action and resolution connect in a short scene. |
| G9 Social Studies | `g9-social-studies-community-poverty-reduction` | Propose one measurable community intervention and identify an indicator and limitation. |
| G8 Social Studies | `g8-social-studies-peaceful-conflict-resolution` | Apply a resolution sequence to a fictional low-risk disagreement and identify when adult support is required. |
| G9 Social Studies | `g9-social-studies-indigenous-knowledge-systems` | Apply consent, attribution and context to a fictional community-research scenario. |
| G8 Social Studies | `g8-social-studies-population-growth-and-migration` | Interpret a small population-change table and distinguish migration from natural increase. |
| G7 Social Studies | `g7-social-studies-understanding-early-civilisations` | Separate an archaeological observation from an inference using a supplied artefact description. |
| G8 Social Studies | `g8-social-studies-east-african-coastal-civilisation` | Explain one specific trade or cultural exchange using evidence from the lesson. |
| G7 Pre-Technical Studies | `g7-pre-technical-freehand-sketching-lines-and-shapes` | Sketch a named shape and annotate proportion, alignment and guide-line checks. |
| G9 Social Studies | `g9-social-studies-topographical-maps-human-activities` | Interpret contour spacing and a land-use symbol from a supplied map extract. |
| G7 Pre-Technical Studies | `g7-pre-technical-metallic-materials-properties-and-uses` | Select a material for a stated product and justify the choice using a property. |
| G7 Social Studies | `g7-social-studies-locating-african-places-with-coordinates` | Plot or interpret a coordinate pair on a supplied grid. |
| G7 Social Studies | `g7-social-studies-constitution-and-national-values-in-daily-life` | Match a fictional public-life scenario to a national value and justify the match. |
| G7 Islamic Religious Education | `g7-ire-ulumul-quran-revelation-guidance` | Distinguish a sourced account from personal reflection using an approved IRE source. |
| G7 English | `g7-english-summarising-informational-texts` | Produce a concise summary from a short supplied informational passage and justify one omitted detail. |
| G9 Christian Religious Education | `g9-cre-work-responsibility-christian-ethics` | Apply a stated CRE teaching about work to a realistic responsibility scenario. |
| G12 English | `g12-english-forum-interpretation-and-response-dossier` | Attribute a claim to its source and qualify the conclusion according to the evidence. |
| G11 French | `g11-french-interview-listening-and-spoken-account` | Retell a short interview detail using a sequence connector and an uncertainty marker. |
| G11 English | `g11-english-critical-listening-and-panel-response` | Distinguish a panel speaker's evidence from opinion and formulate a fair response. |
| G11 Arabic | `g11-arabic-extended-interview-reading-and-oral-retelling` | Retell a sourced detail while preserving attribution and uncertainty. |
| G8 Creative Arts and Sports | `g8-creative-arts-and-sports-three-dimensional-form-and-recycled-material-sculpture` | Evaluate the stability and safe material choice of a simple sculpture plan. |

These are practice-item quality improvements, not automatic content-rejection findings. Replace the generic item with a short task directly tied to the lesson's learning intention and retain language appropriate to the lesson.



## E. Vocabulary-definition template candidates

A repository search found **36 candidate lesson files** containing a phrase pattern such as “A key term for explaining [topic] accurately.” This is a screening count, not a count of confirmed defects: some search matches may be explanatory text rather than glossary entries, and each file needs contextual inspection.

Source-level spot checks confirmed placeholder-style glossary meanings in:
- G11 Agriculture — `g11-agriculture-crop-water-scheduling` (irrigation, root zone, soil texture, waterlogging).
- G12 Agriculture — `g12-agriculture-farm-enterprise-records` (gross income, variable cost, gross margin, ledger).
- G10 Media Technology — `g10-media-technology-audio-recording-levels` (microphone, gain, clipping, acoustics).

For example, defining “gross margin” only as “a key term for explaining using farm records…” does not teach the term. These definitions should be replaced with concise subject-accurate meanings and, where helpful, units or a short contextual example. Other files should not be changed solely because they match a search phrase; inspect the actual glossary field first.

## F. Follow-up source verification and revision tracking

A follow-up inspection of the ten remaining files listed in section D was completed against the repository source after the initial screen. **All ten already contained a topic-specific third practice question and expected answer**; they should not be classified as confirmed boilerplate defects. No changes were made to those ten files in this follow-up.

The ten verified files are:
- G7 Islamic Religious Education — `g7-ire-ulumul-quran-revelation-guidance`
- G7 English — `g7-english-summarising-informational-texts`
- G9 Christian Religious Education — `g9-cre-work-responsibility-christian-ethics`
- G12 English — `g12-english-forum-interpretation-and-response-dossier`
- G11 French — `g11-french-interview-listening-and-spoken-account`
- G11 English — `g11-english-critical-listening-and-panel-response`
- G11 Arabic — `g11-arabic-extended-interview-reading-and-oral-retelling`
- G8 Creative Arts and Sports — `g8-creative-arts-and-sports-elements-of-a-verse`
- G9 Creative Arts and Sports — `g9-creative-arts-and-sports-elements-of-a-play`
- G8 Creative Arts and Sports — `g8-creative-arts-and-sports-three-dimensional-form-and-recycled-material-sculpture`

The original search-led list in section D therefore contained false positives. The twelve section-D lessons with boilerplate practice prompts were revised in merged PR #65. The eight lessons in section A were revised in merged PR #64. Their source changes improve supplementary lesson quality but do not constitute independent subject-specialist approval.

Follow-up vocabulary checks also confirmed that phrase searches need field-level inspection. PR #64 replaced placeholder glossary definitions in the Home Science, Agriculture and Media Technology lessons listed in section A. Four further Science glossary/assessment revisions were merged in PR #66. Seven remaining Senior School Science assessment revisions were merged in PR #68.

This addendum does not certify KICD alignment or clear any lesson for publication. All affected authored lesson records remain `PENDING_REVIEW` until independently reviewed and approved through the authorised workflow.

## G. Additional Grade 4–6 assessment screen

A further source-level screen of nine Grade 4–6 files returned by the generic-answer search found that their third practice questions were already topic-specific. However, their second assessment questions still used the repeated prompt “Explain one important idea from the lesson and give an example showing how it is used,” with a generic expected answer. These nine second assessment items were replaced with concrete age-appropriate tasks in PR #69 (pending CI at the time of this addendum).

The affected lessons are:
- G5 Mathematics — `g5-mathematics-finding-fractions-of-quantities`
- G6 English — `g6-english-comparing-information-across-two-texts`
- G5 English — `g5-english-writing-clear-step-by-step-instructions`
- G4 Science and Technology — `g4-science-and-technology-sound-produced-by-vibrations`
- G4 Mathematics — `g4-mathematics-reading-and-recording-time-to-the-minute`
- G6 Mathematics — `g6-mathematics-finding-perimeter-and-area-of-rectangles`
- G6 Science and Technology — `g6-science-and-technology-nutrients-and-balanced-meals`
- G4 English — `g4-english-punctuating-statements-questions-and-exclamations`
- G5 Science and Technology — `g5-science-and-technology-building-a-simple-low-voltage-circuit`

This screen remains a targeted review of identified templates, not a full audit of every Grade 1–12 authored lesson. All content changes remain pending authorised academic review and approval.
