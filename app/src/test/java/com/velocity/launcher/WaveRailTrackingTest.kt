package com.velocity.launcher

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.data.ScrollbarPosition
import com.velocity.launcher.data.ScrollbarVerticalAlignment
import com.velocity.launcher.ui.compose.components.WaveAlphabetScrollbar
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.math.abs

/**
 * The crest must chase the finger's current position on every frame: the spring loop used to
 * capture the target once per snapshotFlow emission and only read a new one after settling, so a
 * finger that kept moving was followed in ~80ms steps towards stale targets. The bubble labels the
 * selected letter and must sit on it, not on the finger.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class WaveRailTrackingTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val alphabet = listOf("★", "A", "B", "C", "D", "F", "G", "K", "M", "N", "P", "S", "T", "W", "Y", "#")

    @Test
    fun crestFollowsAMovingFingerEveryFrame() {
        setRail()
        composeRule.mainClock.autoAdvance = false

        // The bubble hugs the crest sideways, and the crest's reach is the finger's distance from
        // the edge plus a clearance. Start 40dp in, so every step stays clear of the min/max clamp.
        val density = composeRule.density.density
        var fingerX = 0f
        composeRule.onNodeWithTag(RAIL_TAG).performTouchInput {
            fingerX = width - 40f * density
            // Mid-rail (cell 9, "N"): a text letter, so the bubble is a Text node.
            down(Offset(fingerX, (891f - 120f - 16 * 22f + 9.5f * 22f) * density))
        }
        repeat(20) {
            composeRule.onNodeWithTag(RAIL_TAG).performTouchInput { moveBy(Offset(0f, 0.01f)) }
            composeRule.mainClock.advanceTimeByFrame()
        }
        val startBubbleX = bubbleBounds().center.x
        val startFingerX = fingerX

        // Slide inward 4px per 16ms frame. A displacement spring of angular frequency 50 tracking
        // that ramp trails by 2v/w, about 10px; stale targets trail by several frames more.
        val stepPx = 4f
        var worstLag = 0f
        repeat(20) { frame ->
            composeRule.onNodeWithTag(RAIL_TAG).performTouchInput { moveBy(Offset(-stepPx, 0f)) }
            fingerX -= stepPx
            composeRule.mainClock.advanceTimeByFrame()
            if (frame >= 8) {
                val bubbleTravel = startBubbleX - bubbleBounds().center.x
                worstLag = maxOf(worstLag, abs(bubbleTravel - (startFingerX - fingerX)))
            }
        }
        composeRule.onNodeWithTag(RAIL_TAG).performTouchInput { up() }

        assertTrue("crest trailed the finger by ${worstLag}px", worstLag < 16f)
    }

    @Test
    fun bubbleSitsOnTheSelectedLetterNotTheFinger() {
        setRail()
        composeRule.mainClock.autoAdvance = false

        // w411dp-h891dp: the rail is 16 x 22dp tall, bottom-aligned above 24dp of padding and the 96dp of actions.
        val density = composeRule.density.density
        val itemPx = 22f * density
        val railTopPx = (891f - 120f - 16 * 22f) * density
        // Near the bottom edge of cell 9: the finger is 0.4 of a cell below the letter's centre.
        val fingerY = railTopPx + 9.9f * itemPx
        composeRule.onNodeWithTag(RAIL_TAG).performTouchInput { down(Offset(width - 20f, fingerY)) }
        repeat(30) {
            composeRule.onNodeWithTag(RAIL_TAG).performTouchInput { moveBy(Offset(0f, 0.01f)) }
            composeRule.mainClock.advanceTimeByFrame()
        }
        val bubble = bubbleBounds()
        composeRule.onNodeWithTag(RAIL_TAG).performTouchInput { up() }

        val letterCentreY = railTopPx + 9.5f * itemPx
        assertTrue(
            "bubble centre ${bubble.center.y}px, selected letter centre ${letterCentreY}px",
            abs(bubble.center.y - letterCentreY) < 2f
        )
    }

    @Test
    fun withAnimationsOffTheRailDoesNotBendSideways() {
        // docs/design Gerak: animator duration scale 0x drops the horizontal wave.
        android.provider.Settings.Global.putFloat(
            androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            0f
        )
        setRail()
        composeRule.mainClock.autoAdvance = false
        val density = composeRule.density.density
        composeRule.onNodeWithTag(RAIL_TAG).performTouchInput {
            down(Offset(width - 40f * density, (891f - 120f - 16 * 22f + 9.5f * 22f) * density))
        }
        repeat(10) {
            composeRule.onNodeWithTag(RAIL_TAG).performTouchInput { moveBy(Offset(0f, 0.01f)) }
            composeRule.mainClock.advanceTimeByFrame()
        }
        val startBubbleX = bubbleBounds().center.x
        repeat(20) {
            composeRule.onNodeWithTag(RAIL_TAG).performTouchInput { moveBy(Offset(-4f, 0f)) }
            composeRule.mainClock.advanceTimeByFrame()
        }
        val travel = abs(bubbleBounds().center.x - startBubbleX)
        composeRule.onNodeWithTag(RAIL_TAG).performTouchInput { up() }

        assertTrue("bubble moved ${travel}px sideways with animations off", travel < 1f)
    }

    private fun bubbleBounds() =
        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNode().boundsInRoot

    private fun setRail() {
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Box(Modifier.fillMaxSize()) {
                    WaveAlphabetScrollbar(
                        position = ScrollbarPosition.RIGHT,
                        alphabet = alphabet,
                        verticalAlignment = ScrollbarVerticalAlignment.BOTTOM,
                        hapticEnabled = false,
                        onLetterSelected = {},
                        modifier = Modifier.fillMaxSize().testTag(RAIL_TAG)
                    )
                }
            }
        }
    }

    private companion object {
        const val RAIL_TAG = "wave-rail"
    }
}
