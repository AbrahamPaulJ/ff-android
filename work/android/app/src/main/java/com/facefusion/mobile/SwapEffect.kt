package com.facefusion.mobile

import android.content.Context

/**
 * What a swap did, in the numbers native reports ([NativePipe.swapEffect], ffcv.h).
 *
 * A frame with no face, a frame where nobody was chosen and a swapper that drew the
 * target's own face back all leave a picture equal to the target. Shown without a word, each
 * of them reads as "the swap does not work" (issue #23), so each has its own sentence.
 *
 * ORDERED: what a whole clip did is the MAX over its frames.
 */
object SwapEffect {
    const val NO_FACE = 0
    const val NONE_CHOSEN = 1
    const val UNCHANGED = 2
    const val DONE = 3

    /** Live frames in a row that must be [UNCHANGED] before it is worth saying. */
    const val LIVE_STREAK = 5

    /**
     * Which sentence explains [effect], as a string resource, or null when there is nothing
     * to explain. Pure, so the choice is testable without a phone.
     *
     * [clip]: a whole video rather than one frame.
     * [othersOn]: another processor changed the picture, so "nobody was swapped" would not
     * mean "nothing changed" and is the user's own choice at work.
     * [gpuInUse]: the models may be running on the GPU, the one cause the user can change.
     */
    fun reason(effect: Int, clip: Boolean, othersOn: Boolean, gpuInUse: Boolean): Int? =
        when (effect) {
            NO_FACE -> if (clip) R.string.status_clip_no_face else R.string.status_no_face
            NONE_CHOSEN -> if (othersOn) null else R.string.status_none_swapped
            UNCHANGED -> if (gpuInUse) R.string.status_swap_unchanged_gpu
                         else R.string.status_swap_unchanged
            else -> null
        }

    /** The sentence for one frame, or null when there is nothing to explain. */
    fun frameNote(ctx: Context, effect: Int, othersOn: Boolean = false): String? =
        reason(effect, clip = false, othersOn = othersOn, gpuInUse = gpuInUse(ctx))?.let { ctx.getString(it) }

    /** The sentence for a finished clip, or null when at least one frame was swapped. */
    fun clipNote(ctx: Context, effect: Int, othersOn: Boolean = false): String? =
        reason(effect, clip = true, othersOn = othersOn, gpuInUse = gpuInUse(ctx))?.let { ctx.getString(it) }

    private fun gpuInUse(ctx: Context): Boolean =
        ModelPaths.backend(ctx) == ModelPaths.NCNN_TIER && ModelPaths.ncnnGpu(ctx) != "cpu"

    /** Why a source photo was not taken: no face in it, or the fault native reported. */
    fun sourceNote(ctx: Context, number: Int): String {
        val why = NativePipe.lastError()
        return if (why.isBlank() || why == "no face detected in source image")
            ctx.getString(R.string.status_no_face_source, number)
        else why
    }

    /** Whether anything besides the swapper is set to change the picture. */
    fun othersOn(o: SwapOptions): Boolean = o.faceEdit || o.faceEnhance || o.lipSync
}
