import crypto from 'node:crypto';
import { calculateProfitability } from '../src/shared/rodapro.ts';
import { generateLicenseKey } from './crypto.ts';
import { RodaDb, saveOfferImageFile } from './db.ts';

function buildOfferSvgPrint(params: {
  platformName: string;
  fareBrl: string;
  pickupKm: number;
  dropKm: number;
  etaMin: number;
  pickupAddr: string;
  dropAddr: string;
  verdict: string;
}): string {
  const verdictColor =
    params.verdict === 'aceitar'
      ? '#25D366'
      : params.verdict === 'atenção'
      ? '#ffd23f'
      : '#ff4757';

  const esc = (s: string) =>
    s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');

  return `<svg xmlns="http://www.w3.org/2000/svg" width="540" height="360" viewBox="0 0 540 360">
  <rect width="540" height="360" fill="#0d111a"/>
  <rect x="24" y="24" width="492" height="312" rx="14" fill="#161d2f" stroke="#28334e" stroke-width="1.5"/>
  <text x="46" y="62" fill="#8b93b0" font-family="sans-serif" font-size="14" font-weight="600">${esc(params.platformName.toUpperCase())} · OFERTA CAPTURADA</text>
  <rect x="372" y="42" width="122" height="28" rx="6" fill="${verdictColor}" fill-opacity="0.16" stroke="${verdictColor}" stroke-width="1"/>
  <text x="433" y="61" text-anchor="middle" fill="${verdictColor}" font-family="sans-serif" font-size="13" font-weight="700">${esc(params.verdict.toUpperCase())}</text>
  <text x="46" y="118" fill="#e6ebff" font-family="monospace" font-size="40" font-weight="700">${esc(params.fareBrl)}</text>
  <text x="46" y="152" fill="#8b93b0" font-family="monospace" font-size="15">Embarque ${params.pickupKm.toFixed(1)} km · Corrida ${params.dropKm.toFixed(1)} km · ${params.etaMin} min</text>
  <line x1="46" y1="176" x2="494" y2="176" stroke="#232b42" stroke-width="1"/>
  <circle cx="54" cy="212" r="5" fill="#25D366"/>
  <text x="72" y="217" fill="#e6ebff" font-family="sans-serif" font-size="15">${esc(params.pickupAddr)}</text>
  <circle cx="54" cy="256" r="5" fill="#ffd23f"/>
  <text x="72" y="261" fill="#e6ebff" font-family="sans-serif" font-size="15">${esc(params.dropAddr)}</text>
  <rect x="46" y="284" width="212" height="36" rx="8" fill="#232b42"/>
  <text x="152" y="307" text-anchor="middle" fill="#8b93b0" font-family="sans-serif" font-size="14" font-weight="600">RECUSAR</text>
  <rect x="282" y="284" width="212" height="36" rx="8" fill="${verdictColor}"/>
  <text x="388" y="307" text-anchor="middle" fill="#0a0d14" font-family="sans-serif" font-size="14" font-weight="700">ACEITAR CORRIDA</text>
</svg>`;
}

export function seedDatabaseIfEmpty(db: RodaDb, options?: { skipMediaFiles?: boolean }) {
  const nowIso = new Date().toISOString();

  // 1. Catálogo inicial de plataformas (§13)
  const platformCount = (db.prepare('SELECT COUNT(*) as c FROM platforms').get() as { c: number }).c;
  // Base realmente nova: só nela os dados de demonstração são criados. Depois
  // de um reset no painel (que mantém platforms/config/releases), um banco com
  // 0 motoristas continua vazio em vez de ressuscitar os dados de exemplo.
  const isFreshDatabase = platformCount === 0;
  if (platformCount === 0) {
    const initialPlatforms = [
      {
        id: 'uber',
        name: 'Uber',
        package_name: 'com.ubercab.driver',
        keywords: 'uber|ubercab',
        logo: 'ic_logo_uber',
        mode: 'manual',
        notes: 'App Uber Motorista padrão',
      },
      {
        id: '99',
        name: '99 Motorista',
        package_name: 'com.taxis99',
        keywords: '99|taxis99|didi|99pop|99app',
        logo: 'ic_logo_99',
        mode: 'manual',
        notes: '99Pop / 99 Táxi',
      },
      {
        id: 'indrive',
        name: 'inDrive',
        package_name: 'sinet.startup.inDriver',
        keywords: 'indrive|indriver',
        logo: 'ic_logo_indrive',
        mode: 'manual',
        notes: 'Negociação direta inDrive',
      },
      {
        id: 'lamove',
        name: 'La Move',
        package_name: 'br.com.lamover.taxi.drivermachine',
        keywords: 'la move|lamove|lamover',
        logo: 'ic_logo_lamove',
        mode: 'manual',
        notes: 'Operação regional La Move',
      },
      {
        id: 'rapidocar',
        name: 'RápidoCar',
        package_name: 'br.com.devbase.rapidocar.prestador',
        keywords: 'rapidocar|rapido car|rapidoc',
        logo: 'ic_logo_rapidocar',
        mode: 'auto',
        notes: 'Aceite automático habilitado por padrão (§7)',
      },
      {
        id: 'urban66',
        name: 'Urban66',
        package_name: 'br.com.urban66.taxi.drivermachine',
        keywords: 'urban66|urban 66',
        logo: 'ic_logo_urban66',
        mode: 'manual',
        notes: 'Operação regional Urban66',
      },
      {
        id: 'urbano-norte',
        name: 'Urbano Norte',
        package_name: 'br.com.urbanonorte.taxi.drivermachine',
        keywords: 'urbano norte|urbanonorte',
        logo: 'ic_logo_urbanonorte',
        mode: 'manual',
        notes: 'Operação regional Ji-Paraná / RO',
      },
    ];

    const insertPlat = db.prepare(
      `INSERT INTO platforms (id, name, package_name, keywords, logo, mode, min_fare_brl, max_fare_brl, active, notes, updated_at)
       VALUES (?, ?, ?, ?, ?, ?, NULL, NULL, 1, ?, ?)`
    );
    for (const p of initialPlatforms) {
      insertPlat.run(p.id, p.name, p.package_name, p.keywords, p.logo, p.mode, p.notes, nowIso);
    }
  }

  // 2. Configuração padrão (§13)
  const cfgCount = (db.prepare('SELECT COUNT(*) as c FROM app_config').get() as { c: number }).c;
  if (cfgCount === 0) {
    const defaults: Record<string, unknown> = {
      maintenance_mode: false,
      maintenance_message: 'Sistema em manutenção programada. Voltamos em instantes.',
      force_update_version: 200,
      update_download_url: '/api/v1/app/latest.apk',
      update_page_url: '',
      min_allowed_fare: 10,
      max_allowed_fare: 5000,
      version_blocked: [],
      dialog_message: '',
      dialog_button_text: 'Entendi',
      default_custo_por_km: 1.2,
      default_rkm_min: 1.8,
      default_rh_min: 25.0,
      retention_days: 7,
      max_per_device: 100,
    };
    const insertCfg = db.prepare(
      'INSERT INTO app_config (key, value, updated_at) VALUES (?, ?, ?)'
    );
    for (const [k, v] of Object.entries(defaults)) {
      insertCfg.run(k, JSON.stringify(v), nowIso);
    }
  }

  // 3. Afiliados e Motoristas operacionais de Ji-Paraná / RO
  const driverCount = (db.prepare('SELECT COUNT(*) as c FROM drivers').get() as { c: number }).c;
  if (isFreshDatabase && driverCount === 0) {
    const aff1 = crypto.randomUUID();
    const aff2 = crypto.randomUUID();
    db.prepare(
      `INSERT INTO affiliates (id, name, code, email, phone, commission_pct, active, created_at)
       VALUES (?, ?, ?, ?, ?, ?, 1, ?)`
    ).run(aff1, 'RodaNorte Centro Ji-Paraná', 'RODANORTE-JP', 'parceiro.jp@rodanorte.app.br', '(69) 99214-8800', 20, nowIso);
    db.prepare(
      `INSERT INTO affiliates (id, name, code, email, phone, commission_pct, active, created_at)
       VALUES (?, ?, ?, ?, ?, ?, 1, ?)`
    ).run(aff2, 'Associados BR-364', 'BR364-CAR', 'br364@rodanorte.app.br', '(69) 99381-4420', 15, nowIso);

    const sampleDrivers = [
      {
        id: 'drv-001',
        full_name: 'Carlos Eduardo Mendonça',
        username: 'carlos.mendonca',
        email: 'carlos.mendonca@motorista.ro.br',
        phone: '(69) 99210-3341',
        city: 'Ji-Paraná - RO',
        plan: 'Mensal',
        status: 'Ativo',
        daysOffset: 22,
        online: 1,
        hwid: 'a94f3c8e21d4b0f9c12a7e5b8d3f9012c4e6a8b0d1f2e3a4b5c6d7e8f9a0b1c2',
        code: '2GRFS-K2Y2Z-RV68K',
        label: 'Galaxy A54 · Principal',
        appVersion: '2.0.4 (204)',
        diagOn: 1,
      },
      {
        id: 'drv-002',
        full_name: 'Fernanda Oliveira da Silva',
        username: 'fernanda.silva',
        email: 'fernanda.silva@motorista.ro.br',
        phone: '(69) 99342-1180',
        city: 'Ji-Paraná - RO',
        plan: 'Anual',
        status: 'Ativo',
        daysOffset: 194,
        online: 1,
        hwid: 'b72c1e9a40f8d3b2a56c8e1d9f4a2034b6c8d0e2f4a6b8c0d2e4f6a8b0c2d4e6',
        code: '8KMNP-4X7TQ-WZ91C',
        label: 'Moto G84 · Trabalho',
        appVersion: '2.0.4 (204)',
        diagOn: 1,
      },
      {
        id: 'drv-003',
        full_name: 'Rafael Batista Nogueira',
        username: 'rafael.nogueira',
        email: 'rafael.nogueira@motorista.ro.br',
        phone: '(69) 99901-7752',
        city: 'Ouro Preto do Oeste - RO',
        plan: '3 Meses',
        status: 'Ativo',
        daysOffset: 4,
        online: 0,
        hwid: 'c51d8a7b32e6f1c0d94b2e8a7c3f1056d8e0f2a4b6c8d0e2f4a6b8c0d2e4f6a8',
        code: '5RTYV-9H3JW-QP24M',
        label: 'Redmi Note 13',
        appVersion: '2.0.3 (203)',
        diagOn: 0,
      },
      {
        id: 'drv-004',
        full_name: 'Marcos Vinícius Tavares',
        username: 'marcos.tavares',
        email: 'marcos.tavares@motorista.ro.br',
        phone: '(69) 99277-5509',
        city: 'Cacoal - RO',
        plan: 'Semanal',
        status: 'Ativo',
        daysOffset: 2,
        online: 1,
        hwid: 'd30e7b6c21f5a0d9e83c1f7b6d2e0178e9f1a3b5c7d9e1f3a5b7c9d1e3f5a7b9',
        code: '7DFGH-2N6BC-VX85K',
        label: 'Galaxy S21 FE',
        appVersion: '2.0.4 (204)',
        diagOn: 0,
      },
      {
        id: 'drv-005',
        full_name: 'Juliana Costa Ferreira',
        username: 'juliana.ferreira',
        email: 'juliana.ferreira@motorista.ro.br',
        phone: '(69) 99388-6190',
        city: 'Ji-Paraná - RO',
        plan: 'Vitalícia',
        status: 'Ativo',
        daysOffset: null,
        online: 0,
        hwid: 'e19f6c5d10a4b9e8f72d0a6c5e1f9290f0a2b4c6d8e0f2a4b6c8d0e2f4a6b8c0',
        code: '3JKLM-8P4RS-YZ17W',
        label: 'Poco X6 Pro',
        appVersion: '2.0.4 (204)',
        diagOn: 0,
      },
      {
        id: 'drv-006',
        full_name: 'André Luiz Rocha',
        username: 'andre.rocha',
        email: 'andre.rocha@motorista.ro.br',
        phone: '(69) 99255-0412',
        city: 'Presidente Médici - RO',
        plan: 'Mensal',
        status: 'Suspenso',
        daysOffset: -3,
        online: 0,
        hwid: 'f08a5d4e09b3c8f7a61e9b5d4f0a8301a1b3c5d7e9f1a3b5c7d9e1f3a5b7c9d1',
        code: '9VWXY-6T2DF-GH39N',
        label: 'Moto G54',
        appVersion: '2.0.1 (201)',
        diagOn: 0,
      },
    ];

    const insertDriver = db.prepare(
      `INSERT INTO drivers (id, full_name, username, email, phone, city, password_hash, role, subscription_plan, subscription_status, plan_expires_at, active, last_seen_at, created_at)
       VALUES (?, ?, ?, ?, ?, ?, '!LOCKED_RESET_REQUIRED', 'DRIVER', ?, ?, ?, ?, ?, ?)`
    );
    const insertDevice = db.prepare(
      `INSERT INTO devices (id, driver_id, hwid_hash, device_code, label, manufacturer, model, platform, app_version, battery_pct, battery_charging, accessibility_ok, overlay_ok, is_rooted, lat, lng, location_updated_at, activated_at, license_key_prefix, last_seen_at, online, created_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, 'android', ?, ?, ?, 1, 1, 0, ?, ?, ?, ?, ?, ?, ?, ?)`
    );
    const insertFlags = db.prepare(
      `INSERT INTO device_flags (hwid_hash, diagnostic_on, robot_auto_accept, robot_hard_locked, updated_at)
       VALUES (?, ?, ?, 0, ?)`
    );

    const planKeyMap: Record<string, { plan: string; days: number | null; price: number }> = {
      Mensal: { plan: 'monthly', days: 30, price: 49.9 },
      Anual: { plan: 'yearly', days: 365, price: 419.9 },
      '3 Meses': { plan: '3months', days: 90, price: 129.9 },
      Semanal: { plan: 'weekly', days: 7, price: 19.9 },
      Vitalícia: { plan: 'lifetime', days: null, price: 899.0 },
    };

    const insertLicense = db.prepare(
      `INSERT INTO licenses (id, key_hash, key_sealed, key_prefix, plan, duration_days, seats, status, bound_devices, bound_at, expiry_ts, revoked, revoked_reason, client_name, client_phone, client_email, price_brl, discounted_price_brl, notes, affiliate_id, created_at, updated_at)
       VALUES (?, ?, ?, ?, ?, ?, 1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
    );

    const deviceSpecs = [
      { manufacturer: 'samsung', model: 'SM-S908E', battery: 58, charging: 1, lat: -10.89425, lng: -61.92594 },
      { manufacturer: 'motorola', model: 'Moto G84 5G', battery: 81, charging: 0, lat: -10.88192, lng: -61.94711 },
      { manufacturer: 'xiaomi', model: 'Redmi Note 13', battery: 44, charging: 0, lat: -10.72512, lng: -62.21584 },
      { manufacturer: 'samsung', model: 'SM-G990E', battery: 72, charging: 1, lat: -11.43865, lng: -61.44721 },
      { manufacturer: 'xiaomi', model: 'Poco X6 Pro', battery: 91, charging: 0, lat: -10.87631, lng: -61.95108 },
      { manufacturer: 'motorola', model: 'Moto G54', battery: 23, charging: 0, lat: -11.17534, lng: -61.90122 },
    ];

    sampleDrivers.forEach((d, idx) => {
      const expiresAt =
        d.daysOffset === null
          ? null
          : new Date(Date.now() + d.daysOffset * 86400 * 1000).toISOString();
      const lastSeen = new Date(
        Date.now() - (d.online ? idx * 25_000 : (idx + 2) * 3600_000)
      ).toISOString();

      insertDriver.run(
        d.id,
        d.full_name,
        d.username,
        d.email,
        d.phone,
        d.city,
        d.plan,
        d.status,
        expiresAt,
        d.status === 'Suspenso' ? 0 : 1,
        lastSeen,
        nowIso
      );

      const generated = generateLicenseKey();
      const spec = deviceSpecs[idx] || deviceSpecs[0];
      const activatedAt = new Date(Date.now() - (12 - idx) * 86400 * 1000).toISOString();

      insertDevice.run(
        crypto.randomUUID(),
        d.id,
        d.hwid,
        d.code,
        d.label,
        spec.manufacturer,
        spec.model,
        d.appVersion,
        spec.battery,
        spec.charging,
        spec.lat,
        spec.lng,
        lastSeen,
        activatedAt,
        generated.keyPrefix,
        lastSeen,
        d.online,
        nowIso
      );

      insertFlags.run(d.hwid, d.diagOn, d.id === 'drv-006' ? 0 : 1, nowIso);

      const pm = planKeyMap[d.plan] ?? { plan: 'monthly', days: 30, price: 49.9 };
      const expiryTs =
        d.daysOffset === null
          ? null
          : Math.floor(Date.now() / 1000) + d.daysOffset * 86400;
      const licStatus = d.status === 'Suspenso' ? 'revoked' : d.daysOffset !== null && d.daysOffset < 0 ? 'expired' : 'active';

      insertLicense.run(
        crypto.randomUUID(),
        generated.keyHash,
        generated.keySealed,
        generated.keyPrefix,
        pm.plan,
        pm.days,
        licStatus,
        JSON.stringify([d.hwid]),
        nowIso,
        expiryTs,
        licStatus === 'revoked' ? 1 : 0,
        licStatus === 'revoked' ? 'Inadimplência / revisão operacional' : null,
        d.full_name,
        d.phone,
        d.email,
        pm.price,
        idx % 2 === 0 ? Number((pm.price * 0.9).toFixed(2)) : null,
        'Licença inicial da frota RodaNorte Ji-Paraná',
        idx % 2 === 0 ? aff1 : aff2,
        activatedAt,
        nowIso
      );
    });

    // Duas licenças disponíveis (unused) para estoque comercial
    for (let u = 0; u < 2; u++) {
      const generated = generateLicenseKey();
      insertLicense.run(
        crypto.randomUUID(),
        generated.keyHash,
        generated.keySealed,
        generated.keyPrefix,
        u === 0 ? 'monthly' : 'trial',
        u === 0 ? 30 : 3,
        'unused',
        '[]',
        null,
        null,
        0,
        null,
        u === 0 ? 'Reserva Balcão RodaNorte' : 'Teste Parceiro Ji-Paraná',
        '(69) 99200-1000',
        null,
        u === 0 ? 49.9 : 0,
        null,
        'Chave pronta para ativação no app',
        aff1,
        nowIso,
        nowIso
      );
    }

    // 4. Corridas nos últimos 14 dias (para gráficos e métricas reais por driver_id)
    const platList = [
      { id: 'uber', name: 'Uber', feeRate: 0.22 },
      { id: '99', name: '99 Motorista', feeRate: 0.18 },
      { id: 'rapidocar', name: 'RápidoCar', feeRate: 0.12 },
      { id: 'urbano-norte', name: 'Urbano Norte', feeRate: 0.1 },
      { id: 'indrive', name: 'inDrive', feeRate: 0.09 },
    ];
    const neighborhoods = [
      'Centro (1º Distrito)',
      'Nova Brasília (2º Distrito)',
      'Casa Preta',
      'Jardim dos Migrantes',
      'Dom Bosco',
      'São Pedro',
      'Riachuelo',
      'Bairro Primavera',
    ];

    const insertRide = db.prepare(
      `INSERT INTO rides (id, driver_id, local_id, platform, gross_amount, platform_fee, net_amount, distance_km, duration_min, pickup_dist_km, origin_text, destination_text, origin_neighborhood, destination_neighborhood, destination_risk, quality_rating, auto_accepted, captured_at, created_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
    );

    let localCounter = 1000;
    for (let dayOffset = 13; dayOffset >= 0; dayOffset--) {
      const ridesToday = 4 + ((13 - dayOffset) % 5);
      for (let r = 0; r < ridesToday; r++) {
        const drv = sampleDrivers[(dayOffset + r) % 5];
        const plat = platList[(dayOffset + r * 2) % platList.length];
        const origN = neighborhoods[(dayOffset + r) % neighborhoods.length];
        const destN = neighborhoods[(dayOffset + r + 3) % neighborhoods.length];
        const dist = Number((3.4 + ((r * 1.9 + dayOffset * 0.7) % 11.5)).toFixed(2));
        const pickup = Number((0.6 + ((r * 0.4) % 2.1)).toFixed(2));
        const duration = Math.max(7, Math.round((dist / 28) * 60));
        const gross = Number((11.5 + dist * 2.35).toFixed(2));
        const fee = Number((gross * plat.feeRate).toFixed(2));
        const net = Number((gross - fee).toFixed(2));
        const captured = new Date(
          Date.now() - dayOffset * 86400 * 1000 - (8 - r) * 1800 * 1000
        ).toISOString();

        insertRide.run(
          crypto.randomUUID(),
          drv.id,
          localCounter++,
          plat.name,
          gross,
          fee,
          net,
          dist,
          duration,
          pickup,
          `Av. Marechal Rondon, ${120 + r * 45} - ${origN}`,
          `Rua Mato Grosso, ${310 + r * 30} - ${destN}`,
          origN,
          destN,
          r % 7 === 0 ? 'ATENCAO' : 'BAIXO',
          gross / (dist + pickup) >= 1.8 ? 'OTIMA' : 'REGULAR',
          plat.id === 'rapidocar' ? 1 : 0,
          captured,
          captured
        );
      }
    }

    // 5. Jornadas, eventos de automação e abastecimentos de exemplo
    db.prepare(
      `INSERT INTO journeys (id, driver_id, local_id, status, start_odometer, end_odometer, distance_km, started_at, ended_at)
       VALUES (?, 'drv-001', 101, 'ACTIVE', 84210.5, NULL, 64.2, ?, NULL)`
    ).run(crypto.randomUUID(), new Date(Date.now() - 4 * 3600 * 1000).toISOString());
    db.prepare(
      `INSERT INTO journeys (id, driver_id, local_id, status, start_odometer, end_odometer, distance_km, started_at, ended_at)
       VALUES (?, 'drv-001', 100, 'FINISHED', 84090.0, 84210.5, 120.5, ?, ?)`
    ).run(
      crypto.randomUUID(),
      new Date(Date.now() - 28 * 3600 * 1000).toISOString(),
      new Date(Date.now() - 20 * 3600 * 1000).toISOString()
    );

    const insertEvent = db.prepare(
      `INSERT INTO device_events (id, hwid_hash, driver_id, decision, platform_id, platform_name, fare_brl, created_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?)`
    );
    const sampleEvents = [
      { dec: 'Rejected', pid: 'lamove', pname: 'La Move', fare: 17.0, mins: 4 },
      { dec: 'Accepted', pid: 'rapidocar', pname: 'RápidoCar', fare: 18.0, mins: 18 },
      { dec: 'Rejected', pid: 'rapidocar', pname: 'RápidoCar', fare: 13.0, mins: 32 },
      { dec: 'Accepted', pid: 'urbano-norte', pname: 'Urbano Norte', fare: 21.5, mins: 47 },
      { dec: 'Rejected', pid: 'uber', pname: 'Uber', fare: 11.2, mins: 64 },
    ];
    sampleEvents.forEach((ev) => {
      insertEvent.run(
        crypto.randomUUID(),
        sampleDrivers[0].hwid,
        sampleDrivers[0].id,
        ev.dec,
        ev.pid,
        ev.pname,
        ev.fare,
        new Date(Date.now() - ev.mins * 60_000).toISOString()
      );
    });

    db.prepare(
      `INSERT INTO fuelings (id, driver_id, local_id, liters, total_paid, price_per_liter, odometer_km, fuel_type, station_name, is_electric_charge, timestamp_millis)
       VALUES (?, 'drv-001', 201, 34.5, 206.31, 5.98, 84190.0, 'Gasolina Comum', 'Posto Vitória BR-364', 0, ?)`
    ).run(crypto.randomUUID(), Date.now() - 18 * 3600 * 1000);

    // 6. Ofertas capturadas (prints) somente para dispositivos com diagnostic_on = 1
    const sampleOffers = [
      {
        driver: sampleDrivers[0],
        platformId: 'rapidocar',
        platformName: 'RápidoCar',
        packageName: 'br.com.devbase.rapidocar.prestador',
        fareCents: 2450,
        pickupKm: 0.8,
        dropKm: 7.4,
        etaMin: 15,
        pickupAddr: 'Av. Brasil, 1420 - Nova Brasília, Ji-Paraná',
        dropAddr: 'Av. Marechal Rondon, 890 - Centro, Ji-Paraná',
        rawText:
          'RápidoCar Prestador | Nova corrida | R$ 24,50 | Embarque 0,8 km | Destino 7,4 km (15 min) | Av. Brasil, 1420 | Aceitar | Recusar',
        bounds: '[36,1180][1044,1890]',
        minsAgo: 18,
      },
      {
        driver: sampleDrivers[0],
        platformId: 'uber',
        platformName: 'Uber',
        packageName: 'com.ubercab.driver',
        fareCents: 1120,
        pickupKm: 2.3,
        dropKm: 6.9,
        etaMin: 24,
        pickupAddr: 'Rua T-14, 512 - Nova Brasília, Ji-Paraná',
        dropAddr: 'Rod. BR-364 km 339 - Jardim dos Migrantes',
        rawText:
          'UberX | R$ 11,20 | 2,3 km até embarque | 6,9 km (24 min) | Rua T-14 | Recusar | Aceitar',
        bounds: '[42,1240][1038,1920]',
        minsAgo: 64,
      },
      {
        driver: sampleDrivers[0],
        platformId: 'desconhecida',
        platformName: 'Maxim Driver (Não cadastrada)',
        packageName: 'com.taxsee.driver',
        fareCents: 1940,
        pickupKm: 1.2,
        dropKm: 5.8,
        etaMin: 14,
        pickupAddr: 'Rua Amazonas, 610 - Dom Bosco, Ji-Paraná',
        dropAddr: 'Av. Transcontinental, 2050 - Centro, Ji-Paraná',
        rawText:
          'Maxim Taxsee Driver | R$ 19,40 | Coleta 1,2 km | Percurso 5,8 km | 14 min | Aceitar pedido | Recusar',
        bounds: '[30,1160][1050,1870]',
        minsAgo: 12,
      },
      {
        driver: sampleDrivers[1],
        platformId: '99',
        platformName: '99 Motorista',
        packageName: 'com.taxis99',
        fareCents: 1890,
        pickupKm: 1.4,
        dropKm: 6.2,
        etaMin: 18,
        pickupAddr: 'Rua Menezes Filho, 224 - Centro, Ji-Paraná',
        dropAddr: 'Av. Ji-Paraná, 1840 - Urupá, Ji-Paraná',
        rawText:
          '99Pop | R$ 18,90 | 1,4 km embarque | 6,2 km viagem | 18 min | Aceitar corrida | Recusar',
        bounds: '[28,1190][1052,1880]',
        minsAgo: 41,
      },
    ];

    const insertOffer = db.prepare(
      `INSERT INTO offers (id, driver_id, hwid_hash, device_code, driver_key_prefix, platform_id, platform_name, package_name, fare_cents, pickup_km, drop_km, eta_min, pickup_address, drop_address, raw_text, card_bounds, image_path, image_bytes, lat, lng, calc, captured_at, created_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
    );

    sampleOffers.forEach((o, i) => {
      const offerId = crypto.randomUUID();
      const calc = calculateProfitability({
        fareCents: o.fareCents,
        pickupKm: o.pickupKm,
        dropKm: o.dropKm,
        etaMin: o.etaMin,
      });
      let imagePath: string | null = null;
      let imageBytes = 0;

      if (!options?.skipMediaFiles) {
        const svg = buildOfferSvgPrint({
          platformName: o.platformName,
          fareBrl: `R$ ${(o.fareCents / 100).toFixed(2).replace('.', ',')}`,
          pickupKm: o.pickupKm,
          dropKm: o.dropKm,
          etaMin: o.etaMin,
          pickupAddr: o.pickupAddr,
          dropAddr: o.dropAddr,
          verdict: calc.veredito,
        });
        const saved = saveOfferImageFile(o.driver.hwid, offerId, 'svg', svg);
        imagePath = saved.imagePath;
        imageBytes = saved.bytes;
      }

      const captured = new Date(Date.now() - o.minsAgo * 60_000).toISOString();
      insertOffer.run(
        offerId,
        o.driver.id,
        o.driver.hwid,
        o.driver.code,
        'RA-RN' + (i + 1) + '0K',
        o.platformId,
        o.platformName,
        o.packageName,
        o.fareCents,
        o.pickupKm,
        o.dropKm,
        o.etaMin,
        o.pickupAddr,
        o.dropAddr,
        o.rawText,
        o.bounds,
        imagePath,
        imageBytes,
        -10.8853 + i * 0.004,
        -61.9517 - i * 0.003,
        JSON.stringify(calc),
        captured,
        captured
      );
    });

    // 7. Mural de avisos e release OTA inicial
    db.prepare(
      `INSERT INTO mural_posts (id, author_name, author_role, title, content, priority, published_at)
       VALUES (?, 'Operação RodaNorte', 'super', ?, ?, 'ALTA', ?)`
    ).run(
      crypto.randomUUID(),
      'Atualização de catálogo Urbano Norte e RápidoCar em Ji-Paraná',
      'O pacote com.aistudio.rodanorte.jiparana recebeu sincronização automática para os filtros de R$/km mínimo (R$ 1,80/km) e R$/h (R$ 25,00/h). Mantenha o serviço de acessibilidade ativo apenas durante o turno.',
      new Date(Date.now() - 3 * 3600 * 1000).toISOString()
    );

    db.prepare(
      `INSERT INTO mural_posts (id, author_name, author_role, title, content, priority, published_at)
       VALUES (?, 'Suporte Técnico', 'admin', ?, ?, 'NORMAL', ?)`
    ).run(
      crypto.randomUUID(),
      'Atenção ao hard-lock pós-aceite',
      'Após o aceite de corrida, a bolha entra em bloqueio vermelho de proteção para evitar duplo aceite. Toque na bolha para destravar manualmente ao finalizar o embarque.',
      new Date(Date.now() - 26 * 3600 * 1000).toISOString()
    );

    db.prepare(
      `INSERT OR IGNORE INTO app_releases (version, file_name, size_bytes, sha256, changelog, mandatory, published_at)
       VALUES (204, 'RodaPro-204.apk', 18432910, ?, ?, 0, ?)`
    ).run(
      crypto.createHash('sha256').update('RodaPro-204.apk').digest('hex'),
      'v2.0.4: Melhoria nos 3 portões anti-falso-positivo para 99Pop e Urbano Norte; regra global de tempo a 30 km/h.',
      new Date(Date.now() - 48 * 3600 * 1000).toISOString()
    );

    db.prepare(
      `INSERT INTO panel_logs (id, actor_id, actor_name, actor_role, action, flag, meta, ts, created_at)
       VALUES (?, NULL, 'Sistema', 'system', 'system.seed', 'INIT', ?, ?, ?)`
    ).run(
      crypto.randomUUID(),
      JSON.stringify({ platforms: 7, drivers: sampleDrivers.length }),
      Date.now(),
      nowIso
    );
  }

  // Backfill idempotente para bases pré-existentes da versão inicial sem telemetria avançada
  const needsTelemetryBackfill = db
    .prepare(
      `SELECT COUNT(*) as c FROM devices WHERE driver_id LIKE 'drv-%' AND model IS NULL`
    )
    .get() as { c: number };

  if (needsTelemetryBackfill.c > 0) {
    const specsByDriver: Record<
      string,
      {
        manufacturer: string;
        model: string;
        battery: number;
        charging: number;
        lat: number;
        lng: number;
        online: number;
        minsAgo: number;
      }
    > = {
      'drv-001': { manufacturer: 'samsung', model: 'SM-S908E', battery: 58, charging: 1, lat: -10.89425, lng: -61.92594, online: 1, minsAgo: 0.05 },
      'drv-002': { manufacturer: 'motorola', model: 'Moto G84 5G', battery: 81, charging: 0, lat: -10.88192, lng: -61.94711, online: 1, minsAgo: 0.4 },
      'drv-003': { manufacturer: 'xiaomi', model: 'Redmi Note 13', battery: 44, charging: 0, lat: -10.72512, lng: -62.21584, online: 0, minsAgo: 180 },
      'drv-004': { manufacturer: 'samsung', model: 'SM-G990E', battery: 72, charging: 1, lat: -11.43865, lng: -61.44721, online: 1, minsAgo: 1.2 },
      'drv-005': { manufacturer: 'xiaomi', model: 'Poco X6 Pro', battery: 91, charging: 0, lat: -10.87631, lng: -61.95108, online: 0, minsAgo: 300 },
      'drv-006': { manufacturer: 'motorola', model: 'Moto G54', battery: 23, charging: 0, lat: -11.17534, lng: -61.90122, online: 0, minsAgo: 1440 },
    };

    const existingDevs = db
      .prepare(`SELECT id, driver_id, hwid_hash, created_at FROM devices WHERE driver_id LIKE 'drv-%'`)
      .all() as Array<{ id: string; driver_id: string; hwid_hash: string; created_at: string }>;

    const lics = db
      .prepare(`SELECT key_prefix, bound_devices FROM licenses`)
      .all() as Array<{ key_prefix: string; bound_devices: string }>;

    for (const dev of existingDevs) {
      const spec = specsByDriver[dev.driver_id];
      if (!spec) continue;
      const lic = lics.find((l) => (l.bound_devices || '').includes(dev.hwid_hash));
      const seenIso = new Date(Date.now() - spec.minsAgo * 60_000).toISOString();
      db.prepare(
        `UPDATE devices
         SET manufacturer = COALESCE(manufacturer, ?),
             model = COALESCE(model, ?),
             battery_pct = COALESCE(battery_pct, ?),
             battery_charging = COALESCE(battery_charging, ?),
             accessibility_ok = COALESCE(accessibility_ok, 1),
             overlay_ok = COALESCE(overlay_ok, 1),
             is_rooted = COALESCE(is_rooted, 0),
             lat = COALESCE(lat, ?),
             lng = COALESCE(lng, ?),
             location_updated_at = COALESCE(location_updated_at, ?),
             activated_at = COALESCE(activated_at, ?),
             license_key_prefix = COALESCE(license_key_prefix, ?),
             last_seen_at = ?
         WHERE id = ?`
      ).run(
        spec.manufacturer,
        spec.model,
        spec.battery,
        spec.charging,
        spec.lat,
        spec.lng,
        seenIso,
        dev.created_at,
        lic?.key_prefix ?? null,
        seenIso,
        dev.id
      );
    }
  }

  const eventsCount = (db.prepare('SELECT COUNT(*) as c FROM device_events').get() as { c: number }).c;
  if (eventsCount === 0) {
    const dev1 = db
      .prepare(`SELECT driver_id, hwid_hash FROM devices WHERE driver_id = 'drv-001' LIMIT 1`)
      .get() as { driver_id: string; hwid_hash: string } | undefined;
    if (dev1) {
      const insertEv = db.prepare(
        `INSERT INTO device_events (id, hwid_hash, driver_id, decision, platform_id, platform_name, fare_brl, created_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?)`
      );
      [
        { dec: 'Rejected', pid: 'lamove', pname: 'La Move', fare: 17.0, mins: 4 },
        { dec: 'Accepted', pid: 'rapidocar', pname: 'RápidoCar', fare: 18.0, mins: 18 },
        { dec: 'Rejected', pid: 'rapidocar', pname: 'RápidoCar', fare: 13.0, mins: 32 },
        { dec: 'Accepted', pid: 'urbano-norte', pname: 'Urbano Norte', fare: 21.5, mins: 47 },
        { dec: 'Rejected', pid: 'uber', pname: 'Uber', fare: 11.2, mins: 64 },
      ].forEach((ev) => {
        insertEv.run(
          crypto.randomUUID(),
          dev1.hwid_hash,
          dev1.driver_id,
          ev.dec,
          ev.pid,
          ev.pname,
          ev.fare,
          new Date(Date.now() - ev.mins * 60_000).toISOString()
        );
      });
    }
  }

  const journeyCount = (db.prepare('SELECT COUNT(*) as c FROM journeys').get() as { c: number }).c;
  if (journeyCount === 0) {
    const drv1Exists = db.prepare(`SELECT id FROM drivers WHERE id = 'drv-001'`).get();
    if (drv1Exists) {
      db.prepare(
        `INSERT OR IGNORE INTO journeys (id, driver_id, local_id, status, start_odometer, end_odometer, distance_km, started_at, ended_at)
         VALUES (?, 'drv-001', 101, 'ACTIVE', 84210.5, NULL, 64.2, ?, NULL)`
      ).run(crypto.randomUUID(), new Date(Date.now() - 4 * 3600 * 1000).toISOString());
      db.prepare(
        `INSERT OR IGNORE INTO journeys (id, driver_id, local_id, status, start_odometer, end_odometer, distance_km, started_at, ended_at)
         VALUES (?, 'drv-001', 100, 'FINISHED', 84090.0, 84210.5, 120.5, ?, ?)`
      ).run(
        crypto.randomUUID(),
        new Date(Date.now() - 28 * 3600 * 1000).toISOString(),
        new Date(Date.now() - 20 * 3600 * 1000).toISOString()
      );
    }
  }

  const unknownPkgExists = db
    .prepare(`SELECT COUNT(*) as c FROM offers WHERE package_name = 'com.taxsee.driver'`)
    .get() as { c: number };
  if (unknownPkgExists.c === 0) {
    const dev1 = db
      .prepare(`SELECT driver_id, hwid_hash, device_code FROM devices WHERE driver_id = 'drv-001' LIMIT 1`)
      .get() as { driver_id: string; hwid_hash: string; device_code: string | null } | undefined;
    if (dev1) {
      const offerId = crypto.randomUUID();
      const calc = calculateProfitability({
        fareCents: 1940,
        pickupKm: 1.2,
        dropKm: 5.8,
        etaMin: 14,
      });
      let imagePath: string | null = null;
      let imageBytes = 0;
      if (!options?.skipMediaFiles) {
        const svg = buildOfferSvgPrint({
          platformName: 'Maxim Driver (Não cadastrada)',
          fareBrl: 'R$ 19,40',
          pickupKm: 1.2,
          dropKm: 5.8,
          etaMin: 14,
          pickupAddr: 'Rua Amazonas, 610 - Dom Bosco, Ji-Paraná',
          dropAddr: 'Av. Transcontinental, 2050 - Centro, Ji-Paraná',
          verdict: calc.veredito,
        });
        const saved = saveOfferImageFile(dev1.hwid_hash, offerId, 'svg', svg);
        imagePath = saved.imagePath;
        imageBytes = saved.bytes;
      }
      const captured = new Date(Date.now() - 12 * 60_000).toISOString();
      db.prepare(
        `INSERT INTO offers (id, driver_id, hwid_hash, device_code, driver_key_prefix, platform_id, platform_name, package_name, fare_cents, pickup_km, drop_km, eta_min, pickup_address, drop_address, raw_text, card_bounds, image_path, image_bytes, lat, lng, calc, captured_at, created_at)
         VALUES (?, ?, ?, ?, 'RA-RN10K', 'desconhecida', 'Maxim Driver (Não cadastrada)', 'com.taxsee.driver', 1940, 1.2, 5.8, 14, 'Rua Amazonas, 610 - Dom Bosco, Ji-Paraná', 'Av. Transcontinental, 2050 - Centro, Ji-Paraná', 'Maxim Taxsee Driver | R$ 19,40 | Coleta 1,2 km | Percurso 5,8 km | 14 min | Aceitar pedido | Recusar', '[30,1160][1050,1870]', ?, ?, -10.891, -61.931, ?, ?, ?)`
      ).run(
        offerId,
        dev1.driver_id,
        dev1.hwid_hash,
        dev1.device_code || '2GRFS-K2Y2Z-RV68K',
        imagePath,
        imageBytes,
        JSON.stringify(calc),
        captured,
        captured
      );
    }
  }
}
