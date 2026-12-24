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

    @Test fun oneClosedLoadIsForgivenAndTwoAreNot() {
        val s = Memory()
        PortraitGuard(s, 116).opening()                 // the process dies here
        assertNull(PortraitGuard(s, 116).refusal())
        PortraitGuard(s, 116).opening()                 // and here
        assertNotNull(PortraitGuard(s, 116).refusal())
    }

    @Test fun aFinishedLoadClearsTheCount() {
        val g = PortraitGuard(Memory(), 116)
        repeat(5) { g.opening(); g.finished() }
        assertNull(g.refusal())
    }

    @Test fun aStallIsRememberedByTheNextProcessWithItsStep() {
        val s = Memory()
        PortraitGuard(s, 116).apply { opening(); stalled("lp_gencut run") }
        assertTrue(PortraitGuard(s, 116).refusal()!!.contains("lp_gencut run"))
    }

    @Test fun aSlowLoadThatReturnsIsNotRefused() {
        val g = PortraitGuard(Memory(), 116)
        g.opening(); g.stalled("lp_gencut load"); g.finished()
        assertNull(g.refusal())
    }

    @Test fun aNewBuildTriesAgain() {
        val s = Memory()
        PortraitGuard(s, 116).apply { opening(); stalled("lp_motion load") }
        assertNull(PortraitGuard(s, 117).refusal())
    }

    @Test fun deletingTheFilesTriesAgain() {
        val g = PortraitGuard(Memory(), 116)
        g.opening(); g.stalled("lp_motion load"); g.forget()
        assertNull(g.refusal())
    }

    @Test fun onlyTheLivePortraitSetIsOwned() {
        assertTrue(PortraitGuard.owns("lp_gencut_v68.bin"))
        assertFalse(PortraitGuard.owns("hyperswap load"))
    }
}
