# Senior School Coverage Audit — Grades 10–12

**Audit date:** 28 December 2026  
**Source of counts:** `curriculum-pipeline/senior_school_content_map.json` at commit `53cd41f25546f6c1980753a52638d998e8d92c1a`.  
**Scope:** repository catalogue and authored-lesson mapping metadata only. This audit does not claim KICD strand, sub-strand, learning-outcome, sequence or assessment alignment.

## Executive summary

- Authored-lesson map: **140 mapped lessons** across 37 distinct subject names.
- Grade 10: **46** mapped lessons; Grade 11: **47**; Grade 12: **47**.
- Every mapped subject currently has at least one lesson in each grade. Presence is not evidence of sufficient breadth, progression, mastery or full curriculum coverage.
- Twenty-five subjects have exactly one mapped lesson in each grade. These remain the broadest measurable depth gaps.
- English, Kiswahili and Community Service Learning each have two mapped lessons per grade.
- Mathematics is represented by both mutually exclusive selection options in every grade: Core Mathematics and Essential Mathematics.
- Six technical lessons merged in PR #44, bringing Aviation, Building Construction, Electricity and Metalwork to two mapped lessons per grade. Media Technology remains thinner in Grade 12; Wood Technology remains thinner in Grades 10 and 12.

## Current subject-by-grade lesson counts

| Subject | Grade 10 | Grade 11 | Grade 12 | Audit signal |
|---|---:|---:|---:|---|
| Agriculture | 1 | 1 | 1 | Depth gap |
| Arabic | 1 | 1 | 1 | Depth gap |
| Aviation | 2 | 2 | 2 | Balanced presence; depth still requires review |
| Biology | 1 | 1 | 1 | Depth gap |
| Building Construction | 2 | 2 | 2 | Balanced presence; depth still requires review |
| Business Studies | 1 | 1 | 1 | Depth gap |
| Chemistry | 1 | 1 | 1 | Depth gap |
| Christian Religious Education | 1 | 1 | 1 | Depth gap |
| Community Service Learning | 2 | 2 | 2 | Balanced core presence |
| Computer Studies | 1 | 1 | 1 | Depth gap |
| Core Mathematics | 1 | 1 | 1 | Selection option; depth gap |
| Electricity | 2 | 2 | 2 | Balanced presence; depth still requires review |
| English | 2 | 2 | 2 | Balanced core presence |
| Essential Mathematics | 1 | 1 | 1 | Selection option; depth gap |
| Fasihi ya Kiswahili | 1 | 1 | 1 | Depth gap |
| Fine Arts | 1 | 1 | 1 | Depth gap |
| French | 1 | 1 | 1 | Depth gap |
| General Science | 1 | 1 | 1 | Depth gap |
| Geography | 1 | 1 | 1 | Depth gap |
| German | 1 | 1 | 1 | Depth gap |
| Hindu Religious Education | 1 | 1 | 1 | Depth gap |
| History and Citizenship | 1 | 1 | 1 | Depth gap |
| Home Science | 1 | 1 | 1 | Depth gap |
| Indigenous Languages | 1 | 1 | 1 | Depth gap |
| Islamic Religious Education | 1 | 1 | 1 | Depth gap |
| Kiswahili | 2 | 2 | 2 | Balanced core presence |
| Literature in English | 1 | 1 | 1 | Depth gap |
| Mandarin Chinese | 1 | 1 | 1 | Depth gap |
| Marine and Fisheries Technology | 1 | 1 | 2 | Grades 10–11 thinner |
| Media Technology | 2 | 2 | 1 | Grade 12 thinner |
| Metalwork | 2 | 2 | 2 | Balanced presence; depth still requires review |
| Music and Dance | 1 | 1 | 1 | Depth gap |
| Physics | 1 | 1 | 1 | Depth gap |
| Power Mechanics | 1 | 1 | 3 | Grades 10–11 thinner |
| Sports and Recreation | 1 | 1 | 1 | Depth gap |
| Theatre and Film | 1 | 1 | 1 | Depth gap |
| Wood Technology | 2 | 3 | 1 | Grade 12 thinner |

## Catalogue entries not mapped as authored lessons

| Catalogue entry | Current treatment | Required gate |
|---|---|---|
| Physical Education | Universal programme, not a pathway elective or one of the four compulsory core learning areas in the December 2025 addendum model. | If programme resources are authored, model them under universal-programme delivery, not the elective map. |
| ICT Skills | Transversal skill delivered across learning. | Keep distinct from the separately listed Information Communication Technology subject. |
| Information Communication Technology | Listed in the grade catalogue; pathway and eligibility confirmation is outstanding. | Metadata-only until exact grade-specific pathway eligibility and offering are confirmed. Do not silently classify it as a STEM elective. |
| Sign Language | Social Sciences pathway elective; metadata-only pending specialist review. | Do not author lessons until language variety, target learner group, qualified teaching and assessment specialists, accessibility and assessment requirements are confirmed. It may be studied alongside Kiswahili and is not a Kiswahili replacement. |
| Kenya Sign Language | Possible core-language alternative; distinct from the Sign Language pathway elective. | Metadata-only until exact learner eligibility, specialist provision and accessibility requirements are confirmed. Do not configure as a core substitute or Kiswahili replacement yet. |

## Core and pathway integrity

- Compulsory core remains English, Kiswahili, Community Service Learning, and exactly one Mathematics option.
- Core Mathematics is the STEM Mathematics option; Essential Mathematics is for Social Sciences and Arts and Sports Science. Learners must not be enrolled in both as compulsory core subjects.
- The map represents both Mathematics options in every grade using `CORE_SELECTION_OPTION`.
- Pathway electives remain distinct from compulsory core and universal programmes. A catalogue listing does not prove that every school offers the subject or that every learner may select it.
- Subject pathway eligibility and school offering must be checked against the applicable grade-specific design and authorized school subject offering before learner enrolment.

## Next coverage priorities

1. **Languages:** Arabic, French, German and Mandarin Chinese each have one mapped lesson per grade. Add genuinely different communication purposes, language functions and integrated listening, speaking, reading and writing tasks. Do not simply repeat greetings, routine or directions.
2. **Religious education:** Christian Religious Education, Hindu Religious Education and Islamic Religious Education each have one mapped lesson per grade. Add distinct age-appropriate inquiry, interpretation and ethical application, with respectful treatment of traditions and no assumption that one tradition represents another.
3. **STEM depth:** Biology, Chemistry, Physics, Agriculture and Computer Studies each have one mapped lesson per grade. Build differentiated grade-level investigations and applications without claiming an unverified KICD sequence.
4. **Social Sciences and arts:** Business Studies, Geography, History and Citizenship, Literature in English, Fine Arts, Music and Dance, Sports and Recreation and Theatre and Film each have one mapped lesson per grade. Expand analysis, production, reflection and evidence-based communication.
5. **Technical balancing:** strengthen Grade 12 Media Technology and Wood Technology, Grades 10–11 Marine and Fisheries Technology and Grades 10–11 Power Mechanics. Compare full lesson bodies before authoring to avoid overlap.

These are repository coverage priorities, not a verified ordering of KICD requirements. New lessons must be original Tusome supplementary material, subject to independent academic review and administrator approval.

## Non-duplication, rights and publication controls

- Compare proposed learning intentions, task types, worked examples and assessment evidence against existing lesson titles and full lesson bodies for the same subject and grade before authoring.
- A new lesson must introduce a distinct concept, skill, application or level of reasoning; a renamed version of an existing topic is not a coverage improvement.
- Do not reproduce KICD curriculum-design text, textbook passages, exercises, illustrations or other protected source material.
- Do not claim exact KICD curriculum alignment without an authorized, grade-specific design and verified evidence. The repository's source references do not grant permission to download, parse, cache, index, store or redistribute protected source documents.
- Grade 8 IRE and Grades 8–9 Pre-Technical Studies remain metadata-only pending written rights-holder authorization.
- All newly authored lessons must remain `PENDING_REVIEW`. Only an authorized administrator may approve the exact content hash. CI validation is not administrator approval, and publication must exclude unapproved material.
- Practical activities must remain age-appropriate and supervised. Electricity lessons must use low-voltage training models or supplied data, never unsupervised mains work. Metalwork and other workshop topics must not give unsafe machine-operation or hot-work instructions.

## Audit limitations

Counts are derived from the current `senior_school_content_map.json`; they measure mapped lesson presence only. They do not establish complete curriculum coverage, KICD alignment, learner mastery, school offering, pathway eligibility or administrator approval. All additions remain supplementary until independently reviewed. Existing rights and specialist gates for Sign Language, Kenya Sign Language, Information Communication Technology, Grade 8 IRE and Grades 8–9 Pre-Technical Studies remain unchanged.
