package com.facefusion.mobile

/** What [VideoSwapper] and [PortraitVideo] decide from a clip's own numbers. */
object VideoRules {

    /** How far behind its neighbours in the FILE a frame can sit on the clock, at most. */
    private const val REORDER_US = 1_000_000L

    /**
     * Whether a compressed frame stamped [ptsUs] is far enough past the end mark [endUs] to
     * stop reading the file.
     *
     * Not at the first one past it. A file holds its frames in DECODE order: one that others
     * are predicted from comes before them although it is shown after. Stopping at it lost
     * the frames between it and the mark, the last ones of the part that was asked for.
     * What is read past the mark is decoded and dropped.
     *
     * The subtraction is on this side because "no end" is Long.MAX_VALUE.
     */
    fun pastEnd(ptsUs: Long, endUs: Long): Boolean = ptsUs - REORDER_US > endUs

    /**
     * The clip's frame rate from what its track says, [reported], or null when it says
     * nothing.
     *
     * Some files say 0, which is the same as nothing. Taken at its word the encoder was
     * asked for a video of 0 frames per second, and the run ended there.
     */
    fun frameRate(reported: Int?): Int = reported?.takeIf { it > 0 } ?: 30
}
