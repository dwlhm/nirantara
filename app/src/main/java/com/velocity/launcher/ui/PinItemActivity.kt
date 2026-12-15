package com.velocity.launcher.ui

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.lifecycleScope
import com.velocity.launcher.R
import com.velocity.launcher.data.AppRepository
import com.velocity.launcher.data.HomeChanges
import com.velocity.launcher.data.PendingWidgetAdd
import com.velocity.launcher.data.PinWidgetFlow
import com.velocity.launcher.data.PinnedShortcuts
import com.velocity.launcher.data.PreferencesManager
import com.velocity.launcher.data.WidgetAddLedger
import com.velocity.launcher.data.WidgetAddStore
import com.velocity.launcher.data.WidgetHostIds
import com.velocity.launcher.ui.compose.components.PinItemSheet
import com.velocity.launcher.ui.compose.components.defaultWidgetCells
import com.velocity.launcher.ui.compose.components.rememberWidgetPreviewBitmap
import com.velocity.launcher.ui.compose.components.widgetCellDpForScreen
import com.velocity.launcher.ui.theme.NirantaraTheme
import com.velocity.launcher.ui.widget.WidgetGrid2D
import com.velocity.launcher.ui.widget.placeNewWidgetCell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "PinItemActivity"
private const val STATE_BIND_ID = "pin.bind_id"

/**
 * Another app's "Add to home screen" (LauncherApps.PinItemRequest), shown as a sheet over that
 * app so the user stays where they were. A shortcut goes to the favourites, a widget to the
 * header grid. Modelled on Launcher3's AddItemActivity: nothing is allocated until the user
 * confirms, a widget is bound (through the system dialog when needed) before the request is
 * accepted with its id, and the widget's configure activity does not run.
 */
class PinItemActivity : ComponentActivity() {

    private lateinit var prefs: PreferencesManager
    private lateinit var widgetHost: AppWidgetHost

    /** The id waiting for the system bind dialog, or -1. */
    private var bindingId = -1

    private val bindWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val id = bindingId
        bindingId = -1
        val request = pinRequest() ?: return@registerForActivityResult finish()
        if (id == -1) return@registerForActivityResult showWidgetStep(PinWidgetFlow.Step.Finished(added = false))
        showWidgetStep(widgetFlow(request).onBindResult(id, result.resultCode == RESULT_OK) { accept(request, it) })
    }

    /** What the sheet shows when something did not go through; null shows the hint. */
    private var message by mutableStateOf<String?>(null)
    private var working by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        prefs = PreferencesManager(this)
        widgetHost = AppWidgetHost(this, MainActivity.APPWIDGET_HOST_ID)
        bindingId = savedInstanceState?.getInt(STATE_BIND_ID, -1) ?: -1

        val request = pinRequest()
        if (request == null || !request.isValid) {
            finish()
            return
        }
        val shortcut = if (request.requestType == LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT) request.shortcutInfo else null
        val widget = if (request.requestType == LauncherApps.PinItemRequest.REQUEST_TYPE_APPWIDGET) request.getAppWidgetProviderInfo(this) else null
        if (shortcut == null && widget == null) {
            finish()
            return
        }

        setContent {
            NirantaraTheme(
                backgroundType = prefs.backgroundType,
                colorTone = prefs.colorTone,
                adaptiveAccentColor = prefs.adaptiveAccentColor,
                solidBackgroundColor = prefs.solidBackgroundColor,
                solidAccentColor = prefs.solidAccentColor
            ) {
                val packageName = shortcut?.`package` ?: widget!!.provider.packageName
                val source = remember(packageName) { appLabel(packageName)?.let { getString(R.string.pin_from, it) } }
                if (shortcut != null) {
                    val icon by produceState<ImageBitmap?>(null, shortcut) { value = shortcutIcon(shortcut) }
                    PinItemSheet(
                        sectionLabel = stringResource(R.string.pin_shortcut_label),
                        title = shortcut.shortLabel?.toString() ?: shortcut.longLabel?.toString() ?: stringResource(R.string.shortcut_fallback),
                        source = source,
                        hint = stringResource(R.string.pin_shortcut_hint),
                        preview = icon,
                        isWidget = false,
                        message = message,
                        confirmLabel = stringResource(R.string.favorite_add),
                        cancelLabel = stringResource(R.string.pin_cancel),
                        enabled = !working,
                        onConfirm = { addShortcut(request, shortcut) },
                        onDismissRequest = ::finish
                    )
                } else if (widget != null) {
                    val maxPx = with(LocalDensity.current) { (LocalConfiguration.current.screenWidthDp.dp - 64.dp).roundToPx() }
                    val title = rememberSaveable(widget.provider) { widget.loadLabel(packageManager).ifBlank { getString(R.string.widget_fallback_name) } }
                    PinItemSheet(
                        sectionLabel = stringResource(R.string.pin_widget_label),
                        title = title,
                        source = source,
                        hint = stringResource(R.string.pin_widget_hint),
                        preview = rememberWidgetPreviewBitmap(widget, maxPx),
                        isWidget = true,
                        message = message,
                        confirmLabel = stringResource(R.string.widget_add),
                        cancelLabel = stringResource(R.string.pin_cancel),
                        enabled = !working,
                        onConfirm = { addWidget(request, widget) },
                        onDismissRequest = ::finish
                    )
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_BIND_ID, bindingId)
    }

    override fun onDestroy() {
        // Leaving for good while the bind dialog is still up: its result will never arrive.
        if (isFinishing && bindingId != -1) {
            widgetFlow(pinRequest()).abandon(bindingId)
        }
        super.onDestroy()
    }

    private fun pinRequest(): LauncherApps.PinItemRequest? =
        (getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps)?.getPinItemRequest(intent)

    private fun appLabel(packageName: String): String? = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
    } catch (e: Exception) {
        // A package of another profile is not visible to this user's PackageManager.
        null
    }

    private suspend fun shortcutIcon(shortcut: ShortcutInfo): ImageBitmap? = withContext(Dispatchers.IO) {
        try {
            val launcherApps = getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
            launcherApps.getShortcutIconDrawable(shortcut, resources.displayMetrics.densityDpi)
                ?.toBitmap()?.asImageBitmap()
        } catch (e: Exception) {
            Log.w(TAG, "No icon for shortcut ${shortcut.id}", e)
            null
        }
    }

    /**
     * Accepts first: the shortcut only exists for this launcher once the request is accepted, and
     * LauncherApps.pinShortcuts, which the sync below calls, replaces the package's whole pinned set.
     */
    private fun addShortcut(request: LauncherApps.PinItemRequest, shortcut: ShortcutInfo) {
        working = true
        lifecycleScope.launch {
            val added = withContext(Dispatchers.IO) {
                if (!accept(request, null)) return@withContext false
                val repository = AppRepository(applicationContext)
                val before = prefs.pinnedShortcuts
                val after = PinnedShortcuts.add(before, repository.shortcutRef(shortcut))
                PinnedShortcuts.syncCalls(before, after).forEach { (key, ids) ->
                    repository.pinShortcuts(key.first, key.second, ids)
                }
                prefs.pinnedShortcuts = after
                true
            }
            if (added) {
                HomeChanges.notifyChanged()
                done(R.string.pin_shortcut_added)
            } else {
                working = false
                message = getString(R.string.pin_failed)
            }
        }
    }

    private fun addWidget(request: LauncherApps.PinItemRequest, widget: AppWidgetProviderInfo) {
        val manager = AppWidgetManager.getInstance(this)
        val step = widgetFlow(request).start(
            bind = { id -> manager.bindAppWidgetIdIfAllowed(id, widget.profile, widget.provider, null) },
            accept = { id -> accept(request, id) },
            spaceId = prefs.activeSpaceId
        )
        if (step is PinWidgetFlow.Step.NeedsBind) {
            bindingId = step.appWidgetId
            working = true
            bindWidget.launch(
                Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, step.appWidgetId)
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, widget.provider)
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, widget.profile)
                }
            )
        } else {
            showWidgetStep(step)
        }
    }

    private fun showWidgetStep(step: PinWidgetFlow.Step) {
        working = false
        when (step) {
            PinWidgetFlow.Step.Busy -> message = getString(R.string.pin_widget_busy)
            PinWidgetFlow.Step.BindRefused -> message = getString(R.string.pin_bind_refused)
            is PinWidgetFlow.Step.Finished ->
                if (step.added) done(R.string.pin_widget_added) else message = getString(R.string.pin_failed)
            is PinWidgetFlow.Step.NeedsBind -> Unit
        }
    }

    /** Accepts [request], with the widget id for a widget; false when it is no longer valid or the system refuses. */
    private fun accept(request: LauncherApps.PinItemRequest, appWidgetId: Int?): Boolean = try {
        request.isValid && if (appWidgetId == null) {
            request.accept()
        } else {
            request.accept(Bundle().apply { putInt(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId) })
        }
    } catch (e: RuntimeException) {
        Log.w(TAG, "Pin request was not accepted", e)
        false
    }

    private fun widgetFlow(request: LauncherApps.PinItemRequest?): PinWidgetFlow {
        val store = object : WidgetAddStore {
            override var pending: PendingWidgetAdd?
                get() = prefs.pendingWidgetAdd
                set(value) { prefs.pendingWidgetAdd = value }
            override fun storedWidgetIds(): Set<Int> = prefs.allStoredWidgetIds()
            override fun place(add: PendingWidgetAdd) {
                prefs.addTopWidgetId(add.spaceId, add.appWidgetId)
                val info = request?.getAppWidgetProviderInfo(this@PinItemActivity)
                val cellDp = widgetCellDpForScreen(resources.configuration.screenWidthDp)
                val (spanX, spanY) = info?.let { defaultWidgetCells(it, cellDp) } ?: (WidgetGrid2D.DEFAULT_COLUMNS to 1)
                placeNewWidgetCell(prefs, add.appWidgetId, prefs.getTopWidgetIds(add.spaceId), spanX, spanY)
                HomeChanges.notifyChanged()
            }
            override fun removeSpace(spaceId: String): Set<Int> = prefs.removeSpaceWidgets(spaceId)
        }
        val host = object : WidgetHostIds {
            override fun allocate(): Int = widgetHost.allocateAppWidgetId()
            override fun delete(id: Int) = widgetHost.deleteAppWidgetId(id)
            override fun ids(): Set<Int> = widgetHost.appWidgetIds.toSet()
        }
        return PinWidgetFlow(WidgetAddLedger(host, store), store)
    }

    private fun done(messageRes: Int) {
        Toast.makeText(this, messageRes, Toast.LENGTH_SHORT).show()
        finish()
    }
}
