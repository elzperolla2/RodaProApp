-- RodaPro 2.0 (RodaNorte) — Migração Inicial PostgreSQL
-- Modelo single-database multi-tenant com driver_id em todas as tabelas de motorista.

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- Equipe administrativa
CREATE TABLE IF NOT EXISTS admins (
  id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  username      TEXT UNIQUE NOT NULL,
  email         TEXT,
  password_hash TEXT NOT NULL,
  role          TEXT NOT NULL DEFAULT 'admin',   -- super | admin | operator | finance | support | whitelabel
  active        BOOLEAN DEFAULT TRUE,
  created_by    UUID REFERENCES admins(id),
  created_at    TIMESTAMPTZ DEFAULT now()
);

-- Afiliados / Revendedores
CREATE TABLE IF NOT EXISTS affiliates (
  id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  name            TEXT NOT NULL,
  code            TEXT UNIQUE NOT NULL,
  email           TEXT,
  phone           TEXT,
  commission_pct  NUMERIC(5,2) DEFAULT 20.00,
  active          BOOLEAN DEFAULT TRUE,
  created_at      TIMESTAMPTZ DEFAULT now()
);

-- Motoristas (contas de app)
CREATE TABLE IF NOT EXISTS drivers (
  id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  full_name           TEXT NOT NULL,
  username            TEXT UNIQUE NOT NULL,
  email               TEXT UNIQUE NOT NULL,
  phone               TEXT,
  city                TEXT DEFAULT 'Ji-Paraná - RO',
  password_hash       TEXT NOT NULL,
  role                TEXT NOT NULL DEFAULT 'DRIVER',   -- DRIVER | ADMIN | SUPER
  subscription_plan   TEXT DEFAULT 'Pro',
  subscription_status TEXT DEFAULT 'Ativo',             -- Ativo | Suspenso | Expirado
  plan_expires_at     TIMESTAMPTZ,
  active              BOOLEAN DEFAULT TRUE,
  last_seen_at        TIMESTAMPTZ,
  created_at          TIMESTAMPTZ DEFAULT now(),
  created_by          UUID REFERENCES admins(id)
);
CREATE INDEX IF NOT EXISTS idx_drivers_status_city ON drivers(subscription_status, city);

-- Dispositivos vinculados (1 motorista pode ter N aparelhos)
CREATE TABLE IF NOT EXISTS devices (
  id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  driver_id     UUID REFERENCES drivers(id) ON DELETE CASCADE,
  hwid_hash     TEXT UNIQUE NOT NULL,
  device_code   TEXT,
  label         TEXT,
  platform      TEXT DEFAULT 'android',
  app_version   TEXT,
  last_seen_at  TIMESTAMPTZ,
  online        BOOLEAN DEFAULT FALSE,
  created_at    TIMESTAMPTZ DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_devices_driver ON devices(driver_id);

-- Chaves de licença (o coração do acesso)
CREATE TABLE IF NOT EXISTS licenses (
  id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  key_hash             TEXT UNIQUE NOT NULL,
  key_sealed           TEXT,
  key_prefix           TEXT NOT NULL,
  plan                 TEXT NOT NULL,             -- trial1day|trial|weekly|monthly|3months|6months|yearly|lifetime|custom
  duration_days        INTEGER,
  seats                INTEGER DEFAULT 1,
  status               TEXT NOT NULL DEFAULT 'unused', -- unused|active|expired|revoked
  bound_devices        JSONB DEFAULT '[]',
  bound_at             TIMESTAMPTZ,
  expiry_ts            BIGINT,
  revoked              BOOLEAN DEFAULT FALSE,
  revoked_reason       TEXT,
  client_name          TEXT,
  client_phone         TEXT,
  client_email         TEXT,
  price_brl            NUMERIC(10,2),
  discounted_price_brl NUMERIC(10,2),
  notes                TEXT,
  affiliate_id         UUID REFERENCES affiliates(id),
  created_by           UUID REFERENCES admins(id),
  created_at           TIMESTAMPTZ DEFAULT now(),
  updated_at           TIMESTAMPTZ DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_licenses_status_plan ON licenses(status, plan);
CREATE INDEX IF NOT EXISTS idx_licenses_expiry ON licenses(expiry_ts);

-- Catálogo de plataformas (editável pelo painel)
CREATE TABLE IF NOT EXISTS platforms (
  id            TEXT PRIMARY KEY,
  name          TEXT NOT NULL,
  package_name  TEXT NOT NULL,
  keywords      TEXT,
  logo          TEXT,
  mode          TEXT NOT NULL DEFAULT 'manual', -- auto | manual
  min_fare_brl  NUMERIC(7,2),
  max_fare_brl  NUMERIC(7,2),
  active        BOOLEAN DEFAULT TRUE,
  notes         TEXT,
  updated_at    TIMESTAMPTZ DEFAULT now(),
  updated_by    UUID REFERENCES admins(id)
);

-- Ofertas capturadas (prints)
CREATE TABLE IF NOT EXISTS offers (
  id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  driver_id         UUID NOT NULL REFERENCES drivers(id) ON DELETE CASCADE,
  hwid_hash         TEXT,
  device_code       TEXT,
  driver_key_prefix TEXT,
  platform_id       TEXT,
  platform_name     TEXT,
  package_name      TEXT,
  fare_cents        INTEGER,
  pickup_km         NUMERIC(6,2),
  drop_km           NUMERIC(6,2),
  eta_min           INTEGER,
  pickup_address    TEXT,
  drop_address      TEXT,
  raw_text          TEXT,
  card_bounds       TEXT,
  image_path        TEXT,
  image_bytes       INTEGER,
  lat               NUMERIC(9,6),
  lng               NUMERIC(9,6),
  calc              JSONB,
  captured_at       TIMESTAMPTZ,
  created_at        TIMESTAMPTZ DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_offers_driver ON offers(driver_id, captured_at DESC);
CREATE INDEX IF NOT EXISTS idx_offers_device ON offers(hwid_hash, captured_at DESC);

-- Corridas sincronizadas
CREATE TABLE IF NOT EXISTS rides (
  id                        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  driver_id                 UUID NOT NULL REFERENCES drivers(id) ON DELETE CASCADE,
  local_id                  BIGINT,
  platform                  TEXT,
  gross_amount              NUMERIC(10,2),
  platform_fee              NUMERIC(10,2),
  net_amount                NUMERIC(10,2),
  distance_km               NUMERIC(8,2),
  duration_min              INTEGER,
  pickup_dist_km            NUMERIC(7,2),
  origin_text               TEXT,
  destination_text          TEXT,
  origin_neighborhood       TEXT,
  destination_neighborhood  TEXT,
  destination_risk          TEXT,
  quality_rating            TEXT,
  auto_accepted             BOOLEAN DEFAULT FALSE,
  captured_at               TIMESTAMPTZ,
  created_at                TIMESTAMPTZ DEFAULT now(),
  UNIQUE(driver_id, local_id)
);
CREATE INDEX IF NOT EXISTS idx_rides_driver_captured ON rides(driver_id, captured_at DESC);

-- Jornadas (turnos)
CREATE TABLE IF NOT EXISTS journeys (
  id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  driver_id      UUID NOT NULL REFERENCES drivers(id) ON DELETE CASCADE,
  local_id       BIGINT,
  status         TEXT, -- IDLE|ACTIVE|PAUSED|FINISHED
  start_odometer DOUBLE PRECISION,
  end_odometer   DOUBLE PRECISION,
  distance_km    DOUBLE PRECISION,
  started_at     TIMESTAMPTZ,
  ended_at       TIMESTAMPTZ,
  UNIQUE(driver_id, local_id)
);

-- Abastecimentos / recargas
CREATE TABLE IF NOT EXISTS fuelings (
  id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  driver_id          UUID NOT NULL REFERENCES drivers(id) ON DELETE CASCADE,
  local_id           BIGINT,
  liters             NUMERIC(8,3),
  total_paid         NUMERIC(9,2),
  price_per_liter    NUMERIC(7,3),
  odometer_km        NUMERIC(10,1),
  fuel_type          TEXT,
  station_name       TEXT,
  is_electric_charge BOOLEAN DEFAULT FALSE,
  timestamp_millis   BIGINT,
  UNIQUE(driver_id, local_id)
);

-- Flags por dispositivo
CREATE TABLE IF NOT EXISTS device_flags (
  hwid_hash         TEXT PRIMARY KEY,
  diagnostic_on     BOOLEAN DEFAULT FALSE,
  robot_auto_accept BOOLEAN DEFAULT TRUE,
  robot_hard_locked BOOLEAN DEFAULT FALSE,
  updated_at        TIMESTAMPTZ DEFAULT now(),
  updated_by        UUID REFERENCES admins(id)
);

-- Configuração global do app
CREATE TABLE IF NOT EXISTS app_config (
  key        TEXT PRIMARY KEY,
  value      JSONB NOT NULL,
  updated_at TIMESTAMPTZ DEFAULT now(),
  updated_by UUID REFERENCES admins(id)
);

-- Mural e notificações
CREATE TABLE IF NOT EXISTS mural_posts (
  id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  author_name  TEXT,
  author_role  TEXT,
  title        TEXT NOT NULL,
  content      TEXT NOT NULL,
  priority     TEXT DEFAULT 'NORMAL', -- NORMAL | ALTA | URGENTE
  published_at TIMESTAMPTZ DEFAULT now()
);

CREATE TABLE IF NOT EXISTS notifications (
  id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  driver_id  UUID REFERENCES drivers(id) ON DELETE CASCADE,
  title      TEXT,
  body       TEXT,
  category   TEXT DEFAULT 'SISTEMA',
  is_read    BOOLEAN DEFAULT FALSE,
  created_at TIMESTAMPTZ DEFAULT now()
);

-- Auditoria
CREATE TABLE IF NOT EXISTS panel_logs (
  id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  actor_id   UUID,
  actor_name TEXT,
  actor_role TEXT,
  action     TEXT NOT NULL,
  flag       TEXT,
  meta       JSONB,
  ts         BIGINT NOT NULL,
  created_at TIMESTAMPTZ DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_panel_logs_ts ON panel_logs(ts DESC);

-- Releases OTA
CREATE TABLE IF NOT EXISTS app_releases (
  version      INTEGER PRIMARY KEY,
  file_name    TEXT NOT NULL,
  size_bytes   BIGINT,
  sha256       TEXT,
  changelog    TEXT,
  mandatory    BOOLEAN DEFAULT FALSE,
  published_at TIMESTAMPTZ DEFAULT now()
);

-- Tokens de refresh do App Android
CREATE TABLE IF NOT EXISTS refresh_tokens (
  id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  driver_id  UUID NOT NULL REFERENCES drivers(id) ON DELETE CASCADE,
  token_hash TEXT UNIQUE NOT NULL,
  hwid_hash  TEXT,
  expires_at TIMESTAMPTZ NOT NULL,
  revoked    BOOLEAN DEFAULT FALSE,
  created_at TIMESTAMPTZ DEFAULT now()
);
