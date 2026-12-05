import React, { useState } from 'react';
import {
  BellRing,
  Camera,
  Car,
  DollarSign,
  Download,
  KeyRound,
  Layers,
  LayoutDashboard,
  LogOut,
  Menu,
  ScrollText,
  Settings,
  Shield,
  Smartphone,
  History,
  X,
} from 'lucide-react';
import { NavSection, ROLE_LABELS, canAccessSection } from '../../shared/rodapro';
import { AuthUser } from '../pages/LoginPage';
import { apkDownloadHref, formatAppVersion, useLatestRelease } from '../lib/useLatestRelease';

interface NavItem {
  id: NavSection;
  label: string;
  icon: React.ComponentType<{ className?: string }>;
}

const NAV_ITEMS: NavItem[] = [
  { id: 'dashboard', label: 'Visão Geral', icon: LayoutDashboard },
  { id: 'drivers', label: 'Motoristas', icon: Car },
  { id: 'licenses', label: 'Licenças', icon: KeyRound },
  { id: 'platforms', label: 'Plataformas', icon: Layers },
  { id: 'offers', label: 'Ofertas', icon: Camera },
  { id: 'rides-data', label: 'Dados de Corridas', icon: ScrollText },
  { id: 'shift-history', label: 'Histórico de Turnos', icon: History },
  { id: 'devices', label: 'Dispositivos', icon: Smartphone },
  { id: 'captures', label: 'Prints', icon: Camera },
  { id: 'app-config', label: 'Config do App & OTA', icon: Settings },
  { id: 'mural', label: 'Mural e Avisos', icon: BellRing },
  { id: 'financeiro', label: 'Financeiro', icon: DollarSign },
  { id: 'admins', label: 'Equipe ADM', icon: Shield },
  { id: 'logs', label: 'Auditoria', icon: ScrollText },
];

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
  const latestRelease = useLatestRelease();

  const visibleItems = NAV_ITEMS.filter((item) => canAccessSection(user.role, item.id));
  const currentItem = NAV_ITEMS.find((i) => i.id === activeSection);

  const sidebarContent = (
    <div className="flex flex-col h-full bg-[#0f1422] border-r border-[#232b42]">
      <div className="px-5 py-5 border-b border-[#232b42] flex items-center justify-between">
        <div className="flex items-center gap-3">
          <div className="w-8 h-8 rounded-lg bg-[#ffd23f] text-[#0a0d14] flex items-center justify-center font-display font-extrabold text-sm shrink-0">
            RN
          </div>
          <div className="min-w-0">
            <p className="text-sm font-bold text-[#e6ebff] font-display truncate">
              RodaPro 2.0
            </p>
            <p className="text-[11px] text-[#8b93b0] truncate">RodaNorte · Ji-Paraná</p>
          </div>
        </div>
        <button
          type="button"
          onClick={() => setMobileOpen(false)}
          className="lg:hidden text-[#8b93b0] hover:text-[#e6ebff] p-1"
          aria-label="Fechar menu"
        >
          <X className="w-5 h-5" />
        </button>
      </div>

      <nav className="flex-1 overflow-y-auto px-3 py-4 space-y-1">
        {visibleItems.map((item) => {
          const Icon = item.icon;
          const active = item.id === activeSection;
          return (
            <button
              key={item.id}
              type="button"
              onClick={() => {
                onNavigate(item.id);
                setMobileOpen(false);
              }}
              className={`w-full flex items-center gap-3 px-3 py-2.5 rounded-lg text-sm font-medium transition-colors whitespace-nowrap cursor-pointer ${
                active
                  ? 'bg-[#ffd23f]/12 text-[#ffd23f]'
                  : 'text-[#8b93b0] hover:text-[#e6ebff] hover:bg-[#141a2a]'
              }`}
            >
              <Icon className="w-4 h-4 shrink-0" />
              <span className="truncate">{item.label}</span>
            </button>
          );
        })}
      </nav>

      <div className="p-4 border-t border-[#232b42] text-xs text-[#8b93b0]">
        <p className="font-medium text-[#e6ebff] truncate">{user.username}</p>
        <p className="mt-0.5 text-[11px] text-[#8b93b0]">{ROLE_LABELS[user.role]}</p>
      </div>
    </div>
  );

  return (
    <div className="min-h-screen bg-[#0a0d14] text-[#e6ebff] flex">
      {/* Desktop Sidebar */}
      <aside className="hidden lg:block w-64 shrink-0 sticky top-0 h-screen">
        {sidebarContent}
      </aside>

      {/* Mobile Drawer */}
      {mobileOpen && (
        <div className="fixed inset-0 z-50 lg:hidden flex">
          <div
            className="fixed inset-0 bg-black/70"
            onClick={() => setMobileOpen(false)}
          />
          <aside className="relative w-64 max-w-[80vw] h-full z-10">{sidebarContent}</aside>
        </div>
      )}

      {/* Main Content */}
      <div className="flex-1 flex flex-col min-w-0">
        <header className="sticky top-0 z-30 h-14 bg-[#0f1422]/95 backdrop-blur border-b border-[#232b42] px-4 lg:px-6 flex items-center justify-between gap-4">
          <div className="flex items-center gap-3 min-w-0">
            <button
              type="button"
              onClick={() => setMobileOpen(true)}
              className="lg:hidden text-[#8b93b0] hover:text-[#e6ebff] p-1.5 rounded-md hover:bg-[#141a2a]"
              aria-label="Abrir menu"
            >
              <Menu className="w-5 h-5" />
            </button>
            <div className="flex items-center gap-2 text-sm min-w-0">
              <span className="text-[#8b93b0] hidden sm:inline">RodaPro</span>
              <span className="text-[#8b93b0] hidden sm:inline">/</span>
              <h1 className="font-semibold text-[#e6ebff] font-display truncate">
                {currentItem?.label || 'Painel'}
              </h1>
            </div>
          </div>

          <div className="flex items-center gap-4 shrink-0">
            <div className="hidden sm:flex items-center gap-2 text-xs text-[#8b93b0]">
              <span className="text-[#e6ebff] font-medium">{user.username}</span>
              <span aria-hidden="true">·</span>
              <span>{ROLE_LABELS[user.role]}</span>
            </div>
            <a
              href={apkDownloadHref(latestRelease)}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-[#232b42] hover:border-[#ffd23f]/50 text-xs font-medium text-[#e6ebff] hover:text-[#ffd23f] transition-colors whitespace-nowrap shrink-0"
              title={
                latestRelease
                  ? `Baixar o app Android ${formatAppVersion(latestRelease.version)} (${latestRelease.fileName})`
                  : 'Baixar o app Android (APK)'
              }
            >
              <Download className="w-3.5 h-3.5" />
              <span className="hidden sm:inline">
                Baixar app
                {latestRelease ? ` ${formatAppVersion(latestRelease.version)}` : ''}
              </span>
            </a>
            <button
              type="button"
              onClick={onLogout}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-[#232b42] hover:border-[#ff4757]/50 text-xs font-medium text-[#e6ebff] hover:text-[#ff4757] transition-colors whitespace-nowrap shrink-0 cursor-pointer"
            >
              <LogOut className="w-3.5 h-3.5" />
              <span>Sair</span>
            </button>
          </div>
        </header>

        <main className="flex-1 p-4 lg:p-6 max-w-[1440px] w-full mx-auto">{children}</main>
      </div>
    </div>
  );
}
