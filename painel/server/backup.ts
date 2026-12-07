import fs from 'node:fs';
import path from 'node:path';
import { Pool } from 'pg';
import type { RodaDb } from './db.ts';

/**
 * Backup automatico do banco SQLite no Postgres do Supabase.
 *
 * Motivacao: hospedagens com disco efemero apagam o banco em
 * deploy/restart/spin-down. Aqui tiramos um snapshot consistente
 * do SQLite (VACUUM INTO) e guardamos como bytea numa tabela privada do
 * Supabase. No boot (RESTORE_ON_BOOT=true) o snapshot mais recente e restaurado.
 *
 * Variaveis de ambiente:
 *  - BACKUP_DATABASE_URL: connection string do Postgres (pooler Supabase)
 *  - RESTORE_ON_BOOT: "true" para restaurar o backup ao iniciar
 *  - BACKUP_INTERVAL_SECONDS: intervalo do snapshot (padrao 60)
 */

const BACKUP_ID = 'main';
const BACKUP_TABLE = 'rodapro_private.backups';

let pool: Pool | null = null;
let timer: NodeJS.Timeout | null = null;
let running = false;

export function isBackupEnabled(): boolean {
  return (process.env.BACKUP_DATABASE_URL || '').trim().length > 0;
}

function getPool(): Pool {
  if (!pool) {
    const queryTimeoutMs = Math.max(5_000, Number(process.env.BACKUP_QUERY_TIMEOUT_MS || 15_000));
    pool = new Pool({
      connectionString: (process.env.BACKUP_DATABASE_URL || '').trim(),
      // Conexao TLS com o pooler do Supabase. O trafego e criptografado.
      // TLS validado: o backup contém segredos de sessão/assinatura.
    ssl: { rejectUnauthorized: true },
      max: 1,
      idleTimeoutMillis: 30_000,
      connectionTimeoutMillis: 8_000,
      // Nunca deixa uma query pendurada travar o boot/backup.
      query_timeout: queryTimeoutMs,
      statement_timeout: queryTimeoutMs,
    });
    pool.on('error', (err) => {
      console.error('[backup] erro no pool Postgres:', err.message);
    });
  }
  return pool;
}

function removeSqliteSidecars(basePath: string) {
  for (const suffix of ['', '-wal', '-shm']) {
    try {
      fs.rmSync(`${basePath}${suffix}`, { force: true });
    } catch {
      // ignore
    }
  }
}

/** Restaura o snapshot do Supabase no caminho local, se habilitado. */
export async function restoreDatabaseIfNeeded(dbPath: string): Promise<void> {
  if (!isBackupEnabled()) return;
  const restoreOnBoot = (process.env.RESTORE_ON_BOOT || '').trim().toLowerCase();
  if (!['1', 'true', 'yes', 'on'].includes(restoreOnBoot)) return;

  let cancelled = false;
  const hardTimeoutMs = Math.max(
    10_000,
    Number(process.env.BACKUP_RESTORE_TIMEOUT_MS || 25_000)
  );
  const timeout = new Promise<void>((resolve) => {
    const t = setTimeout(() => {
      cancelled = true;
      resolve();
    }, hardTimeoutMs);
    t.unref?.();
  });

  const doRestore = async () => {
    try {
      const res = await getPool().query(
        `SELECT data FROM ${BACKUP_TABLE} WHERE id = $1`,
        [BACKUP_ID]
      );
      if (cancelled) return;
      const data = res.rows[0]?.data as Buffer | undefined;
      if (!data || data.length === 0) {
        console.log('[backup] nenhum snapshot encontrado; iniciando com banco novo.');
        return;
      }

      fs.mkdirSync(path.dirname(dbPath), { recursive: true });
      const tmp = `${dbPath}.restore`;
      fs.writeFileSync(tmp, data);
      removeSqliteSidecars(dbPath);
      fs.renameSync(tmp, dbPath);
      console.log(`[backup] banco restaurado do Supabase (${data.length} bytes).`);
    } catch (err) {
      console.error(
        '[backup] falha ao restaurar (seguindo com banco novo):',
        err instanceof Error ? err.message : err
      );
    }
  };

  await Promise.race([doRestore(), timeout]);
  if (cancelled) {
    console.error('[backup] restore excedeu o tempo limite; seguindo sem restaurar.');
  }
}

/** Gera um snapshot consistente e envia ao Supabase. */
export async function backupNow(db: RodaDb, dbPath: string): Promise<boolean> {
  if (!isBackupEnabled() || running) return false;
  running = true;
  const snapshot = `${dbPath}.snapshot`;

  try {
    removeSqliteSidecars(snapshot);
    // VACUUM INTO gera um arquivo consistente sem depender do WAL.
    db.exec(`VACUUM INTO '${snapshot.replace(/'/g, "''")}'`);
    const data = fs.readFileSync(snapshot);
    await getPool().query(
      `INSERT INTO ${BACKUP_TABLE} (id, data, updated_at)
       VALUES ($1, $2, now())
       ON CONFLICT (id) DO UPDATE SET data = excluded.data, updated_at = now()`,
      [BACKUP_ID, data]
    );
    console.log(`[backup] snapshot enviado (${data.length} bytes).`);
    return true;
  } catch (err) {
    console.error(
      '[backup] falha ao salvar snapshot:',
      err instanceof Error ? err.message : err
    );
    return false;
  } finally {
    running = false;
    try {
      fs.rmSync(snapshot, { force: true });
    } catch {
      // ignore
    }
  }
}

/** Agenda o backup periodico e um flush final em SIGTERM/SIGINT. */
export function startAutoBackup(
  getDb: () => RodaDb,
  dbPath: string,
  intervalMs = 60_000
): void {
  if (!isBackupEnabled()) {
    console.log('[backup] desativado (defina BACKUP_DATABASE_URL para ativar).');
    return;
  }

  const run = () => {
    void backupNow(getDb(), dbPath);
  };

  run();
  timer = setInterval(run, intervalMs);
  timer.unref?.();

  const flush = () => {
    void backupNow(getDb(), dbPath).finally(() => process.exit(0));
  };
  process.once('SIGTERM', flush);
  process.once('SIGINT', flush);

  console.log(`[backup] ativo: snapshot a cada ${Math.round(intervalMs / 1000)}s.`);
}

// ---------------------------------------------------------------------------
// APK persistente: o arquivo .apk fica no Postgres (nao no disco efemero),
// garantindo que o download continue funcionando apos restarts.
// ---------------------------------------------------------------------------

const APK_TABLE = 'rodapro_private.apk_releases';

export async function saveReleaseApk(params: {
  fileName: string;
  version: number;
  sizeBytes: number;
  sha256: string;
  data: Buffer;
}): Promise<boolean> {
  if (!isBackupEnabled()) return false;
  try {
    await getPool().query(
      `INSERT INTO ${APK_TABLE} (file_name, version, size_bytes, sha256, data, updated_at)
       VALUES ($1, $2, $3, $4, $5, now())
       ON CONFLICT (file_name) DO UPDATE SET
         version = excluded.version,
         size_bytes = excluded.size_bytes,
         sha256 = excluded.sha256,
         data = excluded.data,
         updated_at = now()`,
      [params.fileName, params.version, params.sizeBytes, params.sha256, params.data]
    );
    console.log(`[apk] release ${params.fileName} persistida no Supabase.`);
    return true;
  } catch (err) {
    console.error(
      '[apk] falha ao persistir release:',
      err instanceof Error ? err.message : err
    );
    return false;
  }
}

export async function loadReleaseApk(fileName: string): Promise<Buffer | null> {
  if (!isBackupEnabled()) return null;
  try {
    const res = await getPool().query(
      `SELECT data FROM ${APK_TABLE} WHERE file_name = $1`,
      [fileName]
    );
    const data = res.rows[0]?.data as Buffer | undefined;
    return data && data.length > 0 ? data : null;
  } catch (err) {
    console.error(
      '[apk] falha ao carregar release:',
      err instanceof Error ? err.message : err
    );
    return null;
  }
}

