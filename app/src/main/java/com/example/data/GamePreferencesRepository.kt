package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.game.CarId
import com.example.game.ControlMode
import com.example.game.GraphicsQuality
import com.example.game.TrackId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.gameDataStore: DataStore<Preferences> by preferencesDataStore(name = "speed_lightning_prefs")

data class StoredGameData(
    val bestScore: Int = 0,
    val bestDistance: Int = 0,
    val totalCoins: Int = 0,
    val selectedCar: CarId = CarId.RED_FALCON,
    val unlockedCars: Set<CarId> = setOf(CarId.RED_FALCON),
    val selectedTrack: TrackId = TrackId.DESERT,
    val controlMode: ControlMode = ControlMode.BOTH,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.ULTRA_HD,
    val showFps: Boolean = true,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
)

class GamePreferencesRepository(private val context: Context) {

    private object Keys {
        val BEST_SCORE = intPreferencesKey("best_score")
        val BEST_DISTANCE = intPreferencesKey("best_distance")
        val TOTAL_COINS = intPreferencesKey("total_coins")
        val SELECTED_CAR = stringPreferencesKey("selected_car")
        val UNLOCKED_CARS = stringSetPreferencesKey("unlocked_cars")
        val SELECTED_TRACK = stringPreferencesKey("selected_track")
        val CONTROL_MODE = stringPreferencesKey("control_mode")
        val GRAPHICS_QUALITY = stringPreferencesKey("graphics_quality")
        val SHOW_FPS = booleanPreferencesKey("show_fps")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
    }

    val data: Flow<StoredGameData> = context.gameDataStore.data.map { prefs ->
        val carName = prefs[Keys.SELECTED_CAR]
        val selectedCar = CarId.entries.firstOrNull { it.name == carName } ?: CarId.RED_FALCON

        val unlockedNames = prefs[Keys.UNLOCKED_CARS] ?: setOf(CarId.RED_FALCON.name)
        val unlockedCars = unlockedNames
            .mapNotNull { name -> CarId.entries.firstOrNull { it.name == name } }
            .toMutableSet()
            .apply { add(CarId.RED_FALCON) }

        val trackName = prefs[Keys.SELECTED_TRACK]
        val selectedTrack = TrackId.entries.firstOrNull { it.name == trackName } ?: TrackId.DESERT

        val controlName = prefs[Keys.CONTROL_MODE]
        val controlMode = ControlMode.entries.firstOrNull { it.name == controlName } ?: ControlMode.BOTH

        val qualityName = prefs[Keys.GRAPHICS_QUALITY]
        val graphicsQuality = GraphicsQuality.entries.firstOrNull { it.name == qualityName } ?: GraphicsQuality.ULTRA_HD

        StoredGameData(
            bestScore = prefs[Keys.BEST_SCORE] ?: 0,
            bestDistance = prefs[Keys.BEST_DISTANCE] ?: 0,
            totalCoins = prefs[Keys.TOTAL_COINS] ?: 0,
            selectedCar = if (selectedCar in unlockedCars) selectedCar else CarId.RED_FALCON,
            unlockedCars = unlockedCars,
            selectedTrack = selectedTrack,
            controlMode = controlMode,
            graphicsQuality = graphicsQuality,
            showFps = prefs[Keys.SHOW_FPS] ?: true,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
        )
    }

    suspend fun saveRunResult(score: Int, distanceMeters: Int, coinsEarned: Int) {
        context.gameDataStore.edit { prefs ->
            val currentBest = prefs[Keys.BEST_SCORE] ?: 0
            if (score > currentBest) prefs[Keys.BEST_SCORE] = score

            val currentBestDist = prefs[Keys.BEST_DISTANCE] ?: 0
            if (distanceMeters > currentBestDist) prefs[Keys.BEST_DISTANCE] = distanceMeters

            val currentCoins = prefs[Keys.TOTAL_COINS] ?: 0
            prefs[Keys.TOTAL_COINS] = (currentCoins + coinsEarned).coerceAtLeast(0)
        }
    }

    suspend fun selectCar(car: CarId) {
        context.gameDataStore.edit { prefs ->
            prefs[Keys.SELECTED_CAR] = car.name
        }
    }

    suspend fun unlockAndSelectCar(car: CarId): Boolean {
        var success = false
        context.gameDataStore.edit { prefs ->
            val currentCoins = prefs[Keys.TOTAL_COINS] ?: 0
            val unlocked = (prefs[Keys.UNLOCKED_CARS] ?: setOf(CarId.RED_FALCON.name)).toMutableSet()
            if (car.name in unlocked) {
                prefs[Keys.SELECTED_CAR] = car.name
                success = true
            } else if (currentCoins >= car.price) {
                prefs[Keys.TOTAL_COINS] = currentCoins - car.price
                unlocked.add(car.name)
                prefs[Keys.UNLOCKED_CARS] = unlocked
                prefs[Keys.SELECTED_CAR] = car.name
                success = true
            }
        }
        return success
    }

    suspend fun selectTrack(track: TrackId) {
        context.gameDataStore.edit { prefs ->
            prefs[Keys.SELECTED_TRACK] = track.name
        }
    }

    suspend fun setControlMode(mode: ControlMode) {
        context.gameDataStore.edit { prefs ->
            prefs[Keys.CONTROL_MODE] = mode.name
        }
    }

    suspend fun setGraphicsQuality(quality: GraphicsQuality) {
        context.gameDataStore.edit { prefs ->
            prefs[Keys.GRAPHICS_QUALITY] = quality.name
        }
    }

    suspend fun setShowFps(show: Boolean) {
        context.gameDataStore.edit { prefs ->
            prefs[Keys.SHOW_FPS] = show
        }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.gameDataStore.edit { prefs ->
            prefs[Keys.SOUND_ENABLED] = enabled
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.gameDataStore.edit { prefs ->
            prefs[Keys.HAPTICS_ENABLED] = enabled
        }
    }
}
