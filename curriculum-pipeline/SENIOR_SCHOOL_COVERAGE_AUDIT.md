# Senior School Coverage Audit — Grades 10–12

**Audit date:** 30 December 2026  
**Source of counts:** `curriculum-pipeline/senior_school_content_map.json` on the current `main` branch after PR #46 was merged.  
**Scope:** repository catalogue and authored-lesson mapping metadata only. This audit does not claim KICD strand, sub-strand, learning-outcome, sequence or assessment alignment.

## Executive summary

- Current authored-lesson map: **195 mapped lessons** across **37 distinct subject names**.
- Grade 10: **63** mapped lessons; Grade 11: **66**; Grade 12: **66**.
- 13 subjects have exactly one mapped lesson in every grade. These remain the clearest repository depth gaps by lesson count alone.
- 21 subjects have fewer than two mapped lessons in at least one grade. Counts indicate repository presence only, not sufficiency or quality.
- Mathematics remains a mutually exclusive selection: Core Mathematics or Essential Mathematics, never both as compulsory core subjects.

## Current subject-by-grade lesson counts

| Subject | Grade 10 | Grade 11 | Grade 12 | Audit signal |
|---|---:|---:|---:|---|
| Agriculture | 1 | 1 | 1 | Depth gap |
| Arabic | 2 | 3 | 3 | At least two mapped lessons per grade; depth still requires review |
| Aviation | 2 | 2 | 2 | At least two mapped lessons per grade; depth still requires review |
| Biology | 2 | 2 | 2 | At least two mapped lessons per grade; depth still requires review |
| Building Construction | 2 | 2 | 2 | At least two mapped lessons per grade; depth still requires review |
| Business Studies | 1 | 1 | 1 | Depth gap |
| Chemistry | 2 | 2 | 2 | At least two mapped lessons per grade; depth still requires review |
| Christian Religious Education | 2 | 1 | 1 | Depth gap |
| Community Service Learning | 2 | 2 | 2 | At least two mapped lessons per grade; depth still requires review |
| Computer Studies | 2 | 2 | 2 | At least two mapped lessons per grade; depth still requires review |
| Core Mathematics | 1 | 1 | 1 | Mutually exclusive core option; depth gap |
| Electricity | 2 | 2 | 2 | At least two mapped lessons per grade; depth still requires review |
| English | 3 | 4 | 4 | At least two mapped lessons per grade; depth still requires review |
| Essential Mathematics | 1 | 1 | 1 | Mutually exclusive core option; depth gap |
| Fasihi ya Kiswahili | 1 | 1 | 1 | Depth gap |
| Fine Arts | 1 | 1 | 1 | Depth gap |
| French | 2 | 3 | 3 | At least two mapped lessons per grade; depth still requires review |
| General Science | 2 | 2 | 2 | At least two mapped lessons per grade; depth still requires review |
| Geography | 1 | 1 | 1 | Depth gap |
| German | 2 | 3 | 3 | At least two mapped lessons per grade; depth still requires review |
| Hindu Religious Education | 2 | 1 | 1 | Depth gap |
| History and Citizenship | 1 | 1 | 1 | Depth gap |
| Home Science | 1 | 1 | 1 | Depth gap |
| Indigenous Languages | 2 | 1 | 1 | Depth gap |
| Islamic Religious Education | 2 | 1 | 1 | Depth gap |
| Kiswahili | 3 | 4 | 4 | At least two mapped lessons per grade; depth still requires review |
| Literature in English | 1 | 1 | 1 | Depth gap |
| Mandarin Chinese | 2 | 3 | 3 | At least two mapped lessons per grade; depth still requires review |
| Marine and Fisheries Technology | 2 | 2 | 2 | At least two mapped lessons per grade; depth still requires review |
| Media Technology | 2 | 2 | 2 | At least two mapped lessons per grade; depth still requires review |
| Metalwork | 2 | 2 | 2 | At least two mapped lessons per grade; depth still requires review |
| Music and Dance | 1 | 1 | 1 | Depth gap |
| Physics | 2 | 2 | 2 | At least two mapped lessons per grade; depth still requires review |
| Power Mechanics | 2 | 2 | 3 | At least two mapped lessons per grade; depth still requires review |
| Sports and Recreation | 1 | 1 | 1 | Depth gap |
| Theatre and Film | 1 | 1 | 1 | Depth gap |
| Wood Technology | 2 | 3 | 2 | At least two mapped lessons per grade; depth still requires review |

## Technical-subject depth wave — 29 December 2026

Nine original supplementary lessons have been added to address low-count technical-subject areas identified in the preceding audit:

| Grade | Subject | New lesson focus |
|---|---|---|
| 10 | Computer Studies | Spreadsheet modelling with formulas and references |
| 11 | Computer Studies | Relational database design and normalised records |
| 12 | Computer Studies | Data validation, verification and relational integrity |
| 12 | Media Technology | Audio-visual production workflow and technical quality assurance |
| 12 | Wood Technology | Product service life, maintenance planning and material stewardship |
| 10 | Marine and Fisheries Technology | Aquatic food webs, trophic levels and ecosystem balance |
| 11 | Marine and Fisheries Technology | Fisheries catch records and sustainable effort indicators |
| 10 | Power Mechanics | Friction, lubrication and mechanical wear |
| 11 | Power Mechanics | Belt and chain drives: speed ratio and selection |

These additions increased the map from 174 to 183 lessons. They are deliberately distinct from the existing lesson topics inspected in each affected grade. The new lessons use fictional data, diagrams and case studies. They do not authorize unsupervised workshop, machinery, chemical or field activities.

## Grade 10 science depth wave — 29 December 2026

Four additional original supplementary lessons have been added to Grade 10, each addressing a distinct concept beyond the existing Grade 10 lesson in that subject:

| Subject | New lesson focus |
|---|---|
| Biology | Selectively permeable membranes, diffusion and osmosis; interpreting percentage mass change |
| Chemistry | Conservation of mass, atom counts and balancing equations using coefficients rather than changing formula subscripts |
| Physics | Resultant force, Newton's laws and one-dimensional acceleration calculations |
| General Science | Material life cycles, resource efficiency, reuse and the waste hierarchy |

The map now contains **187 lessons**: Grade 10 = **63**, Grade 11 = **62**, Grade 12 = **62**. The four new lessons are original Tusome supplements with fictional or supplied data and explicit limitations. They remain `PENDING_REVIEW` and do not claim verified KICD strand, sub-strand or learning-outcome alignment.

## Grades 11–12 science depth wave — 29 December 2026

Eight original supplementary lessons have been added, one per subject in each of Grades 11 and 12. Grade 11 focuses on cellular respiration, reaction rates, momentum/impulse and catchment water balance. Grade 12 focuses on inheritance probability, dynamic equilibrium, wave interference and energy-audit analysis. Each lesson includes worked examples, guided and independent practice, assessment prompts with marking guidance, and explicit limitations. The map now contains **195 lessons**: Grade 10 = **63**, Grade 11 = **66**, Grade 12 = **66**. All eight remain `PENDING_REVIEW`; no KICD strand or learning-outcome alignment is claimed.

## Technical lesson-body quality review — 30 December 2026

A full-body spot audit of Grade 12 technical lessons found that mapped lesson counts alone concealed a second class of gaps: generic vocabulary definitions, broad assessment prompts and activities that did not require subject-specific reasoning. This is a quality finding, not a claim about KICD alignment.

Three Grade 12 lessons have been substantively strengthened in the technical-quality remediation branch:

| Subject | Revised lesson | Added depth |
|---|---|---|
| Media Technology | Digital editing workflow, consent, attribution and licence checks | Reversible project workflow; asset-log decisions; licence/consent distinctions; accessibility/export checks; scenario-based marking guidance |
| Wood Technology | Production planning, cutting-list yield and dimensional quality control | Cutting-list logic; material-area and cost calculations; tolerance classification; non-conformance records; safe inspection planning |
| Power Mechanics | Condition monitoring and preventive-maintenance planning | Symptom-versus-cause reasoning; service-interval calculations; risk-based escalation; competence and isolation boundaries |

All three retain `PENDING_REVIEW`; their canonical hashes were recalculated using the repository validator's canonical JSON rules. The content remains original supplementary material and does not claim verified KICD outcome alignment.

The same spot audit identified further Grade 12 lesson-body weaknesses that should be addressed before adding more lesson counts:

- **Aviation — Human factors:** generic vocabulary definitions and broad practice prompts need replacement with specific workload, fatigue, communication and checklist scenarios.
- **Building Construction — Site quality checks:** generic vocabulary and broad assessment need dimension/specification evidence, inspection records and non-conformance decisions.
- **Electricity — Energy audit:** generic vocabulary and generic guided work need explicit kWh, demand, tariff and evidence-based efficiency calculations, with no electrical repair activity.
- **Electricity — Diagnostic evidence:** generic vocabulary and weakly differentiated assessment need clear distinctions among observation, test record, inference and confirmed fault, using de-energised training-model data only.
- **Metalwork — Product quality inspection and production planning:** generic terminology and broad prompts need tolerance/measurement uncertainty, inspection sampling, traceable non-conformance and process-control scenarios. No machine settings or unsupervised hot-work instructions should be added.

These are concrete content-quality remediation targets based on repository lesson bodies. They do not establish that these subjects are more important than other subjects in the official curriculum. The next technical pass should remediate these identified lessons and inspect the remaining Grade 10–12 technical lesson bodies for the same generic-template pattern before authoring additional lessons.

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

1. **One-lesson-per-grade subjects:** Agriculture, Business Studies, Core Mathematics, Essential Mathematics, Fasihi ya Kiswahili, Fine Arts, Geography, History and Citizenship, Home Science, Literature in English, Music and Dance, Sports and Recreation, Theatre and Film. Biology, Chemistry, General Science and Physics now have two mapped lessons in each of Grades 10–12; lesson counts do not establish depth or quality. Compare full lesson bodies before authoring; prioritize genuinely distinct learning intentions, contexts and assessment evidence rather than adding superficial variants.
2. **Remaining technical depth:** Computer Studies, Media Technology, Wood Technology, Marine and Fisheries Technology, and Power Mechanics have at least two mapped lessons per grade. The Grade 12 Media Technology, Wood Technology and Power Mechanics quality gaps above have been remediated in the current branch; independent specialist review is still required. Continue with the explicitly listed Aviation, Building Construction, Electricity and Metalwork lesson-body weaknesses.
3. **Other technical subjects:** inspect all remaining Grade 10–12 lesson bodies for generic-template content and compare learning intentions, examples and assessment evidence before adding more lessons. Existing counts alone do not establish completeness.
4. **Specialist language and religious education:** maintain independent qualified review gates. CRE, HRE and IRE remain distinct subjects. Arabic, French, German and Mandarin require qualified language review before approval/publication.

These are repository coverage priorities, not a verified ordering of KICD requirements. New lessons must be original Tusome supplementary material, subject to independent academic review and administrator approval.

## Non-duplication, rights and publication controls

- Compare proposed learning intentions, task types, worked examples and assessment evidence against existing lesson titles and full lesson bodies for the same subject and grade before authoring.
- A new lesson must introduce a distinct concept, skill, application or level of reasoning; a renamed version of an existing topic is not a coverage improvement.
- Do not reproduce KICD curriculum-design text, textbook passages, exercises, illustrations or other protected source material.
- Do not claim exact KICD curriculum alignment without an authorized, grade-specific design and verified evidence. Repository source references do not grant permission to download, parse, cache, index, store or redistribute protected source documents.
- Grade 8 IRE and Grades 8–9 Pre-Technical Studies remain metadata-only pending written rights-holder authorization.
- All newly authored lessons must remain `PENDING_REVIEW`. Only an authorized administrator may approve the exact content hash. CI validation is not administrator approval, and publication must exclude unapproved material.
- Practical activities must remain age-appropriate and supervised. Electricity lessons must use low-voltage training models or supplied data, never unsupervised mains work. Metalwork and other workshop topics must not give unsafe machine-operation or hot-work instructions.

## Audit limitations

Counts are derived from the current `senior_school_content_map.json`; they measure mapped lesson presence only. They do not establish complete curriculum coverage, KICD alignment, learner mastery, school offering, pathway eligibility or administrator approval. All additions remain supplementary until independently reviewed. Existing rights and specialist gates for Sign Language, Kenya Sign Language, Information Communication Technology, Grade 8 IRE and Grades 8–9 Pre-Technical Studies remain unchanged.

The Grade 11 Biology cellular-respiration lesson is explicitly classified as a STEM pathway elective in the Senior School content map. The staging validator requires a matching classification entry for every Grade 10–12 staged lesson.
