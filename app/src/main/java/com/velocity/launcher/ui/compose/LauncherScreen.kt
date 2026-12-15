package com.velocity.launcher.ui.compose

import com.velocity.launcher.ui.compose.components.WallpaperFramer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.res.stringResource
import com.velocity.launcher.util.appVersionName
import com.velocity.launcher.ui.compose.components.RAIL_NIRANTARA_ENTRY
import com.velocity.launcher.ui.compose.components.NirantaraRow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import com.velocity.launcher.ui.theme.Legibility
import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.velocity.launcher.ui.compose.components.FolderSheet
import com.velocity.launcher.ui.compose.components.FolderPopup
import com.velocity.launcher.ui.compose.components.FolderListItem
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.gestures.detectTapGestures
import com.velocity.launcher.ui.gestures.PullDownDetector
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import com.velocity.launcher.R
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.data.Badges
import com.velocity.launcher.data.BackgroundType
import com.velocity.launcher.data.ColorTone
import com.velocity.launcher.data.PreferencesManager
import com.velocity.launcher.data.ScrollbarPosition
import com.velocity.launcher.data.TopSpacingMode
import com.velocity.launcher.ui.compose.components.AppListItem
import com.velocity.launcher.ui.compose.components.AppOptionsBottomSheet
import com.velocity.launcher.ui.compose.components.AppShortcutsPopup
import com.velocity.launcher.ui.compose.components.PinnedShortcutRow
import com.velocity.launcher.ui.compose.components.SettingsPage
import com.velocity.launcher.ui.compose.components.NirantaraHeader
import com.velocity.launcher.ui.compose.components.NirantaraSearchSheet
import com.velocity.launcher.ui.compose.components.ShortcutSheet
import android.content.ContextWrapper
import androidx.fragment.app.FragmentActivity
import com.velocity.launcher.util.AppLockHelper
import com.velocity.launcher.ui.compose.components.IconPickerSheet
import androidx.compose.ui.graphics.toArgb
import com.velocity.launcher.data.IconStyle
import com.velocity.launcher.data.AppIconLoader
import com.velocity.launcher.ui.compose.components.LocalShowAppIcons
import androidx.compose.runtime.CompositionLocalProvider
import com.velocity.launcher.ui.compose.components.NewSpaceScreen
import com.velocity.launcher.ui.compose.components.NirantaraSettingsScreen
import com.velocity.launcher.ui.compose.components.ShowAllAppsRow
import com.velocity.launcher.ui.compose.components.SpacePill
import com.velocity.launcher.ui.compose.components.SpaceSettingsScreen
import com.velocity.launcher.ui.compose.components.SpaceSwitcherPopup
import com.velocity.launcher.ui.compose.components.spaceDisplayName
import com.velocity.launcher.ui.compose.components.WaveAlphabetScrollbar
import com.velocity.launcher.ui.compose.components.WavePhysicsEngine
import com.velocity.launcher.ui.compose.components.WidgetFlowGrid
import com.velocity.launcher.ui.compose.components.WidgetPickerDialog
import com.velocity.launcher.ui.compose.components.WidgetPickerSize
import com.velocity.launcher.ui.theme.ClockTextShadow
import com.velocity.launcher.ui.theme.shadowedTextStyle
import com.velocity.launcher.ui.theme.SoftTextShadow
import com.velocity.launcher.ui.widget.WidgetIdleGate
import com.velocity.launcher.ui.widget.WidgetIdlePauser
import com.velocity.launcher.ui.widget.WidgetIdlePausers
import com.velocity.launcher.ui.theme.ArusTokens
import com.velocity.launcher.ui.widget.WidgetConfigurePolicy
import com.velocity.launcher.ui.widget.WidgetViewCache
import com.velocity.launcher.ui.widget.obtainWidgetIdlePauser
import com.velocity.launcher.util.PerfOverlayDelegate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/** Container key used by the in-situ widget editor for one app's pop-up widget row. */
private const val ACTIVE_EDITING_APP_PREFIX = "app_"

private val APP_LIST_BASE_PADDING = 4.dp
private val APP_LIST_SCROLLBAR_GUTTER = 40.dp
private val APP_LIST_TOP_PADDING = 8.dp
// Pill height (44dp) + bottom margin (20dp) + 16dp breathing room so the last row clears the pill.
private val APP_LIST_BOTTOM_PADDING = 80.dp
// Pill top edge (64dp) + 4dp gap so the rail and its touch strip stay clear of the pill.
private val RAIL_BOTTOM_CLEARANCE = 68.dp

// The mist behind a right-hand rail: the rail's width plus margin, faded in over 40dp.
private val RAIL_MIST_WIDTH = 64.dp
private val RAIL_MIST_FADE = 40.dp

@Composable
fun LauncherScreen(
    viewModel: LauncherViewModel,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager
) {
    val state by viewModel.state.collectAsState()
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val context = LocalContext.current
    // Every app and shortcut icon is drawn in the chosen shape, themed in the current accent.
    val iconColors = ArusTokens.colors
    LaunchedEffect(state.iconShape, state.themedIcons, state.forcedMonochrome, iconColors.arusTint, iconColors.arus, state.iconPack) {
        AppIconLoader.get(context).setStyle(
            IconStyle(
                shape = state.iconShape,
                themed = state.themedIcons,
                themedBackground = iconColors.arusTint.toArgb(),
                themedForeground = iconColors.arus.toArgb(),
                iconPack = state.iconPack,
                forcedMonochrome = state.forcedMonochrome
            )
        )
    }
    LaunchedEffect(state.iconOverrides) { AppIconLoader.get(context).setOverrides(state.iconOverrides) }

    val versionName = remember(context) { context.appVersionName() }
    val fragmentActivity = remember(context) {
        var c = context
        while (c is ContextWrapper) {
            if (c is FragmentActivity) break
            c = c.baseContext
        }
        c as? FragmentActivity
    }
    val launchAppGuarded: (AppModel, Boolean) -> Unit = remember(viewModel, fragmentActivity, state.lockedApps) {
        { app, fromSearch ->
            if (app.appKey in state.lockedApps && fragmentActivity != null && AppLockHelper.canAuthenticate(fragmentActivity)) {
                AppLockHelper.authenticate(
                    activity = fragmentActivity,
                    title = context.getString(R.string.app_lock_prompt_title, app.label),
                    subtitle = context.getString(R.string.app_lock_prompt_subtitle),
                    onSuccess = { viewModel.launchApp(app, fromSearch) }
                )
            } else {
                viewModel.launchApp(app, fromSearch)
            }
        }
    }

    // batteryState is deliberately absent from this key: it changes on every battery broadcast, and
    // rebuilding the list for it would allocate one item per app and re-run every visible row. The
    // header item below is a placeholder, and the header is given the live battery state directly.
    // Landscape: two panes, the header (clock, date, header widgets) on the left and the list on
    // the right, instead of one narrow list with the rest of the screen empty.
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val headerPaneWidth = (configuration.screenWidthDp * LANDSCAPE_HEADER_PANE_FRACTION).dp
    val activeSpaceName = spaceDisplayName(state.activeSpace)
    val showAllAppsItem = remember(state.activeSpace.showAlphaList, state.showingAllApps, state.unshownAppCount, activeSpaceName) {
        if (!state.activeSpace.showAlphaList && !state.showingAllApps && state.unshownAppCount > 0) {
            LauncherListItem.ShowAllAppsItem(state.unshownAppCount, activeSpaceName)
        } else {
            null
        }
    }
    val listItems = remember(
        isLandscape, state.favoriteApps, state.favoriteFolders, state.pinnedShortcuts,
        state.alphabetSections, state.activeEditingContainerKey, versionName, showAllAppsItem,
        state.profileStatus.hasPrivateSpace, state.profileStatus.isPrivateSpaceLocked, state.privateSpaceApps
    ) {
        buildLauncherListItems(
            favoriteApps = state.favoriteApps,
            alphabetSections = state.alphabetSections,
            favoriteFolders = state.favoriteFolders,
            activeEditingContainerKey = state.activeEditingContainerKey,
            versionName = versionName,
            pinnedShortcuts = state.pinnedShortcuts,
            includeHeader = !isLandscape,
            showAllAppsItem = showAllAppsItem,
            hasPrivateSpace = state.profileStatus.hasPrivateSpace,
            privateSpaceLocked = state.profileStatus.isPrivateSpaceLocked,
            privateSpaceApps = state.privateSpaceApps
        )
    }

    val widgetViewCache = remember { WidgetViewCache() }

    // Widget idle pausing. The pauser is owned by the Activity (the host views it pauses are cached
    // with that Activity's Context and its resume listener hangs off that Activity's window), and it
    // is also published in WidgetIdlePausers so the widget host and the view cache can reach it
    // without threading it through every widget call site.
    val widgetPerfPreferences = remember(context) { PreferencesManager(context) }
    remember(context, widgetPerfPreferences) {
        obtainWidgetIdlePauser(context, widgetPerfPreferences)
    }
    val onWaveDraggingChange: (Boolean) -> Unit = remember {
        { dragging -> WidgetIdlePausers.current()?.setWaveDragging(dragging) }
    }

    // Anything modal hides the list anyway, so there is nothing to gain by pausing widgets behind
    // it - and a sheet that is animating in is exactly when a hidden row would be noticed.
    val blockingUi = state.isSearchOpen ||
        state.settingsPage != null ||
        state.isWidgetPickerOpen ||
        state.activeBottomSheetApp != null ||
        state.activePopupApp != null ||
        state.activeEditingContainerKey != null
    // The space pill also steps aside for the other sheets and the space screens.
    val pillCovered = blockingUi ||
        state.activeFolderPopupId != null ||
        state.activeFolderSheetId != null ||
        state.activeShortcutSheet != null ||
        state.isNewSpaceOpen ||
        state.isSpaceSettingsOpen ||
        state.wallpaperDraft != null
    LaunchedEffect(blockingUi) {
        WidgetIdlePausers.current()?.setBlockingUi(blockingUi)
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .collect { scrolling ->
                val pauser = WidgetIdlePausers.current() ?: return@collect
                pauser.setScrollActive(scrolling)
                if (!scrolling) return@collect
                // The fling outlives the finger, so the countdown must not start until the list
                // itself reports that it has stopped moving.
                while (listState.isScrollInProgress) {
                    pauser.notePointerActivity()
                    delay(WidgetIdleGate.RECHECK_INTERVAL_MS)
                }
                pauser.setScrollActive(false)
            }
    }

    ViewportTracker(listState, listItems, state.topWidgetIds, headerAlwaysShown = isLandscape)

    // Debug-only performance overlay. The delegate is consulted once for the whole
    // composition and is null in release builds, so both uses below collapse to a
    // single null check and an unmodified root modifier.
    val perfOverlay = remember { PerfOverlayDelegate.api }
    val perfOverlayToggleModifier = remember(perfOverlay) {
        perfOverlay?.toggleGestureModifier() ?: Modifier
    }

    val screenHeight = configuration.screenHeightDp.dp

    // Wave rail rule 8: the section the rail jumps to lands level with the finger, inside the thumb
    // zone (focalOffsetFor). Plain holders, not state: they are read in the jump, never drawn.
    val popupAnchor = remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    val fingerWindowY = remember { floatArrayOf(Float.NaN) }
    val listWindowTop = remember { floatArrayOf(0f) }

    // Swipe down on home: a pull while the list is already at its top opens the notification
    // shade once per gesture (PullDownDetector). Raw pointer moves are observed, not consumed,
    // because the list's stretch overscroll swallows the drag before any nested-scroll parent.
    val currentSwipeDownEnabled by rememberUpdatedState(state.gestureSwipeDownNotifications && state.activeEditingContainerKey == null)
    val pullDownDetector = remember(density) { PullDownDetector(with(density) { 72.dp.toPx() }) }

    // Double-tap an empty spot to lock. Without the gesture service it says how to turn it on.
    var showGestureServiceHint by remember { mutableStateOf(false) }

    BackHandler(enabled = state.activeEditingContainerKey != null) {
        viewModel.setActiveEditingContainer(null)
    }

    // Derived once per configuration and spacing mode instead of on every recomposition: the modal
    // sheet and the search sheet are composed above the list and would otherwise be rebuilt too.
    val topSpacerHeight = remember(screenHeight, state.topSpacingMode) {
        when (state.topSpacingMode) {
            TopSpacingMode.NORMAL -> (screenHeight * 0.22f).coerceIn(120.dp, 200.dp)
            TopSpacingMode.LARGE -> (screenHeight * 0.32f).coerceIn(180.dp, 300.dp)
            TopSpacingMode.COMPACT -> (screenHeight * 0.10f).coerceIn(50.dp, 100.dp)
            TopSpacingMode.NONE -> 0.dp
        }
    }

    val listContentPadding = remember(state.scrollbarPosition) {
        PaddingValues(
            start = if (state.scrollbarPosition == ScrollbarPosition.LEFT ||
                state.scrollbarPosition == ScrollbarPosition.BOTH
            ) APP_LIST_SCROLLBAR_GUTTER else APP_LIST_BASE_PADDING,
            end = if (state.scrollbarPosition == ScrollbarPosition.RIGHT ||
                state.scrollbarPosition == ScrollbarPosition.BOTH
            ) APP_LIST_SCROLLBAR_GUTTER else APP_LIST_BASE_PADDING,
            top = APP_LIST_TOP_PADDING,
            bottom = APP_LIST_BOTTOM_PADDING
        )
    }

    val listTextStyle = shadowedTextStyle(SoftTextShadow)

    val scrollLookup = remember(listItems) {
        val indices = mutableListOf<Int>()
        val letters = mutableListOf<String>()
        listItems.forEachIndexed { index, listItem ->
            if (listItem is LauncherListItem.SectionHeaderItem) {
                indices.add(index)
                letters.add(listItem.letter)
            } else if (listItem is LauncherListItem.NirantaraLabelItem) {
                indices.add(index)
                letters.add(RAIL_NIRANTARA_ENTRY)
            }
        }
        Pair<IntArray, Array<String>>(indices.toIntArray(), letters.toTypedArray())
    }

    val currentLettersState = remember(scrollLookup, state.availableAlphabet) {
        val visibleLetters = VisibleLettersCache()
        derivedStateOf {
            val (indices, letters) = scrollLookup
            val fallback = setOfNotNull(state.availableAlphabet.firstOrNull())
            if (indices.isEmpty()) {
                fallback
            } else {
                val visibleItems = listState.layoutInfo.visibleItemsInfo
                val firstVisible = visibleItems.firstOrNull()?.index ?: listState.firstVisibleItemIndex
                val lastVisible = visibleItems.lastOrNull()?.index ?: firstVisible

                visibleLetters.resolve(indices, letters, firstVisible, lastVisible, fallback)
            }
        }
    }

    // The letter last picked on the rail: its section lands at the focal line, below sections still
    // in view above it, so it stays the marked letter until a finger scrolls the list itself.
    var railPick by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is androidx.compose.foundation.interaction.DragInteraction.Start) railPick = null
        }
    }
    val focusedLetterState = remember(scrollLookup, state.availableAlphabet) {
        derivedStateOf {
            val (indices, letters) = scrollLookup
            val fallback = state.availableAlphabet.firstOrNull()
            val picked = railPick
            if (indices.isEmpty()) {
                fallback
            } else if (picked != null && picked in letters) {
                picked
            } else if (!listState.canScrollForward && listState.canScrollBackward) {
                // At the list's end the last sections cannot rise to the focal line; the one shown
                // last is the one the user reached (tapping the rail's gear lands here).
                currentLettersState.value.lastOrNull() ?: fallback
            } else {
                val firstVisible = listState.firstVisibleItemIndex
                WavePhysicsEngine.resolveLetterForScrollIndex(
                    indices = indices,
                    letters = letters,
                    firstVisibleItemIndex = firstVisible,
                    fallback = fallback
                )
            }
        }
    }

    val wallpaperPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            viewModel.onWallpaperPicked(uri)
        }
    }

    // Configure activities are started through the host (needed for providers in another profile)
    // and their results arrive in MainActivity.onActivityResult by request code, which also
    // survives a process death; see WidgetConfigurePolicy.
    val hostActivity = LocalContext.current as? Activity
    val launchConfigure: (Int, AppWidgetProviderInfo, Boolean) -> Unit = remember(hostActivity, appWidgetHost, viewModel) {
        { appWidgetId, _, isNew ->
            val started = hostActivity != null && try {
                appWidgetHost.startAppWidgetConfigureActivityForResult(
                    hostActivity,
                    appWidgetId,
                    0,
                    if (isNew) WidgetConfigurePolicy.REQUEST_CONFIGURE_NEW else WidgetConfigurePolicy.REQUEST_RECONFIGURE,
                    null
                )
                true
            } catch (e: RuntimeException) {
                android.util.Log.w("LauncherScreen", "Cannot start configure activity for widget $appWidgetId", e)
                false
            }
            // A new widget whose required configuration cannot run is not added; its id is freed.
            if (!started && isNew) viewModel.completeWidgetAdd(appWidgetHost, ok = false)
        }
    }

    // Activity result launcher for Widget Binding Permission
    val bindWidgetLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val appWidgetId = viewModel.pendingWidgetAddId
        // Bound now, so the provider can be read back from the id even after a process death.
        val providerInfo = appWidgetId?.let { appWidgetManager.getAppWidgetInfo(it) }
        when {
            result.resultCode != Activity.RESULT_OK || appWidgetId == null || providerInfo == null ->
                viewModel.completeWidgetAdd(appWidgetHost, ok = false)
            WidgetConfigurePolicy.configureOnAdd(providerInfo) -> launchConfigure(appWidgetId, providerInfo, true)
            else -> viewModel.completeWidgetAdd(appWidgetHost, ok = true)
        }
    }

    // Hoisted so the widget picker dialog and the per-row configure buttons share one instance instead
    // of each of those call sites allocating a fresh lambda whenever the root recomposes.
    val handleWidgetSelected: (AppModel?, AppWidgetProviderInfo, WidgetPickerSize?) -> Unit =
        remember(viewModel, appWidgetHost, appWidgetManager, launchConfigure, bindWidgetLauncher) {
            { targetApp, providerInfo, size ->
                val appWidgetId = viewModel.beginWidgetAdd(appWidgetHost, targetApp?.appKey, size?.spanX, size?.spanY)
                val userHandle = targetApp?.userHandle ?: android.os.Process.myUserHandle()
                val bindAllowed = appWidgetManager.bindAppWidgetIdIfAllowed(
                    appWidgetId,
                    userHandle,
                    providerInfo.provider,
                    null
                )

                when {
                    !bindAllowed -> {
                        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, providerInfo.provider)
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, userHandle)
                        }
                        bindWidgetLauncher.launch(intent)
                    }
                    WidgetConfigurePolicy.configureOnAdd(providerInfo) -> launchConfigure(appWidgetId, providerInfo, true)
                    else -> viewModel.completeWidgetAdd(appWidgetHost, ok = true)
                }
            }
        }

    val handleConfigureExistingWidget: (Int, AppWidgetProviderInfo) -> Unit =
        remember(launchConfigure) {
            { widgetId, providerInfo ->
                if (WidgetConfigurePolicy.canReconfigure(providerInfo)) {
                    launchConfigure(widgetId, providerInfo, false)
                }
            }
        }

    if (state.isLoading) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    // The clock, date, battery and header widgets: drawn as the list's first item in portrait and
    // in the left pane in landscape.
    val headerContent: @Composable () -> Unit = {
        val onClockClick = remember(viewModel) { { viewModel.openClock() } }
        val onCalendarClick = remember(viewModel) { { viewModel.openCalendar() } }
        val onAddTopWidgetClick = remember(viewModel) {
            { viewModel.openWidgetPicker(null) }
        }
        val onRemoveTopWidgetClick = remember(viewModel, appWidgetHost) {
            { widgetId: Int -> viewModel.removeTopWidget(widgetId, appWidgetHost) }
        }
        val onSetActiveEditingContainer = remember(viewModel) {
            { key: String? -> viewModel.setActiveEditingContainer(key) }
        }
        val onConfigureWidgetClick = remember(handleConfigureExistingWidget) {
            { widgetId: Int, providerInfo: AppWidgetProviderInfo ->
                handleConfigureExistingWidget(widgetId, providerInfo)
            }
        }
        NirantaraHeader(
            batteryState = state.batteryState,
            topWidgetIds = state.topWidgetIds,
            topWidgetId = state.topWidgetId,
            activeEditingContainerKey = state.activeEditingContainerKey,
            widgetsRevision = state.widgetsRevision,
            allowResizeBelowMin = state.allowWidgetResizeBelowMin,
            appWidgetHost = appWidgetHost,
            appWidgetManager = appWidgetManager,
            widgetViewCache = widgetViewCache,
            onClockClick = onClockClick,
            onCalendarClick = onCalendarClick,
            onAddTopWidgetClick = onAddTopWidgetClick,
            onRemoveTopWidgetClick = onRemoveTopWidgetClick,
            onSetActiveEditingContainer = onSetActiveEditingContainer,
            onConfigureWidgetClick = onConfigureWidgetClick,
            resolveWidgetCells = viewModel::resolveWidgetCells,
            onSaveWidgetCells = viewModel::saveWidgetCells
        )
    }

    val isSystemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val legibility = remember(state.colorTone, isSystemDark, state.pictureWallpaperColors, state.systemWallpaperColors, state.wallpaperFilterColor, state.wallpaperFilterOpacity, state.customWallpaperBitmap) {
        state.legibility(isSystemDark)
    }
    val wallpaper = state.customWallpaperBitmap

    Box(
        modifier = Modifier
            .fillMaxSize()
            // Initial pass, so the gate hears a gesture in the same frame it starts rather than
            // after Compose has already resolved which node it belongs to.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        WidgetIdlePausers.current()?.notePointerActivity()
                    }
                }
            }
            .then(perfOverlayToggleModifier)
    ) {
        // 1. Wallpaper / Background Base Layer
        when (state.backgroundType) {
            BackgroundType.SOLID -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(state.solidBackgroundColor)
                )
            }
            BackgroundType.WALLPAPER -> {
                if (wallpaper != null) {
                    androidx.compose.foundation.Image(
                        bitmap = wallpaper,
                        contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(state.wallpaperFilterColor.copy(alpha = state.wallpaperFilterOpacity))
                )
                // Tone scrim, then a mist behind the text columns only, as strong as this
                // wallpaper needs for 4.5:1 and absent over a dark one (Legibility).
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(legibility.scrim.copy(alpha = legibility.scrimAlpha))
                )
                if (legibility.mistAlpha > 0f) {
                    val mist = Legibility.mistColor(legibility.darkText).copy(alpha = legibility.mistAlpha)
                    val railRight = state.scrollbarPosition != ScrollbarPosition.LEFT
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind {
                                if (legibility.fullScreen || isLandscape) {
                                    // Too strong for columns, or landscape two-pane where the app list
                                    // sits in the right pane starting at 45% width: cover evenly.
                                    drawRect(mist)
                                    return@drawBehind
                                }
                                // Icons, section letters and labels: full under the text, fading out
                                // across the middle so the wallpaper stays in view.
                                drawRect(
                                    Brush.horizontalGradient(
                                        0f to mist, 0.45f to mist, 0.8f to Color.Transparent,
                                        endX = size.width
                                    )
                                )
                                if (railRight) {
                                    val railStart = size.width - RAIL_MIST_WIDTH.toPx()
                                    val fade = RAIL_MIST_FADE.toPx()
                                    drawRect(
                                        Brush.horizontalGradient(
                                            0f to Color.Transparent, 1f to mist,
                                            startX = railStart - fade, endX = railStart
                                        ),
                                        topLeft = Offset(railStart - fade, 0f),
                                        size = Size(fade, size.height)
                                    )
                                    drawRect(mist, topLeft = Offset(railStart, 0f), size = Size(size.width - railStart, size.height))
                                }
                            }
                    )
                }
            }
        }

        if (isLandscape) {
            Column(
                modifier = Modifier
                    .width(headerPaneWidth)
                    .fillMaxHeight()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(top = ArusTokens.space6)
                    // A rail on the left edge would run over the clock: keep the list's gutter.
                    .padding(
                        start = if (state.scrollbarPosition == ScrollbarPosition.LEFT ||
                            state.scrollbarPosition == ScrollbarPosition.BOTH
                        ) APP_LIST_SCROLLBAR_GUTTER else 0.dp
                    )
            ) {
                headerContent()
            }
        }

        // Main Vertical Ergonomic Apps List; Pengaturan › Tampilan can hide its icons.
        CompositionLocalProvider(LocalShowAppIcons provides !state.hideAppIcons) {
        LazyColumn(
            state = listState,
            userScrollEnabled = true,
            modifier = Modifier
                .fillMaxSize()
                .padding(start = if (isLandscape) headerPaneWidth else 0.dp)
                .onGloballyPositioned { listWindowTop[0] = it.positionInWindow().y }
                .pointerInput(pullDownDetector) {
                    val swipeUpThresholdPx = with(density) { 72.dp.toPx() }
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        // Armed only when the list is already at its top as the finger goes down.
                        pullDownDetector.reset(armed = !listState.canScrollBackward)
                        val pullUpArmed = !listState.canScrollForward && state.activeEditingContainerKey == null
                        var pulledUp = 0f
                        var sidewaysUp = 0f
                        var pullUpFired = false
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.singleOrNull()
                            if (change != null && currentSwipeDownEnabled && !listState.canScrollBackward) {
                                val delta = change.position - change.previousPosition
                                if (pullDownDetector.onDrag(delta.x, delta.y)) viewModel.openNotificationShade()
                            }
                            if (change != null && pullUpArmed && !pullUpFired && !listState.canScrollForward) {
                                val delta = change.position - change.previousPosition
                                if (delta.y < 0f) pulledUp += -delta.y else pulledUp = (pulledUp - delta.y).coerceAtLeast(0f)
                                sidewaysUp += kotlin.math.abs(delta.x)
                                if (pulledUp >= swipeUpThresholdPx && sidewaysUp < pulledUp) {
                                    pullUpFired = true
                                    viewModel.openSearch()
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
                .pointerInput(state.gestureDoubleTapLock, state.activeEditingContainerKey) {
                    if (state.gestureDoubleTapLock && state.activeEditingContainerKey == null) {
                        detectTapGestures(onDoubleTap = { if (!viewModel.lockScreen()) showGestureServiceHint = true })
                    }
                }
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = listContentPadding
        ) {
            items(
                items = listItems,
                key = { it.key },
                contentType = { it.contentType }
            ) { listItem ->
                when (listItem) {
                    is LauncherListItem.HeaderItem -> {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (topSpacerHeight > 0.dp) {
                                Spacer(modifier = Modifier.height(topSpacerHeight))
                            }
                            headerContent()
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }

                    is LauncherListItem.FavoritesLabelItem -> {
                        // Styled exactly like the section letters (docs/design AppRow).
                        Text(
                            text = stringResource(R.string.section_favorites),
                            style = listTextStyle,
                            color = ArusTokens.colors.arus,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .padding(start = 24.dp, top = 8.dp, bottom = 4.dp)
                                .semantics { heading() }
                        )
                    }

                    is LauncherListItem.AppRowItem -> {
                        val onSetActiveEditingContainer = remember(viewModel) {
                            { key: String? -> viewModel.setActiveEditingContainer(key) }
                        }
                        val onConfigureWidgetClick = remember(handleConfigureExistingWidget) {
                            { widgetId: Int, providerInfo: AppWidgetProviderInfo ->
                                handleConfigureExistingWidget(widgetId, providerInfo)
                            }
                        }
                        val onRemoveWidgetClick = remember(viewModel, appWidgetHost) {
                            { appKey: String, widgetId: Int ->
                                viewModel.removeAppPopupWidget(appKey, widgetId, appWidgetHost)
                            }
                        }
                        val onAddWidgetClick = remember(viewModel) {
                            { targetApp: AppModel -> viewModel.openWidgetPicker(targetApp) }
                        }
                        // Window bounds of this row, read when a right swipe opens the shortcut popup
                        // beside it. A holder, not state: it is only read on that swipe.
                        val rowBounds = remember(listItem.app.id) { arrayOfNulls<androidx.compose.ui.geometry.Rect>(1) }
                        AppListItem(
                            modifier = Modifier.onGloballyPositioned { rowBounds[0] = it.boundsInWindow() },
                            app = listItem.app,
                            isFavoriteItem = listItem.app.isFavorite,
                            hasNotification = Badges.shows(listItem.app, state.notifiedApps, state.badgeMutedApps),
                            pressed = state.activePopupApp?.id == listItem.app.id,
                            isPausedProfile = listItem.app.isWorkProfile && state.profileStatus.isWorkProfilePaused,
                            getIconBitmap = viewModel::getIconBitmap,
                            onClick = remember(listItem.app, launchAppGuarded) { { launchAppGuarded(listItem.app, false) } },
                            onSwipeRight = remember(listItem.app) {
                                {
                                    popupAnchor.value = rowBounds[0]
                                    viewModel.openPopup(listItem.app)
                                }
                            },
                            onSwipeLeftOrLongPress = remember(listItem.app) { { viewModel.openBottomSheet(listItem.app) } },
                            activeEditingContainerKey = state.activeEditingContainerKey,
                            widgetsRevision = state.widgetsRevision,
                            onSetActiveEditingContainer = onSetActiveEditingContainer,
                            onConfigureWidgetClick = onConfigureWidgetClick,
                            onRemoveWidgetClick = onRemoveWidgetClick,
                            onAddWidgetClick = onAddWidgetClick,
                            appWidgetHost = appWidgetHost,
                            appWidgetManager = appWidgetManager
                        )
                    }

                    is LauncherListItem.FolderRowItem -> {
                        val folder = listItem.folder
                        val rowBounds = remember(folder.id) { arrayOfNulls<androidx.compose.ui.geometry.Rect>(1) }
                        FolderListItem(
                            modifier = Modifier.onGloballyPositioned { rowBounds[0] = it.boundsInWindow() },
                            folder = folder,
                            isFavoriteItem = folder.isFavorite,
                            hasNotification = folder.apps.any { Badges.shows(it, state.notifiedApps, state.badgeMutedApps) },
                            getIconBitmap = viewModel::getIconBitmap,
                            onClick = {
                                popupAnchor.value = rowBounds[0]
                                viewModel.openFolderPopup(folder.id)
                            },
                            onLongClick = { viewModel.openFolderSheet(folder.id) }
                        )
                    }

                    is LauncherListItem.ShortcutRowItem -> {
                        val shortcut = listItem.shortcut
                        val owner = remember(shortcut, state.allApps) {
                            state.allApps.firstOrNull { it.packageName == shortcut.`package` && it.userHandle == shortcut.userHandle }
                        }
                        PinnedShortcutRow(
                            shortcut = shortcut,
                            app = owner,
                            getShortcutIconBitmap = viewModel::getShortcutIconBitmap,
                            getIconBitmap = viewModel::getIconBitmap,
                            onClick = { viewModel.launchShortcut(shortcut) },
                            onLongClick = { viewModel.openShortcutSheet(shortcut) }
                        )
                    }

                    is LauncherListItem.SectionHeaderItem -> {
                        Text(
                            text = listItem.letter,
                            style = listTextStyle,
                            // docs/design AppRow: section letters in `rail` style and `arus`,
                            // continuing the rail into the list.
                            color = ArusTokens.colors.arus,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .padding(start = 24.dp, top = 12.dp, bottom = 4.dp)
                                // A heading, so TalkBack can jump between sections as the rail does.
                                .semantics { heading() }
                        )
                    }

                    is LauncherListItem.AppWidgetItem -> {
                        val editingKey = remember(listItem.app) {
                            "$ACTIVE_EDITING_APP_PREFIX${listItem.app.appKey}"
                        }
                        val isEditing = state.activeEditingContainerKey == editingKey
                        val onTriggerContainerEdit = remember(viewModel, editingKey) {
                            { viewModel.setActiveEditingContainer(editingKey) }
                        }
                        val onFinishEditing = remember(viewModel) {
                            { viewModel.setActiveEditingContainer(null) }
                        }
                        val onRemoveWidgetClick = remember(viewModel, appWidgetHost, listItem.app) {
                            { widgetId: Int ->
                                viewModel.removeAppPopupWidget(listItem.app.appKey, widgetId, appWidgetHost)
                            }
                        }
                        val onAddWidgetClick = remember(listItem.app) {
                            { viewModel.openWidgetPicker(listItem.app) }
                        }
                        val onConfigureWidgetClick = remember(handleConfigureExistingWidget) {
                            { widgetId: Int, providerInfo: AppWidgetProviderInfo ->
                                handleConfigureExistingWidget(widgetId, providerInfo)
                            }
                        }
                        Box(modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight()
                            .padding(horizontal = 16.dp)
                        ) {
                            WidgetFlowGrid(
                                widgetIds = listItem.app.popupWidgetIds,
                                isContainerEditing = isEditing,
                                widgetsRevision = state.widgetsRevision,
                                allowResizeBelowMin = state.allowWidgetResizeBelowMin,
                                onTriggerContainerEdit = onTriggerContainerEdit,
                                resolveCells = viewModel::resolveWidgetCells,
                                onSaveCells = viewModel::saveWidgetCells,
                                onConfigureWidgetClick = onConfigureWidgetClick,
                                onRemoveWidgetClick = onRemoveWidgetClick,
                                appWidgetHost = appWidgetHost,
                                appWidgetManager = appWidgetManager,
                                widgetViewCache = widgetViewCache,
                                showAddWidgetButton = isEditing,
                                onAddWidgetClick = onAddWidgetClick,
                                onFinishEditing = onFinishEditing
                            )
                        }
                    }

                    is LauncherListItem.FavoritesSpacerItem -> {
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    is LauncherListItem.ShowAllAppsItem -> {
                        ShowAllAppsRow(
                            hiddenCount = listItem.hiddenCount,
                            spaceName = listItem.spaceName,
                            onClick = viewModel::showAllAppsInSpace
                        )
                    }

                    is LauncherListItem.PrivateSpaceHeaderItem -> {
                        NirantaraRow(
                            icon = if (listItem.locked) Icons.Default.Lock else Icons.Default.LockOpen,
                            label = if (listItem.locked) {
                                "${stringResource(R.string.private_space_title)} · ${stringResource(R.string.private_space_unlock)}"
                            } else {
                                "${stringResource(R.string.private_space_title)} · ${stringResource(R.string.private_space_lock)}"
                            },
                            onClick = viewModel::togglePrivateSpaceLocked
                        )
                    }

                    is LauncherListItem.PrivateSpaceAppItem -> {
                        val app = listItem.app
                        AppListItem(
                            app = app,
                            getIconBitmap = viewModel::getIconBitmap,
                            onClick = { launchAppGuarded(app, false) },
                            onSwipeRight = { viewModel.openPopup(app) },
                            onSwipeLeftOrLongPress = { viewModel.openBottomSheet(app) }
                        )
                    }

                    is LauncherListItem.NirantaraLabelItem -> {
                        // Styled exactly like the section letters (docs/design AppRow).
                        Text(
                            text = stringResource(R.string.section_nirantara),
                            style = listTextStyle,
                            color = ArusTokens.colors.arus,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .padding(start = 24.dp, top = 12.dp, bottom = 4.dp)
                                .semantics { heading() }
                        )
                    }

                    is LauncherListItem.NirantaraRowItem -> {
                        when (listItem.entry) {
                            NirantaraEntry.SEARCH -> NirantaraRow(Icons.Default.Search, stringResource(R.string.search), onClick = viewModel::openSearch)
                            NirantaraEntry.SETTINGS -> NirantaraRow(Icons.Default.Settings, stringResource(R.string.settings), onClick = viewModel::openSettingsScreen)
                        }
                    }

                    is LauncherListItem.AppInfoItem -> {
                        // A caption under the section's rows, on their label column (24 + 40 + 16dp).
                        Text(
                            text = stringResource(R.string.version, listItem.versionName),
                            style = listTextStyle,
                            color = ArusTokens.colors.inkMuted,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(start = 80.dp, top = 4.dp, bottom = 16.dp)
                        )
                    }
                }
            }
        }
        }

        // Wave Alphabet Scrollbar & Morphing Radial Arc (Top Layer)
        WaveAlphabetScrollbar(
            position = state.scrollbarPosition,
            alphabet = state.availableAlphabet,
            currentLetters = { currentLettersState.value },
            focusedLetter = { focusedLetterState.value },
            verticalAlignment = state.scrollbarVerticalAlignment,
            hapticEnabled = state.hapticFeedbackEnabled,
            touchEnabled = state.activeEditingContainerKey == null,
            onDraggingChange = onWaveDraggingChange,
            onFingerWindowY = { y -> fingerWindowY[0] = y },
            onLetterSelected = { letter ->
                railPick = letter
                val targetIndex = if (letter == RAIL_NIRANTARA_ENTRY) {
                    listItems.indexOfFirst { it is LauncherListItem.NirantaraLabelItem }
                } else {
                    listItems.indexOfFirst { it is LauncherListItem.SectionHeaderItem && it.letter == letter }
                }
                if (letter == "★" || targetIndex != -1) {
                    coroutineScope.launch {
                        if (letter == "★") {
                            listState.scrollToItem(0, 0)
                        } else if (letter == RAIL_NIRANTARA_ENTRY) {
                            // The last section cannot rise to the focal line: go to the list's end,
                            // where the rail marks it.
                            listState.scrollToItem(listItems.lastIndex)
                        } else {
                            val viewport = listState.layoutInfo.viewportSize.height.toFloat()
                            val focal = focalOffsetFor(fingerWindowY[0] - listWindowTop[0], viewport)
                            listState.scrollToItem(targetIndex, -focal)
                        }
                    }
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 16.dp, bottom = RAIL_BOTTOM_CLEARANCE)
        )

        // Floating space switcher + search pill (bottom-right, over the list), with the switcher popup
        // anchored right above it; hidden when a sheet, search or settings covers the screen.
        if (!pillCovered) {
            val pillOnLeft = state.scrollbarPosition == ScrollbarPosition.LEFT
            Box(
                modifier = Modifier
                    .align(if (pillOnLeft) Alignment.BottomStart else Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(
                        start = if (pillOnLeft) 12.dp else 0.dp,
                        end = if (pillOnLeft) 0.dp else 12.dp,
                        bottom = 20.dp
                    )
            ) {
                SpacePill(
                    space = state.activeSpace,
                    foreignNotification = state.foreignNotification,
                    onSwitchClick = {
                        if (state.isSpaceSwitcherOpen) viewModel.closeSpaceSwitcher() else viewModel.openSpaceSwitcher()
                    },
                    onSearchClick = viewModel::openSearch
                )
                if (state.isSpaceSwitcherOpen) {
                    SpaceSwitcherPopup(
                        spaces = state.spaces,
                        activeSpaceId = state.activeSpace.id,
                        onSelectSpace = viewModel::switchSpace,
                        onNewSpace = viewModel::openNewSpace,
                        onSpaceSettings = viewModel::openSpaceSettings,
                        onDismissRequest = viewModel::closeSpaceSwitcher,
                        alignStart = pillOnLeft,
                        hasWorkProfile = state.profileStatus.hasWorkProfile,
                        isWorkProfilePaused = state.profileStatus.isWorkProfilePaused,
                        onToggleWorkProfile = viewModel::toggleWorkProfilePaused
                    )
                }
            }
        }

        // 4. Pop-up Shortcuts (Swipe Right)
        state.activePopupApp?.let { app ->
            AppShortcutsPopup(
                app = app,
                anchor = popupAnchor.value,
                shortcuts = state.activePopupShortcuts,
                hasShortcutHostPermission = state.hasShortcutHostPermission,
                getShortcutIconBitmap = viewModel::getShortcutIconBitmap,
                onShortcutClick = viewModel::launchShortcut,
                isShortcutPinned = { viewModel.shortcutRef(it) in state.pinnedShortcutRefs },
                onToggleShortcutPin = viewModel::togglePinnedShortcut,
                onOpenDefaultLauncherSettings = viewModel::openDefaultLauncherSettings,
                onDismissRequest = viewModel::closePopup
            )
        }

        // Folder pop-up (tap a folder row) and folder sheet (hold it, or "Atur folder").
        state.activeFolderPopupId?.let { id -> state.folders.firstOrNull { it.id == id } }?.let { folder ->
            FolderPopup(
                folder = folder,
                anchor = popupAnchor.value,
                getIconBitmap = viewModel::getIconBitmap,
                onAppClick = { app ->
                    viewModel.closeFolderPopup()
                    launchAppGuarded(app, false)
                },
                onAppLongClick = { app ->
                    viewModel.closeFolderPopup()
                    viewModel.openBottomSheet(app)
                },
                onEditFolder = { viewModel.openFolderSheet(folder.id) },
                onDismissRequest = viewModel::closeFolderPopup
            )
        }
        state.activeFolderSheetId?.let { id -> state.folders.firstOrNull { it.id == id } }?.let { folder ->
            val candidates = remember(state.allApps, folder.apps) {
                val inside = folder.apps.map { it.id }.toSet()
                state.allApps.filter { it.id !in inside }
            }
            FolderSheet(
                folder = folder,
                candidates = candidates,
                startEditing = state.folderSheetStartsEditing,
                getIconBitmap = viewModel::getIconBitmap,
                onRename = { name -> viewModel.renameFolder(folder.id, name) },
                onAppClick = { app ->
                    viewModel.closeFolderSheet()
                    launchAppGuarded(app, false)
                },
                onRemoveApp = viewModel::removeAppFromFolder,
                onMoveApp = { app, delta -> viewModel.moveFolderApp(folder.id, app, delta) },
                onAddApp = { app -> viewModel.moveAppToFolder(app, folder.id) },
                onToggleFavorite = { viewModel.toggleFolderFavorite(folder.id) },
                onHide = { viewModel.hideFolder(folder) },
                onDelete = { viewModel.deleteFolder(folder.id) },
                onDismissRequest = viewModel::closeFolderSheet
            )
        }

        state.activeShortcutSheet?.let { shortcut ->
            val ref = viewModel.shortcutRef(shortcut)
            ShortcutSheet(
                shortcut = shortcut,
                app = state.allApps.firstOrNull { it.packageName == shortcut.`package` && it.userHandle == shortcut.userHandle },
                isFavorite = ref in state.favoriteShortcutRefs,
                getShortcutIconBitmap = viewModel::getShortcutIconBitmap,
                onToggleFavorite = { viewModel.toggleShortcutFavorite(shortcut) },
                onHide = { viewModel.hideShortcut(shortcut) },
                onUnpin = { viewModel.togglePinnedShortcut(shortcut) },
                onOpenApp = { app ->
                    viewModel.closeShortcutSheet()
                    viewModel.openBottomSheet(app)
                },
                onDismissRequest = viewModel::closeShortcutSheet
            )
        }

        state.iconPickerApp?.let { app ->
            IconPickerSheet(
                app = app,
                packs = state.installedIconPacks,
                selectedPack = state.iconPack,
                current = state.iconOverrides[app.appKey],
                onPick = { icon -> viewModel.setIconOverride(app, icon) },
                onDismissRequest = viewModel::closeIconPicker
            )
        }

        // 5. App Options BottomSheet (Swipe Left / Long Press)
        state.activeBottomSheetApp?.let { app ->
            AppOptionsBottomSheet(
                app = app,
                shortcuts = state.activeBottomSheetShortcuts,
                hasShortcutHostPermission = state.hasShortcutHostPermission,
                getIconBitmap = viewModel::getIconBitmap,
                getShortcutIconBitmap = viewModel::getShortcutIconBitmap,
                onShortcutClick = viewModel::launchShortcut,
                isShortcutPinned = { viewModel.shortcutRef(it) in state.pinnedShortcutRefs },
                onToggleShortcutPin = viewModel::togglePinnedShortcut,
                onOpenDefaultLauncherSettings = {
                    viewModel.closeBottomSheet()
                    viewModel.openDefaultLauncherSettings()
                },
                onRename = { name -> viewModel.renameApp(app, name) },
                isBadgeMuted = app.appKey in state.badgeMutedApps,
                onToggleBadge = { viewModel.toggleBadgeMuted(app) },
                folders = state.folders,
                currentFolderId = state.appFolderIds[app.id],
                onMoveToFolder = { folderId -> viewModel.moveAppToFolder(app, folderId) },
                onCreateFolder = { viewModel.createFolderWith(app) },
                onRemoveFromFolder = { viewModel.removeAppFromFolder(app) },
                onToggleFavorite = { viewModel.toggleFavorite(app) },
                onAttachOrChangeWidget = {
                    viewModel.closeBottomSheet()
                    viewModel.openWidgetPicker(app)
                },
                onEditWidgets = {
                    // Widgets are removed and resized in the grid's edit mode, not from the sheet.
                    viewModel.closeBottomSheet()
                    viewModel.setActiveEditingContainer("$ACTIVE_EDITING_APP_PREFIX${app.appKey}")
                },
                onAppInfoClick = { viewModel.openAppInfo(app) },
                onUninstallClick = { viewModel.uninstallApp(app) },
                onHideAppClick = { viewModel.toggleHideApp(app) },
                onChangeIconClick = { viewModel.openIconPicker(app) },
                isAppLocked = app.appKey in state.lockedApps,
                canUseBiometricLock = state.canUseBiometricLock,
                onToggleAppLock = {
                    val locked = app.appKey in state.lockedApps
                    if (locked && fragmentActivity != null && AppLockHelper.canAuthenticate(fragmentActivity)) {
                        AppLockHelper.authenticate(
                            activity = fragmentActivity,
                            title = context.getString(R.string.app_lock_disable_title, app.label),
                            subtitle = context.getString(R.string.app_lock_prompt_subtitle),
                            onSuccess = { viewModel.toggleAppLock(app) }
                        )
                    } else {
                        viewModel.toggleAppLock(app)
                    }
                },
                onDismissRequest = viewModel::closeBottomSheet
            )
        }

        // 6. Search Sheet (Learning History & Fuzzy Matching)
        AnimatedVisibility(
            visible = state.isSearchOpen,
            enter = fadeIn(animationSpec = tween(SEARCH_ENTER_DURATION_MS)) + slideInVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { it / SEARCH_SLIDE_DIVISOR },
            exit = fadeOut(animationSpec = tween(SEARCH_EXIT_DURATION_MS)) + slideOutVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { it / SEARCH_SLIDE_DIVISOR }
        ) {
            NirantaraSearchSheet(
                query = state.searchQuery,
                results = state.searchResults,
                recentSearches = state.recentSearches,
                suggestions = state.suggestions,
                getIconBitmap = viewModel::getIconBitmap,
                onQueryChange = viewModel::onSearchQueryChanged,
                onAppSelected = { app -> launchAppGuarded(app, true) },
                onAppLongClick = { app ->
                    viewModel.closeSearch()
                    viewModel.openBottomSheet(app)
                },
                onWebSearchSelected = viewModel::searchWeb,
                onRemoveHistoryItem = viewModel::removeSearchHistoryItem,
                onClearHistory = viewModel::clearSearchHistory,
                onClose = viewModel::closeSearch
            )
        }

        if (showGestureServiceHint) {
            AlertDialog(
                onDismissRequest = { showGestureServiceHint = false },
                title = { Text(stringResource(R.string.gesture_service_title)) },
                text = {
                    Text(
                        stringResource(R.string.gesture_service_body)
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        showGestureServiceHint = false
                        viewModel.openAccessibilitySettings()
                    }) { Text(stringResource(R.string.gesture_service_open)) }
                },
                dismissButton = {
                    TextButton(onClick = { showGestureServiceHint = false }) { Text(stringResource(R.string.action_later)) }
                }
            )
        }

        // 8. Settings Screen
        // The last page shown, so the closing fade still draws it after settingsPage became null.
        val shownSettingsPage = remember { mutableStateOf(SettingsPage.MAIN_HUB) }
        state.settingsPage?.let { shownSettingsPage.value = it }
        AnimatedVisibility(
            visible = state.settingsPage != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            NirantaraSettingsScreen(
                scrollbarPosition = state.scrollbarPosition,
                scrollbarVerticalAlignment = state.scrollbarVerticalAlignment,
                backgroundType = state.backgroundType,
                colorTone = state.colorTone,
                topSpacingMode = state.topSpacingMode,
                hapticFeedbackEnabled = state.hapticFeedbackEnabled,
                allowWidgetResizeBelowMin = state.allowWidgetResizeBelowMin,
                hiddenAppsCount = state.hiddenApps.size + state.hiddenFolders.size + state.hiddenShortcuts.size,
                topWidgetId = state.topWidgetId,
                isNotificationAccessGranted = state.isNotificationAccessGranted,
                customWallpaperBitmap = state.customWallpaperBitmap,
                wallpaperColors = state.wallpaperColors,
                adaptiveAccentColor = state.adaptiveAccentColor,
                solidColorPreset = state.solidColorPreset,
                solidBackgroundColor = state.solidBackgroundColor,
                solidAccentColor = state.solidAccentColor,
                wallpaperFilterOpacity = state.wallpaperFilterOpacity,
                wallpaperFilterColor = state.wallpaperFilterColor,
                onScrollbarPositionChange = viewModel::setScrollbarPosition,
                onScrollbarVerticalAlignmentChange = viewModel::setScrollbarVerticalAlignment,
                onBackgroundTypeChange = viewModel::setBackgroundType,
                onColorToneChange = viewModel::setColorTone,
                onTopSpacingModeChange = viewModel::setTopSpacingMode,
                gestureSwipeDownNotifications = state.gestureSwipeDownNotifications,
                gestureDoubleTapLock = state.gestureDoubleTapLock,
                isGestureServiceEnabled = state.isGestureServiceEnabled,
                onGestureSwipeDownChange = viewModel::setGestureSwipeDownNotifications,
                onGestureDoubleTapLockChange = viewModel::setGestureDoubleTapLock,
                onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
                onHapticFeedbackChange = viewModel::setHapticFeedbackEnabled,
                onAllowWidgetResizeBelowMinChange = viewModel::setAllowWidgetResizeBelowMin,
                onOpenHiddenApps = {
                    if (state.lockHiddenApps && fragmentActivity != null && AppLockHelper.canAuthenticate(fragmentActivity)) {
                        AppLockHelper.authenticate(
                            activity = fragmentActivity,
                            title = context.getString(R.string.hidden_apps_unlock_title),
                            subtitle = context.getString(R.string.app_lock_prompt_subtitle),
                            onSuccess = { viewModel.navigateSettings(SettingsPage.HIDDEN_APPS) }
                        )
                    } else {
                        viewModel.navigateSettings(SettingsPage.HIDDEN_APPS)
                    }
                },
                onClearSearchHistory = viewModel::clearSearchHistory,
                onOpenNotificationAccessSettings = viewModel::openNotificationAccessSettings,
                onAddTopWidgetClick = { viewModel.openWidgetPicker(null) },
                onRemoveTopWidgetClick = { viewModel.removeTopWidget(appWidgetHost) },
                topWidgetCount = state.topWidgetIds.size,
                onPickWallpaperClick = { wallpaperPickerLauncher.launch("image/*") },
                onRemoveWallpaperClick = viewModel::removeCustomWallpaper,
                onAdaptiveAccentColorChange = viewModel::setAdaptiveAccentColor,
                onWallpaperFilterOpacityChange = viewModel::setWallpaperFilterOpacity,
                onWallpaperFilterColorChange = viewModel::setWallpaperFilterColor,
                onSolidPresetChange = viewModel::setSolidPreset,
                onSolidBackgroundColorChange = viewModel::setSolidBackgroundColor,
                onSolidAccentColorChange = viewModel::setSolidAccentColor,
                currentPage = shownSettingsPage.value,
                onNavigate = viewModel::navigateSettings,
                onBack = viewModel::settingsBack,
                hiddenApps = state.hiddenApps,
                iconShape = state.iconShape,
                themedIcons = state.themedIcons,
                hideAppIcons = state.hideAppIcons,
                onIconShapeChange = viewModel::setIconShape,
                onThemedIconsChange = viewModel::setThemedIcons,
                onHideAppIconsChange = viewModel::setHideAppIcons,
                iconPacks = state.installedIconPacks,
                iconPack = state.iconPack,
                onIconPackChange = viewModel::setIconPack,
                forcedMonochrome = state.forcedMonochrome,
                onForcedMonochromeChange = viewModel::setForcedMonochrome,
                webSearchEngine = state.webSearchEngine,
                onWebSearchEngineChange = viewModel::setWebSearchEngine,
                onExportBackupJson = viewModel::exportBackupJson,
                onImportBackupJson = viewModel::importBackupJson,
                lockHiddenApps = state.lockHiddenApps,
                canUseBiometricLock = state.canUseBiometricLock,
                onLockHiddenAppsChange = { enabled ->
                    if (!enabled && state.lockHiddenApps && fragmentActivity != null && AppLockHelper.canAuthenticate(fragmentActivity)) {
                        AppLockHelper.authenticate(
                            activity = fragmentActivity,
                            title = context.getString(R.string.hidden_apps_unlock_title),
                            subtitle = context.getString(R.string.app_lock_prompt_subtitle),
                            onSuccess = { viewModel.setLockHiddenApps(false) }
                        )
                    } else {
                        viewModel.setLockHiddenApps(enabled)
                    }
                },
                hiddenFolders = state.hiddenFolders,
                hiddenShortcuts = state.hiddenShortcuts,
                activeSpaceName = activeSpaceName,
                getShortcutIconBitmap = viewModel::getShortcutIconBitmap,
                onUnhideFolder = viewModel::unhideFolder,
                onUnhideShortcut = viewModel::unhideShortcut,
                getIconBitmap = viewModel::getIconBitmap,
                onUnhideApp = viewModel::unhideApp
            )
        }

        // 8b. Space baru (2-step flow) & Atur space
        AnimatedVisibility(
            visible = state.isNewSpaceOpen,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            NewSpaceScreen(
                allApps = state.allInstalledApps,
                getIconBitmap = viewModel::getIconBitmap,
                onCreateSpace = viewModel::createSpace,
                onClose = viewModel::closeNewSpace
            )
        }
        AnimatedVisibility(
            visible = state.isSpaceSettingsOpen,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            SpaceSettingsScreen(
                spaces = state.spaces,
                initialSpaceId = state.activeSpace.id,
                allApps = state.allInstalledApps,
                spaceItemStates = state.spaceItemStates,
                getIconBitmap = viewModel::getIconBitmap,
                onUpdateSpace = viewModel::updateSpace,
                onSetAppState = viewModel::setSpaceAppState,
                onDeleteSpace = { id -> viewModel.deleteSpace(appWidgetHost, id) },
                onClose = viewModel::closeSpaceSettings,
                hasWorkProfile = state.profileStatus.hasWorkProfile,
                onMoveSpace = viewModel::moveSpace,
                onMoveFavoriteApp = viewModel::moveFavoriteApp
            )
        }

        // 9. Widget Picker Dialog
        if (state.isWidgetPickerOpen) {
            WidgetPickerDialog(
                targetApp = state.widgetPickerTargetApp,
                appWidgetManager = appWidgetManager,
                onDismissRequest = viewModel::closeWidgetPicker,
                onWidgetSelected = { providerInfo, size ->
                    val target = state.widgetPickerTargetApp
                    viewModel.closeWidgetPicker()
                    handleWidgetSelected(target, providerInfo, size)
                }
            )
        }

        // 10. Undo snackbar for a removal (docs/design: "Hapus widget", then "Widget dihapus").
        UndoSnackbar(
            pending = state.pendingUndo,
            onUndo = viewModel::undo,
            onFinish = { token -> viewModel.finishUndo(token, appWidgetHost) },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = ArusTokens.space4, vertical = ArusTokens.space2)
        )

        // 12. Framing a gallery picture before it becomes the wallpaper.
        state.wallpaperDraft?.let { picture ->
            WallpaperFramer(
                picture = picture,
                onConfirm = viewModel::confirmWallpaperDraft,
                onCancel = viewModel::cancelWallpaperDraft
            )
        }

        // 11. Debug-Only Performance Overlay (no-op in release builds)
        perfOverlay?.Render()
    }
}

/**
 * Shows one snackbar per [PendingUndo]. A newer offer cancels the shown one (the view model has
 * already made that one final); otherwise the snackbar ends in [onUndo] or [onFinish].
 */
@Composable
private fun UndoSnackbar(
    pending: PendingUndo?,
    onUndo: (Long) -> Unit,
    onFinish: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val hostState = remember { SnackbarHostState() }
    val currentOnUndo by rememberUpdatedState(onUndo)
    val currentOnFinish by rememberUpdatedState(onFinish)
    val resources = LocalContext.current.resources
    LaunchedEffect(pending?.token) {
        val offer = pending ?: return@LaunchedEffect
        val message = when (offer) {
            is PendingUndo.HiddenApp -> resources.getString(R.string.undo_hidden, offer.app.label)
            is PendingUndo.HiddenItem -> resources.getString(R.string.undo_hidden, offer.label)
            is PendingUndo.RemovedWidget -> resources.getString(R.string.undo_widget)
            is PendingUndo.RemovedWallpaper -> resources.getString(R.string.undo_wallpaper)
        }
        val result = hostState.showSnackbar(message, actionLabel = resources.getString(R.string.undo), duration = SnackbarDuration.Long)
        if (result == SnackbarResult.ActionPerformed) currentOnUndo(offer.token) else currentOnFinish(offer.token)
    }
    val colors = ArusTokens.colors
    SnackbarHost(hostState, modifier = modifier) { data ->
        Snackbar(
            snackbarData = data,
            shape = RoundedCornerShape(ArusTokens.radiusSm),
            containerColor = colors.surfaceRaised,
            contentColor = colors.ink,
            actionColor = colors.arus
        )
    }
}

/**
 * [WavePhysicsEngine.resolveVisibleLetters] allocates a fresh set on every call, and this call site
 * re-runs on every scroll frame because it depends on [LazyListState.layoutInfo]. The result only
 * depends on the visible section bounds, so it is reused while those bounds are unchanged, which
 * also keeps the set identity stable for the rail's per-letter lookup.
 */
private class VisibleLettersCache {
    private var cachedLetters: Array<String>? = null
    private var cachedIndices: IntArray? = null
    private var cachedFallback: Set<String> = emptySet()
    private var cachedFirst: Int = 0
    private var cachedLast: Int = 0
    private var cachedResult: Set<String> = emptySet()

    fun resolve(
        indices: IntArray,
        letters: Array<String>,
        firstVisibleItemIndex: Int,
        lastVisibleItemIndex: Int,
        fallback: Set<String>
    ): Set<String> {
        if (letters === cachedLetters &&
            indices === cachedIndices &&
            fallback == cachedFallback &&
            firstVisibleItemIndex == cachedFirst &&
            lastVisibleItemIndex == cachedLast
        ) {
            return cachedResult
        }
        val result = WavePhysicsEngine.resolveVisibleLetters(
            indices = indices,
            letters = letters,
            firstVisibleItemIndex = firstVisibleItemIndex,
            lastVisibleItemIndex = lastVisibleItemIndex,
            fallback = fallback
        )
        cachedLetters = letters
        cachedIndices = indices
        cachedFallback = fallback
        cachedFirst = firstVisibleItemIndex
        cachedLast = lastVisibleItemIndex
        cachedResult = result
        return result
    }
}

private fun extractViewportWidgetIds(
    visibleItems: List<LazyListItemInfo>,
    listItems: List<LauncherListItem>,
    topWidgetIds: List<Int>
): Set<Int> {
    val result = mutableSetOf<Int>()
    for (item in visibleItems) {
        val listItem = listItems.getOrNull(item.index) ?: continue
        when (listItem) {
            is LauncherListItem.AppWidgetItem -> result.addAll(listItem.app.popupWidgetIds)
            is LauncherListItem.HeaderItem -> result.addAll(topWidgetIds)
            else -> {}
        }
    }
    return result
}

@Composable
private fun ViewportTracker(
    listState: LazyListState,
    listItems: List<LauncherListItem>,
    topWidgetIds: List<Int>,
    /** The header has its own pane (landscape), so its widgets are always on screen. */
    headerAlwaysShown: Boolean = false
) {
    val pauser = remember { WidgetIdlePausers.current() }
    if (pauser == null) return
    LaunchedEffect(listState, listItems, topWidgetIds, headerAlwaysShown) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo }
            .collect { visibleItems ->
                val inList = extractViewportWidgetIds(visibleItems, listItems, topWidgetIds)
                val widgetIds = if (headerAlwaysShown) inList + topWidgetIds else inList
                pauser.setViewportWidgets(widgetIds)
            }
    }
}

private const val LANDSCAPE_HEADER_PANE_FRACTION = 0.45f
private const val SEARCH_ENTER_DURATION_MS = 220
private const val SEARCH_EXIT_DURATION_MS = 180
private const val SEARCH_SLIDE_DIVISOR = 6

