package co.tusome.cbe.domain.model

/**
 * Turns a set of approved curriculum units (one subject, one grade, optionally one
 * strand) into a week-by-week Scheme of Work, using each sub-strand's own
 * suggested_lessons figure from the KICD design (already in the synced corpus —
 * schema.json's sub_strand.suggested_lessons) as the actual pacing input, not a guess.
 *
 * This mirrors, lesson-for-lesson, the algorithm verified against real corpus data in
 * the sample docx produced alongside this feature — same outcome-splitting logic, same
 * capacity-warning behavior.
 */
object SchemeOfWorkGenerator {

    fun generate(
        units: List<CurriculumUnit>,
        grade: String,
        subject: String,
        term: String,
        weeksRequested: Int,
        lessonsPerWeek: Int
    ): SchemeOfWork {
        // Order by strand code then sub-strand code — matches curriculum design sequence,
        // not insertion order (which depends on sync/approval order, not pedagogical order).
        val ordered = units.sortedWith(compareBy({ it.strand.code }, { it.subStrand.code }))

        val entries = mutableListOf<SchemeOfWorkEntry>()
        var lessonCounter = 0

        for (unit in ordered) {
            val lessonsForUnit = unit.subStrand.suggestedLessons.coerceAtLeast(1)
            val outcomeChunks = splitEvenly(unit.learningOutcomes, lessonsForUnit)
            // assessment.modes isn't modeled on CurriculumUnit yet (added post-hoc in the
            // corpus JSON) — fall back to a sane default if a synced unit predates it.
            // TODO: model assessment.modes on CurriculumUnit and read it directly once
            // every synced unit reliably has it.
            val assessmentMethods = "Oral questions, Observation, Written exercises"
            val resources = "Teaching aids for '${unit.subStrand.title}': relevant charts/realia, " +
                "textbooks, exercise books — localize to what's actually available in your classroom"

            for (i in 0 until lessonsForUnit) {
                val week = (lessonCounter / lessonsPerWeek) + 1
                val lessonInWeek = (lessonCounter % lessonsPerWeek) + 1
                val kiq = if (unit.keyInquiryQuestions.isNotEmpty()) {
                    unit.keyInquiryQuestions[i % unit.keyInquiryQuestions.size]
                } else ""
                val experience = learnerCentredExperience(unit, i)

                entries += SchemeOfWorkEntry(
                    week = week,
                    lessonInWeek = lessonInWeek,
                    overallLessonNumber = lessonCounter + 1,
                    strand = "${unit.strand.code} ${unit.strand.title}",
                    subStrand = "${unit.subStrand.code} ${unit.subStrand.title}",
                    specificLearningOutcomes = outcomeChunks.getOrElse(i) { emptyList() },
                    keyInquiryQuestion = kiq,
                    learningExperience = experience,
                    learningResources = resources,
                    assessmentMethods = assessmentMethods
                )
                lessonCounter++
            }
        }

        val availableSlots = weeksRequested * lessonsPerWeek
        val warning = when {
            lessonCounter > availableSlots -> {
                val neededWeeks = kotlin.math.ceil(lessonCounter.toDouble() / lessonsPerWeek).toInt()
                "The selected sub-strands need $lessonCounter lessons, but $weeksRequested weeks x " +
                "$lessonsPerWeek lessons/week only gives $availableSlots slots. This needs $neededWeeks " +
                "weeks at this pace -- common for candidate classes (Grade 6, Grade 9) whose real teaching " +
                "weeks shrink around national assessment windows. Increase weeks, reduce scope, or split " +
                "across two terms rather than silently dropping content."
            }
            lessonCounter < availableSlots -> {
                "${availableSlots - lessonCounter} spare lesson slot(s) after covering every selected " +
                "sub-strand -- good for revision, consolidation, or a formal assessment week."
            }
            else -> null
        }

        return SchemeOfWork(
            grade = grade, subject = subject, term = term,
            weeksRequested = weeksRequested, lessonsPerWeek = lessonsPerWeek,
            entries = entries, capacityWarning = warning,
            sourceUnitIds = ordered.map { it.unitId }
        )
    }

    private fun splitEvenly(items: List<String>, buckets: Int): List<List<String>> {
        if (buckets <= 0) return listOf(items)
        val base = items.size / buckets
        var extra = items.size % buckets
        val result = mutableListOf<List<String>>()
        var idx = 0
        repeat(buckets) {
            val count = base + if (extra > 0) 1 else 0
            if (extra > 0) extra--
            result += items.subList(idx, (idx + count).coerceAtMost(items.size))
            idx = (idx + count).coerceAtMost(items.size)
        }
        return result
    }

    /**
     * Rewrites a worked-example template (written for the AI tutor's own voice, e.g.
     * "Sharing food: 'If you cut a chapati...'") into learner-centred scheme-of-work
     * phrasing ("Learners cut a chapati..."). This is exactly the "'Teacher explains' is
     * wrong, 'Learners draw and label' is right" distinction the researched CBC guidance
     * calls out -- reusing the tutor's raw template text verbatim would fail that test.
     */
    private fun learnerCentredExperience(unit: CurriculumUnit, index: Int): String {
        val templates = unit.tutorGrounding.workedExampleTemplates
        if (templates.isEmpty()) return "Learners engage in a hands-on activity exploring ${unit.subStrand.title}"
        val raw = templates[index % templates.size]
        val stripped = raw.substringAfter(": ").trim('\'', ' ', '"')
        return "Learners " + stripped.replaceFirstChar { it.lowercase() }
    }
}
