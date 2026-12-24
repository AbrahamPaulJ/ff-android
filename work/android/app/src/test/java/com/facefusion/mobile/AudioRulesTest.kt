package com.facefusion.mobile

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class AudioRulesTest {

    @Test fun onlyAacIsCopied() {
        assertTrue(AudioRules.isAac("audio/mp4a-latm"))
        assertTrue(AudioRules.isAac("audio/aac"))
        for (m in listOf("audio/raw", "audio/opus", "audio/mpeg", "audio/flac", "audio/vorbis",
                         "audio/3gpp", null)) assertFalse("$m", AudioRules.isAac(m))
    }

    @Test fun aRateAacKnowsIsKept() {
        for (r in listOf(8000, 16000, 22050, 44100, 48000, 96000)) assertEquals(r, AudioRules.aacRate(r))
        assertEquals(24000, AudioRules.aacRate(22255))
        assertEquals(8000, AudioRules.aacRate(6000))
        assertEquals(96000, AudioRules.aacRate(192000))
    }

    @Test fun theBitrateStaysUnderWhatAFrameCanHold() {
        assertEquals(48_000, AudioRules.aacBitrate(8000, 1))
        assertEquals(96_000, AudioRules.aacBitrate(16000, 1))
        assertEquals(128_000, AudioRules.aacBitrate(48000, 2))
    }

    /** Three WAV buffers of 16384 frames against a clip of 3.041667 s: the self-test's case. */
    @Test fun aWavEndsWhereTheClipEnds() {
        var kept = 0
        for (i in 0 until 4) {
            val r = AudioRules.keep(i * 1_024_000L, 16384, 16000, 0L, 3_041_667L)
            kept += r.count()
        }
        assertEquals(48667, kept)
    }

    @Test fun aTrimInsideABufferKeepsTheRestOfIt() {
        // 0.5 s into a buffer of 1.024 s. Before, the whole buffer went.
        assertEquals(8000..16383, AudioRules.keep(0L, 16384, 16000, 500_000L, Long.MAX_VALUE))
        // The extractor lands on a sample, a few microseconds before what was asked.
        assertEquals(0..16383, AudioRules.keep(1_234_562L, 16384, 16000, 1_234_567L, Long.MAX_VALUE))
    }

    @Test fun aBufferOutsideTheTrimIsDropped() {
        assertTrue(AudioRules.keep(0L, 1024, 48000, 1_000_000L, 2_000_000L).isEmpty())
        assertTrue(AudioRules.keep(2_000_000L, 1024, 48000, 1_000_000L, 2_000_000L).isEmpty())
        assertTrue(AudioRules.keep(0L, 0, 48000, 0L, Long.MAX_VALUE).isEmpty())
    }

    @Test fun monoIsTheMean() {
        assertArrayEquals(shortArrayOf(20, -200), AudioRules.toMono(shortArrayOf(10, 30, -100, -300), 2))
        assertArrayEquals(shortArrayOf(-32768), AudioRules.toMono(shortArrayOf(-32768, -32768, -32768), 3))
    }

    @Test fun theSameRateIsUntouched() {
        val x = shortArrayOf(1, 2, 3, 4)
        assertArrayEquals(x, AudioRules.Resampler(48000, 48000, 2).push(x))
    }

    /** Fed in uneven pieces, it is the same tone at the same place and of the same length. */
    @Test fun aConvertedToneKeepsItsTimeAcrossBuffers() {
        val from = 22255; val to = 24000
        fun tone(rate: Int, i: Int) = 10_000 * sin(2 * PI * 200 * i / rate)
        val x = ShortArray(from * 2) { i -> (if (i % 2 == 0) tone(from, i / 2) else -tone(from, i / 2)).toInt().toShort() }
        val r = AudioRules.Resampler(from, to, 2)
        val out = ArrayList<Short>()
        var at = 0
        for (n in generateSequence(1) { it * 3 % 4001 + 1 }) {
            if (at >= from) break
            val end = minOf(from, at + n)
            r.push(x.copyOfRange(at * 2, end * 2)).forEach { out.add(it) }
            at = end
        }
        assertTrue("${out.size / 2}", abs(out.size / 2 - to) <= 2)
        for (i in 0 until out.size / 2) {
            assertEquals("left $i", tone(to, i), out[i * 2].toDouble(), 12.0)
            assertEquals("right $i", -tone(to, i), out[i * 2 + 1].toDouble(), 12.0)
        }
    }
}
