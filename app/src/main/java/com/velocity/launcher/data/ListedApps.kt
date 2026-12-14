package com.velocity.launcher.data

/**
 * The visible apps the home list is built from: the A-Z sections, favourites, folders and so the
 * rail letters. Nirantara's own entry is left out there, since the launcher is already open; search
 * still lists it, because it is how the settings keywords ("pengaturan", "wallpaper", ...) open
 * settings.
 */
fun listedApps(visibleApps: List<AppModel>, ownPackage: String): List<AppModel> =
    visibleApps.filter { it.packageName != ownPackage }
