package com.velocity.launcher

import android.content.ComponentName
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.ui.MainActivity
import com.velocity.launcher.ui.PinItemActivity
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The system starts the pin confirmation with NEW_TASK | CLEAR_TASK. Sharing the home screen's
 * task affinity, it cleared MainActivity's task: seen on an emulator (API 36) as
 * `wm_destroy_activity MainActivity finish-imm:clear-task-all` on every pin request, leaving no
 * home screen behind the sheet once it closed.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class PinItemTaskAffinityTest {

    @Test
    fun pinSheetNeverJoinsTheHomeScreensTask() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val pm = context.packageManager
        val home = pm.getActivityInfo(ComponentName(context, MainActivity::class.java), 0).taskAffinity
        val pin = pm.getActivityInfo(ComponentName(context, PinItemActivity::class.java), 0).taskAffinity

        assertNotEquals(home, pin)
    }
}
