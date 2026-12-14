package com.velocity.launcher.ui.theme

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** Whether the system's animator duration scale is 0x: "Remove animations" or the developer setting. */
fun areAnimationsOff(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/**
 * [areAnimationsOff], kept current while composed. docs/design Gerak: with animations off, motion
 * the launcher drives itself (the rail's wave and crest springs) becomes a direct move; Compose
 * animations already follow the scale on their own.
 */
@Composable
fun rememberAnimationsOff(): Boolean {
    val context = LocalContext.current
    var off by remember(context) { mutableStateOf(areAnimationsOff(context)) }
    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                off = areAnimationsOff(context)
            }
        }
        context.contentResolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer
        )
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }
    return off
}
