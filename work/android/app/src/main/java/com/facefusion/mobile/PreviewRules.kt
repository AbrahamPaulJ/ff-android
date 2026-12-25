package com.facefusion.mobile

/** When the swapped side of the preview is drawn again. */
object PreviewRules {

    /**
     * Whether moving the trim handle redraws it.
     *
     * A cold pipeline is loaded for that: a run, a queue or Live frees the preview's models,
     * and the handle is the moment somebody wants to see them again. The one thing not
     * repeated is a load that has just failed, which would fail at every touch.
     */
    fun followsTrim(running: Boolean, warm: Boolean, loadFailed: Boolean): Boolean =
        !running && (warm || !loadFailed)
}
