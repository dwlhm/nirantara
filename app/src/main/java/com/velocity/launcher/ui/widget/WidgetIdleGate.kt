package com.velocity.launcher.ui.widget

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Aggregates every "the launcher is busy" signal into one [quiescent] flag.
 *
 * Pausing a widget is only free while the screen is still: hiding a countdown the user is about to
 * look at flashes the row empty, and hiding it mid-gesture makes the gesture land on nothing. So
 * quiescence is a debounced claim rather than an instantaneous one - any signal pushes the deadline
 * out, and it only comes back after [idleDelayMs] of complete silence.
 *
 * Returning from another app needs more than that silence. The launcher is restored with widgets
 * already laid out but frames still draining, and pausing straight away measures that settling as if
 * it were steady-state idling, so [noteResumedFromBackground] holds quiescence off for an extra
 * [resumeGraceMs].
 *
 * The time source is injected because the whole class is timing logic: with a fake clock the
 * boundaries are testable without waiting out real seconds.
 */
class WidgetIdleGate(
    private val nowMs: () -> Long = { SystemClock.elapsedRealtime() },
    private val idleDelayMs: Long = IDLE_DELAY_MS,
    private val resumeGraceMs: Long = RESUME_GRACE_MS
) {

    private val _quiescent = MutableStateFlow(false)
    val quiescent: StateFlow<Boolean> = _quiescent.asStateFlow()

    private var lastActivityMs: Long = nowMs()
    private var resumeGraceEndsAtMs: Long = Long.MIN_VALUE
    private var scrollActive: Boolean = false
    private var waveDragging: Boolean = false
    private var blockingUi: Boolean = false

    fun notePointerActivity() {
        lastActivityMs = nowMs()
        _quiescent.value = false
    }

    fun setScrollActive(active: Boolean) {
        if (scrollActive == active) return
        scrollActive = active
        // Both edges matter: starting a scroll must not pause, and stopping one must restart the
        // countdown, because the fling that follows the finger keeps drawing for a while after the
        // list has already settled.
        notePointerActivity()
    }

    fun setWaveDragging(dragging: Boolean) {
        if (waveDragging == dragging) return
        waveDragging = dragging
        notePointerActivity()
    }

    fun setBlockingUi(blocking: Boolean) {
        if (blockingUi == blocking) return
        blockingUi = blocking
        notePointerActivity()
    }

    fun noteResumedFromBackground() {
        resumeGraceEndsAtMs = nowMs() + resumeGraceMs
        notePointerActivity()
    }

    /**
     * Re-evaluates quiescence against the clock.
     *
     * Called on a short interval by the owner rather than self-scheduling, so the gate holds no
     * threads of its own and stops being sampled the moment its owner goes away. While the list
     * reports itself as scrolling the deadline is pushed forward here instead of relying on the
     * caller to keep reporting, which is what keeps a fling from being mistaken for idle.
     */
    fun tick() {
        val now = nowMs()
        if (scrollActive) {
            lastActivityMs = now
        }
        _quiescent.value = !scrollActive &&
            !waveDragging &&
            !blockingUi &&
            now - lastActivityMs >= idleDelayMs &&
            now >= resumeGraceEndsAtMs
    }

    companion object {
        /** Quiet time required before the launcher may be considered idle. */
        const val IDLE_DELAY_MS = 2000L

        /** Extra quiet time required after returning from another app. */
        const val RESUME_GRACE_MS = 4000L

        /** How often the owner re-evaluates the gate. */
        const val RECHECK_INTERVAL_MS = 500L
    }
}