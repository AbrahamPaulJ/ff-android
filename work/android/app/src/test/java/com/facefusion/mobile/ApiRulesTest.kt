package com.facefusion.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiRulesTest {

    @Test fun aClipNobodyWasSwappedInIsNotAResult() {
        assertEquals("no face detected", ApiRules.nothingSwapped(SwapEffect.NO_FACE))
        assertEquals("the swap ran but the face did not change",
                     ApiRules.nothingSwapped(SwapEffect.UNCHANGED))
        // One swapped frame is enough, and so is a request that asked for no swap.
        assertEquals(null, ApiRules.nothingSwapped(SwapEffect.DONE))
    }

    @Test fun bothHalvesOfAnInterruptedRequestAreSwept() {
        for (n in listOf("api_in.mp4", "api_in_123.mp4", "api_out.mp4", "api_out_123.mp4"))
            assertTrue(n, ApiRules.isLeftover(n))
        // The screen's own files live in the same folder.
        for (n in listOf("target.mp4", "voice.m4a", "batch_2.mp4", "live_mic_1.m4a"))
            assertFalse(n, ApiRules.isLeftover(n))
    }

    @Test fun aScriptSendsNoOriginAndIsServed() {
        assertTrue(ApiRules.sameSite("192.0.2.7:8760", null))
        assertTrue(ApiRules.sameSite("192.0.2.7:8760", ""))
        assertTrue(ApiRules.sameSite(null, null))
    }

    @Test fun thePageThisServerServesIsServed() {
        assertTrue(ApiRules.sameSite("127.0.0.1:8760", "http://127.0.0.1:8760"))
        // Through `adb forward tcp:9000 tcp:8760`: the browser names the port it used, twice.
        assertTrue(ApiRules.sameSite("localhost:9000", "http://localhost:9000"))
        assertTrue(ApiRules.sameSite("LocalHost:9000", "http://localhost:9000"))
        assertTrue(ApiRules.sameSite("[::1]:8760", "http://[::1]:8760"))
    }

    @Test fun aPageOnAnotherSiteIsRefused() {
        assertFalse(ApiRules.sameSite("127.0.0.1:8760", "https://example.com"))
        // Another port on the same machine is another site.
        assertFalse(ApiRules.sameSite("127.0.0.1:8760", "http://127.0.0.1:9999"))
        assertFalse(ApiRules.sameSite(null, "http://127.0.0.1:8760"))
    }

    @Test fun aPhotoThatFitsIsDecodedAsItIs() {
        assertEquals(1, ApiRules.sampleFor(4000, 3000, 4096))
        assertEquals(1, ApiRules.sampleFor(4096, 4096, 4096))
        assertEquals(1, ApiRules.sampleFor(1, 1, 2048))
    }

    @Test fun aLargerOneIsHalvedUntilItFits() {
        // 50 and 200 megapixel phone photos, as a target.
        assertEquals(2, ApiRules.sampleFor(8160, 6120, 4096))
        assertEquals(4, ApiRules.sampleFor(16320, 12240, 4096))
        // Portrait, as a source: the LONG edge decides.
        assertEquals(2, ApiRules.sampleFor(3000, 4000, 2048))
        // What a small file can claim to be.
        assertEquals(8, ApiRules.sampleFor(20000, 20000, 4096))
    }

    @Test fun aPageWithNoSiteOfItsOwnIsRefused() {
        // What a browser sends for a file opened from disk or a sandboxed frame.
        assertFalse(ApiRules.sameSite("127.0.0.1:8760", "null"))
    }
}
