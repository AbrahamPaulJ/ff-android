package com.facefusion.mobile

/**
 * Noticing a model load that never comes back.
 *
 * `NativePipe.init` is one blocking native call, and on an NPU it can block for ever: the
 * runtime waits for a DSP that has stopped answering, and there is no way to interrupt it.
 * Issues #21 and #22 are that shape: "Loading models" with no end, an empty run log, and
 * nothing in the bug report to say which model it was. So the load is watched from outside,
 * by the step native says it is on ([NativePipe.initStage]).
 *
 * Counts polls, not wall time: a phone freezes an app in the background, and a clock that
 * kept running through that would call a healthy load stalled on the way back.
 */
class StallClock(private val limitPolls: Int) {
    private var stage = ""
    private var seen = 0

    /** True exactly once per step, when [now] has been the step for [limitPolls] polls. */
    fun see(now: String): Boolean {
        if (now != stage) { stage = now; seen = 0 }
        if (now.isEmpty()) return false
        seen++
        return seen == limitPolls
    }
}

/** Polls [stage] until [close], and reports each step that stops moving. */
class LoadWatch(
    private val stage: () -> String,
    private val onStall: (String) -> Unit,
) : AutoCloseable {
    @Volatile private var open = true
    private val thread = Thread({
        val clock = StallClock(LIMIT_POLLS)
        while (open) {
            try { Thread.sleep(POLL_MS) } catch (e: InterruptedException) { break }
            val now = stage()
            if (open && clock.see(now)) onStall(now)
        }
    }, "load-watch").apply { isDaemon = true; start() }

    /** Joins, so a report cannot land after the load it was about has returned. */
    override fun close() {
        open = false
        thread.interrupt()
        thread.join(2_000)
    }

    companion object {
        const val POLL_MS = 500L
        /** 45 s on ONE step. A whole healthy load is a few seconds. */
        const val LIMIT_POLLS = 90
    }
}

/**
 * Whether the LivePortrait graphs may be opened on this phone.
 *
 * They are the heaviest graphs in the app and they are optional, so one that hangs must
 * cost the editor and the animator and nothing else. A hang cannot be caught in the process
 * it happens in, only remembered for the next one: hence a count that is written down
 * BEFORE the load and cleared after it, and a reason written while it is stuck.
 *
 * Keyed to the build, like [ModelPaths.rejectedTiers]: the next release may be the one that
 * fixes it. [forget] is the user's own way back, reached by deleting or re-downloading the
 * files.
 */
class PortraitGuard(private val store: Store, private val build: Long) {

    /** Must be durable when [put] returns: the process may never run another line. */
    interface Store {
        fun get(key: String): String?
        fun put(values: Map<String, String>)
    }

    private fun current(key: String): String? =
        if (store.get(BUILD) == build.toString()) store.get(key) else null

    private fun write(opens: Int, why: String) =
        store.put(mapOf(BUILD to build.toString(), OPENS to opens.toString(), WHY to why))

    private val opens: Int get() = current(OPENS)?.toIntOrNull() ?: 0

    /** Why the graphs must not be opened, or null when they may be. */
    @Synchronized fun refusal(): String? {
        current(WHY)?.takeIf { it.isNotEmpty() }?.let { return it }
        return if (opens >= MAX_OPENS) "the app was closed twice while their models were loading"
               else null
    }

    @Synchronized fun opening() = write(opens + 1, "")

    /** The load came back, whatever it answered. Slow is not stuck, so a reason goes too. */
    @Synchronized fun finished() = write(0, "")

    @Synchronized fun stalled(stage: String) = write(opens, "$stage never finished")

    @Synchronized fun forget() = write(0, "")

    companion object {
        private const val BUILD = "portrait_build"
        private const val OPENS = "portrait_opens"
        private const val WHY = "portrait_why"
        /** Two, because one is also what an ordinary swipe-away during a load looks like. */
        const val MAX_OPENS = 2

        /** Whether a load step, or a file, belongs to the LivePortrait set. */
        fun owns(name: String): Boolean = name.startsWith("lp_")
    }
}
