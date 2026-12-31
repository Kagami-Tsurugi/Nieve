package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.RuntimeSnapshot
import com.example.data.SnowConfig
import com.example.data.SnowPreset
import com.example.data.SnowTint
import com.example.ui.components.OverlayActionPanel
import com.example.ui.components.PassThroughInfoFooter
import com.example.ui.components.PresetChipRow
import com.example.ui.components.SectionCard
import com.example.ui.components.SnowPreviewCard
import com.example.ui.components.SnowSliderRow
import com.example.ui.components.SnowTintRow
import com.example.ui.components.SnowToggleRow
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun SnowHomeScreen(
    config: SnowConfig,
    runtimeState: RuntimeSnapshot,
    hasOverlayPermission: Boolean,
    onRequestPermission: () -> Unit,
    onOpenWelcome: () -> Unit,
    onStartOverlay: () -> Unit,
    onStopOverlay: () -> Unit,
    onClearSnow: () -> Unit,
    onTriggerGust: () -> Unit,
    onSelectPreset: (SnowPreset) -> Unit,
    onSelectTint: (SnowTint) -> Unit,
    onIntensityChange: (Float) -> Unit,
    onFallSpeedChange: (Float) -> Unit,
    onFlakeSizeChange: (Float) -> Unit,
    onWindChange: (Float) -> Unit,
    onMaxPileChange: (Float) -> Unit,
    onBottomMarginChange: (Float) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onCrystalFlakesChange: (Boolean) -> Unit,
    onAutoMeltChange: (Boolean) -> Unit,
    onTiltWindChange: (Boolean) -> Unit,
    onShakeToClearChange: (Boolean) -> Unit
) {
    val bgBrush = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.surfaceContainerLow,
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.background
        )
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
                .padding(innerPadding)
        ) {
            val isExpanded = maxWidth >= 700.dp

            if (isExpanded) {
                // Tablet / Foldable two-pane canonical layout
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        AppHeader(
                            isRunning = runtimeState.isServiceRunning,
                            hasPermission = hasOverlayPermission,
                            onOpenWelcome = onOpenWelcome
                        )
                        SnowPreviewCard(
                            config = config,
                            isOverlayRunning = runtimeState.isServiceRunning,
                            overlayDepthPercent = runtimeState.snowDepthPercent,
                            clearSignal = runtimeState.clearSnowSignal,
                            gustSignal = runtimeState.gustSignal,
                            onTriggerGust = onTriggerGust,
                            onClearSnow = onClearSnow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                        OverlayActionPanel(
                            hasPermission = hasOverlayPermission,
                            isRunning = runtimeState.isServiceRunning,
                            onRequestPermission = onRequestPermission,
                            onToggleOverlay = {
                                if (runtimeState.isServiceRunning) onStopOverlay() else onStartOverlay()
                            },
                            onClearSnow = onClearSnow
                        )
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        item {
                            ControlSectionsList(
                                config = config,
                                hasOverlayPermission = hasOverlayPermission,
                                onSelectPreset = onSelectPreset,
                                onSelectTint = onSelectTint,
                                onIntensityChange = onIntensityChange,
                                onFallSpeedChange = onFallSpeedChange,
                                onFlakeSizeChange = onFlakeSizeChange,
                                onWindChange = onWindChange,
                                onMaxPileChange = onMaxPileChange,
                                onBottomMarginChange = onBottomMarginChange,
                                onOpacityChange = onOpacityChange,
                                onCrystalFlakesChange = onCrystalFlakesChange,
                                onAutoMeltChange = onAutoMeltChange,
                                onTiltWindChange = onTiltWindChange,
                                onShakeToClearChange = onShakeToClearChange
                            )
                        }
                    }
                }
            } else {
                // Handheld vertical layout (centered max 600dp width for large phones)
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = 28.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item {
                            AppHeader(
                                isRunning = runtimeState.isServiceRunning,
                                hasPermission = hasOverlayPermission,
                                onOpenWelcome = onOpenWelcome
                            )
                        }

                        item {
                            SnowPreviewCard(
                                config = config,
                                isOverlayRunning = runtimeState.isServiceRunning,
                                overlayDepthPercent = runtimeState.snowDepthPercent,
                                clearSignal = runtimeState.clearSnowSignal,
                                gustSignal = runtimeState.gustSignal,
                                onTriggerGust = onTriggerGust,
                                onClearSnow = onClearSnow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(276.dp)
                            )
                        }

                        item {
                            OverlayActionPanel(
                                hasPermission = hasOverlayPermission,
                                isRunning = runtimeState.isServiceRunning,
                                onRequestPermission = onRequestPermission,
                                onToggleOverlay = {
                                    if (runtimeState.isServiceRunning) onStopOverlay() else onStartOverlay()
                                },
                                onClearSnow = onClearSnow
                            )
                        }

                        item {
                            ControlSectionsList(
                                config = config,
                                hasOverlayPermission = hasOverlayPermission,
                                onSelectPreset = onSelectPreset,
                                onSelectTint = onSelectTint,
                                onIntensityChange = onIntensityChange,
                                onFallSpeedChange = onFallSpeedChange,
                                onFlakeSizeChange = onFlakeSizeChange,
                                onWindChange = onWindChange,
                                onMaxPileChange = onMaxPileChange,
                                onBottomMarginChange = onBottomMarginChange,
                                onOpacityChange = onOpacityChange,
                                onCrystalFlakesChange = onCrystalFlakesChange,
                                onAutoMeltChange = onAutoMeltChange,
                                onTiltWindChange = onTiltWindChange,
                                onShakeToClearChange = onShakeToClearChange
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppHeader(
    isRunning: Boolean,
    hasPermission: Boolean,
    onOpenWelcome: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AcUnit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.app_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        val statusColor = when {
            isRunning -> MaterialTheme.colorScheme.tertiary
            !hasPermission -> MaterialTheme.colorScheme.secondary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
        val statusText = when {
            isRunning -> stringResource(R.string.status_active)
            !hasPermission -> stringResource(R.string.status_permission_needed)
            else -> stringResource(R.string.status_idle)
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = statusColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor
                    )
                }
            }

            IconButton(onClick = onOpenWelcome) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = stringResource(R.string.action_help_cd),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun ControlSectionsList(
    config: SnowConfig,
    hasOverlayPermission: Boolean,
    onSelectPreset: (SnowPreset) -> Unit,
    onSelectTint: (SnowTint) -> Unit,
    onIntensityChange: (Float) -> Unit,
    onFallSpeedChange: (Float) -> Unit,
    onFlakeSizeChange: (Float) -> Unit,
    onWindChange: (Float) -> Unit,
    onMaxPileChange: (Float) -> Unit,
    onBottomMarginChange: (Float) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onCrystalFlakesChange: (Boolean) -> Unit,
    onAutoMeltChange: (Boolean) -> Unit,
    onTiltWindChange: (Boolean) -> Unit,
    onShakeToClearChange: (Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Presets
        SectionCard(
            title = stringResource(R.string.section_presets),
            icon = Icons.Rounded.AutoAwesome
        ) {
            PresetChipRow(
                selectedPreset = config.preset,
                onSelectPreset = onSelectPreset
            )
        }

        // Color Tints
        SectionCard(
            title = stringResource(R.string.section_tint),
            icon = Icons.Rounded.Palette
        ) {
            SnowTintRow(
                selectedTint = config.snowTint,
                onSelectTint = onSelectTint
            )
        }

        // Snowfall dynamics
        SectionCard(
            title = stringResource(R.string.section_snowfall),
            icon = Icons.Rounded.Air
        ) {
            SnowSliderRow(
                label = stringResource(R.string.label_intensity),
                valueText = stringResource(R.string.unit_percent, (config.intensity * 100).roundToInt()),
                value = config.intensity,
                valueRange = 0.15f..1.0f,
                onValueChange = onIntensityChange
            )
            SnowSliderRow(
                label = stringResource(R.string.label_speed),
                valueText = stringResource(R.string.unit_multiplier, config.fallSpeed),
                value = config.fallSpeed,
                valueRange = 0.3f..1.6f,
                onValueChange = onFallSpeedChange
            )
            SnowSliderRow(
                label = stringResource(R.string.label_size),
                valueText = stringResource(R.string.unit_multiplier, config.flakeSize),
                value = config.flakeSize,
                valueRange = 0.6f..1.6f,
                onValueChange = onFlakeSizeChange
            )
            val windPct = (abs(config.windStrength) * 100).roundToInt()
            val windText = when {
                config.windStrength < -0.05f -> stringResource(R.string.wind_left, windPct)
                config.windStrength > 0.05f -> stringResource(R.string.wind_right, windPct)
                else -> stringResource(R.string.wind_center)
            }
            SnowSliderRow(
                label = stringResource(R.string.label_wind),
                valueText = windText,
                value = config.windStrength,
                valueRange = -1.0f..1.0f,
                onValueChange = onWindChange
            )
        }

        // Accumulation at bottom
        SectionCard(
            title = stringResource(R.string.section_accumulation),
            icon = Icons.Rounded.Layers
        ) {
            SnowSliderRow(
                label = stringResource(R.string.label_max_pile),
                valueText = stringResource(R.string.unit_dp, config.maxPileHeightDp.roundToInt()),
                value = config.maxPileHeightDp,
                valueRange = 24f..140f,
                onValueChange = onMaxPileChange
            )
            SnowSliderRow(
                label = stringResource(R.string.label_bottom_margin),
                valueText = stringResource(R.string.unit_dp, config.bottomMarginDp.roundToInt()),
                value = config.bottomMarginDp,
                valueRange = 0f..64f,
                onValueChange = onBottomMarginChange
            )
            SnowSliderRow(
                label = stringResource(R.string.label_opacity),
                valueText = stringResource(R.string.unit_percent, (config.opacity * 100).roundToInt()),
                value = config.opacity,
                valueRange = 0.4f..1.0f,
                onValueChange = onOpacityChange
            )
        }

        // Switches & Sensors
        SectionCard(
            title = stringResource(R.string.section_effects),
            icon = Icons.Rounded.Tune
        ) {
            SnowToggleRow(
                title = stringResource(R.string.toggle_crystals_title),
                description = stringResource(R.string.toggle_crystals_desc),
                checked = config.showCrystalFlakes,
                onCheckedChange = onCrystalFlakesChange
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            SnowToggleRow(
                title = stringResource(R.string.toggle_auto_melt_title),
                description = stringResource(R.string.toggle_auto_melt_desc),
                checked = config.autoMelt,
                onCheckedChange = onAutoMeltChange
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            SnowToggleRow(
                title = stringResource(R.string.toggle_tilt_title),
                description = stringResource(R.string.toggle_tilt_desc),
                checked = config.tiltWindEnabled,
                onCheckedChange = onTiltWindChange
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            SnowToggleRow(
                title = stringResource(R.string.toggle_shake_title),
                description = stringResource(R.string.toggle_shake_desc),
                checked = config.shakeToClearEnabled,
                onCheckedChange = onShakeToClearChange
            )
        }

        PassThroughInfoFooter(hasPermission = hasOverlayPermission)
    }
}
