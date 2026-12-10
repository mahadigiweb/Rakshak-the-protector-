package com.mahadigiweb.rakshak.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.mahadigiweb.rakshak.ui.viewmodel.RakshakUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ApkScannerScreen(
    state: RakshakUiState,
    onPickApk: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(onClick = onPickApk, modifier = Modifier.fillMaxWidth()) {
                Text("Select APK File from Device Storage")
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
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Button(onClick = onRefreshApps, modifier = Modifier.fillMaxWidth()) {
                Text("Analyze Installed Applications")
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
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Button(onClick = onRunAudit, modifier = Modifier.fillMaxWidth()) {
                Text("Audit Sensitive App Permissions")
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
    onRefreshWifi: () -> Unit
) {
    var urlInput by remember { mutableStateOf("") }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Phishing & URL Reputation Check", fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("Enter URL to inspect locally") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(onClick = { onCheckUrl(urlInput) }, enabled = urlInput.isNotBlank()) {
                        Text("Analyze URL Locally")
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
                    Text("Wi-Fi Security Analyzer", fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = onRefreshWifi) { Text("Inspect Current Wi-Fi") }
                    state.wifiStatus?.let { wifi ->
                        Text("SSID: ${wifi.ssidDisplay} · ${wifi.securityStandard}")
                        Text("Risk: ${wifi.riskLevel} · Private DNS: ${if (wifi.privateDnsEnabled) "Active" else "Off"}")
                        wifi.recommendations.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }
    }
}

@Composable
fun QuarantineAndReportsScreen(
    quarantineItems: List<QuarantineItemEntity>,
    reports: List<ScanReportEntity>,
    fileResults: List<FileScanResult>,
    onQuarantineResult: (FileScanResult) -> Unit,
    onRestoreItem: (QuarantineItemEntity) -> Unit,
    onDeleteItem: (QuarantineItemEntity) -> Unit,
    onExportPdf: (ScanReportEntity) -> Unit
) {
    var pendingDelete by remember { mutableStateOf<QuarantineItemEntity?>(null) }
    val fmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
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
    onToggleCloudOptIn: (Boolean) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Dark Navy Theme")
                        Switch(checked = state.isDarkTheme, onCheckedChange = { onToggleTheme() })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Scheduled Daily App Audit (WorkManager)")
                        Switch(checked = state.scheduledScanEnabled, onCheckedChange = onToggleScheduledScan)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Cloud Hash Intelligence (SHA-256 Only)")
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
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("RAKSHAK – THE PROTECTOR", fontWeight = FontWeight.Bold)
                    Text("Developed by MahaDigiweb · Contact: 9011133698", style = MaterialTheme.typography.bodySmall)
                    Text("License Tier: ${state.licenseState.tier}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
