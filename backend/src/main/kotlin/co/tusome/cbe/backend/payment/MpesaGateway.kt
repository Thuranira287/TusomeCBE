package co.tusome.cbe.backend.payment

import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.*
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Base64

/**
 * Safaricom Daraja API (Lipa na M-Pesa Online / STK Push). Field names and endpoint
 * shapes here match Safaricom's published API — this is the more stable, better-
 * documented of the two gateways, and I have high confidence in the request/response
 * shapes below. Still genuinely untested (no sandbox credentials were available to
 * actually call this), so budget a real sandbox test — Safaricom provides one free —
 * before going live. See docs/PAYMENTS.md for the exact sandbox setup steps.
 *
 * ALL FOUR CREDENTIALS BELOW COME FROM ENVIRONMENT VARIABLES, NEVER HARDCODED, NEVER
 * SENT TO ANY CLIENT. This class is only ever instantiated and used on the backend.
 */
class MpesaGateway(
    private val consumerKey: String,
    private val consumerSecret: String,
    private val shortcode: String,
    private val passkey: String,
    private val callbackBaseUrl: String,
    private val baseUrl: String = "https://sandbox.safaricom.co.ke" // switch to api.safaricom.co.ke for production — see PAYMENTS.md
) : PaymentGateway {

    private val client = HttpClient(CIO) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
    }

    private suspend fun getAccessToken(): String {
        val credentials = Base64.getEncoder().encodeToString("$consumerKey:$consumerSecret".toByteArray())
        val response: JsonObject = client.get("$baseUrl/oauth/v1/generate") {
            parameter("grant_type", "client_credentials")
            header(HttpHeaders.Authorization, "Basic $credentials")
        }.body()
        return response["access_token"]?.jsonPrimitive?.content
            ?: error("M-Pesa OAuth response had no access_token: $response")
    }

    override suspend fun initiate(transactionId: String, phoneNumber: String, amountKes: Int): InitiateResult {
        return try {
            val token = getAccessToken()
            val timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
            val password = Base64.getEncoder().encodeToString("$shortcode$passkey$timestamp".toByteArray())

            val body = buildJsonObject {
                put("BusinessShortCode", shortcode)
                put("Password", password)
                put("Timestamp", timestamp)
                put("TransactionType", "CustomerPayBillOnline")
                put("Amount", amountKes.toString())
                put("PartyA", phoneNumber)
                put("PartyB", shortcode)
                put("PhoneNumber", phoneNumber)
                put("CallBackURL", "$callbackBaseUrl/v1/subscription/mpesa/callback")
                // Our own transactionId travels as AccountReference so the callback
                // (which only carries Safaricom's own CheckoutRequestID) can still be
                // cross-referenced for manual reconciliation — the primary match is by
                // CheckoutRequestID, stored as providerReference below.
                put("AccountReference", "TUSOME-$transactionId")
                put("TransactionDesc", "Tusome CBE subscription")
            }

            val response: JsonObject = client.post("$baseUrl/mpesa/stkpush/v1/processrequest") {
                header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(body)
            }.body()

            val responseCode = response["ResponseCode"]?.jsonPrimitive?.content
            val checkoutRequestId = response["CheckoutRequestID"]?.jsonPrimitive?.content

            if (responseCode == "0" && checkoutRequestId != null) {
                InitiateResult(success = true, providerReference = checkoutRequestId,
                    message = "Enter your M-Pesa PIN on your phone to complete payment.")
            } else {
                val desc = response["ResponseDescription"]?.jsonPrimitive?.content ?: "Unknown error"
                InitiateResult(success = false, providerReference = null, message = "M-Pesa request failed: $desc")
            }
        } catch (e: Exception) {
            InitiateResult(success = false, providerReference = null, message = "Couldn't reach M-Pesa — try again shortly.")
        }
    }
}

/**
 * Parses Safaricom's STK callback payload. Real shape (per Daraja's published docs):
 * { "Body": { "stkCallback": { "MerchantRequestID", "CheckoutRequestID", "ResultCode",
 *   "ResultDesc", "CallbackMetadata": { "Item": [ {"Name","Value"}, ... ] } } } }
 * CallbackMetadata is ONLY present when ResultCode == 0 (success) — a cancelled or
 * failed payment has no metadata, handled here by returning nulls, not crashing.
 */
data class MpesaCallbackResult(
    val checkoutRequestId: String,
    val success: Boolean,
    val resultDesc: String,
    val mpesaReceiptNumber: String?,
    val amount: Int?
)

fun parseMpesaCallback(json: JsonObject): MpesaCallbackResult? {
    val stkCallback = json["Body"]?.jsonObject?.get("stkCallback")?.jsonObject ?: return null
    val checkoutRequestId = stkCallback["CheckoutRequestID"]?.jsonPrimitive?.content ?: return null
    val resultCode = stkCallback["ResultCode"]?.jsonPrimitive?.intOrNull ?: -1
    val resultDesc = stkCallback["ResultDesc"]?.jsonPrimitive?.content ?: ""
    val success = resultCode == 0

    var receiptNumber: String? = null
    var amount: Int? = null
    if (success) {
        val items = stkCallback["CallbackMetadata"]?.jsonObject?.get("Item")?.jsonArray
        items?.forEach { item ->
            val obj = item.jsonObject
            when (obj["Name"]?.jsonPrimitive?.content) {
                "MpesaReceiptNumber" -> receiptNumber = obj["Value"]?.jsonPrimitive?.content
                // Daraja serializes Amount as a JSON number. Reject fractional or
                // out-of-range values instead of truncating them into a false match.
                "Amount" -> amount = obj["Value"]?.jsonPrimitive?.content
                    ?.toBigDecimalOrNull()
                    ?.let { runCatching { it.intValueExact() }.getOrNull() }
            }
        }
    }
    return MpesaCallbackResult(checkoutRequestId, success, resultDesc, receiptNumber, amount)
}
