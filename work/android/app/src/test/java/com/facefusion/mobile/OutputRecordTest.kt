package com.facefusion.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OutputRecordTest {

    private class Memory : OutputRecord.Store { override var value: String? = null }

    private val unsaved = OutputRecord.Entry("/files/swapped_1.mp4", false, null, null)
    private val saved = OutputRecord.Entry("/files/swapped_2.mp4", true, "content://media/7",
                                           "Movies/ff-android/swapped_2.mp4")

    @Test fun aScreenBroughtBackShowsTheVideoAgain() {
        for (e in listOf(unsaved, saved)) {
            val s = Memory()
            OutputRecord(s).write(e)
            assertEquals(e, OutputRecord(s).read(broughtBack = true))
        }
    }

    @Test fun aNewStartDoesNotMeetAnOldVideo() {
        val s = Memory()
        OutputRecord(s).write(unsaved)
        assertNull(OutputRecord(s).read(broughtBack = false))
        // Nor does a rebuild of that new screen.
        assertNull(OutputRecord(s).read(broughtBack = true))
    }

    @Test fun aDeletedVideoIsForgotten() {
        val s = Memory()
        OutputRecord(s).apply { write(unsaved); write(null) }
        assertNull(OutputRecord(s).read(broughtBack = true))
    }
}
