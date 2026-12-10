package com.mahadigiweb.rakshak.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mahadigiweb.rakshak.engine.BoostOptimizationResult
import com.mahadigiweb.rakshak.engine.MobileDeviceInfo
import com.mahadigiweb.rakshak.security.LicenseTier
import com.mahadigiweb.rakshak.ui.rakshakStrings
import com.mahadigiweb.rakshak.ui.theme.AmberWarning
import com.mahadigiweb.rakshak.ui.theme.EmeraldAccent
import com.mahadigiweb.rakshak.ui.viewmodel.RakshakUiState
import java.util.Locale

@Composable
fun BoostAndMobileInfoScreen(
    state: RakshakUiState,
    onRefreshDeviceInfo: () -> Unit,
    onRunRamBoost: () -> Unit,
    onOpenStorageSettings: () -> Unit
) {
    val copy = rakshakStrings(state.languageCode)
    val info: MobileDeviceInfo? = state.mobileInfo
    val boost: BoostOptimizationResult? = state.boostResult
    val wifi = state.wifiStatus

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Live Mobile Status Overview
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = EmeraldAccent)
                        Text(copy.mobileStatusTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    if (info == null) {
                        Text(copy.mobileStatusSubtitle, style = MaterialTheme.typography.bodySmall)
                    } else {
                        val healthIssue = info.isLowMemory || info.storageUsedPercent >= 90 || info.isAdbDebuggingEnabled || info.isTestKeysBuild
                        Text(
                            text = if (healthIssue) "Mobile Status: Review Recommended" else "Mobile Status: Healthy & Responsive",
                            color = if (healthIssue) AmberWarning else EmeraldAccent,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text("Device: ${info.manufacturer} ${info.model} (${info.deviceCode})")
                        Text("Android OS: Android ${info.androidVersion} (API ${info.apiLevel}) · Security Patch: ${info.securityPatchLevel}", style = MaterialTheme.typography.bodySmall)
                        Text("Network Link: ${info.networkTransportLabel} · Uptime: ${info.uptimeLabel}", style = MaterialTheme.typography.bodySmall)
                        wifi?.let {
                            Text(
                                "Wi-Fi Security: ${it.securityStandard} · Private DNS: ${if (it.privateDnsEnabled) "Active" else "Off"}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text(
                            "USB/ADB Debugging: ${if (info.isAdbDebuggingEnabled) "Enabled (Disable when not developing)" else "Off (Secure)"} · Build Tags: ${if (info.isTestKeysBuild) "Test-Keys" else "Release-Keys"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedButton(onClick = onRefreshDeviceInfo, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(copy.refreshStatusBtn)
                    }
                }
            }
        }

        // 2. RAM Cleaner & Mobile Booster
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("RAM Cleaner & Mobile Booster", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    info?.let {
                        val usedBytes = (it.totalRamBytes - it.availableRamBytes).coerceAtLeast(0L)
                        val progress = (it.ramUsedPercent / 100f).coerceIn(0f, 1f)
                        Text(
                            "RAM Used: ${formatGb(usedBytes)} / ${formatGb(it.totalRamBytes)} (${it.ramUsedPercent}%) · Free: ${formatGb(it.availableRamBytes)}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    }
                    Button(
                        onClick = onRunRamBoost,
                        enabled = !state.isScanning,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(copy.boostCleanBtn)
                    }
                    boost?.let { res ->
                        Text(
                            "Cache Cleared: ${formatMb(res.clearedAppCacheBytes)} · Background Processes Signaled: ${res.backgroundProcessesSignaled}",
                            color = EmeraldAccent,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodySmall
                        )
                        res.notes.forEach { note ->
                            Text("• $note", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        // 3. Storage, Battery & Hardware Telemetry
        info?.let { dev ->
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Storage, Battery & Hardware", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "Storage Free: ${formatGb(dev.availableStorageBytes)} / ${formatGb(dev.totalStorageBytes)} (${dev.storageUsedPercent}% used)",
                            style = MaterialTheme.typography.bodySmall
                        )
                        LinearProgressIndicator(
                            progress = { (dev.storageUsedPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.BatteryChargingFull, contentDescription = null, tint = EmeraldAccent, modifier = Modifier.size(18.dp))
                            Text(
                                "Battery: ${dev.batteryPercent}% (${if (dev.isCharging) "Charging" else "Discharging"}) · ${dev.batteryTempCelsius}°C · Power Saver: ${if (dev.isPowerSaveMode) "On" else "Off"}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text("CPU Cores: ${dev.cpuCores} · ABIs: ${dev.supportedAbis}", style = MaterialTheme.typography.bodySmall)
                        Text("Display: ${dev.screenResolution} (${dev.densityDpi} dpi)", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = onOpenStorageSettings, modifier = Modifier.fillMaxWidth()) {
                            Text(copy.openStorageSettings)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ActivationKeyScreen(
    state: RakshakUiState,
    onActivateKey: (String, String) -> Unit,
    onDeactivateKey: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val copy = rakshakStrings(state.languageCode)
    var keyInput by remember { mutableStateOf("") }
    var publicKeyInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(copy.activationKey, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Current Edition: ${state.licenseState.tier} (${state.licenseState.holderName})",
                        fontWeight = FontWeight.SemiBold,
                        color = if (state.licenseState.tier == LicenseTier.PREMIUM) EmeraldAccent else MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it },
                        label = { Text("Signed Activation Key (RKSH1....)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = publicKeyInput,
                        onValueChange = { publicKeyInput = it },
                        label = { Text("MahaDigiweb ECDSA Public Key (Base64 DER)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    state.activationFeedback?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onActivateKey(keyInput, publicKeyInput) },
                            enabled = keyInput.isNotBlank()
                        ) {
                            Text("Verify & Activate")
                        }
                        if (state.licenseState.tier == LicenseTier.PREMIUM) {
                            OutlinedButton(onClick = onDeactivateKey) {
                                Text("Reset License")
                            }
                        }
                    }
                    Text(
                        "Commercial licensing issued by MahaDigiweb (9011133698). Keys are verified cryptographically via ECDSA SHA256withECDSA and stored in Android EncryptedSharedPreferences.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text(copy.settings)
            }
        }
    }
}

private fun formatGb(bytes: Long): String = String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
private fun formatMb(bytes: Long): String = String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
