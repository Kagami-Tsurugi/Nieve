package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.SnowHomeScreen
import com.example.ui.SnowViewModel
import com.example.ui.theme.NieveVivaTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            NieveVivaTheme {
                val vm: SnowViewModel = viewModel()
                val context = LocalContext.current
                val lifecycleOwner = LocalLifecycleOwner.current

                val config by vm.config.collectAsStateWithLifecycle()
                val runtimeState by vm.runtimeState.collectAsStateWithLifecycle()
                val hasOverlayPermission by vm.hasOverlayPermission.collectAsStateWithLifecycle()

                // Refresh overlay permission whenever user returns from system Settings
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            vm.refreshOverlayPermission()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                // Request POST_NOTIFICATIONS gracefully on Android 13+ before starting the overlay
                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) {
                    // Start overlay regardless so user experience stays smooth even if notifications are denied
                    vm.startOverlay()
                }

                val overlaySettingsLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) {
                    vm.refreshOverlayPermission()
                }

                val openOverlayPermissionSettings: () -> Unit = {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    )
                    overlaySettingsLauncher.launch(intent)
                }

                val handleStartOverlay: () -> Unit = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        vm.startOverlay()
                    }
                }

                SnowHomeScreen(
                    config = config,
                    runtimeState = runtimeState,
                    hasOverlayPermission = hasOverlayPermission,
                    onRequestPermission = openOverlayPermissionSettings,
                    onStartOverlay = handleStartOverlay,
                    onStopOverlay = vm::stopOverlay,
                    onClearSnow = vm::clearAccumulatedSnow,
                    onTriggerGust = vm::triggerGust,
                    onSelectPreset = vm::selectPreset,
                    onSelectTint = vm::selectTint,
                    onIntensityChange = vm::updateIntensity,
                    onFallSpeedChange = vm::updateFallSpeed,
                    onFlakeSizeChange = vm::updateFlakeSize,
                    onWindChange = vm::updateWindStrength,
                    onMaxPileChange = vm::updateMaxPileHeight,
                    onBottomMarginChange = vm::updateBottomMargin,
                    onOpacityChange = vm::updateOpacity,
                    onCrystalFlakesChange = vm::setCrystalFlakes,
                    onAutoMeltChange = vm::setAutoMelt,
                    onTiltWindChange = vm::setTiltWind,
                    onShakeToClearChange = vm::setShakeToClear
                )
            }
        }
    }
}
