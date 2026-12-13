package com.velocity.launcher.screenshot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.velocity.launcher.data.ScrollbarPosition
import com.velocity.launcher.data.ScrollbarVerticalAlignment
import com.velocity.launcher.ui.compose.components.WaveAlphabetScrollbar
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the wave rail on the JVM so its shape can be looked at, and later diffed, without a
 * device. Images land in app/build/outputs/roborazzi; record with `-Proborazzi.test.record=true`.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class WaveRailScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val alphabet = listOf("★", "A", "B", "C", "D", "F", "G", "K", "M", "N", "P", "S", "T", "W", "Y", "#", "🔍", "⚙")

    private fun setRail() {
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    WaveAlphabetScrollbar(
                        position = ScrollbarPosition.RIGHT,
                        alphabet = alphabet,
                        currentLetters = setOf("C"),
                        verticalAlignment = ScrollbarVerticalAlignment.BOTTOM,
                        hapticEnabled = false,
                        onLetterSelected = {},
                        modifier = Modifier.fillMaxSize().testTag(RAIL_TAG)
                    )
                }
            }
        }
    }

    @Test
    fun railAtRest() {
        setRail()
        composeRule.onNodeWithTag(RAIL_TAG).captureRoboImage("build/outputs/roborazzi/wave_rail_rest.png")
    }

    @Test
    fun railMidDrag() {
        setRail()
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag(RAIL_TAG).performTouchInput {
            // The rail's touch strip hugs the right edge; hold a finger on it about two thirds down.
            down(Offset(width - 20f, height * 0.70f))
        }
        // The rail animates from a withFrameNanos loop: step frame by frame, nudging the finger so
        // the pointer stream stays live, until the springs have settled.
        repeat(30) {
            composeRule.onNodeWithTag(RAIL_TAG).performTouchInput { moveBy(Offset(0f, 1f)) }
            composeRule.mainClock.advanceTimeByFrame()
        }
        composeRule.onNodeWithTag(RAIL_TAG).captureRoboImage("build/outputs/roborazzi/wave_rail_drag.png")
        composeRule.onNodeWithTag(RAIL_TAG).performTouchInput { up() }
    }

    private companion object {
        const val RAIL_TAG = "wave-rail"
    }
}
