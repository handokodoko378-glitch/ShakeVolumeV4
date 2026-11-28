package com.jalanberpijak.shakevolume

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(
        context: Context,
        intent: Intent?
    ) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) {
            return
        }

        val prefs = context.getSharedPreferences(
            ShakeService.PREFS,
            Context.MODE_PRIVATE
        )

        val bootEnabled = prefs.getBoolean(
            ShakeService.KEY_BOOT,
            false
        )

        val serviceEnabled = prefs.getBoolean(
            ShakeService.KEY_ENABLED,
            false
        )

        if (!bootEnabled || !serviceEnabled) {
            return
        }

        val serviceIntent = Intent(
            context,
            ShakeService::class.java
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }
    }
}
