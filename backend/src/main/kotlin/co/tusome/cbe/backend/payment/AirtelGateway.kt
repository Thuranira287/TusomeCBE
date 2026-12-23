package co.tusome.cbe.backend.payment

import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.*

/**
 * Airtel Money Collections API (push-to-pay / USSD prompt). LOWER CONFIDENCE THAN
 * MpesaGateway — stated directly rather than presented with equal certainty: Airtel's
 * exact field names, endpoint versioning, and callback shape are less stable and less
 * publicly documented than Safaricom's Daraja API, and I could not verify current
 * field names against live documentation from this sandbox. What's below follows the
 * generally-documented OAuth2-client-credentials + collection-request pattern Airtel
 * Africa's API uses, but treat every field name here as "needs verification against
 * Airtel's current developer portal docs" before a real sandbox test — not as
 * confirmed-correct the way MpesaGateway's fields are.
 *
 * Same credential-handling rule as M-Pesa: environment variables only, backend-only,
 * never sent to any client.
 */
class AirtelGateway(
    private val clientId: String,
    private val clientSecret: String,
    private val callbackBaseUrl: String,
    private val baseUrl: String = "https://openapiuat.airtel.africa" // UAT/sandbox host — swap for the production host per Airtel's docs before going live
) : PaymentGateway {

    private val client = HttpClient(CIO) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
    }

    private suspend fun getAccessToken(): String {
        val body = buildJsonObject {
            put("client_id", clientId)
            put("client_secret", clientSecret)
            put("grant_type", "client_credentials")
        }
        val response: JsonObject = client.post("$baseUrl/auth/oauth2/token") {
            contentType(ContentType.Application.Json)
            setBody(body)
        }.body()
        return response["access_token"]?.jsonPrimitive?.content
            ?: error("Airtel OAuth response had no access_token: $response")
    }

    override suspend fun initiate(transactionId: String, phoneNumber: String, amountKes: Int): InitiateResult {
        return try {
            val token = getAccessToken()
            // Airtel's msisdn field is documented as the local subscriber number
            // WITHOUT the country code (unlike M-Pesa's PhoneNumber, which wants the
            // full 254... form) — strip the "254" prefix our normalizer added.
            val localNumber = phoneNumber.removePrefix("254")

            val body = buildJsonObject {
                put("reference", "Tusome CBE Subscription")
                putJsonObject("subscriber") {
                    put("country", "KE")
                    put("currency", "KES")
                    put("msisdn", localNumber)
                }
                putJsonObject("transaction") {
                    put("amount", amountKes)
                    put("country", "KE")
                    put("currency", "KES")
                    put("id", transactionId)
                }
            }

            val response: JsonObject = client.post("$baseUrl/merchant/v1/payments/") {
                header(HttpHeaders.Authorization, "Bearer $token")
                header("X-Country", "KE")
                header("X-Currency", "KES")
                contentType(ContentType.Application.Json)
                setBody(body)
            }.body()

            val success = response["status"]?.jsonObject?.get("success")?.jsonPrimitive?.booleanOrNull ?: false
            if (success) {
                val providerTxId = response["data"]?.jsonObject?.get("transaction")?.jsonObject
                    ?.get("id")?.jsonPrimitive?.content ?: transactionId
                InitiateResult(success = true, providerReference = providerTxId,
                    message = "Approve the payment prompt on your phone to complete payment.")
            } else {
                val msg = response["status"]?.jsonObject?.get("message")?.jsonPrimitive?.content ?: "Unknown error"
                InitiateResult(success = false, providerReference = null, message = "Airtel Money request failed: $msg")
            }
        } catch (e: Exception) {
            InitiateResult(success = false, providerReference = null, message = "Couldn't reach Airtel Money — try again shortly.")
        }
    }
}

/**
 * Airtel's callback shape is the least-certain part of this integration — verify
 * against their current webhook documentation before relying on this in production.
 * Written defensively (nullable throughout, never throws on an unexpected shape) so a
 * field-name mismatch fails safe (transaction stays PENDING for manual reconciliation)
 * rather than crashing the callback handler.
 */
data class AirtelCallbackResult(val transactionId: String, val success: Boolean, val statusMessage: String, val amountKes: Int?)

fun parseAirtelCallback(json: JsonObject): AirtelCallbackResult? {
    val transaction = json["transaction"]?.jsonObject ?: return null
    val id = transaction["id"]?.jsonPrimitive?.content ?: return null
    val statusCode = transaction["status_code"]?.jsonPrimitive?.content ?: ""
    val message = transaction["message"]?.jsonPrimitive?.content ?: ""
    val amountKes = transaction["amount"]?.jsonPrimitive?.content?.toBigDecimalOrNull()
        ?.takeIf { it.stripTrailingZeros().scale() <= 0 }
        ?.toInt()
    // "TS" (transaction successful) is Airtel's documented success code — verify this
    // against current docs too; treat anything else as failed rather than assume success.
    val success = statusCode.equals("TS", ignoreCase = true)
    return AirtelCallbackResult(id, success, message, amountKes)
}
