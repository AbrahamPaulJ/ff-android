package com.facefusion.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Issue #23: a result equal to the target always says why. */
class SwapEffectTest {

    private fun reason(effect: Int, clip: Boolean = false, othersOn: Boolean = false,
                       gpu: Boolean = false) = SwapEffect.reason(effect, clip, othersOn, gpu)

    @Test fun everyOutcomeButASwapIsExplained() {
        for (clip in listOf(false, true)) for (gpu in listOf(false, true)) {
            for (e in listOf(SwapEffect.NO_FACE, SwapEffect.NONE_CHOSEN, SwapEffect.UNCHANGED))
                assertNotNull("effect $e clip $clip gpu $gpu", reason(e, clip, gpu = gpu))
            assertNull(reason(SwapEffect.DONE, clip, gpu = gpu))
        }
    }

    @Test fun aClipWithoutFacesIsNotCalledAFrame() {
        assertEquals(R.string.status_no_face, reason(SwapEffect.NO_FACE))
        assertEquals(R.string.status_clip_no_face, reason(SwapEffect.NO_FACE, clip = true))
    }

    @Test fun theGraphicsChipIsNamedOnlyWhereItMayBeRunning() {
        assertEquals(R.string.status_swap_unchanged, reason(SwapEffect.UNCHANGED))
        assertEquals(R.string.status_swap_unchanged_gpu, reason(SwapEffect.UNCHANGED, gpu = true))
    }

    @Test fun keepingEverybodyIsFineWhenSomethingElseChangedThePicture() {
        assertNull(reason(SwapEffect.NONE_CHOSEN, othersOn = true))
        // A broken swap stays worth saying: the enhancer sharpened the target's own face.
        assertNotNull(reason(SwapEffect.UNCHANGED, othersOn = true))
    }

    @Test fun theBestFrameDecidesForTheClip() {
        val frames = listOf(SwapEffect.NO_FACE, SwapEffect.UNCHANGED, SwapEffect.DONE,
                            SwapEffect.NO_FACE)
        assertEquals(SwapEffect.DONE, frames.max())
        assertEquals(SwapEffect.UNCHANGED, frames.filter { it != SwapEffect.DONE }.max())
    }
}
