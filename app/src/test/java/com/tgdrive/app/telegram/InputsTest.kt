package com.tgdrive.app.telegram

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InputsTest {
    private val goodHash = "0123456789abcdef0123456789abcdef"

    @Test
    fun validCredentialsAreAccepted() {
        assertEquals(ApiCredentials(12345, goodHash), ApiCredentialsParser.parse(" 12345 ", goodHash))
    }

    @Test
    fun uppercaseHashIsNormalized() {
        assertEquals(goodHash, ApiCredentialsParser.parse("1", goodHash.uppercase())?.apiHash)
    }

    @Test
    fun badApiIdIsRejected() {
        assertNull(ApiCredentialsParser.parse("abc", goodHash))
        assertNull(ApiCredentialsParser.parse("0", goodHash))
        assertNull(ApiCredentialsParser.parse("-5", goodHash))
    }

    @Test
    fun badHashIsRejected() {
        assertNull(ApiCredentialsParser.parse("1", "short"))
        assertNull(ApiCredentialsParser.parse("1", goodHash + "0"))
        assertNull(ApiCredentialsParser.parse("1", "zzzz456789abcdef0123456789abcdef"))
    }

    @Test
    fun phoneKeepsOnlyDigitsAndNeedsPlus() {
        assertEquals("8801712345678", PhoneNumbers.normalize("+880 1712-345678"))
        assertNull(PhoneNumbers.normalize("01712345678"))
        assertNull(PhoneNumbers.normalize("+12"))
        assertNull(PhoneNumbers.normalize("+1234567890123456"))
    }
}
