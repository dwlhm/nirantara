package com.velocity.launcher

import com.velocity.launcher.ui.widget.ScrollAwareAppWidgetHostView
import com.velocity.launcher.ui.widget.WidgetViewCache
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class WidgetViewCacheTest {

    private fun allocateHostView(): ScrollAwareAppWidgetHostView {
        val unsafeField = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe").apply { isAccessible = true }
        val unsafe = unsafeField.get(null)
        val allocateMethod = unsafe.javaClass.getMethod("allocateInstance", Class::class.java)
        return allocateMethod.invoke(unsafe, ScrollAwareAppWidgetHostView::class.java) as ScrollAwareAppWidgetHostView
    }

    @Test
    fun releaseDoesNotTearDownCachedView() {
        val cache = WidgetViewCache(maxViews = 8)
        val hostView = allocateHostView()
        val widgetId = 42
        cache.put(widgetId, hostView)
        assertSame(hostView, cache.get(widgetId))

        // When the widget scrolls off screen, its holder releases it
        val owner = Any()
        cache.claim(widgetId, owner)
        cache.release(widgetId, hostView, owner)

        // The view in cache must still be the exact same instance, not torn down or lost
        val cached = cache.get(widgetId)
        assertNotNull("Cached view must not be null after release", cached)
        assertSame("Cached view must be the same instance after release", hostView, cached)
    }

    @Test
    fun removeEvictsFromCache() {
        val cache = WidgetViewCache(maxViews = 8)
        val hostView = allocateHostView()
        val widgetId = 42
        cache.put(widgetId, hostView)
        cache.remove(widgetId)
        assertNull("Removed view should not be in cache", cache.get(widgetId))
    }

    @Test
    fun clearEvictsAllFromCache() {
        val cache = WidgetViewCache(maxViews = 8)
        cache.put(1, allocateHostView())
        cache.put(2, allocateHostView())
        cache.clear()
        assertNull(cache.get(1))
        assertNull(cache.get(2))
    }
}
