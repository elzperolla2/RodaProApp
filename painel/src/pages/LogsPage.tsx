import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { Download, RefreshCw, Search, Server, ShieldCheck } from 'lucide-react';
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

type LogLevel = 'info' | 'warn' | 'error';

interface ServerLogEntry {
  ts: string;
  level: LogLevel;
  event: string;
  msg?: string;
  requestId?: string;
  method?: string;
  path?: string;
  status?: number;
  durationMs?: number;
  actor?: string;
  role?: string;
  ip?: string;
  [key: string]: unknown;
}

interface ServerLogResponse {
  items: ServerLogEntry[];
  files: string[];
  truncated: boolean;
  generatedAt: string;
  retentionDays: number;
}

type Tab = 'audit' | 'server';

const LEVEL_STYLE: Record<LogLevel, string> = {
  info: 'bg-[#4a9eff]/12 text-[#6cb6ff] border-[#4a9eff]/30',
  warn: 'bg-[#ffd23f]/12 text-[#ffd23f] border-[#ffd23f]/30',
  error: 'bg-[#ff4757]/12 text-[#ff6b78] border-[#ff4757]/30',
};

function DownloadLogsButton({ items }: { items: ServerLogEntry[] }) {
  function download() {
    const blob = new Blob([items.map((item) => JSON.stringify(item)).join('\n')], {
      type: 'application/x-ndjson',
    });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `servidor-${new Date().toISOString().slice(0, 19).replace(/[:T]/g, '-')}.jsonl`;
    document.body.appendChild(link);
    link.click();
    link.remove();
    URL.revokeObjectURL(url);
  }
  return (
    <button
      type="button"
      onClick={download}
      disabled={items.length === 0}
      className="inline-flex items-center gap-1.5 px-3 py-2 rounded-lg border border-[#232b42] text-xs text-[#8b93b0] hover:text-[#e6ebff] hover:border-[#ffd23f]/40 disabled:opacity-40 disabled:cursor-not-allowed cursor-pointer"
    >
      <Download className="w-3.5 h-3.5" />
      Exportar JSONL
    </button>
  );
}

export function LogsPage({
  onToast,
}: {
  onToast: (type: 'success' | 'error' | 'info', text: string) => void;
}) {
  const [tab, setTab] = useState<Tab>('audit');

  // ---- Auditoria (panel_logs) ----
  const [items, setItems] = useState<LogRow[]>([]);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(1);
  const [loading, setLoading] = useState(true);
  const [auditError, setAuditError] = useState<string | null>(null);

  const [actorFilter, setActorFilter] = useState('');
  const [actionFilter, setActionFilter] = useState('');
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');

  const loadLogs = useCallback(
    async (targetPage = 1) => {
      setLoading(true);
      setAuditError(null);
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
        const message = err instanceof Error ? err.message : 'Erro ao carregar auditoria.';
        setAuditError(message);
        onToast('error', message);
      } finally {
        setLoading(false);
      }
    },
    [actorFilter, actionFilter, fromDate, toDate, onToast]
  );

  useEffect(() => {
    if (tab !== 'audit') return;
    loadLogs(page);
  }, [tab, page, loadLogs]);

  // ---- Logs de servidor (JSONL) ----
  const [serverItems, setServerItems] = useState<ServerLogEntry[]>([]);
  const [serverMeta, setServerMeta] = useState<ServerLogResponse | null>(null);
  const [serverLoading, setServerLoading] = useState(false);
  const [serverError, setServerError] = useState<string | null>(null);
  const [levelFilter, setLevelFilter] = useState<'all' | LogLevel>('all');
  const [windowFilter, setWindowFilter] = useState('1440');
  const [serverQueryInput, setServerQueryInput] = useState('');
  const [serverQuery, setServerQuery] = useState('');
  const [autoRefresh, setAutoRefresh] = useState(false);
  const autoRefreshRef = useRef(false);

  // Digitar não dispara uma requisição por tecla: aplica após 400 ms ou Enter.
  useEffect(() => {
    const trimmed = serverQueryInput.trim();
    if (!trimmed) {
      setServerQuery('');
      return undefined;
    }
    const timer = window.setTimeout(() => setServerQuery(trimmed), 400);
    return () => window.clearTimeout(timer);
  }, [serverQueryInput]);

  const loadServerLogs = useCallback(
    async (silent = false) => {
      if (!silent) setServerLoading(true);
      if (!silent) setServerError(null);
      try {
        const params = new URLSearchParams({
          level: levelFilter,
          limit: '300',
          sinceMinutes: windowFilter,
        });
        if (serverQuery.trim()) params.set('q', serverQuery.trim());
        const res = await apiFetch<ServerLogResponse>(`/api/admin/logs/server?${params.toString()}`);
        setServerItems(res.items);
        setServerMeta(res);
      } catch (err) {
        if (!silent) {
          const message =
            err instanceof Error ? err.message : 'Erro ao carregar logs do servidor.';
          setServerError(message);
          onToast('error', message);
        }
      } finally {
        if (!silent) setServerLoading(false);
      }
    },
    [levelFilter, windowFilter, serverQuery, onToast]
  );

  useEffect(() => {
    if (tab !== 'server') return;
    loadServerLogs();
  }, [tab, loadServerLogs]);

  useEffect(() => {
    autoRefreshRef.current = autoRefresh;
  }, [autoRefresh]);

  useEffect(() => {
    if (!autoRefresh || tab !== 'server') return undefined;
    const timer = window.setInterval(() => {
      if (autoRefreshRef.current) void loadServerLogs(true);
    }, 10_000);
    return () => window.clearInterval(timer);
  }, [autoRefresh, tab, loadServerLogs]);

  const levelCounts = useMemo(() => {
    const counts: Record<LogLevel, number> = { info: 0, warn: 0, error: 0 };
    for (const item of serverItems) counts[item.level] = (counts[item.level] || 0) + 1;
    return counts;
  }, [serverItems]);

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 className="text-lg font-bold text-[#e6ebff] font-display">Auditoria</h2>
          <p className="text-xs text-[#8b93b0] mt-0.5">
            Mutações administrativas no banco e linhas técnicas do servidor, com filtro e exportação.
          </p>
        </div>
        <div className="inline-flex rounded-xl border border-[#232b42] bg-[#141a2a] p-1">
          <button
            type="button"
            onClick={() => setTab('audit')}
            className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium cursor-pointer ${
              tab === 'audit' ? 'bg-[#ffd23f] text-[#0a0d14]' : 'text-[#8b93b0] hover:text-[#e6ebff]'
            }`}
          >
            <ShieldCheck className="w-3.5 h-3.5" />
            Banco (auditoria)
          </button>
          <button
            type="button"
            onClick={() => setTab('server')}
            className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium cursor-pointer ${
              tab === 'server' ? 'bg-[#ffd23f] text-[#0a0d14]' : 'text-[#8b93b0] hover:text-[#e6ebff]'
            }`}
          >
            <Server className="w-3.5 h-3.5" />
            Servidor
            {serverMeta?.truncated ? (
              <span className="w-1.5 h-1.5 rounded-full bg-[#ff4757]" aria-label="Resultado truncado" />
            ) : null}
          </button>
        </div>
      </div>

      {tab === 'audit' ? (
        <>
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
              aria-label="Data inicial"
              className="bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
            />
            <input
              type="date"
              value={toDate}
              onChange={(e) => setToDate(e.target.value)}
              aria-label="Data final"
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
            ) : auditError ? (
              <div role="alert" className="p-6 text-center">
                <p className="text-sm font-semibold text-[#ff4757]">
                  Não foi possível carregar a auditoria.
                </p>
                <p className="mt-1 text-xs text-[#8b93b0]">{auditError}</p>
                <button
                  type="button"
                  onClick={() => loadLogs(page)}
                  className="mt-3 px-3 py-1.5 rounded-lg border border-[#ff4757]/60 text-[#ff4757] text-xs font-semibold cursor-pointer"
                >
                  Tentar novamente
                </button>
              </div>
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
        </>
      ) : (
        <>
          <div className="bg-[#141a2a] border border-[#232b42] rounded-xl p-4 space-y-3">
            <div className="flex flex-wrap items-center gap-2">
              <div className="relative flex-1 min-w-[200px]">
                <Search className="w-4 h-4 text-[#8b93b0] absolute left-3 top-2.5" />
                <input
                  value={serverQueryInput}
                  onChange={(e) => setServerQueryInput(e.target.value)}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter') setServerQuery(serverQueryInput.trim());
                  }}
                  placeholder="Buscar evento, rota, ator ou requestId..."
                  className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg pl-9 pr-3 py-2 text-xs text-[#e6ebff]"
                />
              </div>
              <select
                value={levelFilter}
                onChange={(e) => setLevelFilter(e.target.value as 'all' | LogLevel)}
                aria-label="Nível do log"
                className="bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
              >
                <option value="all">Todos os níveis</option>
                <option value="error">Erros</option>
                <option value="warn">Avisos</option>
                <option value="info">Informação</option>
              </select>
              <select
                value={windowFilter}
                onChange={(e) => setWindowFilter(e.target.value)}
                aria-label="Janela de tempo"
                className="bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
              >
                <option value="15">Últimos 15 min</option>
                <option value="60">Última hora</option>
                <option value="360">Últimas 6 horas</option>
                <option value="1440">Últimas 24 horas</option>
                <option value="10080">Últimos 7 dias</option>
              </select>
              <button
                type="button"
                onClick={() => {
                  if (serverQueryInput.trim() !== serverQuery) {
                    setServerQuery(serverQueryInput.trim());
                  } else {
                    loadServerLogs();
                  }
                }}
                disabled={serverLoading}
                className="inline-flex items-center gap-1.5 px-3 py-2 rounded-lg bg-[#ffd23f] text-[#0a0d14] text-xs font-semibold disabled:opacity-50 cursor-pointer"
              >
                <RefreshCw className={`w-3.5 h-3.5 ${serverLoading ? 'animate-spin' : ''}`} />
                Atualizar
              </button>
              <DownloadLogsButton items={serverItems} />
            </div>

            <div className="flex flex-wrap items-center gap-3 text-[11px] text-[#8b93b0]">
              <span className="inline-flex items-center gap-1.5">
                <span className="w-2 h-2 rounded-full bg-[#4a9eff]" /> {levelCounts.info} info
              </span>
              <span className="inline-flex items-center gap-1.5">
                <span className="w-2 h-2 rounded-full bg-[#ffd23f]" /> {levelCounts.warn} aviso
              </span>
              <span className="inline-flex items-center gap-1.5">
                <span className="w-2 h-2 rounded-full bg-[#ff4757]" /> {levelCounts.error} erro
              </span>
              <label className="inline-flex items-center gap-2 cursor-pointer select-none">
                <input
                  type="checkbox"
                  checked={autoRefresh}
                  onChange={(e) => setAutoRefresh(e.target.checked)}
                  className="accent-[#ffd23f]"
                />
                Atualizar a cada 10 s
              </label>
              {serverMeta ? (
                <span className="ml-auto">
                  {serverMeta.items.length} linha(s) · arquivos: {serverMeta.files.join(', ') || '—'} ·
                  retenção {serverMeta.retentionDays} dia(s)
                  {serverMeta.truncated ? ' · resultado truncado' : ''}
                </span>
              ) : null}
            </div>
          </div>

          <div className="bg-[#141a2a] border border-[#232b42] rounded-xl overflow-hidden">
            {serverLoading ? (
              <TableSkeleton rows={8} cols={4} />
            ) : serverError ? (
              <div role="alert" className="p-6 text-center">
                <p className="text-sm font-semibold text-[#ff4757]">
                  Não foi possível carregar os logs do servidor.
                </p>
                <p className="mt-1 text-xs text-[#8b93b0]">{serverError}</p>
                <button
                  type="button"
                  onClick={() => loadServerLogs()}
                  className="mt-3 px-3 py-1.5 rounded-lg border border-[#ff4757]/60 text-[#ff4757] text-xs font-semibold cursor-pointer"
                >
                  Tentar novamente
                </button>
              </div>
            ) : serverItems.length === 0 ? (
              <EmptyState
                title="Nenhuma linha de servidor"
                description="Aumente a janela de tempo ou limpe a busca. Os logs ficam em painel/data/logs."
              />
            ) : (
              <ul className="divide-y divide-[#232b42]">
                {serverItems.map((entry, index) => (
                  <li key={`${entry.ts}-${entry.requestId || index}`} className="px-4 py-3">
                    <div className="flex flex-wrap items-center gap-2">
                      <span
                        className={`px-2 py-0.5 rounded-md border text-[10px] font-semibold uppercase tracking-wide ${LEVEL_STYLE[entry.level] || LEVEL_STYLE.info}`}
                      >
                        {entry.level}
                      </span>
                      <span className="font-mono text-xs text-[#ffd23f]">{entry.event}</span>
                      <span className="font-mono text-[11px] text-[#8b93b0]">
                        {formatDateTimeRO(entry.ts)}
                      </span>
                      {entry.status ? (
                        <span
                          className={`font-mono text-[11px] ${
                            Number(entry.status) >= 500
                              ? 'text-[#ff6b78]'
                              : Number(entry.status) >= 400
                                ? 'text-[#ffd23f]'
                                : 'text-[#6cb6ff]'
                          }`}
                        >
                          HTTP {String(entry.status)}
                        </span>
                      ) : null}
                      {entry.durationMs !== undefined ? (
                        <span className="font-mono text-[11px] text-[#8b93b0]">
                          {String(entry.durationMs)} ms
                        </span>
                      ) : null}
                    </div>
                    {entry.msg || entry.path ? (
                      <p className="mt-1 text-xs text-[#c7cee6] break-words">
                        {entry.msg || ''}
                        {entry.msg && entry.path ? ' · ' : ''}
                        {entry.path ? (
                          <span className="font-mono text-[#8b93b0]">
                            {entry.method ? `${String(entry.method)} ` : ''}
                            {String(entry.path)}
                          </span>
                        ) : null}
                      </p>
                    ) : null}
                    <div className="mt-1 flex flex-wrap items-center gap-x-3 gap-y-1 text-[11px] text-[#8b93b0]">
                      {entry.actor ? <span>ator: {String(entry.actor)}</span> : null}
                      {entry.role ? <span>papel: {String(entry.role)}</span> : null}
                      {entry.ip ? <span>ip: {String(entry.ip)}</span> : null}
                      {entry.requestId ? (
                        <span className="font-mono">req: {String(entry.requestId)}</span>
                      ) : null}
                    </div>
                    <details className="mt-1.5">
                      <summary className="text-[11px] text-[#8b93b0] hover:text-[#e6ebff] cursor-pointer select-none">
                        Detalhes técnicos
                      </summary>
                      <pre className="mt-1.5 max-h-64 overflow-auto rounded-lg bg-[#0a0d14] border border-[#232b42] p-3 text-[11px] text-[#c7cee6] whitespace-pre-wrap break-words">
                        {JSON.stringify(entry, null, 2)}
                      </pre>
                    </details>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </>
      )}
    </div>
  );
}
