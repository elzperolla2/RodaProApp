import React, { useEffect, useState } from 'react';
import { Megaphone, Send } from 'lucide-react';
import { apiFetch } from '../lib/api';
import { formatDateTimeRO } from '../../shared/rodapro';
import { StatusLabel } from '../components/ui';

interface MuralPost {
  id: string;
  author_name: string;
  author_role: string;
  title: string;
  content: string;
  priority: 'NORMAL' | 'ALTA' | 'URGENTE';
  published_at: string;
}

interface NotificationRow {
  id: string;
  driver_id: string | null;
  driver_name: string | null;
  title: string;
  body: string;
  category: string;
  created_at: string;
}

export function MuralPage({
  onToast,
}: {
  onToast: (type: 'success' | 'error' | 'info', text: string) => void;
}) {
  const [posts, setPosts] = useState<MuralPost[]>([]);
  const [notifications, setNotifications] = useState<NotificationRow[]>([]);
  const [drivers, setDrivers] = useState<Array<{ id: string; full_name: string }>>([]);
  const [driversError, setDriversError] = useState<string | null>(null);
  const [driversReloadKey, setDriversReloadKey] = useState(0);

  const [postForm, setPostForm] = useState({
    title: '',
    content: '',
    priority: 'NORMAL' as 'NORMAL' | 'ALTA' | 'URGENTE',
  });

  const [notifForm, setNotifForm] = useState({
    driverId: '',
    title: '',
    body: '',
    category: 'SISTEMA',
  });

  async function loadData() {
    try {
      const muralRes = await apiFetch<{ posts: MuralPost[]; notifications: NotificationRow[] }>(
        '/api/admin/mural'
      );
      setPosts(muralRes.posts);
      setNotifications(muralRes.notifications);
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao carregar mural.');
    }
  }

  useEffect(() => {
    loadData();
  }, []);

  useEffect(() => {
    let alive = true;
    setDriversError(null);
    apiFetch<{ items: Array<{ id: string; full_name: string }> }>('/api/admin/drivers?pageSize=100')
      .then((res) => {
        if (alive) setDrivers(res.items || []);
      })
      .catch((err) => {
        if (!alive) return;
        const message =
          err instanceof Error ? err.message : 'Erro ao carregar a lista de motoristas.';
        setDrivers([]);
        setDriversError(message);
        onToast('error', message);
      });
    return () => {
      alive = false;
    };
  }, [driversReloadKey, onToast]);

  async function handlePublishPost(e: React.FormEvent) {
    e.preventDefault();
    try {
      await apiFetch('/api/admin/mural', {
        method: 'POST',
        body: JSON.stringify(postForm),
      });
      onToast('success', 'Aviso publicado no mural dos motoristas.');
      setPostForm({ title: '', content: '', priority: 'NORMAL' });
      loadData();
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao publicar aviso.');
    }
  }

  async function handleSendNotification(e: React.FormEvent) {
    e.preventDefault();
    try {
      const res = await apiFetch<{ sentCount: number }>('/api/admin/notifications', {
        method: 'POST',
        body: JSON.stringify({
          driverId: notifForm.driverId || undefined,
          title: notifForm.title,
          body: notifForm.body,
          category: notifForm.category,
        }),
      });
      onToast('success', `Notificação enviada para ${res.sentCount} motorista(s).`);
      setNotifForm({ driverId: '', title: '', body: '', category: 'SISTEMA' });
      loadData();
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao enviar notificação.');
    }
  }

  return (
    <div className="space-y-6">
      <div>
        <h2 className="text-lg font-bold text-[#e6ebff] font-display">
          Mural de Avisos e Notificações
        </h2>
        <p className="text-xs text-[#8b93b0] mt-0.5">
          Comunicados globais (<span className="font-mono">/api/v1/mural</span>) e mensagens diretas ao app
        </p>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Publish Mural */}
        <form
          onSubmit={handlePublishPost}
          className="bg-[#141a2a] border border-[#232b42] rounded-xl p-5 space-y-4"
        >
          <div className="flex items-center gap-2 text-sm font-semibold text-[#e6ebff]">
            <Megaphone className="w-4 h-4 text-[#ffd23f]" />
            <span>Publicar Comunicado no Mural</span>
          </div>
          <div>
            <label className="block text-xs text-[#8b93b0] mb-1">Título</label>
            <input
              required
              value={postForm.title}
              onChange={(e) => setPostForm({ ...postForm, title: e.target.value })}
              placeholder="ex.: Nova tarifa mínima em Ji-Paraná"
              className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
            />
          </div>
          <div>
            <label className="block text-xs text-[#8b93b0] mb-1">Prioridade</label>
            <select
              value={postForm.priority}
              onChange={(e) =>
                setPostForm({
                  ...postForm,
                  priority: e.target.value as 'NORMAL' | 'ALTA' | 'URGENTE',
                })
              }
              className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
            >
              <option value="NORMAL">Normal</option>
              <option value="ALTA">Alta</option>
              <option value="URGENTE">Urgente</option>
            </select>
          </div>
          <div>
            <label className="block text-xs text-[#8b93b0] mb-1">Conteúdo</label>
            <textarea
              rows={3}
              required
              value={postForm.content}
              onChange={(e) => setPostForm({ ...postForm, content: e.target.value })}
              className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
            />
          </div>
          <div className="flex justify-end">
            <button
              type="submit"
              className="px-4 py-2 rounded-lg bg-[#ffd23f] text-[#0a0d14] text-xs font-semibold cursor-pointer"
            >
              Publicar no Mural
            </button>
          </div>
        </form>

        {/* Direct / Broadcast Notification */}
        <form
          onSubmit={handleSendNotification}
          className="bg-[#141a2a] border border-[#232b42] rounded-xl p-5 space-y-4"
        >
          <div className="flex items-center gap-2 text-sm font-semibold text-[#e6ebff]">
            <Send className="w-4 h-4 text-[#4a9eff]" />
            <span>Enviar Notificação Direta ou Broadcast</span>
          </div>
          <div>
            <label className="block text-xs text-[#8b93b0] mb-1">Destinatário</label>
            <select
              value={notifForm.driverId}
              onChange={(e) => setNotifForm({ ...notifForm, driverId: e.target.value })}
              className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
            >
              <option value="">Todos os motoristas ativos (Broadcast)</option>
              {drivers.map((d) => (
                <option key={d.id} value={d.id}>
                  {d.full_name}
                </option>
              ))}
            </select>
            {driversError && (
              <div
                role="alert"
                className="mt-2 rounded-lg border border-[#ff4757]/50 bg-[#ff4757]/10 p-2.5 text-[11px]"
              >
                <p className="font-semibold text-[#ff4757]">
                  Lista de motoristas indisponível. O broadcast continua funcionando.
                </p>
                <p className="mt-1 text-[#8b93b0]">{driversError}</p>
                <button
                  type="button"
                  onClick={() => setDriversReloadKey((key) => key + 1)}
                  className="mt-1.5 px-2.5 py-1 rounded border border-[#ff4757]/60 text-[#ff4757] font-semibold cursor-pointer"
                >
                  Tentar novamente
                </button>
              </div>
            )}
          </div>
          <div>
            <label className="block text-xs text-[#8b93b0] mb-1">Título</label>
            <input
              required
              value={notifForm.title}
              onChange={(e) => setNotifForm({ ...notifForm, title: e.target.value })}
              className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
            />
          </div>
          <div>
            <label className="block text-xs text-[#8b93b0] mb-1">Mensagem</label>
            <textarea
              rows={3}
              required
              value={notifForm.body}
              onChange={(e) => setNotifForm({ ...notifForm, body: e.target.value })}
              className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
            />
          </div>
          <div className="flex justify-end">
            <button
              type="submit"
              className="px-4 py-2 rounded-lg bg-[#4a9eff] text-[#0a0d14] text-xs font-semibold cursor-pointer"
            >
              Enviar Notificação
            </button>
          </div>
        </form>
      </div>

      {/* History */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="bg-[#141a2a] border border-[#232b42] rounded-xl overflow-hidden">
          <div className="px-5 py-3.5 border-b border-[#232b42] text-sm font-semibold">
            Histórico do Mural
          </div>
          <div className="divide-y divide-[#232b42]">
            {posts.map((p) => (
              <div key={p.id} className="p-4 space-y-1.5 text-xs">
                <div className="flex items-center justify-between gap-2">
                  <span className="font-semibold text-[#e6ebff]">{p.title}</span>
                  <StatusLabel
                    tone={
                      p.priority === 'URGENTE'
                        ? 'red'
                        : p.priority === 'ALTA'
                        ? 'amber'
                        : 'blue'
                    }
                    label={p.priority}
                  />
                </div>
                <p className="text-[#8b93b0] leading-relaxed">{p.content}</p>
                <p className="text-[11px] font-mono text-[#8b93b0]">
                  {p.author_name} · {formatDateTimeRO(p.published_at)}
                </p>
              </div>
            ))}
          </div>
        </div>

        <div className="bg-[#141a2a] border border-[#232b42] rounded-xl overflow-hidden">
          <div className="px-5 py-3.5 border-b border-[#232b42] text-sm font-semibold">
            Notificações Enviadas
          </div>
          <div className="divide-y divide-[#232b42]">
            {notifications.length === 0 ? (
              <div className="p-8 text-center text-xs text-[#8b93b0]">
                Nenhuma notificação enviada ainda.
              </div>
            ) : (
              notifications.map((n) => (
                <div key={n.id} className="p-4 space-y-1 text-xs">
                  <div className="flex items-center justify-between">
                    <span className="font-semibold text-[#e6ebff]">{n.title}</span>
                    <span className="text-[11px] text-[#4a9eff]">
                      {n.driver_name || 'Motorista'}
                    </span>
                  </div>
                  <p className="text-[#8b93b0]">{n.body}</p>
                  <p className="text-[11px] font-mono text-[#8b93b0]">
                    {formatDateTimeRO(n.created_at)}
                  </p>
                </div>
              ))
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
