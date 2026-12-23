package co.tusome.cbe.backend.logic

import at.favre.lib.crypto.bcrypt.BCrypt
import co.tusome.cbe.backend.storage.DuplicateKeyException
import co.tusome.cbe.backend.storage.Store
import co.tusome.cbe.backend.storage.UserStore
import kotlinx.serialization.Serializable
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID

@Serializable
data class UserAccount(
    val userId: String,
    val email: String,
    val passwordHash: String,
    val role: String, // "LEARNER" | "TEACHER" | "GUARDIAN" | "ADMIN"
    val learnerProfileId: String? = null,
    val phoneNumber: String? = null,
    val displayName: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val subscriptionExpiresAt: Long? = null
)

@Serializable
data class Session(val token: String, val userId: String, val createdAtMillis: Long)

class AuthService(
    private val users: UserStore,
    private val sessions: Store<Session>
) {
    private val secureRandom = SecureRandom()

    fun signup(email: String, password: String, role: String, learnerProfileId: String?, displayName: String = ""): Result<Pair<UserAccount, Session>> {
        val normalizedRole = role.uppercase()
        if (normalizedRole !in ALLOWED_PUBLIC_ROLES) {
            return Result.failure(IllegalArgumentException("Unsupported role for public registration"))
        }
        val normalizedEmail = email.trim().lowercase()
        if (!EMAIL_REGEX.matches(normalizedEmail)) {
            return Result.failure(IllegalArgumentException("Enter a valid email address"))
        }
        if (users.findByEmail(normalizedEmail) != null) {
            return Result.failure(IllegalArgumentException("An account with this email already exists"))
        }
        if (password.length < 8) {
            return Result.failure(IllegalArgumentException("Password must be at least 8 characters"))
        }
        val account = UserAccount(
            userId = UUID.randomUUID().toString(),
            email = normalizedEmail,
            passwordHash = hash(password),
            role = normalizedRole,
            learnerProfileId = learnerProfileId,
            displayName = displayName.trim().take(100)
        )
        try {
            users.put(account.userId, account)
        } catch (e: DuplicateKeyException) {
            return Result.failure(IllegalArgumentException("An account with this email already exists"))
        }
        val session = createSession(account.userId)
        return Result.success(account to session)
    }

    fun signupWithVerifiedPhone(
        phoneNumber: String,
        passwordHash: String,
        learnerProfileId: String,
        displayName: String
    ): Result<Pair<UserAccount, Session>> {
        val normalizedPhone = runCatching { PhoneRegistrationService.normalizePhoneNumber(phoneNumber) }
            .getOrElse { return Result.failure(IllegalArgumentException("Enter a valid phone number")) }
        if (passwordHash.isBlank()) {
            return Result.failure(IllegalArgumentException("A verified password is required"))
        }
        if (users.findByPhoneNumber(normalizedPhone) != null) {
            return Result.failure(IllegalArgumentException("An account with this phone number already exists"))
        }
        val account = UserAccount(
            userId = UUID.randomUUID().toString(),
            email = "",
            phoneNumber = normalizedPhone,
            passwordHash = passwordHash,
            role = "LEARNER",
            learnerProfileId = learnerProfileId,
            displayName = displayName.trim().take(100)
        )
        try {
            users.put(account.userId, account)
        } catch (error: DuplicateKeyException) {
            return Result.failure(IllegalArgumentException("An account with this phone number already exists"))
        }
        val session = createSession(account.userId)
        return Result.success(account to session)
    }

    fun login(email: String, password: String): Result<Pair<UserAccount, Session>> {
        val identifier = email.trim()
        val account = users.findByEmail(identifier.lowercase())
            ?: runCatching { users.findByPhoneNumber(PhoneRegistrationService.normalizePhoneNumber(identifier)) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Invalid email or phone number, or password"))
        if (account.passwordHash.isBlank() || !verify(password, account.passwordHash)) {
            return Result.failure(IllegalArgumentException("Invalid email or password"))
        }
        val session = createSession(account.userId)
        return Result.success(account to session)
    }

    fun validateSession(token: String): UserAccount? {
        val session = sessions.get(token) ?: return null
        val thirtyDaysMillis = 30L * 24 * 60 * 60 * 1000
        if (System.currentTimeMillis() - session.createdAtMillis > thirtyDaysMillis) {
            sessions.delete(token)
            return null
        }
        return users.get(session.userId)
    }

    fun revokeSession(token: String) {
        sessions.delete(token)
    }

    fun listUserSessions(userId: String): List<Session> =
        sessions.all().filter { it.userId == userId }

    fun revokeOtherSessions(userId: String, keepToken: String?) {
        sessions.all().filter { it.userId == userId && it.token != keepToken }.forEach {
            sessions.delete(it.token)
        }
    }

    fun changePassword(userId: String, currentPassword: String, newPassword: String, currentToken: String?): Result<Unit> {
        val account = users.get(userId) ?: return Result.failure(IllegalArgumentException("Account not found"))
        if (account.passwordHash.isNotBlank() && !verify(currentPassword, account.passwordHash)) {
            return Result.failure(IllegalArgumentException("Current password is incorrect"))
        }
        if (newPassword.length < 8) {
            return Result.failure(IllegalArgumentException("New password must be at least 8 characters"))
        }
        users.put(account.userId, account.copy(passwordHash = hash(newPassword)))
        revokeOtherSessions(userId, currentToken)
        return Result.success(Unit)
    }

    fun forceSetPassword(userId: String, newPassword: String): Result<Unit> {
        val account = users.get(userId) ?: return Result.failure(IllegalArgumentException("Account not found"))
        if (newPassword.length < 8) {
            return Result.failure(IllegalArgumentException("New password must be at least 8 characters"))
        }
        users.put(account.userId, account.copy(passwordHash = hash(newPassword)))
        revokeOtherSessions(userId, null)
        return Result.success(Unit)
    }

    fun ensureAdminBootstrap(email: String?, password: String?) {
        if (email.isNullOrBlank() || password.isNullOrBlank() || password.length < 12) return
        val normalized = email.trim().lowercase()
        if (users.findByEmail(normalized) != null) return
        val account = UserAccount(
            userId = UUID.randomUUID().toString(),
            email = normalized,
            passwordHash = hash(password),
            role = "ADMIN",
            learnerProfileId = null
        )
        runCatching { users.put(account.userId, account) }
    }

    private fun createSession(userId: String): Session {
        val bytes = ByteArray(32)
        secureRandom.nextBytes(bytes)
        val token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        val session = Session(token = token, userId = userId, createdAtMillis = System.currentTimeMillis())
        sessions.put(session.token, session)
        return session
    }

    private fun hash(password: String): String = BCrypt.withDefaults().hashToString(12, password.toCharArray())

    private fun verify(password: String, hash: String): Boolean =
        BCrypt.verifyer().verify(password.toCharArray(), hash).verified

    companion object {
        private val ALLOWED_PUBLIC_ROLES = setOf("LEARNER", "TEACHER", "GUARDIAN")
        private val EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
        private val KENYAN_PHONE_REGEX = Regex("^\\+254[17][0-9]{8}$")
    }
}
