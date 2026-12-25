package com.facefusion.mobile

/** The decisions [ModelDownload] makes, apart from the network and the disk. */
object DownloadRules {

    /** Tries per file. A dropped link resumes from its `.part`, so a retry costs little. */
    const val ATTEMPTS = 3

    fun waitMs(attempt: Int): Long = 2_000L * attempt

    /** Left free on top of the files themselves. */
    const val SPARE_BYTES = 32L * 1024 * 1024

    /** Null when [need] more bytes fit into [free], else a sentence with both numbers. */
    fun noSpace(need: Long, free: Long): String? =
        if (need <= 0 || need + SPARE_BYTES <= free) null
        else "not enough storage: ${mb(need + SPARE_BYTES)} MB needed, ${mb(free)} MB free"

    /**
     * Null when the server is sending the rest of the file we asked for.
     *
     * [length] is the response's Content-Length, or -1 when it did not say. A sign-in or
     * block page answers 200 with a page of its own, and saying so here beats a checksum
     * mismatch later.
     */
    fun wrongLength(from: Long, length: Long, expected: Long): String? =
        if (length < 0 || from + length == expected) null
        else "the server sent ${from + length} bytes, not $expected"

    /**
     * Where the body of an answer with [code] starts in the file, for a request that asked
     * to continue at [from]. Only a 206 continues. A 200 is the whole file from its first
     * byte, whatever was asked.
     */
    fun bodyStart(from: Long, code: Int): Long = if (code == 206) from else 0L

    /**
     * Null unless an answer would restart a file we asked to continue at [from] without
     * saying how long it is. [start] is [bodyStart]. [wrongLength] cannot judge such an
     * answer, and it is what a sign-in or block page looks like when it is sent in chunks,
     * so it may not replace the bytes already here. A 206, or a first try, is not asked.
     */
    fun blindRestart(from: Long, start: Long, length: Long): String? =
        if (from > 0 && start == 0L && length < 0)
            "the server did not continue the file and did not say how much it sends"
        else null

    /**
     * Whether a refusal with [code] means the bytes already in the `.part` are no use.
     *
     * Only a 416 says that: the server has no byte at the offset we asked to continue from,
     * so what we hold is not the start of its file. A busy or refusing server (429, 503,
     * 403) says nothing about them, and they are what the next try continues from.
     */
    fun partIsStale(code: Int): Boolean = code == 416

    /**
     * Whether a `.part` that came out short is worth keeping for the next try.
     *
     * Only when the server said how long the body would be: then short means the link
     * closed early. A body that ended by itself with no length given was a whole answer,
     * just not our file (a sign-in or block page, sent compressed or in chunks). Kept, the
     * next try would download the rest of the real file onto the end of that page and fail
     * its checksum only after the last byte.
     */
    fun keepShortPart(lengthDeclared: Boolean): Boolean = lengthDeclared

    /**
     * The model sets to ask the manifest for, in order, when the request is for files BY
     * NAME (a Settings row, a processor's prompt) or about them (what is hosted).
     *
     * Those names belong to the set the phone is running, [inUse], which is the first of
     * the [chain] that is on disk and not always the first that is published: a better
     * set for the chip may have been hosted since. Asked in chain order, the manifest
     * answered with that other set, where none of the names exist. Settings then offered
     * no download at all, and a prompt ended in "Not published for tier ...".
     */
    fun manifestOrder(inUse: String, chain: List<String>): List<String> =
        (listOf(inUse) + chain).filter { it.isNotEmpty() }.distinct()

    /**
     * The set to offer a phone that runs [inUse], or null when it has the best one there is.
     *
     * [chain] is what the chip can load, the best first. Something [isPublished] before
     * [inUse] is either newer than this phone's set or one the phone has [refused]: an app
     * update puts a refused set back in the chain, so those are named separately.
     */
    fun betterSet(inUse: String, chain: List<String>, refused: Set<String>,
                  isPublished: (String) -> Boolean): String? =
        if (inUse !in chain) null
        else chain.takeWhile { it != inUse }.firstOrNull { it !in refused && isPublished(it) }

    /**
     * [names] in the order to fetch them: the [detector]'s files last.
     *
     * The app takes a set to be on the phone, and runs it, once its detector is there. First
     * in line, a move to a better set that broke off half way left the phone with a set it
     * could not run instead of the one it had.
     */
    fun detectorLast(names: List<String>, detector: List<String>): List<String> =
        names.filter { it !in detector } + names.filter { it in detector }

    /** Worth asking again: the server is busy or broke. A 403 or 404 will not change. */
    fun retryable(code: Int): Boolean = code == 408 || code == 416 || code == 429 || code >= 500

    fun diskFull(message: String): Boolean =
        message.contains("ENOSPC") || message.contains("No space left")

    private fun mb(bytes: Long) = (bytes + 1048575) / 1048576
}
