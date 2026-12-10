import React, { useEffect, useRef, useState } from 'react';
import {
  AlertTriangle,
  Archive,
  CheckCircle2,
  Download,
  FileCheck2,
  FolderArchive,
  Globe,
  Info,
  Lock,
  ShieldAlert,
  ShieldCheck,
  Smartphone,
  Trash2,
  Upload,
  Wifi,
} from 'lucide-react';
import type { Language } from '../lib/i18n';
import { TRANSLATIONS } from '../lib/i18n';
import {
  EICAR_TEST_STRING,
  HIGH_RISK_PERMISSIONS,
  analyzeUrlLocally,
  evaluatePermissionCombinations,
  exportReportToPdf,
  type ApkInspectionReport,
  type FileScanResult,
  type QuarantineItem,
  type ScanReportRecord,
  type UrlAnalysisResult,
} from '../lib/securityEngine';
import { readLiveDeviceInfo, type LiveDeviceInfo } from '../lib/deviceOptimizer';
import { RakshakShieldLogo } from './RakshakShieldLogo';

export type NavTab =
  | 'dashboard'
  | 'malware'
  | 'apk'
  | 'boost'
  | 'apps'
  | 'privacy'
  | 'phishing'
  | 'quarantine'
  | 'wifi'
  | 'reports'
  | 'activation'
  | 'android'
  | 'settings';

export interface ActivityLog {
  id: string;
  timestampIso: string;
  title: string;
  detail: string;
  severity: 'info' | 'warning' | 'danger';
}

/* -------------------------------------------------------------------------- */
/* 1. DASHBOARD VIEW                                                          */
/* -------------------------------------------------------------------------- */

interface DashboardViewProps {
  lang: Language;
  reports: ScanReportRecord[];
  quarantine: QuarantineItem[];
  activities: ActivityLog[];
  onNavigate: (tab: NavTab) => void;
  onExportAndroidZip: () => void;
}

export const DashboardView: React.FC<DashboardViewProps> = ({
  lang,
  reports,
  quarantine,
  activities,
  onNavigate,
  onExportAndroidZip,
}) => {
  const t = TRANSLATIONS[lang];
  const [liveStatus, setLiveStatus] = useState<LiveDeviceInfo | null>(null);

  useEffect(() => {
    let active = true;
    void readLiveDeviceInfo().then((info) => {
      if (active) setLiveStatus(info);
    });
    return () => {
      active = false;
    };
  }, []);

  const latestReport = reports[0] ?? null;
  const totalFilesChecked = reports.reduce(
    (acc, r) => acc + r.filesInspected + r.appsAnalyzed,
    0
  );
  const totalThreats = reports.reduce((acc, r) => acc + r.threatsDetected, 0);

  // Honest score computation: unverified until at least one real scan has completed
  const computedScore = (() => {
    if (reports.length === 0) return null;
    let score = 96;
    if (window.location.protocol !== 'https:' && window.location.hostname !== 'localhost') {
      score -= 10;
    }
    score -= Math.min(40, totalThreats * 14);
    score -= Math.min(20, quarantine.length * 6);
    return Math.max(20, score);
  })();

  const shieldStatus: 'unverified' | 'clean' | 'warning' =
    reports.length === 0
      ? 'unverified'
      : totalThreats > 0 || quarantine.length > 0
      ? 'warning'
      : 'clean';

  const statusHeadline =
    shieldStatus === 'unverified'
      ? t.dashboard.unverifiedTitle
      : shieldStatus === 'warning'
      ? t.dashboard.riskFoundTitle
      : t.dashboard.verifiedCleanTitle;

  const statusBody =
    shieldStatus === 'unverified'
      ? t.dashboard.unverifiedDesc
      : `${reports.length} verified check(s) completed · ${totalThreats} threat indicator(s) logged · ${quarantine.length} item(s) isolated in quarantine.`;

  return (
    <div className="space-y-8">
      {/* Primary Hero Anchor */}
      <section className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-[#0E172A] md:p-8">
        <div className="flex flex-col gap-6 lg:flex-row lg:items-center lg:justify-between">
          <div className="flex items-start gap-4">
            <RakshakShieldLogo size={56} status={shieldStatus} />
            <div className="space-y-1.5">
              <p className="text-xs font-medium text-slate-500 dark:text-slate-400">
                {t.brandName} · {t.tagline} · {t.developer}
              </p>
              <h2 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-slate-100 text-balance">
                {statusHeadline}
              </h2>
              <p className="max-w-2xl text-sm leading-relaxed text-slate-600 dark:text-slate-300">
                {statusBody}
              </p>
            </div>
          </div>

          <div className="flex flex-col items-start gap-1 rounded-xl bg-slate-50 px-5 py-4 dark:bg-[#070D1A] lg:items-end shrink-0">
            <span className="text-xs font-medium text-slate-500 dark:text-slate-400">
              {t.dashboard.scoreLabel}
            </span>
            <span className="font-mono text-3xl font-bold tabular-nums text-slate-900 dark:text-slate-100">
              {computedScore !== null ? `${computedScore} / 100` : 'Unverified'}
            </span>
            <span className="max-w-[260px] text-xs text-slate-500 dark:text-slate-400 lg:text-right">
              {t.dashboard.scoreExplanation}
            </span>
          </div>
        </div>

        {/* Primary Action Strip */}
        <div className="mt-6 flex flex-wrap items-center gap-3 border-t border-slate-100 pt-6 dark:border-slate-800">
          <button
            type="button"
            onClick={() => onNavigate('malware')}
            className="inline-flex min-h-[44px] items-center gap-2 rounded-lg bg-blue-600 px-5 py-2.5 text-sm font-semibold text-white transition-colors hover:bg-blue-700 whitespace-nowrap shrink-0 cursor-pointer"
          >
            <FileCheck2 className="h-4 w-4" />
            <span>{t.dashboard.quickScan}</span>
          </button>
          <button
            type="button"
            onClick={() => onNavigate('apk')}
            className="inline-flex min-h-[44px] items-center gap-2 rounded-lg border border-slate-200 bg-white px-4 py-2.5 text-sm font-medium text-slate-800 transition-colors hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800 whitespace-nowrap shrink-0 cursor-pointer"
          >
            <FolderArchive className="h-4 w-4 text-emerald-500" />
            <span>{t.dashboard.apkScan}</span>
          </button>
          <button
            type="button"
            onClick={() => onNavigate('phishing')}
            className="inline-flex min-h-[44px] items-center gap-2 rounded-lg border border-slate-200 bg-white px-4 py-2.5 text-sm font-medium text-slate-800 transition-colors hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800 whitespace-nowrap shrink-0 cursor-pointer"
          >
            <Globe className="h-4 w-4 text-blue-500" />
            <span>{t.dashboard.urlCheck}</span>
          </button>
          <button
            type="button"
            onClick={() => onNavigate('boost')}
            className="inline-flex min-h-[44px] items-center gap-2 rounded-lg border border-slate-200 bg-white px-4 py-2.5 text-sm font-medium text-slate-800 transition-colors hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800 whitespace-nowrap shrink-0 cursor-pointer"
          >
            <Smartphone className="h-4 w-4 text-emerald-500" />
            <span>{t.nav.boost}</span>
          </button>
          <button
            type="button"
            onClick={() => onNavigate('activation')}
            className="inline-flex min-h-[44px] items-center gap-2 rounded-lg border border-slate-200 bg-white px-4 py-2.5 text-sm font-medium text-slate-800 transition-colors hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800 whitespace-nowrap shrink-0 cursor-pointer"
          >
            <Lock className="h-4 w-4 text-blue-500" />
            <span>{t.nav.activation}</span>
          </button>
          <button
            type="button"
            onClick={onExportAndroidZip}
            className="inline-flex min-h-[44px] items-center gap-2 rounded-lg border border-slate-200 bg-white px-4 py-2.5 text-sm font-medium text-slate-800 transition-colors hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800 whitespace-nowrap shrink-0 cursor-pointer"
          >
            <Download className="h-4 w-4 text-slate-500 dark:text-slate-400" />
            <span>{t.dashboard.exportProject}</span>
          </button>
        </div>
      </section>

      {/* Live Mobile Status Summary Card */}
      <section className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-[#0E172A]">
        <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
          <div className="flex items-start gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-emerald-500/10 text-emerald-500 shrink-0">
              <Smartphone className="h-5 w-5" />
            </div>
            <div>
              <h3 className="text-sm font-semibold text-slate-900 dark:text-slate-100">
                {t.dashboard.mobileStatusTitle}
              </h3>
              <p className="mt-0.5 text-xs text-slate-600 dark:text-slate-400 tabular-nums">
                {liveStatus
                  ? `${liveStatus.userAgentSummary} · ${
                      liveStatus.deviceMemoryGb ? `RAM ~${liveStatus.deviceMemoryGb} GB` : 'RAM API restricted'
                    } · ${
                      liveStatus.batteryPercent !== null ? `Battery ${liveStatus.batteryPercent}%` : 'Battery restricted'
                    } · ${liveStatus.networkType} (${liveStatus.online ? 'Online' : 'Offline'})`
                  : 'Reading live device status...'}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={() => onNavigate('boost')}
            className="inline-flex min-h-[40px] items-center justify-center rounded-lg border border-slate-200 px-4 py-2 text-xs font-semibold text-blue-600 hover:bg-slate-50 dark:border-slate-700 dark:text-blue-400 dark:hover:bg-slate-800 whitespace-nowrap shrink-0 cursor-pointer"
          >
            {t.dashboard.openMobileStatus}
          </button>
        </div>
      </section>

      {/* 4-Column Verified KPI Strip */}
      <section className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <KpiCell
          label={t.dashboard.lastScanLabel}
          value={
            latestReport
              ? new Date(latestReport.completedAtIso).toLocaleString()
              : t.dashboard.neverScanned
          }
        />
        <KpiCell
          label={t.dashboard.filesScannedLabel}
          value={String(totalFilesChecked)}
        />
        <KpiCell
          label={t.dashboard.threatsLabel}
          value={String(totalThreats)}
          tone={totalThreats > 0 ? 'danger' : 'neutral'}
        />
        <KpiCell
          label={t.dashboard.quarantineLabel}
          value={String(quarantine.length)}
          tone={quarantine.length > 0 ? 'warning' : 'neutral'}
        />
      </section>

      {/* Recent Activities + Transparency Disclosure */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <section className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-[#0E172A] lg:col-span-7">
          <h3 className="text-base font-semibold text-slate-900 dark:text-slate-100">
            {t.dashboard.recentActivities}
          </h3>
          {activities.length === 0 ? (
            <p className="mt-4 text-sm text-slate-500 dark:text-slate-400">
              {t.dashboard.noActivities}
            </p>
          ) : (
            <ul className="mt-4 divide-y divide-slate-100 dark:divide-slate-800">
              {activities.slice(0, 6).map((act) => (
                <li key={act.id} className="py-3 first:pt-0 last:pb-0">
                  <div className="flex items-baseline justify-between gap-4">
                    <span className="text-sm font-medium text-slate-900 dark:text-slate-100">
                      {act.title}
                    </span>
                    <span className="font-mono text-xs text-slate-500 dark:text-slate-400 tabular-nums shrink-0">
                      {new Date(act.timestampIso).toLocaleTimeString()}
                    </span>
                  </div>
                  <p className="mt-0.5 text-xs text-slate-600 dark:text-slate-400">
                    {act.detail}
                  </p>
                </li>
              ))}
            </ul>
          )}
        </section>

        <section className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-[#0E172A] lg:col-span-5">
          <div className="flex items-start gap-3">
            <Info className="mt-0.5 h-5 w-5 shrink-0 text-blue-500" />
            <div className="space-y-3">
              <h3 className="text-base font-semibold text-slate-900 dark:text-slate-100">
                Security Scope &amp; Sandboxing
              </h3>
              <p className="text-sm leading-relaxed text-slate-600 dark:text-slate-400">
                {t.dashboard.sandboxNote}
              </p>
              <div className="border-t border-slate-100 pt-3 text-xs text-slate-500 dark:border-slate-800 dark:text-slate-400">
                Signature Engine: Local SHA-256 + YARA-pattern rules · Android target SDK 35 (Min API 26)
              </div>
            </div>
          </div>
        </section>
      </div>
    </div>
  );
};

const KpiCell: React.FC<{
  label: string;
  value: string;
  tone?: 'neutral' | 'warning' | 'danger';
}> = ({ label, value, tone = 'neutral' }) => {
  const toneClass =
    tone === 'danger'
      ? 'text-red-600 dark:text-red-400'
      : tone === 'warning'
      ? 'text-amber-600 dark:text-amber-400'
      : 'text-slate-900 dark:text-slate-100';

  return (
    <div className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-[#0E172A]">
      <div className="text-xs font-medium text-slate-500 dark:text-slate-400">{label}</div>
      <div className={`mt-2 font-mono text-xl font-bold tabular-nums truncate ${toneClass}`}>
        {value}
      </div>
    </div>
  );
};

/* -------------------------------------------------------------------------- */
/* 2. MALWARE & FILE SCANNER VIEW                                             */
/* -------------------------------------------------------------------------- */

interface MalwareScannerViewProps {
  lang: Language;
  results: FileScanResult[];
  quarantinedHashes: Set<string>;
  isScanning: boolean;
  onScanFiles: (files: FileList) => void;
  onTestEicar: () => void;
  onQuarantine: (res: FileScanResult) => void;
}

export const MalwareScannerView: React.FC<MalwareScannerViewProps> = ({
  lang,
  results,
  quarantinedHashes,
  isScanning,
  onScanFiles,
  onTestEicar,
  onQuarantine,
}) => {
  const t = TRANSLATIONS[lang];
  const fileInputRef = useRef<HTMLInputElement>(null);

  return (
    <div className="space-y-6">
      <div>
        <h2 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-slate-100">
          {t.scanner.title}
        </h2>
        <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">{t.scanner.subtitle}</p>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-[#0E172A]">
        <input
          ref={fileInputRef}
          type="file"
          multiple
          className="hidden"
          onChange={(e) => {
            if (e.target.files && e.target.files.length > 0) {
              onScanFiles(e.target.files);
              e.target.value = '';
            }
          }}
        />
        <div className="flex flex-col gap-4 md:flex-row md:items-center md:justify-between">
          <div className="flex flex-wrap items-center gap-3">
            <button
              type="button"
              onClick={() => fileInputRef.current?.click()}
              disabled={isScanning}
              className="inline-flex min-h-[44px] items-center gap-2 rounded-lg bg-blue-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-60 whitespace-nowrap shrink-0 cursor-pointer"
            >
              <Upload className="h-4 w-4" />
              <span>{isScanning ? 'Hashing & Inspecting...' : t.scanner.pickFiles}</span>
            </button>
            <button
              type="button"
              onClick={onTestEicar}
              disabled={isScanning}
              className="inline-flex min-h-[44px] items-center gap-2 rounded-lg border border-slate-200 px-4 py-2.5 text-sm font-medium text-slate-800 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-200 dark:hover:bg-slate-800 whitespace-nowrap shrink-0 cursor-pointer"
            >
              <ShieldAlert className="h-4 w-4 text-amber-500" />
              <span>{t.scanner.testEicar}</span>
            </button>
          </div>
          <p className="max-w-md text-xs text-slate-500 dark:text-slate-400">
            {t.scanner.eicarExplain}
          </p>
        </div>
      </div>

      {results.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-slate-300 p-10 text-center text-sm text-slate-500 dark:border-slate-700 dark:text-slate-400">
          {t.scanner.noResults}
        </div>
      ) : (
        <div className="divide-y divide-slate-200 rounded-2xl border border-slate-200 bg-white dark:divide-slate-800 dark:border-slate-800 dark:bg-[#0E172A]">
          {results.map((res) => {
            const isQuarantined = quarantinedHashes.has(res.sha256);
            return (
              <div key={res.id} className="p-5 space-y-2.5">
                <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
                  <div>
                    <div className="flex items-center gap-2.5">
                      {res.verdict === 'SAFE' ? (
                        <CheckCircle2 className="h-4 w-4 text-emerald-500 shrink-0" />
                      ) : (
                        <AlertTriangle className="h-4 w-4 text-red-500 shrink-0" />
                      )}
                      <span className="font-semibold text-slate-900 dark:text-slate-100">
                        {res.fileName}
                      </span>
                    </div>
                    <p className="mt-1 text-xs text-slate-500 dark:text-slate-400 tabular-nums">
                      Verdict: {res.verdict} · Severity: {res.severity} · Confidence: {res.confidencePercent}% · Size: {res.sizeBytes.toLocaleString()} bytes
                    </p>
                  </div>

                  {res.verdict !== 'SAFE' && (
                    <button
                      type="button"
                      disabled={isQuarantined}
                      onClick={() => onQuarantine(res)}
                      className="inline-flex min-h-[40px] items-center gap-2 rounded-lg border border-red-200 bg-red-50 px-3.5 py-2 text-xs font-semibold text-red-700 hover:bg-red-100 disabled:opacity-50 dark:border-red-900/60 dark:bg-red-950/40 dark:text-red-300 whitespace-nowrap shrink-0 cursor-pointer"
                    >
                      <Archive className="h-3.5 w-3.5" />
                      <span>{isQuarantined ? t.scanner.quarantinedLabel : t.scanner.quarantineBtn}</span>
                    </button>
                  )}
                </div>

                <div className="font-mono text-xs text-slate-600 dark:text-slate-400 break-all">
                  SHA-256: {res.sha256}
                </div>

                <ul className="space-y-1 text-xs text-slate-700 dark:text-slate-300">
                  {res.reasons.map((r, idx) => (
                    <li key={idx}>• {r}</li>
                  ))}
                </ul>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
};

/* -------------------------------------------------------------------------- */
/* 3. APK SECURITY SCANNER VIEW                                               */
/* -------------------------------------------------------------------------- */

interface ApkScannerViewProps {
  lang: Language;
  report: ApkInspectionReport | null;
  isScanning: boolean;
  onInspectApk: (file: File) => void;
}

export const ApkScannerView: React.FC<ApkScannerViewProps> = ({
  lang,
  report,
  isScanning,
  onInspectApk,
}) => {
  const t = TRANSLATIONS[lang];
  const inputRef = useRef<HTMLInputElement>(null);

  return (
    <div className="space-y-6">
      <div>
        <h2 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-slate-100">
          {t.apk.title}
        </h2>
        <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">{t.apk.subtitle}</p>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-[#0E172A]">
        <input
          ref={inputRef}
          type="file"
          accept=".apk,application/vnd.android.package-archive"
          className="hidden"
          onChange={(e) => {
            const file = e.target.files?.[0];
            if (file) {
              onInspectApk(file);
              e.target.value = '';
            }
          }}
        />
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <button
            type="button"
            onClick={() => inputRef.current?.click()}
            disabled={isScanning}
            className="inline-flex min-h-[44px] items-center gap-2 rounded-lg bg-blue-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-60 whitespace-nowrap shrink-0 cursor-pointer"
          >
            <FolderArchive className="h-4 w-4" />
            <span>{isScanning ? 'Inspecting APK Archive...' : t.apk.pickApk}</span>
          </button>
          <span className="text-xs text-slate-500 dark:text-slate-400">
            Static inspection only · Never installs or executes APK payloads
          </span>
        </div>
      </div>

      {!report ? (
        <div className="rounded-2xl border border-dashed border-slate-300 p-10 text-center text-sm text-slate-500 dark:border-slate-700 dark:text-slate-400">
          {t.apk.noApk}
        </div>
      ) : (
        <div className="space-y-6 rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-[#0E172A]">
          <div className="flex flex-col gap-2 border-b border-slate-100 pb-4 dark:border-slate-800 sm:flex-row sm:items-center sm:justify-between">
            <div>
              <h3 className="text-lg font-bold text-slate-900 dark:text-slate-100">
                {report.fileName}
              </h3>
              <p className="text-xs text-slate-500 dark:text-slate-400 tabular-nums">
                Package: {report.packageName} · Size: {report.fileSizeBytes.toLocaleString()} bytes · DEX files: {report.dexFiles.length} · Native .so libs: {report.nativeLibraries.length}
              </p>
            </div>
            <div className="text-left sm:text-right">
              <div
                className={`text-base font-bold ${
                  report.verdict === 'SAFE'
                    ? 'text-emerald-600 dark:text-emerald-400'
                    : report.verdict === 'SUSPICIOUS'
                    ? 'text-amber-600 dark:text-amber-400'
                    : 'text-red-600 dark:text-red-400'
                }`}
              >
                {report.verdict}
              </div>
              <div className="text-xs text-slate-500 dark:text-slate-400 tabular-nums">
                Confidence: {report.confidencePercent}%
              </div>
            </div>
          </div>

          <div className="space-y-1">
            <div className="text-xs font-semibold text-slate-700 dark:text-slate-300">
              APK SHA-256 Digest
            </div>
            <div className="font-mono text-xs text-slate-600 dark:text-slate-400 break-all">
              {report.sha256}
            </div>
          </div>

          <div className="space-y-2">
            <div className="text-xs font-semibold text-slate-700 dark:text-slate-300">
              Inspection Explanations
            </div>
            <ul className="space-y-1 text-sm text-slate-700 dark:text-slate-300">
              {report.explanations.map((exp, i) => (
                <li key={i}>• {exp}</li>
              ))}
            </ul>
          </div>

          <div className="grid grid-cols-1 gap-6 md:grid-cols-2">
            <div>
              <div className="text-xs font-semibold text-slate-700 dark:text-slate-300">
                Signing Certificate Entries ({report.signingCertEntries.length})
              </div>
              {report.signingCertEntries.length === 0 ? (
                <p className="mt-2 text-xs text-slate-500 dark:text-slate-400">
                  No META-INF/*.RSA, .DSA, or .EC certificate block detected.
                </p>
              ) : (
                <ul className="mt-2 space-y-2 font-mono text-xs text-slate-600 dark:text-slate-400">
                  {report.signingCertEntries.map((c) => (
                    <li key={c.name} className="break-all">
                      {c.name}: {c.sha256}
                    </li>
                  ))}
                </ul>
              )}
            </div>

            <div>
              <div className="text-xs font-semibold text-slate-700 dark:text-slate-300">
                Extracted Android Permissions ({report.extractedPermissions.length})
              </div>
              {report.extractedPermissions.length === 0 ? (
                <p className="mt-2 text-xs text-slate-500 dark:text-slate-400">
                  No explicit android.permission.* strings extracted from manifest pool.
                </p>
              ) : (
                <ul className="mt-2 max-h-48 space-y-1 overflow-y-auto font-mono text-xs text-slate-600 dark:text-slate-400">
                  {report.extractedPermissions.map((perm) => (
                    <li
                      key={perm}
                      className={
                        report.suspiciousPermissions.includes(perm)
                          ? 'font-semibold text-amber-600 dark:text-amber-400'
                          : ''
                      }
                    >
                      {perm}
                    </li>
                  ))}
                </ul>
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

/* -------------------------------------------------------------------------- */
/* 4. INSTALLED APP & MANIFEST RISK ANALYZER                                  */
/* -------------------------------------------------------------------------- */

export const InstalledAppAnalyzerView: React.FC<{
  lang: Language;
  lastApkReport: ApkInspectionReport | null;
  onRecordAudit: (summary: string, threats: number, count: number) => void;
}> = ({ lang, lastApkReport, onRecordAudit }) => {
  const t = TRANSLATIONS[lang];
  const [pkgName, setPkgName] = useState('com.example.utility');
  const [sideloaded, setSideloaded] = useState(false);
  const [permText, setPermText] = useState(
    'android.permission.INTERNET\nandroid.permission.CAMERA\nandroid.permission.ACCESS_FINE_LOCATION'
  );
  const [analysis, setAnalysis] = useState<{
    risk: string;
    combinations: string[];
    highRiskPerms: string[];
  } | null>(null);

  const runAnalysis = () => {
    const perms = permText
      .split(/[\n,\s]+/)
      .map((s) => s.trim())
      .filter(Boolean);
    const combinations = evaluatePermissionCombinations(perms);
    const highRiskPerms = perms.filter((p) => HIGH_RISK_PERMISSIONS.has(p));
    const risk =
      combinations.length >= 2
        ? 'HIGH'
        : combinations.length === 1 || sideloaded
        ? 'MODERATE'
        : 'LOW';

    setAnalysis({ risk, combinations, highRiskPerms });
    onRecordAudit(
      `Evaluated ${pkgName} (${perms.length} permissions, ${combinations.length} high-risk combinations).`,
      combinations.length,
      1
    );
  };

  const loadFromLastApk = () => {
    if (!lastApkReport) return;
    setPkgName(lastApkReport.packageName);
    setPermText(lastApkReport.extractedPermissions.join('\n'));
  };

  return (
    <div className="space-y-6">
      <div>
        <h2 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-slate-100">
          {t.apps.title}
        </h2>
        <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">{t.apps.subtitle}</p>
      </div>

      <div className="rounded-xl border border-slate-200 bg-white p-5 text-sm text-slate-600 dark:border-slate-800 dark:bg-[#0E172A] dark:text-slate-300">
        {t.apps.note}
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <div className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-[#0E172A] lg:col-span-6">
          <div>
            <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300">
              Package Identifier
            </label>
            <input
              type="text"
              value={pkgName}
              onChange={(e) => setPkgName(e.target.value)}
              className="mt-1.5 w-full rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 font-mono text-xs text-slate-900 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-100"
            />
          </div>
          <div>
            <div className="flex items-center justify-between">
              <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300">
                Requested Android Permissions (one per line)
              </label>
              {lastApkReport && (
                <button
                  type="button"
                  onClick={loadFromLastApk}
                  className="text-xs font-medium text-blue-600 hover:underline dark:text-blue-400 cursor-pointer"
                >
                  Load from last APK scan
                </button>
              )}
            </div>
            <textarea
              rows={6}
              value={permText}
              onChange={(e) => setPermText(e.target.value)}
              className="mt-1.5 w-full rounded-lg border border-slate-200 bg-slate-50 p-3 font-mono text-xs text-slate-900 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-100"
            />
          </div>
          <label className="flex items-center gap-2.5 text-sm text-slate-700 dark:text-slate-300">
            <input
              type="checkbox"
              checked={sideloaded}
              onChange={(e) => setSideloaded(e.target.checked)}
              className="h-4 w-4 rounded border-slate-300 text-blue-600"
            />
            <span>Sideloaded outside verified Play Store installer</span>
          </label>
          <button
            type="button"
            onClick={runAnalysis}
            className="inline-flex min-h-[44px] items-center gap-2 rounded-lg bg-blue-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-blue-700 cursor-pointer"
          >
            <Smartphone className="h-4 w-4" />
            <span>{t.apps.analyzeBtn}</span>
          </button>
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-[#0E172A] lg:col-span-6">
          <h3 className="text-base font-semibold text-slate-900 dark:text-slate-100">
            Risk Assessment Output
          </h3>
          {!analysis ? (
            <p className="mt-3 text-sm text-slate-500 dark:text-slate-400">
              Run the permission analyzer to inspect suspicious permission combinations and risk level.
            </p>
          ) : (
            <div className="mt-4 space-y-4">
              <div className="text-sm">
                <span className="text-slate-500 dark:text-slate-400">Package:</span>{' '}
                <span className="font-mono font-semibold text-slate-900 dark:text-slate-100">
                  {pkgName}
                </span>{' '}
                ·{' '}
                <span
                  className={`font-bold ${
                    analysis.risk === 'HIGH'
                      ? 'text-red-500'
                      : analysis.risk === 'MODERATE'
                      ? 'text-amber-500'
                      : 'text-emerald-500'
                  }`}
                >
                  {analysis.risk} RISK
                </span>
              </div>

              <div>
                <div className="text-xs font-semibold text-slate-700 dark:text-slate-300">
                  Suspicious Permission Combinations ({analysis.combinations.length})
                </div>
                {analysis.combinations.length === 0 ? (
                  <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
                    No toxic permission combinations detected.
                  </p>
                ) : (
                  <ul className="mt-1 space-y-1 text-xs text-amber-600 dark:text-amber-400">
                    {analysis.combinations.map((c, idx) => (
                      <li key={idx}>• {c}</li>
                    ))}
                  </ul>
                )}
              </div>

              <div>
                <div className="text-xs font-semibold text-slate-700 dark:text-slate-300">
                  Sensitive Permissions ({analysis.highRiskPerms.length})
                </div>
                <ul className="mt-1 space-y-1 font-mono text-xs text-slate-600 dark:text-slate-400">
                  {analysis.highRiskPerms.map((p) => (
                    <li key={p}>• {p}</li>
                  ))}
                </ul>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

/* -------------------------------------------------------------------------- */
/* 5. PRIVACY ADVISOR VIEW                                                    */
/* -------------------------------------------------------------------------- */

export const PrivacyAdvisorView: React.FC<{ lang: Language }> = ({ lang }) => {
  const t = TRANSLATIONS[lang];
  const [browserPerms, setBrowserPerms] = useState<Array<{ name: string; state: string }>>([]);

  const queryPermissions = async () => {
    if (!navigator.permissions) return;
    const names = ['camera', 'microphone', 'geolocation', 'notifications'] as const;
    const results: Array<{ name: string; state: string }> = [];
    for (const name of names) {
      try {
        const status = await navigator.permissions.query({ name: name as PermissionName });
        results.push({ name, state: status.state });
      } catch {
        results.push({ name, state: 'unsupported' });
      }
    }
    setBrowserPerms(results);
  };

  useEffect(() => {
    void queryPermissions();
  }, []);

  const androidCategories = [
    {
      category: 'Camera',
      permission: 'android.permission.CAMERA',
      guidance:
        'Unnecessary for flashlights, calculators, or offline file utilities. Restrict to "While using the app".',
    },
    {
      category: 'Microphone',
      permission: 'android.permission.RECORD_AUDIO',
      guidance:
        'Required only for voice calls, recorders, or speech input. Audit background audio indicators in Android Privacy Dashboard.',
    },
    {
      category: 'Location & Background Location',
      permission: 'ACCESS_FINE_LOCATION / ACCESS_BACKGROUND_LOCATION',
      guidance:
        'Prefer Approximate location unless turn-by-turn navigation is active; revoke "Allow all the time" for non-essential apps.',
    },
    {
      category: 'Contacts',
      permission: 'android.permission.READ_CONTACTS',
      guidance:
        'High social-graph exposure. Loan, wallpaper, or utility apps rarely have a legitimate need for contact lists.',
    },
    {
      category: 'SMS',
      permission: 'READ_SMS / RECEIVE_SMS',
      guidance:
        'Protects banking OTPs and two-factor codes. In Android App Settings, prefer Android SMS Retriever API instead of blanket SMS access.',
    },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <h2 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-slate-100">
            {t.privacy.title}
          </h2>
          <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">{t.privacy.subtitle}</p>
        </div>
        <button
          type="button"
          onClick={() => void queryPermissions()}
          className="inline-flex min-h-[40px] items-center gap-2 rounded-lg border border-slate-200 bg-white px-4 py-2 text-xs font-medium text-slate-800 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800 whitespace-nowrap shrink-0 cursor-pointer"
        >
          {t.privacy.refreshOrigin}
        </button>
      </div>

      {/* Live Browser Permission Audit */}
      <div className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-[#0E172A]">
        <h3 className="text-sm font-semibold text-slate-900 dark:text-slate-100">
          Live Browser Origin Permission State (navigator.permissions)
        </h3>
        <div className="mt-4 grid grid-cols-2 gap-4 md:grid-cols-4">
          {browserPerms.map((p) => (
            <div key={p.name} className="rounded-xl bg-slate-50 p-4 dark:bg-[#070D1A]">
              <div className="text-xs capitalize text-slate-500 dark:text-slate-400">{p.name}</div>
              <div className="mt-1 font-mono text-sm font-semibold text-slate-900 dark:text-slate-100">
                {p.state}
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* Android Sensitive Permission Advisory */}
      <div className="divide-y divide-slate-200 rounded-2xl border border-slate-200 bg-white dark:divide-slate-800 dark:border-slate-800 dark:bg-[#0E172A]">
        {androidCategories.map((item) => (
          <div key={item.category} className="p-5">
            <div className="flex flex-col gap-1 sm:flex-row sm:items-baseline sm:justify-between">
              <span className="font-semibold text-slate-900 dark:text-slate-100">
                {item.category}
              </span>
              <span className="font-mono text-xs text-slate-500 dark:text-slate-400">
                {item.permission}
              </span>
            </div>
            <p className="mt-1.5 text-sm text-slate-600 dark:text-slate-400">{item.guidance}</p>
          </div>
        ))}
      </div>
    </div>
  );
};

/* -------------------------------------------------------------------------- */
/* 6. PHISHING & WEB PROTECTION VIEW                                          */
/* -------------------------------------------------------------------------- */

export const PhishingProtectionView: React.FC<{
  lang: Language;
  history: UrlAnalysisResult[];
  onCheckUrl: (res: UrlAnalysisResult) => void;
}> = ({ lang, history, onCheckUrl }) => {
  const t = TRANSLATIONS[lang];
  const [urlInput, setUrlInput] = useState('');

  const handleAnalyze = (e: React.FormEvent) => {
    e.preventDefault();
    if (!urlInput.trim()) return;
    onCheckUrl(analyzeUrlLocally(urlInput));
  };

  return (
    <div className="space-y-6">
      <div>
        <h2 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-slate-100">
          {t.phishing.title}
        </h2>
        <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">
          {t.phishing.subtitle} · {t.phishing.privacyBadge}
        </p>
      </div>

      <form
        onSubmit={handleAnalyze}
        className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-[#0E172A]"
      >
        <div className="flex flex-col gap-3 sm:flex-row">
          <input
            type="text"
            value={urlInput}
            onChange={(e) => setUrlInput(e.target.value)}
            placeholder={t.phishing.placeholder}
            className="flex-1 rounded-lg border border-slate-200 bg-slate-50 px-4 py-2.5 font-mono text-sm text-slate-900 placeholder:text-slate-400 focus:border-blue-500 focus:outline-none dark:border-slate-700 dark:bg-slate-900 dark:text-slate-100"
          />
          <button
            type="submit"
            disabled={!urlInput.trim()}
            className="inline-flex min-h-[44px] items-center justify-center gap-2 rounded-lg bg-blue-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50 whitespace-nowrap shrink-0 cursor-pointer"
          >
            <Globe className="h-4 w-4" />
            <span>{t.phishing.analyzeBtn}</span>
          </button>
        </div>
        <div className="mt-3 flex flex-wrap gap-4 text-xs text-slate-500 dark:text-slate-400">
          <button
            type="button"
            onClick={() => setUrlInput('https://testsafebrowsing.appspot.com')}
            className="hover:text-blue-500 underline cursor-pointer"
          >
            Try verification test host
          </button>
          <button
            type="button"
            onClick={() => setUrlInput('http://192.168.1.12/sbi-kyc-update.xyz')}
            className="hover:text-blue-500 underline cursor-pointer"
          >
            Try suspicious IP + HTTP URL
          </button>
        </div>
      </form>

      {history.length > 0 && (
        <div className="divide-y divide-slate-200 rounded-2xl border border-slate-200 bg-white dark:divide-slate-800 dark:border-slate-800 dark:bg-[#0E172A]">
          {history.map((item) => (
            <div key={item.id} className="p-5 space-y-2">
              <div className="flex flex-col gap-1 sm:flex-row sm:items-center sm:justify-between">
                <span className="font-mono text-sm font-semibold text-slate-900 dark:text-slate-100 break-all">
                  {item.normalizedUrl}
                </span>
                <span
                  className={`text-xs font-bold shrink-0 ${
                    item.verdict === 'SAFE'
                      ? 'text-emerald-600 dark:text-emerald-400'
                      : item.verdict === 'CAUTION'
                      ? 'text-amber-600 dark:text-amber-400'
                      : 'text-red-600 dark:text-red-400'
                  }`}
                >
                  {item.verdict}
                </span>
              </div>
              <ul className="space-y-1 text-xs text-slate-600 dark:text-slate-400">
                {item.reasons.map((r, i) => (
                  <li key={i}>• {r}</li>
                ))}
              </ul>
              <ul className="space-y-1 text-xs text-slate-500 dark:text-slate-400">
                {item.recommendations.map((rec, i) => (
                  <li key={i}>Recommended: {rec}</li>
                ))}
              </ul>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};

/* -------------------------------------------------------------------------- */
/* 7. QUARANTINE MANAGER VIEW                                                 */
/* -------------------------------------------------------------------------- */

export const QuarantineManagerView: React.FC<{
  lang: Language;
  items: QuarantineItem[];
  onRestore: (item: QuarantineItem) => void;
  onDelete: (id: string) => void;
}> = ({ lang, items, onRestore, onDelete }) => {
  const t = TRANSLATIONS[lang];
  const [confirmAction, setConfirmAction] = useState<{
    type: 'restore' | 'delete';
    item: QuarantineItem;
  } | null>(null);

  return (
    <div className="space-y-6">
      <div>
        <h2 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-slate-100">
          {t.quarantine.title}
        </h2>
        <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">{t.quarantine.subtitle}</p>
      </div>

      {items.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-slate-300 p-10 text-center text-sm text-slate-500 dark:border-slate-700 dark:text-slate-400">
          {t.quarantine.empty}
        </div>
      ) : (
        <div className="divide-y divide-slate-200 rounded-2xl border border-slate-200 bg-white dark:divide-slate-800 dark:border-slate-800 dark:bg-[#0E172A]">
          {items.map((item) => (
            <div key={item.id} className="p-5 space-y-2">
              <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
                <div>
                  <div className="font-semibold text-slate-900 dark:text-slate-100">
                    {item.fileName}
                  </div>
                  <div className="text-xs text-slate-500 dark:text-slate-400 tabular-nums">
                    Severity: {item.severity} · {item.sizeBytes.toLocaleString()} bytes · Isolated {new Date(item.quarantinedAtIso).toLocaleString()}
                  </div>
                </div>
                <div className="flex items-center gap-2 shrink-0">
                  <button
                    type="button"
                    onClick={() => setConfirmAction({ type: 'restore', item })}
                    className="min-h-[38px] rounded-lg border border-slate-200 px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800 cursor-pointer"
                  >
                    {t.quarantine.restore}
                  </button>
                  <button
                    type="button"
                    onClick={() => setConfirmAction({ type: 'delete', item })}
                    className="inline-flex min-h-[38px] items-center gap-1.5 rounded-lg bg-red-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-red-700 cursor-pointer"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                    <span>{t.quarantine.deletePerm}</span>
                  </button>
                </div>
              </div>
              <div className="font-mono text-xs text-slate-500 dark:text-slate-400 break-all">
                SHA-256: {item.sha256}
              </div>
              <p className="text-xs text-slate-600 dark:text-slate-300">{item.reason}</p>
            </div>
          ))}
        </div>
      )}

      {confirmAction && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-4 backdrop-blur-xs">
          <div className="w-full max-w-md rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-[#0E172A]">
            <h3 className="text-lg font-bold text-slate-900 dark:text-slate-100">
              {confirmAction.type === 'delete'
                ? 'Confirm Permanent Deletion'
                : 'Confirm Quarantine Restore'}
            </h3>
            <p className="mt-2 text-sm text-slate-600 dark:text-slate-300">
              {confirmAction.type === 'delete'
                ? `Permanently delete '${confirmAction.item.fileName}' from quarantine storage? This cannot be undone.`
                : `Restore '${confirmAction.item.fileName}' from quarantine? Only restore files you trust.`}
            </p>
            <div className="mt-6 flex justify-end gap-3">
              <button
                type="button"
                onClick={() => setConfirmAction(null)}
                className="min-h-[40px] rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 dark:border-slate-700 dark:text-slate-300 cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  if (confirmAction.type === 'delete') {
                    onDelete(confirmAction.item.id);
                  } else {
                    onRestore(confirmAction.item);
                  }
                  setConfirmAction(null);
                }}
                className={`min-h-[40px] rounded-lg px-4 py-2 text-sm font-semibold text-white cursor-pointer ${
                  confirmAction.type === 'delete'
                    ? 'bg-red-600 hover:bg-red-700'
                    : 'bg-blue-600 hover:bg-blue-700'
                }`}
              >
                Confirm
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

/* -------------------------------------------------------------------------- */
/* 8. WI-FI & NETWORK SECURITY VIEW                                           */
/* -------------------------------------------------------------------------- */

export const WifiSecurityView: React.FC<{ lang: Language }> = ({ lang }) => {
  const t = TRANSLATIONS[lang];
  const [encryption, setEncryption] = useState<'WPA3' | 'WPA2' | 'WEP' | 'OPEN'>('WPA2');
  const [privateDns, setPrivateDns] = useState(true);
  const [captivePortal, setCaptivePortal] = useState(false);

  const navConn = (navigator as Navigator & {
    connection?: { effectiveType?: string; downlink?: number; rtt?: number; type?: string };
  }).connection;

  const isUnsafe = encryption === 'OPEN' || encryption === 'WEP';
  const riskLabel = isUnsafe
    ? 'UNSAFE NETWORK CONFIGURATION'
    : !privateDns || captivePortal
    ? 'MODERATE CAUTION'
    : 'HARDENED CONFIGURATION';

  return (
    <div className="space-y-6">
      <div>
        <h2 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-slate-100">
          {t.wifi.title}
        </h2>
        <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">{t.wifi.subtitle}</p>
      </div>

      {/* Live Browser Network Telemetry */}
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <KpiCell
          label="Transport Protocol"
          value={window.location.protocol === 'https:' ? 'HTTPS (TLS Encrypted)' : window.location.protocol.toUpperCase()}
        />
        <KpiCell
          label="Effective Link"
          value={navConn?.effectiveType?.toUpperCase() ?? 'Browser API restricted'}
        />
        <KpiCell
          label="Estimated Downlink / RTT"
          value={
            navConn?.downlink !== undefined
              ? `${navConn.downlink} Mbps · ${navConn.rtt ?? 0} ms`
              : 'Unavailable in browser'
          }
        />
      </div>

      {/* Wi-Fi Configuration Evaluator */}
      <div className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-[#0E172A] space-y-5">
        <div className="flex items-center gap-2.5">
          <Wifi className="h-5 w-5 text-blue-500" />
          <h3 className="text-base font-semibold text-slate-900 dark:text-slate-100">
            Wi-Fi Security Standard Evaluator
          </h3>
        </div>

        <div className="flex flex-wrap gap-2">
          {(['WPA3', 'WPA2', 'WEP', 'OPEN'] as const).map((mode) => (
            <button
              key={mode}
              type="button"
              onClick={() => setEncryption(mode)}
              className={`min-h-[40px] rounded-lg px-4 py-2 text-xs font-semibold cursor-pointer ${
                encryption === mode
                  ? 'bg-blue-600 text-white'
                  : 'bg-slate-100 text-slate-700 dark:bg-slate-800 dark:text-slate-300'
              }`}
            >
              {mode === 'OPEN' ? 'Open (No Password)' : mode}
            </button>
          ))}
        </div>

        <div className="flex flex-wrap gap-6 text-sm text-slate-700 dark:text-slate-300">
          <label className="flex items-center gap-2">
            <input
              type="checkbox"
              checked={privateDns}
              onChange={(e) => setPrivateDns(e.target.checked)}
            />
            <span>Private DNS (DNS-over-TLS) Enabled</span>
          </label>
          <label className="flex items-center gap-2">
            <input
              type="checkbox"
              checked={captivePortal}
              onChange={(e) => setCaptivePortal(e.target.checked)}
            />
            <span>Public / Captive Portal Hotspot</span>
          </label>
        </div>

        <div className="border-t border-slate-100 pt-4 dark:border-slate-800 space-y-2">
          <div
            className={`text-sm font-bold ${
              isUnsafe
                ? 'text-red-500'
                : !privateDns || captivePortal
                ? 'text-amber-500'
                : 'text-emerald-500'
            }`}
          >
            {riskLabel}
          </div>
          <ul className="space-y-1 text-xs text-slate-600 dark:text-slate-400">
            {isUnsafe && (
              <li>
                • {encryption} networks expose unencrypted traffic or broken legacy keys; avoid banking or credential entry.
              </li>
            )}
            {!privateDns && (
              <li>• Enable Android Private DNS (e.g., dns.quad9.net) to encrypt DNS lookups.</li>
            )}
            {captivePortal && (
              <li>• Public captive portals may intercept local traffic; use trusted HTTPS or a verified VPN.</li>
            )}
            <li>• {t.wifi.disclaimer}</li>
          </ul>
        </div>
      </div>
    </div>
  );
};

/* -------------------------------------------------------------------------- */
/* 9. REPORTS & PDF EXPORT VIEW                                               */
/* -------------------------------------------------------------------------- */

export const ReportsView: React.FC<{
  lang: Language;
  reports: ScanReportRecord[];
}> = ({ lang, reports }) => {
  const t = TRANSLATIONS[lang];

  return (
    <div className="space-y-6">
      <div>
        <h2 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-slate-100">
          {t.reports.title}
        </h2>
        <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">{t.reports.subtitle}</p>
      </div>

      {reports.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-slate-300 p-10 text-center text-sm text-slate-500 dark:border-slate-700 dark:text-slate-400">
          {t.reports.empty}
        </div>
      ) : (
        <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white dark:border-slate-800 dark:bg-[#0E172A]">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-slate-200 text-xs font-semibold text-slate-500 dark:border-slate-800 dark:text-slate-400">
              <tr>
                <th className="px-5 py-3.5">Date &amp; Time</th>
                <th className="px-5 py-3.5">Scan Type</th>
                <th className="px-5 py-3.5 text-right">Files / Apps</th>
                <th className="px-5 py-3.5 text-right">Threats</th>
                <th className="px-5 py-3.5">Severity</th>
                <th className="px-5 py-3.5 text-right">Export</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
              {reports.map((r) => (
                <tr key={r.id} className="hover:bg-slate-50 dark:hover:bg-slate-800/40">
                  <td className="px-5 py-3.5 font-mono text-xs text-slate-600 dark:text-slate-300 tabular-nums whitespace-nowrap">
                    {new Date(r.completedAtIso).toLocaleString()}
                  </td>
                  <td className="px-5 py-3.5 font-medium text-slate-900 dark:text-slate-100">
                    {r.scanType}
                  </td>
                  <td className="px-5 py-3.5 text-right font-mono tabular-nums text-slate-700 dark:text-slate-300">
                    {r.filesInspected + r.appsAnalyzed}
                  </td>
                  <td className="px-5 py-3.5 text-right font-mono tabular-nums text-slate-700 dark:text-slate-300">
                    {r.threatsDetected}
                  </td>
                  <td className="px-5 py-3.5 text-xs font-semibold text-slate-700 dark:text-slate-300">
                    {r.highestSeverity}
                  </td>
                  <td className="px-5 py-3.5 text-right">
                    <button
                      type="button"
                      onClick={() => exportReportToPdf(r, lang)}
                      className="inline-flex min-h-[36px] items-center gap-1.5 rounded-lg border border-slate-200 px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-100 dark:border-slate-700 dark:text-slate-200 dark:hover:bg-slate-800 whitespace-nowrap cursor-pointer"
                    >
                      <Download className="h-3.5 w-3.5" />
                      <span>{t.reports.exportPdf}</span>
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};

/* -------------------------------------------------------------------------- */
/* 10. SETTINGS, TIERS & LEGAL VIEW                                           */
/* -------------------------------------------------------------------------- */

export const SettingsView: React.FC<{
  lang: Language;
  isDark: boolean;
  onSetTheme: (dark: boolean) => void;
  onSetLang: (lang: Language) => void;
  onClearHistory: () => void;
}> = ({ lang, isDark, onSetTheme, onSetLang, onClearHistory }) => {
  const t = TRANSLATIONS[lang];

  return (
    <div className="space-y-6">
      <div>
        <h2 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-slate-100">
          {t.settings.title}
        </h2>
      </div>

      <div className="grid grid-cols-1 gap-6 md:grid-cols-2">
        <div className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-[#0E172A] space-y-4">
          <h3 className="text-base font-semibold text-slate-900 dark:text-slate-100">
            {t.settings.theme} &amp; {t.settings.language}
          </h3>
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => onSetTheme(true)}
              className={`min-h-[40px] rounded-lg px-4 py-2 text-xs font-semibold cursor-pointer ${
                isDark
                  ? 'bg-blue-600 text-white'
                  : 'bg-slate-100 text-slate-700 dark:bg-slate-800 dark:text-slate-300'
              }`}
            >
              {t.settings.dark}
            </button>
            <button
              type="button"
              onClick={() => onSetTheme(false)}
              className={`min-h-[40px] rounded-lg px-4 py-2 text-xs font-semibold cursor-pointer ${
                !isDark
                  ? 'bg-blue-600 text-white'
                  : 'bg-slate-100 text-slate-700 dark:bg-slate-800 dark:text-slate-300'
              }`}
            >
              {t.settings.light}
            </button>
          </div>
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => onSetLang('en')}
              className={`min-h-[40px] rounded-lg px-4 py-2 text-xs font-semibold cursor-pointer ${
                lang === 'en'
                  ? 'bg-emerald-600 text-white'
                  : 'bg-slate-100 text-slate-700 dark:bg-slate-800 dark:text-slate-300'
              }`}
            >
              English
            </button>
            <button
              type="button"
              onClick={() => onSetLang('mr')}
              className={`min-h-[40px] rounded-lg px-4 py-2 text-xs font-semibold cursor-pointer ${
                lang === 'mr'
                  ? 'bg-emerald-600 text-white'
                  : 'bg-slate-100 text-slate-700 dark:bg-slate-800 dark:text-slate-300'
              }`}
            >
              मराठी (Marathi)
            </button>
          </div>
          <div className="pt-2">
            <button
              type="button"
              onClick={onClearHistory}
              className="min-h-[38px] rounded-lg border border-red-200 px-3.5 py-1.5 text-xs font-medium text-red-600 hover:bg-red-50 dark:border-red-900/50 dark:text-red-400 dark:hover:bg-red-950/30 cursor-pointer"
            >
              Clear Local Scan History
            </button>
          </div>
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-[#0E172A] space-y-2.5">
          <div className="flex items-center gap-2">
            <ShieldCheck className="h-5 w-5 text-emerald-500" />
            <h3 className="text-base font-semibold text-slate-900 dark:text-slate-100">
              {t.settings.aboutTitle}
            </h3>
          </div>
          <p className="text-sm font-medium text-slate-800 dark:text-slate-200">
            RAKSHAK – THE PROTECTOR · Version 1.0.0
          </p>
          <p className="text-sm text-slate-600 dark:text-slate-400">
            Developer: MAHADIGIWEB · Contact: 9011133698
          </p>
          <p className="text-xs leading-relaxed text-slate-500 dark:text-slate-400">
            Privacy Policy: Rakshak processes files, APKs, and URL checks locally on-device. User files and browsing history are never uploaded without explicit opt-in. License tokens on Android are stored via Android Keystore EncryptedSharedPreferences without hardcoded secrets.
          </p>
        </div>
      </div>

      {/* Commercial Free vs Premium Matrix */}
      <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white dark:border-slate-800 dark:bg-[#0E172A]">
        <div className="border-b border-slate-200 px-6 py-4 dark:border-slate-800">
          <h3 className="text-base font-semibold text-slate-900 dark:text-slate-100">
            {t.settings.tierTitle}
          </h3>
        </div>
        <table className="w-full text-left text-sm">
          <thead className="border-b border-slate-200 text-xs font-semibold text-slate-500 dark:border-slate-800 dark:text-slate-400">
            <tr>
              <th className="px-6 py-3">Capability</th>
              <th className="px-6 py-3">Free Edition (Personal)</th>
              <th className="px-6 py-3">Premium Edition (Play Billing / Keystore)</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100 text-xs text-slate-700 dark:divide-slate-800 dark:text-slate-300">
            <tr>
              <td className="px-6 py-3 font-medium">App &amp; APK Security Scanner</td>
              <td className="px-6 py-3">On-demand local SHA-256 &amp; manifest audit</td>
              <td className="px-6 py-3">Includes automatic WorkManager scheduled audits</td>
            </tr>
            <tr>
              <td className="px-6 py-3 font-medium">Threat Intelligence Database</td>
              <td className="px-6 py-3">Manual signed database updates</td>
              <td className="px-6 py-3">Automatic ECDSA-signed updates + opt-in cloud lookup</td>
            </tr>
            <tr>
              <td className="px-6 py-3 font-medium">Phishing &amp; Web Protection</td>
              <td className="px-6 py-3">Manual local URL reputation check</td>
              <td className="px-6 py-3">Explicit user-enabled VpnService local DNS filtering</td>
            </tr>
            <tr>
              <td className="px-6 py-3 font-medium">Security Reports</td>
              <td className="px-6 py-3">Last scan summary &amp; PDF export</td>
              <td className="px-6 py-3">Extended historical reports &amp; full PDF archive</td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  );
};
