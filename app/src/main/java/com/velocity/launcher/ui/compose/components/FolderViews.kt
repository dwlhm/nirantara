package com.velocity.launcher.ui.compose.components

import com.velocity.launcher.R
import androidx.compose.ui.res.stringResource
import com.velocity.launcher.ui.compose.folderCandidatesMatching
import androidx.compose.material.icons.outlined.Search
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.ui.compose.FolderModel
import com.velocity.launcher.ui.theme.AppLabelFontSize
import com.velocity.launcher.ui.theme.ArusTokens
import com.velocity.launcher.ui.theme.arusFocusRing
import com.velocity.launcher.ui.theme.SoftTextShadow
import com.velocity.launcher.ui.theme.shadowedTextStyle

/** A folder's icon: up to four of its apps' icons, 2x2, in a `surface-raised` circle. */
@Composable
fun FolderIcon(apps: List<AppModel>, getIconBitmap: (AppModel) -> ImageBitmap?, size: Dp = APP_ICON_DP) {
    val mini = size * 0.34f
    val gap = size * 0.04f
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(ArusTokens.colors.surfaceRaised),
        contentAlignment = Alignment.Center
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            apps.take(4).chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    pair.forEach { app ->
                        val icon = rememberAppIconBitmap(app, getIconBitmap(app))
                        if (icon != null) {
                            Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(mini))
                        } else {
                            Box(modifier = Modifier.size(mini).clip(CircleShape).background(ArusTokens.colors.inkMuted))
                        }
                    }
                }
            }
        }
    }
}

/**
 * A folder in the list, laid out like an app row (docs/design AppRow). Tap opens its pop-up;
 * holding opens its sheet.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderListItem(
    folder: FolderModel,
    isFavoriteItem: Boolean,
    hasNotification: Boolean,
    getIconBitmap: (AppModel) -> ImageBitmap?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val description = stringResource(R.string.folder_description, folder.name, folder.apps.size)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(ArusTokens.radiusSm))
            .arusFocusRing()
            .combinedClickable(onClickLabel = stringResource(R.string.folder_open), onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .semantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically
    ) {
        val folderLabel: @Composable (Modifier) -> Unit = { labelModifier ->
            Text(
                text = folder.name,
                style = shadowedTextStyle(SoftTextShadow),
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = AppLabelFontSize,
                fontWeight = if (isFavoriteItem) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = labelModifier
            )
        }
        if (LocalShowAppIcons.current) {
            Box {
                FolderIcon(folder.apps, getIconBitmap)
                if (hasNotification) NotificationDot(Modifier.align(Alignment.TopEnd))
            }
            Spacer(modifier = Modifier.width(16.dp))
            folderLabel(Modifier.weight(1f))
        } else {
            IconlessLabel(hasNotification, folderLabel)
        }
    }
}

/** The pop-up a folder row opens, beside the row like the shortcut pop-up: its apps, then nothing else. */
@Composable
fun FolderPopup(
    folder: FolderModel,
    anchor: Rect?,
    getIconBitmap: (AppModel) -> ImageBitmap?,
    onAppClick: (AppModel) -> Unit,
    onAppLongClick: (AppModel) -> Unit = {},
    onEditFolder: () -> Unit,
    onDismissRequest: () -> Unit
) {
    val density = LocalDensity.current
    val colors = ArusTokens.colors
    val provider = remember(anchor, density) {
        object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
                val row = anchor?.let { IntRect(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt()) } ?: anchorBounds
                return with(density) {
                    shortcutPopupPosition(row, windowSize, popupContentSize, insetX = 72.dp.roundToPx(), gap = ArusTokens.space1.roundToPx())
                }
            }
        }
    }
    Popup(popupPositionProvider = provider, onDismissRequest = onDismissRequest, properties = PopupProperties(focusable = true)) {
        Column(
            modifier = Modifier
                .width(260.dp)
                .heightIn(max = 432.dp)
                .shadow(12.dp, RoundedCornerShape(ArusTokens.radiusMd), ambientColor = colors.liftShadow, spotColor = colors.liftShadow)
                .clip(RoundedCornerShape(ArusTokens.radiusMd))
                .background(colors.surfaceRaised)
                .padding(ArusTokens.space2)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = folder.name,
                    color = colors.inkMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = ArusTokens.space2)
                )
                IconAction(icon = Icons.Outlined.Tune, label = stringResource(R.string.folder_edit), onClick = onEditFolder)
            }
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                folder.apps.forEach { app ->
                    val icon = rememberAppIconBitmap(app, getIconBitmap(app))
                    PopupRow(
                        label = app.label,
                        onClick = { onAppClick(app) },
                        onLongClick = { onAppLongClick(app) }
                    ) {
                        if (icon != null) {
                            Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(28.dp))
                        } else {
                            Box(modifier = Modifier.size(28.dp).clip(CircleShape).background(colors.surface))
                        }
                    }
                }
            }
        }
    }
}

/**
 * A folder's sheet (docs/design ActionSheet): name edited in place, its apps with a way out, a
 * way in for any other app, and favourite / delete in the thumb zone.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderSheet(
    folder: FolderModel,
    candidates: List<AppModel>,
    startEditing: Boolean,
    getIconBitmap: (AppModel) -> ImageBitmap?,
    onRename: (String) -> Unit,
    onAppClick: (AppModel) -> Unit,
    onRemoveApp: (AppModel) -> Unit,
    onMoveApp: (AppModel, Int) -> Unit = { _, _ -> },
    onAddApp: (AppModel) -> Unit,
    onToggleFavorite: () -> Unit,
    onHide: () -> Unit,
    onDelete: () -> Unit,
    onDismissRequest: () -> Unit
) {
    val colors = ArusTokens.colors
    var adding by remember(folder.id) { mutableStateOf(false) }
    var addQuery by remember(folder.id) { mutableStateOf("") }
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = ArusTokens.radiusLg, topEnd = ArusTokens.radiusLg),
        containerColor = colors.surface,
        contentColor = colors.ink
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = ArusTokens.space4, end = ArusTokens.space4, bottom = ArusTokens.space4)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = ArusTokens.space2, bottom = ArusTokens.space3),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ArusTokens.space3)
            ) {
                FolderIcon(folder.apps, getIconBitmap, size = 40.dp)
                EditableSheetTitle(
                    text = folder.name,
                    editKey = folder.id,
                    fieldDescription = stringResource(R.string.folder_name),
                    onRename = onRename,
                    startEditing = startEditing,
                    modifier = Modifier.weight(1f)
                )
            }

            SectionLabel(stringResource(R.string.folder_contents))
            Column(modifier = Modifier.heightIn(max = 288.dp).verticalScroll(rememberScrollState())) {
                folder.apps.forEachIndexed { index, app ->
                    SheetRow(
                        leading = { SmallAppIcon(app, getIconBitmap) },
                        label = app.label,
                        onClick = { onAppClick(app) },
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (folder.apps.size > 1) {
                                    if (index > 0) {
                                        IconAction(
                                            icon = Icons.Default.KeyboardArrowUp,
                                            label = stringResource(R.string.reorder_up),
                                            onClick = { onMoveApp(app, -1) }
                                        )
                                    }
                                    if (index < folder.apps.lastIndex) {
                                        IconAction(
                                            icon = Icons.Default.KeyboardArrowDown,
                                            label = stringResource(R.string.reorder_down),
                                            onClick = { onMoveApp(app, 1) }
                                        )
                                    }
                                }
                                IconAction(
                                    icon = Icons.Outlined.RemoveCircleOutline,
                                    label = stringResource(R.string.folder_remove_app, app.label),
                                    onClick = { onRemoveApp(app) }
                                )
                            }
                        }
                    )
                }
            }
            SheetRow(
                leading = { Icon(Icons.Outlined.Add, contentDescription = null, tint = colors.arus, modifier = Modifier.size(20.dp)) },
                label = stringResource(R.string.folder_add_app),
                onClick = { adding = !adding }
            )
            if (adding) {
                val addSearchDescription = stringResource(R.string.folder_add_search_description)
                // A query narrows the apps to add, instead of scrolling every installed app.
                BasicTextField(
                    value = addQuery,
                    onValueChange = { addQuery = it },
                    singleLine = true,
                    textStyle = TextStyle(color = colors.ink, fontSize = 15.sp),
                    cursorBrush = SolidColor(colors.arus),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = ArusTokens.space1)
                        .semantics { contentDescription = addSearchDescription },
                    decorationBox = { field ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(ArusTokens.space12)
                                .clip(RoundedCornerShape(ArusTokens.radiusSm))
                                .background(colors.surfaceRaised)
                                .padding(horizontal = ArusTokens.space3),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Search, contentDescription = null, tint = colors.inkMuted, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(ArusTokens.space2))
                            Box(modifier = Modifier.weight(1f)) {
                                if (addQuery.isEmpty()) Text(stringResource(R.string.search_apps_hint), color = colors.inkMuted, fontSize = 15.sp)
                                field()
                            }
                        }
                    }
                )
                val shown = remember(candidates, addQuery) { folderCandidatesMatching(candidates, addQuery) }
                LazyColumn(modifier = Modifier.heightIn(max = 240.dp)) {
                    items(shown, key = { it.id }) { app ->
                        SheetRow(
                            leading = { SmallAppIcon(app, getIconBitmap) },
                            label = app.label,
                            onClick = { onAddApp(app) }
                        )
                    }
                }
            }

            SectionLabel(stringResource(R.string.section_manage))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                SheetAction(
                    icon = if (folder.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    label = if (folder.isFavorite) stringResource(R.string.favorite_remove) else stringResource(R.string.favorite_add),
                    active = folder.isFavorite,
                    onClick = onToggleFavorite
                )
                SheetAction(
                    icon = Icons.Outlined.VisibilityOff,
                    label = stringResource(R.string.app_hide),
                    onClick = onHide
                )
                SheetAction(icon = Icons.Outlined.Delete, label = stringResource(R.string.folder_delete), tint = colors.danger, onClick = onDelete)
            }
        }
    }
}

@Composable
private fun SmallAppIcon(app: AppModel, getIconBitmap: (AppModel) -> ImageBitmap?) {
    val icon = rememberAppIconBitmap(app, getIconBitmap(app))
    if (icon != null) {
        Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(24.dp))
    } else {
        Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(ArusTokens.colors.surfaceRaised))
    }
}

/**
 * The app sheet's folder row: which folder holds the app (with a way out), and when tapped the
 * folders it can move to plus a new one.
 */
@Composable
internal fun AppFolderSection(
    folders: List<FolderModel>,
    currentFolderId: String?,
    onMoveToFolder: (String) -> Unit,
    onCreateFolder: () -> Unit,
    onRemoveFromFolder: () -> Unit
) {
    val colors = ArusTokens.colors
    var choosing by remember(currentFolderId) { mutableStateOf(false) }
    val current = folders.firstOrNull { it.id == currentFolderId }
    SectionLabel(stringResource(R.string.section_folder))
    SheetRow(
        leading = { Icon(Icons.Outlined.Add, contentDescription = null, tint = colors.inkMuted, modifier = Modifier.size(20.dp)) },
        label = if (current != null) stringResource(R.string.folder_in, current.name) else stringResource(R.string.folder_move_into),
        onClick = { choosing = !choosing },
        trailing = if (current != null) {
            { IconAction(icon = Icons.Outlined.RemoveCircleOutline, label = stringResource(R.string.folder_take_out), onClick = onRemoveFromFolder) }
        } else null
    )
    if (choosing) {
        folders.filter { it.id != currentFolderId }.forEach { folder ->
            SheetRow(
                leading = { Box(modifier = Modifier.size(20.dp)) },
                label = folder.name,
                onClick = { onMoveToFolder(folder.id) }
            )
        }
        SheetRow(
            leading = { Box(modifier = Modifier.size(20.dp)) },
            label = stringResource(R.string.folder_default_name),
            onClick = onCreateFolder
        )
    }
}

