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
 * Search is a button of its own below the rail (docs/design: touch targets at least 48dp), not a
 * 22dp rail letter a thumb hit "Y" instead of, drawn on the letters' axis. Settings is not on the
 * rail. A drag from a letter that runs past the rail's end stays a rail gesture.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class RailActionsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var searches = 0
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
                        modifier = Modifier.fillMaxSize().testTag("rail")
                    )
                }
            }
        }
    }

    @Test
    fun searchIsA48dpTargetOnTheLettersAxisAndSettingsIsNotOnTheRail() {
        setRail()
        val density = composeRule.density.density
        val search = composeRule.onNodeWithContentDescription("Cari").fetchSemanticsNode().boundsInRoot
        val letter = composeRule.onNodeWithContentDescription("Y").fetchSemanticsNode().boundsInRoot
        assertTrue("search is ${search.height / density}dp high", search.height / density >= 48f - 0.5f)
        assertTrue("search is ${search.width / density}dp wide", search.width / density >= 48f - 0.5f)
        val rootRight = composeRule.onNodeWithTag("rail").fetchSemanticsNode().boundsInRoot.right
        // The letters are drawn 18dp in from the edge; the search icon sits on the same axis.
        assertEquals(rootRight - 18f * density, search.center.x, 1f * density)
        assertTrue("search sits right below Y", search.top >= letter.bottom - 0.5f && search.top - letter.bottom < 4f * density)
        assertTrue(composeRule.onAllNodesWithContentDescription("Pengaturan").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithContentDescription("Cari").performClick()
        assertEquals(1, searches)
    }

    @Test
    fun aDragFromALetterOntoSearchDoesNotRunIt() {
        setRail()
        val y = composeRule.onNodeWithContentDescription("Y").fetchSemanticsNode().boundsInRoot.center.y
        val settingsY = composeRule.onNodeWithContentDescription("Cari").fetchSemanticsNode().boundsInRoot.center.y
        composeRule.onNodeWithTag("rail").performTouchInput {
            down(Offset(width - 20f, y))
            repeat(10) { moveTo(Offset(width - 20f, y + (settingsY - y) * (it + 1) / 10f)) }
            up()
        }
        composeRule.waitForIdle()
        assertEquals(0, searches)
        assertTrue("the drag still selected Y: $letters", "Y" in letters)
    }
}
