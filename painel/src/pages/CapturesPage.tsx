import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { Camera, RefreshCw, Trash2, X } from 'lucide-react';
import { ApiError, apiFetch } from '../lib/api';
import { formatBRL } from '../../shared/rodapro';

interface CaptureRow {
  id: string;
  driver_id: string | null;
  platform_name: string;
  fare_brl: number;
  total_km: number;
  duration_minutes: number;
  action: string;
  reason: string;
  width: number;
  height: number;
  captured_at: string;
  created_at: string;
  driver_username: string | null;
  driver_full_name: string | null;
}

interface DriverOption {
  id: string;
  full_name: string;
  username: string;
}

function formatDateTime(iso: string): string {
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  return d.toLocaleString('pt-BR', { dateStyle: 'short', timeStyle: 'short' });
}

export function CapturesPage({
  onToast,
}: {
  onToast: (type: 'success' | 'error' | 'info', text: string) => void;
}) {
  const [items, setItems] = useState<CaptureRow[]>([]);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(1);
  const [loading, setLoading] = useState(true);
  const [platform, setPlatform] = useState('');
  const [preview, setPreview] = useState<CaptureRow | null>(null);
  const [drivers, setDrivers] = useState<DriverOption[]>([]);
  const [driversError, setDriversError] = useState<string | null>(null);
  const [driversReloadKey, setDriversReloadKey] = useState(0);
  const [driverId, setDriverId] = useState('all');

  const pageSize = driverId === 'all' ? 300 : 24;

  useEffect(() => {
    let alive = true;
    setDriversError(null);
    apiFetch<{ items: DriverOption[] }>('/api/admin/drivers/options')
      .then((res) => {
        if (alive) setDrivers(res.items || []);
      })
      .catch((err) => {
        if (!alive) return;
        const message =
          err instanceof ApiError ? err.message : 'Erro ao carregar a lista de motoristas.';
        setDrivers([]);
        setDriversError(message);
        onToast('error', message);
      });
    return () => {
      alive = false;
    };
  }, [driversReloadKey, onToast]);

  const load = useCallback(
    async (targetPage: number) => {
      setLoading(true);
      try {
        const params = new URLSearchParams({
          page: String(targetPage),
          pageSize: String(pageSize),
        });
        if (driverId !== 'all') params.set('driverId', driverId);
        if (platform) params.set('platform', platform);
        const res = await apiFetch<{ total: number; items: CaptureRow[] }>(
          `/api/admin/captures?${params.toString()}`
        );
        setItems(res.items);
        setTotal(res.total);
        setPage(targetPage);
      } catch (err) {
        onToast('error', err instanceof ApiError ? err.message : 'Erro ao carregar prints.');
      } finally {
        setLoading(false);
      }
    },
    [driverId, pageSize, platform, onToast]
  );

  useEffect(() => {
    load(1);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [driverId, platform]);

  async function handleDelete(row: CaptureRow) {
    if (!window.confirm(`Excluir o print de ${row.platform_name}?`)) return;
    try {
      await apiFetch(`/api/admin/captures/${row.id}`, { method: 'DELETE' });
      onToast('info', 'Print excluído.');
      load(page);
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao excluir print.');
    }
  }

  async function handleClearAll() {
    if (
      !window.confirm(
        'Apagar TODOS os prints e candidatos de plataforma? Use isso antes de recomeçar o cadastro das plataformas.'
      )
    ) {
      return;
    }
    try {
      const res = await apiFetch<{ captures: number; candidates: number }>('/api/admin/captures', {
        method: 'DELETE',
      });
      onToast('info', `${res.captures} print(s) e ${res.candidates} candidato(s) apagados.`);
      load(1);
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao apagar prints.');
    }
  }

  const groups = useMemo(() => {
    const map = new Map<
      string,
      { key: string; name: string; username: string; items: CaptureRow[] }
    >();
    for (const row of items) {
      const key = row.driver_id || 'sem-motorista';
      const current = map.get(key) || {
        key,
        name: row.driver_full_name || row.driver_username || 'Motorista não identificado',
        username: row.driver_username || '',
        items: [],
      };
      current.items.push(row);
      map.set(key, current);
    }
    return Array.from(map.values());
  }, [items]);

  const platformOptions = Array.from(new Set(items.map((i) => i.platform_name))).sort();
  const totalPages = Math.max(1, Math.ceil(total / pageSize));

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-lg font-semibold text-[#e6ebff] flex items-center gap-2">
            <Camera className="w-5 h-5 text-[#ffd23f]" />
            Prints das Ofertas
          </h2>
          <p className="text-xs text-[#8b93b0]">
            Prints do card da oferta e do card pós-aceite, agrupados por motorista. Use só para
            cadastrar/validar plataformas.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <select
            value={driverId}
            onChange={(e) => {
              setDriverId(e.target.value);
              setPlatform('');
            }}
            className="bg-[#141a2a] border border-[#232b42] rounded-lg px-3 py-1.5 text-xs text-[#e6ebff] max-w-[240px]"
          >
            <option value="all">Todos os motoristas (agrupado)</option>
            {drivers.map((d) => (
              <option key={d.id} value={d.id}>
                {d.full_name} (@{d.username})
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
          <select
            value={platform}
            onChange={(e) => setPlatform(e.target.value)}
            className="bg-[#141a2a] border border-[#232b42] rounded-lg px-3 py-1.5 text-xs text-[#e6ebff] disabled:opacity-50"
          >
            <option value="">Todas as plataformas</option>
            {platformOptions.map((p) => (
              <option key={p} value={p}>
                {p}
              </option>
            ))}
          </select>
          <button
            type="button"
            onClick={handleClearAll}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-[#232b42] hover:border-[#ff4757]/60 text-xs font-medium text-[#e6ebff] hover:text-[#ff4757] cursor-pointer"
          >
            <Trash2 className="w-3.5 h-3.5" />
            Apagar todos
          </button>
          <button
            type="button"
            onClick={() => load(page)}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-[#232b42] hover:border-[#ffd23f]/50 text-xs font-medium text-[#e6ebff] hover:text-[#ffd23f] cursor-pointer"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            Atualizar
          </button>
        </div>
      </div>

      {loading && items.length === 0 ? (
        <div className="text-xs text-[#8b93b0] py-10 text-center">Carregando prints...</div>
      ) : items.length === 0 ? (
        <div className="bg-[#141a2a] border border-[#232b42] rounded-xl p-8 text-center">
          <Camera className="w-8 h-8 text-[#8b93b0] mx-auto mb-2" />
          <p className="text-sm text-[#e6ebff]">Nenhum print recebido ainda.</p>
          <p className="text-xs text-[#8b93b0] mt-1">
            O app envia o card da oferta e o card pós-aceite quando a captura está liberada em
            Configurações do app.
          </p>
        </div>
      ) : (
        <div className="space-y-6">
          {groups.map((group) => (
            <section key={group.key} className="space-y-2">
              <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[#232b42] pb-2">
                <div className="flex items-center gap-2 min-w-0">
                  <Camera className="w-4 h-4 text-[#ffd23f] shrink-0" />
                  <p className="text-sm font-semibold text-[#e6ebff] truncate">{group.name}</p>
                  {group.username && (
                    <span className="text-[11px] text-[#8b93b0] truncate">@{group.username}</span>
                  )}
                </div>
                <span className="text-[11px] text-[#8b93b0]">
                  {group.items.length} print(s)
                </span>
              </div>
              <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-3 gap-3">
                {group.items.map((row) => (
                  <div
                    key={row.id}
                    className="bg-[#141a2a] border border-[#232b42] rounded-xl overflow-hidden"
                  >
                    <button
                      type="button"
                      onClick={() => setPreview(row)}
                      className="block w-full h-44 bg-[#0a0d14] cursor-pointer"
                      title="Ampliar print"
                    >
                      <img
                        src={`/api/admin/captures/${row.id}/image`}
                        alt={`Print ${row.platform_name}`}
                        loading="lazy"
                        className="w-full h-full object-cover"
                      />
                    </button>
                    <div className="p-3 space-y-1">
                      <div className="flex items-center justify-between gap-2">
                        <span className="text-xs font-semibold text-[#e6ebff]">
                          {row.platform_name}
                        </span>
                        <span className="text-xs font-bold text-[#25D366]">
                          {formatBRL(row.fare_brl)}
                        </span>
                      </div>
                      <div className="text-[11px] text-[#8b93b0]">
                        {row.total_km.toFixed(1)} km • {row.duration_minutes} min •{' '}
                        {formatDateTime(row.captured_at)}
                      </div>
                      <div className="flex items-center justify-between pt-1">
                        <span className="text-[10px] uppercase tracking-wide text-[#ffd23f]">
                          {row.action || 'CAPTURA'}
                        </span>
                        <button
                          type="button"
                          onClick={() => handleDelete(row)}
                          className="p-1 rounded border border-[#232b42] hover:border-[#ff4757] text-[#8b93b0] hover:text-[#ff4757] cursor-pointer"
                          title="Excluir print"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            </section>
          ))}
        </div>
      )}

      {totalPages > 1 && (
        <div className="flex items-center justify-center gap-3 pt-2">
          <button
            type="button"
            disabled={page <= 1}
            onClick={() => load(page - 1)}
            className="px-3 py-1.5 rounded-lg border border-[#232b42] text-xs text-[#e6ebff] disabled:opacity-40 cursor-pointer"
          >
            Anterior
          </button>
          <span className="text-xs text-[#8b93b0]">
            {page} / {totalPages}
          </span>
          <button
            type="button"
            disabled={page >= totalPages}
            onClick={() => load(page + 1)}
            className="px-3 py-1.5 rounded-lg border border-[#232b42] text-xs text-[#e6ebff] disabled:opacity-40 cursor-pointer"
          >
            Próxima
          </button>
        </div>
      )}

      {preview && (
        <div
          className="fixed inset-0 z-50 bg-black/80 flex items-center justify-center p-4"
          onClick={() => setPreview(null)}
        >
          <div
            className="relative max-w-3xl w-full bg-[#141a2a] border border-[#232b42] rounded-xl overflow-hidden"
            onClick={(e) => e.stopPropagation()}
          >
            <button
              type="button"
              onClick={() => setPreview(null)}
              className="absolute top-2 right-2 z-10 p-1.5 rounded-full bg-black/60 text-white cursor-pointer"
              title="Fechar"
            >
              <X className="w-4 h-4" />
            </button>
            <img
              src={`/api/admin/captures/${preview.id}/image`}
              alt={`Print ${preview.platform_name}`}
              className="w-full max-h-[75vh] object-contain bg-black"
            />
            <div className="p-3 text-xs text-[#8b93b0] flex flex-wrap gap-x-4 gap-y-1">
              <span className="text-[#e6ebff] font-semibold">{preview.platform_name}</span>
              <span>{formatBRL(preview.fare_brl)}</span>
              <span>
                {preview.total_km.toFixed(1)} km • {preview.duration_minutes} min
              </span>
              <span>{formatDateTime(preview.captured_at)}</span>
              <span>{preview.driver_full_name || preview.driver_username || '—'}</span>
              {preview.reason && <span className="basis-full">{preview.reason}</span>}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
