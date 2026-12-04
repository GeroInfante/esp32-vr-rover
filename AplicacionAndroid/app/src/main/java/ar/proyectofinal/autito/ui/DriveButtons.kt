package ar.proyectofinal.autito.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ar.proyectofinal.autito.core.control.Direction
import ar.proyectofinal.autito.core.control.Gear
import ar.proyectofinal.autito.ui.theme.AutitoColors
import ar.proyectofinal.autito.ui.theme.AutitoFonts

/**
 * Botón de mantener presionado. Un gesto por botón: se presiona al bajar el dedo y se suelta SOLO
 * al levantar ESE dedo (aunque se deslice fuera) o al cancelarse el gesto. Multitáctil: cada botón
 * tiene su propio gesto independiente.
 */
@Composable
fun HoldButton(
    label: String,
    caption: String?,
    onPressedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val callback by rememberUpdatedState(onPressedChange)
    var pressed by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (pressed) AutitoColors.Accent else AutitoColors.PanelTranslucent)
            .border(2.dp, if (pressed) AutitoColors.Accent else AutitoColors.LineBright, shape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    pressed = true
                    callback(true)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                        }
                    } finally {
                        pressed = false
                        callback(false)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val ink = if (pressed) AutitoColors.OnAccent else AutitoColors.Ink
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, color = ink, fontSize = 30.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            if (caption != null) {
                Text(
                    caption.uppercase(),
                    color = if (pressed) AutitoColors.OnAccent else AutitoColors.Muted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AutitoFonts.Display,
                )
            }
        }
    }
}

/** Selector de marcha D | R (D lima, R roja). */
@Composable
fun GearSelector(gear: Gear, onSelect: (Gear) -> Unit, modifier: Modifier = Modifier) {
    SegmentedSelector(
        options = listOf(Gear.DRIVE, Gear.REVERSE),
        selected = gear,
        label = { it.code },
        onSelect = onSelect,
        modifier = modifier,
        accentOf = { if (it == Gear.REVERSE) AutitoColors.Red else AutitoColors.Accent },
        minWidth = 56.dp,
    )
}

/** Modo Botones: ◀ y ▶ grandes. */
@Composable
fun SteerButtons(onDirection: (Direction, Boolean) -> Unit, modifier: Modifier = Modifier, buttonSize: Dp = 88.dp) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        HoldButton("◀", "Izquierda", { onDirection(Direction.LEFT, it) }, Modifier.size(buttonSize))
        HoldButton("▶", "Derecha", { onDirection(Direction.RIGHT, it) }, Modifier.size(buttonSize))
    }
}

/** Modo Botones: ▲ acelerar arriba, ▼ freno abajo. */
@Composable
fun PedalButtons(onDirection: (Direction, Boolean) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.End) {
        HoldButton("▲", "Acelerar", { onDirection(Direction.FORWARD, it) }, Modifier.size(width = 124.dp, height = 92.dp))
        HoldButton("▼", "Freno", { onDirection(Direction.BACKWARD, it) }, Modifier.size(width = 124.dp, height = 92.dp))
    }
}
