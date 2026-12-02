// Raíz: solo declara los plugins; cada módulo aplica los suyos.
// AGP 9 trae Kotlin integrado (no se usa org.jetbrains.kotlin.android). Declarar acá los plugins de
// Kotlin 2.4.21 deja una única versión de KGP en el classpath para :app (Kotlin integrado) y :core.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.jvm) apply false
}
