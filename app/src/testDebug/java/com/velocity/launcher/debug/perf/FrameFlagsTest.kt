package com.velocity.launcher.debug.perf

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Covers how a single frame turns into the flags the readout counts.
 *
 * The case that matters most is the first one. Flagging a frame against the bare
 * refresh period flagged every vsync-locked frame the launcher ever drew, because a
 * healthy frame's `TOTAL_DURATION` already spans one refresh interval. That pinned
 * the HUD on "jank 100.0%" while the frame-rate row next to it read a healthy 60, and
 * a number that is permanently maxed carries no information about the frame rate, the
 * CPU cost, or anything else the readout is there to show.
 */
class FrameFlagsTest {

    @Test
    fun `healthy vsync locked frames are not flagged`() {
        // At 60 Hz a frame spans 16.67 ms before the launcher does any work at all, so
        // the budget is spent by the pipeline and the launcher is not the cause. The
        // values either side of the period are the ones that used to be flagged, and
        // 20 ms is a frame that still drew inside its slot.
        listOf(16.6f, REFRESH_PERIOD_60, 16.7f, 16.8f, 17.5f, 20f).forEach { totalMs ->
            assertEquals(
                "a ${totalMs} ms frame at 60 Hz is healthy",
                0,
                frameFlagsOf(totalMs, REFRESH_PERIOD_60, NO_DEADLINE, PRESENTED_NS),
            )
        }
    }

    @Test
    fun `healthy vsync locked frames are not flagged at 120 Hz`() {
        // The same bias exists at 120 Hz, so the slack has to scale with the period
        // rather than being a fixed number of milliseconds.
        listOf(8.2f, REFRESH_PERIOD_120, 8.5f, 9.0f, 11f).forEach { totalMs ->
            assertEquals(
                "a ${totalMs} ms frame at 120 Hz is healthy",
                0,
                frameFlagsOf(totalMs, REFRESH_PERIOD_120, NO_DEADLINE, PRESENTED_NS),
            )
        }
    }

    @Test
    fun `a frame overrunning past the slack is janky and dropped`() {
        val flags = frameFlagsOf(26f, REFRESH_PERIOD_60, NO_DEADLINE, PRESENTED_NS)
        assertEquals(FrameFlags.JANK or FrameFlags.DROPPED, flags)
    }

    @Test
    fun `an overrunning frame that met its deadline is jank but not a drop`() {
        // The distinction the readout exists to make: a slow draw that still landed on
        // time costs a compositor, not a refresh slot.
        val flags = frameFlagsOf(
            totalMs = 26f,
            refreshPeriodMs = REFRESH_PERIOD_60,
            deadlineNs = PRESENTED_NS + 10_000_000L,
            presentedNs = PRESENTED_NS,
        )
        assertEquals(FrameFlags.JANK, flags)
    }

    @Test
    fun `a deadline miss is jank and a drop even when the frame was quick`() {
        val flags = frameFlagsOf(10f, REFRESH_PERIOD_60, PRESENTED_NS, PRESENTED_NS + 5_000_000L)
        assertEquals(
            FrameFlags.JANK or FrameFlags.DEADLINE_MISS or FrameFlags.DROPPED,
            flags,
        )
    }

    @Test
    fun `a frame inside the deadline tolerance is not a miss`() {
        // The platform stamps deadlines from a different producer than the one
        // stamping presentation, so a frame can land a fraction over its own deadline
        // while having been drawn on time.
        val flags = frameFlagsOf(10f, REFRESH_PERIOD_60, PRESENTED_NS, PRESENTED_NS + 500_000L)
        assertEquals(0, flags)
    }

    @Test
    fun `a frame that met its deadline is never a drop`() {
        // However long it took, meeting the deadline is the platform's verdict that no
        // refresh slot was lost, and the readout must not overrule that.
        val flags = frameFlagsOf(10f, REFRESH_PERIOD_60, PRESENTED_NS + 10_000_000L, PRESENTED_NS)
        assertEquals(0, flags)
    }

    @Test
    fun `a missing deadline still classifies on duration alone`() {
        // API 26 to 30 have no FrameMetrics.DEADLINE at all, and a platform that
        // supports it can still report a zero one. Both have to keep working, or the
        // readout goes dark across the whole Android 8 to 11 range.
        val shortOverrun = frameFlagsOf(24f, REFRESH_PERIOD_60, NO_DEADLINE, PRESENTED_NS)
        assertEquals(0, shortOverrun)

        val longOverrun = frameFlagsOf(26f, REFRESH_PERIOD_60, NO_DEADLINE, PRESENTED_NS)
        assertEquals(FrameFlags.JANK or FrameFlags.DROPPED, longOverrun)
    }

    private companion object {
        const val REFRESH_PERIOD_60 = 1000f / 60f
        const val REFRESH_PERIOD_120 = 1000f / 120f
        const val PRESENTED_NS = 10_000_000_000L
        const val NO_DEADLINE = 0L
    }
}
