package ar.proyectofinal.autito.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.proyectofinal.autito.core.control.DriveMode
import ar.proyectofinal.autito.ui.theme.AutitoColors
import ar.proyectofinal.autito.ui.theme.AutitoFonts

@Composable
fun DriveScreen(viewModel: AutitoViewModel, onOpenWifiSettings: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val frame = viewModel.frame.collectAsStateWithLifecycle()

    Box(Modifier.fillMaxSize().background(AutitoColors.Background)) {
        VideoView(frame, Modifier.fillMaxSize())

        if (state.video.status != CameraStatus.LIVE) {
            VideoPlaceholder(state.video, Modifier.align(Alignment.Center))
        }

        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(8.dp),
        ) {
            TopBar(state, viewModel, onOpenWifiSettings, Modifier.fillMaxWidth())

            Row(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp)) {
                // Columna izquierda
                Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                    GearSelector(state.gear, viewModel::setGear)
                    when (state.mode) {
                        DriveMode.BUTTONS -> SteerButtons(viewModel::onDirection)
                        DriveMode.GYROSCOPE -> GyroPanel(state, viewModel)
                        DriveMode.JOYSTICK -> BarsPanel(viewModel)
                    }
                }
                Box(Modifier.weight(1f))
                // Columna derecha
                Column(
                    Modifier.fillMaxHeight(),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    when (state.mode) {
                        DriveMode.BUTTONS -> PedalButtons(viewModel::onDirection)
                        DriveMode.JOYSTICK -> Joystick(viewModel::onJoystickMove, viewModel::onJoystickRelease)
                        DriveMode.GYROSCOPE -> BarsPanel(viewModel)
                    }
                }
            }

            HudLine(state, viewModel, Modifier.align(Alignment.CenterHorizontally))
        }

        if (state.showSettings) {
            SettingsDialog(state, viewModel)
        }
    }
}

@Composable
private fun VideoPlaceholder(video: VideoUiState, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .widthIn(max = 340.dp)
            .clip(shape)
            .background(AutitoColors.Panel)
            .border(1.dp, AutitoColors.LineBright, shape)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            video.title.uppercase(),
            color = if (video.status == CameraStatus.OFFLINE || video.status == CameraStatus.SENSOR_ERROR) {
                AutitoColors.Red
            } else {
                AutitoColors.Accent
            },
            fontSize = 16.sp,
            fontWeight = FontWeight.Black,
            fontFamily = AutitoFonts.Display,
            textAlign = TextAlign.Center,
        )
        Text(
            video.message,
            color = AutitoColors.Muted,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
    }
}
