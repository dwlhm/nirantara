package com.velocity.launcher.ui.widget

import com.velocity.launcher.R
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.drawable.GradientDrawable
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.AdapterView
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.widget.NestedScrollView
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.abs

/**
 * A view that can report how much time the work inside it cost.
 *
 * The interface exists so that whoever wants a number does not have to know the concrete host view
 * type: a probe can be handed any `AppWidgetHostView` and still ask for the honest cost when the
 * view is able to give one.
 */
interface WidgetFrameWorkSource {

    /**
     * Returns the nanoseconds spent in this view's own measure, layout and draw since the last
     * drain, and resets the accumulator.
     *
     * Draining rather than reading is deliberate: the work belongs to exactly one frame, and a
     * consumer that skips a frame (an ineligible one, say) must not have that frame's cost land on
     * the next sample it does count.
     */
    fun drainFrameWorkNanos(): Long
}

class ScrollAwareAppWidgetHost(
    context: Context,
    hostId: Int,
    private val onProvidersChangedListener: () -> Unit = {}
) : AppWidgetHost(context, hostId) {
    override fun onProvidersChanged() {
        super.onProvidersChanged()
        onProvidersChangedListener()
    }

    override fun onCreateView(
        context: Context,
        appWidgetId: Int,
        appWidgetInfo: AppWidgetProviderInfo?
    ): AppWidgetHostView {
        return ScrollAwareAppWidgetHostView(context)
    }
}

/**
 * The host view every widget in this launcher is drawn into.
 *
 * This view also owns the only attribution of frame cost that exists for a widget: the window can
 * report how long a frame took but never which widget made it long, and the platform hook that
 * would attribute it - a window-wide `addOnFrameMetricsAvailableListener` - would tax every frame of
 * a release build to serve a probe that runs a handful of times. Measuring here, in the view that
 * actually hosts the widget, costs two `System.nanoTime()` calls per pass and nothing else.
 */
class ScrollAwareAppWidgetHostView(context: Context) :
    AppWidgetHostView(context), WidgetFrameWorkSource {

    var onLongPressListener: (() -> Unit)? = null

    /** Shown instead of the framework's bare "Problem loading widget" (docs/design WidgetFrame). */
    override fun getErrorView(): View = buildWidgetErrorView(context, appWidgetInfo?.loadLabel(context.packageManager))

    var touchBlocked: Boolean = false

    /**
     * Nanoseconds spent inside this view's measure, layout and draw, not yet handed to a consumer.
     *
     * Only touched on the UI thread - the overrides below and the drain are both driven by the
     * view pipeline - so no synchronization is needed and nothing is allocated per frame.
     *
     * A paused (`INVISIBLE`) view is never measured, laid out or drawn, so it also never
     * accumulates: there is no window in which a paused widget looks busy. Work from a traversal
     * that was interrupted before its draw is discarded rather than carried forward, because
     * charging an undrawn measure to the next frame would report a cost the user never waited on.
     */
    private var pendingWorkNanos: Long = 0L

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val startNanos = System.nanoTime()
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        accumulateWork(startNanos)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val startNanos = System.nanoTime()
        super.onLayout(changed, left, top, right, bottom)
        accumulateWork(startNanos)
    }

    override fun dispatchDraw(canvas: Canvas) {
        val startNanos = System.nanoTime()
        super.dispatchDraw(canvas)
        accumulateWork(startNanos)
    }

    override fun drainFrameWorkNanos(): Long {
        val work = pendingWorkNanos
        pendingWorkNanos = 0L
        return work
    }

    private fun accumulateWork(startNanos: Long) {
        pendingWorkNanos += System.nanoTime() - startNanos
    }

    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onLongPress(e: MotionEvent) {
            // Inside Compose, a list that takes the gesture over to scroll never sends this view a
            // MOVE or CANCEL, so the detector still fires its long press. A real hold leaves the
            // view where it was at DOWN; a scroll has moved it.
            getLocationOnScreen(screenLocation)
            val moved = abs(screenLocation[0] - downScreenX) > touchSlop || abs(screenLocation[1] - downScreenY) > touchSlop
            if (moved) return
            onLongPressListener?.invoke()
        }
    })

    private var startX = 0f
    private var startY = 0f
    private var isVerticallyScrollableTarget = false
    private var isHorizontallyScrollableTarget = false
    private var verticalScrollableTarget: View? = null
    private var horizontalScrollableTarget: View? = null
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val screenLocation = IntArray(2)
    private var downScreenX = 0
    private var downScreenY = 0

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (touchBlocked) return false
        gestureDetector.onTouchEvent(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = ev.x
                startY = ev.y
                getLocationOnScreen(screenLocation)
                downScreenX = screenLocation[0]
                downScreenY = screenLocation[1]
                verticalScrollableTarget = null
                horizontalScrollableTarget = null
                collectScrollableTargets(this, ev.x, ev.y)
                isVerticallyScrollableTarget = verticalScrollableTarget != null
                isHorizontallyScrollableTarget = horizontalScrollableTarget != null
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.x - startX
                val dy = ev.y - startY
                val absDx = abs(dx)
                val absDy = abs(dy)

                if (absDx > touchSlop || absDy > touchSlop) {
                    if (absDy > absDx) {
                        val targetView = verticalScrollableTarget
                        val canScroll = targetView != null && (
                            (dy < 0 && targetView.canScrollVertically(1)) ||
                            (dy > 0 && targetView.canScrollVertically(-1))
                        )
                        parent?.requestDisallowInterceptTouchEvent(isVerticallyScrollableTarget && canScroll)
                    } else {
                        val targetView = horizontalScrollableTarget
                        val canScroll = targetView != null && (
                            (dx < 0 && targetView.canScrollHorizontally(1)) ||
                            (dx > 0 && targetView.canScrollHorizontally(-1))
                        )
                        parent?.requestDisallowInterceptTouchEvent(isHorizontallyScrollableTarget && canScroll)
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                isVerticallyScrollableTarget = false
                isHorizontallyScrollableTarget = false
                verticalScrollableTarget = null
                horizontalScrollableTarget = null
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    /**
     * Depth-first search for the views under a touch point that can scroll, recording the first
     * vertical match and the first horizontal match as it goes. Both axes are resolved in one
     * traversal, because walking a third-party widget hierarchy twice per touch-down doubled the
     * cost of the gesture for no extra information: the visiting order, and therefore which view
     * wins each axis, is identical to a separate search per axis. Once both axes are resolved the
     * walk stops, because a later view cannot win either of them.
     */
    private fun collectScrollableTargets(view: View, x: Float, y: Float) {
        if (verticalScrollableTarget != null && horizontalScrollableTarget != null) return

        if (view !is ViewGroup) {
            recordScrollableTarget(view)
            return
        }

        for (i in view.childCount - 1 downTo 0) {
            val child = view.getChildAt(i)
            if (child.visibility != View.VISIBLE) continue

            val childLeft = child.left + child.translationX
            val childTop = child.top + child.translationY
            val childRight = childLeft + child.width
            val childBottom = childTop + child.height

            if (x >= childLeft && x <= childRight && y >= childTop && y <= childBottom) {
                val localX = x - childLeft + child.scrollX
                val localY = y - childTop + child.scrollY
                collectScrollableTargets(child, localX, localY)
            }
        }

        recordScrollableTarget(view)
    }

    /** Keeps the topmost match per axis, mirroring the order a per-axis search would have found. */
    private fun recordScrollableTarget(view: View) {
        if (verticalScrollableTarget == null && isVerticallyScrollable(view)) {
            verticalScrollableTarget = view
        }
        if (horizontalScrollableTarget == null && isHorizontallyScrollable(view)) {
            horizontalScrollableTarget = view
        }
    }

    private fun isVerticallyScrollable(view: View): Boolean {
        if (view.canScrollVertically(1) || view.canScrollVertically(-1)) {
            return true
        }
        if (view is AbsListView) {
            val adapter = view.adapter
            return adapter != null && adapter.count > 0
        }
        if (view is ScrollView) {
            return view.childCount > 0 && view.getChildAt(0).height > view.height
        }
        if (view is NestedScrollView) {
            return view.childCount > 0 && view.getChildAt(0).height > view.height
        }
        if (view is RecyclerView) {
            val adapter = view.adapter
            val lm = view.layoutManager
            return adapter != null && adapter.itemCount > 0 && (lm == null || lm.canScrollVertically())
        }
        if (view is AdapterView<*>) {
            val adapter = view.adapter
            return adapter != null && adapter.count > 0
        }
        return false
    }

    private fun isHorizontallyScrollable(view: View): Boolean {
        if (view.canScrollHorizontally(1) || view.canScrollHorizontally(-1)) {
            return true
        }
        if (view is HorizontalScrollView) {
            return view.childCount > 0 && view.getChildAt(0).width > view.width
        }
        if (view is RecyclerView) {
            val adapter = view.adapter
            val lm = view.layoutManager
            return adapter != null && adapter.itemCount > 0 && (lm != null && lm.canScrollHorizontally())
        }
        return false
    }
}

/**
 * The widget-failed state of docs/design/components/WidgetFrame.md: what failed in `body`, what to
 * do in `caption`, on `surface` with `radius-lg`. Colours follow the system night mode.
 */
fun buildWidgetErrorView(context: Context, widgetLabel: CharSequence?): View {
    val night = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val surface = if (night) 0xFF141A1C.toInt() else 0xFFF7F9F8.toInt()
    val ink = if (night) 0xFFECF1EF.toInt() else 0xFF101719.toInt()
    val inkMuted = if (night) 0xFF9AA9AC.toInt() else 0xFF4C5A5E.toInt()
    val density = context.resources.displayMetrics.density
    val pad = (16 * density).toInt()
    val name = widgetLabel?.toString()?.takeIf { it.isNotBlank() }
    return LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(pad, pad, pad, pad)
        background = GradientDrawable().apply {
            setColor(surface)
            cornerRadius = 28 * density
        }
        addView(TextView(context).apply {
            text = if (name != null) context.getString(R.string.widget_error_named, name) else context.getString(R.string.widget_error)
            setTextColor(ink)
            textSize = 15f
        })
        addView(TextView(context).apply {
            text = context.getString(R.string.widget_error_hint)
            setTextColor(inkMuted)
            textSize = 13f
            setPadding(0, (4 * density).toInt(), 0, 0)
        })
    }
}
