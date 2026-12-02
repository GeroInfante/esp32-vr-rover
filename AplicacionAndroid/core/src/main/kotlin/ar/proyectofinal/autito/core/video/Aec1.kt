package ar.proyectofinal.autito.core.video

/** Encabezado AEC1 ya decodificado. [frameId] es un uint32 sin signo guardado en un Long. */
data class Aec1Header(val frameId: Long, val frameLength: Int, val partIndex: Int, val partCount: Int)

/** Protocolo AEC1 de video por UDP: encabezado little-endian de 16 bytes + datos. */
object Aec1 {
    val MAGIC: ByteArray = byteArrayOf('A'.code.toByte(), 'E'.code.toByte(), 'C'.code.toByte(), '1'.code.toByte())
    const val HEADER_SIZE = 16
    const val FIRMWARE_PAYLOAD_SIZE = 1384
    const val CMD_START = "START"
    const val CMD_STOP = "STOP"

    /** Valida y decodifica el encabezado. null si el datagrama no es un AEC1 coherente. */
    fun parseHeader(packet: ByteArray, offset: Int, length: Int): Aec1Header? {
        if (offset < 0 || length < HEADER_SIZE + 1 || offset > packet.size - length) return null
        for (i in 0 until 4) if (packet[offset + i] != MAGIC[i]) return null
        val frameId = readU32(packet, offset + 4)
        val frameLengthLong = readU32(packet, offset + 8)
        val partIndex = readU16(packet, offset + 12)
        val partCount = readU16(packet, offset + 14)
        if (frameLengthLong == 0L || frameLengthLong > Int.MAX_VALUE) return null
        if (partCount == 0 || partIndex >= partCount) return null
        return Aec1Header(frameId, frameLengthLong.toInt(), partIndex, partCount)
    }

    /** Fragmenta un JPEG exactamente como el firmware (para tests y simuladores). */
    fun fragment(frameId: Long, jpeg: ByteArray, payloadSize: Int = FIRMWARE_PAYLOAD_SIZE): List<ByteArray> {
        require(payloadSize > 0) { "payloadSize debe ser positivo" }
        require(jpeg.isNotEmpty()) { "jpeg vacío" }
        val count = (jpeg.size + payloadSize - 1) / payloadSize
        require(count <= 0xFFFF) { "demasiadas partes" }
        return List(count) { index ->
            val start = index * payloadSize
            val len = minOf(payloadSize, jpeg.size - start)
            val packet = ByteArray(HEADER_SIZE + len)
            MAGIC.copyInto(packet)
            writeU32(packet, 4, frameId)
            writeU32(packet, 8, jpeg.size.toLong())
            packet[12] = index.toByte(); packet[13] = (index shr 8).toByte()
            packet[14] = count.toByte(); packet[15] = (count shr 8).toByte()
            jpeg.copyInto(packet, HEADER_SIZE, start, start + len)
            packet
        }
    }

    private fun readU16(b: ByteArray, o: Int): Int = (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8)

    private fun readU32(b: ByteArray, o: Int): Long =
        readU16(b, o).toLong() or (readU16(b, o + 2).toLong() shl 16)

    private fun writeU32(b: ByteArray, o: Int, v: Long) {
        for (i in 0 until 4) b[o + i] = (v shr (8 * i)).toByte()
    }
}
