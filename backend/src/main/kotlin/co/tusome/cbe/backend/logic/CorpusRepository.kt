package co.tusome.cbe.backend.logic

import co.tusome.cbe.domain.model.CurriculumUnit
import kotlinx.serialization.json.Json
import java.io.File

class CorpusRepository(
    private val corpusDir: File,
    private val publicationService: PublicationService = PublicationService()
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun loadAll(): List<CurriculumUnit> =
        corpusDir.listFiles { f -> f.extension == "json" && f.name != "index.json" }
            ?.mapNotNull { f ->
                runCatching {
                    val text = f.readText()
                    val unit = json.decodeFromString(CurriculumUnit.serializer(), text)
                    if (CurriculumVerifier.verifyUnit(text, unit) && publicationService.isPublished(unit.unitId, unit.contentHash)) {
                        unit
                    } else {
                        null
                    }
                }.getOrNull()
            } ?: emptyList()

    fun byUnitId(unitId: String): CurriculumUnit? = loadAll().find { it.unitId == unitId }

    fun forGradeAndSubject(grade: String, subject: String): List<CurriculumUnit> =
        loadAll().filter { it.grade == grade && it.learningArea == subject }

    fun forGrade(grade: String): List<CurriculumUnit> = loadAll().filter { it.grade == grade }
}
