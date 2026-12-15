package com.velocity.launcher.ui.compose.components

import com.velocity.launcher.R
import androidx.compose.ui.res.stringResource
import com.velocity.launcher.data.AppSubtitles
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.pm.ShortcutInfo
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.ui.compose.FolderModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HiddenAppsScreen(
    hiddenApps: List<AppModel>,
    getIconBitmap: (AppModel) -> ImageBitmap?,
    onUnhideApp: (AppModel) -> Unit,
    hiddenFolders: List<FolderModel> = emptyList(),
    hiddenShortcuts: List<ShortcutInfo> = emptyList(),
    spaceName: String = "",
    getShortcutIconBitmap: (ShortcutInfo) -> ImageBitmap? = { null },
    onUnhideFolder: (FolderModel) -> Unit = {},
    onUnhideShortcut: (ShortcutInfo) -> Unit = {},
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.98f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top App Bar
            TopAppBar(
                title = {
                    Column {
                        val resolvedSpaceName = spaceName.ifEmpty { stringResource(R.string.space_biasa) }
                        Text(
                            text = stringResource(R.string.hidden_apps_title_in_space, resolvedSpaceName),
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp
                        )
                        Text(
                            text = stringResource(R.string.hidden_apps_subtitle),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                )
            )

            if (hiddenApps.isEmpty() && hiddenFolders.isEmpty() && hiddenShortcuts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.VisibilityOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.35f),
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.hidden_apps_empty),
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.hidden_apps_empty_hint),
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f),
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val subtitles = AppSubtitles.of(hiddenApps)
                    items(hiddenApps, key = { it.id }) { app ->
                        val iconBitmap = rememberAppIconBitmap(app, getIconBitmap(app))
                        HiddenRow(
                            icon = { iconBitmap?.let { Image(bitmap = it, contentDescription = app.spokenLabel(), modifier = Modifier.size(40.dp)) } },
                            label = app.label,
                            subtitle = subtitles[app.id],
                            onUnhide = { onUnhideApp(app) }
                        )
                    }
                    items(hiddenFolders, key = { "folder_${it.id}" }) { folder ->
                        HiddenRow(
                            icon = { FolderIcon(folder.apps, getIconBitmap, size = 40.dp) },
                            label = folder.name,
                            subtitle = null,
                            onUnhide = { onUnhideFolder(folder) }
                        )
                    }
                    items(hiddenShortcuts, key = { "shortcut_${it.`package`}_${it.id}_${it.userHandle.hashCode()}" }) { shortcut ->
                        val iconBitmap = rememberShortcutIconBitmap(shortcut, getShortcutIconBitmap(shortcut))
                        HiddenRow(
                            icon = { iconBitmap?.let { Image(bitmap = it, contentDescription = null, modifier = Modifier.size(40.dp)) } },
                            label = shortcut.shortLabel?.toString() ?: shortcut.id,
                            subtitle = null,
                            onUnhide = { onUnhideShortcut(shortcut) }
                        )
                    }
                }
            }
        }
    }
}

/** One hidden item (app, folder or pinned shortcut) with its "Tampilkan" button. */
@Composable
private fun HiddenRow(icon: @Composable () -> Unit, label: String, subtitle: String?, onUnhide: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon()
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                subtitle?.let {
                    Text(
                        text = it,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            OutlinedButton(onClick = onUnhide, shape = RoundedCornerShape(12.dp)) {
                Text(text = stringResource(R.string.hidden_apps_unhide), fontSize = 13.sp)
            }
        }
    }
}
