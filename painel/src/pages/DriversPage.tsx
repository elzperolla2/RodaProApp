import React, { useEffect, useState } from 'react';
import {
  Ban,
  CheckCircle2,
  Eye,
  Key,
  Plus,
  Radar,
  Search,
  Trash2,
} from 'lucide-react';
import { ApiError, apiFetch } from '../lib/api';
import {
  AdminRole,
  formatBRL,
  formatDateRO,
  formatDateTimeRO,
  formatNumberBR,
} from '../../shared/rodapro';
import {
  EmptyState,
  Modal,
  Pagination,
  StatusLabel,
  TableSkeleton,
} from '../components/ui';

interface DriverRow {
  id: string;
  full_name: string;
  username: string;
  email: string;
  phone: string | null;
  city: string;
  subscription_plan: string;
  subscription_status: string;
  plan_expires_at: string | null;
  active: number;
  last_seen_at: string | null;
  created_at: string;
  device_count: number;
  any_online: number | null;
  ride_count: number;
  total_net_brl: number;
}

interface DriverPlatformRow {
  id: string;
  name: string;
  package_name: string;
  mode: 'auto' | 'manual';
  active: number;
  enabled: number;
}

type DetailTab = 'perfil' | 'licenca' | 'devices' | 'corridas' | 'ganhos' | 'prints' | 'plataformas';

interface DriverDetailResponse {
  driver: DriverRow;
  devices: Array<{
    id: string;
    hwid_hash: string;
    device_code: string | null;
    label: string | null;
    app_version: string | null;
    online: number;
    last_seen_at: string | null;
    diagnostic_on: number;
    robot_auto_accept: number;
  }>;
  licenses: Array<{
    id: string;
    key_prefix: string;
    plan: string;
    status: string;
    expiry_ts: number | null;
  }>;
  kpis: {
    total_rides: number;
    total_gross: number;
    total_net: number;
    total_km: number;
    total_min: number;
    avg_rkm: number;
    avg_rh: number;
  };
  rides: Array<{
    id: string;
    platform: string;
    gross_amount: number;
    net_amount: number;
    distance_km: number;
    duration_min: number;
    origin_neighborhood: string | null;
    destination_neighborhood: string | null;
    auto_accepted: number;
    captured_at: string;
  }>;
  offers: Array<{
    id: string;
    platform_name: string;
    fare_cents: number;
    pickup_km: number;
    drop_km: number;
    eta_min: number;
    calc: string;
    captured_at: string;
  }>;
}

export function DriversPage({
  role,
  onToast,
}: {
  role: AdminRole;
  onToast: (type: 'success' | 'error' | 'info', text: string) => void;
}) {
  const [items, setItems] = useState<DriverRow[]>([]);
  const [cities, setCities] = useState<string[]>([]);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(1);
  const [loading, setLoading] = useState(true);

  const [statusFilter, setStatusFilter] = useState('all');
  const [cityFilter, setCityFilter] = useState('all');
  const [planFilter, setPlanFilter] = useState('all');
  const [search, setSearch] = useState('');

  const [createOpen, setCreateOpen] = useState(false);
  const [form, setForm] = useState({
    fullName: '',
    username: '',
    email: '',
    phone: '',
    city: 'Ji-Paraná - RO',
    subscriptionPlan: 'Mensal',
    password: '',
  });

  const [detail, setDetail] = useState<DriverDetailResponse | null>(null);
  const [detailTab, setDetailTab] = useState<DetailTab>('perfil');
  const [driverPlatforms, setDriverPlatforms] = useState<DriverPlatformRow[]>([]);
  const [driverPlatformsLoading, setDriverPlatformsLoading] = useState(false);
  const [driverPlatformsSaving, setDriverPlatformsSaving] = useState(false);

  const [resetModalDriver, setResetModalDriver] = useState<DriverRow | null>(null);
  const [newPassword, setNewPassword] = useState('');

  async function loadDrivers(targetPage = page) {
    setLoading(true);
    try {
      const params = new URLSearchParams({
        page: String(targetPage),
        pageSize: '25',
        status: statusFilter,
        city: cityFilter,
        plan: planFilter,
        search,
      });
      const res = await apiFetch<{
        items: DriverRow[];
        total: number;
        cities: string[];
      }>(`/api/admin/drivers?${params.toString()}`);
      setItems(res.items);
      setTotal(res.total);
      setCities(res.cities);
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao listar motoristas.');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    loadDrivers(page);
  }, [page, statusFilter, cityFilter, planFilter]);

  async function loadDriverPlatforms(driverId: string) {
    setDriverPlatformsLoading(true);
    try {
      const res = await apiFetch<{ items: DriverPlatformRow[] }>(
        `/api/admin/drivers/${driverId}/platforms`
      );
      setDriverPlatforms(res.items);
    } catch (err) {
      onToast(
        'error',
        err instanceof Error ? err.message : 'Erro ao carregar plataformas do motorista.'
      );
    } finally {
      setDriverPlatformsLoading(false);
    }
  }

  async function openDetail(id: string, tab: DetailTab = 'perfil') {
    try {
      const res = await apiFetch<DriverDetailResponse>(`/api/admin/drivers/${id}`);
      setDetail(res);
      setDetailTab(tab);
      setDriverPlatforms([]);
      if (tab === 'plataformas') await loadDriverPlatforms(id);
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao abrir detalhe.');
    }
  }

  async function handleSaveDriverPlatforms() {
    if (!detail) return;
    setDriverPlatformsSaving(true);
    try {
      const res = await apiFetch<{ items: DriverPlatformRow[] }>(
        `/api/admin/drivers/${detail.driver.id}/platforms`,
        {
          method: 'PUT',
          body: JSON.stringify({
            platformIds: driverPlatforms.filter((p) => p.enabled).map((p) => p.id),
          }),
        }
      );
      setDriverPlatforms(res.items);
      onToast(
        'success',
        'Plataformas do motorista atualizadas. O app recarrega o catálogo no próximo heartbeat.'
      );
    } catch (err) {
      onToast(
        'error',
        err instanceof Error ? err.message : 'Erro ao salvar plataformas do motorista.'
      );
    } finally {
      setDriverPlatformsSaving(false);
    }
  }

  async function handleCreate(e: React.FormEvent) {
    e.preventDefault();
    try {
      await apiFetch('/api/admin/drivers', {
        method: 'POST',
        body: JSON.stringify(form),
      });
      onToast('success', `Motorista ${form.fullName} cadastrado com sucesso.`);
      setCreateOpen(false);
      setForm({
        fullName: '',
        username: '',
        email: '',
        phone: '',
        city: 'Ji-Paraná - RO',
        subscriptionPlan: 'Mensal',
        password: '',
      });
      loadDrivers(1);
    } catch (err) {
      onToast('error', err instanceof ApiError ? err.message : 'Erro ao cadastrar motorista.');
    }
  }

  async function handleDeleteDriver(d: DriverRow) {
    if (
      !window.confirm(
        `Apagar permanentemente ${d.full_name} (@${d.username})?\n\nCorridas, ofertas e dispositivos desta conta serão removidos. A licença volta para disponível.`
      )
    ) {
      return;
    }
    try {
      await apiFetch(`/api/admin/drivers/${d.id}`, { method: 'DELETE' });
      onToast('info', `Motorista ${d.full_name} apagado.`);
      loadDrivers(page);
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao apagar motorista.');
    }
  }

  async function handleToggleSuspend(d: DriverRow) {
    try {
      const res = await apiFetch<{ subscription_status: string }>(
        `/api/admin/drivers/${d.id}/suspend`,
        { method: 'POST', body: '{}' }
      );
      onToast('info', `${d.full_name} atualizado para ${res.subscription_status}.`);
      loadDrivers(page);
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Falha ao alterar status.');
    }
  }

  async function handleResetPassword(e: React.FormEvent) {
    e.preventDefault();
    if (!resetModalDriver) return;
    try {
      await apiFetch(`/api/admin/drivers/${resetModalDriver.id}/reset-password`, {
        method: 'POST',
        body: JSON.stringify({ password: newPassword }),
      });
      onToast('success', `Senha redefinida para ${resetModalDriver.username}.`);
      setResetModalDriver(null);
      setNewPassword('');
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao redefinir senha.');
    }
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="text-lg font-bold text-[#e6ebff] font-display">
            Gestão de Motoristas
          </h2>
          <p className="text-xs text-[#8b93b0] mt-0.5">
            Contas unificadas multi-tenant (<span className="font-mono">driver_id</span>) com sincronização de app e dispositivos
          </p>
        </div>
        <button
          type="button"
          onClick={() => setCreateOpen(true)}
          className="inline-flex items-center gap-2 px-4 py-2 rounded-lg bg-[#ffd23f] hover:bg-[#ffd23f]/90 text-[#0a0d14] text-xs font-semibold transition-colors whitespace-nowrap cursor-pointer"
        >
          <Plus className="w-4 h-4" />
          <span>Novo Motorista</span>
        </button>
      </div>

      {/* Filters */}
      <div className="bg-[#141a2a] border border-[#232b42] rounded-xl p-4 flex flex-wrap items-center gap-3">
        <div className="relative flex-1 min-w-[220px]">
          <Search className="w-4 h-4 text-[#8b93b0] absolute left-3 top-2.5" />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Enter') {
                setPage(1);
                loadDrivers(1);
              }
            }}
            placeholder="Buscar nome, usuário, e-mail ou telefone..."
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
          <option value="Ativo">Ativo</option>
          <option value="Suspenso">Suspenso</option>
          <option value="Expirado">Expirado</option>
        </select>

        <select
          value={cityFilter}
          onChange={(e) => {
            setCityFilter(e.target.value);
            setPage(1);
          }}
          className="bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
        >
          <option value="all">Todas as cidades</option>
          {cities.map((c) => (
            <option key={c} value={c}>
              {c}
            </option>
          ))}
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
          <option value="Semanal">Semanal</option>
          <option value="Mensal">Mensal</option>
          <option value="3 Meses">3 Meses</option>
          <option value="Anual">Anual</option>
          <option value="Vitalícia">Vitalícia</option>
        </select>

        <button
          type="button"
          onClick={() => {
            setPage(1);
            loadDrivers(1);
          }}
          className="px-3.5 py-2 rounded-lg border border-[#232b42] hover:border-[#4a9eff] text-xs font-medium text-[#e6ebff] cursor-pointer"
        >
          Filtrar
        </button>
      </div>

      {/* Cards (mobile) */}
      <div className="sm:hidden space-y-3">
        {loading ? (
          <div className="text-xs text-[#8b93b0] py-8 text-center">Carregando motoristas...</div>
        ) : items.length === 0 ? (
          <EmptyState
            title="Nenhum motorista encontrado"
            description="Ajuste os filtros ou cadastre uma nova conta."
          />
        ) : (
          items.map((d) => (
            <div key={d.id} className="bg-[#141a2a] border border-[#232b42] rounded-xl p-4 space-y-2">
              <div className="flex items-start justify-between gap-2">
                <div className="min-w-0">
                  <p className="font-semibold text-[#e6ebff] truncate">{d.full_name}</p>
                  <p className="text-[11px] text-[#8b93b0] font-mono truncate">
                    @{d.username} · {d.email}
                  </p>
                </div>
                <StatusLabel
                  tone={
                    d.subscription_status === 'Ativo'
                      ? 'green'
                      : d.subscription_status === 'Suspenso'
                      ? 'red'
                      : 'amber'
                  }
                  label={d.subscription_status}
                />
              </div>
              <div className="flex flex-wrap gap-x-3 gap-y-1 text-[11px] text-[#8b93b0]">
                <span>{d.city}</span>
                <span>{d.subscription_plan}</span>
                <span>{d.device_count} device(s){d.any_online ? ' · online' : ''}</span>
                <span>{d.ride_count} corrida(s)</span>
              </div>
              <p className="text-[11px] text-[#8b93b0] font-mono">
                Último acesso: {formatDateTimeRO(d.last_seen_at)}
              </p>
              <div className="flex flex-wrap gap-1.5 pt-1">
                <button
                  type="button"
                  onClick={() => openDetail(d.id)}
                  className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded border border-[#232b42] text-[11px] text-[#e6ebff]"
                >
                  <Eye className="w-3.5 h-3.5" /> Detalhes
                </button>
                <button
                  type="button"
                  onClick={() => openDetail(d.id, 'plataformas')}
                  className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded border border-[#4a9eff]/40 text-[11px] text-[#4a9eff]"
                >
                  <Radar className="w-3.5 h-3.5" /> Plataformas
                </button>
                <button
                  type="button"
                  onClick={() => setResetModalDriver(d)}
                  className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded border border-[#232b42] text-[11px] text-[#e6ebff]"
                >
                  <Key className="w-3.5 h-3.5" /> Senha
                </button>
                <button
                  type="button"
                  onClick={() => handleToggleSuspend(d)}
                  className={`inline-flex items-center gap-1 px-2.5 py-1.5 rounded border text-[11px] ${
                    d.active
                      ? 'border-[#ff4757]/40 text-[#ff6b81]'
                      : 'border-[#25D366]/40 text-[#25D366]'
                  }`}
                >
                  {d.active ? <Ban className="w-3.5 h-3.5" /> : <CheckCircle2 className="w-3.5 h-3.5" />}
                  {d.active ? 'Suspender' : 'Reativar'}
                </button>
                {(role === 'super' || role === 'admin') && (
                  <button
                    type="button"
                    onClick={() => handleDeleteDriver(d)}
                    className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded border border-[#ff4757]/40 text-[11px] text-[#ff6b81]"
                  >
                    <Trash2 className="w-3.5 h-3.5" /> Apagar
                  </button>
                )}
              </div>
            </div>
          ))
        )}
      </div>

      <div className="sm:hidden bg-[#141a2a] border border-[#232b42] rounded-xl">
        <Pagination page={page} pageSize={25} total={total} onPageChange={setPage} />
      </div>

      {/* Table */}
      <div className="hidden sm:block bg-[#141a2a] border border-[#232b42] rounded-xl overflow-hidden">
        {loading ? (
          <TableSkeleton rows={6} cols={8} />
        ) : items.length === 0 ? (
          <EmptyState
            title="Nenhum motorista encontrado"
            description="Ajuste os filtros aplicados ou cadastre uma nova conta de motorista para o app RodaNorte."
          />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-[#232b42] text-[11px] font-semibold text-[#8b93b0] bg-[#0f1422]">
                  <th className="py-3 px-4">Motorista</th>
                  <th className="py-3 px-4">Cidade</th>
                  <th className="py-3 px-4">Plano</th>
                  <th className="py-3 px-4">Status</th>
                  <th className="py-3 px-4 text-right">Devices</th>
                  <th className="py-3 px-4 text-right">Corridas</th>
                  <th className="py-3 px-4">Último Acesso</th>
                  <th className="py-3 px-4 text-right">Ações</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#232b42] text-xs">
                {items.map((d) => (
                  <tr key={d.id} className="hover:bg-[#0f1422]/70 transition-colors">
                    <td className="py-3 px-4">
                      <p className="font-semibold text-[#e6ebff]">{d.full_name}</p>
                      <p className="text-[11px] text-[#8b93b0] font-mono">
                        @{d.username} · {d.email}
                      </p>
                    </td>
                    <td className="py-3 px-4 text-[#e6ebff] whitespace-nowrap">{d.city}</td>
                    <td className="py-3 px-4 text-[#e6ebff] whitespace-nowrap">
                      {d.subscription_plan}
                    </td>
                    <td className="py-3 px-4 whitespace-nowrap">
                      <StatusLabel
                        tone={
                          d.subscription_status === 'Ativo'
                            ? 'green'
                            : d.subscription_status === 'Suspenso'
                            ? 'red'
                            : 'amber'
                        }
                        label={d.subscription_status}
                      />
                    </td>
                    <td className="py-3 px-4 text-right font-mono tabular-nums text-[#e6ebff]">
                      {d.device_count} {d.any_online ? '· online' : ''}
                    </td>
                    <td className="py-3 px-4 text-right font-mono tabular-nums text-[#e6ebff]">
                      {d.ride_count}
                    </td>
                    <td className="py-3 px-4 font-mono tabular-nums text-[#8b93b0] whitespace-nowrap">
                      {formatDateTimeRO(d.last_seen_at)}
                    </td>
                    <td className="py-3 px-4 text-right whitespace-nowrap">
                      <div className="inline-flex items-center gap-1.5">
                        <button
                          type="button"
                          onClick={() => openDetail(d.id)}
                          title="Ver detalhes"
                          className="p-1.5 rounded border border-[#232b42] hover:border-[#4a9eff] text-[#8b93b0] hover:text-[#4a9eff] cursor-pointer"
                        >
                          <Eye className="w-3.5 h-3.5" />
                        </button>
                        <button
                          type="button"
                          onClick={() => openDetail(d.id, 'plataformas')}
                          title="Plataformas monitoradas"
                          className="p-1.5 rounded border border-[#232b42] hover:border-[#4a9eff] text-[#8b93b0] hover:text-[#4a9eff] cursor-pointer"
                        >
                          <Radar className="w-3.5 h-3.5" />
                        </button>
                        <button
                          type="button"
                          onClick={() => setResetModalDriver(d)}
                          title="Resetar senha"
                          className="p-1.5 rounded border border-[#232b42] hover:border-[#ffd23f] text-[#8b93b0] hover:text-[#ffd23f] cursor-pointer"
                        >
                          <Key className="w-3.5 h-3.5" />
                        </button>
                        <button
                          type="button"
                          onClick={() => handleToggleSuspend(d)}
                          title={d.active ? 'Suspender' : 'Reativar'}
                          className="p-1.5 rounded border border-[#232b42] hover:border-[#ff4757] text-[#8b93b0] hover:text-[#ff4757] cursor-pointer"
                        >
                          {d.active ? (
                            <Ban className="w-3.5 h-3.5" />
                          ) : (
                            <CheckCircle2 className="w-3.5 h-3.5 text-[#25D366]" />
                          )}
                        </button>
                        {(role === 'super' || role === 'admin') && (
                          <button
                            type="button"
                            onClick={() => handleDeleteDriver(d)}
                            title="Apagar motorista"
                            className="p-1.5 rounded border border-[#232b42] hover:border-[#ff4757] text-[#8b93b0] hover:text-[#ff4757] cursor-pointer"
                          >
                            <Trash2 className="w-3.5 h-3.5" />
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <Pagination page={page} pageSize={25} total={total} onPageChange={setPage} />
      </div>

      {/* Create Driver Modal */}
      <Modal
        open={createOpen}
        title="Cadastrar Motorista"
        subtitle="Cria conta autenticável pelo app Android (/api/v1/auth/login)"
        onClose={() => setCreateOpen(false)}
      >
        <form onSubmit={handleCreate} className="space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">Nome completo</label>
              <input
                required
                value={form.fullName}
                onChange={(e) => setForm({ ...form, fullName: e.target.value })}
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
              />
            </div>
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">Usuário</label>
              <input
                required
                value={form.username}
                onChange={(e) => setForm({ ...form, username: e.target.value })}
                placeholder="joao.silva"
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
              />
            </div>
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">E-mail</label>
              <input
                type="email"
                required
                value={form.email}
                onChange={(e) => setForm({ ...form, email: e.target.value })}
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
              />
            </div>
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">WhatsApp com DDD</label>
              <input
                required
                value={form.phone}
                onChange={(e) => setForm({ ...form, phone: e.target.value })}
                placeholder="(69) 99999-0000"
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
              />
            </div>
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">Cidade</label>
              <input
                value={form.city}
                onChange={(e) => setForm({ ...form, city: e.target.value })}
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
              />
            </div>
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">Plano</label>
              <select
                value={form.subscriptionPlan}
                onChange={(e) => setForm({ ...form, subscriptionPlan: e.target.value })}
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
              >
                <option value="Mensal">Mensal</option>
                <option value="Semanal">Semanal</option>
                <option value="3 Meses">3 Meses</option>
                <option value="Anual">Anual</option>
                <option value="Vitalícia">Vitalícia</option>
              </select>
            </div>
          </div>
          <div>
            <label className="block text-xs text-[#8b93b0] mb-1">Senha inicial do app (mín. 6 caracteres)</label>
            <input
              type="password"
              required
              minLength={6}
              value={form.password}
              onChange={(e) => setForm({ ...form, password: e.target.value })}
              className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
            />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button
              type="button"
              onClick={() => setCreateOpen(false)}
              className="px-4 py-2 rounded-lg border border-[#232b42] text-xs text-[#8b93b0] hover:text-[#e6ebff]"
            >
              Cancelar
            </button>
            <button
              type="submit"
              className="px-4 py-2 rounded-lg bg-[#ffd23f] text-[#0a0d14] text-xs font-semibold cursor-pointer"
            >
              Criar Conta
            </button>
          </div>
        </form>
      </Modal>

      {/* Reset Password Modal */}
      <Modal
        open={Boolean(resetModalDriver)}
        title="Redefinir Senha do Motorista"
        subtitle={resetModalDriver ? `@${resetModalDriver.username}` : ''}
        onClose={() => setResetModalDriver(null)}
        maxWidth="max-w-md"
      >
        <form onSubmit={handleResetPassword} className="space-y-4">
          <div>
            <label className="block text-xs text-[#8b93b0] mb-1">Nova senha (mín. 6 caracteres)</label>
            <input
              type="password"
              required
              minLength={6}
              value={newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
              className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
            />
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setResetModalDriver(null)}
              className="px-4 py-2 rounded-lg border border-[#232b42] text-xs text-[#8b93b0]"
            >
              Cancelar
            </button>
            <button
              type="submit"
              className="px-4 py-2 rounded-lg bg-[#ffd23f] text-[#0a0d14] text-xs font-semibold cursor-pointer"
            >
              Salvar Senha
            </button>
          </div>
        </form>
      </Modal>

      {/* Driver Detail Modal with 6 Tabs */}
      <Modal
        open={Boolean(detail)}
        title={detail?.driver.full_name || 'Detalhes do Motorista'}
        subtitle={
          detail
            ? `@${detail.driver.username} · ${detail.driver.city} · ${detail.driver.subscription_status}`
            : ''
        }
        onClose={() => setDetail(null)}
        maxWidth="max-w-4xl"
      >
        {detail && (
          <div className="space-y-5">
            <div className="flex flex-wrap gap-1 p-1 bg-[#0a0d14] border border-[#232b42] rounded-lg">
              {(
                [
                  ['perfil', 'Perfil'],
                  ['licenca', 'Licença'],
                  ['devices', 'Devices'],
                  ['corridas', 'Corridas'],
                  ['ganhos', 'Ganhos'],
                  ['prints', 'Prints'],
                  ['plataformas', 'Plataformas'],
                ] as const
              ).map(([key, label]) => (
                <button
                  key={key}
                  type="button"
                  onClick={() => {
                    setDetailTab(key);
                    if (key === 'plataformas' && detail) loadDriverPlatforms(detail.driver.id);
                  }}
                  className={`px-3 py-1.5 rounded-md text-xs font-medium transition-colors cursor-pointer ${
                    detailTab === key
                      ? 'bg-[#141a2a] text-[#ffd23f]'
                      : 'text-[#8b93b0] hover:text-[#e6ebff]'
                  }`}
                >
                  {label}
                </button>
              ))}
            </div>

            {detailTab === 'perfil' && (
              <div className="grid grid-cols-2 sm:grid-cols-3 gap-4 text-xs">
                <div>
                  <p className="text-[#8b93b0]">E-mail</p>
                  <p className="text-[#e6ebff] font-medium mt-0.5">{detail.driver.email}</p>
                </div>
                <div>
                  <p className="text-[#8b93b0]">Telefone</p>
                  <p className="text-[#e6ebff] font-medium mt-0.5">
                    {detail.driver.phone || '—'}
                  </p>
                </div>
                <div>
                  <p className="text-[#8b93b0]">Plano</p>
                  <p className="text-[#e6ebff] font-medium mt-0.5">
                    {detail.driver.subscription_plan}
                  </p>
                </div>
                <div>
                  <p className="text-[#8b93b0]">Expiração</p>
                  <p className="text-[#e6ebff] font-mono mt-0.5">
                    {detail.driver.plan_expires_at
                      ? formatDateRO(detail.driver.plan_expires_at)
                      : 'Vitalícia'}
                  </p>
                </div>
                <div>
                  <p className="text-[#8b93b0]">Último Acesso</p>
                  <p className="text-[#e6ebff] font-mono mt-0.5">
                    {formatDateTimeRO(detail.driver.last_seen_at)}
                  </p>
                </div>
                <div>
                  <p className="text-[#8b93b0]">ID do Tenant</p>
                  <p className="text-[#8b93b0] font-mono mt-0.5 truncate">{detail.driver.id}</p>
                </div>
              </div>
            )}

            {detailTab === 'licenca' && (
              <div className="space-y-3 text-xs">
                {detail.licenses.length === 0 ? (
                  <p className="text-[#8b93b0]">Nenhuma licença vinculada aos aparelhos deste motorista.</p>
                ) : (
                  detail.licenses.map((lic) => (
                    <div
                      key={lic.id}
                      className="flex items-center justify-between p-3 bg-[#0a0d14] border border-[#232b42] rounded-lg"
                    >
                      <div>
                        <p className="font-mono font-semibold text-[#ffd23f]">{lic.key_prefix}</p>
                        <p className="text-[#8b93b0] mt-0.5">Plano: {lic.plan}</p>
                      </div>
                      <div className="text-right">
                        <StatusLabel
                          tone={lic.status === 'active' ? 'green' : lic.status === 'revoked' ? 'red' : 'amber'}
                          label={lic.status}
                        />
                        <p className="text-[#8b93b0] font-mono mt-0.5">
                          {lic.expiry_ts ? formatDateRO(lic.expiry_ts * 1000) : 'Sem expiração'}
                        </p>
                      </div>
                    </div>
                  ))
                )}
              </div>
            )}

            {detailTab === 'devices' && (
              <div className="space-y-3 text-xs">
                {detail.devices.map((dev) => (
                  <div
                    key={dev.id}
                    className="p-3 bg-[#0a0d14] border border-[#232b42] rounded-lg flex flex-wrap items-center justify-between gap-2"
                  >
                    <div>
                      <p className="font-semibold text-[#e6ebff]">
                        {dev.device_code || 'Sem código'} · {dev.label || 'Android'}
                      </p>
                      <p className="font-mono text-[11px] text-[#8b93b0] mt-0.5">
                        HWID: {dev.hwid_hash.slice(0, 18)}… · App {dev.app_version || '—'}
                      </p>
                    </div>
                    <div className="text-right">
                      <StatusLabel
                        tone={dev.online ? 'green' : 'muted'}
                        label={dev.online ? 'Online' : 'Offline'}
                      />
                      <p className="text-[11px] text-[#8b93b0] mt-0.5">
                        Diagnóstico: {dev.diagnostic_on ? 'Ligado' : 'Desligado'} · Robô:{' '}
                        {dev.robot_auto_accept ? 'Auto' : 'Manual'}
                      </p>
                    </div>
                  </div>
                ))}
              </div>
            )}

            {detailTab === 'corridas' && (
              <div className="overflow-x-auto max-h-72">
                <table className="w-full text-left text-xs">
                  <thead className="border-b border-[#232b42] text-[#8b93b0]">
                    <tr>
                      <th className="py-2 pr-3">Plataforma</th>
                      <th className="py-2 pr-3">Trajeto</th>
                      <th className="py-2 pr-3 text-right">Km</th>
                      <th className="py-2 pr-3 text-right">Bruto</th>
                      <th className="py-2 text-right">Líquido</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[#232b42]">
                    {detail.rides.map((r) => (
                      <tr key={r.id}>
                        <td className="py-2 pr-3 text-[#e6ebff]">{r.platform}</td>
                        <td className="py-2 pr-3 text-[#8b93b0]">
                          {r.origin_neighborhood || '—'} → {r.destination_neighborhood || '—'}
                        </td>
                        <td className="py-2 pr-3 text-right font-mono tabular-nums">
                          {formatNumberBR(r.distance_km, 1)}
                        </td>
                        <td className="py-2 pr-3 text-right font-mono tabular-nums">
                          {formatBRL(r.gross_amount)}
                        </td>
                        <td className="py-2 text-right font-mono tabular-nums text-[#25D366]">
                          {formatBRL(r.net_amount)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}

            {detailTab === 'ganhos' && (
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs">
                <div className="p-3 bg-[#0a0d14] border border-[#232b42] rounded-lg">
                  <p className="text-[#8b93b0]">Corridas</p>
                  <p className="text-lg font-bold font-mono mt-1">{detail.kpis.total_rides}</p>
                </div>
                <div className="p-3 bg-[#0a0d14] border border-[#232b42] rounded-lg">
                  <p className="text-[#8b93b0]">Líquido</p>
                  <p className="text-lg font-bold font-mono text-[#25D366] mt-1">
                    {formatBRL(detail.kpis.total_net)}
                  </p>
                </div>
                <div className="p-3 bg-[#0a0d14] border border-[#232b42] rounded-lg">
                  <p className="text-[#8b93b0]">Média R$/km</p>
                  <p className="text-lg font-bold font-mono text-[#ffd23f] mt-1">
                    {formatBRL(detail.kpis.avg_rkm)}
                  </p>
                </div>
                <div className="p-3 bg-[#0a0d14] border border-[#232b42] rounded-lg">
                  <p className="text-[#8b93b0]">Média R$/h</p>
                  <p className="text-lg font-bold font-mono text-[#4a9eff] mt-1">
                    {formatBRL(detail.kpis.avg_rh)}
                  </p>
                </div>
              </div>
            )}

            {detailTab === 'prints' && (
              <div className="space-y-2 text-xs">
                {detail.offers.length === 0 ? (
                  <p className="text-[#8b93b0]">Nenhum print enviado por este motorista.</p>
                ) : (
                  detail.offers.map((o) => {
                    const calc = o.calc ? JSON.parse(o.calc) : null;
                    return (
                      <div
                        key={o.id}
                        className="p-3 bg-[#0a0d14] border border-[#232b42] rounded-lg flex items-center justify-between"
                      >
                        <div>
                          <p className="font-semibold text-[#e6ebff]">
                            {o.platform_name} · {formatBRL((o.fare_cents || 0) / 100)}
                          </p>
                          <p className="text-[#8b93b0] font-mono mt-0.5">
                            {formatDateTimeRO(o.captured_at)}
                          </p>
                        </div>
                        {calc && (
                          <StatusLabel
                            tone={
                              calc.veredito === 'aceitar'
                                ? 'green'
                                : calc.veredito === 'atenção'
                                ? 'amber'
                                : 'red'
                            }
                            label={`${calc.veredito} · R$ ${formatNumberBR(calc.rkm)}/km`}
                          />
                        )}
                      </div>
                    );
                  })
                )}
              </div>
            )}

            {detailTab === 'plataformas' && (
              <div className="space-y-3 text-xs">
                <p className="text-[#8b93b0]">
                  Marque as plataformas que este motorista deve monitorar. Plataformas novas
                  chegam desmarcadas e só aparecem no app depois que você salvar. O app
                  recarrega o catálogo no próximo heartbeat.
                </p>
                {driverPlatformsLoading ? (
                  <p className="text-[#8b93b0]">Carregando plataformas…</p>
                ) : driverPlatforms.length === 0 ? (
                  <p className="text-[#8b93b0]">
                    Nenhuma plataforma cadastrada. Cadastre em Plataformas → Cadastramento via
                    Captura.
                  </p>
                ) : (
                  driverPlatforms.map((p) => (
                    <label
                      key={p.id}
                      className="flex items-center justify-between gap-3 p-3 bg-[#0a0d14] border border-[#232b42] rounded-lg cursor-pointer hover:border-[#4a9eff]/60"
                    >
                      <div className="min-w-0">
                        <p className="font-semibold text-[#e6ebff]">{p.name}</p>
                        <p className="font-mono text-[11px] text-[#8b93b0] truncate">
                          {p.package_name}
                        </p>
                      </div>
                      <div className="flex items-center gap-3 shrink-0">
                        <span
                          className={`text-[10px] font-semibold px-1.5 py-0.5 rounded ${
                            p.mode === 'auto'
                              ? 'bg-[#25D366]/15 text-[#25D366]'
                              : 'bg-[#ffd23f]/15 text-[#ffd23f]'
                          }`}
                        >
                          {p.mode === 'auto' ? 'Robô Auto' : 'Manual'}
                        </span>
                        <input
                          type="checkbox"
                          checked={Boolean(p.enabled)}
                          onChange={() =>
                            setDriverPlatforms((prev) =>
                              prev.map((item) =>
                                item.id === p.id ? { ...item, enabled: item.enabled ? 0 : 1 } : item
                              )
                            )
                          }
                          className="w-4 h-4 accent-[#ffd23f] cursor-pointer"
                        />
                      </div>
                    </label>
                  ))
                )}
                <div className="flex justify-end gap-2 pt-1">
                  <button
                    type="button"
                    onClick={() => detail && loadDriverPlatforms(detail.driver.id)}
                    className="px-4 py-2 rounded-lg border border-[#232b42] text-xs text-[#8b93b0] hover:text-[#e6ebff]"
                  >
                    Recarregar
                  </button>
                  <button
                    type="button"
                    disabled={driverPlatformsSaving || driverPlatformsLoading}
                    onClick={handleSaveDriverPlatforms}
                    className="px-4 py-2 rounded-lg bg-[#ffd23f] text-[#0a0d14] text-xs font-semibold disabled:opacity-50"
                  >
                    {driverPlatformsSaving ? 'Salvando…' : 'Salvar plataformas'}
                  </button>
                </div>
              </div>
            )}
          </div>
        )}
      </Modal>
    </div>
  );
}
