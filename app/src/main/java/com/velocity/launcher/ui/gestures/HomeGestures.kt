package com.velocity.launcher.ui.gestures

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log

private const val TAG = "HomeGestures"

/** What the home-screen gestures do (docs/backlog Fase 3: gestures). */
object HomeGestures {

    /** Double-tap to lock needs Android 9 (GLOBAL_ACTION_LOCK_SCREEN) and the gesture service. */
    fun canLockScreen(sdkInt: Int = Build.VERSION.SDK_INT): Boolean = sdkInt >= Build.VERSION_CODES.P

    fun lockScreen(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            LauncherAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)

    /**
     * Opens the notification shade: through the gesture service when it runs, otherwise through
     * StatusBarManager.expandNotificationsPanel (EXPAND_STATUS_BAR), which launchers have long
     * used and which may be refused on some builds.
     */
    @SuppressLint("WrongConstant")
    fun openNotifications(context: Context): Boolean {
        if (LauncherAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)) return true
        return try {
            val statusBar = context.getSystemService("statusbar") ?: return false
            statusBar.javaClass.getMethod("expandNotificationsPanel").invoke(statusBar)
            true
        } catch (e: ReflectiveOperationException) {
            Log.w(TAG, "Cannot expand the notification panel", e)
            false
        } catch (e: SecurityException) {
            Log.w(TAG, "Not allowed to expand the notification panel", e)
            false
        }
    }

    fun openAccessibilitySettings(context: Context) {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
