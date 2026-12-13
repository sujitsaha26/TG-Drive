package com.tgdrive.app.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LockLogicTest {
    @Test
    fun pinMustBeFourDigits() {
        assertTrue(LockLogic.isValidPin("0123"))
        assertFalse(LockLogic.isValidPin("123"))
        assertFalse(LockLogic.isValidPin("12345"))
        assertFalse(LockLogic.isValidPin("12a4"))
        assertFalse(LockLogic.isValidPin(""))
    }

    @Test
    fun correctPinMatchesAndWrongPinDoesNot() {
        val stored = LockLogic.newHash("4821")
        assertTrue(LockLogic.matches("4821", stored))
        assertFalse(LockLogic.matches("4822", stored))
    }

    @Test
    fun hashDoesNotContainThePinAndUsesAFreshSalt() {
        val a = LockLogic.newHash("1234")
        val b = LockLogic.newHash("1234")
        assertNotEquals(a, b)
        assertFalse(a.contains("1234"))
    }

    @Test
    fun brokenStoredValueNeverMatches() {
        assertFalse(LockLogic.matches("1234", "garbage"))
        assertFalse(LockLogic.matches("1234", "zz:yy"))
        assertFalse(LockLogic.matches("1234", ""))
    }

    @Test
    fun lockoutGrowsEveryFiveWrongTries() {
        assertEquals(0L, LockLogic.lockoutMillis(1))
        assertEquals(0L, LockLogic.lockoutMillis(4))
        assertEquals(30_000L, LockLogic.lockoutMillis(5))
        assertEquals(0L, LockLogic.lockoutMillis(6))
        assertEquals(60_000L, LockLogic.lockoutMillis(10))
        assertEquals(300_000L, LockLogic.lockoutMillis(100))
    }

    @Test
    fun relocksOnlyAfterTheDelay() {
        assertFalse(LockLogic.shouldLock(null, 1_000, 0))
        assertTrue(LockLogic.shouldLock(1_000, 1_000, 0))
        assertFalse(LockLogic.shouldLock(1_000, 30_000, 60_000))
        assertTrue(LockLogic.shouldLock(1_000, 61_000, 60_000))
    }
}
