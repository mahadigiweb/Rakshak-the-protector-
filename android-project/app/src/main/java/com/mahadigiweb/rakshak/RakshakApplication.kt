package com.mahadigiweb.rakshak

import android.app.Application
import com.mahadigiweb.rakshak.data.local.RakshakDatabase
import com.mahadigiweb.rakshak.engine.ApkSecurityScanner
import com.mahadigiweb.rakshak.engine.DeviceBoosterAndInfoEngine
import com.mahadigiweb.rakshak.engine.InstalledAppAnalyzer
import com.mahadigiweb.rakshak.engine.MalwareDetectionEngine
import com.mahadigiweb.rakshak.engine.PdfReportGenerator
import com.mahadigiweb.rakshak.engine.PhishingProtectionEngine
import com.mahadigiweb.rakshak.engine.PrivacyAdvisorEngine
import com.mahadigiweb.rakshak.engine.QuarantineManager
import com.mahadigiweb.rakshak.engine.SignatureUpdateManager
import com.mahadigiweb.rakshak.engine.WifiSecurityAnalyzer
import com.mahadigiweb.rakshak.security.ActivationKeyManager
import com.mahadigiweb.rakshak.security.KeystoreManager
import com.mahadigiweb.rakshak.worker.SecurityScheduler

class RakshakApplication : Application() {
    lateinit var database: RakshakDatabase
    lateinit var keystoreManager: KeystoreManager
    lateinit var activationManager: ActivationKeyManager
    lateinit var malwareEngine: MalwareDetectionEngine
    lateinit var apkScanner: ApkSecurityScanner
    lateinit var appAnalyzer: InstalledAppAnalyzer
    lateinit var privacyAdvisor: PrivacyAdvisorEngine
    lateinit var phishingEngine: PhishingProtectionEngine
    lateinit var wifiAnalyzer: WifiSecurityAnalyzer
    lateinit var quarantineManager: QuarantineManager
    lateinit var updateManager: SignatureUpdateManager
    lateinit var pdfGenerator: PdfReportGenerator
    lateinit var deviceBoosterEngine: DeviceBoosterAndInfoEngine

    override fun onCreate() {
        super.onCreate()
        SecurityScheduler.ensureNotificationChannel(this)
        database = RakshakDatabase.getInstance(this)
        keystoreManager = KeystoreManager(this)
        activationManager = ActivationKeyManager(keystoreManager)
        malwareEngine = MalwareDetectionEngine(this, database.threatSignatureDao())
        apkScanner = ApkSecurityScanner(this, database.threatSignatureDao())
        appAnalyzer = InstalledAppAnalyzer(this, database.threatSignatureDao(), apkScanner)
        privacyAdvisor = PrivacyAdvisorEngine(this)
        phishingEngine = PhishingProtectionEngine(database.phishingDomainDao())
        wifiAnalyzer = WifiSecurityAnalyzer(this)
        quarantineManager = QuarantineManager(this, database.quarantineDao(), keystoreManager)
        updateManager = SignatureUpdateManager(database.threatSignatureDao(), database.signatureMetadataDao())
        pdfGenerator = PdfReportGenerator(this)
        deviceBoosterEngine = DeviceBoosterAndInfoEngine(this)
    }
}
