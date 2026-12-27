import type { RodaDb } from './db.ts';

/** Metadados de sistema (system_config). Não contém segredos. */
export function seedSystemConfig(db: RodaDb): void {
  const nowIso = new Date().toISOString();
  db.prepare(
    `INSERT OR IGNORE INTO system_config (key, value, updated_at)
     VALUES ('platforms_catalog_version', '1', ?)`
  ).run(nowIso);
}

export function getSystemConfig(db: RodaDb, key: string): string | null {
  const row = db.prepare('SELECT value FROM system_config WHERE key = ?').get(key) as
    | { value: string }
    | undefined;
  return row?.value ?? null;
}

export function setSystemConfig(db: RodaDb, key: string, value: string): void {
  db.prepare(
    `INSERT INTO system_config (key, value, updated_at) VALUES (?, ?, ?)
     ON CONFLICT(key) DO UPDATE SET value = excluded.value, updated_at = excluded.updated_at`
  ).run(key, value, new Date().toISOString());
}

export function getPlatformsCatalogVersion(db: RodaDb): number {
  const raw = Number(getSystemConfig(db, 'platforms_catalog_version') || '1');
  return Number.isFinite(raw) && raw > 0 ? Math.trunc(raw) : 1;
}

/** Incrementa a versão a cada alteração relevante do catálogo. */
export function bumpPlatformsCatalogVersion(db: RodaDb): number {
  const next = getPlatformsCatalogVersion(db) + 1;
  setSystemConfig(db, 'platforms_catalog_version', String(next));
  return next;
}

/**
 * Configuração do detector anti-loop. `platforms` permite ajuste por slug/nome
 * (ex.: inDrive) e é lida em tempo de ingestão; ausente → defaults seguros.
 */
export interface RideAnomalyConfig {
  dedupeWindowSec: number;
  burstWindowSec: number;
  burstThreshold: number;
  impossibleWindowSec: number;
  impossibleThreshold: number;
  outlierFareBrl: number;
  outlierPerKmBrl: number;
  groupWindowSec: number;
  platforms?: Record<
    string,
    Partial<Pick<RideAnomalyConfig, 'dedupeWindowSec' | 'burstWindowSec' | 'burstThreshold' | 'impossibleWindowSec' | 'impossibleThreshold' | 'outlierFareBrl' | 'outlierPerKmBrl'>>
  >;
}

export const DEFAULT_RIDE_ANOMALY_CONFIG: RideAnomalyConfig = {
  dedupeWindowSec: 90,
  burstWindowSec: 20,
  burstThreshold: 5,
  impossibleWindowSec: 8,
  impossibleThreshold: 9,
  outlierFareBrl: 1000,
  outlierPerKmBrl: 80,
  groupWindowSec: 300,
  platforms: {
    indrive: { dedupeWindowSec: 120, burstWindowSec: 15, burstThreshold: 4, impossibleWindowSec: 6, impossibleThreshold: 7 },
    inDriver: { dedupeWindowSec: 120, burstWindowSec: 15, burstThreshold: 4, impossibleWindowSec: 6, impossibleThreshold: 7 },
  },
};

export function getRideAnomalyConfig(db: RodaDb): RideAnomalyConfig {
  const raw = getSystemConfig(db, 'ride_anomaly_config');
  if (!raw) return DEFAULT_RIDE_ANOMALY_CONFIG;
  try {
    const parsed = JSON.parse(raw) as Partial<RideAnomalyConfig>;
    const merged: RideAnomalyConfig = { ...DEFAULT_RIDE_ANOMALY_CONFIG, ...parsed };
    merged.platforms = {
      ...(DEFAULT_RIDE_ANOMALY_CONFIG.platforms || {}),
      ...(parsed.platforms || {}),
    };
    return merged;
  } catch {
    return DEFAULT_RIDE_ANOMALY_CONFIG;
  }
}

export function setRideAnomalyConfig(db: RodaDb, patch: Partial<RideAnomalyConfig>): RideAnomalyConfig {
  const current = getRideAnomalyConfig(db);
  const merged: RideAnomalyConfig = {
    ...current,
    ...patch,
    platforms: { ...(current.platforms || {}), ...(patch.platforms || {}) },
  };
  setSystemConfig(db, 'ride_anomaly_config', JSON.stringify(merged));
  return merged;
}

export function effectiveAnomalyConfig(
  base: RideAnomalyConfig,
  platform: string | null | undefined
): RideAnomalyConfig {
  if (!platform) return base;
  const key = String(platform).trim().toLowerCase().replace(/[\s_-]+/g, '');
  const platforms = base.platforms || {};
  const found = Object.entries(platforms).find(([name]) => name.toLowerCase().replace(/[\s_-]+/g, '') === key);
  if (!found) return base;
  return { ...base, ...found[1] };
}
