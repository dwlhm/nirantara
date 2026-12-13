package com.velocity.launcher.ui.compose

/** Top of the one-handed thumb zone, as a fraction of the list's height (docs/design WaveRail rule 8). */
const val FOCAL_ZONE_TOP = 0.35f

/** Bottom of the one-handed thumb zone, as a fraction of the list's height. */
const val FOCAL_ZONE_BOTTOM = 0.75f

/**
 * Where a section the wave rail jumps to should land, in pixels from the top of the list's
 * viewport: level with the finger ([fingerY], same coordinates), kept inside the thumb zone so the
 * apps of that letter can be tapped with the same thumb. Without a finger, the zone's top.
 */
fun focalOffsetFor(fingerY: Float?, viewportHeight: Float): Int {
    if (viewportHeight <= 0f) return 0
    val top = viewportHeight * FOCAL_ZONE_TOP
    val bottom = viewportHeight * FOCAL_ZONE_BOTTOM
    val y = fingerY?.takeIf { !it.isNaN() } ?: top
    return y.coerceIn(top, bottom).toInt()
}
