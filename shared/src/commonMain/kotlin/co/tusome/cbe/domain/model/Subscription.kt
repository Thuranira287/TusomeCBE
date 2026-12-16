package co.tusome.cbe.domain.model

import kotlinx.serialization.Serializable

/**
 * SECURITY PRINCIPLE THIS WHOLE FEATURE IS BUILT AROUND, stated once here because
 * every other file in the payments feature refers back to it: entitlement is decided
 * SERVER-SIDE, ON EVERY GATED REQUEST, never cached as a trusted client-side flag.
 * A pirated/rebuilt client has nothing to patch out, because the client never holds
 * the "am I allowed to do this" decision — it only ever asks the server, every time.
 * See backend/logic/AccessGate.kt, which is the single function every gated route
 * calls; there is deliberately no second code path that skips it.
 */
@Serializable
enum class AccountType { STUDENT, TEACHER, GUARDIAN }

@Serializable
enum class SubscriptionStatus { TRIAL, ACTIVE, EXPIRED }

@Serializable
data class SubscriptionState(
    val accountType: String,
    val status: String,               // one of SubscriptionStatus — string for wire stability
    val trialEndsAt: Long,
    val subscriptionExpiresAt: Long?,  // null until a payment has ever succeeded
    val monthlyPriceKes: Int
)

/**
 * Pricing is a business decision, not an engineering one — these are defaults meant
 * to be cheap enough to not be a barrier ("realistic and cheap to enable selling" per
 * the brief), read from environment variables on the backend so they can be changed
 * without a client release. Kept here too so the client can render a price BEFORE
 * initiating payment without an extra round trip; the backend remains the source of
 * truth actually charged — never trust a client-supplied amount for a real charge.
 */
object DefaultPricing {
    const val STUDENT_MONTHLY_KES = 150
    const val TEACHER_MONTHLY_KES = 300
    const val TRIAL_DAYS = 30
}

@Serializable
enum class PaymentProvider { MPESA, AIRTEL }

@Serializable
enum class PaymentStatus { PENDING, COMPLETED, FAILED, CANCELLED }

@Serializable
data class InitiatePaymentRequest(
    val provider: String,
    val phoneNumber: String,
    /** Set when a GUARDIAN is paying for a linked learner instead of themselves —
     *  null means "pay for my own account" (the original, still-default behavior). */
    val payForLearnerProfileId: String? = null
)

@Serializable
data class InitiatePaymentResponse(
    val transactionId: String,
    val status: String,
    val message: String  // e.g. "Enter your M-Pesa PIN on your phone to complete payment"
)

@Serializable
data class PaymentStatusResponse(val transactionId: String, val status: String, val subscription: SubscriptionState?)
