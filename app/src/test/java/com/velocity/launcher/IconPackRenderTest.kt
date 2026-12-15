package com.velocity.launcher

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.InsetDrawable
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.data.AppKey
import com.velocity.launcher.data.IconOverride
import com.velocity.launcher.data.IconRenderer
import com.velocity.launcher.data.PreferencesManager
import com.velocity.launcher.ui.compose.components.iconDisplayName
import com.velocity.launcher.ui.compose.components.iconsMatching
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Icon packs: dressing apps a pack has no icon for, picking icons by hand, and keeping the picks. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class IconPackRenderTest {

    @Test
    fun `an app without a pack icon sits scaled on the back, cut by the mask, under the upon`() {
        val size = 100
        val dressed = IconRenderer.dress(
            icon = ColorDrawable(Color.BLUE),
            back = ColorDrawable(Color.RED),
            mask = null,
            upon = InsetDrawable(ColorDrawable(Color.GREEN), 0.45f),
            scale = 0.6f,
            sizePx = size
        )
        assertEquals(Color.RED, dressed.getPixel(5, 5))
        assertEquals(Color.BLUE, dressed.getPixel(30, 30))
        assertEquals(Color.GREEN, dressed.getPixel(50, 50))
    }

    @Test
    fun `the mask cuts the app's icon and leaves the back`() {
        val dressed = IconRenderer.dress(
            icon = ColorDrawable(Color.BLUE),
            back = ColorDrawable(Color.RED),
            mask = InsetDrawable(ColorDrawable(Color.BLACK), 0.3f),
            upon = null,
            scale = 1f,
            sizePx = 100
        )
        assertEquals(Color.RED, dressed.getPixel(50, 50))
        assertEquals(Color.BLUE, dressed.getPixel(10, 10))
    }

    @Test
    fun `the picker finds icons by every word of the search`() {
        val names = listOf("google_chrome", "google_calendar", "chromecast", "calendar")
        assertEquals(names, iconsMatching(names, "  "))
        assertEquals(listOf("google_chrome", "chromecast"), iconsMatching(names, "chrome"))
        assertEquals(listOf("google_calendar"), iconsMatching(names, "Google cal"))
        assertEquals("google chrome", iconDisplayName("google_chrome"))
    }

    @Test
    fun `picked icons survive a restart, whatever the app key holds`() {
        val prefs = MapPrefs()
        val key = AppKey("com.example|x", "com.example.Main=1", 10L).token
        PreferencesManager(PrefsContext(prefs)).iconOverrides = mapOf(key to IconOverride("app.lawnchair.lawnicons", "chrome"))
        assertEquals(mapOf(key to IconOverride("app.lawnchair.lawnicons", "chrome")), PreferencesManager(PrefsContext(prefs)).iconOverrides)
        assertNull(IconOverride.parse("pack|"))
        assertNull(IconOverride.parse("a|b|c"))
    }
}
