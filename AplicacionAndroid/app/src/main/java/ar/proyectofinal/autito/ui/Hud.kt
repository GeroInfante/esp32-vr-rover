package ar.proyectofinal.autito.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.proyectofinal.autito.core.config.VideoTransport
import ar.proyectofinal.autito.core.control.DriveMode
import ar.proyectofinal.autito.core.control.Gear
import ar.proyectofinal.autito.core.control.LinkStatus
import ar.proyectofinal.autito.ui.theme.AutitoColors
import ar.proyectofinal.autito.ui.theme.AutitoFonts
import kotlin.math.abs
import kotlin.math.roundToInt

/** Botón compacto con etiqueta en mayúsculas. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(if (accent) AutitoColors.Accent else AutitoColors.PanelTranslucent)
            .border(1.dp, if (accent) AutitoColors.Accent else AutitoColors.LineBright, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text.uppercase(),
            color = if (accent) AutitoColors.OnAccent else AutitoColors.Ink,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = AutitoFonts.Display,
            maxLines = 1,
        )
    }
}

/** Selector segmentado genérico (modo, marcha, transporte). */
@Composable
fun <T> SegmentedSelector(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    accentOf: (T) -> Color = { AutitoColors.Accent },
    minWidth: Dp = 0.dp,
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(AutitoColors.PanelTranslucent)
            .border(1.dp, AutitoColors.LineBright, shape),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val bg = accentOf(option)
            val fg = if (bg == AutitoColors.Red) AutitoColors.Ink else AutitoColors.OnAccent
            Box(
                modifier = Modifier
                    .widthIn(min = minWidth)
                    .heightIn(min = 40.dp)
                    .background(if (isSelected) bg else Color.Transparent)
                    .clickable(role = Role.RadioButton) { onSelect(option) }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(option).uppercase(),
                    color = if (isSelected) fg else AutitoColors.Muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = AutitoFonts.Display,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Barra superior translúcida. No lee telemetría. */
@Composable
fun TopBar(
    state: DriveUiState,
    viewModel: AutitoViewModel,
    onOpenWifiSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(AutitoColors.PanelTranslucent)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            LinkLine(state)
            CameraLine(state.video)
            if (!state.wifi.onCarSubnet) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Sin Wi-Fi del auto (${AutitoCarSsid})",
                        color = AutitoColors.Red,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    PillButton("Abrir Wi-Fi", onOpenWifiSettings, Modifier.height(32.dp).heightIn(min = 32.dp), accent = true)
                }
            }
        }
        SegmentedSelector(
            options = listOf(DriveMode.GYROSCOPE, DriveMode.JOYSTICK, DriveMode.BUTTONS),
            selected = state.mode,
            label = { it.label },
            onSelect = viewModel::selectMode,
        )
        PillButton(if (state.video.enabled) "Pausar video" else "Reanudar video", viewModel::toggleVideo)
        PillButton("Ajustes", viewModel::openSettings)
    }
}

private const val AutitoCarSsid = "Proyecto-Autito"

@Composable
private fun LinkLine(state: DriveUiState) {
    val (text, color) = when (state.link) {
        LinkStatus.CONNECTED -> "Conectado" to AutitoColors.Green
        LinkStatus.CONNECTING -> "Conectando" to AutitoColors.Muted
        LinkStatus.DISCONNECTED -> "Desconectado" to AutitoColors.Red
    }
    val error = state.linkError
    val suffix = if (state.link != LinkStatus.CONNECTED && !error.isNullOrBlank()) " · $error" else ""
    Text(
        "● $text$suffix".uppercase(),
        color = color,
        fontSize = 11.sp,
        fontWeight = FontWeight.Black,
        fontFamily = AutitoFonts.Display,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun CameraLine(video: VideoUiState) {
    val live = video.status == CameraStatus.LIVE
    val transport = if (video.transport == VideoTransport.UDP) "UDP" else "MJPEG"
    val text = if (live) {
        "LIVE · ${video.fps.roundToInt()} fps · $transport"
    } else {
        video.title.uppercase()
    }
    Text(
        text,
        color = if (live) AutitoColors.Accent else AutitoColors.Muted,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = AutitoFonts.Mono,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Barras TRAC / DIR. Colecta la telemetría aquí, no en la raíz. */
@Composable
fun BarsPanel(viewModel: AutitoViewModel, modifier: Modifier = Modifier, barWidth: Dp = 150.dp) {
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(AutitoColors.PanelTranslucent)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CenterBar("TRAC", telemetry.bars.drive, barWidth, AutitoColors.Green, AutitoColors.Red)
        CenterBar("DIR", telemetry.bars.steer, barWidth, AutitoColors.Accent, AutitoColors.Accent)
    }
}

@Composable
private fun CenterBar(label: String, value: Float, width: Dp, positive: Color, negative: Color) {
    val v = value.coerceIn(-1f, 1f)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            label,
            color = AutitoColors.Muted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            fontFamily = AutitoFonts.Display,
            modifier = Modifier.width(34.dp),
        )
        Canvas(Modifier.width(width).height(12.dp)) {
            val r = 6.dp.toPx()
            drawRoundRect(AutitoColors.Line, size = size, cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r))
            val half = size.width / 2f
            val len = abs(v) * half
            if (len > 0f) {
                drawRect(
                    if (v >= 0f) positive else negative,
                    topLeft = Offset(if (v >= 0f) half else half - len, 0f),
                    size = Size(len, size.height),
                )
            }
            drawRect(AutitoColors.Ink, Offset(half - 1.dp.toPx(), 0f), Size(2.dp.toPx(), size.height))
        }
        Text(
            signedPercent(v),
            color = AutitoColors.Ink,
            fontSize = 11.sp,
            fontFamily = AutitoFonts.Mono,
            modifier = Modifier.width(44.dp),
            textAlign = TextAlign.End,
        )
    }
}

private fun signedPercent(v: Float): String {
    val p = (v * 100f).roundToInt()
    return (if (p < 0) "−" else "+") + abs(p) + "%"
}

/** Línea inferior: marcha · modo, TRAC/DIR, trama TX e instrucciones. Colecta telemetría aquí. */
@Composable
fun HudLine(state: DriveUiState, viewModel: AutitoViewModel, modifier: Modifier = Modifier) {
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val gear = if (state.gear == Gear.DRIVE) "D" else "R"
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(AutitoColors.PanelTranslucent)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "$gear · ${state.mode.label.uppercase()}   TRAC ${signedPercent(telemetry.bars.drive)} · DIR ${signedPercent(telemetry.bars.steer)}",
            color = AutitoColors.Ink,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = AutitoFonts.Mono,
            maxLines = 1,
        )
        Text(
            "TX JSON > ${telemetry.lastTx}",
            color = AutitoColors.Muted,
            fontSize = 10.sp,
            fontFamily = AutitoFonts.Mono,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        if (state.instructions.isNotBlank()) {
            Spacer(Modifier.height(1.dp))
            Text(
                state.instructions,
                color = AutitoColors.Muted,
                fontSize = 10.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}
