import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  ArrowLeft,
  CalendarDays,
  ChevronLeft,
  ChevronRight,
  Copy,
  Download,
  FileJson,
  RefreshCw,
  Route,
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

interface DayGroup {
  key: string;
  dateLabel: string;
  weekday: string;
  shifts: ShiftSummary[];
  rides: number;
  gross: number;
  fee: number;
  net: number;
  cost: number;
  profit: number;
  km: number;
  minutes: number;
  auto: number;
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

function fmtTime(iso: string | null | undefined): string {
  if (!iso) return '-';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return '-';
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${pad(d.getHours())}:${pad(d.getMinutes())}`;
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

/** Mesmo recorte do servidor: turno fecha no dia considerando UTC-3. */
function shiftDayKey(iso: string | null): string {
  if (!iso) return '';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return '';
  const adjusted = new Date(d.getTime() - 3 * 3_600_000);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${adjusted.getUTCFullYear()}-${pad(adjusted.getUTCMonth() + 1)}-${pad(adjusted.getUTCDate())}`;
}

function dayKeyLabel(key: string): { dateLabel: string; weekday: string } {
  const [y, m, d] = key.split('-').map(Number);
  const date = new Date(Date.UTC(y, (m || 1) - 1, d || 1, 12, 0, 0));
  const weekday = date.toLocaleDateString('pt-BR', { weekday: 'long', timeZone: 'UTC' });
  return {
    dateLabel: `${String(d).padStart(2, '0')}/${String(m).padStart(2, '0')}/${y}`,
    weekday: weekday.charAt(0).toUpperCase() + weekday.slice(1),
  };
}

function csvEscape(value: unknown): string {
  const text = value == null ? '' : String(value);
  return /[",;\n\r]/.test(text) ? `"${text.replace(/"/g, '""')}"` : text;
}

function downloadText(filename: string, content: string, mime: string) {
  const blob = new Blob([content], { type: mime });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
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
  const [driversLoading, setDriversLoading] = useState(true);
  const [driversError, setDriversError] = useState<string | null>(null);
  const [driversReloadKey, setDriversReloadKey] = useState(0);
  const [shifts, setShifts] = useState<ShiftSummary[]>([]);
  const [loading, setLoading] = useState(false);
  const [selectedDay, setSelectedDay] = useState<string | null>(null);
  const [dayRides, setDayRides] = useState<Record<string, ShiftRide[]>>({});
  const [dayLoading, setDayLoading] = useState(false);
  const dayRequestRef = useRef(0);

  const query = useMemo(() => {
    const params = new URLSearchParams({ year: String(year), month: String(month) });
    if (driverId) params.set('driverId', driverId);
    return params.toString();
  }, [year, month, driverId]);

  const selectedDriver = useMemo(
    () => drivers.find((driver) => driver.id === driverId) || null,
    [drivers, driverId]
  );

  const load = useCallback(async () => {
    if (!driverId) {
      setShifts([]);
      return;
    }
    setLoading(true);
    try {
      const res = await apiFetch<{ items: ShiftSummary[] }>(`/api/admin/shift-history?${query}`);
      setShifts(res.items || []);
    } catch (err) {
      onToast('error', err instanceof ApiError ? err.message : 'Erro ao carregar o histórico de turnos.');
      setShifts([]);
    } finally {
      setLoading(false);
    }
  }, [driverId, onToast, query]);

  useEffect(() => {
    load();
  }, [load]);

  useEffect(() => {
    let cancelled = false;
    setDriversLoading(true);
    setDriversError(null);
    apiFetch<{ items: DriverOption[] }>('/api/admin/drivers?page=1&pageSize=500')
      .then((res) => {
        if (!cancelled) setDrivers(res.items || []);
      })
      .catch((err) => {
        if (cancelled) return;
        const message =
          err instanceof ApiError ? err.message : 'Erro ao carregar a lista de motoristas.';
        setDrivers([]);
        setDriversError(message);
        onToast('error', message);
      })
      .finally(() => {
        if (!cancelled) setDriversLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [driversReloadKey, onToast]);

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
      { shifts: 0, rides: 0, gross: 0, net: 0, cost: 0, profit: 0, km: 0, minutes: 0, auto: 0 }
    );
  }, [shifts]);

  const days = useMemo<DayGroup[]>(() => {
    const map = new Map<string, DayGroup>();
    for (const shift of shifts) {
      const key = shiftDayKey(shift.started_at);
      if (!key) continue;
      const { dateLabel, weekday } = dayKeyLabel(key);
      const group =
        map.get(key) ||
        ({
          key,
          dateLabel,
          weekday,
          shifts: [],
          rides: 0,
          gross: 0,
          fee: 0,
          net: 0,
          cost: 0,
          profit: 0,
          km: 0,
          minutes: 0,
          auto: 0,
        } satisfies DayGroup);
      group.shifts.push(shift);
      group.rides += shift.rides_count;
      group.gross += shift.gross_amount;
      group.fee += shift.platform_fee;
      group.net += shift.net_amount;
      group.cost += shift.estimated_cost;
      group.profit += shift.net_profit;
      group.km += shift.journey_distance_km || shift.rides_distance_km;
      group.minutes += shift.rides_duration_min;
      group.auto += shift.auto_accepted;
      map.set(key, group);
    }
    return Array.from(map.values()).sort((a, b) => (a.key < b.key ? 1 : -1));
  }, [shifts]);

  const activeDay = useMemo(
    () => days.find((day) => day.key === selectedDay) || null,
    [days, selectedDay]
  );

  const monthLabel = useMemo(() => {
    const label = new Date(year, month - 1, 1).toLocaleDateString('pt-BR', {
      month: 'long',
      year: 'numeric',
    });
    return label.charAt(0).toUpperCase() + label.slice(1);
  }, [year, month]);

  function changeMonth(delta: number) {
    const next = new Date(year, month - 1 + delta, 1);
    dayRequestRef.current += 1; // invalida requisições de corridas do dia anterior
    setYear(next.getFullYear());
    setMonth(next.getMonth() + 1);
    setSelectedDay(null);
    setDayRides({});
    setDayLoading(false);
  }

  const openDay = useCallback(
    async (day: DayGroup) => {
      setSelectedDay(day.key);
      setDayLoading(true);
      setDayRides({});
      const requestId = ++dayRequestRef.current;
      try {
        const results = await Promise.all(
          day.shifts.map(async (shift) => {
            const res = await apiFetch<{ rides: ShiftRide[] }>(
              `/api/admin/shift-history/${shift.shift_id}`
            );
            return [shift.shift_id, res.rides || []] as const;
          })
        );
        if (requestId === dayRequestRef.current) {
          setDayRides(Object.fromEntries(results));
        }
      } catch (err) {
        if (requestId === dayRequestRef.current) {
          onToast(
            'error',
            err instanceof ApiError ? err.message : 'Erro ao carregar as corridas do dia.'
          );
        }
      } finally {
        if (requestId === dayRequestRef.current) setDayLoading(false);
      }
    },
    [onToast]
  );

  function buildDayPayload() {
    if (!activeDay) return null;
    const rides = activeDay.shifts.flatMap((shift) => dayRides[shift.shift_id] || []);
    return {
      generatedAt: new Date().toISOString(),
      driver: selectedDriver
        ? { id: selectedDriver.id, name: selectedDriver.full_name || selectedDriver.username }
        : { id: driverId, name: null },
      date: activeDay.key,
      totals: {
        shifts: activeDay.shifts.length,
        rides: rides.length,
        grossBrl: activeDay.gross,
        feesBrl: activeDay.fee,
        netBrl: activeDay.net,
        costBrl: activeDay.cost,
        profitBrl: activeDay.profit,
        km: activeDay.km,
        minutes: activeDay.minutes,
      },
      shifts: activeDay.shifts.map((shift) => ({
        ...shift,
        rides: dayRides[shift.shift_id] || [],
      })),
    };
  }

  async function copyDay() {
    const payload = buildDayPayload();
    if (!payload) return;
    if (dayLoading) {
      onToast('info', 'Aguarde as corridas do dia carregarem.');
      return;
    }
    try {
      await navigator.clipboard.writeText(JSON.stringify(payload, null, 2));
      onToast('success', 'Dia copiado em JSON para a IA.');
    } catch {
      onToast('error', 'Não foi possível copiar o dia.');
    }
  }

  function exportDayCsv() {
    const payload = buildDayPayload();
    if (!payload) return;
    const header = [
      'data', 'turno_id', 'inicio', 'fim', 'plataforma', 'bruto', 'taxa', 'liquido',
      'km', 'minutos', 'embarque_km', 'origem', 'destino', 'bairro_origem',
      'bairro_destino', 'risco', 'auto_aceite', 'custo', 'lucro', 'capturada_em',
    ];
    const lines = [header.join(';')];
    for (const shift of payload.shifts) {
      for (const ride of shift.rides as ShiftRide[]) {
        lines.push(
          [
            payload.date,
            shift.shift_id,
            shift.started_at,
            shift.ended_at,
            ride.platform,
            ride.gross_amount,
            ride.platform_fee,
            ride.net_amount,
            ride.distance_km,
            ride.duration_min,
            ride.pickup_dist_km,
            ride.origin_text,
            ride.destination_text,
            ride.origin_neighborhood,
            ride.destination_neighborhood,
            ride.destination_risk,
            ride.auto_accepted,
            ride.estimated_cost,
            ride.net_profit,
            ride.captured_at,
          ]
            .map(csvEscape)
            .join(';')
        );
      }
    }
    downloadText(
      `rodanorte-${payload.date}${driverId ? `-${driverId.slice(0, 8)}` : ''}.csv`,
      `\uFEFF${lines.join('\n')}`,
      'text/csv;charset=utf-8'
    );
  }

  async function copyAiBase() {
    if (!driverId) {
      onToast('info', 'Escolha um motorista para exportar o mês.');
      return;
    }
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

  const toolbar = (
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
      <div className="ml-auto flex flex-wrap items-center gap-2">
        <Users className="w-3.5 h-3.5 text-[#8b93b0]" />
        <select
          value={driverId}
          onChange={(e) => {
            dayRequestRef.current += 1;
            setDriverId(e.target.value);
            setSelectedDay(null);
            setDayRides({});
            setDayLoading(false);
          }}
          className="rounded-lg bg-[#101625] border border-[#232b42] px-3 py-1.5 text-xs text-[#e6ebff] outline-none focus:border-[#ffd23f]/60 cursor-pointer"
        >
          <option value="">Escolha o motorista</option>
          {drivers.map((driver) => (
            <option key={driver.id} value={driver.id}>
              {driver.full_name || driver.username}
            </option>
          ))}
        </select>
        {driversError && (
          <button
            type="button"
            onClick={() => setDriversReloadKey((key) => key + 1)}
            className="text-[11px] text-[#ff4757] underline underline-offset-2 cursor-pointer"
            title={driversError}
          >
            Lista de motoristas indisponível — tentar novamente
          </button>
        )}
        <button
          type="button"
          onClick={load}
          className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-[#232b42] hover:border-[#ffd23f]/50 text-xs font-medium text-[#e6ebff] hover:text-[#ffd23f] cursor-pointer"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
          Atualizar
        </button>
      </div>
    </div>
  );

  if (!driverId) {
    return (
      <div className="space-y-4">
        <div>
          <h2 className="text-lg font-semibold text-[#e6ebff] flex items-center gap-2">
            <CalendarDays className="w-5 h-5 text-[#ffd23f]" />
            Histórico de Turnos
          </h2>
          <p className="text-xs text-[#8b93b0]">
            Escolha um motorista para abrir os dias com turnos fechados. Depois toque no dia para ver
            todas as corridas aceitas, uma por uma.
          </p>
        </div>

        <div className="rounded-xl border border-[#232b42] bg-[#0a0d14] p-4">
          <div className="flex items-center gap-2 text-sm font-semibold text-[#e6ebff]">
            <Users className="w-4 h-4 text-[#ffd23f]" />
            Motorista
          </div>
          <p className="mt-1 text-[11px] text-[#8b93b0]">
            O histórico é separado por motorista. Selecione um para continuar.
          </p>
          {driversLoading ? (
            <div className="mt-4 text-xs text-[#8b93b0]">Carregando motoristas...</div>
          ) : driversError ? (
            <div role="alert" className="mt-4 rounded-lg border border-[#ff4757]/50 bg-[#ff4757]/10 p-3 text-xs">
              <p className="font-semibold text-[#ff4757]">
                Não foi possível carregar a lista de motoristas.
              </p>
              <p className="mt-1 text-[#8b93b0]">{driversError}</p>
              <button
                type="button"
                onClick={() => setDriversReloadKey((key) => key + 1)}
                className="mt-2 px-3 py-1.5 rounded-lg border border-[#ff4757]/60 text-[#ff4757] font-semibold cursor-pointer"
              >
                Tentar novamente
              </button>
            </div>
          ) : drivers.length === 0 ? (
            <div className="mt-4 text-xs text-[#8b93b0]">
              Nenhum motorista cadastrado ainda. Crie um motorista para liberar o histórico.
            </div>
          ) : (
            <div className="mt-4 grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-3 gap-2">
              {drivers.map((driver) => (
                <button
                  key={driver.id}
                  type="button"
                  onClick={() => {
                    dayRequestRef.current += 1;
                    setDriverId(driver.id);
                    setSelectedDay(null);
                    setDayRides({});
                    setDayLoading(false);
                  }}
                  className="flex items-center gap-3 rounded-xl border border-[#232b42] bg-[#101625] px-3 py-3 text-left hover:border-[#ffd23f]/60 hover:bg-[#131a2e] cursor-pointer"
                >
                  <span className="flex h-9 w-9 items-center justify-center rounded-full bg-[#ffd23f]/15 text-sm font-bold text-[#ffd23f]">
                    {(driver.full_name || driver.username || '?').slice(0, 2).toUpperCase()}
                  </span>
                  <span className="min-w-0">
                    <span className="block truncate text-sm font-semibold text-[#e6ebff]">
                      {driver.full_name || driver.username}
                    </span>
                    <span className="block truncate text-[11px] text-[#8b93b0]">
                      @{driver.username}
                    </span>
                  </span>
                  <ChevronRight className="ml-auto w-4 h-4 text-[#8b93b0]" />
                </button>
              ))}
            </div>
          )}
        </div>
      </div>
    );
  }

  if (selectedDay && activeDay) {
    return (
      <div className="space-y-4">
        <button
          type="button"
          onClick={() => {
            setSelectedDay(null);
            setDayRides({});
          }}
          className="inline-flex items-center gap-1.5 text-xs font-medium text-[#8b93b0] hover:text-[#ffd23f] cursor-pointer"
        >
          <ArrowLeft className="w-4 h-4" />
          Voltar para os dias de {monthLabel}
        </button>

        <div className="flex flex-wrap items-start justify-between gap-3">
          <div>
            <h2 className="text-lg font-semibold text-[#e6ebff]">{activeDay.weekday}, {activeDay.dateLabel}</h2>
            <p className="text-xs text-[#8b93b0]">
              {selectedDriver?.full_name || selectedDriver?.username || 'Motorista'} •{' '}
              {activeDay.shifts.length} turno(s) • {activeDay.rides} corrida(s) •{' '}
              {num(activeDay.km)} km • {durationLabel(activeDay.minutes)}
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={copyDay}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-[#232b42] hover:border-[#25D366]/60 text-xs font-medium text-[#e6ebff] hover:text-[#25D366] cursor-pointer"
            >
              <Copy className="w-3.5 h-3.5" />
              Copiar dia (IA)
            </button>
            <button
              type="button"
              onClick={exportDayCsv}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-[#232b42] hover:border-[#4a9eff]/60 text-xs font-medium text-[#e6ebff] hover:text-[#4a9eff] cursor-pointer"
            >
              <Download className="w-3.5 h-3.5" />
              CSV do dia
            </button>
          </div>
        </div>

        <div className="grid grid-cols-2 md:grid-cols-4 xl:grid-cols-7 gap-2">
          {[
            { label: 'Bruto', value: `R$ ${money(activeDay.gross)}` },
            { label: 'Taxas', value: `R$ ${money(activeDay.fee)}` },
            { label: 'Líquido', value: `R$ ${money(activeDay.net)}` },
            { label: 'Custo', value: `R$ ${money(activeDay.cost)}` },
            {
              label: 'Lucro',
              value: `R$ ${money(activeDay.profit)}`,
              tone: activeDay.profit >= 0 ? 'text-[#25D366]' : 'text-[#ff6b81]',
            },
            { label: 'Km', value: `${num(activeDay.km)} km` },
            { label: 'Auto', value: String(activeDay.auto) },
          ].map((card) => (
            <div key={card.label} className="rounded-xl border border-[#232b42] bg-[#0a0d14] px-3 py-2">
              <div className="text-[10px] uppercase tracking-wide text-[#8b93b0]">{card.label}</div>
              <div className={`text-sm font-semibold ${card.tone || 'text-[#e6ebff]'}`}>{card.value}</div>
            </div>
          ))}
        </div>

        {dayLoading ? (
          <div className="rounded-xl border border-[#232b42] bg-[#0a0d14] px-4 py-8 text-center text-xs text-[#8b93b0]">
            Carregando as corridas do dia...
          </div>
        ) : (
          activeDay.shifts.map((shift, shiftIndex) => {
            const rides = dayRides[shift.shift_id] || [];
            return (
              <div key={shift.shift_id} className="space-y-2">
                <div className="flex flex-wrap items-center justify-between gap-2 px-1">
                  <div className="text-xs font-semibold text-[#e6ebff]">
                    Turno {shiftIndex + 1} • {fmtTime(shift.started_at)} às{' '}
                    {shift.ended_at ? fmtTime(shift.ended_at) : 'aberto'}
                  </div>
                  <div className="text-[11px] text-[#8b93b0]">
                    {shift.rides_count} corridas • R$ {money(shift.gross_amount)} bruto • R${' '}
                    {money(shift.net_profit)} lucro • R$ {money(perHour(shift))}/h
                  </div>
                </div>

                {rides.length === 0 ? (
                  <div className="rounded-xl border border-[#232b42] bg-[#0a0d14] px-4 py-6 text-center text-xs text-[#8b93b0]">
                    Nenhuma corrida aceita neste turno.
                  </div>
                ) : (
                  rides.map((ride) => {
                    const profitTone = (ride.net_profit ?? 0) >= 0 ? 'text-[#25D366]' : 'text-[#ff6b81]';
                    return (
                      <div
                        key={ride.id}
                        className="rounded-xl border border-[#232b42] bg-[#0a0d14] p-3"
                      >
                        <div className="flex flex-wrap items-center justify-between gap-2">
                          <div className="flex items-center gap-2">
                            <span className="rounded-md bg-[#101625] border border-[#232b42] px-2 py-0.5 text-[10px] font-bold uppercase tracking-wide text-[#8b93b0]">
                              {ride.platform || 'App'}
                            </span>
                            <span className="text-[11px] text-[#8b93b0]">{fmtTime(ride.captured_at)}</span>
                            {ride.auto_accepted ? (
                              <span className="rounded-md bg-[#25D366]/15 px-1.5 py-0.5 text-[10px] font-semibold text-[#25D366]">
                                AUTO
                              </span>
                            ) : null}
                          </div>
                          <div className="text-sm font-semibold text-[#e6ebff]">
                            R$ {money(ride.gross_amount)}
                            <span className="ml-2 text-[11px] font-normal text-[#8b93b0]">
                              taxa R$ {money(ride.platform_fee)} • líquido{' '}
                              <span className="text-[#25D366]">R$ {money(ride.net_amount)}</span>
                            </span>
                          </div>
                        </div>

                        <div className="mt-2 flex items-start gap-2 text-xs text-[#e6ebff]">
                          <Route className="mt-0.5 w-3.5 h-3.5 shrink-0 text-[#ffd23f]" />
                          <div className="min-w-0">
                            <div className="truncate">{ride.origin_text || 'Origem não lida'}</div>
                            <div className="truncate text-[#8b93b0]">
                              → {ride.destination_text || 'Destino não lido'}
                            </div>
                          </div>
                        </div>

                        <div className="mt-2 flex flex-wrap items-center gap-x-3 gap-y-1 text-[11px] text-[#8b93b0]">
                          <span>{num(ride.distance_km)} km viagem</span>
                          <span>{ride.pickup_dist_km != null ? `${num(ride.pickup_dist_km)} km embarque` : 'embarque -'}</span>
                          <span>{ride.duration_min ?? 0} min</span>
                          <span>
                            {ride.origin_neighborhood || 'bairro origem -'} →{' '}
                            {ride.destination_neighborhood || 'bairro destino -'}
                          </span>
                          {ride.destination_risk ? (
                            <span className="rounded-md bg-[#101625] border border-[#232b42] px-1.5 py-0.5">
                              risco {ride.destination_risk}
                            </span>
                          ) : null}
                          {ride.quality_rating ? <span>nota {ride.quality_rating}</span> : null}
                        </div>

                        <div className="mt-2 flex flex-wrap items-center gap-x-3 gap-y-1 border-t border-[#1a2135] pt-2 text-[11px]">
                          <span className="text-[#8b93b0]">Custo R$ {money(ride.estimated_cost)}</span>
                          <span className={`font-semibold ${profitTone}`}>
                            Lucro R$ {money(ride.net_profit)}
                          </span>
                        </div>

                        {ride.origin_text || ride.destination_text ? (
                          <div className="mt-1 text-[10px] text-[#8b93b0]">
                            {[ride.ride_state, ride.capture_source].filter(Boolean).join(' • ')}
                          </div>
                        ) : null}
                      </div>
                    );
                  })
                )}
              </div>
            );
          })
        )}
      </div>
    );
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 className="text-lg font-semibold text-[#e6ebff] flex items-center gap-2">
            <CalendarDays className="w-5 h-5 text-[#ffd23f]" />
            Histórico de Turnos
          </h2>
          <p className="text-xs text-[#8b93b0]">
            {selectedDriver?.full_name || selectedDriver?.username || 'Motorista'} • escolha um dia
            para abrir as corridas individuais. Cada fechamento vira um arquivo para a IA.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={copyAiBase}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-[#232b42] hover:border-[#25D366]/60 text-xs font-medium text-[#e6ebff] hover:text-[#25D366] cursor-pointer"
          >
            <Copy className="w-3.5 h-3.5" />
            Copiar mês (IA)
          </button>
          <a
            href={`${exportBase}&format=csv`}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-[#232b42] hover:border-[#4a9eff]/60 text-xs font-medium text-[#e6ebff] hover:text-[#4a9eff]"
          >
            <Download className="w-3.5 h-3.5" />
            CSV do mês
          </a>
          <a
            href={`${exportBase}&format=json`}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-[#232b42] hover:border-[#c084fc]/60 text-xs font-medium text-[#e6ebff] hover:text-[#c084fc]"
          >
            <FileJson className="w-3.5 h-3.5" />
            JSON do mês
          </a>
        </div>
      </div>

      {toolbar}

      <div className="grid grid-cols-2 md:grid-cols-3 xl:grid-cols-6 gap-2">
        {[
          { label: 'Dias com turno', value: String(days.length) },
          { label: 'Turnos', value: String(totals.shifts) },
          { label: 'Corridas aceitas', value: String(totals.rides) },
          { label: 'Bruto', value: `R$ ${money(totals.gross)}` },
          { label: 'Líquido', value: `R$ ${money(totals.net)}` },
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

      <div className="space-y-2">
        {loading ? (
          <div className="rounded-xl border border-[#232b42] bg-[#0a0d14] px-4 py-8 text-center text-xs text-[#8b93b0]">
            Carregando dias e turnos...
          </div>
        ) : days.length === 0 ? (
          <div className="rounded-xl border border-[#232b42] bg-[#0a0d14] px-4 py-8 text-center text-xs text-[#8b93b0]">
            Nenhum turno fechado em {monthLabel}. Feche um turno no app para criar o arquivo do dia.
          </div>
        ) : (
          days.map((day) => (
            <button
              key={day.key}
              type="button"
              onClick={() => openDay(day)}
              className="w-full rounded-xl border border-[#232b42] bg-[#0a0d14] px-3 py-3 text-left hover:border-[#ffd23f]/50 hover:bg-[#11182a] cursor-pointer"
            >
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-3">
                  <div className="flex h-11 w-11 flex-col items-center justify-center rounded-lg bg-[#101625] border border-[#232b42]">
                    <span className="text-sm font-bold text-[#e6ebff]">
                      {day.dateLabel.slice(0, 2)}
                    </span>
                    <span className="text-[9px] uppercase text-[#8b93b0]">
                      {day.dateLabel.slice(3, 5)}
                    </span>
                  </div>
                  <div>
                    <div className="text-sm font-semibold text-[#e6ebff]">
                      {day.weekday}, {day.dateLabel}
                    </div>
                    <div className="text-[11px] text-[#8b93b0]">
                      {day.shifts.length} turno(s) • {day.rides} corrida(s) • {num(day.km)} km •{' '}
                      {durationLabel(day.minutes)}
                    </div>
                  </div>
                </div>
                <div className="flex flex-wrap items-center gap-3 text-[11px]">
                  <span className="text-[#8b93b0]">
                    Bruto <span className="text-[#e6ebff]">R$ {money(day.gross)}</span>
                  </span>
                  <span className="text-[#8b93b0]">
                    Líquido <span className="text-[#25D366]">R$ {money(day.net)}</span>
                  </span>
                  <span className={day.profit >= 0 ? 'text-[#25D366] font-semibold' : 'text-[#ff6b81] font-semibold'}>
                    Lucro R$ {money(day.profit)}
                  </span>
                  <ChevronRight className="w-4 h-4 text-[#8b93b0]" />
                </div>
              </div>
            </button>
          ))
        )}
      </div>
    </div>
  );
}
