package com.velocity.launcher.debug.perf

import android.app.Activity
import android.graphics.Color
import android.view.Window
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.velocity.launcher.util.PerfOverlay
import com.velocity.launcher.util.findActivity
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.math.max

/**
 * Debug-only heads-up display of [FrameStatsCollector] diagnostics.
 *
 * The overlay collects nothing itself: it owns the collector for as long as it is
 * visible, so hiding it detaches the frame listener and releases the sampling thread.
 *
 * It deliberately renders inside the launcher's own composition rather than in a
 * window of its own. A separate window was the obvious isolation and it was wrong on
 * this device: a dialog window owned by the launcher swallows every touch outside its
 * own bounds, so the launcher stopped responding anywhere except the system bars. The
 * container here is a plain, fixed-width, non-interactive box, which is also what
 * keeps a snapshot publish from re-measuring the launcher: the readout is the same
 * size whatever it prints, so no measure reaches the launcher's root and no widget
 * child display list is re-recorded.
 */
@Composable
fun DebugPerfOverlay(modifier: Modifier = Modifier) {
    if (!DebugPerfOverlayHost.isVisible) return

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() } ?: return

    Box(modifier = modifier.fillMaxSize()) {
        // The launcher draws edge to edge, so the readout has to add the status-bar
        // inset itself. Without it the first row sits underneath the clock and the
        // status-bar icons instead of below them.
        PerfHudContent(
            activity.window,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
        )
    }
}

/**
 * The readout itself, sized so that its contents can never re-measure the launcher.
 *
 * Every value it shows comes from a snapshot published at most every
 * [FrameStatsCollector] tick, and a snapshot that renders to the same strings as the
 * one before it produces no recomposition and therefore no frame, so an idle launcher
 * costs the readout nothing at all.
 */
@Composable
private fun PerfHudContent(window: Window, modifier: Modifier = Modifier) {
    val collector = remember(window) { FrameStatsCollector(window) }
    DisposableEffect(collector) {
        collector.start()
        onDispose { collector.stop() }
    }

    var expanded by remember { mutableStateOf(false) }
    // PSS costs a binder call into system_server, so it is only paid for while the
    // extra rows that show it are on screen; the readout is asked for a fresh
    // snapshot because the sampler may be an idle interval away from its next tick.
    LaunchedEffect(expanded) {
        collector.setPssSamplingEnabled(expanded)
        collector.requestSnapshot()
    }

    val snapshot by collector.snapshots.collectAsState()

    Column(
        modifier = modifier
            // A fixed width is what stops a changed digit count from re-measuring the
            // readout: a measure that reaches the launcher's root re-measures the whole
            // Compose tree and re-records every widget child's display list, which is
            // how a four-line readout once became the most expensive thing on screen.
            .width(HUD_WIDTH)
            .padding(HUD_MARGIN)
            .background(ComposeColor.Black.copy(alpha = BACKGROUND_ALPHA), RoundedCornerShape(HUD_CORNER))
            .clickable { expanded = !expanded }
            .padding(HUD_INNER_PADDING),
        verticalArrangement = Arrangement.spacedBy(1.dp),
        horizontalAlignment = Alignment.End
    ) {
        Text(
            text = formatHeader(snapshot),
            color = ACCENT,
            fontFamily = FontFamily.Monospace,
            fontSize = HUD_TEXT_SIZE,
            lineHeight = HUD_LINE_HEIGHT
        )
        Text(
            text = formatFrameRow(snapshot),
            color = FOREGROUND,
            fontFamily = FontFamily.Monospace,
            fontSize = HUD_TEXT_SIZE,
            lineHeight = HUD_LINE_HEIGHT
        )
        Text(
            text = formatJankRow(snapshot),
            color = jankColor(snapshot),
            fontFamily = FontFamily.Monospace,
            fontSize = HUD_TEXT_SIZE,
            lineHeight = HUD_LINE_HEIGHT
        )
        Text(
            text = formatResourceRow(snapshot),
            color = FOREGROUND,
            fontFamily = FontFamily.Monospace,
            fontSize = HUD_TEXT_SIZE,
            lineHeight = HUD_LINE_HEIGHT
        )
        if (expanded) {
            Text(
                text = formatPhaseRow(snapshot),
                color = FOREGROUND,
                fontFamily = FontFamily.Monospace,
                fontSize = HUD_TEXT_SIZE,
                lineHeight = HUD_LINE_HEIGHT
            )
            Text(
                text = formatPssRow(snapshot),
                color = FOREGROUND,
                fontFamily = FontFamily.Monospace,
                fontSize = HUD_TEXT_SIZE,
                lineHeight = HUD_LINE_HEIGHT
            )
        }
    }
}

/** Installs [DebugPerfOverlay] as the process-wide [PerfOverlay]. */
object DebugPerfOverlayHost : PerfOverlay {

    /**
     * Off until the three-finger gesture asks for it.
     *
     * The readout is not free: every snapshot it publishes invalidates four text
     * nodes and therefore draws a frame, so a permanently visible HUD measures a
     * launcher that is never idle. Toggling it off detaches the frame listener and
     * the sampling thread entirely, which is what makes a clean measurement possible.
     */
    private val visible = mutableStateOf(false)

    override val isVisible: Boolean
        get() = visible.value

    override fun toggle() {
        visible.value = !visible.value
    }

    @Composable
    override fun Render() {
        DebugPerfOverlay()
    }

    override fun toggleGestureModifier(): Modifier = Modifier.pointerInput(this) {
        detectMultiFingerTap(TOGGLE_POINTER_COUNT) { toggle() }
    }

    /**
     * Fires [onTap] when [pointerCount] fingers touch down, stay within the touch
     * slop and lift again before the timeout.
     *
     * The gesture is detected on [PointerEventPass.Initial] and never consumes a
     * change, so it observes pointers that the list, the scrollbar and the widget
     * host are about to handle without taking any of them away.
     */
    private suspend fun PointerInputScope.detectMultiFingerTap(pointerCount: Int, onTap: () -> Unit) {
        awaitEachGesture {
            var pointersDown = 0
            var peakPointers = 0
            var maxTravelPx = 0f

            // Every pointer of the opening event is counted, so fingers that land
            // within the same frame are seen as one gesture.
            val liftedBeforeTimeout = withTimeoutOrNull(TOGGLE_GESTURE_TIMEOUT_MS) {
                while (peakPointers == 0 || pointersDown > 0) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    for (change in event.changes) {
                        maxTravelPx = max(maxTravelPx, change.positionChange().getDistance())
                        if (change.changedToDownIgnoreConsumed()) pointersDown++
                        if (change.changedToUpIgnoreConsumed()) pointersDown--
                    }
                    peakPointers = max(peakPointers, pointersDown)
                }
                true
            }

            if (liftedBeforeTimeout == true &&
                peakPointers >= pointerCount &&
                maxTravelPx <= viewConfiguration.touchSlop
            ) {
                onTap()
            }
        }
    }
}

private const val TOGGLE_POINTER_COUNT = 3
private const val TOGGLE_GESTURE_TIMEOUT_MS = 400L


/**
 * Width of the readout, wide enough for the longest row at [HUD_TEXT_SIZE].
 *
 * It is a constant rather than a wrap so that the overlay's window keeps one size for
 * its whole life and a changing number cannot resize it.
 */
private val HUD_WIDTH = 256.dp
private val HUD_MARGIN = 6.dp
private val HUD_INNER_PADDING = 6.dp
private val HUD_CORNER = 6.dp
private val HUD_TEXT_SIZE = 10.sp
private val HUD_LINE_HEIGHT = 12.sp
private const val BACKGROUND_ALPHA = 0.55f

private val ACCENT = ComposeColor(0xFF8BE9FD)
private val FOREGROUND = ComposeColor(0xFFE6E6E6)
private val WARNING = ComposeColor(0xFFFFB74D)
private val CRITICAL = ComposeColor(0xFFFF5252)

private fun formatHeader(snapshot: PerfSnapshot): String {
    val refreshHz = if (snapshot.refreshRateHz > 0f) String.format(Locale.US, "%.0f", snapshot.refreshRateHz) else "--"
    val fps = if (snapshot.hasFrameSamples) String.format(Locale.US, "%.1f", snapshot.framesPerSecond) else "--"
    return "fps $fps  ${refreshHz}Hz  cpu ${formatPercent(snapshot.cpuPercent)}"
}

private fun formatFrameRow(snapshot: PerfSnapshot): String {
    if (!snapshot.hasFrameSamples) return "frame  --"
    return String.format(
        Locale.US,
        "frame avg %5.1f p95 %5.1f max %5.1f ms",
        snapshot.averageFrameMs,
        snapshot.p95FrameMs,
        snapshot.maxFrameMs
    )
}

/**
 * Jank, drops and deadline misses over the window.
 *
 * An empty window prints real zeros rather than placeholders: the launcher dropped
 * nothing and missed no deadline while it was idle, and that is exactly the reading
 * that tells idle apart from unmeasured.
 */
private fun formatJankRow(snapshot: PerfSnapshot): String = String.format(
    Locale.US,
    "jank %4.1f%%  drop %3d  miss %3d",
    snapshot.jankPercent,
    snapshot.droppedFrames,
    snapshot.deadlineMisses
)

private fun formatResourceRow(snapshot: PerfSnapshot): String {
    val rssBytes = snapshot.rssKiloBytes * BYTES_PER_KIBIBYTE
    return "java ${formatMebibytes(snapshot.javaHeapUsedBytes)}/${formatMebibytes(snapshot.javaHeapMaxBytes)}" +
        "  native ${formatMebibytes(snapshot.nativeHeapAllocatedBytes)}" +
        "  rss ${formatMebibytes(rssBytes)}"
}

private fun formatPssRow(snapshot: PerfSnapshot): String {
    val pssBytes = if (snapshot.pssKiloBytes < 0L) -1L else snapshot.pssKiloBytes * BYTES_PER_KIBIBYTE
    return "pss ${formatMebibytes(pssBytes)}"
}

private fun formatPhaseRow(snapshot: PerfSnapshot): String {
    if (!snapshot.hasFrameSamples) return "phases --"
    val phases = snapshot.phaseAverages.joinToString("  ") { average ->
        "${average.phase.label} ${String.format(Locale.US, "%.1f", average.averageMs)}"
    }
    return "phases $phases"
}

private fun jankColor(snapshot: PerfSnapshot): ComposeColor = when {
    snapshot.jankPercent >= JANK_CRITICAL_PERCENT -> CRITICAL
    snapshot.jankPercent >= JANK_WARNING_PERCENT -> WARNING
    else -> FOREGROUND
}

private fun formatPercent(value: Float): String = String.format(Locale.US, "%5.1f%%", value)

private fun formatMebibytes(bytes: Long): String =
    if (bytes < 0L) "--" else String.format(Locale.US, "%.1fM", bytes / BYTES_PER_MEBIBYTE)

private const val JANK_WARNING_PERCENT = 5f
private const val JANK_CRITICAL_PERCENT = 15f
private const val BYTES_PER_MEBIBYTE = 1024.0f * 1024.0f
private const val BYTES_PER_KIBIBYTE = 1024L