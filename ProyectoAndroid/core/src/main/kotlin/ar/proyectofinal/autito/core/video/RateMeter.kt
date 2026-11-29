package ar.proyectofinal.autito.core.video

/** Ritmo en ventana deslizante (por defecto 2 s). No es thread-safe: usar desde un solo hilo. */
class RateMeter(private val windowMs: Long = 2_000) {
    private val times = ArrayDeque<Long>()
    private val sizes = ArrayDeque<Int>()
    private var bytesInWindow = 0L

    fun record(nowMs: Long, bytes: Int = 0) {
        times.addLast(nowMs)
        sizes.addLast(bytes)
        bytesInWindow += bytes
        trim(nowMs)
    }

    fun eventsPerSecond(nowMs: Long): Float {
        trim(nowMs)
        return times.size * 1000f / windowMs
    }

    fun kilobitsPerSecond(nowMs: Long): Float {
        trim(nowMs)
        return bytesInWindow * 8f / windowMs // bits/ms == kbit/s
    }

    fun reset() {
        times.clear()
        sizes.clear()
        bytesInWindow = 0
    }

    private fun trim(nowMs: Long) {
        while (times.isNotEmpty() && nowMs - times.first() >= windowMs) {
            times.removeFirst()
            bytesInWindow -= sizes.removeFirst()
        }
    }
}
