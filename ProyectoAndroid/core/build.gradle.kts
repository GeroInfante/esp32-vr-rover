import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Módulo Kotlin/JVM puro (sin android.* ni androidx.*): protocolo de control, giroscopio y video.
// Se compila y se testea en la JVM; :app lo consume como una dependencia más.
plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    // La API pública expone CoroutineScope, Flow y StateFlow.
    api(libs.kotlinx.coroutines.core)
    // OkHttp queda oculto dentro de ControlLink (no aparece en la API pública).
    implementation(libs.okhttp)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

tasks.test {
    useJUnit()
}
