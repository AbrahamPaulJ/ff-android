package com.facefusion.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoadStallTest {

    private class Memory : PortraitGuard.Store {
        val map = HashMap<String, String>()
        override fun get(key: String) = map[key]
        override fun put(values: Map<String, String>) { map.putAll(values) }
    }

    @Test fun aStepThatStopsMovingIsReportedOnce() {
        val c = StallClock(3)
        assertEquals(listOf(false, false, true, false, false), List(5) { c.see("lp_gencut run") })
    }

    @Test fun aLoadThatKeepsMovingIsNeverReported() {
        val c = StallClock(3)
        repeat(10) { assertFalse(c.see("step $it")); assertFalse(c.see("step $it")) }
    }

    @Test fun noStepIsNotAStall() {
        val c = StallClock(2)
        repeat(5) { assertFalse(c.see("")) }
    }

    /** A process whose load hung on [stages] and was then closed. */
    private fun hangs(s: Memory, build: Long, vararg stages: String) =
        PortraitGuard(s, build).apply { opening(); stages.forEach { stalled(it) } }

    @Test fun anAppClosedDuringALoadCountsForNothing() {
        val s = Memory()
        repeat(5) { PortraitGuard(s, 116).opening() }   // the process dies here, five times
        assertNull(PortraitGuard(s, 116).refusal())
    }

    @Test fun oneHangIsForgivenAndTwoAreNot() {
        val s = Memory()
        hangs(s, 116, "lp_motion load")
        assertNull(PortraitGuard(s, 116).refusal())
        hangs(s, 116, "lp_gencut run")
        assertTrue(PortraitGuard(s, 116).refusal()!!.contains("lp_gencut run"))
    }

    @Test fun oneLoadStuckOnTwoStepsIsOneHang() {
        val s = Memory()
        hangs(s, 116, "lp_motion load", "lp_gencut load")
        assertNull(PortraitGuard(s, 116).refusal())
    }

    @Test fun aFinishedLoadClearsTheCount() {
        val s = Memory()
        hangs(s, 116, "lp_motion load")
        PortraitGuard(s, 116).apply { opening(); finished() }
        hangs(s, 116, "lp_motion load")
        assertNull(PortraitGuard(s, 116).refusal())
    }

    @Test fun aSlowLoadThatReturnsIsNotRefused() {
        val s = Memory()
        repeat(2) { hangs(s, 116, "lp_gencut load").finished() }
        assertNull(PortraitGuard(s, 116).refusal())
    }

    @Test fun aNewBuildTriesAgain() {
        val s = Memory()
        repeat(2) { hangs(s, 116, "lp_motion load") }
        assertNotNull(PortraitGuard(s, 116).refusal())
        assertNull(PortraitGuard(s, 117).refusal())
    }

    @Test fun askingAgainInSettingsTriesAgain() {
        val s = Memory()
        repeat(2) { hangs(s, 116, "lp_motion load") }
        PortraitGuard(s, 116).forget()
        assertNull(PortraitGuard(s, 116).refusal())
    }

    @Test fun onlyTheLivePortraitSetIsOwned() {
        assertTrue(PortraitGuard.owns("lp_gencut_v68.bin"))
        assertFalse(PortraitGuard.owns("hyperswap load"))
    }
}
