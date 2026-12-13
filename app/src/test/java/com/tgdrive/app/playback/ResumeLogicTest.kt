package com.tgdrive.app.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class ResumeLogicTest {
    @Test
    fun midwayPositionIsRemembered() {
        assertEquals(60_000L, ResumeLogic.positionToStore(60_000, 600_000))
    }

    @Test
    fun veryEarlyPositionIsForgotten() {
        assertEquals(0L, ResumeLogic.positionToStore(2_000, 600_000))
    }

    @Test
    fun almostFinishedIsForgotten() {
        assertEquals(0L, ResumeLogic.positionToStore(597_000, 600_000))
        assertEquals(0L, ResumeLogic.positionToStore(600_000, 600_000))
    }

    @Test
    fun unknownDurationStillRemembers() {
        assertEquals(10_000L, ResumeLogic.positionToStore(10_000, null))
    }
}
