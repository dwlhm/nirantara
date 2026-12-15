package com.velocity.launcher.ui.compose.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velocity.launcher.ui.theme.ArusTokens

/**
 * The confirmation another app's "Add to home screen" opens (PinItemActivity): what is being
 * added, where it will appear, and the add button in the thumb zone. A shortcut shows its icon
 * beside its name, a widget its provider preview above it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PinItemSheet(
    sectionLabel: String,
    title: String,
    source: String?,
    hint: String,
    preview: ImageBitmap?,
    isWidget: Boolean,
    message: String?,
    confirmLabel: String,
    cancelLabel: String,
    enabled: Boolean,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
            SectionLabel(sectionLabel)

            if (isWidget) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = ArusTokens.space2)
                        .heightIn(min = 96.dp, max = 200.dp)
                        .clip(RoundedCornerShape(ArusTokens.radiusLg))
                        .background(colors.surfaceRaised),
                    contentAlignment = Alignment.Center
                ) {
                    if (preview != null) {
                        Image(
                            bitmap = preview,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.padding(ArusTokens.space3)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = ArusTokens.space2, top = ArusTokens.space2, bottom = ArusTokens.space3),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ArusTokens.space3)
            ) {
                if (!isWidget) {
                    if (preview != null) {
                        Image(bitmap = preview, contentDescription = null, modifier = Modifier.size(40.dp))
                    } else {
                        Box(modifier = Modifier.size(40.dp).clip(CircleShape).background(colors.surfaceRaised))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = colors.ink,
                        fontSize = 17.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (source != null) {
                        Text(text = source, color = colors.inkMuted, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 1)
                    }
                }
            }

            Text(
                text = message ?: hint,
                color = if (message != null) colors.ink else colors.inkMuted,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(start = ArusTokens.space2, bottom = ArusTokens.space4)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ArusTokens.space2)
            ) {
                PinSheetButton(
                    label = cancelLabel,
                    fill = Color.Transparent,
                    textColor = colors.ink,
                    enabled = true,
                    onClick = onDismissRequest,
                    modifier = Modifier.weight(1f)
                )
                PinSheetButton(
                    label = confirmLabel,
                    fill = colors.kunyit,
                    textColor = colors.onKunyit,
                    enabled = enabled,
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PinSheetButton(
    label: String,
    fill: Color,
    textColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(ArusTokens.space12)
            .clip(RoundedCornerShape(ArusTokens.radiusSm))
            .background(fill.copy(alpha = if (enabled) fill.alpha else fill.alpha * ArusTokens.OPACITY_DISABLED))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor.copy(alpha = if (enabled) 1f else ArusTokens.OPACITY_DISABLED),
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

