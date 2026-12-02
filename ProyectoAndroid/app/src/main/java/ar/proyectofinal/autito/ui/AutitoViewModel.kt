package ar.proyectofinal.autito.ui

import android.app.Application
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ar.proyectofinal.autito.core.config.AppSettings
import ar.proyectofinal.autito.core.config.VideoTransport
import ar.proyectofinal.autito.core.control.ControlLink
import ar.proyectofinal.autito.core.control.ControlMessages
import ar.proyectofinal.autito.core.control.Direction
import ar.proyectofinal.autito.core.control.DriveMode
import ar.proyectofinal.autito.core.control.Gear
import ar.proyectofinal.autito.core.control.KeyState
import ar.proyectofinal.autito.core.control.LinkStatus
import ar.proyectofinal.autito.core.control.Movement
import ar.proyectofinal.autito.core.control.MovementBars
import ar.proyectofinal.autito.core.control.ThrottledSender
import ar.proyectofinal.autito.core.tilt.Posture
import ar.proyectofinal.autito.core.tilt.TiltMath
import ar.proyectofinal.autito.core.tilt.Vec3
import ar.proyectofinal.autito.core.video.CameraHealthClient
import ar.proyectofinal.autito.core.video.HealthResult
import ar.proyectofinal.autito.core.video.MjpegVideoSource
import ar.proyectofinal.autito.core.video.RateMeter
import ar.proyectofinal.autito.core.video.UdpVideoSource
import ar.proyectofinal.autito.core.video.VideoEvent
import ar.proyectofinal.autito.core.video.VideoSource
import ar.proyectofinal.autito.platform.DisplayRotation
import ar.proyectofinal.autito.platform.JpegDecoder
import ar.proyectofinal.autito.platform.LowLatencyWifiLock
import ar.proyectofinal.autito.platform.SettingsStore
import ar.proyectofinal.autito.platform.TiltSensor
import ar.proyectofinal.autito.platform.WifiNetworkMonitor
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.round

/**
 * Punto de integración de la app: enlace de control (WebSocket), video (UDP o MJPEG), giroscopio,
 * Wi-Fi y ajustes. Replica la secuencia de control de la web.
 *
 * Hilos: todo el estado mutable se toca en el hilo principal (viewModelScope = Main.immediate).
 * El video se recibe y decodifica en Dispatchers.Default y vuelve al hilo principal para publicar.
 */
class AutitoViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsStore = SettingsStore(application)
    private val tiltSensor = TiltSensor(application)
    private val displayRotation = DisplayRotation(application)
    private val wifiLock = LowLatencyWifiLock(application)
    private val healthClient = CameraHealthClient()

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<DriveUiState> = _uiState.asStateFlow()

    private val _telemetry = MutableStateFlow(Telemetry())
    val telemetry: StateFlow<Telemetry> = _telemetry.asStateFlow()

    private val _frame = MutableStateFlow<ImageBitmap?>(null)

    /** Último frame decodificado; null = sin video. */
    val frame: StateFlow<ImageBitmap?> = _frame.asStateFlow()

    // carHost se lee desde el hilo del callback de red: StateFlow.value es seguro entre hilos.
    private val wifiMonitor = WifiNetworkMonitor(application) { _uiState.value.settings.host }

    // Construido con viewModelScope: sus callbacks y cambios de estado llegan al hilo principal.
    private val controlLink = ControlLink(viewModelScope)

    // Joystick y giroscopio: como máximo un envío cada 80 ms, y el último valor siempre sale.
    private val throttledSender = ThrottledSender(viewModelScope, CONTROL_SEND_INTERVAL_MS) { message ->
        transmit(message)
    }

    private var inForeground = false
    private var cleared = false

    // Entradas locales (solo hilo principal).
    private var joystickActive = false
    private var joystickX = 0f
    private var joystickY = 0f
    private var gyroZero: Posture? = null
    private var lastPosture: Posture? = null
    private var gyroStreaming = false
    private var tiltJob: Job? = null

    private var videoSession: VideoSession? = null

    // Última sesión cancelada: la siguiente espera a que termine (manda STOP / suelta /stream).
    private var stoppingVideoJob: Job? = null
    private var lastBoundNetwork: Long? = null

    init {
        controlLink.onConnected = { onLinkConnected() }
        viewModelScope.launch {
            combine(controlLink.status, controlLink.lastError) { status, error -> status to error }
                .collect { (status, error) -> _uiState.update { it.copy(link = status, linkError = error) } }
        }
        viewModelScope.launch {
            wifiMonitor.status.collect { wifi -> _uiState.update { it.copy(wifi = wifi) } }
        }
        viewModelScope.launch {
            wifiMonitor.boundNetworkHandle.collect { handle -> onBoundNetworkChanged(handle) }
        }
    }

    // ---- Ciclo de vida ----

    /** Activity.onStart. Idempotente. */
    fun onForeground() {
        if (inForeground || cleared) return
        // Primero el monitor: si ata la red enseguida, los sockets que siguen ya salen por el Wi-Fi.
        guard("iniciar el monitor Wi-Fi") { wifiMonitor.start() }
        guard("tomar el WifiLock") { wifiLock.acquire() }
        inForeground = true
        startControlLink()
        if (_uiState.value.video.enabled) startVideo()
        syncTiltSensor()
    }

    /** Activity.onStop (si no es un cambio de configuración). Idempotente. */
    fun onBackground() {
        if (!inForeground) return
        inForeground = false
        releaseResources()
    }

    override fun onCleared() {
        // viewModelScope ya está cancelado: aquí solo se hacen llamadas sincrónicas.
        inForeground = false
        cleared = true
        releaseResources()
        controlLink.onConnected = null
        super.onCleared()
    }

    /** La ventana perdió el foco: soltar joystick y teclas (como "blur" en la web). */
    fun onFocusLost() {
        when (_uiState.value.mode) {
            DriveMode.JOYSTICK -> onJoystickRelease()
            DriveMode.BUTTONS -> releaseKeys()
            DriveMode.GYROSCOPE -> Unit
        }
    }

    // ---- Control ----

    /** Neutro del modo anterior, luego select del nuevo (como la web). */
    fun selectMode(mode: DriveMode) {
        val previous = _uiState.value.mode
        if (mode == previous) return
        sendNeutralNow(previous)
        resetLocalInputs()
        _uiState.update { it.copy(mode = mode).withInstructions() }
        transmit(ControlMessages.select(mode))
        guard("guardar el modo") { settingsStore.saveMode(mode) }
        syncTiltSensor()
    }

    /** Neutro antes de cambiar el sentido, luego la marcha (como la web). */
    fun setGear(gear: Gear) {
        val state = _uiState.value
        if (gear == state.gear) return
        sendNeutralNow(state.mode)
        _uiState.update { it.copy(gear = gear) }
        transmit(ControlMessages.gear(gear))
        resetLocalInputs()
    }

    fun onJoystickMove(x: Float, y: Float) {
        val state = _uiState.value
        if (state.mode != DriveMode.JOYSTICK || state.showSettings || !x.isFinite() || !y.isFinite()) return
        val (clampedX, clampedY) = Movement.clampToUnitCircle(x, y)
        val firstTouch = !joystickActive
        joystickActive = true
        joystickX = clampedX
        joystickY = clampedY
        _telemetry.update { it.copy(bars = Movement.fromJoystick(clampedX, clampedY, state.gear)) }
        // El primer toque sale enseguida; los movimientos pasan por el limitador.
        throttledSender.offer(ControlMessages.joystick(clampedX, clampedY), force = firstTouch)
    }

    fun onJoystickRelease() {
        if (!joystickActive) return
        joystickActive = false
        joystickX = 0f
        joystickY = 0f
        _telemetry.update { it.copy(bars = MovementBars()) }
        throttledSender.offer(ControlMessages.joystick(0f, 0f), force = true)
    }

    fun onDirection(direction: Direction, pressed: Boolean) {
        val state = _uiState.value
        // Con Ajustes abierto no se aceptan nuevas pulsaciones; soltar siempre se procesa.
        if (state.mode != DriveMode.BUTTONS || (pressed && state.showSettings)) return
        val keys = state.keys.with(direction, pressed)
        if (keys == state.keys) return
        applyKeys(keys)
        // Sin limitador: cada cambio sale enseguida, como la web.
        transmit(ControlMessages.keys(keys))
    }

    /** Teclado físico (solo en modo Botones): W/A/S/D y flechas mueven; R alterna la marcha. */
    fun onHardwareKey(keyCode: Int, isDown: Boolean, repeatCount: Int): Boolean {
        val state = _uiState.value
        if (state.mode != DriveMode.BUTTONS || state.showSettings) return false
        if (keyCode == KeyEvent.KEYCODE_R) {
            if (isDown && repeatCount == 0) {
                setGear(if (state.gear == Gear.DRIVE) Gear.REVERSE else Gear.DRIVE)
            }
            return true
        }
        val direction = directionForKey(keyCode) ?: return false
        // Las repeticiones de una tecla mantenida se consumen sin reenviar.
        if (!isDown || repeatCount == 0) onDirection(direction, isDown)
        return true
    }

    // ---- Giroscopio ----

    fun enableGyroscope() {
        val state = _uiState.value
        if (state.mode != DriveMode.GYROSCOPE || state.gyro.enabled || !state.gyro.available || !inForeground) {
            return
        }
        // La primera lectura queda como cero.
        gyroZero = null
        lastPosture = null
        gyroStreaming = false
        _uiState.update { it.copy(gyro = it.gyro.copy(enabled = true)).withInstructions() }
        syncTiltSensor()
    }

    /** Recalibra en la posición actual y manda neutro (como la web). */
    fun zeroGyroscope() {
        val state = _uiState.value
        if (state.mode != DriveMode.GYROSCOPE || !state.gyro.enabled) return
        // Sin lectura todavía: la próxima queda como cero.
        gyroZero = lastPosture
        sendNeutralNow(DriveMode.GYROSCOPE)
        clearGyroTelemetry()
    }

    // ---- Video ----

    /** Pausa (cancela la fuente: UDP manda STOP) o reanuda el video. El control sigue activo. */
    fun toggleVideo() {
        if (_uiState.value.video.enabled) {
            stopVideoSession()
            updateVideo { it.paused() }
        } else {
            updateVideo { it.connecting().copy(enabled = true) }
            if (inForeground) startVideo()
        }
    }

    // ---- Ajustes ----

    fun openSettings() {
        if (_uiState.value.showSettings) return
        // Con el diálogo encima no se puede manejar: el auto queda en neutro.
        releaseControls()
        _uiState.update { it.copy(showSettings = true) }
    }

    fun closeSettings() {
        _uiState.update { it.copy(showSettings = false) }
    }

    /** null = guardado y aplicado (reinicia enlace y video); si no, el error de validación. */
    fun saveSettings(settings: AppSettings): String? {
        val normalized = settings.copy(host = settings.host.trim())
        normalized.validate()?.let { return it }
        guard("guardar los ajustes") { settingsStore.save(normalized) }
        _uiState.update {
            it.copy(
                settings = normalized,
                showSettings = false,
                video = it.video.copy(transport = normalized.videoTransport),
            )
        }
        if (inForeground) {
            // Ya iniciado, start() solo recalcula onCarSubnet con el host nuevo.
            guard("actualizar el monitor Wi-Fi") { wifiMonitor.start() }
            restartConnections()
        }
        return null
    }

    // ---- Enlace de control ----

    private fun onLinkConnected() {
        val state = _uiState.value
        throttledSender.cancelPending()
        gyroStreaming = false
        // Misma secuencia que la web al abrir el WebSocket (el ESP32 de motores olvida el driver al desconectarse).
        transmit(ControlMessages.select(state.mode))
        transmit(ControlMessages.neutral(state.mode))
        transmit(ControlMessages.gear(state.gear))
        // Mejora sobre la web: se re-envía el control que sigue activo.
        when (state.mode) {
            DriveMode.JOYSTICK -> if (joystickActive) {
                throttledSender.offer(ControlMessages.joystick(joystickX, joystickY), force = true)
            }
            DriveMode.BUTTONS -> if (!state.keys.isNeutral) transmit(ControlMessages.keys(state.keys))
            // El próximo evento del sensor sale forzado con la inclinación actual.
            DriveMode.GYROSCOPE -> Unit
        }
    }

    private fun onBoundNetworkChanged(handle: Long?) {
        val previous = lastBoundNetwork
        lastBoundNetwork = handle
        if (handle == null || handle == previous || !inForeground) return
        // Los sockets abiertos antes de atar la red pueden haber quedado en otra interfaz.
        if (controlLink.status.value != LinkStatus.CONNECTED) restartConnections()
    }

    private fun startControlLink() {
        val url = _uiState.value.settings.controlUrl
        guard("iniciar el enlace de control") { controlLink.start(url) }
    }

    /** Reinicia enlace y video con los ajustes actuales (neutro antes de cerrar). */
    private fun restartConnections() {
        sendNeutralNow(_uiState.value.mode)
        guard("cerrar el enlace de control") { controlLink.stop() }
        startControlLink()
        if (_uiState.value.video.enabled) startVideo()
    }

    private fun releaseResources() {
        // El firmware no tiene timeout de comandos: neutro antes de cerrar el socket.
        sendNeutralNow(_uiState.value.mode)
        guard("cerrar el enlace de control") { controlLink.stop() }
        stopVideoSession()
        if (_uiState.value.video.enabled) updateVideo { it.connecting() }
        // Al volver hay que activar el giroscopio de nuevo: evita arrancar inclinado.
        disableGyroscope()
        resetLocalInputs()
        guard("liberar el WifiLock") { wifiLock.release() }
        guard("detener el monitor Wi-Fi") { wifiMonitor.stop() }
    }

    /** Envía por el WebSocket; lastTx muestra solo lo que salió de verdad. */
    private fun transmit(message: String): Boolean {
        val accepted = controlLink.send(message)
        if (accepted) _telemetry.update { it.copy(lastTx = message) }
        return accepted
    }

    /** Neutro forzado: descarta el envío diferido pendiente y manda neutro ya. */
    private fun sendNeutralNow(mode: DriveMode) {
        throttledSender.cancelPending()
        gyroStreaming = false
        transmit(ControlMessages.neutral(mode))
    }

    private fun resetLocalInputs() {
        joystickActive = false
        joystickX = 0f
        joystickY = 0f
        _uiState.update { it.copy(keys = KeyState.NEUTRAL) }
        _telemetry.update { it.copy(bars = MovementBars(), gyroBeta = 0f, gyroGamma = 0f) }
    }

    /** Suelta el control del modo actual y deja el auto en neutro. */
    private fun releaseControls() {
        val state = _uiState.value
        when (state.mode) {
            DriveMode.JOYSTICK -> onJoystickRelease()
            DriveMode.BUTTONS -> releaseKeys()
            DriveMode.GYROSCOPE -> if (state.gyro.enabled) {
                sendNeutralNow(DriveMode.GYROSCOPE)
                clearGyroTelemetry()
            }
        }
    }

    private fun releaseKeys() {
        if (_uiState.value.keys.isNeutral) return
        applyKeys(KeyState.NEUTRAL)
        transmit(ControlMessages.neutral(DriveMode.BUTTONS))
    }

    private fun applyKeys(keys: KeyState) {
        _uiState.update { it.copy(keys = keys) }
        val gear = _uiState.value.gear
        _telemetry.update { it.copy(bars = Movement.fromKeys(keys, gear)) }
    }

    private fun clearGyroTelemetry() {
        _telemetry.update { it.copy(bars = MovementBars(), gyroBeta = 0f, gyroGamma = 0f) }
    }

    // ---- Sensor de inclinación ----

    private fun disableGyroscope() {
        gyroZero = null
        lastPosture = null
        _uiState.update { it.copy(gyro = it.gyro.copy(enabled = false)).withInstructions() }
        syncTiltSensor()
    }

    /** El sensor corre solo en primer plano, en modo Giroscopio y con el giroscopio activado. */
    private fun syncTiltSensor() {
        val state = _uiState.value
        val shouldRun = inForeground && state.mode == DriveMode.GYROSCOPE &&
            state.gyro.enabled && state.gyro.available
        if (!shouldRun) {
            tiltJob?.cancel()
            tiltJob = null
            lastPosture = null
            gyroStreaming = false
            return
        }
        if (tiltJob?.isActive == true) return
        tiltJob = viewModelScope.launch {
            try {
                tiltSensor.gravity().collect { gravity -> onGravity(gravity) }
                // El flujo solo termina sin cancelarse si no se pudo registrar el sensor.
                Log.w(TAG, "El sensor de inclinación no entregó lecturas")
                onTiltSensorFailed()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "El sensor de inclinación dejó de funcionar", e)
                onTiltSensorFailed()
            }
        }
    }

    private fun onTiltSensorFailed() {
        val state = _uiState.value
        val wasDriving = state.mode == DriveMode.GYROSCOPE && state.gyro.enabled
        gyroZero = null
        lastPosture = null
        _uiState.update { it.copy(gyro = GyroUiState(available = false, enabled = false)).withInstructions() }
        if (wasDriving) {
            sendNeutralNow(DriveMode.GYROSCOPE)
            clearGyroTelemetry()
        }
    }

    private fun onGravity(gravity: Vec3) {
        val state = _uiState.value
        if (state.mode != DriveMode.GYROSCOPE || !state.gyro.enabled) return
        val screenGravity = TiltMath.toScreenAxes(gravity, displayRotation.current())
        val posture = TiltMath.posture(screenGravity)
        lastPosture = posture
        val zero = gyroZero ?: posture.also { gyroZero = it }
        // Con Ajustes abierto el auto queda en neutro (se mandó al abrir).
        if (state.showSettings) {
            gyroStreaming = false
            return
        }
        val reading = TiltMath.toFirmware(posture, zero)
        _telemetry.update {
            it.copy(
                bars = Movement.fromGyro(reading, state.gear),
                gyroBeta = reading.beta,
                gyroGamma = reading.gamma,
            )
        }
        throttledSender.offer(ControlMessages.gyroscope(reading.beta, reading.gamma), force = !gyroStreaming)
        gyroStreaming = true
    }

    // ---- Video: recepción, decodificación y diagnóstico ----

    private fun startVideo() {
        stopVideoSession()
        val previousJob = stoppingVideoJob
        val settings = _uiState.value.settings
        val source: VideoSource = when (settings.videoTransport) {
            VideoTransport.UDP -> UdpVideoSource(settings.host, settings.videoUdpPort)
            VideoTransport.MJPEG -> MjpegVideoSource(settings.mjpegUrl)
        }
        val session = VideoSession(
            transport = settings.videoTransport,
            healthUrl = settings.healthUrl,
            udpPort = settings.videoUdpPort,
            startedAtMs = SystemClock.elapsedRealtime(),
        )
        videoSession = session
        updateVideo { it.connecting().copy(enabled = true, transport = settings.videoTransport) }
        // Red de seguridad: un error inesperado no debe cerrar la app; se reinicia la sesión.
        val onFailure = CoroutineExceptionHandler { _, error ->
            Log.e(TAG, "Falló la sesión de video; se reinicia", error)
            viewModelScope.launch {
                delay(VIDEO_RETRY_DELAY_MS)
                if (videoSession === session && inForeground && _uiState.value.video.enabled) startVideo()
            }
        }
        session.job = viewModelScope.launch(onFailure) {
            // La CAM no mira el origen del STOP: si el de la sesión anterior llegara después del START
            // nuevo, cortaría el stream. En MJPEG la CAM atiende una sola conexión a la vez.
            if (previousJob != null) withTimeoutOrNull(PREVIOUS_SESSION_WAIT_MS) { previousJob.join() }
            runVideoSession(session, source)
        }
    }

    /** Cancela la sesión actual (la fuente libera el socket o la conexión) y limpia el frame. */
    private fun stopVideoSession() {
        val session = videoSession ?: return
        videoSession = null
        stoppingVideoJob = session.job
        session.job?.cancel()
        _frame.value = null
    }

    private suspend fun runVideoSession(session: VideoSession, source: VideoSource) {
        coroutineScope {
            val jpegs = MutableStateFlow<ByteArray?>(null)
            launch(Dispatchers.Default) { receiveVideo(session, source, jpegs) }
            launch(Dispatchers.Default) { decodeVideo(session, jpegs) }
            // Vigilancia en el hilo principal: métricas, stream perdido y /health.
            while (true) {
                delay(VIDEO_TICK_MS)
                onVideoTick(session, this)
            }
        }
    }

    /** Colecta la fuente; si su Flow falla o termina (no debería), se vuelve a colectar. */
    private suspend fun receiveVideo(
        session: VideoSession,
        source: VideoSource,
        jpegs: MutableStateFlow<ByteArray?>,
    ) {
        while (true) {
            try {
                source.events().collect { event -> handleVideoEvent(session, jpegs, event) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "La fuente de video falló", e)
                val message = e.message ?: e.javaClass.simpleName
                withContext(Dispatchers.Main.immediate) { onVideoProblem(session, message) }
            }
            delay(VIDEO_RETRY_DELAY_MS)
        }
    }

    private suspend fun handleVideoEvent(
        session: VideoSession,
        jpegs: MutableStateFlow<ByteArray?>,
        event: VideoEvent,
    ) {
        when (event) {
            // Solo importa el último JPEG: StateFlow conflaciona si el decodificador se atrasa.
            is VideoEvent.Frame -> jpegs.value = event.jpeg
            is VideoEvent.Stats -> withContext(Dispatchers.Main.immediate) { onVideoStats(session, event) }
            is VideoEvent.Problem -> withContext(Dispatchers.Main.immediate) {
                onVideoProblem(session, event.message)
            }
        }
    }

    private suspend fun decodeVideo(session: VideoSession, jpegs: StateFlow<ByteArray?>) {
        jpegs.collect { jpeg ->
            if (jpeg == null) return@collect
            val bitmap = decodeJpeg(jpeg) ?: return@collect
            val image = bitmap.asImageBitmap()
            // Se publica en el hilo principal: si la sesión ya se canceló, el bloque no corre.
            withContext(Dispatchers.Main.immediate) { onFrameDecoded(session, image, jpeg.size) }
        }
    }

    private fun decodeJpeg(jpeg: ByteArray): Bitmap? = try {
        JpegDecoder.decode(jpeg)
    } catch (e: Exception) {
        Log.w(TAG, "No se pudo decodificar un fotograma", e)
        null
    } catch (e: OutOfMemoryError) {
        // Un encabezado corrupto puede declarar dimensiones enormes: se descarta solo ese frame.
        Log.w(TAG, "Fotograma demasiado grande para decodificar", e)
        null
    }

    private fun onFrameDecoded(session: VideoSession, image: ImageBitmap, jpegBytes: Int) {
        if (session !== videoSession) return
        val now = SystemClock.elapsedRealtime()
        _frame.value = image
        session.lastFrameAtMs = now
        session.problemSinceFrame = false
        session.rate.record(now, jpegBytes)
        val resolution = "${image.width}×${image.height}"
        updateVideo { video ->
            if (video.status == CameraStatus.LIVE && video.resolution == resolution) {
                video
            } else {
                video.copy(
                    status = CameraStatus.LIVE,
                    title = TITLE_LIVE,
                    message = "Video en vivo por ${session.transport.label}.",
                    resolution = resolution,
                    fps = roundTenths(session.rate.eventsPerSecond(now)),
                    kbps = roundUnits(session.rate.kilobitsPerSecond(now)),
                )
            }
        }
    }

    private fun onVideoStats(session: VideoSession, stats: VideoEvent.Stats) {
        if (session !== videoSession) return
        // Los Stats son acumulados: la pérdida sale de la diferencia con el anterior.
        // Si un contador bajó (la fuente se reinició), se cuenta desde cero.
        val previous = session.lastStats?.takeIf {
            stats.framesCompleted >= it.framesCompleted && stats.framesDropped >= it.framesDropped
        }
        session.lastStats = stats
        val completed = stats.framesCompleted - (previous?.framesCompleted ?: 0L)
        val dropped = stats.framesDropped - (previous?.framesDropped ?: 0L)
        val total = completed + dropped
        val loss = if (total > 0) (100.0 * dropped / total).toFloat() else 0f
        updateVideo { it.copy(lossPercent = roundTenths(loss.coerceIn(0f, 100f))) }
    }

    private fun onVideoProblem(session: VideoSession, message: String) {
        if (session !== videoSession) return
        session.problemSinceFrame = true
        Log.d(TAG, "Video: $message")
    }

    private fun onVideoTick(session: VideoSession, scope: CoroutineScope) {
        if (session !== videoSession) return
        val now = SystemClock.elapsedRealtime()
        val lastFrameAt = session.lastFrameAtMs
        val silentMs = now - (lastFrameAt ?: session.startedAtMs)
        val fps = roundTenths(session.rate.eventsPerSecond(now))
        val kbps = roundUnits(session.rate.kilobitsPerSecond(now))
        updateVideo { video ->
            val lost = lastFrameAt != null && silentMs >= STREAM_LOST_AFTER_MS && video.status == CameraStatus.LIVE
            if (lost) {
                video.copy(status = CameraStatus.CONNECTING, title = TITLE_LOST, message = MESSAGE_LOST, fps = fps, kbps = kbps)
            } else {
                video.copy(fps = fps, kbps = kbps)
            }
        }
        if (silentMs >= HEALTH_CHECK_AFTER_MS) maybeCheckHealth(session, scope, now)
    }

    /** Consulta /health cada 3 s mientras no haya video (en MJPEG, solo después de un Problem). */
    private fun maybeCheckHealth(session: VideoSession, scope: CoroutineScope, now: Long) {
        if (session.healthJob?.isActive == true) return
        val lastCheck = session.lastHealthCheckAtMs
        if (lastCheck != null && now - lastCheck < HEALTH_CHECK_INTERVAL_MS) return
        // El HTTP de la CAM atiende una conexión a la vez: con /stream abierto, /health no respondería.
        if (session.transport == VideoTransport.MJPEG && !session.problemSinceFrame) return
        session.healthJob = scope.launch {
            val result = checkCameraHealth(session.healthUrl)
            session.lastHealthCheckAtMs = SystemClock.elapsedRealtime()
            val frameAt = session.lastFrameAtMs
            // Si llegó video mientras se consultaba, el diagnóstico ya no aplica.
            if (session === videoSession && (frameAt == null || frameAt < now)) applyHealth(session, result)
        }
    }

    private suspend fun checkCameraHealth(url: String): HealthResult = try {
        healthClient.check(url)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        HealthResult.Unreachable(e.message ?: e.javaClass.simpleName)
    }

    private fun applyHealth(session: VideoSession, result: HealthResult) {
        updateVideo { video ->
            when {
                video.status == CameraStatus.LIVE || video.status == CameraStatus.PAUSED -> video
                result is HealthResult.Unreachable ->
                    video.copy(status = CameraStatus.OFFLINE, title = TITLE_OFFLINE, message = offlineMessage())
                result is HealthResult.Ok && !result.health.cameraReady ->
                    video.copy(
                        status = CameraStatus.SENSOR_ERROR,
                        title = TITLE_SENSOR_ERROR,
                        message = MESSAGE_SENSOR_ERROR,
                    )
                else ->
                    video.copy(
                        status = CameraStatus.NO_VIDEO,
                        title = TITLE_NO_VIDEO,
                        message = noVideoMessage(session.transport, session.udpPort),
                    )
            }
        }
    }

    // ---- Utilidades ----

    private fun loadInitialState(): DriveUiState {
        val stored = try {
            settingsStore.load()
        } catch (e: RuntimeException) {
            Log.w(TAG, "No se pudieron leer los ajustes; se usan los de fábrica", e)
            AppSettings()
        }
        val settings = if (stored.validate() == null) stored else AppSettings()
        val mode = try {
            settingsStore.loadMode()
        } catch (e: RuntimeException) {
            Log.w(TAG, "No se pudo leer el modo guardado", e)
            DriveMode.JOYSTICK
        }
        return DriveUiState(
            mode = mode,
            gyro = GyroUiState(available = tiltSensor.isAvailable, enabled = false),
            video = VideoUiState(transport = settings.videoTransport),
            settings = settings,
        ).withInstructions()
    }

    private inline fun updateVideo(transform: (VideoUiState) -> VideoUiState) {
        _uiState.update { state ->
            val video = transform(state.video)
            if (video == state.video) state else state.copy(video = video)
        }
    }

    /** Un fallo de una API de plataforma no debe impedir manejar: se registra y se sigue. */
    private inline fun guard(action: String, block: () -> Unit) {
        try {
            block()
        } catch (e: RuntimeException) {
            Log.w(TAG, "No se pudo $action", e)
        }
    }

    /** Una sesión de video, de startVideo a stopVideoSession. Sus campos se tocan solo en el hilo principal. */
    private class VideoSession(
        val transport: VideoTransport,
        val healthUrl: String,
        val udpPort: Int,
        val startedAtMs: Long,
    ) {
        val rate = RateMeter()
        var job: Job? = null
        var lastFrameAtMs: Long? = null
        var problemSinceFrame = false
        var lastStats: VideoEvent.Stats? = null
        var healthJob: Job? = null
        var lastHealthCheckAtMs: Long? = null
    }
}

private const val TAG = "AutitoViewModel"

private const val CONTROL_SEND_INTERVAL_MS = 80L
private const val VIDEO_TICK_MS = 500L
private const val VIDEO_RETRY_DELAY_MS = 2_000L
private const val PREVIOUS_SESSION_WAIT_MS = 1_000L
private const val STREAM_LOST_AFTER_MS = 2_000L
private const val HEALTH_CHECK_AFTER_MS = 3_000L
private const val HEALTH_CHECK_INTERVAL_MS = 3_000L

private const val TITLE_CONNECTING = "Conectando cámara"
private const val MESSAGE_CONNECTING = "Esperando el stream de video."
private const val TITLE_LOST = "Se perdió el stream"
private const val MESSAGE_LOST = "Se perdió la conexión de video; se volverá a comprobar la cámara."
private const val TITLE_LIVE = "Cámara conectada"
private const val TITLE_SENSOR_ERROR = "Sensor no inicializado"
private const val MESSAGE_SENSOR_ERROR =
    "La cámara responde, pero no inicializó el OV3660. Revisa el modelo de la placa y el pinout."
private const val TITLE_NO_VIDEO = "No llegan imágenes"
private const val TITLE_OFFLINE = "Sin respuesta de cámara"
private const val TITLE_PAUSED = "Video pausado"
private const val MESSAGE_PAUSED = "Toca Reanudar video para volver a verlo. El control sigue activo."

private fun noVideoMessage(transport: VideoTransport, udpPort: Int): String = when (transport) {
    VideoTransport.UDP ->
        "La cámara está en la red, pero no llegan fotogramas por UDP (puerto $udpPort). " +
            "Revisa que el firmware tenga el stream UDP."
    VideoTransport.MJPEG ->
        "La cámara está en la red, pero no entrega fotogramas. Revisa el sensor y su flex."
}

private fun offlineMessage(): String =
    "No responde la ESP32-CAM. Conéctate al Wi-Fi ${AppSettings.CAR_SSID} y revisa el monitor serie."

private fun VideoUiState.connecting(): VideoUiState = copy(
    status = CameraStatus.CONNECTING,
    title = TITLE_CONNECTING,
    message = MESSAGE_CONNECTING,
    fps = 0f,
    kbps = 0f,
    lossPercent = 0f,
    resolution = null,
)

private fun VideoUiState.paused(): VideoUiState = copy(
    enabled = false,
    status = CameraStatus.PAUSED,
    title = TITLE_PAUSED,
    message = MESSAGE_PAUSED,
    fps = 0f,
    kbps = 0f,
    lossPercent = 0f,
    resolution = null,
)

private fun DriveUiState.withInstructions(): DriveUiState = copy(instructions = instructionsFor(mode, gyro))

private fun instructionsFor(mode: DriveMode, gyro: GyroUiState): String = when (mode) {
    DriveMode.JOYSTICK -> "Arrastra el control. Al soltarlo, el auto vuelve a neutro."
    DriveMode.BUTTONS -> "Mantén ▲ para acelerar y ▼ para frenar; ◀ ▶ para doblar. La reversa es la marcha R."
    DriveMode.GYROSCOPE -> when {
        !gyro.available -> "Este teléfono no ofrece un sensor de inclinación utilizable. Usa Joystick o Botones."
        gyro.enabled -> "Giroscopio activo. Inclina hacia adelante para acelerar; gira como un volante para doblar."
        else -> "Activa el sensor para comenzar."
    }
}

private fun directionForKey(keyCode: Int): Direction? = when (keyCode) {
    KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP -> Direction.FORWARD
    KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_DPAD_DOWN -> Direction.BACKWARD
    KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT -> Direction.LEFT
    KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> Direction.RIGHT
    else -> null
}

private fun roundTenths(value: Float): Float = if (value.isFinite()) round(value * 10f) / 10f else 0f

private fun roundUnits(value: Float): Float = if (value.isFinite()) round(value) else 0f
