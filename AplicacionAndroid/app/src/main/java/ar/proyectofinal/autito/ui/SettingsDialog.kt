package ar.proyectofinal.autito.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.proyectofinal.autito.core.config.AppSettings
import ar.proyectofinal.autito.core.config.VideoTransport
import ar.proyectofinal.autito.core.control.LinkStatus
import ar.proyectofinal.autito.ui.theme.AutitoColors
import ar.proyectofinal.autito.ui.theme.AutitoFonts

@Composable
fun SettingsDialog(state: DriveUiState, viewModel: AutitoViewModel) {
    val current = state.settings
    var host by remember { mutableStateOf(current.host) }
    var controlPort by remember { mutableStateOf(current.controlPort.toString()) }
    var udpPort by remember { mutableStateOf(current.videoUdpPort.toString()) }
    var httpPort by remember { mutableStateOf(current.cameraHttpPort.toString()) }
    var transport by remember { mutableStateOf(current.videoTransport) }
    var error by remember { mutableStateOf<String?>(null) }

    fun save() {
        val control = controlPort.trim().toIntOrNull()
        val udp = udpPort.trim().toIntOrNull()
        val http = httpPort.trim().toIntOrNull()
        if (control == null || udp == null || http == null) {
            error = "Los puertos deben ser números enteros."
            return
        }
        val result = viewModel.saveSettings(
            AppSettings(
                host = host.trim(),
                controlPort = control,
                videoUdpPort = udp,
                cameraHttpPort = http,
                videoTransport = transport,
            ),
        )
        if (result == null) viewModel.closeSettings() else error = result
    }

    fun restore() {
        val d = AppSettings()
        host = d.host
        controlPort = d.controlPort.toString()
        udpPort = d.videoUdpPort.toString()
        httpPort = d.cameraHttpPort.toString()
        transport = d.videoTransport
        error = null
    }

    AlertDialog(
        onDismissRequest = viewModel::closeSettings,
        title = { Text("AJUSTES", fontWeight = FontWeight.Black, fontFamily = AutitoFonts.Display) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it; error = null },
                    label = { Text("Dirección de la ESP32-CAM") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PortField("Puerto control (WS)", controlPort, { controlPort = it; error = null }, Modifier.weight(1f))
                    PortField("Puerto video UDP", udpPort, { udpPort = it; error = null }, Modifier.weight(1f))
                    PortField("Puerto HTTP cámara", httpPort, { httpPort = it; error = null }, Modifier.weight(1f))
                }
                Text("TRANSPORTE DE VIDEO", color = AutitoColors.Muted, fontSize = 11.sp, fontWeight = FontWeight.Black)
                SegmentedSelector(
                    options = VideoTransport.entries,
                    selected = transport,
                    label = { it.label },
                    onSelect = { transport = it; error = null },
                )
                val message = error
                if (message != null) {
                    Text(message, color = AutitoColors.Red, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                HorizontalDivider(color = AutitoColors.Line)
                Diagnostics(state, viewModel)
            }
        },
        confirmButton = { TextButton(onClick = ::save) { Text("GUARDAR", fontWeight = FontWeight.Black) } },
        dismissButton = {
            Row {
                TextButton(onClick = viewModel::closeSettings) { Text("CANCELAR") }
                TextButton(onClick = ::restore) { Text("RESTABLECER") }
            }
        },
    )
}

@Composable
private fun PortField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter(Char::isDigit).take(5)) },
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

@Composable
private fun Diagnostics(state: DriveUiState, viewModel: AutitoViewModel) {
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val v = state.video
    val link = when (state.link) {
        LinkStatus.CONNECTED -> "Conectado"
        LinkStatus.CONNECTING -> "Conectando"
        LinkStatus.DISCONNECTED -> "Desconectado"
    }
    val lines = listOf(
        "IP Wi-Fi local: ${state.wifi.localIpv4 ?: "—"}",
        "Wi-Fi conectado: ${if (state.wifi.connected) "sí" else "no"} · En la subred del auto: ${if (state.wifi.onCarSubnet) "sí" else "no"}",
        "Enlace de control: $link" + (state.linkError?.let { " ($it)" } ?: ""),
        "Cámara: ${v.status} · ${v.title}",
        "Video: ${v.fps.toInt()} fps · ${v.kbps.toInt()} kbps · pérdida ${"%.1f".format(java.util.Locale.ROOT, v.lossPercent)}%" +
            (v.resolution?.let { " · $it" } ?: ""),
        "Última trama TX: ${telemetry.lastTx}",
    )
    Text("DIAGNÓSTICO", color = AutitoColors.Muted, fontSize = 11.sp, fontWeight = FontWeight.Black)
    lines.forEach {
        Text(it, fontFamily = AutitoFonts.Mono, fontSize = 11.sp, color = AutitoColors.Ink)
    }
}
