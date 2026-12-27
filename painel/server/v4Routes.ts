import crypto from 'node:crypto';
import fs from 'node:fs';
import type { Express, NextFunction, Request, RequestHandler, Response } from 'express';
import type { AdminRole } from '../shared/rodapro.ts';
import { canAccessSection } from '../shared/rodapro.ts';
import type { AdminSessionPayload, AppTokenPayload } from './crypto.ts';
import { verifyAppTokenEd25519 } from './crypto.ts';
import type { RodaDb } from './db.ts';
import { logAuditEvent } from './db.ts';
import {
  catalogMetrics,
  listCatalog,
  listCatalogForApp,
  newCatalogRow,
  platformRowToApi,
  PLATFORM_PRESET_ICONS,
  syncCatalogToLegacy,
  type PlatformCatalogRow,
} from './platformCatalog.ts';
import {
  cleanLockReason,
  FACTORY_LOCK_REASON,
  getRobotPlan,
  isAdminAppToken,
  isValidDelayMs,
  isValidJitterMs,
  optionalDelay,
  optionalJitter,
  resolveRobotPolicy,
  getRobotPlansSafe,
  type RobotPlanRow,
} from './robotPolicy.ts';
import {
  buildDeepSeekPrompt,
  calibrationConfig,
  ensureCalibrationConfig,
  getCalibrationStatus,
  preaggregateTelemetry,
  runCalibration,
  sanitizeCalibrationForApp,
} from './calibration.ts';
import {
  getOverview,
  ingestTelemetryEvents,
  listTelemetryForExport,
  listTelemetryOffers,
  mapOfferFilterFromQuery,
  resolvePlatformSlug,
  telemetryToCsv,
  weeklyRhythm,
} from './telemetryStore.ts';
import { dateKeyFor, sanitizeCityKey, sanitizePlatformSlug } from '../shared/adaptive.ts';
import { isBackupEnabled } from './backup.ts';
import {
  bumpPlatformsCatalogVersion,
  getPlatformsCatalogVersion,
  getRideAnomalyConfig,
  setRideAnomalyConfig,
} from './systemConfig.ts';
import {
  AI_ACTION_TYPES,
  estimateAiAction,
  executeAiAction,
  getAiUsageSummary,
  type AiActionType,
} from './aiService.ts';
import {
  approvePlatformCandidate,
  getPlatformCandidate,
  ignorePlatformCandidate,
  listIgnoredPlatforms,
  listPlatformCandidates,
  restoreIgnoredPlatform,
} from './platformCandidates.ts';

type AdminReq = Request & { admin?: AdminSessionPayload };
type AppReq = Request & { appUser?: AppTokenPayload };

export interface V4RouteDeps {
  db: RodaDb;
  requireAdmin: RequestHandler;
  verifyCsrf: RequestHandler;
  requireAdminPermission: (check: (role: AdminRole) => boolean) => RequestHandler;
  requireAppToken: RequestHandler;
  denyIfBlocked: RequestHandler;
  asyncHandler: <Req extends Request = Request>(
    fn: (req: Req, res: Response, next: NextFunction) => Promise<unknown>
  ) => RequestHandler;
  fetchImpl?: typeof fetch;
  now?: () => number;
}

const FULL_ADMIN = (r: AdminRole) => r === 'super' || r === 'admin';

function actor(req: AdminReq) {
  return {
    id: req.admin?.sub ?? null,
    name: req.admin?.username ?? 'Sistema',
    role: req.admin?.role ?? 'system',
  };
}

function audit(req: AdminReq, action: string, meta?: Record<string, unknown>, flag?: string): void {
  const who = actor(req);
  logAuditEvent(dbFromReq(req), {
    actorId: who.id,
    actorName: who.name,
    actorRole: who.role,
    action,
    flag: flag ?? null,
    meta: meta ?? null,
  });
}

// O helper de auditoria é ligado por closure em registerV4Routes; este mapa é
// preenchido durante o registro para não repetir `db` por todas as chamadas.
const dbByRequest = new WeakMap<Request, RodaDb>();
function dbFromReq(req: Request): RodaDb {
  const db = dbByRequest.get(req);
  if (!db) throw new Error('db não vinculado à requisição');
  return db;
}

function bodyHas(body: Record<string, unknown>, key: string): boolean {
  return Object.prototype.hasOwnProperty.call(body, key);
}

function err400(res: Response, error: string, message?: string): Response {
  return res.status(400).json({ error, message: message ?? error });
}

function numOrNull(value: unknown): number | null {
  if (value === null || value === undefined || value === '') return null;
  const n = Number(value);
  return Number.isFinite(n) ? n : null;
}

function planToApi(p: RobotPlanRow): Record<string, unknown> {
  return {
    id: p.id,
    displayName: p.display_name,
    priorityRank: p.priority_rank,
    defaultRobotDelayMs: p.default_robot_delay_ms,
    defaultRobotJitterMs: p.default_robot_jitter_ms,
    defaultRobotUnlocked: Boolean(p.default_robot_unlocked),
    isDefault: Boolean(p.is_default),
    isSystem: Boolean(p.is_system),
    active: Boolean(p.active),
    createdAtMs: p.created_at_ms,
    updatedAtMs: p.updated_at_ms,
  };
}

function catalogVersion(db: RodaDb): number {
  return getPlatformsCatalogVersion(db);
}

function tenantDevices(db: RodaDb, driverId: string): Array<Record<string, unknown>> {
  const rows = db
    .prepare('SELECT * FROM devices WHERE driver_id = ? ORDER BY COALESCE(last_seen_at, \'\') DESC, created_at DESC')
    .all(driverId) as Array<Record<string, unknown>>;
  return rows.map((d) => {
    const policy = resolveRobotPolicy(db, { driverId, hwid: String(d.hwid_hash || ''), isAdmin: false });
    return {
      id: d.id,
      hwidHash: d.hwid_hash,
      deviceCode: d.device_code,
      label: d.label,
      manufacturer: d.manufacturer,
      model: d.model,
      platform: d.platform,
      appVersion: d.app_version,
      batteryPct: d.battery_pct,
      batteryCharging: d.battery_charging === 1,
      accessibilityOk: d.accessibility_ok === 1,
      overlayOk: d.overlay_ok === 1,
      online: d.online === 1,
      lastSeenAt: d.last_seen_at,
      activatedAt: d.activated_at,
      licensePrefix: d.license_key_prefix,
      robotUnlocked: policy.unlocked,
      robotLockStored: Number(d.robot_unlocked) === 1,
      robotLockReason: policy.lockReason,
      robotDelayOverrideMs: d.robot_delay_override_ms,
      robotJitterOverrideMs: d.robot_jitter_override_ms,
      effectiveRobotDelayMs: policy.effectiveRobotDelayMs,
      effectiveRobotJitterMs: policy.effectiveRobotJitterMs,
      policy,
    };
  });
}

function activeShift(db: RodaDb, driverId: string): Record<string, unknown> | null {
  const row = db
    .prepare(
      `SELECT local_id, status, start_odometer, started_at, distance_km
         FROM journeys
        WHERE driver_id = ? AND ended_at IS NULL
          AND lower(COALESCE(status,'')) NOT IN ('closed','encerrada','finished')
        ORDER BY COALESCE(started_at, '') DESC LIMIT 1`
    )
    .get(driverId) as Record<string, unknown> | undefined;
  if (!row) return null;
  return {
    active: true,
    localId: row.local_id,
    status: row.status,
    startedAt: row.started_at,
    distanceKm: row.distance_km,
  };
}

function driverStats(db: RodaDb, driverId: string): Record<string, unknown> {
  const tel = db
    .prepare(
      `SELECT COUNT(*) AS offers,
              COALESCE(SUM(CASE WHEN accepted=1 THEN 1 ELSE 0 END),0) AS accepted,
              COALESCE(SUM(CASE WHEN auto_accepted=1 THEN 1 ELSE 0 END),0) AS auto_accepted,
              MAX(captured_at_ms) AS last_offer_at_ms
         FROM offer_telemetry_events WHERE driver_id = ? AND COALESCE(is_duplicate,0) = 0`
    )
    .get(driverId) as { offers: number; accepted: number; auto_accepted: number; last_offer_at_ms: number | null };
  const rides = db
    .prepare(
      `SELECT COUNT(*) AS total, COALESCE(SUM(gross_amount),0) AS gross
         FROM rides WHERE driver_id = ? AND COALESCE(is_duplicate,0) = 0`
    )
    .get(driverId) as { total: number; gross: number };
  return {
    offers: tel.offers,
    accepted: tel.accepted,
    acceptanceRate: tel.offers ? tel.accepted / tel.offers : null,
    autoAccepted: tel.auto_accepted,
    lastOfferAtMs: tel.last_offer_at_ms,
    rides: rides.total,
    grossBrl: rides.gross,
  };
}

function listDriversV4(db: RodaDb): Array<Record<string, unknown>> {
  const rows = db
    .prepare(
      `SELECT id, full_name, username, email, phone, city, role, subscription_plan,
              subscription_status, plan_expires_at, active, last_seen_at, created_at,
              robot_plan_id, robot_delay_override_ms, robot_jitter_override_ms, prints_enabled, photo_b64
         FROM drivers WHERE role != 'MASTER' ORDER BY full_name COLLATE NOCASE`
    )
    .all() as Array<Record<string, unknown>>;
  return rows.map((d) => {
    const devices = tenantDevices(db, String(d.id));
    const primary = devices[0] ?? null;
    const plan = getRobotPlan(db, d.robot_plan_id as string | null) ?? getRobotPlan(db, 'padrao');
    const printsCount = (db.prepare('SELECT COUNT(*) AS n FROM captures WHERE driver_id = ?').get(String(d.id)) as { n: number }).n;
    return {
      id: d.id,
      fullName: d.full_name,
      username: d.username,
      email: d.email,
      phone: d.phone,
      city: d.city,
      role: d.role,
      subscriptionPlan: d.subscription_plan,
      subscriptionStatus: d.subscription_status,
      planExpiresAt: d.plan_expires_at,
      active: d.active === 1,
      lastSeenAt: d.last_seen_at,
      createdAt: d.created_at,
      robotPlanId: d.robot_plan_id ?? plan?.id ?? null,
      robotPlanName: plan?.display_name ?? 'Padrão',
      robotDelayOverrideMs: d.robot_delay_override_ms,
      robotJitterOverrideMs: d.robot_jitter_override_ms,
      printsEnabled: Number(d.prints_enabled) === 1,
      photoB64: d.photo_b64 ?? null,
      printsCount,
      primaryDevice: primary,
      devices,
      shift: activeShift(db, String(d.id)),
      stats: driverStats(db, String(d.id)),
    };
  });
}

function driverDetailV4(db: RodaDb, driverId: string): Record<string, unknown> | null {
  const list = listDriversV4(db);
  const driver = list.find((d) => d.id === driverId);
  if (!driver) return null;
  const offers = listTelemetryOffers(db, { driverId }, { page: 1, pageSize: 100, sort: 'recent' });
  const rides = db
    .prepare(
      `SELECT id, local_id, platform, gross_amount, platform_fee, net_amount, distance_km,
              duration_min, pickup_dist_km, origin_text, destination_text,
              origin_neighborhood, destination_neighborhood, auto_accepted, status,
              ride_state, captured_at, created_at, is_duplicate, anomaly_type, anomaly_group_id
         FROM rides WHERE driver_id = ? ORDER BY captured_at DESC LIMIT 100`
    )
    .all(driverId) as Array<Record<string, unknown>>;
  const captures = db
    .prepare(
      `SELECT id, platform_name, fare_brl, total_km, duration_minutes, action, reason, captured_at
         FROM captures WHERE driver_id = ? ORDER BY captured_at DESC LIMIT 40`
    )
    .all(driverId) as Array<Record<string, unknown>>;
  const sessions = db
    .prepare(
      `SELECT id, hwid_hash, expires_at, revoked, created_at
         FROM refresh_tokens WHERE driver_id = ? ORDER BY created_at DESC LIMIT 20`
    )
    .all(driverId) as Array<Record<string, unknown>>;
  const auditRows = db
    .prepare(
      `SELECT id, actor_name, actor_role, action, flag, meta, ts, created_at
         FROM panel_logs
        WHERE actor_id = ? OR meta LIKE ?
        ORDER BY ts DESC LIMIT 50`
    )
    .all(driverId, `%${driverId}%`) as Array<Record<string, unknown>>;
  const timeline = offers.items
    .filter((o) => o.robotId || o.robotDecision || o.robotDelayAppliedMs !== null || o.outcome !== 'detected')
    .slice(0, 60)
    .map((o) => ({
      atMs: o.executedAtMs ?? o.decisionAtMs ?? o.capturedAtMs,
      platformSlug: o.platformSlug,
      platformName: o.platformName,
      outcome: o.outcome,
      outcomeLabel: o.outcomeLabel,
      robotId: o.robotId,
      robotDecision: o.robotDecision,
      robotReason: o.robotReason,
      delayPlannedMs: o.robotDelayPlannedMs,
      delayAppliedMs: o.robotDelayAppliedMs,
      contextLabel: o.contextLabel,
      fareBrl: o.offeredFareBrl,
    }));
  return {
    driver,
    offers: offers.items,
    offersTotal: offers.total,
    rides,
    captures,
    sessions,
    audit: auditRows.map((a) => ({
      ...a,
      meta: typeof a.meta === 'string' ? safeJson(a.meta) : a.meta,
    })),
    robotTimeline: timeline,
  };
}

function safeJson(raw: string): unknown {
  try {
    return JSON.parse(raw);
  } catch {
    return raw;
  }
}

function validatePlanBody(body: Record<string, unknown>, isCreate: boolean): { error?: string; values?: Record<string, unknown> } {
  const values: Record<string, unknown> = {};
  if (isCreate) {
    const id = sanitizePlatformSlug(body.id);
    if (id.length < 2 || id.length > 32) return { error: 'id do plano inválido (2 a 32 caracteres).' };
    values.id = id;
  }
  if (isCreate || bodyHas(body, 'displayName')) {
    const name = String(body.displayName ?? '').trim().slice(0, 80);
    if (name.length < 2) return { error: 'Nome do plano obrigatório.' };
    values.display_name = name;
  }
  if (isCreate || bodyHas(body, 'priorityRank')) {
    const rank = Number(body.priorityRank);
    if (!Number.isInteger(rank) || rank < 0 || rank > 999) return { error: 'priorityRank deve ser inteiro entre 0 e 999.' };
    values.priority_rank = rank;
  }
  if (isCreate || bodyHas(body, 'defaultRobotDelayMs')) {
    const raw = body.defaultRobotDelayMs;
    if (typeof raw !== 'number' || !isValidDelayMs(raw)) return { error: 'defaultRobotDelayMs deve ser inteiro entre 0 e 10000.' };
    values.default_robot_delay_ms = raw;
  }
  if (isCreate || bodyHas(body, 'defaultRobotJitterMs')) {
    const raw = body.defaultRobotJitterMs ?? 0;
    if (typeof raw !== 'number' || !isValidJitterMs(raw)) return { error: 'defaultRobotJitterMs deve ser inteiro entre 0 e 2000.' };
    values.default_robot_jitter_ms = raw;
  }
  if (bodyHas(body, 'active')) values.active = body.active ? 1 : 0;
  if (bodyHas(body, 'isDefault')) values.is_default = body.isDefault ? 1 : 0;
  // O desbloqueio de fábrica nunca é concedido por plano; apenas pelo ADM no dispositivo.
  values.default_robot_unlocked = 0;
  return { values };
}

function validateCatalogBody(body: Record<string, unknown>, isCreate: boolean, existing?: PlatformCatalogRow): { error?: string; row?: PlatformCatalogRow } {
  const now = Date.now();
  const base = existing ?? newCatalogRow({
    slug: '',
    displayName: '',
    shortCode: '',
    packageName: '',
    brandColorHex: '#F5B800',
    defaultFeePct: 0,
    notificationParserProfile: {},
    supportsRobot: false,
    isActive: true,
    sortOrder: 100,
  });
  const slug = isCreate ? sanitizePlatformSlug(body.slug ?? body.id) : base.slug;
  if (slug.length < 2 || slug.length > 48) return { error: 'slug inválido (2 a 48 caracteres: letras minúsculas, números, - e _).' };
  const displayName = isCreate || bodyHas(body, 'displayName') ? String(body.displayName ?? body.name ?? '').trim().slice(0, 80) : base.display_name;
  if (displayName.length < 2) return { error: 'displayName obrigatório.' };
  const shortCode = isCreate || bodyHas(body, 'shortCode') ? String(body.shortCode ?? slug.slice(0, 3)).trim().toUpperCase().slice(0, 6) : base.short_code;
  if (!shortCode) return { error: 'shortCode obrigatório.' };
  const packageName = isCreate || bodyHas(body, 'packageName') ? String(body.packageName ?? body.package_name ?? '').trim().slice(0, 200) : base.package_name;
  if (!/^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z0-9_]+)+$/.test(packageName)) return { error: 'packageName Android inválido.' };
  const colorRaw = isCreate || bodyHas(body, 'brandColorHex') ? String(body.brandColorHex ?? body.brand_color_hex ?? '#F5B800').trim() : base.brand_color_hex;
  if (!/^#[0-9a-fA-F]{6}$/.test(colorRaw)) return { error: 'brandColorHex deve estar no formato #RRGGBB.' };
  const presetRaw = bodyHas(body, 'presetIcon') ? body.presetIcon : bodyHas(body, 'preset_icon') ? body.preset_icon : isCreate ? 'layers' : base.preset_icon;
  const presetIcon = presetRaw === null || presetRaw === '' ? null : String(presetRaw);
  if (presetIcon && !PLATFORM_PRESET_ICONS.includes(presetIcon)) return { error: `presetIcon inválido. Use: ${PLATFORM_PRESET_ICONS.join(', ')}.` };
  const iconUrlRaw = bodyHas(body, 'iconUrl') ? body.iconUrl
    : bodyHas(body, 'logoUrl') ? body.logoUrl
    : isCreate ? null : base.icon_url;
  let iconUrl: string | null = null;
  if (iconUrlRaw !== null && iconUrlRaw !== undefined && iconUrlRaw !== '') {
    const url = String(iconUrlRaw).trim();
    if (!/^https?:\/\/[^\s]+$/i.test(url) || url.length > 500) return { error: 'iconUrl deve ser uma URL http(s) curta.' };
    iconUrl = url;
  }
  const feeRaw = isCreate || bodyHas(body, 'defaultFeePct') ? Number(body.defaultFeePct ?? 0) : base.default_fee_pct;
  if (!Number.isFinite(feeRaw) || feeRaw < 0 || feeRaw > 100) return { error: 'defaultFeePct deve estar entre 0 e 100.' };
  let parserProfile: unknown = body.notificationParserProfile ?? body.notification_parser_profile;
  let parserJson: string;
  if (parserProfile === undefined) {
    parserJson = base.notification_parser_profile || '{}';
  } else if (typeof parserProfile === 'string') {
    const trimmed = parserProfile.trim();
    if (trimmed.length > 8000) return { error: 'notificationParserProfile excede 8000 caracteres.' };
    try {
      const parsed = JSON.parse(trimmed);
      if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) return { error: 'notificationParserProfile deve ser um objeto JSON.' };
      parserJson = JSON.stringify(parsed);
    } catch {
      return { error: 'notificationParserProfile não é um JSON válido.' };
    }
  } else if (parserProfile && typeof parserProfile === 'object' && !Array.isArray(parserProfile)) {
    const json = JSON.stringify(parserProfile);
    if (json.length > 8000) return { error: 'notificationParserProfile excede 8000 caracteres.' };
    parserJson = json;
  } else {
    return { error: 'notificationParserProfile deve ser um objeto JSON.' };
  }
  const supportsRobot = isCreate || bodyHas(body, 'supportsRobot') ? Boolean(body.supportsRobot) : base.supports_robot === 1;
  const isActive = isCreate || bodyHas(body, 'isActive') ? (body.isActive === undefined ? true : Boolean(body.isActive)) : base.is_active === 1;
  const sortRaw = isCreate || bodyHas(body, 'sortOrder') ? Number(body.sortOrder ?? 100) : base.sort_order;
  if (!Number.isInteger(sortRaw) || sortRaw < 0 || sortRaw > 10000) return { error: 'sortOrder deve ser inteiro entre 0 e 10000.' };
  const keywords = bodyHas(body, 'keywords') ? String(body.keywords ?? '').trim().slice(0, 500) || null : base.keywords;
  const minFare = bodyHas(body, 'minFareBrl') ? numOrNull(body.minFareBrl) : base.min_fare_brl;
  const maxFare = bodyHas(body, 'maxFareBrl') ? numOrNull(body.maxFareBrl) : base.max_fare_brl;
  if (minFare !== null && minFare < 0) return { error: 'minFareBrl inválido.' };
  if (maxFare !== null && maxFare < 0) return { error: 'maxFareBrl inválido.' };
  if (minFare !== null && maxFare !== null && minFare > maxFare) return { error: 'minFareBrl não pode ser maior que maxFareBrl.' };
  return {
    row: {
      slug,
      display_name: displayName,
      short_code: shortCode,
      package_name: packageName,
      brand_color_hex: colorRaw.toUpperCase(),
      icon_url: iconUrl,
      preset_icon: presetIcon,
      default_fee_pct: Math.round(feeRaw * 100) / 100,
      notification_parser_profile: parserJson,
      supports_robot: supportsRobot ? 1 : 0,
      is_active: isActive ? 1 : 0,
      sort_order: sortRaw,
      keywords,
      min_fare_brl: minFare,
      max_fare_brl: maxFare,
      logo_b64: base.logo_b64,
      created_at_ms: isCreate ? now : base.created_at_ms,
      updated_at_ms: now,
      updated_by: null,
      short_name: shortCode,
      accent_color: colorRaw.toUpperCase(),
      parser_rules_json: parserJson,
      active: isActive ? 1 : 0,
      is_dynamic: base.is_dynamic ?? 0,
      version: isCreate ? 1 : Math.max(1, Number(base.version || 1)) + 1,
      updated_at: new Date(now).toISOString(),
    },
  };
}

export function registerV4Routes(app: Express, deps: V4RouteDeps): void {
  const { db, requireAdmin, verifyCsrf, requireAdminPermission, requireAppToken, denyIfBlocked, asyncHandler } = deps;
  const now = deps.now ?? (() => Date.now());

  app.use((req, _res, next) => {
    dbByRequest.set(req, db);
    next();
  });

  // Middleware de administrador do APP (não confia em claim do cliente).
  const requireAppAdmin: RequestHandler = (req, res, next) => {
    const appReq = req as AppReq;
    if (!isAdminAppToken(db, appReq.appUser)) {
      return res.status(403).json({
        error: 'ADMIN_APP_ONLY',
        message: 'Console exclusivo de contas administrativas validadas no servidor.',
      });
    }
    return next();
  };

  // =========================================================================
  // APP — política do robô, catálogo dinâmico, telemetria e console ADM
  // =========================================================================

  app.get('/api/v1/platforms/active', (req, res) => {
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
    const items = listCatalogForApp(db, { driverId, isAdmin });
    const catalogVer = catalogVersion(db);
    res.json({
      items,
      version: `v5-${catalogVer}`,
      catalogVersion: catalogVer,
      catalog_version: catalogVer,
      generatedAtMs: now(),
      source: 'platforms_catalog',
    });
  });

  // Catálogo versionado para o app: quando `version` é igual à versão atual,
  // devolve apenas a versão (checagem leve, sem lista). Inclui parser_rules_json.
  app.get('/api/config/platforms', requireAppToken, (req: AppReq, res) => {
    const user = req.appUser!;
    const isAdmin = isAdminAppToken(db, user);
    const driverId = user.portalType === 'DRIVER' ? user.sub : null;
    const current = catalogVersion(db);
    const requested = Number(req.query?.version ?? req.query?.catalog_version ?? NaN);
    const base = {
      catalog_version: current,
      catalogVersion: current,
      changed: !(Number.isFinite(requested) && requested === current),
      checkedAtMs: now(),
      source: 'platforms_catalog',
    };
    if (!base.changed) return res.json({ ...base, items: [] });
    const items = listCatalogForApp(db, { driverId, isAdmin }).map((item) => ({
      ...item,
      parser_rules_json: item.parserRulesJson ?? item.notificationParserProfile ?? {},
    }));
    return res.json({ ...base, items });
  });

  app.get('/api/v1/robot/policy', requireAppToken, (req: AppReq, res) => {
    const user = req.appUser!;
    const admin = isAdminAppToken(db, user);
    let driverId: string | null = user.portalType === 'DRIVER' ? user.sub : null;
    if (!driverId && user.hwid) {
      const device = db.prepare('SELECT driver_id FROM devices WHERE hwid_hash = ?').get(user.hwid) as
        | { driver_id: string | null }
        | undefined;
      driverId = device?.driver_id ?? null;
    }
    const policy = resolveRobotPolicy(db, { driverId, hwid: user.hwid, isAdmin: admin });
    return res.json({ policy, generatedAtMs: now() });
  });

  // v5: diagnóstico único emitido pelo circuit breaker local do Android.
  app.post('/api/v1/capture-loop-suspected', requireAppToken, denyIfBlocked, (req: AppReq, res) => {
    const body = req.body && typeof req.body === 'object' ? (req.body as Record<string, unknown>) : {};
    const platformId = String(body.platformId ?? body.platform ?? '').trim().slice(0, 80);
    if (!platformId) return err400(res, 'PLATFORM_REQUIRED', 'platformId obrigatório.');
    const driverId = req.appUser!.portalType === 'DRIVER' ? req.appUser!.sub : null;
    const hwid = req.appUser!.hwid ?? null;
    const device = hwid ? db.prepare('SELECT app_version FROM devices WHERE hwid_hash = ?').get(hwid) as { app_version?: string | null } | undefined : undefined;
    const occurrences = Math.max(1, Math.trunc(Number(body.occurrences) || 1));
    const windowMs = Math.max(0, Math.trunc(Number(body.windowMs) || 0));
    const nowMs = now();
    const existing = db
      .prepare(
        `SELECT id FROM ride_anomaly_groups
          WHERE source = 'client' AND status = 'quarantined' AND anomaly_type = 'loop_burst'
            AND COALESCE(driver_id,'') = COALESCE(?, '') AND lower(platform) = lower(?)
            AND last_seen_ms >= ?
          ORDER BY last_seen_ms DESC LIMIT 1`
      )
      .get(driverId, platformId, nowMs - 60_000) as { id: string } | undefined;
    const sample = [{
      clientReported: true,
      platform: platformId,
      fingerprint: String(body.fingerprint || '').slice(0, 64),
      originSample: String(body.originSample || '').replace(/\s+/g, ' ').slice(0, 80),
      appVersion: device?.app_version ?? null,
      capturedAtMs: nowMs,
    }];
    if (existing) {
      db.prepare(
        `UPDATE ride_anomaly_groups
            SET occurrences = MAX(occurrences, ?), window_ms = MAX(window_ms, ?),
                last_seen_ms = ?, samples_json = ?, updated_at = ?
          WHERE id = ?`
      ).run(occurrences, windowMs, nowMs, JSON.stringify(sample), new Date(nowMs).toISOString(), existing.id);
      return res.status(200).json({ ok: true, groupId: existing.id, deduplicated: true });
    }
    const groupId = crypto.randomUUID();
    db.prepare(
      `INSERT INTO ride_anomaly_groups
        (id, source, platform, driver_id, app_version, anomaly_type, status, occurrences, window_ms,
         first_seen_ms, last_seen_ms, samples_json, created_at, updated_at)
       VALUES (?, 'client', ?, ?, ?, 'loop_burst', 'quarantined', ?, ?, ?, ?, ?, ?, ?)`
    ).run(
      groupId, platformId, driverId, device?.app_version ?? null, occurrences, windowMs,
      nowMs - windowMs, nowMs, JSON.stringify(sample),
      new Date(nowMs).toISOString(), new Date(nowMs).toISOString()
    );
    return res.status(201).json({ ok: true, groupId });
  });

  // Rotas explícitas de autoproteção: o motorista nunca altera bloqueio/delay.
  for (const path of ['/api/v1/robot/unlock', '/api/v1/robot/delay', '/api/v1/robot/policy']) {
    app.post(path, requireAppToken, (req: AppReq, res) => {
      if (isAdminAppToken(db, req.appUser)) {
        return res.status(405).json({
          error: 'USE_ADMIN_CONTROLS',
          message: 'Conta ADM usa o painel ou o Console ADM; não há auto-alteração por este endpoint.',
        });
      }
      return res.status(403).json({
        error: 'ADMIN_ONLY',
        message: 'Somente o administrador pode liberar o robô ou alterar o delay.',
      });
    });
  }

  app.post('/api/v1/telemetry/offers', requireAppToken, denyIfBlocked, (req: AppReq, res) => {
    const body = req.body && typeof req.body === 'object' ? (req.body as Record<string, unknown>) : {};
    const rawEvents = Array.isArray(body.events) ? body.events : Array.isArray(body) ? body : [body];
    if (rawEvents.length === 0 || rawEvents.length > 100) {
      return err400(res, 'BAD_EVENTS', 'Envie entre 1 e 100 eventos de telemetria.');
    }
    const user = req.appUser!;
    const driverRow = db
      .prepare('SELECT full_name FROM drivers WHERE id = ?')
      .get(user.sub) as { full_name: string } | undefined;
    const result = ingestTelemetryEvents(db, rawEvents, {
      driverId: user.portalType === 'DRIVER' ? user.sub : null,
      hwid: user.hwid,
      driverName: driverRow?.full_name ?? null,
    });
    return res.status(201).json({ ok: true, ...result });
  });

  app.post('/api/v1/adaptive/calibrate/estimate', requireAppToken, (req: AppReq, res) => {
    const estimated = estimateAiAction(db, 'driver_calibration', 'driver:' + req.appUser!.sub);
    if (!estimated.ok) return res.status(estimated.status === 'not_found' ? 404 : 400).json({ error: estimated.error });
    return res.json(estimated.estimate);
  });

  app.post('/api/v1/adaptive/calibrate/execute', requireAppToken, asyncHandler(async (req: AppReq, res) => {
    const body = req.body && typeof req.body === 'object' ? (req.body as Record<string, unknown>) : {};
    if (body.confirmTokenSpend !== true) {
      return res.status(400).json({ error: 'CONFIRM_TOKEN_SPEND_REQUIRED', message: 'Confirme explicitamente o consumo de tokens.' });
    }
    const result = await executeAiAction(db, {
      actionType: 'driver_calibration',
      targetRef: 'driver:' + req.appUser!.sub,
      requestedBy: req.appUser!.sub,
      autoApprove: false,
      fetchImpl: deps.fetchImpl,
      nowMs: now(),
    });
    if (!result.ok) {
      const keyMissing = String(result.error || '').includes('DEEPSEEK_API_KEY');
      return res.status(keyMissing ? 503 : result.status === 'error' ? 502 : 422).json({
        ...result,
        error: keyMissing ? 'AI_NOT_CONFIGURED' : result.status === 'invalid_response' ? 'AI_INVALID_RESPONSE' : 'AI_EXECUTION_FAILED',
        message: result.error || 'Falha ao calibrar com a IA.',
      });
    }
    return res.json(result);
  }));

  app.get('/api/v1/adaptive/calibration', requireAppToken, (req: AppReq, res) => {
    ensureCalibrationConfig(db);
    const cfg = calibrationConfig(db);
    const row = db
      .prepare('SELECT payload_json, city_key FROM daily_calibration WHERE status IN (\'active\',\'success\',\'fallback\',\'low_sample\') ORDER BY updated_at_ms DESC LIMIT 1')
      .get() as { payload_json: string; city_key: string } | undefined;
    let payload: unknown = null;
    if (row?.payload_json) {
      try {
        payload = JSON.parse(row.payload_json);
      } catch {
        payload = null;
      }
    }
    if (!payload) {
      // Fallback local determinístico, sem IA. O app nunca vê modelo/tokens.
      const agg = preaggregateTelemetry(db, { nowMs: now(), cityKey: cfg.cityKey });
      payload = {
        dateKey: agg.dateKey,
        cityKey: agg.cityKey,
        generatedAtMs: agg.generatedAtMs,
        phase: agg.phase,
        sampleSize: agg.sampleSize,
        multipliers: agg.contexts,
        platformBiasAlerts: agg.platformBiasAlerts,
      };
    }
    const sanitized = sanitizeCalibrationForApp(payload as Parameters<typeof sanitizeCalibrationForApp>[0]);
    res.json({
      label: 'Calibração dinâmica de demanda',
      calibration: sanitized,
      available: Boolean(sanitized),
      generatedAtMs: now(),
    });
  });

  app.get('/api/v1/app-admin/console', requireAppToken, requireAppAdmin, asyncHandler<AppReq>(async (req, res) => {
    const user = req.appUser!;
    const driver = db
      .prepare('SELECT id, full_name, username, role FROM drivers WHERE id = ?')
      .get(user.sub) as { id: string; full_name: string; username: string; role: string } | undefined;
    const admin = db
      .prepare('SELECT id, username, role FROM admins WHERE id = ? AND active = 1')
      .get(user.sub) as { id: string; username: string; role: string } | undefined;
    const policy = resolveRobotPolicy(db, { driverId: user.sub, hwid: user.hwid, isAdmin: true });
    const status = getCalibrationStatus(db, now());
    const overview = getOverview(db, { nowMs: now(), days: 7 }) as Record<string, unknown>;
    const nowMs = now();
    const since24 = nowMs - 86400_000;
    const stats24 = db
      .prepare(
        `SELECT COUNT(*) AS offers,
                COALESCE(SUM(CASE WHEN accepted=1 THEN 1 ELSE 0 END),0) AS accepted,
                COALESCE(SUM(CASE WHEN auto_accepted=1 THEN 1 ELSE 0 END),0) AS auto_accepted
           FROM offer_telemetry_events WHERE captured_at_ms >= ?`
      )
      .get(since24) as { offers: number; accepted: number; auto_accepted: number };
    const latest = db
      .prepare("SELECT version, file_name, size_bytes, sha256, changelog, mandatory, published_at FROM app_releases WHERE file_name NOT LIKE 'RodaNorte-DEV-%' ORDER BY version DESC LIMIT 1")
      .get() as Record<string, unknown> | undefined;
    const activeCatalog = listCatalog(db, { activeOnly: true });
    const agg = preaggregateTelemetry(db, { nowMs, cityKey: calibrationConfig(db).cityKey });
    res.json({
      role: 'admin',
      session: {
        driverId: driver?.id ?? null,
        name: admin?.username ?? driver?.full_name ?? (user.sub === 'env-super' ? 'env-super' : user.sub),
        adminRole: admin?.role ?? (user.sub === 'env-super' ? 'super' : 'admin'),
        hwid: user.hwid,
        serverValidated: true,
      },
      generatedAtMs: nowMs,
      api: { status: 'ok', uptimeSeconds: Math.floor(process.uptime()), node: process.version },
      supabase: {
        backupConfigured: isBackupEnabled(),
        mode: isBackupEnabled() ? 'backup ativo' : 'backup local (não configurado)',
      },
      catalog: { version: catalogVersion(db), activePlatforms: activeCatalog.length, platforms: activeCatalog.map(platformRowToApi) },
      calibration: {
        mode: (status.config as Record<string, unknown>).mode,
        keyConfigured: (status.config as Record<string, unknown>).keyConfigured,
        model: (status.config as Record<string, unknown>).model,
        nextCronAtMs: status.nextCronAtMs,
        nextCronLabel: status.nextCronLabel,
        lastRun: status.lastRun,
        active: status.active,
        tokensToday: status.tokensToday,
        tokensMonth: status.tokensMonth,
        history: (status.history as Array<Record<string, unknown>>).slice(0, 10),
        sampleReady: status.sampleReady,
        minimumSamples: status.minimumSamples,
      },
      release: latest
        ? {
            version: latest.version,
            versionName: String(latest.changelog ?? '').match(/^\s*v?(\d+\.\d+\.\d+)/)?.[1] ?? null,
            sizeBytes: latest.size_bytes,
            sha256: latest.sha256,
            mandatory: Boolean(latest.mandatory),
            publishedAt: latest.published_at,
            apkAvailable: Boolean(latest.file_name && fs.existsSync(String(latest.file_name))),
          }
        : null,
      telemetry: {
        offers24h: stats24.offers,
        accepted24h: stats24.accepted,
        autoAccepted24h: stats24.auto_accepted,
        touchRate: stats24.accepted > 0 ? stats24.auto_accepted / stats24.accepted : null,
        acceptanceRate24h: stats24.offers > 0 ? stats24.accepted / stats24.offers : null,
        distortionAlerts: agg.platformBiasAlerts,
        kpis: overview.kpis,
        phase: agg.phase,
        sampleSize30d: agg.sampleSize,
      },
      robotPolicy: policy,
      effectiveRobotDelayMs: policy.effectiveRobotDelayMs,
      robotUnlocked: policy.unlocked,
    });
  }));

  app.post('/api/v1/app-admin/calibration/run', requireAppToken, requireAppAdmin, (req: AppReq, res) => {
    const body = req.body && typeof req.body === 'object' ? (req.body as Record<string, unknown>) : {};
    if (body.confirm !== true) return err400(res, 'CONFIRM_REQUIRED', 'Confirme a execução no Console ADM.');
    ensureCalibrationConfig(db);
    const cfg = calibrationConfig(db);
    if (body.dryRun === true) {
      const aggregate = preaggregateTelemetry(db, { nowMs: now(), cityKey: sanitizeCityKey(body.cityKey ?? cfg.cityKey) });
      const built = buildDeepSeekPrompt(aggregate);
      return res.json({ ok: true, status: 'dry_run', compactPayload: built.compactPayload, promptChars: built.prompt.length });
    }
    if (cfg.mode !== 'dev') {
      return res.status(403).json({
        error: 'CALIBRATION_MANUAL_DEV_ONLY',
        message: 'O disparo manual da calibração só é permitido no modo dev. Em produção, use a janela agendada.',
      });
    }
    const actorName =
      (db.prepare('SELECT username FROM admins WHERE id = ?').get(req.appUser!.sub) as { username: string } | undefined)?.username ??
      (req.appUser!.sub === 'env-super' ? 'env-super' : 'admin-app');
    void (async () => {
      const result = await runCalibration(db, {
        nowMs: now(),
        mode: 'dev',
        trigger: 'manual',
        force: body.force === false ? false : true,
        cityKey: typeof body.cityKey === 'string' ? body.cityKey : undefined,
        fetchImpl: deps.fetchImpl,
        triggerActor: `app-admin:${actorName}`,
      });
      logAuditEvent(db, {
        actorId: req.appUser!.sub,
        actorName,
        actorRole: 'admin',
        action: 'calibration.run.app',
        meta: {
          result: result.status,
          runId: 'runId' in result ? result.runId : null,
          tokens: 'usage' in result ? result.usage.totalTokens : 0,
        },
      });
      return res.json({ ok: true, ...result });
    })().catch((err) => {
      if (!res.headersSent) {
        res.status(500).json({ error: 'CALIBRATION_RUN_FAILED', message: err instanceof Error ? err.message.slice(0, 200) : 'Falha.' });
      }
    });
  });

  // =========================================================================
  // ADMIN v4
  // =========================================================================

  app.get(
    '/api/admin/v4/overview',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'dashboard')),
    (req, res) => {
      const days = Math.min(90, Math.max(1, Number(req.query.days) || 30));
      res.json(getOverview(db, { nowMs: now(), days }));
    }
  );

  app.get(
    '/api/admin/v4/drivers',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'drivers') || canAccessSection(r, 'devices') || canAccessSection(r, 'offers')),
    (req, res) => {
      const q = String(req.query.q ?? '').trim().toLowerCase();
      const status = String(req.query.status ?? 'all').toLowerCase();
      const robot = String(req.query.robot ?? 'all').toLowerCase();
      let items = listDriversV4(db);
      if (q) {
        items = items.filter((d) => {
          const devices = d.devices as Array<Record<string, unknown>>;
          const hay = [
            d.fullName,
            d.username,
            d.email,
            ...devices.flatMap((x) => [x.label, x.deviceCode, x.hwidHash, x.model]),
          ]
            .filter(Boolean)
            .join(' ')
            .toLowerCase();
          return hay.includes(q);
        });
      }
      if (status === 'online') items = items.filter((d) => (d.devices as Array<Record<string, unknown>>).some((x) => x.online === true));
      if (status === 'offline') items = items.filter((d) => !(d.devices as Array<Record<string, unknown>>).some((x) => x.online === true));
      if (robot === 'unlocked') items = items.filter((d) => (d.devices as Array<Record<string, unknown>>).some((x) => x.robotUnlocked === true));
      if (robot === 'locked') items = items.filter((d) => (d.devices as Array<Record<string, unknown>>).length === 0 || (d.devices as Array<Record<string, unknown>>).some((x) => x.robotUnlocked === false));
      res.json({ items, total: items.length, generatedAtMs: now() });
    }
  );

  app.get(
    '/api/admin/v4/drivers/:id',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'drivers') || canAccessSection(r, 'devices')),
    (req, res) => {
      const detail = driverDetailV4(db, req.params.id);
      if (!detail) return res.status(404).json({ error: 'Motorista não encontrado.' });
      res.json(detail);
    }
  );

  app.patch(
    '/api/admin/v4/drivers/:id/prints',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission((r) => FULL_ADMIN(r) || r === 'operator'),
    (req: AdminReq, res) => {
      const driver = db
        .prepare("SELECT id, full_name, prints_enabled FROM drivers WHERE id = ? AND role != 'MASTER'")
        .get(req.params.id) as { id: string; full_name: string; prints_enabled: number } | undefined;
      if (!driver) return res.status(404).json({ error: 'Motorista não encontrado.' });
      const body = req.body && typeof req.body === 'object' ? (req.body as Record<string, unknown>) : {};
      const value = body.printsEnabled ?? body.prints_enabled;
      if (typeof value !== 'boolean') {
        return err400(res, 'INVALID_PRINTS_ENABLED', 'printsEnabled deve ser booleano.');
      }
      db.prepare('UPDATE drivers SET prints_enabled = ? WHERE id = ?').run(value ? 1 : 0, driver.id);
      const printsCount = (db.prepare('SELECT COUNT(*) AS n FROM captures WHERE driver_id = ?').get(driver.id) as { n: number }).n;
      audit(
        req,
        'driver.prints.update',
        { driverId: driver.id, before: Number(driver.prints_enabled) === 1, after: value },
        'PRINTS'
      );
      return res.json({ ok: true, driverId: driver.id, printsEnabled: value, printsCount });
    }
  );

  app.put(
    '/api/admin/v4/drivers/:id/photo',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission((r) => FULL_ADMIN(r) || r === 'operator'),
    (req: AdminReq, res) => {
      const driver = db.prepare("SELECT id, full_name FROM drivers WHERE id = ? AND role != 'MASTER'").get(req.params.id) as { id: string; full_name: string } | undefined;
      if (!driver) return res.status(404).json({ error: 'Motorista não encontrado.' });
      const body = req.body && typeof req.body === 'object' ? (req.body as Record<string, unknown>) : {};
      const rawInput = body.photoBase64 ?? body.photo_b64;
      let clean: string | null = null;
      if (rawInput !== null && rawInput !== undefined && String(rawInput).trim() !== '') {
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
        clean = raw;
      }
      db.prepare('UPDATE drivers SET photo_b64 = ? WHERE id = ?').run(clean, driver.id);
      audit(req, 'driver.photo.update', { driverId: driver.id, hasPhoto: Boolean(clean) }, 'DRIVERS');
      return res.json({ ok: true, driverId: driver.id, photoB64: clean });
    }
  );

  app.patch(
    '/api/admin/v4/devices/:hwid/robot',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission((r) => FULL_ADMIN(r) || r === 'operator'),
    (req: AdminReq, res) => {
      const hwid = req.params.hwid;
      const device = db.prepare('SELECT * FROM devices WHERE hwid_hash = ?').get(hwid) as Record<string, unknown> | undefined;
      if (!device) return res.status(404).json({ error: 'Dispositivo não encontrado.' });
      const body = req.body && typeof req.body === 'object' ? (req.body as Record<string, unknown>) : {};
      if (!bodyHas(body, 'unlocked') && !bodyHas(body, 'delayOverrideMs') && !bodyHas(body, 'jitterOverrideMs') && !bodyHas(body, 'lockReason')) {
        return err400(res, 'NOTHING_TO_UPDATE', 'Informe unlocked, delayOverrideMs, jitterOverrideMs ou lockReason.');
      }
      const before = resolveRobotPolicy(db, { driverId: device.driver_id as string | null, hwid, isAdmin: false });
      const sets: string[] = [];
      const values: Array<string | number | null> = [];
      let unlocking: boolean | null = null;
      if (bodyHas(body, 'unlocked')) {
        if (typeof body.unlocked !== 'boolean') return err400(res, 'INVALID_UNLOCKED', 'unlocked deve ser booleano.');
        unlocking = body.unlocked;
        sets.push('robot_unlocked = ?', 'robot_lock_reason = ?', 'robot_unlocked_at = ?', 'robot_unlocked_by = ?');
        values.push(unlocking ? 1 : 0, unlocking ? '' : cleanLockReason(body.lockReason ?? 'Bloqueado pelo administrador'), new Date(now()).toISOString(), req.admin?.username ?? req.admin?.sub ?? null);
      } else if (bodyHas(body, 'lockReason')) {
        if (String(body.lockReason ?? '').trim().length > 160) return err400(res, 'LOCK_REASON_TOO_LONG', 'Motivo do bloqueio muito longo.');
        sets.push('robot_lock_reason = ?');
        values.push(cleanLockReason(body.lockReason));
      }
      if (bodyHas(body, 'delayOverrideMs')) {
        const delay = optionalDelay(body.delayOverrideMs);
        if (delay === undefined) return err400(res, 'INVALID_DELAY', 'delayOverrideMs deve ser inteiro entre 0 e 10000, ou null para herdar do plano.');
        sets.push('robot_delay_override_ms = ?');
        values.push(delay);
      }
      if (bodyHas(body, 'jitterOverrideMs')) {
        const jitter = optionalJitter(body.jitterOverrideMs);
        if (jitter === undefined) return err400(res, 'INVALID_JITTER', 'jitterOverrideMs deve ser inteiro entre 0 e 2000, ou null.');
        sets.push('robot_jitter_override_ms = ?');
        values.push(jitter);
      }
      if (sets.length === 0) return err400(res, 'NOTHING_TO_UPDATE', 'Nenhum campo válido para atualizar.');
      values.push(hwid);
      db.prepare(`UPDATE devices SET ${sets.join(', ')} WHERE hwid_hash = ?`).run(...values);
      const after = resolveRobotPolicy(db, { driverId: device.driver_id as string | null, hwid, isAdmin: false });
      const action =
        unlocking === true ? 'robot.unlock' : unlocking === false ? 'robot.lock' : bodyHas(body, 'delayOverrideMs') || bodyHas(body, 'jitterOverrideMs') ? 'robot.delay.update' : 'robot.reason.update';
      audit(req, action, {
        hwidHash: hwid.slice(0, 12) + '…',
        driverId: device.driver_id,
        before: { unlocked: before.unlocked, delayMs: before.effectiveRobotDelayMs, reason: before.lockReason },
        after: { unlocked: after.unlocked, delayMs: after.effectiveRobotDelayMs, reason: after.lockReason },
        requested: body,
      }, 'ROBOT');
      const freshDevice = db
        .prepare('SELECT robot_delay_override_ms, robot_jitter_override_ms, robot_unlocked, robot_lock_reason FROM devices WHERE hwid_hash = ?')
        .get(hwid) as Record<string, unknown>;
      res.json({
        ok: true,
        policy: after,
        device: {
          hwidHash: hwid,
          robotUnlocked: after.unlocked,
          robotLockReason: after.lockReason,
          robotDelayOverrideMs: freshDevice.robot_delay_override_ms,
          robotJitterOverrideMs: freshDevice.robot_jitter_override_ms,
        },
      });
    }
  );

  app.patch(
    '/api/admin/v4/drivers/:id/robot',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission((r) => FULL_ADMIN(r) || r === 'operator'),
    (req: AdminReq, res) => {
      const driver = db.prepare('SELECT * FROM drivers WHERE id = ? AND role != \'MASTER\'').get(req.params.id) as Record<string, unknown> | undefined;
      if (!driver) return res.status(404).json({ error: 'Motorista não encontrado.' });
      const body = req.body && typeof req.body === 'object' ? (req.body as Record<string, unknown>) : {};
      const sets: string[] = [];
      const values: Array<string | number | null> = [];
      if (bodyHas(body, 'planId')) {
        const planId = String(body.planId ?? '').trim();
        const plan = getRobotPlan(db, planId);
        if (!plan || !plan.active) return err400(res, 'INVALID_PLAN', 'Plano de robô inexistente ou inativo.');
        if (plan.id === 'admin') return err400(res, 'INVALID_PLAN', 'O plano ADM é reservado à conta administrativa.');
        sets.push('robot_plan_id = ?');
        values.push(plan.id);
      }
      if (bodyHas(body, 'delayOverrideMs')) {
        const delay = optionalDelay(body.delayOverrideMs);
        if (delay === undefined) return err400(res, 'INVALID_DELAY', 'delayOverrideMs deve ser inteiro entre 0 e 10000, ou null para herdar do plano.');
        sets.push('robot_delay_override_ms = ?');
        values.push(delay);
      }
      if (bodyHas(body, 'jitterOverrideMs')) {
        const jitter = optionalJitter(body.jitterOverrideMs);
        if (jitter === undefined) return err400(res, 'INVALID_JITTER', 'jitterOverrideMs deve ser inteiro entre 0 e 2000, ou null.');
        sets.push('robot_jitter_override_ms = ?');
        values.push(jitter);
      }
      if (sets.length === 0) return err400(res, 'NOTHING_TO_UPDATE', 'Informe planId, delayOverrideMs ou jitterOverrideMs.');
      values.push(req.params.id);
      db.prepare(`UPDATE drivers SET ${sets.join(', ')} WHERE id = ?`).run(...values);
      const devices = tenantDevices(db, req.params.id);
      audit(req, 'driver.robot_policy.update', { driverId: req.params.id, requested: body, devices: devices.map((d) => ({ hwid: String(d.hwidHash).slice(0, 12) + '…', delayMs: d.effectiveRobotDelayMs })) }, 'ROBOT');
      res.json({ ok: true, driverId: req.params.id, devices });
    }
  );

  // ---- Planos & regras do robô ----
  app.get(
    '/api/admin/v4/plans',
    requireAdmin,
    requireAdminPermission((r) => FULL_ADMIN(r) || r === 'operator'),
    (_req, res) => {
      const rows = getRobotPlansSafe(db);
      const counts = db
        .prepare('SELECT COALESCE(robot_plan_id, ?) AS plan_id, COUNT(*) AS n FROM drivers WHERE role != \'MASTER\' GROUP BY plan_id')
        .all('padrao') as Array<{ plan_id: string; n: number }>;
      const countMap = new Map(counts.map((c) => [c.plan_id, c.n]));
      const defaultPlan = rows.find((p) => p.is_default === 1) ?? rows.find((p) => p.id === 'padrao');
      const items = rows.map((p) => ({
        ...planToApi(p),
        driversCount: countMap.get(p.id) ?? 0,
        // Efetivo para conta admin; para motorista o default é o plano padrão.
      }));
      res.json({
        items,
        priorityOrder: [...rows].filter((p) => p.active === 1).sort((a, b) => a.priority_rank - b.priority_rank).map(planToApi),
        defaultPlanId: defaultPlan?.id ?? null,
        explanation: [
          'Conta ADM validada no servidor: sempre 0 ms e todos os recursos liberados.',
          'Motorista: override do dispositivo > override do motorista > plano > plano padrão.',
          'O plano nunca desbloqueia o robô de fábrica: somente o ADM libera o dispositivo.',
          'Jitter (0–2000 ms) é aplicado localmente para variar o atraso; ADM não recebe jitter.',
        ],
      });
    }
  );

  app.post(
    '/api/admin/v4/plans',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(FULL_ADMIN),
    (req: AdminReq, res) => {
      const body = req.body && typeof req.body === 'object' ? (req.body as Record<string, unknown>) : {};
      const valid = validatePlanBody(body, true);
      if (valid.error) return err400(res, 'INVALID_PLAN', valid.error);
      const v = valid.values! as Record<string, string | number | null>;
      if (getRobotPlan(db, String(v.id))) return res.status(409).json({ error: 'PLAN_EXISTS', message: 'Já existe um plano com esse id.' });
      const stamp = now();
      const isDefault = Number(v.is_default ?? 0) === 1 ? 1 : 0;
      const active = v.active === undefined ? 1 : Number(v.active);
      try {
        db.prepare('BEGIN').run();
        if (isDefault) db.prepare('UPDATE robot_plans SET is_default = 0').run();
        db.prepare(
          `INSERT INTO robot_plans
            (id, display_name, priority_rank, default_robot_delay_ms, default_robot_jitter_ms,
             default_robot_unlocked, is_default, is_system, active, created_at_ms, updated_at_ms)
           VALUES (?, ?, ?, ?, ?, 0, ?, 0, ?, ?, ?)`
        ).run(v.id, v.display_name, v.priority_rank ?? 100, v.default_robot_delay_ms, v.default_robot_jitter_ms ?? 0, isDefault, active, stamp, stamp);
        db.prepare('COMMIT').run();
      } catch (err) {
        db.prepare('ROLLBACK').run();
        throw err;
      }
      const saved = getRobotPlan(db, String(v.id))!;
      audit(req, 'robot_plan.create', { plan: planToApi(saved) }, 'ROBOT');
      res.status(201).json({ ok: true, item: planToApi(saved) });
    }
  );

  app.patch(
    '/api/admin/v4/plans/:id',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(FULL_ADMIN),
    (req: AdminReq, res) => {
      const existing = getRobotPlan(db, req.params.id);
      if (!existing) return res.status(404).json({ error: 'Plano não encontrado.' });
      const body = req.body && typeof req.body === 'object' ? (req.body as Record<string, unknown>) : {};
      const valid = validatePlanBody(body, false);
      if (valid.error) return err400(res, 'INVALID_PLAN', valid.error);
      const v = valid.values!;
      if (existing.id === 'admin' && bodyHas(body, 'defaultRobotDelayMs') && Number(body.defaultRobotDelayMs) !== 0) {
        return err400(res, 'ADMIN_ALWAYS_ZERO', 'ADM / Prioridade Máxima deve permanecer em 0 ms.');
      }
      if (existing.id === 'admin' && bodyHas(body, 'active') && !body.active) {
        return err400(res, 'PROTECTED_PLAN', 'O plano ADM é de sistema e não pode ser desativado.');
      }
      if (existing.is_default === 1 && bodyHas(body, 'active') && !body.active) {
        return err400(res, 'DEFAULT_PLAN_REQUIRED', 'Defina outro plano como padrão antes de desativar este.');
      }
      const sets: string[] = [];
      const values: Array<string | number | null> = [];
      const colMap: Record<string, string> = {
        display_name: 'display_name',
        priority_rank: 'priority_rank',
        default_robot_delay_ms: 'default_robot_delay_ms',
        default_robot_jitter_ms: 'default_robot_jitter_ms',
        active: 'active',
        is_default: 'is_default',
        default_robot_unlocked: 'default_robot_unlocked',
      };
      for (const [k, val] of Object.entries(v)) {
        if (!colMap[k]) continue;
        if (k === 'default_robot_unlocked') {
          sets.push('default_robot_unlocked = ?');
          values.push(existing.id === 'admin' ? 1 : 0);
        } else {
          sets.push(`${colMap[k]} = ?`);
          values.push(val as string | number | null);
        }
      }
      if (sets.length === 0) return err400(res, 'NOTHING_TO_UPDATE', 'Nenhum campo válido.');
      sets.push('updated_at_ms = ?');
      values.push(now());
      values.push(existing.id);
      try {
        db.prepare('BEGIN').run();
        if (Number(v.is_default) === 1) db.prepare('UPDATE robot_plans SET is_default = 0 WHERE id != ?').run(existing.id);
        db.prepare(`UPDATE robot_plans SET ${sets.join(', ')} WHERE id = ?`).run(...values);
        db.prepare('COMMIT').run();
      } catch (err) {
        db.prepare('ROLLBACK').run();
        throw err;
      }
      const saved = getRobotPlan(db, existing.id)!;
      audit(req, 'robot_plan.update', { planId: existing.id, before: planToApi(existing), after: planToApi(saved) }, 'ROBOT');
      res.json({ ok: true, item: planToApi(saved) });
    }
  );

  // ---- Plataformas (catálogo dinâmico) ----
  app.get(
    '/api/admin/v4/platforms',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'platforms') || canAccessSection(r, 'dashboard')),
    (_req, res) => {
      const rows = listCatalog(db);
      const metrics = catalogMetrics(db);
      const enabledCounts = db
        .prepare('SELECT platform_id, COUNT(*) AS n FROM driver_platforms WHERE enabled = 1 GROUP BY platform_id')
        .all() as Array<{ platform_id: string; n: number }>;
      const enabledMap = new Map(enabledCounts.map((c) => [c.platform_id, c.n]));
      res.json({
        items: rows.map((row) => ({
          ...platformRowToApi(row),
          metrics: metrics[row.slug] ?? {
            slug: row.slug,
            offers: 0,
            accepted: 0,
            acceptanceRate: null,
            offeredPerKm: null,
            realPerKm: null,
            avgDistortionPct: null,
            alerts: 0,
          },
          driversEnabled: enabledMap.get(row.slug) ?? 0,
        })),
        presetIcons: PLATFORM_PRESET_ICONS,
        generatedAtMs: now(),
      });
    }
  );

  app.post(
    '/api/admin/v4/platforms',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission((r) => canAccessSection(r, 'platforms') && r !== 'operator'),
    (req: AdminReq, res) => {
      const body = req.body && typeof req.body === 'object' ? (req.body as Record<string, unknown>) : {};
      const valid = validateCatalogBody(body, true);
      if (valid.error || !valid.row) return err400(res, 'INVALID_PLATFORM', valid.error ?? 'Dados inválidos.');
      const row = valid.row;
      const exists = db.prepare('SELECT 1 FROM platforms_catalog WHERE slug = ?').get(row.slug);
      if (exists) return res.status(409).json({ error: 'PLATFORM_EXISTS', message: 'Já existe uma plataforma com esse slug.' });
      row.updated_by = req.admin?.sub ?? null;
      try {
        db.prepare('BEGIN').run();
        db.prepare(
          `INSERT INTO platforms_catalog
            (slug, display_name, short_code, package_name, brand_color_hex, icon_url, preset_icon,
             default_fee_pct, notification_parser_profile, supports_robot, is_active, sort_order,
             keywords, min_fare_brl, max_fare_brl, logo_b64, created_at_ms, updated_at_ms, updated_by,
             short_name, accent_color, parser_rules_json, active, is_dynamic, version, updated_at)
           VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
        ).run(
          row.slug, row.display_name, row.short_code, row.package_name, row.brand_color_hex,
          row.icon_url, row.preset_icon, row.default_fee_pct, row.notification_parser_profile,
          row.supports_robot, row.is_active, row.sort_order, row.keywords, row.min_fare_brl,
          row.max_fare_brl, row.logo_b64, row.created_at_ms, row.updated_at_ms, row.updated_by,
          row.short_name ?? null, row.accent_color ?? null, row.parser_rules_json ?? null,
          row.active ?? 0, row.is_dynamic ?? 0, row.version ?? 1, row.updated_at ?? null
        );
        syncCatalogToLegacy(db, row, req.admin?.sub ?? null);
        if (body.enableForAllDrivers !== false) {
          db.prepare(
            `INSERT INTO driver_platforms (driver_id, platform_id, enabled, updated_at)
             SELECT id, ?, 1, ? FROM drivers WHERE role != 'MASTER'
             ON CONFLICT(driver_id, platform_id) DO UPDATE SET enabled = 1, updated_at = excluded.updated_at`
          ).run(row.slug, new Date(now()).toISOString());
        }
        bumpPlatformsCatalogVersion(db);
        db.prepare('COMMIT').run();
      } catch (err) {
        db.prepare('ROLLBACK').run();
        throw err;
      }
      const saved = listCatalog(db).find((p) => p.slug === row.slug) ?? row;
      audit(req, 'platform_catalog.create', { slug: row.slug, displayName: row.display_name, packageName: row.package_name }, 'PLATFORM');
      res.status(201).json({ ok: true, item: platformRowToApi(saved), version: catalogVersion(db) });
    }
  );

  app.patch(
    '/api/admin/v4/platforms/:slug',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission((r) => canAccessSection(r, 'platforms') && r !== 'operator'),
    (req: AdminReq, res) => {
      const row = listCatalog(db).find((p) => p.slug === req.params.slug);
      if (!row) return res.status(404).json({ error: 'Plataforma não encontrada.' });
      const body = req.body && typeof req.body === 'object' ? (req.body as Record<string, unknown>) : {};
      const valid = validateCatalogBody(body, false, row);
      if (valid.error || !valid.row) return err400(res, 'INVALID_PLATFORM', valid.error ?? 'Dados inválidos.');
      const next = valid.row;
      next.updated_by = req.admin?.sub ?? null;
      db.prepare('BEGIN').run();
      try {
        db.prepare(
          `UPDATE platforms_catalog SET
             display_name=?, short_code=?, package_name=?, brand_color_hex=?, icon_url=?, preset_icon=?,
             default_fee_pct=?, notification_parser_profile=?, supports_robot=?, is_active=?, sort_order=?,
             keywords=?, min_fare_brl=?, max_fare_brl=?, updated_at_ms=?, updated_by=?,
             short_name=?, accent_color=?, parser_rules_json=?, active=?, version=?, updated_at=?
           WHERE slug = ?`
        ).run(
          next.display_name, next.short_code, next.package_name, next.brand_color_hex, next.icon_url,
          next.preset_icon, next.default_fee_pct, next.notification_parser_profile, next.supports_robot,
          next.is_active, next.sort_order, next.keywords, next.min_fare_brl, next.max_fare_brl,
          next.updated_at_ms, next.updated_by,
          next.short_name ?? null, next.accent_color ?? null, next.parser_rules_json ?? null,
          next.active ?? 0, next.version || 1, next.updated_at ?? null, row.slug
        );
        syncCatalogToLegacy(db, next, req.admin?.sub ?? null);
        if (bodyHas(body, 'enableForAllDrivers')) {
          if (body.enableForAllDrivers) {
            db.prepare(
              `INSERT INTO driver_platforms (driver_id, platform_id, enabled, updated_at)
               SELECT id, ?, 1, ? FROM drivers WHERE role != 'MASTER'
               ON CONFLICT(driver_id, platform_id) DO UPDATE SET enabled = 1, updated_at = excluded.updated_at`
            ).run(row.slug, new Date(now()).toISOString());
          } else {
            db.prepare('UPDATE driver_platforms SET enabled = 0, updated_at = ? WHERE platform_id = ?').run(new Date(now()).toISOString(), row.slug);
          }
        }
        bumpPlatformsCatalogVersion(db);
        db.prepare('COMMIT').run();
      } catch (err) {
        db.prepare('ROLLBACK').run();
        throw err;
      }
      const saved = listCatalog(db).find((p) => p.slug === row.slug)!;
      audit(req, 'platform_catalog.update', { slug: row.slug, before: { displayName: row.display_name, active: Boolean(row.is_active) }, after: { displayName: saved.display_name, active: Boolean(saved.is_active) } }, 'PLATFORM');
      res.json({ ok: true, item: platformRowToApi(saved), version: catalogVersion(db) });
    }
  );

  // ---- Explorador de ofertas ----
  app.get(
    '/api/admin/v4/offers',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'offers')),
    (req, res) => {
      const filter = mapOfferFilterFromQuery(req.query as Record<string, unknown>);
      const page = Math.max(1, Math.trunc(Number(req.query.page) || 1));
      const pageSize = Math.min(200, Math.max(1, Math.trunc(Number(req.query.pageSize) || 25)));
      const sort = String(req.query.sort ?? 'recent');
      const data = listTelemetryOffers(db, filter, { page, pageSize, sort });
      res.json({
        ...data,
        filters: {
          total: data.total,
          drivers: db.prepare("SELECT id, full_name AS name FROM drivers WHERE role != 'MASTER' ORDER BY full_name").all(),
          platforms: listCatalog(db).map((p) => ({ slug: p.slug, name: p.display_name, color: p.brand_color_hex })),
          outcomes: [
            { value: 'detected', label: 'Detectada' },
            { value: 'accepted', label: 'Aceita' },
            { value: 'rejected_user', label: 'Recusada pelo usuário' },
            { value: 'rejected_robot', label: 'Recusada pelo robô' },
            { value: 'expired', label: 'Expirada' },
            { value: 'failed', label: 'Falha' },
            { value: 'cancelled', label: 'Cancelada' },
          ],
        },
        generatedAtMs: now(),
      });
    }
  );

  app.get(
    '/api/admin/v4/offers/export',
    requireAdmin,
    requireAdminPermission((r) => canAccessSection(r, 'offers')),
    (req: AdminReq, res) => {
      const filter = mapOfferFilterFromQuery(req.query as Record<string, unknown>);
      const rows = listTelemetryForExport(db, filter);
      const csv = telemetryToCsv(rows);
      logAuditEvent(db, {
        actorId: req.admin?.sub ?? null,
        actorName: req.admin?.username ?? 'Sistema',
        actorRole: req.admin?.role ?? 'system',
        action: 'offers.export_csv',
        meta: { rows: rows.length, filters: filter },
      });
      res.setHeader('Content-Type', 'text/csv; charset=utf-8');
      res.setHeader('Content-Disposition', `attachment; filename="ofertas-rodanorte-${dateKeyFor(now())}.csv"`);
      res.send(csv);
    }
  );

  // ---- Calibração / Inteligência (somente super/admin) ----
  app.get(
    '/api/admin/v4/calibration/status',
    requireAdmin,
    requireAdminPermission(FULL_ADMIN),
    (_req, res) => res.json(getCalibrationStatus(db, now()))
  );

  app.get(
    '/api/admin/v4/calibration/preview',
    requireAdmin,
    requireAdminPermission(FULL_ADMIN),
    (req, res) => {
      ensureCalibrationConfig(db);
      const cfg = calibrationConfig(db);
      const cityKey = sanitizeCityKey(req.query.cityKey ?? cfg.cityKey);
      const days = Math.min(90, Math.max(1, Number(req.query.days) || 30));
      const aggregate = preaggregateTelemetry(db, { nowMs: now(), cityKey, windowDays: days });
      const built = buildDeepSeekPrompt(aggregate);
      const promptTokensApprox = Math.ceil(built.prompt.length / 4);
      res.json({
        preview: aggregate,
        compactPayload: built.compactPayload,
        promptChars: built.prompt.length,
        estimatedPromptTokens: promptTokensApprox,
        maxCompletionTokens: 700,
        estimatedCostUsdPerRun:
          (promptTokensApprox / 1_000_000) * cfg.inputPricePerMUsd + (700 / 1_000_000) * cfg.outputPricePerMUsd,
        estimatedCostUsdMonth:
          30 * ((promptTokensApprox / 1_000_000) * cfg.inputPricePerMUsd + (700 / 1_000_000) * cfg.outputPricePerMUsd),
        priceNote: 'Estimativa configurável; valores de referência em app_config. Consulte a tabela vigente do provedor.',
        willCallAi: aggregate.sampleSize >= 20 && cfg.keyConfigured && cfg.mode === 'dev',
        sampleReady: aggregate.sampleSize >= 20,
      });
    }
  );

  app.get(
    '/api/admin/v4/calibration/runs',
    requireAdmin,
    requireAdminPermission(FULL_ADMIN),
    (req, res) => {
      const limit = Math.min(200, Math.max(1, Math.trunc(Number(req.query.limit) || 50)));
      const rows = db
        .prepare('SELECT id, date_key, city_key, mode, trigger_source, status, phase, sample_size, model, prompt_tokens, completion_tokens, total_tokens, estimated_cost_usd, error, started_at_ms, finished_at_ms, duration_ms, triggered_by FROM calibration_run_logs ORDER BY started_at_ms DESC LIMIT ?')
        .all(limit) as Array<Record<string, unknown>>;
      res.json({
        items: rows.map((r) => ({
          id: r.id, dateKey: r.date_key, cityKey: r.city_key, mode: r.mode, trigger: r.trigger_source, status: r.status,
          phase: r.phase, sampleSize: r.sample_size, model: r.model, promptTokens: r.prompt_tokens,
          completionTokens: r.completion_tokens, totalTokens: r.total_tokens, estimatedCostUsd: r.estimated_cost_usd,
          error: r.error, startedAtMs: r.started_at_ms, finishedAtMs: r.finished_at_ms, durationMs: r.duration_ms,
          triggeredBy: r.triggered_by,
        })),
      });
    }
  );

  app.post(
    '/api/admin/v4/calibration/run',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(FULL_ADMIN),
    asyncHandler<AdminReq>(async (req, res) => {
      const body = req.body && typeof req.body === 'object' ? (req.body as Record<string, unknown>) : {};
      if (body.confirm !== true) return err400(res, 'CONFIRM_REQUIRED', 'Confirme a execução antes de disparar a calibração.');
      ensureCalibrationConfig(db);
      const cfg = calibrationConfig(db);
      if (body.dryRun === true) {
        const aggregate = preaggregateTelemetry(db, { nowMs: now(), cityKey: sanitizeCityKey(body.cityKey ?? cfg.cityKey) });
        const built = buildDeepSeekPrompt(aggregate);
        return res.json({ status: 'dry_run', preview: aggregate, compactPayload: built.compactPayload, promptChars: built.prompt.length });
      }
      if (cfg.mode !== 'dev') {
        return res.status(403).json({
          error: 'CALIBRATION_MANUAL_DEV_ONLY',
          message: 'Disparo manual real só é permitido no modo dev. Em produção, a rotina diária agendada executa a calibração.',
        });
      }
      const result = await runCalibration(db, {
        nowMs: now(),
        mode: 'dev',
        trigger: 'manual',
        force: body.force !== false,
        cityKey: typeof body.cityKey === 'string' ? body.cityKey : undefined,
        fetchImpl: deps.fetchImpl,
        triggerActor: `${req.admin?.username ?? 'admin'}:${req.admin?.role ?? 'admin'}`,
      });
      const who = actor(req);
      logAuditEvent(db, {
        actorId: who.id,
        actorName: who.name,
        actorRole: who.role,
        action: 'calibration.run',
        meta: {
          result: result.status,
          runId: 'runId' in result ? result.runId : null,
          tokens: 'usage' in result ? result.usage.totalTokens : 0,
        },
      });
      return res.json({ ok: true, ...result });
    })
  );

  app.patch(
    '/api/admin/v4/calibration/config',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(FULL_ADMIN),
    (req: AdminReq, res) => {
      const body = req.body && typeof req.body === 'object' ? (req.body as Record<string, unknown>) : {};
      ensureCalibrationConfig(db);
      const before = calibrationConfig(db);
      const updates: Array<[string, unknown]> = [];
      if (bodyHas(body, 'mode')) {
        const mode = String(body.mode ?? '').toLowerCase();
        if (mode !== 'dev' && mode !== 'prod') return err400(res, 'INVALID_MODE', 'modo deve ser dev ou prod.');
        updates.push(['calibration_mode', mode]);
      }
      if (bodyHas(body, 'dailyEnabled')) updates.push(['calibration_daily_enabled', Boolean(body.dailyEnabled)]);
      if (bodyHas(body, 'model')) {
        const model = String(body.model ?? '').trim();
        if (!/^[a-zA-Z0-9._:-]{2,64}$/.test(model)) return err400(res, 'INVALID_MODEL', 'modelo DeepSeek inválido.');
        updates.push(['deepseek_model', model]);
      }
      if (bodyHas(body, 'cityKey')) updates.push(['calibration_city_key', sanitizeCityKey(body.cityKey)]);
      for (const key of ['inputPricePerMUsd', 'outputPricePerMUsd'] as const) {
        if (bodyHas(body, key)) {
          const v = Number(body[key]);
          if (!Number.isFinite(v) || v < 0 || v > 1000) return err400(res, 'INVALID_PRICE', `${key} inválido.`);
          updates.push([key === 'inputPricePerMUsd' ? 'deepseek_input_price_per_m_usd' : 'deepseek_output_price_per_m_usd', v]);
        }
      }
      if (updates.length === 0) return err400(res, 'NOTHING_TO_UPDATE', 'Nenhum campo válido.');
      const iso = new Date(now()).toISOString();
      const stmt = db.prepare(
        `INSERT INTO app_config (key, value, updated_at, updated_by) VALUES (?, ?, ?, ?)
         ON CONFLICT(key) DO UPDATE SET value = excluded.value, updated_at = excluded.updated_at, updated_by = excluded.updated_by`
      );
      for (const [key, value] of updates) stmt.run(key, JSON.stringify(value), iso, req.admin?.sub !== 'env-super' ? req.admin?.sub ?? null : null);
      const after = calibrationConfig(db);
      audit(req, 'calibration.config.update', { before: { mode: before.mode, model: before.model, dailyEnabled: before.dailyEnabled, cityKey: before.cityKey }, after: { mode: after.mode, model: after.model, dailyEnabled: after.dailyEnabled, cityKey: after.cityKey } }, 'INTELLIGENCE');
      res.json({ ok: true, config: after });
    }
  );

  // ---- Sistema, releases e auditoria ----
  app.get(
    '/api/admin/v4/system',
    requireAdmin,
    requireAdminPermission((r) => FULL_ADMIN(r) || canAccessSection(r, 'logs')),
    (_req, res) => {
      ensureCalibrationConfig(db);
      const cfg = calibrationConfig(db);
      const dbList = db.prepare('PRAGMA database_list').all() as Array<{ name: string; file: string }>;
      const main = dbList.find((d) => d.name === 'main');
      const dbFile = main?.file || '';
      let dbFileSize = 0;
      try {
        if (dbFile) dbFileSize = fs.statSync(dbFile).size;
      } catch {
        dbFileSize = 0;
      }
      const quick = db.prepare('PRAGMA quick_check').all() as Array<Record<string, unknown>>;
      const count = (table: string): number => {
        try {
          return (db.prepare(`SELECT COUNT(*) AS n FROM ${table}`).get() as { n: number }).n;
        } catch {
          return 0;
        }
      };
      const releases = db.prepare('SELECT * FROM app_releases ORDER BY version DESC LIMIT 30').all() as Array<Record<string, unknown>>;
      const devReleases = db.prepare('SELECT * FROM app_releases_dev ORDER BY version DESC LIMIT 10').all() as Array<Record<string, unknown>>;
      const latest = releases[0] as Record<string, unknown> | undefined;
      const latestCalibration = getCalibrationStatus(db, now());
      res.json({
        generatedAtMs: now(),
        server: { node: process.version, uptimeSeconds: Math.floor(process.uptime()), environment: process.env.NODE_ENV || 'development' },
        database: {
          engine: 'SQLite (node:sqlite)',
          file: dbFile || ':memory:',
          fileSizeBytes: dbFileSize,
          walMode: String((db.prepare('PRAGMA journal_mode').get() as { journal_mode?: string } | undefined)?.journal_mode ?? 'unknown'),
          quickCheck: quick,
          ok: quick.length > 0 && String(quick[0]?.quick_check ?? '').toLowerCase() === 'ok',
          counts: {
            drivers: count('drivers'),
            devices: count('devices'),
            offersTelemetry: count('offer_telemetry_events'),
            platforms: count('platforms_catalog'),
            plans: count('robot_plans'),
            calibrationRuns: count('calibration_run_logs'),
            dailyCalibrations: count('daily_calibration'),
            auditLogs: count('panel_logs'),
          },
        },
        backup: { configured: isBackupEnabled(), provider: 'Supabase/Postgres (backup)', note: isBackupEnabled() ? 'BACKUP_DATABASE_URL configurada; snapshots automáticos ativos.' : 'Sem BACKUP_DATABASE_URL; operação local.' },
        calibration: { mode: cfg.mode, model: cfg.model, dailyEnabled: cfg.dailyEnabled, keyConfigured: cfg.keyConfigured, nextCronAtMs: latestCalibration.nextCronAtMs, nextCronLabel: latestCalibration.nextCronLabel, lastRun: latestCalibration.lastRun },
        releases: releases.map((r) => ({
          version: r.version,
          fileName: r.file_name,
          sizeBytes: r.size_bytes,
          sha256: r.sha256,
          changelog: r.changelog,
          mandatory: Boolean(r.mandatory),
          publishedAt: r.published_at,
        })),
        devReleases,
        latestRelease: latest ? { version: latest.version, fileName: latest.file_name, sha256: latest.sha256, mandatory: Boolean(latest.mandatory), publishedAt: latest.published_at } : null,
      });
    }
  );

  app.get(
    '/api/admin/v4/audit',
    requireAdmin,
    requireAdminPermission((r) => FULL_ADMIN(r) || canAccessSection(r, 'logs')),
    (req, res) => {
      const limit = Math.min(200, Math.max(1, Math.trunc(Number(req.query.limit) || 50)));
      const offset = Math.max(0, Math.trunc(Number(req.query.offset) || 0));
      const where: string[] = ['1=1'];
      const params: Array<string | number> = [];
      if (req.query.action) {
        where.push('action LIKE ?');
        params.push(`%${String(req.query.action).slice(0, 80)}%`);
      }
      if (req.query.q) {
        const like = `%${String(req.query.q).slice(0, 120)}%`;
        where.push("(COALESCE(actor_name,'') LIKE ? COLLATE NOCASE OR COALESCE(action,'') LIKE ? COLLATE NOCASE OR COALESCE(meta,'') LIKE ? COLLATE NOCASE)");
        params.push(like, like, like);
      }
      const w = where.join(' AND ');
      const total = (db.prepare(`SELECT COUNT(*) AS n FROM panel_logs WHERE ${w}`).get(...params) as { n: number }).n;
      const rows = db
        .prepare(`SELECT id, actor_id, actor_name, actor_role, action, flag, meta, ts, created_at FROM panel_logs WHERE ${w} ORDER BY ts DESC LIMIT ? OFFSET ?`)
        .all(...params, limit, offset) as Array<Record<string, unknown>>;
      res.json({
        total,
        limit,
        offset,
        items: rows.map((r) => ({
          id: r.id,
          actorId: r.actor_id,
          actorName: r.actor_name,
          actorRole: r.actor_role,
          action: r.action,
          flag: r.flag,
          meta: typeof r.meta === 'string' ? safeJson(r.meta) : r.meta,
          ts: r.ts,
          createdAt: r.created_at,
        })),
      });
    }
  );

  // =========================================================================
  // v5 — IA confirmada, candidatas a plataformas e anomalias de captura
  // =========================================================================
  const aiEstimateHandler = asyncHandler<AdminReq>(async (req, res) => {
    const body = req.body && typeof req.body === 'object' ? (req.body as Record<string, unknown>) : {};
    const actionType = String(body.actionType ?? body.action_type ?? '').trim().toLowerCase();
    const targetRef = String(body.targetRef ?? body.target_ref ?? '').trim();
    if (!AI_ACTION_TYPES.includes(actionType as AiActionType)) {
      return err400(res, 'INVALID_AI_ACTION', `actionType deve ser um de: ${AI_ACTION_TYPES.join(', ')}.`);
    }
    const estimated = estimateAiAction(db, actionType as AiActionType, targetRef);
    if (!estimated.ok) {
      return res.status(estimated.status === 'not_found' ? 404 : 400).json({ ok: false, error: 'AI_ESTIMATE_FAILED', message: estimated.error });
    }
    return res.json(estimated.estimate);
  });

  const aiExecuteHandler = asyncHandler<AdminReq>(async (req, res) => {
    const body = req.body && typeof req.body === 'object' ? (req.body as Record<string, unknown>) : {};
    if (body.confirmTokenSpend !== true) {
      return err400(res, 'CONFIRM_TOKEN_SPEND_REQUIRED', 'Confirme explicitamente o consumo real de tokens (confirmTokenSpend: true).');
    }
    const actionType = String(body.actionType ?? body.action_type ?? '').trim().toLowerCase();
    const targetRef = String(body.targetRef ?? body.target_ref ?? '').trim();
    if (!AI_ACTION_TYPES.includes(actionType as AiActionType)) {
      return err400(res, 'INVALID_AI_ACTION', `actionType deve ser um de: ${AI_ACTION_TYPES.join(', ')}.`);
    }
    const who = actor(req);
    const result = await executeAiAction(db, {
      actionType: actionType as AiActionType,
      targetRef,
      requestedBy: who.name,
      autoApprove: body.autoApprove === true,
      fetchImpl: deps.fetchImpl,
      nowMs: now(),
    });
    audit(req, 'ai.execute', {
      actionType, targetRef, status: result.status, ok: result.ok,
      usageLogId: result.usageLogId ?? null, usage: result.usage ?? null,
      autoApproved: Boolean(result.autoApproved), approvedPlatformSlug: result.approvedPlatformSlug ?? null,
    }, 'AI');
    if (!result.ok) {
      const keyMissing = String(result.error || '').includes('DEEPSEEK_API_KEY');
      return res.status(keyMissing ? 503 : result.status === 'error' ? 502 : 422).json({
        ...result, error: keyMissing ? 'AI_NOT_CONFIGURED' : result.status === 'invalid_response' ? 'AI_INVALID_RESPONSE' : 'AI_EXECUTION_FAILED',
        message: result.error || 'Falha na execução da IA.',
      });
    }
    return res.json(result);
  });

  app.post('/api/admin/v4/ai/estimate', requireAdmin, verifyCsrf, requireAdminPermission(FULL_ADMIN), aiEstimateHandler);
  app.post('/api/admin/v4/ai/execute', requireAdmin, verifyCsrf, requireAdminPermission(FULL_ADMIN), aiExecuteHandler);
  // Alias curto documentado (mesma autenticação/CSRF do painel).
  app.post('/api/ai/estimate', requireAdmin, verifyCsrf, requireAdminPermission(FULL_ADMIN), aiEstimateHandler);
  app.post('/api/ai/execute', requireAdmin, verifyCsrf, requireAdminPermission(FULL_ADMIN), aiExecuteHandler);

  app.get('/api/admin/v4/ai/usage', requireAdmin, requireAdminPermission(FULL_ADMIN), (_req, res) => {
    res.json(getAiUsageSummary(db, now()));
  });

  // =========================================================================
  // v5.3 — Prints dos motoristas: galeria única, agrupada por dia
  // =========================================================================
  app.get('/api/admin/v4/prints', requireAdmin, requireAdminPermission((r) => canAccessSection(r, 'captures')), (req, res) => {
    const q = String(req.query.q ?? '').trim().toLowerCase().slice(0, 100);
    const driverId = String(req.query.driverId ?? 'all');
    const platform = String(req.query.platform ?? 'all');
    const action = String(req.query.action ?? 'all');
    const days = Math.max(0, Math.trunc(Number(req.query.days) || 0));
    const page = Math.max(1, Math.trunc(Number(req.query.page) || 1));
    const pageSize = Math.min(200, Math.max(1, Math.trunc(Number(req.query.pageSize) || 60)));
    const rows = db
      .prepare(
        `SELECT c.id, c.driver_id, c.platform_name, c.fare_brl, c.total_km, c.duration_minutes,
                c.action, c.reason, c.width, c.height, c.captured_at, c.created_at, c.package_name,
                d.username AS driver_username, d.full_name AS driver_full_name
           FROM captures c
           LEFT JOIN drivers d ON d.id = c.driver_id
          ORDER BY c.captured_at DESC, c.created_at DESC
          LIMIT 1000`
      )
      .all() as Array<Record<string, any>>;
    const candidateRows = db.prepare('SELECT id, package_name, detected_app_name, status FROM platform_candidates').all() as Array<Record<string, any>>;
    const catalogRows = db.prepare('SELECT slug, display_name, package_name, card_variants_json FROM platforms_catalog').all() as Array<Record<string, any>>;
    const candidatesByPackage = new Map(candidateRows.map((c) => [String(c.package_name).toLowerCase(), c]));
    const catalogByPackage = new Map(catalogRows.filter((c) => c.package_name).map((c) => [String(c.package_name).toLowerCase(), c]));
    const catalogByDisplay = new Map(catalogRows.map((c) => [String(c.display_name).toLowerCase(), c]));
    const catalogBySlug = new Map(catalogRows.map((c) => [String(c.slug).toLowerCase(), c]));
    const dayKeyFmt = new Intl.DateTimeFormat('sv-SE', { timeZone: 'America/Porto_Velho', year: 'numeric', month: '2-digit', day: '2-digit' });
    const dayLabelFmt = new Intl.DateTimeFormat('pt-BR', { timeZone: 'America/Porto_Velho', day: '2-digit', month: '2-digit', year: 'numeric' });
    const dayKeyOf = (ms: number) => dayKeyFmt.format(new Date(ms));
    const nowMs = now();
    const todayKey = dayKeyOf(nowMs);
    const sinceMs = days > 0 ? nowMs - days * 86_400_000 : 0;
    const all = rows.map((r) => {
      const pkg = r.package_name ? String(r.package_name).toLowerCase() : '';
      const candidate = pkg ? candidatesByPackage.get(pkg) : undefined;
      const catalog = pkg ? catalogByPackage.get(pkg) : (catalogByDisplay.get(String(r.platform_name || '').toLowerCase()) || catalogBySlug.get(String(r.platform_name || '').toLowerCase()));
      const capturedMs = Date.parse(String(r.captured_at || r.created_at || '')) || 0;
      const actionLabel = String(r.action || '');
      const kind = pkg || actionLabel === 'CANDIDATA_PLATAFORMA' ? 'candidate' : 'offer';
      let variants = 0;
      try { const v = JSON.parse(String(catalog?.card_variants_json || '[]')); variants = Array.isArray(v) ? v.length : 0; } catch { variants = 0; }
      const analysisAction = catalog ? 'card_update' : (candidate ? 'platform_analyze' : null);
      return {
        id: r.id,
        driverId: r.driver_id,
        driverName: r.driver_full_name || r.driver_username || 'Sem motorista vinculado',
        driverUsername: r.driver_username || null,
        platformName: r.platform_name,
        platform: r.platform_name,
        fareBrl: Number(r.fare_brl || 0),
        totalKm: Number(r.total_km || 0),
        durationMinutes: Number(r.duration_minutes || 0),
        action: actionLabel,
        actionLabel: actionLabel === 'CANDIDATA_PLATAFORMA' ? 'Candidata a plataforma' : actionLabel,
        reason: r.reason,
        width: Number(r.width || 0),
        height: Number(r.height || 0),
        capturedAt: r.captured_at,
        capturedAtMs: capturedMs,
        createdAt: r.created_at,
        packageName: r.package_name || null,
        kind,
        imageUrl: `/api/admin/captures/${encodeURIComponent(String(r.id))}/image`,
        candidateId: candidate?.id || null,
        candidateStatus: candidate?.status || null,
        catalogSlug: catalog?.slug || null,
        cardVariantsCount: variants,
        analysisAction,
        analysisTarget: catalog ? String(r.id) : (candidate ? String(candidate.package_name) : null),
      };
    }).filter((item) => {
      if (driverId && driverId !== 'all' && item.driverId !== driverId) return false;
      if (platform && platform !== 'all' && item.platformName !== platform) return false;
      if (action && action !== 'all' && item.action !== action) return false;
      if (days > 0 && item.capturedAtMs < sinceMs) return false;
      if (q) {
        const hay = `${item.driverName} ${item.driverUsername || ''} ${item.platformName} ${item.packageName || ''} ${item.action} ${item.reason}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });
    const facets = (keyFn: (i: any) => string, labelFn: (i: any) => string) => {
      const map = new Map<string, { value: string; label: string; count: number }>();
      for (const item of all) {
        const value = keyFn(item);
        if (!value) continue;
        const cur = map.get(value);
        if (cur) cur.count++;
        else map.set(value, { value, label: labelFn(item), count: 1 });
      }
      return Array.from(map.values()).sort((a, b) => b.count - a.count);
    };
    const daysMap = new Map<string, { dayKey: string; label: string; count: number; drivers: string[]; platforms: string[] }>();
    for (const item of all) {
      if (!item.capturedAtMs) continue;
      const key = dayKeyOf(item.capturedAtMs);
      let day = daysMap.get(key);
      if (!day) { day = { dayKey: key, label: dayLabelFmt.format(new Date(item.capturedAtMs)), count: 0, drivers: [], platforms: [] }; daysMap.set(key, day); }
      day.count++;
      if (item.driverName && !day.drivers.includes(item.driverName)) day.drivers.push(item.driverName);
      if (item.platformName && !day.platforms.includes(item.platformName)) day.platforms.push(item.platformName);
    }
    const total = all.length;
    const items = all.slice((page - 1) * pageSize, page * pageSize);
    res.json({
      generatedAtMs: nowMs,
      page,
      pageSize,
      total,
      totalPages: Math.max(1, Math.ceil(total / pageSize)),
      counts: {
        total,
        today: all.filter((i) => i.capturedAtMs && dayKeyOf(i.capturedAtMs) === todayKey).length,
        candidates: all.filter((i) => i.kind === 'candidate').length,
        withAnalysis: all.filter((i) => i.analysisAction).length,
        drivers: new Set(all.map((i) => i.driverId).filter(Boolean)).size,
        platforms: new Set(all.map((i) => i.platformName).filter(Boolean)).size,
      },
      days: Array.from(daysMap.values()).sort((a, b) => b.dayKey.localeCompare(a.dayKey)).slice(0, 60),
      platformFacets: facets((i) => i.platformName, (i) => i.platformName),
      driverFacets: facets((i) => i.driverId || '', (i) => i.driverName),
      actionFacets: facets((i) => i.action, (i) => i.actionLabel),
      items,
    });
  });

  app.get('/api/admin/v4/platform-candidates/:id/print', requireAdmin, requireAdminPermission((r) => canAccessSection(r, 'platforms') || canAccessSection(r, 'captures') || canAccessSection(r, 'dashboard')), (req, res) => {
    const candidate = getPlatformCandidate(db, req.params.id);
    if (!candidate) return res.status(404).json({ error: 'CANDIDATE_NOT_FOUND' });
    const row = db
      .prepare("SELECT image_b64 FROM captures WHERE package_name = ? AND action = 'CANDIDATA_PLATAFORMA' ORDER BY created_at DESC LIMIT 1")
      .get(String(candidate.package_name)) as { image_b64?: string } | undefined;
    if (!row?.image_b64) return res.status(404).json({ error: 'PRINT_NOT_FOUND', message: 'Nenhum print recebido para esta candidata ainda.' });
    res.setHeader('Content-Type', 'image/jpeg');
    res.setHeader('Cache-Control', 'private, max-age=60');
    return res.send(Buffer.from(row.image_b64, 'base64'));
  });

  app.post('/api/admin/v4/platform-candidates/:id/enable-print', requireAdmin, verifyCsrf, requireAdminPermission(FULL_ADMIN), (req: AdminReq, res) => {
    const candidate = getPlatformCandidate(db, req.params.id);
    if (!candidate) return res.status(404).json({ error: 'CANDIDATE_NOT_FOUND' });
    const packageName = String(candidate.package_name);
    const raw = db.prepare('SELECT * FROM platform_candidates WHERE package_name = ?').get(packageName) as Record<string, unknown> | undefined;
    let ids: string[] = [];
    try { const parsed = JSON.parse(String(raw?.driver_ids_json || '[]')); if (Array.isArray(parsed)) ids = parsed.map(String).filter(Boolean); } catch { ids = []; }
    if (ids.length === 0) {
      const lastCapture = db.prepare("SELECT driver_id FROM captures WHERE package_name = ? AND driver_id IS NOT NULL ORDER BY created_at DESC LIMIT 1").get(packageName) as { driver_id: string } | undefined;
      if (lastCapture?.driver_id) ids = [lastCapture.driver_id];
    }
    const enabled: Array<{ id: string; fullName: string }> = [];
    for (const driverId of ids) {
      const driver = db.prepare('SELECT id, full_name FROM drivers WHERE id = ?').get(driverId) as { id: string; full_name: string } | undefined;
      if (!driver) continue;
      db.prepare('UPDATE drivers SET prints_enabled = 1 WHERE id = ?').run(driverId);
      enabled.push({ id: driver.id, fullName: driver.full_name });
    }
    audit(req, 'platform_candidate.enable_print', { candidateId: raw?.id ?? null, packageName, enabledDrivers: enabled.map((d) => d.id) }, 'PRINT');
    return res.json({
      ok: enabled.length > 0,
      candidateId: raw?.id ?? null,
      packageName,
      enabledDrivers: enabled,
      message: enabled.length > 0
        ? `Print liberado para ${enabled.length} motorista(s). O próximo card detectado será enviado automaticamente para análise.`
        : 'Nenhum motorista vinculado à candidata foi encontrado para liberar o print.',
    });
  });

  app.get('/api/admin/v4/weekly-rhythm', requireAdmin, requireAdminPermission((r) => canAccessSection(r, 'dashboard')), (_req, res) => {
    res.json(weeklyRhythm(db, { nowMs: now() }));
  });

  app.get('/api/admin/v4/platform-candidates', requireAdmin, requireAdminPermission((r) => canAccessSection(r, 'platforms') || canAccessSection(r, 'dashboard')), (req, res) => {
    const status = String(req.query.status ?? 'active').toLowerCase();
    const list = listPlatformCandidates(db, { status, limit: Math.min(200, Math.max(1, Number(req.query.limit) || 100)) });
    res.json({
      ...list,
      ignored: listIgnoredPlatforms(db),
      catalogVersion: getPlatformsCatalogVersion(db),
      generatedAtMs: now(),
    });
  });

  app.post(
    '/api/admin/v4/platform-candidates/:id/approve',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(FULL_ADMIN),
    (req: AdminReq, res) => {
      const who = actor(req);
      const result = approvePlatformCandidate(db, req.params.id, {
        actorId: who.id, actorName: who.name, actorRole: who.role,
      });
      if (!result.ok) {
        const status = result.error === 'CANDIDATE_NOT_FOUND' ? 404 : result.error === 'CANDIDATE_ALREADY_APPROVED' || result.error === 'CANDIDATE_IGNORED' ? 409 : 400;
        return res.status(status).json(result);
      }
      return res.json({ ...result, candidate: getPlatformCandidate(db, req.params.id) });
    }
  );

  app.post(
    '/api/admin/v4/platform-candidates/:id/ignore',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(FULL_ADMIN),
    (req: AdminReq, res) => {
      const body = req.body && typeof req.body === 'object' ? (req.body as Record<string, unknown>) : {};
      const who = actor(req);
      const result = ignorePlatformCandidate(db, req.params.id, {
        actorId: who.id, actorName: who.name, actorRole: who.role, reason: typeof body.reason === 'string' ? body.reason : null,
      });
      if (!result.ok) return res.status(404).json({ ok: false, error: result.error || 'CANDIDATE_NOT_FOUND' });
      return res.json({ ok: true, packageName: result.packageName });
    }
  );

  app.post(
    '/api/admin/v4/platform-candidates/restore',
    requireAdmin,
    verifyCsrf,
    requireAdminPermission(FULL_ADMIN),
    (req: AdminReq, res) => {
      const body = req.body && typeof req.body === 'object' ? (req.body as Record<string, unknown>) : {};
      const packageName = String(body.packageName ?? body.package_name ?? '').trim();
      if (!packageName) return err400(res, 'PACKAGE_REQUIRED', 'Informe packageName para restaurar.');
      const who = actor(req);
      const result = restoreIgnoredPlatform(db, packageName, { actorId: who.id, actorName: who.name, actorRole: who.role });
      if (!result.ok) return res.status(404).json({ ok: false, error: result.error || 'NOT_FOUND' });
      return res.json({ ok: true, packageName });
    }
  );

  function anomalyGroupView(row: Record<string, unknown>, catalog: Array<{ slug: string; display_name: string }>): Record<string, unknown> {
    let samples: unknown[] = [];
    try { const parsed = JSON.parse(String(row.samples_json || '[]')); samples = Array.isArray(parsed) ? parsed : []; } catch { samples = []; }
    const platform = String(row.platform || '');
    const matched = catalog.find((c) => c.slug.toLowerCase() === platform.toLowerCase())
      || catalog.find((c) => c.display_name.toLowerCase() === platform.toLowerCase());
    return {
      id: row.id,
      source: row.source,
      platform,
      platformName: matched?.display_name || platform,
      driverId: row.driver_id,
      appVersion: row.app_version,
      anomalyType: row.anomaly_type,
      status: row.status,
      occurrences: Number(row.occurrences || 0),
      windowMs: Number(row.window_ms || 0),
      firstSeenMs: Number(row.first_seen_ms || 0),
      lastSeenMs: Number(row.last_seen_ms || 0),
      samples,
      reviewedBy: row.reviewed_by,
      reviewedAt: row.reviewed_at,
      createdAt: row.created_at,
      updatedAt: row.updated_at,
    };
  }

  app.get('/api/admin/v4/anomalies', requireAdmin, requireAdminPermission((r) => canAccessSection(r, 'logs') || canAccessSection(r, 'dashboard') || canAccessSection(r, 'platforms')), (req, res) => {
    const status = String(req.query.status ?? 'all').toLowerCase();
    const limit = Math.min(200, Math.max(1, Number(req.query.limit) || 100));
    const where = status && status !== 'all' ? 'WHERE status = ?' : '';
    const rows = db.prepare(`SELECT * FROM ride_anomaly_groups ${where} ORDER BY last_seen_ms DESC LIMIT ?`).all(...(where ? [status, limit] : [limit])) as Array<Record<string, unknown>>;
    const counts = db.prepare('SELECT status, COUNT(*) AS n FROM ride_anomaly_groups GROUP BY status').all() as Array<{ status: string; n: number }>;
    const catalog = listCatalog(db).map((c) => ({ slug: c.slug, display_name: c.display_name }));
    const quarantinedRows = (db.prepare("SELECT COUNT(*) AS n FROM rides WHERE COALESCE(is_duplicate,0)=1 AND COALESCE(anomaly_type,'') != ''").get() as { n: number }).n;
    const quarantinedTelemetry = (db.prepare("SELECT COUNT(*) AS n FROM offer_telemetry_events WHERE COALESCE(is_duplicate,0)=1 AND COALESCE(anomaly_type,'') != ''").get() as { n: number }).n;
    res.json({
      items: rows.map((row) => anomalyGroupView(row, catalog)),
      counts: Object.fromEntries(counts.map((c) => [c.status, Number(c.n || 0)])),
      quarantinedRows,
      quarantinedTelemetry,
      config: getRideAnomalyConfig(db),
      generatedAtMs: now(),
    });
  });

  app.get('/api/admin/v4/anomalies/config', requireAdmin, requireAdminPermission(FULL_ADMIN), (_req, res) => {
    res.json({ config: getRideAnomalyConfig(db) });
  });

  app.patch('/api/admin/v4/anomalies/config', requireAdmin, verifyCsrf, requireAdminPermission(FULL_ADMIN), (req: AdminReq, res) => {
    const body = req.body && typeof req.body === 'object' ? (req.body as Record<string, unknown>) : {};
    const patch: Record<string, unknown> = {};
    for (const key of ['dedupeWindowSec', 'burstWindowSec', 'burstThreshold', 'impossibleWindowSec', 'impossibleThreshold', 'outlierFareBrl', 'outlierPerKmBrl', 'groupWindowSec']) {
      if (bodyHas(body, key)) {
        const n = Number(body[key]);
        if (!Number.isFinite(n) || n < 0) return err400(res, 'INVALID_ANOMALY_CONFIG', `${key} inválido.`);
        patch[key] = n;
      }
    }
    if (body.platforms && typeof body.platforms === 'object' && !Array.isArray(body.platforms)) patch.platforms = body.platforms;
    const config = setRideAnomalyConfig(db, patch as any);
    audit(req, 'anomaly_config.update', { patch }, 'ANOMALY');
    res.json({ ok: true, config });
  });

  app.post('/api/admin/v4/anomalies/:id/confirm', requireAdmin, verifyCsrf, requireAdminPermission(FULL_ADMIN), (req: AdminReq, res) => {
    const group = db.prepare('SELECT * FROM ride_anomaly_groups WHERE id = ?').get(req.params.id) as Record<string, unknown> | undefined;
    if (!group) return res.status(404).json({ error: 'ANOMALY_NOT_FOUND' });
    const nowIso = new Date(now()).toISOString();
    const who = actor(req);
    db.prepare("UPDATE ride_anomaly_groups SET status='confirmed_bug', reviewed_by=?, reviewed_at=?, updated_at=? WHERE id=?")
      .run(who.name, nowIso, nowIso, req.params.id);
    audit(req, 'anomaly.confirm_bug', { groupId: req.params.id, platform: group.platform, anomalyType: group.anomaly_type }, 'ANOMALY');
    res.json({ ok: true, id: req.params.id, status: 'confirmed_bug' });
  });

  app.post('/api/admin/v4/anomalies/:id/keep-quarantine', requireAdmin, verifyCsrf, requireAdminPermission(FULL_ADMIN), (req: AdminReq, res) => {
    const group = db.prepare('SELECT * FROM ride_anomaly_groups WHERE id = ?').get(req.params.id) as Record<string, unknown> | undefined;
    if (!group) return res.status(404).json({ error: 'ANOMALY_NOT_FOUND' });
    const nowIso = new Date(now()).toISOString();
    const who = actor(req);
    db.prepare("UPDATE ride_anomaly_groups SET status='quarantined', reviewed_by=?, reviewed_at=?, updated_at=? WHERE id=?")
      .run(who.name, nowIso, nowIso, req.params.id);
    audit(req, 'anomaly.keep_quarantine', { groupId: req.params.id, platform: group.platform, anomalyType: group.anomaly_type }, 'ANOMALY');
    res.json({ ok: true, id: req.params.id, status: 'quarantined' });
  });

  app.post('/api/admin/v4/anomalies/:id/release', requireAdmin, verifyCsrf, requireAdminPermission(FULL_ADMIN), (req: AdminReq, res) => {
    const group = db.prepare('SELECT * FROM ride_anomaly_groups WHERE id = ?').get(req.params.id) as Record<string, unknown> | undefined;
    if (!group) return res.status(404).json({ error: 'ANOMALY_NOT_FOUND' });
    const table = group.source === 'telemetry' ? 'offer_telemetry_events' : 'rides';
    const changed = db.prepare(`UPDATE ${table} SET is_duplicate=0, anomaly_type=NULL, anomaly_group_id=NULL WHERE anomaly_group_id=?`).run(req.params.id);
    const nowIso = new Date(now()).toISOString();
    const who = actor(req);
    db.prepare("UPDATE ride_anomaly_groups SET status='released', reviewed_by=?, reviewed_at=?, updated_at=? WHERE id=?")
      .run(who.name, nowIso, nowIso, req.params.id);
    audit(req, 'anomaly.release', { groupId: req.params.id, releasedRows: Number(changed.changes) }, 'ANOMALY');
    res.json({ ok: true, id: req.params.id, status: 'released', releasedRows: Number(changed.changes) });
  });

  app.post('/api/admin/v4/anomalies/:id/clean', requireAdmin, verifyCsrf, requireAdminPermission(FULL_ADMIN), (req: AdminReq, res) => {
    const group = db.prepare('SELECT * FROM ride_anomaly_groups WHERE id = ?').get(req.params.id) as Record<string, unknown> | undefined;
    if (!group) return res.status(404).json({ error: 'ANOMALY_NOT_FOUND' });
    const table = group.source === 'telemetry' ? 'offer_telemetry_events' : 'rides';
    const deleted = db.prepare(`DELETE FROM ${table} WHERE anomaly_group_id=? AND is_duplicate=1`).run(req.params.id);
    db.prepare(`UPDATE ${table} SET anomaly_group_id=NULL, anomaly_type=NULL, is_duplicate=0 WHERE anomaly_group_id=?`).run(req.params.id);
    const nowIso = new Date(now()).toISOString();
    const who = actor(req);
    db.prepare("UPDATE ride_anomaly_groups SET status='cleaned', reviewed_by=?, reviewed_at=?, updated_at=? WHERE id=?")
      .run(who.name, nowIso, nowIso, req.params.id);
    audit(req, 'anomaly.clean_duplicates', { groupId: req.params.id, deletedRows: Number(deleted.changes) }, 'ANOMALY');
    res.json({ ok: true, id: req.params.id, status: 'cleaned', deletedRows: Number(deleted.changes) });
  });
}
