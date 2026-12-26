package co.tusome.cbe.domain.model

import kotlinx.serialization.Serializable

// TECHNICAL and GENERAL remain readable for compatibility with older saved profiles.
// New selections expose only the three KICD Senior School pathways.
enum class SeniorSchoolPathway { STEM, SOCIAL_SCIENCES, ARTS_AND_SPORTS_SCIENCE, TECHNICAL, GENERAL }

@Serializable
data class SeniorSchoolSubject(
    val id: String,
    val name: String,
    val category: String,
    val isCore: Boolean = false,
    val description: String = "",
    val hasContent: Boolean = true
)

object SeniorSchoolCurriculum {
    // KICD's 16 December 2025 Grade 10 addendum identifies four compulsory
    // learning areas. Mathematics is a mutually exclusive Core/Essential choice.
    val coreSubjects = listOf(
        SeniorSchoolSubject("core-eng", "English", "Core", true, "Compulsory core language and literacy studies."),
        SeniorSchoolSubject("core-kisw", "Kiswahili", "Core", true, "Compulsory core national language studies."),
        SeniorSchoolSubject("core-math-core", "Core Mathematics", "Core", true, "Compulsory Mathematics option for learners in the STEM pathway."),
        SeniorSchoolSubject("core-math-ess", "Essential Mathematics", "Core", true, "Compulsory applied Mathematics option for learners in non-STEM pathways."),
        SeniorSchoolSubject("core-csl", "Community Service Learning", "Core", true, "Compulsory civic responsibility, community engagement and practical project work.")
    )

    // These are provided across Senior School but are not part of the four
    // compulsory core learning areas or the three learner-selected electives.
    val universalProgrammes = listOf(
        "Physical Education",
        "ICT Skills",
        "Pastoral Programme of Instruction",
        "Personal or Group Study"
    )

    val electiveCatalogue = listOf(
        // Social Sciences — Languages & Literature
        SeniorSchoolSubject("elec-lit-eng", "Literature in English", "Languages", false, "Exploration of African and global literary texts, poetry and drama."),
        SeniorSchoolSubject("elec-ind-lang", "Indigenous Languages", "Languages", false, "Preservation and study of local heritage languages (optional).", hasContent = false),
        SeniorSchoolSubject("elec-fasihi", "Fasihi ya Kiswahili", "Languages", false, "Uchunguzi wa kazi za kifasihi, ushairi na tamthilia."),
        SeniorSchoolSubject("elec-sign", "Sign Language", "Languages", false, "Kenyan Sign Language communication and interpretation."),
        SeniorSchoolSubject("elec-arab", "Arabic", "Languages", false, "Arabic language and cultural studies."),
        SeniorSchoolSubject("elec-fren", "French", "Languages", false, "French language proficiency and francophone literature."),
        SeniorSchoolSubject("elec-germ", "German", "Languages", false, "German language and communication."),
        SeniorSchoolSubject("elec-mand", "Mandarin Chinese", "Languages", false, "Mandarin Chinese language studies."),

        // STEM — Pure and Applied Sciences
        SeniorSchoolSubject("elec-bio", "Biology", "Sciences", false, "Study of life, organisms, ecology and physiological systems."),
        SeniorSchoolSubject("elec-chem", "Chemistry", "Sciences", false, "Matter, chemical bonding, reactions and laboratory experimentation."),
        SeniorSchoolSubject("elec-phys", "Physics", "Sciences", false, "Mechanics, thermodynamics, electricity and modern physics."),
        SeniorSchoolSubject("elec-gen-sci", "General Science", "Sciences", false, "Integrated applied scientific principles."),
        SeniorSchoolSubject("elec-agri", "Agriculture", "Sciences", false, "Crop production, livestock rearing, agribusiness and agricultural technology."),
        SeniorSchoolSubject("elec-comp", "Computer Studies", "Sciences", false, "Programming, database management, algorithms and computer architecture."),
        SeniorSchoolSubject("elec-home-sci", "Home Science", "Sciences", false, "Nutrition, clothing, textile science and family resource management."),

        // Social Sciences — Humanities & Business
        SeniorSchoolSubject("elec-bus", "Business Studies", "Humanities", false, "Economics, accounting, entrepreneurship and financial literacy."),
        SeniorSchoolSubject("elec-hist", "History and Citizenship", "Humanities", false, "Kenyan history, global governance, African heritage and civic duties."),
        SeniorSchoolSubject("elec-geog", "Geography", "Humanities", false, "Physical geography, cartography, meteorology and human settlements."),
        SeniorSchoolSubject("elec-cre", "Christian Religious Education", "Humanities", false, "Christian ethics, scriptural studies and spiritual growth."),
        SeniorSchoolSubject("elec-ire", "Islamic Religious Education", "Humanities", false, "Islamic jurisprudence, Quranic studies and ethics."),
        SeniorSchoolSubject("elec-hre", "Hindu Religious Education", "Humanities", false, "Hindu philosophy, ethics and scriptures."),

        // Arts & Sports Science
        SeniorSchoolSubject("elec-sports", "Sports and Recreation", "Arts", false, "Athletic coaching, sports science and physical recreation."),
        SeniorSchoolSubject("elec-music", "Music and Dance", "Arts", false, "Musical theory, instrumentation, vocal training and dance performance."),
        SeniorSchoolSubject("elec-theatre", "Theatre and Film", "Arts", false, "Dramatic arts, stage production, screenwriting and film making."),
        SeniorSchoolSubject("elec-fine-art", "Fine Arts", "Arts", false, "Drawing, painting, sculpture and visual creative design."),

        // STEM — Technical Studies
        SeniorSchoolSubject("elec-aviation", "Aviation", "Technical", false, "Aeronautical principles, flight navigation and aviation maintenance."),
        SeniorSchoolSubject("elec-bldg", "Building Construction", "Technical", false, "Architectural drawing, masonry and structural construction."),
        SeniorSchoolSubject("elec-elec", "Electricity", "Technical", false, "Electrical circuits, wiring, power distribution and electronics."),
        SeniorSchoolSubject("elec-metal", "Metalwork", "Technical", false, "Welding, machining and metal fabrication."),
        SeniorSchoolSubject("elec-power", "Power Mechanics", "Technical", false, "Internal combustion engines, automotive repair and mechanics."),
        SeniorSchoolSubject("elec-wood", "Wood Technology", "Technical", false, "Carpentry, joinery and timber engineering."),
        SeniorSchoolSubject("elec-media", "Media Technology", "Technical", false, "Broadcasting, digital media production and journalism."),
        SeniorSchoolSubject("elec-marine", "Marine and Fisheries Technology", "Technical", false, "Aquaculture, marine navigation and fisheries management.")
    )

    fun coreSubjectsFor(pathway: SeniorSchoolPathway): List<SeniorSchoolSubject> {
        val mathematicsId = if (pathway == SeniorSchoolPathway.STEM) "core-math-core" else "core-math-ess"
        return coreSubjects.filter { !it.id.startsWith("core-math-") || it.id == mathematicsId }
    }

    fun allSubjects() = coreSubjects + electiveCatalogue

    // The full elective catalogue is returned so the documented cross-pathway
    // combination can be validated explicitly rather than hidden in the UI.
    fun subjectsFor(pathway: SeniorSchoolPathway) = coreSubjectsFor(pathway) + electiveCatalogue

    fun isElectiveInPathway(subject: SeniorSchoolSubject, pathway: SeniorSchoolPathway): Boolean =
        when (pathway) {
            SeniorSchoolPathway.STEM -> subject.category in listOf("Sciences", "Technical")
            SeniorSchoolPathway.SOCIAL_SCIENCES -> subject.category in listOf("Languages", "Humanities")
            SeniorSchoolPathway.ARTS_AND_SPORTS_SCIENCE -> subject.category == "Arts"
            else -> false
        }

    fun isSeniorSchool(grade: String) = grade.toIntOrNull()?.let { it in 10..12 } ?: false
}

@Serializable
data class LearnerPathwaySelection(
    val learnerProfileId: String,
    val pathway: SeniorSchoolPathway,
    val electiveSubjects: List<String>,
    val lockedAt: Long
)
