package com.facefusion.mobile

import org.junit.Assert.assertEquals
import org.junit.Test

class OpenThingsTest {

    @Test fun theNewestIsClosedFirst() {
        val closed = ArrayList<String>()
        val open = OpenThings()
        for (n in listOf("extractor", "decoder", "encoder")) open.add(n) { closed += it }
        open.closeAll()
        assertEquals(listOf("encoder", "decoder", "extractor"), closed)
    }

    @Test fun oneThatRefusesDoesNotKeepTheOthersOpen() {
        val closed = ArrayList<String>()
        val open = OpenThings()
        open.add("decoder") { closed += it }
        open.add("encoder") { error("already released") }
        open.closeAll()
        assertEquals(listOf("decoder"), closed)
    }

    @Test fun nothingIsClosedTwice() {
        var n = 0
        val open = OpenThings()
        open.add("muxer") { n++ }
        open.closeAll()
        open.closeAll()
        assertEquals(1, n)
    }
}
