import assert from 'node:assert/strict';
import fs from 'node:fs';
import http from 'node:http';
import path from 'node:path';
import test from 'node:test';
import { createApp } from '../server/app.ts';
import { generateLicenseKey, signAppTokenEd25519, unsealLicenseKey, verifyAppTokenEd25519 } from '../server/crypto.ts';
import { UPLOADS_RELEASES_DIR, createDatabase, ensureServerSecrets } from '../server/db.ts';
import { seedDatabaseIfEmpty } from '../server/seed.ts';
import {
  calculateProfitability,
  canAccessSection,
  canDeleteLicense,
  canManageAdmins,
  evaluateOfferGates,
  formatAppVersion,
  inferVersionNameFromChangelog,
  normalizeAndValidateLicense,
  ownsPackage,
} from '../shared/rodapro.ts';

// Os testes não podem poluir os logs reais do painel (painel/data/logs).
// Um diretório por execução mantém a leitura de logs isolada e é removido no fim.
const TEST_LOG_DIR = path.join(process.cwd(), 'data', 'logs-test', `run-${process.pid}-${Date.now()}`);
process.env.RODAPRO_LOG_DIR = TEST_LOG_DIR;
test.after(() => {
  try {
    fs.rmSync(TEST_LOG_DIR, { recursive: true, force: true });
  } catch {
    // limpeza best-effort
  }
});

test('Chave Crockford Base32: geração, normalização, substituição e transposição', () => {
  const { rawKey, keyPrefix, keySealed } = generateLicenseKey();
  assert.match(rawKey, /^RA-[0-9A-Z]{5}-[0-9A-Z]{5}-[0-9A-Z]{5}-[0-9A-Z]{5}-[0-9A-Z]{5}$/);
  assert.equal(keyPrefix, rawKey.slice(0, 8));
  assert.equal(unsealLicenseKey(keySealed), rawKey);

  // Normalização com minúsculas, espaços e confusões O->0, I->1, L->1
  const noisy = rawKey.toLowerCase().replace(/0/g, 'o').replace(/1/g, 'i').replace(/-/g, ' ');
  const norm = normalizeAndValidateLicense(noisy);
  assert.equal(norm.valid, true);
  assert.equal(norm.formatted, rawKey);

  // Substituição de 1 caractere deve falhar checksum
  const chars = rawKey.split('');
  chars[4] = chars[4] === 'A' ? 'B' : 'A';
  const corrupted = normalizeAndValidateLicense(chars.join(''));
  assert.equal(corrupted.valid, false);
  assert.equal(corrupted.error, 'BAD_FORMAT');

  // Transposição de vizinhos distintos deve falhar checksum
  const bodyOnly = rawKey.replace(/^RA-/, '').replace(/-/g, '').split('');
  let swapped = false;
  for (let i = 0; i < 22; i++) {
    if (bodyOnly[i] !== bodyOnly[i + 1]) {
      const tmp = bodyOnly[i];
      bodyOnly[i] = bodyOnly[i + 1];
      bodyOnly[i + 1] = tmp;
      swapped = true;
      break;
    }
  }
  assert.equal(swapped, true);
  assert.equal(normalizeAndValidateLicense('RA-' + bodyOnly.join('')).valid, false);
});

test('Cálculo de rentabilidade, regra de tempo 30km/h e 3 portões', () => {
  // Semáforo VERDE (aceitar): R$ 25,00 em 10km (15 min) -> R$2.50/km, R$100/h, líquido R$13.00
  const green = calculateProfitability({
    fareCents: 2500,
    pickupKm: 1,
    dropKm: 9,
    etaMin: 15,
  });
  assert.equal(green.veredito, 'aceitar');
  assert.equal(green.rkm, 2.5);
  assert.equal(green.rh, 100);
  assert.equal(green.liquido, 13);

  // Regra de tempo GLOBAL: sem etaMin, estima 30 km/h (10 km -> 20 min)
  const est = calculateProfitability({
    fareCents: 2000,
    pickupKm: 2,
    dropKm: 8,
    etaMin: null,
  });
  assert.equal(est.tempo_estimado, true);
  assert.equal(est.tempo_min, 20);
  assert.equal(est.tempo_label, '~20 min');

  // Sem distância -> "—"
  const noDist = calculateProfitability({ fareCents: 1500, pickupKm: 0, dropKm: 0 });
  assert.equal(noDist.tempo_label, '—');
  assert.equal(noDist.veredito, 'recusar');

  // Portões anti-falso-positivo
  assert.equal(
    evaluateOfferGates('Saldo disponível R$ 420,00 | Solicitar saque').gateFailed,
    3
  );
  assert.equal(
    evaluateOfferGates('Cheguei ao local | Iniciar viagem | R$ 18,00 | 5 km').gateFailed,
    2
  );
  assert.equal(
    evaluateOfferGates('R$ 22,50 | 7,4 km | 15 min | Aceitar | Recusar').accepted,
    true
  );
  assert.equal(
    evaluateOfferGates('R$ 22,50 | 7,4 km | Aceitar', { hardLocked: true }).gateFailed,
    'hard_lock'
  );
});

test('Versão de exibição do app: faixas 2.8.x/2.9.x e nome vindo do changelog', () => {
  // VersionCodes reais já publicados (fonte: changelog do banco).
  assert.equal(formatAppVersion(204), '2.0.4');
  assert.equal(formatAppVersion(251), '2.8.0');
  assert.equal(formatAppVersion(255), '2.8.4');
  assert.equal(formatAppVersion(285), '2.8.34');
  assert.equal(formatAppVersion(286), '2.9.0');
  assert.equal(formatAppVersion(294), '2.9.8');
  assert.equal(formatAppVersion(306), '2.9.20');

  // O changelog é a fonte mais forte quando a faixa mudar (ex.: 2.10).
  assert.equal(formatAppVersion(400, '2.10.0'), '2.10.0');
  assert.equal(formatAppVersion(400, 'v2.10.0'), '2.10.0');
  assert.equal(formatAppVersion(400, 'inválido'), '2.9.114');
  assert.equal(formatAppVersion(0), '—');

  assert.equal(inferVersionNameFromChangelog('2.9.20: correcao do modulo'), '2.9.20');
  assert.equal(inferVersionNameFromChangelog('v2.9.19 - notificacao'), '2.9.19');
  assert.equal(inferVersionNameFromChangelog('Ajuste sem versão'), null);
  assert.equal(inferVersionNameFromChangelog(null), null);
});

test('ownsPackage e matriz RBAC', () => {
  const uber = {
    id: 'uber',
    name: 'Uber',
    package_name: 'com.ubercab.driver',
    keywords: 'uber|ubercab',
    mode: 'manual' as const,
    active: true,
  };
  assert.equal(ownsPackage('com.ubercab.driver', uber).reason, 'exact');
  assert.equal(ownsPackage('com.ubercab.driver.beta', uber).reason, 'prefix');
  assert.equal(ownsPackage('br.com.ubercab.test', uber).reason, 'keyword');
  assert.equal(ownsPackage('com.whatsapp', uber).matched, false);

  assert.equal(canAccessSection('whitelabel', 'licenses'), true);
  assert.equal(canAccessSection('whitelabel', 'drivers'), false);
  assert.equal(canAccessSection('operator', 'licenses'), false);
  assert.equal(canAccessSection('finance', 'financeiro'), true);
  assert.equal(canAccessSection('finance', 'drivers'), false);
  assert.equal(canDeleteLicense('super'), true);
  assert.equal(canDeleteLicense('admin'), false);
  assert.equal(canManageAdmins('super'), true);
  assert.equal(canManageAdmins('admin'), false);
});

test('API End-to-End: Bootstrap, RBAC, Licenças, Sync Idempotente, Isolamento e Prints Opt-in', async () => {
  const db = createDatabase(':memory:');
  seedDatabaseIfEmpty(db, { skipMediaFiles: true });
  const app = createApp(db);

  const server = http.createServer(app);
  await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', resolve));
  const addr = server.address() as { port: number };
  const baseUrl = `http://127.0.0.1:${addr.port}`;

  try {
    // 1. Bootstrap Super Admin + bloqueio de segundo bootstrap
    const bootRes = await fetch(`${baseUrl}/api/admin/bootstrap`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-Requested-With': 'XMLHttpRequest',
      },
      body: JSON.stringify({ username: 'supertest', password: 'Password123!' }),
    });
    assert.equal(bootRes.status, 201);
    const cookieHeader = bootRes.headers.get('set-cookie')!.split(';')[0];

    const secondBoot = await fetch(`${baseUrl}/api/admin/bootstrap`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-Requested-With': 'XMLHttpRequest',
      },
      body: JSON.stringify({ username: 'hacker', password: 'Password123!' }),
    });
    assert.equal(secondBoot.status, 409);

    // 2. Criar operador e verificar bloqueio RBAC em /api/admin/licenses
    const createOp = await fetch(`${baseUrl}/api/admin/admins`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-Requested-With': 'XMLHttpRequest',
        Cookie: cookieHeader,
      },
      body: JSON.stringify({
        username: 'operador1',
        password: 'OpPassword123!',
        role: 'operator',
      }),
    });
    assert.equal(createOp.status, 201);

    const opLogin = await fetch(`${baseUrl}/api/admin/login`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-Requested-With': 'XMLHttpRequest',
      },
      body: JSON.stringify({ username: 'operador1', password: 'OpPassword123!' }),
    });
    assert.equal(opLogin.status, 200);
    const opCookie = opLogin.headers.get('set-cookie')!.split(';')[0];

    const opTryLicenses = await fetch(`${baseUrl}/api/admin/licenses`, {
      headers: { Cookie: opCookie },
    });
    assert.equal(opTryLicenses.status, 403);

    // 2.1 Logs de servidor: acesso com permissão, filtro por nível e RBAC.
    // O handler de acesso grava no evento "finish"; pequena espera evita
    // depender do instante exato em que o socket é liberado.
    await new Promise((resolve) => setTimeout(resolve, 80));
    const logsRes = await fetch(`${baseUrl}/api/admin/logs/server?limit=100&sinceMinutes=60`, {
      headers: { Cookie: cookieHeader },
    });
    assert.equal(logsRes.status, 200);
    assert.ok(logsRes.headers.get('x-request-id'));
    const logsBody = (await logsRes.json()) as {
      items: Array<{ event: string; level: string }>;
      retentionDays: number;
    };
    assert.ok(logsBody.items.some((entry) => entry.event === 'http.request'));
    assert.ok(logsBody.retentionDays >= 1);

    const warnOnly = await fetch(
      `${baseUrl}/api/admin/logs/server?limit=100&sinceMinutes=60&level=warn`,
      { headers: { Cookie: cookieHeader } }
    );
    assert.equal(warnOnly.status, 200);
    const warnBody = (await warnOnly.json()) as { items: Array<{ level: string }> };
    assert.ok(warnBody.items.every((entry) => entry.level === 'warn'));

    const opLogs = await fetch(`${baseUrl}/api/admin/logs/server`, {
      headers: { Cookie: opCookie },
    });
    assert.equal(opLogs.status, 403);

    // Paginação inválida não pode derrubar a rota com 500.
    const badPaging = await fetch(`${baseUrl}/api/admin/logs?page=abc&pageSize=xyz`, {
      headers: { Cookie: cookieHeader },
    });
    assert.equal(badPaging.status, 200);
    const badPagingBody = (await badPaging.json()) as { page: number; pageSize: number };
    assert.equal(badPagingBody.page, 1);
    assert.equal(badPagingBody.pageSize, 25);

    // 3. Super cria chave de licença -> ativa no HWID 1 -> bloqueia HWID 2 (DEVICE_MISMATCH)
    const createLic = await fetch(`${baseUrl}/api/admin/licenses`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-Requested-With': 'XMLHttpRequest',
        Cookie: cookieHeader,
      },
      body: JSON.stringify({ plan: 'monthly', clientName: 'Teste Ji-Paraná' }),
    });
    assert.equal(createLic.status, 201);
    const licData = (await createLic.json()) as { id: string; rawKey: string };
    assert.equal(normalizeAndValidateLicense(licData.rawKey).valid, true);

    const act1 = await fetch(`${baseUrl}/api/v1/activate`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ licenseKey: licData.rawKey, hwid: 'device-a' }),
    });
    assert.equal(act1.status, 200);

    const act2 = await fetch(`${baseUrl}/api/v1/activate`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ licenseKey: licData.rawKey, hwid: 'device-b' }),
    });
    assert.equal(act2.status, 403);
    assert.equal(((await act2.json()) as { error: string }).error, 'DEVICE_MISMATCH');

    // 4. Criar dois motoristas, logar, sync idempotente e provar isolamento multi-tenant
    const drvARes = await fetch(`${baseUrl}/api/admin/drivers`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-Requested-With': 'XMLHttpRequest',
        Cookie: cookieHeader,
      },
      body: JSON.stringify({
        fullName: 'Motorista A',
        username: 'motorista.a',
        email: 'a@rodanorte.ro.br',
        phone: '(69) 99999-0001',
        password: 'DriverPass123!',
      }),
    });
    assert.equal(drvARes.status, 201);
    const drvA = (await drvARes.json()) as { id: string };

    const drvBRes = await fetch(`${baseUrl}/api/admin/drivers`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-Requested-With': 'XMLHttpRequest',
        Cookie: cookieHeader,
      },
      body: JSON.stringify({
        fullName: 'Motorista B',
        username: 'motorista.b',
        email: 'b@rodanorte.ro.br',
        phone: '(69) 99999-0002',
        password: 'DriverPass123!',
      }),
    });
    assert.equal(drvBRes.status, 201);
    const drvB = (await drvBRes.json()) as { id: string };

    // Licença própria do Motorista A: o login sem chave só vale para
    // aparelho já vinculado, então o primeiro acesso usa a chave.
    const licForA = await fetch(`${baseUrl}/api/admin/licenses`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-Requested-With': 'XMLHttpRequest',
        Cookie: cookieHeader,
      },
      body: JSON.stringify({ plan: 'monthly', clientName: 'Motorista A' }),
    });
    assert.equal(licForA.status, 201);
    const licForAData = (await licForA.json()) as { rawKey: string };

    const loginA = await fetch(`${baseUrl}/api/v1/auth/login`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        identifier: 'motorista.a',
        password: 'DriverPass123!',
        licenseKey: licForAData.rawKey,
        hwid: 'hwid-motorista-a',
      }),
    });
    assert.equal(loginA.status, 200);
    const tokenA = ((await loginA.json()) as { accessToken: string }).accessToken;

    // Notificação enviada exclusivamente para Motorista B não pode aparecer para Motorista A
    await fetch(`${baseUrl}/api/admin/notifications`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-Requested-With': 'XMLHttpRequest',
        Cookie: cookieHeader,
      },
      body: JSON.stringify({
        driverId: drvB.id,
        title: 'Privado B',
        body: 'Somente B',
      }),
    });

    const notifsA = await fetch(`${baseUrl}/api/v1/notifications`, {
      headers: { Authorization: `Bearer ${tokenA}` },
    });
    const notifsAData = (await notifsA.json()) as { items: Array<{ driver_id: string }> };
    assert.equal(notifsAData.items.length, 0);

    // Sync idempotente de corrida para Motorista A (localId = 55)
    for (let i = 0; i < 2; i++) {
      const syncRes = await fetch(`${baseUrl}/api/v1/rides/sync`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${tokenA}`,
        },
        body: JSON.stringify({
          localId: 55,
          platform: 'Uber',
          grossAmount: 22.5,
          netAmount: 18.0,
          distanceKm: 6.4,
          durationMin: 14,
        }),
      });
      assert.equal(syncRes.status, 200);
    }
    const rideCountA = (
      db.prepare('SELECT COUNT(*) as c FROM rides WHERE driver_id = ?').get(drvA.id) as {
        c: number;
      }
    ).c;
    assert.equal(rideCountA, 1);

    // 5. Prints bloqueados por padrão (403) e permitidos após habilitar diagnóstico pelo ADM
    const blockedOffer = await fetch(`${baseUrl}/api/v1/offer`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${tokenA}`,
      },
      body: JSON.stringify({
        platformId: 'uber',
        platformName: 'Uber',
        fareCents: 2100,
        pickupKm: 1.0,
        dropKm: 6.0,
        etaMin: 14,
      }),
    });
    assert.equal(blockedOffer.status, 403);

    // ADM busca lista de dispositivos, envia telemetria via /api/v1/report e habilita captura de prints
    const devsRes = await fetch(`${baseUrl}/api/admin/devices?search=motorista`, {
      headers: { Cookie: cookieHeader },
    });
    assert.equal(devsRes.status, 200);
    const devsData = (await devsRes.json()) as {
      summary: { totalDevices: number };
      items: Array<{ hwid_hash: string; driver_id: string }>;
    };
    const hwidA = devsData.items.find((d) => d.driver_id === drvA.id)!.hwid_hash;
    assert.ok(hwidA);

    const reportRes = await fetch(`${baseUrl}/api/v1/report`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${tokenA}`,
      },
      body: JSON.stringify({
        appVersion: '2.0.5',
        manufacturer: 'samsung',
        model: 'SM-S908E',
        batteryPct: 77,
        charging: true,
        accessibilityOk: true,
        overlayOk: true,
        isRooted: false,
        lat: -10.89425,
        lng: -61.92594,
        recentDecision: {
          decision: 'Accepted',
          platformId: 'uber',
          platformName: 'Uber',
          fareBrl: 24.0,
        },
      }),
    });
    assert.equal(reportRes.status, 200);

    const enableDiagRes = await fetch(`${baseUrl}/api/admin/devices/${hwidA}/flags`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-Requested-With': 'XMLHttpRequest',
        Cookie: cookieHeader,
      },
      body: JSON.stringify({ diagnosticOn: true }),
    });
    assert.equal(enableDiagRes.status, 200);

    // Agora uma plataforma ainda não cadastrada é enviada como candidata.
    const allowedOffer = await fetch(`${baseUrl}/api/v1/platform-candidates`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${tokenA}`,
      },
      body: JSON.stringify({
        packageName: 'br.com.boraja.driver',
        appLabel: 'BoraJa Motorista',
        rawText: 'BoraJa | R$ 26,00 | 1 km coleta | 7 km corrida | Aceitar',
        fareBrl: 26.0,
        totalKm: 8.0,
        durationMinutes: 16,
      }),
    });
    assert.equal(allowedOffer.status, 201);

    const candBefore = await fetch(`${baseUrl}/api/admin/platforms/captured-candidates`, {
      headers: { Cookie: cookieHeader },
    });
    assert.equal(candBefore.status, 200);
    const candBeforeData = (await candBefore.json()) as {
      items: Array<{ package_name: string; registered: boolean }>;
    };
    const boraCand = candBeforeData.items.find((c) => c.package_name === 'br.com.boraja.driver');
    assert.ok(boraCand);
    assert.equal(boraCand.registered, false);

    // Cadastra plataforma via captura e valida registered = true
    const createPlatRes = await fetch(`${baseUrl}/api/admin/platforms`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-Requested-With': 'XMLHttpRequest',
        Cookie: cookieHeader,
      },
      body: JSON.stringify({
        id: 'boraja',
        name: 'BoraJa Motorista',
        packageName: 'br.com.boraja.driver',
        keywords: 'boraja',
        mode: 'manual',
        active: true,
      }),
    });
    assert.equal(createPlatRes.status, 200);

    const candAfter = await fetch(`${baseUrl}/api/admin/platforms/captured-candidates`, {
      headers: { Cookie: cookieHeader },
    });
    const candAfterData = (await candAfter.json()) as {
      items: Array<{ package_name: string; registered: boolean }>;
    };
    assert.equal(
      candAfterData.items.find((c) => c.package_name === 'br.com.boraja.driver')?.registered,
      true
    );

    // Endpoint de monitoramento detalhado + recálculo de ofertas + limpeza/unbind
    const monitorRes = await fetch(`${baseUrl}/api/admin/devices/${hwidA}/monitor`, {
      headers: { Cookie: cookieHeader },
    });
    assert.equal(monitorRes.status, 200);
    const monitorJson = (await monitorRes.json()) as {
      device: { model: string; battery_pct: number };
      recentActivity: Array<{ decision: string }>;
      rides: Array<{ id: string }>;
    };
    assert.equal(monitorJson.device.model, 'SM-S908E');
    assert.equal(monitorJson.device.battery_pct, 77);
    assert.equal(monitorJson.recentActivity.length, 1);
    assert.equal(monitorJson.rides.length, 1);

    const calcRes = await fetch(`${baseUrl}/api/admin/offers/calc`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-Requested-With': 'XMLHttpRequest',
        Cookie: cookieHeader,
      },
      body: JSON.stringify({ custo_por_km: 1.4, rkm_min: 2.0, rh_min: 30 }),
    });
    assert.equal(calcRes.status, 200);

    const delRideRes = await fetch(`${baseUrl}/api/admin/rides/${monitorJson.rides[0].id}`, {
      method: 'DELETE',
      headers: { 'X-Requested-With': 'XMLHttpRequest', Cookie: cookieHeader },
    });
    assert.equal(delRideRes.status, 200);

    const clearHistRes = await fetch(`${baseUrl}/api/admin/devices/${hwidA}/history`, {
      method: 'DELETE',
      headers: { 'X-Requested-With': 'XMLHttpRequest', Cookie: cookieHeader },
    });
    assert.equal(clearHistRes.status, 200);

    const delOffersRes = await fetch(`${baseUrl}/api/admin/offers?driverId=${drvA.id}`, {
      method: 'DELETE',
      headers: { 'X-Requested-With': 'XMLHttpRequest', Cookie: cookieHeader },
    });
    assert.equal(delOffersRes.status, 200);

    const unbindRes = await fetch(`${baseUrl}/api/admin/devices/${hwidA}/unbind`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-Requested-With': 'XMLHttpRequest',
        Cookie: cookieHeader,
      },
      body: '{}',
    });
    assert.equal(unbindRes.status, 200);
  } finally {
    server.close();
  }
});

test('Kill-switch: revogar bloqueia na hora e restaurar no ADM desbloqueia sozinho', async () => {
  const db = createDatabase(':memory:');
  seedDatabaseIfEmpty(db, { skipMediaFiles: true });
  const app = createApp(db);

  const server = http.createServer(app);
  await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', resolve));
  const addr = server.address() as { port: number };
  const baseUrl = `http://127.0.0.1:${addr.port}`;

  try {
    const bootRes = await fetch(`${baseUrl}/api/admin/bootstrap`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Requested-With': 'XMLHttpRequest' },
      body: JSON.stringify({ username: 'killswitch', password: 'Password123!' }),
    });
    assert.equal(bootRes.status, 201);
    const cookieHeader = bootRes.headers.get('set-cookie')!.split(';')[0];

    const createLic = await fetch(`${baseUrl}/api/admin/licenses`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Requested-With': 'XMLHttpRequest', Cookie: cookieHeader },
      body: JSON.stringify({ plan: 'monthly', clientName: 'Kill Switch Test' }),
    });
    assert.equal(createLic.status, 201);
    const lic = (await createLic.json()) as { id: string; rawKey: string };

    const activate = await fetch(`${baseUrl}/api/v1/activate`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ licenseKey: lic.rawKey, hwid: 'device-killswitch' }),
    });
    assert.equal(activate.status, 200);
    const token = ((await activate.json()) as { token: string }).token;

    // Antes de revogar: heartbeat reporta blocked=false
    const before = await fetch(`${baseUrl}/api/v1/report`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
      body: JSON.stringify({ appVersion: '2.0.4' }),
    });
    assert.equal(before.status, 200);
    const beforeData = (await before.json()) as { blocked: boolean };
    assert.equal(beforeData.blocked, false);

    // Admin revoga a licenca
    const revoke = await fetch(`${baseUrl}/api/admin/licenses/${lic.id}/revoke`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Requested-With': 'XMLHttpRequest', Cookie: cookieHeader },
      body: JSON.stringify({ reason: 'Teste de kill-switch' }),
    });
    assert.equal(revoke.status, 200);

    // Heartbeat continua respondendo, mas agora blocked=true
    const after = await fetch(`${baseUrl}/api/v1/report`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
      body: JSON.stringify({ appVersion: '2.0.4' }),
    });
    assert.equal(after.status, 200);
    const afterData = (await after.json()) as { blocked: boolean; blockCode: string | null };
    assert.equal(afterData.blocked, true);
    assert.equal(afterData.blockCode, 'LICENSE_REVOKED');

    // Rotas de dados passam a responder 403 BLOCKED
    const mural = await fetch(`${baseUrl}/api/v1/mural`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    assert.equal(mural.status, 403);
    const muralData = (await mural.json()) as { error: string };
    assert.equal(muralData.error, 'BLOCKED');

    // ADM libera (restore): o app se desbloqueia sozinho no proximo heartbeat
    const restore = await fetch(`${baseUrl}/api/admin/licenses/${lic.id}/restore`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Requested-With': 'XMLHttpRequest', Cookie: cookieHeader },
      body: '{}',
    });
    assert.equal(restore.status, 200);
    const restoreData = (await restore.json()) as { status: string };
    assert.equal(restoreData.status, 'active');

    const unlocked = await fetch(`${baseUrl}/api/v1/report`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
      body: JSON.stringify({ appVersion: '2.0.7' }),
    });
    const unlockedData = (await unlocked.json()) as { blocked: boolean };
    assert.equal(unlockedData.blocked, false);

    const muralAfterRestore = await fetch(`${baseUrl}/api/v1/mural`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    assert.equal(muralAfterRestore.status, 200);
  } finally {
    server.close();
  }
});
test('Login com chave de licenca: vincula aparelho, heartbeat e bloqueio imediato na revogacao', async () => {
  const db = createDatabase(':memory:');
  seedDatabaseIfEmpty(db, { skipMediaFiles: true });
  const app = createApp(db);

  const server = http.createServer(app);
  await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', resolve));
  const addr = server.address() as { port: number };
  const baseUrl = `http://127.0.0.1:${addr.port}`;

  try {
    const bootRes = await fetch(`${baseUrl}/api/admin/bootstrap`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Requested-With': 'XMLHttpRequest' },
      body: JSON.stringify({ username: 'logincomkey', password: 'Password123!' }),
    });
    assert.equal(bootRes.status, 201);
    const cookieHeader = bootRes.headers.get('set-cookie')!.split(';')[0];

    const createLic = await fetch(`${baseUrl}/api/admin/licenses`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Requested-With': 'XMLHttpRequest', Cookie: cookieHeader },
      body: JSON.stringify({ plan: 'monthly', clientName: 'Motorista Key Login' }),
    });
    assert.equal(createLic.status, 201);
    const lic = (await createLic.json()) as { id: string; rawKey: string };

    const createDriver = await fetch(`${baseUrl}/api/admin/drivers`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Requested-With': 'XMLHttpRequest', Cookie: cookieHeader },
      body: JSON.stringify({
        fullName: 'Motorista Key Login',
        username: 'motorista.key',
        email: 'key@rodanorte.ro.br',
        phone: '(69) 99999-0003',
        password: 'DriverPass123!',
      }),
    });
    assert.equal(createDriver.status, 201);

    const hwid = 'a'.repeat(64);

    // Sem chave e sem vínculo: exige a chave e não cria o device.
    const keylessBefore = await fetch(`${baseUrl}/api/v1/auth/login`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        identifier: 'motorista.key',
        password: 'DriverPass123!',
        hwid,
      }),
    });
    assert.equal(keylessBefore.status, 409);
    assert.equal(
      ((await keylessBefore.json()) as { error: string }).error,
      'LICENSE_REQUIRED'
    );

    const login = await fetch(`${baseUrl}/api/v1/auth/login`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        identifier: 'motorista.key',
        password: 'DriverPass123!',
        licenseKey: lic.rawKey,
        hwid,
      }),
    });
    assert.equal(login.status, 200);
    const loginData = (await login.json()) as {
      accessToken: string;
      license: { keyPrefix: string } | null;
    };
    assert.ok(loginData.accessToken);
    assert.ok(loginData.license?.keyPrefix);

    const device = db
      .prepare('SELECT license_key_prefix FROM devices WHERE hwid_hash = ?')
      .get(hwid) as { license_key_prefix: string } | undefined;
    assert.ok(device?.license_key_prefix);

    // Com o aparelho já vinculado, o mesmo login funciona sem a chave.
    const keylessAfter = await fetch(`${baseUrl}/api/v1/auth/login`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        identifier: 'motorista.key',
        password: 'DriverPass123!',
        hwid,
      }),
    });
    assert.equal(keylessAfter.status, 200);
    const keylessData = (await keylessAfter.json()) as { accessToken: string };
    assert.ok(keylessData.accessToken);

    const before = await fetch(`${baseUrl}/api/v1/report`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${loginData.accessToken}` },
      body: JSON.stringify({ appVersion: '1.0' }),
    });
    assert.equal(before.status, 200);
    assert.equal(((await before.json()) as { blocked: boolean }).blocked, false);

    const revoke = await fetch(`${baseUrl}/api/admin/licenses/${lic.id}/revoke`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Requested-With': 'XMLHttpRequest', Cookie: cookieHeader },
      body: JSON.stringify({ reason: 'Teste login com key' }),
    });
    assert.equal(revoke.status, 200);

    const after = await fetch(`${baseUrl}/api/v1/report`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${loginData.accessToken}` },
      body: JSON.stringify({ appVersion: '1.0' }),
    });
    assert.equal(after.status, 200);
    const afterData = (await after.json()) as { blocked: boolean; blockCode: string | null };
    assert.equal(afterData.blocked, true);
    assert.equal(afterData.blockCode, 'LICENSE_REVOKED');

    // Nova tentativa de login com a chave revogada e recusada
    const relogin = await fetch(`${baseUrl}/api/v1/auth/login`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        identifier: 'motorista.key',
        password: 'DriverPass123!',
        licenseKey: lic.rawKey,
        hwid,
      }),
    });
    assert.equal(relogin.status, 403);
    const reloginData = (await relogin.json()) as { error: string };
    assert.equal(reloginData.error, 'REVOKED');
  } finally {
    server.close();
  }
});

test('Resgate da chave: verificar, criar usuario/senha, painel mostra HWID e reset pelo usuario', async () => {
  const db = createDatabase(':memory:');
  seedDatabaseIfEmpty(db, { skipMediaFiles: true });
  const app = createApp(db);

  const server = http.createServer(app);
  await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', resolve));
  const addr = server.address() as { port: number };
  const baseUrl = `http://127.0.0.1:${addr.port}`;
  const jsonHeaders = { 'Content-Type': 'application/json' };

  try {
    const bootRes = await fetch(`${baseUrl}/api/admin/bootstrap`, {
      method: 'POST',
      headers: { ...jsonHeaders, 'X-Requested-With': 'XMLHttpRequest' },
      body: JSON.stringify({ username: 'resgateadmin', password: 'Password123!' }),
    });
    assert.equal(bootRes.status, 201);
    const cookieHeader = bootRes.headers.get('set-cookie')!.split(';')[0];
    const adminHeaders = { ...jsonHeaders, 'X-Requested-With': 'XMLHttpRequest', Cookie: cookieHeader };

    const createLic = await fetch(`${baseUrl}/api/admin/licenses`, {
      method: 'POST',
      headers: adminHeaders,
      body: JSON.stringify({ plan: 'monthly', clientName: 'Motorista Resgate' }),
    });
    assert.equal(createLic.status, 201);
    const lic = (await createLic.json()) as { id: string; rawKey: string };

    const hwid = 'b'.repeat(64);

    // 1) Chave valida e ainda sem conta: pede registro
    const check1 = await fetch(`${baseUrl}/api/v1/auth/license-check`, {
      method: 'POST',
      headers: jsonHeaders,
      body: JSON.stringify({ licenseKey: lic.rawKey, hwid }),
    });
    assert.equal(check1.status, 200);
    const check1Data = (await check1.json()) as {
      valid: boolean;
      needsRegistration: boolean;
      boundToThisDevice: boolean;
    };
    assert.equal(check1Data.valid, true);
    assert.equal(check1Data.needsRegistration, true);
    assert.equal(check1Data.boundToThisDevice, false);

    // 2) Cria usuario + senha com a chave
    const register = await fetch(`${baseUrl}/api/v1/auth/register`, {
      method: 'POST',
      headers: jsonHeaders,
      body: JSON.stringify({
        licenseKey: lic.rawKey,
        hwid,
        fullName: 'Motorista Resgate',
        email: 'resgate.teste@rodanorte.app.br',
        phone: '69999998888',
        username: 'resgate.teste',
        password: 'SenhaInicial123!',
      }),
    });
    assert.equal(register.status, 201);
    const registerData = (await register.json()) as {
      accessToken: string;
      driver: { id: string; fullName: string; username: string };
    };
    assert.ok(registerData.accessToken);
    assert.equal(registerData.driver.username, 'resgate.teste');
    // client_name da licenca vira o nome do motorista
    assert.equal(registerData.driver.fullName, 'Motorista Resgate');
    // Conta nova nasce com os vínculos do catálogo ativo (plataformas futuras
    // ficam de fora até o ADM liberar em Motoristas -> Plataformas).
    const linkedPlatforms = (
      db
        .prepare('SELECT COUNT(*) as c FROM driver_platforms WHERE driver_id = ?')
        .get(registerData.driver.id) as { c: number }
    ).c;
    const activePlatforms = (
      db.prepare('SELECT COUNT(*) as c FROM platforms WHERE active = 1').get() as { c: number }
    ).c;
    assert.equal(linkedPlatforms, activePlatforms);

    // 3) Painel mostra o aparelho (HWID) vinculado a chave
    const listLic = await fetch(`${baseUrl}/api/admin/licenses?page=1&pageSize=10`, {
      headers: { Cookie: cookieHeader },
    });
    assert.equal(listLic.status, 200);
    const listData = (await listLic.json()) as {
      items: Array<{
        id: string;
        driver_id: string | null;
        driver_username: string | null;
        bound_devices: string;
      }>;
    };
    const licRow = listData.items.find((row) => row.id === lic.id);
    assert.ok(licRow);
    assert.equal(licRow!.driver_username, 'resgate.teste');
    assert.equal(licRow!.driver_id, registerData.driver.id);
    assert.ok(JSON.parse(licRow!.bound_devices).includes(hwid));

    // 4) Reabrindo o app a chave ja aponta para login (sem novo registro)
    const check2 = await fetch(`${baseUrl}/api/v1/auth/license-check`, {
      method: 'POST',
      headers: jsonHeaders,
      body: JSON.stringify({ licenseKey: lic.rawKey, hwid }),
    });
    const check2Data = (await check2.json()) as {
      needsRegistration: boolean;
      boundToThisDevice: boolean;
      driver: { username: string } | null;
    };
    assert.equal(check2Data.needsRegistration, false);
    assert.equal(check2Data.boundToThisDevice, true);
    assert.equal(check2Data.driver?.username, 'resgate.teste');

    // 5) Login usuario + senha + chave
    const login = await fetch(`${baseUrl}/api/v1/auth/login`, {
      method: 'POST',
      headers: jsonHeaders,
      body: JSON.stringify({
        identifier: 'resgate.teste',
        password: 'SenhaInicial123!',
        licenseKey: lic.rawKey,
        hwid,
      }),
    });
    assert.equal(login.status, 200);

    // 6) Outro motorista nao pode usar a mesma chave
    const intruder = await fetch(`${baseUrl}/api/v1/auth/login`, {
      method: 'POST',
      headers: jsonHeaders,
      body: JSON.stringify({
        identifier: 'admin.resgate',
        password: 'SenhaInicial123!',
        licenseKey: lic.rawKey,
        hwid,
      }),
    });
    assert.notEqual(intruder.status, 200);

    // 7) Desvínculo é exclusivo do ADM: limpa o aparelho e a licença
    const unbind = await fetch(`${baseUrl}/api/admin/devices/${hwid}/unbind`, {
      method: 'POST',
      headers: adminHeaders,
    });
    assert.equal(unbind.status, 200);

    const check3 = await fetch(`${baseUrl}/api/v1/auth/license-check`, {
      method: 'POST',
      headers: jsonHeaders,
      body: JSON.stringify({ licenseKey: lic.rawKey, hwid }),
    });
    const check3Data = (await check3.json()) as { needsRegistration: boolean };
    assert.equal(check3Data.needsRegistration, true);

    const deviceAfterReset = db
      .prepare('SELECT driver_id, license_key_prefix FROM devices WHERE hwid_hash = ?')
      .get(hwid) as { driver_id: string | null; license_key_prefix: string | null } | undefined;
    assert.equal(deviceAfterReset, undefined);

    // O painel nao pode continuar mostrando data de vinculo de um aparelho
    // que foi desconectado.
    const licAfterReset = db
      .prepare('SELECT bound_at FROM licenses WHERE id = ?')
      .get(lic.id) as { bound_at: string | null };
    assert.equal(licAfterReset.bound_at, null);

    // 8) A mesma chave redefine a senha mantendo o mesmo motorista
    const reRegister = await fetch(`${baseUrl}/api/v1/auth/register`, {
      method: 'POST',
      headers: jsonHeaders,
      body: JSON.stringify({
        licenseKey: lic.rawKey,
        hwid,
        fullName: 'Motorista Resgate',
        email: 'resgate.teste@rodanorte.app.br',
        phone: '69999998888',
        username: 'resgate.teste',
        password: 'SenhaNova456!',
      }),
    });
    assert.equal(reRegister.status, 201);
    const reRegisterData = (await reRegister.json()) as { driver: { id: string } };
    assert.equal(reRegisterData.driver.id, registerData.driver.id);

    const oldLogin = await fetch(`${baseUrl}/api/v1/auth/login`, {
      method: 'POST',
      headers: jsonHeaders,
      body: JSON.stringify({
        identifier: 'resgate.teste',
        password: 'SenhaInicial123!',
        licenseKey: lic.rawKey,
        hwid,
      }),
    });
    assert.equal(oldLogin.status, 401);

    const newLogin = await fetch(`${baseUrl}/api/v1/auth/login`, {
      method: 'POST',
      headers: jsonHeaders,
      body: JSON.stringify({
        identifier: 'resgate.teste',
        password: 'SenhaNova456!',
        licenseKey: lic.rawKey,
        hwid,
      }),
    });
    assert.equal(newLogin.status, 200);
  } finally {
    server.close();
  }
});

test('Aparelho vinculado a outra conta: check avisa e ADM desvincula antes do cadastro', async () => {
  const db = createDatabase(':memory:');
  seedDatabaseIfEmpty(db, { skipMediaFiles: true });
  const server = http.createServer(createApp(db));
  await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', resolve));
  const addr = server.address() as { port: number };
  const baseUrl = `http://127.0.0.1:${addr.port}`;
  const jsonHeaders = { 'Content-Type': 'application/json' };

  try {
    const boot = await fetch(`${baseUrl}/api/admin/bootstrap`, {
      method: 'POST',
      headers: { ...jsonHeaders, 'X-Requested-With': 'XMLHttpRequest' },
      body: JSON.stringify({ username: 'conflitoadmin', password: 'Password123!' }),
    });
    assert.equal(boot.status, 201);
    const cookieHeader = boot.headers.get('set-cookie')!.split(';')[0];
    const adminHeaders = {
      ...jsonHeaders,
      'X-Requested-With': 'XMLHttpRequest',
      Cookie: cookieHeader,
    };

    const createLicense = async (clientName: string) => {
      const res = await fetch(`${baseUrl}/api/admin/licenses`, {
        method: 'POST',
        headers: adminHeaders,
        body: JSON.stringify({ plan: 'monthly', clientName }),
      });
      assert.equal(res.status, 201);
      return (await res.json()) as { id: string; rawKey: string };
    };

    const licA = await createLicense('Motorista A');
    const licB = await createLicense('Motorista B');
    const hwid = 'c'.repeat(64);

    const regA = await fetch(`${baseUrl}/api/v1/auth/register`, {
      method: 'POST',
      headers: jsonHeaders,
      body: JSON.stringify({
        licenseKey: licA.rawKey,
        hwid,
        fullName: 'Motorista A',
        email: 'motorista.a@example.com',
        phone: '69999990001',
        username: 'motorista.a',
        password: 'SenhaA123!',
      }),
    });
    assert.equal(regA.status, 201);

    // 1) Chave B no mesmo aparelho: check avisa o conflito antes do cadastro
    const checkB = await fetch(`${baseUrl}/api/v1/auth/license-check`, {
      method: 'POST',
      headers: jsonHeaders,
      body: JSON.stringify({ licenseKey: licB.rawKey, hwid }),
    });
    assert.equal(checkB.status, 200);
    const checkBData = (await checkB.json()) as {
      valid: boolean;
      needsRegistration: boolean;
      deviceConflict: boolean;
      deviceOwner: { username: string } | null;
    };
    assert.equal(checkBData.valid, true);
    assert.equal(checkBData.needsRegistration, false);
    assert.equal(checkBData.deviceConflict, true);
    assert.equal(checkBData.deviceOwner?.username, 'motorista.a');

    // 2) A chave da própria conta não entra em conflito
    const checkA = await fetch(`${baseUrl}/api/v1/auth/license-check`, {
      method: 'POST',
      headers: jsonHeaders,
      body: JSON.stringify({ licenseKey: licA.rawKey, hwid }),
    });
    const checkAData = (await checkA.json()) as {
      deviceConflict: boolean;
      needsRegistration: boolean;
    };
    assert.equal(checkAData.deviceConflict, false);
    assert.equal(checkAData.needsRegistration, false);

    // 3) ADM desvincula no painel: limpa o aparelho e a licença antiga
    const unbind = await fetch(`${baseUrl}/api/admin/devices/${hwid}/unbind`, {
      method: 'POST',
      headers: adminHeaders,
    });
    assert.equal(unbind.status, 200);

    const checkBAfter = await fetch(`${baseUrl}/api/v1/auth/license-check`, {
      method: 'POST',
      headers: jsonHeaders,
      body: JSON.stringify({ licenseKey: licB.rawKey, hwid }),
    });
    const checkBAfterData = (await checkBAfter.json()) as {
      needsRegistration: boolean;
      deviceConflict: boolean;
    };
    assert.equal(checkBAfterData.deviceConflict, false);
    assert.equal(checkBAfterData.needsRegistration, true);

    // 4) Cadastro da conta B vincula novamente
    const regB = await fetch(`${baseUrl}/api/v1/auth/register`, {
      method: 'POST',
      headers: jsonHeaders,
      body: JSON.stringify({
        licenseKey: licB.rawKey,
        hwid,
        fullName: 'Motorista B',
        email: 'motorista.b@example.com',
        phone: '69999990002',
        username: 'motorista.b',
        password: 'SenhaB123!',
      }),
    });
    assert.equal(regB.status, 201);
    const regBData = (await regB.json()) as { driver: { id: string; username: string } };
    assert.equal(regBData.driver.username, 'motorista.b');

    const device = db
      .prepare('SELECT driver_id FROM devices WHERE hwid_hash = ?')
      .get(hwid) as { driver_id: string } | undefined;
    assert.equal(device?.driver_id, regBData.driver.id);

    const rowB = db
      .prepare('SELECT bound_devices FROM licenses WHERE id = ?')
      .get(licB.id) as { bound_devices: string };
    assert.ok(JSON.parse(rowB.bound_devices).includes(hwid));

    const rowA = db
      .prepare('SELECT bound_devices FROM licenses WHERE id = ?')
      .get(licA.id) as { bound_devices: string };
    assert.ok(!JSON.parse(rowA.bound_devices).includes(hwid));

    // 5) O app não pode desvincular sozinho
    const reset = await fetch(`${baseUrl}/api/v1/auth/reset-access`, {
      method: 'POST',
      headers: jsonHeaders,
      body: JSON.stringify({ licenseKey: licB.rawKey, hwid }),
    });
    assert.equal(reset.status, 403);
  } finally {
    server.close();
  }
});

test('Boot idempotente: base restaurada com release existente e sem motoristas nao derruba o servidor', () => {
  const db = createDatabase(':memory:');
  seedDatabaseIfEmpty(db, { skipMediaFiles: true });

  // Simula o reset do painel: mantem platforms, app_config e app_releases,
  // remove os dados operacionais. No restart o seed roda de novo.
  db.exec('PRAGMA foreign_keys = OFF;');
  for (const table of [
    'refresh_tokens',
    'mural_posts',
    'panel_logs',
    'device_flags',
    'fuelings',
    'journeys',
    'rides',
    'offers',
    'device_events',
    'devices',
    'licenses',
    'affiliates',
    'drivers',
  ]) {
    db.exec(`DELETE FROM ${table};`);
  }
  db.exec('PRAGMA foreign_keys = ON;');

  assert.doesNotThrow(() => seedDatabaseIfEmpty(db, { skipMediaFiles: true }));

  const drivers = (db.prepare('SELECT COUNT(*) as c FROM drivers').get() as { c: number }).c;
  assert.equal(drivers, 0, 'reset nao deve ressuscitar motoristas de demonstracao');

  const releases = db.prepare('SELECT version FROM app_releases ORDER BY version').all() as Array<{
    version: number;
  }>;
  assert.ok(releases.length >= 1);
  assert.equal(new Set(releases.map((r) => r.version)).size, releases.length);
});

test('Plataformas por motorista: nova plataforma so aparece depois de habilitada', async () => {
  const db = createDatabase(':memory:');
  const now = new Date().toISOString();
  db.prepare(
    `INSERT INTO drivers (id, full_name, username, email, password_hash, created_at)
     VALUES ('drv-test', 'Motorista Teste', 'motorista.teste', 'teste@example.com', 'hash', ?)`
  ).run(now);
  db.prepare(
    `INSERT INTO driver_platforms (driver_id, platform_id, enabled, updated_at)
     VALUES ('drv-test', 'uber', 1, ?)`
  ).run(now);
  db.prepare(
    `INSERT INTO platforms (id, name, package_name, keywords, mode, active, updated_at)
     VALUES ('nova', 'Nova Plataforma', 'br.com.nova.plataforma', 'nova', 'manual', 1, ?)`
  ).run(now);

  const token = signAppTokenEd25519({
    sub: 'drv-test',
    hwid: 'hwid-test',
    portalType: 'DRIVER',
  });
  const server = http.createServer(createApp(db));
  await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', resolve));
  const addr = server.address() as { port: number };
  const baseUrl = `http://127.0.0.1:${addr.port}`;

  try {
    const auth = { headers: { Authorization: `Bearer ${token}` } };
    const before = (await (await fetch(`${baseUrl}/api/v1/platforms`, auth)).json()) as {
      items: Array<{ id: string }>;
    };
    assert.ok(before.items.some((p) => p.id === 'uber'));
    assert.ok(!before.items.some((p) => p.id === 'nova'));

    db.prepare(
      `INSERT INTO driver_platforms (driver_id, platform_id, enabled, updated_at)
       VALUES ('drv-test', 'nova', 1, ?)`
    ).run(now);
    const after = (await (await fetch(`${baseUrl}/api/v1/platforms`, auth)).json()) as {
      items: Array<{ id: string }>;
    };
    assert.ok(after.items.some((p) => p.id === 'nova'));

    const publicList = (await (await fetch(`${baseUrl}/api/v1/platforms`)).json()) as {
      items: Array<{ id: string }>;
    };
    assert.ok(publicList.items.some((p) => p.id === 'nova'));
  } finally {
    server.close();
  }
});

test('Segredos de sessao/token sobrevivem a reinicio (deploy nao desloga os apps)', () => {
  const db = createDatabase(':memory:');
  const prevSession = process.env.SESSION_SECRET;
  const prevKey = process.env.ED25519_PRIVATE_KEY_PEM;

  try {
    delete process.env.SESSION_SECRET;
    delete process.env.ED25519_PRIVATE_KEY_PEM;
    ensureServerSecrets(db);
    const session1 = String(process.env.SESSION_SECRET ?? '');
    const key1 = String(process.env.ED25519_PRIVATE_KEY_PEM ?? '');
    assert.ok(session1.length >= 32);
    assert.ok(key1.includes('BEGIN PRIVATE KEY'));

    const token = signAppTokenEd25519({ sub: 'driver-1', hwid: 'hwid-1', portalType: 'LICENSE' });
    assert.ok(verifyAppTokenEd25519(token));

    // Simula restart/deploy: processo novo, mesma base restaurada.
    delete process.env.SESSION_SECRET;
    delete process.env.ED25519_PRIVATE_KEY_PEM;
    ensureServerSecrets(db);

    assert.equal(process.env.SESSION_SECRET, session1);
    assert.equal(process.env.ED25519_PRIVATE_KEY_PEM, key1);
    assert.ok(verifyAppTokenEd25519(token), 'token antigo continua valido apos reinicio');
  } finally {
    if (prevSession === undefined) delete process.env.SESSION_SECRET;
    else process.env.SESSION_SECRET = prevSession;
    if (prevKey === undefined) delete process.env.ED25519_PRIVATE_KEY_PEM;
    else process.env.ED25519_PRIVATE_KEY_PEM = prevKey;
  }
});

test('Prints das ofertas chegam ao painel ADM (upload do app + listagem + imagem)', async () => {
  const db = createDatabase(':memory:');
  seedDatabaseIfEmpty(db, { skipMediaFiles: true });
  const server = http.createServer(createApp(db));
  await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', resolve));
  const addr = server.address() as { port: number };
  const baseUrl = `http://127.0.0.1:${addr.port}`;

  try {
    const bootRes = await fetch(`${baseUrl}/api/admin/bootstrap`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Requested-With': 'XMLHttpRequest' },
      body: JSON.stringify({ username: 'printsadm', password: 'Password123!' }),
    });
    assert.equal(bootRes.status, 201);
    const cookieHeader = bootRes.headers.get('set-cookie')!.split(';')[0];

    const createLic = await fetch(`${baseUrl}/api/admin/licenses`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Requested-With': 'XMLHttpRequest', Cookie: cookieHeader },
      body: JSON.stringify({ plan: 'monthly', clientName: 'Print Test' }),
    });
    const lic = (await createLic.json()) as { rawKey: string };

    const activate = await fetch(`${baseUrl}/api/v1/activate`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ licenseKey: lic.rawKey, hwid: 'device-prints' }),
    });
    assert.equal(activate.status, 200);
    const token = ((await activate.json()) as { token: string }).token;

    // Servidor atual exige prints habilitados por motorista (prints_enabled).
    db.prepare(
      `INSERT INTO drivers (id, full_name, username, email, password_hash, prints_enabled, created_at)
       VALUES ('drv-prints', 'Print Test', 'printtest', 'print@test.local', 'x', 1, datetime('now'))`
    ).run();
    db.prepare("UPDATE licenses SET driver_id = 'drv-prints'").run();
    db.prepare(
      `INSERT OR REPLACE INTO device_flags (hwid_hash, diagnostic_on, updated_at)
       SELECT hwid_hash, 1, datetime('now') FROM devices`
    ).run();

    // JPEG 1x1 real em base64.
    const tinyJpeg =
      '/9j/4AAQSkZJRgABAQEAYABgAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0a' +
      'HBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/wAALCAABAAEBAREA/8QAFAABAAAAAAAA' +
      'AAAAAAAAAAAACf/EABQQAQAAAAAAAAAAAAAAAAAAAAD/2gAIAQEAAD8AKp//2Q==';

    const upload = await fetch(`${baseUrl}/api/v1/captures`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
      body: JSON.stringify({
        platformName: 'Uber',
        fareBrl: 22.5,
        totalKm: 8.4,
        durationMinutes: 17,
        action: 'MANUAL_DETECTADA',
        reason: 'Teste de print',
        width: 720,
        height: 1600,
        imageJpegBase64: tinyJpeg,
      }),
    });
    assert.equal(upload.status, 201);

    const list = await fetch(`${baseUrl}/api/admin/captures?page=1&pageSize=10`, {
      headers: { Cookie: cookieHeader },
    });
    assert.equal(list.status, 200);
    const listData = (await list.json()) as {
      total: number;
      items: Array<{ id: string; platform_name: string; driver_username: string | null }>;
    };
    assert.equal(listData.total, 1);
    assert.equal(listData.items[0].platform_name, 'Uber');

    const image = await fetch(`${baseUrl}/api/admin/captures/${listData.items[0].id}/image`, {
      headers: { Cookie: cookieHeader },
    });
    assert.equal(image.status, 200);
    assert.match(String(image.headers.get('content-type')), /image\/jpeg/);
    const bytes = Buffer.from(await image.arrayBuffer());
    assert.ok(bytes.length > 50);
  } finally {
    server.close();
  }
});

test('Release sem APK e recusada e release publicada pode ser excluida', async () => {
  const db = createDatabase(':memory:');
  seedDatabaseIfEmpty(db, { skipMediaFiles: true });
  const server = http.createServer(createApp(db));
  await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', resolve));
  const addr = server.address() as { port: number };
  const baseUrl = `http://127.0.0.1:${addr.port}`;
  const headers = { 'Content-Type': 'application/json', 'X-Requested-With': 'XMLHttpRequest' };

  try {
    const bootRes = await fetch(`${baseUrl}/api/admin/bootstrap`, {
      method: 'POST',
      headers,
      body: JSON.stringify({ username: 'reladm', password: 'Password123!' }),
    });
    assert.equal(bootRes.status, 201);
    const cookieHeader = bootRes.headers.get('set-cookie')!.split(';')[0];
    const auth = { ...headers, Cookie: cookieHeader };

    // Sem APK: recusa (era o bug da release 209, que deixava /latest.apk em 404).
    const noApk = await fetch(`${baseUrl}/api/admin/releases`, {
      method: 'POST',
      headers: auth,
      body: JSON.stringify({ version: 300, fileName: 'RodaPro-300.apk', changelog: 'teste' }),
    });
    assert.equal(noApk.status, 400);

    const apkBytes = Buffer.concat([
      Buffer.from([0x50, 0x4b, 0x03, 0x04]), // assinatura ZIP/APK valida
      Buffer.from('fake-apk-content'),
    ]);
    const published = await fetch(`${baseUrl}/api/admin/releases`, {
      method: 'POST',
      headers: auth,
      body: JSON.stringify({
        version: 300,
        fileName: 'RodaPro-300.apk',
        changelog: 'teste',
        apkBase64: apkBytes.toString('base64'),
      }),
    });
    assert.equal(published.status, 201);

    // Metadados públicos: versionName não pode sair como "2.8.55" (bug antigo).
    const latestMeta = await fetch(`${baseUrl}/api/v1/app/latest`);
    assert.equal(latestMeta.status, 200);
    const latestBody = (await latestMeta.json()) as { version: number; versionName: string };
    assert.equal(latestBody.version, 300);
    assert.equal(latestBody.versionName, '2.9.14');

    const removed = await fetch(`${baseUrl}/api/admin/releases/300`, {
      method: 'DELETE',
      headers: auth,
    });
    assert.equal(removed.status, 200);

    const rows = db
      .prepare('SELECT COUNT(*) as c FROM app_releases WHERE version = 300')
      .get() as { c: number };
    assert.equal(rows.c, 0);
  } finally {
    server.close();
  }
});

test('Download do APK nunca vem do cache do navegador (evita instalar versao antiga)', async () => {
  const db = createDatabase(':memory:');
  seedDatabaseIfEmpty(db, { skipMediaFiles: true });

  const fileName = `apk-cache-test-${process.pid}-${Date.now()}.apk`;
  const filePath = path.join(UPLOADS_RELEASES_DIR, fileName);
  fs.mkdirSync(UPLOADS_RELEASES_DIR, { recursive: true });
  fs.writeFileSync(filePath, 'fake-apk-bytes');

  db.prepare(
    `INSERT INTO app_releases (version, file_name, size_bytes, sha256, changelog, mandatory, published_at)
     VALUES (999, ?, ?, ?, 'teste de cache', 0, ?)`
  ).run(fileName, 14, 'x'.repeat(64), new Date().toISOString());

  const server = http.createServer(createApp(db));
  await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', resolve));
  const addr = server.address() as { port: number };
  const baseUrl = `http://127.0.0.1:${addr.port}`;

  try {
    const apk = await fetch(`${baseUrl}/api/v1/app/latest.apk`);
    assert.equal(apk.status, 200);
    assert.match(String(apk.headers.get('cache-control') || ''), /no-store/);
    await apk.arrayBuffer();

    const meta = await fetch(`${baseUrl}/api/v1/app/latest`);
    const metaData = (await meta.json()) as { version: number };
    assert.equal(metaData.version, 999);
  } finally {
    server.close();
    fs.rmSync(filePath, { force: true });
  }
});
test('Backup por motorista: 404 vazio, PUT/GET idempotente por driver_id, limite de 8 MB e shifts/close', async () => {
  const db = createDatabase(':memory:');
  const now = new Date().toISOString();
  db.prepare(
    `INSERT INTO drivers (id, full_name, username, email, password_hash, created_at)
     VALUES ('drv-backup', 'Motorista Backup', 'motorista.backup', 'backup@example.com', 'hash', ?)`
  ).run(now);
  // denyIfBlocked exige aparelho vinculado ao motorista do token.
  db.prepare(
    `INSERT INTO devices (id, driver_id, hwid_hash, created_at)
     VALUES ('dev-backup', 'drv-backup', 'hwid-backup', ?)`
  ).run(now);

  const token = signAppTokenEd25519({
    sub: 'drv-backup',
    hwid: 'hwid-backup',
    portalType: 'DRIVER',
  });
  const server = http.createServer(createApp(db));
  await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', resolve));
  const addr = server.address() as { port: number };
  const baseUrl = `http://127.0.0.1:${addr.port}`;
  const auth = { Authorization: `Bearer ${token}` };
  const jsonAuth = { 'Content-Type': 'application/json', ...auth };

  try {
    // Sem backup ainda -> 404 com mensagem fixa do contrato.
    const empty = await fetch(`${baseUrl}/api/v1/backup`, { headers: auth });
    assert.equal(empty.status, 404);
    assert.deepEqual(await empty.json(), { error: 'Nenhum backup encontrado.' });

    // PUT grava o snapshot (objeto) e GET devolve o mesmo conteúdo.
    const snapshot = { rides: [{ localId: 1, fareCents: 2500 }], journeys: [] };
    const putRes = await fetch(`${baseUrl}/api/v1/backup`, {
      method: 'PUT',
      headers: jsonAuth,
      body: JSON.stringify({ schemaVersion: 2, reason: 'manual', snapshot }),
    });
    assert.equal(putRes.status, 200);
    const putData = (await putRes.json()) as { ok: boolean; updatedAt: string };
    assert.equal(putData.ok, true);
    assert.ok(putData.updatedAt);

    const getRes = await fetch(`${baseUrl}/api/v1/backup`, { headers: auth });
    assert.equal(getRes.status, 200);
    const backup = (await getRes.json()) as {
      schemaVersion: number;
      reason: string;
      snapshot: typeof snapshot;
      updatedAt: string;
    };
    assert.equal(backup.schemaVersion, 2);
    assert.equal(backup.reason, 'manual');
    assert.deepEqual(backup.snapshot, snapshot);
    assert.equal(backup.updatedAt, putData.updatedAt);

    // Upsert por driver_id: reenvio substitui e não cria linha nova.
    const snapshot2 = { rides: [{ localId: 2, fareCents: 1900 }], journeys: [] };
    const put2 = await fetch(`${baseUrl}/api/v1/backup`, {
      method: 'PUT',
      headers: jsonAuth,
      body: JSON.stringify({ snapshot: snapshot2 }),
    });
    assert.equal(put2.status, 200);
    const rows = db
      .prepare(`SELECT COUNT(*) AS n FROM driver_snapshots WHERE driver_id = 'drv-backup'`)
      .get() as { n: number };
    assert.equal(rows.n, 1);
    const backup2 = (await (
      await fetch(`${baseUrl}/api/v1/backup`, { headers: auth })
    ).json()) as { schemaVersion: number; reason: string; snapshot: typeof snapshot2 };
    assert.deepEqual(backup2.snapshot, snapshot2);
    assert.equal(backup2.schemaVersion, 1); // default quando ausente
    assert.equal(backup2.reason, 'auto');

    // Snapshot como string JSON também é aceito.
    const putStr = await fetch(`${baseUrl}/api/v1/backup`, {
      method: 'PUT',
      headers: jsonAuth,
      body: '{"snapshot":"{\\"rides\\":[]}"}',
    });
    assert.equal(putStr.status, 200);

    // String que não é JSON de objeto -> 400.
    const putBad = await fetch(`${baseUrl}/api/v1/backup`, {
      method: 'PUT',
      headers: jsonAuth,
      body: '{"snapshot":"não sou json"}',
    });
    assert.equal(putBad.status, 400);

    // Snapshot maior que 8 MB -> 400.
    const bigRes = await fetch(`${baseUrl}/api/v1/backup`, {
      method: 'PUT',
      headers: jsonAuth,
      body: JSON.stringify({ snapshot: { blob: 'x'.repeat(9 * 1024 * 1024) } }),
    });
    assert.equal(bigRes.status, 400);

    // Token de licença (não motorista) -> 403.
    const licToken = signAppTokenEd25519({
      sub: 'lic-backup',
      hwid: 'hwid-backup',
      portalType: 'LICENSE',
    });
    const licRes = await fetch(`${baseUrl}/api/v1/backup`, {
      headers: { Authorization: `Bearer ${licToken}` },
    });
    assert.equal(licRes.status, 403);

    // Sem token -> 401.
    const anonRes = await fetch(`${baseUrl}/api/v1/backup`);
    assert.equal(anonRes.status, 401);

    // shifts/close grava histórico em driver_shift_closures e NUNCA altera
    // o backup completo de /api/v1/backup.
    const closeRes = await fetch(`${baseUrl}/api/v1/shifts/close`, {
      method: 'POST',
      headers: jsonAuth,
      body: JSON.stringify({
        journeyLocalId: 7,
        summary: { totalKm: 120, netProfitBrl: 95.5 },
        snapshot: { rides: [] },
      }),
    });
    assert.equal(closeRes.status, 200);
    const closeData = (await closeRes.json()) as { ok: boolean; updatedAt: string };
    assert.equal(closeData.ok, true);
    assert.ok(closeData.updatedAt);

    const closures = db
      .prepare(`SELECT * FROM driver_shift_closures WHERE driver_id = 'drv-backup'`)
      .all() as Array<{
      journey_local_id: number | null;
      summary_json: string | null;
      snapshot_json: string | null;
      closed_at: string;
    }>;
    assert.equal(closures.length, 1);
    assert.equal(closures[0].journey_local_id, 7);
    assert.deepEqual(JSON.parse(closures[0].summary_json!), { totalKm: 120, netProfitBrl: 95.5 });
    assert.deepEqual(JSON.parse(closures[0].snapshot_json!), { rides: [] });
    assert.equal(closures[0].closed_at, closeData.updatedAt);

    // O backup do app ficou intacto (último PUT gravou a string JSON {rides:[]}).
    const afterClose = (await (
      await fetch(`${baseUrl}/api/v1/backup`, { headers: auth })
    ).json()) as { reason: string; snapshot: unknown };
    assert.equal(afterClose.reason, 'auto');
    assert.deepEqual(afterClose.snapshot, { rides: [] });

    // shifts/close sem nenhum campo útil -> 400.
    const emptyClose = await fetch(`${baseUrl}/api/v1/shifts/close`, {
      method: 'POST',
      headers: jsonAuth,
      body: '{}',
    });
    assert.equal(emptyClose.status, 400);

    // clientUpdatedAt: reenvio antigo é recusado com 409 e não substitui o backup.
    const stampPut = await fetch(`${baseUrl}/api/v1/backup`, {
      method: 'PUT',
      headers: jsonAuth,
      body: JSON.stringify({ snapshot: snapshot2, clientUpdatedAt: 2000 }),
    });
    assert.equal(stampPut.status, 200);
    const stalePut = await fetch(`${baseUrl}/api/v1/backup`, {
      method: 'PUT',
      headers: jsonAuth,
      body: JSON.stringify({ snapshot: { rides: [] }, clientUpdatedAt: 1000 }),
    });
    assert.equal(stalePut.status, 409);
    assert.deepEqual(await stalePut.json(), { error: 'Backup mais novo já existe.' });
    const stampedRow = db
      .prepare(`SELECT client_updated_at, snapshot_json FROM driver_snapshots WHERE driver_id = 'drv-backup'`)
      .get() as { client_updated_at: number; snapshot_json: string };
    assert.equal(stampedRow.client_updated_at, 2000);
    assert.deepEqual(JSON.parse(stampedRow.snapshot_json), snapshot2);

    // Backup mais novo sobrepõe; GET devolve o clientUpdatedAt gravado.
    const newerPut = await fetch(`${baseUrl}/api/v1/backup`, {
      method: 'PUT',
      headers: jsonAuth,
      body: JSON.stringify({ snapshot: { rides: [{ localId: 3 }] }, clientUpdatedAt: 3000 }),
    });
    assert.equal(newerPut.status, 200);
    const finalBackup = (await (
      await fetch(`${baseUrl}/api/v1/backup`, { headers: auth })
    ).json()) as {
      snapshot: { rides: Array<{ localId: number }> };
      clientUpdatedAt: number;
    };
    assert.deepEqual(finalBackup.snapshot, { rides: [{ localId: 3 }] });
    assert.equal(finalBackup.clientUpdatedAt, 3000);

    // clientUpdatedAt inválido -> 400.
    const badStamp = await fetch(`${baseUrl}/api/v1/backup`, {
      method: 'PUT',
      headers: jsonAuth,
      body: JSON.stringify({ snapshot: { rides: [] }, clientUpdatedAt: 'ontem' }),
    });
    assert.equal(badStamp.status, 400);
  } finally {
    server.close();
  }
});

test('Backup devolve TOCADAS do turno aberto e ignora as de turno encerrado', async () => {
  const db = createDatabase(':memory:');
  const now = new Date().toISOString();
  db.prepare(
    `INSERT INTO drivers (id, full_name, username, email, password_hash, created_at)
     VALUES ('drv-shift', 'Motorista Turno', 'motorista.turno', 'turno@example.com', 'hash', ?)`
  ).run(now);
  db.prepare(
    `INSERT INTO devices (id, driver_id, hwid_hash, created_at)
     VALUES ('dev-shift', 'drv-shift', 'hwid-shift', ?)`
  ).run(now);

  const token = signAppTokenEd25519({
    sub: 'drv-shift',
    hwid: 'hwid-shift',
    portalType: 'DRIVER',
  });
  const server = http.createServer(createApp(db));
  await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', resolve));
  const addr = server.address() as { port: number };
  const baseUrl = `http://127.0.0.1:${addr.port}`;
  const jsonAuth = {
    'Content-Type': 'application/json',
    Authorization: `Bearer ${token}`,
  };

  try {
    const started = Date.now() - 60_000;
    // Turno 7 continua aberto; turno 8 já foi encerrado.
    for (const body of [
      { localId: 7, status: 'ACTIVE', startedAtMillis: started },
      { localId: 8, status: 'FINISHED', startedAtMillis: started - 3_600_000, endedAtMillis: started - 1_800_000 },
    ]) {
      const res = await fetch(`${baseUrl}/api/v1/journeys/sync`, {
        method: 'POST',
        headers: jsonAuth,
        body: JSON.stringify(body),
      });
      assert.equal(res.status, 200);
    }
    for (const body of [
      { localId: 11, journeyLocalId: 7, rideState: 'TOCADA', grossAmount: 18.5 },
      { localId: 12, journeyLocalId: 8, rideState: 'TOCADA', grossAmount: 21.0 },
      { localId: 13, journeyLocalId: 7, rideState: 'REGISTRADA', grossAmount: 24.22 },
    ]) {
      const res = await fetch(`${baseUrl}/api/v1/rides/sync`, {
        method: 'POST',
        headers: jsonAuth,
        body: JSON.stringify({ platform: 'Uber', distanceKm: 5.2, durationMin: 11, ...body }),
      });
      assert.equal(res.status, 200);
    }

    // Snapshot antigo, gravado antes da correção: só leva a corrida registrada.
    const oldSnapshot = {
      schemaVersion: 1,
      journeys: [{ id: 7, status: 'ACTIVE', endedAtMillis: null }],
      rides: [{ id: 13, rideState: 'REGISTRADA', journeyId: 7 }],
    };
    const put = await fetch(`${baseUrl}/api/v1/backup`, {
      method: 'PUT',
      headers: jsonAuth,
      body: JSON.stringify({ snapshot: oldSnapshot, clientUpdatedAt: 5000 }),
    });
    assert.equal(put.status, 200);

    type BackupBody = { snapshot: { rides: Array<{ id: number; rideState: string }> } };
    const openShift = (await (
      await fetch(`${baseUrl}/api/v1/backup`, { headers: { Authorization: `Bearer ${token}` } })
    ).json()) as BackupBody;
    const openIds = openShift.snapshot.rides.map((r) => r.id).sort();
    assert.deepEqual(openIds, [11, 13]);
    assert.equal(oldSnapshot.rides.length, 1); // não muta o que está gravado
    assert.equal(
      openShift.snapshot.rides.find((r) => r.id === 11)!.rideState,
      'TOCADA'
    );

    // Turno encerrado no snapshot: as tocadas dele não voltam mais.
    const closedSnapshot = {
      schemaVersion: 1,
      journeys: [{ id: 7, status: 'FINISHED', endedAtMillis: Date.now() }],
      rides: [{ id: 13, rideState: 'REGISTRADA', journeyId: 7 }],
    };
    await fetch(`${baseUrl}/api/v1/backup`, {
      method: 'PUT',
      headers: jsonAuth,
      body: JSON.stringify({ snapshot: closedSnapshot, clientUpdatedAt: 6000 }),
    });
    const closed = (await (
      await fetch(`${baseUrl}/api/v1/backup`, { headers: { Authorization: `Bearer ${token}` } })
    ).json()) as BackupBody;
    assert.deepEqual(closed.snapshot.rides.map((r) => r.id), [13]);

    // Conta sem snapshot: a recuperação também inclui TOCADAS do turno aberto.
    db.prepare(`UPDATE journeys SET status = 'ACTIVE', ended_at = NULL WHERE driver_id = 'drv-shift' AND local_id = 7`).run();
    db.prepare(`DELETE FROM driver_snapshots WHERE driver_id = 'drv-shift'`).run();
    const recovered = (await (
      await fetch(`${baseUrl}/api/v1/backup`, { headers: { Authorization: `Bearer ${token}` } })
    ).json()) as BackupBody & { reason: string };
    assert.equal(recovered.reason, 'server_recovery');
    assert.deepEqual(recovered.snapshot.rides.map((r) => r.id).sort(), [11, 13]);
  } finally {
    server.close();
  }
});


test('Sync de jornada/abastecimento grava campos aditivos sem apagar com null', async () => {
  const db = createDatabase(':memory:');
  const now = new Date().toISOString();
  db.prepare(
    `INSERT INTO drivers (id, full_name, username, email, password_hash, created_at)
     VALUES ('drv-sync464', 'Motorista Sync', 'motorista.sync464', 'sync464@example.com', 'hash', ?)`
  ).run(now);
  db.prepare(
    `INSERT INTO devices (id, driver_id, hwid_hash, created_at)
     VALUES ('dev-sync464', 'drv-sync464', 'hwid-sync464', ?)`
  ).run(now);
  const token = signAppTokenEd25519({ sub: 'drv-sync464', hwid: 'hwid-sync464', portalType: 'DRIVER' });
  const server = http.createServer(createApp(db));
  await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', resolve));
  const baseUrl = `http://127.0.0.1:${(server.address() as { port: number }).port}`;
  const headers = { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` };
  try {
    const started = Date.now() - 3_600_000;
    let res = await fetch(`${baseUrl}/api/v1/journeys/sync`, {
      method: 'POST', headers,
      body: JSON.stringify({
        localId: 41, status: 'FINISHED', startOdometerKm: 100, endOdometerKm: 180,
        startedAtMillis: started, endedAtMillis: started + 3_000_000, distanceKm: 80,
        totalPausedMillis: 600_000, gpsDistanceKm: 79.5,
        distanceSource: 'GPS', fixedDailyCostBrl: 42.5,
      }),
    });
    assert.equal(res.status, 200);
    // Cliente antigo reenviando sem os campos novos não apaga os valores bons.
    res = await fetch(`${baseUrl}/api/v1/journeys/sync`, {
      method: 'POST', headers,
      body: JSON.stringify({ localId: 41, status: 'FINISHED', startedAtMillis: started }),
    });
    assert.equal(res.status, 200);
    const journey = db.prepare(
      `SELECT total_paused_millis, gps_distance_km, distance_source, fixed_daily_cost_brl
         FROM journeys WHERE driver_id = 'drv-sync464' AND local_id = 41`
    ).get() as Record<string, unknown>;
    assert.deepEqual({ ...journey }, {
      total_paused_millis: 600_000,
      gps_distance_km: 79.5,
      distance_source: 'GPS',
      fixed_daily_cost_brl: 42.5,
    });

    res = await fetch(`${baseUrl}/api/v1/fuelings/sync`, {
      method: 'POST', headers,
      body: JSON.stringify({
        localId: 51, liters: 20, totalPaid: 120, pricePerLiter: 6, odometerKm: 180,
        timestampMillis: started + 1_000, isElectricCharge: false,
        fuelType: 'Gasolina', stationName: 'Posto Teste', journeyLocalId: 41,
      }),
    });
    assert.equal(res.status, 200);
    res = await fetch(`${baseUrl}/api/v1/fuelings/sync`, {
      method: 'POST', headers,
      body: JSON.stringify({ localId: 51, liters: 20, totalPaid: 120, pricePerLiter: 6, timestampMillis: started + 1_000 }),
    });
    assert.equal(res.status, 200);
    const fueling = db.prepare(
      `SELECT fuel_type, station_name, is_electric_charge, journey_local_id
         FROM fuelings WHERE driver_id = 'drv-sync464' AND local_id = 51`
    ).get() as Record<string, unknown>;
    assert.deepEqual({ ...fueling }, {
      fuel_type: 'Gasolina',
      station_name: 'Posto Teste',
      is_electric_charge: 0,
      journey_local_id: 41,
    });
  } finally {
    server.close();
  }
});
