package com.velocity.launcher

import com.velocity.launcher.data.BackgroundType
import com.velocity.launcher.data.ColorTone
import com.velocity.launcher.data.PreferencesManager
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Installs from before background type and colour tone kept their theme under "theme_mode". The
 * app no longer writes that key, but still reads it when the newer keys are absent.
 */
class LegacyThemePrefsTest {

    private fun prefsWith(vararg entries: Pair<String, String>): PreferencesManager {
        val prefs = MapPrefs().apply { entries.forEach { (k, v) -> data[k] = v } }
        return PreferencesManager(PrefsContext(prefs))
    }

    @Test
    fun anOldThemeModeStillGivesItsBackgroundAndTone() {
        assertEquals(BackgroundType.SOLID, prefsWith("theme_mode" to "SOLID_COLOR").backgroundType)
        assertEquals(BackgroundType.WALLPAPER, prefsWith("theme_mode" to "LIGHT").backgroundType)
        assertEquals(ColorTone.LIGHT, prefsWith("theme_mode" to "LIGHT").colorTone)
        assertEquals(ColorTone.DARK, prefsWith("theme_mode" to "DARK").colorTone)
        assertEquals(ColorTone.ADAPTIVE, prefsWith().colorTone)
    }

    @Test
    fun theNewerKeysWin() {
        val pm = prefsWith("theme_mode" to "DARK", "color_tone" to "SYSTEM", "background_type" to "SOLID")
        assertEquals(ColorTone.SYSTEM, pm.colorTone)
        assertEquals(BackgroundType.SOLID, pm.backgroundType)
    }

    @Test
    fun settingTheToneNoLongerWritesTheOldKey() {
        val prefs = MapPrefs()
        PreferencesManager(PrefsContext(prefs)).colorTone = ColorTone.LIGHT
        assertEquals(null, prefs.data["theme_mode"])
    }
}
