package com.bakir.adhan.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bakir.adhan.AdhanPreview
import com.bakir.adhan.CalcMethod
import com.bakir.adhan.Muezzins
import com.bakir.adhan.PermState
import com.bakir.adhan.Perms
import com.bakir.adhan.Prayer
import com.bakir.adhan.Store

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun StatusRow(label: String, ok: Boolean, fixLabel: String, onFix: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            (if (ok) "✓  " else "✗  ") + label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = if (ok) AlignedGreen else MaterialTheme.colorScheme.error
        )
        if (!ok) TextButton(onClick = onFix) { Text(fixLabel) }
    }
}

@Composable
fun SettingsScreen(
    store: Store,
    perms: PermState,
    locating: Boolean,
    onAutoLocation: () -> Unit,
    onManualLocation: () -> Unit,
    onFixNotifications: () -> Unit,
    onFixExactAlarm: () -> Unit
) {
    val ctx = LocalContext.current
    var showMethods by remember { mutableStateOf(false) }
    var playingKey by remember { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) { onDispose { AdhanPreview.stop() } }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "الإعدادات",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Section("الموقع") {
            Text(
                if (store.hasLocation) placeLabel(store) else "لم يُحدَّد بعد",
                style = MaterialTheme.typography.bodyLarge
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onAutoLocation, enabled = !locating) {
                    Text(if (locating) "جارٍ التحديد..." else "تحديث تلقائي")
                }
                OutlinedButton(onClick = onManualLocation) { Text("إدخال يدوي") }
            }
        }

        Section("حساب المواقيت") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { showMethods = true }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("طريقة الحساب", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(store.method.ar, style = MaterialTheme.typography.bodyLarge)
                }
                Text("تغيير", color = MaterialTheme.colorScheme.primary)
            }
            Text("وقت العصر", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!store.hanafi) {
                    Button(onClick = { store.setHanafi(false) }) { Text("الجمهور (ظل = المثل)") }
                    OutlinedButton(onClick = { store.setHanafi(true) }) { Text("الحنفي (ظل = المثلان)") }
                } else {
                    OutlinedButton(onClick = { store.setHanafi(false) }) { Text("الجمهور (ظل = المثل)") }
                    Button(onClick = { store.setHanafi(true) }) { Text("الحنفي (ظل = المثلان)") }
                }
            }
        }

        Section("تعديل الدقائق") {
            Text(
                "لمطابقة تقويم مسجدك أو الجهة الرسمية في بلدك، زِد أو انقص دقائق لكل صلاة.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Prayer.values().forEach { p ->
                val v = store.adjustments[p] ?: 0
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(p.ar, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    OutlinedButton(onClick = { store.setAdjust(p, v - 1) }, enabled = v > -30) { Text("−") }
                    Text(
                        (if (v > 0) "+$v" else "$v") + " د",
                        modifier = Modifier.width(64.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    OutlinedButton(onClick = { store.setAdjust(p, v + 1) }, enabled = v < 30) { Text("+") }
                }
            }
        }

        Section("صوت الأذان") {
            Muezzins.all.forEach { m ->
                Column {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { store.setMuezzin(m.id) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = store.muezzinId == m.id, onClick = { store.setMuezzin(m.id) })
                        Text(m.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(start = 12.dp)) {
                        val normalKey = m.id + "_normal"
                        val fajrKey = m.id + "_fajr"
                        OutlinedButton(onClick = {
                            if (playingKey == normalKey) {
                                AdhanPreview.stop()
                                playingKey = null
                            } else {
                                playingKey = normalKey
                                AdhanPreview.play(ctx, Muezzins.resFor(m, Prayer.DHUHR)) { playingKey = null }
                            }
                        }) { Text(if (playingKey == normalKey) "إيقاف" else "تجربة الأذان") }
                        OutlinedButton(onClick = {
                            if (playingKey == fajrKey) {
                                AdhanPreview.stop()
                                playingKey = null
                            } else {
                                playingKey = fajrKey
                                AdhanPreview.play(ctx, Muezzins.resFor(m, Prayer.FAJR)) { playingKey = null }
                            }
                        }) { Text(if (playingKey == fajrKey) "إيقاف" else "تجربة أذان الفجر") }
                    }
                    if (m.fajrRes == null) {
                        Text(
                            "لا يتوفر لهذا المؤذن أذان فجر، فيُستعمل أذان الفجر لعلي أحمد ملا تلقائياً.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 12.dp, top = 4.dp)
                        )
                    }
                }
            }
            Text(
                "يعلو صوت الأذان وينخفض بمستوى صوت المنبّه في هاتفك.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Section("أذان كل صلاة") {
            Prayer.values().filter { it.hasAdhan }.forEach { p ->
                SwitchRow(p.ar, null, store.isEnabled(p)) { store.setEnabled(p, it) }
            }
        }

        Section("خيارات") {
            SwitchRow(
                "عدم تشغيل الصوت في وضع الصامت أو الاهتزاز",
                "يظهر إشعار فقط بدل الصوت",
                store.respectSilent
            ) { store.setRespectSilent(it) }
            SwitchRow("نظام 24 ساعة", "أوقف المفتاح لعرض الوقت بنظام 12 ساعة", store.use24h) { store.setUse24h(it) }
        }

        Section("الأذونات والبطارية") {
            StatusRow("الموقع", perms.location, "السماح", onAutoLocation)
            StatusRow("الإشعارات", perms.notifications, "تفعيل", onFixNotifications)
            StatusRow("التنبيهات الدقيقة", perms.exactAlarm, "السماح", onFixExactAlarm)
            Text(
                "التطبيق لا يعمل دائماً في الخلفية: يضبط منبّهاً واحداً للأذان القادم فقط، فيحترم وضع توفير البطارية. إن تأخر الأذان على هاتفك، افتح إعدادات البطارية واختر «غير مقيّد» لبَكِر.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(onClick = { Perms.openBatterySettings(ctx) }) { Text("فتح إعدادات البطارية") }
        }

        Section("عن التطبيق") {
            Text(
                "بَكِر لا يجمع أي بيانات، ولا يتطلب حساباً، ولا يملك إذن الإنترنت أصلاً. كل الحسابات تتم على جهازك.",
                style = MaterialTheme.typography.bodyMedium
            )
            Text("الإصدار 1.0.0", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    if (showMethods) {
        AlertDialog(
            onDismissRequest = { showMethods = false },
            confirmButton = { TextButton(onClick = { showMethods = false }) { Text("إغلاق") } },
            title = { Text("طريقة الحساب") },
            text = {
                Column {
                    CalcMethod.values().forEach { m ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    store.setMethod(m.key)
                                    showMethods = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = m == store.method, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text(m.ar)
                        }
                    }
                }
            }
        )
    }
}
