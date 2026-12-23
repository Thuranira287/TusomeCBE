package co.tusome.cbe.backend.logic

import co.tusome.cbe.backend.db.LearnerPhoneVerificationsTable
import co.tusome.cbe.backend.storage.UserStore
import at.favre.lib.crypto.bcrypt.BCrypt
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.forms.submitForm
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Parameters
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.greater
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.SqlExpressionBuilder.isNull
import org.jetbrains.exposed.sql.SqlExpressionBuilder.less
import org.jetbrains.exposed.sql.SqlExpressionBuilder.lessEq
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import java.util.UUID

private const val OTP_TTL_MILLIS = 5 * 60 * 1000L
private const val OTP_RESEND_COOLDOWN_MILLIS = 60 * 1000L
private const val OTP_MAX_ATTEMPTS = 5

data class PhoneOtpChallenge(
    val challengeId: String,
    val expiresInSeconds: Long,
    val resendAvailableInSeconds: Long
)

data class VerifiedPhoneRegistration(
    val phoneNumber: String,
    val displayName: String,
    val grade: String?,
    val passwordHash: String
)

class AfricaTalkingSmsGateway(
    private val username: String,
    private val apiKey: String,
    private val senderId: String?,
    private val client: HttpClient = HttpClient(CIO) {
        install(HttpTimeout) {
            requestTimeoutMillis = 10_000
            connectTimeoutMillis = 5_000
            socketTimeoutMillis = 10_000
        }
    }
) {
    suspend fun send(phoneNumber: String, message: String) {
        if (username.isBlank() || apiKey.isBlank()) throw IllegalStateException("SMS provider is not configured")
        val response = client.submitForm(
            url = "https://api.africastalking.com/version1/messaging",
            formParameters = Parameters.build {
                append("username", username)
                append("to", phoneNumber)
                append("message", message)
                senderId?.takeIf(String::isNotBlank)?.let { append("from", it) }
            }
        ) {
            headers.append("apiKey", apiKey)
            headers.append("Accept", "application/json")
        }
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) {
            throw IllegalStateException("SMS delivery could not be completed")
        }
        val delivered = runCatching {
            val recipient = Json.parseToJsonElement(body)
                .jsonObject["SMSMessageData"]!!.jsonObject["Recipients"]!!
                .jsonArray.first().jsonObject
            recipient["statusCode"]!!.jsonPrimitive.content in setOf("100", "101") &&
                recipient["status"]!!.jsonPrimitive.content in setOf("Success", "Queued")
        }.getOrDefault(false)
        if (!delivered) throw IllegalStateException("SMS delivery could not be confirmed")
    }
}

class PhoneRegistrationService(
    private val users: UserStore,
    private val smsGateway: AfricaTalkingSmsGateway,
    private val otpPepper: String,
    private val now: () -> Long = System::currentTimeMillis
) {
    private val random = SecureRandom()

    suspend fun requestOtp(
        rawPhoneNumber: String,
        displayName: String,
        password: String,
        grade: String?
    ): PhoneOtpChallenge {
        check(otpPepper.isNotBlank()) { "Phone registration is temporarily unavailable" }
        val phoneNumber = normalizePhoneNumber(rawPhoneNumber)
        val normalizedName = displayName.trim()
        require(normalizedName.length in 1..100) { "Enter your full name" }
        require(password.length >= 8) { "Password must be at least 8 characters" }
        require(grade == null || grade.toIntOrNull()?.let { it in 2..12 } == true) { "Unsupported learner grade" }
        require(users.findByPhoneNumber(phoneNumber) == null) { "An account with this phone number already exists" }

        val currentTime = now()
        val challengeId = UUID.randomUUID()
        val otp = random.nextInt(1_000_000).toString().padStart(6, '0')
        val salt = ByteArray(16).also(random::nextBytes).joinToString("") { "%02x".format(it.toInt() and 0xff) }
        val otpHash = hashOtp(salt, otp)
        val passwordHash = BCrypt.withDefaults().hashToString(12, password.toCharArray())
        val expiry = currentTime + OTP_TTL_MILLIS
        val resendAt = currentTime + OTP_RESEND_COOLDOWN_MILLIS

        val storedChallengeId = transaction {
            val existing = LearnerPhoneVerificationsTable.selectAll()
                .where {
                    (LearnerPhoneVerificationsTable.phoneNumber eq phoneNumber) and
                        LearnerPhoneVerificationsTable.consumedAt.isNull()
                }
                .singleOrNull()
            if (existing == null) {
                LearnerPhoneVerificationsTable.insert {
                    it[LearnerPhoneVerificationsTable.challengeId] = challengeId
                    it[LearnerPhoneVerificationsTable.phoneNumber] = phoneNumber
                    it[LearnerPhoneVerificationsTable.displayName] = normalizedName
                    it[LearnerPhoneVerificationsTable.grade] = grade.orEmpty()
                    it[LearnerPhoneVerificationsTable.passwordHash] = passwordHash
                    it[LearnerPhoneVerificationsTable.otpHash] = otpHash
                    it[LearnerPhoneVerificationsTable.otpSalt] = salt
                    it[LearnerPhoneVerificationsTable.expiresAt] = expiry
                    it[LearnerPhoneVerificationsTable.resendAvailableAt] = resendAt
                    it[LearnerPhoneVerificationsTable.attempts] = 0
                    it[LearnerPhoneVerificationsTable.createdAt] = currentTime
                    it[LearnerPhoneVerificationsTable.consumedAt] = null
                }
                challengeId
            } else {
                val existingId = existing[LearnerPhoneVerificationsTable.challengeId]
                val availableAt = existing[LearnerPhoneVerificationsTable.resendAvailableAt]
                require(availableAt <= currentTime) { "Please wait before requesting another code" }
                val updated = LearnerPhoneVerificationsTable.update({
                    (LearnerPhoneVerificationsTable.challengeId eq existingId) and
                        (LearnerPhoneVerificationsTable.resendAvailableAt lessEq currentTime) and
                        LearnerPhoneVerificationsTable.consumedAt.isNull()
                }) {
                    it[LearnerPhoneVerificationsTable.displayName] = normalizedName
                    it[LearnerPhoneVerificationsTable.grade] = grade.orEmpty()
                    it[LearnerPhoneVerificationsTable.passwordHash] = passwordHash
                    it[LearnerPhoneVerificationsTable.otpHash] = otpHash
                    it[LearnerPhoneVerificationsTable.otpSalt] = salt
                    it[LearnerPhoneVerificationsTable.expiresAt] = expiry
                    it[LearnerPhoneVerificationsTable.resendAvailableAt] = resendAt
                    it[LearnerPhoneVerificationsTable.attempts] = 0
                    it[LearnerPhoneVerificationsTable.createdAt] = currentTime
                }
                check(updated == 1) { "Please wait before requesting another code" }
                existingId
            }
        }

        try {
            smsGateway.send(phoneNumber, "Your Tusome verification code is $otp. It expires in 5 minutes. Do not share this code.")
        } catch (error: Throwable) {
            transaction {
                LearnerPhoneVerificationsTable.deleteWhere {
                    (LearnerPhoneVerificationsTable.challengeId eq storedChallengeId) and
                        LearnerPhoneVerificationsTable.consumedAt.isNull()
                }
            }
            throw IllegalStateException("We could not send your verification code. Please try again.", error)
        }

        return PhoneOtpChallenge(
            challengeId = storedChallengeId.toString(),
            expiresInSeconds = OTP_TTL_MILLIS / 1000,
            resendAvailableInSeconds = OTP_RESEND_COOLDOWN_MILLIS / 1000
        )
    }

    fun verifyOtp(challengeId: String, submittedOtp: String): VerifiedPhoneRegistration {
        require(submittedOtp.matches(Regex("^[0-9]{6}$"))) { "Enter the six-digit verification code" }
        val id = runCatching { UUID.fromString(challengeId) }.getOrNull()
            ?: throw IllegalArgumentException("Invalid or expired verification request")
        val currentTime = now()

        val challenge = transaction {
            LearnerPhoneVerificationsTable.selectAll()
                .where {
                    (LearnerPhoneVerificationsTable.challengeId eq id) and
                        LearnerPhoneVerificationsTable.consumedAt.isNull()
                }
                .singleOrNull()
        } ?: throw IllegalArgumentException("Invalid or expired verification request")

        if (challenge[LearnerPhoneVerificationsTable.expiresAt] <= currentTime) {
            throw IllegalArgumentException("Verification code has expired. Request a new code.")
        }
        val attempts = challenge[LearnerPhoneVerificationsTable.attempts]
        if (attempts >= OTP_MAX_ATTEMPTS) {
            throw IllegalArgumentException("Too many incorrect codes. Request a new code.")
        }

        val salt = challenge[LearnerPhoneVerificationsTable.otpSalt]
        val expectedHash = challenge[LearnerPhoneVerificationsTable.otpHash]
        val actualHash = hashOtp(salt, submittedOtp)
        if (!MessageDigest.isEqual(expectedHash.toByteArray(), actualHash.toByteArray())) {
            transaction {
                LearnerPhoneVerificationsTable.update({
                    (LearnerPhoneVerificationsTable.challengeId eq id) and
                        (LearnerPhoneVerificationsTable.attempts eq attempts) and
                        (LearnerPhoneVerificationsTable.attempts less OTP_MAX_ATTEMPTS) and
                        (LearnerPhoneVerificationsTable.expiresAt greater currentTime) and
                        LearnerPhoneVerificationsTable.consumedAt.isNull()
                }) {
                    it[LearnerPhoneVerificationsTable.attempts] = attempts + 1
                }
            }
            throw IllegalArgumentException("Incorrect verification code")
        }

        val consumed = transaction {
            LearnerPhoneVerificationsTable.update({
                (LearnerPhoneVerificationsTable.challengeId eq id) and
                    (LearnerPhoneVerificationsTable.otpHash eq expectedHash) and
                    (LearnerPhoneVerificationsTable.attempts less OTP_MAX_ATTEMPTS) and
                    (LearnerPhoneVerificationsTable.expiresAt greater currentTime) and
                    LearnerPhoneVerificationsTable.consumedAt.isNull()
            }) {
                it[LearnerPhoneVerificationsTable.consumedAt] = currentTime
            }
        }
        if (consumed != 1) throw IllegalArgumentException("Verification code has already been used or expired")

        return VerifiedPhoneRegistration(
            phoneNumber = challenge[LearnerPhoneVerificationsTable.phoneNumber],
            displayName = challenge[LearnerPhoneVerificationsTable.displayName],
            grade = challenge[LearnerPhoneVerificationsTable.grade].takeIf(String::isNotBlank),
            passwordHash = challenge[LearnerPhoneVerificationsTable.passwordHash]
        )
    }

    private fun hashOtp(salt: String, otp: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(otpPepper.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return mac.doFinal("$salt:$otp".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    companion object {
        fun normalizePhoneNumber(raw: String): String {
            val input = raw.trim().replace(Regex("[\\s()\\-]"), "")
            return when {
                input.matches(Regex("^0[17][0-9]{8}$")) -> "+254" + input.drop(1)
                input.matches(Regex("^254[17][0-9]{8}$")) -> "+$input"
                input.matches(Regex("^\\+[1-9][0-9]{7,14}$")) -> input
                else -> throw IllegalArgumentException("Enter a valid phone number, e.g. 0712345678")
            }
        }
    }
}
