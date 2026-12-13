package com.velocity.launcher.debug.perf

import kotlin.math.roundToInt

/**
 * Bounded sliding window of frame samples that ages out by time, not by count.
 *
 * A count-bounded window (the last N frames ever produced) is the wrong shape for a
 * HUD: an app that goes idle stops producing frames, so the window keeps describing
 * the busiest moment of the session forever. A launcher with no widgets would sit on
 * "jank 80%, drop 129" long after the scroll that caused it. Bounding the window by
 * [FRAME_WINDOW_MS] instead drains a stale readout within a couple of seconds, and an
 * app that rendered nothing inside the window reports an empty window instead of a
 * historical rate.
 *
 * Cost contract: storage is a fixed set of ring buffers, so a session of any length
 * holds the same memory, insertion is O(1) and summarizing the window is O(count)
 * over the frames currently inside it.
 *
 * Threading: not synchronized. Samples are written on the collector's frame-metrics
 * thread and summarized on its sampler thread, both of which are the same
 * [android.os.HandlerThread]; see [FrameStatsCollector].
 */
internal class FrameWindow(private val capacity: Int = FRAME_WINDOW_CAPACITY) {

    private val frameTotalMs = FloatArray(capacity)
    private val framePresentedNs = LongArray(capacity)
    private val frameFlags = IntArray(capacity)
    private val framePhaseMs = FloatArray(capacity * PHASES.size)
    private val percentileScratch = FloatArray(capacity)

    /** Index of the next slot to write, which holds the oldest sample when full. */
    private var head = 0

    /** Index of the oldest retained sample. */
    private var first = 0

    /** Number of retained samples, saturating at [capacity]. */
    var count = 0
        private set

    /**
     * Appends one frame.
     *
     * [phaseMs] holds one duration per entry of [PHASES]; a negative entry means the
     * platform reported no time for that phase and is excluded from its average. The
     * caller may reuse the array, it is copied into the ring immediately.
     */
    fun add(presentedNs: Long, totalMs: Float, flags: Int, phaseMs: FloatArray) {
        framePresentedNs[head] = presentedNs
        frameTotalMs[head] = totalMs
        frameFlags[head] = flags

        val phaseBase = head * PHASES.size
        for (index in PHASES.indices) {
            framePhaseMs[phaseBase + index] = phaseMs[index]
        }

        head = (head + 1) % capacity
        if (count < capacity) {
            count++
        } else {
            // The slot just written over the oldest sample, so the window slides.
            first = head
        }
    }

    /**
     * Drops every sample presented before [cutoffNs] and returns how many were dropped.
     *
     * Samples arrive in vsync order, so the window is ordered by [presentedNs] and
     * eviction only ever has to look at the oldest one.
     */
    fun evictOlderThan(cutoffNs: Long): Int {
        var evicted = 0
        while (count > 0 && framePresentedNs[first] < cutoffNs) {
            first = (first + 1) % capacity
            count--
            evicted++
        }
        return evicted
    }

    /** Forgets every retained sample, used when sampling restarts. */
    fun clear() {
        head = 0
        first = 0
        count = 0
    }

    /**
     * Aggregates the frames currently inside the window.
     *
     * An empty window summarizes to [FrameWindowStats.EMPTY], which is what makes an
     * idle launcher read as idle instead of as its last busy moment.
     */
    fun summarize(): FrameWindowStats {
        if (count == 0) return FrameWindowStats.EMPTY

        var totalSumMs = 0f
        var jankCount = 0
        var droppedCount = 0
        var deadlineMissCount = 0
        val phaseSums = FloatArray(PHASES.size)
        val phaseCounts = IntArray(PHASES.size)

        for (offset in 0 until count) {
            val slot = (first + offset) % capacity
            totalSumMs += frameTotalMs[slot]

            val flags = frameFlags[slot]
            if (flags and FrameFlags.JANK != 0) jankCount++
            if (flags and FrameFlags.DROPPED != 0) droppedCount++
            if (flags and FrameFlags.DEADLINE_MISS != 0) deadlineMissCount++

            val phaseBase = slot * PHASES.size
            for (index in PHASES.indices) {
                val phaseMs = framePhaseMs[phaseBase + index]
                if (phaseMs >= 0f) {
                    phaseSums[index] += phaseMs
                    phaseCounts[index]++
                }
            }
        }

        val firstPresentedNs = framePresentedNs[first]
        val lastPresentedNs = framePresentedNs[(first + count - 1) % capacity]
        val elapsedFramesNs = lastPresentedNs - firstPresentedNs
        val framesPerSecond = if (count > 1 && elapsedFramesNs > 0L) {
            (count - 1) * NANOS_PER_SECOND / elapsedFramesNs.toFloat()
        } else {
            0f
        }

        for (offset in 0 until count) {
            percentileScratch[offset] = frameTotalMs[(first + offset) % capacity]
        }
        percentileScratch.sort(0, count)

        val p95Index = ((count - 1) * PERCENTILE_RATIO).roundToInt()

        val phaseAverages = PHASES.indices.map { index ->
            val samples = phaseCounts[index]
            PhaseAverage(
                phase = PHASES[index],
                averageMs = if (samples > 0) phaseSums[index] / samples else 0f
            )
        }

        return FrameWindowStats(
            hasSamples = true,
            framesPerSecond = framesPerSecond,
            averageFrameMs = totalSumMs / count,
            p95FrameMs = percentileScratch[p95Index],
            maxFrameMs = percentileScratch[count - 1],
            jankPercent = jankCount * PERCENT / count,
            droppedFrames = droppedCount,
            deadlineMisses = deadlineMissCount,
            phaseAverages = phaseAverages
        )
    }
}

/** Frame classification bits produced by the collector and read by [FrameWindow]. */
internal object FrameFlags {
    const val JANK = 1
    const val DROPPED = 1 shl 1
    const val DEADLINE_MISS = 1 shl 2
}

/** Slack applied to a frame deadline to absorb timestamp skew between producers. */
internal const val DEADLINE_TOLERANCE_NS = 1_000_000L

/**
 * How far past the refresh period a frame has to run before it stops counting as on
 * time.
 *
 * `TOTAL_DURATION` spans the vsync interval a frame was rendered for, so a perfectly
 * healthy vsync-locked frame already measures about one refresh period and lands a
 * hair above it. Comparing against the bare period therefore marked essentially every
 * frame the launcher ever drew, which is why the readout sat on "jank 100.0%" while
 * the frame-rate row beside it read a healthy 60. A number that is permanently maxed
 * describes nothing, not even the frame rate it is printed next to.
 *
 * A half-period of slack sits clear of that bias at every refresh rate the launcher
 * runs at: a 60 Hz frame has to reach 25 ms and a 120 Hz frame 12.5 ms, so the gap
 * between a healthy frame and a flagged one widens with the period instead of
 * closing. It scales with the period rather than being a fixed millisecond count for
 * the same reason.
 */
internal const val JANK_DURATION_FACTOR = 1.5f

/**
 * Classifies one frame from its duration and, when the platform supplied one, from the
 * deadline it had to meet.
 *
 * The two signals answer different questions and neither subsumes the other. A frame
 * that overran [JANK_DURATION_FACTOR] of its budget was drawn slowly, which is a
 * property of the work the launcher did. A frame presented after its deadline missed
 * a refresh slot, which is a property of when it landed and can happen to a frame
 * that took almost no time at all. Reporting them separately is what lets the readout
 * distinguish "a composable is doing too much" from "the frame was late for a reason
 * the duration does not show", which is the difference between optimizing code and
 * chasing a scheduling problem.
 *
 * Below API 31 [android.view.FrameMetrics.DEADLINE] does not exist, and a platform
 * that reports no usable deadline has to be treated the same way. There the duration
 * is the only evidence available, so an overrun is read as a missed slot too, and the
 * two agree by construction rather than by coincidence.
 *
 * A [deadlineNs] of zero or less means the platform reported no usable deadline,
 * which is the only way a frame can reach this function without one.
 */
internal fun frameFlagsOf(
    totalMs: Float,
    refreshPeriodMs: Float,
    deadlineNs: Long,
    presentedNs: Long,
): Int {
    val hasDeadline = deadlineNs > 0L
    val missedDeadline = hasDeadline && presentedNs > deadlineNs + DEADLINE_TOLERANCE_NS
    val overran = totalMs > refreshPeriodMs * JANK_DURATION_FACTOR

    return when {
        // Late is the strongest statement available and outranks everything else.
        missedDeadline -> FrameFlags.JANK or FrameFlags.DEADLINE_MISS or FrameFlags.DROPPED

        // No deadline to appeal to, so the overrun is the only evidence of a lost slot.
        !hasDeadline && overran -> FrameFlags.JANK or FrameFlags.DROPPED

        // Overran but landed on time: a slow draw, and no refresh slot was lost.
        overran -> FrameFlags.JANK

        else -> 0
    }
}

/** Statistics derived from the frames currently inside a [FrameWindow]. */
internal data class FrameWindowStats(
    val hasSamples: Boolean,
    val framesPerSecond: Float,
    val averageFrameMs: Float,
    val p95FrameMs: Float,
    val maxFrameMs: Float,
    val jankPercent: Float,
    val droppedFrames: Int,
    val deadlineMisses: Int,
    val phaseAverages: List<PhaseAverage>
) {
    companion object {
        /**
         * Reported when the window holds no frame at all.
         *
         * Every counter is zero rather than unknown: a launcher that rendered nothing
         * in the last window dropped no frame and missed no deadline, and showing
         * "jank 0.0% drop 0 miss 0" is what distinguishes idle from unmeasured.
         */
        val EMPTY = FrameWindowStats(
            hasSamples = false,
            framesPerSecond = 0f,
            averageFrameMs = 0f,
            p95FrameMs = 0f,
            maxFrameMs = 0f,
            jankPercent = 0f,
            droppedFrames = 0,
            deadlineMisses = 0,
            phaseAverages = emptyList()
        )
    }
}

/** One CPU reading taken at a sampling tick. */
internal data class CpuSample(val atMs: Long, val percent: Float)

/**
 * CPU busy fraction between two [Process.getElapsedCpuTime] readings, in percent.
 *
 * One of these readings describes a single [SNAPSHOT_INTERVAL_MS] tick, which spikes
 * to 80%+ on any burst at all; it is only meaningful once smoothed by
 * [cpuMovingAverage].
 */
internal fun cpuPercentOf(previousCpuTimeMs: Long, cpuTimeMs: Long, elapsedMs: Long): Float =
    if (elapsedMs > 0L) (cpuTimeMs - previousCpuTimeMs) * PERCENT / elapsedMs else 0f

/**
 * Moving average of the tick CPU readings taken inside the last [windowMs].
 *
 * When no reading falls inside the window the newest one is reported instead of zero,
 * so a fresh burst is never averaged away into a value that looks idle.
 */
internal fun cpuMovingAverage(samples: List<CpuSample>, nowMs: Long, windowMs: Long): Float {
    if (samples.isEmpty()) return 0f

    val cutoffMs = nowMs - windowMs
    var sum = 0f
    var count = 0
    for (index in samples.indices.reversed()) {
        val sample = samples[index]
        if (sample.atMs <= cutoffMs) break
        sum += sample.percent
        count++
    }
    if (count == 0) return samples.last().percent
    return sum / count
}

internal val PHASES: Array<FramePhase> = FramePhase.values()

/** Frames retained for the sliding window: two seconds at 120 Hz. */
internal const val FRAME_WINDOW_CAPACITY = 240

/** How far back a frame may have been presented and still count as current. */
internal const val FRAME_WINDOW_MS = 2000L

private const val PERCENTILE_RATIO = 0.95f
internal const val PERCENT = 100f
internal const val NANOS_PER_SECOND = 1_000_000_000f
internal const val NANOS_PER_MILLI = 1_000_000L