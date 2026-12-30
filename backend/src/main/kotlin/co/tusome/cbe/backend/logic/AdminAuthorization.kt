package co.tusome.cbe.backend.logic

/**
 * Central role predicate for administrator-only HTTP routes.
 * Authentication/session validity is checked separately before this policy.
 */
object AdminAuthorization {
    fun isAdministrator(account: UserAccount?): Boolean = account?.role == "ADMIN"
}
