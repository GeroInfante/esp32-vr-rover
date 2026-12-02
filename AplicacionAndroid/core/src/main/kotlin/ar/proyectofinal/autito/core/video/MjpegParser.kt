package ar.proyectofinal.autito.core.video

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

/** Parser de multipart/x-mixed-replace (el /stream del firmware). Bloqueante. */
class MjpegParser(input: InputStream, boundary: String = "frame", private val maxFrameBytes: Int = 2 shl 20) {
    private val stream = BufferedInputStream(input, 16 * 1024)
    private val delimiter = "--$boundary"
    private val tailPattern = "\n$delimiter".toByteArray(Charsets.ISO_8859_1)
    private var finished = false
    private var boundaryConsumed = false // true si un frame sin Content-Length ya leyó la línea del delimitador

    /** Próximo JPEG, o null si el stream terminó (EOF o "--boundary--"). IOException si el formato es inválido. */
    fun nextFrame(): ByteArray? {
        if (finished) return null
        if (!boundaryConsumed && !skipToBoundary()) return null
        boundaryConsumed = false

        var contentLength = -1
        while (true) {
            val line = readLine() ?: run { finished = true; return null }
            if (line.isEmpty()) break
            val colon = line.indexOf(':')
            if (colon > 0 && line.substring(0, colon).trim().equals("Content-Length", ignoreCase = true)) {
                contentLength = line.substring(colon + 1).trim().toIntOrNull()
                    ?: throw IOException("Content-Length inválido: $line")
            }
        }
        return if (contentLength >= 0) readSized(contentLength) else readUntilBoundary()
    }

    /** Avanza hasta la línea del delimitador; false si terminó el stream (EOF o delimitador final). */
    private fun skipToBoundary(): Boolean {
        while (true) {
            val line = readLine() ?: run { finished = true; return false }
            if (line.startsWith(delimiter)) {
                if (line.startsWith("$delimiter--")) {
                    finished = true
                    return false
                }
                return true
            }
        }
    }

    private fun readSized(length: Int): ByteArray {
        if (length > maxFrameBytes) throw IOException("Frame demasiado grande: $length")
        val out = ByteArray(length)
        var done = 0
        while (done < length) {
            val n = stream.read(out, done, length - done)
            if (n < 0) throw IOException("Stream cortado a mitad de un frame")
            done += n
        }
        return out
    }

    /** Sin Content-Length: lee hasta "\r\n--boundary" (o "\n--boundary"). */
    private fun readUntilBoundary(): ByteArray {
        val buffer = TailBuffer()
        while (true) {
            val b = stream.read()
            if (b < 0) throw IOException("Stream cortado a mitad de un frame")
            buffer.write(b)
            if (buffer.size() > maxFrameBytes + tailPattern.size + 1) throw IOException("Frame demasiado grande")
            if (b == tailPattern.last().toInt() && buffer.endsWith(tailPattern)) break
        }
        val rest = readLine()
        if (rest != null && rest.startsWith("--")) finished = true
        boundaryConsumed = true
        val bytes = buffer.toByteArray()
        var end = bytes.size - tailPattern.size
        if (end > 0 && bytes[end - 1] == '\r'.code.toByte()) end--
        return bytes.copyOf(end)
    }

    /** Lee una línea (acepta CRLF o LF); null en EOF sin datos. Máximo 1 KiB. */
    private fun readLine(): String? {
        val sb = StringBuilder()
        while (true) {
            val b = stream.read()
            if (b < 0) return if (sb.isEmpty()) null else sb.toString()
            if (b == '\n'.code) return sb.toString().trimEnd('\r')
            sb.append(b.toChar())
            if (sb.length > MAX_LINE) throw IOException("Línea de encabezado demasiado larga")
        }
    }

    /** Buffer que permite mirar el final sin copiar. */
    private class TailBuffer : ByteArrayOutputStream() {
        fun endsWith(pattern: ByteArray): Boolean {
            if (count < pattern.size) return false
            for (i in pattern.indices) if (buf[count - pattern.size + i] != pattern[i]) return false
            return true
        }
    }

    companion object {
        private const val MAX_LINE = 1024

        /** "multipart/x-mixed-replace;boundary=frame" → "frame" (sin comillas ni "--"). */
        fun boundaryFromContentType(contentType: String?): String? {
            if (contentType == null) return null
            val part = contentType.split(';').drop(1)
                .map { it.trim() }
                .firstOrNull { it.startsWith("boundary=", ignoreCase = true) } ?: return null
            val value = part.substring("boundary=".length).trim().trim('"').removePrefix("--")
            return value.ifEmpty { null }
        }
    }
}
