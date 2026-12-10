package com.mahadigiweb.rakshak.engine

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import com.mahadigiweb.rakshak.data.local.ThreatSignatureDao
import com.mahadigiweb.rakshak.security.HashUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class AppRiskLevel { LOW, MODERATE, HIGH, CRITICAL }

data class InstalledAppAssessment(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val isSystemApp: Boolean,
    val installerPackage: String?,
    val requestedPermissions: List<String>,
    val suspiciousCombinations: List<String>,
    val apkSha256: String?,
    val knownThreatFamily: String?,
    val riskLevel: AppRiskLevel,
    val riskSummary: String
)

class InstalledAppAnalyzer(
    private val context: Context,
    private val signatureDao: ThreatSignatureDao,
    private val apkScanner: ApkSecurityScanner
) {

    suspend fun analyzeInstalledApps(includeSystemApps: Boolean = false): List<InstalledAppAssessment> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val packages: List<PackageInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
            }

            packages.mapNotNull { pkg ->
                val appInfo = pkg.applicationInfo ?: return@mapNotNull null
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                if (isSystem && !includeSystemApps) return@mapNotNull null

                val appName = pm.getApplicationLabel(appInfo).toString()
                val permissions = pkg.requestedPermissions?.toList().orEmpty()
                val combinations = apkScanner.evaluatePermissionCombinations(permissions.toSet())
                val installer = resolveInstallerPackage(pm, pkg.packageName)

                val sourceFile = appInfo.publicSourceDir?.let(::File)?.takeIf { it.exists() && it.canRead() }
                val apkHash = sourceFile?.let { runCatching { HashUtils.sha256(it) }.getOrNull() }
                val threatMatch = apkHash?.let { signatureDao.findBySha256(it) }

                val (riskLevel, summary) = when {
                    threatMatch != null -> AppRiskLevel.CRITICAL to "Matches known threat signature: ${threatMatch.familyName}"
                    combinations.size >= 2 -> AppRiskLevel.HIGH to "Multiple high-risk permission combinations detected (${combinations.size})."
                    combinations.isNotEmpty() || (installer == null && !isSystem) -> {
                        val sideloadNote = if (installer == null && !isSystem) " Installed from outside a verified app store." else ""
                        AppRiskLevel.MODERATE to (combinations.firstOrNull() ?: "Sideloaded application.$sideloadNote")
                    }
                    else -> AppRiskLevel.LOW to "Standard permissions with no suspicious combinations."
                }

                InstalledAppAssessment(
                    appName = appName,
                    packageName = pkg.packageName,
                    versionName = pkg.versionName ?: "Unknown",
                    isSystemApp = isSystem,
                    installerPackage = installer,
                    requestedPermissions = permissions,
                    suspiciousCombinations = combinations,
                    apkSha256 = apkHash,
                    knownThreatFamily = threatMatch?.familyName,
                    riskLevel = riskLevel,
                    riskSummary = summary
                )
            }.sortedByDescending { it.riskLevel.ordinal }
        }

    @Suppress("DEPRECATION")
    private fun resolveInstallerPackage(pm: PackageManager, packageName: String): String? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(packageName).installingPackageName
            } else {
                pm.getInstallerPackageName(packageName)
            }
        }.getOrNull()
    }
}
