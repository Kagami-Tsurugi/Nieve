package com.example.ui

import android.app.Application
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.OverlayRuntimeState
import com.example.data.RuntimeSnapshot
import com.example.data.SnowConfig
import com.example.data.SnowPreferencesRepository
import com.example.data.SnowPreset
import com.example.data.SnowTint
import com.example.service.SnowOverlayService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SnowViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SnowPreferencesRepository(application.applicationContext)

    val config: StateFlow<SnowConfig> = repository.configFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SnowConfig()
    )

    val runtimeState: StateFlow<RuntimeSnapshot> = OverlayRuntimeState.state

    private val _hasOverlayPermission = MutableStateFlow(checkOverlayPermission())
    val hasOverlayPermission: StateFlow<Boolean> = _hasOverlayPermission.asStateFlow()

    fun refreshOverlayPermission() {
        val granted = checkOverlayPermission()
        _hasOverlayPermission.value = granted
        if (!granted && runtimeState.value.isServiceRunning) {
            SnowOverlayService.stop(getApplication())
        }
    }

    private fun checkOverlayPermission(): Boolean {
        return Settings.canDrawOverlays(getApplication())
    }

    fun startOverlay() {
        if (!checkOverlayPermission()) {
            _hasOverlayPermission.value = false
            return
        }
        SnowOverlayService.start(getApplication())
    }

    fun stopOverlay() {
        SnowOverlayService.stop(getApplication())
    }

    fun clearAccumulatedSnow() {
        SnowOverlayService.clearSnow(getApplication())
    }

    fun triggerGust() {
        OverlayRuntimeState.triggerGust()
    }

    fun selectPreset(preset: SnowPreset) {
        persist(preset.applyTo(config.value))
    }

    fun selectTint(tint: SnowTint) {
        persist(config.value.copy(snowTint = tint))
    }

    fun updateIntensity(value: Float) {
        persist(config.value.copy(intensity = value.coerceIn(0.15f, 1.0f)))
    }

    fun updateFallSpeed(value: Float) {
        persist(config.value.copy(fallSpeed = value.coerceIn(0.3f, 1.6f)))
    }

    fun updateFlakeSize(value: Float) {
        persist(config.value.copy(flakeSize = value.coerceIn(0.6f, 1.6f)))
    }

    fun updateWindStrength(value: Float) {
        persist(config.value.copy(windStrength = value.coerceIn(-1.0f, 1.0f)))
    }

    fun updateMaxPileHeight(dp: Float) {
        persist(config.value.copy(maxPileHeightDp = dp.coerceIn(24f, 140f)))
    }

    fun updateBottomMargin(dp: Float) {
        persist(config.value.copy(bottomMarginDp = dp.coerceIn(0f, 64f)))
    }

    fun updateOpacity(value: Float) {
        persist(config.value.copy(opacity = value.coerceIn(0.4f, 1.0f)))
    }

    fun setCrystalFlakes(enabled: Boolean) {
        persist(config.value.copy(showCrystalFlakes = enabled))
    }

    fun setAutoMelt(enabled: Boolean) {
        persist(config.value.copy(autoMelt = enabled))
    }

    fun setTiltWind(enabled: Boolean) {
        persist(config.value.copy(tiltWindEnabled = enabled))
    }

    fun setShakeToClear(enabled: Boolean) {
        persist(config.value.copy(shakeToClearEnabled = enabled))
    }

    private fun persist(updated: SnowConfig) {
        viewModelScope.launch {
            repository.saveConfig(updated)
        }
    }
}
