# Senior School Science Content Review — 30 December 2026

## Scope and method

This review inspected the 24 source lesson JSON files in `curriculum-pipeline/authored-lessons/staging/` for Grades 10–12 across Biology, Chemistry, Physics and General Science. It examined UTF-8 text, lesson intentions, explanations, worked examples, practice questions, assessment prompts, expected answers, mark allocations and teacher notes.

This is an editorial and technical screening, not a substitute for independent qualified subject-specialist sign-off or verification against an authoritative KICD curriculum design.

## Important correction: export encoding false positive

The earlier review of a PowerShell-generated production export reported widespread mojibake (for example `â`, `Ã`, and `â`). That finding is **not confirmed in the authored source files**.

All 24 Grade 10–12 science source files were fetched directly from the GitHub repository and parsed as UTF-8 JSON. None contained the suspicious sequences `â`, `Ã`, `Â` or the Unicode replacement character `�`. Correct Unicode characters are present in the relevant source files, including chemical subscripts, reaction arrows, multiplication signs, en dashes and superscript units. The production staging verifier also accepted the canonical hashes for the imported payloads.

Conclusion: do not mass-rewrite lesson text based on the PowerShell export. The export path likely introduced a decoding/serialization problem. Re-export using raw response bytes (for example, `Invoke-WebRequest -OutFile`) and decode the saved file explicitly as UTF-8 before performing any further encoding diagnosis.

## Inventory

- 24 source lessons reviewed: 8 per grade (10, 11 and 12).
- 4 learning areas reviewed in each grade: Biology, Chemistry, Physics and General Science.
- Source-file JSON parsing: 24/24 successful.
- Source-file mojibake scan: 0/24 affected.
- No lesson was approved or published as part of this review.

## Findings requiring revision

The most significant pedagogical defect is the use of generic assessment templates where topic-specific questions and expected answers are required.

| Grade | Learning area | Lesson ID | Finding | Required action |
|---|---|---|---|---|
| 10 | Physics | `g10-physics-measuring-motion` | Practice and assessment prompts are generic and do not test distance, time, speed, graph gradients or interpretation of motion data. | Replace with numerical distance/time problems, distance–time graph interpretation, gradient/speed calculations, units and limitations. |
| 11 | Chemistry | `g11-chemistry-reaction-rates-collision-theory` | All practice and assessment items use generic model/evidence wording despite a worked example with gas-volume rate data. | Add interval-rate calculations, graph-gradient interpretation, collision theory explanations, catalyst/temperature/concentration comparisons and controls. |
| 11 | General Science | `g11-general-science-water-balance-catchment-runoff` | All practice and assessment items are generic; the worked example contains usable runoff percentage data. | Add catchment water-balance calculations, runoff fractions, infiltration comparisons, confounding variables and evidence-based land-cover conclusions. |
| 11 | Physics | `g11-physics-momentum-impulse-collisions` | All practice and assessment items are generic despite a signed momentum/impulse worked example. | Add signed momentum, change-in-momentum, impulse, average force and conservation-of-momentum collision calculations with direction conventions. |
| 12 | Biology | `g12-biology-enzyme-activity-temperature-data` | Practice questions are topic-specific, but both assessment prompts and expected answers are generic. | Assess enzyme structure/function, temperature-response curves, optimum interpretation, denaturation, controls (especially pH) and limitations of supplied data. |
| 12 | Biology | `g12-biology-inheritance-pedigree-probability` | Practice and assessment questions use generic templates and do not test the Aa × aa / Aa × Aa probability comparison in the worked example. | Add pedigree inference, genotype/phenotype distinction, Punnett-square probability, carrier interpretation and limitations of simplified inheritance models. |
| 12 | Chemistry | `g12-chemistry-acids-bases-neutralisation` | Practice and assessment items are generic and do not assess pH, neutralisation, reactants/products or balanced equations. | Add pH interpretation, acid/base identification, word and balanced symbol equations, neutralisation calculations where taught, indicators and laboratory safety. |
| 12 | Chemistry | `g12-chemistry-equilibrium-le-chatelier` | Practice and assessment items are generic and do not test the stated equilibrium model or shifts. | Add qualitative predictions for concentration, pressure and temperature changes; distinguish equilibrium position from rate; state model assumptions. |
| 12 | General Science | `g12-general-science-energy-audit-demand-efficiency` | Practice and assessment items are generic despite a detailed power/energy/cost worked example. | Add kW/kWh conversions, energy and cost calculations, demand profiles, percentage savings and evaluation of assumptions/measurement evidence. |
| 12 | Physics | `g12-physics-wave-superposition-interference` | Practice and assessment items are generic despite a worked path-difference example. | Add constructive/destructive interference conditions, path-difference-to-wavelength ratios, phase reasoning and interpretation of interference patterns. |

## Other observations

1. **Grade 11 Chemistry conservation lesson** (`g11-chemistry-particle-model-and-conservation-in-chemical-change`) is in Kiswahili and has topic-specific questions. Its assessment is very short (two recall items, 4 + 6 marks) and needs deeper application, balancing and particle-count reasoning before approval.
2. **Grade 11 Physics energy-transfer lesson** has correct core efficiency reasoning but limited depth. Add a multi-step energy/power example and an assessment that distinguishes power, energy and efficiency.
3. **Grade 12 environmental investigation lesson** is concise and coherent, but should add a data-based example and a question requiring students to distinguish correlation from causation.
4. **Grade 12 Biology enzyme lesson** has a sensible fictional rate dataset. Its current worked example identifies the highest recorded rate at 40 °C; wording should continue to state that this is the optimum only for the tested conditions.
5. **Grade 10 Chemistry balancing example** is correct: `2Mg + O₂ → 2MgO`; the Al₂O₃ assessment answer `4Al + 3O₂ → 2Al₂O₃` is also balanced.
6. **Grade 10 Biology osmosis example** calculates +12% and −12% correctly and appropriately distinguishes whole-tissue mass evidence from direct cell-level measurements.
7. **Grade 10 Physics resultant-force example** correctly obtains 8 N and 2 m/s² to the right, and appropriately distinguishes acceleration direction from current velocity direction.
8. **Grade 11 Biology respiration example** calculates 0.070 mL min⁻¹ correctly and appropriately warns that oxygen uptake is not a direct ATP measurement.
9. **Grade 12 Chemistry equilibrium example** uses a simplified gaseous equilibrium. The pressure-shift example should explicitly state the idealised equilibrium assumptions and distinguish the direction of shift from the rate of reaching equilibrium.

## Release recommendation

**Do not approve the 10 lessons listed in the revision table until their generic assessment items are replaced and independently checked.** The other 14 lessons are not automatically approved: they still require full subject-specialist review, grade/pathway verification, KICD source mapping where claimed, accessibility review and safety review.

All 366 production records must remain `PENDING_REVIEW` until their respective reviews are complete. This report makes no database changes and authorises no publication.
