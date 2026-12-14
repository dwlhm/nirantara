package com.velocity.launcher

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.ui.compose.components.EditableSheetTitle
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The sheet title rename (docs/design ActionSheet): a typed name is kept however the edit ends -
 * Done, or the sheet closing with the field still open - and an unchanged name is never saved.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class EditableSheetTitleTest {

    @get:Rule
    val rule = createComposeRule()

    private val renames = mutableListOf<String>()
    private var shown by mutableStateOf(true)

    private fun showTitle() {
        rule.setContent {
            if (shown) {
                EditableSheetTitle(
                    text = "Clock",
                    editKey = "clock",
                    fieldDescription = "Nama aplikasi",
                    onRename = { renames += it },
                    startEditing = true
                )
            }
        }
    }

    @Test
    fun closingTheSheetWhileEditingKeepsTheTypedName() {
        showTitle()
        rule.onNodeWithContentDescription("Nama aplikasi").performTextReplacement("Jam")

        rule.runOnIdle { shown = false }
        rule.waitForIdle()

        assertEquals(listOf("Jam"), renames)
    }

    @Test
    fun doneSavesOnceEvenWhenTheSheetClosesAfterwards() {
        showTitle()
        rule.onNodeWithContentDescription("Nama aplikasi").performTextReplacement("Jam")
        rule.onNodeWithContentDescription("Nama aplikasi").performImeAction()

        rule.runOnIdle { shown = false }
        rule.waitForIdle()

        assertEquals(listOf("Jam"), renames)
    }

    @Test
    fun anUnchangedNameIsNotSaved() {
        showTitle()
        rule.waitForIdle()

        rule.runOnIdle { shown = false }
        rule.waitForIdle()

        assertEquals(emptyList<String>(), renames)
    }
}
