package com.velocity.launcher.ui

import android.content.Intent

/** Where an intent that starts or reaches [MainActivity] leaves the launcher. */
enum class LaunchDestination { HOME, UNCHANGED }

/**
 * The home button (CATEGORY_HOME) and the app's own icon (MAIN + CATEGORY_LAUNCHER, also what
 * Android Studio's Run sends) both land on the launcher home, whether or not Nirantara is the default
 * launcher. Settings stay one tap away through Nirantara's entry in the app list and in search.
 */
object LaunchIntentPolicy {

    fun destination(action: String?, hasHomeCategory: Boolean, hasLauncherCategory: Boolean): LaunchDestination =
        when {
            hasHomeCategory -> LaunchDestination.HOME
            action == Intent.ACTION_MAIN && hasLauncherCategory -> LaunchDestination.HOME
            else -> LaunchDestination.UNCHANGED
        }

    fun destination(intent: Intent): LaunchDestination = destination(
        action = intent.action,
        hasHomeCategory = intent.hasCategory(Intent.CATEGORY_HOME),
        hasLauncherCategory = intent.hasCategory(Intent.CATEGORY_LAUNCHER)
    )
}
