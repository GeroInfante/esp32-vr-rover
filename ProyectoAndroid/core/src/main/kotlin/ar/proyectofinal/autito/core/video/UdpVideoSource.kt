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
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

/**
 * Video AEC1 por UDP: manda START (y lo repite como keep-alive), reensambla los datagramas del host y al cancelar
 * manda STOP y cierra el socket enseguida (cerrarlo desde otro hilo desbloquea el receive).
 */
class UdpVideoSource(
    private val host: String,
    private val port: Int,
    private val keepAliveMs: Long = 2_000,
    private val socketFactory: () -> DatagramSocket = { DatagramSocket() },
) : VideoSource {

    override fun events(): Flow<VideoEvent> = channelFlow {
        val assembler = FrameAssembler()
        while (true) {
            ensureActive()
            try {
                runSession(assembler)
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                ensureActive() // si fue la cancelación la que cerró el socket, no es un problema
                send(VideoEvent.Problem(e.message ?: e.javaClass.simpleName))
            }
            delay(RETRY_DELAY_MS)
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun ProducerScope<VideoEvent>.runSession(assembler: FrameAssembler) {
        val address = InetAddress.getByName(host)
        val socket = socketFactory()
        // Al cancelar: STOP best effort y cierre inmediato, sin esperar el soTimeout del receive.
        val handle = coroutineContext.job.invokeOnCompletion { cause ->
            if (cause != null) sendCommand(socket, address, Aec1.CMD_STOP)
            socket.close()
        }
        try {
            runCatching { socket.receiveBufferSize = RECEIVE_BUFFER_BYTES }
            socket.soTimeout = SOCKET_TIMEOUT_MS
            assembler.reset()
            receiveLoop(socket, address, assembler)
        } finally {
            handle.dispose()
            socket.close()
        }
    }

    private suspend fun ProducerScope<VideoEvent>.receiveLoop(
        socket: DatagramSocket,
        address: InetAddress,
        assembler: FrameAssembler,
    ) {
        val buffer = ByteArray(MAX_DATAGRAM)
        val packet = DatagramPacket(buffer, buffer.size)
        sendCommand(socket, address, Aec1.CMD_START, throwOnError = true)
        var nextKeepAlive = monotonicMs() + keepAliveMs
        var nextStats = monotonicMs() + STATS_INTERVAL_MS
        while (true) {
            ensureActive()
            try {
                packet.length = buffer.size
                socket.receive(packet)
                if (packet.address == address) {
                    val now = monotonicMs()
                    val jpeg = assembler.accept(buffer, packet.offset, packet.length, now)
                    if (jpeg != null) send(VideoEvent.Frame(jpeg, now))
                }
            } catch (_: SocketTimeoutException) {
                // sin datos en esta ventana: solo toca el mantenimiento
            } catch (e: IOException) {
                ensureActive()
                throw e
            }
            val now = monotonicMs()
            assembler.expire(now)
            if (now >= nextKeepAlive) {
                sendCommand(socket, address, Aec1.CMD_START, throwOnError = true)
                nextKeepAlive = now + keepAliveMs
            }
            if (now >= nextStats) {
                val s = assembler.stats
                send(VideoEvent.Stats(s.packetsReceived, s.framesCompleted, s.framesDropped, s.bytesReceived))
                nextStats = now + STATS_INTERVAL_MS
            }
        }
    }

    private fun sendCommand(socket: DatagramSocket, address: InetAddress, command: String, throwOnError: Boolean = false) {
        try {
            val bytes = command.toByteArray(Charsets.US_ASCII)
            socket.send(DatagramPacket(bytes, bytes.size, address, port))
        } catch (e: IOException) {
            if (throwOnError) throw e
        }
    }

    private companion object {
        const val RECEIVE_BUFFER_BYTES = 1 shl 20
        const val SOCKET_TIMEOUT_MS = 250
        const val MAX_DATAGRAM = 65_535
        const val STATS_INTERVAL_MS = 1_000L
        const val RETRY_DELAY_MS = 1_000L
    }
}
