package com.velocity.launcher

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.ui.widget.ScrollAwareAppWidgetHostView
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/**
 * Scrolling the list from a finger that landed on a widget must not open the widget editor. In
 * Compose the list takes the gesture over without sending the widget a MOVE or CANCEL, so only the
 * DOWN arrives; the widget has moved by the time the long-press timeout fires.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class WidgetLongPressTest {

    private fun hostView(onLongPress: () -> Unit): ScrollAwareAppWidgetHostView {
        // Attached to a real window, so getLocationOnScreen reflects layout offsets.
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val view = ScrollAwareAppWidgetHostView(activity)
        view.onLongPressListener = onLongPress
        activity.setContentView(FrameLayout(activity).apply { addView(view, 400, 400) })
        shadowOf(Looper.getMainLooper()).idle()
        return view
    }

    private fun down(view: ScrollAwareAppWidgetHostView) {
        val t = SystemClock.uptimeMillis()
        view.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, 100f, 100f, 0))
    }

    private fun waitPastLongPress() {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ViewConfiguration.getLongPressTimeout() + 200L))
    }

    @Test
    fun aHoldWherePressedOpensTheEditor() {
        var presses = 0
        val view = hostView { presses++ }
        down(view)
        waitPastLongPress()
        assertEquals(1, presses)
    }

    @Test
    fun aScrollThatOnlyDeliveredDownDoesNot() {
        var presses = 0
        val view = hostView { presses++ }
        down(view)
        view.offsetTopAndBottom(-300) // the list scrolled the widget away under the finger
        waitPastLongPress()
        assertEquals(0, presses)
    }
}
