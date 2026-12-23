package co.tusome.cbe.backend.logic

import co.tusome.cbe.backend.storage.Store
import co.tusome.cbe.backend.storage.UserStore
import kotlin.test.*

class FakeUserStore : UserStore {
    private val map = mutableMapOf<String, UserAccount>()
    override fun get(id: String): UserAccount? = map[id]
    override fun all(): List<UserAccount> = map.values.toList()
    override fun findByLearnerProfileId(learnerProfileId: String): UserAccount? =
        map.values.firstOrNull { it.learnerProfileId == learnerProfileId }
    override fun findByEmail(email: String): UserAccount? =
        map.values.firstOrNull { it.email.equals(email, ignoreCase = true) }
    override fun findByPhoneNumber(phoneNumber: String): UserAccount? =
        map.values.firstOrNull { it.phoneNumber == phoneNumber }
    override fun put(id: String, value: UserAccount) { map[id] = value }
    override fun delete(id: String) { map.remove(id) }
}

class FakeSessionStore : Store<Session> {
    private val map = mutableMapOf<String, Session>()
    override fun get(id: String): Session? = map[id]
    override fun all(): List<Session> = map.values.toList()
    override fun put(id: String, value: Session) { map[id] = value }
    override fun delete(id: String) { map.remove(id) }
}

class AuthAndSessionSecurityTest {

    @Test
    fun signupRejectsDisallowedRolesLikeAdmin() {
        val users = FakeUserStore()
        val sessions = FakeSessionStore()
        val auth = AuthService(users, sessions)

        val result = auth.signup("admin@example.com", "SecurePassword123!", "ADMIN", null)
        assertTrue(result.isFailure, "Public signup must reject ADMIN role registration")
    }

    @Test
    fun signupAcceptsValidRoles() {
        val users = FakeUserStore()
        val sessions = FakeSessionStore()
        val auth = AuthService(users, sessions)

        val result = auth.signup("learner@example.com", "SecurePassword123!", "LEARNER", "p1")
        assertTrue(result.isSuccess, "Valid role LEARNER should succeed")
        val (account, session) = result.getOrThrow()
        assertEquals("LEARNER", account.role)
        assertNotNull(session.token)
    }

    @Test
    fun loginSucceedsWithCorrectCredentialsAndFailsWithIncorrect() {
        val users = FakeUserStore()
        val sessions = FakeSessionStore()
        val auth = AuthService(users, sessions)

        auth.signup("test@example.com", "SecurePassword123!", "TEACHER", null)

        val loginSuccess = auth.login("test@example.com", "SecurePassword123!")
        assertTrue(loginSuccess.isSuccess)

        val loginFail = auth.login("test@example.com", "WrongPassword")
        assertTrue(loginFail.isFailure)
    }

    @Test
    fun emailSignupPersistsLearnerDisplayName() {
        val users = FakeUserStore()
        val auth = AuthService(users, FakeSessionStore())

        val (account, _) = auth.signup(
            email = "learner@example.com",
            password = "SecurePassword123!",
            role = "LEARNER",
            learnerProfileId = "learner-email-profile",
            displayName = "Learner Example"
        ).getOrThrow()

        assertEquals("Learner Example", account.displayName)
    }

    @Test
    fun verifiedPhoneSignupCreatesLearnerAndSupportsPhoneLogin() {
        val users = FakeUserStore()
        val sessions = FakeSessionStore()
        val auth = AuthService(users, sessions)
        val passwordHash = at.favre.lib.crypto.bcrypt.BCrypt.withDefaults()
            .hashToString(12, "SecurePassword123!".toCharArray())

        val (account, _) = auth.signupWithVerifiedPhone(
            phoneNumber = "0712345678",
            passwordHash = passwordHash,
            learnerProfileId = "learner-phone-profile",
            displayName = "Test Learner"
        ).getOrThrow()

        assertEquals("LEARNER", account.role)
        assertEquals("+254712345678", account.phoneNumber)
        assertEquals("", account.email)
        assertEquals("Test Learner", account.displayName)
        assertTrue(auth.login("+254712345678", "SecurePassword123!").isSuccess)
        assertTrue(auth.login("0712345678", "SecurePassword123!").isSuccess)
    }

    @Test
    fun sessionValidationEnforcesExpiration() {
        val users = FakeUserStore()
        val sessions = FakeSessionStore()
        val auth = AuthService(users, sessions)

        val (_, session) = auth.signup("expire@example.com", "SecurePassword123!", "LEARNER", null).getOrThrow()
        val validAccount = auth.validateSession(session.token)
        assertNotNull(validAccount)

        // Expire session artificially (35 days old)
        val expiredSession = session.copy(createdAtMillis = System.currentTimeMillis() - 35L * 24 * 60 * 60 * 1000)
        sessions.put(expiredSession.token, expiredSession)

        val expiredAccount = auth.validateSession(expiredSession.token)
        assertNull(expiredAccount, "Expired session must be invalidated and deleted")
    }
}
