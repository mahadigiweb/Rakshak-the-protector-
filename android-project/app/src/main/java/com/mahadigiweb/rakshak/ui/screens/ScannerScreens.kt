package com.mahadigiweb.rakshak.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mahadigiweb.rakshak.data.local.QuarantineItemEntity
import com.mahadigiweb.rakshak.data.local.ScanReportEntity
import com.mahadigiweb.rakshak.engine.FileScanResult
import com.mahadigiweb.rakshak.engine.ThreatVerdict
import com.mahadigiweb.rakshak.ui.rakshakStrings
import com.mahadigiweb.rakshak.ui.theme.CrimsonAlert
import com.mahadigiweb.rakshak.ui.theme.EmeraldAccent
import com.mahadigiweb.rakshak.ui.viewmodel.RakshakUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ScanHubScreen(
    state: RakshakUiState,
    initialMode: Int = 0,
    onPickFiles: () -> Unit,
    onPickApk: () -> Unit,
    onQuickScanApps: () -> Unit,
    onRunPrivacyAudit: () -> Unit,
    onOpenAppSettings: (String) -> Unit,
    onQuarantineFile: (FileScanResult) -> Unit
) {
    val copy = rakshakStrings(state.languageCode)
    var selectedMode by remember(initialMode) { mutableIntStateOf(initialMode) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedMode == 0,
                onClick = { selectedMode = 0 },
                label = { Text(copy.scanFiles) }
            )
            FilterChip(
                selected = selectedMode == 1,
                onClick = { selectedMode = 1 },
                label = { Text(copy.apkScanner) }
            )
            FilterChip(
                selected = selectedMode == 2,
                onClick = { selectedMode = 2 },
                label = { Text(copy.installedApps) }
            )
            FilterChip(
                selected = selectedMode == 3,
                onClick = { selectedMode = 3 },
                label = { Text(copy.privacyAdvisor) }
            )
        }

        if (state.isScanning) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        }

        when (selectedMode) {
            0 -> FileScannerScreen(state = state, onPickFiles = onPickFiles, onQuarantine = onQuarantineFile)
            1 -> ApkScannerScreen(state = state, onPickApk = onPickApk)
            2 -> InstalledAppsScreen(state = state, onRefreshApps = onQuickScanApps)
            else -> PrivacyAdvisorScreen(state = state, onRunAudit = onRunPrivacyAudit, onOpenAppSettings = onOpenAppSettings)
        }
    }
}

@Composable
fun FileScannerScreen(
    state: RakshakUiState,
    onPickFiles: () -> Unit,
    onQuarantine: (FileScanResult) -> Unit
) {
    val copy = rakshakStrings(state.languageCode)
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(onClick = onPickFiles, enabled = !state.isScanning, modifier = Modifier.fillMaxWidth()) {
                Text(copy.scanFiles)
            }
        }
        if (state.fileScanResults.isEmpty()) {
            item {
                Text(
                    "Select files from Downloads or device storage to inspect real SHA-256 signatures, YARA byte rules, and disguised executable headers.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(state.fileScanResults) { res ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "${res.fileName} — ${res.verdict} (${res.confidencePercent}%)",
                            fontWeight = FontWeight.Bold,
                            color = if (res.verdict == ThreatVerdict.SAFE) EmeraldAccent else CrimsonAlert
                        )
                        Text("SHA-256: ${res.sha256}", style = MaterialTheme.typography.bodySmall)
                        res.reasons.forEach { reason ->
                            Text("• $reason", style = MaterialTheme.typography.bodySmall)
                        }
                        if (res.verdict == ThreatVerdict.MALICIOUS || res.verdict == ThreatVerdict.SUSPICIOUS) {
                            Button(onClick = { onQuarantine(res) }) {
                                Text("Isolate in Quarantine")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ApkScannerScreen(
    state: RakshakUiState,
    onPickApk: () -> Unit
) {
    val copy = rakshakStrings(state.languageCode)
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(onClick = onPickApk, enabled = !state.isScanning, modifier = Modifier.fillMaxWidth()) {
                Text(copy.selectApkBtn)
            }
        }
        val report = state.apkReport
        if (report == null) {
            item {
                Text(
                    "Select an .apk archive to inspect SHA-256 hash, package metadata, signing certificates, and dangerous permission combinations without installing or executing it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Verdict: ${report.verdict} (${report.confidencePercent}% confidence)", fontWeight = FontWeight.Bold)
                        Text("File: ${report.fileName}")
                        Text("Package: ${report.packageName} · v${report.versionName} (${report.versionCode})")
                        Text("SHA-256: ${report.sha256}", style = MaterialTheme.typography.bodySmall)
                        Text("DEX files: ${report.dexCount} · Native libs: ${report.nativeLibraries.size}")
                        Text("Signing Certs: ${report.signingCertSha256Fingerprints.size}")
                        report.explanations.forEach { reason ->
                            Text("• $reason", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InstalledAppsScreen(
    state: RakshakUiState,
    onRefreshApps: () -> Unit
) {
    val copy = rakshakStrings(state.languageCode)
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Button(onClick = onRefreshApps, enabled = !state.isScanning, modifier = Modifier.fillMaxWidth()) {
                Text(copy.analyzeAppsBtn)
            }
        }
        items(state.installedApps, key = { it.packageName }) { app ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${app.appName} (${app.riskLevel})", fontWeight = FontWeight.SemiBold)
                    Text("${app.packageName} · v${app.versionName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Installer: ${app.installerPackage ?: "Unknown / Sideloaded"}", style = MaterialTheme.typography.bodySmall)
                    Text(app.riskSummary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun PrivacyAdvisorScreen(
    state: RakshakUiState,
    onRunAudit: () -> Unit,
    onOpenAppSettings: (String) -> Unit
) {
    val copy = rakshakStrings(state.languageCode)
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Button(onClick = onRunAudit, enabled = !state.isScanning, modifier = Modifier.fillMaxWidth()) {
                Text(copy.runPrivacyAuditBtn)
            }
        }
        items(state.privacyFindings, key = { it.packageName }) { finding ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(finding.appName, fontWeight = FontWeight.SemiBold)
                    Text(finding.grantedSensitiveCategories.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                    finding.advisoryNotes.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    OutlinedButton(onClick = { onOpenAppSettings(finding.packageName) }) {
                        Text("Open Android App Settings")
                    }
                }
            }
        }
    }
}

@Composable
fun PhishingAndWifiScreen(
    state: RakshakUiState,
    onCheckUrl: (String) -> Unit,
    onRefreshWifi: () -> Unit,
    onToggleDnsVpn: (Boolean) -> Unit
) {
    val copy = rakshakStrings(state.languageCode)
    var urlInput by remember { mutableStateOf("") }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(copy.phishingWeb, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("Enter URL to inspect locally") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(onClick = { onCheckUrl(urlInput) }, enabled = urlInput.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                        Text(copy.analyzeUrlBtn)
                    }
                    state.urlAnalysis?.let { result ->
                        Text("Verdict: ${result.verdict} (${result.host})", fontWeight = FontWeight.SemiBold)
                        result.reasons.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(copy.wifiSecurity, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = onRefreshWifi, modifier = Modifier.fillMaxWidth()) {
                        Text(copy.inspectWifiBtn)
                    }
                    state.wifiStatus?.let { wifi ->
                        Text("SSID: ${wifi.ssidDisplay} · ${wifi.securityStandard}")
                        Text("Risk: ${wifi.riskLevel} · Private DNS: ${if (wifi.privateDnsEnabled) "Active" else "Off"}")
                        wifi.recommendations.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(copy.dnsFilterVpn, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Routes DNS queries locally via 9.9.9.9 only after explicit Android VPN consent.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = state.dnsVpnEnabled, onCheckedChange = onToggleDnsVpn)
                }
            }
        }
    }
}

@Composable
fun QuarantineAndReportsScreen(
    state: RakshakUiState,
    quarantineItems: List<QuarantineItemEntity>,
    reports: List<ScanReportEntity>,
    fileResults: List<FileScanResult>,
    onQuarantineResult: (FileScanResult) -> Unit,
    onRestoreItem: (QuarantineItemEntity) -> Unit,
    onDeleteItem: (QuarantineItemEntity) -> Unit,
    onExportPdf: (ScanReportEntity) -> Unit,
    onOpenActivation: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val copy = rakshakStrings(state.languageCode)
    var pendingDelete by remember { mutableStateOf<QuarantineItemEntity?>(null) }
    val fmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onOpenActivation, modifier = Modifier.weight(1f)) {
                    Text(copy.activationKey)
                }
                OutlinedButton(onClick = onOpenSettings, modifier = Modifier.weight(1f)) {
                    Text(copy.settings)
                }
            }
        }

        if (fileResults.any { it.verdict != ThreatVerdict.SAFE }) {
            item { Text("Recent Flagged Files", fontWeight = FontWeight.Bold) }
            items(fileResults.filter { it.verdict != ThreatVerdict.SAFE }) { res ->
                Card {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("${res.fileName} (${res.verdict})")
                        Button(onClick = { onQuarantineResult(res) }) { Text("Isolate in Quarantine") }
                    }
                }
            }
        }

        item { Text("Quarantine Vault (${quarantineItems.size})", fontWeight = FontWeight.Bold) }
        items(quarantineItems, key = { it.id }) { item ->
            Card {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(item.originalFileName, fontWeight = FontWeight.SemiBold)
                    Text(item.detectionReason, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onRestoreItem(item) }) { Text("Restore") }
                        Button(onClick = { pendingDelete = item }) { Text("Delete Permanently") }
                    }
                }
            }
        }

        item { Text("Security Reports (${reports.size})", fontWeight = FontWeight.Bold) }
        items(reports, key = { it.id }) { report ->
            Card {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${report.scanType} · ${fmt.format(Date(report.completedAtEpochMs))}", fontWeight = FontWeight.SemiBold)
                    Text("Files: ${report.filesInspected} · Apps: ${report.appsAnalyzed} · Threats: ${report.threatsDetected}", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = { onExportPdf(report) }) { Text("Export PDF Report") }
                }
            }
        }
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Confirm Permanent Deletion") },
            text = { Text("Delete '${item.originalFileName}' permanently from encrypted quarantine?") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteItem(item)
                    pendingDelete = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun SettingsScreen(
    state: RakshakUiState,
    onToggleTheme: () -> Unit,
    onSetLanguage: (String) -> Unit,
    onToggleScheduledScan: (Boolean) -> Unit,
    onToggleCloudOptIn: (Boolean) -> Unit,
    onOpenActivation: () -> Unit
) {
    val copy = rakshakStrings(state.languageCode)
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(copy.darkTheme)
                        Switch(checked = state.isDarkTheme, onCheckedChange = { onToggleTheme() })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(copy.scheduledAudit, modifier = Modifier.weight(1f).padding(end = 8.dp))
                        Switch(checked = state.scheduledScanEnabled, onCheckedChange = onToggleScheduledScan)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(copy.cloudLookup, modifier = Modifier.weight(1f).padding(end = 8.dp))
                        Switch(checked = state.cloudLookupOptIn, onCheckedChange = onToggleCloudOptIn)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onSetLanguage("en") }) { Text("English") }
                        OutlinedButton(onClick = { onSetLanguage("mr") }) { Text("मराठी (Marathi)") }
                    }
                }
            }
        }
        item {
            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(copy.appTitle, fontWeight = FontWeight.Bold)
                    Text(copy.developerCredit, style = MaterialTheme.typography.bodySmall)
                    Text("License Tier: ${state.licenseState.tier}", style = MaterialTheme.typography.bodySmall)
                    Button(onClick = onOpenActivation, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        Text(copy.activationKey)
                    }
                }
            }
        }
    }
}
