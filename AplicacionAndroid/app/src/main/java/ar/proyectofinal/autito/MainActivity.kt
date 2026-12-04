package ar.proyectofinal.autito

import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import ar.proyectofinal.autito.platform.WifiSettingsIntent
import ar.proyectofinal.autito.ui.AutitoViewModel
import ar.proyectofinal.autito.ui.DriveScreen
import ar.proyectofinal.autito.ui.theme.AutitoTheme

/** Única pantalla: manejo en horizontal, pantalla completa inmersiva y siempre encendida. */
class MainActivity : ComponentActivity() {

    private val viewModel: AutitoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // La app siempre es oscura: íconos claros en las barras aunque el sistema esté en modo claro.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()
        setContent {
            AutitoTheme {
                DriveScreen(
                    viewModel = viewModel,
                    onOpenWifiSettings = { runCatching { startActivity(WifiSettingsIntent.create()) } },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onForeground()
    }

    override fun onStop() {
        super.onStop()
        // En una rotación el ViewModel sobrevive: no se corta el enlace ni el video.
        if (!isChangingConfigurations) viewModel.onBackground()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            // Las barras pueden haber aparecido con un gesto: se vuelven a ocultar.
            hideSystemBars()
        } else {
            viewModel.onFocusLost()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val consumed = when (event.action) {
            KeyEvent.ACTION_DOWN -> viewModel.onHardwareKey(event.keyCode, true, event.repeatCount)
            KeyEvent.ACTION_UP -> viewModel.onHardwareKey(event.keyCode, false, 0)
            else -> false
        }
        return consumed || super.dispatchKeyEvent(event)
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
