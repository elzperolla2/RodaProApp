import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { Copy, Download, FileText, RefreshCw } from 'lucide-react';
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

export function RidesDataPage({
  onToast,
}: {
  onToast: (type: 'success' | 'error' | 'info', text: string) => void;
}) {
  const [rows, setRows] = useState<RideRow[]>([]);
  const [custoKm, setCustoKm] = useState(0);
  const [loading, setLoading] = useState(true);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const [res, cfg] = await Promise.all([
        apiFetch<{ items: RideRow[] }>('/api/admin/rides-data?limit=5000'),
        apiFetch<{ config: Record<string, unknown> }>('/api/admin/config').catch(() => ({ config: {} as Record<string, unknown> }))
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

  const text = useMemo(() => {
    const header = [
      '# RodaPro - base completa de corridas (para cruzamento com IA)',
      '# colunas: data_hora | motorista | plataforma | bruto | taxa_app | liquido | embarque_km | viagem_km | total_km | minutos | nota | auto_aceite | status | bairro_origem | bairro_destino | risco_destino | endereco_origem | endereco_destino | local_id',
      '#'
    ].join('\n');

    const lines = rows.map((r) => {
      const totalKm = (r.pickup_dist_km ?? 0) + (r.distance_km ?? 0);
      return [
        fmtDateTime(r.captured_at),
        r.driver_username || r.driver_full_name || '-',
        r.platform || '-',
        money(r.gross_amount),
        money(r.platform_fee),
        money(r.net_amount),
        num(r.pickup_dist_km),
        num(r.distance_km),
        num(totalKm, 2),
        String(r.duration_min ?? 0),
        r.quality_rating || '-',
        r.auto_accepted ? 'sim' : 'nao',
        r.status || '-',
        r.origin_neighborhood || 'nao mapeado',
        r.destination_neighborhood || 'nao mapeado',
        r.destination_risk || '-',
        (r.origin_text || '-').replace(/\n/g, ' '),
        (r.destination_text || '-').replace(/\n/g, ' '),
        String(r.local_id ?? '-')
      ].join(' | ');
    });

    // Resumo estatistico
    const count = rows.length;
    const gross = rows.reduce((s, r) => s + (r.gross_amount ?? 0), 0);
    const net = rows.reduce((s, r) => s + (r.net_amount ?? 0), 0);
    const km = rows.reduce((s, r) => s + (r.pickup_dist_km ?? 0) + (r.distance_km ?? 0), 0);
    const minutes = rows.reduce((s, r) => s + (r.duration_min ?? 0), 0);
    const byPlatform = new Map<string, { n: number; gross: number; km: number }>();
    const byDestination = new Map<string, { n: number; gross: number }>();
    rows.forEach((r) => {
      const p = r.platform || '?';
      const cur = byPlatform.get(p) || { n: 0, gross: 0, km: 0 };
      byPlatform.set(p, {
        n: cur.n + 1,
        gross: cur.gross + (r.gross_amount ?? 0),
        km: cur.km + (r.pickup_dist_km ?? 0) + (r.distance_km ?? 0)
      });
      const b = r.destination_neighborhood || 'nao mapeado';
      const cb = byDestination.get(b) || { n: 0, gross: 0 };
      byDestination.set(b, { n: cb.n + 1, gross: cb.gross + (r.gross_amount ?? 0) });
    });

    const summary = [
      '',
      '# ===== RESUMO =====',
      `# corridas: ${count}`,
      `# bruto total: R$ ${money(gross)}`,
      `# liquido total: R$ ${money(net)}`,
      `# ticket medio: R$ ${money(count > 0 ? gross / count : 0)}`,
      `# km total: ${num(km, 2)}`,
      `# minutos total: ${minutes}`,
      `# R$/h medio: R$ ${money(minutes > 0 ? gross / (minutes / 60) : 0)}`,
      `# R$/km medio: R$ ${money(km > 0 ? gross / km : 0)}`,
      '#',
      '# por plataforma:',
      ...Array.from(byPlatform.entries()).map(
        ([p, v]) => `#   ${p}: ${v.n} corridas | R$ ${money(v.gross)} | ${num(v.km, 2)} km`
      ),
      '# por bairro de destino:',
      ...Array.from(byDestination.entries())
        .sort((a, b) => b[1].n - a[1].n)
        .map(([b, v]) => `#   ${b}: ${v.n} corridas | R$ ${money(v.gross)}`)
    ].join('\n');

    return `${header}\n${lines.join('\n')}\n${summary}\n`;
  }, [rows, custoKm]);

  async function copyAll() {
    try {
      await navigator.clipboard.writeText(text);
      onToast('success', 'Base completa copiada. Cole na IA.');
    } catch {
      onToast('error', 'Não foi possível copiar.');
    }
  }

  function download() {
    const blob = new Blob([text], { type: 'text/plain;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `rodapro-corridas-${new Date().toISOString().slice(0, 10)}.txt`;
    a.click();
    URL.revokeObjectURL(url);
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-lg font-semibold text-[#e6ebff] flex items-center gap-2">
            <FileText className="w-5 h-5 text-[#ffd23f]" />
            Base de Corridas (completa)
          </h2>
          <p className="text-xs text-[#8b93b0]">
            {rows.length} corrida(s) com hora, motorista, plataforma, valores, km, tempo, bairros,
            endereços completos e resumo no fim. Pronto para copiar/baixar e rodar a IA.
          </p>
        </div>
        <div className="flex items-center gap-2">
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
            Copiar
          </button>
          <button
            type="button"
            onClick={download}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-[#232b42] hover:border-[#4a9eff]/60 text-xs font-medium text-[#e6ebff] hover:text-[#4a9eff] cursor-pointer"
          >
            <Download className="w-3.5 h-3.5" />
            Baixar .txt
          </button>
        </div>
      </div>

      <textarea
        readOnly
        value={text}
        spellCheck={false}
        className="w-full h-[65vh] bg-[#0a0d14] border border-[#232b42] rounded-xl p-4 text-[11px] leading-relaxed font-mono text-[#c9d1e6] outline-none resize-none"
      />
    </div>
  );
}
