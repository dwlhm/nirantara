package com.velocity.launcher

import android.util.Xml
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.data.IconPacks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.StringReader

/** The ADW icon pack format (appfilter.xml, drawable.xml) as Nova and Lawnchair read it. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class IconPacksTest {

    private fun parser(xml: String) = Xml.newPullParser().apply { setInput(StringReader(xml)) }

    @Test
    fun `components become package and class, a relative class made whole`() {
        assertEquals("com.android.chrome/com.google.android.apps.chrome.Main",
            IconPacks.componentKey("ComponentInfo{com.android.chrome/com.google.android.apps.chrome.Main}"))
        assertEquals("com.example/com.example.Main", IconPacks.componentKey("ComponentInfo{com.example/.Main}"))
        assertNull(IconPacks.componentKey("com.example/.Main"))
        assertNull(IconPacks.componentKey("ComponentInfo{/}"))
    }

    @Test
    fun `an appfilter maps activities to icons and says how to dress the rest`() {
        val filter = IconPacks.parseAppFilter(parser("""
            <resources>
              <iconback img1="back_a" img2="back_b" />
              <iconmask img1="mask" />
              <iconupon img1="upon" />
              <scale factor="0.8" />
              <item component="ComponentInfo{com.android.chrome/com.google.android.apps.chrome.Main}" drawable="chrome" />
              <item component="ComponentInfo{com.android.chrome/com.google.android.apps.chrome.Main}" drawable="chrome_alt" />
              <item component=":CALENDAR" drawable="calendar" />
              <item component="ComponentInfo{com.example/.Main}" drawable="" />
              <item drawable="orphan" />
            </resources>
        """.trimIndent()))
        assertEquals("chrome", filter.iconFor("com.android.chrome", "com.google.android.apps.chrome.Main"))
        assertNull(filter.iconFor("com.example", "com.example.Main"))
        assertEquals(1, filter.icons.size)
        assertEquals(listOf("back_a", "back_b"), filter.backs)
        assertEquals("mask", filter.mask)
        assertEquals("upon", filter.upon)
        assertEquals(0.8f, filter.scale)
        assertTrue(filter.dressesOthers)
    }

    @Test
    fun `a pack without backs leaves other apps alone, and a bad scale is ignored`() {
        val filter = IconPacks.parseAppFilter(parser("""<resources><scale factor="banana"/><scale factor="9"/></resources>"""))
        assertFalse(filter.dressesOthers)
        assertEquals(1f, filter.scale)
        assertNull(IconPacks.backFor(filter, "com.example"))
    }

    @Test
    fun `the same app always gets the same back`() {
        val filter = IconPacks.parseAppFilter(parser("""<resources><iconback img1="a" img2="b" img3="c"/></resources>"""))
        val back = IconPacks.backFor(filter, "com.example")
        repeat(5) { assertEquals(back, IconPacks.backFor(filter, "com.example")) }
        assertTrue(back in filter.backs)
    }

    @Test
    fun `the drawable list keeps the pack's order, without categories or repeats`() {
        val names = IconPacks.parseDrawableList(parser("""
            <resources>
              <category title="Sistem" />
              <item drawable="phone" />
              <item drawable="camera" />
              <item drawable="phone" />
              <item drawable="" />
            </resources>
        """.trimIndent()))
        assertEquals(listOf("phone", "camera"), names)
    }
}
