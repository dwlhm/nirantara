package com.velocity.launcher.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.core.graphics.drawable.toBitmap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The shape app icons are cut to (Pixel Launcher's icon shapes, Android 16 QPR2). [SYSTEM] keeps
 * the device's own mask, as icons looked before shapes existed.
 */
enum class IconShape { SYSTEM, CIRCLE, ROUNDED_SQUARE, COOKIE_4, COOKIE_7, ARCH }

/**
 * How launcher icons are drawn. [themed] draws an app's monochrome layer (API 33+) in
 * [themedForeground] over [themedBackground]; an app without one keeps its own icon.
 */
data class IconStyle(
    val shape: IconShape = IconShape.SYSTEM,
    val themed: Boolean = false,
    val themedBackground: Int = 0,
    val themedForeground: Int = 0,
    /** Package of the ADW icon pack icons come from, or null for the apps' own icons. */
    val iconPack: String? = null,
    /** When [themed] is on, also monochrome-tint apps that ship no adaptive monochrome layer. */
    val forcedMonochrome: Boolean = false
) {
    /** Part of every icon cache key, so a change of style never serves an icon in the old one. */
    val token: String get() =
        (if (themed) "${shape.name}:t:$themedBackground:$themedForeground" + (if (forcedMonochrome) ":fm" else "") else shape.name) +
            (iconPack?.let { ":p:$it" } ?: "")

    /** Whether icons are drawn exactly as the system draws them. */
    val isSystemDefault: Boolean get() = shape == IconShape.SYSTEM && !themed && iconPack == null
}

object IconShapes {

    /** How far the cookies' edge dips between lobes, as a share of the radius. */
    private const val COOKIE_DEPTH = 0.1f
    private const val COOKIE_STEPS = 180

    /**
     * The outline of [shape] filling a square of [size] px. [SYSTEM] has no outline of its own; the
     * caller passes the device mask as [systemMask] (null falls back to a circle).
     */
    fun path(shape: IconShape, size: Float, systemMask: Path? = null): Path = when (shape) {
        IconShape.SYSTEM -> systemMask ?: path(IconShape.CIRCLE, size)
        IconShape.CIRCLE -> Path().apply { addCircle(size / 2, size / 2, size / 2, Path.Direction.CW) }
        IconShape.ROUNDED_SQUARE -> Path().apply { addRoundRect(RectF(0f, 0f, size, size), size * 0.25f, size * 0.25f, Path.Direction.CW) }
        IconShape.COOKIE_4 -> cookie(4, size)
        IconShape.COOKIE_7 -> cookie(7, size)
        IconShape.ARCH -> arch(size)
    }

    /** A circle with [lobes] soft bumps, its widest points touching the square's edge. */
    private fun cookie(lobes: Int, size: Float): Path {
        val c = size / 2
        return Path().apply {
            for (i in 0..COOKIE_STEPS) {
                val t = 2 * PI * i / COOKIE_STEPS
                val r = c * (1 - COOKIE_DEPTH + COOKIE_DEPTH * cos(lobes * t)).toFloat()
                val x = c + r * cos(t - PI / 2).toFloat()
                val y = c + r * sin(t - PI / 2).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
    }

    /** A half circle on top of a square with softly rounded lower corners. */
    private fun arch(size: Float): Path {
        val corner = size * 0.16f
        return Path().apply {
            moveTo(0f, size / 2)
            arcTo(RectF(0f, 0f, size, size), 180f, 180f, false)
            lineTo(size, size - corner)
            quadTo(size, size, size - corner, size)
            lineTo(corner, size)
            quadTo(0f, size, 0f, size - corner)
            close()
        }
    }
}

/** Draws launcher icons in an [IconStyle]. */
object IconRenderer {

    /**
     * An app an icon pack has no icon for, in the pack's dress (ADW iconback, iconmask, iconupon,
     * scale): [icon] at [scale] on [back], with [mask] cut out of it and [upon] drawn over.
     */
    fun dress(icon: Drawable, back: Drawable?, mask: Drawable?, upon: Drawable?, scale: Float, sizePx: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        back?.let { it.setBounds(0, 0, sizePx, sizePx); it.draw(canvas) }
        // The icon and its mask go on a layer of their own, so the mask cuts only the icon.
        val layer = canvas.saveLayer(null, null)
        val inset = ((1 - scale) / 2 * sizePx).toInt()
        icon.setBounds(inset, inset, sizePx - inset, sizePx - inset)
        icon.draw(canvas)
        mask?.let {
            val maskBitmap = it.toBitmap(sizePx, sizePx)
            canvas.drawBitmap(maskBitmap, 0f, 0f, Paint().apply { xfermode = android.graphics.PorterDuffXfermode(PorterDuff.Mode.DST_OUT) })
        }
        canvas.restoreToCount(layer)
        upon?.let { it.setBounds(0, 0, sizePx, sizePx); it.draw(canvas) }
        return bitmap
    }

    /** How much of a plain (not adaptive) icon's square it fills when set on a background. */
    private const val LEGACY_SCALE = 0.7f

    fun render(drawable: Drawable, sizePx: Int, style: IconStyle): Bitmap {
        if (style.isSystemDefault) return drawable.toBitmap(sizePx, sizePx)
        val size = sizePx.toFloat()
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val adaptive = drawable as? AdaptiveIconDrawable
        val systemMask = adaptive?.let {
            it.setBounds(0, 0, sizePx, sizePx)
            Path(it.iconMask)
        }
        canvas.clipPath(IconShapes.path(style.shape, size, systemMask))

        if (adaptive == null) {
            if (style.themed && style.forcedMonochrome) {
                canvas.drawColor(style.themedBackground)
                val inset = ((1 - LEGACY_SCALE) / 2 * size).toInt()
                val layer = drawable.mutate()
                layer.colorFilter = forcedMonochromeFilter(style.themedForeground)
                layer.setBounds(inset, inset, sizePx - inset, sizePx - inset)
                layer.draw(canvas)
                return bitmap
            }
            if (style.shape == IconShape.SYSTEM) {
                // No mask to apply and nothing to theme: the icon as the app ships it.
                return drawable.toBitmap(sizePx, sizePx)
            }
            canvas.drawColor(Color.WHITE)
            val inset = ((1 - LEGACY_SCALE) / 2 * size).toInt()
            drawable.setBounds(inset, inset, sizePx - inset, sizePx - inset)
            drawable.draw(canvas)
            return bitmap
        }

        // Adaptive layers are 108dp drawn into a 72dp mask: each reaches a quarter past every side.
        val reach = sizePx / 4
        fun Drawable.drawLayer() {
            setBounds(-reach, -reach, sizePx + reach, sizePx + reach)
            draw(canvas)
        }
        val monochrome = if (style.themed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) adaptive.monochrome else null
        if (monochrome != null) {
            canvas.drawColor(style.themedBackground)
            val layer = monochrome.mutate()
            layer.colorFilter = PorterDuffColorFilter(style.themedForeground, PorterDuff.Mode.SRC_IN)
            layer.drawLayer()
        } else if (style.themed && style.forcedMonochrome && adaptive.foreground != null) {
            canvas.drawColor(style.themedBackground)
            val layer = adaptive.foreground.mutate()
            layer.colorFilter = forcedMonochromeFilter(style.themedForeground)
            layer.drawLayer()
        } else {
            adaptive.background?.drawLayer() ?: canvas.drawPaint(Paint().apply { color = Color.WHITE })
            adaptive.foreground?.drawLayer()
        }
        return bitmap
    }

    /** Desaturates an arbitrary drawable and tints its luminance into [foregroundColor]. */
    private fun forcedMonochromeFilter(foregroundColor: Int): ColorMatrixColorFilter {
        val r = Color.red(foregroundColor) / 255f
        val g = Color.green(foregroundColor) / 255f
        val b = Color.blue(foregroundColor) / 255f
        val desat = ColorMatrix().apply { setSaturation(0f) }
        val tint = ColorMatrix(
            floatArrayOf(
                r, 0f, 0f, 0f, 0f,
                0f, g, 0f, 0f, 0f,
                0f, 0f, b, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        tint.preConcat(desat)
        return ColorMatrixColorFilter(tint)
    }
}
