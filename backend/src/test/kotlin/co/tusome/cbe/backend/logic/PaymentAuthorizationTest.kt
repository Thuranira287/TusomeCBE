package co.tusome.cbe.backend.logic

import co.tusome.cbe.backend.GuardianLink
import co.tusome.cbe.backend.payment.PaymentTransaction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PaymentAuthorizationTest {

    private val learnerAAccount = UserAccount(
        userId = "user-learner-a",
        email = "learnerA@example.com",
        passwordHash = "hash",
        role = "LEARNER",
        learnerProfileId = "profile-learner-a",
        createdAt = System.currentTimeMillis(),
        subscriptionExpiresAt = System.currentTimeMillis() + 86400_000
    )

    private val learnerBAccount = UserAccount(
        userId = "user-learner-b",
        email = "learnerB@example.com",
        passwordHash = "hash",
        role = "LEARNER",
        learnerProfileId = "profile-learner-b",
        createdAt = System.currentTimeMillis(),
        subscriptionExpiresAt = System.currentTimeMillis() + 86400_000
    )

    private val guardianGAccount = UserAccount(
        userId = "user-guardian-g",
        email = "guardianG@example.com",
        passwordHash = "hash",
        role = "GUARDIAN",
        learnerProfileId = null,
        createdAt = System.currentTimeMillis(),
        subscriptionExpiresAt = null
    )

    private val guardianHAccount = UserAccount(
        userId = "user-guardian-h",
        email = "guardianH@example.com",
        passwordHash = "hash",
        role = "GUARDIAN",
        learnerProfileId = null,
        createdAt = System.currentTimeMillis(),
        subscriptionExpiresAt = null
    )

    private val teacherAccount = UserAccount(
        userId = "user-teacher-t",
        email = "teacher@example.com",
        passwordHash = "hash",
        role = "TEACHER",
        learnerProfileId = null,
        createdAt = System.currentTimeMillis(),
        subscriptionExpiresAt = System.currentTimeMillis() + 86400_000
    )

    private val learnerATransaction = PaymentTransaction(
        transactionId = "tx-1001",
        accountUserId = learnerAAccount.userId,
        provider = "MPESA",
        phoneNumber = "254712345678",
        amountKes = 300,
        status = "COMPLETED",
        providerReference = "REF1001",
        providerReceiptNumber = "REC1001",
        createdAt = System.currentTimeMillis()
    )

    private val approvedGuardianGLink = GuardianLink(
        guardianProfileId = guardianGAccount.userId,
        learnerProfileId = learnerAAccount.learnerProfileId!!,
        status = GuardianLink.APPROVED
    )

    private val pendingGuardianHLink = GuardianLink(
        guardianProfileId = guardianHAccount.userId,
        learnerProfileId = learnerAAccount.learnerProfileId!!,
        status = GuardianLink.PENDING
    )

    private val deniedGuardianHLink = GuardianLink(
        guardianProfileId = guardianHAccount.userId,
        learnerProfileId = learnerAAccount.learnerProfileId!!,
        status = GuardianLink.DENIED
    )

    private val revokedGuardianHLink = GuardianLink(
        guardianProfileId = guardianHAccount.userId,
        learnerProfileId = learnerAAccount.learnerProfileId!!,
        status = GuardianLink.REVOKED
    )

    // -------------------------------------------------------------------------
    // 1. Transaction Owner Authorization Tests
    // -------------------------------------------------------------------------

    @Test
    fun transactionOwnerIsAuthorizedToViewTransaction() {
        val isAuthorized = PaymentAuthorization.isAuthorizedToViewTransaction(
            account = learnerAAccount,
            tx = learnerATransaction,
            beneficiary = learnerAAccount,
            guardianLinks = emptyList()
        )
        assertTrue(isAuthorized, "Transaction owner (learner A) must be authorized to view their own transaction")
    }

    @Test
    fun teacherTransactionOwnerIsAuthorizedToViewTransaction() {
        val teacherTx = learnerATransaction.copy(transactionId = "tx-teacher", accountUserId = teacherAccount.userId)
        val isAuthorized = PaymentAuthorization.isAuthorizedToViewTransaction(
            account = teacherAccount,
            tx = teacherTx,
            beneficiary = teacherAccount,
            guardianLinks = emptyList()
        )
        assertTrue(isAuthorized, "Teacher owner must be authorized to view their own transaction")
    }

    @Test
    fun transactionOwnerHistoryIncludesOwnTransactions() {
        val authorizedTargetUserIds = PaymentAuthorization.authorizedTargetUserIdsForHistory(
            account = learnerAAccount,
            guardianLinks = emptyList(),
            findUserByLearnerProfileId = { null }
        )
        assertEquals(setOf(learnerAAccount.userId), authorizedTargetUserIds)
    }

    // -------------------------------------------------------------------------
    // 2. Linked Guardian Authorization Tests (APPROVED Links)
    // -------------------------------------------------------------------------

    @Test
    fun linkedApprovedGuardianIsAuthorizedToViewBeneficiaryTransaction() {
        val isAuthorized = PaymentAuthorization.isAuthorizedToViewTransaction(
            account = guardianGAccount,
            tx = learnerATransaction,
            beneficiary = learnerAAccount,
            guardianLinks = listOf(approvedGuardianGLink)
        )
        assertTrue(isAuthorized, "Guardian with approved link must be authorized to view beneficiary's transaction")
    }

    @Test
    fun linkedApprovedGuardianHistoryIncludesBeneficiaryTransactions() {
        val userMap = mapOf(learnerAAccount.learnerProfileId!! to learnerAAccount)
        val authorizedTargetUserIds = PaymentAuthorization.authorizedTargetUserIdsForHistory(
            account = guardianGAccount,
            guardianLinks = listOf(approvedGuardianGLink),
            findUserByLearnerProfileId = { userMap[it] }
        )
        assertEquals(
            setOf(guardianGAccount.userId, learnerAAccount.userId),
            authorizedTargetUserIds,
            "Approved guardian's authorized history target IDs must include both guardian and linked learner"
        )
    }

    // -------------------------------------------------------------------------
    // 3. Unlinked / Non-Approved Guardian Authorization Tests
    // -------------------------------------------------------------------------

    @Test
    fun unlinkedGuardianIsForbiddenFromViewingLearnerTransaction() {
        val isAuthorized = PaymentAuthorization.isAuthorizedToViewTransaction(
            account = guardianHAccount,
            tx = learnerATransaction,
            beneficiary = learnerAAccount,
            guardianLinks = emptyList() // No link exists
        )
        assertFalse(isAuthorized, "Unlinked guardian must NOT be authorized to view learner's transaction")
    }

    @Test
    fun pendingGuardianIsForbiddenFromViewingLearnerTransaction() {
        val isAuthorized = PaymentAuthorization.isAuthorizedToViewTransaction(
            account = guardianHAccount,
            tx = learnerATransaction,
            beneficiary = learnerAAccount,
            guardianLinks = listOf(pendingGuardianHLink)
        )
        assertFalse(isAuthorized, "Guardian with PENDING link must NOT be authorized to view learner's transaction")
    }

    @Test
    fun deniedGuardianIsForbiddenFromViewingLearnerTransaction() {
        val isAuthorized = PaymentAuthorization.isAuthorizedToViewTransaction(
            account = guardianHAccount,
            tx = learnerATransaction,
            beneficiary = learnerAAccount,
            guardianLinks = listOf(deniedGuardianHLink)
        )
        assertFalse(isAuthorized, "Guardian with DENIED link must NOT be authorized to view learner's transaction")
    }

    @Test
    fun revokedGuardianIsForbiddenFromViewingLearnerTransaction() {
        val isAuthorized = PaymentAuthorization.isAuthorizedToViewTransaction(
            account = guardianHAccount,
            tx = learnerATransaction,
            beneficiary = learnerAAccount,
            guardianLinks = listOf(revokedGuardianHLink)
        )
        assertFalse(isAuthorized, "Guardian with REVOKED link must NOT be authorized to view learner's transaction")
    }

    @Test
    fun unlinkedGuardianHistoryExcludesUnlinkedLearners() {
        val userMap = mapOf(learnerAAccount.learnerProfileId!! to learnerAAccount)
        val authorizedTargetUserIds = PaymentAuthorization.authorizedTargetUserIdsForHistory(
            account = guardianHAccount,
            guardianLinks = listOf(pendingGuardianHLink, revokedGuardianHLink),
            findUserByLearnerProfileId = { userMap[it] }
        )
        assertEquals(
            setOf(guardianHAccount.userId),
            authorizedTargetUserIds,
            "Unlinked/non-approved guardian history must ONLY include guardian's own user ID"
        )
    }

    // -------------------------------------------------------------------------
    // 4. Unrelated User Authorization Tests
    // -------------------------------------------------------------------------

    @Test
    fun unrelatedLearnerIsForbiddenFromViewingOtherLearnerTransaction() {
        val isAuthorized = PaymentAuthorization.isAuthorizedToViewTransaction(
            account = learnerBAccount,
            tx = learnerATransaction,
            beneficiary = learnerAAccount,
            guardianLinks = listOf(approvedGuardianGLink)
        )
        assertFalse(isAuthorized, "Unrelated learner B must NOT be authorized to view learner A's transaction")
    }

    @Test
    fun unrelatedTeacherIsForbiddenFromViewingLearnerTransaction() {
        val isAuthorized = PaymentAuthorization.isAuthorizedToViewTransaction(
            account = teacherAccount,
            tx = learnerATransaction,
            beneficiary = learnerAAccount,
            guardianLinks = listOf(approvedGuardianGLink)
        )
        assertFalse(isAuthorized, "Unrelated teacher must NOT be authorized to view learner A's transaction")
    }

    @Test
    fun unrelatedUserHistoryExcludesOtherUsers() {
        val authorizedTargetUserIds = PaymentAuthorization.authorizedTargetUserIdsForHistory(
            account = learnerBAccount,
            guardianLinks = listOf(approvedGuardianGLink),
            findUserByLearnerProfileId = { learnerAAccount }
        )
        assertEquals(
            setOf(learnerBAccount.userId),
            authorizedTargetUserIds,
            "Unrelated user history target IDs must ONLY contain their own user ID"
        )
    }
}
