package com.velocity.launcher

import com.velocity.launcher.ui.compose.components.WAVE_CREST_SCALE
import com.velocity.launcher.ui.compose.components.WAVE_SIGMA_ITEMS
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
 * Wave rail shape invariants from docs/design/components/WaveRail.md (continuity and the whole-rail
 * arc), checked against the rail's pure maths. Same setup as [WaveRailPropertiesTest].
 */
class WaveRailTargetPropertiesTest {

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

    /**
     * Rule 2: the whole rail bends. Every letter leaves the edge, and a letter farther from the
     * finger is never pushed out further than a nearer one, so the column reads as one arc.
     */
    @Test
    fun everyLetterBendsLessTheFartherItIs() = runBlocking<Unit> {
        checkAll(config, Arb.double(0.0, railH.toDouble())) { y ->
            val dx = displacements(y.toFloat())
            val distance = FloatArray(count) { abs((it + 0.5f) * itemH - y.toFloat()) }
            for (j in 0 until count) {
                assertTrue("letter $j stayed at the edge with the finger at $y", abs(dx[j]) > 1f)
                for (k in 0 until count) {
                    if (distance[j] < distance[k]) {
                        assertTrue(
                            "letter $k (farther) is out ${abs(dx[k])}px, letter $j only ${abs(dx[j])}px",
                            abs(dx[j]) >= abs(dx[k])
                        )
                    }
                }
            }
        }
    }

    /** Depth: the crest letter is drawn largest, sizes fall off with distance and stay within [1, crest]. */
    @Test
    fun lettersShrinkAwayFromTheCrest() = runBlocking<Unit> {
        checkAll(config, Arb.double(0.0, railH.toDouble())) { y ->
            val buffer = WaveRenderBuffer(count)
            WavePhysicsEngine.computeTransforms(
                buffer, count, itemH, y.toFloat(), 1f, sigma, maxDx, true, false, BooleanArray(count)
            )
            val distance = FloatArray(count) { abs((it + 0.5f) * itemH - y.toFloat()) }
            for (j in 0 until count) {
                val sj = buffer.scales[j]
                assertTrue("letter $j scale $sj out of range", sj >= 1f && sj <= WAVE_CREST_SCALE + 1e-4f)
                for (k in 0 until count) {
                    if (distance[j] < distance[k]) {
                        assertTrue("letter $k (farther) is larger than letter $j", sj >= buffer.scales[k])
                    }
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
