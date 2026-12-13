package com.velocity.launcher.ui.gestures

import kotlin.math.abs

/**
 * Turns a downward pull on a list that is already at its top into one "pulled down" signal per
 * gesture, once the pull passes [thresholdPx] and is mostly vertical (a sideways row swipe that
 * drifts down never fires). Upward movement takes back pull, so a finger that wanders down and
 * back up does not fire; [reset] starts the next gesture.
 */
class PullDownDetector(private val thresholdPx: Float) {
    private var pulled = 0f
    private var sideways = 0f
    private var fired = false

    /** Feeds one pointer move while the list is at its top (positive dy = finger moving down). */
    fun onDrag(dx: Float, dy: Float): Boolean {
        if (fired) return false
        pulled = (pulled + dy).coerceAtLeast(0f)
        sideways += dx
        if (pulled >= thresholdPx && abs(sideways) < pulled) {
            fired = true
            return true
        }
        return false
    }

    fun reset() {
        pulled = 0f
        sideways = 0f
        fired = false
    }
}
