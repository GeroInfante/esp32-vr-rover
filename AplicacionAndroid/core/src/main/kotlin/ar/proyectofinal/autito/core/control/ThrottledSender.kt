package ar.proyectofinal.autito.core.control

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Limita la frecuencia de envío y garantiza que el ÚLTIMO valor ofrecido siempre salga (envío diferido
 * al cerrar la ventana). Pensado para usarse desde un solo hilo; el envío diferido corre en [scope].
 */
class ThrottledSender(
    private val scope: CoroutineScope,
    private val intervalMs: Long = 80,
    private val clockMs: () -> Long = { System.nanoTime() / 1_000_000 },
    private val send: (String) -> Unit,
) {
    private var lastSentAtMs: Long? = null
    private var pending: String? = null
    private var deferredJob: Job? = null

    fun offer(message: String, force: Boolean = false) {
        if (force) {
            cancelPending()
            emit(message)
            return
        }
        val now = clockMs()
        val last = lastSentAtMs
        if (last == null || now - last >= intervalMs) {
            cancelPending()
            emit(message)
            return
        }
        pending = message
        if (deferredJob?.isActive != true) {
            val wait = (intervalMs - (now - last)).coerceAtLeast(0)
            deferredJob = scope.launch {
                delay(wait)
                val next = pending
                pending = null
                deferredJob = null
                if (next != null) emit(next)
            }
        }
    }

    /** Descarta el mensaje pendiente y el envío diferido. */
    fun cancelPending() {
        pending = null
        deferredJob?.cancel()
        deferredJob = null
    }

    private fun emit(message: String) {
        lastSentAtMs = clockMs()
        send(message)
    }
}
