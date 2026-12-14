package com.velocity.launcher.ui.compose.components

import com.velocity.launcher.R
import androidx.compose.ui.res.stringResource
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.clickable
import com.velocity.launcher.ui.theme.calculateLuminance
import com.velocity.launcher.ui.theme.rememberAnimationsOff
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velocity.launcher.data.ScrollbarPosition
import com.velocity.launcher.data.ScrollbarVerticalAlignment
import com.velocity.launcher.ui.theme.AppLabelFontSize
import com.velocity.launcher.ui.theme.ArusFonts
import com.velocity.launcher.ui.theme.ArusTokens
import kotlin.math.max
import kotlin.math.min
import kotlin.math.abs
import kotlin.math.exp
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.first

private const val RAIL_FAVORITES_LETTER = "★"
/**
 * The rail entry for the list's last section, "Nirantara" (search and settings rows): drawn as a
 * small dot at the rail's end, the bottom counterpart of the favourites star; the bubble shows a
 * gear while it is selected. Selecting it scrolls there, like a letter.
 */
const val RAIL_NIRANTARA_ENTRY = "⚙"
private val RAIL_NIRANTARA_DOT_RADIUS = 3.dp

val DEFAULT_ANCHOR_LETTERS: Set<String> = setOf(
    RAIL_FAVORITES_LETTER, "A", "E", "I", "M", "Q", "U", "Z", "#", RAIL_NIRANTARA_ENTRY
)

/**
 * Search sits below the rail as a quiet button of its own: a 48dp target (docs/design) drawn as a
 * small muted icon on the letters' axis, so it reads as the rail's last mark rather than a second
 * control. Settings is not on the rail; it opens from the list's end and from search.
 */
private val RAIL_ACTION_SIZE = 48.dp
private val RAIL_ACTIONS_HEIGHT = RAIL_ACTION_SIZE
private val RAIL_ACTION_ICON = 16.dp

/** Where the rail draws its letters: this far in from the screen edge (see defaultCenterX). */
private val RAIL_LETTER_AXIS = 18.dp

/** What TalkBack reads for a rail entry: the marks by name, letters as themselves. */
@Composable
private fun railEntryDescriptions(): (String) -> String {
    val favorites = stringResource(R.string.rail_favorites)
    val nirantara = stringResource(R.string.rail_nirantara)
    val symbols = stringResource(R.string.rail_symbols)
    return { letter ->
        when (letter) {
            RAIL_FAVORITES_LETTER -> favorites
            RAIL_NIRANTARA_ENTRY -> nirantara
            "#" -> symbols
            else -> letter
        }
    }
}

/**
 * Shown when the host list reports no letters at all. Hoisted so an empty alphabet does not rebuild
 * the list on every recomposition.
 */
private val FALLBACK_RAIL_ALPHABET: List<String> = listOf(RAIL_FAVORITES_LETTER)

// Rail entries drawn as Material icons rather than characters (docs/design: no emoji in the UI).
private const val GLYPH_NONE = 0
private const val GLYPH_NIRANTARA = 2
private const val GLYPH_FAVORITES = 3

/**
 * Constant tint for the shadow pass of the search glyph. [ColorFilter] is a plain class, so building
 * one inside the draw lambda allocated a wrapper plus a native filter on every redraw.
 */
private val SEARCH_ICON_SHADOW_FILTER = ColorFilter.tint(Color.Black)

/**
 * Wave shape: the whole rail bends around the finger with the Gaussian falloff exp(-u^2 / 2), where
 * u is the distance to the finger in units of [WAVE_SIGMA_ITEMS] item heights. No letter stays
 * pinned to the edge, the far ones just curve back towards it. Letters only move horizontally, so
 * they keep their cells and their order. Sigma is fitted (rms 2.4px) to a reference rail where the
 * column curves as one long arc rather than a local bump.
 */
const val WAVE_SIGMA_ITEMS = 7.6f

/**
 * Depth of the wave: a letter is drawn 1 + (WAVE_CREST_SCALE - 1) * waveFactor times its size, so
 * the crest reads as nearer the eye and letters shrink back with the same Gaussian along the arc.
 */
const val WAVE_CREST_SCALE = 1.25f

/** The active letter only changes once another drawn letter is this much (in item heights) nearer. */
const val SELECTION_HYSTERESIS_FACTOR = 0.15f
val MIN_WAVE_DISPLACEMENT_DP: Dp = 64.dp
const val MAX_WAVE_DISPLACEMENT_SCREEN_FRACTION = 0.5f
val DEFAULT_WAVE_DISPLACEMENT_DP: Dp = 72.dp
val FINGER_CLEARANCE_DP: Dp = 44.dp
val FLOATING_BUBBLE_SIZE_DP: Dp = 56.dp
val FLOATING_BUBBLE_GAP_DP: Dp = 12.dp
val FLOATING_BUBBLE_ICON_SIZE_DP: Dp = 24.dp

const val DRAG_SPRING_ANGULAR_FREQUENCY = 75f
const val DISPLACEMENT_SPRING_ANGULAR_FREQUENCY = 50f

/**
 * Rest thresholds for the drag springs. Below these the rail is sub-pixel displaced and moving
 * slower than 4px per second, which is below what a 44dp rail can render, so the frame loop parks
 * instead of writing two [Animatable]s per frame for a finger that has stopped moving.
 */
const val SPRING_REST_POSITION_EPSILON = 0.25f
const val SPRING_REST_VELOCITY_EPSILON = 4f

val SCROLLBAR_TOUCH_WIDTH_DP: Dp = 56.dp

/**
 * Contiguous primitive memory buffers (Data-Oriented Design)
 * to avoid allocations during 60/120 FPS draw iterations.
 */
class WaveRenderBuffer(val capacity: Int) {
    val centroids: FloatArray = FloatArray(capacity)
    val displacements: FloatArray = FloatArray(capacity)
    val alphas: FloatArray = FloatArray(capacity)
    val scales: FloatArray = FloatArray(capacity)
    val isDot: BooleanArray = BooleanArray(capacity)
    val isActive: BooleanArray = BooleanArray(capacity)
}

class CriticalDampedSpringState(
    var position: Float = 0f,
    var velocity: Float = 0f
) {
    /**
     * True once the spring is within [SPRING_REST_POSITION_EPSILON] of [target] and its velocity is
     * within [SPRING_REST_VELOCITY_EPSILON], i.e. stepping it again cannot move the rail by a
     * visible amount. Query only: stepping is never short-circuited by this.
     */
    fun isAtRest(
        target: Float,
        positionEpsilon: Float = SPRING_REST_POSITION_EPSILON,
        velocityEpsilon: Float = SPRING_REST_VELOCITY_EPSILON
    ): Boolean = abs(position - target) <= positionEpsilon && abs(velocity) <= velocityEpsilon
}

/**
 * Rail sizes that follow the user's font size without letters ever running into each other: an
 * entry grows with the font while the rail has room, and a letter never outgrows its entry.
 */
internal object RailMetrics {
    private const val MIN_ITEM_DP = 22f

    /** The height an entry wants for a letter of [fontDp]: 22dp, or more for a larger font. */
    fun preferredItemDp(fontDp: Float): Float = max(MIN_ITEM_DP, fontDp * 1.15f)

    /** The letter size that fits an entry of [itemDp]. Icons are drawn 1.15x the letter, so 0.85 keeps them inside too. */
    fun fittedFontDp(fontDp: Float, itemDp: Float): Float = min(fontDp, itemDp * 0.85f)
}

/**
 * Layout and text measurement cache (OOP) to pre-measure glyphs and anchor flags.
 */
class WaveAlphabetLayoutCache(
    val alphabet: List<String>,
    val baseFontSize: TextUnit = AppLabelFontSize,
    textMeasurer: TextMeasurer,
    anchorLetters: Set<String> = DEFAULT_ANCHOR_LETTERS,
    /** Light letters get a dark shadow to lift them off the wallpaper; dark letters stay clean. */
    val shadowed: Boolean = true
) {
    companion object {
        val NORMAL_FONT_WEIGHT = FontWeight.Medium
        val ANCHOR_FONT_WEIGHT = FontWeight.Medium
    }

    val size: Int = alphabet.size
    val isAnchor: BooleanArray = BooleanArray(size) { index ->
        val letter = alphabet[index]
        letter in anchorLetters || index == 0 || index == alphabet.lastIndex
    }

    /**
     * Rail entries drawn as an icon instead of text. Precomputed so the per-glyph draw loop reads a
     * flag instead of comparing every letter against a multi-byte glyph on each redraw.
     */
    val iconGlyph: IntArray = IntArray(size) { index ->
        when (alphabet[index]) {
            RAIL_FAVORITES_LETTER -> GLYPH_FAVORITES
            RAIL_NIRANTARA_ENTRY -> GLYPH_NIRANTARA
            else -> GLYPH_NONE
        }
    }

    /**
     * One shared style for every letter. [NORMAL_FONT_WEIGHT] and [ANCHOR_FONT_WEIGHT] are the same
     * weight, so the previous normal, anchor and "bold" styles were byte-identical and the second
     * ("bold") layout array re-measured every letter to produce a copy of the first one.
     */
    val letterStyle: TextStyle = TextStyle(
        fontFamily = ArusFonts.display,
        fontSize = baseFontSize,
        fontWeight = NORMAL_FONT_WEIGHT,
        textAlign = TextAlign.Center,
        shadow = if (shadowed) {
            Shadow(color = Color.Black.copy(alpha = 0.65f), offset = Offset(0f, 2f), blurRadius = 4f)
        } else {
            null
        }
    )

    private val letterLayouts: Array<TextLayoutResult> = Array(size) { i ->
        textMeasurer.measure(alphabet[i], style = letterStyle)
    }

    val dotLayout: TextLayoutResult = textMeasurer.measure("•", style = letterStyle)

    fun getLayoutResult(index: Int): TextLayoutResult = letterLayouts[index]
}

/**
 * Encapsulated Multi-Sensory Haptic Feedback Manager with dedicated vibration profiles.
 */
class HapticFeedbackManager(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        @Suppress("DEPRECATION")
        vm?.defaultVibrator ?: (context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private val tickEffect: VibrationEffect? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        VibrationEffect.createOneShot(10, (255 * 0.20f).toInt().coerceIn(1, 255))
    } else null

    fun performHaptic(enabled: Boolean = true, effect: VibrationEffect?, fallbackDurationMs: Long = 10) {
        if (!enabled || vibrator == null || !vibrator.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && effect != null) {
                vibrator.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(fallbackDurationMs)
            }
        } catch (_: Exception) {}
    }

    fun performScrollTick(enabled: Boolean = true) = performHaptic(enabled, tickEffect, 10)
}

/**
 * Wave physics engine (OOP & Functional Programming) encapsulating pure mathematical
 * wave equations, displacement, scale, alpha, and geometry calculations.
 */
object WavePhysicsEngine {
    fun stepCriticallyDampedSpring(
        state: CriticalDampedSpringState,
        target: Float,
        dtSeconds: Float,
        angularFrequency: Float = 24f
    ) {
        if (dtSeconds <= 0f || angularFrequency <= 0f) return
        val dt = dtSeconds.coerceAtMost(0.05f)
        val displacement = state.position - target
        val correction = state.velocity + angularFrequency * displacement
        val decay = exp(-angularFrequency * dt)
        state.position = target + (displacement + correction * dt) * decay
        state.velocity = (state.velocity - angularFrequency * correction * dt) * decay
    }

    /** Gaussian falloff exp(-u^2 / 2) with u = distance / sigma: 1 at the finger, never 0 on the rail. */
    fun calculateFalloff(distance: Float, sigma: Float): Float {
        if (sigma <= 0f) return 0f
        val u = distance / sigma
        return exp(-0.5f * u * u)
    }

    fun calculateWaveFactor(distance: Float, sigma: Float, waveProgress: Float): Float {
        return calculateFalloff(distance, sigma) * waveProgress
    }

    /**
     * The letter whose cell holds the finger; letters never move vertically, so it is also the one
     * drawn nearest. [previousIndex] (or -1) stays selected until the finger has travelled
     * [hysteresisPx] past the boundary between the two cells, so a finger resting on a boundary
     * does not flicker.
     */
    fun resolveActiveIndex(
        touchY: Float,
        previousIndex: Int,
        itemCount: Int,
        itemHeight: Float,
        hysteresisPx: Float
    ): Int {
        if (itemCount <= 0 || itemHeight <= 0f) return 0
        val best = (touchY / itemHeight).toInt().coerceIn(0, itemCount - 1)
        if (previousIndex in 0 until itemCount && previousIndex != best) {
            val boundary = (previousIndex + best + 1) * itemHeight / 2f
            val travelledPast = if (best > previousIndex) touchY - boundary else boundary - touchY
            if (travelledPast < hysteresisPx) return previousIndex
        }
        return best
    }

    fun calculateDisplacement(waveFactor: Float, maxDisplacementPx: Float, isRightSide: Boolean): Float {
        val sign = if (isRightSide) -1f else 1f
        return sign * maxDisplacementPx * waveFactor
    }

    fun calculateDistanceFromEdge(
        touchX: Float,
        railWidthPx: Float,
        isRightSide: Boolean
    ): Float {
        return if (isRightSide) {
            railWidthPx - touchX
        } else {
            touchX
        }
    }

    fun calculateDynamicDisplacement(
        distanceFromEdgePx: Float,
        minDisplacementPx: Float,
        maxDisplacementPx: Float,
        fingerClearancePx: Float = 0f
    ): Float {
        return (distanceFromEdgePx + fingerClearancePx).coerceIn(minDisplacementPx, maxDisplacementPx)
    }

    fun calculateBubbleX(
        railLeftX: Float,
        defaultCenterX: Float,
        displacementPx: Float,
        bubbleSizePx: Float,
        bubbleGapPx: Float,
        isRightSide: Boolean,
        totalViewportWidthPx: Float = 0f
    ): Float {
        val crestX = railLeftX + defaultCenterX + displacementPx
        val rawBubbleX = if (isRightSide) {
            crestX - bubbleSizePx - bubbleGapPx
        } else {
            crestX + bubbleGapPx
        }
        return if (totalViewportWidthPx > 0f) {
            rawBubbleX.coerceIn(0f, (totalViewportWidthPx - bubbleSizePx).coerceAtLeast(0f))
        } else {
            rawBubbleX
        }
    }

    fun calculateAlpha(waveFactor: Float, waveProgress: Float, isActive: Boolean, isDot: Boolean): Float {
        if (isActive) return 1.0f
        val rawAlpha = if (waveProgress > 0.01f) (0.55f + 0.45f * waveFactor) else 0.90f
        return if (isDot) rawAlpha * 0.75f else rawAlpha
    }

    /** Depth scale of a letter: 1 at rest, [WAVE_CREST_SCALE] on the crest, following the falloff between. */
    fun calculateScale(waveFactor: Float): Float {
        return 1f + (WAVE_CREST_SCALE - 1f) * waveFactor.coerceIn(0f, 1f)
    }

    fun calculateIndexFromTouchY(touchY: Float, totalHeight: Float, itemCount: Int): Int {
        if (itemCount <= 0 || totalHeight <= 0f) return 0
        val itemHeight = totalHeight / itemCount
        val index = (touchY / itemHeight).toInt()
        return index.coerceIn(0, itemCount - 1)
    }

    fun calculateCentroidY(index: Int, itemHeight: Float): Float {
        return (index + 0.5f) * itemHeight
    }

    fun calculateBubbleY(touchY: Float, bubbleHeight: Float, totalHeight: Float): Float {
        return (touchY - bubbleHeight / 2f).coerceIn(0f, (totalHeight - bubbleHeight).coerceAtLeast(0f))
    }

    fun calculateTargetTouchY(
        isDragging: Boolean,
        touchY: Float,
        currentScrollIndex: Int,
        itemHeightPx: Float
    ): Float {
        return if (isDragging) {
            touchY
        } else if (currentScrollIndex >= 0) {
            (currentScrollIndex + 0.5f) * itemHeightPx
        } else {
            touchY
        }
    }

    fun calculateDisplayedActiveIndex(
        isDragging: Boolean,
        waveProgress: Float,
        activeIndex: Int,
        currentScrollIndex: Int
    ): Int {
        return if (isDragging) {
            activeIndex
        } else {
            currentScrollIndex
        }
    }

    fun resolveSectionIndex(indices: IntArray, scrollItemIndex: Int): Int {
        if (indices.isEmpty()) return -1
        val searchResult = indices.binarySearch(scrollItemIndex)
        return if (searchResult >= 0) {
            searchResult
        } else {
            val insertionPoint = -searchResult - 1
            if (insertionPoint > 0) insertionPoint - 1 else 0
        }
    }

    fun resolveLetterForScrollIndex(
        indices: IntArray,
        letters: Array<String>,
        firstVisibleItemIndex: Int,
        fallback: String? = null
    ): String? {
        if (indices.isEmpty() || letters.isEmpty()) return fallback
        val matchIndex = resolveSectionIndex(indices, firstVisibleItemIndex)
        return if (matchIndex in letters.indices) letters[matchIndex] else fallback
    }

    fun resolveFocalLetter(
        indices: IntArray,
        letters: Array<String>,
        visibleItemOffsets: List<Pair<Int, Int>>,
        focalOffsetPx: Int,
        fallback: String? = null
    ): String? {
        if (indices.isEmpty() || letters.isEmpty() || visibleItemOffsets.isEmpty()) return fallback
        val focalItem = visibleItemOffsets.firstOrNull { it.second >= focalOffsetPx - 8 }
            ?: visibleItemOffsets.lastOrNull { it.second <= focalOffsetPx }
            ?: visibleItemOffsets.first()
        val matchIndex = resolveSectionIndex(indices, focalItem.first)
        return if (matchIndex in letters.indices) letters[matchIndex] else fallback
    }

    fun resolveVisibleLetters(
        indices: IntArray,
        letters: Array<String>,
        firstVisibleItemIndex: Int,
        lastVisibleItemIndex: Int,
        fallback: Set<String> = emptySet()
    ): Set<String> {
        if (indices.isEmpty() || letters.isEmpty()) return fallback
        val startIndex = resolveSectionIndex(indices, firstVisibleItemIndex)
        val endIndex = resolveSectionIndex(indices, lastVisibleItemIndex)
        if (startIndex == -1 || endIndex == -1) return fallback

        val from = startIndex.coerceIn(0, letters.lastIndex)
        val to = endIndex.coerceIn(from, letters.lastIndex)

        val result = LinkedHashSet<String>(to - from + 1)
        for (i in from..to) {
            result.add(letters[i])
        }
        return if (result.isEmpty()) fallback else result
    }

    fun computeTransforms(
        buffer: WaveRenderBuffer,
        itemCount: Int,
        itemHeightPx: Float,
        animatedTouchY: Float,
        waveProgress: Float,
        sigmaPx: Float,
        maxDisplacementPx: Float,
        isRightSide: Boolean,
        isCompact: Boolean,
        isAnchor: BooleanArray,
        activeIndex: Int = -1,
        activeIndices: Set<Int>? = null,
        isItemActive: ((Int) -> Boolean)? = null,
        alphabet: List<String>? = null,
        currentLetters: Set<String>? = null
    ) {
        val count = itemCount.coerceAtMost(buffer.capacity)
        for (i in 0 until count) {
            val baseY = (i + 0.5f) * itemHeightPx
            val waveFactor = calculateWaveFactor(abs(baseY - animatedTouchY), sigmaPx, waveProgress)
            buffer.centroids[i] = baseY

            val isActive = when {
                activeIndex >= 0 -> (i == activeIndex)
                activeIndices != null -> activeIndices.contains(i)
                isItemActive != null -> isItemActive(i)
                alphabet != null && currentLetters != null && i < alphabet.size -> alphabet[i] in currentLetters
                else -> false
            }
            buffer.isActive[i] = isActive

            val isDot = isCompact && !isAnchor[i] && !isActive && waveFactor < 0.25f
            buffer.isDot[i] = isDot

            buffer.alphas[i] = calculateAlpha(waveFactor, waveProgress, isActive, isDot)
            buffer.scales[i] = calculateScale(waveFactor)
            buffer.displacements[i] = calculateDisplacement(waveFactor, maxDisplacementPx, isRightSide)
        }
    }
}

@Composable
fun WaveAlphabetScrollbar(
    position: ScrollbarPosition,
    alphabet: List<String>,
    currentLetters: () -> Set<String>,
    focusedLetter: () -> String? = { null },
    verticalAlignment: ScrollbarVerticalAlignment = ScrollbarVerticalAlignment.BOTTOM,
    hapticEnabled: Boolean,
    touchEnabled: Boolean = true,
    onDraggingChange: (Boolean) -> Unit = {},
    onLetterSelected: (String) -> Unit,
    onFingerWindowY: (Float) -> Unit = {},
    onSearch: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val effectiveAlphabet = if (alphabet.isNotEmpty()) alphabet else FALLBACK_RAIL_ALPHABET

    val context = LocalContext.current
    val hapticManager = remember(context) { HapticFeedbackManager(context) }

    val isRight = position == ScrollbarPosition.RIGHT || position == ScrollbarPosition.BOTH
    val isLeft = position == ScrollbarPosition.LEFT || position == ScrollbarPosition.BOTH

    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
    ) {
        val maxScrollbarHeight = when {
            maxHeight >= 600.dp -> (maxHeight * 0.72f).coerceIn(360.dp, 500.dp)
            maxHeight >= 400.dp -> maxHeight * 0.88f
            else -> maxHeight * 0.96f
        }.minus(RAIL_ACTIONS_HEIGHT).coerceAtLeast(100.dp)
        val labelFontDp = with(LocalDensity.current) { AppLabelFontSize.toDp().value }
        val targetScrollbarHeight = (RailMetrics.preferredItemDp(labelFontDp).dp * effectiveAlphabet.size)
            .coerceIn(100.dp, maxScrollbarHeight)

        // The rails used to nest a second BoxWithConstraints to read the viewport back. Both fill
        // the same parent, so the outer constraints already carry it and the rail no longer runs
        // inside a nested subcomposition.
        val totalViewportWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
        val totalViewportHeightPx = with(LocalDensity.current) { maxHeight.toPx() }

        if (isLeft) {
            SingleSideWaveScrollbar(
                alphabet = effectiveAlphabet,
                currentLetters = currentLetters,
                focusedLetter = focusedLetter,
                targetScrollbarHeight = targetScrollbarHeight,
                totalViewportWidthPx = totalViewportWidthPx,
                totalViewportHeightPx = totalViewportHeightPx,
                isRightSide = false,
                verticalAlignment = verticalAlignment,
                hapticEnabled = hapticEnabled,
                touchEnabled = touchEnabled,
                hapticManager = hapticManager,
                onDraggingChange = onDraggingChange,
                onLetterSelected = onLetterSelected,
                onFingerWindowY = onFingerWindowY,
                onSearch = onSearch,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (isRight) {
            SingleSideWaveScrollbar(
                alphabet = effectiveAlphabet,
                currentLetters = currentLetters,
                focusedLetter = focusedLetter,
                targetScrollbarHeight = targetScrollbarHeight,
                totalViewportWidthPx = totalViewportWidthPx,
                totalViewportHeightPx = totalViewportHeightPx,
                isRightSide = true,
                verticalAlignment = verticalAlignment,
                hapticEnabled = hapticEnabled,
                touchEnabled = touchEnabled,
                hapticManager = hapticManager,
                onDraggingChange = onDraggingChange,
                onLetterSelected = onLetterSelected,
                onFingerWindowY = onFingerWindowY,
                onSearch = onSearch,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun WaveAlphabetScrollbar(
    position: ScrollbarPosition,
    alphabet: List<String>,
    currentLetters: Set<String> = emptySet(),
    focusedLetter: String? = null,
    verticalAlignment: ScrollbarVerticalAlignment = ScrollbarVerticalAlignment.BOTTOM,
    hapticEnabled: Boolean,
    touchEnabled: Boolean = true,
    onDraggingChange: (Boolean) -> Unit = {},
    onLetterSelected: (String) -> Unit,
    onFingerWindowY: (Float) -> Unit = {},
    onSearch: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    WaveAlphabetScrollbar(
        position = position,
        alphabet = alphabet,
        currentLetters = { currentLetters },
        focusedLetter = { focusedLetter },
        verticalAlignment = verticalAlignment,
        hapticEnabled = hapticEnabled,
        touchEnabled = touchEnabled,
        onDraggingChange = onDraggingChange,
        onLetterSelected = onLetterSelected,
        onFingerWindowY = onFingerWindowY,
        onSearch = onSearch,
        modifier = modifier
    )
}

@Composable
private fun SingleSideWaveScrollbar(
    alphabet: List<String>,
    currentLetters: () -> Set<String>,
    focusedLetter: () -> String? = { null },
    targetScrollbarHeight: Dp,
    totalViewportWidthPx: Float,
    totalViewportHeightPx: Float,
    isRightSide: Boolean,
    verticalAlignment: ScrollbarVerticalAlignment,
    hapticEnabled: Boolean,
    touchEnabled: Boolean = true,
    hapticManager: HapticFeedbackManager,
    onDraggingChange: (Boolean) -> Unit = {},
    onLetterSelected: (String) -> Unit,
    onFingerWindowY: (Float) -> Unit = {},
    onSearch: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var isDragging by remember { mutableStateOf(false) }

    var touchY by remember { mutableFloatStateOf(0f) }
    var activeIndex by remember { mutableIntStateOf(-1) }
    val density = LocalDensity.current

    val currentOnLetterSelected by rememberUpdatedState(onLetterSelected)
    val currentOnFingerWindowY by rememberUpdatedState(onFingerWindowY)
    // Window y of the touch strip's top, so the finger can be reported in window coordinates.
    val touchStripWindowTop = remember { floatArrayOf(0f) }
    val currentOnDraggingChange by rememberUpdatedState(onDraggingChange)
    val currentHapticEnabled by rememberUpdatedState(hapticEnabled)

    // Two independent derivations instead of one that read both. The fallback index walks the whole
    // alphabet through the visible-letter set, and that set is rebuilt on every scroll frame, so the
    // scan is only reached when no focused letter resolves and stays unobserved otherwise.
    val focusedLetterIndex = remember(alphabet) {
        derivedStateOf { focusedLetter()?.let { alphabet.indexOf(it) } ?: -1 }
    }
    val firstCurrentLetterIndex = remember(alphabet) {
        derivedStateOf { alphabet.indexOfFirst { it in currentLetters() } }
    }
    val focusedIndex = if (focusedLetterIndex.value >= 0) {
        focusedLetterIndex.value
    } else {
        firstCurrentLetterIndex.value
    }

    val activeLetter = if (isDragging && activeIndex in alphabet.indices) alphabet[activeIndex] else null
    var lastActiveLetter by remember { mutableStateOf("") }
    val letterToShow = activeLetter ?: lastActiveLetter

    Box(
        modifier = modifier.fillMaxSize()
    ) {
        val targetScrollbarHeightPx = with(density) { targetScrollbarHeight.toPx() }
        val railWidthDp = 44.dp
        val railWidthPxInitial = with(density) { railWidthDp.toPx() }
        val itemHeightDp = if (alphabet.isNotEmpty()) targetScrollbarHeight / alphabet.size else 0.dp
        val itemHeightPx = with(density) { itemHeightDp.toPx() }
        // The label size scaled by the user's font size, shrunk only where it would outgrow its entry.
        val baseFontSize = with(density) {
            RailMetrics.fittedFontDp(AppLabelFontSize.toDp().value, itemHeightDp.value).dp.toSp()
        }
        val isCompact = itemHeightDp < 13.dp

        val railAlignment = when (verticalAlignment) {
            ScrollbarVerticalAlignment.BOTTOM -> if (isRightSide) Alignment.BottomEnd else Alignment.BottomStart
            ScrollbarVerticalAlignment.CENTER -> if (isRightSide) Alignment.CenterEnd else Alignment.CenterStart
            ScrollbarVerticalAlignment.TOP -> if (isRightSide) Alignment.TopEnd else Alignment.TopStart
        }
        val railPadding = when (verticalAlignment) {
            ScrollbarVerticalAlignment.BOTTOM -> Modifier.padding(bottom = 24.dp + RAIL_ACTIONS_HEIGHT)
            ScrollbarVerticalAlignment.TOP -> Modifier.padding(top = 16.dp)
            ScrollbarVerticalAlignment.CENTER -> Modifier.padding(bottom = RAIL_ACTIONS_HEIGHT)
        }

        val initialRailTopY = when (verticalAlignment) {
            ScrollbarVerticalAlignment.BOTTOM -> totalViewportHeightPx - targetScrollbarHeightPx - with(density) { (24.dp + RAIL_ACTIONS_HEIGHT).toPx() }
            ScrollbarVerticalAlignment.TOP -> with(density) { 16.dp.toPx() }
            ScrollbarVerticalAlignment.CENTER -> (totalViewportHeightPx - targetScrollbarHeightPx - with(density) { RAIL_ACTIONS_HEIGHT.toPx() }) / 2f
        }
        val initialRailLeftX = if (isRightSide) totalViewportWidthPx - railWidthPxInitial else 0f

        var railTopY by remember { mutableFloatStateOf(initialRailTopY) }
        var railLeftX by remember { mutableFloatStateOf(initialRailLeftX) }
        var railHeightPx by remember { mutableFloatStateOf(targetScrollbarHeightPx) }
        var railWidthPx by remember { mutableFloatStateOf(railWidthPxInitial) }

        val minDisplacementPx = with(density) { MIN_WAVE_DISPLACEMENT_DP.toPx() }
        val maxAllowedDisplacementPx = totalViewportWidthPx * MAX_WAVE_DISPLACEMENT_SCREEN_FRACTION
        val defaultDisplacementPx = with(density) { DEFAULT_WAVE_DISPLACEMENT_DP.toPx() }
            .coerceIn(minDisplacementPx, maxAllowedDisplacementPx)
        val fingerClearancePx = with(density) { FINGER_CLEARANCE_DP.toPx() }

        var targetDisplacementPx by remember { mutableFloatStateOf(defaultDisplacementPx) }
        val animatedDisplacementPx = remember { Animatable(defaultDisplacementPx) }
        val animatedTouchY = remember { Animatable(0f) }
        // docs/design Gerak: with system animations off the rail does not bend sideways, and the
        // crest jumps to the finger instead of springing after it.
        val animationsOff = rememberAnimationsOff()
        val currentAnimationsOff by rememberUpdatedState(animationsOff)
        val waveReachPx: () -> Float = { if (animationsOff) 0f else animatedDisplacementPx.value }

        // The loop steps both springs only while they are outside their rest basin. It parks as soon as
        // both settle and is woken by the pointer handler moving either target, so holding the rail
        // still no longer writes two Animatables and invalidates the canvas, the bubble layer and
        // three animateFloatAsState targets on every frame.
        LaunchedEffect(isDragging) {
            // Reported from the effect rather than at the assignment sites: the drag flag is flipped
            // from several branches of the pointer handler, and a launcher's idle gate needs to know
            // the gesture is over, not when the release handler happens to run.
            currentOnDraggingChange(isDragging)
            if (!isDragging) {
                animatedDisplacementPx.animateTo(
                    targetValue = defaultDisplacementPx,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
                return@LaunchedEffect
            }

            animatedTouchY.snapTo(touchY)
            animatedDisplacementPx.snapTo(targetDisplacementPx)
            val springStateY = CriticalDampedSpringState(
                position = touchY,
                velocity = 0f
            )
            val springStateDisp = CriticalDampedSpringState(
                position = targetDisplacementPx,
                velocity = 0f
            )
            while (isActive) {
                // Park until a target leaves the springs' rest basin. Only the wake-up goes through
                // snapshotFlow: the frame loop below reads the targets itself, because a value
                // captured per emission stays stale until the springs settle on it.
                snapshotFlow { touchY to targetDisplacementPx }
                    .first { (targetTouchY, targetDisplacement) ->
                        !(springStateY.isAtRest(targetTouchY) && springStateDisp.isAtRest(targetDisplacement))
                    }
                // Restart the frame clock: resuming from a long park must not be charged the
                // elapsed wall time.
                var previousFrameNanos = 0L
                while (isActive) {
                    val frameNanos = withFrameNanos { it }
                    if (previousFrameNanos != 0L) {
                        val dtSeconds = (frameNanos - previousFrameNanos) / 1_000_000_000f
                        val targetTouchY = touchY
                        val targetDisplacement = targetDisplacementPx
                        if (currentAnimationsOff) {
                            springStateY.position = targetTouchY
                            springStateY.velocity = 0f
                            springStateDisp.position = targetDisplacement
                            springStateDisp.velocity = 0f
                        }
                        WavePhysicsEngine.stepCriticallyDampedSpring(
                            state = springStateY,
                            target = targetTouchY,
                            dtSeconds = dtSeconds,
                            angularFrequency = DRAG_SPRING_ANGULAR_FREQUENCY
                        )
                        WavePhysicsEngine.stepCriticallyDampedSpring(
                            state = springStateDisp,
                            target = targetDisplacement,
                            dtSeconds = dtSeconds,
                            angularFrequency = DISPLACEMENT_SPRING_ANGULAR_FREQUENCY
                        )
                        animatedTouchY.snapTo(springStateY.position)
                        animatedDisplacementPx.snapTo(springStateDisp.position)
                        if (springStateY.isAtRest(targetTouchY) && springStateDisp.isAtRest(targetDisplacement)) break
                    }
                    previousFrameNanos = frameNanos
                }
            }
        }

        LaunchedEffect(focusedIndex, isDragging, itemHeightPx) {
            val targetIdx = focusedIndex
            if (!isDragging && targetIdx >= 0 && itemHeightPx > 0f) {
                animatedTouchY.snapTo((targetIdx + 0.5f) * itemHeightPx)
            }
        }

        val waveProgress by animateFloatAsState(
            targetValue = if (isDragging) 1f else 0f,
            animationSpec = spring(
                dampingRatio = 0.85f,
                stiffness = Spring.StiffnessMedium
            ),
            label = "waveProgress"
        )

        // One cache entry per rail glyph plus the compact dot: the default internal cache holds far fewer
        // slots than the back-to-back burst this cache measures, so it thrashed and reused nothing.
        val textMeasurer = rememberTextMeasurer(cacheSize = alphabet.size + 1)
        // docs/design: only light text over the wallpaper gets a shadow; a dark halo muddies dark
        // letters (the same rule as shadowedTextStyle).
        val lightGlyphs = calculateLuminance(ArusTokens.colors.ink) >= 0.5f
        val layoutCache = remember(alphabet, baseFontSize, textMeasurer, lightGlyphs) {
            WaveAlphabetLayoutCache(
                alphabet = alphabet,
                baseFontSize = baseFontSize,
                textMeasurer = textMeasurer,
                anchorLetters = DEFAULT_ANCHOR_LETTERS,
                shadowed = lightGlyphs
            )
        }

        val renderBuffer = remember(alphabet.size) {
            WaveRenderBuffer(alphabet.size)
        }

        // docs/design: the active letter is the one kunyit mark on screen; the rest is ink.
        val arus = ArusTokens.colors
        val primaryColor = arus.kunyit
        val defaultTextColor = arus.ink.copy(alpha = 0.95f)
        val favoritesPainter = rememberVectorPainter(Icons.Default.Star)
        val activeGlyphFilter = remember(primaryColor) { ColorFilter.tint(primaryColor) }
        val inactiveGlyphFilter = remember(defaultTextColor) { ColorFilter.tint(defaultTextColor) }

        val bubbleSizeDp = FLOATING_BUBBLE_SIZE_DP
        val bubbleSizePx = with(density) { bubbleSizeDp.toPx() }
        val bubbleGapPx = with(density) { FLOATING_BUBBLE_GAP_DP.toPx() }
        val bubbleIconSizeDp = FLOATING_BUBBLE_ICON_SIZE_DP
        // The bubble does not grow with the font, so its letter keeps inside it.
        val bubbleFontSize = with(density) { minOf(baseFontSize.toDp(), bubbleSizeDp * 0.55f).toSp() }

        val bubbleAlpha by animateFloatAsState(
            targetValue = if (isDragging && activeLetter != null) 1f else 0f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh),
            label = "bubbleAlpha"
        )

        val bubbleScale by animateFloatAsState(
            targetValue = if (isDragging && activeLetter != null) 1f else 0.7f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh),
            label = "bubbleScale"
        )

        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            // 1. Single Hardware-Accelerated Canvas for Alphabet Rail
            Box(
                modifier = Modifier
                    .align(railAlignment)
                    .then(railPadding)
                    .width(railWidthDp)
                    .height(targetScrollbarHeight)
                    .onGloballyPositioned { coordinates ->
                        val pos = coordinates.positionInParent()
                        railTopY = pos.y
                        railLeftX = pos.x
                        railHeightPx = coordinates.size.height.toFloat()
                        railWidthPx = coordinates.size.width.toFloat()
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val totalHeight = size.height
                    val currentItemHeightPx = if (alphabet.isNotEmpty() && totalHeight > 0f) {
                        totalHeight / alphabet.size
                    } else 0f
                    if (currentItemHeightPx <= 0f || alphabet.isEmpty()) return@Canvas

                    WavePhysicsEngine.computeTransforms(
                        buffer = renderBuffer,
                        itemCount = alphabet.size,
                        itemHeightPx = currentItemHeightPx,
                        animatedTouchY = animatedTouchY.value,
                        waveProgress = waveProgress,
                        sigmaPx = currentItemHeightPx * WAVE_SIGMA_ITEMS,
                        maxDisplacementPx = waveReachPx(),
                        isRightSide = isRightSide,
                        isCompact = isCompact,
                        isAnchor = layoutCache.isAnchor,
                        // docs/design: one kunyit mark. At rest that is the letter at the focal line
                        // (or the first one in view), not every letter whose section shows.
                        activeIndex = if (isDragging) activeIndex else focusedIndex
                    )

                    val defaultCenterX = if (isRightSide) {
                        size.width - RAIL_LETTER_AXIS.toPx()
                    } else {
                        RAIL_LETTER_AXIS.toPx()
                    }

                    for (i in 0 until alphabet.size) {
                        val centerY = renderBuffer.centroids[i]
                        val displacement = renderBuffer.displacements[i]
                        val alpha = renderBuffer.alphas[i]
                        val isDot = renderBuffer.isDot[i]
                        val isActive = renderBuffer.isActive[i]
                        val glyphScale = renderBuffer.scales[i]

                        val color = if (isActive) primaryColor else defaultTextColor
                        val letterCenterX = defaultCenterX + displacement
                        val letterCenterY = centerY

                        // Text only gets a scale transform while it is visibly raised: at rest the
                        // scale is one, and an identity save/scale/restore per glyph broke batching.
                        val glyph = layoutCache.iconGlyph[i]
                        if (glyph == GLYPH_NIRANTARA) {
                            // The Nirantara section is a quiet dot at the rail's end, not an icon.
                            drawCircle(
                                color = color,
                                radius = RAIL_NIRANTARA_DOT_RADIUS.toPx() * glyphScale,
                                center = Offset(letterCenterX, letterCenterY),
                                alpha = alpha
                            )
                        } else if (glyph != GLYPH_NONE) {
                            val painter = favoritesPainter
                            val iconSize = baseFontSize.toPx() * 1.15f * glyphScale
                            val topLeftX = letterCenterX - iconSize / 2f
                            val topLeftY = letterCenterY - iconSize / 2f
                            // Shadow pass, for light icons only (see lightGlyphs)
                            if (layoutCache.shadowed) translate(left = topLeftX, top = topLeftY + 2f) {
                                with(painter) {
                                    draw(
                                        size = Size(iconSize, iconSize),
                                        alpha = alpha * 0.65f,
                                        colorFilter = SEARCH_ICON_SHADOW_FILTER
                                    )
                                }
                            }
                            // Main icon pass
                            translate(left = topLeftX, top = topLeftY) {
                                with(painter) {
                                    draw(
                                        size = Size(iconSize, iconSize),
                                        alpha = alpha,
                                        colorFilter = if (isActive) activeGlyphFilter else inactiveGlyphFilter
                                    )
                                }
                            }
                        } else {
                            val layoutResult = if (isDot) {
                                layoutCache.dotLayout
                            } else {
                                layoutCache.getLayoutResult(i)
                            }

                            val textWidth = layoutResult.size.width
                            val textHeight = layoutResult.size.height
                            val topLeftX = letterCenterX - textWidth / 2f
                            val topLeftY = letterCenterY - textHeight / 2f

                            if (glyphScale > 1.001f) {
                                scale(glyphScale, pivot = Offset(letterCenterX, letterCenterY)) {
                                    drawText(
                                        textLayoutResult = layoutResult,
                                        topLeft = Offset(topLeftX, topLeftY),
                                        color = color,
                                        alpha = alpha
                                    )
                                }
                            } else {
                                drawText(
                                    textLayoutResult = layoutResult,
                                    topLeft = Offset(topLeftX, topLeftY),
                                    color = color,
                                    alpha = alpha
                                )
                            }
                        }
                    }
                }
                // TalkBack cannot drag the rail (touch exploration takes the finger), so each entry is
                // also a node of its own, in rail order, that a double tap selects as a tap does.
                // Semantics only: the touch strip above still receives every finger.
                if (touchEnabled) {
                    val railEntryDescription = railEntryDescriptions()
                    Column(modifier = Modifier.fillMaxSize().semantics { isTraversalGroup = true }) {
                        alphabet.forEach { letter ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .semantics {
                                        contentDescription = railEntryDescription(letter)
                                        role = Role.Button
                                        onClick { currentOnLetterSelected(letter); true }
                                    }
                            )
                        }
                    }
                }
            }

            // 2. Full-height expanded touch target container along edge
            Box(
                modifier = Modifier
                    .align(if (isRightSide) Alignment.CenterEnd else Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(SCROLLBAR_TOUCH_WIDTH_DP)
                    .onGloballyPositioned { touchStripWindowTop[0] = it.positionInWindow().y }
                    .then(
                        if (touchEnabled) {
                            Modifier.pointerInput(alphabet, targetScrollbarHeight, isRightSide, verticalAlignment) {
                        try {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                val relativeTouchY = (down.position.y - railTopY).coerceIn(0f, railHeightPx)
                                currentOnFingerWindowY(touchStripWindowTop[0] + down.position.y)
                                touchY = relativeTouchY
                                isDragging = true

                                val touchWidthPx = size.width.toFloat()
                                val initialDistFromEdge = WavePhysicsEngine.calculateDistanceFromEdge(
                                    touchX = down.position.x,
                                    railWidthPx = touchWidthPx,
                                    isRightSide = isRightSide
                                )
                                targetDisplacementPx = WavePhysicsEngine.calculateDynamicDisplacement(
                                    distanceFromEdgePx = initialDistFromEdge,
                                    minDisplacementPx = minDisplacementPx,
                                    maxDisplacementPx = maxAllowedDisplacementPx,
                                    fingerClearancePx = fingerClearancePx
                                )

                                val gestureItemHeight = railHeightPx / alphabet.size
                                // Selection follows the cell under the finger, with hysteresis.
                                val selectIndex = { y: Float, previous: Int ->
                                    WavePhysicsEngine.resolveActiveIndex(
                                        touchY = y,
                                        previousIndex = previous,
                                        itemCount = alphabet.size,
                                        itemHeight = gestureItemHeight,
                                        hysteresisPx = gestureItemHeight * SELECTION_HYSTERESIS_FACTOR
                                    )
                                }
                                val initialIdx = selectIndex(relativeTouchY, -1)

                                activeIndex = initialIdx
                                val initialLetter = alphabet[initialIdx]
                                lastActiveLetter = initialLetter
                                hapticManager.performScrollTick(currentHapticEnabled)
                                currentOnLetterSelected(initialLetter)

                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val primaryPointer = event.changes.firstOrNull { it.id == down.id }
                                        if (primaryPointer == null || !primaryPointer.pressed) break

                                        primaryPointer.consume()
                                        val newTouchY = (primaryPointer.position.y - railTopY).coerceIn(0f, railHeightPx)
                                        currentOnFingerWindowY(touchStripWindowTop[0] + primaryPointer.position.y)
                                        touchY = newTouchY

                                        val distFromEdge = WavePhysicsEngine.calculateDistanceFromEdge(
                                            touchX = primaryPointer.position.x,
                                            railWidthPx = touchWidthPx,
                                            isRightSide = isRightSide
                                        )
                                        targetDisplacementPx = WavePhysicsEngine.calculateDynamicDisplacement(
                                            distanceFromEdgePx = distFromEdge,
                                            minDisplacementPx = minDisplacementPx,
                                            maxDisplacementPx = maxAllowedDisplacementPx,
                                            fingerClearancePx = fingerClearancePx
                                        )

                                        val newIdx = selectIndex(newTouchY, activeIndex)

                                        if (newIdx != activeIndex) {
                                            activeIndex = newIdx
                                            val newLetter = alphabet[newIdx]
                                            lastActiveLetter = newLetter
                                            hapticManager.performScrollTick(currentHapticEnabled)
                                            currentOnLetterSelected(newLetter)
                                        }
                                    }
                                } finally {
                                    if (activeIndex in alphabet.indices) {
                                        lastActiveLetter = alphabet[activeIndex]
                                    }
                                    isDragging = false
                                    activeIndex = -1
                                    targetDisplacementPx = defaultDisplacementPx
                                }
                            }
                        } finally {
                            if (activeIndex in alphabet.indices) {
                                lastActiveLetter = alphabet[activeIndex]
                            }
                            isDragging = false
                            activeIndex = -1
                            targetDisplacementPx = defaultDisplacementPx
                        }
                    }
                        } else {
                            Modifier
                        }
                    )
            )

            // 2b. Search: a 48dp target right below the rail, centred on the letters' axis (it hangs
            // past the screen edge, where nothing is lost). Drawn above the touch strip, so a tap runs
            // it while a drag that started on a letter keeps its pointer in the strip.
            val currentOnSearch by rememberUpdatedState(onSearch)
            val actionsTop = with(density) { (railTopY + railHeightPx).toDp() }
            val pastEdge = RAIL_ACTION_SIZE / 2 - RAIL_LETTER_AXIS
            val searchLabel = stringResource(R.string.search)
            Box(
                modifier = Modifier
                    .align(if (isRightSide) Alignment.TopEnd else Alignment.TopStart)
                    .offset(x = if (isRightSide) pastEdge else -pastEdge, y = actionsTop)
                    .size(RAIL_ACTION_SIZE)
                    .clip(CircleShape)
                    .clickable(enabled = touchEnabled, onClickLabel = searchLabel, onClick = { currentOnSearch() })
                    .semantics { contentDescription = searchLabel },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = arus.inkMuted,
                    modifier = Modifier.size(RAIL_ACTION_ICON)
                )
            }

            // 3. Floating Bubble Indicator
            if (letterToShow.isNotEmpty() && (bubbleAlpha > 0.001f || isDragging)) {
                // The bubble labels a letter, so it sits beside that letter's cell and bend rather
                // than at the finger, which can be up to half a cell (plus hysteresis) away.
                val bubbleIndex = alphabet.indexOf(letterToShow).coerceAtLeast(0)
                Surface(
                    modifier = Modifier
                        .size(bubbleSizeDp)
                        .graphicsLayer {
                            val defaultCenterX = if (isRightSide) {
                                railWidthPx - RAIL_LETTER_AXIS.toPx()
                            } else {
                                RAIL_LETTER_AXIS.toPx()
                            }
                            val letterItemHeightPx = if (alphabet.isNotEmpty()) railHeightPx / alphabet.size else 0f
                            val letterCentroidY = WavePhysicsEngine.calculateCentroidY(bubbleIndex, letterItemHeightPx)
                            val letterDisplacementPx = WavePhysicsEngine.calculateDisplacement(
                                waveFactor = WavePhysicsEngine.calculateWaveFactor(
                                    distance = abs(letterCentroidY - animatedTouchY.value),
                                    sigma = letterItemHeightPx * WAVE_SIGMA_ITEMS,
                                    waveProgress = waveProgress
                                ),
                                maxDisplacementPx = waveReachPx(),
                                isRightSide = isRightSide
                            )
                            val curBubbleX = WavePhysicsEngine.calculateBubbleX(
                                railLeftX = railLeftX,
                                defaultCenterX = defaultCenterX,
                                displacementPx = letterDisplacementPx,
                                bubbleSizePx = bubbleSizePx,
                                bubbleGapPx = bubbleGapPx,
                                isRightSide = isRightSide,
                                totalViewportWidthPx = totalViewportWidthPx
                            )
                            val currentBubbleY = WavePhysicsEngine.calculateBubbleY(
                                touchY = letterCentroidY,
                                bubbleHeight = bubbleSizePx,
                                totalHeight = railHeightPx
                            )
                            translationX = curBubbleX
                            translationY = railTopY + currentBubbleY
                            alpha = bubbleAlpha
                            scaleX = bubbleScale
                            scaleY = bubbleScale
                        },
                    shape = CircleShape,
                    color = arus.surfaceRaised,
                    shadowElevation = 8.dp,
                    tonalElevation = 6.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (letterToShow == RAIL_NIRANTARA_ENTRY) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = null,
                                tint = arus.ink,
                                modifier = Modifier.size(bubbleIconSizeDp)
                            )
                        } else if (letterToShow == RAIL_FAVORITES_LETTER) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = stringResource(R.string.rail_favorites),
                                tint = arus.ink,
                                modifier = Modifier.size(bubbleIconSizeDp)
                            )
                        } else {
                            Text(
                                text = letterToShow,
                                color = arus.ink,
                                fontSize = bubbleFontSize,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}
