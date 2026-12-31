package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Display
import android.view.Gravity
import android.view.Surface
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.OverlayRuntimeState
import com.example.data.SnowConfig
import com.example.data.SnowPreferencesRepository
import com.example.snow.SnowOverlayView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sqrt

class SnowOverlayService : Service(), SensorEventListener {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var windowManager: WindowManager
    private lateinit var repository: SnowPreferencesRepository
    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null
    private var overlayView: SnowOverlayView? = null
    private var currentConfig = SnowConfig()
    private var isSensorRegistered = false
    private var lastShakeTimestamp = 0L

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> overlayView?.setScreenInteractive(false)
                Intent.ACTION_SCREEN_ON -> overlayView?.setScreenInteractive(true)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        repository = SnowPreferencesRepository(applicationContext)
        sensorManager = getSystemService(SENSOR_SERVICE) as? SensorManager
        accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        createNotificationChannel()

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        serviceScope.launch {
            repository.configFlow.collectLatest { config ->
                currentConfig = config
                overlayView?.updateConfig(config)
                syncSensorRegistration()
            }
        }

        serviceScope.launch {
            var lastClear = OverlayRuntimeState.state.value.clearSnowSignal
            var lastGust = OverlayRuntimeState.state.value.gustSignal
            OverlayRuntimeState.state.collectLatest { snapshot ->
                if (snapshot.clearSnowSignal != lastClear) {
                    lastClear = snapshot.clearSnowSignal
                    overlayView?.clearSnow()
                }
                if (snapshot.gustSignal != lastGust) {
                    lastGust = snapshot.gustSignal
                    overlayView?.triggerGust()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_CLEAR_SNOW -> {
                overlayView?.clearSnow()
                OverlayRuntimeState.triggerClearSnow()
                return START_STICKY
            }
            ACTION_GUST -> {
                overlayView?.triggerGust()
                OverlayRuntimeState.triggerGust()
                return START_STICKY
            }
        }

        if (!Settings.canDrawOverlays(this)) {
            OverlayRuntimeState.setServiceRunning(false)
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        attachOverlayIfNeeded()
        OverlayRuntimeState.setServiceRunning(true)
        syncSensorRegistration()

        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        overlayView?.requestLayout()
    }

    override fun onDestroy() {
        unregisterSensor()
        runCatching { unregisterReceiver(screenReceiver) }
        detachOverlay()
        OverlayRuntimeState.setServiceRunning(false)
        OverlayRuntimeState.setSnowDepthPercent(0)
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun attachOverlayIfNeeded() {
        if (overlayView != null) return

        val view = SnowOverlayView(
            context = this,
            onDepthChanged = { depthPercent ->
                OverlayRuntimeState.setSnowDepthPercent(depthPercent)
            }
        ).apply {
            updateConfig(currentConfig)
        }

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        try {
            windowManager.addView(view, params)
            overlayView = view
        } catch (_: Exception) {
            overlayView = null
            stopSelf()
        }
    }

    private fun detachOverlay() {
        val view = overlayView ?: return
        runCatching { windowManager.removeView(view) }
        overlayView = null
    }

    private fun syncSensorRegistration() {
        val needsSensor = overlayView != null &&
            (currentConfig.tiltWindEnabled || currentConfig.shakeToClearEnabled) &&
            accelerometer != null

        if (needsSensor && !isSensorRegistered) {
            sensorManager?.registerListener(
                this,
                accelerometer,
                SensorManager.SENSOR_DELAY_GAME
            )
            isSensorRegistered = true
        } else if (!needsSensor && isSensorRegistered) {
            unregisterSensor()
        }
    }

    private fun unregisterSensor() {
        if (isSensorRegistered) {
            sensorManager?.unregisterListener(this)
            isSensorRegistered = false
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val e = event ?: return
        if (e.sensor.type != Sensor.TYPE_ACCELEROMETER) return

        val rawX = e.values[0]
        val rawY = e.values[1]
        val rawZ = e.values[2]

        // Read screen rotation via DisplayManager (safe across API 24-37+)
        val displayRotation = getSystemService(DisplayManager::class.java)
            ?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0

        val screenX = when (displayRotation) {
            Surface.ROTATION_90 -> -rawY
            Surface.ROTATION_180 -> -rawX
            Surface.ROTATION_270 -> rawY
            else -> rawX
        }

        if (currentConfig.tiltWindEnabled) {
            // Tilting right yields negative X in Android sensor frame -> invert so snow blows right
            val tiltWind = (-screenX / 6.5f).coerceIn(-1f, 1f)
            overlayView?.setTiltX(tiltWind)
        } else {
            overlayView?.setTiltX(0f)
        }

        if (currentConfig.shakeToClearEnabled) {
            val gForce = sqrt(rawX * rawX + rawY * rawY + rawZ * rawZ) / SensorManager.GRAVITY_EARTH
            val deltaG = abs(gForce - 1f)
            val now = System.currentTimeMillis()
            if (deltaG > 1.35f && now - lastShakeTimestamp > 1400L) {
                lastShakeTimestamp = now
                overlayView?.clearSnow()
                OverlayRuntimeState.triggerClearSnow()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPending = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val clearIntent = Intent(this, SnowOverlayService::class.java).apply {
            action = ACTION_CLEAR_SNOW
        }
        val clearPending = PendingIntent.getService(
            this,
            1,
            clearIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, SnowOverlayService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            2,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_snow_notification)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openAppPending)
            .addAction(
                R.drawable.ic_snow_notification,
                getString(R.string.notif_action_clear),
                clearPending
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.notif_action_stop),
                stopPending
            )
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "snow_overlay_channel"
        private const val NOTIFICATION_ID = 1042

        const val ACTION_START = "com.kagami.nieve.app.action.START_SNOW_OVERLAY"
        const val ACTION_STOP = "com.kagami.nieve.app.action.STOP_SNOW_OVERLAY"
        const val ACTION_CLEAR_SNOW = "com.kagami.nieve.app.action.CLEAR_SNOW"
        const val ACTION_GUST = "com.kagami.nieve.app.action.GUST_SNOW"

        fun start(context: Context) {
            val intent = Intent(context, SnowOverlayService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, SnowOverlayService::class.java).apply {
                action = ACTION_STOP
            }
            context.stopService(intent)
        }

        fun clearSnow(context: Context) {
            OverlayRuntimeState.triggerClearSnow()
            if (OverlayRuntimeState.state.value.isServiceRunning) {
                val intent = Intent(context, SnowOverlayService::class.java).apply {
                    action = ACTION_CLEAR_SNOW
                }
                context.startService(intent)
            }
        }
    }
}
