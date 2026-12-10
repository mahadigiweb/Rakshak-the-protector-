package com.mahadigiweb.rakshak.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mahadigiweb.rakshak.engine.BoostOptimizationResult
import com.mahadigiweb.rakshak.engine.MobileDeviceInfo
import com.mahadigiweb.rakshak.security.LicenseTier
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
    val info: MobileDeviceInfo? = state.mobileInfo
    val boost: BoostOptimizationResult? = state.boostResult

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("RAM Cleaner & Mobile Booster", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    info?.let {
                        val usedBytes = (it.totalRamBytes - it.availableRamBytes).coerceAtLeast(0L)
                        val progress = if (it.totalRamBytes > 0) usedBytes.toFloat() / it.totalRamBytes.toFloat() else 0f
                        Text(
                            "RAM Used: ${formatGb(usedBytes)} / ${formatGb(it.totalRamBytes)} · Available: ${formatGb(it.availableRamBytes)}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onRunRamBoost,
                            enabled = !state.isScanning,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Boost & Clean Cache")
                        }
                        OutlinedButton(onClick = onRefreshDeviceInfo, modifier = Modifier.weight(1f)) {
                            Text("Refresh Telemetry")
                        }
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

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Mobile Information", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (info == null) {
                        Text("Tap 'Refresh Telemetry' to read live hardware and OS metrics.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text("Device: ${info.manufacturer} ${info.model} (${info.deviceCode})")
                        Text("Android OS: Android ${info.androidVersion} (API ${info.apiLevel})")
                        Text("CPU Cores: ${info.cpuCores} · ABIs: ${info.supportedAbis}", style = MaterialTheme.typography.bodySmall)
                        Text("Storage Free: ${formatGb(info.availableStorageBytes)} / ${formatGb(info.totalStorageBytes)}", style = MaterialTheme.typography.bodySmall)
                        Text("Battery: ${info.batteryPercent}% (${if (info.isCharging) "Charging" else "Discharging"}) · ${info.batteryTempCelsius}°C", style = MaterialTheme.typography.bodySmall)
                        Text("Power Saver: ${if (info.isPowerSaveMode) "Active" else "Off"} · Display: ${info.screenResolution} (${info.densityDpi} dpi)", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = onOpenStorageSettings, modifier = Modifier.padding(top = 6.dp)) {
                            Text("Open Android Storage Settings")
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
    onActivateKey: (String) -> Unit,
    onDeactivateKey: () -> Unit
) {
    var keyInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("RAKSHAK PRO Activation Key", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Current Edition: ${state.licenseState.tier} (${state.licenseState.holderName})",
                        fontWeight = FontWeight.SemiBold,
                        color = if (state.licenseState.tier == LicenseTier.PREMIUM) EmeraldAccent else MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it },
                        label = { Text("Enter Signed Activation Key (RKSH1....)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    state.activationFeedback?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { onActivateKey(keyInput) }, enabled = keyInput.isNotBlank()) {
                            Text("Verify & Activate")
                        }
                        if (state.licenseState.tier == LicenseTier.PREMIUM) {
                            OutlinedButton(onClick = onDeactivateKey) {
                                Text("Reset License")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatGb(bytes: Long): String = String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
private fun formatMb(bytes: Long): String = String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
