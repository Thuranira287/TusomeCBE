package co.tusome.cbe.backend.payment

import kotlinx.serialization.json.*
import kotlin.test.*

class MpesaPaymentVerificationTest {

    @Test
    fun parseMpesaCallbackSuccessfullyExtractsDataOnSuccess() {
        val payload = buildJsonObject {
            putJsonObject("Body") {
                putJsonObject("stkCallback") {
                    put("MerchantRequestID", "12345-67890")
                    put("CheckoutRequestID", "ws_CO_123456789")
                    put("ResultCode", 0)
                    put("ResultDesc", "The service request is processed successfully.")
                    putJsonObject("CallbackMetadata") {
                        putJsonArray("Item") {
                            add(buildJsonObject { put("Name", "MpesaReceiptNumber"); put("Value", "QWE1234RTY") })
                            add(buildJsonObject { put("Name", "Amount"); put("Value", 300) })
                        }
                    }
                }
            }
        }

        val parsed = parseMpesaCallback(payload)
        assertNotNull(parsed)
        assertEquals("ws_CO_123456789", parsed.checkoutRequestId)
        assertTrue(parsed.success)
        assertEquals("QWE1234RTY", parsed.mpesaReceiptNumber)
        assertEquals(300, parsed.amount)
    }

    @Test
    fun parseMpesaCallbackHandlesFailuresWithoutMetadata() {
        val payload = buildJsonObject {
            putJsonObject("Body") {
                putJsonObject("stkCallback") {
                    put("MerchantRequestID", "12345-67890")
                    put("CheckoutRequestID", "ws_CO_123456789")
                    put("ResultCode", 1032)
                    put("ResultDesc", "Request cancelled by user")
                }
            }
        }

        val parsed = parseMpesaCallback(payload)
        assertNotNull(parsed)
        assertEquals("ws_CO_123456789", parsed.checkoutRequestId)
        assertFalse(parsed.success)
        assertNull(parsed.mpesaReceiptNumber)
        assertNull(parsed.amount)
    }

    @Test
    fun parseMpesaCallbackRejectsInvalidPayloads() {
        val payload = buildJsonObject {
            put("invalid", JsonPrimitive("data"))
        }
        val parsed = parseMpesaCallback(payload)
        assertNull(parsed)
    }
}
