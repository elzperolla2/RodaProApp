// RodaPro 2.0 (RodaNorte) — Domínio compartilhado, RBAC, Regras de Rentabilidade e Chaves

export type AdminRole =
  | 'super'
  | 'admin'
  | 'operator'
  | 'finance'
  | 'support'
  | 'whitelabel';

export type LicensePlan =
  | 'trial1day'
  | 'trial'
  | 'weekly'
  | 'monthly'
  | '3months'
  | '6months'
  | 'yearly'
  | 'lifetime'
  | 'custom';

export type LicenseStatus = 'unused' | 'active' | 'expired' | 'revoked';

export type NavSection =
  | 'dashboard'
  | 'drivers'
  | 'licenses'
  | 'platforms'
  | 'offers'
  | 'rides-data'
  | 'shift-history'
  | 'devices'
  | 'captures'
  | 'app-config'
  | 'mural'
  | 'financeiro'
  | 'admins'
  | 'logs';

export interface LicensePlanMeta {
  id: LicensePlan;
  label: string;
  days: number | null;
  defaultPriceBrl: number;
}

export const LICENSE_PLANS: LicensePlanMeta[] = [
  { id: 'trial1day', label: 'Teste (1 dia)', days: 1, defaultPriceBrl: 0 },
  { id: 'trial', label: 'Teste (3 dias)', days: 3, defaultPriceBrl: 0 },
  { id: 'weekly', label: 'Semanal', days: 7, defaultPriceBrl: 19.9 },
  { id: 'monthly', label: 'Mensal', days: 30, defaultPriceBrl: 49.9 },
  { id: '3months', label: '3 Meses', days: 90, defaultPriceBrl: 129.9 },
  { id: '6months', label: '6 Meses', days: 180, defaultPriceBrl: 239.9 },
  { id: 'yearly', label: 'Anual', days: 365, defaultPriceBrl: 419.9 },
  { id: 'lifetime', label: 'Vitalícia', days: null, defaultPriceBrl: 899.0 },
  { id: 'custom', label: 'Dias personalizados', days: 30, defaultPriceBrl: 49.9 },
];

export const ROLE_LABELS: Record<AdminRole, string> = {
  super: 'Super Admin',
  admin: 'Administrador',
  operator: 'Operador',
  finance: 'Financeiro',
  support: 'Suporte',
  whitelabel: 'Whitelabel',
};

export const ROLE_PERMISSIONS: Record<AdminRole, Set<NavSection>> = {
  super: new Set([
    'dashboard',
    'drivers',
    'licenses',
    'platforms',
    'offers',
    'rides-data',
    'shift-history',
    'devices',
    'captures',
    'app-config',
    'mural',
    'financeiro',
    'admins',
    'logs',
  ]),
  admin: new Set([
    'dashboard',
    'drivers',
    'licenses',
    'platforms',
    'offers',
    'rides-data',
    'shift-history',
    'devices',
    'captures',
    'app-config',
    'mural',
    'financeiro',
    'logs',
  ]),
  operator: new Set([
    'dashboard',
    'drivers',
    'platforms',
    'offers',
    'rides-data',
    'shift-history',
    'devices',
    'captures',
    'app-config',
    'mural',
  ]),
  finance: new Set(['dashboard', 'licenses', 'financeiro', 'shift-history']),
  support: new Set(['dashboard', 'drivers', 'devices', 'captures', 'offers', 'mural']),
  whitelabel: new Set(['licenses']),
};

export function canAccessSection(role: AdminRole, section: NavSection): boolean {
  return ROLE_PERMISSIONS[role]?.has(section) ?? false;
}

export function canDeleteLicense(role: AdminRole): boolean {
  return role === 'super';
}

export function canManageAdmins(role: AdminRole): boolean {
  return role === 'super';
}

export function canResetDriverPassword(role: AdminRole): boolean {
  return role === 'super' || role === 'admin' || role === 'operator' || role === 'support';
}

export function canEditDrivers(role: AdminRole): boolean {
  return role === 'super' || role === 'admin' || role === 'operator';
}

export function canManageLicenses(role: AdminRole): boolean {
  return role === 'super' || role === 'admin' || role === 'finance' || role === 'whitelabel';
}

// Alfabeto Crockford Base32 (sem I, L, O, U)
export const CROCKFORD_ALPHABET = '0123456789ABCDEFGHJKMNPQRSTVWXYZ';

export interface NormalizedLicenseResult {
  valid: boolean;
  normalized?: string;
  formatted?: string;
  prefix?: string;
  error?: 'BAD_FORMAT';
}

export function normalizeAndValidateLicense(rawInput: string): NormalizedLicenseResult {
  if (!rawInput || typeof rawInput !== 'string') {
    return { valid: false, error: 'BAD_FORMAT' };
  }
  let cleaned = rawInput.toUpperCase().replace(/[^0-9A-Z]/g, '');
  // Mapear confusões comuns de leitura: O->0, I->1, L->1
  cleaned = cleaned.replace(/O/g, '0').replace(/[IL]/g, '1');

  if (cleaned.startsWith('RA') && cleaned.length === 27) {
    cleaned = cleaned.slice(2);
  }
  if (cleaned.length !== 25) {
    return { valid: false, error: 'BAD_FORMAT' };
  }

  for (let i = 0; i < cleaned.length; i++) {
    if (!CROCKFORD_ALPHABET.includes(cleaned[i])) {
      return { valid: false, error: 'BAD_FORMAT' };
    }
  }

  // Verificar checksum dos 23 primeiros chars + 2 últimos chars
  let sum = 0;
  let weight = 1; // 3^0 mod 1024
  for (let i = 0; i < 23; i++) {
    const idx = CROCKFORD_ALPHABET.indexOf(cleaned[i]);
    sum = (sum + idx * weight) % 1024;
    weight = (weight * 3) % 1024;
  }
  const c23 = CROCKFORD_ALPHABET.indexOf(cleaned[23]);
  const c24 = CROCKFORD_ALPHABET.indexOf(cleaned[24]);
  const checkVal = c23 * 32 + c24;
  const expected = ((-sum % 1024) + 1024) % 1024;

  if (checkVal !== expected) {
    return { valid: false, error: 'BAD_FORMAT' };
  }

  const groups = [
    cleaned.slice(0, 5),
    cleaned.slice(5, 10),
    cleaned.slice(10, 15),
    cleaned.slice(15, 20),
    cleaned.slice(20, 25),
  ];

  return {
    valid: true,
    normalized: cleaned,
    formatted: `RA-${groups.join('-')}`,
    prefix: `RA-${groups[0]}`,
  };
}

// Detecção de plataforma (§13):
// ownsPackage(pkg) retorna verdadeiro se pkg == package_name,
// ou pkg começa com package_name.,
// ou alguma keyword (>=3 chars) está contida em pkg (case-insensitive).
export interface PlatformMatchTarget {
  id: string;
  name: string;
  package_name: string;
  keywords?: string | null;
  mode: 'auto' | 'manual';
  active: boolean;
}

export interface PlatformMatchResult {
  matched: boolean;
  reason?: 'exact' | 'prefix' | 'keyword';
  matchedKeyword?: string;
}

export function ownsPackage(pkg: string, platform: PlatformMatchTarget): PlatformMatchResult {
  const normalizedPkg = (pkg || '').trim().toLowerCase();
  const targetPkg = (platform.package_name || '').trim().toLowerCase();
  if (!normalizedPkg || !targetPkg) return { matched: false };

  if (normalizedPkg === targetPkg) {
    return { matched: true, reason: 'exact' };
  }
  if (normalizedPkg.startsWith(`${targetPkg}.`)) {
    return { matched: true, reason: 'prefix' };
  }

  const keywords = (platform.keywords || '')
    .split('|')
    .map((k) => k.trim().toLowerCase())
    .filter((k) => k.length >= 3);

  for (const kw of keywords) {
    if (normalizedPkg.includes(kw)) {
      return { matched: true, reason: 'keyword', matchedKeyword: kw };
    }
  }

  return { matched: false };
}

// Cálculo de rentabilidade e Regra de Tempo GLOBAL (§7)
export interface ProfitabilityConfig {
  custo_por_km: number;
  rkm_min: number;
  rh_min: number;
}

export interface ProfitabilityInput {
  fareCents: number;
  pickupKm?: number | null;
  dropKm?: number | null;
  etaMin?: number | null;
  config?: Partial<ProfitabilityConfig>;
}

export type OfferVerdict = 'aceitar' | 'atenção' | 'recusar';

export interface ProfitabilityCalc {
  valor_brl: number;
  km_total: number;
  tempo_min: number | null;
  tempo_estimado: boolean;
  tempo_label: string;
  rkm: number;
  rh: number;
  custo: number;
  liquido: number;
  problemas: number;
  veredito: OfferVerdict;
  motivos: string[];
}

export function calculateProfitability(input: ProfitabilityInput): ProfitabilityCalc {
  const cfg: ProfitabilityConfig = {
    custo_por_km: input.config?.custo_por_km ?? 1.2,
    rkm_min: input.config?.rkm_min ?? 1.8,
    rh_min: input.config?.rh_min ?? 25.0,
  };

  const valor = Math.max(0, (input.fareCents || 0) / 100);
  const kmTotal = Number(((input.pickupKm || 0) + (input.dropKm || 0)).toFixed(2));

  let tempoMin: number | null = null;
  let tempoEstimado = false;
  if (input.etaMin && input.etaMin > 0) {
    tempoMin = Math.round(input.etaMin);
  } else if (kmTotal > 0) {
    // Regra de tempo GLOBAL: estimar apenas quando falta tempo mas há distância (30 km/h)
    tempoMin = Math.max(1, Math.round((kmTotal / 30) * 60));
    tempoEstimado = true;
  }

  const tempoLabel =
    tempoMin !== null ? `${tempoEstimado ? '~' : ''}${tempoMin} min` : '—';

  const rkm = kmTotal > 0 ? Number((valor / kmTotal).toFixed(2)) : 0;
  const rh = tempoMin && tempoMin > 0 ? Number((valor / (tempoMin / 60)).toFixed(2)) : 0;
  const custo = Number((kmTotal * cfg.custo_por_km).toFixed(2));
  const liquido = Number((valor - custo).toFixed(2));

  const motivos: string[] = [];
  let problemas = 0;

  if (kmTotal > 0 && rkm < cfg.rkm_min) {
    problemas++;
    motivos.push(`R$/km abaixo do mínimo (${rkm.toFixed(2)} < ${cfg.rkm_min.toFixed(2)})`);
  } else if (kmTotal === 0) {
    problemas++;
    motivos.push('Distância não informada');
  }

  if (tempoMin && rh < cfg.rh_min) {
    problemas++;
    motivos.push(`R$/h abaixo do mínimo (${rh.toFixed(2)} < ${cfg.rh_min.toFixed(2)})`);
  } else if (!tempoMin) {
    problemas++;
    motivos.push('Tempo indisponível');
  }

  if (liquido <= 0) {
    problemas++;
    motivos.push(`Lucro líquido não positivo (${liquido.toFixed(2)})`);
  }

  const veredito: OfferVerdict =
    problemas === 0 ? 'aceitar' : problemas === 1 ? 'atenção' : 'recusar';

  return {
    valor_brl: Number(valor.toFixed(2)),
    km_total: kmTotal,
    tempo_min: tempoMin,
    tempo_estimado: tempoEstimado,
    tempo_label: tempoLabel,
    rkm,
    rh,
    custo,
    liquido,
    problemas,
    veredito,
    motivos,
  };
}

// 3 Portões Anti-Falso-Positivo (§7)
export interface OfferGateResult {
  accepted: boolean;
  gateFailed?: 1 | 2 | 3 | 'hard_lock';
  reason: string;
}

export function evaluateOfferGates(
  rawText: string,
  options?: { hardLocked?: boolean; minFareBrl?: number }
): OfferGateResult {
  if (options?.hardLocked) {
    return {
      accepted: false,
      gateFailed: 'hard_lock',
      reason: 'Hard-lock pós-aceite ativo — corrida já travada até destravamento manual.',
    };
  }

  const text = (rawText || '').toLowerCase();
  const minFare = options?.minFareBrl ?? 5;

  // Portão 3: Não é home/carteira?
  const walletAnchors = ['meus ganhos', 'saldo disponível', 'solicitar saque', 'extrato', 'carteira'];
  if (walletAnchors.some((w) => text.includes(w))) {
    return {
      accepted: false,
      gateFailed: 3,
      reason: 'Rejeitado no Portão 3: âncora de tela Home/Carteira detectada.',
    };
  }

  // Portão 2: Não é tela pós-aceite?
  const postAcceptAnchors = [
    'cheguei ao local',
    'iniciar viagem',
    'finalizar viagem',
    'a caminho do passageiro',
    'aguardando passageiro',
  ];
  if (postAcceptAnchors.some((p) => text.includes(p))) {
    return {
      accepted: false,
      gateFailed: 2,
      reason: 'Rejeitado no Portão 2: tela pós-aceite (corrida em andamento).',
    };
  }

  // Portão 1: É oferta? (valor >= mínimo E distância/tempo E palavras de aceitar/recusar)
  const moneyMatch = text.match(/r\$\s*(\d+[.,]\d{2})/);
  const parsedFare = moneyMatch ? parseFloat(moneyMatch[1].replace(',', '.')) : 0;
  const hasDistanceOrTime = /(\d+[.,]?\d*\s*km|\d+\s*min)/.test(text);
  const hasActionCue = /(aceitar|recusar|confirmar|nova corrida|solicitação)/.test(text);

  if (parsedFare < minFare || !hasDistanceOrTime || !hasActionCue) {
    return {
      accepted: false,
      gateFailed: 1,
      reason: 'Rejeitado no Portão 1: faltam valor mínimo, distância/tempo ou ação de aceite/recusa.',
    };
  }

  return {
    accepted: true,
    reason: 'Aprovado nos 3 portões anti-falso-positivo.',
  };
}

// Formatação pt-BR (Moeda BRL e Fuso America/Porto_Velho UTC-4)
export function formatBRL(value: number | null | undefined): string {
  const num = Number(value ?? 0);
  return new Intl.NumberFormat('pt-BR', {
    style: 'currency',
    currency: 'BRL',
  }).format(Number.isFinite(num) ? num : 0);
}

/**
 * Nome de exibição do app a partir do versionCode.
 *
 * O esquema mudou ao longo do projeto: 251–285 = 2.8.x e 286+ = 2.9.x.
 * Quando o changelog começa com "2.9.20: ..." essa é a fonte mais confiável
 * (use `inferVersionNameFromChangelog`), porque acompanha mudanças de faixa.
 */
export function formatAppVersion(version: number, versionName?: string | null): string {
  const named = String(versionName || '')
    .trim()
    .replace(/^v/i, '');
  if (/^\d+\.\d+\.\d+$/.test(named)) return named;
  if (!Number.isFinite(version) || version <= 0) return '—';
  if (version >= 286) return `2.9.${version - 286}`;
  if (version >= 251) return `2.8.${version - 251}`;
  const major = Math.floor(version / 100);
  const minor = Math.floor((version % 100) / 10);
  const patch = version % 10;
  return `${major}.${minor}.${patch}`;
}

/** Lê "2.9.20: ..." (ou "v2.9.20 ...") do começo do changelog. */
export function inferVersionNameFromChangelog(changelog: string | null | undefined): string | null {
  const match = String(changelog || '').match(/^\s*v?(\d+\.\d+\.\d+)\b/);
  return match ? match[1] : null;
}

export function formatNumberBR(value: number | null | undefined, decimals = 2): string {
  const num = Number(value ?? 0);
  return new Intl.NumberFormat('pt-BR', {
    minimumFractionDigits: decimals,
    maximumFractionDigits: decimals,
  }).format(Number.isFinite(num) ? num : 0);
}

export function formatDateTimeRO(input: string | number | Date | null | undefined): string {
  if (!input) return '—';
  const d = typeof input === 'number' ? new Date(input) : new Date(input);
  if (Number.isNaN(d.getTime())) return '—';
  return new Intl.DateTimeFormat('pt-BR', {
    timeZone: 'America/Porto_Velho',
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(d);
}

export function formatDateRO(input: string | number | Date | null | undefined): string {
  if (!input) return '—';
  const d = typeof input === 'number' ? new Date(input) : new Date(input);
  if (Number.isNaN(d.getTime())) return '—';
  return new Intl.DateTimeFormat('pt-BR', {
    timeZone: 'America/Porto_Velho',
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
  }).format(d);
}
