package com.velocity.launcher

import com.velocity.launcher.ui.compose.components.WavePhysicsEngine
import com.velocity.launcher.ui.compose.components.WaveRenderBuffer
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.double
import io.kotest.property.arbitrary.int
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Wave rail invariants that the current rail violates (red until Fase 2 replaces the falloff,
 * see spec/wave). Same setup as [WaveRailPropertiesTest].
 *
 * Wave rail invariants from docs/design/components/WaveRail.md, checked against the rail's pure
 * maths with the values the screen uses (18 rail items of 22px, radius 3.5 items, lens spread 1 item).
 * The proofs for the target falloff live in the .smt2 files under spec/wave; these properties tie
 * the code to them.
 */
class WaveRailTargetPropertiesTest {

    private val count = 18
    private val itemH = 22f
    private val railH = count * itemH
    private val radius = 3.5f * itemH
    private val maxDx = 72f
    private val config = PropTestConfig(seed = 20261213L)

    private fun select(touchY: Float, previous: Int): Int = WavePhysicsEngine.resolveActiveIndex(
        touchY = touchY,
        previousIndex = previous,
        itemCount = count,
        itemHeight = itemH,
        radius = radius,
        spreadPx = itemH,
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
            radiusPx = radius,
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
            buffer, count, itemH, touchY, 1f, radius, maxDx, true, false, BooleanArray(count)
        )
        return buffer.displacements.copyOf()
    }

    /** Rule 1: moving the finger a hundredth of a pixel across a letter centre moves no letter by more than a pixel. */
    @Test
    fun drawnPositionsAreContinuousInFingerPosition() = runBlocking<Unit> {
        checkAll(config.copy(iterations = 200), Arb.int(0 until count)) { i ->
            val centre = (i + 0.5f) * itemH
            val before = centroids(centre - 0.005f)
            val after = centroids(centre + 0.005f)
            for (j in 0 until count) {
                assertTrue(
                    "letter $j jumped ${after[j] - before[j]}px when the finger crossed letter $i",
                    abs(after[j] - before[j]) <= 1f
                )
            }
        }
    }

    /** Rule 2: letters farther than R = 3.5 items from the finger do not move. */
    @Test
    fun onlyLettersNearTheFingerAreDisplaced() = runBlocking<Unit> {
        checkAll(config, Arb.double(0.0, railH.toDouble())) { y ->
            val dx = displacements(y.toFloat())
            for (j in 0 until count) {
                val distanceInItems = abs((j + 0.5f) * itemH - y.toFloat()) / itemH
                if (distanceInItems >= 3.5f) {
                    assertEquals("letter $j is $distanceInItems items away", 0f, dx[j], 0.5f)
                }
            }
        }
    }

    /** Rule 5: jitter smaller than 15% of a letter around a boundary does not change the selection. */
    @Test
    fun jitterAtABoundaryDoesNotFlipTheSelection() = runBlocking<Unit> {
        checkAll(config.copy(iterations = 200), Arb.int(1 until count), Arb.double(0.01, 0.14)) { boundary, jitter ->
            val edge = boundary * itemH
            // Selection is stateful: the finger settles on one side, then jitters across the boundary.
            val a = select(edge - (jitter * itemH).toFloat(), previous = -1)
            val b = select(edge + (jitter * itemH).toFloat(), previous = a)
            val c = select(edge - (jitter * itemH).toFloat(), previous = b)
            assertEquals("selection flipped at boundary $boundary with jitter $jitter", a, b)
            assertEquals("selection flipped back at boundary $boundary with jitter $jitter", b, c)
        }
    }
}
