export interface LiveDeviceInfo {
  platform: string;
  userAgentSummary: string;
  isTouchDevice: boolean;
  maxTouchPoints: number;
  screenResolution: string;
  pixelRatio: number;
  cpuCores: number | null;
  deviceMemoryGb: number | null;
  jsHeapUsedBytes: number | null;
  jsHeapTotalBytes: number | null;
  jsHeapLimitBytes: number | null;
  storageUsageBytes: number | null;
  storageQuotaBytes: number | null;
  batteryPercent: number | null;
  batteryCharging: boolean | null;
  networkType: string;
  online: boolean;
  capturedAtIso: string;
}

export interface RealBoostResult {
  beforeHeapBytes: number | null;
  afterHeapBytes: number | null;
  beforeStorageBytes: number | null;
  afterStorageBytes: number | null;
  cacheBucketsCleared: number;
  transientBuffersCleared: number;
  durationMs: number;
  actionsExecuted: string[];
}

interface NavigatorExtended extends Navigator {
  deviceMemory?: number;
  connection?: { effectiveType?: string; type?: string };
  getBattery?: () => Promise<{
    level: number;
    charging: boolean;
    chargingTime: number;
    dischargingTime: number;
  }>;
}

interface PerformanceExtended extends Performance {
  memory?: {
    usedJSHeapSize: number;
    totalJSHeapSize: number;
    jsHeapSizeLimit: number;
  };
}

function summarizeUserAgent(ua: string): string {
  if (/Android/i.test(ua)) {
    const match = ua.match(/Android\s([\d.]+)/i);
    return match ? `Android ${match[1]}` : 'Android Device';
  }
  if (/iPhone|iPad|iPod/i.test(ua)) return 'iOS / iPadOS';
  if (/Windows/i.test(ua)) return 'Windows';
  if (/Mac OS X/i.test(ua)) return 'macOS';
  if (/Linux/i.test(ua)) return 'Linux';
  return 'Web Runtime';
}

export async function readLiveDeviceInfo(): Promise<LiveDeviceInfo> {
  const nav = navigator as NavigatorExtended;
  const perf = performance as PerformanceExtended;

  let storageUsageBytes: number | null = null;
  let storageQuotaBytes: number | null = null;
  if (navigator.storage?.estimate) {
    try {
      const est = await navigator.storage.estimate();
      storageUsageBytes = est.usage ?? null;
      storageQuotaBytes = est.quota ?? null;
    } catch {
      storageUsageBytes = null;
    }
  }

  let batteryPercent: number | null = null;
  let batteryCharging: boolean | null = null;
  if (typeof nav.getBattery === 'function') {
    try {
      const bat = await nav.getBattery();
      batteryPercent = Math.round(bat.level * 100);
      batteryCharging = bat.charging;
    } catch {
      batteryPercent = null;
    }
  }

  return {
    platform: nav.platform || 'Unknown',
    userAgentSummary: summarizeUserAgent(nav.userAgent),
    isTouchDevice: nav.maxTouchPoints > 0 || 'ontouchstart' in window,
    maxTouchPoints: nav.maxTouchPoints ?? 0,
    screenResolution: `${window.screen.width} × ${window.screen.height}`,
    pixelRatio: window.devicePixelRatio || 1,
    cpuCores: typeof nav.hardwareConcurrency === 'number' ? nav.hardwareConcurrency : null,
    deviceMemoryGb: typeof nav.deviceMemory === 'number' ? nav.deviceMemory : null,
    jsHeapUsedBytes: perf.memory?.usedJSHeapSize ?? null,
    jsHeapTotalBytes: perf.memory?.totalJSHeapSize ?? null,
    jsHeapLimitBytes: perf.memory?.jsHeapSizeLimit ?? null,
    storageUsageBytes,
    storageQuotaBytes,
    batteryPercent,
    batteryCharging,
    networkType: nav.connection?.effectiveType?.toUpperCase() || (nav.onLine ? 'Online' : 'Offline'),
    online: nav.onLine,
    capturedAtIso: new Date().toISOString(),
  };
}

export async function runRealMemoryAndCacheOptimization(
  clearTransientScanPayloads: () => number
): Promise<RealBoostResult> {
  const start = performance.now();
  const perf = performance as PerformanceExtended;
  const beforeHeapBytes = perf.memory?.usedJSHeapSize ?? null;

  let beforeStorageBytes: number | null = null;
  if (navigator.storage?.estimate) {
    try {
      beforeStorageBytes = (await navigator.storage.estimate()).usage ?? null;
    } catch {
      beforeStorageBytes = null;
    }
  }

  const actionsExecuted: string[] = [];

  // 1. Release transient rawBase64 buffers held in memory from recent file scans
  const transientBuffersCleared = clearTransientScanPayloads();
  actionsExecuted.push(
    `Released ${transientBuffersCleared} transient in-memory scan payload buffer(s).`
  );

  // 2. Clear browser Cache Storage buckets belonging to this origin
  let cacheBucketsCleared = 0;
  if ('caches' in window) {
    try {
      const keys = await caches.keys();
      for (const key of keys) {
        const deleted = await caches.delete(key);
        if (deleted) cacheBucketsCleared++;
      }
      actionsExecuted.push(`Cleared ${cacheBucketsCleared} origin Cache Storage bucket(s).`);
    } catch {
      actionsExecuted.push('Origin Cache Storage API restricted in current context.');
    }
  }

  // 3. Clear transient sessionStorage entries
  try {
    const sessCount = sessionStorage.length;
    sessionStorage.clear();
    actionsExecuted.push(`Cleared ${sessCount} temporary session storage item(s).`);
  } catch {
    // ignore
  }

  // Allow microtask queue to settle before reading post-cleanup metrics
  await new Promise((r) => setTimeout(r, 80));

  const afterHeapBytes = perf.memory?.usedJSHeapSize ?? null;
  let afterStorageBytes: number | null = null;
  if (navigator.storage?.estimate) {
    try {
      afterStorageBytes = (await navigator.storage.estimate()).usage ?? null;
    } catch {
      afterStorageBytes = null;
    }
  }

  actionsExecuted.push(
    'Note: Browser & Android OS sandboxes prevent clearing third-party app RAM; native Android APK uses ActivityManager.MemoryInfo & internal cache cleanup.'
  );

  return {
    beforeHeapBytes,
    afterHeapBytes,
    beforeStorageBytes,
    afterStorageBytes,
    cacheBucketsCleared,
    transientBuffersCleared,
    durationMs: Math.round(performance.now() - start),
    actionsExecuted,
  };
}

export function formatBytesCompact(bytes: number | null): string {
  if (bytes === null || Number.isNaN(bytes)) return 'Unavailable';
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  if (bytes < 1024 * 1024 * 1024) return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
  return `${(bytes / (1024 * 1024 * 1024)).toFixed(2)} GB`;
}
