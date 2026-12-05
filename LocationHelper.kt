package com.bakir.adhan

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal

data class PermState(val location: Boolean, val notifications: Boolean, val exactAlarm: Boolean)

object Perms {
    fun state(ctx: Context): PermState {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return PermState(
            location = LocationHelper.hasPermission(ctx),
            notifications = NotificationManagerCompat.from(ctx).areNotificationsEnabled(),
            exactAlarm = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        )
    }

    private fun launch(ctx: Context, intent: Intent) {
        try {
            ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            // settings screen not available on this device
        }
    }

    fun openNotificationSettings(ctx: Context) = launch(
        ctx,
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
    )

    fun openExactAlarmSettings(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 31) {
            launch(
                ctx,
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}"))
            )
        }
    }

    fun openBatterySettings(ctx: Context) =
        launch(ctx, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
}

object LocationHelper {
    fun hasPermission(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Calls [onResult] once, on the main thread, with a location or null. */
    @SuppressLint("MissingPermission")
    fun request(ctx: Context, onResult: (Location?) -> Unit) {
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val handler = Handler(Looper.getMainLooper())
        val cancel = CancellationSignal()
        var finished = false

        fun lastKnown(): Location? = try {
            lm.getProviders(true).mapNotNull { lm.getLastKnownLocation(it) }.maxByOrNull { it.time }
        } catch (e: SecurityException) {
            null
        }

        fun finish(l: Location?) {
            if (finished) return
            finished = true
            handler.removeCallbacksAndMessages(null)
            cancel.cancel()
            onResult(l)
        }

        val provider = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER).firstOrNull {
            try {
                lm.isProviderEnabled(it)
            } catch (e: Exception) {
                false
            }
        }
        if (provider == null) {
            finish(lastKnown())
            return
        }
        handler.postDelayed({ finish(lastKnown()) }, 20000L)
        try {
            LocationManagerCompat.getCurrentLocation(
                lm, provider, cancel, ContextCompat.getMainExecutor(ctx)
            ) { loc -> finish(loc ?: lastKnown()) }
        } catch (e: SecurityException) {
            finish(lastKnown())
        }
    }
}
