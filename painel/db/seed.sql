-- RodaPro 2.0 (RodaNorte) — Seed SQL Inicial (PostgreSQL)
-- Catálogo inicial de plataformas (§13) + configuração padrão do app.

INSERT INTO platforms (id, name, package_name, keywords, logo, mode, active, notes) VALUES
  ('uber', 'Uber', 'com.ubercab.driver', 'uber|ubercab', 'ic_logo_uber', 'manual', TRUE, 'App Uber Motorista padrão'),
  ('99', '99 Motorista', 'com.taxis99', '99|taxis99|didi|99pop|99app', 'ic_logo_99', 'manual', TRUE, '99Pop / 99 Táxi'),
  ('indrive', 'inDrive', 'sinet.startup.inDriver', 'indrive|indriver', 'ic_logo_indrive', 'manual', TRUE, 'Negociação direta inDrive'),
  ('lamove', 'La Move', 'br.com.lamover.taxi.drivermachine', 'la move|lamove|lamover', 'ic_logo_lamove', 'manual', TRUE, 'Operação regional La Move'),
  ('rapidocar', 'RápidoCar', 'br.com.devbase.rapidocar.prestador', 'rapidocar|rapido car|rapidoc', 'ic_logo_rapidocar', 'auto', TRUE, 'Única plataforma com aceite automático padrão'),
  ('urban66', 'Urban66', 'br.com.urban66.taxi.drivermachine', 'urban66|urban 66', 'ic_logo_urban66', 'manual', TRUE, 'Operação regional Urban66'),
  ('urbano-norte', 'Urbano Norte', 'br.com.urbanonorte.taxi.drivermachine', 'urbano norte|urbanonorte', 'ic_logo_urbanonorte', 'manual', TRUE, 'Operação regional Ji-Paraná / RO')
ON CONFLICT (id) DO NOTHING;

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
