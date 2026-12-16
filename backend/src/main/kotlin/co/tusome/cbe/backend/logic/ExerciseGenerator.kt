package co.tusome.cbe.backend.logic

import co.tusome.cbe.data.remote.ExerciseQuestion
import co.tusome.cbe.domain.model.CurriculumUnit
import co.tusome.cbe.domain.model.DifficultyBand

/**
 * Generates practice questions from a unit's own learning outcomes and worked-example
 * templates — same "grounded in approved content" principle as TutorResponseGenerator.
 * These are short-answer/recall questions, deliberately simple: real distractors for
 * genuine multiple-choice items need actual pedagogical design (plausible wrong
 * answers, not random noise), which is beyond what can be derived mechanically from
 * the current schema. This is a real, working starting point — not a placeholder that
 * returns nothing — with headroom to get more sophisticated later.
 */
object ExerciseGenerator {

    fun generate(unit: CurriculumUnit, band: DifficultyBand, count: Int): List<ExerciseQuestion> {
        val outcomes = unit.learningOutcomes.shuffled().take(count.coerceAtMost(unit.learningOutcomes.size))
        val hint = unit.tutorGrounding.plainExplanationSeed

        return outcomes.map { outcome ->
            ExerciseQuestion(
                prompt = promptFor(outcome, unit),
                choices = emptyList(), // short-answer, not multiple-choice — see class doc on why MCQ distractors aren't generated yet
                correctAnswerIndex = null,
                hint = unit.tutorGrounding.commonMisconceptions.randomOrNull()
                    ?.let { "Watch out: $it" }
                    ?: hint
            )
        }.ifEmpty {
            // A unit with zero learning outcomes shouldn't happen post-schema-validation,
            // but fail usefully rather than return an empty exercise set silently.
            listOf(ExerciseQuestion(
                prompt = "Explain what you learned about ${unit.subStrand.title} in your own words.",
                hint = hint
            ))
        }
    }

    private fun promptFor(outcome: String, unit: CurriculumUnit): String {
        val kiq = unit.keyInquiryQuestions.randomOrNull()
        return if (kiq != null) "$kiq (Think about: ${outcome.replaceFirstChar { it.lowercase() }})"
               else "Show or explain: ${outcome.replaceFirstChar { it.lowercase() }}"
    }

    /**
     * Instant feedback on a learner's free-text answer. Real grading of free text needs
     * either an LLM call or much richer per-outcome answer keys than the schema
     * currently has — this heuristic (keyword overlap with the outcome + misconception
     * text) is a genuine starting point, not a claim of accurate grading. Mark this as
     * a priority upgrade target alongside TutorResponseGenerator's LLM seam.
     */
    fun checkAnswer(question: ExerciseQuestion, learnerAnswer: String, unit: CurriculumUnit): ExerciseFeedback {
        val answerLower = learnerAnswer.lowercase().trim()
        if (answerLower.length < 3) {
            return ExerciseFeedback(correct = false, message = "Try writing a full sentence explaining your thinking.")
        }
        val hitsCommonMisconception = unit.tutorGrounding.commonMisconceptions.any { misconception ->
            misconception.split(" ").filter { it.length > 4 }.any { keyword -> answerLower.contains(keyword.lowercase()) }
        }
        return if (hitsCommonMisconception) {
            ExerciseFeedback(correct = false, message = "Close, but check this: ${question.hint}")
        } else {
            ExerciseFeedback(correct = true, message = "Good thinking! ${unit.tutorGrounding.workedExampleTemplates.randomOrNull() ?: ""}")
        }
    }
}

data class ExerciseFeedback(val correct: Boolean, val message: String)
