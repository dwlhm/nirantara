package com.velocity.launcher.data

/**
 * Which apps show the notification dot: those with an active notification, minus those whose
 * badge the user turned off in the app sheet (docs/design ActionSheet, "Matikan badge").
 */
object Badges {
    fun visible(packagesWithNotifications: Set<String>, mutedPackages: Set<String>): Set<String> =
        packagesWithNotifications - mutedPackages
}
