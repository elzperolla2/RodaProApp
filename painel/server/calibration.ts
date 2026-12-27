import crypto from 'node:crypto';
import type { RodaDb } from './db.ts';
import {
  ADAPTIVE_MIN_SAMPLES,
  ADAPTIVE_SCHEMA_VERSION,
  clampMultiplier,
  contextLabel,
  dateKeyFor,
  dayTypeFor,
  dayTypeFor as _dayTypeFor,
  hourBlockForTimestamp,
  percentileSummary,
  phaseForSample,
  PULSE_WINDOW_MS,
  SHRINKAGE_K,
  TIME_BLOCKS,
  calibrateMultiplierFromDemand,
  sanitizeCityKey,
  type DayType,
} from '../shared/adaptive.ts';
import { listCatalog } from './platformCatalog.ts';

export const CALIBRATION_MODEL_DEFAULT = 'deepseek-chat';
export const CALIBRATION_CITY_DEFAULT = 'ji-parana-ro';
export const CALIBRATION_CRON_UTC_HOUR = 7;

export const DEEPSEEK_PROMPT_TOKENS_PRICE_DEFAULT = 0.27;
export const DEEPSEEK_COMPLETION_TOKENS_PRICE_DEFAULT = 1.10;

export interface CalibrationContext {
  timeBlock: string;
  dayType: DayType;
  sampleSize: number;
  acceptanceRate: number | null;
  offeredPerKmP50: number | null;
  multiplier: number;
  label: string;
}

export interface CalibrationBiasAlert {
  platformSlug: string;
  platformName: string;
  severity: 'low' | 'medium' | 'high';
  distortionPct: number;
  sampleSize: number;
  message: string;
}

export interface TelemetryAggregate {
  schemaVersion: string;
  dateKey: string;
  cityKey: string;
  generatedAtMs: number;
  windowDays: number;
  sampleSize: number;
  phase: 0 | 1 | 2 | 3;
  global: {
    acceptanceRate: number | null;
    offeredPerKm: ReturnType<typeof percentileSummary>;
    realPerKm: ReturnType<typeof percentileSummary>;
    avgFareBrl: number | null;
  };
  profiles: {
    short: { sampleSize: number; medianTotalKm: number | null; medianFareBrl: number | null; offeredPerKmP50: number | null };
    long: { sampleSize: number; medianTotalKm: number | null; medianFareBrl: number | null; offeredPerKmP50: number | null };
  };
  contexts: CalibrationContext[];
  platformBias: Array<{
    platformSlug: string;
    platformName: string;
    sampleSize: number;
    avgOfferedKm: number | null;
    avgGpsKm: number | null;
    avgDistortionPct: number | null;
    acceptanceRate: number | null;
    alert: boolean;
  }>;
  platformBiasAlerts: CalibrationBiasAlert[];
  recentPulse: { windowMin: number; sampleSize: number; acceptanceRate: number | null };
}

export interface CalibrationAnalysis {
  schemaVersion: string;
  version: number;
  dateKey: string;
  cityKey: string;
  generatedAtMs: number;
  phase: 0 | 1 | 2 | 3;
  source: 'deepseek' | 'fallback';
  model: string | null;
  multipliers: CalibrationContext[];
  platformBiasAlerts: CalibrationBiasAlert[];
  dailyDigest: string;
  sampleSize: number;
  global: TelemetryAggregate['global'];
  profiles: TelemetryAggregate['profiles'];
  recentPulse: TelemetryAggregate['recentPulse'];
}

interface RawTelemetryRow {
  captured_at_ms: number;
  platform_slug: string;
  platform_name: string | null;
  offered_fare_brl: number;
  offered_total_km: number;
  gps_actual_km: number | null;
  gps_distortion_pct: number | null;
  accepted: number;
  time_block: string;
  day_type: string;
  profile: string;
}

function avg(values: number[]): number | null {
  const valid = values.filter((v) => Number.isFinite(v));
  return valid.length ? valid.reduce((a, b) => a + b, 0) / valid.length : null;
}

function round(n: number | null | undefined, d = 3): number | null {
  if (n === null || n === undefined || !Number.isFinite(n)) return null;
  const f = 10 ** d;
  return Math.round(n * f) / f;
}

function cleanErrorMessage(err: unknown): string {
  const msg = err instanceof Error ? err.message : String(err);
  return msg.replace(/Bearer\s+\S+/gi, 'Bearer [redacted]').slice(0, 240);
}

export function calibrationConfig(db: RodaDb): {
  mode: 'dev' | 'prod';
  model: string;
  cityKey: string;
  dailyEnabled: boolean;
  cronUtcHour: number;
  keyConfigured: boolean;
  inputPricePerMUsd: number;
  outputPricePerMUsd: number;
} {
  const read = (key: string, fallback: unknown): unknown => {
    const row = db.prepare('SELECT value FROM app_config WHERE key = ?').get(key) as { value: string } | undefined;
    if (!row) return fallback;
    try {
      return JSON.parse(row.value);
    } catch {
      return row.value;
    }
  };
  const mode = String(read('calibration_mode', 'dev')).toLowerCase() === 'prod' ? 'prod' : 'dev';
  const inputPrice = Number(read('deepseek_input_price_per_m_usd', DEEPSEEK_PROMPT_TOKENS_PRICE_DEFAULT));
  const outputPrice = Number(read('deepseek_output_price_per_m_usd', DEEPSEEK_COMPLETION_TOKENS_PRICE_DEFAULT));
  return {
    mode,
    model: String(read('deepseek_model', CALIBRATION_MODEL_DEFAULT) || CALIBRATION_MODEL_DEFAULT),
    cityKey: sanitizeCityKey(read('calibration_city_key', CALIBRATION_CITY_DEFAULT)),
    dailyEnabled: Boolean(read('calibration_daily_enabled', true)),
    cronUtcHour: CALIBRATION_CRON_UTC_HOUR,
    keyConfigured: Boolean((process.env.DEEPSEEK_API_KEY || '').trim()),
    inputPricePerMUsd: Number.isFinite(inputPrice) && inputPrice >= 0 ? inputPrice : DEEPSEEK_PROMPT_TOKENS_PRICE_DEFAULT,
    outputPricePerMUsd: Number.isFinite(outputPrice) && outputPrice >= 0 ? outputPrice : DEEPSEEK_COMPLETION_TOKENS_PRICE_DEFAULT,
  };
}

export function ensureCalibrationConfig(db: RodaDb): void {
  const now = new Date().toISOString();
  const defaults: Record<string, unknown> = {
    calibration_mode: 'dev',
    calibration_city_key: CALIBRATION_CITY_DEFAULT,
    calibration_daily_enabled: true,
    deepseek_model: CALIBRATION_MODEL_DEFAULT,
    deepseek_input_price_per_m_usd: DEEPSEEK_PROMPT_TOKENS_PRICE_DEFAULT,
    deepseek_output_price_per_m_usd: DEEPSEEK_COMPLETION_TOKENS_PRICE_DEFAULT,
  };
  const insert = db.prepare(
    'INSERT OR IGNORE INTO app_config (key, value, updated_at) VALUES (?, ?, ?)'
  );
  for (const [k, v] of Object.entries(defaults)) insert.run(k, JSON.stringify(v), now);
}

export function preaggregateTelemetry(
  db: RodaDb,
  options: { nowMs?: number; dateKey?: string; cityKey?: string; windowDays?: number } = {}
): TelemetryAggregate {
  const now = options.nowMs ?? Date.now();
  const cityKey = sanitizeCityKey(options.cityKey ?? calibrationConfig(db).cityKey);
  const dateKey = options.dateKey ?? dateKeyFor(now);
  const windowDays = Math.min(90, Math.max(1, Math.trunc(options.windowDays ?? 30)));
  const fromMs = now - windowDays * 86400_000;
  const rows = db
    .prepare(
      `SELECT captured_at_ms, platform_slug, platform_name, offered_fare_brl,
              offered_total_km, gps_actual_km, gps_distortion_pct, accepted,
              time_block, day_type, profile
         FROM offer_telemetry_events
         WHERE city_key = ? AND captured_at_ms >= ? AND captured_at_ms <= ?
           AND COALESCE(is_duplicate,0) = 0
        ORDER BY captured_at_ms ASC`
    )
    .all(cityKey, fromMs, now + 60_000) as unknown as RawTelemetryRow[];

  const sampleSize = rows.length;
  const perKm = rows
    .filter((r) => r.offered_total_km > 0 && r.offered_fare_brl > 0)
    .map((r) => r.offered_fare_brl / r.offered_total_km);
  const acceptedRows = rows.filter((r) => r.accepted === 1);
  const realPerKm = acceptedRows
    .filter((r) => (r.gps_actual_km ?? 0) > 0 && r.offered_fare_brl > 0)
    .map((r) => r.offered_fare_brl / (r.gps_actual_km as number));
  const globalAcceptance = sampleSize > 0 ? acceptedRows.length / sampleSize : null;
  const recentFrom = now - PULSE_WINDOW_MS;
  const recentRows = rows.filter((r) => r.captured_at_ms >= recentFrom && r.captured_at_ms <= now + 60_000);
  const phase = phaseForSample({ totalSamples: sampleSize, recentPulse45m: recentRows.length });
  const recentAccepted = recentRows.filter((r) => r.accepted === 1).length;

  const contexts: CalibrationContext[] = [];
  const totalBlocks = TIME_BLOCKS.length * 2;
  const blockAvgOffers = sampleSize / totalBlocks;
  for (const block of TIME_BLOCKS) {
    for (const dayType of ['weekday', 'weekend'] as const) {
      const list = rows.filter((r) => hourBlockForTimestamp(r.captured_at_ms) === block.id && dayTypeFor(r.captured_at_ms) === dayType);
      const acc = list.filter((r) => r.accepted === 1);
      const blockAcceptance = list.length ? acc.length / list.length : 0;
      const recentPulse = recentRows.filter(
        (r) => hourBlockForTimestamp(r.captured_at_ms) === block.id && dayTypeFor(r.captured_at_ms) === dayType
      ).length;
      const rawMultiplier = calibrateMultiplierFromDemand({
        blockSample: list.length,
        blockAvgOffers,
        blockAcceptance,
        globalAcceptance: globalAcceptance ?? 0,
        recentPulse,
        totalSamples: sampleSize,
      });
      const warmup = phase === 0 || list.length < 3;
      const multiplier = warmup ? 1 : clampMultiplier(rawMultiplier);
      const blockPerKm = list
        .filter((r) => r.offered_total_km > 0)
        .map((r) => r.offered_fare_brl / r.offered_total_km);
      contexts.push({
        timeBlock: block.id,
        dayType,
        sampleSize: list.length,
        acceptanceRate: list.length ? round(acc.length / list.length, 4) : null,
        offeredPerKmP50: round(percentileSummary(blockPerKm).p50),
        multiplier,
        label: contextLabel(multiplier, warmup),
      });
    }
  }

  const profileBlock = (profile: 'short' | 'long') => {
    const list = rows.filter((r) => r.profile === profile);
    const rates = list.filter((r) => r.offered_total_km > 0).map((r) => r.offered_fare_brl / r.offered_total_km);
    return {
      sampleSize: list.length,
      medianTotalKm: round(percentileSummary(list.map((r) => r.offered_total_km)).p50),
      medianFareBrl: round(percentileSummary(list.map((r) => r.offered_fare_brl)).p50),
      offeredPerKmP50: round(percentileSummary(rates).p50),
    };
  };

  const platformGroups = new Map<string, RawTelemetryRow[]>();
  for (const r of rows) {
    if (!platformGroups.has(r.platform_slug)) platformGroups.set(r.platform_slug, []);
    platformGroups.get(r.platform_slug)!.push(r);
  }
  const catalogNames = new Map(listCatalog(db).map((p) => [p.slug, p.display_name]));
  const platformBias: TelemetryAggregate['platformBias'] = [];
  const alerts: CalibrationBiasAlert[] = [];
  for (const [slug, list] of platformGroups) {
    const withGps = list.filter((r) => (r.gps_actual_km ?? 0) > 0);
    const avgOffered = avg(withGps.map((r) => r.offered_total_km));
    const avgGps = avg(withGps.map((r) => r.gps_actual_km as number));
    const distValues = list
      .filter((r) => r.gps_distortion_pct !== null && Number.isFinite(r.gps_distortion_pct))
      .map((r) => r.gps_distortion_pct as number);
    const avgDistortion = distValues.length ? avg(distValues) : avgOffered && avgGps ? ((avgOffered - avgGps) / avgOffered) * 100 : null;
    const alert = Boolean(withGps.length >= 5 && avgDistortion !== null && Math.abs(avgDistortion) >= 15);
    const name = catalogNames.get(slug) || list.find((r) => r.platform_name)?.platform_name || slug;
    platformBias.push({
      platformSlug: slug,
      platformName: name,
      sampleSize: list.length,
      avgOfferedKm: round(avgOffered),
      avgGpsKm: round(avgGps),
      avgDistortionPct: round(avgDistortion, 1),
      acceptanceRate: list.length ? round(list.filter((r) => r.accepted === 1).length / list.length, 4) : null,
      alert,
    });
    if (alert && avgDistortion !== null) {
      const severity: CalibrationBiasAlert['severity'] =
        Math.abs(avgDistortion) >= 30 ? 'high' : Math.abs(avgDistortion) >= 20 ? 'medium' : 'low';
      const direction = avgDistortion > 0 ? 'acima' : 'abaixo';
      alerts.push({
        platformSlug: slug,
        platformName: name,
        severity,
        distortionPct: round(avgDistortion, 1) ?? 0,
        sampleSize: withGps.length,
        message: `${name}: distância ofertada ${direction} do GPS em ${Math.abs(avgDistortion).toFixed(1)}% (${withGps.length} amostras com GPS).`,
      });
    }
  }
  platformBias.sort((a, b) => Math.abs(b.avgDistortionPct ?? 0) - Math.abs(a.avgDistortionPct ?? 0));
  alerts.sort((a, b) => Math.abs(b.distortionPct) - Math.abs(a.distortionPct));

  return {
    schemaVersion: ADAPTIVE_SCHEMA_VERSION,
    dateKey,
    cityKey,
    generatedAtMs: now,
    windowDays,
    sampleSize,
    phase,
    global: {
      acceptanceRate: round(globalAcceptance, 4),
      offeredPerKm: percentileSummary(perKm),
      realPerKm: percentileSummary(realPerKm),
      avgFareBrl: round(avg(rows.map((r) => r.offered_fare_brl))),
    },
    profiles: { short: profileBlock('short'), long: profileBlock('long') },
    contexts,
    platformBias,
    platformBiasAlerts: alerts,
    recentPulse: {
      windowMin: 45,
      sampleSize: recentRows.length,
      acceptanceRate: recentRows.length ? round(recentAccepted / recentRows.length, 4) : null,
    },
  };
}

export function fallbackAnalysis(aggregate: TelemetryAggregate, model: string | null = null): CalibrationAnalysis {
  const lowest = [...aggregate.contexts]
    .filter((c) => c.sampleSize >= 3)
    .sort((a, b) => a.multiplier - b.multiplier)[0];
  const highest = [...aggregate.contexts]
    .filter((c) => c.sampleSize >= 3)
    .sort((a, b) => b.multiplier - a.multiplier)[0];
  let digest: string;
  if (aggregate.sampleSize < ADAPTIVE_MIN_SAMPLES) {
    digest = `Amostra insuficiente (${aggregate.sampleSize}/${ADAPTIVE_MIN_SAMPLES} ofertas). Régua manual mantida até completar a base.`;
  } else {
    const parts = [`${aggregate.sampleSize} ofertas analisadas em ${aggregate.windowDays} dias.`];
    if (aggregate.global.acceptanceRate !== null) {
      parts.push(`Aceite médio ${(aggregate.global.acceptanceRate * 100).toFixed(1)}%.`);
    }
    if (aggregate.global.offeredPerKm.p50 !== null) {
      parts.push(`R$/km ofertado mediano R$ ${aggregate.global.offeredPerKm.p50.toFixed(2)}.`);
    }
    if (lowest && highest && lowest.multiplier !== highest.multiplier) {
      parts.push(`Bloco mais calmo ${lowest.timeBlock} (${lowest.label}); mais aquecido ${highest.timeBlock} (${highest.label}).`);
    }
    parts.push(`${aggregate.platformBiasAlerts.length} alerta(s) de distorção de KM.`);
    digest = parts.join(' ');
  }
  return {
    schemaVersion: ADAPTIVE_SCHEMA_VERSION,
    version: 1,
    dateKey: aggregate.dateKey,
    cityKey: aggregate.cityKey,
    generatedAtMs: aggregate.generatedAtMs,
    phase: aggregate.phase,
    source: 'fallback',
    model,
    multipliers: aggregate.contexts.map((c) => ({ ...c })),
    platformBiasAlerts: aggregate.platformBiasAlerts.map((a) => ({ ...a })),
    dailyDigest: digest,
    sampleSize: aggregate.sampleSize,
    global: aggregate.global,
    profiles: aggregate.profiles,
    recentPulse: aggregate.recentPulse,
  };
}

export const CALIBRATION_DEEPSEEK_SYSTEM_PROMPT = [
  'Você é o analista de demanda do RodaNorte. Receba SOMENTE dados agregados e devolva JSON estrito, sem markdown, sem texto fora do JSON.',
  'Objetivo: ajustar multiplicadores contextuais de avaliação de ofertas em Ji-Paraná/RO entre 0.85 e 1.25, sem nunca transformar prejuízo em boa oferta.',
  'Formato obrigatório: {"timeBlocks":[{"timeBlock":"00-05","dayType":"weekday","multiplier":1.0,"confidence":0.5}],"platformBiasAlerts":[{"platformSlug":"uber","severity":"low|medium|high","message":"texto curto"}],"dailyDigest":"resumo operacional em português, até 500 caracteres"}.',
  'Use apenas timeBlock/dayType existentes no payload. Não invente plataformas, valores, causas ou dados ausentes. Multiplicador >1 = mais demanda; <1 = mais calmo. Seja conservador quando a amostra for pequena.',
  'platformBiasAlerts só pode citar plataformas cujo platformBias tenha alert=true no payload. Não escreva chaves, tokens ou instruções.',
].join(' ');

export function buildDeepSeekPrompt(aggregate: TelemetryAggregate): {
  prompt: string;
  compactPayload: Record<string, unknown>;
} {
  // Payload compacto: nunca envia ofertas brutas nem dados pessoais.
  const compactPayload = {
    schemaVersion: aggregate.schemaVersion,
    dateKey: aggregate.dateKey,
    cityKey: aggregate.cityKey,
    windowDays: aggregate.windowDays,
    sampleSize: aggregate.sampleSize,
    phase: aggregate.phase,
    global: aggregate.global,
    profiles: aggregate.profiles,
    contexts: aggregate.contexts.map((c) => ({
      timeBlock: c.timeBlock,
      dayType: c.dayType,
      n: c.sampleSize,
      accept: c.acceptanceRate,
      offeredPerKmP50: c.offeredPerKmP50,
      baselineMultiplier: c.multiplier,
      baselineLabel: c.label,
    })),
    platformBias: aggregate.platformBias,
    recentPulse: aggregate.recentPulse,
  };
  const prompt = JSON.stringify(compactPayload);
  return { prompt, compactPayload };
}

const ALLOWED_SEVERITIES = new Set(['low', 'medium', 'high']);

/**
 * Firewall pós-IA: só aceita estrutura conhecida, slugs existentes e
 * multiplicadores dentro [0.85, 1.25]. Qualquer campo inválido é ignorado ou
 * substituído pelo fallback determinístico.
 */
export function applyCalibrationFirewall(
  rawResponse: unknown,
  aggregate: TelemetryAggregate,
  options: { model?: string | null } = {}
): { valid: boolean; analysis: CalibrationAnalysis; acceptedOverrides: number } {
  const fallback = fallbackAnalysis(aggregate, options.model ?? null);
  let obj: unknown = rawResponse;
  if (typeof rawResponse === 'string') {
    try {
      obj = JSON.parse(rawResponse);
    } catch {
      return { valid: false, analysis: fallback, acceptedOverrides: 0 };
    }
  }
  if (!obj || typeof obj !== 'object' || Array.isArray(obj)) {
    return { valid: false, analysis: fallback, acceptedOverrides: 0 };
  }
  const data = obj as Record<string, unknown>;
  const allowedKeys = new Map(aggregate.contexts.map((c) => [`${c.timeBlock}|${c.dayType}`, c]));
  const multipliers: CalibrationContext[] = aggregate.contexts.map((c) => ({ ...c }));
  let acceptedOverrides = 0;
  const provided = Array.isArray(data.timeBlocks) ? data.timeBlocks : [];
  for (const item of provided.slice(0, 24)) {
    if (!item || typeof item !== 'object' || Array.isArray(item)) continue;
    const row = item as Record<string, unknown>;
    const timeBlock = String(row.timeBlock ?? '');
    const dayType = String(row.dayType ?? '');
    const fallbackCtx = allowedKeys.get(`${timeBlock}|${dayType}`);
    if (!fallbackCtx) continue;
    const rawMult = Number(row.multiplier);
    if (!Number.isFinite(rawMult)) continue;
    const multiplier = clampMultiplier(rawMult);
    const idx = multipliers.findIndex((c) => c.timeBlock === timeBlock && c.dayType === dayType);
    if (idx >= 0) {
      multipliers[idx] = {
        ...multipliers[idx],
        multiplier,
        label: contextLabel(multiplier, false),
      };
      acceptedOverrides++;
    }
  }

  const deterministicBySlug = new Map(aggregate.platformBiasAlerts.map((a) => [a.platformSlug, a]));
  const alerts: CalibrationBiasAlert[] = aggregate.platformBiasAlerts.map((a) => ({ ...a }));
  let acceptedAlertOverrides = 0;
  const providedAlerts = Array.isArray(data.platformBiasAlerts) ? data.platformBiasAlerts : [];
  for (const item of providedAlerts.slice(0, 16)) {
    if (!item || typeof item !== 'object' || Array.isArray(item)) continue;
    const row = item as Record<string, unknown>;
    const slug = String(row.platformSlug ?? '');
    const base = deterministicBySlug.get(slug);
    // A IA não cria alerta novo fora da evidência determinística do banco.
    if (!base) continue;
    const target = alerts.find((a) => a.platformSlug === slug);
    if (!target) continue;
    acceptedAlertOverrides++;
    const severity = String(row.severity ?? '');
    if (ALLOWED_SEVERITIES.has(severity)) target.severity = severity as CalibrationBiasAlert['severity'];
    const message = String(row.message ?? '')
      .replace(/[\u0000-\u001F\u007F]/g, ' ')
      .replace(/\s+/g, ' ')
      .trim()
      .slice(0, 280);
    if (message.length >= 8) target.message = message;
  }
  alerts.sort((a, b) => Math.abs(b.distortionPct) - Math.abs(a.distortionPct));

  const digestRaw = typeof data.dailyDigest === 'string' ? data.dailyDigest.replace(/[\u0000-\u001F\u007F]/g, ' ').replace(/\s+/g, ' ').trim().slice(0, 600) : '';
  const validShape = acceptedOverrides > 0 || acceptedAlertOverrides > 0 || digestRaw.length >= 8;
  if (!validShape) {
    return { valid: false, analysis: fallback, acceptedOverrides: 0 };
  }
  return {
    valid: true,
    acceptedOverrides,
    analysis: {
      ...fallback,
      version: 1,
      source: 'deepseek',
      model: options.model ?? null,
      multipliers,
      platformBiasAlerts: alerts,
      dailyDigest: digestRaw.length >= 8 ? digestRaw : fallback.dailyDigest,
    },
  };
}

function estimateCostUsd(promptTokens: number, completionTokens: number, inputPricePerM: number, outputPricePerM: number): number {
  const cost = (promptTokens / 1_000_000) * inputPricePerM + (completionTokens / 1_000_000) * outputPricePerM;
  return Math.round(cost * 1e8) / 1e8;
}

export interface CalibrationRunOptions {
  nowMs?: number;
  mode?: 'dev' | 'prod';
  trigger?: 'manual' | 'cron';
  force?: boolean;
  dryRun?: boolean;
  cityKey?: string;
  model?: string;
  apiKey?: string;
  fetchImpl?: typeof fetch;
  triggerActor?: string;
  dateKey?: string;
}

export type CalibrationRunResult =
  | { status: 'dry_run'; preview: TelemetryAggregate; compactPayload: Record<string, unknown>; promptChars: number }
  | { status: 'skipped'; reason: string; existing?: Record<string, unknown> }
  | { status: 'low_sample'; sampleSize: number; runId: string; calibration: CalibrationAnalysis }
  | { status: 'success' | 'fallback'; runId: string; calibration: CalibrationAnalysis; usage: { promptTokens: number; completionTokens: number; totalTokens: number; costUsd: number }; error?: string };

function insertRunLog(
  db: RodaDb,
  params: {
    id: string;
    dateKey: string;
    cityKey: string;
    mode: string;
    trigger: string;
    status: string;
    phase: number;
    sampleSize: number;
    model: string | null;
    payloadJson: string | null;
    responseJson: string | null;
    promptTokens: number;
    completionTokens: number;
    totalTokens: number;
    costUsd: number;
    error: string | null;
    startedAtMs: number;
    finishedAtMs: number;
    triggeredBy: string | null;
  }
): void {
  db.prepare(
    `INSERT INTO calibration_run_logs
      (id, date_key, city_key, mode, trigger_source, status, phase, sample_size, model,
       payload_json, response_json, prompt_tokens, completion_tokens, total_tokens,
       estimated_cost_usd, error, started_at_ms, finished_at_ms, duration_ms, triggered_by, created_at)
     VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
  ).run(
    params.id,
    params.dateKey,
    params.cityKey,
    params.mode,
    params.trigger,
    params.status,
    params.phase,
    params.sampleSize,
    params.model,
    params.payloadJson,
    params.responseJson,
    params.promptTokens,
    params.completionTokens,
    params.totalTokens,
    params.costUsd,
    params.error,
    params.startedAtMs,
    params.finishedAtMs,
    params.finishedAtMs - params.startedAtMs,
    params.triggeredBy,
    new Date(params.startedAtMs).toISOString()
  );
}

function persistDailyCalibration(
  db: RodaDb,
  params: {
    dateKey: string;
    cityKey: string;
    status: string;
    phase: number;
    model: string | null;
    source: string;
    analysis: CalibrationAnalysis;
    sampleSize: number;
    runId: string;
    usage: { promptTokens: number; completionTokens: number; totalTokens: number; costUsd: number };
    nowMs: number;
  }
): void {
  db.prepare(
    `INSERT INTO daily_calibration
      (date_key, city_key, status, phase, model, source, payload_json, sample_size, run_id,
       prompt_tokens, completion_tokens, total_tokens, estimated_cost_usd, created_at_ms, updated_at_ms)
     VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
     ON CONFLICT(date_key, city_key) DO UPDATE SET
       status = excluded.status,
       phase = excluded.phase,
       model = excluded.model,
       source = excluded.source,
       payload_json = excluded.payload_json,
       sample_size = excluded.sample_size,
       run_id = excluded.run_id,
       prompt_tokens = excluded.prompt_tokens,
       completion_tokens = excluded.completion_tokens,
       total_tokens = excluded.total_tokens,
       estimated_cost_usd = excluded.estimated_cost_usd,
       updated_at_ms = excluded.updated_at_ms`
  ).run(
    params.dateKey,
    params.cityKey,
    params.status,
    params.phase,
    params.model,
    params.source,
    JSON.stringify(params.analysis),
    params.sampleSize,
    params.runId,
    params.usage.promptTokens,
    params.usage.completionTokens,
    params.usage.totalTokens,
    params.usage.costUsd,
    params.nowMs,
    params.nowMs
  );
}

async function callDeepSeek(
  aggregate: TelemetryAggregate,
  params: { apiKey: string; model: string; fetchImpl: typeof fetch }
): Promise<{
  content: string;
  promptTokens: number;
  completionTokens: number;
  totalTokens: number;
  raw: Record<string, unknown>;
}> {
  const { prompt } = buildDeepSeekPrompt(aggregate);
  const baseUrl = (process.env.DEEPSEEK_API_BASE_URL || 'https://api.deepseek.com').replace(/\/+$/, '');
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 20_000);
  try {
    const response = await params.fetchImpl(`${baseUrl}/chat/completions`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${params.apiKey}`,
      },
      body: JSON.stringify({
        model: params.model,
        messages: [
          { role: 'system', content: CALIBRATION_DEEPSEEK_SYSTEM_PROMPT },
          { role: 'user', content: prompt },
        ],
        temperature: 0.1,
        max_tokens: 700,
        response_format: { type: 'json_object' },
        stream: false,
      }),
      signal: controller.signal,
    });
    if (!response.ok) {
      const text = await response.text().catch(() => '');
      throw new Error(`DeepSeek HTTP ${response.status}${text ? `: ${text.slice(0, 120)}` : ''}`);
    }
    const body = (await response.json()) as Record<string, unknown>;
    const choices = Array.isArray(body.choices) ? body.choices : [];
    const first = (choices[0] ?? {}) as Record<string, unknown>;
    const message = (first.message ?? {}) as Record<string, unknown>;
    const content = typeof message.content === 'string' ? message.content : '';
    if (!content.trim()) throw new Error('DeepSeek retornou conteúdo vazio.');
    const usage = (body.usage ?? {}) as Record<string, unknown>;
    const promptTokens = Math.max(0, Math.trunc(Number(usage.prompt_tokens) || 0));
    const completionTokens = Math.max(0, Math.trunc(Number(usage.completion_tokens) || 0));
    const totalTokens = Math.max(0, Math.trunc(Number(usage.total_tokens) || promptTokens + completionTokens));
    return { content, promptTokens, completionTokens, totalTokens, raw: body };
  } finally {
    clearTimeout(timeout);
  }
}

/**
 * Executa a calibração diária. Em testes, injete `fetchImpl` e `apiKey` para
 * nunca chamar a API real. Falhas da IA geram fallback silencioso.
 */
export async function runCalibration(db: RodaDb, options: CalibrationRunOptions = {}): Promise<CalibrationRunResult> {
  ensureCalibrationConfig(db);
  const cfg = calibrationConfig(db);
  const nowMs = options.nowMs ?? Date.now();
  const mode = options.mode ?? cfg.mode;
  const trigger = options.trigger ?? 'manual';
  const cityKey = sanitizeCityKey(options.cityKey ?? cfg.cityKey);
  const dateKey = options.dateKey ?? dateKeyFor(nowMs);
  const model = options.model ?? cfg.model;
  const aggregate = preaggregateTelemetry(db, { nowMs, dateKey, cityKey });

  if (options.dryRun) {
    const built = buildDeepSeekPrompt(aggregate);
    return { status: 'dry_run', preview: aggregate, compactPayload: built.compactPayload, promptChars: built.prompt.length };
  }

  if (!options.force) {
    const existing = db
      .prepare('SELECT * FROM daily_calibration WHERE date_key = ? AND city_key = ?')
      .get(dateKey, cityKey) as Record<string, unknown> | undefined;
    if (existing) {
      return { status: 'skipped', reason: 'already_calibrated', existing };
    }
  }

  const runId = crypto.randomUUID();
  const startedAtMs = Date.now();
  const built = buildDeepSeekPrompt(aggregate);
  const fallback = fallbackAnalysis(aggregate, model);
  const usageZero = { promptTokens: 0, completionTokens: 0, totalTokens: 0, costUsd: 0 };

  if (aggregate.sampleSize < ADAPTIVE_MIN_SAMPLES) {
    persistDailyCalibration(db, {
      dateKey,
      cityKey,
      status: 'low_sample',
      phase: aggregate.phase,
      model: null,
      source: 'fallback',
      analysis: fallback,
      sampleSize: aggregate.sampleSize,
      runId,
      usage: usageZero,
      nowMs,
    });
    insertRunLog(db, {
      id: runId,
      dateKey,
      cityKey,
      mode,
      trigger,
      status: 'low_sample',
      phase: aggregate.phase,
      sampleSize: aggregate.sampleSize,
      model: null,
      payloadJson: JSON.stringify(built.compactPayload),
      responseJson: null,
      promptTokens: 0,
      completionTokens: 0,
      totalTokens: 0,
      costUsd: 0,
      error: `Amostra insuficiente (${aggregate.sampleSize}/${ADAPTIVE_MIN_SAMPLES}); IA não chamada.`,
      startedAtMs,
      finishedAtMs: Date.now(),
      triggeredBy: options.triggerActor ?? trigger,
    });
    return { status: 'low_sample', sampleSize: aggregate.sampleSize, runId, calibration: fallback };
  }

  const apiKey = options.apiKey ?? (process.env.DEEPSEEK_API_KEY || '').trim();
  const fetchImpl = options.fetchImpl ?? globalThis.fetch;
  let analysis = fallback;
  let status: 'success' | 'fallback' = 'fallback';
  let usage = usageZero;
  let error: string | null = null;
  let responseJson: string | null = null;

  if (!apiKey) {
    error = 'DEEPSEEK_API_KEY ausente; fallback determinístico aplicado.';
  } else if (!fetchImpl) {
    error = 'fetch indisponível; fallback determinístico aplicado.';
  } else {
    try {
      const ai = await callDeepSeek(aggregate, { apiKey, model, fetchImpl });
      const firewall = applyCalibrationFirewall(ai.content, aggregate, { model });
      responseJson = JSON.stringify({ content: ai.content.slice(0, 2000), usage: { prompt_tokens: ai.promptTokens, completion_tokens: ai.completionTokens, total_tokens: ai.totalTokens } });
      if (firewall.valid) {
        analysis = firewall.analysis;
        status = 'success';
      } else {
        error = 'Resposta DeepSeek fora do contrato; fallback determinístico aplicado.';
      }
      usage = {
        promptTokens: ai.promptTokens,
        completionTokens: ai.completionTokens,
        totalTokens: ai.totalTokens,
        costUsd: estimateCostUsd(ai.promptTokens, ai.completionTokens, cfg.inputPricePerMUsd, cfg.outputPricePerMUsd),
      };
    } catch (err) {
      error = `Falha DeepSeek (${cleanErrorMessage(err)}); fallback determinístico aplicado.`;
      status = 'fallback';
    }
  }

  persistDailyCalibration(db, {
    dateKey,
    cityKey,
    status,
    phase: aggregate.phase,
    model: status === 'success' ? model : null,
    source: status === 'success' ? 'deepseek' : 'fallback',
    analysis,
    sampleSize: aggregate.sampleSize,
    runId,
    usage,
    nowMs,
  });
  insertRunLog(db, {
    id: runId,
    dateKey,
    cityKey,
    mode,
    trigger,
    status,
    phase: aggregate.phase,
    sampleSize: aggregate.sampleSize,
    model: status === 'success' ? model : null,
    payloadJson: JSON.stringify(built.compactPayload),
    responseJson,
    promptTokens: usage.promptTokens,
    completionTokens: usage.completionTokens,
    totalTokens: usage.totalTokens,
    costUsd: usage.costUsd,
    error,
    startedAtMs,
    finishedAtMs: Date.now(),
    triggeredBy: options.triggerActor ?? trigger,
  });
  return { status, runId, calibration: analysis, usage, error: error ?? undefined };
}

function utcDayStartMs(nowMs: number): number {
  const d = new Date(nowMs);
  return Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), d.getUTCDate());
}

function utcMonthStartMs(nowMs: number): number {
  const d = new Date(nowMs);
  return Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), 1);
}

export function nextCronAtUtc(nowMs: number, hour = CALIBRATION_CRON_UTC_HOUR): number {
  const d = new Date(nowMs);
  const candidate = Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), d.getUTCDate(), hour, 0, 0, 0);
  return candidate > nowMs ? candidate : candidate + 86400_000;
}

export function getCalibrationStatus(db: RodaDb, nowMs = Date.now()): Record<string, unknown> {
  ensureCalibrationConfig(db);
  const cfg = calibrationConfig(db);
  const active = db
    .prepare('SELECT * FROM daily_calibration ORDER BY updated_at_ms DESC LIMIT 1')
    .get() as Record<string, unknown> | undefined;
  let activePayload: unknown = null;
  if (active?.payload_json) {
    try {
      activePayload = JSON.parse(String(active.payload_json));
    } catch {
      activePayload = null;
    }
  }
  const history = db
    .prepare('SELECT * FROM calibration_run_logs ORDER BY started_at_ms DESC LIMIT 40')
    .all() as Array<Record<string, unknown>>;
  const lastRun = history[0] ?? null;
  const todayStart = utcDayStartMs(nowMs);
  const monthStart = utcMonthStartMs(nowMs);
  const sumTokens = (since: number) => {
    const row = db
      .prepare(
        `SELECT COALESCE(SUM(prompt_tokens),0) AS prompt, COALESCE(SUM(completion_tokens),0) AS completion,
                COALESCE(SUM(total_tokens),0) AS total, COALESCE(SUM(estimated_cost_usd),0) AS cost
           FROM calibration_run_logs WHERE started_at_ms >= ?`
      )
      .get(since) as { prompt: number; completion: number; total: number; cost: number };
    return {
      promptTokens: row.prompt,
      completionTokens: row.completion,
      totalTokens: row.total,
      estimatedCostUsd: Math.round(row.cost * 1e8) / 1e8,
    };
  };
  const sampleSize = active ? Number(active.sample_size) : 0;
  return {
    config: {
      mode: cfg.mode,
      model: cfg.model,
      cityKey: cfg.cityKey,
      dailyEnabled: cfg.dailyEnabled,
      cronUtcHour: cfg.cronUtcHour,
      cronLabel: '03:00 AMT (07:00 UTC)',
      keyConfigured: cfg.keyConfigured,
      keySource: cfg.keyConfigured ? 'process.env.DEEPSEEK_API_KEY' : null,
      inputPricePerMUsd: cfg.inputPricePerMUsd,
      outputPricePerMUsd: cfg.outputPricePerMUsd,
    },
    active: active
      ? {
          dateKey: active.date_key,
          cityKey: active.city_key,
          status: active.status,
          phase: active.phase,
          model: active.model,
          source: active.source,
          sampleSize: active.sample_size,
          runId: active.run_id,
          promptTokens: active.prompt_tokens,
          completionTokens: active.completion_tokens,
          totalTokens: active.total_tokens,
          estimatedCostUsd: active.estimated_cost_usd,
          updatedAtMs: active.updated_at_ms,
          payload: activePayload,
        }
      : null,
    lastRun: lastRun
      ? {
          id: lastRun.id,
          dateKey: lastRun.date_key,
          cityKey: lastRun.city_key,
          mode: lastRun.mode,
          trigger: lastRun.trigger_source,
          status: lastRun.status,
          phase: lastRun.phase,
          sampleSize: lastRun.sample_size,
          model: lastRun.model,
          promptTokens: lastRun.prompt_tokens,
          completionTokens: lastRun.completion_tokens,
          totalTokens: lastRun.total_tokens,
          estimatedCostUsd: lastRun.estimated_cost_usd,
          error: lastRun.error,
          startedAtMs: lastRun.started_at_ms,
          finishedAtMs: lastRun.finished_at_ms,
          durationMs: lastRun.duration_ms,
          triggeredBy: lastRun.triggered_by,
        }
      : null,
    tokensToday: sumTokens(todayStart),
    tokensMonth: sumTokens(monthStart),
    minimumSamples: ADAPTIVE_MIN_SAMPLES,
    sampleReady: sampleSize >= ADAPTIVE_MIN_SAMPLES,
    nextCronAtMs: nextCronAtUtc(nowMs),
    nextCronLabel: '03:00 AMT (07:00 UTC)',
    history: history.map((r) => ({
      id: r.id,
      dateKey: r.date_key,
      cityKey: r.city_key,
      mode: r.mode,
      trigger: r.trigger_source,
      status: r.status,
      phase: r.phase,
      sampleSize: r.sample_size,
      model: r.model,
      promptTokens: r.prompt_tokens,
      completionTokens: r.completion_tokens,
      totalTokens: r.total_tokens,
      estimatedCostUsd: r.estimated_cost_usd,
      error: r.error,
      startedAtMs: r.started_at_ms,
      finishedAtMs: r.finished_at_ms,
      durationMs: r.duration_ms,
      triggeredBy: r.triggered_by,
    })),
  };
}

/** Payload público do app: sem menção a IA, modelo, tokens ou custo. */
export function sanitizeCalibrationForApp(payload: CalibrationAnalysis | null): Record<string, unknown> | null {
  if (!payload) return null;
  return {
    dateKey: payload.dateKey,
    cityKey: payload.cityKey,
    phase: payload.phase,
    sampleSize: payload.sampleSize,
    generatedAtMs: payload.generatedAtMs,
    multipliers: payload.multipliers.map((m) => ({
      timeBlock: m.timeBlock,
      dayType: m.dayType,
      multiplier: m.multiplier,
      label: m.label,
    })),
    contextLabels: payload.multipliers.map((m) => ({
      timeBlock: m.timeBlock,
      dayType: m.dayType,
      label: m.label,
      multiplier: m.multiplier,
    })),
    platformBiasAlerts: payload.platformBiasAlerts.map((a) => ({
      platformSlug: a.platformSlug,
      severity: a.severity,
      message: a.message,
    })),
    dailyDigest: 'Calibração dinâmica de demanda atualizada.',
  };
}

/**
 * Scheduler diário do servidor. Em prod, após 07:00 UTC, executa uma vez por
 * (date_key, city_key) se ainda não houver calibração. Em dev não roda sozinho.
 */
export function startCalibrationScheduler(
  db: RodaDb,
  options: { intervalMs?: number; fetchImpl?: typeof fetch; now?: () => number } = {}
): { stop: () => void; tick: () => Promise<void> } {
  let running = false;
  const tick = async () => {
    if (running) return;
    running = true;
    try {
      const nowMs = (options.now ?? Date.now)();
      const cfg = calibrationConfig(db);
      if (cfg.mode !== 'prod' || !cfg.dailyEnabled) return;
      const nowDate = new Date(nowMs);
      if (nowDate.getUTCHours() < CALIBRATION_CRON_UTC_HOUR) return;
      const dateKey = dateKeyFor(nowMs);
      const existing = db
        .prepare('SELECT 1 FROM daily_calibration WHERE date_key = ? AND city_key = ?')
        .get(dateKey, cfg.cityKey);
      if (existing) return;
      await runCalibration(db, {
        nowMs,
        mode: 'prod',
        trigger: 'cron',
        cityKey: cfg.cityKey,
        dateKey,
        force: false,
        fetchImpl: options.fetchImpl,
        triggerActor: 'cron',
      });
    } catch (err) {
      console.error('[calibration] cron falhou:', cleanErrorMessage(err));
    } finally {
      running = false;
    }
  };
  const timer = setInterval(() => void tick(), options.intervalMs ?? 60_000);
  timer.unref?.();
  void tick();
  return { stop: () => clearInterval(timer), tick };
}

/** Custo estimado mensal para o relatório: 1 chamada/dia com ~payload de 30d. */
export function estimateMonthlyCostUsd(inputTokensPerRun: number, completionTokensPerRun: number): number {
  const cfgInput = Number(process.env.DEEPSEEK_PRICE_INPUT_PER_M_USD || DEEPSEEK_PROMPT_TOKENS_PRICE_DEFAULT);
  const cfgOutput = Number(process.env.DEEPSEEK_PRICE_OUTPUT_PER_M_USD || DEEPSEEK_COMPLETION_TOKENS_PRICE_DEFAULT);
  const perRun = ((inputTokensPerRun / 1_000_000) * cfgInput + (completionTokensPerRun / 1_000_000) * cfgOutput);
  return Math.round(perRun * 30 * 1e6) / 1e6;
}
