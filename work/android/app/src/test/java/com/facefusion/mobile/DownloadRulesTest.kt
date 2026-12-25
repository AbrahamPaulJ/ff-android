package com.facefusion.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadRulesTest {

    @Test fun aBetterSetPublishedLaterIsOffered() {
        val chain = listOf("v81s97", "v81", "v73", "v68")
        val hosted = setOf("v68", "v73", "v81")
        assertEquals("v81", DownloadRules.betterSet("v73", chain, emptySet()) { it in hosted })
        assertEquals("v81s97", DownloadRules.betterSet("v73", chain, emptySet()) { it in hosted + "v81s97" })
    }

    @Test fun aSetThisPhoneRefusedIsNotOfferedAgain() {
        val hosted = setOf("v68", "v73", "v81")
        val chain = listOf("v81s97", "v81", "v73")
        assertEquals(null, DownloadRules.betterSet("v73", chain, setOf("v81")) { it in hosted })
        // One published since is still new to it.
        assertEquals("v81s97", DownloadRules.betterSet("v73", chain, setOf("v81")) { it in hosted + "v81s97" })
    }

    @Test fun nothingIsOfferedToAPhoneOnItsBestSet() {
        val hosted = setOf("v68", "v73", "v79")
        assertEquals(null, DownloadRules.betterSet("v79", listOf("v79", "v73", "v68"), emptySet()) { it in hosted })
        // A better one that is not published, and a worse one that is.
        assertEquals(null, DownloadRules.betterSet("v73", listOf("v81", "v73", "v68"), emptySet()) { it in hosted })
        // The other runtime has one set, and it is not in the chip's chain.
        assertEquals(null, DownloadRules.betterSet("ncnn", listOf("v79", "v73"), emptySet()) { it in hosted })
    }

    @Test fun aSetIsInUseOnlyWhenItIsWhole() {
        assertEquals(listOf("fan2d_v81.bin", "arcface_v81.bin", "yoloface_v81.bin"),
                     DownloadRules.detectorLast(
                         listOf("yoloface_v81.bin", "fan2d_v81.bin", "arcface_v81.bin"),
                         ModelPaths.filesFor("v81", "yoloface")))
    }

    private val checker = 11_437_456L   // nsfw_2_sim.ncnn.bin, issue #24

    @Test fun aFullPhoneIsToldBothNumbers() {
        assertEquals("not enough storage: 43 MB needed, 5 MB free",
                     DownloadRules.noSpace(checker, 5L * 1048576))
    }

    @Test fun roomEnoughIsNotAnError() {
        assertNull(DownloadRules.noSpace(checker, checker + DownloadRules.SPARE_BYTES))
        assertNull(DownloadRules.noSpace(0, 0))
    }

    @Test fun aBlockPageIsNotTheFile() {
        assertNotNull(DownloadRules.wrongLength(0, 1167, checker))
    }

    @Test fun theWholeFileAndAResumedRestAreTheFile() {
        assertNull(DownloadRules.wrongLength(0, checker, checker))
        assertNull(DownloadRules.wrongLength(4_000_000, checker - 4_000_000, checker))
        assertNull(DownloadRules.wrongLength(0, -1, checker))
    }

    @Test fun aBusyServerDoesNotCostTheBytesAlreadyHere() {
        for (c in listOf(403, 404, 408, 429, 500, 503))
            assertFalse("$c", DownloadRules.partIsStale(c))
        assertTrue(DownloadRules.partIsStale(416))
    }

    @Test fun onlyAPartialAnswerContinuesTheFile() {
        assertEquals(4_000_000L, DownloadRules.bodyStart(4_000_000, 206))
        assertEquals(0L, DownloadRules.bodyStart(4_000_000, 200))
        assertEquals(0L, DownloadRules.bodyStart(0, 200))
    }

    @Test fun aPageAnsweredToAResumeIsRefusedBeforeThePartIsTouched() {
        // The two questions fetch() asks, in its order: where the body starts, then whether
        // it is the right length from there. A 1167 byte page fails the second, and only
        // an answer that passes it may replace what is on disk.
        val start = DownloadRules.bodyStart(4_000_000, 200)
        assertNotNull(DownloadRules.wrongLength(start, 1167, checker))
        assertNull(DownloadRules.wrongLength(start, checker, checker))
    }

    @Test fun aPageOfUnknownLengthDoesNotReplaceTheBytesAlreadyHere() {
        // A 200 with no Content-Length, to a request that asked to continue.
        assertNotNull(DownloadRules.blindRestart(4_000_000, DownloadRules.bodyStart(4_000_000, 200), -1))
        // The whole file with its length, a real continuation, and a first try are all taken.
        assertNull(DownloadRules.blindRestart(4_000_000, 0, checker))
        assertNull(DownloadRules.blindRestart(4_000_000, DownloadRules.bodyStart(4_000_000, 206), -1))
        assertNull(DownloadRules.blindRestart(0, 0, -1))
    }

    @Test fun aPageThatEndedByItselfIsNotTheStartOfTheFile() {
        assertFalse(DownloadRules.keepShortPart(lengthDeclared = false))
        assertTrue(DownloadRules.keepShortPart(lengthDeclared = true))
    }

    @Test fun namedFilesAreAskedOfTheSetInUseBeforeABetterOne() {
        // Running v73, and a better set has been published since it was downloaded.
        assertEquals(listOf("v73", "v81s97", "v68"),
                     DownloadRules.manifestOrder("v73", listOf("v81s97", "v73", "v68")))
        // Already on the best one: the chain as it was.
        assertEquals(listOf("v81", "v73"), DownloadRules.manifestOrder("v81", listOf("v81", "v73")))
        assertEquals(listOf("ncnn"), DownloadRules.manifestOrder("ncnn", listOf("ncnn")))
        // A probe that found nothing adds nothing.
        assertEquals(listOf("v73"), DownloadRules.manifestOrder("", listOf("v73")))
    }

    @Test fun onlyAnswersThatCanChangeAreAskedAgain() {
        for (c in listOf(408, 416, 429, 500, 503)) assertTrue("$c", DownloadRules.retryable(c))
        for (c in listOf(401, 403, 404, 451)) assertFalse("$c", DownloadRules.retryable(c))
    }

    @Test fun androidsFullDiskMessageIsRecognised() {
        assertTrue(DownloadRules.diskFull("write failed: ENOSPC (No space left on device)"))
        assertFalse(DownloadRules.diskFull("unexpected end of stream"))
    }
}
