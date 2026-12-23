package co.tusome.cbe.backend.logic

import co.tusome.cbe.backend.storage.Store
import co.tusome.cbe.domain.model.BadgeCatalog
import co.tusome.cbe.domain.model.PointRules
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.ZoneId

@Serializable
data class GamificationRecord(
    val learnerProfileId: String,
    val totalPoints: Int = 0,
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val lastActivityDate: String = "",
    val earnedBadgeIds: List<String> = emptyList()
)

/**
 * Closes the gap flagged earlier: "nothing server-side ever awards points." Every
 * point value comes from PointRules (Gamification.kt) — the same constants the client
 * domain model already declared but nothing was reading. Streak logic is calendar-day
 * based, matching LearnerGamificationState's own doc comment about what a streak
 * should track.
 */
class GamificationEngine(private val store: Store<GamificationRecord>) {

    fun recordActivity(learnerProfileId: String, activityType: String, correct: Boolean): GamificationRecord {
        val existing = store.get(learnerProfileId) ?: GamificationRecord(learnerProfileId)
        val today = LocalDate.now(ZoneId.of("Africa/Nairobi")).toString()

        val points = when (activityType) {
            "exercise" -> if (correct) PointRules.EXERCISE_CORRECT else PointRules.EXERCISE_ATTEMPTED
            "exam_completed" -> PointRules.CHALLENGE_EXAM_COMPLETED
            "discussion_post_approved" -> PointRules.DISCUSSION_POST_APPROVED
            else -> 0
        }

        val (newStreak, longestStreak, streakBonus) = updateStreak(existing, today)

        val updated = existing.copy(
            totalPoints = existing.totalPoints + points + streakBonus,
            currentStreakDays = newStreak,
            longestStreakDays = longestStreak,
            lastActivityDate = today
        )
        val withBadges = updated.copy(earnedBadgeIds = computeBadges(updated))
        store.put(learnerProfileId, withBadges)
        return withBadges
    }

    fun get(learnerProfileId: String): GamificationRecord =
        store.get(learnerProfileId) ?: GamificationRecord(learnerProfileId)

    private fun updateStreak(existing: GamificationRecord, today: String): Triple<Int, Int, Int> {
        if (existing.lastActivityDate == today) return Triple(existing.currentStreakDays, existing.longestStreakDays, 0)
        val yesterday = LocalDate.now(ZoneOffset.UTC).minusDays(1).toString()
        val newStreak = if (existing.lastActivityDate == yesterday) existing.currentStreakDays + 1 else 1
        val longest = maxOf(existing.longestStreakDays, newStreak)
        return Triple(newStreak, longest, PointRules.DAILY_STREAK_BONUS)
    }

    private fun computeBadges(record: GamificationRecord): List<String> {
        val earned = mutableSetOf<String>()
        earned.addAll(record.earnedBadgeIds)
        if (record.totalPoints > 0) earned.add("first_exercise")
        if (record.currentStreakDays >= 7) earned.add("streak_7")
        if (record.currentStreakDays >= 30) earned.add("streak_30")
        // "exam_exceeding" and "helpful_peer" need exam-result / discussion-count
        // context this engine doesn't have alone — award those from the exam/discussion
        // route handlers directly, not inferred here from points.
        return earned.filter { id -> BadgeCatalog.definitions.any { it.badgeId == id } }
    }
}
