package ar.proyectofinal.autito.platform

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import android.util.Log

/**
 * WifiLock de baja latencia (WIFI_MODE_FULL_LOW_LATENCY en API 29+, WIFI_MODE_FULL_HIGH_PERF antes) mientras se maneja:
 * evita el ahorro de energía del Wi-Fi, que agrega latencia y ráfagas al control y al video.
 * Sin conteo de referencias: acquire() y release() son idempotentes. Tomarlo requiere el permiso WAKE_LOCK; si falta
 * (o el sistema lo rechaza) se sigue sin el lock.
 */
class LowLatencyWifiLock(context: Context) {

    private val lock = Any()
    private val wifiLock: WifiManager.WifiLock? = createWifiLock(context.applicationContext ?: context)

    fun acquire() {
        synchronized(lock) {
            val target = wifiLock ?: return
            if (target.isHeld) return
            try {
                target.acquire()
            } catch (e: RuntimeException) {
                Log.w(TAG, "No se pudo tomar el WifiLock", e)
            }
        }
    }

    fun release() {
        synchronized(lock) {
            val target = wifiLock ?: return
            if (!target.isHeld) return
            try {
                target.release()
            } catch (e: RuntimeException) {
                Log.w(TAG, "No se pudo soltar el WifiLock", e)
            }
        }
    }
}

private const val TAG = "LowLatencyWifiLock"
private const val LOCK_TAG = "ControlAutito:control"

/** El WifiManager sale del contexto de aplicación (desde un contexto de Activity pierde memoria en APIs viejas). */
private fun createWifiLock(appContext: Context): WifiManager.WifiLock? {
    val wifiManager = appContext.getSystemService(WifiManager::class.java) ?: return null
    val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        WifiManager.WIFI_MODE_FULL_LOW_LATENCY
    } else {
        legacyHighPerfMode()
    }
    return try {
        wifiManager.createWifiLock(mode, LOCK_TAG).apply { setReferenceCounted(false) }
    } catch (e: RuntimeException) {
        Log.w(TAG, "No se pudo crear el WifiLock", e)
        null
    }
}

/** Antes de API 29 no existe el modo de baja latencia; HIGH_PERF es obsoleto (sin efecto) recién desde API 34. */
@Suppress("DEPRECATION")
private fun legacyHighPerfMode(): Int = WifiManager.WIFI_MODE_FULL_HIGH_PERF
