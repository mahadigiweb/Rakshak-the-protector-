package com.mahadigiweb.rakshak.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.mahadigiweb.rakshak.data.local.RakshakDatabase
import com.mahadigiweb.rakshak.data.local.ScanReportEntity
import com.mahadigiweb.rakshak.engine.ApkSecurityScanner
import com.mahadigiweb.rakshak.engine.InstalledAppAnalyzer
import java.util.concurrent.TimeUnit

object SecurityScheduler {
    const val CHANNEL_ID = "rakshak_security_alerts"

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Rakshak Security Scans",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Background security audit and signature update notifications"
            }
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    fun scheduleDailyScan(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork("rakshak_periodic_scan")
            return
        }
        val request = PeriodicWorkRequestBuilder<PeriodicSecurityScanWorker>(24, TimeUnit.HOURS).build()
        wm.enqueueUniquePeriodicWork(
            "rakshak_periodic_scan",
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}

class PeriodicSecurityScanWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = RakshakDatabase.getInstance(applicationContext)
        val apkScanner = ApkSecurityScanner(applicationContext, db.threatSignatureDao())
        val appAnalyzer = InstalledAppAnalyzer(applicationContext, db.threatSignatureDao(), apkScanner)

        val started = System.currentTimeMillis()
        val apps = appAnalyzer.analyzeInstalledApps(includeSystemApps = false)
        val highRisks = apps.count { it.riskLevel.name in listOf("HIGH", "CRITICAL") }
        val completed = System.currentTimeMillis()

        db.scanReportDao().insertReport(
            ScanReportEntity(
                scanType = "SCHEDULED_APP_AUDIT",
                startedAtEpochMs = started,
                completedAtEpochMs = completed,
                filesInspected = 0,
                appsAnalyzed = apps.size,
                threatsDetected = highRisks,
                highestSeverity = if (highRisks > 0) "HIGH" else "NONE",
                summaryNotes = "Scheduled WorkManager audit inspected ${apps.size} user-installed applications.",
                recommendedActions = if (highRisks > 0) "Review flagged applications in Installed App Analyzer." else "No critical indicators found."
            )
        )

        SecurityScheduler.ensureNotificationChannel(applicationContext)
        val nm = applicationContext.getSystemService(NotificationManager::class.java)
        val notification = NotificationCompat.Builder(applicationContext, SecurityScheduler.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle("Rakshak Scheduled Check Complete")
            .setContentText("Analyzed ${apps.size} apps · $highRisks high-risk alerts")
            .setAutoCancel(true)
            .build()
        nm.notify(1001, notification)

        return Result.success()
    }
}

/**
 * Explicit opt-in Android VpnService for local DNS phishing filtering.
 * Activated ONLY when the user explicitly toggles Web Shield and confirms Android's VpnService.prepare() dialog.
 */
class RakshakDnsVpnService : VpnService() {
    private var vpnInterface: ParcelFileDescriptor? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (vpnInterface == null) {
            val builder = Builder()
                .setSession("Rakshak Local DNS Filter")
                .addAddress("10.10.0.2", 32)
                .addDnsServer("9.9.9.9")
                .addRoute("9.9.9.9", 32)
            vpnInterface = builder.establish()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        vpnInterface?.close()
        vpnInterface = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.mahadigiweb.rakshak.STOP_DNS_VPN"
    }
}
