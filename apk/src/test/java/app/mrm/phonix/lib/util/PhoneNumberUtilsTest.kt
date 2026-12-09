package app.mrm.phonix.lib.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNumberUtilsTest {
    @Test
    fun plusIsKeptInTelLinks() {
        assertEquals("+8801712345678", PhoneNumberUtils.numberFromDialData("tel:+8801712345678"))
    }

    @Test
    fun percentEscapesAreDecoded() {
        assertEquals("+8801712345678", PhoneNumberUtils.numberFromDialData("tel:%2B8801712345678"))
        assertEquals("*123#", PhoneNumberUtils.numberFromDialData("tel:*123%23"))
    }

    @Test
    fun missingDataGivesEmptyNumber() {
        assertEquals("", PhoneNumberUtils.numberFromDialData(null))
        assertEquals("", PhoneNumberUtils.numberFromDialData(""))
    }

    @Test
    fun detectsSipUris() {
        assertTrue(PhoneNumberUtils.isUri("alice@example.com"))
        assertTrue(PhoneNumberUtils.isUri("alice%40example.com"))
        assertFalse(PhoneNumberUtils.isUri("+8801712345678"))
        assertFalse(PhoneNumberUtils.isUri(null))
    }

    @Test
    fun detectsSecretCodes() {
        assertTrue(PhoneNumberUtils.isSecretCode("*#*#4636#*#*"))
        assertFalse(PhoneNumberUtils.isSecretCode("*#06#"))
    }
}
