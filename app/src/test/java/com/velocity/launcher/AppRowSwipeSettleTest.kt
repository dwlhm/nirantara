package com.velocity.launcher

import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.ui.compose.components.AppListItem
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * A row swiped past the threshold must spring back. The settle was cancelled by the next turn of
 * the gesture loop before it ran a frame, leaving the row stranded (seen on the emulator: offset
 * 283.5 after a right swipe on Calendar).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AppRowSwipeSettleTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun rowReturnsAfterASwipeThatOpensTheShortcuts() {
        var swipes = 0
        val app = AppModel(
            label = "Calendar",
            packageName = "com.example.calendar",
            className = "com.example.calendar.Main",
            userHandle = android.os.Process.myUserHandle()
        )
        compose.setContent {
            AppListItem(
                app = app,
                getIconBitmap = { null },
                onClick = {},
                onSwipeRight = { swipes++ },
                onSwipeLeftOrLongPress = {}
            )
        }
        val rest = compose.onNodeWithText("Calendar", useUnmergedTree = true).getBoundsInRoot().left

        compose.onNodeWithText("Calendar", useUnmergedTree = true).performTouchInput { swipeRight(startX = left + 10f, endX = right, durationMillis = 300) }
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()

        assertEquals("the swipe must reach the threshold", 1, swipes)
        assertEquals(rest, compose.onNodeWithText("Calendar", useUnmergedTree = true).getBoundsInRoot().left)
    }
}
