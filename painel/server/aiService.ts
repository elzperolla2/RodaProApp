import crypto from 'node:crypto';
import type { RodaDb } from './db.ts';
import { getOverview } from './telemetryStore.ts';
import { weeklyRhythm } from './telemetryStore.ts';
import { catalogMetrics, listCatalog, parsePlatformCardVariants } from './platformCatalog.ts';
import { getPlatformsCatalogVersion } from './systemConfig.ts';

export const AI_ACTION_TYPES = ['platform_detect', 'platform_analyze', 'card_update', 'driver_calibration', 'data_analysis', 'bug_triage'] as const;
export type AiActionType = (typeof AI_ACTION_TYPES)[number];

export interface AiRuntimeConfig {
  apiKey: string;
  keyConfigured: boolean;
  baseUrl: string;
  model: string;
  visionModel: string;
  maxOutputTokens: number;
  inputPricePerMUsd: number;
  outputPricePerMUsd: number;
}

function envNum(name: string, fallback: number): number {
  const n = Number(process.env[name]);
  return Number.isFinite(n) && n >= 0 ? n : fallback;
}

export function getAiRuntimeConfig(): AiRuntimeConfig {
  const apiKey = (process.env.DEEPSEEK_API_KEY || '').trim();
  const baseUrl = (process.env.DEEPSEEK_BASE_URL || process.env.DEEPSEEK_API_BASE_URL || 'https://api.deepseek.com')
    .trim()
    .replace(/\/+$/, '');
  const maxRaw = Math.trunc(envNum('DEEPSEEK_DEFAULT_MAX_TOKENS', 700));
  return {
    apiKey,
    keyConfigured: apiKey.length > 0,
    baseUrl: baseUrl || 'https://api.deepseek.com',
    model: (process.env.DEEPSEEK_MODEL || 'deepseek-chat').trim() || 'deepseek-chat',
    // Visão (print do card): a API aceita imagem via content block no modelo
    // multimodal. Pode ser sobrescrito por DEEPSEEK_VISION_MODEL.
    visionModel: (process.env.DEEPSEEK_VISION_MODEL || 'deepseek-flash').trim() || 'deepseek-flash',
    maxOutputTokens: Math.min(4000, Math.max(64, maxRaw || 700)),
    inputPricePerMUsd: envNum('DEEPSEEK_PRICE_INPUT_PER_M_USD', envNum('DEEPSEEK_INPUT_PRICE_PER_M_USD', 0.27)),
    outputPricePerMUsd: envNum('DEEPSEEK_PRICE_OUTPUT_PER_M_USD', envNum('DEEPSEEK_OUTPUT_PRICE_PER_M_USD', 1.1)),
  };
}

/** Estimativa determinística (chars/3.6) usada SÓ para a prévia; nunca é contabilizada como uso real. */
export function estimatePromptTokens(text: string): number {
  return Math.max(1, Math.ceil(String(text || '').length / 3.6));
}

export function estimateAiCostUsd(promptTokens: number, completionTokens: number, cfg: AiRuntimeConfig): number {
  const value = (promptTokens / 1_000_000) * cfg.inputPricePerMUsd + (completionTokens / 1_000_000) * cfg.outputPricePerMUsd;
  return Math.round(value * 1e8) / 1e8;
}

export interface AiUsageSummary {
  today: { requests: number; promptTokens: number; completionTokens: number; totalTokens: number; estimatedCostUsd: number };
  month: { requests: number; promptTokens: number; completionTokens: number; totalTokens: number; estimatedCostUsd: number };
  keyConfigured: boolean;
  model: string;
}

export function getAiUsageSummary(db: RodaDb, nowMs = Date.now()): AiUsageSummary {
  const todayStart = new Date(nowMs);
  todayStart.setUTCHours(0, 0, 0, 0);
  const monthStart = new Date(nowMs);
  monthStart.setUTCDate(1);
  monthStart.setUTCHours(0, 0, 0, 0);
  const aggregate = (fromIso: string) => {
    const row = db
      .prepare(
        `SELECT COUNT(*) AS requests,
                COALESCE(SUM(prompt_tokens),0) AS promptTokens,
                COALESCE(SUM(completion_tokens),0) AS completionTokens,
                COALESCE(SUM(total_tokens),0) AS totalTokens,
                COALESCE(SUM(estimated_cost),0) AS estimatedCostUsd
           FROM ai_usage_logs WHERE created_at >= ?`
      )
      .get(fromIso) as Record<string, number>;
    return {
      requests: Number(row.requests || 0),
      promptTokens: Number(row.promptTokens || 0),
      completionTokens: Number(row.completionTokens || 0),
      totalTokens: Number(row.totalTokens || 0),
      estimatedCostUsd: Number(row.estimatedCostUsd || 0),
    };
  };
  const cfg = getAiRuntimeConfig();
  return {
    today: aggregate(todayStart.toISOString()),
    month: aggregate(monthStart.toISOString()),
    keyConfigured: cfg.keyConfigured,
    model: cfg.model,
  };
}

function jsonParseObject(raw: string): Record<string, unknown> | null {
  const text = String(raw || '').trim().replace(/^```(?:json)?\s*/i, '').replace(/\s*```$/, '');
  try {
    const parsed = JSON.parse(text);
    return parsed && typeof parsed === 'object' && !Array.isArray(parsed) ? (parsed as Record<string, unknown>) : null;
  } catch {
    return null;
  }
}

export function sanitizeParserRules(input: unknown): Record<string, unknown> | null {
  if (!input || typeof input !== 'object' || Array.isArray(input)) return null;
  const raw = input as Record<string, unknown>;
  const allowed = ['version', 'offerSignals', 'fareRegex', 'acceptLabels', 'rejectLabels', 'requireAnyAcceptOrRejectLabel', 'minConfidence'];
  const out: Record<string, unknown> = {};
  for (const key of Object.keys(raw)) {
    if (!allowed.includes(key)) return null;
  }
  const strArray = (v: unknown, maxLen: number, maxItems: number): string[] | null => {
    if (v === undefined) return [];
    if (!Array.isArray(v) || v.length > maxItems) return null;
    const arr: string[] = [];
    for (const item of v) {
      if (typeof item !== 'string') return null;
      const s = item.trim();
      if (!s || s.length > maxLen) return null;
      arr.push(s);
    }
    return arr;
  };
  const offerSignals = strArray(raw.offerSignals, 80, 20);
  const acceptLabels = strArray(raw.acceptLabels, 60, 20);
  const rejectLabels = strArray(raw.rejectLabels, 60, 20);
  if (!offerSignals || !acceptLabels || !rejectLabels) return null;
  out.version = Number.isFinite(Number(raw.version)) ? Math.max(1, Math.trunc(Number(raw.version))) : 1;
  out.offerSignals = offerSignals;
  out.acceptLabels = acceptLabels;
  out.rejectLabels = rejectLabels;
  if (raw.fareRegex !== undefined) {
    if (typeof raw.fareRegex !== 'string' || raw.fareRegex.length < 2 || raw.fareRegex.length > 180) return null;
    try {
      new RegExp(raw.fareRegex);
    } catch {
      return null;
    }
    out.fareRegex = raw.fareRegex;
  }
  out.requireAnyAcceptOrRejectLabel = raw.requireAnyAcceptOrRejectLabel !== false;
  const minConfidence = raw.minConfidence === undefined ? 0.6 : Number(raw.minConfidence);
  if (!Number.isFinite(minConfidence) || minConfidence < 0 || minConfidence > 1) return null;
  out.minConfidence = minConfidence;
  return out;
}

export interface PlatformAnalysis {
  is_rideshare_platform: boolean;
  confidence: number;
  reasoning: string;
  suggested_display_name: string;
  suggested_color: string;
  parser_rules_json: Record<string, unknown>;
  recommended_action: 'approve' | 'ignore';
}

export interface CardUpdateAnalysis {
  same_platform: boolean;
  confidence: number;
  reasoning: string;
  variant_label: string;
  city_hint: string;
  parser_rules_json: Record<string, unknown>;
  recommended_action: 'add_variant' | 'replace_primary' | 'ignore';
}

export interface DriverCalibrationAnalysis {
  summary: string;
  recommended_mode: 'MANUAL' | 'HYBRID' | 'LEARNING';
  reasoning: string;
  confidence: number;
  suggested_target_per_km_brl: number;
  suggested_target_per_hour_brl: number;
  suggested_min_profit_per_ride_brl: number;
}

export interface DataAnalysis {
  resumoExecutivo: string;
  pontosDeAtencao: string[];
  sugestoesAcionaveis: string[];
}

export interface BugTriageAnalysis {
  resumoExecutivo: string;
  causaProvavel: string;
  pontosDeAtencao: string[];
  sugestoesAcionaveis: string[];
}

export type AiActionResult = PlatformAnalysis | CardUpdateAnalysis | DriverCalibrationAnalysis | DataAnalysis | BugTriageAnalysis;

function cleanText(value: unknown, max = 4000): string | null {
  if (typeof value !== 'string') return null;
  const s = value.trim();
  if (!s || s.length > max) return null;
  return s;
}

function cleanStringList(value: unknown, maxItems = 12, maxLen = 500): string[] | null {
  if (!Array.isArray(value) || value.length > maxItems) return null;
  const out: string[] = [];
  for (const item of value) {
    if (typeof item !== 'string') return null;
    const s = item.trim();
    if (!s || s.length > maxLen) return null;
    out.push(s);
  }
  return out;
}

export function validatePlatformAnalysis(raw: Record<string, unknown>): { ok: true; value: PlatformAnalysis } | { ok: false; error: string } {
  if (typeof raw.is_rideshare_platform !== 'boolean') return { ok: false, error: 'is_rideshare_platform deve ser booleano.' };
  const confidence = Number(raw.confidence);
  if (!Number.isFinite(confidence) || confidence < 0 || confidence > 1) return { ok: false, error: 'confidence deve estar entre 0 e 1.' };
  const reasoning = cleanText(raw.reasoning, 2000);
  if (!reasoning) return { ok: false, error: 'reasoning ausente ou longo demais.' };
  const name = cleanText(raw.suggested_display_name, 80);
  if (!name || name.length < 2) return { ok: false, error: 'suggested_display_name inválido.' };
  const color = typeof raw.suggested_color === 'string' ? raw.suggested_color.trim() : '';
  if (!/^#[0-9a-fA-F]{6}$/.test(color)) return { ok: false, error: 'suggested_color deve ser #RRGGBB.' };
  const parser = sanitizeParserRules(raw.parser_rules_json);
  if (!parser) return { ok: false, error: 'parser_rules_json inválido ou fora das regras declarativas permitidas.' };
  if (raw.recommended_action !== 'approve' && raw.recommended_action !== 'ignore') {
    return { ok: false, error: 'recommended_action deve ser approve ou ignore.' };
  }
  return {
    ok: true,
    value: {
      is_rideshare_platform: raw.is_rideshare_platform,
      confidence: Math.round(confidence * 1000) / 1000,
      reasoning,
      suggested_display_name: name,
      suggested_color: color.toUpperCase(),
      parser_rules_json: parser,
      recommended_action: raw.recommended_action,
    },
  };
}

export function validateDataAnalysis(raw: Record<string, unknown>): { ok: true; value: DataAnalysis } | { ok: false; error: string } {
  const summary = cleanText(raw.resumoExecutivo, 2400);
  const points = cleanStringList(raw.pontosDeAtencao);
  const suggestions = cleanStringList(raw.sugestoesAcionaveis);
  if (!summary || !points || !suggestions) return { ok: false, error: 'Estrutura data_analysis inválida (resumoExecutivo, pontosDeAtencao, sugestoesAcionaveis).' };
  return { ok: true, value: { resumoExecutivo: summary, pontosDeAtencao: points, sugestoesAcionaveis: suggestions } };
}

export function validateCardUpdateAnalysis(raw: Record<string, unknown>): { ok: true; value: CardUpdateAnalysis } | { ok: false; error: string } {
  if (typeof raw.same_platform !== 'boolean') return { ok: false, error: 'same_platform deve ser booleano.' };
  const confidence = Number(raw.confidence);
  if (!Number.isFinite(confidence) || confidence < 0 || confidence > 1) return { ok: false, error: 'confidence deve estar entre 0 e 1.' };
  const reasoning = cleanText(raw.reasoning, 2400);
  if (!reasoning) return { ok: false, error: 'reasoning ausente ou longo demais.' };
  const variantLabel = cleanText(raw.variant_label, 80);
  if (!variantLabel) return { ok: false, error: 'variant_label inválido.' };
  const cityHint = cleanText(raw.city_hint, 80) || '';
  const parser = sanitizeParserRules(raw.parser_rules_json);
  if (!parser) return { ok: false, error: 'parser_rules_json inválido ou fora das regras declarativas permitidas.' };
  if (raw.recommended_action !== 'add_variant' && raw.recommended_action !== 'replace_primary' && raw.recommended_action !== 'ignore') {
    return { ok: false, error: 'recommended_action deve ser add_variant, replace_primary ou ignore.' };
  }
  return {
    ok: true,
    value: {
      same_platform: raw.same_platform,
      confidence: Math.round(confidence * 1000) / 1000,
      reasoning,
      variant_label: variantLabel,
      city_hint: cityHint,
      parser_rules_json: parser,
      recommended_action: raw.recommended_action,
    },
  };
}

export function validateBugTriage(raw: Record<string, unknown>): { ok: true; value: BugTriageAnalysis } | { ok: false; error: string } {
  const summary = cleanText(raw.resumoExecutivo, 2400);
  const cause = cleanText(raw.causaProvavel, 1200);
  const points = cleanStringList(raw.pontosDeAtencao);
  const suggestions = cleanStringList(raw.sugestoesAcionaveis);
  if (!summary || !cause || !points || !suggestions) return { ok: false, error: 'Estrutura bug_triage inválida.' };
  return { ok: true, value: { resumoExecutivo: summary, causaProvavel: cause, pontosDeAtencao: points, sugestoesAcionaveis: suggestions } };
}

export function validateDriverCalibration(raw: Record<string, unknown>): { ok: true; value: DriverCalibrationAnalysis } | { ok: false; error: string } {
  const summary = cleanText(raw.summary, 1400);
  const reasoning = cleanText(raw.reasoning, 2400);
  const mode = String(raw.recommended_mode ?? '').trim().toUpperCase();
  if (!summary || !reasoning || !['MANUAL', 'HYBRID', 'LEARNING'].includes(mode)) {
    return { ok: false, error: 'Estrutura driver_calibration inválida.' };
  }
  const confidence = Number(raw.confidence);
  const perKm = Number(raw.suggested_target_per_km_brl);
  const perHour = Number(raw.suggested_target_per_hour_brl);
  const minProfit = Number(raw.suggested_min_profit_per_ride_brl);
  if (!Number.isFinite(confidence) || confidence < 0 || confidence > 1) return { ok: false, error: 'confidence fora de 0..1.' };
  if (!Number.isFinite(perKm) || perKm < 0.5 || perKm > 20) return { ok: false, error: 'suggested_target_per_km_brl fora da faixa segura.' };
  if (!Number.isFinite(perHour) || perHour < 5 || perHour > 500) return { ok: false, error: 'suggested_target_per_hour_brl fora da faixa segura.' };
  if (!Number.isFinite(minProfit) || minProfit < 0 || minProfit > 200) return { ok: false, error: 'suggested_min_profit_per_ride_brl fora da faixa segura.' };
  return { ok: true, value: {
    summary, recommended_mode: mode as DriverCalibrationAnalysis['recommended_mode'], reasoning, confidence,
    suggested_target_per_km_brl: Math.round(perKm * 100) / 100,
    suggested_target_per_hour_brl: Math.round(perHour * 100) / 100,
    suggested_min_profit_per_ride_brl: Math.round(minProfit * 100) / 100,
  } };
}

export function validateAiResult(actionType: AiActionType, raw: Record<string, unknown>): { ok: true; value: AiActionResult } | { ok: false; error: string } {
  if (actionType === 'platform_analyze' || actionType === 'platform_detect') return validatePlatformAnalysis(raw);
  if (actionType === 'card_update') return validateCardUpdateAnalysis(raw);
  if (actionType === 'driver_calibration') return validateDriverCalibration(raw);
  if (actionType === 'bug_triage') return validateBugTriage(raw);
  return validateDataAnalysis(raw);
}

const DATA_ANALYSIS_SYSTEM =
  'Você é um analista operacional do RodaNorte (app de motoristas de aplicativo em Ji-Paraná/RO). ' +
  'Responda SOMENTE JSON válido, em português do Brasil, sem markdown, com as chaves exatas: ' +
  '"resumoExecutivo" (string, até 1200 caracteres), "pontosDeAtencao" (array de até 8 strings), ' +
  '"sugestoesAcionaveis" (array de até 8 strings). Use apenas os números agregados fornecidos; não invente dados nem PII.';

const PLATFORM_ANALYSIS_SYSTEM =
  'Você avalia candidatas a plataformas de corrida por package Android. Responda SOMENTE JSON válido, sem markdown, com as chaves exatas: ' +
  'is_rideshare_platform (boolean), confidence (0..1), reasoning (string), suggested_display_name (string), suggested_color ("#RRGGBB"), ' +
  'parser_rules_json (objeto apenas com version, offerSignals, fareRegex, acceptLabels, rejectLabels, requireAnyAcceptOrRejectLabel, minConfidence; ' +
  'sem código executável, regex curta e segura), recommended_action ("approve" ou "ignore"). ' +
  'Se não houver evidência de app de corrida, use recommended_action "ignore".';

const CARD_UPDATE_SYSTEM =
  'Você atualiza as regras de leitura dos cards de oferta de uma plataforma já cadastrada no RodaNorte. ' +
  'A mesma plataforma pode mostrar cards visualmente diferentes em cidades/regiões diferentes (ex.: Ji-Paraná e Porto Velho); ' +
  'seu trabalho é reconhecer a mesma plataforma e propor uma variante de card, sem cadastrar plataforma duplicada. ' +
  'Analise a imagem do print (e o contexto em JSON) com atenção aos rótulos de valor, distância e aceitar/recusar. ' +
  'Responda SOMENTE JSON válido, sem markdown, com as chaves exatas: same_platform (boolean), confidence (0..1), reasoning (string), ' +
  'variant_label (string curta, ex.: "Ji-Paraná" ou "Porto Velho"), city_hint (string), ' +
  'parser_rules_json (objeto apenas com version, offerSignals, fareRegex, acceptLabels, rejectLabels, requireAnyAcceptOrRejectLabel, minConfidence; ' +
  'sem código executável, regex curta e segura), recommended_action ("add_variant", "replace_primary" ou "ignore"). ' +
  'Use add_variant quando o card for uma variação regional da mesma plataforma; replace_primary só quando for claramente o mesmo layout podendo substituir o principal; ' +
  'use ignore quando não for a mesma plataforma ou a imagem não permitir leitura segura. Nunca invente dados nem inclua dados pessoais.';

const DRIVER_CALIBRATION_SYSTEM =
  'Você ajuda um motorista de aplicativo do RodaNorte a calibrar suas próprias regras de aceite com base apenas nas estatísticas agregadas do turno e no histórico recente de ofertas dele. ' +
  'Responda SOMENTE JSON válido, sem markdown, em português do Brasil, com as chaves exatas: summary (string até 1400), ' +
  'recommended_mode ("MANUAL", "HYBRID" ou "LEARNING"), reasoning (string até 2400), confidence (0..1), ' +
  'suggested_target_per_km_brl (0.5..20), suggested_target_per_hour_brl (5..500), suggested_min_profit_per_ride_brl (0..200). ' +
  'Não invente dados, não inclua PII, não prometa lucro. A sugestão é opcional e o motorista decide se aplica; não altere limites financeiros do sistema.';

const BUG_TRIAGE_SYSTEM =
  'Você investiga anomalias de captura/loop em corridas do RodaNorte. Responda SOMENTE JSON válido, em português do Brasil, sem markdown, com as chaves exatas: ' +
  '"resumoExecutivo" (string), "causaProvavel" (string), "pontosDeAtencao" (array de até 8 strings), "sugestoesAcionaveis" (array de até 8 strings). ' +
  'Não acuse o motorista; trate como hipótese técnica de captura/acessibilidade.';

function compactString(value: unknown, max = 280): string {
  return String(value ?? '')
    .replace(/\s+/g, ' ')
    .replace(/[\w.+-]+@[\w.-]+\.[A-Za-z]{2,}/g, '[email]')
    .replace(/\b\d{3}\.?\d{3}\.?\d{3}-?\d{2}\b/g, '[doc]')
    .replace(/\+?\d{2}\s?\(?\d{2}\)?\s?\d{4,5}[-\s]?\d{4}/g, '[fone]')
    .slice(0, max);
}

function buildDataSummary(db: RodaDb, targetRef: string): { description: string; payload: Record<string, unknown> } {
  const target = targetRef.startsWith('weekly') ? 'weekly'
    : targetRef.startsWith('drivers') ? 'drivers'
    : targetRef.startsWith('platforms') ? 'platforms'
    : targetRef.startsWith('bugs') ? 'bugs'
    : 'overview';
  if (target === 'weekly') {
    const rhythm = weeklyRhythm(db);
    return {
      description: 'Ritmo Semanal agregado (últimos 7 dias; corridas confirmadas, sem duplicatas/anomalias).',
      payload: rhythm,
    };
  }
  if (target === 'drivers') {
    const rows = db
      .prepare(
        `SELECT COUNT(*) AS total,
                SUM(CASE WHEN active = 1 THEN 1 ELSE 0 END) AS ativos,
                SUM(CASE WHEN prints_enabled = 1 THEN 1 ELSE 0 END) AS prints_ligados
           FROM drivers WHERE role != 'MASTER'`
      )
      .get() as Record<string, number>;
    const devices = db
      .prepare(
        `SELECT COUNT(*) AS total,
                SUM(CASE WHEN robot_unlocked = 1 THEN 1 ELSE 0 END) AS robo_liberado,
                SUM(CASE WHEN online = 1 THEN 1 ELSE 0 END) AS online
           FROM devices`
      )
      .get() as Record<string, number>;
    const byPlan = db
      .prepare(
        `SELECT COALESCE(robot_plan_id,'padrao') AS plano, COUNT(*) AS motoristas
           FROM drivers WHERE role != 'MASTER' GROUP BY COALESCE(robot_plan_id,'padrao')`
      )
      .all() as Array<Record<string, unknown>>;
    const byPlatform = db
      .prepare(
        `SELECT platform_slug, COUNT(*) AS ofertas,
                SUM(CASE WHEN accepted = 1 THEN 1 ELSE 0 END) AS aceitas
           FROM offer_telemetry_events
          WHERE COALESCE(is_duplicate,0) = 0 AND captured_at_ms >= ?
          GROUP BY platform_slug ORDER BY ofertas DESC LIMIT 8`
      )
      .all(Date.now() - 30 * 86400_000) as Array<Record<string, unknown>>;
    const anomalies = countQuarantined(db);
    return {
      description: 'Resumo agregado da frota: motoristas, planos, robôs, plataformas e anomalias em quarentena.',
      payload: { motoristas: rows, dispositivos: devices, planos: byPlan, plataformas30d: byPlatform, anomaliasEmQuarentena: anomalies },
    };
  }
  if (target === 'platforms') {
    const rows = listCatalog(db);
    const metrics = catalogMetrics(db);
    const candidatesPending = (db.prepare("SELECT COUNT(*) AS n FROM platform_candidates WHERE status IN ('pending','analyzed')").get() as { n: number }).n;
    return {
      description: 'Catálogo de plataformas e métricas agregadas dos últimos 30 dias; candidatas pendentes.',
      payload: {
        catalogVersion: getPlatformsCatalogVersion(db),
        candidatasPendentes: candidatesPending,
        plataformas: rows.slice(0, 30).map((r) => ({
          slug: r.slug,
          nome: r.display_name,
          ativa: Boolean(r.is_active),
          dinamica: Boolean(r.is_dynamic),
          metricas: metrics[r.slug] ?? { offers: 0, accepted: 0, acceptanceRate: null, offeredPerKm: null, realPerKm: null },
        })),
      },
    };
  }
  if (target === 'bugs') {
    const groups = db
      .prepare('SELECT * FROM ride_anomaly_groups ORDER BY last_seen_ms DESC LIMIT 30')
      .all() as Array<Record<string, unknown>>;
    return {
      description: 'Resumo agregado dos incidentes de anomalia de captura em quarentena.',
      payload: {
        porStatus: db.prepare('SELECT status, COUNT(*) AS n FROM ride_anomaly_groups GROUP BY status').all(),
        incidentes: groups.slice(0, 20).map((g) => ({
          id: g.id,
          plataforma: g.platform,
          tipo: g.anomaly_type,
          status: g.status,
          ocorrencias: g.occurrences,
          versaoApp: g.app_version,
          primeiraVez: g.first_seen_ms,
          ultimaVez: g.last_seen_ms,
        })),
      },
    };
  }
  const overview = getOverview(db, { days: 7 }) as Record<string, unknown>;
  const kpis = (overview.kpis ?? {}) as Record<string, unknown>;
  const daily = Array.isArray(overview.daily) ? (overview.daily as Array<Record<string, unknown>>).slice(-7) : [];
  const platforms = Array.isArray(overview.platformDistribution)
    ? (overview.platformDistribution as Array<Record<string, unknown>>).slice(0, 8).map((p) => ({
        slug: p.slug, nome: p.name, ofertas: p.offers, aceitas: p.accepted, aceite: p.acceptanceRate, realPorKm: p.realPerKm,
      }))
    : [];
  return {
    description: 'Visão geral agregada dos últimos 7 dias (KPIs, 7 dias e top plataformas).',
    payload: {
      kpis: {
        motoristasOnline: kpis.driversOnline, motoristasTotal: kpis.driversTotal,
        ofertas7d: kpis.offers7d, taxaAceite: kpis.acceptanceRate,
        ofertadoPorKm: kpis.offeredPerKm, realPorKm: kpis.realPerKm,
        robosLiberados: kpis.robotsUnlocked, robosBloqueados: kpis.robotsLocked,
      },
      dias: daily.map((d) => ({ data: d.date, ofertas: d.offers, aceitas: d.accepted, realPorKm: d.realPerKm })),
      plataformas: platforms,
      anomalias: countQuarantined(db),
    },
  };
}

function countQuarantined(db: RodaDb): { grupos: number; corridas: number } {
  const groups = (db.prepare("SELECT COUNT(*) AS n FROM ride_anomaly_groups WHERE status = 'quarantined'").get() as { n: number }).n;
  const rides = (db.prepare("SELECT COUNT(*) AS n FROM rides WHERE COALESCE(is_duplicate,0) = 1 AND COALESCE(anomaly_type,'') != ''").get() as { n: number }).n;
  return { grupos: groups, corridas: rides };
}

export interface AiPromptSpec {
  actionType: AiActionType;
  targetRef: string;
  description: string;
  system: string;
  user: string;
  payload: Record<string, unknown>;
  candidateId?: string;
  captureId?: string;
  platformSlug?: string;
  imageDataUrl?: string | null;
  modelOverride?: string | null;
}

function captureImageDataUrl(raw: unknown): string | null {
  const value = String(raw ?? '').trim();
  if (!value) return null;
  if (/^data:image\/(?:jpeg|jpg|png|webp);base64,/i.test(value)) return value;
  return `data:image/jpeg;base64,${value}`;
}

export function buildAiPrompt(db: RodaDb, actionType: AiActionType, targetRef: string): { ok: true; spec: AiPromptSpec } | { ok: false; status: 'not_found' | 'invalid_target'; error: string } {
  const ref = String(targetRef || '').trim();
  if (actionType === 'platform_analyze' || actionType === 'platform_detect') {
    if (!ref) return { ok: false, status: 'invalid_target', error: 'Informe o package da candidata.' };
    const candidate = db
      .prepare('SELECT * FROM platform_candidates WHERE package_name = ? OR id = ?')
      .get(ref.toLowerCase(), ref) as Record<string, unknown> | undefined;
    if (!candidate) return { ok: false, status: 'not_found', error: 'Candidata não encontrada na fila.' };
    let sample: unknown = {};
    try {
      sample = JSON.parse(String(candidate.sample_payload_sanitized || '{}'));
    } catch {
      sample = {};
    }
    const cleanSample = JSON.parse(JSON.stringify(sample, (key, value) => {
      if (typeof value === 'string') return compactString(value, 280);
      return value;
    }));
    // O print do motorista é a evidência visual da candidata. A imagem segue
    // como content block (visão DeepSeek), nunca dentro do JSON de texto.
    const candidatePrint = db
      .prepare(
        `SELECT id, image_b64, width, height, captured_at
           FROM captures
          WHERE package_name = ? AND action = 'CANDIDATA_PLATAFORMA'
          ORDER BY created_at DESC LIMIT 1`
      )
      .get(String(candidate.package_name)) as Record<string, unknown> | undefined;
    const imageDataUrl = candidatePrint ? captureImageDataUrl(candidatePrint.image_b64) : null;
    const payload = {
      package_name: String(candidate.package_name),
      detected_app_name: String(candidate.detected_app_name || ''),
      occurrences: Number(candidate.occurrences || 0),
      drivers_count: Number(candidate.drivers_count || 0),
      sample_payload_sanitized: cleanSample,
      has_print: Boolean(imageDataUrl),
      print_captured_at: candidatePrint?.captured_at ?? null,
      print_width: Number(candidatePrint?.width || 0),
      print_height: Number(candidatePrint?.height || 0),
    };
    return {
      ok: true,
      spec: {
        actionType,
        targetRef: String(candidate.package_name),
        candidateId: String(candidate.id),
        description: `Analisar candidata ${candidate.package_name} (${candidate.detected_app_name || 'app desconhecido'})${imageDataUrl ? ' com o print do motorista' : ''} para decidir se é uma plataforma de corridas e sugerir regras de parser declarativas.`,
        system: PLATFORM_ANALYSIS_SYSTEM,
        user: `${imageDataUrl ? 'Analise o PRINT anexo (tela do card/app) e também o texto sanitizado. ' : ''}Candidata e amostra sanitizada em JSON:\n${JSON.stringify(payload)}`,
        payload,
        imageDataUrl,
        modelOverride: imageDataUrl ? getAiRuntimeConfig().visionModel : null,
      },
    };
  }
  if (actionType === 'card_update') {
    if (!ref) return { ok: false, status: 'invalid_target', error: 'Informe o print (capture id) para atualizar o card.' };
    const capture = db
      .prepare('SELECT * FROM captures WHERE id = ?')
      .get(ref.replace(/^capture:/i, '')) as Record<string, unknown> | undefined;
    if (!capture) return { ok: false, status: 'not_found', error: 'Print não encontrado.' };
    const captureImage = captureImageDataUrl(capture.image_b64);
    if (!captureImage) return { ok: false, status: 'invalid_target', error: 'Print sem imagem para analisar.' };
    const pkg = String(capture.package_name || '').trim();
    const platformName = String(capture.platform_name || '').trim();
    let platform = pkg
      ? (db.prepare('SELECT * FROM platforms_catalog WHERE lower(package_name) = lower(?) LIMIT 1').get(pkg) as Record<string, unknown> | undefined)
      : undefined;
    if (!platform && platformName) {
      platform = db
        .prepare('SELECT * FROM platforms_catalog WHERE lower(slug) = lower(?) OR lower(display_name) = lower(?) LIMIT 1')
        .get(platformName, platformName) as Record<string, unknown> | undefined;
    }
    if (!platform) {
      return { ok: false, status: 'invalid_target', error: 'O print não corresponde a uma plataforma cadastrada. Use a análise de candidata para um package novo.' };
    }
    const platformSlug = String(platform.slug);
    const existingVariants = parsePlatformCardVariants(platform.card_variants_json ? String(platform.card_variants_json) : null);
    let primaryRules: unknown = {};
    try { primaryRules = JSON.parse(String(platform.parser_rules_json || platform.notification_parser_profile || '{}')); } catch { primaryRules = {}; }
    const payload = {
      plataforma: {
        slug: platformSlug,
        display_name: platform.display_name,
        package_name: platform.package_name,
        primary_parser_rules_json: primaryRules,
        card_variants: existingVariants.map((v) => ({
          id: v.id, label: v.label, city_hint: v.city_hint, parser_rules_json: v.parser_rules_json,
        })),
      },
      print: {
        id: capture.id,
        platform_name: capture.platform_name,
        action: capture.action,
        captured_at: capture.captured_at,
        width: Number(capture.width || 0),
        height: Number(capture.height || 0),
      },
    };
    const cfg = getAiRuntimeConfig();
    return {
      ok: true,
      spec: {
        actionType: 'card_update',
        targetRef: String(capture.id),
        captureId: String(capture.id),
        platformSlug,
        description: `Analisar o print ${capture.id} com visão DeepSeek e propor uma variante de card para ${String(platform.display_name)} (${platformSlug}); se a mesma plataforma tiver um layout regional diferente, a variante é adicionada sem duplicar a plataforma.`,
        system: CARD_UPDATE_SYSTEM,
        user: `Analise o PRINT anexo deste card de oferta e o contexto da plataforma em JSON:\n${JSON.stringify(payload)}`,
        payload,
        imageDataUrl: captureImage,
        modelOverride: cfg.visionModel,
      },
    };
  }
  if (actionType === 'bug_triage') {
    if (!ref) return { ok: false, status: 'invalid_target', error: 'Informe o grupo de anomalia.' };
    const group = db.prepare('SELECT * FROM ride_anomaly_groups WHERE id = ?').get(ref) as Record<string, unknown> | undefined;
    if (!group) return { ok: false, status: 'not_found', error: 'Incidente não encontrado.' };
    let samples: unknown[] = [];
    try {
      const parsed = JSON.parse(String(group.samples_json || '[]'));
      samples = Array.isArray(parsed) ? parsed.slice(0, 6) : [];
    } catch {
      samples = [];
    }
    const payload = {
      plataforma: group.platform,
      tipo: group.anomaly_type,
      status: group.status,
      ocorrencias: group.occurrences,
      intervaloMs: group.window_ms,
      versaoApp: group.app_version,
      amostras: samples,
    };
    return {
      ok: true,
      spec: {
        actionType,
        targetRef: ref,
        description: `Diagnosticar o incidente ${ref} (${group.platform || 'plataforma'} / ${group.anomaly_type}) usando apenas o resumo da rajada e até 6 amostras sanitizadas.`,
        system: BUG_TRIAGE_SYSTEM,
        user: `Resumo do incidente em JSON:\n${JSON.stringify(payload)}`,
        payload,
      },
    };
  }
  if (actionType === 'driver_calibration') {
    const driverId = ref.startsWith('driver:') ? ref.slice('driver:'.length).trim() : ref;
    if (!driverId) return { ok: false, status: 'invalid_target', error: 'Motorista não informado para a calibração.' };
    const driver = db.prepare('SELECT id, city FROM drivers WHERE id = ?').get(driverId) as Record<string, unknown> | undefined;
    if (!driver) return { ok: false, status: 'not_found', error: 'Motorista não encontrado.' };
    const sinceIso = new Date(Date.now() - 30 * 86_400_000).toISOString();
    const offers = db
      .prepare(
        `SELECT platform_name, fare_cents, pickup_km, drop_km, eta_min, captured_at
           FROM offers WHERE driver_id = ? AND captured_at >= ?
          ORDER BY captured_at DESC LIMIT 30`
      )
      .all(driverId, sinceIso) as Array<Record<string, unknown>>;
    const rides = db
      .prepare(
        `SELECT gross_amount, distance_km, pickup_dist_km, duration_min, captured_at
           FROM rides WHERE driver_id = ? AND captured_at >= ?
          ORDER BY captured_at DESC LIMIT 30`
      )
      .all(driverId, sinceIso) as Array<Record<string, unknown>>;
    const cleanOffers = offers.slice(0, 20).map((o) => ({
      plataforma: compactString(o.platform_name, 60),
      valor: Math.round(Number(o.fare_cents || 0)) / 100,
      embarqueKm: Number(o.pickup_km || 0),
      viagemKm: Number(o.drop_km || 0),
      etaMin: Number(o.eta_min || 0),
      capturedAt: o.captured_at,
    }));
    const cleanRides = rides.slice(0, 20).map((r) => ({
      bruto: Number(r.gross_amount || 0),
      distanciaKm: Number(r.distance_km || 0),
      embarqueKm: Number(r.pickup_dist_km || 0),
      duracaoMin: Number(r.duration_min || 0),
      capturedAt: r.captured_at,
    }));
    const fareValues = cleanOffers.map((o) => o.valor).filter((n) => n > 0);
    const avgFare = fareValues.length ? fareValues.reduce((a, b) => a + b, 0) / fareValues.length : null;
    const totalKm = cleanRides.reduce((a, r) => a + r.distanciaKm, 0);
    const totalGross = cleanRides.reduce((a, r) => a + r.bruto, 0);
    const payload = {
      cidade: driver.city ?? null,
      resumo: {
        ofertas30d: offers.length,
        corridas30d: rides.length,
        tarifaMediaOfertas: avgFare,
        kmRegistrados30d: totalKm,
        brutoRegistrado30d: totalGross,
      },
      ofertasRecentes: cleanOffers,
      corridasRecentes: cleanRides,
    };
    return {
      ok: true,
      spec: {
        actionType: 'driver_calibration',
        targetRef: `driver:${driverId}`,
        description: `Calibração IA opcional do motorista ${String(driverId).slice(0, 8)}… usando até 20 ofertas e 20 corridas recentes (estatísticas agregadas, sem PII).`,
        system: DRIVER_CALIBRATION_SYSTEM,
        user: `Histórico e estatísticas agregadas em JSON:
${JSON.stringify(payload)}`,
        payload,
      },
    };
  }
  // data_analysis
  const summary = buildDataSummary(db, ref || 'overview');
  return {
    ok: true,
    spec: {
      actionType: 'data_analysis',
      targetRef: ref || 'overview',
      description: summary.description,
      system: DATA_ANALYSIS_SYSTEM,
      user: `Resumo agregado em JSON (sem dados brutos/PII):\n${JSON.stringify({ alvo: ref || 'overview', ...summary.payload })}`,
      payload: summary.payload,
    },
  };
}

export interface AiEstimateResult {
  ok: true;
  actionType: AiActionType;
  targetRef: string;
  description: string;
  model: string;
  keyConfigured: boolean;
  keySource: string | null;
  estimated_prompt_tokens: number;
  max_output_tokens: number;
  estimated_cost_usd: number | null;
  prompt_chars: number;
  pricesConfigured: boolean;
  note: string;
  image_included?: boolean;
  vision_model?: string | null;
}

export function estimateAiAction(db: RodaDb, actionType: AiActionType, targetRef: string): { ok: true; estimate: AiEstimateResult } | { ok: false; status: string; error: string } {
  const built = buildAiPrompt(db, actionType, targetRef);
  if (!built.ok) return built;
  const cfg = getAiRuntimeConfig();
  const fullPrompt = `${built.spec.system}\n${built.spec.user}`;
  // A imagem é cobrada à parte (até 1024 tokens por imagem no guia de visão).
  const promptTokens = estimatePromptTokens(fullPrompt) + (built.spec.imageDataUrl ? 1024 : 0);
  const modelUsed = built.spec.modelOverride || cfg.model;
  const pricesConfigured = cfg.inputPricePerMUsd > 0 || cfg.outputPricePerMUsd > 0;
  const etc = pricesConfigured
    ? estimateAiCostUsd(promptTokens, cfg.maxOutputTokens, cfg)
    : null;
  return {
    ok: true,
    estimate: {
      ok: true,
      actionType,
      targetRef: built.spec.targetRef,
      description: built.spec.description,
      model: modelUsed,
      keyConfigured: cfg.keyConfigured,
      keySource: cfg.keyConfigured ? 'DEEPSEEK_API_KEY' : null,
      estimated_prompt_tokens: promptTokens,
      max_output_tokens: cfg.maxOutputTokens,
      estimated_cost_usd: etc,
      prompt_chars: fullPrompt.length,
      pricesConfigured,
      note: 'Estimativa de tokens por caracteres (prévia). O consumo real é o usage retornado pela API e será gravado em ai_usage_logs.',
      image_included: Boolean(built.spec.imageDataUrl),
      vision_model: built.spec.imageDataUrl ? cfg.visionModel : null,
    },
  };
}

export interface AiExecutionResult {
  ok: boolean;
  actionType: AiActionType;
  targetRef: string;
  status: 'success' | 'error' | 'invalid_response';
  error?: string;
  result?: AiActionResult;
  usage?: { promptTokens: number; completionTokens: number; totalTokens: number; estimatedCostUsd: number };
  model?: string;
  usageLogId?: string;
  latencyMs?: number;
  autoApproved?: boolean;
  approvedPlatformSlug?: string;
  candidateStatus?: string;
  cardVariantApplied?: 'added' | 'replaced' | 'ignored' | null;
  cardVariantId?: string | null;
  catalogVersion?: number;
}

interface DeepSeekJsonResponse {
  content: string;
  usage: { promptTokens: number; completionTokens: number; totalTokens: number };
}

async function callDeepSeekJson(spec: AiPromptSpec, cfg: AiRuntimeConfig, fetchImpl: typeof fetch): Promise<DeepSeekJsonResponse> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 25_000);
  try {
    const userContent: unknown = spec.imageDataUrl
      ? [
          { type: 'text', text: spec.user },
          { type: 'image_url', image_url: { url: spec.imageDataUrl, detail: 'high' } }
        ]
      : spec.user;
    const requestBody: Record<string, unknown> = {
      model: spec.modelOverride || cfg.model,
      messages: [
        { role: 'system', content: spec.system },
        { role: 'user', content: userContent },
      ],
      temperature: 0.1,
      max_tokens: cfg.maxOutputTokens,
      response_format: { type: 'json_object' },
      stream: false,
    };
    // O modelo multimodal entra em "thinking" por padrão; em respostas JSON
    // estruturadas isso pode consumir todo o max_tokens antes do JSON final.
    // Para visão/análise de card desligamos o raciocínio oculto.
    if (spec.imageDataUrl) requestBody.thinking = { type: 'disabled' };
    const response = await fetchImpl(`${cfg.baseUrl}/chat/completions`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${cfg.apiKey}` },
      body: JSON.stringify(requestBody),
      signal: controller.signal,
    });
    if (!response.ok) {
      const text = await response.text().catch(() => '');
      throw new Error(`DeepSeek HTTP ${response.status}${text ? `: ${text.slice(0, 160)}` : ''}`);
    }
    const body = (await response.json()) as Record<string, unknown>;
    const choices = Array.isArray(body.choices) ? body.choices : [];
    const first = (choices[0] ?? {}) as Record<string, unknown>;
    const message = (first.message ?? {}) as Record<string, unknown>;
    const content = typeof message.content === 'string' ? message.content : '';
    const usageRaw = (body.usage ?? {}) as Record<string, unknown>;
    const promptTokens = Math.max(0, Math.trunc(Number(usageRaw.prompt_tokens) || 0));
    const completionTokens = Math.max(0, Math.trunc(Number(usageRaw.completion_tokens) || 0));
    const totalTokens = Math.max(0, Math.trunc(Number(usageRaw.total_tokens) || promptTokens + completionTokens));
    if (!content.trim()) throw new Error('DeepSeek retornou conteúdo vazio.');
    return { content, usage: { promptTokens, completionTokens, totalTokens } };
  } finally {
    clearTimeout(timer);
  }
}

function recordUsage(
  db: RodaDb,
  params: {
    actionType: AiActionType;
    targetRef: string;
    model: string | null;
    promptTokens: number;
    completionTokens: number;
    totalTokens: number;
    estimatedCostUsd: number;
    status: string;
    errorMessage: string | null;
    requestedBy: string | null;
    nowMs: number;
  }
): string {
  const id = crypto.randomUUID();
  db.prepare(
    `INSERT INTO ai_usage_logs
      (id, action_type, target_ref, model, prompt_tokens, completion_tokens, total_tokens, estimated_cost,
       status, error_message, requested_by, created_at)
     VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
  ).run(
    id,
    params.actionType,
    params.targetRef,
    params.model,
    params.promptTokens,
    params.completionTokens,
    params.totalTokens,
    params.estimatedCostUsd,
    params.status,
    params.errorMessage ? params.errorMessage.slice(0, 500) : null,
    params.requestedBy,
    new Date(params.nowMs).toISOString()
  );
  return id;
}

/**
 * Execução real da IA. O chamador DEVE ter validado `confirmTokenSpend === true`
 * antes. Uso real é sempre gravado em ai_usage_logs (sucesso ou erro).
 */
export async function executeAiAction(
  db: RodaDb,
  options: {
    actionType: AiActionType;
    targetRef: string;
    requestedBy?: string | null;
    autoApprove?: boolean;
    fetchImpl?: typeof fetch;
    nowMs?: number;
  }
): Promise<AiExecutionResult> {
  const cfg = getAiRuntimeConfig();
  const nowMs = options.nowMs ?? Date.now();
  const built = buildAiPrompt(db, options.actionType, options.targetRef);
  if (!built.ok) {
    return { ok: false, actionType: options.actionType, targetRef: options.targetRef, status: 'error', error: built.error };
  }
  const spec = built.spec;
  const targetRef = spec.targetRef;
  const modelUsed = spec.modelOverride || cfg.model;
  if (!cfg.keyConfigured) {
    const msg = 'DEEPSEEK_API_KEY não configurada no servidor. Configure o .env para habilitar a análise com IA.';
    const usageLogId = recordUsage(db, {
      actionType: spec.actionType, targetRef, model: modelUsed, promptTokens: 0, completionTokens: 0, totalTokens: 0,
      estimatedCostUsd: 0, status: 'error', errorMessage: msg, requestedBy: options.requestedBy ?? null, nowMs,
    });
    return { ok: false, actionType: spec.actionType, targetRef, status: 'error', error: msg, model: modelUsed, usageLogId };
  }
  const fetchImpl = options.fetchImpl ?? globalThis.fetch;
  if (!fetchImpl) {
    const msg = 'fetch indisponível no servidor.';
    const usageLogId = recordUsage(db, {
      actionType: spec.actionType, targetRef, model: modelUsed, promptTokens: 0, completionTokens: 0, totalTokens: 0,
      estimatedCostUsd: 0, status: 'error', errorMessage: msg, requestedBy: options.requestedBy ?? null, nowMs,
    });
    return { ok: false, actionType: spec.actionType, targetRef, status: 'error', error: msg, model: modelUsed, usageLogId };
  }
  const started = Date.now();
  let usage = { promptTokens: 0, completionTokens: 0, totalTokens: 0 };
  try {
    const ai = await callDeepSeekJson(spec, cfg, fetchImpl);
    usage = ai.usage;
    const parsed = jsonParseObject(ai.content);
    if (!parsed) {
      const msg = 'DeepSeek retornou JSON inválido.';
      const cost = estimateAiCostUsd(usage.promptTokens, usage.completionTokens, cfg);
      const usageLogId = recordUsage(db, {
        actionType: spec.actionType, targetRef, model: modelUsed, ...usage, estimatedCostUsd: cost,
        status: 'invalid_response', errorMessage: msg, requestedBy: options.requestedBy ?? null, nowMs,
      });
      return { ok: false, actionType: spec.actionType, targetRef, status: 'invalid_response', error: msg, model: modelUsed, usage: { ...usage, estimatedCostUsd: cost }, usageLogId, latencyMs: Date.now() - started };
    }
    const validation = validateAiResult(spec.actionType, parsed);
    const cost = estimateAiCostUsd(usage.promptTokens, usage.completionTokens, cfg);
    if (!validation.ok) {
      const msg = `Resposta DeepSeek fora do schema: ${validation.error}`;
      const usageLogId = recordUsage(db, {
        actionType: spec.actionType, targetRef, model: modelUsed, ...usage, estimatedCostUsd: cost,
        status: 'invalid_response', errorMessage: msg, requestedBy: options.requestedBy ?? null, nowMs,
      });
      return { ok: false, actionType: spec.actionType, targetRef, status: 'invalid_response', error: msg, model: modelUsed, usage: { ...usage, estimatedCostUsd: cost }, usageLogId, latencyMs: Date.now() - started };
    }
    const usageLogId = recordUsage(db, {
      actionType: spec.actionType, targetRef, model: modelUsed, ...usage, estimatedCostUsd: cost,
      status: 'success', errorMessage: null, requestedBy: options.requestedBy ?? null, nowMs,
    });
    const result: AiExecutionResult = {
      ok: true,
      actionType: spec.actionType,
      targetRef,
      status: 'success',
      result: validation.value,
      usage: { ...usage, estimatedCostUsd: cost },
      model: modelUsed,
      usageLogId,
      latencyMs: Date.now() - started,
    };
    if (spec.actionType === 'platform_analyze' || spec.actionType === 'platform_detect') {
      const analysis = validation.value as PlatformAnalysis;
      const candidate = spec.candidateId
        ? (db.prepare('SELECT * FROM platform_candidates WHERE id = ?').get(spec.candidateId) as Record<string, unknown> | undefined)
        : undefined;
      if (candidate) {
        const suggested = {
          slug: candidate.package_name,
          display_name: analysis.suggested_display_name,
          color: analysis.suggested_color,
          parser_rules_json: analysis.parser_rules_json,
          is_rideshare_platform: analysis.is_rideshare_platform,
          recommended_action: analysis.recommended_action,
        };
        db.prepare(
          `UPDATE platform_candidates
              SET ai_analysis_json = ?, ai_confidence = ?, suggested_config_json = ?,
                  status = CASE WHEN status = 'pending' THEN 'analyzed' ELSE status END,
                  updated_at = ?
            WHERE id = ?`
        ).run(JSON.stringify(analysis), analysis.confidence, JSON.stringify(suggested), new Date(nowMs).toISOString(), String(candidate.id));
        result.candidateStatus = 'analyzed';
        if (
          options.autoApprove === true &&
          analysis.is_rideshare_platform &&
          analysis.confidence >= 0.8 &&
          analysis.recommended_action === 'approve'
        ) {
          const { approvePlatformCandidate } = await import('./platformCandidates.ts');
          const approved = approvePlatformCandidate(db, String(candidate.id), {
            actorId: options.requestedBy ?? 'ai',
            actorName: options.requestedBy ?? 'DeepSeek auto-aprovado',
            actorRole: 'ai',
            auto: true,
          });
          if (approved.ok) {
            result.autoApproved = true;
            result.approvedPlatformSlug = approved.platformSlug;
            result.candidateStatus = 'approved';
          }
        }
      }
    }
    if (spec.actionType === 'card_update' && spec.platformSlug && spec.captureId) {
      const analysis = validation.value as CardUpdateAnalysis;
      if (analysis.same_platform && analysis.recommended_action !== 'ignore' && analysis.confidence >= 0.5) {
        const { applyAnalyzedCardUpdate } = await import('./platformCatalog.ts');
        const applied = applyAnalyzedCardUpdate(db, {
          slug: spec.platformSlug,
          variantLabel: analysis.variant_label,
          cityHint: analysis.city_hint,
          parserRules: analysis.parser_rules_json,
          recommendedAction: analysis.recommended_action,
          captureId: spec.captureId,
          confidence: analysis.confidence,
          reasoning: analysis.reasoning,
          actorId: options.requestedBy ?? 'ai',
        });
        if (applied.ok) {
          result.cardVariantApplied = applied.action;
          result.cardVariantId = applied.variantId;
          result.catalogVersion = applied.catalogVersion;
          result.approvedPlatformSlug = spec.platformSlug;
        }
      } else if (analysis.recommended_action === 'ignore' || !analysis.same_platform) {
        result.cardVariantApplied = 'ignored';
      }
    }
    return result;
  } catch (err) {
    const msg = err instanceof Error ? err.message : String(err);
    const cost = estimateAiCostUsd(usage.promptTokens, usage.completionTokens, cfg);
    const usageLogId = recordUsage(db, {
      actionType: spec.actionType, targetRef, model: modelUsed, ...usage, estimatedCostUsd: cost,
      status: 'error', errorMessage: msg, requestedBy: options.requestedBy ?? null, nowMs,
    });
    return { ok: false, actionType: spec.actionType, targetRef, status: 'error', error: `Falha ao chamar DeepSeek: ${msg.slice(0, 240)}`, model: modelUsed, usage: { ...usage, estimatedCostUsd: cost }, usageLogId, latencyMs: Date.now() - started };
  }
}
