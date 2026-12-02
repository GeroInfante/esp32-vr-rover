package ar.proyectofinal.autito.core.control

/** Modo de manejo; [driverId] es el id del driver en el firmware. */
enum class DriveMode(val driverId: String, val label: String) {
    GYROSCOPE("gyroscope", "Giroscopio"),
    JOYSTICK("joystick", "Joystick"),
    BUTTONS("wasd", "Botones");

    companion object {
        fun fromDriverId(id: String?): DriveMode? = entries.firstOrNull { it.driverId == id }
    }
}

/** Marcha: D (adelante) o R (reversa). */
enum class Gear(val code: String, val label: String) {
    DRIVE("D", "Adelante"),
    REVERSE("R", "Reversa"),
}

enum class Direction { FORWARD, BACKWARD, LEFT, RIGHT }

/** Estado de los botones direccionales (driver wasd). */
data class KeyState(
    val forward: Boolean = false,
    val backward: Boolean = false,
    val left: Boolean = false,
    val right: Boolean = false,
) {
    val isNeutral: Boolean get() = !forward && !backward && !left && !right

    fun with(direction: Direction, pressed: Boolean): KeyState = when (direction) {
        Direction.FORWARD -> copy(forward = pressed)
        Direction.BACKWARD -> copy(backward = pressed)
        Direction.LEFT -> copy(left = pressed)
        Direction.RIGHT -> copy(right = pressed)
    }

    companion object {
        val NEUTRAL = KeyState()
    }
}
