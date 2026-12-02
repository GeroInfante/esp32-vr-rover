package ar.proyectofinal.autito.platform

import android.content.Context
import android.hardware.display.DisplayManager
import android.util.Log
import android.view.Display
import android.view.Surface

/**
 * Rotación actual (Surface.ROTATION_0/90/180/270) del display por defecto, vía DisplayManager: no necesita una Activity
 * y funciona con el contexto de aplicación. Barato de llamar en cada evento del sensor.
 */
class DisplayRotation(context: Context) {

    private val displayManager: DisplayManager? =
        (context.applicationContext ?: context).getSystemService(DisplayManager::class.java)

    fun current(): Int {
        val rotation = try {
            displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
        } catch (e: RuntimeException) {
            Log.w(TAG, "No se pudo leer la rotación del display", e)
            null
        }
        return rotation?.takeIf { it in Surface.ROTATION_0..Surface.ROTATION_270 } ?: Surface.ROTATION_0
    }
}

private const val TAG = "DisplayRotation"
