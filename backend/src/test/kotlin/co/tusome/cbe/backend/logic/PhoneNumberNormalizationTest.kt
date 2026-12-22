package co.tusome.cbe.backend.logic

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PhoneNumberNormalizationTest {
    @Test
    fun normalizesKenyanMobileFormatsToE164() {
        assertEquals("+254712345678", PhoneRegistrationService.normalizePhoneNumber("0712345678"))
        assertEquals("+254112345678", PhoneRegistrationService.normalizePhoneNumber("0112345678"))
        assertEquals("+254712345678", PhoneRegistrationService.normalizePhoneNumber("254712345678"))
        assertEquals("+254712345678", PhoneRegistrationService.normalizePhoneNumber("+254712345678"))
        assertEquals("+254712345678", PhoneRegistrationService.normalizePhoneNumber(" 071 234 5678 "))
    }

    @Test
    fun rejectsInvalidAndIncompletePhoneNumbers() {
        assertFailsWith<IllegalArgumentException> {
            PhoneRegistrationService.normalizePhoneNumber("071234567")
        }
        assertFailsWith<IllegalArgumentException> {
            PhoneRegistrationService.normalizePhoneNumber("0201234567")
        }
        assertFailsWith<IllegalArgumentException> {
            PhoneRegistrationService.normalizePhoneNumber("not-a-number")
        }
    }
}
