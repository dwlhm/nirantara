package com.velocity.launcher.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Debug-only performance overlay seam.
 *
 * The implementation lives in the `debug` source set and is installed at process
 * start by an auto-initialization provider. In release builds no provider is
 * declared, so [PerfOverlayDelegate.api] stays null and every cost on the launcher
 * side is a single null check.
 */
interface PerfOverlay {

    /** Whether the heads-up display is currently on screen. */
    val isVisible: Boolean

    /** Flips the heads-up display. */
    fun toggle()

    /**
     * Builds the modifier that recognizes the multi-finger toggle tap.
     *
     * The returned modifier never consumes pointer events, so single-finger
     * scrolling, taps and widget drag gestures keep working unchanged.
     */
    fun toggleGestureModifier(): Modifier

    /** Renders the heads-up display, or nothing while [isVisible] is false. */
    @Composable
    fun Render()
}

/** Holds the active [PerfOverlay], installed only by the `debug` source set. */
object PerfOverlayDelegate {

    /**
     * The installed overlay, or null in release builds.
     *
     * Written once from [android.content.ContentProvider.onCreate] before any
     * activity exists, then read from composition.
     */
    @Volatile
    var api: PerfOverlay? = null
}
