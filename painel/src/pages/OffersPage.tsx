import React, { useCallback, useEffect, useState } from 'react';
import {
  Camera,
  ChevronDown,
  ChevronRight,
  Plus,
  RefreshCw,
  Settings2,
  SlidersHorizontal,
  Trash2,
} from 'lucide-react';
import { apiFetch } from '../lib/api';
import { AdminRole, formatBRL, formatDateTimeRO, formatNumberBR } from '../../shared/rodapro';
import { EmptyState, Modal, StatusLabel } from '../components/ui';
import type { PlatformDraftPrefill } from './PlatformsPage';

interface OfferItem {
  id: string;
  driver_id: string;
  driver_name?: string;
  driver_key_prefix: string | null;
  hwid_hash: string | null;
  device_code: string | null;
  platform_id: string | null;
  platform_name: string | null;
  package_name: string | null;
  platform_registered?: boolean;
  fare_cents: number;
  pickup_km: number | null;
  drop_km: number | null;
  eta_min: number | null;
  pickup_address: string | null;
  drop_address: string | null;
  raw_text: string | null;
  card_bounds: string | null;
  image_path: string | null;
  calc: string | null;
  captured_at: string;
}

interface OfferDeviceGroup {
  hwidHash: string;
  deviceCode: string;
  count: number;
  offers: OfferItem[];
}

interface OfferDriverGroup {
  driverId: string;
  driverKeyPrefix: string;
  driverName: string;
  count: number;
  lastAt: string;
  devices: string[];
  deviceGroups: OfferDeviceGroup[];
  offers: OfferItem[];
}

interface OffersSummary {
  total: number;
  last24h: number;
  deviceCount: number;
  platformCount: number;
  retentionDays: number;
}

export function OffersPage({
  role,
  onToast,
  initialDeviceFilter,
  onConsumeDeviceFilter,
  onRegisterPlatformFromOffer,
}: {
  role: AdminRole;
  onToast: (type: 'success' | 'error' | 'info' | 'warning', text: string) => void;
  initialDeviceFilter?: string | null;
  onConsumeDeviceFilter?: () => void;
  onRegisterPlatformFromOffer?: (draft: PlatformDraftPrefill) => void;
}) {
  const [summary, setSummary] = useState<OffersSummary>({
    total: 0,
    last24h: 0,
    deviceCount: 0,
    platformCount: 0,
    retentionDays: 7,
  });
  const [groups, setGroups] = useState<OfferDriverGroup[]>([]);
  const [driversList, setDriversList] = useState<Array<{ id: string; full_name: string }>>([]);
  const [platformsList, setPlatformsList] = useState<Array<{ id: string; name: string }>>([]);
  const [expandedDrivers, setExpandedDrivers] = useState<Record<string, boolean>>({});

  // Filtros
  const [searchInput, setSearchInput] = useState(initialDeviceFilter || '');
  const [driverFilter, setDriverFilter] = useState('all');
  const [platformFilter, setPlatformFilter] = useState('all');
  const [limitFilter, setLimitFilter] = useState('500');
  const [appliedFilters, setAppliedFilters] = useState({
    search: initialDeviceFilter || '',
    driverId: 'all',
    platformId: 'all',
    limit: '500',
  });

  // Parâmetros do cálculo
  const [custoPorKm, setCustoPorKm] = useState('1.2');
  const [rkmMin, setRkmMin] = useState('1.8');
  const [rhMin, setRhMin] = useState('25');
  const [savingCalc, setSavingCalc] = useState(false);

  // Retenção & Modais de confirmação
  const [retentionDays, setRetentionDays] = useState(7);
  const [maxPerDevice, setMaxPerDevice] = useState(100);
  const [policyOpen, setPolicyOpen] = useState(false);
  const [selectedOffer, setSelectedOffer] = useState<OfferItem | null>(null);
  const [confirmClearTarget, setConfirmClearTarget] = useState<{
    label: string;
    query: string;
  } | null>(null);
  const [loading, setLoading] = useState(true);

  const canBulkMutate = role !== 'support';

  useEffect(() => {
    if (initialDeviceFilter) {
      setSearchInput(initialDeviceFilter);
      setAppliedFilters((prev) => ({ ...prev, search: initialDeviceFilter }));
      onConsumeDeviceFilter?.();
    }
  }, [initialDeviceFilter, onConsumeDeviceFilter]);

  const loadOffers = useCallback(async () => {
    setLoading(true);
    try {
      const qs = new URLSearchParams();
      if (appliedFilters.search.trim()) qs.set('search', appliedFilters.search.trim());
      if (appliedFilters.driverId !== 'all') qs.set('driverId', appliedFilters.driverId);
      if (appliedFilters.platformId !== 'all') qs.set('platformId', appliedFilters.platformId);
      qs.set('limit', appliedFilters.limit);

      const res = await apiFetch<{
        retentionDays: number;
        maxPerDevice: number;
        calcParams: { custo_por_km: number; rkm_min: number; rh_min: number };
        summary: OffersSummary;
        drivers: Array<{ id: string; full_name: string }>;
        platforms: Array<{ id: string; name: string }>;
        groups: OfferDriverGroup[];
      }>(`/api/admin/offers?${qs.toString()}`);

      setSummary(res.summary);
      setRetentionDays(res.retentionDays);
      setMaxPerDevice(res.maxPerDevice);
      setCustoPorKm(String(res.calcParams.custo_por_km));
      setRkmMin(String(res.calcParams.rkm_min));
      setRhMin(String(res.calcParams.rh_min));
      setDriversList(res.drivers || []);
      setPlatformsList(res.platforms || []);
      setGroups(res.groups || []);
      if (res.groups.length > 0) {
        setExpandedDrivers((prev) => {
          if (Object.keys(prev).length > 0) return prev;
          const init: Record<string, boolean> = {};
          res.groups.forEach((g) => {
            init[g.driverId] = true;
          });
          return init;
        });
      }
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao carregar ofertas.');
    } finally {
      setLoading(false);
    }
  }, [appliedFilters, onToast]);

  useEffect(() => {
    loadOffers();
  }, [loadOffers]);

  async function handleSaveCalcParams(e: React.FormEvent) {
    e.preventDefault();
    setSavingCalc(true);
    try {
      await apiFetch('/api/admin/offers/calc', {
        method: 'POST',
        body: JSON.stringify({
          custo_por_km: Number(String(custoPorKm).replace(',', '.')),
          rkm_min: Number(String(rkmMin).replace(',', '.')),
          rh_min: Number(String(rhMin).replace(',', '.')),
        }),
      });
      onToast('success', 'Parâmetros do cálculo salvos e ofertas recalculadas.');
      loadOffers();
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao salvar cálculo.');
    } finally {
      setSavingCalc(false);
    }
  }

  async function handleSavePolicy(e: React.FormEvent) {
    e.preventDefault();
    try {
      await apiFetch('/api/admin/offers/policy', {
        method: 'POST',
        body: JSON.stringify({ retentionDays, maxPerDevice }),
      });
      onToast('success', 'Política de retenção e limpeza de prints atualizada.');
      setPolicyOpen(false);
      loadOffers();
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Falha ao salvar política.');
    }
  }

  async function handleDeleteOffer(id: string) {
    try {
      await apiFetch(`/api/admin/offers/${id}`, { method: 'DELETE' });
      onToast('info', 'Print removido permanentemente.');
      if (selectedOffer?.id === id) setSelectedOffer(null);
      loadOffers();
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao excluir print.');
    }
  }

  async function handleBulkClear() {
    if (!confirmClearTarget) return;
    try {
      const res = await apiFetch<{ deletedCount: number }>(
        `/api/admin/offers?${confirmClearTarget.query}`,
        { method: 'DELETE' }
      );
      onToast('info', `${res.deletedCount} oferta(s) removida(s).`);
      setConfirmClearTarget(null);
      loadOffers();
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao apagar ofertas.');
    }
  }

  function triggerRegisterPlatform(o: OfferItem) {
    if (!onRegisterPlatformFromOffer || !o.package_name) return;
    const cleanName = (o.platform_name || '')
      .replace(/\(não cadastrada\)/gi, '')
      .trim();
    const parts = o.package_name
      .split('.')
      .map((s) => s.toLowerCase())
      .filter((s) => !['com', 'br', 'app', 'driver', 'taxi', 'prestador'].includes(s));
    const slug = (parts[parts.length - 1] || 'nova-plataforma').replace(/[^a-z0-9-_]/g, '');
    onRegisterPlatformFromOffer({
      id: slug,
      name: cleanName || slug.charAt(0).toUpperCase() + slug.slice(1),
      packageName: o.package_name,
      keywords: Array.from(new Set([slug, ...parts.filter((p) => p.length >= 3)])).join('|'),
      notes: `Identificada via captura do app (${o.device_code || o.hwid_hash?.slice(0, 10) || ''})`,
    });
  }

  function renderOfferCard(o: OfferItem) {
    let calc: {
      veredito: 'aceitar' | 'atenção' | 'recusar';
      rkm: number;
      rh: number;
      liquido: number;
      tempo_label: string;
    } | null = null;
    try {
      calc = o.calc ? JSON.parse(o.calc) : null;
    } catch {
      calc = null;
    }

    const unregistered = Boolean(o.package_name) && o.platform_registered === false;

    return (
      <div
        key={o.id}
        className={`bg-[#0a0d14] border rounded-xl overflow-hidden flex flex-col ${
          unregistered ? 'border-[#ffd23f]/60' : 'border-[#232b42]'
        }`}
      >
        <div className="relative bg-[#0f1422] aspect-[4/3] w-full overflow-hidden group">
          <button
            type="button"
            onClick={() => setSelectedOffer(o)}
            className="w-full h-full block cursor-pointer"
          >
            {o.image_path ? (
              <img
                src={`/api/admin/offers/${o.id}/image`}
                alt={`Print ${o.platform_name || 'oferta'}`}
                referrerPolicy="no-referrer"
                className="w-full h-full object-cover group-hover:scale-[1.03] transition-transform"
              />
            ) : (
              <div className="w-full h-full flex flex-col items-center justify-center text-[#8b93b0] text-xs gap-1">
                <Camera className="w-5 h-5" />
                <span>Sem imagem</span>
              </div>
            )}
          </button>
          <button
            type="button"
            onClick={() => handleDeleteOffer(o.id)}
            className="absolute top-2 right-2 p-1.5 rounded bg-[#0a0d14]/85 border border-[#ff4757]/40 text-[#ff4757] hover:bg-[#ff4757] hover:text-white cursor-pointer transition-colors"
            title="Apagar print"
          >
            <Trash2 className="w-3 h-3" />
          </button>
        </div>

        <div className="p-3 space-y-1.5 flex-1 flex flex-col justify-between text-xs">
          <div className="space-y-1">
            <div className="flex items-center justify-between gap-1.5">
              <span className="text-[11px] font-medium text-[#4a9eff] truncate">
                {o.platform_name || o.package_name || 'Plataforma'}
              </span>
              {calc && (
                <StatusLabel
                  tone={
                    calc.veredito === 'aceitar'
                      ? 'green'
                      : calc.veredito === 'atenção'
                      ? 'amber'
                      : 'red'
                  }
                  label={calc.veredito === 'aceitar' ? 'Aceitar' : calc.veredito === 'atenção' ? 'Atenção' : 'Recusar'}
                />
              )}
            </div>

            <p className="text-base font-bold font-mono tabular-nums text-[#25D366]">
              {formatBRL((o.fare_cents || 0) / 100)}
            </p>

            <p className="text-[11px] font-mono tabular-nums text-[#e6ebff]">
              Coleta {formatNumberBR(o.pickup_km ?? 0, 1)} km · Corrida{' '}
              {formatNumberBR(o.drop_km ?? 0, 1)} km · {calc?.tempo_label || `${o.eta_min || 0} min`}
            </p>

            <p className="text-[11px] text-[#8b93b0] line-clamp-2 leading-snug">
              {o.pickup_address || 'Origem não informada'}
            </p>
            {o.drop_address && (
              <p className="text-[11px] text-[#8b93b0] line-clamp-2 leading-snug">
                {o.drop_address}
              </p>
            )}
          </div>

          <div className="pt-2 border-t border-[#232b42] space-y-2">
            {calc && (
              <p className="text-[11px] font-mono tabular-nums text-[#e6ebff]">
                R$/km <span className="font-semibold">{formatNumberBR(calc.rkm)}</span> · R$/h{' '}
                <span className="font-semibold">{Math.round(calc.rh)}</span> · Líquido{' '}
                <span className="text-[#25D366] font-semibold">{formatNumberBR(calc.liquido)}</span>
              </p>
            )}
            <p className="text-[10px] font-mono tabular-nums text-[#8b93b0]">
              {formatDateTimeRO(o.captured_at)}
            </p>

            {unregistered && onRegisterPlatformFromOffer && (
              <button
                type="button"
                onClick={() => triggerRegisterPlatform(o)}
                className="w-full inline-flex items-center justify-center gap-1 px-2.5 py-1.5 rounded-lg bg-[#ffd23f] text-[#0a0d14] text-[11px] font-semibold cursor-pointer"
              >
                <Plus className="w-3 h-3" />
                <span>Cadastrar Plataforma</span>
              </button>
            )}
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-4">
      {/* Header */}
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="text-lg font-bold text-[#e6ebff] font-display">Ofertas</h2>
          <p className="text-xs text-[#8b93b0] mt-0.5">
            Prints capturados pelos aparelhos, agrupados por motorista e por dispositivo (captura habilitada somente pelo ADM)
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={loadOffers}
            className="inline-flex items-center gap-1.5 px-3 py-2 rounded-lg border border-[#232b42] bg-[#141a2a] hover:border-[#4a9eff] text-xs font-medium text-[#e6ebff] cursor-pointer"
          >
            <RefreshCw className="w-3.5 h-3.5" />
            <span>Atualizar</span>
          </button>
          <button
            type="button"
            onClick={() => setPolicyOpen(true)}
            className="inline-flex items-center gap-1.5 px-3 py-2 rounded-lg border border-[#232b42] bg-[#141a2a] hover:border-[#4a9eff] text-xs font-medium text-[#e6ebff] cursor-pointer"
          >
            <SlidersHorizontal className="w-3.5 h-3.5" />
            <span>Retenção</span>
          </button>
          {canBulkMutate && (
            <button
              type="button"
              onClick={() =>
                setConfirmClearTarget({
                  label: 'todas as ofertas capturadas',
                  query: 'scope=all',
                })
              }
              className="px-3 py-2 rounded-lg border border-[#ff4757]/50 bg-[#ff4757]/10 hover:bg-[#ff4757]/20 text-xs font-semibold text-[#ff4757] cursor-pointer"
            >
              Zerar ofertas
            </button>
          )}
        </div>
      </div>

      {/* Summary Strip */}
      <div className="bg-[#141a2a] border border-[#232b42] rounded-xl px-6 py-4 grid grid-cols-2 sm:grid-cols-5 gap-4">
        <div className="sm:border-r border-[#232b42] pr-4">
          <p className="text-lg font-bold font-mono tabular-nums text-[#e6ebff]">{summary.total}</p>
          <p className="text-[11px] text-[#8b93b0] mt-0.5">Total</p>
        </div>
        <div className="sm:border-r border-[#232b42] pr-4">
          <p className="text-lg font-bold font-mono tabular-nums text-[#25D366]">{summary.last24h}</p>
          <p className="text-[11px] text-[#8b93b0] mt-0.5">Últimas 24h</p>
        </div>
        <div className="sm:border-r border-[#232b42] pr-4">
          <p className="text-lg font-bold font-mono tabular-nums text-[#e6ebff]">
            {summary.deviceCount}
          </p>
          <p className="text-[11px] text-[#8b93b0] mt-0.5">Dispositivos</p>
        </div>
        <div className="sm:border-r border-[#232b42] pr-4">
          <p className="text-lg font-bold font-mono tabular-nums text-[#e6ebff]">
            {summary.platformCount}
          </p>
          <p className="text-[11px] text-[#8b93b0] mt-0.5">Plataformas</p>
        </div>
        <div>
          <p className="text-lg font-bold font-mono tabular-nums text-[#e6ebff]">
            {summary.retentionDays} dias
          </p>
          <p className="text-[11px] text-[#8b93b0] mt-0.5">Retenção</p>
        </div>
      </div>

      {/* Parâmetros do Cálculo */}
      <form
        onSubmit={handleSaveCalcParams}
        className="bg-[#141a2a] border border-[#232b42] rounded-xl px-5 py-3.5 flex flex-wrap items-end justify-between gap-4"
      >
        <div className="flex items-start gap-2.5">
          <Settings2 className="w-4 h-4 text-[#8b93b0] mt-0.5 shrink-0" />
          <div>
            <p className="text-xs font-semibold text-[#e6ebff]">Parâmetros do cálculo</p>
            <p className="text-[11px] text-[#8b93b0]">
              Estes valores definem o lucro, o veredito e valem também para o overlay do app.
            </p>
          </div>
        </div>

        <div className="flex flex-wrap items-end gap-3">
          <div>
            <label className="block text-[10px] uppercase tracking-wider text-[#8b93b0] mb-1">
              Custo por km (R$)
            </label>
            <input
              type="text"
              value={custoPorKm}
              onChange={(e) => setCustoPorKm(e.target.value)}
              className="w-28 bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-1.5 text-xs font-mono text-[#e6ebff]"
            />
          </div>
          <div>
            <label className="block text-[10px] uppercase tracking-wider text-[#8b93b0] mb-1">
              R$/km mínimo
            </label>
            <input
              type="text"
              value={rkmMin}
              onChange={(e) => setRkmMin(e.target.value)}
              className="w-28 bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-1.5 text-xs font-mono text-[#e6ebff]"
            />
          </div>
          <div>
            <label className="block text-[10px] uppercase tracking-wider text-[#8b93b0] mb-1">
              R$/h mínimo
            </label>
            <input
              type="text"
              value={rhMin}
              onChange={(e) => setRhMin(e.target.value)}
              className="w-28 bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-1.5 text-xs font-mono text-[#e6ebff]"
            />
          </div>
          {canBulkMutate && (
            <button
              type="submit"
              disabled={savingCalc}
              className="px-4 py-2 rounded-lg bg-[#6366f1] hover:bg-[#5558e6] text-white text-xs font-semibold cursor-pointer disabled:opacity-60"
            >
              {savingCalc ? 'Salvando...' : 'Salvar cálculo'}
            </button>
          )}
        </div>
      </form>

      {/* Filters */}
      <form
        onSubmit={(e) => {
          e.preventDefault();
          setAppliedFilters({
            search: searchInput,
            driverId: driverFilter,
            platformId: platformFilter,
            limit: limitFilter,
          });
        }}
        className="flex flex-wrap items-center gap-2.5"
      >
        <input
          type="text"
          value={searchInput}
          onChange={(e) => setSearchInput(e.target.value)}
          placeholder="Dispositivo (hash) ou código"
          className="flex-1 min-w-[210px] bg-[#141a2a] border border-[#232b42] rounded-lg px-3.5 py-2 text-xs text-[#e6ebff] placeholder:text-[#8b93b0]/70"
        />
        <select
          value={driverFilter}
          onChange={(e) => setDriverFilter(e.target.value)}
          className="bg-[#141a2a] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
        >
          <option value="all">Todos os motoristas</option>
          {driversList.map((d) => (
            <option key={d.id} value={d.id}>
              {d.full_name}
            </option>
          ))}
        </select>
        <select
          value={platformFilter}
          onChange={(e) => setPlatformFilter(e.target.value)}
          className="bg-[#141a2a] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
        >
          <option value="all">Todas as plataformas</option>
          {platformsList.map((p) => (
            <option key={p.id} value={p.id}>
              {p.name}
            </option>
          ))}
          <option value="desconhecida">Não cadastradas</option>
        </select>
        <select
          value={limitFilter}
          onChange={(e) => setLimitFilter(e.target.value)}
          className="bg-[#141a2a] border border-[#232b42] rounded-lg px-3 py-2 text-xs font-mono text-[#e6ebff]"
        >
          <option value="100">100</option>
          <option value="250">250</option>
          <option value="500">500</option>
        </select>
        <button
          type="submit"
          className="px-4 py-2 rounded-lg bg-[#6366f1] hover:bg-[#5558e6] text-white text-xs font-semibold cursor-pointer"
        >
          Aplicar
        </button>
      </form>

      {/* Grouped Results */}
      {loading ? (
        <div className="bg-[#141a2a] border border-[#232b42] rounded-xl p-10 text-center text-xs text-[#8b93b0]">
          Carregando prints capturados...
        </div>
      ) : groups.length === 0 ? (
        <div className="bg-[#141a2a] border border-[#232b42] rounded-xl">
          <EmptyState
            title="Nenhum print encontrado"
            description="Por padrão de fábrica, a captura automática de prints inicia desligada. Habilite em Dispositivos → Monitorar apenas nos aparelhos que deseja auditar ou cadastrar plataformas."
          />
        </div>
      ) : (
        <div className="space-y-4">
          {groups.map((g) => {
            const isOpen = expandedDrivers[g.driverId] ?? true;
            return (
              <div
                key={g.driverId}
                className="bg-[#141a2a] border border-[#232b42] rounded-xl overflow-hidden"
              >
                <div className="px-5 py-3.5 bg-[#0f1422] border-b border-[#232b42] flex flex-wrap items-center justify-between gap-3">
                  <button
                    type="button"
                    onClick={() =>
                      setExpandedDrivers((prev) => ({ ...prev, [g.driverId]: !isOpen }))
                    }
                    className="flex items-center gap-2.5 text-left cursor-pointer"
                  >
                    {isOpen ? (
                      <ChevronDown className="w-4 h-4 text-[#ffd23f]" />
                    ) : (
                      <ChevronRight className="w-4 h-4 text-[#8b93b0]" />
                    )}
                    <span className="font-mono font-bold text-xs text-[#e6ebff]">
                      {g.driverKeyPrefix}
                    </span>
                    <span className="text-xs text-[#8b93b0]">· {g.driverName}</span>
                    <span className="text-xs font-mono text-[#8b93b0]">
                      · {g.count} oferta(s)
                    </span>
                  </button>

                  {canBulkMutate && (
                    <button
                      type="button"
                      onClick={() =>
                        setConfirmClearTarget({
                          label: `todas as ofertas de ${g.driverName}`,
                          query: `driverId=${encodeURIComponent(g.driverId)}`,
                        })
                      }
                      className="px-3 py-1 rounded-lg border border-[#ff4757]/40 bg-[#ff4757]/10 hover:bg-[#ff4757]/20 text-[11px] font-medium text-[#ff4757] cursor-pointer"
                    >
                      Apagar deste motorista
                    </button>
                  )}
                </div>

                {isOpen && (
                  <div className="p-4 space-y-4">
                    {g.deviceGroups.map((dg) => (
                      <div key={`${dg.hwidHash}-${dg.deviceCode}`} className="space-y-3">
                        <div className="flex flex-wrap items-center justify-between gap-2 pb-2 border-b border-[#232b42]/70">
                          <div className="text-xs">
                            <span className="text-[#8b93b0]">Dispositivo </span>
                            <span className="font-mono font-semibold text-[#e6ebff]">
                              {dg.deviceCode}
                            </span>
                            {dg.hwidHash && (
                              <span className="font-mono text-[#8b93b0]">
                                {' '}
                                ({dg.hwidHash.slice(0, 12)}…)
                              </span>
                            )}
                            <span className="text-[#8b93b0]"> · {dg.count} oferta(s)</span>
                          </div>
                          {canBulkMutate && dg.hwidHash && (
                            <button
                              type="button"
                              onClick={() =>
                                setConfirmClearTarget({
                                  label: `as ofertas do dispositivo ${dg.deviceCode}`,
                                  query: `hwidHash=${encodeURIComponent(dg.hwidHash)}`,
                                })
                              }
                              className="px-2.5 py-1 rounded border border-[#ff4757]/40 bg-[#ff4757]/10 hover:bg-[#ff4757]/20 text-[11px] text-[#ff4757] cursor-pointer"
                            >
                              Apagar deste aparelho
                            </button>
                          )}
                        </div>

                        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-6 gap-3">
                          {dg.offers.map((o) => renderOfferCard(o))}
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}

      {/* Modal Inspeção Detalhada do Print */}
      <Modal
        open={Boolean(selectedOffer)}
        title={`Inspeção da Oferta — ${selectedOffer?.platform_name || ''}`}
        subtitle={
          selectedOffer
            ? `${selectedOffer.device_code || 'Device'} · ${formatDateTimeRO(selectedOffer.captured_at)}`
            : ''
        }
        onClose={() => setSelectedOffer(null)}
        maxWidth="max-w-3xl"
      >
        {selectedOffer && (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-5 text-xs">
            <div className="bg-[#0a0d14] border border-[#232b42] rounded-lg overflow-hidden">
              {selectedOffer.image_path ? (
                <img
                  src={`/api/admin/offers/${selectedOffer.id}/image`}
                  alt="Print da oferta"
                  referrerPolicy="no-referrer"
                  className="w-full h-auto"
                />
              ) : (
                <div className="p-10 text-center text-[#8b93b0]">Sem imagem</div>
              )}
            </div>

            <div className="space-y-3">
              <div>
                <p className="text-[#8b93b0]">Valor & Distância</p>
                <p className="text-base font-bold font-mono text-[#ffd23f]">
                  {formatBRL((selectedOffer.fare_cents || 0) / 100)} · Coleta{' '}
                  {selectedOffer.pickup_km ?? 0} km · Corrida {selectedOffer.drop_km ?? 0} km
                </p>
              </div>
              <div>
                <p className="text-[#8b93b0]">Android Package</p>
                <p className="font-mono text-[#4a9eff] mt-0.5">
                  {selectedOffer.package_name || '—'}
                </p>
              </div>
              <div>
                <p className="text-[#8b93b0]">Origem / Destino</p>
                <p className="text-[#e6ebff] mt-0.5">{selectedOffer.pickup_address || '—'}</p>
                <p className="text-[#e6ebff] mt-0.5">{selectedOffer.drop_address || '—'}</p>
              </div>
              <div>
                <p className="text-[#8b93b0]">Card Bounds</p>
                <p className="font-mono text-[#4a9eff] mt-0.5">
                  {selectedOffer.card_bounds || '—'}
                </p>
              </div>
              <div>
                <p className="text-[#8b93b0]">Texto Cru (AccessibilityService)</p>
                <pre className="mt-1 p-2.5 bg-[#0a0d14] border border-[#232b42] rounded text-[11px] font-mono text-[#e6ebff] whitespace-pre-wrap break-words">
                  {selectedOffer.raw_text || '—'}
                </pre>
              </div>
              {selectedOffer.package_name &&
                selectedOffer.platform_registered === false &&
                onRegisterPlatformFromOffer && (
                  <button
                    type="button"
                    onClick={() => {
                      const o = selectedOffer;
                      setSelectedOffer(null);
                      triggerRegisterPlatform(o);
                    }}
                    className="w-full inline-flex items-center justify-center gap-1.5 px-4 py-2 rounded-lg bg-[#ffd23f] text-[#0a0d14] text-xs font-semibold cursor-pointer"
                  >
                    <Plus className="w-3.5 h-3.5" />
                    <span>Cadastrar Plataforma com estes Dados</span>
                  </button>
                )}
            </div>
          </div>
        )}
      </Modal>

      {/* Modal Retenção */}
      <Modal
        open={policyOpen}
        title="Política de Retenção de Prints"
        subtitle="Limpeza automática por anel deslizante e janela de dias (LGPD)"
        onClose={() => setPolicyOpen(false)}
        maxWidth="max-w-md"
      >
        <form onSubmit={handleSavePolicy} className="space-y-4">
          <div>
            <label className="block text-xs text-[#8b93b0] mb-1">Retenção em dias (padrão 7)</label>
            <input
              type="number"
              min={1}
              max={365}
              value={retentionDays}
              onChange={(e) => setRetentionDays(Number(e.target.value))}
              className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs font-mono text-[#e6ebff]"
            />
          </div>
          <div>
            <label className="block text-xs text-[#8b93b0] mb-1">
              Teto máximo por dispositivo (padrão 100)
            </label>
            <input
              type="number"
              min={5}
              max={1000}
              value={maxPerDevice}
              onChange={(e) => setMaxPerDevice(Number(e.target.value))}
              className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs font-mono text-[#e6ebff]"
            />
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setPolicyOpen(false)}
              className="px-4 py-2 rounded-lg border border-[#232b42] text-xs text-[#8b93b0] cursor-pointer"
            >
              Cancelar
            </button>
            <button
              type="submit"
              className="px-4 py-2 rounded-lg bg-[#ffd23f] text-[#0a0d14] text-xs font-semibold cursor-pointer"
            >
              Aplicar Política
            </button>
          </div>
        </form>
      </Modal>

      {/* Modal Confirmação Limpeza em Lote */}
      <Modal
        open={Boolean(confirmClearTarget)}
        title="Confirmar limpeza de ofertas?"
        subtitle={confirmClearTarget ? `Excluir ${confirmClearTarget.label}` : ''}
        onClose={() => setConfirmClearTarget(null)}
        maxWidth="max-w-md"
      >
        {confirmClearTarget && (
          <div className="space-y-4 text-xs">
            <p className="text-[#8b93b0] leading-relaxed">
              Os registros e arquivos de print selecionados serão removidos permanentemente do servidor.
            </p>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setConfirmClearTarget(null)}
                className="px-4 py-2 rounded-lg border border-[#232b42] text-xs text-[#8b93b0] cursor-pointer"
              >
                Cancelar
              </button>
              <button
                type="button"
                onClick={handleBulkClear}
                className="inline-flex items-center gap-1.5 px-4 py-2 rounded-lg bg-[#ff4757] text-white text-xs font-semibold cursor-pointer"
              >
                <Trash2 className="w-3.5 h-3.5" />
                <span>Confirmar Exclusão</span>
              </button>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
}
