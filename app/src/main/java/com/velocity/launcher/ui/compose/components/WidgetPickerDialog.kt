package com.velocity.launcher.ui.compose.components

import com.velocity.launcher.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsets
import com.velocity.launcher.ui.theme.ArusTokens
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.window.DialogProperties
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.ui.widget.WidgetGrid2D
import kotlin.math.ceil
import kotlin.math.roundToInt

@Immutable
/** A widget size chosen in the picker, in cells of the 4-column grid. */
data class WidgetPickerSize(val spanX: Int, val spanY: Int)

/**
 * The size chips to offer: S, M and L with equal sizes merged (the first label kept), and none at
 * all when only one size is left, since a single chip is no choice.
 */
fun pickerSizeOptions(s: WidgetPickerSize, m: WidgetPickerSize, l: WidgetPickerSize): List<Pair<String, WidgetPickerSize>> =
    listOf("S" to s, "M" to m, "L" to l).distinctBy { it.second }.takeIf { it.size > 1 }.orEmpty()

/** Screen space taken by the dialog, card and preview chrome, excluded from the preview raster cap. */
private const val PREVIEW_CHROME_DP = 68f

/** Rendered size of the group header application icon. */
private const val GROUP_ICON_SIZE_DP = 28

/** Rendered size of the application icon shown as the preview placeholder. */
private const val FALLBACK_ICON_SIZE_DP = 36

private data class AppWidgetGroup(
    val packageName: String,
    val appLabel: String,
    val widgets: List<AppWidgetProviderInfo>
)

@Composable
fun WidgetPickerDialog(
    targetApp: AppModel?,
    appWidgetManager: AppWidgetManager,
    onDismissRequest: () -> Unit,
    onWidgetSelected: (AppWidgetProviderInfo, WidgetPickerSize?) -> Unit
) {
    val context = LocalContext.current
    val providers: List<AppWidgetProviderInfo> = remember(targetApp) {
        if (targetApp != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                try {
                    appWidgetManager.getInstalledProvidersForPackage(targetApp.packageName, targetApp.userHandle)
                } catch (e: Exception) {
                    emptyList()
                }
            } else {
                try {
                    appWidgetManager.installedProviders.filter {
                        it.provider.packageName == targetApp.packageName
                    }
                } catch (e: Exception) {
                    emptyList()
                }
            }
        } else {
            try {
                appWidgetManager.installedProviders
            } catch (e: Exception) {
                emptyList()
            }
        }
    }

    val allGroups: List<AppWidgetGroup> = remember(providers, context) {
        val pm = context.packageManager

        providers
            .groupBy { it.provider.packageName }
            .map { (pkgName, widgetList) ->
                val appLabel = try {
                    val appInfo = pm.getApplicationInfo(pkgName, 0)
                    pm.getApplicationLabel(appInfo).toString()
                } catch (e: Exception) {
                    widgetList.firstOrNull()?.loadLabel(pm)?.ifBlank { pkgName } ?: pkgName
                }

                AppWidgetGroup(
                    packageName = pkgName,
                    appLabel = appLabel,
                    widgets = widgetList
                )
            }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.appLabel })
    }

    var searchQuery by remember { mutableStateOf("") }
    val expandedPackages = remember { mutableStateMapOf<String, Boolean>() }
    val selectedSizes = remember { mutableStateMapOf<AppWidgetProviderInfo, WidgetPickerSize>() }

    val filteredGroups: List<AppWidgetGroup> = remember(allGroups, searchQuery, context) {
        val query = searchQuery.trim()
        if (query.isEmpty()) {
            allGroups
        } else {
            val pm = context.packageManager
            allGroups.mapNotNull { group ->
                val appMatches = group.appLabel.contains(query, ignoreCase = true) || group.packageName.contains(query, ignoreCase = true)
                val matchingWidgets = group.widgets.filter { widget ->
                    appMatches || widget.loadLabel(pm).contains(query, ignoreCase = true)
                }
                if (matchingWidgets.isNotEmpty()) {
                    group.copy(widgets = matchingWidgets)
                } else {
                    null
                }
            }
        }
    }

    val backgroundColor = if (MaterialTheme.colorScheme.surface == Color.Transparent) {
        Color(0xFF1E1E2E)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    // A bottom sheet (docs/design: sheets rise from the thumb's side): full width, top corners
    // radius-lg, scrim around it closes it, and search and close sit at its bottom, above the keyboard.
    // The dialog window does not receive the navigation bar's inset, so it is read here, in the
    // activity's composition, and applied inside: without it search and close sat under the bar.
    val navigationBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismissRequest
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            shape = RoundedCornerShape(topStart = ArusTokens.radiusLg, topEnd = ArusTokens.radiusLg),
            color = backgroundColor,
            shadowElevation = 12.dp,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 10.dp + navigationBarBottom)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f))
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (targetApp != null) stringResource(R.string.widget_picker_for_app, targetApp.label) else stringResource(R.string.widget_picker_header),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(12.dp))

                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                Column(modifier = Modifier.fillMaxSize()) {
                // Content
                if (filteredGroups.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Widgets,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = if (searchQuery.isNotEmpty()) stringResource(R.string.widget_picker_none_for, searchQuery) else stringResource(R.string.widget_picker_none),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        filteredGroups.forEach { group ->
                            val isSearchActive = searchQuery.isNotBlank()
                            val isExpanded = if (isSearchActive) {
                                expandedPackages[group.packageName] ?: true
                            } else {
                                expandedPackages[group.packageName] ?: (targetApp?.packageName == group.packageName)
                            }

                            item(key = "header_${group.packageName}") {
                                AppGroupHeader(
                                    group = group,
                                    isExpanded = isExpanded,
                                    onClick = {
                                        expandedPackages[group.packageName] = !isExpanded
                                    }
                                )
                            }

                            if (isExpanded) {
                                items(
                                    items = group.widgets,
                                    key = { "widget_${group.packageName}_${it.provider.className}" }
                                ) { providerInfo ->
                                    WidgetPreviewCard(
                                        providerInfo = providerInfo,
                                        providerPackageName = group.packageName,
                                        selectedSize = selectedSizes[providerInfo],
                                        onSizeSelected = { size -> selectedSizes[providerInfo] = size },
                                        onClick = { onWidgetSelected(providerInfo, selectedSizes[providerInfo]) }
                                    )
                                }
                            }
                        }
                    }
                }
                }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                // Search Bar
                val searchPillShape = RoundedCornerShape(50)
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    decorationBox = { innerTextField ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(searchPillShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .border(
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)),
                                    shape = searchPillShape
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.widget_picker_search_hint),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                    )
                                }
                                innerTextField()
                            }
                            if (searchQuery.isNotEmpty()) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { searchQuery = "" },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = stringResource(R.string.search_clear),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                )

                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(onClick = onDismissRequest, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun AppGroupHeader(
    group: AppWidgetGroup,
    isExpanded: Boolean,
    onClick: () -> Unit
) {
    val rotationState by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        label = "arrow_rotation"
    )

    val density = LocalDensity.current.density
    val appIcon = rememberPackageIconBitmap(
        packageName = group.packageName,
        sizePx = (GROUP_ICON_SIZE_DP * density).roundToInt().coerceAtLeast(1)
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.08f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (appIcon != null) {
                Image(
                    bitmap = appIcon,
                    contentDescription = group.appLabel,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Apps,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Text(
                text = group.appLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
            ) {
                Text(
                    text = group.widgets.size.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = if (isExpanded) stringResource(R.string.action_collapse) else stringResource(R.string.action_expand),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(rotationState)
            )
        }
    }
}

@Composable
private fun WidgetPreviewCard(
    providerInfo: AppWidgetProviderInfo,
    providerPackageName: String,
    selectedSize: WidgetPickerSize?,
    onSizeSelected: (WidgetPickerSize) -> Unit,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val fallbackName = stringResource(R.string.widget_fallback_name)
    val label = remember(providerInfo, fallbackName) {
        providerInfo.loadLabel(context.packageManager).ifBlank { fallbackName }
    }

    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val density = LocalDensity.current
    // Cap the raster at the size the card actually draws so a multi-hundred-pixel provider preview
    // asset does not stay resident for the whole dialog session.
    val previewMaxPx = remember(screenWidthDp, density) {
        with(density) {
            (screenWidthDp.dp - PREVIEW_CHROME_DP.dp).roundToPx().coerceAtLeast(1)
        }
    }
    val previewBitmap = rememberWidgetPreviewBitmap(providerInfo, previewMaxPx)

    val appIcon = rememberPackageIconBitmap(
        packageName = providerPackageName,
        sizePx = (FALLBACK_ICON_SIZE_DP * density.density).roundToInt().coerceAtLeast(1)
    )
    val isHorizontallyResizable = providerInfo.resizeMode == AppWidgetProviderInfo.RESIZE_BOTH ||
        providerInfo.resizeMode == AppWidgetProviderInfo.RESIZE_HORIZONTAL
    val cellDp = widgetCellDpForScreen(screenWidthDp)
    val (spanWidth, spanHeight) = defaultWidgetCells(providerInfo, cellDp)
    val spanText = stringResource(R.string.widget_cells, spanWidth, spanHeight)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp)
        ) {
            // Top Preview Box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(105.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap,
                        contentDescription = label,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (appIcon != null) {
                                Image(
                                    bitmap = appIcon,
                                    contentDescription = null,
                                    modifier = Modifier.size(36.dp),
                                    contentScale = ContentScale.Fit
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Apps,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
            }

            // Sizes in cells of the 4-column grid: the provider's minimum, its default, full width.
            val sSize = minimumWidgetCells(providerInfo, cellDp).let { (x, y) -> WidgetPickerSize(x, y) }
            val mSize = WidgetPickerSize(spanWidth, spanHeight)
            val lSize = WidgetPickerSize(WidgetGrid2D.DEFAULT_COLUMNS, spanHeight)
            val sizeOptions = if (isHorizontallyResizable) pickerSizeOptions(sSize, mSize, lSize) else emptyList()
            if (sizeOptions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                val effectiveSize = selectedSize ?: mSize
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    sizeOptions.forEach { (chipLabel, size) ->
                        SizeChip(
                            label = chipLabel,
                            selected = effectiveSize == size,
                            onClick = { onSizeSelected(size) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Bottom Area: Widget label & dimension badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = spanText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SizeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(6.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp)
        )
    }
}

