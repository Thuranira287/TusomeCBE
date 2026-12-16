package co.tusome.cbe.backend.logic

import co.tusome.cbe.domain.model.DefaultPricing
import co.tusome.cbe.domain.model.SubscriptionState
import co.tusome.cbe.domain.model.SubscriptionStatus

/**
 * WHY THIS FILE EXISTS AND WHY IT'S THE ONLY ONE OF ITS KIND:
 * Anti-piracy for a subscription feature isn't a client-side lock — a modified APK
 * can patch out any client-side check trivially. The only thing that actually works
 * is: the client has no opinion on whether it's entitled, and every single gated
 * action asks the server fresh, every time. This file is that single source of
 * truth. Every gated route in Application.kt calls `checkAccess(...)` and responds
 * 402 Payment Required if it returns false — there is deliberately no second
 * "isSubscribed" check anywhere else in the codebase, because a second check is a
 * second place for one of them to be wrong or bypassed.
 *
 * Pricing defaults come from co.tusome.cbe.domain.model.DefaultPricing (shared with
 * the client so it can render a price before payment), but environment variables
 * (STUDENT_MONTHLY_PRICE_KES, TEACHER_MONTHLY_PRICE_KES — see Application.kt's
 * startup) can override them without a client release, since pricing is a business
 * decision that will change, not a constant that should require a redeploy of every
 * platform to adjust.
 */
object AccessGate {

    fun trialEndsAt(accountCreatedAt: Long): Long =
        accountCreatedAt + DefaultPricing.TRIAL_DAYS * 24L * 60 * 60 * 1000

    fun subscriptionState(
        accountType: String,
        accountCreatedAt: Long,
        subscriptionExpiresAt: Long?,
        studentPriceKes: Int,
        teacherPriceKes: Int
    ): SubscriptionState {
        val now = System.currentTimeMillis()
        val trialEnd = trialEndsAt(accountCreatedAt)
        val price = if (accountType == "TEACHER") teacherPriceKes else studentPriceKes

        val status = when {
            subscriptionExpiresAt != null && subscriptionExpiresAt > now -> SubscriptionStatus.ACTIVE
            now < trialEnd -> SubscriptionStatus.TRIAL
            else -> SubscriptionStatus.EXPIRED
        }

        return SubscriptionState(
            accountType = accountType,
            status = status.name,
            trialEndsAt = trialEnd,
            subscriptionExpiresAt = subscriptionExpiresAt,
            monthlyPriceKes = price
        )
    }

    /**
     * The actual gate — but READ THIS BEFORE CALLING IT FROM A NEW ROUTE.
     * GUARDIAN accounts always pass here, unconditionally. That's correct ONLY for
     * checking "can this guardian view a dashboard" — guardians never pay, so they
     * should never be blocked from viewing. It is NOT correct for gating any
     * learner/teacher CONTENT feature (tutor, exercises, discussions, exams, scheme
     * generation) — a guardian has no legitimate reason to call those routes at all,
     * and passing the caller's own role into this function from such a route would
     * let anyone bypass the entire paywall by simply signing up as GUARDIAN instead
     * of LEARNER. This exact mistake was made and fixed once already — see
     * Application.kt's requireActiveSubscription(), which now rejects GUARDIAN
     * outright before ever calling this function. If you add a new gated content
     * route, call requireActiveSubscription() (or replicate its GUARDIAN-rejection
     * check first), never call checkAccess() directly with an unfiltered caller role.
     */
    fun checkAccess(
        accountRole: String,
        accountCreatedAt: Long,
        subscriptionExpiresAt: Long?,
        studentPriceKes: Int,
        teacherPriceKes: Int
    ): Boolean {
        if (accountRole == "GUARDIAN") return true
        val accountType = if (accountRole == "TEACHER") "TEACHER" else "STUDENT"
        val state = subscriptionState(accountType, accountCreatedAt, subscriptionExpiresAt, studentPriceKes, teacherPriceKes)
        return state.status != SubscriptionStatus.EXPIRED.name
    }
}
