import React, { useEffect, useState } from 'react';
import { Download, Trash2, UploadCloud } from 'lucide-react';
import { apiFetch } from '../lib/api';
import { apkDownloadHref, formatAppVersion, useLatestRelease } from '../lib/useLatestRelease';
import {
  calculateProfitability,
  evaluateOfferGates,
  formatBRL,
  formatDateTimeRO,
  formatNumberBR,
} from '../../shared/rodapro';
import { StatusLabel } from '../components/ui';

interface ReleaseRow {
  version: number;
  version_name?: string;
  file_name: string;
  size_bytes: number;
  sha256: string;
  changelog: string;
  mandatory: number;
  published_at: string;
}

export function AppConfigPage({
  onToast,
}: {
  onToast: (type: 'success' | 'error' | 'info', text: string) => void;
}) {
  const latestRelease = useLatestRelease();
  const [configState, setConfigState] = useState<'loading' | 'ready' | 'error'>('loading');
  const [configError, setConfigError] = useState('');
  const [cfg, setCfg] = useState({
    maintenance_mode: false,
    maintenance_message: '',
    force_update_version: 200,
    update_download_url: '/api/v1/app/latest.apk',
    update_page_url: '',
    min_allowed_fare: 10,
    max_allowed_fare: 5000,
    dialog_message: '',
    dialog_button_text: 'Entendi',
    default_custo_por_km: 1.2,
    default_rkm_min: 1.8,
    default_rh_min: 25.0,
  });

  const [releases, setReleases] = useState<ReleaseRow[]>([]);
  const [devReleases, setDevReleases] = useState<ReleaseRow[]>([]);
  const [releaseForm, setReleaseForm] = useState({
    version: '205',
    fileName: 'RodaNorte-205.apk',
    changelog: '',
    mandatory: false,
    sha256: '',
  });
  const [apkBase64, setApkBase64] = useState<string>('');
  const [resetConfirm, setResetConfirm] = useState('');
  const [resetting, setResetting] = useState(false);

  // Simulador da Regra de Rentabilidade & 3 Portões (§7)
  const [simFare, setSimFare] = useState('22.50');
  const [simPickupKm, setSimPickupKm] = useState('1.1');
  const [simDropKm, setSimDropKm] = useState('7.4');
  const [simEtaMin, setSimEtaMin] = useState('');
  const [simRawText, setSimRawText] = useState(
    'UberX | R$ 22,50 | 1,1 km + 7,4 km | Aceitar | Recusar'
  );
  const [simHardLock, setSimHardLock] = useState(false);

  async function loadConfig() {
    setConfigState('loading');
    setConfigError('');
    try {
      const res = await apiFetch<{
        config: Record<string, unknown>;
        releases: ReleaseRow[];
        devReleases?: ReleaseRow[];
      }>('/api/admin/config');
      const c = res.config;
      setCfg({
        maintenance_mode: Boolean(c.maintenance_mode),
        maintenance_message: String(c.maintenance_message || ''),
        force_update_version: Number(c.force_update_version ?? 200),
        update_download_url: String(c.update_download_url || '/api/v1/app/latest.apk'),
        update_page_url: String(c.update_page_url || ''),
        min_allowed_fare: Number(c.min_allowed_fare ?? 10),
        max_allowed_fare: Number(c.max_allowed_fare ?? 5000),
        dialog_message: String(c.dialog_message || ''),
        dialog_button_text: String(c.dialog_button_text || 'Entendi'),
        default_custo_por_km: Number(c.default_custo_por_km ?? 1.2),
        default_rkm_min: Number(c.default_rkm_min ?? 1.8),
        default_rh_min: Number(c.default_rh_min ?? 25.0),
      });
      setReleases(res.releases);
      setDevReleases(res.devReleases ?? []);
      // Preenche o formulario com a proxima versao para nao republicar a mesma.
      const latest = res.releases.reduce<ReleaseRow | null>(
        (acc, rel) => (!acc || rel.version > acc.version ? rel : acc),
        null
      );
      if (latest) {
        const next = latest.version + 1;
        setReleaseForm((f) => ({ ...f, version: String(next), fileName: `RodaNorte-${next}.apk` }));
      }
      setConfigState('ready');
    } catch (err) {
      const message = err instanceof Error ? err.message : 'Erro ao carregar configuração.';
      setConfigError(message);
      setConfigState('error');
      onToast('error', message);
    }
  }

  useEffect(() => {
    loadConfig();
  }, []);

  async function handleSaveConfig(e: React.FormEvent) {
    e.preventDefault();
    if (configState !== 'ready') {
      onToast('error', 'A configuração ainda não foi carregada. Recarregue antes de salvar.');
      return;
    }
    try {
      await apiFetch('/api/admin/config', {
        method: 'POST',
        body: JSON.stringify(cfg),
      });
      onToast('success', 'Configuração remota salva e propagada para o próximo heartbeat.');
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao salvar configuração.');
    }
  }

  async function handleResetData() {
    if (resetConfirm.trim().toUpperCase() !== 'ZERAR') {
      onToast('error', 'Digite ZERAR para confirmar a limpeza dos dados.');
      return;
    }
    if (
      !window.confirm(
        'Isso apaga motoristas, licenças, dispositivos, corridas, ofertas e logs. Plataformas, configuração e releases serão mantidas. Continuar?'
      )
    ) {
      return;
    }
    setResetting(true);
    try {
      const res = await apiFetch<{ ok: boolean; cleared: Record<string, number> }>(
        '/api/admin/maintenance/reset-data',
        { method: 'POST', body: JSON.stringify({ confirm: 'ZERAR' }) }
      );
      onToast(
        'success',
        `Dados zerados (${Object.values(res.cleared).reduce((a, b) => a + b, 0)} registros removidos).`
      );
      setResetConfirm('');
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Falha ao zerar os dados.');
    } finally {
      setResetting(false);
    }
  }

  async function handlePublishRelease(e: React.FormEvent) {
    e.preventDefault();
    if (!apkBase64) {
      onToast('error', 'Selecione o arquivo APK antes de publicar.');
      return;
    }
    try {
      await apiFetch('/api/admin/releases', {
        method: 'POST',
        body: JSON.stringify({
          version: Number(releaseForm.version),
          fileName: releaseForm.fileName,
          changelog: releaseForm.changelog,
          mandatory: releaseForm.mandatory,
          sha256: releaseForm.sha256 || undefined,
          apkBase64: apkBase64 || undefined,
        }),
      });
      onToast('success', `Release v${releaseForm.version} publicada para OTA.`);
      setApkBase64('');
      loadConfig();
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Falha ao publicar release.');
    }
  }

  async function handleDeleteRelease(version: number) {
    if (!window.confirm(`Excluir a release v${version}? A versão anterior volta a ser a atual.`)) {
      return;
    }
    try {
      await apiFetch(`/api/admin/releases/${version}`, { method: 'DELETE' });
      onToast('info', `Release v${version} excluída.`);
      loadConfig();
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao excluir release.');
    }
  }

  const simCalc = calculateProfitability({
    fareCents: Math.round((parseFloat(simFare) || 0) * 100),
    pickupKm: parseFloat(simPickupKm) || 0,
    dropKm: parseFloat(simDropKm) || 0,
    etaMin: simEtaMin ? parseInt(simEtaMin, 10) : null,
    config: {
      custo_por_km: cfg.default_custo_por_km,
      rkm_min: cfg.default_rkm_min,
      rh_min: cfg.default_rh_min,
    },
  });
  const gateResult = evaluateOfferGates(simRawText, {
    hardLocked: simHardLock,
    minFareBrl: cfg.min_allowed_fare / 100,
  });

  return (
    <div className="space-y-6">
      <div>
        <h2 className="text-lg font-bold text-[#e6ebff] font-display">
          Configuração Remota do App e Releases OTA
        </h2>
        <p className="text-xs text-[#8b93b0] mt-0.5">
          Controle de manutenção, thresholds do semáforo, faixas de tarifa e distribuição de APK sem recompilar o cliente
        </p>
      </div>

      <div className="grid grid-cols-1 xl:grid-cols-2 gap-6">
        {/* Global App Config Form */}
        <form
          onSubmit={handleSaveConfig}
          className="bg-[#141a2a] border border-[#232b42] rounded-xl p-5 space-y-4"
        >
          <h3 className="text-sm font-semibold text-[#e6ebff] border-b border-[#232b42] pb-3">
            Parâmetros Globais (<span className="font-mono">app_config</span>)
          </h3>

          {configState === 'error' && (
            <div
              role="alert"
              className="rounded-lg border border-[#ff4757]/50 bg-[#ff4757]/10 p-3 text-xs text-[#ffb3ba]"
            >
              <p className="font-semibold text-[#ff4757]">
                Não foi possível carregar a configuração real.
              </p>
              <p className="mt-1 text-[#e6ebff]">
                Os campos estão bloqueados para evitar sobrescrever a configuração do servidor com
                valores padrão. {configError}
              </p>
              <button
                type="button"
                onClick={loadConfig}
                className="mt-2 px-3 py-1.5 rounded-lg border border-[#ff4757]/60 text-[#ff4757] font-semibold cursor-pointer"
              >
                Tentar novamente
              </button>
            </div>
          )}

          {configState === 'loading' && (
            <p className="text-xs text-[#8b93b0]">Carregando configuração real…</p>
          )}

          <fieldset disabled={configState !== 'ready'} className="space-y-4 min-w-0">
          <div className="flex items-center justify-between p-3 bg-[#0a0d14] border border-[#232b42] rounded-lg">
            <div>
              <p className="text-xs font-semibold text-[#e6ebff]">Modo Manutenção</p>
              <p className="text-[11px] text-[#8b93b0]">
                Exibe aviso bloqueante no app Android durante janela técnica
              </p>
            </div>
            <input
              type="checkbox"
              checked={cfg.maintenance_mode}
              onChange={(e) => setCfg({ ...cfg, maintenance_mode: e.target.checked })}
              className="w-4 h-4 accent-[#ffd23f]"
            />
          </div>

          <div>
            <label className="block text-xs text-[#8b93b0] mb-1">Mensagem de Manutenção</label>
            <input
              value={cfg.maintenance_message}
              onChange={(e) => setCfg({ ...cfg, maintenance_message: e.target.value })}
              className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
            />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">Custo/km Padrão (R$)</label>
              <input
                type="number"
                step="0.05"
                value={cfg.default_custo_por_km}
                onChange={(e) =>
                  setCfg({ ...cfg, default_custo_por_km: Number(e.target.value) })
                }
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs font-mono text-[#e6ebff]"
              />
            </div>
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">R$/km Mínimo</label>
              <input
                type="number"
                step="0.05"
                value={cfg.default_rkm_min}
                onChange={(e) => setCfg({ ...cfg, default_rkm_min: Number(e.target.value) })}
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs font-mono text-[#e6ebff]"
              />
            </div>
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">R$/h Mínimo</label>
              <input
                type="number"
                step="0.5"
                value={cfg.default_rh_min}
                onChange={(e) => setCfg({ ...cfg, default_rh_min: Number(e.target.value) })}
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs font-mono text-[#e6ebff]"
              />
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">Forçar versionCode</label>
              <input
                type="number"
                value={cfg.force_update_version}
                onChange={(e) =>
                  setCfg({ ...cfg, force_update_version: Number(e.target.value) })
                }
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs font-mono text-[#e6ebff]"
              />
            </div>
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">Tarifa Mín. (centavos)</label>
              <input
                type="number"
                value={cfg.min_allowed_fare}
                onChange={(e) => setCfg({ ...cfg, min_allowed_fare: Number(e.target.value) })}
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs font-mono text-[#e6ebff]"
              />
            </div>
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">Tarifa Máx. (centavos)</label>
              <input
                type="number"
                value={cfg.max_allowed_fare}
                onChange={(e) => setCfg({ ...cfg, max_allowed_fare: Number(e.target.value) })}
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs font-mono text-[#e6ebff]"
              />
            </div>
          </div>

          <div>
            <label className="block text-xs text-[#8b93b0] mb-1">URL Download APK OTA</label>
            <input
              value={cfg.update_download_url}
              onChange={(e) => setCfg({ ...cfg, update_download_url: e.target.value })}
              className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs font-mono text-[#e6ebff]"
            />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <div className="sm:col-span-2">
              <label className="block text-xs text-[#8b93b0] mb-1">Dialog Remoto (opcional)</label>
              <input
                value={cfg.dialog_message}
                onChange={(e) => setCfg({ ...cfg, dialog_message: e.target.value })}
                placeholder="Exibir aviso modal no app ao abrir"
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
              />
            </div>
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">Botão Dialog</label>
              <input
                value={cfg.dialog_button_text}
                onChange={(e) => setCfg({ ...cfg, dialog_button_text: e.target.value })}
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
              />
            </div>
          </div>

          <div className="flex justify-end pt-2">
            <button
              type="submit"
              className="px-4 py-2 rounded-lg bg-[#ffd23f] text-[#0a0d14] text-xs font-semibold cursor-pointer disabled:opacity-40"
            >
              Salvar Configuração Global
            </button>
          </div>
          </fieldset>
        </form>

        {/* Simulador Semáforo & 3 Portões */}
        <div className="bg-[#141a2a] border border-[#232b42] rounded-xl p-5 space-y-4">
          <h3 className="text-sm font-semibold text-[#e6ebff] border-b border-[#232b42] pb-3">
            Simulador de Rentabilidade & 3 Portões Anti-Falso-Positivo
          </h3>

          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs">
            <div>
              <label className="block text-[#8b93b0] mb-1">Valor (R$)</label>
              <input
                value={simFare}
                onChange={(e) => setSimFare(e.target.value)}
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded px-2.5 py-1.5 font-mono text-[#e6ebff]"
              />
            </div>
            <div>
              <label className="block text-[#8b93b0] mb-1">Embarque (km)</label>
              <input
                value={simPickupKm}
                onChange={(e) => setSimPickupKm(e.target.value)}
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded px-2.5 py-1.5 font-mono text-[#e6ebff]"
              />
            </div>
            <div>
              <label className="block text-[#8b93b0] mb-1">Corrida (km)</label>
              <input
                value={simDropKm}
                onChange={(e) => setSimDropKm(e.target.value)}
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded px-2.5 py-1.5 font-mono text-[#e6ebff]"
              />
            </div>
            <div>
              <label className="block text-[#8b93b0] mb-1">Tempo (min, vazio=30km/h)</label>
              <input
                value={simEtaMin}
                onChange={(e) => setSimEtaMin(e.target.value)}
                placeholder="Auto"
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded px-2.5 py-1.5 font-mono text-[#e6ebff]"
              />
            </div>
          </div>

          <div className="p-3.5 bg-[#0a0d14] border border-[#232b42] rounded-lg grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs">
            <div>
              <p className="text-[#8b93b0]">R$/km</p>
              <p className="font-mono font-bold text-[#e6ebff] mt-0.5">
                R$ {formatNumberBR(simCalc.rkm)}
              </p>
            </div>
            <div>
              <p className="text-[#8b93b0]">R$/h ({simCalc.tempo_label})</p>
              <p className="font-mono font-bold text-[#e6ebff] mt-0.5">
                R$ {formatNumberBR(simCalc.rh)}
              </p>
            </div>
            <div>
              <p className="text-[#8b93b0]">Líquido</p>
              <p className="font-mono font-bold text-[#25D366] mt-0.5">
                {formatBRL(simCalc.liquido)}
              </p>
            </div>
            <div>
              <p className="text-[#8b93b0]">Semáforo</p>
              <div className="mt-0.5">
                <StatusLabel
                  tone={
                    simCalc.veredito === 'aceitar'
                      ? 'green'
                      : simCalc.veredito === 'atenção'
                      ? 'amber'
                      : 'red'
                  }
                  label={simCalc.veredito.toUpperCase()}
                />
              </div>
            </div>
          </div>

          <div className="space-y-2 text-xs">
            <div className="flex items-center justify-between">
              <label className="text-[#8b93b0]">Texto cru capturado na tela (Accessibility)</label>
              <label className="inline-flex items-center gap-1.5 text-[#8b93b0] cursor-pointer">
                <input
                  type="checkbox"
                  checked={simHardLock}
                  onChange={(e) => setSimHardLock(e.target.checked)}
                  className="accent-[#ff4757]"
                />
                <span>Simular Hard-Lock pós-aceite</span>
              </label>
            </div>
            <input
              value={simRawText}
              onChange={(e) => setSimRawText(e.target.value)}
              className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 font-mono text-[#e6ebff]"
            />
            <div className="pt-1">
              <StatusLabel
                tone={gateResult.accepted ? 'green' : 'red'}
                label={gateResult.reason}
              />
            </div>
          </div>
        </div>
      </div>

      {/* Os dois aplicativos lado a lado: DEV (teste) e final (motoristas).
          Regra: lança primeiro no DEV; o final só com autorização. */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {[
          {
            titulo: 'RodaNorte DEV',
            subtitulo: 'Canal de teste do desenvolvedor',
            canal: '/api/v1/app/latest-dev',
            download: '/api/v1/app/latest-dev.apk',
            cor: '#a78bfa',
            rel: devReleases[0],
          },
          {
            titulo: 'RodaNorte final',
            subtitulo: 'Versão dos motoristas',
            canal: '/api/v1/app/latest',
            download: '/api/v1/app/latest.apk',
            cor: '#25D366',
            rel: releases[0],
          },
        ].map((app) => (
          <div
            key={app.titulo}
            className="bg-[#141a2a] border border-[#232b42] rounded-xl p-5 space-y-2"
            style={{ borderTop: `4px solid ${app.cor}` }}
          >
            <h3 className="text-base font-semibold text-[#e6ebff]">{app.titulo}</h3>
            <p className="text-xs text-[#8b93b0]">
              {app.subtitulo} · <span className="font-mono">{app.canal}</span>
            </p>
            {app.rel ? (
              <>
                <p className="text-sm text-[#e6ebff]">
                  Versão{' '}
                  <strong>
                    {app.rel.version_name ?? formatAppVersion(app.rel.version)} ({app.rel.version})
                  </strong>
                </p>
                <p className="text-xs text-[#8b93b0]">
                  {(app.rel.size_bytes / 1048576).toFixed(1).replace('.', ',')} MB · publicado em{' '}
                  {formatDateTimeRO(app.rel.published_at)}
                </p>
                <a
                  href={`${app.download}?v=${app.rel.version}`}
                  className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border text-xs font-semibold"
                  style={{ borderColor: app.cor, color: app.cor }}
                >
                  <Download className="w-3.5 h-3.5" />
                  Baixar APK
                </a>
              </>
            ) : (
              <p className="text-xs text-[#8b93b0]">Nenhuma versão publicada neste canal.</p>
            )}
          </div>
        ))}
      </div>

      {/* Releases OTA */}
      <div className="bg-[#141a2a] border border-[#232b42] rounded-xl p-5 space-y-4">
        <div className="flex items-center justify-between gap-3 border-b border-[#232b42] pb-3">
          <h3 className="text-sm font-semibold text-[#e6ebff]">
            Publicar Release OTA (<span className="font-mono">/api/v1/app/latest</span>)
          </h3>
          <a
            href={apkDownloadHref(latestRelease)}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-[#ffd23f]/40 text-[#ffd23f] hover:bg-[#ffd23f]/10 text-xs font-semibold"
          >
            <Download className="w-3.5 h-3.5" />
            <span>
              Baixar APK
              {latestRelease ? ` ${formatAppVersion(latestRelease.version, latestRelease.versionName)}` : ''}
            </span>
          </a>
        </div>

        <form onSubmit={handlePublishRelease} className="grid grid-cols-1 md:grid-cols-5 gap-3 items-end">
          <div>
            <label className="block text-xs text-[#8b93b0] mb-1">versionCode</label>
            <input
              type="number"
              required
              value={releaseForm.version}
              onChange={(e) =>
                setReleaseForm({
                  ...releaseForm,
                  version: e.target.value,
                  fileName: `RodaNorte-${e.target.value}.apk`,
                })
              }
              className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs font-mono text-[#e6ebff]"
            />
          </div>
          <div>
            <label className="block text-xs text-[#8b93b0] mb-1">Arquivo APK (opcional)</label>
            <input
              type="file"
              accept=".apk"
              onChange={(e) => {
                const file = e.target.files?.[0];
                if (!file) return;
                setReleaseForm((prev) => ({ ...prev, fileName: file.name }));
                const reader = new FileReader();
                reader.onload = () => setApkBase64(String(reader.result || ''));
                reader.readAsDataURL(file);
              }}
              className="w-full text-xs text-[#8b93b0] file:mr-2 file:py-1.5 file:px-2.5 file:rounded file:border-0 file:bg-[#232b42] file:text-[#e6ebff] file:text-xs"
            />
          </div>
          <div className="md:col-span-2">
            <label className="block text-xs text-[#8b93b0] mb-1">Changelog</label>
            <input
              required
              value={releaseForm.changelog}
              onChange={(e) => setReleaseForm({ ...releaseForm, changelog: e.target.value })}
              placeholder="Correções de acessibilidade e novo catálogo..."
              className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
            />
          </div>
          <div className="flex items-center justify-between gap-2">
            <label className="inline-flex items-center gap-1.5 text-xs text-[#e6ebff] cursor-pointer">
              <input
                type="checkbox"
                checked={releaseForm.mandatory}
                onChange={(e) =>
                  setReleaseForm({ ...releaseForm, mandatory: e.target.checked })
                }
                className="accent-[#ffd23f]"
              />
              <span>Obrigatória</span>
            </label>
            <button
              type="submit"
              className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg bg-[#25D366] text-[#0a0d14] text-xs font-semibold cursor-pointer whitespace-nowrap"
            >
              <UploadCloud className="w-3.5 h-3.5" />
              <span>Publicar</span>
            </button>
          </div>
        </form>

        <div className="overflow-x-auto pt-2">
          <table className="w-full text-left border-collapse text-xs">
            <thead>
              <tr className="border-b border-[#232b42] text-[#8b93b0]">
                <th className="py-2 pr-4">Versão</th>
                <th className="py-2 pr-4">Arquivo</th>
                <th className="py-2 pr-4">SHA-256</th>
                <th className="py-2 pr-4">Changelog</th>
                <th className="py-2 pr-4">Publicada em</th>
                <th className="py-2">Ações</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#232b42]">
              {releases.map((rel) => (
                <tr key={rel.version}>
                  <td className="py-2.5 pr-4 font-mono font-semibold text-[#ffd23f]">
                    v{rel.version}
                    {rel.version_name ? (
                      <span className="text-[#8b93b0] font-normal"> · {rel.version_name}</span>
                    ) : null}{' '}
                    {rel.mandatory ? '· obrigatória' : ''}
                  </td>
                  <td className="py-2.5 pr-4 font-mono text-[#e6ebff]">{rel.file_name}</td>
                  <td className="py-2.5 pr-4 font-mono text-[#8b93b0]">
                    {rel.sha256 ? `${rel.sha256.slice(0, 16)}…` : '—'}
                  </td>
                  <td className="py-2.5 pr-4 text-[#e6ebff]">{rel.changelog || '—'}</td>
                  <td className="py-2.5 font-mono text-[#8b93b0] whitespace-nowrap">
                    {formatDateTimeRO(rel.published_at)}
                  </td>
                  <td className="py-2.5">
                    <button
                      type="button"
                      onClick={() => handleDeleteRelease(rel.version)}
                      className="p-1 rounded border border-[#232b42] hover:border-[#ff4757] text-[#8b93b0] hover:text-[#ff4757] cursor-pointer"
                      title="Excluir release (volta a servir a anterior)"
                    >
                      <Trash2 className="w-3.5 h-3.5" />
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {/* Zona de perigo */}
      <div className="bg-[#141a2a] border border-[#ff4757]/40 rounded-xl p-5 space-y-3">
        <h3 className="text-sm font-semibold text-[#ff4757] flex items-center gap-2">
          <Trash2 className="w-4 h-4" />
          Zona de perigo — zerar dados
        </h3>
        <p className="text-xs text-[#8b93b0]">
          Apaga motoristas, licenças, dispositivos, corridas, ofertas, mural, notificações e logs.
          Mantém as 7 plataformas, a configuração global e as releases OTA. A ação é imediata e
          também é gravada no backup persistente.
        </p>
        <div className="flex flex-col sm:flex-row gap-3 sm:items-end">
          <div className="flex-1">
            <label className="block text-xs text-[#8b93b0] mb-1">
              Digite <span className="font-mono font-bold text-[#ff4757]">ZERAR</span> para confirmar
            </label>
            <input
              value={resetConfirm}
              onChange={(e) => setResetConfirm(e.target.value)}
              placeholder="ZERAR"
              className="w-full bg-[#0a0d14] border border-[#232b42] focus:border-[#ff4757] focus:outline-none rounded-lg px-3 py-2 text-xs font-mono text-[#e6ebff]"
            />
          </div>
          <button
            type="button"
            onClick={handleResetData}
            disabled={resetting || resetConfirm.trim().toUpperCase() !== 'ZERAR'}
            className="inline-flex items-center justify-center gap-1.5 px-4 py-2 rounded-lg bg-[#ff4757] text-white text-xs font-semibold disabled:opacity-40 cursor-pointer whitespace-nowrap"
          >
            <Trash2 className="w-3.5 h-3.5" />
            <span>{resetting ? 'Zerando...' : 'Zerar todos os dados'}</span>
          </button>
        </div>
      </div>
    </div>
  );
}
