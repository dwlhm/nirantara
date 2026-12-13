package com.velocity.launcher

import com.velocity.launcher.ui.widget.WidgetIdleGate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The gate is pure timing logic, so it is driven here with a fake clock instead of real delays: the
 * interesting behaviour is all about what happens just before each threshold, and waiting out real
 * seconds per case would test nothing extra.
 */
class WidgetIdleGateTest {

    private class FakeClock(var now: Long = 0L) {
        fun advance(ms: Long) {
            now += ms
        }
    }

    private val clock = FakeClock()

    private fun newGate() = WidgetIdleGate(
        nowMs = { clock.now },
        idleDelayMs = WidgetIdleGate.IDLE_DELAY_MS,
        resumeGraceMs = WidgetIdleGate.RESUME_GRACE_MS
    )

    @Test
    fun startsBusyAndTurnsQuiescentAfterTheIdleDelay() {
        val gate = newGate()
        assertFalse(gate.quiescent.value)

        clock.advance(WidgetIdleGate.IDLE_DELAY_MS - 1)
        gate.tick()
        assertFalse(gate.quiescent.value)

        clock.advance(1)
        gate.tick()
        assertTrue(gate.quiescent.value)
    }

    @Test
    fun activityResetsTheCountdown() {
        val gate = newGate()
        clock.advance(WidgetIdleGate.IDLE_DELAY_MS)
        gate.tick()
        assertTrue(gate.quiescent.value)

        gate.notePointerActivity()
        assertFalse("Activity must break quiescence immediately", gate.quiescent.value)

        clock.advance(WidgetIdleGate.IDLE_DELAY_MS - 1)
        gate.tick()
        assertFalse(gate.quiescent.value)

        clock.advance(1)
        gate.tick()
        assertTrue(gate.quiescent.value)
    }

    @Test
    fun scrollActiveKeepsTheGateAwakeAndRestartsTheCountdownOnStop() {
        val gate = newGate()
        gate.setScrollActive(true)

        clock.advance(WidgetIdleGate.IDLE_DELAY_MS * 4)
        gate.tick()
        assertFalse("A scrolling list is never quiescent", gate.quiescent.value)

        gate.setScrollActive(false)
        clock.advance(WidgetIdleGate.IDLE_DELAY_MS - 1)
        gate.tick()
        assertFalse("The fling after release has to pass before the countdown starts", gate.quiescent.value)

        clock.advance(1)
        gate.tick()
        assertTrue(gate.quiescent.value)
    }

    @Test
    fun blockingUiPreventsQuiescence() {
        val gate = newGate()
        gate.setBlockingUi(true)

        clock.advance(WidgetIdleGate.IDLE_DELAY_MS * 4)
        gate.tick()
        assertFalse(gate.quiescent.value)

        gate.setBlockingUi(false)
        clock.advance(WidgetIdleGate.IDLE_DELAY_MS)
        gate.tick()
        assertTrue(gate.quiescent.value)
    }

    @Test
    fun waveDraggingPreventsQuiescence() {
        val gate = newGate()
        gate.setWaveDragging(true)

        clock.advance(WidgetIdleGate.IDLE_DELAY_MS * 4)
        gate.tick()
        assertFalse(gate.quiescent.value)

        gate.setWaveDragging(false)
        clock.advance(WidgetIdleGate.IDLE_DELAY_MS)
        gate.tick()
        assertTrue(gate.quiescent.value)
    }

    @Test
    fun resumeFromBackgroundEnforcesTheGracePeriod() {
        val gate = newGate()
        gate.noteResumedFromBackground()

        clock.advance(WidgetIdleGate.IDLE_DELAY_MS)
        gate.tick()
        assertFalse("Idle time alone must not outlast the resume grace", gate.quiescent.value)

        clock.advance(WidgetIdleGate.RESUME_GRACE_MS - WidgetIdleGate.IDLE_DELAY_MS - 1)
        gate.tick()
        assertFalse(gate.quiescent.value)

        clock.advance(1)
        gate.tick()
        assertTrue(gate.quiescent.value)
    }

    @Test
    fun activityDuringResumeGraceRestartsTheCountdown() {
        val gate = newGate()
        gate.noteResumedFromBackground()
        clock.advance(WidgetIdleGate.IDLE_DELAY_MS)
        gate.tick()
        assertFalse(gate.quiescent.value)

        gate.notePointerActivity()
        clock.advance(WidgetIdleGate.IDLE_DELAY_MS - 1)
        gate.tick()
        assertFalse("Activity inside the grace restarts the idle countdown", gate.quiescent.value)

        clock.advance(1)
        gate.tick()
        assertTrue(gate.quiescent.value)
    }
}