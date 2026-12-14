package com.velocity.launcher

import com.velocity.launcher.ui.compose.components.WAVE_SIGMA_ITEMS
import com.velocity.launcher.ui.compose.components.WavePhysicsEngine
import com.velocity.launcher.ui.compose.components.WaveRenderBuffer
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.double
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Wave rail invariants from docs/design/components/WaveRail.md, checked against the rail's pure
 * maths with the values the screen uses (18 rail items of 22px, sigma WAVE_SIGMA_ITEMS).
 * Letters only move sideways now, so order and selection hold by construction; these properties
 * keep it that way.
 */
class WaveRailPropertiesTest {

    private val count = 18
    private val itemH = 22f
    private val railH = count * itemH
    private val sigma = WAVE_SIGMA_ITEMS * itemH
    private val maxDx = 72f
    private val config = PropTestConfig(seed = 20261213L)

    private fun select(touchY: Float, previous: Int): Int = WavePhysicsEngine.resolveActiveIndex(
        touchY = touchY,
        previousIndex = previous,
        itemCount = count,
        itemHeight = itemH,
        hysteresisPx = 0.15f * itemH
    )

    private fun centroids(touchY: Float): FloatArray {
        val buffer = WaveRenderBuffer(count)
        WavePhysicsEngine.computeTransforms(
            buffer = buffer,
            itemCount = count,
            itemHeightPx = itemH,
            animatedTouchY = touchY,
            waveProgress = 1f,
            sigmaPx = sigma,
            maxDisplacementPx = maxDx,
            isRightSide = true,
            isCompact = false,
            isAnchor = BooleanArray(count)
        )
        return buffer.centroids.copyOf()
    }

    private fun displacements(touchY: Float): FloatArray {
        val buffer = WaveRenderBuffer(count)
        WavePhysicsEngine.computeTransforms(
            buffer, count, itemH, touchY, 1f, sigma, maxDx, true, false, BooleanArray(count)
        )
        return buffer.displacements.copyOf()
    }

    /** Rule 3: drawn letters keep their order and never touch. */
    @Test
    fun drawnLettersKeepTheirOrder() = runBlocking<Unit> {
        checkAll(config, Arb.double(0.0, railH.toDouble())) { y ->
            val c = centroids(y.toFloat())
            for (j in 0 until count - 1) {
                assertTrue("letters $j and ${j + 1} at finger $y", c[j + 1] - c[j] > 0.5f * itemH)
            }
        }
    }

    /** Rule 4: the selected letter is the one drawn nearest the finger. */
    @Test
    fun selectedLetterIsTheNearestDrawnLetter() = runBlocking<Unit> {
        checkAll(config, Arb.double(0.0, railH.toDouble() - 0.001)) { y ->
            val selected = select(y.toFloat(), previous = -1)
            val c = centroids(y.toFloat())
            val nearest = (0 until count).minBy { abs(c[it] - y.toFloat()) }
            assertTrue(
                "finger $y selects $selected, but letter $nearest is drawn nearer",
                abs(c[selected] - y.toFloat()) <= abs(c[nearest] - y.toFloat()) + 0.5f
            )
        }
    }
}
