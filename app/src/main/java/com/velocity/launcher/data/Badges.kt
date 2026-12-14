package com.velocity.launcher.data

/**
 * Which apps show the notification dot: those with an active notification, minus those whose
 * badge the user turned off in the app sheet (docs/design ActionSheet, "Matikan badge").
 */
object Badges {
    /** [mutedApps] holds AppKey tokens: muting one app leaves its other profile's copy alone. */
    fun shows(app: AppModel, packagesWithNotifications: Set<String>, mutedApps: Set<String>): Boolean =
        app.packageName in packagesWithNotifications && app.appKey !in mutedApps
}
