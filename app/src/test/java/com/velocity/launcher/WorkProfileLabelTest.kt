package com.velocity.launcher

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.ui.compose.components.spokenLabel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** A screen reader tells the work copy of an app from the personal one, which has the same label. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class WorkProfileLabelTest {

    @get:Rule
    val compose = createComposeRule()

    private fun app(work: Boolean) = AppModel(
        label = "Chrome", packageName = "com.android.chrome", className = "Main",
        userHandle = android.os.Process.myUserHandle(), isWorkProfile = work
    )

    @Test
    fun theWorkAppIsNamedAsSuch() {
        compose.setContent { Text(app(work = true).spokenLabel() + " / " + app(work = false).spokenLabel()) }
        compose.onNodeWithText("Chrome (kerja) / Chrome").assertIsDisplayed()
    }
}
