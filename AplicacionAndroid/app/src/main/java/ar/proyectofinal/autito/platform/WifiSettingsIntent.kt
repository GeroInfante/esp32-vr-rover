package ar.proyectofinal.autito.platform

import android.content.Intent
import android.os.Build
import android.provider.Settings

/**
 * Intent para elegir el Wi-Fi del auto: panel flotante de Wi-Fi (Settings.Panel.ACTION_WIFI) en API 29+, donde las
 * apps ya no pueden conectarse solas a una red; antes, la pantalla de ajustes de Wi-Fi. Quien lo lance debe capturar
 * ActivityNotFoundException (algunos equipos no traen el panel) y, en ese caso, probar con
 * Settings.ACTION_WIFI_SETTINGS.
 */
object WifiSettingsIntent {
    fun create(): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_WIFI)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }
}
