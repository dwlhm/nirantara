package com.velocity.launcher

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.ui.compose.components.SheetAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The sheets' "Atur" icons carry no caption (the user's call). Holding one names it in a tooltip,
 * TalkBack reads its full action, and six still fit a 360dp screen at 48dp each.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SheetActionTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `an action shows no caption, runs by its full name and names itself when held`() {
        var clicks = 0
        compose.setContent {
            Row(Modifier.fillMaxWidth()) { SheetAction(icon = Icons.Outlined.StarOutline, label = "Tambah ke favorit", onClick = { clicks++ }) }
        }
        assertTrue(compose.onAllNodesWithText("Tambah ke favorit").fetchSemanticsNodes().isEmpty())
        compose.onNodeWithContentDescription("Tambah ke favorit").performClick()
        assertEquals(1, clicks)
        compose.onNodeWithContentDescription("Tambah ke favorit").performTouchInput { longClick() }
        compose.onNodeWithText("Tambah ke favorit").assertIsDisplayed()
    }

    @Test
    fun `six actions on a 360dp screen keep 48dp targets`() {
        val labels = listOf("Favorit", "Widget", "Badge", "Sembunyi", "Info", "Copot")
        compose.setContent {
            // The sheet's content: 360dp less its 16dp sides and the row's 2dp insets.
            Row(Modifier.requiredWidth(360.dp).padding(horizontal = 18.dp)) {
                labels.forEach { SheetAction(icon = Icons.Outlined.StarOutline, label = it, onClick = {}) }
            }
        }
        val widths = labels.associateWith { label ->
            compose.onAllNodesWithContentDescription(label).fetchSemanticsNodes().map { node ->
                with(compose.density) { node.boundsInRoot.width.toDp().value }
            }
        }
        assertTrue("widths: $widths", widths.values.all { it.isNotEmpty() && it.all { w -> w >= 48f } })
    }
}
