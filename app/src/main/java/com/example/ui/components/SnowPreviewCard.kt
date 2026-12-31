package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.SnowConfig
import com.example.snow.SnowSimulation

@Composable
fun SnowPreviewCard(
    config: SnowConfig,
    isOverlayRunning: Boolean,
    overlayDepthPercent: Int,
    clearSignal: Long,
    gustSignal: Long,
    onTriggerGust: () -> Unit,
    onClearSnow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val densityPx = LocalDensity.current.density
    val isInspection = LocalInspectionMode.current

    var previewDepthPercent by remember { mutableIntStateOf(28) }
    var frameTick by remember { mutableLongStateOf(0L) }

    val simulation = remember(densityPx) {
        SnowSimulation(
            density = densityPx,
            maxFlakeCapacity = 120,
            isPreviewMode = true
        ).apply {
            onDepthChanged = { depth -> previewDepthPercent = depth }
        }
    }

    LaunchedEffect(config) {
        simulation.updateConfig(config)
    }

    var lastClearSeen by remember { mutableLongStateOf(clearSignal) }
    LaunchedEffect(clearSignal) {
        if (clearSignal != lastClearSeen) {
            lastClearSeen = clearSignal
            simulation.clearSnow()
        }
    }

    var lastGustSeen by remember { mutableLongStateOf(gustSignal) }
    LaunchedEffect(gustSignal) {
        if (gustSignal != lastGustSeen) {
            lastGustSeen = gustSignal
            simulation.triggerGust()
        }
    }

    // Drive smooth live preview frame loop outside Compose Edit Mode
    LaunchedEffect(isInspection, simulation) {
        if (isInspection) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                val dt = if (lastNanos == 0L) {
                    0.016f
                } else {
                    ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                }
                lastNanos = frameNanos
                simulation.step(dt)
                frameTick = frameNanos
            }
        }
    }

    val borderColor by animateColorAsState(
        targetValue = if (isOverlayRunning) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
        },
        animationSpec = tween(260),
        label = "previewBorder"
    )

    val displayedDepth = if (isOverlayRunning && overlayDepthPercent > 0) {
        overlayDepthPercent
    } else {
        previewDepthPercent
    }

    val previewCd = stringResource(R.string.preview_cd)
    val previewPainter = if (isInspection) {
        painterResource(R.drawable.img_winter_backdrop_1798678196242)
    } else {
        null
    }

    val scrimTop = MaterialTheme.colorScheme.background.copy(alpha = 0.35f)
    val scrimBottom = MaterialTheme.colorScheme.background.copy(alpha = 0.10f)
    val pillBg = MaterialTheme.colorScheme.background.copy(alpha = 0.62f)
    val pillBorder = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.14f)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = previewCd }
            .testTag("snow_preview_card"),
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.2.dp, borderColor),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 4.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(28.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onTriggerGust
                )
        ) {
            // Atmospheric winter twilight backdrop
            AsyncImage(
                model = R.drawable.img_winter_backdrop_1798678196242,
                contentDescription = null,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Gentle top vignette so floating chips stay crisp
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to scrimTop,
                            0.35f to MaterialTheme.colorScheme.background.copy(alpha = 0f),
                            1f to scrimBottom
                        )
                    )
            )

            // Real-time SnowSimulation Canvas (same renderer as the WindowManager overlay)
            Canvas(modifier = Modifier.fillMaxSize()) {
                @Suppress("UNUSED_EXPRESSION")
                frameTick
                simulation.setSize(size.width, size.height)
                drawIntoCanvas { canvas ->
                    simulation.draw(canvas.nativeCanvas)
                }
            }

            // Floating HUD row at top
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 8.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Depth indicator pill
                Surface(
                    shape = CircleShape,
                    color = pillBg,
                    border = BorderStroke(1.dp, pillBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.preview_depth_label, displayedDepth),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                // Quick action icons (48dp touch targets)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = pillBg,
                        border = BorderStroke(1.dp, pillBorder)
                    ) {
                        IconButton(
                            onClick = onTriggerGust,
                            modifier = Modifier.testTag("preview_gust_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Air,
                                contentDescription = stringResource(R.string.action_gust_cd),
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = CircleShape,
                        color = pillBg,
                        border = BorderStroke(1.dp, pillBorder)
                    ) {
                        IconButton(
                            onClick = onClearSnow,
                            modifier = Modifier.testTag("preview_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CleaningServices,
                                contentDescription = stringResource(R.string.action_clear_snow_cd),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Subtle floating hint pill above the lower zone (stays clear of snow drift)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = pillBg,
                    border = BorderStroke(1.dp, pillBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isOverlayRunning) MaterialTheme.colorScheme.tertiary
                                    else MaterialTheme.colorScheme.secondary
                                )
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = if (isOverlayRunning) {
                                stringResource(R.string.preview_hint_live)
                            } else {
                                stringResource(R.string.preview_hint_tap)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.92f)
                        )
                    }
                }
            }
        }
    }
}
