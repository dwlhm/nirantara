package com.velocity.launcher.ui.compose.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velocity.launcher.R
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.data.ItemState
import com.velocity.launcher.data.Space
import com.velocity.launcher.data.Spaces
import com.velocity.launcher.ui.theme.ArusTokens

/**
 * Two-step "Space baru" flow:
 * - Step 1: icon (via [SpaceIconPickerSheet]), name, and the three space toggles.
 * - Step 2: per-app favourite / hidden selection over all installed apps.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewSpaceScreen(
    allApps: List<AppModel>,
    getIconBitmap: (AppModel) -> ImageBitmap?,
    onCreateSpace: (
        name: String,
        iconKey: String,
        showAlphaList: Boolean,
        crossSpaceSearch: Boolean,
        foreignBadges: Boolean,
        itemStates: Map<String, ItemState>
    ) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ArusTokens.colors
    var step by remember { mutableIntStateOf(1) }
    var name by remember { mutableStateOf("") }
    var iconKey by remember { mutableStateOf("work") }
    var showAlphaList by remember { mutableStateOf(true) }
    var crossSpaceSearch by remember { mutableStateOf(false) }
    var foreignBadges by remember { mutableStateOf(false) }
    var itemStates by remember { mutableStateOf<Map<String, ItemState>>(emptyMap()) }
    var searchQuery by remember { mutableStateOf("") }
    var iconPickerOpen by remember { mutableStateOf(false) }

    BackHandler {
        if (step == 2) step = 1 else onClose()
    }

    Surface(modifier = modifier.fillMaxSize(), color = colors.ground) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.space_new),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 20.sp,
                            color = colors.ink
                        )
                        Text(
                            text = stringResource(R.string.space_step_indicator, step, 2),
                            fontSize = 13.sp,
                            color = colors.inkMuted
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { if (step == 2) step = 1 else onClose() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = colors.ink
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )

            if (step == 1) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = ArusTokens.space4)
                ) {
                    Spacer(modifier = Modifier.height(ArusTokens.space2))
                    SpaceIdentityRow(
                        iconKey = iconKey,
                        name = name,
                        placeholder = stringResource(R.string.space_name_hint),
                        onPickIcon = { iconPickerOpen = true },
                        onNameChange = { name = it }
                    )
                    Spacer(modifier = Modifier.height(ArusTokens.space6))
                    SpaceToggleCard(
                        showAlphaList = showAlphaList,
                        crossSpaceSearch = crossSpaceSearch,
                        foreignBadges = foreignBadges,
                        onShowAlphaListChange = { showAlphaList = it },
                        onCrossSpaceSearchChange = { crossSpaceSearch = it },
                        onForeignBadgesChange = { foreignBadges = it }
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(ArusTokens.space4)
                ) {
                    Button(
                        onClick = { step = 2 },
                        enabled = name.trim().isNotEmpty(),
                        shape = RoundedCornerShape(ArusTokens.radiusSm),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.arus,
                            contentColor = colors.ground
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(ArusTokens.space12)
                    ) {
                        Text(text = stringResource(R.string.space_next), fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                val filteredApps = remember(allApps, searchQuery) {
                    val q = searchQuery.trim().lowercase()
                    if (q.isEmpty()) allApps else allApps.filter { appMatchesEditorQuery(it, q) }
                }
                Column(modifier = Modifier.weight(1f)) {
                    SpaceAppSearchField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        modifier = Modifier.padding(horizontal = ArusTokens.space4, vertical = ArusTokens.space2)
                    )
                    if (!showAlphaList) {
                        Text(
                            text = stringResource(R.string.space_apps_hint_alpha_off),
                            color = colors.inkMuted,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = ArusTokens.space4, vertical = ArusTokens.space1)
                        )
                    }
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = ArusTokens.space4, vertical = ArusTokens.space2),
                        verticalArrangement = Arrangement.spacedBy(ArusTokens.space1)
                    ) {
                        items(filteredApps, key = { it.id }) { app ->
                            SpaceAppEditorRow(
                                app = app,
                                state = itemStates[app.appKey],
                                showAlphaList = showAlphaList,
                                getIconBitmap = getIconBitmap,
                                onToggleFavorite = {
                                    itemStates = Spaces.toggleFavoriteInMap(itemStates, app.appKey)
                                },
                                onToggleHidden = {
                                    itemStates = Spaces.toggleHiddenInMap(itemStates, app.appKey, showAlphaList)
                                }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(ArusTokens.space4)
                ) {
                    Button(
                        onClick = {
                            onCreateSpace(name, iconKey, showAlphaList, crossSpaceSearch, foreignBadges, itemStates)
                        },
                        shape = RoundedCornerShape(ArusTokens.radiusSm),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.arus,
                            contentColor = colors.ground
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(ArusTokens.space12)
                    ) {
                        Text(text = stringResource(R.string.space_create), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (iconPickerOpen) {
        SpaceIconPickerSheet(
            selectedKey = iconKey,
            onSave = { picked ->
                iconKey = picked
                iconPickerOpen = false
            },
            onDismissRequest = { iconPickerOpen = false }
        )
    }
}

/**
 * "Atur space" screen: edits the selected space's icon, name, three toggles, per-app states
 * (star = favourite, eye = hide; star disabled when hidden, eye disabled while A–Z list is off),
 * and allows deleting non-Biasa spaces.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpaceSettingsScreen(
    spaces: List<Space>,
    initialSpaceId: String,
    allApps: List<AppModel>,
    spaceItemStates: Map<String, Map<String, ItemState>>,
    getIconBitmap: (AppModel) -> ImageBitmap?,
    onUpdateSpace: (Space) -> Unit,
    onSetAppState: (spaceId: String, appKey: String, state: ItemState?) -> Unit,
    onDeleteSpace: (spaceId: String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    hasWorkProfile: Boolean = false,
    onMoveSpace: (spaceId: String, delta: Int) -> Unit = { _, _ -> },
    onMoveFavoriteApp: (spaceId: String, appKey: String, delta: Int) -> Unit = { _, _, _ -> }
) {
    val colors = ArusTokens.colors
    var selectedId by remember(initialSpaceId) { mutableStateOf(initialSpaceId) }
    val space = spaces.firstOrNull { it.id == selectedId } ?: spaces.firstOrNull() ?: Spaces.biasa()
    var nameDraft by remember(space.id) { mutableStateOf(space.name) }
    LaunchedEffect(space.id, space.name) {
        if (nameDraft != space.name) nameDraft = space.name
    }
    var searchQuery by remember { mutableStateOf("") }
    var iconPickerOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val states = spaceItemStates[space.id].orEmpty()
    val filteredApps = remember(allApps, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) allApps else allApps.filter { appMatchesEditorQuery(it, q) }
    }

    BackHandler(onBack = onClose)

    Surface(modifier = modifier.fillMaxSize(), color = colors.ground) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.space_settings),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 20.sp,
                        color = colors.ink
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = colors.ink
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    start = ArusTokens.space4,
                    end = ArusTokens.space4,
                    bottom = ArusTokens.space6
                ),
                verticalArrangement = Arrangement.spacedBy(ArusTokens.space2)
            ) {
                if (spaces.size > 1) {
                    item(key = "space_chips") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(ArusTokens.space2),
                            modifier = Modifier.fillMaxWidth().padding(bottom = ArusTokens.space2)
                        ) {
                            items(spaces, key = { it.id }) { candidate ->
                                val selected = candidate.id == space.id
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (selected) colors.arusTint else colors.surfaceRaised)
                                        .clickable { selectedId = candidate.id }
                                        .padding(horizontal = ArusTokens.space3, vertical = ArusTokens.space2),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(ArusTokens.space2)
                                ) {
                                    Icon(
                                        imageVector = SpaceIcons.iconFor(candidate.iconKey),
                                        contentDescription = null,
                                        tint = if (selected) colors.arus else colors.inkMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = spaceDisplayName(candidate),
                                        color = if (selected) colors.arus else colors.ink,
                                        fontSize = 14.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                    if (selected && candidate.id != Spaces.BIASA_ID && spaces.size > 2) {
                                        val idx = spaces.indexOfFirst { it.id == candidate.id }
                                        if (idx > 1) {
                                            IconButton(onClick = { onMoveSpace(candidate.id, -1) }, modifier = Modifier.size(24.dp)) {
                                                Icon(Icons.Default.KeyboardArrowUp, contentDescription = stringResource(R.string.reorder_up), tint = colors.arus, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        if (idx in 1 until spaces.lastIndex) {
                                            IconButton(onClick = { onMoveSpace(candidate.id, 1) }, modifier = Modifier.size(24.dp)) {
                                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = stringResource(R.string.reorder_down), tint = colors.arus, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "identity") {
                    SpaceIdentityRow(
                        iconKey = space.iconKey,
                        name = nameDraft,
                        placeholder = if (space.id == Spaces.BIASA_ID) {
                            stringResource(R.string.space_biasa)
                        } else {
                            stringResource(R.string.space_name_hint)
                        },
                        onPickIcon = { iconPickerOpen = true },
                        onNameChange = { next ->
                            nameDraft = next
                            val trimmed = next.trim()
                            if (space.id == Spaces.BIASA_ID || trimmed.isNotEmpty()) {
                                onUpdateSpace(space.copy(name = trimmed))
                            }
                        }
                    )
                }

                item(key = "toggles") {
                    Spacer(modifier = Modifier.height(ArusTokens.space2))
                    SpaceToggleCard(
                        showAlphaList = space.showAlphaList,
                        crossSpaceSearch = space.crossSpaceSearch,
                        foreignBadges = space.foreignBadges,
                        onShowAlphaListChange = { onUpdateSpace(space.copy(showAlphaList = it)) },
                        onCrossSpaceSearchChange = { onUpdateSpace(space.copy(crossSpaceSearch = it)) },
                        onForeignBadgesChange = { onUpdateSpace(space.copy(foreignBadges = it)) },
                        showPauseWorkProfile = hasWorkProfile,
                        pauseWorkProfile = space.pauseWorkProfile,
                        onPauseWorkProfileChange = { onUpdateSpace(space.copy(pauseWorkProfile = it)) }
                    )
                }

                item(key = "apps_header") {
                    Spacer(modifier = Modifier.height(ArusTokens.space2))
                    SectionLabel(stringResource(R.string.space_apps_section))
                    SpaceAppSearchField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it }
                    )
                    if (!space.showAlphaList) {
                        Text(
                            text = stringResource(R.string.space_apps_hint_alpha_off),
                            color = colors.inkMuted,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = ArusTokens.space1)
                        )
                    }
                }

                items(filteredApps, key = { it.id }) { app ->
                    val currentState = states[app.appKey]
                    SpaceAppEditorRow(
                        app = app,
                        state = currentState,
                        showAlphaList = space.showAlphaList,
                        getIconBitmap = getIconBitmap,
                        onToggleFavorite = {
                            val next = Spaces.toggleFavoriteInMap(states, app.appKey)[app.appKey]
                            if (next != currentState) onSetAppState(space.id, app.appKey, next)
                        },
                        onToggleHidden = {
                            val next = Spaces.toggleHiddenInMap(states, app.appKey, space.showAlphaList)[app.appKey]
                            if (next != currentState) onSetAppState(space.id, app.appKey, next)
                        },
                        onMoveFavoriteUp = if (currentState == ItemState.FAVORITE) {
                            { onMoveFavoriteApp(space.id, app.appKey, -1) }
                        } else null,
                        onMoveFavoriteDown = if (currentState == ItemState.FAVORITE) {
                            { onMoveFavoriteApp(space.id, app.appKey, 1) }
                        } else null
                    )
                }

                if (space.id != Spaces.BIASA_ID) {
                    item(key = "delete_space") {
                        Spacer(modifier = Modifier.height(ArusTokens.space4))
                        OutlinedButton(
                            onClick = { confirmDelete = true },
                            shape = RoundedCornerShape(ArusTokens.radiusSm),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.danger),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(ArusTokens.space12)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(ArusTokens.space2))
                            Text(text = stringResource(R.string.space_delete), fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }

    if (iconPickerOpen) {
        SpaceIconPickerSheet(
            selectedKey = space.iconKey,
            onSave = { picked ->
                onUpdateSpace(space.copy(iconKey = picked))
                iconPickerOpen = false
            },
            onDismissRequest = { iconPickerOpen = false }
        )
    }

    if (confirmDelete && space.id != Spaces.BIASA_ID) {
        val displayName = spaceDisplayName(space)
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = colors.surface,
            titleContentColor = colors.ink,
            textContentColor = colors.inkMuted,
            title = { Text(stringResource(R.string.space_delete_title, displayName)) },
            text = { Text(stringResource(R.string.space_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        val deletedId = space.id
                        selectedId = Spaces.BIASA_ID
                        onDeleteSpace(deletedId)
                    }
                ) {
                    Text(stringResource(R.string.widget_remove), color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.space_cancel), color = colors.inkMuted)
                }
            }
        )
    }
}

/** Sheet displaying the 30 icons from [SpaceIcons.catalog], with "Acak" and "Simpan" actions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpaceIconPickerSheet(
    selectedKey: String,
    onSave: (String) -> Unit,
    onDismissRequest: () -> Unit
) {
    val colors = ArusTokens.colors
    var pickedKey by remember(selectedKey) { mutableStateOf(selectedKey) }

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
                .navigationBarsPadding()
                .padding(start = ArusTokens.space4, end = ArusTokens.space4, bottom = ArusTokens.space4)
        ) {
            SectionLabel(stringResource(R.string.space_pick_icon))
            Spacer(modifier = Modifier.height(ArusTokens.space2))

            LazyVerticalGrid(
                columns = GridCells.Fixed(6),
                horizontalArrangement = Arrangement.spacedBy(ArusTokens.space2),
                verticalArrangement = Arrangement.spacedBy(ArusTokens.space2),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(296.dp)
            ) {
                items(SpaceIcons.catalog, key = { it.key }) { item ->
                    val selected = item.key == pickedKey
                    val iconLabel = stringResource(item.label)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (selected) colors.arusTint else colors.surfaceRaised)
                            .then(
                                if (selected) Modifier.border(1.5.dp, colors.arus, CircleShape) else Modifier
                            )
                            .selectable(selected = selected, role = Role.RadioButton) { pickedKey = item.key }
                            .semantics { contentDescription = iconLabel },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = if (selected) colors.arus else colors.inkMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(ArusTokens.space4))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ArusTokens.space3)
            ) {
                OutlinedButton(
                    onClick = {
                        val candidates = SpaceIcons.catalog.map { it.key }.filter { it != pickedKey }
                        if (candidates.isNotEmpty()) pickedKey = candidates.random()
                    },
                    shape = RoundedCornerShape(ArusTokens.radiusSm),
                    contentPadding = PaddingValues(horizontal = ArusTokens.space4),
                    modifier = Modifier.height(ArusTokens.space12)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Casino,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(ArusTokens.space2))
                    Text(stringResource(R.string.space_icon_randomize))
                }
                Button(
                    onClick = { onSave(pickedKey) },
                    shape = RoundedCornerShape(ArusTokens.radiusSm),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.arus,
                        contentColor = colors.ground
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(ArusTokens.space12)
                ) {
                    Text(stringResource(R.string.space_icon_save), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun SpaceIdentityRow(
    iconKey: String,
    name: String,
    placeholder: String,
    onPickIcon: () -> Unit,
    onNameChange: (String) -> Unit
) {
    val colors = ArusTokens.colors
    val pickLabel = stringResource(R.string.space_pick_icon)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ArusTokens.space3)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clickable(role = Role.Button, onClick = onPickIcon)
                .semantics { contentDescription = pickLabel },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(colors.arusTint)
                    .border(1.5.dp, colors.arus.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SpaceIcons.iconFor(iconKey),
                    contentDescription = null,
                    tint = colors.arus,
                    modifier = Modifier.size(26.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(colors.ground)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceRaised),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = null,
                    tint = colors.ink,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
        OutlinedTextField(
            value = name,
            onValueChange = { onNameChange(it.take(Spaces.NAME_MAX_LENGTH)) },
            singleLine = true,
            label = { Text(stringResource(R.string.space_name_label)) },
            placeholder = { Text(placeholder, color = colors.inkMuted) },
            shape = RoundedCornerShape(ArusTokens.radiusSm),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = colors.ink,
                unfocusedTextColor = colors.ink,
                focusedBorderColor = colors.arus,
                unfocusedBorderColor = colors.outline.copy(alpha = 0.5f),
                focusedLabelColor = colors.arus,
                unfocusedLabelColor = colors.inkMuted,
                cursorColor = colors.arus
            ),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SpaceToggleCard(
    showAlphaList: Boolean,
    crossSpaceSearch: Boolean,
    foreignBadges: Boolean,
    onShowAlphaListChange: (Boolean) -> Unit,
    onCrossSpaceSearchChange: (Boolean) -> Unit,
    onForeignBadgesChange: (Boolean) -> Unit,
    showPauseWorkProfile: Boolean = false,
    pauseWorkProfile: Boolean = false,
    onPauseWorkProfileChange: (Boolean) -> Unit = {}
) {
    val colors = ArusTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ArusTokens.radiusMd))
            .background(colors.surface)
            .padding(vertical = ArusTokens.space1)
    ) {
        SpaceToggleRow(
            title = stringResource(R.string.space_toggle_alpha_title),
            subtitle = stringResource(R.string.space_toggle_alpha_subtitle),
            checked = showAlphaList,
            onCheckedChange = onShowAlphaListChange
        )
        SpaceToggleRow(
            title = stringResource(R.string.space_toggle_cross_search_title),
            subtitle = stringResource(R.string.space_toggle_cross_search_subtitle),
            checked = crossSpaceSearch,
            onCheckedChange = onCrossSpaceSearchChange
        )
        SpaceToggleRow(
            title = stringResource(R.string.space_toggle_foreign_badges_title),
            subtitle = stringResource(R.string.space_toggle_foreign_badges_subtitle),
            checked = foreignBadges,
            onCheckedChange = onForeignBadgesChange
        )
        if (showPauseWorkProfile) {
            SpaceToggleRow(
                title = stringResource(R.string.work_profile_pause_in_space),
                subtitle = stringResource(R.string.work_profile_pause_in_space_body),
                checked = pauseWorkProfile,
                onCheckedChange = onPauseWorkProfileChange
            )
        }
    }
}

@Composable
private fun SpaceToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = ArusTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = ArusTokens.space4, vertical = ArusTokens.space3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ArusTokens.space3)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = colors.inkMuted,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.ground,
                checkedTrackColor = colors.arus
            )
        )
    }
}

@Composable
private fun SpaceAppSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ArusTokens.colors
    val hint = stringResource(R.string.search_apps_hint)
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = TextStyle(color = colors.ink, fontSize = 15.sp),
        cursorBrush = SolidColor(colors.arus),
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = hint },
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
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = colors.inkMuted,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(ArusTokens.space2))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) Text(hint, color = colors.inkMuted, fontSize = 15.sp)
                    field()
                }
            }
        }
    )
}

/** One app in a space editor: the star toggles favourite, the eye whether it is listed. */
@Composable
internal fun SpaceAppEditorRow(
    app: AppModel,
    state: ItemState?,
    showAlphaList: Boolean,
    getIconBitmap: (AppModel) -> ImageBitmap?,
    onToggleFavorite: () -> Unit,
    onToggleHidden: () -> Unit,
    onMoveFavoriteUp: (() -> Unit)? = null,
    onMoveFavoriteDown: (() -> Unit)? = null
) {
    val colors = ArusTokens.colors
    val isFavorite = state == ItemState.FAVORITE
    val isHidden = state == ItemState.HIDDEN
    val starEnabled = !isHidden
    val eyeEnabled = showAlphaList
    val icon = rememberAppIconBitmap(app, getIconBitmap(app))
    val starDesc = stringResource(R.string.space_toggle_favorite_cd, app.label)
    val eyeDesc = stringResource(R.string.space_toggle_hide_cd, app.label)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ArusTokens.radiusSm))
            .background(colors.surface)
            .padding(horizontal = ArusTokens.space3, vertical = ArusTokens.space2),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = null,
                modifier = Modifier
                    .size(32.dp)
                    .alpha(if (isHidden) ArusTokens.OPACITY_DIMMED else 1f)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceRaised)
            )
        }
        Spacer(modifier = Modifier.width(ArusTokens.space3))
        Text(
            text = app.label,
            color = if (isHidden) colors.inkMuted else colors.ink,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        // Toggles, so TalkBack reads each one's state with its label.
        if (onMoveFavoriteUp != null && onMoveFavoriteDown != null) {
            IconButton(onClick = onMoveFavoriteUp, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = stringResource(R.string.reorder_up), tint = colors.inkMuted, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onMoveFavoriteDown, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = stringResource(R.string.reorder_down), tint = colors.inkMuted, modifier = Modifier.size(18.dp))
            }
        }
        IconToggleButton(
            checked = isFavorite,
            onCheckedChange = { onToggleFavorite() },
            enabled = starEnabled,
            modifier = Modifier
                .alpha(if (starEnabled) 1f else ArusTokens.OPACITY_DISABLED)
                .semantics { contentDescription = starDesc }
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                contentDescription = null,
                tint = if (isFavorite) colors.kunyit else colors.inkMuted,
                modifier = Modifier.size(22.dp)
            )
        }
        IconToggleButton(
            checked = !isHidden,
            onCheckedChange = { onToggleHidden() },
            enabled = eyeEnabled,
            modifier = Modifier
                .alpha(if (eyeEnabled) 1f else ArusTokens.OPACITY_DISABLED)
                .semantics { contentDescription = eyeDesc }
        ) {
            Icon(
                imageVector = if (isHidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                contentDescription = null,
                tint = if (isHidden) colors.danger else colors.inkMuted,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/** Matches label, original name of renamed apps, word prefixes, and initialisms. */
internal fun appMatchesEditorQuery(app: AppModel, q: String): Boolean {
    if (app.normalizedLabel.contains(q)) return true
    if (app.originalLabel?.lowercase()?.contains(q) == true) return true
    if (app.initialisms.any { it.startsWith(q) }) return true
    if (app.originalInitialisms.any { it.startsWith(q) }) return true
    return false
}
