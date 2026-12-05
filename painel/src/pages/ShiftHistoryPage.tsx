import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  CalendarDays,
  ChevronLeft,
  ChevronRight,
  Copy,
  Download,
  FileJson,
  RefreshCw,
  Users,
} from 'lucide-react';
import { ApiError, apiFetch } from '../lib/api';

interface ShiftSummary {
  shift_id: string;
  journey_local_id: number;
  driver_id: string;
  driver_username: string | null;
  driver_full_name: string | null;
  started_at: string;
  ended_at: string | null;
  status: string;
  start_odometer: number | null;
  end_odometer: number | null;
  journey_distance_km: number;
  rides_count: number;
  gross_amount: number;
  platform_fee: number;
  net_amount: number;
  estimated_cost: number;
  net_profit: number;
  rides_distance_km: number;
  rides_duration_min: number;
  auto_accepted: number;
}

interface ShiftRide {
  id: string;
  local_id: number | null;
  platform: string | null;
  gross_amount: number | null;
  platform_fee: number | null;
  net_amount: number | null;
  distance_km: number | null;
  duration_min: number | null;
  pickup_dist_km: number | null;
  origin_text: string | null;
  destination_text: string | null;
  origin_neighborhood: string | null;
  destination_neighborhood: string | null;
  destination_risk: string | null;
  quality_rating: string | null;
  auto_accepted: number | null;
  status: string | null;
  estimated_cost: number | null;
  net_profit: number | null;
  notes: string | null;
  capture_source: string | null;
  ride_state: string | null;
  captured_at: string | null;
}

interface DriverOption {
  id: string;
  username: string;
  full_name: string;
}

function money(value: number | null | undefined): string {
  return (value ?? 0).toFixed(2).replace('.', ',');
}

function num(value: number | null | undefined, digits = 1): string {
  return (value ?? 0).toFixed(digits).replace('.', ',');
}

function fmtDateTime(iso: string | null | undefined): string {
  if (!iso) return '-';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${pad(d.getDate())}/${pad(d.getMonth() + 1)} ${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

function durationLabel(minutes: number): string {
  const total = Math.max(0, Math.round(minutes));
  const h = Math.floor(total / 60);
  const m = total % 60;
  return h > 0 ? `${h}h ${String(m).padStart(2, '0')}min` : `${m}min`;
}

function perHour(summary: ShiftSummary): number {
  if (!summary.started_at || !summary.ended_at) return 0;
  const start = new Date(summary.started_at).getTime();
  const end = new Date(summary.ended_at).getTime();
  const hours = (end - start) / 3_600_000;
  return hours > 0 ? summary.net_amount / hours : 0;
}

export function ShiftHistoryPage({
  onToast,
}: {
  onToast: (type: 'success' | 'error' | 'info', text: string) => void;
}) {
  const today = useMemo(() => new Date(), []);
  const [year, setYear] = useState(today.getFullYear());
  const [month, setMonth] = useState(today.getMonth() + 1);
  const [driverId, setDriverId] = useState('');
  const [drivers, setDrivers] = useState<DriverOption[]>([]);
  const [shifts, setShifts] = useState<ShiftSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [selected, setSelected] = useState<ShiftSummary | null>(null);
  const [rides, setRides] = useState<ShiftRide[]>([]);
  const [detailLoading, setDetailLoading] = useState(false);

  const query = useMemo(() => {
    const params = new URLSearchParams({ year: String(year), month: String(month) });
    if (driverId) params.set('driverId', driverId);
    return params.toString();
  }, [year, month, driverId]);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const res = await apiFetch<{ items: ShiftSummary[] }>(`/api/admin/shift-history?${query}`);
      setShifts(res.items || []);
    } catch (err) {
      onToast('error', err instanceof ApiError ? err.message : 'Erro ao carregar o histórico de turnos.');
    } finally {
      setLoading(false);
    }
  }, [onToast, query]);

  useEffect(() => {
    load();
  }, [load]);

  useEffect(() => {
    let cancelled = false;
    apiFetch<{ items: DriverOption[] }>('/api/admin/drivers?page=1&pageSize=500')
      .then((res) => {
        if (!cancelled) setDrivers(res.items || []);
      })
      .catch(() => {
        if (!cancelled) setDrivers([]);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  const totals = useMemo(() => {
    return shifts.reduce(
      (acc, shift) => {
        acc.shifts += 1;
        acc.rides += shift.rides_count;
        acc.gross += shift.gross_amount;
        acc.net += shift.net_amount;
        acc.cost += shift.estimated_cost;
        acc.profit += shift.net_profit;
        acc.km += shift.journey_distance_km;
        acc.minutes += shift.rides_duration_min;
        acc.auto += shift.auto_accepted;
        return acc;
      },
      {
        shifts: 0,
        rides: 0,
        gross: 0,
        net: 0,
        cost: 0,
        profit: 0,
        km: 0,
        minutes: 0,
        auto: 0,
      }
    );
  }, [shifts]);

  const monthLabel = useMemo(() => {
    const label = new Date(year, month - 1, 1).toLocaleDateString('pt-BR', {
      month: 'long',
      year: 'numeric',
    });
    return label.charAt(0).toUpperCase() + label.slice(1);
  }, [year, month]);

  function changeMonth(delta: number) {
    const next = new Date(year, month - 1 + delta, 1);
    setYear(next.getFullYear());
    setMonth(next.getMonth() + 1);
    setSelected(null);
    setRides([]);
  }

  async function openShift(shift: ShiftSummary) {
    setSelected(shift);
    setDetailLoading(true);
    setRides([]);
    try {
      const res = await apiFetch<{ rides: ShiftRide[] }>(`/api/admin/shift-history/${shift.shift_id}`);
      setRides(res.rides || []);
    } catch (err) {
      onToast('error', err instanceof ApiError ? err.message : 'Erro ao carregar as corridas do turno.');
    } finally {
      setDetailLoading(false);
    }
  }

  async function copyAiBase() {
    try {
      const archive = await apiFetch<Record<string, unknown>>(
        `/api/admin/shift-history/export?${query}&format=json`
      );
      await navigator.clipboard.writeText(JSON.stringify(archive, null, 2));
      onToast('success', 'Histórico do mês copiado em JSON para a IA.');
    } catch {
      onToast('error', 'Não foi possível copiar o histórico.');
    }
  }

  const exportBase = `/api/admin/shift-history/export?${query}`;

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 className="text-lg font-semibold text-[#e6ebff] flex items-center gap-2">
            <CalendarDays className="w-5 h-5 text-[#ffd23f]" />
            Histórico de Turnos
          </h2>
          <p className="text-xs text-[#8b93b0]">
            Cada fechamento de turno vira um arquivo com as corridas aceitas, totais, km, custos e
            lucro. Consulte por mês e exporte para a IA.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={load}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-[#232b42] hover:border-[#ffd23f]/50 text-xs font-medium text-[#e6ebff] hover:text-[#ffd23f] cursor-pointer"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            Atualizar
          </button>
          <button
            type="button"
            onClick={copyAiBase}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-[#232b42] hover:border-[#25D366]/60 text-xs font-medium text-[#e6ebff] hover:text-[#25D366] cursor-pointer"
          >
            <Copy className="w-3.5 h-3.5" />
            Copiar IA
          </button>
          <a
            href={`${exportBase}&format=csv`}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-[#232b42] hover:border-[#4a9eff]/60 text-xs font-medium text-[#e6ebff] hover:text-[#4a9eff]"
          >
            <Download className="w-3.5 h-3.5" />
            CSV / Excel
          </a>
          <a
            href={`${exportBase}&format=json`}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-[#232b42] hover:border-[#c084fc]/60 text-xs font-medium text-[#e6ebff] hover:text-[#c084fc]"
          >
            <FileJson className="w-3.5 h-3.5" />
            JSON / IA
          </a>
        </div>
      </div>

      <div className="flex flex-wrap items-center gap-2 rounded-xl border border-[#232b42] bg-[#0a0d14] px-3 py-2">
        <button
          type="button"
          onClick={() => changeMonth(-1)}
          className="p-1.5 rounded-lg border border-[#232b42] text-[#8b93b0] hover:text-[#ffd23f] hover:border-[#ffd23f]/50 cursor-pointer"
          aria-label="Mês anterior"
        >
          <ChevronLeft className="w-4 h-4" />
        </button>
        <div className="min-w-[160px] text-center text-sm font-semibold text-[#e6ebff]">
          {monthLabel}
        </div>
        <button
          type="button"
          onClick={() => changeMonth(1)}
          className="p-1.5 rounded-lg border border-[#232b42] text-[#8b93b0] hover:text-[#ffd23f] hover:border-[#ffd23f]/50 cursor-pointer"
          aria-label="Próximo mês"
        >
          <ChevronRight className="w-4 h-4" />
        </button>
        <div className="ml-auto flex items-center gap-2">
          <Users className="w-3.5 h-3.5 text-[#8b93b0]" />
          <select
            value={driverId}
            onChange={(e) => {
              setDriverId(e.target.value);
              setSelected(null);
            }}
            className="rounded-lg bg-[#101625] border border-[#232b42] px-3 py-1.5 text-xs text-[#e6ebff] outline-none focus:border-[#ffd23f]/60 cursor-pointer"
          >
            <option value="">Todos os motoristas</option>
            {drivers.map((driver) => (
              <option key={driver.id} value={driver.id}>
                {driver.full_name || driver.username}
              </option>
            ))}
          </select>
        </div>
      </div>

      <div className="grid grid-cols-2 md:grid-cols-3 xl:grid-cols-6 gap-2">
        {[
          { label: 'Turnos', value: String(totals.shifts) },
          { label: 'Corridas aceitas', value: String(totals.rides) },
          { label: 'Bruto', value: `R$ ${money(totals.gross)}` },
          { label: 'Líquido', value: `R$ ${money(totals.net)}` },
          { label: 'Km', value: `${num(totals.km)} km` },
          {
            label: 'Lucro',
            value: `R$ ${money(totals.profit)}`,
            tone: totals.profit >= 0 ? 'text-[#25D366]' : 'text-[#ff6b81]',
          },
        ].map((card) => (
          <div key={card.label} className="rounded-xl border border-[#232b42] bg-[#0a0d14] px-3 py-2">
            <div className="text-[10px] uppercase tracking-wide text-[#8b93b0]">{card.label}</div>
            <div className={`text-sm font-semibold ${card.tone || 'text-[#e6ebff]'}`}>{card.value}</div>
          </div>
        ))}
      </div>

      <div className="overflow-auto max-h-[52vh] rounded-xl border border-[#232b42] bg-[#0a0d14]">
        <table className="w-full min-w-[1200px] text-[11px]">
          <thead className="sticky top-0 z-10 bg-[#101625] text-[#8b93b0]">
            <tr>
              {[
                'Data',
                'Início',
                'Fim',
                'Motorista',
                'Corridas',
                'Bruto',
                'Taxas',
                'Líquido',
                'Km',
                'R$/km',
                'R$/h',
                'Custo',
                'Lucro',
                'Auto',
                '',
              ].map((h) => (
                <th key={h} className="whitespace-nowrap px-2 py-2 text-left font-semibold">
                  {h}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {loading ? (
              <tr>
                <td colSpan={15} className="px-3 py-8 text-center text-[#8b93b0]">
                  Carregando turnos...
                </td>
              </tr>
            ) : shifts.length === 0 ? (
              <tr>
                <td colSpan={15} className="px-3 py-8 text-center text-[#8b93b0]">
                  Nenhum turno fechado em {monthLabel}. Feche um turno no app para criar o arquivo.
                </td>
              </tr>
            ) : (
              shifts.map((shift) => {
                const km = shift.journey_distance_km || shift.rides_distance_km || 0;
                const perKm = km > 0 ? shift.gross_amount / km : 0;
                const driver = shift.driver_full_name || shift.driver_username || shift.driver_id;
                return (
                  <tr
                    key={shift.shift_id}
                    className={`border-t border-[#1a2135] ${
                      selected?.shift_id === shift.shift_id ? 'bg-[#172038]' : 'hover:bg-[#11182a]'
                    }`}
                  >
                    <td className="whitespace-nowrap px-2 py-2 text-[#e6ebff]">
                      {fmtDateTime(shift.started_at).slice(0, 5)}
                    </td>
                    <td className="whitespace-nowrap px-2 py-2 text-[#8b93b0]">
                      {fmtDateTime(shift.started_at).slice(6)}
                    </td>
                    <td className="whitespace-nowrap px-2 py-2 text-[#8b93b0]">
                      {shift.ended_at ? fmtDateTime(shift.ended_at).slice(6) : 'Aberto'}
                    </td>
                    <td className="max-w-[160px] truncate px-2 py-2 text-[#e6ebff]">{driver}</td>
                    <td className="px-2 py-2 text-[#8b93b0]">{shift.rides_count}</td>
                    <td className="px-2 py-2 text-[#e6ebff]">R$ {money(shift.gross_amount)}</td>
                    <td className="px-2 py-2 text-[#8b93b0]">R$ {money(shift.platform_fee)}</td>
                    <td className="px-2 py-2 text-[#25D366]">R$ {money(shift.net_amount)}</td>
                    <td className="px-2 py-2 text-[#8b93b0]">{num(km)}</td>
                    <td className="px-2 py-2 text-[#8b93b0]">R$ {money(perKm)}</td>
                    <td className="px-2 py-2 text-[#8b93b0]">R$ {money(perHour(shift))}</td>
                    <td className="px-2 py-2 text-[#8b93b0]">R$ {money(shift.estimated_cost)}</td>
                    <td className={`px-2 py-2 font-semibold ${shift.net_profit >= 0 ? 'text-[#25D366]' : 'text-[#ff6b81]'}`}>
                      R$ {money(shift.net_profit)}
                    </td>
                    <td className="px-2 py-2 text-[#8b93b0]">{shift.auto_accepted}</td>
                    <td className="px-2 py-2">
                      <button
                        type="button"
                        onClick={() => openShift(shift)}
                        className="rounded-lg border border-[#232b42] px-2 py-1 text-[10px] text-[#e6ebff] hover:border-[#ffd23f]/50 hover:text-[#ffd23f] cursor-pointer"
                      >
                        Ver corridas
                      </button>
                    </td>
                  </tr>
                );
              })
            )}
          </tbody>
        </table>
      </div>

      {selected && (
        <div className="rounded-xl border border-[#232b42] bg-[#0a0d14] p-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <div className="text-sm font-semibold text-[#e6ebff]">
                Turno de {fmtDateTime(selected.started_at)} •{' '}
                {selected.driver_full_name || selected.driver_username || selected.driver_id}
              </div>
              <div className="text-[11px] text-[#8b93b0]">
                {selected.rides_count} corridas • {num(selected.journey_distance_km)} km •{' '}
                {durationLabel(selected.rides_duration_min)} em corridas
              </div>
            </div>
            <div className="text-right text-xs text-[#8b93b0]">
              Bruto <span className="text-[#e6ebff]">R$ {money(selected.gross_amount)}</span> • Líquido{' '}
              <span className="text-[#25D366]">R$ {money(selected.net_amount)}</span> • Lucro{' '}
              <span className="text-[#25D366]">R$ {money(selected.net_profit)}</span>
            </div>
          </div>

          <div className="mt-3 overflow-auto max-h-[42vh] rounded-lg border border-[#232b42]">
            <table className="w-full min-w-[1500px] text-[11px]">
              <thead className="sticky top-0 bg-[#101625] text-[#8b93b0]">
                <tr>
                  {[
                    'Hora',
                    'Plataforma',
                    'Bruto',
                    'Taxa',
                    'Líquido',
                    'Emb. km',
                    'Viagem km',
                    'Min',
                    'Origem',
                    'Destino',
                    'Bairro emb.',
                    'Bairro dest.',
                    'Risco',
                    'Custo',
                    'Lucro',
                  ].map((h) => (
                    <th key={h} className="whitespace-nowrap px-2 py-2 text-left font-semibold">
                      {h}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {detailLoading ? (
                  <tr>
                    <td colSpan={15} className="px-3 py-6 text-center text-[#8b93b0]">
                      Carregando corridas...
                    </td>
                  </tr>
                ) : rides.length === 0 ? (
                  <tr>
                    <td colSpan={15} className="px-3 py-6 text-center text-[#8b93b0]">
                      Nenhuma corrida aceita neste turno.
                    </td>
                  </tr>
                ) : (
                  rides.map((ride) => (
                    <tr key={ride.id} className="border-t border-[#1a2135]">
                      <td className="whitespace-nowrap px-2 py-1.5 text-[#8b93b0]">
                        {fmtDateTime(ride.captured_at)}
                      </td>
                      <td className="px-2 py-1.5 text-[#e6ebff]">{ride.platform || '-'}</td>
                      <td className="px-2 py-1.5 text-[#e6ebff]">R$ {money(ride.gross_amount)}</td>
                      <td className="px-2 py-1.5 text-[#8b93b0]">R$ {money(ride.platform_fee)}</td>
                      <td className="px-2 py-1.5 text-[#25D366]">R$ {money(ride.net_amount)}</td>
                      <td className="px-2 py-1.5 text-[#8b93b0]">{num(ride.pickup_dist_km)}</td>
                      <td className="px-2 py-1.5 text-[#8b93b0]">{num(ride.distance_km)}</td>
                      <td className="px-2 py-1.5 text-[#8b93b0]">{ride.duration_min ?? 0}</td>
                      <td className="max-w-[200px] truncate px-2 py-1.5 text-[#e6ebff]">
                        {ride.origin_text || '-'}
                      </td>
                      <td className="max-w-[200px] truncate px-2 py-1.5 text-[#e6ebff]">
                        {ride.destination_text || '-'}
                      </td>
                      <td className="px-2 py-1.5 text-[#8b93b0]">{ride.origin_neighborhood || '-'}</td>
                      <td className="px-2 py-1.5 text-[#8b93b0]">
                        {ride.destination_neighborhood || '-'}
                      </td>
                      <td className="px-2 py-1.5 text-[#8b93b0]">{ride.destination_risk || '-'}</td>
                      <td className="px-2 py-1.5 text-[#8b93b0]">R$ {money(ride.estimated_cost)}</td>
                      <td className={`px-2 py-1.5 font-semibold ${(ride.net_profit ?? 0) >= 0 ? 'text-[#25D366]' : 'text-[#ff6b81]'}`}>
                        R$ {money(ride.net_profit)}
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
}
