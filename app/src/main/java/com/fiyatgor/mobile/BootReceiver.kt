package com.fiyatgor.mobile

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.fiyatgor.mobile.data.PreferencesManager

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val prefs = PreferencesManager(context)
        if (prefs.kioskEnabled) {
            val launch = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(launch)
        }
    }
}
