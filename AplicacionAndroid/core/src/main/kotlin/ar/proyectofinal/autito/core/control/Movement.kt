package ar.proyectofinal.autito.core.control

import ar.proyectofinal.autito.core.tilt.GyroReading
import kotlin.math.hypot

/** Valores [-1,1] para las barras TRAC/DIR. */
data class MovementBars(val drive: Float = 0f, val steer: Float = 0f)

/** Cálculo de las barras de movimiento (igual que updateBars() de la web). */
object Movement {
    const val FIRMWARE_TILT_RANGE_DEG = 45f

    /** forwardInput: + acelerador, - freno. Freno → 0; en REVERSE el acelerador se muestra negativo. */
    fun bars(forwardInput: Float, sideInput: Float, gear: Gear): MovementBars {
        val throttle = clamp(forwardInput).coerceAtLeast(0f)
        val drive = if (gear == Gear.REVERSE) -throttle else throttle
        return MovementBars(drive = drive + 0f, steer = clamp(sideInput) + 0f)
    }

    fun fromJoystick(x: Float, y: Float, gear: Gear): MovementBars = bars(-y, x, gear)

    fun fromKeys(keys: KeyState, gear: Gear): MovementBars =
        bars(
            (if (keys.forward) 1f else 0f) - (if (keys.backward) 1f else 0f),
            (if (keys.right) 1f else 0f) - (if (keys.left) 1f else 0f),
            gear,
        )

    fun fromGyro(reading: GyroReading, gear: Gear): MovementBars =
        bars(
            clamp(-reading.beta / FIRMWARE_TILT_RANGE_DEG),
            clamp(reading.gamma / FIRMWARE_TILT_RANGE_DEG),
            gear,
        )

    /** Recorta (x,y) al círculo unitario: si |v| > 1 se normaliza. */
    fun clampToUnitCircle(x: Float, y: Float): Pair<Float, Float> {
        if (!x.isFinite() || !y.isFinite()) return Pair(0f, 0f)
        val length = hypot(x, y)
        return if (length > 1f) Pair(x / length, y / length) else Pair(x, y)
    }

    private fun clamp(v: Float): Float = if (v.isFinite()) v.coerceIn(-1f, 1f) else 0f
}
