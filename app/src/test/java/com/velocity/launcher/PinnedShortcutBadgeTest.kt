package com.velocity.launcher

import android.content.pm.ShortcutInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.ui.compose.components.PinnedShortcutRow
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * A pinned shortcut sits among favourite apps; its row carries its app's icon as a small badge on the
 * shortcut icon, and TalkBack names the app, so "New tab" reads as Chrome's shortcut, not an app.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class PinnedShortcutBadgeTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theRowShowsAndNamesItsApp() {
        val shortcut = ShortcutInfo.Builder(ApplicationProvider.getApplicationContext(), "new_tab").setShortLabel("New tab").build()
        val chrome = AppModel(label = "Chrome", packageName = "com.android.chrome", className = "Main", userHandle = android.os.Process.myUserHandle())
        compose.setContent {
            PinnedShortcutRow(
                shortcut = shortcut,
                app = chrome,
                getShortcutIconBitmap = { null },
                getIconBitmap = { null },
                onClick = {},
                onLongClick = {}
            )
        }
        val icon = compose.onNodeWithTag("shortcut-icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val badge = compose.onNodeWithTag("shortcut-app-badge", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("badge $badge in the icon's bottom right $icon", badge.center.x > icon.center.x && badge.center.y > icon.center.y)
        val description = compose.onNodeWithText("New tab").fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        assertTrue("read: $description", description.any { "Chrome" in it })
    }
}
