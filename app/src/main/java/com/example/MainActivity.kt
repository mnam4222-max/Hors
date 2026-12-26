package com.example

import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.AppScreen
import com.example.game.GraphicsQuality
import com.example.ui.GameViewModel
import com.example.ui.components.SettingsDialog
import com.example.ui.screens.GameScreen
import com.example.ui.screens.GarageScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.SpeedLightningTheme

class MainActivity : ComponentActivity() {

    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
        )

        // Immediately request highest supported resolution & refresh rate (90Hz / 120Hz / 144Hz)
        applyDisplayRefreshRate(GraphicsQuality.ULTRA_HD)

        setContent {
            SpeedLightningTheme {
                // Ensure consistent Arabic RTL layout direction across the entire app UI
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val state by viewModel.uiState.collectAsStateWithLifecycle()
                    val frameTick by viewModel.canvasFrameTick

                    LaunchedEffect(state.graphicsQuality) {
                        applyDisplayRefreshRate(state.graphicsQuality)
                    }

                    when (state.screen) {
                        AppScreen.HOME -> {
                            HomeScreen(
                                state = state,
                                onPlayClick = viewModel::startGame,
                                onGarageClick = viewModel::openGarage,
                                onSettingsClick = viewModel::openSettings,
                            )
                        }
                        AppScreen.GARAGE -> {
                            GarageScreen(
                                state = state,
                                onSelectOrBuyCar = viewModel::selectOrBuyCar,
                                onSelectTrack = viewModel::selectTrack,
                                onBack = viewModel::goHome,
                            )
                        }
                        AppScreen.PLAYING -> {
                            GameScreen(
                                engine = viewModel.engine,
                                frameTick = frameTick,
                                state = state,
                                onStepFrame = viewModel::stepFrame,
                                onDragSteer = viewModel::onDragSteer,
                                onSteerLeft = viewModel::setSteerLeft,
                                onSteerRight = viewModel::setSteerRight,
                                onKeySteerLeft = viewModel::setKeySteerLeft,
                                onKeySteerRight = viewModel::setKeySteerRight,
                                onActivateNitro = viewModel::triggerNitro,
                                onPause = viewModel::pauseGame,
                                onResume = viewModel::resumeGame,
                                onRestart = viewModel::startGame,
                                onHome = viewModel::goHome,
                            )
                        }
                    }

                    if (state.showSettings) {
                        SettingsDialog(
                            controlMode = state.controlMode,
                            graphicsQuality = state.graphicsQuality,
                            showFps = state.showFps,
                            soundEnabled = state.soundEnabled,
                            hapticsEnabled = state.hapticsEnabled,
                            onControlModeChange = viewModel::setControlMode,
                            onGraphicsQualityChange = viewModel::setGraphicsQuality,
                            onShowFpsChange = viewModel::setShowFps,
                            onSoundChange = viewModel::setSoundEnabled,
                            onHapticsChange = viewModel::setHapticsEnabled,
                            onDismiss = viewModel::closeSettings,
                        )
                    }
                }
            }
        }
    }

    /**
     * Requests the highest native physical resolution + highest supported refresh rate
     * (e.g., 90Hz / 120Hz / 144Hz) from DisplayManager depending on selected quality mode.
     */
    private fun applyDisplayRefreshRate(quality: GraphicsQuality) {
        val displayManager = getSystemService(DisplayManager::class.java) ?: return
        val display = displayManager.getDisplay(Display.DEFAULT_DISPLAY) ?: return
        val modes = display.supportedModes
        if (modes.isEmpty()) return

        val maxPixels = modes.maxOf { it.physicalWidth.toLong() * it.physicalHeight.toLong() }
        val nativeModes = modes.filter {
            it.physicalWidth.toLong() * it.physicalHeight.toLong() == maxPixels
        }.ifEmpty { modes.toList() }

        val targetMode = when (quality) {
            GraphicsQuality.BALANCED -> nativeModes.minByOrNull { kotlin.math.abs(it.refreshRate - 60f) }
            GraphicsQuality.ULTRA_HD, GraphicsQuality.HIGH_FPS -> nativeModes.maxByOrNull { it.refreshRate }
        } ?: return

        val params = window.attributes
        params.preferredDisplayModeId = targetMode.modeId
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            params.preferredRefreshRate = targetMode.refreshRate
        }
        window.attributes = params
    }

    override fun onPause() {
        super.onPause()
        viewModel.pauseGame()
    }
}
