package com.velocity.launcher

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.data.ScrollbarPosition
import com.velocity.launcher.data.ScrollbarVerticalAlignment
import com.velocity.launcher.ui.compose.components.WaveAlphabetScrollbar
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * TalkBack cannot drag the rail (touch exploration takes the finger), so every rail entry is a node
 * of its own that a double tap selects exactly as a tap on it does.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class WaveRailAccessibilityTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val alphabet = listOf("★", "A", "C", "#", "🔍", "⚙")
    private val selected = mutableListOf<String>()

    @Test
    fun everyEntryIsANamedNodeThatSelectsLikeATap() {
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Box(Modifier.fillMaxSize()) {
                    WaveAlphabetScrollbar(
                        position = ScrollbarPosition.RIGHT,
                        alphabet = alphabet,
                        verticalAlignment = ScrollbarVerticalAlignment.BOTTOM,
                        hapticEnabled = false,
                        onLetterSelected = { selected += it },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        listOf("Favorit", "A", "C", "Angka dan simbol", "Cari", "Pengaturan").forEach { name ->
            composeRule.onNodeWithContentDescription(name).performSemanticsAction(SemanticsActions.OnClick)
        }
        assertEquals(alphabet, selected)
    }
}
