package com.bakir.adhan.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.bakir.adhan.LocationHelper
import com.bakir.adhan.Perms
import com.bakir.adhan.Store

@Composable
fun BakirApp(store: Store) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        BakirContent(store)
    }
}

@Composable
private fun BakirContent(store: Store) {
    val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var resumeTick by remember { mutableIntStateOf(0) }
    var locating by remember { mutableStateOf(false) }
    var locError by remember { mutableStateOf<String?>(null) }
    var showManual by remember { mutableStateOf(false) }

    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val perms = remember(resumeTick) { Perms.state(ctx) }

    fun fetchLocation() {
        locating = true
        locError = null
        LocationHelper.request(ctx) { loc ->
            locating = false
            if (loc != null) {
                store.setLocation(loc.latitude, loc.longitude, "")
            } else {
                locError = "تعذّر تحديد موقعك. تأكد من تشغيل خدمة الموقع في الهاتف، أو أدخل الإحداثيات يدوياً."
            }
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        resumeTick++
        if (result.values.any { it }) {
            fetchLocation()
        } else {
            locError = "لم يُمنح إذن الموقع. يمكنك إدخال الإحداثيات يدوياً."
        }
    }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { resumeTick++ }

    val onAutoLocation = {
        if (LocationHelper.hasPermission(ctx)) {
            fetchLocation()
        } else {
            locationLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
            )
        }
    }
    val onFixNotifications = {
        if (Build.VERSION.SDK_INT >= 33 && !store.askedNotifications) {
            store.markAskedNotifications()
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            Perms.openNotificationSettings(ctx)
        }
    }
    val onFixExactAlarm = { Perms.openExactAlarmSettings(ctx) }
    val onManualLocation = { showManual = true }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0, onClick = { tab = 0 },
                    icon = { Icon(Icons.Default.Home, contentDescription = null) },
                    label = { Text("المواقيت") }
                )
                NavigationBarItem(
                    selected = tab == 1, onClick = { tab = 1 },
                    icon = { Icon(Icons.Default.Place, contentDescription = null) },
                    label = { Text("القبلة") }
                )
                NavigationBarItem(
                    selected = tab == 2, onClick = { tab = 2 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text("الإعدادات") }
                )
            }
        }
    ) { inner ->
        Box(Modifier.padding(inner)) {
            when (tab) {
                0 -> HomeScreen(
                    store, perms, locating, locError,
                    onAutoLocation, onManualLocation, onFixNotifications, onFixExactAlarm
                )
                1 -> QiblaScreen(store)
                else -> SettingsScreen(
                    store, perms, locating,
                    onAutoLocation, onManualLocation, onFixNotifications, onFixExactAlarm
                )
            }
        }
    }

    if (showManual) {
        ManualLocationDialog(
            initialLat = if (store.hasLocation) store.lat.toString() else "",
            initialLng = if (store.hasLocation) store.lng.toString() else "",
            initialName = store.placeName,
            onDismiss = { showManual = false },
            onSave = { lat, lng, name ->
                store.setLocation(lat, lng, name)
                locError = null
                showManual = false
            }
        )
    }
}

@Composable
private fun ManualLocationDialog(
    initialLat: String,
    initialLng: String,
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (Double, Double, String) -> Unit
) {
    var lat by remember { mutableStateOf(initialLat) }
    var lng by remember { mutableStateOf(initialLng) }
    var name by remember { mutableStateOf(initialName) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إدخال الموقع يدوياً") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("اسم المدينة (اختياري)") }, singleLine = true
                )
                OutlinedTextField(
                    value = lat, onValueChange = { lat = it },
                    label = { Text("خط العرض، مثال: 36.75") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                )
                OutlinedTextField(
                    value = lng, onValueChange = { lng = it },
                    label = { Text("خط الطول، مثال: 3.06") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                )
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val la = lat.trim().replace(',', '.').toDoubleOrNull()
                val lo = lng.trim().replace(',', '.').toDoubleOrNull()
                if (la == null || lo == null || la < -90.0 || la > 90.0 || lo < -180.0 || lo > 180.0) {
                    error = "أدخل أرقاماً صحيحة: خط العرض بين -90 و90، وخط الطول بين -180 و180."
                } else {
                    onSave(la, lo, name.trim())
                }
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
