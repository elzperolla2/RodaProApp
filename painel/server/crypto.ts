import crypto from 'node:crypto';
import {
  type AdminRole,
  CROCKFORD_ALPHABET,
  normalizeAndValidateLicense,
} from '../shared/rodapro.ts';

// Chaves efêmeras em memória caso variáveis de ambiente não estejam definidas.
// Nunca há segredos hardcoded no código-fonte.
const RUNTIME_SESSION_SECRET = crypto.randomBytes(32);
const RUNTIME_SEAL_SECRET = crypto.randomBytes(32);
let runtimeEd25519Pair: { publicKeyPem: string; privateKeyPem: string } | null = null;

function getSessionSecret(): Buffer {
  const envVal = process.env.SESSION_SECRET?.trim();
  if (envVal && envVal.length >= 16) {
    return crypto.createHash('sha256').update(envVal).digest();
  }
  return RUNTIME_SESSION_SECRET;
}

function getSealKey(): Buffer {
  const envVal = process.env.LICENSE_SEAL_KEY?.trim();
  if (envVal && envVal.length >= 16) {
    return crypto.createHash('sha256').update(envVal).digest();
  }
  return RUNTIME_SEAL_SECRET;
}

export function getEd25519Keys(): { publicKeyPem: string; privateKeyPem: string } {
  const envPriv = process.env.ED25519_PRIVATE_KEY_PEM?.trim();
  if (envPriv) {
    const privObj = crypto.createPrivateKey(envPriv.replace(/\\n/g, '\n'));
    const pubPem = crypto.createPublicKey(privObj).export({ type: 'spki', format: 'pem' }).toString();
    return { publicKeyPem: pubPem, privateKeyPem: envPriv.replace(/\\n/g, '\n') };
  }
  if (!runtimeEd25519Pair) {
    const { publicKey, privateKey } = crypto.generateKeyPairSync('ed25519', {
      publicKeyEncoding: { type: 'spki', format: 'pem' },
      privateKeyEncoding: { type: 'pkcs8', format: 'pem' },
    });
    runtimeEd25519Pair = { publicKeyPem: publicKey, privateKeyPem: privateKey };
  }
  return runtimeEd25519Pair;
}

// Senhas com scrypt + salt aleatório de 16 bytes
export function hashPassword(password: string): string {
  const salt = crypto.randomBytes(16).toString('hex');
  const derived = crypto.scryptSync(password, salt, 64).toString('hex');
  return `scrypt:${salt}:${derived}`;
}

export function verifyPassword(password: string, storedHash: string): boolean {
  if (!storedHash || !storedHash.startsWith('scrypt:')) return false;
  const parts = storedHash.split(':');
  if (parts.length !== 3) return false;
  const [, salt, hex] = parts;
  const expected = Buffer.from(hex, 'hex');
  const actual = crypto.scryptSync(password, salt, 64);
  if (expected.length !== actual.length) return false;
  return crypto.timingSafeEqual(expected, actual);
}

export function sha256Hex(value: string): string {
  return crypto.createHash('sha256').update(value).digest('hex');
}

// Cifragem simétrica AES-256-GCM para key_sealed (opcional)
export function sealLicenseKey(formattedKey: string): string {
  const iv = crypto.randomBytes(12);
  const cipher = crypto.createCipheriv('aes-256-gcm', getSealKey(), iv);
  const encrypted = Buffer.concat([cipher.update(formattedKey, 'utf8'), cipher.final()]);
  const tag = cipher.getAuthTag();
  return `${iv.toString('hex')}.${tag.toString('hex')}.${encrypted.toString('hex')}`;
}

export function unsealLicenseKey(sealed: string): string | null {
  try {
    const [ivHex, tagHex, dataHex] = sealed.split('.');
    if (!ivHex || !tagHex || !dataHex) return null;
    const decipher = crypto.createDecipheriv(
      'aes-256-gcm',
      getSealKey(),
      Buffer.from(ivHex, 'hex')
    );
    decipher.setAuthTag(Buffer.from(tagHex, 'hex'));
    const decrypted = Buffer.concat([
      decipher.update(Buffer.from(dataHex, 'hex')),
      decipher.final(),
    ]);
    return decrypted.toString('utf8');
  } catch {
    return null;
  }
}

// Gerador de chave RA-XXXXX-XXXXX-XXXXX-XXXXX-XXXXX (115 bits + checksum mod 1024)
export function generateLicenseKey(): {
  rawKey: string;
  normalized: string;
  keyPrefix: string;
  keyHash: string;
  keySealed: string;
} {
  const chars: string[] = [];
  let sum = 0;
  let weight = 1;

  for (let i = 0; i < 23; i++) {
    // 5 bits sem viés usando máscara sobre byte aleatório (32 divide 256 exatamente!)
    const byte = crypto.randomBytes(1)[0];
    const idx = byte & 31;
    chars.push(CROCKFORD_ALPHABET[idx]);
    sum = (sum + idx * weight) % 1024;
    weight = (weight * 3) % 1024;
  }

  const check = ((-sum % 1024) + 1024) % 1024;
  chars.push(CROCKFORD_ALPHABET[Math.floor(check / 32)]);
  chars.push(CROCKFORD_ALPHABET[check % 32]);

  const normalized = chars.join('');
  const verified = normalizeAndValidateLicense(normalized);
  if (!verified.valid || !verified.formatted || !verified.prefix) {
    throw new Error('Falha interna ao validar checksum da chave gerada.');
  }

  return {
    rawKey: verified.formatted,
    normalized,
    keyPrefix: verified.prefix,
    keyHash: sha256Hex(normalized),
    keySealed: sealLicenseKey(verified.formatted),
  };
}

// Sessão Admin (cookie ra_admin assinado com HMAC-SHA256)
export interface AdminSessionPayload {
  sub: string;
  username: string;
  role: AdminRole;
  exp: number;
}

export function signAdminSession(payload: Omit<AdminSessionPayload, 'exp'>, ttlSeconds = 8 * 3600): string {
  const full: AdminSessionPayload = {
    ...payload,
    exp: Math.floor(Date.now() / 1000) + ttlSeconds,
  };
  const body = Buffer.from(JSON.stringify(full)).toString('base64url');
  const sig = crypto.createHmac('sha256', getSessionSecret()).update(body).digest('base64url');
  return `${body}.${sig}`;
}

export function verifyAdminSession(token: string | undefined): AdminSessionPayload | null {
  if (!token) return null;
  const parts = token.split('.');
  if (parts.length !== 2) return null;
  const [body, sig] = parts;
  const expectedSig = crypto
    .createHmac('sha256', getSessionSecret())
    .update(body)
    .digest('base64url');

  const sigBuf = Buffer.from(sig);
  const expBuf = Buffer.from(expectedSig);
  if (sigBuf.length !== expBuf.length || !crypto.timingSafeEqual(sigBuf, expBuf)) {
    return null;
  }

  try {
    const parsed = JSON.parse(Buffer.from(body, 'base64url').toString('utf8')) as AdminSessionPayload;
    if (!parsed.sub || !parsed.role || parsed.exp < Math.floor(Date.now() / 1000)) {
      return null;
    }
    return parsed;
  } catch {
    return null;
  }
}

// Tokens Ed25519 rolantes para App Android (/api/v1/*)
export interface AppTokenPayload {
  sub: string;
  hwid: string;
  portalType: 'DRIVER' | 'ADMIN' | 'LICENSE';
  keyPrefix?: string;
  iat: number;
  exp: number;
}

export function signAppTokenEd25519(
  payload: Omit<AppTokenPayload, 'iat' | 'exp'>,
  ttlSeconds = 3600
): string {
  const { privateKeyPem } = getEd25519Keys();
  const header = Buffer.from(JSON.stringify({ alg: 'EdDSA', typ: 'JWT' })).toString('base64url');
  const now = Math.floor(Date.now() / 1000);
  const full: AppTokenPayload = {
    ...payload,
    iat: now,
    exp: now + ttlSeconds,
  };
  const body = Buffer.from(JSON.stringify(full)).toString('base64url');
  const signingInput = `${header}.${body}`;
  const sig = crypto.sign(null, Buffer.from(signingInput), privateKeyPem).toString('base64url');
  return `${signingInput}.${sig}`;
}

export function verifyAppTokenEd25519(token: string | undefined): AppTokenPayload | null {
  if (!token) return null;
  const parts = token.split('.');
  if (parts.length !== 3) return null;
  const [header, body, sig] = parts;
  try {
    const { publicKeyPem } = getEd25519Keys();
    const ok = crypto.verify(
      null,
      Buffer.from(`${header}.${body}`),
      publicKeyPem,
      Buffer.from(sig, 'base64url')
    );
    if (!ok) return null;
    const payload = JSON.parse(Buffer.from(body, 'base64url').toString('utf8')) as AppTokenPayload;
    if (!payload.sub || payload.exp < Math.floor(Date.now() / 1000)) {
      return null;
    }
    return payload;
  } catch {
    return null;
  }
}
