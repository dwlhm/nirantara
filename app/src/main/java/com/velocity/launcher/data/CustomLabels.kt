package com.velocity.launcher.data

import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Names the user gave apps, keyed by launcher activity and profile ([key]), so two activities of
 * one package or one app in two profiles can carry different names.
 */
object CustomLabels {

    fun key(packageName: String, className: String, userSerial: Long): String = "$packageName/$className/$userSerial"

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
    private fun dec(value: String): String = URLDecoder.decode(value, "UTF-8")

    /** `key=label` per entry, comma separated, both URL-encoded. */
    fun encode(labels: Map<String, String>): String =
        labels.entries.joinToString(",") { "${enc(it.key)}=${enc(it.value)}" }

    fun decode(raw: String?): Map<String, String> {
        if (raw.isNullOrEmpty()) return emptyMap()
        return raw.split(",").mapNotNull { entry ->
            val parts = entry.split("=")
            if (parts.size != 2) null else runCatching { dec(parts[0]) to dec(parts[1]) }.getOrNull()
        }.toMap()
    }

    /**
     * The map after renaming [key] to [newLabel]: a blank name or the app's own name removes the
     * custom name, so "rename back" needs no separate action.
     */
    fun rename(labels: Map<String, String>, key: String, newLabel: String, originalLabel: String): Map<String, String> {
        val name = newLabel.trim()
        return if (name.isEmpty() || name == originalLabel) labels - key else labels + (key to name)
    }
}
