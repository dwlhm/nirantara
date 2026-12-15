package com.velocity.launcher

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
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

/**
 * The alphabet rail carries letters only: search moved to the bottom-right SpacePill, and settings
 * opens from the list's Nirantara section or search.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class RailActionsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val letters = mutableListOf<String>()

    private fun setRail() {
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Box(Modifier.fillMaxSize()) {
                    WaveAlphabetScrollbar(
                        position = ScrollbarPosition.RIGHT,
                        alphabet = listOf("★", "A", "C", "M", "Y"),
                        verticalAlignment = ScrollbarVerticalAlignment.BOTTOM,
                        hapticEnabled = false,
                        onLetterSelected = { letters += it },
                        modifier = Modifier.fillMaxSize().testTag("rail")
                    )
                }
            }
        }
    }

    @Test
    fun railHasNoSearchOrSettingsButtons() {
        setRail()
        assertTrue(composeRule.onAllNodesWithContentDescription("Cari").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithContentDescription("Pengaturan").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun aDragPastTheLastLetterStillSelectsIt() {
        setRail()
        val y = composeRule.onNodeWithContentDescription("Y").fetchSemanticsNode().boundsInRoot.center.y
        composeRule.onNodeWithTag("rail").performTouchInput {
            down(Offset(width - 20f, y))
            repeat(10) { moveTo(Offset(width - 20f, y + (it + 1) * 8f)) }
            up()
        }
        composeRule.waitForIdle()
        assertTrue("the drag still selected Y: $letters", "Y" in letters)
    }
}
