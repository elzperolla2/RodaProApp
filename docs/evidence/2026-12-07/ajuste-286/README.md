# Auditoria de interface e reorganização das Configurações — APK 286 / 2.9.0

## Inventário auditado

**13 áreas de tela** foram examinadas em código (Home, Métricas, Corridas,
Financeiro/Agenda, Radar, Manutenção, Mural, Perfil, Configurações home +
7 páginas, Login, Bloqueio, Painel Admin, Overlay runtime):

- `ui/home/*` (5 arquivos), `ui/sections/*` (19), `ui/components/*` (11),
  `ui/navigation/RodaNorteNavigation.kt`, `ui/theme/*`, `ui/login/*`,
  `ui/admin/*`, `ui/update/UpdateActivity.kt`.

## Problemas encontrados e gravidade

| # | Problema | Onde | Gravidade |
|---|---|---|---|
| 1 | Card gigante de "Atualizações do App" no fim de Licença & Conexão, misturando assinatura com instalador | SettingsScreen | alta (poluição) |
| 2 | Três estilos de aba segmented (Settings 34dp, Metrics 11.5sp, Finance) | várias | alta |
| 3 | Hex de cor duplicados em 4 arquivos (`0B1021`, `131A2E`, `1E293B`, `F5B800`) | Costs/Goals/Overlay/Finance | média |
| 4 | Quatro esquemas de `OutlinedTextField` diferentes | idem | média |
| 5 | Áreas de toque < 48dp (aba de plataforma 36dp, ícone Maps 18dp) | Semaforo/Rides | média (a11y) |
| 6 | Alturas de botão inconsistentes (48/50/52/heightIn-min) | Overlay/Costs/Goals | média |
| 7 | Divisor de grupo desalinhado com o texto (64dp vs 62dp reais) | SettingsHome | baixa |
| 8 | Fonte hardcoded 10sp na barra inferior e 11.5sp nas abas | Navigation/Metrics | baixa |
| 9 | Snapshot de tela/antes-depois sem infraestrutura (sem Roborazzi) | projeto | pendente |

## Correções aplicadas

1. **Configurações reorganizadas**: novo item de menu
   `Sistema > Atualizações do App` (`SettingsPage.UPDATES`) com página própria;
   Licença & Conexão volta a tratar só de assinatura/conexão (os atalhos
   Perfil e Mural continuam lá — nada foi removido).
2. **Design system centralizado** (`ui/theme/RodaDimens.kt`):
   `ButtonHeight 48`, `ButtonHeroHeight 52`, `TabHeight 40`,
   `TouchMinHeight 48`, `ScreenHPadding 16`, `ListBottomPadding 96` e
   `rodaFieldColors()` — um único esquema de campo para o app inteiro
   (`settingsFieldColors`, `goalFieldColors`, `semaforoFieldColors` e o
   inline da página de custos agora delegam para ele).
3. **Abas padronizadas**: `SettingsTabStrip` com 40dp de altura,
   seleção animada (150ms), tokens CardNavy/BorderNavy/RodaYellow;
   sub-abas de Métricas com o mesmo visual e `labelMedium` (antes 11.5sp);
   mesma linguagem nas abas de Financeiro (já usavam FinBg/FinCard, agora
   alias dos tokens).
4. **Cores duplicadas eliminadas**: `Eval*`, `Goals*`, `Overlay*` e `Fin*`
   agora apontam para `MidnightBg/CardNavy/BorderNavy/RodaYellow/…` do tema.
5. **Alvos de toque 48dp**: linha de plataforma do semáforo 36→44dp com
  ripple; ícone do Maps no card de corrida envolvido em caixa clicável de
   48dp (ícone visual continua 18dp).
6. **Botões padronizados**: Overlay Preview/Testar 50→52dp; Salvar custos
   `heightIn(min 52)`→52dp fixo; Metas já estava 52dp.
7. **Divisor do grupo** alinhado a 62dp (início real do texto).
8. **Tipografia**: barra inferior usa `labelSmall` (escala com fonte do
   sistema, antes fixa em 10sp).
9. **Previews multi-dimensão** (`RodaSettingsPreviews.kt`): aba, home de
   configurações e pílulas de status em 360dp, 412dp e 600dp com fonte a
   130% — usando `ui-tooling-preview` já existente, sem dependências novas.

## Motion Design

- Seleção de abas: `animateColorAsState` 150ms (novo).
- O que já existia e foi preservado: transições do NavHost (fade+slide
  220/160ms), `AnimatedContent` das sub-abas de Métricas (slide 260ms),
  `animateContentSize` dos cards de Home, indicador animado da barra
  inferior (spring), `Crossfade` da raiz (160ms), pulso do LED "em turno".
- Nada de animação pesada: nenhum `infiniteRepeatable` novo, nenhuma
  sombra/blur adicionada.

## Ferramentas avaliadas

| Usada | Motivo |
|---|---|
| Jetpack Compose + Material 3 (already in) | base |
| Window size classes (limiar 600dp p/ NavigationRail) | já existente, mantido |
| `ui-tooling-preview` (já no build) | previews multi-dimensão |
| Animações nativas do Compose | leves, sem biblioteca |

| Descartada | Motivo |
|---|---|
| Reanimate / Remotion / Lottie / MotionMaxxing / Cinetic / MG Styles / Huashu / AniDoodle | criação/análise de vídeo e web; nada aplicável a Compose nativo aqui |
| Blender / Three.Quarks / React Postprocessing / EffectCraft | 3D/web, fora do escopo de um app de motorista |
| FFmpeg / Manim / Librosa / WhisperX / Openverse / Tweakpane | vídeo/áudio/painéis de tuning de outras stacks |
| Roborazzi/Paparazzi (screenshot tests) | infra nova + captura em CI; registrado como pendência em vez de churn de dependência no meio do release |

## Desempenho

- Nenhuma lista não-lazy transformada em lazy (bairros/plataformas são
  dezenas de linhas dentro de um item — irrelevante).
- Nenhuma animação contínua nova; zero custo em bateria.
- Nenhum bitmap/`remember` pesado adicionado.

## Verificação

- **94 testes JVM, 0 falhas** (nenhuma regra de negócio tocada).
- `lint`, `assembleDebug` e `assembleRelease`: passaram.
- `versionCode` 286 / `versionName` 2.9.0.

## Release

- **286 / 2.9.0**
- `RodaNorte-286.apk` — 19.034.298 bytes
- SHA-256: `7cb6dd77701d80e4bd0b9cc73c6d4588e52be80752e65183c5f533c20d5c344e`
- Publicada no painel em 07/12/2026.

## Pendências declaradas

1. Roborazzi/Paparazzi para screenshot tests automatizados antes/depois
   (exige decisão de CI e dependências novas).
2. Validação visual no emulador/aparelho físico dos previews e da página
   nova de Atualizações.
3. Robô ainda é um card grande com 3 abas internas; divisão em cards
   separados fica para a próxima rodada (risco de regressão maior).
