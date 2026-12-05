package com.bakir.adhan.ui

import com.bakir.adhan.Store
import java.time.ZonedDateTime
import java.util.Locale

fun fmtTime(t: ZonedDateTime, h24: Boolean): String {
    val h = t.hour
    val m = t.minute
    if (h24) return String.format(Locale.US, "%02d:%02d", h, m)
    val hh = if (h % 12 == 0) 12 else h % 12
    return String.format(Locale.US, "%d:%02d %s", hh, m, if (h < 12) "ص" else "م")
}

fun fmtCountdown(totalSeconds: Long): String {
    val s = if (totalSeconds < 0) 0L else totalSeconds
    return String.format(Locale.US, "%02d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
}

fun placeLabel(store: Store): String =
    store.placeName.ifBlank { String.format(Locale.US, "%.2f°، %.2f°", store.lat, store.lng) }
