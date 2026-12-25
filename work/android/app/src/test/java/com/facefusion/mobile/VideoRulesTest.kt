package com.facefusion.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoRulesTest {

    @Test fun framesStoredAfterALaterOneAreStillRead() {
        // 25 fps, end mark at 200 ms, in the order the file holds them.
        val file = listOf(0L, 160_000, 80_000, 40_000, 120_000, 320_000, 240_000, 200_000, 280_000)
        val end = 200_000L
        val read = file.takeWhile { !VideoRules.pastEnd(it, end) }
        assertEquals(listOf(0L, 40_000, 80_000, 120_000, 160_000, 200_000),
                     read.filter { it <= end }.sorted())
    }

    @Test fun readingDoesStop() {
        assertTrue(VideoRules.pastEnd(1_200_001, 200_000))
    }

    @Test fun aRateOfNothingIsTakenAsThirty() {
        assertEquals(30, VideoRules.frameRate(0))
        assertEquals(30, VideoRules.frameRate(-1))
        assertEquals(30, VideoRules.frameRate(null))
        assertEquals(24, VideoRules.frameRate(24))
    }

    @Test fun aClipWithNoEndMarkIsReadToItsEnd() {
        assertFalse(VideoRules.pastEnd(0, Long.MAX_VALUE))
        assertFalse(VideoRules.pastEnd(7_200_000_000, Long.MAX_VALUE))
    }
}
