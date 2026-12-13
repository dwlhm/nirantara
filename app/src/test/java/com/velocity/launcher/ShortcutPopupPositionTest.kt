package com.velocity.launcher

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import com.velocity.launcher.ui.compose.components.shortcutPopupPosition
import org.junit.Assert.assertEquals
import org.junit.Test

class ShortcutPopupPositionTest {

    private val window = IntSize(1080, 2400)
    private val popup = IntSize(700, 600)

    @Test
    fun opensBelowTheRowPastItsIcon() {
        val row = IntRect(48, 500, 1032, 650)
        assertEquals(IntOffset(48 + 190, 650 + 10), shortcutPopupPosition(row, window, popup, insetX = 190, gap = 10))
    }

    @Test
    fun opensAboveWhenThereIsNoRoomBelow() {
        val row = IntRect(48, 2000, 1032, 2150)
        assertEquals(IntOffset(238, 2000 - 10 - 600), shortcutPopupPosition(row, window, popup, insetX = 190, gap = 10))
    }

    @Test
    fun staysInsideTheWindowHorizontally() {
        val row = IntRect(600, 500, 1032, 650)
        assertEquals(1080 - 700, shortcutPopupPosition(row, window, popup, insetX = 190, gap = 10).x)
    }
}
