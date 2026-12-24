package com.facefusion.mobile

/** The decisions [ApiServer] makes about a request, apart from the socket and the models. */
object ApiRules {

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
}
