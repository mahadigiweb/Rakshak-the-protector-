import React, { useState } from 'react';
import { CheckCircle2, Copy, KeyRound, ShieldCheck, XCircle } from 'lucide-react';
import type { Language } from '../lib/i18n';
import { TRANSLATIONS } from '../lib/i18n';

export interface ActivatedLicense {
  tier: 'FREE' | 'PREMIUM';
  holderName: string;
  plan?: 'TRIAL_14D' | 'PRO_1Y';
  licenseId?: string;
  expiresAtIso?: string;
  activationKey?: string;
}

interface ActivationViewProps {
  lang: Language;
  license: ActivatedLicense;
  onActivateSuccess: (next: ActivatedLicense) => void;
  onDeactivate: () => void;
}

export const ActivationView: React.FC<ActivationViewProps> = ({
  lang,
  license,
  onActivateSuccess,
  onDeactivate,
}) => {
  const t = TRANSLATIONS[lang];
  const [holderName, setHolderName] = useState('MahaDigiweb User');
  const [keyInput, setKeyInput] = useState(license.activationKey ?? '');
  const [statusMessage, setStatusMessage] = useState<{
    type: 'ok' | 'error';
    text: string;
  } | null>(null);
  const [busy, setBusy] = useState(false);
  const [copied, setCopied] = useState(false);

  const handleIssueKey = async (plan: 'TRIAL_14D' | 'PRO_1Y') => {
    setBusy(true);
    setStatusMessage(null);
    try {
      const res = await fetch('/api/license/issue', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ holderName, plan }),
      });
      const data = await res.json();
      if (!res.ok || !data.activationKey) {
        setStatusMessage({ type: 'error', text: 'Failed to issue signed activation key.' });
        return;
      }
      setKeyInput(data.activationKey);
      setStatusMessage({
        type: 'ok',
        text: `Issued signed ${plan === 'TRIAL_14D' ? '14-Day Trial' : '1-Year PRO'} key (${data.licenseId}). Tap "${t.activation.activateBtn}" to verify & activate.`,
      });
    } catch {
      setStatusMessage({
        type: 'error',
        text: 'License server unreachable. Ensure the Express server is running.',
      });
    } finally {
      setBusy(false);
    }
  };

  const handleVerifyAndActivate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!keyInput.trim()) return;
    setBusy(true);
    setStatusMessage(null);
    try {
      const res = await fetch('/api/license/verify', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ activationKey: keyInput.trim() }),
      });
      const data = await res.json();
      if (!res.ok || !data.valid) {
        setStatusMessage({
          type: 'error',
          text: data.reason || 'Activation key verification failed.',
        });
        return;
      }
      onActivateSuccess({
        tier: 'PREMIUM',
        holderName: data.holderName,
        plan: data.plan,
        licenseId: data.licenseId,
        expiresAtIso: data.expiresAtIso,
        activationKey: keyInput.trim(),
      });
      setStatusMessage({
        type: 'ok',
        text: `RAKSHAK PRO activated for ${data.holderName} (ID: ${data.licenseId}).`,
      });
    } catch {
      setStatusMessage({
        type: 'error',
        text: 'Unable to reach license verification endpoint.',
      });
    } finally {
      setBusy(false);
    }
  };

  const handleCopyKey = async () => {
    if (!keyInput.trim()) return;
    await navigator.clipboard.writeText(keyInput.trim());
    setCopied(true);
    setTimeout(() => setCopied(false), 1600);
  };

  return (
    <div className="space-y-6">
      <div>
        <h2 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-slate-100">
          {t.activation.title}
        </h2>
        <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">
          {t.activation.subtitle}
        </p>
      </div>

      {/* Current License Status */}
      <section className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-[#0E172A] md:p-6">
        <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
          <div className="flex items-center gap-3">
            <ShieldCheck
              className={`h-8 w-8 shrink-0 ${
                license.tier === 'PREMIUM' ? 'text-emerald-500' : 'text-blue-500'
              }`}
            />
            <div>
              <div className="text-base font-bold text-slate-900 dark:text-slate-100">
                {license.tier === 'PREMIUM' ? t.activation.statusPro : t.activation.statusFree}
              </div>
              <div className="text-xs text-slate-500 dark:text-slate-400 tabular-nums">
                Holder: {license.holderName}
                {license.licenseId ? ` · ID: ${license.licenseId}` : ''}
                {license.expiresAtIso
                  ? ` · Expires: ${new Date(license.expiresAtIso).toLocaleDateString()}`
                  : ''}
              </div>
            </div>
          </div>

          {license.tier === 'PREMIUM' && (
            <button
              type="button"
              onClick={() => {
                onDeactivate();
                setStatusMessage(null);
              }}
              className="min-h-[40px] rounded-lg border border-slate-200 px-4 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800 whitespace-nowrap cursor-pointer"
            >
              {t.activation.deactivateBtn}
            </button>
          )}
        </div>
      </section>

      {/* Issue & Verify Form */}
      <section className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-[#0E172A] md:p-6 space-y-5">
        <div className="space-y-2">
          <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300">
            License Holder / Mobile Device Name
          </label>
          <input
            type="text"
            value={holderName}
            onChange={(e) => setHolderName(e.target.value)}
            className="w-full max-w-md rounded-lg border border-slate-200 bg-slate-50 px-3.5 py-2.5 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-100"
          />
          <div className="flex flex-wrap gap-2.5 pt-1">
            <button
              type="button"
              disabled={busy}
              onClick={() => void handleIssueKey('TRIAL_14D')}
              className="min-h-[42px] rounded-lg border border-slate-200 bg-slate-50 px-4 py-2 text-xs font-semibold text-slate-800 hover:bg-slate-100 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-200 dark:hover:bg-slate-700 cursor-pointer"
            >
              {t.activation.issueTrialBtn}
            </button>
            <button
              type="button"
              disabled={busy}
              onClick={() => void handleIssueKey('PRO_1Y')}
              className="min-h-[42px] rounded-lg border border-emerald-600/30 bg-emerald-600/10 px-4 py-2 text-xs font-semibold text-emerald-700 hover:bg-emerald-600/20 dark:text-emerald-300 cursor-pointer"
            >
              {t.activation.issueProBtn}
            </button>
          </div>
        </div>

        <form onSubmit={(e) => void handleVerifyAndActivate(e)} className="space-y-3 border-t border-slate-100 pt-5 dark:border-slate-800">
          <div className="flex items-center justify-between">
            <label className="text-xs font-semibold text-slate-700 dark:text-slate-300">
              ECDSA-Signed Activation Key (RKSH1)
            </label>
            {keyInput && (
              <button
                type="button"
                onClick={() => void handleCopyKey()}
                className="inline-flex items-center gap-1 text-xs font-medium text-blue-600 hover:underline dark:text-blue-400 cursor-pointer"
              >
                <Copy className="h-3.5 w-3.5" />
                <span>{copied ? 'Copied' : 'Copy Key'}</span>
              </button>
            )}
          </div>
          <textarea
            rows={3}
            value={keyInput}
            onChange={(e) => setKeyInput(e.target.value)}
            placeholder={t.activation.placeholder}
            className="w-full rounded-lg border border-slate-200 bg-slate-50 p-3 font-mono text-xs text-slate-900 placeholder:text-slate-400 focus:border-blue-500 focus:outline-none dark:border-slate-700 dark:bg-slate-900 dark:text-slate-100"
          />

          {statusMessage && (
            <div
              className={`flex items-start gap-2 text-xs font-medium ${
                statusMessage.type === 'ok'
                  ? 'text-emerald-600 dark:text-emerald-400'
                  : 'text-red-600 dark:text-red-400'
              }`}
            >
              {statusMessage.type === 'ok' ? (
                <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
              ) : (
                <XCircle className="mt-0.5 h-4 w-4 shrink-0" />
              )}
              <span>{statusMessage.text}</span>
            </div>
          )}

          <button
            type="submit"
            disabled={busy || !keyInput.trim()}
            className="inline-flex min-h-[44px] items-center gap-2 rounded-lg bg-blue-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50 cursor-pointer"
          >
            <KeyRound className="h-4 w-4" />
            <span>{busy ? 'Verifying Signature...' : t.activation.activateBtn}</span>
          </button>
        </form>
      </section>
    </div>
  );
};
