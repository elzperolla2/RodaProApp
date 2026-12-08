import React, { useEffect, useState } from 'react';
import {
  Ban,
  CalendarPlus,
  Copy,
  Download,
  KeyRound,
  Layers,
  RefreshCw,
  RotateCcw,
  Search,
  Trash2,
  Unlink,
} from 'lucide-react';
import { ApiError, apiFetch } from '../lib/api';
import {
  AdminRole,
  LICENSE_PLANS,
  LicensePlan,
  canDeleteLicense,
  formatBRL,
  formatDateRO,
} from '../../shared/rodapro';
import {
  EmptyState,
  Modal,
  Pagination,
  StatusLabel,
  TableSkeleton,
} from '../components/ui';

interface LicenseRow {
  id: string;
  key_prefix: string;
  plan: LicensePlan;
  duration_days: number | null;
  seats: number;
  status: 'unused' | 'active' | 'expired' | 'revoked';
  bound_devices: string;
  bound_at: string | null;
  expiry_ts: number | null;
  revoked: number;
  revoked_reason: string | null;
  client_name: string | null;
  client_phone: string | null;
  client_email: string | null;
  robot_enabled: number;
  price_brl: number | null;
  discounted_price_brl: number | null;
  notes: string | null;
  created_by_name: string | null;
  affiliate_name: string | null;
  driver_id: string | null;
  driver_username: string | null;
  driver_full_name: string | null;
  created_at: string;
}

export function LicensesPage({
  role,
  onToast,
}: {
  role: AdminRole;
  onToast: (type: 'success' | 'error' | 'info', text: string) => void;
}) {
  const [items, setItems] = useState<LicenseRow[]>([]);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(1);
  const [loading, setLoading] = useState(true);
  const [affiliates, setAffiliates] = useState<Array<{ id: string; name: string }>>([]);
  const [affiliatesError, setAffiliatesError] = useState<string | null>(null);
  const [affiliatesReloadKey, setAffiliatesReloadKey] = useState(0);

  const [statusFilter, setStatusFilter] = useState('all');
  const [planFilter, setPlanFilter] = useState('all');
  const [expiringDays, setExpiringDays] = useState('');
  const [search, setSearch] = useState('');

  // Modal Gerar Chave (§3)
  const [createOpen, setCreateOpen] = useState(false);
  const [form, setForm] = useState({
    clientName: '',
    clientPhone: '',
    clientEmail: '',
    machineId: '',
    plan: 'monthly' as LicensePlan,
    durationDays: '30',
    seats: '1',
    priceBrl: '49.90',
    discountedPriceBrl: '',
    notes: '',
    affiliateId: '',
    robotEnabled: true,
  });

  // Modal Lote
  const [bulkOpen, setBulkOpen] = useState(false);
  const [bulkForm, setBulkForm] = useState({
    count: '5',
    plan: 'monthly' as LicensePlan,
    priceBrl: '49.90',
    notes: 'Lote comercial RodaNorte',
    robotEnabled: true,
  });

  // Modal Exibição Única da Chave Gerada
  const [generatedKeys, setGeneratedKeys] = useState<
    Array<{ rawKey: string; keyPrefix: string; plan: string; clientName?: string | null }>
  >([]);

  // Modal Revogar / Estender / Converter
  const [revokeTarget, setRevokeTarget] = useState<LicenseRow | null>(null);
  const [revokeReason, setRevokeReason] = useState('Solicitação administrativa');
  const [extendTarget, setExtendTarget] = useState<LicenseRow | null>(null);
  const [extendDays, setExtendDays] = useState('30');
  const [convertTarget, setConvertTarget] = useState<LicenseRow | null>(null);
  const [convertPlan, setConvertPlan] = useState<LicensePlan>('yearly');

  async function loadLicenses(targetPage = page) {
    setLoading(true);
    try {
      const params = new URLSearchParams({
        page: String(targetPage),
        pageSize: '25',
        status: statusFilter,
        plan: planFilter,
        search,
      });
      if (expiringDays) params.set('expiringDays', expiringDays);

      const res = await apiFetch<{ items: LicenseRow[]; total: number }>(
        `/api/admin/licenses?${params.toString()}`
      );
      setItems(res.items);
      setTotal(res.total);
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao listar licenças.');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    loadLicenses(page);
  }, [page, statusFilter, planFilter, expiringDays]);

  useEffect(() => {
    let alive = true;
    setAffiliatesError(null);
    apiFetch<{ items: Array<{ id: string; name: string }> }>('/api/admin/affiliates')
      .then((r) => {
        if (alive) setAffiliates(r.items);
      })
      .catch((err) => {
        if (!alive) return;
        setAffiliates([]);
        setAffiliatesError(
          err instanceof Error ? err.message : 'Erro ao carregar a lista de afiliados.'
        );
      });
    return () => {
      alive = false;
    };
  }, [affiliatesReloadKey]);

  async function handleGenerateKey(e: React.FormEvent) {
    e.preventDefault();
    try {
      const res = await apiFetch<{
        rawKey: string;
        keyPrefix: string;
        plan: string;
        clientName?: string | null;
      }>('/api/admin/licenses', {
        method: 'POST',
        body: JSON.stringify({
          ...form,
          durationDays: form.plan === 'custom' ? Number(form.durationDays) : undefined,
          seats: Number(form.seats || 1),
        }),
      });
      setCreateOpen(false);
      setGeneratedKeys([res]);
      loadLicenses(1);
      onToast('success', `Chave ${res.keyPrefix} gerada com checksum Crockford Base32.`);
    } catch (err) {
      onToast('error', err instanceof ApiError ? err.message : 'Falha ao gerar licença.');
    }
  }

  async function handleBulkGenerate(e: React.FormEvent) {
    e.preventDefault();
    try {
      const res = await apiFetch<{
        items: Array<{ rawKey: string; keyPrefix: string }>;
      }>('/api/admin/licenses/bulk', {
        method: 'POST',
        body: JSON.stringify({
          count: Number(bulkForm.count),
          plan: bulkForm.plan,
          priceBrl: bulkForm.priceBrl,
          notes: bulkForm.notes,
          robotEnabled: bulkForm.robotEnabled,
        }),
      });
      setBulkOpen(false);
      setGeneratedKeys(res.items.map((k) => ({ ...k, plan: bulkForm.plan })));
      loadLicenses(1);
      onToast('success', `${res.items.length} chaves geradas em lote.`);
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Falha ao gerar lote.');
    }
  }

  async function handleRevoke(e: React.FormEvent) {
    e.preventDefault();
    if (!revokeTarget) return;
    try {
      await apiFetch(`/api/admin/licenses/${revokeTarget.id}/revoke`, {
        method: 'POST',
        body: JSON.stringify({ reason: revokeReason }),
      });
      onToast('info', `Chave ${revokeTarget.key_prefix} revogada.`);
      setRevokeTarget(null);
      loadLicenses(page);
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao revogar.');
    }
  }

  async function handleExtend(e: React.FormEvent) {
    e.preventDefault();
    if (!extendTarget) return;
    try {
      await apiFetch(`/api/admin/licenses/${extendTarget.id}/extend`, {
        method: 'POST',
        body: JSON.stringify({ days: Number(extendDays) }),
      });
      onToast('success', `Validade da chave ${extendTarget.key_prefix} estendida em ${extendDays} dias.`);
      setExtendTarget(null);
      loadLicenses(page);
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao estender.');
    }
  }

  async function handleConvert(e: React.FormEvent) {
    e.preventDefault();
    if (!convertTarget) return;
    try {
      await apiFetch(`/api/admin/licenses/${convertTarget.id}/convert`, {
        method: 'POST',
        body: JSON.stringify({ plan: convertPlan }),
      });
      onToast('success', `Plano da chave ${convertTarget.key_prefix} convertido.`);
      setConvertTarget(null);
      loadLicenses(page);
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao converter plano.');
    }
  }

  async function handleRebind(lic: LicenseRow) {
    try {
      await apiFetch(`/api/admin/licenses/${lic.id}/rebind`, { method: 'POST', body: '{}' });
      onToast('info', `Dispositivos desvinculados de ${lic.key_prefix}. Pronta para novo aparelho.`);
      loadLicenses(page);
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao desvincular.');
    }
  }

  // Liberar no ADM: desfaz a revogacao. O app sai do bloqueio no proximo
  // heartbeat (~1 min) sem o motorista precisar fazer nada.
  async function handleRestore(lic: LicenseRow) {
    try {
      await apiFetch(`/api/admin/licenses/${lic.id}/restore`, { method: 'POST', body: '{}' });
      onToast('success', `${lic.key_prefix} reativada. O app sai do bloqueio no proximo heartbeat.`);
      loadLicenses(page);
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao reativar.');
    }
  }

  async function handleDelete(lic: LicenseRow) {
    try {
      await apiFetch(`/api/admin/licenses/${lic.id}`, { method: 'DELETE' });
      onToast('info', `Licença ${lic.key_prefix} excluída.`);
      loadLicenses(page);
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao excluir.');
    }
  }

  function downloadGeneratedCsv() {
    const csv = [
      'ChaveCompleta,Prefixo,Plano,Cliente',
      ...generatedKeys.map((k) => `"${k.rawKey}","${k.keyPrefix}","${k.plan}","${k.clientName || ''}"`),
    ].join('\n');
    const blob = new Blob(['\uFEFF' + csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `rodapro-chaves-${Date.now()}.csv`;
    a.click();
    URL.revokeObjectURL(url);
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="text-lg font-bold text-[#e6ebff] font-display">
            Licenças Criptográficas (RA-XXXXX)
          </h2>
          <p className="text-xs text-[#8b93b0] mt-0.5">
            115 bits de entropia · Crockford Base32 · Checksum mod 1024 · Armazenamento exclusivo por hash SHA-256
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <a
            href="/api/admin/licenses/export"
            className="inline-flex items-center gap-1.5 px-3 py-2 rounded-lg border border-[#232b42] bg-[#141a2a] hover:border-[#4a9eff] text-xs font-medium text-[#e6ebff] whitespace-nowrap"
          >
            <Download className="w-3.5 h-3.5" />
            <span>Exportar CSV</span>
          </a>
          <button
            type="button"
            onClick={() => setBulkOpen(true)}
            className="inline-flex items-center gap-1.5 px-3 py-2 rounded-lg border border-[#232b42] bg-[#141a2a] hover:border-[#ffd23f] text-xs font-medium text-[#e6ebff] whitespace-nowrap cursor-pointer"
          >
            <Layers className="w-3.5 h-3.5" />
            <span>Gerar Lote</span>
          </button>
          <button
            type="button"
            onClick={() => setCreateOpen(true)}
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-lg bg-[#ffd23f] hover:bg-[#ffd23f]/90 text-[#0a0d14] text-xs font-semibold whitespace-nowrap cursor-pointer"
          >
            <KeyRound className="w-3.5 h-3.5" />
            <span>Gerar Chave</span>
          </button>
        </div>
      </div>

      {/* Filters */}
      <div className="bg-[#141a2a] border border-[#232b42] rounded-xl p-4 flex flex-wrap items-center gap-3">
        <div className="relative flex-1 min-w-[200px]">
          <Search className="w-4 h-4 text-[#8b93b0] absolute left-3 top-2.5" />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Enter') {
                setPage(1);
                loadLicenses(1);
              }
            }}
            placeholder="Prefixo RA-XXXXX, cliente, telefone..."
            className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg pl-9 pr-3 py-2 text-xs text-[#e6ebff] focus:border-[#ffd23f] focus:outline-none"
          />
        </div>

        <select
          value={statusFilter}
          onChange={(e) => {
            setStatusFilter(e.target.value);
            setPage(1);
          }}
          className="bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
        >
          <option value="all">Todos os status</option>
          <option value="unused">Disponível (unused)</option>
          <option value="active">Ativa</option>
          <option value="expired">Expirada</option>
          <option value="revoked">Revogada</option>
        </select>

        <select
          value={planFilter}
          onChange={(e) => {
            setPlanFilter(e.target.value);
            setPage(1);
          }}
          className="bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
        >
          <option value="all">Todos os planos</option>
          {LICENSE_PLANS.map((p) => (
            <option key={p.id} value={p.id}>
              {p.label}
            </option>
          ))}
        </select>

        <select
          value={expiringDays}
          onChange={(e) => {
            setExpiringDays(e.target.value);
            setPage(1);
          }}
          className="bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
        >
          <option value="">Qualquer expiração</option>
          <option value="3">Expira em 3 dias</option>
          <option value="7">Expira em 7 dias</option>
          <option value="30">Expira em 30 dias</option>
        </select>

        <button
          type="button"
          onClick={() => {
            setPage(1);
            loadLicenses(1);
          }}
          className="px-3.5 py-2 rounded-lg border border-[#232b42] hover:border-[#4a9eff] text-xs font-medium text-[#e6ebff] cursor-pointer"
        >
          Buscar
        </button>
      </div>

      {/* Cards (mobile) */}
      <div className="sm:hidden space-y-3">
        {loading ? (
          <div className="text-xs text-[#8b93b0] py-8 text-center">Carregando licenças...</div>
        ) : items.length === 0 ? (
          <EmptyState
            title="Nenhuma licença encontrada"
            description="Gere uma nova chave de licença ou ajuste os filtros."
          />
        ) : (
          items.map((lic) => {
            let boundCount = 0;
            try {
              boundCount = (JSON.parse(lic.bound_devices || '[]') as string[]).length;
            } catch {
              boundCount = 0;
            }
            const planMeta = LICENSE_PLANS.find((p) => p.id === lic.plan);
            return (
              <div
                key={lic.id}
                className="bg-[#141a2a] border border-[#232b42] rounded-xl p-4 space-y-2.5"
              >
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <p className="font-mono font-semibold text-[#ffd23f]">{lic.key_prefix}</p>
                    <p className="text-[11px] text-[#8b93b0]">
                      {lic.created_by_name || 'Sistema'}
                    </p>
                  </div>
                  <StatusLabel
                    tone={
                      lic.status === 'active'
                        ? 'green'
                        : lic.status === 'unused'
                        ? 'blue'
                        : lic.status === 'expired'
                        ? 'amber'
                        : 'red'
                    }
                    label={lic.status}
                  />
                </div>
                <div className="flex flex-wrap items-center gap-2 text-xs">
                  <span className="text-[#e6ebff]">{planMeta?.label || lic.plan}</span>
                  <span className="font-mono text-[#8b93b0]">
                    {formatBRL(lic.discounted_price_brl ?? lic.price_brl ?? 0)}
                  </span>
                  <span
                    className={`rounded-full border px-2 py-0.5 text-[10px] ${
                      lic.robot_enabled
                        ? 'border-[#25D366]/40 text-[#25D366]'
                        : 'border-[#232b42] text-[#8b93b0]'
                    }`}
                  >
                    Robô {lic.robot_enabled ? 'on' : 'off'}
                  </span>
                </div>
                <div className="text-xs text-[#e6ebff]">
                  {lic.client_name || 'Sem cliente'}
                  <span className="block text-[11px] text-[#8b93b0]">
                    {lic.client_phone || lic.client_email || 'Sem contato'}
                  </span>
                </div>
                <div className="text-[11px] text-[#8b93b0]">
                  {lic.driver_username ? (
                    <>
                      @{lic.driver_username}
                      {lic.driver_full_name ? ` · ${lic.driver_full_name}` : ''}
                    </>
                  ) : (
                    'Sem conta vinculada — aguardando resgate'
                  )}
                  <span className="block mt-0.5">
                    {lic.expiry_ts
                      ? `Expira ${formatDateRO(lic.expiry_ts * 1000)}`
                      : 'Vitalícia / não ativada'}{' '}
                    · {boundCount}/{lic.seats} aparelho(s)
                  </span>
                </div>
                <div className="flex flex-wrap gap-1.5 pt-1">
                  <button
                    type="button"
                    onClick={() => {
                      setExtendTarget(lic);
                      setExtendDays('30');
                    }}
                    className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded border border-[#232b42] text-[11px] text-[#e6ebff]"
                  >
                    <CalendarPlus className="w-3.5 h-3.5" /> Estender
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      setConvertTarget(lic);
                      setConvertPlan(lic.plan);
                    }}
                    className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded border border-[#232b42] text-[11px] text-[#e6ebff]"
                  >
                    <RefreshCw className="w-3.5 h-3.5" /> Plano
                  </button>
                  <button
                    type="button"
                    onClick={() => handleRebind(lic)}
                    className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded border border-[#232b42] text-[11px] text-[#e6ebff]"
                  >
                    <Unlink className="w-3.5 h-3.5" /> Aparelho
                  </button>
                  {!lic.revoked ? (
                    <button
                      type="button"
                      onClick={() => setRevokeTarget(lic)}
                      className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded border border-[#ff4757]/40 text-[11px] text-[#ff6b81]"
                    >
                      <Ban className="w-3.5 h-3.5" /> Revogar
                    </button>
                  ) : (
                    <button
                      type="button"
                      onClick={() => handleRestore(lic)}
                      className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded border border-[#25D366]/40 text-[11px] text-[#25D366]"
                    >
                      <RotateCcw className="w-3.5 h-3.5" /> Reativar
                    </button>
                  )}
                  {canDeleteLicense(role) && (
                    <button
                      type="button"
                      onClick={() => handleDelete(lic)}
                      className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded border border-[#232b42] text-[11px] text-[#8b93b0]"
                    >
                      <Trash2 className="w-3.5 h-3.5" /> Excluir
                    </button>
                  )}
                </div>
              </div>
            );
          })
        )}
      </div>

      {/* Table */}
      <div className="hidden sm:block bg-[#141a2a] border border-[#232b42] rounded-xl overflow-hidden">
        {loading ? (
          <TableSkeleton rows={6} cols={8} />
        ) : items.length === 0 ? (
          <EmptyState
            title="Nenhuma licença encontrada"
            description="Gere uma nova chave de licença ou ajuste os filtros."
          />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-[#232b42] text-[11px] font-semibold text-[#8b93b0] bg-[#0f1422]">
                  <th className="py-3 px-4">Prefixo</th>
                  <th className="py-3 px-4">Plano / Valor</th>
                  <th className="py-3 px-4">Cliente</th>
                  <th className="py-3 px-4">Conta / Aparelho</th>
                  <th className="py-3 px-4">Status</th>
                  <th className="py-3 px-4">Expira em</th>
                  <th className="py-3 px-4 text-right">Devices</th>
                  <th className="py-3 px-4 text-right">Ações</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#232b42] text-xs">
                {items.map((lic) => {
                  let boundList: string[] = [];
                  try {
                    boundList = JSON.parse(lic.bound_devices || '[]') as string[];
                  } catch {
                    boundList = [];
                  }
                  const boundCount = boundList.length;
                  const planMeta = LICENSE_PLANS.find((p) => p.id === lic.plan);
                  return (
                    <tr key={lic.id} className="hover:bg-[#0f1422]/70 transition-colors">
                      <td className="py-3 px-4">
                        <p className="font-mono font-semibold text-[#ffd23f]">{lic.key_prefix}</p>
                        <p className="text-[11px] text-[#8b93b0]">
                          {lic.created_by_name || 'Sistema'}
                        </p>
                      </td>
                      <td className="py-3 px-4">
                        <p className="text-[#e6ebff]">{planMeta?.label || lic.plan}</p>
                        <p className="text-[11px] font-mono tabular-nums text-[#8b93b0]">
                          {formatBRL(lic.discounted_price_brl ?? lic.price_brl ?? 0)}
                        </p>
                        <span
                          className={`mt-1 inline-flex rounded-full border px-2 py-0.5 text-[10px] ${
                            lic.robot_enabled
                              ? 'border-[#25D366]/40 text-[#25D366]'
                              : 'border-[#232b42] text-[#8b93b0]'
                          }`}
                        >
                          Robô {lic.robot_enabled ? 'on' : 'off'}
                        </span>
                      </td>
                      <td className="py-3 px-4">
                        <p className="text-[#e6ebff]">{lic.client_name || '—'}</p>
                        <p className="text-[11px] text-[#8b93b0]">
                          {lic.client_phone || lic.client_email || 'Sem contato'}
                        </p>
                      </td>
                      <td className="py-3 px-4">
                        {lic.driver_username ? (
                          <>
                            <p className="text-[#e6ebff]">
                              {lic.driver_full_name || lic.driver_username}
                            </p>
                            <p className="text-[11px] text-[#4a9eff]">
                              @{lic.driver_username}
                            </p>
                          </>
                        ) : (
                          <p className="text-[11px] text-[#8b93b0]">
                            Sem conta vinculada — aguardando resgate da chave no app
                          </p>
                        )}
                        {boundCount > 0 && (
                          <p
                            className="mt-1 text-[11px] font-mono text-[#8b93b0]"
                            title={boundList.join('\n')}
                          >
                            HWID {boundList[0].slice(0, 12)}…
                            {boundCount > 1 ? ` +${boundCount - 1}` : ''}
                          </p>
                        )}
                      </td>
                      <td className="py-3 px-4 whitespace-nowrap">
                        <StatusLabel
                          tone={
                            lic.status === 'active'
                              ? 'green'
                              : lic.status === 'unused'
                              ? 'blue'
                              : lic.status === 'expired'
                              ? 'amber'
                              : 'red'
                          }
                          label={lic.status}
                        />
                      </td>
                      <td className="py-3 px-4 font-mono tabular-nums text-[#8b93b0] whitespace-nowrap">
                        {lic.expiry_ts ? formatDateRO(lic.expiry_ts * 1000) : 'Vitalícia / Não ativada'}
                      </td>
                      <td className="py-3 px-4 text-right font-mono tabular-nums text-[#e6ebff]">
                        {boundCount} / {lic.seats}
                      </td>
                      <td className="py-3 px-4 text-right whitespace-nowrap">
                        <div className="inline-flex items-center gap-1">
                          <button
                            type="button"
                            onClick={() => {
                              setExtendTarget(lic);
                              setExtendDays('30');
                            }}
                            title="Estender validade"
                            className="p-1.5 rounded border border-[#232b42] hover:border-[#25D366] text-[#8b93b0] hover:text-[#25D366] cursor-pointer"
                          >
                            <CalendarPlus className="w-3.5 h-3.5" />
                          </button>
                          <button
                            type="button"
                            onClick={() => {
                              setConvertTarget(lic);
                              setConvertPlan(lic.plan);
                            }}
                            title="Converter plano"
                            className="p-1.5 rounded border border-[#232b42] hover:border-[#4a9eff] text-[#8b93b0] hover:text-[#4a9eff] cursor-pointer"
                          >
                            <RefreshCw className="w-3.5 h-3.5" />
                          </button>
                          <button
                            type="button"
                            onClick={() => handleRebind(lic)}
                            title="Desvincular aparelho (rebind)"
                            className="p-1.5 rounded border border-[#232b42] hover:border-[#ffd23f] text-[#8b93b0] hover:text-[#ffd23f] cursor-pointer"
                          >
                            <Unlink className="w-3.5 h-3.5" />
                          </button>
                          {!lic.revoked && (
                            <button
                              type="button"
                              onClick={() => setRevokeTarget(lic)}
                              title="Revogar licença"
                              className="p-1.5 rounded border border-[#232b42] hover:border-[#ff4757] text-[#8b93b0] hover:text-[#ff4757] cursor-pointer"
                            >
                              <Ban className="w-3.5 h-3.5" />
                            </button>
                          )}
                          {Boolean(lic.revoked) && (
                            <button
                              type="button"
                              onClick={() => handleRestore(lic)}
                              title="Reativar licença (libera o app no próximo heartbeat)"
                              className="p-1.5 rounded border border-[#232b42] hover:border-[#25D366] text-[#8b93b0] hover:text-[#25D366] cursor-pointer"
                            >
                              <RotateCcw className="w-3.5 h-3.5" />
                            </button>
                          )}
                          {canDeleteLicense(role) && (
                            <button
                              type="button"
                              onClick={() => handleDelete(lic)}
                              title="Excluir permanentemente (Super)"
                              className="p-1.5 rounded border border-[#232b42] hover:border-[#ff4757] text-[#8b93b0] hover:text-[#ff4757] cursor-pointer"
                            >
                              <Trash2 className="w-3.5 h-3.5" />
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
        <Pagination page={page} pageSize={25} total={total} onPageChange={setPage} />
      </div>

      {/* Modal Gerar Chave (§3) */}
      <Modal
        open={createOpen}
        title="Gerar Chave de Licença"
        subtitle="A chave completa é exibida uma única vez após a criação"
        onClose={() => setCreateOpen(false)}
      >
        <form onSubmit={handleGenerateKey} className="space-y-4">
          <label className="flex items-start gap-3 rounded-xl border border-[#ffd23f]/40 bg-[#ffd23f]/5 px-3 py-3 cursor-pointer">
            <input
              type="checkbox"
              checked={form.robotEnabled}
              onChange={(e) => setForm({ ...form, robotEnabled: e.target.checked })}
              className="mt-0.5 h-4 w-4 accent-[#ffd23f]"
            />
            <span>
              <span className="block text-xs font-semibold text-[#e6ebff]">
                Habilitar robô nesta chave
              </span>
              <span className="block text-[11px] text-[#8b93b0]">
                Marcado = o motorista vê Robô & Filtros, auto-aceite e bolha. Desmarcado = só
                semáforo/registro, sem robô.
              </span>
            </span>
          </label>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">Nome do Cliente</label>
              <input
                value={form.clientName}
                onChange={(e) => setForm({ ...form, clientName: e.target.value })}
                placeholder="Nome do motorista"
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
              />
            </div>
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">Telefone</label>
              <input
                value={form.clientPhone}
                onChange={(e) => setForm({ ...form, clientPhone: e.target.value })}
                placeholder="(69) 99200-0000"
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
              />
            </div>
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">E-mail</label>
              <input
                type="email"
                value={form.clientEmail}
                onChange={(e) => setForm({ ...form, clientEmail: e.target.value })}
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
              />
            </div>
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">MachineId / HWID (opcional)</label>
              <input
                value={form.machineId}
                onChange={(e) => setForm({ ...form, machineId: e.target.value })}
                placeholder="Vincular já na criação"
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff] font-mono"
              />
            </div>
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">Plano</label>
              <select
                value={form.plan}
                onChange={(e) => {
                  const nextPlan = e.target.value as LicensePlan;
                  const meta = LICENSE_PLANS.find((p) => p.id === nextPlan);
                  setForm({
                    ...form,
                    plan: nextPlan,
                    priceBrl: meta ? meta.defaultPriceBrl.toFixed(2) : form.priceBrl,
                  });
                }}
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
              >
                {LICENSE_PLANS.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.label}
                  </option>
                ))}
              </select>
            </div>
            {form.plan === 'custom' ? (
              <div>
                <label className="block text-xs text-[#8b93b0] mb-1">Dias personalizados</label>
                <input
                  type="number"
                  min={1}
                  max={3650}
                  value={form.durationDays}
                  onChange={(e) => setForm({ ...form, durationDays: e.target.value })}
                  className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff] font-mono"
                />
              </div>
            ) : (
              <div>
                <label className="block text-xs text-[#8b93b0] mb-1">Dispositivos (seats)</label>
                <input
                  type="number"
                  min={1}
                  max={20}
                  value={form.seats}
                  onChange={(e) => setForm({ ...form, seats: e.target.value })}
                  className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff] font-mono"
                />
              </div>
            )}
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">Preço (R$)</label>
              <input
                type="number"
                step="0.01"
                value={form.priceBrl}
                onChange={(e) => setForm({ ...form, priceBrl: e.target.value })}
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff] font-mono"
              />
            </div>
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">Preço c/ Desconto (R$)</label>
              <input
                type="number"
                step="0.01"
                value={form.discountedPriceBrl}
                onChange={(e) => setForm({ ...form, discountedPriceBrl: e.target.value })}
                placeholder="Opcional"
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff] font-mono"
              />
            </div>
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">Afiliado (opcional)</label>
              <select
                value={form.affiliateId}
                onChange={(e) => setForm({ ...form, affiliateId: e.target.value })}
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
              >
                <option value="">Venda Direta (sem afiliado)</option>
                {affiliates.map((a) => (
                  <option key={a.id} value={a.id}>
                    {a.name}
                  </option>
                ))}
              </select>
              {affiliatesError && (
                <div role="alert" className="mt-1.5 text-[11px] text-[#ff4757]">
                  Lista de afiliados indisponível — a licença sairia como venda direta.{' '}
                  <button
                    type="button"
                    onClick={() => setAffiliatesReloadKey((key) => key + 1)}
                    className="underline underline-offset-2 cursor-pointer"
                  >
                    Tentar novamente
                  </button>
                  <span className="block text-[#8b93b0]">{affiliatesError}</span>
                </div>
              )}
            </div>
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">Observações</label>
              <input
                value={form.notes}
                onChange={(e) => setForm({ ...form, notes: e.target.value })}
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
              />
            </div>
          </div>

          <div className="sticky bottom-0 z-10 -mx-4 sm:-mx-6 px-4 sm:px-6 py-3 bg-[#141a2a]/95 backdrop-blur border-t border-[#232b42] flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setCreateOpen(false)}
              className="px-4 py-2 rounded-lg border border-[#232b42] text-xs text-[#8b93b0]"
            >
              Cancelar
            </button>
            <button
              type="submit"
              className="px-4 py-2 rounded-lg bg-[#ffd23f] text-[#0a0d14] text-xs font-semibold cursor-pointer"
            >
              Gerar Chave RA
            </button>
          </div>
        </form>
      </Modal>

      {/* Modal Lote */}
      <Modal
        open={bulkOpen}
        title="Gerar Chaves em Lote"
        subtitle="Emissão rápida para revenda ou estoque operacional"
        onClose={() => setBulkOpen(false)}
        maxWidth="max-w-md"
      >
        <form onSubmit={handleBulkGenerate} className="space-y-4">
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">Quantidade (1-100)</label>
              <input
                type="number"
                min={1}
                max={100}
                value={bulkForm.count}
                onChange={(e) => setBulkForm({ ...bulkForm, count: e.target.value })}
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff] font-mono"
              />
            </div>
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">Plano</label>
              <select
                value={bulkForm.plan}
                onChange={(e) =>
                  setBulkForm({ ...bulkForm, plan: e.target.value as LicensePlan })
                }
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
              >
                {LICENSE_PLANS.filter((p) => p.id !== 'custom').map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.label}
                  </option>
                ))}
              </select>
            </div>
          </div>
          <div>
            <label className="block text-xs text-[#8b93b0] mb-1">Observação do lote</label>
            <input
              value={bulkForm.notes}
              onChange={(e) => setBulkForm({ ...bulkForm, notes: e.target.value })}
              className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
            />
          </div>
          <label className="flex items-center gap-3 rounded-lg border border-[#232b42] bg-[#0a0d14] px-3 py-3 cursor-pointer">
            <input
              type="checkbox"
              checked={bulkForm.robotEnabled}
              onChange={(e) => setBulkForm({ ...bulkForm, robotEnabled: e.target.checked })}
              className="accent-[#ffd23f]"
            />
            <span className="text-xs text-[#e6ebff]">
              Habilitar robô no lote
              <span className="block text-[11px] text-[#8b93b0]">
                Desmarcado = chaves somente semáforo/registro, sem robô.
              </span>
            </span>
          </label>
          <div className="sticky bottom-0 z-10 -mx-4 sm:-mx-6 px-4 sm:px-6 py-3 bg-[#141a2a]/95 backdrop-blur border-t border-[#232b42] flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setBulkOpen(false)}
              className="px-4 py-2 rounded-lg border border-[#232b42] text-xs text-[#8b93b0]"
            >
              Cancelar
            </button>
            <button
              type="submit"
              className="px-4 py-2 rounded-lg bg-[#ffd23f] text-[#0a0d14] text-xs font-semibold cursor-pointer"
            >
              Gerar Lote
            </button>
          </div>
        </form>
      </Modal>

      {/* Modal Exibição Única de Chave Gerada */}
      <Modal
        open={generatedKeys.length > 0}
        title="Chave(s) Gerada(s) — Copie Agora"
        subtitle="Por segurança, o servidor armazena apenas o hash SHA-256. Esta chave não será exibida novamente."
        onClose={() => setGeneratedKeys([])}
        maxWidth="max-w-lg"
      >
        <div className="space-y-3">
          <div className="space-y-2 max-h-64 overflow-y-auto">
            {generatedKeys.map((k) => (
              <div
                key={k.rawKey}
                className="flex items-center justify-between gap-3 bg-[#0a0d14] border border-[#ffd23f]/40 rounded-lg px-3.5 py-2.5"
              >
                <span className="font-mono text-xs sm:text-sm font-semibold text-[#ffd23f] break-all">
                  {k.rawKey}
                </span>
                <button
                  type="button"
                  onClick={() => {
                    navigator.clipboard.writeText(k.rawKey);
                    onToast('success', 'Chave copiada para a área de transferência.');
                  }}
                  className="p-1.5 rounded border border-[#232b42] hover:border-[#ffd23f] text-[#e6ebff] shrink-0 cursor-pointer"
                  title="Copiar chave"
                >
                  <Copy className="w-3.5 h-3.5" />
                </button>
              </div>
            ))}
          </div>

          <div className="flex items-center justify-between pt-2">
            <button
              type="button"
              onClick={downloadGeneratedCsv}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg border border-[#232b42] text-xs text-[#e6ebff] hover:border-[#4a9eff] cursor-pointer"
            >
              <Download className="w-3.5 h-3.5" />
              <span>Baixar Comprovante CSV</span>
            </button>
            <button
              type="button"
              onClick={() => setGeneratedKeys([])}
              className="px-4 py-2 rounded-lg bg-[#ffd23f] text-[#0a0d14] text-xs font-semibold cursor-pointer"
            >
              Concluir
            </button>
          </div>
        </div>
      </Modal>

      {/* Revoke / Extend / Convert Modals */}
      <Modal
        open={Boolean(revokeTarget)}
        title={`Revogar ${revokeTarget?.key_prefix || ''}`}
        onClose={() => setRevokeTarget(null)}
        maxWidth="max-w-md"
      >
        <form onSubmit={handleRevoke} className="space-y-4">
          <div>
            <label className="block text-xs text-[#8b93b0] mb-1">Motivo da revogação</label>
            <input
              required
              value={revokeReason}
              onChange={(e) => setRevokeReason(e.target.value)}
              className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
            />
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setRevokeTarget(null)}
              className="px-4 py-2 rounded-lg border border-[#232b42] text-xs text-[#8b93b0]"
            >
              Cancelar
            </button>
            <button
              type="submit"
              className="px-4 py-2 rounded-lg bg-[#ff4757] text-white text-xs font-semibold cursor-pointer"
            >
              Confirmar Revogação
            </button>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(extendTarget)}
        title={`Estender ${extendTarget?.key_prefix || ''}`}
        onClose={() => setExtendTarget(null)}
        maxWidth="max-w-md"
      >
        <form onSubmit={handleExtend} className="space-y-4">
          <div>
            <label className="block text-xs text-[#8b93b0] mb-1">Dias adicionais</label>
            <input
              type="number"
              min={1}
              max={3650}
              required
              value={extendDays}
              onChange={(e) => setExtendDays(e.target.value)}
              className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff] font-mono"
            />
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setExtendTarget(null)}
              className="px-4 py-2 rounded-lg border border-[#232b42] text-xs text-[#8b93b0]"
            >
              Cancelar
            </button>
            <button
              type="submit"
              className="px-4 py-2 rounded-lg bg-[#25D366] text-[#0a0d14] text-xs font-semibold cursor-pointer"
            >
              Estender Validade
            </button>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(convertTarget)}
        title={`Converter Plano — ${convertTarget?.key_prefix || ''}`}
        onClose={() => setConvertTarget(null)}
        maxWidth="max-w-md"
      >
        <form onSubmit={handleConvert} className="space-y-4">
          <div>
            <label className="block text-xs text-[#8b93b0] mb-1">Novo Plano</label>
            <select
              value={convertPlan}
              onChange={(e) => setConvertPlan(e.target.value as LicensePlan)}
              className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
            >
              {LICENSE_PLANS.filter((p) => p.id !== 'custom').map((p) => (
                <option key={p.id} value={p.id}>
                  {p.label}
                </option>
              ))}
            </select>
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setConvertTarget(null)}
              className="px-4 py-2 rounded-lg border border-[#232b42] text-xs text-[#8b93b0]"
            >
              Cancelar
            </button>
            <button
              type="submit"
              className="px-4 py-2 rounded-lg bg-[#4a9eff] text-[#0a0d14] text-xs font-semibold cursor-pointer"
            >
              Converter Plano
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
