package com.velocity.launcher.debug.perf

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.system.Os
import android.system.OsConstants
import android.view.FrameMetrics
import android.view.Window
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.IOException
import kotlin.math.round

/**
 * Aggregates frame and process diagnostics for a single [Window].
 *
 * Threading contract: the `Window.OnFrameMetricsAvailableListener` is registered
 * with this collector's own background handler, so every metric read, every
 * aggregation and every process-memory query runs off the main thread. The only
 * main-thread work is the state write that Compose performs when it collects
 * [snapshots], which is throttled to [SNAPSHOT_INTERVAL_MS].
 *
 * Cost contract: aggregation is O(1) amortized and no per-tick query is expensive.
 * Frame samples live in a fixed-size [FrameWindow], and the diagnostics that cost
 * real time to obtain — the native heap size, which walks the allocator, and PSS,
 * which is a binder call into system_server that walks this process's page maps —
 * are sampled on their own, much slower cadence and cached in between. A HUD that
 * measures the launcher must not be what makes the launcher slow.
 */
class FrameStatsCollector(private val window: Window) {

    private val frameWindow = FrameWindow()

    /** Reused per frame so recording a sample allocates nothing. */
    private val phaseScratch = FloatArray(PHASES.size)

    private val cpuSamples = ArrayDeque<CpuSample>()

    private var handlerThread: HandlerThread? = null

    @Volatile
    private var handler: Handler? = null

    /** Whether the pending tick is the slow one, set and read on the handler thread. */
    @Volatile
    private var nextTickIsIdle = false
    private var lastCpuTimeMs = 0L
    private var lastSampleElapsedMs = 0L
    private var lastNativeHeapSampleMs = 0L
    private var cachedNativeAllocatedBytes = 0L
    private var cachedNativeHeapTotalBytes = 0L
    private var lastPssSampleMs = 0L
    private var cachedPssKiloBytes = PerfSnapshot.MEMORY_UNAVAILABLE

    @Volatile
    private var running = false

    /**
     * When the last snapshot was published, used to keep the promotion below from
     * becoming a feedback loop.
     */
    private var lastPublishElapsedMs = 0L

    /**
     * Whether the readout has been expanded, which is when the true PSS reading is
     * worth its binder call. It is the most expensive number on the screen and the
     * least useful at four ticks a second.
     */
    @Volatile
    private var pssSamplingEnabled = false

    /** Set from the main thread to have the sampler re-read PSS on its next tick. */
    @Volatile
    private var pssRefreshRequested = false

    @Volatile
    private var refreshRateHz = DEFAULT_REFRESH_RATE_HZ

    @Volatile
    private var refreshPeriodMs = DEFAULT_REFRESH_PERIOD_MS

    private val mutableSnapshots = MutableStateFlow(PerfSnapshot())

    /** Latest diagnostics, republished once per sampling interval. */
    val snapshots: StateFlow<PerfSnapshot> = mutableSnapshots.asStateFlow()

    private val frameListener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
        onFrameMetrics(metrics)
    }

    private val sampler = object : Runnable {
        override fun run() {
            if (!running) return
            val nowElapsedMs = SystemClock.elapsedRealtime()
            lastPublishElapsedMs = nowElapsedMs
            val snapshot = buildSnapshot(nowElapsedMs)
            // Republishing a snapshot that says exactly what the one on screen already
            // says costs a recomposition and a frame of the overlay's window for
            // nothing: an idle launcher drifts its heap and RSS counters by a few
            // kilobytes a tick, which would otherwise keep the window drawing four
            // times a second, forever, while the app is doing no work at all.
            if (snapshot != mutableSnapshots.value) {
                mutableSnapshots.value = snapshot
            }
            // While nothing has been drawn inside the frame window there are no frame
            // numbers to refresh, and sampling them four times a second would mostly
            // report the cost of the repaints themselves. The readout drops to a slow
            // heartbeat until the launcher draws again, which is what keeps an idle
            // launcher showing an idle HUD instead of a busy one.
            nextTickIsIdle = frameWindow.count == 0
            handler?.postDelayed(
                this,
                if (nextTickIsIdle) IDLE_SNAPSHOT_INTERVAL_MS else SNAPSHOT_INTERVAL_MS
            )
        }
    }

    /**
     * Pulls the pending idle tick forward when a frame arrives.
     *
     * Without this the readout would keep its idle cadence for up to
     * [IDLE_SNAPSHOT_INTERVAL_MS] after the launcher starts moving, which is the one
     * moment the numbers are worth watching. Both callbacks run on this collector's
     * own handler, so the pending tick can be rescheduled without a lock.
     */
    private fun promoteIdleTick() {
        if (!nextTickIsIdle) return
        // Promoting straight away is a feedback loop: publishing repaints the readout,
        // the readout's own repaint is a frame, and that frame promotes the next tick
        // again. Left unguarded the readout repaints the launcher several times per
        // second forever, and the numbers it shows are then mostly its own cost. The
        // floor below keeps a genuine wake-up fast without letting the readout feed
        // itself.
        if (SystemClock.elapsedRealtime() - lastPublishElapsedMs < MIN_PROMOTE_INTERVAL_MS) return
        nextTickIsIdle = false
        handler?.removeCallbacks(sampler)
        handler?.post(sampler)
    }

    /** Attaches the listener and starts sampling. Calling it twice is a no-op. */
    fun start() {
        if (running) return

        frameWindow.clear()
        cpuSamples.clear()
        refreshRateHz = readRefreshRateHz()
        refreshPeriodMs = 1000f / refreshRateHz
        lastCpuTimeMs = Process.getElapsedCpuTime()
        lastSampleElapsedMs = SystemClock.elapsedRealtime()
        // A zero timestamp means "never sampled", so the first tick after a start
        // takes fresh readings of everything that is otherwise cached.
        lastNativeHeapSampleMs = 0L
        lastPssSampleMs = 0L

        val thread = HandlerThread(HANDLER_THREAD_NAME).apply { start() }
        val threadHandler = Handler(thread.looper)
        handlerThread = thread
        handler = threadHandler
        running = true

        window.addOnFrameMetricsAvailableListener(frameListener, threadHandler)
        nextTickIsIdle = false
        threadHandler.post(sampler)
    }

    /** Detaches the listener and stops sampling, releasing the handler thread. */
    fun stop() {
        if (!running) return
        running = false

        window.removeOnFrameMetricsAvailableListener(frameListener)
        handler?.removeCallbacks(sampler)
        handlerThread?.quitSafely()
        handler = null
        handlerThread = null
    }

    /**
     * Turns the true PSS reading on or off.
     *
     * The reading is only taken while it is on and at most once per
     * [PSS_SAMPLE_INTERVAL_MS]; turning it back on asks the sampler for a fresh
     * reading, so expanding the readout never shows a value from before the toggle.
     */
    fun setPssSamplingEnabled(enabled: Boolean) {
        if (enabled == pssSamplingEnabled) return
        pssSamplingEnabled = enabled
        pssRefreshRequested = enabled
    }

    /**
     * Asks for a snapshot as soon as the sampler thread is free.
     *
     * The readout changes the moment the user taps it, and the sampler can be a whole
     * idle interval away from the next tick, so a change the user just made would
     * otherwise take up to [IDLE_SNAPSHOT_INTERVAL_MS] to show up.
     */
    fun requestSnapshot() {
        promoteIdleTick()
    }

    private fun onFrameMetrics(metrics: FrameMetrics) {
        // A negative TOTAL_DURATION means the platform reported no real frame time,
        // for example after a surface teardown. Such samples are excluded from every
        // statistic rather than being counted as an instant frame.
        val totalMs = metrics.getMetric(FrameMetrics.TOTAL_DURATION) / NANOS_PER_MILLI_FLOAT
        if (totalMs < 0f) return

        // VSYNC_TIMESTAMP is the vsync the frame was rendered for, on the same
        // monotonic timeline as System.nanoTime(), so it can stand in for the
        // timestamp when the platform omits it.
        val reportedPresentedNs = metrics.getMetric(FrameMetrics.VSYNC_TIMESTAMP)
        val presentedNs = if (reportedPresentedNs > 0L) reportedPresentedNs else System.nanoTime()

        for (index in PHASES.indices) {
            val phaseNs = metrics.getMetric(PHASES[index].metricId)
            phaseScratch[index] = if (phaseNs >= 0L) phaseNs / NANOS_PER_MILLI_FLOAT else UNKNOWN_PHASE_MS
        }

        frameWindow.add(
            presentedNs = presentedNs,
            totalMs = totalMs,
            flags = classify(metrics, totalMs, presentedNs),
            phaseMs = phaseScratch
        )
        promoteIdleTick()
    }

    /**
     * Classifies one frame.
     *
     * `FrameMetrics.DEADLINE` exists from API 31, so above that a missed refresh slot
     * is read from the platform's own deadline rather than inferred from the duration;
     * below it there is no deadline to read and the duration is the whole signal. The
     * decision itself, including why jank does not share the drop threshold, lives in
     * [frameFlagsOf] so it can be tested without a device.
     */
    private fun classify(metrics: FrameMetrics, totalMs: Float, presentedNs: Long): Int {
        val deadlineNs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            metrics.getMetric(FrameMetrics.DEADLINE)
        } else {
            0L
        }

        return frameFlagsOf(
            totalMs = totalMs,
            refreshPeriodMs = refreshPeriodMs,
            deadlineNs = deadlineNs,
            presentedNs = presentedNs,
        )
    }

    private fun buildSnapshot(nowElapsedMs: Long): PerfSnapshot {
        // The display can change refresh rate at runtime, so it is re-read per tick.
        refreshRateHz = readRefreshRateHz()
        refreshPeriodMs = 1000f / refreshRateHz

        val cpuTimeMs = Process.getElapsedCpuTime()
        val elapsedMs = nowElapsedMs - lastSampleElapsedMs
        if (elapsedMs > 0L) {
            cpuSamples.addLast(CpuSample(nowElapsedMs, cpuPercentOf(lastCpuTimeMs, cpuTimeMs, elapsedMs)))
        }
        lastCpuTimeMs = cpuTimeMs
        lastSampleElapsedMs = nowElapsedMs
        while (cpuSamples.isNotEmpty() && cpuSamples.first().atMs <= nowElapsedMs - CPU_SMOOTHING_MS) {
            cpuSamples.removeFirst()
        }
        val cpuPercent = cpuMovingAverage(cpuSamples, nowElapsedMs, CPU_SMOOTHING_MS)

        // mallinfo walks the allocator and this process reserves gigabytes of address
        // space, so a quarter-second cadence costs far more than the number is worth.
        if (nowElapsedMs - lastNativeHeapSampleMs >= NATIVE_HEAP_SAMPLE_INTERVAL_MS) {
            lastNativeHeapSampleMs = nowElapsedMs
            cachedNativeAllocatedBytes = Debug.getNativeHeapAllocatedSize()
            cachedNativeHeapTotalBytes = Debug.getNativeHeapSize()
        }

        // RSS is read from this process's own page table entry, which is cheap enough
        // for every tick; PSS is a binder call that walks every mapping and is only
        // paid for while the readout is expanded.
        val rssKiloBytes = readRssKiloBytes()
        val pssKiloBytes = samplePssKiloBytes(nowElapsedMs)

        // Frames are stamped on the vsync clock, which System.nanoTime() shares but
        // SystemClock.elapsedRealtime() does not: the latter stops during deep sleep,
        // so the window cutoff has to be taken from nanoTime as well.
        frameWindow.evictOlderThan(System.nanoTime() - FRAME_WINDOW_MS * NANOS_PER_MILLI)
        val frames = frameWindow.summarize()

        val runtime = Runtime.getRuntime()
        return PerfSnapshot(
            hasFrameSamples = frames.hasSamples,
            framesPerSecond = frames.framesPerSecond,
            refreshRateHz = refreshRateHz,
            averageFrameMs = frames.averageFrameMs,
            p95FrameMs = frames.p95FrameMs,
            maxFrameMs = frames.maxFrameMs,
            jankPercent = frames.jankPercent,
            droppedFrames = frames.droppedFrames,
            deadlineMisses = frames.deadlineMisses,
            cpuPercent = cpuPercent.atPercentResolution(),
            javaHeapUsedBytes = (runtime.totalMemory() - runtime.freeMemory()).atMebibyteResolution(),
            javaHeapMaxBytes = runtime.maxMemory().atMebibyteResolution(),
            nativeHeapAllocatedBytes = cachedNativeAllocatedBytes.atMebibyteResolution(),
            nativeHeapTotalBytes = cachedNativeHeapTotalBytes.atMebibyteResolution(),
            rssKiloBytes = rssKiloBytes.atMebibyteResolutionInKibibytes(),
            pssKiloBytes = pssKiloBytes,
            phaseAverages = frames.phaseAverages
        )
    }

    private fun samplePssKiloBytes(nowElapsedMs: Long): Long {
        if (!pssSamplingEnabled) return PerfSnapshot.MEMORY_UNAVAILABLE
        val due = pssRefreshRequested || nowElapsedMs - lastPssSampleMs >= PSS_SAMPLE_INTERVAL_MS
        if (due) {
            pssRefreshRequested = false
            lastPssSampleMs = nowElapsedMs
            cachedPssKiloBytes = readPssKiloBytes()
        }
        return cachedPssKiloBytes
    }

    @Suppress("DEPRECATION")
    private fun readRefreshRateHz(): Float {
        val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.context.display ?: window.windowManager.defaultDisplay
        } else {
            window.windowManager.defaultDisplay
        }
        val reportedHz = display?.refreshRate ?: 0f
        // A display that reports 0 Hz, or one that has gone away, must not turn the
        // pre-API-31 drop heuristic into "every frame is dropped".
        return if (reportedHz >= MIN_PLAUSIBLE_REFRESH_RATE_HZ) reportedHz else DEFAULT_REFRESH_RATE_HZ
    }

    /**
     * Resident set size straight out of this process's own page counters.
     *
     * `/proc/self/statm` is a short, self-read file, unlike
     * [ActivityManager.getProcessMemoryInfo], which is a synchronous binder call into
     * system_server that walks every mapping this process owns.
     */
    private fun readRssKiloBytes(): Long {
        val residentPages = try {
            File(PROC_SELF_STATM).useLines { lines ->
                val fields = lines.firstOrNull()?.split(STAT_FIELD_SEPARATOR).orEmpty()
                fields.getOrNull(STAT_RESIDENT_PAGE_FIELD)?.toLongOrNull()
            }
        } catch (e: IOException) {
            null
        } ?: return PerfSnapshot.MEMORY_UNAVAILABLE

        val pageSize = Os.sysconf(OsConstants._SC_PAGESIZE)
        if (residentPages <= 0L || pageSize <= 0L) return PerfSnapshot.MEMORY_UNAVAILABLE
        return residentPages * pageSize / BYTES_PER_KIBIBYTE
    }

    private fun readPssKiloBytes(): Long {
        val activityManager = window.context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return PerfSnapshot.MEMORY_UNAVAILABLE
        return try {
            activityManager.getProcessMemoryInfo(intArrayOf(Process.myPid()))
                ?.firstOrNull()
                ?.totalPss
                ?.toLong()
                ?: PerfSnapshot.MEMORY_UNAVAILABLE
        } catch (e: RuntimeException) {
            // Binder failure while the process is under pressure: report the reading
            // as unavailable instead of stalling the sampler.
            PerfSnapshot.MEMORY_UNAVAILABLE
        }
    }
}

private const val HANDLER_THREAD_NAME = "perf-frame-stats"

/**
 * How often a new readout is published while the launcher is drawing.
 *
 * The readout is a four-line box in the corner, so publishing faster than the old
 * 250 ms costs a recomposition of those four text nodes and nothing else; what made
 * the previous cadence feel broken was not this number but the idle one below.
 */
private const val SNAPSHOT_INTERVAL_MS = 200L

/**
 * Tick used while the frame window is empty.
 *
 * An idle launcher has drawn nothing for a whole frame window, so there are no frame
 * numbers left to refresh and every faster tick would mostly report the cost of the
 * repaints it caused. The resource row is a slow-moving aggregate, so it is refreshed
 * on this heartbeat instead, and the first frame after an idle stretch promotes the
 * pending tick back to [SNAPSHOT_INTERVAL_MS].
 */
/**
 * How often a new readout is published while the launcher has drawn nothing.
 *
 * Ten seconds here was the reason the HUD looked frozen: an idle launcher produces no
 * frames to pull a tick forward, so the numbers a user was waiting to see only arrived
 * once every ten seconds, and touching the screen was what made them change.
 */
private const val IDLE_SNAPSHOT_INTERVAL_MS = 500L

/**
 * Shortest gap between two published snapshots, however they were triggered.
 *
 * It is what keeps the readout from repainting the launcher faster than the display
 * could show it, and what stops the promotion above from turning into a loop.
 */
private const val MIN_PROMOTE_INTERVAL_MS = 120L

/** How long a frame stays relevant, which is also how long a stale readout lingers. */
private const val CPU_SMOOTHING_MS = 2000L

private const val PSS_SAMPLE_INTERVAL_MS = 5000L
private const val NATIVE_HEAP_SAMPLE_INTERVAL_MS = 2000L

private const val PROC_SELF_STATM = "/proc/self/statm"
private val STAT_FIELD_SEPARATOR = Regex("\\s+")

/** Index of the resident-pages field in `/proc/self/statm`, whose first field is size. */
private const val STAT_RESIDENT_PAGE_FIELD = 1
private const val BYTES_PER_KIBIBYTE = 1024L
private const val KIB_PER_MEBIBYTE = 1024L
private const val BYTES_PER_MEBIBYTE = 1024L * 1024L
private const val PERCENT_DECIMALS = 10f

/**
 * The resolution the readout prints memory at.
 *
 * A tenth of a megabyte is finer than a human can read off a four-line debug HUD and
 * coarser than what the heap counters move in a quarter second, so a reading is held
 * here rather than republished on every kilobyte it happens to drift.
 */
private fun Long.atMebibyteResolution(): Long = heldAt(BYTES_PER_MEBIBYTE)

/** [atMebibyteResolution] for a reading that is counted in kibibytes. */
private fun Long.atMebibyteResolutionInKibibytes(): Long = heldAt(KIB_PER_MEBIBYTE)

/** Quantizes downwards, leaving the negative "unavailable" marker alone. */
private fun Long.heldAt(step: Long): Long = if (this < 0L) this else this - this % step

/** [atMebibyteResolution] for the CPU percentage, which the readout prints to a tenth. */
private fun Float.atPercentResolution(): Float = round(this * PERCENT_DECIMALS) / PERCENT_DECIMALS

private const val NANOS_PER_MILLI_FLOAT = 1_000_000f

private const val UNKNOWN_PHASE_MS = -1f
private const val DEFAULT_REFRESH_RATE_HZ = 60f
private const val MIN_PLAUSIBLE_REFRESH_RATE_HZ = 1f
private const val DEFAULT_REFRESH_PERIOD_MS = 1000f / 60f