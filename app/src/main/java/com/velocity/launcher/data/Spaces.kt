package com.velocity.launcher.data

import java.net.URLDecoder
import java.net.URLEncoder

/**
 * What an item in the list (an app, a folder or a pinned shortcut) is in one space. An item with
 * no state is plain: listed A–Z when the space shows its A–Z list. Favourite and hidden exclude
 * each other, so an item can never be both.
 */
enum class ItemState { FAVORITE, HIDDEN }

/**
 * One space: a view of the list with its own favourites, hidden items and top widgets (the Spaces
 * spec). [Spaces.BIASA_ID] always exists and cannot be deleted.
 */
data class Space(
    val id: String,
    /** Empty for Biasa until the user renames it; the UI shows R.string.space_biasa then. */
    val name: String,
    val iconKey: String,
    /** Plain items are listed A–Z; off, only favourites show (and "Lihat semua app"). */
    val showAlphaList: Boolean = true,
    /** Search finds every installed app, not only what this space shows. */
    val crossSpaceSearch: Boolean = false,
    /** Notification dots for apps this space does not show. */
    val foreignBadges: Boolean = false,
    /** Pause Android Work Profile (OS Quiet Mode) automatically while this space is active. */
    val pauseWorkProfile: Boolean = false
)

object Spaces {

    const val BIASA_ID = "biasa"

    /** A space name is one line of at most this many characters (the Spaces spec). */
    const val NAME_MAX_LENGTH = 24
    const val BIASA_ICON = "home"

    private const val SHORTCUT_PREFIX = "shortcut:"

    fun biasa(): Space = Space(BIASA_ID, "", BIASA_ICON)

    /** The key a pinned shortcut's state is stored under, beside app tokens and folder keys. */
    fun shortcutKey(ref: ShortcutRef): String = SHORTCUT_PREFIX + PinnedShortcuts.encode(listOf(ref))

    /**
     * The states of one space from its two stored sets. Storage can hold a key in both (data from
     * before spaces, where a hidden favourite simply did not show); hidden wins, which is what the
     * user saw.
     */
    fun states(favorites: Set<String>, hidden: Set<String>): Map<String, ItemState> =
        favorites.associateWith { ItemState.FAVORITE } + hidden.associateWith { ItemState.HIDDEN }

    /**
     * The two sets after [key] is set to [state] (null = plain). Hiding a favourite drops the
     * favourite; favouriting a hidden item is refused and changes nothing.
     */
    fun withState(favorites: Set<String>, hidden: Set<String>, key: String, state: ItemState?): Pair<Set<String>, Set<String>> =
        when (state) {
            null -> (favorites - key) to (hidden - key)
            ItemState.HIDDEN -> (favorites - key) to (hidden + key)
            ItemState.FAVORITE -> if (key in hidden) favorites to hidden else (favorites + key) to hidden
        }

    /** A folder lists its apps in [space]: favourite, or the A–Z list is on and it is not hidden. */
    fun folderOpen(space: Space, state: ItemState?): Boolean =
        state == ItemState.FAVORITE || (space.showAlphaList && state != ItemState.HIDDEN)

    /**
     * Whether an app (or pinned shortcut) shows in [space]. [folderOpen] is null when it is in no
     * folder, else whether its folder is open: an app in a folder is reached through the folder,
     * never listed A–Z by itself.
     */
    fun shown(space: Space, state: ItemState?, folderOpen: Boolean? = null): Boolean = when {
        state == ItemState.FAVORITE -> true
        state == ItemState.HIDDEN -> false
        folderOpen != null -> folderOpen
        else -> space.showAlphaList
    }

    /**
     * Whether the space pill shows a foreign-notification dot: enabled on [space], and at least
     * one app in [allApps] with an unmuted notification is not in [shownAppIds].
     */
    fun hasForeignNotification(
        space: Space,
        allApps: List<AppModel>,
        shownAppIds: Set<String>,
        notifiedApps: Set<String>,
        mutedApps: Set<String>
    ): Boolean = space.foreignBadges && allApps.any { app ->
        app.id !in shownAppIds && Badges.shows(app, notifiedApps, mutedApps)
    }

    /**
     * Toggles [key]'s favourite state in an editor map: refused when [key] is hidden (must be
     * unhidden first), otherwise toggles between [ItemState.FAVORITE] and plain.
     */
    fun toggleFavoriteInMap(states: Map<String, ItemState>, key: String): Map<String, ItemState> = when (states[key]) {
        ItemState.HIDDEN -> states
        ItemState.FAVORITE -> states - key
        null -> states + (key to ItemState.FAVORITE)
    }

    /**
     * Toggles [key]'s hidden state in an editor map: no-op while [showAlphaList] is off (the eye
     * control is disabled), otherwise toggles between [ItemState.HIDDEN] (which drops any favourite)
     * and plain.
     */
    fun toggleHiddenInMap(states: Map<String, ItemState>, key: String, showAlphaList: Boolean): Map<String, ItemState> {
        if (!showAlphaList) return states
        return when (states[key]) {
            ItemState.HIDDEN -> states - key
            ItemState.FAVORITE, null -> states + (key to ItemState.HIDDEN)
        }
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
    private fun dec(value: String): String = URLDecoder.decode(value, "UTF-8")

    /**
     * `id;name;icon;flags` per space, spaces comma separated, in switcher order; `flags` is three
     * 0/1 digits (A–Z list, cross-space search, foreign badges). Text is URL-encoded, which escapes
     * both separators.
     */
    fun encode(spaces: List<Space>): String = spaces.joinToString(",") { s ->
        val bits = if (s.pauseWorkProfile) {
            listOf(s.showAlphaList, s.crossSpaceSearch, s.foreignBadges, true)
        } else {
            listOf(s.showAlphaList, s.crossSpaceSearch, s.foreignBadges)
        }
        val flags = bits.joinToString("") { if (it) "1" else "0" }
        "${enc(s.id)};${enc(s.name)};${enc(s.iconKey)};$flags"
    }

    /**
     * The stored spaces, with Biasa first and ids unique. A missing Biasa (nothing stored yet, or a
     * damaged entry) is put back with its defaults.
     */
    fun decode(raw: String?): List<Space> {
        val decoded = raw.orEmpty().split(",").filter { it.isNotEmpty() }.mapNotNull { entry ->
            val fields = entry.split(";")
            if (fields.size != 4 || fields[3].length !in 3..4 || fields[3].any { it != '0' && it != '1' }) return@mapNotNull null
            runCatching {
                Space(
                    dec(fields[0]),
                    dec(fields[1]),
                    dec(fields[2]),
                    fields[3][0] == '1',
                    fields[3][1] == '1',
                    fields[3][2] == '1',
                    fields[3].length >= 4 && fields[3][3] == '1'
                )
            }.getOrNull()?.takeIf { it.id.isNotEmpty() }
        }.distinctBy { it.id }
        val biasa = decoded.firstOrNull { it.id == BIASA_ID } ?: biasa()
        return listOf(biasa) + decoded.filter { it.id != BIASA_ID }
    }
}
