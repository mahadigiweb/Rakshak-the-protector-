import React, { useMemo, useState } from 'react';
import { Check, Copy, Download, FileCode2, Search, Terminal } from 'lucide-react';
import {
  downloadAndroidProjectZip,
  getAndroidProjectFiles,
  type AndroidProjectFile,
} from '../lib/androidProjectExport';
import type { Language } from '../lib/i18n';
import { TRANSLATIONS } from '../lib/i18n';

interface AndroidProjectExplorerProps {
  lang: Language;
}

export const AndroidProjectExplorer: React.FC<AndroidProjectExplorerProps> = ({ lang }) => {
  const t = TRANSLATIONS[lang];
  const files = useMemo(() => getAndroidProjectFiles(), []);
  const [selectedCategory, setSelectedCategory] = useState<string>('ALL');
  const [query, setQuery] = useState('');
  const [activePath, setActivePath] = useState<string>(
    files.find((f) => f.relativePath.endsWith('MalwareDetectionEngine.kt'))?.relativePath ??
      files[0]?.relativePath ??
      ''
  );
  const [copied, setCopied] = useState(false);
  const [downloading, setDownloading] = useState(false);

  const categories: Array<'ALL' | AndroidProjectFile['category']> = [
    'ALL',
    'Kotlin Engines',
    'Compose UI & VM',
    'Database & Security',
    'Gradle & Build',
    'Manifest & Resources',
    'Unit Tests & Docs',
  ];

  const filteredFiles = useMemo(() => {
    return files.filter((f) => {
      const catOk = selectedCategory === 'ALL' || f.category === selectedCategory;
      const q = query.trim().toLowerCase();
      const queryOk = !q || f.relativePath.toLowerCase().includes(q);
      return catOk && queryOk;
    });
  }, [files, selectedCategory, query]);

  const activeFile = useMemo(
    () => files.find((f) => f.relativePath === activePath) ?? filteredFiles[0] ?? null,
    [files, activePath, filteredFiles]
  );

  const handleCopy = async () => {
    if (!activeFile) return;
    await navigator.clipboard.writeText(activeFile.content);
    setCopied(true);
    setTimeout(() => setCopied(false), 1800);
  };

  const handleDownloadZip = async () => {
    setDownloading(true);
    try {
      await downloadAndroidProjectZip();
    } finally {
      setDownloading(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 lg:flex-row lg:items-end lg:justify-between">
        <div>
          <h2 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-slate-100">
            {t.android.title}
          </h2>
          <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">
            {t.android.subtitle}
          </p>
        </div>
        <button
          type="button"
          onClick={handleDownloadZip}
          disabled={downloading}
          className="inline-flex min-h-[44px] items-center justify-center gap-2 rounded-lg bg-blue-600 px-5 py-2.5 text-sm font-semibold text-white transition-colors hover:bg-blue-700 disabled:opacity-60 whitespace-nowrap shrink-0 cursor-pointer"
        >
          <Download className="h-4 w-4" />
          <span>{downloading ? 'Packaging ZIP...' : t.android.downloadZip}</span>
        </button>
      </div>

      {/* Honest build environment note & Play Store AAB instructions */}
      <div className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-[#0E172A]">
        <div className="flex items-start gap-3">
          <Terminal className="mt-0.5 h-5 w-5 shrink-0 text-blue-500" />
          <div className="space-y-2 text-sm">
            <p className="font-semibold text-slate-900 dark:text-slate-100">
              Android Studio &amp; Google Play Store AAB Compilation Guide
            </p>
            <p className="text-slate-600 dark:text-slate-400">
              This browser preview container runs Node.js only (without JDK or Android SDK), so compiled
              <code className="mx-1 rounded bg-slate-100 px-1.5 py-0.5 text-xs dark:bg-slate-800">.apk</code>
              and
              <code className="mx-1 rounded bg-slate-100 px-1.5 py-0.5 text-xs dark:bg-slate-800">.aab</code>
              binaries must be assembled locally in Android Studio Ladybug+ using the exported project below.
            </p>
            <div className="grid gap-2 pt-1 font-mono text-xs text-slate-700 dark:text-slate-300 md:grid-cols-3">
              <div className="rounded-lg bg-slate-50 px-3 py-2 dark:bg-slate-900/70">
                1. Unit Tests: ./gradlew testDebugUnitTest
              </div>
              <div className="rounded-lg bg-slate-50 px-3 py-2 dark:bg-slate-900/70">
                2. Debug APK: ./gradlew assembleDebug
              </div>
              <div className="rounded-lg bg-slate-50 px-3 py-2 dark:bg-slate-900/70">
                3. Play Store AAB: ./gradlew bundleRelease
              </div>
            </div>
          </div>
        </div>
      </div>

      {/* Category Filter Bar */}
      <div className="flex flex-wrap items-center gap-2">
        {categories.map((cat) => (
          <button
            key={cat}
            type="button"
            onClick={() => setSelectedCategory(cat)}
            className={`min-h-[38px] rounded-lg px-3.5 py-1.5 text-xs font-medium transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
              selectedCategory === cat
                ? 'bg-blue-600 text-white'
                : 'bg-slate-100 text-slate-700 hover:bg-slate-200 dark:bg-slate-800/80 dark:text-slate-300 dark:hover:bg-slate-800'
            }`}
          >
            {cat}
          </button>
        ))}
      </div>

      {/* Split Explorer + Source Viewer */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <div className="rounded-xl border border-slate-200 bg-white dark:border-slate-800 dark:bg-[#0E172A] lg:col-span-4">
          <div className="border-b border-slate-200 p-3 dark:border-slate-800">
            <div className="relative">
              <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
              <input
                type="text"
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                placeholder="Filter files (e.g., Room, Apk, Theme)..."
                className="w-full rounded-lg border border-slate-200 bg-slate-50 py-2 pl-9 pr-3 text-xs text-slate-900 placeholder:text-slate-400 focus:border-blue-500 focus:outline-none dark:border-slate-700 dark:bg-slate-900 dark:text-slate-100"
              />
            </div>
            <p className="mt-2 text-xs text-slate-500 dark:text-slate-400 tabular-nums">
              Showing {filteredFiles.length} of {files.length} source files
            </p>
          </div>

          <div className="max-h-[540px] divide-y divide-slate-100 overflow-y-auto dark:divide-slate-800/70">
            {filteredFiles.map((file) => {
              const isSelected = activeFile?.relativePath === file.relativePath;
              return (
                <button
                  key={file.relativePath}
                  type="button"
                  onClick={() => setActivePath(file.relativePath)}
                  className={`flex w-full items-start gap-2.5 px-3.5 py-2.5 text-left transition-colors cursor-pointer ${
                    isSelected
                      ? 'bg-blue-50 text-blue-700 dark:bg-blue-950/50 dark:text-blue-300'
                      : 'text-slate-700 hover:bg-slate-50 dark:text-slate-300 dark:hover:bg-slate-800/50'
                  }`}
                >
                  <FileCode2 className="mt-0.5 h-4 w-4 shrink-0 opacity-75" />
                  <div className="min-w-0 flex-1">
                    <div className="truncate font-mono text-xs font-medium">
                      {file.relativePath.split('/').pop()}
                    </div>
                    <div className="truncate text-[11px] text-slate-500 dark:text-slate-400">
                      {file.relativePath}
                    </div>
                  </div>
                </button>
              );
            })}
          </div>
        </div>

        <div className="flex flex-col rounded-xl border border-slate-200 bg-white dark:border-slate-800 dark:bg-[#0E172A] lg:col-span-8">
          <div className="flex items-center justify-between gap-4 border-b border-slate-200 px-4 py-3 dark:border-slate-800">
            <div className="min-w-0">
              <p className="truncate font-mono text-xs font-semibold text-slate-900 dark:text-slate-100">
                {activeFile?.relativePath ?? 'No file selected'}
              </p>
              {activeFile && (
                <p className="text-xs text-slate-500 dark:text-slate-400 tabular-nums">
                  {activeFile.category} · {activeFile.content.split('\n').length} lines
                </p>
              )}
            </div>
            <button
              type="button"
              onClick={handleCopy}
              disabled={!activeFile}
              className="inline-flex min-h-[36px] items-center gap-1.5 rounded-lg border border-slate-200 px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800 whitespace-nowrap shrink-0 cursor-pointer"
            >
              {copied ? <Check className="h-3.5 w-3.5 text-emerald-500" /> : <Copy className="h-3.5 w-3.5" />}
              <span>{copied ? 'Copied' : 'Copy'}</span>
            </button>
          </div>
          <pre className="max-h-[540px] flex-1 overflow-auto p-4 font-mono text-xs leading-relaxed text-slate-800 dark:text-slate-200">
            <code>{activeFile?.content ?? ''}</code>
          </pre>
        </div>
      </div>
    </div>
  );
};
