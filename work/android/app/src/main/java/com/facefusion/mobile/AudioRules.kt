package com.facefusion.mobile

/**
 * The arithmetic of a soundtrack, apart from MediaCodec so a JVM test can hold it.
 *
 * The output's sound is AAC or it was AAC already. What the muxer ACCEPTS is no guide to
 * what plays: newer Android takes raw PCM into an MP4, and the track that comes out has no
 * name most players know.
 */
internal object AudioRules {

    /** The sample rates AAC has an index for. Any other rate has to be converted. */
    private val AAC_RATES = intArrayOf(8000, 11025, 12000, 16000, 22050, 24000, 32000,
                                       44100, 48000, 64000, 88200, 96000)

    /** Copied into the MP4 as it is. Everything else is encoded first. */
    fun isAac(mime: String?): Boolean =
        mime.equals("audio/mp4a-latm", ignoreCase = true) || mime.equals("audio/aac", ignoreCase = true)

    /** [rate] itself where AAC has it, else the next one up, so nothing audible is lost. */
    fun aacRate(rate: Int): Int = AAC_RATES.firstOrNull { it >= rate } ?: AAC_RATES.last()

    /** 128 kbps, or the most AAC allows: 6144 bits per channel in a frame of 1024. */
    fun aacBitrate(rate: Int, channels: Int): Int =
        minOf(128_000L, rate.toLong() * channels * 6).toInt()

    /** Sample frames in [us], to the nearest one. */
    private fun frames(us: Long, rate: Int): Long = (us * rate + 500_000L) / 1_000_000L

    /**
     * Which part of a decoded buffer lies inside the trim, as sample FRAMES [first, last).
     *
     * A buffer is not small: a WAV comes in pieces of a second or more at 16 kHz. Keeping or
     * dropping whole ones starts the sound up to that much late and ends it that much long.
     */
    fun keep(ptsUs: Long, frames: Int, rate: Int, startUs: Long, endUs: Long): IntRange {
        val first = if (startUs <= ptsUs) 0L else frames(startUs - ptsUs, rate)
        val last = when {
            endUs == Long.MAX_VALUE -> frames.toLong()
            endUs <= ptsUs -> 0L
            else -> minOf(frames.toLong(), frames(endUs - ptsUs, rate))
        }
        return if (first >= last) IntRange.EMPTY else first.toInt()..(last - 1).toInt()
    }

    /** All channels to one, for an encoder that refuses more than it was built for. */
    fun toMono(x: ShortArray, channels: Int): ShortArray =
        if (channels == 1) x else ShortArray(x.size / channels) { f ->
            var sum = 0
            for (c in 0 until channels) sum += x[f * channels + c]
            (sum / channels).toShort()
        }

    /**
     * Linear rate conversion that carries its position from one buffer to the next, so the
     * joins are not audible and the length does not drift.
     */
    class Resampler(private val from: Int, private val to: Int, private val channels: Int) {
        private var fed = 0L                    // input frames before the current buffer
        private var made = 0L                   // output frames so far
        private var tail = ShortArray(channels) // the frame before the current buffer

        fun push(x: ShortArray): ShortArray {
            if (from == to) return x
            val n = x.size / channels
            if (n == 0) return x
            // Output frame k sits at input position k * from / to. It needs the input frame
            // at or before that and the one after, so the last input frame is held back.
            val end = fed + n - 1
            var count = 0
            while ((made + count) * from < end * to) count++
            val out = ShortArray(count * channels)
            for (k in 0 until count) {
                val num = (made + k) * from
                val at = num / to
                val frac = (num % to).toFloat() / to
                for (c in 0 until channels) {
                    val a = at(x, at - fed, c)
                    val b = at(x, at - fed + 1, c)
                    out[k * channels + c] = Math.round(a + (b - a) * frac).toShort()
                }
            }
            for (c in 0 until channels) tail[c] = x[(n - 1) * channels + c]
            fed += n
            made += count
            return out
        }

        private fun at(x: ShortArray, frame: Long, c: Int): Int =
            (if (frame < 0) tail[c] else x[frame.toInt() * channels + c]).toInt()
    }
}
