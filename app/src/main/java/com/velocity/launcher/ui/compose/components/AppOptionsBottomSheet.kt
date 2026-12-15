package com.velocity.launcher.ui.compose.components

import androidx.compose.foundation.layout.RowScope
import com.velocity.launcher.R
import androidx.compose.ui.res.stringResource
import android.content.pm.ShortcutInfo
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import com.velocity.launcher.data.PinnedShortcuts
import com.velocity.launcher.ui.compose.FolderModel
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.ui.theme.ArusFonts
import com.velocity.launcher.ui.theme.ArusTokens

/** Shortcuts shown in the sheet, per docs/design ActionSheet. */
private const val MAX_SHEET_SHORTCUTS = 3

/**
 * The sheet for one app (docs/design/components/ActionSheet.md): the app, up to three of its
 * shortcuts, and one "Atur" row of icon actions on a mist band. Rename, pinning shortcuts and
 * per-app badges have their place in this layout and arrive with those features.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppOptionsBottomSheet(
    app: AppModel,
    shortcuts: List<ShortcutInfo> = emptyList(),
    hasShortcutHostPermission: Boolean = true,
    getIconBitmap: (AppModel) -> ImageBitmap?,
    getShortcutIconBitmap: (ShortcutInfo) -> ImageBitmap? = { null },
    onShortcutClick: (ShortcutInfo) -> Unit = {},
    isShortcutPinned: (ShortcutInfo) -> Boolean = { false },
    onToggleShortcutPin: (ShortcutInfo) -> Unit = {},
    onOpenDefaultLauncherSettings: () -> Unit = {},
    onRename: (String) -> Unit = {},
    isBadgeMuted: Boolean = false,
    onToggleBadge: () -> Unit = {},
    folders: List<FolderModel> = emptyList(),
    currentFolderId: String? = null,
    onMoveToFolder: (String) -> Unit = {},
    onCreateFolder: () -> Unit = {},
    onRemoveFromFolder: () -> Unit = {},
    onToggleFavorite: () -> Unit,
    onAttachOrChangeWidget: () -> Unit,
    onEditWidgets: () -> Unit,
    onAppInfoClick: () -> Unit,
    onUninstallClick: () -> Unit,
    onHideAppClick: () -> Unit,
    onChangeIconClick: () -> Unit = {},
    isAppLocked: Boolean = false,
    canUseBiometricLock: Boolean = false,
    onToggleAppLock: () -> Unit = {},
    onDismissRequest: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val iconBitmap = rememberAppIconBitmap(app, getIconBitmap(app))
    val colors = ArusTokens.colors

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = ArusTokens.radiusLg, topEnd = ArusTokens.radiusLg),
        containerColor = colors.surface,
        contentColor = colors.ink
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = ArusTokens.space4, end = ArusTokens.space4, bottom = ArusTokens.space4)
        ) {
            // Head: the app, nothing else (actions live in the thumb zone below).
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = ArusTokens.space2, bottom = ArusTokens.space3),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ArusTokens.space3)
            ) {
                // Tap the icon to change it, as the name beside it is tapped to rename it: both edit the
                // app's identity in place (docs/design ActionSheet).
                val changeIconLabel = stringResource(R.string.icon_pick_action)
                Box(
                    modifier = Modifier
                        .size(ArusTokens.space12)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onChangeIconClick)
                        .semantics { contentDescription = changeIconLabel },
                    contentAlignment = Alignment.Center
                ) {
                    if (iconBitmap != null) {
                        Image(bitmap = iconBitmap, contentDescription = null, modifier = Modifier.size(40.dp))
                    } else {
                        Box(modifier = Modifier.size(40.dp).clip(CircleShape).background(colors.surfaceRaised))
                    }
                    // Pencil badge, like the one beside the name.
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceRaised),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, tint = colors.inkMuted, modifier = Modifier.size(12.dp))
                    }
                }
                // Tap the name to rename the app in place (docs/design ActionSheet); a blank name
                // restores the app's own name.
                EditableSheetTitle(
                    text = app.label,
                    editKey = app.id,
                    fieldDescription = stringResource(R.string.app_name_field),
                    onRename = onRename,
                    modifier = Modifier.weight(1f)
                )
            }

            if (shortcuts.isNotEmpty() || !hasShortcutHostPermission) {
                SectionLabel(stringResource(R.string.section_shortcuts))
                if (!hasShortcutHostPermission) {
                    SheetRow(
                        leading = { Icon(Icons.Outlined.Tune, contentDescription = null, tint = colors.inkMuted, modifier = Modifier.size(20.dp)) },
                        label = stringResource(R.string.shortcuts_need_default),
                        onClick = onOpenDefaultLauncherSettings
                    )
                }
                PinnedShortcuts.pinnedFirst(shortcuts, isShortcutPinned).take(MAX_SHEET_SHORTCUTS).forEach { shortcut ->
                    val shortcutIcon = rememberShortcutIconBitmap(shortcut, getShortcutIconBitmap(shortcut))
                    val title = shortcut.shortLabel?.toString() ?: shortcut.longLabel?.toString() ?: stringResource(R.string.shortcut_fallback)
                    SheetRow(
                        leading = {
                            if (shortcutIcon != null) {
                                Image(bitmap = shortcutIcon, contentDescription = null, modifier = Modifier.size(20.dp))
                            } else {
                                Box(modifier = Modifier.size(20.dp).clip(CircleShape).background(colors.surfaceRaised))
                            }
                        },
                        label = title,
                        onClick = { onShortcutClick(shortcut) },
                        trailing = { ShortcutPinToggle(pinned = isShortcutPinned(shortcut)) { onToggleShortcutPin(shortcut) } }
                    )
                }
            }

            AppFolderSection(
                folders = folders,
                currentFolderId = currentFolderId,
                onMoveToFolder = onMoveToFolder,
                onCreateFolder = onCreateFolder,
                onRemoveFromFolder = onRemoveFromFolder
            )

            if (canUseBiometricLock || isAppLocked) {
                SheetRow(
                    leading = {
                        Icon(
                            imageVector = if (isAppLocked) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = if (isAppLocked) colors.arus else colors.inkMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    label = stringResource(if (isAppLocked) R.string.app_unlock_action else R.string.app_lock_action),
                    onClick = onToggleAppLock
                )
            }

            SectionLabel(stringResource(R.string.section_manage))
            val hasWidgets = app.popupWidgetIds.isNotEmpty()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp)
                    // Mist: one edgeless band behind the group instead of a card per item.
                    .drawBehind {
                        drawRect(
                            Brush.radialGradient(
                                colors = listOf(colors.surfaceRaised, Color.Transparent),
                                center = Offset(size.width * 0.3f, size.height / 2f),
                                radius = size.width * 0.6f
                            )
                        )
                    },
                verticalAlignment = Alignment.Top
            ) {
                // A short caption under each icon names it; the full action stays the spoken label.
                SheetAction(
                    icon = if (app.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    label = if (app.isFavorite) stringResource(R.string.favorite_remove) else stringResource(R.string.favorite_add),
                    active = app.isFavorite,
                    onClick = onToggleFavorite
                )
                SheetAction(
                    icon = Icons.Outlined.Widgets,
                    label = if (hasWidgets) stringResource(R.string.list_widget_manage) else stringResource(R.string.list_widget_add),
                    active = hasWidgets,
                    onClick = if (hasWidgets) onEditWidgets else onAttachOrChangeWidget
                )
                SheetAction(
                    icon = Icons.Outlined.NotificationsOff,
                    label = if (isBadgeMuted) stringResource(R.string.badge_on) else stringResource(R.string.badge_off),
                    active = isBadgeMuted,
                    onClick = onToggleBadge
                )
                SheetAction(icon = Icons.Outlined.VisibilityOff, label = stringResource(R.string.app_hide), onClick = onHideAppClick)
                SheetAction(icon = Icons.Outlined.Info, label = stringResource(R.string.app_info), onClick = onAppInfoClick)
                if (app.isUninstallable) {
                    SheetAction(icon = Icons.Outlined.Delete, label = stringResource(R.string.app_uninstall), tint = colors.danger, onClick = onUninstallClick)
                }
            }
        }
    }
}

/**
 * A sheet's title that becomes a text field when tapped (docs/design ActionSheet). The edit is saved
 * however it ends - Done, the field losing focus, or the sheet closing with it open - and nothing
 * is saved when the text is unchanged.
 */
@Composable
internal fun EditableSheetTitle(
    text: String,
    editKey: String,
    fieldDescription: String,
    onRename: (String) -> Unit,
    modifier: Modifier = Modifier,
    startEditing: Boolean = false
) {
    val colors = ArusTokens.colors
    var editing by remember(editKey) { mutableStateOf(startEditing) }
    var draft by remember(editKey) { mutableStateOf(TextFieldValue(text)) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    // Focus loss only counts after the field had focus: it starts unfocused before requestFocus.
    var hadFocus by remember(editKey) { mutableStateOf(false) }
    val titleStyle = TextStyle(
        fontFamily = ArusFonts.display,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
        color = colors.ink
    )
    val currentText by rememberUpdatedState(text)
    val currentOnRename by rememberUpdatedState(onRename)
    // Ends the edit once, whichever of Done, focus loss or disposal comes first.
    fun commit() {
        if (!editing) return
        editing = false
        if (draft.text != currentText) currentOnRename(draft.text)
    }
    if (editing) {
        LaunchedEffect(Unit) {
            draft = draft.copy(selection = TextRange(0, draft.text.length))
            focusRequester.requestFocus()
        }
        // The sheet can close (back, scrim, swipe) while the field is open: keep what was typed.
        DisposableEffect(Unit) { onDispose { commit() } }
        BasicTextField(
            value = draft,
            onValueChange = { draft = it },
            singleLine = true,
            textStyle = titleStyle,
            cursorBrush = SolidColor(colors.arus),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, capitalization = KeyboardCapitalization.Words),
            keyboardActions = KeyboardActions(onDone = {
                // Drop focus first: otherwise it moves to the next row as the field leaves, and a
                // hardware Enter's key-up clicks that row.
                focusManager.clearFocus()
                commit()
            }),
            modifier = modifier
                .focusRequester(focusRequester)
                .onFocusChanged { state -> if (state.isFocused) hadFocus = true else if (hadFocus) commit() }
                .semantics { contentDescription = fieldDescription }
        )
    } else {
        Row(
            modifier = modifier
                .clip(RoundedCornerShape(ArusTokens.radiusSm))
                .clickable(onClickLabel = stringResource(R.string.rename)) {
                    draft = TextFieldValue(text)
                    hadFocus = false
                    editing = true
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ArusTokens.space1)
        ) {
            Text(
                text = text,
                style = titleStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Icon(Icons.Outlined.Edit, contentDescription = null, tint = colors.inkMuted, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
internal fun SectionLabel(text: String) {
    Text(
        text = text,
        color = ArusTokens.colors.inkMuted,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = ArusTokens.space2, top = ArusTokens.space2, bottom = ArusTokens.space1)
    )
}

@Composable
internal fun SheetRow(
    leading: @Composable () -> Unit,
    label: String,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ArusTokens.space12)
            .clip(RoundedCornerShape(ArusTokens.radiusSm))
            .clickable(onClick = onClick)
            .padding(horizontal = ArusTokens.space2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ArusTokens.space3)
    ) {
        leading()
        Text(
            text = label,
            color = ArusTokens.colors.ink,
            fontSize = 15.sp,
            lineHeight = 22.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        trailing?.invoke()
    }
}

/** Pin to the favourites: `ink-muted` when not pinned, `kunyit` when pinned (docs/design ActionSheet). */
@Composable
internal fun ShortcutPinToggle(pinned: Boolean, onToggle: () -> Unit) {
    val colors = ArusTokens.colors
    val pinLabel = stringResource(if (pinned) R.string.shortcut_unpin else R.string.shortcut_pin)
    Box(
        modifier = Modifier
            .size(ArusTokens.space12)
            .clip(CircleShape)
            .clickable(role = Role.Switch, onClick = onToggle)
            .semantics { contentDescription = pinLabel },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
            contentDescription = null,
            tint = if (pinned) colors.kunyit else colors.inkMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * One action of a sheet's "Atur" row: a bare 20dp icon in a 48dp target, sharing the row's width
 * with its neighbours; active is `arus` with a 4dp dot, never a filled chip. Icons carry no caption
 * (the user's call); holding one shows [label] in a tooltip, the Android way to name an icon-only
 * button, and [label] is what TalkBack reads.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RowScope.SheetAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    active: Boolean = false,
    tint: Color = if (active) ArusTokens.colors.arus else ArusTokens.colors.inkMuted
) {
    // The weight sits on a box of its own: TooltipBox wraps its anchor in a layout of its own,
    // which would drop the Row's weight and leave every action but the first at zero width.
    Box(modifier = Modifier.weight(1f)) { TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(ArusTokens.space12)
                .clip(RoundedCornerShape(ArusTokens.radiusSm))
                .clickable(role = Role.Button, onClick = onClick)
                .semantics(mergeDescendants = true) { contentDescription = label },
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            if (active) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 6.dp)
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(tint)
                )
            }
        }
    } }
}

@Composable
internal fun IconAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    active: Boolean = false,
    tint: Color = if (active) ArusTokens.colors.arus else ArusTokens.colors.inkMuted
) {
    Box(
        modifier = Modifier
            .size(ArusTokens.space12)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        if (active) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(tint)
            )
        }
    }
}
