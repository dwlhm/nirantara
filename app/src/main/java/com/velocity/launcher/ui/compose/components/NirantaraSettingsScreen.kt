package com.velocity.launcher.ui.compose.components

import com.velocity.launcher.ui.theme.ArusTokens
import com.velocity.launcher.R
import com.velocity.launcher.data.IconShape
import androidx.compose.ui.res.stringResource
import com.velocity.launcher.util.appVersionName
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Brightness2
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.ViewHeadline
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.velocity.launcher.ui.gestures.HomeGestures
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import com.velocity.launcher.data.AppModel
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.velocity.launcher.data.BackgroundType
import com.velocity.launcher.data.ColorTone
import com.velocity.launcher.data.ScrollbarPosition
import com.velocity.launcher.data.ScrollbarVerticalAlignment
import com.velocity.launcher.data.SolidColorPreset
import com.velocity.launcher.data.TopSpacingMode
import com.velocity.launcher.data.WebSearchEngine
import com.velocity.launcher.data.WallpaperColorExtractor
import com.velocity.launcher.util.DefaultLauncherHelper
import kotlin.math.roundToInt

enum class SettingsPage {
    MAIN_HUB,
    LOOK_AND_FEEL,
    REACHABILITY,
    SCROLLBAR,
    APPS_SEARCH,
    SYSTEM,
    HIDDEN_APPS
}

/** How many backs lead from this page to the hub; orders the slide direction between pages. */
private fun SettingsPage.depth(): Int = generateSequence(backTarget()) { it.backTarget() }.count()

/** The page back leads to from this one, or null when back closes settings. */
fun SettingsPage.backTarget(): SettingsPage? = when (this) {
    SettingsPage.MAIN_HUB -> null
    SettingsPage.HIDDEN_APPS -> SettingsPage.APPS_SEARCH
    else -> SettingsPage.MAIN_HUB
}

// Curated Accent Palette for Quick Selection
val CURATED_ACCENT_COLORS: List<Color> = listOf(
    Color(0xFF6366F1), // Royal Indigo
    Color(0xFF38BDF8), // Sky Blue
    Color(0xFF10B981), // Emerald Mint
    Color(0xFFF97316), // Sunset Coral
    Color(0xFFF43F5E), // Rose Pink
    Color(0xFFF59E0B), // Amber Gold
    Color(0xFF8B5CF6), // Violet Purple
    Color(0xFFEF4444), // Crimson Red
    Color(0xFF14B8A6), // Teal Cyan
    Color(0xFF94A3B8)  // Slate Silver
)

// Curated Wallpaper Filter Layer Colors
val CURATED_WALLPAPER_FILTER_COLORS: List<Color> = listOf(
    Color(0xFF000000), // Hitam
    Color(0xFF1E293B), // Charcoal
    Color(0xFF0F172A), // Midnight Navy
    Color(0xFF2D1B16), // Espresso
    Color(0xFFFFFFFF)  // Putih / Frost Light
)

// Curated Solid Background Colors for Custom Solid Mode
val CURATED_SOLID_BG_COLORS: List<Color> = listOf(
    Color(0xFF000000), // AMOLED Black
    Color(0xFF121212), // Deep Charcoal
    Color(0xFF0F172A), // Navy Slate
    Color(0xFF1E1E2E), // Midnight Slate
    Color(0xFF064E3B), // Forest Dark
    Color(0xFFF8F9FA), // Clean Light
    Color(0xFFFFFBEB), // Warm Cream
    Color(0xFFF1F5F9)  // Silver Light
)

@Composable
fun NirantaraSettingsScreen(
    scrollbarPosition: ScrollbarPosition,
    scrollbarVerticalAlignment: ScrollbarVerticalAlignment,
    backgroundType: BackgroundType = BackgroundType.WALLPAPER,
    colorTone: ColorTone = ColorTone.ADAPTIVE,
    topSpacingMode: TopSpacingMode,
    hapticFeedbackEnabled: Boolean,
    allowWidgetResizeBelowMin: Boolean,
    hiddenAppsCount: Int,
    topWidgetId: Int = -1,
    isNotificationAccessGranted: Boolean = false,
    customWallpaperBitmap: ImageBitmap? = null,
    wallpaperColors: List<Color> = emptyList(),
    adaptiveAccentColor: Color? = null,
    solidColorPreset: SolidColorPreset = SolidColorPreset.AMOLED_BLACK,
    solidBackgroundColor: Color = Color(0xFF000000),
    solidAccentColor: Color = Color(0xFF818CF8),
    wallpaperFilterOpacity: Float = 0.40f,
    wallpaperFilterColor: Color = Color.Black,
    onScrollbarPositionChange: (ScrollbarPosition) -> Unit,
    onScrollbarVerticalAlignmentChange: (ScrollbarVerticalAlignment) -> Unit,
    onBackgroundTypeChange: (BackgroundType) -> Unit = {},
    onColorToneChange: (ColorTone) -> Unit = {},
    onTopSpacingModeChange: (TopSpacingMode) -> Unit,
    gestureSwipeDownNotifications: Boolean = true,
    gestureDoubleTapLock: Boolean = false,
    isGestureServiceEnabled: Boolean = false,
    onGestureSwipeDownChange: (Boolean) -> Unit = {},
    onGestureDoubleTapLockChange: (Boolean) -> Unit = {},
    onOpenAccessibilitySettings: () -> Unit = {},
    onHapticFeedbackChange: (Boolean) -> Unit,
    onAllowWidgetResizeBelowMinChange: (Boolean) -> Unit,
    onOpenHiddenApps: () -> Unit,
    onClearSearchHistory: () -> Unit,
    onOpenNotificationAccessSettings: () -> Unit = {},
    onAddTopWidgetClick: () -> Unit = {},
    onRemoveTopWidgetClick: () -> Unit = {},
    topWidgetCount: Int = if (topWidgetId != -1) 1 else 0,
    onPickWallpaperClick: () -> Unit = {},
    onRemoveWallpaperClick: () -> Unit = {},
    onAdaptiveAccentColorChange: (Color?) -> Unit = {},
    onWallpaperFilterOpacityChange: (Float) -> Unit = {},
    onWallpaperFilterColorChange: (Color) -> Unit = {},
    onSolidPresetChange: (SolidColorPreset) -> Unit = {},
    onSolidBackgroundColorChange: (Color) -> Unit = {},
    onSolidAccentColorChange: (Color) -> Unit = {},
    currentPage: SettingsPage,
    onNavigate: (SettingsPage) -> Unit,
    onBack: () -> Unit,
    hiddenApps: List<AppModel> = emptyList(),
    iconShape: IconShape = IconShape.SYSTEM,
    themedIcons: Boolean = false,
    hideAppIcons: Boolean = false,
    onIconShapeChange: (IconShape) -> Unit = {},
    onThemedIconsChange: (Boolean) -> Unit = {},
    onHideAppIconsChange: (Boolean) -> Unit = {},
    iconPacks: List<com.velocity.launcher.data.InstalledIconPack> = emptyList(),
    iconPack: String? = null,
    onIconPackChange: (String?) -> Unit = {},
    forcedMonochrome: Boolean = false,
    onForcedMonochromeChange: (Boolean) -> Unit = {},
    webSearchEngine: WebSearchEngine = WebSearchEngine.SYSTEM,
    onWebSearchEngineChange: (WebSearchEngine) -> Unit = {},
    onExportBackupJson: () -> String = { "" },
    onImportBackupJson: (String) -> Boolean = { false },
    lockHiddenApps: Boolean = false,
    canUseBiometricLock: Boolean = false,
    onLockHiddenAppsChange: (Boolean) -> Unit = {},
    hiddenFolders: List<com.velocity.launcher.ui.compose.FolderModel> = emptyList(),
    hiddenShortcuts: List<android.content.pm.ShortcutInfo> = emptyList(),
    activeSpaceName: String = "",
    getShortcutIconBitmap: (android.content.pm.ShortcutInfo) -> ImageBitmap? = { null },
    onUnhideFolder: (com.velocity.launcher.ui.compose.FolderModel) -> Unit = {},
    onUnhideShortcut: (android.content.pm.ShortcutInfo) -> Unit = {},
    getIconBitmap: (AppModel) -> ImageBitmap? = { null },
    onUnhideApp: (AppModel) -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Back goes to the parent page (SettingsPage.backTarget), closing settings from the hub.
    BackHandler(onBack = onBack)

    val configuration = LocalConfiguration.current
    val topReachabilitySpacer = (configuration.screenHeightDp.dp * 0.12f).coerceIn(60.dp, 120.dp)

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.98f)
    ) {
        AnimatedContent(
            targetState = currentPage,
            transitionSpec = {
                if (targetState.depth() < initialState.depth()) {
                    (slideInHorizontally(animationSpec = tween(280)) { width -> -width / 3 } + fadeIn(animationSpec = tween(280)))
                        .togetherWith(slideOutHorizontally(animationSpec = tween(280)) { width -> width } + fadeOut(animationSpec = tween(200)))
                } else {
                    (slideInHorizontally(animationSpec = tween(280)) { width -> width } + fadeIn(animationSpec = tween(280)))
                        .togetherWith(slideOutHorizontally(animationSpec = tween(280)) { width -> -width / 3 } + fadeOut(animationSpec = tween(200)))
                }.using(
                    SizeTransform(clip = false)
                )
            },
            label = "SettingsPageTransition",
            modifier = Modifier.fillMaxSize()
        ) { page ->
            when (page) {
                SettingsPage.MAIN_HUB -> {
                    MainHubPage(
                        backgroundType = backgroundType,
                        colorTone = colorTone,
                        solidColorPreset = solidColorPreset,
                        topSpacingMode = topSpacingMode,
                        scrollbarPosition = scrollbarPosition,
                        scrollbarVerticalAlignment = scrollbarVerticalAlignment,
                        hapticFeedbackEnabled = hapticFeedbackEnabled,
                        hiddenAppsCount = hiddenAppsCount,
                        topWidgetId = topWidgetId,
                        topReachabilitySpacer = topReachabilitySpacer,
                        onNavigate = onNavigate,
                        // On the hub, back closes settings.
                        onClose = onBack
                    )
                }
                SettingsPage.LOOK_AND_FEEL -> {
                    LookAndFeelSubPage(
                        backgroundType = backgroundType,
                        colorTone = colorTone,
                        customWallpaperBitmap = customWallpaperBitmap,
                        wallpaperColors = wallpaperColors,
                        adaptiveAccentColor = adaptiveAccentColor,
                        solidColorPreset = solidColorPreset,
                        solidBackgroundColor = solidBackgroundColor,
                        solidAccentColor = solidAccentColor,
                        wallpaperFilterOpacity = wallpaperFilterOpacity,
                        wallpaperFilterColor = wallpaperFilterColor,
                        topReachabilitySpacer = topReachabilitySpacer,
                        onBackgroundTypeChange = onBackgroundTypeChange,
                        onColorToneChange = onColorToneChange,
                        onPickWallpaperClick = onPickWallpaperClick,
                        onRemoveWallpaperClick = onRemoveWallpaperClick,
                        onAdaptiveAccentColorChange = onAdaptiveAccentColorChange,
                        onWallpaperFilterOpacityChange = onWallpaperFilterOpacityChange,
                        onWallpaperFilterColorChange = onWallpaperFilterColorChange,
                        onSolidPresetChange = onSolidPresetChange,
                        onSolidBackgroundColorChange = onSolidBackgroundColorChange,
                        onSolidAccentColorChange = onSolidAccentColorChange,
                        iconShape = iconShape,
                        themedIcons = themedIcons,
                        hideAppIcons = hideAppIcons,
                        onIconShapeChange = onIconShapeChange,
                        onThemedIconsChange = onThemedIconsChange,
                        onHideAppIconsChange = onHideAppIconsChange,
                        iconPacks = iconPacks,
                        iconPack = iconPack,
                        onIconPackChange = onIconPackChange,
                        forcedMonochrome = forcedMonochrome,
                        onForcedMonochromeChange = onForcedMonochromeChange,
                        onBack = onBack
                    )
                }
                SettingsPage.REACHABILITY -> {
                    ReachabilitySubPage(
                        topSpacingMode = topSpacingMode,
                        topReachabilitySpacer = topReachabilitySpacer,
                        onTopSpacingModeChange = onTopSpacingModeChange,
                        gestureSwipeDownNotifications = gestureSwipeDownNotifications,
                        gestureDoubleTapLock = gestureDoubleTapLock,
                        isGestureServiceEnabled = isGestureServiceEnabled,
                        onGestureSwipeDownChange = onGestureSwipeDownChange,
                        onGestureDoubleTapLockChange = onGestureDoubleTapLockChange,
                        onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                        onBack = onBack
                    )
                }
                SettingsPage.SCROLLBAR -> {
                    ScrollbarSubPage(
                        scrollbarPosition = scrollbarPosition,
                        scrollbarVerticalAlignment = scrollbarVerticalAlignment,
                        hapticFeedbackEnabled = hapticFeedbackEnabled,
                        topReachabilitySpacer = topReachabilitySpacer,
                        onScrollbarPositionChange = onScrollbarPositionChange,
                        onScrollbarVerticalAlignmentChange = onScrollbarVerticalAlignmentChange,
                        onHapticFeedbackChange = onHapticFeedbackChange,
                        onBack = onBack
                    )
                }
                SettingsPage.APPS_SEARCH -> {
                    AppsSearchSubPage(
                        topWidgetCount = topWidgetCount,
                        hiddenAppsCount = hiddenAppsCount,
                        isNotificationAccessGranted = isNotificationAccessGranted,
                        allowWidgetResizeBelowMin = allowWidgetResizeBelowMin,
                        topReachabilitySpacer = topReachabilitySpacer,
                        onAddTopWidgetClick = onAddTopWidgetClick,
                        onRemoveTopWidgetClick = onRemoveTopWidgetClick,
                        onOpenHiddenApps = onOpenHiddenApps,
                        onClearSearchHistory = onClearSearchHistory,
                        onOpenNotificationAccessSettings = onOpenNotificationAccessSettings,
                        onAllowWidgetResizeBelowMinChange = onAllowWidgetResizeBelowMinChange,
                        webSearchEngine = webSearchEngine,
                        onWebSearchEngineChange = onWebSearchEngineChange,
                        lockHiddenApps = lockHiddenApps,
                        canUseBiometricLock = canUseBiometricLock,
                        onLockHiddenAppsChange = onLockHiddenAppsChange,
                        onBack = onBack
                    )
                }
                SettingsPage.SYSTEM -> {
                    SystemSubPage(
                        topReachabilitySpacer = topReachabilitySpacer,
                        onExportBackupJson = onExportBackupJson,
                        onImportBackupJson = onImportBackupJson,
                        onBack = onBack
                    )
                }
                SettingsPage.HIDDEN_APPS -> {
                    HiddenAppsScreen(
                        hiddenApps = hiddenApps,
                        hiddenFolders = hiddenFolders,
                        hiddenShortcuts = hiddenShortcuts,
                        spaceName = activeSpaceName,
                        getShortcutIconBitmap = getShortcutIconBitmap,
                        onUnhideFolder = onUnhideFolder,
                        onUnhideShortcut = onUnhideShortcut,
                        getIconBitmap = getIconBitmap,
                        onUnhideApp = onUnhideApp,
                        onClose = onBack
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 1. Main Hub Screen
// ---------------------------------------------------------------------------
@Composable
private fun MainHubPage(
    backgroundType: BackgroundType,
    colorTone: ColorTone,
    solidColorPreset: SolidColorPreset,
    topSpacingMode: TopSpacingMode,
    scrollbarPosition: ScrollbarPosition,
    scrollbarVerticalAlignment: ScrollbarVerticalAlignment,
    hapticFeedbackEnabled: Boolean,
    hiddenAppsCount: Int,
    topWidgetId: Int,
    topReachabilitySpacer: Dp,
    onNavigate: (SettingsPage) -> Unit,
    onClose: () -> Unit
) {
    val bgSummary = when (backgroundType) {
        BackgroundType.WALLPAPER -> stringResource(R.string.bg_wallpaper)
        BackgroundType.SOLID -> stringResource(R.string.bg_solid_summary, solidColorPreset.localizedName())
    }
    val toneSummary = when (colorTone) {
        ColorTone.ADAPTIVE -> stringResource(R.string.tone_adaptive)
        ColorTone.DARK -> stringResource(R.string.tone_dark)
        ColorTone.LIGHT -> stringResource(R.string.tone_light)
        ColorTone.SYSTEM -> stringResource(R.string.tone_system)
    }
    val themeSubtitle = if (backgroundType == BackgroundType.SOLID) bgSummary else stringResource(R.string.summary_pair, bgSummary, toneSummary)

    val reachabilitySubtitle = when (topSpacingMode) {
        TopSpacingMode.NORMAL -> stringResource(R.string.reach_summary, stringResource(R.string.reach_normal).lowercase())
        TopSpacingMode.LARGE -> stringResource(R.string.reach_summary, stringResource(R.string.reach_large).lowercase())
        TopSpacingMode.COMPACT -> stringResource(R.string.reach_summary, stringResource(R.string.reach_compact).lowercase())
        TopSpacingMode.NONE -> stringResource(R.string.reach_summary, stringResource(R.string.reach_none).lowercase())
    }

    val posLabel = when (scrollbarPosition) {
        ScrollbarPosition.RIGHT -> stringResource(R.string.scrollbar_right)
        ScrollbarPosition.LEFT -> stringResource(R.string.scrollbar_left)
        ScrollbarPosition.BOTH -> stringResource(R.string.scrollbar_both)
    }
    val alignLabel = when (scrollbarVerticalAlignment) {
        ScrollbarVerticalAlignment.BOTTOM -> stringResource(R.string.rail_bottom)
        ScrollbarVerticalAlignment.CENTER -> stringResource(R.string.rail_center)
        ScrollbarVerticalAlignment.TOP -> stringResource(R.string.rail_top)
    }
    val hapticLabel = if (hapticFeedbackEnabled) stringResource(R.string.haptic_on) else stringResource(R.string.haptic_off)
    val scrollbarSubtitle = stringResource(R.string.summary_triple, posLabel, alignLabel, hapticLabel)

    val widgetSummary = if (topWidgetId != -1) stringResource(R.string.header_widget_on) else stringResource(R.string.header_widget_set)
    val appsSubtitle = stringResource(R.string.summary_pair, widgetSummary, stringResource(R.string.hidden_count_summary, hiddenAppsCount))
    val context = LocalContext.current
    val isDefaultLauncher by rememberIsDefaultLauncher()
    val versionName = remember(context) { context.appVersionName() }
    // What is true now: "Jadikan default" only while it is not, and the real version.
    val systemSubtitle = stringResource(R.string.summary_pair, if (isDefaultLauncher) stringResource(R.string.default_launcher_on) else stringResource(R.string.default_launcher_make), stringResource(R.string.version, versionName))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            // Ergonomic Reachability Top Spacer & Header
            item(key = "hub_top_header") {
                Spacer(modifier = Modifier.height(topReachabilitySpacer))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.offset(x = (-8).dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.settings_close),
                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.title_settings),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.95f),
                            letterSpacing = (-0.5).sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.settings_subtitle),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            // 1. Tampilan (Look & Feel)
            item(key = "hub_look_and_feel") {
                HubCategoryRow(
                    icon = Icons.Default.Palette,
                    title = stringResource(R.string.settings_appearance),
                    subtitle = themeSubtitle,
                    onClick = { onNavigate(SettingsPage.LOOK_AND_FEEL) }
                )
            }

            // 2. Ergonomi & Tata Letak (Reachability & Spacing)
            item(key = "hub_reachability") {
                HubCategoryRow(
                    icon = Icons.Default.TouchApp,
                    title = stringResource(R.string.settings_reach),
                    subtitle = reachabilitySubtitle,
                    onClick = { onNavigate(SettingsPage.REACHABILITY) }
                )
            }

            // 3. Scrollbar & Haptik (Alphabet Wave Indexer)
            item(key = "hub_scrollbar") {
                HubCategoryRow(
                    icon = Icons.Default.ViewHeadline,
                    title = stringResource(R.string.settings_rail),
                    subtitle = scrollbarSubtitle,
                    onClick = { onNavigate(SettingsPage.SCROLLBAR) }
                )
            }

            // 4. Aplikasi & Pencarian (Apps & Search)
            item(key = "hub_apps_search") {
                HubCategoryRow(
                    icon = Icons.Default.Apps,
                    title = stringResource(R.string.settings_apps),
                    subtitle = appsSubtitle,
                    onClick = { onNavigate(SettingsPage.APPS_SEARCH) }
                )
            }

            // 5. Sistem & Peluncur Default (System)
            item(key = "hub_system") {
                HubCategoryRow(
                    icon = Icons.Default.Settings,
                    title = stringResource(R.string.settings_system),
                    subtitle = systemSubtitle,
                    onClick = { onNavigate(SettingsPage.SYSTEM) }
                )
            }
        }
    }
}

@Composable
private fun HubCategoryRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.04f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                    lineHeight = 16.sp
                )
            }
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.35f),
            modifier = Modifier.size(20.dp)
        )
    }
}

// ---------------------------------------------------------------------------
// 2. Tampilan Sub-page (Look & Feel - Option 1: 2 Clean Sections)
// ---------------------------------------------------------------------------
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LookAndFeelSubPage(
    backgroundType: BackgroundType,
    colorTone: ColorTone,
    customWallpaperBitmap: ImageBitmap?,
    wallpaperColors: List<Color>,
    adaptiveAccentColor: Color?,
    solidColorPreset: SolidColorPreset,
    solidBackgroundColor: Color,
    solidAccentColor: Color,
    wallpaperFilterOpacity: Float = 0.40f,
    wallpaperFilterColor: Color = Color.Black,
    topReachabilitySpacer: Dp,
    onBackgroundTypeChange: (BackgroundType) -> Unit,
    onColorToneChange: (ColorTone) -> Unit,
    onPickWallpaperClick: () -> Unit,
    onRemoveWallpaperClick: () -> Unit,
    onAdaptiveAccentColorChange: (Color?) -> Unit,
    onWallpaperFilterOpacityChange: (Float) -> Unit = {},
    onWallpaperFilterColorChange: (Color) -> Unit = {},
    onSolidPresetChange: (SolidColorPreset) -> Unit,
    onSolidBackgroundColorChange: (Color) -> Unit,
    onSolidAccentColorChange: (Color) -> Unit,
    iconShape: IconShape = IconShape.SYSTEM,
    themedIcons: Boolean = false,
    hideAppIcons: Boolean = false,
    onIconShapeChange: (IconShape) -> Unit = {},
    onThemedIconsChange: (Boolean) -> Unit = {},
    onHideAppIconsChange: (Boolean) -> Unit = {},
    iconPacks: List<com.velocity.launcher.data.InstalledIconPack> = emptyList(),
    iconPack: String? = null,
    onIconPackChange: (String?) -> Unit = {},
    forcedMonochrome: Boolean = false,
    onForcedMonochromeChange: (Boolean) -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 36.dp)
        ) {
            // Top Header & Back Button
            item(key = "theme_top_header") {
                Spacer(modifier = Modifier.height(topReachabilitySpacer))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.offset(x = (-8).dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_appearance),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.95f),
                            letterSpacing = (-0.5).sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.appearance_subtitle),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            // =========================================================================
            // SEKSI 1: LATAR BELAKANG (BACKGROUND)
            // =========================================================================
            item(key = "section_background_header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Wallpaper,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.background),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.95f)
                        )
                    }
                    Text(
                        text = stringResource(R.string.background_subtitle),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                    )
                }
            }

            // Background Type Segmented Control
            item(key = "background_type_segmented_control") {
                FlatSegmentedControl(
                    items = listOf(BackgroundType.WALLPAPER, BackgroundType.SOLID),
                    selectedItem = backgroundType,
                    onItemSelected = onBackgroundTypeChange,
                    labelProvider = { type ->
                        when (type) {
                            BackgroundType.WALLPAPER -> stringResource(R.string.bg_wallpaper)
                            BackgroundType.SOLID -> stringResource(R.string.bg_solid)
                        }
                    }
                )
            }

            // Background Type Content Card
            item(key = "background_type_content") {
                AnimatedContent(
                    targetState = backgroundType,
                    label = "BackgroundTypeTransition"
                ) { currentBgType ->
                    when (currentBgType) {
                        BackgroundType.WALLPAPER -> {
                            // Three cards side by side, one level deep: picture, system wallpaper and
                            // filter used to sit inside a fourth card (docs/design: no card in a card).
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(ArusTokens.space2)
                            ) {
                                // Wallpaper Status / Thumbnail Preview
                                WallpaperPickerRow(
                                    customWallpaperBitmap = customWallpaperBitmap,
                                    onPickClick = onPickWallpaperClick,
                                    onRemoveClick = onRemoveWallpaperClick
                                )

                                // System Wallpaper Button
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(ArusTokens.radiusMd))
                                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.05f))
                                        .clickable { WallpaperColorExtractor.openSystemWallpaperChooser(context) }
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Settings,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column {
                                            Text(
                                                text = stringResource(R.string.system_wallpaper),
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = stringResource(R.string.system_wallpaper_subtitle),
                                                fontSize = 13.sp,
                                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                                            )
                                        }
                                    }

                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                // Lapisan Filter Wallpaper
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(ArusTokens.radiusMd))
                                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.05f))
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = stringResource(R.string.filter),
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
                                        )
                                        Text(
                                            text = stringResource(R.string.filter_subtitle),
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                                            lineHeight = 16.sp
                                        )
                                    }

                                    // Opacity Row & Controls
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = stringResource(R.string.filter_strength),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                                            )
                                            Text(
                                                text = stringResource(R.string.percent, (wallpaperFilterOpacity * 100).roundToInt()),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }

                                        Slider(
                                            value = wallpaperFilterOpacity,
                                            onValueChange = onWallpaperFilterOpacityChange,
                                            valueRange = 0f..1f,
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                    }

                                    // Color Selector Row
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = stringResource(R.string.filter_color),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                                        )

                                        val filterColorOptions = remember(wallpaperColors) {
                                            val list = CURATED_WALLPAPER_FILTER_COLORS.toMutableList()
                                            wallpaperColors.forEach { col ->
                                                if (col !in list) {
                                                    list.add(col)
                                                }
                                            }
                                            list
                                        }

                                        LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            contentPadding = PaddingValues(vertical = 4.dp)
                                        ) {
                                            items(filterColorOptions) { col ->
                                                val isSelected = wallpaperFilterColor == col
                                                ColorSwatchButton(
                                                    color = col,
                                                    isSelected = isSelected,
                                                    showBorder = true,
                                                    onClick = { onWallpaperFilterColorChange(col) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        BackgroundType.SOLID -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.04f))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.solid_presets),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
                                )

                                // Preset Buttons Grid / FlowRow
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SolidColorPreset.entries.forEach { preset ->
                                        val isSelected = solidColorPreset == preset
                                        val presetBg = when (preset) {
                                            SolidColorPreset.AMOLED_BLACK -> Color(0xFF000000)
                                            SolidColorPreset.DEEP_CHARCOAL -> Color(0xFF121212)
                                            SolidColorPreset.MIDNIGHT_SLATE -> Color(0xFF1E1E2E)
                                            SolidColorPreset.CLEAN_LIGHT -> Color(0xFFF8F9FA)
                                            SolidColorPreset.CUSTOM -> solidBackgroundColor
                                        }
                                        val isDark = presetBg.luminance() < 0.5f

                                        Surface(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { onSolidPresetChange(preset) },
                                            color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                            else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f),
                                            shape = RoundedCornerShape(12.dp),
                                            border = if (isSelected) androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .clip(CircleShape)
                                                        .background(presetBg)
                                                        .border(
                                                            1.dp,
                                                            if (isDark) Color.White.copy(alpha = 0.3f) else Color.Black.copy(alpha = 0.2f),
                                                            CircleShape
                                                        )
                                                )
                                                Text(
                                                    text = preset.localizedName(),
                                                    fontSize = 13.sp,
                                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
                                                )
                                            }
                                        }
                                    }
                                }

                                // If CUSTOM preset is selected, show background & accent swatches
                                AnimatedVisibility(
                                    visible = solidColorPreset == SolidColorPreset.CUSTOM,
                                    enter = fadeIn() + expandVertically(),
                                    exit = fadeOut() + shrinkVertically()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.03f))
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        // Custom Background Swatches
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = stringResource(R.string.solid_background_color),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
                                            )
                                            LazyRow(
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                contentPadding = PaddingValues(vertical = 4.dp)
                                            ) {
                                                items(CURATED_SOLID_BG_COLORS) { bgCol ->
                                                    val isSelected = solidBackgroundColor == bgCol
                                                    ColorSwatchButton(
                                                        color = bgCol,
                                                        isSelected = isSelected,
                                                        showBorder = true,
                                                        onClick = { onSolidBackgroundColorChange(bgCol) }
                                                    )
                                                }
                                            }
                                        }

                                        // Custom Accent Swatches
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = stringResource(R.string.accent_color),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
                                            )
                                            LazyRow(
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                contentPadding = PaddingValues(vertical = 4.dp)
                                            ) {
                                                items(CURATED_ACCENT_COLORS) { accCol ->
                                                    val isSelected = solidAccentColor == accCol
                                                    ColorSwatchButton(
                                                        color = accCol,
                                                        isSelected = isSelected,
                                                        onClick = { onSolidAccentColorChange(accCol) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // SEKSI 2: NUANSA WARNA (COLOR TONE)
            // =========================================================================
            item(key = "section_color_tone_header") {
                Column(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.theme),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.95f)
                        )
                    }
                    Text(
                        text = stringResource(R.string.theme_subtitle),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                    )
                }
            }

            // Color Tone Segmented Control. On a solid background the background itself sets dark or
            // light (isDarkUi), so the tones would all look the same there: only the accent is offered.
            if (backgroundType != BackgroundType.SOLID) item(key = "color_tone_segmented_control") {
                FlatSegmentedControl(
                    items = listOf(ColorTone.ADAPTIVE, ColorTone.DARK, ColorTone.LIGHT, ColorTone.SYSTEM),
                    selectedItem = colorTone,
                    onItemSelected = onColorToneChange,
                    labelProvider = { tone ->
                        when (tone) {
                            ColorTone.ADAPTIVE -> stringResource(R.string.tone_adaptive)
                            ColorTone.DARK -> stringResource(R.string.tone_dark)
                            ColorTone.LIGHT -> stringResource(R.string.tone_light)
                            ColorTone.SYSTEM -> stringResource(R.string.tone_system_short)
                        }
                    }
                )
            }

            // Color Tone Detail / Adaptive Swatches
            item(key = "color_tone_content") {
                when (if (backgroundType == BackgroundType.SOLID) ColorTone.ADAPTIVE else colorTone) {
                    ColorTone.ADAPTIVE -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.04f))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Wallpaper Palette Swatches (if wallpaper exists and extracted colors available)
                            if (wallpaperColors.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = stringResource(R.string.accent_from_wallpaper),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
                                    )
                                    Text(
                                        text = stringResource(R.string.accent_from_wallpaper_subtitle),
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                                    )
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        contentPadding = PaddingValues(vertical = 4.dp)
                                    ) {
                                        items(wallpaperColors) { swatchColor ->
                                            val isSelected = adaptiveAccentColor == swatchColor
                                            ColorSwatchButton(
                                                color = swatchColor,
                                                isSelected = isSelected,
                                                onClick = { onAdaptiveAccentColorChange(swatchColor) }
                                            )
                                        }
                                    }
                                }
                            }

                            // Curated Custom Accent Colors
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = stringResource(R.string.accent_custom),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = stringResource(R.string.accent_custom_subtitle),
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(vertical = 4.dp)
                                ) {
                                    items(CURATED_ACCENT_COLORS) { accentColor ->
                                        val isSelected = adaptiveAccentColor == accentColor
                                        ColorSwatchButton(
                                            color = accentColor,
                                            isSelected = isSelected,
                                            onClick = { onAdaptiveAccentColorChange(accentColor) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    ColorTone.DARK -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.04f))
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF1E1E2E)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DarkMode,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.tone_dark_title),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = stringResource(R.string.tone_dark_body),
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                    ColorTone.LIGHT -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.04f))
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFF1F5F9)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LightMode,
                                    contentDescription = null,
                                    tint = Color(0xFF333333),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.tone_light_title),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = stringResource(R.string.tone_light_body),
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                    ColorTone.SYSTEM -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.04f))
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF334155)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BrightnessAuto,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.tone_system_title),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = stringResource(R.string.tone_system_body),
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }
            }

            item(key = "icon_style") {
                IconStyleSection(
                    shape = iconShape,
                    themedIcons = themedIcons,
                    hideAppIcons = hideAppIcons,
                    onShapeChange = onIconShapeChange,
                    onThemedIconsChange = onThemedIconsChange,
                    onHideAppIconsChange = onHideAppIconsChange,
                    iconPacks = iconPacks,
                    iconPack = iconPack,
                    onIconPackChange = onIconPackChange,
                    forcedMonochrome = forcedMonochrome,
                    onForcedMonochromeChange = onForcedMonochromeChange
                )
            }
        }
    }
}

@Composable
private fun WallpaperPickerRow(
    customWallpaperBitmap: ImageBitmap?,
    onPickClick: () -> Unit,
    onRemoveClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.05f),
        shape = RoundedCornerShape(20.dp)
    ) {
        if (customWallpaperBitmap != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    bitmap = customWallpaperBitmap,
                    contentDescription = stringResource(R.string.wallpaper_preview),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                )

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.gallery_wallpaper),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.gallery_wallpaper_subtitle),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OutlinedButton(
                        onClick = onPickClick,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(text = stringResource(R.string.action_replace), fontSize = 13.sp)
                    }

                    IconButton(onClick = onRemoveClick) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = stringResource(R.string.gallery_wallpaper_remove),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onPickClick)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AddPhotoAlternate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.gallery_pick),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.gallery_pick_subtitle),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                    )
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.35f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ColorSwatchButton(
    color: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showBorder: Boolean = false
) {
    val isLight = color.luminance() > 0.5f

    Box(
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(color)
            .then(
                if (isSelected) {
                    Modifier.border(2.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                } else if (showBorder) {
                    Modifier.border(1.dp, if (isLight) Color.Black.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.25f), CircleShape)
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = stringResource(R.string.selected),
                tint = if (isLight) Color.Black else Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 3. Ergonomi Sub-page (Reachability & Spacing)
// ---------------------------------------------------------------------------
@Composable
private fun ReachabilitySubPage(
    topSpacingMode: TopSpacingMode,
    topReachabilitySpacer: Dp,
    onTopSpacingModeChange: (TopSpacingMode) -> Unit,
    gestureSwipeDownNotifications: Boolean,
    gestureDoubleTapLock: Boolean,
    isGestureServiceEnabled: Boolean,
    onGestureSwipeDownChange: (Boolean) -> Unit,
    onGestureDoubleTapLockChange: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item(key = "reachability_top_header") {
                Spacer(modifier = Modifier.height(topReachabilitySpacer))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.offset(x = (-8).dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_reach),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.95f),
                            letterSpacing = (-0.5).sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.reach_subtitle),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            // Normal Option
            item(key = "reachability_normal") {
                ReachabilityOptionRow(
                    title = stringResource(R.string.reach_normal),
                    tag = stringResource(R.string.reach_tag, 22),
                    subtitle = stringResource(R.string.reach_normal_body),
                    isSelected = topSpacingMode == TopSpacingMode.NORMAL,
                    onClick = { onTopSpacingModeChange(TopSpacingMode.NORMAL) }
                )
            }

            // Large Option
            item(key = "reachability_large") {
                ReachabilityOptionRow(
                    title = stringResource(R.string.reach_large),
                    tag = stringResource(R.string.reach_tag, 32),
                    subtitle = stringResource(R.string.reach_large_body),
                    isSelected = topSpacingMode == TopSpacingMode.LARGE,
                    onClick = { onTopSpacingModeChange(TopSpacingMode.LARGE) }
                )
            }

            // Compact Option
            item(key = "reachability_compact") {
                ReachabilityOptionRow(
                    title = stringResource(R.string.reach_compact),
                    tag = stringResource(R.string.reach_tag, 10),
                    subtitle = stringResource(R.string.reach_compact_body),
                    isSelected = topSpacingMode == TopSpacingMode.COMPACT,
                    onClick = { onTopSpacingModeChange(TopSpacingMode.COMPACT) }
                )
            }

            // None Option
            item(key = "reachability_none") {
                ReachabilityOptionRow(
                    title = stringResource(R.string.reach_none),
                    tag = stringResource(R.string.reach_tag, 0),
                    subtitle = stringResource(R.string.reach_none_body),
                    isSelected = topSpacingMode == TopSpacingMode.NONE,
                    onClick = { onTopSpacingModeChange(TopSpacingMode.NONE) }
                )
            }

            item(key = "gestures_header") {
                Text(
                    text = stringResource(R.string.gestures),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                    modifier = Modifier.padding(top = 20.dp, bottom = 2.dp)
                )
            }
            item(key = "gesture_swipe_down") {
                GestureSwitchRow(
                    title = stringResource(R.string.gesture_swipe_down),
                    subtitle = stringResource(R.string.gesture_swipe_down_body),
                    checked = gestureSwipeDownNotifications,
                    onCheckedChange = onGestureSwipeDownChange
                )
            }
            item(key = "gesture_double_tap") {
                GestureSwitchRow(
                    title = stringResource(R.string.gesture_double_tap),
                    subtitle = when {
                        !HomeGestures.canLockScreen() -> stringResource(R.string.gesture_double_tap_needs_p)
                        gestureDoubleTapLock && !isGestureServiceEnabled -> stringResource(R.string.gesture_double_tap_needs_service)
                        else -> stringResource(R.string.gesture_double_tap_body)
                    },
                    checked = gestureDoubleTapLock && HomeGestures.canLockScreen(),
                    enabled = HomeGestures.canLockScreen(),
                    onCheckedChange = { on ->
                        onGestureDoubleTapLockChange(on)
                        if (on && !isGestureServiceEnabled) onOpenAccessibilitySettings()
                    }
                )
            }
        }
    }
}

@Composable
internal fun GestureSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = if (enabled) 0.9f else 0.4f)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                uncheckedTrackColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f)
            )
        )
    }
}

@Composable
private fun ReachabilityOptionRow(
    title: String,
    tag: String,
    subtitle: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rowBg = if (isSelected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.04f)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(rowBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                        else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.TouchApp,
                    contentDescription = null,
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        fontSize = 15.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)
                            )
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = tag,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                    lineHeight = 16.sp
                )
            }
        }

        if (isSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = stringResource(R.string.selected),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(20.dp)
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 4. Scrollbar Sub-page (Alphabet Wave Indexer)
// ---------------------------------------------------------------------------
@Composable
private fun ScrollbarSubPage(
    scrollbarPosition: ScrollbarPosition,
    scrollbarVerticalAlignment: ScrollbarVerticalAlignment,
    hapticFeedbackEnabled: Boolean,
    topReachabilitySpacer: Dp,
    onScrollbarPositionChange: (ScrollbarPosition) -> Unit,
    onScrollbarVerticalAlignmentChange: (ScrollbarVerticalAlignment) -> Unit,
    onHapticFeedbackChange: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item(key = "scrollbar_top_header") {
                Spacer(modifier = Modifier.height(topReachabilitySpacer))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.offset(x = (-8).dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_rail),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.95f),
                            letterSpacing = (-0.5).sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.rail_subtitle),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            // 1. Position Segmented Control
            item(key = "scrollbar_position_group") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.rail_side),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
                    )
                    Text(
                        text = stringResource(R.string.rail_side_subtitle),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    FlatSegmentedControl(
                        items = listOf(
                            ScrollbarPosition.RIGHT,
                            ScrollbarPosition.LEFT,
                            ScrollbarPosition.BOTH
                        ),
                        selectedItem = scrollbarPosition,
                        onItemSelected = onScrollbarPositionChange,
                        labelProvider = { pos ->
                            when (pos) {
                                ScrollbarPosition.RIGHT -> stringResource(R.string.scrollbar_right)
                                ScrollbarPosition.LEFT -> stringResource(R.string.scrollbar_left)
                                ScrollbarPosition.BOTH -> stringResource(R.string.scrollbar_both)
                            }
                        }
                    )
                }
            }

            // 2. Alignment Segmented Control
            item(key = "scrollbar_alignment_group") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.rail_height),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
                    )
                    Text(
                        text = stringResource(R.string.rail_height_subtitle),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    FlatSegmentedControl(
                        items = listOf(
                            ScrollbarVerticalAlignment.BOTTOM,
                            ScrollbarVerticalAlignment.CENTER,
                            ScrollbarVerticalAlignment.TOP
                        ),
                        selectedItem = scrollbarVerticalAlignment,
                        onItemSelected = onScrollbarVerticalAlignmentChange,
                        labelProvider = { align ->
                            when (align) {
                                ScrollbarVerticalAlignment.BOTTOM -> stringResource(R.string.rail_bottom)
                                ScrollbarVerticalAlignment.CENTER -> stringResource(R.string.rail_center)
                                ScrollbarVerticalAlignment.TOP -> stringResource(R.string.rail_top)
                            }
                        }
                    )
                }
            }

            // 3. Haptic Feedback Switch Row
            item(key = "scrollbar_haptic_group") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.04f))
                        .clickable { onHapticFeedbackChange(!hapticFeedbackEnabled) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (hapticFeedbackEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                    else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Vibration,
                                contentDescription = null,
                                tint = if (hapticFeedbackEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.haptic),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.haptic_subtitle),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                            )
                        }
                    }
                    Switch(
                        checked = hapticFeedbackEnabled,
                        onCheckedChange = onHapticFeedbackChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            uncheckedThumbColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                            uncheckedTrackColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f)
                        )
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 5. Aplikasi & Pencarian Sub-page (Apps & Search)
// ---------------------------------------------------------------------------
@Composable
private fun AppsSearchSubPage(
    topWidgetCount: Int,
    hiddenAppsCount: Int,
    isNotificationAccessGranted: Boolean,
    allowWidgetResizeBelowMin: Boolean,
    topReachabilitySpacer: Dp,
    onAddTopWidgetClick: () -> Unit,
    onRemoveTopWidgetClick: () -> Unit,
    onOpenHiddenApps: () -> Unit,
    onClearSearchHistory: () -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onAllowWidgetResizeBelowMinChange: (Boolean) -> Unit,
    webSearchEngine: WebSearchEngine = WebSearchEngine.SYSTEM,
    onWebSearchEngineChange: (WebSearchEngine) -> Unit = {},
    lockHiddenApps: Boolean = false,
    canUseBiometricLock: Boolean = false,
    onLockHiddenAppsChange: (Boolean) -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item(key = "apps_search_top_header") {
                Spacer(modifier = Modifier.height(topReachabilitySpacer))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.offset(x = (-8).dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_apps),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.95f),
                            letterSpacing = (-0.5).sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.apps_subtitle),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            // Widget Header Layar Utama Card
            item(key = "apps_header_widget_row") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.04f))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Widgets,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = if (topWidgetCount > 0) stringResource(R.string.header_widget) else stringResource(R.string.header_widget_add),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (topWidgetCount > 0) {
                                        stringResource(R.string.header_widget_body_count, topWidgetCount)
                                    } else {
                                        stringResource(R.string.header_widget_body_off)
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Normal,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                                )
                            }
                        }
                    }

                    if (topWidgetCount > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Tambah widget button
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                                    .clickable(onClick = onAddTopWidgetClick)
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Widgets,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.header_widget_add_more),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            // Hapus / Hapus semua button
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                                    .clickable {
                                        onRemoveTopWidgetClick()
                                        Toast.makeText(context, context.getString(R.string.header_widget_removed), Toast.LENGTH_SHORT).show()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = stringResource(if (topWidgetCount > 1) R.string.header_widget_remove_all else R.string.action_remove),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    } else {
                        // Tambah Widget button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                                    .clickable(onClick = onAddTopWidgetClick)
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.widget_add),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Hidden Apps Row
            item(key = "apps_hidden_apps_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.04f))
                        .clickable(onClick = onOpenHiddenApps)
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.VisibilityOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.hidden_apps_row),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.hidden_apps_row_body, hiddenAppsCount),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = hiddenAppsCount.toString(),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            item(key = "hidden_apps_lock_row") {
                GestureSwitchRow(
                    title = stringResource(R.string.hidden_apps_lock_title),
                    subtitle = stringResource(
                        if (canUseBiometricLock) R.string.hidden_apps_lock_body else R.string.hidden_apps_lock_unavailable
                    ),
                    checked = lockHiddenApps && canUseBiometricLock,
                    onCheckedChange = onLockHiddenAppsChange,
                    enabled = canUseBiometricLock || lockHiddenApps
                )
            }

            // Clear Search History Row
            item(key = "apps_search_history_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.04f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.search_history),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.search_history_body),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                            .clickable {
                                onClearSearchHistory()
                                Toast.makeText(context, context.getString(R.string.search_history_cleared), Toast.LENGTH_SHORT).show()
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = stringResource(R.string.action_remove),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            item(key = "apps_notification_access_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.04f))
                        .clickable {
                            if (!isNotificationAccessGranted) {
                                onOpenNotificationAccessSettings()
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.notification_dots),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (isNotificationAccessGranted) {
                                    stringResource(R.string.notification_dots_on)
                                } else {
                                    stringResource(R.string.notification_dots_off)
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (isNotificationAccessGranted) stringResource(R.string.access_granted) else stringResource(R.string.access_grant),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            item(key = "hidden_apps_lock_row") {
                GestureSwitchRow(
                    title = stringResource(R.string.hidden_apps_lock_title),
                    subtitle = stringResource(
                        if (canUseBiometricLock) R.string.hidden_apps_lock_body else R.string.hidden_apps_lock_unavailable
                    ),
                    checked = lockHiddenApps && canUseBiometricLock,
                    onCheckedChange = onLockHiddenAppsChange,
                    enabled = canUseBiometricLock || lockHiddenApps
                )
            }

            item(key = "apps_allow_resize_below_min_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.04f))
                        .clickable { onAllowWidgetResizeBelowMinChange(!allowWidgetResizeBelowMin) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (allowWidgetResizeBelowMin) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                    else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Widgets,
                                contentDescription = null,
                                tint = if (allowWidgetResizeBelowMin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.widget_below_min),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.widget_below_min_body),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                            )
                        }
                    }
                    Switch(
                        checked = allowWidgetResizeBelowMin,
                        onCheckedChange = onAllowWidgetResizeBelowMinChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            uncheckedThumbColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                            uncheckedTrackColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f)
                        )
                    )
                }
            }

            item(key = "web_search_engine_card") {
                WebSearchEngineCard(
                    selected = webSearchEngine,
                    onSelect = onWebSearchEngineChange
                )
            }
        }
    }
}

@Composable
private fun WebSearchEngineCard(
    selected: WebSearchEngine,
    onSelect: (WebSearchEngine) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    val labelOf: @Composable (WebSearchEngine) -> String = { engine ->
        when (engine) {
            WebSearchEngine.SYSTEM -> stringResource(R.string.search_engine_system)
            WebSearchEngine.GOOGLE -> "Google"
            WebSearchEngine.DUCKDUCKGO -> "DuckDuckGo"
            WebSearchEngine.STARTPAGE -> "Startpage"
            WebSearchEngine.KAGI -> "Kagi"
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.04f))
            .clickable { open = true }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.search_engine_title),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = labelOf(selected),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
            modifier = Modifier.size(20.dp)
        )
    }
    if (open) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(R.string.search_engine_title)) },
            text = {
                Column {
                    WebSearchEngine.entries.forEach { engine ->
                        val isSelected = engine == selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelect(engine)
                                    open = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            androidx.compose.material3.RadioButton(selected = isSelected, onClick = null)
                            Text(labelOf(engine), modifier = Modifier.padding(start = 12.dp))
                        }
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { open = false }) {
                    Text(stringResource(R.string.framer_cancel))
                }
            }
        )
    }
}

// ---------------------------------------------------------------------------
// 6. Sistem & Peluncur Default Sub-page (System)
// ---------------------------------------------------------------------------
/** Whether Nirantara is the default home app, re-read whenever the screen resumes (the user may have just changed it). */
@Composable
private fun rememberIsDefaultLauncher(): androidx.compose.runtime.MutableState<Boolean> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isDefault = remember { mutableStateOf(DefaultLauncherHelper.isDefaultLauncher(context)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isDefault.value = DefaultLauncherHelper.isDefaultLauncher(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return isDefault
}

@Composable
private fun SystemSubPage(
    topReachabilitySpacer: Dp,
    onExportBackupJson: () -> String = { "" },
    onImportBackupJson: (String) -> Boolean = { false },
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val isDefault = rememberIsDefaultLauncher()
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ok = runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(onExportBackupJson().toByteArray(Charsets.UTF_8))
            } != null
        }.getOrDefault(false)
        Toast.makeText(
            context,
            context.getString(if (ok) R.string.backup_exported else R.string.backup_failed),
            Toast.LENGTH_SHORT
        ).show()
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ok = runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: return@runCatching false
            onImportBackupJson(raw)
        }.getOrDefault(false)
        Toast.makeText(
            context,
            context.getString(if (ok) R.string.backup_imported else R.string.backup_failed),
            Toast.LENGTH_SHORT
        ).show()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item(key = "system_top_header") {
                Spacer(modifier = Modifier.height(topReachabilitySpacer))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.offset(x = (-8).dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_system),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.95f),
                            letterSpacing = (-0.5).sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.system_subtitle),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            // Set Default Launcher Button Row
            item(key = "system_default_launcher_row") {
                val isDefaultValue = isDefault.value
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                        .clickable {
                            DefaultLauncherHelper.openDefaultLauncherSettings(context)
                            isDefault.value = DefaultLauncherHelper.isDefaultLauncher(context)
                        }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isDefaultValue) Icons.Default.CheckCircle else Icons.Default.Home,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = if (isDefaultValue) stringResource(R.string.default_launcher_is) else stringResource(R.string.set_as_default_launcher),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (isDefaultValue) {
                                    stringResource(R.string.default_launcher_is_body)
                                } else {
                                    stringResource(R.string.default_launcher_make_body)
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Backup & Restore Card
            item(key = "system_backup_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.04f))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.backup_title),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.backup_subtitle),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                                .clickable { exportLauncher.launch("nirantara-backup.json") }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.backup_export),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f))
                                .clickable { importLauncher.launch(arrayOf("application/json", "text/plain")) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.backup_import),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            }

            // About Nirantara Card
            item(key = "system_about_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.04f))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "N",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
                            )
                            Text(
                                text = stringResource(R.string.version, remember(context) { context.appVersionName() }),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.about_body),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                        lineHeight = 17.sp
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Flat Segmented Control (Card-less & Border-less)
// ---------------------------------------------------------------------------
@Composable
private fun <T> FlatSegmentedControl(
    items: List<T>,
    selectedItem: T,
    onItemSelected: (T) -> Unit,
    labelProvider: @Composable (T) -> String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.05f))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        items.forEach { item ->
            val isSelected = item == selectedItem
            val backgroundColor = if (isSelected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
            } else {
                Color.Transparent
            }
            val contentColor = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f)
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(backgroundColor)
                    .clickable { onItemSelected(item) }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = labelProvider(item),
                    color = contentColor,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1
                )
            }
        }
    }
}

/** A solid colour preset's name in the UI language (the enum's displayName is not localized). */
@Composable
private fun SolidColorPreset.localizedName(): String = stringResource(
    when (this) {
        SolidColorPreset.AMOLED_BLACK -> R.string.preset_amoled
        SolidColorPreset.DEEP_CHARCOAL -> R.string.preset_charcoal
        SolidColorPreset.MIDNIGHT_SLATE -> R.string.preset_midnight
        SolidColorPreset.CLEAN_LIGHT -> R.string.preset_light
        SolidColorPreset.CUSTOM -> R.string.preset_custom
    }
)
