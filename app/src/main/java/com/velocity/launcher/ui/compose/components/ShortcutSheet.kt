package com.velocity.launcher.ui.compose.components

import android.content.pm.ShortcutInfo
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velocity.launcher.R
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.ui.theme.ArusTokens

/**
 * A pinned shortcut's sheet (hold its row): it is an item like an app, so it can be a favourite
 * or hidden in the active space, or unpinned from every space. [app] is the shortcut's app, whose
 * own sheet stays one row away.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortcutSheet(
    shortcut: ShortcutInfo,
    app: AppModel?,
    isFavorite: Boolean,
    getShortcutIconBitmap: (ShortcutInfo) -> ImageBitmap?,
    onToggleFavorite: () -> Unit,
    onHide: () -> Unit,
    onUnpin: () -> Unit,
    onOpenApp: (AppModel) -> Unit,
    onDismissRequest: () -> Unit
) {
    val colors = ArusTokens.colors
    val label = shortcut.shortLabel?.toString() ?: shortcut.longLabel?.toString() ?: shortcut.id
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
                rememberShortcutIconBitmap(shortcut, getShortcutIconBitmap(shortcut))?.let {
                    Image(bitmap = it, contentDescription = null, modifier = Modifier.size(40.dp))
                }
                Text(
                    text = label,
                    fontSize = 22.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            SectionLabel(stringResource(R.string.section_manage))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                LabeledAction(
                    icon = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    caption = stringResource(R.string.caption_favorite),
                    label = stringResource(if (isFavorite) R.string.favorite_remove else R.string.favorite_add),
                    active = isFavorite,
                    onClick = onToggleFavorite
                )
                LabeledAction(
                    icon = Icons.Outlined.VisibilityOff,
                    caption = stringResource(R.string.caption_hide),
                    label = stringResource(R.string.app_hide),
                    onClick = onHide
                )
                LabeledAction(
                    icon = Icons.Outlined.PushPin,
                    caption = stringResource(R.string.caption_unpin),
                    label = stringResource(R.string.shortcut_unpin),
                    onClick = onUnpin
                )
            }
            if (app != null) {
                SheetRow(
                    leading = { Icon(Icons.Outlined.Tune, contentDescription = null, tint = colors.inkMuted, modifier = Modifier.size(20.dp)) },
                    label = stringResource(R.string.shortcut_open_app_sheet, app.label),
                    onClick = { onOpenApp(app) }
                )
            }
        }
    }
}
