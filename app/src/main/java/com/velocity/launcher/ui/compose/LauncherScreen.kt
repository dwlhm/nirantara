package com.velocity.launcher.ui.compose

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
import com.velocity.launcher.data.BackgroundType
import com.velocity.launcher.data.ColorTone
import com.velocity.launcher.data.ScrollbarPosition
import com.velocity.launcher.data.ThemeMode
import com.velocity.launcher.data.TopSpacingMode
import com.velocity.launcher.ui.compose.components.AppListItem
import com.velocity.launcher.ui.compose.components.AppOptionsBottomSheet
import com.velocity.launcher.ui.compose.components.AppShortcutsPopup
import com.velocity.launcher.ui.compose.components.HiddenAppsScreen
import com.velocity.launcher.ui.compose.components.NirantaraHeader
import com.velocity.launcher.ui.compose.components.NirantaraSearchSheet
import com.velocity.launcher.ui.compose.components.NirantaraSettingsScreen
import com.velocity.launcher.ui.compose.components.WaveAlphabetScrollbar
import com.velocity.launcher.ui.compose.components.WavePhysicsEngine
import com.velocity.launcher.ui.compose.components.WidgetFlowGrid
import com.velocity.launcher.ui.compose.components.WidgetPickerDialog
import com.velocity.launcher.ui.compose.components.WidgetPickerSize
import com.velocity.launcher.ui.theme.SoftTextShadow
import com.velocity.launcher.ui.widget.WidgetViewCache
import kotlinx.coroutines.launch

private data class PendingWidgetConfig(
    val targetAppPackage: String?, // null if top header widget
    val appWidgetId: Int,
    val providerInfo: AppWidgetProviderInfo,
    val isNew: Boolean = true,
    val size: WidgetPickerSize? = null
)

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

    val versionName = remember(context) {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: FALLBACK_VERSION_NAME
        } catch (e: Exception) {
            FALLBACK_VERSION_NAME
        }
    }

    val listItems = remember(state.batteryState, state.favoriteApps, state.alphabetSections, state.activeEditingContainerKey, versionName) {
        buildLauncherListItems(
            batteryState = state.batteryState,
            favoriteApps = state.favoriteApps,
            alphabetSections = state.alphabetSections,
            activeEditingContainerKey = state.activeEditingContainerKey,
            versionName = versionName
        )
    }

    val widgetViewCache = remember { WidgetViewCache() }

    val screenHeight = configuration.screenHeightDp.dp
    val focalOffsetDp = (screenHeight * 0.35f).coerceIn(160.dp, 320.dp)
    val focalOffsetPx = with(density) { focalOffsetDp.roundToPx() }

    val bottomOverscrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset = Offset.Zero

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = Velocity.Zero
        }
    }

    BackHandler(enabled = state.activeEditingContainerKey != null) {
        viewModel.setActiveEditingContainer(null)
    }

    val topSpacerHeight = when (state.topSpacingMode) {
        TopSpacingMode.NORMAL -> (screenHeight * 0.22f).coerceIn(120.dp, 200.dp)
        TopSpacingMode.LARGE -> (screenHeight * 0.32f).coerceIn(180.dp, 300.dp)
        TopSpacingMode.COMPACT -> (screenHeight * 0.10f).coerceIn(50.dp, 100.dp)
        TopSpacingMode.NONE -> 0.dp
    }

    val scrollLookup = remember(listItems) {
        val indices = mutableListOf<Int>()
        val letters = mutableListOf<String>()
        listItems.forEachIndexed { index, listItem ->
            if (listItem is LauncherListItem.SectionHeaderItem) {
                indices.add(index)
                letters.add(listItem.letter)
            }
        }
        Pair<IntArray, Array<String>>(indices.toIntArray(), letters.toTypedArray())
    }

    val currentLettersState = remember(scrollLookup, state.availableAlphabet) {
        derivedStateOf {
            val (indices, letters) = scrollLookup
            val fallback = setOfNotNull(state.availableAlphabet.firstOrNull())
            if (indices.isEmpty()) {
                fallback
            } else {
                val visibleItems = listState.layoutInfo.visibleItemsInfo
                val firstVisible = visibleItems.firstOrNull()?.index ?: listState.firstVisibleItemIndex
                val lastVisible = visibleItems.lastOrNull()?.index ?: firstVisible

                WavePhysicsEngine.resolveVisibleLetters(
                    indices = indices,
                    letters = letters,
                    firstVisibleItemIndex = firstVisible,
                    lastVisibleItemIndex = lastVisible,
                    fallback = fallback
                )
            }
        }
    }

    val focusedLetterState = remember(scrollLookup, state.availableAlphabet) {
        derivedStateOf {
            val (indices, letters) = scrollLookup
            val fallback = state.availableAlphabet.firstOrNull()
            if (indices.isEmpty()) {
                fallback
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

    var pendingWidgetConfig by remember { mutableStateOf<PendingWidgetConfig?>(null) }

    val wallpaperPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            viewModel.onWallpaperPicked(uri)
        }
    }

    // Activity result launcher for Widget Configuration
    val configureWidgetLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val pending = pendingWidgetConfig
        if (pending != null) {
            if (result.resultCode == Activity.RESULT_OK) {
                if (pending.isNew) {
                    if (pending.targetAppPackage != null) {
                        viewModel.addAppPopupWidget(pending.targetAppPackage, pending.appWidgetId)
                    } else {
                        viewModel.addTopWidget(pending.appWidgetId)
                    }
                    val size = pending.size
                    if (size != null) {
                        viewModel.saveWidgetGridPlacement(pending.appWidgetId, 0, 0, size.spanX, size.spanY)
                    }
                }
            } else {
                if (pending.isNew) {
                    appWidgetHost.deleteAppWidgetId(pending.appWidgetId)
                }
            }
            pendingWidgetConfig = null
        }
    }

    // Activity result launcher for Widget Binding Permission
    val bindWidgetLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val pending = pendingWidgetConfig
        if (pending != null) {
            if (result.resultCode == Activity.RESULT_OK) {
                if (pending.providerInfo.configure != null) {
                    val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                        component = pending.providerInfo.configure
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pending.appWidgetId)
                    }
                    configureWidgetLauncher.launch(intent)
                } else {
                    if (pending.isNew) {
                        if (pending.targetAppPackage != null) {
                            viewModel.addAppPopupWidget(pending.targetAppPackage, pending.appWidgetId)
                        } else {
                            viewModel.addTopWidget(pending.appWidgetId)
                        }
                        val size = pending.size
                        if (size != null) {
                            viewModel.saveWidgetGridPlacement(pending.appWidgetId, 0, 0, size.spanX, size.spanY)
                        }
                    }
                    pendingWidgetConfig = null
                }
            } else {
                if (pending.isNew) {
                    appWidgetHost.deleteAppWidgetId(pending.appWidgetId)
                }
                pendingWidgetConfig = null
            }
        }
    }

    val handleWidgetSelected: (AppModel?, AppWidgetProviderInfo, WidgetPickerSize?) -> Unit = { targetApp, providerInfo, size ->
        val appWidgetId = appWidgetHost.allocateAppWidgetId()
        val userHandle = targetApp?.userHandle ?: android.os.Process.myUserHandle()
        val bindAllowed = appWidgetManager.bindAppWidgetIdIfAllowed(
            appWidgetId,
            userHandle,
            providerInfo.provider,
            null
        )

        if (bindAllowed) {
            if (providerInfo.configure != null) {
                pendingWidgetConfig = PendingWidgetConfig(targetApp?.packageName, appWidgetId, providerInfo, isNew = true, size = size)
                val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                    component = providerInfo.configure
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                }
                configureWidgetLauncher.launch(intent)
            } else {
                if (targetApp != null) {
                    viewModel.addAppPopupWidget(targetApp.packageName, appWidgetId)
                } else {
                    viewModel.addTopWidget(appWidgetId)
                }
                if (size != null) {
                    viewModel.saveWidgetGridPlacement(appWidgetId, 0, 0, size.spanX, size.spanY)
                }
            }
        } else {
            pendingWidgetConfig = PendingWidgetConfig(targetApp?.packageName, appWidgetId, providerInfo, isNew = true, size = size)
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, providerInfo.provider)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, userHandle)
            }
            bindWidgetLauncher.launch(intent)
        }
    }

    val handleConfigureExistingWidget: (Int, AppWidgetProviderInfo) -> Unit = { widgetId, providerInfo ->
        if (providerInfo.configure != null) {
            pendingWidgetConfig = PendingWidgetConfig(null, widgetId, providerInfo, isNew = false)
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                component = providerInfo.configure
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            }
            configureWidgetLauncher.launch(intent)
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

    val isSystemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val wallpaper = state.customWallpaperBitmap

    Box(modifier = Modifier.fillMaxSize()) {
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
                when (state.colorTone) {
                    ColorTone.DARK -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.45f))
                        )
                    }
                    ColorTone.LIGHT -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White.copy(alpha = 0.60f))
                        )
                    }
                    ColorTone.SYSTEM -> {
                        val scrimColor = if (isSystemDark) Color.Black.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.60f)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(scrimColor)
                        )
                    }
                    ColorTone.ADAPTIVE -> {
                        if (wallpaper != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.35f))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.20f))
                            )
                        }
                    }
                }
            }
        }

        // Main Vertical Ergonomic Apps List
        LazyColumn(
            state = listState,
            userScrollEnabled = true,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(bottomOverscrollConnection)
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = if (state.scrollbarPosition == ScrollbarPosition.LEFT || state.scrollbarPosition == ScrollbarPosition.BOTH) 40.dp else 4.dp,
                end = if (state.scrollbarPosition == ScrollbarPosition.RIGHT || state.scrollbarPosition == ScrollbarPosition.BOTH) 40.dp else 4.dp,
                top = 8.dp,
                bottom = 16.dp
            )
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
                            NirantaraHeader(
                                batteryState = listItem.batteryState,
                                topWidgetIds = state.topWidgetIds,
                                topWidgetId = state.topWidgetId,
                                activeEditingContainerKey = state.activeEditingContainerKey,
                                widgetsRevision = state.widgetsRevision,
                                allowResizeBelowMin = state.allowWidgetResizeBelowMin,
                                appWidgetHost = appWidgetHost,
                                appWidgetManager = appWidgetManager,
                                widgetViewCache = widgetViewCache,
                                onClockClick = { viewModel.openClock() },
                                onCalendarClick = { viewModel.openCalendar() },
                                onAddTopWidgetClick = { viewModel.openWidgetPicker(null) },
                                onRemoveTopWidgetClick = { widgetId -> viewModel.removeTopWidget(widgetId, appWidgetHost) },
                                onSetActiveEditingContainer = { key -> viewModel.setActiveEditingContainer(key) },
                                onConfigureWidgetClick = { widgetId, providerInfo -> handleConfigureExistingWidget(widgetId, providerInfo) },
                                getWidgetGridPlacement = viewModel::getWidgetGridPlacement,
                                onSaveWidgetGridPlacement = viewModel::saveWidgetGridPlacement,
                                onSaveWidgetPlacements = viewModel::saveWidgetPlacements,
                                onResetWidgetGridPlacement = viewModel::resetWidgetGridPlacement
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }

                    is LauncherListItem.FavoritesLabelItem -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = Color(0xFFFFD700).copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Favorites",
                                style = LocalTextStyle.current.copy(shadow = SoftTextShadow),
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    is LauncherListItem.AppRowItem -> {
                        AppListItem(
                            app = listItem.app,
                            isFavoriteItem = listItem.app.isFavorite,
                            hasNotification = state.packagesWithNotifications.contains(listItem.app.packageName),
                            getIconBitmap = viewModel::getIconBitmap,
                            onClick = remember(listItem.app) { { viewModel.launchApp(listItem.app) } },
                            onSwipeRight = remember(listItem.app) { { viewModel.openPopup(listItem.app) } },
                            onSwipeLeftOrLongPress = remember(listItem.app) { { viewModel.openBottomSheet(listItem.app) } },
                            activeEditingContainerKey = state.activeEditingContainerKey,
                            widgetsRevision = state.widgetsRevision,
                            onSetActiveEditingContainer = { key -> viewModel.setActiveEditingContainer(key) },
                            getWidgetGridPlacement = viewModel::getWidgetGridPlacement,
                            onSaveWidgetGridPlacement = viewModel::saveWidgetGridPlacement,
                            onResetWidgetGridPlacement = viewModel::resetWidgetGridPlacement,
                            getWidgetCustomHeight = viewModel::getWidgetCustomHeight,
                            onSaveWidgetCustomHeight = viewModel::saveWidgetCustomHeight,
                            onConfigureWidgetClick = { widgetId, providerInfo -> handleConfigureExistingWidget(widgetId, providerInfo) },
                            onRemoveWidgetClick = { pkg, widgetId -> viewModel.removeAppPopupWidget(pkg, widgetId, appWidgetHost) },
                            onAddWidgetClick = { targetApp -> viewModel.openWidgetPicker(targetApp) },
                            appWidgetHost = appWidgetHost,
                            appWidgetManager = appWidgetManager
                        )
                    }

                    is LauncherListItem.SectionHeaderItem -> {
                        Text(
                            text = listItem.letter,
                            style = LocalTextStyle.current.copy(shadow = SoftTextShadow),
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .padding(start = 24.dp, top = 12.dp, bottom = 4.dp)
                        )
                    }

                    is LauncherListItem.AppWidgetItem -> {
                        Box(modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight()
                            .padding(horizontal = 16.dp)
                        ) {
                            WidgetFlowGrid(
                                widgetIds = listItem.app.popupWidgetIds,
                                isContainerEditing = state.activeEditingContainerKey == "app_${listItem.app.packageName}",
                                widgetsRevision = state.widgetsRevision,
                                allowResizeBelowMin = state.allowWidgetResizeBelowMin,
                                onTriggerContainerEdit = { viewModel.setActiveEditingContainer("app_${listItem.app.packageName}") },
                                getWidgetGridPlacement = viewModel::getWidgetGridPlacement,
                                onSaveWidgetGridPlacement = viewModel::saveWidgetGridPlacement,
                                onResetWidgetGridPlacement = viewModel::resetWidgetGridPlacement,
                                onSaveWidgetPlacements = viewModel::saveWidgetPlacements,
                                onConfigureWidgetClick = { widgetId, providerInfo -> handleConfigureExistingWidget(widgetId, providerInfo) },
                                onRemoveWidgetClick = { widgetId -> viewModel.removeAppPopupWidget(listItem.app.packageName, widgetId, appWidgetHost) },
                                appWidgetHost = appWidgetHost,
                                appWidgetManager = appWidgetManager,
                                widgetViewCache = widgetViewCache,
                                showAddWidgetButton = state.activeEditingContainerKey == "app_${listItem.app.packageName}",
                                onAddWidgetClick = { viewModel.openWidgetPicker(listItem.app) },
                                onFinishEditing = { viewModel.setActiveEditingContainer(null) }
                            )
                        }
                    }

                    is LauncherListItem.FavoritesSpacerItem -> {
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    is LauncherListItem.BottomShortcutsItem -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
                        ) {
                            // Search shortcut
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f),
                                        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
                                    )
                                    .clickable { viewModel.openSearch() }
                                    .padding(vertical = 14.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = androidx.compose.ui.res.painterResource(id = R.drawable.ic_search),
                                    contentDescription = "Search",
                                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.70f),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Search",
                                    style = LocalTextStyle.current.copy(shadow = SoftTextShadow),
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.70f),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            // Settings shortcut
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f),
                                        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
                                    )
                                    .clickable { viewModel.openSettingsScreen() }
                                    .padding(vertical = 14.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = androidx.compose.ui.res.painterResource(id = R.drawable.ic_settings),
                                    contentDescription = "Settings",
                                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.70f),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Settings",
                                    style = LocalTextStyle.current.copy(shadow = SoftTextShadow),
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.70f),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    is LauncherListItem.AppInfoItem -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Nirantara",
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.35f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = listItem.versionName,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.25f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Normal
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
            onLetterSelected = { letter ->
                when (letter) {
                    "🔍" -> viewModel.openSearch()
                    "⚙" -> viewModel.openSettingsScreen()
                    else -> {
                        val targetIndex = listItems.indexOfFirst { it is LauncherListItem.SectionHeaderItem && it.letter == letter }
                        if (letter == "★" || targetIndex != -1) {
                            coroutineScope.launch {
                                if (letter == "★") {
                                    listState.scrollToItem(0, 0)
                                } else {
                                    listState.scrollToItem(targetIndex, -focalOffsetPx)
                                }
                            }
                        }
                    }
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(vertical = 16.dp)
        )

        // 4. Pop-up Shortcuts (Swipe Right)
        state.activePopupApp?.let { app ->
            AppShortcutsPopup(
                app = app,
                shortcuts = state.activePopupShortcuts,
                hasShortcutHostPermission = state.hasShortcutHostPermission,
                getIconBitmap = viewModel::getIconBitmap,
                getShortcutIconBitmap = viewModel::getShortcutIconBitmap,
                onShortcutClick = viewModel::launchShortcut,
                onOpenDefaultLauncherSettings = viewModel::openDefaultLauncherSettings,
                onDismissRequest = viewModel::closePopup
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
                onOpenDefaultLauncherSettings = {
                    viewModel.closeBottomSheet()
                    viewModel.openDefaultLauncherSettings()
                },
                onToggleFavorite = { viewModel.toggleFavorite(app) },
                onAttachOrChangeWidget = {
                    viewModel.closeBottomSheet()
                    viewModel.openWidgetPicker(app)
                },
                onRemoveWidget = {
                    app.popupWidgetIds.forEach { widgetId ->
                        viewModel.removeAppPopupWidget(app.packageName, widgetId, appWidgetHost)
                    }
                    viewModel.closeBottomSheet()
                },
                onAppInfoClick = { viewModel.openAppInfo(app) },
                onUninstallClick = { viewModel.uninstallApp(app) },
                onHideAppClick = { viewModel.toggleHideApp(app) },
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
                frequentlyUsedApps = state.frequentlyUsedApps,
                getIconBitmap = viewModel::getIconBitmap,
                onQueryChange = viewModel::onSearchQueryChanged,
                onAppSelected = { app -> viewModel.launchApp(app, fromSearch = true) },
                onWebSearchSelected = viewModel::searchWeb,
                onRemoveHistoryItem = viewModel::removeSearchHistoryItem,
                onClearHistory = viewModel::clearSearchHistory,
                onClose = viewModel::closeSearch
            )
        }

        // 7. Hidden Apps Management Screen
        AnimatedVisibility(
            visible = state.isHiddenAppsOpen,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            HiddenAppsScreen(
                hiddenApps = state.hiddenApps,
                getIconBitmap = viewModel::getIconBitmap,
                onUnhideApp = viewModel::unhideApp,
                onClose = viewModel::closeHiddenAppsScreen
            )
        }

        // 8. Settings Screen
        AnimatedVisibility(
            visible = state.isSettingsOpen,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            NirantaraSettingsScreen(
                scrollbarPosition = state.scrollbarPosition,
                scrollbarVerticalAlignment = state.scrollbarVerticalAlignment,
                themeMode = state.themeMode,
                backgroundType = state.backgroundType,
                colorTone = state.colorTone,
                topSpacingMode = state.topSpacingMode,
                hapticFeedbackEnabled = state.hapticFeedbackEnabled,
                allowWidgetResizeBelowMin = state.allowWidgetResizeBelowMin,
                hiddenAppsCount = state.hiddenApps.size,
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
                onThemeModeChange = viewModel::setThemeMode,
                onBackgroundTypeChange = viewModel::setBackgroundType,
                onColorToneChange = viewModel::setColorTone,
                onTopSpacingModeChange = viewModel::setTopSpacingMode,
                onHapticFeedbackChange = viewModel::setHapticFeedbackEnabled,
                onAllowWidgetResizeBelowMinChange = viewModel::setAllowWidgetResizeBelowMin,
                onOpenHiddenApps = {
                    viewModel.closeSettingsScreen()
                    viewModel.openHiddenAppsScreen()
                },
                onClearSearchHistory = viewModel::clearSearchHistory,
                onOpenNotificationAccessSettings = viewModel::openNotificationAccessSettings,
                onAddTopWidgetClick = { viewModel.openWidgetPicker(null) },
                onRemoveTopWidgetClick = { viewModel.removeTopWidget() },
                onPickWallpaperClick = { wallpaperPickerLauncher.launch("image/*") },
                onRemoveWallpaperClick = viewModel::removeCustomWallpaper,
                onAdaptiveAccentColorChange = viewModel::setAdaptiveAccentColor,
                onWallpaperFilterOpacityChange = viewModel::setWallpaperFilterOpacity,
                onWallpaperFilterColorChange = viewModel::setWallpaperFilterColor,
                onSolidPresetChange = viewModel::setSolidPreset,
                onSolidBackgroundColorChange = viewModel::setSolidBackgroundColor,
                onSolidAccentColorChange = viewModel::setSolidAccentColor,
                onClose = viewModel::closeSettingsScreen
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
    }
}

private const val SEARCH_ENTER_DURATION_MS = 220
private const val SEARCH_EXIT_DURATION_MS = 180
private const val SEARCH_SLIDE_DIVISOR = 6
private const val FALLBACK_VERSION_NAME = "0.0.0"

