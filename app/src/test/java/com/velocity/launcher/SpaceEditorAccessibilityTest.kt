package com.velocity.launcher

import android.os.Process
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.data.ItemState
import com.velocity.launcher.ui.compose.components.SpaceAppEditorRow
import com.velocity.launcher.ui.compose.components.SpaceIconPickerSheet
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Found on the emulator: the icon sheet read raw keys ("center_focus_strong") and the editor's star
 * and eye read the same label whatever the app's state.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SpaceEditorAccessibilityTest {

    @get:Rule
    val compose = createComposeRule()

    private fun toggle(state: ToggleableState) = SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, state)

    @Test
    fun `each icon is read by its name and the picked one is selected`() {
        compose.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                SpaceIconPickerSheet(selectedKey = "work", onSave = {}, onDismissRequest = {})
            }
        }
        compose.onNodeWithContentDescription("Kerja").assertIsSelected()
        compose.onNodeWithContentDescription("Fokus").assertIsNotSelected()
        assertTrue(compose.onAllNodesWithContentDescription("center_focus_strong").fetchSemanticsNodes().isEmpty())
    }

    private fun row(state: ItemState?, showAlphaList: Boolean = true) {
        val app = AppModel(label = "Chrome", packageName = "com.android.chrome", className = "Main", userHandle = Process.myUserHandle())
        compose.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                SpaceAppEditorRow(app, state, showAlphaList, getIconBitmap = { null }, onToggleFavorite = {}, onToggleHidden = {})
            }
        }
    }

    @Test
    fun `a favourite reads as a favourite that is listed`() {
        row(ItemState.FAVORITE)
        compose.onNodeWithContentDescription("Favorit, Chrome").assert(toggle(ToggleableState.On)).assertIsEnabled()
        compose.onNodeWithContentDescription("Tampil di daftar, Chrome").assert(toggle(ToggleableState.On))
    }

    @Test
    fun `a hidden app reads as not listed, and its star as unavailable`() {
        row(ItemState.HIDDEN)
        compose.onNodeWithContentDescription("Favorit, Chrome").assert(toggle(ToggleableState.Off)).assertIsNotEnabled()
        compose.onNodeWithContentDescription("Tampil di daftar, Chrome").assert(toggle(ToggleableState.Off))
    }

    @Test
    fun `without the A-Z list the eye is unavailable`() {
        row(null, showAlphaList = false)
        compose.onNodeWithContentDescription("Tampil di daftar, Chrome").assertIsNotEnabled()
    }
}
