package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.snowDataStore: DataStore<Preferences> by preferencesDataStore(name = "snow_preferences")

class SnowPreferencesRepository(private val context: Context) {

    private object Keys {
        val PRESET = stringPreferencesKey("preset")
        val INTENSITY = floatPreferencesKey("intensity")
        val FALL_SPEED = floatPreferencesKey("fall_speed")
        val FLAKE_SIZE = floatPreferencesKey("flake_size")
        val WIND_STRENGTH = floatPreferencesKey("wind_strength")
        val MAX_PILE_HEIGHT_DP = floatPreferencesKey("max_pile_height_dp")
        val BOTTOM_MARGIN_DP = floatPreferencesKey("bottom_margin_dp")
        val OPACITY = floatPreferencesKey("opacity")
        val AUTO_MELT = booleanPreferencesKey("auto_melt")
        val TILT_WIND_ENABLED = booleanPreferencesKey("tilt_wind_enabled")
        val SHAKE_TO_CLEAR_ENABLED = booleanPreferencesKey("shake_to_clear_enabled")
        val SHOW_CRYSTAL_FLAKES = booleanPreferencesKey("show_crystal_flakes")
        val SNOW_TINT = stringPreferencesKey("snow_tint")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    val configFlow: Flow<SnowConfig> = context.snowDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val presetName = prefs[Keys.PRESET]
            val tintName = prefs[Keys.SNOW_TINT]
            SnowConfig(
                preset = runCatching { presetName?.let { SnowPreset.valueOf(it) } }.getOrNull()
                    ?: SnowPreset.INVIERNO,
                intensity = (prefs[Keys.INTENSITY] ?: 0.65f).coerceIn(0.15f, 1.0f),
                fallSpeed = (prefs[Keys.FALL_SPEED] ?: 0.85f).coerceIn(0.3f, 1.6f),
                flakeSize = (prefs[Keys.FLAKE_SIZE] ?: 1.05f).coerceIn(0.6f, 1.6f),
                windStrength = (prefs[Keys.WIND_STRENGTH] ?: 0.16f).coerceIn(-1.0f, 1.0f),
                maxPileHeightDp = (prefs[Keys.MAX_PILE_HEIGHT_DP] ?: 72f).coerceIn(24f, 140f),
                bottomMarginDp = (prefs[Keys.BOTTOM_MARGIN_DP] ?: 0f).coerceIn(0f, 64f),
                opacity = (prefs[Keys.OPACITY] ?: 0.90f).coerceIn(0.4f, 1.0f),
                autoMelt = prefs[Keys.AUTO_MELT] ?: true,
                tiltWindEnabled = prefs[Keys.TILT_WIND_ENABLED] ?: true,
                shakeToClearEnabled = prefs[Keys.SHAKE_TO_CLEAR_ENABLED] ?: true,
                showCrystalFlakes = prefs[Keys.SHOW_CRYSTAL_FLAKES] ?: true,
                snowTint = runCatching { tintName?.let { SnowTint.valueOf(it) } }.getOrNull()
                    ?: SnowTint.BLANCO_PURO
            )
        }

    val onboardingCompletedFlow: Flow<Boolean> = context.snowDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs -> prefs[Keys.ONBOARDING_COMPLETED] ?: false }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.snowDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun saveConfig(config: SnowConfig) {
        context.snowDataStore.edit { prefs ->
            prefs[Keys.PRESET] = config.preset.name
            prefs[Keys.INTENSITY] = config.intensity
            prefs[Keys.FALL_SPEED] = config.fallSpeed
            prefs[Keys.FLAKE_SIZE] = config.flakeSize
            prefs[Keys.WIND_STRENGTH] = config.windStrength
            prefs[Keys.MAX_PILE_HEIGHT_DP] = config.maxPileHeightDp
            prefs[Keys.BOTTOM_MARGIN_DP] = config.bottomMarginDp
            prefs[Keys.OPACITY] = config.opacity
            prefs[Keys.AUTO_MELT] = config.autoMelt
            prefs[Keys.TILT_WIND_ENABLED] = config.tiltWindEnabled
            prefs[Keys.SHAKE_TO_CLEAR_ENABLED] = config.shakeToClearEnabled
            prefs[Keys.SHOW_CRYSTAL_FLAKES] = config.showCrystalFlakes
            prefs[Keys.SNOW_TINT] = config.snowTint.name
        }
    }
}
