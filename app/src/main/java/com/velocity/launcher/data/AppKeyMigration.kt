package com.velocity.launcher.data

/**
 * Moves app prefs that were stored under a bare package name onto [AppKey.token]s. Before, one
 * entry covered the package in every profile and every launcher activity; it now means what it
 * meant for the personal profile, so nothing changes there, and work apps start clear.
 *
 * Run on every app load, idempotent: tokens and folder keys never change, and a package that is
 * not installed now keeps its bare entry until it is, so a reinstalled app still finds it.
 */
object AppKeyMigration {

    /** A bare package name, as stored before app keys: not a token, not a folder key. */
    fun isBarePackage(entry: String): Boolean = '|' !in entry && ':' !in entry

    /** [entries] with each bare package installed in [personal] replaced by its activities' tokens. */
    fun expand(entries: Set<String>, personal: Map<String, List<AppKey>>): Set<String> {
        if (entries.none(::isBarePackage)) return entries
        return entries.flatMapTo(LinkedHashSet()) { entry ->
            val keys = if (isBarePackage(entry)) personal[entry] else null
            keys?.map { it.token } ?: listOf(entry)
        }
    }

    /**
     * Widgets attached to a bare package move to one activity of it - the first by class name, as a
     * widget is shown in one row only - and join any widgets that activity already has.
     */
    fun moveWidgets(widgets: Map<String, List<Int>>, personal: Map<String, List<AppKey>>): Map<String, List<Int>> {
        if (widgets.keys.none(::isBarePackage)) return widgets
        val moved = LinkedHashMap<String, List<Int>>()
        for ((owner, ids) in widgets) {
            val target = if (isBarePackage(owner)) personal[owner]?.minByOrNull { it.className }?.token else null
            val key = target ?: owner
            moved[key] = (moved[key].orEmpty() + ids).distinct()
        }
        return moved
    }
}
