package com.velocity.launcher.ui.compose.components

import com.velocity.launcher.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.platform.testTag
import com.velocity.launcher.data.AppModel
import android.content.pm.ShortcutInfo
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.velocity.launcher.ui.theme.AppLabelFontSize
import com.velocity.launcher.ui.theme.ArusTokens
import com.velocity.launcher.ui.theme.arusFocusRing
import com.velocity.launcher.ui.theme.SoftTextShadow
import com.velocity.launcher.ui.theme.shadowedTextStyle

/**
 * A pinned shortcut (docs/design AppRow): laid out like an app row, in Favorit or A-Z, with the
 * shortcut's own icon badged with its [app]'s icon, so it reads as that app's shortcut among the
 * apps. Tap runs it; holding opens its own sheet (ShortcutSheet).
 */
private val SHORTCUT_APP_BADGE = 20.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PinnedShortcutRow(
    shortcut: ShortcutInfo,
    app: AppModel?,
    getShortcutIconBitmap: (ShortcutInfo) -> ImageBitmap?,
    getIconBitmap: (AppModel) -> ImageBitmap?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val icon = rememberShortcutIconBitmap(shortcut, getShortcutIconBitmap(shortcut))
    val label = shortcut.shortLabel?.toString() ?: shortcut.longLabel?.toString() ?: shortcut.id
    val description = app?.let { stringResource(R.string.shortcut_of_app, label, it.spokenLabel()) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(ArusTokens.radiusSm))
            .arusFocusRing()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics { if (description != null) contentDescription = description }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val showIcon = LocalShowAppIcons.current
        if (showIcon) Box(modifier = Modifier.size(APP_ICON_DP).testTag("shortcut-icon"), contentAlignment = Alignment.Center) {
            if (icon != null) {
                Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(APP_ICON_DP))
            } else {
                Box(
                    modifier = Modifier
                        .size(APP_ICON_DP)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.2f))
                )
            }
            if (app != null) {
                // The owning app's icon, 18dp on the bottom right, ringed in `ground` like the
                // notification dot so it stays apart from the shortcut icon under it.
                val appIcon = rememberAppIconBitmap(app, getIconBitmap(app))
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 3.dp, y = 3.dp)
                        .testTag("shortcut-app-badge")
                        .size(SHORTCUT_APP_BADGE)
                        .clip(CircleShape)
                        .background(ArusTokens.colors.ground)
                        .padding(2.dp)
                ) {
                    if (appIcon != null) Image(bitmap = appIcon, contentDescription = null, modifier = Modifier.fillMaxSize())
                }
            }
        }
        val shortcutLabel: @Composable (Modifier) -> Unit = { labelModifier ->
            Text(
                text = label,
                style = shadowedTextStyle(SoftTextShadow),
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = AppLabelFontSize,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = labelModifier
            )
        }
        if (showIcon) {
            Spacer(modifier = Modifier.width(16.dp))
            shortcutLabel(Modifier.weight(1f))
        } else {
            IconlessLabel(hasNotification = false, label = shortcutLabel)
        }
    }
}
