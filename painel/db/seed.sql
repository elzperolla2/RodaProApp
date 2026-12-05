-- RodaPro 2.0 (RodaNorte) — Seed SQL Inicial (PostgreSQL)
-- Catálogo de plataformas começa vazio: cada app é cadastrado pelo painel
-- (inclusive por detecção de card). Aqui ficam apenas as configurações padrão.

INSERT INTO app_config (key, value) VALUES
  ('maintenance_mode', 'false'::jsonb),
  ('maintenance_message', '"Sistema em manutenção programada. Voltamos em instantes."'::jsonb),
  ('force_update_version', '200'::jsonb),
  ('update_download_url', '"/api/v1/app/latest.apk"'::jsonb),
  ('update_page_url', '""'::jsonb),
  ('min_allowed_fare', '10'::jsonb),
  ('max_allowed_fare', '5000'::jsonb),
  ('version_blocked', '[]'::jsonb),
  ('dialog_message', '""'::jsonb),
  ('dialog_button_text', '"Entendi"'::jsonb),
  ('default_custo_por_km', '1.20'::jsonb),
  ('default_rkm_min', '1.80'::jsonb),
  ('default_rh_min', '25.00'::jsonb),
  ('retention_days', '7'::jsonb),
  ('max_per_device', '100'::jsonb)
ON CONFLICT (key) DO NOTHING;
