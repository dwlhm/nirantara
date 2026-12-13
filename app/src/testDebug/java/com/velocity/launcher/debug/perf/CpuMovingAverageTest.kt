package com.velocity.launcher.debug.perf

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Covers the CPU smoothing the readout shows.
 *
 * A single tick delta is the rawest number on the HUD and the easiest to misread: any
 * burst, any allocation, any one slow tick lands at 80%+ and reads as a problem.
 */
class CpuMovingAverageTest {

    @Test
    fun `a tick percentage is the busy fraction of that tick`() {
        // 50 ms of process CPU across a 250 ms tick is 20%.
        assertEquals(20f, cpuPercentOf(1_000L, 1_050L, 250L), TOLERANCE_PERCENT)
        assertEquals(0f, cpuPercentOf(1_000L, 1_000L, 0L), TOLERANCE_PERCENT)
    }

    @Test
    fun `the average covers the smoothing window`() {
        val samples = listOf(
            CpuSample(atMs = 0L, percent = 80f),
            CpuSample(atMs = TICK_MS, percent = 40f),
            CpuSample(atMs = 2 * TICK_MS, percent = 0f)
        )

        // Read at 500 ms with a 2000 ms window: nothing has fallen out yet.
        assertEquals(40f, cpuMovingAverage(samples, nowMs = 500L, windowMs = WINDOW_MS), TOLERANCE_PERCENT)
    }

    @Test
    fun `readings older than the window leave the average`() {
        val samples = listOf(
            CpuSample(atMs = 0L, percent = 80f),
            CpuSample(atMs = TICK_MS, percent = 0f),
            CpuSample(atMs = 2 * TICK_MS, percent = 0f)
        )

        // At 3 s the 80% burst is three seconds old and must no longer pull the
        // reading up.
        assertEquals(0f, cpuMovingAverage(samples, nowMs = 3_000L, windowMs = WINDOW_MS), TOLERANCE_PERCENT)
    }

    @Test
    fun `a burst decays as the quiet ticks overtake it`() {
        val samples = mutableListOf(CpuSample(atMs = 0L, percent = 80f))
        var atMs = 0L
        var smoothed = 0f
        repeat(3) {
            atMs += TICK_MS
            samples.add(CpuSample(atMs = atMs, percent = 0f))
            smoothed = cpuMovingAverage(samples, nowMs = atMs, windowMs = WINDOW_MS)
        }

        // 80% against three quiet ticks, then against four.
        assertEquals(20f, smoothed, TOLERANCE_PERCENT)
        atMs += TICK_MS
        samples.add(CpuSample(atMs = atMs, percent = 0f))
        assertEquals(16f, cpuMovingAverage(samples, nowMs = atMs, windowMs = WINDOW_MS), TOLERANCE_PERCENT)
    }

    @Test
    fun `a single reading is reported as itself`() {
        val samples = listOf(CpuSample(atMs = 0L, percent = 80f))

        // Averaged with nothing it would read as idle, which would hide the burst
        // that has only just happened.
        assertEquals(80f, cpuMovingAverage(samples, nowMs = 10_000L, windowMs = WINDOW_MS), TOLERANCE_PERCENT)
    }

    @Test
    fun `no readings report zero`() {
        assertEquals(0f, cpuMovingAverage(emptyList(), nowMs = 1_000L, windowMs = WINDOW_MS), TOLERANCE_PERCENT)
    }

    private companion object {
        const val TICK_MS = 250L
        const val WINDOW_MS = 2_000L
        const val TOLERANCE_PERCENT = 0.001f
    }
}