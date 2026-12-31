package com.example.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class RuntimeSnapshot(
    val isServiceRunning: Boolean = false,
    val snowDepthPercent: Int = 0,
    val clearSnowSignal: Long = 0L,
    val gustSignal: Long = 0L
)

object OverlayRuntimeState {
    private val _state = MutableStateFlow(RuntimeSnapshot())
    val state: StateFlow<RuntimeSnapshot> = _state.asStateFlow()

    fun setServiceRunning(running: Boolean) {
        _state.update { it.copy(isServiceRunning = running) }
    }

    fun setSnowDepthPercent(percent: Int) {
        _state.update { current ->
            val clamped = percent.coerceIn(0, 100)
            if (current.snowDepthPercent == clamped) current
            else current.copy(snowDepthPercent = clamped)
        }
    }

    fun triggerClearSnow() {
        _state.update { it.copy(clearSnowSignal = it.clearSnowSignal + 1L) }
    }

    fun triggerGust() {
        _state.update { it.copy(gustSignal = it.gustSignal + 1L) }
    }
}
