package com.mahadigiweb.rakshak

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mahadigiweb.rakshak.ui.screens.ActivationKeyScreen
import com.mahadigiweb.rakshak.ui.screens.ApkScannerScreen
import com.mahadigiweb.rakshak.ui.screens.BoostAndMobileInfoScreen
import com.mahadigiweb.rakshak.ui.screens.DashboardScreen
import com.mahadigiweb.rakshak.ui.screens.InstalledAppsScreen
import com.mahadigiweb.rakshak.ui.screens.PhishingAndWifiScreen
import com.mahadigiweb.rakshak.ui.screens.PrivacyAdvisorScreen
import com.mahadigiweb.rakshak.ui.screens.QuarantineAndReportsScreen
import com.mahadigiweb.rakshak.ui.screens.SettingsScreen
import com.mahadigiweb.rakshak.ui.theme.RakshakTheme
import com.mahadigiweb.rakshak.ui.viewmodel.RakshakViewModel

enum class RakshakTab(val label: String) {
    DASHBOARD("Dashboard"),
    APK("APK Scan"),
    BOOST("Boost & Info"),
    APPS("Apps & Privacy"),
    WEB_WIFI("Web & Wi-Fi"),
    REPORTS("Vault & PDF"),
    ACTIVATION("Activation"),
    SETTINGS("Settings")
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
    var currentTab by remember { mutableStateOf(RakshakTab.DASHBOARD) }
    var showPrivacySubTab by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        vm.scanSelectedFiles(uris)
    }

    val apkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.inspectApk(uri)
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("RAKSHAK – THE PROTECTOR") })
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = currentTab == RakshakTab.DASHBOARD,
                    onClick = { currentTab = RakshakTab.DASHBOARD },
                    icon = { Icon(Icons.Default.Shield, contentDescription = null) },
                    label = { Text("Home") }
                )
                NavigationBarItem(
                    selected = currentTab == RakshakTab.APK,
                    onClick = { currentTab = RakshakTab.APK },
                    icon = { Icon(Icons.Default.VerifiedUser, contentDescription = null) },
                    label = { Text("APK") }
                )
                NavigationBarItem(
                    selected = currentTab == RakshakTab.BOOST,
                    onClick = { currentTab = RakshakTab.BOOST },
                    icon = { Icon(Icons.Default.Public, contentDescription = null) },
                    label = { Text("Boost") }
                )
                NavigationBarItem(
                    selected = currentTab == RakshakTab.REPORTS,
                    onClick = { currentTab = RakshakTab.REPORTS },
                    icon = { Icon(Icons.Default.Assessment, contentDescription = null) },
                    label = { Text("Vault") }
                )
                NavigationBarItem(
                    selected = currentTab == RakshakTab.SETTINGS || currentTab == RakshakTab.ACTIVATION,
                    onClick = { currentTab = RakshakTab.ACTIVATION },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text("License") }
                )
            }
        }
    ) { padding ->
        androidx.compose.foundation.layout.Box(modifier = Modifier.padding(padding)) {
            when (currentTab) {
                RakshakTab.DASHBOARD -> DashboardScreen(
                    state = state,
                    latestReport = reports.firstOrNull(),
                    signatureMeta = sigMeta,
                    onQuickScan = { vm.runQuickAppsScan() },
                    onSelectFilesScan = { filePicker.launch(arrayOf("*/*")) },
                    onOpenApkScanner = { currentTab = RakshakTab.APK },
                    onOpenInstalledApps = {
                        showPrivacySubTab = false
                        currentTab = RakshakTab.APPS
                    },
                    onOpenPrivacyAdvisor = {
                        showPrivacySubTab = true
                        currentTab = RakshakTab.APPS
                    }
                )
                RakshakTab.APK -> ApkScannerScreen(
                    state = state,
                    onPickApk = { apkPicker.launch(arrayOf("application/vnd.android.package-archive", "*/*")) }
                )
                RakshakTab.BOOST -> BoostAndMobileInfoScreen(
                    state = state,
                    onRefreshDeviceInfo = { vm.refreshMobileInfo() },
                    onRunRamBoost = { vm.runRamAndCacheBoost() },
                    onOpenStorageSettings = {
                        context.startActivity(
                            Intent(android.provider.Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
                        )
                    }
                )
                RakshakTab.APPS -> if (showPrivacySubTab) {
                    PrivacyAdvisorScreen(
                        state = state,
                        onRunAudit = { vm.runPrivacyAudit() },
                        onOpenAppSettings = { pkg ->
                            val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = android.net.Uri.fromParts("package", pkg, null)
                            }
                            context.startActivity(intent)
                        }
                    )
                } else {
                    InstalledAppsScreen(state = state, onRefreshApps = { vm.runQuickAppsScan() })
                }
                RakshakTab.WEB_WIFI -> PhishingAndWifiScreen(
                    state = state,
                    onCheckUrl = { vm.analyzeUrl(it) },
                    onRefreshWifi = { vm.refreshWifiSecurity() }
                )
                RakshakTab.REPORTS -> QuarantineAndReportsScreen(
                    quarantineItems = quarantineItems,
                    reports = reports,
                    fileResults = state.fileScanResults,
                    onQuarantineResult = { vm.quarantineScanResult(it) },
                    onRestoreItem = { vm.restoreQuarantineItem(it) },
                    onDeleteItem = { vm.deleteQuarantineItem(it) },
                    onExportPdf = { vm.exportPdfReport(it) }
                )
                RakshakTab.ACTIVATION -> ActivationKeyScreen(
                    state = state,
                    onActivateKey = { vm.activateWithKey(it) },
                    onDeactivateKey = { vm.deactivateLicense() }
                )
                RakshakTab.SETTINGS -> SettingsScreen(
                    state = state,
                    onToggleTheme = { vm.toggleTheme() },
                    onSetLanguage = { vm.setLanguage(it) },
                    onToggleScheduledScan = { vm.toggleScheduledScan(it) },
                    onToggleCloudOptIn = { vm.setCloudLookupOptIn(it) }
                )
            }
        }
    }
}
