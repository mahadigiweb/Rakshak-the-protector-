package com.mahadigiweb.rakshak.ui.screens

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mahadigiweb.rakshak.data.local.ScanReportEntity
import com.mahadigiweb.rakshak.data.local.SignatureDbMetadataEntity
import com.mahadigiweb.rakshak.ui.rakshakStrings
import com.mahadigiweb.rakshak.ui.theme.AmberWarning
import com.mahadigiweb.rakshak.ui.theme.CrimsonAlert
import com.mahadigiweb.rakshak.ui.theme.EmeraldAccent
import com.mahadigiweb.rakshak.ui.viewmodel.RakshakUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    state: RakshakUiState,
    latestReport: ScanReportEntity?,
    quarantineCount: Int,
    signatureMeta: SignatureDbMetadataEntity?,
    onQuickScan: () -> Unit,
    onFullScan: () -> Unit,
    onSelectFilesScan: () -> Unit,
    onOpenApkScanner: () -> Unit,
    onOpenInstalledApps: () -> Unit,
    onOpenPrivacyAdvisor: () -> Unit,
    onOpenMobileStatus: () -> Unit,
    onOpenWebWifi: () -> Unit,
    onOpenVaultReports: () -> Unit,
    onOpenActivation: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val copy = rakshakStrings(state.languageCode)
    val formatter = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
    val lastScanLabel = latestReport?.let { formatter.format(Date(it.completedAtEpochMs)) } ?: copy.noScanYet

    // Honest score: derived only from completed scans and live findings, never fabricated 100%
    val securityScore = when {
        latestReport == null -> null
        latestReport.threatsDetected == 0 && quarantineCount == 0 -> 94
        latestReport.threatsDetected <= 2 -> 68
        else -> 42
    }
    val animatedScore by animateFloatAsState(
        targetValue = (securityScore ?: 0) / 100f,
        label = "securityScoreProgress"
    )

    val info = state.mobileInfo

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Primary Hero Protection & Scan Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = copy.appTitle,
                        tint = when {
                            latestReport == null -> MaterialTheme.colorScheme.primary
                            latestReport.threatsDetected == 0 -> EmeraldAccent
                            else -> CrimsonAlert
                        },
                        modifier = Modifier.size(38.dp)
                    )
                    Column {
                        Text(
                            text = copy.appTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = copy.developerCredit,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = if (securityScore != null) {
                        "${copy.securityScore}: $securityScore / 100"
                    } else {
                        "${copy.securityScore}: ${copy.unverifiedScore}"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = when {
                        securityScore == null -> MaterialTheme.colorScheme.onSurface
                        securityScore >= 85 -> EmeraldAccent
                        securityScore >= 60 -> AmberWarning
                        else -> CrimsonAlert
                    }
                )

                if (securityScore != null) {
                    LinearProgressIndicator(
                        progress = { animatedScore },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(
                    text = "${copy.lastScan}: $lastScanLabel · DB v${signatureMeta?.version ?: 1} (${signatureMeta?.signatureCount ?: 1}) · ${copy.threatsSummary}: ${latestReport?.threatsDetected ?: 0}",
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

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onQuickScan,
                        enabled = !state.isScanning,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(copy.quickScan, maxLines = 1)
                    }
                    Button(
                        onClick = onFullScan,
                        enabled = !state.isScanning,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(copy.fullScan, maxLines = 1)
                    }
                }

                OutlinedButton(
                    onClick = onSelectFilesScan,
                    enabled = !state.isScanning,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(copy.scanFiles)
                }
            }
        }

        // 2. Live Mobile Status Summary Card (Requested explicitly for APK & Web)
        Card(
            onClick = onOpenMobileStatus,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = EmeraldAccent)
                        Column {
                            Text(copy.mobileStatusTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                info?.let { "${it.manufacturer} ${it.model} · Android ${it.androidVersion}" } ?: copy.mobileStatusSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = info?.networkTransportLabel ?: "Checking",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (info != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "RAM: ${info.ramUsedPercent}%",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "Storage Used: ${info.storageUsedPercent}%",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "Battery: ${info.batteryPercent}%",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (info.ramUsedPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedButton(onClick = onOpenMobileStatus, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Memory, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(copy.openMobileStatus)
                }
            }
        }

        // 3. Complete Security Suite Grid (Every feature reachable in 1 tap!)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            ActionTile(
                title = copy.apkScanner,
                subtitle = copy.apkSubtitle,
                icon = Icons.Default.FolderZip,
                onClick = onOpenApkScanner,
                modifier = Modifier.weight(1f)
            )
            ActionTile(
                title = copy.installedApps,
                subtitle = copy.appsSubtitle,
                icon = Icons.Default.Apps,
                onClick = onOpenInstalledApps,
                modifier = Modifier.weight(1f)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            ActionTile(
                title = copy.privacyAdvisor,
                subtitle = copy.privacySubtitle,
                icon = Icons.Default.PrivacyTip,
                onClick = onOpenPrivacyAdvisor,
                modifier = Modifier.weight(1f)
            )
            ActionTile(
                title = copy.phishingWeb,
                subtitle = copy.phishingSubtitle,
                icon = Icons.Default.Public,
                onClick = onOpenWebWifi,
                modifier = Modifier.weight(1f)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            ActionTile(
                title = copy.wifiSecurity,
                subtitle = copy.wifiSubtitle,
                icon = Icons.Default.Wifi,
                onClick = onOpenWebWifi,
                modifier = Modifier.weight(1f)
            )
            ActionTile(
                title = copy.quarantineVault,
                subtitle = copy.quarantineSubtitle,
                icon = Icons.Default.Assessment,
                onClick = onOpenVaultReports,
                modifier = Modifier.weight(1f)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            ActionTile(
                title = copy.activationKey,
                subtitle = copy.activationSubtitle,
                icon = Icons.Default.Lock,
                onClick = onOpenActivation,
                modifier = Modifier.weight(1f)
            )
            ActionTile(
                title = copy.settings,
                subtitle = "${copy.darkTheme} / मराठी",
                icon = Icons.Default.Settings,
                onClick = onOpenSettings,
                modifier = Modifier.weight(1f)
            )
        }

        // 4. Recent Security Activities
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(copy.recentActivities, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (state.recentActivities.isEmpty()) {
                    Text(copy.noActivities, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    state.recentActivities.take(5).forEach { act ->
                        Text("• $act", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // 5. Honest Android Sandboxing Disclosure
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = copy.transparencyNotice,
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
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(1.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
