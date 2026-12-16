package co.tusome.cbe.backend.payment

import kotlinx.serialization.Serializable

/**
 * Common contract both M-Pesa and Airtel implementations satisfy. Neither
 * implementation ever runs on the client — see AccessGate.kt's doc comment for why
 * that boundary matters for anti-piracy, not just secret-key hygiene.
 */
interface PaymentGateway {
    /** Initiates a push-to-phone payment prompt. Returns immediately; the actual
     *  result arrives later via the provider's webhook callback — this is why
     *  PaymentTransaction exists as PENDING until the callback resolves it. */
    suspend fun initiate(transactionId: String, phoneNumber: String, amountKes: Int): InitiateResult
}

data class InitiateResult(val success: Boolean, val providerReference: String?, val message: String)

@kotlinx.serialization.Serializable
data class PaymentTransaction(
    val transactionId: String,
    val accountUserId: String,
    val provider: String,          // "MPESA" | "AIRTEL"
    val phoneNumber: String,
    val amountKes: Int,
    val status: String,            // PENDING | COMPLETED | FAILED | CANCELLED
    val providerReference: String? = null,   // CheckoutRequestID (M-Pesa) or transaction id (Airtel)
    val providerReceiptNumber: String? = null, // M-Pesa receipt number, once confirmed
    val createdAt: Long,
    val resolvedAt: Long? = null
)

/**
 * Normalizes a Kenyan phone number to the 2547XXXXXXXX / 2541XXXXXXXX format both
 * Safaricom and Airtel APIs expect. Rejects anything that doesn't look like a real
 * Kenyan mobile number rather than silently passing through something malformed to
 * a paid API call.
 */
fun normalizeKenyanPhoneNumber(raw: String): String? {
    val digits = raw.filter { it.isDigit() }
    return when {
        digits.startsWith("254") && digits.length == 12 -> digits
        digits.startsWith("0") && digits.length == 10 -> "254" + digits.substring(1)
        digits.startsWith("7") && digits.length == 9 -> "254$digits"
        digits.startsWith("1") && digits.length == 9 -> "254$digits" // Safaricom's newer 01xxxxxxxx range
        else -> null
    }
}
