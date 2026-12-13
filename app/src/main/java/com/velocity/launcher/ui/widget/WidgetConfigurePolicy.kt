package com.velocity.launcher.ui.widget

import android.appwidget.AppWidgetProviderInfo
import android.os.Build

/**
 * When the host opens a provider's configure activity (developer.android.com, "Build a widget
 * host" and widget configuration): after adding, unless the provider marks configuration optional
 * together with reconfigurable; later, only when it is reconfigurable. Both flags take effect from
 * Android 12; before that a configure activity always runs once, right after the add.
 */
object WidgetConfigurePolicy {

    private const val RECONFIGURABLE = AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE
    private const val OPTIONAL = AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL

    fun configureOnAdd(hasConfigure: Boolean, features: Int, sdkInt: Int): Boolean {
        if (!hasConfigure) return false
        if (sdkInt < Build.VERSION_CODES.S) return true
        return !(features and OPTIONAL != 0 && features and RECONFIGURABLE != 0)
    }

    fun canReconfigure(hasConfigure: Boolean, features: Int, sdkInt: Int): Boolean =
        hasConfigure && sdkInt >= Build.VERSION_CODES.S && features and RECONFIGURABLE != 0

    fun configureOnAdd(info: AppWidgetProviderInfo): Boolean =
        configureOnAdd(info.configure != null, features(info), Build.VERSION.SDK_INT)

    fun canReconfigure(info: AppWidgetProviderInfo): Boolean =
        canReconfigure(info.configure != null, features(info), Build.VERSION.SDK_INT)

    /** widgetFeatures exists from API 28; the flags it carries only matter from 31. */
    private fun features(info: AppWidgetProviderInfo): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.widgetFeatures else 0

    /** Request codes for [android.appwidget.AppWidgetHost.startAppWidgetConfigureActivityForResult]. */
    const val REQUEST_CONFIGURE_NEW = 0x5701
    const val REQUEST_RECONFIGURE = 0x5702
}
