import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { Copy, Download, FileJson, FileText, RefreshCw, Search } from 'lucide-react';
import { ApiError, apiFetch } from '../lib/api';

interface RideRow {
  id: string;
  local_id: number | null;
  captured_at: string;
  created_at: string;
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
  driver_username: string | null;
  driver_full_name: string | null;
}

interface DerivedRide extends RideRow {
  totalKm: number;
  perKm: number;
  perHour: number;
  cost: number;
  profit: number;
}

function fmtDateTime(iso: string | null): string {
  if (!iso) return '-';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

function money(value: number | null | undefined): string {
  return (value ?? 0).toFixed(2).replace('.', ',');
}

function num(value: number | null | undefined, digits = 1): string {
  return (value ?? 0).toFixed(digits).replace('.', ',');
}

function csvCell(value: string | number | null | undefined): string {
  const text = String(value ?? '').replace(/\r?\n/g, ' ').trim();
  return `"${text.replace(/"/g, '""')}"`;
}

function statusClass(status: string | null): string {
  switch ((status || '').toLowerCase()) {
    case 'aceita':
      return 'text-[#25D366] border-[#25D366]/40 bg-[#25D366]/10';
    case 'ignorada':
      return 'text-[#ff6b81] border-[#ff6b81]/40 bg-[#ff6b81]/10';
    default:
      return 'text-[#8b93b0] border-[#232b42] bg-[#0a0d14]';
  }
}

export function RidesDataPage({
  onToast,
}: {
  onToast: (type: 'success' | 'error' | 'info', text: string) => void;
}) {
  const [rows, setRows] = useState<RideRow[]>([]);
  const [custoKm, setCustoKm] = useState(0);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState('');
  const [platformFilter, setPlatformFilter] = useState('all');
  const [showAiBase, setShowAiBase] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const [res, cfg] = await Promise.all([
        apiFetch<{ items: RideRow[] }>('/api/admin/rides-data?limit=5000'),
        apiFetch<{ config: Record<string, unknown> }>('/api/admin/config').catch(() => ({
          config: {} as Record<string, unknown>,
        })),
      ]);
      setRows(res.items);
      setCustoKm(Number(cfg.config?.default_custo_por_km ?? 0));
    } catch (err) {
      onToast('error', err instanceof ApiError ? err.message : 'Erro ao carregar corridas.');
    } finally {
      setLoading(false);
    }
  }, [onToast]);

  useEffect(() => {
    load();
  }, [load]);

  const derived = useMemo<DerivedRide[]>(() => {
    return rows.map((r) => {
      const totalKm = (r.pickup_dist_km ?? 0) + (r.distance_km ?? 0);
      const mins = r.duration_min ?? 0;
      const gross = r.gross_amount ?? 0;
      const cost = totalKm * custoKm;
      return {
        ...r,
        totalKm,
        perKm: totalKm > 0 ? gross / totalKm : 0,
        perHour: mins > 0 ? gross / (mins / 60) : 0,
        cost,
        profit: (r.net_amount ?? 0) - cost,
      };
    });
  }, [rows, custoKm]);

  const platforms = useMemo(
    () => Array.from(new Set(rows.map((r) => r.platform || '—'))).sort(),
    [rows]
  );

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return derived.filter((r) => {
      if (platformFilter !== 'all' && (r.platform || '—') !== platformFilter) return false;
      if (!q) return true;
      return [
        r.driver_username,
        r.driver_full_name,
        r.platform,
        r.origin_neighborhood,
        r.destination_neighborhood,
        r.origin_text,
        r.destination_text,
      ]
        .filter(Boolean)
        .some((value) => String(value).toLowerCase().includes(q));
    });
  }, [derived, platformFilter, search]);

  const summary = useMemo(() => {
    const count = filtered.length;
    const gross = filtered.reduce((s, r) => s + (r.gross_amount ?? 0), 0);
    const net = filtered.reduce((s, r) => s + (r.net_amount ?? 0), 0);
    const km = filtered.reduce((s, r) => s + r.totalKm, 0);
    const minutes = filtered.reduce((s, r) => s + (r.duration_min ?? 0), 0);
    const cost = filtered.reduce((s, r) => s + r.cost, 0);
    const profit = filtered.reduce((s, r) => s + r.profit, 0);
    return {
      count,
      gross,
      net,
      km,
      minutes,
      cost,
      profit,
      perKm: km > 0 ? gross / km : 0,
      perHour: minutes > 0 ? gross / (minutes / 60) : 0,
    };
  }, [filtered]);

  const csvText = useMemo(() => {
    const header = [
      'data_hora',
      'motorista',
      'plataforma',
      'bruto',
      'taxa_app',
      'liquido',
      'embarque_km',
      'viagem_km',
      'total_km',
      'minutos',
      'rs_por_km',
      'rs_por_hora',
      'custo',
      'lucro',
      'bairro_origem',
      'bairro_destino',
      'risco_destino',
      'nota',
      'auto_aceite',
      'status',
      'endereco_origem',
      'endereco_destino',
      'local_id',
    ].join(';');
    const lines = filtered.map((r) =>
      [
        fmtDateTime(r.captured_at),
        r.driver_username || r.driver_full_name || '',
        r.platform || '',
        money(r.gross_amount),
        money(r.platform_fee),
        money(r.net_amount),
        num(r.pickup_dist_km),
        num(r.distance_km),
        num(r.totalKm),
        String(r.duration_min ?? 0),
        money(r.perKm),
        money(r.perHour),
        money(r.cost),
        money(r.profit),
        r.origin_neighborhood || 'nao mapeado',
        r.destination_neighborhood || 'nao mapeado',
        r.destination_risk || '',
        r.quality_rating || '',
        r.auto_accepted ? 'sim' : 'nao',
        r.status || '',
        (r.origin_text || '').replace(/\n/g, ' '),
        (r.destination_text || '').replace(/\n/g, ' '),
        String(r.local_id ?? ''),
      ]
        .map(csvCell)
        .join(';')
    );
    return `\uFEFF${header}\r\n${lines.join('\r\n')}\r\n`;
  }, [filtered]);

  const aiText = useMemo(() => {
    const header = [
      '# RodaPro - base completa de corridas (para cruzamento com IA)',
      '# colunas: data_hora | motorista | plataforma | bruto | taxa_app | liquido | embarque_km | viagem_km | total_km | minutos | rs_por_km | rs_por_hora | custo | lucro | nota | auto_aceite | status | bairro_origem | bairro_destino | risco_destino | endereco_origem | endereco_destino | local_id',
      '#',
    ].join('\n');
    const lines = filtered.map((r) =>
      [
        fmtDateTime(r.captured_at),
        r.driver_username || r.driver_full_name || '-',
        r.platform || '-',
        money(r.gross_amount),
        money(r.platform_fee),
        money(r.net_amount),
        num(r.pickup_dist_km),
        num(r.distance_km),
        num(r.totalKm),
        String(r.duration_min ?? 0),
        money(r.perKm),
        money(r.perHour),
        money(r.cost),
        money(r.profit),
        r.quality_rating || '-',
        r.auto_accepted ? 'sim' : 'nao',
        r.status || '-',
        r.origin_neighborhood || 'nao mapeado',
        r.destination_neighborhood || 'nao mapeado',
        r.destination_risk || '-',
        (r.origin_text || '-').replace(/\n/g, ' '),
        (r.destination_text || '-').replace(/\n/g, ' '),
        String(r.local_id ?? '-'),
      ].join(' | ')
    );
    const footer = [
      '',
      '# ===== RESUMO =====',
      `# corridas: ${summary.count}`,
      `# bruto total: R$ ${money(summary.gross)}`,
      `# liquido total: R$ ${money(summary.net)}`,
      `# ticket medio: R$ ${money(summary.count > 0 ? summary.gross / summary.count : 0)}`,
      `# km total: ${num(summary.km, 2)}`,
      `# minutos total: ${summary.minutes}`,
      `# R$/h medio: R$ ${money(summary.perHour)}`,
      `# R$/km medio: R$ ${money(summary.perKm)}`,
      `# custo total: R$ ${money(summary.cost)}`,
      `# lucro total: R$ ${money(summary.profit)}`,
    ].join('\n');
    return `${header}\n${lines.join('\n')}\n${footer}\n`;
  }, [filtered, summary]);

  function downloadFile(content: string, filename: string, type: string) {
    const blob = new Blob([content], { type });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    a.click();
    URL.revokeObjectURL(url);
  }

  async function copyAll() {
    try {
      await navigator.clipboard.writeText(aiText);
      onToast('success', 'Base filtrada copiada. Cole na IA.');
    } catch {
      onToast('error', 'Não foi possível copiar.');
    }
  }

  const dateStamp = new Date().toISOString().slice(0, 10);

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 className="text-lg font-semibold text-[#e6ebff] flex items-center gap-2">
            <FileText className="w-5 h-5 text-[#ffd23f]" />
            Corridas & Base para IA
          </h2>
          <p className="text-xs text-[#8b93b0]">
            Tabela completa com hora, valor, km, R$/km, R$/h, custo, lucro, bairros e endereços.
            Exporte CSV para Excel ou JSON para alimentar a IA.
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
            onClick={copyAll}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-[#232b42] hover:border-[#25D366]/60 text-xs font-medium text-[#e6ebff] hover:text-[#25D366] cursor-pointer"
          >
            <Copy className="w-3.5 h-3.5" />
            Copiar IA
          </button>
          <button
            type="button"
            onClick={() =>
              downloadFile(csvText, `rodapro-corridas-${dateStamp}.csv`, 'text/csv;charset=utf-8')
            }
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-[#232b42] hover:border-[#4a9eff]/60 text-xs font-medium text-[#e6ebff] hover:text-[#4a9eff] cursor-pointer"
          >
            <Download className="w-3.5 h-3.5" />
            CSV / Excel
          </button>
          <button
            type="button"
            onClick={() =>
              downloadFile(
                JSON.stringify(
                  { generatedAt: new Date().toISOString(), costPerKm: custoKm, summary, items: filtered },
                  null,
                  2
                ),
                `rodapro-corridas-${dateStamp}.json`,
                'application/json;charset=utf-8'
              )
            }
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-[#232b42] hover:border-[#c084fc]/60 text-xs font-medium text-[#e6ebff] hover:text-[#c084fc] cursor-pointer"
          >
            <FileJson className="w-3.5 h-3.5" />
            JSON
          </button>
        </div>
      </div>

      <div className="grid grid-cols-2 md:grid-cols-3 xl:grid-cols-6 gap-2">
        {[
          { label: 'Corridas', value: String(summary.count) },
          { label: 'Bruto', value: `R$ ${money(summary.gross)}` },
          { label: 'Líquido', value: `R$ ${money(summary.net)}` },
          { label: 'R$/km', value: `R$ ${money(summary.perKm)}` },
          { label: 'R$/h', value: `R$ ${money(summary.perHour)}` },
          { label: 'Lucro', value: `R$ ${money(summary.profit)}`, tone: summary.profit >= 0 ? 'text-[#25D366]' : 'text-[#ff6b81]' },
        ].map((card) => (
          <div key={card.label} className="rounded-xl border border-[#232b42] bg-[#0a0d14] px-3 py-2">
            <div className="text-[10px] uppercase tracking-wide text-[#8b93b0]">{card.label}</div>
            <div className={`text-sm font-semibold ${card.tone || 'text-[#e6ebff]'}`}>{card.value}</div>
          </div>
        ))}
      </div>

      <div className="flex flex-wrap items-center gap-2">
        <label className="relative flex-1 min-w-[220px]">
          <Search className="absolute left-3 top-1/2 -translate-y-1/2 w-3.5 h-3.5 text-[#8b93b0]" />
          <input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Buscar motorista, bairro ou endereço..."
            className="w-full pl-9 pr-3 py-2 rounded-lg bg-[#0a0d14] border border-[#232b42] text-xs text-[#e6ebff] placeholder:text-[#5f6884] outline-none focus:border-[#ffd23f]/60"
          />
        </label>
        <select
          value={platformFilter}
          onChange={(e) => setPlatformFilter(e.target.value)}
          className="rounded-lg bg-[#0a0d14] border border-[#232b42] px-3 py-2 text-xs text-[#e6ebff] outline-none focus:border-[#ffd23f]/60 cursor-pointer"
        >
          <option value="all">Todas as plataformas</option>
          {platforms.map((p) => (
            <option key={p} value={p}>
              {p}
            </option>
          ))}
        </select>
        <div className="text-xs text-[#8b93b0]">
          {filtered.length} de {rows.length} corridas • custo {money(custoKm)}/km
        </div>
      </div>

      <div className="overflow-auto max-h-[62vh] rounded-xl border border-[#232b42] bg-[#0a0d14]">
        <table className="w-full min-w-[1900px] text-[11px]">
          <thead className="sticky top-0 z-10 bg-[#101625] text-[#8b93b0]">
            <tr>
              {[
                'Data/Hora',
                'Motorista',
                'Plataforma',
                'Bruto',
                'Taxa',
                'Líquido',
                'Emb. km',
                'Viagem km',
                'Total km',
                'Min',
                'R$/km',
                'R$/h',
                'Custo',
                'Lucro',
                'Bairro emb.',
                'Bairro dest.',
                'Risco',
                'Nota',
                'Auto',
                'Status',
                'Endereço emb.',
                'Endereço dest.',
              ].map((h) => (
                <th key={h} className="whitespace-nowrap px-2 py-2 text-left font-semibold">
                  {h}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {filtered.map((r) => (
              <tr key={r.id} className="border-t border-[#1a2235] hover:bg-[#121a2b]">
                <td className="whitespace-nowrap px-2 py-1.5 text-[#c9d1e6]">{fmtDateTime(r.captured_at)}</td>
                <td className="whitespace-nowrap px-2 py-1.5 text-[#c9d1e6]">
                  {r.driver_username || r.driver_full_name || '-'}
                </td>
                <td className="whitespace-nowrap px-2 py-1.5 text-[#c9d1e6]">{r.platform || '-'}</td>
                <td className="px-2 py-1.5 text-right text-[#25D366]">R$ {money(r.gross_amount)}</td>
                <td className="px-2 py-1.5 text-right text-[#8b93b0]">R$ {money(r.platform_fee)}</td>
                <td className="px-2 py-1.5 text-right text-[#e6ebff]">R$ {money(r.net_amount)}</td>
                <td className="px-2 py-1.5 text-right">{num(r.pickup_dist_km)}</td>
                <td className="px-2 py-1.5 text-right">{num(r.distance_km)}</td>
                <td className="px-2 py-1.5 text-right">{num(r.totalKm)}</td>
                <td className="px-2 py-1.5 text-right">{r.duration_min ?? 0}</td>
                <td className="px-2 py-1.5 text-right text-[#ffd23f]">R$ {money(r.perKm)}</td>
                <td className="px-2 py-1.5 text-right text-[#ffd23f]">R$ {money(r.perHour)}</td>
                <td className="px-2 py-1.5 text-right text-[#ff6b81]">R$ {money(r.cost)}</td>
                <td className={`px-2 py-1.5 text-right font-semibold ${r.profit >= 0 ? 'text-[#25D366]' : 'text-[#ff6b81]'}`}>
                  R$ {money(r.profit)}
                </td>
                <td className="max-w-[140px] truncate px-2 py-1.5" title={r.origin_neighborhood || ''}>
                  {r.origin_neighborhood || 'nao mapeado'}
                </td>
                <td className="max-w-[140px] truncate px-2 py-1.5" title={r.destination_neighborhood || ''}>
                  {r.destination_neighborhood || 'nao mapeado'}
                </td>
                <td className="px-2 py-1.5">{r.destination_risk || '-'}</td>
                <td className="px-2 py-1.5">{r.quality_rating || '-'}</td>
                <td className="px-2 py-1.5">{r.auto_accepted ? 'sim' : 'não'}</td>
                <td className="px-2 py-1.5">
                  <span className={`inline-flex rounded-full border px-2 py-0.5 text-[10px] ${statusClass(r.status)}`}>
                    {r.status || '-'}
                  </span>
                </td>
                <td className="max-w-[260px] truncate px-2 py-1.5" title={r.origin_text || ''}>
                  {r.origin_text || '-'}
                </td>
                <td className="max-w-[260px] truncate px-2 py-1.5" title={r.destination_text || ''}>
                  {r.destination_text || '-'}
                </td>
              </tr>
            ))}
            {filtered.length === 0 && (
              <tr>
                <td colSpan={22} className="px-3 py-8 text-center text-[#8b93b0]">
                  {loading ? 'Carregando corridas...' : 'Nenhuma corrida encontrada com esses filtros.'}
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>

      <div className="rounded-xl border border-[#232b42] bg-[#0a0d14]">
        <button
          type="button"
          onClick={() => setShowAiBase((v) => !v)}
          className="w-full flex items-center justify-between px-3 py-2 text-xs font-medium text-[#e6ebff] cursor-pointer"
        >
          <span>Base em texto para IA ({filtered.length} corridas)</span>
          <span className="text-[#8b93b0]">{showAiBase ? 'ocultar' : 'mostrar'}</span>
        </button>
        {showAiBase && (
          <textarea
            readOnly
            value={aiText}
            spellCheck={false}
            className="w-full h-[45vh] bg-[#05070c] border-t border-[#232b42] p-3 text-[11px] leading-relaxed font-mono text-[#c9d1e6] outline-none resize-none"
          />
        )}
      </div>
    </div>
  );
}
