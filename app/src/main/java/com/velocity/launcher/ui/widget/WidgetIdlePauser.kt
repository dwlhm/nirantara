package com.velocity.launcher.ui.widget

import android.app.Activity
import android.appwidget.AppWidgetHostView
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.View
import com.velocity.launcher.data.PreferencesManager
import com.velocity.launcher.data.WidgetPerfRecord

/**
 * Pauses the widgets that were measured as performance hogs, but only while the launcher is idle.
 *
 * The pause is `View.INVISIBLE` rather than removal from the parent. The Compose slot that hosts a
 * widget has a fixed height, so hiding a view in place costs nothing, while removing and re-adding it
 * would force a re-layout of the whole row on every single resume. `AppWidgetHostView` has no
 * "stop running" call in the public SDK, so visibility is the only lever available.
 *
 * Resuming happens from a touch listener on the window's decor view rather than from the composition.
 * `ViewGroup.dispatchTouchEvent` runs its own `OnTouchListener` before it walks its children, so a tap
 * that targets a paused widget finds it visible again; by the time a Compose-side handler could run,
 * the hit test has already been made against an invisible view and the tap would be swallowed.
 */
class WidgetIdlePauser(
    private val gate: WidgetIdleGate,
    private val preferencesManager: PreferencesManager,
    private val nowMs: () -> Long = { SystemClock.elapsedRealtime() }
) {

    private class WidgetEntry(
        val appWidgetId: Int,
        val view: AppWidgetHostView,
        var hog: Boolean
    ) {
        var probe: WidgetPerfProbe? = null
        var monitor: WidgetFrameCostListener? = null
        var overBudgetWhileIdle: Int = 0
        var inViewport: Boolean = false
    }

    private val entries = mutableMapOf<Int, WidgetEntry>()
    private var viewportWidgetIds: Set<Int> = emptySet()
    private val handler = Handler(Looper.getMainLooper())

    private var decorView: View? = null
    private var refreshPeriodMs: Float = DEFAULT_REFRESH_PERIOD_MS
    private var sampling: Boolean = false
    private var lastUpgradeSampleMs: Long = 0L

    /**
     * Registers a freshly bound host view and, when nothing is known about that widget yet, starts the
     * one-shot probe that decides whether it is a hog.
     */
    fun register(appWidgetId: Int, view: AppWidgetHostView, providerPackage: String) {
        val existing = entries[appWidgetId]
        if (existing != null && existing.view === view) {
            existing.inViewport = appWidgetId in viewportWidgetIds
            if (existing.hog && existing.view.visibility == View.INVISIBLE && existing.inViewport) {
                existing.view.visibility = View.VISIBLE
            }
            return
        }
        if (existing != null) {
            stopTracking(existing)
            entries.remove(appWidgetId)
        }

        val stored = preferencesManager.getWidgetPerfRecord(appWidgetId)
        val entry = WidgetEntry(appWidgetId, view, hog = stored?.isHog == true)
        entry.inViewport = appWidgetId in viewportWidgetIds
        entries[appWidgetId] = entry

        // A host view can be handed back by the view cache while the pauser still considers it
        // paused, so registration is also the moment that stale decision is dropped.
        view.visibility = View.VISIBLE
        if (entry.hog) {
            // Hanya pause jika gate quiescent DAN widget di luar viewport
            if (gate.quiescent.value && !entry.inViewport) {
                pause(entry)
            }
            return
        }

        if (stored == null) {
            entry.probe = WidgetPerfProbe(
                appWidgetId = appWidgetId,
                hostView = view,
                providerPackage = providerPackage,
                refreshPeriodMs = refreshPeriodMs,
                isQuiescent = { gate.quiescent.value },
                onVerdict = { record -> onVerdict(entry, record) },
                nowMs = nowMs
            ).also { it.start() }
        } else {
            startUpgradeMonitor(entry)
        }
    }

    /** Drops the registry entry for [view], restoring it to its normal visible state first. */
    fun unregister(view: AppWidgetHostView) {
        val match = entries.entries.firstOrNull { it.value.view === view } ?: return
        stopTracking(match.value)
        entries.remove(match.key)
        // Without this a host view that is evicted from the cache while paused and later reused
        // would come back invisible, with nothing left to resume it.
        view.visibility = View.VISIBLE
    }

    /**
     * Feeds a pointer-activity signal into the gate and brings every widget back.
     *
     * Both halves are required. Reporting the activity is what keeps the gate from re-pausing, and
     * restoring immediately is what keeps the gesture that is happening right now from being drawn
     * against an invisible view.
     */
    fun notePointerActivity() {
        resumeAll()
        gate.notePointerActivity()
    }

    fun setScrollActive(active: Boolean) {
        if (active) resumeAll()
        gate.setScrollActive(active)
    }

    fun setWaveDragging(dragging: Boolean) {
        if (dragging) resumeAll()
        gate.setWaveDragging(dragging)
    }

    /** A modal sheet already covers the widgets, so blocking UI only has to end quiescence. */
    fun setBlockingUi(blocking: Boolean) {
        gate.setBlockingUi(blocking)
    }

    /** Restores every paused widget and holds quiescence off while the launcher settles again. */
    fun onResumedFromBackground() {
        gate.noteResumedFromBackground()
        resumeAll()
    }

    /**
     * Binds the pauser to [activity]'s window: reads the display's frame budget and installs the
     * pre-dispatch resume listener.
     */
    fun attachToWindow(activity: Activity) {
        refreshPeriodMs = readRefreshPeriodMs(activity)
        val decor = activity.window?.decorView
        if (decor != null) {
            decor.setOnTouchListener { _, _ ->
                onUserInteraction()
                false
            }
            decorView = decor
        }
        if (!sampling) {
            sampling = true
            handler.post(ticker)
        }
    }

    /** Detaches the window listener and restores every widget this pauser paused. */
    fun release() {
        sampling = false
        handler.removeCallbacks(ticker)
        decorView?.setOnTouchListener(null)
        decorView = null
        entries.values.forEach { entry ->
            stopTracking(entry)
            entry.view.visibility = View.VISIBLE
        }
        entries.clear()
        WidgetIdlePausers.remove(this)
    }

    private fun onUserInteraction() {
        notePointerActivity()
    }

    private fun resumeAll() {
        entries.values.forEach { it.view.visibility = View.VISIBLE }
    }

    fun setViewportWidgets(widgetIds: Set<Int>) {
        val previousViewport = viewportWidgetIds
        viewportWidgetIds = widgetIds
        entries.values.forEach { entry ->
            val wasInViewport = entry.inViewport
            val isInViewport = entry.appWidgetId in widgetIds
            entry.inViewport = isInViewport
            if (!wasInViewport && isInViewport) {
                // Widget masuk viewport: selalu tampilkan kembali jika sedang invisible
                if (entry.view.visibility == View.INVISIBLE) {
                    entry.view.visibility = View.VISIBLE
                }
            } else if (wasInViewport && !isInViewport) {
                // Widget keluar viewport: pause jika sedang quiescent atau jika widget adalah hog
                if (gate.quiescent.value || entry.hog) {
                    pause(entry)
                }
            }
        }
    }

    private fun pauseHogs() {
        entries.values.forEach { entry ->
            // Pause semua widget yang di luar viewport, bukan hanya yang hog
            if (!entry.inViewport) {
                pause(entry)
            }
        }
    }

    private fun pause(entry: WidgetEntry) {
        if (entry.view.visibility != View.INVISIBLE) {
            entry.view.visibility = View.INVISIBLE
        }
    }

    private fun onVerdict(entry: WidgetEntry, record: WidgetPerfRecord) {
        entry.probe = null
        entry.hog = record.isHog
        preferencesManager.saveWidgetPerfRecord(record)
        if (record.isHog) {
            if (gate.quiescent.value) pause(entry)
        } else {
            startUpgradeMonitor(entry)
        }
    }

    /**
     * Keeps watching a widget that already has a verdict.
     *
     * The probe only measures the first idle stretch, but a countdown that was quiet then can start
     * spinning later - a prayer time arriving, say. A handful of over-budget frames while idle is
     * enough evidence for that, and far cheaper than re-running a full window every time.
     */
    private fun startUpgradeMonitor(entry: WidgetEntry) {
        if (entry.monitor != null) return
        entry.overBudgetWhileIdle = 0
        entry.monitor = WidgetFrameCostListener(entry.view) { _, costNanos ->
            if (!gate.quiescent.value) return@WidgetFrameCostListener
            if (costNanos / NANOS_PER_MILLI <= refreshPeriodMs) return@WidgetFrameCostListener
            entry.overBudgetWhileIdle++
            if (entry.overBudgetWhileIdle >= UPGRADE_OVER_BUDGET_FRAMES) {
                upgrade(entry)
            }
        }.also { it.attach() }
    }

    private fun upgrade(entry: WidgetEntry) {
        entry.monitor?.detach()
        entry.monitor = null
        entry.overBudgetWhileIdle = 0
        entry.hog = true
        val record = preferencesManager.getWidgetPerfRecord(entry.appWidgetId)
            ?.copy(isHog = true, probedAtMs = nowMs())
            ?: WidgetPerfRecord(
                appWidgetId = entry.appWidgetId,
                providerPackage = "",
                isHog = true,
                redrawRateHz = 0f,
                avgCostMs = 0f,
                overBudgetRatio = 0f,
                sampleCount = 0,
                refreshPeriodMs = refreshPeriodMs,
                probedAtMs = nowMs()
            )
        preferencesManager.saveWidgetPerfRecord(record)
        Log.i(TAG, "upgrade: widget=${entry.appWidgetId} pkg=${record.providerPackage} became hog while idle")
        if (gate.quiescent.value) {
            pause(entry)
        }
    }

    private fun stopTracking(entry: WidgetEntry) {
        entry.probe?.stop()
        entry.probe = null
        entry.monitor?.detach()
        entry.monitor = null
    }

    private val ticker = object : Runnable {
        override fun run() {
            if (!sampling) return
            gate.tick()
            if (gate.quiescent.value) {
                pauseHogs()
                sampleUpgrades()
            }
            handler.postDelayed(this, WidgetIdleGate.RECHECK_INTERVAL_MS)
        }
    }

    private fun sampleUpgrades() {
        val now = nowMs()
        if (now - lastUpgradeSampleMs < UPGRADE_SAMPLE_INTERVAL_MS) return
        lastUpgradeSampleMs = now
        entries.values.forEach { entry ->
            if (!entry.hog && entry.monitor == null && entry.probe == null) {
                // The view was registered from the cache while idle and never got a probe; treat it
                // as unknown rather than letting it sit unmeasured forever.
                startUpgradeMonitor(entry)
            }
        }
    }

    companion object {
        private const val TAG = "WidgetIdlePauser"

        /** Over-budget frames seen while idle before a known-good widget is upgraded to a hog. */
        const val UPGRADE_OVER_BUDGET_FRAMES = 3

        /** How often the idle upgrade counters are looked at. */
        const val UPGRADE_SAMPLE_INTERVAL_MS = 1000L

        /** Used before a window is attached, so a probe started early is not judged against 0 ms. */
        private const val DEFAULT_REFRESH_PERIOD_MS = 16.667f
        private const val DEFAULT_REFRESH_RATE_HZ = 60f
        private const val MIN_PLAUSIBLE_REFRESH_RATE_HZ = 24f
        private const val NANOS_PER_MILLI = 1_000_000f

        /**
         * Reads the frame budget from the display rather than assuming 60 Hz. A display that reports
         * 0 Hz (or one that has gone away) must not turn the over-budget test into "every frame is
         * dropped", so implausible readings fall back to a sane default.
         */
        @Suppress("DEPRECATION")
        fun readRefreshPeriodMs(activity: Activity?): Float {
            val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity?.display ?: activity?.windowManager?.defaultDisplay
            } else {
                activity?.windowManager?.defaultDisplay
            }
            val reportedHz = display?.refreshRate ?: 0f
            val refreshRateHz = if (reportedHz >= MIN_PLAUSIBLE_REFRESH_RATE_HZ) {
                reportedHz
            } else {
                DEFAULT_REFRESH_RATE_HZ
            }
            return 1000f / refreshRateHz
        }
    }
}

/**
 * Holder for the single [WidgetIdlePauser].
 *
 * The pauser belongs to the Activity - it pauses host views cached with that Activity's Context and
 * listens on that Activity's window - but the host views that need it are created deep inside the
 * composition and inside the view cache. Publishing the one instance here keeps those call sites from
 * having to thread a parameter through every widget call site.
 */
object WidgetIdlePausers {
    @Volatile
    private var instance: WidgetIdlePauser? = null

    fun current(): WidgetIdlePauser? = instance

    fun install(pauser: WidgetIdlePauser) {
        instance = pauser
    }

    fun remove(pauser: WidgetIdlePauser) {
        if (instance === pauser) instance = null
    }
}

/** Returns the pauser bound to [context]'s Activity, creating and installing it on first use. */
fun obtainWidgetIdlePauser(
    context: Context,
    preferencesManager: PreferencesManager
): WidgetIdlePauser? {
    val activity = context.findHostActivity() ?: return null
    val existing = WidgetIdlePausers.current()
    if (existing != null) {
        existing.attachToWindow(activity)
        return existing
    }
    return WidgetIdlePauser(WidgetIdleGate(), preferencesManager).also { pauser ->
        WidgetIdlePausers.install(pauser)
        pauser.attachToWindow(activity)
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}