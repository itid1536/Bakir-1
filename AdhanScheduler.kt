package com.bakir.adhan

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Keeps exactly one alarm: the next enabled adhan. When it fires, the receiver
 * schedules the following one, so the chain continues without a background service.
 */
object AdhanScheduler {
    const val ACTION = "com.bakir.adhan.ACTION_ADHAN"
    const val EXTRA_TIME = "time_ms"

    private fun pendingIntent(app: Context, prayer: Prayer?, timeMs: Long): PendingIntent {
        val i = Intent(app, AdhanReceiver::class.java).setAction(ACTION)
        if (prayer != null) {
            i.putExtra(AdhanService.EXTRA_PRAYER, prayer.key)
            i.putExtra(EXTRA_TIME, timeMs)
        }
        return PendingIntent.getBroadcast(
            app, 100, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun nextAdhan(store: Store, from: ZonedDateTime): Pair<Prayer, ZonedDateTime>? {
        if (!store.hasLocation) return null
        val zone: ZoneId = ZoneId.systemDefault()
        val start = from.withZoneSameInstant(zone).toLocalDate()
        for (dayOffset in 0..2) {
            val times = PrayerCalc.compute(
                start.plusDays(dayOffset.toLong()), store.lat, store.lng, zone,
                store.method, store.hanafi, store.adjustments
            )
            for (p in Prayer.values()) {
                if (!p.hasAdhan || !store.isEnabled(p)) continue
                val t = times.getValue(p)
                if (t.isAfter(from)) return Pair(p, t)
            }
        }
        return null
    }

    fun schedule(context: Context, from: ZonedDateTime = ZonedDateTime.now()) {
        val app = context.applicationContext
        val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pendingIntent(app, null, 0L))

        val store = Store(app)
        val next = nextAdhan(store, from) ?: return
        val whenMs = next.second.toInstant().toEpochMilli()
        val pi = pendingIntent(app, next.first, whenMs)

        val canExact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        try {
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMs, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMs, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMs, pi)
        }
    }
}
