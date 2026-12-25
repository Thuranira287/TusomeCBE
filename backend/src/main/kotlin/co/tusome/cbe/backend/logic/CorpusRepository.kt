package co.tusome.cbe.backend.logic

import co.tusome.cbe.domain.model.CurriculumUnit
import java.io.File

class CorpusRepository(
    @Suppress("unused") private val corpusDir: File,
    private val publicationService: PublicationService = PublicationService()
) {
    fun loadAll(): List<CurriculumUnit> = publicationService.loadPublishedUnits()

    fun byUnitId(unitId: String): CurriculumUnit? =
        loadAll().firstOrNull { it.unitId == unitId }

    fun forGrade(grade: String): List<CurriculumUnit> =
        loadAll().filter { it.grade == grade }

    fun forGradeAndSubject(grade: String, subject: String): List<CurriculumUnit> =
        loadAll().filter { it.grade == grade && it.learningArea.equals(subject, ignoreCase = true) }
}
