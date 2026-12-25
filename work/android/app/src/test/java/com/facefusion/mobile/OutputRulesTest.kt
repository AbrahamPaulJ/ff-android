package com.facefusion.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OutputRulesTest {

    private val folder = listOf("swapped_1.mp4", "swapped_2_3.mp4", "portrait_4.mp4", "live_5.mp4",
                                "live_mux_678.mp4", "selftest.mp4", "swapped_9.txt", "models")

    @Test fun everyKindOfOutputIsSwept() {
        assertEquals(listOf("swapped_1.mp4", "swapped_2_3.mp4", "portrait_4.mp4", "live_5.mp4",
                            "live_mux_678.mp4"),
                     OutputRules.orphans(folder, null))
    }

    @Test fun theResultOnScreenStays() {
        for (shown in listOf("swapped_1.mp4", "portrait_4.mp4", "live_5.mp4"))
            assertFalse(shown, shown in OutputRules.orphans(folder, shown))
        assertEquals(4, OutputRules.orphans(folder, "live_5.mp4").size)
    }

    @Test fun whatIsNotAnOutputIsNeverSwept() {
        val swept = OutputRules.orphans(folder, null)
        assertFalse("selftest.mp4" in swept)
        assertFalse("swapped_9.txt" in swept)
        assertFalse("models" in swept)
    }

    @Test fun aRecordingIsKeptForWhatItHolds() {
        assertTrue(OutputRules.keepRecording(closed = true, pictures = 1))
        assertFalse(OutputRules.keepRecording(closed = true, pictures = 0))
        assertFalse(OutputRules.keepRecording(closed = false, pictures = 900))
    }

    @Test fun aRebuiltScreenDoesNotSweepAgain() {
        // The recording the old screen is still closing would be among the files.
        assertTrue(OutputRules.firstSweep())
        assertFalse(OutputRules.firstSweep())
    }
}
