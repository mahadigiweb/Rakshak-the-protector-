import React, { useEffect, useState } from 'react';
import {
  BatteryCharging,
  Cpu,
  HardDrive,
  MemoryStick,
  RefreshCw,
  Smartphone,
  Zap,
} from 'lucide-react';
import {
  formatBytesCompact,
  readLiveDeviceInfo,
  runRealMemoryAndCacheOptimization,
  type LiveDeviceInfo,
  type RealBoostResult,
} from '../lib/deviceOptimizer';
import type { Language } from '../lib/i18n';
import { TRANSLATIONS } from '../lib/i18n';

interface MobileBoostViewProps {
  lang: Language;
  isProActivated: boolean;
  onClearTransientBuffers: () => number;
  onBoostLogged: (summary: string) => void;
  onOpenActivation: () => void;
}

export const MobileBoostView: React.FC<MobileBoostViewProps> = ({
  lang,
  isProActivated,
  onClearTransientBuffers,
  onBoostLogged,
  onOpenActivation,
}) => {
  const t = TRANSLATIONS[lang];
  const [info, setInfo] = useState<LiveDeviceInfo | null>(null);
  const [boostResult, setBoostResult] = useState<RealBoostResult | null>(null);
  const [isBoosting, setIsBoosting] = useState(false);

  const refreshInfo = async () => {
    const live = await readLiveDeviceInfo();
    setInfo(live);
  };

  useEffect(() => {
    void refreshInfo();
  }, []);

  const handleBoost = async () => {
    setIsBoosting(true);
    try {
      const res = await runRealMemoryAndCacheOptimization(onClearTransientBuffers);
      setBoostResult(res);
      await refreshInfo();
      onBoostLogged(
        `Cleared ${res.cacheBucketsCleared} cache bucket(s) and ${res.transientBuffersCleared} scan buffer(s) in ${res.durationMs}ms.`
      );
    } finally {
      setIsBoosting(false);
    }
  };

  const heapRatio =
    info?.jsHeapUsedBytes && info.jsHeapLimitBytes
      ? Math.min(100, Math.round((info.jsHeapUsedBytes / info.jsHeapLimitBytes) * 100))
      : null;

  const storageRatio =
    info?.storageUsageBytes !== null &&
    info?.storageQuotaBytes &&
    info.storageQuotaBytes > 0
      ? Math.min(100, Math.round((info.storageUsageBytes / info.storageQuotaBytes) * 100))
      : null;

  return (
    <div className="space-y-6">
      <div>
        <h2 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-slate-100">
          {t.boost.title}
        </h2>
        <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">{t.boost.subtitle}</p>
      </div>

      {/* Live Mobile Status Posture Banner */}
      {info && (
        <section className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-[#0E172A] grid grid-cols-2 gap-4 sm:grid-cols-4">
          <div>
            <div className="text-xs text-slate-500 dark:text-slate-400">Connection Status</div>
            <div className="mt-1 text-sm font-semibold text-emerald-600 dark:text-emerald-400">
              {info.online ? `${info.networkType} · Online` : 'Offline'}
            </div>
          </div>
          <div>
            <div className="text-xs text-slate-500 dark:text-slate-400">Battery Status</div>
            <div className="mt-1 text-sm font-semibold text-slate-900 dark:text-slate-100 tabular-nums">
              {info.batteryPercent !== null
                ? `${info.batteryPercent}% (${info.batteryCharging ? 'Charging' : 'On Battery'})`
                : 'Restricted'}
            </div>
          </div>
          <div>
            <div className="text-xs text-slate-500 dark:text-slate-400">Device RAM</div>
            <div className="mt-1 text-sm font-semibold text-slate-900 dark:text-slate-100 tabular-nums">
              {info.deviceMemoryGb !== null ? `~${info.deviceMemoryGb} GB` : 'Hidden'}
            </div>
          </div>
          <div>
            <div className="text-xs text-slate-500 dark:text-slate-400">Transport Security</div>
            <div className="mt-1 text-sm font-semibold text-blue-600 dark:text-blue-400">
              {window.location.protocol === 'https:' ? 'HTTPS Encrypted' : 'Local / HTTP'}
            </div>
          </div>
        </section>
      )}

      {/* RAM Cleaner & Mobile Booster Action Card */}
      <section className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-[#0E172A] md:p-6 space-y-5">
        <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
          <div className="flex items-center gap-3">
            <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-blue-600/10 text-blue-600 dark:text-blue-400 shrink-0">
              <Zap className="h-5 w-5" />
            </div>
            <div>
              <h3 className="text-base font-semibold text-slate-900 dark:text-slate-100">
                {t.boost.ramCard}
              </h3>
              <p className="text-xs text-slate-500 dark:text-slate-400 tabular-nums">
                {info?.deviceMemoryGb
                  ? `Reported Device RAM: ~${info.deviceMemoryGb} GB`
                  : 'Hardware RAM estimate restricted by browser'}
                {heapRatio !== null ? ` · Active Heap: ${heapRatio}%` : ''}
              </p>
            </div>
          </div>

          <div className="flex flex-wrap gap-2.5">
            <button
              type="button"
              onClick={() => void handleBoost()}
              disabled={isBoosting}
              className="inline-flex min-h-[44px] flex-1 sm:flex-none items-center justify-center gap-2 rounded-lg bg-blue-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-60 whitespace-nowrap cursor-pointer"
            >
              <MemoryStick className="h-4 w-4" />
              <span>{isBoosting ? 'Optimizing...' : t.boost.boostBtn}</span>
            </button>
            <button
              type="button"
              onClick={() => void refreshInfo()}
              className="inline-flex min-h-[44px] items-center justify-center gap-2 rounded-lg border border-slate-200 px-4 py-2.5 text-sm font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-200 dark:hover:bg-slate-800 whitespace-nowrap cursor-pointer"
            >
              <RefreshCw className="h-4 w-4" />
              <span>{t.boost.refreshBtn}</span>
            </button>
          </div>
        </div>

        {/* Real Heap & Storage Bars */}
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          <div className="rounded-xl bg-slate-50 p-4 dark:bg-[#070D1A] space-y-2">
            <div className="flex items-center justify-between text-xs">
              <span className="font-medium text-slate-600 dark:text-slate-400">
                Runtime JS Heap Memory
              </span>
              <span className="font-mono font-semibold tabular-nums text-slate-900 dark:text-slate-100">
                {info?.jsHeapUsedBytes !== null && info?.jsHeapUsedBytes !== undefined
                  ? `${formatBytesCompact(info.jsHeapUsedBytes)} / ${formatBytesCompact(info.jsHeapTotalBytes)}`
                  : 'Browser Restricted'}
              </span>
            </div>
            <div className="h-2 w-full overflow-hidden rounded-full bg-slate-200 dark:bg-slate-800">
              <div
                className="h-full rounded-full bg-blue-600 transition-all"
                style={{ width: `${heapRatio ?? 18}%` }}
              />
            </div>
          </div>

          <div className="rounded-xl bg-slate-50 p-4 dark:bg-[#070D1A] space-y-2">
            <div className="flex items-center justify-between text-xs">
              <span className="font-medium text-slate-600 dark:text-slate-400">
                App Origin Storage Used
              </span>
              <span className="font-mono font-semibold tabular-nums text-slate-900 dark:text-slate-100">
                {info?.storageUsageBytes !== null && info?.storageUsageBytes !== undefined
                  ? `${formatBytesCompact(info.storageUsageBytes)} / ${formatBytesCompact(info.storageQuotaBytes)}`
                  : 'Unavailable'}
              </span>
            </div>
            <div className="h-2 w-full overflow-hidden rounded-full bg-slate-200 dark:bg-slate-800">
              <div
                className="h-full rounded-full bg-emerald-500 transition-all"
                style={{ width: `${Math.max(4, storageRatio ?? 4)}%` }}
              />
            </div>
          </div>
        </div>

        {boostResult && (
          <div className="border-t border-slate-100 pt-4 dark:border-slate-800 space-y-2">
            <div className="text-sm font-semibold text-emerald-600 dark:text-emerald-400 tabular-nums">
              Optimization Complete ({boostResult.durationMs} ms) · Cache Buckets Cleared:{' '}
              {boostResult.cacheBucketsCleared} · Scan Buffers Released:{' '}
              {boostResult.transientBuffersCleared}
            </div>
            <ul className="space-y-1 text-xs text-slate-600 dark:text-slate-400">
              {boostResult.actionsExecuted.map((act, idx) => (
                <li key={idx}>• {act}</li>
              ))}
            </ul>
          </div>
        )}

        {!isProActivated && (
          <div className="flex flex-col gap-3 rounded-xl bg-slate-50 p-4 dark:bg-[#070D1A] sm:flex-row sm:items-center sm:justify-between">
            <p className="text-xs text-slate-600 dark:text-slate-300">
              Unlock scheduled WorkManager background audits &amp; Android deep cache diagnostics with a RAKSHAK PRO Activation Key.
            </p>
            <button
              type="button"
              onClick={onOpenActivation}
              className="min-h-[38px] rounded-lg bg-emerald-600 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-emerald-700 whitespace-nowrap shrink-0 cursor-pointer"
            >
              Activate PRO Key
            </button>
          </div>
        )}
      </section>

      {/* Live Mobile Hardware & OS Information Grid */}
      <section className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-[#0E172A] md:p-6">
        <div className="flex items-center gap-2.5 mb-4">
          <Smartphone className="h-5 w-5 text-emerald-500" />
          <h3 className="text-base font-semibold text-slate-900 dark:text-slate-100">
            {t.boost.infoCard}
          </h3>
        </div>

        {!info ? (
          <p className="text-sm text-slate-500 dark:text-slate-400">Reading device telemetry...</p>
        ) : (
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
            <InfoTile
              icon={Smartphone}
              label="OS & Platform"
              value={`${info.userAgentSummary} · ${info.platform}`}
            />
            <InfoTile
              icon={Cpu}
              label="CPU Cores & Touch"
              value={`${info.cpuCores ?? 'N/A'} Logical Cores · ${
                info.isTouchDevice ? `${info.maxTouchPoints}-pt Touch` : 'Pointer / Desktop'
              }`}
            />
            <InfoTile
              icon={MemoryStick}
              label="Device Memory (RAM)"
              value={
                info.deviceMemoryGb !== null
                  ? `~${info.deviceMemoryGb} GB (Browser API)`
                  : 'Hidden by Browser Privacy'
              }
            />
            <InfoTile
              icon={BatteryCharging}
              label="Battery & Power"
              value={
                info.batteryPercent !== null
                  ? `${info.batteryPercent}% (${info.batteryCharging ? 'Charging' : 'On Battery'})`
                  : 'Battery API Restricted'
              }
            />
            <InfoTile
              icon={HardDrive}
              label="Display & DPR"
              value={`${info.screenResolution} @ ${info.pixelRatio}x DPR`}
            />
            <InfoTile
              icon={Zap}
              label="Network Link"
              value={`${info.networkType} · ${info.online ? 'Connected' : 'Offline'}`}
            />
          </div>
        )}
      </section>

      {/* Mobile Performance Checklist */}
      <section className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-[#0E172A] md:p-6 space-y-2.5">
        <h3 className="text-sm font-semibold text-slate-900 dark:text-slate-100">
          {t.boost.hygieneTitle}
        </h3>
        <ul className="space-y-1.5 text-xs text-slate-600 dark:text-slate-400">
          <li>• Native Android builds include real ActivityManager.MemoryInfo, StatFs storage checks, BatteryManager thermal readings, and direct Android Storage Settings links.</li>
          <li>• Keep at least 15% internal flash storage free on Android so SQLite/Room and OS paging stay responsive.</li>
          <li>• Disable unrestricted background battery &amp; data usage for unused social/shopping apps in Android App Info.</li>
        </ul>
      </section>
    </div>
  );
};

const InfoTile: React.FC<{
  icon: React.ComponentType<{ className?: string }>;
  label: string;
  value: string;
}> = ({ icon: Icon, label, value }) => (
  <div className="rounded-xl bg-slate-50 p-4 dark:bg-[#070D1A]">
    <div className="flex items-center gap-2 text-xs font-medium text-slate-500 dark:text-slate-400">
      <Icon className="h-3.5 w-3.5 text-blue-500 shrink-0" />
      <span>{label}</span>
    </div>
    <div className="mt-1.5 font-mono text-sm font-semibold text-slate-900 dark:text-slate-100 tabular-nums">
      {value}
    </div>
  </div>
);
