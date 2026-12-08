import React, { useEffect, useState } from 'react';
import { Download, Lock, ShieldCheck, UserCheck } from 'lucide-react';
import { AdminRole } from '../../shared/rodapro';
import { ApiError, apiFetch } from '../lib/api';
import { apkDownloadHref, formatAppVersion, useLatestRelease } from '../lib/useLatestRelease';

export interface AuthUser {
  id: string;
  username: string;
  role: AdminRole;
  email?: string | null;
}

export function LoginPage({ onSuccess }: { onSuccess: (user: AuthUser) => void }) {
  const latestRelease = useLatestRelease();
  const [needsBootstrap, setNeedsBootstrap] = useState<boolean | null>(null);
  const [hasEnvPasscode, setHasEnvPasscode] = useState(false);

  const [username, setUsername] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    apiFetch<{ needsBootstrap: boolean; hasEnvPasscode: boolean }>('/api/admin/auth-status')
      .then((res) => {
        setNeedsBootstrap(res.needsBootstrap);
        setHasEnvPasscode(res.hasEnvPasscode);
        if (res.needsBootstrap) {
          setUsername('admin');
        }
      })
      .catch(() => setNeedsBootstrap(false));
  }, []);

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    setError(null);

    if (needsBootstrap) {
      if (password.length < 6) {
        setError('A senha do Super Administrador deve ter ao menos 6 caracteres.');
        return;
      }
      if (password !== confirmPassword) {
        setError('As senhas digitadas não coincidem.');
        return;
      }
      setLoading(true);
      try {
        const res = await apiFetch<{ ok: boolean; role: AdminRole; name: string }>(
          '/api/admin/bootstrap',
          {
            method: 'POST',
            body: JSON.stringify({ username: username || 'admin', email, password }),
          }
        );
        onSuccess({ id: 'super', username: res.name, role: res.role, email });
      } catch (err) {
        setError(err instanceof ApiError ? err.message : 'Falha ao configurar administrador.');
      } finally {
        setLoading(false);
      }
      return;
    }

    setLoading(true);
    try {
      const res = await apiFetch<{ ok: boolean; role: AdminRole; name: string }>(
        '/api/admin/login',
        {
          method: 'POST',
          body: JSON.stringify({ username, password }),
        }
      );
      onSuccess({ id: 'session', username: res.name, role: res.role });
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Falha na autenticação.');
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="relative min-h-screen bg-[#0B1021] flex items-center justify-center p-6 overflow-hidden">
      <img
        src="/brand/towers.jpg"
        alt=""
        aria-hidden="true"
        className="pointer-events-none absolute inset-0 h-full w-full object-cover opacity-20"
      />
      <div className="pointer-events-none absolute inset-0 bg-gradient-to-br from-[#0B1021]/80 via-[#0B1021]/88 to-[#131A2E]/90" />
      <div className="relative w-full max-w-md bg-[#131A2E]/95 border border-[#1E293B] rounded-2xl p-8 shadow-2xl backdrop-blur">
        <div className="flex items-center gap-3 mb-6">
          <img
            src="/brand/logo.jpg"
            alt="Logo Roda Norte"
            className="w-12 h-12 rounded-xl object-cover ring-1 ring-[#F5B800]/70 shadow-[0_0_22px_rgba(245,184,0,0.18)]"
          />
          <div>
            <h1 className="text-xl font-bold text-[#e6ebff] font-display tracking-tight">
              Roda Norte
            </h1>
            <p className="text-xs text-[#8b93b0]">
              Ji-Paraná · Rondônia (UTC-4)
            </p>
          </div>
        </div>

        {needsBootstrap === null ? (
          <div className="py-8 text-center text-sm text-[#8b93b0]">
            Verificando estado do servidor...
          </div>
        ) : (
          <form onSubmit={handleSubmit} className="space-y-4">
            <div className="border-b border-[#232b42] pb-3">
              <div className="flex items-center gap-2 text-sm font-semibold text-[#e6ebff]">
                {needsBootstrap ? (
                  <>
                    <UserCheck className="w-4 h-4 text-[#ffd23f]" />
                    <span>Configuração Inicial — Super Administrador</span>
                  </>
                ) : (
                  <>
                    <ShieldCheck className="w-4 h-4 text-[#25D366]" />
                    <span>Acesso ao Painel Administrativo</span>
                  </>
                )}
              </div>
              <p className="text-xs text-[#8b93b0] mt-1">
                {needsBootstrap
                  ? 'Nenhum administrador cadastrado ainda. Defina as credenciais iniciais para liberar o painel.'
                  : hasEnvPasscode
                  ? 'Informe usuário e senha da equipe ou a senha mestra de administrador.'
                  : 'Autentique-se com seu usuário administrativo e senha.'}
              </p>
            </div>

            {error && (
              <div className="bg-[#ff4757]/10 border border-[#ff4757]/40 rounded-lg px-3.5 py-2.5 text-xs text-[#ff4757]">
                {error}
              </div>
            )}

            <div>
              <label className="block text-xs font-medium text-[#8b93b0] mb-1.5">
                {needsBootstrap
                  ? 'Usuário Super Admin'
                  : hasEnvPasscode
                  ? 'Usuário (opcional para senha mestra)'
                  : 'Usuário administrativo'}
              </label>
              <input
                type="text"
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                required={needsBootstrap || !hasEnvPasscode}
                placeholder="ex.: admin"
                autoComplete="username"
                className="w-full bg-[#0a0d14] border border-[#232b42] focus:border-[#ffd23f] focus:outline-none rounded-lg px-3.5 py-2.5 text-sm text-[#e6ebff] placeholder:text-[#8b93b0]/50"
              />
            </div>

            {needsBootstrap && (
              <div>
                <label className="block text-xs font-medium text-[#8b93b0] mb-1.5">
                  E-mail (opcional)
                </label>
                <input
                  type="email"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  placeholder="operacao@rodanorte.app.br"
                  className="w-full bg-[#0a0d14] border border-[#232b42] focus:border-[#ffd23f] focus:outline-none rounded-lg px-3.5 py-2.5 text-sm text-[#e6ebff] placeholder:text-[#8b93b0]/50"
                />
              </div>
            )}

            <div>
              <label className="block text-xs font-medium text-[#8b93b0] mb-1.5">Senha</label>
              <div className="relative">
                <input
                  type="password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  required
                  placeholder="••••••••"
                  autoComplete={needsBootstrap ? 'new-password' : 'current-password'}
                  className="w-full bg-[#0a0d14] border border-[#232b42] focus:border-[#ffd23f] focus:outline-none rounded-lg pl-3.5 pr-10 py-2.5 text-sm text-[#e6ebff] placeholder:text-[#8b93b0]/50"
                />
                <Lock className="w-4 h-4 text-[#8b93b0] absolute right-3 top-3" />
              </div>
            </div>

            {needsBootstrap && (
              <div>
                <label className="block text-xs font-medium text-[#8b93b0] mb-1.5">
                  Confirmar Senha
                </label>
                <input
                  type="password"
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  required
                  placeholder="••••••••"
                  autoComplete="new-password"
                  className="w-full bg-[#0a0d14] border border-[#232b42] focus:border-[#ffd23f] focus:outline-none rounded-lg px-3.5 py-2.5 text-sm text-[#e6ebff] placeholder:text-[#8b93b0]/50"
                />
              </div>
            )}

            <button
              type="submit"
              disabled={loading}
              className="w-full bg-[#ffd23f] hover:bg-[#ffd23f]/90 text-[#0a0d14] font-semibold text-sm py-2.5 px-4 rounded-lg transition-colors disabled:opacity-60 cursor-pointer"
            >
              {loading
                ? 'Processando...'
                : needsBootstrap
                ? 'Criar Super Admin e Entrar'
                : 'Entrar no Painel'}
            </button>

            <div className="pt-3 border-t border-[#232b42] text-[11px] text-[#8b93b0] leading-relaxed">
              Sessão protegida por cookie httpOnly (<span className="font-mono">ra_admin</span>),
              tokens Ed25519 para o app Android (<span className="font-mono">com.aistudio.rodanorte.jiparana</span>) e auditoria integral.
            </div>
          </form>
        )}

        <a
          href={apkDownloadHref(latestRelease)}
          className="mt-4 flex items-center justify-center gap-2 text-xs font-medium text-[#8b93b0] hover:text-[#ffd23f] transition-colors"
        >
          <Download className="w-4 h-4" />
          <span>
            Baixar app Android (APK
            {latestRelease ? ` ${formatAppVersion(latestRelease.version, latestRelease.versionName)}` : ''})
          </span>
        </a>
      </div>
    </div>
  );
}
