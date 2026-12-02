package ar.proyectofinal.autito.core.tilt

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class TiltMathTest {
    private val g = 9.81f

    @Test
    fun rotation1RollIsPlus30() {
        val a = 30.0 * PI / 180.0
        val device = Vec3((g * cos(a)).toFloat(), (g * sin(a)).toFloat(), 0f)
        val posture = TiltMath.posture(TiltMath.toScreenAxes(device, 1))
        assertEquals(30f, posture.rollDeg, 0.01f)
    }

    @Test
    fun flatIsPitch90() {
        assertEquals(90f, TiltMath.posture(Vec3(0f, 0f, g)).pitchDeg, 0.01f)
    }

    @Test
    fun forwardTiltGivesNegativeBeta() {
        val reading = TiltMath.toFirmware(current = Posture(60f, 0f), zero = Posture(40f, 0f))
        assertEquals(-20f, reading.beta, 0.001f)
    }

    @Test
    fun rightRollGivesPositiveGamma() {
        assertEquals(10f, TiltMath.toFirmware(Posture(0f, 15f), Posture(0f, 5f)).gamma, 0.001f)
    }

    @Test
    fun wrap() {
        assertEquals(-170f, TiltMath.wrapDegrees(190f), 0.001f)
        assertEquals(-180f, TiltMath.wrapDegrees(180f), 0.001f)
        assertEquals(170f, TiltMath.wrapDegrees(-190f), 0.001f)
    }
}
