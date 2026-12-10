package com.mahadigiweb.rakshak.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mahadigiweb.rakshak.RakshakApplication
import com.mahadigiweb.rakshak.data.local.QuarantineItemEntity
import com.mahadigiweb.rakshak.data.local.ScanReportEntity
import com.mahadigiweb.rakshak.data.local.SignatureDbMetadataEntity
import com.mahadigiweb.rakshak.engine.ApkInspectionReport
import com.mahadigiweb.rakshak.engine.BoostOptimizationResult
import com.mahadigiweb.rakshak.engine.FileScanResult
import com.mahadigiweb.rakshak.engine.InstalledAppAssessment
import com.mahadigiweb.rakshak.engine.MobileDeviceInfo
import com.mahadigiweb.rakshak.engine.PrivacyFinding
import com.mahadigiweb.rakshak.engine.ThreatVerdict
import com.mahadigiweb.rakshak.engine.UrlAnalysisResult
import com.mahadigiweb.rakshak.engine.WifiSecurityStatus
import com.mahadigiweb.rakshak.security.ActivationResult
import com.mahadigiweb.rakshak.security.LicenseState
import com.mahadigiweb.rakshak.worker.SecurityScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class RakshakUiState(
    val isDarkTheme: Boolean = true,
    val languageCode: String = "en",
    val isScanning: Boolean = false,
    val scanStatusMessage: String = "Ready — run a scan to verify device packages or selected files.",
    val fileScanResults: List<FileScanResult> = emptyList(),
    val apkReport: ApkInspectionReport? = null,
    val installedApps: List<InstalledAppAssessment> = emptyList(),
    val privacyFindings: List<PrivacyFinding> = emptyList(),
    val urlAnalysis: UrlAnalysisResult? = null,
    val wifiStatus: WifiSecurityStatus? = null,
    val mobileInfo: MobileDeviceInfo? = null,
    val boostResult: BoostOptimizationResult? = null,
    val scheduledScanEnabled: Boolean = false,
    val cloudLookupOptIn: Boolean = false,
    val dnsVpnEnabled: Boolean = false,
    val licenseState: LicenseState = LicenseState(),
    val activationFeedback: String? = null,
    val lastExportedPdf: File? = null
)

class RakshakViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as RakshakApplication

    private val _uiState = MutableStateFlow(
        RakshakUiState(
            licenseState = app.keystoreManager.getLicenseState(),
            mobileInfo = app.deviceBoosterEngine.getMobileDeviceInfo()
        )
    )
    val uiState: StateFlow<RakshakUiState> = _uiState.asStateFlow()

    val reports: StateFlow<List<ScanReportEntity>> = app.database.scanReportDao()
        .observeAllReports()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val quarantineItems: StateFlow<List<QuarantineItemEntity>> = app.database.quarantineDao()
        .observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val signatureMetadata: StateFlow<SignatureDbMetadataEntity?> = app.database.signatureMetadataDao()
        .observeMetadata()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun toggleTheme() {
        _uiState.update { it.copy(isDarkTheme = !it.isDarkTheme) }
    }

    fun setLanguage(code: String) {
        _uiState.update { it.copy(languageCode = code) }
    }

    fun setCloudLookupOptIn(enabled: Boolean) {
        _uiState.update { it.copy(cloudLookupOptIn = enabled) }
    }

    fun toggleScheduledScan(enabled: Boolean) {
        SecurityScheduler.scheduleDailyScan(app, enabled)
        _uiState.update { it.copy(scheduledScanEnabled = enabled) }
    }

    fun runQuickAppsScan() {
        viewModelScope.launch {
            val started = System.currentTimeMillis()
            _uiState.update { it.copy(isScanning = true, scanStatusMessage = "Analyzing installed applications...") }
            val apps = app.appAnalyzer.analyzeInstalledApps(includeSystemApps = false)
            val threats = apps.count { it.riskLevel.name in listOf("HIGH", "CRITICAL") }
            val completed = System.currentTimeMillis()

            app.database.scanReportDao().insertReport(
                ScanReportEntity(
                    scanType = "QUICK_APPS",
                    startedAtEpochMs = started,
                    completedAtEpochMs = completed,
                    filesInspected = 0,
                    appsAnalyzed = apps.size,
                    threatsDetected = threats,
                    highestSeverity = if (threats > 0) "HIGH" else "NONE",
                    summaryNotes = "Quick scan inspected ${apps.size} user-installed packages.",
                    recommendedActions = if (threats > 0) "Review high-risk permission combinations." else "No critical threats found."
                )
            )
            _uiState.update {
                it.copy(
                    isScanning = false,
                    installedApps = apps,
                    scanStatusMessage = "Quick scan complete: ${apps.size} apps analyzed, $threats high-risk alerts."
                )
            }
        }
    }

    fun scanSelectedFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val started = System.currentTimeMillis()
            _uiState.update { it.copy(isScanning = true, scanStatusMessage = "Scanning ${uris.size} selected file(s)...") }
            val allowCloud = _uiState.value.cloudLookupOptIn
            val results = uris.map { app.malwareEngine.scanUri(it, allowCloud) }
            val threats = results.count { it.verdict == ThreatVerdict.MALICIOUS || it.verdict == ThreatVerdict.SUSPICIOUS }
            val completed = System.currentTimeMillis()

            app.database.scanReportDao().insertReport(
                ScanReportEntity(
                    scanType = "FILE_SCAN",
                    startedAtEpochMs = started,
                    completedAtEpochMs = completed,
                    filesInspected = results.size,
                    appsAnalyzed = 0,
                    threatsDetected = threats,
                    highestSeverity = results.maxByOrNull { it.severity.ordinal }?.severity?.name ?: "NONE",
                    summaryNotes = "Inspected ${results.size} user-selected files using SHA-256 and YARA rules.",
                    recommendedActions = if (threats > 0) "Quarantine or delete flagged files." else "No threats found in scanned files."
                )
            )

            _uiState.update {
                it.copy(
                    isScanning = false,
                    fileScanResults = results,
                    scanStatusMessage = "File scan complete: ${results.size} files checked, $threats alert(s)."
                )
            }
        }
    }

    fun inspectApk(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, scanStatusMessage = "Inspecting APK manifest and certificates...") }
            val report = runCatching { app.apkScanner.inspectApkUri(uri) }.getOrNull()
            _uiState.update {
                it.copy(
                    isScanning = false,
                    apkReport = report,
                    scanStatusMessage = if (report != null) "APK inspected: ${report.packageName} (${report.verdict})" else "Failed to inspect selected APK."
                )
            }
        }
    }

    fun runPrivacyAudit() {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, scanStatusMessage = "Auditing sensitive permissions...") }
            val findings = app.privacyAdvisor.auditUserApps()
            _uiState.update {
                it.copy(
                    isScanning = false,
                    privacyFindings = findings,
                    scanStatusMessage = "Privacy audit complete: ${findings.size} apps hold sensitive permissions."
                )
            }
        }
    }

    fun analyzeUrl(url: String) {
        viewModelScope.launch {
            val result = app.phishingEngine.evaluateUrl(url)
            _uiState.update { it.copy(urlAnalysis = result) }
        }
    }

    fun refreshWifiSecurity() {
        val status = app.wifiAnalyzer.analyzeCurrentWifi()
        _uiState.update { it.copy(wifiStatus = status) }
    }

    fun quarantineScanResult(result: FileScanResult) {
        viewModelScope.launch {
            val uri = runCatching { Uri.parse(result.locationLabel) }.getOrNull()
            app.quarantineManager.quarantineFile(
                sourceUri = uri,
                sourceFile = null,
                originalName = result.fileName,
                originalLocation = result.locationLabel,
                sha256 = result.sha256,
                reason = result.reasons.joinToString("; "),
                severity = result.severity.name
            )
        }
    }

    fun restoreQuarantineItem(item: QuarantineItemEntity) {
        viewModelScope.launch {
            app.quarantineManager.restoreToExports(item)
        }
    }

    fun deleteQuarantineItem(item: QuarantineItemEntity) {
        viewModelScope.launch {
            app.quarantineManager.permanentlyDelete(item)
        }
    }

    fun exportPdfReport(report: ScanReportEntity) {
        viewModelScope.launch {
            val file = app.pdfGenerator.exportReportPdf(report)
            _uiState.update { it.copy(lastExportedPdf = file, scanStatusMessage = "PDF exported: ${file.name}") }
        }
    }

    fun refreshMobileInfo() {
        val info = app.deviceBoosterEngine.getMobileDeviceInfo()
        _uiState.update { it.copy(mobileInfo = info) }
    }

    fun runRamAndCacheBoost() {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, scanStatusMessage = "Cleaning app cache & refreshing RAM status...") }
            val result = app.deviceBoosterEngine.optimizeMemoryAndCache()
            val refreshed = app.deviceBoosterEngine.getMobileDeviceInfo()
            _uiState.update {
                it.copy(
                    isScanning = false,
                    boostResult = result,
                    mobileInfo = refreshed,
                    scanStatusMessage = "Cache cleanup complete · ${result.backgroundProcessesSignaled} background package(s) signaled."
                )
            }
        }
    }

    fun activateWithKey(rawKey: String, trustedPublicKeyDerBase64: String = "") {
        val key = rawKey.trim()
        if (trustedPublicKeyDerBase64.isBlank()) {
            _uiState.update {
                it.copy(activationFeedback = "Configure your MahaDigiweb release public key or verify via license API.")
            }
            return
        }
        when (val res = app.activationManager.activateWithSignedKey(key, trustedPublicKeyDerBase64)) {
            is ActivationResult.Activated -> _uiState.update {
                it.copy(
                    licenseState = res.state,
                    activationFeedback = "Activated PRO License for ${res.state.holderName}."
                )
            }
            is ActivationResult.Invalid -> _uiState.update {
                it.copy(activationFeedback = res.reason)
            }
        }
    }

    fun deactivateLicense() {
        app.activationManager.deactivate()
        _uiState.update {
            it.copy(
                licenseState = app.keystoreManager.getLicenseState(),
                activationFeedback = "License reset to Free Edition."
            )
        }
    }
}
