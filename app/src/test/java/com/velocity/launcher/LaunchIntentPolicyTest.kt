package com.velocity.launcher

import android.content.Intent
import com.velocity.launcher.ui.LaunchDestination
import com.velocity.launcher.ui.LaunchIntentPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class LaunchIntentPolicyTest {

    @Test
    fun launcherIconOpensHomeNotSettings() {
        // Android Studio's Run, another launcher's icon and `monkey` all send MAIN + LAUNCHER.
        assertEquals(
            LaunchDestination.HOME,
            LaunchIntentPolicy.destination(Intent.ACTION_MAIN, hasHomeCategory = false, hasLauncherCategory = true)
        )
    }

    @Test
    fun homeButtonOpensHome() {
        assertEquals(
            LaunchDestination.HOME,
            LaunchIntentPolicy.destination(Intent.ACTION_MAIN, hasHomeCategory = true, hasLauncherCategory = true)
        )
        assertEquals(
            LaunchDestination.HOME,
            LaunchIntentPolicy.destination(Intent.ACTION_MAIN, hasHomeCategory = true, hasLauncherCategory = false)
        )
    }

    @Test
    fun otherIntentsLeaveTheScreenAsItIs() {
        assertEquals(
            LaunchDestination.UNCHANGED,
            LaunchIntentPolicy.destination(Intent.ACTION_VIEW, hasHomeCategory = false, hasLauncherCategory = false)
        )
        assertEquals(
            LaunchDestination.UNCHANGED,
            LaunchIntentPolicy.destination(null, hasHomeCategory = false, hasLauncherCategory = false)
        )
    }
}
