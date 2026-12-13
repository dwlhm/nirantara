# Nirantara Launcher - R8 / ProGuard rules.
#
# NOTE: this file is currently NOT consumed by minification. Both build types run
# with isMinifyEnabled = false, so R8 never reads it yet. It exists so that turning
# minification on later is a one-line change in app/build.gradle.kts instead of a
# debugging session on a device.

# --- Framework-invoked callbacks ------------------------------------------------
# NotificationListenerService is instantiated by system_server from the manifest, and
# its callbacks are dispatched reflectively: R8 sees no call site for them and would
# be free to rename or strip them.
-keep class com.velocity.launcher.data.LauncherNotificationListenerService {
    public void onListenerConnected();
    public void onListenerDisconnected();
    public void onNotificationPosted(android.service.notification.StatusBarNotification);
    public void onNotificationRemoved(android.service.notification.StatusBarNotification);
    public void onDestroy();
}
-keep class com.velocity.launcher.data.LauncherNotificationListenerService$* {
    *;
}

# AppWidgetHost.onCreateView is invoked reflectively from the framework, so the
# override that returns our host view must survive shrinking. The view itself
# inherits AbsSavedState restore logic from AppWidgetHostView, which resolves a
# CREATOR field reflectively.
-keepclassmembers class com.velocity.launcher.ui.widget.ScrollAwareAppWidgetHost {
    public android.appwidget.AppWidgetHostView onCreateView(android.content.Context, int, android.appwidget.AppWidgetProviderInfo);
}
-keepclassmembers class com.velocity.launcher.ui.widget.ScrollAwareAppWidgetHostView {
    public android.os.Parcelable onSaveInstanceState();
}

# --- App model ------------------------------------------------------------------
# AppModel and AppNotificationModel are plain data classes read from composables and
# held in StateFlows, so no reflection and no keep rule is strictly required today.
# They are kept explicitly because they are the launcher's public data contract:
# their property names appear in the widget placement and notification traces, and
# keeping them makes a shrunk release crash report readable.
-keep class com.velocity.launcher.data.AppModel { *; }
-keep class com.velocity.launcher.data.AppNotificationModel { *; }

# Note on RemoteViews / LauncherApps: the launcher only inflates RemoteViews that
# were built by other processes and only queries framework-owned types
# (LauncherApps, ShortcutQuery, ShortcutInfo, AppWidgetProviderInfo). Those classes
# are shrunk in the app that declared them, not here, and every call is a direct
# static reference, so no keep rule is required for either path.

# --- Persisted preferences ------------------------------------------------------
# Preference keys are string literals and are never obfuscated. The values that do
# need protection are enum constants: ScrollbarPosition, BackgroundType, ColorTone,
# ThemeMode, SolidColorPreset and TopSpacingMode are persisted by name and read back
# with valueOf(), so their constant names must stay stable across an upgrade.
-keepclassmembers enum com.velocity.launcher.data.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# --- Jetpack Compose ------------------------------------------------------------
# No application-level rules are needed for Compose: the compiler emits direct
# references to composable functions and to ComposableSingletons, and the runtime,
# ui, foundation and material3 artifacts each ship consumer rules covering their own
# internal reflection. ui-tooling is debug-only and is never part of a shrunk build.
# Keep the annotation-typed composable entry points anyway so a shrunk launcher can
# still be inspected with tooling that reflects over composables.
-keepclassmembers class * {
    @androidx.compose.runtime.Composable <methods>;
}

# --- ViewModel ------------------------------------------------------------------
# LauncherViewModel is resolved by class literal in MainActivity, so no reflection
# rule is needed; it is kept because a shrunk view model stack trace is otherwise
# unreadable in production bug reports.
-keep class com.velocity.launcher.ui.compose.LauncherViewModel { *; }
