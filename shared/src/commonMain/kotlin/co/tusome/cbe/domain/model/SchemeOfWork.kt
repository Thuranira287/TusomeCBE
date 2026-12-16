package co.tusome.cbe.domain.model

/**
 * Column layout confirmed against multiple current (2026) Kenyan CBC/CBE scheme-of-work
 * references (SchoolsNetKenya, CBC Edu Kenya, Remedial Corner): Week, Lesson, Strand,
 * Sub-strand, Specific Learning Outcomes, Key Inquiry Question(s), Learning Experiences,
 * Learning Resources, Assessment Methods, Reflection. `reflection` is intentionally
 * always blank at generation time — it's filled in by the teacher AFTER teaching each
 * lesson, and several of those same sources call out "leaving Reflection blank
 * permanently" as exactly the mistake that separates a real scheme from a
 * copy-pasted one. Never pre-fill it with placeholder text.
 */
data class SchemeOfWorkEntry(
    val week: Int,
    val lessonInWeek: Int,
    val overallLessonNumber: Int,
    val strand: String,
    val subStrand: String,
    /** Subset of the sub-strand's learning outcomes assigned to THIS lesson, not the whole sub-strand's list. */
    val specificLearningOutcomes: List<String>,
    val keyInquiryQuestion: String,
    /** Must read as a learner action ("Learners measure...") not a teacher action ("Teacher explains...") — see generator doc comment. */
    val learningExperience: String,
    val learningResources: String,
    val assessmentMethods: String,
    val reflection: String = ""
)

data class SchemeOfWork(
    val grade: String,
    val subject: String,
    val term: String,
    val weeksRequested: Int,
    val lessonsPerWeek: Int,
    val entries: List<SchemeOfWorkEntry>,
    /**
     * Non-empty when the sub-strands' combined suggested_lessons doesn't fit the
     * requested weeks × lessonsPerWeek — either too many lessons needed (common for
     * candidate classes like Grade 6/9 losing weeks to national assessment prep — see
     * PRE_PUBLISH_CHECKLIST's real-world term-length research) or too few (spare
     * capacity for revision/consolidation). Surface this to the teacher rather than
     * silently truncating or padding.
     */
    val capacityWarning: String? = null,
    val sourceUnitIds: List<String> = emptyList()
)
