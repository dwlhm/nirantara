package com.velocity.launcher.ui.compose.components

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
 * A shortcut pinned to the favourites (docs/design AppRow): laid out like a favourite app row,
 * with the shortcut's own icon. Tap runs it; holding opens its app's sheet, where it is unpinned.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PinnedShortcutRow(
    shortcut: ShortcutInfo,
    getShortcutIconBitmap: (ShortcutInfo) -> ImageBitmap?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val icon = rememberShortcutIconBitmap(shortcut, getShortcutIconBitmap(shortcut))
    val label = shortcut.shortLabel?.toString() ?: shortcut.longLabel?.toString() ?: shortcut.id
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(ArusTokens.radiusSm))
            .arusFocusRing()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(APP_ICON_DP), contentAlignment = Alignment.Center) {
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
        }
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            style = shadowedTextStyle(SoftTextShadow),
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = AppLabelFontSize,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
