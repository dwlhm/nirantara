package com.velocity.launcher.debug.perf

import android.view.FrameMetrics

/** One phase of a frame as reported by `FrameMetrics`. */
enum class FramePhase(val label: String, val metricId: Int) {
    INPUT("in", FrameMetrics.INPUT_HANDLING_DURATION),
    ANIMATION("anim", FrameMetrics.ANIMATION_DURATION),
    LAYOUT("layout", FrameMetrics.LAYOUT_MEASURE_DURATION),
    DRAW("draw", FrameMetrics.DRAW_DURATION),
    SYNC("sync", FrameMetrics.SYNC_DURATION)
}

/** Average duration of a single frame phase over the sampling window. */
data class PhaseAverage(val phase: FramePhase, val averageMs: Float)

/**
 * Immutable sample of frame and process diagnostics.
 *
 * Frame statistics describe the frames presented inside the last frame window, not
 * the last N frames ever produced, so they empty out instead of freezing on an old
 * busy moment. Memory describes the process as of the last tick.
 * CPU is a moving average over the smoothing window rather than a single tick delta,
 * which on its own spikes on any burst.
 *
 * Values that could not be read are reported as a neutral value rather than as a
 * plausible-looking number: memory readings that failed use [MEMORY_UNAVAILABLE].
 */
data class PerfSnapshot(
    val hasFrameSamples: Boolean = false,
    val framesPerSecond: Float = 0f,
    val refreshRateHz: Float = 0f,
    val averageFrameMs: Float = 0f,
    val p95FrameMs: Float = 0f,
    val maxFrameMs: Float = 0f,
    val jankPercent: Float = 0f,
    val droppedFrames: Int = 0,
    val deadlineMisses: Int = 0,
    val cpuPercent: Float = 0f,
    val javaHeapUsedBytes: Long = 0L,
    val javaHeapMaxBytes: Long = 0L,
    val nativeHeapAllocatedBytes: Long = 0L,
    val nativeHeapTotalBytes: Long = 0L,
    val rssKiloBytes: Long = MEMORY_UNAVAILABLE,
    val pssKiloBytes: Long = MEMORY_UNAVAILABLE,
    val phaseAverages: List<PhaseAverage> = emptyList()
) {
    companion object {
        /** Reported instead of a memory reading that could not be obtained. */
        const val MEMORY_UNAVAILABLE = -1L
    }
}
