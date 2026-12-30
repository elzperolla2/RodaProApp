import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import express, { type NextFunction, type Request, type Response } from 'express';
import {
  type AdminRole,
  LICENSE_PLANS,
  calculateProfitability,
  canAccessSection,
  canDeleteLicense,
  canEditDrivers,
  canManageAdmins,
  canManageLicenses,
  canResetDriverPassword,
  formatAppVersion,
  inferVersionNameFromChangelog,
  normalizeAndValidateLicense,
  ownsPackage,
} from '../shared/rodapro.ts';
import {
  type AdminSessionPayload,
  type AppTokenPayload,
  generateLicenseKey,
  getEd25519Keys,
  hashPassword,
  sha256Hex,
  signAdminSession,
  signAppTokenEd25519,
  verifyAdminSession,
  verifyAppTokenEd25519,
  verifyPassword,
} from './crypto.ts';
import {
  type RodaDb,
  UPLOADS_OFFERS_DIR,
  UPLOADS_RELEASES_DIR,
  deleteOfferImageFile,
  enforceOfferRetention,
  getAppConfigMap,
  getDatabasePath,
  logAuditEvent,
  saveOfferImageFile,
} from './db.ts';
import { backupNow, isBackupEnabled, loadReleaseApk, saveReleaseApk } from './backup.ts';
import {
  GeoProviderError,
  evaluateEnroute,
  routeAddresses,
  routeBetween,
  searchAddressDetailed,
} from './geo.ts';
import { extractOfferWithAi, NVIDIA_MODEL } from './nvidiaAi.ts';
import { registerV4Routes } from './v4Routes.ts';
import { isAdminAppToken, resolveRobotPolicy } from './robotPolicy.ts';
import { listCatalogForApp, syncLegacyToCatalog } from './platformCatalog.ts';
import { bumpPlatformsCatalogVersion } from './systemConfig.ts';
import { detectRideAnomaly } from './rideAnomalyDetector.ts';
import {
  approvePlatformCandidate,
  ignorePlatformCandidate,
  listIgnoredPlatforms,
  listPlatformCandidates,
  recordPlatformCandidate,
  restoreIgnoredPlatform,
  saveCandidatePrint,
} from './platformCandidates.ts';
import {
  logError,
  logInfo,
  readRecentLogs,
  requestLogger,
  retentionDays,
  safeRequestPath,
  tagRequestActor,
  type LogLevel,
} from './logger.ts';

interface AdminRequest extends Request {
  admin?: AdminSessionPayload;
}

interface AppRequest extends Request {
  appUser?: AppTokenPayload;
}

function parseCookies(header: string | undefined): Record<string, string> {
  const result: Record<string, string> = {};
  if (!header) return result;
  for (const part of header.split(';')) {
    const idx = part.indexOf('=');
    if (idx <= 0) continue;
    const key = part.slice(0, idx).trim();
    const val = part.slice(idx + 1).trim();
    try {
      result[key] = decodeURIComponent(val);
    } catch {
      result[key] = val;
    }
  }
  return result;
}

// ---------------------------------------------------------------------------
// Validação e sanitização no servidor (nunca confiar apenas no frontend).
// ---------------------------------------------------------------------------

/** Remove caracteres de controle, normaliza espaços e limita o tamanho. */
function cleanText(value: unknown, maxLen: number): string {
  return String(value ?? '')
    .replace(/[\u0000-\u001F\u007F]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
    .slice(0, maxLen);
}

function isValidEmail(value: string): boolean {
  return /^[^\s@]+@[^\s@]+\.[a-zA-Z]{2,}$/.test(value) && value.length <= 254;
}

/** Aceita (69) 99999-9999, 69999999999, +5569999999999 etc. Retorna só dígitos. */
function normalizePhone(value: unknown): string | null {
  const digits = String(value ?? '').replace(/\D/g, '');
  if (digits.length < 10 || digits.length > 13) return null;
  return digits;
}

/** Política mínima: 8 caracteres, ao menos uma letra e um número. */
function isStrongPassword(password: string): boolean {
  return (
    password.length >= 8 &&
    password.length <= 128 &&
    /[A-Za-z]/.test(password) &&
    /[0-9]/.test(password)
  );
}

function clientIp(req: Request): string {
  return req.ip || req.socket.remoteAddress || 'unknown';
}

/** Limite do backup por motorista: snapshot em bytes UTF-8. */
const MAX_SNAPSHOT_BYTES = 8 * 1024 * 1024;

/**
 * Valida e normaliza o snapshot enviado pelo app. Objeto é serializado para
 * string JSON; string precisa ser JSON de objeto válido (nunca array/nulo).
 * Aplica o limite de 8 MB em bytes UTF-8. Nunca loga o conteúdo.
 */
function parseSnapshotPayload(raw: unknown): { ok: true; json: string } | { ok: false; error: string } {
  let json: string;
  if (raw !== null && typeof raw === 'object' && !Array.isArray(raw)) {
    try {
      json = JSON.stringify(raw);
    } catch {
      return { ok: false, error: 'Snapshot não pôde ser serializado.' };
    }
  } else if (typeof raw === 'string' && raw.trim() !== '') {
    json = raw;
    try {
      const parsed = JSON.parse(json);
      if (parsed === null || typeof parsed !== 'object' || Array.isArray(parsed)) {
        return { ok: false, error: 'Snapshot precisa ser um objeto JSON.' };
      }
    } catch {
      return { ok: false, error: 'Snapshot em texto precisa ser JSON de objeto válido.' };
    }
  } else {
    return { ok: false, error: 'Snapshot obrigatório (objeto ou string JSON).' };
  }
  if (Buffer.byteLength(json, 'utf8') > MAX_SNAPSHOT_BYTES) {
    return { ok: false, error: 'Snapshot excede o limite de 8 MB.' };
  }
  return { ok: true, json };
}

/** Converte o snapshot gravado no banco de volta para objeto (GET /backup). */
function parseStoredSnapshot(json: string): unknown {
  try {
    return JSON.parse(json);
  } catch {
    return json;
  }
}

function isoToMillis(value: unknown): number {
  const parsed = Date.parse(String(value || ''));
  return Number.isFinite(parsed) ? parsed : Date.now();
}

/** Corrida do painel no formato aceito pelo snapshot do app. */
function snapshotRideFromPanelRow(
  driverId: string,
  row: Record<string, unknown>
): Record<string, unknown> {
  const state = String(row.ride_state || 'REGISTRADA').toUpperCase();
  return {
    id: Number(row.local_id || 0),
    driverId,
    journeyId: row.journey_local_id == null ? null : Number(row.journey_local_id),
    platform: String(row.platform || 'OUTRA'),
    grossAmount: Number(row.gross_amount || 0),
    platformFeeAmount: Number(row.platform_fee || 0),
    netPlatformAmount: Number(row.net_amount || 0),
    distanceKm: Number(row.distance_km || 0),
    durationMinutes: Number(row.duration_min || 0),
    pickupDistanceKm: Number(row.pickup_dist_km || 0),
    originText: String(row.origin_text || ''),
    destinationText: String(row.destination_text || ''),
    originNeighborhood: String(row.origin_neighborhood || ''),
    destinationNeighborhood: String(row.destination_neighborhood || ''),
    destinationRisk: String(row.destination_risk || 'DESCONHECIDO'),
    qualityRating: String(row.quality_rating || 'MEDIA'),
    autoAcceptedByRobot: Boolean(row.auto_accepted),
    estimatedCostBrl: Number(row.estimated_cost || 0),
    estimatedNetProfitBrl: Number(row.net_profit || 0),
    notes: String(row.notes || ''),
    captureSource: String(row.capture_source || 'AUTO_CAPTURE'),
    rideState: state === 'TOCADA' ? 'TOCADA' : 'REGISTRADA',
    syncStatus: 'SYNCED',
    timestampMillis: isoToMillis(row.captured_at)
  };
}

/**
 * Devolve ao snapshot as ofertas TOCADAS de turnos que continuam abertos.
 * Elas só devem desaparecer do app quando o motorista encerra o turno; até
 * lá fazem parte do histórico e precisam voltar numa reinstalação.
 */
function mergeOpenShiftTouchedRides(
  db: RodaDb,
  driverId: string,
  snapshot: unknown
): unknown {
  if (!snapshot || typeof snapshot !== 'object' || Array.isArray(snapshot)) return snapshot;
  const snap = snapshot as Record<string, unknown>;
  const journeys = Array.isArray(snap.journeys)
    ? (snap.journeys as Array<Record<string, unknown>>)
    : [];
  const openIds = Array.from(
    new Set(
      journeys
        .filter(
          (j) =>
            (j.status === 'ACTIVE' || j.status === 'PAUSED') &&
            j.endedAtMillis == null
        )
        .map((j) => Number(j.id))
        .filter((id) => Number.isFinite(id) && id > 0)
    )
  );
  if (openIds.length === 0) return snapshot;
  const rides = Array.isArray(snap.rides)
    ? (snap.rides as Array<Record<string, unknown>>)
    : [];
  const known = new Set(rides.map((r) => Number(r.id)));
  const placeholders = openIds.map(() => '?').join(',');
  const rows = db
    .prepare(
      `SELECT local_id, platform, gross_amount, platform_fee, net_amount,
              distance_km, duration_min, pickup_dist_km, origin_text,
              destination_text, origin_neighborhood, destination_neighborhood,
              destination_risk, quality_rating, auto_accepted, captured_at,
              journey_local_id, estimated_cost, net_profit, notes,
              capture_source, ride_state
         FROM rides
        WHERE driver_id = ?
          AND ride_state = 'TOCADA'
          AND journey_local_id IN (${placeholders})`
    )
    .all(driverId, ...openIds) as Array<Record<string, unknown>>;
  if (rows.length === 0) return snapshot;
  for (const row of rows) {
    const id = Number(row.local_id || 0);
    if (known.has(id)) continue;
    rides.push(snapshotRideFromPanelRow(driverId, row));
    known.add(id);
  }
  snap.rides = rides;
  return snap;
}

/**
 * Decodifica uma imagem base64 validando tamanho e assinatura real do arquivo
 * (magic bytes). Impede upload de HTML/SVG/executáveis disfarçados de imagem.
 */
function decodeImageBase64(
  raw: string,
  maxBytes: number
): { buffer: Buffer; mime: 'image/jpeg' | 'image/png' } | null {
  const clean = raw
    .replace(/^data:image\/(?:png|jpe?g);base64,/i, '')
    .replace(/\s/g, '');
  if (!clean || clean.length > Math.ceil((maxBytes * 4) / 3) + 16) return null;
  let buffer: Buffer;
  try {
    buffer = Buffer.from(clean, 'base64');
  } catch {
    return null;
  }
  if (!buffer.length || buffer.length > maxBytes) return null;
  if (buffer[0] === 0xff && buffer[1] === 0xd8 && buffer[2] === 0xff) {
    return { buffer, mime: 'image/jpeg' };
  }
  if (buffer[0] === 0x89 && buffer[1] === 0x50 && buffer[2] === 0x4e && buffer[3] === 0x47) {
    return { buffer, mime: 'image/png' };
  }
  return null;
}

/** APK é um ZIP: assinatura PK\x03\x04 (ou PK\x05\x06 vazio). */
function isApkBuffer(buffer: Buffer): boolean {
  return (
    buffer.length > 4 &&
    buffer[0] === 0x50 &&
    buffer[1] === 0x4b &&
    (buffer[2] === 0x03 || buffer[2] === 0x05)
  );
}

function setAdminSessionCookie(res: Response, token: string, req: Request) {
  const isHttps =
    req.secure ||
    req.headers['x-forwarded-proto'] === 'https' ||
    process.env.NODE_ENV === 'production';

  res.cookie('ra_admin', token, {
    httpOnly: true,
    secure: isHttps,
    sameSite: 'lax',
    path: '/',
    maxAge: 8 * 60 * 60 * 1000,
  });
}

function clearAdminSessionCookie(res: Response, req: Request) {
  const isHttps =
    req.secure ||
    req.headers['x-forwarded-proto'] === 'https' ||
    process.env.NODE_ENV === 'production';

  res.clearCookie('ra_admin', {
    httpOnly: true,
    secure: isHttps,
    sameSite: 'lax',
    path: '/',
  });
}

// Rate limiter simples em memória (sliding window por IP)
function createRateLimiter(maxRequests: number, windowMs: number) {
  const hits = new Map<string, { count: number; resetAt: number }>();
  return (req: Request, res: Response, next: NextFunction) => {
    const ip = req.ip || req.socket.remoteAddress || 'unknown';
    const now = Date.now();
    const entry = hits.get(ip);
    if (!entry || entry.resetAt <= now) {
      hits.set(ip, { count: 1, resetAt: now + windowMs });
      return next();
    }
    if (entry.count >= maxRequests) {
      return res.status(429).json({
        error: 'Muitas requisições. Aguarde alguns instantes e tente novamente.',
      });
    }
    entry.count++;
    return next();
  };
}

export const notFoundHandler = (_req: Request, res: Response) => {
  res.status(404).json({ error: 'NOT_FOUND', message: 'Rota não encontrada.' });
};

export function createApp(
  db: RodaDb,
  options: { notFound?: boolean; fetchImpl?: typeof fetch; now?: () => number } = {}
) {
  const app = express();
  app.disable('x-powered-by');
  app.set('trust proxy', 1);

  // Correlação + log de acesso estruturado (JSONL em data/logs). Fica antes de
  // tudo para registrar até requisições bloqueadas por HTTPS/CORS/CSRF.
  app.use(requestLogger());

  const isProduction = process.env.NODE_ENV === 'production';
  const forceHttps = isProduction || process.env.FORCE_HTTPS === 'true';
  const allowedOrigins = (process.env.CORS_ALLOWED_ORIGINS || '')
    .split(',')
    .map((value) => value.trim())
    .filter(Boolean);

  function requestIsHttps(req: Request): boolean {
    const proto = String(req.headers['x-forwarded-proto'] || req.protocol || '')
      .split(',')[0]
      .trim()
      .toLowerCase();
    return proto === 'https';
  }

  // HTTPS obrigatório em produção. Atrás do túnel/Cloudflare o proxy envia
  // x-forwarded-proto=https; requisições HTTP diretas são recusadas.
  app.use((req, res, next) => {
    if (!forceHttps || requestIsHttps(req)) return next();
    if (req.path.startsWith('/api/')) {
      return res.status(403).json({ error: 'Conexão insegura bloqueada. Use HTTPS.' });
    }
    return res.redirect(308, `https://${req.headers.host}${req.originalUrl}`);
  });

  // Cabeçalhos de segurança recomendados. O CSP é relaxado apenas em
  // desenvolvimento por causa do HMR do Vite; em produção fica restritivo.
  app.use((req, res, next) => {
    res.setHeader('X-Content-Type-Options', 'nosniff');
    res.setHeader('X-Frame-Options', 'DENY');
    res.setHeader('Referrer-Policy', 'strict-origin-when-cross-origin');
    res.setHeader(
      'Permissions-Policy',
      'geolocation=(), camera=(), microphone=(), payment=(), usb=()'
    );
    res.setHeader('Cross-Origin-Opener-Policy', 'same-origin');
    res.setHeader('Cross-Origin-Resource-Policy', 'same-origin');
    res.setHeader('X-Permitted-Cross-Domain-Policies', 'none');
    if (requestIsHttps(req)) {
      res.setHeader('Strict-Transport-Security', 'max-age=31536000; includeSubDomains');
    }
    const csp = [
      "default-src 'self'",
      "base-uri 'self'",
      "frame-ancestors 'none'",
      "object-src 'none'",
      `script-src 'self'${isProduction ? '' : " 'unsafe-inline' 'unsafe-eval'"}`,
      "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com",
      "img-src 'self' data: blob:",
      "font-src 'self' data: https://fonts.gstatic.com",
      `connect-src 'self'${isProduction ? '' : ' ws: wss:'}`,
      "form-action 'self'",
    ];
    if (isProduction) csp.push('upgrade-insecure-requests');
    res.setHeader('Content-Security-Policy', csp.join('; '));
    return next();
  });

  // CORS restrito: mesma origem ou lista explícita em CORS_ALLOWED_ORIGINS.
  // Requisições nativas do app Android (sem Origin) continuam permitidas.
  app.use('/api', (req, res, next) => {
    const origin = req.headers.origin;
    if (!origin) return next();

    const host = String(req.headers['x-forwarded-host'] || req.headers.host || '');
    let sameHost = false;
    try {
      sameHost = new URL(origin).host === host;
    } catch {
      sameHost = false;
    }
    if (!sameHost && !allowedOrigins.includes(origin)) {
      return res.status(403).json({ error: 'Origem não autorizada.' });
    }

    res.setHeader('Access-Control-Allow-Origin', origin);
    res.setHeader('Vary', 'Origin');
    res.setHeader('Access-Control-Allow-Credentials', 'true');
    if (req.method === 'OPTIONS') {
      res.setHeader('Access-Control-Allow-Methods', 'GET,POST,PUT,PATCH,DELETE,OPTIONS');
      res.setHeader('Access-Control-Allow-Headers', 'Content-Type,Authorization,X-Requested-With');
      res.setHeader('Access-Control-Max-Age', '600');
      return res.status(204).end();
    }
    return next();
  });

  app.use(express.json({ limit: '45mb' }));

  const loginLimiter = createRateLimiter(20, 5 * 60_000);

  /**
   * Inteiro de query string com limites. `Number('abc')` vira NaN e, sem esta
   * proteção, o NaN chegava ao SQLite (LIMIT/OFFSET) e derrubava a rota com 500.
   */
  function queryInt(value: unknown, fallback: number, min: number, max: number): number {
    const raw = Number(value);
    if (!Number.isFinite(raw)) return fallback;
    return Math.min(max, Math.max(min, Math.floor(raw)));
  }

  /** Mesma proteção para corpo JSON (evita NaN chegando ao SQLite). */
  function bodyInt(value: unknown, fallback: number, min: number, max: number): number {
    return queryInt(value, fallback, min, max);
  }

  /**
   * Encaminha rejeições de handlers async para o error handler do Express 4.
   * Sem isso, uma exceção em rota async deixa a requisição pendurada.
   */
  function asyncHandler<Req extends Request = Request>(
    fn: (req: Req, res: Response, next: NextFunction) => Promise<unknown>
  ) {
    return (req: Request, res: Response, next: NextFunction) => {
      fn(req as Req, res, next).catch(next);
    };
  }

  /** Snapshot para operações críticas: se outro backup está rodando, tenta de novo uma vez. */
  async function persistSnapshotForCriticalOp(db: RodaDb) {
    const first = await backupNow(db, getDatabasePath());
    if (first.ok || first.reason !== 'running') return first;
    await new Promise((resolve) => setTimeout(resolve, 1_500));
    return backupNow(db, getDatabasePath());
  }
  const v1Limiter = createRateLimiter(240, 60_000);
  const authLimiter = createRateLimiter(20, 5 * 60_000);

  // Cota propria da IA: a chave NVIDIA e gratuita e compartilhada; limita por
  // motorista para uma falha/abuso do app nao derrubar o servico para todos.
  const aiUsage = new Map<string, { count: number; windowStart: number }>();
  function canUseAi(driverId: string): boolean {
    const now = Date.now();
    const entry = aiUsage.get(driverId);
    if (!entry || now - entry.windowStart >= 60 * 60_000) {
      aiUsage.set(driverId, { count: 1, windowStart: now });
      return true;
    }
    if (entry.count >= 40) return false;
    entry.count += 1;
    return true;
  }

  // -------------------------------------------------------------------------
  // Força bruta: além do limite por IP, bloqueia a conta após 5 falhas em
  // 15 minutos. O bloqueio é por IP+identificador para não permitir DoS de
  // uma conta específica a partir de qualquer lugar.
  // -------------------------------------------------------------------------
  const AUTH_WINDOW_MS = 15 * 60_000;
  const AUTH_MAX_FAILURES = 5;
  const AUTH_BLOCK_MS = 15 * 60_000;
  const authFailures = new Map<
    string,
    { count: number; firstAt: number; blockedUntil: number }
  >();

  function authFailureKey(identifier: string, req: Request): string {
    const ip = req.ip || req.socket.remoteAddress || 'unknown';
    return `${ip}|${identifier.trim().toLowerCase()}`;
  }

  function authLockRemainingMs(key: string): number {
    const entry = authFailures.get(key);
    if (!entry) return 0;
    const now = Date.now();
    if (entry.blockedUntil > now) return entry.blockedUntil - now;
    if (now - entry.firstAt > AUTH_WINDOW_MS) {
      authFailures.delete(key);
      return 0;
    }
    return 0;
  }

  function recordAuthFailure(key: string): number {
    const now = Date.now();
    const entry = authFailures.get(key);
    if (!entry || now - entry.firstAt > AUTH_WINDOW_MS) {
      authFailures.set(key, { count: 1, firstAt: now, blockedUntil: 0 });
      return AUTH_MAX_FAILURES - 1;
    }
    entry.count += 1;
    if (entry.count >= AUTH_MAX_FAILURES) {
      entry.blockedUntil = now + AUTH_BLOCK_MS;
    }
    return Math.max(0, AUTH_MAX_FAILURES - entry.count);
  }

  function clearAuthFailures(key: string): void {
    authFailures.delete(key);
  }

  // Verificação CSRF para rotas autenticadas por cookie em mutações.
  function verifyCsrf(req: Request, res: Response, next: NextFunction) {
    if (req.method === 'GET' || req.method === 'HEAD' || req.method === 'OPTIONS') {
      return next();
    }

    // Navegadores modernos informam se a requisição partiu de outro site.
    const secFetchSite = String(req.headers['sec-fetch-site'] || '').toLowerCase();
    if (secFetchSite === 'cross-site') {
      return res.status(403).json({ error: 'Falha na verificação CSRF da requisição.' });
    }

    const host = String(req.headers['x-forwarded-host'] || req.headers.host || '');
    const candidates = [req.headers.origin, req.headers.referer].filter(
      (value): value is string => typeof value === 'string' && value.length > 0
    );
    if (candidates.length > 0) {
      for (const value of candidates) {
        try {
          const parsed = new URL(value);
          if (parsed.host === host || allowedOrigins.includes(parsed.origin)) return next();
        } catch {
          // URL inválida: cai no bloqueio abaixo.
        }
      }
      return res.status(403).json({ error: 'Falha na verificação CSRF da requisição.' });
    }

    // Clientes nativos/curl não enviam Origin. Exigimos o header explícito que
    // o frontend adiciona; um formulário cross-site não consegue defini-lo sem
    // passar pelo preflight CORS (que só libera origens autorizadas).
    if (req.headers['x-requested-with'] === 'XMLHttpRequest') return next();
    return res.status(403).json({ error: 'Falha na verificação CSRF da requisição.' });
  }

  function requireAdmin(req: AdminRequest, res: Response, next: NextFunction) {
    const cookies = parseCookies(req.headers.cookie);
    const session = verifyAdminSession(cookies.ra_admin);
    if (!session) {
      return res.status(401).json({ error: 'Sessão administrativa expirada ou ausente.' });
    }
    if (session.sub === 'env-super') {
      if (!(process.env.ADMIN_PASSCODE || '').trim()) {
        return res.status(401).json({ error: 'Sessão administrativa de ambiente não está mais ativa.' });
      }
      req.admin = session;
      tagRequestActor(res, { id: session.sub, name: session.username, role: session.role });
      return next();
    }
    // Revalida a identidade e o papel no banco a cada requisição: desativar ou
    // rebaixar um admin invalida imediatamente cookies já emitidos.
    const current = db
      .prepare('SELECT id, username, role, active FROM admins WHERE id = ?')
      .get(session.sub) as { id: string; username: string; role: AdminRole; active: number } | undefined;
    if (!current || !current.active) {
      return res.status(401).json({ error: 'Sessão administrativa revogada.' });
    }
    const fresh: AdminSessionPayload = {
      ...session,
      username: current.username,
      role: current.role,
    };
    req.admin = fresh;
    tagRequestActor(res, { id: fresh.sub, name: fresh.username, role: fresh.role });
    return next();
  }

  function requireAdminPermission(check: (role: AdminRole) => boolean) {
    return (req: AdminRequest, res: Response, next: NextFunction) => {
      if (!req.admin || !check(req.admin.role)) {
        return res.status(403).json({
          error: 'Permissão insuficiente para esta operação.',
        });
      }
      return next();
    };
  }

  function requireAppToken(req: AppRequest, res: Response, next: NextFunction) {
    const authHeader = req.headers.authorization;
    if (!authHeader || !authHeader.startsWith('Bearer ')) {
      return res.status(401).json({ error: 'Token de acesso ausente.' });
    }
    const token = authHeader.slice(7).trim();
    const payload = verifyAppTokenEd25519(token);
    if (!payload) {
      return res.status(401).json({ error: 'Token Ed25519 inválido ou expirado.' });
    }
    req.appUser = payload;
    tagRequestActor(res, {
      id: payload.sub,
      name: `app:${payload.sub.slice(0, 8)}`,
      role: `app_${payload.portalType.toLowerCase()}`,
    });
    return next();
  }

  function hasDiagnosticConsent(hwid: string | undefined | null): boolean {
    if (!hwid) return false;
    const flags = db
      .prepare('SELECT diagnostic_on FROM device_flags WHERE hwid_hash = ?')
      .get(hwid) as { diagnostic_on: number } | undefined;
    return flags?.diagnostic_on === 1;
  }

  // Prints/texto de tela só entram com opt-in explícito do ADM para o aparelho.
  // Antes, só /api/v1/offer checava diagnostic_on; capturas, candidatos e logs
  // de árvore aceitavam conteúdo sensível sem o consentimento.
function requireDiagnosticConsent(req: AppRequest, res: Response, next: NextFunction) {
    if (!hasDiagnosticConsent(req.appUser?.hwid)) {
      return res.status(403).json({
        error: 'DIAGNOSTIC_DISABLED',
        message: 'Captura e diagnóstico não autorizados para este dispositivo.',
      });
    }
  return next();
}

function isDriverPrintsEnabled(db: RodaDb, driverId: string | null | undefined): boolean {
  if (!driverId) return false;
  const row = db.prepare('SELECT prints_enabled FROM drivers WHERE id = ?').get(driverId) as
    | { prints_enabled: number }
    | undefined;
  return Number(row?.prints_enabled) === 1;
}

/** Token de motorista usa o próprio id; tokens legados de licença resolvem o motorista vinculado. */
function printsDriverIdForAppUser(db: RodaDb, appUser: AppTokenPayload | undefined): string | null {
  if (!appUser) return null;
  if (appUser.portalType === 'LICENSE') {
    const licenseDriver = db.prepare('SELECT driver_id FROM licenses WHERE id = ?').get(appUser.sub) as { driver_id: string | null } | undefined;
    return licenseDriver?.driver_id ?? null;
  }
  if (appUser.portalType !== 'DRIVER') return null;
  const direct = db.prepare('SELECT id FROM drivers WHERE id = ?').get(appUser.sub) as { id: string } | undefined;
  if (direct) return direct.id;
  const linked = db.prepare('SELECT driver_id FROM licenses WHERE id = ?').get(appUser.sub) as { driver_id: string | null } | undefined;
  return linked?.driver_id ?? null;
}

/** Novo gate por motorista (default false). Independe do diagnostic_on do aparelho. */
function requirePrintsEnabled(req: AppRequest, res: Response, next: NextFunction) {
  if (!isDriverPrintsEnabled(db, printsDriverIdForAppUser(db, req.appUser))) {
    return res.status(403).json({
      error: 'PRINTS_DISABLED',
      message: 'Captura de prints das corridas não está habilitada para este motorista.',
    });
  }
  return next();
}

  // -------------------------------------------------------------------------
  // KILL-SWITCH: resolve se o app pode operar, consultando o banco a cada
  // requisição. Assim, revogar licença, suspender motorista ou remover aparelho
  // no painel bloqueia o app imediatamente (via heartbeat e nas rotas de dados).
  // -------------------------------------------------------------------------
  type AppAccess =
    | { blocked: false }
    | { blocked: true; code: string; message: string };

  function resolveAppAccess(payload: AppTokenPayload): AppAccess {
    const nowSec = Math.floor(Date.now() / 1000);

    if (payload.portalType === 'LICENSE') {
      const lic = db
        .prepare(
          `SELECT id, status, revoked, revoked_reason, expiry_ts, bound_devices
           FROM licenses WHERE id = ?`
        )
        .get(payload.sub) as
        | {
            id: string;
            status: string;
            revoked: number;
            revoked_reason: string | null;
            expiry_ts: number | null;
            bound_devices: string | null;
          }
        | undefined;

      if (!lic) {
        return { blocked: true, code: 'LICENSE_NOT_FOUND', message: 'Licença não encontrada.' };
      }
      if (lic.revoked || lic.status === 'revoked') {
        return {
          blocked: true,
          code: 'LICENSE_REVOKED',
          message: lic.revoked_reason || 'Licença revogada pelo administrador.',
        };
      }
      if (lic.expiry_ts && lic.expiry_ts < nowSec) {
        return { blocked: true, code: 'LICENSE_EXPIRED', message: 'Licença expirada.' };
      }
      let bound: string[] = [];
      try {
        bound = JSON.parse(lic.bound_devices || '[]') as string[];
      } catch {
        bound = [];
      }
      if (payload.hwid && !bound.includes(payload.hwid)) {
        return {
          blocked: true,
          code: 'DEVICE_NOT_BOUND',
          message: 'Este aparelho não está mais autorizado nesta licença.',
        };
      }
      const dev = db
        .prepare('SELECT id FROM devices WHERE hwid_hash = ?')
        .get(payload.hwid) as { id: string } | undefined;
      if (!dev) {
        return {
          blocked: true,
          code: 'DEVICE_REVOKED',
          message: 'Aparelho removido pelo administrador.',
        };
      }
      return { blocked: false };
    }

    if (payload.portalType === 'DRIVER') {
      const driver = db
        .prepare('SELECT id, active, subscription_status, role FROM drivers WHERE id = ?')
        .get(payload.sub) as
        | { id: string; active: number; subscription_status: string; role: string }
        | undefined;
      if (!driver) {
        return { blocked: true, code: 'DRIVER_NOT_FOUND', message: 'Conta não encontrada.' };
      }

      // Master do painel (linha-espelho role='MASTER'): entra em qualquer
      // aparelho, sem licença/vínculo; o kill-switch é o admin 'super' seguir
      // ativo (ou o passcode de ambiente). Ver login master em /auth/login.
      if (driver.role === 'MASTER') {
        const admOk =
          payload.sub === 'env-super'
            ? Boolean((process.env.ADMIN_PASSCODE || '').trim())
            : Boolean(
                db
                  .prepare("SELECT id FROM admins WHERE id = ? AND role IN ('super','admin') AND active = 1")
                  .get(payload.sub)
              );
        if (!admOk) {
          return { blocked: true, code: 'ACCOUNT_DISABLED', message: 'Conta master desativada.' };
        }
        return { blocked: false };
      }

      // Se o login foi feito com chave de licença (usuário + senha + key),
      // revogar/expirar a licença no painel precisa bloquear este motorista.
      if (payload.keyPrefix) {
        const lic = db
          .prepare(
            `SELECT id, status, revoked, revoked_reason, expiry_ts
             FROM licenses WHERE key_prefix = ?
             ORDER BY created_at DESC LIMIT 1`
          )
          .get(payload.keyPrefix) as
          | {
              id: string;
              status: string;
              revoked: number;
              revoked_reason: string | null;
              expiry_ts: number | null;
            }
          | undefined;
        if (!lic) {
          return {
            blocked: true,
            code: 'LICENSE_NOT_FOUND',
            message: 'Licença não encontrada.',
          };
        }
        if (lic.revoked || lic.status === 'revoked') {
          return {
            blocked: true,
            code: 'LICENSE_REVOKED',
            message: lic.revoked_reason || 'Licença revogada pelo administrador.',
          };
        }
        if (lic.expiry_ts && lic.expiry_ts < nowSec) {
          return { blocked: true, code: 'LICENSE_EXPIRED', message: 'Licença expirada.' };
        }
      }
      if (!driver.active) {
        return {
          blocked: true,
          code: 'ACCOUNT_DISABLED',
          message: 'Conta desativada pelo administrador.',
        };
      }
      const status = String(driver.subscription_status || '').toLowerCase();
      if (['suspenso', 'bloqueado', 'cancelado', 'inativo'].includes(status)) {
        return {
          blocked: true,
          code: 'SUBSCRIPTION_SUSPENDED',
          message: 'Assinatura suspensa. Contate o suporte RodaNorte.',
        };
      }
      const dev = db
        .prepare('SELECT id, driver_id FROM devices WHERE hwid_hash = ?')
        .get(payload.hwid) as { id: string; driver_id: string | null } | undefined;
      if (!dev) {
        return {
          blocked: true,
          code: 'DEVICE_REVOKED',
          message: 'Aparelho removido pelo administrador.',
        };
      }
      if (dev.driver_id && dev.driver_id !== payload.sub) {
        return {
          blocked: true,
          code: 'DEVICE_MISMATCH',
          message: 'Este aparelho está vinculado a outra conta.',
        };
      }
      return { blocked: false };
    }

    return { blocked: false };
  }

  // Bloqueia rotas de dados quando o acesso foi revogado. O heartbeat
  // (/api/v1/report) NÃO usa este middleware: ele continua respondendo para que
  // o app saiba que está bloqueado e se desbloqueie sozinho quando o ADM liberar.
  function denyIfBlocked(req: AppRequest, res: Response, next: NextFunction) {
    const access = resolveAppAccess(req.appUser!);
    if (access.blocked) {
      return res.status(403).json({
        error: 'BLOCKED',
        code: access.code,
        message: access.message,
      });
    }
    return next();
  }

  function refreshExpiredLicenses() {
    const nowSec = Math.floor(Date.now() / 1000);
    db.prepare(
      `UPDATE licenses
       SET status = 'expired', updated_at = ?
       WHERE status = 'active' AND revoked = 0 AND expiry_ts IS NOT NULL AND expiry_ts < ?`
    ).run(new Date().toISOString(), nowSec);
  }

  // -------------------------------------------------------------------------
  // RESGATE DE CHAVE (chave gerada no painel -> conta no app)
  //
  // A chave RA-... é o segredo de primeiro acesso. O app valida a chave, o
  // motorista define usuário + senha e o vínculo fica gravado em
  // licenses.driver_id e devices (hwid + license_key_prefix). Assim o painel
  // mostra o ID do celular vinculado à chave e o kill-switch acompanha tudo.
  // -------------------------------------------------------------------------
  type LicenseDbRow = {
    id: string;
    key_prefix: string;
    plan: string;
    duration_days: number | null;
    seats: number;
    status: string;
    bound_devices: string | null;
    expiry_ts: number | null;
    revoked: number;
    revoked_reason: string | null;
    driver_id: string | null;
    client_name: string | null;
    robot_enabled: number | null;
  };

  type LicenseDriverRow = {
    id: string;
    full_name: string;
    username: string;
    email: string;
    subscription_plan: string;
    subscription_status: string;
    active: number;
  };

  function parseBoundDevices(raw: string | null | undefined): string[] {
    try {
      const parsed = JSON.parse(raw || '[]');
      return Array.isArray(parsed)
        ? parsed.filter((value): value is string => typeof value === 'string')
        : [];
    } catch {
      return [];
    }
  }

  function findLicenseDriver(lic: LicenseDbRow): LicenseDriverRow | null {
    if (lic.driver_id) {
      const byId = db
        .prepare(
          `SELECT id, full_name, username, email, subscription_plan, subscription_status, active
           FROM drivers WHERE id = ?`
        )
        .get(lic.driver_id) as LicenseDriverRow | undefined;
      if (byId) return byId;
    }
    // Compatibilidade com vínculos antigos (feitos só via devices).
    const byDevice = db
      .prepare(
        `SELECT d.id, d.full_name, d.username, d.email, d.subscription_plan,
                d.subscription_status, d.active
         FROM devices dev
         JOIN drivers d ON d.id = dev.driver_id
         WHERE dev.license_key_prefix = ?
         ORDER BY dev.activated_at ASC, dev.created_at ASC
         LIMIT 1`
      )
      .get(lic.key_prefix) as LicenseDriverRow | undefined;
    return byDevice ?? null;
  }

  function loadLicenseFromKey(rawKey: string): {
    lic?: LicenseDbRow;
    error?: { status: number; error: string; message: string };
  } {
    const norm = normalizeAndValidateLicense(rawKey);
    if (!norm.valid || !norm.normalized) {
      return {
        error: {
          status: 400,
          error: 'BAD_FORMAT',
          message: 'Formato ou checksum da chave inválido (erro de digitação?).',
        },
      };
    }

    const keyHash = sha256Hex(norm.normalized);
    const lic = db
      .prepare('SELECT * FROM licenses WHERE key_hash = ?')
      .get(keyHash) as LicenseDbRow | undefined;
    if (!lic) {
      return {
        error: {
          status: 404,
          error: 'LICENSE_NOT_FOUND',
          message: 'Chave de licença não encontrada.',
        },
      };
    }
    if (lic.revoked || lic.status === 'revoked') {
      return {
        error: {
          status: 403,
          error: 'REVOKED',
          message: lic.revoked_reason || 'Licença revogada pelo administrador.',
        },
      };
    }

    const nowSec = Math.floor(Date.now() / 1000);
    if (lic.expiry_ts && lic.expiry_ts < nowSec) {
      db.prepare("UPDATE licenses SET status = 'expired' WHERE id = ?").run(lic.id);
      return {
        error: { status: 403, error: 'EXPIRED', message: 'Licença expirada.' },
      };
    }

    return { lic };
  }

  // =========================================================================
  // ADMIN AUTH & SESSÃO (/api/admin/*)
  // =========================================================================

  app.get('/api/admin/auth-status', (_req, res) => {
    const envPasscode = (process.env.ADMIN_PASSCODE || '').trim();
    const adminCount = (db.prepare('SELECT COUNT(*) as c FROM admins').get() as { c: number }).c;
    res.json({
      needsBootstrap: envPasscode.length === 0 && adminCount === 0,
      hasEnvPasscode: envPasscode.length > 0,
    });
  });

  app.post('/api/admin/bootstrap', loginLimiter, verifyCsrf, (req, res) => {
    const envPasscode = (process.env.ADMIN_PASSCODE || '').trim();
    const adminCount = (db.prepare('SELECT COUNT(*) as c FROM admins').get() as { c: number }).c;
    if (envPasscode.length > 0 || adminCount > 0) {
      return res.status(409).json({
        error: 'A configuração inicial de administrador já foi concluída.',
      });
    }

    const username = cleanText(req.body?.username || 'admin', 32).toLowerCase();
    const emailRaw = cleanText(req.body?.email, 254).toLowerCase();
    const email = emailRaw || null;
    const password = String(req.body?.password || '');

    if (!/^[a-z0-9._-]{3,32}$/.test(username)) {
      return res.status(400).json({
        error: 'Usuário deve ter 3 a 32 caracteres (letras, números, ponto, hífen ou _).',
      });
    }
    if (email && !isValidEmail(email)) {
      return res.status(400).json({ error: 'E-mail inválido.' });
    }
    if (!isStrongPassword(password)) {
      return res.status(400).json({
        error: 'A senha deve ter ao menos 8 caracteres, incluindo letras e números.',
      });
    }

    const id = crypto.randomUUID();
    const nowIso = new Date().toISOString();
    const pwHash = hashPassword(password);

    db.prepare(
      `INSERT INTO admins (id, username, email, password_hash, role, active, created_at)
       VALUES (?, ?, ?, ?, 'super', 1, ?)`
    ).run(id, username, email, pwHash, nowIso);

    logAuditEvent(db, {
      actorId: id,
      actorName: username,
      actorRole: 'super',
      action: 'admin.bootstrap',
      meta: { username },
    });

    const token = signAdminSession({ sub: id, username, role: 'super' });
    setAdminSessionCookie(res, token, req);

    return res.status(201).json({
      ok: true,
      role: 'super',
      name: username,
    });
  });

  app.post('/api/admin/login', loginLimiter, verifyCsrf, (req, res) => {
    const username = cleanText(req.body?.username, 64).toLowerCase();
    const password = String(req.body?.password || '');

    if (!password) {
      return res.status(400).json({ error: 'Senha obrigatória.' });
    }

    const lockKey = authFailureKey(username || 'admin', req);
    const lockMs = authLockRemainingMs(lockKey);
    if (lockMs > 0) {
      return res.status(429).json({
        error: `Muitas tentativas de login. Tente novamente em ${Math.ceil(lockMs / 1000)}s.`,
      });
    }

    const envPasscode = (process.env.ADMIN_PASSCODE || '').trim();
    if (envPasscode.length > 0 && (!username || username === 'admin' || username === 'super')) {
      const a = crypto.createHash('sha256').update(password).digest();
      const b = crypto.createHash('sha256').update(envPasscode).digest();
      if (crypto.timingSafeEqual(a, b)) {
        clearAuthFailures(lockKey);
        const actorName = username || 'superadmin';
        const token = signAdminSession({ sub: 'env-super', username: actorName, role: 'super' });
        setAdminSessionCookie(res, token, req);
        logAuditEvent(db, {
          actorId: 'env-super',
          actorName,
          actorRole: 'super',
          action: 'admin.login',
          meta: { mode: 'passcode' },
        });
        return res.json({ ok: true, role: 'super', name: actorName });
      }
    }

    if (!username) {
      recordAuthFailure(lockKey);
      return res.status(401).json({ error: 'Credenciais inválidas.' });
    }

    const row = db
      .prepare('SELECT id, username, email, password_hash, role, active FROM admins WHERE username = ?')
      .get(username) as
      | {
          id: string;
          username: string;
          email: string | null;
          password_hash: string;
          role: AdminRole;
          active: number;
          photo_b64?: string | null;
        }
      | undefined;

    if (!row || !row.active || !verifyPassword(password, row.password_hash)) {
      const remaining = recordAuthFailure(lockKey);
      console.warn(
        `[security] falha de login admin user=${username || '-'} ip=${clientIp(req)} restam=${remaining}`
      );
      logAuditEvent(db, {
        actorId: 'anonymous',
        actorName: username || 'desconhecido',
        actorRole: 'anonymous',
        action: 'admin.login_failed',
        flag: 'SECURITY',
        meta: {
          ip: clientIp(req),
          userAgent: String(req.headers['user-agent'] || '').slice(0, 180),
          remaining,
        },
      });
      return res.status(401).json({ error: 'Usuário ou senha inválidos.' });
    }

    clearAuthFailures(lockKey);

    const token = signAdminSession({ sub: row.id, username: row.username, role: row.role });
    setAdminSessionCookie(res, token, req);
    logAuditEvent(db, {
      actorId: row.id,
      actorName: row.username,
      actorRole: row.role,
      action: 'admin.login',
      meta: { mode: 'password' },
    });

    return res.json({
      ok: true,
      role: row.role,
      name: row.username,
    });
  });

  app.post('/api/admin/logout', verifyCsrf, (req: AdminRequest, res) => {
    const cookies = parseCookies(req.headers.cookie);
    const session = verifyAdminSession(cookies.ra_admin);
    if (session) {
      logAuditEvent(db, {
        actorId: session.sub,
        actorName: session.username,
        actorRole: session.role,
        action: 'admin.logout',
      });
    }
    clearAdminSessionCookie(res, req);
    res.json({ ok: true });
  });

  app.get('/api/admin/me', requireAdmin, (req: AdminRequest, res) => {
    const admin = req.admin!;
    const dbAdmin =
      admin.sub !== 'env-super'
        ? (db
            .prepare('SELECT id, username, email, role, active, created_at FROM admins WHERE id = ?')
            .get(admin.sub) as Record<string, unknown> | undefined)
        : undefined;

    res.json({
      id: admin.sub,
      username: admin.username,
      role: admin.role,
      email: (dbAdmin?.email as string) || null,
    });
  });

  // =========================================================================
  // DASHBOARD & OVERVIEW
  // =========================================================================

  app.get(
    '/api/admin/stats',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'dashboard')),
    (_req, res) => {
      refreshExpiredLicenses();
      const licStats = db
        .prepare(
          `SELECT
             COUNT(*) as total,
             SUM(CASE WHEN status = 'unused' THEN 1 ELSE 0 END) as unused,
             SUM(CASE WHEN status = 'active' THEN 1 ELSE 0 END) as active,
             SUM(CASE WHEN status = 'expired' THEN 1 ELSE 0 END) as expired,
             SUM(CASE WHEN status = 'revoked' THEN 1 ELSE 0 END) as revoked
           FROM licenses`
        )
        .get() as Record<string, number>;

      const sevenDaysAhead = Math.floor(Date.now() / 1000) + 7 * 86400;
      const nowSec = Math.floor(Date.now() / 1000);
      const expiringSoon = (
        db
          .prepare(
            `SELECT COUNT(*) as c FROM licenses
             WHERE status = 'active' AND expiry_ts IS NOT NULL AND expiry_ts BETWEEN ? AND ?`
          )
          .get(nowSec, sevenDaysAhead) as { c: number }
      ).c;

      const deviceCounts = db
        .prepare(
          `SELECT COUNT(*) as devices, SUM(CASE WHEN online = 1 THEN 1 ELSE 0 END) as online FROM devices`
        )
        .get() as { devices: number; online: number };

      const driverCounts = db
        .prepare(
          `SELECT COUNT(*) as drivers, SUM(CASE WHEN subscription_status = 'Ativo' AND active = 1 THEN 1 ELSE 0 END) as activeDrivers
           FROM drivers`
        )
        .get() as { drivers: number; activeDrivers: number };

      const platformCount = (
        db.prepare('SELECT COUNT(*) as c FROM platforms WHERE active = 1').get() as { c: number }
      ).c;

      const todayStart = new Date();
      todayStart.setHours(0, 0, 0, 0);
      const offersToday = (
        db
          .prepare('SELECT COUNT(*) as c FROM offers WHERE captured_at >= ?')
          .get(todayStart.toISOString()) as { c: number }
      ).c;

      res.json({
        total: licStats.total || 0,
        unused: licStats.unused || 0,
        active: licStats.active || 0,
        expired: licStats.expired || 0,
        revoked: licStats.revoked || 0,
        devices: deviceCounts.devices || 0,
        online: deviceCounts.online || 0,
        platforms: platformCount || 0,
        drivers: driverCounts.drivers || 0,
        activeDrivers: driverCounts.activeDrivers || 0,
        expiringSoon,
        offersToday,
      });
    }
  );

  app.get(
    '/api/admin/overview',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'dashboard')),
    (_req, res) => {
      refreshExpiredLicenses();

      const ridesRows = db
        .prepare(
          `SELECT substr(captured_at, 1, 10) as day,
                  COUNT(*) as rides,
                  COUNT(DISTINCT driver_id) as active_drivers,
                  COALESCE(SUM(gross_amount), 0) as gross_brl,
                  COALESCE(SUM(net_amount), 0) as net_brl
           FROM rides
           WHERE captured_at >= ? AND COALESCE(status, 'aceita') = 'aceita' AND COALESCE(is_duplicate, 0) = 0
           GROUP BY substr(captured_at, 1, 10)
           ORDER BY day ASC`
        )
        .all(new Date(Date.now() - 14 * 86400 * 1000).toISOString()) as Array<{
        day: string;
        rides: number;
        active_drivers: number;
        gross_brl: number;
        net_brl: number;
      }>;

      const licRevenue = db
        .prepare(
          `SELECT substr(created_at, 1, 10) as day,
                  COALESCE(SUM(COALESCE(discounted_price_brl, price_brl, 0)), 0) as revenue
           FROM licenses
           WHERE revoked = 0 AND created_at >= ?
           GROUP BY substr(created_at, 1, 10)
           ORDER BY day ASC`
        )
        .all(new Date(Date.now() - 14 * 86400 * 1000).toISOString()) as Array<{
        day: string;
        revenue: number;
      }>;

      const recentLogs = db
        .prepare('SELECT id, actor_name, actor_role, action, flag, meta, ts, created_at FROM panel_logs ORDER BY ts DESC LIMIT 12')
        .all();

      const totals = db
        .prepare(
          `SELECT COUNT(*) as totalRides,
                  COALESCE(SUM(gross_amount), 0) as totalGross,
                  COALESCE(SUM(distance_km), 0) as totalKm
           FROM rides
           WHERE COALESCE(status, 'aceita') = 'aceita' AND COALESCE(is_duplicate, 0) = 0`
        )
        .get() as { totalRides: number; totalGross: number; totalKm: number };

      const totalLicenseRevenue = (
        db
          .prepare(
            `SELECT COALESCE(SUM(COALESCE(discounted_price_brl, price_brl, 0)), 0) as total
             FROM licenses WHERE revoked = 0`
          )
          .get() as { total: number }
      ).total;

      res.json({
        series: ridesRows,
        licenseRevenueSeries: licRevenue,
        totals: {
          ...totals,
          totalLicenseRevenue,
        },
        recentLogs,
      });
    }
  );

  // =========================================================================
  // MOTORISTAS (/api/admin/drivers)
  // =========================================================================

  app.get(
    '/api/admin/drivers',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'drivers')),
    (req, res) => {
      const page = queryInt(req.query.page, 1, 1, 1_000_000);
      const pageSize = queryInt(req.query.pageSize, 25, 1, 100);
      const offset = (page - 1) * pageSize;

      // role='MASTER' é a linha-espelho do admin master no app — não é motorista.
      const where: string[] = ["COALESCE(d.role, 'DRIVER') != 'MASTER'"];
      const params: Array<string | number> = [];

      if (req.query.status && req.query.status !== 'all') {
        where.push('d.subscription_status = ?');
        params.push(String(req.query.status));
      }
      if (req.query.city && req.query.city !== 'all') {
        where.push('d.city = ?');
        params.push(String(req.query.city));
      }
      if (req.query.plan && req.query.plan !== 'all') {
        where.push('d.subscription_plan = ?');
        params.push(String(req.query.plan));
      }
      if (req.query.search) {
        const q = `%${String(req.query.search).trim()}%`;
        where.push('(d.full_name LIKE ? OR d.username LIKE ? OR d.email LIKE ? OR d.phone LIKE ?)');
        params.push(q, q, q, q);
      }

      const whereSql = where.join(' AND ');
      const total = (
        db.prepare(`SELECT COUNT(*) as c FROM drivers d WHERE ${whereSql}`).get(...params) as {
          c: number;
        }
      ).c;

      const items = db
        .prepare(
          `SELECT d.id, d.full_name, d.username, d.email, d.phone, d.city,
                  d.subscription_plan, d.subscription_status, d.plan_expires_at,
                  d.active, d.last_seen_at, d.created_at,
                  (SELECT COUNT(*) FROM devices dev WHERE dev.driver_id = d.id) as device_count,
                  (SELECT MAX(dev.online) FROM devices dev WHERE dev.driver_id = d.id) as any_online,
                  (SELECT COUNT(*) FROM rides r WHERE r.driver_id = d.id AND COALESCE(r.status, 'aceita') = 'aceita' AND COALESCE(r.is_duplicate,0) = 0) as ride_count,
                  (SELECT COALESCE(SUM(r.net_amount), 0) FROM rides r WHERE r.driver_id = d.id AND COALESCE(r.status, 'aceita') = 'aceita' AND COALESCE(r.is_duplicate,0) = 0) as total_net_brl
           FROM drivers d
           WHERE ${whereSql}
           ORDER BY d.created_at DESC
           LIMIT ? OFFSET ?`
        )
        .all(...params, pageSize, offset);

      const cities = db
        .prepare('SELECT DISTINCT city FROM drivers WHERE city IS NOT NULL ORDER BY city ASC')
        .all()
        .map((r) => (r as { city: string }).city);

      res.json({ items, total, page, pageSize, cities });
    }
  );

  app.get(
    '/api/admin/drivers/options',
    requireAdmin,
    requireAdminPermission(
      (r) => canAccessSection(r, 'captures') || canAccessSection(r, 'drivers')
    ),
    (_req, res) => {
      const items = db
        .prepare(
          `SELECT id, full_name, username
             FROM drivers
            WHERE COALESCE(role, 'DRIVER') != 'MASTER'
            ORDER BY full_name COLLATE NOCASE ASC`
        )
        .all();
      res.json({ items });
    }
  );

  app.get(
    '/api/admin/drivers/:id',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'drivers')),
    (req, res) => {
      const driverId = req.params.id;
      // role='MASTER' é a linha-espelho do admin master — administrado só em admins.
      const driver = db
        .prepare(
          `SELECT id, full_name, username, email, phone, city, role, subscription_plan,
                  subscription_status, plan_expires_at, active, last_seen_at, created_at
           FROM drivers WHERE id = ? AND COALESCE(role, 'DRIVER') != 'MASTER'`
        )
        .get(driverId);

      if (!driver) {
        return res.status(404).json({ error: 'Motorista não encontrado.' });
      }

      const devices = db
        .prepare(
          `SELECT dev.*, COALESCE(df.diagnostic_on, 0) as diagnostic_on,
                  COALESCE(df.robot_auto_accept, 1) as robot_auto_accept,
                  COALESCE(df.robot_hard_locked, 0) as robot_hard_locked
           FROM devices dev
           LEFT JOIN device_flags df ON df.hwid_hash = dev.hwid_hash
           WHERE dev.driver_id = ?`
        )
        .all(driverId) as Array<{ hwid_hash: string }>;

      const hwidList = devices.map((d) => d.hwid_hash);
      const allLicenses = db
        .prepare(
          `SELECT id, key_prefix, plan, duration_days, seats, status, bound_devices, bound_at, expiry_ts, revoked, revoked_reason, price_brl, discounted_price_brl, created_at
           FROM licenses ORDER BY created_at DESC`
        )
        .all() as Array<Record<string, unknown>>;

      const driverLicenses = allLicenses.filter((lic) => {
        try {
          const bound = JSON.parse(String(lic.bound_devices || '[]')) as string[];
          return bound.some((h) => hwidList.includes(h));
        } catch {
          return false;
        }
      });

      const rides = db
        .prepare(
          `SELECT * FROM rides WHERE driver_id = ? AND COALESCE(status, 'aceita') = 'aceita' ORDER BY captured_at DESC LIMIT 50`
        )
        .all(driverId);

      const kpis = db
        .prepare(
          `SELECT COUNT(*) as total_rides,
                  COALESCE(SUM(gross_amount), 0) as total_gross,
                  COALESCE(SUM(net_amount), 0) as total_net,
                  COALESCE(SUM(distance_km), 0) as total_km,
                  COALESCE(SUM(duration_min), 0) as total_min
           FROM rides WHERE driver_id = ? AND COALESCE(status, 'aceita') = 'aceita'`
        )
        .get(driverId) as {
        total_rides: number;
        total_gross: number;
        total_net: number;
        total_km: number;
        total_min: number;
      };

      const offers = db
        .prepare(
          `SELECT * FROM offers WHERE driver_id = ? ORDER BY captured_at DESC LIMIT 30`
        )
        .all(driverId);

      const journeys = db
        .prepare(`SELECT * FROM journeys WHERE driver_id = ? ORDER BY started_at DESC LIMIT 20`)
        .all(driverId);

      const fuelings = db
        .prepare(`SELECT * FROM fuelings WHERE driver_id = ? ORDER BY timestamp_millis DESC LIMIT 20`)
        .all(driverId);

      res.json({
        driver,
        devices,
        licenses: driverLicenses,
        kpis: {
          ...kpis,
          avg_rkm: kpis.total_km > 0 ? Number((kpis.total_gross / kpis.total_km).toFixed(2)) : 0,
          avg_rh:
            kpis.total_min > 0
              ? Number((kpis.total_gross / (kpis.total_min / 60)).toFixed(2))
              : 0,
        },
        rides,
        offers,
        journeys,
        fuelings,
      });
    }
  );

  /** Plataformas monitoradas por um motorista (liga/desliga por conta). */
  app.get(
    '/api/admin/drivers/:id/platforms',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'drivers')),
    (req, res) => {
      const driverId = req.params.id;
      const driver = db
        .prepare("SELECT id FROM drivers WHERE id = ? AND COALESCE(role, 'DRIVER') != 'MASTER'")
        .get(driverId);
      if (!driver) return res.status(404).json({ error: 'Motorista não encontrado.' });

      const hasLinks = db
        .prepare(
          `SELECT 1
             FROM driver_platforms dp
             JOIN platforms p ON p.id = dp.platform_id
            WHERE dp.driver_id = ? AND p.active = 1
            LIMIT 1`
        )
        .get(driverId);
      const items = db
        .prepare(
          `SELECT p.id, p.name, p.package_name, p.mode, p.active,
                  CASE WHEN ? = 0 THEN 1 ELSE COALESCE(dp.enabled, 0) END AS enabled
             FROM platforms p
             LEFT JOIN driver_platforms dp
               ON dp.platform_id = p.id AND dp.driver_id = ?
            WHERE p.active = 1
            ORDER BY p.name COLLATE NOCASE ASC`
        )
        .all(hasLinks ? 1 : 0, driverId);
      res.json({ items });
    }
  );

  app.put(
    '/api/admin/drivers/:id/platforms',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(canEditDrivers),
    (req: AdminRequest, res) => {
      const driverId = req.params.id;
      const driver = db
        .prepare("SELECT id, full_name, username FROM drivers WHERE id = ? AND COALESCE(role, 'DRIVER') != 'MASTER'")
        .get(driverId) as { id: string; full_name: string; username: string } | undefined;
      if (!driver) return res.status(404).json({ error: 'Motorista não encontrado.' });

      const requested = Array.isArray(req.body?.platformIds)
        ? new Set(req.body.platformIds.map((value: unknown) => String(value)))
        : new Set<string>();
      const platforms = db
        .prepare('SELECT id, name FROM platforms WHERE active = 1')
        .all() as Array<{ id: string; name: string }>;
      const nowIso = new Date().toISOString();

      const upsert = db.prepare(
        `INSERT INTO driver_platforms (driver_id, platform_id, enabled, updated_at)
         VALUES (?, ?, ?, ?)
         ON CONFLICT(driver_id, platform_id) DO UPDATE SET
           enabled = excluded.enabled,
           updated_at = excluded.updated_at`
      );
      db.exec('BEGIN');
      try {
        for (const platform of platforms) {
          upsert.run(driverId, platform.id, requested.has(platform.id) ? 1 : 0, nowIso);
        }
        db.exec('COMMIT');
      } catch (err) {
        db.exec('ROLLBACK');
        throw err;
      }

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'driver.platforms.update',
        meta: {
          driverId,
          username: driver.username,
          enabled: platforms.filter((p) => requested.has(p.id)).map((p) => p.id),
        },
      });

      const items = db
        .prepare(
          `SELECT p.id, p.name, p.package_name, p.mode, p.active,
                  COALESCE(dp.enabled, 0) AS enabled
             FROM platforms p
             LEFT JOIN driver_platforms dp
               ON dp.platform_id = p.id AND dp.driver_id = ?
            WHERE p.active = 1
            ORDER BY p.name COLLATE NOCASE ASC`
        )
        .all(driverId);
      return res.json({ items });
    }
  );

  app.post(
    '/api/admin/drivers',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(canEditDrivers),
    (req: AdminRequest, res) => {
      const fullName = String(req.body?.fullName || '').trim();
      const username = String(req.body?.username || '').trim().toLowerCase();
      const email = String(req.body?.email || '').trim().toLowerCase();
      const password = String(req.body?.password || '');
      const phone = normalizePhone(req.body?.phone);
      const city = String(req.body?.city || 'Ji-Paraná - RO').trim();
      const subscriptionPlan = String(req.body?.subscriptionPlan || 'Mensal').trim();

      if (!fullName || !username || !email || password.length < 6) {
        return res.status(400).json({
          error: 'Nome completo, usuário, e-mail e senha (mín. 6 caracteres) são obrigatórios.',
        });
      }
      if (!phone) {
        return res.status(400).json({
          error: 'WhatsApp com DDD é obrigatório (ex.: 69999998888).',
        });
      }

      const id = crypto.randomUUID();
      const nowIso = new Date().toISOString();
      const expiresAt = new Date(Date.now() + 30 * 86400 * 1000).toISOString();

      try {
        db.prepare(
          `INSERT INTO drivers (id, full_name, username, email, phone, city, password_hash, role, subscription_plan, subscription_status, plan_expires_at, active, created_at, created_by)
           VALUES (?, ?, ?, ?, ?, ?, ?, 'DRIVER', ?, 'Ativo', ?, 1, ?, ?)`
        ).run(
          id,
          fullName,
          username,
          email,
          phone,
          city,
          hashPassword(password),
          subscriptionPlan,
          expiresAt,
          nowIso,
          req.admin!.sub !== 'env-super' ? req.admin!.sub : null
        );
      } catch (err: unknown) {
        const msg = err instanceof Error ? err.message : '';
        if (msg.includes('UNIQUE')) {
          return res.status(409).json({ error: 'Usuário ou e-mail já cadastrado.' });
        }
        logError('driver.create_failed', {
          requestId: req.requestId,
          username,
          errorName: err instanceof Error ? err.name : 'UnknownError',
          errorMessage: msg,
        });
        return res.status(500).json({ error: 'Erro ao cadastrar motorista.' });
      }

      // O motorista novo já nasce monitorando o catálogo existente. Uma
      // plataforma cadastrada depois disso só chega a ele quando o ADM
      // habilitar em Motoristas -> Plataformas.
      db.prepare(
        `INSERT INTO driver_platforms (driver_id, platform_id, enabled, updated_at)
         SELECT ?, id, 1, ? FROM platforms WHERE active = 1`
      ).run(id, nowIso);

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'driver.create',
        meta: { driverId: id, username, city, subscriptionPlan },
      });

      const created = db
        .prepare(
          `SELECT id, full_name, username, email, phone, city, subscription_plan, subscription_status, plan_expires_at, active, created_at
           FROM drivers WHERE id = ?`
        )
        .get(id);

      res.status(201).json(created);
    }
  );

  app.patch(
    '/api/admin/drivers/:id',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(canEditDrivers),
    (req: AdminRequest, res) => {
      const id = req.params.id;
      const existing = db
        .prepare("SELECT id FROM drivers WHERE id = ? AND COALESCE(role, 'DRIVER') != 'MASTER'")
        .get(id);
      if (!existing) return res.status(404).json({ error: 'Motorista não encontrado.' });

      const fullName = req.body?.fullName ? String(req.body.fullName).trim() : undefined;
      const phone = req.body?.phone !== undefined ? String(req.body.phone || '').trim() : undefined;
      const city = req.body?.city ? String(req.body.city).trim() : undefined;
      const plan = req.body?.subscriptionPlan ? String(req.body.subscriptionPlan).trim() : undefined;
      const status = req.body?.subscriptionStatus
        ? String(req.body.subscriptionStatus).trim()
        : undefined;

      db.prepare(
        `UPDATE drivers
         SET full_name = COALESCE(?, full_name),
             phone = COALESCE(?, phone),
             city = COALESCE(?, city),
             subscription_plan = COALESCE(?, subscription_plan),
             subscription_status = COALESCE(?, subscription_status)
         WHERE id = ?`
      ).run(fullName ?? null, phone ?? null, city ?? null, plan ?? null, status ?? null, id);

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'driver.update',
        meta: { driverId: id, plan, status, city },
      });

      res.json({ ok: true });
    }
  );

  app.delete(
    '/api/admin/drivers/:id',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(canEditDrivers),
    (req: AdminRequest, res) => {
      if (!['super', 'admin'].includes(req.admin!.role)) {
        return res.status(403).json({ error: 'Somente Super Admin/Admin podem apagar motoristas.' });
      }
      const id = req.params.id;
      const driver = db
        .prepare("SELECT id, username, full_name FROM drivers WHERE id = ? AND COALESCE(role, 'DRIVER') != 'MASTER'")
        .get(id) as { id: string; username: string; full_name: string } | undefined;
      if (!driver) return res.status(404).json({ error: 'Motorista não encontrado.' });

      // Libera a licença vinculada antes de apagar a conta; devices, corridas,
      // ofertas e tokens caem pelo ON DELETE CASCADE.
      db.prepare(
        `UPDATE licenses
            SET driver_id = NULL, bound_devices = '[]', bound_at = NULL,
                status = CASE WHEN status = 'active' THEN 'unused' ELSE status END,
                updated_at = ?
          WHERE driver_id = ?`
      ).run(new Date().toISOString(), id);
      db.prepare('DELETE FROM drivers WHERE id = ?').run(id);

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'driver.delete',
        flag: 'SECURITY',
        meta: { driverId: id, username: driver.username, fullName: driver.full_name },
      });
      return res.json({ ok: true, id });
    }
  );

  app.post(
    '/api/admin/drivers/:id/suspend',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(canEditDrivers),
    (req: AdminRequest, res) => {
      const id = req.params.id;
      const row = db
        .prepare("SELECT id, active, subscription_status FROM drivers WHERE id = ? AND COALESCE(role, 'DRIVER') != 'MASTER'")
        .get(id) as { id: string; active: number; subscription_status: string } | undefined;
      if (!row) return res.status(404).json({ error: 'Motorista não encontrado.' });

      const nextActive = row.active === 1 ? 0 : 1;
      const nextStatus = nextActive === 1 ? 'Ativo' : 'Suspenso';

      db.prepare('UPDATE drivers SET active = ?, subscription_status = ? WHERE id = ?').run(
        nextActive,
        nextStatus,
        id
      );

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: nextActive === 1 ? 'driver.reactivate' : 'driver.suspend',
        meta: { driverId: id, nextStatus },
      });

      res.json({ ok: true, active: Boolean(nextActive), subscription_status: nextStatus });
    }
  );

  app.post(
    '/api/admin/drivers/:id/reset-password',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(canResetDriverPassword),
    (req: AdminRequest, res) => {
      const id = req.params.id;
      const newPassword = String(req.body?.password || '');
      if (newPassword.length < 6) {
        return res.status(400).json({ error: 'A nova senha deve ter ao menos 6 caracteres.' });
      }
      const existing = db
        .prepare("SELECT id FROM drivers WHERE id = ? AND COALESCE(role, 'DRIVER') != 'MASTER'")
        .get(id);
      if (!existing) return res.status(404).json({ error: 'Motorista não encontrado.' });

      db.prepare('UPDATE drivers SET password_hash = ? WHERE id = ?').run(
        hashPassword(newPassword),
        id
      );
      db.prepare('UPDATE refresh_tokens SET revoked = 1 WHERE driver_id = ?').run(id);

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'driver.reset_password',
        meta: { driverId: id },
      });

      res.json({ ok: true });
    }
  );

  // =========================================================================
  // LICENÇAS (/api/admin/licenses)
  // =========================================================================

  app.get(
    '/api/admin/licenses',
    requireAdmin,
    requireAdminPermission(canManageLicenses),
    (req: AdminRequest, res) => {
      refreshExpiredLicenses();
      const page = queryInt(req.query.page, 1, 1, 1_000_000);
      const pageSize = queryInt(req.query.pageSize, 25, 1, 100);
      const offset = (page - 1) * pageSize;

      const where: string[] = ['1=1'];
      const params: Array<string | number> = [];

      if (req.admin!.role === 'whitelabel') {
        where.push('l.created_by = ?');
        params.push(req.admin!.sub);
      }

      if (req.query.status && req.query.status !== 'all') {
        where.push('l.status = ?');
        params.push(String(req.query.status));
      }
      if (req.query.plan && req.query.plan !== 'all') {
        where.push('l.plan = ?');
        params.push(String(req.query.plan));
      }
      if (req.query.expiringDays) {
        const days = Number(req.query.expiringDays);
        if (Number.isFinite(days) && days > 0) {
          const nowSec = Math.floor(Date.now() / 1000);
          where.push("l.status = 'active' AND l.expiry_ts IS NOT NULL AND l.expiry_ts BETWEEN ? AND ?");
          params.push(nowSec, nowSec + days * 86400);
        }
      }
      if (req.query.search) {
        const q = `%${String(req.query.search).trim()}%`;
        where.push(
          '(l.key_prefix LIKE ? OR l.client_name LIKE ? OR l.client_email LIKE ? OR l.client_phone LIKE ?)'
        );
        params.push(q, q, q, q);
      }

      const whereSql = where.join(' AND ');
      const total = (
        db.prepare(`SELECT COUNT(*) as c FROM licenses l WHERE ${whereSql}`).get(...params) as {
          c: number;
        }
      ).c;

      const items = db
        .prepare(
          `SELECT l.id, l.key_prefix, l.plan, l.duration_days, l.seats, l.status,
                  l.bound_devices, l.bound_at, l.expiry_ts, l.revoked, l.revoked_reason,
                  l.client_name, l.client_phone, l.client_email, l.robot_enabled, l.price_brl,
                  l.discounted_price_brl, l.notes, l.affiliate_id, l.created_by,
                  l.driver_id, l.created_at, l.updated_at,
                  a.username as created_by_name,
                  af.name as affiliate_name,
                  d.username as driver_username,
                  d.full_name as driver_full_name
           FROM licenses l
           LEFT JOIN admins a ON a.id = l.created_by
           LEFT JOIN affiliates af ON af.id = l.affiliate_id
           LEFT JOIN drivers d ON d.id = l.driver_id
           WHERE ${whereSql}
           ORDER BY l.created_at DESC
           LIMIT ? OFFSET ?`
        )
        .all(...params, pageSize, offset);

      res.json({ items, total, page, pageSize });
    }
  );

  app.post(
    '/api/admin/licenses',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(canManageLicenses),
    (req: AdminRequest, res) => {
      const plan = String(req.body?.plan || 'monthly');
      const planMeta = LICENSE_PLANS.find((p) => p.id === plan);
      if (!planMeta) {
        return res.status(400).json({ error: 'Plano de licença inválido.' });
      }

      let durationDays: number | null = planMeta.days;
      if (plan === 'custom') {
        const customDays = Number(req.body?.durationDays);
        if (!Number.isFinite(customDays) || customDays < 1 || customDays > 3650) {
          return res.status(400).json({ error: 'Informe dias personalizados entre 1 e 3650.' });
        }
        durationDays = Math.floor(customDays);
      }

      const seats = bodyInt(req.body?.seats, 1, 1, 20);
      const machineId = req.body?.machineId ? String(req.body.machineId).trim() : '';
      const clientName = req.body?.clientName ? String(req.body.clientName).trim() : null;
      const clientPhone = req.body?.clientPhone ? String(req.body.clientPhone).trim() : null;
      const clientEmail = req.body?.clientEmail ? String(req.body.clientEmail).trim() : null;
      const priceBrl =
        req.body?.priceBrl !== undefined && req.body?.priceBrl !== ''
          ? Number(req.body.priceBrl)
          : planMeta.defaultPriceBrl;
      const discountedPriceBrl =
        req.body?.discountedPriceBrl !== undefined && req.body?.discountedPriceBrl !== ''
          ? Number(req.body.discountedPriceBrl)
          : null;
      const notes = req.body?.notes ? String(req.body.notes).trim() : null;
      const affiliateId = req.body?.affiliateId ? String(req.body.affiliateId).trim() : null;
      const robotEnabled = req.body?.robotEnabled === false ? 0 : 1;

      const generated = generateLicenseKey();
      const id = crypto.randomUUID();
      const nowIso = new Date().toISOString();

      let status = 'unused';
      let boundDevices = '[]';
      let boundAt: string | null = null;
      let expiryTs: number | null = null;

      if (machineId) {
        const hwidHash = machineId.length === 64 ? machineId : sha256Hex(machineId);
        status = 'active';
        boundDevices = JSON.stringify([hwidHash]);
        boundAt = nowIso;
        if (durationDays !== null) {
          expiryTs = Math.floor(Date.now() / 1000) + durationDays * 86400;
        }
      }

      db.prepare(
        `INSERT INTO licenses (id, key_hash, key_sealed, key_prefix, plan, duration_days, seats, status, bound_devices, bound_at, expiry_ts, revoked, client_name, client_phone, client_email, robot_enabled, price_brl, discounted_price_brl, notes, affiliate_id, created_by, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
      ).run(
        id,
        generated.keyHash,
        generated.keySealed,
        generated.keyPrefix,
        plan,
        durationDays,
        seats,
        status,
        boundDevices,
        boundAt,
        expiryTs,
        clientName,
        clientPhone,
        clientEmail,
        robotEnabled,
        priceBrl,
        discountedPriceBrl,
        notes,
        affiliateId || null,
        req.admin!.sub !== 'env-super' ? req.admin!.sub : null,
        nowIso,
        nowIso
      );

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'license.create',
        meta: {
          licenseId: id,
          keyPrefix: generated.keyPrefix,
          plan,
          clientName,
          prebound: Boolean(machineId),
        },
      });

      res.status(201).json({
        id,
        rawKey: generated.rawKey, // Exibida uma única vez na resposta da criação
        keyPrefix: generated.keyPrefix,
        plan,
        durationDays,
        seats,
        robotEnabled: Boolean(robotEnabled),
        status,
        expiryTs,
        clientName,
        createdAt: nowIso,
      });
    }
  );

  app.post(
    '/api/admin/licenses/bulk',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(canManageLicenses),
    (req: AdminRequest, res) => {
      const count = bodyInt(req.body?.count, 5, 1, 100);
      const plan = String(req.body?.plan || 'monthly');
      const planMeta = LICENSE_PLANS.find((p) => p.id === plan);
      if (!planMeta) return res.status(400).json({ error: 'Plano inválido.' });

      const durationDays =
        plan === 'custom' ? bodyInt(req.body?.durationDays, 30, 1, 3650) : planMeta.days;
      const priceBrl =
        req.body?.priceBrl !== undefined && req.body?.priceBrl !== ''
          ? Number(req.body.priceBrl)
          : planMeta.defaultPriceBrl;
      const notes = req.body?.notes ? String(req.body.notes).trim() : 'Lote gerado no painel';
      const robotEnabled = req.body?.robotEnabled === false ? 0 : 1;
      const nowIso = new Date().toISOString();

      const created: Array<{ id: string; rawKey: string; keyPrefix: string }> = [];
      const stmt = db.prepare(
        `INSERT INTO licenses (id, key_hash, key_sealed, key_prefix, plan, duration_days, seats, status, bound_devices, revoked, robot_enabled, price_brl, notes, created_by, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, 1, 'unused', '[]', 0, ?, ?, ?, ?, ?, ?)`
      );

      for (let i = 0; i < count; i++) {
        const g = generateLicenseKey();
        const id = crypto.randomUUID();
        stmt.run(
          id,
          g.keyHash,
          g.keySealed,
          g.keyPrefix,
          plan,
          durationDays,
          robotEnabled,
          priceBrl,
          notes,
          req.admin!.sub !== 'env-super' ? req.admin!.sub : null,
          nowIso,
          nowIso
        );
        created.push({ id, rawKey: g.rawKey, keyPrefix: g.keyPrefix });
      }

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'license.bulk_create',
        meta: { count, plan },
      });

      res.status(201).json({ count: created.length, items: created });
    }
  );

  app.post(
    '/api/admin/licenses/:id/revoke',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(canManageLicenses),
    (req: AdminRequest, res) => {
      const id = req.params.id;
      const reason = String(req.body?.reason || 'Revogada pelo administrador').trim();
      const row = db.prepare('SELECT id, key_prefix FROM licenses WHERE id = ?').get(id) as
        | { id: string; key_prefix: string }
        | undefined;
      if (!row) return res.status(404).json({ error: 'Licença não encontrada.' });

      db.prepare(
        `UPDATE licenses SET status = 'revoked', revoked = 1, revoked_reason = ?, updated_at = ? WHERE id = ?`
      ).run(reason, new Date().toISOString(), id);

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'license.revoke',
        meta: { licenseId: id, keyPrefix: row.key_prefix, reason },
      });

      res.json({ ok: true });
    }
  );

  // Reativar licenca revogada. O app em bloqueio consulta o heartbeat a cada
  // ~1 min e se desbloqueia sozinho quando o ADM libera.
  app.post(
    '/api/admin/licenses/:id/restore',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(canManageLicenses),
    (req: AdminRequest, res) => {
      const id = req.params.id;
      const row = db
        .prepare('SELECT id, key_prefix, bound_devices FROM licenses WHERE id = ?')
        .get(id) as { id: string; key_prefix: string; bound_devices: string | null } | undefined;
      if (!row) return res.status(404).json({ error: 'Licença não encontrada.' });

      let boundCount = 0;
      try {
        const parsed = JSON.parse(row.bound_devices || '[]');
        boundCount = Array.isArray(parsed) ? parsed.length : 0;
      } catch {
        boundCount = 0;
      }
      const nextStatus = boundCount > 0 ? 'active' : 'unused';

      db.prepare(
        `UPDATE licenses
            SET status = ?, revoked = 0, revoked_reason = NULL, updated_at = ?
          WHERE id = ?`
      ).run(nextStatus, new Date().toISOString(), id);

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'license.restore',
        meta: { licenseId: id, keyPrefix: row.key_prefix, status: nextStatus },
      });

      res.json({ ok: true, status: nextStatus });
    }
  );

  // Liga/desliga o robô de uma licença já existente. O app resolve
  // robotEnabled pelo heartbeat e, ao receber false, some com a aba Robô,
  // com o atalho das Configurações e com a bolha/auto-aceite locais.
  app.post(
    '/api/admin/licenses/:id/robot-enabled',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(canManageLicenses),
    (req: AdminRequest, res) => {
      const id = req.params.id;
      if (typeof req.body?.enabled !== 'boolean') {
        return res.status(400).json({ error: 'enabled booleano obrigatório.' });
      }
      const row = db
        .prepare('SELECT id, key_prefix, robot_enabled, driver_id FROM licenses WHERE id = ?')
        .get(id) as
        | { id: string; key_prefix: string; robot_enabled: number | null; driver_id: string | null }
        | undefined;
      if (!row) return res.status(404).json({ error: 'Licença não encontrada.' });

      const enabled = req.body.enabled ? 1 : 0;
      const nowIso = new Date().toISOString();
      db.prepare(
        'UPDATE licenses SET robot_enabled = ?, updated_at = ? WHERE id = ?'
      ).run(enabled, nowIso, id);

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: enabled ? 'license.robot_enable' : 'license.robot_disable',
        meta: {
          licenseId: id,
          keyPrefix: row.key_prefix,
          driverId: row.driver_id,
          robotEnabled: Boolean(enabled),
        },
      });

      res.json({
        ok: true,
        robotEnabled: Boolean(enabled),
        updatedAt: nowIso,
      });
    }
  );

  app.post(
    '/api/admin/licenses/:id/extend',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(canManageLicenses),
    (req: AdminRequest, res) => {
      const id = req.params.id;
      const days = Number(req.body?.days || 30);
      if (!Number.isFinite(days) || days < 1 || days > 3650) {
        return res.status(400).json({ error: 'Dias inválidos.' });
      }
      const row = db
        .prepare('SELECT id, key_prefix, expiry_ts, status, revoked FROM licenses WHERE id = ?')
        .get(id) as
        | { id: string; key_prefix: string; expiry_ts: number | null; status: string; revoked: number }
        | undefined;
      if (!row) return res.status(404).json({ error: 'Licença não encontrada.' });
      if (row.revoked) return res.status(400).json({ error: 'Licença revogada não pode ser estendida.' });

      const baseTs = Math.max(Math.floor(Date.now() / 1000), row.expiry_ts || 0);
      const nextExpiry = baseTs + Math.floor(days) * 86400;
      const nextStatus = row.status === 'unused' ? 'unused' : 'active';

      db.prepare(
        `UPDATE licenses SET expiry_ts = ?, status = ?, updated_at = ? WHERE id = ?`
      ).run(nextExpiry, nextStatus, new Date().toISOString(), id);

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'license.extend',
        meta: { licenseId: id, keyPrefix: row.key_prefix, days, nextExpiry },
      });

      res.json({ ok: true, expiry_ts: nextExpiry, status: nextStatus });
    }
  );

  app.post(
    '/api/admin/licenses/:id/convert',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(canManageLicenses),
    (req: AdminRequest, res) => {
      const id = req.params.id;
      const plan = String(req.body?.plan || '');
      const planMeta = LICENSE_PLANS.find((p) => p.id === plan);
      if (!planMeta) return res.status(400).json({ error: 'Plano inválido.' });

      const row = db
        .prepare('SELECT id, key_prefix, bound_at FROM licenses WHERE id = ?')
        .get(id) as { id: string; key_prefix: string; bound_at: string | null } | undefined;
      if (!row) return res.status(404).json({ error: 'Licença não encontrada.' });

      const nextExpiry =
        planMeta.days === null
          ? null
          : row.bound_at
          ? Math.floor(Date.now() / 1000) + planMeta.days * 86400
          : null;

      db.prepare(
        `UPDATE licenses SET plan = ?, duration_days = ?, expiry_ts = ?, updated_at = ? WHERE id = ?`
      ).run(plan, planMeta.days, nextExpiry, new Date().toISOString(), id);

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'license.convert',
        meta: { licenseId: id, keyPrefix: row.key_prefix, plan },
      });

      res.json({ ok: true, plan, duration_days: planMeta.days, expiry_ts: nextExpiry });
    }
  );

  app.post(
    '/api/admin/licenses/:id/rebind',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(canManageLicenses),
    (req: AdminRequest, res) => {
      const id = req.params.id;
      const row = db
        .prepare('SELECT id, key_prefix, revoked FROM licenses WHERE id = ?')
        .get(id) as { id: string; key_prefix: string; revoked: number } | undefined;
      if (!row) return res.status(404).json({ error: 'Licença não encontrada.' });
      if (row.revoked) return res.status(400).json({ error: 'Licença revogada.' });

      db.prepare(
        `UPDATE licenses SET bound_devices = '[]', bound_at = NULL, status = 'unused', updated_at = ? WHERE id = ?`
      ).run(new Date().toISOString(), id);

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'license.rebind',
        meta: { licenseId: id, keyPrefix: row.key_prefix },
      });

      res.json({ ok: true });
    }
  );

  app.delete(
    '/api/admin/licenses/:id',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(canDeleteLicense),
    (req: AdminRequest, res) => {
      const id = req.params.id;
      const row = db.prepare('SELECT id, key_prefix FROM licenses WHERE id = ?').get(id) as
        | { id: string; key_prefix: string }
        | undefined;
      if (!row) return res.status(404).json({ error: 'Licença não encontrada.' });

      db.prepare('DELETE FROM licenses WHERE id = ?').run(id);
      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'license.delete',
        meta: { licenseId: id, keyPrefix: row.key_prefix },
      });

      res.json({ ok: true });
    }
  );

  app.get(
    '/api/admin/licenses/export',
    requireAdmin,
    requireAdminPermission(canManageLicenses),
    (req: AdminRequest, res) => {
      refreshExpiredLicenses();
      const rows = db
        .prepare(
          `SELECT key_prefix, plan, status, client_name, client_phone, client_email, price_brl, discounted_price_brl, created_at
           FROM licenses ORDER BY created_at DESC`
        )
        .all() as Array<Record<string, unknown>>;

      const escCsv = (val: unknown) => {
        const s = String(val ?? '').replace(/"/g, '""');
        return `"${s}"`;
      };
      const header =
        'Prefixo,Plano,Status,Cliente,Telefone,Email,PrecoBRL,DescontoBRL,CriadoEm';
      const lines = rows.map((r) =>
        [
          r.key_prefix,
          r.plan,
          r.status,
          r.client_name,
          r.client_phone,
          r.client_email,
          r.price_brl,
          r.discounted_price_brl,
          r.created_at,
        ]
          .map(escCsv)
          .join(',')
      );

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'license.export_csv',
        meta: { count: rows.length },
      });

      res.setHeader('Content-Type', 'text/csv; charset=utf-8');
      res.setHeader('Content-Disposition', 'attachment; filename="rodapro-licencas.csv"');
      res.send('\uFEFF' + [header, ...lines].join('\n'));
    }
  );

  // Gera uma chave de licenca de teste (trial) para um novo motorista.
  // Corpo: { plan?: 'trial'|'mensal'|..., durationDays?: number, clientName?, clientPhone?, clientEmail?, seats?, priceBrl? }
  app.post(
    '/api/admin/licenses/trial',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(canManageLicenses),
    (req: AdminRequest, res) => {
      const plan = String(req.body?.plan || 'trial');
      if (!LICENSE_PLANS.some((p) => p.id === plan)) {
        return res.status(400).json({ error: 'INVALID_PLAN', message: 'Plano de licença desconhecido.' });
      }
      const durationDays = Number(req.body?.durationDays || 7);
      if (!Number.isFinite(durationDays) || durationDays < 1 || durationDays > 365) {
        return res.status(400).json({
          error: 'INVALID_DURATION',
          message: 'durationDays deve ser entre 1 e 365.',
        });
      }
      const clientName = cleanText(req.body?.clientName, 120) || 'Motorista Teste';
      const clientPhone = normalizePhone(req.body?.phone ?? req.body?.clientPhone) || null;
      const clientEmail = cleanText(req.body?.email ?? req.body?.clientEmail, 254).toLowerCase() || null;
      const seats = bodyInt(req.body?.seats, 1, 1, 10);
      const priceBrl = Number(req.body?.priceBrl || 0);
      const robotEnabled = req.body?.robotEnabled === false ? 0 : 1;

      const nowSec = Math.floor(Date.now() / 1000);
      const expiryTs = nowSec + durationDays * 86400;
      const { rawKey, keyHash, keyPrefix, keySealed } = generateLicenseKey();
      const id = crypto.randomUUID();
      const nowIso = new Date().toISOString();
      const createdBy = req.admin!.sub;

      db.prepare(
        `INSERT INTO licenses (id, key_hash, key_sealed, key_prefix, plan, duration_days, seats,
                              status, bound_devices, bound_at, expiry_ts, revoked, revoked_reason,
                              client_name, client_phone, client_email, robot_enabled, price_brl, discounted_price_brl,
                              notes, affiliate_id, created_by, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
      ).run(
        id,
        keyHash,
        keySealed,
        keyPrefix,
        plan,
        durationDays,
        seats,
        'active',
        '[]',
        null,
        expiryTs,
        0,
        null,
        clientName,
        clientPhone,
        clientEmail,
        robotEnabled,
        priceBrl,
        null,
        'Gerada via teste de licenca (trial)',
        null,
        createdBy,
        nowIso,
        nowIso
      );

      logAuditEvent(db, {
        actorId: createdBy,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'license.trial_generated',
        flag: 'SECURITY',
        meta: { licenseId: id, keyPrefix, plan, durationDays, seats, clientName },
      });

      res.status(201).json({
        ok: true,
        license: {
          id,
          key: rawKey,
          keyPrefix,
          plan,
          durationDays,
          seats,
          status: 'active',
          expiryTs,
          clientName,
          clientPhone,
          clientEmail,
          priceBrl,
          createdAt: nowIso,
        },
        message: 'Chave de teste gerada. Entregue a chave ao motorista para ele resgatar no app.',
      });
    }
  );

  // =========================================================================
  // PLATAFORMAS (/api/admin/platforms)
  // =========================================================================

  app.get(
    '/api/admin/platforms',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'platforms')),
    (_req, res) => {
      const items = db.prepare('SELECT * FROM platforms ORDER BY name ASC').all();
      res.json({ items });
    }
  );

  app.get(
    '/api/admin/platforms/captured-candidates',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'platforms') || canAccessSection(r, 'offers')),
    (_req, res) => {
      // Compatibilidade: o endpoint legado agora espelha a fila v5 de candidatas.
      const list = listPlatformCandidates(db, { status: 'all', limit: 200 });
      const registeredCatalog = db
        .prepare('SELECT slug, display_name, package_name, is_active FROM platforms_catalog')
        .all() as Array<{ slug: string; display_name: string; package_name: string; is_active: number }>;
      const items = list.items.map((item) => {
        const sample = (item.samplePayloadSanitized || {}) as Record<string, unknown>;
        const pkg = String(item.package_name || '');
        const parts = pkg.split('.').map((x) => x.toLowerCase()).filter((x) => !['com','br','app','driver','taxi','prestador','drivermachine','startup','devbase'].includes(x));
        const rawSlug = (parts[parts.length - 1] || pkg.split('.').pop() || 'nova-plataforma').replace(/[^a-z0-9-_]/g, '');
        const suggestedName = String(sample.appLabel || item.detected_app_name || rawSlug || pkg);
        const kwTokens = Array.from(new Set([rawSlug, ...parts.filter((x) => x.length >= 3)].filter((x) => x.length >= 3)));
        const matchedPlatform = registeredCatalog.find((c) => c.package_name.trim().toLowerCase() === pkg.trim().toLowerCase());
        return {
          id: item.id,
          package_name: pkg,
          offers_count: Number(item.occurrences || 0),
          last_captured_at: item.last_seen_at,
          latest_offer_id: null,
          sample_platform_name: sample.appLabel || item.detected_app_name,
          sample_raw_text: sample.screenSample || '',
          has_image: false,
          registered: Boolean(matchedPlatform),
          matched_platform: matchedPlatform ? { id: matchedPlatform.slug, name: matchedPlatform.display_name, active: Boolean(matchedPlatform.is_active) } : null,
          status: item.status,
          ai_analysis: item.aiAnalysis,
          ai_confidence: item.aiConfidence,
          suggested_config: item.suggestedConfig,
          has_analysis: Boolean(item.aiAnalysis),
          suggested_id: rawSlug || 'plataforma',
          suggested_name: suggestedName,
          suggested_keywords: kwTokens.join('|'),
        };
      });
      res.json({ items, counts: list.counts });
    }
  );

  app.get(
    '/api/admin/platform-candidates/:id/image',
    requireAdmin,
    requireAdminPermission(
      (r) => canAccessSection(r, 'platforms') || canAccessSection(r, 'offers')
    ),
    (_req, res) => {
      // Candidatas v5 guardam apenas amostra textual sanitizada (sem prints).
      return res.status(404).json({ error: 'Imagem não armazenada para candidatas; consulte sample_payload_sanitized.' });
    }
  );

  app.post(
    '/api/admin/platforms',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission((r) => canAccessSection(r, 'platforms')),
    (req: AdminRequest, res) => {
      const id = String(req.body?.id || '')
        .trim()
        .toLowerCase()
        .replace(/[^a-z0-9-_]/g, '');
      const name = String(req.body?.name || '').trim();
      const packageName = String(req.body?.packageName || req.body?.package_name || '').trim();
      const keywords = req.body?.keywords ? String(req.body.keywords).trim() : null;
      const logo = req.body?.logo ? String(req.body.logo).trim() : `ic_logo_${id}`;
      const mode = req.body?.mode === 'auto' ? 'auto' : 'manual';
      const minFare =
        req.body?.minFare !== undefined && req.body?.minFare !== null && req.body?.minFare !== ''
          ? Number(req.body.minFare)
          : null;
      const maxFare =
        req.body?.maxFare !== undefined && req.body?.maxFare !== null && req.body?.maxFare !== ''
          ? Number(req.body.maxFare)
          : null;
      const active = req.body?.active === false ? 0 : 1;
      const notes = req.body?.notes ? String(req.body.notes).trim() : null;

      if (!id || !name || !packageName) {
        return res
          .status(400)
          .json({ error: 'ID (slug), nome e packageName Android são obrigatórios.' });
      }

      const nowIso = new Date().toISOString();
      db.prepare(
        `INSERT INTO platforms (id, name, package_name, keywords, logo, mode, min_fare_brl, max_fare_brl, active, notes, updated_at, updated_by)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
         ON CONFLICT(id) DO UPDATE SET
           name = excluded.name,
           package_name = excluded.package_name,
           keywords = excluded.keywords,
           logo = excluded.logo,
           mode = excluded.mode,
           min_fare_brl = excluded.min_fare_brl,
           max_fare_brl = excluded.max_fare_brl,
           active = excluded.active,
           notes = excluded.notes,
           updated_at = excluded.updated_at,
           updated_by = excluded.updated_by`
      ).run(
        id,
        name,
        packageName,
        keywords,
        logo,
        mode,
        minFare,
        maxFare,
        active,
        notes,
        nowIso,
        req.admin!.sub !== 'env-super' ? req.admin!.sub : null
      );
      syncLegacyToCatalog(db, id);
      bumpPlatformsCatalogVersion(db);

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'platform.upsert',
        meta: { id, name, packageName, mode, active: Boolean(active) },
      });

      const saved = db.prepare('SELECT * FROM platforms WHERE id = ?').get(id);
      res.json(saved);
    }
  );

  app.delete(
    '/api/admin/platforms/:id',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission((r) => canAccessSection(r, 'platforms') && r !== 'operator'),
    (req: AdminRequest, res) => {
      const id = req.params.id;
      const existing = db.prepare('SELECT id, name FROM platforms WHERE id = ?').get(id) as
        | { id: string; name: string }
        | undefined;
      if (!existing) return res.status(404).json({ error: 'Plataforma não encontrada.' });

      db.prepare('DELETE FROM platforms WHERE id = ?').run(id);
      db.prepare('UPDATE platforms_catalog SET is_active = 0, updated_at_ms = ? WHERE slug = ?').run(Date.now(), id);
      bumpPlatformsCatalogVersion(db);
      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'platform.delete',
        meta: { id, name: existing.name },
      });
      res.json({ ok: true });
    }
  );

  // Logo da plataforma (PNG/JPEG/WEBP pequeno) exibida no app.
  app.post(
    '/api/admin/platforms/:id/logo',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission((r) => canAccessSection(r, 'platforms')),
    (req: AdminRequest, res) => {
      const id = req.params.id;
      const row = db.prepare('SELECT id, name FROM platforms WHERE id = ?').get(id) as
        | { id: string; name: string }
        | undefined;
      if (!row) return res.status(404).json({ error: 'Plataforma não encontrada.' });

      const raw = String(req.body?.imageBase64 || '').trim();
      if (!raw) return res.status(400).json({ error: 'Envie a imagem da logo.' });
      const decoded = decodeImageBase64(raw, 200_000);
      if (!decoded) {
        return res.status(400).json({
          error: 'Logo inválida. Envie PNG ou JPEG de até 200 KB.',
        });
      }
      const bytes = decoded.buffer;
      const clean = raw.replace(/^data:image\/(?:png|jpe?g);base64,/i, '').replace(/\s/g, '');

      db.prepare('UPDATE platforms SET logo_b64 = ?, updated_at = ? WHERE id = ?').run(
        clean,
        new Date().toISOString(),
        id
      );
      db.prepare('UPDATE platforms_catalog SET logo_b64 = ?, updated_at_ms = ? WHERE slug = ?').run(clean, Date.now(), id);
      // A logo é parte do catálogo dinâmico: sem bump de versão o app não
      // baixava a nova imagem porque /api/config/platforms respondia upToDate.
      bumpPlatformsCatalogVersion(db);
      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'platform.logo',
        meta: { platformId: id, bytes: bytes.length },
      });
      return res.json({ ok: true, bytes: bytes.length });
    }
  );

  // =========================================================================
  // OFERTAS / PRINTS (/api/admin/offers)
  // =========================================================================

  app.get(
    '/api/admin/offers',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'offers')),
    (req, res) => {
      const cfg = getAppConfigMap(db);
      const retentionDays = Number(cfg.retention_days ?? 7);
      const maxPerDevice = Number(cfg.max_per_device ?? 100);
      const calcParams = {
        custo_por_km: Number(cfg.default_custo_por_km ?? 1.2),
        rkm_min: Number(cfg.default_rkm_min ?? 1.8),
        rh_min: Number(cfg.default_rh_min ?? 25.0),
      };

      const search = req.query.search ? String(req.query.search).trim() : '';
      const driverId = req.query.driverId && req.query.driverId !== 'all' ? String(req.query.driverId) : null;
      const deviceCode = req.query.deviceCode ? String(req.query.deviceCode) : null;
      const platformId = req.query.platformId && req.query.platformId !== 'all' ? String(req.query.platformId) : null;
      const limit = queryInt(req.query.limit, 500, 10, 500);

      const platforms = db.prepare('SELECT * FROM platforms ORDER BY name ASC').all() as Array<{
        id: string;
        name: string;
        package_name: string;
        keywords: string | null;
        mode: 'auto' | 'manual';
        active: number;
      }>;
      const driversFilterList = db
        .prepare('SELECT id, full_name, username FROM drivers ORDER BY full_name ASC')
        .all();

      const cutoff24h = new Date(Date.now() - 86400_000).toISOString();
      const summaryStats = db
        .prepare(
          `SELECT COUNT(*) as total,
                  SUM(CASE WHEN captured_at >= ? THEN 1 ELSE 0 END) as last24h,
                  COUNT(DISTINCT COALESCE(hwid_hash, device_code)) as deviceCount,
                  COUNT(DISTINCT COALESCE(platform_id, package_name)) as platformCount
           FROM offers`
        )
        .get(cutoff24h) as {
        total: number;
        last24h: number;
        deviceCount: number;
        platformCount: number;
      };

      const where: string[] = ['1=1'];
      const params: Array<string | number> = [];
      if (driverId) {
        where.push('o.driver_id = ?');
        params.push(driverId);
      }
      if (deviceCode) {
        where.push('(o.device_code = ? OR o.hwid_hash = ?)');
        params.push(deviceCode, deviceCode);
      }
      if (platformId) {
        where.push('(o.platform_id = ? OR o.package_name = ?)');
        params.push(platformId, platformId);
      }
      if (search) {
        const like = `%${search}%`;
        where.push(
          '(o.hwid_hash LIKE ? OR o.device_code LIKE ? OR o.driver_key_prefix LIKE ? OR d.full_name LIKE ? OR o.package_name LIKE ?)'
        );
        params.push(like, like, like, like, like);
      }
      const whereSql = where.join(' AND ');

      if (req.query.flat === '1') {
        const page = queryInt(req.query.page, 1, 1, 1_000_000);
        const pageSize = queryInt(req.query.pageSize, 25, 1, 100);
        const offset = (page - 1) * pageSize;

        const total = (
          db.prepare(`SELECT COUNT(*) as c FROM offers o LEFT JOIN drivers d ON d.id = o.driver_id WHERE ${whereSql}`).get(...params) as {
            c: number;
          }
        ).c;

        const items = db
          .prepare(
            `SELECT o.*, d.full_name as driver_name, d.username as driver_username
             FROM offers o
             LEFT JOIN drivers d ON d.id = o.driver_id
             WHERE ${whereSql}
             ORDER BY o.captured_at DESC
             LIMIT ? OFFSET ?`
          )
          .all(...params, pageSize, offset);

        return res.json({
          retentionDays,
          maxPerDevice,
          calcParams,
          summary: {
            total: summaryStats.total || 0,
            last24h: summaryStats.last24h || 0,
            deviceCount: summaryStats.deviceCount || 0,
            platformCount: summaryStats.platformCount || 0,
            retentionDays,
          },
          total,
          page,
          pageSize,
          items,
        });
      }

      const allOffers = db
        .prepare(
          `SELECT o.*, d.full_name as driver_name, d.username as driver_username,
                  dev.license_key_prefix as dev_license_prefix
           FROM offers o
           LEFT JOIN drivers d ON d.id = o.driver_id
           LEFT JOIN devices dev ON dev.hwid_hash = o.hwid_hash
           WHERE ${whereSql}
           ORDER BY o.captured_at DESC
           LIMIT ?`
        )
        .all(...params, limit) as Array<Record<string, unknown>>;

      const enrichedOffers: Array<Record<string, unknown>> = allOffers.map((row) => {
        const pkg = String(row.package_name || '').trim();
        const isRegistered = pkg
          ? platforms.some(
              (p) =>
                ownsPackage(pkg, {
                  id: p.id,
                  name: p.name,
                  package_name: p.package_name,
                  keywords: p.keywords,
                  mode: p.mode,
                  active: Boolean(p.active),
                }).matched
            )
          : true;
        return {
          ...row,
          platform_registered: isRegistered,
        };
      });

      const groupsMap = new Map<
        string,
        {
          driverId: string;
          driverKeyPrefix: string;
          driverName: string;
          count: number;
          lastAt: string;
          devices: string[];
          deviceGroups: Array<{
            hwidHash: string;
            deviceCode: string;
            count: number;
            offers: Array<Record<string, unknown>>;
          }>;
          offers: Array<Record<string, unknown>>;
        }
      >();

      for (const row of enrichedOffers) {
        const dId = String(row.driver_id);
        let group = groupsMap.get(dId);
        if (!group) {
          group = {
            driverId: dId,
            driverKeyPrefix: String(row.dev_license_prefix || row.driver_key_prefix || '—'),
            driverName: String(row.driver_name || 'Motorista'),
            count: 0,
            lastAt: String(row.captured_at || row.created_at),
            devices: [],
            deviceGroups: [],
            offers: [],
          };
          groupsMap.set(dId, group);
        }
        group.count++;
        const hwid = String(row.hwid_hash || '');
        const dc = String(row.device_code || hwid.slice(0, 12) || 'Sem código');
        if (dc && !group.devices.includes(dc)) group.devices.push(dc);

        let devGroup = group.deviceGroups.find((dg) => dg.hwidHash === hwid && dg.deviceCode === dc);
        if (!devGroup) {
          devGroup = { hwidHash: hwid, deviceCode: dc, count: 0, offers: [] };
          group.deviceGroups.push(devGroup);
        }
        devGroup.count++;
        devGroup.offers.push(row);
        group.offers.push(row);
      }

      return res.json({
        retentionDays,
        maxPerDevice,
        calcParams,
        summary: {
          total: summaryStats.total || 0,
          last24h: summaryStats.last24h || 0,
          deviceCount: summaryStats.deviceCount || 0,
          platformCount: summaryStats.platformCount || 0,
          retentionDays,
        },
        drivers: driversFilterList,
        platforms: platforms.map((p) => ({ id: p.id, name: p.name })),
        count: enrichedOffers.length,
        groups: Array.from(groupsMap.values()),
      });
    }
  );

  app.get(
    '/api/admin/offers/:id/image',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'offers')),
    (req, res) => {
      const offer = db
        .prepare('SELECT image_path FROM offers WHERE id = ?')
        .get(req.params.id) as { image_path: string | null } | undefined;

      if (!offer || !offer.image_path) {
        return res.status(404).json({ error: 'Imagem do print não encontrada.' });
      }

      const resolved = path.resolve(UPLOADS_OFFERS_DIR, offer.image_path);
      if (!resolved.startsWith(UPLOADS_OFFERS_DIR + path.sep) || !fs.existsSync(resolved)) {
        return res.status(404).json({ error: 'Arquivo de print indisponível.' });
      }

      if (resolved.endsWith('.svg')) {
        res.setHeader('Content-Type', 'image/svg+xml');
        res.setHeader('Content-Security-Policy', "default-src 'none'; style-src 'unsafe-inline'");
      } else if (resolved.endsWith('.png')) {
        res.setHeader('Content-Type', 'image/png');
      } else {
        res.setHeader('Content-Type', 'image/jpeg');
      }
      return res.sendFile(resolved);
    }
  );

  app.delete(
    '/api/admin/offers',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission((r) => canAccessSection(r, 'offers') && r !== 'support'),
    (req: AdminRequest, res) => {
      const scope = String(req.query.scope || '');
      const driverId = req.query.driverId ? String(req.query.driverId) : null;
      const hwidHash = req.query.hwidHash ? String(req.query.hwidHash) : null;

      let rows: Array<{ id: string; image_path: string | null }> = [];
      if (scope === 'all') {
        rows = db.prepare('SELECT id, image_path FROM offers').all() as Array<{
          id: string;
          image_path: string | null;
        }>;
        for (const r of rows) deleteOfferImageFile(r.image_path);
        db.prepare('DELETE FROM offers').run();
      } else if (hwidHash) {
        rows = db
          .prepare('SELECT id, image_path FROM offers WHERE hwid_hash = ?')
          .all(hwidHash) as Array<{ id: string; image_path: string | null }>;
        for (const r of rows) deleteOfferImageFile(r.image_path);
        db.prepare('DELETE FROM offers WHERE hwid_hash = ?').run(hwidHash);
      } else if (driverId) {
        rows = db
          .prepare('SELECT id, image_path FROM offers WHERE driver_id = ?')
          .all(driverId) as Array<{ id: string; image_path: string | null }>;
        for (const r of rows) deleteOfferImageFile(r.image_path);
        db.prepare('DELETE FROM offers WHERE driver_id = ?').run(driverId);
      } else {
        return res.status(400).json({ error: 'Informe scope=all, driverId ou hwidHash.' });
      }

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'offer.bulk_delete',
        meta: { scope: scope || (hwidHash ? 'device' : 'driver'), driverId, hwidHash, deletedCount: rows.length },
      });

      res.json({ ok: true, deletedCount: rows.length });
    }
  );

  app.delete(
    '/api/admin/offers/:id',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission((r) => canAccessSection(r, 'offers')),
    (req: AdminRequest, res) => {
      const row = db
        .prepare('SELECT id, driver_id, image_path FROM offers WHERE id = ?')
        .get(req.params.id) as
        | { id: string; driver_id: string; image_path: string | null }
        | undefined;
      if (!row) return res.status(404).json({ error: 'Print não encontrado.' });

      deleteOfferImageFile(row.image_path);
      db.prepare('DELETE FROM offers WHERE id = ?').run(row.id);

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'offer.delete',
        meta: { offerId: row.id, driverId: row.driver_id },
      });

      res.json({ ok: true });
    }
  );

  app.post(
    '/api/admin/offers/calc',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission((r) => canAccessSection(r, 'offers') && r !== 'support'),
    (req: AdminRequest, res) => {
      const custoPorKm = Math.max(0, Math.min(50, Number(req.body?.custo_por_km ?? 1.2)));
      const rkmMin = Math.max(0, Math.min(100, Number(req.body?.rkm_min ?? 1.8)));
      const rhMin = Math.max(0, Math.min(500, Number(req.body?.rh_min ?? 25.0)));
      const nowIso = new Date().toISOString();
      const actor = req.admin!.sub !== 'env-super' ? req.admin!.sub : null;

      const upsertCfg = db.prepare(
        `INSERT INTO app_config (key, value, updated_at, updated_by) VALUES (?, ?, ?, ?)
         ON CONFLICT(key) DO UPDATE SET value = excluded.value, updated_at = excluded.updated_at, updated_by = excluded.updated_by`
      );
      upsertCfg.run('default_custo_por_km', JSON.stringify(custoPorKm), nowIso, actor);
      upsertCfg.run('default_rkm_min', JSON.stringify(rkmMin), nowIso, actor);
      upsertCfg.run('default_rh_min', JSON.stringify(rhMin), nowIso, actor);

      const allOffers = db
        .prepare('SELECT id, fare_cents, pickup_km, drop_km, eta_min FROM offers')
        .all() as Array<{
        id: string;
        fare_cents: number;
        pickup_km: number | null;
        drop_km: number | null;
        eta_min: number | null;
      }>;
      const updateOffer = db.prepare('UPDATE offers SET calc = ? WHERE id = ?');
      for (const o of allOffers) {
        const recalculated = calculateProfitability({
          fareCents: o.fare_cents || 0,
          pickupKm: o.pickup_km,
          dropKm: o.drop_km,
          etaMin: o.eta_min,
          config: { custo_por_km: custoPorKm, rkm_min: rkmMin, rh_min: rhMin },
        });
        updateOffer.run(JSON.stringify(recalculated), o.id);
      }

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'offer.calc_params_update',
        meta: { custoPorKm, rkmMin, rhMin, recalculated: allOffers.length },
      });

      res.json({
        ok: true,
        calcParams: { custo_por_km: custoPorKm, rkm_min: rkmMin, rh_min: rhMin },
      });
    }
  );

  app.post(
    '/api/admin/offers/policy',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission((r) => canAccessSection(r, 'offers')),
    (req: AdminRequest, res) => {
      const retentionDays = bodyInt(req.body?.retentionDays, 7, 1, 365);
      const maxPerDevice = bodyInt(req.body?.maxPerDevice, 100, 5, 1000);
      const nowIso = new Date().toISOString();
      const actor = req.admin!.sub !== 'env-super' ? req.admin!.sub : null;

      db.prepare(
        `INSERT INTO app_config (key, value, updated_at, updated_by) VALUES ('retention_days', ?, ?, ?)
         ON CONFLICT(key) DO UPDATE SET value = excluded.value, updated_at = excluded.updated_at, updated_by = excluded.updated_by`
      ).run(JSON.stringify(retentionDays), nowIso, actor);
      db.prepare(
        `INSERT INTO app_config (key, value, updated_at, updated_by) VALUES ('max_per_device', ?, ?, ?)
         ON CONFLICT(key) DO UPDATE SET value = excluded.value, updated_at = excluded.updated_at, updated_by = excluded.updated_by`
      ).run(JSON.stringify(maxPerDevice), nowIso, actor);

      enforceOfferRetention(db);
      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'offer.policy_update',
        meta: { retentionDays, maxPerDevice },
      });

      res.json({ ok: true, retentionDays, maxPerDevice });
    }
  );

  // =========================================================================
  // DISPOSITIVOS E FLAGS (/api/admin/devices & /api/admin/capture-policy)
  // =========================================================================

  app.get(
    '/api/admin/devices',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'devices')),
    (req, res) => {
      const search = req.query.search ? `%${String(req.query.search).trim()}%` : null;
      const whereSql = search
        ? `WHERE (dev.device_code LIKE ? OR dev.hwid_hash LIKE ? OR d.full_name LIKE ? OR dev.label LIKE ? OR dev.manufacturer LIKE ? OR dev.model LIKE ? OR dev.license_key_prefix LIKE ?)`
        : '';
      const params = search ? [search, search, search, search, search, search, search] : [];

      const totalPlatformsCount = (
        db.prepare('SELECT COUNT(*) as c FROM platforms').get() as { c: number }
      ).c;

      const allSummary = db
        .prepare(
          `SELECT COUNT(*) as totalDevices,
                  SUM(CASE WHEN online = 1 THEN 1 ELSE 0 END) as onlineCount,
                  COUNT(DISTINCT COALESCE(license_key_prefix, driver_id)) as licensesInUse
           FROM devices`
        )
        .get() as { totalDevices: number; onlineCount: number; licensesInUse: number };

      const rawItems = db
        .prepare(
          `SELECT dev.*, d.full_name as driver_name, d.username as driver_username,
                  d.subscription_status as driver_status,
                  COALESCE(df.diagnostic_on, 0) as diagnostic_on,
                  COALESCE(df.robot_auto_accept, 1) as robot_auto_accept,
                  COALESCE(df.robot_hard_locked, 0) as robot_hard_locked
           FROM devices dev
           LEFT JOIN drivers d ON d.id = dev.driver_id
           LEFT JOIN device_flags df ON df.hwid_hash = dev.hwid_hash
           ${whereSql}
           ORDER BY dev.online DESC, dev.last_seen_at DESC`
        )
        .all(...params) as Array<Record<string, unknown>>;

      const items = rawItems.map((dev) => {
        const hwid = String(dev.hwid_hash || '');
        const driverId = dev.driver_id ? String(dev.driver_id) : null;
        const activePlatsCount = driverId
          ? (
              db
                .prepare(
                  `SELECT COUNT(DISTINCT platform_id) as c FROM (
                     SELECT platform_id FROM device_events WHERE hwid_hash = ? AND platform_id IS NOT NULL
                     UNION
                     SELECT platform_id FROM offers WHERE hwid_hash = ? AND platform_id IS NOT NULL AND platform_id != 'desconhecida'
                   )`
                )
                .get(hwid, hwid) as { c: number }
            ).c
          : 0;

        return {
          ...dev,
          active_platforms_count: Number(dev.online) ? Math.max(1, activePlatsCount) : activePlatsCount,
          total_platforms_count: totalPlatformsCount,
        };
      });

      res.json({
        summary: {
          onlineCount: allSummary.onlineCount || 0,
          totalDevices: allSummary.totalDevices || 0,
          licensesInUse: allSummary.licensesInUse || 0,
          displayedCount: items.length,
        },
        items,
      });
    }
  );

  app.get(
    '/api/admin/devices/:hwid/monitor',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'devices')),
    (req, res) => {
      const hwid = req.params.hwid;
      const dev = db
        .prepare(
          `SELECT dev.*, d.full_name as driver_name, d.username as driver_username,
                  d.subscription_status as driver_status, d.subscription_plan as driver_plan,
                  COALESCE(df.diagnostic_on, 0) as diagnostic_on,
                  COALESCE(df.robot_auto_accept, 1) as robot_auto_accept,
                  COALESCE(df.robot_hard_locked, 0) as robot_hard_locked
           FROM devices dev
           LEFT JOIN drivers d ON d.id = dev.driver_id
           LEFT JOIN device_flags df ON df.hwid_hash = dev.hwid_hash
           WHERE dev.hwid_hash = ?`
        )
        .get(hwid) as Record<string, unknown> | undefined;

      if (!dev) {
        return res.status(404).json({ error: 'Dispositivo não encontrado.' });
      }

      const driverId = dev.driver_id ? String(dev.driver_id) : null;
      const todayIso = new Date(Date.now() - 24 * 3600_000).toISOString();
      const weekIso = new Date(Date.now() - 7 * 86400_000).toISOString();
      const monthIso = new Date(Date.now() - 30 * 86400_000).toISOString();

      const eventAggToday = db
        .prepare(
          `SELECT COUNT(*) as seen,
                  SUM(CASE WHEN lower(decision) = 'accepted' THEN 1 ELSE 0 END) as accepted
           FROM device_events
           WHERE hwid_hash = ? AND created_at >= ?`
        )
        .get(hwid, todayIso) as { seen: number; accepted: number };

      const offerCountToday = (
        db
          .prepare('SELECT COUNT(*) as c FROM offers WHERE hwid_hash = ? AND captured_at >= ?')
          .get(hwid, todayIso) as { c: number }
      ).c;

      const recentActivity = db
        .prepare(
          `SELECT id, decision, platform_id, platform_name, fare_brl, created_at
           FROM device_events
           WHERE hwid_hash = ?
           ORDER BY created_at DESC
           LIMIT 25`
        )
        .all(hwid) as Array<{
        id: string;
        decision: string;
        platform_id: string | null;
        platform_name: string | null;
        fare_brl: number | null;
        created_at: string;
      }>;

      const allPlatforms = db
        .prepare('SELECT id, name, package_name, mode, active FROM platforms ORDER BY name ASC')
        .all() as Array<{ id: string; name: string; package_name: string; mode: string; active: number }>;

      const eventStatsByPlat = db
        .prepare(
          `SELECT platform_id,
                  COUNT(*) as vistas,
                  SUM(CASE WHEN lower(decision) = 'accepted' THEN 1 ELSE 0 END) as aceites
           FROM device_events
           WHERE hwid_hash = ? AND platform_id IS NOT NULL
           GROUP BY platform_id`
        )
        .all(hwid) as Array<{ platform_id: string; vistas: number; aceites: number }>;

      const rideStatsByPlat = driverId
        ? (db
            .prepare(
              `SELECT lower(platform) as plat_name,
                      COUNT(*) as vistas,
                      SUM(CASE WHEN COALESCE(status, 'aceita') = 'aceita' THEN 1 ELSE 0 END) as aceites
               FROM rides
               WHERE driver_id = ? AND COALESCE(is_duplicate, 0) = 0
               GROUP BY lower(platform)`
            )
            .all(driverId) as Array<{ plat_name: string; vistas: number; aceites: number }>)
        : [];

      const platformsOnDevice = allPlatforms.map((p) => {
        const ev = eventStatsByPlat.find((e) => e.platform_id === p.id);
        const rd = rideStatsByPlat.find((r) => r.plat_name === p.name.toLowerCase() || r.plat_name === p.id);
        const vistas = (ev?.vistas || 0) + (rd?.vistas || 0);
        const aceites = (ev?.aceites || 0) + (rd?.aceites || 0);
        return {
          id: p.id,
          name: p.name,
          active: Boolean(p.active) && (Boolean(dev.online) ? vistas > 0 || p.id === 'uber' : false),
          catalogActive: Boolean(p.active),
          vistas,
          aceites,
        };
      });

      const emptyStats = { amountBrl: 0, ridesCount: 0, distanceKm: 0 };
      let journeySummary = {
        today: { ...emptyStats },
        week: { ...emptyStats },
        month: { ...emptyStats },
        total: { ...emptyStats },
      };
      let activeJourney: Record<string, unknown> | null = null;
      let recentJourneys: Array<Record<string, unknown>> = [];
      let rides: Array<Record<string, unknown>> = [];

      if (driverId) {
        const aggPeriod = (sinceIso?: string) => {
          const row = db
            .prepare(
              sinceIso
                ? `SELECT COALESCE(SUM(gross_amount), 0) as amountBrl,
                          COUNT(*) as ridesCount,
                          COALESCE(SUM(distance_km), 0) as distanceKm
                   FROM rides WHERE driver_id = ? AND COALESCE(status, 'aceita') = 'aceita' AND COALESCE(is_duplicate, 0) = 0 AND captured_at >= ?`
                : `SELECT COALESCE(SUM(gross_amount), 0) as amountBrl,
                          COUNT(*) as ridesCount,
                          COALESCE(SUM(distance_km), 0) as distanceKm
                   FROM rides WHERE driver_id = ? AND COALESCE(status, 'aceita') = 'aceita' AND COALESCE(is_duplicate, 0) = 0`
            )
            .get(...(sinceIso ? [driverId, sinceIso] : [driverId])) as {
            amountBrl: number;
            ridesCount: number;
            distanceKm: number;
          };
          return {
            amountBrl: Number((row.amountBrl || 0).toFixed(2)),
            ridesCount: row.ridesCount || 0,
            distanceKm: Number((row.distanceKm || 0).toFixed(1)),
          };
        };

        journeySummary = {
          today: aggPeriod(todayIso),
          week: aggPeriod(weekIso),
          month: aggPeriod(monthIso),
          total: aggPeriod(),
        };

        const journeysRows = db
          .prepare('SELECT * FROM journeys WHERE driver_id = ? ORDER BY started_at DESC LIMIT 10')
          .all(driverId) as Array<Record<string, unknown>>;

        recentJourneys = journeysRows.map((j) => {
          const startMs = new Date(String(j.started_at)).getTime();
          const endMs = j.ended_at ? new Date(String(j.ended_at)).getTime() : Date.now();
          const durMin = Math.max(1, Math.round((endMs - startMs) / 60_000));
          const startedAtStr = String(j.started_at);
          const endedAtStr = j.ended_at ? String(j.ended_at) : null;
          const stats = db
            .prepare(
              `SELECT COUNT(*) as ridesCount, COALESCE(SUM(gross_amount), 0) as amountBrl
               FROM rides
               WHERE driver_id = ? AND captured_at >= ? AND (? IS NULL OR captured_at <= ?)
                 AND COALESCE(status, 'aceita') = 'aceita' AND COALESCE(is_duplicate, 0) = 0`
            )
            .get(driverId, startedAtStr, endedAtStr, endedAtStr) as {
            ridesCount: number;
            amountBrl: number;
          };
          const ratePerHour = durMin > 0 ? Number(((stats.amountBrl || 0) / (durMin / 60)).toFixed(2)) : 0;
          return {
            ...j,
            duration_min: durMin,
            rides_count: stats.ridesCount || 0,
            amount_brl: Number((stats.amountBrl || 0).toFixed(2)),
            rate_per_hour: ratePerHour,
          };
        });

        activeJourney = recentJourneys.find((j) => String(j.status).toUpperCase() === 'ACTIVE' && !j.ended_at) || null;

        rides = db
          .prepare(
            `SELECT id, local_id, platform, gross_amount, net_amount, distance_km, duration_min,
                    origin_text, destination_text, origin_neighborhood, destination_neighborhood,
                    COALESCE(status, 'aceita') as status, auto_accepted, captured_at
             FROM rides
             WHERE driver_id = ? AND COALESCE(status, 'aceita') = 'aceita' AND COALESCE(is_duplicate, 0) = 0
             ORDER BY captured_at DESC
             LIMIT 30`
          )
          .all(driverId) as Array<Record<string, unknown>>;
      }

      const offersCountAll = Math.max(
        (eventAggToday.seen || 0),
        offerCountToday,
        rides.filter((r) => String(r.captured_at || '') >= todayIso).length
      );
      const acceptsCountToday = Math.max(
        (eventAggToday.accepted || 0),
        rides.filter((r) => String(r.captured_at || '') >= todayIso && r.status === 'aceita').length
      );

      res.json({
        device: dev,
        automationHealth: {
          accessibilityOk: dev.accessibility_ok !== 0,
          overlayOk: dev.overlay_ok !== 0,
          isRooted: Boolean(dev.is_rooted),
          offersToday: offersCountAll,
          acceptsToday: acceptsCountToday,
        },
        location:
          dev.lat !== null && dev.lng !== null
            ? {
                lat: Number(dev.lat),
                lng: Number(dev.lng),
                updatedAt: dev.location_updated_at || dev.last_seen_at,
              }
            : null,
        platformsOnDevice,
        recentActivity,
        journeySummary,
        activeJourney,
        recentJourneys,
        rides,
      });
    }
  );

  app.delete(
    '/api/admin/devices/:hwid/history',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission((r) => canAccessSection(r, 'devices') && r !== 'support'),
    (req: AdminRequest, res) => {
      const hwid = req.params.hwid;
      const dev = db
        .prepare('SELECT id, driver_id FROM devices WHERE hwid_hash = ?')
        .get(hwid) as { id: string; driver_id: string | null } | undefined;
      if (!dev) return res.status(404).json({ error: 'Dispositivo não encontrado.' });

      db.prepare('DELETE FROM device_events WHERE hwid_hash = ?').run(hwid);
      if (dev.driver_id) {
        db.prepare('DELETE FROM rides WHERE driver_id = ?').run(dev.driver_id);
        db.prepare('DELETE FROM journeys WHERE driver_id = ?').run(dev.driver_id);
      }

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'device.history_clear',
        meta: { hwidHash: hwid, driverId: dev.driver_id },
      });

      res.json({ ok: true });
    }
  );

  app.post(
    '/api/admin/devices/:hwid/unbind',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission((r) => canAccessSection(r, 'devices') && r !== 'support'),
    (req: AdminRequest, res) => {
      const hwid = req.params.hwid;
      const dev = db
        .prepare('SELECT id, driver_id, device_code FROM devices WHERE hwid_hash = ?')
        .get(hwid) as { id: string; driver_id: string | null; device_code: string | null } | undefined;
      if (!dev) return res.status(404).json({ error: 'Dispositivo não encontrado.' });

      const nowIso = new Date().toISOString();
      const lics = db
        .prepare('SELECT id, bound_devices, status, revoked FROM licenses')
        .all() as Array<{ id: string; bound_devices: string; status: string; revoked: number }>;

      for (const lic of lics) {
        let bound: string[] = [];
        try {
          bound = JSON.parse(lic.bound_devices || '[]') as string[];
        } catch {
          bound = [];
        }
        if (bound.includes(hwid)) {
          const nextBound = bound.filter((x) => x !== hwid);
          const nextStatus =
            nextBound.length === 0 && !lic.revoked && lic.status === 'active'
              ? 'unused'
              : lic.status;
          db.prepare(
            `UPDATE licenses SET bound_devices = ?, status = ?, bound_at = CASE WHEN ? = 'unused' THEN NULL ELSE bound_at END, updated_at = ? WHERE id = ?`
          ).run(JSON.stringify(nextBound), nextStatus, nextStatus, nowIso, lic.id);
        }
      }

      db.prepare('DELETE FROM device_flags WHERE hwid_hash = ?').run(hwid);
      db.prepare('DELETE FROM device_events WHERE hwid_hash = ?').run(hwid);
      db.prepare('DELETE FROM devices WHERE hwid_hash = ?').run(hwid);

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'device.unbind',
        meta: { hwidHash: hwid, deviceCode: dev.device_code, driverId: dev.driver_id },
      });

      res.json({ ok: true });
    }
  );

  app.delete(
    '/api/admin/rides/:id',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission((r) => canAccessSection(r, 'devices') && r !== 'support'),
    (req: AdminRequest, res) => {
      const ride = db
        .prepare('SELECT id, driver_id, platform, gross_amount FROM rides WHERE id = ?')
        .get(req.params.id) as
        | { id: string; driver_id: string; platform: string | null; gross_amount: number | null }
        | undefined;
      if (!ride) return res.status(404).json({ error: 'Corrida não encontrada.' });

      db.prepare('DELETE FROM rides WHERE id = ?').run(ride.id);

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'ride.delete',
        meta: { rideId: ride.id, driverId: ride.driver_id, platform: ride.platform },
      });

      res.json({ ok: true });
    }
  );

  app.get(
    '/api/admin/devices/:hwid/flags',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'devices')),
    (req, res) => {
      const flags = db
        .prepare('SELECT * FROM device_flags WHERE hwid_hash = ?')
        .get(req.params.hwid) as
        | { diagnostic_on: number; robot_auto_accept: number; robot_hard_locked: number }
        | undefined;
      res.json({
        hwid_hash: req.params.hwid,
        diagnosticOn: Boolean(flags?.diagnostic_on),
        robotAutoAccept: flags ? Boolean(flags.robot_auto_accept) : true,
        robotHardLocked: Boolean(flags?.robot_hard_locked),
      });
    }
  );

  app.post(
    '/api/admin/devices/:hwid/flags',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission((r) => canAccessSection(r, 'devices')),
    (req: AdminRequest, res) => {
      const hwid = req.params.hwid;
      const current = db
        .prepare('SELECT * FROM device_flags WHERE hwid_hash = ?')
        .get(hwid) as
        | { diagnostic_on: number; robot_auto_accept: number; robot_hard_locked: number }
        | undefined;

      const diagnosticOn =
        req.body?.diagnosticOn !== undefined
          ? req.body.diagnosticOn
            ? 1
            : 0
          : current?.diagnostic_on ?? 0;
      const robotAutoAccept =
        req.body?.robotAutoAccept !== undefined
          ? req.body.robotAutoAccept
            ? 1
            : 0
          : current?.robot_auto_accept ?? 1;
      const robotHardLocked =
        req.body?.robotHardLocked !== undefined
          ? req.body.robotHardLocked
            ? 1
            : 0
          : current?.robot_hard_locked ?? 0;

      const nowIso = new Date().toISOString();
      db.prepare(
        `INSERT INTO device_flags (hwid_hash, diagnostic_on, robot_auto_accept, robot_hard_locked, updated_at, updated_by)
         VALUES (?, ?, ?, ?, ?, ?)
         ON CONFLICT(hwid_hash) DO UPDATE SET
           diagnostic_on = excluded.diagnostic_on,
           robot_auto_accept = excluded.robot_auto_accept,
           robot_hard_locked = excluded.robot_hard_locked,
           updated_at = excluded.updated_at,
           updated_by = excluded.updated_by`
      ).run(
        hwid,
        diagnosticOn,
        robotAutoAccept,
        robotHardLocked,
        nowIso,
        req.admin!.sub !== 'env-super' ? req.admin!.sub : null
      );

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'device.flags_update',
        flag: diagnosticOn ? 'DIAGNOSTIC_ON' : 'DIAGNOSTIC_OFF',
        meta: {
          hwidHash: hwid,
          diagnosticOn: Boolean(diagnosticOn),
          robotAutoAccept: Boolean(robotAutoAccept),
          robotHardLocked: Boolean(robotHardLocked),
        },
      });

      res.json({
        ok: true,
        hwid_hash: hwid,
        diagnosticOn: Boolean(diagnosticOn),
        robotAutoAccept: Boolean(robotAutoAccept),
        robotHardLocked: Boolean(robotHardLocked),
      });
    }
  );

  app.post(
    '/api/admin/capture-policy',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission((r) => canAccessSection(r, 'devices')),
    (req: AdminRequest, res) => {
      const driverId = req.body?.driverId ? String(req.body.driverId) : null;
      const authorized = Boolean(req.body?.screenCaptureAuthorized);
      const nowIso = new Date().toISOString();
      const actor = req.admin!.sub !== 'env-super' ? req.admin!.sub : null;

      if (driverId) {
        const devices = db
          .prepare('SELECT hwid_hash FROM devices WHERE driver_id = ?')
          .all(driverId) as Array<{ hwid_hash: string }>;
        for (const dev of devices) {
          db.prepare(
            `INSERT INTO device_flags (hwid_hash, diagnostic_on, robot_auto_accept, updated_at, updated_by)
             VALUES (?, ?, 1, ?, ?)
             ON CONFLICT(hwid_hash) DO UPDATE SET diagnostic_on = excluded.diagnostic_on, updated_at = excluded.updated_at, updated_by = excluded.updated_by`
          ).run(dev.hwid_hash, authorized ? 1 : 0, nowIso, actor);
        }
      } else {
        db.prepare(
          `UPDATE device_flags SET diagnostic_on = ?, updated_at = ?, updated_by = ?`
        ).run(authorized ? 1 : 0, nowIso, actor);
      }

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'capture_policy.update',
        meta: { driverId, screenCaptureAuthorized: authorized },
      });

      res.json({ ok: true, driverId, screenCaptureAuthorized: authorized });
    }
  );

  // =========================================================================
  // CONFIG DO APP & OTA RELEASES (/api/admin/config & /api/admin/releases)
  // =========================================================================

  app.get(
    '/api/admin/config',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'app-config')),
    (_req, res) => {
      const config = getAppConfigMap(db);
      const mapRelease = (release: { version: number; changelog: string | null }) => ({
        ...release,
        version_name:
          inferVersionNameFromChangelog(release.changelog) ?? formatAppVersion(release.version),
      });
      const releases = (
        db.prepare('SELECT * FROM app_releases ORDER BY version DESC').all() as Array<{
          version: number;
          changelog: string | null;
        }>
      ).map(mapRelease);
      // Canal DEV ao lado do final: o admin enxerga os dois aplicativos.
      const devReleases = (
        db.prepare('SELECT * FROM app_releases_dev ORDER BY version DESC').all() as Array<{
          version: number;
          changelog: string | null;
        }>
      ).map(mapRelease);
      res.json({ config, releases, devReleases });
    }
  );

  app.post(
    '/api/admin/config',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission((r) => canAccessSection(r, 'app-config')),
    (req: AdminRequest, res) => {
      const allowedKeys = [
        'maintenance_mode',
        'maintenance_message',
        'force_update_version',
        'update_download_url',
        'update_page_url',
        'min_allowed_fare',
        'max_allowed_fare',
        'version_blocked',
        'dialog_message',
        'dialog_button_text',
        'default_custo_por_km',
        'default_rkm_min',
        'default_rh_min',
        'retention_days',
        'max_per_device',
      ];
      const nowIso = new Date().toISOString();
      const actor = req.admin!.sub !== 'env-super' ? req.admin!.sub : null;

      const stmt = db.prepare(
        `INSERT INTO app_config (key, value, updated_at, updated_by)
         VALUES (?, ?, ?, ?)
         ON CONFLICT(key) DO UPDATE SET value = excluded.value, updated_at = excluded.updated_at, updated_by = excluded.updated_by`
      );

      const updatedKeys: string[] = [];
      for (const k of allowedKeys) {
        if (req.body?.[k] !== undefined) {
          stmt.run(k, JSON.stringify(req.body[k]), nowIso, actor);
          updatedKeys.push(k);
        }
      }

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'config.update',
        meta: { updatedKeys, config: req.body },
      });

      res.json({ ok: true, config: getAppConfigMap(db) });
    }
  );

  app.post(
    '/api/admin/releases',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission((r) => canAccessSection(r, 'app-config')),
    asyncHandler<AdminRequest>(async (req, res) => {
      const version = Number(req.body?.version);
      const fileName = String(req.body?.fileName || `RodaNorte-${version}.apk`).replace(
        /[^a-zA-Z0-9._-]/g,
        ''
      );
      const changelog = String(req.body?.changelog || '').trim();
      const mandatory = req.body?.mandatory ? 1 : 0;
      const apkBase64 = req.body?.apkBase64 ? String(req.body.apkBase64) : '';

      if (!Number.isInteger(version) || version < 1) {
        return res.status(400).json({ error: 'versionCode inteiro positivo obrigatório.' });
      }

      // Sem o APK a release quebraria o download (foi o que aconteceu na 209:
      // um registro de 18 MB que nao existia e o /latest.apk respondia 404).
      if (!apkBase64) {
        return res.status(400).json({
          error: 'Envie o arquivo APK. Não é permitido publicar só os metadados.',
        });
      }

      let sizeBytes = Number(req.body?.sizeBytes || 0);
      let sha256 = req.body?.sha256 ? String(req.body.sha256).trim() : '';
      let apkPersisted = false;

      if (apkBase64) {
        const cleanB64 = apkBase64.replace(/^data:[^;]+;base64,/, '');
        const buf = Buffer.from(cleanB64, 'base64');
        if (!isApkBuffer(buf)) {
          return res.status(400).json({
            error: 'APK_INVÁLIDO',
            message: 'O arquivo enviado não é um APK válido (assinatura ZIP/PK ausente).',
          });
        }
        sizeBytes = buf.length;
        sha256 = crypto.createHash('sha256').update(buf).digest('hex');
        const dest = path.resolve(UPLOADS_RELEASES_DIR, fileName);
        if (!dest.startsWith(UPLOADS_RELEASES_DIR + path.sep)) {
          return res.status(400).json({ error: 'Nome de arquivo inválido.' });
        }
        fs.mkdirSync(UPLOADS_RELEASES_DIR, { recursive: true });
        fs.writeFileSync(dest, buf);
        // Persiste tambem no Postgres, para o APK sobreviver aos restarts
        // quando o disco local e efemero.
        const savedApk = await saveReleaseApk({ fileName, version, sizeBytes, sha256, data: buf });
        if (!savedApk.ok && savedApk.reason === 'error') {
          fs.rmSync(dest, { force: true });
          logError('release.apk_persist_failed', {
            requestId: req.requestId,
            version,
            fileName,
            error: savedApk.error,
          });
          return res.status(502).json({
            error: 'APK_PERSIST_FAILED',
            message:
              'O APK foi recebido, mas não pôde ser persistido no armazenamento remoto. ' +
              'Nada foi publicado; tente novamente.',
          });
        }
        apkPersisted = savedApk.ok;
      } else if (!sha256) {
        sha256 = crypto.createHash('sha256').update(`${fileName}:${version}`).digest('hex');
      }

      const nowIso = new Date().toISOString();
      db.prepare(
        `INSERT INTO app_releases (version, file_name, size_bytes, sha256, changelog, mandatory, published_at)
         VALUES (?, ?, ?, ?, ?, ?, ?)
         ON CONFLICT(version) DO UPDATE SET
           file_name = excluded.file_name,
           size_bytes = excluded.size_bytes,
           sha256 = excluded.sha256,
           changelog = excluded.changelog,
           mandatory = excluded.mandatory,
           published_at = excluded.published_at`
      ).run(version, fileName, sizeBytes || 18432000, sha256, changelog, mandatory, nowIso);

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'release.publish',
        meta: { version, fileName, mandatory: Boolean(mandatory), sha256 },
      });

      const saved = db.prepare('SELECT * FROM app_releases WHERE version = ?').get(version) as
        | Record<string, unknown>
        | undefined;
      // Garante o snapshot imediato: sem isso um restart logo apos o publish
      // restaura um backup antigo e a release some (aconteceu com a 2.4.0).
      const snapshot = await persistSnapshotForCriticalOp(db);
      if (isBackupEnabled() && !snapshot.ok) {
        logError('release.snapshot_failed', {
          requestId: req.requestId,
          version,
          fileName,
          reason: snapshot.reason,
          error: snapshot.ok ? undefined : snapshot.error,
        });
        return res.status(503).json({
          error: 'SNAPSHOT_NAO_CONFIRMADO',
          message:
            'A release foi gravada no banco local, mas o snapshot remoto não foi confirmado. ' +
            'Publique novamente para garantir que ela sobreviva a um restart.',
          version,
          persisted: false,
        });
      }

      return res.status(201).json({
        ...(saved || {}),
        persisted: isBackupEnabled() ? snapshot.ok : 'local',
        apkPersisted,
      });
    })
  );

  // Remove uma release publicada por engano (volta a servir a anterior).
  app.delete(
    '/api/admin/releases/:version',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(canManageAdmins),
    (req: AdminRequest, res) => {
      const version = Number(req.params.version);
      if (!Number.isInteger(version) || version < 1) {
        return res.status(400).json({ error: 'versionCode inválido.' });
      }
      const row = db.prepare('SELECT file_name FROM app_releases WHERE version = ?').get(version) as
        | { file_name: string }
        | undefined;
      if (!row) return res.status(404).json({ error: 'Release não encontrada.' });

      db.prepare('DELETE FROM app_releases WHERE version = ?').run(version);
      const filePath = path.resolve(UPLOADS_RELEASES_DIR, row.file_name);
      if (filePath.startsWith(UPLOADS_RELEASES_DIR + path.sep)) {
        fs.rmSync(filePath, { force: true });
      }

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'release.delete',
        meta: { version, fileName: row.file_name },
      });

      res.json({ ok: true, version });
    }
  );

  // Zona de perigo: zera os dados operacionais (mantem plataformas, config e
  // releases OTA). Exige confirmacao explicita "ZERAR".
  app.post(
    '/api/admin/maintenance/reset-data',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(canManageAdmins),
    asyncHandler<AdminRequest>(async (req, res) => {
      const confirm = String(req.body?.confirm || '').trim().toUpperCase();
      if (confirm !== 'ZERAR') {
        return res.status(400).json({
          error: 'Confirmação inválida. Envie confirm = "ZERAR".',
        });
      }

      const tables = [
        'refresh_tokens',
        'notifications',
        'mural_posts',
        'panel_logs',
        'device_flags',
        'fuelings',
        'journeys',
        'rides',
        'offers',
        'device_events',
        'captures',
        'devices',
        'licenses',
        'affiliates',
        'drivers',
        'admins',
      ];

      const cleared: Record<string, number> = {};
      const skipped: string[] = [];

      try {
        // Fora da transação: PRAGMA foreign_keys é no-op dentro de BEGIN.
        db.exec('PRAGMA foreign_keys = OFF;');
        db.exec('BEGIN IMMEDIATE;');
        for (const table of tables) {
          // Nome vem de lista fixa; a checagem evita confundir "tabela
          // opcional ausente" com erro real (I/O, disco cheio, lock).
          const exists = db
            .prepare("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?")
            .get(table);
          if (!exists) {
            skipped.push(table);
            continue;
          }
          const row = db.prepare(`SELECT COUNT(*) as c FROM "${table}"`).get() as {
            c: number;
          };
          cleared[table] = row.c;
          db.exec(`DELETE FROM "${table}";`);
        }
        db.exec('COMMIT;');
      } catch (err) {
        try {
          db.exec('ROLLBACK;');
        } catch {
          // transação pode não ter começado
        }
        const message = err instanceof Error ? err.message : String(err);
        logError('maintenance.reset_failed', {
          requestId: req.requestId,
          errorName: err instanceof Error ? err.name : 'UnknownError',
          errorMessage: message,
        });
        return res.status(500).json({ error: 'Falha ao zerar os dados do painel.' });
      } finally {
        try {
          db.exec('PRAGMA foreign_keys = ON;');
        } catch {
          // ignore
        }
      }

      // Persiste imediatamente para o reset sobreviver a um restart.
      const snapshot = await persistSnapshotForCriticalOp(db);

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'maintenance.reset',
        meta: {
          cleared,
          skipped,
          kept: ['platforms', 'app_config', 'app_releases'],
          snapshot: snapshot.ok ? 'ok' : snapshot.reason,
        },
      });

      if (isBackupEnabled() && !snapshot.ok) {
        logError('maintenance.reset_snapshot_failed', {
          requestId: req.requestId,
          reason: snapshot.reason,
          error: snapshot.ok ? undefined : snapshot.error,
        });
        return res.status(503).json({
          error: 'SNAPSHOT_NAO_CONFIRMADO',
          message:
            'Os dados foram zerados, mas o snapshot remoto não foi confirmado. ' +
            'Tente novamente para garantir que o reset sobreviva a um restart.',
          cleared,
          persisted: false,
        });
      }

      return res.json({
        ok: true,
        cleared,
        skipped,
        kept: ['platforms', 'app_config', 'app_releases'],
        persisted: isBackupEnabled() ? snapshot.ok : 'local',
      });
    })
  );

  // =========================================================================
  // MURAL & NOTIFICAÇÕES (/api/admin/mural & /api/admin/notifications)
  // =========================================================================

  app.get(
    '/api/admin/mural',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'mural')),
    (_req, res) => {
      const posts = db
        .prepare('SELECT * FROM mural_posts ORDER BY published_at DESC LIMIT 50')
        .all();
      const notifications = db
        .prepare(
          `SELECT n.*, d.full_name as driver_name
           FROM notifications n
           LEFT JOIN drivers d ON d.id = n.driver_id
           ORDER BY n.created_at DESC LIMIT 50`
        )
        .all();
      res.json({ posts, notifications });
    }
  );

  app.post(
    '/api/admin/mural',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission((r) => canAccessSection(r, 'mural')),
    (req: AdminRequest, res) => {
      const title = String(req.body?.title || '').trim();
      const content = String(req.body?.content || '').trim();
      const priority = ['NORMAL', 'ALTA', 'URGENTE'].includes(String(req.body?.priority))
        ? String(req.body.priority)
        : 'NORMAL';
      if (!title || !content) {
        return res.status(400).json({ error: 'Título e conteúdo são obrigatórios.' });
      }
      const id = crypto.randomUUID();
      const nowIso = new Date().toISOString();
      db.prepare(
        `INSERT INTO mural_posts (id, author_name, author_role, title, content, priority, published_at)
         VALUES (?, ?, ?, ?, ?, ?, ?)`
      ).run(id, req.admin!.username, req.admin!.role, title, content, priority, nowIso);

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'mural.publish',
        meta: { postId: id, title, priority },
      });

      res.status(201).json(db.prepare('SELECT * FROM mural_posts WHERE id = ?').get(id));
    }
  );

  app.post(
    '/api/admin/notifications',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission((r) => canAccessSection(r, 'mural')),
    (req: AdminRequest, res) => {
      const driverId = req.body?.driverId ? String(req.body.driverId) : null;
      const title = String(req.body?.title || '').trim();
      const body = String(req.body?.body || '').trim();
      const category = String(req.body?.category || 'SISTEMA').trim();

      if (!title || !body) {
        return res.status(400).json({ error: 'Título e mensagem são obrigatórios.' });
      }

      const nowIso = new Date().toISOString();
      const stmt = db.prepare(
        `INSERT INTO notifications (id, driver_id, title, body, category, is_read, created_at)
         VALUES (?, ?, ?, ?, ?, 0, ?)`
      );

      let sentCount = 0;
      if (driverId) {
        stmt.run(crypto.randomUUID(), driverId, title, body, category, nowIso);
        sentCount = 1;
      } else {
        const drivers = db
          .prepare('SELECT id FROM drivers WHERE active = 1')
          .all() as Array<{ id: string }>;
        for (const d of drivers) {
          stmt.run(crypto.randomUUID(), d.id, title, body, category, nowIso);
          sentCount++;
        }
      }

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'notification.send',
        meta: { driverId: driverId || 'BROADCAST', sentCount, title },
      });

      res.status(201).json({ ok: true, sentCount });
    }
  );

  // =========================================================================
  // FINANCEIRO & AFILIADOS (/api/admin/financeiro & /api/admin/affiliates)
  // =========================================================================

  app.get(
    '/api/admin/financeiro',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'financeiro')),
    (_req, res) => {
      const summary = db
        .prepare(
          `SELECT COUNT(*) as totalLicenses,
                  SUM(CASE WHEN revoked = 0 THEN 1 ELSE 0 END) as validSales,
                  COALESCE(SUM(CASE WHEN revoked = 0 THEN COALESCE(discounted_price_brl, price_brl, 0) ELSE 0 END), 0) as totalRevenueBrl,
                  COALESCE(SUM(CASE WHEN revoked = 0 THEN price_brl ELSE 0 END), 0) as grossListBrl
           FROM licenses`
        )
        .get() as Record<string, number>;

      const byPlan = db
        .prepare(
          `SELECT plan,
                  COUNT(*) as qty,
                  COALESCE(SUM(CASE WHEN revoked = 0 THEN COALESCE(discounted_price_brl, price_brl, 0) ELSE 0 END), 0) as revenue_brl
           FROM licenses
           GROUP BY plan
           ORDER BY revenue_brl DESC`
        )
        .all();

      const affiliates = db
        .prepare(
          `SELECT af.*,
                  COUNT(l.id) as sales_count,
                  COALESCE(SUM(CASE WHEN l.revoked = 0 THEN COALESCE(l.discounted_price_brl, l.price_brl, 0) ELSE 0 END), 0) as gross_sales_brl
           FROM affiliates af
           LEFT JOIN licenses l ON l.affiliate_id = af.id
           GROUP BY af.id
           ORDER BY gross_sales_brl DESC`
        )
        .all() as Array<Record<string, unknown>>;

      const enrichedAffiliates = affiliates.map((a) => ({
        ...a,
        commission_brl: Number(
          (((Number(a.gross_sales_brl) || 0) * (Number(a.commission_pct) || 0)) / 100).toFixed(2)
        ),
      }));

      const recentSales = db
        .prepare(
          `SELECT l.id, l.key_prefix, l.plan, l.status, l.client_name, l.price_brl, l.discounted_price_brl, l.created_at, af.name as affiliate_name
           FROM licenses l
           LEFT JOIN affiliates af ON af.id = l.affiliate_id
           ORDER BY l.created_at DESC LIMIT 30`
        )
        .all();

      res.json({ summary, byPlan, affiliates: enrichedAffiliates, recentSales });
    }
  );

  app.get(
    '/api/admin/affiliates',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'financeiro') || canManageLicenses(r)),
    (_req, res) => {
      const items = db.prepare('SELECT * FROM affiliates ORDER BY name ASC').all();
      res.json({ items });
    }
  );

  // =========================================================================
  // EQUIPE ADMINISTRATIVA (/api/admin/admins) — apenas super
  // =========================================================================

  app.get(
    '/api/admin/admins',
    requireAdmin,
    requireAdminPermission(canManageAdmins),
    (_req, res) => {
      const items = db
        .prepare('SELECT id, username, email, role, active, created_at FROM admins ORDER BY created_at DESC')
        .all();
      res.json({ items });
    }
  );

  app.post(
    '/api/admin/admins',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(canManageAdmins),
    (req: AdminRequest, res) => {
      const username = String(req.body?.username || '').trim().toLowerCase();
      const email = req.body?.email ? String(req.body.email).trim().toLowerCase() : null;
      const password = String(req.body?.password || '');
      const role = String(req.body?.role || 'admin') as AdminRole;

      const validRoles: AdminRole[] = [
        'super',
        'admin',
        'operator',
        'finance',
        'support',
        'whitelabel',
      ];
      if (!username || password.length < 6 || !validRoles.includes(role)) {
        return res.status(400).json({ error: 'Dados de administrador inválidos.' });
      }

      const id = crypto.randomUUID();
      const nowIso = new Date().toISOString();
      try {
        db.prepare(
          `INSERT INTO admins (id, username, email, password_hash, role, active, created_by, created_at)
           VALUES (?, ?, ?, ?, ?, 1, ?, ?)`
        ).run(
          id,
          username,
          email,
          hashPassword(password),
          role,
          req.admin!.sub !== 'env-super' ? req.admin!.sub : null,
          nowIso
        );
      } catch (err: unknown) {
        const msg = err instanceof Error ? err.message : '';
        if (msg.includes('UNIQUE')) {
          return res.status(409).json({ error: 'Nome de usuário já existe.' });
        }
        logError('admin.create_failed', {
          requestId: req.requestId,
          username,
          errorName: err instanceof Error ? err.name : 'UnknownError',
          errorMessage: msg,
        });
        return res.status(500).json({ error: 'Falha ao criar administrador.' });
      }

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'admin.create',
        meta: { adminId: id, username, role },
      });

      res.status(201).json({ id, username, email, role, active: 1, created_at: nowIso });
    }
  );

  app.patch(
    '/api/admin/admins/:id',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(canManageAdmins),
    (req: AdminRequest, res) => {
      const id = req.params.id;
      const row = db.prepare('SELECT id, username, role, active FROM admins WHERE id = ?').get(id) as
        | { id: string; username: string; role: AdminRole; active: number }
        | undefined;
      if (!row) return res.status(404).json({ error: 'Administrador não encontrado.' });

      const nextActive = req.body?.active !== undefined ? (req.body.active ? 1 : 0) : row.active;
      const nextRole = req.body?.role ? String(req.body.role) : row.role;
      db.prepare('UPDATE admins SET active = ?, role = ? WHERE id = ?').run(nextActive, nextRole, id);

      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'admin.update',
        meta: { targetId: id, username: row.username, active: Boolean(nextActive), role: nextRole },
      });

      res.json({ ok: true });
    }
  );

  // =========================================================================
  // AUDITORIA (/api/admin/logs)
  // =========================================================================

  app.get(
    '/api/admin/logs',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'logs')),
    (req, res) => {
      const rawPage = Number(req.query.page || 1);
      const rawPageSize = Number(req.query.pageSize || 25);
      const page = Number.isFinite(rawPage) && rawPage >= 1 ? Math.floor(rawPage) : 1;
      const pageSize = Number.isFinite(rawPageSize)
        ? Math.min(100, Math.max(1, Math.floor(rawPageSize)))
        : 25;
      const offset = (page - 1) * pageSize;

      const where: string[] = ['1=1'];
      const params: Array<string | number> = [];

      if (req.query.actor) {
        where.push('actor_name LIKE ?');
        params.push(`%${String(req.query.actor).trim()}%`);
      }
      if (req.query.action) {
        where.push('action LIKE ?');
        params.push(`%${String(req.query.action).trim()}%`);
      }
      if (req.query.from) {
        const tsFrom = new Date(String(req.query.from)).getTime();
        if (Number.isFinite(tsFrom)) {
          where.push('ts >= ?');
          params.push(tsFrom);
        }
      }
      if (req.query.to) {
        const tsTo = new Date(String(req.query.to)).getTime() + 86400_000;
        if (Number.isFinite(tsTo)) {
          where.push('ts <= ?');
          params.push(tsTo);
        }
      }

      const whereSql = where.join(' AND ');
      const total = (
        db.prepare(`SELECT COUNT(*) as c FROM panel_logs WHERE ${whereSql}`).get(...params) as {
          c: number;
        }
      ).c;

      const items = db
        .prepare(
          `SELECT * FROM panel_logs WHERE ${whereSql} ORDER BY ts DESC LIMIT ? OFFSET ?`
        )
        .all(...params, pageSize, offset);

      res.json({ items, total, page, pageSize });
    }
  );

  // -------------------------------------------------------------------------
  // LOGS DE SERVIDOR (runtime): leitura dos arquivos JSONL de data/logs.
  // Complementa a auditoria do banco (panel_logs), que registra mutações.
  // -------------------------------------------------------------------------
  app.get(
    '/api/admin/logs/server',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'logs')),
    (req: AdminRequest, res) => {
      const rawLevel = String(req.query.level || 'all').toLowerCase();
      const level: LogLevel | 'all' =
        rawLevel === 'error' || rawLevel === 'warn' || rawLevel === 'info' ? rawLevel : 'all';
      const result = readRecentLogs({
        level,
        limit: Number(req.query.limit || 200),
        sinceMinutes: Number(req.query.sinceMinutes || 24 * 60),
        text: String(req.query.q || ''),
      });
      res.json({
        ...result,
        generatedAt: new Date().toISOString(),
        retentionDays: retentionDays(),
      });
    }
  );

  // =========================================================================
  // ANDROID APP ENDPOINTS (/api/v1/*)
  // =========================================================================

  app.get('/api/v1/health', (_req, res) => {
    res.json({
      status: 'ok',
      service: 'rodapro-2-api',
      timestamp: new Date().toISOString(),
    });
  });

  app.get('/api/v1/public-key', (_req, res) => {
    const { publicKeyPem } = getEd25519Keys();
    res.json({ algorithm: 'Ed25519', publicKeyPem });
  });

  app.post('/api/v1/auth/login', v1Limiter, authLimiter, (req, res) => {
    const identifier = cleanText(req.body?.identifier, 254).toLowerCase();
    const password = String(req.body?.password || '');
    const hwidRaw = String(req.body?.hwid || req.body?.hwidHash || '').trim();
    const hwidHash = hwidRaw ? (hwidRaw.length === 64 ? hwidRaw : sha256Hex(hwidRaw)) : '';
    const deviceCode = req.body?.deviceCode ? cleanText(req.body.deviceCode, 120) : null;
    const appVersion = req.body?.appVersion ? cleanText(req.body.appVersion, 32) : '2.0.4';

    if (!identifier || !password) {
      return res.status(400).json({ error: 'Identificador e senha obrigatórios.' });
    }
    if (!hwidRaw) {
      return res.status(400).json({
        error: 'HWID_REQUIRED',
        message: 'Identificador do aparelho (HWID) obrigatório.',
      });
    }

    // Bloqueio por força bruta: 5 falhas em 15 min travam o identificador+IP.
    const lockKey = authFailureKey(identifier, req);
    const lockMs = authLockRemainingMs(lockKey);
    if (lockMs > 0) {
      return res.status(429).json({
        error: `Muitas tentativas de login. Tente novamente em ${Math.ceil(lockMs / 1000)}s.`,
      });
    }

    // ---------------------------------------------------------------------
    // Master do painel: admin 'super' (ou passcode de ambiente admin/super)
    // entra no app em qualquer celular só com usuário/senha — sem chave
    // RA-... e sem vínculo de aparelho. Reaproveita as FKs atuais criando/
    // atualizando uma linha-espelho em drivers (role='MASTER', id=id do
    // admin); nenhum registro em devices é criado para o master.
    // ---------------------------------------------------------------------
    {
      const requestedPortal = String(req.body?.portalType || '').trim().toUpperCase();
      const masterRow = db
        .prepare(
          `SELECT id, username, email, password_hash, role FROM admins
           WHERE (lower(username) = ? OR lower(email) = ?) AND role IN ('super','admin') AND active = 1`
        )
        .get(identifier, identifier) as
        | { id: string; username: string; email: string | null; password_hash: string; role: string }
        | undefined;
      const envPasscode = (process.env.ADMIN_PASSCODE || '').trim();
      // Mesma precedência do /api/admin/login: passcode de ambiente vence
      // qualquer super homônimo no banco quando usuário é admin/super.
      const isEnvMaster =
        envPasscode.length > 0 &&
        (identifier === 'admin' || identifier === 'super') &&
        crypto.timingSafeEqual(
          crypto.createHash('sha256').update(password).digest(),
          crypto.createHash('sha256').update(envPasscode).digest()
        );

      const master = isEnvMaster
        ? { id: 'env-super', username: identifier, email: null, password_hash: '', role: 'super' }
        : masterRow
          ? verifyPassword(password, masterRow.password_hash)
            ? masterRow
            : null
          : undefined;

      if (master === null) {
        // Credencial master conhecida mas senha errada: nunca cai p/ motorista.
        const remaining = recordAuthFailure(lockKey);
        console.warn(
          `[security] falha de login master user=${identifier} ip=${clientIp(req)} restam=${remaining}`
        );
        logAuditEvent(db, {
          actorId: 'anonymous',
          actorName: identifier,
          actorRole: 'anonymous',
          action: 'master.login_failed',
          flag: 'SECURITY',
          meta: { ip: clientIp(req), remaining },
        });
        return res.status(401).json({ error: 'Credenciais de motorista inválidas.' });
      }

      if (master) {
        clearAuthFailures(lockKey);
        const nowIso = new Date().toISOString();
        const masterEmail = master.email || `master-${master.id}@rodanorte.local`;
        const masterName = `${master.username} (Master)`;
        try {
          // Username interno estável/único por identidade: masters homônimos
          // (ex.: env-super e o admin 'super' do banco) nunca disputam o mesmo
          // username — sem apagar espelho alheio nem logout em cascata. O nome
          // de exibição/resposta continua o do master. Motoristas reais
          // (colisão de username/email) continuam protegidos pelo 409 abaixo.
          const mirrorUsername = `master-${master.id}`;
          db.prepare(
            `INSERT INTO drivers (id, full_name, username, email, password_hash, role, subscription_plan, subscription_status, active, last_seen_at, created_at)
             VALUES (?, ?, ?, ?, ?, 'MASTER', 'Master', 'Ativo', 1, ?, ?)
             ON CONFLICT(id) DO UPDATE SET
               full_name = excluded.full_name,
               username = excluded.username,
               email = excluded.email,
               password_hash = excluded.password_hash,
               role = 'MASTER',
               subscription_plan = 'Master',
               subscription_status = 'Ativo',
               active = 1,
               last_seen_at = excluded.last_seen_at`
          ).run(master.id, masterName, mirrorUsername, masterEmail, master.password_hash, nowIso, nowIso);
        } catch (err) {
          // Colisão de username/email com motorista real de outro id: não sequestra a conta.
          console.warn(`[security] espelho master falhou user=${identifier}: ${String(err)}`);
          return res.status(409).json({ error: 'Credencial master em conflito com um motorista. Renomeie um dos dois no painel.' });
        }
        db.prepare(
          `INSERT INTO device_flags (hwid_hash, diagnostic_on, robot_auto_accept, robot_hard_locked, updated_at)
           VALUES (?, 0, 1, 0, ?) ON CONFLICT(hwid_hash) DO NOTHING`
        ).run(hwidHash, nowIso);

        const accessToken = signAppTokenEd25519({ sub: master.id, hwid: hwidHash, portalType: 'DRIVER' });
        const refreshRaw = crypto.randomBytes(32).toString('hex');
        db.prepare(
          `INSERT INTO refresh_tokens (id, driver_id, token_hash, hwid_hash, expires_at, revoked, created_at)
           VALUES (?, ?, ?, ?, ?, 0, ?)`
        ).run(
          crypto.randomUUID(),
          master.id,
          sha256Hex(refreshRaw),
          hwidHash,
          new Date(Date.now() + 30 * 86400 * 1000).toISOString(),
          nowIso
        );
        const captureFlag = db
          .prepare('SELECT diagnostic_on FROM device_flags WHERE hwid_hash = ?')
          .get(hwidHash) as { diagnostic_on: number } | undefined;
        logAuditEvent(db, {
          actorId: master.id,
          actorName: master.username,
          actorRole: 'super',
          action: 'master.login_app',
          flag: 'SECURITY',
          meta: { ip: clientIp(req), hwidHash: hwidHash.slice(0, 12) },
        });
        const masterRobotPolicy = resolveRobotPolicy(db, {
          driverId: master.id,
          hwid: hwidHash,
          isAdmin: true,
        });
        const appRole = requestedPortal === 'DRIVER' ? 'DRIVER' : 'ADMIN';
        return res.json({
          accessToken,
          refreshToken: refreshRaw,
          tokenType: 'Bearer',
          expiresIn: 3600,
          driver: {
            id: master.id,
            fullName: masterName,
            username: master.username,
            email: masterEmail,
            phone: null,
            city: 'Ji-Paraná - RO',
            subscriptionPlan: 'Master',
            subscriptionStatus: 'Ativo',
            role: appRole,
            robotEnabled: true,
            robotUnlocked: true,
            effectiveRobotDelayMs: 0,
            screenCaptureAuthorized: Boolean(captureFlag?.diagnostic_on),
            printsEnabled: false,
          },
          role: appRole === 'ADMIN' ? 'admin' : 'driver',
          robotPolicy: masterRobotPolicy,
          robotUnlocked: true,
          effectiveRobotDelayMs: 0,
          license: null,
          printsEnabled: false,
        });
      }
    }

    const driver = db
      .prepare(
        `SELECT id, full_name, username, email, phone, city, password_hash, role, subscription_plan, subscription_status, active
         FROM drivers WHERE lower(username) = ? OR lower(email) = ?`
      )
      .get(identifier, identifier) as
      | {
          id: string;
          full_name: string;
          username: string;
          email: string;
          phone: string | null;
          city: string | null;
          password_hash: string;
          role: string;
          subscription_plan: string;
          subscription_status: string;
          active: number;
        }
      | undefined;

    if (!driver || !driver.active || !verifyPassword(password, driver.password_hash)) {
      const remaining = recordAuthFailure(lockKey);
      console.warn(
        `[security] falha de login motorista user=${identifier} ip=${clientIp(req)} restam=${remaining}`
      );
      logAuditEvent(db, {
        actorId: 'anonymous',
        actorName: identifier,
        actorRole: 'anonymous',
        action: 'driver.login_failed',
        flag: 'SECURITY',
        meta: {
          ip: clientIp(req),
          userAgent: String(req.headers['user-agent'] || '').slice(0, 180),
          remaining,
        },
      });
      return res.status(401).json({ error: 'Credenciais de motorista inválidas.' });
    }
    clearAuthFailures(lockKey);
    if (driver.subscription_status === 'Suspenso') {
      return res.status(403).json({ error: 'Conta suspensa. Contate o suporte RodaNorte.' });
    }

    const nowIso = new Date().toISOString();
    const nowSec = Math.floor(Date.now() / 1000);
    db.prepare('UPDATE drivers SET last_seen_at = ? WHERE id = ?').run(nowIso, driver.id);

    // -------------------------------------------------------------------------
    // Uma conta = um aparelho. Se a conta já tem outro celular ativo vinculado,
    // o login neste novo aparelho é recusado. A troca só acontece via
    // "Resetar acesso" (que exige a chave RA-...) ou desvinculando no painel.
    // -------------------------------------------------------------------------
    const otherDevice = db
      .prepare(
        `SELECT hwid_hash FROM devices WHERE driver_id = ? AND hwid_hash != ? AND driver_id IS NOT NULL LIMIT 1`
      )
      .get(driver.id, hwidHash) as { hwid_hash: string } | undefined;
    if (otherDevice) {
      logAuditEvent(db, {
        actorId: driver.id,
        actorName: driver.username,
        actorRole: 'DRIVER',
        action: 'driver.login_other_device_blocked',
        flag: 'SECURITY',
        meta: { ip: clientIp(req), hwidHash: hwidHash.slice(0, 12) },
      });
      return res.status(403).json({
        error: 'DEVICE_MISMATCH',
        message:
          'Esta conta já está vinculada a outro aparelho. No celular novo, toque em "Esqueceu a senha ou trocou de celular? Resetar acesso" e informe a chave RA-... para liberar a troca.',
      });
    }
    const deviceOwner = db
      .prepare('SELECT driver_id FROM devices WHERE hwid_hash = ?')
      .get(hwidHash) as { driver_id: string | null } | undefined;
    if (deviceOwner?.driver_id && deviceOwner.driver_id !== driver.id) {
      return res.status(403).json({
        error: 'DEVICE_MISMATCH',
        message: 'Este aparelho está vinculado a outra conta.',
      });
    }

    // ---------------------------------------------------------------------
    // Login por licença RA-... (usuário + senha + key). Se a key for enviada,
    // validamos formato/checksum, revogação, expiração e binding de aparelho.
    // Sem key o login segue apenas com conta (compatibilidade / contas de teste).
    // ---------------------------------------------------------------------
    const licenseKeyRaw = String(req.body?.licenseKey || req.body?.key || '').trim();
    // Login sem chave: só para aparelho que já está vinculado a esta conta.
    // Aparelho novo/desvinculado precisa da chave RA-... para ser ativado;
    // isso evita pular a licença e o limite de aparelhos.
    if (!licenseKeyRaw && deviceOwner?.driver_id !== driver.id) {
      return res.status(409).json({
        error: 'LICENSE_REQUIRED',
        message:
          'Este aparelho ainda não está vinculado à sua conta. Informe a chave de licença para ativá-lo.',
      });
    }
    let licensePrefix: string | null = null;
    let licensePlan: string | null = null;
    let licenseExpiryTs: number | null = null;
    let licenseRobotEnabled = true;

    // Compatibilidade: aparelho já vinculado pode entrar sem reenviar a chave.
    // Nesse caso recuperamos a licença ativa da conta para o token continuar
    // sujeito ao kill-switch (keyPrefix) depois de refresh/heartbeat.
    if (!licenseKeyRaw && deviceOwner?.driver_id === driver.id) {
      const linkedLic = db
        .prepare(
          `SELECT key_prefix, plan, expiry_ts, robot_enabled FROM licenses
            WHERE driver_id = ? AND revoked = 0 AND status != 'revoked'
              AND (expiry_ts IS NULL OR expiry_ts >= ?)
            ORDER BY created_at DESC LIMIT 1`
        )
        .get(driver.id, nowSec) as
        | { key_prefix: string; plan: string; expiry_ts: number | null; robot_enabled: number | null }
        | undefined;
      if (linkedLic) {
        licensePrefix = linkedLic.key_prefix;
        licensePlan = linkedLic.plan;
        licenseExpiryTs = linkedLic.expiry_ts;
        licenseRobotEnabled = linkedLic.robot_enabled !== 0;
      }
    }

    if (licenseKeyRaw) {
      const norm = normalizeAndValidateLicense(licenseKeyRaw);
      if (!norm.valid || !norm.normalized) {
        return res.status(400).json({
          error: 'BAD_FORMAT',
          message: 'Formato ou checksum da chave inválido (erro de digitação?).',
        });
      }
      const keyHash = sha256Hex(norm.normalized);
      const lic = db.prepare('SELECT * FROM licenses WHERE key_hash = ?').get(keyHash) as
        | {
            id: string;
            key_prefix: string;
            plan: string;
            duration_days: number | null;
            seats: number;
            status: string;
            bound_devices: string;
            expiry_ts: number | null;
            revoked: number;
            revoked_reason: string | null;
            driver_id: string | null;
            robot_enabled: number | null;
          }
        | undefined;
      if (!lic) {
        return res.status(404).json({
          error: 'LICENSE_NOT_FOUND',
          message: 'Chave de licença não encontrada.',
        });
      }
      if (lic.revoked || lic.status === 'revoked') {
        return res.status(403).json({
          error: 'REVOKED',
          message: lic.revoked_reason || 'Licença revogada pelo administrador.',
        });
      }
      // A chave só pode entrar na conta que ela mesma resgatou no aparelho.
      if (lic.driver_id && lic.driver_id !== driver.id) {
        return res.status(403).json({
          error: 'KEY_NOT_BELONG',
          message: 'Esta chave de licença pertence a outra conta.',
        });
      }
      if (lic.expiry_ts && lic.expiry_ts < nowSec) {
        db.prepare("UPDATE licenses SET status = 'expired' WHERE id = ?").run(lic.id);
        return res.status(403).json({
          error: 'EXPIRED',
          message: 'Licença expirada.',
        });
      }
      let bound: string[] = [];
      try {
        bound = JSON.parse(lic.bound_devices || '[]') as string[];
      } catch {
        bound = [];
      }
      if (!bound.includes(hwidHash)) {
        if (bound.length >= (lic.seats || 1)) {
          return res.status(403).json({
            error: 'DEVICE_MISMATCH',
            message: 'Esta licença já está em uso no número máximo de aparelhos.',
          });
        }
        bound.push(hwidHash);
      }
      const nextExpiry =
        lic.expiry_ts ??
        (lic.duration_days ? nowSec + lic.duration_days * 86400 : null);
      db.prepare(
        `UPDATE licenses
         SET status = 'active', bound_devices = ?, bound_at = COALESCE(bound_at, ?),
             expiry_ts = ?, driver_id = COALESCE(driver_id, ?), updated_at = ?
         WHERE id = ?`
      ).run(JSON.stringify(bound), nowIso, nextExpiry, driver.id, nowIso, lic.id);
      licensePrefix = lic.key_prefix;
      licensePlan = lic.plan;
      licenseExpiryTs = nextExpiry;
      licenseRobotEnabled = lic.robot_enabled !== 0;
    }

    db.prepare(
      `INSERT INTO devices (id, driver_id, hwid_hash, device_code, platform, app_version, license_key_prefix, last_seen_at, online, created_at)
       VALUES (?, ?, ?, ?, 'android', ?, ?, ?, 1, ?)
       ON CONFLICT(hwid_hash) DO UPDATE SET
         driver_id = excluded.driver_id,
         device_code = COALESCE(excluded.device_code, devices.device_code),
         app_version = excluded.app_version,
         license_key_prefix = COALESCE(excluded.license_key_prefix, devices.license_key_prefix),
         last_seen_at = excluded.last_seen_at,
         online = 1`
    ).run(
      crypto.randomUUID(),
      driver.id,
      hwidHash,
      deviceCode,
      appVersion,
      licensePrefix,
      nowIso,
      nowIso
    );

    // Garante flag de fábrica diagnostic_on = 0
    db.prepare(
      `INSERT INTO device_flags (hwid_hash, diagnostic_on, robot_auto_accept, robot_hard_locked, updated_at)
       VALUES (?, 0, 1, 0, ?)
       ON CONFLICT(hwid_hash) DO NOTHING`
    ).run(hwidHash, nowIso);

    const accessToken = signAppTokenEd25519({
      sub: driver.id,
      hwid: hwidHash,
      portalType: 'DRIVER',
      keyPrefix: licensePrefix ?? undefined,
    });
    const refreshRaw = crypto.randomBytes(32).toString('hex');
    const refreshExp = new Date(Date.now() + 30 * 86400 * 1000).toISOString();

    db.prepare(
      `INSERT INTO refresh_tokens (id, driver_id, token_hash, hwid_hash, expires_at, revoked, created_at)
       VALUES (?, ?, ?, ?, ?, 0, ?)`
    ).run(crypto.randomUUID(), driver.id, sha256Hex(refreshRaw), hwidHash, refreshExp, nowIso);

    const captureFlag = db
      .prepare('SELECT diagnostic_on FROM device_flags WHERE hwid_hash = ?')
      .get(hwidHash) as { diagnostic_on: number } | undefined;

    const driverRobotPolicy = resolveRobotPolicy(db, {
      driverId: driver.id,
      hwid: hwidHash,
      isAdmin: false,
    });

    res.json({
      accessToken,
      refreshToken: refreshRaw,
      tokenType: 'Bearer',
      expiresIn: 3600,
      driver: {
        id: driver.id,
        fullName: driver.full_name,
        username: driver.username,
        email: driver.email,
        phone: driver.phone,
        city: driver.city,
        subscriptionPlan: driver.subscription_plan,
        subscriptionStatus: driver.subscription_status,
        role: 'DRIVER',
        robotEnabled: licenseRobotEnabled,
        robotUnlocked: driverRobotPolicy.unlocked,
        effectiveRobotDelayMs: driverRobotPolicy.effectiveRobotDelayMs,
        screenCaptureAuthorized: Boolean(captureFlag?.diagnostic_on),
        printsEnabled: isDriverPrintsEnabled(db, driver.id),
      },
      role: 'driver',
      robotPolicy: driverRobotPolicy,
      robotUnlocked: driverRobotPolicy.unlocked,
      effectiveRobotDelayMs: driverRobotPolicy.effectiveRobotDelayMs,
      printsEnabled: isDriverPrintsEnabled(db, driver.id),
      license: licensePrefix
        ? {
            keyPrefix: licensePrefix,
            plan: licensePlan,
            expiryTs: licenseExpiryTs,
            robotEnabled: licenseRobotEnabled,
          }
        : null,
    });
  });

  app.post('/api/v1/auth/refresh', v1Limiter, authLimiter, (req, res) => {
    const refreshToken = String(req.body?.refreshToken || '');
    const hwidRaw = String(req.body?.hwid || req.body?.hwidHash || '').trim();
    if (!refreshToken) return res.status(400).json({ error: 'refreshToken obrigatório.' });
    if (!hwidRaw) {
      return res.status(400).json({
        error: 'HWID_REQUIRED',
        message: 'Identificador do aparelho (HWID) obrigatório no refresh.',
      });
    }
    const hwidHash = hwidRaw.length === 64 ? hwidRaw : sha256Hex(hwidRaw);

    const row = db
      .prepare(
        `SELECT * FROM refresh_tokens WHERE token_hash = ? AND revoked = 0`
      )
      .get(sha256Hex(refreshToken)) as
      | { id: string; driver_id: string; hwid_hash: string; expires_at: string }
      | undefined;

    if (!row || new Date(row.expires_at).getTime() < Date.now()) {
      return res.status(401).json({ error: 'Refresh token inválido ou expirado.' });
    }

    // Um aparelho por conta: se o token foi emitido para outro HWID, recusa.
    if (row.hwid_hash && row.hwid_hash !== hwidHash) {
      logAuditEvent(db, {
        actorId: row.driver_id,
        actorRole: 'DRIVER',
        action: 'driver.refresh_other_device_blocked',
        flag: 'SECURITY',
        meta: { ip: clientIp(req), hwidHash: hwidHash.slice(0, 12) },
      });
      return res.status(403).json({
        error: 'DEVICE_MISMATCH',
        message: 'Sessão vinculada a outro aparelho. Faça login novamente neste celular.',
      });
    }

    // Master (role='MASTER'): sem vínculo de aparelho — não checa outro
    // device nem cadastra este; só exige o admin 'super' seguir ativo.
    // Validação vem ANTES da rotação: uma recusa não pode revogar o token
    // antigo nem deixar um refresh token órfão que nunca chegou ao cliente.
    const refreshRole = db
      .prepare('SELECT role FROM drivers WHERE id = ?')
      .get(row.driver_id) as { role: string } | undefined;
    const isMasterRefresh = refreshRole?.role === 'MASTER';
    if (isMasterRefresh) {
      const admOk =
        row.driver_id === 'env-super'
          ? Boolean((process.env.ADMIN_PASSCODE || '').trim())
          : Boolean(
              db
                .prepare("SELECT id FROM admins WHERE id = ? AND role IN ('super','admin') AND active = 1")
                .get(row.driver_id)
            );
      if (!admOk) {
        return res.status(401).json({ error: 'Conta master desativada.' });
      }
    }

    let refreshLicensePrefix: string | undefined;
    if (!isMasterRefresh) {
      // Valida o aparelho ANTES de revogar o refresh antigo: uma recusa não
      // pode deixar o cliente sem token nem substituto.
      const otherDevice = db
        .prepare(
          `SELECT hwid_hash FROM devices WHERE driver_id = ? AND hwid_hash != ? LIMIT 1`
        )
        .get(row.driver_id, hwidHash) as { hwid_hash: string } | undefined;
      if (otherDevice) {
        return res.status(403).json({
          error: 'DEVICE_MISMATCH',
          message: 'Esta conta já está vinculada a outro aparelho.',
        });
      }
      const linkedLic = db
        .prepare(
          `SELECT key_prefix FROM licenses
            WHERE driver_id = ? AND revoked = 0 AND status != 'revoked'
              AND (expiry_ts IS NULL OR expiry_ts >= ?)
            ORDER BY created_at DESC LIMIT 1`
        )
        .get(row.driver_id, Math.floor(Date.now() / 1000)) as { key_prefix: string } | undefined;
      refreshLicensePrefix = linkedLic?.key_prefix;
    }

    db.prepare('UPDATE refresh_tokens SET revoked = 1 WHERE id = ?').run(row.id);

    const newRefresh = crypto.randomBytes(32).toString('hex');
    const nowIso = new Date().toISOString();
    db.prepare(
      `INSERT INTO refresh_tokens (id, driver_id, token_hash, hwid_hash, expires_at, revoked, created_at)
       VALUES (?, ?, ?, ?, ?, 0, ?)`
    ).run(
      crypto.randomUUID(),
      row.driver_id,
      sha256Hex(newRefresh),
      hwidHash,
      new Date(Date.now() + 30 * 86400 * 1000).toISOString(),
      nowIso
    );

    if (!isMasterRefresh) {
      db.prepare(
        `INSERT INTO devices (id, driver_id, hwid_hash, last_seen_at, online, created_at)
         VALUES (?, ?, ?, ?, 1, ?)
         ON CONFLICT(hwid_hash) DO UPDATE SET driver_id = excluded.driver_id, last_seen_at = excluded.last_seen_at, online = 1`
      ).run(crypto.randomUUID(), row.driver_id, hwidHash, nowIso, nowIso);
    }

    const accessToken = signAppTokenEd25519({
      sub: row.driver_id,
      hwid: hwidHash,
      portalType: 'DRIVER',
      keyPrefix: refreshLicensePrefix,
    });

    res.json({
      accessToken,
      refreshToken: newRefresh,
      expiresIn: 3600,
      printsEnabled: isDriverPrintsEnabled(db, row.driver_id),
    });
  });

  app.post('/api/v1/auth/logout', v1Limiter, (req, res) => {
    const refreshToken = String(req.body?.refreshToken || '');
    if (refreshToken) {
      db.prepare('UPDATE refresh_tokens SET revoked = 1 WHERE token_hash = ?').run(
        sha256Hex(refreshToken)
      );
    }
    res.json({ ok: true });
  });

  app.post('/api/v1/auth/password-recovery', v1Limiter, (req, res) => {
    const identifier = String(req.body?.identifier || '').trim();
    if (!identifier) {
      return res.status(400).json({ error: 'Informe usuário ou e-mail.' });
    }
    res.json({
      accepted: true,
      message: 'Solicitação encaminhada ao suporte operacional RodaNorte.',
      recoveryChannel: 'admin_support',
    });
  });

  app.get('/api/v1/driver/me', v1Limiter, requireAppToken, (req: AppRequest, res) => {
    const driver = db
      .prepare(
        `SELECT id, full_name, username, email, phone, city, subscription_plan, subscription_status, plan_expires_at, active, photo_b64
         FROM drivers WHERE id = ?`
      )
      .get(req.appUser!.sub) as
      | {
          id: string;
          full_name: string;
          username: string;
          email: string;
          phone: string | null;
          city: string | null;
          subscription_plan: string;
          subscription_status: string;
          plan_expires_at: string | null;
          active: number;
          photo_b64?: string | null;
        }
      | undefined;
    if (!driver) return res.status(404).json({ error: 'Motorista não encontrado.' });
    const access = resolveAppAccess(req.appUser!);
    const adminApp = isAdminAppToken(db, req.appUser);
    const robotPolicy = resolveRobotPolicy(db, {
      driverId: req.appUser!.sub,
      hwid: req.appUser!.hwid,
      isAdmin: adminApp,
    });
    res.json({
      ...driver,
      fullName: driver.full_name,
      subscriptionPlan: driver.subscription_plan,
      subscriptionStatus: driver.subscription_status,
      planExpiresAt: driver.plan_expires_at,
      role: adminApp ? 'ADMIN' : 'DRIVER',
      printsEnabled: isDriverPrintsEnabled(db, printsDriverIdForAppUser(db, req.appUser)),
      photoBase64: driver.photo_b64 ?? null,
      robotUnlocked: robotPolicy.unlocked,
      effectiveRobotDelayMs: robotPolicy.effectiveRobotDelayMs,
      robotPolicy,
      blocked: access.blocked,
      blockCode: access.blocked ? access.code : null,
      blockMessage: access.blocked ? access.message : null,
    });
  });

  // v5.4: sincronização opcional da foto de perfil escolhida em Ajustes.
  app.put('/api/v1/driver/photo', v1Limiter, requireAppToken, (req: AppRequest, res) => {
    const rawInput = req.body?.photoBase64 ?? req.body?.photo_b64;
    if (rawInput === null || rawInput === undefined || String(rawInput).trim() === '') {
      return res.status(400).json({ error: 'PHOTO_REQUIRED', message: 'Envie photoBase64.' });
    }
    const raw = String(rawInput).trim().replace(/^data:image\/(?:png|jpe?g|webp);base64,/i, '').replace(/\s/g, '');
    if (raw.length > 2_800_000 || !/^[A-Za-z0-9+/]+={0,2}$/.test(raw)) {
      return res.status(400).json({ error: 'PHOTO_INVALID', message: 'Foto inválida: envie PNG, JPEG ou WEBP de até 2 MB.' });
    }
    const bytes = Buffer.from(raw, 'base64');
    const isJpeg = bytes.length > 3 && bytes[0] === 0xff && bytes[1] === 0xd8 && bytes[2] === 0xff;
    const isPng = bytes.length > 8 && bytes[0] === 0x89 && bytes[1] === 0x50 && bytes[2] === 0x4e && bytes[3] === 0x47;
    const isWebp = bytes.length > 12 && bytes.subarray(0, 4).toString('ascii') === 'RIFF' && bytes.subarray(8, 12).toString('ascii') === 'WEBP';
    if (bytes.length < 32 || bytes.length > 2_000_000 || !(isJpeg || isPng || isWebp)) {
      return res.status(400).json({ error: 'PHOTO_INVALID', message: 'Foto inválida: envie PNG, JPEG ou WEBP de até 2 MB.' });
    }
    db.prepare('UPDATE drivers SET photo_b64 = ? WHERE id = ?').run(raw, req.appUser!.sub);
    return res.json({ ok: true, photoBase64: raw });
  });

  // Ativação de licença RA-... + binding HWID
  app.post('/api/v1/activate', v1Limiter, (req, res) => {
    const rawKey = String(req.body?.licenseKey || req.body?.key || '');
    const hwidRaw = String(req.body?.hwid || req.body?.hwidHash || '').trim();
    if (!hwidRaw) return res.status(400).json({ error: 'HWID obrigatório.' });

    const norm = normalizeAndValidateLicense(rawKey);
    if (!norm.valid || !norm.normalized) {
      return res.status(400).json({
        error: 'BAD_FORMAT',
        message: 'Formato ou checksum da chave inválido (erro de digitação?).',
      });
    }

    const hwidHash = hwidRaw.length === 64 ? hwidRaw : sha256Hex(hwidRaw);
    const keyHash = sha256Hex(norm.normalized);
    const lic = db.prepare('SELECT * FROM licenses WHERE key_hash = ?').get(keyHash) as
      | {
          id: string;
          key_prefix: string;
          plan: string;
          duration_days: number | null;
          seats: number;
          status: string;
          bound_devices: string;
          expiry_ts: number | null;
          revoked: number;
          revoked_reason: string | null;
        }
      | undefined;

    if (!lic) {
      return res.status(404).json({ error: 'LICENSE_NOT_FOUND' });
    }
    if (lic.revoked || lic.status === 'revoked') {
      return res.status(403).json({ error: 'REVOKED', reason: lic.revoked_reason });
    }

    const nowSec = Math.floor(Date.now() / 1000);
    if (lic.expiry_ts && lic.expiry_ts < nowSec) {
      db.prepare("UPDATE licenses SET status = 'expired' WHERE id = ?").run(lic.id);
      return res.status(403).json({ error: 'EXPIRED' });
    }

    const bound = JSON.parse(lic.bound_devices || '[]') as string[];
    if (!bound.includes(hwidHash)) {
      if (bound.length >= (lic.seats || 1)) {
        return res.status(403).json({ error: 'DEVICE_MISMATCH' });
      }
      bound.push(hwidHash);
    }

    const nextExpiry =
      lic.expiry_ts ??
      (lic.duration_days ? nowSec + lic.duration_days * 86400 : null);
    const nowIso = new Date().toISOString();

    db.prepare(
      `UPDATE licenses
       SET status = 'active', bound_devices = ?, bound_at = COALESCE(bound_at, ?), expiry_ts = ?, updated_at = ?
       WHERE id = ?`
    ).run(JSON.stringify(bound), nowIso, nextExpiry, nowIso, lic.id);

    // Registra/atualiza o aparelho para que o kill-switch consiga enxergá-lo.
    // (O vínculo com um motorista acontece no login por usuário+senha.)
    db.prepare(
      `INSERT INTO devices (id, hwid_hash, license_key_prefix, platform, last_seen_at, online, created_at, activated_at)
       VALUES (?, ?, ?, 'android', ?, 1, ?, ?)
       ON CONFLICT(hwid_hash) DO UPDATE SET
         license_key_prefix = excluded.license_key_prefix,
         last_seen_at = excluded.last_seen_at,
         online = 1`
    ).run(crypto.randomUUID(), hwidHash, lic.key_prefix, nowIso, nowIso, nowIso);

    const token = signAppTokenEd25519({
      sub: lic.id,
      hwid: hwidHash,
      portalType: 'LICENSE',
      keyPrefix: lic.key_prefix,
    });

    res.json({
      ok: true,
      token,
      keyPrefix: lic.key_prefix,
      plan: lic.plan,
      expiryTs: nextExpiry,
    });
  });

  // -------------------------------------------------------------------------
  // Resgate da chave: 1) valida a chave + aparelho; 2) cria/atualiza a conta
  // do motorista com usuário + senha; 3) libera um reset pelo próprio usuário.
  // -------------------------------------------------------------------------
  app.post('/api/v1/auth/license-check', v1Limiter, (req, res) => {
    const hwidRaw = String(req.body?.hwid || req.body?.hwidHash || '').trim();
    const loaded = loadLicenseFromKey(String(req.body?.licenseKey || req.body?.key || ''));
    if (!loaded.lic) {
      const err = loaded.error ?? {
        status: 400,
        error: 'BAD_FORMAT',
        message: 'Chave inválida.',
      };
      return res.status(err.status).json({ error: err.error, message: err.message });
    }

    const lic = loaded.lic;
    const bound = parseBoundDevices(lic.bound_devices);
    const hwidHash = hwidRaw ? (hwidRaw.length === 64 ? hwidRaw : sha256Hex(hwidRaw)) : null;
    const boundToThisDevice = hwidHash ? bound.includes(hwidHash) : false;
    const seats = lic.seats || 1;
    const driver = findLicenseDriver(lic);

    // Aparelho já vinculado a OUTRA conta: avisa antes do cadastro. O vínculo
    // só é liberado pelo ADM em Dispositivos > Desvincular.
    const deviceOwner = hwidHash
      ? (db
          .prepare(
            `SELECT dev.driver_id, d.username, d.full_name
             FROM devices dev
             LEFT JOIN drivers d ON d.id = dev.driver_id
             WHERE dev.hwid_hash = ?`
          )
          .get(hwidHash) as
          | { driver_id: string | null; username: string | null; full_name: string | null }
          | undefined)
      : undefined;
    const deviceConflict = Boolean(
      deviceOwner?.driver_id && deviceOwner.driver_id !== (driver?.id ?? null)
    );

    if (deviceConflict) {
      return res.json({
        ok: true,
        valid: true,
        keyPrefix: lic.key_prefix,
        plan: lic.plan,
        expiryTs: lic.expiry_ts,
        seats,
        boundDevices: bound.length,
        boundToThisDevice,
        needsRegistration: false,
        deviceConflict: true,
        robotEnabled: lic.robot_enabled !== 0,
        deviceOwner: {
          username: deviceOwner?.username ?? null,
          fullName: deviceOwner?.full_name ?? null,
        },
        driver: driver
          ? { id: driver.id, username: driver.username, fullName: driver.full_name }
          : null,
      });
    }

    if (driver && hwidHash && !boundToThisDevice && bound.length >= seats) {
      return res.status(403).json({
        error: 'DEVICE_MISMATCH',
        message:
          'Esta licença já está vinculada ao número máximo de aparelhos. Use "Resetar acesso" para liberar este celular.',
      });
    }

    res.json({
      ok: true,
      valid: true,
      keyPrefix: lic.key_prefix,
      plan: lic.plan,
      expiryTs: lic.expiry_ts,
      seats,
      boundDevices: bound.length,
      boundToThisDevice,
      needsRegistration: !boundToThisDevice || !driver,
      deviceConflict: false,
      robotEnabled: lic.robot_enabled !== 0,
      deviceOwner: null,
      driver: driver
        ? { id: driver.id, username: driver.username, fullName: driver.full_name }
        : null,
    });
  });

  app.post('/api/v1/auth/register', v1Limiter, authLimiter, (req, res) => {
    const hwidRaw = String(req.body?.hwid || req.body?.hwidHash || '').trim();
    const deviceCode = req.body?.deviceCode ? cleanText(req.body.deviceCode, 120) : null;
    const username = cleanText(req.body?.username, 64).toLowerCase();
    const password = String(req.body?.password || '');
    const fullName = cleanText(req.body?.fullName, 120);
    const emailRaw = cleanText(req.body?.email, 254).toLowerCase();
    const phoneDigits = normalizePhone(req.body?.phone);

    if (!hwidRaw) {
      return res.status(400).json({ error: 'HWID obrigatório.' });
    }
    if (fullName.length < 3) {
      return res.status(400).json({
        error: 'FULLNAME_REQUIRED',
        message: 'Informe seu nome completo.',
      });
    }
    if (!emailRaw || !isValidEmail(emailRaw)) {
      return res.status(400).json({
        error: 'EMAIL_INVALID',
        message: 'Informe um e-mail válido.',
      });
    }
    if (!phoneDigits) {
      return res.status(400).json({
        error: 'PHONE_INVALID',
        message: 'Informe um telefone válido com DDD (somente números, ex.: 69999998888).',
      });
    }
    if (!/^[a-z0-9._-]{3,32}$/.test(username)) {
      return res.status(400).json({
        error: 'USERNAME_INVALID',
        message:
          'Usuário deve ter 3 a 32 caracteres (letras sem acento, números, ponto, hífen ou _).',
      });
    }
    if (!isStrongPassword(password)) {
      return res.status(400).json({
        error: 'PASSWORD_WEAK',
        message: 'A senha deve ter ao menos 8 caracteres, com letras e números.',
      });
    }
    // Um aparelho por conta: se este HWID já está preso a outra conta, recusa.
    const hwidHashEarly = hwidRaw.length === 64 ? hwidRaw : sha256Hex(hwidRaw);
    const hwidOwner = db
      .prepare('SELECT driver_id FROM devices WHERE hwid_hash = ?')
      .get(hwidHashEarly) as { driver_id: string | null } | undefined;
    if (hwidOwner?.driver_id) {
      return res.status(403).json({
        error: 'DEVICE_MISMATCH',
        message:
          'Este aparelho já está vinculado a outra conta. Use "Resetar acesso" ou o aparelho original.',
      });
    }

    const loaded = loadLicenseFromKey(String(req.body?.licenseKey || req.body?.key || ''));
    if (!loaded.lic) {
      const err = loaded.error ?? {
        status: 400,
        error: 'BAD_FORMAT',
        message: 'Chave inválida.',
      };
      return res.status(err.status).json({ error: err.error, message: err.message });
    }

    const lic = loaded.lic;
    const hwidHash = hwidRaw.length === 64 ? hwidRaw : sha256Hex(hwidRaw);
    const bound = parseBoundDevices(lic.bound_devices);
    const seats = lic.seats || 1;
    const alreadyBound = bound.includes(hwidHash);
    // Nome: o que o usuario informou > nome do cliente na licenca > usuario.
    const resolvedFullName =
      fullName || String(lic.client_name || '').trim() || username;

    if (!alreadyBound && bound.length >= seats) {
      return res.status(403).json({
        error: 'DEVICE_MISMATCH',
        message:
          'Limite de aparelhos desta licença atingido. Use "Resetar acesso" no aparelho antigo.',
      });
    }

    const linked = findLicenseDriver(lic);
    const nowIso = new Date().toISOString();
    const nowSec = Math.floor(Date.now() / 1000);
    const nextExpiry =
      lic.expiry_ts ?? (lic.duration_days ? nowSec + lic.duration_days * 86400 : null);
    const planExpiresIso = nextExpiry ? new Date(nextExpiry * 1000).toISOString() : null;

    let driverId: string;
    try {
      if (linked) {
        // Já existe conta para esta chave: redefinir acesso (esqueceu a senha)
        // mantém o histórico de corridas/ofertas do mesmo motorista.
        const conflict = db
          .prepare('SELECT id FROM drivers WHERE lower(username) = ? AND id != ?')
          .get(username, linked.id) as { id: string } | undefined;
        if (conflict) {
          return res.status(409).json({
            error: 'USERNAME_TAKEN',
            message: 'Esse usuário já está em uso. Escolha outro.',
          });
        }
        db.prepare(
          `UPDATE drivers
           SET username = ?, password_hash = ?, full_name = COALESCE(NULLIF(?, ''), full_name),
               email = ?, phone = ?, active = 1, subscription_status = 'Ativo', plan_expires_at = COALESCE(?, plan_expires_at)
           WHERE id = ?`
        ).run(username, hashPassword(password), fullName, emailRaw, phoneDigits, planExpiresIso, linked.id);
        db.prepare('UPDATE refresh_tokens SET revoked = 1 WHERE driver_id = ?').run(linked.id);
        driverId = linked.id;
      } else {
        const conflict = db
          .prepare('SELECT id FROM drivers WHERE lower(username) = ?')
          .get(username) as { id: string } | undefined;
        if (conflict) {
          return res.status(409).json({
            error: 'USERNAME_TAKEN',
            message: 'Esse usuário já está em uso. Escolha outro.',
          });
        }
        const emailTaken = db
          .prepare('SELECT id FROM drivers WHERE lower(email) = ?')
          .get(emailRaw) as { id: string } | undefined;
        if (emailTaken) {
          return res.status(409).json({
            error: 'EMAIL_TAKEN',
            message: 'Este e-mail já está cadastrado em outra conta.',
          });
        }
        driverId = crypto.randomUUID();
        db.prepare(
          `INSERT INTO drivers (id, full_name, username, email, phone, password_hash, role,
                                subscription_plan, subscription_status, plan_expires_at,
                                active, last_seen_at, created_at)
           VALUES (?, ?, ?, ?, ?, ?, 'DRIVER', ?, 'Ativo', ?, 1, ?, ?)`
        ).run(
          driverId,
          resolvedFullName,
          username,
          emailRaw,
          phoneDigits,
          hashPassword(password),
          lic.plan,
          planExpiresIso,
          nowIso,
          nowIso
        );
      }
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : '';
      if (msg.includes('UNIQUE')) {
        return res.status(409).json({
          error: 'USERNAME_TAKEN',
          message: 'Usuário indisponível. Escolha outro.',
        });
      }
      console.error('[register] falha ao criar conta:', msg);
      return res.status(500).json({ error: 'Falha ao criar a conta do motorista.' });
    }

    // Conta nova pelo app nasce com o catálogo ativo daquele momento. Uma
    // plataforma cadastrada depois só chega quando o ADM liberar em
    // Motoristas -> Plataformas.
    if (!linked) {
      db.prepare(
        `INSERT INTO driver_platforms (driver_id, platform_id, enabled, updated_at)
         SELECT ?, id, 1, ? FROM platforms WHERE active = 1`
      ).run(driverId, nowIso);
    }

    const nextBound = alreadyBound ? bound : [...bound, hwidHash];
    db.prepare(
      `UPDATE licenses
       SET driver_id = ?, status = 'active', bound_devices = ?,
           bound_at = COALESCE(bound_at, ?), expiry_ts = ?, updated_at = ?
       WHERE id = ?`
    ).run(
      driverId,
      JSON.stringify(nextBound),
      nowIso,
      nextExpiry,
      nowIso,
      lic.id
    );

    // Aparelho vinculado ao motorista e à chave (o painel mostra os dois).
    db.prepare(
      `INSERT INTO devices (id, driver_id, hwid_hash, device_code, platform,
                            license_key_prefix, activated_at, last_seen_at, online, created_at)
       VALUES (?, ?, ?, ?, 'android', ?, ?, ?, 1, ?)
       ON CONFLICT(hwid_hash) DO UPDATE SET
         driver_id = excluded.driver_id,
         device_code = COALESCE(excluded.device_code, devices.device_code),
         license_key_prefix = excluded.license_key_prefix,
         activated_at = COALESCE(devices.activated_at, excluded.activated_at),
         last_seen_at = excluded.last_seen_at,
         online = 1`
    ).run(
      crypto.randomUUID(),
      driverId,
      hwidHash,
      deviceCode,
      lic.key_prefix,
      nowIso,
      nowIso,
      nowIso
    );

    db.prepare(
      `INSERT INTO device_flags (hwid_hash, diagnostic_on, robot_auto_accept, robot_hard_locked, updated_at)
       VALUES (?, 0, 1, 0, ?)
       ON CONFLICT(hwid_hash) DO NOTHING`
    ).run(hwidHash, nowIso);

    const accessToken = signAppTokenEd25519({
      sub: driverId,
      hwid: hwidHash,
      portalType: 'DRIVER',
      keyPrefix: lic.key_prefix,
    });
    const refreshRaw = crypto.randomBytes(32).toString('hex');
    db.prepare(
      `INSERT INTO refresh_tokens (id, driver_id, token_hash, hwid_hash, expires_at, revoked, created_at)
       VALUES (?, ?, ?, ?, ?, 0, ?)`
    ).run(
      crypto.randomUUID(),
      driverId,
      sha256Hex(refreshRaw),
      hwidHash,
      new Date(Date.now() + 30 * 86400 * 1000).toISOString(),
      nowIso
    );

    const driverRow = db
      .prepare(
        `SELECT id, full_name, username, email, phone, subscription_plan, subscription_status
         FROM drivers WHERE id = ?`
      )
      .get(driverId) as {
      id: string;
      full_name: string;
      username: string;
      email: string;
      phone: string | null;
      subscription_plan: string;
      subscription_status: string;
    };

    const registerRobotPolicy = resolveRobotPolicy(db, {
      driverId,
      hwid: hwidHash,
      isAdmin: false,
    });

    res.status(201).json({
      accessToken,
      refreshToken: refreshRaw,
      tokenType: 'Bearer',
      expiresIn: 3600,
      driver: {
        id: driverRow.id,
        fullName: driverRow.full_name,
        username: driverRow.username,
        email: driverRow.email,
        phone: driverRow.phone,
        subscriptionPlan: driverRow.subscription_plan,
        subscriptionStatus: driverRow.subscription_status,
        role: 'DRIVER',
        robotEnabled: lic.robot_enabled !== 0,
        robotUnlocked: registerRobotPolicy.unlocked,
        effectiveRobotDelayMs: registerRobotPolicy.effectiveRobotDelayMs,
        printsEnabled: false,
      },
      role: 'driver',
      robotPolicy: registerRobotPolicy,
      robotUnlocked: registerRobotPolicy.unlocked,
      effectiveRobotDelayMs: registerRobotPolicy.effectiveRobotDelayMs,
      printsEnabled: false,
      license: {
        keyPrefix: lic.key_prefix,
        plan: lic.plan,
        expiryTs: nextExpiry,
        robotEnabled: lic.robot_enabled !== 0,
      },
    });
  });

  // Desvínculo é exclusivo do ADM (Dispositivos > Desvincular). O app não pode
  // liberar um aparelho sozinho: isso trocaria a conta sem autorização.
  app.post('/api/v1/auth/reset-access', v1Limiter, (_req, res) => {
    return res.status(403).json({
      error: 'RESET_ADMIN_ONLY',
      message:
        'Para desvincular este aparelho, peça ao ADM para usar Dispositivos > Desvincular no painel.',
    });
  });

  // Heartbeat (~1 min)
  // Candidatos de plataforma: card de app ainda não cadastrado. O ADM usa
  // estes dados para criar a regra de detecção no painel.
  app.post(
    '/api/v1/platform-candidates',
    v1Limiter,
    requireAppToken,
    denyIfBlocked,
    requireDiagnosticConsent,
    (req: AppRequest, res) => {
      const body = req.body ?? {};
      const packageName = String(body.packageName || '').trim();
      const appLabel = String(body.appLabel || '').trim();
      if (!packageName || !appLabel) {
        return res
          .status(400)
          .json({ error: 'BAD_REQUEST', message: 'packageName e appLabel são obrigatórios.' });
      }
      const image = body.imageJpegBase64 ? String(body.imageJpegBase64) : '';
      if (image && !isDriverPrintsEnabled(db, printsDriverIdForAppUser(db, req.appUser))) {
        return res.status(403).json({
          error: 'PRINTS_DISABLED',
          message: 'Captura de prints das corridas não está habilitada para este motorista.',
        });
      }
      if (image) {
        const approxBytes = Math.floor((image.length * 3) / 4);
        if (approxBytes > 1_500_000) {
          return res.status(413).json({ error: 'TOO_LARGE', message: 'Print acima de 1,5 MB.' });
        }
      }
      let recorded;
      try {
        recorded = recordPlatformCandidate(db, {
          packageName,
          appLabel,
          rawText: String(body.rawText || ''),
          fareBrl: Number(body.fareBrl || 0) || 0,
          totalKm: Number(body.totalKm || 0) || 0,
          durationMinutes: Math.trunc(Number(body.durationMinutes || 0)) || 0,
          capturedAtMillis: Number(body.capturedAtMillis) || undefined,
          driverId: req.appUser!.portalType === 'DRIVER' ? req.appUser!.sub : null,
          hwid: req.appUser!.hwid ?? null,
          deviceCode: body.deviceCode ? String(body.deviceCode).slice(0, 120) : null,
        });
      } catch (err) {
        return res.status(400).json({ error: 'BAD_PACKAGE', message: err instanceof Error ? err.message : 'Package inválido.' });
      }
      let printId: string | null = null;
      if (image && recorded.candidateId && !recorded.ignored && !recorded.registered) {
        const savedPrint = saveCandidatePrint(db, {
          packageName,
          appLabel,
          driverId: printsDriverIdForAppUser(db, req.appUser),
          imageB64: image,
          width: Math.trunc(Number(body.width || 0)) || 0,
          height: Math.trunc(Number(body.height || 0)) || 0,
          fareBrl: Number(body.fareBrl || 0) || 0,
          totalKm: Number(body.totalKm || 0) || 0,
          durationMinutes: Math.trunc(Number(body.durationMinutes || 0)) || 0,
          capturedAtMillis: Number(body.capturedAtMillis) || undefined,
        });
        if (savedPrint.ok) printId = savedPrint.captureId;
      }
      return res.status(recorded.candidateId ? 201 : 200).json({
        ok: true,
        id: recorded.candidateId ?? null,
        ignored: Boolean(recorded.ignored),
        registered: Boolean(recorded.registered),
        occurrences: recorded.occurrences ?? null,
        printId,
        hasPrint: Boolean(printId),
      });
    }
  );

  // Prints (screenshots) das ofertas detectadas no app do motorista.
  app.post('/api/v1/captures', v1Limiter, requireAppToken, denyIfBlocked, requireDiagnosticConsent, requirePrintsEnabled, (req: AppRequest, res) => {
    const body = req.body ?? {};
    const image = String(body.imageJpegBase64 || '').trim();
    if (!image) {
      return res.status(400).json({ error: 'BAD_REQUEST', message: 'Imagem ausente.' });
    }
    const approxBytes = Math.floor((image.length * 3) / 4);
    if (approxBytes > 1_500_000) {
      return res.status(413).json({ error: 'TOO_LARGE', message: 'Print acima de 1,5 MB.' });
    }

    const id = crypto.randomUUID();
    const nowIso = new Date().toISOString();
    const capturedAtMs = Number(body.capturedAtMillis);
    const capturedAt = Number.isFinite(capturedAtMs) && capturedAtMs > 0
      ? new Date(capturedAtMs).toISOString()
      : nowIso;

    db.prepare(
      `INSERT INTO captures (id, driver_id, platform_name, fare_brl, total_km, duration_minutes,
                             action, reason, width, height, image_b64, captured_at, created_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
    ).run(
      id,
      printsDriverIdForAppUser(db, req.appUser) ?? req.appUser?.sub ?? null,
      String(body.platformName || 'Desconhecida').slice(0, 60),
      Number(body.fareBrl || 0) || 0,
      Number(body.totalKm || 0) || 0,
      Math.trunc(Number(body.durationMinutes || 0)) || 0,
      String(body.action || '').slice(0, 40),
      String(body.reason || '').slice(0, 240),
      Math.trunc(Number(body.width || 0)) || 0,
      Math.trunc(Number(body.height || 0)) || 0,
      image,
      capturedAt,
      nowIso
    );

    // Mantem o volume sob controle: guarda os 300 prints mais recentes.
    db.prepare(
      `DELETE FROM captures WHERE id NOT IN (SELECT id FROM captures ORDER BY created_at DESC LIMIT 300)`
    ).run();

    res.status(201).json({ ok: true, id });
  });

  app.get(
    '/api/admin/captures',
    requireAdmin,
    requireAdminPermission((role) => canAccessSection(role, 'captures')),
    (req: AdminRequest, res) => {
      const page = queryInt(req.query.page, 1, 1, 1_000_000);
      const pageSize = queryInt(req.query.pageSize, 60, 1, 300);
      const offset = (page - 1) * pageSize;
      const where: string[] = ['1=1'];
      const params: Array<string | number> = [];
      if (req.query.driverId && req.query.driverId !== 'all') {
        where.push('c.driver_id = ?');
        params.push(String(req.query.driverId));
      }
      if (req.query.platform) {
        where.push('c.platform_name = ?');
        params.push(String(req.query.platform));
      }
      const whereSql = where.join(' AND ');

      const total = (
        db.prepare(`SELECT COUNT(*) as c FROM captures c WHERE ${whereSql}`).get(...params) as {
          c: number;
        }
      ).c;

      const items = db
        .prepare(
          `SELECT c.id, c.driver_id, c.platform_name, c.fare_brl, c.total_km, c.duration_minutes,
                  c.action, c.reason, c.width, c.height, c.captured_at, c.created_at,
                  d.username as driver_username, d.full_name as driver_full_name
             FROM captures c
             LEFT JOIN drivers d ON d.id = c.driver_id
             WHERE ${whereSql}
             ORDER BY c.created_at DESC
             LIMIT ? OFFSET ?`
        )
        .all(...params, pageSize, offset);

      res.json({ total, page, pageSize, items });
    }
  );

  app.get(
    '/api/admin/captures/:id/image',
    requireAdmin,
    requireAdminPermission((role) => canAccessSection(role, 'captures')),
    (req: AdminRequest, res) => {
      const row = db
        .prepare('SELECT image_b64 FROM captures WHERE id = ?')
        .get(req.params.id) as { image_b64: string } | undefined;
      if (!row) return res.status(404).json({ error: 'Print não encontrado.' });
      const buffer = Buffer.from(row.image_b64, 'base64');
      res.setHeader('Content-Type', 'image/jpeg');
      res.setHeader('Cache-Control', 'private, max-age=300');
      return res.send(buffer);
    }
  );

  // Log textual da detecção (nós crus + resultado do gate/parse) enviado pelo
  // app do motorista. Alimenta a correção do parser contra o texto real de
  // cada plataforma.
  app.post(
    '/api/v1/parse-diagnostics',
    v1Limiter,
    requireAppToken,
    denyIfBlocked,
    requireDiagnosticConsent,
    (req: AppRequest, res) => {
      const body = req.body ?? {};
      const nodesText = String(body.nodesText || '').trim();
      if (!nodesText) {
        return res.status(400).json({ error: 'BAD_REQUEST', message: 'nodesText ausente.' });
      }
      const id = crypto.randomUUID();
      const nowIso = new Date().toISOString();
      const capturedAtMs = Number(body.capturedAtMillis);
      const capturedAt = Number.isFinite(capturedAtMs) && capturedAtMs > 0
        ? new Date(capturedAtMs).toISOString()
        : nowIso;
      db.prepare(
        `INSERT INTO parse_diagnostics (id, driver_id, platform_name, package_name, nodes_text,
                                         gate_result, parsed, captured_at, created_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)`
      ).run(
        id,
        req.appUser?.sub ?? null,
        String(body.platformName || 'Desconhecida').slice(0, 60),
        String(body.packageName || '').slice(0, 120),
        nodesText.slice(0, 6_000),
        String(body.gateResult || '').slice(0, 240),
        String(body.parsed || '').slice(0, 600),
        capturedAt,
        nowIso
      );
      // Mantem o volume sob controle: guarda os 500 logs mais recentes.
      db.prepare(
        `DELETE FROM parse_diagnostics WHERE id NOT IN (SELECT id FROM parse_diagnostics ORDER BY created_at DESC LIMIT 500)`
      ).run();
      res.status(201).json({ ok: true, id });
    }
  );

  app.get(
    '/api/admin/parse-diagnostics',
    requireAdmin,
    requireAdminPermission((role) => canAccessSection(role, 'captures')),
    (req: AdminRequest, res) => {
      const page = queryInt(req.query.page, 1, 1, 1_000_000);
      const pageSize = queryInt(req.query.pageSize, 50, 1, 300);
      const offset = (page - 1) * pageSize;
      const where: string[] = ['1=1'];
      const params: Array<string | number> = [];
      if (req.query.platform) {
        where.push('p.platform_name = ?');
        params.push(String(req.query.platform));
      }
      if (req.query.gate) {
        where.push('p.gate_result LIKE ?');
        params.push(`%${String(req.query.gate)}%`);
      }
      const whereSql = where.join(' AND ');
      const total = (
        db.prepare(`SELECT COUNT(*) as c FROM parse_diagnostics p WHERE ${whereSql}`).get(...params) as {
          c: number;
        }
      ).c;
      const items = db
        .prepare(
          `SELECT p.id, p.driver_id, p.platform_name, p.package_name, p.nodes_text,
                  p.gate_result, p.parsed, p.captured_at, p.created_at,
                  d.username as driver_username, d.full_name as driver_full_name
             FROM parse_diagnostics p
             LEFT JOIN drivers d ON d.id = p.driver_id
             WHERE ${whereSql}
             ORDER BY p.created_at DESC
             LIMIT ? OFFSET ?`
        )
        .all(...params, pageSize, offset);
      res.json({ total, page, pageSize, items });
    }
  );

  app.delete(
    '/api/admin/captures',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission((role) => canAccessSection(role, 'captures')),
    (_req, res) => {
      const captures = db.prepare('DELETE FROM captures').run();
      const candidates = db.prepare('DELETE FROM platform_candidates').run();
      return res.json({
        ok: true,
        captures: Number(captures.changes),
        candidates: Number(candidates.changes),
      });
    }
  );

  app.delete(
    '/api/admin/captures/:id',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission((role) => canAccessSection(role, 'captures')),
    (req: AdminRequest, res) => {
      const result = db.prepare('DELETE FROM captures WHERE id = ?').run(req.params.id);
      if (Number(result.changes) === 0) {
        return res.status(404).json({ error: 'Print não encontrado.' });
      }
      return res.json({ ok: true });
    }
  );

  app.post('/api/v1/report', v1Limiter, requireAppToken, (req: AppRequest, res) => {
    const hwid = req.appUser!.hwid;
    const nowIso = new Date().toISOString();
    const appVersion = req.body?.appVersion ? String(req.body.appVersion) : undefined;
    const manufacturer = req.body?.manufacturer ? String(req.body.manufacturer) : null;
    const model = req.body?.model ? String(req.body.model) : null;
    const batteryPct =
      req.body?.batteryPct !== undefined && req.body?.batteryPct !== null
        ? Number(req.body.batteryPct)
        : null;
    const batteryCharging =
      req.body?.charging !== undefined ? (req.body.charging ? 1 : 0) : null;
    const accessibilityOk =
      req.body?.accessibilityOk !== undefined ? (req.body.accessibilityOk ? 1 : 0) : null;
    const overlayOk =
      req.body?.overlayOk !== undefined ? (req.body.overlayOk ? 1 : 0) : null;
    const isRooted =
      req.body?.isRooted !== undefined ? (req.body.isRooted ? 1 : 0) : null;
    const lat =
      req.body?.lat !== undefined && req.body?.lat !== null ? Number(req.body.lat) : null;
    const lng =
      req.body?.lng !== undefined && req.body?.lng !== null ? Number(req.body.lng) : null;

    if (hwid) {
      db.prepare(
        `UPDATE devices
         SET last_seen_at = ?,
             online = 1,
             app_version = COALESCE(?, app_version),
             manufacturer = COALESCE(?, manufacturer),
             model = COALESCE(?, model),
             battery_pct = COALESCE(?, battery_pct),
             battery_charging = COALESCE(?, battery_charging),
             accessibility_ok = COALESCE(?, accessibility_ok),
             overlay_ok = COALESCE(?, overlay_ok),
             is_rooted = COALESCE(?, is_rooted),
             lat = COALESCE(?, lat),
             lng = COALESCE(?, lng),
             location_updated_at = CASE WHEN ? IS NOT NULL AND ? IS NOT NULL THEN ? ELSE location_updated_at END
         WHERE hwid_hash = ?`
      ).run(
        nowIso,
        appVersion ?? null,
        manufacturer,
        model,
        batteryPct,
        batteryCharging,
        accessibilityOk,
        overlayOk,
        isRooted,
        lat,
        lng,
        lat,
        lng,
        nowIso,
        hwid
      );

      if (req.body?.recentDecision && typeof req.body.recentDecision === 'object') {
        const rd = req.body.recentDecision as Record<string, unknown>;
        db.prepare(
          `INSERT INTO device_events (id, hwid_hash, driver_id, decision, platform_id, platform_name, fare_brl, created_at)
           VALUES (?, ?, ?, ?, ?, ?, ?, ?)`
        ).run(
          crypto.randomUUID(),
          hwid,
          req.appUser!.portalType === 'DRIVER' ? req.appUser!.sub : null,
          String(rd.decision || 'Rejected'),
          rd.platformId ? String(rd.platformId) : null,
          rd.platformName ? String(rd.platformName) : null,
          rd.fareBrl !== undefined ? Number(rd.fareBrl) : null,
          nowIso
        );
      }
    }
    if (req.appUser!.portalType === 'DRIVER') {
      db.prepare('UPDATE drivers SET last_seen_at = ? WHERE id = ?').run(nowIso, req.appUser!.sub);
    }

    const flags = db
      .prepare('SELECT * FROM device_flags WHERE hwid_hash = ?')
      .get(hwid) as
      | { diagnostic_on: number; robot_auto_accept: number; robot_hard_locked: number }
      | undefined;

    const cfg = getAppConfigMap(db);
    const latest = db
      .prepare('SELECT * FROM app_releases ORDER BY version DESC LIMIT 1')
      .get() as { version: number; mandatory: number } | undefined;

    const access = resolveAppAccess(req.appUser!);
    const adminApp = isAdminAppToken(db, req.appUser);
    const licenseFeature = db
      .prepare(
        `SELECT robot_enabled FROM licenses
          WHERE driver_id = ? AND revoked = 0
          ORDER BY created_at DESC LIMIT 1`
      )
      .get(req.appUser!.sub) as { robot_enabled: number } | undefined;
    const robotEnabled = adminApp ? true : licenseFeature ? licenseFeature.robot_enabled !== 0 : true;
    const robotPolicy = resolveRobotPolicy(db, {
      driverId: req.appUser!.sub,
      hwid,
      isAdmin: adminApp,
    });
    const platforms = listCatalogForApp(db, {
      driverId: req.appUser!.portalType === 'DRIVER' ? req.appUser!.sub : null,
      isAdmin: adminApp,
    });

    const rotatedToken = signAppTokenEd25519({
      sub: req.appUser!.sub,
      hwid,
      portalType: req.appUser!.portalType,
      keyPrefix: req.appUser!.keyPrefix,
    });

    res.json({
      ok: true,
      token: rotatedToken,
      // Kill-switch: o app deve travar a interface quando blocked === true e
      // voltar a funcionar automaticamente quando o ADM liberar.
      blocked: access.blocked,
      blockCode: access.blocked ? access.code : null,
      blockMessage: access.blocked ? access.message : null,
      platforms,
      robotEnabled,
      role: adminApp ? 'admin' : 'driver',
      robotUnlocked: robotPolicy.unlocked,
      effectiveRobotDelayMs: robotPolicy.effectiveRobotDelayMs,
      robotPolicy,
      screenCaptureAuthorized: Boolean(flags?.diagnostic_on),
      printsEnabled: isDriverPrintsEnabled(db, printsDriverIdForAppUser(db, req.appUser)),
      prints_enabled: isDriverPrintsEnabled(db, printsDriverIdForAppUser(db, req.appUser)),
      flags: {
        diagnostic: Boolean(flags?.diagnostic_on),
        robotAutoAccept: flags ? Boolean(flags.robot_auto_accept) : true,
        robotHardLocked: Boolean(flags?.robot_hard_locked),
      },
      forceUpdate:
        Boolean(latest?.mandatory) ||
        Number(cfg.force_update_version || 0) > Number(req.body?.versionCode || 9999),
      updateDownloadUrl: cfg.update_download_url || '/api/v1/app/latest.apk',
      maintenance: Boolean(cfg.maintenance_mode),
      maintenanceMessage: cfg.maintenance_message || '',
      config: cfg,
    });
  });

  // Upload de print de oferta — somente se diagnostic_on = TRUE para o hwid_hash
  app.post('/api/v1/offer', v1Limiter, requireAppToken, denyIfBlocked, (req: AppRequest, res) => {
    const hwid = req.appUser!.hwid;
    const flags = db
      .prepare('SELECT diagnostic_on FROM device_flags WHERE hwid_hash = ?')
      .get(hwid) as { diagnostic_on: number } | undefined;

    if (!flags || flags.diagnostic_on !== 1) {
      return res.status(403).json({
        error: 'DIAGNOSTIC_DISABLED',
        message: 'Captura de prints não autorizada para este dispositivo.',
      });
    }

    if (req.appUser!.portalType !== 'DRIVER') {
      return res.status(403).json({ error: 'Apenas o app do motorista pode enviar ofertas.' });
    }
    // Nunca aceitar driverId do corpo: o dono vem exclusivamente do token.
    const driverId = req.appUser!.sub;
    if (req.body?.imageBase64 && !isDriverPrintsEnabled(db, driverId)) {
      return res.status(403).json({
        error: 'PRINTS_DISABLED',
        message: 'Captura de prints das corridas não está habilitada para este motorista.',
      });
    }

    const cfg = getAppConfigMap(db);
    const fareCents = Number(req.body?.fareCents || 0);
    const pickupKm = req.body?.pickupKm !== undefined ? Number(req.body.pickupKm) : null;
    const dropKm = req.body?.dropKm !== undefined ? Number(req.body.dropKm) : null;
    const etaMin = req.body?.etaMin !== undefined ? Number(req.body.etaMin) : null;

    const calc = calculateProfitability({
      fareCents,
      pickupKm,
      dropKm,
      etaMin,
      config: {
        custo_por_km: Number(cfg.default_custo_por_km ?? 1.2),
        rkm_min: Number(cfg.default_rkm_min ?? 1.8),
        rh_min: Number(cfg.default_rh_min ?? 25.0),
      },
    });

    const offerId = crypto.randomUUID();
    let imagePath: string | null = null;
    let imageBytes = 0;

    if (req.body?.imageBase64) {
      const decoded = decodeImageBase64(String(req.body.imageBase64), 4_000_000);
      if (!decoded) {
        return res.status(400).json({
          error: 'IMAGEM_INVÁLIDA',
          message: 'Envie uma imagem PNG ou JPEG de até 4 MB.',
        });
      }
      const buf = decoded.buffer;
      const saved = saveOfferImageFile(hwid, offerId, decoded.mime === 'image/png' ? 'png' : 'jpg', buf);
      imagePath = saved.imagePath;
      imageBytes = saved.bytes;
    }

    const nowIso = new Date().toISOString();
    db.prepare(
      `INSERT INTO offers (id, driver_id, hwid_hash, device_code, driver_key_prefix, platform_id, platform_name, package_name, fare_cents, pickup_km, drop_km, eta_min, pickup_address, drop_address, raw_text, card_bounds, image_path, image_bytes, lat, lng, calc, captured_at, created_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
    ).run(
      offerId,
      driverId,
      hwid,
      req.body?.deviceCode ?? null,
      req.appUser!.keyPrefix ?? null,
      req.body?.platformId ?? null,
      req.body?.platformName ?? null,
      req.body?.packageName ?? null,
      fareCents,
      pickupKm,
      dropKm,
      etaMin,
      req.body?.pickupAddress ?? null,
      req.body?.dropAddress ?? null,
      req.body?.rawText ?? null,
      req.body?.cardBounds ?? null,
      imagePath,
      imageBytes,
      req.body?.lat ?? null,
      req.body?.lng ?? null,
      JSON.stringify(calc),
      req.body?.capturedAt ?? nowIso,
      nowIso
    );

    enforceOfferRetention(db, hwid);
    res.status(201).json({ ok: true, id: offerId, calc });
  });

  // IA de leitura (NVIDIA NIM). A resposta e somente extracao/classificacao:
  // nunca devolve "aceitar"; os gates do app continuam decidindo.
  app.post('/api/v1/ai/offer-extract', v1Limiter, requireAppToken, denyIfBlocked, asyncHandler<AppRequest>(async (req, res) => {
    const driverId = req.appUser!.sub;
    if (!canUseAi(driverId)) {
      return res.status(429).json({
        error: 'AI_QUOTA_EXCEDIDA',
        message: 'Limite de 40 leituras de IA por hora. Use o leitor local.',
      });
    }
    const text = String(req.body?.text || '').trim();
    const result = await extractOfferWithAi(text);
    if (!result.ok) {
      return res.status(503).json({
        error: 'AI_INDISPONIVEL',
        message: result.error,
        model: NVIDIA_MODEL,
      });
    }
    res.json({
      ok: true,
      model: result.model,
      latencyMs: result.latencyMs,
      extraction: result.data,
    });
  }));

  /**
   * Catálogo visto pelo app. Com token de motorista, devolve somente as
   * plataformas habilitadas para ele em Motoristas -> Plataformas. Plataformas
   * novas chegam desligadas: o ADM libera caso a caso. Sem token (telas
   * públicas/logo cache) devolve o catálogo ativo inteiro.
   */
  app.get('/api/v1/platforms', v1Limiter, (req: AppRequest, res) => {
    let driverId: string | null = null;
    let isAdmin = false;
    const authHeader = req.headers.authorization;
    if (authHeader?.startsWith('Bearer ')) {
      const payload = verifyAppTokenEd25519(authHeader.slice(7).trim());
      if (payload?.portalType === 'DRIVER') {
        driverId = payload.sub;
        isAdmin = isAdminAppToken(db, payload);
      }
    }
    // Resolvedor único (catálogo dinâmico): o mesmo usado por /platforms/active
    // e pelo heartbeat. Inclui campos legados para APKs antigos.
    const items = listCatalogForApp(db, { driverId, isAdmin });
    return res.json({ items, version: `v4-${items.length}`, source: 'platforms_catalog' });
  });

  // Sync idempotente de corridas, jornadas e abastecimentos (driver_id sempre vem do token!)
  app.post('/api/v1/rides/sync', v1Limiter, requireAppToken, denyIfBlocked, (req: AppRequest, res) => {
    if (req.appUser!.portalType !== 'DRIVER') {
      return res.status(403).json({ error: 'Token de motorista obrigatório.' });
    }
    const driverId = req.appUser!.sub;
    const localId = Number(req.body?.localId);
    if (!Number.isFinite(localId)) {
      return res.status(400).json({ error: 'localId numérico obrigatório.' });
    }

    const id = crypto.randomUUID();
    const nowIso = new Date().toISOString();
    const rideStatus =
      req.body?.status === 'ignorada'
        ? 'ignorada'
        : String(req.body?.rideState || '').toUpperCase() === 'TOCADA'
          ? 'tocada'
          : 'aceita';
    const journeyLocalId = Number(req.body?.journeyLocalId);
    const capturedAt = req.body?.timestampMillis
      ? new Date(Number(req.body.timestampMillis)).toISOString()
      : req.body?.capturedAt ?? nowIso;
    db.prepare(
      `INSERT INTO rides (id, driver_id, local_id, platform, gross_amount, platform_fee, net_amount, distance_km, duration_min, pickup_dist_km, origin_text, destination_text, origin_neighborhood, destination_neighborhood, destination_risk, quality_rating, auto_accepted, status, journey_local_id, estimated_cost, net_profit, notes, capture_source, ride_state, captured_at, created_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
       ON CONFLICT(driver_id, local_id) DO UPDATE SET
         platform = excluded.platform,
         gross_amount = excluded.gross_amount,
         platform_fee = excluded.platform_fee,
         net_amount = excluded.net_amount,
         distance_km = excluded.distance_km,
         duration_min = excluded.duration_min,
         pickup_dist_km = excluded.pickup_dist_km,
         origin_text = excluded.origin_text,
         destination_text = excluded.destination_text,
         origin_neighborhood = excluded.origin_neighborhood,
         destination_neighborhood = excluded.destination_neighborhood,
         destination_risk = excluded.destination_risk,
         quality_rating = excluded.quality_rating,
         auto_accepted = excluded.auto_accepted,
         status = excluded.status,
         journey_local_id = excluded.journey_local_id,
         estimated_cost = excluded.estimated_cost,
         net_profit = excluded.net_profit,
         notes = excluded.notes,
         capture_source = excluded.capture_source,
         ride_state = excluded.ride_state,
         captured_at = excluded.captured_at`
    ).run(
      id,
      driverId,
      localId,
      req.body?.platform ?? 'Uber',
      Number(req.body?.grossAmount ?? 0),
      Number(req.body?.platformFeeAmount ?? req.body?.platformFee ?? 0),
      Number(req.body?.netPlatformAmount ?? req.body?.netAmount ?? 0),
      Number(req.body?.distanceKm ?? 0),
      Number(req.body?.durationMinutes ?? req.body?.durationMin ?? 0),
      req.body?.pickupDistanceKm ?? req.body?.pickupDistKm ?? null,
      req.body?.originText ?? null,
      req.body?.destinationText ?? null,
      req.body?.originNeighborhood ?? null,
      req.body?.destinationNeighborhood ?? null,
      req.body?.destinationRisk ?? null,
      req.body?.qualityRating ?? null,
      req.body?.autoAccepted ? 1 : 0,
      rideStatus,
      Number.isFinite(journeyLocalId) ? journeyLocalId : null,
      Number(req.body?.estimatedCostBrl ?? 0),
      Number(req.body?.estimatedNetProfitBrl ?? 0),
      req.body?.notes ?? null,
      req.body?.captureSource ?? null,
      req.body?.rideState ?? null,
      capturedAt,
      nowIso
    );

    const savedRide = db
      .prepare('SELECT id FROM rides WHERE driver_id = ? AND local_id = ?')
      .get(driverId, localId) as { id: string } | undefined;
    let anomaly: unknown = null;
    if (savedRide) {
      try {
        anomaly = detectRideAnomaly(db, savedRide.id, { hwid: req.appUser?.hwid ?? null });
      } catch {
        anomaly = null;
      }
    }
    res.json({ ok: true, driverId, localId, anomaly });
  });

  app.post('/api/v1/journeys/sync', v1Limiter, requireAppToken, denyIfBlocked, (req: AppRequest, res) => {
    if (req.appUser!.portalType !== 'DRIVER') {
      return res.status(403).json({ error: 'Token de motorista obrigatório.' });
    }
    const driverId = req.appUser!.sub;
    const localId = Number(req.body?.localId);
    if (!Number.isFinite(localId)) {
      return res.status(400).json({ error: 'localId obrigatório.' });
    }

    const startedAt = req.body?.startedAtMillis
      ? new Date(Number(req.body.startedAtMillis)).toISOString()
      : new Date().toISOString();
    const endedAt = req.body?.endedAtMillis
      ? new Date(Number(req.body.endedAtMillis)).toISOString()
      : null;

    db.prepare(
      `INSERT INTO journeys (
         id, driver_id, local_id, status, start_odometer, end_odometer, distance_km,
         started_at, ended_at, total_paused_millis, gps_distance_km, distance_source,
         fixed_daily_cost_brl
       )
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
       ON CONFLICT(driver_id, local_id) DO UPDATE SET
         status = excluded.status,
         end_odometer = COALESCE(excluded.end_odometer, journeys.end_odometer),
         distance_km = COALESCE(excluded.distance_km, journeys.distance_km),
         ended_at = COALESCE(excluded.ended_at, journeys.ended_at),
         total_paused_millis = COALESCE(excluded.total_paused_millis, journeys.total_paused_millis),
         gps_distance_km = COALESCE(excluded.gps_distance_km, journeys.gps_distance_km),
         distance_source = COALESCE(excluded.distance_source, journeys.distance_source),
         fixed_daily_cost_brl = COALESCE(excluded.fixed_daily_cost_brl, journeys.fixed_daily_cost_brl)`
    ).run(
      crypto.randomUUID(),
      driverId,
      localId,
      req.body?.status ?? 'ACTIVE',
      req.body?.startOdometerKm ?? null,
      req.body?.endOdometerKm ?? null,
      req.body?.distanceKm ?? null,
      startedAt,
      endedAt,
      req.body?.totalPausedMillis ?? null,
      req.body?.gpsDistanceKm ?? null,
      req.body?.distanceSource ?? null,
      req.body?.fixedDailyCostBrl ?? null
    );

    res.json({ ok: true, driverId, localId });
  });

  app.post('/api/v1/fuelings/sync', v1Limiter, requireAppToken, denyIfBlocked, (req: AppRequest, res) => {
    if (req.appUser!.portalType !== 'DRIVER') {
      return res.status(403).json({ error: 'Token de motorista obrigatório.' });
    }
    const driverId = req.appUser!.sub;
    const localId = Number(req.body?.localId);
    if (!Number.isFinite(localId)) {
      return res.status(400).json({ error: 'localId obrigatório.' });
    }

    db.prepare(
      `INSERT INTO fuelings (
         id, driver_id, local_id, liters, total_paid, price_per_liter, odometer_km,
         fuel_type, station_name, is_electric_charge, journey_local_id, timestamp_millis
       )
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
       ON CONFLICT(driver_id, local_id) DO UPDATE SET
         liters = excluded.liters,
         total_paid = excluded.total_paid,
         price_per_liter = excluded.price_per_liter,
         odometer_km = COALESCE(excluded.odometer_km, fuelings.odometer_km),
         fuel_type = COALESCE(excluded.fuel_type, fuelings.fuel_type),
         station_name = COALESCE(excluded.station_name, fuelings.station_name),
         is_electric_charge = COALESCE(excluded.is_electric_charge, fuelings.is_electric_charge),
         journey_local_id = COALESCE(excluded.journey_local_id, fuelings.journey_local_id),
         timestamp_millis = excluded.timestamp_millis`
    ).run(
      crypto.randomUUID(),
      driverId,
      localId,
      req.body?.liters ?? 0,
      req.body?.totalPaid ?? 0,
      req.body?.pricePerLiter ?? 0,
      req.body?.odometerKm ?? null,
      req.body?.fuelType ?? null,
      req.body?.stationName ?? null,
      req.body?.isElectricCharge == null ? null : req.body.isElectricCharge ? 1 : 0,
      req.body?.journeyLocalId ?? null,
      req.body?.timestampMillis ?? Date.now()
    );

    res.json({ ok: true, driverId, localId });
  });

  // -------------------------------------------------------------------------
  // Backup/restauração dos dados locais do app por motorista
  // (tabela driver_snapshots, uma linha por driver_id).
  // O driver_id vem SEMPRE do token Ed25519 autenticado — nunca do corpo.
  // -------------------------------------------------------------------------

  app.get('/api/v1/backup', v1Limiter, requireAppToken, denyIfBlocked, (req: AppRequest, res) => {
    res.set('Cache-Control', 'private, no-store');
    if (req.appUser!.portalType !== 'DRIVER') {
      return res.status(403).json({ error: 'Token de motorista obrigatório.' });
    }
    const row = db
      .prepare(
        `SELECT schema_version, reason, snapshot_json, client_updated_at, updated_at
         FROM driver_snapshots WHERE driver_id = ?`
      )
      .get(req.appUser!.sub) as
      | {
          schema_version: number;
          reason: string;
          snapshot_json: string;
          client_updated_at: number;
          updated_at: string;
        }
      | undefined;
    if (!row) {
      // Recuperação de contas antigas: se nunca houve snapshot, monta um a
      // partir das tabelas canônicas do painel. Só corridas REGISTRADAS
      // entram; ofertas TOCADAS continuam apenas na base de aprendizado.
      const driverId = req.appUser!.sub;
      const rides = db
        .prepare(
          `SELECT local_id, platform, gross_amount, platform_fee, net_amount,
                  distance_km, duration_min, pickup_dist_km, origin_text,
                  destination_text, origin_neighborhood, destination_neighborhood,
                  destination_risk, quality_rating, auto_accepted, captured_at,
                  journey_local_id, estimated_cost, net_profit, notes,
                  capture_source
             FROM rides
            WHERE driver_id = ?
              AND (
                ride_state = 'REGISTRADA'
                OR COALESCE(status, 'aceita') = 'aceita'
                OR (
                  ride_state = 'TOCADA'
                  AND journey_local_id IN (
                    SELECT local_id FROM journeys
                     WHERE driver_id = ?
                       AND status IN ('ACTIVE', 'PAUSED')
                       AND ended_at IS NULL
                  )
                )
              )
            ORDER BY captured_at ASC`
        )
        .all(driverId, driverId) as Array<Record<string, unknown>>;
      const journeys = db
        .prepare(
          `SELECT local_id, status, start_odometer, end_odometer, distance_km,
                  started_at, ended_at
             FROM journeys WHERE driver_id = ? ORDER BY started_at ASC`
        )
        .all(driverId) as Array<Record<string, unknown>>;
      const fuelings = db
        .prepare(
          `SELECT local_id, liters, total_paid, price_per_liter, odometer_km,
                  fuel_type, station_name, is_electric_charge, timestamp_millis
             FROM fuelings WHERE driver_id = ? ORDER BY timestamp_millis ASC`
        )
        .all(driverId) as Array<Record<string, unknown>>;
      if (rides.length > 0 || journeys.length > 0 || fuelings.length > 0) {
        const millis = (value: unknown): number => {
          const parsed = Date.parse(String(value || ''));
          return Number.isFinite(parsed) ? parsed : Date.now();
        };
        const snapshot = {
          schemaVersion: 1,
          exportedAtMillis: Date.now(),
          journeys: journeys.map((j) => ({
            id: Number(j.local_id || 0),
            driverId,
            status: String(j.status || 'FINISHED'),
            startOdometerKm: Number(j.start_odometer || 0),
            endOdometerKm: j.end_odometer == null ? null : Number(j.end_odometer),
            startedAtMillis: millis(j.started_at),
            endedAtMillis: j.ended_at == null ? null : millis(j.ended_at),
            distanceKm: Number(j.distance_km || 0),
            syncStatus: 'SYNCED',
            distanceSource: 'ODOMETRO'
          })),
          rides: rides.map((r) => snapshotRideFromPanelRow(driverId, r)),
          fuelings: fuelings.map((f) => ({
            id: Number(f.local_id || 0),
            driverId,
            liters: Number(f.liters || 0),
            totalPaid: Number(f.total_paid || 0),
            pricePerLiter: Number(f.price_per_liter || 0),
            odometerKm: f.odometer_km == null ? null : Number(f.odometer_km),
            fuelType: String(f.fuel_type || 'Gasolina Comum'),
            stationName: String(f.station_name || ''),
            timestampMillis: Number(f.timestamp_millis || Date.now()),
            syncStatus: 'SYNCED',
            isElectricCharge: Boolean(f.is_electric_charge)
          })),
          expenses: [],
          vehicleProfile: null,
          neighborhoods: [],
          config: null
        };
        return res.json({
          schemaVersion: 1,
          reason: 'server_recovery',
          snapshot,
          clientUpdatedAt: 0,
          updatedAt: new Date().toISOString()
        });
      }
      return res.status(404).json({ error: 'Nenhum backup encontrado.' });
    }
    return res.json({
      schemaVersion: row.schema_version,
      reason: row.reason,
      // Mesmo com snapshot antigo gravado, o painel devolve as TOCADAS do
      // turno aberto: o app nunca deve "perder" o histórico por reinstalação.
      snapshot: mergeOpenShiftTouchedRides(
        db,
        req.appUser!.sub,
        parseStoredSnapshot(row.snapshot_json)
      ),
      clientUpdatedAt: row.client_updated_at,
      updatedAt: row.updated_at,
    });
  });

  app.put('/api/v1/backup', v1Limiter, requireAppToken, denyIfBlocked, (req: AppRequest, res) => {
    if (req.appUser!.portalType !== 'DRIVER') {
      return res.status(403).json({ error: 'Token de motorista obrigatório.' });
    }
    const driverId = req.appUser!.sub;

    const parsed = parseSnapshotPayload(req.body?.snapshot);
    if (!parsed.ok) return res.status(400).json({ error: parsed.error });

    const schemaVersion = Number(req.body?.schemaVersion ?? 1);
    if (!Number.isInteger(schemaVersion) || schemaVersion < 1) {
      return res.status(400).json({ error: 'schemaVersion deve ser um inteiro positivo.' });
    }
    const reason = cleanText(req.body?.reason ?? 'auto', 32) || 'auto';

    // Last-write-wins: se o app informa clientUpdatedAt (epoch ms) e o painel já
    // guarda um backup mais novo, recusa com 409 para o reenvio antigo não
    // apagar o backup atual. Sem clientUpdatedAt, mantém o comportamento
    // anterior (upsert direto) e preserva o client_updated_at existente.
    const clientUpdatedAtRaw = req.body?.clientUpdatedAt;
    const hasClientUpdatedAt = clientUpdatedAtRaw !== undefined && clientUpdatedAtRaw !== null;
    let clientUpdatedAt = 0;
    if (hasClientUpdatedAt) {
      clientUpdatedAt = Number(clientUpdatedAtRaw);
      if (!Number.isInteger(clientUpdatedAt) || clientUpdatedAt < 0) {
        return res.status(400).json({ error: 'clientUpdatedAt deve ser um epoch em milissegundos.' });
      }
    }
    const existing = db
      .prepare('SELECT client_updated_at FROM driver_snapshots WHERE driver_id = ?')
      .get(driverId) as { client_updated_at: number } | undefined;
    if (hasClientUpdatedAt && existing && existing.client_updated_at > clientUpdatedAt) {
      return res.status(409).json({ error: 'Backup mais novo já existe.' });
    }
    const storedClientUpdatedAt = hasClientUpdatedAt
      ? clientUpdatedAt
      : (existing?.client_updated_at ?? 0);

    const updatedAt = new Date().toISOString();
    db.prepare(
      `INSERT INTO driver_snapshots (driver_id, schema_version, reason, snapshot_json, client_updated_at, updated_at)
       VALUES (?, ?, ?, ?, ?, ?)
       ON CONFLICT(driver_id) DO UPDATE SET
         schema_version = excluded.schema_version,
         reason = excluded.reason,
         snapshot_json = excluded.snapshot_json,
         client_updated_at = excluded.client_updated_at,
         updated_at = excluded.updated_at`
    ).run(driverId, schemaVersion, reason, parsed.json, storedClientUpdatedAt, updatedAt);

    logAuditEvent(db, {
      actorId: driverId,
      actorRole: 'DRIVER',
      action: 'driver.backup_saved',
      meta: { reason, bytes: Buffer.byteLength(parsed.json, 'utf8') },
    });

    return res.json({ ok: true, updatedAt });
  });

  // Fecha o turno: cada chamada cria uma linha de histórico em
  // driver_shift_closures ({ journeyLocalId, summary, snapshot }).
  // NÃO altera driver_snapshots (backup completo do app).
  app.post('/api/v1/shifts/close', v1Limiter, requireAppToken, denyIfBlocked, (req: AppRequest, res) => {
    if (req.appUser!.portalType !== 'DRIVER') {
      return res.status(403).json({ error: 'Token de motorista obrigatório.' });
    }
    const driverId = req.appUser!.sub;

    const journeyLocalId = Number(req.body?.journeyLocalId);
    const summary = req.body?.summary;
    const hasSummary = summary !== undefined && summary !== null;
    if (hasSummary && (typeof summary !== 'object' || Array.isArray(summary))) {
      return res.status(400).json({ error: 'summary deve ser um objeto.' });
    }
    if (!Number.isFinite(journeyLocalId) && !hasSummary && req.body?.snapshot === undefined) {
      return res.status(400).json({ error: 'Informe journeyLocalId, summary ou snapshot.' });
    }

    let summaryJson: string | null = null;
    if (hasSummary) {
      try {
        summaryJson = JSON.stringify(summary);
      } catch {
        return res.status(400).json({ error: 'summary não pôde ser serializado.' });
      }
      if (Buffer.byteLength(summaryJson, 'utf8') > MAX_SNAPSHOT_BYTES) {
        return res.status(400).json({ error: 'Resumo do turno excede o limite de 8 MB.' });
      }
    }

    let snapshotJson: string | null = null;
    if (req.body?.snapshot !== undefined && req.body?.snapshot !== null) {
      const parsed = parseSnapshotPayload(req.body.snapshot);
      if (!parsed.ok) return res.status(400).json({ error: parsed.error });
      snapshotJson = parsed.json;
    }

    const closedAt = new Date().toISOString();
    // Idempotente por (driver_id, journey_local_id): reenvio do mesmo turno
    // não cria outro fechamento financeiro.
    db.prepare(
      `INSERT OR IGNORE INTO driver_shift_closures
         (driver_id, journey_local_id, summary_json, snapshot_json, closed_at, created_at)
       VALUES (?, ?, ?, ?, ?, ?)`
    ).run(
      driverId,
      Number.isInteger(journeyLocalId) ? journeyLocalId : null,
      summaryJson,
      snapshotJson,
      closedAt,
      closedAt
    );
    // Retenção: mantém os 30 fechamentos mais recentes por motorista.
    db.prepare(
      `DELETE FROM driver_shift_closures
       WHERE driver_id = ?
         AND id NOT IN (
           SELECT id FROM driver_shift_closures
           WHERE driver_id = ?
           ORDER BY closed_at DESC, id DESC
           LIMIT 30
         )`
    ).run(driverId, driverId);

    logAuditEvent(db, {
      actorId: driverId,
      actorRole: 'DRIVER',
      action: 'driver.shift_closed',
      meta: {
        journeyLocalId: Number.isInteger(journeyLocalId) ? journeyLocalId : null,
        hasSummary,
        hasSnapshot: snapshotJson !== null,
      },
    });

    return res.json({ ok: true, updatedAt: closedAt });
  });

  app.get('/api/v1/mural', v1Limiter, requireAppToken, denyIfBlocked, (_req, res) => {
    const posts = db.prepare('SELECT * FROM mural_posts ORDER BY published_at DESC LIMIT 20').all();
    res.json({ items: posts });
  });

  app.get('/api/v1/notifications', v1Limiter, requireAppToken, denyIfBlocked, (req: AppRequest, res) => {
    // Isolamento estrito por driver_id do token autenticado
    const items = db
      .prepare('SELECT * FROM notifications WHERE driver_id = ? ORDER BY created_at DESC LIMIT 50')
      .all(req.appUser!.sub);
    res.json({ items });
  });

  // Servico de mapas proprio (OpenStreetMap + cache local, sem Google).
  app.get('/api/v1/geo/search', v1Limiter, asyncHandler(async (req, res) => {
    const q = String(req.query.q || '').trim();
    if (q.length < 3) return res.status(400).json({ error: 'Informe pelo menos 3 letras.' });
    const result = await searchAddressDetailed(db, q, 6);
    if (result.places.length === 0 && result.failures.length > 0) {
      return res.status(503).json({
        error: 'GEO_INDISPONIVEL',
        message: 'Os provedores de endereço estão indisponíveis. Tente novamente em instantes.',
        failures: result.failures,
      });
    }
    return res.json({ items: result.places });
  }));

  app.get('/api/v1/geo/route', v1Limiter, asyncHandler(async (req, res) => {
    const fromLat = Number(req.query.fromLat);
    const fromLon = Number(req.query.fromLon);
    const toLat = Number(req.query.toLat);
    const toLon = Number(req.query.toLon);
    if (![fromLat, fromLon, toLat, toLon].every((v) => Number.isFinite(v))) {
      return res.status(400).json({ error: 'Informe fromLat, fromLon, toLat e toLon.' });
    }
    try {
      const cfg = getAppConfigMap(db);
      const osrmOverride = typeof cfg.geo_osrm_url === 'string' ? cfg.geo_osrm_url : undefined;
      const route = await routeBetween(db, fromLat, fromLon, toLat, toLon, osrmOverride);
      if (!route) return res.status(404).json({ error: 'Rota não encontrada.' });
      return res.json(route);
    } catch (err) {
      return res.status(502).json({
        error: 'GEO_UNAVAILABLE',
        message: err instanceof Error ? err.message : 'Rota indisponível.',
      });
    }
  }));

  // Rota por endereco: o app chama isto antes das APIs publicas para usar o
  // cache do painel e o OSRM local (baixa latencia).
  app.post('/api/v1/geo/address-route', v1Limiter, asyncHandler(async (req, res) => {
    const body = req.body ?? {};
    const origin = String(body.origin || '').trim();
    const destination = String(body.destination || '').trim();
    const cityBias = String(body.cityBias || '').trim();
    if (origin.length < 3 || destination.length < 3) {
      return res.status(400).json({ error: 'Informe origin e destination com pelo menos 3 letras.' });
    }
    const startedAt = Date.now();
    try {
      const cfg = getAppConfigMap(db);
      const osrmOverride = typeof cfg.geo_osrm_url === 'string' ? cfg.geo_osrm_url : undefined;
      const result = await routeAddresses(db, origin, destination, cityBias, osrmOverride);
      if (!result) {
        return res.status(404).json({
          error: 'GEO_NOT_FOUND',
          message: 'Não localizei um dos endereços ou a rota.',
          ms: Date.now() - startedAt,
        });
      }
      return res.json({
        origin: result.origin,
        destination: result.destination,
        route: result.route,
        provider: 'RodaNorte/OSRM',
        ms: Date.now() - startedAt,
      });
    } catch (err) {
      if (err instanceof GeoProviderError) {
        return res.status(503).json({
          error: 'GEO_INDISPONIVEL',
          message: 'Os provedores de endereço estão indisponíveis. Tente novamente em instantes.',
          failures: err.failures,
          ms: Date.now() - startedAt,
        });
      }
      return res.status(502).json({
        error: 'GEO_UNAVAILABLE',
        message: err instanceof Error ? err.message : 'Rota indisponível.',
        ms: Date.now() - startedAt,
      });
    }
  }));

  // Plano completo: enderecos -> coordenadas -> rota -> decisao.
  app.post('/api/v1/geo/plan', v1Limiter, asyncHandler(async (req, res) => {
    const body = req.body ?? {};
    const currentPickupAddress = String(body.currentPickupAddress || '').trim();
    const currentDropoffAddress = String(body.currentDropoffAddress || '').trim();
    const newPickupAddress = String(body.newPickupAddress || '').trim();
    if (!currentPickupAddress || !currentDropoffAddress || !newPickupAddress) {
      return res.status(400).json({
        error: 'Informe currentPickupAddress, currentDropoffAddress e newPickupAddress.',
      });
    }

    const startedAt = Date.now();
    const [originResult, dropoffResult, nextResult] = await Promise.all([
      searchAddressDetailed(db, currentPickupAddress, 1),
      searchAddressDetailed(db, currentDropoffAddress, 1),
      searchAddressDetailed(db, newPickupAddress, 1),
    ]);
    const origin = originResult.places;
    const dropoff = dropoffResult.places;
    const next = nextResult.places;
    const missing = [
      origin.length === 0 ? 'currentPickupAddress' : null,
      dropoff.length === 0 ? 'currentDropoffAddress' : null,
      next.length === 0 ? 'newPickupAddress' : null,
    ].filter(Boolean) as string[];

    if (missing.length > 0) {
      const failureByField: Record<string, number> = {
        currentPickupAddress: originResult.failures.length,
        currentDropoffAddress: dropoffResult.failures.length,
        newPickupAddress: nextResult.failures.length,
      };
      const outage = missing.some((field) => (failureByField[field] || 0) > 0);
      if (outage) {
        return res.status(503).json({
          error: 'GEO_INDISPONIVEL',
          message:
            'Não foi possível consultar os provedores de endereço agora. Tente novamente em instantes.',
          missing,
          failures: [
            ...originResult.failures,
            ...dropoffResult.failures,
            ...nextResult.failures,
          ],
          ms: Date.now() - startedAt,
        });
      }
      return res.status(422).json({
        error: 'GEO_NOT_FOUND',
        message: `Não localizei: ${missing.join(', ')}.`,
        missing,
        ms: Date.now() - startedAt,
      });
    }

    const cfg = getAppConfigMap(db);
    const osrmOverride = typeof cfg.geo_osrm_url === 'string' ? cfg.geo_osrm_url : undefined;
    const route = await routeBetween(
      db,
      dropoff[0].lat,
      dropoff[0].lon,
      next[0].lat,
      next[0].lon,
      osrmOverride
    ).catch(() => null);

    const decision = evaluateEnroute({
      currentPickup: { lat: origin[0].lat, lon: origin[0].lon },
      currentDropoff: { lat: dropoff[0].lat, lon: dropoff[0].lon },
      newPickup: { lat: next[0].lat, lon: next[0].lon },
      maxDetourKm: Number(body.maxDetourKm) || undefined,
      maxAfterDropoffKm: Number(body.maxAfterDropoffKm) || undefined,
      maxBehindKm: Number(body.maxBehindKm) || undefined,
    });

    return res.json({
      points: { origin: origin[0], dropoff: dropoff[0], next: next[0] },
      routeDropoffToNext: route,
      decision,
      ms: Date.now() - startedAt,
    });
  }));

  // Decisao do robo engatilhado (2a corrida durante a atual).
  app.post('/api/v1/geo/enroute', v1Limiter, (req, res) => {
    const body = req.body ?? {};
    const point = (value: unknown): { lat: number; lon: number } | null => {
      const o = value as { lat?: unknown; lon?: unknown } | undefined;
      const lat = Number(o?.lat);
      const lon = Number(o?.lon);
      return Number.isFinite(lat) && Number.isFinite(lon) ? { lat, lon } : null;
    };
    const currentPickup = point(body.currentPickup);
    const currentDropoff = point(body.currentDropoff);
    const newPickup = point(body.newPickup);
    if (!currentPickup || !currentDropoff || !newPickup) {
      return res.status(400).json({
        error: 'Informe currentPickup, currentDropoff e newPickup com lat/lon.',
      });
    }
    return res.json(
      evaluateEnroute({
        currentPickup,
        currentDropoff,
        newPickup,
        maxDetourKm: Number(body.maxDetourKm) || undefined,
        maxAfterDropoffKm: Number(body.maxAfterDropoffKm) || undefined,
        maxBehindKm: Number(body.maxBehindKm) || undefined,
      })
    );
  });

  // Diagnostico do servico de mapas (para a bateria de testes).
  app.get('/api/v1/geo/health', v1Limiter, (_req, res) => {
    const cfg = getAppConfigMap(db);
    res.json({
      ok: true,
      osrmUrl: (typeof cfg.geo_osrm_url === 'string' && cfg.geo_osrm_url) || process.env.GEO_OSRM_URL || 'https://router.project-osrm.org',
      photonUrl: process.env.GEO_PHOTON_URL || 'https://photon.komoot.io',
      nominatimUrl: process.env.GEO_NOMINATIM_URL || 'https://nominatim.openstreetmap.org',
      geocoderUrl: process.env.GEO_NOMINATIM_URL || 'https://nominatim.openstreetmap.org',
      preferLocal: process.env.GEO_PREFER_LOCAL === '1',
    });
  });

  // Aponta o painel para o OSRM local (tunel do PC) sem alterar o servidor.
  app.post(
    '/api/admin/geo/config',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(canManageAdmins),
    (req: AdminRequest, res) => {
      const osrmUrl = String(req.body?.osrmUrl || '').trim();
      if (osrmUrl && !/^https?:\/\//i.test(osrmUrl)) {
        return res.status(400).json({ error: 'Informe uma URL http(s) válida.' });
      }
      db.prepare(
        `INSERT INTO app_config (key, value, updated_at) VALUES ('geo_osrm_url', ?, ?)
         ON CONFLICT(key) DO UPDATE SET value = excluded.value, updated_at = excluded.updated_at`
      ).run(JSON.stringify(osrmUrl), new Date().toISOString());
      logAuditEvent(db, {
        actorId: req.admin!.sub,
        actorName: req.admin!.username,
        actorRole: req.admin!.role,
        action: 'geo.config',
        meta: { osrmUrl },
      });
      return res.json({ ok: true, osrmUrl });
    }
  );

  // Dados de corridas em texto (aba "bloco de notas" / cruzamento IA).
  app.get(
    '/api/admin/rides-data',
    requireAdmin,
    requireAdminPermission(
      (r) =>
        canAccessSection(r, 'rides-data') ||
        canAccessSection(r, 'offers') ||
        canAccessSection(r, 'dashboard')
    ),
    (req: AdminRequest, res) => {
      const limit = queryInt(req.query.limit, 2000, 1, 5000);
      const items = db
        .prepare(
          `SELECT r.id, r.local_id, r.captured_at, r.created_at, r.platform, r.gross_amount,
                  r.platform_fee, r.net_amount, r.distance_km, r.duration_min, r.pickup_dist_km,
                  r.origin_text, r.destination_text, r.origin_neighborhood, r.destination_neighborhood,
                  r.destination_risk, r.quality_rating, r.auto_accepted, r.status, r.ride_state,
                  d.username as driver_username, d.full_name as driver_full_name
             FROM rides r
             LEFT JOIN drivers d ON d.id = r.driver_id
            ORDER BY r.captured_at DESC
            LIMIT ?`
        )
        .all(limit);
      res.json({ total: items.length, items });
    }
  );
  // =========================================================================
  // HISTÓRICO DE TURNOS (fechamento de jornada)
  // =========================================================================
  const shiftMonthBounds = (year: number, month: number) => {
    const pad = (n: number) => String(n).padStart(2, '0');
    const start = `${year}-${pad(month)}-01`;
    const end = month === 12 ? `${year + 1}-01-01` : `${year}-${pad(month + 1)}-01`;
    return { start, end };
  };

  const shiftSummaryRows = (
    year: number,
    month: number,
    driverId: string
  ): Array<Record<string, unknown>> => {
    const { start, end } = shiftMonthBounds(year, month);
    const params: string[] = [start, end];
    const driverFilter = driverId ? ' AND j.driver_id = ?' : '';
    if (driverId) params.push(driverId);
    return db
      .prepare(
        `SELECT j.id AS shift_id,
                j.local_id AS journey_local_id,
                j.driver_id,
                d.username AS driver_username,
                d.full_name AS driver_full_name,
                j.started_at,
                j.ended_at,
                j.status,
                j.start_odometer,
                j.end_odometer,
                COALESCE(j.distance_km, 0) AS journey_distance_km,
                COUNT(r.id) AS rides_count,
                COALESCE(SUM(r.gross_amount), 0) AS gross_amount,
                COALESCE(SUM(r.platform_fee), 0) AS platform_fee,
                COALESCE(SUM(r.net_amount), 0) AS net_amount,
                COALESCE(SUM(r.estimated_cost), 0) AS estimated_cost,
                COALESCE(SUM(r.net_profit), 0) AS net_profit,
                COALESCE(SUM(r.distance_km), 0) AS rides_distance_km,
                COALESCE(SUM(r.duration_min), 0) AS rides_duration_min,
                COALESCE(SUM(r.auto_accepted), 0) AS auto_accepted
           FROM journeys j
           LEFT JOIN drivers d ON d.id = j.driver_id
           LEFT JOIN rides r
             ON r.driver_id = j.driver_id
            AND r.journey_local_id = j.local_id
            AND COALESCE(r.status, 'aceita') = 'aceita'
          WHERE j.status = 'FINISHED'
            AND date(j.started_at, '-3 hours') >= ?
            AND date(j.started_at, '-3 hours') < ?${driverFilter}
          GROUP BY j.id
          ORDER BY j.started_at DESC`
      )
      .all(...params) as Array<Record<string, unknown>>;
  };

  const shiftRides = (driverId: string, journeyLocalId: number): Array<Record<string, unknown>> =>
    db
      .prepare(
        `SELECT id, local_id, platform, gross_amount, platform_fee, net_amount, distance_km,
                duration_min, pickup_dist_km, origin_text, destination_text, origin_neighborhood,
                destination_neighborhood, destination_risk, quality_rating, auto_accepted, status,
                estimated_cost, net_profit, notes, capture_source, ride_state, captured_at
           FROM rides
          WHERE driver_id = ? AND journey_local_id = ? AND COALESCE(status, 'aceita') = 'aceita'
          ORDER BY captured_at ASC`
      )
      .all(driverId, journeyLocalId) as Array<Record<string, unknown>>;

  app.get(
    '/api/admin/shift-history/export',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'rides-data') || canAccessSection(r, 'dashboard')),
    (req: AdminRequest, res) => {
      const now = new Date();
      const year = Math.max(2000, Math.min(2100, Number(req.query.year) || now.getFullYear()));
      const month = Math.max(1, Math.min(12, Number(req.query.month) || now.getMonth() + 1));
      const driverId = String(req.query.driverId || '').trim();
      const format = String(req.query.format || 'json').toLowerCase();
      const shifts: any[] = shiftSummaryRows(year, month, driverId).map((raw) => {
        const shift = raw as Record<string, any>;
        return {
          ...shift,
          rides: shiftRides(String(shift.driver_id), Number(shift.journey_local_id)),
        };
      });
      const totals = shifts.reduce(
        (acc, shift) => {
          acc.rides += Number(shift.rides_count || 0);
          acc.grossBrl += Number(shift.gross_amount || 0);
          acc.netBrl += Number(shift.net_amount || 0);
          acc.feesBrl += Number(shift.platform_fee || 0);
          acc.costBrl += Number(shift.estimated_cost || 0);
          acc.profitBrl += Number(shift.net_profit || 0);
          acc.km += Number(shift.journey_distance_km || 0);
          return acc;
        },
        { rides: 0, grossBrl: 0, netBrl: 0, feesBrl: 0, costBrl: 0, profitBrl: 0, km: 0 }
      );
      const archive = {
        generatedAt: new Date().toISOString(),
        year,
        month,
        driverId: driverId || null,
        totals,
        shifts,
      };

      if (format === 'csv') {
        const header = [
          'shift_id', 'inicio_turno', 'fim_turno', 'motorista', 'plataforma',
          'bruto', 'taxa', 'liquido', 'km', 'minutos', 'embarque_km', 'origem', 'destino',
          'bairro_origem', 'bairro_destino', 'risco', 'auto_aceite', 'custo', 'lucro',
          'capturada_em',
        ];
        const csvCell = (value: unknown) => {
          const text = value == null ? '' : String(value);
          return /[",;\n\r]/.test(text) ? `"${text.replace(/"/g, '""')}"` : text;
        };
        const lines = [header.join(';')];
        for (const shift of shifts) {
          for (const ride of shift.rides as Array<Record<string, unknown>>) {
            lines.push(
              [
                shift.shift_id,
                shift.started_at,
                shift.ended_at,
                shift.driver_full_name || shift.driver_username || shift.driver_id,
                ride.platform,
                ride.gross_amount,
                ride.platform_fee,
                ride.net_amount,
                ride.distance_km,
                ride.duration_min,
                ride.pickup_dist_km,
                ride.origin_text,
                ride.destination_text,
                ride.origin_neighborhood,
                ride.destination_neighborhood,
                ride.destination_risk,
                ride.auto_accepted,
                ride.estimated_cost,
                ride.net_profit,
                ride.captured_at,
              ].map(csvCell).join(';')
            );
          }
        }
        const safeDriver = driverId ? `-${driverId.slice(0, 8)}` : '';
        res.setHeader('Content-Type', 'text/csv; charset=utf-8');
        res.setHeader(
          'Content-Disposition',
          `attachment; filename="rodanorte-turnos-${year}-${String(month).padStart(2, '0')}${safeDriver}.csv"`
        );
        return res.send(`\uFEFF${lines.join('\n')}`);
      }

      const safeDriver = driverId ? `-${driverId.slice(0, 8)}` : '';
      res.setHeader('Content-Type', 'application/json; charset=utf-8');
      res.setHeader(
        'Content-Disposition',
        `attachment; filename="rodanorte-turnos-${year}-${String(month).padStart(2, '0')}${safeDriver}.json"`
      );
      res.send(JSON.stringify(archive, null, 2));
    }
  );

  app.get(
    '/api/admin/shift-history',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'rides-data') || canAccessSection(r, 'dashboard')),
    (req: AdminRequest, res) => {
      const now = new Date();
      const year = Math.max(2000, Math.min(2100, Number(req.query.year) || now.getFullYear()));
      const month = Math.max(1, Math.min(12, Number(req.query.month) || now.getMonth() + 1));
      const driverId = String(req.query.driverId || '').trim();
      const items = shiftSummaryRows(year, month, driverId).map((shift) => ({
        ...shift,
        rides_count: Number(shift.rides_count || 0),
        gross_amount: Number(shift.gross_amount || 0),
        platform_fee: Number(shift.platform_fee || 0),
        net_amount: Number(shift.net_amount || 0),
        estimated_cost: Number(shift.estimated_cost || 0),
        net_profit: Number(shift.net_profit || 0),
        journey_distance_km: Number(shift.journey_distance_km || 0),
        rides_distance_km: Number(shift.rides_distance_km || 0),
        rides_duration_min: Number(shift.rides_duration_min || 0),
        auto_accepted: Number(shift.auto_accepted || 0),
      }));
      res.json({ year, month, driverId: driverId || null, items });
    }
  );

  app.get(
    '/api/admin/shift-history/:shiftId',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'rides-data') || canAccessSection(r, 'dashboard')),
    (req: AdminRequest, res) => {
      const shift = db
        .prepare(
          `SELECT j.*, d.username AS driver_username, d.full_name AS driver_full_name
             FROM journeys j
             LEFT JOIN drivers d ON d.id = j.driver_id
            WHERE j.id = ?`
        )
        .get(req.params.shiftId) as Record<string, unknown> | undefined;
      if (!shift) return res.status(404).json({ error: 'Turno não encontrado.' });
      const rides = shiftRides(String(shift.driver_id), Number(shift.local_id));
      res.json({ shift, rides });
    }
  );

  app.get('/api/v1/app/latest', v1Limiter, (_req, res) => {
    const latest = db
      .prepare("SELECT * FROM app_releases WHERE file_name NOT LIKE 'RodaNorte-DEV-%' ORDER BY version DESC LIMIT 1")
      .get() as
      | {
          version: number;
          file_name: string;
          size_bytes: number;
          sha256: string;
          changelog: string;
          mandatory: number;
          published_at: string;
        }
      | undefined;

    if (!latest) return res.status(404).json({ error: 'Nenhuma release publicada.' });
    res.json({
      version: latest.version,
      versionName:
        inferVersionNameFromChangelog(latest.changelog) ??
        formatAppVersion(latest.version),
      fileName: latest.file_name,
      sizeBytes: latest.size_bytes,
      sha256: latest.sha256,
      changelog: latest.changelog,
      forceUpdate: Boolean(latest.mandatory),
      downloadUrl: '/api/v1/app/latest.apk',
      publishedAt: latest.published_at,
    });
  });

  // APK mais recente. Primeiro tenta o arquivo local; se o disco local tiver
  // sido limpo, busca no Postgres (persistido no Supabase).
  const apkCache = new Map<string, Buffer>();

  app.get('/api/v1/app/latest.apk', v1Limiter, asyncHandler(async (_req, res) => {
    const latest = db
      .prepare("SELECT file_name FROM app_releases WHERE file_name NOT LIKE 'RodaNorte-DEV-%' ORDER BY version DESC LIMIT 1")
      .get() as { file_name: string } | undefined;
    if (!latest) return res.status(404).json({ error: 'APK não encontrado.' });

    const resolved = path.resolve(UPLOADS_RELEASES_DIR, latest.file_name);
    if (resolved.startsWith(UPLOADS_RELEASES_DIR + path.sep) && fs.existsSync(resolved)) {
      res.setHeader('Content-Type', 'application/vnd.android.package-archive');
      res.setHeader('Content-Disposition', `attachment; filename="${latest.file_name}"`);
      // Nunca cachear: a URL e sempre a mesma, e um APK antigo em cache faz o
      // motorista instalar a versao errada (bug relatado na 2.0.6).
      res.setHeader('Cache-Control', 'no-store, no-cache, must-revalidate');
      res.setHeader('Pragma', 'no-cache');
      res.setHeader('Expires', '0');
      return res.sendFile(resolved);
    }

    try {
      let data = apkCache.get(latest.file_name);
      if (!data) {
        const fromDb = await loadReleaseApk(latest.file_name);
        if (fromDb.status === 'failed') {
          logError('apk.load_failed', {
            requestId: _req.requestId,
            fileName: latest.file_name,
            error: fromDb.error,
          });
          return res.status(503).json({
            error: 'APK_TEMPORARIAMENTE_INDISPONIVEL',
            message:
              'Não foi possível consultar o armazenamento do APK agora. Tente novamente em instantes.',
          });
        }
        if (fromDb.status !== 'found') {
          return res.status(404).json({
            error: 'Arquivo APK ainda não enviado para esta release.',
          });
        }
        data = fromDb.data;
        if (apkCache.size > 2) apkCache.clear();
        apkCache.set(latest.file_name, data);
      }
      res.setHeader('Content-Type', 'application/vnd.android.package-archive');
      res.setHeader('Content-Disposition', `attachment; filename="${latest.file_name}"`);
      res.setHeader('Content-Length', String(data.length));
      res.setHeader('Cache-Control', 'no-store, no-cache, must-revalidate');
      res.setHeader('Pragma', 'no-cache');
      res.setHeader('Expires', '0');
      return res.send(data);
    } catch (err) {
      console.error('[apk] erro ao servir APK:', err instanceof Error ? err.message : err);
      return res.status(500).json({ error: 'Falha ao obter o APK.' });
    }
  }));

  // Canal DEV (build do desenvolvedor): releases com file_name RodaNorte-DEV-*.
  // Separado do /latest dos motoristas — app dev nunca recebe APK prod e vice-versa.
  app.get('/api/v1/app/latest-dev', v1Limiter, (_req, res) => {
    const latest = db
      .prepare('SELECT * FROM app_releases_dev ORDER BY version DESC LIMIT 1')
      .get() as
      | {
          version: number;
          file_name: string;
          size_bytes: number;
          sha256: string;
          changelog: string;
          mandatory: number;
          published_at: string;
        }
      | undefined;

    if (!latest) return res.status(404).json({ error: 'Nenhuma release DEV publicada.' });
    res.json({
      version: latest.version,
      versionName:
        inferVersionNameFromChangelog(latest.changelog) ??
        formatAppVersion(latest.version),
      fileName: latest.file_name,
      sizeBytes: latest.size_bytes,
      sha256: latest.sha256,
      changelog: latest.changelog,
      forceUpdate: Boolean(latest.mandatory),
      downloadUrl: '/api/v1/app/latest-dev.apk',
      publishedAt: latest.published_at,
    });
  });

  app.get('/api/v1/app/latest-dev.apk', v1Limiter, (_req, res) => {
    const latest = db
      .prepare('SELECT file_name FROM app_releases_dev ORDER BY version DESC LIMIT 1')
      .get() as { file_name: string } | undefined;
    if (!latest) return res.status(404).json({ error: 'APK DEV não encontrado.' });

    const resolved = path.resolve(UPLOADS_RELEASES_DIR, latest.file_name);
    if (!resolved.startsWith(UPLOADS_RELEASES_DIR + path.sep) || !fs.existsSync(resolved)) {
      return res.status(404).json({ error: 'Arquivo APK DEV não enviado para esta release.' });
    }
    res.setHeader('Content-Type', 'application/vnd.android.package-archive');
    res.setHeader('Content-Disposition', `attachment; filename="${latest.file_name}"`);
    res.setHeader('Cache-Control', 'no-store, no-cache, must-revalidate');
    res.setHeader('Pragma', 'no-cache');
    res.setHeader('Expires', '0');
    return res.sendFile(resolved);
  });

  // Atalhos fáceis de compartilhar/atualizar pelo navegador (WhatsApp etc.).
  app.get('/atualizar', (_req, res) => res.redirect(302, '/api/v1/app/latest.apk'));
  app.get('/atualizar-dev', (_req, res) => res.redirect(302, '/api/v1/app/latest-dev.apk'));

  // Os dois aplicativos lado a lado: DEV (teste) e final (motoristas).
  // Regra de publicação: lança primeiro no DEV; o final só com autorização.
  app.get('/apps', (_req, res) => {
    type ReleaseRow = {
      version: number;
      file_name: string;
      size_bytes: number;
      sha256: string;
      changelog: string;
      published_at: string;
    };
    const latestOf = (table: string) =>
      db.prepare(`SELECT * FROM ${table} ORDER BY version DESC LIMIT 1`).get() as
        | ReleaseRow
        | undefined;
    const esc = (s: unknown) =>
      String(s ?? '').replace(/[&<>"']/g, (c) =>
        ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c] as string
      );
    const card = (
      titulo: string,
      subtitulo: string,
      release: ReleaseRow | undefined,
      downloadUrl: string,
      cor: string
    ) => {
      const versao = release
        ? esc(
            inferVersionNameFromChangelog(release.changelog) ??
              formatAppVersion(release.version)
          )
        : '—';
      const tamanho = release?.size_bytes
        ? `${(release.size_bytes / 1048576).toFixed(1).replace('.', ',')} MB`
        : '—';
      const data = release?.published_at
        ? new Date(release.published_at).toLocaleString('pt-BR', {
            timeZone: 'America/Boa_Vista',
          })
        : '—';
      const botao = release
        ? `<a href="${downloadUrl}?v=${release.version}" style="display:inline-block;margin-top:14px;padding:10px 18px;border-radius:10px;background:${cor};color:#fff;text-decoration:none;font-weight:600">Baixar APK ${versao}</a>`
        : '<p style="color:#8b93b0">Nenhuma versão publicada neste canal.</p>';
      return `<section style="flex:1;min-width:260px;background:#171a26;border:1px solid #262b3d;border-top:4px solid ${cor};border-radius:14px;padding:20px">
        <h2 style="margin:0 0 4px;font-size:20px">${titulo}</h2>
        <p style="margin:0 0 16px;color:#8b93b0;font-size:13px">${subtitulo}</p>
        <p style="margin:4px 0"><strong>Versão:</strong> ${versao}${release ? ` (${release.version})` : ''}</p>
        <p style="margin:4px 0"><strong>Tamanho:</strong> ${tamanho}</p>
        <p style="margin:4px 0"><strong>Publicado em:</strong> ${esc(data)}</p>
        ${botao}
      </section>`;
    };
    const dev = latestOf('app_releases_dev');
    const final = latestOf('app_releases');
    res.setHeader('Content-Type', 'text/html; charset=utf-8');
    res.setHeader('Cache-Control', 'no-store');
    res.send(`<!doctype html>
<html lang="pt-BR"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Aplicativos RodaNorte</title></head>
<body style="margin:0;background:#0d0f17;color:#e8eaf2;font-family:system-ui,sans-serif">
<main style="max-width:900px;margin:0 auto;padding:28px 18px">
  <h1 style="font-size:26px;margin:0 0 6px">Aplicativos RodaNorte</h1>
  <p style="color:#8b93b0;margin:0 0 22px">Toda atualização lança primeiro no DEV. A versão final, dos motoristas, só é publicada com autorização.</p>
  <div style="display:flex;gap:16px;flex-wrap:wrap">
    ${card('RodaNorte DEV', 'Canal de teste do desenvolvedor (/api/v1/app/latest-dev)', dev, '/api/v1/app/latest-dev.apk', '#7c3aed')}
    ${card('RodaNorte final', 'Versão dos motoristas (/api/v1/app/latest)', final, '/api/v1/app/latest.apk', '#0ea371')}
  </div>
</main></body></html>`);
  });

  // =========================================================================
  // v4 — catálogo dinâmico, política do robô, telemetria e Console ADM do app
  // =========================================================================
  registerV4Routes(app, {
    db,
    requireAdmin,
    verifyCsrf,
    requireAdminPermission,
    requireAppToken,
    denyIfBlocked,
    asyncHandler,
    fetchImpl: options.fetchImpl,
    now: options.now,
  });

  // =========================================================================
  // Error handler genérico (ultimo recurso): nunca vaza stack traces internos
  // nem detalhes do banco para o cliente.
  // =========================================================================
  app.use((err: unknown, req: Request, res: Response, _next: NextFunction) => {
    const errorName = err instanceof Error ? err.name : 'UnknownError';
    const errorMessage = err instanceof Error ? err.message : String(err);
    const stack = err instanceof Error ? err.stack || err.message : String(err);
    const { path: safePath } = safeRequestPath(req.originalUrl || req.url);
    logError('http.unhandled_error', {
      requestId: req.requestId,
      method: req.method,
      path: safePath,
      errorName,
      errorMessage,
      stack,
      actor: res.locals.actorName || 'anon',
    });
    try {
      logAuditEvent(db, {
        actorId: res.locals.actorId ?? null,
        actorName: res.locals.actorName ?? 'Sistema',
        actorRole: res.locals.actorRole ?? 'system',
        action: 'server.error',
        flag: 'ERROR',
        meta: {
          requestId: req.requestId,
          method: req.method,
          path: safePath,
          errorName,
          errorMessage: errorMessage.slice(0, 300),
        },
      });
    } catch {
      // Falha ao auditar não pode esconder a resposta de erro original.
    }
    if (res.headersSent) return;
    res.status(500).json({
      error: 'INTERNAL_ERROR',
      message: 'Erro interno do servidor. Tente novamente mais tarde.',
      requestId: req.requestId,
    });
  });

  // 404 para rotas nao mapeadas. O servidor pode desligar este handler para
  // registrar o frontend (Vite/estatico) antes do fallback.
  if (options.notFound !== false) {
    app.use(notFoundHandler);
  }

  logInfo('app.created', {
    environment: isProduction ? 'production' : 'development',
    forceHttps,
    allowedOrigins: allowedOrigins.length,
  });

  return app;
}
