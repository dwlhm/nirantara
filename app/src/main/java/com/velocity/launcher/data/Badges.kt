package com.velocity.launcher.data

/**
 * Which apps show the notification dot: those with an active notification, minus those whose
 * badge the user turned off in the app sheet (docs/design ActionSheet, "Matikan badge").
 */
object Badges {
    /**
     * One app's notifications in one profile, as the listener publishes them. [userId] is the
     * UserHandle's hashCode, which is its user id (getIdentifier is not public API); AppModel.id uses it too.
     */
    fun key(packageName: String, userId: Int): String = "$packageName#$userId"

    /**
     * [notifiedApps] holds [key]s, so a work notification marks only the work app; [mutedApps] holds
     * AppKey tokens, so muting one app leaves its other profile's copy alone.
     */
    fun shows(app: AppModel, notifiedApps: Set<String>, mutedApps: Set<String>): Boolean =
        key(app.packageName, app.userHandle.hashCode()) in notifiedApps && app.appKey !in mutedApps
}
