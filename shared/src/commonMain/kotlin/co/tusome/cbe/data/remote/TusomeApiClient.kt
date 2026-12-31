package co.tusome.cbe.data.remote

import co.tusome.cbe.domain.model.CurriculumUnit
import co.tusome.cbe.domain.model.InitiatePaymentRequest
import co.tusome.cbe.domain.model.InitiatePaymentResponse
import co.tusome.cbe.domain.model.PaymentStatusResponse
import co.tusome.cbe.domain.model.SchemeOfWork
import co.tusome.cbe.domain.model.SubscriptionState
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.logging.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Single Ktor client for all backend calls. Never embeds LLM provider API keys;
 * all AI requests route through Tusome's own authenticated backend.
 */
class TusomeApiClient(private val baseUrl: String, engine: HttpClientEngine? = null) {

    var sessionToken: String? = null

    private val client = (engine?.let { HttpClient(it) } ?: HttpClient()).config {
        install(HttpTimeout) {
            requestTimeoutMillis = 15_000
            connectTimeoutMillis = 10_000
            socketTimeoutMillis = 15_000
        }
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true; isLenient = true }) }
        install(Logging) { level = LogLevel.NONE }
        install(DefaultRequest) {
            sessionToken?.let { header(HttpHeaders.Authorization, "Bearer $it") }
        }
    }

    // ---------------- Auth & Account ----------------
    suspend fun signup(request: SignupRequest): AuthResponse {
        val response = client.post("$baseUrl/v1/auth/signup") { contentType(ContentType.Application.Json); setBody(request) }
        if (response.status.value >= 400) {
            val errMap = runCatching { response.body<Map<String, String>>() }.getOrNull()
            throw IllegalArgumentException(errMap?.get("error") ?: "Registration failed (${response.status})")
        }
        val auth = response.body<AuthResponse>()
        sessionToken = auth.sessionToken
        return auth
    }

    suspend fun login(request: LoginRequest): AuthResponse {
        val response = client.post("$baseUrl/v1/auth/login") { contentType(ContentType.Application.Json); setBody(request) }
        if (response.status.value >= 400) {
            val errMap = runCatching { response.body<Map<String, String>>() }.getOrNull()
            throw IllegalArgumentException(errMap?.get("error") ?: "Login failed (${response.status})")
        }
        val auth = response.body<AuthResponse>()
        sessionToken = auth.sessionToken
        return auth
    }

    suspend fun requestLearnerPhoneOtp(request: PhoneOtpRequest): PhoneOtpResponse {
        val response = client.post("$baseUrl/v1/auth/phone/otp") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        if (response.status.value >= 400) {
            val error = runCatching { response.body<Map<String, String>>() }.getOrNull()
            throw IllegalArgumentException(error?.get("error") ?: "Could not send verification code")
        }
        return response.body()
    }

    suspend fun verifyLearnerPhoneOtp(request: VerifyPhoneOtpRequest): AuthResponse {
        val response = client.post("$baseUrl/v1/auth/phone/verify") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        if (response.status.value >= 400) {
            val error = runCatching { response.body<Map<String, String>>() }.getOrNull()
            throw IllegalArgumentException(error?.get("error") ?: "Phone verification failed")
        }
        val auth = response.body<AuthResponse>()
        sessionToken = auth.sessionToken
        return auth
    }

    suspend fun getMe(): AuthProfileSummary =
        client.get("$baseUrl/v1/auth/me").body()

    suspend fun logoutRemote() {
        runCatching { client.post("$baseUrl/v1/auth/logout") }
        sessionToken = null
    }

    fun logout() { sessionToken = null }

    suspend fun forgotPassword(request: ForgotPasswordRequest): ForgotPasswordResponse =
        client.post("$baseUrl/v1/auth/forgot-password") { contentType(ContentType.Application.Json); setBody(request) }.body()

    suspend fun resetPassword(request: ResetPasswordRequest): SimpleStatusResponse =
        client.post("$baseUrl/v1/auth/reset-password") { contentType(ContentType.Application.Json); setBody(request) }.body()

    suspend fun changePassword(request: ChangePasswordRequest): SimpleStatusResponse =
        client.post("$baseUrl/v1/auth/change-password") { contentType(ContentType.Application.Json); setBody(request) }.body()

    suspend fun listSessions(): List<ActiveSessionDto> =
        client.get("$baseUrl/v1/auth/sessions").body()

    suspend fun revokeSession(sessionTokenPrefix: String): SimpleStatusResponse =
        client.post("$baseUrl/v1/auth/sessions/revoke") {
            contentType(ContentType.Application.Json)
            setBody(RevokeSessionRequest(sessionTokenPrefix))
        }.body()

    suspend fun exportAccountData(): AccountExportResponse =
        client.get("$baseUrl/v1/account/export").body()

    suspend fun deleteAccount(): SimpleStatusResponse =
        client.delete("$baseUrl/v1/account").body<SimpleStatusResponse>().also { sessionToken = null }

    // ---------------- Curriculum & Offline Sync ----------------
    suspend fun listCurriculumUnits(grade: String? = null, pathway: String? = null, subject: String? = null): List<CurriculumUnit> =
        client.get("$baseUrl/v1/curriculum/units") {
            grade?.let { parameter("grade", it) }
            pathway?.let { parameter("pathway", it) }
            subject?.let { parameter("subject", it) }
        }.body()

    suspend fun syncOfflineEvents(events: List<SyncEventItem>): SyncEventsResponse =
        client.post("$baseUrl/v1/sync/events") {
            contentType(ContentType.Application.Json)
            setBody(SyncEventsRequest(events))
        }.body()

    // ---------------- Tutor ----------------
    suspend fun sendTutorTurn(request: TutorTurnRequest): TutorTurnResponse =
        client.post("$baseUrl/v1/tutor/turn") { contentType(ContentType.Application.Json); setBody(request) }.body()

    suspend fun submitTutorFeedback(request: TutorFeedbackRequest): SimpleStatusResponse =
        client.post("$baseUrl/v1/tutor/feedback") { contentType(ContentType.Application.Json); setBody(request) }.body()

    suspend fun generateExercise(request: ExerciseRequest): ExerciseResponse =
        client.post("$baseUrl/v1/tutor/exercise") { contentType(ContentType.Application.Json); setBody(request) }.body()

    suspend fun checkExerciseAnswer(request: ExerciseAnswerRequest): ExerciseAnswerResponse =
        client.post("$baseUrl/v1/tutor/exercise/answer") { contentType(ContentType.Application.Json); setBody(request) }.body()

    // ---------------- Discussions ----------------
    suspend fun listThreads(grade: String, subject: String? = null): List<DiscussionThread> =
        client.get("$baseUrl/v1/discussions/$grade/threads") { subject?.let { parameter("subject", it) } }.body()

    suspend fun createThread(grade: String, request: CreateThreadRequest): DiscussionThread =
        client.post("$baseUrl/v1/discussions/$grade/threads") { contentType(ContentType.Application.Json); setBody(request) }.body()

    suspend fun listMessages(threadId: String): List<DiscussionMessage> =
        client.get("$baseUrl/v1/discussions/threads/$threadId/messages").body()

    suspend fun postMessage(threadId: String, request: PostMessageRequest): DiscussionMessage =
        client.post("$baseUrl/v1/discussions/threads/$threadId/messages") { contentType(ContentType.Application.Json); setBody(request) }.body()

    suspend fun reportMessage(messageId: String, request: ReportRequest): ReportResponse =
        client.post("$baseUrl/v1/discussions/messages/$messageId/report") { contentType(ContentType.Application.Json); setBody(request) }.body()

    // ---------------- Moderation (teacher/moderator role only — server enforces this) ----------------
    suspend fun listPendingMessages(grade: String): List<DiscussionMessage> =
        client.get("$baseUrl/v1/moderation/$grade/pending").body()

    suspend fun listModerationHistory(grade: String): List<DiscussionMessage> =
        client.get("$baseUrl/v1/moderation/$grade/history").body()

    suspend fun approveMessage(messageId: String): DiscussionMessage =
        client.post("$baseUrl/v1/moderation/messages/$messageId/approve").body()

    suspend fun rejectMessage(messageId: String): DiscussionMessage =
        client.post("$baseUrl/v1/moderation/messages/$messageId/reject").body()

    // ---------------- Challenge Exams ----------------
    suspend fun startChallengeExam(request: StartExamRequest): ChallengeExam =
        client.post("$baseUrl/v1/exams/challenge/start") { contentType(ContentType.Application.Json); setBody(request) }.body()

    suspend fun submitAnswer(examId: String, request: SubmitAnswerRequest): AnswerReceipt =
        client.post("$baseUrl/v1/exams/challenge/$examId/answer") { contentType(ContentType.Application.Json); setBody(request) }.body()

    suspend fun finalizeExam(examId: String): ExamResult =
        client.post("$baseUrl/v1/exams/challenge/$examId/submit").body()

    suspend fun getResult(examId: String): ExamResult =
        client.get("$baseUrl/v1/exams/challenge/$examId/result").body()

    suspend fun getReportDownloadUrl(examId: String): ReportDownloadResponse =
        client.get("$baseUrl/v1/exams/challenge/$examId/report").body()

    suspend fun getLeaderboard(grade: String, term: String, learnerProfileId: String? = null): Leaderboard =
        client.get("$baseUrl/v1/exams/leaderboard/$grade") {
            parameter("term", term)
            learnerProfileId?.let { parameter("learnerProfileId", it) }
        }.body()

    // ---------------- Gamification ----------------
    suspend fun getGamificationState(learnerProfileId: String): LearnerGamificationStateDto =
        client.get("$baseUrl/v1/gamification/$learnerProfileId").body()

    suspend fun recordActivity(request: RecordActivityRequest): LearnerGamificationStateDto =
        client.post("$baseUrl/v1/gamification/activity") { contentType(ContentType.Application.Json); setBody(request) }.body()

    // ---------------- Onboarding / Profile ----------------
    suspend fun completeLearnerProfile(request: CreateProfileRequest): LearnerProfileDto =
        client.put("$baseUrl/v1/profiles/me") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.body()

    suspend fun getLearnerProfile(learnerProfileId: String): LearnerProfileDto =
        client.get("$baseUrl/v1/profiles/$learnerProfileId").body()

    suspend fun selectPathway(learnerProfileId: String, request: SelectPathwayRequest): LearnerProfileDto =
        client.post("$baseUrl/v1/profiles/$learnerProfileId/pathway") { contentType(ContentType.Application.Json); setBody(request) }.body()

    // ---------------- Guardian & Dashboard ----------------
    suspend fun getDashboardSummary(learnerProfileId: String): DashboardSummary =
        client.get("$baseUrl/v1/dashboard/$learnerProfileId").body()

    suspend fun getLinkedLearners(guardianProfileId: String): List<LinkedLearnerSummary> =
        client.get("$baseUrl/v1/dashboard/$guardianProfileId/learners").body()

    suspend fun getGuardianLinks(guardianProfileId: String): List<GuardianLinkSummary> =
        client.get("$baseUrl/v1/dashboard/$guardianProfileId/links").body()

    suspend fun linkLearner(guardianProfileId: String, learnerProfileId: String): GuardianLinkRequestResult =
        client.post("$baseUrl/v1/dashboard/$guardianProfileId/learners") {
            contentType(ContentType.Application.Json); setBody(LinkLearnerRequest(learnerProfileId))
        }.body()

    suspend fun listPendingGuardianRequests(learnerProfileId: String): List<GuardianRequestSummary> =
        client.get("$baseUrl/v1/profiles/$learnerProfileId/guardian-requests").body()

    suspend fun listLearnerGuardianLinks(learnerProfileId: String): List<GuardianLinkSummary> =
        client.get("$baseUrl/v1/profiles/$learnerProfileId/guardian-links").body()

    suspend fun respondToGuardianRequest(learnerProfileId: String, guardianProfileId: String, approve: Boolean) {
        client.post("$baseUrl/v1/profiles/$learnerProfileId/guardian-requests/$guardianProfileId/respond") {
            contentType(ContentType.Application.Json); setBody(RespondToGuardianRequest(approve))
        }
    }

    suspend fun revokeGuardianLink(learnerProfileId: String, guardianProfileId: String): SimpleStatusResponse =
        client.post("$baseUrl/v1/profiles/$learnerProfileId/guardian-links/$guardianProfileId/revoke").body()

    // ---------------- Subscription / Payments ----------------
    suspend fun getSubscriptionStatus(): SubscriptionStatusResponse =
        client.get("$baseUrl/v1/subscription/status").body()

    suspend fun getPaymentHistory(): List<PaymentHistoryItem> =
        client.get("$baseUrl/v1/subscription/history").body()

    suspend fun initiatePayment(request: InitiatePaymentRequest): InitiatePaymentResponse =
        client.post("$baseUrl/v1/subscription/pay") { contentType(ContentType.Application.Json); setBody(request) }.body()

    suspend fun getPaymentStatus(transactionId: String): PaymentStatusResponse =
        client.get("$baseUrl/v1/subscription/payment/$transactionId").body()

    // ---------------- Teacher ----------------
    suspend fun generateSchemeOfWork(request: GenerateSchemeRequest): SchemeOfWork =
        client.post("$baseUrl/v1/teacher/scheme/generate") { contentType(ContentType.Application.Json); setBody(request) }.body()

    suspend fun getTeacherOverview(): TeacherOverviewDto =
        client.get("$baseUrl/v1/teacher/overview").body()

    suspend fun listTeacherAssignments(grade: String? = null): List<TeacherAssignmentDto> =
        client.get("$baseUrl/v1/teacher/assignments") { grade?.let { parameter("grade", it) } }.body()

    suspend fun createTeacherAssignment(request: CreateAssignmentRequest): TeacherAssignmentDto =
        client.post("$baseUrl/v1/teacher/assignments") { contentType(ContentType.Application.Json); setBody(request) }.body()

    // ---------------- Admin (role == ADMIN enforced server-side) ----------------
    suspend fun getAdminOverview(): AdminOverviewDto =
        client.get("$baseUrl/v1/admin/overview").body()

    suspend fun listAdminUsers(): List<AdminUserDto> =
        client.get("$baseUrl/v1/admin/users").body()

    suspend fun updateAdminUserRole(userId: String, newRole: String): AdminUserDto =
        client.post("$baseUrl/v1/admin/users/$userId/role") {
            contentType(ContentType.Application.Json)
            setBody(UpdateUserRoleRequest(newRole))
        }.body()

    suspend fun listAdminCorpus(): List<AdminCorpusItemDto> =
        client.get("$baseUrl/v1/admin/corpus").body()

    suspend fun listAdminPayments(): List<PaymentHistoryItem> =
        client.get("$baseUrl/v1/admin/payments").body()

    suspend fun listAdminAuditLogs(): List<AuditLogEntryDto> =
        client.get("$baseUrl/v1/admin/audit-logs").body()

    suspend fun listAdminModerationMessages(status: String = "pending"): List<AdminModerationMessageDto> =
        client.get("$baseUrl/v1/admin/moderation/messages") { parameter("status", status) }.body()

    suspend fun getAdminOperationalMetrics(): OperationalMetricsDto =
        client.get("$baseUrl/v1/admin/metrics").body()

    suspend fun listAdminAuthoredLessonReviewQueue(): List<AdminAuthoredLessonDto> =
        client.get("$baseUrl/v1/admin/authored-lessons/review-queue").body()

    suspend fun listAdminPublishedAuthoredLessons(): List<AdminAuthoredLessonDto> =
        client.get("$baseUrl/v1/admin/authored-lessons/published").body()

    suspend fun approveAdminAuthoredLesson(
        lessonId: String,
        contentHash: String,
        notes: String
    ): AuthoredLessonReviewResult =
        client.post("$baseUrl/v1/admin/authored-lessons/${lessonId}/approve") {
            contentType(ContentType.Application.Json)
            setBody(ApproveAuthoredLessonRequest(contentHash, notes))
        }.body()

    suspend fun listAdminCurriculumSources(): List<AdminCurriculumSourceDto> =
        client.get("$baseUrl/v1/admin/curriculum/sources").body()
}

// ---- DTOs ----
@Serializable data class SignupRequest(val email: String, val password: String, val role: String, val displayHandle: String, val grade: String? = null)
@Serializable data class PhoneOtpRequest(val phoneNumber: String, val displayName: String, val password: String, val grade: String? = null)
@Serializable data class PhoneOtpResponse(val challengeId: String, val expiresInSeconds: Long, val resendAvailableInSeconds: Long)
@Serializable data class VerifyPhoneOtpRequest(val challengeId: String, val otp: String)
@Serializable data class LoginRequest(val email: String, val password: String)
@Serializable data class AuthResponse(val sessionToken: String, val userId: String, val role: String, val learnerProfileId: String? = null)
@Serializable data class AuthProfileSummary(
    val userId: String,
    val email: String,
    val role: String,
    val phoneNumber: String? = null,
    val learnerProfileId: String? = null,
    val displayHandle: String = "",
    val grade: String? = null,
    val language: String = "en",
    val pathway: String? = null,
    val electiveSubjects: List<String> = emptyList()
)
@Serializable data class ForgotPasswordRequest(val email: String)
@Serializable data class ForgotPasswordResponse(val accepted: Boolean, val message: String, val resetTokenPreview: String? = null)
@Serializable data class ResetPasswordRequest(val token: String, val newPassword: String)
@Serializable data class ChangePasswordRequest(val currentPassword: String, val newPassword: String)
@Serializable data class SimpleStatusResponse(val ok: Boolean, val message: String)
@Serializable data class ActiveSessionDto(val tokenPrefix: String, val createdAtMillis: Long, val isCurrent: Boolean)
@Serializable data class RevokeSessionRequest(val tokenPrefix: String)
@Serializable data class AccountExportResponse(
    val userId: String,
    val email: String,
    val role: String,
    val learnerProfileId: String? = null,
    val exportedAt: Long,
    val completedLessons: List<String> = emptyList(),
    val examResultsCount: Int = 0
)

@Serializable data class SyncEventItem(val eventId: String, val learnerProfileId: String, val eventType: String, val unitId: String? = null, val createdAt: Long)
@Serializable data class SyncEventsRequest(val events: List<SyncEventItem>)
@Serializable data class SyncEventsResponse(val acceptedEventIds: List<String>, val skippedDuplicateIds: List<String> = emptyList())

@Serializable data class TutorTurnRequest(
    val unitId: String, val learnerGrade: String, val language: String, val learnerMessage: String,
    val recentTurns: List<String>, val difficultyBand: String,
    val attachedImageBase64: String? = null
)
@Serializable data class TutorTurnResponse(
    val reply: String,
    val suggestedFollowUps: List<String> = emptyList(),
    val flaggedForReview: Boolean = false,
    val explanation: String? = null,
    val workedExample: String? = null,
    val checkQuestion: String? = null,
    val hint: String? = null,
    val nextStep: String? = null,
    val sourceCitation: String? = null,
    val isLiveAi: Boolean = false
)
@Serializable data class TutorFeedbackRequest(val unitId: String, val rating: String, val reportUnsafe: Boolean = false, val comment: String = "")
@Serializable data class ExerciseRequest(val unitId: String, val difficultyBand: String, val count: Int = 5)
@Serializable data class ExerciseResponse(val questions: List<ExerciseQuestion>)
@Serializable data class ExerciseAnswerRequest(val unitId: String, val question: ExerciseQuestion, val learnerAnswerText: String, val learnerProfileId: String)
@Serializable data class ExerciseAnswerResponse(val correct: Boolean, val message: String)
@Serializable data class ExerciseQuestion(val prompt: String, val choices: List<String> = emptyList(), val correctAnswerIndex: Int? = null, val hint: String)

@Serializable data class DiscussionThread(val threadId: String, val grade: String, val subject: String, val title: String, val authorHandle: String, val messageCount: Int, val createdAt: Long)
@Serializable data class CreateThreadRequest(val subject: String, val title: String, val openingMessage: String)
@Serializable data class DiscussionMessage(val messageId: String, val threadId: String, val authorHandle: String, val text: String, val postedAt: Long, val moderationStatus: String)
@Serializable data class PostMessageRequest(val text: String)
@Serializable data class ReportRequest(val reason: String)
@Serializable data class ReportResponse(val received: Boolean, val referenceId: String)

@Serializable data class StartExamRequest(val learnerProfileId: String, val grade: String, val term: String)
@Serializable data class ChallengeExam(val examId: String, val grade: String, val subjects: List<String>, val questions: List<ExamQuestionItem>, val timeLimitMinutes: Int)
@Serializable data class ExamQuestionItem(val questionId: String, val subject: String, val unitId: String, val prompt: String)
@Serializable data class SubmitAnswerRequest(val questionId: String, val learnerAnswerText: String)
@Serializable data class AnswerReceipt(val questionId: String, val received: Boolean)
@Serializable data class ExamResult(val examId: String, val overallBand: String, val overallScorePercent: Float, val subjectResults: List<SubjectResult>, val rankThisTerm: Int? = null, val totalLearnersRanked: Int? = null, val reportAvailable: Boolean = false)
@Serializable data class SubjectResult(val subject: String, val contentMasteryBand: String, val understandingBand: String, val expressionBand: String, val overallBand: String, val feedback: String)
@Serializable data class ReportDownloadResponse(val url: String, val expiresAt: Long)
@Serializable data class Leaderboard(val grade: String, val term: String, val entries: List<LeaderboardEntry>, val visibilityScope: String)
@Serializable data class LeaderboardEntry(val rank: Int, val displayHandle: String, val scorePercent: Float, val band: String, val isCurrentLearner: Boolean = false)

@Serializable data class LearnerGamificationStateDto(val learnerProfileId: String, val totalPoints: Int, val currentStreakDays: Int, val longestStreakDays: Int, val earnedBadgeIds: List<String>)
@Serializable data class RecordActivityRequest(val learnerProfileId: String, val activityType: String, val correct: Boolean = true)

@Serializable data class CreateProfileRequest(val displayHandle: String, val grade: String, val language: String)
@Serializable data class SelectPathwayRequest(val pathway: String, val electiveSubjects: List<String>)
@Serializable data class LearnerProfileDto(val learnerProfileId: String, val displayHandle: String, val grade: String, val language: String, val pathway: String? = null, val sessionToken: String? = null)

@Serializable data class LinkedLearnerSummary(val learnerProfileId: String, val displayHandle: String, val grade: String)
@Serializable data class LinkLearnerRequest(val learnerProfileId: String)
@Serializable data class GuardianLinkRequestResult(val status: String, val learnerProfileId: String)
@Serializable data class GuardianRequestSummary(val guardianProfileId: String, val learnerProfileId: String)
@Serializable data class GuardianLinkSummary(
    val guardianProfileId: String,
    val learnerProfileId: String,
    val displayHandle: String,
    val grade: String,
    val status: String,
    val updatedAt: Long
)
@Serializable data class RespondToGuardianRequest(val approve: Boolean)
@Serializable data class DashboardSummary(
    val learnerProfileId: String,
    val grade: String,
    val overallProgressBand: String,
    val subjectBreakdown: List<SubjectProgressSummary>,
    val recentExamResults: List<ExamResultSummary>,
    val recommendedFocusAreas: List<String>,
    val completedLessonsCount: Int = 0
)
@Serializable data class SubjectProgressSummary(val subject: String, val band: String, val exercisesCompleted: Int)
@Serializable data class ExamResultSummary(val examId: String, val term: String, val overallScorePercent: Float, val overallBand: String)

@Serializable data class SubscriptionStatusResponse(val subscription: SubscriptionState)
@Serializable data class PaymentHistoryItem(
    val transactionId: String,
    val provider: String,
    val amountKes: Int,
    val status: String,
    val receiptNumber: String? = null,
    val createdAt: Long
)

@Serializable data class GenerateSchemeRequest(
    val grade: String, val subject: String, val strand: String? = null,
    val term: String, val weeksRequested: Int, val lessonsPerWeek: Int
)

@Serializable data class TeacherOverviewDto(
    val availableGrades: List<String>,
    val availableSubjects: List<String>,
    val pendingModerationCount: Int,
    val assignmentCount: Int,
    val recentExamCount: Int
)
@Serializable data class TeacherAssignmentDto(
    val assignmentId: String,
    val grade: String,
    val subject: String,
    val title: String,
    val unitId: String,
    val dueDateText: String,
    val createdAt: Long
)
@Serializable data class CreateAssignmentRequest(
    val grade: String,
    val subject: String,
    val title: String,
    val unitId: String,
    val dueDateText: String
)

@Serializable data class AdminOverviewDto(
    val totalUsers: Int,
    val learnerCount: Int,
    val teacherCount: Int,
    val guardianCount: Int,
    val approvedUnitsCount: Int,
    val pendingModerationCount: Int,
    val completedPaymentsCount: Int,
    val totalRevenueKes: Int,
    val systemHealth: String
)
@Serializable data class AdminUserDto(val userId: String, val email: String, val role: String, val createdAt: Long)
@Serializable data class UpdateUserRoleRequest(val role: String)
@Serializable data class AdminCorpusItemDto(
    val unitId: String,
    val grade: String,
    val learningArea: String,
    val strandTitle: String,
    val subStrandTitle: String,
    val sourceTitle: String,
    val contentHash: String,
    val approved: Boolean = true
)
@Serializable data class AuditLogEntryDto(
    val logId: String,
    val actorRole: String,
    val action: String,
    val targetId: String,
    val createdAt: Long
)

@Serializable data class OperationalMetricsDto(
    val timestamp: Long,
    val databaseReady: Boolean,
    val databasePool: DatabasePoolMetricsDto,
    val users: OperationalUserMetricsDto,
    val payments: OperationalPaymentMetricsDto,
    val pendingModeration: Int,
    val publishedCurriculumUnits: Int
)
@Serializable data class DatabasePoolMetricsDto(val active: Int, val idle: Int, val total: Int, val waiting: Int)
@Serializable data class OperationalUserMetricsDto(val total: Int, val learners: Int, val teachers: Int, val guardians: Int)
@Serializable data class OperationalPaymentMetricsDto(val pending: Int, val completed: Int, val failed: Int, val cancelled: Int)

@Serializable data class AdminAuthoredLessonDto(
    val lessonId: String,
    val contentHash: String,
    val grade: String,
    val learningArea: String,
    val topic: String,
    val status: String,
    val submittedAt: Long,
    val contentJson: String
)
@Serializable data class ApproveAuthoredLessonRequest(val contentHash: String, val notes: String = "")
@Serializable data class AuthoredLessonReviewResult(val lessonId: String, val contentHash: String, val status: String)

@Serializable data class AdminCurriculumSourceDto(
    val sourceId: String,
    val sourceUrl: String,
    val sourceTitle: String,
    val sourceSha256: String,
    val publisher: String,
    val grade: String,
    val learningArea: String,
    val rightsEvidenceReference: String,
    val submittedBy: String,
    val submittedAt: Long,
    val approvedBy: String? = null,
    val approvedAt: Long? = null,
    val active: Boolean
)

@Serializable data class AdminModerationMessageDto(
    val messageId: String,
    val threadId: String,
    val grade: String,
    val subject: String,
    val threadTitle: String,
    val authorHandle: String,
    val text: String,
    val postedAt: Long,
    val moderationStatus: String
)
