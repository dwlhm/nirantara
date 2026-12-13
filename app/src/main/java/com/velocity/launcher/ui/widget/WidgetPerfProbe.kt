package com.velocity.launcher.ui.widget

import android.appwidget.AppWidgetHostView
import android.graphics.Rect
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.ViewTreeObserver
import com.velocity.launcher.data.WidgetPerfRecord
import java.util.Locale

/**
 * Decides whether a hosted widget is expensive enough to be paused while the launcher is idle.
 *
 * A widget is only a candidate when it keeps waking the window on its own (a redraw rate at or above
 * [MIN_REDRAW_RATE_HZ]) *and* those redraws miss the frame budget ([MIN_OVER_BUDGET_RATIO] of them
 * over budget). Either signal alone is harmless: a clock can tick within budget, and one heavy frame
 * per window is noise. [MIN_SAMPLES] is a floor rather than a target, because a verdict taken from a
 * handful of frames would condemn a widget that simply was not scrolling past.
 */
object WidgetPerfVerdict {

    /** Frames the verdict needs before it is willing to call anything a hog. */
    const val MIN_SAMPLES = 12

    /** Redraw rate a widget must sustain on its own, with nothing on screen moving. */
    const val MIN_REDRAW_RATE_HZ = 0.8f

    /** Share of those redraws that miss the frame budget. */
    const val MIN_OVER_BUDGET_RATIO = 0.5f

    fun evaluate(
        sampleCount: Int,
        redrawRateHz: Float,
        overBudgetRatio: Float,
        refreshPeriodMs: Float,
        avgCostMs: Float = 0f,
        appWidgetId: Int = NO_APP_WIDGET_ID,
        providerPackage: String = "",
        probedAtMs: Long = 0L
    ): WidgetPerfRecord = WidgetPerfRecord(
        appWidgetId = appWidgetId,
        providerPackage = providerPackage,
        isHog = sampleCount >= MIN_SAMPLES &&
            redrawRateHz >= MIN_REDRAW_RATE_HZ &&
            overBudgetRatio >= MIN_OVER_BUDGET_RATIO,
        redrawRateHz = redrawRateHz,
        avgCostMs = avgCostMs,
        overBudgetRatio = overBudgetRatio,
        sampleCount = sampleCount,
        refreshPeriodMs = refreshPeriodMs,
        probedAtMs = probedAtMs
    )

    const val NO_APP_WIDGET_ID = -1
}

/**
 * Measures the wall-clock cost of one draw pass for [view].
 *
 * Two timestamps come out of this listener and only one of them is a real measurement. The
 * `OnPreDrawListener`/`OnDrawListener` pair brackets a point inside the traversal, not the traversal
 * itself: on this platform `OnPreDrawListener` fires after measure and layout, and the observer's
 * draw notification is dispatched at the start of the window's draw pass, so the delta between the
 * two describes the gap between two callbacks and not the frame's cost. A widget that spends thirty
 * milliseconds drawing measures 0.075 ms that way.
 *
 * The cost therefore comes from [WidgetFrameWorkSource] - the host view times its own measure, layout
 * and draw - and the callback is posted rather than taken inline, which is what makes that work
 * visible at all: the post runs after the traversal has finished, so the drained work is the frame's
 * whole widget cost and not the part that happened before the draw notification. Views that cannot
 * report their own work keep the old delta, which is the best number available for them.
 *
 * The listener is registered once per view tree and never reports activity to [WidgetIdleGate]: the
 * probe must not be able to keep the launcher awake by observing it.
 *
 * The callback is posted rather than invoked inline. The listeners themselves run inside the draw
 * dispatch, and `ViewTreeObserver` throws on any attempt to add or remove an `OnDrawListener` from
 * there, so a verdict that started or stopped another listener mid-draw would take the process down.
 * Timestamps are taken before posting, so the measurement is unaffected.
 */
class WidgetFrameCostListener(
    private val view: View,
    private val onFrame: (preDrawNanos: Long, costNanos: Long) -> Unit
) : ViewTreeObserver.OnPreDrawListener, ViewTreeObserver.OnDrawListener {

    private val workSource = view as? WidgetFrameWorkSource

    private var observer: ViewTreeObserver? = null
    private var preDrawNanos: Long = 0L

    fun attach() {
        if (observer != null) return
        val viewTreeObserver = view.viewTreeObserver
        if (!viewTreeObserver.isAlive) return
        observer = viewTreeObserver
        viewTreeObserver.addOnPreDrawListener(this)
        viewTreeObserver.addOnDrawListener(this)
    }

    fun detach() {
        val attached = observer
        observer = null
        preDrawNanos = 0L
        if (attached != null && attached.isAlive) {
            attached.removeOnPreDrawListener(this)
            attached.removeOnDrawListener(this)
        }
    }

    override fun onPreDraw(): Boolean {
        preDrawNanos = System.nanoTime()
        return true
    }

    override fun onDraw() {
        val preDraw = preDrawNanos
        if (preDraw == 0L) return
        preDrawNanos = 0L
        view.post { onFrame(preDraw, frameCostNanos(preDraw)) }
    }

    /**
     * The cost of the frame that has just finished, in nanoseconds.
     *
     * The drain has to happen here rather than in [onDraw]: a frame that is never drained would have
     * its work handed to whichever frame happened to be sampled next.
     */
    private fun frameCostNanos(preDrawNanos: Long): Long {
        val source = workSource ?: return System.nanoTime() - preDrawNanos
        return source.drainFrameWorkNanos()
    }
}

/**
 * One-shot runtime probe that classifies a hosted widget as a performance hog.
 *
 * The window it samples is deliberately restricted to frames the launcher itself asked for: while the
 * user scrolls, flicks the wave rail or has a sheet open, every frame is expensive for reasons that
 * have nothing to do with the widget, and measuring there would blame widgets for the launcher's own
 * work. For the same reason a frame is only counted when the widget is genuinely on screen - an
 * off-screen host view that a provider still ticks is invisible to the user and to the frame budget
 * alike.
 *
 * The per-frame cost comes from the host view rather than from the window's own callbacks; see
 * [WidgetFrameCostListener] for why the window cannot supply it.
 *
 * Sampling restarts from scratch whenever those preconditions stop holding, so the verdict describes
 * one continuous idle stretch instead of a mixture of idle and interaction.
 */
class WidgetPerfProbe(
    private val appWidgetId: Int,
    private val hostView: AppWidgetHostView,
    private val providerPackage: String,
    private val refreshPeriodMs: Float,
    private val isQuiescent: () -> Boolean,
    private val onVerdict: (WidgetPerfRecord) -> Unit,
    private val nowMs: () -> Long = { SystemClock.elapsedRealtime() }
) {

    private val visibleRect = Rect()

    private var windowStartNanos: Long = 0L
    private var sampleCount: Int = 0
    private var overBudgetCount: Int = 0
    private var costSumMs: Double = 0.0
    private var reported: Boolean = false
    private var running: Boolean = false

    private val frameCostListener = WidgetFrameCostListener(hostView) { preDrawNanos, costNanos ->
        onFrame(preDrawNanos, costNanos)
    }

    fun start() {
        if (running || reported) return
        running = true
        frameCostListener.attach()
    }

    fun stop() {
        running = false
        frameCostListener.detach()
        resetWindow()
    }

    private fun onFrame(preDrawNanos: Long, costNanos: Long) {
        if (reported) return
        if (!isEligibleFrame()) {
            resetWindow()
            return
        }
        if (sampleCount == 0) {
            windowStartNanos = preDrawNanos
        }
        sampleCount++
        val costMs = costNanos / NANOS_PER_MILLI
        costSumMs += costMs
        if (costMs > refreshPeriodMs) {
            overBudgetCount++
        }
        val windowMs = (preDrawNanos - windowStartNanos) / NANOS_PER_MILLI
        if (sampleCount >= WidgetPerfVerdict.MIN_SAMPLES && windowMs >= PROBE_WINDOW_MS) {
            report(windowMs)
        }
    }

    private fun isEligibleFrame(): Boolean {
        if (!isQuiescent()) return false
        if (!hostView.isShown) return false
        return hostView.getGlobalVisibleRect(visibleRect)
    }

    private fun resetWindow() {
        windowStartNanos = 0L
        sampleCount = 0
        overBudgetCount = 0
        costSumMs = 0.0
    }

    private fun report(windowMs: Float) {
        reported = true
        running = false
        frameCostListener.detach()

        val redrawRateHz = if (windowMs > 0f) sampleCount * 1000f / windowMs else 0f
        val overBudgetRatio = if (sampleCount > 0) overBudgetCount.toFloat() / sampleCount else 0f
        val avgCostMs = if (sampleCount > 0) (costSumMs / sampleCount).toFloat() else 0f
        val record = WidgetPerfVerdict.evaluate(
            sampleCount = sampleCount,
            redrawRateHz = redrawRateHz,
            overBudgetRatio = overBudgetRatio,
            refreshPeriodMs = refreshPeriodMs,
            avgCostMs = avgCostMs,
            appWidgetId = appWidgetId,
            providerPackage = providerPackage,
            probedAtMs = nowMs()
        )
        Log.i(
            TAG,
            String.format(
                Locale.US,
                "probe verdict: widget=%d pkg=%s hog=%s rate=%.2fHz avgCost=%.1fms overBudget=%.2f samples=%d windowMs=%.0f budgetMs=%.1f",
                record.appWidgetId,
                record.providerPackage,
                record.isHog,
                record.redrawRateHz,
                record.avgCostMs,
                record.overBudgetRatio,
                record.sampleCount,
                windowMs,
                refreshPeriodMs
            )
        )
        onVerdict(record)
    }

    companion object {
        private const val TAG = "WidgetPerfProbe"
        private const val PROBE_WINDOW_MS = 4000f
        private const val NANOS_PER_MILLI = 1_000_000f
    }
}