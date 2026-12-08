import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  BellRing,
  Briefcase,
  Camera,
  Car,
  ChevronDown,
  Clock,
  DollarSign,
  Download,
  Image,
  KeyRound,
  Layers,
  LayoutDashboard,
  ListTree,
  LogOut,
  Megaphone,
  Menu,
  MoreHorizontal,
  Route,
  Search,
  Settings,
  Shield,
  ShieldCheck,
  SlidersHorizontal,
  Smartphone,
  X,
} from 'lucide-react';
import { NavSection, ROLE_LABELS, canAccessSection } from '../../shared/rodapro';
import { AuthUser } from '../pages/LoginPage';
import { apkDownloadHref, formatAppVersion, useLatestRelease } from '../lib/useLatestRelease';
import {
  NavGroup,
  NavIcon,
  NavLeaf,
  findNavLocation,
  mobilePrimarySections,
  searchNav,
  visibleNavGroups,
} from '../lib/nav';

const ICONS: Record<NavIcon, React.ComponentType<{ className?: string }>> = {
  dashboard: LayoutDashboard,
  drivers: Car,
  devices: Smartphone,
  offers: Camera,
  rides: Route,
  captures: Image,
  finance: DollarSign,
  licenses: KeyRound,
  shifts: Clock,
  mural: BellRing,
  platforms: Layers,
  settings: Settings,
  admins: Shield,
  logs: ListTree,
  operation: Briefcase,
  content: Megaphone,
  config: SlidersHorizontal,
  governance: ShieldCheck,
};

const EXPANDED_STORAGE_KEY = 'rodanorte.nav.expanded';

function readExpandedGroups(): Set<string> {
  try {
    const raw = window.localStorage.getItem(EXPANDED_STORAGE_KEY);
    if (raw) return new Set(JSON.parse(raw) as string[]);
  } catch {
    // Preferência inválida não pode impedir a navegação.
  }
  return new Set(['overview', 'operation']);
}

function persistExpandedGroups(groups: Set<string>) {
  try {
    window.localStorage.setItem(EXPANDED_STORAGE_KEY, JSON.stringify([...groups]));
  } catch {
    // Modo privado/armazenamento cheio: apenas ignora a persistência.
  }
}

export function ShellLayout({
  user,
  activeSection,
  onNavigate,
  onLogout,
  children,
}: {
  user: AuthUser;
  activeSection: NavSection;
  onNavigate: (section: NavSection) => void;
  onLogout: () => void;
  children: React.ReactNode;
}) {
  const [mobileOpen, setMobileOpen] = useState(false);
  const [searchOpen, setSearchOpen] = useState(false);
  const [query, setQuery] = useState('');
  const [expanded, setExpanded] = useState<Set<string>>(() => readExpandedGroups());
  const searchInputRef = useRef<HTMLInputElement>(null);
  const latestRelease = useLatestRelease();

  const groups = useMemo(() => visibleNavGroups(user.role), [user.role]);
  const location = findNavLocation(activeSection);
  const mobilePrimary = useMemo(() => mobilePrimarySections(user.role, 4), [user.role]);
  const searchResults = useMemo(() => searchNav(user.role, query, 8), [user.role, query]);

  // O grupo da tela atual fica sempre aberto, mesmo que o usuário o tenha
  // recolhido antes: evita "sumir" a página em uso.
  useEffect(() => {
    if (!location) return;
    setExpanded((prev) => {
      if (prev.has(location.group.id)) return prev;
      const next = new Set(prev).add(location.group.id);
      persistExpandedGroups(next);
      return next;
    });
  }, [location?.group.id]);

  useEffect(() => {
    function onKeyDown(event: KeyboardEvent) {
      const isShortcut = (event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'k';
      if (isShortcut) {
        event.preventDefault();
        setSearchOpen((open) => !open);
      }
      if (event.key === 'Escape') {
        setSearchOpen(false);
        setMobileOpen(false);
      }
    }
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, []);

  useEffect(() => {
    if (searchOpen) {
      const timer = window.setTimeout(() => searchInputRef.current?.focus(), 30);
      return () => window.clearTimeout(timer);
    }
    setQuery('');
    return undefined;
  }, [searchOpen]);

  function toggleGroup(groupId: string) {
    setExpanded((prev) => {
      const next = new Set(prev);
      if (next.has(groupId)) next.delete(groupId);
      else next.add(groupId);
      persistExpandedGroups(next);
      return next;
    });
  }

  function goTo(section: NavSection) {
    onNavigate(section);
    setMobileOpen(false);
    setSearchOpen(false);
  }

  function renderLeaf(item: NavLeaf, options: { compact?: boolean } = {}) {
    const Icon = ICONS[item.icon];
    const active = item.id === activeSection;
    return (
      <button
        key={item.id}
        type="button"
        onClick={() => goTo(item.id)}
        aria-current={active ? 'page' : undefined}
        className={`w-full flex items-center gap-3 rounded-lg text-sm transition-colors cursor-pointer ${
          options.compact ? 'px-3 py-2' : 'px-3 py-2.5'
        } ${
          active
            ? 'bg-[#ffd23f]/12 text-[#ffd23f] font-semibold'
            : 'text-[#8b93b0] hover:text-[#e6ebff] hover:bg-[#141a2a] font-medium'
        }`}
      >
        <Icon className="w-4 h-4 shrink-0" />
        <span className="truncate flex-1 text-left">{item.label}</span>
        {active ? <span className="w-1.5 h-1.5 rounded-full bg-[#ffd23f]" /> : null}
      </button>
    );
  }

  const sidebarContent = (
    <div className="flex flex-col h-full bg-[#131A2E]/95 border-r border-[#1E293B] backdrop-blur">
      <div className="px-5 py-4 border-b border-[#1E293B] flex items-center justify-between">
        <div className="flex items-center gap-3 min-w-0">
          <img
            src="/brand/logo.jpg"
            alt="Logo Roda Norte"
            className="w-10 h-10 rounded-xl object-cover ring-1 ring-[#ffd23f]/60 shadow-[0_0_18px_rgba(255,210,63,0.18)]"
          />
          <div className="min-w-0">
            <p className="text-sm font-bold text-[#e6ebff] font-display truncate">Roda Norte</p>
            <p className="text-[11px] text-[#8b93b0] truncate">Ji-Paraná · RO</p>
          </div>
        </div>
        <button
          type="button"
          onClick={() => setMobileOpen(false)}
          className="lg:hidden text-[#8b93b0] hover:text-[#e6ebff] p-1 cursor-pointer"
          aria-label="Fechar menu"
        >
          <X className="w-5 h-5" />
        </button>
      </div>

      <nav className="flex-1 overflow-y-auto px-2.5 py-3 space-y-1" aria-label="Menu principal">
        {groups.map((group: NavGroup) => {
          const GroupIcon = ICONS[group.icon];
          const isExpanded = expanded.has(group.id);
          const hasActive = group.items.some((item) => item.id === activeSection);
          // Grupo de um único módulo (Visão geral) não precisa de submenu.
          if (group.items.length === 1) {
            return renderLeaf(group.items[0]);
          }
          return (
            <div key={group.id}>
              <button
                type="button"
                onClick={() => toggleGroup(group.id)}
                aria-expanded={isExpanded}
                className={`w-full flex items-center gap-2.5 px-3 py-2 rounded-lg text-[11px] uppercase tracking-wider font-semibold transition-colors cursor-pointer ${
                  hasActive ? 'text-[#ffd23f]' : 'text-[#7c86a6] hover:text-[#c7cee6]'
                }`}
              >
                <GroupIcon className="w-3.5 h-3.5 shrink-0" />
                <span className="truncate flex-1 text-left">{group.label}</span>
                <ChevronDown
                  className={`w-3.5 h-3.5 transition-transform ${isExpanded ? '' : '-rotate-90'}`}
                />
              </button>
              {isExpanded ? (
                <div className="mt-0.5 mb-1.5 space-y-0.5 border-l border-[#232b42] ml-4 pl-2">
                  {group.items.map((item) => renderLeaf(item))}
                </div>
              ) : null}
            </div>
          );
        })}
      </nav>

      <div className="p-3 border-t border-[#232b42]">
        <button
          type="button"
          onClick={() => setSearchOpen(true)}
          className="hidden lg:flex w-full items-center gap-2 px-3 py-2 mb-2 rounded-lg border border-[#232b42] text-xs text-[#8b93b0] hover:text-[#e6ebff] hover:border-[#ffd23f]/40 transition-colors cursor-pointer"
        >
          <Search className="w-3.5 h-3.5" />
          <span className="flex-1 text-left">Buscar módulo</span>
          <kbd className="font-mono text-[10px] px-1.5 py-0.5 rounded bg-[#0f1422] border border-[#232b42]">
            Ctrl K
          </kbd>
        </button>
        <p className="font-medium text-[#e6ebff] truncate text-xs">{user.username}</p>
        <p className="mt-0.5 text-[11px] text-[#8b93b0]">{ROLE_LABELS[user.role]}</p>
      </div>
    </div>
  );

  return (
    <div className="min-h-screen bg-[#0B1021] text-[#e6ebff] flex">
      <div
        className="pointer-events-none fixed inset-0 z-0 bg-[url('/brand/towers.jpg')] bg-cover bg-center opacity-[0.18]"
        aria-hidden="true"
      />
      <div
        className="pointer-events-none fixed inset-0 z-0 bg-gradient-to-r from-[#0B1021]/95 via-[#0B1021]/88 to-[#0B1021]/60"
        aria-hidden="true"
      />

      {/* Desktop Sidebar */}
      <aside className="hidden lg:block w-64 shrink-0 sticky top-0 h-screen relative z-10">
        {sidebarContent}
      </aside>

      {/* Mobile Drawer */}
      {mobileOpen && (
        <div className="fixed inset-0 z-50 lg:hidden flex">
          <div
            className="fixed inset-0 bg-black/70"
            onClick={() => setMobileOpen(false)}
            aria-hidden="true"
          />
          <aside className="relative w-72 max-w-[85vw] h-full z-10">{sidebarContent}</aside>
        </div>
      )}

      {/* Main Content */}
      <div className="relative z-10 flex-1 flex flex-col min-w-0">
        <header className="sticky top-0 z-30 h-14 bg-[#131A2E]/92 backdrop-blur border-b border-[#1E293B] px-3 lg:px-6 flex items-center justify-between gap-3">
          <div className="flex items-center gap-2 min-w-0">
            <button
              type="button"
              onClick={() => setMobileOpen(true)}
              className="lg:hidden text-[#8b93b0] hover:text-[#e6ebff] p-1.5 rounded-md hover:bg-[#141a2a] cursor-pointer"
              aria-label="Abrir menu"
            >
              <Menu className="w-5 h-5" />
            </button>
            <div className="flex items-center gap-2 text-sm min-w-0">
              {location && location.group.items.length > 1 ? (
                <>
                  <span className="text-[#8b93b0] hidden md:inline">{location.group.label}</span>
                  <span className="text-[#8b93b0] hidden md:inline">/</span>
                </>
              ) : null}
              <h1 className="font-semibold text-[#e6ebff] font-display truncate">
                {location?.item.label || 'Painel'}
              </h1>
            </div>
          </div>

          <div className="flex items-center gap-2 sm:gap-3 shrink-0">
            <button
              type="button"
              onClick={() => setSearchOpen(true)}
              className="lg:hidden p-1.5 rounded-md text-[#8b93b0] hover:text-[#e6ebff] hover:bg-[#141a2a] cursor-pointer"
              aria-label="Buscar módulo"
            >
              <Search className="w-5 h-5" />
            </button>
            <div className="hidden xl:flex items-center gap-2 text-xs text-[#8b93b0]">
              <span className="text-[#e6ebff] font-medium">{user.username}</span>
              <span aria-hidden="true">·</span>
              <span>{ROLE_LABELS[user.role]}</span>
            </div>
            <a
              href={apkDownloadHref(latestRelease)}
              aria-label={
                latestRelease
                  ? `Baixar a atualização v${formatAppVersion(latestRelease.version, latestRelease.versionName)} (APK)`
                  : 'Baixar o app Android (APK)'
              }
              className="inline-flex items-center gap-1.5 px-2.5 sm:px-3 py-1.5 rounded-lg border border-[#232b42] hover:border-[#ffd23f]/50 text-xs font-medium text-[#e6ebff] hover:text-[#ffd23f] transition-colors whitespace-nowrap shrink-0"
              title={
                latestRelease
                  ? `Atualização do app: v${formatAppVersion(latestRelease.version, latestRelease.versionName)} (${latestRelease.fileName}, ${(
                      latestRelease.sizeBytes / 1024 / 1024
                    ).toFixed(1).replace('.', ',')} MB). ${latestRelease.changelog}`
                  : 'Baixar o app Android (APK)'
              }
            >
              <Download className="w-3.5 h-3.5" />
              <span className="hidden md:inline">
                {latestRelease
                  ? `Atualização v${formatAppVersion(latestRelease.version, latestRelease.versionName)}`
                  : 'Baixar app'}
              </span>
            </a>
            <button
              type="button"
              onClick={onLogout}
              aria-label="Sair"
              title="Sair"
              className="inline-flex items-center gap-1.5 px-2.5 sm:px-3 py-1.5 rounded-lg border border-[#232b42] hover:border-[#ff4757]/50 text-xs font-medium text-[#e6ebff] hover:text-[#ff4757] transition-colors whitespace-nowrap shrink-0 cursor-pointer"
            >
              <LogOut className="w-3.5 h-3.5" />
              <span className="hidden sm:inline">Sair</span>
            </button>
          </div>
        </header>

        <main className="flex-1 p-3 sm:p-4 lg:p-6 pb-24 lg:pb-6 max-w-[1440px] w-full mx-auto">
          {children}
        </main>

        {/* Mobile bottom bar: 4 atalhos + "Mais" (abre o menu completo). */}
        <nav
          className="lg:hidden fixed bottom-0 inset-x-0 z-40 bg-[#131A2E]/97 backdrop-blur border-t border-[#1E293B] pb-[env(safe-area-inset-bottom)]"
          aria-label="Atalhos"
        >
          <div className="grid grid-cols-5">
            {mobilePrimary.map((item) => {
              const Icon = ICONS[item.icon];
              const active = item.id === activeSection;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => goTo(item.id)}
                  aria-current={active ? 'page' : undefined}
                  className={`flex flex-col items-center justify-center gap-1 py-2 text-[10px] font-medium cursor-pointer ${
                    active ? 'text-[#ffd23f]' : 'text-[#8b93b0]'
                  }`}
                >
                  <Icon className="w-5 h-5" />
                  <span className="truncate max-w-full px-1">{item.shortLabel}</span>
                </button>
              );
            })}
            <button
              type="button"
              onClick={() => setMobileOpen(true)}
              className={`flex flex-col items-center justify-center gap-1 py-2 text-[10px] font-medium cursor-pointer ${
                mobilePrimary.some((item) => item.id === activeSection)
                  ? 'text-[#8b93b0]'
                  : 'text-[#ffd23f]'
              }`}
            >
              <MoreHorizontal className="w-5 h-5" />
              <span>Mais</span>
            </button>
          </div>
        </nav>
      </div>

      {/* Busca de módulos (Ctrl+K). */}
      {searchOpen && (
        <div className="fixed inset-0 z-[60] flex items-start justify-center pt-[12vh] px-4">
          <div
            className="fixed inset-0 bg-black/70"
            onClick={() => setSearchOpen(false)}
            aria-hidden="true"
          />
          <div
            role="dialog"
            aria-modal="true"
            aria-label="Buscar módulo"
            className="relative w-full max-w-lg rounded-2xl border border-[#232b42] bg-[#131A2E] shadow-2xl overflow-hidden"
          >
            <div className="flex items-center gap-2 px-4 py-3 border-b border-[#232b42]">
              <Search className="w-4 h-4 text-[#8b93b0]" />
              <input
                ref={searchInputRef}
                value={query}
                onChange={(event) => setQuery(event.target.value)}
                placeholder="Ir para... (ex.: motoristas, licenças, logs)"
                className="flex-1 bg-transparent text-sm text-[#e6ebff] outline-none placeholder:text-[#6b7592]"
              />
              <button
                type="button"
                onClick={() => setSearchOpen(false)}
                className="text-[#8b93b0] hover:text-[#e6ebff] cursor-pointer"
                aria-label="Fechar busca"
              >
                <X className="w-4 h-4" />
              </button>
            </div>
            <div className="max-h-[55vh] overflow-y-auto p-2">
              {query.trim() === '' ? (
                <p className="px-3 py-4 text-xs text-[#8b93b0]">
                  Digite o nome de um módulo. Atalho: <kbd className="font-mono">Ctrl K</kbd>.
                </p>
              ) : searchResults.length === 0 ? (
                <p className="px-3 py-4 text-xs text-[#8b93b0]">
                  Nenhum módulo encontrado para “{query}”.
                </p>
              ) : (
                searchResults.map(({ group, item }) => {
                  const Icon = ICONS[item.icon];
                  return (
                    <button
                      key={item.id}
                      type="button"
                      onClick={() => goTo(item.id)}
                      className="w-full flex items-center gap-3 px-3 py-2.5 rounded-lg text-left hover:bg-[#1a2236] cursor-pointer"
                    >
                      <Icon className="w-4 h-4 text-[#ffd23f] shrink-0" />
                      <span className="min-w-0 flex-1">
                        <span className="block text-sm text-[#e6ebff] truncate">{item.label}</span>
                        <span className="block text-[11px] text-[#8b93b0] truncate">
                          {group.label} · {item.hint}
                        </span>
                      </span>
                    </button>
                  );
                })
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
