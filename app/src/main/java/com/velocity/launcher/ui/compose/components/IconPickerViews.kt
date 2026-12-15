package com.velocity.launcher.ui.compose.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velocity.launcher.R
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.data.IconOverride
import com.velocity.launcher.data.InstalledIconPack
import com.velocity.launcher.ui.theme.ArusTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A pack drawable's name as people read it: `google_chrome` → `google chrome`. */
internal fun iconDisplayName(drawable: String): String = drawable.replace('_', ' ').trim()

/** The pack's icons whose name holds every word of [query], in the pack's order. */
internal fun iconsMatching(drawables: List<String>, query: String): List<String> {
    val words = query.lowercase().split(' ', '_').filter { it.isNotBlank() }
    if (words.isEmpty()) return drawables
    return drawables.filter { name -> val n = name.lowercase(); words.all { it in n } }
}

/** Pengaturan › Tampilan › Ikon › Icon pack: none, or one of the installed ADW packs. */
@Composable
internal fun IconPackRow(packs: List<InstalledIconPack>, selected: String?, onSelect: (String?) -> Unit) {
    var choosing by remember { mutableStateOf(false) }
    val current = packs.firstOrNull { it.packageName == selected }?.label ?: stringResource(R.string.icon_pack_none)
    GestureLikeRow(
        title = stringResource(R.string.icon_pack),
        subtitle = if (packs.isEmpty()) stringResource(R.string.icon_pack_none_installed) else current,
        enabled = packs.isNotEmpty(),
        onClick = { choosing = true }
    )
    if (choosing) {
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text(stringResource(R.string.icon_pack)) },
            text = {
                Column {
                    (listOf<InstalledIconPack?>(null) + packs).forEach { pack ->
                        val isSelected = pack?.packageName == selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(selected = isSelected, role = Role.RadioButton) {
                                    onSelect(pack?.packageName)
                                    choosing = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = isSelected, onClick = null)
                            Text(pack?.label ?: stringResource(R.string.icon_pack_none), modifier = Modifier.padding(start = 12.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosing = false }) { Text(stringResource(R.string.framer_cancel)) } }
        )
    }
}

/** A settings row that opens something, styled like [GestureSwitchRow] without its switch. */
@Composable
private fun GestureLikeRow(title: String, subtitle: String, enabled: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp)
    ) {
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = if (enabled) 0.9f else 0.4f)
        )
        Text(text = subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f))
    }
}

/**
 * Sheet › Ganti ikon: an icon from an installed pack for [app] alone, or back to its own. Packs
 * hold thousands of icons, so the grid loads only what scrolls into view, and a search narrows it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IconPickerSheet(
    app: AppModel,
    packs: List<InstalledIconPack>,
    selectedPack: String?,
    current: IconOverride?,
    onPick: (IconOverride?) -> Unit,
    onDismissRequest: () -> Unit
) {
    val colors = ArusTokens.colors
    val loader = rememberAppIconLoader()
    var pack by rememberSaveable { mutableStateOf(current?.pack ?: selectedPack ?: packs.firstOrNull()?.packageName) }
    var query by rememberSaveable { mutableStateOf("") }
    val drawables by produceState(emptyList<String>(), pack) {
        value = emptyList()
        value = pack?.let { p -> withContext(Dispatchers.IO) { loader.iconPack(p)?.pickable.orEmpty() } }.orEmpty()
    }
    val shown = remember(drawables, query) { iconsMatching(drawables, query) }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = ArusTokens.radiusLg, topEnd = ArusTokens.radiusLg),
        containerColor = colors.surface,
        contentColor = colors.ink
    ) {
        Column(modifier = Modifier.padding(start = ArusTokens.space4, end = ArusTokens.space4, bottom = ArusTokens.space4)) {
            Text(
                text = stringResource(R.string.icon_pick_title, app.label),
                fontSize = 22.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = ArusTokens.space2, bottom = ArusTokens.space3)
            )
            SheetRow(
                leading = { Icon(Icons.Outlined.Restore, contentDescription = null, tint = colors.inkMuted, modifier = Modifier.size(20.dp)) },
                label = stringResource(R.string.icon_pick_original),
                onClick = { onPick(null) }
            )
            if (packs.isEmpty()) {
                Text(
                    text = stringResource(R.string.icon_pack_none_installed),
                    color = colors.inkMuted,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(ArusTokens.space2)
                )
                return@Column
            }
            if (packs.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(ArusTokens.space2),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = ArusTokens.space2)
                ) {
                    packs.forEach { p ->
                        val isSelected = p.packageName == pack
                        Text(
                            text = p.label,
                            color = if (isSelected) colors.arus else colors.ink,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(ArusTokens.radiusSm))
                                .background(if (isSelected) colors.arusTint else colors.surfaceRaised)
                                .selectable(selected = isSelected, role = Role.RadioButton) { pack = p.packageName; query = "" }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.icon_pick_search)) },
                modifier = Modifier.fillMaxWidth().padding(vertical = ArusTokens.space2)
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                modifier = Modifier.fillMaxWidth().height(360.dp),
                horizontalArrangement = Arrangement.spacedBy(ArusTokens.space2),
                verticalArrangement = Arrangement.spacedBy(ArusTokens.space2)
            ) {
                items(shown, key = { it }) { drawable ->
                    val p = pack ?: return@items
                    val isCurrent = current?.pack == p && current.drawable == drawable
                    val name = iconDisplayName(drawable)
                    val icon by produceState<ImageBitmap?>(null, p, drawable) { value = loader.loadPackIcon(p, drawable, 96) }
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(CircleShape)
                            .background(if (isCurrent) colors.arusTint else colors.surfaceRaised)
                            .selectable(selected = isCurrent, role = Role.RadioButton) { onPick(IconOverride(p, drawable)) }
                            .semantics { contentDescription = name },
                        contentAlignment = Alignment.Center
                    ) {
                        icon?.let { Image(bitmap = it, contentDescription = null, modifier = Modifier.size(36.dp)) }
                    }
                }
            }
        }
    }
}
