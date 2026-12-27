import crypto from 'node:crypto';
import type { RodaDb } from './db.ts';
import { listCatalog, platformRowToApi } from './platformCatalog.ts';
import { resolveRobotPolicy } from './robotPolicy.ts';
import { detectTelemetryAnomalies } from './rideAnomalyDetector.ts';
import {
  ADAPTIVE_SCHEMA_VERSION,
  dayTypeFor,
  distortionPct,
  hourBlockForTimestamp,
  profileForTotalKm,
  sanitizeCityKey,
  sanitizePlatformSlug,
  TIME_BLOCKS,
  dateKeyFor,
  hourInTimeZone,
} from '../shared/adaptive.ts';

export type TelemetryOutcome =
  | 'detected'
  | 'accepted'
  | 'rejected_user'
  | 'rejected_robot'
  | 'expired'
  | 'failed'
  | 'cancelled';

export const TELEMETRY_OUTCOMES: TelemetryOutcome[] = [
  'detected',
  'accepted',
  'rejected_user',
  'rejected_robot',
  'expired',
  'failed',
  'cancelled',
];

const OUTCOME_LABEL: Record<string, string> = {
  detected: 'Detectada',
  accepted: 'Aceita',
  rejected_user: 'Recusada pelo usuário',
  rejected_robot: 'Recusada pelo robô',
  expired: 'Expirada',
  failed: 'Falha na execução',
  cancelled: 'Cancelada',
};

interface TelemetryRow {
  id: string;
  client_event_id: string | null;
  source: string;
  source_id: string | null;
  driver_id: string | null;
  driver_name: string | null;
  device_hwid: string | null;
  platform_slug: string;
  platform_name: string | null;
  package_name: string | null;
  city_key: string;
  offer_id: string | null;
  captured_at_ms: number;
  decision_at_ms: number | null;
  executed_at_ms: number | null;
  offered_fare_brl: number;
  offered_pickup_km: number;
  offered_trip_km: number;
  offered_total_km: number;
  gps_actual_km: number | null;
  gps_distortion_pct: number | null;
  eta_min: number | null;
  duration_min: number | null;
  origin_text: string | null;
  destination_text: string | null;
  origin_neighborhood: string | null;
  destination_neighborhood: string | null;
  time_block: string;
  day_type: string;
  profile: string;
  outcome: string;
  accepted: number;
  auto_accepted: number;
  robot_id: string | null;
  robot_decision: string | null;
  robot_reason: string | null;
  robot_delay_planned_ms: number | null;
  robot_delay_applied_ms: number | null;
  context_multiplier: number;
  context_label: string | null;
  absolute_score: number | null;
  contextual_score: number | null;
  platform_fee_pct: number | null;
  created_at_ms: number;
  updated_at_ms: number;
  fingerprint?: string | null;
  is_duplicate?: number;
  anomaly_type?: string | null;
  anomaly_group_id?: string | null;
}

type PlatformLookupEntry = {
  slug: string;
  name: string;
  packageName: string;
  color: string;
  shortCode: string;
};

function platformLookup(db: RodaDb): PlatformLookupEntry[] {
  const rows = listCatalog(db);
  return rows.map((r) => ({
    slug: r.slug,
    name: r.display_name,
    packageName: r.package_name,
    color: r.brand_color_hex,
    shortCode: r.short_code,
  }));
}

const LEGACY_ALIASES: Record<string, string> = {
  UBER: 'uber',
  NINE_NINE: '99',
  '99': '99',
  INDRIVE: 'indrive',
  LAMOVE: 'lamove',
  RAPIDOC: 'rapidocar',
  RAPIDOCAR: 'rapidocar',
  URBAN66: 'urban66',
  URBANO: 'urbano-norte',
  'URBANO NORTE': 'urbano-norte',
  URBANONORTE: 'urbano-norte',
  PARTICULAR: 'particular',
  OUTRA: 'outra',
};

export function resolvePlatformSlug(
  db: RodaDb,
  input: { id?: unknown; slug?: unknown; name?: unknown; packageName?: unknown }
): PlatformLookupEntry | null {
  const rawId = String(input.slug ?? input.id ?? '').trim();
  const rawName = String(input.name ?? '').trim();
  const rawPkg = String(input.packageName ?? '').trim();
  const lookup = platformLookup(db);
  const idSlug = sanitizePlatformSlug(rawId);
  const alias = LEGACY_ALIASES[rawId.toUpperCase()] ?? LEGACY_ALIASES[rawId.toUpperCase().replace(/\s+/g, '_')];
  if (alias) {
    const hit = lookup.find((p) => p.slug === alias);
    if (hit) return hit;
    return { slug: alias, name: rawName || alias, packageName: rawPkg, color: '#94A3B8', shortCode: alias.slice(0, 3).toUpperCase() };
  }
  if (idSlug) {
    const hit = lookup.find((p) => p.slug === idSlug);
    if (hit) return hit;
    if (lookup.length === 0) return { slug: idSlug, name: rawName || rawId || idSlug, packageName: rawPkg, color: '#94A3B8', shortCode: idSlug.slice(0, 3).toUpperCase() };
  }
  const normalizedName = rawName
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase();
  if (normalizedName) {
    const hit = lookup.find((p) => {
      const n = p.name.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
      return n === normalizedName || n.includes(normalizedName) || normalizedName.includes(n);
    });
    if (hit) return hit;
  }
  const lowerPkg = rawPkg.toLowerCase();
  if (lowerPkg) {
    const hit = lookup.find(
      (p) => p.packageName && (lowerPkg === p.packageName.toLowerCase() || lowerPkg.startsWith(`${p.packageName.toLowerCase()}.`))
    );
    if (hit) return hit;
  }
  if (rawName) {
    // Plataforma nova ainda não cadastrada: mantém slug estável para o evento
    // não se perder. O ADM poderá cadastrá-la depois.
    const slug = sanitizePlatformSlug(rawName) || 'desconhecida';
    return { slug, name: rawName, packageName: rawPkg, color: '#94A3B8', shortCode: slug.slice(0, 3).toUpperCase() };
  }
  return null;
}

function finiteNumber(value: unknown, fallback = 0): number {
  const n = Number(value);
  return Number.isFinite(n) ? n : fallback;
}

function nullableNumber(value: unknown): number | null {
  if (value === null || value === undefined || value === '') return null;
  const n = Number(value);
  return Number.isFinite(n) ? n : null;
}

function numericInt(value: unknown): number | null {
  const n = nullableNumber(value);
  return n === null ? null : Math.trunc(n);
}

function clean(value: unknown, max = 200): string {
  return String(value ?? '')
    .replace(/[\u0000-\u001F\u007F]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
    .slice(0, max);
}

function driverCityKey(db: RodaDb, driverId: string | null | undefined): string {
  if (!driverId) return 'ji-parana-ro';
  const row = db.prepare('SELECT city FROM drivers WHERE id = ?').get(driverId) as { city: string | null } | undefined;
  return sanitizeCityKey(row?.city || 'ji-parana-ro');
}

function normalizeOutcome(value: unknown, accepted?: boolean, autoAccepted?: boolean): TelemetryOutcome {
  const raw = String(value ?? '').trim().toLowerCase();
  if ((TELEMETRY_OUTCOMES as string[]).includes(raw)) return raw as TelemetryOutcome;
  if (accepted || autoAccepted) return 'accepted';
  return 'detected';
}

function isAcceptedOutcome(outcome: string): boolean {
  return outcome === 'accepted';
}

/** Insere eventos de telemetria com idempotência por clientEventId. */
export function ingestTelemetryEvents(
  db: RodaDb,
  events: unknown[],
  context: { driverId?: string | null; hwid?: string | null; driverName?: string | null }
): { inserted: number; ignored: number; total: number; ids: string[]; anomalies: number } {
  let inserted = 0;
  let ignored = 0;
  const ids: string[] = [];
  const insert = db.prepare(
    `INSERT OR IGNORE INTO offer_telemetry_events
      (id, client_event_id, source, source_id, driver_id, driver_name, device_hwid,
       platform_slug, platform_name, package_name, city_key, offer_id,
       captured_at_ms, decision_at_ms, executed_at_ms,
       offered_fare_brl, offered_pickup_km, offered_trip_km, offered_total_km,
       gps_actual_km, gps_distortion_pct, eta_min, duration_min,
       origin_text, destination_text, origin_neighborhood, destination_neighborhood,
       time_block, day_type, profile, outcome, accepted, auto_accepted,
       robot_id, robot_decision, robot_reason, robot_delay_planned_ms, robot_delay_applied_ms,
       context_multiplier, context_label, absolute_score, contextual_score, platform_fee_pct,
       raw_json, created_at_ms, updated_at_ms)
     VALUES (?, ?, 'app', NULL, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
  );
  const stamp = Date.now();
  for (const raw of events.slice(0, 100)) {
    if (!raw || typeof raw !== 'object' || Array.isArray(raw)) {
      ignored++;
      continue;
    }
    const ev = raw as Record<string, unknown>;
    const platform = resolvePlatformSlug(db, {
      id: ev.platformId ?? ev.platformSlug ?? ev.platform,
      slug: ev.platformSlug,
      name: ev.platformName,
      packageName: ev.packageName,
    });
    if (!platform) {
      ignored++;
      continue;
    }
    const capturedAt = finiteNumber(ev.capturedAtMs ?? ev.timestampMillis, 0);
    if (capturedAt <= 0) {
      ignored++;
      continue;
    }
    const fare = Math.max(0, finiteNumber(ev.offeredFareBrl ?? ev.fareBrl, 0));
    if (!Number.isFinite(fare)) {
      ignored++;
      continue;
    }
    const pickupKm = Math.max(0, finiteNumber(ev.offeredPickupKm ?? ev.pickupKm, 0));
    let tripKm = Math.max(0, finiteNumber(ev.offeredTripKm ?? ev.tripKm, 0));
    let totalKm = Math.max(0, finiteNumber(ev.offeredTotalKm ?? ev.totalKm, pickupKm + tripKm));
    if (tripKm <= 0 && totalKm >= pickupKm) tripKm = Math.max(0, totalKm - pickupKm);
    if (totalKm <= 0) totalKm = pickupKm + tripKm;
    const gpsKm = nullableNumber(ev.gpsActualKm);
    const gps = gpsKm !== null && gpsKm > 0 ? gpsKm : null;
    const distPct = ev.gpsDistortionPct !== undefined && ev.gpsDistortionPct !== null
      ? nullableNumber(ev.gpsDistortionPct)
      : distortionPct(totalKm, gps ?? 0);
    const outcome = normalizeOutcome(ev.outcome, Boolean(ev.accepted), Boolean(ev.autoAccepted));
    const accepted = outcome === 'accepted' ? 1 : 0;
    const autoAccepted = accepted && Boolean(ev.autoAccepted) ? 1 : 0;
    const timeBlock = clean(ev.timeBlock, 16) || hourBlockForTimestamp(capturedAt);
    const dayType = clean(ev.dayType, 16) || dayTypeFor(capturedAt);
    const profile = clean(ev.profile, 16) || profileForTotalKm(totalKm);
    const clientId = clean(ev.clientEventId ?? ev.id, 120) || null;
    const id = crypto.randomUUID();
    const result = insert.run(
      id,
      clientId,
      context.driverId ?? null,
      context.driverName ?? null,
      context.hwid ?? null,
      platform.slug,
      clean(ev.platformName, 80) || platform.name,
      clean(ev.packageName, 200) || platform.packageName,
      sanitizeCityKey(ev.cityKey ?? driverCityKey(db, context.driverId)),
      clean(ev.offerId ?? ev.rideId, 120) || null,
      Math.round(capturedAt),
      numericInt(ev.decisionAtMs),
      numericInt(ev.executedAtMs),
      fare,
      pickupKm,
      tripKm,
      totalKm,
      gps,
      distPct,
      numericInt(ev.etaMin ?? ev.durationMin),
      numericInt(ev.durationMin ?? ev.etaMin),
      clean(ev.originText, 240) || null,
      clean(ev.destinationText, 240) || null,
      clean(ev.originNeighborhood, 100) || null,
      clean(ev.destinationNeighborhood, 100) || null,
      timeBlock,
      dayType,
      profile,
      outcome,
      accepted,
      autoAccepted,
      clean(ev.robotId, 64) || null,
      clean(ev.robotDecision, 64) || null,
      clean(ev.robotReason, 500) || null,
      numericInt(ev.robotDelayPlannedMs ?? ev.plannedDelayMs),
      numericInt(ev.robotDelayAppliedMs ?? ev.appliedDelayMs),
      Math.min(1.25, Math.max(0.85, finiteNumber(ev.contextMultiplier, 1))),
      clean(ev.contextLabel, 48) || null,
      nullableNumber(ev.absoluteScore),
      nullableNumber(ev.contextualScore),
      nullableNumber(ev.platformFeePct),
      ev.raw && typeof ev.raw === 'object' ? JSON.stringify(ev.raw).slice(0, 4000) : null,
      stamp,
      stamp
    );
    if (Number(result.changes) > 0) {
      inserted++;
      ids.push(id);
    } else {
      ignored++;
    }
  }
  let anomalies = 0;
  if (ids.length > 0) {
    try {
      anomalies = detectTelemetryAnomalies(db, ids, { hwid: context.hwid ?? null }).flagged;
    } catch {
      anomalies = 0;
    }
  }
  return { inserted, ignored, total: events.length, ids, anomalies };
}

function mapRow(row: TelemetryRow, platformsBySlug: Map<string, PlatformLookupEntry>): Record<string, unknown> {
  const platform = platformsBySlug.get(row.platform_slug);
  const perKm = row.offered_total_km > 0 ? row.offered_fare_brl / row.offered_total_km : null;
  return {
    id: row.id,
    clientEventId: row.client_event_id,
    source: row.source,
    driverId: row.driver_id,
    driverName: row.driver_name,
    deviceHwid: row.device_hwid,
    platformSlug: row.platform_slug,
    platformName: row.platform_name || platform?.name || row.platform_slug,
    platformColor: platform?.color || '#94A3B8',
    packageName: row.package_name,
    cityKey: row.city_key,
    offerId: row.offer_id,
    capturedAtMs: row.captured_at_ms,
    capturedAt: new Date(row.captured_at_ms).toISOString(),
    decisionAtMs: row.decision_at_ms,
    executedAtMs: row.executed_at_ms,
    offeredFareBrl: row.offered_fare_brl,
    offeredPickupKm: row.offered_pickup_km,
    offeredTripKm: row.offered_trip_km,
    offeredTotalKm: row.offered_total_km,
    offeredPerKm: perKm,
    gpsActualKm: row.gps_actual_km,
    gpsDistortionPct: row.gps_distortion_pct,
    realPerKm: row.gps_actual_km && row.gps_actual_km > 0 ? row.offered_fare_brl / row.gps_actual_km : null,
    etaMin: row.eta_min,
    durationMin: row.duration_min,
    originText: row.origin_text,
    destinationText: row.destination_text,
    originNeighborhood: row.origin_neighborhood,
    destinationNeighborhood: row.destination_neighborhood,
    timeBlock: row.time_block,
    dayType: row.day_type,
    profile: row.profile,
    outcome: row.outcome,
    outcomeLabel: OUTCOME_LABEL[row.outcome] || row.outcome,
    accepted: Boolean(row.accepted),
    autoAccepted: Boolean(row.auto_accepted),
    robotId: row.robot_id,
    robotDecision: row.robot_decision,
    robotReason: row.robot_reason,
    robotDelayPlannedMs: row.robot_delay_planned_ms,
    robotDelayAppliedMs: row.robot_delay_applied_ms,
    contextMultiplier: row.context_multiplier,
    contextLabel: row.context_label,
    absoluteScore: row.absolute_score,
    contextualScore: row.contextual_score,
    platformFeePct: row.platform_fee_pct,
    createdAtMs: row.created_at_ms,
    updatedAtMs: row.updated_at_ms,
    fingerprint: row.fingerprint ?? null,
    isDuplicate: Number(row.is_duplicate || 0) === 1,
    anomalyType: row.anomaly_type ?? null,
    anomalyGroupId: row.anomaly_group_id ?? null,
  };
}

export interface OfferFilter {
  driverId?: string | null;
  platformSlug?: string | null;
  originNeighborhood?: string | null;
  destinationNeighborhood?: string | null;
  outcome?: string | null;
  minFare?: number | null;
  maxFare?: number | null;
  minPerKm?: number | null;
  maxPerKm?: number | null;
  fromMs?: number | null;
  toMs?: number | null;
  hourFrom?: number | null;
  hourTo?: number | null;
  dayType?: string | null;
  profile?: string | null;
  q?: string | null;
}

function buildOfferWhere(filter: OfferFilter): { where: string; params: Array<string | number> } {
  const where: string[] = ['1=1'];
  const params: Array<string | number> = [];
  if (filter.driverId) {
    where.push('t.driver_id = ?');
    params.push(filter.driverId);
  }
  if (filter.platformSlug) {
    where.push('t.platform_slug = ?');
    params.push(filter.platformSlug);
  }
  if (filter.originNeighborhood) {
    where.push("COALESCE(t.origin_neighborhood, '') LIKE ? COLLATE NOCASE");
    params.push(`%${filter.originNeighborhood}%`);
  }
  if (filter.destinationNeighborhood) {
    where.push("COALESCE(t.destination_neighborhood, '') LIKE ? COLLATE NOCASE");
    params.push(`%${filter.destinationNeighborhood}%`);
  }
  if (filter.outcome) {
    where.push('t.outcome = ?');
    params.push(filter.outcome);
  }
  if (filter.minFare !== null && filter.minFare !== undefined) {
    where.push('t.offered_fare_brl >= ?');
    params.push(filter.minFare);
  }
  if (filter.maxFare !== null && filter.maxFare !== undefined) {
    where.push('t.offered_fare_brl <= ?');
    params.push(filter.maxFare);
  }
  if (filter.minPerKm !== null && filter.minPerKm !== undefined) {
    where.push('t.offered_total_km > 0 AND t.offered_fare_brl / t.offered_total_km >= ?');
    params.push(filter.minPerKm);
  }
  if (filter.maxPerKm !== null && filter.maxPerKm !== undefined) {
    where.push('t.offered_total_km > 0 AND t.offered_fare_brl / t.offered_total_km <= ?');
    params.push(filter.maxPerKm);
  }
  if (filter.fromMs !== null && filter.fromMs !== undefined) {
    where.push('t.captured_at_ms >= ?');
    params.push(filter.fromMs);
  }
  if (filter.toMs !== null && filter.toMs !== undefined) {
    where.push('t.captured_at_ms <= ?');
    params.push(filter.toMs);
  }
  if (filter.hourFrom !== null && filter.hourFrom !== undefined && filter.hourTo !== null && filter.hourTo !== undefined) {
    if (filter.hourFrom <= filter.hourTo) {
      where.push("CAST(strftime('%H', t.captured_at_ms / 1000, 'unixepoch', '-4 hours') AS INTEGER) BETWEEN ? AND ?");
      params.push(filter.hourFrom, filter.hourTo);
    } else {
      where.push("(CAST(strftime('%H', t.captured_at_ms / 1000, 'unixepoch', '-4 hours') AS INTEGER) >= ? OR CAST(strftime('%H', t.captured_at_ms / 1000, 'unixepoch', '-4 hours') AS INTEGER) <= ?)");
      params.push(filter.hourFrom, filter.hourTo);
    }
  }
  if (filter.dayType) {
    where.push('t.day_type = ?');
    params.push(filter.dayType);
  }
  if (filter.profile) {
    where.push('t.profile = ?');
    params.push(filter.profile);
  }
  if (filter.q) {
    const like = `%${filter.q}%`;
    where.push("(COALESCE(t.driver_name,'') LIKE ? COLLATE NOCASE OR COALESCE(t.origin_neighborhood,'') LIKE ? COLLATE NOCASE OR COALESCE(t.destination_neighborhood,'') LIKE ? COLLATE NOCASE OR COALESCE(t.platform_name,'') LIKE ? COLLATE NOCASE OR COALESCE(t.origin_text,'') LIKE ? COLLATE NOCASE OR COALESCE(t.destination_text,'') LIKE ? COLLATE NOCASE)");
    params.push(like, like, like, like, like, like);
  }
  return { where: where.join(' AND '), params };
}

export function mapOfferFilterFromQuery(query: Record<string, unknown>): OfferFilter {
  const num = (v: unknown): number | null => {
    if (v === undefined || v === null || v === '') return null;
    const n = Number(v);
    return Number.isFinite(n) ? n : null;
  };
  const str = (v: unknown): string | null => {
    const s = String(v ?? '').trim();
    return s && s !== 'all' ? s : null;
  };
  const fromRaw = str(query.from);
  const toRaw = str(query.to);
  let fromMs = fromRaw ? Date.parse(fromRaw) : num(query.fromMs);
  let toMs = toRaw ? Date.parse(toRaw) : num(query.toMs);
  if (fromRaw && /^\d{4}-\d{2}-\d{2}$/.test(fromRaw)) fromMs = Date.parse(`${fromRaw}T00:00:00-04:00`);
  if (toRaw && /^\d{4}-\d{2}-\d{2}$/.test(toRaw)) toMs = Date.parse(`${toRaw}T23:59:59.999-04:00`);
  return {
    driverId: str(query.driverId),
    platformSlug: str(query.platform ?? query.platformSlug),
    originNeighborhood: str(query.originNeighborhood),
    destinationNeighborhood: str(query.destinationNeighborhood),
    outcome: str(query.outcome),
    minFare: num(query.minFare),
    maxFare: num(query.maxFare),
    minPerKm: num(query.minPerKm),
    maxPerKm: num(query.maxPerKm),
    fromMs: fromMs !== null && Number.isFinite(fromMs) ? fromMs : null,
    toMs: toMs !== null && Number.isFinite(toMs) ? toMs : null,
    hourFrom: num(query.hourFrom),
    hourTo: num(query.hourTo),
    dayType: str(query.dayType),
    profile: str(query.profile),
    q: str(query.q),
  };
}

function buildOfferCharts(rows: TelemetryRow[], platformsBySlug: Map<string, PlatformLookupEntry>) {
  const neighborhoods = new Map<string, { volume: number; perKmSum: number; perKmN: number }>();
  const addNeighborhood = (name: string | null, fare: number, totalKm: number) => {
    const key = clean(name, 80);
    if (!key) return;
    const entry = neighborhoods.get(key) ?? { volume: 0, perKmSum: 0, perKmN: 0 };
    entry.volume++;
    if (totalKm > 0) {
      entry.perKmSum += fare / totalKm;
      entry.perKmN++;
    }
    neighborhoods.set(key, entry);
  };
  for (const r of rows) {
    addNeighborhood(r.origin_neighborhood, r.offered_fare_brl, r.offered_total_km);
    addNeighborhood(r.destination_neighborhood, r.offered_fare_brl, r.offered_total_km);
  }
  const neighborhoodList = [...neighborhoods.entries()].map(([name, v]) => ({
    name,
    volume: v.volume,
    avgPerKm: v.perKmN > 0 ? v.perKmSum / v.perKmN : null,
  }));
  const topByVolume = [...neighborhoodList].sort((a, b) => b.volume - a.volume).slice(0, 8);
  const topByPerKm = [...neighborhoodList]
    .filter((n) => n.avgPerKm !== null && n.volume >= 2)
    .sort((a, b) => (b.avgPerKm ?? 0) - (a.avgPerKm ?? 0))
    .slice(0, 8);
  const bins = [
    { label: 'Até R$ 10', min: 0, max: 10 },
    { label: 'R$ 10–20', min: 10, max: 20 },
    { label: 'R$ 20–30', min: 20, max: 30 },
    { label: 'R$ 30–50', min: 30, max: 50 },
    { label: 'R$ 50–80', min: 50, max: 80 },
    { label: 'R$ 80+', min: 80, max: Infinity },
  ];
  const valueCurve = bins.map((b) => ({
    label: b.label,
    count: rows.filter((r) => r.offered_fare_brl >= b.min && r.offered_fare_brl < b.max).length,
  }));
  const platformAgg = new Map<string, { offeredSum: number; offeredN: number; realSum: number; realN: number; distortionSum: number; distortionN: number; offers: number; accepted: number }>();
  for (const r of rows) {
    const agg = platformAgg.get(r.platform_slug) ?? { offeredSum: 0, offeredN: 0, realSum: 0, realN: 0, distortionSum: 0, distortionN: 0, offers: 0, accepted: 0 };
    agg.offers++;
    if (r.accepted) agg.accepted++;
    if (r.offered_total_km > 0) {
      agg.offeredSum += r.offered_total_km;
      agg.offeredN++;
    }
    if (r.gps_actual_km && r.gps_actual_km > 0) {
      agg.realSum += r.gps_actual_km;
      agg.realN++;
    }
    if (r.gps_distortion_pct !== null) {
      agg.distortionSum += r.gps_distortion_pct;
      agg.distortionN++;
    }
    platformAgg.set(r.platform_slug, agg);
  }
  const kmDistortion = [...platformAgg.entries()].map(([slug, a]) => {
    const offeredKm = a.offeredSum;
    const gpsKm = a.realSum;
    return {
      platformSlug: slug,
      platformName: platformsBySlug.get(slug)?.name || slug,
      color: platformsBySlug.get(slug)?.color || '#94A3B8',
      offeredKm,
      gpsKm,
      distortionPct: a.distortionN > 0 ? a.distortionSum / a.distortionN : distortionPct(offeredKm, gpsKm),
      offers: a.offers,
      accepted: a.accepted,
    };
  });
  return { topNeighborhoodsVolume: topByVolume, topNeighborhoodsPerKm: topByPerKm, valueCurve, kmDistortion };
}

export function listTelemetryOffers(
  db: RodaDb,
  filter: OfferFilter,
  options: { page?: number; pageSize?: number; sort?: string } = {}
): {
  items: Array<Record<string, unknown>>;
  total: number;
  page: number;
  pageSize: number;
  charts: ReturnType<typeof buildOfferCharts>;
} {
  const page = Math.max(1, Math.trunc(options.page ?? 1));
  const pageSize = Math.min(200, Math.max(1, Math.trunc(options.pageSize ?? 25)));
  const { where, params } = buildOfferWhere(filter);
  const total = (db.prepare(`SELECT COUNT(*) AS n FROM offer_telemetry_events t WHERE ${where}`).get(...params) as { n: number }).n;
  const order =
    options.sort === 'fare_desc'
      ? 't.offered_fare_brl DESC, t.captured_at_ms DESC'
      : options.sort === 'per_km_desc'
        ? '(CASE WHEN t.offered_total_km > 0 THEN t.offered_fare_brl / t.offered_total_km ELSE 0 END) DESC, t.captured_at_ms DESC'
        : options.sort === 'per_km_asc'
          ? '(CASE WHEN t.offered_total_km > 0 THEN t.offered_fare_brl / t.offered_total_km ELSE 0 END) ASC, t.captured_at_ms DESC'
          : 't.captured_at_ms DESC';
  const rows = db
    .prepare(`SELECT t.* FROM offer_telemetry_events t WHERE ${where} ORDER BY ${order} LIMIT ? OFFSET ?`)
    .all(...params, pageSize, (page - 1) * pageSize) as unknown as TelemetryRow[];
  const chartRows = db
    .prepare(`SELECT t.* FROM offer_telemetry_events t WHERE ${where} ORDER BY t.captured_at_ms DESC LIMIT 10000`)
    .all(...params) as unknown as TelemetryRow[];
  const lookup = new Map(platformLookup(db).map((p) => [p.slug, p]));
  return {
    items: rows.map((r) => mapRow(r, lookup)),
    total,
    page,
    pageSize,
    charts: buildOfferCharts(chartRows, lookup),
  };
}

export function telemetryToCsv(rows: Array<Record<string, unknown>>): string {
  const cols = [
    'capturedAt',
    'driverName',
    'platformName',
    'outcomeLabel',
    'offeredFareBrl',
    'offeredPickupKm',
    'offeredTripKm',
    'offeredTotalKm',
    'offeredPerKm',
    'gpsActualKm',
    'gpsDistortionPct',
    'profitabilityProxy',
    'originNeighborhood',
    'destinationNeighborhood',
    'originText',
    'destinationText',
    'timeBlock',
    'dayType',
    'profile',
    'robotId',
    'robotDelayPlannedMs',
    'robotDelayAppliedMs',
    'contextMultiplier',
    'contextLabel',
  ];
  const esc = (v: unknown): string => {
    const s = v === null || v === undefined ? '' : String(v);
    return /[";\r\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
  };
  const lines = [cols.join(';')];
  for (const r of rows) {
    lines.push(
      cols
        .map((c) => {
          if (c === 'profitabilityProxy') {
            const fare = Number(r.offeredFareBrl || 0);
            const km = Number(r.offeredTotalKm || 0);
            return esc(km > 0 ? (fare / km).toFixed(3).replace('.', ',') : '');
          }
          if (c === 'capturedAt') return esc(new Date(Number(r.capturedAtMs || 0)).toLocaleString('pt-BR', { timeZone: 'America/Porto_Velho' }));
          return esc(r[c]);
        })
        .join(';')
    );
  }
  return '\uFEFF' + lines.join('\r\n');
}

export function listTelemetryForExport(db: RodaDb, filter: OfferFilter): Array<Record<string, unknown>> {
  const { where, params } = buildOfferWhere(filter);
  const rows = db
    .prepare(`SELECT t.* FROM offer_telemetry_events t WHERE ${where} ORDER BY t.captured_at_ms DESC LIMIT 10000`)
    .all(...params) as unknown as TelemetryRow[];
  const lookup = new Map(platformLookup(db).map((p) => [p.slug, p]));
  return rows.map((r) => mapRow(r, lookup));
}

function round(n: number | null | undefined, digits = 2): number | null {
  if (n === null || n === undefined || !Number.isFinite(n)) return null;
  const f = 10 ** digits;
  return Math.round(n * f) / f;
}

function getConfigValue(db: RodaDb, key: string, fallback: unknown): unknown {
  const row = db.prepare('SELECT value FROM app_config WHERE key = ?').get(key) as { value: string } | undefined;
  if (!row) return fallback;
  try {
    return JSON.parse(row.value);
  } catch {
    return row.value;
  }
}

/** Ritmo Semanal oficial: últimos 7 dias locais, somente corridas válidas (sem anomalias). */
export function weeklyRhythm(db: RodaDb, options: { nowMs?: number } = {}): Record<string, unknown> {
  const now = options.nowMs ?? Date.now();
  const DAY = 86400_000;
  const todayKey = dateKeyFor(now);
  const dayKeys: string[] = [];
  for (let offset = 6; offset >= 0; offset--) dayKeys.push(dateKeyFor(now - offset * DAY));
  const sinceKey = dateKeyFor(now - 14 * DAY);
  const sinceMs = now - 15 * DAY;
  const rows = db
    .prepare(
      `SELECT platform, gross_amount, distance_km, duration_min, captured_at
         FROM rides
        WHERE COALESCE(status, 'aceita') = 'aceita'
          AND COALESCE(is_duplicate, 0) = 0
          AND captured_at >= ?`
    )
    .all(new Date(sinceMs).toISOString()) as Array<{
      platform: string | null;
      gross_amount: number | null;
      distance_km: number | null;
      duration_min: number | null;
      captured_at: string | null;
    }>;
  const anomalyRows = db
    .prepare(
      `SELECT captured_at FROM rides
        WHERE (COALESCE(is_duplicate,0) = 1 OR anomaly_group_id IS NOT NULL)
          AND captured_at >= ?`
    )
    .all(new Date(sinceMs).toISOString()) as Array<{ captured_at: string | null }>;
  const byDay = new Map<string, typeof rows>();
  for (const row of rows) {
    const ms = row.captured_at ? Date.parse(row.captured_at) : NaN;
    if (!Number.isFinite(ms)) continue;
    const key = dateKeyFor(ms);
    if (key < sinceKey) continue;
    if (!byDay.has(key)) byDay.set(key, []);
    byDay.get(key)!.push(row);
  }
  const anomalyByDay = new Map<string, number>();
  for (const row of anomalyRows) {
    const ms = row.captured_at ? Date.parse(row.captured_at) : NaN;
    if (!Number.isFinite(ms)) continue;
    const key = dateKeyFor(ms);
    anomalyByDay.set(key, (anomalyByDay.get(key) || 0) + 1);
  }
  const dayNames = ['Dom', 'Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb'];
  const metricsFor = (key: string) => {
    const list = byDay.get(key) || [];
    const revenue = list.reduce((s, r) => s + (Number(r.gross_amount) || 0), 0);
    const minutes = list.reduce((s, r) => s + (Number(r.duration_min) || 0), 0);
    const km = list.reduce((s, r) => s + (Number(r.distance_km) || 0), 0);
    return {
      revenueBrl: round(revenue, 2) ?? 0,
      rides: list.length,
      perHourBrl: minutes > 0 ? round(revenue / (minutes / 60), 2) : null,
      km: round(km, 2) ?? 0,
    };
  };
  const days = dayKeys.map((key) => {
    const dateObj = new Date(`${key}T12:00:00Z`);
    const prevObj = new Date(dateObj.getTime() - 7 * DAY);
    const prevKey = dateKeyFor(prevObj.getTime());
    return {
      date: key,
      label: `${key.slice(8, 10)}/${key.slice(5, 7)}`,
      weekday: dayNames[new Date(`${key}T12:00:00Z`).getUTCDay()],
      isToday: key === todayKey,
      metrics: metricsFor(key),
      previous: metricsFor(prevKey),
      anomalyCount: anomalyByDay.get(key) || 0,
    };
  });
  const sumDays = (list: typeof days) => {
    const revenue = list.reduce((s, d) => s + d.metrics.revenueBrl, 0);
    const rides = list.reduce((s, d) => s + d.metrics.rides, 0);
    const km = list.reduce((s, d) => s + d.metrics.km, 0);
    const minutes = list.reduce((s, d) => s + (byDay.get(d.date) || []).reduce((m, r) => m + (Number(r.duration_min) || 0), 0), 0);
    return {
      revenueBrl: round(revenue, 2) ?? 0,
      rides,
      perHourBrl: minutes > 0 ? round(revenue / (minutes / 60), 2) : null,
      km: round(km, 2) ?? 0,
    };
  };
  const totals = sumDays(days);
  const average = {
    revenueBrl: round((totals.revenueBrl || 0) / 7, 2) ?? 0,
    rides: round(totals.rides / 7, 2) ?? 0,
    perHourBrl: totals.perHourBrl,
    km: round((totals.km || 0) / 7, 2) ?? 0,
  };
  const metricKeys = ['revenueBrl', 'rides', 'perHourBrl', 'km'] as const;
  const bestDay: Record<string, { date: string; label: string; value: number | null }> = {};
  for (const key of metricKeys) {
    let best: { date: string; label: string; value: number | null } = { date: '', label: '', value: null };
    for (const d of days) {
      const value = d.metrics[key];
      if (value !== null && value > (best.value ?? -Infinity)) best = { date: d.date, label: d.label, value };
    }
    bestDay[key] = best;
  }
  return {
    generatedAtMs: now,
    timezone: 'America/Porto_Velho',
    weekStart: dayKeys[0],
    weekEnd: dayKeys[6],
    days,
    totals,
    average,
    bestDay,
    anomaliesFiltered: anomalyRows.filter((r) => {
      const ms = r.captured_at ? Date.parse(r.captured_at) : NaN;
      return Number.isFinite(ms) && dayKeys.includes(dateKeyFor(ms));
    }).length,
  };
}

export function getOverview(db: RodaDb, options: { nowMs?: number; days?: number } = {}): Record<string, unknown> {
  const now = options.nowMs ?? Date.now();
  const days = Math.min(90, Math.max(1, Math.trunc(options.days ?? 30)));
  const from = now - days * 86400_000;
  const from30 = now - 30 * 86400_000;
  const lookup = platformLookup(db);
  const lookupMap = new Map(lookup.map((p) => [p.slug, p]));
  const catalog = listCatalog(db);
  const rows = db
    .prepare('SELECT t.* FROM offer_telemetry_events t WHERE t.captured_at_ms >= ? AND t.captured_at_ms <= ? AND COALESCE(t.is_duplicate,0) = 0 ORDER BY t.captured_at_ms ASC')
    .all(from30, now + 60_000) as unknown as TelemetryRow[];
  const rowsByDay = (d: number) => rows.filter((r) => r.captured_at_ms >= now - d * 86400_000);
  const todayKey = dateKeyFor(now);
  const offersToday = rows.filter((r) => dateKeyFor(r.captured_at_ms) === todayKey).length;
  const offers7d = rowsByDay(7).length;
  const offers30d = rows.length;
  const windowRows = rows.filter((r) => r.captured_at_ms >= from);
  const accepted = windowRows.filter((r) => r.accepted === 1);
  const acceptanceRate = windowRows.length > 0 ? accepted.length / windowRows.length : null;
  const offeredFare = accepted.reduce((s, r) => s + r.offered_fare_brl, 0);
  const offeredKm = accepted.reduce((s, r) => s + r.offered_total_km, 0);
  const realRows = accepted.filter((r) => (r.gps_actual_km ?? 0) > 0);
  const realFare = realRows.reduce((s, r) => s + r.offered_fare_brl, 0);
  const realKm = realRows.reduce((s, r) => s + (r.gps_actual_km ?? 0), 0);

  // Frota (ignora espelhos MASTER).
  const drivers = db
    .prepare("SELECT id, full_name, username, role FROM drivers WHERE role != 'MASTER'")
    .all() as Array<{ id: string; full_name: string; username: string; role: string }>;
  const devices = db
    .prepare("SELECT d.* FROM devices d JOIN drivers dr ON dr.id = d.driver_id WHERE dr.role != 'MASTER'")
    .all() as unknown as Array<Record<string, unknown>>;
  const onlineCutoff = now - 15 * 60_000;
  const online = devices.filter((d) => Number(d.online) === 1 && Date.parse(String(d.last_seen_at || '')) >= onlineCutoff).length;
  let robotsUnlocked = 0;
  let robotsLocked = 0;
  for (const d of devices) {
    const policy = resolveRobotPolicy(db, { driverId: String(d.driver_id || ''), hwid: String(d.hwid_hash || ''), isAdmin: false });
    if (policy.unlocked) robotsUnlocked++;
    else robotsLocked++;
  }

  const lastCal = db
    .prepare('SELECT * FROM daily_calibration ORDER BY updated_at_ms DESC LIMIT 1')
    .get() as Record<string, unknown> | undefined;
  const lastRun = db
    .prepare('SELECT * FROM calibration_run_logs ORDER BY started_at_ms DESC LIMIT 1')
    .get() as Record<string, unknown> | undefined;
  const calibrationMode = String(getConfigValue(db, 'calibration_mode', 'dev')) === 'prod' ? 'prod' : 'dev';

  const hourly = Array.from({ length: 24 }, (_, hour) => {
    const list = windowRows.filter((r) => hourInTimeZone(r.captured_at_ms) === hour);
    const acc = list.filter((r) => r.accepted === 1);
    const fare = acc.reduce((s, r) => s + r.offered_fare_brl, 0);
    const km = acc.reduce((s, r) => s + r.offered_total_km, 0);
    const gps = acc.reduce((s, r) => s + (r.gps_actual_km ?? 0), 0);
    return {
      hour,
      label: `${String(hour).padStart(2, '0')}h`,
      offers: list.length,
      accepted: acc.length,
      offeredPerKm: round(km > 0 ? fare / km : null),
      realPerKm: round(gps > 0 ? fare / gps : null),
    };
  });

  // Evolução diária (últimos 30 dias, preenchendo lacunas com zero).
  const dayMap = new Map<string, TelemetryRow[]>();
  for (const r of rows) {
    const k = dateKeyFor(r.captured_at_ms);
    if (!dayMap.has(k)) dayMap.set(k, []);
    dayMap.get(k)!.push(r);
  }
  const daily: Array<Record<string, unknown>> = [];
  for (let i = 29; i >= 0; i--) {
    const key = dateKeyFor(now - i * 86400_000);
    const list = dayMap.get(key) || [];
    const acc = list.filter((r) => r.accepted === 1);
    const fare = acc.reduce((s, r) => s + r.offered_fare_brl, 0);
    const km = acc.reduce((s, r) => s + r.offered_total_km, 0);
    const gps = acc.reduce((s, r) => s + (r.gps_actual_km ?? 0), 0);
    daily.push({
      date: key,
      label: key.slice(5).split('-').reverse().join('/'),
      offers: list.length,
      accepted: acc.length,
      acceptanceRate: list.length ? round(acc.length / list.length, 4) : null,
      offeredPerKm: round(km > 0 ? fare / km : null),
      realPerKm: round(gps > 0 ? fare / gps : null),
    });
  }

  // Distribuição por plataforma (catálogo + séries do período).
  const platformDistribution = catalog.map((p) => {
    const list = windowRows.filter((r) => r.platform_slug === p.slug);
    const acc = list.filter((r) => r.accepted === 1);
    const fare = acc.reduce((s, r) => s + r.offered_fare_brl, 0);
    const km = acc.reduce((s, r) => s + r.offered_total_km, 0);
    const realRowsPlat = acc.filter((r) => (r.gps_actual_km ?? 0) > 0);
    const realFareP = realRowsPlat.reduce((s, r) => s + r.offered_fare_brl, 0);
    const gps = realRowsPlat.reduce((s, r) => s + (r.gps_actual_km ?? 0), 0);
    const distortions = list.filter((r) => r.gps_distortion_pct !== null).map((r) => r.gps_distortion_pct as number);
    return {
      slug: p.slug,
      name: p.display_name,
      shortCode: p.short_code,
      color: p.brand_color_hex,
      isActive: Boolean(p.is_active),
      offers: list.length,
      accepted: acc.length,
      acceptanceRate: list.length ? round(acc.length / list.length, 4) : null,
      offeredPerKm: round(km > 0 ? fare / km : null),
      realPerKm: round(gps > 0 ? realFareP / gps : null),
      avgDistortionPct: distortions.length ? round(distortions.reduce((a, b) => a + b, 0) / distortions.length, 1) : null,
    };
  }).sort((a, b) => b.offers - a.offers);

  const heatmapDays = ['Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb', 'Dom'];
  const heatmap: Array<Record<string, unknown>> = [];
  let maxHeat = 0;
  const heatRaw: Array<{ dayIndex: number; block: string; offers: number }> = [];
  for (let dayIndex = 0; dayIndex < 7; dayIndex++) {
    for (const block of TIME_BLOCKS) {
      const count = windowRows.filter((r) => {
        const localDay = new Date(r.captured_at_ms - 4 * 3600_000).getUTCDay(); // 0=Dom
        const idx = (localDay + 6) % 7; // 0=Seg
        return idx === dayIndex && r.time_block === block.id;
      }).length;
      maxHeat = Math.max(maxHeat, count);
      heatRaw.push({ dayIndex, block: block.id, offers: count });
    }
  }
  for (const h of heatRaw) {
    heatmap.push({
      dayIndex: h.dayIndex,
      day: heatmapDays[h.dayIndex],
      block: h.block,
      offers: h.offers,
      intensity: maxHeat > 0 ? round(h.offers / maxHeat, 3) : 0,
    });
  }

  const recentOffers = [...rows]
    .sort((a, b) => b.captured_at_ms - a.captured_at_ms)
    .slice(0, 8)
    .map((r) => mapRow(r, lookupMap));

  let alerts: Array<Record<string, unknown>> = [];
  if (lastCal?.payload_json) {
    try {
      const payload = JSON.parse(String(lastCal.payload_json)) as Record<string, unknown>;
      const bias = payload.platformBiasAlerts ?? payload.platform_bias_alerts ?? [];
      if (Array.isArray(bias)) alerts = bias.slice(0, 6) as Array<Record<string, unknown>>;
    } catch {
      alerts = [];
    }
  }

  return {
    generatedAt: new Date(now).toISOString(),
    schemaVersion: ADAPTIVE_SCHEMA_VERSION,
    periodDays: days,
    kpis: {
      driversOnline: online,
      driversTotal: drivers.length,
      offersToday,
      offers7d,
      offers30d,
      acceptanceRate: round(acceptanceRate, 4),
      offeredPerKm: round(offeredKm > 0 ? offeredFare / offeredKm : null),
      realPerKm: round(realKm > 0 ? realFare / realKm : null),
      robotsUnlocked,
      robotsLocked,
      lastCalibration: lastCal
        ? {
            dateKey: lastCal.date_key,
            status: lastCal.status,
            source: lastCal.source,
            phase: lastCal.phase,
            model: lastCal.model,
            sampleSize: lastCal.sample_size,
            updatedAtMs: lastCal.updated_at_ms,
            totalTokens: lastCal.total_tokens,
          }
        : null,
      lastCalibrationRun: lastRun
        ? {
            id: lastRun.id,
            status: lastRun.status,
            trigger: lastRun.trigger_source,
            startedAtMs: lastRun.started_at_ms,
            totalTokens: lastRun.total_tokens,
            source: lastRun.model,
          }
        : null,
      calibrationMode,
      deepseekConfigured: Boolean((process.env.DEEPSEEK_API_KEY || '').trim()),
    },
    hourly,
    daily,
    platformDistribution,
    heatmap,
    recentOffers,
    alerts,
  };
}

/**
 * Backfill idempotente dos dados legados para o explorador. Rides já trazem
 * ofertas/corridas reais; capturas só entram quando não há ride equivalente
 * na mesma janela de 5 s, evitando duplicar a mesma oferta.
 */
export function backfillLegacyTelemetry(db: RodaDb): { inserted: number; marker: string } {
  const marker = 'telemetry_backfill_v1';
  if (db.prepare('SELECT 1 FROM app_migrations WHERE key = ?').get(marker)) {
    return { inserted: 0, marker };
  }
  const insert = db.prepare(
    `INSERT OR IGNORE INTO offer_telemetry_events
      (id, client_event_id, source, source_id, driver_id, driver_name, device_hwid,
       platform_slug, platform_name, package_name, city_key, offer_id,
       captured_at_ms, offered_fare_brl, offered_pickup_km, offered_trip_km, offered_total_km,
       eta_min, duration_min, origin_text, destination_text, origin_neighborhood, destination_neighborhood,
       time_block, day_type, profile, outcome, accepted, auto_accepted, created_at_ms, updated_at_ms)
     VALUES (?, NULL, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
  );
  const lookup = platformLookup(db);
  const findBySlug = new Map(lookup.map((p) => [p.slug, p]));
  let inserted = 0;
  const stamp = Date.now();
  const cityCache = new Map<string, string>();
  const deviceByDriver = new Map<string, string>();
  for (const d of db.prepare('SELECT driver_id, hwid_hash FROM devices WHERE driver_id IS NOT NULL ORDER BY last_seen_at DESC').all() as Array<{ driver_id: string; hwid_hash: string }>) {
    if (!deviceByDriver.has(d.driver_id)) deviceByDriver.set(d.driver_id, d.hwid_hash);
  }
  const cityOf = (driverId: string | null) => {
    if (!driverId) return 'ji-parana-ro';
    if (cityCache.has(driverId)) return cityCache.get(driverId)!;
    const row = db.prepare('SELECT city FROM drivers WHERE id = ?').get(driverId) as { city: string | null } | undefined;
    const c = sanitizeCityKey(row?.city || 'ji-parana-ro');
    cityCache.set(driverId, c);
    return c;
  };
  const rides = db
    .prepare(
      `SELECT r.*, d.full_name AS driver_name FROM rides r
         LEFT JOIN drivers d ON d.id = r.driver_id
        WHERE COALESCE(r.is_duplicate, 0) = 0
        ORDER BY r.captured_at ASC`
    )
    .all() as Array<Record<string, unknown>>;
  const tx = db.prepare('BEGIN');
  tx.run();
  try {
    for (const r of rides) {
      const p = resolvePlatformSlug(db, { id: r.platform, name: r.platform });
      if (!p) continue;
      const captured = Date.parse(String(r.captured_at || r.created_at || '')) || stamp;
      const fare = finiteNumber(r.gross_amount, 0);
      const tripKm = Math.max(0, finiteNumber(r.distance_km, 0));
      const pickupKm = Math.max(0, finiteNumber(r.pickup_dist_km, 0));
      const totalKm = tripKm + pickupKm;
      const accepted = String(r.status || '').toLowerCase() === 'aceita';
      const auto = Boolean(r.auto_accepted) ? 1 : 0;
      const result = insert.run(
        crypto.randomUUID(),
        'legacy_ride',
        String(r.id),
        (r.driver_id as string | null) ?? null,
        (r.driver_name as string | null) ?? null,
        deviceByDriver.get(String(r.driver_id || '')) ?? null,
        p.slug,
        p.name,
        p.packageName,
        cityOf(r.driver_id as string | null),
        String(r.id),
        captured,
        fare,
        pickupKm,
        tripKm,
        totalKm,
        Math.max(0, Math.trunc(finiteNumber(r.duration_min, 0))),
        Math.max(0, Math.trunc(finiteNumber(r.duration_min, 0))),
        clean(r.origin_text, 240) || null,
        clean(r.destination_text, 240) || null,
        clean(r.origin_neighborhood, 100) || null,
        clean(r.destination_neighborhood, 100) || null,
        hourBlockForTimestamp(captured),
        dayTypeFor(captured),
        profileForTotalKm(totalKm),
        accepted ? 'accepted' : 'rejected_user',
        accepted ? 1 : 0,
        auto,
        stamp,
        stamp
      );
      inserted += Number(result.changes);
    }
    const captures = db.prepare('SELECT * FROM captures ORDER BY captured_at ASC').all() as Array<Record<string, unknown>>;
    for (const c of captures) {
      const p = resolvePlatformSlug(db, { name: c.platform_name });
      if (!p) continue;
      const captured = Date.parse(String(c.captured_at || c.created_at || '')) || stamp;
      const fare = finiteNumber(c.fare_brl, 0);
      const dup = db
        .prepare(
          `SELECT 1 FROM offer_telemetry_events
            WHERE source = 'legacy_ride' AND platform_slug = ?
              AND ABS(captured_at_ms - ?) <= 5000 AND ABS(offered_fare_brl - ?) <= 0.06
            LIMIT 1`
        )
        .get(p.slug, captured, fare);
      if (dup) continue;
      const action = String(c.action || '').toUpperCase();
      const accepted = action.includes('ACEITE_CONFIRMADO') || action.includes('AUTO_ACEITA');
      const outcome = accepted
        ? 'accepted'
        : action.includes('RECUSANDO') || action.includes('RECUSADA')
          ? 'rejected_robot'
          : 'detected';
      const totalKm = Math.max(0, finiteNumber(c.total_km, 0));
      const driverId = (c.driver_id as string | null) ?? null;
      const result = insert.run(
        crypto.randomUUID(),
        'legacy_capture',
        String(c.id),
        driverId,
        null,
        deviceByDriver.get(driverId ?? '') ?? null,
        p.slug,
        p.name,
        p.packageName,
        cityOf(driverId),
        null,
        captured,
        fare,
        0,
        totalKm,
        totalKm,
        Math.max(0, Math.trunc(finiteNumber(c.duration_minutes, 0))),
        Math.max(0, Math.trunc(finiteNumber(c.duration_minutes, 0))),
        null,
        null,
        null,
        null,
        hourBlockForTimestamp(captured),
        dayTypeFor(captured),
        profileForTotalKm(totalKm),
        outcome,
        accepted ? 1 : 0,
        accepted && action.includes('AUTO_ACEITA') ? 1 : 0,
        stamp,
        stamp
      );
      inserted += Number(result.changes);
    }
    db.prepare('INSERT INTO app_migrations (key, applied_at) VALUES (?, ?)').run(marker, new Date(stamp).toISOString());
    db.prepare('COMMIT').run();
  } catch (err) {
    db.prepare('ROLLBACK').run();
    throw err;
  }
  return { inserted, marker };
}

export function getLicenseOverviewPlatforms(db: RodaDb): ReturnType<typeof listCatalog> {
  return listCatalog(db);
}
