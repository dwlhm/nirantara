package com.velocity.launcher.data

/**
 * What the empty search sheet offers. [ranked] apps were opened from search before, most used first,
 * and are shown as "Saran"; without any such history the sheet lists apps in label order and says
 * "Aplikasi", so it never calls an alphabetical list a suggestion.
 */
data class Suggestions(val ranked: Boolean, val apps: List<AppModel>) {
    companion object {
        const val LIMIT = 8

        fun of(apps: List<AppModel>, launchCounts: Map<String, Int>): Suggestions {
            val visible = apps.filter { !it.isHidden }
            val used = visible.filter { (launchCounts[it.packageName] ?: 0) > 0 }
                .sortedByDescending { launchCounts[it.packageName] ?: 0 }
            return if (used.isNotEmpty()) {
                Suggestions(ranked = true, apps = used.take(LIMIT))
            } else {
                Suggestions(ranked = false, apps = visible.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label }).take(LIMIT))
            }
        }
    }
}
