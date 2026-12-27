// RodaNorte v4 — primitivas puras da avaliação adaptativa.
// Usadas pelo backend (pré-agregação/calibração) e testáveis sem rede/banco.
// O Android mantém a implementação local equivalente em AdaptiveRideScorer.kt.

export const ADAPTIVE_SCHEMA_VERSION = '1.0';
export const ADAPTIVE_MIN_SAMPLES = 20;
export const ADAPTIVE_PHASE1_MAX = 99;
export const MULTIPLIER_MIN = 0.85;
export const MULTIPLIER_MAX = 1.25;
export const ROBOT_DELAY_MIN_MS = 0;
export const ROBOT_DELAY_MAX_MS = 10_000;
export const ROBOT_JITTER_MAX_MS = 2_000;
export const PULSE_WINDOW_MS = 45 * 60 * 1000;
export const SHRINKAGE_K = 30;
export const SHORT_PROFILE_MAX_KM = 8;

export type DayType = 'weekday' | 'weekend' | 'unknown';
export type DistanceProfile = 'short' | 'long';
export type CalibrationSource = 'deepseek' | 'fallback' | 'manual';

export interface TimeBlockDef {
  id: string;
  label: string;
  startHour: number;
  endHour: number;
}

export const TIME_BLOCKS: TimeBlockDef[] = [
  { id: '00-05', label: 'Madrugada', startHour: 0, endHour: 5 },
  { id: '06-09', label: 'Manhã cedo', startHour: 6, endHour: 9 },
  { id: '10-13', label: 'Meio-dia', startHour: 10, endHour: 13 },
  { id: '14-17', label: 'Tarde', startHour: 14, endHour: 17 },
  { id: '18-21', label: 'Noite', startHour: 18, endHour: 21 },
  { id: '22-23', label: 'Fim da noite', startHour: 22, endHour: 23 },
];

export function clamp(value: number, min: number, max: number): number {
  if (!Number.isFinite(value)) return min;
  return Math.min(max, Math.max(min, value));
}

export function clampMultiplier(value: number): number {
  return Math.round(clamp(Number.isFinite(value) ? value : 1, MULTIPLIER_MIN, MULTIPLIER_MAX) * 1000) / 1000;
}

/** Percentil linear (R-7), sem mutar o array recebido. */
export function percentile(values: number[], p: number): number | null {
  const valid = values.filter((v) => Number.isFinite(v)).slice().sort((a, b) => a - b);
  if (valid.length === 0) return null;
  const q = clamp(p, 0, 1);
  const pos = (valid.length - 1) * q;
  const lo = Math.floor(pos);
  const hi = Math.ceil(pos);
  if (lo === hi) return valid[lo];
  const weight = pos - lo;
  return valid[lo] * (1 - weight) + valid[hi] * weight;
}

export function percentileSummary(values: number[]): {
  n: number;
  p25: number | null;
  p50: number | null;
  p75: number | null;
  p90: number | null;
  mean: number | null;
} {
  const valid = values.filter((v) => Number.isFinite(v));
  const mean = valid.length ? valid.reduce((a, b) => a + b, 0) / valid.length : null;
  return {
    n: valid.length,
    p25: roundOrNull(percentile(valid, 0.25)),
    p50: roundOrNull(percentile(valid, 0.5)),
    p75: roundOrNull(percentile(valid, 0.75)),
    p90: roundOrNull(percentile(valid, 0.9)),
    mean: roundOrNull(mean),
  };
}

function roundOrNull(v: number | null, decimals = 3): number | null {
  if (v === null || !Number.isFinite(v)) return null;
  const f = 10 ** decimals;
  return Math.round(v * f) / f;
}

export function hourInTimeZone(dateMs: number, timeZone = 'America/Porto_Velho'): number {
  try {
    const parts = new Intl.DateTimeFormat('en-US', {
      timeZone,
      hour: '2-digit',
      hourCycle: 'h23',
    }).formatToParts(new Date(dateMs));
    const hour = Number(parts.find((p) => p.type === 'hour')?.value);
    if (Number.isFinite(hour)) return ((hour % 24) + 24) % 24;
  } catch {
    // fallback abaixo
  }
  return new Date(dateMs).getUTCHours();
}

export function hourBlockFor(hour: number): string {
  const h = ((Math.trunc(hour) % 24) + 24) % 24;
  return TIME_BLOCKS.find((b) => h >= b.startHour && h <= b.endHour)?.id ?? '00-05';
}

export function hourBlockForTimestamp(dateMs: number, timeZone = 'America/Porto_Velho'): string {
  return hourBlockFor(hourInTimeZone(dateMs, timeZone));
}

/** Dia útil (seg-sex) ou fim de semana no fuso de Ji-Paraná (AMT, UTC-4). */
export function dayTypeFor(dateMs: number, timeZone = 'America/Porto_Velho'): DayType {
  try {
    const weekday = new Intl.DateTimeFormat('en-US', { timeZone, weekday: 'short' }).format(new Date(dateMs));
    if (/^(Sat|Sun)$/i.test(weekday)) return 'weekend';
    if (/^(Mon|Tue|Wed|Thu|Fri)$/i.test(weekday)) return 'weekday';
  } catch {
    // fallback UTC
  }
  const d = new Date(dateMs).getUTCDay();
  if (d === 0 || d === 6) return 'weekend';
  return Number.isFinite(dateMs) ? 'weekday' : 'unknown';
}

/** Data local (YYYY-MM-DD) em Ji-Paraná; usada como date_key da calibração diária. */
export function dateKeyFor(dateMs: number, timeZone = 'America/Porto_Velho'): string {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).formatToParts(new Date(dateMs));
  const get = (type: string) => parts.find((p) => p.type === type)?.value ?? '';
  const key = `${get('year')}-${get('month')}-${get('day')}`;
  if (/^\d{4}-\d{2}-\d{2}$/.test(key)) return key;
  return new Date(dateMs).toISOString().slice(0, 10);
}

export function profileForTotalKm(totalKm: number): DistanceProfile {
  return Number.isFinite(totalKm) && totalKm <= SHORT_PROFILE_MAX_KM ? 'short' : 'long';
}

export function distortionPct(offeredKm: number, gpsKm: number): number | null {
  if (!Number.isFinite(offeredKm) || !Number.isFinite(gpsKm)) return null;
  if (offeredKm <= 0 || gpsKm <= 0) return null;
  return Math.round(((offeredKm - gpsKm) / offeredKm) * 1000) / 10;
}

export function contextKey(timeBlock: string, dayType: string): string {
  return `${timeBlock}|${dayType}`;
}

/** Rótulo curto usado no app e no painel. */
export function contextLabel(multiplier: number, warmup = false): string {
  if (warmup) return 'Aquecendo';
  const value = clampMultiplier(multiplier);
  const pct = Math.round((value - 1) * 100);
  if (value <= 0.97) return `Calmo (${pct > 0 ? '+' : ''}${pct}%)`;
  if (value >= 1.03) return `Pico (${pct > 0 ? '+' : ''}${pct}%)`;
  return 'Normal';
}

export function calibrateMultiplierFromDemand(params: {
  blockSample: number;
  blockAvgOffers: number;
  blockAcceptance: number;
  globalAcceptance: number;
  recentPulse: number;
  totalSamples: number;
}): number {
  const { blockSample, blockAvgOffers, blockAcceptance, globalAcceptance, recentPulse, totalSamples } = params;
  if (totalSamples < ADAPTIVE_MIN_SAMPLES) return 1;
  const demandLift = blockAvgOffers > 0 ? (blockSample - blockAvgOffers) / Math.max(blockAvgOffers, 1) : 0;
  const acceptLift = globalAcceptance > 0 ? (blockAcceptance - globalAcceptance) / Math.max(globalAcceptance, 0.05) : 0;
  const pulseLift = recentPulse > 0 ? Math.min(0.08, recentPulse * 0.01) : 0;
  // Shrinkage: blocos com poucas amostras ficam perto de 1.0 (normal).
  const raw = 1 + 0.12 * Math.tanh(demandLift) + 0.08 * Math.tanh(acceptLift) + pulseLift;
  const weight = blockSample / (blockSample + SHRINKAGE_K);
  return clampMultiplier(1 + (raw - 1) * weight);
}

export function phaseForSample(params: { totalSamples: number; recentPulse45m: number }): 0 | 1 | 2 | 3 {
  if (params.totalSamples < ADAPTIVE_MIN_SAMPLES) return 0;
  if (params.totalSamples < 100) return 1;
  if (params.recentPulse45m >= 3) return 3;
  return 2;
}

export function phaseLabel(phase: number): string {
  return (
    {
      0: 'Fase 0 — régua manual',
      1: 'Fase 1 — percentis recentes',
      2: 'Fase 2 — blocos com shrinkage',
      3: 'Fase 3 — pulso ao vivo',
    }[phase] ?? 'Fase 0 — régua manual'
  );
}

export function sanitizeCityKey(input: unknown): string {
  const raw = String(input ?? 'ji-parana-ro')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')
    .slice(0, 64);
  return raw || 'ji-parana-ro';
}

export function sanitizePlatformSlug(input: unknown): string {
  return String(input ?? '')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .replace(/[^a-z0-9_-]+/g, '-')
    .replace(/^-+|-+$/g, '')
    .slice(0, 48);
}
