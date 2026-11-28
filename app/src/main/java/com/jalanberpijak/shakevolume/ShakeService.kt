package com.jalanberpijak.shakevolume

import android.app.*
import android.content.*
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.os.*
import kotlin.math.abs

class ShakeService : Service(), SensorEventListener {

    companion object {
        const val PREFS = "shake_volume_settings"

        const val KEY_ENABLED = "enabled"
        const val KEY_SENSITIVITY = "sensitivity"
        const val KEY_VIBRATION = "vibration"
        const val KEY_VIBRATION_STRENGTH = "vibration_strength"
        const val KEY_VIBRATION_DURATION = "vibration_duration"
        const val KEY_BOOT = "boot_enabled"

        const val ACTION_STOP =
            "com.jalanberpijak.shakevolume.STOP"

        private const val CHANNEL_ID = "shake_volume_channel"
        private const val NOTIFICATION_ID = 1001
    }

    private lateinit var sensorManager: SensorManager
    private var accelerometer: Sensor? = null

    private var screenReceiver: BroadcastReceiver? = null

    private var screenOn = true
    private var sensorActive = false

    private var filteredX = 0f
    private var lastDirection = 0
    private var lastDirectionTime = 0L
    private var lastTriggerTime = 0L

    override fun onCreate() {
        super.onCreate()

        sensorManager =
            getSystemService(SENSOR_SERVICE) as SensorManager

        accelerometer =
            sensorManager.getDefaultSensor(
                Sensor.TYPE_ACCELEROMETER
            )

        screenOn =
            (getSystemService(POWER_SERVICE) as PowerManager)
                .isInteractive

        registerScreenReceiver()
        createNotificationChannel()
    }

    private fun registerScreenReceiver() {

        screenReceiver = object : BroadcastReceiver() {

            override fun onReceive(
                context: Context?,
                intent: Intent?
            ) {
                when (intent?.action) {

                    Intent.ACTION_SCREEN_OFF -> {
                        screenOn = false
                        stopSensor()
                    }

                    Intent.ACTION_SCREEN_ON -> {
                        screenOn = true
                        startSensor()
                    }
                }
            }
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }

        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(
                screenReceiver,
                filter,
                Context.RECEIVER_NOT_EXPORTED
            )
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(screenReceiver, filter)
        }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        if (intent?.action == ACTION_STOP) {

            getSharedPreferences(PREFS, MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_ENABLED, false)
                .apply()

            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()

            return START_NOT_STICKY
        }

        val prefs =
            getSharedPreferences(PREFS, MODE_PRIVATE)

        if (!prefs.getBoolean(KEY_ENABLED, false)) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(
            NOTIFICATION_ID,
            buildNotification()
        )

        if (screenOn) {
            startSensor()
        }

        return START_STICKY
    }

    private fun startSensor() {

        if (
            sensorActive ||
            !screenOn ||
            accelerometer == null
        ) return

        sensorManager.registerListener(
            this,
            accelerometer,
            SensorManager.SENSOR_DELAY_GAME
        )

        sensorActive = true
    }

    private fun stopSensor() {

        if (sensorActive) {
            sensorManager.unregisterListener(this)
            sensorActive = false
        }

        lastDirection = 0
        lastDirectionTime = 0L
        filteredX = 0f
    }

    override fun onSensorChanged(event: SensorEvent) {

        if (!screenOn || !sensorActive) return

        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) {
            return
        }

        val x = event.values[0]

        // Pisahkan gravitasi dari gerakan HP.
        filteredX = 0.8f * filteredX + 0.2f * x

        val movement = x - filteredX
        val magnitude = abs(movement)

        val prefs =
            getSharedPreferences(PREFS, MODE_PRIVATE)

        val sensitivity = prefs.getInt(
            KEY_SENSITIVITY,
            55
        ).coerceIn(1, 100)

        // Ambang sensitivitas dapat disesuaikan.
        val threshold =
            12f - ((sensitivity - 1) * 0.105f)

        if (magnitude < threshold) return

        val now = SystemClock.elapsedRealtime()

        // Jeda satu detik antar pemicu.
        if (now - lastTriggerTime < 1000L) return

        val direction =
            if (movement > 0) 1 else -1

        if (
            lastDirection != 0 &&
            direction != lastDirection &&
            now - lastDirectionTime < 650L
        ) {

            showVolumePanel()

            lastTriggerTime = now
            lastDirection = 0
            lastDirectionTime = 0L

        } else {

            lastDirection = direction
            lastDirectionTime = now
        }
    }

    private fun showVolumePanel() {

        val audioManager =
            getSystemService(AUDIO_SERVICE) as AudioManager

        audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            AudioManager.ADJUST_SAME,
            AudioManager.FLAG_SHOW_UI
        )

        val prefs =
            getSharedPreferences(PREFS, MODE_PRIVATE)

        if (!prefs.getBoolean(KEY_VIBRATION, true)) {
            return
        }

        val duration = prefs.getInt(
            KEY_VIBRATION_DURATION,
            100
        ).coerceIn(10, 500)

        val strength = prefs.getInt(
            KEY_VIBRATION_STRENGTH,
            50
        ).coerceIn(1, 100)

        val amplitude =
            (strength * 255 / 100).coerceIn(1, 255)

        val vibrator = if (Build.VERSION.SDK_INT >= 31) {

            (
                getSystemService(VIBRATOR_MANAGER_SERVICE)
                    as VibratorManager
            ).defaultVibrator

        } else {

            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as Vibrator
        }

        if (Build.VERSION.SDK_INT >= 26) {

            vibrator.vibrate(
                VibrationEffect.createOneShot(
                    duration.toLong(),
                    amplitude
                )
            )

        } else {

            @Suppress("DEPRECATION")
            vibrator.vibrate(duration.toLong())
        }
    }

    override fun onAccuracyChanged(
        sensor: Sensor?,
        accuracy: Int
    ) {}

    private fun createNotificationChannel() {

        if (Build.VERSION.SDK_INT >= 26) {

            val channel = NotificationChannel(
                CHANNEL_ID,
                "Shake Volume",
                NotificationManager.IMPORTANCE_LOW
            )

            channel.description =
                "Layanan kontrol volume melalui gerakan"

            val manager =
                getSystemService(NOTIFICATION_SERVICE)
                    as NotificationManager

            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {

        val stopIntent = Intent(
            this,
            ShakeService::class.java
        ).apply {
            action = ACTION_STOP
        }

        val pendingIntent = PendingIntent.getService(
            this,
            100,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Shake Volume aktif")
            .setContentText(
                "Goyangkan HP kiri-kanan untuk membuka volume"
            )
            .setSmallIcon(
                android.R.drawable.ic_lock_silent_mode_off
            )
            .setOngoing(true)
            .addAction(
                android.R.drawable.ic_media_pause,
                "Matikan",
                pendingIntent
            )
            .build()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Layanan tetap berjalan setelah Recent Apps dibersihkan.
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {

        stopSensor()

        screenReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: Exception) {
            }
        }

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
