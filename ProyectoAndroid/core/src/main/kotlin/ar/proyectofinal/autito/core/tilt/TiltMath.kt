package ar.proyectofinal.autito.core.tilt

import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.hypot

data class Vec3(val x: Float, val y: Float, val z: Float)

/** Postura en grados: pitch 0 = pantalla vertical, +90 = acostado boca arriba; roll + = derecha. */
data class Posture(val pitchDeg: Float, val rollDeg: Float)

/** Lo que espera el driver "gyroscope" del firmware. */
data class GyroReading(val beta: Float, val gamma: Float)

object TiltMath {
    /** Ejes del dispositivo → ejes de pantalla según la rotación (0..3 = ROTATION_0/90/180/270). */
    fun toScreenAxes(device: Vec3, rotation: Int): Vec3 = when (rotation) {
        1 -> Vec3(-device.y, device.x, device.z)
        2 -> Vec3(-device.x, -device.y, device.z)
        3 -> Vec3(device.y, -device.x, device.z)
        else -> device
    }

    /** Pitch y roll a partir del vector de gravedad en ejes de pantalla. Nulo/no finito → (0, 0). */
    fun posture(screenGravity: Vec3): Posture {
        val (x, y, z) = screenGravity
        if (!x.isFinite() || !y.isFinite() || !z.isFinite() || (x == 0f && y == 0f && z == 0f)) {
            return Posture(0f, 0f)
        }
        val pitch = Math.toDegrees(atan2(z.toDouble(), y.toDouble())).toFloat()
        val roll = Math.toDegrees(atan2(-x.toDouble(), hypot(y.toDouble(), z.toDouble()))).toFloat()
        return Posture(pitch, roll)
    }

    /** Envuelve a [-180, 180). */
    fun wrapDegrees(deg: Float): Float {
        if (!deg.isFinite()) return 0f
        val wrapped = deg - 360f * floor((deg + 180f) / 360f)
        // Por redondeo en Float podría quedar exactamente en 180.
        return if (wrapped >= 180f) -180f else wrapped
    }

    /** Relativo al cero: beta = -wrap(pitch - pitch0); gamma = wrap(roll - roll0). */
    fun toFirmware(current: Posture, zero: Posture): GyroReading {
        val beta = -wrapDegrees(current.pitchDeg - zero.pitchDeg)
        val gamma = wrapDegrees(current.rollDeg - zero.rollDeg)
        return GyroReading(beta + 0f, gamma + 0f)
    }
}
