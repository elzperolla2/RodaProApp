import React, { useCallback, useEffect, useState } from 'react';
import {
  Activity,
  Camera,
  CheckCircle2,
  Copy,
  ExternalLink,
  KeyRound,
  Lock,
  LockOpen,
  MapPin,
  RefreshCw,
  Search,
  ShieldAlert,
  Trash2,
  Unlink,
  X,
  Zap,
} from 'lucide-react';
import { apiFetch } from '../lib/api';
import { AdminRole, formatBRL, formatDateTimeRO, formatNumberBR } from '../../shared/rodapro';
import { EmptyState, Modal, StatusLabel, TableSkeleton } from '../components/ui';

interface DeviceRow {
  id: string;
  driver_id: string | null;
  driver_name: string | null;
  driver_username: string | null;
  hwid_hash: string;
  device_code: string | null;
  label: string | null;
  manufacturer: string | null;
  model: string | null;
  app_version: string | null;
  battery_pct: number | null;
  battery_charging: number;
  online: number;
  last_seen_at: string | null;
  activated_at: string | null;
  license_key_prefix: string | null;
  active_platforms_count: number;
  total_platforms_count: number;
  diagnostic_on: number;
  robot_auto_accept: number;
  robot_hard_locked: number;
}

interface DeviceSummary {
  onlineCount: number;
  totalDevices: number;
  licensesInUse: number;
  displayedCount: number;
}

interface DeviceMonitorData {
  device: DeviceRow & {
    accessibility_ok?: number;
    overlay_ok?: number;
    is_rooted?: number;
    driver_plan?: string | null;
  };
  automationHealth: {
    accessibilityOk: boolean;
    overlayOk: boolean;
    isRooted: boolean;
    offersToday: number;
    acceptsToday: number;
  };
  location: {
    lat: number;
    lng: number;
    updatedAt: string | null;
  } | null;
  platformsOnDevice: Array<{
    id: string;
    name: string;
    active: boolean;
    catalogActive: boolean;
    vistas: number;
    aceites: number;
  }>;
  recentActivity: Array<{
    id: string;
    decision: string;
    platform_id: string | null;
    platform_name: string | null;
    fare_brl: number | null;
    created_at: string;
  }>;
  journeySummary: {
    today: { amountBrl: number; ridesCount: number; distanceKm: number };
    week: { amountBrl: number; ridesCount: number; distanceKm: number };
    month: { amountBrl: number; ridesCount: number; distanceKm: number };
    total: { amountBrl: number; ridesCount: number; distanceKm: number };
  };
  activeJourney: {
    id: string;
    started_at: string;
    duration_min: number;
  } | null;
  recentJourneys: Array<{
    id: string;
    started_at: string;
    duration_min: number;
    amount_brl: number;
    rides_count: number;
    rate_per_hour: number;
  }>;
  rides: Array<{
    id: string;
    platform: string | null;
    gross_amount: number | null;
    origin_text: string | null;
    destination_text: string | null;
    status: string;
    captured_at: string;
  }>;
}

function formatRelativeSeconds(iso: string | null | undefined, nowMs: number): string {
  if (!iso) return '—';
  const diffSec = Math.max(0, Math.floor((nowMs - new Date(iso).getTime()) / 1000));
  if (diffSec < 60) return `${diffSec}s atrás`;
  const diffMin = Math.floor(diffSec / 60);
  if (diffMin < 60) return `${diffMin}min atrás`;
  const diffHr = Math.floor(diffMin / 60);
  if (diffHr < 24) return `${diffHr}h atrás`;
  const diffDays = Math.floor(diffHr / 24);
  return `${diffDays}d atrás`;
}

function formatDurationHM(totalMinutes: number): string {
  const h = Math.floor(totalMinutes / 60);
  const m = totalMinutes % 60;
  return h > 0 ? `${h}h ${m}min` : `${m}min`;
}

function formatTimeOnlyRO(iso: string | null | undefined): string {
  if (!iso) return '—';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return '—';
  return new Intl.DateTimeFormat('pt-BR', {
    timeZone: 'America/Porto_Velho',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  }).format(d);
}

export function DevicesPage({
  role,
  onToast,
  onViewDeviceOffers,
}: {
  role: AdminRole;
  onToast: (type: 'success' | 'error' | 'info' | 'warning', text: string) => void;
  onViewDeviceOffers?: (hwidOrCode: string) => void;
}) {
  const [items, setItems] = useState<DeviceRow[]>([]);
  const [summary, setSummary] = useState<DeviceSummary>({
    onlineCount: 0,
    totalDevices: 0,
    licensesInUse: 0,
    displayedCount: 0,
  });
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState('');
  const [live, setLive] = useState(true);
  const [lastFetchedAt, setLastFetchedAt] = useState<number>(Date.now());
  const [nowMs, setNowMs] = useState<number>(Date.now());

  const [monitorHwid, setMonitorHwid] = useState<string | null>(null);
  const [monitorData, setMonitorData] = useState<DeviceMonitorData | null>(null);
  const [monitorLoading, setMonitorLoading] = useState(false);

  const [confirmDiagTarget, setConfirmDiagTarget] = useState<{
    hwidHash: string;
    label: string;
    currentlyOn: boolean;
  } | null>(null);
  const [confirmUnbindHwid, setConfirmUnbindHwid] = useState<string | null>(null);
  const [confirmClearHistoryHwid, setConfirmClearHistoryHwid] = useState<string | null>(null);

  const canMutateHistory = role !== 'support';

  const loadDevices = useCallback(
    async (silent = false) => {
      if (!silent) setLoading(true);
      try {
        const params = search.trim() ? `?search=${encodeURIComponent(search.trim())}` : '';
        const res = await apiFetch<{ summary: DeviceSummary; items: DeviceRow[] }>(
          `/api/admin/devices${params}`
        );
        setItems(res.items);
        setSummary(res.summary);
        setLastFetchedAt(Date.now());
      } catch (err) {
        if (!silent) {
          onToast('error', err instanceof Error ? err.message : 'Erro ao listar dispositivos.');
        }
      } finally {
        if (!silent) setLoading(false);
      }
    },
    [search, onToast]
  );

  const loadMonitor = useCallback(
    async (hwid: string, silent = false) => {
      if (!silent) setMonitorLoading(true);
      try {
        const res = await apiFetch<DeviceMonitorData>(`/api/admin/devices/${hwid}/monitor`);
        setMonitorData(res);
      } catch (err) {
        if (!silent) {
          onToast('error', err instanceof Error ? err.message : 'Falha ao carregar telemetria.');
        }
      } finally {
        if (!silent) setMonitorLoading(false);
      }
    },
    [onToast]
  );

  useEffect(() => {
    loadDevices(false);
  }, [loadDevices]);

  useEffect(() => {
    const ticker = setInterval(() => setNowMs(Date.now()), 1000);
    return () => clearInterval(ticker);
  }, []);

  useEffect(() => {
    if (!live) return;
    const poller = setInterval(() => {
      loadDevices(true);
      if (monitorHwid) {
        loadMonitor(monitorHwid, true);
      }
    }, 5000);
    return () => clearInterval(poller);
  }, [live, monitorHwid, loadDevices, loadMonitor]);

  async function updateFlags(
    hwidHash: string,
    payload: { diagnosticOn?: boolean; robotAutoAccept?: boolean; robotHardLocked?: boolean },
    successMsg: string
  ) {
    try {
      await apiFetch(`/api/admin/devices/${hwidHash}/flags`, {
        method: 'POST',
        body: JSON.stringify(payload),
      });
      onToast('success', successMsg);
      await loadDevices(true);
      if (monitorHwid === hwidHash) {
        await loadMonitor(hwidHash, true);
      }
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao atualizar controle remoto.');
    }
  }

  async function handleGlobalCapturePolicy(enable: boolean) {
    try {
      await apiFetch('/api/admin/capture-policy', {
        method: 'POST',
        body: JSON.stringify({ screenCaptureAuthorized: enable }),
      });
      onToast(
        'info',
        enable
          ? 'Captura automática de prints habilitada pelo painel em toda a frota.'
          : 'Captura automática de prints desligada em todos os aparelhos.'
      );
      loadDevices(true);
      if (monitorHwid) loadMonitor(monitorHwid, true);
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao atualizar política global.');
    }
  }

  async function handleDeleteRide(rideId: string) {
    try {
      await apiFetch(`/api/admin/rides/${rideId}`, { method: 'DELETE' });
      onToast('info', 'Corrida removida do histórico.');
      if (monitorHwid) loadMonitor(monitorHwid, true);
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao remover corrida.');
    }
  }

  async function handleClearHistory(hwidHash: string) {
    try {
      await apiFetch(`/api/admin/devices/${hwidHash}/history`, { method: 'DELETE' });
      onToast('info', 'Histórico de jornadas, corridas e eventos apagado.');
      setConfirmClearHistoryHwid(null);
      loadMonitor(hwidHash, true);
      loadDevices(true);
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao apagar histórico.');
    }
  }

  async function handleUnbindDevice(hwidHash: string) {
    try {
      await apiFetch(`/api/admin/devices/${hwidHash}/unbind`, { method: 'POST', body: '{}' });
      onToast('success', 'Dispositivo desvinculado da licença.');
      setConfirmUnbindHwid(null);
      setMonitorHwid(null);
      setMonitorData(null);
      loadDevices(false);
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Falha ao desvincular dispositivo.');
    }
  }

  const secondsAgo = Math.max(0, Math.floor((nowMs - lastFetchedAt) / 1000));

  return (
    <div className="space-y-4">
      {/* Header */}
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="text-lg font-bold text-[#e6ebff] font-display">Dispositivos</h2>
          <p className="text-xs text-[#8b93b0] mt-0.5">
            Monitoramento individual dos aparelhos vinculados às licenças Roda Norte — captura de prints controlada somente pelo painel
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <label className="inline-flex items-center gap-2 text-xs text-[#e6ebff] cursor-pointer select-none px-2 py-1.5">
            <input
              type="checkbox"
              checked={live}
              onChange={(e) => setLive(e.target.checked)}
              className="accent-[#6366f1] w-3.5 h-3.5 rounded cursor-pointer"
            />
            <span>Ao vivo</span>
          </label>
          <button
            type="button"
            onClick={() => handleGlobalCapturePolicy(false)}
            className="px-3 py-2 rounded-lg border border-[#232b42] bg-[#141a2a] hover:border-[#ff4757] text-xs font-medium text-[#e6ebff] cursor-pointer"
          >
            Desligar Prints em Todos
          </button>
          <button
            type="button"
            onClick={() => loadDevices(false)}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg border border-[#232b42] bg-[#141a2a] hover:border-[#4a9eff] text-xs font-medium text-[#e6ebff] cursor-pointer"
          >
            <RefreshCw className="w-3.5 h-3.5" />
            <span>Atualizar</span>
          </button>
        </div>
      </div>

      {/* Summary Strip */}
      <div className="bg-[#141a2a] border border-[#232b42] rounded-xl px-6 py-4 grid grid-cols-2 sm:grid-cols-4 gap-4">
        <div className="sm:border-r border-[#232b42] pr-4">
          <p className="text-lg font-bold font-mono tabular-nums text-[#25D366]">
            {summary.onlineCount}
          </p>
          <p className="text-[11px] text-[#8b93b0] mt-0.5">Online agora</p>
        </div>
        <div className="sm:border-r border-[#232b42] pr-4">
          <p className="text-lg font-bold font-mono tabular-nums text-[#e6ebff]">
            {summary.totalDevices}
          </p>
          <p className="text-[11px] text-[#8b93b0] mt-0.5">Dispositivos vinculados</p>
        </div>
        <div className="sm:border-r border-[#232b42] pr-4">
          <p className="text-lg font-bold font-mono tabular-nums text-[#e6ebff]">
            {summary.licensesInUse}
          </p>
          <p className="text-[11px] text-[#8b93b0] mt-0.5">Licenças em uso</p>
        </div>
        <div>
          <p className="text-lg font-bold font-mono tabular-nums text-[#e6ebff]">
            {summary.displayedCount}
          </p>
          <p className="text-[11px] text-[#8b93b0] mt-0.5">Exibidos</p>
        </div>
      </div>

      {/* Search + Updated timestamp */}
      <div className="flex flex-wrap items-center gap-3">
        <div className="relative flex-1 min-w-[260px]">
          <Search className="w-4 h-4 text-[#8b93b0] absolute left-3.5 top-2.5" />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Enter') loadDevices(false);
            }}
            placeholder="Buscar hash do dispositivo, hash da chave, modelo ou marca"
            className="w-full bg-[#141a2a] border border-[#232b42] rounded-lg pl-10 pr-3 py-2 text-xs text-[#e6ebff] placeholder:text-[#8b93b0]/70 focus:border-[#6366f1] focus:outline-none"
          />
        </div>
        <span className="text-[11px] font-mono tabular-nums text-[#8b93b0]">
          atualizado {secondsAgo}s atrás
        </span>
      </div>

      {/* Devices Table */}
      <div className="bg-[#141a2a] border border-[#232b42] rounded-xl overflow-hidden">
        {loading ? (
          <TableSkeleton rows={5} cols={7} />
        ) : items.length === 0 ? (
          <EmptyState
            title="Nenhum dispositivo encontrado"
            description="Ajuste o termo de busca ou aguarde o primeiro heartbeat do app Android."
          />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-[#232b42] text-[10px] uppercase tracking-wider font-semibold text-[#8b93b0] bg-[#0f1422]">
                  <th className="py-3 px-4">Status</th>
                  <th className="py-3 px-4">Dispositivo</th>
                  <th className="py-3 px-4">Chave de Licença</th>
                  <th className="py-3 px-4">App</th>
                  <th className="py-3 px-4">Plataformas</th>
                  <th className="py-3 px-4">Captura Prints</th>
                  <th className="py-3 px-4">Visto por Último</th>
                  <th className="py-3 px-4 text-right"></th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#232b42] text-xs">
                {items.map((dev) => {
                  const deviceTitle =
                    dev.manufacturer || dev.model
                      ? `${dev.manufacturer || ''} ${dev.model || ''}`.trim()
                      : dev.label || 'Android';
                  return (
                    <tr
                      key={dev.id}
                      className="hover:bg-[#0f1422]/70 transition-colors"
                    >
                      <td className="py-3.5 px-4 whitespace-nowrap">
                        <StatusLabel
                          tone={dev.online ? 'green' : 'muted'}
                          label={dev.online ? 'Online' : 'Offline'}
                        />
                      </td>
                      <td className="py-3.5 px-4">
                        <p className="font-semibold text-[#e6ebff]">{deviceTitle}</p>
                        <div className="flex items-center gap-1.5 mt-0.5">
                          <span className="font-mono text-[11px] text-[#8b93b0]">
                            {dev.hwid_hash.slice(0, 14)}…
                          </span>
                          <button
                            type="button"
                            onClick={() => {
                              navigator.clipboard.writeText(dev.hwid_hash);
                              onToast('info', 'HWID copiado.');
                            }}
                            className="text-[#8b93b0] hover:text-[#e6ebff] cursor-pointer"
                            title="Copiar HWID"
                          >
                            <Copy className="w-3 h-3" />
                          </button>
                        </div>
                      </td>
                      <td className="py-3.5 px-4">
                        <div className="flex items-center gap-1.5 font-mono text-[11px] text-[#8b93b0]">
                          <KeyRound className="w-3.5 h-3.5 text-[#ffd23f] shrink-0" />
                          <span>{dev.license_key_prefix || dev.device_code || '—'}</span>
                        </div>
                        {dev.driver_name && (
                          <p className="text-[11px] text-[#8b93b0]/80 mt-0.5">
                            {dev.driver_name}
                          </p>
                        )}
                      </td>
                      <td className="py-3.5 px-4">
                        <span className="inline-block px-2 py-0.5 rounded bg-[#0a0d14] border border-[#232b42] font-mono text-[11px] text-[#e6ebff]">
                          {dev.app_version || '—'}
                        </span>
                        {dev.battery_pct !== null && (
                          <div className="flex items-center gap-1 mt-1 font-mono text-[11px] text-[#8b93b0] tabular-nums">
                            <span>{dev.battery_pct}%</span>
                            {Boolean(dev.battery_charging) && (
                              <Zap className="w-3 h-3 text-[#ffd23f]" />
                            )}
                          </div>
                        )}
                      </td>
                      <td className="py-3.5 px-4 font-mono tabular-nums whitespace-nowrap">
                        {dev.online ? (
                          <span className="text-[#25D366] font-medium">
                            {dev.active_platforms_count}/{dev.total_platforms_count} ativas
                          </span>
                        ) : (
                          <span className="text-[#8b93b0]">—</span>
                        )}
                      </td>
                      <td className="py-3.5 px-4 whitespace-nowrap">
                        <button
                          type="button"
                          onClick={() =>
                            setConfirmDiagTarget({
                              hwidHash: dev.hwid_hash,
                              label: `${deviceTitle} (${dev.device_code || dev.hwid_hash.slice(0, 8)})`,
                              currentlyOn: Boolean(dev.diagnostic_on),
                            })
                          }
                          className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded border text-[11px] font-medium cursor-pointer transition-colors ${
                            dev.diagnostic_on
                              ? 'border-[#25D366]/50 bg-[#25D366]/10 text-[#25D366]'
                              : 'border-[#232b42] bg-[#0a0d14] text-[#8b93b0] hover:text-[#e6ebff]'
                          }`}
                          title="Somente o ADM ativa ou desativa a captura automática de prints"
                        >
                          <Camera className="w-3 h-3" />
                          <span>{dev.diagnostic_on ? 'Ligada (ADM)' : 'Desligada'}</span>
                        </button>
                      </td>
                      <td className="py-3.5 px-4 font-mono text-[11px] text-[#8b93b0] tabular-nums whitespace-nowrap">
                        {formatRelativeSeconds(dev.last_seen_at, nowMs)}
                      </td>
                      <td className="py-3.5 px-4 text-right whitespace-nowrap">
                        <button
                          type="button"
                          onClick={() => {
                            setMonitorHwid(dev.hwid_hash);
                            loadMonitor(dev.hwid_hash, false);
                          }}
                          className="px-3 py-1.5 rounded-lg border border-[#232b42] bg-[#0f1422] hover:border-[#6366f1] text-xs font-medium text-[#e6ebff] cursor-pointer transition-colors"
                        >
                          Monitorar
                        </button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* Modal: Monitoramento do Dispositivo */}
      <Modal
        open={Boolean(monitorHwid)}
        title="Monitoramento do Dispositivo"
        onClose={() => {
          setMonitorHwid(null);
          setMonitorData(null);
        }}
        maxWidth="max-w-4xl"
      >
        {monitorLoading && !monitorData ? (
          <div className="py-12 text-center text-xs text-[#8b93b0]">
            Carregando telemetria em tempo real...
          </div>
        ) : monitorData ? (
          <div className="space-y-5 text-xs">
            {/* Device Identity Header */}
            <div className="flex flex-wrap items-start justify-between gap-3">
              <div>
                <h3 className="text-base font-bold text-[#e6ebff] font-display">
                  {monitorData.device.manufacturer || monitorData.device.model
                    ? `${monitorData.device.manufacturer || ''} ${monitorData.device.model || ''}`.trim()
                    : monitorData.device.label || 'Dispositivo Android'}
                </h3>
                <p className="font-mono text-[11px] text-[#8b93b0] break-all mt-0.5">
                  {monitorData.device.hwid_hash}
                </p>
              </div>
              <StatusLabel
                tone={monitorData.device.online ? 'green' : 'muted'}
                label={monitorData.device.online ? 'Online' : 'Offline'}
              />
            </div>

            {/* 4 KPI Cards */}
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
              <div className="bg-[#0f1422] border border-[#232b42] rounded-lg p-3">
                <p className="text-[10px] uppercase tracking-wider text-[#8b93b0]">App</p>
                <p className="text-sm font-bold font-mono text-[#e6ebff] mt-1">
                  {monitorData.device.app_version || '—'}
                </p>
              </div>
              <div className="bg-[#0f1422] border border-[#232b42] rounded-lg p-3">
                <p className="text-[10px] uppercase tracking-wider text-[#8b93b0]">Bateria</p>
                <p className="text-sm font-bold font-mono tabular-nums text-[#e6ebff] mt-1 inline-flex items-center gap-1">
                  <span>
                    {monitorData.device.battery_pct !== null
                      ? `${monitorData.device.battery_pct}%`
                      : '—'}
                  </span>
                  {Boolean(monitorData.device.battery_charging) && (
                    <Zap className="w-3.5 h-3.5 text-[#ffd23f]" />
                  )}
                </p>
              </div>
              <div className="bg-[#0f1422] border border-[#232b42] rounded-lg p-3">
                <p className="text-[10px] uppercase tracking-wider text-[#8b93b0]">Ativado em</p>
                <p className="text-xs font-mono tabular-nums text-[#e6ebff] mt-1">
                  {formatDateTimeRO(monitorData.device.activated_at)}
                </p>
              </div>
              <div className="bg-[#0f1422] border border-[#232b42] rounded-lg p-3">
                <p className="text-[10px] uppercase tracking-wider text-[#8b93b0]">
                  Visto por último
                </p>
                <p className="text-xs font-mono tabular-nums text-[#e6ebff] mt-1">
                  {formatDateTimeRO(monitorData.device.last_seen_at)}
                </p>
              </div>
            </div>

            {/* Controle Remoto Exclusivo do Painel */}
            <div className="bg-[#0f1422] border border-[#232b42] rounded-lg p-3.5 space-y-2.5">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="text-[10px] uppercase tracking-wider font-semibold text-[#8b93b0]">
                  Controle Remoto do Painel (O motorista não altera)
                </span>
                <span className="text-[11px] text-[#8b93b0]">
                  Propagado no próximo heartbeat (~1 min)
                </span>
              </div>
              <div className="flex flex-wrap gap-2">
                <button
                  type="button"
                  onClick={() =>
                    setConfirmDiagTarget({
                      hwidHash: monitorData.device.hwid_hash,
                      label:
                        monitorData.device.model ||
                        monitorData.device.device_code ||
                        monitorData.device.hwid_hash.slice(0, 10),
                      currentlyOn: Boolean(monitorData.device.diagnostic_on),
                    })
                  }
                  className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border text-xs font-medium cursor-pointer ${
                    monitorData.device.diagnostic_on
                      ? 'border-[#25D366]/60 bg-[#25D366]/10 text-[#25D366]'
                      : 'border-[#232b42] bg-[#141a2a] text-[#e6ebff] hover:border-[#ffd23f]'
                  }`}
                >
                  <Camera className="w-3.5 h-3.5" />
                  <span>
                    Captura Automática de Prints:{' '}
                    {monitorData.device.diagnostic_on ? 'HABILITADA' : 'DESLIGADA'}
                  </span>
                </button>

                <button
                  type="button"
                  onClick={() =>
                    updateFlags(
                      monitorData.device.hwid_hash,
                      { robotAutoAccept: !monitorData.device.robot_auto_accept },
                      `Robô automático ${
                        !monitorData.device.robot_auto_accept ? 'ativado' : 'bloqueado'
                      } neste aparelho.`
                    )
                  }
                  className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border text-xs font-medium cursor-pointer ${
                    monitorData.device.robot_auto_accept
                      ? 'border-[#4a9eff]/60 bg-[#4a9eff]/10 text-[#4a9eff]'
                      : 'border-[#232b42] bg-[#141a2a] text-[#8b93b0]'
                  }`}
                >
                  <Activity className="w-3.5 h-3.5" />
                  <span>
                    Robô Auto-Aceite:{' '}
                    {monitorData.device.robot_auto_accept ? 'Permitido' : 'Bloqueado'}
                  </span>
                </button>

                <button
                  type="button"
                  onClick={() =>
                    updateFlags(
                      monitorData.device.hwid_hash,
                      { robotHardLocked: !monitorData.device.robot_hard_locked },
                      monitorData.device.robot_hard_locked
                        ? 'Hard-lock liberado remotamente.'
                        : 'Hard-lock ativado remotamente.'
                    )
                  }
                  className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border text-xs font-medium cursor-pointer ${
                    monitorData.device.robot_hard_locked
                      ? 'border-[#ff4757]/60 bg-[#ff4757]/10 text-[#ff4757]'
                      : 'border-[#232b42] bg-[#141a2a] text-[#8b93b0]'
                  }`}
                >
                  {monitorData.device.robot_hard_locked ? (
                    <Lock className="w-3.5 h-3.5" />
                  ) : (
                    <LockOpen className="w-3.5 h-3.5" />
                  )}
                  <span>
                    Hard-Lock: {monitorData.device.robot_hard_locked ? 'Travado' : 'Livre'}
                  </span>
                </button>
              </div>
            </div>

            {/* Saúde da Automação */}
            <div className="space-y-2">
              <p className="text-[10px] uppercase tracking-wider font-semibold text-[#8b93b0]">
                Saúde da Automação
              </p>
              <div className="flex flex-wrap gap-2">
                <span
                  className={`px-2.5 py-1 rounded border text-[11px] font-medium ${
                    monitorData.automationHealth.accessibilityOk
                      ? 'border-[#25D366]/40 bg-[#25D366]/10 text-[#25D366]'
                      : 'border-[#ff4757]/40 bg-[#ff4757]/10 text-[#ff4757]'
                  }`}
                >
                  Acessibilidade: {monitorData.automationHealth.accessibilityOk ? 'ok' : 'falha'}
                </span>
                <span
                  className={`px-2.5 py-1 rounded border text-[11px] font-medium ${
                    monitorData.automationHealth.overlayOk
                      ? 'border-[#25D366]/40 bg-[#25D366]/10 text-[#25D366]'
                      : 'border-[#ff4757]/40 bg-[#ff4757]/10 text-[#ff4757]'
                  }`}
                >
                  Sobreposição: {monitorData.automationHealth.overlayOk ? 'ok' : 'falha'}
                </span>
                <span className="px-2.5 py-1 rounded border border-[#232b42] bg-[#0f1422] text-[11px] text-[#8b93b0]">
                  Root: {monitorData.automationHealth.isRooted ? 'sim' : 'não'}
                </span>
                <span className="px-2.5 py-1 rounded border border-[#232b42] bg-[#0f1422] text-[11px] font-mono tabular-nums text-[#e6ebff]">
                  Ofertas hoje: {monitorData.automationHealth.offersToday}
                </span>
                <span className="px-2.5 py-1 rounded border border-[#232b42] bg-[#0f1422] text-[11px] font-mono tabular-nums text-[#e6ebff]">
                  Aceites hoje: {monitorData.automationHealth.acceptsToday}
                </span>
              </div>
            </div>

            {/* Localização */}
            <div className="space-y-2">
              <p className="text-[10px] uppercase tracking-wider font-semibold text-[#8b93b0]">
                Localização
              </p>
              {monitorData.location ? (
                <>
                  <div className="flex flex-wrap items-center gap-2 font-mono text-[11px] text-[#8b93b0]">
                    <MapPin className="w-3.5 h-3.5 text-[#4a9eff]" />
                    <span className="text-[#e6ebff]">
                      {monitorData.location.lat.toFixed(5)}, {monitorData.location.lng.toFixed(5)}
                    </span>
                    <span>· {formatRelativeSeconds(monitorData.location.updatedAt, nowMs)}</span>
                    <a
                      href={`https://www.openstreetmap.org/?mlat=${monitorData.location.lat}&mlon=${monitorData.location.lng}#map=16/${monitorData.location.lat}/${monitorData.location.lng}`}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="inline-flex items-center gap-1 text-[#4a9eff] hover:underline"
                    >
                      <span>abrir no mapa</span>
                      <ExternalLink className="w-3 h-3" />
                    </a>
                  </div>
                  <div className="w-full h-44 rounded-lg overflow-hidden border border-[#232b42] bg-[#0a0d14]">
                    <iframe
                      title="Mapa da localização do dispositivo"
                      className="w-full h-full border-0 invert-[.9] hue-rotate-180 contrast-90"
                      loading="lazy"
                      referrerPolicy="no-referrer"
                      src={`https://www.openstreetmap.org/export/embed.html?bbox=${monitorData.location.lng - 0.01},${monitorData.location.lat - 0.006},${monitorData.location.lng + 0.01},${monitorData.location.lat + 0.006}&layer=mapnik&marker=${monitorData.location.lat},${monitorData.location.lng}`}
                    />
                  </div>
                </>
              ) : (
                <p className="text-xs text-[#8b93b0]">
                  Sem coordenadas GPS enviadas no último heartbeat.
                </p>
              )}
            </div>

            {/* Plataformas no aparelho */}
            <div className="space-y-2">
              <p className="text-[10px] uppercase tracking-wider font-semibold text-[#8b93b0]">
                Plataformas no Aparelho
              </p>
              <div className="flex flex-wrap gap-1.5">
                {monitorData.platformsOnDevice.map((p) => (
                  <span
                    key={p.id}
                    className={`px-2.5 py-1 rounded border text-[11px] font-mono ${
                      p.active
                        ? 'border-[#25D366]/60 bg-[#25D366]/10 text-[#25D366]'
                        : 'border-[#232b42] bg-[#0f1422] text-[#8b93b0]'
                    }`}
                  >
                    {p.id} · {p.active ? 'ativa' : 'off'}
                    {p.vistas > 0 ? ` · ${p.vistas} vistas` : ''}
                    {p.aceites > 0 ? ` · ${p.aceites} aceites` : ''}
                  </span>
                ))}
              </div>
            </div>

            {/* Atividade Recente */}
            <div className="space-y-2">
              <p className="text-[10px] uppercase tracking-wider font-semibold text-[#8b93b0]">
                Atividade Recente
              </p>
              {monitorData.recentActivity.length === 0 ? (
                <p className="text-xs text-[#8b93b0]">Nenhuma oferta processada recentemente.</p>
              ) : (
                <div className="bg-[#0a0d14] border border-[#232b42] rounded-lg divide-y divide-[#232b42]/70 max-h-48 overflow-y-auto">
                  {monitorData.recentActivity.map((ev) => {
                    const isAccepted = ev.decision.toLowerCase() === 'accepted';
                    return (
                      <div
                        key={ev.id}
                        className="px-3.5 py-2 flex items-center gap-4 text-xs font-mono tabular-nums"
                      >
                        <span
                          className={`inline-block w-2 h-2 rounded-full shrink-0 ${
                            isAccepted ? 'bg-[#25D366]' : 'bg-[#ffd23f]'
                          }`}
                        />
                        <span className="text-[#8b93b0] w-16 shrink-0">
                          {formatTimeOnlyRO(ev.created_at)}
                        </span>
                        <span
                          className={`w-20 shrink-0 font-sans font-medium ${
                            isAccepted ? 'text-[#25D366]' : 'text-[#ffd23f]'
                          }`}
                        >
                          {ev.decision}
                        </span>
                        <span className="text-[#8b93b0] w-24 shrink-0 truncate">
                          {ev.platform_id || '—'}
                        </span>
                        <span className="text-[#25D366] w-20 shrink-0">
                          {ev.fare_brl !== null ? formatBRL(ev.fare_brl) : '—'}
                        </span>
                        <span className="text-[#e6ebff] font-sans truncate">
                          {ev.platform_name || '—'}
                        </span>
                      </div>
                    );
                  })}
                </div>
              )}
            </div>

            {/* Jornada e Histórico */}
            <div className="space-y-3 pt-1">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <p className="text-[10px] uppercase tracking-wider font-semibold text-[#8b93b0]">
                  Jornada e Histórico
                </p>
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => loadMonitor(monitorData.device.hwid_hash, false)}
                    className="px-2.5 py-1 rounded border border-[#232b42] bg-[#0f1422] hover:border-[#4a9eff] text-[11px] text-[#e6ebff] cursor-pointer"
                  >
                    Atualizar
                  </button>
                  {canMutateHistory && (
                    <button
                      type="button"
                      onClick={() => setConfirmClearHistoryHwid(monitorData.device.hwid_hash)}
                      className="px-2.5 py-1 rounded border border-[#ff4757]/40 bg-[#ff4757]/10 hover:bg-[#ff4757]/20 text-[11px] text-[#ff4757] cursor-pointer"
                    >
                      Apagar histórico
                    </button>
                  )}
                </div>
              </div>

              <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                {[
                  { label: 'Hoje', data: monitorData.journeySummary.today },
                  { label: 'Semana', data: monitorData.journeySummary.week },
                  { label: 'Mês', data: monitorData.journeySummary.month },
                  { label: 'Total', data: monitorData.journeySummary.total },
                ].map((box) => (
                  <div
                    key={box.label}
                    className="bg-[#0f1422] border border-[#232b42] rounded-lg p-3"
                  >
                    <p className="text-[10px] uppercase tracking-wider text-[#8b93b0]">
                      {box.label}
                    </p>
                    <p className="text-sm font-bold font-mono tabular-nums text-[#25D366] mt-1">
                      {formatBRL(box.data.amountBrl)}
                    </p>
                    <p className="text-[11px] font-mono tabular-nums text-[#8b93b0] mt-0.5">
                      {box.data.ridesCount} corridas · {formatNumberBR(box.data.distanceKm, 1)} km
                    </p>
                  </div>
                ))}
              </div>

              {monitorData.activeJourney && (
                <div className="px-3.5 py-2.5 rounded-lg border border-[#25D366]/40 bg-[#25D366]/10 text-[#25D366] text-xs font-medium">
                  Jornada aberta desde {formatDateTimeRO(monitorData.activeJourney.started_at)} ·{' '}
                  {formatDurationHM(monitorData.activeJourney.duration_min)}
                </div>
              )}

              {monitorData.recentJourneys.length > 0 && (
                <div className="space-y-1.5">
                  <p className="text-[10px] uppercase tracking-wider text-[#8b93b0]">
                    Últimas Jornadas
                  </p>
                  <div className="bg-[#0a0d14] border border-[#232b42] rounded-lg divide-y divide-[#232b42]/70">
                    {monitorData.recentJourneys.slice(0, 5).map((j) => (
                      <div
                        key={j.id}
                        className="px-3.5 py-2 flex flex-wrap items-center justify-between gap-3 text-xs font-mono tabular-nums"
                      >
                        <span className="text-[#25D366]">
                          {formatDateTimeRO(j.started_at)}
                        </span>
                        <span className="text-[#8b93b0]">
                          {formatDurationHM(j.duration_min)}
                        </span>
                        <span className="text-[#25D366] font-semibold">
                          {formatBRL(j.amount_brl)}
                        </span>
                        <span className="text-[#e6ebff] font-sans">
                          {j.rides_count} corridas
                        </span>
                        <span className="text-[#8b93b0]">
                          {formatBRL(j.rate_per_hour)}/h
                        </span>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {/* Corridas do Aparelho */}
              <div className="space-y-1.5">
                <p className="text-[10px] uppercase tracking-wider text-[#8b93b0]">
                  Corridas ({monitorData.rides.length})
                </p>
                {monitorData.rides.length === 0 ? (
                  <p className="text-xs text-[#8b93b0]">Nenhuma corrida sincronizada.</p>
                ) : (
                  <div className="bg-[#0a0d14] border border-[#232b42] rounded-lg divide-y divide-[#232b42]/70 max-h-56 overflow-y-auto">
                    {monitorData.rides.map((r) => {
                      const accepted = r.status !== 'ignorada';
                      return (
                        <div
                          key={r.id}
                          className="px-3.5 py-2 flex items-center gap-3 text-xs font-mono tabular-nums"
                        >
                          <span
                            className={`inline-block w-2 h-2 rounded-full shrink-0 ${
                              accepted ? 'bg-[#25D366]' : 'bg-[#ffd23f]'
                            }`}
                          />
                          <span className="text-[#8b93b0] w-12 shrink-0">
                            {formatTimeOnlyRO(r.captured_at).slice(0, 5)}
                          </span>
                          <span className="text-[#8b93b0] w-24 shrink-0 truncate font-sans">
                            {r.platform || '—'}
                          </span>
                          <span className="text-[#25D366] w-20 shrink-0 font-semibold">
                            {formatBRL(r.gross_amount)}
                          </span>
                          <span
                            className={`w-16 shrink-0 font-sans ${
                              accepted ? 'text-[#25D366]' : 'text-[#ffd23f]'
                            }`}
                          >
                            {accepted ? 'aceita' : 'ignorada'}
                          </span>
                          <span className="text-[#e6ebff] font-sans truncate flex-1">
                            {r.origin_text || '?'} → {r.destination_text || '?'}
                          </span>
                          {canMutateHistory && (
                            <button
                              type="button"
                              onClick={() => handleDeleteRide(r.id)}
                              className="p-1 rounded border border-[#232b42] text-[#8b93b0] hover:text-[#ff4757] hover:border-[#ff4757] cursor-pointer shrink-0"
                              title="Remover corrida"
                            >
                              <X className="w-3 h-3" />
                            </button>
                          )}
                        </div>
                      );
                    })}
                  </div>
                )}
              </div>
            </div>

            {/* Modal Footer */}
            <div className="pt-4 border-t border-[#232b42] flex flex-wrap items-center justify-end gap-2.5">
              <button
                type="button"
                onClick={() => {
                  setMonitorHwid(null);
                  setMonitorData(null);
                }}
                className="px-4 py-2 rounded-lg border border-[#232b42] bg-[#0f1422] hover:bg-[#232b42]/40 text-xs font-medium text-[#e6ebff] cursor-pointer"
              >
                Fechar
              </button>
              {onViewDeviceOffers && (
                <button
                  type="button"
                  onClick={() => {
                    const targetFilter =
                      monitorData.device.device_code || monitorData.device.hwid_hash;
                    setMonitorHwid(null);
                    setMonitorData(null);
                    onViewDeviceOffers(targetFilter);
                  }}
                  className="inline-flex items-center gap-1.5 px-4 py-2 rounded-lg bg-[#6366f1] hover:bg-[#5558e6] text-white text-xs font-semibold cursor-pointer"
                >
                  <CheckCircle2 className="w-3.5 h-3.5" />
                  <span>Ver ofertas deste aparelho</span>
                </button>
              )}
              {canMutateHistory && (
                <button
                  type="button"
                  onClick={() => setConfirmUnbindHwid(monitorData.device.hwid_hash)}
                  className="inline-flex items-center gap-1.5 px-4 py-2 rounded-lg border border-[#ff4757]/50 bg-[#ff4757]/10 hover:bg-[#ff4757]/20 text-[#ff4757] text-xs font-semibold cursor-pointer"
                >
                  <Unlink className="w-3.5 h-3.5" />
                  <span>Desvincular</span>
                </button>
              )}
            </div>
          </div>
        ) : null}
      </Modal>

      {/* Modal Confirmação Diagnóstico (Opt-in exclusivo ADM) */}
      <Modal
        open={Boolean(confirmDiagTarget)}
        title={
          confirmDiagTarget?.currentlyOn
            ? 'Desligar Captura Automática de Prints?'
            : 'Habilitar Captura Automática de Prints?'
        }
        subtitle={confirmDiagTarget?.label}
        onClose={() => setConfirmDiagTarget(null)}
        maxWidth="max-w-md"
      >
        {confirmDiagTarget && (
          <div className="space-y-4 text-xs">
            <div className="flex items-start gap-3 p-3 bg-[#0a0d14] border border-[#ffd23f]/30 rounded-lg">
              <ShieldAlert className="w-4 h-4 text-[#ffd23f] shrink-0 mt-0.5" />
              <p className="text-[#e6ebff] leading-relaxed">
                {confirmDiagTarget.currentlyOn
                  ? 'Ao desabilitar pelo painel, o app para de enviar prints das corridas imediatamente e o backend recusa novos envios com HTTP 403.'
                  : 'O motorista não controla essa opção. Ao habilitar pelo painel, este aparelho enviará automaticamente os prints e textos crus das ofertas no menu Ofertas para facilitar a identificação e cadastramento de plataformas.'}
              </p>
            </div>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setConfirmDiagTarget(null)}
                className="px-4 py-2 rounded-lg border border-[#232b42] text-xs text-[#8b93b0] cursor-pointer"
              >
                Cancelar
              </button>
              <button
                type="button"
                onClick={() => {
                  const next = !confirmDiagTarget.currentlyOn;
                  updateFlags(
                    confirmDiagTarget.hwidHash,
                    { diagnosticOn: next },
                    `Captura automática ${next ? 'habilitada pelo ADM' : 'desligada'} neste aparelho.`
                  );
                  setConfirmDiagTarget(null);
                }}
                className="px-4 py-2 rounded-lg bg-[#ffd23f] text-[#0a0d14] text-xs font-semibold cursor-pointer"
              >
                Confirmar
              </button>
            </div>
          </div>
        )}
      </Modal>

      {/* Modal Confirmação Apagar Histórico */}
      <Modal
        open={Boolean(confirmClearHistoryHwid)}
        title="Apagar histórico deste aparelho?"
        subtitle="Remove jornadas, corridas e eventos de automação armazenados para este dispositivo"
        onClose={() => setConfirmClearHistoryHwid(null)}
        maxWidth="max-w-md"
      >
        {confirmClearHistoryHwid && (
          <div className="space-y-4 text-xs">
            <p className="text-[#8b93b0] leading-relaxed">
              Esta ação limpa os registros de atividade, corridas e jornadas associados ao motorista deste dispositivo. Os prints em Ofertas permanecem intactos até serem apagados manualmente ou por retenção.
            </p>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setConfirmClearHistoryHwid(null)}
                className="px-4 py-2 rounded-lg border border-[#232b42] text-xs text-[#8b93b0] cursor-pointer"
              >
                Cancelar
              </button>
              <button
                type="button"
                onClick={() => handleClearHistory(confirmClearHistoryHwid)}
                className="inline-flex items-center gap-1.5 px-4 py-2 rounded-lg bg-[#ff4757] text-white text-xs font-semibold cursor-pointer"
              >
                <Trash2 className="w-3.5 h-3.5" />
                <span>Apagar histórico</span>
              </button>
            </div>
          </div>
        )}
      </Modal>

      {/* Modal Confirmação Desvincular */}
      <Modal
        open={Boolean(confirmUnbindHwid)}
        title="Desvincular aparelho da licença?"
        subtitle="Libera o slot de HWID na chave para ativação em outro smartphone"
        onClose={() => setConfirmUnbindHwid(null)}
        maxWidth="max-w-md"
      >
        {confirmUnbindHwid && (
          <div className="space-y-4 text-xs">
            <p className="text-[#8b93b0] leading-relaxed">
              O HWID <span className="font-mono text-[#e6ebff]">{confirmUnbindHwid.slice(0, 16)}…</span> será removido dos dispositivos vinculados às licenças associadas e perderá acesso imediato no próximo heartbeat.
            </p>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setConfirmUnbindHwid(null)}
                className="px-4 py-2 rounded-lg border border-[#232b42] text-xs text-[#8b93b0] cursor-pointer"
              >
                Cancelar
              </button>
              <button
                type="button"
                onClick={() => handleUnbindDevice(confirmUnbindHwid)}
                className="inline-flex items-center gap-1.5 px-4 py-2 rounded-lg bg-[#ff4757] text-white text-xs font-semibold cursor-pointer"
              >
                <Unlink className="w-3.5 h-3.5" />
                <span>Confirmar Desvínculo</span>
              </button>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
}
