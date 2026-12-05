import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  Camera,
  CheckCircle2,
  Edit3,
  Plus,
  RefreshCw,
  Search,
  Sparkles,
  Trash2,
  XCircle,
} from 'lucide-react';
import { apiFetch } from '../lib/api';
import { AdminRole, formatBRL, formatDateTimeRO, ownsPackage } from '../../shared/rodapro';
import { EmptyState, Modal, StatusLabel, TableSkeleton } from '../components/ui';

export interface PlatformDraftPrefill {
  id?: string;
  name?: string;
  packageName: string;
  keywords?: string;
  notes?: string;
}

interface PlatformRow {
  id: string;
  name: string;
  package_name: string;
  keywords: string | null;
  logo: string | null;
  logo_b64?: string | null;
  mode: 'auto' | 'manual';
  min_fare_brl: number | null;
  max_fare_brl: number | null;
  active: number;
  notes: string | null;
  updated_at: string;
}

interface CapturedCandidate {
  package_name: string;
  offers_count: number;
  last_captured_at: string;
  latest_offer_id: string | null;
  sample_platform_name: string | null;
  sample_raw_text: string | null;
  has_image: boolean;
  registered: boolean;
  matched_platform: { id: string; name: string; active: boolean } | null;
  suggested_id: string;
  suggested_name: string;
  suggested_keywords: string;
}

export function PlatformsPage({
  role,
  onToast,
  prefillDraft,
  onConsumePrefill,
}: {
  role: AdminRole;
  onToast: (type: 'success' | 'error' | 'info' | 'warning', text: string) => void;
  prefillDraft?: PlatformDraftPrefill | null;
  onConsumePrefill?: () => void;
}) {
  const [items, setItems] = useState<PlatformRow[]>([]);
  const [candidates, setCandidates] = useState<CapturedCandidate[]>([]);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState('');
  const [testPkg, setTestPkg] = useState('br.com.devbase.rapidocar.prestador');

  const [modalOpen, setModalOpen] = useState(false);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [confirmDeleteTarget, setConfirmDeleteTarget] = useState<PlatformRow | null>(null);
  const logoInputRef = useRef<HTMLInputElement | null>(null);
  const [logoTarget, setLogoTarget] = useState<PlatformRow | null>(null);
  const [form, setForm] = useState({
    id: '',
    name: '',
    packageName: '',
    keywords: '',
    mode: 'manual' as 'auto' | 'manual',
    minFare: '',
    maxFare: '',
    active: true,
    notes: '',
  });

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const [platRes, candRes] = await Promise.all([
        apiFetch<{ items: PlatformRow[] }>('/api/admin/platforms'),
        apiFetch<{ items: CapturedCandidate[] }>('/api/admin/platforms/captured-candidates'),
      ]);
      setItems(platRes.items);
      setCandidates(candRes.items);
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao listar plataformas.');
    } finally {
      setLoading(false);
    }
  }, [onToast]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  useEffect(() => {
    if (!prefillDraft) return;
    const rawSlug = (
      prefillDraft.id ||
      prefillDraft.packageName
        .split('.')
        .filter((s) => !['com', 'br', 'app', 'driver', 'taxi', 'prestador'].includes(s.toLowerCase()))
        .pop() ||
      'nova-plataforma'
    )
      .toLowerCase()
      .replace(/[^a-z0-9-_]/g, '');

    setEditingId(null);
    setForm({
      id: rawSlug,
      name: prefillDraft.name || rawSlug.charAt(0).toUpperCase() + rawSlug.slice(1),
      packageName: prefillDraft.packageName,
      keywords: prefillDraft.keywords || rawSlug,
      mode: 'manual',
      minFare: '',
      maxFare: '',
      active: true,
      notes: prefillDraft.notes || 'Cadastrada via captura de dados do app',
    });
    setModalOpen(true);
    onConsumePrefill?.();
  }, [prefillDraft, onConsumePrefill]);

  function openNew() {
    setEditingId(null);
    setForm({
      id: '',
      name: '',
      packageName: '',
      keywords: '',
      mode: 'manual',
      minFare: '',
      maxFare: '',
      active: true,
      notes: '',
    });
    setModalOpen(true);
  }

  async function handleLogoFileChange(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    e.target.value = '';
    const target = logoTarget;
    if (!file || !target) return;
    try {
      const dataUrl = await new Promise<string>((resolve, reject) => {
        const reader = new FileReader();
        reader.onload = () => resolve(String(reader.result || ''));
        reader.onerror = () => reject(new Error('Falha ao ler a imagem.'));
        reader.readAsDataURL(file);
      });
      const img = await new Promise<HTMLImageElement>((resolve, reject) => {
        const image = new Image();
        image.onload = () => resolve(image);
        image.onerror = () => reject(new Error('Imagem inválida.'));
        image.src = dataUrl;
      });
      const canvas = document.createElement('canvas');
      canvas.width = 128;
      canvas.height = 128;
      const ctx = canvas.getContext('2d');
      if (!ctx) throw new Error('Canvas indisponível.');
      const scale = Math.min(128 / img.width, 128 / img.height);
      const w = img.width * scale;
      const h = img.height * scale;
      ctx.drawImage(img, (128 - w) / 2, (128 - h) / 2, w, h);
      const png = canvas.toDataURL('image/png');
      await apiFetch(`/api/admin/platforms/${target.id}/logo`, {
        method: 'POST',
        body: JSON.stringify({ imageBase64: png }),
      });
      onToast('success', `Logo da ${target.name} atualizada.`);
      loadData();
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao enviar a logo.');
    }
  }

  function openEdit(p: PlatformRow) {    setEditingId(p.id);
    setForm({
      id: p.id,
      name: p.name,
      packageName: p.package_name,
      keywords: p.keywords || '',
      mode: p.mode,
      minFare: p.min_fare_brl !== null ? String(p.min_fare_brl) : '',
      maxFare: p.max_fare_brl !== null ? String(p.max_fare_brl) : '',
      active: Boolean(p.active),
      notes: p.notes || '',
    });
    setModalOpen(true);
  }

  function openFromCapture(c: CapturedCandidate) {
    setEditingId(null);
    setForm({
      id: c.suggested_id,
      name: c.suggested_name,
      packageName: c.package_name,
      keywords: c.suggested_keywords,
      mode: 'manual',
      minFare: '',
      maxFare: '',
      active: true,
      notes: `Cadastrada via captura do app (${c.offers_count} oferta(s) capturada(s))`,
    });
    setModalOpen(true);
  }

  async function handleSave(e: React.FormEvent) {
    e.preventDefault();
    try {
      await apiFetch('/api/admin/platforms', {
        method: 'POST',
        body: JSON.stringify(form),
      });
      onToast('success', `Plataforma ${form.name} salva no catálogo remoto.`);
      setModalOpen(false);
      loadData();
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Falha ao salvar plataforma.');
    }
  }

  async function handleDelete(p: PlatformRow) {
    try {
      await apiFetch(`/api/admin/platforms/${p.id}`, { method: 'DELETE' });
      onToast('info', `Plataforma ${p.name} removida.`);
      setConfirmDeleteTarget(null);
      loadData();
    } catch (err) {
      onToast('error', err instanceof Error ? err.message : 'Erro ao remover plataforma.');
    }
  }

  const filteredItems = useMemo(() => {
    const q = search.trim().toLowerCase();
    if (!q) return items;
    return items.filter(
      (p) =>
        p.name.toLowerCase().includes(q) ||
        p.id.toLowerCase().includes(q) ||
        p.package_name.toLowerCase().includes(q) ||
        (p.keywords || '').toLowerCase().includes(q)
    );
  }, [items, search]);

  const activeCount = items.filter((p) => p.active).length;
  const unregisteredCandidates = candidates.filter((c) => !c.registered);

  const testResults = items.map((p) => ({
    platform: p,
    result: ownsPackage(testPkg, { ...p, active: Boolean(p.active) }),
  }));
  const matchedAny = testResults.find((r) => r.result.matched && r.platform.active);

  return (
    <div className="space-y-4">
      {/* Header */}
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="text-lg font-bold text-[#e6ebff] font-display">Plataformas</h2>
          <p className="text-xs text-[#8b93b0] mt-0.5">
            Apps monitorados pelo Roda Norte — o painel manda, o app obedece
          </p>
        </div>
        <div className="flex items-center gap-2.5">
          <button
            type="button"
            onClick={loadData}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg border border-[#232b42] bg-[#141a2a] hover:border-[#4a9eff] text-xs font-medium text-[#e6ebff] cursor-pointer"
          >
            <RefreshCw className="w-3.5 h-3.5" />
            <span>Atualizar</span>
          </button>
          <button
            type="button"
            onClick={openNew}
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-lg bg-[#6366f1] hover:bg-[#5558e6] text-white text-xs font-semibold cursor-pointer"
          >
            <Plus className="w-4 h-4" />
            <span>Nova Plataforma</span>
          </button>
        </div>
      </div>

      {/* Summary Strip */}
      <div className="bg-[#141a2a] border border-[#232b42] rounded-xl px-6 py-4 grid grid-cols-2 sm:grid-cols-4 gap-4">
        <div className="sm:border-r border-[#232b42] pr-4">
          <p className="text-lg font-bold font-mono tabular-nums text-[#e6ebff]">{items.length}</p>
          <p className="text-[11px] text-[#8b93b0] mt-0.5">Plataformas</p>
        </div>
        <div className="sm:border-r border-[#232b42] pr-4">
          <p className="text-lg font-bold font-mono tabular-nums text-[#25D366]">{activeCount}</p>
          <p className="text-[11px] text-[#8b93b0] mt-0.5">Ativas</p>
        </div>
        <div className="sm:border-r border-[#232b42] pr-4">
          <p className="text-lg font-bold font-mono tabular-nums text-[#e6ebff]">
            {filteredItems.length}
          </p>
          <p className="text-[11px] text-[#8b93b0] mt-0.5">Exibidas</p>
        </div>
        <div>
          <p
            className={`text-lg font-bold font-mono tabular-nums ${
              unregisteredCandidates.length > 0 ? 'text-[#ffd23f]' : 'text-[#8b93b0]'
            }`}
          >
            {unregisteredCandidates.length}
          </p>
          <p className="text-[11px] text-[#8b93b0] mt-0.5">Capturas não cadastradas</p>
        </div>
      </div>

      {/* Cadastramento Rápido via Capturas do App */}
      <div className="bg-[#141a2a] border border-[#232b42] rounded-xl p-4 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <Camera className="w-4 h-4 text-[#ffd23f]" />
            <div>
              <h3 className="text-xs font-semibold text-[#e6ebff]">
                Cadastramento via Captura de Dados do App
              </h3>
              <p className="text-[11px] text-[#8b93b0]">
                Packages detectados automaticamente nos prints enviados pelos aparelhos autorizados pelo ADM em Dispositivos
              </p>
            </div>
          </div>
          {unregisteredCandidates.length > 0 && (
            <StatusLabel
              tone="amber"
              label={`${unregisteredCandidates.length} pendente(s) de cadastro`}
            />
          )}
        </div>

        {candidates.length === 0 ? (
          <p className="text-xs text-[#8b93b0] py-2">
            Nenhuma captura recebida ainda. Habilite a captura automática em Dispositivos → Monitorar para identificar novos aplicativos de corrida em campo.
          </p>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-3">
            {candidates.map((cand) => (
              <div
                key={cand.package_name}
                className={`bg-[#0a0d14] border rounded-lg p-3 flex flex-col justify-between gap-3 ${
                  cand.registered ? 'border-[#232b42]' : 'border-[#ffd23f]/50'
                }`}
              >
                <div className="space-y-2">
                  <div className="flex items-start justify-between gap-2">
                    <div className="min-w-0">
                      <p className="font-mono text-xs font-semibold text-[#4a9eff] truncate">
                        {cand.package_name}
                      </p>
                      <p className="text-[11px] text-[#8b93b0] mt-0.5">
                        {cand.offers_count} print(s) · último {formatDateTimeRO(cand.last_captured_at)}
                      </p>
                    </div>
                    {cand.registered ? (
                      <StatusLabel
                        tone="green"
                        label={cand.matched_platform?.name || 'Cadastrada'}
                      />
                    ) : (
                      <StatusLabel tone="amber" label="Nova captura" />
                    )}
                  </div>

                  {cand.has_image && cand.latest_offer_id && (
                    <img
                      src={`/api/admin/platform-candidates/${cand.latest_offer_id}/image`}
                      alt={`Card detectado de ${cand.package_name}`}
                      loading="lazy"
                      className="w-full h-36 object-cover rounded border border-[#232b42]"
                    />
                  )}

                  {cand.sample_raw_text && (
                    <pre className="p-2 rounded bg-[#0f1422] border border-[#232b42] text-[10px] font-mono text-[#8b93b0] whitespace-pre-wrap break-words line-clamp-3">
                      {cand.sample_raw_text}
                    </pre>
                  )}
                </div>

                <div className="flex items-center justify-between gap-2 pt-2 border-t border-[#232b42]">
                  <button
                    type="button"
                    onClick={() => setTestPkg(cand.package_name)}
                    className="text-[11px] text-[#8b93b0] hover:text-[#e6ebff] cursor-pointer"
                  >
                    Testar match
                  </button>
                  {!cand.registered ? (
                    <button
                      type="button"
                      onClick={() => openFromCapture(cand)}
                      className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-[#ffd23f] text-[#0a0d14] text-[11px] font-semibold cursor-pointer"
                    >
                      <Sparkles className="w-3 h-3" />
                      <span>Cadastrar via Captura</span>
                    </button>
                  ) : (
                    <button
                      type="button"
                      onClick={() => {
                        const existing = items.find((p) => p.id === cand.matched_platform?.id);
                        if (existing) openEdit(existing);
                      }}
                      className="px-2.5 py-1 rounded border border-[#232b42] hover:border-[#4a9eff] text-[11px] text-[#e6ebff] cursor-pointer"
                    >
                      Editar regra
                    </button>
                  )}
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Search */}
      <div className="relative">
        <Search className="w-4 h-4 text-[#8b93b0] absolute left-3.5 top-2.5" />
        <input
          type="text"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          placeholder="Buscar por nome, package ou palavra-chave"
          className="w-full bg-[#141a2a] border border-[#232b42] rounded-lg pl-10 pr-3 py-2 text-xs text-[#e6ebff] placeholder:text-[#8b93b0]/70 focus:border-[#6366f1] focus:outline-none"
        />
      </div>

      {/* Table */}
      <div className="bg-[#141a2a] border border-[#232b42] rounded-xl overflow-hidden">
        {loading ? (
          <TableSkeleton rows={7} cols={8} />
        ) : filteredItems.length === 0 ? (
          <EmptyState
            title="Nenhuma plataforma encontrada"
            description="Ajuste a busca ou cadastre uma nova plataforma manualmente ou via captura."
          />
        ) : (
          <div className="overflow-x-auto">
            <input
              ref={logoInputRef}
              type="file"
              accept="image/*"
              className="hidden"
              onChange={handleLogoFileChange}
            />
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-[#232b42] text-[10px] uppercase tracking-wider font-semibold text-[#8b93b0] bg-[#0f1422]">
                  <th className="py-3 px-4">Plataforma</th>
                  <th className="py-3 px-4">Package</th>
                  <th className="py-3 px-4">Modo</th>
                  <th className="py-3 px-4">Tarifa</th>
                  <th className="py-3 px-4">Chaves</th>
                  <th className="py-3 px-4">Status</th>
                  <th className="py-3 px-4">Atualizado</th>
                  <th className="py-3 px-4 text-right"></th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#232b42] text-xs">
                {filteredItems.map((p) => (
                  <tr key={p.id} className="hover:bg-[#0f1422]/70 transition-colors">
                    <td className="py-3.5 px-4">
                      <div className="flex items-center gap-2">
                        {p.logo_b64 ? (
                          <img
                            src={`data:image/png;base64,${p.logo_b64}`}
                            alt={`Logo ${p.name}`}
                            className="w-8 h-8 rounded-lg object-contain bg-[#0a0d14] border border-[#232b42]"
                          />
                        ) : (
                          <div className="w-8 h-8 rounded-lg bg-[#0a0d14] border border-dashed border-[#232b42]" />
                        )}
                        <div>
                          <p className="font-semibold text-[#e6ebff]">{p.name}</p>
                          <p className="text-[11px] font-mono text-[#8b93b0]">{p.id}</p>
                        </div>
                      </div>
                    </td>
                    <td className="py-3.5 px-4 font-mono text-[#4a9eff]">{p.package_name}</td>
                    <td className="py-3.5 px-4 whitespace-nowrap">
                      <span
                        className={`inline-block px-2 py-0.5 rounded border text-[11px] font-medium ${
                          p.mode === 'auto'
                            ? 'border-[#ffd23f]/50 bg-[#ffd23f]/10 text-[#ffd23f]'
                            : 'border-[#ff9f43]/50 bg-[#ff9f43]/10 text-[#ff9f43]'
                        }`}
                      >
                        {p.mode === 'auto' ? 'Auto' : 'Manual'}
                      </span>
                    </td>
                    <td className="py-3.5 px-4 font-mono tabular-nums text-[#8b93b0] whitespace-nowrap">
                      {p.min_fare_brl || p.max_fare_brl
                        ? `${p.min_fare_brl ? formatBRL(p.min_fare_brl) : '—'} – ${
                            p.max_fare_brl ? formatBRL(p.max_fare_brl) : '—'
                          }`
                        : '— —'}
                    </td>
                    <td className="py-3.5 px-4 font-mono text-[#8b93b0]">
                      {p.keywords || '—'}
                    </td>
                    <td className="py-3.5 px-4 whitespace-nowrap">
                      <StatusLabel
                        tone={p.active ? 'green' : 'muted'}
                        label={p.active ? 'Ativa' : 'Inativa'}
                      />
                    </td>
                    <td className="py-3.5 px-4 font-mono tabular-nums text-[11px] text-[#8b93b0] whitespace-nowrap">
                      {formatDateTimeRO(p.updated_at)}
                    </td>
                    <td className="py-3.5 px-4 text-right whitespace-nowrap">
                      <div className="inline-flex items-center gap-1.5">
                        <button
                          type="button"
                          onClick={() => {
                            setLogoTarget(p);
                            window.setTimeout(() => logoInputRef.current?.click(), 0);
                          }}
                          className="p-1.5 rounded border border-[#232b42] hover:border-[#4a9eff] text-[#8b93b0] hover:text-[#4a9eff] cursor-pointer"
                          title="Enviar logo da plataforma (PNG/JPG)"
                        >
                          <Camera className="w-3.5 h-3.5" />
                        </button>
                        <button
                          type="button"
                          onClick={() => openEdit(p)}
                          className="px-2.5 py-1 rounded border border-[#232b42] bg-[#0f1422] hover:border-[#ffd23f] text-[11px] text-[#e6ebff] hover:text-[#ffd23f] cursor-pointer"
                        >
                          Editar
                        </button>
                        {role !== 'operator' && (
                          <button
                            type="button"
                            onClick={() => setConfirmDeleteTarget(p)}
                            className="px-2.5 py-1 rounded border border-[#ff4757]/40 bg-[#ff4757]/10 hover:bg-[#ff4757]/20 text-[11px] text-[#ff4757] cursor-pointer"
                          >
                            Excluir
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
      </div>

      {/* Prévia de Detecção ownsPackage */}
      <div className="bg-[#141a2a] border border-[#232b42] rounded-xl p-4 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h3 className="text-xs font-semibold text-[#e6ebff]">
              Prévia de Detecção no App (<span className="font-mono">ownsPackage</span>)
            </h3>
            <p className="text-[11px] text-[#8b93b0]">
              Match por package exato, prefixo (<span className="font-mono">package_name.</span>) ou keyword (≥ 3 chars)
            </p>
          </div>
          {matchedAny ? (
            <div className="inline-flex items-center gap-1.5 text-xs text-[#25D366] font-medium">
              <CheckCircle2 className="w-4 h-4" />
              <span>
                Detectado: {matchedAny.platform.name} ({matchedAny.result.reason}
                {matchedAny.result.matchedKeyword
                  ? ` "${matchedAny.result.matchedKeyword}"`
                  : ''}
                ) · Modo {matchedAny.platform.mode.toUpperCase()}
              </span>
            </div>
          ) : (
            <div className="inline-flex items-center gap-1.5 text-xs text-[#ff4757] font-medium">
              <XCircle className="w-4 h-4" />
              <span>Nenhuma plataforma ativa corresponde a este package</span>
            </div>
          )}
        </div>

        <div className="relative">
          <Search className="w-4 h-4 text-[#8b93b0] absolute left-3 top-2.5" />
          <input
            type="text"
            value={testPkg}
            onChange={(e) => setTestPkg(e.target.value)}
            placeholder="Digite um Android packageName, ex.: com.taxsee.driver"
            className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg pl-9 pr-3 py-2 text-xs font-mono text-[#e6ebff] focus:border-[#ffd23f] focus:outline-none"
          />
        </div>
      </div>

      {/* Modal Upsert */}
      <Modal
        open={modalOpen}
        title={editingId ? `Editar Plataforma (${editingId})` : 'Nova Plataforma'}
        subtitle="Salva diretamente no catálogo remoto lido pelos dispositivos no próximo heartbeat"
        onClose={() => setModalOpen(false)}
      >
        <form onSubmit={handleSave} className="space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">ID (slug)</label>
              <input
                required
                disabled={Boolean(editingId)}
                value={form.id}
                onChange={(e) => setForm({ ...form, id: e.target.value })}
                placeholder="ex.: maxim"
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs font-mono text-[#e6ebff] disabled:opacity-60"
              />
            </div>
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">Nome</label>
              <input
                required
                value={form.name}
                onChange={(e) => setForm({ ...form, name: e.target.value })}
                placeholder="ex.: Maxim Motorista"
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
              />
            </div>
            <div className="sm:col-span-2">
              <label className="block text-xs text-[#8b93b0] mb-1">Android Package Name</label>
              <input
                required
                value={form.packageName}
                onChange={(e) => setForm({ ...form, packageName: e.target.value })}
                placeholder="com.taxsee.driver"
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs font-mono text-[#e6ebff]"
              />
            </div>
            <div className="sm:col-span-2">
              <label className="block text-xs text-[#8b93b0] mb-1">
                Palavras-chave alternativas (separadas por |)
              </label>
              <input
                value={form.keywords}
                onChange={(e) => setForm({ ...form, keywords: e.target.value })}
                placeholder="maxim|taxsee"
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs font-mono text-[#e6ebff]"
              />
            </div>
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">Modo do Robô</label>
              <select
                value={form.mode}
                onChange={(e) =>
                  setForm({ ...form, mode: e.target.value as 'auto' | 'manual' })
                }
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
              >
                <option value="manual">Manual (semáforo sugere)</option>
                <option value="auto">Auto (aceite automático)</option>
              </select>
            </div>
            <div className="flex items-end pb-2">
              <label className="inline-flex items-center gap-2 text-xs text-[#e6ebff] cursor-pointer">
                <input
                  type="checkbox"
                  checked={form.active}
                  onChange={(e) => setForm({ ...form, active: e.target.checked })}
                  className="accent-[#ffd23f]"
                />
                <span>Plataforma ativa no catálogo</span>
              </label>
            </div>
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">Piso Tarifa R$ (opcional)</label>
              <input
                type="number"
                step="0.01"
                value={form.minFare}
                onChange={(e) => setForm({ ...form, minFare: e.target.value })}
                placeholder="Herda global"
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs font-mono text-[#e6ebff]"
              />
            </div>
            <div>
              <label className="block text-xs text-[#8b93b0] mb-1">Teto Tarifa R$ (opcional)</label>
              <input
                type="number"
                step="0.01"
                value={form.maxFare}
                onChange={(e) => setForm({ ...form, maxFare: e.target.value })}
                placeholder="Herda global"
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs font-mono text-[#e6ebff]"
              />
            </div>
            <div className="sm:col-span-2">
              <label className="block text-xs text-[#8b93b0] mb-1">Notas operacionais</label>
              <input
                value={form.notes}
                onChange={(e) => setForm({ ...form, notes: e.target.value })}
                className="w-full bg-[#0a0d14] border border-[#232b42] rounded-lg px-3 py-2 text-xs text-[#e6ebff]"
              />
            </div>
          </div>

          <div className="flex justify-end gap-2 pt-2">
            <button
              type="button"
              onClick={() => setModalOpen(false)}
              className="px-4 py-2 rounded-lg border border-[#232b42] text-xs text-[#8b93b0] cursor-pointer"
            >
              Cancelar
            </button>
            <button
              type="submit"
              className="px-4 py-2 rounded-lg bg-[#ffd23f] text-[#0a0d14] text-xs font-semibold cursor-pointer"
            >
              Salvar Plataforma
            </button>
          </div>
        </form>
      </Modal>

      {/* Modal Confirmação Exclusão */}
      <Modal
        open={Boolean(confirmDeleteTarget)}
        title="Excluir plataforma do catálogo?"
        subtitle={
          confirmDeleteTarget
            ? `${confirmDeleteTarget.name} (${confirmDeleteTarget.package_name})`
            : ''
        }
        onClose={() => setConfirmDeleteTarget(null)}
        maxWidth="max-w-md"
      >
        {confirmDeleteTarget && (
          <div className="space-y-4 text-xs">
            <p className="text-[#8b93b0] leading-relaxed">
              Os dispositivos deixarão de monitorar este package após o próximo heartbeat.
            </p>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setConfirmDeleteTarget(null)}
                className="px-4 py-2 rounded-lg border border-[#232b42] text-xs text-[#8b93b0] cursor-pointer"
              >
                Cancelar
              </button>
              <button
                type="button"
                onClick={() => handleDelete(confirmDeleteTarget)}
                className="inline-flex items-center gap-1.5 px-4 py-2 rounded-lg bg-[#ff4757] text-white text-xs font-semibold cursor-pointer"
              >
                <Trash2 className="w-3.5 h-3.5" />
                <span>Excluir</span>
              </button>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
}
