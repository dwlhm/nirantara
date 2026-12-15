package com.velocity.launcher.data

import org.xmlpull.v1.XmlPullParser

/**
 * What an ADW-standard icon pack's `appfilter.xml` says (the format Nova and Lawnchair read): an
 * icon per launcher activity, and how to dress an app the pack has no icon for.
 */
data class IconPackFilter(
    /** `package/class` of a launcher activity to the pack's drawable name. */
    val icons: Map<String, String>,
    /** Backgrounds for an app without an icon of its own (`iconback`); one is picked per app. */
    val backs: List<String> = emptyList(),
    /** Cut out of that app's icon (`iconmask`). */
    val mask: String? = null,
    /** Drawn over it (`iconupon`). */
    val upon: String? = null,
    /** How large the app's own icon is drawn on the back (`scale`). */
    val scale: Float = 1f
) {
    /** The drawable for [packageName]/[className], if the pack has one. */
    fun iconFor(packageName: String, className: String): String? = icons["$packageName/$className"]

    /** Whether apps the pack has no icon for are dressed in its back, mask and upon. */
    val dressesOthers: Boolean get() = backs.isNotEmpty()
}

object IconPacks {

    /** Intent actions and categories icon packs declare, so a launcher can list them. */
    val PACK_ACTIONS = listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME", "com.anddoes.launcher.THEME", "com.teslacoilsw.launcher.THEME")

    private val COMPONENT = Regex("""ComponentInfo\{([^/}]+)/([^}]+)\}""")

    /**
     * `package/class` from an appfilter component (`ComponentInfo{pkg/cls}`), with a class written
     * relative to its package (`.Main`) made whole. Null for anything else.
     */
    fun componentKey(component: String): String? {
        val match = COMPONENT.find(component.trim()) ?: return null
        val (pkg, cls) = match.destructured
        if (pkg.isBlank() || cls.isBlank()) return null
        return "$pkg/${if (cls.startsWith(".")) pkg + cls else cls}"
    }

    /** Reads an `appfilter.xml`. The first icon for an activity wins; malformed items are skipped. */
    fun parseAppFilter(parser: XmlPullParser): IconPackFilter {
        val icons = LinkedHashMap<String, String>()
        val backs = mutableListOf<String>()
        var mask: String? = null
        var upon: String? = null
        var scale = 1f
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                fun attr(name: String): String? = parser.getAttributeValue(null, name)?.takeIf { it.isNotBlank() }
                when (parser.name) {
                    "item" -> {
                        val key = attr("component")?.let(::componentKey)
                        val drawable = attr("drawable")
                        if (key != null && drawable != null) icons.putIfAbsent(key, drawable)
                    }
                    // img1, img2, ...: several backs, picked per app.
                    "iconback" -> (0 until parser.attributeCount)
                        .filter { parser.getAttributeName(it).startsWith("img") }
                        .mapNotNullTo(backs) { parser.getAttributeValue(it).takeIf(String::isNotBlank) }
                    "iconmask" -> mask = attr("img1") ?: mask
                    "iconupon" -> upon = attr("img1") ?: upon
                    "scale" -> scale = attr("factor")?.toFloatOrNull()?.takeIf { it > 0f && it <= 2f } ?: scale
                }
            }
            event = parser.next()
        }
        return IconPackFilter(icons, backs, mask, upon, scale)
    }

    /**
     * Reads a pack's `drawable.xml`, the icons it offers to pick by hand, in order and without
     * repeats. Category headers are not icons and are skipped.
     */
    fun parseDrawableList(parser: XmlPullParser): List<String> {
        val names = LinkedHashSet<String>()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "item") {
                parser.getAttributeValue(null, "drawable")?.takeIf { it.isNotBlank() }?.let(names::add)
            }
            event = parser.next()
        }
        return names.toList()
    }

    /** The back an app without its own icon gets: always the same one for the same app. */
    fun backFor(filter: IconPackFilter, packageName: String): String? =
        filter.backs.takeIf { it.isNotEmpty() }?.let { it[Math.floorMod(packageName.hashCode(), it.size)] }
}

/** An installed icon pack, as settings lists it. */
data class InstalledIconPack(val packageName: String, val label: String)

/** One icon pack's resources and filter, loaded once per pack. */
class LoadedIconPack(
    val packageName: String,
    private val res: android.content.res.Resources,
    val filter: IconPackFilter,
    private val drawableList: () -> List<String>
) {
    /** The pack's drawable called [name], or null when it has none. */
    fun drawable(name: String): android.graphics.drawable.Drawable? {
        @Suppress("DiscouragedApi") // Icon packs are found by name; that is the ADW format.
        val id = res.getIdentifier(name, "drawable", packageName)
        if (id == 0) return null
        return try {
            androidx.core.content.res.ResourcesCompat.getDrawable(res, id, null)
        } catch (e: Exception) {
            null
        }
    }

    /** Every icon offered to pick by hand: the pack's drawable.xml, else every icon its filter maps. */
    val pickable: List<String> by lazy { drawableList().ifEmpty { filter.icons.values.distinct() } }
}

/** Finds installed ADW icon packs and loads them. Binder and resource reads: IO dispatcher only. */
class IconPackSource(context: android.content.Context) {

    private val context = context.applicationContext ?: context
    private val pm get() = context.packageManager

    fun installed(): List<InstalledIconPack> = IconPacks.PACK_ACTIONS
        .flatMap { action -> pm.queryIntentActivities(android.content.Intent(action), 0) }
        .map { it.activityInfo.packageName }
        .distinct()
        .filter { it != context.packageName }
        .mapNotNull { pkg ->
            try {
                InstalledIconPack(pkg, pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString())
            } catch (e: Exception) {
                null
            }
        }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })

    /** [packageName]'s pack, or null when it is gone or has no appfilter. */
    fun load(packageName: String): LoadedIconPack? {
        val res = try {
            pm.getResourcesForApplication(packageName)
        } catch (e: Exception) {
            return null
        }
        val filter = xml(res, packageName, "appfilter")?.let(IconPacks::parseAppFilter) ?: return null
        return LoadedIconPack(packageName, res, filter) {
            xml(res, packageName, "drawable")?.let(IconPacks::parseDrawableList).orEmpty()
        }
    }

    /** `res/xml/<name>.xml`, else `assets/<name>.xml`, as packs ship either. */
    private fun xml(res: android.content.res.Resources, packageName: String, name: String): org.xmlpull.v1.XmlPullParser? {
        @Suppress("DiscouragedApi")
        val id = res.getIdentifier(name, "xml", packageName)
        if (id != 0) return try { res.getXml(id) } catch (e: Exception) { null }
        return try {
            val stream = res.assets.open("$name.xml")
            android.util.Xml.newPullParser().apply { setInput(stream, null) }
        } catch (e: Exception) {
            null
        }
    }
}

/** An icon picked by hand for one app: [drawable] of icon pack [pack]. */
data class IconOverride(val pack: String, val drawable: String) {
    /** Stored as `pack|drawable`; both are package and resource names, which hold no `|`. */
    val token: String get() = "$pack|$drawable"

    companion object {
        fun parse(token: String): IconOverride? =
            token.split("|").takeIf { it.size == 2 && it.all(String::isNotBlank) }?.let { IconOverride(it[0], it[1]) }
    }
}
