package com.velocity.launcher.data

/** A folder as one space shows it: its apps there (never empty) and whether it is a favourite. */
data class ShownFolder(val folder: Folder, val apps: List<AppModel>, val isFavorite: Boolean)

/**
 * What one space lists (the Spaces spec, "Aturan perilaku"), from apps whose isFavorite and
 * isHidden already carry that space's states.
 */
data class SpaceListing(
    val favorites: List<AppModel>,
    /** Plain apps outside folders, for the A–Z sections; empty when the space hides its A–Z list. */
    val alphabetApps: List<AppModel>,
    /** Folders shown, in folder order. */
    val folders: List<ShownFolder>,
    /** Folders hidden in this space, for the hidden items page. */
    val hiddenFolders: List<ShownFolder>,
    /** What search and its suggestions look through. */
    val searchApps: List<AppModel>
) {
    /** Distinct [AppModel.id]s shown by this space: favourites, A–Z apps and apps in shown folders. */
    fun shownAppIds(): Set<String> = HashSet<String>().apply {
        favorites.mapTo(this) { it.id }
        alphabetApps.mapTo(this) { it.id }
        folders.forEach { f -> f.apps.mapTo(this) { it.id } }
    }

    companion object {
        /**
         * [homeApps] are the visible apps the list is built from ([listedApps]), [appsByKey] the same
         * apps by key; [visibleApps] also holds entries search lists but the home list does not
         * (Nirantara itself); [allApps] is every installed app, hidden ones too.
         */
        fun of(
            space: Space,
            states: Map<String, ItemState>,
            homeApps: List<AppModel>,
            appsByKey: Map<AppKey, AppModel>,
            folders: List<Folder>,
            visibleApps: List<AppModel>,
            allApps: List<AppModel>
        ): SpaceListing {
            val resolved = Folders.resolve(folders, appsByKey)
            // An app in a folder is reached through it, never listed A–Z by itself, whether or
            // not its folder shows here.
            val inFolders = resolved.flatMapTo(HashSet()) { (_, apps) -> apps.map { it.id } }
            val shownFolders = resolved.mapNotNull { (folder, apps) ->
                val state = states[Folders.favoriteKey(folder.id)]
                if (Spaces.folderOpen(space, state)) ShownFolder(folder, apps, state == ItemState.FAVORITE) else null
            }
            val hiddenFolders = resolved.filter { (folder, _) -> states[Folders.favoriteKey(folder.id)] == ItemState.HIDDEN }
                .map { (folder, apps) -> ShownFolder(folder, apps, isFavorite = false) }
            val favorites = homeApps.filter { it.isFavorite }
            val alphabetApps = if (space.showAlphaList) homeApps.filter { !it.isFavorite && it.id !in inFolders } else emptyList()

            val searchApps = if (space.crossSpaceSearch) {
                allApps
            } else {
                val shown = HashSet<String>()
                favorites.mapTo(shown) { it.id }
                alphabetApps.mapTo(shown) { it.id }
                shownFolders.forEach { f -> f.apps.mapTo(shown) { it.id } }
                val homeIds = homeApps.mapTo(HashSet()) { it.id }
                visibleApps.filter { it.id in shown || it.id !in homeIds }
            }
            return SpaceListing(favorites, alphabetApps, shownFolders, hiddenFolders, searchApps)
        }

    }
}
