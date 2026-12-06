# Organização da UI — APK 275 / 2.8.24

## Objetivo

Reorganizar o app para que cada configuração tenha um lugar claro, eliminar
formulários soltos no hub de Configurações, padronizar as cores e reduzir a
poluição visual da Home e das telas de ajustes.

## O que mudou

### Design System
- Fundo `#0B1021`, cards `#131A2E`, borda `#1E293B`, primária `#F5B800`,
  sucesso `#10B981`, alerta `#F59E0B` e perigo `#EF4444`.
- Switches, sliders, abas e botões principais em amarelo.
- O acento lilás foi remapeado para azul; controles não usam mais roxo.
- Textos secundários padronizados em cinza-azulado (`#CBD5E1` e `#94A3B8`).
- Botões com `maxLines = 1` e `softWrap = false` para não quebrar rótulos.
- Telas secundárias usam `Scaffold`/`WindowInsets.safeDrawing` sem duplicar a
  status bar; a barra inferior fica oculta em Configurações e sub-telas.

### Home
- Cabeçalho com apenas dois botões circulares: notificações e configurações.
- Removidos o botão de grade e o bottom sheet “Central do Motorista”.
- Cockpit, Turno & Odômetro e atalhos **+ Gasto**, **Corridas** e **Métricas**.
- Cidade + temperatura na linha do cabeçalho, sem card de clima separado.

### Configurações
- O hub agora é só navegação, em três seções:
  - Operação & Semáforo: Overlay, Robô & Filtros, Bairros & Zonas.
  - Veículo & Financeiro: Veículo/Consumo/Custos e Metas & Ritmo.
  - Sistema: Permissões e Licença & Conexão.
- Removidos os cards abertos “Pisos de Desempenho” e “Ritmo e Diluição”.
- “Pisos” foi para Robô & Filtros > Regras.
- “Metas & Ritmo” virou uma tela própria com meta diária, mensal, dias,
  diluição e resumo.
- A barra inferior fica oculta nas Configurações e sub-telas.

### Robô & Filtros
- Plataformas exibem logo, nome amigável e MANUAL/AUTO; package names removidos.
- Regras centralizam pisos do semáforo, critério de avaliação, referências
  curta/longa e bloqueio de bairros RUIM.
- Botão único “Salvar Configurações” (no fim da aba Regras).

### Veículo, Consumo & Custos
- Título e resumo “CUSTO OPERACIONAL POR KM”.
- Abas Combustível, Manutenção, Fixos e Veículo.
- Custos considerados e exibição de lucro.
- Critério e referência curta/longa removidos desta tela.
- Rodapé único “Salvar Alterações”.

### Overlay
- Botão esquerdo agora é **Preview** (sem truncamento), ao lado de
  **Testar Overlay**.
- Sliders e switches já usam o amarelo do Design System.

## Mapa de telas

- `docs/ORGANIZACAO-UI.md`

## Evidências

- `01-home.png` — Home com dois botões e atalhos.
- `02-configuracoes.png` — hub em três seções, sem formulários soltos.
- `03-metas.png` — tela Metas & Ritmo.
- `04-robo-plataformas.png` — plataformas com nomes amigáveis e modo.
- `05-robo-regras.png` — critério de avaliação e referências no Robô.
- `06-veiculo.png` — Veículo, Consumo & Custos com quatro abas e resumo.
- `07-overlay.png` — Overlay com “Preview” e “Testar Overlay”.

## Verificação

- `gradlew test`: 77 testes JVM, 0 falhas.
- `gradlew lint`: BUILD SUCCESSFUL.
- `gradlew :app:assembleDebug`: BUILD SUCCESSFUL.
- Teste manual no emulador Android 15: Home, hub, Metas, Robô/Plataformas,
  Robô/Regras, Veículo e Overlay abriram e navegaram sem crash.

## Pendências

- Botão “Salvar Configurações” do Robô ainda no fim da aba Regras; o rodapé
  fixo em todas as abas fica para a próxima rodada.
- Alguns gradientes decorativos antigos ainda podem ter tom azul-arroxeado.
- Para o card de veículo mostrar modelo/consumo/custo reais, o perfil do veículo
  precisa estar preenchido.

## Release

- **275 / 2.8.24**
- Arquivo: `RodaNorte-275.apk` (19.050.686 bytes)
- SHA-256: `dbb085fab7be35c3e65b1f9bd6fd0624cfbb6732e2961f62da9730384f9e07f7`
- Publicada no painel em 06/12/2026.
- Download: `http://127.0.0.1:3100/api/v1/app/latest.apk`
