package co.tusome.cbe.domain.model

import kotlinx.serialization.Serializable

/**
 * Point values, badge thresholds, and streak rules below are placeholders, not tuned
 * game design — see PRE_PUBLISH_CHECKLIST.md item 5. What's real here is the shape:
 * points come from verifiable actions (exercise completion, exam performance), never
 * from time-spent-in-app alone (that would reward idling, not learning), and streaks
 * track calendar days with actual learning activity, not app opens.
 */
@Serializable
data class LearnerGamificationState(
    val learnerProfileId: String,
    val totalPoints: Int,
    val currentStreakDays: Int,
    val longestStreakDays: Int,
    val lastActivityDate: String,      // ISO date (yyyy-MM-dd), not a timestamp — streaks are day-granular
    val earnedBadges: List<EarnedBadge>
)

@Serializable
data class EarnedBadge(val badgeId: String, val title: String, val earnedAt: Long)

enum class BadgeCategory { MASTERY, STREAK, DISCUSSION_PARTICIPATION, EXAM_PERFORMANCE }

@Serializable
data class BadgeDefinition(
    val badgeId: String,
    val title: String,
    val description: String,
    val category: BadgeCategory,
    val iconName: String
)

object BadgeCatalog {
    // Placeholder set — a real catalog needs product/design input, not just engineering judgment.
    val definitions = listOf(
        BadgeDefinition("first_exercise", "First Steps", "Completed your first practice exercise", BadgeCategory.MASTERY, "star_outline"),
        BadgeDefinition("streak_7", "Week Strong", "Learned 7 days in a row", BadgeCategory.STREAK, "local_fire_department"),
        BadgeDefinition("streak_30", "Unstoppable", "Learned 30 days in a row", BadgeCategory.STREAK, "local_fire_department"),
        BadgeDefinition("exam_exceeding", "Top of the Class", "Reached Exceeding Expectation on a Challenge Exam", BadgeCategory.EXAM_PERFORMANCE, "emoji_events"),
        BadgeDefinition("helpful_peer", "Helpful Peer", "Had 5 approved discussion posts in one grade room", BadgeCategory.DISCUSSION_PARTICIPATION, "diversity_3"),
    )
}

/** Points awarded per verifiable action — see class doc: never for passive time-in-app. */
object PointRules {
    const val EXERCISE_CORRECT = 10
    const val EXERCISE_ATTEMPTED = 2       // small credit for trying, most of the reward is for correctness
    const val CHALLENGE_EXAM_COMPLETED = 50
    const val DISCUSSION_POST_APPROVED = 5
    const val DAILY_STREAK_BONUS = 15      // awarded once per day the streak extends
}
