package ar.proyectofinal.autito.core.video

data class AssemblerStats(
    val packetsReceived: Long = 0,
    val packetsInvalid: Long = 0,
    val packetsDuplicate: Long = 0,
    val framesCompleted: Long = 0,   // entregados
    val framesDropped: Long = 0,     // incompletos descartados (timeout, reemplazo, desalojo, superados)
    val framesStale: Long = 0,       // completos pero más viejos que el último entregado (no se entregan)
    val bytesReceived: Long = 0,
)

/**
 * Reensambla frames AEC1. No asume el tamaño de fragmento: las partes no finales miden todas lo mismo (chunk);
 * offset = partIndex*chunk para partes no finales y frameLength - payload para la última.
 */
class FrameAssembler(
    private val maxFrameBytes: Int = 1 shl 20,
    private val maxPendingFrames: Int = 4,
    private val frameTimeoutMs: Long = 1_000,
) {
    private class Pending(val id: Long, val frameLength: Int, val partCount: Int, var lastUpdateMs: Long) {
        val parts = arrayOfNulls<ByteArray>(partCount)
        var received = 0
        var chunk = 0 // 0 = todavía desconocido
    }

    private val pending = LinkedHashMap<Long, Pending>()
    private var lastDeliveredId = 0L
    private var hasDelivered = false
    private var lastDeliveryMs = 0L

    private var packetsReceived = 0L
    private var packetsInvalid = 0L
    private var packetsDuplicate = 0L
    private var framesCompleted = 0L
    private var framesDropped = 0L
    private var framesStale = 0L
    private var bytesReceived = 0L

    val stats: AssemblerStats
        get() = AssemblerStats(
            packetsReceived, packetsInvalid, packetsDuplicate, framesCompleted, framesDropped, framesStale,
            bytesReceived,
        )

    /** Devuelve el JPEG si este datagrama completó un frame entregable; si no, null. Nunca lanza. */
    fun accept(packet: ByteArray, offset: Int, length: Int, nowMs: Long): ByteArray? {
        packetsReceived++
        if (length > 0) bytesReceived += length
        return try {
            acceptInternal(packet, offset, length, nowMs)
        } catch (e: Exception) {
            packetsInvalid++
            null
        }
    }

    private fun acceptInternal(packet: ByteArray, offset: Int, length: Int, nowMs: Long): ByteArray? {
        expire(nowMs)
        val h = Aec1.parseHeader(packet, offset, length)
        if (h == null || h.frameLength > maxFrameBytes) return invalid()
        val payloadLen = length - Aec1.HEADER_SIZE
        val isLast = h.partIndex == h.partCount - 1

        var frame = pending[h.frameId]
        if (frame != null && (frame.frameLength != h.frameLength || frame.partCount != h.partCount)) {
            pending.remove(h.frameId)
            framesDropped++
            frame = null
        }
        val isNew = frame == null
        val target = frame ?: Pending(h.frameId, h.frameLength, h.partCount, nowMs)

        if (!payloadConsistent(target, h, payloadLen, isLast)) return invalid()
        if (target.parts[h.partIndex] != null) {
            packetsDuplicate++
            return null
        }
        if (isNew) {
            pending[target.id] = target
            while (pending.size > maxPendingFrames) {
                val oldest = pending.keys.first()
                pending.remove(oldest)
                framesDropped++
            }
            if (!pending.containsKey(target.id)) return null
        }
        target.parts[h.partIndex] = packet.copyOfRange(offset + Aec1.HEADER_SIZE, offset + length)
        target.received++
        target.lastUpdateMs = nowMs
        return if (target.received == target.partCount) complete(target, nowMs) else null
    }

    /** Verifica y fija el tamaño de fragmento; false si el payload contradice el frame. */
    private fun payloadConsistent(f: Pending, h: Aec1Header, payloadLen: Int, isLast: Boolean): Boolean {
        if (f.partCount == 1) return payloadLen == f.frameLength
        if (isLast) {
            val rest = f.frameLength - payloadLen
            if (rest <= 0 || rest % (f.partCount - 1) != 0) return false
            val chunk = rest / (f.partCount - 1)
            if (payloadLen > chunk || (f.chunk != 0 && f.chunk != chunk)) return false
            f.chunk = chunk
            return true
        }
        if (f.chunk != 0) return payloadLen == f.chunk
        // Parte no final con chunk desconocido: debe cuadrar con partCount y dejar un resto válido.
        if (payloadLen <= 0 || (f.frameLength + payloadLen - 1) / payloadLen != f.partCount) return false
        f.chunk = payloadLen
        return true
    }

    private fun complete(f: Pending, nowMs: Long): ByteArray? {
        pending.remove(f.id)
        val out = ByteArray(f.frameLength)
        for (i in 0 until f.partCount) {
            val part = f.parts[i] ?: return null
            val start = if (i == f.partCount - 1) f.frameLength - part.size else i * f.chunk
            if (start < 0 || start + part.size > out.size) {
                framesDropped++
                return null
            }
            part.copyInto(out, start)
        }
        if (!deliverable(f.id, nowMs)) {
            framesStale++
            return null
        }
        val diff = if (hasDelivered) (f.id - lastDeliveredId).toInt() else 1
        lastDeliveredId = f.id
        hasDelivered = true
        lastDeliveryMs = nowMs
        framesCompleted++
        // Se descartan pendientes más viejos (y, si la CAM se reinició, los de la numeración anterior).
        val it = pending.values.iterator()
        while (it.hasNext()) {
            val p = it.next()
            val d = (p.id - f.id).toInt()
            if (d < 0 || (diff < -64 && d > 64)) {
                it.remove()
                framesDropped++
            }
        }
        return out
    }

    private fun deliverable(id: Long, nowMs: Long): Boolean {
        if (!hasDelivered) return true
        val diff = (id - lastDeliveredId).toInt()
        return diff > 0 || diff < -64 || nowMs - lastDeliveryMs > 2 * frameTimeoutMs
    }

    private fun invalid(): ByteArray? {
        packetsInvalid++
        return null
    }

    /** Descarta pendientes sin novedades hace más de frameTimeoutMs. */
    fun expire(nowMs: Long) {
        val it = pending.values.iterator()
        while (it.hasNext()) {
            if (nowMs - it.next().lastUpdateMs > frameTimeoutMs) {
                it.remove()
                framesDropped++
            }
        }
    }

    fun reset() {
        pending.clear()
        hasDelivered = false
        lastDeliveredId = 0
        lastDeliveryMs = 0
    }
}
