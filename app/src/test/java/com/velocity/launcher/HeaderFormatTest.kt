package com.velocity.launcher

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.data.BatteryState
import com.velocity.launcher.ui.compose.components.clockText
import com.velocity.launcher.ui.compose.components.dateText
import com.velocity.launcher.ui.compose.components.showsBattery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * The home header follows the system (seen on a phone: "18:59" under a 12-hour status bar and
 * "Monday, December 14" in an Indonesian UI) and shows the battery only when it matters
 * (docs/design HomeHeader: charging or at most 15%).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class HeaderFormatTest {

    private val evening: Long = Calendar.getInstance(TimeZone.getDefault()).apply {
        set(2026, Calendar.DECEMBER, 14, 18, 59, 0)
    }.timeInMillis

    @Test
    fun theClockFollowsTheSystems24HourSetting() {
        assertEquals("18:59", clockText(evening, is24Hour = true))
        assertEquals("6:59", clockText(evening, is24Hour = false))
    }

    @Test
    fun theDateIsInTheDevicesLanguage() {
        assertEquals("Senin, 14 Desember", dateText(evening, Locale("id", "ID")))
        assertEquals("Monday, December 14", dateText(evening, Locale.US))
    }

    @Test
    fun theBatteryShowsOnlyWhenChargingOrLow() {
        assertFalse(showsBattery(BatteryState(level = 100)))
        assertFalse(showsBattery(BatteryState(level = 16)))
        assertTrue(showsBattery(BatteryState(level = 15)))
        assertTrue(showsBattery(BatteryState(level = 80, isCharging = true)))
        assertTrue(showsBattery(BatteryState(level = 100, isPlugged = true)))
    }
}
