package com.velocity.launcher.ui.compose.components

import com.velocity.launcher.R
import androidx.compose.ui.res.stringResource
import android.content.pm.ShortcutInfo
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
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
import com.velocity.launcher.data.PinnedShortcuts
import com.velocity.launcher.ui.theme.ArusTokens

/** Shortcuts shown in the popup (docs/design ShortcutPopup). */
private const val MAX_POPUP_SHORTCUTS = 4

/**
 * Places the popup beside the swiped row: past the row's icon column, just below the row, or
 * above it when there is no room below.
 */
internal fun shortcutPopupPosition(
    anchor: IntRect,
    window: IntSize,
    popup: IntSize,
    insetX: Int,
    gap: Int
): IntOffset {
    val x = (anchor.left + insetX).coerceIn(0, (window.width - popup.width).coerceAtLeast(0))
    val below = anchor.bottom + gap
    val y = if (below + popup.height <= window.height) below else (anchor.top - gap - popup.height).coerceAtLeast(0)
    return IntOffset(x, y)
}

/**
 * The popup a right swipe on an app row opens (docs/design/components/ShortcutPopup.md): the app's
 * shortcuts only, never widgets, on `surface-raised` with `radius-md`, next to the row. An app
 * without shortcuts opens nothing.
 */
@Composable
fun AppShortcutsPopup(
    app: AppModel,
    anchor: Rect?,
    shortcuts: List<ShortcutInfo>,
    hasShortcutHostPermission: Boolean = true,
    getShortcutIconBitmap: (ShortcutInfo) -> ImageBitmap?,
    onShortcutClick: (ShortcutInfo) -> Unit,
    isShortcutPinned: (ShortcutInfo) -> Boolean = { false },
    onToggleShortcutPin: (ShortcutInfo) -> Unit = {},
    onOpenDefaultLauncherSettings: () -> Unit = {},
    onDismissRequest: () -> Unit
) {
    if (hasShortcutHostPermission && shortcuts.isEmpty()) {
        LaunchedEffect(app.id) { onDismissRequest() }
        return
    }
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
                .shadow(12.dp, RoundedCornerShape(ArusTokens.radiusMd), ambientColor = colors.liftShadow, spotColor = colors.liftShadow)
                .clip(RoundedCornerShape(ArusTokens.radiusMd))
                .background(colors.surfaceRaised)
                .padding(ArusTokens.space2)
        ) {
            if (!hasShortcutHostPermission) {
                PopupRow(label = stringResource(R.string.shortcuts_need_default), onClick = onOpenDefaultLauncherSettings) {
                    Icon(Icons.Outlined.Tune, contentDescription = null, tint = colors.inkMuted, modifier = Modifier.size(20.dp))
                }
            }
            PinnedShortcuts.pinnedFirst(shortcuts, isShortcutPinned).take(MAX_POPUP_SHORTCUTS).forEach { shortcut ->
                val icon = rememberShortcutIconBitmap(shortcut, getShortcutIconBitmap(shortcut))
                val title = shortcut.shortLabel?.toString() ?: shortcut.longLabel?.toString() ?: stringResource(R.string.shortcut_fallback)
                PopupRow(
                    label = title,
                    onClick = { onShortcutClick(shortcut) },
                    trailing = { ShortcutPinToggle(pinned = isShortcutPinned(shortcut)) { onToggleShortcutPin(shortcut) } }
                ) {
                    if (icon != null) {
                        Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(20.dp))
                    } else {
                        Box(modifier = Modifier.size(20.dp).clip(CircleShape).background(colors.surface))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PopupRow(
    label: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    leading: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ArusTokens.space12)
            .clip(RoundedCornerShape(ArusTokens.radiusSm))
            .then(
                if (onLongClick != null) Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                else Modifier.clickable(onClick = onClick)
            )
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
