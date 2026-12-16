package co.tusome.cbe.backend.logic

import co.tusome.cbe.backend.GuardianLink
import co.tusome.cbe.backend.payment.PaymentTransaction

/**
 * Hardens payment transaction authorization across all subscription and payment endpoints.
 *
 * Rules:
 * - Only transaction owners (where accountUserId == account.userId) and guardians with verified,
 *   approved links (GuardianLink.APPROVED) to the actual beneficiary learner may access transaction details.
 * - Prevents cross-account information disclosure across learners, teachers, unlinked guardians, and unrelated users.
 */
object PaymentAuthorization {

    /**
     * Determines whether [account] is authorized to view details of [tx].
     */
    fun isAuthorizedToViewTransaction(
        account: UserAccount,
        tx: PaymentTransaction,
        beneficiary: UserAccount?,
        guardianLinks: List<GuardianLink>
    ): Boolean {
        // 1. Transaction owner / beneficiary account
        if (tx.accountUserId == account.userId) return true

        // 2. Linked guardian with verified APPROVED link to the beneficiary learner
        if (account.role != "GUARDIAN" || beneficiary == null) return false
        val learnerProfileId = beneficiary.learnerProfileId ?: return false

        return guardianLinks.any { link ->
            link.guardianProfileId == account.userId &&
            link.learnerProfileId == learnerProfileId &&
            link.status == GuardianLink.APPROVED
        }
    }

    /**
     * Returns the set of user account IDs whose payment history [account] is authorized to view.
     */
    fun authorizedTargetUserIdsForHistory(
        account: UserAccount,
        guardianLinks: List<GuardianLink>,
        findUserByLearnerProfileId: (String) -> UserAccount?
    ): Set<String> {
        val approvedLearnerUserIds = if (account.role == "GUARDIAN") {
            guardianLinks
                .filter { it.guardianProfileId == account.userId && it.status == GuardianLink.APPROVED }
                .mapNotNull { link -> findUserByLearnerProfileId(link.learnerProfileId)?.userId }
        } else {
            emptyList()
        }
        return setOf(account.userId) + approvedLearnerUserIds
    }
}
