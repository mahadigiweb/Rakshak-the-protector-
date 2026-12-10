package com.mahadigiweb.rakshak.engine

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.mahadigiweb.rakshak.data.local.ThreatSignatureDao
import com.mahadigiweb.rakshak.security.HashUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipInputStream

data class ApkInspectionReport(
    val fileName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val sha256: String,
    val fileSizeBytes: Long,
    val requestedPermissions: List<String>,
    val suspiciousPermissions: List<String>,
    val dangerousCombinations: List<String>,
    val signingCertSha256Fingerprints: List<String>,
    val hasAndroidManifest: Boolean,
    val dexCount: Int,
    val nativeLibraries: List<String>,
    val verdict: ThreatVerdict,
    val confidencePercent: Int,
    val explanations: List<String>
)

/**
 * Safely inspects an APK file selected from storage WITHOUT installing or executing it.
 * Copies stream to an isolated app cache temp file solely for PackageManager.getPackageArchiveInfo
 * and ZipInputStream inspection, then deletes the temp copy in finally{}.
 */
class ApkSecurityScanner(
    private val context: Context,
    private val signatureDao: ThreatSignatureDao
) {

    private val highRiskPermissions = setOf(
        "android.permission.RECEIVE_SMS",
        "android.permission.READ_SMS",
        "android.permission.SEND_SMS",
        "android.permission.BIND_ACCESSIBILITY_SERVICE",
        "android.permission.REQUEST_INSTALL_PACKAGES",
        "android.permission.SYSTEM_ALERT_WINDOW",
        "android.permission.READ_CONTACTS",
        "android.permission.RECORD_AUDIO",
        "android.permission.CAMERA",
        "android.permission.ACCESS_BACKGROUND_LOCATION",
        "android.permission.BIND_DEVICE_ADMIN"
    )

    suspend fun inspectApkUri(uri: Uri): ApkInspectionReport = withContext(Dispatchers.IO) {
        val tempFile = File.createTempFile("rakshak_apk_inspect_", ".apk", context.cacheDir)
        val displayName = resolveName(uri) ?: "selected.apk"
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                tempFile.outputStream().use { output -> input.copyTo(output) }
            } ?: throw IllegalStateException("Unable to read selected APK stream.")

            inspectApkFile(tempFile, displayName)
        } finally {
            tempFile.delete()
        }
    }

    suspend fun inspectApkFile(apkFile: File, displayName: String = apkFile.name): ApkInspectionReport =
        withContext(Dispatchers.IO) {
            val sha256 = HashUtils.sha256(apkFile)
            val explanations = mutableListOf<String>()
            var hasManifest = false
            var dexCount = 0
            val nativeLibs = mutableListOf<String>()

            ZipInputStream(apkFile.inputStream()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    when {
                        entry.name == "AndroidManifest.xml" -> hasManifest = true
                        entry.name.endsWith(".dex") -> dexCount++
                        entry.name.startsWith("lib/") && entry.name.endsWith(".so") -> nativeLibs.add(entry.name)
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            val pm = context.packageManager
            val flags = PackageManager.GET_PERMISSIONS or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    PackageManager.GET_SIGNING_CERTIFICATES
                } else {
                    @Suppress("DEPRECATION")
                    PackageManager.GET_SIGNATURES
                }

            @Suppress("DEPRECATION")
            val archiveInfo: PackageInfo? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            }

            val packageName = archiveInfo?.packageName ?: "Unknown / Malformed Package"
            val versionName = archiveInfo?.versionName ?: "Unknown"
            val versionCode = if (archiveInfo != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                archiveInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                archiveInfo?.versionCode?.toLong() ?: 0L
            }

            val requestedPermissions = archiveInfo?.requestedPermissions?.toList().orEmpty()
            val suspiciousPermissions = requestedPermissions.filter { it in highRiskPermissions }
            val dangerousCombinations = evaluatePermissionCombinations(requestedPermissions.toSet())
            val certFingerprints = extractCertFingerprints(archiveInfo)

            val dbMatch = signatureDao.findBySha256(sha256)
            var verdict = ThreatVerdict.SAFE
            var confidence = 85

            if (dbMatch != null) {
                verdict = ThreatVerdict.MALICIOUS
                confidence = 99
                explanations.add("APK SHA-256 matches known threat signature '${dbMatch.familyName}'.")
            }

            if (!hasManifest || archiveInfo == null) {
                verdict = ThreatVerdict.SUSPICIOUS
                confidence = 88
                explanations.add("Missing or unreadable AndroidManifest.xml structure.")
            }

            if (certFingerprints.isEmpty()) {
                verdict = if (verdict == ThreatVerdict.MALICIOUS) ThreatVerdict.MALICIOUS else ThreatVerdict.SUSPICIOUS
                confidence = maxOf(confidence, 86)
                explanations.add("No valid APK signing certificate extracted.")
            }

            if (dangerousCombinations.isNotEmpty()) {
                if (verdict == ThreatVerdict.SAFE) verdict = ThreatVerdict.SUSPICIOUS
                confidence = maxOf(confidence, 84)
                explanations.addAll(dangerousCombinations)
            }

            if (explanations.isEmpty()) {
                explanations.add("APK contains a valid manifest, signing certificate, and no known malicious hashes or high-risk permission combinations.")
            }

            ApkInspectionReport(
                fileName = displayName,
                packageName = packageName,
                versionName = versionName,
                versionCode = versionCode,
                sha256 = sha256,
                fileSizeBytes = apkFile.length(),
                requestedPermissions = requestedPermissions,
                suspiciousPermissions = suspiciousPermissions,
                dangerousCombinations = dangerousCombinations,
                signingCertSha256Fingerprints = certFingerprints,
                hasAndroidManifest = hasManifest,
                dexCount = dexCount,
                nativeLibraries = nativeLibs,
                verdict = verdict,
                confidencePercent = confidence,
                explanations = explanations
            )
        }

    fun evaluatePermissionCombinations(perms: Set<String>): List<String> {
        val findings = mutableListOf<String>()
        if (perms.contains("android.permission.RECEIVE_SMS") && perms.contains("android.permission.INTERNET")) {
            findings.add("OTP Interception Indicator: Combines RECEIVE_SMS with INTERNET access.")
        }
        if (perms.contains("android.permission.BIND_ACCESSIBILITY_SERVICE") && perms.contains("android.permission.SYSTEM_ALERT_WINDOW")) {
            findings.add("Overlay / UI Hijack Indicator: Combines Accessibility Service with SYSTEM_ALERT_WINDOW overlay.")
        }
        if (perms.contains("android.permission.REQUEST_INSTALL_PACKAGES") && perms.contains("android.permission.INTERNET")) {
            findings.add("Dropper Indicator: Can download payloads over network and request APK installation.")
        }
        if (perms.contains("android.permission.READ_CONTACTS") && perms.contains("android.permission.SEND_SMS")) {
            findings.add("Worm / Spam Indicator: Can read user contacts and send outbound SMS.")
        }
        return findings
    }

    @Suppress("DEPRECATION")
    private fun extractCertFingerprints(info: PackageInfo?): List<String> {
        if (info == null) return emptyList()
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners
        } else {
            info.signatures
        } ?: return emptyList()
        return signatures.map { sig -> HashUtils.sha256(sig.toByteArray()) }
    }

    private fun resolveName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
        }.getOrNull()
    }
}
