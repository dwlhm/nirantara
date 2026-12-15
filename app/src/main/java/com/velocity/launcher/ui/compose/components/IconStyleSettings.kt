package com.velocity.launcher.ui.compose.components

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velocity.launcher.R
import com.velocity.launcher.data.IconShape
import com.velocity.launcher.data.IconShapes
import com.velocity.launcher.ui.theme.ArusTokens

/** The name each icon shape goes by in settings. */
private val IconShape.label: Int
    get() = when (this) {
        IconShape.SYSTEM -> R.string.icon_shape_system
        IconShape.CIRCLE -> R.string.icon_shape_circle
        IconShape.ROUNDED_SQUARE -> R.string.icon_shape_rounded_square
        IconShape.COOKIE_4 -> R.string.icon_shape_cookie_4
        IconShape.COOKIE_7 -> R.string.icon_shape_cookie_7
        IconShape.ARCH -> R.string.icon_shape_arch
    }

/**
 * Pengaturan › Tampilan › Ikon: the shape app icons are cut to, themed (monochrome) icons, and a
 * home list without icons. The size stays the list's 40dp.
 */
@Composable
internal fun IconStyleSection(
    shape: IconShape,
    themedIcons: Boolean,
    hideAppIcons: Boolean,
    onShapeChange: (IconShape) -> Unit,
    onThemedIconsChange: (Boolean) -> Unit,
    onHideAppIconsChange: (Boolean) -> Unit,
    iconPacks: List<com.velocity.launcher.data.InstalledIconPack> = emptyList(),
    iconPack: String? = null,
    onIconPackChange: (String?) -> Unit = {},
    forcedMonochrome: Boolean = false,
    onForcedMonochromeChange: (Boolean) -> Unit = {}
) {
    val colors = ArusTokens.colors
    Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Apps, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(
                    text = stringResource(R.string.icon_style_title),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.95f)
                )
            }
            Text(
                text = stringResource(R.string.icon_style_subtitle),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
            )
        }

        // Shapes, three to a row, each drawn as it will cut the icons.
        Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            IconShape.entries.chunked(3).forEach { row ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { option ->
                        val selected = option == shape
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(ArusTokens.radiusSm))
                                .selectable(selected = selected, role = Role.RadioButton) { onShapeChange(option) }
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val fill = if (selected) colors.arus else colors.inkMuted.copy(alpha = 0.35f)
                            Canvas(modifier = Modifier.size(40.dp)) {
                                val path = IconShapes.path(option, size.minDimension).asComposePath()
                                drawPath(path, fill)
                                if (option == IconShape.SYSTEM) drawPath(path, colors.ink.copy(alpha = 0.6f), style = Stroke(width = 1.5.dp.toPx()))
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(option.label),
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                color = if (selected) colors.arus else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f)
                            )
                        }
                    }
                }
            }
        }

        IconPackRow(iconPacks, iconPack, onIconPackChange)

        // The monochrome layer arrived with Android 13; before it there is nothing to theme.
        val themingAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        GestureSwitchRow(
            title = stringResource(R.string.icon_themed),
            subtitle = stringResource(if (themingAvailable) R.string.icon_themed_body else R.string.icon_themed_unavailable),
            checked = themedIcons && themingAvailable,
            onCheckedChange = onThemedIconsChange,
            enabled = themingAvailable
        )
        if (themedIcons && themingAvailable) {
            GestureSwitchRow(
                title = stringResource(R.string.icon_forced_monochrome),
                subtitle = stringResource(R.string.icon_forced_monochrome_body),
                checked = forcedMonochrome,
                onCheckedChange = onForcedMonochromeChange
            )
        }
        GestureSwitchRow(
            title = stringResource(R.string.icon_hide),
            subtitle = stringResource(R.string.icon_hide_body),
            checked = hideAppIcons,
            onCheckedChange = onHideAppIconsChange
        )
    }
}
