package com.mahadigiweb.rakshak.engine

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class SensitiveCategory {
    CAMERA, MICROPHONE, LOCATION, BACKGROUND_LOCATION, CONTACTS, SMS, ACCESSIBILITY
}

data class PrivacyFinding(
    val appName: String,
    val packageName: String,
    val grantedSensitiveCategories: List<SensitiveCategory>,
    val advisoryNotes: List<String>
)

/**
 * Audits granted sensitive permissions without accessing user private data (contacts, SMS, audio, etc.).
 * Provides direct links to Android System App Info so the user remains in full control.
 */
class PrivacyAdvisorEngine(private val context: Context) {

    suspend fun auditUserApps(): List<PrivacyFinding> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val packages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
        }

        packages.mapNotNull { pkg ->
            val appInfo = pkg.applicationInfo ?: return@mapNotNull null
            if ((appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0) return@mapNotNull null

            val perms = pkg.requestedPermissions ?: emptyArray()
            val flags = pkg.requestedPermissionsFlags ?: IntArray(0)
            val granted = mutableSetOf<String>()
            for (i in perms.indices) {
                val isGranted = (i < flags.size && (flags[i] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0) ||
                    pm.checkPermission(perms[i], pkg.packageName) == PackageManager.PERMISSION_GRANTED
                if (isGranted) granted.add(perms[i])
            }

            val categories = mutableListOf<SensitiveCategory>()
            val notes = mutableListOf<String>()

            if (granted.contains("android.permission.CAMERA")) {
                categories.add(SensitiveCategory.CAMERA)
                notes.add("Camera access granted — verify app requires photo/video capture.")
            }
            if (granted.contains("android.permission.RECORD_AUDIO")) {
                categories.add(SensitiveCategory.MICROPHONE)
                notes.add("Microphone access granted — confirm voice/call need.")
            }
            if (granted.contains("android.permission.ACCESS_FINE_LOCATION") || granted.contains("android.permission.ACCESS_COARSE_LOCATION")) {
                categories.add(SensitiveCategory.LOCATION)
                notes.add("Location access granted — consider 'While using the app' restriction.")
            }
            if (granted.contains("android.permission.ACCESS_BACKGROUND_LOCATION")) {
                categories.add(SensitiveCategory.BACKGROUND_LOCATION)
                notes.add("Background location granted — can track movement when app is closed.")
            }
            if (granted.contains("android.permission.READ_CONTACTS")) {
                categories.add(SensitiveCategory.CONTACTS)
                notes.add("Contacts read access granted.")
            }
            if (granted.contains("android.permission.READ_SMS") || granted.contains("android.permission.RECEIVE_SMS")) {
                categories.add(SensitiveCategory.SMS)
                notes.add("SMS read access granted — high privacy sensitivity (OTPs & messages).")
            }

            if (categories.isEmpty()) return@mapNotNull null

            PrivacyFinding(
                appName = pm.getApplicationLabel(appInfo).toString(),
                packageName = pkg.packageName,
                grantedSensitiveCategories = categories,
                advisoryNotes = notes
            )
        }.sortedByDescending { it.grantedSensitiveCategories.size }
    }

    fun buildAppSettingsIntent(packageName: String): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
