package com.velocity.launcher

import com.velocity.launcher.ui.compose.components.WidgetPickerSize
import com.velocity.launcher.ui.compose.components.pickerSizeOptions
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The S/M/L chips under a widget preview: with equal sizes all three showed as selected (seen with
 * "Chrome shortcuts", 4 x 2 for each). Equal sizes are one choice, and a single size is no choice.
 */
class WidgetPickerSizesTest {

    @Test
    fun threeEqualSizesOfferNoChoice() {
        val size = WidgetPickerSize(4, 2)
        assertEquals(emptyList<Pair<String, WidgetPickerSize>>(), pickerSizeOptions(size, size, size))
    }

    @Test
    fun equalSizesMergeKeepingTheSmallerLabel() {
        val s = WidgetPickerSize(2, 1)
        val m = WidgetPickerSize(4, 1)
        assertEquals(listOf("S" to s, "M" to m), pickerSizeOptions(s, m, m))
        assertEquals(listOf("S" to s, "L" to WidgetPickerSize(4, 2)), pickerSizeOptions(s, s, WidgetPickerSize(4, 2)))
    }

    @Test
    fun threeDifferentSizesStayThreeChips() {
        val s = WidgetPickerSize(1, 1); val m = WidgetPickerSize(2, 2); val l = WidgetPickerSize(4, 2)
        assertEquals(listOf("S" to s, "M" to m, "L" to l), pickerSizeOptions(s, m, l))
    }
}
