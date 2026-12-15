package com.velocity.launcher.ui.compose.components

import com.velocity.launcher.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.focusable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.ui.theme.ArusTokens
import com.velocity.launcher.ui.theme.arusFocusRing
import com.velocity.launcher.ui.theme.AppLabelFontSize
import com.velocity.launcher.ui.theme.SoftTextShadow
import com.velocity.launcher.ui.theme.shadowedTextStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private val SWIPE_HIGHLIGHT_CORNER_RADIUS_DP = 12.dp

/** docs/design AppRow: app icons in the list are 40dp. */
internal val APP_ICON_DP = 40.dp

/**
 * Whether the home list's rows draw their icons (Pengaturan › Tampilan › Sembunyikan ikon). Only the
 * home list provides false; search and sheets keep the default, so their icons always show.
 */
val LocalShowAppIcons = staticCompositionLocalOf { true }

/**
 * A row's label without its icon: as tall as the icon was, so the list and its rail keep their
 * geometry, with the notification dot moved beside the name.
 */
@Composable
internal fun RowScope.IconlessLabel(hasNotification: Boolean, label: @Composable (Modifier) -> Unit) {
    label(Modifier.weight(1f, fill = false).heightIn(min = APP_ICON_DP).wrapContentHeight(Alignment.CenterVertically))
    if (hasNotification) NotificationDot(Modifier.padding(start = 8.dp))
    Spacer(modifier = Modifier.weight(0.0001f))
}

/**
 * docs/design AppRow: the notification dot is 8dp kunyit on the icon's top right, ringed 2dp in
 * `ground` so it stays apart from the icon under it. No number.
 */
@Composable
internal fun NotificationDot(modifier: Modifier = Modifier) {
    val colors = ArusTokens.colors
    Box(
        modifier = modifier
            .testTag("notification-dot")
            .size(12.dp)
            .clip(CircleShape)
            .background(colors.ground)
            .padding(2.dp)
            .clip(CircleShape)
            .background(colors.kunyit)
    )
}

@Composable
fun AppListItem(
    app: AppModel,
    getIconBitmap: (AppModel) -> ImageBitmap?,
    onClick: () -> Unit,
    onSwipeRight: () -> Unit,
    onSwipeLeftOrLongPress: () -> Unit,
    modifier: Modifier = Modifier,
    isFavoriteItem: Boolean = false,
    activeEditingContainerKey: String? = null,
    widgetsRevision: Long = 0L,
    onSetActiveEditingContainer: (String?) -> Unit = {},
    onConfigureWidgetClick: (Int, AppWidgetProviderInfo) -> Unit = { _, _ -> },
    onRemoveWidgetClick: (String, Int) -> Unit = { _, _ -> },
    onAddWidgetClick: ((AppModel) -> Unit)? = null,
    appWidgetHost: AppWidgetHost? = null,
    appWidgetManager: AppWidgetManager? = null,
    hasNotification: Boolean = false,
    /** Held in its pressed state, e.g. while its shortcut popup is open (docs/design ShortcutPopup). */
    pressed: Boolean = false,
    /** Desaturates the icon when this app's Work Profile is paused in OS Quiet Mode. */
    isPausedProfile: Boolean = false
) {
    // A plain float state rather than an Animatable: the gesture body runs inside
    // AwaitPointerEventScope, which is @RestrictsSuspension and only permits awaiting pointer events,
    // so an Animatable.snapTo had to be escaped with a coroutine per pointer move (up to 120/s while
    // swiping). Writing a float state is not a suspension point, so the moves are direct writes.
    var offsetX by remember { mutableFloatStateOf(0f) }
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 72.dp.toPx() }
    // drawBehind re-runs on every pointer move, so the corner radius and its density conversion are
    // resolved once instead of per drawBehind frame.
    val swipeHighlightCornerRadius = remember(density) {
        with(density) { CornerRadius(SWIPE_HIGHLIGHT_CORNER_RADIUS_DP.toPx(), SWIPE_HIGHLIGHT_CORNER_RADIUS_DP.toPx()) }
    }

    val currentOnClick = rememberUpdatedState(onClick)
    val currentOnSwipeRight = rememberUpdatedState(onSwipeRight)
    val currentOnSwipeLeftOrLongPress = rememberUpdatedState(onSwipeLeftOrLongPress)

    val iconBitmap = rememberAppIconBitmap(app, getIconBitmap(app))
    val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
    val errorContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)

    val openLabel = stringResource(R.string.row_open)
    val optionsLabel = stringResource(R.string.row_options)
    val shortcutsLabel = stringResource(R.string.section_shortcuts)
    val notificationLabel = stringResource(R.string.row_has_notification)
    val spokenLabel = app.spokenLabel()
    val currentEditingKey by rememberUpdatedState(activeEditingContainerKey)
    val currentOnSetEditing by rememberUpdatedState(onSetActiveEditingContainer)
    // A tap, Enter or TalkBack's double tap: each first leaves widget editing, as a tap always did.
    val activate = { if (currentEditingKey != null) currentOnSetEditing(null) else currentOnClick.value() }

    Column(
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp)
                // docs/design AppRow "Ditekan": a surface-raised fill with radius-sm, no accent ripple.
                .then(
                    if (pressed) Modifier.background(ArusTokens.colors.surfaceRaised, RoundedCornerShape(ArusTokens.radiusSm))
                    else Modifier
                )
                // docs/design AppRow: keyboard and D-pad focus shows a 2dp arus ring, Enter opens the
                // app, and TalkBack gets the gestures as actions, since the row has no clickable.
                .arusFocusRing()
                .onKeyEvent { event ->
                    val opens = event.type == KeyEventType.KeyUp &&
                        (event.key == Key.Enter || event.key == Key.NumPadEnter || event.key == Key.DirectionCenter)
                    if (opens) activate()
                    opens
                }
                .focusable()
                .semantics(mergeDescendants = true) {
                    onClick(label = openLabel) { activate(); true }
                    onLongClick(label = optionsLabel) { currentOnSwipeLeftOrLongPress.value(); true }
                    customActions = listOf(CustomAccessibilityAction(shortcutsLabel) { currentOnSwipeRight.value(); true })
                    if (hasNotification) stateDescription = notificationLabel
                }
                // PointerInputScope deliberately does not expose CoroutineScope, so the gesture's
                // child jobs are launched from a scope derived from this block's own job. That job is
                // cancelled when the pointerInput node resets or the row recycles out of the
                // LazyColumn, whereas rememberCoroutineScope only dies when the row leaves
                // composition, which let a long press or a settle outlive its gesture.
                .pointerInput(app.id) {
                    val gestureScope = CoroutineScope(currentCoroutineContext())
                    var settleJob: Job? = null
                    try {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            // A new touch supersedes any settle still running on this row. Only after
                            // the DOWN: awaitEachGesture re-enters this block as soon as the previous
                            // gesture ends, so cancelling before it killed every settle before its
                            // first frame and left a swiped row stranded.
                            settleJob?.cancel()
                            settleJob = null
                            val downId = down.id
                            var isDrag = false
                            var isCancelled = false
                            var isUp = false
                            var totalDeltaX = 0f
                            var totalDeltaY = 0f
                            var longPressFired = false
                            var thresholdCrossed = false

                            val longPressJob = gestureScope.launch {
                                delay(viewConfiguration.longPressTimeoutMillis)
                                if (!isDrag && !isCancelled) {
                                    longPressFired = true
                                    currentOnSwipeLeftOrLongPress.value()
                                }
                            }

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val current: PointerInputChange? = event.changes.firstOrNull { it.id == downId }
                                    if (current == null) {
                                        isCancelled = true
                                        break
                                    }

                                    if (current.isConsumed) {
                                        isCancelled = true
                                        break
                                    }

                                    if (current.changedToUp()) {
                                        isUp = true
                                        current.consume()
                                        break
                                    }

                                    val dragAmountX = current.position.x - current.previousPosition.x
                                    val dragAmountY = current.position.y - current.previousPosition.y
                                    totalDeltaX += dragAmountX
                                    totalDeltaY += dragAmountY

                                    if (!isDrag) {
                                        val absX = abs(totalDeltaX)
                                        val absY = abs(totalDeltaY)
                                        val touchSlop = viewConfiguration.touchSlop
                                        val horizontalSlop = touchSlop * 1.75f

                                        if ((absY > touchSlop * 0.75f && absY > absX * 0.8f) || absY > touchSlop) {
                                            isCancelled = true
                                            longPressJob.cancel()
                                            break
                                        } else if (absX > horizontalSlop && absX > absY * 2.0f) {
                                            isDrag = true
                                            longPressJob.cancel()
                                        }
                                    }

                                    if (isDrag) {
                                        current.consume()
                                        val newOffset = (offsetX + dragAmountX).coerceIn(
                                            -swipeThresholdPx * 1.5f,
                                            swipeThresholdPx * 1.5f
                                        )
                                        val nowCrossed = abs(newOffset) > swipeThresholdPx
                                        if (nowCrossed && !thresholdCrossed) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        thresholdCrossed = nowCrossed
                                        offsetX = newOffset
                                    }
                                }
                            } finally {
                                longPressJob.cancel()
                            }

                            val finalOffset = offsetX
                            if (isDrag) {
                                // One launch per gesture, owned by this gesture's job so the settle cannot
                                // outlive it, and started before the callback so the swipe action still
                                // fires without waiting on the animation.
                                settleJob = gestureScope.launch {
                                    animate(
                                        initialValue = finalOffset,
                                        targetValue = 0f,
                                        animationSpec = spring()
                                    ) { value, _ -> offsetX = value }
                                }
                                if (finalOffset > swipeThresholdPx) {
                                    currentOnSwipeRight.value()
                                } else if (finalOffset < -swipeThresholdPx) {
                                    currentOnSwipeLeftOrLongPress.value()
                                }
                            } else if (isUp && !isCancelled && !longPressFired &&
                                abs(totalDeltaX) <= viewConfiguration.touchSlop &&
                                abs(totalDeltaY) <= viewConfiguration.touchSlop
                            ) {
                                activate()
                            }
                        }
                    } finally {
                        // Cancellation lands here when the node is torn down mid-swipe; release the
                        // translation so a reused row does not inherit a stranded offset.
                        settleJob?.cancel()
                        offsetX = 0f
                    }
                }
        ) {
            Row(
                modifier = Modifier
                    .graphicsLayer {
                        translationX = offsetX
                    }
                    .fillMaxWidth()
                    .drawBehind {
                        val currentOffset = offsetX
                        val color = when {
                            currentOffset > 10f -> primaryContainerColor
                            currentOffset < -10f -> errorContainerColor
                            else -> Color.Transparent
                        }
                        if (color != Color.Transparent) {
                            drawRoundRect(
                                color = color,
                                cornerRadius = swipeHighlightCornerRadius
                            )
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val showIcon = LocalShowAppIcons.current
                // App icon, 40dp (docs/design AppRow), with the notification dot on its top right.
                if (showIcon) Box(
                    modifier = Modifier.size(APP_ICON_DP).testTag("app-icon"),
                    contentAlignment = Alignment.Center
                ) {
                    if (iconBitmap != null) {
                        val pausedFilter = remember(isPausedProfile) {
                            if (isPausedProfile) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null
                        }
                        Image(
                            bitmap = iconBitmap,
                            // The row reads the label below; naming the icon too would read it twice.
                            contentDescription = null,
                            colorFilter = pausedFilter,
                            alpha = if (isPausedProfile) 0.55f else 1f,
                            modifier = Modifier.size(APP_ICON_DP)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(APP_ICON_DP)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.2f))
                        )
                    }
                    if (hasNotification) NotificationDot(Modifier.align(Alignment.TopEnd))
                }

                val appLabel: @Composable (Modifier) -> Unit = { labelModifier ->
                    Text(
                        text = app.label,
                        style = shadowedTextStyle(SoftTextShadow),
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = AppLabelFontSize,
                        fontWeight = if (isFavoriteItem) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = labelModifier.semantics { contentDescription = spokenLabel }
                    )
                }
                if (showIcon) {
                    Spacer(modifier = Modifier.width(16.dp))
                    appLabel(Modifier.weight(1f))
                } else {
                    IconlessLabel(hasNotification, appLabel)
                }

                // Attached Pop-up Widget Indicator
                if (app.popupWidgetId != null && app.popupWidgetId != -1) {
                    Icon(
                        imageVector = Icons.Default.Widgets,
                        contentDescription = stringResource(R.string.row_list_widget),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        modifier = Modifier
                            .size(16.dp)
                            .padding(end = 4.dp)
                    )
                }

                // Favorite Indicator Star
                if (app.isFavorite && !isFavoriteItem) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = stringResource(R.string.row_favorite),
                        tint = ArusTokens.colors.kunyit.copy(alpha = 0.85f),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

