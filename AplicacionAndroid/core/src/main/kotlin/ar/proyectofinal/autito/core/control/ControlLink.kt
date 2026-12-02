package ar.proyectofinal.autito.core.control

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

enum class LinkStatus { DISCONNECTED, CONNECTING, CONNECTED }

/**
 * Cliente WebSocket del canal de control. Mientras está iniciado reintenta cada [reconnectDelayMs].
 * Usa OkHttp internamente (no aparece en la API pública). Los callbacks de OkHttp llegan en hilos
 * propios: todo cambio de estado y la invocación de [onConnected] se hacen dentro de [scope].
 */
class ControlLink(
    private val scope: CoroutineScope,
    private val reconnectDelayMs: Long = 2_000,
    private val pingIntervalMs: Long = 2_000,
    private val connectTimeoutMs: Long = 3_000,
) {
    private val _status = MutableStateFlow(LinkStatus.DISCONNECTED)
    val status: StateFlow<LinkStatus> = _status.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)

    /** Texto breve del último fallo (null al conectar). */
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    /** Se llama en [scope] cada vez que la conexión queda abierta. */
    var onConnected: (() -> Unit)? = null

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(connectTimeoutMs, TimeUnit.MILLISECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS) // WebSocket: sin timeout de lectura
        .pingInterval(pingIntervalMs, TimeUnit.MILLISECONDS)
        .build()

    // Estado: solo se toca dentro de `scope` (hilo principal en la app).
    private var started = false
    private var url: String? = null
    private var socket: WebSocket? = null
    private var generation = 0 // identifica el socket vigente; los callbacks viejos se ignoran
    private var reconnectJob: Job? = null

    /** (Re)inicia con esa URL; no hace nada si ya está iniciado con la misma URL y conectado/conectando. */
    fun start(url: String) {
        if (started && url == this.url && _status.value != LinkStatus.DISCONNECTED) return
        closeSocket()
        started = true
        this.url = url
        connect()
    }

    /** Cierre ordenado (código 1000) encolado tras los mensajes ya enviados; cancela reconexiones. */
    fun stop() {
        started = false
        closeSocket()
        _status.value = LinkStatus.DISCONNECTED
    }

    /** false si no está CONNECTED o si OkHttp rechaza el envío. */
    fun send(text: String): Boolean {
        if (_status.value != LinkStatus.CONNECTED) return false
        return socket?.send(text) ?: false
    }

    private fun closeSocket() {
        reconnectJob?.cancel()
        reconnectJob = null
        generation++
        socket?.close(NORMAL_CLOSURE, "bye")
        socket = null
    }

    private fun connect() {
        val target = url ?: return
        val request = try {
            Request.Builder().url(target).build()
        } catch (e: IllegalArgumentException) {
            _lastError.value = "URL inválida: $target"
            _status.value = LinkStatus.DISCONNECTED
            return
        }
        _status.value = LinkStatus.CONNECTING
        val gen = ++generation
        socket = client.newWebSocket(request, Listener(gen))
    }

    private fun scheduleReconnect() {
        if (!started) return
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(reconnectDelayMs)
            if (started && socket == null) connect()
        }
    }

    /** Pasa a DISCONNECTED y reintenta, solo si el callback es del socket vigente. */
    private fun onSocketDown(gen: Int, error: String?) {
        if (gen != generation) return
        socket = null
        if (error != null) _lastError.value = error
        _status.value = LinkStatus.DISCONNECTED
        scheduleReconnect()
    }

    private inner class Listener(private val gen: Int) : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            scope.launch {
                if (gen != generation) return@launch
                _lastError.value = null
                _status.value = LinkStatus.CONNECTED
                onConnected?.invoke()
            }
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(NORMAL_CLOSURE, null)
            scope.launch { onSocketDown(gen, "Conexión cerrada por el auto ($code)") }
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            scope.launch { onSocketDown(gen, null) }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            val message = t.message ?: t.javaClass.simpleName
            scope.launch { onSocketDown(gen, message) }
        }
    }

    private companion object {
        const val NORMAL_CLOSURE = 1000
    }
}
