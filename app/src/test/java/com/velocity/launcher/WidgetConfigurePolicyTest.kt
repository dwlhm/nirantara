package com.velocity.launcher

import android.appwidget.AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL
import android.appwidget.AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE
import com.velocity.launcher.ui.widget.WidgetConfigurePolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetConfigurePolicyTest {

    private val s = 31
    private val r = 30
    private val both = WIDGET_FEATURE_CONFIGURATION_OPTIONAL or WIDGET_FEATURE_RECONFIGURABLE

    @Test
    fun noConfigureActivityNeverConfigures() {
        assertFalse(WidgetConfigurePolicy.configureOnAdd(false, 0, s))
        assertFalse(WidgetConfigurePolicy.canReconfigure(false, WIDGET_FEATURE_RECONFIGURABLE, s))
    }

    @Test
    fun configureRunsOnAddUnlessOptionalAndReconfigurable() {
        assertTrue(WidgetConfigurePolicy.configureOnAdd(true, 0, s))
        assertTrue("optional alone is not enough", WidgetConfigurePolicy.configureOnAdd(true, WIDGET_FEATURE_CONFIGURATION_OPTIONAL, s))
        assertFalse(WidgetConfigurePolicy.configureOnAdd(true, both, s))
    }

    @Test
    fun beforeAndroid12TheFlagsDoNotApply() {
        assertTrue(WidgetConfigurePolicy.configureOnAdd(true, both, r))
        assertFalse(WidgetConfigurePolicy.canReconfigure(true, both, r))
    }

    @Test
    fun reconfigureOnlyWhenReconfigurable() {
        assertFalse(WidgetConfigurePolicy.canReconfigure(true, 0, s))
        assertTrue(WidgetConfigurePolicy.canReconfigure(true, WIDGET_FEATURE_RECONFIGURABLE, s))
    }
}
