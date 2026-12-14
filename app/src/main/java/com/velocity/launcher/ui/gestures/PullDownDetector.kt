package com.velocity.launcher.ui.gestures

import kotlin.math.abs

/**
 * Turns a downward pull on a list that is already at its top into one "pulled down" signal per
 * gesture, once the pull passes [thresholdPx] and is mostly vertical (a sideways row swipe that
 * drifts down never fires). Upward movement takes back pull, so a finger that wanders down and
 * back up does not fire; [reset] starts the next gesture. A gesture that began while the list was
 * not at its top is never armed: a drag from mid-list that reaches the top and keeps pulling is a
 * scroll, not a pull.
 */
class PullDownDetector(private val thresholdPx: Float) {
    private var pulled = 0f
    private var sideways = 0f
    private var fired = false
    private var armed = true

    /** Feeds one pointer move while the list is at its top (positive dy = finger moving down). */
    fun onDrag(dx: Float, dy: Float): Boolean {
        if (!armed || fired) return false
        pulled = (pulled + dy).coerceAtLeast(0f)
        sideways += dx
        if (pulled >= thresholdPx && abs(sideways) < pulled) {
            fired = true
            return true
        }
        return false
    }

    /** Starts a gesture; [armed] is whether the list was at its top when the finger went down. */
    fun reset(armed: Boolean = true) {
        pulled = 0f
        sideways = 0f
        fired = false
        this.armed = armed
    }
}
