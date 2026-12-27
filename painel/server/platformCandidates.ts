import crypto from 'node:crypto';
import type { RodaDb } from './db.ts';
import { logAuditEvent } from './db.ts';
import {
  newCatalogRow,
  platformRowToApi,
  syncCatalogToLegacy,
} from './platformCatalog.ts';
import { bumpPlatformsCatalogVersion, getPlatformsCatalogVersion } from './systemConfig.ts';
import { sanitizePlatformSlug } from '../shared/adaptive.ts';
import { sanitizeParserRules } from './aiService.ts';

export interface PlatformCandidateInput {
  packageName: string;
  appLabel?: string;
  rawText?: string;
  fareBrl?: number;
  totalKm?: number;
  durationMinutes?: number;
  capturedAtMillis?: number;
  driverId?: string | null;
  hwid?: string | null;
  deviceCode?: string | null;
}

function sanitizeSampleText(raw: unknown): string {
  return String(raw ?? '')
    .replace(/\s+/g, ' ')
    .replace(/[\w.+-]+@[\w.-]+\.[A-Za-z]{2,}/g, '[email]')
    .replace(/\b\d{3}\.?\d{3}\.?\d{3}-?\d{2}\b/g, '[doc]')
    .replace(/\+?\d{2}\s?\(?\d{2}\)\s?\d{4,5}[-\s]?\d{4}/g, '[fone]')
    .trim()
    .slice(0, 280);
}

function normalizePackage(pkg: unknown): string {
  return String(pkg ?? '').trim().toLowerCase().slice(0, 200);
}

export function isValidAndroidPackage(pkg: string): boolean {
  return /^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z0-9_]+)+$/.test(pkg) && pkg.length <= 200;
}

function candidateExistsInCatalog(db: RodaDb, packageName: string): boolean {
  const row = db
    .prepare(
      `SELECT 1 AS found FROM platforms_catalog WHERE lower(TRIM(package_name)) = lower(TRIM(?))
       UNION ALL
       SELECT 1 AS found FROM platforms WHERE lower(TRIM(package_name)) = lower(TRIM(?)) LIMIT 1`
    )
    .get(packageName, packageName);
  return Boolean(row);
}

export interface RecordCandidateResult {
  ignored?: boolean;
  registered?: boolean;
  candidateId?: string;
  id?: string;
  occurrences?: number;
  status?: string;
}

/**
 * Ingestão de candidata: upsert por package, sem chamar IA.
 * Também respeita a ignorelist (falso positivo não volta para a fila).
 */
export function recordPlatformCandidate(db: RodaDb, input: PlatformCandidateInput): RecordCandidateResult {
  const packageName = normalizePackage(input.packageName);
  if (!isValidAndroidPackage(packageName)) {
    throw new Error('Package Android inválido.');
  }
  const ignored = db.prepare('SELECT package_name FROM platform_ignorelist WHERE package_name = ?').get(packageName);
  if (ignored) return { ignored: true, registered: false };
  if (candidateExistsInCatalog(db, packageName)) return { registered: true, ignored: false };

  const nowMs = Date.now();
  const capturedIso = Number.isFinite(Number(input.capturedAtMillis)) && Number(input.capturedAtMillis) > 0
    ? new Date(Number(input.capturedAtMillis)).toISOString()
    : new Date(nowMs).toISOString();
  const appLabel = String(input.appLabel || '').trim().slice(0, 120) || packageName;
  const sample = {
    appLabel,
    packageName,
    fareBrl: Number.isFinite(Number(input.fareBrl)) ? Math.max(0, Number(input.fareBrl)) : 0,
    totalKm: Number.isFinite(Number(input.totalKm)) ? Math.max(0, Number(input.totalKm)) : 0,
    durationMin: Math.max(0, Math.trunc(Number(input.durationMinutes) || 0)),
    screenSample: sanitizeSampleText(input.rawText),
  };
  const existing = db.prepare('SELECT * FROM platform_candidates WHERE package_name = ?').get(packageName) as Record<string, unknown> | undefined;
  if (existing) {
    let driverIds: string[] = [];
    try {
      const parsed = JSON.parse(String(existing.driver_ids_json || '[]'));
      if (Array.isArray(parsed)) driverIds = parsed.map(String).filter(Boolean);
    } catch { driverIds = []; }
    if (input.driverId) driverIds = Array.from(new Set([...driverIds, String(input.driverId)]));
    const firstSeen = String(existing.first_seen_at || capturedIso) < capturedIso ? String(existing.first_seen_at || capturedIso) : capturedIso;
    const lastSeen = String(existing.last_seen_at || '') > capturedIso ? String(existing.last_seen_at) : capturedIso;
    const nextStatus = existing.status === 'ignored' ? 'pending' : String(existing.status || 'pending');
    db.prepare(
      `UPDATE platform_candidates
          SET detected_app_name = ?, occurrences = occurrences + 1, drivers_count = ?,
              sample_payload_sanitized = ?, first_seen_at = ?, last_seen_at = ?,
              driver_ids_json = ?, status = ?, updated_at = ?
        WHERE id = ?`
    ).run(
      appLabel || String(existing.detected_app_name || ''),
      driverIds.length,
      JSON.stringify(sample),
      firstSeen,
      lastSeen,
      JSON.stringify(driverIds),
      nextStatus,
      new Date(nowMs).toISOString(),
      String(existing.id)
    );
    return { registered: false, candidateId: String(existing.id), id: String(existing.id), occurrences: Number(existing.occurrences || 0) + 1, status: nextStatus };
  }
  const id = crypto.randomUUID();
  db.prepare(
    `INSERT INTO platform_candidates
      (id, package_name, detected_app_name, occurrences, drivers_count, sample_payload_sanitized,
       status, first_seen_at, last_seen_at, driver_ids_json, created_at, updated_at)
     VALUES (?, ?, ?, 1, ?, ?, 'pending', ?, ?, ?, ?, ?)`
  ).run(
    id,
    packageName,
    appLabel,
    input.driverId ? 1 : 0,
    JSON.stringify(sample),
    capturedIso,
    capturedIso,
    JSON.stringify(input.driverId ? [String(input.driverId)] : []),
    new Date(nowMs).toISOString(),
    new Date(nowMs).toISOString()
  );
  return { registered: false, candidateId: id, id, occurrences: 1, status: 'pending' };
}

function parseJson<T>(raw: unknown, fallback: T): T {
  try {
    const parsed = JSON.parse(String(raw ?? ''));
    return parsed === null || parsed === undefined ? fallback : (parsed as T);
  } catch {
    return fallback;
  }
}

function mapCandidate(row: Record<string, unknown>): Record<string, unknown> {
  let sample: unknown = {};
  try { sample = JSON.parse(String(row.sample_payload_sanitized || '{}')); } catch { sample = {}; }
  let ai: unknown = null;
  try { ai = row.ai_analysis_json ? JSON.parse(String(row.ai_analysis_json)) : null; } catch { ai = null; }
  let suggested: unknown = null;
  try { suggested = row.suggested_config_json ? JSON.parse(String(row.suggested_config_json)) : null; } catch { suggested = null; }
  let driverIds: string[] = [];
  try {
    const parsed = JSON.parse(String(row.driver_ids_json || '[]'));
    if (Array.isArray(parsed)) driverIds = parsed.map(String).filter(Boolean);
  } catch { driverIds = []; }
  return {
    id: row.id,
    package_name: row.package_name,
    packageName: row.package_name,
    detected_app_name: row.detected_app_name,
    detectedAppName: row.detected_app_name,
    occurrences: Number(row.occurrences || 0),
    drivers_count: Number(row.drivers_count || 0),
    driversCount: Number(row.drivers_count || 0),
    sample_payload_sanitized: sample,
    samplePayloadSanitized: sample,
    status: row.status,
    ai_analysis_json: ai,
    aiAnalysis: ai,
    ai_confidence: row.ai_confidence === null || row.ai_confidence === undefined ? null : Number(row.ai_confidence),
    aiConfidence: row.ai_confidence === null || row.ai_confidence === undefined ? null : Number(row.ai_confidence),
    suggested_config_json: suggested,
    suggestedConfig: suggested,
    first_seen_at: row.first_seen_at,
    last_seen_at: row.last_seen_at,
    firstSeenAt: row.first_seen_at,
    lastSeenAt: row.last_seen_at,
    driverIds,
    driver_ids: driverIds,
  };
}

function candidatePrintMeta(db: RodaDb, packageName: string): Record<string, unknown> {
  const row = db
    .prepare(
      `SELECT id, image_b64, width, height, captured_at, created_at, driver_id
         FROM captures
        WHERE package_name = ? AND action = 'CANDIDATA_PLATAFORMA'
        ORDER BY created_at DESC LIMIT 1`
    )
    .get(packageName) as Record<string, unknown> | undefined;
  return {
    hasPrint: Boolean(row?.image_b64),
    printCaptureId: row?.id ?? null,
    printCapturedAt: row?.captured_at ?? null,
    printWidth: Number(row?.width || 0),
    printHeight: Number(row?.height || 0),
    printImageUrl: row ? `/api/admin/v4/platform-candidates/${encodeURIComponent(packageName)}/print` : null,
  };
}

/** Guarda o print do card de uma candidata, vinculado ao package e ao motorista. */
export function saveCandidatePrint(
  db: RodaDb,
  input: {
    packageName: string;
    appLabel?: string;
    driverId?: string | null;
    imageB64: string;
    width?: number;
    height?: number;
    fareBrl?: number;
    totalKm?: number;
    durationMinutes?: number;
    capturedAtMillis?: number;
  }
): { ok: true; captureId: string } | { ok: false; error: string } {
  const packageName = normalizePackage(input.packageName);
  const image = String(input.imageB64 || '').trim();
  if (!isValidAndroidPackage(packageName) || !image) return { ok: false, error: 'PRINT_OR_PACKAGE_INVALID' };
  const id = crypto.randomUUID();
  const nowMs = Date.now();
  const nowIso = new Date(nowMs).toISOString();
  const capturedRaw = Number(input.capturedAtMillis);
  const capturedIso = Number.isFinite(capturedRaw) && capturedRaw > 0 ? new Date(capturedRaw).toISOString() : nowIso;
  db.prepare(
    `INSERT INTO captures
       (id, driver_id, platform_name, fare_brl, total_km, duration_minutes, action, reason,
        width, height, image_b64, captured_at, created_at, package_name)
     VALUES (?, ?, ?, ?, ?, ?, 'CANDIDATA_PLATAFORMA', ?, ?, ?, ?, ?, ?, ?)`
  ).run(
    id,
    input.driverId ?? null,
    String(input.appLabel || packageName).slice(0, 80),
    Number(input.fareBrl || 0) || 0,
    Number(input.totalKm || 0) || 0,
    Math.max(0, Math.trunc(Number(input.durationMinutes || 0) || 0)),
    'Print do motorista para cadastro/análise de plataforma',
    Math.max(0, Math.trunc(Number(input.width || 0) || 0)),
    Math.max(0, Math.trunc(Number(input.height || 0) || 0)),
    image,
    capturedIso,
    nowIso,
    packageName
  );
  db.prepare(
    `DELETE FROM captures WHERE id NOT IN (SELECT id FROM captures ORDER BY created_at DESC LIMIT 300)`
  ).run();
  return { ok: true, captureId: id };
}

export function listPlatformCandidates(
  db: RodaDb,
  options: { status?: string; limit?: number } = {}
): {
  items: Array<Record<string, unknown>>;
  counts: { pending: number; analyzed: number; approved: number; ignored: number; active: number };
  pendingTotal: number;
} {
  const rawStatus = String(options.status || 'active').toLowerCase();
  const statuses = rawStatus === 'all'
    ? ['pending', 'analyzed', 'approved', 'ignored']
    : rawStatus === 'active'
      ? ['pending', 'analyzed']
      : [rawStatus];
  const placeholders = statuses.map(() => '?').join(',');
  const limit = Math.min(200, Math.max(1, Math.trunc(options.limit || 100)));
  const rows = db
    .prepare(`SELECT * FROM platform_candidates WHERE status IN (${placeholders}) ORDER BY last_seen_at DESC, occurrences DESC LIMIT ?`)
    .all(...statuses, limit) as Array<Record<string, unknown>>;
  const countRows = db.prepare('SELECT status, COUNT(*) AS n FROM platform_candidates GROUP BY status').all() as Array<{ status: string; n: number }>;
  const counts = { pending: 0, analyzed: 0, approved: 0, ignored: 0, active: 0 };
  for (const row of countRows) {
    if (row.status === 'pending' || row.status === 'analyzed' || row.status === 'approved' || row.status === 'ignored') {
      counts[row.status] = Number(row.n || 0);
    }
  }
  counts.active = counts.pending + counts.analyzed;
  return {
    items: rows.map((row) => ({ ...mapCandidate(row), ...candidatePrintMeta(db, String(row.package_name)) })),
    counts,
    pendingTotal: counts.active
  };
}

export function getPlatformCandidate(db: RodaDb, idOrPackage: string): Record<string, unknown> | null {
  const row = db
    .prepare('SELECT * FROM platform_candidates WHERE id = ? OR lower(package_name) = lower(?)')
    .get(idOrPackage, idOrPackage) as Record<string, unknown> | undefined;
  return row ? { ...mapCandidate(row), ...candidatePrintMeta(db, String(row.package_name)) } : null;
}

export function ignorePlatformCandidate(
  db: RodaDb,
  candidateId: string,
  actor: { actorId?: string | null; actorName?: string | null; actorRole?: string | null; reason?: string | null }
): { ok: boolean; error?: string; packageName?: string } {
  const row = db.prepare('SELECT * FROM platform_candidates WHERE id = ? OR lower(package_name)=lower(?)').get(candidateId, candidateId) as Record<string, unknown> | undefined;
  if (!row) return { ok: false, error: 'Candidata não encontrada.' };
  const nowIso = new Date().toISOString();
  const reason = String(actor.reason || 'Falso positivo / não é plataforma de corridas').slice(0, 240);
  db.prepare(
    `INSERT INTO platform_ignorelist (package_name, reason, ignored_by, created_at)
     VALUES (?, ?, ?, ?)
     ON CONFLICT(package_name) DO UPDATE SET reason=excluded.reason, ignored_by=excluded.ignored_by, created_at=excluded.created_at`
  ).run(String(row.package_name), reason, actor.actorName || actor.actorId || 'admin', nowIso);
  db.prepare("UPDATE platform_candidates SET status='ignored', updated_at=? WHERE id=?").run(nowIso, String(row.id));
  logAuditEvent(db, {
    actorId: actor.actorId ?? null, actorName: actor.actorName ?? 'Administrador', actorRole: actor.actorRole ?? 'admin',
    action: 'platform_candidate.ignore', flag: 'PLATFORM', meta: { candidateId: row.id, packageName: row.package_name, reason },
  });
  return { ok: true, packageName: String(row.package_name) };
}

export function listIgnoredPlatforms(db: RodaDb): Array<Record<string, unknown>> {
  const rows = db
    .prepare(
      `SELECT i.package_name, i.reason, i.ignored_by, i.created_at,
              c.id AS candidate_id, c.detected_app_name, c.occurrences, c.sample_payload_sanitized
         FROM platform_ignorelist i
         LEFT JOIN platform_candidates c ON c.package_name = i.package_name
        ORDER BY i.created_at DESC LIMIT 200`
    )
    .all() as Array<Record<string, unknown>>;
  return rows.map((r) => ({
    ...r,
    detectedAppName: r.detected_app_name,
    ignoredBy: r.ignored_by,
    createdAt: r.created_at,
  }));
}

export function restoreIgnoredPlatform(
  db: RodaDb,
  packageName: string,
  actor: { actorId?: string | null; actorName?: string | null; actorRole?: string | null }
): { ok: boolean; error?: string } {
  const pkg = normalizePackage(packageName);
  const removed = db.prepare('DELETE FROM platform_ignorelist WHERE package_name = ?').run(pkg);
  if (Number(removed.changes) === 0) return { ok: false, error: 'Não está na lista de ignoradas.' };
  db.prepare("UPDATE platform_candidates SET status='pending', updated_at=? WHERE package_name=? AND status='ignored'").run(new Date().toISOString(), pkg);
  logAuditEvent(db, {
    actorId: actor.actorId ?? null, actorName: actor.actorName ?? 'Administrador', actorRole: actor.actorRole ?? 'admin',
    action: 'platform_candidate.restore', flag: 'PLATFORM', meta: { packageName: pkg },
  });
  return { ok: true };
}

function uniqueSlug(db: RodaDb, base: string): string {
  const clean = sanitizePlatformSlug(base) || 'plataforma';
  let candidate = clean.slice(0, 44);
  let i = 2;
  while (db.prepare('SELECT 1 FROM platforms_catalog WHERE slug = ?').get(candidate)) {
    const suffix = `-${i++}`;
    candidate = `${clean.slice(0, Math.max(2, 48 - suffix.length))}${suffix}`.slice(0, 48);
  }
  return candidate;
}

export interface ApproveCandidateOptions {
  actorId?: string | null;
  actorName?: string | null;
  actorRole?: string | null;
  auto?: boolean;
}

/**
 * Integra a candidata no catálogo dinâmico. Exige análise/sugestão válida
 * (sem código executável) e propaga para todos os motoristas via
 * driver_platforms + incremento de platforms_catalog_version.
 */
export function approvePlatformCandidate(
  db: RodaDb,
  candidateId: string,
  options: ApproveCandidateOptions = {}
): { ok: true; platformSlug: string; catalogVersion: number; platform: Record<string, unknown> } | { ok: false; error: string; message?: string } {
  const row = db.prepare('SELECT * FROM platform_candidates WHERE id = ? OR lower(package_name)=lower(?)').get(candidateId, candidateId) as Record<string, unknown> | undefined;
  if (!row) return { ok: false, error: 'CANDIDATE_NOT_FOUND', message: 'Candidata não encontrada.' };
  if (row.status === 'ignored') return { ok: false, error: 'CANDIDATE_IGNORED', message: 'Restaure a candidata ignorada antes de integrar.' };
  if (row.status === 'approved') return { ok: false, error: 'CANDIDATE_ALREADY_APPROVED', message: 'Esta candidata já foi integrada.' };
  const suggested = parseJson<Record<string, unknown> | null>(row.suggested_config_json, null);
  const analysis = parseJson<Record<string, unknown> | null>(row.ai_analysis_json, null);
  const merged = { ...(analysis || {}), ...(suggested || {}) } as Record<string, unknown>;
  const displayName = String(merged.display_name ?? merged.suggested_display_name ?? '').trim().slice(0, 80);
  const colorRaw = String(merged.color ?? merged.suggested_color ?? '').trim();
  const rulesRaw = merged.parser_rules_json;
  const parserRules = sanitizeParserRules(rulesRaw);
  if (displayName.length < 2 || !/^#[0-9a-fA-F]{6}$/.test(colorRaw) || !parserRules) {
    return { ok: false, error: 'AI_SCHEMA_INVALID', message: 'A candidata ainda não tem uma análise válida. Analise com DeepSeek antes de integrar.' };
  }
  if (merged.is_rideshare_platform === false) {
    return { ok: false, error: 'NOT_RIDESHARE', message: 'A análise concluiu que não é plataforma de corridas. Use Apagar/Ignorar ou reanalise.' };
  }
  const packageName = String(row.package_name || '').trim();
  const existing = db.prepare('SELECT slug FROM platforms_catalog WHERE lower(package_name)=lower(?) LIMIT 1').get(packageName) as { slug: string } | undefined;
  if (existing) {
    db.prepare("UPDATE platform_candidates SET status='approved', updated_at=? WHERE id=?").run(new Date().toISOString(), String(row.id));
    return { ok: true, platformSlug: existing.slug, catalogVersion: getPlatformsCatalogVersion(db), platform: platformRowToApi(db.prepare('SELECT * FROM platforms_catalog WHERE slug=?').get(existing.slug) as any) };
  }
  const rawSlug = packageName.split('.').pop() || displayName;
  const slug = uniqueSlug(db, rawSlug);
  const shortCode = (displayName.replace(/[^A-Za-z0-9]/g, '').slice(0, 3) || slug.slice(0, 3)).toUpperCase();
  const stamp = Date.now();
  const nowIso = new Date(stamp).toISOString();
  const sortRow = db.prepare('SELECT COALESCE(MAX(sort_order), 100) AS m FROM platforms_catalog').get() as { m: number };
  const catalogRow = newCatalogRow({
    slug, displayName, shortCode, packageName,
    brandColorHex: colorRaw.toUpperCase(),
    defaultFeePct: 0,
    notificationParserProfile: parserRules,
    supportsRobot: false,
    isActive: true,
    sortOrder: Math.max(100, Number(sortRow.m || 100)) + 10,
    keywords: rawSlug,
    updatedBy: options.actorId ?? null,
    nowMs: stamp,
  });
  catalogRow.is_dynamic = 1;
  catalogRow.active = 1;
  catalogRow.version = 1;
  catalogRow.updated_at = nowIso;
  db.prepare('BEGIN').run();
  try {
    db.prepare(
      `INSERT INTO platforms_catalog
        (slug, display_name, short_code, package_name, brand_color_hex, icon_url, preset_icon,
         default_fee_pct, notification_parser_profile, supports_robot, is_active, sort_order,
         keywords, min_fare_brl, max_fare_brl, logo_b64, created_at_ms, updated_at_ms, updated_by,
         short_name, accent_color, parser_rules_json, active, is_dynamic, version, updated_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
    ).run(
      catalogRow.slug, catalogRow.display_name, catalogRow.short_code, catalogRow.package_name,
      catalogRow.brand_color_hex, catalogRow.icon_url, catalogRow.preset_icon, catalogRow.default_fee_pct,
      catalogRow.notification_parser_profile, catalogRow.supports_robot, catalogRow.is_active, catalogRow.sort_order,
      catalogRow.keywords, catalogRow.min_fare_brl, catalogRow.max_fare_brl, catalogRow.logo_b64,
      catalogRow.created_at_ms, catalogRow.updated_at_ms, catalogRow.updated_by,
      catalogRow.short_name ?? null, catalogRow.accent_color ?? null, catalogRow.parser_rules_json ?? null,
      catalogRow.active ?? null, catalogRow.is_dynamic ?? 0, catalogRow.version ?? 1, catalogRow.updated_at ?? null
    );
    syncCatalogToLegacy(db, catalogRow, options.actorId ?? null);
    db.prepare(
      `INSERT INTO driver_platforms (driver_id, platform_id, enabled, updated_at)
       SELECT id, ?, 1, ? FROM drivers WHERE role != 'MASTER'
       ON CONFLICT(driver_id, platform_id) DO UPDATE SET enabled = 1, updated_at = excluded.updated_at`
    ).run(slug, nowIso);
    const newVersion = bumpPlatformsCatalogVersion(db);
    db.prepare(
      `UPDATE platform_candidates
          SET status='approved', ai_confidence=COALESCE(ai_confidence, ?),
              suggested_config_json=?, updated_at=?
        WHERE id=?`
    ).run(
      Number(merged.confidence || 0),
      JSON.stringify({ ...merged, slug, display_name: displayName, color: colorRaw.toUpperCase(), parser_rules_json: parserRules }),
      nowIso,
      String(row.id)
    );
    db.prepare('COMMIT').run();
    logAuditEvent(db, {
      actorId: options.actorId ?? null,
      actorName: options.actorName ?? 'Administrador',
      actorRole: options.actorRole ?? 'admin',
      action: options.auto ? 'platform_candidate.auto_approve' : 'platform_candidate.approve',
      flag: 'PLATFORM',
      meta: { candidateId: row.id, packageName, platformSlug: slug, catalogVersion: newVersion },
    });
    const savedRow = db.prepare('SELECT * FROM platforms_catalog WHERE slug=?').get(slug) as any;
    return { ok: true, platformSlug: slug, catalogVersion: newVersion, platform: platformRowToApi(savedRow) };
  } catch (err) {
    try { db.prepare('ROLLBACK').run(); } catch { /* ignore */ }
    throw err;
  }
}
