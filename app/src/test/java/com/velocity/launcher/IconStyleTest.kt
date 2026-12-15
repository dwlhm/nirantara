package com.velocity.launcher

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.InsetDrawable
import android.os.Process
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.core.graphics.drawable.toBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.data.IconRenderer
import com.velocity.launcher.data.IconShape
import com.velocity.launcher.data.IconStyle
import com.velocity.launcher.ui.compose.components.AppListItem
import com.velocity.launcher.ui.compose.components.LocalShowAppIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Icon shapes, themed icons and the iconless list (Pengaturan › Tampilan › Ikon). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class IconStyleTest {

    @get:Rule
    val compose = createComposeRule()

    private val size = 100
    private val background = Color.RED
    private val foreground = Color.BLUE
    private val accent = Color.rgb(92, 201, 188)
    private val accentTint = Color.rgb(22, 51, 47)

    /** An adaptive icon: red background, blue foreground, and a black monochrome dot in its middle. */
    private fun adaptive(withMonochrome: Boolean = true) = AdaptiveIconDrawable(
        ColorDrawable(background),
        ColorDrawable(foreground),
        if (withMonochrome) InsetDrawable(ColorDrawable(Color.BLACK), 0.4f) else null
    )

    private fun render(shape: IconShape, themed: Boolean = false, icon: android.graphics.drawable.Drawable = adaptive()): Bitmap =
        IconRenderer.render(icon, size, IconStyle(shape, themed, accentTint, accent))

    /** The pixel at the fractions [fx], [fy] of the icon's square. */
    private fun Bitmap.at(fx: Float, fy: Float): Int = getPixel((fx * size).toInt(), (fy * size).toInt())

    private fun transparent(pixel: Int) = Color.alpha(pixel) == 0

    @Test
    fun `each shape cuts the corners it should and keeps the rest`() {
        val circle = render(IconShape.CIRCLE)
        val square = render(IconShape.ROUNDED_SQUARE)
        val arch = render(IconShape.ARCH)
        for (icon in listOf(circle, square, arch)) {
            assertTrue(transparent(icon.at(0.01f, 0.99f)))
            assertEquals(foreground, icon.at(0.5f, 0.5f))
        }
        // Near the top-left corner: inside a rounded square, outside a circle and an arch.
        assertEquals(foreground, square.at(0.12f, 0.12f))
        assertTrue(transparent(circle.at(0.12f, 0.12f)))
        assertTrue(transparent(arch.at(0.12f, 0.12f)))
        // Near the bottom-left corner: inside an arch, outside a circle.
        assertEquals(foreground, arch.at(0.12f, 0.9f))
        assertTrue(transparent(circle.at(0.12f, 0.9f)))
    }

    @Test
    fun `cookies dip between their lobes`() {
        // A four-lobed cookie reaches the edge straight up and dips on the diagonal.
        val cookie = render(IconShape.COOKIE_4)
        assertEquals(foreground, cookie.at(0.5f, 0.02f))
        assertTrue(transparent(cookie.at(0.5f + 0.47f * 0.7071f, 0.5f - 0.47f * 0.7071f)))
    }

    @Test
    fun `a themed icon is its monochrome layer in the accent over the accent's tint`() {
        val themed = render(IconShape.CIRCLE, themed = true)
        assertEquals(accent, themed.at(0.5f, 0.5f))
        assertEquals(accentTint, themed.at(0.5f, 0.15f))
        assertTrue(transparent(themed.at(0.01f, 0.01f)))
    }

    @Test
    fun `an app without a monochrome layer keeps its own colours when themed`() {
        val icon = render(IconShape.CIRCLE, themed = true, icon = adaptive(withMonochrome = false))
        assertEquals(foreground, icon.at(0.5f, 0.5f))
    }

    @Test
    fun `a plain icon is set on white inside the shape`() {
        val icon = render(IconShape.CIRCLE, icon = ColorDrawable(foreground))
        assertEquals(foreground, icon.at(0.5f, 0.5f))
        assertEquals(Color.WHITE, icon.at(0.5f, 0.1f))
        assertTrue(transparent(icon.at(0.01f, 0.01f)))
    }

    @Test
    fun `the system shape without theming draws the icon exactly as the system does`() {
        val icon = adaptive()
        assertTrue(render(IconShape.SYSTEM, icon = icon).sameAs(icon.toBitmap(size, size)))
    }

    @Test
    fun `every change of style changes the cache key`() {
        val tokens = listOf(
            IconStyle(), IconStyle(IconShape.CIRCLE), IconStyle(IconShape.CIRCLE, themed = true, accentTint, accent),
            IconStyle(IconShape.CIRCLE, themed = true, accentTint, Color.WHITE)
        ).map { it.token }
        assertEquals(tokens.size, tokens.toSet().size)
        assertNotEquals(IconStyle().token, IconStyle(themed = true).token)
    }

    @Test
    fun `without icons a row keeps its height and draws no icon`() {
        val app = AppModel(label = "Chrome", packageName = "com.android.chrome", className = "Main", userHandle = Process.myUserHandle())
        compose.setContent {
            Column {
                AppListItem(app, getIconBitmap = { null }, onClick = {}, onSwipeRight = {}, onSwipeLeftOrLongPress = {}, modifier = Modifier.testTag("with"))
                CompositionLocalProvider(LocalShowAppIcons provides false) {
                    AppListItem(app, getIconBitmap = { null }, onClick = {}, onSwipeRight = {}, onSwipeLeftOrLongPress = {}, modifier = Modifier.testTag("without"))
                }
            }
        }
        assertEquals(1, compose.onAllNodesWithTag("app-icon", useUnmergedTree = true).fetchSemanticsNodes().size)
        val with = compose.onNodeWithTag("with").getBoundsInRoot()
        val without = compose.onNodeWithTag("without").getBoundsInRoot()
        assertEquals(with.bottom - with.top, without.bottom - without.top)
    }
}
