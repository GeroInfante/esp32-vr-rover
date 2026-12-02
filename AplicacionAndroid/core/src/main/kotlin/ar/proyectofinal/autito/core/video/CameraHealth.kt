package ar.proyectofinal.autito.core.video

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

data class CameraHealth(val cameraReady: Boolean, val sensorPid: String?)

sealed interface HealthResult {
    data class Ok(val health: CameraHealth) : HealthResult
    data class Unreachable(val message: String) : HealthResult
}

/** Lee `{"camera":"ready","sensor_pid":"3660"}` sin librerías JSON; tolera espacios. */
object CameraHealthParser {
    private val cameraRegex = Regex("\"camera\"\\s*:\\s*\"([^\"]*)\"")
    private val pidRegex = Regex("\"sensor_pid\"\\s*:\\s*\"([^\"]*)\"")

    fun parse(json: String): CameraHealth? {
        val camera = cameraRegex.find(json)?.groupValues?.get(1) ?: return null
        val pid = pidRegex.find(json)?.groupValues?.get(1)
        return CameraHealth(cameraReady = camera == "ready", sensorPid = pid)
    }
}

class CameraHealthClient(
    private val openConnection: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
) {
    /** GET /health con timeouts; respuesta no-200 o JSON inválido → [HealthResult.Unreachable] con el motivo. */
    suspend fun check(url: String, timeoutMs: Int = 3_000): HealthResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = openConnection(URL(url))
            connection.connectTimeout = timeoutMs
            connection.readTimeout = timeoutMs
            connection.requestMethod = "GET"
            connection.setRequestProperty("Cache-Control", "no-cache")
            val code = connection.responseCode
            if (code != 200) return@withContext HealthResult.Unreachable("La cámara respondió HTTP $code.")
            val body = connection.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
            val health = CameraHealthParser.parse(body)
                ?: return@withContext HealthResult.Unreachable("Respuesta de /health inválida.")
            HealthResult.Ok(health)
        } catch (e: java.io.IOException) {
            HealthResult.Unreachable(e.message ?: e.javaClass.simpleName)
        } finally {
            connection?.disconnect()
        }
    }
}
