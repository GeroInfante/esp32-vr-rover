package ar.proyectofinal.autito.platform

import android.content.Context
import android.content.SharedPreferences
import ar.proyectofinal.autito.core.config.AppSettings
import ar.proyectofinal.autito.core.config.VideoTransport
import ar.proyectofinal.autito.core.control.DriveMode

/**
 * Ajustes persistentes en SharedPreferences "autito_settings" (privadas de la app). La lectura es tolerante: un valor
 * ausente, de otro tipo, fuera de rango o con un nombre de enum desconocido se reemplaza por su valor por defecto.
 * Las escrituras son asíncronas (apply()).
 */
class SettingsStore(context: Context) {

    private val preferences: SharedPreferences =
        (context.applicationContext ?: context).getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    /** Ajustes guardados. Siempre pasan [AppSettings.validate]; si no, se devuelven los de fábrica. */
    fun load(): AppSettings {
        val defaults = AppSettings()
        val host = readString(KEY_HOST)
            ?.trim()
            ?.takeIf { defaults.copy(host = it).validate() == null }
            ?: defaults.host
        val settings = AppSettings(
            host = host,
            controlPort = readPort(KEY_CONTROL_PORT, defaults.controlPort),
            videoUdpPort = readPort(KEY_VIDEO_UDP_PORT, defaults.videoUdpPort),
            cameraHttpPort = readPort(KEY_CAMERA_HTTP_PORT, defaults.cameraHttpPort),
            videoTransport = readEnum(KEY_VIDEO_TRANSPORT, VideoTransport.entries, defaults.videoTransport),
        )
        return if (settings.validate() == null) settings else defaults
    }

    fun save(settings: AppSettings) {
        preferences.edit()
            .putString(KEY_HOST, settings.host)
            .putInt(KEY_CONTROL_PORT, settings.controlPort)
            .putInt(KEY_VIDEO_UDP_PORT, settings.videoUdpPort)
            .putInt(KEY_CAMERA_HTTP_PORT, settings.cameraHttpPort)
            .putString(KEY_VIDEO_TRANSPORT, settings.videoTransport.name)
            .apply()
    }

    /** Último modo de manejo elegido; por defecto JOYSTICK. */
    fun loadMode(): DriveMode = readEnum(KEY_DRIVE_MODE, DriveMode.entries, DriveMode.JOYSTICK)

    fun saveMode(mode: DriveMode) {
        preferences.edit()
            .putString(KEY_DRIVE_MODE, mode.name)
            .apply()
    }

    /** null si no existe o si quedó guardado con otro tipo. */
    private fun readString(key: String): String? =
        try {
            preferences.getString(key, null)
        } catch (e: ClassCastException) {
            null
        }

    private fun readPort(key: String, default: Int): Int {
        val value = try {
            preferences.getInt(key, default)
        } catch (e: ClassCastException) {
            return default
        }
        return if (value in PORT_RANGE) value else default
    }

    /** Los enums se guardan por name (estable); un nombre desconocido vuelve al valor por defecto. */
    private fun <T : Enum<T>> readEnum(key: String, values: List<T>, default: T): T {
        val name = readString(key) ?: return default
        return values.firstOrNull { it.name == name } ?: default
    }

    private companion object {
        const val PREFERENCES_NAME = "autito_settings"
        const val KEY_HOST = "host"
        const val KEY_CONTROL_PORT = "control_port"
        const val KEY_VIDEO_UDP_PORT = "video_udp_port"
        const val KEY_CAMERA_HTTP_PORT = "camera_http_port"
        const val KEY_VIDEO_TRANSPORT = "video_transport"
        const val KEY_DRIVE_MODE = "drive_mode"
        val PORT_RANGE = 1..65535
    }
}
