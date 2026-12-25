package com.facefusion.mobile

/** The decisions [ApiServer] makes about a request, apart from the socket and the models. */
object ApiRules {

    /**
     * The `error` of a 422, or null when a face was swapped: [effect] is what a frame, or a
     * whole clip at its best, came to ([SwapEffect]). Sending the target back with a 200 on
     * it would call it a result.
     */
    fun nothingSwapped(effect: Int): String? = when (effect) {
        SwapEffect.NO_FACE -> "no face detected"
        SwapEffect.UNCHANGED -> "the swap ran but the face did not change"
        else -> null
    }

    /**
     * Whether a file in the cache is one of the server's: an upload (`api_in_...`), a
     * finished clip on its way out (`api_out_...`), or the one shared file of each that
     * older builds wrote.
     */
    fun isLeftover(name: String): Boolean =
        name.startsWith("api_in") || name.startsWith("api_out")

    /**
     * False for a request that a web page on ANOTHER site made a browser send.
     *
     * The server has no token: whoever can reach the port may use it, and the switch that
     * opens the port to the network is the user's decision. A web page cannot reach the
     * port, but the browser of whoever is reading it can, and a page may tell that browser
     * to POST anywhere, this server included. That is a caller nobody decided to let in.
     *
     * A browser names the page that asked in `Origin`, and the page this server serves
     * names this server. A script (curl, ffclient.py) sends no Origin at all. So a request
     * whose Origin is somewhere else, or is the literal `null` of a page with no site of
     * its own, was made by neither.
     *
     * [host] and [origin] are the two header values, or null when the header is absent.
     */
    fun sameSite(host: String?, origin: String?): Boolean {
        val o = origin?.trim()?.lowercase().orEmpty()
        if (o.isEmpty()) return true
        val h = host?.trim()?.lowercase().orEmpty()
        if (h.isEmpty()) return false
        // "http://192.0.2.7:8760" against "192.0.2.7:8760". No "://" at all (`null`
        // included) leaves nothing to compare, which is a refusal.
        return o.substringAfter("://", "") == h
    }

    /**
     * How far to subsample an image of [w] x [h] on the way in: the power of two that
     * brings its long edge to [maxEdge] or under, 1 for an image that already fits.
     *
     * The rule the app's own pickers decode with, and the server did not: it decoded
     * whatever arrived at its full size. A few hundred KB of well-compressed PNG can
     * declare 20000 x 20000 pixels, which is 1.6 GB before the first copy, and an honest
     * 50 megapixel photo ended in OutOfMemoryError.
     */
    fun sampleFor(w: Int, h: Int, maxEdge: Int): Int {
        require(maxEdge > 0) { "maxEdge" }
        var s = 1
        while (maxOf(w, h) / s > maxEdge) s *= 2
        return s
    }
}
