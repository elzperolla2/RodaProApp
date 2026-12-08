import { AdminRole, NavSection, canAccessSection } from '../../shared/rodapro';

/**
 * Árvore de navegação do painel: grupos → módulos.
 *
 * A ordem aqui é a ordem exibida. O RBAC continua sendo a fonte de verdade:
 * um módulo só aparece se `canAccessSection(role, id)` permitir. Grupos vazios
 * somem sozinhos. Este arquivo é puro (sem React) para poder ser testado.
 */

export type NavIcon =
  | 'dashboard'
  | 'drivers'
  | 'devices'
  | 'offers'
  | 'rides'
  | 'captures'
  | 'finance'
  | 'licenses'
  | 'shifts'
  | 'mural'
  | 'platforms'
  | 'settings'
  | 'admins'
  | 'logs'
  | 'operation'
  | 'content'
  | 'config'
  | 'governance';

export interface NavLeaf {
  id: NavSection;
  label: string;
  shortLabel: string;
  icon: NavIcon;
  /** Texto de apoio para a busca do cabeçalho. */
  hint: string;
}

export interface NavGroup {
  id: string;
  label: string;
  shortLabel: string;
  icon: NavIcon;
  items: NavLeaf[];
}

export const NAV_GROUPS: NavGroup[] = [
  {
    id: 'overview',
    label: 'Visão geral',
    shortLabel: 'Início',
    icon: 'dashboard',
    items: [
      {
        id: 'dashboard',
        label: 'Visão Geral',
        shortLabel: 'Início',
        icon: 'dashboard',
        hint: 'indicadores, saúde do sistema, resumo do dia',
      },
    ],
  },
  {
    id: 'operation',
    label: 'Operação',
    shortLabel: 'Operação',
    icon: 'operation',
    items: [
      { id: 'drivers', label: 'Motoristas', shortLabel: 'Motoristas', icon: 'drivers', hint: 'contas, senhas, plataformas do motorista' },
      { id: 'devices', label: 'Dispositivos', shortLabel: 'Aparelhos', icon: 'devices', hint: 'aparelhos, hwid, bloqueio, telemetria' },
      { id: 'offers', label: 'Ofertas', shortLabel: 'Ofertas', icon: 'offers', hint: 'prints, ofertas capturadas, avaliação' },
      { id: 'rides-data', label: 'Corridas & Base IA', shortLabel: 'Corridas', icon: 'rides', hint: 'corridas registradas, base de conhecimento da IA' },
      { id: 'captures', label: 'Prints', shortLabel: 'Prints', icon: 'captures', hint: 'capturas de tela enviadas pelo app' },
    ],
  },
  {
    id: 'finance',
    label: 'Financeiro',
    shortLabel: 'Financeiro',
    icon: 'finance',
    items: [
      { id: 'financeiro', label: 'Receita & Vendas', shortLabel: 'Receita', icon: 'finance', hint: 'receita, vendas, comissões, afiliados' },
      { id: 'licenses', label: 'Licenças', shortLabel: 'Licenças', icon: 'licenses', hint: 'chaves, planos, revogação, teste, rebind' },
      { id: 'shift-history', label: 'Turnos', shortLabel: 'Turnos', icon: 'shifts', hint: 'fechamento de turno, quilometragem, corridas por dia' },
    ],
  },
  {
    id: 'content',
    label: 'Conteúdo',
    shortLabel: 'Conteúdo',
    icon: 'content',
    items: [
      { id: 'mural', label: 'Mural e Avisos', shortLabel: 'Mural', icon: 'mural', hint: 'avisos para os motoristas, notificações' },
    ],
  },
  {
    id: 'config',
    label: 'Configuração',
    shortLabel: 'Ajustes',
    icon: 'config',
    items: [
      { id: 'platforms', label: 'Plataformas', shortLabel: 'Plataformas', icon: 'platforms', hint: 'uber, 99, indrive, catálogo do semáforo' },
      { id: 'app-config', label: 'Config do App & OTA', shortLabel: 'App & OTA', icon: 'settings', hint: 'políticas do app, releases, apk, atualização' },
    ],
  },
  {
    id: 'governance',
    label: 'Governança',
    shortLabel: 'Gestão',
    icon: 'governance',
    items: [
      { id: 'admins', label: 'Equipe ADM', shortLabel: 'Equipe', icon: 'admins', hint: 'usuários do painel, papéis, permissões' },
      { id: 'logs', label: 'Auditoria', shortLabel: 'Auditoria', icon: 'logs', hint: 'logs do painel, erros do servidor, auditoria' },
    ],
  },
];

export function allNavLeaves(groups: NavGroup[] = NAV_GROUPS): NavLeaf[] {
  return groups.flatMap((group) => group.items);
}

export function visibleNavGroups(role: AdminRole): NavGroup[] {
  return NAV_GROUPS.map((group) => ({
    ...group,
    items: group.items.filter((item) => canAccessSection(role, item.id)),
  })).filter((group) => group.items.length > 0);
}

export function findNavLocation(section: NavSection): { group: NavGroup; item: NavLeaf } | null {
  for (const group of NAV_GROUPS) {
    const item = group.items.find((leaf) => leaf.id === section);
    if (item) return { group, item };
  }
  return null;
}

/** Itens fixos da barra inferior do celular, na ordem de preferência. */
export const MOBILE_PRIMARY_ORDER: NavSection[] = [
  'dashboard',
  'offers',
  'devices',
  'financeiro',
  'drivers',
  'rides-data',
];

export function mobilePrimarySections(role: AdminRole, max = 4): NavLeaf[] {
  const allowed = new Map(
    allNavLeaves()
      .filter((leaf) => canAccessSection(role, leaf.id))
      .map((leaf) => [leaf.id, leaf] as const)
  );
  return MOBILE_PRIMARY_ORDER.map((id) => allowed.get(id))
    .filter((leaf): leaf is NavLeaf => Boolean(leaf))
    .slice(0, max);
}

/** Busca simples usada no cabeçalho (sem acento, sem caixa). */
export function searchNav(
  role: AdminRole,
  term: string,
  limit = 8
): Array<{ group: NavGroup; item: NavLeaf }> {
  const normalized = term
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .trim();
  if (!normalized) return [];
  const results: Array<{ group: NavGroup; item: NavLeaf }> = [];
  for (const group of visibleNavGroups(role)) {
    for (const item of group.items) {
      const haystack = `${item.label} ${item.shortLabel} ${group.label} ${item.hint}`
        .normalize('NFD')
        .replace(/[\u0300-\u036f]/g, '')
        .toLowerCase();
      if (haystack.includes(normalized)) results.push({ group, item });
      if (results.length >= limit) return results;
    }
  }
  return results;
}
