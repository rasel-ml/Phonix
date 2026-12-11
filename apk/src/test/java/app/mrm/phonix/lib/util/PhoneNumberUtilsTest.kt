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

    @Test
    fun cursorMapsBetweenDisplayAndBareNumber() {
        val shown = "012 345-67"
        assertEquals(0, PhoneNumberUtils.rawIndexOf(shown, 0))
        assertEquals(3, PhoneNumberUtils.rawIndexOf(shown, 4))
        assertEquals(8, PhoneNumberUtils.rawIndexOf(shown, shown.length))
        assertEquals(0, PhoneNumberUtils.displayIndexOf(shown, 0))
        assertEquals(3, PhoneNumberUtils.displayIndexOf(shown, 3))
        assertEquals(5, PhoneNumberUtils.displayIndexOf(shown, 4))
        assertEquals(shown.length, PhoneNumberUtils.displayIndexOf(shown, 99))
    }
}
