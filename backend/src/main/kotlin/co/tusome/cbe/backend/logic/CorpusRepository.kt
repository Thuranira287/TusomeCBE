package co.tusome.cbe.backend.logic

import co.tusome.cbe.domain.model.CurriculumUnit
import kotlinx.serialization.json.Json
import java.io.File

class CorpusRepository(private val corpusDir: File) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun loadAll(): List<CurriculumUnit> =
        corpusDir.listFiles { f -> f.extension == "json" && f.name != "index.json" }
            ?.mapNotNull { f ->
                runCatching { json.decodeFromString(CurriculumUnit.serializer(), f.readText()) }.getOrNull()
            } ?: emptyList()

    fun byUnitId(unitId: String): CurriculumUnit? = loadAll().find { it.unitId == unitId }

    fun forGradeAndSubject(grade: String, subject: String): List<CurriculumUnit> =
        loadAll().filter { it.grade == grade && it.learningArea == subject }

    fun forGrade(grade: String): List<CurriculumUnit> = loadAll().filter { it.grade == grade }
}
