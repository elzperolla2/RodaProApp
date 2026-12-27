import crypto from 'node:crypto';
import type { RodaDb } from './db.ts';
import { sanitizePlatformSlug } from '../shared/adaptive.ts';
import { bumpPlatformsCatalogVersion } from './systemConfig.ts';

export interface PlatformCatalogRow {
  slug: string;
  display_name: string;
  short_code: string;
  package_name: string;
  brand_color_hex: string;
  icon_url: string | null;
  preset_icon: string | null;
  default_fee_pct: number;
  notification_parser_profile: string;
  supports_robot: number;
  is_active: number;
  sort_order: number;
  keywords: string | null;
  min_fare_brl: number | null;
  max_fare_brl: number | null;
  logo_b64: string | null;
  created_at_ms: number;
  updated_at_ms: number;
  updated_by: string | null;
  short_name?: string | null;
  accent_color?: string | null;
  parser_rules_json?: string | null;
  active?: number;
  is_dynamic?: number;
  version?: number;
  updated_at?: string | null;
  card_variants_json?: string | null;
}

export const PLATFORM_PRESET_ICONS = ['car', 'taxi', 'bolt', 'route', 'shield', 'wave', 'pin', 'compass', 'layers'];

const PARSER_DEFAULT = (labels: string[]) => ({
  version: 1,
  offerSignals: ['R\\$', 'Aceitar', 'Nova corrida', 'Nova viagem'],
  fareRegex: 'R\\$\\s*(\\d+[.,]\\d{2})',
  acceptLabels: labels,
  rejectLabels: ['Recusar', 'Recusar corrida', 'Ignorar'],
  requireAnyAcceptOrRejectLabel: true,
  minConfidence: 0.6,
});

export const PLATFORM_SEED: Array<{
  slug: string;
  displayName: string;
  shortCode: string;
  packageName: string;
  brandColorHex: string;
  presetIcon: string;
  defaultFeePct: number;
  supportsRobot: number;
  sortOrder: number;
  keywords: string;
  parser: ReturnType<typeof PARSER_DEFAULT>;
}> = [
  {
    slug: 'uber',
    displayName: 'Uber',
    shortCode: 'UBR',
    packageName: 'com.ubercab.driver',
    brandColorHex: '#E5E7EB',
    presetIcon: 'car',
    defaultFeePct: 25,
    supportsRobot: 0,
    sortOrder: 10,
    keywords: 'uber|ubercab',
    parser: PARSER_DEFAULT(['Aceitar', 'Aceitar viagem']),
  },
  {
    slug: '99',
    displayName: '99 Motorista',
    shortCode: '99',
    packageName: 'com.taxis99',
    brandColorHex: '#F5B800',
    presetIcon: 'taxi',
    defaultFeePct: 20,
    supportsRobot: 0,
    sortOrder: 20,
    keywords: 'taxis99|didi|didiglobal|99pop|99app',
    parser: PARSER_DEFAULT(['Aceitar', 'Aceitar corrida']),
  },
  {
    slug: 'indrive',
    displayName: 'inDrive',
    shortCode: 'IND',
    packageName: 'sinet.startup.inDriver',
    brandColorHex: '#10B981',
    presetIcon: 'pin',
    defaultFeePct: 10,
    supportsRobot: 0,
    sortOrder: 30,
    keywords: 'indrive|indriver',
    parser: PARSER_DEFAULT(['Aceitar', 'Aceitar corrida']),
  },
  {
    slug: 'urbano-norte',
    displayName: 'Urbano Norte',
    shortCode: 'UN',
    packageName: 'br.com.urbanonorte.taxi.drivermachine',
    brandColorHex: '#38BDF8',
    presetIcon: 'shield',
    defaultFeePct: 12,
    supportsRobot: 0,
    sortOrder: 40,
    keywords: 'urbano norte|urbanonorte|urbano.norte|urbano_norte|urbanonortedriver',
    parser: PARSER_DEFAULT(['Aceitar', 'Aceitar corrida']),
  },
  {
    slug: 'rapidocar',
    displayName: 'RápidoCar',
    shortCode: 'RPD',
    packageName: 'br.com.devbase.rapidocar.prestador',
    brandColorHex: '#F97316',
    presetIcon: 'bolt',
    defaultFeePct: 15,
    supportsRobot: 1,
    sortOrder: 50,
    keywords: 'rapidocar|rapido car|rapidoc',
    parser: PARSER_DEFAULT(['Aceitar', 'Aceitar corrida']),
  },
  {
    slug: 'urban66',
    displayName: 'Urban66',
    shortCode: 'U66',
    packageName: 'br.com.urban66.taxi.drivermachine',
    brandColorHex: '#A78BFA',
    presetIcon: 'route',
    defaultFeePct: 12,
    supportsRobot: 0,
    sortOrder: 60,
    keywords: 'urban66|urban 66',
    parser: PARSER_DEFAULT(['Aceitar', 'Aceitar corrida']),
  },
  {
    slug: 'lamove',
    displayName: 'La Move',
    shortCode: 'LMV',
    packageName: 'br.com.lamover.taxi.drivermachine',
    brandColorHex: '#14B8A6',
    presetIcon: 'compass',
    defaultFeePct: 15,
    supportsRobot: 0,
    sortOrder: 70,
    keywords: 'la move|lamove|lamover',
    parser: PARSER_DEFAULT(['Aceitar', 'Aceitar corrida']),
  },
];

function nowMs(): number {
  return Date.now();
}

function parseJsonObject(raw: string | null | undefined): Record<string, unknown> {
  if (!raw) return {};
  try {
    const value = JSON.parse(raw);
    return value && typeof value === 'object' && !Array.isArray(value) ? value : {};
  } catch {
    return {};
  }
}

/** Converte a linha para o contrato usado pelo painel e pelo app. */
export function platformRowToApi(row: PlatformCatalogRow): Record<string, unknown> {
  const parser = parseJsonObject(row.notification_parser_profile);
  const cardVariants = parsePlatformCardVariants(row.card_variants_json);
  return {
    slug: row.slug,
    id: row.slug,
    // Campos legados (snake_case) preservados para APKs antigos.
    name: row.display_name,
    package_name: row.package_name,
    keywords: row.keywords,
    logo: row.preset_icon ? `preset:${row.preset_icon}` : null,
    mode: row.supports_robot ? 'auto' : 'manual',
    min_fare_brl: row.min_fare_brl,
    max_fare_brl: row.max_fare_brl,
    active: row.is_active ? 1 : 0,
    logo_b64: row.logo_b64,
    logoB64: row.logo_b64,
    // Campos v4 (camelCase).
    displayName: row.display_name,
    shortCode: row.short_code,
    packageName: row.package_name,
    brandColorHex: row.brand_color_hex,
    iconUrl: row.icon_url,
    logoUrl: row.icon_url ?? null,
    logo_url: row.icon_url ?? null,
    presetIcon: row.preset_icon,
    shortName: row.short_name || row.short_code,
    accentColor: row.accent_color || row.brand_color_hex,
    parserRulesJson: parser,
    parser_rules_json: parser,
    cardVariants,
    card_variants: cardVariants,
    isDynamic: Boolean(row.is_dynamic),
    is_dynamic: row.is_dynamic ? 1 : 0,
    version: row.version ?? 1,
    updatedAt: row.updated_at ?? new Date(row.updated_at_ms).toISOString(),
    defaultFeePct: row.default_fee_pct,
    notificationParserProfile: parser,
    supportsRobot: Boolean(row.supports_robot),
    isActive: Boolean(row.is_active),
    sortOrder: row.sort_order,
    created_at_ms: row.created_at_ms,
    updated_at_ms: row.updated_at_ms,
    createdAtMs: row.created_at_ms,
    updatedAtMs: row.updated_at_ms,
  };
}

/** Insere/atualiza a plataforma no espelho legado `platforms`. */
export function syncCatalogToLegacy(db: RodaDb, row: PlatformCatalogRow, actorId: string | null = null): void {
  const iso = new Date(row.updated_at_ms || nowMs()).toISOString();
  db.prepare(
    `INSERT INTO platforms
       (id, name, package_name, keywords, logo, mode, min_fare_brl, max_fare_brl,
        active, notes, updated_at, updated_by, logo_b64)
     VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
     ON CONFLICT(id) DO UPDATE SET
       name = excluded.name,
       package_name = excluded.package_name,
       keywords = excluded.keywords,
       logo = excluded.logo,
       mode = excluded.mode,
       min_fare_brl = excluded.min_fare_brl,
       max_fare_brl = excluded.max_fare_brl,
       active = excluded.active,
       updated_at = excluded.updated_at,
       updated_by = excluded.updated_by,
       logo_b64 = COALESCE(excluded.logo_b64, platforms.logo_b64)`
  ).run(
    row.slug,
    row.display_name,
    row.package_name,
    row.keywords,
    row.preset_icon ? `preset:${row.preset_icon}` : null,
    row.supports_robot ? 'auto' : 'manual',
    row.min_fare_brl,
    row.max_fare_brl,
    row.is_active ? 1 : 0,
    'Catálogo dinâmico v4',
    iso,
    actorId,
    row.logo_b64
  );
}

/** Copia a linha legada para o catálogo quando a rota antiga é usada. */
export function syncLegacyToCatalog(db: RodaDb, platformId: string): void {
  const legacy = db.prepare('SELECT * FROM platforms WHERE id = ?').get(platformId) as
    | {
        id: string;
        name: string;
        package_name: string;
        keywords: string | null;
        logo: string | null;
        mode: string | null;
        min_fare_brl: number | null;
        max_fare_brl: number | null;
        active: number;
        logo_b64: string | null;
      }
    | undefined;
  if (!legacy) return;
  const existing = db.prepare('SELECT * FROM platforms_catalog WHERE slug = ?').get(platformId) as
    | PlatformCatalogRow
    | undefined;
  const stamp = nowMs();
  if (existing) {
    db.prepare(
      `UPDATE platforms_catalog
          SET display_name = ?, package_name = ?, keywords = ?, min_fare_brl = ?, max_fare_brl = ?,
              is_active = ?, active = ?, supports_robot = ?, logo_b64 = COALESCE(?, logo_b64), updated_at_ms = ?, updated_at = ?
        WHERE slug = ?`
    ).run(
      legacy.name,
      legacy.package_name,
      legacy.keywords,
      legacy.min_fare_brl,
      legacy.max_fare_brl,
      legacy.active ? 1 : 0,
      legacy.active ? 1 : 0,
      legacy.mode === 'auto' ? 1 : 0,
      legacy.logo_b64,
      stamp,
      new Date(stamp).toISOString(),
      platformId
    );
    return;
  }
  const seed = PLATFORM_SEED.find((s) => s.slug === platformId);
  db.prepare(
      `INSERT INTO platforms_catalog
      (slug, display_name, short_code, package_name, brand_color_hex, icon_url, preset_icon,
       default_fee_pct, notification_parser_profile, supports_robot, is_active, sort_order,
       keywords, min_fare_brl, max_fare_brl, logo_b64, created_at_ms, updated_at_ms, updated_by,
       short_name, accent_color, parser_rules_json, active, is_dynamic, version, updated_at)
     VALUES (?, ?, ?, ?, ?, NULL, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL, ?, ?, ?, ?, 0, 1, ?)`
  ).run(
    platformId,
    legacy.name,
    seed?.shortCode ?? platformId.slice(0, 3).toUpperCase(),
    legacy.package_name,
    seed?.brandColorHex ?? '#94A3B8',
    legacy.logo?.startsWith('preset:') ? legacy.logo.slice(7) : seed?.presetIcon ?? 'layers',
    seed?.defaultFeePct ?? 0,
    JSON.stringify(seed?.parser ?? PARSER_DEFAULT(['Aceitar'])),
    legacy.mode === 'auto' ? 1 : 0,
    legacy.active ? 1 : 0,
    seed?.sortOrder ?? 500,
    legacy.keywords,
    legacy.min_fare_brl,
    legacy.max_fare_brl,
    legacy.logo_b64,
    stamp,
    stamp,
    seed?.shortCode ?? platformId.slice(0, 3).toUpperCase(),
    seed?.brandColorHex ?? '#94A3B8',
    JSON.stringify(seed?.parser ?? PARSER_DEFAULT(['Aceitar'])),
    legacy.active ? 1 : 0,
    new Date(stamp).toISOString()
  );
}

/**
 * Seed idempotente: 7 plataformas atuais ganham linha no catálogo sem
 * sobrescrever edições posteriores do ADM. Linhas legadas desconhecidas são
 * preservadas e migradas com valores neutros.
 */
export function seedPlatformCatalog(db: RodaDb): void {
  const stamp = nowMs();
  const insert = db.prepare(
    `INSERT INTO platforms_catalog
      (slug, display_name, short_code, package_name, brand_color_hex, icon_url, preset_icon,
       default_fee_pct, notification_parser_profile, supports_robot, is_active, sort_order,
       keywords, min_fare_brl, max_fare_brl, logo_b64, created_at_ms, updated_at_ms, updated_by)
     VALUES (?, ?, ?, ?, ?, NULL, ?, ?, ?, ?, 1, ?, ?, NULL, NULL, NULL, ?, ?, NULL)
     ON CONFLICT(slug) DO NOTHING`
  );
  for (const p of PLATFORM_SEED) {
    insert.run(
      p.slug,
      p.displayName,
      p.shortCode,
      p.packageName,
      p.brandColorHex,
      p.presetIcon,
      p.defaultFeePct,
      JSON.stringify(p.parser),
      p.supportsRobot,
      p.sortOrder,
      p.keywords,
      stamp,
      stamp
    );
  }
  const legacyRows = db.prepare('SELECT id FROM platforms').all() as Array<{ id: string }>;
  for (const row of legacyRows) {
    const exists = db.prepare('SELECT 1 FROM platforms_catalog WHERE slug = ?').get(row.id);
    if (!exists) syncLegacyToCatalog(db, row.id);
  }
  // Espelha as flags atuais do legado só para seeds recém-criados. Se o ADM
  // desativou no catálogo, o legado foi atualizado junto e não há divergência.
  const catalogRows = db.prepare('SELECT * FROM platforms_catalog').all() as unknown as PlatformCatalogRow[];
  for (const row of catalogRows) syncCatalogToLegacy(db, row);
}

export function listCatalog(db: RodaDb, options?: { activeOnly?: boolean }): PlatformCatalogRow[] {
  // Compatibilidade com rotas legadas/testes que inserem direto em `platforms`:
  // qualquer linha legada ainda ausente no catálogo é migrada na leitura.
  const missingLegacy = db
    .prepare(
      `SELECT p.id FROM platforms p
        LEFT JOIN platforms_catalog c ON c.slug = p.id
        WHERE c.slug IS NULL`
    )
    .all() as Array<{ id: string }>;
  for (const row of missingLegacy) syncLegacyToCatalog(db, row.id);
  const sql = options?.activeOnly
    ? 'SELECT * FROM platforms_catalog WHERE is_active = 1 ORDER BY sort_order, display_name'
    : 'SELECT * FROM platforms_catalog ORDER BY sort_order, display_name';
  return db.prepare(sql).all() as unknown as PlatformCatalogRow[];
}

/** Catálogo que o app deve enxergar. Admin de app vê todas as ativas. */
export function listCatalogForApp(
  db: RodaDb,
  options: { driverId?: string | null; isAdmin?: boolean } = {}
): Array<Record<string, unknown>> {
  const rows = listCatalog(db, { activeOnly: true });
  let visible = rows;
  if (options.driverId && !options.isAdmin) {
    const links = db
      .prepare(
        `SELECT p.id, dp.enabled
           FROM platforms p
           JOIN driver_platforms dp ON dp.platform_id = p.id AND dp.driver_id = ?
          WHERE p.active = 1`
      )
      .all(options.driverId) as Array<{ id: string; enabled: number }>;
    if (links.length > 0) {
      const enabled = new Set(links.filter((l) => l.enabled === 1).map((l) => l.id));
      visible = rows.filter((r) => enabled.has(r.slug));
    }
  }
  return visible.map((row) => ({
    ...platformRowToApi(row),
    enabledForDriver: true,
    available: true,
  }));
}

export interface CatalogMetrics {
  slug: string;
  offers: number;
  accepted: number;
  acceptanceRate: number | null;
  offeredPerKm: number | null;
  realPerKm: number | null;
  avgDistortionPct: number | null;
  alerts: number;
}

export function catalogMetrics(db: RodaDb, sinceMs = Date.now() - 30 * 86400_000): Record<string, CatalogMetrics> {
  const rows = db
    .prepare(
      `SELECT platform_slug AS slug,
              COUNT(*) AS offers,
              SUM(CASE WHEN accepted = 1 OR outcome = 'accepted' THEN 1 ELSE 0 END) AS accepted,
              SUM(offered_fare_brl) AS fare_sum,
              SUM(CASE WHEN offered_total_km > 0 THEN offered_total_km ELSE 0 END) AS km_sum,
              SUM(CASE WHEN gps_actual_km > 0 THEN offered_fare_brl ELSE 0 END) AS real_fare_sum,
              SUM(CASE WHEN gps_actual_km > 0 THEN gps_actual_km ELSE 0 END) AS real_km_sum,
              AVG(CASE WHEN gps_distortion_pct IS NOT NULL AND ABS(gps_distortion_pct) > 15 THEN gps_distortion_pct END) AS avg_distortion,
              SUM(CASE WHEN gps_distortion_pct IS NOT NULL AND ABS(gps_distortion_pct) > 15 THEN 1 ELSE 0 END) AS alerts
         FROM offer_telemetry_events
        WHERE captured_at_ms >= ? AND COALESCE(is_duplicate,0) = 0
        GROUP BY platform_slug`
    )
    .all(sinceMs) as Array<{
    slug: string;
    offers: number;
    accepted: number;
    fare_sum: number;
    km_sum: number;
    real_fare_sum: number;
    real_km_sum: number;
    avg_distortion: number | null;
    alerts: number;
  }>;
  const out: Record<string, CatalogMetrics> = {};
  for (const r of rows) {
    out[r.slug] = {
      slug: r.slug,
      offers: r.offers,
      accepted: r.accepted,
      acceptanceRate: r.offers > 0 ? r.accepted / r.offers : null,
      offeredPerKm: r.km_sum > 0 ? r.fare_sum / r.km_sum : null,
      realPerKm: r.real_km_sum > 0 ? r.real_fare_sum / r.real_km_sum : null,
      avgDistortionPct: r.avg_distortion,
      alerts: r.alerts,
    };
  }
  return out;
}

export function newCatalogRow(params: {
  slug: string;
  displayName: string;
  shortCode: string;
  packageName: string;
  brandColorHex: string;
  presetIcon?: string | null;
  iconUrl?: string | null;
  defaultFeePct: number;
  notificationParserProfile: unknown;
  supportsRobot: boolean;
  isActive: boolean;
  sortOrder: number;
  keywords?: string | null;
  minFareBrl?: number | null;
  maxFareBrl?: number | null;
  logoB64?: string | null;
  updatedBy?: string | null;
  nowMs?: number;
}): PlatformCatalogRow {
  const stamp = params.nowMs ?? nowMs();
  return {
    slug: sanitizePlatformSlug(params.slug),
    display_name: params.displayName,
    short_code: params.shortCode,
    package_name: params.packageName,
    brand_color_hex: params.brandColorHex,
    icon_url: params.iconUrl ?? null,
    preset_icon: params.presetIcon ?? null,
    default_fee_pct: params.defaultFeePct,
    notification_parser_profile: JSON.stringify(params.notificationParserProfile ?? {}),
    supports_robot: params.supportsRobot ? 1 : 0,
    is_active: params.isActive ? 1 : 0,
    sort_order: params.sortOrder,
    keywords: params.keywords ?? null,
    min_fare_brl: params.minFareBrl ?? null,
    max_fare_brl: params.maxFareBrl ?? null,
    logo_b64: params.logoB64 ?? null,
    created_at_ms: stamp,
    updated_at_ms: stamp,
    updated_by: params.updatedBy ?? null,
    short_name: params.shortCode,
    accent_color: params.brandColorHex,
    parser_rules_json: JSON.stringify(params.notificationParserProfile ?? {}),
    active: params.isActive ? 1 : 0,
    is_dynamic: 0,
    version: 1,
    updated_at: new Date(stamp).toISOString(),
    card_variants_json: '[]',
  };
}

/**
 * Variantes de card de uma mesma plataforma (ex.: Ji-Paraná e Porto Velho
 * mostram o mesmo app com layouts diferentes). Cada variante guarda regras
 * declarativas próprias e é sincronizada junto com o catálogo.
 */
export function parsePlatformCardVariants(raw: string | null | undefined): Array<Record<string, unknown>> {
  if (!raw) return [];
  try {
    const parsed = JSON.parse(String(raw));
    if (!Array.isArray(parsed)) return [];
    return parsed
      .filter((v) => v && typeof v === 'object' && !Array.isArray(v))
      .slice(0, 16)
      .map((v) => v as Record<string, unknown>);
  } catch {
    return [];
  }
}

/**
 * Aplica a análise validada de um card à plataforma existente. A versão do
 * catálogo sobe e o app recebe a atualização pela sincronização versionada.
 */
export function applyAnalyzedCardUpdate(
  db: RodaDb,
  params: {
    slug: string;
    variantLabel: string;
    cityHint?: string | null;
    parserRules: Record<string, unknown>;
    recommendedAction: 'add_variant' | 'replace_primary' | 'ignore';
    captureId?: string | null;
    confidence?: number | null;
    reasoning?: string | null;
    actorId?: string | null;
  }
): { ok: true; action: 'added' | 'replaced' | 'ignored'; variantId: string | null; catalogVersion: number } | { ok: false; error: string } {
  const row = db.prepare('SELECT * FROM platforms_catalog WHERE slug = ?').get(params.slug) as PlatformCatalogRow | undefined;
  if (!row) return { ok: false, error: 'PLATFORM_NOT_FOUND' };
  if (params.recommendedAction === 'ignore') {
    return { ok: true, action: 'ignored', variantId: null, catalogVersion: Number(row.version || 1) };
  }
  const stamp = Date.now();
  const nowIso = new Date(stamp).toISOString();
  const existingVariants = parsePlatformCardVariants(row.card_variants_json);
  const label = String(params.variantLabel || params.cityHint || 'Variante').trim().slice(0, 80) || 'Variante';
  const cityHint = params.cityHint ? String(params.cityHint).trim().slice(0, 80) : null;
  const normalizedKey = `${label}|${cityHint || ''}`.toLowerCase();
  const variantId = `card-${crypto.createHash('sha1').update(normalizedKey).digest('hex').slice(0, 10)}`;
  const variant: Record<string, unknown> = {
    id: variantId,
    label,
    city_hint: cityHint,
    cityHint,
    parser_rules_json: params.parserRules,
    active: true,
    capture_id: params.captureId ?? null,
    confidence: typeof params.confidence === 'number' ? params.confidence : null,
    reasoning: params.reasoning ? String(params.reasoning).slice(0, 800) : null,
    updated_at: nowIso,
  };
  let action: 'added' | 'replaced' = params.recommendedAction === 'replace_primary' ? 'replaced' : 'added';
  if (params.recommendedAction === 'replace_primary') {
    db.prepare(
      `UPDATE platforms_catalog
          SET parser_rules_json = ?, notification_parser_profile = ?, version = COALESCE(version, 1) + 1,
              updated_at_ms = ?, updated_at = ?, updated_by = ?, card_variants_json = ?
        WHERE slug = ?`
    ).run(
      JSON.stringify(params.parserRules), JSON.stringify(params.parserRules), stamp, nowIso,
      params.actorId ?? null, JSON.stringify(existingVariants), params.slug
    );
  } else {
    const next = existingVariants.filter((v) => String(v.id || '') !== variantId && String(v.label || '').toLowerCase() !== label.toLowerCase());
    next.push(variant);
    db.prepare(
      `UPDATE platforms_catalog
          SET card_variants_json = ?, version = COALESCE(version, 1) + 1,
              updated_at_ms = ?, updated_at = ?, updated_by = ?
        WHERE slug = ?`
    ).run(JSON.stringify(next.slice(-16)), stamp, nowIso, params.actorId ?? null, params.slug);
  }
  const updated = db.prepare('SELECT * FROM platforms_catalog WHERE slug = ?').get(params.slug) as PlatformCatalogRow | undefined;
  // actorId vem do painel/IA como nome de usuário, não é o id da tabela de
  // admins referenciado por platforms.updated_by; o espelho legado fica sem FK.
  if (updated) syncCatalogToLegacy(db, updated, null);
  const catalogVersion = bumpPlatformsCatalogVersion(db);
  return { ok: true, action, variantId, catalogVersion };
}

/** Cria um id estável para logs de auditoria sem expor dados sensíveis. */
export function stableAuditId(prefix: string): string {
  return `${prefix}-${crypto.randomUUID()}`;
}
