package com.example.ui

import android.app.Application
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.mutableLongStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GamePreferencesRepository
import com.example.game.AppScreen
import com.example.game.CarId
import com.example.game.ControlMode
import com.example.game.GameEngine
import com.example.game.GameEvent
import com.example.game.GamePhase
import com.example.game.GameUiState
import com.example.game.GraphicsQuality
import com.example.game.SoundManager
import com.example.game.TrackId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = GamePreferencesRepository(application.applicationContext)
    private val soundManager = SoundManager()
    val engine = GameEngine()

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        application.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        application.getSystemService(Vibrator::class.java)
    }

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    // Observable frame counter specifically for lightweight Canvas redraws without re-composing full HUD tree
    val canvasFrameTick = mutableLongStateOf(0L)

    private var savedRunResult = false
    private var hudSyncAccum = 0f
    private var fpsFrameCount = 0
    private var fpsTimeAccum = 0f
    private var currentFps = 60

    init {
        viewModelScope.launch {
            repository.data.collect { stored ->
                soundManager.enabled = stored.soundEnabled
                engine.configure(stored.selectedCar, stored.selectedTrack)
                _uiState.update { state ->
                    state.copy(
                        bestScore = stored.bestScore,
                        bestDistance = stored.bestDistance,
                        totalCoins = stored.totalCoins,
                        selectedCar = stored.selectedCar,
                        unlockedCars = stored.unlockedCars,
                        selectedTrack = stored.selectedTrack,
                        controlMode = stored.controlMode,
                        graphicsQuality = stored.graphicsQuality,
                        showFps = stored.showFps,
                        soundEnabled = stored.soundEnabled,
                        hapticsEnabled = stored.hapticsEnabled,
                    )
                }
            }
        }
    }

    fun stepFrame(dt: Float) {
        // Compute live FPS over a 0.5-second rolling window
        if (dt > 0.0001f) {
            fpsFrameCount++
            fpsTimeAccum += dt
            if (fpsTimeAccum >= 0.5f) {
                currentFps = (fpsFrameCount / fpsTimeAccum).toInt().coerceIn(1, 240)
                fpsFrameCount = 0
                fpsTimeAccum = 0f
            }
        }

        val prevPhase = engine.phase
        engine.update(dt)
        canvasFrameTick.longValue = engine.frameTick

        // Handle game SFX & haptics
        val events = engine.consumeEvents()
        if (events.isNotEmpty()) {
            for (event in events) {
                when (event) {
                    GameEvent.COIN -> soundManager.playCoin()
                    GameEvent.POWERUP -> {
                        soundManager.playPowerup()
                        vibrate(35L)
                    }
                    GameEvent.NEAR_MISS -> {
                        soundManager.playNearMiss()
                        vibrate(25L)
                    }
                    GameEvent.NITRO_START -> {
                        soundManager.playNitro()
                        vibrate(55L)
                    }
                    GameEvent.SHIELD_BREAK -> {
                        soundManager.playShieldBreak()
                        vibrate(80L)
                    }
                    GameEvent.CRASH -> {
                        soundManager.playCrash()
                        vibrate(180L)
                    }
                }
            }
        }

        // Persist run result once when transitioning to GAME_OVER
        if (engine.phase == GamePhase.GAME_OVER && prevPhase != GamePhase.GAME_OVER && !savedRunResult) {
            savedRunResult = true
            val snap = engine.snapshot(_uiState.value.bestScore).copy(fps = currentFps)
            viewModelScope.launch {
                repository.saveRunResult(
                    score = snap.score,
                    distanceMeters = snap.distanceMeters,
                    coinsEarned = snap.coinsThisRun,
                )
            }
            _uiState.update { it.copy(hud = snap) }
            return
        }

        // Update HUD snapshot at ~20Hz to keep Compose super snappy and battery friendly
        hudSyncAccum += dt
        if (hudSyncAccum >= 0.05f || engine.phase != prevPhase) {
            hudSyncAccum = 0f
            _uiState.update { state ->
                state.copy(hud = engine.snapshot(state.bestScore).copy(fps = currentFps))
            }
        }
    }

    fun startGame() {
        soundManager.playClick()
        savedRunResult = false
        val state = _uiState.value
        engine.startNewRun(state.selectedCar, state.selectedTrack)
        _uiState.update {
            it.copy(
                screen = AppScreen.PLAYING,
                showSettings = false,
                hud = engine.snapshot(it.bestScore),
            )
        }
    }

    fun pauseGame() {
        if (engine.phase == GamePhase.RUNNING) {
            soundManager.playClick()
            engine.pause()
            _uiState.update { it.copy(hud = engine.snapshot(it.bestScore)) }
        }
    }

    fun resumeGame() {
        if (engine.phase == GamePhase.PAUSED) {
            soundManager.playClick()
            engine.resume()
            _uiState.update { it.copy(hud = engine.snapshot(it.bestScore)) }
        }
    }

    fun goHome() {
        soundManager.playClick()
        engine.returnToIdle()
        _uiState.update {
            it.copy(
                screen = AppScreen.HOME,
                hud = engine.snapshot(it.bestScore),
            )
        }
    }

    fun openGarage() {
        soundManager.playClick()
        _uiState.update { it.copy(screen = AppScreen.GARAGE) }
    }

    fun openSettings() {
        soundManager.playClick()
        _uiState.update { it.copy(showSettings = true) }
    }

    fun closeSettings() {
        soundManager.playClick()
        _uiState.update { it.copy(showSettings = false) }
    }

    fun onDragSteer(normalizedDeltaX: Float) {
        engine.dragByNormalizedDelta(normalizedDeltaX)
    }

    fun setSteerLeft(held: Boolean) = engine.setSteerLeft(held)
    fun setSteerRight(held: Boolean) = engine.setSteerRight(held)
    fun setKeySteerLeft(held: Boolean) = engine.setKeySteerLeft(held)
    fun setKeySteerRight(held: Boolean) = engine.setKeySteerRight(held)

    fun triggerNitro() {
        if (engine.activateNitro()) {
            _uiState.update { it.copy(hud = engine.snapshot(it.bestScore)) }
        }
    }

    fun selectOrBuyCar(car: CarId) {
        viewModelScope.launch {
            if (car in _uiState.value.unlockedCars) {
                soundManager.playClick()
                repository.selectCar(car)
            } else {
                val bought = repository.unlockAndSelectCar(car)
                if (bought) {
                    soundManager.playPowerup()
                    vibrate(60L)
                }
            }
        }
    }

    fun selectTrack(track: TrackId) {
        soundManager.playClick()
        viewModelScope.launch {
            repository.selectTrack(track)
        }
    }

    fun setControlMode(mode: ControlMode) {
        soundManager.playClick()
        viewModelScope.launch { repository.setControlMode(mode) }
    }

    fun setGraphicsQuality(quality: GraphicsQuality) {
        soundManager.playClick()
        viewModelScope.launch { repository.setGraphicsQuality(quality) }
    }

    fun setShowFps(show: Boolean) {
        soundManager.playClick()
        viewModelScope.launch { repository.setShowFps(show) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        soundManager.enabled = enabled
        if (enabled) soundManager.playClick()
        viewModelScope.launch { repository.setSoundEnabled(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        if (enabled) vibrate(30L)
        viewModelScope.launch { repository.setHapticsEnabled(enabled) }
    }

    private fun vibrate(durationMs: Long) {
        if (!_uiState.value.hapticsEnabled) return
        val vib = vibrator ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(durationMs)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        soundManager.release()
    }
}
