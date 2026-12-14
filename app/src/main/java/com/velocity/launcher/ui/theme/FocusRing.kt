package com.velocity.launcher.ui.theme

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp

/**
 * docs/design "Fokus keyboard/D-pad": a 2dp `arus` ring while the focusable or clickable that
 * follows this modifier holds keyboard or D-pad focus. A ripple's focus state alone barely shows
 * over the wallpaper.
 */
fun Modifier.arusFocusRing(): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val ring = ArusTokens.colors.arus
    onFocusChanged { focused = it.isFocused }
        .then(if (focused) Modifier.border(2.dp, ring, RoundedCornerShape(ArusTokens.radiusSm)) else Modifier)
}
