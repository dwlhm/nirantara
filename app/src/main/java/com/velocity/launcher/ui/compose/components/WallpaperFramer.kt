package com.velocity.launcher.ui.compose.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velocity.launcher.R
import com.velocity.launcher.data.WallpaperCrop
import com.velocity.launcher.ui.theme.ArusFonts
import com.velocity.launcher.ui.theme.ArusTokens
import com.velocity.launcher.ui.theme.ClockTextShadow
import com.velocity.launcher.ui.theme.SoftTextShadow
import kotlin.math.roundToInt

/**
 * Frames a gallery picture before it becomes the wallpaper: drag and pinch it over a screen-sized
 * preview with a sample clock and app rows on top, then "Pasang" saves the framed part
 * ([WallpaperCrop]). Back or "Batal" leaves the wallpaper as it was.
 */
@Composable
fun WallpaperFramer(
    picture: ImageBitmap,
    onConfirm: (WallpaperCrop.Rect) -> Unit,
    onCancel: () -> Unit
) {
    BackHandler(onBack = onCancel)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val view = with(LocalDensity.current) { WallpaperCrop.View(maxWidth.toPx(), maxHeight.toPx()) }
        var frame by remember(picture, view) { mutableStateOf(WallpaperCrop.Frame(1f, 0f, 0f)) }
        val description = stringResource(R.string.framer_picture)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = description }
                .pointerInput(picture, view) {
                    detectTapGestures(onDoubleTap = { frame = WallpaperCrop.Frame(1f, 0f, 0f) })
                }
                .pointerInput(picture, view) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        frame = WallpaperCrop.clamp(
                            picture.width, picture.height, view,
                            frame.zoom * zoom, frame.offsetX + pan.x, frame.offsetY + pan.y
                        )
                    }
                }
        ) {
            val src = WallpaperCrop.sourceRect(picture.width, picture.height, view, frame)
            drawImage(
                image = picture,
                srcOffset = IntOffset(src.left.roundToInt(), src.top.roundToInt()),
                srcSize = IntSize(src.width.roundToInt().coerceAtLeast(1), src.height.roundToInt().coerceAtLeast(1)),
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
            )
        }

        // A sample of the home screen on top, so the framing is judged with the text it carries.
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .padding(start = 24.dp, top = 96.dp)
        ) {
            Text(
                text = "12:30",
                color = Color.White,
                fontFamily = ArusFonts.display,
                fontSize = 72.sp,
                fontWeight = FontWeight.Light,
                style = androidx.compose.ui.text.TextStyle(shadow = ClockTextShadow)
            )
            Spacer(modifier = Modifier.height(ArusTokens.space8))
            repeat(3) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                    Box(modifier = Modifier.size(APP_ICON_DP).clip(CircleShape).background(Color.White.copy(alpha = 0.85f)))
                    Spacer(modifier = Modifier.size(16.dp))
                    Box(
                        modifier = Modifier
                            .size(width = (120 - it * 24).dp, height = 12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.85f))
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = ArusTokens.space4, vertical = ArusTokens.space4),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.framer_hint),
                color = Color.White,
                fontSize = 13.sp,
                style = androidx.compose.ui.text.TextStyle(shadow = SoftTextShadow)
            )
            Spacer(modifier = Modifier.height(ArusTokens.space3))
            Row(horizontalArrangement = Arrangement.spacedBy(ArusTokens.space3), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.weight(1f).height(ArusTokens.space12),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.Black.copy(alpha = 0.4f), contentColor = Color.White)
                ) { Text(stringResource(R.string.framer_cancel)) }
                Button(
                    onClick = { onConfirm(WallpaperCrop.sourceRect(picture.width, picture.height, view, frame)) },
                    modifier = Modifier.weight(1f).height(ArusTokens.space12),
                    colors = ButtonDefaults.buttonColors(containerColor = ArusTokens.colors.kunyit, contentColor = ArusTokens.colors.onKunyit)
                ) { Text(stringResource(R.string.framer_set)) }
            }
        }
    }
}
