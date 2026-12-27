import 'dotenv/config';
import fs from 'node:fs';
import path from 'node:path';
import express from 'express';
import { createApp, notFoundHandler } from './server/app.ts';
import { restoreDatabaseIfNeeded, startAutoBackup } from './server/backup.ts';
import { createDatabase, ensureServerSecrets, getDatabasePath } from './server/db.ts';
import { logError, logInfo, logWarn, pruneOldLogs } from './server/logger.ts';
import { seedDatabaseIfEmpty } from './server/seed.ts';
import { startCalibrationScheduler } from './server/calibration.ts';

// Falhas fora do ciclo de requisição (promessas soltas, exceções de runtime)
// precisam aparecer no log do servidor antes de o processo morrer.
process.on('uncaughtException', (err) => {
  logError('process.uncaught_exception', {
    errorName: err?.name,
    errorMessage: err?.message,
    stack: err?.stack,
  });
  setTimeout(() => process.exit(1), 150);
});

process.on('unhandledRejection', (reason) => {
  const err = reason instanceof Error ? reason : new Error(String(reason));
  logWarn('process.unhandled_rejection', { errorName: err.name, errorMessage: err.message });
});

async function startServer() {
  const dbPath = getDatabasePath();

  const removedLogs = pruneOldLogs();
  setInterval(() => pruneOldLogs(), 6 * 3600_000).unref();
  logInfo('server.start', {
    node: process.version,
    environment: process.env.NODE_ENV || 'development',
    logsPruned: removedLogs,
  });

  // Restaura o snapshot mais recente (hospedagens efemeras perdem o disco ao reiniciar).
  const restore = await restoreDatabaseIfNeeded(dbPath);
  if (restore.status === 'failed' || restore.status === 'timeout') {
    logError('backup.restore_failed', {
      status: restore.status,
      error: restore.status === 'failed' ? restore.error : 'timeout',
    });
    // Nunca sobe com banco vazio quando o snapshot pode existir: o primeiro
    // backup automatico sobrescreveria o ultimo estado bom no Supabase.
    throw new Error(
      `Restauração do backup falhou (${restore.status}). O servidor não iniciou para ` +
        'não sobrescrever o snapshot remoto. Verifique BACKUP_DATABASE_URL/rede e tente novamente.'
    );
  }
  if (restore.status === 'restored') {
    logInfo('backup.restored', { bytes: restore.bytes });
  } else if (restore.status === 'no_snapshot') {
    logInfo('backup.no_snapshot');
  }

  const db = createDatabase(dbPath);
  ensureServerSecrets(db);
  seedDatabaseIfEmpty(db);
  startCalibrationScheduler(db);
  startAutoBackup(
    () => db,
    dbPath,
    Math.max(15, Number(process.env.BACKUP_INTERVAL_SECONDS || 60)) * 1000
  );

  const app = createApp(db, { notFound: false });
  const port = Number(process.env.PORT || 3000);
  const isProd = process.env.NODE_ENV === 'production';

  // Atalho legado de download: precisa vir antes do frontend para não ser
  // capturado pelo fallback do SPA. A rota oficial resolve o APK em
  // painel/data/uploads/releases (ou no Postgres) sem caminhos externos.
  app.get('/download/apk', (_req, res) => {
    res.redirect(302, '/api/v1/app/latest.apk');
  });

  // Rotas /api não mapeadas continuam em JSON, mesmo com o SPA no comando.
  app.use('/api', notFoundHandler);

  if (!isProd) {
    const { createServer: createViteServer } = await import('vite');
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distDir = path.resolve(process.cwd(), 'dist');
    if (fs.existsSync(distDir)) {
      app.use(express.static(distDir));
      app.get('*', (req, res, next) => {
        if (req.path.startsWith('/api/')) return next();
        res.sendFile(path.join(distDir, 'index.html'));
      });
    }
  }

  // Último middleware: 404 JSON para o que não for API nem arquivo do frontend.
  app.use(notFoundHandler);

  app.listen(port, '0.0.0.0', () => {
    console.log(`Roda Norte (RodaNorte) servidor ativo na porta ${port}`);
    console.log(`Download APK: http://localhost:${port}/download/apk`);
  });
}

startServer().catch((err) => {
  console.error('Erro ao iniciar servidor Roda Norte:', err);
  process.exit(1);
});
