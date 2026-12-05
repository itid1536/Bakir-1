package com.bakir.adhan.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bakir.adhan.PermState
import com.bakir.adhan.Prayer
import com.bakir.adhan.PrayerCalc
import com.bakir.adhan.Store
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(
    store: Store,
    perms: PermState,
    locating: Boolean,
    locError: String?,
    onAutoLocation: () -> Unit,
    onManualLocation: () -> Unit,
    onFixNotifications: () -> Unit,
    onFixExactAlarm: () -> Unit
) {
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = ZonedDateTime.now()
            delay(1000L - (System.currentTimeMillis() % 1000L) + 20L)
        }
    }
    val dateFmt = remember {
        DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.forLanguageTag("ar-u-nu-latn"))
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column {
            Text(
                "بَكِر",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                now.format(dateFmt),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (!store.hasLocation) {
            LocationSetupCard(locating, locError, onAutoLocation, onManualLocation)
            return@Column
        }

        val zone = now.zone
        val today = now.toLocalDate()
        val todayTimes = remember(store.lat, store.lng, store.method, store.hanafi, store.adjustments, today) {
            PrayerCalc.compute(today, store.lat, store.lng, zone, store.method, store.hanafi, store.adjustments)
        }
        val tomorrowTimes = remember(store.lat, store.lng, store.method, store.hanafi, store.adjustments, today) {
            PrayerCalc.compute(today.plusDays(1), store.lat, store.lng, zone, store.method, store.hanafi, store.adjustments)
        }

        val five = listOf(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA)
        val nextToday = five.firstOrNull { todayTimes.getValue(it).isAfter(now) }
        val nextPrayer = nextToday ?: Prayer.FAJR
        val nextTime = if (nextToday != null) todayTimes.getValue(nextToday) else tomorrowTimes.getValue(Prayer.FAJR)
        val remaining = Duration.between(now, nextTime).seconds

        if (!perms.notifications || !perms.exactAlarm) {
            PermissionBanner(perms, onFixNotifications, onFixExactAlarm)
        }

        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "الصلاة القادمة",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    nextPrayer.ar,
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    fmtCountdown(remaining),
                    style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    "الساعة " + fmtTime(nextTime, store.use24h),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        Text(
            "فعّل المفتاح بجانب كل صلاة لتشغيل الأذان عند دخول وقتها",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Prayer.values().forEach { p ->
            PrayerRow(
                prayer = p,
                time = todayTimes.getValue(p),
                highlighted = nextToday == p,
                h24 = store.use24h,
                adhanOn = if (p.hasAdhan) store.isEnabled(p) else null,
                onToggle = { store.setEnabled(p, it) }
            )
        }

        Text(
            placeLabel(store) + "  |  " + store.method.ar,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PrayerRow(
    prayer: Prayer,
    time: ZonedDateTime,
    highlighted: Boolean,
    h24: Boolean,
    adhanOn: Boolean?,
    onToggle: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = if (highlighted) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        tonalElevation = 1.dp
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                prayer.ar,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Normal
            )
            Text(
                fmtTime(time, h24),
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.width(12.dp))
            if (adhanOn != null) {
                Switch(checked = adhanOn, onCheckedChange = onToggle)
            } else {
                Spacer(Modifier.width(52.dp))
            }
        }
    }
}

@Composable
private fun LocationSetupCard(
    locating: Boolean,
    error: String?,
    onAuto: () -> Unit,
    onManual: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("حدّد موقعك لتظهر المواقيت", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "نحتاج موقعك التقريبي مرة واحدة فقط لحساب المواقيت واتجاه القبلة. يبقى الموقع على جهازك ولا يُرسل إلى أي جهة، وبعدها يعمل التطبيق دون إنترنت.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (error != null) {
                Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            if (locating) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.width(24.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("جارٍ تحديد الموقع...")
                }
            } else {
                Button(onClick = onAuto, modifier = Modifier.fillMaxWidth()) { Text("تحديد موقعي تلقائياً") }
                OutlinedButton(onClick = onManual, modifier = Modifier.fillMaxWidth()) { Text("إدخال الإحداثيات يدوياً") }
            }
        }
    }
}

@Composable
private fun PermissionBanner(perms: PermState, onNotif: () -> Unit, onExact: () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "لضمان سماع الأذان في وقته",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            if (!perms.exactAlarm) {
                Text(
                    "اسمح بالتنبيهات الدقيقة، وإلا قد يتأخر الأذان بضع دقائق.",
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedButton(onClick = onExact) { Text("السماح بالتنبيهات الدقيقة") }
            }
            if (!perms.notifications) {
                Text(
                    "فعّل الإشعارات ليظهر زر إيقاف الأذان وتنبيه دخول الوقت.",
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedButton(onClick = onNotif) { Text("تفعيل الإشعارات") }
            }
        }
    }
}
