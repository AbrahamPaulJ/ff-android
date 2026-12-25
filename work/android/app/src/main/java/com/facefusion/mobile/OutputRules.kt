package com.facefusion.mobile

import java.util.concurrent.atomic.AtomicBoolean

/** Which finished videos in the app's own folder may be deleted, and when. */
object OutputRules {

    // `live_` covers `live_mux_` too, the file a recording's sound is put in through.
    private val PREFIXES = listOf("swapped_", "portrait_", "live_")

    /** Whether [name] is a video this app made. Anything else in the folder is not ours. */
    fun isOutput(name: String): Boolean =
        name.endsWith(".mp4") && PREFIXES.any { name.startsWith(it) }

    /** The files of [names] nothing can reach any more: every output but [keep]. */
    fun orphans(names: List<String>, keep: String?): List<String> =
        names.filter { isOutput(it) && it != keep }

    /**
     * Whether a recording is worth keeping: its file was closed properly, [closed], and it
     * holds [pictures] frames. Why it stopped is not the question. An encoder that fails
     * ten minutes in has still written ten minutes, and nobody can record them again.
     */
    fun keepRecording(closed: Boolean, pictures: Int): Boolean = closed && pictures > 0

    private val swept = AtomicBoolean(false)

    /**
     * True for the first caller in this process, false ever after.
     *
     * A screen that is rebuilt (theme, language, font size) starts while the old one may
     * still be finishing: a recording is closed and copied to the gallery after its screen
     * is gone, and a run stops only at its next frame. Those files look exactly like
     * leftovers. At the first screen of a process nothing of this app is writing yet, so
     * what is there then really was left by a process that ended.
     */
    fun firstSweep(): Boolean = swept.compareAndSet(false, true)
}
