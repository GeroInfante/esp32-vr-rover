package ar.proyectofinal.autito.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ar.proyectofinal.autito.ui.theme.AutitoColors
import kotlin.math.hypot

/**
 * Joystick circular con resorte al centro. Sigue al puntero que lo tomó hasta que se levanta o
 * se cancela el gesto; entonces suelta (onRelease) dentro de un finally.
 * onMove recibe x,y en [-1,1] (y negativo = arriba = adelante).
 */
@Composable
fun Joystick(
    onMove: (Float, Float) -> Unit,
    onRelease: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 200.dp,
) {
    val move by rememberUpdatedState(onMove)
    val release by rememberUpdatedState(onRelease)
    var knob by remember { mutableStateOf(Offset.Zero) } // normalizado [-1,1]
    var active by remember { mutableStateOf(false) }

    Canvas(
        modifier = modifier
            .size(size)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    val travel = (this.size.width / 2f) * 0.62f
                    fun update(pos: Offset) {
                        var nx = (pos.x - center.x) / travel
                        var ny = (pos.y - center.y) / travel
                        val len = hypot(nx, ny)
                        if (len > 1f) {
                            nx /= len
                            ny /= len
                        }
                        knob = Offset(nx, ny)
                        move(nx, ny)
                    }
                    active = true
                    try {
                        update(down.position)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            update(change.position)
                            change.consume()
                        }
                    } finally {
                        active = false
                        knob = Offset.Zero
                        release()
                    }
                }
            },
    ) {
        val r = this.size.width / 2f
        val c = Offset(r, r)
        val travel = r * 0.62f
        drawCircle(AutitoColors.PanelTranslucent, radius = r, center = c)
        drawCircle(AutitoColors.LineBright, radius = r - 1.dp.toPx(), center = c, style = Stroke(2.dp.toPx()))
        drawCircle(AutitoColors.Line, radius = travel, center = c, style = Stroke(1.dp.toPx()))
        drawLine(AutitoColors.Line, Offset(c.x - travel, c.y), Offset(c.x + travel, c.y), 1.dp.toPx())
        drawLine(AutitoColors.Line, Offset(c.x, c.y - travel), Offset(c.x, c.y + travel), 1.dp.toPx())
        val k = Offset(c.x + knob.x * travel, c.y + knob.y * travel)
        val knobColor: Color = if (active) AutitoColors.Accent else AutitoColors.Muted
        drawCircle(knobColor.copy(alpha = 0.9f), radius = r * 0.32f, center = k)
        drawCircle(AutitoColors.OnAccent.copy(alpha = 0.5f), radius = r * 0.32f, center = k, style = Stroke(2.dp.toPx()))
    }
}
