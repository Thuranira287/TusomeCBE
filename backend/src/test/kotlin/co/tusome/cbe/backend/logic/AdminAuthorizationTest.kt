package co.tusome.cbe.backend.logic

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AdminAuthorizationTest {
    private fun account(role: String) = UserAccount(
        userId = "test-user",
        email = "test@example.com",
        passwordHash = "not-used",
        role = role
    )

    @Test
    fun onlyAdministratorRoleCanAccessAdminRoutes() {
        assertTrue(AdminAuthorization.isAdministrator(account("ADMIN")))
        assertFalse(AdminAuthorization.isAdministrator(account("LEARNER")))
        assertFalse(AdminAuthorization.isAdministrator(account("TEACHER")))
        assertFalse(AdminAuthorization.isAdministrator(account("GUARDIAN")))
        assertFalse(AdminAuthorization.isAdministrator(account("MODERATOR")))
    }

    @Test
    fun missingAccountAndUnrecognizedRolesAreRejected() {
        assertFalse(AdminAuthorization.isAdministrator(null))
        assertFalse(AdminAuthorization.isAdministrator(account("admin")))
        assertFalse(AdminAuthorization.isAdministrator(account("SUPER_ADMIN")))
        assertFalse(AdminAuthorization.isAdministrator(account("UNKNOWN")))
    }
}
