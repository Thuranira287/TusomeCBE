package co.tusome.cbe.backend.payment

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AirtelPaymentVerificationTest {

    @Test
    fun successfulCallbackIncludesProviderAmount() {
        val payload = buildJsonObject {
            putJsonObject("transaction") {
                put("id", "airtel-tx-123")
                put("status_code", "TS")
                put("message", "Success")
                put("amount", "300")
            }
        }

        val parsed = parseAirtelCallback(payload)

        assertNotNull(parsed)
        assertTrue(parsed.success)
        assertEquals("airtel-tx-123", parsed.transactionId)
        assertEquals(300, parsed.amountKes)
    }

    @Test
    fun successfulCallbackWithoutAmountCannotBeReconciled() {
        val payload = buildJsonObject {
            putJsonObject("transaction") {
                put("id", "airtel-tx-123")
                put("status_code", "TS")
                put("message", "Success")
            }
        }

        val parsed = parseAirtelCallback(payload)

        assertNotNull(parsed)
        assertTrue(parsed.success)
        assertNull(parsed.amountKes)
    }

    @Test
    fun nonSuccessCallbackDoesNotBecomeSuccessful() {
        val payload = buildJsonObject {
            putJsonObject("transaction") {
                put("id", "airtel-tx-123")
                put("status_code", "TF")
                put("message", "Failed")
                put("amount", "300")
            }
        }

        val parsed = parseAirtelCallback(payload)

        assertNotNull(parsed)
        assertFalse(parsed.success)
        assertEquals(300, parsed.amountKes)
    }

    @Test
    fun malformedCallbackIsRejected() {
        val payload = buildJsonObject { put("unexpected", "payload") }
        assertNull(parseAirtelCallback(payload))
    }
}
