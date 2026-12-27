import crypto from 'node:crypto';
import type { RodaDb } from './db.ts';
import { getRideAnomalyConfig, effectiveAnomalyConfig, type RideAnomalyConfig } from './systemConfig.ts';

export type AnomalyType = 'loop_burst' | 'rapid_duplicate' | 'impossible_frequency' | 'outlier_value';
export type AnomalySource = 'rides' | 'telemetry';

export interface AnomalyRow {
  id: string;
  driverId: string | null;
  platform: string;
  fare: number;
  distanceKm: number;
  durationMin: number;
  origin: string;
  destination: string;
  atMs: number;
  fingerprint: string | null;
  isDuplicate: number;
  anomalyType: string | null;
  anomalyGroupId: string | null;
}

export interface FingerprintInput {
  platform?: string | null;
  fare: number;
  distanceKm: number;
  durationMin: number;
  origin?: string | null;
  destination?: string | null;
}

export function normalizePlatformKey(platform: string | null | undefined): string {
  return String(platform || '')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .replace(/[^a-z0-9]/g, '');
}

/** Remove ruído volátil (números, temporizadores, pontuação) de textos de rota. */
export function normalizeRidePlace(value: string | null | undefined): string {
  return String(value || '')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .replace(/\d+/g, ' ')
    .replace(/[^a-z]+/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
    .slice(0, 80);
}

/**
 * Fingerprint estável de uma oferta/corrida. Ignora localId, horários e
 * contadores voláteis; considera plataforma + valor + distância + duração +
 * origem/destino normalizados (sem números de casa/temporizadores).
 */
export function buildRideFingerprint(input: FingerprintInput): string {
  const payload = [
    normalizePlatformKey(input.platform),
    (Number.isFinite(Number(input.fare)) ? Number(input.fare) : 0).toFixed(2),
    (Number.isFinite(Number(input.distanceKm)) ? Number(input.distanceKm) : 0).toFixed(1),
    String(Math.max(0, Math.round(Number(input.durationMin) || 0))),
    normalizeRidePlace(input.origin),
    normalizeRidePlace(input.destination),
  ].join('|');
  return crypto.createHash('sha256').update(payload).digest('hex');
}

function sanitizeSampleText(value: unknown, max = 100): string {
  return String(value ?? '')
    .replace(/\s+/g, ' ')
    .replace(/[\w.+-]+@[\w.-]+\.[A-Za-z]{2,}/g, '[email]')
    .replace(/\b\d{3}\.?\d{3}\.?\d{3}-?\d{2}\b/g, '[doc]')
    .replace(/\+?\d{2}\s?\(?\d{2}\)\s?\d{4,5}[-\s]?\d{4}/g, '[fone]')
    .trim()
    .slice(0, max);
}

function readRideRow(db: RodaDb, id: string): AnomalyRow | null {
  const row = db
    .prepare(
      `SELECT id, driver_id, platform, gross_amount, distance_km, duration_min, origin_text, destination_text,
              captured_at, fingerprint, is_duplicate, anomaly_type, anomaly_group_id
         FROM rides WHERE id = ?`
    )
    .get(id) as Record<string, unknown> | undefined;
  if (!row) return null;
  const at = Date.parse(String(row.captured_at || ''));
  if (!Number.isFinite(at)) return null;
  return {
    id: String(row.id),
    driverId: row.driver_id ? String(row.driver_id) : null,
    platform: String(row.platform || ''),
    fare: Number(row.gross_amount) || 0,
    distanceKm: Math.max(0, Number(row.distance_km) || 0),
    durationMin: Math.max(0, Number(row.duration_min) || 0),
    origin: String(row.origin_text || ''),
    destination: String(row.destination_text || ''),
    atMs: at,
    fingerprint: row.fingerprint ? String(row.fingerprint) : null,
    isDuplicate: Number(row.is_duplicate) === 1 ? 1 : 0,
    anomalyType: row.anomaly_type ? String(row.anomaly_type) : null,
    anomalyGroupId: row.anomaly_group_id ? String(row.anomaly_group_id) : null,
  };
}

function readTelemetryRow(db: RodaDb, id: string): AnomalyRow | null {
  const row = db
    .prepare(
      `SELECT id, driver_id, platform_slug, offered_fare_brl, offered_total_km, COALESCE(duration_min, eta_min, 0) AS duration_min,
              origin_text, destination_text, captured_at_ms, fingerprint, is_duplicate, anomaly_type, anomaly_group_id
         FROM offer_telemetry_events WHERE id = ?`
    )
    .get(id) as Record<string, unknown> | undefined;
  if (!row) return null;
  return {
    id: String(row.id),
    driverId: row.driver_id ? String(row.driver_id) : null,
    platform: String(row.platform_slug || ''),
    fare: Number(row.offered_fare_brl) || 0,
    distanceKm: Math.max(0, Number(row.offered_total_km) || 0),
    durationMin: Math.max(0, Number(row.duration_min) || 0),
    origin: String(row.origin_text || ''),
    destination: String(row.destination_text || ''),
    atMs: Number(row.captured_at_ms) || 0,
    fingerprint: row.fingerprint ? String(row.fingerprint) : null,
    isDuplicate: Number(row.is_duplicate) === 1 ? 1 : 0,
    anomalyType: row.anomaly_type ? String(row.anomaly_type) : null,
    anomalyGroupId: row.anomaly_group_id ? String(row.anomaly_group_id) : null,
  };
}

function loadRecentRows(db: RodaDb, source: AnomalySource, current: AnomalyRow, windowMs: number): AnomalyRow[] {
  const from = current.atMs - windowMs;
  const map = (row: Record<string, unknown>, atMs: number): AnomalyRow => ({
    id: String(row.id),
    driverId: row.driver_id ? String(row.driver_id) : null,
    platform: String(source === 'rides' ? row.platform || '' : row.platform_slug || ''),
    fare: Number(source === 'rides' ? row.gross_amount : row.offered_fare_brl) || 0,
    distanceKm: Math.max(0, Number(source === 'rides' ? row.distance_km : row.offered_total_km) || 0),
    durationMin: Math.max(0, Number(row.duration_min) || 0),
    origin: String(row.origin_text || ''),
    destination: String(row.destination_text || ''),
    atMs,
    fingerprint: row.fingerprint ? String(row.fingerprint) : null,
    isDuplicate: Number(row.is_duplicate) === 1 ? 1 : 0,
    anomalyType: row.anomaly_type ? String(row.anomaly_type) : null,
    anomalyGroupId: row.anomaly_group_id ? String(row.anomaly_group_id) : null,
  });
  if (source === 'rides') {
    const rows = db
      .prepare(
        `SELECT id, driver_id, platform, gross_amount, distance_km, duration_min, origin_text, destination_text,
                captured_at, fingerprint, is_duplicate, anomaly_type, anomaly_group_id
           FROM rides
          WHERE COALESCE(driver_id,'') = COALESCE(?, '')
            AND captured_at >= ? AND captured_at <= ?
          ORDER BY captured_at ASC`
      )
      .all(current.driverId, new Date(from).toISOString(), new Date(current.atMs).toISOString()) as Array<Record<string, unknown>>;
    return rows.map((row) => map(row, Date.parse(String(row.captured_at || '')) || 0)).filter((r) => Number.isFinite(r.atMs) && r.atMs > 0);
  }
  const rows = db
    .prepare(
      `SELECT id, driver_id, platform_slug, offered_fare_brl, offered_total_km, COALESCE(duration_min, eta_min, 0) AS duration_min,
              origin_text, destination_text, captured_at_ms, fingerprint, is_duplicate, anomaly_type, anomaly_group_id
         FROM offer_telemetry_events
        WHERE COALESCE(driver_id,'') = COALESCE(?, '')
          AND captured_at_ms >= ? AND captured_at_ms <= ?
        ORDER BY captured_at_ms ASC`
    )
    .all(current.driverId, from, current.atMs) as Array<Record<string, unknown>>;
  return rows.map((row) => map(row, Number(row.captured_at_ms) || 0));
}

function loadGroupRows(db: RodaDb, source: AnomalySource, groupId: string): AnomalyRow[] {
  if (source === 'rides') {
    const rows = db
      .prepare(
        `SELECT id, driver_id, platform, gross_amount, distance_km, duration_min, origin_text, destination_text,
                captured_at, fingerprint, is_duplicate, anomaly_type, anomaly_group_id
           FROM rides WHERE anomaly_group_id = ? ORDER BY captured_at ASC`
      )
      .all(groupId) as Array<Record<string, unknown>>;
    return rows.map((row) => readRideRow(db, String(row.id))).filter(Boolean) as AnomalyRow[];
  }
  const rows = db
    .prepare(
      `SELECT id, driver_id, platform_slug, offered_fare_brl, offered_total_km, COALESCE(duration_min, eta_min, 0) AS duration_min,
              origin_text, destination_text, captured_at_ms, fingerprint, is_duplicate, anomaly_type, anomaly_group_id
         FROM offer_telemetry_events WHERE anomaly_group_id = ? ORDER BY captured_at_ms ASC`
    )
    .all(groupId) as Array<Record<string, unknown>>;
  return rows.map((row) => readTelemetryRow(db, String(row.id))).filter(Boolean) as AnomalyRow[];
}

function updateRowFingerprint(db: RodaDb, source: AnomalySource, id: string, fingerprint: string): void {
  if (source === 'rides') db.prepare('UPDATE rides SET fingerprint = ? WHERE id = ?').run(fingerprint, id);
  else db.prepare('UPDATE offer_telemetry_events SET fingerprint = ? WHERE id = ?').run(fingerprint, id);
}

function markRow(db: RodaDb, source: AnomalySource, id: string, params: { isDuplicate: number; anomalyType: string | null; anomalyGroupId: string | null }): void {
  if (source === 'rides') {
    db.prepare('UPDATE rides SET is_duplicate = ?, anomaly_type = ?, anomaly_group_id = ? WHERE id = ?')
      .run(params.isDuplicate, params.anomalyType, params.anomalyGroupId, id);
  } else {
    db.prepare('UPDATE offer_telemetry_events SET is_duplicate = ?, anomaly_type = ?, anomaly_group_id = ? WHERE id = ?')
      .run(params.isDuplicate, params.anomalyType, params.anomalyGroupId, id);
  }
}

function appVersionFor(db: RodaDb, driverId: string | null, hwid?: string | null): string | null {
  if (hwid) {
    const byHwid = db.prepare('SELECT app_version FROM devices WHERE hwid_hash = ? LIMIT 1').get(hwid) as { app_version?: string | null } | undefined;
    if (byHwid?.app_version) return byHwid.app_version;
  }
  if (!driverId) return null;
  const row = db.prepare('SELECT app_version FROM devices WHERE driver_id = ? ORDER BY COALESCE(last_seen_at, \'\') DESC LIMIT 1').get(driverId) as { app_version?: string | null } | undefined;
  return row?.app_version || null;
}

function sampleFromRow(row: AnomalyRow): Record<string, unknown> {
  return {
    id: row.id,
    platform: row.platform,
    fareBrl: Math.round((Number(row.fare) || 0) * 100) / 100,
    distanceKm: Math.round((Number(row.distanceKm) || 0) * 100) / 100,
    durationMin: Math.round(Number(row.durationMin) || 0),
    fingerprint: row.fingerprint ? row.fingerprint.slice(0, 16) : null,
    origin: sanitizeSampleText(row.origin, 60),
    destination: sanitizeSampleText(row.destination, 60),
    capturedAtMs: row.atMs,
  };
}

function refreshGroup(
  db: RodaDb,
  source: AnomalySource,
  groupId: string,
  platform: string,
  driverId: string | null,
  appVersion: string | null,
  anomalyType: AnomalyType,
  rows: AnomalyRow[],
  nowMs: number
): void {
  const all = loadGroupRows(db, source, groupId);
  const use = all.length > 0 ? all : rows;
  const first = use.reduce((m, r) => Math.min(m, r.atMs), use[0]?.atMs ?? nowMs);
  const last = use.reduce((m, r) => Math.max(m, r.atMs), use[0]?.atMs ?? nowMs);
  const samples = use.slice(0, 8).map(sampleFromRow);
  db.prepare(
    `UPDATE ride_anomaly_groups
        SET platform = ?, driver_id = ?, app_version = COALESCE(?, app_version), anomaly_type = ?,
            occurrences = ?, window_ms = ?, first_seen_ms = ?, last_seen_ms = ?, samples_json = ?, updated_at = ?
      WHERE id = ?`
  ).run(
    platform,
    driverId,
    appVersion,
    anomalyType,
    use.length,
    Math.max(0, last - first),
    first,
    last,
    JSON.stringify(samples),
    new Date(nowMs).toISOString(),
    groupId
  );
}

function findOrCreateGroup(
  db: RodaDb,
  source: AnomalySource,
  platform: string,
  driverId: string | null,
  anomalyType: AnomalyType,
  atMs: number,
  cfg: RideAnomalyConfig,
  nowMs: number
): string {
  const existing = db
    .prepare(
      `SELECT id FROM ride_anomaly_groups
        WHERE source = ? AND status = 'quarantined'
          AND (anomaly_type = ? OR (anomaly_type = 'rapid_duplicate' AND ? = 'loop_burst')
               OR (anomaly_type = 'loop_burst' AND ? = 'rapid_duplicate'))
          AND COALESCE(driver_id,'') = COALESCE(?, '')
          AND lower(platform) = lower(?)
          AND last_seen_ms >= ?
        ORDER BY last_seen_ms DESC LIMIT 1`
    )
    .get(source, anomalyType, anomalyType, anomalyType, driverId, platform, atMs - cfg.groupWindowSec * 1000) as { id: string } | undefined;
  if (existing) return existing.id;
  const id = crypto.randomUUID();
  const nowIso = new Date(nowMs).toISOString();
  db.prepare(
    `INSERT INTO ride_anomaly_groups
      (id, source, platform, driver_id, app_version, anomaly_type, status, occurrences, window_ms,
       first_seen_ms, last_seen_ms, samples_json, created_at, updated_at)
     VALUES (?, ?, ?, ?, NULL, ?, 'quarantined', 0, 0, ?, ?, '[]', ?, ?)`
  ).run(id, source, platform, driverId, anomalyType, atMs, atMs, nowIso, nowIso);
  return id;
}

export interface AnomalyDetectionOutcome {
  flagged: boolean;
  anomalyType: AnomalyType | null;
  groupId: string | null;
  fingerprint: string;
}

function detectRow(
  db: RodaDb,
  source: AnomalySource,
  current: AnomalyRow,
  options: { appVersion?: string | null; hwid?: string | null } = {}
): AnomalyDetectionOutcome {
  const baseCfg = getRideAnomalyConfig(db);
  const cfg = effectiveAnomalyConfig(baseCfg, current.platform);
  const nowMs = Date.now();
  const fingerprint = buildRideFingerprint(current);
  current.fingerprint = fingerprint;
  updateRowFingerprint(db, source, current.id, fingerprint);
  if (current.isDuplicate === 1 && current.anomalyType) {
    return { flagged: true, anomalyType: current.anomalyType as AnomalyType, groupId: current.anomalyGroupId, fingerprint };
  }

  const outlier = (current.fare > cfg.outlierFareBrl) ||
    (current.fare > 0 && current.distanceKm > 0 && current.fare / current.distanceKm > cfg.outlierPerKmBrl) ||
    current.fare < 0 || current.distanceKm < 0;
  if (outlier) {
    const groupId = findOrCreateGroup(db, source, current.platform, current.driverId, 'outlier_value', current.atMs, cfg, nowMs);
    markRow(db, source, current.id, { isDuplicate: 1, anomalyType: 'outlier_value', anomalyGroupId: groupId });
    const updated = { ...current, isDuplicate: 1, anomalyType: 'outlier_value', anomalyGroupId: groupId };
    refreshGroup(db, source, groupId, current.platform, current.driverId, options.appVersion ?? appVersionFor(db, current.driverId, options.hwid), 'outlier_value', [updated], nowMs);
    return { flagged: true, anomalyType: 'outlier_value', groupId, fingerprint };
  }

  const platformKey = normalizePlatformKey(current.platform);
  const maxWindowMs = Math.max(cfg.dedupeWindowSec, cfg.burstWindowSec, cfg.impossibleWindowSec) * 1000;
  const recent = loadRecentRows(db, source, current, maxWindowMs)
    .filter((r) => normalizePlatformKey(r.platform) === platformKey)
    .map((r) => ({
      ...r,
      fingerprint: r.fingerprint || buildRideFingerprint(r),
    }));
  // Garante que a linha atual esteja na lista (pode ter sido inserida em lote com o mesmo timestamp).
  if (!recent.some((r) => r.id === current.id)) recent.push({ ...current, fingerprint });
  const burstRows = recent.filter((r) => r.atMs >= current.atMs - cfg.burstWindowSec * 1000 && r.atMs <= current.atMs);
  const sameFp = recent.filter((r) => r.fingerprint === fingerprint && r.atMs >= current.atMs - cfg.dedupeWindowSec * 1000 && r.atMs <= current.atMs);
  const distinctFp = new Set(burstRows.map((r) => r.fingerprint)).size;

  let anomalyType: AnomalyType | null = null;
  let groupRows: AnomalyRow[] = [];
  if (burstRows.length >= cfg.burstThreshold) {
    // Rajada: mesma plataforma/motorista acima do limite em poucos segundos.
    if (sameFp.length >= 2) anomalyType = 'loop_burst';
    else if (burstRows.length >= cfg.impossibleThreshold && distinctFp >= 3) anomalyType = 'impossible_frequency';
    else anomalyType = 'loop_burst';
    groupRows = burstRows.slice().sort((a, b) => a.atMs - b.atMs || a.id.localeCompare(b.id));
  } else if (sameFp.length >= 2) {
    anomalyType = 'rapid_duplicate';
    groupRows = sameFp.slice().sort((a, b) => a.atMs - b.atMs || a.id.localeCompare(b.id));
  }

  if (!anomalyType || groupRows.length < 2) {
    return { flagged: false, anomalyType: null, groupId: null, fingerprint };
  }
  const ordered = groupRows;
  const original = ordered[0];
  const duplicates = ordered.slice(1);
  if (!duplicates.some((r) => r.id === current.id)) {
    // A linha atual foi inserida antes de outra com mesmo timestamp; garante o mais novo.
    duplicates.push(current);
  }
  const groupId = findOrCreateGroup(db, source, current.platform, current.driverId, anomalyType, current.atMs, cfg, nowMs);
  // O primeiro registro do grupo permanece válido (representante) e recebe apenas o groupId.
  if (original.isDuplicate !== 1) {
    markRow(db, source, original.id, { isDuplicate: 0, anomalyType: null, anomalyGroupId: groupId });
  }
  for (const row of duplicates) {
    // Registros já revisados/liberados? Só a linha atual e as ainda não duplicadas são marcadas.
    if (row.id === current.id || row.isDuplicate === 0 || row.anomalyType === 'rapid_duplicate' || row.anomalyGroupId === groupId) {
      markRow(db, source, row.id, { isDuplicate: 1, anomalyType, anomalyGroupId: groupId });
    }
  }
  const allMarked = loadGroupRows(db, source, groupId);
  const appVersion = options.appVersion ?? appVersionFor(db, current.driverId, options.hwid);
  refreshGroup(db, source, groupId, current.platform, current.driverId, appVersion, anomalyType, allMarked, nowMs);
  return { flagged: true, anomalyType, groupId, fingerprint };
}

/** Chamar após o upsert de uma corrida no /api/v1/rides/sync. */
export function detectRideAnomaly(db: RodaDb, rideId: string, options: { appVersion?: string | null; hwid?: string | null } = {}): AnomalyDetectionOutcome | null {
  const row = readRideRow(db, rideId);
  if (!row) return null;
  return detectRow(db, 'rides', row, options);
}

/** Chamar após inserir eventos de telemetria; devolve quantos eventos foram marcados. */
export function detectTelemetryAnomalies(
  db: RodaDb,
  ids: string[],
  options: { appVersion?: string | null; hwid?: string | null } = {}
): { flagged: number; outcomes: AnomalyDetectionOutcome[] } {
  let flagged = 0;
  const outcomes: AnomalyDetectionOutcome[] = [];
  for (const id of ids) {
    const row = readTelemetryRow(db, id);
    if (!row) continue;
    const outcome = detectRow(db, 'telemetry', row, options);
    outcomes.push(outcome);
    if (outcome.flagged) flagged++;
  }
  return { flagged, outcomes };
}
