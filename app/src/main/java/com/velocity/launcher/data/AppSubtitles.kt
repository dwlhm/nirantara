package com.velocity.launcher.data

/**
 * The second line under an app in a list (search results, hidden apps), by [AppModel.id]: nothing
 * for an app its label already names; "Kerja" for a work app; the package name only where two
 * apps of one profile share a label and nothing else tells them apart.
 */
object AppSubtitles {
    fun of(apps: List<AppModel>): Map<String, String?> {
        val sameLabelAndProfile = apps.groupingBy { it.label.lowercase() to it.isWorkProfile }.eachCount()
        return apps.associate { app ->
            val ambiguous = (sameLabelAndProfile[app.label.lowercase() to app.isWorkProfile] ?: 0) > 1
            app.id to when {
                app.isWorkProfile && ambiguous -> "Kerja · ${app.packageName}"
                app.isWorkProfile -> "Kerja"
                ambiguous -> app.packageName
                else -> null
            }
        }
    }
}
