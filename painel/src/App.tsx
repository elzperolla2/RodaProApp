import React, { useCallback, useEffect, useState } from 'react';
import { apiFetch } from './lib/api';
import { NavSection, canAccessSection } from '../shared/rodapro';
import { AuthUser, LoginPage } from './pages/LoginPage';
import { ShellLayout } from './components/ShellLayout';
import { ToastContainer, ToastMessage } from './components/ui';
import { DashboardPage } from './pages/DashboardPage';
import { DriversPage } from './pages/DriversPage';
import { LicensesPage } from './pages/LicensesPage';
import { PlatformsPage, PlatformDraftPrefill } from './pages/PlatformsPage';
import { OffersPage } from './pages/OffersPage';
import { RidesDataPage } from './pages/RidesDataPage';
import { DevicesPage } from './pages/DevicesPage';
import { CapturesPage } from './pages/CapturesPage';
import { AppConfigPage } from './pages/AppConfigPage';
import { MuralPage } from './pages/MuralPage';
import { FinanceiroPage } from './pages/FinanceiroPage';
import { AdminsPage } from './pages/AdminsPage';
import { LogsPage } from './pages/LogsPage';
import { ShiftHistoryPage } from './pages/ShiftHistoryPage';
import { allNavLeaves } from './lib/nav';

// A ordem de navegação vem de `lib/nav.ts` para que menu, URL e fallback de
// permissão nunca fiquem dessincronizados (a página de Turnos já existia, mas
// estava fora do roteador e do menu).
const VALID_SECTIONS: NavSection[] = allNavLeaves().map((leaf) => leaf.id);
const FALLBACK_SECTIONS: NavSection[] = [
  'dashboard',
  'drivers',
  'devices',
  'offers',
  'licenses',
  'financeiro',
  'mural',
];

function getSectionFromUrl(role?: AuthUser['role']): NavSection {
  const path = window.location.pathname.replace(/^\//, '').split('/')[0] as NavSection;
  if (VALID_SECTIONS.includes(path)) {
    if (!role || canAccessSection(role, path)) return path;
  }
  if (role && !canAccessSection(role, 'dashboard')) {
    return (
      FALLBACK_SECTIONS.find((section) => canAccessSection(role, section)) ||
      VALID_SECTIONS.find((section) => canAccessSection(role, section)) ||
      'licenses'
    );
  }
  return 'dashboard';
}

export default function App() {
  const [user, setUser] = useState<AuthUser | null>(null);
  const [checkingSession, setCheckingSession] = useState(true);
  const [section, setSection] = useState<NavSection>('dashboard');
  const [toasts, setToasts] = useState<ToastMessage[]>([]);
  const [offersDeviceFilter, setOffersDeviceFilter] = useState<string | null>(null);
  const [platformDraft, setPlatformDraft] = useState<PlatformDraftPrefill | null>(null);

  const pushToast = useCallback(
    (type: ToastMessage['type'], text: string) => {
      const id = `${Date.now()}-${Math.random().toString(36).slice(2, 7)}`;
      setToasts((prev) => [...prev, { id, type, text }]);
      setTimeout(() => {
        setToasts((prev) => prev.filter((t) => t.id !== id));
      }, 4500);
    },
    []
  );

  useEffect(() => {
    apiFetch<AuthUser>('/api/admin/me')
      .then((me) => {
        setUser(me);
        const initial = getSectionFromUrl(me.role);
        setSection(initial);
        if (window.location.pathname === '/' || window.location.pathname === '/login') {
          window.history.replaceState({}, '', `/${initial}`);
        }
      })
      .catch(() => {
        setUser(null);
      })
      .finally(() => setCheckingSession(false));
  }, []);

  useEffect(() => {
    const onPopState = () => {
      if (user) {
        setSection(getSectionFromUrl(user.role));
      }
    };
    window.addEventListener('popstate', onPopState);
    return () => window.removeEventListener('popstate', onPopState);
  }, [user]);

  const handleNavigate = useCallback(
    (next: NavSection) => {
      if (user && !canAccessSection(user.role, next)) {
        pushToast('error', 'Seu papel não possui acesso a este módulo.');
        return;
      }
      setSection(next);
      window.history.pushState({}, '', `/${next}`);
    },
    [user, pushToast]
  );

  const handleViewDeviceOffers = useCallback(
    (hwidOrCode: string) => {
      setOffersDeviceFilter(hwidOrCode);
      handleNavigate('offers');
    },
    [handleNavigate]
  );

  const handleRegisterPlatformFromOffer = useCallback(
    (draft: PlatformDraftPrefill) => {
      if (user && !canAccessSection(user.role, 'platforms')) {
        pushToast('error', 'Seu papel não possui acesso ao cadastro de Plataformas.');
        return;
      }
      setPlatformDraft(draft);
      handleNavigate('platforms');
    },
    [user, handleNavigate, pushToast]
  );

  const consumeDeviceFilter = useCallback(() => setOffersDeviceFilter(null), []);
  const consumePlatformDraft = useCallback(() => setPlatformDraft(null), []);

  async function handleLogout() {
    await apiFetch('/api/admin/logout', { method: 'POST', body: '{}' }).catch(() => {});
    setUser(null);
    window.history.replaceState({}, '', '/login');
  }

  function handleLoginSuccess(loggedUser: AuthUser) {
    setUser(loggedUser);
    const target = getSectionFromUrl(loggedUser.role);
    setSection(target);
    window.history.replaceState({}, '', `/${target}`);
  }

  if (checkingSession) {
    return (
      <div className="min-h-screen bg-[#0a0d14] flex items-center justify-center text-xs text-[#8b93b0]">
        Validando sessão administrativa...
      </div>
    );
  }

  if (!user) {
    return (
      <>
        <LoginPage onSuccess={handleLoginSuccess} />
        <ToastContainer
          toasts={toasts}
          onDismiss={(id) => setToasts((prev) => prev.filter((t) => t.id !== id))}
        />
      </>
    );
  }

  return (
    <>
      <ShellLayout
        user={user}
        activeSection={section}
        onNavigate={handleNavigate}
        onLogout={handleLogout}
      >
        {section === 'dashboard' && <DashboardPage onToast={pushToast} />}
        {section === 'drivers' && <DriversPage role={user.role} onToast={pushToast} />}
        {section === 'licenses' && <LicensesPage role={user.role} onToast={pushToast} />}
        {section === 'platforms' && (
          <PlatformsPage
            role={user.role}
            onToast={pushToast}
            prefillDraft={platformDraft}
            onConsumePrefill={consumePlatformDraft}
          />
        )}
        {section === 'offers' && (
          <OffersPage
            role={user.role}
            onToast={pushToast}
            initialDeviceFilter={offersDeviceFilter}
            onConsumeDeviceFilter={consumeDeviceFilter}
            onRegisterPlatformFromOffer={handleRegisterPlatformFromOffer}
          />
        )}
        {section === 'rides-data' && <RidesDataPage onToast={pushToast} />}
        {section === 'devices' && (
          <DevicesPage
            role={user.role}
            onToast={pushToast}
            onViewDeviceOffers={handleViewDeviceOffers}
          />
        )}
        {section === 'captures' && <CapturesPage onToast={pushToast} />}
        {section === 'app-config' && <AppConfigPage onToast={pushToast} />}
        {section === 'mural' && <MuralPage onToast={pushToast} />}
        {section === 'financeiro' && <FinanceiroPage onToast={pushToast} />}
        {section === 'shift-history' && <ShiftHistoryPage onToast={pushToast} />}
        {section === 'admins' && <AdminsPage onToast={pushToast} />}
        {section === 'logs' && <LogsPage onToast={pushToast} />}
      </ShellLayout>

      <ToastContainer
        toasts={toasts}
        onDismiss={(id) => setToasts((prev) => prev.filter((t) => t.id !== id))}
      />
    </>
  );
}
