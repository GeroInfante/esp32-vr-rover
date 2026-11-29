package ar.proyectofinal.autito.core.video

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.job
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Video por HTTP: consume el /stream multipart de la CAM (una sola conexión a la vez) y reintenta ante errores. */
class MjpegVideoSource(
    private val url: String,
    private val connectTimeoutMs: Int = 4_000,
    private val readTimeoutMs: Int = 5_000,
    private val retryDelayMs: Long = 2_000,
    private val openConnection: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
) : VideoSource {

    override fun events(): Flow<VideoEvent> = channelFlow {
        var completed = 0L
        var bytes = 0L
        while (true) {
            ensureActive()
            try {
                streamOnce(
                    onFrame = { size -> completed++; bytes += size },
                    stats = { VideoEvent.Stats(completed, completed, 0, bytes) },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                ensureActive() // si la cancelación cortó la conexión, no es un problema
                send(VideoEvent.Problem(e.message ?: e.javaClass.simpleName))
            } catch (e: RuntimeException) {
                ensureActive()
                send(VideoEvent.Problem(e.message ?: e.javaClass.simpleName))
            }
            delay(retryDelayMs)
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun ProducerScope<VideoEvent>.streamOnce(onFrame: (Int) -> Unit, stats: () -> VideoEvent.Stats) {
        val connection = openConnection(URL(url))
        // Cortar la conexión desde el manejador de cancelación desbloquea el read en curso.
        val handle = coroutineContext.job.invokeOnCompletion { connection.disconnect() }
        try {
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.requestMethod = "GET"
            connection.setRequestProperty("Cache-Control", "no-cache")
            val code = connection.responseCode
            if (code != 200) throw IOException("La cámara respondió HTTP $code.")
            val contentType = connection.contentType
            if (contentType == null || !contentType.startsWith("multipart/", ignoreCase = true)) {
                throw IOException("Content-Type inesperado: $contentType")
            }
            val boundary = MjpegParser.boundaryFromContentType(contentType) ?: "frame"
            val parser = MjpegParser(connection.inputStream, boundary)
            var nextStats = monotonicMs() + STATS_INTERVAL_MS
            while (true) {
                val jpeg = parser.nextFrame() ?: throw IOException("El stream de video terminó.")
                val now = monotonicMs()
                onFrame(jpeg.size)
                send(VideoEvent.Frame(jpeg, now))
                if (now >= nextStats) {
                    send(stats())
                    nextStats = now + STATS_INTERVAL_MS
                }
            }
        } finally {
            handle.dispose()
            connection.disconnect()
        }
    }

    private companion object {
        const val STATS_INTERVAL_MS = 1_000L
    }
}
