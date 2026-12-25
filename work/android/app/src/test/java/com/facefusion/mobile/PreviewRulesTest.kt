package com.facefusion.mobile

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviewRulesTest {

    @Test fun afterARunTheHandleLoadsThePreviewAgain() {
        assertTrue(PreviewRules.followsTrim(running = false, warm = false, loadFailed = false))
        assertTrue(PreviewRules.followsTrim(running = false, warm = true, loadFailed = false))
    }

    @Test fun neverDuringARun() {
        assertFalse(PreviewRules.followsTrim(running = true, warm = true, loadFailed = false))
        assertFalse(PreviewRules.followsTrim(running = true, warm = false, loadFailed = false))
    }

    @Test fun aLoadThatFailedIsNotRepeatedAtEveryTouch() {
        assertFalse(PreviewRules.followsTrim(running = false, warm = false, loadFailed = true))
    }
}
