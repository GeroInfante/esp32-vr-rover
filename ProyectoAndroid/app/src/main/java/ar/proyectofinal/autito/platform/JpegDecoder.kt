package ar.proyectofinal.autito.platform

import android.graphics.Bitmap
import android.graphics.BitmapFactory

/** Decodifica los JPEG de la cámara. Usa CPU: llamarlo fuera del hilo principal (p. ej. en Dispatchers.Default). */
object JpegDecoder {

    /** Un JPEG mínimo trae SOI (FF D8) y EOI (FF D9). */
    private const val MIN_JPEG_SIZE = 4

    /** null si no empieza con FF D8 o si BitmapFactory falla. Llama prepareToDraw() para adelantar la subida a GPU. */
    fun decode(jpeg: ByteArray): Bitmap? {
        if (jpeg.size < MIN_JPEG_SIZE) return null
        if ((jpeg[0].toInt() and 0xFF) != 0xFF || (jpeg[1].toInt() and 0xFF) != 0xD8) return null
        val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        return try {
            BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, options)?.also { it.prepareToDraw() }
        } catch (e: Exception) {
            null
        } catch (e: OutOfMemoryError) {
            // Un frame perdido es preferible a cerrar la app; el próximo frame reintenta.
            null
        }
    }
}
