package ar.proyectofinal.autito.platform

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.util.Log
import ar.proyectofinal.autito.core.tilt.Vec3
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.emptyFlow

/**
 * Gravedad en ejes del dispositivo. TYPE_GRAVITY si existe; si no, TYPE_ACCELEROMETER con filtro pasa-bajos
 * (alpha 0.8). SENSOR_DELAY_GAME. Flujo frío: registra al colectar y desregistra al cancelar.
 */
class TiltSensor(context: Context) {

    private val sensorManager: SensorManager? =
        (context.applicationContext ?: context).getSystemService(SensorManager::class.java)

    private val sensor: Sensor? = sensorManager?.let { findGravitySource(it) }

    /** false si el teléfono no tiene sensor de gravedad ni acelerómetro. */
    val isAvailable: Boolean
        get() = sensor != null

    /**
     * Vector de gravedad (m/s², apunta "hacia arriba": +9.81 en z con el teléfono acostado boca arriba).
     * Conflacionado: si el colector se atrasa recibe la lectura más nueva. Sin sensor (o si el registro falla)
     * termina sin emitir. Los eventos se generan en el hilo principal (looper del SensorManager).
     */
    fun gravity(): Flow<Vec3> {
        val manager = sensorManager
        val source = sensor
        if (manager == null || source == null) return emptyFlow()
        val needsLowPass = source.type == Sensor.TYPE_ACCELEROMETER
        return callbackFlow<Vec3> {
            // Estado propio de cada colección; solo lo toca el hilo que entrega los eventos.
            val filter = if (needsLowPass) LowPassFilter(LOW_PASS_ALPHA) else null
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val values = event.values
                    if (values.size < 3) return
                    val x = values[0]
                    val y = values[1]
                    val z = values[2]
                    // Un NaN envenenaría el filtro para siempre.
                    if (!x.isFinite() || !y.isFinite() || !z.isFinite()) return
                    trySend(filter?.update(x, y, z) ?: Vec3(x, y, z))
                }

                override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
            }
            val registered = try {
                manager.registerListener(listener, source, SensorManager.SENSOR_DELAY_GAME)
            } catch (e: RuntimeException) {
                // Por ejemplo, límite de listeners del proceso alcanzado.
                Log.w(TAG, "No se pudo registrar el sensor ${source.name}", e)
                false
            }
            if (!registered) {
                // Sin registro no habrá eventos: el flujo termina sin emitir.
                close()
            }
            awaitClose { manager.unregisterListener(listener) }
        }.conflate()
    }
}

private const val TAG = "TiltSensor"
private const val LOW_PASS_ALPHA = 0.8f

private fun findGravitySource(manager: SensorManager): Sensor? =
    try {
        manager.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    } catch (e: RuntimeException) {
        Log.w(TAG, "No se pudo consultar los sensores", e)
        null
    }

/** Filtro pasa-bajos exponencial que aísla la gravedad del acelerómetro; se siembra con la primera muestra. */
private class LowPassFilter(private val alpha: Float) {
    private var x = 0f
    private var y = 0f
    private var z = 0f
    private var seeded = false

    fun update(sampleX: Float, sampleY: Float, sampleZ: Float): Vec3 {
        if (seeded) {
            x = alpha * x + (1f - alpha) * sampleX
            y = alpha * y + (1f - alpha) * sampleY
            z = alpha * z + (1f - alpha) * sampleZ
        } else {
            x = sampleX
            y = sampleY
            z = sampleZ
            seeded = true
        }
        return Vec3(x, y, z)
    }
}
