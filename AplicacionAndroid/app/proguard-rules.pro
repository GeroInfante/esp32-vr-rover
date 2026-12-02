# Reglas de R8 propias de la app.
#
# La minificación está desactivada en release (isMinifyEnabled = false): este archivo solo aplica si
# se la activa. La app no usa reflexión ni serialización por reflexión (el JSON de control se arma a
# mano en :core), y OkHttp, kotlinx.coroutines y AndroidX ya traen sus propias reglas de consumidor
# dentro de sus artefactos, así que no hace falta repetirlas acá.

# Conservar archivo y número de línea en los stack traces para poder depurar fallas reportadas.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
