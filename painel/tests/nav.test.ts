import assert from 'node:assert/strict';
import { test } from 'node:test';
import { NAV_GROUPS, allNavLeaves, findNavLocation, mobilePrimarySections, searchNav, visibleNavGroups } from '../src/lib/nav.ts';
import { NavSection } from '../shared/rodapro.ts';

// Lista congelada de módulos existentes. Se uma tela nova entrar no
// `NavSection`, este teste obriga a incluí-la no menu (ou a atualizar a lista
// de forma consciente), evitando página órfã como a de Turnos ficou.
const ALL_SECTIONS: NavSection[] = [
  'dashboard',
  'drivers',
  'licenses',
  'platforms',
  'offers',
  'rides-data',
  'shift-history',
  'devices',
  'captures',
  'app-config',
  'mural',
  'financeiro',
  'admins',
  'logs',
];

test('menu cobre todos os módulos exatamente uma vez', () => {
  const leaves = allNavLeaves();
  const ids = leaves.map((leaf) => leaf.id).sort();
  assert.deepEqual(ids, [...ALL_SECTIONS].sort());
});

test('grupos têm ids únicos e não ficam vazios', () => {
  const groupIds = NAV_GROUPS.map((group) => group.id);
  assert.equal(new Set(groupIds).size, groupIds.length);
  for (const group of NAV_GROUPS) {
    assert.ok(group.items.length > 0, `grupo ${group.id} sem itens`);
    assert.ok(group.label.trim().length > 0);
  }
});

test('findNavLocation acha todo módulo e o grupo correto', () => {
  for (const section of ALL_SECTIONS) {
    const found = findNavLocation(section);
    assert.ok(found, `sem local para ${section}`);
    assert.equal(found.item.id, section);
    assert.ok(found.group.items.some((item) => item.id === section));
  }
});

test('RBAC esconde grupos vazios e respeita cada papel', () => {
  const whitelabel = visibleNavGroups('whitelabel');
  assert.deepEqual(
    whitelabel.flatMap((group) => group.items.map((item) => item.id)),
    ['licenses']
  );

  const support = visibleNavGroups('support').flatMap((group) => group.items.map((item) => item.id));
  assert.ok(!support.includes('financeiro'));
  assert.ok(!support.includes('licenses'));
  assert.ok(support.includes('devices'));

  for (const group of visibleNavGroups('operator')) {
    assert.ok(group.items.length > 0);
    assert.ok(!group.items.some((item) => item.id === 'admins'));
  }
});

test('atalhos do celular respeitam permissão e não repetem módulo', () => {
  const finance = mobilePrimarySections('finance', 4).map((item) => item.id);
  assert.deepEqual(finance, ['dashboard', 'financeiro']);
  assert.ok(mobilePrimarySections('super', 4).length === 4);
  const ids = mobilePrimarySections('admin', 4).map((item) => item.id);
  assert.equal(new Set(ids).size, ids.length);
});

test('busca ignora acento e caixa e filtra por papel', () => {
  assert.deepEqual(
    searchNav('super', 'licencas').map(({ item }) => item.id),
    ['licenses']
  );
  assert.deepEqual(
    searchNav('super', 'TURNOS').map(({ item }) => item.id),
    ['shift-history']
  );
  assert.deepEqual(searchNav('support', 'financeiro'), []);
  assert.deepEqual(searchNav('support', '   '), []);
});
