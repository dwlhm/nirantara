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
 * The crest (and the bubble riding on it) must chase the finger's current position on every frame.
 * The spring loop used to capture the target once per snapshotFlow emission and only read a new one
 * after settling, so a finger that kept moving was followed in ~80ms steps towards stale targets.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class WaveRailTrackingTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val alphabet = listOf("★", "A", "B", "C", "D", "F", "G", "K", "M", "N", "P", "S", "T", "W", "Y", "#", "🔍", "⚙")

    @Test
    fun crestFollowsAMovingFingerEveryFrame() {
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
        composeRule.mainClock.autoAdvance = false

        var fingerY = 0f
        composeRule.onNodeWithTag(RAIL_TAG).performTouchInput {
            fingerY = height * 0.55f
            down(Offset(width - 20f, fingerY))
        }
        repeat(10) { composeRule.mainClock.advanceTimeByFrame() }

        // ~8px per 16ms frame, a brisk but ordinary thumb slide. A spring of angular frequency 75
        // tracking that ramp trails by 2v/w, about 13px; stale targets trail by several frames.
        val stepPx = 8f
        var worstLag = 0f
        repeat(20) { frame ->
            composeRule.onNodeWithTag(RAIL_TAG).performTouchInput { moveBy(Offset(0f, stepPx)) }
            fingerY += stepPx
            composeRule.mainClock.advanceTimeByFrame()
            if (frame >= 6) {
                val bubble = composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text))
                    .fetchSemanticsNode().boundsInRoot
                worstLag = maxOf(worstLag, abs(bubble.center.y - fingerY))
            }
        }
        composeRule.onNodeWithTag(RAIL_TAG).performTouchInput { up() }

        assertTrue("bubble trailed the finger by ${worstLag}px", worstLag < 22f)
    }

    private companion object {
        const val RAIL_TAG = "wave-rail"
    }
}
