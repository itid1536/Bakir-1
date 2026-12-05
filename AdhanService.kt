package com.bakir.adhan

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat

object Notifier {
    const val CH_PLAYING = "adhan_playing"
    const val CH_ALERT = "prayer_alert"
    const val ID_PLAYING = 1001
    const val ID_ALERT = 1002

    fun ensureChannels(ctx: Context) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val playing = NotificationChannel(CH_PLAYING, "تشغيل الأذان", NotificationManager.IMPORTANCE_LOW)
        playing.setSound(null, null)
        nm.createNotificationChannel(playing)
        nm.createNotificationChannel(
            NotificationChannel(CH_ALERT, "تنبيه دخول وقت الصلاة", NotificationManager.IMPORTANCE_HIGH)
        )
    }

    private fun openApp(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 0, Intent(ctx, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    fun playing(ctx: Context, prayer: Prayer): Notification {
        val stop = PendingIntent.getService(
            ctx, 2,
            Intent(ctx, AdhanService::class.java).setAction(AdhanService.ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(ctx, CH_PLAYING)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("حان الآن موعد صلاة ${prayer.ar}")
            .setContentText("بَكِر")
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(openApp(ctx))
            .addAction(0, "إيقاف الأذان", stop)
            .build()
    }

    /** A normal notification (no adhan audio). Used in silent mode or when audio cannot start. */
    fun alert(ctx: Context, prayer: Prayer) {
        ensureChannels(ctx)
        val n = NotificationCompat.Builder(ctx, CH_ALERT)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("حان الآن موعد صلاة ${prayer.ar}")
            .setContentText("بَكِر")
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openApp(ctx))
            .build()
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(ID_ALERT, n)
    }
}

/** Plays the adhan, then stops itself. Holds the CPU awake only while the audio plays. */
class AdhanService : Service() {
    companion object {
        const val EXTRA_PRAYER = "prayer"
        const val ACTION_STOP = "com.bakir.adhan.ACTION_STOP"
    }

    private var player: MediaPlayer? = null
    private var focusRequest: AudioFocusRequest? = null
    private var audioManager: AudioManager? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            finish()
            return START_NOT_STICKY
        }
        val prayer = Prayer.values().firstOrNull { it.key == intent?.getStringExtra(EXTRA_PRAYER) }
            ?: Prayer.DHUHR

        Notifier.ensureChannels(this)
        try {
            val n = Notifier.playing(this, prayer)
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(Notifier.ID_PLAYING, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(Notifier.ID_PLAYING, n)
            }
        } catch (e: Exception) {
            Notifier.alert(this, prayer)
            stopSelf()
            return START_NOT_STICKY
        }

        val store = Store(this)
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager = am
        if (store.respectSilent && am.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            Notifier.alert(this, prayer)
            stopSelf()
            return START_NOT_STICKY
        }
        startPlayback(store, prayer, am)
        return START_NOT_STICKY
    }

    private fun startPlayback(store: Store, prayer: Prayer, am: AudioManager) {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attrs)
            .build()
        am.requestAudioFocus(req)
        focusRequest = req
        try {
            val res = Muezzins.resFor(Muezzins.byId(store.muezzinId), prayer)
            val afd = resources.openRawResourceFd(res)
            val mp = MediaPlayer()
            mp.setAudioAttributes(attrs)
            mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            mp.setWakeMode(applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
            mp.setOnCompletionListener { finish() }
            mp.setOnErrorListener { _, _, _ ->
                finish()
                true
            }
            mp.prepare()
            mp.start()
            player = mp
        } catch (e: Exception) {
            finish()
        }
    }

    private fun cleanup() {
        player?.let {
            try {
                it.stop()
            } catch (e: Exception) {
                // ignore
            }
            it.release()
        }
        player = null
        focusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    private fun finish() {
        cleanup()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }
}

/** In-app sample playback from the settings screen. */
object AdhanPreview {
    private var player: MediaPlayer? = null

    fun play(ctx: Context, res: Int, onDone: () -> Unit) {
        stop()
        try {
            val afd = ctx.resources.openRawResourceFd(res)
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            mp.setOnCompletionListener {
                stop()
                onDone()
            }
            mp.prepare()
            mp.start()
            player = mp
        } catch (e: Exception) {
            stop()
            onDone()
        }
    }

    fun stop() {
        player?.let {
            try {
                it.stop()
            } catch (e: Exception) {
                // ignore
            }
            it.release()
        }
        player = null
    }
}
