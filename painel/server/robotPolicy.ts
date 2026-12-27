import crypto from 'node:crypto';
import type { AppTokenPayload } from './crypto.ts';
import type { RodaDb } from './db.ts';
import {
  ROBOT_DELAY_MAX_MS,
  ROBOT_DELAY_MIN_MS,
  ROBOT_JITTER_MAX_MS,
  sanitizePlatformSlug,
} from '../shared/adaptive.ts';

export const FACTORY_LOCK_REASON = 'Aguardando liberação do administrador';

export interface RobotPlanRow {
  id: string;
  display_name: string;
  priority_rank: number;
  default_robot_delay_ms: number;
  default_robot_jitter_ms: number;
  default_robot_unlocked: number;
  is_default: number;
  is_system: number;
  active: number;
  created_at_ms: number;
  updated_at_ms: number;
}

export const ROBOT_PLAN_SEED: Array<{
  id: string;
  displayName: string;
  priorityRank: number;
  delayMs: number;
  jitterMs: number;
  isDefault: number;
  isSystem: number;
}> = [
  { id: 'admin', displayName: 'ADM / Prioridade Máxima', priorityRank: 0, delayMs: 0, jitterMs: 0, isDefault: 0, isSystem: 1 },
  { id: 'pro', displayName: 'Pro', priorityRank: 10, delayMs: 200, jitterMs: 0, isDefault: 0, isSystem: 0 },
  { id: 'padrao', displayName: 'Padrão', priorityRank: 50, delayMs: 600, jitterMs: 0, isDefault: 1, isSystem: 0 },
  { id: 'basico', displayName: 'Básico', priorityRank: 90, delayMs: 1200, jitterMs: 0, isDefault: 0, isSystem: 0 },
];

export function seedRobotPlans(db: RodaDb, nowMs = Date.now()): void {
  const insert = db.prepare(
    `INSERT INTO robot_plans
       (id, display_name, priority_rank, default_robot_delay_ms, default_robot_jitter_ms,
        default_robot_unlocked, is_default, is_system, active, created_at_ms, updated_at_ms)
     VALUES (?, ?, ?, ?, ?, 0, ?, ?, 1, ?, ?)
     ON CONFLICT(id) DO NOTHING`
  );
  for (const p of ROBOT_PLAN_SEED) {
    insert.run(p.id, p.displayName, p.priorityRank, p.delayMs, p.jitterMs, p.isDefault, p.isSystem, nowMs, nowMs);
  }
  // Garante exatamente um plano padrão ativo e que ADMIN nunca herde bloqueio.
  db.prepare("UPDATE robot_plans SET default_robot_unlocked = 1 WHERE id = 'admin'").run();
  const currentDefault = db
    .prepare('SELECT id FROM robot_plans WHERE is_default = 1 AND active = 1 LIMIT 1')
    .get() as { id: string } | undefined;
  if (!currentDefault) {
    db.prepare("UPDATE robot_plans SET is_default = 1 WHERE id = 'padrao'").run();
  }
}

export function isValidDelayMs(value: unknown): value is number {
  return typeof value === 'number' && Number.isInteger(value) && value >= ROBOT_DELAY_MIN_MS && value <= ROBOT_DELAY_MAX_MS;
}

export function isValidJitterMs(value: unknown): value is number {
  return typeof value === 'number' && Number.isInteger(value) && value >= 0 && value <= ROBOT_JITTER_MAX_MS;
}

export function optionalDelay(value: unknown): number | null | undefined {
  if (value === null || value === undefined || value === '') return null;
  if (typeof value === 'string' && /^\d+$/.test(value)) return isValidDelayMs(Number(value)) ? Number(value) : undefined;
  return isValidDelayMs(value) ? value : undefined;
}

export function optionalJitter(value: unknown): number | null | undefined {
  if (value === null || value === undefined || value === '') return null;
  if (typeof value === 'string' && /^\d+$/.test(value)) return isValidJitterMs(Number(value)) ? Number(value) : undefined;
  return isValidJitterMs(value) ? value : undefined;
}

export function cleanLockReason(value: unknown): string {
  return String(value ?? '')
    .replace(/[\u0000-\u001F\u007F]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
    .slice(0, 160) || FACTORY_LOCK_REASON;
}

/**
 * Admin de app é conferido SEMPRE no banco (ou no passcode de ambiente),
 * nunca por um campo enviado pelo cliente. A linha-espelho MASTER não concede
 * privilégio por si só.
 */
export function isAdminAppToken(db: RodaDb, payload: AppTokenPayload | undefined | null): boolean {
  if (!payload) return false;
  if (payload.portalType !== 'DRIVER' && (payload.portalType as string) !== 'ADMIN') return false;
  if (payload.sub === 'env-super') return Boolean((process.env.ADMIN_PASSCODE || '').trim());
  const row = db
    .prepare("SELECT id FROM admins WHERE id = ? AND active = 1 AND role IN ('super', 'admin')")
    .get(payload.sub) as { id: string } | undefined;
  return Boolean(row);
}

export function getDefaultRobotPlan(db: RodaDb): RobotPlanRow | null {
  return (
    (db.prepare('SELECT * FROM robot_plans WHERE is_default = 1 AND active = 1 ORDER BY priority_rank LIMIT 1').get() as RobotPlanRow | undefined) ??
    (db.prepare("SELECT * FROM robot_plans WHERE id = 'padrao'").get() as RobotPlanRow | undefined) ??
    null
  );
}

export function getRobotPlan(db: RodaDb, id: string | null | undefined): RobotPlanRow | null {
  if (!id) return null;
  return (db.prepare('SELECT * FROM robot_plans WHERE id = ?').get(id) as RobotPlanRow | undefined) ?? null;
}

export function getRobotPlansSafe(db: RodaDb): RobotPlanRow[] {
  return db
    .prepare('SELECT * FROM robot_plans ORDER BY priority_rank ASC, display_name COLLATE NOCASE ASC')
    .all() as unknown as RobotPlanRow[];
}

export interface EffectiveRobotPolicy {
  role: 'admin' | 'driver';
  userId: string | null;
  hwid: string | null;
  robotUnlocked: boolean;
  unlocked: boolean;
  lockReason: string | null;
  reasonCode: 'admin' | 'unlocked' | 'factory' | 'admin_locked' | 'license_disabled' | 'no_device';
  effectiveRobotDelayMs: number;
  effectiveRobotJitterMs: number;
  delayOverrideMs: number | null;
  jitterOverrideMs: number | null;
  overrideSource: 'admin' | 'device' | 'driver' | 'plan' | 'default';
  planId: string | null;
  planName: string;
  planPriorityRank: number;
  licenseRobotEnabled: boolean;
  factoryLockedByDefault: true;
  serverValidatedRole: 'admin' | 'driver';
}

/**
 * Resolve a política efetiva no servidor. O motorista nunca consegue alterar
 * delay/bloqueio por conta própria: apenas o ADM edita as colunas via rotas
 * /api/admin. Toda conta admin fica sempre liberada, com delay 0 ms.
 */
export function resolveRobotPolicy(
  db: RodaDb,
  params: { driverId?: string | null; hwid?: string | null; isAdmin?: boolean }
): EffectiveRobotPolicy {
  const isAdmin = Boolean(params.isAdmin);
  const hwid = params.hwid || null;
  const driverId = params.driverId || null;
  if (isAdmin) {
    return {
      role: 'admin',
      userId: driverId,
      hwid,
      robotUnlocked: true,
      unlocked: true,
      lockReason: null,
      reasonCode: 'admin',
      effectiveRobotDelayMs: 0,
      effectiveRobotJitterMs: 0,
      delayOverrideMs: null,
      jitterOverrideMs: null,
      overrideSource: 'admin',
      planId: 'admin',
      planName: 'ADM / Prioridade Máxima',
      planPriorityRank: 0,
      licenseRobotEnabled: true,
      factoryLockedByDefault: true,
      serverValidatedRole: 'admin',
    };
  }

  type DriverRow = {
    id: string;
    role: string;
    robot_plan_id: string | null;
    robot_delay_override_ms: number | null;
    robot_jitter_override_ms: number | null;
  };
  type DeviceRow = {
    hwid_hash: string;
    driver_id: string | null;
    robot_unlocked: number;
    robot_lock_reason: string | null;
    robot_delay_override_ms: number | null;
    robot_jitter_override_ms: number | null;
    license_key_prefix: string | null;
  };

  let device: DeviceRow | undefined;
  if (hwid) {
    device = db
      .prepare(
        `SELECT hwid_hash, driver_id, robot_unlocked, robot_lock_reason,
                robot_delay_override_ms, robot_jitter_override_ms, license_key_prefix
           FROM devices WHERE hwid_hash = ?`
      )
      .get(hwid) as DeviceRow | undefined;
  }
  let driver: DriverRow | undefined;
  if (driverId) {
    driver = db
      .prepare(
        `SELECT id, role, robot_plan_id, robot_delay_override_ms, robot_jitter_override_ms
           FROM drivers WHERE id = ?`
      )
      .get(driverId) as DriverRow | undefined;
  } else if (device?.driver_id) {
    driver = db
      .prepare(
        `SELECT id, role, robot_plan_id, robot_delay_override_ms, robot_jitter_override_ms
           FROM drivers WHERE id = ?`
      )
      .get(device.driver_id) as DriverRow | undefined;
  }

  const selectedPlan =
    (driver?.robot_plan_id ? getRobotPlan(db, driver.robot_plan_id) : null) ??
    getDefaultRobotPlan(db) ??
    null;
  const plan = selectedPlan
    ? selectedPlan.active
      ? selectedPlan
      : getDefaultRobotPlan(db) ?? selectedPlan
    : null;

  // Licença desligada pelo ADM é um kill-switch adicional do robô.
  let licenseRobotEnabled = true;
  const lic = db
    .prepare(
      `SELECT robot_enabled FROM licenses
        WHERE revoked = 0 AND (? IS NULL OR driver_id = ?)
        ORDER BY CASE WHEN driver_id = ? THEN 0 ELSE 1 END, created_at DESC LIMIT 1`
    )
    .get(driver?.id ?? driverId ?? null, driver?.id ?? driverId ?? null, driver?.id ?? driverId ?? null) as
    | { robot_enabled: number | null }
    | undefined;
  if (lic) licenseRobotEnabled = lic.robot_enabled !== 0;

  const deviceOverride = device?.robot_delay_override_ms;
  const driverOverride = driver?.robot_delay_override_ms;
  let effectiveRobotDelayMs: number;
  let overrideSource: EffectiveRobotPolicy['overrideSource'];
  if (typeof deviceOverride === 'number' && Number.isFinite(deviceOverride)) {
    effectiveRobotDelayMs = Math.trunc(deviceOverride);
    overrideSource = 'device';
  } else if (typeof driverOverride === 'number' && Number.isFinite(driverOverride)) {
    effectiveRobotDelayMs = Math.trunc(driverOverride);
    overrideSource = 'driver';
  } else if (plan && typeof plan.default_robot_delay_ms === 'number') {
    effectiveRobotDelayMs = plan.default_robot_delay_ms;
    overrideSource = 'plan';
  } else {
    effectiveRobotDelayMs = 600;
    overrideSource = 'default';
  }
  effectiveRobotDelayMs = Math.min(ROBOT_DELAY_MAX_MS, Math.max(ROBOT_DELAY_MIN_MS, effectiveRobotDelayMs));

  const deviceJitter = device?.robot_jitter_override_ms;
  const driverJitter = driver?.robot_jitter_override_ms;
  let effectiveRobotJitterMs = 0;
  if (typeof deviceJitter === 'number' && Number.isFinite(deviceJitter)) {
    effectiveRobotJitterMs = Math.trunc(deviceJitter);
  } else if (typeof driverJitter === 'number' && Number.isFinite(driverJitter)) {
    effectiveRobotJitterMs = Math.trunc(driverJitter);
  } else if (plan) {
    effectiveRobotJitterMs = Math.trunc(plan.default_robot_jitter_ms || 0);
  }
  effectiveRobotJitterMs = Math.min(ROBOT_JITTER_MAX_MS, Math.max(0, effectiveRobotJitterMs));

  // Só o ADM libera. O plano NUNCA desbloqueia sozinho; o espelho MASTER não
  // é um admin de app (isAdmin é calculado no banco pela rota).
  const unlockedByAdmin = device?.robot_unlocked === 1;
  const unlocked = Boolean(device && unlockedByAdmin && licenseRobotEnabled);
  let lockReason: string | null = null;
  let reasonCode: EffectiveRobotPolicy['reasonCode'] = 'factory';
  if (!device) {
    lockReason = FACTORY_LOCK_REASON;
    reasonCode = 'no_device';
  } else if (!licenseRobotEnabled) {
    lockReason = 'Robô desativado pela licença. Fale com o administrador.';
    reasonCode = 'license_disabled';
  } else if (!unlockedByAdmin) {
    lockReason = cleanLockReason(device.robot_lock_reason);
    reasonCode = 'factory';
  } else {
    reasonCode = 'unlocked';
  }

  return {
    role: 'driver',
    userId: driver?.id ?? driverId,
    hwid,
    robotUnlocked: unlocked,
    unlocked,
    lockReason,
    reasonCode,
    effectiveRobotDelayMs,
    effectiveRobotJitterMs,
    delayOverrideMs: typeof deviceOverride === 'number' ? deviceOverride : null,
    jitterOverrideMs: typeof deviceJitter === 'number' ? deviceJitter : null,
    overrideSource,
    planId: plan?.id ?? null,
    planName: plan?.display_name ?? 'Padrão',
    planPriorityRank: plan?.priority_rank ?? 999,
    licenseRobotEnabled,
    factoryLockedByDefault: true,
    serverValidatedRole: 'driver',
  };
}

export function auditRobotPolicyChange(
  db: RodaDb,
  params: {
    actorId?: string | null;
    actorName?: string | null;
    actorRole?: string | null;
    action: string;
    meta?: Record<string, unknown> | null;
  }
): void {
  const now = Date.now();
  const iso = new Date(now).toISOString();
  db.prepare(
    `INSERT INTO panel_logs (id, actor_id, actor_name, actor_role, action, flag, meta, ts, created_at)
     VALUES (?, ?, ?, ?, ?, 'ROBOT', ?, ?, ?)`
  ).run(
    crypto.randomUUID(),
    params.actorId ?? null,
    params.actorName ?? 'Sistema',
    params.actorRole ?? 'system',
    params.action,
    params.meta ? JSON.stringify(params.meta) : null,
    now,
    iso
  );
}

export function validatePlanId(value: unknown): string | null {
  const slug = sanitizePlatformSlug(value);
  return slug.length >= 2 && slug.length <= 32 ? slug : null;
}
