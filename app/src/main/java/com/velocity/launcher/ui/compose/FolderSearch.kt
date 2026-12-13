package com.velocity.launcher.ui.compose

import com.velocity.launcher.data.AppModel

private val WORD_SEPARATOR = Regex("[^\\p{L}\\p{N}]+")

/**
 * Search results with folders in them: when [query] starts the name of a folder, or one of its
 * words, that folder's apps follow the apps that matched directly, each app once.
 */
internal fun withFolderMatches(results: List<AppModel>, folders: List<FolderModel>, query: String): List<AppModel> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return results
    val seen = results.mapTo(HashSet()) { it.id }
    val fromFolders = folders
        .filter { folder -> folder.name.lowercase().split(WORD_SEPARATOR).any { it.startsWith(q) } || folder.name.lowercase().startsWith(q) }
        .flatMap { it.apps }
        .filter { seen.add(it.id) }
    return results + fromFolders
}
