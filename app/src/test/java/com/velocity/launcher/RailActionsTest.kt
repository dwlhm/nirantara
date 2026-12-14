package com.velocity.launcher

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.data.ScrollbarPosition
import com.velocity.launcher.data.ScrollbarVerticalAlignment
import com.velocity.launcher.ui.compose.components.WaveAlphabetScrollbar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Search and settings are buttons of their own below the rail (docs/design: touch targets at
 * least 48dp), not 22dp rail letters a thumb hit "Y" instead of. A drag from a letter that runs past
 * the rail's end stays a rail gesture and runs neither.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class RailActionsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var searches = 0
    private var settings = 0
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
                        onSearch = { searches++ },
                        onSettings = { settings++ },
                        modifier = Modifier.fillMaxSize().testTag("rail")
                    )
                }
            }
        }
    }

    @Test
    fun theActionsAreTappableButtonsAtLeast48dp() {
        setRail()
        val density = composeRule.density.density
        for (name in listOf("Cari", "Pengaturan")) {
            val bounds = composeRule.onNodeWithContentDescription(name).fetchSemanticsNode().boundsInRoot
            assertTrue("$name is ${bounds.height / density}dp high", bounds.height / density >= 48f - 0.5f)
            assertTrue("$name is ${bounds.width / density}dp wide", bounds.width / density >= 48f - 0.5f)
        }
        composeRule.onNodeWithContentDescription("Cari").performClick()
        composeRule.onNodeWithContentDescription("Pengaturan").performClick()
        assertEquals(1 to 1, searches to settings)
    }

    @Test
    fun aDragFromALetterOntoTheActionsRunsNeither() {
        setRail()
        val y = composeRule.onNodeWithContentDescription("Y").fetchSemanticsNode().boundsInRoot.center.y
        val settingsY = composeRule.onNodeWithContentDescription("Pengaturan").fetchSemanticsNode().boundsInRoot.center.y
        composeRule.onNodeWithTag("rail").performTouchInput {
            down(Offset(width - 20f, y))
            repeat(10) { moveTo(Offset(width - 20f, y + (settingsY - y) * (it + 1) / 10f)) }
            up()
        }
        composeRule.waitForIdle()
        assertEquals(0 to 0, searches to settings)
        assertTrue("the drag still selected Y: $letters", "Y" in letters)
    }
}
