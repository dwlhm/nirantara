package com.velocity.launcher

import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.ui.widget.ScrollAwareAppWidgetHostView
import com.velocity.launcher.ui.widget.WidgetViewCache
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * A widget row that scrolls away is parked by the lazy list and only disposed later, after the row
 * scrolled back has already taken the cached host view into its own holder. The late release of the
 * parked row must not pull the view out of the holder that is showing it: that left an empty slot.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class WidgetViewCacheOwnershipTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun staleReleaseLeavesTheViewWithItsNewHolder() {
        val cache = WidgetViewCache(maxViews = 8)
        val hostView = ScrollAwareAppWidgetHostView(context)
        val longPress = {}
        val widgetId = 7

        val parkedHolder = FrameLayout(context)
        val parkedOwner = Any()
        cache.put(widgetId, hostView)
        cache.claim(widgetId, parkedOwner)
        parkedHolder.addView(hostView)

        // The row scrolls back: a new holder takes the cached view over.
        val shownHolder = FrameLayout(context)
        val shownOwner = Any()
        cache.claim(widgetId, shownOwner)
        parkedHolder.removeView(hostView)
        shownHolder.addView(hostView)
        hostView.onLongPressListener = longPress

        // Only now is the parked row disposed.
        cache.release(widgetId, hostView, parkedOwner)

        assertSame("the view left the holder that shows it", shownHolder, hostView.parent)
        assertSame("the shown widget lost its long press", longPress, hostView.onLongPressListener)
        assertSame(hostView, cache.get(widgetId))
    }

    @Test
    fun releaseByTheCurrentOwnerDetachesAndKeepsTheViewCached() {
        val cache = WidgetViewCache(maxViews = 8)
        val hostView = ScrollAwareAppWidgetHostView(context)
        val holder = FrameLayout(context)
        val owner = Any()
        cache.put(3, hostView)
        cache.claim(3, owner)
        holder.addView(hostView)
        hostView.onLongPressListener = {}

        cache.release(3, hostView, owner)

        assertNull(hostView.parent)
        assertNull(hostView.onLongPressListener)
        assertNotNull(cache.get(3))
    }
}
