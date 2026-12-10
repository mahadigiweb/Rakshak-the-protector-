import 'dotenv/config';
import crypto from 'node:crypto';
import path from 'node:path';
import express from 'express';
import { createServer as createViteServer } from 'vite';

const PORT = Number(process.env.PORT) || 3000;
const IS_PROD = process.env.NODE_ENV === 'production';

// Load ECDSA P-256 signing keys from environment or generate an ephemeral runtime pair (never hardcoded)
function initLicenseKeys(): { privateKeyPem: string; publicKeyPem: string } {
  const envPriv = process.env.RAKSHAK_LICENSE_PRIVATE_KEY;
  const envPub = process.env.RAKSHAK_LICENSE_PUBLIC_KEY;
  if (envPriv && envPub) {
    return { privateKeyPem: envPriv, publicKeyPem: envPub };
  }
  const { privateKey, publicKey } = crypto.generateKeyPairSync('ec', {
    namedCurve: 'P-256',
    publicKeyEncoding: { type: 'spki', format: 'pem' },
    privateKeyEncoding: { type: 'pkcs8', format: 'pem' },
  });
  return { privateKeyPem: privateKey, publicKeyPem: publicKey };
}

const { privateKeyPem, publicKeyPem } = initLicenseKeys();

function toBase64Url(buf: Buffer): string {
  return buf
    .toString('base64')
    .replace(/\+/g, '-')
    .replace(/\//g, '_')
    .replace(/=+$/g, '');
}

function fromBase64Url(str: string): Buffer {
  const padded = str.replace(/-/g, '+').replace(/_/g, '/') + '==='.slice((str.length + 3) % 4);
  return Buffer.from(padded, 'base64');
}

interface LicensePayload {
  id: string;
  holder: string;
  tier: 'PREMIUM';
  plan: 'TRIAL_14D' | 'PRO_1Y';
  issuedAtMs: number;
  expMs: number;
}

function issueSignedActivationKey(holderName: string, plan: 'TRIAL_14D' | 'PRO_1Y') {
  const now = Date.now();
  const durationMs =
    plan === 'TRIAL_14D' ? 14 * 24 * 60 * 60 * 1000 : 365 * 24 * 60 * 60 * 1000;

  const payload: LicensePayload = {
    id: crypto.randomUUID().slice(0, 8).toUpperCase(),
    holder: holderName.trim().slice(0, 48) || 'Licensed User',
    tier: 'PREMIUM',
    plan,
    issuedAtMs: now,
    expMs: now + durationMs,
  };

  const payloadBytes = Buffer.from(JSON.stringify(payload), 'utf8');
  const signer = crypto.createSign('SHA256');
  signer.update(payloadBytes);
  signer.end();
  const sigBytes = signer.sign(privateKeyPem);

  return {
    activationKey: `RKSH1.${toBase64Url(payloadBytes)}.${toBase64Url(sigBytes)}`,
    payload,
  };
}

function verifySignedActivationKey(rawKey: string) {
  const trimmed = rawKey.trim();
  const parts = trimmed.split('.');
  if (parts.length !== 3 || parts[0] !== 'RKSH1') {
    return { valid: false, reason: 'Invalid activation key format. Expected RKSH1.<payload>.<signature>.' };
  }

  try {
    const payloadBytes = fromBase64Url(parts[1]);
    const sigBytes = fromBase64Url(parts[2]);

    const verifier = crypto.createVerify('SHA256');
    verifier.update(payloadBytes);
    verifier.end();
    const sigOk = verifier.verify(publicKeyPem, sigBytes);

    if (!sigOk) {
      return { valid: false, reason: 'Cryptographic signature verification failed for this server key.' };
    }

    const payload = JSON.parse(payloadBytes.toString('utf8')) as LicensePayload;
    if (!payload.expMs || payload.expMs <= Date.now()) {
      return { valid: false, reason: 'Activation key has expired.' };
    }

    return {
      valid: true,
      tier: payload.tier,
      holderName: payload.holder,
      plan: payload.plan,
      expiresAtIso: new Date(payload.expMs).toISOString(),
      licenseId: payload.id,
      reason: 'Verified ECDSA P-256 activation signature.',
    };
  } catch {
    return { valid: false, reason: 'Malformed activation key payload.' };
  }
}

async function startServer() {
  const app = express();
  app.use(express.json({ limit: '64kb' }));

  app.get('/api/license/public-key', (_req, res) => {
    res.json({ algorithm: 'ECDSA-P256-SHA256', publicKeyPem });
  });

  app.post('/api/license/issue', (req, res) => {
    const holderName = typeof req.body?.holderName === 'string' ? req.body.holderName : 'Mobile User';
    const plan = req.body?.plan === 'PRO_1Y' ? 'PRO_1Y' : 'TRIAL_14D';
    const { activationKey, payload } = issueSignedActivationKey(holderName, plan);
    res.json({
      activationKey,
      holderName: payload.holder,
      tier: payload.tier,
      plan: payload.plan,
      licenseId: payload.id,
      expiresAtIso: new Date(payload.expMs).toISOString(),
    });
  });

  app.post('/api/license/verify', (req, res) => {
    const key = typeof req.body?.activationKey === 'string' ? req.body.activationKey : '';
    const result = verifySignedActivationKey(key);
    res.status(result.valid ? 200 : 400).json(result);
  });

  if (!IS_PROD) {
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distDir = path.resolve(process.cwd(), 'dist');
    app.use(express.static(distDir));
    app.get('*', (_req, res) => {
      res.sendFile(path.join(distDir, 'index.html'));
    });
  }

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`RAKSHAK server running on http://0.0.0.0:${PORT}`);
  });
}

void startServer();
