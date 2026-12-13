package com.velocity.launcher.debug.perf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Covers the windowing and aggregation math the HUD readout is built on.
 *
 * The cases that matter are the ones that made the old count-bounded window wrong: a
 * readout that keeps describing frames from long after the launcher stopped drawing,
 * and a readout that invents a frame rate for an idle app.
 */
class FrameWindowTest {

    private val phases = FloatArray(PHASES.size) { PHASE_MS }

    private fun FrameWindow.addFrame(presentedNs: Long, totalMs: Float, flags: Int = 0) {
        add(presentedNs = presentedNs, totalMs = totalMs, flags = flags, phaseMs = phases)
    }

    @Test
    fun `samples older than the window are evicted`() {
        val window = FrameWindow()
        // 10 ms apart, so 1000 frames span 10 s: far more than the window holds.
        repeat(1000) { index ->
            window.addFrame(presentedNs = index * FRAME_INTERVAL_NS, totalMs = TOTAL_MS)
        }
        // The ring keeps the newest FRAME_WINDOW_CAPACITY samples at most, so the
        // eviction below starts from the oldest one it actually still holds.
        assertEquals(FRAME_WINDOW_CAPACITY, window.count)

        val cutoffNs = 1000 * FRAME_INTERVAL_NS - FRAME_WINDOW_MS * NANOS_PER_MILLI
        val evicted = window.evictOlderThan(cutoffNs)

        // Frames land every 10 ms, so a 2000 ms window holds 200 of them.
        assertEquals(FRAME_WINDOW_CAPACITY - 200, evicted)
        assertEquals(200, window.count)

        val stats = window.summarize()
        assertTrue(stats.hasSamples)
        // Only the frames inside the window are counted, and they are the newest ones.
        assertEquals(TOTAL_MS, stats.averageFrameMs, TOLERANCE_MS)
    }

    @Test
    fun `a fully evicted window reports the idle result`() {
        val window = FrameWindow()
        repeat(50) { index ->
            window.addFrame(
                presentedNs = index * FRAME_INTERVAL_NS,
                totalMs = TOTAL_MS,
                flags = FrameFlags.JANK or FrameFlags.DROPPED or FrameFlags.DEADLINE_MISS
            )
        }
        assertTrue(window.summarize().jankPercent > 0f)

        window.evictOlderThan(50 * FRAME_INTERVAL_NS)

        val stats = window.summarize()
        assertEquals(FrameWindowStats.EMPTY, stats)
        assertFalse(stats.hasSamples)
        // Idle is reported as measured-and-clean, not as unmeasured.
        assertEquals(0f, stats.jankPercent, TOLERANCE_MS)
        assertEquals(0f, stats.framesPerSecond, TOLERANCE_MS)
        assertEquals(0, stats.droppedFrames)
        assertEquals(0, stats.deadlineMisses)
    }

    @Test
    fun `jank drop and miss percentages come from the window`() {
        val window = FrameWindow()
        // Ten frames: four janky, three of which also missed their deadline.
        val flagsPerSample = listOf(
            0,
            FrameFlags.JANK,
            FrameFlags.JANK or FrameFlags.DROPPED,
            FrameFlags.JANK or FrameFlags.DROPPED or FrameFlags.DEADLINE_MISS,
            FrameFlags.JANK or FrameFlags.DROPPED or FrameFlags.DEADLINE_MISS,
            FrameFlags.JANK or FrameFlags.DROPPED,
            0,
            0,
            0,
            0
        )
        flagsPerSample.forEachIndexed { index, flags ->
            window.addFrame(presentedNs = index * FRAME_INTERVAL_NS, totalMs = TOTAL_MS, flags = flags)
        }

        val stats = window.summarize()

        assertEquals(50f, stats.jankPercent, TOLERANCE_MS)
        assertEquals(4, stats.droppedFrames)
        assertEquals(2, stats.deadlineMisses)
    }

    @Test
    fun `evicting one sample moves every derived statistic`() {
        val window = FrameWindow()
        repeat(10) { index ->
            val flags = if (index == 0) FrameFlags.JANK else 0
            window.addFrame(presentedNs = index * FRAME_INTERVAL_NS, totalMs = TOTAL_MS, flags = flags)
        }
        val before = window.summarize()
        assertEquals(10f, before.jankPercent, TOLERANCE_MS)

        window.evictOlderThan(FRAME_INTERVAL_NS)

        val after = window.summarize()
        assertEquals(9, window.count)
        assertEquals(0f, after.jankPercent, TOLERANCE_MS)
    }

    @Test
    fun `frame rate and percentiles come from the window`() {
        val window = FrameWindow()
        val totalMs = listOf(4f, 6f, 8f, 10f, 12f, 14f, 16f, 18f, 20f, 22f)
        totalMs.forEachIndexed { index, frameMs ->
            window.addFrame(presentedNs = index * FRAME_INTERVAL_NS, totalMs = frameMs)
        }

        val stats = window.summarize()

        // 9 gaps of 10 ms cover 0.09 s, so the window describes 100 frames a second. The
        // 95th percentile index rounds onto the slowest sample, so p95 and max agree.
        assertEquals(100f, stats.framesPerSecond, TOLERANCE_FPS)
        assertEquals(13f, stats.averageFrameMs, TOLERANCE_MS)
        assertEquals(22f, stats.maxFrameMs, TOLERANCE_MS)
        assertEquals(22f, stats.p95FrameMs, TOLERANCE_MS)
    }

    @Test
    fun `a single frame is not a frame rate`() {
        val window = FrameWindow()
        window.addFrame(presentedNs = FRAME_INTERVAL_NS, totalMs = TOTAL_MS)

        val stats = window.summarize()

        assertTrue(stats.hasSamples)
        assertEquals(0f, stats.framesPerSecond, TOLERANCE_MS)
        assertEquals(TOTAL_MS, stats.averageFrameMs, TOLERANCE_MS)
    }

    @Test
    fun `overflowing the window slides it to the newest samples`() {
        val window = FrameWindow(capacity = 8)
        repeat(20) { index ->
            window.addFrame(presentedNs = index * FRAME_INTERVAL_NS, totalMs = TOTAL_MS)
        }

        assertEquals(8, window.count)
        val stats = window.summarize()
        assertTrue(stats.hasSamples)
        assertEquals(TOTAL_MS, stats.averageFrameMs, TOLERANCE_MS)
    }

    @Test
    fun `phase averages skip the phases the platform did not report`() {
        val window = FrameWindow()
        val reported = FloatArray(PHASES.size) { index -> if (index == 0) PHASE_MS else UNKNOWN_PHASE }
        window.add(presentedNs = FRAME_INTERVAL_NS, totalMs = TOTAL_MS, flags = 0, phaseMs = reported)

        val stats = window.summarize()

        assertEquals(PHASE_MS, stats.phaseAverages[0].averageMs, TOLERANCE_MS)
        assertEquals(0f, stats.phaseAverages[1].averageMs, TOLERANCE_MS)
    }

    @Test
    fun `clearing forgets every sample`() {
        val window = FrameWindow()
        window.addFrame(presentedNs = FRAME_INTERVAL_NS, totalMs = TOTAL_MS)

        window.clear()

        assertEquals(0, window.count)
        assertEquals(FrameWindowStats.EMPTY, window.summarize())
    }

    private companion object {
        const val FRAME_INTERVAL_NS = 10_000_000L
        const val TOTAL_MS = 16f
        const val PHASE_MS = 2f
        const val UNKNOWN_PHASE = -1f
        const val TOLERANCE_MS = 0.001f
        const val TOLERANCE_FPS = 0.1f
    }
}