package com.mahadigiweb.rakshak.engine

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.os.SystemClock
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class MobileDeviceInfo(
    val manufacturer: String,
    val model: String,
    val deviceCode: String,
    val androidVersion: String,
    val apiLevel: Int,
    val securityPatchLevel: String,
    val supportedAbis: String,
    val cpuCores: Int,
    val totalRamBytes: Long,
    val availableRamBytes: Long,
    val ramUsedPercent: Int,
    val isLowMemory: Boolean,
    val totalStorageBytes: Long,
    val availableStorageBytes: Long,
    val storageUsedPercent: Int,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val batteryTempCelsius: Float,
    val isPowerSaveMode: Boolean,
    val screenResolution: String,
    val densityDpi: Int,
    val networkTransportLabel: String,
    val isAdbDebuggingEnabled: Boolean,
    val isTestKeysBuild: Boolean,
    val uptimeLabel: String
)

data class BoostOptimizationResult(
    val beforeAvailableRamBytes: Long,
    val afterAvailableRamBytes: Long,
    val totalRamBytes: Long,
    val clearedAppCacheBytes: Long,
    val backgroundProcessesSignaled: Int,
    val durationMs: Long,
    val notes: List<String>
)

/**
 * Provides genuine Android device telemetry, mobile status health posture, cache cleanup,
 * and memory optimization using official Android APIs without fabricating RAM freed figures.
 */
class DeviceBoosterAndInfoEngine(private val context: Context) {

    fun getMobileDeviceInfo(): MobileDeviceInfo {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val ramUsedPct = if (memInfo.totalMem > 0L) {
            (((memInfo.totalMem - memInfo.availMem).coerceAtLeast(0L) * 100.0) / memInfo.totalMem).toInt()
                .coerceIn(0, 100)
        } else 0

        val stat = StatFs(Environment.getDataDirectory().path)
        val totalStorage = stat.totalBytes
        val availStorage = stat.availableBytes
        val storageUsedPct = if (totalStorage > 0L) {
            (((totalStorage - availStorage).coerceAtLeast(0L) * 100.0) / totalStorage).toInt()
                .coerceIn(0, 100)
        } else 0

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0

        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val dm = context.resources.displayMetrics

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeCaps = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val networkLabel = when {
            activeCaps == null -> "Offline"
            activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi Connected"
            activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Cellular"
            activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN Active"
            activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Connected"
        }

        val adbEnabled = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        }.getOrDefault(false)

        val testKeys = Build.TAGS?.contains("test-keys") == true

        val uptimeSec = (SystemClock.elapsedRealtime() / 1000L).coerceAtLeast(0L)
        val hours = uptimeSec / 3600L
        val mins = (uptimeSec % 3600L) / 60L

        return MobileDeviceInfo(
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            model = Build.MODEL,
            deviceCode = Build.DEVICE,
            androidVersion = Build.VERSION.RELEASE,
            apiLevel = Build.VERSION.SDK_INT,
            securityPatchLevel = Build.VERSION.SECURITY_PATCH,
            supportedAbis = Build.SUPPORTED_ABIS.joinToString(", "),
            cpuCores = Runtime.getRuntime().availableProcessors(),
            totalRamBytes = memInfo.totalMem,
            availableRamBytes = memInfo.availMem,
            ramUsedPercent = ramUsedPct,
            isLowMemory = memInfo.lowMemory,
            totalStorageBytes = totalStorage,
            availableStorageBytes = availStorage,
            storageUsedPercent = storageUsedPct,
            batteryPercent = batteryPct,
            isCharging = isCharging,
            batteryTempCelsius = tempTenths / 10f,
            isPowerSaveMode = pm.isPowerSaveMode,
            screenResolution = "${dm.widthPixels} x ${dm.heightPixels}",
            densityDpi = dm.densityDpi,
            networkTransportLabel = networkLabel,
            isAdbDebuggingEnabled = adbEnabled,
            isTestKeysBuild = testKeys,
            uptimeLabel = "${hours}h ${mins}m"
        )
    }

    suspend fun optimizeMemoryAndCache(): BoostOptimizationResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager

        val beforeMem = ActivityManager.MemoryInfo()
        am.getMemoryInfo(beforeMem)

        // 1. Clean Rakshak's own temp & cache files safely
        var clearedBytes = 0L
        clearedBytes += clearDirectory(context.cacheDir)
        clearedBytes += clearDirectory(context.codeCacheDir)

        // 2. Hint JVM garbage collection for Rakshak's own heap
        Runtime.getRuntime().gc()

        // 3. Request OS to reclaim idle non-system background processes where permitted
        var signaled = 0
        runCatching {
            val running = am.runningAppProcesses.orEmpty()
            for (proc in running) {
                for (pkg in proc.pkgList) {
                    if (pkg != context.packageName && !pkg.startsWith("com.android.") && !pkg.startsWith("android")) {
                        @Suppress("DEPRECATION")
                        am.killBackgroundProcesses(pkg)
                        signaled++
                    }
                }
            }
        }

        val afterMem = ActivityManager.MemoryInfo()
        am.getMemoryInfo(afterMem)

        val notes = mutableListOf<String>()
        notes.add("Cleared ${formatMb(clearedBytes)} from Rakshak internal cache directories.")
        if (signaled > 0) {
            notes.add("Requested background process reclamation for $signaled non-system package(s).")
        }
        notes.add("Android OS LMKD manages system-wide RAM automatically; Rakshak reports actual ActivityManager.MemoryInfo values.")

        BoostOptimizationResult(
            beforeAvailableRamBytes = beforeMem.availMem,
            afterAvailableRamBytes = afterMem.availMem,
            totalRamBytes = afterMem.totalMem,
            clearedAppCacheBytes = clearedBytes,
            backgroundProcessesSignaled = signaled,
            durationMs = System.currentTimeMillis() - start,
            notes = notes
        )
    }

    fun buildStorageSettingsIntent(): Intent {
        return Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun clearDirectory(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var freed = 0L
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                freed += clearDirectory(child)
                child.delete()
            } else {
                val len = child.length()
                if (child.delete()) freed += len
            }
        }
        return freed
    }

    private fun formatMb(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.2f MB", mb)
    }
}
