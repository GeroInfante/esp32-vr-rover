package ar.proyectofinal.autito.core.config

/** Transporte del video: UDP (protocolo AEC1, puerto 5005) o el /stream MJPEG por HTTP (puerto 82). */
enum class VideoTransport(val label: String) { UDP("UDP"), MJPEG("HTTP MJPEG") }

/**
 * Ajustes de conexión con el auto. Los valores por defecto son los del firmware: la ESP32-CAM crea el AP
 * [CAR_SSID] con IP [DEFAULT_HOST], WebSocket de control en [DEFAULT_CONTROL_PORT], video UDP en
 * [DEFAULT_VIDEO_UDP_PORT] y servidor HTTP de cámara en [DEFAULT_CAMERA_HTTP_PORT].
 */
data class AppSettings(
    val host: String = DEFAULT_HOST,
    val controlPort: Int = DEFAULT_CONTROL_PORT,
    val videoUdpPort: Int = DEFAULT_VIDEO_UDP_PORT,
    val cameraHttpPort: Int = DEFAULT_CAMERA_HTTP_PORT,
    val videoTransport: VideoTransport = VideoTransport.UDP,
) {
    val controlUrl: String get() = "ws://$host:$controlPort"
    val healthUrl: String get() = "http://$host:$cameraHttpPort/health"
    val mjpegUrl: String get() = "http://$host:$cameraHttpPort/stream"

    /**
     * null si es válido; si no, mensaje en español (host vacío/con espacios/con "://" o "/", puertos fuera de
     * 1..65535). También rechaza un host con ":" (p. ej. "192.168.4.1:81": el puerto va en su campo) o con
     * caracteres que romperían las URL; se acepta un literal IPv6 entre corchetes.
     */
    fun validate(): String? =
        hostError(host)
            ?: portError(controlPort, "de control")
            ?: portError(videoUdpPort, "de video UDP")
            ?: portError(cameraHttpPort, "HTTP de la cámara")

    private fun hostError(value: String): String? = when {
        value.isBlank() -> "Escribe la IP del auto (por defecto $DEFAULT_HOST)."
        value.any { it.isWhitespace() } -> "La IP del auto no puede tener espacios."
        "://" in value -> "Escribe solo la IP del auto, sin ws:// ni http://."
        '/' in value -> "Escribe solo la IP del auto, sin barras ni rutas."
        isBracketedIpv6(value) -> null
        ':' in value -> "Escribe solo la IP del auto: el puerto va en su propio campo."
        !value.all(::isHostChar) -> "La IP del auto tiene caracteres no válidos."
        else -> null
    }

    private fun portError(port: Int, name: String): String? =
        if (port in MIN_PORT..MAX_PORT) null else "El puerto $name debe estar entre $MIN_PORT y $MAX_PORT."

    private fun isBracketedIpv6(value: String): Boolean {
        if (value.length < 4 || value.first() != '[' || value.last() != ']') return false
        val inner = value.substring(1, value.length - 1)
        return ':' in inner && inner.all { it.isAsciiHexDigit() || it == ':' || it == '.' }
    }

    private fun isHostChar(c: Char): Boolean =
        c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c == '.' || c == '-' || c == '_'

    private fun Char.isAsciiHexDigit(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

    companion object {
        const val DEFAULT_HOST = "192.168.4.1"
        const val DEFAULT_CONTROL_PORT = 81
        const val DEFAULT_VIDEO_UDP_PORT = 5005
        const val DEFAULT_CAMERA_HTTP_PORT = 82
        const val CAR_SSID = "Proyecto-Autito"

        private const val MIN_PORT = 1
        private const val MAX_PORT = 65_535
    }
}
