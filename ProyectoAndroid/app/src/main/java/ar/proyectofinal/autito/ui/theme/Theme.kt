package ar.proyectofinal.autito.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

/** Paleta de la web de control (variables CSS de web_page.cpp): fondo casi negro, lima y rojo. */
object AutitoColors {
    val Background = Color(0xFF0A0D0B)
    val Panel = Color(0xFF151916)
    val PanelTranslucent = Color(0xCC0C0F0D)
    val Line = Color(0xFF343B34)
    val LineBright = Color(0xFF535D49)
    val Ink = Color(0xFFF0F1E8)
    val Muted = Color(0xFF9AA196)
    val Accent = Color(0xFFD7ED38)
    val OnAccent = Color(0xFF14170B)
    val Green = Color(0xFFB9E53B)
    val Red = Color(0xFFF05239)
}

/** Tipografías del sistema: monoespaciada para el HUD y las tramas, sans para los títulos. */
object AutitoFonts {
    val Mono: FontFamily = FontFamily.Monospace
    val Display: FontFamily = FontFamily.SansSerif
}

// Tonos auxiliares para los roles de Material 3 que la paleta no nombra. Sin ellos, diálogos,
// campos de texto, divisores y botones tonales tomarían los violetas del esquema oscuro base.
private val AccentContainer = Color(0xFF272C11)   // lima al 14 % sobre el fondo (chips de la web)
private val AccentInverse = Color(0xFF5A6600)     // lima oscuro, legible sobre Ink
private val NeutralContainer = Color(0xFF2C3329)  // botón con :hover en la web
private val GreenContainer = Color(0xFF263011)
private val RedContainer = Color(0xFF4A1D15)
private val RedSoft = Color(0xFFFFB8AD)           // texto del estado de error en la web
private val ContainerLowest = Color(0xFF080A08)   // fondo del video en la web
private val ContainerLow = Color(0xFF101411)      // lecturas e instrucciones
private val ContainerHigh = Color(0xFF1D221D)     // pista de las barras TRAC/DIR
private val ContainerHighest = Color(0xFF222722)  // botones de la web
private val OutlineSubtle = Color(0xFF282E28)     // bordes suaves de los paneles

private val AutitoColorScheme = darkColorScheme(
    primary = AutitoColors.Accent,
    onPrimary = AutitoColors.OnAccent,
    primaryContainer = AccentContainer,
    onPrimaryContainer = AutitoColors.Accent,
    inversePrimary = AccentInverse,
    secondary = AutitoColors.Red,
    onSecondary = AutitoColors.Ink,
    secondaryContainer = NeutralContainer,
    onSecondaryContainer = AutitoColors.Ink,
    tertiary = AutitoColors.Green,
    onTertiary = AutitoColors.OnAccent,
    tertiaryContainer = GreenContainer,
    onTertiaryContainer = AutitoColors.Green,
    background = AutitoColors.Background,
    onBackground = AutitoColors.Ink,
    surface = AutitoColors.Panel,
    onSurface = AutitoColors.Ink,
    surfaceVariant = AutitoColors.Panel,
    onSurfaceVariant = AutitoColors.Muted,
    inverseSurface = AutitoColors.Ink,
    inverseOnSurface = AutitoColors.Panel,
    error = AutitoColors.Red,
    onError = AutitoColors.Ink,
    errorContainer = RedContainer,
    onErrorContainer = RedSoft,
    outline = AutitoColors.Line,
    outlineVariant = OutlineSubtle,
    surfaceBright = NeutralContainer,
    surfaceContainer = AutitoColors.Panel,
    surfaceContainerHigh = ContainerHigh,
    surfaceContainerHighest = ContainerHighest,
    surfaceContainerLow = ContainerLow,
    surfaceContainerLowest = ContainerLowest,
    surfaceDim = AutitoColors.Background,
)

private val AutitoTypography = Typography()

/**
 * Tema de la app: siempre oscuro, con el mismo look que la web servida por la ESP32-CAM.
 * Además deja Ink como color de contenido por defecto, para que un Text dibujado fuera de un
 * Surface (por ejemplo, sobre el video) no salga negro sobre el fondo oscuro.
 */
@Composable
fun AutitoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AutitoColorScheme,
        typography = AutitoTypography,
    ) {
        CompositionLocalProvider(LocalContentColor provides AutitoColors.Ink, content = content)
    }
}
