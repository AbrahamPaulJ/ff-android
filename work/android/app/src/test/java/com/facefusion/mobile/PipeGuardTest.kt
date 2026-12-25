package com.facefusion.mobile

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** One object for the whole process, so every test hands back what it takes. */
class PipeGuardTest {

    private fun take(who: String): Int {
        assertTrue(PipeGuard.acquire(who))
        val n = PipeGuard.sequence
        PipeGuard.release()
        return n
    }

    @Test fun aWarmPipelineIsTakenAgain() = runBlocking {
        val mine = take("preview")
        assertTrue(PipeGuard.awaitUntouched("preview", mine, 0))
        assertEquals("preview", PipeGuard.holder)
        // Nobody else gets in while the frame is being looked at.
        assertFalse(PipeGuard.acquire("api"))
        val again = PipeGuard.sequence
        PipeGuard.release()
        // And the look itself does not make the pipeline look like somebody else's.
        assertTrue(PipeGuard.awaitUntouched("preview", again, 0))
        PipeGuard.release()
    }

    @Test fun aPipelineSomebodyElseUsedIsLeftAlone() = runBlocking {
        val mine = take("preview")
        take("api")
        assertFalse(PipeGuard.awaitUntouched("preview", mine, 0))
        // Handed back: a permit kept here would lock the models for good.
        assertNull(PipeGuard.holder)
        take("swap")
        Unit
    }

    @Test fun aBusyPipelineIsLeftAlone() = runBlocking {
        val mine = take("preview")
        assertTrue(PipeGuard.acquire("swap"))
        assertFalse(PipeGuard.awaitUntouched("preview", mine, 60))
        assertEquals("swap", PipeGuard.holder)
        PipeGuard.release()
    }
}
