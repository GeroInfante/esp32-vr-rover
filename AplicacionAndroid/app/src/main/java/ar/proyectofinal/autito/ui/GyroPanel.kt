package ar.proyectofinal.autito.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.proyectofinal.autito.ui.theme.AutitoColors
import ar.proyectofinal.autito.ui.theme.AutitoFonts

/** Columna izquierda en modo Giroscopio: Activar / Fijar cero + horizonte con burbuja. */
@Composable
fun GyroPanel(state: DriveUiState, viewModel: AutitoViewModel, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!state.gyro.available) {
            Text(
                "Este teléfono no tiene sensor de giroscopio / gravedad.",
                color = AutitoColors.Red,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!state.gyro.enabled) {
                    PillButton("Activar giroscopio", viewModel::enableGyroscope, accent = true)
                } else {
                    PillButton("Fijar cero", viewModel::zeroGyroscope)
                }
            }
            if (state.gyro.enabled) {
                Horizon(viewModel)
            }
        }
    }
}

/** Horizonte artificial: la línea gira con gamma, la burbuja se desplaza con beta. Colecta telemetría aquí. */
@Composable
private fun Horizon(viewModel: AutitoViewModel) {
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val beta = telemetry.gyroBeta
    val gamma = telemetry.gyroGamma
    Canvas(Modifier.size(104.dp)) {
        val r = size.minDimension / 2f
        val c = Offset(r, r)
        drawCircle(AutitoColors.PanelTranslucent, radius = r, center = c)
        val clip = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r - 2.dp.toPx())) }
        clipPath(clip) {
            rotate(-gamma.coerceIn(-45f, 45f), pivot = c) {
                val dy = (beta / 45f).coerceIn(-1f, 1f) * r * 0.6f
                drawLine(AutitoColors.Accent, Offset(c.x - r, c.y + dy), Offset(c.x + r, c.y + dy), 3.dp.toPx())
            }
        }
        drawCircle(AutitoColors.LineBright, radius = r - 1.dp.toPx(), center = c, style = Stroke(2.dp.toPx()))
        drawLine(AutitoColors.Muted, Offset(c.x - 8.dp.toPx(), c.y), Offset(c.x + 8.dp.toPx(), c.y), 1.dp.toPx())
        drawLine(AutitoColors.Muted, Offset(c.x, c.y - 8.dp.toPx()), Offset(c.x, c.y + 8.dp.toPx()), 1.dp.toPx())
        val bx = (gamma / 45f).coerceIn(-1f, 1f) * r * 0.6f
        val by = (beta / 45f).coerceIn(-1f, 1f) * r * 0.6f
        drawCircle(AutitoColors.Green, radius = 7.dp.toPx(), center = Offset(c.x + bx, c.y + by))
    }
}
