package com.velocity.launcher

import com.velocity.launcher.ui.compose.headerTopWidgetId
import org.junit.Assert.assertEquals
import org.junit.Test

/** Seen on the emulator: Biasa's clock widget showed in a space with no widgets of its own. */
class HeaderTopWidgetTest {

    @Test
    fun `a space without top widgets shows none, whatever Biasa stored before lists`() {
        assertEquals(-1, headerTopWidgetId(emptyList()))
    }

    @Test
    fun `a space with top widgets falls back to its own first one`() {
        assertEquals(9, headerTopWidgetId(listOf(9, 4)))
    }
}
