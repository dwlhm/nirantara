package com.velocity.launcher.ui.compose.components

import com.velocity.launcher.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.velocity.launcher.data.BatteryState
import com.velocity.launcher.ui.theme.ArusFonts
import com.velocity.launcher.ui.theme.ClockTextShadow
import com.velocity.launcher.ui.widget.CellRect
import com.velocity.launcher.ui.theme.SoftTextShadow
import com.velocity.launcher.ui.theme.shadowedTextStyle
import com.velocity.launcher.ui.widget.WidgetViewCache
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Container key the header reports while its own widget grid is in edit mode. */
private const val HEADER_EDITING_CONTAINER_KEY = "header"

private const val MINUTE_MILLIS = 60_000L
private const val MIN_MINUTE_TICK_DELAY_MS = 1_000L

/**
 * Wall-clock time of the current minute, re-read once the minute boundary is reached. The clock and
 * the date badge share this single ticker: two independent tickers both aligned to the wall clock
 * could fire in the same frame, recomposing the header — and the widget grid it hosts — twice for a
 * single minute change.
 */
@Composable
private fun rememberMinuteTick(): Long {
    var currentTime by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            val delayMs = (MINUTE_MILLIS - (System.currentTimeMillis() % MINUTE_MILLIS))
                .coerceAtLeast(MIN_MINUTE_TICK_DELAY_MS)
            delay(delayMs)
            currentTime = System.currentTimeMillis()
        }
    }

    return currentTime
}

/** The header clock: 24-hour or 12-hour as the system is set, without AM/PM (docs/design `clock`). */
internal fun clockText(time: Long, is24Hour: Boolean): String =
    SimpleDateFormat(if (is24Hour) "HH:mm" else "h:mm", Locale.getDefault()).format(Date(time))

/** The header date in the device's language and order, e.g. "Senin, 14 Desember". */
internal fun dateText(time: Long, locale: Locale): String =
    SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(locale, "EEEEMMMMd"), locale).format(Date(time))

/** docs/design HomeHeader: the battery shows only while charging or at 15% or less. */
internal fun showsBattery(battery: BatteryState): Boolean =
    battery.isCharging || battery.isPlugged || battery.level <= 15

@Composable
fun DigitalClock(
    currentTime: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    // Read per minute tick: the 24-hour setting can change while home is open.
    val formattedTime = remember(currentTime) {
        clockText(currentTime, android.text.format.DateFormat.is24HourFormat(context))
    }
    val clockTextStyle = shadowedTextStyle(ClockTextShadow)

    Text(
        text = formattedTime,
        style = clockTextStyle,
        color = MaterialTheme.colorScheme.onBackground,
        // docs/design `clock`: Bricolage Grotesque 72/72, weight 300, -0.02em.
        fontFamily = ArusFonts.display,
        fontSize = 72.sp,
        lineHeight = 72.sp,
        fontWeight = FontWeight.Light,
        letterSpacing = (-0.02).em,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    )
}

@Composable
fun DateBadge(
    currentTime: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val locale = LocalConfiguration.current.locales[0]
    val formattedDate = remember(currentTime, locale) { dateText(currentTime, locale) }
    val dateTextStyle = shadowedTextStyle(SoftTextShadow)

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.CalendarToday,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f),
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = formattedDate,
            style = dateTextStyle,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun BatteryBadge(
    batteryState: BatteryState,
    modifier: Modifier = Modifier
) {
    val batteryTextStyle = shadowedTextStyle(SoftTextShadow)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (batteryState.isCharging || batteryState.isPlugged) {
                Icons.Default.BatteryChargingFull
            } else {
                Icons.Default.BatteryStd
            },
            contentDescription = null,
            tint = if (batteryState.isCharging) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f)
            },
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = stringResource(R.string.battery_level, batteryState.level),
            style = batteryTextStyle,
            color = if (batteryState.isCharging) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f)
            },
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun NirantaraHeader(
    batteryState: BatteryState,
    topWidgetIds: List<Int> = emptyList(),
    topWidgetId: Int = -1,
    activeEditingContainerKey: String? = null,
    widgetsRevision: Long = 0L,
    allowResizeBelowMin: Boolean = false,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    widgetViewCache: WidgetViewCache,
    onClockClick: () -> Unit,
    onCalendarClick: () -> Unit,
    onAddTopWidgetClick: () -> Unit = {},
    onRemoveTopWidgetClick: (widgetId: Int) -> Unit = {},
    onSetActiveEditingContainer: (String?) -> Unit = {},
    onConfigureWidgetClick: (widgetId: Int, providerInfo: AppWidgetProviderInfo) -> Unit = { _, _ -> },
    resolveWidgetCells: (ids: List<Int>, cellDp: Float, gapDp: Float) -> Map<Int, CellRect> = { _, _, _ -> emptyMap() },
    onSaveWidgetCells: (Map<Int, CellRect>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val currentTime = rememberMinuteTick()

    val resolvedWidgetIds = remember(topWidgetIds, topWidgetId) {
        if (topWidgetIds.isNotEmpty()) {
            topWidgetIds
        } else if (topWidgetId != -1) {
            listOf(topWidgetId)
        } else {
            emptyList()
        }
    }

    val isContainerEditing = activeEditingContainerKey == HEADER_EDITING_CONTAINER_KEY

    // The detector is keyed on Unit so toggling edit mode no longer allocates a new one, and the
    // callback is read through updated state so a long press always reaches the latest instance.
    val currentOnSetActiveEditingContainer by rememberUpdatedState(onSetActiveEditingContainer)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectTapGestures(
                    onLongPress = {
                        currentOnSetActiveEditingContainer(HEADER_EDITING_CONTAINER_KEY)
                    }
                )
            }
            .padding(vertical = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        ) {
            // Digital Clock (isolated sub-composable)
            DigitalClock(currentTime = currentTime, onClick = onClockClick)

            Spacer(modifier = Modifier.height(4.dp))

            // Date and Battery Row (isolated sub-composables)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                DateBadge(currentTime = currentTime, onClick = onCalendarClick)

                if (showsBattery(batteryState)) {
                    Spacer(modifier = Modifier.width(16.dp))
                    BatteryBadge(batteryState = batteryState)
                }
            }
        }

        // Top Header Multi-Widget Flow Grid
        if (resolvedWidgetIds.isNotEmpty() || isContainerEditing) {
            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                WidgetFlowGrid(
                    widgetIds = resolvedWidgetIds,
                    isContainerEditing = isContainerEditing,
                    widgetsRevision = widgetsRevision,
                    allowResizeBelowMin = allowResizeBelowMin,
                    onTriggerContainerEdit = { onSetActiveEditingContainer(HEADER_EDITING_CONTAINER_KEY) },
                    resolveCells = resolveWidgetCells,
                    onSaveCells = onSaveWidgetCells,
                    onConfigureWidgetClick = onConfigureWidgetClick,
                    onRemoveWidgetClick = onRemoveTopWidgetClick,
                    appWidgetHost = appWidgetHost,
                    appWidgetManager = appWidgetManager,
                    widgetViewCache = widgetViewCache,
                    showAddWidgetButton = isContainerEditing,
                    onAddWidgetClick = onAddTopWidgetClick,
                    onFinishEditing = { onSetActiveEditingContainer(null) }
                )
            }
        }
    }
}
