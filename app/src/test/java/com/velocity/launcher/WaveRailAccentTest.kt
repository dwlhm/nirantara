package com.velocity.launcher

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.data.ScrollbarPosition
import com.velocity.launcher.data.ScrollbarVerticalAlignment
import com.velocity.launcher.ui.compose.components.WaveAlphabetScrollbar
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/**
 * docs/design: kunyit is the one accent; two kunyit things on one screen means one is wrong. At rest
 * the rail marks only the letter at the focal line, not every letter whose section is in view (seen
 * on a phone: M, N and P lit together).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WaveRailAccentTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val alphabet = listOf("★", "A", "C", "M", "N", "P", "Y")

    @Test
    fun atRestOnlyTheFocusedLetterIsKunyit() {
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Box(Modifier.fillMaxSize().testTag("root")) {
                    WaveAlphabetScrollbar(
                        position = ScrollbarPosition.RIGHT,
                        alphabet = alphabet,
                        currentLetters = setOf("M", "N", "P"),
                        focusedLetter = "N",
                        hapticEnabled = false,
                        verticalAlignment = ScrollbarVerticalAlignment.BOTTOM,
                        onLetterSelected = {},
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val view = composeRule.activity.window.decorView
        val image = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
        composeRule.runOnUiThread { view.draw(android.graphics.Canvas(image)) }
        val kunyitLetters = alphabet.filter { letter ->
            val b = composeRule.onNodeWithContentDescription(if (letter == "★") "Favorit" else letter).fetchSemanticsNode().boundsInRoot
            (b.left.toInt() until b.right.toInt().coerceAtMost(image.width)).any { x ->
                (b.top.toInt() until b.bottom.toInt().coerceAtMost(image.height)).any { y ->
                    val rgb = image.getPixel(x, y)
                    abs(((rgb shr 16) and 0xFF) - 0xF2) < 20 && abs(((rgb shr 8) and 0xFF) - 0xB1) < 20 && abs((rgb and 0xFF) - 0x4C) < 20
                }
            }
        }
        assertEquals(listOf("N"), kunyitLetters)
    }
}
