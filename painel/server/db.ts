import fs from 'node:fs';
import path from 'node:path';
import crypto from 'node:crypto';
import { DatabaseSync } from 'node:sqlite';
import { seedPlatformCatalog } from './platformCatalog.ts';
import { seedRobotPlans } from './robotPolicy.ts';
import { backfillLegacyTelemetry } from './telemetryStore.ts';
import { seedSystemConfig } from './systemConfig.ts';

export type RodaDb = DatabaseSync;

// Em produção, use RODAPRO_DATA_DIR apontando para um disco persistente:
// o filesystem padrão de hospedagens efêmeras é limpo a cada deploy/restart.
const DATA_DIR = path.resolve(
  process.env.RODAPRO_DATA_DIR || path.join(process.cwd(), 'data')
);
export const UPLOADS_OFFERS_DIR = path.resolve(DATA_DIR, 'uploads', 'offers');
export const UPLOADS_RELEASES_DIR = path.resolve(DATA_DIR, 'uploads', 'releases');

export function ensureDataDirs() {
  fs.mkdirSync(DATA_DIR, { recursive: true });
  fs.mkdirSync(UPLOADS_OFFERS_DIR, { recursive: true });
  fs.mkdirSync(UPLOADS_RELEASES_DIR, { recursive: true });
}

/** Caminho padrao do banco SQLite (usado pelo backup/restore). */
export function getDatabasePath(): string {
  return path.resolve(DATA_DIR, 'rodapro.db');
}

export function createDatabase(dbPath?: string): RodaDb {
  const resolved = dbPath ?? getDatabasePath();
  if (resolved !== ':memory:') {
    ensureDataDirs();
  }
  const db = new DatabaseSync(resolved);
  db.exec('PRAGMA foreign_keys = ON;');
  if (resolved !== ':memory:') {
    db.exec('PRAGMA journal_mode = WAL;');
  }

  db.exec(`
    CREATE TABLE IF NOT EXISTS admins (
      id            TEXT PRIMARY KEY,
      username      TEXT UNIQUE NOT NULL,
      email         TEXT,
      password_hash TEXT NOT NULL,
      role          TEXT NOT NULL DEFAULT 'admin',
      active        INTEGER DEFAULT 1,
      created_by    TEXT REFERENCES admins(id),
      created_at    TEXT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS affiliates (
      id              TEXT PRIMARY KEY,
      name            TEXT NOT NULL,
      code            TEXT UNIQUE NOT NULL,
      email           TEXT,
      phone           TEXT,
      commission_pct  REAL DEFAULT 20.0,
      active          INTEGER DEFAULT 1,
      created_at      TEXT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS drivers (
      id                  TEXT PRIMARY KEY,
      full_name           TEXT NOT NULL,
      username            TEXT UNIQUE NOT NULL,
      email               TEXT UNIQUE NOT NULL,
      phone               TEXT,
      city                TEXT DEFAULT 'Ji-Paraná - RO',
      password_hash       TEXT NOT NULL,
      role                TEXT NOT NULL DEFAULT 'DRIVER',
      subscription_plan   TEXT DEFAULT 'Pro',
      subscription_status TEXT DEFAULT 'Ativo',
      plan_expires_at     TEXT,
      active              INTEGER DEFAULT 1,
      prints_enabled      INTEGER NOT NULL DEFAULT 0,
      last_seen_at        TEXT,
      created_at          TEXT NOT NULL,
      created_by          TEXT REFERENCES admins(id)
    );
    CREATE INDEX IF NOT EXISTS idx_drivers_status_city ON drivers(subscription_status, city);

    CREATE TABLE IF NOT EXISTS devices (
      id                  TEXT PRIMARY KEY,
      driver_id           TEXT REFERENCES drivers(id) ON DELETE CASCADE,
      hwid_hash           TEXT UNIQUE NOT NULL,
      device_code         TEXT,
      label               TEXT,
      manufacturer        TEXT,
      model               TEXT,
      platform            TEXT DEFAULT 'android',
      app_version         TEXT,
      battery_pct         INTEGER,
      battery_charging    INTEGER DEFAULT 0,
      accessibility_ok    INTEGER DEFAULT 1,
      overlay_ok          INTEGER DEFAULT 1,
      is_rooted           INTEGER DEFAULT 0,
      lat                 REAL,
      lng                 REAL,
      location_updated_at TEXT,
      activated_at        TEXT,
      license_key_prefix  TEXT,
      last_seen_at        TEXT,
      online              INTEGER DEFAULT 0,
      created_at          TEXT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_devices_driver ON devices(driver_id);

    CREATE TABLE IF NOT EXISTS device_events (
      id            TEXT PRIMARY KEY,
      hwid_hash     TEXT NOT NULL,
      driver_id     TEXT REFERENCES drivers(id) ON DELETE CASCADE,
      decision      TEXT NOT NULL,
      platform_id   TEXT,
      platform_name TEXT,
      fare_brl      REAL,
      created_at    TEXT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_device_events_hwid ON device_events(hwid_hash, created_at DESC);

    CREATE TABLE IF NOT EXISTS licenses (
      id                   TEXT PRIMARY KEY,
      key_hash             TEXT UNIQUE NOT NULL,
      key_sealed           TEXT,
      key_prefix           TEXT NOT NULL,
      plan                 TEXT NOT NULL,
      duration_days        INTEGER,
      seats                INTEGER DEFAULT 1,
      status               TEXT NOT NULL DEFAULT 'unused',
      bound_devices        TEXT DEFAULT '[]',
      bound_at             TEXT,
      expiry_ts            INTEGER,
      revoked              INTEGER DEFAULT 0,
      revoked_reason       TEXT,
      client_name          TEXT,
      client_phone         TEXT,
      client_email         TEXT,
      robot_enabled        INTEGER NOT NULL DEFAULT 1,
      price_brl            REAL,
      discounted_price_brl REAL,
      notes                TEXT,
      affiliate_id         TEXT REFERENCES affiliates(id),
      driver_id            TEXT REFERENCES drivers(id) ON DELETE SET NULL,
      created_by           TEXT REFERENCES admins(id),
      created_at           TEXT NOT NULL,
      updated_at           TEXT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_licenses_status_plan ON licenses(status, plan);
    CREATE INDEX IF NOT EXISTS idx_licenses_expiry ON licenses(expiry_ts);

    CREATE TABLE IF NOT EXISTS platforms (
      id            TEXT PRIMARY KEY,
      name          TEXT NOT NULL,
      package_name  TEXT NOT NULL,
      keywords      TEXT,
      logo          TEXT,
      mode          TEXT NOT NULL DEFAULT 'manual',
      min_fare_brl  REAL,
      max_fare_brl  REAL,
      active        INTEGER DEFAULT 1,
      notes         TEXT,
      updated_at    TEXT NOT NULL,
      updated_by    TEXT REFERENCES admins(id)
    );

    -- Quais plataformas cada motorista pode monitorar. Plataformas novas
    -- entram desligadas e só aparecem no app depois que o ADM habilita o
    -- motorista em Motoristas -> Plataformas.
    CREATE TABLE IF NOT EXISTS driver_platforms (
      driver_id   TEXT NOT NULL REFERENCES drivers(id) ON DELETE CASCADE,
      platform_id TEXT NOT NULL REFERENCES platforms(id) ON DELETE CASCADE,
      enabled     INTEGER NOT NULL DEFAULT 0,
      updated_at  TEXT NOT NULL,
      PRIMARY KEY (driver_id, platform_id)
    );

    -- Candidatas a novas plataformas: uma linha por package (UNIQUE).
    -- A amostra é um JSON compacto sanitizado; nunca guardamos print/PII aqui.
    CREATE TABLE IF NOT EXISTS platform_candidates (
      id                        TEXT PRIMARY KEY,
      package_name              TEXT NOT NULL UNIQUE,
      detected_app_name         TEXT,
      occurrences               INTEGER NOT NULL DEFAULT 0,
      drivers_count             INTEGER NOT NULL DEFAULT 0,
      sample_payload_sanitized  TEXT NOT NULL DEFAULT '{}',
      status                    TEXT NOT NULL DEFAULT 'pending',
      ai_analysis_json          TEXT,
      ai_confidence             REAL,
      suggested_config_json     TEXT,
      first_seen_at             TEXT NOT NULL,
      last_seen_at              TEXT NOT NULL,
      driver_ids_json           TEXT NOT NULL DEFAULT '[]',
      created_at                TEXT NOT NULL,
      updated_at                TEXT NOT NULL
    );
    CREATE TABLE IF NOT EXISTS platform_ignorelist (
      package_name TEXT PRIMARY KEY,
      reason       TEXT,
      ignored_by   TEXT,
      created_at   TEXT NOT NULL
    );

    -- Metadados do sistema (ex.: platforms_catalog_version incremental).
    CREATE TABLE IF NOT EXISTS system_config (
      key        TEXT PRIMARY KEY,
      value      TEXT NOT NULL,
      updated_at TEXT NOT NULL
    );

    -- Consumo de IA por ação (chave do provedor nunca é gravada aqui).
    CREATE TABLE IF NOT EXISTS ai_usage_logs (
      id                 TEXT PRIMARY KEY,
      action_type        TEXT NOT NULL,
      target_ref         TEXT,
      model              TEXT,
      prompt_tokens      INTEGER NOT NULL DEFAULT 0,
      completion_tokens  INTEGER NOT NULL DEFAULT 0,
      total_tokens       INTEGER NOT NULL DEFAULT 0,
      estimated_cost     REAL NOT NULL DEFAULT 0,
      status             TEXT NOT NULL DEFAULT 'success',
      error_message      TEXT,
      requested_by       TEXT,
      created_at         TEXT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_ai_usage_created_at ON ai_usage_logs(created_at DESC);
    CREATE INDEX IF NOT EXISTS idx_ai_usage_action ON ai_usage_logs(action_type, created_at DESC);

    -- Incidentes agrupados do detector anti-loop / anomalias de captura.
    CREATE TABLE IF NOT EXISTS ride_anomaly_groups (
      id              TEXT PRIMARY KEY,
      source          TEXT NOT NULL DEFAULT 'rides',
      platform        TEXT,
      driver_id       TEXT,
      app_version     TEXT,
      anomaly_type    TEXT NOT NULL,
      status          TEXT NOT NULL DEFAULT 'quarantined',
      occurrences     INTEGER NOT NULL DEFAULT 0,
      window_ms       INTEGER NOT NULL DEFAULT 0,
      first_seen_ms   INTEGER NOT NULL,
      last_seen_ms    INTEGER NOT NULL,
      samples_json    TEXT NOT NULL DEFAULT '[]',
      created_at      TEXT NOT NULL,
      updated_at      TEXT NOT NULL,
      reviewed_by     TEXT,
      reviewed_at     TEXT
    );
    CREATE INDEX IF NOT EXISTS idx_ride_anomaly_groups_status
      ON ride_anomaly_groups(status, last_seen_ms DESC);

    CREATE TABLE IF NOT EXISTS offers (
      id                TEXT PRIMARY KEY,
      driver_id         TEXT NOT NULL REFERENCES drivers(id) ON DELETE CASCADE,
      hwid_hash         TEXT,
      device_code       TEXT,
      driver_key_prefix TEXT,
      platform_id       TEXT,
      platform_name     TEXT,
      package_name      TEXT,
      fare_cents        INTEGER,
      pickup_km         REAL,
      drop_km           REAL,
      eta_min           INTEGER,
      pickup_address    TEXT,
      drop_address      TEXT,
      raw_text          TEXT,
      card_bounds       TEXT,
      image_path        TEXT,
      image_bytes       INTEGER,
      lat               REAL,
      lng               REAL,
      calc              TEXT,
      captured_at       TEXT,
      created_at        TEXT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_offers_driver ON offers(driver_id, captured_at DESC);
    CREATE INDEX IF NOT EXISTS idx_offers_device ON offers(hwid_hash, captured_at DESC);

    CREATE TABLE IF NOT EXISTS rides (
      id                       TEXT PRIMARY KEY,
      driver_id                TEXT NOT NULL REFERENCES drivers(id) ON DELETE CASCADE,
      local_id                 INTEGER,
      platform                 TEXT,
      gross_amount             REAL,
      platform_fee             REAL,
      net_amount               REAL,
      distance_km              REAL,
      duration_min             INTEGER,
      pickup_dist_km           REAL,
      origin_text              TEXT,
      destination_text         TEXT,
      origin_neighborhood      TEXT,
      destination_neighborhood TEXT,
      destination_risk         TEXT,
      quality_rating           TEXT,
      auto_accepted            INTEGER DEFAULT 0,
      status                   TEXT DEFAULT 'aceita',
      journey_local_id         INTEGER,
      estimated_cost           REAL,
      net_profit               REAL,
      notes                    TEXT,
      capture_source           TEXT,
      ride_state               TEXT,
      captured_at              TEXT,
      created_at               TEXT NOT NULL,
      fingerprint              TEXT,
      is_duplicate             INTEGER NOT NULL DEFAULT 0,
      anomaly_type             TEXT,
      anomaly_group_id         TEXT,
      UNIQUE(driver_id, local_id)
    );
    CREATE INDEX IF NOT EXISTS idx_rides_driver_captured ON rides(driver_id, captured_at DESC);

    CREATE TABLE IF NOT EXISTS journeys (
      id             TEXT PRIMARY KEY,
      driver_id      TEXT NOT NULL REFERENCES drivers(id) ON DELETE CASCADE,
      local_id       INTEGER,
      status         TEXT,
      start_odometer REAL,
      end_odometer   REAL,
      distance_km    REAL,
      started_at     TEXT,
      ended_at       TEXT,
      total_paused_millis INTEGER,
      gps_distance_km REAL,
      distance_source TEXT,
      fixed_daily_cost_brl REAL,
      UNIQUE(driver_id, local_id)
    );

    CREATE TABLE IF NOT EXISTS fuelings (
      id                 TEXT PRIMARY KEY,
      driver_id          TEXT NOT NULL REFERENCES drivers(id) ON DELETE CASCADE,
      local_id           INTEGER,
      liters             REAL,
      total_paid         REAL,
      price_per_liter    REAL,
      odometer_km        REAL,
      fuel_type          TEXT,
      station_name       TEXT,
      is_electric_charge INTEGER DEFAULT 0,
      journey_local_id   INTEGER,
      timestamp_millis   INTEGER,
      UNIQUE(driver_id, local_id)
    );

    CREATE TABLE IF NOT EXISTS device_flags (
      hwid_hash         TEXT PRIMARY KEY,
      diagnostic_on     INTEGER DEFAULT 0,
      robot_auto_accept INTEGER DEFAULT 1,
      robot_hard_locked INTEGER DEFAULT 0,
      updated_at        TEXT NOT NULL,
      updated_by        TEXT REFERENCES admins(id)
    );

    CREATE TABLE IF NOT EXISTS app_config (
      key        TEXT PRIMARY KEY,
      value      TEXT NOT NULL,
      updated_at TEXT NOT NULL,
      updated_by TEXT REFERENCES admins(id)
    );

    -- Marcadores de migração que NÃO contam como configuração do painel
    -- (não podem tornar uma base nova "não vazia" para o seed).
    CREATE TABLE IF NOT EXISTS app_migrations (
      key        TEXT PRIMARY KEY,
      applied_at TEXT NOT NULL
    );

    -- Segredos que precisam sobreviver a restart/deploy (o processo pode ser
    -- recriado e, sem isso, todo token de app era invalidado a cada boot).
    CREATE TABLE IF NOT EXISTS server_secrets (
      name       TEXT PRIMARY KEY,
      value      TEXT NOT NULL,
      created_at TEXT NOT NULL
    );

    -- Prints (screenshots) das ofertas detectadas no app do motorista.
    CREATE TABLE IF NOT EXISTS captures (
      id               TEXT PRIMARY KEY,
      driver_id        TEXT,
      platform_name    TEXT NOT NULL,
      fare_brl         REAL NOT NULL DEFAULT 0,
      total_km         REAL NOT NULL DEFAULT 0,
      duration_minutes INTEGER NOT NULL DEFAULT 0,
      action           TEXT NOT NULL DEFAULT '',
      reason           TEXT NOT NULL DEFAULT '',
      width            INTEGER NOT NULL DEFAULT 0,
      height           INTEGER NOT NULL DEFAULT 0,
      image_b64        TEXT NOT NULL,
      captured_at      TEXT NOT NULL,
      created_at       TEXT NOT NULL,
      package_name     TEXT
    );
    CREATE INDEX IF NOT EXISTS idx_captures_created_at ON captures(created_at);

    -- Log textual da detecção: nós crus da árvore de acessibilidade + o
    -- resultado do gate/parse. Evidência para corrigir o parser de cada
    -- plataforma contra o texto REAL (o print visual não mostra isso).
    CREATE TABLE IF NOT EXISTS parse_diagnostics (
      id            TEXT PRIMARY KEY,
      driver_id     TEXT,
      platform_name TEXT NOT NULL,
      package_name  TEXT NOT NULL DEFAULT '',
      nodes_text    TEXT NOT NULL,
      gate_result   TEXT NOT NULL DEFAULT '',
      parsed        TEXT NOT NULL DEFAULT '',
      captured_at   TEXT NOT NULL,
      created_at    TEXT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_parse_diag_created_at ON parse_diagnostics(created_at);

    -- Cache do servico de mapas proprio (enderecos e rotas).
    CREATE TABLE IF NOT EXISTS geo_cache (
      query_key  TEXT PRIMARY KEY,
      payload    TEXT NOT NULL,
      created_at TEXT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS mural_posts (
      id           TEXT PRIMARY KEY,
      author_name  TEXT,
      author_role  TEXT,
      title        TEXT NOT NULL,
      content      TEXT NOT NULL,
      priority     TEXT DEFAULT 'NORMAL',
      published_at TEXT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS notifications (
      id         TEXT PRIMARY KEY,
      driver_id  TEXT REFERENCES drivers(id) ON DELETE CASCADE,
      title      TEXT,
      body       TEXT,
      category   TEXT DEFAULT 'SISTEMA',
      is_read    INTEGER DEFAULT 0,
      created_at TEXT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS panel_logs (
      id         TEXT PRIMARY KEY,
      actor_id   TEXT,
      actor_name TEXT,
      actor_role TEXT,
      action     TEXT NOT NULL,
      flag       TEXT,
      meta       TEXT,
      ts         INTEGER NOT NULL,
      created_at TEXT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_panel_logs_ts ON panel_logs(ts DESC);

    CREATE TABLE IF NOT EXISTS app_releases (
      version      INTEGER PRIMARY KEY,
      file_name    TEXT NOT NULL,
      size_bytes   INTEGER,
      sha256       TEXT,
      changelog    TEXT,
      mandatory    INTEGER DEFAULT 0,
      published_at TEXT NOT NULL
    );

    -- Canal DEV (build do desenvolvedor): version é a mesma do prod, por isso
    -- tabela separada (na mesma tabela o INSERT OR REPLACE apagaria a linha prod).
    CREATE TABLE IF NOT EXISTS app_releases_dev (
      version      INTEGER PRIMARY KEY,
      file_name    TEXT NOT NULL,
      size_bytes   INTEGER,
      sha256       TEXT,
      changelog    TEXT,
      mandatory    INTEGER DEFAULT 0,
      published_at TEXT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS refresh_tokens (
      id         TEXT PRIMARY KEY,
      driver_id  TEXT NOT NULL REFERENCES drivers(id) ON DELETE CASCADE,
      token_hash TEXT UNIQUE NOT NULL,
      hwid_hash  TEXT,
      expires_at TEXT NOT NULL,
      revoked    INTEGER DEFAULT 0,
      created_at TEXT NOT NULL
    );

    -- Backup/restauração dos dados locais do app por motorista. Uma linha por
    -- driver_id (upsert): o conteúdo completo (corridas, jornadas,
    -- abastecimentos, resumo do turno) fica serializado em snapshot_json e o
    -- app restaura a partir dele. A migração é idempotente.
    CREATE TABLE IF NOT EXISTS driver_snapshots (
      driver_id      TEXT PRIMARY KEY REFERENCES drivers(id) ON DELETE CASCADE,
      schema_version INTEGER NOT NULL,
      reason         TEXT NOT NULL DEFAULT 'auto',
      snapshot_json  TEXT NOT NULL,
      updated_at     TEXT NOT NULL
    );

    -- Histórico de fechamentos de turno. Cada POST /api/v1/shifts/close cria
    -- uma linha nova; NUNCA altera driver_snapshots (backup completo do app).
    CREATE TABLE IF NOT EXISTS driver_shift_closures (
      id               INTEGER PRIMARY KEY AUTOINCREMENT,
      driver_id        TEXT NOT NULL REFERENCES drivers(id) ON DELETE CASCADE,
      journey_local_id INTEGER,
      summary_json     TEXT,
      snapshot_json    TEXT,
      closed_at        TEXT NOT NULL,
      created_at       TEXT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_shift_closures_driver_closed
      ON driver_shift_closures(driver_id, closed_at DESC);
    CREATE UNIQUE INDEX IF NOT EXISTS idx_shift_closures_driver_journey
      ON driver_shift_closures(driver_id, journey_local_id);

    -- =====================================================================
    -- RodaNorte v4: catálogo dinâmico, política do robô e telemetria.
    -- =====================================================================

    CREATE TABLE IF NOT EXISTS robot_plans (
      id                        TEXT PRIMARY KEY,
      display_name              TEXT NOT NULL,
      priority_rank             INTEGER NOT NULL DEFAULT 100,
      default_robot_delay_ms    INTEGER NOT NULL DEFAULT 600,
      default_robot_jitter_ms   INTEGER NOT NULL DEFAULT 0,
      default_robot_unlocked    INTEGER NOT NULL DEFAULT 0,
      is_default                INTEGER NOT NULL DEFAULT 0,
      is_system                 INTEGER NOT NULL DEFAULT 0,
      active                    INTEGER NOT NULL DEFAULT 1,
      created_at_ms             INTEGER NOT NULL,
      updated_at_ms             INTEGER NOT NULL
    );

    CREATE TABLE IF NOT EXISTS platforms_catalog (
      slug                         TEXT PRIMARY KEY,
      display_name                 TEXT NOT NULL,
      short_code                   TEXT NOT NULL,
      package_name                 TEXT NOT NULL,
      brand_color_hex              TEXT NOT NULL DEFAULT '#F5B800',
      icon_url                     TEXT,
      preset_icon                  TEXT,
      default_fee_pct              REAL NOT NULL DEFAULT 0,
      notification_parser_profile  TEXT NOT NULL DEFAULT '{}',
      supports_robot               INTEGER NOT NULL DEFAULT 0,
      is_active                    INTEGER NOT NULL DEFAULT 1,
      sort_order                   INTEGER NOT NULL DEFAULT 100,
      keywords                     TEXT,
      min_fare_brl                 REAL,
      max_fare_brl                 REAL,
      logo_b64                     TEXT,
      created_at_ms                INTEGER NOT NULL,
      updated_at_ms                INTEGER NOT NULL,
      updated_by                   TEXT,
      short_name                   TEXT,
      accent_color                 TEXT,
      parser_rules_json            TEXT,
      card_variants_json           TEXT NOT NULL DEFAULT '[]',
      active                       INTEGER NOT NULL DEFAULT 1,
      is_dynamic                   INTEGER NOT NULL DEFAULT 0,
      version                      INTEGER NOT NULL DEFAULT 1,
      updated_at                   TEXT
    );
    CREATE INDEX IF NOT EXISTS idx_platforms_catalog_active
      ON platforms_catalog(is_active, sort_order);

    CREATE TABLE IF NOT EXISTS offer_telemetry_events (
      id                       TEXT PRIMARY KEY,
      client_event_id          TEXT,
      source                   TEXT NOT NULL DEFAULT 'app',
      source_id                TEXT,
      driver_id                TEXT,
      driver_name              TEXT,
      device_hwid              TEXT,
      platform_slug            TEXT NOT NULL,
      platform_name            TEXT,
      package_name             TEXT,
      city_key                 TEXT NOT NULL DEFAULT 'ji-parana-ro',
      offer_id                 TEXT,
      captured_at_ms           INTEGER NOT NULL,
      decision_at_ms           INTEGER,
      executed_at_ms           INTEGER,
      offered_fare_brl         REAL NOT NULL DEFAULT 0,
      offered_pickup_km        REAL NOT NULL DEFAULT 0,
      offered_trip_km          REAL NOT NULL DEFAULT 0,
      offered_total_km         REAL NOT NULL DEFAULT 0,
      gps_actual_km            REAL,
      gps_distortion_pct       REAL,
      eta_min                  INTEGER,
      duration_min             INTEGER,
      origin_text              TEXT,
      destination_text         TEXT,
      origin_neighborhood      TEXT,
      destination_neighborhood TEXT,
      time_block               TEXT NOT NULL DEFAULT '00-05',
      day_type                 TEXT NOT NULL DEFAULT 'weekday',
      profile                  TEXT NOT NULL DEFAULT 'short',
      outcome                  TEXT NOT NULL DEFAULT 'detected',
      accepted                 INTEGER NOT NULL DEFAULT 0,
      auto_accepted            INTEGER NOT NULL DEFAULT 0,
      robot_id                 TEXT,
      robot_decision           TEXT,
      robot_reason             TEXT,
      robot_delay_planned_ms   INTEGER,
      robot_delay_applied_ms   INTEGER,
      context_multiplier       REAL NOT NULL DEFAULT 1.0,
      context_label            TEXT,
      absolute_score           REAL,
      contextual_score         REAL,
      platform_fee_pct         REAL,
      raw_json                 TEXT,
      fingerprint              TEXT,
      is_duplicate             INTEGER NOT NULL DEFAULT 0,
      anomaly_type             TEXT,
      anomaly_group_id         TEXT,
      created_at_ms            INTEGER NOT NULL,
      updated_at_ms            INTEGER NOT NULL
    );
    CREATE UNIQUE INDEX IF NOT EXISTS idx_telemetry_client_event
      ON offer_telemetry_events(device_hwid, client_event_id)
      WHERE client_event_id IS NOT NULL AND device_hwid IS NOT NULL;
    CREATE UNIQUE INDEX IF NOT EXISTS idx_telemetry_legacy_source
      ON offer_telemetry_events(source, source_id)
      WHERE source_id IS NOT NULL;
    CREATE INDEX IF NOT EXISTS idx_telemetry_captured_at
      ON offer_telemetry_events(captured_at_ms DESC);
    CREATE INDEX IF NOT EXISTS idx_telemetry_platform_time
      ON offer_telemetry_events(platform_slug, captured_at_ms DESC);
    CREATE INDEX IF NOT EXISTS idx_telemetry_driver_time
      ON offer_telemetry_events(driver_id, captured_at_ms DESC);

    CREATE TABLE IF NOT EXISTS calibration_run_logs (
      id                  TEXT PRIMARY KEY,
      date_key            TEXT NOT NULL,
      city_key            TEXT NOT NULL DEFAULT 'ji-parana-ro',
      mode                TEXT NOT NULL DEFAULT 'dev',
      trigger_source      TEXT NOT NULL DEFAULT 'manual',
      status              TEXT NOT NULL,
      phase               INTEGER NOT NULL DEFAULT 0,
      sample_size         INTEGER NOT NULL DEFAULT 0,
      model               TEXT,
      payload_json        TEXT,
      response_json       TEXT,
      prompt_tokens       INTEGER NOT NULL DEFAULT 0,
      completion_tokens   INTEGER NOT NULL DEFAULT 0,
      total_tokens        INTEGER NOT NULL DEFAULT 0,
      estimated_cost_usd  REAL NOT NULL DEFAULT 0,
      error               TEXT,
      started_at_ms       INTEGER NOT NULL,
      finished_at_ms      INTEGER,
      duration_ms         INTEGER,
      triggered_by        TEXT,
      created_at          TEXT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_calibration_runs_started
      ON calibration_run_logs(started_at_ms DESC);
    CREATE INDEX IF NOT EXISTS idx_calibration_runs_date
      ON calibration_run_logs(date_key, city_key);

    CREATE TABLE IF NOT EXISTS daily_calibration (
      date_key           TEXT NOT NULL,
      city_key           TEXT NOT NULL DEFAULT 'ji-parana-ro',
      status             TEXT NOT NULL DEFAULT 'active',
      phase              INTEGER NOT NULL DEFAULT 0,
      model              TEXT,
      source             TEXT NOT NULL DEFAULT 'fallback',
      payload_json       TEXT NOT NULL,
      sample_size        INTEGER NOT NULL DEFAULT 0,
      run_id             TEXT,
      prompt_tokens      INTEGER NOT NULL DEFAULT 0,
      completion_tokens  INTEGER NOT NULL DEFAULT 0,
      total_tokens       INTEGER NOT NULL DEFAULT 0,
      estimated_cost_usd REAL NOT NULL DEFAULT 0,
      created_at_ms      INTEGER NOT NULL,
      updated_at_ms      INTEGER NOT NULL,
      PRIMARY KEY (date_key, city_key)
    );
  `);

  // Migração idempotente de colunas em bases já existentes
  const ensureColumn = (table: string, col: string, ddl: string) => {
    const cols = db.prepare(`PRAGMA table_info(${table})`).all() as Array<{ name: string }>;
    if (!cols.some((c) => c.name === col)) {
      db.exec(`ALTER TABLE ${table} ADD COLUMN ${col} ${ddl}`);
    }
  };

  ensureColumn('devices', 'manufacturer', 'TEXT');
  ensureColumn('licenses', 'robot_enabled', 'INTEGER NOT NULL DEFAULT 1');
  ensureColumn('devices', 'model', 'TEXT');
  ensureColumn('devices', 'battery_pct', 'INTEGER');
  ensureColumn('devices', 'battery_charging', 'INTEGER DEFAULT 0');
  ensureColumn('devices', 'accessibility_ok', 'INTEGER DEFAULT 1');
  ensureColumn('devices', 'overlay_ok', 'INTEGER DEFAULT 1');
  ensureColumn('devices', 'is_rooted', 'INTEGER DEFAULT 0');
  ensureColumn('devices', 'lat', 'REAL');
  ensureColumn('devices', 'lng', 'REAL');
  ensureColumn('devices', 'location_updated_at', 'TEXT');
  ensureColumn('devices', 'activated_at', 'TEXT');
  ensureColumn('devices', 'license_key_prefix', 'TEXT');
  ensureColumn('rides', 'status', "TEXT DEFAULT 'aceita'");
  ensureColumn('rides', 'journey_local_id', 'INTEGER');
  ensureColumn('rides', 'estimated_cost', 'REAL');
  ensureColumn('rides', 'net_profit', 'REAL');
  ensureColumn('rides', 'notes', 'TEXT');
  ensureColumn('rides', 'capture_source', 'TEXT');
  ensureColumn('rides', 'ride_state', 'TEXT');
  // Sync aditivo AI Studio/DEV 464: jornada completa e vínculo do abastecimento.
  ensureColumn('journeys', 'total_paused_millis', 'INTEGER');
  ensureColumn('journeys', 'gps_distance_km', 'REAL');
  ensureColumn('journeys', 'distance_source', 'TEXT');
  ensureColumn('journeys', 'fixed_daily_cost_brl', 'REAL');
  ensureColumn('fuelings', 'journey_local_id', 'INTEGER');
  db.exec('CREATE INDEX IF NOT EXISTS idx_rides_driver_journey ON rides(driver_id, journey_local_id);');
  // Vinculo direto chave RA-... -> motorista (resgate da chave no app).
  ensureColumn('licenses', 'driver_id', 'TEXT REFERENCES drivers(id) ON DELETE SET NULL');
  // Logo enviada pelo painel (base64 curto) exibida no app.
  ensureColumn('platforms', 'logo_b64', 'TEXT');
  // Epoch ms do backup enviado pelo app (last-write-wins; reenvio antigo -> 409).
  ensureColumn('driver_snapshots', 'client_updated_at', 'INTEGER NOT NULL DEFAULT 0');
  // v4: plano/overrides no motorista e bloqueio/override no dispositivo.
  ensureColumn('drivers', 'robot_plan_id', 'TEXT');
  ensureColumn('drivers', 'robot_delay_override_ms', 'INTEGER');
  ensureColumn('drivers', 'robot_jitter_override_ms', 'INTEGER');
  ensureColumn('devices', 'robot_unlocked', 'INTEGER NOT NULL DEFAULT 0');
  ensureColumn('devices', 'robot_lock_reason', "TEXT NOT NULL DEFAULT 'Aguardando liberação do administrador'");
  ensureColumn('devices', 'robot_delay_override_ms', 'INTEGER');
  ensureColumn('devices', 'robot_jitter_override_ms', 'INTEGER');
  ensureColumn('devices', 'robot_unlocked_at', 'TEXT');
  ensureColumn('devices', 'robot_unlocked_by', 'TEXT');
  ensureColumn('devices', 'last_robot_policy_sync_at', 'TEXT');
  // v5: prints por motorista (default false; bloqueio 403 no backend).
  ensureColumn('drivers', 'prints_enabled', 'INTEGER NOT NULL DEFAULT 0');
  // v5.4: foto de perfil do motorista (base64 curto, selecionada em Ajustes).
  ensureColumn('drivers', 'photo_b64', 'TEXT');
  // v5: catálogo dinâmico com nomes de contrato versionado.
  ensureColumn('platforms_catalog', 'short_name', 'TEXT');
  ensureColumn('platforms_catalog', 'accent_color', 'TEXT');
  ensureColumn('platforms_catalog', 'parser_rules_json', 'TEXT');
  ensureColumn('platforms_catalog', 'active', 'INTEGER NOT NULL DEFAULT 1');
  ensureColumn('platforms_catalog', 'is_dynamic', 'INTEGER NOT NULL DEFAULT 0');
  ensureColumn('platforms_catalog', 'version', 'INTEGER NOT NULL DEFAULT 1');
  ensureColumn('platforms_catalog', 'updated_at', 'TEXT');
  // v5.3: prints de candidatas vinculados ao package e variantes regionais de card.
  ensureColumn('captures', 'package_name', 'TEXT');
  ensureColumn('platforms_catalog', 'card_variants_json', "TEXT NOT NULL DEFAULT '[]'");
  db.exec('CREATE INDEX IF NOT EXISTS idx_captures_package_name ON captures(package_name, created_at DESC)');
  // v5: metadados de anomalia em corridas e eventos de telemetria.
  ensureColumn('rides', 'fingerprint', 'TEXT');
  ensureColumn('rides', 'is_duplicate', 'INTEGER NOT NULL DEFAULT 0');
  ensureColumn('rides', 'anomaly_type', 'TEXT');
  ensureColumn('rides', 'anomaly_group_id', 'TEXT');
  ensureColumn('offer_telemetry_events', 'fingerprint', 'TEXT');
  ensureColumn('offer_telemetry_events', 'is_duplicate', 'INTEGER NOT NULL DEFAULT 0');
  ensureColumn('offer_telemetry_events', 'anomaly_type', 'TEXT');
  ensureColumn('offer_telemetry_events', 'anomaly_group_id', 'TEXT');
  db.exec(`
    CREATE INDEX IF NOT EXISTS idx_rides_anomaly_group ON rides(anomaly_group_id);
    CREATE INDEX IF NOT EXISTS idx_telemetry_anomaly_group ON offer_telemetry_events(anomaly_group_id);
    CREATE INDEX IF NOT EXISTS idx_telemetry_anomaly_clean ON offer_telemetry_events(is_duplicate, captured_at_ms DESC);
    CREATE INDEX IF NOT EXISTS idx_rides_anomaly_clean ON rides(is_duplicate, captured_at DESC);
  `);
  db.exec(
    `UPDATE devices
        SET robot_lock_reason = 'Aguardando liberação do administrador'
      WHERE robot_unlocked = 0
        AND (robot_lock_reason IS NULL OR TRIM(robot_lock_reason) = '')`
  );

  restoreDefaultPlatforms(db);
  deactivateDuplicatePlatforms(db);
  seedPlatformCatalog(db);
  migrateLegacyPlatformCandidates(db);
  backfillPlatformAliasColumns(db);
  seedSystemConfig(db);
  seedRobotPlans(db);
  backfillLegacyTelemetry(db);

  return db;
}

/**
 * As candidatas legadas guardavam uma linha por print (app_label/raw_text).
 * O contrato v5 é uma linha por package. Reconstrói a tabela de forma
 * idempotente, agrupando por package e preservando a amostra mais recente
 * sanitizada (sem imagem) como payload compacto.
 */
function migrateLegacyPlatformCandidates(db: RodaDb): void {
  const cols = db.prepare('PRAGMA table_info(platform_candidates)').all() as Array<{ name: string }>;
  if (cols.length === 0) return;
  const isLegacy = cols.some((c) => c.name === 'app_label') || !cols.some((c) => c.name === 'detected_app_name');
  if (isLegacy) {
    const legacy = db.prepare('SELECT * FROM platform_candidates ORDER BY created_at ASC').all() as Array<Record<string, unknown>>;
    const groups = new Map<string, {
      packageName: string;
      appName: string;
      occurrences: number;
      drivers: Set<string>;
      first: string;
      last: string;
      sample: Record<string, unknown>;
    }>();
    for (const row of legacy) {
      const pkg = String(row.package_name || '').trim().toLowerCase().slice(0, 200);
      if (!pkg) continue;
      const seen = String(row.captured_at || row.created_at || new Date().toISOString());
      const raw = String(row.raw_text || '')
        .replace(/\s+/g, ' ')
        .replace(/[\w.+-]+@[\w.-]+\.[A-Za-z]{2,}/g, '[email]')
        .replace(/\b\d{3}\.?\d{3}\.?\d{3}-?\d{2}\b/g, '[doc]')
        .replace(/\+?\d{2}\s?\(?\d{2}\)?\s?\d{4,5}[-\s]?\d{4}/g, '[fone]')
        .slice(0, 280);
      const driverId = row.driver_id ? String(row.driver_id) : null;
      const current = groups.get(pkg);
      if (!current) {
        groups.set(pkg, {
          packageName: pkg,
          appName: String(row.app_label || row.package_name || pkg).slice(0, 120),
          occurrences: 1,
          drivers: new Set(driverId ? [driverId] : []),
          first: seen,
          last: seen,
          sample: {
            appLabel: String(row.app_label || '').slice(0, 80),
            packageName: pkg,
            fareBrl: Number(row.fare_brl || 0) || 0,
            totalKm: Number(row.total_km || 0) || 0,
            durationMin: Math.trunc(Number(row.duration_min || 0)) || 0,
            screenSample: raw,
          },
        });
      } else {
        current.occurrences += 1;
        if (driverId) current.drivers.add(driverId);
        if (seen < current.first) current.first = seen;
        if (seen >= current.last) {
          current.last = seen;
          current.appName = String(row.app_label || current.appName).slice(0, 120);
          current.sample = {
            appLabel: String(row.app_label || '').slice(0, 80),
            packageName: pkg,
            fareBrl: Number(row.fare_brl || 0) || 0,
            totalKm: Number(row.total_km || 0) || 0,
            durationMin: Math.trunc(Number(row.duration_min || 0)) || 0,
            screenSample: raw,
          };
        }
      }
    }
    db.exec('ALTER TABLE platform_candidates RENAME TO platform_candidates_legacy_v5');
    db.exec(`
      CREATE TABLE platform_candidates (
        id TEXT PRIMARY KEY,
        package_name TEXT NOT NULL UNIQUE,
        detected_app_name TEXT,
        occurrences INTEGER NOT NULL DEFAULT 0,
        drivers_count INTEGER NOT NULL DEFAULT 0,
        sample_payload_sanitized TEXT NOT NULL DEFAULT '{}',
        status TEXT NOT NULL DEFAULT 'pending',
        ai_analysis_json TEXT,
        ai_confidence REAL,
        suggested_config_json TEXT,
        first_seen_at TEXT NOT NULL,
        last_seen_at TEXT NOT NULL,
        driver_ids_json TEXT NOT NULL DEFAULT '[]',
        created_at TEXT NOT NULL,
        updated_at TEXT NOT NULL
      );
    `);
    const insert = db.prepare(
      `INSERT INTO platform_candidates
        (id, package_name, detected_app_name, occurrences, drivers_count, sample_payload_sanitized,
         status, first_seen_at, last_seen_at, driver_ids_json, created_at, updated_at)
       VALUES (?, ?, ?, ?, ?, ?, 'pending', ?, ?, ?, ?, ?)`
    );
    const nowIso = new Date().toISOString();
    for (const g of groups.values()) {
      insert.run(
        crypto.randomUUID(),
        g.packageName,
        g.appName,
        g.occurrences,
        g.drivers.size,
        JSON.stringify(g.sample),
        g.first,
        g.last,
        JSON.stringify(Array.from(g.drivers)),
        nowIso,
        nowIso
      );
    }
    db.exec('DROP TABLE platform_candidates_legacy_v5');
  }
  db.exec(
    'CREATE UNIQUE INDEX IF NOT EXISTS idx_platform_candidates_package_unique ON platform_candidates(package_name);'
  );
}

/** Mantém as colunas de contrato v5 espelhadas das canônicas já existentes. */
function backfillPlatformAliasColumns(db: RodaDb): void {
  db.prepare(
    `UPDATE platforms_catalog
        SET short_name = COALESCE(NULLIF(short_name, ''), short_code),
            accent_color = COALESCE(NULLIF(accent_color, ''), brand_color_hex),
            parser_rules_json = COALESCE(NULLIF(parser_rules_json, ''), notification_parser_profile),
            active = is_active,
            updated_at = COALESCE(NULLIF(updated_at, ''), strftime('%Y-%m-%dT%H:%M:%fZ', updated_at_ms / 1000.0, 'unixepoch')),
            is_dynamic = COALESCE(is_dynamic, 0),
            version = CASE WHEN version IS NULL OR version < 1 THEN 1 ELSE version END`
  ).run();
}

/**
 * Mantém só uma plataforma ativa por package. As capturas antigas criaram
 * ids alternativos para o mesmo app (ex.: lamove/lamover, urbano-norte/
 * urbanonorte); sem isso o motorista veria a mesma plataforma duas vezes.
 * Não apaga nada: apenas desativa o duplicado e registra o motivo.
 */
function deactivateDuplicatePlatforms(db: RodaDb): void {
  const canonical = db
    .prepare(
      `SELECT id, package_name FROM platforms
        WHERE active = 1
          AND id IN ('uber', '99', 'indrive', 'lamove', 'rapidocar', 'urban66', 'urbano-norte')
          AND TRIM(package_name) != ''`
    )
    .all() as Array<{ id: string; package_name: string }>;
  const now = new Date().toISOString();
  const deactivate = db.prepare(
    `UPDATE platforms
        SET active = 0,
            notes = COALESCE(notes || ' | ', '') || ?,
            updated_at = ?
      WHERE active = 1 AND id != ? AND lower(TRIM(package_name)) = lower(TRIM(?))`
  );
  for (const platform of canonical) {
    deactivate.run(
      `Duplicado de ${platform.id}; package ${platform.package_name} já monitorado`,
      now,
      platform.id,
      platform.package_name
    );
  }
}

/**
 * Restaura uma única vez o catálogo que já funcionava no app (Uber, 99,
 * inDrive, La Move, RápidoCar, Urban66 e Urbano Norte). Depois disso o
 * catálogo é 100% administrado pelo painel: plataformas novas chegam
 * desligadas para os motoristas e só são liberadas em Motoristas ->
 * Plataformas. O marcador evita que uma plataforma apagada pelo ADM volte
 * no próximo restart do painel.
 */
function restoreDefaultPlatforms(db: RodaDb): void {
  const marker = db
    .prepare("SELECT 1 FROM app_migrations WHERE key = 'platforms_restored_2026_12'")
    .get();
  if (marker) return;

  const defaults: Array<{
    id: string;
    name: string;
    packageName: string;
    keywords: string;
    mode: 'auto' | 'manual';
  }> = [
    {
      id: 'uber',
      name: 'Uber',
      packageName: 'com.ubercab.driver',
      keywords: 'uber|ubercab',
      mode: 'manual',
    },
    {
      id: '99',
      name: '99 Motorista',
      packageName: 'com.taxis99',
      keywords: 'taxis99|didi|didiglobal|99pop|99app',
      mode: 'manual',
    },
    {
      id: 'indrive',
      name: 'inDrive',
      packageName: 'sinet.startup.inDriver',
      keywords: 'indrive|indriver',
      mode: 'manual',
    },
    {
      id: 'lamove',
      name: 'La Move',
      packageName: 'br.com.lamover.taxi.drivermachine',
      keywords: 'la move|lamove|lamover',
      mode: 'manual',
    },
    {
      id: 'rapidocar',
      name: 'RápidoCar',
      packageName: 'br.com.devbase.rapidocar.prestador',
      keywords: 'rapidocar|rapido car|rapidoc',
      mode: 'auto',
    },
    {
      id: 'urban66',
      name: 'Urban66',
      packageName: 'br.com.urban66.taxi.drivermachine',
      keywords: 'urban66|urban 66',
      mode: 'manual',
    },
    {
      id: 'urbano-norte',
      name: 'Urbano Norte',
      packageName: 'br.com.urbanonorte.taxi.drivermachine',
      keywords: 'urbano norte|urbanonorte|urbano.norte|urbano_norte|urbanonortedriver',
      mode: 'manual',
    },
  ];

  const now = new Date().toISOString();
  const insertPlatform = db.prepare(
    `INSERT INTO platforms
       (id, name, package_name, keywords, logo, mode, min_fare_brl, max_fare_brl,
        active, notes, updated_at, updated_by)
     VALUES (?, ?, ?, ?, ?, ?, NULL, NULL, 1, ?, ?, NULL)
     ON CONFLICT(id) DO NOTHING`
  );
  const enableForAllDrivers = db.prepare(
    `INSERT INTO driver_platforms (driver_id, platform_id, enabled, updated_at)
     SELECT id, ?, 1, ? FROM drivers WHERE 1 = 1
     ON CONFLICT(driver_id, platform_id) DO NOTHING`
  );

  db.exec('BEGIN');
  try {
    for (const p of defaults) {
      insertPlatform.run(
        p.id,
        p.name,
        p.packageName,
        p.keywords,
        `ic_logo_${p.id}`,
        p.mode,
        'Catálogo restaurado do app original',
        now
      );
      enableForAllDrivers.run(p.id, now);
    }
    db.prepare(
      `INSERT INTO app_migrations (key, applied_at)
       VALUES ('platforms_restored_2026_12', ?)
       ON CONFLICT(key) DO UPDATE SET applied_at = excluded.applied_at`
    ).run(now);
    // Remove o marcador antigo que ficava em app_config e invalidava o seed
    // de uma base realmente nova.
    db.prepare("DELETE FROM app_config WHERE key = 'platforms_restored_2026_12'").run();
    db.exec('COMMIT');
  } catch (err) {
    db.exec('ROLLBACK');
    throw err;
  }
}

/**
 * Mantem estaveis os segredos de assinatura entre reinicios. A tabela vai
 * dentro do SQLite, que e salvo/restaurado no Supabase junto com o resto.
 */
export function ensureServerSecrets(db: RodaDb): void {
  const read = (name: string): string | undefined =>
    (db.prepare('SELECT value FROM server_secrets WHERE name = ?').get(name) as
      | { value: string }
      | undefined)?.value;

  const write = (name: string, value: string): void => {
    db.prepare(
      'INSERT OR IGNORE INTO server_secrets (name, value, created_at) VALUES (?, ?, ?)'
    ).run(name, value, new Date().toISOString());
  };

  if (!process.env.SESSION_SECRET?.trim()) {
    let secret = read('session_secret');
    if (!secret) {
      secret = crypto.randomBytes(32).toString('hex');
      write('session_secret', secret);
    }
    process.env.SESSION_SECRET = secret;
  }

  if (!process.env.ED25519_PRIVATE_KEY_PEM?.trim()) {
    let pem = read('ed25519_private_key_pem');
    if (!pem) {
      const pair = crypto.generateKeyPairSync('ed25519', {
        publicKeyEncoding: { type: 'spki', format: 'pem' },
        privateKeyEncoding: { type: 'pkcs8', format: 'pem' },
      });
      pem = String(pair.privateKey);
      write('ed25519_private_key_pem', pem);
    }
    process.env.ED25519_PRIVATE_KEY_PEM = pem;
  }
}

export function getAppConfigMap(db: RodaDb): Record<string, unknown> {
  const rows = db.prepare('SELECT key, value FROM app_config').all() as Array<{
    key: string;
    value: string;
  }>;
  const out: Record<string, unknown> = {};
  for (const row of rows) {
    try {
      out[row.key] = JSON.parse(row.value);
    } catch {
      out[row.key] = row.value;
    }
  }
  return out;
}

export function logAuditEvent(
  db: RodaDb,
  params: {
    actorId?: string | null;
    actorName?: string | null;
    actorRole?: string | null;
    action: string;
    flag?: string | null;
    meta?: Record<string, unknown> | null;
  }
) {
  const now = Date.now();
  const iso = new Date(now).toISOString();
  db.prepare(
    `INSERT INTO panel_logs (id, actor_id, actor_name, actor_role, action, flag, meta, ts, created_at)
     VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)`
  ).run(
    crypto.randomUUID(),
    params.actorId ?? null,
    params.actorName ?? 'Sistema',
    params.actorRole ?? 'system',
    params.action,
    params.flag ?? null,
    params.meta ? JSON.stringify(params.meta) : null,
    now,
    iso
  );
}

export function enforceOfferRetention(db: RodaDb, hwidHash?: string) {
  const cfg = getAppConfigMap(db);
  const retentionDays = Math.max(1, Number(cfg.retention_days ?? 7));
  const maxPerDevice = Math.max(1, Number(cfg.max_per_device ?? 100));

  const cutoffIso = new Date(Date.now() - retentionDays * 86400 * 1000).toISOString();
  const expiredRows = db
    .prepare('SELECT id, image_path FROM offers WHERE captured_at < ?')
    .all(cutoffIso) as Array<{ id: string; image_path: string | null }>;

  for (const row of expiredRows) {
    deleteOfferImageFile(row.image_path);
    db.prepare('DELETE FROM offers WHERE id = ?').run(row.id);
  }

  if (hwidHash) {
    const excessRows = db
      .prepare(
        `SELECT id, image_path FROM offers
         WHERE hwid_hash = ?
         ORDER BY captured_at DESC
         LIMIT -1 OFFSET ?`
      )
      .all(hwidHash, maxPerDevice) as Array<{ id: string; image_path: string | null }>;

    for (const row of excessRows) {
      deleteOfferImageFile(row.image_path);
      db.prepare('DELETE FROM offers WHERE id = ?').run(row.id);
    }
  }
}

export function deleteOfferImageFile(imagePath: string | null) {
  if (!imagePath) return;
  const resolved = path.resolve(UPLOADS_OFFERS_DIR, imagePath);
  if (!resolved.startsWith(UPLOADS_OFFERS_DIR + path.sep)) return;
  try {
    if (fs.existsSync(resolved)) {
      fs.unlinkSync(resolved);
    }
  } catch {
    // ignore cleanup error
  }
}

export function saveOfferImageFile(
  hwidHash: string,
  offerId: string,
  ext: 'jpg' | 'svg' | 'png',
  content: Buffer | string
): { imagePath: string; bytes: number } {
  const safeHwid = hwidHash.replace(/[^a-zA-Z0-9_-]/g, '').slice(0, 64) || 'unknown';
  const dir = path.resolve(UPLOADS_OFFERS_DIR, safeHwid);
  if (!dir.startsWith(UPLOADS_OFFERS_DIR + path.sep)) {
    throw new Error('Caminho de upload inválido.');
  }
  fs.mkdirSync(dir, { recursive: true });
  const fileName = `${offerId}.${ext}`;
  const fullPath = path.resolve(dir, fileName);
  const buf = typeof content === 'string' ? Buffer.from(content, 'utf8') : content;
  fs.writeFileSync(fullPath, buf);
  return {
    imagePath: `${safeHwid}/${fileName}`,
    bytes: buf.length,
  };
}
