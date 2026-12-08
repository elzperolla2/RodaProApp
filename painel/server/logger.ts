import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import type { NextFunction, Request, Response } from 'express';

/**
 * Log estruturado do painel RodaNorte.
 *
 * Regras de ouro:
 * - NUNCA gravar senha, token, cookie, chave de licença ou corpo de requisição.
 * - Cada linha é um JSON independente (`.jsonl`) para ser lido por ferramenta
 *   ou pelo próprio painel (Auditoria → Servidor).
 * - Um arquivo por dia, retenção configurável, poda automática.
 * - O console continua legível para quem acompanha o terminal.
 *
 * O formato é estável: `ts`, `level`, `event` e campos extras. Qualquer
 * consumidor pode ignorar campos desconhecidos.
 */

export type LogLevel = 'info' | 'warn' | 'error';

export interface LogEntry {
  ts: string;
  level: LogLevel;
  event: string;
  msg?: string;
  requestId?: string;
  [key: string]: unknown;
}

declare global {
  // eslint-disable-next-line @typescript-eslint/no-namespace
  namespace Express {
    interface Request {
      /** Correlaciona todas as linhas da mesma requisição/resposta. */
      requestId?: string;
      /** Início em `process.hrtime.bigint()` para medir a duração. */
      startedAtHr?: bigint;
    }
  }
}

const MAX_FIELD_LEN = 500;
const MAX_STACK_LEN = 4000;
const MAX_LOG_BYTES_PER_FILE = 8 * 1024 * 1024;

const SENSITIVE_KEY = /(pass(word)?|senha|token|secret|authorization|cookie|api[_-]?key|private[_-]?key|license[_-]?key|chave)/i;

export function logDir(): string {
  return path.resolve(process.env.RODAPRO_LOG_DIR || path.join(process.cwd(), 'data', 'logs'));
}

export function retentionDays(): number {
  const raw = Number(process.env.LOG_RETENTION_DAYS || 14);
  return Number.isFinite(raw) ? Math.min(365, Math.max(1, Math.floor(raw))) : 14;
}

function ensureDir(): void {
  try {
    fs.mkdirSync(logDir(), { recursive: true });
  } catch {
    // Sem disco de log o painel continua funcionando; o console segue ativo.
  }
}

function todayFileName(date = new Date()): string {
  return `server-${date.toISOString().slice(0, 10)}.jsonl`;
}

/** Remove dados sensíveis e limita strings/estruturas profundas. */
export function sanitizeFields(input: Record<string, unknown> | undefined): Record<string, unknown> {
  if (!input) return {};
  const out: Record<string, unknown> = {};
  for (const [key, value] of Object.entries(input)) {
    if (value === undefined) continue;
    if (SENSITIVE_KEY.test(key)) {
      out[key] = '[redacted]';
      continue;
    }
    if (typeof value === 'string') {
      const limit = key === 'stack' ? MAX_STACK_LEN : MAX_FIELD_LEN;
      out[key] = value.length > limit ? `${value.slice(0, limit)}…` : value;
      continue;
    }
    if (typeof value === 'number' || typeof value === 'boolean' || value === null) {
      out[key] = value;
      continue;
    }
    if (Array.isArray(value)) {
      out[key] = value
        .slice(0, 10)
        .map((item) => (typeof item === 'string' ? item.slice(0, 120) : typeof item === 'number' ? item : '[obj]'));
      continue;
    }
    if (value instanceof Error) {
      out[key] = { name: value.name, message: value.message.slice(0, MAX_FIELD_LEN) };
      continue;
    }
    try {
      const json = JSON.stringify(value);
      out[key] = json && json.length > MAX_FIELD_LEN ? `${json.slice(0, MAX_FIELD_LEN)}…` : value;
    } catch {
      out[key] = '[unserializable]';
    }
  }
  return out;
}

function consoleLine(entry: LogEntry): string {
  const extras = Object.entries(entry)
    .filter(([key]) => !['ts', 'level', 'event', 'msg'].includes(key))
    .map(([key, value]) =>
      typeof value === 'string' ? `${key}=${value}` : `${key}=${JSON.stringify(value)}`
    )
    .join(' ');
  const prefix = entry.level === 'error' ? '[error]' : entry.level === 'warn' ? '[warn]' : '[info]';
  return `${prefix} ${entry.event}${entry.msg ? ` :: ${entry.msg}` : ''}${extras ? ` ${extras}` : ''}`;
}

function writeEntry(entry: LogEntry): void {
  if (entry.level === 'error') console.error(consoleLine(entry));
  else if (entry.level === 'warn') console.warn(consoleLine(entry));
  else console.log(consoleLine(entry));

  ensureDir();
  const file = path.join(logDir(), todayFileName(new Date(entry.ts)));
  try {
    // Uma linha por append: se o processo cair, nada de log parcial fica no
    // meio de outra linha (JSONL garante recuperação linha a linha).
    fs.appendFileSync(file, `${JSON.stringify(entry)}\n`, 'utf8');
    const size = fs.statSync(file).size;
    if (size > MAX_LOG_BYTES_PER_FILE) {
      fs.renameSync(file, file.replace(/\.jsonl$/, `.${Date.now()}.jsonl`));
    }
  } catch {
    // Falha de disco não pode derrubar a operação do painel.
  }
}

export function log(level: LogLevel, event: string, fields: Record<string, unknown> = {}): LogEntry {
  const entry: LogEntry = {
    ts: new Date().toISOString(),
    level,
    event,
    ...sanitizeFields(fields),
  };
  writeEntry(entry);
  return entry;
}

export const logInfo = (event: string, fields?: Record<string, unknown>) => log('info', event, fields);
export const logWarn = (event: string, fields?: Record<string, unknown>) => log('warn', event, fields);
export const logError = (event: string, fields?: Record<string, unknown>) => log('error', event, fields);

/** Campos seguros da URL: caminho + nomes dos parâmetros (sem valores). */
export function safeRequestPath(rawUrl: string): { path: string; queryKeys: string[] } {
  const withoutQuery = String(rawUrl || '/').split('?')[0].split('#')[0];
  let queryKeys: string[] = [];
  try {
    queryKeys = [...new URL(`http://local${String(rawUrl || '/')}`).searchParams.keys()].slice(0, 20);
  } catch {
    queryKeys = [];
  }
  return { path: withoutQuery.slice(0, 300), queryKeys };
}

const STATIC_EXT = /\.(css|js|mjs|cjs|jsx|ts|tsx|map|json|png|jpe?g|webp|gif|svg|ico|woff2?|ttf|eot|webmanifest|txt)$/i;
const DEV_ASSET_PREFIX = /^\/(@|src\/|shared\/|node_modules\/|assets\/)/;

/** Middleware de correlação + log de acesso (não registra assets estáticos). */
export function requestLogger() {
  return (req: Request, res: Response, next: NextFunction) => {
    const inbound = String(req.headers['x-request-id'] || '').trim();
    req.requestId = /^[A-Za-z0-9._-]{8,64}$/.test(inbound) ? inbound : crypto.randomUUID();
    req.startedAtHr = process.hrtime.bigint();
    res.setHeader('X-Request-Id', req.requestId);

    const { path: safePath, queryKeys } = safeRequestPath(req.originalUrl || req.url);

    res.on('finish', () => {
      if (STATIC_EXT.test(safePath) || DEV_ASSET_PREFIX.test(safePath)) return;
      const durationMs = req.startedAtHr
        ? Number(process.hrtime.bigint() - req.startedAtHr) / 1_000_000
        : 0;
      const actor = res.locals.actorName || res.locals.driverRef || 'anon';
      const fields: Record<string, unknown> = {
        requestId: req.requestId,
        method: req.method,
        path: safePath,
        queryKeys,
        status: res.statusCode,
        durationMs: Math.round(durationMs * 10) / 10,
        actor,
        role: res.locals.actorRole || undefined,
        ip: req.ip || req.socket?.remoteAddress || 'unknown',
        bytes: Number(res.getHeader('content-length') || 0) || undefined,
      };
      const level: LogLevel = res.statusCode >= 500 ? 'error' : res.statusCode >= 400 ? 'warn' : 'info';
      writeEntry({
        ts: new Date().toISOString(),
        level,
        event: durationMs > 1_000 ? 'http.slow' : 'http.request',
        ...sanitizeFields(fields),
      });
    });
    return next();
  };
}

/** Marca o ator nas linhas de log da requisição (admin ou motorista/token). */
export function tagRequestActor(
  res: Response,
  actor: { id?: string | null; name?: string | null; role?: string | null }
): void {
  if (actor.name) res.locals.actorName = String(actor.name).slice(0, 80);
  if (actor.role) res.locals.actorRole = String(actor.role).slice(0, 40);
  if (actor.id) res.locals.actorId = String(actor.id).slice(0, 80);
}

export interface ServerLogQuery {
  level?: LogLevel | 'all';
  limit?: number;
  sinceMinutes?: number;
  text?: string;
}

/**
 * Lê os logs de servidor mais recentes (do dia e do anterior), do mais novo
 * para o mais antigo. Retorna no máximo `limit` linhas válidas.
 */
export function readRecentLogs(query: ServerLogQuery = {}): {
  items: LogEntry[];
  files: string[];
  truncated: boolean;
} {
  const limit = Math.min(500, Math.max(1, Number(query.limit) || 200));
  const sinceMinutes = Math.max(1, Math.min(7 * 24 * 60, Number(query.sinceMinutes) || 24 * 60));
  const cutoff = Date.now() - sinceMinutes * 60_000;
  const level = query.level && query.level !== 'all' ? query.level : null;
  const text = (query.text || '').trim().toLowerCase();

  const dir = logDir();
  let names: string[] = [];
  try {
    names = fs
      .readdirSync(dir)
      .filter((name) => /^server-\d{4}-\d{2}-\d{2}(\.\d+)?\.jsonl$/.test(name))
      .sort()
      .reverse()
      .slice(0, 3);
  } catch {
    return { items: [], files: [], truncated: false };
  }

  const collected: LogEntry[] = [];
  let truncated = false;
  for (const name of names) {
    const file = path.join(dir, name);
    let raw: string;
    try {
      raw = fs.readFileSync(file, 'utf8');
    } catch {
      continue;
    }
    const lines = raw.split(/\r?\n/);
    for (let i = lines.length - 1; i >= 0; i -= 1) {
      const line = lines[i];
      if (!line) continue;
      let entry: LogEntry;
      try {
        entry = JSON.parse(line) as LogEntry;
      } catch {
        continue;
      }
      if (!entry.ts || typeof entry.ts !== 'string') continue;
      const ts = Date.parse(entry.ts);
      if (!Number.isFinite(ts) || ts < cutoff) continue;
      if (level && entry.level !== level) continue;
      if (text) {
        const haystack = `${entry.event} ${entry.msg || ''} ${entry.path || ''} ${entry.actor || ''} ${
          entry.requestId || ''
        }`.toLowerCase();
        if (!haystack.includes(text)) continue;
      }
      if (collected.length >= limit) {
        truncated = true;
        break;
      }
      collected.push(entry);
    }
    if (collected.length >= limit) break;
  }
  return { items: collected, files: names, truncated };
}

/** Apaga arquivos de log mais antigos que a retenção configurada. */
export function pruneOldLogs(now = new Date()): number {
  const dir = logDir();
  const days = retentionDays();
  const cutoff = now.getTime() - days * 86_400_000;
  let removed = 0;
  try {
    for (const name of fs.readdirSync(dir)) {
      const match = name.match(/^server-(\d{4})-(\d{2})-(\d{2})(?:\.\d+)?\.jsonl$/);
      if (!match) continue;
      const fileDate = Date.UTC(Number(match[1]), Number(match[2]) - 1, Number(match[3]));
      if (fileDate < cutoff) {
        fs.unlinkSync(path.join(dir, name));
        removed += 1;
      }
    }
  } catch {
    return removed;
  }
  return removed;
}
