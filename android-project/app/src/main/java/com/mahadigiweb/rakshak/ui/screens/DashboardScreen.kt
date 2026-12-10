package com.mahadigiweb.rakshak.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mahadigiweb.rakshak.data.local.ScanReportEntity
import com.mahadigiweb.rakshak.data.local.SignatureDbMetadataEntity
import com.mahadigiweb.rakshak.ui.theme.EmeraldAccent
import com.mahadigiweb.rakshak.ui.viewmodel.RakshakUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    state: RakshakUiState,
    latestReport: ScanReportEntity?,
    signatureMeta: SignatureDbMetadataEntity?,
    onQuickScan: () -> Unit,
    onSelectFilesScan: () -> Unit,
    onOpenApkScanner: () -> Unit,
    onOpenInstalledApps: () -> Unit,
    onOpenPrivacyAdvisor: () -> Unit
) {
    val formatter = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
    val lastScanLabel = latestReport?.let { formatter.format(Date(it.completedAtEpochMs)) } ?: "No scan executed yet"

    // Honest score: only reflects completed scans & real risk findings, never fabricated 100% protection
    val securityScore = when {
        latestReport == null -> null
        latestReport.threatsDetected == 0 -> 92
        latestReport.threatsDetected <= 2 -> 68
        else -> 42
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = "Rakshak Shield",
                        tint = if (latestReport?.threatsDetected == 0) EmeraldAccent else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                    Column {
                        Text(
                            text = "RAKSHAK – THE PROTECTOR",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Developed by MahaDigiweb · 9011133698",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = if (securityScore != null) {
                        "Security Score: $securityScore / 100 (Derived from latest verified scan)"
                    } else {
                        "Security Score: Unverified — Run Quick Scan or File Scan to establish baseline"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )

                Text(
                    text = "Last Scan: $lastScanLabel · Signature DB: v${signatureMeta?.version ?: 1} (${signatureMeta?.signatureCount ?: 1} local indicators)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (state.isScanning) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                Text(
                    text = state.scanStatusMessage,
                    style = MaterialTheme.typography.bodyMedium
                )

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onQuickScan,
                        enabled = !state.isScanning,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Quick Scan")
                    }
                    OutlinedButton(
                        onClick = onSelectFilesScan,
                        enabled = !state.isScanning,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Scan Files")
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            ActionTile(
                title = "APK Scanner",
                subtitle = "Inspect manifest & certs",
                icon = Icons.Default.FolderZip,
                onClick = onOpenApkScanner,
                modifier = Modifier.weight(1f)
            )
            ActionTile(
                title = "Installed Apps",
                subtitle = "Permissions & risk",
                icon = Icons.Default.Apps,
                onClick = onOpenInstalledApps,
                modifier = Modifier.weight(1f)
            )
        }

        ActionTile(
            title = "Privacy Advisor",
            subtitle = "Audit Camera, Mic, Location, Contacts & SMS access",
            icon = Icons.Default.PrivacyTip,
            onClick = onOpenPrivacyAdvisor,
            modifier = Modifier.fillMaxWidth()
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Transparency Notice: Android sandboxing restricts apps from reading other apps' private data. Rakshak evaluates installed package metadata, user-selected files, and APK archives without claiming 100% malware detection.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(14.dp)
            )
        }
    }
}

@Composable
private fun ActionTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(2.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
