package com.velocity.launcher.screenshot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.velocity.launcher.data.Space
import com.velocity.launcher.data.Spaces
import com.velocity.launcher.ui.compose.components.SpacePill
import com.velocity.launcher.ui.compose.components.SpaceSwitcherPopupContent
import com.velocity.launcher.ui.theme.ArusTokens
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the space pill (with and without the foreign-notification dot) and the switcher sheet on
 * the JVM. Images land in app/build/outputs/roborazzi; record with `-Proborazzi.test.record=true`.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class SpaceViewsScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun pillWithoutDot() {
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Box(
                    modifier = Modifier
                        .background(ArusTokens.colors.ground)
                        .padding(24.dp)
                        .testTag(TAG),
                    contentAlignment = Alignment.Center
                ) {
                    SpacePill(
                        space = Spaces.biasa(),
                        foreignNotification = false,
                        onSwitchClick = {},
                        onSearchClick = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag(TAG).captureRoboImage("build/outputs/roborazzi/space_pill_no_dot.png")
    }

    @Test
    fun pillWithDot() {
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Box(
                    modifier = Modifier
                        .background(ArusTokens.colors.ground)
                        .padding(24.dp)
                        .testTag(TAG),
                    contentAlignment = Alignment.Center
                ) {
                    SpacePill(
                        space = Spaces.biasa(),
                        foreignNotification = true,
                        onSwitchClick = {},
                        onSearchClick = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag(TAG).captureRoboImage("build/outputs/roborazzi/space_pill_with_dot.png")
    }

    @Test
    fun switcherPopupThreeSpaces() {
        val biasa = Spaces.biasa()
        val kerja = Space(id = "kerja", name = "Kerja", iconKey = "work", showAlphaList = true)
        val fokus = Space(id = "fokus", name = "Fokus", iconKey = "center_focus_strong", showAlphaList = false)

        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Box(
                    modifier = Modifier
                        .background(ArusTokens.colors.ground)
                        .padding(24.dp)
                        .testTag(TAG),
                    contentAlignment = Alignment.Center
                ) {
                    SpaceSwitcherPopupContent(
                        spaces = listOf(biasa, kerja, fokus),
                        activeSpaceId = biasa.id,
                        onSelectSpace = {},
                        onNewSpace = {},
                        onSpaceSettings = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag(TAG).captureRoboImage("build/outputs/roborazzi/space_switcher_sheet.png")
    }

    private companion object {
        const val TAG = "space-views-shot"
    }
}
