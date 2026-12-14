package com.velocity.launcher

import com.velocity.launcher.data.WallpaperCrop
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.float
import io.kotest.property.arbitrary.int
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * The gallery wallpaper is framed before it is set: dragged and pinched over a screen-sized
 * preview, and the framed part is what is saved. It always covers the screen, never shows an edge.
 */
class WallpaperCropTest {

    private val config = PropTestConfig(seed = 20261215L, iterations = 2000)

    @Test
    fun anyGestureStillCoversTheScreenWithTheImageAtTheScreensAspect() = runBlocking<Unit> {
        checkAll(config, Arb.int(50..6000), Arb.int(50..6000), Arb.float(0.2f, 8f), Arb.float(-5000f, 5000f), Arb.float(-5000f, 5000f)) { iw, ih, zoom, dx, dy ->
            val view = WallpaperCrop.View(1080f, 2400f)
            val frame = WallpaperCrop.clamp(iw, ih, view, zoom, dx, dy)
            val src = WallpaperCrop.sourceRect(iw, ih, view, frame)
            assertTrue("inside the image: $src of ${iw}x$ih", src.left >= -0.5f && src.top >= -0.5f && src.right <= iw + 0.5f && src.bottom <= ih + 0.5f)
            assertEquals("screen aspect", 1080f / 2400f, src.width / src.height, 0.01f)
            assertTrue("zoom at least cover", frame.zoom >= 1f - 1e-4f)
        }
    }

    @Test
    fun atRestTheImageIsCentredAndCovers() {
        val view = WallpaperCrop.View(1080f, 2400f)
        val src = WallpaperCrop.sourceRect(4000, 3000, view, WallpaperCrop.clamp(4000, 3000, view, 1f, 0f, 0f))
        // A landscape photo on a portrait screen: full height, centred horizontal slice.
        assertEquals(0f, src.top, 0.5f); assertEquals(3000f, src.bottom, 0.5f)
        assertEquals(2000f, (src.left + src.right) / 2f, 0.5f)
    }

    @Test
    fun zoomingInNarrowsTheSourceAndDraggingMovesItTheOtherWay() {
        val view = WallpaperCrop.View(1080f, 2400f)
        val rest = WallpaperCrop.sourceRect(4000, 3000, view, WallpaperCrop.clamp(4000, 3000, view, 1f, 0f, 0f))
        val zoomed = WallpaperCrop.sourceRect(4000, 3000, view, WallpaperCrop.clamp(4000, 3000, view, 2f, 0f, 0f))
        assertEquals(rest.width / 2f, zoomed.width, 1f)
        // Dragging the picture right reveals more of its left side.
        val dragged = WallpaperCrop.sourceRect(4000, 3000, view, WallpaperCrop.clamp(4000, 3000, view, 1f, 200f, 0f))
        assertTrue(dragged.left < rest.left && abs(dragged.width - rest.width) < 1f)
    }
}
