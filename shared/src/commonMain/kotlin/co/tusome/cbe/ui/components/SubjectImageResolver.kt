package co.tusome.cbe.ui.components

data class SubjectVisualInfo(
    val title: String,
    val imageUrl: String,
    val category: String,
    val description: String = ""
)

object SubjectImageResolver {
    private val exactMap = mapOf(
        "Core Mathematics" to SubjectVisualInfo("Core Mathematics", "https://images.unsplash.com/photo-1635070041078-e363dbe005cb?auto=format&fit=crop&w=600&q=80", "Math", "Analytical reasoning and advanced mathematical concepts."),
        "Essential Mathematics" to SubjectVisualInfo("Essential Mathematics", "https://images.unsplash.com/photo-1596495577886-d920f1fb7238?auto=format&fit=crop&w=600&q=80", "Math", "Applied practical mathematics and calculations."),
        "Advanced Mathematics" to SubjectVisualInfo("Advanced Mathematics", "https://images.unsplash.com/photo-1509228468518-180dd4864904?auto=format&fit=crop&w=600&q=80", "Math", "Calculus, advanced algebra and mathematical modeling."),
        "Mathematics" to SubjectVisualInfo("Mathematics", "https://images.unsplash.com/photo-1509228468518-180dd4864904?auto=format&fit=crop&w=600&q=80", "Math", "Foundational calculations and problem solving."),

        "English" to SubjectVisualInfo("English", "https://images.unsplash.com/photo-1457369804613-52c61a468e7d?auto=format&fit=crop&w=600&q=80", "Languages", "Reading comprehension, literacy and grammar."),
        "Kiswahili" to SubjectVisualInfo("Kiswahili", "https://images.unsplash.com/photo-1524995997946-a1c2e315a42f?auto=format&fit=crop&w=600&q=80", "Languages", "Lugha ya Kiswahili, mawasiliano na fasihi."),
        "Literature in English" to SubjectVisualInfo("Literature in English", "https://images.unsplash.com/photo-1476275466078-4007374efbbe?auto=format&fit=crop&w=600&q=80", "Languages", "Global and African literary texts, poetry and drama."),
        "Fasihi ya Kiswahili" to SubjectVisualInfo("Fasihi ya Kiswahili", "https://images.unsplash.com/photo-1456513080510-7bf3a84b82f8?auto=format&fit=crop&w=600&q=80", "Languages", "Uchunguzi wa kazi za kifasihi, ushairi na tamthilia."),
        "Indigenous Languages" to SubjectVisualInfo("Indigenous Languages", "https://images.unsplash.com/photo-1544716278-ca5e3f4abd8c?auto=format&fit=crop&w=600&q=80", "Languages", "Cultural heritage and local heritage languages."),

        "Biology" to SubjectVisualInfo("Biology", "https://images.unsplash.com/photo-1530026405186-ed1f139313f8?auto=format&fit=crop&w=600&q=80", "Sciences", "Study of life, organisms, cellular structures and ecology."),
        "Chemistry" to SubjectVisualInfo("Chemistry", "https://images.unsplash.com/photo-1603126857599-f6e157fa2fe6?auto=format&fit=crop&w=600&q=80", "Sciences", "Matter, chemical bonding, reactions and laboratory experiments."),
        "Physics" to SubjectVisualInfo("Physics", "https://images.unsplash.com/photo-1636466497217-26a8cbeaf0aa?auto=format&fit=crop&w=600&q=80", "Sciences", "Mechanics, electricity, thermodynamics and physical laws."),
        "Integrated Science" to SubjectVisualInfo("Integrated Science", "https://images.unsplash.com/photo-1532094349884-543bc11b234d?auto=format&fit=crop&w=600&q=80", "Sciences", "Fundamental scientific principles and investigations."),
        "Agriculture" to SubjectVisualInfo("Agriculture", "https://images.unsplash.com/photo-1500937386664-56d1dfef3854?auto=format&fit=crop&w=600&q=80", "Sciences", "Crop production, livestock, soil science and agribusiness."),
        "Computer Studies" to SubjectVisualInfo("Computer Studies", "https://images.unsplash.com/photo-1555066931-4365d14bab8c?auto=format&fit=crop&w=600&q=80", "Tech", "Programming, algorithms, databases and computer systems."),
        "Information and Communication Technology" to SubjectVisualInfo("ICT", "https://images.unsplash.com/photo-1517694712202-14dd9538aa97?auto=format&fit=crop&w=600&q=80", "Tech", "Digital literacy and computing applications."),
        "Home Science" to SubjectVisualInfo("Home Science", "https://images.unsplash.com/photo-1556911220-e15b29be8c8f?auto=format&fit=crop&w=600&q=80", "Sciences", "Nutrition, food science and household resource management."),

        "History and Citizenship" to SubjectVisualInfo("History and Citizenship", "https://images.unsplash.com/photo-1461360370896-922624d12aa1?auto=format&fit=crop&w=600&q=80", "Humanities", "Kenyan history, global governance and civic responsibilities."),
        "Geography" to SubjectVisualInfo("Geography", "https://images.unsplash.com/photo-1526778548025-fa2f459cd5c1?auto=format&fit=crop&w=600&q=80", "Humanities", "Physical geography, meteorology and earth landscapes."),
        "Business Studies" to SubjectVisualInfo("Business Studies", "https://images.unsplash.com/photo-1454165804606-c3d57bc86b40?auto=format&fit=crop&w=600&q=80", "Business", "Economics, accounting, entrepreneurship and finance."),
        "Christian Religious Education (CRE)" to SubjectVisualInfo("CRE", "https://images.unsplash.com/photo-1507842217343-583bb7270b64?auto=format&fit=crop&w=600&q=80", "Religious", "Scriptural studies, Christian ethics and values."),
        "Islamic Religious Education (IRE)" to SubjectVisualInfo("IRE", "https://images.unsplash.com/photo-1584551246679-0daf3d275d0f?auto=format&fit=crop&w=600&q=80", "Religious", "Islamic jurisprudence and ethical teachings."),

        "Physical Education" to SubjectVisualInfo("Physical Education", "https://images.unsplash.com/photo-1517649763962-0c623066013b?auto=format&fit=crop&w=600&q=80", "Sports", "Athletics, fitness and sports science."),
        "Sports and Recreation" to SubjectVisualInfo("Sports and Recreation", "https://images.unsplash.com/photo-1461896836934-ffe607ba8211?auto=format&fit=crop&w=600&q=80", "Sports", "Physical recreation, coaching and wellness."),
        "Music and Dance" to SubjectVisualInfo("Music and Dance", "https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?auto=format&fit=crop&w=600&q=80", "Arts", "Musical theory, performance, instruments and dance."),
        "Fine Arts" to SubjectVisualInfo("Fine Arts", "https://images.unsplash.com/photo-1579783902614-a3fb3927b675?auto=format&fit=crop&w=600&q=80", "Arts", "Drawing, painting, sculpture and visual creativity."),
        "Community Service Learning (CSL)" to SubjectVisualInfo("CSL", "https://images.unsplash.com/photo-1582213782179-e0d53f98f2ca?auto=format&fit=crop&w=600&q=80", "Core", "Community engagement and civic project execution.")
    )

    fun resolve(subjectName: String): SubjectVisualInfo {
        val trimmed = subjectName.trim()
        exactMap[trimmed]?.let { return it }
        exactMap.entries.firstOrNull { trimmed.contains(it.key, ignoreCase = true) }?.let { return it.value }
        return SubjectVisualInfo(
            title = subjectName,
            imageUrl = "https://images.unsplash.com/photo-1503676260728-1c00da094a0b?auto=format&fit=crop&w=600&q=80",
            category = "General",
            description = "KICD approved learning area."
        )
    }
}
