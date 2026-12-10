import { useEffect, useMemo, useState } from 'react';
import {
  Archive,
  Code2,
  FileCheck2,
  FileText,
  FolderArchive,
  Globe,
  KeyRound,
  LayoutDashboard,
  MemoryStick,
  Menu,
  Moon,
  Settings,
  Shield,
  Smartphone,
  Sun,
  Wifi,
  X,
} from 'lucide-react';
import { ActivationView, type ActivatedLicense } from './components/ActivationModal';
import { AndroidProjectExplorer } from './components/AndroidProjectExplorer';
import { MobileBoostView } from './components/MobileBoostView';
import { RakshakShieldLogo } from './components/RakshakShieldLogo';
import {
  ApkScannerView,
  DashboardView,
  InstalledAppAnalyzerView,
  MalwareScannerView,
  PhishingProtectionView,
  PrivacyAdvisorView,
  QuarantineManagerView,
  ReportsView,
  SettingsView,
  WifiSecurityView,
  type ActivityLog,
  type NavTab,
} from './components/SecurityModules';
import { downloadAndroidProjectZip } from './lib/androidProjectExport';
import { TRANSLATIONS, type Language } from './lib/i18n';
import {
  EICAR_TEST_STRING,
  inspectRealApkFile,
  scanRealBuffer,
  type ApkInspectionReport,
  type FileScanResult,
  type QuarantineItem,
  type ScanReportRecord,
  type UrlAnalysisResult,
} from './lib/securityEngine';

const STORAGE_KEYS = {
  theme: 'rakshak_theme_dark',
  lang: 'rakshak_lang',
  reports: 'rakshak_reports_v1',
  quarantine: 'rakshak_quarantine_v1',
  activities: 'rakshak_activities_v1',
  license: 'rakshak_license_v1',
};

function readStorage<T>(key: string, fallback: T): T {
  try {
    const raw = localStorage.getItem(key);
    return raw ? (JSON.parse(raw) as T) : fallback;
  } catch {
    return fallback;
  }
}

export default function App() {
  const [isDark, setIsDark] = useState<boolean>(() => readStorage(STORAGE_KEYS.theme, true));
  const [lang, setLang] = useState<Language>(() => readStorage(STORAGE_KEYS.lang, 'en'));
  const [activeTab, setActiveTab] = useState<NavTab>('dashboard');
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  const [reports, setReports] = useState<ScanReportRecord[]>(() =>
    readStorage(STORAGE_KEYS.reports, [])
  );
  const [quarantine, setQuarantine] = useState<QuarantineItem[]>(() =>
    readStorage(STORAGE_KEYS.quarantine, [])
  );
  const [activities, setActivities] = useState<ActivityLog[]>(() =>
    readStorage(STORAGE_KEYS.activities, [])
  );
  const [license, setLicense] = useState<ActivatedLicense>(() =>
    readStorage(STORAGE_KEYS.license, { tier: 'FREE', holderName: 'Personal User' })
  );

  const [fileResults, setFileResults] = useState<FileScanResult[]>([]);
  const [apkReport, setApkReport] = useState<ApkInspectionReport | null>(null);
  const [urlHistory, setUrlHistory] = useState<UrlAnalysisResult[]>([]);
  const [isScanning, setIsScanning] = useState(false);

  useEffect(() => {
    const root = document.documentElement;
    if (isDark) root.classList.add('dark');
    else root.classList.remove('dark');
    localStorage.setItem(STORAGE_KEYS.theme, JSON.stringify(isDark));
  }, [isDark]);

  useEffect(() => {
    localStorage.setItem(STORAGE_KEYS.lang, JSON.stringify(lang));
  }, [lang]);

  useEffect(() => {
    localStorage.setItem(STORAGE_KEYS.reports, JSON.stringify(reports));
  }, [reports]);

  useEffect(() => {
    localStorage.setItem(STORAGE_KEYS.quarantine, JSON.stringify(quarantine));
  }, [quarantine]);

  useEffect(() => {
    localStorage.setItem(STORAGE_KEYS.activities, JSON.stringify(activities));
  }, [activities]);

  useEffect(() => {
    localStorage.setItem(STORAGE_KEYS.license, JSON.stringify(license));
  }, [license]);

  const t = TRANSLATIONS[lang];

  const quarantinedHashes = useMemo(
    () => new Set(quarantine.map((q) => q.sha256)),
    [quarantine]
  );

  const logActivity = (
    title: string,
    detail: string,
    severity: ActivityLog['severity'] = 'info'
  ) => {
    setActivities((prev) => [
      { id: crypto.randomUUID(), timestampIso: new Date().toISOString(), title, detail, severity },
      ...prev.slice(0, 29),
    ]);
  };

  const handleScanFiles = async (fileList: FileList) => {
    setIsScanning(true);
    try {
      const files = Array.from(fileList);
      const scanned: FileScanResult[] = [];
      for (const f of files) {
        const buf = await f.arrayBuffer();
        scanned.push(await scanRealBuffer(f.name, buf));
      }
      setFileResults((prev) => [...scanned, ...prev]);

      const threats = scanned.filter((r) => r.verdict !== 'SAFE').length;
      const highest = scanned.some((r) => r.severity === 'CRITICAL')
        ? 'CRITICAL'
        : scanned.some((r) => r.severity === 'HIGH')
        ? 'HIGH'
        : scanned.some((r) => r.severity === 'MEDIUM')
        ? 'MEDIUM'
        : 'NONE';

      const newReport: ScanReportRecord = {
        id: crypto.randomUUID(),
        scanType: 'FILE_SCAN',
        completedAtIso: new Date().toISOString(),
        filesInspected: scanned.length,
        appsAnalyzed: 0,
        threatsDetected: threats,
        highestSeverity: highest,
        summary: `Inspected ${scanned.length} user-selected file(s) using Web Crypto SHA-256 and YARA-style rule checks.`,
        recommendedActions:
          threats > 0
            ? 'Review flagged files and isolate or delete untrusted payloads.'
            : 'No known threat signatures or header anomalies detected.',
      };
      setReports((prev) => [newReport, ...prev]);
      logActivity(
        'File Scan Completed',
        `${scanned.length} file(s) inspected · ${threats} alert(s).`,
        threats > 0 ? 'warning' : 'info'
      );
    } finally {
      setIsScanning(false);
    }
  };

  const handleTestEicar = async () => {
    setIsScanning(true);
    try {
      const encoded = new TextEncoder().encode(EICAR_TEST_STRING);
      const res = await scanRealBuffer('eicar_test_validation.com', encoded.buffer);
      setFileResults((prev) => [res, ...prev]);
      const report: ScanReportRecord = {
        id: crypto.randomUUID(),
        scanType: 'FILE_SCAN',
        completedAtIso: new Date().toISOString(),
        filesInspected: 1,
        appsAnalyzed: 0,
        threatsDetected: 1,
        highestSeverity: res.severity,
        summary: 'Validated detection engine against standard harmless EICAR test vector.',
        recommendedActions: 'Test vector recognized accurately; quarantine or dismiss after verification.',
      };
      setReports((prev) => [report, ...prev]);
      logActivity(
        'EICAR Detection Test',
        `SHA-256 ${res.sha256.slice(0, 16)}... matched baseline test signature.`,
        'warning'
      );
    } finally {
      setIsScanning(false);
    }
  };

  const handleInspectApk = async (file: File) => {
    setIsScanning(true);
    try {
      const report = await inspectRealApkFile(file);
      setApkReport(report);
      const threats = report.verdict === 'SAFE' ? 0 : 1;
      const scanRecord: ScanReportRecord = {
        id: crypto.randomUUID(),
        scanType: 'APK_SCAN',
        completedAtIso: report.scannedAtIso,
        filesInspected: 1,
        appsAnalyzed: 1,
        threatsDetected: threats,
        highestSeverity:
          report.verdict === 'MALICIOUS'
            ? 'CRITICAL'
            : report.verdict === 'SUSPICIOUS'
            ? 'MEDIUM'
            : 'NONE',
        summary: `APK '${report.fileName}' (${report.packageName}) inspected statically without execution. Verdict: ${report.verdict}.`,
        recommendedActions:
          threats > 0
            ? 'Review extracted permissions and signing certificates before installing on Android.'
            : 'APK structure and signing entry verified against local rules.',
      };
      setReports((prev) => [scanRecord, ...prev]);
      logActivity(
        `APK Inspected: ${report.fileName}`,
        `Package ${report.packageName} · Verdict ${report.verdict}`,
        threats > 0 ? 'warning' : 'info'
      );
    } finally {
      setIsScanning(false);
    }
  };

  const handleQuarantine = (res: FileScanResult) => {
    if (quarantinedHashes.has(res.sha256)) return;
    const item: QuarantineItem = {
      id: crypto.randomUUID(),
      fileName: res.fileName,
      sizeBytes: res.sizeBytes,
      sha256: res.sha256,
      reason: res.reasons.join(' | '),
      severity: res.severity,
      quarantinedAtIso: new Date().toISOString(),
      payloadBase64: res.rawBase64,
    };
    setQuarantine((prev) => [item, ...prev]);
    logActivity('File Quarantined', `${res.fileName} isolated in Quarantine Manager.`, 'warning');
  };

  const handleRestoreQuarantine = (item: QuarantineItem) => {
    if (item.payloadBase64) {
      const bin = atob(item.payloadBase64);
      const bytes = new Uint8Array(bin.length);
      for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
      const blob = new Blob([bytes]);
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = item.fileName;
      document.body.appendChild(a);
      a.click();
      a.remove();
      URL.revokeObjectURL(url);
    }
    setQuarantine((prev) => prev.filter((q) => q.id !== item.id));
    logActivity('Quarantine Restored', `${item.fileName} restored by user confirmation.`, 'info');
  };

  const handleDeleteQuarantine = (id: string) => {
    const target = quarantine.find((q) => q.id === id);
    setQuarantine((prev) => prev.filter((q) => q.id !== id));
    if (target) {
      logActivity(
        'Quarantine File Deleted',
        `${target.fileName} permanently removed after user confirmation.`,
        'info'
      );
    }
  };

  const handleCheckUrl = (res: UrlAnalysisResult) => {
    setUrlHistory((prev) => [res, ...prev]);
    const threats = res.verdict === 'PHISHING_RISK' ? 1 : 0;
    const report: ScanReportRecord = {
      id: crypto.randomUUID(),
      scanType: 'URL_CHECK',
      completedAtIso: res.checkedAtIso,
      filesInspected: 0,
      appsAnalyzed: 0,
      threatsDetected: threats,
      highestSeverity:
        res.verdict === 'PHISHING_RISK'
          ? 'HIGH'
          : res.verdict === 'CAUTION'
          ? 'LOW'
          : 'NONE',
      summary: `Local URL check for '${res.host}': ${res.verdict}.`,
      recommendedActions: res.recommendations.join(' '),
    };
    setReports((prev) => [report, ...prev]);
    logActivity(
      `URL Checked: ${res.host}`,
      `Result: ${res.verdict}`,
      res.verdict === 'PHISHING_RISK' ? 'danger' : 'info'
    );
  };

  const clearTransientBuffers = (): number => {
    let released = 0;
    setFileResults((prev) =>
      prev.map((item) => {
        if (item.rawBase64) {
          released++;
          return { ...item, rawBase64: undefined };
        }
        return item;
      })
    );
    return released;
  };

  const navItems: Array<{
    id: NavTab;
    label: string;
    icon: React.ComponentType<{ className?: string }>;
  }> = [
    { id: 'dashboard', label: t.nav.dashboard, icon: LayoutDashboard },
    { id: 'boost', label: t.nav.boost, icon: MemoryStick },
    { id: 'malware', label: t.nav.malware, icon: FileCheck2 },
    { id: 'apk', label: t.nav.apk, icon: FolderArchive },
    { id: 'apps', label: t.nav.apps, icon: Smartphone },
    { id: 'privacy', label: t.nav.privacy, icon: Shield },
    { id: 'phishing', label: t.nav.phishing, icon: Globe },
    { id: 'quarantine', label: t.nav.quarantine, icon: Archive },
    { id: 'wifi', label: t.nav.wifi, icon: Wifi },
    { id: 'reports', label: t.nav.reports, icon: FileText },
    { id: 'activation', label: t.nav.activation, icon: KeyRound },
    { id: 'android', label: t.nav.android, icon: Code2 },
    { id: 'settings', label: t.nav.settings, icon: Settings },
  ];

  const mobileBottomTabs: Array<{
    id: NavTab;
    label: string;
    icon: React.ComponentType<{ className?: string }>;
  }> = [
    { id: 'dashboard', label: t.nav.dashboard, icon: LayoutDashboard },
    { id: 'malware', label: t.nav.malware, icon: FileCheck2 },
    { id: 'boost', label: t.nav.boost, icon: MemoryStick },
    { id: 'apk', label: t.nav.apk, icon: FolderArchive },
    { id: 'activation', label: t.nav.activation, icon: KeyRound },
  ];

  const activeNavLabel = navItems.find((n) => n.id === activeTab)?.label ?? t.nav.dashboard;

  return (
    <div className="min-h-screen bg-slate-50 text-slate-900 dark:bg-[#070D1A] dark:text-slate-100">
      <div className="flex min-h-screen">
        {/* Desktop Sidebar */}
        <aside className="hidden w-64 shrink-0 flex-col border-r border-slate-200 bg-white dark:border-slate-800/80 dark:bg-[#0B1324] lg:flex">
          <div className="flex items-center gap-3 border-b border-slate-200 px-5 py-4 dark:border-slate-800/80">
            <RakshakShieldLogo size={32} status={license.tier === 'PREMIUM' ? 'clean' : 'unverified'} />
            <div className="min-w-0">
              <div className="truncate font-display text-base font-bold tracking-tight text-slate-900 dark:text-white">
                {t.brandName}
              </div>
              <div className="truncate text-[11px] font-medium text-slate-500 dark:text-slate-400">
                {license.tier === 'PREMIUM' ? t.activation.statusPro : t.tagline}
              </div>
            </div>
          </div>

          <nav className="flex-1 space-y-1 overflow-y-auto p-3">
            {navItems.map((item) => {
              const Icon = item.icon;
              const active = activeTab === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => setActiveTab(item.id)}
                  className={`flex min-h-[42px] w-full items-center gap-3 rounded-lg px-3.5 py-2 text-sm font-medium transition-colors cursor-pointer ${
                    active
                      ? 'bg-blue-600 text-white'
                      : 'text-slate-700 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800/70'
                  }`}
                >
                  <Icon className="h-4 w-4 shrink-0" />
                  <span className="truncate">{item.label}</span>
                </button>
              );
            })}
          </nav>

          <div className="border-t border-slate-200 p-4 text-xs text-slate-500 dark:border-slate-800/80 dark:text-slate-400">
            <div>{t.developer}</div>
          </div>
        </aside>

        {/* Main Workspace */}
        <div className="flex min-w-0 flex-1 flex-col">
          {/* Compact Top Bar (Mobile height <= 52px + Bottom bar 60px <= 15% cap) */}
          <header className="sticky top-0 z-30 flex h-13 items-center justify-between gap-4 border-b border-slate-200 bg-white/95 px-4 backdrop-blur-md dark:border-slate-800/80 dark:bg-[#0B1324]/95 md:px-8">
            <div className="flex items-center gap-3 min-w-0">
              <button
                type="button"
                aria-label="Open navigation menu"
                onClick={() => setMobileMenuOpen(true)}
                className="flex min-h-[40px] min-w-[40px] items-center justify-center rounded-lg border border-slate-200 text-slate-700 dark:border-slate-700 dark:text-slate-200 lg:hidden cursor-pointer"
              >
                <Menu className="h-5 w-5" />
              </button>
              <span className="truncate text-sm font-semibold text-slate-900 dark:text-slate-100">
                {activeNavLabel}
              </span>
            </div>

            <div className="flex items-center gap-2 shrink-0">
              <button
                type="button"
                onClick={() => setLang(lang === 'en' ? 'mr' : 'en')}
                className="min-h-[36px] rounded-lg border border-slate-200 px-3 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800 whitespace-nowrap cursor-pointer"
              >
                {lang === 'en' ? 'मराठी' : 'English'}
              </button>
              <button
                type="button"
                aria-label="Toggle theme"
                onClick={() => setIsDark(!isDark)}
                className="flex min-h-[36px] min-w-[36px] items-center justify-center rounded-lg border border-slate-200 text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800 cursor-pointer"
              >
                {isDark ? <Sun className="h-4 w-4" /> : <Moon className="h-4 w-4" />}
              </button>
              <button
                type="button"
                onClick={() => setActiveTab('activation')}
                className={`hidden sm:inline-flex min-h-[36px] items-center gap-1.5 rounded-lg px-3.5 py-1 text-xs font-semibold text-white whitespace-nowrap shrink-0 cursor-pointer ${
                  license.tier === 'PREMIUM'
                    ? 'bg-emerald-600 hover:bg-emerald-700'
                    : 'bg-blue-600 hover:bg-blue-700'
                }`}
              >
                <KeyRound className="h-3.5 w-3.5" />
                <span>
                  {license.tier === 'PREMIUM' ? t.activation.statusPro : t.nav.activation}
                </span>
              </button>
            </div>
          </header>

          {/* Content Container (padded bottom on mobile for fixed thumb tab bar) */}
          <main className="mx-auto w-full max-w-6xl flex-1 p-4 pb-24 md:p-8 lg:pb-8">
            {activeTab === 'dashboard' && (
              <DashboardView
                lang={lang}
                reports={reports}
                quarantine={quarantine}
                activities={activities}
                onNavigate={setActiveTab}
                onExportAndroidZip={() => void downloadAndroidProjectZip()}
              />
            )}
            {activeTab === 'boost' && (
              <MobileBoostView
                lang={lang}
                isProActivated={license.tier === 'PREMIUM'}
                onClearTransientBuffers={clearTransientBuffers}
                onBoostLogged={(summary) =>
                  logActivity('RAM & Cache Optimization', summary, 'info')
                }
                onOpenActivation={() => setActiveTab('activation')}
              />
            )}
            {activeTab === 'malware' && (
              <MalwareScannerView
                lang={lang}
                results={fileResults}
                quarantinedHashes={quarantinedHashes}
                isScanning={isScanning}
                onScanFiles={(files) => void handleScanFiles(files)}
                onTestEicar={() => void handleTestEicar()}
                onQuarantine={handleQuarantine}
              />
            )}
            {activeTab === 'apk' && (
              <ApkScannerView
                lang={lang}
                report={apkReport}
                isScanning={isScanning}
                onInspectApk={(file) => void handleInspectApk(file)}
              />
            )}
            {activeTab === 'apps' && (
              <InstalledAppAnalyzerView
                lang={lang}
                lastApkReport={apkReport}
                onRecordAudit={(summary, threats, count) => {
                  const report: ScanReportRecord = {
                    id: crypto.randomUUID(),
                    scanType: 'APP_PERMISSION_AUDIT',
                    completedAtIso: new Date().toISOString(),
                    filesInspected: 0,
                    appsAnalyzed: count,
                    threatsDetected: threats,
                    highestSeverity: threats > 0 ? 'HIGH' : 'NONE',
                    summary,
                    recommendedActions:
                      threats > 0
                        ? 'Revoke unnecessary dangerous permissions in Android App Settings.'
                        : 'Permission combinations look consistent.',
                  };
                  setReports((prev) => [report, ...prev]);
                  logActivity('App Permission Audit', summary, threats > 0 ? 'warning' : 'info');
                }}
              />
            )}
            {activeTab === 'privacy' && <PrivacyAdvisorView lang={lang} />}
            {activeTab === 'phishing' && (
              <PhishingProtectionView
                lang={lang}
                history={urlHistory}
                onCheckUrl={handleCheckUrl}
              />
            )}
            {activeTab === 'quarantine' && (
              <QuarantineManagerView
                lang={lang}
                items={quarantine}
                onRestore={handleRestoreQuarantine}
                onDelete={handleDeleteQuarantine}
              />
            )}
            {activeTab === 'wifi' && <WifiSecurityView lang={lang} />}
            {activeTab === 'reports' && <ReportsView lang={lang} reports={reports} />}
            {activeTab === 'activation' && (
              <ActivationView
                lang={lang}
                license={license}
                onActivateSuccess={(next) => {
                  setLicense(next);
                  logActivity(
                    'License Activated',
                    `RAKSHAK PRO activated for ${next.holderName} (${next.licenseId}).`,
                    'info'
                  );
                }}
                onDeactivate={() => {
                  setLicense({ tier: 'FREE', holderName: 'Personal User' });
                  logActivity('License Reset', 'Reverted to Free Edition.', 'info');
                }}
              />
            )}
            {activeTab === 'android' && <AndroidProjectExplorer lang={lang} />}
            {activeTab === 'settings' && (
              <SettingsView
                lang={lang}
                isDark={isDark}
                onSetTheme={setIsDark}
                onSetLang={setLang}
                onClearHistory={() => {
                  setReports([]);
                  setActivities([]);
                  setFileResults([]);
                  setApkReport(null);
                  setUrlHistory([]);
                }}
              />
            )}
          </main>
        </div>
      </div>

      {/* Fixed Mobile Bottom Thumb-Zone Navigation Bar (visible < lg) */}
      <nav
        aria-label="Mobile Bottom Navigation"
        className="fixed bottom-0 left-0 right-0 z-40 grid h-15 grid-cols-5 border-t border-slate-200 bg-white/95 backdrop-blur-md dark:border-slate-800 dark:bg-[#0B1324]/95 lg:hidden"
      >
        {mobileBottomTabs.map((tab) => {
          const Icon = tab.icon;
          const active = activeTab === tab.id;
          return (
            <button
              key={tab.id}
              type="button"
              onClick={() => setActiveTab(tab.id)}
              className={`flex min-h-[44px] flex-col items-center justify-center gap-0.5 px-1 text-[10px] font-medium transition-colors cursor-pointer ${
                active
                  ? 'text-blue-600 dark:text-blue-400'
                  : 'text-slate-500 dark:text-slate-400'
              }`}
            >
              <Icon className="h-5 w-5 shrink-0" />
              <span className="max-w-full truncate">{tab.label}</span>
            </button>
          );
        })}
      </nav>

      {/* Mobile Full Module Drawer */}
      {mobileMenuOpen && (
        <div className="fixed inset-0 z-50 flex lg:hidden">
          <div
            className="fixed inset-0 bg-black/60"
            onClick={() => setMobileMenuOpen(false)}
          />
          <aside className="relative z-10 flex w-72 flex-col bg-white p-4 dark:bg-[#0B1324]">
            <div className="flex items-center justify-between border-b border-slate-200 pb-3 dark:border-slate-800">
              <div className="flex items-center gap-2.5">
                <RakshakShieldLogo size={28} status={license.tier === 'PREMIUM' ? 'clean' : 'unverified'} />
                <span className="font-display font-bold">{t.brandName}</span>
              </div>
              <button
                type="button"
                aria-label="Close navigation menu"
                onClick={() => setMobileMenuOpen(false)}
                className="flex min-h-[40px] min-w-[40px] items-center justify-center rounded-lg text-slate-500 cursor-pointer"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
            <nav className="mt-3 flex-1 space-y-1 overflow-y-auto">
              {navItems.map((item) => {
                const Icon = item.icon;
                const active = activeTab === item.id;
                return (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => {
                      setActiveTab(item.id);
                      setMobileMenuOpen(false);
                    }}
                    className={`flex min-h-[44px] w-full items-center gap-3 rounded-lg px-3.5 py-2 text-sm font-medium cursor-pointer ${
                      active
                        ? 'bg-blue-600 text-white'
                        : 'text-slate-700 dark:text-slate-300'
                    }`}
                  >
                    <Icon className="h-4 w-4" />
                    <span>{item.label}</span>
                  </button>
                );
              })}
            </nav>
          </aside>
        </div>
      )}
    </div>
  );
}
