package com.velocity.launcher

import com.velocity.launcher.ui.compose.components.WavePhysicsEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Search and settings sit at the bottom of the rail, right where a drag towards Y or # overshoots.
 * They run only for a tap: the finger must come down and lift on that same action.
 */
class RailReleasedActionTest {

    private val rail = listOf("★", "A", "M", "Y", "#", "🔍", "⚙")
    private val y = rail.indexOf("Y")
    private val search = rail.indexOf("🔍")
    private val settings = rail.indexOf("⚙")

    private fun released(start: Int, release: Int, normally: Boolean = true) =
        WavePhysicsEngine.resolveReleasedAction(rail, start, release, normally)

    @Test
    fun aDragFromALetterThatOvershootsOntoAnActionRunsNothing() {
        assertNull(released(start = y, release = settings))
        assertNull(released(start = y, release = search))
    }

    @Test
    fun aTapOnAnActionRunsIt() {
        assertEquals("🔍", released(start = search, release = search))
        assertEquals("⚙", released(start = settings, release = settings))
    }

    @Test
    fun slidingFromOneActionToTheOtherRunsNothing() {
        assertNull(released(start = search, release = settings))
    }

    @Test
    fun aCancelledGestureRunsNothing() {
        assertNull(released(start = settings, release = settings, normally = false))
    }

    @Test
    fun releasingOnALetterIsNotAnAction() {
        assertNull(released(start = search, release = y))
    }
}
