package ar.proyectofinal.autito.core.video

import kotlinx.coroutines.flow.Flow

/**
 * Fuente de video: flujo frío. Al colectar inicia la recepción; al cancelar libera todo. Los errores transitorios
 * se reintentan solos y se informan con [VideoEvent.Problem]; el Flow no termina salvo por cancelación.
 */
interface VideoSource {
    fun events(): Flow<VideoEvent>
}

sealed interface VideoEvent {
    /** Un JPEG completo. [receivedAtMs] es un reloj monotónico en milisegundos. */
    class Frame(val jpeg: ByteArray, val receivedAtMs: Long) : VideoEvent

    /** Contadores acumulados, ~1 vez por segundo. */
    data class Stats(val packets: Long, val framesCompleted: Long, val framesDropped: Long, val bytes: Long) : VideoEvent

    data class Problem(val message: String) : VideoEvent
}

/** Reloj monotónico en milisegundos para las fuentes de video. */
internal fun monotonicMs(): Long = System.nanoTime() / 1_000_000
