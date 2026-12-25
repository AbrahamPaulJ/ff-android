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
 * it happens in, only remembered for the next one: hence a reason and a count, written
 * while it is stuck and cleared by a load that comes back.
 *
 * What counts is a load that was SEEN to hang, and one the app CRASHED in ([settle]). An app
 * that was closed during one says nothing about the graphs: people close apps that are slow.
 *
 * Keyed to the build, like [ModelPaths.rejectedTiers]: the next release may be the one that
 * fixes it. [forget] is the user's own way back: a button in Settings, or deleting or
 * re-downloading the files.
 */
class PortraitGuard(private val store: Store, private val build: Long) {

    /** Must be durable when [put] returns: the process may never run another line. */
    interface Store {
        fun get(key: String): String?
        fun put(values: Map<String, String>)
    }

    private fun current(key: String): String? =
        if (store.get(BUILD) == build.toString()) store.get(key) else null

    private fun write(stalls: Int, why: String) =
        store.put(mapOf(BUILD to build.toString(), STALLS to stalls.toString(), WHY to why,
                        OPEN to ""))

    private val stalls: Int get() = current(STALLS)?.toIntOrNull() ?: 0

    /** Whether the load going on now has been counted: one load can sit on two steps. */
    private var counted = false

    /** Why the graphs must not be opened, or null when they may be. */
    @Synchronized fun refusal(): String? =
        if (stalls >= MAX_STALLS) current(WHY)?.takeIf { it.isNotEmpty() } else null

    /** Process [pid] starts a load at [now]. On disk, because it may not see the end of it. */
    @Synchronized fun opening(pid: Int, now: Long) {
        counted = false
        store.put(mapOf(BUILD to build.toString(), STALLS to stalls.toString(),
                        WHY to (current(WHY) ?: ""), OPEN to "$pid:$now"))
    }

    /**
     * Once per process, before its first load: a load the last process never came back from
     * counts when that process [crashed] (its pid, and the time the load began).
     */
    @Synchronized fun settle(crashed: (Int, Long) -> Boolean) {
        val (pid, since) = current(OPEN)?.split(":")?.takeIf { it.size == 2 } ?: return
        if (crashed(pid.toInt(), since.toLong()))
            write(stalls + 1, "the app crashed while their models were loading")
        else write(stalls, current(WHY) ?: "")
    }

    /** The load came back, whatever it answered. Slow is not stuck, so a reason goes too. */
    @Synchronized fun finished() = write(0, "")

    @Synchronized fun stalled(stage: String) {
        write(if (counted) stalls else stalls + 1, "$stage never finished")
        counted = true
    }

    @Synchronized fun forget() = write(0, "")

    companion object {
        private const val BUILD = "portrait_build"
        private const val STALLS = "portrait_stalls"
        private const val WHY = "portrait_why"
        /** "pid:time" while a load is going on and has not been counted, else empty. */
        private const val OPEN = "portrait_open"
        /** Two loads: one can be a phone that was busy or hot. */
        const val MAX_STALLS = 2

        /** Whether a load step, or a file, belongs to the LivePortrait set. */
        fun owns(name: String): Boolean = name.startsWith("lp_")
    }
}
