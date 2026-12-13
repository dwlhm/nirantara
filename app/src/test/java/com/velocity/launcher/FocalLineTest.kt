package com.velocity.launcher

import com.velocity.launcher.ui.compose.focalOffsetFor
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.float
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wave rail rule 8: a jumped-to section lands level with the finger, inside the thumb zone. */
class FocalLineTest {

    @Test
    fun landsLevelWithTheFingerInsideTheThumbZone() = runBlocking<Unit> {
        checkAll(PropTestConfig(seed = 20261213L, iterations = 500), Arb.float(-500f, 3000f), Arb.float(200f, 2600f)) { finger, height ->
            val offset = focalOffsetFor(finger, height)
            assertTrue("offset $offset outside the thumb zone of $height", offset >= (0.35f * height).toInt() && offset <= (0.75f * height).toInt())
            if (finger in 0.35f * height..0.75f * height) assertEquals(finger.toInt(), offset)
        }
    }

    @Test
    fun neverAtTheTopOfTheScreen() {
        assertEquals(700, focalOffsetFor(0f, 2000f))
        assertEquals(1500, focalOffsetFor(1900f, 2000f))
    }

    @Test
    fun withoutAFingerUsesTheTopOfTheZone() {
        assertEquals(700, focalOffsetFor(null, 2000f))
        assertEquals(700, focalOffsetFor(Float.NaN, 2000f))
    }
}
