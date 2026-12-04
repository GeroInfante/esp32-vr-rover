package ar.proyectofinal.autito.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Video a pantalla completa, centrado y con relación de aspecto (fit-center).
 * El State se lee SOLO dentro del lambda de dibujo: un frame nuevo invalida el dibujo, no recompone.
 */
@Composable
fun VideoView(frame: State<ImageBitmap?>, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.background(Color.Black)) {
        val image = frame.value ?: return@Canvas
        if (image.width <= 0 || image.height <= 0) return@Canvas
        val scale = min(size.width / image.width, size.height / image.height)
        val w = (image.width * scale).roundToInt().coerceAtLeast(1)
        val h = (image.height * scale).roundToInt().coerceAtLeast(1)
        val offset = Offset((size.width - w) / 2f, (size.height - h) / 2f)
        drawImage(
            image = image,
            dstOffset = IntOffset(offset.x.roundToInt(), offset.y.roundToInt()),
            dstSize = IntSize(w, h),
            filterQuality = FilterQuality.Medium,
        )
    }
}
