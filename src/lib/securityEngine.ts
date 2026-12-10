import JSZip from 'jszip';
import { jsPDF } from 'jspdf';
import type { Language } from './i18n';

export type ThreatVerdict = 'SAFE' | 'SUSPICIOUS' | 'MALICIOUS';
export type ThreatSeverity = 'NONE' | 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';

// Industry-standard harmless EICAR test string and its real SHA-256 hash
export const EICAR_TEST_STRING =
  'X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*';
export const EICAR_SHA256 =
  '275a021bbfb6489e54d471899f7db9d1663fc695ec2fe2a2c4538aabf651fd0f';

export interface ThreatSignatureRecord {
  sha256: string;
  familyName: string;
  severity: ThreatSeverity;
  description: string;
}

export const BASELINE_SIGNATURES: ThreatSignatureRecord[] = [
  {
    sha256: EICAR_SHA256,
    familyName: 'EICAR-Standard-AV-Test-File',
    severity: 'MEDIUM',
    description:
      'Industry-standard harmless test vector used solely to verify antivirus SHA-256 and pattern detection logic.',
  },
];

export interface FileScanResult {
  id: string;
  fileName: string;
  sizeBytes: number;
  sha256: string;
  verdict: ThreatVerdict;
  severity: ThreatSeverity;
  confidencePercent: number;
  reasons: string[];
  matchedSignatureFamily?: string;
  scannedAtIso: string;
  rawBase64?: string;
}

export interface ApkInspectionReport {
  id: string;
  fileName: string;
  fileSizeBytes: number;
  sha256: string;
  packageName: string;
  hasAndroidManifest: boolean;
  dexFiles: string[];
  nativeLibraries: string[];
  signingCertEntries: { name: string; sha256: string }[];
  extractedPermissions: string[];
  suspiciousPermissions: string[];
  dangerousCombinations: string[];
  verdict: ThreatVerdict;
  confidencePercent: number;
  explanations: string[];
  scannedAtIso: string;
}

export interface UrlAnalysisResult {
  id: string;
  normalizedUrl: string;
  host: string;
  verdict: 'SAFE' | 'CAUTION' | 'PHISHING_RISK';
  reasons: string[];
  recommendations: string[];
  checkedAtIso: string;
}

export interface QuarantineItem {
  id: string;
  fileName: string;
  sizeBytes: number;
  sha256: string;
  reason: string;
  severity: ThreatSeverity;
  quarantinedAtIso: string;
  payloadBase64?: string;
}

export interface ScanReportRecord {
  id: string;
  scanType: 'FILE_SCAN' | 'APK_SCAN' | 'APP_PERMISSION_AUDIT' | 'URL_CHECK';
  completedAtIso: string;
  filesInspected: number;
  appsAnalyzed: number;
  threatsDetected: number;
  highestSeverity: ThreatSeverity;
  summary: string;
  recommendedActions: string;
}

export async function sha256Hex(buffer: ArrayBuffer): Promise<string> {
  const hashBuffer = await crypto.subtle.digest('SHA-256', buffer);
  return Array.from(new Uint8Array(hashBuffer))
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('');
}

function arrayBufferToBase64(buffer: ArrayBuffer): string {
  const bytes = new Uint8Array(buffer);
  let binary = '';
  const chunk = 0x8000;
  for (let i = 0; i < bytes.length; i += chunk) {
    binary += String.fromCharCode(...bytes.subarray(i, i + chunk));
  }
  return btoa(binary);
}

export const HIGH_RISK_PERMISSIONS = new Set<string>([
  'android.permission.RECEIVE_SMS',
  'android.permission.READ_SMS',
  'android.permission.SEND_SMS',
  'android.permission.BIND_ACCESSIBILITY_SERVICE',
  'android.permission.REQUEST_INSTALL_PACKAGES',
  'android.permission.SYSTEM_ALERT_WINDOW',
  'android.permission.READ_CONTACTS',
  'android.permission.RECORD_AUDIO',
  'android.permission.CAMERA',
  'android.permission.ACCESS_BACKGROUND_LOCATION',
  'android.permission.BIND_DEVICE_ADMIN',
  'android.permission.QUERY_ALL_PACKAGES',
]);

export function evaluatePermissionCombinations(perms: string[]): string[] {
  const set = new Set(perms);
  const findings: string[] = [];

  if (set.has('android.permission.RECEIVE_SMS') && set.has('android.permission.INTERNET')) {
    findings.push('OTP Interception Indicator: Combines RECEIVE_SMS with INTERNET access.');
  }
  if (set.has('android.permission.READ_SMS') && set.has('android.permission.INTERNET')) {
    findings.push('SMS Exfiltration Indicator: Combines READ_SMS with INTERNET access.');
  }
  if (
    set.has('android.permission.BIND_ACCESSIBILITY_SERVICE') &&
    set.has('android.permission.SYSTEM_ALERT_WINDOW')
  ) {
    findings.push('UI Overlay / Auto-Click Risk: Combines Accessibility Service with SYSTEM_ALERT_WINDOW.');
  }
  if (
    set.has('android.permission.REQUEST_INSTALL_PACKAGES') &&
    set.has('android.permission.INTERNET')
  ) {
    findings.push('Dropper Indicator: Can fetch remote payloads and request APK installation.');
  }
  if (set.has('android.permission.READ_CONTACTS') && set.has('android.permission.SEND_SMS')) {
    findings.push('Contact Spam / Worm Indicator: Combines READ_CONTACTS with SEND_SMS.');
  }
  if (
    set.has('android.permission.ACCESS_BACKGROUND_LOCATION') &&
    set.has('android.permission.RECORD_AUDIO')
  ) {
    findings.push('Surveillance Risk: Combines background location tracking with microphone recording.');
  }

  return findings;
}

export async function scanRealBuffer(
  fileName: string,
  buffer: ArrayBuffer,
  customSignatures: ThreatSignatureRecord[] = []
): Promise<FileScanResult> {
  const sha256 = await sha256Hex(buffer);
  const bytes = new Uint8Array(buffer);
  const reasons: string[] = [];
  let verdict: ThreatVerdict = 'SAFE';
  let severity: ThreatSeverity = 'NONE';
  let confidence = 86;
  let matchedFamily: string | undefined;

  // 1. Local SHA-256 signature verification
  const allSigs = [...BASELINE_SIGNATURES, ...customSignatures];
  const sigMatch = allSigs.find((s) => s.sha256.toLowerCase() === sha256.toLowerCase());
  if (sigMatch) {
    verdict = 'MALICIOUS';
    severity = sigMatch.severity;
    confidence = 99;
    matchedFamily = sigMatch.familyName;
    reasons.push(`SHA-256 matches signature '${sigMatch.familyName}': ${sigMatch.description}`);
  }

  // 2. YARA-style pattern rules on accessible inspection window (up to 4 MB)
  const slice = bytes.subarray(0, Math.min(bytes.length, 4 * 1024 * 1024));
  const latin1 = new TextDecoder('latin1').decode(slice);

  if (latin1.includes(EICAR_TEST_STRING)) {
    if (verdict === 'SAFE') {
      verdict = 'MALICIOUS';
      severity = 'MEDIUM';
      confidence = 99;
      matchedFamily = 'EICAR-Standard-AV-Test-File';
    }
    reasons.push('YARA Rule [EICAR_Test_Signature]: Matches standard harmless EICAR test string.');
  }

  const dropperIndicators = [
    'DexClassLoader',
    'Runtime.getRuntime().exec',
    'BIND_ACCESSIBILITY_SERVICE',
    'REQUEST_INSTALL_PACKAGES',
  ];
  const dropperHits = dropperIndicators.filter((pat) => latin1.includes(pat));
  if (dropperHits.length >= 3) {
    if (verdict === 'SAFE') {
      verdict = 'SUSPICIOUS';
      severity = 'HIGH';
      confidence = 84;
    }
    reasons.push(
      `YARA Rule [Android_Dynamic_Dropper]: Matched ${dropperHits.length}/4 indicators (${dropperHits.join(', ')}).`
    );
  }

  // 3. Magic-byte vs extension spoofing check
  const ext = fileName.split('.').pop()?.toLowerCase() ?? '';
  const isElf =
    bytes.length >= 4 &&
    bytes[0] === 0x7f &&
    bytes[1] === 0x45 &&
    bytes[2] === 0x4c &&
    bytes[3] === 0x46;
  const isDex =
    bytes.length >= 3 && bytes[0] === 0x64 && bytes[1] === 0x65 && bytes[2] === 0x78;
  const isPe = bytes.length >= 2 && bytes[0] === 0x4d && bytes[1] === 0x5a;

  if (['jpg', 'jpeg', 'png', 'pdf', 'txt', 'mp3', 'csv'].includes(ext) && (isElf || isDex || isPe)) {
    verdict = 'SUSPICIOUS';
    if (severity === 'NONE') severity = 'HIGH';
    confidence = Math.max(confidence, 91);
    reasons.push(`Executable binary header detected inside a .${ext} file (extension spoofing indicator).`);
  }

  if (reasons.length === 0) {
    reasons.push(
      'No known local SHA-256 signatures, YARA rule hits, or header spoofing indicators detected.'
    );
  }

  return {
    id: crypto.randomUUID(),
    fileName,
    sizeBytes: buffer.byteLength,
    sha256,
    verdict,
    severity,
    confidencePercent: confidence,
    reasons,
    matchedSignatureFamily: matchedFamily,
    scannedAtIso: new Date().toISOString(),
    rawBase64: buffer.byteLength <= 1024 * 1024 ? arrayBufferToBase64(buffer) : undefined,
  };
}

function extractReadableStringsFromAxml(bytes: Uint8Array): string[] {
  const found = new Set<string>();

  // Extract ASCII runs >= 5 chars
  let asciiBuf = '';
  for (let i = 0; i < bytes.length; i++) {
    const c = bytes[i];
    if (c >= 32 && c <= 126) {
      asciiBuf += String.fromCharCode(c);
    } else {
      if (asciiBuf.length >= 5) found.add(asciiBuf);
      asciiBuf = '';
    }
  }
  if (asciiBuf.length >= 5) found.add(asciiBuf);

  // Extract UTF-16LE runs (standard Android binary XML string pool format)
  let utf16Buf = '';
  for (let i = 0; i + 1 < bytes.length; i += 2) {
    const lo = bytes[i];
    const hi = bytes[i + 1];
    if (hi === 0 && lo >= 32 && lo <= 126) {
      utf16Buf += String.fromCharCode(lo);
    } else {
      if (utf16Buf.length >= 5) found.add(utf16Buf);
      utf16Buf = '';
    }
  }
  if (utf16Buf.length >= 5) found.add(utf16Buf);

  return Array.from(found);
}

export async function inspectRealApkFile(
  file: File,
  customSignatures: ThreatSignatureRecord[] = []
): Promise<ApkInspectionReport> {
  const buffer = await file.arrayBuffer();
  const sha256 = await sha256Hex(buffer);
  const explanations: string[] = [];

  let zip: JSZip;
  try {
    zip = await JSZip.loadAsync(buffer);
  } catch {
    return {
      id: crypto.randomUUID(),
      fileName: file.name,
      fileSizeBytes: buffer.byteLength,
      sha256,
      packageName: 'Invalid / Corrupt ZIP Archive',
      hasAndroidManifest: false,
      dexFiles: [],
      nativeLibraries: [],
      signingCertEntries: [],
      extractedPermissions: [],
      suspiciousPermissions: [],
      dangerousCombinations: [],
      verdict: 'SUSPICIOUS',
      confidencePercent: 92,
      explanations: ['File is not a valid ZIP-structured Android APK archive.'],
      scannedAtIso: new Date().toISOString(),
    };
  }

  const entryNames = Object.keys(zip.files);
  const manifestEntry = zip.file('AndroidManifest.xml');
  const dexFiles = entryNames.filter((n) => n.endsWith('.dex'));
  const nativeLibraries = entryNames.filter((n) => n.startsWith('lib/') && n.endsWith('.so'));
  const certEntries = entryNames.filter((n) =>
    /^META-INF\/.*\.(RSA|DSA|EC)$/i.test(n)
  );

  const signingCertEntries: { name: string; sha256: string }[] = [];
  for (const certName of certEntries) {
    const certData = await zip.file(certName)?.async('arraybuffer');
    if (certData) {
      signingCertEntries.push({
        name: certName,
        sha256: await sha256Hex(certData),
      });
    }
  }

  let extractedPermissions: string[] = [];
  let packageName = 'Unavailable (Binary AXML)';

  if (manifestEntry) {
    const manifestBytes = await manifestEntry.async('uint8array');
    const strings = extractReadableStringsFromAxml(manifestBytes);

    extractedPermissions = Array.from(
      new Set(
        strings.filter((s) => /^android\.permission\.[A-Z0-9_]+$/.test(s))
      )
    ).sort();

    // Heuristic extraction of package name from AXML string pool
    const pkgCandidates = strings.filter(
      (s) =>
        /^[a-z][a-z0-9_]*(\.[a-z0-9_]+){2,}$/i.test(s) &&
        !s.startsWith('android.') &&
        !s.startsWith('http') &&
        !s.includes('schemas.android')
    );
    if (pkgCandidates.length > 0) {
      packageName = pkgCandidates[0];
    }
  }

  const suspiciousPermissions = extractedPermissions.filter((p) =>
    HIGH_RISK_PERMISSIONS.has(p)
  );
  const dangerousCombinations = evaluatePermissionCombinations(extractedPermissions);

  let verdict: ThreatVerdict = 'SAFE';
  let confidence = 85;

  const sigMatch = [...BASELINE_SIGNATURES, ...customSignatures].find(
    (s) => s.sha256.toLowerCase() === sha256.toLowerCase()
  );
  if (sigMatch) {
    verdict = 'MALICIOUS';
    confidence = 99;
    explanations.push(`APK SHA-256 matches known threat signature '${sigMatch.familyName}'.`);
  }

  if (!manifestEntry) {
    verdict = 'SUSPICIOUS';
    confidence = Math.max(confidence, 90);
    explanations.push('Missing AndroidManifest.xml inside APK container.');
  }

  if (signingCertEntries.length === 0) {
    if (verdict === 'SAFE') verdict = 'SUSPICIOUS';
    confidence = Math.max(confidence, 86);
    explanations.push('No v1 META-INF RSA/DSA/EC certificate block found (may be v2/v3 APK Signature Scheme only or unsigned).');
  }

  if (dangerousCombinations.length > 0) {
    if (verdict === 'SAFE') verdict = 'SUSPICIOUS';
    confidence = Math.max(confidence, 84);
    explanations.push(...dangerousCombinations);
  }

  if (explanations.length === 0) {
    explanations.push(
      'APK structure valid, signing entry present, and no high-risk permission combinations or known malicious SHA-256 hashes detected.'
    );
  }

  return {
    id: crypto.randomUUID(),
    fileName: file.name,
    fileSizeBytes: buffer.byteLength,
    sha256,
    packageName,
    hasAndroidManifest: Boolean(manifestEntry),
    dexFiles,
    nativeLibraries,
    signingCertEntries,
    extractedPermissions,
    suspiciousPermissions,
    dangerousCombinations,
    verdict,
    confidencePercent: confidence,
    explanations,
    scannedAtIso: new Date().toISOString(),
  };
}

const KNOWN_PHISHING_TEST_DOMAINS = new Set([
  'testsafebrowsing.appspot.com',
  'malware.testing.google.test',
]);

const SUSPICIOUS_TLDS = new Set([
  'zip',
  'mov',
  'xyz',
  'top',
  'tk',
  'ml',
  'ga',
  'cf',
  'gq',
  'work',
  'click',
]);

const PROTECTED_BRANDS = [
  'sbi',
  'onlinesbi',
  'hdfcbank',
  'icicibank',
  'axisbank',
  'paytm',
  'phonepe',
  'google',
  'uidai',
  'incometax',
  'whatsapp',
  'amazon',
  'paypal',
];

export function analyzeUrlLocally(rawInput: string): UrlAnalysisResult {
  const trimmed = rawInput.trim();
  const candidate =
    trimmed.startsWith('http://') || trimmed.startsWith('https://')
      ? trimmed
      : `https://${trimmed}`;

  let parsed: URL | null = null;
  try {
    parsed = new URL(candidate);
  } catch {
    parsed = null;
  }

  if (!parsed || !parsed.hostname) {
    return {
      id: crypto.randomUUID(),
      normalizedUrl: trimmed,
      host: 'Invalid host',
      verdict: 'CAUTION',
      reasons: ['Could not parse a valid domain hostname from input.'],
      recommendations: ['Check the link spelling before opening it.'],
      checkedAtIso: new Date().toISOString(),
    };
  }

  const host = parsed.hostname.toLowerCase();
  const reasons: string[] = [];
  let riskPoints = 0;

  if (KNOWN_PHISHING_TEST_DOMAINS.has(host)) {
    riskPoints += 100;
    reasons.push(`Host '${host}' matches local verification phishing/test blocklist.`);
  }

  if (parsed.protocol === 'http:') {
    riskPoints += 25;
    reasons.push('Uses unencrypted HTTP instead of HTTPS.');
  }

  if (parsed.username || parsed.password) {
    riskPoints += 60;
    reasons.push("Contains embedded '@' credential userInfo often used to disguise destination domains.");
  }

  if (/^\d{1,3}(\.\d{1,3}){3}$/.test(host)) {
    riskPoints += 50;
    reasons.push('Points directly to a raw IPv4 address instead of a domain name.');
  }

  if (host.includes('xn--')) {
    riskPoints += 45;
    reasons.push('Contains Punycode (xn--) internationalized label; verify against lookalike homograph spoofing.');
  }

  const tld = host.split('.').pop() ?? '';
  if (SUSPICIOUS_TLDS.has(tld)) {
    riskPoints += 25;
    reasons.push(`Uses high-abuse top-level domain '.${tld}'.`);
  }

  if (host.split('.').length >= 5) {
    riskPoints += 25;
    reasons.push(`Excessive subdomain nesting (${host.split('.').length} labels).`);
  }

  const hitBrand = PROTECTED_BRANDS.find(
    (b) =>
      host.includes(b) &&
      !host.endsWith(`${b}.com`) &&
      !host.endsWith(`${b}.co.in`) &&
      !host.endsWith(`${b}.gov.in`) &&
      !host.endsWith(`${b}.in`)
  );
  if (hitBrand) {
    riskPoints += 45;
    reasons.push(`References protected brand '${hitBrand}' on an unofficial domain pattern.`);
  }

  const verdict: UrlAnalysisResult['verdict'] =
    riskPoints >= 60 ? 'PHISHING_RISK' : riskPoints >= 25 ? 'CAUTION' : 'SAFE';

  const recommendations =
    verdict === 'PHISHING_RISK'
      ? [
          'Do not enter banking credentials, OTPs, or UPI PINs on this URL.',
          'Open the official application or type the verified domain manually.',
        ]
      : verdict === 'CAUTION'
      ? ['Verify the domain owner and TLS certificate before signing in.']
      : ['No local phishing indicators triggered. Always verify HTTPS padlock for logins.'];

  if (reasons.length === 0) {
    reasons.push(`No local phishing heuristics triggered for '${host}'.`);
  }

  return {
    id: crypto.randomUUID(),
    normalizedUrl: parsed.href,
    host,
    verdict,
    reasons,
    recommendations,
    checkedAtIso: new Date().toISOString(),
  };
}

export function exportReportToPdf(report: ScanReportRecord, _lang: Language) {
  const doc = new jsPDF({ unit: 'pt', format: 'a4' });

  doc.setFillColor(7, 13, 26);
  doc.rect(0, 0, 595, 96, 'F');

  doc.setTextColor(255, 255, 255);
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(18);
  doc.text('RAKSHAK – THE PROTECTOR', 44, 44);

  doc.setTextColor(147, 197, 253);
  doc.setFont('helvetica', 'normal');
  doc.setFontSize(10);
  doc.text('Security Inspection Report · Developed by MahaDigiweb (9011133698)', 44, 68);

  doc.setTextColor(15, 23, 42);
  let y = 136;
  const rows: [string, string][] = [
    ['Report ID', report.id],
    ['Scan Type', report.scanType],
    ['Completed At', new Date(report.completedAtIso).toLocaleString()],
    ['Files Inspected', String(report.filesInspected)],
    ['Apps / Packages Analyzed', String(report.appsAnalyzed)],
    ['Threats / Risks Detected', String(report.threatsDetected)],
    ['Highest Severity', report.highestSeverity],
  ];

  doc.setFontSize(11);
  for (const [label, value] of rows) {
    doc.setFont('helvetica', 'bold');
    doc.text(`${label}:`, 44, y);
    doc.setFont('helvetica', 'normal');
    doc.text(value, 210, y);
    y += 24;
  }

  y += 14;
  doc.setFont('helvetica', 'bold');
  doc.text('Summary', 44, y);
  y += 18;
  doc.setFont('helvetica', 'normal');
  const summaryLines = doc.splitTextToSize(report.summary, 500);
  doc.text(summaryLines, 44, y);
  y += summaryLines.length * 16 + 16;

  doc.setFont('helvetica', 'bold');
  doc.text('Recommended Actions', 44, y);
  y += 18;
  doc.setFont('helvetica', 'normal');
  const actionLines = doc.splitTextToSize(report.recommendedActions, 500);
  doc.text(actionLines, 44, y);
  y += actionLines.length * 16 + 28;

  doc.setFontSize(9);
  doc.setTextColor(100, 116, 139);
  const disclosure = doc.splitTextToSize(
    'Disclosure: Android and browser sandboxing isolate third-party app internals. Rakshak does not fabricate scan results, silently remove apps, or claim 100% malware detection.',
    500
  );
  doc.text(disclosure, 44, y);

  doc.save(`rakshak-report-${report.id.slice(0, 8)}.pdf`);
}
