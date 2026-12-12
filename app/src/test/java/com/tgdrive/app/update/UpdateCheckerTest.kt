package com.tgdrive.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateCheckerTest {
    @Test
    fun tagWithPrefixGivesRunNumber() {
        assertEquals(12, UpdateChecker.versionCodeFromTag("v0.1.12"))
    }

    @Test
    fun tagWithoutPrefixAndWithSpacesWorks() {
        assertEquals(7, UpdateChecker.versionCodeFromTag(" 0.1.7 "))
    }

    @Test
    fun largerRunNumberIsNewer() {
        val old = UpdateChecker.versionCodeFromTag("v0.1.9")!!
        val new = UpdateChecker.versionCodeFromTag("v0.1.10")!!
        assert(new > old)
    }

    @Test
    fun garbageTagGivesNull() {
        assertNull(UpdateChecker.versionCodeFromTag("latest"))
    }
}
