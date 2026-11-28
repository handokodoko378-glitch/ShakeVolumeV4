package com.jalanberpijak.shakevolume

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.*
import android.view.ViewGroup

class MainActivity : Activity() {

    private val prefs by lazy {
        getSharedPreferences(ShakeService.PREFS, MODE_PRIVATE)
    }

    private lateinit var sensitivityLabel: TextView
    private lateinit var strengthLabel: TextView
    private lateinit var durationLabel: TextView
    private lateinit var strengthBar: SeekBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        buildInterface()
        requestNotificationPermission()
    }

    private fun buildInterface() {

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 28)
        }

        val scroll = ScrollView(this)
        scroll.addView(layout)

        val title = TextView(this).apply {
            text = "Shake Volume"
            textSize = 28f
            setPadding(0, 0, 0, 8)
        }

        val subtitle = TextView(this).apply {
            text = "Kontrol volume cukup dengan menggoyangkan HP."
            textSize = 14f
            setPadding(0, 0, 0, 22)
        }

        layout.addView(title)
        layout.addView(subtitle)

        addSection(layout, "PENGATURAN GOYANGAN")

        sensitivityLabel = addLabel(
            layout,
            "Sensitivitas: ${prefs.getInt(
                ShakeService.KEY_SENSITIVITY, 55
            )}%"
        )

        val sensitivityBar = SeekBar(this).apply {
            max = 99
            progress = prefs.getInt(
                ShakeService.KEY_SENSITIVITY, 55
            ) - 1

            setOnSeekBarChangeListener(listener { value ->
                prefs.edit().putInt(
                    ShakeService.KEY_SENSITIVITY,
                    value + 1
                ).apply()

                sensitivityLabel.text =
                    "Sensitivitas: ${value + 1}%"
            })
        }

        layout.addView(sensitivityBar)

        addSection(layout, "VIBRATION FEEDBACK")

        val vibrationSwitch = Switch(this).apply {
            text = "Aktifkan getaran"
            isChecked = prefs.getBoolean(
                ShakeService.KEY_VIBRATION, true
            )
        }

        layout.addView(vibrationSwitch)

        strengthLabel = addLabel(
            layout,
            "Kekuatan: ${prefs.getInt(
                ShakeService.KEY_VIBRATION_STRENGTH, 50
            )}%"
        )

        strengthBar = SeekBar(this).apply {
            max = 99
            progress = prefs.getInt(
                ShakeService.KEY_VIBRATION_STRENGTH, 50
            ) - 1
            isEnabled = vibrationSwitch.isChecked

            setOnSeekBarChangeListener(listener { value ->
                prefs.edit().putInt(
                    ShakeService.KEY_VIBRATION_STRENGTH,
                    value + 1
                ).apply()

                strengthLabel.text =
                    "Kekuatan: ${value + 1}%"
            })
        }

        layout.addView(strengthBar)

        vibrationSwitch.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean(
                ShakeService.KEY_VIBRATION, checked
            ).apply()

            strengthBar.isEnabled = checked
        }

        durationLabel = addLabel(
            layout,
            "Durasi: ${prefs.getInt(
                ShakeService.KEY_VIBRATION_DURATION, 100
            )} ms"
        )

        val durationBar = SeekBar(this).apply {
            max = 490
            progress = prefs.getInt(
                ShakeService.KEY_VIBRATION_DURATION, 100
            ) - 10

            setOnSeekBarChangeListener(listener { value ->
                val duration = value + 10

                prefs.edit().putInt(
                    ShakeService.KEY_VIBRATION_DURATION,
                    duration
                ).apply()

                durationLabel.text = "Durasi: $duration ms"
            })
        }

        layout.addView(durationBar)

        val testButton = Button(this).apply {
            text = "Tes Getaran"
            setOnClickListener {
                if (vibrationSwitch.isChecked) {
                    testVibration()
                } else {
                    Toast.makeText(
                        this@MainActivity,
                        "Getaran sedang dinonaktifkan",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

        layout.addView(testButton)

        addSection(layout, "PENGATURAN SISTEM")

        val bootSwitch = Switch(this).apply {
            text = "Aktif otomatis setelah HP dinyalakan"
            isChecked = prefs.getBoolean(
                ShakeService.KEY_BOOT, false
            )

            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean(
                    ShakeService.KEY_BOOT, checked
                ).apply()
            }
        }

        layout.addView(bootSwitch)

        addLabel(
            layout,
            "Tema aplikasi mengikuti tema sistem Android secara otomatis."
        )

        addSection(layout, "KONTROL LAYANAN")

        val startButton = Button(this).apply {
            text = "AKTIFKAN SHAKE VOLUME"

            setOnClickListener {
                prefs.edit().putBoolean(
                    ShakeService.KEY_ENABLED, true
                ).apply()

                val intent = Intent(
                    this@MainActivity,
                    ShakeService::class.java
                )

                if (Build.VERSION.SDK_INT >= 26) {
                    startForegroundService(intent)
                } else {
                    startService(intent)
                }

                Toast.makeText(
                    this@MainActivity,
                    "Shake Volume diaktifkan",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        layout.addView(startButton)

        val stopButton = Button(this).apply {
            text = "MATIKAN SHAKE VOLUME"

            setOnClickListener {
                prefs.edit().putBoolean(
                    ShakeService.KEY_ENABLED, false
                ).apply()

                stopService(
                    Intent(
                        this@MainActivity,
                        ShakeService::class.java
                    )
                )

                Toast.makeText(
                    this@MainActivity,
                    "Shake Volume dimatikan",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        layout.addView(stopButton)

        addLabel(
            layout,
            "Shake Volume v1.0\n" +
            "Dibuat untuk POCO F4 dan Android."
        )

        setContentView(scroll)
    }

    private fun addSection(
        layout: LinearLayout,
        text: String
    ) {
        val label = TextView(this).apply {
            this.text = text
            textSize = 16f
            setPadding(0, 22, 0, 10)
        }

        layout.addView(label)
    }

    private fun addLabel(
        layout: LinearLayout,
        text: String
    ): TextView {
        val label = TextView(this).apply {
            this.text = text
            textSize = 14f
            setPadding(0, 10, 0, 6)
        }

        layout.addView(label)
        return label
    }

    private fun listener(
        onChange: (Int) -> Unit
    ) = object : SeekBar.OnSeekBarChangeListener {

        override fun onProgressChanged(
            bar: SeekBar?,
            progress: Int,
            fromUser: Boolean
        ) {
            if (fromUser) onChange(progress)
        }

        override fun onStartTrackingTouch(bar: SeekBar?) {}

        override fun onStopTrackingTouch(bar: SeekBar?) {}
    }

    private fun testVibration() {
        val duration = prefs.getInt(
            ShakeService.KEY_VIBRATION_DURATION, 100
        ).coerceIn(10, 500)

        val strength = prefs.getInt(
            ShakeService.KEY_VIBRATION_STRENGTH, 50
        ).coerceIn(1, 100)

        val amplitude = (strength * 255 / 100).coerceIn(1, 255)

        val vibrator = if (Build.VERSION.SDK_INT >= 31) {
            getSystemService(VIBRATOR_MANAGER_SERVICE)
                .let { it as VibratorManager }
                .defaultVibrator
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

    private fun requestNotificationPermission() {
        if (
            Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                100
            )
        }
    }
}
