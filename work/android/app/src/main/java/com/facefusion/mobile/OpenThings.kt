package com.facefusion.mobile

/**
 * What a run has open, for the one exit that skips its own ending: an exception.
 *
 * A phone has a handful of video codecs and gives them back to an app only when the app
 * lets go. A run that failed on one frame kept its decoder and its encoder, and after a few
 * of those no run could start until the app was closed.
 */
class OpenThings {
    private val closers = ArrayList<() -> Unit>()

    /** [thing], remembered with the way to [close] it. */
    fun <T> add(thing: T, close: (T) -> Unit): T {
        closers += { close(thing) }
        return thing
    }

    /**
     * Close everything, the newest first. One that refuses, or that the run had closed
     * already, does not keep the others open.
     */
    fun closeAll() {
        for (c in closers.asReversed()) runCatching { c() }
        closers.clear()
    }
}
