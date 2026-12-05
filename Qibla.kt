package com.bakir.adhan.ui

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bakir.adhan.PrayerCalc
import com.bakir.adhan.Store
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private fun smoothAngle(prev: Float?, new: Float, alpha: Float = 0.15f): Float {
    if (prev == null) return new
    var d = new - prev
    while (d > 180f) d -= 360f
    while (d < -180f) d += 360f
    return (prev + alpha * d + 360f) % 360f
}

/** Magnetic heading in degrees (null until the first reading), plus sensor accuracy. */
@Composable
private fun rememberHeading(): Triple<State<Float?>, State<Int>, Boolean> {
    val ctx = LocalContext.current
    val heading = remember { mutableStateOf<Float?>(null) }
    val accuracy = remember { mutableIntStateOf(SensorManager.SENSOR_STATUS_ACCURACY_HIGH) }
    val sm = remember { ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val sensor = remember { sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) }

    DisposableEffect(Unit) {
        val rot = FloatArray(9)
        val ori = FloatArray(3)
        var smooth: Float? = null
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rot, event.values)
                SensorManager.getOrientation(rot, ori)
                val az = ((Math.toDegrees(ori[0].toDouble()) + 360.0) % 360.0).toFloat()
                smooth = smoothAngle(smooth, az)
                heading.value = smooth
            }

            override fun onAccuracyChanged(s: Sensor?, a: Int) {
                accuracy.intValue = a
            }
        }
        if (sensor != null) sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }
    return Triple(heading, accuracy, sensor != null)
}

@Composable
fun QiblaScreen(store: Store) {
    if (!store.hasLocation) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                "حدّد موقعك أولاً من تبويب المواقيت ليظهر اتجاه القبلة.",
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val bearing = remember(store.lat, store.lng) { PrayerCalc.qiblaBearing(store.lat, store.lng).toFloat() }
    val distance = remember(store.lat, store.lng) { PrayerCalc.distanceToKaabaKm(store.lat, store.lng) }
    val declination = remember(store.lat, store.lng) {
        GeomagneticField(store.lat.toFloat(), store.lng.toFloat(), 0f, System.currentTimeMillis()).declination
    }
    val (headingState, accuracyState, hasSensor) = rememberHeading()
    val magnetic = headingState.value
    val trueHeading: Float? = magnetic?.let { (it + declination + 360f) % 360f }

    val diff: Float? = trueHeading?.let { ((bearing - it + 540f) % 360f) - 180f }
    val aligned = diff != null && abs(diff) < 3f
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(aligned) {
        if (aligned) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "اتجاه القبلة",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth()
        )

        if (hasSensor) {
            CompassDial(
                heading = trueHeading ?: 0f,
                qibla = bearing,
                aligned = aligned,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .padding(8.dp)
            )
            Text(
                if (aligned) "أنت في اتجاه القبلة" else "أدِر الهاتف حتى تتجه علامة الكعبة إلى أعلى",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (aligned) AlignedGreen else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            if (accuracyState.value <= SensorManager.SENSOR_STATUS_ACCURACY_LOW) {
                Text(
                    "دقة البوصلة ضعيفة: حرّك الهاتف في الهواء على شكل رقم 8 للمعايرة، وابتعد عن المعادن والمغناطيس.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            Text(
                "لا يحتوي هذا الجهاز على مستشعر بوصلة. استخدم الزاوية أدناه مع أي بوصلة خارجية.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        Text(
            String.format(Locale.US, "القبلة على زاوية %.0f° من الشمال (باتجاه عقارب الساعة)", bearing),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Text(
            String.format(Locale.US, "المسافة إلى الكعبة المشرفة: %,.0f كم", distance),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "ضع الهاتف أفقياً على كفّك للحصول على أدق قراءة.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun CompassDial(heading: Float, qibla: Float, aligned: Boolean, modifier: Modifier) {
    val ringColor = if (aligned) AlignedGreen else MaterialTheme.colorScheme.outline
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gold = MaterialTheme.colorScheme.primary
    val faceColor = MaterialTheme.colorScheme.surface
    val labelPaint = remember {
        android.graphics.Paint().apply {
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
            isFakeBoldText = true
        }
    }
    labelPaint.color = tickColor.toArgb()

    Canvas(modifier) {
        val c = center
        val r = size.minDimension / 2f * 0.9f
        labelPaint.textSize = r * 0.12f

        drawCircle(faceColor, radius = r, center = c)

        rotate(-heading, pivot = c) {
            drawCircle(ringColor, radius = r, center = c, style = Stroke(width = 8f))
            for (i in 0 until 72) {
                val major = i % 6 == 0
                val a = Math.toRadians(i * 5.0 - 90.0)
                val len = if (major) r * 0.10f else r * 0.05f
                val s = Offset(c.x + (r - len) * cos(a).toFloat(), c.y + (r - len) * sin(a).toFloat())
                val e = Offset(c.x + (r - 6f) * cos(a).toFloat(), c.y + (r - 6f) * sin(a).toFloat())
                drawLine(tickColor, s, e, strokeWidth = if (major) 4f else 2f, cap = StrokeCap.Round)
            }
            drawContext.canvas.nativeCanvas.drawText("ش", c.x, c.y - r + r * 0.34f, labelPaint)
        }

        rotate(qibla - heading, pivot = c) {
            drawLine(
                gold,
                start = c,
                end = Offset(c.x, c.y - r * 0.62f),
                strokeWidth = 12f,
                cap = StrokeCap.Round
            )
            val box = r * 0.17f
            drawRect(
                Color(0xFF111111),
                topLeft = Offset(c.x - box / 2f, c.y - r * 0.62f - box),
                size = Size(box, box)
            )
            drawRect(
                gold,
                topLeft = Offset(c.x - box / 2f, c.y - r * 0.62f - box * 0.72f),
                size = Size(box, box * 0.12f)
            )
        }

        drawCircle(gold, radius = r * 0.05f, center = c)

        // fixed marker showing where the top of the phone points
        drawLine(
            if (aligned) AlignedGreen else gold,
            start = Offset(c.x, c.y - r - 14f),
            end = Offset(c.x, c.y - r + 22f),
            strokeWidth = 10f,
            cap = StrokeCap.Round
        )
    }
}
