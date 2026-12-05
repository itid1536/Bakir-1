package com.bakir.adhan

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** All settings, kept only on the device (SharedPreferences). */
class Store(context: Context) {
    private val app: Context = context.applicationContext
    private val sp = app.getSharedPreferences("bakir_prefs", Context.MODE_PRIVATE)

    var hasLocation by mutableStateOf(sp.getString("lat", null) != null && sp.getString("lng", null) != null)
        private set
    var lat by mutableStateOf(sp.getString("lat", null)?.toDoubleOrNull() ?: 0.0)
        private set
    var lng by mutableStateOf(sp.getString("lng", null)?.toDoubleOrNull() ?: 0.0)
        private set
    var placeName by mutableStateOf(sp.getString("place", "") ?: "")
        private set

    var methodKey by mutableStateOf(sp.getString("method", CalcMethod.MWL.key) ?: CalcMethod.MWL.key)
        private set
    var hanafi by mutableStateOf(sp.getBoolean("hanafi", false))
        private set
    var adjustments: Map<Prayer, Int> by mutableStateOf(
        Prayer.values().associateWith { sp.getInt("adj_${it.key}", 0) }
    )
        private set
    var enabled: Map<Prayer, Boolean> by mutableStateOf(
        Prayer.values().associateWith { sp.getBoolean("on_${it.key}", true) }
    )
        private set
    var muezzinId by mutableStateOf(sp.getString("muezzin", Muezzins.all[0].id) ?: Muezzins.all[0].id)
        private set
    var respectSilent by mutableStateOf(sp.getBoolean("silent", true))
        private set
    var use24h by mutableStateOf(sp.getBoolean("h24", true))
        private set
    var askedNotifications by mutableStateOf(sp.getBoolean("asked_notif", false))
        private set

    val method: CalcMethod
        get() = CalcMethod.values().firstOrNull { it.key == methodKey } ?: CalcMethod.MWL

    fun isEnabled(p: Prayer): Boolean = enabled[p] ?: true

    fun setLocation(newLat: Double, newLng: Double, name: String) {
        sp.edit()
            .putString("lat", newLat.toString())
            .putString("lng", newLng.toString())
            .putString("place", name)
            .apply()
        lat = newLat
        lng = newLng
        placeName = name
        hasLocation = true
        AdhanScheduler.schedule(app)
    }

    fun setMethod(key: String) {
        sp.edit().putString("method", key).apply()
        methodKey = key
        AdhanScheduler.schedule(app)
    }

    fun setHanafi(value: Boolean) {
        sp.edit().putBoolean("hanafi", value).apply()
        hanafi = value
        AdhanScheduler.schedule(app)
    }

    fun setAdjust(p: Prayer, minutes: Int) {
        val v = minutes.coerceIn(-30, 30)
        sp.edit().putInt("adj_${p.key}", v).apply()
        adjustments = adjustments + (p to v)
        AdhanScheduler.schedule(app)
    }

    fun setEnabled(p: Prayer, value: Boolean) {
        sp.edit().putBoolean("on_${p.key}", value).apply()
        enabled = enabled + (p to value)
        AdhanScheduler.schedule(app)
    }

    fun setMuezzin(id: String) {
        sp.edit().putString("muezzin", id).apply()
        muezzinId = id
    }

    fun setRespectSilent(value: Boolean) {
        sp.edit().putBoolean("silent", value).apply()
        respectSilent = value
    }

    fun setUse24h(value: Boolean) {
        sp.edit().putBoolean("h24", value).apply()
        use24h = value
    }

    fun markAskedNotifications() {
        sp.edit().putBoolean("asked_notif", true).apply()
        askedNotifications = true
    }
}
