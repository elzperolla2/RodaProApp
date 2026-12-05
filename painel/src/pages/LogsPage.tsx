import React, { useEffect, useState } from 'react';
import { Search } from 'lucide-react';
import { apiFetch } from '../lib/api';
import { formatDateTimeRO } from '../../shared/rodapro';
import { EmptyState, Pagination, TableSkeleton } from '../components/ui';

interface LogRow {
  id: string;
  actor_id: string | null;
  actor_name: string | null;
  actor_role: string | null;
  action: string;
  flag: string | null;
  meta: string | null;
  ts: number;
  created_at: string;
}

export function LogsPage({
  onToast,
}: {
  onToast: (type: 'success' | 'error' | 'info', text: string) => void;
}) {
  const [items, setItems] = useState<LogRow[]>([]);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(1);
  const [loading, setLoading] = useState(true);

  const [actorFilter, setActorFilter] = useState('');
  const [actionFilter, setActionFilter] = useState('');
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');

  async function loadLogs(targetPage = page) {
    setLoading(true);
    try {
      const params = new URLSearchParams({
        page: String(targetPage),
        pageSize: '25',
      });
      if (actorFilter) params.set('actor', actorFilter);
      if (actionFilter) params.set('action', actionFilter);
      if (fromDate) params.set('from', fromDate);
      if (toDate) params.set('to', toDate);

      const res = await apiFetch<{ items: LogRow[]; total: number }>(
        `/api/admin/logs?${params.toString()}`
      );
      setItems(res.items);
      setTotal(res.total);
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao carregar auditoria.');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    loadLogs(page);
  }, [page]);

  return (
    <div className="space-y-4">
      <div>
        <h2 className="text-lg font-bold text-[#e6ebff] font-display">
          Auditoria do Painel (<span className="font-mono">panel_logs</span>)
        </h2>
        <p className="text-xs text-[#8b93b0] mt-0.5">
          Registro imutável de todas as mutações administrativas, aprovações de print e gestão de licenças
        </p>
      </div>

      {/* Filters */}
      <div className="bg-[#141a2a] border border-[#232b42] rounded-xl p-4 flex flex-wrap items-center gap-3">
        <div className="relative flex-1 min-w-[180px]">
          <Search className="w-4 h-4 text-[#8b93b0] absolute left-3 top-2.5" />
          <input
            value={actorFilter}
            onChange={(e) => setActorFilter(e.target.value)}
            placeholder="Filtrar por ator..."
            className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg pl-9 pr-3 py-2 text-xs text-[#e6ebff]"
          />
        </div>
        <input
          value={actionFilter}
          onChange={(e) => setActionFilter(e.target.value)}
          placeholder="Ação (ex.: license.create)"
          className="bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs font-mono text-[#e6ebff]"
        />
        <input
          type="date"
          value={fromDate}
          onChange={(e) => setFromDate(e.target.value)}
          className="bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
        />
        <input
          type="date"
          value={toDate}
          onChange={(e) => setToDate(e.target.value)}
          className="bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
        />
        <button
          type="button"
          onClick={() => {
            setPage(1);
            loadLogs(1);
          }}
          className="px-4 py-2 rounded-lg bg-[#ffd23f] text-[#0a0d14] text-xs font-semibold cursor-pointer"
        >
          Filtrar
        </button>
      </div>

      <div className="bg-[#141a2a] border border-[#232b42] rounded-xl overflow-hidden">
        {loading ? (
          <TableSkeleton rows={8} cols={4} />
        ) : items.length === 0 ? (
          <EmptyState
            title="Nenhum log encontrado"
            description="Ajuste os filtros de ator, ação ou período."
          />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse text-xs">
              <thead>
                <tr className="border-b border-[#232b42] text-[#8b93b0] bg-[#0f1422]">
                  <th className="py-3 px-4">Data / Hora (RO)</th>
                  <th className="py-3 px-4">Ator</th>
                  <th className="py-3 px-4">Ação</th>
                  <th className="py-3 px-4">Metadados</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#232b42]">
                {items.map((l) => (
                  <tr key={l.id} className="hover:bg-[#0f1422]/70">
                    <td className="py-3 px-4 font-mono tabular-nums text-[#8b93b0] whitespace-nowrap">
                      {formatDateTimeRO(l.created_at)}
                    </td>
                    <td className="py-3 px-4 whitespace-nowrap">
                      <span className="font-medium text-[#e6ebff]">{l.actor_name || 'Sistema'}</span>
                      <span className="text-[#8b93b0] ml-1.5">({l.actor_role || 'system'})</span>
                    </td>
                    <td className="py-3 px-4 font-mono text-[#ffd23f] whitespace-nowrap">
                      {l.action}
                      {l.flag ? <span className="text-[#4a9eff] ml-2">[{l.flag}]</span> : null}
                    </td>
                    <td className="py-3 px-4 font-mono text-[11px] text-[#8b93b0] max-w-md truncate">
                      {l.meta || '—'}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <Pagination page={page} pageSize={25} total={total} onPageChange={setPage} />
      </div>
    </div>
  );
}
