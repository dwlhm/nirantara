package com.velocity.launcher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Values from docs/design/tokens.json (Nirantara Arus). Only what the widget grid uses so far;
 * the rest of the app still runs on the Material scheme in Theme.kt.
 */
data class ArusColors(
    /** The page ground (tokens.json `ground`): rings that separate a mark from what it sits on. */
    val ground: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val ink: Color,
    val inkMuted: Color,
    val outline: Color,
    val kunyit: Color,
    val onKunyit: Color,
    val arus: Color,
    val arusTint: Color,
    val danger: Color,
    val liftShadow: Color
)

private val ArusDark = ArusColors(
    ground = Color(0xFF0B0F10),
    surface = Color(0xFF141A1C),
    surfaceRaised = Color(0xFF1C2427),
    ink = Color(0xFFECF1EF),
    inkMuted = Color(0xFF9AA9AC),
    outline = Color(0xFF62747A),
    kunyit = Color(0xFFF2B14C),
    onKunyit = Color(0xFF1B1204),
    arus = Color(0xFF5CC9BC),
    arusTint = Color(0xFF16332F),
    danger = Color(0xFFFF8A73),
    liftShadow = Color(0x73000000)
)

private val ArusLight = ArusColors(
    ground = Color(0xFFEDF0EE),
    surface = Color(0xFFF7F9F8),
    surfaceRaised = Color(0xFFFFFFFF),
    ink = Color(0xFF101719),
    inkMuted = Color(0xFF4C5A5E),
    outline = Color(0xFF768487),
    kunyit = Color(0xFF94560A),
    onKunyit = Color(0xFFFFFFFF),
    arus = Color(0xFF0E6A64),
    arusTint = Color(0xFFD3EBE7),
    danger = Color(0xFFA9341F),
    liftShadow = Color(0x2E101719)
)

object ArusTokens {
    val space1 = 4.dp
    val space2 = 8.dp
    val space3 = 12.dp
    val space4 = 16.dp
    val space6 = 24.dp
    val space8 = 32.dp
    val space12 = 48.dp

    val radiusXs = 6.dp
    val radiusSm = 12.dp
    val radiusMd = 20.dp
    val radiusLg = 28.dp

    const val OPACITY_DIMMED = 0.55f
    const val OPACITY_DISABLED = 0.38f

    /** Picks the theme from the Material background the launcher is drawing on. */
    val colors: ArusColors
        @Composable
        @ReadOnlyComposable
        get() = if (isDarkBackground(MaterialTheme.colorScheme.background)) ArusDark else ArusLight
}
