package com.velocity.launcher

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.ui.compose.components.LabeledAction
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The sheet's "Atur" icons had no labels, so their meaning (star, grid, crossed bell, crossed eye)
 * had to be guessed. Each now shows a short caption under its icon, while TalkBack still reads the
 * full action.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SheetActionLabelsTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun anActionShowsItsCaptionAndKeepsItsFullName() {
        var clicks = 0
        compose.setContent {
            Row(Modifier.fillMaxWidth()) { LabeledAction(icon = Icons.Outlined.StarOutline, caption = "Favorit", label = "Tambah ke favorit", onClick = { clicks++ }) }
        }
        compose.onNodeWithText("Favorit", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Tambah ke favorit").performClick()
        assertEquals(1, clicks)
    }
}
