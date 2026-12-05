package com.bakir.adhan

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import java.time.ZonedDateTime

class AdhanReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val key = intent.getStringExtra(AdhanService.EXTRA_PRAYER) ?: return
        val prayer = Prayer.values().firstOrNull { it.key == key } ?: return
        val plannedMs = intent.getLongExtra(AdhanScheduler.EXTRA_TIME, 0L)

        // Keep the chain going first.
        AdhanScheduler.schedule(app, ZonedDateTime.now().plusMinutes(1))

        val store = Store(app)
        if (!store.isEnabled(prayer)) return

        Notifier.ensureChannels(app)
        val lateMs = System.currentTimeMillis() - plannedMs
        if (plannedMs > 0 && lateMs > 10 * 60 * 1000L) {
            // The phone was off or the alarm was badly delayed: do not play a late adhan.
            Notifier.alert(app, prayer)
            return
        }
        try {
            ContextCompat.startForegroundService(
                app,
                Intent(app, AdhanService::class.java).putExtra(AdhanService.EXTRA_PRAYER, key)
            )
        } catch (e: Exception) {
            Notifier.alert(app, prayer)
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AdhanScheduler.schedule(context.applicationContext)
    }
}
