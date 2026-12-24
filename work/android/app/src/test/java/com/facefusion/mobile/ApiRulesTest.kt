package com.facefusion.mobile

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiRulesTest {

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

    @Test fun aPageWithNoSiteOfItsOwnIsRefused() {
        // What a browser sends for a file opened from disk or a sandboxed frame.
        assertFalse(ApiRules.sameSite("127.0.0.1:8760", "null"))
    }
}
