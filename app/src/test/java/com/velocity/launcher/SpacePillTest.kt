package com.velocity.launcher

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.data.Space
import com.velocity.launcher.data.Spaces
import com.velocity.launcher.ui.compose.components.SpacePill
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SpacePillTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun pillExposesDescriptionsHandlesClicksAndHidesDotWhenFalse() {
        var switched = 0
        var searched = 0
        compose.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                SpacePill(
                    space = Spaces.biasa(),
                    foreignNotification = false,
                    onSwitchClick = { switched++ },
                    onSearchClick = { searched++ }
                )
            }
        }
        compose.onNodeWithContentDescription("Ganti space, sekarang Biasa")
            .assertIsDisplayed()
            .performClick()
        compose.onNodeWithContentDescription("Cari")
            .assertIsDisplayed()
            .performClick()
        compose.onNodeWithTag("foreign-notification-dot", useUnmergedTree = true)
            .assertDoesNotExist()
        assertEquals(1, switched)
        assertEquals(1, searched)
    }

    @Test
    fun pillShowsDotAndNamedSpaceDescriptionWhenForeignNotificationIsTrue() {
        val work = Space(id = "work", name = "Kerja", iconKey = "work", foreignBadges = true)
        compose.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                SpacePill(
                    space = work,
                    foreignNotification = true,
                    onSwitchClick = {},
                    onSearchClick = {}
                )
            }
        }
        compose.onNodeWithContentDescription("Ganti space, sekarang Kerja")
            .assertIsDisplayed()
        compose.onNodeWithContentDescription("Cari")
            .assertIsDisplayed()
        compose.onNodeWithTag("foreign-notification-dot", useUnmergedTree = true)
            .assertIsDisplayed()
    }
}
