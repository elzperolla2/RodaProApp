import React, { useEffect, useState } from 'react';
import { RefreshCw } from 'lucide-react';
import { apiFetch } from '../lib/api';
import { formatBRL, formatDateTimeRO, formatNumberBR } from '../../shared/rodapro';
import { SvgBarChart, SvgLineChart } from '../components/ui';

interface StatsData {
  total: number;
  unused: number;
  active: number;
  expired: number;
  revoked: number;
  devices: number;
  online: number;
  platforms: number;
  drivers: number;
  activeDrivers: number;
  expiringSoon: number;
  offersToday: number;
}

interface OverviewData {
  series: Array<{
    day: string;
    rides: number;
    active_drivers: number;
    gross_brl: number;
    net_brl: number;
  }>;
  licenseRevenueSeries: Array<{ day: string; revenue: number }>;
  totals: {
    totalRides: number;
    totalGross: number;
    totalKm: number;
    totalLicenseRevenue: number;
  };
  recentLogs: Array<{
    id: string;
    actor_name: string;
    actor_role: string;
    action: string;
    flag: string | null;
    ts: number;
    created_at: string;
  }>;
}

export function DashboardPage({
  onToast,
}: {
  onToast: (type: 'success' | 'error' | 'info', text: string) => void;
}) {
  const [stats, setStats] = useState<StatsData | null>(null);
  const [overview, setOverview] = useState<OverviewData | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  async function loadData() {
    setLoading(true);
    setError(null);
    try {
      const [s, o] = await Promise.all([
        apiFetch<StatsData>('/api/admin/stats'),
        apiFetch<OverviewData>('/api/admin/overview'),
      ]);
      setStats(s);
      setOverview(o);
    } catch (err) {
      const message = err instanceof Error ? err.message : 'Erro ao carregar visão geral.';
      setError(message);
      onToast('error', message);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    loadData();
  }, []);

  const kpis = [
    {
      label: 'Motoristas Cadastrados',
      value: stats ? String(stats.drivers) : '—',
      sub: stats ? `${stats.activeDrivers} ativos` : loading ? 'Carregando...' : 'Falha ao carregar',
      tone: 'text-[#e6ebff]',
    },
    {
      label: 'Dispositivos Online Agora',
      value: stats ? String(stats.online) : '—',
      sub: stats ? `${stats.devices} vinculados` : loading ? 'Carregando...' : 'Falha ao carregar',
      tone: 'text-[#25D366]',
    },
    {
      label: 'Licenças Ativas',
      value: stats ? String(stats.active) : '—',
      sub: stats
        ? `${stats.expiringSoon} expiram em 7d · ${stats.unused} disponíveis`
        : loading
          ? 'Carregando...'
          : 'Falha ao carregar',
      tone: 'text-[#ffd23f]',
    },
    {
      label: 'Prints Capturados Hoje',
      value: stats ? String(stats.offersToday) : '—',
      sub: stats ? `${stats.platforms} plataformas ativas` : loading ? 'Carregando...' : 'Falha ao carregar',
      tone: 'text-[#4a9eff]',
    },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="text-lg font-bold text-[#e6ebff] font-display">
            Centro de Operações RodaNorte
          </h2>
          <p className="text-xs text-[#8b93b0] mt-0.5">
            Visão consolidada da frota em Ji-Paraná/RO, licenciamento e sincronização em tempo real
          </p>
        </div>
        <button
          type="button"
          onClick={loadData}
          disabled={loading}
          className="inline-flex items-center gap-2 px-3.5 py-2 rounded-lg border border-[#232b42] bg-[#141a2a] hover:border-[#4a9eff]/60 text-xs font-medium text-[#e6ebff] transition-colors cursor-pointer"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
          <span>Atualizar</span>
        </button>
      </div>

      {error && (
        <div
          role="alert"
          className="rounded-xl border border-[#ff4757]/50 bg-[#ff4757]/10 px-4 py-3 text-xs text-[#e6ebff]"
        >
          <p className="font-semibold text-[#ff4757]">Não foi possível carregar a visão geral.</p>
          <p className="mt-1 text-[#8b93b0]">{error}</p>
          <p className="mt-1 text-[#8b93b0]">
            {stats || overview
              ? 'Os dados exibidos podem estar desatualizados.'
              : 'Nenhum indicador é exibido até a próxima tentativa.'}
          </p>
          <button
            type="button"
            onClick={loadData}
            className="mt-2 px-3 py-1.5 rounded-lg border border-[#ff4757]/60 text-[#ff4757] font-semibold cursor-pointer"
          >
            Tentar novamente
          </button>
        </div>
      )}

      {/* KPI Strip */}
      <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
        {kpis.map((k) => (
          <div
            key={k.label}
            className="bg-[#141a2a] border border-[#232b42] rounded-xl p-5"
          >
            <p className="text-xs text-[#8b93b0] font-medium">{k.label}</p>
            <p className={`text-2xl font-bold font-mono tabular-nums mt-2 ${k.tone}`}>
              {k.value}
            </p>
            <p className="text-xs text-[#8b93b0] mt-1.5">{k.sub}</p>
          </div>
        ))}
      </div>

      {/* Charts Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        <div className="bg-[#141a2a] border border-[#232b42] rounded-xl p-5">
          <div className="flex items-center justify-between mb-4">
            <div>
              <h3 className="text-sm font-semibold text-[#e6ebff]">Corridas Sincronizadas / Dia</h3>
              <p className="text-xs text-[#8b93b0]">
                Últimos 14 dias · {overview ? `${overview.totals.totalRides} corridas (${formatNumberBR(overview.totals.totalKm, 1)} km)` : '—'}
              </p>
            </div>
            <span className="text-xs font-mono tabular-nums text-[#4a9eff]">
              {overview ? formatBRL(overview.totals.totalGross) : '—'}
            </span>
          </div>
          <SvgLineChart
            data={(overview?.series || []).map((s) => ({ label: s.day, value: s.rides }))}
            color="#4a9eff"
            valueFormatter={(v) => `${v} corridas`}
          />
        </div>

        <div className="bg-[#141a2a] border border-[#232b42] rounded-xl p-5">
          <div className="flex items-center justify-between mb-4">
            <div>
              <h3 className="text-sm font-semibold text-[#e6ebff]">
                Motoristas Ativos / Dia & Receita de Licenças
              </h3>
              <p className="text-xs text-[#8b93b0]">
                Faturamento acumulado de chaves válidas
              </p>
            </div>
            <span className="text-xs font-mono tabular-nums text-[#25D366]">
              {overview ? formatBRL(overview.totals.totalLicenseRevenue) : '—'}
            </span>
          </div>
          <SvgBarChart
            data={(overview?.series || []).map((s) => ({
              label: s.day,
              value: s.active_drivers,
            }))}
            color="#25D366"
            valueFormatter={(v) => `${v} motoristas`}
          />
        </div>
      </div>

      {/* Recent Audit Feed */}
      <div className="bg-[#141a2a] border border-[#232b42] rounded-xl overflow-hidden">
        <div className="px-5 py-4 border-b border-[#232b42] flex items-center justify-between">
          <h3 className="text-sm font-semibold text-[#e6ebff]">Feed de Últimas Ações</h3>
          <span className="text-xs text-[#8b93b0]">Auditoria em tempo real</span>
        </div>
        <div className="divide-y divide-[#232b42]">
          {(overview?.recentLogs || []).length === 0 ? (
            <div className="px-5 py-8 text-center text-xs text-[#8b93b0]">
              {error && !overview
                ? 'Feed indisponível enquanto a visão geral não carregar.'
                : 'Nenhum evento registrado até o momento.'}
            </div>
          ) : (
            (overview?.recentLogs || []).map((log) => (
              <div
                key={log.id}
                className="px-5 py-3 flex flex-wrap items-center justify-between gap-2 text-xs hover:bg-[#0f1422]/60"
              >
                <div className="flex items-center gap-3 min-w-0">
                  <span className="font-mono text-[#ffd23f] font-medium">{log.action}</span>
                  <span className="text-[#8b93b0]">·</span>
                  <span className="text-[#e6ebff] font-medium truncate">
                    {log.actor_name || 'Sistema'}
                  </span>
                  <span className="text-[#8b93b0]">({log.actor_role || 'system'})</span>
                </div>
                <span className="font-mono tabular-nums text-[#8b93b0]">
                  {formatDateTimeRO(log.created_at)}
                </span>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
}
