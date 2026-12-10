package com.mahadigiweb.rakshak.engine

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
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
    val supportedAbis: String,
    val cpuCores: Int,
    val totalRamBytes: Long,
    val availableRamBytes: Long,
    val isLowMemory: Boolean,
    val totalStorageBytes: Long,
    val availableStorageBytes: Long,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val batteryTempCelsius: Float,
    val isPowerSaveMode: Boolean,
    val screenResolution: String,
    val densityDpi: Int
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
 * Provides genuine Android device telemetry, cache cleanup, and memory optimization
 * using official Android APIs without fabricating RAM freed figures.
 */
class DeviceBoosterAndInfoEngine(private val context: Context) {

    fun getMobileDeviceInfo(): MobileDeviceInfo {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val stat = StatFs(Environment.getDataDirectory().path)
        val totalStorage = stat.totalBytes
        val availStorage = stat.availableBytes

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

        return MobileDeviceInfo(
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            model = Build.MODEL,
            deviceCode = Build.DEVICE,
            androidVersion = Build.VERSION.RELEASE,
            apiLevel = Build.VERSION.SDK_INT,
            supportedAbis = Build.SUPPORTED_ABIS.joinToString(", "),
            cpuCores = Runtime.getRuntime().availableProcessors(),
            totalRamBytes = memInfo.totalMem,
            availableRamBytes = memInfo.availMem,
            isLowMemory = memInfo.lowMemory,
            totalStorageBytes = totalStorage,
            availableStorageBytes = availStorage,
            batteryPercent = batteryPct,
            isCharging = isCharging,
            batteryTempCelsius = tempTenths / 10f,
            isPowerSaveMode = pm.isPowerSaveMode,
            screenResolution = "${dm.widthPixels} x ${dm.heightPixels}",
            densityDpi = dm.densityDpi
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
