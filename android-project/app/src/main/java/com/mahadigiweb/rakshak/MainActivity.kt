package com.mahadigiweb.rakshak

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mahadigiweb.rakshak.ui.rakshakStrings
import com.mahadigiweb.rakshak.ui.screens.ActivationKeyScreen
import com.mahadigiweb.rakshak.ui.screens.BoostAndMobileInfoScreen
import com.mahadigiweb.rakshak.ui.screens.DashboardScreen
import com.mahadigiweb.rakshak.ui.screens.PhishingAndWifiScreen
import com.mahadigiweb.rakshak.ui.screens.QuarantineAndReportsScreen
import com.mahadigiweb.rakshak.ui.screens.ScanHubScreen
import com.mahadigiweb.rakshak.ui.screens.SettingsScreen
import com.mahadigiweb.rakshak.ui.theme.RakshakTheme
import com.mahadigiweb.rakshak.ui.viewmodel.RakshakViewModel
import com.mahadigiweb.rakshak.worker.RakshakDnsVpnService

enum class RakshakTab {
    DASHBOARD,
    SCAN_HUB,
    MOBILE_STATUS,
    WEB_WIFI,
    REPORTS,
    ACTIVATION,
    SETTINGS
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm: RakshakViewModel = viewModel()
            val state by vm.uiState.collectAsState()
            RakshakTheme(darkTheme = state.isDarkTheme) {
                RakshakAppShell(vm)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RakshakAppShell(vm: RakshakViewModel) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsState()
    val reports by vm.reports.collectAsState()
    val quarantineItems by vm.quarantineItems.collectAsState()
    val sigMeta by vm.signatureMetadata.collectAsState()
    val copy = rakshakStrings(state.languageCode)

    var currentTab by remember { mutableStateOf(RakshakTab.DASHBOARD) }
    var scanMode by remember { mutableIntStateOf(0) } // 0=Files, 1=APK, 2=Apps, 3=Privacy

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            vm.scanSelectedFiles(uris)
            scanMode = 0
            currentTab = RakshakTab.SCAN_HUB
        }
    }

    val apkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            vm.inspectApk(uri)
            scanMode = 1
            currentTab = RakshakTab.SCAN_HUB
        }
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            context.startService(Intent(context, RakshakDnsVpnService::class.java))
            vm.setDnsVpnEnabled(true)
        } else {
            vm.setDnsVpnEnabled(false)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Shield, contentDescription = null)
                        Text(
                            text = if (state.languageCode == "mr") " रक्षक" else " RAKSHAK",
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = { vm.setLanguage(if (state.languageCode == "en") "mr" else "en") }
                    ) {
                        Text(if (state.languageCode == "en") "मराठी" else "EN")
                    }
                    IconButton(onClick = { vm.toggleTheme() }) {
                        Icon(
                            imageVector = if (state.isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Theme"
                        )
                    }
                    IconButton(onClick = { currentTab = RakshakTab.SETTINGS }) {
                        Icon(Icons.Default.Settings, contentDescription = copy.settings)
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = currentTab == RakshakTab.DASHBOARD,
                    onClick = { currentTab = RakshakTab.DASHBOARD },
                    icon = { Icon(Icons.Default.Shield, contentDescription = null) },
                    label = { Text(copy.tabHome) }
                )
                NavigationBarItem(
                    selected = currentTab == RakshakTab.SCAN_HUB,
                    onClick = { currentTab = RakshakTab.SCAN_HUB },
                    icon = { Icon(Icons.Default.Security, contentDescription = null) },
                    label = { Text(copy.tabScan) }
                )
                NavigationBarItem(
                    selected = currentTab == RakshakTab.MOBILE_STATUS,
                    onClick = {
                        vm.refreshMobileInfo()
                        currentTab = RakshakTab.MOBILE_STATUS
                    },
                    icon = { Icon(Icons.Default.PhoneAndroid, contentDescription = null) },
                    label = { Text(copy.tabStatus) }
                )
                NavigationBarItem(
                    selected = currentTab == RakshakTab.WEB_WIFI,
                    onClick = {
                        vm.refreshWifiSecurity()
                        currentTab = RakshakTab.WEB_WIFI
                    },
                    icon = { Icon(Icons.Default.Public, contentDescription = null) },
                    label = { Text(copy.tabWeb) }
                )
                NavigationBarItem(
                    selected = currentTab == RakshakTab.REPORTS || currentTab == RakshakTab.ACTIVATION || currentTab == RakshakTab.SETTINGS,
                    onClick = { currentTab = RakshakTab.REPORTS },
                    icon = { Icon(Icons.Default.Assessment, contentDescription = null) },
                    label = { Text(copy.tabVault) }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            when (currentTab) {
                RakshakTab.DASHBOARD -> DashboardScreen(
                    state = state,
                    latestReport = reports.firstOrNull(),
                    quarantineCount = quarantineItems.size,
                    signatureMeta = sigMeta,
                    onQuickScan = { vm.runQuickAppsScan() },
                    onFullScan = { vm.runFullScan() },
                    onSelectFilesScan = { filePicker.launch(arrayOf("*/*")) },
                    onOpenApkScanner = {
                        scanMode = 1
                        currentTab = RakshakTab.SCAN_HUB
                    },
                    onOpenInstalledApps = {
                        scanMode = 2
                        currentTab = RakshakTab.SCAN_HUB
                    },
                    onOpenPrivacyAdvisor = {
                        scanMode = 3
                        currentTab = RakshakTab.SCAN_HUB
                    },
                    onOpenMobileStatus = {
                        vm.refreshMobileInfo()
                        currentTab = RakshakTab.MOBILE_STATUS
                    },
                    onOpenWebWifi = {
                        vm.refreshWifiSecurity()
                        currentTab = RakshakTab.WEB_WIFI
                    },
                    onOpenVaultReports = { currentTab = RakshakTab.REPORTS },
                    onOpenActivation = { currentTab = RakshakTab.ACTIVATION },
                    onOpenSettings = { currentTab = RakshakTab.SETTINGS }
                )

                RakshakTab.SCAN_HUB -> ScanHubScreen(
                    state = state,
                    initialMode = scanMode,
                    onPickFiles = { filePicker.launch(arrayOf("*/*")) },
                    onPickApk = { apkPicker.launch(arrayOf("application/vnd.android.package-archive", "*/*")) },
                    onQuickScanApps = { vm.runQuickAppsScan() },
                    onRunPrivacyAudit = { vm.runPrivacyAudit() },
                    onOpenAppSettings = { pkg ->
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", pkg, null)
                        }
                        context.startActivity(intent)
                    },
                    onQuarantineFile = { vm.quarantineScanResult(it) }
                )

                RakshakTab.MOBILE_STATUS -> BoostAndMobileInfoScreen(
                    state = state,
                    onRefreshDeviceInfo = { vm.refreshMobileInfo() },
                    onRunRamBoost = { vm.runRamAndCacheBoost() },
                    onOpenStorageSettings = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
                        }
                    }
                )

                RakshakTab.WEB_WIFI -> PhishingAndWifiScreen(
                    state = state,
                    onCheckUrl = { vm.analyzeUrl(it) },
                    onRefreshWifi = { vm.refreshWifiSecurity() },
                    onToggleDnsVpn = { enable ->
                        if (enable) {
                            val prep = VpnService.prepare(context)
                            if (prep != null) {
                                vpnPermissionLauncher.launch(prep)
                            } else {
                                context.startService(Intent(context, RakshakDnsVpnService::class.java))
                                vm.setDnsVpnEnabled(true)
                            }
                        } else {
                            context.startService(
                                Intent(context, RakshakDnsVpnService::class.java).apply {
                                    action = RakshakDnsVpnService.ACTION_STOP
                                }
                            )
                            vm.setDnsVpnEnabled(false)
                        }
                    }
                )

                RakshakTab.REPORTS -> QuarantineAndReportsScreen(
                    state = state,
                    quarantineItems = quarantineItems,
                    reports = reports,
                    fileResults = state.fileScanResults,
                    onQuarantineResult = { vm.quarantineScanResult(it) },
                    onRestoreItem = { vm.restoreQuarantineItem(it) },
                    onDeleteItem = { vm.deleteQuarantineItem(it) },
                    onExportPdf = { vm.exportPdfReport(it) },
                    onOpenActivation = { currentTab = RakshakTab.ACTIVATION },
                    onOpenSettings = { currentTab = RakshakTab.SETTINGS }
                )

                RakshakTab.ACTIVATION -> ActivationKeyScreen(
                    state = state,
                    onActivateKey = { key, pubKey -> vm.activateWithKey(key, pubKey) },
                    onDeactivateKey = { vm.deactivateLicense() },
                    onOpenSettings = { currentTab = RakshakTab.SETTINGS }
                )

                RakshakTab.SETTINGS -> SettingsScreen(
                    state = state,
                    onToggleTheme = { vm.toggleTheme() },
                    onSetLanguage = { vm.setLanguage(it) },
                    onToggleScheduledScan = { vm.toggleScheduledScan(it) },
                    onToggleCloudOptIn = { vm.setCloudLookupOptIn(it) },
                    onOpenActivation = { currentTab = RakshakTab.ACTIVATION }
                )
            }
        }
    }
}
