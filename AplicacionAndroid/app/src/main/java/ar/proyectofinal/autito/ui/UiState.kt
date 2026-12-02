package ar.proyectofinal.autito.ui

import androidx.compose.runtime.Immutable
import ar.proyectofinal.autito.core.config.AppSettings
import ar.proyectofinal.autito.core.config.VideoTransport
import ar.proyectofinal.autito.core.control.DriveMode
import ar.proyectofinal.autito.core.control.Gear
import ar.proyectofinal.autito.core.control.KeyState
import ar.proyectofinal.autito.core.control.LinkStatus
import ar.proyectofinal.autito.core.control.MovementBars
import ar.proyectofinal.autito.platform.WifiStatus

/** Estado del video que muestran el HUD y el cartel central. */
enum class CameraStatus { PAUSED, CONNECTING, LIVE, NO_VIDEO, SENSOR_ERROR, OFFLINE }

/** Video: estado, textos del cartel y métricas de recepción. */
@Immutable
data class VideoUiState(
    val enabled: Boolean = true,
    val status: CameraStatus = CameraStatus.CONNECTING,
    val title: String = "Conectando cámara",
    val message: String = "Esperando el stream de video.",
    val transport: VideoTransport = VideoTransport.UDP,
    val fps: Float = 0f,
    val kbps: Float = 0f,
    /** dropped / (completed + dropped) en la última ventana, 0..100. */
    val lossPercent: Float = 0f,
    /** Por ejemplo "640×480"; null hasta el primer fotograma. */
    val resolution: String? = null,
)

/** Giroscopio: si el teléfono tiene sensor y si el usuario lo activó. */
@Immutable
data class GyroUiState(val available: Boolean = true, val enabled: Boolean = false)

/** Estado de la pantalla de manejo (cambia poco: se puede colectar en la raíz). */
@Immutable
data class DriveUiState(
    val link: LinkStatus = LinkStatus.DISCONNECTED,
    val linkError: String? = null,
    val wifi: WifiStatus = WifiStatus(),
    val mode: DriveMode = DriveMode.JOYSTICK,
    val gear: Gear = Gear.DRIVE,
    val keys: KeyState = KeyState.NEUTRAL,
    val gyro: GyroUiState = GyroUiState(),
    val video: VideoUiState = VideoUiState(),
    val settings: AppSettings = AppSettings(),
    val instructions: String = "",
    val showSettings: Boolean = false,
)

/** Datos que cambian rápido (hasta ~50 Hz): se colectan solo donde se dibujan. */
@Immutable
data class Telemetry(
    val bars: MovementBars = MovementBars(),
    /** Grados relativos al cero (lo que se envía). */
    val gyroBeta: Float = 0f,
    val gyroGamma: Float = 0f,
    /** Última trama que realmente salió por el WebSocket. */
    val lastTx: String = "—",
)
