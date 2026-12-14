package com.velocity.launcher.data

/**
 * Framing a gallery picture as the wallpaper. The picture is shown in a view the size of the screen
 * at "cover" scale times [Frame.zoom] (never below cover), moved by [Frame.offsetX]/[Frame.offsetY]
 * from centred, in view pixels; [clamp] keeps it covering the view, so no edge ever shows, and
 * [sourceRect] is the part of the picture the view shows, which is what is saved.
 */
object WallpaperCrop {
    data class View(val width: Float, val height: Float)
    data class Frame(val zoom: Float, val offsetX: Float, val offsetY: Float)
    data class Rect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        val width: Float get() = right - left
        val height: Float get() = bottom - top
    }

    const val MAX_ZOOM = 5f

    /** Scale that makes an [imageWidth] x [imageHeight] picture just cover [view]. */
    fun coverScale(imageWidth: Int, imageHeight: Int, view: View): Float =
        maxOf(view.width / imageWidth, view.height / imageHeight)

    /** [zoom] and the offsets brought back to a frame where the picture still covers the view. */
    fun clamp(imageWidth: Int, imageHeight: Int, view: View, zoom: Float, offsetX: Float, offsetY: Float): Frame {
        val z = zoom.coerceIn(1f, MAX_ZOOM)
        val scale = coverScale(imageWidth, imageHeight, view) * z
        val maxX = ((imageWidth * scale - view.width) / 2f).coerceAtLeast(0f)
        val maxY = ((imageHeight * scale - view.height) / 2f).coerceAtLeast(0f)
        return Frame(z, offsetX.coerceIn(-maxX, maxX), offsetY.coerceIn(-maxY, maxY))
    }

    /** The part of the picture, in its own pixels, that the view shows at [frame]. */
    fun sourceRect(imageWidth: Int, imageHeight: Int, view: View, frame: Frame): Rect {
        val scale = coverScale(imageWidth, imageHeight, view) * frame.zoom
        val w = view.width / scale
        val h = view.height / scale
        val cx = imageWidth / 2f - frame.offsetX / scale
        val cy = imageHeight / 2f - frame.offsetY / scale
        return Rect(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
    }
}
