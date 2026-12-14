package com.velocity.launcher.ui

import com.velocity.launcher.ui.compose.legibility
import androidx.compose.foundation.isSystemInDarkTheme
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModelProvider
import com.velocity.launcher.data.BackgroundType
import com.velocity.launcher.data.ColorTone
import com.velocity.launcher.data.ThemeMode
import com.velocity.launcher.ui.compose.LauncherScreen
import com.velocity.launcher.ui.compose.LauncherState
import com.velocity.launcher.ui.compose.LauncherViewModel
import com.velocity.launcher.ui.theme.NirantaraTheme
import com.velocity.launcher.ui.widget.ScrollAwareAppWidgetHost
import com.velocity.launcher.ui.widget.WidgetConfigurePolicy
import com.velocity.launcher.ui.widget.WidgetIdlePausers

/**
 * The slice of [LauncherState] that [NirantaraTheme] consumes. Reading the whole state here made
 * every emission reach the theme call, so unrelated changes (battery level, scroll position, search
 * results) rebuilt the color scheme and invalidated every `MaterialTheme.colorScheme` consumer.
 * Projecting these fields into an immutable holder lets [derivedStateOf] skip emissions that leave
 * them untouched. The argb conversions live in the same projection, so they only run when a theme
 * field actually changes.
 */
@Immutable
private data class LauncherThemeState(
    val backgroundType: BackgroundType,
    val colorTone: ColorTone,
    val themeMode: ThemeMode,
    val adaptiveAccentColor: Int?,
    val solidBackgroundColor: Int,
    val solidAccentColor: Int,
    val adaptiveDarkText: Boolean
)

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: LauncherViewModel
    private lateinit var appWidgetManager: AppWidgetManager
    private lateinit var appWidgetHost: AppWidgetHost

    companion object {
        const val APPWIDGET_HOST_ID = 1024
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Wallpaper window flags
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)

        enableEdgeToEdge()

        appWidgetManager = AppWidgetManager.getInstance(this)
        // Providers installed, updated or removed: widgets re-read their provider info.
        appWidgetHost = ScrollAwareAppWidgetHost(this, APPWIDGET_HOST_ID) { viewModel.onWidgetProvidersChanged() }

        viewModel = ViewModelProvider(
            this,
            ViewModelProvider.AndroidViewModelFactory.getInstance(application)
        )[LauncherViewModel::class.java]

        // A cold start cannot receive the result of an activity launched by a previous process, so
        // a widget add still pending from then is abandoned and its id freed.
        if (savedInstanceState == null) {
            viewModel.sweepWidgetIds(appWidgetHost, freshStart = true)
        }

        handleLaunchIntent(intent)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val state = viewModel.state.value
                when {
                    state.settingsPage != null -> viewModel.settingsBack()
                    state.isSearchOpen -> viewModel.closeSearch()
                    state.isWidgetPickerOpen -> viewModel.closeWidgetPicker()
                    state.activeBottomSheetApp != null -> viewModel.closeBottomSheet()
                    state.activePopupApp != null -> viewModel.closePopup()
                    state.activeEditingContainerKey != null -> viewModel.setActiveEditingContainer(null)
                    else -> {
                        // Stay on launcher home
                    }
                }
            }
        })

        setContent {
            val state by viewModel.state.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val themeState by remember(systemDark) {
                derivedStateOf {
                    LauncherThemeState(
                        backgroundType = state.backgroundType,
                        colorTone = state.colorTone,
                        themeMode = state.themeMode,
                        adaptiveAccentColor = state.adaptiveAccentColor?.toArgb(),
                        solidBackgroundColor = state.solidBackgroundColor.toArgb(),
                        solidAccentColor = state.solidAccentColor.toArgb(),
                        adaptiveDarkText = state.legibility(systemDark).darkText
                    )
                }
            }
            NirantaraTheme(
                backgroundType = themeState.backgroundType,
                colorTone = themeState.colorTone,
                themeMode = themeState.themeMode,
                adaptiveAccentColor = themeState.adaptiveAccentColor,
                solidBackgroundColor = themeState.solidBackgroundColor,
                solidAccentColor = themeState.solidAccentColor,
                adaptiveDarkText = themeState.adaptiveDarkText
            ) {
                LauncherScreen(
                    viewModel = viewModel,
                    appWidgetHost = appWidgetHost,
                    appWidgetManager = appWidgetManager
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return
        when (LaunchIntentPolicy.destination(intent)) {
            LaunchDestination.HOME -> {
                viewModel.closeSettingsScreen()
                viewModel.closeSearch()
                viewModel.closeBottomSheet()
                viewModel.closePopup()
                viewModel.closeWidgetPicker()
            }
            LaunchDestination.UNCHANGED -> Unit
        }
    }

    @Deprecated("Configure results come through AppWidgetHost.startAppWidgetConfigureActivityForResult")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        when (requestCode) {
            WidgetConfigurePolicy.REQUEST_CONFIGURE_NEW ->
                viewModel.completeWidgetAdd(appWidgetHost, ok = resultCode == RESULT_OK)
            WidgetConfigurePolicy.REQUEST_RECONFIGURE -> viewModel.onWidgetProvidersChanged()
            else -> super.onActivityResult(requestCode, resultCode, data)
        }
    }

    override fun onStart() {
        super.onStart()
        appWidgetHost.startListening()
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadApps()
        viewModel.cleanupOrphanedWidgets()
        viewModel.sweepWidgetIds(appWidgetHost, freshStart = false)
        viewModel.refreshNotificationAccess()
        // Coming back from another app, the widgets this Activity hid while it was idle have to be
        // back on screen before the user can tap one, and the launcher needs a moment of quiet
        // before it is allowed to hide them again.
        WidgetIdlePausers.current()?.onResumedFromBackground()
    }

    override fun onStop() {
        super.onStop()
        appWidgetHost.stopListening()
    }

    override fun onDestroy() {
        // Also drops the touch listener installed on the decor view and restores every paused widget.
        WidgetIdlePausers.current()?.release()
        super.onDestroy()
    }
}

