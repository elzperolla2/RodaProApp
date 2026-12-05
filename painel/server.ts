import 'dotenv/config';
import fs from 'node:fs';
import path from 'node:path';
import express from 'express';
import { createServer as createViteServer } from 'vite';
import { createApp } from './server/app.ts';
import { restoreDatabaseIfNeeded, startAutoBackup } from './server/backup.ts';
import { createDatabase, ensureServerSecrets, getDatabasePath } from './server/db.ts';
import { seedDatabaseIfEmpty } from './server/seed.ts';

async function startServer() {
  const dbPath = getDatabasePath();

  // Restaura o snapshot mais recente (hospedagens efemeras perdem o disco ao reiniciar).
  await restoreDatabaseIfNeeded(dbPath);

  const db = createDatabase(dbPath);
  ensureServerSecrets(db);
  seedDatabaseIfEmpty(db);
  startAutoBackup(
    () => db,
    dbPath,
    Math.max(15, Number(process.env.BACKUP_INTERVAL_SECONDS || 60)) * 1000
  );

  const app = createApp(db);
  const port = Number(process.env.PORT || 3000);
  const isProd = process.env.NODE_ENV === 'production';

  if (!isProd) {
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

  // Atalho legado de download: redireciona para a rota oficial, que resolve o
  // APK em painel/data/uploads/releases (ou no Postgres) sem caminhos externos.
  app.get('/download/apk', (_req, res) => {
    res.redirect(302, '/api/v1/app/latest.apk');
  });

  app.listen(port, '0.0.0.0', () => {
    console.log(`RodaPro 2.0 (RodaNorte) servidor ativo na porta ${port}`);
    console.log(`Download APK: http://localhost:${port}/download/apk`);
  });
}

startServer().catch((err) => {
  console.error('Erro ao iniciar servidor RodaPro:', err);
  process.exit(1);
});
