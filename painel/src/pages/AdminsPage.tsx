import React, { useEffect, useState } from 'react';
import { Ban, CheckCircle2, Plus } from 'lucide-react';
import { ApiError, apiFetch } from '../lib/api';
import { AdminRole, ROLE_LABELS, formatDateTimeRO } from '../../shared/rodapro';
import { Modal, StatusLabel, TableSkeleton } from '../components/ui';

interface AdminRow {
  id: string;
  username: string;
  email: string | null;
  role: AdminRole;
  active: number;
  created_at: string;
}

export function AdminsPage({
  onToast,
}: {
  onToast: (type: 'success' | 'error' | 'info', text: string) => void;
}) {
  const [items, setItems] = useState<AdminRow[]>([]);
  const [loading, setLoading] = useState(true);
  const [createOpen, setCreateOpen] = useState(false);
  const [form, setForm] = useState({
    username: '',
    email: '',
    password: '',
    role: 'admin' as AdminRole,
  });

  async function loadAdmins() {
    setLoading(true);
    try {
      const res = await apiFetch<{ items: AdminRow[] }>('/api/admin/admins');
      setItems(res.items);
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao listar equipe.');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    loadAdmins();
  }, []);

  async function handleCreate(e: React.FormEvent) {
    e.preventDefault();
    try {
      await apiFetch('/api/admin/admins', {
        method: 'POST',
        body: JSON.stringify(form),
      });
      onToast('success', `Administrador ${form.username} (${ROLE_LABELS[form.role]}) criado.`);
      setCreateOpen(false);
      setForm({ username: '', email: '', password: '', role: 'admin' });
      loadAdmins();
    } catch (err) {
      onToast('error', err instanceof ApiError ? err.message : 'Erro ao criar administrador.');
    }
  }

  async function handleToggleActive(adm: AdminRow) {
    try {
      await apiFetch(`/api/admin/admins/${adm.id}`, {
        method: 'PATCH',
        body: JSON.stringify({ active: !adm.active }),
      });
      onToast('info', `${adm.username} ${!adm.active ? 'reativado' : 'desativado'}.`);
      loadAdmins();
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao atualizar status.');
    }
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="text-lg font-bold text-[#e6ebff] font-display">
            Equipe Administrativa e RBAC
          </h2>
          <p className="text-xs text-[#8b93b0] mt-0.5">
            Controle de acesso por papéis revalidado no servidor em todas as rotas <span className="font-mono">/api/admin/*</span>
          </p>
        </div>
        <button
          type="button"
          onClick={() => setCreateOpen(true)}
          className="inline-flex items-center gap-2 px-4 py-2 rounded-lg bg-[#ffd23f] text-[#0a0d14] text-xs font-semibold cursor-pointer"
        >
          <Plus className="w-4 h-4" />
          <span>Novo Administrador</span>
        </button>
      </div>

      <div className="bg-[#141a2a] border border-[#232b42] rounded-xl overflow-hidden">
        {loading ? (
          <TableSkeleton rows={4} cols={5} />
        ) : (
          <table className="w-full text-left border-collapse text-xs">
            <thead>
              <tr className="border-b border-[#232b42] text-[#8b93b0] bg-[#0f1422]">
                <th className="py-3 px-4">Usuário</th>
                <th className="py-3 px-4">Papel (RBAC)</th>
                <th className="py-3 px-4">Status</th>
                <th className="py-3 px-4">Criado em</th>
                <th className="py-3 px-4 text-right">Ações</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#232b42]">
              {items.map((a) => (
                <tr key={a.id} className="hover:bg-[#0f1422]/70">
                  <td className="py-3 px-4">
                    <p className="font-semibold text-[#e6ebff]">{a.username}</p>
                    <p className="text-[11px] text-[#8b93b0]">{a.email || '—'}</p>
                  </td>
                  <td className="py-3 px-4 font-mono text-[#ffd23f]">{ROLE_LABELS[a.role]}</td>
                  <td className="py-3 px-4">
                    <StatusLabel
                      tone={a.active ? 'green' : 'red'}
                      label={a.active ? 'Ativo' : 'Desativado'}
                    />
                  </td>
                  <td className="py-3 px-4 font-mono text-[#8b93b0]">
                    {formatDateTimeRO(a.created_at)}
                  </td>
                  <td className="py-3 px-4 text-right">
                    <button
                      type="button"
                      onClick={() => handleToggleActive(a)}
                      className="p-1.5 rounded border border-[#232b42] hover:border-[#ffd23f] text-[#8b93b0] hover:text-[#e6ebff] cursor-pointer"
                      title={a.active ? 'Desativar acesso' : 'Reativar acesso'}
                    >
                      {a.active ? (
                        <Ban className="w-3.5 h-3.5 text-[#ff4757]" />
                      ) : (
                        <CheckCircle2 className="w-3.5 h-3.5 text-[#25D366]" />
                      )}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      <Modal
        open={createOpen}
        title="Adicionar Membro da Equipe ADM"
        onClose={() => setCreateOpen(false)}
        maxWidth="max-w-md"
      >
        <form onSubmit={handleCreate} className="space-y-4">
          <div>
            <label className="block text-xs text-[#8b93b0] mb-1">Usuário</label>
            <input
              required
              value={form.username}
              onChange={(e) => setForm({ ...form, username: e.target.value })}
              className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
            />
          </div>
          <div>
            <label className="block text-xs text-[#8b93b0] mb-1">E-mail</label>
            <input
              type="email"
              value={form.email}
              onChange={(e) => setForm({ ...form, email: e.target.value })}
              className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
            />
          </div>
          <div>
            <label className="block text-xs text-[#8b93b0] mb-1">Papel (RBAC)</label>
            <select
              value={form.role}
              onChange={(e) => setForm({ ...form, role: e.target.value as AdminRole })}
              className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
            >
              <option value="admin">Administrador (tudo operacional)</option>
              <option value="operator">Operador (drivers, devices, prints, config)</option>
              <option value="finance">Financeiro (licenças, vendas, relatórios)</option>
              <option value="support">Suporte (leitura + reset de senha)</option>
              <option value="whitelabel">Whitelabel (apenas carteira de licenças)</option>
              <option value="super">Super Admin (acesso total)</option>
            </select>
          </div>
          <div>
            <label className="block text-xs text-[#8b93b0] mb-1">Senha (mín. 6 caracteres)</label>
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
              className="px-4 py-2 rounded-lg border border-[#232b42] text-xs text-[#8b93b0]"
            >
              Cancelar
            </button>
            <button
              type="submit"
              className="px-4 py-2 rounded-lg bg-[#ffd23f] text-[#0a0d14] text-xs font-semibold cursor-pointer"
            >
              Criar Administrador
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
