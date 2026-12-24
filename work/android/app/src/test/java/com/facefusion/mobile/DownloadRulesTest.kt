package com.facefusion.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadRulesTest {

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

    @Test fun aPageThatEndedByItselfIsNotTheStartOfTheFile() {
        assertFalse(DownloadRules.keepShortPart(lengthDeclared = false))
        assertTrue(DownloadRules.keepShortPart(lengthDeclared = true))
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
