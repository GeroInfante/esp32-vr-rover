package ar.proyectofinal.autito.core.control

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class ControlMessagesTest {
    @Test
    fun exactFrames() {
        assertEquals("""{"type":"select","driver":"joystick"}""", ControlMessages.select(DriveMode.JOYSTICK))
        assertEquals(
            """{"type":"control","data":{"beta":-12.500,"gamma":3.000}}""",
            ControlMessages.gyroscope(-12.5f, 3f),
        )
        assertEquals(
            """{"type":"control","data":{"x":0.120,"y":-0.500}}""",
            ControlMessages.joystick(0.12f, -0.5f),
        )
        assertEquals(
            """{"type":"control","data":{"forward":true,"backward":false,"left":false,"right":false}}""",
            ControlMessages.keys(KeyState(forward = true)),
        )
        assertEquals("""{"type":"control","data":{"gear":"R"}}""", ControlMessages.gear(Gear.REVERSE))
        assertEquals(
            """{"type":"control","data":{"x":0.000,"y":0.000}}""",
            ControlMessages.neutral(DriveMode.JOYSTICK),
        )
    }

    @Test
    fun joystickIsClamped() {
        assertEquals("""{"type":"control","data":{"x":1.000,"y":-1.000}}""", ControlMessages.joystick(5f, -5f))
    }

    @Test
    fun numberIgnoresLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("es-AR"))
            assertEquals("1.500", ControlMessages.number(1.5f))
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun negativeZeroAndNonFinite() {
        assertEquals("0.000", ControlMessages.number(-0f))
        assertEquals("0.000", ControlMessages.number(-0.0001f))
        assertEquals("0.000", ControlMessages.number(Float.NaN))
        assertEquals("0.000", ControlMessages.number(Float.POSITIVE_INFINITY))
    }
}
