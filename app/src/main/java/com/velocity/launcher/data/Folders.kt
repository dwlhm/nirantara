package com.velocity.launcher.data

import com.velocity.launcher.R
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * One launcher activity in one profile: what a folder holds, and what favourites, hidden apps,
 * muted badges and attached widgets are stored under ([token]), so the same app in a work profile
 * is a different app.
 */
data class AppKey(val packageName: String, val className: String, val userSerial: Long) {
    /** `package|class|serial`, both names URL-encoded, so the token never holds a separator of its own. */
    val token: String get() = "${enc(packageName)}|${enc(className)}|$userSerial"

    companion object {
        internal fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
        internal fun dec(value: String): String = URLDecoder.decode(value, "UTF-8")

        /** The key a [token] was made from, or null for anything else (a package name, a folder key). */
        fun parse(token: String): AppKey? {
            val parts = token.split("|")
            val serial = parts.getOrNull(2)?.toLongOrNull()
            if (parts.size != 3 || serial == null) return null
            return runCatching { AppKey(dec(parts[0]), dec(parts[1]), serial) }.getOrNull()
        }
    }
}

/** A folder in the app list: listed and favourited like an app, opened as a pop-up. */
data class Folder(val id: String, val name: String, val members: List<AppKey>)

/**
 * The user's folders and every change to them. Each operation returns a normalized list, so these
 * hold after any sequence of operations: an app is in at most one folder, no folder is empty, and
 * folder ids are unique. Apps that are not installed (uninstalled, or in a paused profile) stay
 * stored and are left out by [resolve], so a profile coming back finds its folders intact.
 */
object Folders {

    /** Used for a blank name; the caller passes the localized default (R.string.folder_default_name). */
    private const val FAVORITE_PREFIX = "folder:"

    /** The entry a favourite folder has in the favourites set, beside package names. */
    fun favoriteKey(id: String): String = FAVORITE_PREFIX + id

    /** A new folder [id] holding [first], taken out of any folder it was in. */
    fun create(folders: List<Folder>, id: String, name: String, first: AppKey, fallbackName: String): List<Folder> {
        if (folders.any { it.id == id }) return folders
        val folderName = name.trim().ifEmpty { fallbackName }
        return normalize(folders.map { it.copy(members = it.members - first) } + Folder(id, folderName, listOf(first)))
    }

    /** Moves [key] into folder [id], at its end; a missing folder changes nothing. */
    fun add(folders: List<Folder>, id: String, key: AppKey): List<Folder> {
        if (folders.none { it.id == id }) return folders
        return normalize(folders.map { folder ->
            when {
                folder.id != id -> folder.copy(members = folder.members - key)
                key in folder.members -> folder
                else -> folder.copy(members = folder.members + key)
            }
        })
    }

    /** Takes [key] out of whatever folder holds it; a folder left empty is removed. */
    fun remove(folders: List<Folder>, key: AppKey): List<Folder> =
        normalize(folders.map { it.copy(members = it.members - key) })

    /** Renames folder [id]; a blank name keeps the current one. */
    fun rename(folders: List<Folder>, id: String, name: String): List<Folder> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return folders
        return folders.map { if (it.id == id) it.copy(name = trimmed) else it }
    }

    /** Removes folder [id]; its apps go back to the list. */
    fun delete(folders: List<Folder>, id: String): List<Folder> = folders.filterNot { it.id == id }

    /** Moves [app] inside folder [id] by [delta] (-1 up, +1 down), clamped to bounds. */
    fun reorderApp(folders: List<Folder>, id: String, app: AppKey, delta: Int): List<Folder> =
        folders.map { folder ->
            if (folder.id != id) return@map folder
            val index = folder.members.indexOf(app)
            if (index == -1) return@map folder
            val target = (index + delta).coerceIn(0, folder.members.lastIndex)
            if (target == index) return@map folder
            val next = folder.members.toMutableList()
            next.add(target, next.removeAt(index))
            folder.copy(members = next)
        }

    /**
     * The folders to show and their apps, in folder order, from the apps that are available now:
     * members missing from [available] are skipped and a folder with none left is not shown.
     */
    fun <T> resolve(folders: List<Folder>, available: Map<AppKey, T>): List<Pair<Folder, List<T>>> =
        folders.mapNotNull { folder ->
            val apps = folder.members.mapNotNull { available[it] }
            if (apps.isEmpty()) null else folder to apps
        }

    /** First folder wins an id and an app; empty folders go. */
    private fun normalize(folders: List<Folder>): List<Folder> {
        val seenIds = HashSet<String>()
        val seenApps = HashSet<AppKey>()
        return folders.mapNotNull { folder ->
            if (!seenIds.add(folder.id)) return@mapNotNull null
            val members = folder.members.filter { seenApps.add(it) }
            if (members.isEmpty()) null else folder.copy(members = members)
        }
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
    private fun dec(value: String): String = URLDecoder.decode(value, "UTF-8")

    /**
     * `id;name;member:member` per folder, folders comma separated, each member
     * `package|class|serial`. Every text field is URL-encoded, which escapes all four separators.
     */
    fun encode(folders: List<Folder>): String = folders.joinToString(",") { folder ->
        val members = folder.members.joinToString(":") { it.token }
        "${enc(folder.id)};${enc(folder.name)};$members"
    }

    fun decode(raw: String?): List<Folder> {
        if (raw.isNullOrEmpty()) return emptyList()
        val folders = raw.split(",").mapNotNull { entry ->
            val fields = entry.split(";")
            if (fields.size != 3) return@mapNotNull null
            runCatching {
                val members = fields[2].split(":").filter { it.isNotEmpty() }.mapNotNull(AppKey::parse)
                Folder(dec(fields[0]), dec(fields[1]), members)
            }.getOrNull()
        }
        return normalize(folders)
    }
}
