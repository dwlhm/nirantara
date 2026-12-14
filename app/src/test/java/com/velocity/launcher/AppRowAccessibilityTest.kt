package com.velocity.launcher

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.ui.compose.components.AppListItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * An app row works without touch gestures (docs/design AppRow, "Status dan aksesibilitas"):
 * TalkBack can open it, open its options and its shortcuts, and a keyboard or D-pad can focus it
 * and open it with Enter.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AppRowAccessibilityTest {

    @get:Rule
    val compose = createComposeRule()

    private var clicks = 0
    private var options = 0
    private var shortcuts = 0

    private fun show(work: Boolean = false, notified: Boolean = false): SemanticsNodeInteraction {
        val app = AppModel(
            label = "Calendar",
            packageName = "com.example.calendar",
            className = "com.example.calendar.Main",
            userHandle = android.os.Process.myUserHandle(),
            isWorkProfile = work
        )
        compose.setContent {
            AppListItem(
                app = app,
                getIconBitmap = { null },
                onClick = { clicks++ },
                onSwipeRight = { shortcuts++ },
                onSwipeLeftOrLongPress = { options++ },
                hasNotification = notified
            )
        }
        return compose.onNodeWithText("Calendar")
    }

    @Test
    fun talkBackCanOpenTheAppItsOptionsAndItsShortcuts() {
        val row = show()
        row.assertHasClickAction()
        row.performSemanticsAction(SemanticsActions.OnClick)
        row.performSemanticsAction(SemanticsActions.OnLongClick)
        val shortcut = row.fetchSemanticsNode().config[SemanticsActions.CustomActions].single { it.label == "Shortcut" }
        compose.runOnIdle { shortcut.action() }

        assertEquals(listOf(1, 1, 1), listOf(clicks, options, shortcuts))
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun aKeyboardOrDpadOpensTheFocusedRow() {
        val row = show()
        row.requestFocus()
        row.performKeyInput { pressKey(Key.Enter) }
        row.performKeyInput { pressKey(Key.DirectionCenter) }

        assertEquals(2, clicks)
    }

    @Test
    fun theWorkRowIsReadAsTheWorkApp() {
        val row = show(work = true)
        val description = row.fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        assertTrue("read: $description", "Calendar (kerja)" in description)
    }
    @Test
    fun theDotSitsOnTheIconsTopRightAndTheIconIs40dp() {
        show(notified = true)
        val density = compose.density.density
        val icon = compose.onNodeWithTag("app-icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val dot = compose.onNodeWithTag("notification-dot", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(40f, icon.width / density, 0.5f)
        assertTrue("dot $dot on icon $icon", dot.right <= icon.right + 0.5f && dot.top >= icon.top - 0.5f)
        assertTrue("dot $dot not in the icon's top right", dot.center.x > icon.center.x && dot.center.y < icon.center.y)
    }
}
