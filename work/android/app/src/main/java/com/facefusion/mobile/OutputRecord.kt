package com.facefusion.mobile

/**
 * The finished video on screen, written down outside the screen.
 *
 * Android asks a screen for its state once, when it stops. A video that finishes after that
 * (the phone locked, another app in front) would be in no saved state, and is minutes of
 * work. So it is noted the moment it is there.
 */
class OutputRecord(private val store: Store) {

    interface Store { var value: String? }

    /** [savedUri] and [savedAs] are its copy in the gallery, null when there is none. */
    data class Entry(val path: String, val partial: Boolean,
                     val savedUri: String?, val savedAs: String?)

    fun write(e: Entry?) {
        store.value = e?.let {
            listOf(it.path, it.partial.toString(), it.savedUri ?: "", it.savedAs ?: "")
                .joinToString("\n")
        }
    }

    /**
     * What to show again, or null.
     *
     * Only for a screen Android brings back, [broughtBack]. Somebody who closed the app and
     * starts it anew is not met by an old video: that forgets it, and the sweep takes the
     * file.
     */
    fun read(broughtBack: Boolean): Entry? {
        if (!broughtBack) { store.value = null; return null }
        val f = store.value?.split("\n")?.takeIf { it.size == 4 } ?: return null
        return Entry(f[0], f[1].toBoolean(), f[2].ifEmpty { null }, f[3].ifEmpty { null })
    }
}
