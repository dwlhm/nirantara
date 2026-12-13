package com.velocity.launcher

import com.velocity.launcher.data.CustomLabels
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CustomLabelsTest {

    private val text = arbitrary { Arb.list(Arb.element("a", "B", "=", ",", "%", " ", "é", "/", "+"), 1..8).bind().joinToString("") }

    @Test
    fun codecRoundTripsAnyNames() = runBlocking<Unit> {
        checkAll(PropTestConfig(seed = 20261213L, iterations = 500), Arb.map(text, text, 0, 5)) { labels ->
            assertEquals(labels, CustomLabels.decode(CustomLabels.encode(labels)))
        }
    }

    @Test
    fun blankOrOriginalNameRemovesTheCustomName() {
        val key = CustomLabels.key("com.slack", "com.slack.Main", 0)
        val renamed = CustomLabels.rename(emptyMap(), key, "  Kerja ", "Slack")
        assertEquals(mapOf(key to "Kerja"), renamed)
        assertFalse(key in CustomLabels.rename(renamed, key, "   ", "Slack"))
        assertFalse(key in CustomLabels.rename(renamed, key, "Slack", "Slack"))
    }

    @Test
    fun keysSeparateActivitiesAndProfiles() {
        val a = CustomLabels.key("p", "A", 0)
        assertFalse(a == CustomLabels.key("p", "B", 0))
        assertFalse(a == CustomLabels.key("p", "A", 10))
    }
}
