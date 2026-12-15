package com.velocity.launcher.ui.compose.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WorkOff
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.velocity.launcher.R
import com.velocity.launcher.data.Space
import com.velocity.launcher.ui.theme.AppLabelFontSize
import com.velocity.launcher.ui.theme.ArusTokens
import com.velocity.launcher.ui.theme.SoftTextShadow
import com.velocity.launcher.ui.theme.arusFocusRing
import com.velocity.launcher.ui.theme.shadowedTextStyle

/** Display name for [space]: Biasa's empty name resolves to `R.string.space_biasa`. */
@Composable
fun spaceDisplayName(space: Space): String =
    space.name.ifEmpty { stringResource(R.string.space_biasa) }

/**
 * Floating bottom-right pill on the home screen: active space switcher button on the left (with
 * an optional foreign-notification dot) and search button on the right.
 */
@Composable
fun SpacePill(
    space: Space,
    foreignNotification: Boolean,
    onSwitchClick: () -> Unit,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ArusTokens.colors
    val spaceName = spaceDisplayName(space)
    val switchDescription = stringResource(R.string.space_pill_switch, spaceName)
    val searchDescription = stringResource(R.string.search)

    Row(
        modifier = modifier
            .height(44.dp)
            .shadow(8.dp, CircleShape, ambientColor = colors.liftShadow, spotColor = colors.liftShadow)
            .clip(CircleShape)
            .background(colors.surfaceRaised)
            .padding(start = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(width = 40.dp, height = 44.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onSwitchClick)
                .semantics { contentDescription = switchDescription },
            contentAlignment = Alignment.Center
        ) {
            Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(colors.arusTint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = SpaceIcons.iconFor(space.iconKey),
                        contentDescription = null,
                        tint = colors.arus,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (foreignNotification) {
                    // 8dp kunyit dot with a 2dp ring of the pill background (surfaceRaised).
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .testTag("foreign-notification-dot")
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceRaised)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(colors.kunyit)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .size(width = 48.dp, height = 44.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onSearchClick)
                .semantics { contentDescription = searchDescription },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = colors.ink,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Floating popup anchored above [SpacePill], listing every space in stored order plus
 * "Space baru" and "Atur space" actions. Uses [Popup] like [FolderPopup] for instant open/close.
 */
@Composable
fun SpaceSwitcherPopup(
    spaces: List<Space>,
    activeSpaceId: String,
    onSelectSpace: (String) -> Unit,
    onNewSpace: () -> Unit,
    onSpaceSettings: () -> Unit,
    onDismissRequest: () -> Unit,
    alignStart: Boolean = false,
    hasWorkProfile: Boolean = false,
    isWorkProfilePaused: Boolean = false,
    onToggleWorkProfile: () -> Unit = {}
) {
    val density = LocalDensity.current
    // Sit 8dp above the 44dp SpacePill anchor.
    val offsetY = -with(density) { (44.dp + ArusTokens.space2).roundToPx() }
    Popup(
        alignment = if (alignStart) Alignment.BottomStart else Alignment.BottomEnd,
        offset = IntOffset(0, offsetY),
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true)
    ) {
        SpaceSwitcherPopupContent(
            spaces = spaces,
            activeSpaceId = activeSpaceId,
            onSelectSpace = onSelectSpace,
            onNewSpace = onNewSpace,
            onSpaceSettings = onSpaceSettings,
            hasWorkProfile = hasWorkProfile,
            isWorkProfilePaused = isWorkProfilePaused,
            onToggleWorkProfile = onToggleWorkProfile
        )
    }
}

@Composable
internal fun SpaceSwitcherPopupContent(
    spaces: List<Space>,
    activeSpaceId: String,
    onSelectSpace: (String) -> Unit,
    onNewSpace: () -> Unit,
    onSpaceSettings: () -> Unit,
    modifier: Modifier = Modifier,
    hasWorkProfile: Boolean = false,
    isWorkProfilePaused: Boolean = false,
    onToggleWorkProfile: () -> Unit = {}
) {
    val colors = ArusTokens.colors
    Column(
        modifier = modifier
            .width(224.dp)
            .heightIn(max = 380.dp)
            .shadow(12.dp, RoundedCornerShape(ArusTokens.radiusMd), ambientColor = colors.liftShadow, spotColor = colors.liftShadow)
            .clip(RoundedCornerShape(ArusTokens.radiusMd))
            .background(colors.surfaceRaised)
            .padding(ArusTokens.space2)
    ) {
        SectionLabel(stringResource(R.string.space_switcher_title))

        Column(modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            spaces.forEach { space ->
                val isActive = space.id == activeSpaceId
                val name = spaceDisplayName(space)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(ArusTokens.space12)
                        .clip(RoundedCornerShape(ArusTokens.radiusSm))
                        .clickable { onSelectSpace(space.id) }
                        .padding(horizontal = ArusTokens.space2),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(ArusTokens.space3)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(if (isActive) colors.arusTint else colors.surface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = SpaceIcons.iconFor(space.iconKey),
                            contentDescription = null,
                            tint = if (isActive) colors.arus else colors.inkMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = name,
                        color = colors.ink,
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isActive) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = stringResource(R.string.selected),
                            tint = colors.arus,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (hasWorkProfile) {
            HorizontalDivider(
                modifier = Modifier.padding(vertical = ArusTokens.space1),
                color = colors.outline.copy(alpha = 0.25f)
            )
            val workLabel = stringResource(
                if (isWorkProfilePaused) R.string.work_profile_resume else R.string.work_profile_pause
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ArusTokens.space12)
                    .clip(RoundedCornerShape(ArusTokens.radiusSm))
                    .clickable(role = Role.Button, onClick = onToggleWorkProfile)
                    .padding(horizontal = ArusTokens.space2),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ArusTokens.space3)
            ) {
                Icon(
                    imageVector = if (isWorkProfilePaused) Icons.Outlined.WorkOutline else Icons.Outlined.WorkOff,
                    contentDescription = null,
                    tint = if (isWorkProfilePaused) colors.arus else colors.inkMuted,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = workLabel,
                    color = colors.ink,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = ArusTokens.space1),
            color = colors.outline.copy(alpha = 0.25f)
        )

        val newSpaceLabel = stringResource(R.string.space_new)
        val spaceSettingsLabel = stringResource(R.string.space_settings)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = ArusTokens.space1),
            horizontalArrangement = Arrangement.spacedBy(ArusTokens.space2)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(ArusTokens.radiusSm))
                    .background(colors.surface)
                    .clickable(role = Role.Button, onClick = onNewSpace)
                    .semantics { contentDescription = newSpaceLabel },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    tint = colors.ink,
                    modifier = Modifier.size(20.dp)
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(ArusTokens.radiusSm))
                    .background(colors.surface)
                    .clickable(role = Role.Button, onClick = onSpaceSettings)
                    .semantics { contentDescription = spaceSettingsLabel },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = null,
                    tint = colors.ink,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Row appended after favourites in a favourites-only space to temporarily reveal all apps without
 * changing stored space settings.
 */
@Composable
fun ShowAllAppsRow(
    hiddenCount: Int,
    spaceName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ArusTokens.colors
    val title = stringResource(R.string.space_show_all_apps)
    val caption = stringResource(R.string.space_hidden_apps_caption, hiddenCount, spaceName)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(ArusTokens.radiusSm))
            .arusFocusRing()
            .clickable(onClickLabel = title, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(APP_ICON_DP)
                .clip(CircleShape)
                .background(colors.surfaceRaised),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Apps,
                contentDescription = null,
                tint = colors.arus,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = shadowedTextStyle(SoftTextShadow),
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = AppLabelFontSize,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = caption,
                style = shadowedTextStyle(SoftTextShadow),
                color = colors.inkMuted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
