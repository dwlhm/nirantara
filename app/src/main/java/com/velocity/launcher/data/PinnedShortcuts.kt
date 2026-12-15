package com.velocity.launcher.data

import java.net.URLDecoder
import java.net.URLEncoder

/** One shortcut pinned to the favourites: its app, its id within that app, and the profile's serial. */
data class ShortcutRef(val packageName: String, val shortcutId: String, val userSerial: Long)

/**
 * Shortcuts pinned to the favourites (docs/design ActionSheet and ShortcutPopup: "Sematkan ke
 * favorit"). The launcher keeps the order; LauncherApps.pinShortcuts keeps each shortcut alive
 * after its app stops publishing it. [syncCalls] says which pinShortcuts calls bring the system in
 * line with a new list, so the two never disagree.
 */
object PinnedShortcuts {

    private const val FIELD_SEPARATOR = "/"
    private const val ENTRY_SEPARATOR = ","

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
    private fun dec(value: String): String = URLDecoder.decode(value, "UTF-8")

    /** `package/id/serial` per entry, comma separated; package and id are URL-encoded. */
    fun encode(refs: List<ShortcutRef>): String =
        refs.joinToString(ENTRY_SEPARATOR) { "${enc(it.packageName)}$FIELD_SEPARATOR${enc(it.shortcutId)}$FIELD_SEPARATOR${it.userSerial}" }

    fun decode(raw: String?): List<ShortcutRef> {
        if (raw.isNullOrEmpty()) return emptyList()
        return raw.split(ENTRY_SEPARATOR).mapNotNull { entry ->
            val parts = entry.split(FIELD_SEPARATOR)
            if (parts.size != 3) return@mapNotNull null
            val serial = parts[2].toLongOrNull() ?: return@mapNotNull null
            runCatching { ShortcutRef(dec(parts[0]), dec(parts[1]), serial) }.getOrNull()
        }.distinct()
    }

    /** Pins [ref] at the end, or unpins it when it is already there. */
    fun toggle(refs: List<ShortcutRef>, ref: ShortcutRef): List<ShortcutRef> =
        if (ref in refs) refs - ref else refs + ref

    /**
     * Pins [ref] at the end, keeping the list as it is when [ref] is already there. For pins that
     * another app asked for, where a second request for the same shortcut must not unpin it.
     */
    fun add(refs: List<ShortcutRef>, ref: ShortcutRef): List<ShortcutRef> =
        if (ref in refs) refs else refs + ref

    /**
     * One call per (package, profile) whose pinned ids differ between [before] and [after], with
     * the full set of ids that should stay pinned (pinShortcuts replaces the set; an empty list
     * unpins everything of that package).
     */
    fun syncCalls(before: List<ShortcutRef>, after: List<ShortcutRef>): Map<Pair<String, Long>, List<String>> {
        fun group(refs: List<ShortcutRef>) = refs.groupBy({ it.packageName to it.userSerial }, { it.shortcutId })
        val old = group(before)
        val new = group(after)
        return (old.keys + new.keys)
            .filter { (old[it] ?: emptyList()).toSet() != (new[it] ?: emptyList()).toSet() }
            .associateWith { new[it] ?: emptyList() }
    }

    /** [items] with the pinned ones first, each group in its original order. */
    fun <T> pinnedFirst(items: List<T>, isPinned: (T) -> Boolean): List<T> {
        val (pinned, rest) = items.partition(isPinned)
        return pinned + rest
    }
}
