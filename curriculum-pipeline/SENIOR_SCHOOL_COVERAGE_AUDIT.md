# Senior School Coverage Audit — Grades 10–12

**Audit date:** 28 December 2026  
**Baseline commit:** `1239a58a03103e89bf34edac6a9e0738ead98b5b`  
**Scope:** repository catalogue and authored-lesson mapping metadata only. This audit does not claim KICD strand, sub-strand, learning-outcome, sequence or assessment alignment.

## Executive summary

- Senior School catalogue: Grade 10: 41 listed entries; Grade 11: 41 listed entries; Grade 12: 41 listed entries.
- Authored lesson map: Grade 10: 41 mapped lessons; Grade 11: 42 mapped lessons; Grade 12: 42 mapped lessons; 37 distinct mapped subject names in each grade.
- Total mapped Senior School lessons: **125**.
- Every currently mapped subject has at least one mapped lesson in each grade. This is a presence check only; it is not evidence of sufficient breadth, progression or mastery.
- Most subjects have only one lesson per grade. Prioritise depth and progression before adding further one-off topic samples.

## Subject-by-grade lesson counts

| Subject | Grade 10 | Grade 11 | Grade 12 | Audit signal |
|---|---:|---:|---:|---|
| Agriculture | 1 | 1 | 1 | One lesson per grade — depth gap |
| Arabic | 1 | 1 | 1 | One lesson per grade — depth gap |
| Aviation | 1 | 2 | 2 | Uneven depth |
| Biology | 1 | 1 | 1 | One lesson per grade — depth gap |
| Building Construction | 2 | 1 | 2 | Uneven depth |
| Business Studies | 1 | 1 | 1 | One lesson per grade — depth gap |
| Chemistry | 1 | 1 | 1 | One lesson per grade — depth gap |
| Christian Religious Education | 1 | 1 | 1 | One lesson per grade — depth gap |
| Community Service Learning | 1 | 1 | 1 | One lesson per grade — depth gap |
| Computer Studies | 1 | 1 | 1 | One lesson per grade — depth gap |
| Core Mathematics | 1 | 1 | 1 | One lesson per grade — depth gap |
| Electricity | 2 | 2 | 1 | Uneven depth |
| English | 1 | 1 | 1 | One lesson per grade — depth gap |
| Essential Mathematics | 1 | 1 | 1 | One lesson per grade — depth gap |
| Fasihi ya Kiswahili | 1 | 1 | 1 | One lesson per grade — depth gap |
| Fine Arts | 1 | 1 | 1 | One lesson per grade — depth gap |
| French | 1 | 1 | 1 | One lesson per grade — depth gap |
| General Science | 1 | 1 | 1 | One lesson per grade — depth gap |
| Geography | 1 | 1 | 1 | One lesson per grade — depth gap |
| German | 1 | 1 | 1 | One lesson per grade — depth gap |
| Hindu Religious Education | 1 | 1 | 1 | One lesson per grade — depth gap |
| History and Citizenship | 1 | 1 | 1 | One lesson per grade — depth gap |
| Home Science | 1 | 1 | 1 | One lesson per grade — depth gap |
| Indigenous Languages | 1 | 1 | 1 | One lesson per grade — depth gap |
| Islamic Religious Education | 1 | 1 | 1 | One lesson per grade — depth gap |
| Kiswahili | 1 | 1 | 1 | One lesson per grade — depth gap |
| Literature in English | 1 | 1 | 1 | One lesson per grade — depth gap |
| Mandarin Chinese | 1 | 1 | 1 | One lesson per grade — depth gap |
| Marine and Fisheries Technology | 1 | 1 | 2 | Uneven depth |
| Media Technology | 2 | 1 | 1 | Uneven depth |
| Metalwork | 2 | 2 | 1 | Uneven depth |
| Music and Dance | 1 | 1 | 1 | One lesson per grade — depth gap |
| Physics | 1 | 1 | 1 | One lesson per grade — depth gap |
| Power Mechanics | 1 | 1 | 3 | Uneven depth |
| Sports and Recreation | 1 | 1 | 1 | One lesson per grade — depth gap |
| Theatre and Film | 1 | 1 | 1 | One lesson per grade — depth gap |
| Wood Technology | 1 | 3 | 1 | Uneven depth |

## Catalogue entries not mapped as authored lessons

| Catalogue entry | Current treatment | Next action / gate |
|---|---|---|
| Physical Education | Universal programme; not a pathway elective or one of the four compulsory core learning areas in the December 2025 addendum model. | Do not add it as an elective. If learner-facing programme resources are later authored, model them under universal-programme delivery, not the elective map. |
| ICT Skills | Transversal skill delivered across learning. | Keep distinct from the separately listed Information Communication Technology subject. |
| Information Communication Technology | Listed in the grade catalogue; pathway/eligibility confirmation is outstanding. | Metadata-only until exact grade-specific pathway eligibility and offering are confirmed. Do not silently classify it as STEM elective. |
| Sign Language | Social Sciences pathway elective; metadata-only pending specialist review. | Do not author lessons until language variety, target learner group, qualified teaching/assessment specialists, accessibility and assessment requirements are confirmed. It may be studied alongside Kiswahili and is not a Kiswahili replacement. |
| Kenya Sign Language | Possible core-language alternative; distinct from Sign Language pathway elective. | Metadata-only until exact learner eligibility, specialist provision and accessibility requirements are confirmed. Do not configure as a core substitute or Kiswahili replacement yet. |

## Core and pathway integrity checks

- Compulsory core remains English, Kiswahili, Community Service Learning, and exactly one Mathematics option.
- Core Mathematics is the STEM Mathematics option; Essential Mathematics is for Social Sciences and Arts and Sports Science. Learners must not be enrolled in both as compulsory core subjects.
- Current mapping contains both Mathematics options in each grade, with explicit `CORE_SELECTION_OPTION` roles.
- Pathway electives remain distinct from compulsory core and universal programmes. A catalogue listing does not prove that every school offers the subject or that every learner may select it.
- New supplementary lessons remain `PENDING_REVIEW`; CI validation is not administrator approval and must not publish pending lessons.

## Depth gaps and recommended next coverage wave

The following subjects currently have exactly one mapped lesson in each grade. This is the largest measurable depth gap in the map and should be addressed with distinct, grade-appropriate follow-on learning sequences rather than duplicate introductions:
- **Agriculture** — one mapped lesson in each of Grades 10, 11 and 12.
- **Arabic** — one mapped lesson in each of Grades 10, 11 and 12.
- **Biology** — one mapped lesson in each of Grades 10, 11 and 12.
- **Business Studies** — one mapped lesson in each of Grades 10, 11 and 12.
- **Chemistry** — one mapped lesson in each of Grades 10, 11 and 12.
- **Christian Religious Education** — one mapped lesson in each of Grades 10, 11 and 12.
- **Community Service Learning** — one mapped lesson in each of Grades 10, 11 and 12.
- **Computer Studies** — one mapped lesson in each of Grades 10, 11 and 12.
- **Core Mathematics** — one mapped lesson in each of Grades 10, 11 and 12.
- **English** — one mapped lesson in each of Grades 10, 11 and 12.
- **Essential Mathematics** — one mapped lesson in each of Grades 10, 11 and 12.
- **Fasihi ya Kiswahili** — one mapped lesson in each of Grades 10, 11 and 12.
- **Fine Arts** — one mapped lesson in each of Grades 10, 11 and 12.
- **French** — one mapped lesson in each of Grades 10, 11 and 12.
- **General Science** — one mapped lesson in each of Grades 10, 11 and 12.
- **Geography** — one mapped lesson in each of Grades 10, 11 and 12.
- **German** — one mapped lesson in each of Grades 10, 11 and 12.
- **Hindu Religious Education** — one mapped lesson in each of Grades 10, 11 and 12.
- **History and Citizenship** — one mapped lesson in each of Grades 10, 11 and 12.
- **Home Science** — one mapped lesson in each of Grades 10, 11 and 12.
- **Indigenous Languages** — one mapped lesson in each of Grades 10, 11 and 12.
- **Islamic Religious Education** — one mapped lesson in each of Grades 10, 11 and 12.
- **Kiswahili** — one mapped lesson in each of Grades 10, 11 and 12.
- **Literature in English** — one mapped lesson in each of Grades 10, 11 and 12.
- **Mandarin Chinese** — one mapped lesson in each of Grades 10, 11 and 12.
- **Music and Dance** — one mapped lesson in each of Grades 10, 11 and 12.
- **Physics** — one mapped lesson in each of Grades 10, 11 and 12.
- **Sports and Recreation** — one mapped lesson in each of Grades 10, 11 and 12.
- **Theatre and Film** — one mapped lesson in each of Grades 10, 11 and 12.

Priority order for the next authoring wave:
1. **Compulsory core depth:** English, Kiswahili and Community Service Learning; strengthen progression across Grades 10–12 without repeating current topics.
2. **STEM subject progression:** Biology, Chemistry, Physics, Agriculture and Computer Studies; ensure each grade builds on different skills and applications.
3. **Social Sciences depth:** Business Studies, History and Citizenship, Geography, Literature in English and language options; diversify analysis, communication and applied inquiry.
4. **Arts and Sports Science depth:** Theatre and Film, Fine Arts, Music and Dance, Sports and Recreation; add distinct practice, reflection, production and safe performance contexts.
5. **Technical pathway progression:** maintain the stronger existing technical coverage while checking grade-level progression across Electricity, Wood Technology, Power Mechanics, Aviation, Building Construction, Metalwork, Media Technology and Marine and Fisheries Technology.

## Non-duplication and publication controls

- Before authoring, compare proposed learning objectives, task types and assessment evidence against all existing lesson titles and full lesson bodies for the same subject and grade.
- A new lesson must introduce a distinct concept, skill, application or level of reasoning; a renamed version of an existing topic is not a coverage improvement.
- Keep all new material original Tusome supplementary content. Do not reproduce KICD designs, textbook passages, exercises, illustrations or other protected source material.
- Do not claim exact KICD curriculum alignment without an authorized, grade-specific design and verified evidence.
- Grade 8 IRE and Grades 8–9 Pre-Technical Studies remain outside this Senior School audit and remain metadata-only under their existing rights-holder authorization gates.
- All newly authored content must remain `PENDING_REVIEW`; only an administrator may approve the exact content hash. Publication must continue to exclude unapproved material.

## Audit limitations

- Counts are derived from the current `senior_school_content_map.json` and catalogue snapshot; they measure mapped lesson presence, not full curriculum coverage.
- The catalogue snapshot is metadata evidence only. It does not authorize downloading, parsing, storing, indexing or redistributing KICD curriculum designs or OER content.
- Subject pathway eligibility and school offering must be checked against the applicable grade-specific design and authorized school subject offering before learner enrolment.



## Post-Grade-12 update — 28 December 2026

This addendum supersedes the counts and depth-gap snapshot above. It was generated from the current `senior_school_content_map.json` at commit `de91640b6a1e056c19c96e33c6005d2bf29bbb51`, after PRs #40, #41 and #42 merged.

- Grade 10: **44** mapped lessons across 37 subjects.
- Grade 11: **45** mapped lessons across 37 subjects.
- Grade 12: **45** mapped lessons across 37 subjects.
- Total: **134** mapped Senior School lessons.
- English, Kiswahili and Community Service Learning now have two mapped lessons in each grade. Both Mathematics selection options remain present in every grade.

### Current technical-subject counts

| Subject | Grade 10 | Grade 11 | Grade 12 | Current depth signal |
|---|---:|---:|---:|---|
| Aviation | 1 | 2 | 2 | Grade 10 remains thinnest |
| Building Construction | 2 | 1 | 2 | Grade 11 remains thinnest |
| Electricity | 2 | 2 | 1 | Grade 12 remains thinnest |
| Marine and Fisheries Technology | 1 | 1 | 2 | Grades 10–11 remain thinnest |
| Media Technology | 2 | 1 | 1 | Grades 11–12 remain thinnest |
| Metalwork | 2 | 2 | 1 | Grade 12 remains thinnest |
| Power Mechanics | 1 | 1 | 3 | Grades 10–11 remain thinnest |
| Wood Technology | 1 | 3 | 1 | Grades 10 and 12 remain thinnest |

### Next technical coverage priorities

1. Address thin Grade 10 Aviation and Grade 11 Building Construction coverage with distinct skills, not another generic introduction.
2. Strengthen Grade 12 Electricity and Metalwork with applied analysis that does not require unsupervised live electrical or hot-work activity.
3. Expand Grade 11 Media Technology and Grade 10/12 Wood Technology using different production/design decisions from existing lessons.
4. Balance Grade 10–11 Power Mechanics and Grade 10–11 Marine and Fisheries Technology while avoiding duplication of Grade 12 transmission, aquaculture and resource-monitoring lessons.

The counts measure mapped lesson presence only. They do not establish full curriculum coverage, KICD alignment, school offering or learner eligibility. All future additions remain original supplementary content and `PENDING_REVIEW`; the existing rights gates for Sign Language, Kenya Sign Language, Information Communication Technology, Grade 8 IRE and Grades 8–9 Pre-Technical Studies remain unchanged.


## Technical coverage update — six additional lessons

**Update date:** 28 December 2026

The six new mapped lessons in this change take the Senior School authored-lesson map from 134 to **140**. If PR #44 merges, the updated counts will be:

| Subject | Grade 10 | Grade 11 | Grade 12 |
|---|---:|---:|---:|
| Aviation | 2 | 2 | 2 |
| Building Construction | 2 | 2 | 2 |
| Electricity | 2 | 2 | 2 |
| Media Technology | 2 | 2 | 1 |
| Metalwork | 2 | 2 | 2 |
| Wood Technology | 2 | 3 | 1 |

The additions address Grade 10 Aviation weather-observation interpretation, Grade 11 Building Construction load-path diagrams, Grade 12 Electricity diagnostic evidence from a de-energised training model, Grade 12 Metalwork production planning and defect prevention, Grade 11 Media Technology accessibility design, and Grade 10 Wood Technology cutting-layout planning. They are supplementary examples, not verified KICD sequence or learning-outcome mappings. All six remain `PENDING_REVIEW`; this audit update does not approve or publish them. Existing rights and safety restrictions remain in force.
