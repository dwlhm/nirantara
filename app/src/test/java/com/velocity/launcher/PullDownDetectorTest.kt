package com.velocity.launcher

import com.velocity.launcher.ui.gestures.PullDownDetector
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.float
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.pair
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PullDownDetectorTest {

    @Test
    fun firesOncePerGestureAfterTheThreshold() {
        val d = PullDownDetector(100f)
        assertFalse(d.onDrag(0f, 60f))
        assertTrue(d.onDrag(0f, 50f))
        assertFalse("only once per gesture", d.onDrag(0f, 200f))
        d.reset()
        assertTrue(d.onDrag(0f, 150f))
    }

    @Test
    fun upwardMovementTakesBackPull() {
        val d = PullDownDetector(100f)
        assertFalse(d.onDrag(0f, 80f))
        assertFalse(d.onDrag(0f, -70f))
        assertFalse(d.onDrag(0f, 80f))
    }

    @Test
    fun aGestureThatStartedBelowTheTopNeverFires() {
        // A drag from mid-list scrolls the list to its top and keeps pulling: the rest of that same
        // drag is not a pull on a list at its top, so it must not open the shade.
        val d = PullDownDetector(100f)
        d.reset(armed = false)
        assertFalse(d.onDrag(0f, 150f))
        assertFalse(d.onDrag(0f, 400f))
        d.reset(armed = true)
        assertTrue("the next gesture, started at the top, still fires", d.onDrag(0f, 150f))
    }

    @Test
    fun aSidewaysSwipeThatDriftsDownDoesNotFire() {
        val d = PullDownDetector(100f)
        assertFalse(d.onDrag(300f, 120f))
    }

    @Test
    fun firesAtMostOnceAndExactlyWhenTheNetPullIsLongAndVertical() = runBlocking<Unit> {
        checkAll(
            PropTestConfig(seed = 20261213L, iterations = 500),
            Arb.list(Arb.pair(Arb.float(-60f, 60f), Arb.float(-80f, 80f)), 0..30)
        ) { steps ->
            val d = PullDownDetector(100f)
            val fires = steps.map { (dx, dy) -> d.onDrag(dx, dy) }
            assertTrue(fires.count { it } <= 1)
            // Reference: running net pull clamped at zero, running sideways sum.
            var pulled = 0f
            var sideways = 0f
            var expected = -1
            steps.forEachIndexed { i, (dx, dy) ->
                if (expected < 0) {
                    pulled = (pulled + dy).coerceAtLeast(0f)
                    sideways += dx
                    if (pulled >= 100f && abs(sideways) < pulled) expected = i
                }
            }
            assertEquals(expected, fires.indexOf(true))
        }
    }
}
