package ar.proyectofinal.autito.core.control

import java.util.Locale

/** Tramas JSON compactas, idénticas a las de la web. */
object ControlMessages {
    fun select(mode: DriveMode): String = """{"type":"select","driver":"${mode.driverId}"}"""

    fun gyroscope(beta: Float, gamma: Float): String =
        control("""{"beta":${number(beta)},"gamma":${number(gamma)}}""")

    fun joystick(x: Float, y: Float): String =
        control("""{"x":${number(clampUnit(x))},"y":${number(clampUnit(y))}}""")

    fun keys(state: KeyState): String = control(
        """{"forward":${state.forward},"backward":${state.backward},"left":${state.left},"right":${state.right}}""",
    )

    fun gear(gear: Gear): String = control("""{"gear":"${gear.code}"}""")

    fun neutral(mode: DriveMode): String = when (mode) {
        DriveMode.GYROSCOPE -> gyroscope(0f, 0f)
        DriveMode.JOYSTICK -> joystick(0f, 0f)
        DriveMode.BUTTONS -> keys(KeyState.NEUTRAL)
    }

    /** Número con 3 decimales y punto, sin importar el Locale. No finito o -0 → "0.000". */
    fun number(value: Float): String {
        if (!value.isFinite()) return "0.000"
        val text = String.format(Locale.ROOT, "%.3f", value)
        return if (text == "-0.000") "0.000" else text
    }

    private fun control(data: String): String = """{"type":"control","data":$data}"""

    private fun clampUnit(v: Float): Float = if (v.isFinite()) v.coerceIn(-1f, 1f) else 0f
}
