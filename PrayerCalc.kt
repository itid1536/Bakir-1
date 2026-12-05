package com.bakir.adhan

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

enum class Prayer(val key: String, val ar: String) {
    FAJR("fajr", "الفجر"),
    SUNRISE("sunrise", "الشروق"),
    DHUHR("dhuhr", "الظهر"),
    ASR("asr", "العصر"),
    MAGHRIB("maghrib", "المغرب"),
    ISHA("isha", "العشاء");

    val hasAdhan: Boolean get() = this != SUNRISE
}

enum class CalcMethod(
    val key: String,
    val ar: String,
    val fajr: Double,
    val isha: Double,
    val ishaMinutes: Int = 0
) {
    MWL("mwl", "رابطة العالم الإسلامي (18° / 17°)", 18.0, 17.0),
    EGYPT("egypt", "الهيئة المصرية العامة للمساحة (19.5° / 17.5°)", 19.5, 17.5),
    KARACHI("karachi", "جامعة العلوم الإسلامية بكراتشي (18° / 18°)", 18.0, 18.0),
    UMM_AL_QURA("makkah", "أم القرى - مكة المكرمة (18.5° / 90 دقيقة)", 18.5, 0.0, 90),
    ISNA("isna", "أمريكا الشمالية ISNA (15° / 15°)", 15.0, 15.0)
}

object PrayerCalc {

    private const val KAABA_LAT = 21.4225
    private const val KAABA_LNG = 39.8262

    private fun dsin(d: Double) = sin(Math.toRadians(d))
    private fun dcos(d: Double) = cos(Math.toRadians(d))
    private fun dtan(d: Double) = tan(Math.toRadians(d))
    private fun darcsin(x: Double) = Math.toDegrees(asin(x))
    private fun darccos(x: Double) = Math.toDegrees(acos(x))
    private fun darctan2(y: Double, x: Double) = Math.toDegrees(atan2(y, x))
    private fun darccot(x: Double) = Math.toDegrees(atan2(1.0, x))
    private fun fixAngle(a: Double) = a - 360.0 * floor(a / 360.0)
    private fun fixHour(a: Double) = a - 24.0 * floor(a / 24.0)

    private fun julian(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    /** returns (declination, equation of time in hours) */
    private fun sunPosition(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * dsin(g) + 0.020 * dsin(2 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = fixHour(darctan2(dcos(e) * dsin(l), dcos(l)) / 15.0)
        val eqt = q / 15.0 - ra
        val decl = darcsin(dsin(e) * dsin(l))
        return Pair(decl, eqt)
    }

    fun compute(
        date: LocalDate,
        lat: Double,
        lng: Double,
        zone: ZoneId,
        method: CalcMethod,
        hanafi: Boolean,
        adjust: Map<Prayer, Int>
    ): Map<Prayer, ZonedDateTime> {
        val noon = date.atTime(12, 0).atZone(zone)
        val tz = noon.offset.totalSeconds / 3600.0
        val jDate = julian(date.year, date.monthValue, date.dayOfMonth) - lng / 360.0

        fun midDay(t: Double): Double = fixHour(12.0 - sunPosition(jDate + t).second)

        fun sunAngleTime(angle: Double, t: Double, ccw: Boolean = false): Double {
            val decl = sunPosition(jDate + t).first
            val noonTime = midDay(t)
            val x = (-dsin(angle) - dsin(decl) * dsin(lat)) / (dcos(decl) * dcos(lat))
            val v = darccos(x) / 15.0
            return noonTime + (if (ccw) -v else v)
        }

        fun asrTime(factor: Double, t: Double): Double {
            val decl = sunPosition(jDate + t).first
            val angle = -darccot(factor + dtan(abs(lat - decl)))
            return sunAngleTime(angle, t)
        }

        val factor = if (hanafi) 2.0 else 1.0
        val riseSet = 0.833

        var t = listOf(5.0, 6.0, 12.0, 13.0, 18.0, 18.0, 18.0).map { it / 24.0 }
        var r = DoubleArray(7)
        repeat(2) {
            val prev = t
            r = doubleArrayOf(
                sunAngleTime(method.fajr, prev[0], true),
                sunAngleTime(riseSet, prev[1], true),
                midDay(prev[2]),
                asrTime(factor, prev[3]),
                sunAngleTime(riseSet, prev[4]),
                sunAngleTime(riseSet, prev[5]),
                if (method.ishaMinutes > 0) Double.NaN else sunAngleTime(method.isha, prev[6])
            )
            t = r.mapIndexed { i, v -> if (v.isNaN()) prev[i] else v / 24.0 }
        }

        val off = tz - lng / 15.0
        var fajr = r[0] + off
        var sunrise = r[1] + off
        val dhuhr = r[2] + off
        val asr = r[3] + off
        var sunset = r[4] + off
        var maghrib = r[5] + off
        var isha = r[6] + off

        if (sunrise.isNaN() || sunset.isNaN()) {
            sunrise = dhuhr - 6.0
            sunset = dhuhr + 6.0
            maghrib = sunset
        }
        if (maghrib.isNaN()) maghrib = sunset

        val night = fixHour(sunrise - sunset)
        fun portion(angle: Double) = angle / 60.0 * night

        if (fajr.isNaN() || fixHour(sunrise - fajr) > portion(method.fajr)) {
            fajr = sunrise - portion(method.fajr)
        }
        if (method.ishaMinutes > 0) {
            isha = maghrib + method.ishaMinutes / 60.0
        } else if (isha.isNaN() || fixHour(isha - sunset) > portion(method.isha)) {
            isha = sunset + portion(method.isha)
        }

        fun toZoned(h: Double, p: Prayer): ZonedDateTime {
            val minutes = Math.round(h * 60.0) - 12L * 60L + (adjust[p] ?: 0)
            return noon.plusMinutes(minutes)
        }

        return linkedMapOf(
            Prayer.FAJR to toZoned(fajr, Prayer.FAJR),
            Prayer.SUNRISE to toZoned(sunrise, Prayer.SUNRISE),
            Prayer.DHUHR to toZoned(dhuhr, Prayer.DHUHR),
            Prayer.ASR to toZoned(asr, Prayer.ASR),
            Prayer.MAGHRIB to toZoned(maghrib, Prayer.MAGHRIB),
            Prayer.ISHA to toZoned(isha, Prayer.ISHA)
        )
    }

    /** Bearing from the given point to the Kaaba, degrees clockwise from true north. */
    fun qiblaBearing(lat: Double, lng: Double): Double {
        val phi1 = Math.toRadians(lat)
        val phi2 = Math.toRadians(KAABA_LAT)
        val dl = Math.toRadians(KAABA_LNG - lng)
        val y = sin(dl)
        val x = cos(phi1) * tan(phi2) - sin(phi1) * cos(dl)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    fun distanceToKaabaKm(lat: Double, lng: Double): Double {
        val r = 6371.0
        val p1 = Math.toRadians(lat)
        val p2 = Math.toRadians(KAABA_LAT)
        val dp = p2 - p1
        val dl = Math.toRadians(KAABA_LNG - lng)
        val a = sin(dp / 2) * sin(dp / 2) + cos(p1) * cos(p2) * sin(dl / 2) * sin(dl / 2)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }
}
