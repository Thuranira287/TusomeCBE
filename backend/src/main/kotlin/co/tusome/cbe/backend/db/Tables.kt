package co.tusome.cbe.backend.db

import org.jetbrains.exposed.sql.Table

object LearnerProfilesTable : Table("learner_profiles") {
    val id = uuid("learner_profile_id")
    val displayHandle = varchar("display_handle", 100)
    val grade = varchar("grade", 10)
    val language = varchar("language", 10)
    val pathway = varchar("pathway", 30).nullable()
    override val primaryKey = PrimaryKey(id)
}

object UsersTable : Table("users") {
    val id = uuid("user_id")
    val email = varchar("email", 255).nullable()
    val phoneNumber = varchar("phone_number", 20).nullable()
    val displayName = varchar("display_name", 100).default("")
    val passwordHash = varchar("password_hash", 255)
    val role = varchar("role", 20)
    val learnerProfileId = uuid("learner_profile_id").nullable()
    val createdAt = long("created_at")
    val subscriptionExpiresAt = long("subscription_expires_at").nullable()
    override val primaryKey = PrimaryKey(id)
}

object SessionsTable : Table("sessions") {
    val token = varchar("token", 100)
    val userId = uuid("user_id")
    val createdAtMillis = long("created_at_millis")
    override val primaryKey = PrimaryKey(token)
}

object GuardianLinksTable : Table("guardian_links") {
    val guardianUserId = uuid("guardian_user_id")
    val learnerProfileId = uuid("learner_profile_id")
    val status = varchar("status", 20)
    val updatedAt = long("updated_at")
    override val primaryKey = PrimaryKey(guardianUserId, learnerProfileId)
}

object DiscussionThreadsTable : Table("discussion_threads") {
    val id = uuid("thread_id")
    val grade = varchar("grade", 10)
    val subject = varchar("subject", 100)
    val title = varchar("title", 300)
    val authorHandle = varchar("author_handle", 100)
    val messageCount = integer("message_count")
    val createdAt = long("created_at")
    override val primaryKey = PrimaryKey(id)
}

object DiscussionMessagesTable : Table("discussion_messages") {
    val id = uuid("message_id")
    val threadId = uuid("thread_id")
    val authorHandle = varchar("author_handle", 100)
    val bodyText = text("body_text")
    val postedAt = long("posted_at")
    val moderationStatus = varchar("moderation_status", 20)
    val authorLearnerProfileId = uuid("author_learner_profile_id").nullable()
    override val primaryKey = PrimaryKey(id)
}

object ExamsTable : Table("exams") {
    val id = uuid("exam_id")
    val learnerProfileId = uuid("learner_profile_id")
    val grade = varchar("grade", 10)
    val term = varchar("term", 50)
    val examJson = text("exam_json")
    val answersJson = text("answers_json")
    val createdAt = long("created_at")
    override val primaryKey = PrimaryKey(id)
}

object ExamResultsTable : Table("exam_results") {
    val id = uuid("exam_id")
    val overallBand = varchar("overall_band", 20)
    val overallScorePercent = float("overall_score_percent")
    val resultJson = text("result_json")
    override val primaryKey = PrimaryKey(id)
}

object PaymentTransactionsTable : Table("payment_transactions") {
    val id = uuid("transaction_id")
    val accountUserId = uuid("account_user_id")
    val provider = varchar("provider", 20)
    val phoneNumber = varchar("phone_number", 20)
    val amountKes = integer("amount_kes")
    val status = varchar("status", 20)
    val providerReference = varchar("provider_reference", 100).nullable()
    val providerReceiptNumber = varchar("provider_receipt_number", 100).nullable()
    val createdAt = long("created_at")
    val resolvedAt = long("resolved_at").nullable()
    override val primaryKey = PrimaryKey(id)
}

object GamificationTable : Table("gamification") {
    val id = uuid("learner_profile_id")
    val totalPoints = integer("total_points")
    val currentStreakDays = integer("current_streak_days")
    val longestStreakDays = integer("longest_streak_days")
    val lastActivityDate = varchar("last_activity_date", 10).nullable()
    val earnedBadgeIds = text("earned_badge_ids")
    override val primaryKey = PrimaryKey(id)
}

object PasswordResetTokensTable : Table("password_reset_tokens") {
    val token = varchar("token", 120)
    val userId = uuid("user_id")
    val expiresAt = long("expires_at")
    val used = bool("used")
    override val primaryKey = PrimaryKey(token)
}

object SyncedEventsTable : Table("synced_events") {
    val eventId = varchar("event_id", 120)
    val learnerProfileId = uuid("learner_profile_id")
    val eventType = varchar("event_type", 60)
    val unitId = varchar("unit_id", 120).nullable()
    val syncedAt = long("synced_at")
    override val primaryKey = PrimaryKey(eventId)
}

object TeacherAssignmentsTable : Table("teacher_assignments") {
    val id = uuid("assignment_id")
    val teacherUserId = uuid("teacher_user_id")
    val grade = varchar("grade", 10)
    val subject = varchar("subject", 100)
    val title = varchar("title", 300)
    val unitId = varchar("unit_id", 120)
    val dueDateText = varchar("due_date_text", 80)
    val createdAt = long("created_at")
    override val primaryKey = PrimaryKey(id)
}

object AuditLogsTable : Table("audit_logs") {
    val id = uuid("log_id")
    val actorUserId = uuid("actor_user_id").nullable()
    val actorRole = varchar("actor_role", 30)
    val action = varchar("action", 120)
    val targetId = varchar("target_id", 120)
    val createdAt = long("created_at")
    override val primaryKey = PrimaryKey(id)
}

object TutorFeedbackTable : Table("tutor_feedback") {
    val id = uuid("feedback_id")
    val unitId = varchar("unit_id", 120)
    val rating = varchar("rating", 30)
    val reportUnsafe = bool("report_unsafe")
    val commentText = text("comment_text")
    val createdAt = long("created_at")
    override val primaryKey = PrimaryKey(id)
}

object ApprovedCurriculumSourcesTable : Table("approved_curriculum_sources") {
    val sourceId = uuid("source_id")
    val sourceUrl = varchar("source_url", 2048)
    val sourceTitle = varchar("source_title", 500)
    val sourceSha256 = varchar("source_sha256", 64)
    val publisher = varchar("publisher", 255)
    val grade = varchar("grade", 10)
    val learningArea = varchar("learning_area", 150)
    val rightsEvidenceReference = text("rights_evidence_reference")
    val submittedBy = uuid("submitted_by")
    val submittedAt = long("submitted_at")
    val approvedBy = uuid("approved_by").nullable()
    val approvedAt = long("approved_at").nullable()
    val active = bool("active")
    override val primaryKey = PrimaryKey(sourceId)
}

object PublishedUnitsTable : Table("published_curriculum_units") {
    val unitId = varchar("unit_id", 120)
    val contentHash = varchar("content_hash", 64)
    val sourceId = uuid("source_id").nullable()
    val contentJson = text("content_json").nullable()
    val corpusVersion = varchar("corpus_version", 50)
    val publisherUserId = uuid("publisher_user_id")
    val publisherEmail = varchar("publisher_email", 255)
    val publishedAt = long("published_at")
    val revoked = bool("revoked")
    val revokedAt = long("revoked_at").nullable()
    val revokeReason = text("revoke_reason").nullable()
    override val primaryKey = PrimaryKey(unitId)
}

object PublishedAuditTable : Table("published_curriculum_audit") {
    val auditId = uuid("audit_id")
    val unitId = varchar("unit_id", 120)
    val action = varchar("action", 50)
    val actorUserId = uuid("actor_user_id")
    val actorEmail = varchar("actor_email", 255)
    val timestamp = long("timestamp")
    val details = text("details").nullable()
    override val primaryKey = PrimaryKey(auditId)
}


object AuthoredCurriculumLessonsTable : Table("authored_curriculum_lessons") {
    val lessonId = varchar("lesson_id", 120)
    val contentHash = varchar("content_hash", 64)
    val grade = varchar("grade", 2)
    val learningArea = varchar("learning_area", 100)
    val topic = varchar("topic", 160)
    val contentJson = text("content_json")
    val status = varchar("status", 20)
    val isPublished = bool("is_published")
    val submittedBy = uuid("submitted_by")
    val submittedAt = long("submitted_at")
    val reviewedBy = uuid("reviewed_by").nullable()
    val reviewedAt = long("reviewed_at").nullable()
    val reviewNotes = varchar("review_notes", 2000)
    override val primaryKey = PrimaryKey(lessonId, contentHash)
}

object LearnerPathwaySelectionsTable : Table("learner_pathway_selections") {
    val learnerProfileId = uuid("learner_profile_id")
    val pathway = varchar("pathway", 50)
    val createdAt = long("created_at")
    val updatedAt = long("updated_at")
    override val primaryKey = PrimaryKey(learnerProfileId)
}

object LearnerPathwaySubjectsTable : Table("learner_pathway_subjects") {
    val learnerProfileId = uuid("learner_profile_id")
    val subjectId = varchar("subject_id", 100)
    val selectedAt = long("selected_at")
    override val primaryKey = PrimaryKey(learnerProfileId, subjectId)
}


object LearnerPhoneVerificationsTable : Table("learner_phone_verifications") {
    val challengeId = uuid("challenge_id")
    val phoneNumber = varchar("phone_number", 20)
    val displayName = varchar("display_name", 100)
    val grade = varchar("grade", 10)
    val passwordHash = varchar("password_hash", 255)
    val otpHash = varchar("otp_hash", 64)
    val otpSalt = varchar("otp_salt", 32)
    val expiresAt = long("expires_at")
    val resendAvailableAt = long("resend_available_at")
    val attempts = integer("attempts")
    val createdAt = long("created_at")
    val consumedAt = long("consumed_at").nullable()
    override val primaryKey = PrimaryKey(challengeId)
}
