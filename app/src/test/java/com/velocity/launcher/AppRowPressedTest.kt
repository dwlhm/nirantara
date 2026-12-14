package com.velocity.launcher

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.ui.compose.components.AppListItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * docs/design ShortcutPopup: the source row stays in its pressed state (surface-raised fill) while
 * its shortcut popup is open, so the popup reads as belonging to that row.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppRowPressedTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val ground = Color(0xFF0B0F10)
    private val surfaceRaised = Color(0xFF1C2427)

    private fun pixelBesideLabel(pressed: Boolean): Int {
        compose.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = ground)) {
                Box(Modifier.fillMaxSize().background(ground)) {
                    AppListItem(
                        app = AppModel(label = "Calendar", packageName = "p", className = "c", userHandle = android.os.Process.myUserHandle()),
                        getIconBitmap = { null },
                        onClick = {}, onSwipeRight = {}, onSwipeLeftOrLongPress = {},
                        pressed = pressed
                    )
                }
            }
        }
        compose.waitForIdle()
        val label = compose.onNodeWithText("Calendar", useUnmergedTree = true).fetchSemanticsNode().boundsInWindow
        val view = compose.activity.window.decorView
        val image = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(android.graphics.Canvas(image)) }
        // Right of the label text, inside the row: background, not text.
        return image.getPixel((label.right + 40f).toInt().coerceAtMost(view.width - 80), label.center.y.toInt())
    }

    @Test
    fun aPressedRowIsFilledSurfaceRaised() {
        assertEquals(surfaceRaised.toArgb(), pixelBesideLabel(pressed = true))
    }

    @Test
    fun aRowAtRestHasNoFill() {
        assertNotEquals(surfaceRaised.toArgb(), pixelBesideLabel(pressed = false))
    }
}
