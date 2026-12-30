package co.tusome.cbe.backend

import co.tusome.cbe.backend.db.*
import co.tusome.cbe.backend.logic.*
import co.tusome.cbe.backend.logic.llm.LlmClient
import co.tusome.cbe.backend.logic.llm.OpenAiChatClient
import co.tusome.cbe.backend.storage.Store
import co.tusome.cbe.data.remote.*
import co.tusome.cbe.domain.model.DifficultyBand
import co.tusome.cbe.domain.model.SeniorSchoolCurriculum
import co.tusome.cbe.domain.model.SeniorSchoolPathway
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.callloging.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.server.plugins.origin
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import org.jetbrains.exposed.sql.update
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq

private const val SUBSCRIPTION_PERIOD_MILLIS = 30L * 24 * 60 * 60 * 1000

fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8080
    val corpusDir = File(System.getenv("CURRICULUM_CORPUS_DIR") ?: "./curriculum-corpus")

    embeddedServer(Netty, port = port, module = { module(corpusDir, port) }).start(wait = true)
}

fun Application.module(corpusDir: File, port: Int) {
    DatabaseFactory.init()
    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true; isLenient = true }) }
    install(CallLogging) {
        // Log only the method, path (never query parameters), and response status.
        // Avoid request bodies, headers, credentials, and client IPs in access logs.
        format { call ->
            "${call.request.httpMethod.value} ${call.request.path()} - ${call.response.status()}"
        }
    }
    install(CORS) {
        // Browser access is opt-in. Native Android/iOS clients do not rely on CORS.
        // Configure exact origins (including scheme and port) in CORS_ALLOWED_ORIGINS.
        val allowedOrigins = System.getenv("CORS_ALLOWED_ORIGINS")
            ?.split(',')
            ?.map(String::trim)
            ?.filter(String::isNotEmpty)
            ?.toSet()
            .orEmpty()
        allowOrigins { origin -> origin in allowedOrigins }
        allowHeader(HttpHeaders.ContentType)
        allowHeader(HttpHeaders.Authorization)
        allowMethod(HttpMethod.Get); allowMethod(HttpMethod.Post); allowMethod(HttpMethod.Put); allowMethod(HttpMethod.Delete)
    }
    install(StatusPages) {
        exception<IllegalArgumentException> { call, cause ->
            call.respond(HttpStatusCode.BadRequest, mapOf("error" to (cause.message ?: "invalid request")))
        }
        exception<Throwable> { call, cause ->
            this@module.log.error("Unhandled error", cause)
            call.respond(HttpStatusCode.InternalServerError, mapOf("error" to "internal error"))
        }
    }

    val corpus = CorpusRepository(corpusDir)

    val users = PgUserStore()
    val sessions = PgSessionStore()
    val auth = AuthService(users, sessions)
    val phoneRegistration = PhoneRegistrationService(
        users = users,
        smsGateway = AfricaTalkingSmsGateway(
            username = System.getenv("AT_USERNAME").orEmpty(),
            apiKey = System.getenv("AT_API_KEY").orEmpty(),
            senderId = System.getenv("AT_SENDER_ID")
        ),
        otpPepper = System.getenv("OTP_HASH_PEPPER").orEmpty()
    )
    val phoneOtpRateLimiter = RateLimiter(maxAttempts = 5, windowMillis = 15 * 60 * 1000)
    val phoneOtpDestinationRateLimiter = RateLimiter(maxAttempts = 3, windowMillis = 15 * 60 * 1000)
    auth.ensureAdminBootstrap(System.getenv("ADMIN_BOOTSTRAP_EMAIL"), System.getenv("ADMIN_BOOTSTRAP_PASSWORD"))

    val rateLimiter = RateLimiter(maxAttempts = 10, windowMillis = 5 * 60 * 1000)

    val gamStore = PgGamificationStore()
    val gamification = GamificationEngine(gamStore)

    val profiles = PgLearnerProfileStore()
    val threads = PgThreadStore()
    val messages = PgMessageStore()
    val messageAuthors = PgMessageAuthorStore()
    val exams = PgExamStore()
    val guardianLinks = PgGuardianLinkStore()
    val examResults = PgExamResultStore()
    val passwordResets = PgPasswordResetStore()
    val syncedEvents = PgSyncedEventsStore()
    val assignments = PgTeacherAssignmentStore()
    val auditLogs = PgAuditLogStore()
    val tutorFeedback = PgTutorFeedbackStore()

    val studentPriceKes = System.getenv("STUDENT_MONTHLY_PRICE_KES")?.toIntOrNull()
        ?: co.tusome.cbe.domain.model.DefaultPricing.STUDENT_MONTHLY_KES
    val teacherPriceKes = System.getenv("TEACHER_MONTHLY_PRICE_KES")?.toIntOrNull()
        ?: co.tusome.cbe.domain.model.DefaultPricing.TEACHER_MONTHLY_KES
    val callbackBaseUrl = System.getenv("PAYMENT_CALLBACK_BASE_URL") ?: "http://localhost:$port"

    val mpesaGateway: co.tusome.cbe.backend.payment.PaymentGateway? = run {
        val key = System.getenv("MPESA_CONSUMER_KEY"); val secret = System.getenv("MPESA_CONSUMER_SECRET")
        val shortcode = System.getenv("MPESA_SHORTCODE"); val passkey = System.getenv("MPESA_PASSKEY")
        if (key != null && secret != null && shortcode != null && passkey != null) {
            val baseUrl = System.getenv("MPESA_BASE_URL") ?: "https://sandbox.safaricom.co.ke"
            co.tusome.cbe.backend.payment.MpesaGateway(key, secret, shortcode, passkey, callbackBaseUrl, baseUrl)
        } else null
    }
    val airtelGateway: co.tusome.cbe.backend.payment.PaymentGateway? = run {
        val id = System.getenv("AIRTEL_CLIENT_ID"); val secret = System.getenv("AIRTEL_CLIENT_SECRET")
        if (id != null && secret != null) {
            val baseUrl = System.getenv("AIRTEL_BASE_URL") ?: "https://openapiuat.airtel.africa"
            co.tusome.cbe.backend.payment.AirtelGateway(id, secret, callbackBaseUrl, baseUrl)
        } else null
    }

    val transactions = PgPaymentStore()

    val tutorLlm: LlmClient? = System.getenv("OPENAI_API_KEY")?.takeIf { it.isNotBlank() }?.let { key ->
        OpenAiChatClient(
            apiKey = key,
            model = System.getenv("OPENAI_MODEL") ?: "gpt-4o",
            baseUrl = System.getenv("OPENAI_BASE_URL") ?: "https://api.openai.com/v1",
            timeoutMillis = System.getenv("TUTOR_LLM_TIMEOUT_MS")?.toLongOrNull() ?: 20_000
        )
    }
    val tutorService = TutorService(tutorLlm, this@module.log)
    val tutorRateLimiter = RateLimiter(maxAttempts = 30, windowMillis = 60 * 1000)
    val discussionReportRateLimiter = RateLimiter(maxAttempts = 10, windowMillis = 60 * 1000)
    val discussionWriteRateLimiter = RateLimiter(maxAttempts = 10, windowMillis = 60 * 1000)

    fun ApplicationCall.bearerToken(): String? =
        request.headers[HttpHeaders.Authorization]?.removePrefix("Bearer ")?.trim()?.takeIf { it.isNotBlank() }

    fun ApplicationCall.callerAccount(): UserAccount? {
        val token = bearerToken() ?: return null
        return auth.validateSession(token)
    }

    suspend fun ApplicationCall.requireLearnerOwnership(learnerProfileId: String): Boolean {
        val account = callerAccount()
            ?: run { respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required")); return false }
        if (account.role != "LEARNER" || account.learnerProfileId != learnerProfileId) {
            respond(HttpStatusCode.Forbidden, mapOf("error" to "not authorized for this learner profile"))
            return false
        }
        return true
    }

    fun isSupportedLearnerGrade(grade: String): Boolean =
        grade.toIntOrNull()?.let { it in 1..12 } == true

    suspend fun ApplicationCall.requireAdmin(): UserAccount? {
        val account = callerAccount()
            ?: run { respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required")); return null }
        if (!AdminAuthorization.isAdministrator(account)) {
            respond(HttpStatusCode.Forbidden, mapOf("error" to "administrator role required"))
            return null
        }
        return account
    }

    suspend fun ApplicationCall.respondPublicationFailure(error: Throwable) {
        val clientError = error is IllegalArgumentException
        respond(
            if (clientError) HttpStatusCode.BadRequest else HttpStatusCode.InternalServerError,
            mapOf("error" to if (clientError) error.message.orEmpty() else "Request could not be processed")
        )
    }

    suspend fun ApplicationCall.requireActiveSubscription(): UserAccount? {
        val account = callerAccount()
            ?: run { respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required")); return null }
        if (account.role == "GUARDIAN") {
            respond(HttpStatusCode.Forbidden, mapOf("error" to "guardian accounts cannot access learner/teacher content features"))
            return null
        }
        val entitled = AccessGate.checkAccess(account.role, account.createdAt, account.subscriptionExpiresAt, studentPriceKes, teacherPriceKes)
        if (!entitled) {
            respond(HttpStatusCode.PaymentRequired, mapOf("error" to "your free trial has ended — subscribe to keep using this feature"))
            return null
        }
        return account
    }

    fun ApplicationCall.canAccessSubject(account: UserAccount, grade: String, subject: String): Boolean {
        if (account.role in setOf("TEACHER", "MODERATOR", "ADMIN")) return true
        if (account.role != "LEARNER") return false
        val profileId = account.learnerProfileId ?: return false
        val profile = profiles.get(profileId) ?: return false
        if (profile.grade != grade) return false
        if (!SeniorSchoolCurriculum.isSeniorSchool(grade)) return true
        if (profile.pathway.isNullOrBlank()) return false
        val profileUuid = runCatching { UUID.fromString(profileId) }.getOrNull() ?: return false
        val selectedIds = org.jetbrains.exposed.sql.transactions.transaction {
            LearnerPathwaySubjectsTable.selectAll()
                .where { LearnerPathwaySubjectsTable.learnerProfileId eq profileUuid }
                .map { it[LearnerPathwaySubjectsTable.subjectId] }
                .toSet()
        }
        val selectedPathway = runCatching { SeniorSchoolPathway.valueOf(profile.pathway.orEmpty()) }.getOrNull() ?: return false
        val allowedIds = SeniorSchoolCurriculum.coreSubjectsFor(selectedPathway).map { it.id }.toSet() + selectedIds
        return SeniorSchoolCurriculum.allSubjects().any {
            it.id in allowedIds && (it.id.equals(subject, true) || it.name.equals(subject, true))
        }
    }

    fun ApplicationCall.accessibleCurriculumUnits(account: UserAccount, requestedGrade: String?): List<co.tusome.cbe.domain.model.CurriculumUnit> {
        val all = corpus.loadAll()
        if (account.role in setOf("TEACHER", "MODERATOR", "ADMIN")) {
            return all.filter { requestedGrade == null || it.grade == requestedGrade }
        }
        if (account.role != "LEARNER") return emptyList()

        val profileId = account.learnerProfileId ?: return emptyList()
        val profile = profiles.get(profileId) ?: return emptyList()
        if (requestedGrade != null && requestedGrade != profile.grade) return emptyList()

        val gradeUnits = all.filter { it.grade == profile.grade }
        if (!SeniorSchoolCurriculum.isSeniorSchool(profile.grade)) return gradeUnits

        val pathway = profile.pathway ?: return emptyList()
        val profileUuid = runCatching { UUID.fromString(profileId) }.getOrNull() ?: return emptyList()
        val selectedIds = org.jetbrains.exposed.sql.transactions.transaction {
            LearnerPathwaySubjectsTable.selectAll()
                .where { LearnerPathwaySubjectsTable.learnerProfileId eq profileUuid }
                .map { it[LearnerPathwaySubjectsTable.subjectId] }
                .toSet()
        }
        val selectedNames = SeniorSchoolCurriculum.allSubjects()
            .filter { it.id in selectedIds }
            .map { it.name.lowercase() }
            .toSet()

        return gradeUnits.filter { unit ->
            unit.seniorSchoolCompulsoryCore ||
                (unit.seniorSchoolPathway == pathway && unit.learningArea.lowercase() in selectedNames)
        }
    }

    routing {
        route("/v1") {

            route("/auth") {
                post("/signup") {
                    if (!rateLimiter.tryAcquire(call.request.origin.remoteHost)) {
                        return@post call.respond(HttpStatusCode.TooManyRequests, mapOf("error" to "Too many attempts — try again in a few minutes"))
                    }
                    val req = call.receive<SignupRequest>()
                    val requestedGrade = req.grade
                    if (req.role.uppercase() !in setOf("LEARNER", "TEACHER", "GUARDIAN")) {
                        return@post call.respond(HttpStatusCode.Forbidden, mapOf("error" to "cannot self-register privileged role"))
                    }
                    if (req.role.equals("LEARNER", ignoreCase = true)) {
                        if (req.displayHandle.isBlank() || req.displayHandle.length > 100) {
                            return@post call.respond(HttpStatusCode.BadRequest, mapOf("error" to "displayHandle must contain 1 to 100 characters"))
                        }
                        if (requestedGrade != null && !isSupportedLearnerGrade(requestedGrade)) {
                            return@post call.respond(HttpStatusCode.BadRequest, mapOf("error" to "unsupported learner grade"))
                        }
                    }
                    val learnerProfileId = if (req.role.equals("LEARNER", ignoreCase = true)) UUID.randomUUID().toString() else null

                    auth.signup(req.email, req.password, req.role, learnerProfileId, req.displayHandle).fold(
                        onSuccess = { (account, session) ->
                            if (learnerProfileId != null && requestedGrade != null) {
                                profiles.put(learnerProfileId, LearnerProfileDto(learnerProfileId, req.displayHandle.trim(), requestedGrade, "en"))
                            }
                            auditLogs.append(account.userId, account.role, "SIGNUP", account.userId)
                            call.respond(AuthResponse(session.token, account.userId, account.role, account.learnerProfileId))
                        },
                        onFailure = { call.respond(HttpStatusCode.BadRequest, mapOf("error" to it.message)) }
                    )
                }
                post("/phone/otp") {
                    if (!phoneOtpRateLimiter.tryAcquire(call.request.origin.remoteHost)) {
                        return@post call.respond(HttpStatusCode.TooManyRequests, mapOf("error" to "Too many verification requests. Try again later."))
                    }
                    val req = call.receive<PhoneOtpRequest>()
                    val normalizedPhone = try {
                        PhoneRegistrationService.normalizePhoneNumber(req.phoneNumber)
                    } catch (error: IllegalArgumentException) {
                        return@post call.respond(HttpStatusCode.BadRequest, mapOf("error" to (error.message ?: "Invalid phone number")))
                    }
                    if (!phoneOtpDestinationRateLimiter.tryAcquire(normalizedPhone)) {
                        return@post call.respond(HttpStatusCode.TooManyRequests, mapOf("error" to "Too many verification messages requested for this number. Try again later."))
                    }
                    try {
                        val challenge = phoneRegistration.requestOtp(
                            rawPhoneNumber = req.phoneNumber,
                            displayName = req.displayName,
                            password = req.password,
                            grade = req.grade
                        )
                        call.respond(PhoneOtpResponse(
                            challengeId = challenge.challengeId,
                            expiresInSeconds = challenge.expiresInSeconds,
                            resendAvailableInSeconds = challenge.resendAvailableInSeconds
                        ))
                    } catch (error: IllegalArgumentException) {
                        call.respond(HttpStatusCode.BadRequest, mapOf("error" to (error.message ?: "Invalid registration details")))
                    } catch (error: Throwable) {
                        this@module.log.error("Phone OTP delivery failed", error)
                        call.respond(HttpStatusCode.ServiceUnavailable, mapOf("error" to "Phone registration is temporarily unavailable"))
                    }
                }
                post("/phone/verify") {
                    if (!rateLimiter.tryAcquire(call.request.origin.remoteHost)) {
                        return@post call.respond(HttpStatusCode.TooManyRequests, mapOf("error" to "Too many verification attempts. Try again later."))
                    }
                    val req = call.receive<VerifyPhoneOtpRequest>()
                    val verified = try {
                        phoneRegistration.verifyOtp(req.challengeId, req.otp)
                    } catch (error: IllegalArgumentException) {
                        return@post call.respond(HttpStatusCode.BadRequest, mapOf("error" to (error.message ?: "Phone verification failed")))
                    }
                    val learnerProfileId = UUID.randomUUID().toString()
                    auth.signupWithVerifiedPhone(
                        phoneNumber = verified.phoneNumber,
                        passwordHash = verified.passwordHash,
                        learnerProfileId = learnerProfileId,
                        displayName = verified.displayName
                    ).fold(
                        onSuccess = { (account, session) ->
                            verified.grade?.let { grade ->
                                profiles.put(
                                    learnerProfileId,
                                    LearnerProfileDto(learnerProfileId, verified.displayName, grade, "en")
                                )
                            }
                            auditLogs.append(account.userId, account.role, "PHONE_SIGNUP", account.userId)
                            call.respond(AuthResponse(session.token, account.userId, account.role, account.learnerProfileId))
                        },
                        onFailure = { call.respond(HttpStatusCode.BadRequest, mapOf("error" to (it.message ?: "Account registration failed"))) }
                    )
                }
                post("/login") {
                    if (!rateLimiter.tryAcquire(call.request.origin.remoteHost)) {
                        return@post call.respond(HttpStatusCode.TooManyRequests, mapOf("error" to "Too many attempts — try again in a few minutes"))
                    }
                    val req = call.receive<LoginRequest>()
                    auth.login(req.email, req.password).fold(
                        onSuccess = { (account, session) ->
                            call.respond(AuthResponse(session.token, account.userId, account.role, account.learnerProfileId))
                        },
                        onFailure = { call.respond(HttpStatusCode.Unauthorized, mapOf("error" to it.message)) }
                    )
                }
                get("/me") {
                    val account = call.callerAccount()
                        ?: return@get call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    val profile = account.learnerProfileId?.let { profiles.get(it) }
                    val electiveSubjects = account.learnerProfileId
                        ?.let { runCatching { UUID.fromString(it) }.getOrNull() }
                        ?.let { profileUuid ->
                            org.jetbrains.exposed.sql.transactions.transaction {
                                LearnerPathwaySubjectsTable.selectAll()
                                    .where { LearnerPathwaySubjectsTable.learnerProfileId eq profileUuid }
                                    .map { it[LearnerPathwaySubjectsTable.subjectId] }
                            }
                        }
                        .orEmpty()
                    call.respond(
                        AuthProfileSummary(
                            userId = account.userId,
                            email = account.email,
                            role = account.role,
                            phoneNumber = account.phoneNumber,
                            learnerProfileId = account.learnerProfileId,
                            displayHandle = profile?.displayHandle ?: account.displayName.ifBlank { account.email.substringBefore("@").ifBlank { account.phoneNumber.orEmpty() } },
                            grade = profile?.grade,
                            language = profile?.language ?: "en",
                            pathway = profile?.pathway,
                            electiveSubjects = electiveSubjects
                        )
                    )
                }
                post("/logout") {
                    call.bearerToken()?.let { auth.revokeSession(it) }
                    call.respond(SimpleStatusResponse(ok = true, message = "Signed out"))
                }
                post("/forgot-password") {
                    if (!rateLimiter.tryAcquire(call.request.origin.remoteHost)) {
                        return@post call.respond(HttpStatusCode.TooManyRequests, mapOf("error" to "Too many attempts — try again shortly"))
                    }
                    val req = call.receive<ForgotPasswordRequest>()
                    val account = users.findByEmail(req.email.trim().lowercase())
                    if (account != null && account.passwordHash.isNotBlank()) {
                        val token = UUID.randomUUID().toString()
                        passwordResets.put(
                            token,
                            PasswordResetRecord(
                                token = token,
                                userId = account.userId,
                                expiresAt = System.currentTimeMillis() + 30 * 60 * 1000L,
                                used = false
                            )
                        )
                    }
                    call.respond(
                        ForgotPasswordResponse(
                            accepted = true,
                            message = "If an account exists for that email, recovery instructions have been issued."
                        )
                    )
                }
                post("/reset-password") {
                    if (!rateLimiter.tryAcquire(call.request.origin.remoteHost)) {
                        return@post call.respond(HttpStatusCode.TooManyRequests, mapOf("error" to "Too many attempts"))
                    }
                    val req = call.receive<ResetPasswordRequest>()
                    val record = passwordResets.get(req.token.trim())
                    if (record == null || record.used || record.expiresAt < System.currentTimeMillis()) {
                        return@post call.respond(HttpStatusCode.BadRequest, mapOf("error" to "Invalid or expired reset token"))
                    }
                    auth.forceSetPassword(record.userId, req.newPassword).fold(
                        onSuccess = {
                            passwordResets.put(record.token, record.copy(used = true))
                            auditLogs.append(record.userId, "USER", "PASSWORD_RESET", record.userId)
                            call.respond(SimpleStatusResponse(ok = true, message = "Password updated. Sign in with your new password."))
                        },
                        onFailure = { call.respond(HttpStatusCode.BadRequest, mapOf("error" to it.message)) }
                    )
                }
                post("/change-password") {
                    val account = call.callerAccount()
                        ?: return@post call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    val req = call.receive<ChangePasswordRequest>()
                    auth.changePassword(account.userId, req.currentPassword, req.newPassword, call.bearerToken()).fold(
                        onSuccess = {
                            auditLogs.append(account.userId, account.role, "PASSWORD_CHANGE", account.userId)
                            call.respond(SimpleStatusResponse(ok = true, message = "Password updated"))
                        },
                        onFailure = { call.respond(HttpStatusCode.BadRequest, mapOf("error" to (it.message ?: "Could not change password"))) }
                    )
                }
                get("/sessions") {
                    val account = call.callerAccount()
                        ?: return@get call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    val current = call.bearerToken()
                    val list = auth.listUserSessions(account.userId).map {
                        ActiveSessionDto(
                            tokenPrefix = it.token.take(8),
                            createdAtMillis = it.createdAtMillis,
                            isCurrent = it.token == current
                        )
                    }
                    call.respond(list)
                }
                post("/sessions/revoke") {
                    val account = call.callerAccount()
                        ?: return@post call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    val req = call.receive<RevokeSessionRequest>()
                    auth.listUserSessions(account.userId)
                        .filter { it.token.startsWith(req.tokenPrefix) }
                        .forEach { auth.revokeSession(it.token) }
                    call.respond(SimpleStatusResponse(ok = true, message = "Session revoked"))
                }
            }

            route("/account") {
                get("/export") {
                    val account = call.callerAccount()
                        ?: return@get call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    val completed = account.learnerProfileId?.let { syncedEvents.completedUnitIds(it) } ?: emptyList()
                    val examsCount = account.learnerProfileId?.let { id -> exams.all().count { it.learnerProfileId == id } } ?: 0
                    call.respond(
                        AccountExportResponse(
                            userId = account.userId,
                            email = account.email,
                            role = account.role,
                            learnerProfileId = account.learnerProfileId,
                            exportedAt = System.currentTimeMillis(),
                            completedLessons = completed,
                            examResultsCount = examsCount
                        )
                    )
                }
                delete {
                    val account = call.callerAccount()
                        ?: return@delete call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    auth.revokeOtherSessions(account.userId, null)
                    call.bearerToken()?.let { auth.revokeSession(it) }
                    val hasPayments = transactions.findByAccount(account.userId).isNotEmpty()
                    if (hasPayments) {
                        // Financial audit retention policy: anonymize PII on users row instead of violating ON DELETE RESTRICT
                        users.put(
                            account.userId,
                            account.copy(email = "deleted-${account.userId}@deleted.invalid", passwordHash = "")
                        )
                    } else {
                        users.delete(account.userId)
                        account.learnerProfileId?.let { profiles.delete(it) }
                    }
                    auditLogs.append(null, account.role, "ACCOUNT_DELETED", account.userId)
                    call.respond(SimpleStatusResponse(ok = true, message = "Account deletion processed"))
                }
            }

            route("/curriculum") {
                get("/units") {
                    val account = call.callerAccount()
                        ?: return@get call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    val grade = call.request.queryParameters["grade"]
                    val subject = call.request.queryParameters["subject"]
                    val filtered = call.accessibleCurriculumUnits(account, grade)
                        .filter { subject == null || it.learningArea.equals(subject, ignoreCase = true) }
                    call.respond(filtered)
                }
            }

            route("/sync") {
                post("/events") {
                    val account = call.callerAccount()
                        ?: return@post call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    if (account.role != "LEARNER" || account.learnerProfileId == null) {
                        return@post call.respond(HttpStatusCode.Forbidden, mapOf("error" to "learner account required"))
                    }
                    val req = call.receive<SyncEventsRequest>()
                    if (req.events.size > 100) {
                        return@post call.respond(HttpStatusCode.PayloadTooLarge, mapOf("error" to "sync batch exceeds 100 events"))
                    }
                    val accepted = mutableListOf<String>()
                    val skipped = mutableListOf<String>()
                    for (event in req.events) {
                        if (account.learnerProfileId != event.learnerProfileId) continue
                        if (event.eventId.isBlank() || event.eventId.length > 120 || event.createdAt > System.currentTimeMillis()) continue
                        val unitId = event.unitId
                        if (unitId != null) {
                            val unit = corpus.byUnitId(unitId) ?: continue
                            if (unit !in call.accessibleCurriculumUnits(account, unit.grade)) continue
                        }
                        if (event.eventType != "LESSON_COMPLETION" || unitId == null) continue
                        val inserted = syncedEvents.recordIfNew(event.eventId, event.learnerProfileId, event.eventType, unitId)
                        if (inserted) {
                            accepted += event.eventId
                        } else {
                            skipped += event.eventId
                        }
                    }
                    call.respond(SyncEventsResponse(acceptedEventIds = accepted, skippedDuplicateIds = skipped))
                }
            }

            route("/tutor") {
                post("/turn") {
                    val account = call.requireActiveSubscription() ?: return@post
                    if (!tutorRateLimiter.tryAcquire(account.userId)) {
                        return@post call.respond(HttpStatusCode.TooManyRequests, mapOf("error" to "slow down a little and try again"))
                    }
                    val req = call.receive<TutorTurnRequest>()
                    if (req.learnerMessage.length > TutorService.MAX_MESSAGE_CHARS) {
                        return@post call.respond(HttpStatusCode.PayloadTooLarge, mapOf("error" to "message is too long"))
                    }
                    val unit = corpus.byUnitId(req.unitId)
                        ?: return@post call.respond(HttpStatusCode.NotFound, mapOf("error" to "unknown unitId"))
                    if (unit !in call.accessibleCurriculumUnits(account, unit.grade)) {
                        return@post call.respond(HttpStatusCode.Forbidden, mapOf("error" to "curriculum unit is not available to this learner"))
                    }
                    val actualGrade = when (account.role) {
                        "LEARNER" -> account.learnerProfileId?.let { profiles.get(it)?.grade }
                            ?: return@post call.respond(HttpStatusCode.Forbidden, mapOf("error" to "learner profile is required"))
                        "TEACHER" -> req.learnerGrade
                        else -> return@post call.respond(HttpStatusCode.Forbidden, mapOf("error" to "tutor access denied"))
                    }
                    if (actualGrade != unit.grade) {
                        return@post call.respond(HttpStatusCode.Forbidden, mapOf("error" to "requested grade does not match curriculum unit"))
                    }
                    val band = runCatching { DifficultyBand.valueOf(req.difficultyBand) }.getOrDefault(DifficultyBand.MEETING)
                    val reply = tutorService.reply(
                        unit = unit, grade = actualGrade, learnerMessage = req.learnerMessage,
                        recentTurns = req.recentTurns, band = band, language = req.language,
                        hasAttachedImage = req.attachedImageBase64 != null
                    )
                    call.respond(
                        TutorTurnResponse(
                            reply = reply.text,
                            suggestedFollowUps = listOf("Show me a worked example", "Give me a hint", "Practice this topic"),
                            flaggedForReview = reply.flaggedForReview,
                            explanation = reply.text,
                            workedExample = unit.tutorGrounding.workedExampleTemplates.firstOrNull(),
                            checkQuestion = unit.keyInquiryQuestions.firstOrNull(),
                            hint = unit.tutorGrounding.commonMisconceptions.firstOrNull(),
                            nextStep = unit.learningOutcomes.firstOrNull(),
                            sourceCitation = "${unit.provenance.sourceTitle} (${unit.provenance.publisher}, pp. ${unit.provenance.pageRange})",
                            isLiveAi = (tutorLlm != null && !reply.flaggedForReview)
                        )
                    )
                }
                post("/feedback") {
                    val account = call.callerAccount()
                        ?: return@post call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    val req = call.receive<TutorFeedbackRequest>()
                    val unit = corpus.byUnitId(req.unitId)
                        ?: return@post call.respond(HttpStatusCode.NotFound, mapOf("error" to "unknown unitId"))
                    if (unit !in call.accessibleCurriculumUnits(account, unit.grade)) {
                        return@post call.respond(HttpStatusCode.Forbidden, mapOf("error" to "curriculum unit is not available to this account"))
                    }
                    if (req.rating.isBlank() || req.rating.length > 30 || req.comment.length > 2000) {
                        return@post call.respond(HttpStatusCode.BadRequest, mapOf("error" to "invalid feedback"))
                    }
                    tutorFeedback.record(req.unitId, req.rating, req.reportUnsafe, req.comment)
                    call.respond(SimpleStatusResponse(ok = true, message = "Feedback recorded"))
                }
                post("/exercise") {
                    val account = call.requireActiveSubscription() ?: return@post
                    val req = call.receive<ExerciseRequest>()
                    val unit = corpus.byUnitId(req.unitId)
                        ?: return@post call.respond(HttpStatusCode.NotFound, mapOf("error" to "unknown unitId"))
                    if (unit !in call.accessibleCurriculumUnits(account, unit.grade)) {
                        return@post call.respond(HttpStatusCode.Forbidden, mapOf("error" to "curriculum unit is not available to this learner"))
                    }
                    val band = runCatching { DifficultyBand.valueOf(req.difficultyBand) }.getOrDefault(DifficultyBand.MEETING)
                    call.respond(ExerciseResponse(ExerciseGenerator.generate(unit, band, req.count)))
                }
                post("/exercise/answer") {
                    val req = call.receive<ExerciseAnswerRequest>()
                    if (!call.requireLearnerOwnership(req.learnerProfileId)) return@post
                    if (call.requireActiveSubscription() == null) return@post
                    val account = call.callerAccount() ?: return@post call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    val unit = corpus.byUnitId(req.unitId)
                        ?: return@post call.respond(HttpStatusCode.NotFound, mapOf("error" to "unknown unitId"))
                    if (unit !in call.accessibleCurriculumUnits(account, unit.grade)) {
                        return@post call.respond(HttpStatusCode.Forbidden, mapOf("error" to "curriculum unit is not available to this learner"))
                    }
                    val feedback = ExerciseGenerator.checkAnswer(req.question, req.learnerAnswerText, unit)
                    gamification.recordActivity(req.learnerProfileId, "exercise", feedback.correct)
                    call.respond(ExerciseAnswerResponse(feedback.correct, feedback.message))
                }
            }

            route("/discussions") {
                get("/{grade}/threads") {
                    val grade = call.parameters["grade"]!!
                    val account = call.callerAccount()
                        ?: return@get call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    if (account.role !in setOf("LEARNER", "TEACHER", "MODERATOR", "ADMIN")) {
                        return@get call.respond(HttpStatusCode.Forbidden, mapOf("error" to "discussion access denied"))
                    }
                    val subject = call.request.queryParameters["subject"]
                    val result = threads.all().filter {
                        it.grade == grade &&
                            (subject == null || it.subject.equals(subject, ignoreCase = true)) &&
                            call.canAccessSubject(account, it.grade, it.subject)
                    }
                    call.respond(result)
                }
                post("/{grade}/threads") {
                    val grade = call.parameters["grade"]!!
                    val account = call.requireActiveSubscription() ?: return@post
                    if (!discussionWriteRateLimiter.tryAcquire(account.userId)) {
                        return@post call.respond(HttpStatusCode.TooManyRequests, mapOf("error" to "discussion write limit reached"))
                    }
                    val req = call.receive<CreateThreadRequest>()
                    if (!call.canAccessSubject(account, grade, req.subject)) {
                        return@post call.respond(HttpStatusCode.Forbidden, mapOf("error" to "subject is not available to this learner"))
                    }
                    if (req.title.isBlank() || req.title.length > 200 || req.openingMessage.isBlank() || req.openingMessage.length > 5000) {
                        return@post call.respond(HttpStatusCode.BadRequest, mapOf("error" to "invalid discussion content"))
                    }
                    val titleModeration = ModerationFilter.review(req.title)
                    if (titleModeration.status != "approved") {
                        return@post call.respond(HttpStatusCode.UnprocessableEntity, mapOf("error" to "discussion title requires moderation"))
                    }
                    val handle = account.learnerProfileId?.let { profiles.get(it)?.displayHandle } ?: "Anonymous"
                    val threadId = UUID.randomUUID().toString()
                    val thread = DiscussionThread(threadId, grade, req.subject, req.title.trim(), handle, messageCount = 1, createdAt = System.currentTimeMillis())
                    threads.put(threadId, thread)
                    val moderation = ModerationFilter.review(req.openingMessage)
                    val messageId = UUID.randomUUID().toString()
                    messages.put(messageId, DiscussionMessage(messageId, threadId, handle, req.openingMessage.trim(), System.currentTimeMillis(), moderation.status))
                    call.respond(thread)
                }
                get("/threads/{threadId}/messages") {
                    val threadId = call.parameters["threadId"]!!
                    val account = call.callerAccount()
                        ?: return@get call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    val thread = threads.get(threadId) ?: return@get call.respond(HttpStatusCode.NotFound, mapOf("error" to "thread not found"))
                    if (!call.canAccessSubject(account, thread.grade, thread.subject)) {
                        return@get call.respond(HttpStatusCode.Forbidden, mapOf("error" to "discussion is not available to this learner"))
                    }
                    call.respond(messages.all().filter { it.threadId == threadId && it.moderationStatus == "approved" })
                }
                post("/threads/{threadId}/messages") {
                    val threadId = call.parameters["threadId"]!!
                    val account = call.requireActiveSubscription() ?: return@post
                    if (!discussionWriteRateLimiter.tryAcquire(account.userId)) {
                        return@post call.respond(HttpStatusCode.TooManyRequests, mapOf("error" to "discussion write limit reached"))
                    }
                    val thread = threads.get(threadId) ?: return@post call.respond(HttpStatusCode.NotFound, mapOf("error" to "thread not found"))
                    if (!call.canAccessSubject(account, thread.grade, thread.subject)) {
                        return@post call.respond(HttpStatusCode.Forbidden, mapOf("error" to "discussion is not available to this learner"))
                    }
                    val req = call.receive<PostMessageRequest>()
                    if (req.text.isBlank() || req.text.length > 5000) {
                        return@post call.respond(HttpStatusCode.BadRequest, mapOf("error" to "invalid message content"))
                    }
                    val handle = account.learnerProfileId?.let { profiles.get(it)?.displayHandle } ?: "Anonymous"
                    val moderation = ModerationFilter.review(req.text)
                    val messageId = UUID.randomUUID().toString()
                    val message = DiscussionMessage(messageId, threadId, handle, req.text.trim(), System.currentTimeMillis(), moderation.status)
                    messages.put(messageId, message)
                    threads.put(threadId, thread.copy(messageCount = thread.messageCount + 1))
                    account.learnerProfileId?.let { messageAuthors.put(messageId, MessageAuthor(messageId, it)) }
                    call.respond(message)
                }
                post("/messages/{messageId}/report") {
                    val account = call.callerAccount()
                        ?: return@post call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    if (!discussionReportRateLimiter.tryAcquire(account.userId)) {
                        return@post call.respond(HttpStatusCode.TooManyRequests, mapOf("error" to "report limit reached"))
                    }
                    val messageId = call.parameters["messageId"]!!
                    call.receive<ReportRequest>()
                    val message = messages.get(messageId) ?: return@post call.respond(HttpStatusCode.NotFound, mapOf("error" to "message not found"))
                    val thread = threads.get(message.threadId) ?: return@post call.respond(HttpStatusCode.NotFound, mapOf("error" to "thread not found"))
                    if (!call.canAccessSubject(account, thread.grade, thread.subject)) {
                        return@post call.respond(HttpStatusCode.Forbidden, mapOf("error" to "discussion is not available to this account"))
                    }
                    messages.put(messageId, message.copy(moderationStatus = "pending"))
                    call.respond(ReportResponse(received = true, referenceId = UUID.randomUUID().toString()))
                }
            }

            route("/moderation") {
                get("/{grade}/pending") {
                    val account = call.callerAccount()
                        ?: return@get call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    if (account.role !in setOf("MODERATOR", "ADMIN")) {
                        return@get call.respond(HttpStatusCode.Forbidden, mapOf("error" to "moderator role required"))
                    }
                    val grade = call.parameters["grade"]!!
                    val threadIdsForGrade = threads.all().filter { it.grade == grade }.map { it.threadId }.toSet()
                    val pending = messages.all().filter { it.threadId in threadIdsForGrade && it.moderationStatus == "pending" }
                    call.respond(pending)
                }
                get("/{grade}/history") {
                    val account = call.callerAccount()
                        ?: return@get call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    if (account.role !in setOf("MODERATOR", "ADMIN")) {
                        return@get call.respond(HttpStatusCode.Forbidden, mapOf("error" to "moderator role required"))
                    }
                    val grade = call.parameters["grade"]!!
                    val threadIdsForGrade = threads.all().filter { it.grade == grade }.map { it.threadId }.toSet()
                    val resolved = messages.all().filter { it.threadId in threadIdsForGrade && it.moderationStatus != "pending" }
                    call.respond(resolved)
                }
                post("/messages/{messageId}/approve") {
                    val account = call.callerAccount()
                        ?: return@post call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    if (account.role !in setOf("MODERATOR", "ADMIN")) {
                        return@post call.respond(HttpStatusCode.Forbidden, mapOf("error" to "moderator role required"))
                    }
                    val messageId = call.parameters["messageId"]!!
                    val message = messages.get(messageId) ?: return@post call.respond(HttpStatusCode.NotFound)
                    if (threads.get(message.threadId) == null) return@post call.respond(HttpStatusCode.NotFound)
                    val approved = message.copy(moderationStatus = "approved")
                    messages.put(messageId, approved)
                    auditLogs.append(account.userId, account.role, "MODERATE_APPROVE", messageId)
                    messageAuthors.get(messageId)?.learnerProfileId?.let {
                        gamification.recordActivity(it, "discussion_post_approved", true)
                    }
                    call.respond(approved)
                }
                post("/messages/{messageId}/reject") {
                    val account = call.callerAccount()
                        ?: return@post call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    if (account.role !in setOf("MODERATOR", "ADMIN")) {
                        return@post call.respond(HttpStatusCode.Forbidden, mapOf("error" to "moderator role required"))
                    }
                    val messageId = call.parameters["messageId"]!!
                    val message = messages.get(messageId) ?: return@post call.respond(HttpStatusCode.NotFound)
                    if (threads.get(message.threadId) == null) return@post call.respond(HttpStatusCode.NotFound)
                    val rejected = message.copy(moderationStatus = "removed")
                    messages.put(messageId, rejected)
                    auditLogs.append(account.userId, account.role, "MODERATE_REJECT", messageId)
                    call.respond(rejected)
                }
            }

            route("/exams") {
                post("/challenge/start") {
                    val req = call.receive<StartExamRequest>()
                    if (!call.requireLearnerOwnership(req.learnerProfileId)) return@post
                    if (call.requireActiveSubscription() == null) return@post
                    val account = call.callerAccount() ?: return@post call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    val units = call.accessibleCurriculumUnits(account, req.grade)
                    if (units.isEmpty()) {
                        return@post call.respond(HttpStatusCode.UnprocessableEntity, mapOf("error" to "no approved content for this grade yet"))
                    }
                    val examId = UUID.randomUUID().toString()
                    val questions = units.map { unit ->
                        ExamQuestionItem(
                            questionId = UUID.randomUUID().toString(), subject = unit.learningArea, unitId = unit.unitId,
                            prompt = unit.keyInquiryQuestions.firstOrNull() ?: "Explain what you know about ${unit.subStrand.title}."
                        )
                    }
                    val exam = ChallengeExam(examId, req.grade, units.map { it.learningArea }.distinct(), questions, timeLimitMinutes = questions.size * 5)
                    exams.put(examId, StoredExam(exam, req.learnerProfileId, req.term, answers = emptyMap()))
                    call.respond(exam)
                }
                post("/challenge/{examId}/answer") {
                    val examId = call.parameters["examId"]!!
                    val req = call.receive<SubmitAnswerRequest>()
                    val stored = exams.get(examId) ?: return@post call.respond(HttpStatusCode.NotFound)
                    if (!call.requireLearnerOwnership(stored.learnerProfileId)) return@post
                    if (examResults.get(examId) != null) {
                        return@post call.respond(HttpStatusCode.Conflict, mapOf("error" to "exam already submitted"))
                    }
                    val question = stored.exam.questions.firstOrNull { it.questionId == req.questionId }
                        ?: return@post call.respond(HttpStatusCode.BadRequest, mapOf("error" to "question does not belong to this exam"))
                    val account = call.callerAccount()
                        ?: return@post call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    val availableUnits = call.accessibleCurriculumUnits(account, stored.exam.grade)
                    if (availableUnits.none { it.unitId == question.unitId }) {
                        return@post call.respond(HttpStatusCode.Gone, mapOf("error" to "exam content is no longer available"))
                    }
                    exams.put(examId, stored.copy(answers = stored.answers + (req.questionId to req.learnerAnswerText)))
                    call.respond(AnswerReceipt(req.questionId, received = true))
                }
                post("/challenge/{examId}/submit") {
                    val examId = call.parameters["examId"]!!
                    val stored = exams.get(examId) ?: return@post call.respond(HttpStatusCode.NotFound)
                    if (!call.requireLearnerOwnership(stored.learnerProfileId)) return@post
                    examResults.get(examId)?.let { return@post call.respond(it) }
                    val account = call.callerAccount()
                        ?: return@post call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    val availableUnits = call.accessibleCurriculumUnits(account, stored.exam.grade).associateBy { it.unitId }
                    if (stored.exam.questions.any { it.unitId !in availableUnits }) {
                        return@post call.respond(HttpStatusCode.Gone, mapOf("error" to "exam content is no longer available"))
                    }

                    val bySubject = stored.exam.questions.groupBy { it.subject }
                    val subjectResults = bySubject.map { (_, questions) ->
                        val unit = availableUnits.getValue(questions.first().unitId)
                        val answers = questions.mapNotNull { stored.answers[it.questionId] }
                        ExamGrader.gradeSubjectAnswers(unit, answers.ifEmpty { listOf("") })
                    }
                    val bandOrder = listOf("BELOW", "APPROACHING", "MEETING", "EXCEEDING")
                    val overallBand = bandOrder[subjectResults.map { bandOrder.indexOf(it.overallBand) }.average().toInt().coerceIn(0, 3)]
                    val overallPercent = (subjectResults.map { bandOrder.indexOf(it.overallBand) }.average() / 3.0 * 100).toFloat()

                    val result = ExamResult(examId, overallBand, overallPercent, subjectResults, reportAvailable = true)
                    examResults.put(examId, result)
                    gamification.recordActivity(stored.learnerProfileId, "exam_completed", true)
                    call.respond(result)
                }
                get("/challenge/{examId}/result") {
                    val examId = call.parameters["examId"]!!
                    val stored = exams.get(examId) ?: return@get call.respond(HttpStatusCode.NotFound)
                    if (!call.requireLearnerOwnership(stored.learnerProfileId)) return@get
                    val result = examResults.get(examId) ?: return@get call.respond(HttpStatusCode.NotFound)
                    val rankInfo = computeRank(examResults, exams, examId)
                    call.respond(result.copy(rankThisTerm = rankInfo?.first, totalLearnersRanked = rankInfo?.second))
                }
                get("/challenge/{examId}/report") {
                    val examId = call.parameters["examId"]!!
                    val stored = exams.get(examId) ?: return@get call.respond(HttpStatusCode.NotFound)
                    if (!call.requireLearnerOwnership(stored.learnerProfileId)) return@get
                    call.respond(ReportDownloadResponse(url = "", expiresAt = 0))
                }
                get("/leaderboard/{grade}") {
                    val grade = call.parameters["grade"]!!
                    val account = call.callerAccount()
                        ?: return@get call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    if (account.role !in setOf("LEARNER", "TEACHER", "MODERATOR", "ADMIN")) {
                        return@get call.respond(HttpStatusCode.Forbidden, mapOf("error" to "leaderboard access denied"))
                    }
                    val callerGrade = account.learnerProfileId?.let { profiles.get(it)?.grade }
                    if (account.role == "LEARNER" && (callerGrade == null || callerGrade != grade)) {
                        return@get call.respond(HttpStatusCode.Forbidden, mapOf("error" to "not your grade's leaderboard"))
                    }
                    val term = call.request.queryParameters["term"] ?: ""
                    val viewerLearnerProfileId = account.learnerProfileId
                    val gradeExamIds = exams.all().filter { it.exam.grade == grade && it.term == term }.map { it.exam.examId }
                    val entries = gradeExamIds.mapNotNull { examId -> examResults.get(examId)?.let { examId to it } }
                        .sortedByDescending { it.second.overallScorePercent }
                        .mapIndexed { index, (examId, result) ->
                            val storedExam = exams.get(examId)!!
                            val handle = profiles.get(storedExam.learnerProfileId)?.displayHandle ?: "Learner"
                            LeaderboardEntry(
                                rank = index + 1, displayHandle = handle, scorePercent = result.overallScorePercent,
                                band = result.overallBand, isCurrentLearner = storedExam.learnerProfileId == viewerLearnerProfileId
                            )
                        }
                    call.respond(Leaderboard(grade, term, entries, visibilityScope = "grade"))
                }
            }

            route("/gamification") {
                get("/{learnerProfileId}") {
                    val id = call.parameters["learnerProfileId"]!!
                    if (!call.requireLearnerOwnership(id)) return@get
                    val record = gamification.get(id)
                    call.respond(LearnerGamificationStateDto(id, record.totalPoints, record.currentStreakDays, record.longestStreakDays, record.earnedBadgeIds))
                }
                post("/activity") {
                    val req = call.receive<RecordActivityRequest>()
                    if (!call.requireLearnerOwnership(req.learnerProfileId)) return@post
                    val record = gamification.recordActivity(req.learnerProfileId, req.activityType, req.correct)
                    call.respond(LearnerGamificationStateDto(req.learnerProfileId, record.totalPoints, record.currentStreakDays, record.longestStreakDays, record.earnedBadgeIds))
                }
            }

            route("/profiles") {
                put("/me") {
                    val account = call.callerAccount()
                        ?: return@put call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    if (account.role != "LEARNER") {
                        return@put call.respond(HttpStatusCode.Forbidden, mapOf("error" to "learner account required"))
                    }
                    val id = account.learnerProfileId
                        ?: return@put call.respond(HttpStatusCode.Conflict, mapOf("error" to "learner profile is not provisioned"))
                    val req = call.receive<CreateProfileRequest>()
                    if (!isSupportedLearnerGrade(req.grade)) {
                        return@put call.respond(HttpStatusCode.BadRequest, mapOf("error" to "a supported learner grade is required"))
                    }
                    if (req.displayHandle.isBlank() || req.displayHandle.length > 100 || req.language !in setOf("en", "sw")) {
                        return@put call.respond(HttpStatusCode.BadRequest, mapOf("error" to "invalid learner profile details"))
                    }
                    val existing = profiles.get(id)
                    if (existing == null) {
                        profiles.put(id, LearnerProfileDto(id, req.displayHandle.trim(), req.grade, req.language))
                    } else {
                        return@put call.respond(HttpStatusCode.Conflict, mapOf("error" to "learner profile has already been completed"))
                    }
                    call.respond(profiles.get(id)!!)
                }
                get("/{id}") {
                    val id = call.parameters["id"]!!
                    if (!call.requireLearnerOwnership(id)) return@get
                    val existing = profiles.get(id) ?: return@get call.respond(HttpStatusCode.NotFound)
                    call.respond(existing)
                }
                post("/{id}/pathway") {
                    val id = call.parameters["id"]!!
                    if (!call.requireLearnerOwnership(id)) return@post
                    val req = call.receive<SelectPathwayRequest>()
                    val existing = profiles.get(id) ?: return@post call.respond(HttpStatusCode.NotFound)
                    val validationError = SeniorSchoolSelectionValidator.validate(
                        grade = existing.grade,
                        pathway = req.pathway,
                        electiveSubjectIds = req.electiveSubjects
                    )
                    if (validationError != null) {
                        return@post call.respond(HttpStatusCode.BadRequest, mapOf("error" to validationError))
                    }
                    val profileUuid = runCatching { UUID.fromString(id) }.getOrNull() ?: return@post call.respond(HttpStatusCode.BadRequest, mapOf("error" to "invalid profile id"))
                    val now = System.currentTimeMillis()

                    try {
                        org.jetbrains.exposed.sql.transactions.transaction {
                            LearnerProfilesTable.update({ LearnerProfilesTable.id eq profileUuid }) {
                                it[pathway] = req.pathway
                            }
                            val selectionUpdated = LearnerPathwaySelectionsTable.update({ LearnerPathwaySelectionsTable.learnerProfileId eq profileUuid }) {
                                it[pathway] = req.pathway
                                it[updatedAt] = now
                            }
                            if (selectionUpdated == 0) {
                                LearnerPathwaySelectionsTable.insert {
                                    it[learnerProfileId] = profileUuid
                                    it[pathway] = req.pathway
                                    it[createdAt] = now
                                    it[updatedAt] = now
                                }
                            }
                            LearnerPathwaySubjectsTable.deleteWhere { LearnerPathwaySubjectsTable.learnerProfileId eq profileUuid }
                            req.electiveSubjects.forEach { subId ->
                                LearnerPathwaySubjectsTable.insert {
                                    it[learnerProfileId] = profileUuid
                                    it[subjectId] = subId
                                    it[selectedAt] = now
                                }
                            }
                        }
                        val updated = existing.copy(pathway = req.pathway)
                        call.respond(updated)
                    } catch (_: Exception) {
                        call.respond(HttpStatusCode.InternalServerError, mapOf("error" to "pathway selection could not be saved"))
                    }
                }
            }

            route("/dashboard") {
                get("/{learnerProfileId}") {
                    val id = call.parameters["learnerProfileId"]!!
                    val account = call.callerAccount()
                    val isSelf = account?.let { it.role == "LEARNER" && it.learnerProfileId == id } == true
                    val isLinkedGuardian = account?.role == "GUARDIAN" &&
                            guardianLinks.all().any { it.guardianProfileId == account.userId && it.learnerProfileId == id && it.status == GuardianLink.APPROVED }
                    if (!isSelf && !isLinkedGuardian) {
                        return@get call.respond(HttpStatusCode.Forbidden, mapOf("error" to "not authorized for this learner's dashboard"))
                    }
                    if (isLinkedGuardian) {
                        val learnerAccount = users.findByLearnerProfileId(id)
                        val learnerEntitled = learnerAccount == null || AccessGate.checkAccess(
                            "LEARNER", learnerAccount.createdAt, learnerAccount.subscriptionExpiresAt, studentPriceKes, teacherPriceKes
                        )
                        if (!learnerEntitled) {
                            return@get call.respond(
                                HttpStatusCode.PaymentRequired,
                                mapOf("error" to "this learner's subscription has ended", "learnerProfileId" to id)
                            )
                        }
                    }
                    val profile = profiles.get(id) ?: return@get call.respond(HttpStatusCode.NotFound)
                    val learnerExamResults = exams.all().filter { it.learnerProfileId == id }
                        .mapNotNull { stored -> examResults.get(stored.exam.examId)?.let { stored.term to it } }
                    val completedUnitIds = syncedEvents.completedUnitIds(id).toSet()
                    val completedUnitsBySubject = corpus.forGrade(profile.grade)
                        .filter { it.unitId in completedUnitIds }
                        .groupingBy { it.learningArea }
                        .eachCount()
                    val latestSubjectResults = learnerExamResults.lastOrNull()?.second?.subjectResults.orEmpty()

                    call.respond(
                        DashboardSummary(
                            learnerProfileId = id,
                            grade = profile.grade,
                            overallProgressBand = learnerExamResults.lastOrNull()?.second?.overallBand ?: "NOT_ASSESSED",
                            subjectBreakdown = latestSubjectResults.map {
                                SubjectProgressSummary(
                                    subject = it.subject,
                                    band = it.overallBand,
                                    exercisesCompleted = completedUnitsBySubject[it.subject] ?: 0
                                )
                            },
                            recentExamResults = learnerExamResults.map { (term, result) ->
                                ExamResultSummary(result.examId, term, result.overallScorePercent, result.overallBand)
                            },
                            recommendedFocusAreas = latestSubjectResults
                                .filter { it.overallBand in listOf("BELOW", "APPROACHING") }
                                .map { it.subject },
                            completedLessonsCount = completedUnitIds.size
                        )
                    )
                }
                get("/{guardianProfileId}/learners") {
                    val guardianProfileId = call.parameters["guardianProfileId"]!!
                    val account = call.callerAccount()
                    if (account?.role != "GUARDIAN" || account.userId != guardianProfileId) {
                        return@get call.respond(HttpStatusCode.Forbidden, mapOf("error" to "not authorized as this guardian"))
                    }
                    val links = guardianLinks.all().filter { it.guardianProfileId == guardianProfileId && it.status == GuardianLink.APPROVED }
                    val summaries = links.mapNotNull { link ->
                        profiles.get(link.learnerProfileId)?.let { LinkedLearnerSummary(it.learnerProfileId, it.displayHandle, it.grade) }
                    }
                    call.respond(summaries)
                }
                get("/{guardianProfileId}/links") {
                    val guardianProfileId = call.parameters["guardianProfileId"]!!
                    val account = call.callerAccount()
                    if (account?.role != "GUARDIAN" || account.userId != guardianProfileId) {
                        return@get call.respond(HttpStatusCode.Forbidden, mapOf("error" to "not authorized as this guardian"))
                    }
                    val links = guardianLinks.all().filter { it.guardianProfileId == guardianProfileId }.mapNotNull { link ->
                        profiles.get(link.learnerProfileId)?.let { p ->
                            GuardianLinkSummary(
                                guardianProfileId = link.guardianProfileId,
                                learnerProfileId = link.learnerProfileId,
                                displayHandle = p.displayHandle,
                                grade = p.grade,
                                status = link.status,
                                updatedAt = link.updatedAt
                            )
                        }
                    }
                    call.respond(links)
                }
                post("/{guardianProfileId}/learners") {
                    val guardianProfileId = call.parameters["guardianProfileId"]!!
                    val account = call.callerAccount()
                    if (account?.role != "GUARDIAN" || account.userId != guardianProfileId) {
                        return@post call.respond(HttpStatusCode.Forbidden, mapOf("error" to "not authorized as this guardian"))
                    }
                    val req = call.receive<LinkLearnerRequest>()
                    val learner = profiles.get(req.learnerProfileId)
                        ?: return@post call.respond(HttpStatusCode.NotFound, mapOf("error" to "no learner profile with that ID"))
                    val linkId = "$guardianProfileId:${req.learnerProfileId}"
                    val existing = guardianLinks.get(linkId)
                    if (existing?.status == GuardianLink.DENIED) {
                        val elapsed = System.currentTimeMillis() - existing.updatedAt
                        if (elapsed < GuardianLink.DENIAL_COOLDOWN_MILLIS) {
                            val daysLeft = (GuardianLink.DENIAL_COOLDOWN_MILLIS - elapsed) / (24 * 60 * 60 * 1000) + 1
                            return@post call.respond(
                                HttpStatusCode.TooManyRequests,
                                mapOf("error" to "This learner declined your last request. Try again in $daysLeft day(s).")
                            )
                        }
                    }
                    guardianLinks.put(linkId, GuardianLink(guardianProfileId, req.learnerProfileId, GuardianLink.PENDING, System.currentTimeMillis()))
                    call.respond(GuardianLinkRequestResult(status = GuardianLink.PENDING, learnerProfileId = learner.learnerProfileId))
                }
            }

            route("/profiles/{learnerProfileId}/guardian-requests") {
                get {
                    val id = call.parameters["learnerProfileId"]!!
                    if (!call.requireLearnerOwnership(id)) return@get
                    val pending = guardianLinks.all().filter { it.learnerProfileId == id && it.status == GuardianLink.PENDING }
                    call.respond(pending.map { GuardianRequestSummary(it.guardianProfileId, it.learnerProfileId) })
                }
                post("/{guardianProfileId}/respond") {
                    val id = call.parameters["learnerProfileId"]!!
                    if (!call.requireLearnerOwnership(id)) return@post
                    val guardianProfileId = call.parameters["guardianProfileId"]!!
                    val req = call.receive<RespondToGuardianRequest>()
                    val linkId = "$guardianProfileId:$id"
                    val existing = guardianLinks.get(linkId)
                        ?: return@post call.respond(HttpStatusCode.NotFound, mapOf("error" to "no such request"))
                    val newStatus = if (req.approve) GuardianLink.APPROVED else GuardianLink.DENIED
                    guardianLinks.put(linkId, existing.copy(status = newStatus, updatedAt = System.currentTimeMillis()))
                    auditLogs.append(id, "LEARNER", "GUARDIAN_CONSENT_$newStatus", guardianProfileId)
                    call.respond(mapOf("status" to newStatus))
                }
            }

            route("/profiles/{learnerProfileId}/guardian-links") {
                get {
                    val id = call.parameters["learnerProfileId"]!!
                    if (!call.requireLearnerOwnership(id)) return@get
                    val links = guardianLinks.all().filter { it.learnerProfileId == id }.map { link ->
                        val guardianEmail = users.get(link.guardianProfileId)?.email?.substringBefore("@") ?: "Parent/Guardian"
                        GuardianLinkSummary(
                            guardianProfileId = link.guardianProfileId,
                            learnerProfileId = id,
                            displayHandle = guardianEmail,
                            grade = "",
                            status = link.status,
                            updatedAt = link.updatedAt
                        )
                    }
                    call.respond(links)
                }
                post("/{guardianProfileId}/revoke") {
                    val id = call.parameters["learnerProfileId"]!!
                    val guardianProfileId = call.parameters["guardianProfileId"]!!
                    val account = call.callerAccount()
                    val isLearner = account?.learnerProfileId == id
                    val isGuardian = account?.role == "GUARDIAN" && account.userId == guardianProfileId
                    if (!isLearner && !isGuardian) {
                        return@post call.respond(HttpStatusCode.Forbidden, mapOf("error" to "not authorized to revoke this link"))
                    }
                    val linkId = "$guardianProfileId:$id"
                    val existing = guardianLinks.get(linkId) ?: return@post call.respond(HttpStatusCode.NotFound)
                    guardianLinks.put(linkId, existing.copy(status = GuardianLink.REVOKED, updatedAt = System.currentTimeMillis()))
                    auditLogs.append(account?.userId, account?.role ?: "UNKNOWN", "GUARDIAN_LINK_REVOKED", linkId)
                    call.respond(SimpleStatusResponse(ok = true, message = "Guardian link revoked"))
                }
            }

            route("/subscription") {
                get("/status") {
                    val account = call.callerAccount()
                        ?: return@get call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    val state = AccessGate.subscriptionState(
                        accountType = if (account.role == "TEACHER") "TEACHER" else "STUDENT",
                        accountCreatedAt = account.createdAt, subscriptionExpiresAt = account.subscriptionExpiresAt,
                        studentPriceKes = studentPriceKes, teacherPriceKes = teacherPriceKes
                    )
                    call.respond(SubscriptionStatusResponse(state))
                }
                get("/history") {
                    val account = call.callerAccount()
                        ?: return@get call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    val targetUserIds = PaymentAuthorization.authorizedTargetUserIdsForHistory(
                        account = account,
                        guardianLinks = guardianLinks.all(),
                        findUserByLearnerProfileId = { users.findByLearnerProfileId(it) }
                    )
                    val history = targetUserIds.flatMap { transactions.findByAccount(it) }
                        .distinctBy { it.transactionId }
                        .sortedByDescending { it.createdAt }
                        .map {
                            PaymentHistoryItem(
                                transactionId = it.transactionId,
                                provider = it.provider,
                                amountKes = it.amountKes,
                                status = it.status,
                                receiptNumber = it.providerReceiptNumber,
                                createdAt = it.createdAt
                            )
                        }
                    call.respond(history)
                }
                post("/pay") {
                    val account = call.callerAccount()
                        ?: return@post call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    if (!rateLimiter.tryAcquire(call.request.origin.remoteHost)) {
                        return@post call.respond(HttpStatusCode.TooManyRequests, mapOf("error" to "too many attempts, try again shortly"))
                    }
                    val req = call.receive<co.tusome.cbe.domain.model.InitiatePaymentRequest>()
                    val normalizedPhone = co.tusome.cbe.backend.payment.normalizeKenyanPhoneNumber(req.phoneNumber)
                        ?: return@post call.respond(HttpStatusCode.BadRequest, mapOf("error" to "that doesn't look like a valid Kenyan phone number"))

                    val gateway = when (req.provider.uppercase()) {
                        "MPESA" -> mpesaGateway
                        "AIRTEL" -> airtelGateway
                        else -> null
                    } ?: return@post call.respond(HttpStatusCode.ServiceUnavailable, mapOf("error" to "that payment provider isn't configured on this server yet"))

                    val paymentTarget = if (req.payForLearnerProfileId != null) {
                        val learnerProfileId = req.payForLearnerProfileId!!
                        if (account.role != "GUARDIAN") {
                            return@post call.respond(HttpStatusCode.Forbidden, mapOf("error" to "only guardian accounts can pay for another profile"))
                        }
                        val linked = guardianLinks.all().any {
                            it.guardianProfileId == account.userId && it.learnerProfileId == learnerProfileId && it.status == GuardianLink.APPROVED
                        }
                        if (!linked) {
                            return@post call.respond(HttpStatusCode.Forbidden, mapOf("error" to "you don't have an approved link to that learner"))
                        }
                        val learnerAccount = users.findByLearnerProfileId(learnerProfileId)
                            ?: return@post call.respond(HttpStatusCode.NotFound, mapOf("error" to "that learner has no account to credit"))
                        learnerAccount.userId to studentPriceKes
                    } else {
                        account.userId to (if (account.role == "TEACHER") teacherPriceKes else studentPriceKes)
                    }
                    val (targetAccountUserId, amount) = paymentTarget

                    val transactionId = UUID.randomUUID().toString()
                    transactions.put(transactionId, co.tusome.cbe.backend.payment.PaymentTransaction(
                        transactionId = transactionId, accountUserId = targetAccountUserId, provider = req.provider.uppercase(),
                        phoneNumber = normalizedPhone, amountKes = amount, status = "PENDING", createdAt = System.currentTimeMillis()
                    ))

                    val result = gateway.initiate(transactionId, normalizedPhone, amount)
                    if (result.success) {
                        transactions.put(transactionId, transactions.get(transactionId)!!.copy(providerReference = result.providerReference))
                        call.respond(co.tusome.cbe.domain.model.InitiatePaymentResponse(transactionId, "PENDING", result.message))
                    } else {
                        transactions.put(transactionId, transactions.get(transactionId)!!.copy(status = "FAILED", resolvedAt = System.currentTimeMillis()))
                        call.respond(HttpStatusCode.BadGateway, co.tusome.cbe.domain.model.InitiatePaymentResponse(transactionId, "FAILED", result.message))
                    }
                }
                get("/payment/{transactionId}") {
                    val account = call.callerAccount()
                        ?: return@get call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    val txId = call.parameters["transactionId"]!!
                    val tx = transactions.get(txId) ?: return@get call.respond(HttpStatusCode.NotFound)
                    val beneficiary = users.get(tx.accountUserId)
                    val isAuthorized = PaymentAuthorization.isAuthorizedToViewTransaction(
                        account = account,
                        tx = tx,
                        beneficiary = beneficiary,
                        guardianLinks = guardianLinks.all()
                    )
                    if (!isAuthorized) {
                        return@get call.respond(HttpStatusCode.Forbidden, mapOf("error" to "not authorized to view this transaction"))
                    }
                    val refreshedAccount = beneficiary
                        ?: return@get call.respond(HttpStatusCode.NotFound, mapOf("error" to "transaction account no longer exists"))
                    val state = if (tx.status == "COMPLETED") AccessGate.subscriptionState(
                        if (refreshedAccount.role == "TEACHER") "TEACHER" else "STUDENT",
                        refreshedAccount.createdAt, refreshedAccount.subscriptionExpiresAt, studentPriceKes, teacherPriceKes
                    ) else null
                    call.respond(co.tusome.cbe.domain.model.PaymentStatusResponse(txId, tx.status, state))
                }

                post("/mpesa/callback") {
                    val body = call.receive<kotlinx.serialization.json.JsonObject>()
                    val parsed = co.tusome.cbe.backend.payment.parseMpesaCallback(body)
                    if (parsed == null) {
                        call.application.log.warn("Unrecognized M-Pesa callback payload")
                        return@post call.respond(HttpStatusCode.OK)
                    }
                    val tx = transactions.findPendingByProviderReference(parsed.checkoutRequestId)
                    if (tx == null) {
                        call.application.log.warn("M-Pesa callback for unknown/already-resolved CheckoutRequestID: {}", parsed.checkoutRequestId)
                        return@post call.respond(HttpStatusCode.OK)
                    }
                    if (tx.provider != "MPESA") {
                        call.application.log.warn("M-Pesa callback provider mismatch for transaction {}", tx.transactionId)
                        return@post call.respond(HttpStatusCode.OK)
                    }
                    if (parsed.success) {
                        // Never grant entitlement from a success callback unless the amount
                        // and receipt are present and match the server-created pending order.
                        if (parsed.amount != tx.amountKes || parsed.mpesaReceiptNumber.isNullOrBlank()) {
                            call.application.log.error(
                                "M-Pesa callback validation failed for transaction {} (amount/receipt mismatch)",
                                tx.transactionId
                            )
                            return@post call.respond(HttpStatusCode.OK)
                        }
                        val completed = transactions.completeAndExtendSubscription(
                            tx.transactionId, parsed.mpesaReceiptNumber, SUBSCRIPTION_PERIOD_MILLIS
                        )
                        if (completed) {
                            auditLogs.append(tx.accountUserId, "PAYMENT_WEBHOOK", "MPESA_COMPLETED", tx.transactionId)
                        }
                    } else {
                        val failedStatus = if (parsed.resultDesc.contains("cancel", ignoreCase = true)) "CANCELLED" else "FAILED"
                        transactions.put(tx.transactionId, tx.copy(status = failedStatus, resolvedAt = System.currentTimeMillis()))
                    }
                    call.respond(HttpStatusCode.OK)
                }
                post("/airtel/callback") {
                    val body = call.receive<kotlinx.serialization.json.JsonObject>()
                    val parsed = co.tusome.cbe.backend.payment.parseAirtelCallback(body)
                    if (parsed == null) {
                        call.application.log.warn("Unrecognized Airtel callback payload")
                        return@post call.respond(HttpStatusCode.OK)
                    }
                    val tx = transactions.findPendingByProviderReference(parsed.transactionId)
                    if (tx == null) {
                        call.application.log.warn("Airtel callback for unknown/already-resolved transaction: {}", parsed.transactionId)
                        return@post call.respond(HttpStatusCode.OK)
                    }
                    if (parsed.success) {
                        if (parsed.amountKes == null || parsed.amountKes != tx.amountKes) {
                            call.application.log.error(
                                "Airtel callback validation failed for transaction {} (amount missing or mismatched)",
                                tx.transactionId
                            )
                            return@post call.respond(HttpStatusCode.OK)
                        }
                        val completed = transactions.completeAndExtendSubscription(
                            tx.transactionId, null, SUBSCRIPTION_PERIOD_MILLIS
                        )
                        if (completed) {
                            auditLogs.append(tx.accountUserId, "PAYMENT_WEBHOOK", "AIRTEL_COMPLETED", tx.transactionId)
                        }
                    } else {
                        transactions.put(tx.transactionId, tx.copy(status = "FAILED", resolvedAt = System.currentTimeMillis()))
                    }
                    call.respond(HttpStatusCode.OK)
                }
            }

            route("/teacher") {
                get("/overview") {
                    val account = call.callerAccount()
                        ?: return@get call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    if (account.role != "TEACHER") {
                        return@get call.respond(HttpStatusCode.Forbidden, mapOf("error" to "teacher account required"))
                    }
                    val units = corpus.loadAll()
                    val pendingCount = messages.all().count { it.moderationStatus == "pending" }
                    val teacherAssignments = assignments.all().filter { it.teacherUserId == account.userId }
                    call.respond(
                        TeacherOverviewDto(
                            availableGrades = units.map { it.grade }.distinct().sorted(),
                            availableSubjects = units.map { it.learningArea }.distinct().sorted(),
                            pendingModerationCount = pendingCount,
                            assignmentCount = teacherAssignments.size,
                            recentExamCount = examResults.all().size
                        )
                    )
                }
                get("/assignments") {
                    val account = call.callerAccount()
                        ?: return@get call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    val grade = call.request.queryParameters["grade"]
                    val list = when (account.role) {
                        "TEACHER" -> assignments.all().filter { it.teacherUserId == account.userId && (grade == null || it.grade == grade) }
                        "LEARNER" -> {
                            val learnerGrade = account.learnerProfileId?.let { profiles.get(it)?.grade }
                                ?: return@get call.respond(HttpStatusCode.Forbidden, mapOf("error" to "learner profile is required"))
                            assignments.all().filter {
                                it.grade == learnerGrade && call.canAccessSubject(account, it.grade, it.subject)
                            }
                        }
                        else -> return@get call.respond(HttpStatusCode.Forbidden, mapOf("error" to "not authorized"))
                    }
                    call.respond(list.map {
                        TeacherAssignmentDto(it.assignmentId, it.grade, it.subject, it.title, it.unitId, it.dueDateText, it.createdAt)
                    })
                }
                post("/assignments") {
                    val account = call.callerAccount()
                        ?: return@post call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    if (account.role != "TEACHER") {
                        return@post call.respond(HttpStatusCode.Forbidden, mapOf("error" to "teacher account required"))
                    }
                    val req = call.receive<CreateAssignmentRequest>()
                    val unit = corpus.byUnitId(req.unitId)
                        ?: return@post call.respond(HttpStatusCode.UnprocessableEntity, mapOf("error" to "assignment must reference published curriculum"))
                    if (unit.grade != req.grade || !unit.learningArea.equals(req.subject, ignoreCase = true)) {
                        return@post call.respond(HttpStatusCode.BadRequest, mapOf("error" to "assignment grade and subject must match the curriculum unit"))
                    }
                    if (req.title.isBlank() || req.title.length > 200 || req.dueDateText.length > 80) {
                        return@post call.respond(HttpStatusCode.BadRequest, mapOf("error" to "invalid assignment details"))
                    }
                    val id = UUID.randomUUID().toString()
                    val stored = StoredAssignment(
                        assignmentId = id,
                        teacherUserId = account.userId,
                        grade = req.grade,
                        subject = req.subject,
                        title = req.title,
                        unitId = req.unitId,
                        dueDateText = req.dueDateText,
                        createdAt = System.currentTimeMillis()
                    )
                    assignments.put(id, stored)
                    auditLogs.append(account.userId, account.role, "ASSIGNMENT_CREATED", id)
                    call.respond(TeacherAssignmentDto(id, stored.grade, stored.subject, stored.title, stored.unitId, stored.dueDateText, stored.createdAt))
                }
                post("/scheme/generate") {
                    val account = call.callerAccount()
                        ?: return@post call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sign in required"))
                    if (account.role != "TEACHER") {
                        return@post call.respond(HttpStatusCode.Forbidden, mapOf("error" to "teacher account required"))
                    }
                    if (!AccessGate.checkAccess(account.role, account.createdAt, account.subscriptionExpiresAt, studentPriceKes, teacherPriceKes)) {
                        return@post call.respond(HttpStatusCode.PaymentRequired, mapOf("error" to "your trial has ended — subscribe to keep generating schemes of work"))
                    }
                    val req = call.receive<GenerateSchemeRequest>()
                    val allUnitsForGrade = corpus.forGrade(req.grade)
                    val units = allUnitsForGrade.filter {
                        it.learningArea == req.subject && (req.strand == null || it.strand.title == req.strand)
                    }
                    if (units.isEmpty()) {
                        return@post call.respond(HttpStatusCode.UnprocessableEntity, mapOf("error" to "no approved curriculum content for that selection yet"))
                    }
                    val scheme = co.tusome.cbe.domain.model.SchemeOfWorkGenerator.generate(
                        units = units, grade = req.grade, subject = req.subject, term = req.term,
                        weeksRequested = req.weeksRequested, lessonsPerWeek = req.lessonsPerWeek
                    )
                    call.respond(scheme)
                }
            }

            route("/admin") {
                get("/metrics") {
                    if (call.requireAdmin() == null) return@get
                    val paymentRecords = transactions.all()
                    val userRecords = users.all()
                    call.respond(OperationalMetricsDto(
                        timestamp = System.currentTimeMillis(),
                        databaseReady = DatabaseFactory.isReady(),
                        databasePool = DatabasePoolMetricsDto(
                            active = DatabaseFactory.poolSnapshot()["active"] ?: 0,
                            idle = DatabaseFactory.poolSnapshot()["idle"] ?: 0,
                            total = DatabaseFactory.poolSnapshot()["total"] ?: 0,
                            waiting = DatabaseFactory.poolSnapshot()["waiting"] ?: 0
                        ),
                        users = OperationalUserMetricsDto(
                            total = userRecords.size,
                            learners = userRecords.count { it.role == "LEARNER" },
                            teachers = userRecords.count { it.role == "TEACHER" },
                            guardians = userRecords.count { it.role == "GUARDIAN" }
                        ),
                        payments = OperationalPaymentMetricsDto(
                            pending = paymentRecords.count { it.status == "PENDING" },
                            completed = paymentRecords.count { it.status == "COMPLETED" },
                            failed = paymentRecords.count { it.status == "FAILED" },
                            cancelled = paymentRecords.count { it.status == "CANCELLED" }
                        ),
                        pendingModeration = messages.all().count { it.moderationStatus == "pending" },
                        publishedCurriculumUnits = corpus.loadAll().size
                    ))
                }
                get("/overview") {
                    if (call.requireAdmin() == null) return@get
                    val allUsers = users.all()
                    val allPayments = transactions.all()
                    val completed = allPayments.filter { it.status == "COMPLETED" }
                    call.respond(
                        AdminOverviewDto(
                            totalUsers = allUsers.size,
                            learnerCount = allUsers.count { it.role == "LEARNER" },
                            teacherCount = allUsers.count { it.role == "TEACHER" },
                            guardianCount = allUsers.count { it.role == "GUARDIAN" },
                            approvedUnitsCount = corpus.loadAll().size,
                            pendingModerationCount = messages.all().count { it.moderationStatus == "pending" },
                            completedPaymentsCount = completed.size,
                            totalRevenueKes = completed.sumOf { it.amountKes },
                            systemHealth = "UNKNOWN"
                        )
                    )
                }
                get("/users") {
                    if (call.requireAdmin() == null) return@get
                    call.respond(users.all().map { AdminUserDto(it.userId, it.email, it.role, it.createdAt) })
                }
                post("/users/{userId}/role") {
                    val admin = call.requireAdmin() ?: return@post
                    val targetId = call.parameters["userId"]!!
                    val req = call.receive<UpdateUserRoleRequest>()
                    val newRole = req.role.uppercase()
                    if (newRole !in setOf("LEARNER", "TEACHER", "GUARDIAN", "MODERATOR", "ADMIN")) {
                        return@post call.respond(HttpStatusCode.BadRequest, mapOf("error" to "invalid role"))
                    }
                    val target = users.get(targetId) ?: return@post call.respond(HttpStatusCode.NotFound)
                    val updated = target.copy(role = newRole)
                    users.put(targetId, updated)
                    auditLogs.append(admin.userId, admin.role, "ROLE_CHANGED_$newRole", targetId)
                    call.respond(AdminUserDto(updated.userId, updated.email, updated.role, updated.createdAt))
                }
                post("/authored-lessons/staging") {
                    val admin = call.requireAdmin() ?: return@post
                    val req = call.receive<StageAuthoredLessonRequest>()
                    AuthoredLessonStagingService().stage(req.rawJsonText, req.lessonId, req.contentHash, admin).fold(
                        onSuccess = { result ->
                            val status = if (result.status == "PENDING_REVIEW") HttpStatusCode.Created else HttpStatusCode.OK
                            call.respond(status, result)
                        },
                        onFailure = { error -> call.respondPublicationFailure(error) }
                    )
                }
                get("/authored-lessons/review-queue") {
                    val admin = call.requireAdmin() ?: return@get
                    AuthoredLessonStagingService().reviewQueue(admin).fold(
                        onSuccess = { call.respond(it) },
                        onFailure = { error -> call.respondPublicationFailure(error) }
                    )
                }
                post("/authored-lessons/{lessonId}/approve") {
                    val admin = call.requireAdmin() ?: return@post
                    val lessonId = call.parameters["lessonId"]
                        ?: return@post call.respond(HttpStatusCode.BadRequest, mapOf("error" to "lessonId is required"))
                    val req = call.receive<ApproveAuthoredLessonRequest>()
                    AuthoredLessonStagingService().approve(lessonId, req.contentHash, req.notes, admin).fold(
                        onSuccess = { call.respond(it) },
                        onFailure = { error -> call.respondPublicationFailure(error) }
                    )
                }
                get("/authored-lessons/published") {
                    val admin = call.requireAdmin() ?: return@get
                    AuthoredLessonStagingService().published(admin).fold(
                        onSuccess = { call.respond(it) },
                        onFailure = { error -> call.respondPublicationFailure(error) }
                    )
                }
                get("/corpus") {
                    if (call.requireAdmin() == null) return@get
                    call.respond(corpus.loadAll().map {
                        AdminCorpusItemDto(
                            unitId = it.unitId,
                            grade = it.grade,
                            learningArea = it.learningArea,
                            strandTitle = it.strand.title,
                            subStrandTitle = it.subStrand.title,
                            sourceTitle = it.provenance.sourceTitle,
                            contentHash = it.contentHash,
                            approved = true
                        )
                    })
                }
                get("/payments") {
                    if (call.requireAdmin() == null) return@get
                    call.respond(transactions.all().sortedByDescending { it.createdAt }.map {
                        PaymentHistoryItem(it.transactionId, it.provider, it.amountKes, it.status, it.providerReceiptNumber, it.createdAt)
                    })
                }
                get("/audit-logs") {
                    if (call.requireAdmin() == null) return@get
                    call.respond(auditLogs.recent().map {
                        AuditLogEntryDto(it.logId, it.actorRole, it.action, it.targetId, it.createdAt)
                    })
                }
                get("/moderation/messages") {
                    if (call.requireAdmin() == null) return@get
                    val requestedStatus = call.request.queryParameters["status"]?.lowercase() ?: "pending"
                    val allowedStatuses = setOf("pending", "approved", "removed", "all")
                    if (requestedStatus !in allowedStatuses) {
                        return@get call.respond(HttpStatusCode.BadRequest, mapOf("error" to "status must be pending, approved, removed or all"))
                    }
                    val threadById = threads.all().associateBy { it.threadId }
                    val queue = messages.all()
                        .filter { message ->
                            val thread = threadById[message.threadId] ?: return@filter false
                            (requestedStatus == "all" || message.moderationStatus == requestedStatus) &&
                                thread.grade.isNotBlank() && thread.subject.isNotBlank()
                        }
                        .sortedBy { it.postedAt }
                        .take(500)
                        .mapNotNull { message ->
                            val thread = threadById[message.threadId] ?: return@mapNotNull null
                            AdminModerationMessageDto(
                                messageId = message.messageId,
                                threadId = message.threadId,
                                grade = thread.grade,
                                subject = thread.subject,
                                threadTitle = thread.title,
                                authorHandle = message.authorHandle,
                                text = message.text,
                                postedAt = message.postedAt,
                                moderationStatus = message.moderationStatus
                            )
                        }
                    call.respond(queue)
                }
                get("/curriculum/sources") {
                    if (call.requireAdmin() == null) return@get
                    call.respond(PublicationService().listSources())
                }
                post("/curriculum/sources") {
                    val admin = call.requireAdmin() ?: return@post
                    val req = call.receive<RegisterCurriculumSourceRequest>()
                    val source = CurriculumSourceRegistration(
                        sourceUrl = req.sourceUrl,
                        sourceTitle = req.sourceTitle,
                        sourceSha256 = req.sourceSha256,
                        publisher = req.publisher,
                        grade = req.grade,
                        learningArea = req.learningArea,
                        rightsEvidenceReference = req.rightsEvidenceReference
                    )
                    PublicationService().registerSource(source, admin).fold(
                        onSuccess = { sourceId ->
                            call.respond(HttpStatusCode.Created, mapOf("sourceId" to sourceId, "status" to "PENDING_APPROVAL"))
                        },
                        onFailure = { error ->
                            call.respondPublicationFailure(error)
                        }
                    )
                }
                post("/curriculum/sources/{sourceId}/approve") {
                    val admin = call.requireAdmin() ?: return@post
                    val sourceId = call.parameters["sourceId"]
                        ?: return@post call.respond(HttpStatusCode.BadRequest, mapOf("error" to "sourceId is required"))
                    PublicationService().approveSource(sourceId, admin).fold(
                        onSuccess = { call.respond(mapOf("sourceId" to sourceId, "status" to "APPROVED")) },
                        onFailure = { error ->
                            call.respondPublicationFailure(error)
                        }
                    )
                }
                post("/curriculum/sources/{sourceId}/deactivate") {
                    val admin = call.requireAdmin() ?: return@post
                    val sourceId = call.parameters["sourceId"]
                        ?: return@post call.respond(HttpStatusCode.BadRequest, mapOf("error" to "sourceId is required"))
                    val req = call.receive<DeactivateCurriculumSourceRequest>()
                    PublicationService().deactivateSource(sourceId, req.reason, admin).fold(
                        onSuccess = { call.respond(mapOf("sourceId" to sourceId, "status" to "INACTIVE")) },
                        onFailure = { error ->
                            call.respondPublicationFailure(error)
                        }
                    )
                }
                post("/curriculum/publish") {
                    val admin = call.requireAdmin() ?: return@post
                    val req = call.receive<PublishCurriculumRequest>()
                    val publicationService = PublicationService()
                    val result = publicationService.publishUnit(req.unitId, req.contentHash, req.corpusVersion, req.rawJsonText, admin)
                    result.fold(
                        onSuccess = {
                            auditLogs.append(admin.userId, admin.role, "CURRICULUM_PUBLISHED", req.unitId)
                            call.respond(mapOf("ok" to true, "message" to "Curriculum unit published successfully"))
                        },
                        onFailure = { err ->
                            call.respondPublicationFailure(err)
                        }
                    )
                }
                post("/curriculum/revoke") {
                    val admin = call.requireAdmin() ?: return@post
                    val req = call.receive<RevokeCurriculumRequest>()
                    val publicationService = PublicationService()
                    val result = publicationService.revokeUnit(req.unitId, req.reason, admin)
                    result.fold(
                        onSuccess = {
                            auditLogs.append(admin.userId, admin.role, "CURRICULUM_REVOKED", req.unitId)
                            call.respond(mapOf("ok" to true, "message" to "Curriculum unit revoked successfully"))
                        },
                        onFailure = { err ->
                            call.respondPublicationFailure(err)
                        }
                    )
                }
            }
        }

        get("/health/live") {
            call.respond(HealthResponseDto(status = "ok", service = "tusome-backend"))
        }
        get("/health/ready") {
            val databaseReady = DatabaseFactory.isReady()
            val status = if (databaseReady) HttpStatusCode.OK else HttpStatusCode.ServiceUnavailable
            call.respond(status, HealthResponseDto(
                status = if (databaseReady) "ready" else "not_ready",
                checks = mapOf("database" to if (databaseReady) "up" else "down"),
                timestamp = System.currentTimeMillis()
            ))
        }
        get("/health") {
            val databaseReady = DatabaseFactory.isReady()
            val status = if (databaseReady) HttpStatusCode.OK else HttpStatusCode.ServiceUnavailable
            call.respond(status, HealthResponseDto(
                status = if (databaseReady) "ok" else "degraded",
                checks = mapOf("database" to if (databaseReady) "up" else "down")
            ))
        }
    }
}

@kotlinx.serialization.Serializable
data class StoredExam(val exam: ChallengeExam, val learnerProfileId: String, val term: String, val answers: Map<String, String>)

@kotlinx.serialization.Serializable
data class MessageAuthor(val messageId: String, val learnerProfileId: String)

@kotlinx.serialization.Serializable
data class StageAuthoredLessonRequest(
    val lessonId: String,
    val contentHash: String,
    val rawJsonText: String
)

@kotlinx.serialization.Serializable
data class ApproveAuthoredLessonRequest(
    val contentHash: String,
    val notes: String = ""
)

@kotlinx.serialization.Serializable
data class RegisterCurriculumSourceRequest(
    val sourceUrl: String,
    val sourceTitle: String,
    val sourceSha256: String,
    val publisher: String,
    val grade: String,
    val learningArea: String,
    val rightsEvidenceReference: String
)

@kotlinx.serialization.Serializable
data class DeactivateCurriculumSourceRequest(val reason: String)

@kotlinx.serialization.Serializable
data class PublishCurriculumRequest(val unitId: String, val contentHash: String, val corpusVersion: String, val rawJsonText: String)

@kotlinx.serialization.Serializable
data class RevokeCurriculumRequest(val unitId: String, val reason: String)

@kotlinx.serialization.Serializable
data class GuardianLink(val guardianProfileId: String, val learnerProfileId: String, val status: String = "PENDING", val updatedAt: Long = 0) {
    companion object {
        const val PENDING = "PENDING"
        const val APPROVED = "APPROVED"
        const val DENIED = "DENIED"
        const val REVOKED = "REVOKED"
        const val DENIAL_COOLDOWN_MILLIS = 7L * 24 * 60 * 60 * 1000
    }
}

@kotlinx.serialization.Serializable
data class GuardianLinkRequestResult(val status: String, val learnerProfileId: String)

@kotlinx.serialization.Serializable
data class GuardianRequestSummary(val guardianProfileId: String, val learnerProfileId: String)

@kotlinx.serialization.Serializable
data class RespondToGuardianRequest(val approve: Boolean)

private fun computeRank(examResults: Store<ExamResult>, exams: Store<StoredExam>, examId: String): Pair<Int, Int>? {
    val stored = exams.get(examId) ?: return null
    val gradeExamIds = exams.all().filter { it.exam.grade == stored.exam.grade && it.term == stored.term }.map { it.exam.examId }
    val ranked = gradeExamIds.mapNotNull { id -> examResults.get(id)?.let { id to it.overallScorePercent } }
        .sortedByDescending { it.second }
    val rank = ranked.indexOfFirst { it.first == examId }
    return if (rank >= 0) (rank + 1) to ranked.size else null
}


@kotlinx.serialization.Serializable
data class HealthResponseDto(
    val status: String,
    val service: String? = null,
    val checks: Map<String, String> = emptyMap(),
    val timestamp: Long? = null
)

@kotlinx.serialization.Serializable
data class DatabasePoolMetricsDto(
    val active: Int,
    val idle: Int,
    val total: Int,
    val waiting: Int
)

@kotlinx.serialization.Serializable
data class OperationalUserMetricsDto(
    val total: Int,
    val learners: Int,
    val teachers: Int,
    val guardians: Int
)

@kotlinx.serialization.Serializable
data class OperationalPaymentMetricsDto(
    val pending: Int,
    val completed: Int,
    val failed: Int,
    val cancelled: Int
)

@kotlinx.serialization.Serializable
data class OperationalMetricsDto(
    val timestamp: Long,
    val databaseReady: Boolean,
    val databasePool: DatabasePoolMetricsDto,
    val users: OperationalUserMetricsDto,
    val payments: OperationalPaymentMetricsDto,
    val pendingModeration: Int,
    val publishedCurriculumUnits: Int
)
