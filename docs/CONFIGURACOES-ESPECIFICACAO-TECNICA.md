# Especificação técnica completa — aba de Configurações (estado atual medido + nova tela)

> Pedido do Eliezer em 27/12/2026: o estudo anterior
> (`docs/CONFIGURACOES-ESTUDO.md`, PR #4) ficou resumido demais para um
> programador reprogramar/planejar a tela sem adivinhar. Este documento é a
> **especificação de implementação**: estado atual medido no código
> (componente a componente, com dp/sp/hex e `arquivo:linha`), dados/rede/
> permissões/bugs com causa e correção, e a nova tela dos 7 grupos detalhada
> para programar (wireframes, tokens, tabelas de campos, comportamentos,
> migração, critérios de aceite e plano de PRs).
>
> **Nada foi implementado.** Só documentação. A implementação segue o fluxo
> combinado: implementar → testar → commit/PR/merge → deploy com backup →
> publicar DEV → Eliezer testa → só com autorização publicar a final.
>
> Base: código da `main` na versão 455 (3.7.31). Caminhos Kotlin relativos a
> `app/app/src/main/java/com/example/`, salvo indicação contrária.
>
> **Correção de identidade visual:** o tema atual do app **não é preto/roxo**.
> `ui/theme/Color.kt` é azul-noturno (`#0B1021`/`#131A2E`) + amarelo
> (`#F5B800`); o token `RodaPurple` vale `#3B82F6` (azul). Esta especificação
> usa os tokens reais do código. Trocar a identidade visual é outra tarefa,
> que precisa de decisão do Eliezer.
>
> Como ler: **Parte I** = como a tela é hoje, medida. **Parte II** = onde cada
> configuração mora, quem lê/escreve, rede, permissões e bugs. **Parte III** =
> como a nova tela deve ser programada. Itens marcados **[DECISÃO]** esperam
> escolha do Eliezer; a recomendação técnica já está assumida como padrão
> especificado, para não travar as fases iniciais.

---

# PARTE I — ESTADO ATUAL MEDIDO NO CÓDIGO (UI)

## Estado atual medido da UI de Configurações (versão 455 / 3.7.31)

> Levantamento somente-leitura do código em `app/app/src/main/java/com/example/`
> (caminhos abaixo relativos a essa pasta, salvo indicação contrária).
> `versionCode = 455`, `versionName = "3.7.31"` em `app/app/build.gradle.kts`
> (flavor `dev` acrescenta sufixo `-dev` ao nome). Nenhum valor foi inferido de
> captura de tela: tudo vem do código citado como `arquivo:linha`.
> Onde o código não define a medida, está escrito literalmente
> **"não definido no código (padrão Material3)"** — vale para, entre outros:
> tamanho padrão de `Icon` sem `Modifier.size`, altura/largura de `Switch`,
> altura de `FilterChip`, `contentPadding` padrão de `Button`/`TextButton`/
> `OutlinedButton` sem parâmetro, altura de `TopAppBar`, altura mínima de
> `OutlinedTextField`, ripple/indication padrão e o estilo tipográfico
> `headlineSmall` (usado nos títulos, mas **não** definido em `ui/theme/Type.kt`,
> que só define de `displayLarge` a `labelSmall` — `ui/theme/Type.kt:32-117`).
> Nenhum campo de Configurações usa `isError` nem `supportingText`
> (busca nos 7 arquivos de tela: zero ocorrências); portanto **não existe
> estado visual de erro de campo** em nenhuma tela abaixo — validação é
> silenciosa (clamp/fallback) ou texto de aviso âmbar, conforme a tabela.

### 0. Tema, tokens e componentes compartilhados (valores resolvidos)

#### 0.1 Cores (`ui/theme/Color.kt:5-37`)

| Token | Hex | Token | Hex |
|---|---|---|---|
| `MidnightBg` (fundo) | `#0B1021` (`Color.kt:6`) | `RodaYellow` (ação) | `#F5B800` (`Color.kt:14`) |
| `NightNavy` (surface) | `#0F172A` (`Color.kt:7`) | `RodaYellowPressed` | `#D9A300` (`Color.kt:15`) |
| `CardNavy` (card) | `#131A2E` (`Color.kt:8`) | `RodaYellowSubtle` | `#26F5B800` = amarelo 15% (`Color.kt:16`) |
| `CardNavyElevated` | `#1A2338` (`Color.kt:9`) | `RodaPurple` (**é azul**, não roxo) | `#3B82F6` (`Color.kt:19`) |
| `InputSurfaceNavy` | `#0B1021` (`Color.kt:10`) | `RodaPurpleBorder` | `#1E40AF` (`Color.kt:20`) |
| `BorderNavy` (borda) | `#1E293B` (`Color.kt:11`) | `RodaPurpleMuted` | `#1D4ED8` (`Color.kt:21`) |
| `ProfitGreen` | `#10B981` (`Color.kt:25`) | `RodaPurpleSubtle` | `#243B82F6` = azul 14% (`Color.kt:22`) |
| `ProfitGreenContainer` | `#0B2E24` (`Color.kt:26`) | `AlertAmber` / container | `#F59E0B` / `#33260B` (`Color.kt:28-29`) |
| `AlertRed` / container | `#EF4444` / `#3B1520` (`Color.kt:31-32`) | `TextPrimary/Secondary/Muted` | `#FFFFFF` / `#CBD5E1` / `#94A3B8` (`Color.kt:35-37`) |

Hex soltos fora do tema, usados nestas telas: `#38BDF8` (acento Bairros e
Atualizações, `ui/sections/SettingsHomeComponents.kt:86,116`), `#22D3EE`
(acento Licença `SettingsHomeComponents.kt:110`; nota Extraordinária na prévia
`ui/sections/SettingsCostsAndEvaluationPage.kt:1016`), `#00C853`
(`CardGreen`, chaves/botão testar do Cartão, `ui/sections/CardSettingsScreen.kt:135`),
`#33FF4757` (fundo da pílula "BLOQ. ADM", `ui/sections/SettingsScreen.kt:444` e
`ui/sections/RobotScreen.kt:457`), `#5D8BFF` (barra "VEÍCULO" do Perfil,
`ui/sections/ProfileScreen.kt:186`), `#171D46` (círculo "Corridas" da barra
inferior, `ui/navigation/RodaNorteNavigation.kt:1006`) e cores de plataforma
na aba Robô (§11.3). Aliases locais que só renomeiam token: `SettingsScreenBg=
#0B1021`, `SettingsCardBg=#131A2E`, `SettingsCardBorder=#1E293B`
(`SettingsHomeComponents.kt:54-56`); `EvalBg/EvalCard/EvalBorder/EvalYellow`
(`SettingsCostsAndEvaluationPage.kt:77-80`); `Goals*`
(`ui/sections/SettingsGoalsPage.kt:63-70`); `CardScreenBg/CardCardBg/
CardCardBorder/CardAccent` (`CardSettingsScreen.kt:131-134`).

Esquema Material3 (`ui/theme/Theme.kt:10-39`): `primary=#F5B800`,
`onPrimary=#0B1021`, `primaryContainer=#26F5B800`, `secondary=#3B82F6`,
`tertiary=#10B981`, `background=#0B1021`, `surface=#0F172A`,
`surfaceVariant/surfaceContainer=#131A2E`, `surfaceContainerHigh=#1A2338`,
`outline=#1E293B`, `outlineVariant=#1E293B` a 70%, `error=#EF4444`.
Tema é **sempre escuro** (só existe `darkColorScheme`, `Theme.kt:48-58`).
Formas do tema (`Theme.kt:41-46`): `small=12dp`, `medium=16dp`, `large=22dp`,
`extraLarge=28dp` — mas quase todo componente abaixo passa `shape` explícito,
então o raio efetivo é o da tabela de cada tela.

#### 0.2 Dimensões (`ui/theme/RodaDimens.kt:15-41`)

`SpaceXS=4dp`, `SpaceS=8dp`, `SpaceM=12dp`, `SpaceL=16dp`, `SpaceXL=20dp`,
`SpaceXXL=24dp`, `ButtonHeight=48dp`, `ButtonHeroHeight=52dp`,
`TouchMinHeight=48dp`, `TabHeight=40dp`, `ScreenHPadding=16dp`,
`ListBottomPadding=96dp` (`RodaDimens.kt:17-40`). Observação medida: nas telas
de Configurações esses tokens são pouco usados — predominam literais
(`16.dp`, `14.dp`, `12.dp` etc. citados tela a tela); `RodaDimens` aparece em
`SettingsTabStrip` (§0.4), no botão salvar de Custos (`ButtonHeroHeight`,
`SettingsCostsAndEvaluationPage.kt:403`) e pouco mais.

#### 0.3 Tipografia (`ui/theme/Type.kt:11-133`)

Fontes: Plus Jakarta Sans (Normal/Medium/SemiBold/Bold/ExtraBold,
`Type.kt:11-17`), Inter (Normal/Medium/SemiBold/Bold, `Type.kt:19-24`),
JetBrains Mono (Normal/Medium/Bold, `Type.kt:26-30`) — mesmo arquivo de fonte
para todos os pesos de cada família.

| Estilo | Família | Peso | Tamanho/altura de linha | Tracking |
|---|---|---|---|---|
| `displayLarge` | Jakarta | ExtraBold | 36/42sp | −0,5sp (`Type.kt:33-39`) |
| `displayMedium` | Jakarta | Bold | 28/34sp | −0,25sp (`Type.kt:40-46`) |
| `headlineLarge` | Jakarta | Bold | 24/30sp | — (`Type.kt:47-52`) |
| `headlineMedium` | Jakarta | ExtraBold | 22/28sp | −0,2sp (`Type.kt:53-59`) |
| `headlineSmall` | **não definido no código (padrão Material3)** — usado em todos os títulos de página | | | |
| `titleLarge` | Jakarta | Bold | 18/24sp | — (`Type.kt:60-65`) |
| `titleMedium` | Inter | Bold | 16/22sp | — (`Type.kt:66-71`) |
| `titleSmall` | Inter | SemiBold | 14/20sp | — (`Type.kt:72-77`) |
| `bodyLarge` | Inter | Normal | 15/22sp | — (`Type.kt:78-83`) |
| `bodyMedium` | Inter | Normal | 14/20sp | — (`Type.kt:84-89`) |
| `bodySmall` | Inter | Normal | 12/16sp | — (`Type.kt:90-95`) |
| `labelLarge` | Jakarta | Bold | 14/18sp | 0,25sp (`Type.kt:96-102`) |
| `labelMedium` | Inter | SemiBold | 12/16sp | 0,2sp (`Type.kt:103-109`) |
| `labelSmall` | Inter | Medium | 11/14sp | 0,15sp (`Type.kt:110-116`) |
| `MetricNumberStyle` / `MetricHeroNumberStyle` | JetBrains Mono | Bold | 22/28sp / 30/36sp, `tnum` (`Type.kt:119-133`) | — |

Nas tabelas, "titleSmall Bold" significa o estilo acima com
`.copy(fontWeight=…)`; tamanho/família não mudam salvo citação contrária
(ex.: `fontSize=7.sp/8.sp` na miniatura de posição, §7.3).

#### 0.4 Componentes compartilhados usados nas telas

| Componente | Definição | Medidas resolvidas |
|---|---|---|
| `RodaNorteCard` | `ui/components/RodaNorteBrandComponents.kt:227-245` | `Surface` largura total, raio **20dp**, fundo `CardNavy #131A2E`, borda 1dp `BorderNavy #1E293B`, `tonalElevation=2dp`; conteúdo em `Column` com **padding 16dp** em todos os lados, sem `spacedBy` (espaços são `Spacer` explícitos de cada tela) |
| `StatusPill` | `RodaNorteBrandComponents.kt:248-282` | raio 50 (pílula), borda 1dp `dotColor` a 35%; linha padding **10dp horiz. / 5dp vert.**, ponto **7dp** círculo, espaço 6dp, texto `labelMedium` (12sp SemiBold), 1 linha, sem quebra |
| `RobotHardLockBanner` | `ui/components/RobotRuntimeComponents.kt:39-103` | só renderiza se `runtime.isHardLocked` (`:44`); `Surface` raio **18dp**, fundo `AlertRedContainer #3B1520` a 85%, borda **1,5dp** `AlertRed`; linha padding 14/12dp, `spacedBy 12dp`, centrada vertical; badge 40dp (abaixo); título "Robô Travado (Hard-Lock)" `titleSmall` ExtraBold branco; subtítulo `bodySmall` `#CBD5E1`: `Corrida em andamento (<plataforma ou "App">). Toque para liberar novas leituras.` (`:73`); botão "Destravar" altura **48dp**, raio 12dp, fundo `ProfitGreen`, texto `MidnightBg`, padding de conteúdo 12/8dp, ícone `LockOpen` 16dp + espaço 4dp, texto `labelMedium` Bold (`:78-100`), testTag `robot_unlock_button` |
| `QuickActionIconBadge` | `ui/components/RodaNorteIcons.kt:226-247` | quadrado `size` (padrão 42dp; 40dp no banner), raio **14dp**, fundo `tint` a 14%, borda 1dp `tint` a 35%, ícone centrado com tamanho `size×0,52` (40dp→20,8dp), `contentDescription=null` |
| `SettingsTabStrip` | `ui/sections/SettingsTabStrip.kt:44-98` | `Surface` largura total, raio **12dp**, fundo `CardNavy`, borda 1dp `BorderNavy`; linha padding **4dp**, `spacedBy 4dp`; cada aba `weight(1f)`, altura **40dp** (`TabHeight`), raio **10dp**, clicável, testTag `<prefixo>_<índice>`; selecionada: fundo `RodaYellow`, texto `MidnightBg`, `labelMedium` ExtraBold; não selecionada: fundo transparente, texto `TextSecondary`, SemiBold; animação de cor **150ms** (`tween`, `:63-72`); texto 1 linha com ellipsis. **Sem ícone, sem indicador inferior, sem rolagem** — abas dividem a largura igualmente |
| `CostToggleRow` | `ui/sections/SettingsSemaforoComponents.kt:663-687` | linha largura total, padding vertical **2dp**, título `bodyMedium` (14sp) branco `weight(1f)`, espaço 12dp, `Switch` com `checkedThumbColor=MidnightBg`, `checkedTrackColor=RodaYellow` (demais cores do switch: não definido no código (padrão Material3)); **a linha inteira não é clicável**, só o switch |
| `rodaFieldColors()` (= `settingsFieldColors()`, `semaforoFieldColors()`, `goalFieldColors()`) | `RodaDimens.kt:48-58`; aliases em `SettingsScreen.kt:1493`, `SettingsSemaforoComponents.kt:660`, `SettingsGoalsPage.kt:390` | texto focado/desfocado branco; container focado/desfocado `MidnightBg #0B1021`; borda focada `RodaYellow`, desfocada `BorderNavy`; label focado `RodaYellow`, desfocado `TextMuted`; cursor `RodaYellow`. Forma do campo: onde não há `shape` explícito (maioria), não definido no código (padrão Material3); em Custos/Metas o campo tem raio 12dp explícito (§5.1, §6) |
| `RodaFormatters` | `RodaNorteBrandComponents.kt:356-391` | `brl` = moeda pt-BR (`R$ 1.234,56`); `km` = 1 casa + " km"; `timeOnly` = `HH:mm`; `durationMinutes`: `≤0`→"—", senão `Xmin` ou `Xh YYmin`, prefixo `~` se estimado (`:384-390`) |
| `neighborhoodRiskColor` | `ui/components/SemaphoreOverlayCard.kt:119-124` | Bom=`ProfitGreen`, Médio=`AlertAmber`, Ruim=`AlertRed`, Não mapeado=`TextMuted` |
| Snackbar de feedback | `SettingsScreen.kt:264-270`; host em `ui/navigation/RodaNorteNavigation.kt:591` | qualquer `uiState.feedbackMessage` não vazio vira `showSnackbar(msg)` e é limpo em seguida; duração/ação/forma: não definido no código (padrão Material3). É o único canal de confirmação de salvamento de várias telas (textos em §12.2) |

Padrões de valores de fábrica citados nas tabelas vêm de
`RideEvaluationConfig` (`domain/rides/RideEvaluationEngine.kt:214-400`),
`RobotConfig.shortRidesDefault()/longRidesDefault()`
(`RideEvaluationEngine.kt:165-210`) e `RobotPlatformFilter`
(`RideEvaluationEngine.kt:129-136`). Rótulos de enum: notas
Péssima/Ruim/Média/Boa/**Excelente** (`OTIMA`)/Extraordinária
(`RideEvaluationEngine.kt:10-19`); bairros Bom/Médio/Ruim/Não mapeado
(`:21-26`); registro Auto-registrar/Por toque (`:33-36`); lucro
Percentual/Valor líquido (`:38-41`); modos de plataforma Auto/Manual
(`domain/rides/PlatformCatalog.kt:5-8`, exibidos em maiúsculas: "AUTO"/"MANUAL").

### 1. Navegação: árvore completa, profundidade, volta, atalhos

#### 1.1 Rotas e casca (`ui/navigation/RodaNorteNavigation.kt`)

- Não há rotas nomeadas por URL: destinos são objetos `@Serializable` de
  `RodaNorteDestination` — `Home, Rides, Robot, Settings, Metrics,
  FinanceCalendar, Radar, Maintenance, Mural, Profile`
  (`RodaNorteNavigation.kt:158-188`). **Nenhum argumento** em nenhuma rota
  (logo, nenhum destino aceita "abrir já na página X").
- `NavHost` com `startDestination=Home` (`:655-657`); transições: entrar
  fade 220ms + slide horizontal de `largura/18`, sair fade 160ms, voltar
  espelhado (`:658-671`). Conteúdo limitado a `widthIn(max=900.dp)` (`:653`).
- Troca de aba (`navigateToTopLevel`, `:555-564`): `popUpTo(início,
  saveState=true) + launchSingleTop + restoreState=true` — ou seja, o estado
  salvo de cada aba (inclusive página interna de Ajustes, §1.3) é restaurado
  ao voltar para ela.
- Celular (`maxWidth < 600.dp`, `:567`): barra inferior flutuante com 5 abas
  na ordem **Início, Corridas, Robô, Métricas, Ajustes**
  (`rodaNorteBottomBarDestinations`, `:278-284`; rótulos/ícones em
  `:199-235`: Início `Home/Outlined.Home`, Corridas
  `DirectionsCar` preenchido/vazado, Robô `SmartToy` nos dois estados,
  Ajustes `Settings/Outlined.Settings`, Métricas `BarChart`).
  **Ao entrar em Ajustes a barra some**: `settingsOpen` vira `true` via
  `DisposableEffect` de `SettingsScreen` (`SettingsScreen.kt:162-165`) e o
  `bottomBar` só compõe se `!useRail && !settingsOpen`
  (`RodaNorteNavigation.kt:596-607`). Sair de Ajustes no celular é só pela
  seta do cabeçalho ou pelo voltar do Android.
- Tablet/largura ≥600dp: `NavigationRail` permanente à esquerda com os **10**
  destinos (`:614-647`), fundo `NightNavy`, selecionado amarelo com indicador
  `RodaYellowSubtle`, não selecionado `TextMuted`, rótulo `labelSmall`
  (Financeiro, "Clima & Eventos", Manutenção, Mural e Perfil só existem aqui
  e no menu da Home; no celular Perfil/Mural são alcançados por dentro de
  Ajustes/Home). A rail **não some** em Ajustes.
- Barra inferior medida (`MenuInteligenteBottomBar`, `:921-1072`): contêiner
  fundo `MidnightBg` a 92%, `navigationBarsPadding`, padding 12/8dp; pílula
  `Surface` largura total até 560dp, raio **26dp**, fundo `NightNavy`, borda
  1dp `RodaPurpleBorder` a 48%, `tonalElevation=10dp`, testTag
  `menu_inteligente_bottom_bar`; linha padding 6/6dp, `SpaceEvenly`; cada aba
  `weight(1f)`, raio 18dp, ripple amarelo, padding vertical 4dp, testTag
  `nav_home/nav_rides/nav_robot/nav_metrics/nav_settings`; ícone em círculo
  **34dp** (fundo `RodaYellowSubtle` se selecionado, senão transparente),
  ícone **20dp**, escala animada 1,0→1,12 (spring), cor selecionado
  `RodaYellow`/não `TextMuted`; exceção Corridas: círculo **36dp**, fundo
  amarelo se selecionado senão `#171D46`, borda 1dp, ícone 19dp
  `MidnightBg` quando selecionado; rótulo `labelSmall` Bold/Medium,
  amarelo/`TextMuted`, 1 linha; indicador inferior altura **3dp**, largura
  animada 0→24dp (220ms), raio 50, amarelo ou transparente. Ponto vermelho
  9dp de alerta de manutenção existe no código (`:957,1038-1045`) mas
  Manutenção não está na barra do celular, então nunca aparece nela.
- Snackbar host global do `Scaffold` da casca (`:591`); FAB removido
  (`floatingActionButton = {}`, `:595`).

#### 1.2 Árvore de Configurações (estado interno, não rota)

A página interna é um `var selectedPage: SettingsPage?` com
`rememberSaveable` (`SettingsScreen.kt:167`), enum de 8 páginas em
`SettingsHomeComponents.kt:64-118`. Não é destino de navegação: não entra na
pilha do `NavController`, não tem deep link e não aparece em histórico.

```
Aba "Ajustes" (rota Settings) ── SettingsScreen (SettingsScreen.kt:109)
├─ selectedPage = null ............ tela inicial (§2) [busca + 2 cartões + grupos]
├─ ROBOT .......................... embutida na mesma LazyColumn (§3) [abas Plataformas/Regras/Log]
├─ NEIGHBORHOODS .................. embutida (§4) [abas Mapeados/Novo bairro]
├─ VEHICLE ("Custos do carro") .... TELA CHEIA, return antecipado (§5) [abas Custos/Critérios/Preferências]
├─ METAS .......................... TELA CHEIA (§6)
├─ OVERLAY ("Cartão da corrida") .. TELA CHEIA (§7) [abas Aparência/Posição/Comportamento]
├─ PERMISSIONS .................... embutida (§8)
├─ LICENSE ........................ embutida (§9) ──► rota Profile (§10) / rota Mural
└─ UPDATES ........................ embutida (§9.2) [AppUpdateSettingsCard]
Aba "Robô" (rota Robot) ── RobotScreen, segunda tela do robô (§11) [abas Plataformas/Regras/Log]
Rota Profile ── ProfileScreen (§10) [diálogo Sair da conta]
```

- **Dois comportamentos para o mesmo toque**: VEHICLE/OVERLAY/METAS fazem
  `return` antes da lista (`SettingsScreen.kt:272-300`) — busca, cartões
  rápidos e cabeçalho somem, e a página tem `Scaffold`/`TopAppBar` próprios.
  ROBOT/NEIGHBORHOODS/PERMISSIONS/LICENSE/UPDATES são itens da mesma
  `LazyColumn` (`:386-1391`): busca + cartões rápidos continuam no topo,
  empurrando o conteúdo, e entra um `SettingsDetailHeader` (§2.3) no lugar do
  cabeçalho inicial (`:378-384`). Nos dois casos a rolagem volta ao item 0 ao
  trocar de página (`LaunchedEffect(selectedPage)`, `:302-305`) — exceto nas
  telas cheias, que têm rolagem própria e começam no topo.
- Profundidade (toques a partir da barra inferior): Ajustes→página = 2;
  →aba interna (Robô/Bairros/Custos/Cartão) = 3; Ajustes→Licença→Meu
  Perfil→Sair da conta→diálogo = **4** (mais fundo); aba Robô→"Regras de
  aceite"→cai em Ajustes genérico→Robô→aba Regras = 4 toques (§11.4).
- **Memória de posição**: `selectedPage`, `robotTab`, `neighborhoodTab`,
  `selectedPlatformId` e rascunhos de regra por plataforma são
  `rememberSaveable` (`SettingsScreen.kt:167,238-245,260-261`); somado ao
  `saveState/restoreState` da casca, sair da aba e voltar reabre na mesma
  página/aba interna, não no início de Configurações. Aba ativa de Custos
  (`activeTab`, `SettingsCostsAndEvaluationPage.kt:238`), do Cartão
  (`selectedTab`, `CardSettingsScreen.kt:163`), de Metas (sem abas) e da aba
  Robô (`robotTab`, `RobotScreen.kt:140`) também são `rememberSaveable`.
  Já busca (`settingsSearch`, `SettingsScreen.kt:169`), nome/motivo de bairro
  novo (`:256-258`), `previewGrade` do Cartão (`CardSettingsScreen.kt:166`) e
  filtro do log (`RobotScreen.kt:682`) são `remember` comum: somem ao sair
  da composição.
- **Voltar**: (a) página embutida aberta → `BackHandler` volta a
  `selectedPage=null` (`SettingsScreen.kt:171-173`), idem seta do
  `SettingsDetailHeader`; (b) tela cheia → `BackHandler { onBack() }` próprio
  (`SettingsCostsAndEvaluationPage.kt:366`, `SettingsGoalsPage.kt:110`,
  `CardSettingsScreen.kt:184`) e seta da `TopAppBar`, ambos para
  `selectedPage=null`; (c) tela inicial → seta chama `onNavigateBack` =
  `popBackStack()` ou, se falhar, vai para Home
  (`RodaNorteNavigation.kt:865-869`); voltar do Android na inicial segue a
  pilha do `NavController` (sem `BackHandler` nesse nível); (d) Perfil/Mural
  abertos de Licença são `navigate(...) { launchSingleTop=true }` **sem**
  `popUpTo` (`:854-859`), então empilham sobre Ajustes e o voltar retorna a
  Ajustes **na página Licença** (estado salvo); no tablet Perfil/Mural não
  têm seta (`onNavigateBack=null` se `useRail`, `:835-837,885-887`), no
  celular têm; (e) aba Robô: seta `onBack = popBackStack()`
  (`:742`), sem `BackHandler` próprio — voltar do Android idem pilha.
  Nenhuma tela pede confirmação ao sair com rascunho não salvo (Custos,
  Metas, aba Regras do robô descartam em silêncio).
- **Deep links: nenhum.** Nenhum `deepLink` no `NavHost`, nenhuma rota com
  argumento, e o `AndroidManifest.xml` só declara os intent-filters de
  launcher das activities (linhas 38-48 e 77-79 do manifesto), sem
  scheme/host. Notificação/widget não abrem página de Configurações pelo
  código de navegação.
- **Atalhos que caem no genérico (destinos "quebrados" medidos)** — todos
  chamam `navigateToTopLevel(Settings)` sem indicar página, e como
  `selectedPage` é restaurado, o destino real é "onde o motorista parou da
  última vez", podendo nem ser a tela inicial:
  - aba Robô: botões Plataformas/Regras/Log → os três idênticos
    (`RodaNorteNavigation.kt:738-740`); na prática só "Regras de aceite"
    (§11.4) e "Ver Log completo" (§11.5) são tocáveis — o callback de
    Plataformas é recebido e **nunca usado** em `RobotScreen`
    (parâmetro `onNavigateToPlatforms`, `RobotScreen.kt:131,275-279,488-492`,
    sem nenhum clique que o invoque);
  - Perfil: "MINHA CONTA", "RECURSOS ATIVOS" e "VEÍCULO" → Ajustes genérico
    (`ProfileScreen.kt:158,175,189` × `RodaNorteNavigation.kt:879`);
    "METAS & TRABALHO" → **Métricas**, não Metas e ritmo
    (`ProfileScreen.kt:165` × `RodaNorteNavigation.kt:880`);
  - Home (engrenagem), Financeiro e Manutenção → Ajustes genérico
    (`RodaNorteNavigation.kt:688,798-800,824`).
- Parâmetro morto: `onUpdateHttpsUrl` é recebido por `SettingsScreen`
  (`SettingsScreen.kt:140`) e nunca chamado dentro dela — a página "Licença e
  conexão" não tem campo de servidor (§9.1).


### 2. Tela inicial de Configurações (`selectedPage = null`)

Composable: `SettingsScreen` (`SettingsScreen.kt:109-1393`), corpo em
`LazyColumn` testTag `settings_screen`, fundo `#0B1021`, `fillMaxSize`,
`contentPadding` 16dp laterais / 8dp topo / **96dp fundo** na inicial
(24dp quando há página embutida aberta), `spacedBy 14dp` entre itens
(`SettingsScreen.kt:307-320`). Ordem visual exata, de cima para baixo:

| # | Componente | Texto/medida/cor | Ação e destino |
|---|---|---|---|
| 1 | `OutlinedTextField` testTag `settings_search_field`, largura total (`SettingsScreen.kt:321-331`) | label flutuante **"Buscar configuração..."**; sem ícone, sem placeholder, sem `singleLine` (multilinha: não definido no código (padrão Material3)), teclado padrão (não definido no código (padrão Material3)), cores `rodaFieldColors()` (§0.4), forma não definido no código (padrão Material3) | Digitar só muda `settingsSearch` local (`:169,324`): **não filtra, não navega, não mostra vazio** — campo decorativo. Sem botão limpar |
| 2 | Linha de 2 `StatusQuickCard` `weight(1f)` cada, `spacedBy 12dp` (`:333-353`) | ver tabela 2.1 | Cartão→`OVERLAY` (tela cheia §7); Robô→`ROBOT` (embutida §3) |
| 3 | `SettingsHomeHeader` (`SettingsHomeComponents.kt:121-141`) | linha padding topo 4dp/fundo 6dp, centrada vertical; `IconButton` testTag `settings_back_button` com ícone `ArrowBack` (AutoMirrored), descrição "Voltar", tinta branca, tamanho do ícone não definido no código (padrão Material3); título **"Configurações"** `headlineSmall` ExtraBold branco (tamanho: não definido no código (padrão Material3)) | Seta→`onNavigateBack` (pop ou Home, §1.2) |
| 4 | `SettingsHomeSections` (`SettingsHomeComponents.kt:144-204`) | coluna `spacedBy 18dp` com 3 grupos; cada grupo: título `labelSmall` Bold, tracking 1,2sp, `TextMuted`, padding inicial 2dp; `Surface` raio **16dp**, fundo `#131A2E`, borda 1dp `#1E293B`; linhas separadas por divisor 1dp `#1E293B` a 70% com recuo inicial **62dp** (`SettingsHomeComponents.kt:199-250`) | Linha→`selectedPage = página` |

Repare na ordem real: **busca e cartões vêm antes do título
"Configurações"** (`SettingsScreen.kt:321-358`).

#### 2.1 Cartões rápidos (`StatusQuickCard`, `SettingsScreen.kt:1431-1490`)

`Surface` altura fixa **96dp**, raio **16dp**, fundo `CardNavy`, borda 1dp
`BorderNavy`, clicável (sem testTag); dentro, linha padding 14/12dp,
`SpaceBetween`, centrada vertical; coluna com recuo extra de 2dp à esquerda
(`Spacer width 2dp`, `:1455` — **não há ícone** no cartão); título
`titleSmall` Bold branco 1 linha ellipsis; subtítulo `labelSmall`
`TextMuted` até 2 linhas ellipsis; selo à direita: `Surface` raio **8dp**,
fundo `ProfitGreen` a 15%, borda 1dp `ProfitGreen` a 50%, padding inicial 8dp
externo, texto `labelSmall` Bold `ProfitGreen` padding 8/4dp (`:1473-1487`).
**O selo é sempre verde**, inclusive escrito "Pausado".

| Cartão | Título | Subtítulo (dinâmico) | Selo | Fonte |
|---|---|---|---|---|
| Esquerdo | "Cartão da corrida" | `"<modelo curto> • <opacidade>% • <duração>s"` ex. "Vertical • 94% • 25s" | `"<modelo curto> • <duração>s"` | `SettingsScreen.kt:338-344` |
| Direito | "Robô de Corrida" | `"<N> ofertas hoje • Ativo/Inativo"` (conforme `autoAcceptEnabled`) | "Ativo" ou "Pausado" | `SettingsScreen.kt:345-351` |

#### 2.2 Grupos e linhas (enum `SettingsPage`, `SettingsHomeComponents.kt:58-118`)

Linha (`SettingsRow`, `SettingsHomeComponents.kt:253-324`): largura total,
altura mínima **64dp**, clicável, padding 14/12dp, testTag
`settings_item_<página em minúsculas>`; selo de ícone `Surface` **36×36dp**
raio **10dp**, fundo = acento a 16%, ícone da página com padding interno
9dp (logo ≈18dp), tinta = acento, `contentDescription=null`; espaço 12dp;
coluna `weight(1f)`: título `titleSmall` SemiBold branco 1 linha ellipsis,
espaço 2dp, subtítulo `labelSmall` `TextMuted` 1 linha ellipsis; só em
Permissões, pílula de estado (abaixo); espaço 6dp; `ChevronRight` **20dp**
`TextMuted`. Sem estado selecionado/desabilitado (a página aberta não é
marcada na lista porque a lista some).

| Grupo (rótulo exato) | Página (título exato) | Ícone | Acento | Subtítulo exato/dinâmico | Fonte |
|---|---|---|---|---|---|
| COMO VOCÊ TRABALHA | Robô e filtros de corrida | `SmartToy` | `RodaYellow #F5B800` | robô liberado: `"<N> plataformas • regras e bloqueios"`; senão `"Robô desativado • <N> plataformas"` (N = catálogo remoto, pode ser 0) | `SettingsHomeComponents.kt:76-81,158-163` |
| COMO VOCÊ TRABALHA | Bairros e zonas | `LocationCity` | `#38BDF8` | `"<N> mapeados"` | `:82-87,164` |
| COMO VOCÊ TRABALHA | Custos do carro | `Calculate` | `ProfitGreen` | com custo>0: `"Variável R$ X,XX/km • mínimo R$ Y,YY/km"` (X inclui "outros variáveis" só se manutenção considerada); senão `"Custo a definir"` | `:88-93,165-175`; soma em `SettingsScreen.kt:363-369` |
| COMO VOCÊ TRABALHA | Metas e ritmo | `Flag` | `RodaYellow` | `"R$ X,XX/dia • <dias> dias • Diluição ativa/inativa"` (diária derivada da mensal se diária ≤0) | `:94-99,156-157,176-183` |
| CARTÃO DA CORRIDA | Cartão da corrida | `Layers` | `RodaPurple #3B82F6` | `"<modelo curto> • <opacidade>% • <duração>s"` (igual ao cartão rápido) | `:70-75,185-187` |
| APLICATIVO | Permissões do aparelho | `Shield` | `AlertAmber` | `"Acessibilidade e sobreposição"` + pílula **"OK"** (verde) ou **"Pendente"** (âmbar): raio 50, fundo cor a 16%, borda 1dp cor a 55%, texto `labelSmall` Bold padding 8/3dp, espaço 8dp antes | `:100-105,188-189,298-315` |
| APLICATIVO | Licença e conexão | `Https` | `#22D3EE` | `"Servidor ativo/offline • Chave validada/pendente"` | `:106-111,190-195` |
| APLICATIVO | Atualizações do app | `SystemUpdate` | `#38BDF8` | `"Verificar, baixar e instalar novas versões"` | `:112-117,196` |

`permissionsOk` = as 5 permissões concedidas (`SettingsScreen.kt:371`);
`robotEnabled` = `driver.robotEnabled ?: true` (`:372`) — repare que o
subtítulo do robô usa a liberação do painel, não a chave de aceite.

#### 2.3 Cabeçalho de detalhe das páginas embutidas

`SettingsDetailHeader` (`SettingsHomeComponents.kt:327-353`): coluna fundo
`#0B1021`; linha padding topo 4dp/fundo 6dp; `IconButton` testTag
`settings_detail_back_button`, `ArrowBack` branco, descrição "Voltar";
título = título da página (tabela 2.2) `headlineSmall` ExtraBold branco,
1 linha ellipsis; divisor `HorizontalDivider` cor `#1E293B` (espessura não
definido no código (padrão Material3)); `Spacer` com `padding(top=4.dp)`
(altura efetiva 4dp). Fica **abaixo** da busca e dos cartões rápidos na
rolagem (não é fixo/sticky).

### 3. Página embutida "Robô e filtros de corrida" (`SettingsPage.ROBOT`)

Composable: ramo `ROBOT` de `SettingsScreen` (`SettingsScreen.kt:391-1016`),
na mesma `LazyColumn` da inicial (busca + cartões + cabeçalho de detalhe no
topo, `spacedBy 14dp`, fundo de lista 24dp). Ordem visual:

1. (só se travado) `RobotHardLockBanner` (§0.4) — `SettingsScreen.kt:392-399`.
2. Cartão "Captura de Prints & Leitor" (§3.1).
3. Cartão do robô + bolha (§3.2).
4. `SettingsTabStrip` abas **"Plataformas" / "Regras" / "Log"**, testTags
   `settings_robot_tab_0/1/2` (`:537-544`). Trocar de aba não salva nada e
   mantém rascunhos.
5. Conteúdo da aba (§3.3/§3.4/§3.5). Na aba Regras são **4 itens** empilhados:
   cartão dos 2 robôs, cartão "FILTRO DE ACEITE DO ROBÔ", cartão "REGRAS POR
   PLATAFORMA" e botão salvar solto fora de cartão (`:624-950`).

Salvamento misto nesta página: chaves do topo e chip AUTO/MANUAL **salvam na
hora**; tudo da aba Regras é rascunho até o botão "Salvar Configurações"
(§3.4.4); sair da página/aba sem salvar descarta sem aviso.

#### 3.1 Cartão de captura (somente leitura)

`RodaNorteCard` testTag `settings_capture_status_card`, borda verde a 55% se
autorizada, vermelha a 65% se suspensa (`SettingsScreen.kt:402-471`).
Linha `SpaceBetween` centrada: esquerda `spacedBy 8dp` `weight(1f)` — ícone
`Shield` (tamanho não definido no código (padrão Material3)), descrição
"Captura de Prints", tinta verde/vermelha; coluna: título
**"Captura de Prints & Leitor"** `titleSmall` Bold branco; subtítulo
`labelSmall` verde **"Sempre ativa em segundo plano • Decisão ADM"** ou
vermelho **"Suspensa remotamente pelo Painel ADM"**. Direita: `StatusPill`
**"ATIVA • ADM"** (fundo `#0B2E24`, texto/ponto verde) ou **"BLOQ. ADM"**
(fundo `#33FF4757`, texto/ponto vermelho). Espaço 10dp; linha de contadores
`SpaceBetween`, todos `labelSmall`: **"Vistas: N"** `TextSecondary`,
**"Auto-Aceitas: N"** SemiBold verde, **"Bloq. Gate: N"** âmbar se N>0 senão
`TextMuted`. Nenhum controle tocável; a autorização vem do painel
(`config.adminScreenCaptureAuthorized`, padrão `true`,
`RideEvaluationEngine.kt:294`).

#### 3.2 Cartão do robô e bolha

`RodaNorteCard` testTag `settings_robot_card` (`SettingsScreen.kt:473-533`):

| Linha | Texto/ícone | Controle | Efeito |
|---|---|---|---|
| 1 | Ícone `SmartToy` amarelo (sem tamanho explícito), espaço 10dp; título **"Robô de Aceite Automático"** `titleMedium` branco; subtítulo `bodySmall`: ligado **"Ativo para corridas dentro das metas"** verde / desligado **"Desativado • Apenas análise visual"** `TextMuted` (`:480-491`) | `Switch` testTag `settings_robot_switch`, thumb ligado `MidnightBg`, trilha ligada `ProfitGreen` (`:492-499`) | Salva na hora `autoAcceptEnabled` (padrão desligado, `RideEvaluationEngine.kt:282`); sem diálogo, sem snackbar próprio |
| — | `Spacer` 10dp (`:502`) | | |
| 2 | Título **"Bolha Flutuante do Robô"** `titleSmall` branco; subtítulo `labelSmall` `TextMuted` **"Verde = ativo • Vermelho = travado • Segure 3s para ocultar"** (`:510-517`) | `Switch` testTag `settings_floating_bot_switch`, trilha ligada `RodaYellow` (`:518-529`) | Ligar **sem** permissão de sobreposição: abre configurações de overlay do Android e **não** liga (`:521-522`); senão salva na hora + sincroniza bolha + snackbar "Bolha flutuante do robô ativada./ocultada." (`ui/sections/AppSectionsViewModel.kt:1126-1136`). Padrão desligado (`RideEvaluationEngine.kt:293`) |

#### 3.3 Aba Plataformas

`RodaNorteCard` testTag `settings_robot_platforms_card`
(`SettingsScreen.kt:546-622`). Texto de ajuda `labelSmall` `TextMuted`:
**"Escolha por app: AUTO (toca e aceita sozinho + Hard-Lock) ou MANUAL
(exibe semáforo e detecta aceite)."**; espaço 8dp; uma linha por plataforma
do catálogo remoto (`PlatformCatalog.allSpecs` — **nenhuma embutida**,
`PlatformCatalog.kt:42-52`; se o painel não sincronizou, a lista é vazia e
só aparece a ajuda, sem texto de vazio).

Linha de plataforma: `Surface` raio **12dp**, fundo `MidnightBg`, borda 1dp
verde a 65% se AUTO senão `BorderNavy`, padding vertical externo 3dp;
dentro, linha padding 12/8dp `SpaceBetween` centrada: logo do app se houver
em cache — imagem **28×28dp** raio 8dp + espaço 10dp (`:569-588`); nome
`titleSmall` branco 1 linha ellipsis `weight(1f)`; `FilterChip` testTag
`platform_mode_btn_<id>`, rótulo **"AUTO"/"MANUAL"** `labelSmall` Bold,
selecionado (=AUTO) fundo `ProfitGreen`/texto `MidnightBg`, não selecionado
fundo `CardNavy`/texto `TextSecondary` (`:597-616`); altura do chip não
definido no código (padrão Material3). Toque alterna AUTO↔MANUAL e salva na
hora via `togglePlatformBotMode` + snackbar `"<nome> definida para modo
Auto/Manual."` (`AppSectionsViewModel.kt:1138-1150`). Modo efetivo =
override salvo ou padrão vindo do painel (`PlatformCatalog.kt:115-118`).
**Não há como desligar o monitoramento nesta tela** (só AUTO/MANUAL).

#### 3.4 Aba Regras

##### 3.4.1 Cartão "ROBÔS — 2 REGRAS" e editor de cada robô

`RodaNorteCard` testTag `settings_two_robots_card`
(`SettingsScreen.kt:624-651`): título **"ROBÔS — 2 REGRAS"** `labelSmall`
Bold `TextSecondary`; ajuda `bodySmall` `TextMuted` **"Cada robô tem seus
limites. Se qualquer robô habilitado aprovar a corrida, o aceite automático
acontece. Salve no botão abaixo."**; espaço 10dp; `RobotRuleEditor`
("Robô 1 — Corridas curtas"), espaço 16dp, `RobotRuleEditor`
("Robô 2 — Corridas longas"). Rascunho inicial = robôs salvos por id
(`robot_short`/`robot_long`) ou padrões (`SettingsScreen.kt:232-237`).

`RobotRuleEditor` (`ui/sections/SettingsRobotTabComponents.kt:526-652`):
coluna `spacedBy 8dp`. Linha do título: título `titleSmall` Bold branco
`weight(1f)` + `Switch` testTag `robot_rule_<id>_enabled`, trilha ligada
`ProfitGreen`. Depois 7 campos `OutlinedTextField` `singleLine`, cores
`rodaFieldColors()`, forma não definido no código (padrão Material3), em
linhas de 2 com `spacedBy 8dp` e `weight(1f)` (o último largura total), e
3 `CostToggleRow` (§0.4). Cada tecla/toque atualiza o rascunho do pai via
`emit()` (`:544-560`), mas **nada grava** até o botão salvar (§3.4.4).
**Campos do robô não têm trava de faixa**: qualquer número parseável grava
(nota >5, negativo, absurdo); texto inválido/vazio mantém o valor anterior
do robô ao salvar (`toDoubleOrNull() ?: initial.…`, `:548-554`), sem aviso.

| Campo (rótulo exato) | Teclado/máscara | Unidade | Padrão Robô 1 / Robô 2 | testTag |
|---|---|---|---|---|
| (chave) título do robô | switch | — | ligado / **desligado** | `robot_rule_robot_short_enabled` / `…_long_…` (`SettingsRobotTabComponents.kt:574-579`; padrões `RideEvaluationEngine.kt:168,192`) |
| "R$/km mínimo" | Decimal, sem filtro de caracteres | R$/km | 2,20 / 1,80 | `robot_rule_<id>_per_km` (`:582-588`) |
| "Lucro/h mínimo" | Decimal, sem filtro | R$/h | 40 / 35 (exibido sem casas) | `…_per_hour` (`:589-595`) |
| "Lucro mínimo/corrida" | Decimal, sem filtro | R$ | 5,00 / 3,00 | `…_min_profit` (`:598-604`) |
| "Tarifa mínima (R$)" | Decimal, sem filtro | R$ | 10,00 / 5,00 | `…_min_fare` (`:605-611`) |
| "Embarque máx. (km)" | Decimal, sem filtro | km | 3,5 / 4,0 (1 casa) | `…_max_pickup_km` (`:614-620`) |
| "Embarque máx. (min)" | Number, **só dígitos, máx. 2 caracteres** (`filter isDigit take(2)`) | min | 10 / 12 | `…_max_pickup_min` (`:621-627`) |
| "Nota mínima do passageiro" (largura total) | Decimal, sem filtro | nota 0–5 (sem trava) | 4,50 / 4,50 | `…_rating` (`:629-635`) |
| "Bloquear bairros RUIM" | `CostToggleRow` | — | ligado / ligado | sem testTag (`:636-640`) |
| "Bloquear bairro não mapeado" | idem | — | desligado / desligado | sem testTag (`:641-645`) |
| "Exigir distância e tempo completos" | idem | — | ligado / ligado | sem testTag (`:646-650`) |

Formatação inicial dos rascunhos: 2 casas com vírgula (R$/km, lucro, tarifa,
nota), 0 casas (lucro/h), 1 casa (embarque km) — `SettingsRobotTabComponents.kt:533-539`.
Sem placeholder, sem unidade dentro do campo além do rótulo, sem erro visual.

##### 3.4.2 Cartão "FILTRO DE ACEITE DO ROBÔ" (legado)

`RodaNorteCard` testTag `settings_robot_rules_card`
(`SettingsScreen.kt:653-803`). Ordem: título **"FILTRO DE ACEITE DO ROBÔ"**
`labelSmall` Bold `TextSecondary`; ajuda `bodySmall` `TextMuted`
**"A classificação e as faixas de R$/km ficam em Custos e Avaliação. Aqui o
robô pode exigir uma nota mínima e limites próprios, mais rígidos que a
central."**; espaço 10dp; subtítulo **"NOTA MÍNIMA PARA ACEITE"**
`labelSmall` Bold; `FlowRow` `spacedBy 8dp` de 4 `FilterChip` — **"Média",
"Boa", "Excelente", "Extraordinária"** (sem Ruim/Péssima), testTags
`robot_min_grade_media/boa/otima/extraordinaria`, selecionado fundo
`RodaYellow`/texto `MidnightBg`, demais fundo `CardNavy`/texto
`TextSecondary`, rótulo 1 linha sem quebra (`:672-692`); padrão **Boa**
(`RideEvaluationEngine.kt:335`). Espaço 10dp; `CostToggleRow`
**"Usar limites próprios do robô"** testTag `robot_use_custom_filters`
(padrão desligado, `RideEvaluationEngine.kt:317`).

- Ligado: ajuda `labelSmall` **"Estes limites substituem os da central
  apenas no aceite automático."** e 6 campos em 3 linhas de 2
  (`spacedBy 8dp`, `weight(1f)`, `singleLine`, Decimal exceto minutos):
  "Embarque máx. (km)" `robot_max_pickup_km` (padrão 2,0), "Embarque máx.
  (min)" `robot_max_pickup_min` (Number, só dígitos máx. 2, padrão 8),
  "R$/km mínimo" `robot_min_per_km` (2,50), "Lucro/h mínimo"
  `robot_min_per_hour` (45, sem casas), "Lucro mínimo/corrida"
  `robot_min_profit` (8,00), "Nota mín. passageiro"
  `robot_min_passenger_rating` (4,50) — `SettingsScreen.kt:700-765`,
  padrões em `RideEvaluationEngine.kt:320-338`. Sem filtro de caracteres
  nos decimais, sem trava de faixa, inválido/vazio mantém o anterior.
- Desligado: texto `labelSmall` `TextMuted` montado com valores atuais:
  **"Usando a central: embarque até X,X km / N min • R$ Y,YY/km • R$ Z/h •
  lucro R$ W,WW."** (`:767-771`) e um campo largura total **"Nota mínima do
  passageiro"** testTag `robot_min_passenger_rating` (mesmo rascunho do
  campo homônimo do estado ligado) (`:772-780`).
- Espaço 8dp; 3 `CostToggleRow`: **"Bloquear bairros RUIM"**
  (`settings_block_bad_neighborhood`, padrão ligado), **"Bloquear bairro não
  mapeado"** (`robot_block_unknown`, desligado), **"Exigir distância e tempo
  completos"** (`robot_require_complete_data`, ligado)
  (`SettingsScreen.kt:782-800`; padrões `RideEvaluationEngine.kt:341-347`).
  São os mesmos nomes das chaves de cada robô (§3.4.1), mas campos legados
  separados.

##### 3.4.3 Cartão "REGRAS POR PLATAFORMA"

`RodaNorteCard` testTag `settings_robot_platform_rules_card`
(`SettingsScreen.kt:805-897`): título **"REGRAS POR PLATAFORMA"**
`labelSmall` Bold; espaço 6dp; `FlowRow` `spacedBy 8dp` com um `FilterChip`
por plataforma do catálogo (nome da plataforma, testTag
`robot_platform_<id>`, selecionado amarelo/`MidnightBg`, demais
`CardNavy`/`TextSecondary`) — selecionar troca o rascunho para a regra
daquela plataforma via `LaunchedEffect` (`:247-254`); `CostToggleRow`
**"Regra própria para <nome>"** testTag `robot_platform_filter_enabled`
(padrão desligado). Ligado, aparecem: linha de 2 campos "Embarque máx. (km)"
`robot_platform_max_km` (padrão 2,0) e "R$/km mínimo"
`robot_platform_min_per_km` (2,50); campo largura total "Lucro
mínimo/corrida (R$)" `robot_platform_min_profit` (8,00); rótulo
`labelSmall` `TextMuted` **"Nota mínima desta plataforma"**; `FlowRow`
`spacedBy 6dp` com chips **"Boa"/"Excelente"/"Extraordinária"** (sem
testTag), padrão Boa (`:840-894`; padrões `RideEvaluationEngine.kt:129-136`).
Campos Decimal `singleLine` sem filtro/trava; inválido cai para o valor
legado correspondente ao salvar (`SettingsScreen.kt:922-928`). Não há campo
de minutos aqui: ao salvar, `maxPickupMinutes` copia o legado
(`:924`). Se o catálogo estiver vazio, não há chip, o nome exibido é o id
vazio e a chave continua tocável (`:831-839`).

##### 3.4.4 Botão salvar da aba Regras

`Button` solto (fora de cartão), largura total, altura **48dp**, raio
**14dp**, fundo `RodaYellow`, texto `MidnightBg`, testTag
`settings_save_robot_button`, texto **"Salvar Configurações"**
`labelMedium` Bold 1 linha sem quebra (`SettingsScreen.kt:901-950`).
Sempre habilitado (não há estado "tudo salvo" nesta tela). Um toque grava
de uma vez: os 2 robôs, os 3 bloqueios legados, nota mínima, "limites
próprios" + 6 campos legados e a regra **da plataforma selecionada**
(sobrescrevendo a entrada dela no mapa; as outras plataformas ficam)
(`:904-933`). Não volta de tela, não mostra diálogo; confirmação é só o
snackbar genérico de feedback se houver (§12.2) — `updateOverlayConfig` em
si não emite mensagem (`AppSectionsViewModel.kt:1106-1110`).

#### 3.5 Aba Log (dentro de Ajustes)

`RodaNorteCard` testTag `settings_robot_log_card`
(`SettingsScreen.kt:952-1016`). Vazio: texto `bodySmall` `TextMuted`
**"Nenhuma captura registrada ainda. A leitura automática funciona sempre
que autorizada pelo ADM."** Com eventos: coluna `spacedBy 6dp` com **no
máximo 10** eventos (`take(10)`), cada um `Surface` raio **10dp**, fundo
`MidnightBg`, borda 1dp da cor do evento a 40%, coluna padding 10dp:
linha `SpaceBetween` com **"<plataforma> • <código bruto da ação>"**
(ex. `AUTO_ACEITA`, sem tradução) `labelSmall` Bold na cor do evento e hora
`HH:mm` `labelSmall` `TextMuted`; se valor/km >0, linha `labelSmall` branca
`"<R$ valor> • <X,X km> • <duração>"`; se motivo não vazio, `labelSmall`
`TextSecondary` até 2 linhas ellipsis. Cor: `AUTO_ACEITA`=verde;
`BLOQUEADA_GATE/HARDLOCK/ADMIN`=vermelho; resto=amarelo (`:964-969`).
Sem filtro, sem compartilhar, sem limpar, sem toque no item (difere do log
da aba Robô, §11.5).

### 4. Página embutida "Bairros e zonas" (`SettingsPage.NEIGHBORHOODS`)

Ramo `NEIGHBORHOODS` de `SettingsScreen` (`SettingsScreen.kt:1018-1226`),
um único `RodaNorteCard` testTag `settings_neighborhoods_card` abaixo de
busca+cartões+cabeçalho. Ordem: linha com ícone `LocationCity` verde (sem
tamanho explícito), espaço 8dp, título **"Áreas & Bairros"** `titleMedium`
branco e subtítulo `labelSmall` `TextMuted` **"<N> bairro(s) mapeado(s)"**
(`:1021-1038`); espaço 12dp; `SettingsTabStrip` **"Mapeados"/"Novo bairro"**
testTags `settings_neighborhood_tab_0/1` (`:1041-1046`); espaço 12dp;
conteúdo da aba. Aba inicial: Mapeados (`neighborhoodTab=0`, `:261`).

#### 4.1 Aba Mapeados

Ajuda `labelSmall` `TextMuted`: **"Bairros lidos nos cards entram aqui
automaticamente. Toque em um bairro para classificar como Bom, Médio ou
Ruim."** (`SettingsScreen.kt:1143-1147`). Vazio: `bodySmall` `TextMuted`
**"Nenhum bairro mapeado ainda. Use a aba Novo bairro para cadastrar."**
(`:1148-1154`). Cada bairro: `Surface` raio **12dp**, fundo `MidnightBg`,
borda 1dp cor do risco a 55% (§0.4), padding vertical externo 4dp, clicável
com clip 12dp; linha padding início 12dp/topo 6dp/fundo 6dp/fim 2dp,
`SpaceBetween` centrada: coluna `weight(1f)` com nome `titleSmall` branco
1 linha ellipsis e subtítulo `labelSmall` 1 linha ellipsis — não
classificado: **"Não classificado • toque para definir"** em âmbar; com
motivo: **"<Bom/Médio/Ruim> • <motivo>"** na cor do risco; sem motivo: só o
rótulo do risco (`:1155-1200`); `IconButton` testTag
`settings_edit_neighborhood_<id>` ícone `Edit` amarelo, descrição
"Classificar bairro"; `IconButton` sem testTag ícone `DeleteOutline`
vermelho, descrição "Remover bairro" (`:1201-1219`). Tamanho dos ícones não
definido no código (padrão Material3).

Ações: tocar na linha ou no lápis carrega nome/risco/motivo no formulário e
muda para a aba "Novo bairro" (risco desconhecido vira **Médio**)
(`:1168-1174,1202-1208`). **Lixeira exclui na hora, sem diálogo de
confirmação**, e mostra snackbar "Regra de bairro removida."
(`:1217`; `data/repository/DriverOperationsRepository.kt:841-845`).

#### 4.2 Aba Novo bairro / Classificar bairro

Linha `SpaceBetween` centrada: título `titleSmall` Bold branco 1 linha
ellipsis `weight(1f)` — **"Cadastrar novo bairro"** ou, editando,
**"Classificar bairro"**; se editando, `TextButton` **"Cancelar"**
`TextMuted` que limpa id/nome/motivo e volta o risco para Ruim, **sem sair
da aba** (`SettingsScreen.kt:1050-1080`). Campos, nesta ordem:

| Campo | Tipo/teclado | Máscara/limite | Padrão | Fonte |
|---|---|---|---|---|
| "Nome do bairro (ex: Nova Brasília)" | `OutlinedTextField` `singleLine`, largura total, testTag `settings_neighborhood_name_input`, label 1 linha; teclado não definido no código (padrão Material3) | nenhuma (sem corte, sem trim na UI) | vazio; ao editar, nome atual | `:1081-1088` |
| Chips de risco **"Bom"/"Médio"/"Ruim"** | `FilterChip` em linha `spacedBy 8dp`, espaço 8dp acima; selecionado fundo = cor do risco/texto `MidnightBg`, demais fundo `MidnightBg`/texto `TextSecondary`; sem testTag | escolha única | **Ruim** em cadastro novo; risco atual ao editar | `:1089-1105`, estado `:257` |
| "Motivo / observação (opcional)" | `OutlinedTextField` `singleLine` largura total, sem testTag | nenhuma | vazio/motivo atual | `:1106-1114` (espaço 6dp acima) |

Espaço 10dp; botão `Button` largura total altura **48dp** raio **14dp**
fundo amarelo/texto `MidnightBg`, testTag `settings_add_neighborhood_button`,
ícone `AddLocationAlt` **18dp** + espaço 6dp + texto **"Adicionar Bairro"**
ou **"Salvar bairro"** 1 linha (estilo não definido no código (padrão
Material3)) (`:1115-1141`). Toque: se nome em branco (só espaços conta como
branco), **não faz nada** — sem erro, sem aviso; senão grava
(id 0 = novo), limpa nome/motivo, zera edição e volta para a aba Mapeados;
snackbar `Bairro "<nome>" salvo como <risco>.`
(`:1117-1130`; repositório `:838`). O risco escolhido **não** é resetado
após salvar. Não há campo de cidade/zona nem exclusão em lote.


### 5. Tela cheia "Custos do carro" → "Custos e Avaliação de Corridas"

Composable `SettingsCostsAndEvaluationPage`
(`SettingsCostsAndEvaluationPage.kt:108-919`), aberto por
`selectedPage=VEHICLE` com `return` antecipado (`SettingsScreen.kt:272-281`):
busca/cartões/barra inferior somem. `Scaffold` fundo `MidnightBg`,
`contentWindowInsets=safeDrawing` (`:368-370`).

- `TopAppBar` (altura não definido no código (padrão Material3)), insets
  zerados, fundo `MidnightBg`: seta `ArrowBack` branca descrição "Voltar"
  testTag `evaluation_back`; título **"Custos e Avaliação de Corridas"**
  `headlineSmall` ExtraBold branco 1 linha ellipsis (`:371-394`). Repare:
  o nome na lista é "Custos do carro", o título da tela é outro.
- Rodapé fixo: `Surface` fundo `MidnightBg` com `Button` largura total,
  `navigationBarsPadding`, padding 16/10dp, altura **52dp**
  (`ButtonHeroHeight`), raio **14dp**, fundo amarelo/texto `MidnightBg`,
  testTag `evaluation_save_button`; ícone `Save` largura 18dp + espaço 8dp +
  **"Salvar Alterações"** `labelLarge` ExtraBold 1 linha sem quebra
  (`:395-421`). Salvar **não volta** de tela e não abre diálogo; feedback é
  o snackbar "Parâmetros do veículo atualizados."
  (`DriverOperationsRepository.kt:847-851`), exibido pela tela de trás.
- Corpo: coluna rolável (`verticalScroll`) padding 16 horiz./10 vert.,
  `spacedBy 12dp` (`:422-430`), nesta ordem fixa em qualquer aba:
  1. Cartão-resumo de custo (§5.1);
  2. `SettingsTabStrip` **"Custos"/"Critérios"/"Preferências"**, testTags
     `evaluation_tab_0/1/2` (`:438-443`; enum `:82-86`, aba inicial Custos);
  3. ajuda `labelSmall` `TextMuted` **"Salvar aplica os critérios na próxima
     oferta lida pelo robô."** (`:444-448`);
  4. seções da aba ativa; `Spacer` final 6dp (`:871`).
- Tudo é rascunho (`rememberSaveable` por campo, `:143-243`): trocar de aba
  preserva; sair sem salvar descarta sem aviso. Parse comum
  `parseEvalNumber` (`:88-98`): vazio→0; com vírgula e ponto, ponto é milhar;
  só vírgula vira decimal; inválido→0. Exibição inicial `evalInput`
  (`:100-101`): valor ≤0 aparece **vazio** (placeholder visível), senão
  pt-BR com as casas do campo. **Nenhum campo tem erro visual**; limites só
  aparecem como clamp silencioso ao salvar/prévia (coluna "Trava ao salvar").

#### 5.1 Componentes da página

| Componente | Medida |
|---|---|
| `CostSummaryCard` testTag `evaluation_cost_summary` (`:922-957`) | `Surface` raio **16dp**, fundo `CardNavy`, borda 1dp amarelo a 55%; coluna padding 16dp `spacedBy 6dp`: **"CUSTO REAL ESTIMADO POR KM"** `labelSmall` Bold tracking 1,1sp `TextSecondary`; valor `R$ X,XX` `headlineLarge` ExtraBold amarelo; **"Variável R$ X,XX/km • Combustível R$ Y,YY/km"** `labelSmall` `TextMuted`; **"Fixo R$ Z,ZZ/h • rateio estimado a 30 km/h"** idem. Recalcula a cada tecla a partir do rascunho (`:245-260`), **ignorando** as chaves "Considerar…" |
| `EvalSection(título)` (`:960-979`) | `Surface` raio **16dp**, fundo `CardNavy`, borda 1dp `BorderNavy`; coluna padding **14dp** `spacedBy 10dp`; título `labelSmall` Bold tracking 1,0sp `TextSecondary` |
| `EvalNumberField` (`:982-1011`) | `OutlinedTextField` `singleLine`, raio **12dp**, cores `rodaFieldColors()`, label `labelSmall`, placeholder `TextMuted`; teclado padrão **Decimal**; filtro: mantém só dígitos, vírgula e ponto (se `digits=0`, só dígitos); texto livre só com `keyboardType=Text`. Sem prefixo/sufixo de unidade (unidade vai no rótulo), sem máscara de moeda, sem limite de caracteres |
| Linhas de 2 campos | `Row spacedBy 10dp`, cada campo `weight(1f)` (modelo 1,3f × placa 1f) |

#### 5.2 Aba Custos (ordem e campos)

Seções: **COMBUSTÍVEL** → **MANUTENÇÃO E DESGASTE** → **OUTROS CUSTOS E
ROTINA** → **DADOS DO VEÍCULO** (`:451-607`). Propulsão vem do perfil salvo
e **não é editável nesta tela** (`:137-142`); ela só troca rótulos
combustão/elétrico. Padrão de fábrica = perfil inexistente/vazio.

| # | Rótulo exato | Placeholder | Teclado/filtro | Inicial (padrão) | Trava ao salvar / observação | Fonte |
|---|---|---|---|---|---|---|
| 1 | "Preço da gasolina (R$/L)" / elétrico "Preço da energia (R$/kWh)" | "5,80" / "1,10" | Decimal, dígitos+`,`+`.` | vazio se 0 | `≥0`; vazio grava 0 (motor usa referência oculta fora da UI) | `:454-461`, salvar `:354` |
| 2 | "Consumo médio (km/L)" / "Consumo (km/kWh)" | "8,0" / "6,5" | idem | vazio se 0; **elétrico reabre com o consumo de combustão** (campo lê sempre `referenceConsumptionKmPerL`) | combustão: grava como digitado `≥0`; elétrico: grava em eficiência com piso 0,1 e preserva o de combustão | `:462-469,157-159,330-340` |
| — | Aviso sob a linha: combustível/km =0 → **"Preencha preço e consumo para o combustível entrar no cálculo."** `labelSmall` âmbar; senão **"Combustível: R$ X,XX/km"** `TextMuted` | | | | recalcula ao digitar | `:471-483` |
| 3 | "Manutenção (R$/km)" | "0,00" | Decimal | vazio; se vazio no perfil, deriva de manutenção mensal ÷ km mensal (se km≥100) | `≥0`; salvar zera manutenção mensal detalhada | `:488-495,160-169,347,359` |
| 4 | "Pneus, desgaste e depreciação (R$/km)" | "0,00" | Decimal | vazio; soma pneus+depreciação salvos ou deriva de pneus/ano | `≥0`; salvar grava tudo em pneus/km e zera depreciação e pneus/ano | `:496-503,170-180,352-353,360` |
| — | Ajuda **"Esses valores são custos variáveis por quilômetro rodado."** `labelSmall` `TextMuted` | | | | | `:505-509` |
| 5 | "Outros custos variáveis (R$/km)" (largura total) | "0,00" | Decimal | vazio se 0 (padrão config 0) | clamp **0–10** | `:513-520,181-183,286` |
| 6 | "Custos fixos mensais (R$)" | "0,00" | Decimal | vazio; soma financiamento + (seguro+IPVA)/12, ou fixo diário×dias legado | `≥0`; salvar grava em financiamento, zera seguro/IPVA e deriva diário = mensal÷dias | `:522-529,184-191,346,355-357` |
| 7 | "Dias trabalhados/mês" | "26" | **Number, só dígitos, máx. 2** | config, padrão **26**, exibido clamp 1–31 | clamp **1–31**; vazio/inválido→26 no cálculo | `:530-538,192-194,245` |
| 8 | "Horas trabalhadas por dia" (largura total) | "8" | Number, só dígitos, máx. 2 | config, padrão **8**, clamp 1–24 | clamp **1–24**; vazio→8 | `:540-548,195-197,246` |
| — | Linha calculada **"Custo fixo: R$ X,XX/hora • R$ Y,YY/dia"** `labelSmall` `TextMuted` | | | | | `:549-553` |
| 9 | "Modelo" (peso 1,3) | "Ex.: Onix" | **Text**, sem filtro | modelo salvo ou vazio | trim ao salvar; sem limite | `:558-566,342` |
| 10 | "Placa" | "ABC1D23" | Text, **máx. 8 caracteres, força maiúsculas ao digitar** | placa salva ou vazio | trim + maiúsculas; sem validar formato | `:567-575,343` |
| 11 | "Odômetro (km)" | "0" | Decimal (1 casa na exibição) | vazio se 0 | 0/vazio **mantém o odômetro anterior** (não corrige para baixo/zero) | `:578-585,145-147,349`; VM `AppSectionsViewModel.kt:1355` |
| 12 | "Tanque (L)" / elétrico "Bateria (kWh)" | "50" / "60" | Decimal (1 casa) | tanque salvo ou **50**; bateria salva ou **60** (piso 1 na exibição) | piso **1**; o outro valor (bateria/tanque) é regravado como está no rascunho | `:586-599,148-153,344,350` |
| — | Ajuda **"Esses dados não entram na nota; servem para custos e histórico."** | | | | | `:601-605` |

Efeitos colaterais do salvar (`persist()`, `:328-364`): grava veículo
inteiro de uma vez (apagando detalhamento antigo conforme tabela), recalcula
km mensal como `dias × horas × 30` (piso 100) e grava a config de avaliação
das 3 abas juntas. Sem diálogo de confirmação.

#### 5.3 Aba Critérios

Seções: **FAIXAS DE VALOR BRUTO POR KM** → **METAS E SEGURANÇA** → **TEMPO
ESTIMADO** (`:609-740`). Ajuda das faixas `labelSmall` `TextMuted`:
**"Abaixo do mínimo = RUIM • entre mínimo e bom = MÉDIA • entre bom e ideal
= BOA • ideal ou mais = ÓTIMA."** (`:611-615` — texto desatualizado: o nome
atual é "Excelente" e faltam Péssima/Extraordinária, que são fixas e não
aparecem: 1,30 e 3,50, `RideEvaluationEngine.kt:250-251`).

| Rótulo exato | Largura | Placeholder | Inicial/padrão | Trava ao salvar (silenciosa) | Fonte |
|---|---|---|---|---|---|
| "Valor mínimo por km (R$/km)" testTag `evaluation_min_per_km` | total | "2,20" | 2,20 | clamp **0,5–20** | `:616-623,262` |
| "Valor bom por km (R$/km)" `evaluation_good_per_km` | total | "2,50" | 2,50 | `max(bom, mínimo)` clamp 0,5–30 | `:624-631,263` |
| "Valor ideal por km (R$/km)" `evaluation_ideal_per_km` | total | "3,00" | 3,00 | `max(ideal, bom)` clamp 0,5–50 | `:632-639,264` |
| Aviso condicional **"Ajuste as faixas em ordem crescente: mínimo < bom < ideal."** `labelSmall` âmbar (aparece também com valores iguais, pois a trava iguala) | | | | | `:640-646` |
| "Ganho mínimo por hora (R$)" `evaluation_min_per_hour` | metade | "40" | 40 (0 casas; filtro só dígitos) | clamp **1–500** | `:651-659,265` |
| "Lucro mínimo/corrida (R$)" `evaluation_min_profit` | metade | "5,00" | 5,00 | clamp 0–200 | `:660-667,269` |
| "Tempo máx. embarque (min)" `evaluation_max_pickup_minutes` | metade | "10" | 10; Number só dígitos máx. 2 | clamp **1–60**; inválido→10 | `:670-678,271` |
| "Distância máx. embarque (km)" `evaluation_max_pickup_km` | metade | "3,0" | 3,0 (1 casa; campo legado do robô) | clamp 0,1–30 | `:679-687,270` |
| "Margem desejada (%)" `evaluation_margin` | metade | "30" | 30 (0 casas, só dígitos) | clamp **1–90** | `:690-698,266` |
| "Valor mínimo da oferta (R$)" `evaluation_min_fare` | metade | "10,00" | 10,00 (legado) | clamp 0–200 | `:699-706,268` |
| "Taxa da plataforma (%) — deixe 0 se o valor lido já é o repasse" `evaluation_platform_fee` | total | "0" | vazio se 0 (padrão 0; 1 casa) | clamp **0–30** | `:708-716,272` — no código, `evalInput(0)= ""`, então o placeholder "0" é o que se vê |
| Ajuda **"Ganho por hora, lucro mínimo e margem são líquidos: já descontam combustível, desgaste e custos fixos."** | | | | | `:717-721` |
| "Velocidade média para estimar o tempo (km/h)" `evaluation_estimated_speed` | total | "30" | 30 (0 casas, só dígitos) | clamp **10–80** (0 não desliga aqui, apesar do comentário do domínio) | `:725-733,272` |
| Ajuda **"O tempo total é calculado por distância ÷ velocidade, igual para todas as plataformas. O tempo do card não entra na conta."** | | | | | `:734-738` |

Todos Decimal (exceto minutos) com filtro dígitos+`,`+`.`; vazio vira 0 no
parse e depois o clamp da tabela (ex.: mínimo vazio salva 0,50). TestTags
dos demais campos da aba Custos: `evaluation_fuel_price`,
`evaluation_consumption`, `evaluation_maintenance`, `evaluation_tires`,
`evaluation_other_variable`, `evaluation_fixed_monthly`,
`evaluation_work_days`, `evaluation_hours_day`, `evaluation_vehicle_model`,
`evaluation_vehicle_plate`, `evaluation_vehicle_odometer`,
`evaluation_vehicle_tank` (`:459-598`).

#### 5.4 Aba Preferências

Seções: **CRITÉRIOS ATIVOS** → **EXIBIÇÃO DE LUCRO** → **PRÉVIA DE
CLASSIFICAÇÃO** → **RESTAURAR** (`:742-868`).

| Item | Medida/estado | Padrão | Fonte |
|---|---|---|---|
| `CostToggleRow` "Considerar combustível" testTag `evaluation_toggle_fuel` | §0.4 | ligado | `:744-749`; `RideEvaluationEngine.kt:243` |
| `CostToggleRow` "Considerar manutenção e desgaste" `evaluation_toggle_maintenance` | idem | ligado | `:750-755,244` |
| `CostToggleRow` "Considerar custos fixos" `evaluation_toggle_fixed` | idem | ligado | `:756-761,245` |
| Ajuda **"A trava de prejuízo é sempre aplicada: uma corrida com lucro negativo nunca será BOA ou ÓTIMA."** `labelSmall` `TextMuted` | | | `:762-766` |
| `CostToggleRow` "Rebaixar embarque acima do limite" `evaluation_toggle_pickup` | idem | ligado | `:767-772,276` |
| Seletor de lucro: 2 `Surface` `weight(1f)` altura **44dp** raio **10dp**, `spacedBy 8dp`; selecionado fundo/borda amarelos, texto `MidnightBg`; não selecionado fundo `MidnightBg`, borda `BorderNavy`, texto `TextSecondary`; dentro, `TextButton` centrado com **"Percentual"/"Valor líquido"** `labelMedium` Bold 1 linha sem quebra; testTags `evaluation_profit_percentage/net_value` | escolha única, rascunho | **Valor líquido** | `:775-802`; `RideEvaluationEngine.kt:38-41,241` |
| Prévia: ajuda **"Simula uma oferta com os valores atuais. O resultado usa o mesmo motor do robô."**; campos "Valor (R$)" `evaluation_preview_fare`, "Embarque (km)" `evaluation_preview_pickup` (linha de 2), "Viagem (km)" `evaluation_preview_trip` + coluna "Tempo estimado" `labelSmall` `TextMuted` / valor `bodyMedium` branco **"~N min (V km/h)"** | campos Decimal como §5.1; **não salvam**; valores clampados só no cálculo: valor 0–5000, embarque 0–100, viagem 0–500 | 22,00 / 1,2 / 6,0 | `:804-851,241-243,296-326` |
| `PreviewResultCard` testTag `evaluation_preview_result` | `Surface` raio **14dp**, fundo `MidnightBg`, borda 1dp cor da nota a 55%; coluna padding 12dp `spacedBy 6dp`: linha `SpaceBetween` com **"<NOTA> • <score>/100"** `titleMedium` ExtraBold na cor da nota e qualidade **"Completa/Estimada/Incompleta"** (nome do enum capitalizado) `labelSmall` `TextMuted`; linha `labelSmall` `TextSecondary` **"R$ X,XX/km bruto • R$ Y,YY/h líquido • lucro R$ Z,ZZ"**; motivo `bodySmall` na cor da nota. Cores: Extraordinária `#22D3EE`, Excelente/Boa verde, Média âmbar, Ruim/Péssima vermelho | recalcula ao digitar, com o rascunho inteiro (inclusive custos) | `:1013-1060` |
| Restaurar: ajuda **"Restaura apenas critérios e preferências de avaliação. Os custos do veículo não são alterados."**; `TextButton` testTag `evaluation_restore_defaults`, ícone `Restore` âmbar largura 18dp + espaço 8dp + **"Restaurar padrões"** âmbar Bold | abre diálogo §5.5 | — | `:853-867` |

#### 5.5 Diálogo "Restaurar padrões?" (Custos)

`AlertDialog` fundo `CardNavy` (`SettingsCostsAndEvaluationPage.kt:875-918`):
título **"Restaurar padrões?"** branco (estilo não definido no código
(padrão Material3)); texto **"Os critérios e preferências voltam ao padrão.
Os custos do veículo continuam como estão."** `TextSecondary`; confirmar
`Button` amarelo/`MidnightBg` **"Restaurar"** Bold; dispensar `TextButton`
**"Cancelar"** `TextSecondary`; tocar fora/voltar dispensa sem efeito.
Confirmar só troca o **rascunho** de critérios/preferências para os padrões
de `RideEvaluationConfig()` (faixas, hora, embarque, lucro, margem, oferta,
taxa, 4 chaves e exibição de lucro — `:889-905`); **não** restaura dias,
horas, outros variáveis nem velocidade estimada, e só grava se o motorista
tocar "Salvar Alterações" depois.

### 6. Tela cheia "Metas e ritmo" → "Metas & Ritmo"

Composable `SettingsGoalsPage` (`SettingsGoalsPage.kt:73-352`), via
`selectedPage=METAS` (`SettingsScreen.kt:293-300`). `Scaffold` fundo
`MidnightBg`, insets `safeDrawing`; `TopAppBar` fundo `MidnightBg`, seta
testTag `settings_goals_back`, título **"Metas & Ritmo"** `headlineSmall`
ExtraBold branco (`SettingsGoalsPage.kt:112-136`); rodapé `Surface` com
`Button` largura total, `navigationBarsPadding`, padding 16/10dp, altura
**52dp**, raio **14dp**, amarelo/`MidnightBg`, testTag
`settings_save_goals_button`, texto **"Salvar Metas & Ritmo"** `labelLarge`
ExtraBold 1 linha sem quebra, **sem ícone** (`:137-176`). Salvar não volta
de tela. Corpo rolável padding 16/12dp `spacedBy 12dp` (`:177-185`):

| # | Componente | Medida/texto | Comportamento |
|---|---|---|---|
| 1 | Cartão `Surface` raio **16dp** fundo `CardNavy` borda 1dp `BorderNavy`; coluna padding 16dp `spacedBy 10dp` (`:186-194`) | Linha: ícone `Flag` amarelo (sem tamanho explícito) + espaço 8dp + coluna **"META FINANCEIRA"** `labelSmall` Bold tracking 1,1sp `TextMuted` / **"Defina o alvo financeiro para calcular o ritmo diário"** `bodySmall` `TextSecondary` (`:195-213`) | — |
| 2 | Linha `spacedBy 8dp` com 2 `GoalMoneyField` `weight(1f)`: **"Meta diária (R$)"** testTag `settings_goal_daily` e **"Meta mensal (R$)"** `settings_goal_monthly` (`:215-230`) | `OutlinedTextField` `singleLine`, raio **12dp**, cores `rodaFieldColors()`, prefixo **"R$ "** dentro do campo, teclado Decimal, sem placeholder (`:354-373`) | Digitar filtra dígitos+`,`+`.` e **reescreve o outro campo** (diária×dias ↔ mensal÷dias, formatado 2 casas com vírgula) a cada tecla, se parseável e >0 (`:94-108`). Padrões: diária **200,00**, mensal **5.200,00** exibida "5200,00" sem milhar (`RideEvaluationEngine.kt:277-278`; formatação `:395-396`) |
| 3 | Caixa somente-leitura testTag `settings_goal_days`: `Surface` raio **12dp** fundo `MidnightBg` borda 1dp; linha padding 12/10dp centrada: coluna `weight(1f)` **"Dias trabalhados / mês"** `labelSmall` `TextMuted` / **"<N> dias"** `titleSmall` Bold branco; à direita **"Ajuste em Custos e Avaliação"** `labelSmall` `TextMuted` (`:232-262`) | N = config clamp 1–31 (padrão 26) | Não tocável, sem seta; editar dias só em Custos |
| 4 | Caixa verde: `Surface` raio **12dp**, fundo verde a 12%, borda 1dp verde a 35%; linha padding 12/10dp: ícone `TrendingUp` verde + espaço 8dp + **"Base calculada: R$ X,XX/dia útil"** — na verdade sem "R$": texto é `"Base calculada: <valor>/dia útil"` com valor "200,00" (`formatMoney` não põe moeda), `labelMedium` Bold verde (`:264-281`) | recalcula ao digitar | — |
| 5 | Segundo cartão igual ao #1 (`:285-293`): título **"RITMO & DILUIÇÃO"** `labelSmall` Bold tracking 1,1sp `TextMuted` | | |
| 6 | Linha `SpaceBetween` centrada: coluna `weight(1f)` **"Diluição automática de metas"** `titleSmall` Bold branco / **"Redistribui saldo ou déficit nos próximos dias"** `labelSmall` `TextMuted`; `Switch` testTag `settings_goal_carryover`, ligado thumb `MidnightBg`/trilha amarela, desligado thumb `TextMuted`/trilha `BorderNavy` (`:302-330`) | padrão **ligado** (`RideEvaluationEngine.kt:280`) | rascunho até salvar |
| 7 | Caixa-resumo: `Surface` raio **12dp** fundo `MidnightBg` borda 1dp; linha padding 12dp `spacedBy 12dp` com 3 colunas `weight(1f)`: **"Meta mensal" / valor**, **"Dias ativos" / "<N> dias"**, **"Base de saída" / "<valor>/dia"**; rótulo `labelSmall` `TextMuted` 1 linha, valor `labelMedium` Bold branco 1 linha sem quebra (`:332-347,375-387`) | valores do rascunho | — |

Parse/validação (`:392-393`): `parseMoney` troca `.`→`,` e depois `,`→`.`,
ou seja **"5.200,00" vira "5.200.00" e falha** (retorna nulo) sem aviso;
"5200,00" e "5200.00" funcionam. Salvar (`:140-155`): se diária parseável
>0, mensal = diária×dias (**diária sempre vence**); senão mensal digitada;
senão mantém a mensal salva. Grava mensal, dias (os da config), diluição e
repassa R$/km e R$/h atuais sem alterá-los; diária salva = mensal÷dias.
Feedback: snackbar "Metas diária, mensal e de diluição salvas." ou, se
mensal resolvida ≤0 (só via config zerada), "Informe uma meta mensal maior
que zero." (`AppSectionsViewModel.kt:624-649`). Sem erro visual de campo,
sem trava máxima de valor.


### 7. Tela cheia "Cartão da corrida"

Composable `CardSettingsScreen` (`CardSettingsScreen.kt:153-330`), via
`selectedPage=OVERLAY` (`SettingsScreen.kt:283-291`). `Scaffold` fundo
`MidnightBg`, insets `safeDrawing`, **sem rodapé**; `TopAppBar` fundo
`MidnightBg`, seta testTag `card_settings_back`, título **"Cartão da
corrida"** `headlineSmall` ExtraBold branco 1 linha ellipsis
(`CardSettingsScreen.kt:186-216`). Corpo é coluna **não rolável** (`:217-222`):
prévia fixa, espaço 8dp, abas, espaço 8dp, conteúdo da aba (cada aba é
`LazyColumn` própria). **Tudo salva na hora** a cada toque/passo — não há
botão salvar; os estados `pending*` (`:177-182`) só guardam o último valor
do slider e nunca são lidos para gravar.

#### 7.1 Prévia fixa (sticky) e abas

`StickyPreviewSection` (`:335-462`): `Surface` raio **16dp**, fundo
`CardNavy`, borda 1dp `BorderNavy`, largura total com padding horizontal
externo 16dp, testTag `card_preview_sticky`; coluna padding 16dp
`spacedBy 6dp`. Ordem:

1. **"Ver prévia como:"** `labelMedium` Bold `TextSecondary`; linha
   `spacedBy 8dp` com 3 `FilterChip` `weight(1f)` altura **36dp** —
   **"Recusar"** (vermelho/Ruim), **"Atenção"** (âmbar/Média), **"Aceitar"**
   (verde/Excelente), testTags `card_preview_grade_recusar/atencao/aceitar`;
   selecionado fundo = cor do estado, texto `MidnightBg` ExtraBold; não
   selecionado fundo `MidnightBg`, texto na cor, Medium; `labelMedium`
   1 linha (`:362-402`). Padrão **Aceitar** (`:166`); só muda a prévia, não
   salva.
2. `SemaphoreOverlayCard` real (Uber, embarque 0,9 km, 14 min, origem
   "Av. Brasil • Centro", destino "Rua Paraná • <bairro>", sem animação de
   contagem) com dados fixos por estado: Recusar valor R$ 9,45/score 30/
   destino "Distante"; Atenção R$ 12,90/55/"Bairro Industrial"; Aceitar
   R$ 20,80/88/"Jardim América" (`:404-425,1400-1574`). O cartão respeita
   modelo/opacidade/métricas atuais da config; opacidade aplicada clamp
   65–100% (`ui/components/SemaphoreOverlayCard.kt:185`). Dimensões internas
   variam por modelo (ex.: largura 250dp num dos modelos,
   `SemaphoreOverlayCard.kt:471`; raio 22dp, `:346,472,626`) — é o cartão do
   overlay, não um controle de configuração.
3. Botão **"Testar na tela"**: largura total altura **48dp** raio **12dp**,
   testTag `card_test_overlay_button`; com permissão de sobreposição: fundo
   `#00C853`, ícone `Visibility` 20dp branco + espaço 8dp + texto
   `labelLarge` ExtraBold branco 1 linha; sem permissão: fundo `TextMuted`
   a 50%, ícone `VisibilityOff`, texto **"Permitir sobreposição para
   testar"** branco (`:427-459`). Toque: com permissão mostra o cartão de
   exemplo sobre outros apps (`showPreviewSample`); sem, abre a tela de
   overlay do Android (`:229-235`).

Abas próprias (não é `SettingsTabStrip`): `TabRowSection` (`:467-526`) —
`Surface` raio **12dp**, fundo `CardNavy`, borda 1dp, padding horizontal
externo 16dp, testTag `card_tab_row`; linha padding 4/4dp `SpaceEvenly`;
cada aba `weight(1f)` altura **52dp** raio **10dp** clicável, testTags
`card_tab_aparência/posição/comportamento` (com acento, do nome do enum
`:138-142`); coluna centrada com ícone **16dp** + rótulo `labelSmall`:
**Aparência** (`Layers`), **Posição** (`LocationOn`), **Comportamento**
(`Tune`); selecionada tinta amarela ExtraBold, senão `TextMuted` Medium,
animação spring (damping 0,8, stiffness 200). **Sem fundo de seleção** —
só a cor do ícone/texto muda. Aba inicial Aparência (`:163`).

Conteúdo de cada aba: `LazyColumn` largura/altura totais, padding 16
horiz./8 vert., fundo `MidnightBg`, padding inferior de conteúdo 24dp,
`spacedBy 6dp` (`:543-550,880-887,1251-1258`). Título de seção
`CardSectionTitle` (`:672-684`): `labelSmall` Bold tracking 0,8sp
`TextSecondary`, padding início 2dp/fundo 4dp.

#### 7.2 Aba Aparência

Ordem: **MODELO DO CARTÃO** → grade de modelos → **APARÊNCIA** → sliders →
**O QUE MOSTRAR NO CARTÃO** → 4 chaves → **EXIBIÇÃO DO LUCRO** → chips →
**RESTAURAR** → botão (`:551-668`).

| Item | Medida/estado | Faixa/passo/padrão | Fonte |
|---|---|---|---|
| Grade de modelos `CardModelSelector` | coluna `spacedBy 8dp`, linhas de 2 (`chunked(2)`), `spacedBy 8dp`; cada modelo `Surface` `weight(1f)` altura mínima **48dp** raio **12dp**, clicável, testTag `card_model_<enum minúsculo>`; selecionado fundo `BorderNavy` (#1E293B), borda **1,5dp** amarela, nome amarelo ExtraBold, subtítulo amarelo a 80%; não selecionado fundo `MidnightBg`, borda 1,5dp `BorderNavy`, nome branco SemiBold, subtítulo `TextMuted`; nome `labelMedium` 1 linha ellipsis centrado, subtítulo `labelSmall` até 2 linhas ellipsis centrado. Sem padding interno explícito no conteúdo | 6 modelos (abaixo); padrão **Vertical** | `:688-748`; enum `RideEvaluationEngine.kt:43-78,216` |
| Modelos (nome curto / subtítulo exato) | Compacto "Minimalista e rápido: anel brilhante, valor e lucro"; Completo "Score /100, retorno, métricas e origem → destino"; Premium "Destaque dourado com anel de rentabilidade 0–100"; Vertical "Economiza largura na tela com métricas e destino"; Inteligente "Com alertas de demanda/risco e decisão rápida"; Minimalista "Linha única limpa sem poluição visual" (nomes completos "1. Compacto Animado" etc. não aparecem nesta tela) | toque salva na hora | `RideEvaluationEngine.kt:48-77` |
| Slider "Opacidade" testTag `card_opacity_slider` | `CardSlider` (abaixo) | **65–100%, passo 5**, padrão **94%** (valor fora da grade é exibido como está; primeiro arrasto encaixa no passo) | `:564-579`; `RideEvaluationEngine.kt:217` |
| Slider "Tamanho" `card_size_slider` | idem | **40–110%, passo 5**, padrão **100%** | `:580-595,220` |
| Chaves `CardToggleRow` | linha largura total `SpaceBetween` centrada, título `bodyMedium` branco `weight(1f)`, `Switch` ligado thumb **branco**/trilha `#00C853` (difere das outras telas); testTag na linha inteira, mas só o switch é tocável (`:804-832`) | "Ganho por km (R$/km)" `card_toggle_per_km` ligado; "Ganho por hora (R$/h)" `card_toggle_per_hour` ligado; "Lucro líquido" `card_toggle_profit` ligado; "Ganho por minuto (R$/min)" `card_toggle_per_minute` **desligado** | `:599-630`; `RideEvaluationEngine.kt:224-227` |
| Chips de lucro `CardChipGroup` | `FlowRow` `spacedBy 8/8dp`, `FilterChip` **"Percentual"/"Valor líquido"** `labelSmall`, testTags `card_profit_display_0/1`; selecionado fundo amarelo/texto `MidnightBg`, demais fundo `MidnightBg`/texto `TextSecondary` (`:836-863`) | padrão **Valor líquido**; duplicado de Custos>Preferências (mesmo campo) | `:634-643` |
| Botão "Restaurar padrão" | `OutlinedButton` largura total altura **44dp** raio **10dp** borda 1dp `BorderNavy`, testTag `card_restore_defaults`; ícone `Restore` 18dp amarelo + espaço 8dp + texto amarelo Bold 1 linha, centrados (`:647-667`) | abre diálogo §7.5 | |

`CardSlider` (`:751-801`): coluna largura total; linha `SpaceBetween`
centrada com rótulo `bodyMedium` branco `weight(1f)` e valor
`"<N><unidade>"` `titleMedium` ExtraBold amarelo; `Slider` largura total
com `steps=(max-min)/passo`, thumb e trilha ativa amarelos, trilha inativa
`BorderNavy` a 50%; altura do slider não definido no código (padrão
Material3). Cada passo do arrasto já grava (sem debounce efetivo).

#### 7.3 Aba Posição

Ordem: **PRESETS RÁPIDOS** → chips → **ARRASTAR NA TELA** → miniatura →
ajuste fino recolhível (`:888-938`). Posição padrão X=50%, Y=14%
(`RideEvaluationEngine.kt:218-219`). Tudo salva na hora.

| Item | Medida/estado | Valores | Fonte |
|---|---|---|---|
| Chips de preset `CardPresetChips` | `FlowRow` `spacedBy 6/6dp`, `FilterChip` `labelSmall`, selecionado amarelo/`MidnightBg`, demais `MidnightBg`/`TextSecondary`, testTag `card_preset_<rótulo minúsculo com _>`; "ativo" se X e Y a ≤3 pontos do preset | **Topo** (50,12), **Centro** (50,44), **Acima Aceitar** (50,68), **Sup. Dir.** (96,12), **Inf. Dir.** (96,78) | `:943-977` |
| Miniatura `CardDragArea` | `Surface` raio **14dp** fundo `MidnightBg` borda 1dp, testTag `card_drag_area_container`; área `BoxWithConstraints` largura total, **proporção 0,714** (largura/altura), clip 12dp, fundo `MidnightBg`, testTag `card_drag_area`; barra decorativa superior altura 4dp raio 50 `BorderNavy` a 50% e caixa inferior raio 6dp fundo `BorderNavy` a 30%/borda a 60% com texto **"Área do botão Aceitar"** `labelSmall` forçado a **7sp** `TextMuted`, padding vertical 4dp, coluna interna padding 6dp `SpaceBetween` | marcador do cartão: largura/altura = fração do modelo × escala (Inteligente 0,56×0,14; Compacto 0,72×0,14; demais 0,80×0,22 da miniatura), raio **6dp**, fundo amarelo a 16%, borda **1,2dp** amarela; dentro, nome curto do modelo `labelSmall` ExtraBold amarelo **8sp** e **"X:<x>% Y:<y>%"** branco **7sp**, centrados, padding 1dp. **Bug de medida**: tamanho do marcador usa `markerWPx.dp` (pixels tratados como dp, `:1107`), então o marcador visual não corresponde à fração calculada em telas de densidade ≠1 | `:981-1136` |
| Gestos da miniatura | toque posiciona pelo ponto tocado; arrasto move por delta a partir da posição atual; ambos clamp **0–100%** em X/Y e gravam a cada movimento | sem passo (1% = resolução do arredondamento) | `:1010-1019,1039-1062` |
| Ajuste fino recolhível `CardCollapsibleSection` | linha clicável largura total padding vertical 8dp `SpaceBetween`: título **"Ajuste fino (X / Y %)"** `labelSmall` Bold `TextSecondary` + ícone `Add`/`Remove` **20dp** amarelo; conteúdo animado (`AnimatedVisibility`) coluna padding topo 8dp/fundo 4dp `spacedBy 8dp` | começa **fechado** (`showFineAdjustment=false`, `:172`) | `:910-937,1139-1177` |
| Steppers `CardStepper` ×2 | linha `SpaceBetween` centrada: rótulo `bodyMedium` branco `weight(1f)`; grupo `spacedBy 4dp`: `IconButton` **32dp** `Remove` descrição "Diminuir", valor `"<N>%"` `titleMedium` ExtraBold amarelo largura **52dp** centrado, `IconButton` 32dp `Add` "Aumentar"; ícone amarelo se pode mover, `TextMuted` no limite (botão continua clicável, só não faz nada) | **"Horizontal (X)"** e **"Vertical (Y)"**, **0–100%, passo 5** (sem clamp no stepper: só move se `value>min`/`<max`, somando 5 — ex.: preset 96% + um toque grava 101%) | `:917-935,1180-1233` |

#### 7.4 Aba Comportamento

Ordem: **DURAÇÃO DO CARTÃO** → slider → **MODO DE REGISTRO** → 2 cartões →
**FEEDBACK** → chave vibrar → chave horário silencioso → (se ligado) 2
sliders de hora (`:1259-1358`). Sem título de seção para o horário
silencioso.

| Item | Medida/estado | Faixa/passo/padrão | Fonte |
|---|---|---|---|
| Slider "Tempo na tela" `card_duration_slider` | `CardSlider` (§7.2) | **5–60s, passo 5**, padrão **25s** | `:1261-1276`; `RideEvaluationEngine.kt:215` |
| Cartões de registro `RegistrationModeChip` em linha `spacedBy 8dp`, `weight(1f)` cada | `Surface` altura **48dp** raio **10dp** clicável; selecionado fundo `BorderNavy`/borda **1,2dp** amarela, senão fundo `MidnightBg`/borda `BorderNavy`; linha padding horizontal 10dp `spacedBy 8dp` centrada: ícone 16dp amarelo, coluna título `labelMedium` Bold branco 1 linha + subtítulo `labelSmall` `TextMuted` 1 linha (pode truncar sem ellipsis explícito) | **"Auto-registrar" / "Ao aceitar a corrida"** ícone `Bolt`, testTag `card_mode_auto` (padrão); **"Por toque" / "Toque no cartão para registrar"** ícone `DragIndicator`, `card_mode_tap` | `:1280-1302,1362-1396`; `RideEvaluationEngine.kt:240` |
| Chave "Vibrar ao aparecer" `card_toggle_vibrate` | `CardToggleRow` (§7.2) | padrão ligado | `:1306-1313,229` |
| Chave "Horário silencioso" `card_toggle_quiet_hours` | idem; ligar revela os sliders com `AnimatedVisibility` | padrão ligado | `:1316-1323,286` |
| Slider "Início do silêncio" `card_quiet_start_slider` | `CardSlider`, unidade "h" | **0–23h, passo 1**, padrão **22h** | `:1327-1340,287` |
| Slider "Fim do silêncio" `card_quiet_end_slider` | idem | **0–23h, passo 1**, padrão **7h** | `:1341-1354,288` |

Sem texto explicando que o silêncio afeta só a notificação, sem seletor de
minutos, sem validação início≠fim.

#### 7.5 Diálogo "Restaurar padrão" (Cartão)

`AlertDialog` fundo `NightNavy #0F172A` (`CardSettingsScreen.kt:291-329`):
título **"Restaurar padrão"** branco; texto `bodyMedium` `TextSecondary`
**"Isso vai voltar o modelo, opacidade, tamanho, métricas e exibição do
lucro para os valores de fábrica. Sua posição e comportamentos (duração,
vibração, silêncio) não mudam."**; confirmar `Button` amarelo/`MidnightBg`
**"Confirmar"** Bold; dispensar `TextButton` **"Cancelar"** `TextMuted`;
fora/voltar dispensa. Confirmar grava na hora: modelo **Premium**,
opacidade **85%**, tamanho **75%**, métricas km/hora/lucro ligadas, minuto
desligado, lucro **Valor líquido** (`:306-315`) — **diferente do padrão de
fábrica** (Vertical/94%/100%). Posição, duração, registro, vibração e
silêncio não mudam.

### 8. Página embutida "Permissões do aparelho" (`SettingsPage.PERMISSIONS`)

Ramo `PERMISSIONS` (`SettingsScreen.kt:1232-1315`): um `RodaNorteCard`
testTag `settings_permissions_card` sob busca+cartões+cabeçalho. Cabeçalho:
ícone `Shield` verde se tudo ok senão amarelo (sem tamanho explícito),
espaço 8dp, título **"Permissões do Semáforo & Robô"** `titleSmall` Bold
branco, subtítulo `labelSmall` `TextMuted` **"<N> de 5 ativas • Pronto"** ou
**"<N> de 5 ativas • Toque em Ativar"** (`:1242-1261`); espaço 12dp; linhas
na ordem abaixo. Estado relido ao abrir, ao voltar de tela externa
(`ON_RESUME`) e após diálogos de permissão (`:175-195`).

Linha `PermissionStatusRow` (`:1396-1427`): linha largura total padding
vertical 4dp `SpaceBetween` centrada; esquerda `weight(1f)`: ícone **18dp**
`CheckCircle` verde (concedida) ou `Warning` âmbar (pendente), espaço 8dp,
texto `bodySmall` **"<rótulo>: OK"** branco ou **"<rótulo>: Pendente"**
`TextSecondary`; direita: só se pendente, `TextButton` com ação
`labelMedium` amarela (padding não definido no código (padrão Material3)).
Concedida não tem botão (não dá para revogar daqui).

| # | Rótulo exato | Botão (se pendente) | Destino/efeito do toque | Como o estado é medido |
|---|---|---|---|---|
| 1 | "Localização GPS (km automático)" | "Permitir" | Diálogo do Android pedindo `ACCESS_FINE_LOCATION` + `ACCESS_COARSE_LOCATION` (`SettingsScreen.kt:1263-1275`) | fina **ou** aproximada concedida (`service/SystemPermissionsHelper.kt:38-47`) |
| 1b | `CostToggleRow` **"Gravar distância por GPS"** (logo abaixo, sem testTag) | switch amarelo (§0.4) | Salva na hora `useGpsJourneyTracking`, padrão ligado (`:1276-1282`; `RideEvaluationEngine.kt:281`); funciona mesmo sem permissão de localização | — |
| 2 | "Overlay (sobrepor outros apps)" | "Ativar" | `ACTION_MANAGE_OVERLAY_PERMISSION` do pacote (`:1283-1288`; `SystemPermissionsHelper.kt:82-88`) | `Settings.canDrawOverlays` (`:49`) |
| 3 | "Background / Notificações" | "Ativar" | Android 13+: diálogo `POST_NOTIFICATIONS`; antes: tela de notificações do app (`:1289-1300`; `SystemPermissionsHelper.kt:107-119`) | permissão (13+) **e** notificações habilitadas (`:51-59`) |
| 4 | "Bateria (Otimização desativada)" | "Liberar" | `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, com fallback para a lista (`:1301-1306`; `SystemPermissionsHelper.kt:96-105`) | `isIgnoringBatteryOptimizations` (`:61-62`) |
| 5 | "Acessibilidade (leitura & aceite)" | "Configurar" | `ACTION_ACCESSIBILITY_SETTINGS` geral (`:1307-1312`; `SystemPermissionsHelper.kt:90-94`) | serviço do app na lista de acessibilidade habilitada (`:64-71`) |

### 9. Páginas embutidas "Licença e conexão" e "Atualizações do app"

#### 9.1 Licença e conexão (`SettingsPage.LICENSE`, `SettingsScreen.kt:1317-1382`)

Ordem: (condicional) cartão de assinatura; linha de 2 botões. **Nenhum
campo** de servidor, chave ou URL, apesar do nome e do subtítulo na lista.

- Cartão só se `driver.subscriptionStatus != null`: `Surface` raio **18dp**,
  fundo `ProfitGreenContainer` a 45%, borda 1dp verde a 65%; linha padding
  14dp `SpaceBetween` centrada: esquerda `weight(1f)` ícone `CheckCircle`
  verde (sem tamanho explícito) + espaço 10dp + coluna **"Assinatura
  Ativa"** `titleSmall` Bold verde / **"Acesso completo ao RodaNorte Pro
  (<plano ou "Ativo">)"** `bodySmall` `TextSecondary`; direita selo
  `Surface` raio 50 fundo verde sólido, texto **"ATIVO"** `labelSmall`
  ExtraBold `MidnightBg` padding 10/4dp (`:1318-1352`). Sem assinatura, a
  página mostra só os botões, sem texto de estado.
- Linha `spacedBy 10dp` com 2 `OutlinedButton` `weight(1f)` altura **48dp**
  raio **14dp** borda 1dp `RodaPurpleBorder #1E40AF`: **"Meu Perfil"**
  testTag `settings_open_profile_button`, ícone `Person` 18dp amarelo +
  espaço 6dp + texto branco 1 linha ellipsis → empilha rota Profile (§10);
  **"Mural & Avisos"** `settings_open_mural_button`, ícone `Campaign` 18dp
  azul → empilha rota Mural (`:1354-1381`). Fundo do botão não definido no
  código (padrão Material3).

#### 9.2 Atualizações (`SettingsPage.UPDATES` → `AppUpdateSettingsCard`)

`RodaNorteCard` testTag `settings_update_card`
(`ui/sections/AppUpdateSettingsCard.kt:93-292`) sob busca+cartões+cabeçalho.
Verificação automática ao compor (`LaunchedEffect`, `:87-91`); estado de
permissão de instalar relido a cada `ON_RESUME` (`:68-74`). Ordem:

1. Linha centrada: ícone `SystemUpdate` amarelo (sem tamanho explícito) +
   espaço 10dp + coluna **"Atualizações do App"** `titleMedium` branco /
   **"Versão instalada: v<versionName> (<versionCode>)"** `bodySmall`
   `TextMuted` (`:94-116`) — na 455: "Versão instalada: v3.7.31 (455)"
   (dev: nome com `-dev`).
2. Espaço 12dp; área de estado (um de quatro):
   - verificando: `CircularProgressIndicator` **16dp** amarelo, traço 2dp +
     espaço 10dp + **"Verificando atualização..."** `TextSecondary` (estilo
     não definido no código (padrão Material3)) (`:120-131`);
   - atualizado: **"Você está na versão mais recente. ✅"** verde
     `bodyMedium` (`:133-139`);
   - erro: mensagem do gerenciador em vermelho `bodyMedium` (`:141-147`);
   - disponível: **"Nova versão v<versão> disponível"** amarelo
     `titleSmall`; se houver changelog, espaço 4dp + changelog `bodySmall`
     `TextSecondary`; espaço 4dp + **"Tamanho: X.X MB"** (ou "tamanho
     desconhecido"; formato US com ponto) + **" · atualização obrigatória"**
     se forçada, `bodySmall` `TextMuted` (`:149-170,295-299`). Durante
     download: espaço 12dp, `LinearProgressIndicator` largura total amarelo
     sobre `MidnightBg` (altura não definido no código (padrão Material3)),
     espaço 6dp, **"Baixando... N%"** `bodySmall` `TextSecondary`
     (`:172-186`).
3. (só se disponível) espaço 12dp e um botão largura total:
   - sem permissão de instalar: aviso âmbar `bodySmall` **"Permita
     \"Instalar apps desconhecidos\" para o RodaNorte concluir a
     atualização."** + espaço 8dp + `OutlinedButton` **"Abrir permissão de
     instalação"** branco (altura/raio não definido no código (padrão
     Material3)) → tela do Android (`:190-202`);
   - já baixado: `Button` altura **48dp** amarelo/`MidnightBg` **"Instalar
     atualização"** → instalador do Android; se faltar permissão, abre a
     permissão e mostra erro "Autorize a instalação e toque novamente em
     Instalar." (`:203-226`);
   - senão: `Button` 48dp amarelo **"Baixar e instalar"** (durante:
     **"Baixando..."**, desabilitado) → baixa com progresso e já chama o
     instalador ao concluir; falhas viram texto de erro abaixo (`:227-270`).
4. Erro de ação, se houver: espaço 8dp + texto vermelho `bodySmall`
   (`:274-277`) — textos possíveis: os dois acima, "APK baixado. Autorize a
   instalação e toque em Instalar atualização.", "Autorize a instalação e
   toque novamente em Baixar.", mensagem da falha de download/instalação ou
   "Falha ao baixar a atualização." (`:212-258`).
5. Espaço 4dp; linha alinhada à direita (`Arrangement.End`) com
   `TextButton` **"Verificar novamente"** amarelo, desabilitado enquanto
   verifica ou baixa; toque limpa erro/arquivo baixado e reverifica
   (`:279-291,76-85`).

Sem diálogo próprio: instalar usa o instalador do Android. Sem campo de
canal (dev/prod é do flavor), sem histórico de versões.


### 10. Perfil (rota `Profile`, alcançado por Licença e pela rail)

Composable `ProfileScreen` (`ProfileScreen.kt:61-268`). Somente leitura:
nenhum campo editável. `LazyColumn` testTag `profile_screen`, fundo
`MidnightBg`, padding 16/16/16/**96dp** (fundo), `spacedBy 16dp`
(`:73-80`). Ordem:

| # | Componente | Medida/texto | Ação |
|---|---|---|---|
| 1 | Cabeçalho centrado (`:81-125`) | Linha largura total: se houver volta (celular), `IconButton` testTag `profile_back_button` `ArrowBack` branco "Voltar" à esquerda e nome alinhado ao início; sem volta (tablet), centrado. Ícone `Person` amarelo (sem tamanho explícito) + espaço 8dp + nome `headlineMedium` (22sp ExtraBold Jakarta) branco — `driver.fullName` ou **"Motorista RodaNorte"**. Espaço 6dp; `StatusPill` com status em maiúsculas ou **"ATIVO"**, verde sobre `#0B2E24` | Seta→`popBackStack()` |
| 2 | Cartão de assinatura (sempre visível, mesmo sem assinatura) (`:127-149`) | `Surface` raio **18dp**, fundo verde-container a 45%, borda 1dp verde a 65%; coluna padding 14dp: linha ícone `CheckCircle` verde + espaço 8dp + **"Assinatura Ativa"** `titleSmall` Bold verde; espaço 4dp; **"Plano <plano> • Conta provisionada pelo Admin"** ou só **"Conta provisionada pelo Admin"**, `bodySmall` `TextSecondary` | — |
| 3 | `RodaNorteCard` de resumos (`:152-203`) | 5 linhas-link + 3 linhas-info, separadas por `HorizontalDivider` `BorderNavy` padding vertical 8dp (espessura não definido no código (padrão Material3)). Linha-link (`ProfileSectionLinkRow`, `:271-299`): clicável largura total padding vertical 4dp `SpaceBetween` centrada; barra de acento `Surface` **3×28dp** raio 4dp cor do item + espaço 10dp + coluna rótulo `labelSmall` `TextMuted` / resumo `bodyMedium` branco (sem limite de linhas); à direita **"›"** `titleLarge` (18sp) na cor do acento. Linha-info (`:302-310`): padding vertical 4dp `SpaceBetween`, rótulo `bodySmall` `TextMuted`, valor `bodySmall` SemiBold branco | ver linhas abaixo |
| 3a | **"MINHA CONTA"** acento azul `#3B82F6`, resumo `"<nome ou "Motorista"> • <cidade ou "Ji-Paraná - RO">"` | → Ajustes genérico (não abre página) |
| 3b | **"METAS & TRABALHO"** amarelo, resumo `"Mensal R$ X • Diária R$ Y (<dias>d)"` (moeda pt-BR) | → **Métricas** |
| 3c | **"RECURSOS ATIVOS"** verde, resumo `"Semáforo • GPS (ON/OFF) • Bairros (<N>)"` + `" • Robô"` se aceite ligado | → Ajustes genérico |
| 3d | **"VEÍCULO"** `#5D8BFF`, resumo `"<modelo> • <placa> • <propulsão>"` (partes vazias omitidas), ou "Configurar veículo", ou "Nenhum veículo configurado" | → Ajustes genérico (não abre Custos) |
| 3e | **"MURAL & AVISOS"** amarelo, resumo `"<N> comunicados oficiais"` | → rota Mural empilhada |
| 3f | Infos: **"Usuário"** `"@<username>"` (só "@" se vazio), **"E-mail"** e-mail ou vazio, **"Telefone"** telefone ou **"Não informado"** | — |
| 4 | `RodaNorteCard` segurança (`:205-219`) | Linha ícone `Security` azul + espaço 8dp + **"Segurança da Sessão"** `titleMedium` branco; espaço 8dp; texto `bodySmall` `TextSecondary` **"Tokens protegidos localmente por criptografia AES-256-GCM no armazenamento privado do app. Tráfego exclusivamente via HTTPS."** | — |
| 5 | Botão sair (`:221-235`) | `Button` largura total altura **52dp** raio **16dp** fundo `AlertRed`/texto branco, testTag `profile_logout_button`; ícone `Logout` (AutoMirrored, sem tamanho explícito) + espaço 8dp + **"Sair da conta"** `labelLarge` | Abre diálogo §10.1 |

#### 10.1 Diálogo "Encerrar Sessão"

`AlertDialog` fundo `NightNavy` (`ProfileScreen.kt:238-267`): título
**"Encerrar Sessão"** branco; texto `bodySmall` `TextSecondary` **"Deseja
sair da conta? Os tokens deste aparelho serão removidos."**; confirmar
`Button` amarelo/`MidnightBg` **"Sair"** → fecha e chama `signOut()`
(remove sessão; a casca volta ao login); dispensar `TextButton`
**"Cancelar"** `TextSecondary`; fora/voltar dispensa.

### 11. Segunda tela do robô — aba "Robô" (`RobotScreen`)

Composable `RobotScreen` (`RobotScreen.kt:123-304`), rota `Robot` da barra
inferior/rail. `Scaffold` fundo `MidnightBg` (insets não definidos:
não definido no código (padrão Material3)); `TopAppBar` fundo `MidnightBg`,
seta testTag `robot_back` → `popBackStack()`, título **"Robô e filtros de
corrida"** `headlineSmall` ExtraBold branco 1 linha ellipsis — mesmo título
da página de Ajustes (`:206-234`). Corpo `LazyColumn` padding 16/16/8/24dp
`spacedBy 12dp` (`:235-242`): cartão de status, abas, conteúdo da aba.
Barra inferior continua visível aqui (não é Ajustes). Rascunhos legados
idênticos aos de Ajustes são declarados (`:141-189`) mas **nunca exibidos**
nesta tela — código morto local.

#### 11.1 Cartão de status (`RobotStatusCard`, `RobotScreen.kt:307-485`)

Coluna `spacedBy 12dp` com dois cartões (ordem inversa à de Ajustes: robô
primeiro, captura depois):

1. Cartão principal: `Surface` raio **16dp**, fundo `CardNavy` (a 70% se
   desligado), borda 1dp verde a 65% se ligado senão `BorderNavy`; coluna
   padding 16dp `spacedBy 12dp`. Linha: selo **48×48dp** raio **12dp**
   fundo verde a 15% (ligado) ou `MidnightBg`, borda 1dp verde a 55% ou
   `BorderNavy`, ícone `SmartToy` **24dp** verde/`TextMuted` descrição
   "Robô"; espaço 12dp; coluna título **"Robô de Aceite Automático"**
   `titleMedium` branco e subtítulo `bodySmall` — ligado **"Ligado ·
   aceita sozinho as corridas que passam nas regras"** verde / desligado
   **"Desligado · apenas análise visual, você decide"** `TextMuted`
   (textos diferentes dos de Ajustes, §3.2); `Switch` testTag
   `robot_main_switch` trilha ligada verde, salva na hora
   (`:319-377`). Linha da bolha igual à de Ajustes, mas separador "·" no
   subtítulo **"Verde = ativo · Vermelho = travado · Segure 3s para
   ocultar"**, switch testTag `robot_bubble_switch` trilha amarela; ligar
   sem overlay abre configurações do Android (`:379-399,251-257`).
   Se travado: espaço 8dp + `RobotHardLockBanner` **dentro** do cartão
   (`:401-408`) — em Ajustes o banner é item separado acima dos cartões.
2. Cartão de captura: `Surface` raio **16dp** fundo `CardNavy` borda
   verde/vermelha como §3.1; coluna padding 16dp `spacedBy 10dp`; mesma
   linha título/pílula (ícone `Shield` **24dp** explícito, espaço 12dp,
   subtítulo com "·": **"Sempre ativa em segundo plano · Decisão ADM"**);
   espaço 10dp **além** do `spacedBy` (total 20dp); mesmos 3 contadores
   (`:413-485`).

Destravar (banner): `forceUnlock` + religa `autoAcceptEnabled` + snackbar
"Bot destravado e ativado. Monitorando novas ofertas." ou "O robô já está
livre." (`AppSectionsViewModel.kt:1112-1124`) — vale nas duas telas.

#### 11.2 Abas da aba Robô

`TabRowSection` local (`RobotScreen.kt:797-837`): `Surface` raio **12dp**
fundo `CardNavy` borda 1dp; linha padding 4/4dp `SpaceEvenly`; aba
`weight(1f)` altura **40dp** raio 10dp clicável **sem testTag**, texto
**"Plataformas"/"Regras"/"Log"** `labelMedium` ExtraBold amarelo se
selecionada, Medium `TextMuted` senão, 1 linha, **sem fundo de seleção e
sem animação** (difere do `SettingsTabStrip` de Ajustes, que pinta o fundo
de amarelo). Aba inicial Plataformas (`:140`).

#### 11.3 Aba Plataformas (aba Robô)

`PlatformsTabContent` (`RobotScreen.kt:488-623`): coluna `spacedBy 8dp`;
cabeçalho linha `SpaceBetween` **"Plataformas ativas"** `titleSmall` Bold
branco × **"<monitoradas> de <total>"** `labelMedium` `TextSecondary`
(`:494-509`). Sem texto de ajuda. Uma linha por plataforma do catálogo
remoto (vazio = só o cabeçalho "0 de 0"):

`Surface` raio **12dp**, fundo `MidnightBg` (a 55% se não monitorada), borda
1dp verde a 55% se monitorada+AUTO senão `BorderNavy`, padding vertical
externo 4dp; linha padding 12/10dp `SpaceBetween` centrada: selo
**32×32dp** raio **10dp** com sigla `labelSmall` ExtraBold centrada —
cores por plataforma (monitorada): Uber `#232744`, 99 amarelo, inDrive
verde, Lamove `#14B8A6`, Urban66 `#F97316`, Rapidoc vermelho, Urbano/Waze
`#3B82F6`, Particular azul `#3B82F6`, Outra `BorderNavy`; não monitorada:
`BorderNavy`; siglas: uber→"Uber", 99→"99", indrive→"iD", lamove→"LM",
rapidocar→"RC", urban66/urbanonorte→"U6", resto→"UN"; texto `MidnightBg`
só para 99/inDrive, senão branco (`:534-568`); espaço 10dp; coluna
`weight(1f)`: nome `labelMedium` Bold branco/`TextMuted` 1 linha ellipsis,
estado `labelSmall` — **"AUTO · aceita sozinho"** / **"MANUAL · só mostra
semáforo"** `TextSecondary`, ou **"Desativada"** `TextMuted` (`:570-587`);
`Switch` testTag `platform_monitored_<id>`, trilha ligada verde se AUTO
senão amarela; se monitorada, `FilterChip` AUTO/MANUAL testTag
`platform_mode_<id>` com as cores de §3.3 (`:589-618`).

Comportamento medido da chave: `checked = isPlatformMonitored(id)` (conjunto
vazio = todas monitoradas, `RideEvaluationEngine.kt:396-399`), mas o toque
chama `togglePlatformBotMode` — desligar só força **MANUAL**, ligar volta
ao modo atual; **nunca altera `monitoredPlatforms`** (`RobotScreen.kt:591-593`).
Resultado: a chave sempre volta a aparecer ligada e não existe forma de
parar de monitorar uma plataforma em nenhuma tela (o ViewModel tem
`toggleMonitoredPlatform`, `AppSectionsViewModel.kt:1152-1174`, sem nenhum
chamador de UI). Snackbar a cada toque: `"<nome> definida para modo
Auto/Manual."`.

#### 11.4 Aba Regras (aba Robô)

`RulesTabContent` (`RobotScreen.kt:626-673`): coluna `spacedBy 12dp` com
**nenhum controle de regra** — só um `OutlinedButton` largura total altura
mínima **48dp** raio **14dp** borda 1dp `BorderNavy`, testTag
`robot_nav_rules`: linha centrada padding não definido no código (padrão
Material3), ícone `Tune` 20dp amarelo + espaço 10dp + coluna **"Regras de
aceite"** `labelLarge` Bold branco 1 linha / subtítulo `labelSmall`
`TextMuted` **"Corridas curtas (Robô 1) e corridas longas (Robô 2) — nota,
valores, embarque e bloqueios moram só lá, na tela Regras de aceite"** +
espaço flexível + `ChevronRight` 20dp amarelo (`:632-664`); abaixo, texto
`bodySmall` `TextMuted` padding topo 8dp **"Nesta aba não se muda regra
nenhuma: ela só leva para a tela certa. Cada configuração mora em um lugar
só."** (`:666-671`). Toque → Ajustes genérico (§1.2): **não** abre a página
Robô nem a aba Regras.

#### 11.5 Aba Log (aba Robô)

`LogTabContent` (`RobotScreen.kt:676-794`), coluna `spacedBy 12dp`:

- Vazio: `Surface` raio **16dp** fundo `CardNavy` borda 1dp; coluna padding
  **24dp** centrada `spacedBy 12dp`: ícone `List` **48dp** `TextMuted`,
  **"Nenhuma captura registrada ainda"** `titleSmall` Bold branco, texto
  `bodySmall` `TextMuted` centrado literal do código: **"? assim que a tela
  fica antes da primeira oferta do dia. O log fica salvo e continua aqui ao
  reabrir o app."** (o "?" é literal na fonte, `RobotScreen.kt:715`).
- Com eventos: linha `spacedBy 8dp` de 4 `FilterChip` `weight(1f)` —
  **"Todas (<total>)"**, **"Auto-aceites (<nº de AUTO_ACEITA>)"**,
  **"Rejeitadas"**, **"Bloqueadas"**; selecionado amarelo/`MidnightBg`,
  demais `CardNavy`/`TextSecondary`, rótulo 1 linha, sem testTag
  (`:723-747`). Filtros: Auto-aceites = `AUTO_ACEITA` ou
  `ACEITE_CONFIRMADO`; Rejeitadas = nem bloqueada nem aceite; Bloqueadas =
  `BLOQUEADA*`, `FALHA*` ou `PERDIDA` (`:684-693`).
- `RobotLogCard` (`SettingsRobotTabComponents.kt:453-518`): `RodaNorteCard`
  testTag `settings_robot_log_card` (mesmo tag do log de Ajustes); eventos
  **agrupados** por ação+motivo+plataforma consecutivos (`:406-421`), sem
  limite de 10; cada grupo `Surface` raio **10dp** fundo `MidnightBg` borda
  1dp cor a 40%, clicável para expandir/recolher o motivo; coluna padding
  10dp: linha `SpaceBetween` com **"<plataforma> • <ação traduzida>"**
  `labelMedium` Bold na cor, 1 linha ellipsis `weight(1f)`, e
  **"HH:mm"** (+ **" ×N"** se agrupado) `labelSmall` `TextMuted`; linha
  valor/km/duração como §3.5; motivo `labelSmall` `TextSecondary` 2 linhas
  ellipsis ou inteiro se expandido. Traduções (`:424-444`): AUTO_ACEITA→
  "Aceita automaticamente", MANUAL_DETECTADA→"Oferta detectada (manual)",
  BLOQUEADA_GATE→"Barrada pelas metas", BLOQUEADA_HARDLOCK→"Barrada com o
  robô travado", BLOQUEADA_ADMIN→"Barrada pelo painel ADM",
  CANDIDATA_PLATAFORMA→"Oferta lida", OFERTA_FILTRADA→"Fora do filtro",
  RECUSANDO/RECUSADA_EM_VIAGEM→"Ignorada: em viagem", PERDIDA→"Oferta
  perdida", ACEITE_ENVIADO→"Aceite enviado", ACEITE_CONFIRMADO→"Aceite
  confirmado", ACEITE_NAO_CONFIRMADO→"Aceite não confirmado",
  FALHA_ACEITE→"Falha ao aceitar", IGNORADA_ACEITE_EM_ANDAMENTO→"Ignorada:
  aceite em andamento", CARD_FALHOU→"Leitura do cartão falhou",
  TRAVADO→"Robô travado", DESTRAVADO/DESTRAVANDO→"Robô destravado",
  TRAVADO_RESTAURADO→"Trava restaurada", resto = código com `_`→espaço e
  primeira letra maiúscula. Cor: aceite verde; bloqueada/falha/perdida
  vermelho; resto amarelo (`:446-450`). Se o filtro zera a lista, o cartão
  mostra **"Nenhuma captura registrada ainda. A leitura funciona sempre que
  o ADM autorizar."** `bodySmall` `TextMuted` (`:455-462`).
- Linha `spacedBy 8dp` de 2 `OutlinedButton` `weight(1f)` raio **12dp**
  borda 1dp `BorderNavy` (altura não definido no código (padrão Material3)):
  **"Compartilhar"** `labelMedium` Bold amarelo → folha de compartilhamento
  do Android (`ACTION_SEND` texto, até 100 eventos filtrados no formato
  `"HH:mm:ss [<plataforma>] <CÓDIGO>: <motivo>"`, assunto literal
  `"RodaNorte ? log do rob?"`, título do seletor "Compartilhar log",
  `:755-773`); **"Limpar log"** `labelMedium` Bold vermelho → limpa eventos
  e persiste lista vazia, **sem confirmação** (`:774-781`;
  `AppSectionsViewModel.kt:160-163`).
- `OutlinedButton` largura total altura mínima **44dp** raio 12dp borda 1dp
  **"Ver Log completo"** `labelMedium` Bold amarelo → Ajustes genérico
  (não abre o log de Ajustes) (`:784-791`).

### 12. Inventário transversal

#### 12.1 Diálogos (só existem 3 nas telas de Configurações/Perfil)

| Diálogo | Onde | Confirmar / dispensar | Efeito |
|---|---|---|---|
| "Restaurar padrões?" | Custos>Preferências (§5.5) | "Restaurar" amarelo / "Cancelar" | Só rascunho; grava no salvar |
| "Restaurar padrão" | Cartão>Aparência (§7.5) | "Confirmar" amarelo / "Cancelar" | Grava na hora (Premium/85/75) |
| "Encerrar Sessão" | Perfil (§10.1) | "Sair" amarelo / "Cancelar" | Logout |
| — | Excluir bairro, limpar log, sair com rascunho, salvar qualquer tela | **sem diálogo** | Direto/silencioso |

Forma/raio/padding dos `AlertDialog`: não definido no código (padrão
Material3), exceto cor de fundo citada em cada um.

#### 12.2 Snackbars e feedback (textos exatos)

Host único da casca (§0.4). Quem consome `sectionsState.feedbackMessage` e
mostra o snackbar é só: Ajustes (`SettingsScreen.kt:264-270` — o efeito é
composto antes dos `return` de tela cheia, então Custos/Metas/Cartão também
mostram), Corridas, Financeiro, Manutenção e Mural. **A aba Robô, Métricas
e Perfil não consomem**: na aba Robô existe um mecanismo local de snackbar
que nenhuma ação alimenta (`RobotScreen.kt:197-204`), então mensagens de
plataforma/bolha/destravar geradas ali ficam pendentes e só aparecem (já
velhas) ao entrar numa das telas que consomem. Textos que as ações de
Configurações podem gerar:

| Ação | Texto |
|---|---|
| Bolha ligar/desligar | "Bolha flutuante do robô ativada." / "Bolha flutuante do robô ocultada." (`AppSectionsViewModel.kt:1130-1134`) |
| Modo de plataforma | `"<nome> definida para modo Auto/Manual."` (`:1148`) |
| Destravar robô | "Bot destravado e ativado. Monitorando novas ofertas." / "O robô já está livre." (`:1119-1123`) |
| Salvar bairro | `Bairro "<nome>" salvo como <Bom/Médio/Ruim>.` (`DriverOperationsRepository.kt:838`) |
| Excluir bairro | "Regra de bairro removida." (`:844`) |
| Salvar Custos | "Parâmetros do veículo atualizados." (`:850`) |
| Salvar Metas | "Metas diária, mensal e de diluição salvas." / erro "Informe uma meta mensal maior que zero." (`AppSectionsViewModel.kt:632,647`) |
| Salvar Regras do robô, chaves instantâneas, Cartão inteiro, GPS | **nenhuma mensagem** (`updateOverlayConfig` silencioso, `:1106-1110`) |

#### 12.3 Modelos de salvamento (resumo medido)

| Modelo | Onde |
|---|---|
| Na hora, a cada toque/passo | Chaves do robô/bolha/GPS, chip AUTO/MANUAL, Cartão inteiro (modelo, sliders, chaves, chips, presets, arrasto, steppers), excluir bairro, limpar log |
| Botão salvar, sem voltar de tela | Custos (3 abas juntas, rodapé fixo), Metas (rodapé fixo), aba Regras do robô em Ajustes (botão no fim da rolagem) |
| Botão que grava e muda de aba | Adicionar/Salvar bairro → volta para Mapeados |
| Rascunho descartado em silêncio ao sair | Custos, Metas, Regras do robô (inclusive regra por plataforma de plataforma não selecionada nunca é editada/gravada) |
| Só leitura / decisão externa | Captura ADM, assinatura, permissões (estado do Android), contadores, log, Perfil inteiro, dias/mês em Metas |

#### 12.4 Código presente mas não visível (não confundir com a UI atual)

- `OverlaySettingsScreen.kt` (1.381 linhas): segunda tela inteira do cartão,
  sem nenhum chamador (só a própria definição).
- `SettingsSemaforoComponents.kt` (687 linhas) e
  `SettingsRobotTabComponents.kt` (652 linhas): só `CostToggleRow`,
  `RobotRuleEditor`, `RobotLogCard` e helpers de log são usados; sliders de
  semáforo/robô e o botão salvar com estado "Tudo salvo"
  (`SettingsRobotTabComponents.kt:380-401`) não aparecem em nenhuma tela.
- Rascunhos legados declarados e não exibidos em `RobotScreen.kt:141-189`;
  parâmetro `onNavigateToPlatforms` sem uso (§1.2); `onUpdateHttpsUrl` sem
  uso (§9.1); estados `pending*` do Cartão sem leitura (§7).
- Campos de config sem controle nesta UI (ex.: `onlyGoodOffers`,
  `overlayShowPlatformLogo`, slots do cartão, critério de avaliação,
  referências curta/longa, notas de passageiro de referência) existem em
  `RideEvaluationConfig` (`RideEvaluationEngine.kt:221-301`) mas não têm
  componente visível em Configurações na 455.

---

# PARTE II — DADOS, ESTADO, REDE, PERMISSÕES E BUGS

## Dados, estado, rede, permissões e bugs das Configurações

> Levantamento somente leitura. Base: `main` pós-estudo
> (`docs/CONFIGURACOES-ESTUDO.md`, versão 455/3.7.31 citada no estudo).
> Caminhos Kotlin relativos a `app/app/src/main/java/com/example/`, salvo
> indicação contrária. `painel/server/app.ts` é citado por extenso.
> Nenhum código foi alterado para produzir este fragmento.

## 0. Convenções e códigos usados nas tabelas

### 0.1 Fontes da verdade (não há uma só)

| Domínio | Fonte da verdade em runtime | Persistência | Observação |
|---|---|---|---|
| Avaliação/robô/cartão/metas | `RideEvaluationConfig` emitido por `OverlayRobotConfigStore.configFlow` (`data/local/OverlayRobotConfigStore.kt:128-214`) | DataStore Preferences `rodanorte_overlay_robot_config` (`OverlayRobotConfigStore.kt:28-30`), 70 chaves declaradas (`:34-108`) | Objeto de domínio tem 90 campos (`domain/rides/RideEvaluationEngine.kt:214-386`); só 46 chaves são lidas no `configFlow` e 69 chaves únicas são escritas em `update()` (72 atribuições, 3 duplicadas). Divergência é a raiz dos bugs †/legados. |
| Veículo/custos detalhados | `VehicleProfileEntity?` observado do Room | Room `vehicle_profiles`, PK `driverId` (`data/local/RodaNorteEntities.kt:147-173`) | Sem linha = `null`; telas/motor usam padrões embutidos, não uma linha padrão criada. |
| Bairros | `List<NeighborhoodRuleEntity>` do Room | Room `neighborhood_rules` (`RodaNorteEntities.kt:137-145`) | **Sem `driverId`**: vale para o aparelho/conta que estiver logada. |
| Perfil/licença/sessão/URL | `AuthenticatedSession.driver: DriverProfile` + URL configurada | DataStore `rodanorte_secure_session` (`core/security/SecureSessionStore.kt:20-22`), driver/tokens cifrados | Perfil exibido é cópia local do login; não há refresh por `GET /api/v1/driver/me` no app (endpoint existe no cliente, sem chamador). |
| Pendências de backup/turno/dia | `DaySessionStore` | DataStore `rodanorte_day_session` (`data/local/DaySessionStore.kt:13-15`) | Não é configuração do motorista, mas decide quando a config sobe. |
| Log do robô | `RobotRuntimeController.state.captureEvents` em memória | Mesma DataStore da config, chave `robot_log_json` (`OverlayRobotConfigStore.kt:107,216-227`) | Fora do snapshot de backup. |
| Trava/hard-lock | `RobotRuntimeController.state` (`domain/rides/RobotRuntimeController.kt:57-61`) | SharedPreferences `rodanorte_robot_lock` (`data/local/RobotLockStore.kt:13-52`) | Fora do snapshot. |
| Catálogo de plataformas | `PlatformCatalog.remoteSpecs` em memória (`domain/rides/PlatformCatalog.kt:42-56`) | **Não persiste**; vem de `GET /api/v1/platforms` | Sem rede/boot, lista vazia: nenhuma plataforma embutida (`PlatformCatalog.kt:37-42`). |
| Permissões Android | Sistema operacional | — | App só lê snapshot e abre telas do Android; nada é salvo. |
| Atualização | `AppUpdateManager` + estado local do card | APK em `cacheDir/updates` (`core/update/AppUpdateManager.kt:109-145`) | Sem preferência persistida de canal/versão ignorada. |

### 0.2 Códigos de escrita (coluna “quem escreve / quando”)

| Código | Caminho exato | Quando salva | Feedback/erro |
|---|---|---|---|
| **W-IMEDIATO** | Controle chama `onUpdateConfig/onUpdateOverlayConfig` → `AppSectionsViewModel.updateOverlayConfig` (`ui/sections/AppSectionsViewModel.kt:1106-1110`) → `DriverOperationsRepository.updateOverlayRobotConfig` (`data/repository/DriverOperationsRepository.kt:259-265`) → `OverlayRobotConfigStore.update` (`OverlayRobotConfigStore.kt:294-383`) | A cada toque/passo de slider/arrasto; `viewModelScope.launch` sem debounce, sem Mutex | Nenhum: retorno `OperationFeedback.Success` do repositório é descartado no ViewModel; exceção não é tratada ali. Marca backup pendente `settings` (`DriverOperationsRepository.kt:262-263`), **não envia na hora**. |
| **W-CUSTOS** | Rascunhos `rememberSaveable` em `SettingsCostsAndEvaluationPage.kt:143-236`; botão chama `persist()` (`:328-364`), que dispara **duas** escritas independentes: `onSave(...)` do veículo (`:341-362`) e `onUpdateOverlayConfig { draftConfig(current) }` (`:363`, rascunho em `:274-294`) | Só no botão “Salvar Alterações”; sair descarta rascunho sem aviso | Sem transação entre Room e DataStore; feedback vem só do salvamento do veículo (`AppSectionsViewModel.kt:1343-1371`); config pode falhar/atrasar separadamente. Não volta de tela. |
| **W-METAS** | Rascunhos em `SettingsGoalsPage.kt:79-88`; botão (`:141-154`) → `AppSectionsViewModel.updateFullGoalConfig` (`:624-649`) → W-IMEDIATO no repositório | Só no botão “Salvar Metas & Ritmo” | Feedback de sucesso sempre após `update` retornar (`:648`); não volta de tela. |
| **W-ROBÔ-RASCUNHO** | `robotsDraft` + drafts legados + filtro de plataforma em `SettingsScreen.kt:197-255`; botão “Salvar Configurações” (`:899-944`, `copy` em `:905-932`) → W-IMEDIATO. Na aba Robô principal há cópia dos drafts legados/filtro em `RobotScreen.kt:143-191` | Chaves do topo (auto-aceite/bolha/modo) salvam na hora; regras só no botão. Sair/trocar de aba sem salvar descarta sem aviso | Sem validação de faixa nos robôs (ver §8). |
| **W-VEÍCULO** | `AppSectionsViewModel.saveVehicleProfile` monta entidade posicional (`:1319-1372`) → `DriverOperationsRepository.saveVehicleProfile` (`:847-851`) → `VehicleProfileDao.upsertVehicleProfile` REPLACE (`data/local/RodaNorteDaos.kt:165-175`) | Junto do W-CUSTOS | Marca backup pendente `vehicle` (`DriverOperationsRepository.kt:849`). |
| **W-BAIRRO** | `AppSectionsViewModel.upsert/deleteNeighborhoodRule` (`:1307-1317`) → repositório (`:816-845`) → DAO (`RodaNorteDaos.kt:150-163`) | Imediato; exclusão sem confirmação (`SettingsScreen.kt:1210-1214`) | Marca backup pendente `neighborhood`/`neighborhood_delete`. |
| **W-PAINEL** | Login/heartbeat aplicam captura (`data/repository/AuthRepository.kt:119-124,428,845`) via escrita de **uma chave** `setAdminScreenCaptureAuthorized` (`OverlayRobotConfigStore.kt:230-234`); `robotEnabled` vai para a sessão (`AuthRepository.kt:842-844` → `SecureSessionStore.kt:198-204`) | Login e heartbeat ~60 s | Em build DEV, captura é ignorada/forçada na leitura (`OverlayRobotConfigStore.kt:199-202`). |
| **W-SISTEMA** | Serviços escrevem `autoAcceptEnabled`/bolha direto no store: bolha (`service/RodaNorteOverlayService.kt:307-324`), acessibilidade (`service/RodaNorteAccessibilityService.kt:706-708,1043-1045`), assinatura (`RodaNorteApp.kt:189`), destravar (`service/RobotUnlock.kt:32`) | Evento do serviço | **Não** marca backup pendente (bypassa o repositório), exceto quando passa pelo ViewModel. |
| **W-RESTAURA** | `restoreAccountSnapshot` grava Room em transação e depois `overlayRobotConfigStore.update { restored.copy(autoAcceptEnabled=false) }` (`DriverOperationsRepository.kt:1391-1423`) | Só pós-login com banco “vazio” (ver §6) | Não marca backup pendente; auto-aceite forçado desligado, mas `robots[].enabled` restaurado como estava. |

### 0.3 Códigos de sincronização/restauração

| Código | Significado exato |
|---|---|
| **S-CFG** | Campo vai **inteiro dentro de `AccountSnapshot.config`** (`DriverOperationsRepository.kt:96-109,1281-1304`, `config = getCurrent()` em `:1302`), serializado por Moshi reflexivo (`:1271-1278`) e enviado como **string JSON** em `PUT /api/v1/backup` (`:1330-1337`; DTO `core/network/RodaNorteApiService.kt:218-224`). Não há endpoint de configurações. Restauração: W-RESTAURA; porém campos sem chave lida voltam ao padrão na releitura (ver §8.2). |
| **S-ROOM** | Linha vai em `AccountSnapshot.vehicleProfile`/`neighborhoods` (`DriverOperationsRepository.kt:1298-1300`) no mesmo `PUT /api/v1/backup`; restaura com `driverId` reescrito para a conta atual no veículo (`:1404-1406`) e bairro **sem reescrever dono** (não tem dono, `:1407-1409`). |
| **S-SESSÃO** | Não vai no snapshot. Volta do login/heartbeat do painel; logout apaga local (`SecureSessionStore.kt:230-243`). |
| **S-NÃO** | Não sincroniza nem restaura (estado local/efêmero/permissão). |
| **S-PAINEL→APP** | Painel manda; app não devolve como configuração (captura, `robotEnabled`, catálogo). Captura ainda assim é copiada para o snapshot porque mora no objeto de config — restaurar pode regravar valor velho até o próximo login/heartbeat corrigir. |

> **Quando o S-CFG/S-ROOM realmente sobe:** mudar config só grava
> `pending_backup_reason="settings"` (`DaySessionStore.kt:28-29,62-71`).
> O envio ocorre no ciclo de 5 min via `syncMuralAndNotifications`
> (`ui/navigation/RodaNorteNavigation.kt:380-402`;
> `DriverOperationsRepository.kt:1235-1242`), ao ir para background
> (`RodaNorteNavigation.kt:335-352`, `reason="app_background"`, incondicional
> se logado e não-dev), após corrida registrada/aceita
> (`DriverOperationsRepository.kt:616-618,792-793`) e no fechamento de turno
> (pacote separado + pendência). Se o ciclo de 5 min abortar antes do backup
> (bug mural/notificações, §8.15), a pendência fica para background/corrida.

---

## 1. Tabela completa — `RideEvaluationConfig` × DataStore

Definição: `domain/rides/RideEvaluationEngine.kt:214-386`.
Chaves: `OverlayRobotConfigStore.kt:34-108`. Leitura: `:128-214`.
Escrita: `update()` grava **69 chaves únicas em toda chamada** (`:297-382`),
mesmo para mudar um slider — inclusive chaves legadas derivadas e
`admin_screen_capture_authorized`. Padrão abaixo = padrão de domínio; quando a
leitura usa outro, está indicado. “Coerção” é aplicada na leitura e/ou escrita.

### 1.1 Cartão da corrida (overlay)

| Campo domínio (def.) | Chave DataStore exata / tipo | Padrão / coerção | Quem lê (principal) | Quem escreve / quando | Sync/restauração |
|---|---|---|---|---|---|
| `overlayDurationSeconds` (`RideEvaluationEngine.kt:215`) | `overlay_duration_sec` Int (`OverlayRobotConfigStore.kt:37`) | 25; leitura/escrita 5–60 (`:150,299`) | Serviço monta intent (`service/RodaNorteOverlayService.kt:963,1050` — prévia limita a 15 s) e lê extra com coerção 5–60 (`:171`); UI `CardSettingsScreen.kt:1262-1273` | W-IMEDIATO, slider passo 5 (`CardSettingsScreen.kt:1262-1273`) | S-CFG |
| `overlayStyle: SemaphoreOverlayStyle` (`:216`; enum 6 valores `RideEvaluationEngine.kt:43-78`) | `overlay_style` String=nome do enum (`OverlayRobotConfigStore.kt:38`) | `CLASSICO_VERTICAL` (Vertical); valor inválido→Vertical (`:151-153`) | Overlay (`RodaNorteOverlayService.kt:967,1058`), prévia/card (`ui/components/SemaphoreOverlayCard.kt:163-205`), seletor (`CardSettingsScreen.kt:701-710`) | W-IMEDIATO ao tocar modelo (`CardSettingsScreen.kt:710`); também atalho em Corridas (`RodaNorteNavigation.kt:759`) | S-CFG; nome de enum renomeado quebra leitura→padrão |
| `overlayOpacityPercent` (`:217`) | `overlay_opacity_percent` Int (`:39`) | 94; 65–100 (`:154,301`) | Overlay alpha (`RodaNorteOverlayService.kt:706,968,1059`); slider (`CardSettingsScreen.kt:565-576`) | W-IMEDIATO, slider passo 5 | S-CFG |
| `overlayPositionXPercent` (`:218`) | `overlay_pos_x_percent` Int (`:40`) | 50; 0–100 (`:155,302`) | Overlay X (`RodaNorteOverlayService.kt:647,970,1061`); posição UI (`CardSettingsScreen.kt:266,877`) | W-IMEDIATO: preset/arrasto/stepper (`CardSettingsScreen.kt:266,895-935,1057-1058`); arrasto grava a cada movimento | S-CFG |
| `overlayPositionYPercent` (`:219`) | `overlay_pos_y_percent` Int (`:41`) | 14; 0–100 (`:156,303`) | Overlay Y (`RodaNorteOverlayService.kt:648,971,1062`); UI (`CardSettingsScreen.kt:266,878`) | Idem X | S-CFG |
| `overlayScalePercent` (`:220`) | `overlay_scale_percent` Int (`:42`) | 100; leitura/escrita 40–110 (`:157,304`) | Intent (`RodaNorteOverlayService.kt:969,1060`), mas extra é coagido **60–110** (`:191`); prévia usa 40–110 (`CardSettingsScreen.kt:1008`) | W-IMEDIATO, slider 40–110 passo 5 (`CardSettingsScreen.kt:581-592`) | S-CFG; 40–55 salvo nunca aplicado no cartão real (bug §8.10) |
| `overlayBottomSlots: List<OverlaySlot>` (`:221`; enum `:403-411`) | **sem chave** | `emptyList()` sempre após releitura | Só variantes do cartão (`ui/components/SemaphoreOverlayVariants.kt:245-248`) | Ninguém escreve (só `copy` em memória/teste) | S-CFG nominal: serializa no snapshot, mas W-RESTAURA/`update` não persiste → perde |
| `overlayShowPlatformLogo` (`:222`) | **sem chave** | `true` sempre após releitura | Variantes (`SemaphoreOverlayVariants.kt:110,348`) | Ninguém | Idem acima |
| `overlayShowPerKm` (`:224`) | `overlay_show_per_km` Boolean (`:43`) | `true` (`:158`) | Intent/variantes (`RodaNorteOverlayService.kt:947,1037`; `SemaphoreOverlayVariants.kt:167,416,524`) | W-IMEDIATO chave (`CardSettingsScreen.kt:602-603`) | S-CFG |
| `overlayShowPerHour` (`:225`) | `overlay_show_per_hour` Boolean (`:44`) | `true` (`:159`) | Idem (`RodaNorteOverlayService.kt:948,1038`; variantes `:170,423`) | W-IMEDIATO (`CardSettingsScreen.kt:610-611`) | S-CFG |
| `overlayShowProfit` (`:226`) | `overlay_show_profit` Boolean (`:45`) | `true` (`:160`) | Idem (`RodaNorteOverlayService.kt:949,1039`; variantes `:147,394,534`) | W-IMEDIATO (`CardSettingsScreen.kt:618-619`) | S-CFG |
| `overlayShowPerMinute` (`:227`) | `overlay_show_per_minute` Boolean (`:46`) | `false` (`:161`) | Idem (`RodaNorteOverlayService.kt:950,1040`; variantes `:173,430`) | W-IMEDIATO (`CardSettingsScreen.kt:626-627`) | S-CFG |
| `overlayVibrate` (`:229`) | `overlay_vibrate` Boolean (`:47`) | `true` (`:162`) | Intent de oferta (`RodaNorteOverlayService.kt:951`); prévia não envia vibração | W-IMEDIATO (`CardSettingsScreen.kt:1309-1310`) | S-CFG |
| `registrationMode: OverlayRegistrationMode` (`:240`; `AUTO_REGISTER/TAP_TO_REGISTER`, `:33-36`) | `registration_mode` String (`:54`) | `AUTO_REGISTER`; inválido→auto (`:169-171`) | Decide registrar vs tocada (`DriverOperationsRepository.kt:724-732`); intent (`RodaNorteOverlayService.kt:965,1052`) | W-IMEDIATO (`CardSettingsScreen.kt:1289-1298`) | S-CFG |
| `profitDisplayMode: ProfitDisplayMode` (`:241`; `PERCENTAGE/NET_VALUE`, `:38-41`) | `profit_display_mode` String (`:55`) | `NET_VALUE`; inválido→líquido (`:172-174`) | Cartão (`SemaphoreOverlayCard.kt:186`), intent (`RodaNorteOverlayService.kt:964,1051`) | W-IMEDIATO **duplicado**: Cartão (`CardSettingsScreen.kt:637-639`) e Custos/Preferências via W-CUSTOS (`SettingsCostsAndEvaluationPage.kt:236,293,778-789`) | S-CFG; último a salvar vence |
| `notificationQuietEnabled` (`:286`) | `notification_quiet_enabled` Boolean (`:72`) | `true` (`:193`) | `NotificationQuietHours.isQuietNow` (`domain/rides/NotificationQuietHours.kt:23-25`), chamado só pelo notificador (`service/RideOfferNotifier.kt:67`) — **não silencia cartão/overlay** | W-IMEDIATO (`CardSettingsScreen.kt:1319-1320`) | S-CFG |
| `notificationQuietStartHour` (`:287`) | `notification_quiet_start` Int (`:73`) | 22; 0–23 (`:194,338`) | `NotificationQuietHours.kt:26-30` (intervalo atravessa meia-noite, `:11-21`; início=fim→nunca quieto) | W-IMEDIATO slider 0–23 passo 1 (`CardSettingsScreen.kt:1327-1336`) | S-CFG |
| `notificationQuietEndHour` (`:288`) | `notification_quiet_end` Int (`:74`) | 7; 0–23 (`:195,339`) | Idem | W-IMEDIATO slider (`CardSettingsScreen.kt:1341-1350`) | S-CFG |

### 1.2 Referências curta/longa, critério e “considerar custos”

| Campo domínio | Chave / tipo | Padrão / coerção | Quem lê | Quem escreve / quando | Sync |
|---|---|---|---|---|---|
| `shortMaxKm` (`RideEvaluationEngine.kt:234`) | `short_max_km` Double (`OverlayRobotConfigStore.kt:48`) | 5,0; 1–30 (`:163,310`) | `SmartRideAdvisor` (`domain/rides/SmartRideAdvisor.kt:142`), Corridas (`ui/sections/RidesScreen.kt:105`) | **Nenhuma tela atual**; só restauração/`copy` programático. Toda escrita regrava o valor lido | S-CFG |
| `longMinKm` (`:235`) | `long_min_km` Double (`:49`) | 15,0; 2–80 (`:164,311`) | `SmartRideAdvisor.kt:143`, `RidesScreen.kt:106` | Idem | S-CFG |
| `shortReferencePerKm` (`:236`) | `short_ref_per_km` Double (`:50`) | 0 (=média histórica, comentário `:230-233`); 0–50 (`:165,312`) | `SmartRideAdvisor.kt:144` | Nenhuma tela atual | S-CFG |
| `shortReferencePerHour` (`:237`) | `short_ref_per_hour` Double (`:51`) | 0; 0–500 (`:166,313`) | `SmartRideAdvisor.kt:147` | Idem | S-CFG |
| `longReferencePerKm` (`:238`) | `long_ref_per_km` Double (`:52`) | 0; 0–50 (`:167,314`) | `SmartRideAdvisor.kt:150` | Idem | S-CFG |
| `longReferencePerHour` (`:239`) | `long_ref_per_hour` Double (`:53`) | 0; 0–500 (`:168,315`) | `SmartRideAdvisor.kt:153` | Idem | S-CFG |
| `evaluationCriterion: EvaluationCriterion` (`:242`; 6 valores `:80-89`) | `evaluation_criterion` String (`:56`) | `AUTOMATIC`; inválido→automático (`:175-177`) | `gradeFor` (`RideEvaluationEngine.kt:1113-1121`) e advisor (`SmartRideAdvisor.kt:220`). **Não** é o classificador principal `classifyRide` (`:800-953`), que ignora o critério | Nenhuma tela atual localizada | S-CFG |
| `includeFuelCost` (`:243`) | `include_fuel` Boolean (`:57`) | `true` (`:178`) | Motor custo (`RideEvaluationEngine.kt:676-680`), financeiro (`domain/financial/FinancialEngine.kt:239`) | W-CUSTOS, chave Preferências (`SettingsCostsAndEvaluationPage.kt:232,289,747`) | S-CFG |
| `includeMaintenanceCost` (`:244`) | `include_maintenance` Boolean (`:58`) | `true` (`:179`) | Motor: manutenção+pneus+depreciação+outros variáveis (`RideEvaluationEngine.kt:681-688` via insumos), `FinancialEngine.kt:242-246`; resumo Ajustes soma outros só se ligado (`SettingsScreen.kt:364-365`) | W-CUSTOS (`:233,290,753`) | S-CFG |
| `includeFixedCost` (`:245`) | `include_fixed` Boolean (`:59`) | `true`; se `config_version<2`, leitura força `true` ignorando salvo (`:180`) | Motor (`RideEvaluationEngine.kt:689-699`), financeiro/calendário (`FinancialEngine.kt:345,422,524`; `PerformanceCalendarEngine.kt:168`) | W-CUSTOS (`:234,291,759`) | S-CFG |

### 1.3 Faixas, custos de avaliação e os 8 campos que não relêem (†)

| Campo domínio | Chave / tipo | Padrão / coerção | Quem lê | Quem escreve / quando | Sync / defeito |
|---|---|---|---|---|---|
| `targetPerKmBrl` (`RideEvaluationEngine.kt:247`) | `target_per_km` Double (`OverlayRobotConfigStore.kt:60`) | 2,20; escrita 0,50–20 (`:322,325`); migração de faixa antiga (§7) | Travas/nota (`RideEvaluationEngine.kt:812,1126`), prévia, Métricas/Home | W-CUSTOS (`SettingsCostsAndEvaluationPage.kt:200,275,619`) | S-CFG |
| `goodPerKmBrl` (`:248`) | `good_per_km` Double (`:61`) | 2,50; escrita `max(good,target)` 0,50–30 (`:323,326`) | Nota (`RideEvaluationEngine.kt:813,1127,1218`) | W-CUSTOS (`:203,276,627`) | S-CFG |
| `greatPerKmBrl` (`:249`) | `great_per_km` Double (`:62`) | 3,00; escrita `max(great,good)` 0,50–50 (`:324,327`) | Nota (`:814,1128,1217`) | W-CUSTOS (`:206,277,635`) | S-CFG |
| `extraordinaryPerKmBrl` (`:250`) | **sem chave** | 3,50 fixo após releitura | Nota (`:815,1129,1216`) | Ninguém; oculto na UI | Snapshot serializa, restauração perde (volta 3,50) |
| `badPerKmBrl` (`:251`) | `bad_per_km` Double (`:63`) | 1,30 leitura (`:184`); escrita 0–`target` (`:328`) | Nota/alertas (`:816,1075-1077,1125,1219-1220`) | Nenhuma tela atual; regravado a cada `update` a partir do lido | S-CFG |
| `targetPerHourBrl` (`:252`) | `target_per_hour` Double (`:64`) | 40; escrita 1–500 (`:329`) | Nota/travas (`:817,1134,1225-1229`) | W-CUSTOS (`SettingsCostsAndEvaluationPage.kt:209,278,654`); metas **não** sobrescrevem (parâmetro ignorado, `AppSectionsViewModel.kt:624-646`) | S-CFG |
| `goodPerHourBrl` (`:253`) | **sem chave** | 65 | **Ninguém** (0 usos fora da definição) | Ninguém | Morto; snapshot perde |
| `badPerHourBrl` (`:254`) | **sem chave** | 30 | **Ninguém** | Ninguém | Morto; snapshot perde |
| † `maxPickupMinutes` (`:256`) | `max_pickup_minutes` Int (`:90`) — **escrita** (`:362`, 1–60), **leitura ausente** no construtor `:149-213` | Domínio 10 sempre após reler | Pontos/trava embarque (`RideEvaluationEngine.kt:834-843,900-908,944`), texto “central” (`SettingsScreen.kt:768`) | W-CUSTOS (`SettingsCostsAndEvaluationPage.kt:212,279,673`); também semeia robô legado na migração (`OverlayRobotConfigStore.kt:252`) | S-CFG quebrado: snapshot leva 10 (valor em memória já relido), não o digitado após qualquer releitura |
| † `estimatedTimeSpeedKmh` (`:261`) | `estimated_time_speed_kmh` Double (`:91`) — escrita `:363` 0–80, leitura ausente | 30 sempre; UI ainda coage rascunho a 10–80, impedindo desligar com 0 (`SettingsCostsAndEvaluationPage.kt:272`) apesar do comentário “0 desliga” (`RideEvaluationEngine.kt:257-260`) | Tempo estimado (`RideEvaluationEngine.kt:608-634`) | W-CUSTOS (`:215,280,728`) | Idem † |
| † `minProfitPerRideBrl` (`:263`) | `min_profit_per_ride` Double (`:92`) — escrita **dupla**: primeiro robô (`OverlayRobotConfigStore.kt:351`), depois campo central (`:364`, vence); leitura ausente | 5 sempre após reler | Nota/travas (`RideEvaluationEngine.kt:823,883,938,1134`) | W-CUSTOS (`SettingsCostsAndEvaluationPage.kt:221,282,663`) | Idem †; chave também é semente de migração do Robô 1 (`:249`) |
| † `hoursWorkedPerDay` (`:265`) | `hours_worked_per_day` Int (`:93`) — escrita `:365` 1–24, leitura ausente | 8 sempre | Rateio fixo (`FinancialEngine.kt:266-275,357,366`), cache de custos (`DriverOperationsRepository.kt:684,695`) | W-CUSTOS (`SettingsCostsAndEvaluationPage.kt:196,287,543`) | Idem † |
| † `otherVariableCostPerKmBrl` (`:267`) | `other_variable_cost_per_km` Double (`:94`) — escrita `:366` 0–10, leitura ausente | 0 sempre | Motor se manutenção ligada (`RideEvaluationEngine.kt:681-688`), `FinancialEngine.kt:246` | W-CUSTOS (`SettingsCostsAndEvaluationPage.kt:182,286,516`) | Idem † |
| † `platformFeePercent` (`:272`) | `platform_fee_percent` Double (`:95`) — escrita `:367` 0–30, leitura ausente | 0 sempre (taxa nunca desconta após reler) | Motor (`RideEvaluationEngine.kt:674-676`); registro manual zera cópia (`DriverOperationsRepository.kt:578`) | W-CUSTOS (`SettingsCostsAndEvaluationPage.kt:230,285,711`) | Idem † |
| † `requirePositiveProfit` (`:274`) | `require_positive_profit` Boolean (`:96`) — escrita `:368`, leitura ausente | `true` sempre; e motor **nem lê o campo**: trava de prejuízo é fixa (`RideEvaluationEngine.kt:880-887`) | Ninguém | Nenhuma tela; regravado do objeto em memória | Morto + † |
| † `enforcePickupLimits` (`:276`) | `enforce_pickup_limits` Boolean (`:97`) — escrita `:369`, leitura ausente | `true` sempre após reler | Trava nota (`RideEvaluationEngine.kt:900-908`) e embarque do robô (`:1309-1317`: `custom \|\| enforce`) | W-CUSTOS (`SettingsCostsAndEvaluationPage.kt:235,292,770`) | Idem †: desligar não pega |
| `targetProfitMarginPercent` (`:290`) | `target_profit_margin_pct` Double (`:75`) | 30; escrita 1–90 (`:340`) | Pontos/margem (`RideEvaluationEngine.kt:844,946,1195,1238`) | W-CUSTOS (`SettingsCostsAndEvaluationPage.kt:224,283,693`) | S-CFG |
| `referenceFuelPriceBrl` (`:295`) | **sem chave** | 5,80 fixo | Fallback preço (`DriverOperationsRepository.kt:563,638,683,694,700`; `FinancialEngine.kt:416,508`) | Ninguém | Snapshot perde; é o “5,80 oculto” |
| `targetKmEfficiencyPercent` (`:296`) | **sem chave** | 80 | **Ninguém** | Ninguém | Morto |
| `badPassengerRating` (`:297`) | **sem chave** | 4,30 | **Ninguém** | Ninguém | Morto |
| `goodPassengerRating` (`:298`) | **sem chave** | 4,80 | **Ninguém** | Ninguém | Morto |


### 1.4 Metas, GPS e interruptores globais do robô

| Campo domínio | Chave / tipo | Padrão | Quem lê | Quem escreve / quando | Sync |
|---|---|---|---|---|---|
| `dailyGoalBrl` (`RideEvaluationEngine.kt:277`) | `daily_goal` Double (`OverlayRobotConfigStore.kt:65`) | 200 (`:186`); escrita sem coerção (`:330`) | Projeção/calendário/Home/Perfil (`MonthlyGoalAndProjectionEngine.kt:106-107`; `PerformanceCalendarEngine.kt:114`; `ProfileScreen.kt:164`) | Derivada: W-METAS grava mensal e ViewModel recalcula diária (`AppSectionsViewModel.kt:637-646`); atalhos `updateDailyGoal` (`:584-599`), `updateMonthlyGoalConfig` (`:601-622`), Home (`HomeViewModel.kt:482-503`) | S-CFG |
| `monthlyGoalBrl` (`:278`) | `monthly_goal` Double (`:66`) | 5.200 (`:187`); escrita sem coerção (`:331`) | Idem + IA (`RodaNorteGeminiAiService.kt:413`) | W-METAS; diária digitada vence no salvar (`SettingsGoalsPage.kt:141-154`) | S-CFG |
| `plannedWorkDaysPerMonth` (`:279`) | `planned_work_days` Int (`:67`) | 26; 1–31 (`:188,332`) | Metas, rateio fixo (`FinancialEngine.kt:272`), projeção | W-CUSTOS (`SettingsCostsAndEvaluationPage.kt:192,288,533`) **e** duplicado em Room `workDaysPerMonth` (ver §2); W-METAS só repassa o valor atual (`SettingsGoalsPage.kt:89,148`) | S-CFG + S-ROOM duplicado |
| `enableGoalCarryover` (`:280`) | `enable_goal_carryover` Boolean (`:68`) | `true` (`:189`) | Diluição (`MonthlyGoalAndProjectionEngine.kt:124,180,196`) | W-METAS chave (`SettingsGoalsPage.kt:85-86,320-328`) | S-CFG |
| `useGpsJourneyTracking` (`:281`) | `use_gps_journey` Boolean (`:69`) | `true` (`:190`) | Home/jornada (`HomeScreen.kt:237-548`; `HomeViewModel.kt:275,581-587`), Perfil (`ProfileScreen.kt:172`) | W-IMEDIATO em Permissões (`SettingsScreen.kt:1276-1283`) e Home | S-CFG; não é permissão Android |
| `autoAcceptEnabled` (`:282`) | `auto_accept_enabled` Boolean (`:70`) | `false` (`:191`) | Motor (`RideEvaluationEngine.kt:1347-1349`), acessibilidade (`RodaNorteAccessibilityService.kt:600-603`), overlay/bolha (`RodaNorteOverlayService.kt:242-277`) | W-IMEDIATO Ajustes/Robô/Rides; W-SISTEMA desliga/liga; destravar religa (`AppSectionsViewModel.kt:1112-1124`) | S-CFG, mas restauração força `false` (W-RESTAURA) |
| `onlyGoodOffers` (`:284`) | `only_good_offers` Boolean (`:71`) | `false` (`:192`) | Acessibilidade filtra exibição se nota < Boa (`RodaNorteAccessibilityService.kt:621-638`; `isGoodOfferGrade` `RideEvaluationEngine.kt:92-100`) | **Nenhuma tela atual** | S-CFG; se vier `true` de versão antiga/backup, fica invisível e sem como desligar na UI |
| `floatingBotBubbleEnabled` (`:293`) | `floating_bot_bubble_enabled` Boolean (`:99`) | `false` (`:198`) | Overlay (`RodaNorteOverlayService.kt:251,274,322`) | ViewModel grava e sincroniza serviço (`AppSectionsViewModel.kt:1126-1136`); Ajustes/Robô; segurar bolha desliga bolha+auto (`RodaNorteOverlayService.kt:319-324`) | S-CFG |
| `adminScreenCaptureAuthorized` (`:294`) | `admin_screen_capture_authorized` Boolean (`:100`) | Domínio `true`, leitura prod `false` se ausente; **DEV força `true`** (`OverlayRobotConfigStore.kt:199-202`) | Acessibilidade/cache (`RodaNorteAccessibilityService.kt:175,583`), upload print (`DriverOperationsRepository.kt:1121-1123`), telas de captura | W-PAINEL (login/heartbeat, uma chave); Admin local; **toda** escrita W-IMEDIATO regrava o valor em memória (`:372`) podendo sobrescrever W-PAINEL concorrente | S-PAINEL→APP + cópia S-CFG (risco §8.12) |
| `monitoredPlatforms: Set<String>` (`:299`) | `monitored_platforms` String CSV ordenado minúsculo (`:103`; leitura `:207-212`, escrita `:375-379`) | `emptySet()` = **todas monitoradas** (`RideEvaluationEngine.kt:396-399`) | Acessibilidade (`RodaNorteAccessibilityService.kt:176,192-195,585-598`), contagem Robô (`RobotScreen.kt:505,512`) | Só `AppSectionsViewModel.toggleMonitoredPlatform` (`:1152-1174`) — **sem chamador na UI**; chave da aba Robô não chama isto (bug §8.5) | S-CFG; conjunto vazio ambíguo: “todas” e “nenhuma escolhida” são o mesmo estado |
| `platformModeOverrides: Map<String,PlatformBotMode>` (`:300`) | `platform_mode_overrides` String `id:AUTO,id:MANUAL` (`:101`; parse/serialize `PlatformCatalog.kt:120-137`) | Vazio = usa `defaultMode` do catálogo remoto (`PlatformCatalog.kt:115-118`) | Acessibilidade decide auto-tap (`RodaNorteAccessibilityService.kt:600-603`), telas AUTO/MANUAL | `togglePlatformBotMode` (`AppSectionsViewModel.kt:1138-1150`) via Ajustes (`SettingsScreen.kt:601-605`) e Robô (`RobotScreen.kt:589-613`) | S-CFG; id de plataforma removida do catálogo fica órfão no mapa |
| `platformRobotFilters: Map<String,RobotPlatformFilter>` (`:301`) | `platform_robot_filters` String JSON Moshi (`:102`; leitura `:204-206`, escrita `:374`) | Vazio | Motor por plataforma (`RideEvaluationEngine.kt:1296-1317`) | W-ROBÔ-RASCUNHO, uma plataforma por salvamento, mescla no mapa (`SettingsScreen.kt:919-932`) | S-CFG; JSON inválido→mapa vazio silencioso |
| `robots: List<RobotConfig>` (`:292`) | `robots_json` String JSON Moshi (`:105`; leitura `:145-147`, escrita `:342`) | Robô 1 ligado + Robô 2 desligado (defaults §1.5) | Motor: basta um aprovar (`RideEvaluationEngine.kt:1347-1380`); editor (`SettingsScreen.kt:232-240,638-647`) | W-ROBÔ-RASCUNHO; migração legada se JSON ausente/inválido (`OverlayRobotConfigStore.kt:144-147,236-290`) | S-CFG; JSON inválido cai para migração legada, não para defaults puros |

### 1.5 `RobotConfig` (dentro de `robots_json`) e `RobotPlatformFilter`

`RobotConfig`: `RideEvaluationEngine.kt:139-212`. Não há chave DataStore por
campo; JSON usa nomes Kotlin dos campos (Moshi reflexivo,
`OverlayRobotConfigStore.kt:117-121`). Defaults de fábrica divergem entre
construtor, `short/longRidesDefault()` e migração legada — tabela mostra os três
quando divergem.

| Campo `RobotConfig` | Tipo | Construtor / Robô 1 / Robô 2 | Migração legada (sem `robots_json`) | Quem lê no aceite | Escrita/validação |
|---|---|---|---|---|---|
| `id` (`:140`) | String | UUID / `robot_short` / `robot_long` | `robot_short`/`robot_long` (`OverlayRobotConfigStore.kt:244,267`) | Log/razão (`RideEvaluationEngine.kt:1264-1344`), editor casa por id (`SettingsScreen.kt:235-240`) | Não editável; robô com id desconhecido é descartado da tela (editor força 2 ids) e some no próximo salvar |
| `name` (`:141`) | String | `Robô` / Robô 1 - Corridas Curtas / Robô 2 - Corridas Longas | Idem (`:245,268`) | Prefixo da razão | Não editável na UI |
| `enabled` (`:142`) | Boolean | `true` / `true` / `false` | R1 = `auto_accept_enabled` antigo; R2=`false` (`:246,269`) | `enabledRobots` (`RideEvaluationEngine.kt:389-390,1351-1354`) | Switch editor (`SettingsRobotTabComponents.kt:570-578`), só grava no botão |
| `minPerKmBrl` (`:144`) | Double R$/km bruto total | 2,20 / 2,20 / 1,80 | R1=`target_per_km`; R2=1,80 (`:247,270`) | `effMinPerKm` (`RideEvaluationEngine.kt:1301-1303,1319-1321`) | Campo sem trava (`SettingsRobotTabComponents.kt:545,580-588`); negativo/NaN textual vira fallback só se não parsear |
| `minPerHourBrl` (`:145`) | Double lucro/h líquido | 40 / 40 / 35 | R1=`target_per_hour`; R2=35 (`:248,271`) | `effMinPerHour` (`:1304,1322-1324`); filtro de plataforma **não** substitui este | Sem trava (`:546,589-597`) |
| `minProfitBrl` (`:146`) | Double lucro/corrida | 5 / 5 / **3** | R1=`min_profit_per_ride` (chave †, mas migração lê direto); R2=**15** (`:249,272`) | `effMinProfit` (`:1305-1306,1325-1327`) | Sem trava (`:547,600-608`) |
| `minFareBrl` (`:147`) | Double tarifa bruta | 10 / 10 / **5** | R1=`robot_min_fare`; R2=**25** (`:250,273`) | `offer.fareBrl < minFare` (`:1292-1294`); filtro plataforma não substitui | Sem trava (`:548,609-617`) |
| `maxPickupKm` (`:148`) | Double km | 3,0 / **3,5** / 4,0 | R1=`robot_max_pickup_km` ou 3,0; R2=4,0 (`:251,274`) | `effMaxPickupKm` (`:1307-1308,1310-1312`); também pontos/trava da nota usando 1º robô habilitado (`:827-833,900-908`) | Sem trava (`:549,620-628`) |
| `maxPickupMinutes` (`:149`) | Int min | 10 / 10 / 12 | R1=`max_pickup_minutes`; R2=12 (`:252,275`) | `effMaxPickupMinutes` (`:1309,1313-1315`) | Só dígitos, máx. 2 caracteres (`:629-637`); 0/negativo impossível, 99 possível |
| `minPassengerRating` (`:150`) | Double 0–5 esperado | 4,50 / 4,50 / 4,50 | R1 chave legada coagida 0–5; R2=4,50 (`:253,276`) | Só barra se nota lida existir (`:1288-1291`) | **Sem trava**: >5 barra toda oferta com nota; negativo desliga na prática (`:638-644`) |
| `blockBadNeighborhood` (`:151`) | Boolean | `true` todos | R1 chave legada; R2=`true` (`:254,277`) | Destino RUIM (`:1280-1283`) | Toggle editor (`:645-649`) |
| `blockUnknownNeighborhood` (`:152`) | Boolean | `false` todos | R1 chave; R2=`false` (`:255,278`) | Destino DESCONHECIDO (`:1284-1287`) | Toggle (`:650-654` aprox. no arquivo de 652 linhas: bloco final do editor) |
| `requireCompleteOfferData` (`:153`) | Boolean | `true` todos | R1 chave; R2=`true` (`:256,279`) | Qualidade INCOMPLETA (`:1276-1279`) + distância total <1 km barra sempre (`:1270-1273`) | Toggle editor |
| `requireExactCardRead` (`:154`) | Boolean | `true` todos | `true` fixo (`:257,280`) | R$/km impresso diverge >12% (`:1274-1276`; cálculo `:656-675`) | **Sem controle na UI**; só JSON/backup |
| `useCustomFilters` (`:156`) | Boolean | `false` todos | R1=`robot_use_custom_filters`; R2=`false` (`:258,281`) | Troca limites base pelos `custom*` (`:1300-1317`) e força checar embarque mesmo com `enforcePickupLimits=false` (`:1309`) | **Sem controle no editor dos robôs**; o toggle visível “Usar limites próprios” é do cartão legado decorativo, não deste campo |
| `customMinPerKmBrl` (`:157`) | Double | 2,50 / 2,50 / 2,00 | R1 chave legada coagida 0–20; R2=2,00 (`:259,282`) | Se `useCustomFilters` e sem filtro plataforma | Sem UI atual |
| `customMinPerHourBrl` (`:158`) | Double | 45 / 45 / 40 | R1 chave 0–500; R2=40 (`:260,283`) | Idem | Sem UI |
| `customMinProfitBrl` (`:159`) | Double | 8 / 8 / 8 | R1 chave 0–500; R2=12 (`:261,284`) | Idem | Sem UI |
| `customMaxPickupKm` (`:160`) | Double | 2,0 / 2,0 / 3,0 | R1 chave 0,1–30; R2=3,0 (`:262,285`) | Idem | Sem UI |
| `customMaxPickupMinutes` (`:161`) | Int | 8 / 8 / 10 | R1 chave 1–60; R2=10 (`:263,286`) | Idem | Sem UI |

`RobotPlatformFilter`: `RideEvaluationEngine.kt:129-136`, JSON em
`platform_robot_filters`. Editor: `SettingsScreen.kt:814-897` (rascunho) e
salvar `:919-932`; cópia na aba Robô (`RobotScreen.kt:143-155` + editor
equivalente). **Não há campo de embarque em minutos na UI**: salvar copia
`curr.robotAcceptMaxPickupMinutes` legado, que após releitura é sempre 8
(`SettingsScreen.kt:925`).

| Campo filtro | Tipo/padrão | Quem lê | Escrita |
|---|---|---|---|
| `enabled` (`:130`) | Boolean `false` | Só aplica se `true` (`RideEvaluationEngine.kt:1298`) | Toggle rascunho, botão salvar |
| `maxPickupKm` (`:131`) | Double 2,0 | Substitui embarque km do robô (`:1307-1312`) | Campo, fallback legado se inválido (`SettingsScreen.kt:922-924`), sem trava |
| `maxPickupMinutes` (`:132`) | Int 8 | Substitui embarque min (`:1309,1313-1315`) | Oculto: copia legado (sempre 8 pós-releitura) |
| `minPerKmBrl` (`:133`) | Double 2,50 | Substitui R$/km (`:1301-1303`) | Campo sem trava |
| `minProfitBrl` (`:134`) | Double 8,00 | Substitui lucro (`:1305-1306`) | Campo sem trava |
| `minGrade: SemaphoreGrade` (`:135`) | `BOA` | **Ninguém**: motor recebe `grade` mas nunca compara com `filter.minGrade` (`RideEvaluationEngine.kt:1255-1344`) | Seletor Média/Boa/Excelente/Extraordinária grava, sem efeito (bug §8.4) |

Chave do mapa: editor usa `spec.id` do catálogo (`SettingsScreen.kt:814-832`);
motor procura `PlatformCatalog.forPlatform(offer.platform)?.id ?: platform.name.lowercase()`
(`RideEvaluationEngine.kt:1296-1298`). Se o id remoto não casar com o spec
resolvido pelo enum (ex.: duas plataformas `OUTRA`, id renomeado), filtro salvo
nunca aplica.

### 1.6 Legados no construtor (28 campos) e chaves legadas espelhadas

Campos `robot*`/`rule2*`: `RideEvaluationEngine.kt:302-386`, todos
`@Deprecated`. **Nenhum é atribuído no `configFlow`** (`OverlayRobotConfigStore.kt:149-213`),
portanto após qualquer releitura valem os padrões do construtor, não o salvo.
Na escrita, `update()` deriva chaves legadas do **primeiro robô habilitado**
(ou primeiro da lista) e de faixas centrais (`:343-370`), sobrescrevendo o que
o cartão “Filtro de aceite” tentou gravar nos campos legados do objeto.

| Campo legado (padrão) | Chave espelhada / escrita | Leitura real | Uso atual |
|---|---|---|---|
| `robotMinPerKmBrl` 2,20 (`:305`) | `robot_min_per_km` (`:76`) = `targetPerKm` seguro (`:345`) | Só migração? Não: migração usa `target_km` (`:247`). Chave nunca lida | Nenhum (0 usos) |
| `robotMinPerHourBrl` 40 (`:308`) | `robot_min_per_hour` (`:77`) escrita 2×: alvo central (`:346`) depois 1º robô (`:350`, vence) | Nunca lida | Nenhum |
| `robotMinFareBrl` 10 (`:311`) | `robot_min_fare` (`:78`) = 1º robô (`:347`) | Migração R1 (`:250`) | Campo inócuo em Critérios (`SettingsCostsAndEvaluationPage.kt:227,284,898`): edita legado, motor usa `robots[].minFareBrl` |
| `robotMaxPickupKm` 3,0 (`:314`) | `robot_max_pickup_km` (`:79`) = 1º robô (`:348`) | Migração R1 (`:251`) | Critérios (`:218,281,895`) + fallback nota se nenhum robô habilitado (`RideEvaluationEngine.kt:828,1071`) — sempre 3,0 pós-releitura |
| `robotUseCustomFilters` `false` (`:317`) | `robot_use_custom_filters` (`:80`) = 1º robô (`:352`) | Migração R1 (`:258`) | Draft do cartão decorativo (`SettingsScreen.kt:209-210,694,912`; `RobotScreen.kt:169-170`) |
| `robotAcceptMaxPickupKm` 2,0 (`:320`) | `robot_accept_max_pickup_km` (`:81`) = custom do 1º robô (`:353`) | Migração custom R1 (`:262`) | Draft decorativo + fallback filtro plataforma |
| `robotAcceptMaxPickupMinutes` 8 (`:323`) | `robot_accept_max_pickup_minutes` (`:82`) = custom 1º robô (`:354`) | Migração (`:263`) | Draft decorativo; vira `maxPickupMinutes` oculto do filtro plataforma |
| `robotAcceptMinPerKmBrl` 2,50 (`:326`) | `robot_accept_min_per_km` (`:83`) = custom (`:355`) | Migração (`:259`) | Draft decorativo |
| `robotAcceptMinPerHourBrl` 45 (`:329`) | `robot_accept_min_per_hour` (`:84`) = custom (`:356`) | Migração (`:260`) | Draft decorativo |
| `robotAcceptMinProfitBrl` 8 (`:332`) | `robot_accept_min_profit` (`:85`) = custom (`:357`) | Migração (`:261`) | Draft decorativo |
| `robotMinAcceptGrade` `BOA` (`:335`) | `robot_min_accept_grade` (`:86`) = **`BOA` fixo** (`:358`) | Nunca lida | Seletor “nota mínima” decorativo (`SettingsScreen.kt:206-207,911`) |
| `robotMinPassengerRating` 4,50 (`:338`) | `robot_min_passenger_rating` (`:87`) = 1º robô (`:359`) | Migração R1 (`:253`) | Draft decorativo (duplica campo do robô) |
| `robotBlockBadNeighborhood` `true` (`:341`) | `robot_block_bad_neighborhood` (`:98`) = 1º robô (`:370`) | Migração (`:254`) | Draft decorativo (duplica robôs) |
| `robotBlockUnknownNeighborhood` `false` (`:344`) | `robot_block_unknown_neighborhood` (`:88`) = 1º robô (`:360`) | Migração (`:255`) | Draft decorativo |
| `robotRequireCompleteOfferData` `true` (`:347`) | `robot_require_complete_data` (`:89`) = 1º robô (`:361`) | Migração (`:256`) | Draft decorativo |
| `robotRequireExactCardRead` `true` (`:350`) | **sem chave** | — | Nenhum uso; real é `robots[].requireExactCardRead` |
| `rule2Enabled` `false` (`:353`), `rule2MinFareBrl` 10 (`:356`), `rule2MaxPickupKm` 2,0 (`:359`), `rule2MaxPickupMinutes` 8 (`:362`), `rule2MinPerKmBrl` 2,50 (`:365`), `rule2MinPerHourBrl` 45 (`:368`), `rule2MinProfitBrl` 8 (`:371`), `rule2MinAcceptGrade` `BOA` (`:374`), `rule2MinPassengerRating` 4,50 (`:377`), `rule2BlockBadNeighborhood` `true` (`:380`), `rule2BlockUnknownNeighborhood` `false` (`:383`), `rule2RequireCompleteOfferData` `true` (`:386`) | **sem chaves** | — | 12 campos mortos (0 usos); só incham snapshot JSON |

Chaves de controle/log na mesma DataStore:

| Chave | Tipo | Leitura/escrita | Sync |
|---|---|---|---|
| `config_version` (`OverlayRobotConfigStore.kt:36`) | Int | Leitura padrão 1 (`:132`); escrita grava 2 (`:298`) e depois 3 (`:381`, vence) em todo `update` | Não vai no snapshot como chave; só governa migração local |
| `robot_log_json` (`:107`) | String JSON `List<RobotCaptureEvent>` | `loadRobotLog` (`:216-219`), `saveRobotLog` trunca a `MAX_RING_EVENTS=250` (`:221-227`; `RobotRuntimeController.kt:274`). Comentário da chave diz 200, código usa 250 | S-NÃO; limpar log grava `[]` (`AppSectionsViewModel.kt:160-163`) |

`RobotCaptureEvent`: `RobotRuntimeController.kt:9-21`
(`id,timestampMillis,platformName,fareBrl,totalKm,durationMinutes,etaEstimated,action,reason,robotId?`).
ViewModel restaura no init e grava cada mudança de ids
(`AppSectionsViewModel.kt:149-157`). Ajustes mostra 10 crus
(`SettingsScreen.kt:951-1015`); aba Robô usa log traduzido/agrupado
(`RobotScreen.kt:749`; `SettingsRobotTabComponents.kt:406-524`).


---

## 2. Room — veículo, bairros e demais tabelas tocadas por Configurações

Banco: `rodanorte_local.db`, versão **7**, `exportSchema=false`, 11 entidades,
sem `fallbackToDestructiveMigration` (`data/local/RodaNorteDatabase.kt:10-37,179-187`).
DAOs: `data/local/RodaNorteDaos.kt`. Entidades: `data/local/RodaNorteEntities.kt`.

### 2.1 `vehicle_profiles` — tabela completa

Entidade `VehicleProfileEntity` (`RodaNorteEntities.kt:147-173`). Leitura:
`observeVehicleProfile(driverId): Flow<...?>` / `getVehicleProfileOnce`
(`RodaNorteDaos.kt:166-175`), exposta em
`DriverOperationsRepository.kt:214-215` e `SectionsUiState.vehicleProfile`
(`AppSectionsViewModel.kt:125,192,205,400`). Escrita de Configurações:
W-VEÍCULO com **REPLACE da linha inteira** — campo não passado pelo chamador
volta ao padrão do parâmetro do ViewModel (`AppSectionsViewModel.kt:1319-1334`),
não ao valor anterior, salvo odômetro (preserva se novo ≤0, `:1342,1355` aprox.
no bloco `saveVehicleProfile`). Sincronização: S-ROOM.

| Coluna Room (= campo) | Tipo/padrão entidade | Quem lê (cálculo/UI) | Quem escreve em Configurações / quando | Defeito/observação |
|---|---|---|---|---|
| `driverId` PK (`:149`) | String, sem padrão | Todas as consultas por motorista | Sessão atual (`AppSectionsViewModel.kt:1341`) | Trocar de conta no mesmo aparelho cria outra linha; config DataStore/bairros **não** são por conta |
| `vehicleModel` (`:150`) | String `""` | Perfil/Ajustes exibição (`ProfileScreen.kt:178-184`) | Campo Modelo, W-CUSTOS (`SettingsCostsAndEvaluationPage.kt:143,342`) | — |
| `plate` (`:151`) | String `""` | Exibição | Campo Placa, maiúsculas (`:144,343`); limite visual citado no estudo, sem trava no ViewModel além de trim/uppercase | — |
| `tankCapacityLiters` (`:152`) | Double 50 | Autonomia combustão (`FinancialEngine.kt:201-210`) | Tanque (`SettingsCostsAndEvaluationPage.kt:148-150,344`); mesmo em elétrico grava o rascunho de tanque | — |
| `referenceConsumptionKmPerL` (`:153`) | Double 0 | Eficiência combustão se sem medição (`FinancialEngine.kt:154-159`) | Consumo se combustão; se elétrico preserva anterior (`SettingsCostsAndEvaluationPage.kt:157-159,331-335,345`) | **Bug elétrico na leitura da tela**: rascunho sempre nasce desta coluna (`:158`), mesmo rotulado km/kWh |
| `dailyFixedCostBrl` (`:154`) | Double 0 | Fallback fixo mensal se detalhado=0 (`FinancialEngine.kt:254-263`) | Derivado `fixedMonthly/days` (`SettingsCostsAndEvaluationPage.kt:346`) | Duplica `financingMonthlyBrl`; quem lê prefere detalhado |
| `maintenanceCostPerKmBrl` (`:155`) | Double 0 | Manutenção/km se `maintenanceMonthlyBrl=0` (`FinancialEngine.kt:178-184`) | Campo Manutenção R$/km (`SettingsCostsAndEvaluationPage.kt:160-169,347`) | Salvar zera `maintenanceMonthlyBrl` (ver abaixo) |
| `updatedAtMillis` (`:156`) | Long agora | Ninguém decide por ele | Repositório carimba (`DriverOperationsRepository.kt:848`) | Não resolve conflito entre aparelhos |
| `propulsionType` (`:157`) | String enum `COMBUSTION/HYBRID/ELECTRIC` (`RodaNorteEntities.kt:42-50`), padrão `COMBUSTION` | Rótulos/eficiência/capacidade (`FinancialEngine.kt:121-210`), tela (`SettingsCostsAndEvaluationPage.kt:137-142`) | **Não editável nesta tela**: repassa o atual (`:348`); só outra tela/fluxo que chame `saveVehicleProfile` com outro valor muda | Híbrido é tratado como combustão no motor (`isElectric` só `ELECTRIC`, `FinancialEngine.kt:126`) |
| `currentOdometerKm` (`:158`) | Double 0 | Manutenção/indicadores; sincronizado por abastecimento/serviço (`DriverOperationsRepository.kt:514-533`) | Odômetro (`SettingsCostsAndEvaluationPage.kt:145-147,349`); 0/vazio mantém anterior no ViewModel | Não dá para corrigir para 0; correção para baixo só se >0 |
| `batteryCapacityKwh` (`:159`) | Double 60 | Autonomia elétrica (`FinancialEngine.kt:201-210`) | Bateria (`SettingsCostsAndEvaluationPage.kt:151-153,350`) | — |
| `referenceEfficiencyKmPerKwh` (`:160`) | Double 6,5 | Eficiência elétrica (`FinancialEngine.kt:154-159`) | Se elétrico grava consumo digitado; senão preserva (`:336-340,351`) | Tela não relê esta coluna (bug acima): reabrir mostra km/L antigo e salvar de novo pode gravar esse número como km/kWh |
| `tireCostPerKmBrl` (`:161`) | Double 0 | Pneus/km se `tiresYearlyBrl=0` (`FinancialEngine.kt:185-191`) | Campo “Pneus, desgaste e depreciação” inteiro cai aqui (`SettingsCostsAndEvaluationPage.kt:170-180,352`) | Mistura pneu+depreciação numa coluna |
| `depreciationPerKmBrl` (`:162`) | Double 0 | Soma desgaste (`FinancialEngine.kt:192-193`) | **Sempre 0** no salvar de Custos (`SettingsCostsAndEvaluationPage.kt:353`) | Detalhamento apagado; rascunho inicial soma pneu+depreciação (`:172-173`), então total se preserva, separação não |
| `fuelPricePerLiterBrl` (`:164`) | Double 0 | Preço configurado, mas **último abastecimento vence** (`FinancialEngine.kt:169-177`: `latestPrice ?: configuredPrice`; `latestPrice` vem de abastecimento ou fallback 5,80) | Preço gasolina **ou energia** na mesma coluna (`SettingsCostsAndEvaluationPage.kt:154-156,354`) | Nome “por litro” mesmo em R$/kWh; digitar pode não mudar custo se houver abastecimento/fallback |
| `financingMonthlyBrl` (`:165`) | Double 0 | Fixo detalhado (`FinancialEngine.kt:257-260`) | Recebe **todo** “Custos fixos mensais” (`SettingsCostsAndEvaluationPage.kt:355`) | Rótulo interno vira financiamento mesmo se era seguro/IPVA |
| `insuranceYearlyBrl` (`:166`) | Double 0 | Fixo detalhado /12 | **Sempre 0** ao salvar Custos (`:356`) | Apagado silenciosamente (antes somado no rascunho `:185-187`) |
| `ipvaYearlyBrl` (`:167`) | Double 0 | Idem | **Sempre 0** (`:357`) | Idem |
| `workDaysPerMonth` (`:168`) | Int 26 | Só fallback `dailyFixed*days` (`FinancialEngine.kt:261-262`) e rascunho fixo legado (`SettingsCostsAndEvaluationPage.kt:188-190`) | Dias do rascunho (`:358`), mesmo valor de `planned_work_days` | **Duplicação**: rateio real usa DataStore (`FinancialEngine.kt:272`), não esta coluna |
| `maintenanceMonthlyBrl` (`:170`) | Double 0 | Se >0, vence R$/km direto (`FinancialEngine.kt:180-184`) | **Sempre 0** ao salvar Custos (`SettingsCostsAndEvaluationPage.kt:359`) | Modelo mensal apagado; rascunho converte para R$/km (`:161-168`) com arredondamento de exibição |
| `tiresYearlyBrl` (`:171`) | Double 0 | Se >0, vence pneu/km (`FinancialEngine.kt:185-191`) | **Sempre 0** (`:360`) | Idem |
| `monthlyKm` (`:172`) | Double 3000 | Base de conversão mensal/anual (`FinancialEngine.kt:178`) | Recalculado `dias*horas*30`, mín. 100 (`SettingsCostsAndEvaluationPage.kt:329,361`) | Sobrescreve km mensal real/estimado anterior sem aviso; como mensal/anual são zerados, vira só base futura |

Resumo “CUSTO REAL ESTIMADO POR KM” da tela soma combustível+manutenção+
pneus/desgaste+outros+fixo/30 **sem respeitar** `includeFuel/Maintenance/Fixed`
(`SettingsCostsAndEvaluationPage.kt:245-260,922-958`), enquanto motor respeita
(`RideEvaluationEngine.kt:676-699`) e `FinancialEngine.resolveCostPerKm`
também (`FinancialEngine.kt:230-251`). Pode divergir do desconto real.

### 2.2 `neighborhood_rules` — tabela completa

Entidade `NeighborhoodRuleEntity` (`RodaNorteEntities.kt:137-145`), DAO
`RodaNorteDaos.kt:150-163`, fluxo `DriverOperationsRepository.kt:202-203`,
estado `AppSectionsViewModel.kt:119,195,211,394`.

| Coluna | Tipo/padrão | Quem lê | Quem escreve | Sync |
|---|---|---|---|---|
| `id` PK auto (`:139`) | Long 0=novo | Editar/excluir UI | Room; restauração mantém id do snapshot (`DriverOperationsRepository.kt:1407-1409`) | S-ROOM; colisão de id em banco vazio não ocorre, mas id de outro aparelho é preservado |
| `name` (`:140`) | String | Lista, match (`RideEvaluationEngine.kt:552-587`) | Manual (`SettingsScreen.kt:1105-1135`) ou automático ao ler card (`DriverOperationsRepository.kt:941-973`) | S-ROOM |
| `normalizedName` (`:141`) | String | Match normalizado (`RideEvaluationEngine.kt:573-586`) | `TextNormalizer.normalize` no upsert (`DriverOperationsRepository.kt:826-836`) | S-ROOM; sem índice único → duplicados por grafia/id diferentes possíveis |
| `riskLevel` (`:142`) | String `BOM/MEDIO/RUIM/DESCONHECIDO` (`RideEvaluationEngine.kt:21-26`) | Nota destino, bloqueios robô | Manual Bom/Médio/Ruim; automático `DESCONHECIDO` | S-ROOM; valor inválido→DESCONHECIDO na leitura |
| `notes` (`:143`) | String `""` | Lista | Motivo opcional | S-ROOM |
| `updatedAtMillis` (`:144`) | Long agora | Ninguém ordena por ele (ordem é nome, DAO `:152`) | Upsert carimba | S-ROOM |

Sem `driverId`, sem unicidade, exclusão imediata sem confirmação
(`SettingsScreen.kt:1217`), cadastro automático pode encher a lista (há
limpeza de lixo na abertura, `RodaNorteApp.kt:196` aprox. e
`DriverOperationsRepository.kt:993-1023`).

### 2.3 Outras tabelas Room (contexto de restauração/backup)

Não são “configuração”, mas entram no mesmo snapshot e condicionam a
restauração. Todas com `driverId` exceto bairros/mural.

| Tabela/entidade | DAO | No snapshot? | Relação com Configurações |
|---|---|---|---|
| `journeys` `JourneyEntity` (`RodaNorteEntities.kt:61-80`) | `JourneyDao` (`RodaNorteDaos.kt:10-56`) | Sim | Banco não-vazio bloqueia restauração completa; turno aberto inclui TOCADAS |
| `gps_track_points` (`:82-91`) | `GpsTrackDao` (`:58-65`) | **Não** | GPS ligado não restaura trilha |
| `fuelings` (`:93-107`) | `FuelingDao` (`:67-89`) | Sim | Último abastecimento vence preço/consumo configurados |
| `rides` (`:109-135`) | `RideDao` (`:91-148`) | Sim (REGISTRADA; TOCADA só com turno aberto) | Nota/qualidade gravadas com config da época |
| `maintenance_items/logs` (`:175-199`) | `MaintenanceDao` (`:177-205`) | Sim | Odômetro do veículo alimenta vencimento |
| `notifications` (`:201-210`) | `NotificationDao` (`:207-220`) | Não | Mural/notificações sincronizam separado; `isRead` local é resetado a cada sync que insere (REPLACE, `DriverOperationsRepository.kt:1211-1228`) |
| `mural_posts` (`:212-221`) | `MuralDao` (`:222-229`) | Não | Sem dono; posts antigos nunca são apagados localmente (só REPLACE por id) |
| `driver_expenses` (`:232-242`) | `ExpenseDao` (`:231-250`) | Sim | Conta para “banco vazio” da restauração |

### 2.4 Sessão/perfil/URL (`rodanorte_secure_session`)

`DriverProfile`: `core/security/SecureSessionStore.kt:31-46`.
`AuthenticatedSession`: `:56-61`. Chaves: `:68-84` (nomes de token omitidos
aqui por segurança; demais: `enc_driver_json`, `session_expires_at`,
`active_session_logged_in`, `failed_attempts`, `lockout_until`,
`https_base_url`, `enc_remembered_login`, legados de biometria).
Fluxos: `activeSessionFlow` (`:86-90`), `attemptStateFlow` (`:92-97`),
`configuredHttpsBaseUrlFlow` (`:99-102`, fallback `BuildConfig.RODANORTE_API_BASE_URL`).

| Campo | Origem | Quem lê em Configurações/Perfil | Escrita | Sync |
|---|---|---|---|---|
| `id, fullName, username, email, phone, city` | Login `driver` (`AuthRepository.kt:404-428`) | Perfil somente leitura (`ProfileScreen.kt:110-201`), Ajustes/Licença | Só login; cidade/região pode mudar local por GPS (`SecureSessionStore.kt:206-228`) | S-SESSÃO; sem endpoint de editar perfil no app |
| `subscriptionPlan/Status` | Login | “Assinatura Ativa” duplicada (`SettingsScreen.kt:1320-1365`; `ProfileScreen.kt:118-149`) — tela mostra ativa se `subscriptionStatus != null`, sem checar valor/expiração | Só login | S-SESSÃO; heartbeat não atualiza plano/status |
| `accountOrigin, role` | Login | Gate ADM/motorista | Só login | S-SESSÃO |
| `robotEnabled` (padrão `true`) | Login `driver.robotEnabled ?: true` (`AuthRepository.kt:419`), heartbeat (`:842-844`) | Interruptor em série do auto-tap (`RodaNorteAccessibilityService.kt:578,644-655`), subtítulo Ajustes (`SettingsScreen.kt:371-375`) | W-PAINEL na sessão cifrada | S-PAINEL→APP; não vai no snapshot |
| `focusLatitude/Longitude,lastDetectedAddress` | GPS local | Radar/Home | `updateDriverRegion` | S-NÃO (só sessão local) |
| `https_base_url` | Bootstrap do túnel, login/servidor, Admin | `SectionsUiState.configuredHttpsUrl` (`AppSectionsViewModel.kt:126,221,401`) mas **SettingsScreen recebe `onUpdateHttpsUrl` e nunca usa** (`SettingsScreen.kt:140`; nenhum outro uso no arquivo) | `AppSectionsViewModel.updateHttpsServerUrl` (`:1438-1448`) sem chamador em Ajustes; login/Admin têm UI própria | S-NÃO; limpar volta ao `BuildConfig` (`SecureSessionStore.kt:106-120`) |
| Tokens/expiração/tentativas | Login/refresh/heartbeat | Gate de sessão | `saveAuthenticatedSession/updateTokens/signOut` (`SecureSessionStore.kt:144-165,183-196,230-250`) | Logout apaga tokens+driver+login lembrado, mantém URL/tentativas |

### 2.5 `DaySessionStore`, runtime, catálogo remoto

| Item | Chave/estado | Quem lê/escreve | Sync |
|---|---|---|---|
| Dia exibido | `day_view_start_millis` Long (`DaySessionStore.kt:26,34-46`) | Fechar turno avança; ViewModel combina (`AppSectionsViewModel.kt:197,213,393`) | S-NÃO |
| Fechamento pendente | `pending_shift_close_journey_id` (`:27,48-60`) | Sync tenta `POST /shifts/close` antes do backup (`DriverOperationsRepository.kt:1229-1234`) | S-NÃO |
| Backup pendente | `pending_backup_reason` String (`:28-29,62-71`) | Toda escrita via repositório marca; sync/background/corrida limpa só em sucesso | S-NÃO; razão é sobrescrita pela última escrita |
| Limpeza TOCADAS | `pending_touched_cleanup` Boolean (`:30-31,73-84`) | Só limpa após turno+backup confirmados (`DriverOperationsRepository.kt:1243-1252`) | S-NÃO |
| Importação TOCADAS | `touched_import_journey_id` (`:32,90-100`) | Evita reimportar por turno (`:1452-1455`) | S-NÃO |
| Hard-lock | `RobotRuntimeState.isHardLocked/lockedPlatform*` (`RobotRuntimeController.kt:23-38`), SharedPreferences `rodanorte_robot_lock` | Acessibilidade trava, UI destrava; app restaura e espelha estado (`RodaNorteApp.kt:198-210` aprox.) | S-NÃO |
| Contadores hoje | `totalOffersSeenToday/totalAutoAcceptedToday/totalBlockedByGatesToday` (`RobotRuntimeController.kt:35-37`) | Cards Robô/Ajustes | S-NÃO; zeram com processo (sem data persistida) |
| Catálogo plataformas | `remoteSpecs` volátil (`PlatformCatalog.kt:48-56`); spec: `id,name,platform,packageName,keywords,defaultMode,min/maxFare,active` (`:10-35`) | Acessibilidade resolve pacote/nome (`:58-113`), telas listam | S-PAINEL→APP via `GET /platforms`; heartbeat também devolve `platforms`, mas DTO do app ignora esse campo |


---

## 3. ViewModels, UiState, fluxos e concorrência

### 3.1 Quem alimenta Settings/Profile/Robot/Card

Não há ViewModel de Settings/Profile/Robot/Card. Um único
`AppSectionsViewModel` (1.496 linhas) alimenta todas as seções;
`HomeViewModel` duplica metas/GPS/destravar; `AdminViewModel` mexe na captura;
`LoginViewModel` dispara restauração pós-login.

| Peça | Estado/fluxo | Fonte → transformação → UI | Escrita |
|---|---|---|---|
| `SectionsUiState` (`AppSectionsViewModel.kt:91-131`) | Data class imutável; campos de config: `driver:92`, `neighborhoodRules:119`, `overlayRobotConfig:120`, `robotRuntime:121`, `muralPosts:123`, `notifications:124`, `vehicleProfile:125`, `configuredHttpsUrl:126`, `isOnline:127`, `isSyncingMural:128`, feedback `:129-130` | Montado em `combine` final (`:262-406`) | Composables recebem callbacks; não acessam repositório (exceto Card chama serviço de overlay/permissões direto, `CardSettingsScreen.kt:245-250`) |
| `AppSectionsViewModel.uiState` (`:184-414`) | `StateFlow<SectionsUiState>`, `stateIn(WhileSubscribed(5000), initial=SectionsUiState())` (`:410-414`), `flowOn(Dispatchers.Default)` (`:409`) | `activeSessionFlow.flatMapLatest` (`:184-186`): sem sessão emite estado vazio padrão (config padrão, não a salva). Com sessão: `baseFlow` combina 9 fluxos Room/DataStore (`:188-218`: rides, journeys, fuelings, vehicle, mural, notifications, rules, config, dayStart), `prefsFlow` 9 (`:220-242`), manutenção 3 (`:244-250`), analytics 5 (`:252-260`), runtime (`:267`). **Qualquer** mudança (ex.: slider) recalcula métricas/calendário/heatmap/indicadores no combine (`:288-365`) | — |
| Estados locais do ViewModel | `MutableStateFlow`: período/modo/calendário/heatmap/radar/IA/mapas/sync mural/outcome/feedback (`:165-178`) | Entram nos combines | Métodos síncronos de seleção (`:502-582`) |
| Init do ViewModel | 3 `viewModelScope.launch` (`:145-158`) | Busca plataformas, restaura log, persiste log a cada mudança de ids | Sem tratamento de erro além de `runCatching` no log |
| `HomeViewModel` (`ui/home/HomeViewModel.kt:51-99,180`) | `StateFlow<HomeUiState>` próprio, também de `activeSessionFlow` | Duplica leitura de config/veículo/metas para Home | `updateMonthlyGoalConfig:482-503`, `setGpsJourneyTracking:581-587`, `unlockRobot:657-670` escrevem no mesmo store |
| `AdminViewModel` (`ui/admin/AdminViewModel.kt:26-56`) | `MutableStateFlow<AdminUiState>` combinado com captura do store (`:50-56`) | Overview ADM | Captura otimista + rollback (`:185-258`) |
| `RobotRuntimeController` | Singleton `MutableStateFlow<RobotRuntimeState>` (`RobotRuntimeController.kt:57-61`), updates via `_state.update` | Acessibilidade/overlay escrevem; UI coleta (`RobotScreen.kt:193-196` aprox.; também via SectionsUiState) | `recordCapture:206-238`, `beginRide:63-100`, `forceUnlock:104-136`, `restoreEvents:240-261`, `clearEvents:263-272`; anel 250 (`:274`) |
| `AppUpdateManager.downloadProgress` | `MutableStateFlow<Int>` 0–100 (`AppUpdateManager.kt:54-57`) | Card coleta (`AppUpdateSettingsCard.kt:65`) | Download atualiza (`AppUpdateManager.kt:120-144`) |
| `AuthRepository.accessBlockFlow` | `MutableStateFlow<AccessBlockInfo?>` (`AuthRepository.kt:103-106`) | Heartbeat → tela bloqueada | `reportHeartbeat:813-878` |
| Rascunhos Compose | `rememberSaveable`/`remember` por tela (Custos `:143-243`, Metas `:79-88`, Robô `SettingsScreen.kt:197-270`, Cartão abas/pending `CardSettingsScreen.kt:163-186`) | Nascem do `config/profile` recebido; chave de `remember` é o objeto inteiro em Custos (`rememberSaveable(profile/config)`) e campo isolado no Robô legado | Ver modelos de salvamento §0.2; rascunho não é fonte da verdade |

Navegação que liga tudo: `RodaNorteNavigation.kt:728-746` (Robot),
`:842-875` (Settings), `:877-891` (Profile), `:828-841` (Mural).
Atalhos Robô→Plataformas/Regras/Log e Perfil→Conta/Recursos/Veículo caem em
Settings genérico (`:738-740,879-880`); Perfil→Metas cai em Metrics
(`ProfileScreen.kt:161-166`, `RodaNorteNavigation.kt:880`). Não existe
parâmetro de página inicial em `SettingsScreen` (`SettingsScreen.kt:109-155`);
página/aba lembradas são `rememberSaveable` locais (`:167,261-270`).

### 3.2 Concorrência e escrita (o ponto frágil)

1. **`update()` não é atômico**: lê `getCurrent()` fora do `edit`, aplica
   transform, depois grava objeto inteiro (`OverlayRobotConfigStore.kt:294-297`).
   DataStore serializa `edit`, mas duas corrotinas podem ler o mesmo estado e
   a segunda sobrescrever a primeira por completo (69 chaves). Slider rápido,
   bolha, acessibilidade, heartbeat de captura e destravar competem sem Mutex.
2. **Captura do painel pode ser revertida**: `setAdminScreenCaptureAuthorized`
   grava 1 chave (`:230-234`), mas um `update()` iniciado antes regrava
   `admin_screen_capture_authorized` velho (`:372`) depois.
3. **Cada passo de slider = 72 atribuições** (`:297-382`) + `markBackupPending`
   (outra DataStore) + emissão de `configFlow` + recombine pesado do
   ViewModel. `pendingOpacity/Size/Duration/Quiet*` do Cartão
   (`CardSettingsScreen.kt:180-186`) são só registro local: `onValueChange`
   já chama `onUpdate` a cada passo (`:565-592,1262-1273,1327-1350`); não há
   debounce/`onValueChangeFinished`. Arrasto de posição idem (`:1057-1058`).
4. **Sem feedback de falha**: `updateOverlayConfig` descarta resultado e não
   captura exceção (`AppSectionsViewModel.kt:1106-1110`). Repositório só marca
   backup depois do `update` (`DriverOperationsRepository.kt:262-263`); se
   DataStore falhar, UI já mostrou o valor otimista do controle local/slider.
5. **Custos = 2 escritas sem transação** (Room + DataStore, §0.2). Se uma
   falhar, veículo e critérios divergem; feedback só cobre veículo.
6. **Cache de custos de 60 s**: oferta usa indicadores/regras cacheados
   (`DriverOperationsRepository.kt:146-160,677-702`); mudar veículo/bairro pode
   levar até 60 s para refletir no aceite, salvo mudança em
   preço fallback/horas/dias que invalida pela chave do cache (`:680-686`) —
   mas horas é campo † (sempre 8), então não invalida.
7. **Cache de config no serviço de acessibilidade**: coleta `configFlow`
   (`RodaNorteAccessibilityService.kt:171-179`) e usa `robotConfigCache`
   (`:578-585`); oferta pode usar config imediatamente anterior à escrita.
8. **Plataformas em memória volátil**: `remoteSpecs` é `@Volatile`
   (`PlatformCatalog.kt:48-56`), substituído inteiro a cada refresh; telas que
   já compuseram com lista vazia dependem de recomposição por outro estado.
9. **Log**: ViewModel grava log inteiro a cada evento novo
   (`AppSectionsViewModel.kt:152-157`); `distinctUntilChangedBy(ids)` evita
   regravar por contador, mas cada oferta reescreve até 250 eventos em JSON.
10. **Snapshot concorrente**: background, ciclo 5 min, corrida e fechamento
    podem subir snapshots simultâneos; painel é last-write-wins com guarda
    `clientUpdatedAt` (409 se existente for mais novo, §5). Dois aparelhos:
    snapshot inteiro sobrescreve, sem merge por campo.

Correção estrutural recomendada (detalhe em §8.12): transform dentro de
`edit` a partir de `Preferences` atuais ou Mutex no store + escrita só das
chaves alteradas; debounce/`onValueChangeFinished` nos sliders; resultado
propagado ao feedback.

---

## 4. Permissões Android relacionadas

Manifest: `app/app/src/main/AndroidManifest.xml:5-17` (permissões),
serviços `:56-83`, FileProvider `:85-93`, `allowBackup=false` (`:28`) com
regras que excluem só a sessão (`res/xml/backup_rules.xml`,
`data_extraction_rules.xml` — config/Room **não** vão para backup Android
porque `allowBackup=false`).
Snapshot: `SystemPermissionsSnapshot` 5 itens + `allCriticalGranted`
(`service/SystemPermissionsHelper.kt:14-27`); leitura `checkAll` (`:46-80`).
UI: `SettingsScreen.kt:1232-1315`, botão só se pendente
(`PermissionStatusRow`, `:1396-1430` aprox.); revalida em `ON_RESUME`
(`:188-197`).

| Permissão/capacidade | Manifest | Onde pede / intent | Fallback se negar |
|---|---|---|---|
| Localização fina+aproximada `ACCESS_FINE/COARSE_LOCATION` | `AndroidManifest.xml:8-9` | Ajustes: launcher múltiplo (`SettingsScreen.kt:176-180,1263-1275`); também Home/Radar/Rota | `hasLocationPermission` aceita qualquer uma (`SystemPermissionsHelper.kt:31-44`); GPS de jornada/radar degrada, config `use_gps_journey` continua ligável sem permissão. `openLocationSettings` (`:121-126`) existe mas Ajustes não usa (pede runtime direto; negado permanentemente, botão repete pedido sem abrir configurações do app) |
| Overlay `SYSTEM_ALERT_WINDOW` | `:10`; serviço specialUse `:62-70` | `ACTION_MANAGE_OVERLAY_PERMISSION` pacote (`SystemPermissionsHelper.kt:82-88`); Ajustes `:1283-1288`; Cartão “Testar” sem permissão abre a tela (`CardSettingsScreen.kt:245-250`); bolha Robô idem (`RobotScreen.kt:258-266` aprox.) | Cartão/bolha não aparecem; serviço retorna cedo (`RodaNorteOverlayService.kt:128-140,344,760,987,1092`); notificação continua |
| Notificações `POST_NOTIFICATIONS` | `:14` | Android 13+: launcher runtime (`SettingsScreen.kt:182-186,1289-1300`); antes: `ACTION_APP_NOTIFICATION_SETTINGS` (`SystemPermissionsHelper.kt:107-119`) | Snapshot exige permissão **e** notificações habilitadas (`:50-59`); notificador checa antes de postar (`service/RideOfferNotifier.kt:60,217`); horário silencioso é independente |
| Bateria/otimização `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | `:16` | `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` pacote, fallback lista (`SystemPermissionsHelper.kt:96-105`); Ajustes `:1301-1306` | Serviço pode ser morto pelo sistema; nenhum bloqueio na UI |
| Acessibilidade (leitura+gestos+screenshot) | Serviço exportado com `BIND_ACCESSIBILITY_SERVICE` (`AndroidManifest.xml:72-83`); config `res/xml/accessibility_service_config.xml:2-10` (`canPerformGestures`, `canRetrieveWindowContent`, `canTakeScreenshot`, timeout 400 ms) | `ACTION_ACCESSIBILITY_SETTINGS` genérico (`SystemPermissionsHelper.kt:90-94`); Ajustes `:1307-1312`. Detecção por string em `ENABLED_ACCESSIBILITY_SERVICES` (`:64-71`) | Sem acessibilidade: sem leitura/auto-aceite; app manual continua. Não há deep-link para o serviço específico |
| Instalar APK `REQUEST_INSTALL_PACKAGES` | `:17`; FileProvider cache/updates (`:85-93`, `res/xml/file_paths.xml`) | `canRequestPackageInstalls` + `ACTION_MANAGE_UNKNOWN_APP_SOURCES` pacote (`AppUpdateManager.kt:147-158`); card (`AppUpdateSettingsCard.kt:190-211,230-260`) | Download fica salvo; instalar pede permissão e retorna `PermissionRequired` (`AppUpdateManager.kt:160-183`) |
| Foreground service | `FOREGROUND_SERVICE`, `_SPECIAL_USE`, `_LOCATION` (`AndroidManifest.xml:11-13`); tipos nos serviços (`:60,66`) | Não pede ao motorista | Overlay usa specialUse (`RodaNorteOverlayService.kt:537`), localização usa location (`service/RodaNorteLocationService.kt:66`) |
| Internet/rede | `INTERNET`, `ACCESS_NETWORK_STATE` (`:5-6`) | Normal, sem pedido | Offline: sync/backup/update falham com mensagem; config local continua |
| Vibração | `VIBRATE` (`:15`) | Normal | `overlayVibrate` só controla uso |
| Biometria `USE_BIOMETRIC` | `:7` | **Ninguém pede/usa** (biometria removida; restam chaves legadas limpas no logout) | Permissão morta no Manifest |
| Background location | **Não declarada** | — | GPS só com app/serviço em foreground; não prometer rastreio em background |

---


## 5. Rede disparada por Configurações, Perfil, Robô, Cartão e rotinas ligadas

### 5.1 Regra geral: quase nenhuma configuração tem endpoint próprio

Não existe `GET/PUT /api/v1/settings`, `/config`, `/vehicle` ou
`/neighborhoods` no cliente Retrofit (`core/network/RodaNorteApiService.kt:395-508`)
nem nas rotas tocadas do painel. A configuração local só sai do aparelho dentro
do snapshot completo de backup (`PUT /api/v1/backup`, §6), exceto:

- dados que o painel manda para o app: perfil/licença/`robotEnabled`/captura no
  login e no heartbeat, catálogo de plataformas e release OTA;
- captura/candidato de plataforma, que são diagnóstico, não configuração;
- mural/notificações e sincronizações operacionais, que compartilham o mesmo
  ciclo do backup pendente;
- Admin no app, que tenta rotas `/api/v1/admin/*` inexistentes no painel (§5.4).

Autenticação das rotas do motorista é o token do app aplicado pelo cliente
HTTPS; as rotas do painel marcadas `requireAppToken`/`denyIfBlocked` recusam
token ausente/inválido ou motorista bloqueado. Update e catálogo têm leitura
pública no painel, mas o app só chama update se houver URL HTTPS configurada
válida (`core/update/AppUpdateManager.kt:63-75`) e plataformas se houver URL
válida e internet (`data/repository/DriverOperationsRepository.kt:1061-1066`).

### 5.2 Ações do motorista e chamadas resultantes

| Ação/origem | Chamada | Payload enviado | Resposta esperada pelo app | Efeito local / observação |
|---|---|---|---|---|
| Abrir Configurações → Atualizações; card monta e chama `checkForUpdate` (`ui/sections/AppUpdateSettingsCard.kt:76-92`); botão “Verificar novamente” repete | `GET /api/v1/app/latest` em prod ou `GET /api/v1/app/latest-dev` em DEV (`core/network/RodaNorteApiService.kt:413-417`; escolha em `AppUpdateManager.kt:75`) | Sem body | `AppReleaseDto{version,fileName,sizeBytes,sha256,changelog,forceUpdate,downloadUrl,publishedAt}` (`RodaNorteApiService.kt:50-59`) | 404 = “nenhuma versão”; `version <= VERSION_CODE` = atualizado; maior = disponível (`AppUpdateManager.kt:76-106`). Sem URL, erro manda para “Configurações → Conexão Backend HTTPS”, campo que não existe em Settings (§8.14) |
| Baixar atualização no card | `GET downloadUrl` retornado; se vazio, fallback **`/api/v1/app/latest.apk` mesmo em DEV** (`AppUpdateManager.kt:109-130`) | Sem body; baixa para `cacheDir/updates`, apagando downloads anteriores e sanitizando o nome (`:111-119`) | Bytes do APK; progresso em `StateFlow<Int>` (`:54-57,120-130`) | SHA-256 só é conferido se vier preenchido (`:132-138`) e lendo o APK inteiro com `readBytes()`. Painel prod serve arquivo local ou banco/Supabase com `no-store` (`painel/server/app.ts:7211-7267`); DEV só arquivo local (`:7300-7317`) |
| Instalar atualização | Nenhuma rede | Intent `ACTION_VIEW` com URI FileProvider e MIME APK (`AppUpdateManager.kt:160-183`) | `Started`, `PermissionRequired` ou `Failed` | Sem `REQUEST_INSTALL_PACKAGES`, abre `ACTION_MANAGE_UNKNOWN_APP_SOURCES` (`:147-158`); card revalida em `ON_RESUME` (`AppUpdateSettingsCard.kt:65-74`) |
| Abrir Perfil ou Licença | **Nenhuma** | — | — | Usa `DriverProfile` local da sessão. `GET /api/v1/driver/me` existe no cliente (`RodaNorteApiService.kt:442-443`) e no painel (`painel/server/app.ts:5111-5157`), mas não tem chamador no app; plano/status/foto/`robotEnabled` não refrescam ao abrir |
| Logout no Perfil | `POST /api/v1/auth/logout` se online e URL válida (`data/repository/AuthRepository.kt:903-913`; cliente sem body em `RodaNorteApiService.kt:405-406`) | **Sem body** | `Response<Unit>` ignorado (`runCatching`) | Limpa sessão local sempre. Painel só revoga refresh se `refreshToken` vier no body (`painel/server/app.ts:5089-5097`), logo o refresh **não é revogado** pelo app atual. Config/Room/DaySession/log permanecem |
| Botão sincronizar no Mural (`ui/sections/MuralScreen.kt:54,94`) → `AppSectionsViewModel.syncMural` (`ui/sections/AppSectionsViewModel.kt:1450-1457`) | Sequência inteira de `syncMuralAndNotifications` (`DriverOperationsRepository.kt:1184-1268`): sync pendências → mural → notificações → fechar turno pendente → backup pendente → limpeza TOCADAS | Ver linhas abaixo | `OperationFeedback` | Não é só mural: é o principal dreno de backup pendente. Falha de parse em mural/notificações aborta antes de turno/backup (§8.15) |
| Pendências operacionais no sync | `POST /api/v1/journeys/sync`, `POST /api/v1/fuelings/sync`, `POST /api/v1/rides/sync` (`RodaNorteApiService.kt:445-452`; envio em `DriverOperationsRepository.kt:1547-1625` aprox.) | DTOs com `localId` e campos da jornada/abastecimento/corrida; motorista vem do token no painel | `Response<Unit>`; sucesso marca `syncStatus=SYNCED` local | Painel: rides `painel/server/app.ts:6251`, journeys `:6342`, fuelings `:6382`. Falha individual conta `failed`, não impede as próximas etapas do sync |
| Mural no sync | `GET /api/v1/mural` (`RodaNorteApiService.kt:465-466`) | Sem body | Cliente espera `List<MuralPostDto>` raiz (`:248-256`) | **Contrato quebrado:** painel retorna `{items:[...]}` com colunas cruas (`painel/server/app.ts:6688-6691`). Se parseasse, só insere se lista não vazia; post removido no painel nunca some local |
| Notificações no sync | `GET /api/v1/notifications` (`RodaNorteApiService.kt:468-469`) | Sem body | Cliente espera `List<NotificationDto>` raiz (`:259-265`) | **Contrato quebrado:** painel retorna `{items:[...]}` (`painel/server/app.ts:6693-6700`). Se parseasse, reinsere com `isRead=false` (`DriverOperationsRepository.kt:1211-1228`), podendo ressuscitar lida |
| Fechar turno pendente dentro do sync | `POST /api/v1/shifts/close` (`RodaNorteApiService.kt:462-463`; montagem `DriverOperationsRepository.kt:1502-1545`) | `ShiftCloseDto{journeyLocalId, summary, snapshot}` (`RodaNorteApiService.kt:240-245`); `summary` inclui `financialConfig` = config inteira e `snapshot` é string JSON do snapshot completo | `BackupAckDto{ok,updatedAt}` (`:234-238`) | Painel grava histórico idempotente por motorista+turno, retenção 30, sem alterar snapshot principal (`painel/server/app.ts:6612-6686`) |
| Backup pendente dentro do sync/background/corrida | `PUT /api/v1/backup` (`RodaNorteApiService.kt:458-459`; envio `DriverOperationsRepository.kt:1307-1355`) | `BackupUploadDto{schemaVersion=1, reason, clientUpdatedAt=exportedAtMillis, snapshot="<JSON string>"}` (`RodaNorteApiService.kt:218-224`) | `BackupAckDto{ok,updatedAt}`; 409 = servidor tem mais novo | Detalhe e riscos em §6. Mudar config só marca pendência; não chama isto na hora |
| Login com credenciais/licença | `POST /api/v1/auth/login` (`RodaNorteApiService.kt:399-400`) | `LoginRequestDto{identifier,password,portalType,devicePlatform,appVersion,licenseKey?,hwid?}` (`:12-22`) | `LoginResponseDto{accessToken,refreshToken?,expiresInSeconds=3600,driver}` (`:78-83`); driver em `:62-75` | Persiste sessão e captura (`AuthRepository.kt:400-433`). Painel retorna `expiresIn:3600`, não `expiresInSeconds`; padrão do DTO mascara a divergência (`painel/server/app.ts:4938-4960` aprox.) |
| Validar chave de licença | `POST /api/v1/auth/license-check` (`RodaNorteApiService.kt:425-429`) | `LicenseCheckRequestDto{licenseKey,hwid,deviceCode?}` (`:105-109`) | `LicenseCheckResponseDto{valid,keyPrefix,plan,expiryTs,seats,boundDevices,boundToThisDevice,needsRegistration,deviceConflict,deviceOwner,driver,robotEnabled}` (`:125-138`) | Fluxo de ativação/login, não da página Licença. Painel alinhado, incluindo conflito de aparelho (`painel/server/app.ts:5273-5358`) |
| Registrar com licença | `POST /api/v1/auth/register` (`RodaNorteApiService.kt:431-435`) | DTO de registro com chave, HWID, usuário, senha, nome, e-mail, telefone | `LoginResponseDto` | Painel em `painel/server/app.ts:5360`. Depois do login, restauração é disparada pelo callback de sessão pronta (`ui/navigation/RodaNorteNavigation.kt:428-436`) |
| Recuperar senha | `POST /api/v1/auth/password-recovery` (`RodaNorteApiService.kt:419-423`) | `{identifier}` (`:91-93`) | `{accepted,message,recoveryChannel}` (`:96-100`) | Painel sempre aceita e manda para suporte admin (`painel/server/app.ts:5099-5109`); não envia e-mail/código por essa rota |
| Resetar acesso | `POST /api/v1/auth/reset-access` (`RodaNorteApiService.kt:437-440`; chamador `AuthRepository.kt:597`) | DTO de reset do app | App espera resposta de sucesso | Painel sempre retorna 403 `RESET_ADMIN_ONLY` (`painel/server/app.ts:5651-5660`): fluxo do app nunca conclui por essa rota |
| Refresh de token | `POST /api/v1/auth/refresh` (`RodaNorteApiService.kt:402-403`; `AuthRepository.kt:880-902`) | `RefreshTokenRequestDto{refreshToken}` **sem HWID** (`RodaNorteApiService.kt:86-88`) | `LoginResponseDto` | Painel exige `refreshToken` **e** HWID; sem HWID retorna 400 `HWID_REQUIRED` (`painel/server/app.ts:4963-4975`). Como está, refresh tende a falhar sempre |
| Heartbeat automático ~60 s | `POST /api/v1/report` (`RodaNorteApiService.kt:409-410`; loop `RodaNorteNavigation.kt:357-365`; envio `AuthRepository.kt:813-878`) | `ReportRequestDto{appVersion,versionCode,deviceCode?}` (`RodaNorteApiService.kt:25-29`); app não manda telemetria extra | `ReportResponseDto{ok,token,blocked,blockCode,blockMessage,forceUpdate,robotEnabled,screenCaptureAuthorized}` (`:37-47`) | Aplica bloqueio, `robotEnabled`, captura e rotação de token; 401 chama logout local, 403 bloqueia, falha de rede preserva bloqueio anterior. Painel devolve muito mais (`platforms`, `robotPolicy`, prints, flags, config global) que o DTO ignora (`painel/server/app.ts:5955-6103`) |
| Refresh de plataformas | `GET /api/v1/platforms` (`RodaNorteApiService.kt:475-476`; `DriverOperationsRepository.kt:1061-1106`) | Sem body; com token, painel filtra plataformas do motorista; sem token, catálogo ativo (`painel/server/app.ts:6233-6249`) | `{items:[PlatformLogoDto]}` (`RodaNorteApiService.kt:318-333`) | Mapeia `mode="auto"`→AUTO, qualquer outro→MANUAL; keywords por `|,;`, mínimo 3 chars. Não persiste catálogo. Disparos: init do ViewModel (`AppSectionsViewModel.kt:145-158`), ciclo 5 min (`RodaNorteNavigation.kt:378-402`) e outros refreshes pontuais |
| Upload de print de oferta | `POST /api/v1/captures` (`RodaNorteApiService.kt:479-480`; `DriverOperationsRepository.kt:1108-1148`) | `CaptureUploadRequestDto{platformName,fareBrl,totalKm,durationMinutes,action,reason,capturedAtMillis,width,height,imageJpegBase64}` (`:362-373`) | `Response<Unit>`; app só olha sucesso/fracasso | App só tenta se `adminScreenCaptureAuthorized` local. Painel exige token, não bloqueado, consentimento diagnóstico e prints habilitados, limite ~1,5 MB e retenção 300 (`painel/server/app.ts:5736-5780`); 403 é silencioso no app |
| Candidato de plataforma nova | `POST /api/v1/platform-candidates` (`RodaNorteApiService.kt:483-487`; `DriverOperationsRepository.kt:1150-1182`) | `PlatformCandidateUploadRequestDto{packageName,appLabel,rawText,fareBrl,totalKm,durationMinutes,capturedAtMillis,width,height,imageJpegBase64?}` (`:376-387`) | `Response<Unit>` | Painel exige token, não bloqueado e consentimento diagnóstico; imagem exige prints habilitados (`painel/server/app.ts:5662-5734`) |
| Extração IA de oferta | `POST /api/v1/ai/offer-extract` (`RodaNorteApiService.kt:489-492`) | `{text}` truncado a 4.000 chars no repositório | `{ok,model,latencyMs,extraction}` | Não é configuração; painel em `painel/server/app.ts:6202`. Não decide aceite |
| Health | `GET /api/v1/health` (`RodaNorteApiService.kt:396-397`) | Sem body | DTO espera `timestamp: Long?` (`:268-272`) | Sem chamador localizado no app. Painel retorna `timestamp` ISO string (`painel/server/app.ts:4476-4482`); se alguém chamar, parse pode falhar |
| Foto de perfil | App **não chama** | — | — | Painel tem `PUT /api/v1/driver/photo` com `photoBase64` até 2 MB (`painel/server/app.ts:5159-5178`); cliente Retrofit não declara a rota |

### 5.3 Gatilhos automáticos que afetam Configurações sem toque do motorista

| Gatilho | Periodicidade/condição | Chamada | Consequência para config |
|---|---|---|---|
| Heartbeat | A cada 60 s com sessão não-dev (`RodaNorteNavigation.kt:357-365`) | `POST /api/v1/report` | Pode mudar captura, `robotEnabled`, bloqueio e token; não muda regras do robô/cartão/custos |
| Ciclo de dados | 5 s após sessão e depois a cada 5 min (`RodaNorteNavigation.kt:378-402`) | `GET /platforms` + `syncMuralAndNotifications` | Atualiza catálogo volátil e tenta drenar backup pendente; bug mural pode bloquear backup |
| App vai para background | `ON_STOP`, logado e não-dev (`RodaNorteNavigation.kt:335-352`) | `PUT /backup` com `reason="app_background"` incondicional | Última chance de subir config antes de desinstalar; se snapshot for recusado por “sem dados” ou 409, pendência/erro não aparece para o motorista |
| Corrida registrada/aceita | Evento no repositório | `scheduleBackup` em background | Sobe snapshot com config atual mesmo se a mudança foi só de configuração anterior |
| Pós-login | Callback `onSessionReady` (`RodaNorteNavigation.kt:428-436`) | `GET /backup` via restauração/importação TOCADAS | Pode restaurar config só se banco estiver “vazio” (§6) |
| Abertura/foreground/periódico update | Boot, segundo bloco imediato e loop 15 min (`RodaNorteApp.kt:143-230` aprox.) | `GET /app/latest` ou `/latest-dev` | Notifica update; há verificações iniciais redundantes. Não baixa/instala sozinho |
| Bootstrap de endpoint | Abertura do app (`RodaNorteApp.kt:143-150` aprox.) | Busca URL vigente do túnel/servidor e grava `https_base_url` | Pode trocar a base de todas as chamadas; Settings não expõe esse campo |
| Assinatura do APK inválida | Abertura (`RodaNorteApp.kt:184-195` aprox.) | Nenhuma rede; escrita local | Força `autoAcceptEnabled=false` direto no store, sem marcar backup |

### 5.4 Admin no app × painel: rotas incompatíveis

| App chama | Painel expõe | Resultado esperado |
|---|---|---|
| `GET /api/v1/admin/overview` (`RodaNorteApiService.kt:471-472`; `AuthRepository.kt:658`) | `GET /api/admin/overview` com sessão admin/permissão (`painel/server/app.ts:1311`) | 404/contrato incompatível no app ADM |
| `POST /api/v1/admin/drivers` (`RodaNorteApiService.kt:494-497`; `AuthRepository.kt:684`) | `POST /api/admin/drivers` com admin+CSRF (`painel/server/app.ts:1678`) | Criar motorista pelo app não alcança a rota real |
| `POST /api/v1/admin/mural` (`RodaNorteApiService.kt:499-502`; `AuthRepository.kt:712`) | `POST /api/admin/mural` com admin+CSRF (`painel/server/app.ts:4127`) | Publicar mural pelo app não alcança a rota real |
| `POST /api/v1/admin/capture-policy` (`RodaNorteApiService.kt:504-507`; `AuthRepository.kt:731-758`) | `POST /api/admin/capture-policy` com admin+CSRF+permissão devices (`painel/server/app.ts:3700-3741`) | Toggle ADM não aplica no servidor. Pior: se URL inválida/offline, app retorna sucesso “modo local ADM” (`AuthRepository.kt:736-739`), mascarando não aplicação remota |

Correção exata: criar no painel rotas `/api/v1/admin/*` autenticadas pelo token
Ed25519 do app com papel ADMIN e mesmos DTOs, **ou** mudar o app para o fluxo
admin web com sessão/CSRF. Não basta trocar o prefixo no Retrofit, porque
`/api/admin/*` espera cookie/sessão admin e CSRF, não o token do motorista.

### 5.5 Painel: rotas tocadas, fonte da verdade e divergências de DTO

| Rota painel | Linha | Fonte/efeito | Divergência relevante |
|---|---:|---|---|
| `GET /api/v1/health` | `painel/server/app.ts:4476-4482` | Retorna status/serviço/timestamp ISO | DTO app espera timestamp numérico; sem chamador |
| `POST /api/v1/auth/login` | `:4489` | Valida credencial/licença/HWID, cria device/refresh, retorna driver com `robotEnabled`, captura, prints e policy | Retorna `expiresIn`, app lê `expiresInSeconds` com padrão 3600 |
| `POST /api/v1/auth/refresh` | `:4963` | Exige refresh+HWID, rotaciona refresh, valida aparelho/licença | App não manda HWID; resposta também usa `expiresIn` |
| `POST /api/v1/auth/logout` | `:5089-5097` | Revoga refresh somente se body trouxer token | App manda sem body |
| `POST /api/v1/auth/password-recovery` | `:5099-5109` | Aceita e encaminha ao suporte | Não é recuperação automática |
| `GET /api/v1/driver/me` | `:5111-5157` | Retorna colunas snake + camel parciais, prints, policy, bloqueio | Não retorna `robotEnabled`/`screenCaptureAuthorized` com esses nomes; DTO app usaria padrões se fosse chamado |
| `PUT /api/v1/driver/photo` | `:5159-5178` | Grava `photo_b64` do motorista do token | App não declara/chama |
| `POST /api/v1/auth/license-check` | `:5273-5358` | Valida chave, seats, vínculo e conflito | Alinhado ao DTO; `robotEnabled` vem da licença |
| `POST /api/v1/auth/register` | `:5360` | Cria/redefine conta a partir da chave e vincula HWID | Depois exige login/restauração normais |
| `POST /api/v1/auth/reset-access` | `:5651-5660` | Sempre 403 admin-only | App tem fluxo esperando sucesso |
| `POST /api/v1/platform-candidates` | `:5662-5734` | Registra candidato; print só com prints habilitados | Consentimento diagnóstico é gate extra não modelado na config |
| `POST /api/v1/captures` | `:5736-5780` | Insere print, mantém 300 | Gates: token, não bloqueado, consentimento, prints; app só conhece captura local |
| `POST /api/v1/report` | `:5955-6103` | Atualiza device/driver, retorna token, bloqueio, plataformas, policy, captura/prints, forceUpdate e config global | App ignora plataformas/policy/prints/config global; config global do painel não alimenta `RideEvaluationConfig` |
| `GET /api/v1/platforms` | `:6233-6249` | Catálogo dinâmico; com token filtra por motorista | Resposta `{items,version,source}`; DTO app só lê `items` |
| `GET /api/v1/backup` | `:6421-6547` | Snapshot salvo ou recuperação server-side; mescla TOCADAS do turno aberto | Recuperação sem snapshot retorna `config=null`, `vehicleProfile=null`, `neighborhoods=[]` |
| `PUT /api/v1/backup` | `:6549-6610` | Um snapshot por motorista, last-write-wins com 409 | Não interpreta config; limite 8 MB em `parseSnapshotPayload` (`:149-176`) |
| `POST /api/v1/shifts/close` | `:6612-6686` | Histórico de turno idempotente, retenção 30 | Não substitui snapshot principal |
| `GET /api/v1/mural` | `:6688-6691` | `{items}` colunas cruas, limite 20 | Cliente espera lista DTO raiz |
| `GET /api/v1/notifications` | `:6693-6700` | `{items}` colunas cruas por motorista, limite 50 | Cliente espera lista DTO raiz |
| `GET /api/v1/app/latest` | `:7176-7209` | Maior release prod excluindo `RodaNorte-DEV-%` | Inclui `versionName`, DTO app ignora |
| `GET /api/v1/app/latest.apk` | `:7211-7267` | Arquivo local ou banco/Supabase, `no-store` | Fallback do app usa esta rota mesmo em DEV se `downloadUrl` vazio |
| `GET /api/v1/app/latest-dev` | `:7269-7298` | Tabela dev | Canal separado; regra DEV antes de prod continua manual |
| `GET /api/v1/app/latest-dev.apk` | `:7300-7317` | Só arquivo local | Sem fallback banco/Supabase como prod |
| `POST /api/admin/capture-policy` | `:3700-3741` | Por motorista atualiza `diagnostic_on` de todos devices; sem motorista atualiza todos flags existentes | App chama `/api/v1/admin/capture-policy`, inexistente |


---

## 6. Backup, snapshot JSON e restauração

### 6.1 O que entra e o que não entra

`AccountSnapshot` é sempre `schemaVersion = 1`
(`data/repository/DriverOperationsRepository.kt:97-109`). A montagem lê Room +
config atual em `buildAccountSnapshot` (`:1281-1304`).

| Entra no snapshot | Origem | Restauração |
|---|---|---|
| `journeys` | `journeyDao.getAllJourneysOnce(driverId)` | Insere com `driverId` reescrito para a conta atual (`:1391-1395` aprox.) |
| `rides` | Todas `REGISTRADA`; `TOCADA` só se houver turno `ACTIVE/PAUSED` (`:1283-1295` aprox.) | Insere com dono reescrito; IDs locais originais preservados |
| `fuelings`, `expenses` | DAOs por motorista | Dono reescrito; IDs preservados |
| `vehicleProfile` | `vehicleProfileDao.getVehicleProfileOnce(driverId)` (`:1298`) | Upsert REPLACE com dono reescrito |
| `neighborhoods` | `neighborhoodRuleDao.getRulesOnce()` (`:1299`), todos do aparelho | Insere com ID original e sem dono; pode sobrescrever regra existente de outra conta |
| `maintenanceItems`, `maintenanceLogs` | DAOs por motorista | Dono reescrito |
| `config` | `overlayRobotConfigStore.getCurrent()` (`:1302`), objeto inteiro de 90 campos | `update { restored.copy(autoAcceptEnabled=false) }` (`:1418-1423`); na releitura, campos sem chave lida voltam ao padrão |

Não entra: sessão/tokens, URL HTTPS, `DaySessionStore`, log do robô,
hard-lock, catálogo de plataformas, permissões Android, foto de perfil,
mural/notificações, trilhas GPS (`gps_track_points`), estado de sync pendente.
Portanto “restaurar conta” não restaura aparelho pronto: motorista precisa
logar, conceder permissões, baixar catálogo e religar auto-aceite manualmente.

### 6.2 Upload: quando sobe, payload e recusas

| Etapa | Regra exata |
|---|---|
| Marcar pendência | Escrita via repositório grava `pending_backup_reason` (`DaySessionStore.kt:28-29,62-71`): config=`settings`, veículo=`vehicle`, bairro=`neighborhood`/`neighborhood_delete`, etc. Escrita direta de serviço no store não marca |
| Drenar pendência | Ciclo 5 min/mural, background incondicional, corrida registrada/aceita e fechamento de turno (§5.3) |
| Montar | `buildAccountSnapshot(driverId)` lê tudo de novo; não há diff por campo |
| Recusa local “sem dados” | Se journeys/rides/fuelings/expenses/maintenance vazios **e** `vehicleProfile=null`, retorna erro mesmo havendo config/bairros (`DriverOperationsRepository.kt:1319-1329` aprox.). Conta nova que só configurou robô/cartão/metas pode nunca subir backup |
| Serializar | Moshi reflexivo `KotlinJsonAdapterFactory` (`:1271-1278`); nomes JSON são nomes Kotlin de campos/entidades/enums |
| Enviar | `PUT /api/v1/backup` com `snapshot` como **string JSON**, `clientUpdatedAt=exportedAtMillis` (`:1330-1337`) |
| Painel validar | `parseSnapshotPayload` aceita objeto ou string JSON de objeto, limite 8 MB UTF-8 (`painel/server/app.ts:149-176`); app não pré-valida tamanho |
| Painel gravar | Um `driver_snapshots` por motorista; `schemaVersion` inteiro positivo, sem impor versão conhecida; `reason` truncado a 32 (`painel/server/app.ts:6549-6610`) |
| Conflito | Last-write-wins por relógio do cliente: se existente `client_updated_at > clientUpdatedAt`, 409. App transforma em erro e não limpa pendência no ciclo; pode repetir até o snapshot local ficar “mais novo” |
| Dois aparelhos | Sem merge: snapshot inteiro de um sobrescreve o outro. Relógio adiantado pode vencer dado realmente mais recente |

### 6.3 Download/restauração: regra do banco “vazio”

`restoreAccountSnapshot` (`DriverOperationsRepository.kt:1357-1431`) só restaura
completo se **todas** estas contagens globais forem zero: rides, journeys,
fuelings e expenses (`:1360-1365` aprox.). Ele não considera vehicle,
neighborhoods, maintenance nem config existentes.

| Situação local | Comportamento |
|---|---|
| Banco “vazio” pelos 4 contadores | `GET /api/v1/backup`; 404 vira sucesso “conta nova”; snapshot é parseado via `Any` → JSON → `AccountSnapshot` (`:1377-1390` aprox.) |
| Snapshot completo | Room em transação (`database.withTransaction`, `:1391-1417` aprox.); depois config fora da transação com `autoAcceptEnabled=false` |
| Banco não vazio | Não restaura config/veículo/bairros/manutenção; só tenta importar TOCADAS faltantes do turno aberto (`importMissingTouchedRides`, `:1444-1500` aprox.) |
| Sem turno aberto no caminho TOCADAS | Retorna sucesso “nada a importar”, mesmo se config do servidor for diferente |
| Recuperação server-side sem snapshot | Painel monta snapshot de rides/journeys/fuelings canônicos com `vehicleProfile=null`, `neighborhoods=[]`, `config=null` (`painel/server/app.ts:6440-6540` aprox.); config não volta nesse caminho |
| Snapshot com config antiga | `adminScreenCaptureAuthorized` restaurado pode ficar velho até login/heartbeat; `robots[].enabled` volta como estava, só o gate global nasce desligado |
| IDs | IDs Room originais são preservados; dono é reescrito nas entidades com `driverId`, mas bairro não tem dono e usa REPLACE por ID |

Riscos práticos:

1. Motorista troca de aparelho, abre o app, registra uma corrida/abastecimento
   antes da restauração concluir e o banco deixa de estar “vazio”: config,
   veículo e bairros do servidor não são mais restaurados automaticamente.
2. Outra conta já usou o aparelho e deixou veículo/bairros/manutenção, mas
   apagou rides/journeys/fuelings/expenses: restauração completa pode
   sobrescrever veículo/bairros/manutenção por REPLACE.
3. Config-only não sobe (§6.2), então a primeira configuração caprichada do
   robô pode não existir no servidor se o motorista ainda não trabalhou.
4. Snapshot grande falha por 8 MB sem aviso preventivo no app; pendência fica
   repetindo no ciclo/background.
5. `schemaVersion` do snapshot não é validado de forma efetiva na restauração;
   o app tenta parsear e qualquer incompatibilidade vira erro genérico.

### 6.4 Fechamento de turno não é backup principal

`closeShiftPackage` (`DriverOperationsRepository.kt:1502-1545`) envia
`POST /api/v1/shifts/close` com resumo + snapshot completo. O resumo inclui
`financialConfig = snapshot.config`, ou seja, a config inteira também vai no
pacote do turno. O painel guarda histórico idempotente e retenção de 30
fechamentos, mas **não** atualiza `driver_snapshots`
(`painel/server/app.ts:6612-6686`). Se o backup principal falhar e só o turno
fechar, a restauração pós-reinstalação continua dependendo do snapshot antigo.

---

## 7. Riscos de migração e compatibilidade

### 7.1 Room v7

Banco versão 7, 11 entidades, `exportSchema=false`
(`data/local/RodaNorteDatabase.kt:10-26`). Migrações registradas 1→2 até 6→7 e
builder sem destructive fallback (`:40-187`).

| Mudança futura | Risco | Correção/proteção exata |
|---|---|---|
| Renomear/remover coluna ou tabela | Room exige migração manual/table rebuild; faltar migração tende a impedir abertura do app | Criar `MIGRATION_7_8`, testar com SQLite v7 realista e manter `exportSchema` ligado daqui em diante para gerar schema versionado |
| Adicionar `driverId` em `neighborhood_rules` | Linhas antigas sem dono; índice único `(driverId, normalizedName)` pode falhar com duplicatas | Backfill com motorista da sessão quando houver, ou dono sentinela + tela de adoção; deduplicar antes do índice; migração testada com duplicatas |
| Separar preço elétrico de `fuelPricePerLiterBrl` | Valor R$/kWh antigo está na coluna “por litro” | Nova coluna `energyPricePerUnitBrl` nullable; leitura: elétrico usa nova ou legada; escrita nova não apaga legada até migração confirmada |
| Unificar custos duplicados do veículo | Manutenção mensal/R$/km, pneus anual/R$/km, fixo diário/detalhado e depreciação já foram parcialmente apagados por salvar Custos | Não “limpar” zeros sem distinguir zero real de apagado; preservar componentes não editados e migrar com regra explícita por propulsão/uso |
| Renomear enum persistido como String | `propulsionType`, `riskLevel`, `platform`, status etc. quebram leitura ou caem em padrão | Manter nomes persistidos ou mapa de migração SQL + leitura tolerante |
| `MIGRATION_6_7` atual | Lista válida não inclui `URBANO` nem `WAZE`, embora enum atual tenha ambos (`RodaNorteDatabase.kt:172-175`; `RodaNorteEntities.kt:18-29`) | Corridas antigas `URBANO/WAZE` viram `OUTRA` ao migrar 6→7. Correção exige nova migração de reparo só se houver como distinguir; em geral, aceitar perda histórica e corrigir a lista para futuras migrações |

### 7.2 DataStore da config

| Item | Estado atual | Risco/correção |
|---|---|---|
| `config_version` | Escrito 2 e depois 3 no mesmo `update()` (`OverlayRobotConfigStore.kt:298,381`) | Versão final é 3, mas o código sugere migração em duas etapas que não existe. Remover escrita 2 ou documentar; não usar versão para decidir sem teste round-trip |
| Migração de faixas | Só se versão <2 e valores exatamente 1,80/2,20/2,80 → 2,20/2,50/3,00 (`:129-142`) | Quem personalizou para exatamente o padrão antigo também migra. Aceitável se documentado; não ampliar sem consentimento |
| `includeFixedCost` antigo | Força `true` se versão <2 (`:180`) | Usuário antigo que desligou fixo volta ligado uma vez. Manter só para compatibilidade histórica |
| Robôs legados | Migração só se `robots_json` ausente/inválido (`:144-147,236-290`) | JSON inválido cai silenciosamente para migração legada e próxima escrita persiste o migrado. Logar/preservar JSON inválido em chave de quarentena antes de sobrescrever |
| Chaves legadas | Continuam escritas derivadas do primeiro robô (`:343-370`) | Remover escrita sem manter leitura quebra downgrade/migração de instalações antigas. Primeiro parar de exibir UI legada, manter leitura/migração por algumas versões |
| Tipo de chave Preferences | Trocar tipo da mesma chave pode gerar erro de cast | Criar chave nova com fallback para antiga; nunca reutilizar chave com outro tipo |
| Enum por nome | Leitura inválida cai no padrão | Renomear valor de enum exige alias de leitura |
| IDs de plataforma | `monitored_platforms`, overrides e filtros guardam IDs string do painel | Renomear ID no painel orfana config. Painel deve manter ID estável ou enviar alias/migração |
| `monitoredPlatforms` vazio=todas | Semântica ambígua (`RideEvaluationEngine.kt:396-399`) | Migrar para `disabledPlatforms` ou conjunto explícito com todos IDs conhecidos; tratar vazio antigo como “nenhuma desativada” |

### 7.3 Snapshot JSON e compatibilidade entre versões

| Risco | Causa | Correção exata |
|---|---|---|
| Renomear campo Kotlin quebra snapshot antigo | Moshi reflexivo usa nome do campo em `AccountSnapshot`, entidades e `RideEvaluationConfig` (`DriverOperationsRepository.kt:1271-1278`) | Adicionar `@Json(name="nome_antigo")` ou adapter de compatibilidade antes de renomear; teste com JSON v1 congelado |
| Remover campo obrigatório | Snapshot antigo pode não ter campo novo; snapshot novo pode não ser lido por app antigo | Campos novos opcionais com padrão; não remover sem período de leitura tolerante |
| Mudar tipo de campo | Ex.: Int→Long, String→enum, Double→String | Adapter/migração na leitura por `schemaVersion`; subir snapshot para v2 antes da mudança |
| `robots_json`/`platform_robot_filters` | JSON interno também usa nomes Kotlin | Adicionar campo novo com padrão e teste com JSON antigo; campo removido deve ser ignorado, não quebrar parse |
| Painel não interpreta config | Guarda JSON opaco até 8 MB | Compatibilidade é responsabilidade do app; painel não valida se config é restaurável |
| Downgrade de app | App antigo pode restaurar snapshot novo e regravar por cima | `schemaVersion` maior que suportado deve bloquear restauração destrutiva e avisar para atualizar, em vez de parsear parcialmente |

### 7.4 Compatibilidade de contratos app × painel

- DTOs com padrão escondem divergência: `expiresInSeconds`, `robotEnabled=true`
  e `screenCaptureAuthorized=null` podem mascarar campo ausente/renomeado.
- Resposta com campos extras é tolerada pelo Moshi, mas campo renomeado vira
  padrão silencioso. Contrato precisa de teste app+ painel para login,
  heartbeat, mural, notificações, backup e update.
- Mural/notificações já estão quebrados por `{items}` × lista raiz (§8.15).
- Admin app × painel já está quebrado por prefixo/auth (§5.4).
- Refresh/logout/reset já estão quebrados por payload/rota (§8.14).


---

## 8. Bugs conhecidos: causa provável e correção exata

### 8.1 Busca de Configurações é decorativa

- **Sintoma:** digitar em “Buscar configuração...” não filtra, não navega e não
  destaca nada.
- **Causa:** `settingsSearch` só é declarado e ligado ao campo
  (`ui/sections/SettingsScreen.kt:169,321-331`); nenhum `filter`, `when` ou
  navegação lê o valor.
- **Correção exata:** ou remover o campo, ou criar índice pesquisável de
  páginas/itens com sinônimos em português, filtrar a lista inicial e, ao
  tocar num resultado, abrir a página/aba certa com destaque temporário.
  Teste de UI: buscar “silêncio”, “bairro”, “meta” e “atualização” encontra o
  destino; busca vazia volta à lista completa.

### 8.2 Oito campos salvam, mas não relêem (†)

Campos: `maxPickupMinutes`, `estimatedTimeSpeedKmh`, `minProfitPerRideBrl`,
`hoursWorkedPerDay`, `otherVariableCostPerKmBrl`, `platformFeePercent`,
`requirePositiveProfit`, `enforcePickupLimits`.

- **Causa:** `update()` escreve as chaves
  (`data/local/OverlayRobotConfigStore.kt:362-369`), mas o construtor de
  `configFlow` não atribui esses campos (`:149-213`); após releitura valem os
  padrões de `RideEvaluationConfig`.
- **Efeitos:** horas/dia volta a 8 e contamina rateio fixo/metas; velocidade
  estimada volta ao padrão; outros variáveis/taxa/lucro mínimo somem do
  cálculo; `enforcePickupLimits` volta `true`; `requirePositiveProfit` além de
  não reler, não é usado como trava no motor.
- **Correção exata:** atribuir cada campo de sua chave no `configFlow`, com as
  mesmas coerções da escrita; para `requirePositiveProfit`, implementar a
  trava no motor ou remover campo/chave/UI. Adicionar teste round-trip que
  grava valores não padrão em **todas** as chaves e relê comparando o objeto.
- **Cuidado de migração:** ao corrigir, valores antigos gravados nas chaves
  passam a valer de repente. Isso é o comportamento prometido pela UI, mas deve
  ser comunicado/testado porque horas/custos podem mudar o lucro calculado.

### 8.3 Campos invisíveis, mortos ou sem controle

- `onlyGoodOffers` é lido pela acessibilidade
  (`service/RodaNorteAccessibilityService.kt:621-638`), mas nenhuma tela atual
  escreve; se vier `true` de versão antiga/backup, ofertas abaixo de Boa somem
  sem como desligar na UI.
- `goodPerHourBrl`, `badPerHourBrl`, `targetKmEfficiencyPercent` e ratings de
  referência não têm efeito prático localizado no motor atual; referências
  curta/longa por hora são lidas pelo store e usadas só em conselheiro
  secundário, não como trava principal.
- `RobotConfig.requireExactCardRead` e campos `custom*` não têm editor atual;
  `useCustomFilters` do robô também não é o toggle visível do cartão legado.
- **Correção exata:** para cada campo, decidir uma de três saídas e registrar:
  expor controle real, manter só migração/leitura legada com prazo, ou remover
  do domínio mantendo leitura tolerante de JSON antigo. Não deixar campo que
  afeta aceite sem controle visível.

### 8.4 Cartão “Filtro de aceite” decorativo e nota mínima inexistente

- **Causa:** o cartão edita drafts legados `robot*`
  (`ui/sections/SettingsScreen.kt:660-800` aprox.; salvar em `:905-932`), mas o
  motor usa `robots[]` e `platformRobotFilters`
  (`domain/rides/RideEvaluationEngine.kt:1255-1381`). Na escrita, chaves
  legadas são derivadas do primeiro robô e `robot_min_accept_grade` é sempre
  `BOA` (`OverlayRobotConfigStore.kt:343-370`).
- **Nota mínima:** seletor global grava draft legado; `RobotPlatformFilter.minGrade`
  é salvo, mas `evaluateRobot` recebe `grade` e nunca compara com nota mínima
  global nem do filtro (`RideEvaluationEngine.kt:1255-1344`).
- **Texto falso:** “Usando a central: embarque até...” usa legado
  `robotMaxPickupKm`/`maxPickupMinutes`, que após releitura são padrões, e não
  os limites reais de cada robô.
- **Correção exata, opção A (recomendada se nota mínima não for requisito):**
  remover cartão legado e seletores de nota mínima; deixar só editor de robôs
  e filtro por plataforma com campos que o motor realmente usa.
- **Correção exata, opção B:** implementar severidade mínima no motor
  (`severity(grade) >= severity(minGrade)`) para global e/ou plataforma,
  persistir de verdade, mostrar no motivo de recusa e testar aceite/recusa por
  nota. Não manter UI prometendo gate inexistente.

### 8.5 Chave de plataforma da aba Robô não desliga monitoramento

- **Causa:** o switch mostra `checked=monitored`, mas `onCheckedChange` chama
  `onTogglePlatformMode(spec.id, if (enabled) mode else MANUAL)`
  (`ui/sections/RobotScreen.kt:589-595` aprox.). Desligar só força MANUAL;
  `monitoredPlatforms` não muda e a acessibilidade continua lendo a plataforma.
- **Agravante:** Settings só oferece AUTO/MANUAL, sem desligar monitoramento.
  `toggleMonitoredPlatform` existe (`AppSectionsViewModel.kt:1152-1174`), mas
  sem chamador de UI; e se o conjunto está vazio (=todas), alternar uma
  plataforma adiciona só ela, passando a monitorar só ela — o oposto de
  desligar aquela.
- **Correção exata:** modelar explicitamente `disabledPlatforms` ou inicializar
  conjunto monitorado com todos os IDs do catálogo e migrar vazio antigo como
  “nenhuma desativada”. Ligar o switch ao toggle de monitoramento e manter
  AUTO/MANUAL como controle separado. Teste: plataforma desativada não é
  processada pela acessibilidade nem entra na contagem de monitoradas.

### 8.6 Duplicações que geram divergência

| Duplicação | Onde | Risco | Correção |
|---|---|---|---|
| Robô em Settings e aba Robô | Drafts/log/textos repetidos | Corrigir um e esquecer o outro; motorista vê regras diferentes | Um componente/tela de regras; atalhos só navegam para ela |
| Cartão atual e `OverlaySettingsScreen` morto | §8.13 | Restaurar/padrões divergentes | Apagar tela morta |
| `profitDisplayMode` em Cartão e Custos | Mesmo campo, dois lugares | Mudar num lugar surpreende no outro | Um dono visual; outro vira atalho |
| Metas em Settings, Home, Métricas, calendário | Vários métodos de ViewModel | Diária/mensal/dias divergem | Um caso de uso de metas com regra única |
| Assinatura em Licença e Perfil | Dois textos “ativa” | Status real ignorado nos dois | Componente único derivado de status/bloqueio |
| Dias: DataStore × Room | `plannedWorkDaysPerMonth` × `vehicle.workDaysPerMonth` | Rateio usa um, rascunho/fallback usa outro | Fonte única; Room vira legado ou some |
| Custos: R$/km × mensal/anual | Veículo tem representações paralelas | Salvar apaga detalhe (§8.9) | Modelo único ou preservação explícita |
| Plataforma: monitorada × AUTO/MANUAL × filtro | Três conceitos parecidos | Switch quebrado e filtro órfão | Nomear e separar: ler? aceitar sozinho? limites próprios? |
| Gates do robô | Licença, captura, prints, auto global, robô, modo, hard-lock, assinatura | Motorista não sabe por que não aceitou | Tela de diagnóstico listando cada gate com estado e ação |

### 8.7 Elétrico: consumo relê do campo errado

- **Causa:** rascunho de consumo sempre nasce de `referenceConsumptionKmPerL`
  (`ui/sections/SettingsCostsAndEvaluationPage.kt:157-159`), mesmo quando o
  rótulo é km/kWh. Ao persistir, elétrico grava esse draft em
  `referenceEfficiencyKmPerKwh` (`:330-340` aprox.).
- **Efeitos:** reabrir Custos pode mostrar vazio/valor de combustão; salvar sem
  corrigir pode gravar eficiência elétrica errada. Preço de energia continua na
  coluna `fuelPricePerLiterBrl`. Propulsão não é editável nessa tela.
- **Correção exata:** inicializar draft por propulsão
  (`ELECTRIC -> referenceEfficiencyKmPerKwh`, senão km/L); permitir trocar
  propulsão preservando ambos consumos/capacidades; criar
  `energyPricePerUnitBrl` com leitura legada ou renomear conceito na UI/docs
  sem quebrar Room/snapshot.

### 8.8 Metas: parse pt-BR quebra e diária sempre vence

- **Causa parse:** `parseMoney` faz
  `text.replace('.', ',').replace(",", ".").toDoubleOrNull()`
  (`ui/sections/SettingsGoalsPage.kt:392-393`). `"5.200,00"` vira
  `"5,200,00"`, depois `"5.200.00"`, inválido/`null`.
- **Causa precedência:** ao salvar, diária válida sempre vence e mensal é
  recalculada (`:141-154`); dias são só leitura de
  `config.plannedWorkDaysPerMonth` (`:89`), não editáveis em Metas.
- **Formatação:** `formatMoney` usa `%.2f` pt-BR sem agrupamento (`:395-396`),
  exibindo `5200,00` em vez de `5.200,00`.
- **Correção exata:** reutilizar parser pt-BR único de Custos
  (`SettingsCostsAndEvaluationPage.parseEvalNumber`, `:88-98` aprox.), que trata
  ponto de milhar quando há vírgula; preservar o campo editado por último ou
  recalcular com aviso claro; permitir editar dias na mesma fonte
  (`plannedWorkDaysPerMonth`) ou indicar onde muda.

### 8.9 Salvar Custos apaga detalhe do veículo; resumo ignora toggles

- **Causa:** `persist()` agrega rascunhos e grava zeros destrutivos:
  `depreciationPerKmBrl=0`, `financingMonthlyBrl=fixedMonthly` inteiro,
  `insuranceYearlyBrl=0`, `ipvaYearlyBrl=0`, `maintenanceMonthlyBrl=0`,
  `tiresYearlyBrl=0`, `monthlyKm=dias*horas*30`
  (`SettingsCostsAndEvaluationPage.kt:328-363`).
- **Efeito:** seguro/IPVA/manutenção mensal/pneus ano/depreciação somem como
  detalhe; total pode se preservar no agregado, mas auditoria e futuras telas
  perdem a origem. `monthlyKm` real é sobrescrito por estimativa.
- **Resumo inconsistente:** “CUSTO REAL ESTIMADO POR KM” soma
  combustível+manutenção+pneus+outros+fixo/30 sem respeitar chaves
  Considerar (`:245-260,922-958` aprox.), enquanto prévia/motor respeitam.
  Último abastecimento/fallback também pode vencer preço configurado sem aviso
  (`domain/financial/FinancialEngine.kt:140-170` aprox.).
- **Correção exata:** preservar componentes não editados ao salvar ou redesenhar
  para representação única com migração; nunca gravar zero destrutivo a partir
  de draft agregado. Resumo, prévia e motor devem usar o mesmo cálculo e
  indicar origem de preço/eficiência (configurado, último abastecimento ou
  fallback).

### 8.10 Tamanho do cartão 40–55% não é aplicado

- **Causa:** slider/store aceitam 40–110
  (`ui/sections/CardSettingsScreen.kt:581-592`;
  `OverlayRobotConfigStore.kt:157,304`), mas o serviço coage o extra para
  60–110 (`service/RodaNorteOverlayService.kt:191`). A escala visual ainda tem
  piso 0,5 e teto por largura de tela (`:591-595` aprox.).
- **Efeito:** motorista escolhe 40/45/50/55, prévia pode mostrar menor, cartão
  real nasce em 60.
- **Correção exata:** alinhar slider/store/serviço para 60–110, ou remover o
  clamp do serviço e validar legibilidade/toque em 40–55 em aparelhos reais.
  Não deixar três faixas diferentes.

### 8.11 Restaurar padrão diverge por tela e por escopo

- **Fábrica de domínio:** estilo Vertical, opacidade 94, tamanho 100, duração
  25, posição 50/14 etc. (`RideEvaluationEngine.kt:214-386`).
- **Cartão atual:** restaurar grava Premium (`PAINEL_VELOCIMETRO`), opacidade
  85, tamanho 75, métricas padrão e lucro líquido; não restaura
  posição/duração/registro/vibração/silêncio
  (`CardSettingsScreen.kt:290-324` aprox.).
- **Tela morta:** restaurar grava Premium, 100, 100
  (`OverlaySettingsScreen.kt:663-684` aprox.).
- **Custos:** restaurar só mexe em critérios/preferências no rascunho; não
  restaura velocidade estimada, dias, horas, outros variáveis nem veículo; só
  grava se salvar depois (`SettingsCostsAndEvaluationPage.kt:879-912` aprox.).
- **Correção exata:** constante única de padrões por escopo
  (`CardDefaults`, `EvaluationDefaults`) e texto de confirmação listando
  exatamente o que volta e o que não volta. Teste: restaurar e reler confere
  com a constante.

### 8.12 Slider grava ~70 chaves; concorrência e feedback silencioso

- **Causa escrita total:** cada passo de slider/arrasto chama `update()`, que
  faz 72 atribuições/69 chaves únicas (`OverlayRobotConfigStore.kt:297-382`).
  `pendingOpacity/Size/Duration/Quiet*` do Cartão só registram valor local; não
  há debounce nem `onValueChangeFinished`
  (`CardSettingsScreen.kt:178-183,565-592,1262-1273,1327-1350` aprox.).
- **Causa concorrência:** `update()` lê snapshot fora do `edit`, transforma e
  grava objeto inteiro (`OverlayRobotConfigStore.kt:292-297`). Duas escritas
  podem ler o mesmo estado e a segunda sobrescrever a primeira. Captura do
  painel gravada em uma chave (`:230-234`) pode ser revertida por `update()`
  concorrente que regrava `admin_screen_capture_authorized` (`:372`).
- **Feedback:** `updateOverlayConfig` lança sem Mutex/debounce e descarta
  resultado (`AppSectionsViewModel.kt:1106-1110`); falha de DataStore não vira
  mensagem específica. Custos grava Room+DataStore sem transação.
- **Correção exata:** API de patch atômica dentro do `edit` a partir das
  `Preferences` atuais ou Mutex no store; escrever só chaves alteradas;
  sliders com `onValueChangeFinished`/debounce e prévia local; propagar
  sucesso/erro ao feedback; não regravar legados/admin em mudança visual.

### 8.13 Código morto e legados

- `OverlaySettingsScreen.kt` inteiro, 1.380 linhas, sem chamador localizado.
- `SettingsSemaforoComponents.kt`: mortos `SemaforoPlatformTile`, legenda,
  `SemaforoRangeSliderCard`, `RobotRuleSwitchRow`, `RobotNumericLimitPill`,
  `RobotNumericRulesDialog`, `RangeEditDialog`; vivo `CostToggleRow`.
- `SettingsRobotTabComponents.kt`: mortos `RobotTopBar`, `RobotProfileCard`,
  `GoalSlider`, `RobotSafetyCard`, `RobotSaveBar`; vivos `RobotLogCard` e
  `RobotRuleEditor`.
- Campos mortos/legados: 28 campos `robot*`/`rule2*` (§1.6), vários sem chave
  ou sem leitura; `USE_BIOMETRIC` no Manifest sem uso; `healthCheck` e
  `getDriverProfile` no Retrofit sem chamador.
- **Correção exata:** apagar UI morta após confirmar ausência de chamadores,
  testes e reflexão; manter leitura legada de dados salvos onde houver
  instalação antiga. Não apagar chave/campo serializado junto com a UI sem
  plano de compatibilidade (§7).

### 8.14 Contratos de rede quebrados: Admin, logout, refresh, reset, perfil e update

- **Admin:** app chama `/api/v1/admin/*`, painel expõe `/api/admin/*` com
  sessão/CSRF (§5.4). Correção: rotas v1 admin autenticadas por token do app
  com papel ADMIN ou fluxo web; nunca sucesso local falso.
- **Logout:** app não envia refresh token; painel não revoga
  (`AuthRepository.kt:903-913`; `painel/server/app.ts:5089-5097`). Correção:
  enviar `{refreshToken}` antes de limpar sessão, ignorando falha de rede só
  depois da tentativa.
- **Refresh:** app não envia HWID; painel exige (`AuthRepository.kt:880-902`;
  `painel/server/app.ts:4963-4975`). Correção: incluir HWID no DTO/chamada e
  alinhar `expiresIn` × `expiresInSeconds`.
- **Reset access:** painel sempre 403 admin-only
  (`painel/server/app.ts:5651-5660`). Correção: remover fluxo do app e orientar
  suporte, ou implementar reset seguro com prova de posse.
- **Perfil/Licença:** abrir não chama rede; `driver/me` sem chamador e DTO
  divergente. Correção: chamar refresh de perfil ao abrir/heartbeat ou deixar
  claro que é cópia do login; alinhar campos `robotEnabled`,
  `screenCaptureAuthorized`, plano/status/expiração.
- **Update:** mensagem aponta para tela de conexão inexistente
  (`AppUpdateManager.kt:66-70`); fallback de download pode baixar prod em DEV
  (`:123`); SHA opcional (`:132-138`). Correção: fluxo real de URL, fallback
  por canal (`latest.apk` × `latest-dev.apk`) e exigir SHA em release OTA.

### 8.15 Mural/notificações abortam o ciclo e podem bloquear backup

- **Causa:** painel retorna `{items:[...]}` em mural/notificações
  (`painel/server/app.ts:6688-6700`), cliente espera `List<DTO>` raiz
  (`RodaNorteApiService.kt:465-469`). A exceção de conversão cai no
  `runCatching` de `syncMuralAndNotifications`
  (`DriverOperationsRepository.kt:1184-1268`) antes de fechar turno e subir
  backup pendente.
- **Efeitos colaterais se parseasse:** posts/notificações vazios não apagam
  cache local; notificações reinseridas com `isRead=false` podem ressuscitar
  lidas; colunas cruas do painel não batem necessariamente com DTO.
- **Correção exata:** DTO wrapper `{items}` com mapeamento de colunas, ou mudar
  painel para lista DTO; isolar falhas de mural/notificações em `runCatching`
  próprios para nunca bloquear turno/backup; preservar `isRead` local e
  reconciliar remoções.

### 8.16 Bairros sem dono, sem unicidade e exclusão sem confirmação

- **Causa:** `neighborhood_rules` não tem `driverId` nem índice único por
  `normalizedName` (`RodaNorteEntities.kt:137-145`;
  `RodaNorteDaos.kt:150-163`). Upsert valida nome e REPLACE por ID
  (`DriverOperationsRepository.kt:816-845`); mesmo nome com `id=0` duplica.
- **Efeitos:** regra de uma conta vale para outra no mesmo aparelho; snapshot
  restaura IDs originais e pode sobrescrever regra existente; exclusão é
  imediata sem confirmação (`SettingsScreen.kt:1217` aprox.); auto-cadastro de
  bairros desconhecidos pode encher a lista.
- **Correção exata:** adicionar `driverId` + índice único
  `(driverId, normalizedName)` com migração/deduplicação (§7.1), confirmação ou
  desfazer na exclusão, restauração reescrevendo dono e IDs quando necessário.

### 8.17 Assinatura/licença exibida como ativa sem checar status

- **Causa:** Perfil mostra pill `ATIVO` se status nulo e caixa “Assinatura
  Ativa” sempre (`ProfileScreen.kt:118-149` aprox.). Settings Licença só mostra
  caixa se `subscriptionStatus != null`, mas sempre escreve “Assinatura
  Ativa/ATIVO” (`SettingsScreen.kt:1317-1382` aprox.).
- **Efeito:** status suspenso/expirado/cancelado pode aparecer como ativo;
  motorista não vê expiração nem ação necessária.
- **Correção exata:** derivar estado real de `subscriptionStatus`, bloqueio do
  heartbeat e expiração quando disponível; mostrar plano, status e próximo
  passo. Não usar presença de string como prova de assinatura ativa.

### 8.18 Validação fraca de robôs/filtros, editor que não ressincroniza e catálogo volátil

- **Validação:** `RobotRuleEditor` emite a cada tecla/chave para draft pai, sem
  faixa/coerção (`SettingsRobotTabComponents.kt:526-652` aprox.). Nota do
  passageiro >5 barra toda oferta com nota; negativos e embarque absurdo podem
  persistir; texto com ponto de milhar pode cair para valor inicial via
  `toDoubleOrNull() ?: initial`.
- **Editor stale:** estados `remember(initial.id)` não ressincronizam se a
  config mudar externamente com o mesmo ID; salvar pode sobrescrever mudança
  nova com draft velho.
- **Filtro por plataforma:** `maxPickupMinutes` não tem campo e é copiado do
  legado ao salvar; chave do mapa depende de ID do catálogo casar com
  `PlatformCatalog.forPlatform(offer.platform)?.id` no motor
  (`RideEvaluationEngine.kt:1296-1298` aprox.). ID renomeado ou plataforma
  `OUTRA` duplicada faz filtro salvo não aplicar.
- **Catálogo volátil:** `remoteSpecs` não persiste (`PlatformCatalog.kt:37-56`
  aprox.); após boot sem rede, Settings/Robot podem mostrar zero plataformas e
  acessibilidade não reconhecer apps.
- **Correção exata:** validação/coerção no domínio/store com erro inline;
  ressincronizar editor quando config externa mudar ou bloquear salvar com
  aviso de conflito; expor `maxPickupMinutes` do filtro; persistir último
  catálogo válido com data e usar como fallback offline.

---

## 9. Ordem recomendada de correção e testes mínimos

### 9.1 Prioridade sugerida

1. **Não mentir para o motorista:** busca decorativa, filtro/nota mínima,
   switch de plataforma, assinatura ativa, mensagem de update e sucesso local
   falso do Admin.
2. **Não perder configuração:** 8 campos †, escrita atômica/parcial, backup
   config-only, mural bloqueando backup, salvar Custos apagando detalhe.
3. **Não aceitar errado:** validação de robôs, gates visíveis, catálogo offline,
   filtro por plataforma casando ID, elétrico e metas com parse correto.
4. **Limpar sem quebrar compatibilidade:** apagar UI morta, manter leitura
   legada, versionar snapshot antes de renomear campo.

### 9.2 Testes que fecham esta especificação

| Área | Teste mínimo |
|---|---|
| DataStore | Round-trip de todas as chaves/campos com valores não padrão; concorrência de dois `update()` não perde alteração; captura do painel não é revertida |
| Robô | Nota mínima global/plataforma se implementada; plataforma desativada não processa; robô com nota passageiro >5 é recusado na validação; filtro por plataforma aplica minutos |
| Cartão | Slider não grava a cada passo; tamanho escolhido é o tamanho real; restaurar confere com constante única |
| Custos/metas | Elétrico reabre km/kWh correto; salvar não zera seguro/IPVA/manutenção/pneus/depreciação; `5.200,00` parseia; resumo respeita toggles |
| Room | Migração v7→v8 com fixture antiga; bairros duplicados e sem dono; enum antigo |
| Snapshot | JSON v1 congelado restaura; config-only sobe; 409 não apaga pendência sem aviso; banco não vazio não sobrescreve config silenciosamente |
| Rede | Contrato app×painel para login, refresh, logout, heartbeat, mural, notificações, backup, update DEV/prod e Admin |
| Permissões | Negar localização/notificação/overlay/bateria/acessibilidade mostra fallback e ação correta; GPS ligado sem permissão não promete rastreio |

### 9.3 Limitações desta pesquisa

- Somente leitura de código e estudo; nenhum build, teste, aparelho ou servidor
  foi executado para confirmar comportamento em runtime.
- Linhas citadas são da árvore lida nesta tarefa; se `main` andar, conferir
  antes de transformar em tarefa de implementação.
- Segredos, tokens, `.env`, keystores e banco do painel não foram lidos nem
  reproduzidos; nomes de chaves de sessão foram citados só quando necessários
  para explicar fluxo, sem valores.

---

# PARTE III — ESPECIFICAÇÃO DA NOVA TELA (7 GRUPOS)

## Nova tela de Configurações — RodaNorte/RodaPro

> Base: `docs/CONFIGURACOES-ESTUDO.md`
> (proposta de 7 grupos) + código da `main` v455. Nível: programar sem adivinhar.
> UI e textos em português; identificadores de código em inglês (regra do repo).
> Fluxo de entrega inalterado: implementar → testar → commit/PR/merge → deploy
> com backup → publicar DEV → Eliezer testa → só com autorização, a final.

## 0. Correções e premissas (ler antes de programar)

1. **O tema atual NÃO é preto/roxo.** Os tokens reais em
   `ui/theme/Color.kt` são azul-noturno + amarelo: fundo `#0B1021`, cards
   `#131A2E`, ação `#F5B800`. A variável `RodaPurple` vale `#3B82F6` (azul) e o
   comentário do código diz "sem roxo/lilás em controles". Esta especificação usa
   os tokens reais; trocar a identidade visual é outra tarefa, fora do escopo.
2. **Decisões pendentes já assumidas como padrão** (detalhe e impacto na §7):
   busca real (Fase 4); nota mínima do robô implementada no motor, padrão
   "sem trava"; dois robôs mantidos; Perfil dentro do grupo 7; Fase 0 primeiro.
3. **Nenhuma chave salva muda de nome.** Só 2 persistências novas, ambas
   aditivas e justificadas na §3: `extraordinary_per_km` (hoje o valor 3,50 é
   fixo no domínio e não persiste) e o campo `minAcceptGrade` dentro do JSON
   `robots_json` (nota mínima por robô). Todo o resto reaproveita chave/coluna
   existente.
4. **Um lugar só por configuração.** Onde o estudo colocava as chaves
   "Considerar…" em dois grupos (cartão de custo do grupo 1 e grupo 2), elas
   moram **só no grupo 2**; o grupo 1 mostra o estado e um atalho que abre o
   grupo 2 já no item destacado.
5. **Salvar igual em todo lugar:** automático, com feedback "Salvo" (§4.1).
   Nenhum botão "Salvar" em nenhum grupo. Exceções destrutivas têm diálogo (§4.4).
6. **Máximo 2 níveis:** Configurações → grupo → itens na mesma rolagem. Sem
   abas dentro de grupo. Subfluxos permitidos (não são nível de configuração):
   formulário de bairro (sheet), log do robô (seção recolhida no grupo 4),
   busca (sobre a tela inicial), diálogos.

---

## 1. Árvore final, ordem exata e wireframes

### 1.1 Árvore

```
Configurações  (aba inferior continua "Ajustes"; título interno "Configurações")
├─ [busca real — Fase 4; até lá, sem campo de busca]
├─ 1. Meu carro e custos
│    1.1 Cartão-resumo "Seu custo por km" (somente leitura + atalho p/ grupo 2)
│    1.2 Modelo · 1.3 Placa · 1.4 Propulsão (Combustão/Elétrico)
│    1.5 Preço da gasolina|energia · 1.6 Consumo médio
│    1.7 Manutenção · 1.8 Pneus e desgaste · 1.9 Outros custos variáveis
│    1.10 Custos fixos mensais · 1.11 Dias trabalhados/mês · 1.12 Horas/dia
│    1.13 Tanque|Bateria · 1.14 Odômetro
├─ 2. Quando vale a pena
│    2.1 Faixas por km (Péssima/Mínimo/Bom/Ideal/Extraordinária)
│    2.2 Ganho mínimo por hora · 2.3 Lucro mínimo por corrida · 2.4 Margem desejada
│    2.5 Embarque máximo (min editável; km = informação do robô + atalho)
│    2.6 Rebaixar nota se embarque passar do limite (chave)
│    2.7 Considerar combustível / manutenção e desgaste / custos fixos (3 chaves)
│    2.8 Prévia de classificação (simulação, não salva)
│    2.9 Avançado (recolhido): velocidade média estimada · taxa da plataforma
│    2.10 Restaurar padrões deste grupo
├─ 3. Metas
│    3.1 Meta mensal · 3.2 Meta diária · 3.3 Dias trabalhados/mês (mesmo campo do 1.11)
│    3.4 Diluição automática de metas · 3.5 Resumo de leitura (R$/dia útil restante)
├─ 4. Robô que aceita sozinho
│    4.1 Estado geral (4 travas explicadas, somente leitura)
│    4.2 Aceitar corridas sozinho (chave geral) · 4.3 Bolha flutuante do robô
│    4.4 Plataformas (por plataforma: Monitorar + Automático/Só mostrar)
│    4.5 Robô 1 — Corridas curtas (cartão expansível, 11 itens + avançado recolhido)
│    4.6 Robô 2 — Corridas longas (idem)
│    4.7 Regra por plataforma (recolhido; 1 cartão por plataforma)
│    4.8 Bairros e zonas (lista + classificar + novo bairro)
│    4.9 Log do robô (recolhido, traduzido, com filtro)
├─ 5. Cartão da corrida
│    5.1 Prévia fixa + chips de nota + "Testar na tela"
│    5.2 Modelo do cartão (6) · 5.3 Opacidade · 5.4 Tamanho
│    5.5 O que mostrar (4 chaves) · 5.6 Exibição do lucro
│    5.7 Posição (5 prontas + arrastar + ajuste fino X/Y recolhido)
│    5.8 Tempo na tela · 5.9 Modo de registro · 5.10 Vibrar ao aparecer
│    5.11 Horário silencioso (chave + início/fim)
│    5.12 Restaurar padrão do cartão
├─ 6. Permissões do aparelho
│    6.1 Resumo "X de 5 ativas" · 6.2 Localização GPS (+ Gravar distância por GPS)
│    6.3 Sobrepor outros apps · 6.4 Notificações · 6.5 Bateria · 6.6 Acessibilidade
└─ 7. Conta e aplicativo
     7.1 Cartão do motorista (nome, cidade, plano, selo de assinatura)
     7.2 Minha conta (usuário, e-mail, telefone — somente leitura)
     7.3 Servidor e conexão (estado real) · 7.4 Mural e avisos (atalho)
     7.5 Atualizações do app · 7.6 Segurança da sessão (informação)
     7.7 Sair da conta (destrutivo, diálogo)
```

Ordem dos grupos na tela inicial = ordem acima (1→7), sem seções intermediárias
("COMO VOCÊ TRABALHA" etc. somem) e sem cartões rápidos duplicados.

### 1.2 Esqueleto comum de toda tela de grupo

```
┌────────────────────────────────────────────┐  fundo #0B1021
│ ←  Título do grupo            [✓ Salvo]    │  cabeçalho fixo 56dp; voltar 48×48dp;
│                                            │  "Salvo" só aparece após gravar (§4.1)
├────────────────────────────────────────────┤  divisor 1dp #1E293B
│  padding horizontal 16dp                   │
│  ┌──────────────────────────────────────┐  │  cartão: raio 16dp, fundo #131A2E,
│  │ TÍTULO DA SEÇÃO                      │  │  borda 1dp #1E293B, padding interno 14dp
│  │ (11sp Bold, ls 1.0, #CBD5E1)         │  │  título→conteúdo 10dp
│  │  ... itens, espaçamento 10dp ...     │  │
│  └──────────────────────────────────────┘  │
│              ↕ 16dp entre cartões          │
│  ┌──────────────────────────────────────┐  │
│  │ ...                                  │  │
│  └──────────────────────────────────────┘  │
│              ↕ 96dp (ListBottomPadding)    │  respiro p/ barra inferior
└────────────────────────────────────────────┘
```

- Rolagem: `LazyColumn`, `contentPadding` horizontal 16dp, topo 12dp,
  inferior 96dp (`RodaDimens.ListBottomPadding`), itens espaçados 16dp.
- Barra inferior: ao entrar em Configurações ela **continua visível** e a aba
  "Ajustes" fica selecionada (corrige o sumiço atual); em grupo, idem. No
  tablet, barra lateral permanece (comportamento atual mantido).
- Voltar: seta do cabeçalho e botão/gesto do Android fazem o mesmo:
  grupo → tela inicial de Configurações → aba anterior. Nunca sai do app a
  partir de um grupo. Sem diálogo de "descartar alterações" (autosave, §4.1),
  exceto campo inválido em edição (§4.2).
- A tela **não lembra** onde parou: abrir "Ajustes" sempre mostra a tela
  inicial, salvo entrada por atalho/deep link (§4.7), que abre o grupo/item.

### 1.3 Wireframe — Tela inicial de Configurações

```
┌────────────────────────────────────────────┐
│ ←  Configurações                           │  56dp; título 22sp ExtraBold (headlineMedium)
│  ┌──────────────────────────────────────┐  │  busca (só Fase 4): campo 56dp, raio 12dp,
│  │ 🔍 Buscar configuração…              │  │  ícone Search 20dp #94A3B8; margem sup. 4dp
│  └──────────────────────────────────────┘  │
│              ↕ 16dp                        │
│  ┌──────────────────────────────────────┐  │  cartão único raio 16dp #131A2E
│  │ [▣] Meu carro e custos          ›    │  │  linha ≥64dp, padding 14×12dp
│  │     Custo R$ 0,87/km • Onix ABC1D23   │  │  ícone 36×36dp raio 10dp, fundo acento 16%
│  ├──────────────────────────────────────┤  │  divisor 1dp #1E293B a 70%, recuo esq. 62dp
│  │ [▣] Quando vale a pena          ›    │  │  título 14sp SemiBold #FFF, 1 linha
│  │     Mínimo R$ 2,20/km • Bom R$ 2,50   │  │  subtítulo 11sp #94A3B8, 1 linha, reticências
│  ├──────────────────────────────────────┤  │  chevron 20dp #94A3B8, margem esq. 6dp
│  │ [▣] Metas                       ›    │  │
│  │     R$ 200,00/dia • R$ 5.200,00/mês   │  │
│  ├──────────────────────────────────────┤  │
│  │ [▣] Robô que aceita sozinho  [Ligado]›│  │  selo só neste grupo e em Permissões
│  │     3 plataformas • 12 bairros        │  │
│  ├──────────────────────────────────────┤  │
│  │ [▣] Cartão da corrida           ›    │  │
│  │     Vertical • 94% de opacidade       │  │
│  ├──────────────────────────────────────┤  │
│  │ [▣] Permissões do aparelho [Pendente]›│  │  selo: OK verde / Pendente âmbar (§2.5)
│  │     4 de 5 ativas                     │  │
│  ├──────────────────────────────────────┤  │
│  │ [▣] Conta e aplicativo          ›    │  │
│  │     Eliezer • Assinatura ativa        │  │
│  └──────────────────────────────────────┘  │
│              ↕ 96dp                        │
│ [Início][Corridas][Robô][Métricas][Ajustes]│  barra inferior visível, Ajustes ativo
└────────────────────────────────────────────┘
```

Subtítulos dinâmicos (formato exato; valores reais, `pt-BR`, 2 casas):
1. `Custo R$ {total}/km • {modelo} {placa}`; sem modelo/placa:
   `Custo R$ {total}/km`; custo não calculável: `Informe preço e consumo do carro`.
2. `Mínimo R$ {target}/km • Bom R$ {good}/km`.
3. `R$ {diária}/dia • R$ {mensal}/mês`.
4. Ligado: `{n} plataformas • {m} bairros mapeados`; desligado:
   `Desligado • {n} plataformas`. Selo `Ligado` (verde) / `Desligado` (muted).
5. `{modelo curto} • {opacidade}% de opacidade`.
6. `{x} de 5 ativas`; selo `OK`/`Pendente`.
7. `{nome} • Assinatura ativa` ou `{nome} • Assinatura pendente`.

Busca (Fase 4, §4.8): digitar filtra para lista de itens (não de grupos);
cada resultado é linha ≥56dp `Rótulo do item` + `Grupo` em 11sp muted;
tocar abre o grupo com o item destacado (§4.7). Sem resultado:
`Nenhuma configuração com "{texto}".` + botão `Limpar busca`.

### 1.4 Wireframe — Grupo 1 · Meu carro e custos

```
┌────────────────────────────────────────────┐
│ ←  Meu carro e custos         [✓ Salvo]    │
│  ┌──────────────────────────────────────┐  │
│  │ SEU CUSTO POR KM                     │  │  cartão destaque: borda #F5B800 a 55%
│  │ R$ 0,87/km                           │  │  valor 24sp ExtraBold #F5B800 (headlineLarge)
│  │ Variável R$ 0,72/km • Combustível    │  │  11sp #94A3B8, 2 linhas
│  │ R$ 0,63/km • Fixo R$ 4,50/h          │  │
│  │ O que entra na conta: combustível,   │  │  12sp #CBD5E1
│  │ manutenção e custos fixos.  Ajustar› │  │  link 48dp → grupo 2 item 2.7 destacado
│  └──────────────────────────────────────┘  │  ↕16dp
│  ┌──────────────────────────────────────┐  │
│  │ SEU CARRO                            │  │
│  │ [Modelo            ] [Placa       ]  │  │  2 campos lado a lado, gap 10dp, alt. 56dp
│  │ Propulsão                            │  │  rótulo 14sp; segmented 2 opções, alt. 48dp
│  │ [ Combustão ][ Elétrico ]            │  │  selecionado: fundo #F5B800, texto #0B1021
│  │ [Tanque (L)        ] [Odômetro(km)]  │  │
│  └──────────────────────────────────────┘  │  ↕16dp
│  ┌──────────────────────────────────────┐  │
│  │ CUSTO DE RODAR                       │  │
│  │ [Preço da gasolina ] [Consumo     ]  │  │  sufixos: R$/L e km/L (elétrico: R$/kWh, km/kWh)
│  │ ajuda do campo em foco (12sp muted)  │  │
│  │ [Manutenção  R$/km ] [Pneus R$/km ]  │  │
│  │ [Outros custos variáveis   R$/km  ]  │  │  largura total
│  └──────────────────────────────────────┘  │  ↕16dp
│  ┌──────────────────────────────────────┐  │
│  │ CUSTOS FIXOS E RITMO                 │  │
│  │ [Custos fixos mensais     R$/mês  ]  │  │
│  │ [Dias/mês          ] [Horas/dia   ]  │  │  steppers − valor + (botões 48×48dp)
│  │ ajuda: "Usado para ratear o custo    │  │
│  │ fixo e converter suas metas."        │  │
│  └──────────────────────────────────────┘  │
└────────────────────────────────────────────┘
```

Resumo: fórmula na §3.1 (respeita as chaves "Considerar…"). Se preço ou
consumo vazios/zero: valor vira `—` e a linha de detalhe vira
`Informe o preço e o consumo para ver seu custo por km.` (não usa o 5,80
oculto na exibição; o fallback do motor continua existindo, ver §3.1).

### 1.5 Wireframe — Grupo 2 · Quando vale a pena

```
┌────────────────────────────────────────────┐
│ ←  Quando vale a pena         [✓ Salvo]    │
│  ┌──────────────────────────────────────┐  │
│  │ VALOR POR KM (BRUTO, COM EMBARQUE)   │  │
│  │ ● Péssima abaixo de  [1,30] R$/km    │  │  linhas 56dp: ponto 10dp da cor da nota,
│  │ ● Mínimo aceitável   [2,20] R$/km    │  │  rótulo 14sp, campo 96dp à direita, sufixo
│  │ ● Bom a partir de    [2,50] R$/km    │  │  12sp muted; ordem crescente visual
│  │ ● Ideal a partir de  [3,00] R$/km    │  │
│  │ ● Extraordinária     [3,50] R$/km    │  │
│  │ ajuda: "A nota nunca passa da faixa  │  │
│  │ do R$/km, mesmo se o resto for bom." │  │
│  └──────────────────────────────────────┘  │  ↕16dp
│  ┌──────────────────────────────────────┐  │
│  │ OUTRAS TRAVAS DA NOTA                │  │
│  │ [Ganho mínimo/hora] [Lucro mín.    ] │  │  R$/h líquido · R$ líquido
│  │ [Margem desejada %] [Embarque máx. ] │  │  % · min (stepper)
│  │ Embarque máximo: 3,5 km (limite do   │  │  informação 12sp + link 48dp → grupo 4
│  │ Robô 1)                  Ajustar ›   │  │
│  │ Rebaixar nota se o embarque passar   │  │  linha de chave ≥56dp (§2.4)
│  │ do limite                    [switch]│  │
│  └──────────────────────────────────────┘  │  ↕16dp
│  ┌──────────────────────────────────────┐  │
│  │ O QUE ENTRA NO CUSTO                 │  │
│  │ Considerar combustível      [switch] │  │  3 linhas de chave ≥56dp, divisor recuo 0
│  │ Considerar manutenção e     [switch] │  │
│  │ desgaste                             │  │
│  │ Considerar custos fixos     [switch] │  │
│  └──────────────────────────────────────┘  │  ↕16dp
│  ┌──────────────────────────────────────┐  │
│  │ TESTE UMA CORRIDA                    │  │  prévia (não salva)
│  │ [Valor R$] [Embarque km] [Viagem km] │  │  3 campos, gap 10dp
│  │ ┌──────────────────────────────────┐ │  │  resultado: raio 14dp, borda cor da nota 55%
│  │ │ BOA • 78/100                     │ │  │  16sp ExtraBold cor da nota
│  │ │ R$ 2,97/km bruto • R$ 42/h líq.  │ │  │  11sp #CBD5E1
│  │ │ motivo da classificação          │ │  │  12sp cor da nota
│  │ └──────────────────────────────────┘ │  │
│  └──────────────────────────────────────┘  │  ↕16dp
│  ┌──────────────────────────────────────┐  │
│  │ ▸ Avançado                           │  │  recolhido: linha 56dp, chevron gira 180°
│  │   (velocidade média · taxa da        │  │  aberto: 2 campos largura total
│  │    plataforma)                       │  │
│  └──────────────────────────────────────┘  │  ↕16dp
│  [ Restaurar padrões deste grupo ]         │  botão texto 48dp, #EF4444, largura total
└────────────────────────────────────────────┘
```

### 1.6 Wireframe — Grupo 3 · Metas

```
┌────────────────────────────────────────────┐
│ ←  Metas                      [✓ Salvo]    │
│  ┌──────────────────────────────────────┐  │
│  │ SUA META                             │  │
│  │ [Meta mensal            R$/mês    ]  │  │  campos 56dp largura total
│  │ [Meta diária            R$/dia    ]  │  │
│  │ ajuda: "Editar uma recalcula a outra │  │
│  │ pelos dias trabalhados no mês."      │  │
│  │ Dias trabalhados no mês  [− 26 +]    │  │  stepper 48dp; mesmo campo do 1.11
│  └──────────────────────────────────────┘  │  ↕16dp
│  ┌──────────────────────────────────────┐  │
│  │ RITMO                                │  │
│  │ Diluição automática de metas[switch] │  │
│  │ ajuda 12sp muted (2 linhas)          │  │
│  │ ──────────────────────────────────── │  │
│  │ Neste mês: faltam R$ 3.120,00 em     │  │  resumo somente leitura 14sp
│  │ 14 dias úteis → R$ 222,86/dia.       │  │  (some se sem dados do mês)
│  └──────────────────────────────────────┘  │
└────────────────────────────────────────────┘
```

### 1.7 Wireframe — Grupo 4 · Robô que aceita sozinho

```
┌────────────────────────────────────────────┐
│ ←  Robô que aceita sozinho    [✓ Salvo]    │
│  ┌──────────────────────────────────────┐  │
│  │ ESTADO DO ROBÔ                       │  │
│  │ ● Aceite liberado pela sua conta  OK │  │  4 linhas ≥48dp: ponto 10dp verde/âmbar/
│  │ ● Leitura das ofertas autorizada  OK │  │  vermelho, texto 14sp, estado 11sp Bold
│  │ ● Aceitar sozinho ligado         OK  │  │  à direita; linha que falta traz a ação
│  │ ● Robô 1 ligado                  OK  │  │  ("Ligar agora" 48dp) ou explicação
│  │ O robô aceita quando TODAS as        │  │  12sp muted
│  │ linhas acima estiverem OK.           │  │
│  └──────────────────────────────────────┘  │  ↕16dp
│  ┌──────────────────────────────────────┐  │
│  │ LIGAR E DESLIGAR                     │  │
│  │ Aceitar corridas sozinho    [switch] │  │  chave geral (auto_accept_enabled)
│  │ Bolha flutuante do robô     [switch] │  │
│  └──────────────────────────────────────┘  │  ↕16dp
│  ┌──────────────────────────────────────┐  │
│  │ PLATAFORMAS                          │  │
│  │ Uber                                │  │  por plataforma (catálogo do painel):
│  │  Monitorar [switch]  [Automático|    │  │  nome 14sp SemiBold; linha 56dp com
│  │                       Só mostrar]    │  │  chave + segmented 2 opções alt. 40dp
│  │ 99                                  │  │  segmented desabilitado se Monitorar off
│  │  Monitorar [switch]  [Automático|…]  │  │  divisor entre plataformas
│  │ ajuda: "Automático: o robô pode      │  │
│  │ aceitar. Só mostrar: só aparece o    │  │
│  │ cartão. Desligar Monitorar para de   │  │
│  │ ler as ofertas dessa plataforma."    │  │
│  └──────────────────────────────────────┘  │  ↕16dp
│  ┌──────────────────────────────────────┐  │
│  │ ▾ Robô 1 — Corridas curtas  [switch] │  │  cabeçalho 56dp: expandir + chave do robô
│  │   [R$/km mínimo   ] [Lucro/h mínimo] │  │  grade 2 colunas gap 10dp, campos 56dp
│  │   [Lucro mín./corrida][Tarifa mín. ] │  │
│  │   [Embarque máx. km][Embarque min]   │  │  km campo · min stepper
│  │   [Nota mín. passageiro]             │  │  campo 0,00–5,00
│  │   Nota mínima da corrida             │  │  chips 40dp: Sem trava|Média+|Boa+|Excelente+
│  │   [Sem trava][Média+][Boa+][Excel.+] │  │
│  │   Bloquear bairros RUIM     [switch] │  │  3 chaves ≥56dp
│  │   Bloquear bairro não mapeado[switch]│  │
│  │   Exigir distância e tempo  [switch] │  │
│  │   completos                          │  │
│  │   ▸ Limites mais rígidos (opcional)  │  │  recolhido: chave + 5 campos (§3.4)
│  └──────────────────────────────────────┘  │  ↕16dp
│  ┌──────────────────────────────────────┐  │
│  │ ▸ Robô 2 — Corridas longas  [switch] │  │  recolhido por padrão se desligado
│  └──────────────────────────────────────┘  │  ↕16dp
│  ┌──────────────────────────────────────┐  │
│  │ ▸ Regra por plataforma (opcional)    │  │  recolhido; aberto: 1 cartão/plataforma
│  └──────────────────────────────────────┘  │  ↕16dp
│  ┌──────────────────────────────────────┐  │
│  │ BAIRROS E ZONAS            [+ Novo]  │  │  botão 48dp #F5B800
│  │ [Buscar bairro…           ]          │  │  campo 48dp (filtro local da lista)
│  │ Centro            [Bom]        [🗑]  │  │  linha ≥56dp: nome 14sp, selo da classe,
│  │ Vila Jotão        [Ruim]       [🗑]  │  │  lixeira 48×48dp; tocar abre formulário
│  │ … (lista rolável na própria tela)    │  │
│  └──────────────────────────────────────┘  │  ↕16dp
│  ┌──────────────────────────────────────┐  │
│  │ ▸ Log do robô                        │  │  recolhido; aberto: chips de filtro
│  │   [Todos][Aceitas][Recusadas][Erros] │  │  40dp + eventos traduzidos 12sp,
│  │   14:32 Uber — Aceita: Boa, R$…      │  │  mais recente primeiro
│  └──────────────────────────────────────┘  │
└────────────────────────────────────────────┘
```

Formulário de bairro (bottom sheet, raio superior 28dp, padding 16dp):
título `Classificar bairro` 18sp Bold; campo Nome (56dp); chips
`Bom|Médio|Ruim` (48dp, cores §2.5); campo Motivo (opcional, 56dp,
máx. 120 caracteres); botões lado a lado 52dp: `Cancelar` (contorno) e
`Salvar bairro` (preenchido #F5B800). Excluir fica fora do sheet (lixeira
na lista, com diálogo §4.4).

### 1.8 Wireframe — Grupo 5 · Cartão da corrida

```
┌────────────────────────────────────────────┐
│ ←  Cartão da corrida          [✓ Salvo]    │
│  ┌──────────────────────────────────────┐  │  prévia FIXA (sticky) sob o cabeçalho:
│  │   [ prévia do cartão ao vivo ]       │  │  altura 148dp, fundo #0F172A, raio 16dp
│  │ [Recusar][Atenção][Aceitar]          │  │  chips 40dp trocam a nota da prévia
│  │ [        Testar na tela            ] │  │  botão 48dp contorno #F5B800
│  └──────────────────────────────────────┘  │  ↕16dp (conteúdo rola sob a prévia)
│  ┌──────────────────────────────────────┐  │
│  │ MODELO DO CARTÃO                     │  │
│  │ [Compacto ][Completo ]               │  │  grade 2 colunas gap 8dp, célula ≥56dp,
│  │ [Premium  ][Vertical ]               │  │  raio 12dp; selecionado: borda 1,5dp
│  │ [Inteligente][Minimalista]           │  │  #F5B800 + fundo #1A2338 + texto #F5B800
│  │ Opacidade                94%         │  │  slider: rótulo 14sp + valor 16sp ExtraBold
│  │ ●━━━━━━━━━━━━━━━━━━━━━━○             │  │  #F5B800; trilha ativa #F5B800 (§2.4)
│  │ Tamanho                  100%        │  │  slider 60–110%
│  └──────────────────────────────────────┘  │  ↕16dp
│  ┌──────────────────────────────────────┐  │
│  │ O QUE MOSTRAR                        │  │
│  │ Ganho por km                [switch] │  │  4 chaves ≥56dp
│  │ Ganho por hora              [switch] │  │
│  │ Lucro líquido               [switch] │  │
│  │ Ganho por minuto            [switch] │  │
│  │ Exibição do lucro                    │  │  segmented 48dp
│  │ [ Valor líquido ][ Percentual ]      │  │
│  └──────────────────────────────────────┘  │  ↕16dp
│  ┌──────────────────────────────────────┐  │
│  │ POSIÇÃO NA TELA                      │  │
│  │ [Topo][Centro][Acima Aceitar]        │  │  chips 40dp, gap 8dp, quebra de linha
│  │ [Sup. Dir.][Inf. Dir.]               │  │
│  │ ┌──────────────┐  miniatura do      │  │  área de arrastar: largura total,
│  │ │   [cartão]   │  celular, altura    │  │  altura 320dp, raio 16dp, borda #1E293B;
│  │ │              │  320dp; arrastar    │  │  cartão fantasma segue o dedo
│  │ └──────────────┘  ou tocar posiciona │  │
│  │ ▸ Ajuste fino (X 50% · Y 14%)        │  │  recolhido: 2 sliders 0–100%
│  └──────────────────────────────────────┘  │  ↕16dp
│  ┌──────────────────────────────────────┐  │
│  │ COMPORTAMENTO                        │  │
│  │ Tempo na tela               25s      │  │  slider 5–60s passo 5
│  │ Modo de registro                     │  │  2 linhas de rádio ≥56dp com subtítulo
│  │ ◉ Auto-registrar — ao aceitar        │  │
│  │ ○ Por toque — toque no cartão        │  │
│  │ Vibrar ao aparecer          [switch] │  │
│  │ Horário silencioso          [switch] │  │
│  │ [Início 22h]        [Fim 7h]         │  │  steppers de hora, visíveis se chave on
│  │ ajuda: "Silencia só a notificação;   │  │
│  │ o cartão continua aparecendo."       │  │
│  └──────────────────────────────────────┘  │  ↕16dp
│  [ Restaurar padrão do cartão ]            │  botão texto 48dp #EF4444
└────────────────────────────────────────────┘
```

### 1.9 Wireframe — Grupo 6 · Permissões do aparelho

```
┌────────────────────────────────────────────┐
│ ←  Permissões do aparelho     [✓ Salvo]    │
│  ┌──────────────────────────────────────┐  │
│  │ 🛡 4 de 5 ativas                     │  │  resumo 14sp SemiBold; ícone 24dp
│  │ Falta 1 para o robô funcionar        │  │  12sp muted (ou "Tudo pronto.")
│  │ completo.                            │  │
│  └──────────────────────────────────────┘  │  ↕16dp
│  ┌──────────────────────────────────────┐  │
│  │ Localização GPS              [OK]    │  │  linha ≥64dp: título 14sp SemiBold,
│  │ Mede os km da jornada                │  │  ajuda 12sp muted, selo ou botão à dir.
│  │ Gravar distância por GPS    [switch] │  │  sublinha ≥56dp recuo esq. 16dp
│  │ ──────────────────────────────────── │  │  divisor recuo 0
│  │ Sobrepor outros apps    [Ativar]     │  │  botão 40dp visual / 48dp toque, #F5B800
│  │ Mostra o cartão sobre Uber/99        │  │
│  │ Notificações                 [OK]    │  │
│  │ Avisos de oferta e do robô           │  │
│  │ Bateria                      [OK]    │  │
│  │ Não dormir com o robô ligado         │  │
│  │ Acessibilidade          [Configurar] │  │
│  │ Lê as ofertas e toca em aceitar      │  │
│  └──────────────────────────────────────┘  │
│  ajuda rodapé 12sp muted: "Os botões       │
│  abrem as telas do Android. Ao voltar,     │
│  o estado atualiza sozinho."               │
└────────────────────────────────────────────┘
```

### 1.10 Wireframe — Grupo 7 · Conta e aplicativo

```
┌────────────────────────────────────────────┐
│ ←  Conta e aplicativo                      │  (sem "Salvo": nada editável aqui)
│  ┌──────────────────────────────────────┐  │
│  │ (E) Eliezer                          │  │  avatar 48dp círculo #F5B800 16%, inicial
│  │     Ji-Paraná - RO • Plano …         │  │  18sp Bold / 12sp muted
│  │     [✓ Assinatura ativa]             │  │  selo verde (§2.5) ou âmbar "pendente"
│  └──────────────────────────────────────┘  │  ↕16dp
│  ┌──────────────────────────────────────┐  │
│  │ MINHA CONTA                          │  │
│  │ Usuário              @eliezer        │  │  linhas ≥52dp: rótulo 14sp muted esq.,
│  │ E-mail               …               │  │  valor 14sp #FFF dir., 1 linha reticências
│  │ Telefone             …               │  │
│  │ Servidor             ● Conectado     │  │  ponto 10dp verde/vermelho + texto
│  │ Última sincronização hoje, 14:32     │  │  (se houver; senão "—")
│  └──────────────────────────────────────┘  │  ↕16dp
│  ┌──────────────────────────────────────┐  │
│  │ APLICATIVO                           │  │
│  │ Mural e avisos                  ›    │  │  linha ≥56dp tocável
│  │ Atualizações do app             ›    │  │  subtítulo: "Versão 3.7.31 instalada"
│  │   (expande o cartão de atualização   │  │  ou "Nova versão disponível"
│  │    atual: verificar/baixar/instalar) │  │
│  └──────────────────────────────────────┘  │  ↕16dp
│  ┌──────────────────────────────────────┐  │
│  │ SEGURANÇA DA SESSÃO                  │  │
│  │ texto informativo 12sp muted         │  │  mesmo conteúdo do Perfil atual
│  └──────────────────────────────────────┘  │  ↕24dp
│  [        Sair da conta        ]           │  botão 52dp contorno #EF4444, texto #EF4444
└────────────────────────────────────────────┘
```

---

## 2. Design tokens (reais do tema + regras desta tela)

Fonte: `ui/theme/{Color,RodaDimens,Theme,Type}.kt` e componentes atuais de
settings (`SettingsHomeComponents.kt`, `SettingsCostsAndEvaluationPage.kt`,
`CardSettingsScreen.kt`). Não criar token novo se já existe; onde a tela atual
diverge, vale a coluna "usar".

### 2.1 Espaçamento e medidas

| Token | Valor | Uso nesta tela |
|---|---|---|
| `SpaceXS/S/M/L/XL/XXL` | 4/8/12/16/20/24dp | grade de 4dp; nada fora da grade |
| `ScreenHPadding` | 16dp | padding horizontal de todas as telas |
| `ListBottomPadding` | 96dp | respiro inferior das listas |
| `ButtonHeight` | 48dp | botão padrão |
| `ButtonHeroHeight` | 52dp | botão principal de sheet/diálogo, Sair |
| `TouchMinHeight` | 48dp | mínimo de qualquer alvo de toque |
| `TabHeight` | 40dp | segmented/chip visual (área de toque ≥48dp via padding) |
| Cabeçalho de tela | 56dp | voltar 48×48dp + título |
| Linha da tela inicial | ≥64dp, padding 14×12dp | ícone 36×36dp raio 10dp, gap 12dp, chevron 20dp |
| Linha de chave | ≥56dp | título+ajuda à esquerda, switch à direita |
| Linha de permissão/conta | ≥64dp / ≥52dp | §1.9 / §1.10 |
| Campo de texto | 56dp de altura | `OutlinedTextField` atual (label flutuante) |
| Campo em grade 2 colunas | gap 10dp | pares de campos numéricos |
| Cartão de seção | raio 16dp, padding 14dp, gap interno 10dp | `EvalSection` atual |
| Cartão de resumo/destaque | raio 16dp, padding 16dp, gap 6dp | custo/km, estado do robô |
| Entre cartões | 16dp | `spacedBy(16.dp)` |
| Divisor | 1dp `#1E293B` (70% de alfa nas listas) | recuo 62dp na inicial, 0 nas seções |
| Raios (`RodaNorteShapes`) | small 12 / medium 16 / large 22 / xlarge 28dp | campo/chip 12, cartão 16, sheet 28 (topo) |
| Selo (badge) | raio 50dp, padding 8×3dp, borda 1dp | OK/Pendente/Ligado |
| Borda padrão / selecionado | 1dp `#1E293B` / 1,5dp `#F5B800` | modelo do cartão, chips |
| Prévia fixa do cartão | 148dp de altura | grupo 5 |
| Miniatura de posição | 320dp de altura | grupo 5 |
| Ícone de linha (inicial) | 36×36dp, glifo 18dp (padding 9dp) | fundo = acento a 16% de alfa |
| Ícone inline | 20dp (chevron/busca) · 24dp (resumo) | |

### 2.2 Cores (hex exatos de `Color.kt`)

| Token | Hex | Uso |
|---|---|---|
| `MidnightBg` | `#0B1021` | fundo da tela; fundo do campo; texto sobre amarelo |
| `NightNavy` | `#0F172A` | superfície; fundo da prévia |
| `CardNavy` | `#131A2E` | fundo dos cartões |
| `CardNavyElevated` | `#1A2338` | cartão selecionado/elevado |
| `BorderNavy` | `#1E293B` | bordas e divisores |
| `RodaYellow` | `#F5B800` | ação principal, foco de campo, valor de destaque |
| `RodaYellowPressed` | `#D9A300` | estado pressionado do botão amarelo |
| `RodaYellowSubtle` | `#26F5B800` | fundo de item destacado (deep link) |
| `RodaPurple` (azul!) | `#3B82F6` | acento secundário (grupo 5) |
| `ProfitGreen` / container | `#10B981` / `#0B2E24` | OK, ligado, nota Boa/Excelente |
| `AlertAmber` / container | `#F59E0B` / `#33260B` | pendente, nota Média |
| `AlertRed` / container | `#EF4444` / `#3B1520` | erro, destrutivo, nota Ruim/Péssima |
| `TextPrimary/Secondary/Muted` | `#FFFFFF` / `#CBD5E1` / `#94A3B8` | texto / apoio / ajuda |
| Extraordinária (já usado) | `#22D3EE` | ponto e texto da nota Extraordinária |
| Bairros (já usado) | `#38BDF8` | acento do item bairros/log |

Acentos por grupo (ícone da tela inicial): 1 `#10B981` (custos, como hoje) ·
2 `#F5B800` · 3 `#F5B800` (metas, como hoje) · 4 `#F5B800` (robô, como hoje)
· 5 `#3B82F6` (cartão, como hoje) · 6 `#F59E0B` (permissões, como hoje) ·
7 `#22D3EE` (conta, herda o da antiga Licença).

### 2.3 Tipografia (`Type.kt`; não usar `headlineSmall` — não existe no tema)

| Estilo | Fonte/peso/tamanho | Uso |
|---|---|---|
| `headlineMedium` | PlusJakarta ExtraBold 22/28sp | título da tela |
| `headlineLarge` | PlusJakarta Bold 24/30sp | valor do custo/km (ExtraBold) |
| `titleLarge` | PlusJakarta Bold 18/24sp | título de sheet/diálogo |
| `titleMedium` | Inter Bold 16/22sp | valor de slider (ExtraBold), resultado da prévia |
| `titleSmall` | Inter SemiBold 14/20sp | título de linha, nome de plataforma/bairro |
| `bodyLarge` | Inter 15/22sp | texto de diálogo |
| `bodyMedium` | Inter 14/20sp | rótulo de chave/slider/campo |
| `bodySmall` | Inter 12/16sp | ajuda sob campo, motivo da prévia |
| `labelMedium` | Inter SemiBold 12/16sp | chip, segmented |
| `labelSmall` | Inter Medium 11/14sp | subtítulo, selo; título de seção = Bold + `letterSpacing 1.0sp`, `#CBD5E1` |
| `MetricNumberStyle` | JetBrainsMono Bold 22/28sp `tnum` | só números grandes de métrica (não usar em campo) |

### 2.4 Controles e estados

| Controle | Especificação |
|---|---|
| Campo numérico/texto | `OutlinedTextField`, raio 12dp, cores `rodaFieldColors()`: fundo `#0B1021`, borda `#1E293B`, foco borda+label+cursor `#F5B800`, texto `#FFF`, label sem foco `#94A3B8`. Erro: borda+label `#EF4444`, mensagem 12sp `#EF4444` abaixo (§4.2). Desabilitado: alfa 38% em texto/borda. |
| Switch | Material 3; ligado: trilha `#10B981`, polegar `#FFFFFF` (como `CardToggleRow`); desligado: padrão M3 dark. Linha inteira tocável (≥56dp), não só o switch. |
| Slider | polegar e trilha ativa `#F5B800`, inativa `#1E293B` a 50% (como `CardSlider`); valor à direita 16sp ExtraBold `#F5B800`; altura de toque ≥48dp. |
| Segmented (2–3 opções) | altura visual 40dp, toque ≥48dp; selecionado fundo `#F5B800` texto `#0B1021` Bold; não selecionado fundo `#0B1021`, texto `#CBD5E1`, borda `#1E293B`; raio 12dp externo. |
| Chip de seleção | `FilterChip` como `CardChipGroup`: selecionado fundo `#F5B800`, texto `#0B1021`; altura visual 40dp, toque ≥48dp, gap 8dp. |
| Stepper (− valor +) | botões 48×48dp raio 12dp borda `#1E293B`, ícones `Remove`/`Add` 20dp `#FFF`; valor central ≥48dp, 16sp Bold; no limite, botão desabilitado (alfa 38%). |
| Botão principal | 52dp, fundo `#F5B800`, texto `#0B1021` `labelLarge`, raio 12dp; pressionado `#D9A300`; desabilitado fundo `#1E293B`, texto `#94A3B8`. |
| Botão contorno | 48–52dp, borda 1dp `#F5B800`, texto `#F5B800`, fundo transparente. Destrutivo: borda/texto `#EF4444`. |
| Linha tocável | ripple M3; pressionado fundo `#1A2338`. |
| Item destacado (deep link) | fundo `#26F5B800` + borda 1dp `#F5B800`, some em 2s (§4.7). |
| Foco de teclado/switch access | contorno 2dp `#F5B800` (foco M3 padrão do tema). |

### 2.5 Selos e cores de estado

- `OK`/`Ligado`/`Assinatura ativa`: texto `#10B981`, fundo `#10B981` a 16%,
  borda `#10B981` a 55%. `Pendente`/`Assinatura pendente`: idem com `#F59E0B`.
  `Desligado`: texto `#94A3B8`, fundo `#1E293B` a 50%, borda `#1E293B`.
- Notas: Péssima/Ruim `#EF4444` · Média `#F59E0B` · Boa/Excelente `#10B981` ·
  Extraordinária `#22D3EE`. Bairros: Bom `#10B981` · Médio `#F59E0B` ·
  Ruim `#EF4444` (selo com fundo da cor a 16%, texto da cor, 11sp Bold).

### 2.6 Ícones por item (Material Icons já usados no app; nenhum novo pacote)

| Onde | Ícone |
|---|---|
| Voltar / avançar / expandir | `AutoMirrored.Filled.ArrowBack` / `Filled.ChevronRight` / `Filled.ExpandMore` |
| Grupo 1 Meu carro e custos | `Filled.DirectionsCar` (troca o `Calculate` atual, que diz "calculadora", não "carro") |
| Grupo 2 Quando vale a pena | `Filled.Traffic` — se indisponível na versão do `material-icons-extended` do projeto, `Filled.Tune` (já usado) |
| Grupo 3 Metas | `Filled.Flag` (atual) |
| Grupo 4 Robô | `Filled.SmartToy` (atual) |
| Grupo 5 Cartão | `Filled.Layers` (atual) |
| Grupo 6 Permissões | `Filled.Shield` (atual) |
| Grupo 7 Conta | `Filled.Person` |
| Busca / limpar | `Filled.Search` / `Filled.Close` |
| Salvo | `Filled.CheckCircle` 16dp `#10B981` |
| Novo bairro / excluir / editar | `Filled.AddLocationAlt` / `Filled.DeleteOutline` / `Filled.Edit` |
| Restaurar padrão | `Filled.Restore` |
| Atualizações | `Filled.SystemUpdate` (atual) |
| Mural | `Filled.Campaign` (já usado) |
| Sair | `AutoMirrored.Filled.Logout` (já usado) |
| Aviso/erro inline | `Filled.Warning` 16dp `#F59E0B`/`#EF4444` |

Ícone decorativo: `contentDescription = null`. Ícone-botão: descrição em
português (§4.6).

---

## 3. Tabela completa de campos da nova estrutura

Legenda das colunas compactas:

- **Controle**: `campo` (OutlinedTextField 56dp) · `stepper` · `chave` ·
  `slider` · `segmented` · `chips` · `info` (somente leitura) · `botão`.
- **Teclado/máscara**: `dec2` = teclado decimal, aceita `,` e `.`, exibe
  pt-BR com 2 casas (`5,80`); `dec1` idem 1 casa; `int` = teclado numérico
  inteiro; `moeda` = `dec2` com separador de milhar na exibição (`5.200,00`)
  e parse que aceita `5200`, `5200,00`, `5.200,00`, `R$ 5.200,00`;
  `texto` = teclado de texto. Parse único: função `parsePtBrNumber` (§4.2) —
  proibido parse ad-hoc por tela (é a origem do bug das metas).
- **Persistência**: `DS:` = DataStore `rodanorte_overlay_robot_config`,
  chave exata atual · `Room:` = coluna de `vehicle_profiles` (salvo
  `neighborhood_rules`) · `JSON:` = campo dentro de `robots_json` /
  `platform_robot_filters` · **NOVA** = única criação permitida.
- **Padrão** = valor de fábrica (instalação nova / restaurar). Quem já tem
  valor salvo mantém o seu (§5).
- Limites são de **validação na tela** (§4.2); o `coerceIn` do store continua
  como última linha de defesa, nunca como comportamento visível.

### 3.1 Grupo 1 — Meu carro e custos

Resumo "Seu custo por km" (info): variável = (combustível se
`include_fuel`) + (manutenção + pneus + outros variáveis se
`include_maintenance`); combustível/km = preço ÷ consumo (elétrico:
preço kWh ÷ km/kWh); fixo/h = (fixos mensais ÷ dias ÷ horas) se
`include_fixed`, senão 0; total exibido = variável + fixo/h ÷ 30 km/h
(mantém o rateio atual, agora **respeitando as chaves** — corrige a
divergência do estudo §2.1). Se preço/consumo = 0: mostra `—` (§1.4); o
motor continua usando o fallback interno de R$ 5,80 (`referenceFuelPriceBrl`,
sem UI) só para não travar a avaliação — e a ajuda do campo de preço avisa.

| # | Rótulo (exato) | Ajuda (texto exato) | Controle | Unid. | Padrão | Limites/passo | Teclado | Persistência | Quem consome |
|---|---|---|---|---|---|---|---|---|---|
| 1.2 | Modelo | — | campo | texto | vazio | máx. 40 caracteres | texto, capitalizar palavras | Room:`vehicleModel` | exibição (inicial, perfil) |
| 1.3 | Placa | — | campo | texto | vazio | máx. 8, maiúsculas automáticas | texto, `KeyboardCapitalization.Characters` | Room:`plate` | exibição |
| 1.4 | Propulsão | "Trocar muda os rótulos de preço e consumo. Seus valores dos dois tipos ficam guardados." | segmented Combustão/Elétrico | — | Combustão | — | — | Room:`propulsionType` (`COMBUSTION`/`ELECTRIC`) | rótulos, custo/km, autonomia |
| 1.5a | Preço da gasolina | "Quanto você paga no litro. Sem isso, o app estima R$ 5,80/L." | campo | R$/L | vazio (0) | 0,01–20,00; 0 = vazio | dec2 | Room:`fuelPricePerLiterBrl` | custo combustível/km |
| 1.5b | Preço da energia | "Quanto você paga no kWh, já com taxas." | campo | R$/kWh | vazio (0) | 0,01–10,00; 0 = vazio | dec2 | Room:`fuelPricePerLiterBrl` (mesma coluna; ver nota) | custo energia/km |
| 1.6a | Consumo médio | "Quantos km seu carro faz com 1 litro na cidade." | campo | km/L | vazio (0) | 1,0–40,0; 0 = vazio | dec1 | Room:`referenceConsumptionKmPerL` | custo/km, autonomia |
| 1.6b | Consumo médio | "Quantos km seu carro faz com 1 kWh." | campo | km/kWh | 6,5 | 1,0–15,0 | dec1 | Room:`referenceEfficiencyKmPerKwh` | custo/km, autonomia |
| 1.7 | Manutenção | "Óleo, freio, revisão… dividido pelos km. Ex.: R$ 300 a cada 10.000 km = 0,03." | campo | R$/km | vazio (0) | 0,00–2,00 | dec2 | Room:`maintenanceCostPerKmBrl` | custo variável/km |
| 1.8 | Pneus e desgaste | "Pneus e desvalorização do carro por km rodado." | campo | R$/km | vazio (0) | 0,00–2,00 | dec2 | Room:`tireCostPerKmBrl` | custo variável/km |
| 1.9 | Outros custos variáveis | "Lavagem, pedágio frequente e afins, por km. Só entra se 'Considerar manutenção e desgaste' estiver ligado." | campo | R$/km | 0,00 | 0,00–2,00 | dec2 | DS:`other_variable_cost_per_km` | custo variável/km |
| 1.10 | Custos fixos mensais | "Financiamento, seguro e IPVA somados, por mês. O app rateia pelos seus dias e horas." | campo | R$/mês | vazio (0) | 0,00–20.000,00 | moeda | Room:`financingMonthlyBrl` (+ consolidação §5.3) | custo fixo/h |
| 1.11 | Dias trabalhados no mês | "Usado para ratear o custo fixo e converter suas metas. É o mesmo campo da tela Metas." | stepper | dias | 26 | 1–31, passo 1 | int (toque no número abre campo) | DS:`planned_work_days` + Room:`workDaysPerMonth` (mesma gravação) | rateio fixo, metas |
| 1.12 | Horas trabalhadas por dia | "Sua jornada média. Usado só para ratear o custo fixo." | stepper | h/dia | 8 | 1–16, passo 1 | int | DS:`hours_worked_per_day` | rateio fixo |
| 1.13a | Tanque | "Capacidade do tanque, para estimar autonomia." | campo | L | 50 | 10–150 | dec1 | Room:`tankCapacityLiters` | autonomia |
| 1.13b | Bateria | "Capacidade útil da bateria, para estimar autonomia." | campo | kWh | 60 | 10–200 | dec1 | Room:`batteryCapacityKwh` | autonomia |
| 1.14 | Odômetro | "Km atual do painel. Pode corrigir para baixo se digitou errado." | campo | km | vazio (0) | 0–2.000.000 | int com milhar | Room:`currentOdometerKm` | manutenção, autonomia |

Notas do grupo 1:
- **Elétrico de verdade (Fase 0):** 1.5b/1.6b leem e gravam os campos do
  elétrico; reabrir a tela mostra o que foi salvo (corrige o bug do estudo).
  Preço compartilha a coluna `fuelPricePerLiterBrl` porque só um tipo está
  ativo por vez — documentar no código; **não** criar coluna nova (evita
  migração Room). Ao trocar propulsão, preço/consumo do outro tipo são
  mantidos e reaparecem ao voltar.
- **Autosave por campo:** gravar um campo grava **só ele** (update parcial da
  linha `vehicle_profiles`). Nunca zerar coluna vizinha (corrige o "salvar
  apaga o detalhamento"). Consolidação de legados: §5.3.
- Preço/consumo digitados × último abastecimento: se houver abastecimento
  mais recente que a última edição manual, a ajuda de 1.5 vira
  "Usando o preço do último abastecimento: R$ {x}/L em {data}. Editar aqui
  passa a valer até o próximo abastecimento." — fim do comportamento oculto.
  (Se a data do abastecimento não estiver disponível na camada de UI, mostrar
  sem a data; nunca omitir o aviso.)

### 3.2 Grupo 2 — Quando vale a pena

| # | Rótulo (exato) | Ajuda (texto exato) | Controle | Unid. | Padrão | Limites/passo | Teclado | Persistência | Quem consome |
|---|---|---|---|---|---|---|---|---|---|
| 2.1a | Péssima abaixo de | (ajuda única da seção, §1.5) | campo 96dp | R$/km bruto | 1,30 | 0,10–faixa seguinte | dec2 | DS:`bad_per_km` | trava de nota |
| 2.1b | Mínimo aceitável | idem | campo 96dp | R$/km bruto | 2,20 | faixa ant.–seguinte | dec2 | DS:`target_per_km` | trava de nota (máx. Ruim abaixo) |
| 2.1c | Bom a partir de | idem | campo 96dp | R$/km bruto | 2,50 | idem | dec2 | DS:`good_per_km` | trava (máx. Média abaixo) |
| 2.1d | Ideal a partir de | idem | campo 96dp | R$/km bruto | 3,00 | idem | dec2 | DS:`great_per_km` | trava (máx. Boa abaixo) |
| 2.1e | Extraordinária a partir de | idem | campo 96dp | R$/km bruto | 3,50 | ≥ Ideal, máx. 20,00 | dec2 | DS:`extraordinary_per_km` **NOVA** | trava (Excelente abaixo) |
| 2.2 | Ganho mínimo por hora | "Lucro líquido por hora. Abaixo disso, a nota não passa de Média." | campo | R$/h líquido | 40,00 | 1,00–500,00 | moeda | DS:`target_per_hour` | trava de nota |
| 2.3 | Lucro mínimo por corrida | "Lucro líquido mínimo para a corrida valer a pena." | campo | R$ líquido | 5,00 | 0,00–200,00 | moeda | DS:`min_profit_per_ride` | trava de nota |
| 2.4 | Margem desejada | "Quanto do valor da corrida você quer que sobre como lucro." | campo | % | 30 | 1–90, inteiro | int | DS:`target_profit_margin_pct` | pontos da nota |
| 2.5 | Embarque máximo | "Tempo máximo até o passageiro. Acima disso a nota cai para Média, se a chave abaixo estiver ligada." | stepper | min | 10 | 1–60, passo 1 | int | DS:`max_pickup_minutes` | trava de nota |
| 2.5b | Embarque máximo em km | "Vale o limite do Robô {n} ligado: {x} km." + botão Ajustar | info+botão | km | — | — | — | lê `robots_json` (1º robô ligado) | trava de nota (motor já usa assim) |
| 2.6 | Rebaixar nota se o embarque passar do limite | "Desligado, embarque longe não derruba a nota (o robô continua barrando pelos limites dele)." | chave | — | ligado | — | — | DS:`enforce_pickup_limits` | trava de nota |
| 2.7a | Considerar combustível | "Desconta gasolina/energia do lucro estimado." | chave | — | ligado | — | — | DS:`include_fuel` | motor de avaliação |
| 2.7b | Considerar manutenção e desgaste | "Desconta manutenção, pneus e outros custos variáveis." | chave | — | ligado | — | — | DS:`include_maintenance` | motor |
| 2.7c | Considerar custos fixos | "Desconta financiamento, seguro e IPVA rateados por hora." | chave | — | ligado | — | — | DS:`include_fixed` | motor |
| 2.8 | Teste uma corrida (Valor / Embarque / Viagem) | "Simulação com as regras atuais. Nada aqui é salvo." | 3 campos | R$ / km / km | 22,00 / 1,2 / 6,0 | valor 0–2.000; km 0–300 | moeda/dec1 | não salva | mesmo motor do robô |
| 2.9a | Velocidade média estimada | "Para estimar o tempo quando a plataforma não mostra. 0 usa o tempo do cartão da oferta." | campo | km/h | 30 | 0–80, inteiro | int | DS:`estimated_time_speed_kmh` | tempo estimado |
| 2.9b | Taxa da plataforma | "Só preencha se o valor lido for antes da taxa. Se já for seu repasse, deixe 0 para não descontar duas vezes." | campo | % | 0 | 0–30, 1 casa | dec1 | DS:`platform_fee_percent` | desconto do bruto |
| 2.10 | Restaurar padrões deste grupo | diálogo §4.4 | botão | — | — | — | — | grava padrões 2.1–2.9 | — |

Regras das faixas: ordem estritamente crescente
Péssima < Mínimo < Bom < Ideal < Extraordinária, diferença mínima 0,05.
Editar violando a ordem **não grava** e mostra erro inline (§4.2) — nunca
"empurrar" a faixa vizinha em silêncio (o `maxOf` atual do store vira só
defesa). Restaurar padrões do grupo 2 **não** mexe em custos (grupo 1),
metas, robô nem cartão — escopo dito no diálogo.

### 3.3 Grupo 3 — Metas

| # | Rótulo (exato) | Ajuda (texto exato) | Controle | Unid. | Padrão | Limites | Teclado | Persistência | Quem consome |
|---|---|---|---|---|---|---|---|---|---|
| 3.1 | Meta mensal | "Quanto você quer faturar no mês." | campo | R$/mês | 5.200,00 | 0,00–500.000,00 | moeda | DS:`monthly_goal` | projeção, calendário, home |
| 3.2 | Meta diária | "Editar uma recalcula a outra pelos dias trabalhados no mês." | campo | R$/dia | 200,00 | 0,00–20.000,00 | moeda | DS:`daily_goal` | idem |
| 3.3 | Dias trabalhados no mês | "É o mesmo campo de Meu carro e custos." | stepper | dias | 26 | 1–31 | int | DS:`planned_work_days` + Room:`workDaysPerMonth` | conversão, rateio |
| 3.4 | Diluição automática de metas | "Se um dia render menos, a diferença é redistribuída nos dias restantes do mês (e o contrário também)." | chave | — | ligado | — | — | DS:`enable_goal_carryover` | projeção/calendário |
| 3.5 | Resumo do mês | — | info | R$ | — | — | — | lê corridas do mês | exibição |

Sincronização (uma gravação atômica das 3 chaves): editar mensal →
diária = mensal ÷ dias (2 casas); editar diária → mensal = diária × dias;
editar dias → mensal fica, diária recalcula. Meta 0 = "sem meta": resumo 3.5
some e a ajuda de 3.1 vira "0 desliga as metas na tela inicial e no
calendário." Parse aceita `5.200,00` (corrige o bug).

### 3.4 Grupo 4 — Robô que aceita sozinho

Estado geral (4.1, info): 4 linhas nesta ordem, com estes textos:
1. `Aceite liberado pela sua conta` — OK / `Não liberado — fale com o suporte`
   (licença do painel; sem ação local).
2. `Leitura das ofertas autorizada` — OK / `Não autorizada pelo painel`
   (DS:`admin_screen_capture_authorized`, só o painel grava; em build DEV é
   forçado ligado na leitura — mostrar `OK (build de desenvolvimento)`).
3. `Aceitar sozinho ligado` — OK / botão `Ligar agora` (liga 4.2).
4. `Pelo menos um robô ligado` — OK (`Robô 1 ligado`) / botão `Ligar o Robô 1`.
Rodapé fixo: "O robô aceita quando todas as linhas acima estiverem OK e a
corrida passar nos limites do robô."

| # | Rótulo (exato) | Ajuda (texto exato) | Controle | Unid. | Padrão | Limites/passo | Teclado | Persistência | Quem consome |
|---|---|---|---|---|---|---|---|---|---|
| 4.2 | Aceitar corridas sozinho | "Chave geral. Desligada, nenhum robô aceita, mesmo ligado abaixo." | chave | — | desligado | — | — | DS:`auto_accept_enabled` | motor de aceite |
| 4.3 | Bolha flutuante do robô | "Botão flutuante para pausar e retomar o robô sem abrir o app." | chave | — | desligado | — | — | DS:`floating_bot_bubble_enabled` | bolha na tela |
| 4.4a | Monitorar (por plataforma) | (ajuda única da seção, §1.7) | chave | — | ligado | — | — | DS:`monitored_platforms` (ver nota) | leitor de ofertas |
| 4.4b | Automático / Só mostrar (por plataforma) | idem | segmented | — | padrão do painel (`defaultMode`) | desabilitado se Monitorar off | — | DS:`platform_mode_overrides` | motor de aceite |
| 4.5/4.6 | Robô 1 — Corridas curtas / Robô 2 — Corridas longas (chave no cabeçalho) | "Basta um robô aprovar para aceitar. Os dois desligados = nada é aceito sozinho." | chave | — | R1 ligado, R2 desligado | — | — | JSON:`robots_json[].enabled` | motor de aceite |
| R.1 | R$/km mínimo | "Valor bruto por km total (embarque + viagem)." | campo | R$/km | R1 2,20 · R2 1,80 | 0,50–20,00 | dec2 | JSON:`minPerKmBrl` | aceite |
| R.2 | Lucro por hora mínimo | "Lucro líquido estimado por hora." | campo | R$/h | R1 40,00 · R2 35,00 | 1,00–500,00 | moeda | JSON:`minPerHourBrl` | aceite |
| R.3 | Lucro mínimo por corrida | — | campo | R$ | R1 5,00 · R2 3,00 | 0,00–500,00 | moeda | JSON:`minProfitBrl` | aceite |
| R.4 | Tarifa mínima | "Valor bruto mínimo da oferta." | campo | R$ | R1 10,00 · R2 5,00 | 0,00–500,00 | moeda | JSON:`minFareBrl` | aceite |
| R.5 | Embarque máximo | "Distância máxima até o passageiro." | campo | km | R1 3,5 · R2 4,0 | 0,1–30,0 | dec1 | JSON:`maxPickupKm` | aceite + trava de nota |
| R.6 | Embarque máximo (tempo) | — | stepper | min | R1 10 · R2 12 | 1–60 | int | JSON:`maxPickupMinutes` | aceite |
| R.7 | Nota mínima do passageiro | "0 desliga. Passageiro sem nota na oferta não é barrado por isso." | campo | nota | 4,50 | 0,00–5,00 | dec2 | JSON:`minPassengerRating` | aceite |
| R.8 | Nota mínima da corrida | "Só aceita se a nota do semáforo for pelo menos esta. 'Sem trava' usa só os limites acima." | chips Sem trava/Média+/Boa+/Excelente+ | nota | Sem trava | — | — | JSON:`minAcceptGrade` **NOVA** (null/`MEDIA`/`BOA`/`OTIMA`) | aceite (Fase 4) |
| R.9 | Bloquear bairros RUIM | "Não aceita corrida com destino em bairro classificado Ruim." | chave | — | ligado | — | — | JSON:`blockBadNeighborhood` | aceite |
| R.10 | Bloquear bairro não mapeado | "Não aceita destino que você ainda não classificou em Bairros e zonas." | chave | — | desligado | — | — | JSON:`blockUnknownNeighborhood` | aceite |
| R.11 | Exigir distância e tempo completos | "Não aceita se a leitura da oferta vier incompleta." | chave | — | ligado | — | — | JSON:`requireCompleteOfferData` | aceite |
| R.12 | Limites mais rígidos (opcional) | "Quando ligados, substituem os limites deste robô (exceto tarifa e nota do passageiro). A regra por plataforma, se ligada, vence estes." | chave + 5 campos recolhidos | — | desligado | mesmos de R.1/R.2/R.3/R.5/R.6 | idem | JSON:`useCustomFilters` + `customMinPerKmBrl`(2,50/2,00) `customMinPerHourBrl`(45/40) `customMinProfitBrl`(8/8) `customMaxPickupKm`(2,0/3,0) `customMaxPickupMinutes`(8/10) | aceite |
| 4.7 | Regra própria (por plataforma) | "Substitui R$/km, lucro, embarque e nota mínima dos robôs só nesta plataforma." | chave + 4 campos + chips de nota | — | desligado; 2,0 km · 8 min · 2,50 · 8,00 · Boa+ | mesmos limites | dec/moeda | JSON:`platform_robot_filters[id]` (`enabled`,`maxPickupKm`,`maxPickupMinutes`,`minPerKmBrl`,`minProfitBrl`,`minGrade`) | aceite |
| 4.8 | Bairros e zonas | "Classifique os bairros de destino. O robô usa isso para bloquear; a nota usa para rebaixar destino Ruim." | lista + busca local + sheet | — | — | nome máx. 60, motivo máx. 120 | texto | Room:`neighborhood_rules` (`name`,`normalizedName`,`riskLevel`,`notes`) | aceite + nota |
| 4.9 | Log do robô | "Últimas decisões do robô, da mais nova para a mais antiga." | recolhido + chips Todos/Aceitas/Recusadas/Erros | — | — | — | — | DS:`robot_log_json` (leitura) | conferência |

Notas do grupo 4:
- **Plataformas:** catálogo vem do painel (`PlatformCatalog.allSpecs`), ordem
  alfabética por nome. Catálogo vazio (sem sincronizar): seção mostra
  "Nenhuma plataforma sincronizada ainda. Verifique a conexão em Conta e
  aplicativo." Sem plataformas inventadas no código.
- **`monitored_platforms`:** vazio = monitora todas (semântica atual).
  Desligar uma grava a lista explícita das ligadas; religar todas volta a
  gravar vazio (plataforma nova do painel entra monitorada). A chave da aba
  Robô principal passa a gravar **a mesma coisa** (corrige a chave quebrada);
  a aba Robô não ganha tela de configuração própria — seus botões viram deep
  links para cá (§4.7).
- **Precedência de limites no aceite** (documentar na ajuda e no código):
  regra da plataforma (se ligada) > limites mais rígidos do robô (se ligados)
  > limites do robô. Exceções atuais mantidas: lucro/hora nunca vem da regra
  da plataforma; tarifa e nota do passageiro sempre do robô.
- **Nota mínima (R.8 e 4.7):** motor passa a barrar `grade < minAcceptGrade`
  com motivo no log: "Recusada: nota {nota} abaixo do mínimo deste robô
  ({mínima})." Padrão "Sem trava" = comportamento de hoje, ninguém é
  surpreendido. Na regra por plataforma o padrão salvo já é `BOA`; como ela
  só vale com a regra ligada (ação explícita), passa a valer — e a ajuda diz.
- **Travas de valor:** todos os campos de robô validam nos limites da tabela
  (corrige nota de passageiro > 5, negativos etc.). Valor salvo fora do
  limite (legado) é exibido como está, com erro inline ao editar; o motor
  continua com `coerceIn` defensivo.
- `requireExactCardRead` e `id`/`name` do robô: sem UI, preservados no JSON
  em toda gravação (nunca reconstruir `RobotConfig` do zero na UI).
- Bairro duplicado (mesmo `normalizedName`): sheet mostra erro
  "Esse bairro já está na lista." e não grava. Bairros lidos nos cartões
  continuam entrando sozinhos como "Não mapeado" até classificar — na lista,
  selo `Não mapeado` muted e toque abre o sheet já preenchido.

### 3.5 Grupo 5 — Cartão da corrida

| # | Rótulo (exato) | Ajuda (texto exato) | Controle | Unid. | Padrão | Limites/passo | Persistência | Quem consome |
|---|---|---|---|---|---|---|---|---|
| 5.1 | Prévia + Recusar/Atenção/Aceitar + Testar na tela | "A prévia usa dados de exemplo." | info/chips/botão | — | Atenção | — | não salva | overlay de teste |
| 5.2 | Modelo do cartão | — | grade 2 col. (Compacto, Completo, Premium, Vertical, Inteligente, Minimalista) | — | Vertical (`CLASSICO_VERTICAL`) | — | DS:`overlay_style` | overlay |
| 5.3 | Opacidade | — | slider | % | 94 | 65–100, passo 1 | DS:`overlay_opacity_percent` | overlay |
| 5.4 | Tamanho | — | slider | % | 100 | **60–110**, passo 5 | DS:`overlay_scale_percent` | overlay |
| 5.5a–d | Ganho por km / por hora / Lucro líquido / Ganho por minuto | — | 4 chaves | — | ligado/ligado/ligado/desligado | — | DS:`overlay_show_per_km`/`_per_hour`/`_profit`/`_per_minute` | overlay |
| 5.6 | Exibição do lucro | "Como o lucro aparece no cartão." | segmented Valor líquido/Percentual | — | Valor líquido | — | DS:`profit_display_mode` | overlay (único lugar) |
| 5.7a | Posição pronta | — | chips Topo(50,12) Centro(50,44) Acima Aceitar(50,68) Sup. Dir.(96,12) Inf. Dir.(96,78) | % X/Y | — (atual 50/14) | — | DS:`overlay_pos_x_percent`/`_pos_y_percent` | overlay |
| 5.7b | Arrastar na miniatura | "Arraste ou toque onde o cartão deve ficar." | área 320dp | % X/Y | 50/14 | X 0–100, Y 0–100, inteiro | idem | overlay |
| 5.7c | Ajuste fino X / Y | — | 2 sliders recolhidos | % | 50 / 14 | 0–100 passo 1 | idem | overlay |
| 5.8 | Tempo na tela | "Quanto tempo o cartão fica visível." | slider | s | 25 | 5–60, passo 5 | DS:`overlay_duration_sec` | overlay |
| 5.9 | Modo de registro | Auto-registrar: "Registra a corrida ao aceitar." · Por toque: "Registra só se você tocar no cartão." | 2 rádios | — | Auto-registrar | — | DS:`registration_mode` | registro de corrida |
| 5.10 | Vibrar ao aparecer | — | chave | — | ligado | — | DS:`overlay_vibrate` | overlay |
| 5.11a | Horário silencioso | "Silencia só a notificação de oferta; o cartão continua aparecendo." | chave | — | ligado | — | DS:`notification_quiet_enabled` | notificação |
| 5.11b/c | Início / Fim do silêncio | — | steppers de hora | h | 22h / 7h | 0–23, passo 1, exibe `22h` | DS:`notification_quiet_start`/`_end` | notificação |
| 5.12 | Restaurar padrão do cartão | diálogo §4.4 | botão | — | — | — | grava padrões 5.2–5.11 | — |

Notas: tamanho mínimo real é 60% (abaixo o overlay já ignorava); slider
começa em 60 e valor salvo 40–59 é lido como 60 (Fase 0, §5). Restaurar
padrão volta **ao padrão de fábrica da tabela** (Vertical/94%/100%/50,14/
25s/…) — fim dos três "padrões" divergentes — e restaura **tudo** do grupo,
inclusive posição, duração, registro, vibração e silêncio. "Testar na tela"
sem permissão de sobreposição: abre o grupo 6 no item certo (§4.7) com aviso
"Para testar, ative 'Sobrepor outros apps'." — nunca falha em silêncio.

### 3.6 Grupo 6 — Permissões do aparelho

| # | Rótulo (exato) | Ajuda (texto exato) | Controle | Persistência | Ação |
|---|---|---|---|---|---|
| 6.2 | Localização GPS | "Mede os km da jornada automaticamente." | selo OK / botão Permitir | sistema Android | pede `ACCESS_FINE/COARSE_LOCATION` |
| 6.2b | Gravar distância por GPS | "Usa o GPS para a distância da jornada, em vez do odômetro." | chave, padrão ligado | DS:`use_gps_journey` | — |
| 6.3 | Sobrepor outros apps | "Mostra o cartão da corrida sobre Uber, 99 e afins." | selo OK / botão Ativar | sistema | tela de overlay do Android |
| 6.4 | Notificações | "Avisos de oferta, do robô e de atualização." | selo OK / botão Ativar | sistema | pede `POST_NOTIFICATIONS` (13+) ou tela do Android |
| 6.5 | Bateria | "Impede o Android de dormir o app com o robô ligado." | selo OK / botão Liberar | sistema | tela de otimização de bateria |
| 6.6 | Acessibilidade | "Lê as ofertas na tela e toca em aceitar pelo robô." | selo OK / botão Configurar | sistema | tela de acessibilidade |

Estado relido ao voltar para a tela (`ON_RESUME`), sem botão "atualizar".
Permissão negada permanentemente: botão vira `Abrir ajustes do Android` e a
ajuda ganha "Você negou antes; libere nas telas do Android." Resumo conta as
5 do sistema (6.2b não entra na conta).

### 3.7 Grupo 7 — Conta e aplicativo

Tudo somente leitura, exceto ações. Nenhum campo editável (conta é
provisionada pelo painel — não inventar edição de nome/e-mail).

| # | Item | Conteúdo/ajuda exata | Fonte |
|---|---|---|---|
| 7.1 | Cartão do motorista | nome, `{cidade} • Plano {plano}`, selo `Assinatura ativa`/`Assinatura pendente` | sessão/painel |
| 7.2 | Usuário / E-mail / Telefone | valor ou `Não informado` | sessão |
| 7.3 | Servidor | `● Conectado` / `● Sem conexão` + `Última sincronização {quando}` ou `—` | estado real de rede/heartbeat (não o parâmetro morto de URL) |
| 7.4 | Mural e avisos | linha tocável → tela do mural existente | navegação |
| 7.5 | Atualizações do app | subtítulo `Versão {x.y.z} instalada` ou `Nova versão disponível`; expande o `AppUpdateSettingsCard` atual (verificar/baixar/instalar com progresso) sem mudar seu comportamento | update |
| 7.6 | Segurança da sessão | mesmo texto informativo do Perfil atual | — |
| 7.7 | Sair da conta | botão destrutivo + diálogo §4.4 | sessão |

Sem sessão (não deveria acontecer logado): grupo mostra
"Você não está conectado." + botão `Entrar` → fluxo de login existente.

### 3.8 Campos que existem e deliberadamente NÃO ganham UI

Mantêm persistência e consumo atuais; gravação da config **preserva** todos
(ler-modificar-gravar sobre o objeto inteiro, §4.1). Não apagar na limpeza:

`evaluation_criterion`, `only_good_offers`, `short_max_km`, `long_min_km`,
`short/long_reference_per_km/per_hour`, `overlay_bottom_slots`,
`overlay_show_platform_logo`, `reference_fuel_price` (domínio, sem chave),
`target_km_efficiency_percent`, `bad/good_passenger_rating`,
`require_positive_profit` (trava não-desativável do motor),
`admin_screen_capture_authorized` (só painel), `robot_log_json` (só leitura).
Se um dia ganharem UI, entram no grupo do assunto — nunca em tela nova.

---

## 4. Comportamentos

### 4.1 Autosave e feedback "Salvo"

- **Chave, segmented, chip, rádio, stepper, slider:** grava ao soltar/tocar.
  Slider grava no fim do gesto (`onValueChangeFinished`) e no máximo 1×/300ms
  durante o arrasto só para a prévia — **nunca** regravar ~70 chaves por passo
  (bug atual). Arrastar posição do cartão: grava ao soltar.
- **Campo de texto/número:** grava com debounce de **800ms** após parar de
  digitar, e também ao perder o foco / tocar em "concluir" do teclado.
  Valor inválido não grava (§4.2) e o debounce é cancelado.
- **Escrita:** uma fila serial única no ViewModel (`Mutex`/ator): cada
  gravação é ler-modificar-gravar sobre o estado mais recente, só das chaves
  alteradas (`DataStore.edit` parcial). Proibido o `update()` atual que
  regrava todas as chaves a partir de uma cópia velha — é ele que faz escrita
  simultânea (ex.: painel liberando captura) se sobrescrever. A gravação do
  painel (`admin_screen_capture_authorized`) continua sendo `edit` de 1 chave.
- **Feedback:** no cabeçalho do grupo, à direita: `✓ Salvo` (ícone 16dp +
  texto 12sp SemiBold `#10B981`), aparece ao concluir a gravação, fica 2s e
  some com fade de 200ms. Gravações seguidas reiniciam o temporizador.
  Sem toast/snackbar para sucesso (ruído). Para leitor de tela: live region
  educada anuncia "Salvo" no máximo 1× a cada 3s.
- **Falha de escrita:** banner fixo sob o cabeçalho (fundo
  `#3B1520`, borda `#EF4444`, texto 14sp): "Não consegui salvar. Toque para
  tentar de novo." + botão `Tentar de novo` 48dp. O valor na tela volta ao
  último salvo se a nova tentativa também falhar. Falha nunca é silenciosa.
- **Sair da tela** com debounce pendente: grava antes de sair (flush no
  `onDispose`/voltar). Campo inválido em edição: voltar descarta **só aquele
  campo** (valor volta ao salvo) sem diálogo — o erro inline já avisou.

### 4.2 Validação inline (mensagens exatas)

Erro aparece abaixo do campo (12sp `#EF4444`, ícone `Warning` 16dp), borda
vermelha, e some ao corrigir. Enquanto inválido, nada grava daquele campo;
os outros campos continuam salvando.

| Situação | Mensagem exata |
|---|---|
| Vazio onde 0 não vale (faixas, ganho/h, metas) | "Preencha um valor." |
| Abaixo do mínimo | "Mínimo de {min} {unidade}." |
| Acima do máximo | "Máximo de {max} {unidade}." |
| Faixa fora de ordem | "Precisa ficar entre {anterior} e {seguinte} R$/km." (extremos: "Precisa ser menor que {seguinte} R$/km." / "Precisa ser maior que {anterior} R$/km.") |
| Nota do passageiro > 5 | "A nota vai de 0 a 5." |
| Placa inválida (≠ 7–8 caracteres alfanuméricos) | "Placa com 7 ou 8 caracteres, letras e números." |
| Bairro duplicado | "Esse bairro já está na lista." |
| Nome de bairro vazio | "Dê um nome ao bairro." |
| Texto com letras em campo numérico | impossível: filtro de entrada só aceita dígitos, `,` e `.` (como `EvalNumberField` atual) |
| Meta diária × dias ≠ mensal | impossível: sincronização da §3.3 |

Parse único `parsePtBrNumber(texto): Double?` em `domain/` (testável):
aceita `5,80`, `5.80`, `5.200,00`, `5200`, `R$ 5.200,00`, espaços nas
pontas; rejeita vazio, `1.2.3`, `abc`, negativo. Exibição sempre pt-BR
(`NumberFormat`/`String.format(Locale("pt","BR"))`), nunca ponto decimal.

### 4.3 Vazio, carregando, erro

- **Carregando** (primeira leitura DataStore/Room): esqueleto do grupo —
  cartões `#131A2E` com blocos `#1A2338` pulsando (alfa 0,5→1, 800ms), sem
  spinner de tela cheia; cabeçalho já visível com título. Máximo esperado
  <300ms; se passar de 3s, mostrar "Carregando suas configurações…" 14sp muted.
- **Vazio:** bairros sem nenhum item: ícone `LocationCity` 40dp muted +
  "Nenhum bairro mapeado ainda." + "Eles entram sozinhos quando o app lê uma
  oferta, ou cadastre pelo botão Novo." + botão `Cadastrar bairro` 48dp.
  Log vazio: "O robô ainda não tomou nenhuma decisão." Plataformas vazias:
  texto da §3.4. Busca sem resultado: §1.3.
- **Erro de leitura** (DataStore/Room ilegível): tela do grupo vira cartão de
  erro: "Não consegui ler suas configurações." + "Seus valores salvos não
  foram apagados." + botão `Tentar de novo`. **Nunca** cair para padrão de
  fábrica em silêncio nem gravar por cima.
- **Sem conexão** (grupo 7 / plataformas): estado mostrado, resto da tela
  funciona offline normalmente — configuração é local.

### 4.4 Confirmações destrutivas (textos exatos)

Diálogo M3: fundo `#131A2E`, raio 28dp, título 18sp Bold, corpo 15sp
`#CBD5E1`, botões 48dp lado a lado (cancelar à esquerda, texto muted;
confirmar à direita, cor da ação). Toque fora / voltar = cancelar.

| Ação | Título | Corpo | Confirmar |
|---|---|---|---|
| Excluir bairro | "Excluir bairro?" | "'{nome}' sai da lista e o robô para de bloquear por ele. Dá para cadastrar de novo depois." | `Excluir` (`#EF4444`) |
| Restaurar grupo 2 | "Restaurar padrões?" | "As faixas e travas de 'Quando vale a pena' voltam ao padrão de fábrica. Custos, metas, robô e cartão não mudam." | `Restaurar` |
| Restaurar cartão | "Restaurar padrão do cartão?" | "Modelo, tamanho, posição e comportamento do cartão voltam ao padrão de fábrica." | `Restaurar` |
| Sair da conta | "Sair da conta?" | "Você volta para a tela de entrada. Suas configurações ficam salvas neste aparelho." | `Sair` (`#EF4444`) |
| Ligar robô sem permissão de acessibilidade | "Falta a acessibilidade" | "Sem a permissão de acessibilidade o robô não consegue ler nem aceitar ofertas. Quer ativar agora?" | `Ativar agora` → grupo 6 item 6.6 |

Cancelar é sempre `Cancelar`. Nenhuma outra ação pede confirmação (autosave
é reversível editando de novo). Excluir bairro ganha **desfazer**: snackbar
5s "Bairro '{nome}' excluído." + ação `Desfazer` (restaura a mesma linha).

### 4.5 Telas pequenas, tablet, fonte grande

- Largura <360dp: grades de 2 campos viram 1 coluna; grade de modelos do
  cartão continua 2 colunas; chips quebram linha (`FlowRow`).
- Tablet / largura ≥600dp: conteúdo com largura máxima **640dp** centralizado
  (não esticar campo de R$/km pela tela toda); barra lateral permanece;
  prévia do cartão e miniatura mantêm as alturas da §2.1.
- Paisagem no celular: mesma rolagem; prévia fixa do grupo 5 encolhe para
  96dp para não comer a tela.
- Teclado aberto: campo em foco rola para cima do teclado (`imePadding` +
  `bringIntoView`); cabeçalho e "Salvo" continuam visíveis.

### 4.6 Acessibilidade

- Todo alvo ≥48×48dp (inclusive chip/segmented de 40dp visuais, lixeira,
  stepper, selo tocável). Espaçamento entre alvos ≥8dp.
- `contentDescription` em português em todo ícone-botão: "Voltar",
  "Excluir bairro {nome}", "Novo bairro", "Diminuir dias", "Aumentar dias",
  "Expandir Robô 1", "Recolher Robô 1", "Limpar busca". Ícone decorativo: null.
- Switch/chip/segmented anunciam estado (semântica M3) + rótulo completo:
  ex. "Considerar combustível, ligado". Slider anuncia valor com unidade:
  "Opacidade, 94 por cento".
- Fonte do sistema a 200%: nenhum texto cortado — linhas crescem (alturas são
  mínimas), grade de 2 campos vira 1 coluna acima de `fontScale 1.3`,
  subtítulo da tela inicial pode ir a 2 linhas. Título de tela pode quebrar
  em 2 linhas em vez de reticências.
- Cor nunca é o único sinal: selo tem texto, nota tem nome, estado do robô
  tem texto OK/falta, erro tem mensagem.
- Ordem de foco = ordem visual; sheet de bairro prende o foco; diálogo
  destrutivo foca o título e o botão seguro é o primeiro alcançável.

### 4.7 Atalhos e deep links internos

Destino tipado único: `SettingsDestination(group, itemId?)` — ids estáveis
em inglês (`car_costs`, `worth_it`, `goals`, `robot`, `card`, `permissions`,
`account`; itens: `consider_costs`, `robot_platforms`, `robot_rules`,
`robot_log`, `neighborhoods`, `vehicle`, `goals`, `permission_accessibility`,
`permission_overlay`, …). Abrir com `itemId`: rola até o item
(`animateScrollToItem`), expande a seção recolhida se preciso e destaca
(fundo `#26F5B800` + borda `#F5B800`, 2s, fade 300ms).

Mapa de atalhos existentes (todos corrigidos para o destino certo):
aba Robô → Plataformas = grupo 4 item plataformas · Regras = grupo 4 robô 1
expandido · Log = grupo 4 log expandido. Perfil antigo → Conta = grupo 7 ·
Veículo = grupo 1 · Metas & Trabalho = grupo 3 (não Métricas) · Recursos =
grupo 6. Home → custo/km = grupo 1 · meta = grupo 3. Aviso de permissão =
grupo 6 no item. Rota antiga `Profile` continua existindo como alias que
abre grupo 7 (compatibilidade com navegação salva/notificação).

### 4.8 Busca real (Fase 4; especificada agora)

Índice estático em código: cada item da §3 com rótulo, sinônimos
("gasolina, combustível, litro" → 1.5; "aceitar sozinho, automático" → 4.2;
"bairro, zona, bloquear" → 4.8; "meta, objetivo" → 3.1; …) e destino.
Busca ignora acento/caixa, casa por prefixo de palavra, ordena por grupo.
Resultado tocado abre grupo+item destacado (§4.7). Sem busca em valores
salvos nem em bairros (bairro tem busca própria na lista). Antes da Fase 4,
**não existe campo de busca** na tela (nem decorativo).

---

## 5. Migração antigo → novo

### 5.1 Mapa item a item

| Hoje | Novo lugar | Observação |
|---|---|---|
| Busca decorativa | some (volta real na Fase 4) | §4.8 |
| Cartões rápidos Cartão/Robô | somem | duplicavam a lista |
| Custos → aba Custos | Grupo 1 | sem aba, sem botão salvar |
| Custos → aba Critérios | Grupo 2 (2.1–2.6, 2.9) | distância máx. km vira info 2.5b; valor mínimo da oferta some (vale tarifa mínima do robô) |
| Custos → aba Preferências | Grupo 2 (2.7) + prévia 2.8 | exibição de lucro sai daqui (só grupo 5) |
| Metas e ritmo | Grupo 3 | dias/mês editável aqui e no grupo 1, mesmo campo |
| Robô e filtros → captura/estado | Grupo 4 item 4.1 | informação, não botão morto |
| Robô → aba Plataformas | Grupo 4 item 4.4 | monitorar passa a funcionar |
| Robô → aba Regras (robôs) | Grupo 4 itens 4.5/4.6 | + nota mínima R.8 |
| Cartão "Filtro de aceite" decorativo | **some** | nota mínima vira R.8/4.7 de verdade; limites próprios já existem por robô (R.12) |
| Regras por plataforma | Grupo 4 item 4.7 | nota mínima passa a valer |
| Robô → aba Log | Grupo 4 item 4.9 | log bom (traduzido, filtro), o da aba Robô |
| Bairros e zonas (página+abas) | Grupo 4 item 4.8 | excluir ganha diálogo+desfazer |
| Cartão → abas Aparência/Posição/Comportamento | Grupo 5, rolagem única | prévia fixa mantida |
| Permissões | Grupo 6 | + estado relido ao voltar |
| Licença e conexão | Grupo 7 itens 7.1/7.3 | estado real do servidor |
| Atualizações | Grupo 7 item 7.5 | mesmo cartão, recolhido |
| Perfil (rota própria) | Grupo 7; rota vira alias | sair da conta dentro |
| Aba Robô (configurações duplicadas) | vira operação + atalhos | configurar só no grupo 4 |
| Tela morta `OverlaySettingsScreen`, sliders mortos | apagados (Fase 1) | §6 |

### 5.2 O que some / vira automático

- Somem da tela (dados preservados, §3.8): campos legados do "Filtro de
  aceite", distância máx. e valor mínimo da oferta em Critérios, exibição de
  lucro duplicada, selos sempre-verdes, título duplicado.
- Vira automático: dias/horas com padrão sensato já vêm preenchidos;
  velocidade estimada e taxa da plataforma moram em "Avançado" recolhido;
  extraordinária/péssima aparecem e são editáveis como as outras faixas.
- Nada que o motor usa some da tela. Nada que some da tela era usado pelo
  motor (conferido no estudo) — exceto nota mínima, que passa a ser usada.

### 5.3 Garantia de não perder dados

1. **Mesmas chaves/colunas** (§3): a nova tela lê exatamente onde a antiga
   gravava. Atualizar o app não move dado nenhum.
2. **Correção de leitura (Fase 0):** `configFlow` passa a ler
   `max_pickup_minutes`, `estimated_time_speed_kmh`, `min_profit_per_ride`,
   `hours_worked_per_day`, `other_variable_cost_per_km`,
   `platform_fee_percent`, `enforce_pickup_limits`,
   `require_positive_profit` e a nova `extraordinary_per_km` (ausente =
   3,50). Valor que o motorista já tinha salvo e "não pegava" **passa a
   valer** — avisar no changelog do DEV; é o comportamento que ele esperava.
   Atenção: `min_profit_per_ride` hoje é sobrescrito a cada gravação pelo
   padrão 5,00; após a correção, vale o que estiver salvo.
3. **Consolidação de legados do veículo** (uma vez, na primeira abertura do
   grupo 1, sem mudar o total): manutenção efetiva exibida =
   `maintenanceCostPerKmBrl + maintenanceMonthlyBrl/monthlyKm` (se mensal >0);
   pneus idem com `tiresYearlyBrl/12/monthlyKm` + `depreciationPerKmBrl`;
   fixos exibidos = `financingMonthlyBrl + insuranceYearlyBrl/12 +
   ipvaYearlyBrl/12`. Ao editar o campo, grava o total na coluna principal e
   zera os legados correspondentes na mesma transação, com a ajuda mostrando
   a composição enquanto houver legado ("Inclui seguro e IPVA antigos:
   R$ {x}/mês."). `monthlyKm` (padrão 3000) só serve de denominador aqui e
   deixa de ser recalculado. Se `monthlyKm ≤ 0`, usa 3000.
4. **Tamanho do cartão 40–59%** salvo: lido como 60% (era o aplicado).
5. **Snapshot de backup:** formato inalterado — continua sendo o JSON da
   config + Room serializado, painel guarda sem interpretar. Campos novos
   (`extraordinary_per_km`, `minAcceptGrade`) são aditivos: snapshot antigo
   restaura com padrão (3,50 / sem trava); snapshot novo restaurado em versão
   antiga ignora o desconhecido (Moshi) — testar os dois sentidos (§6).
   Restauração continua só com banco vazio e **auto-aceite nunca religa
   sozinho** ao restaurar (regra atual mantida e coberta por teste).
6. **Room:** nenhuma mudança de schema nesta reformulação (sem migração,
   sem risco de "app não abre"). Se um dia precisar, migração escrita +
   teste com banco v7 real, nunca destrutiva.
7. **Rollback:** como nenhuma chave muda de nome, voltar para a versão
   anterior do APK lê os mesmos dados (só perde extraordinária/nota mínima
   customizadas, que a versão antiga ignora).

---

## 6. Fases, critérios de aceite, PRs e testes

Fluxo por PR (regra do Eliezer): implementar → testar → commit/PR/merge no
GitHub → deploy com backup → publicar DEV → Eliezer testa → autorização →
final. `versionCode` só cresce; não tocar `signingConfigs`/`applicationId`.
Um PR = uma fase ou um grupo; nunca misturar limpeza com comportamento.

### Fase 0 — Consertos invisíveis (sem mudar a tela)

Aceite testável:
- [ ] Cada um dos 8 campos † salva, fecha e reabre o app e mantém o valor.
- [ ] Desligar "Monitorar" de uma plataforma para de ler ofertas dela;
      religar volta a ler (aba Robô e Ajustes gravam o mesmo).
- [ ] Elétrico: salvar preço/consumo, sair e voltar mostra os mesmos valores.
- [ ] Meta "5.200,00" digitada com ponto resulta em diária 200,00 (26 dias).
- [ ] Nota do passageiro 6,0 / R$/km negativo não gravam (erro inline).
- [ ] Tamanho do cartão salvo em 40% é lido/aplicado como 60%.
- [ ] Gravações simultâneas (slider + painel liberando captura) não se
      sobrescrevem; falha de escrita aparece na tela.

PRs: `fix(config): ler campos que salvavam e não relêem` (store+parse) ·
`fix(robot): chave monitorar plataforma` · `fix(vehicle): elétrico` ·
`fix(goals): parse pt-BR` — podem ser 1 PR só se o diff ficar pequeno.
Arquivos: alterar `data/local/OverlayRobotConfigStore.kt`,
`domain/rides/RideEvaluationEngine.kt` (só se preciso), telas atuais só onde
a validação entra. Criar `domain/…/PtBrNumber.kt`. Testes:
`OverlayRobotConfigStoreTest` (round-trip de **todas** as chaves),
`PtBrNumberTest`, teste de escrita concorrente, teste elétrico.

### Fase 1 — Limpeza e atalhos

Aceite:
- [ ] Sem campo de busca e sem cartões rápidos na tela inicial.
- [ ] Atalhos da aba Robô e do Perfil caem no grupo/item certo, destacado.
- [ ] Barra inferior visível em Configurações; abrir Ajustes mostra a inicial.
- [ ] Código morto apagado e build/lint/testes verdes; nenhum comportamento
      de configuração muda (mesmas chaves, mesmos valores).

PRs: `chore(settings): apagar tela morta de overlay e sliders` (apagar
`OverlaySettingsScreen.kt`, `SettingsSemaforoComponents.kt`,
`SettingsRobotTabComponents.kt` após confirmar zero usos) ·
`feat(settings): deep link por grupo/item` (criar
`ui/sections/settings/SettingsDestination.kt`, alterar navegação e
`SettingsScreen.kt`). Testes: UI (Robolectric) de navegação por atalho;
grep de zero referências ao código apagado.

### Fase 2 — Nova árvore, grupo a grupo

Ordem sugerida (menor risco primeiro): 3 Metas → 1 Custos → 2 Quando vale a
pena → 5 Cartão → 6 Permissões → 4 Robô (+bairros/log). Um PR por grupo:
`feat(settings): grupo Metas na nova árvore`, etc. Cada PR: tela nova do
grupo + remoção da página/aba antiga correspondente + testes do grupo.
Arquivos novos em `ui/sections/settings/` (`SettingsHomeScreen.kt`,
`CarCostsGroup.kt`, `WorthItGroup.kt`, `GoalsGroup.kt`, `RobotGroup.kt`,
`CardGroup.kt`, `PermissionsGroup.kt`, `AccountGroup.kt`,
`SettingsComponents.kt` com campo/chave/slider/stepper/selo compartilhados,
`SettingsViewModel.kt` com a fila de autosave). Ao fim: apagar
`SettingsScreen.kt` monolítico, `SettingsCostsAndEvaluationPage.kt`,
`SettingsGoalsPage.kt`, `SettingsTabStrip.kt`, `SettingsHomeComponents.kt`
(substituído), `CardSettingsScreen.kt` (substituído pelo grupo 5).

Aceite por grupo (além dos itens da §3/§4 daquele grupo):
- [ ] Todo campo salva sozinho, mostra "Salvo", sobrevive a fechar/abrir.
- [ ] Valor salvo na versão antiga aparece igual na tela nova (teste de
      migração com fixture de DataStore/Room da v455).
- [ ] Validação inline com as mensagens exatas; inválido não grava.
- [ ] Acessibilidade: alvos ≥48dp, descrições, fonte 200% sem corte
      (screenshot test ou conferência manual registrada no PR).
- [ ] Nenhum botão "Salvar"; voltar nunca pede para descartar.

Testes: unit do ViewModel/autosave (debounce, fila, falha), UI por grupo
(tocar chave → persistiu; digitar inválido → erro e não persistiu),
migração (fixture antiga → valores iguais), snapshot (restaurar antigo e
novo). Robô (grupo 4) exige teste com ofertas reais no DEV antes da final.

### Fase 3 — Conta e aplicativo + Perfil unificados

Aceite:
- [ ] Grupo 7 mostra conta, assinatura, servidor real e atualizações.
- [ ] Rota antiga do Perfil abre o grupo 7; sair da conta funciona de lá.
- [ ] "Licença e conexão" não existe mais; nenhum dado de sessão muda.
PR: `feat(settings): grupo Conta e aplicativo` (criar `AccountGroup.kt`,
alterar navegação; apagar `ProfileScreen.kt` após migrar o conteúdo).
Testes: UI do grupo, sair da conta (diálogo → login), alias da rota antiga.

### Fase 4 — Refinos

Aceite:
- [ ] Busca real encontra item por rótulo e sinônimo, abre destacado (§4.8).
- [ ] Nota mínima do robô barra no motor com motivo no log; "Sem trava" =
      comportamento anterior (teste de regressão do aceite).
- [ ] Avançado recolhido (grupo 2 e robôs) lembra aberto/fechado só na sessão.
- [ ] Textos de ajuda conferidos contra a §3 (revisão de português).
PRs: `feat(settings): busca de configurações` ·
`feat(robot): nota mínima de aceite` (motor + UI + log) ·
`polish(settings): avançado e textos`. Testes: unit do índice de busca,
unit do motor (nota mínima por robô e por plataforma, precedência),
regressão completa de `RideEvaluationClassificationTest`.

### Testes que precisam existir ao final (nomes sugeridos)

Unit: `PtBrNumberTest`, `OverlayRobotConfigStoreTest` (round-trip total),
`SettingsAutosaveTest`, `RobotMinGradeTest`, `SettingsSearchIndexTest`,
`GoalsSyncTest`, `VehicleLegacyConsolidationTest`.
UI (Robolectric): `SettingsNavigationTest` (atalhos/destaque),
`SettingsGroup*Test` por grupo, `NeighborhoodSheetTest`.
Migração/compat: `SettingsMigrationFixtureTest` (dados v455),
`BackupSnapshotCompatTest` (antigo→novo e novo→antigo, auto-aceite não
religa). Rodar `gradlew test` + `lint` + build debug a cada PR; painel sem
mudança (nenhum endpoint novo) — `npm test` só se algo do painel for tocado.

---

## 7. [DECISÃO] pendentes do Eliezer — recomendação assumida

| # | Decisão | Recomendação (assumida nesta spec) | Impacto se escolher o contrário |
|---|---|---|---|
| 1 | Busca real ou tirar o campo? | **Busca real na Fase 4**; até lá, sem campo. Índice estático, custo baixo, resolve "onde fica isso?" com ~110 itens. | Tirar de vez: apaga §4.8 e o PR de busca; resto intacto. |
| 2 | Nota mínima do robô: implementar ou tirar seletores? | **Implementar por robô + por plataforma, padrão "Sem trava"** (§3.4 R.8). É o que os seletores sempre prometeram; padrão neutro não muda o aceite de ninguém. | Tirar: some R.8 e o chips de 4.7; `minGrade` salvo continua ignorado; Fase 4 encolhe. |
| 3 | Dois robôs ou um só? | **Manter os dois** (curtas/longas): é o coração do aceite atual e há motorista com os dois configurados. | Um só: exige migração de `robots_json` (qual sobrevive?), perde a estratégia curta/longa; não recomendado. |
| 4 | Perfil dentro de Configurações? | **Dentro (grupo 7)**, rota antiga vira alias. Um lugar só para conta/assinatura/sair. | Separado: grupo 7 vira só servidor/atualizações e o Perfil continua duplicando assinatura; atalhos precisam de dois destinos. |
| 5 | Ordem das fases | **Fase 0 primeiro** (consertos invisíveis): o que o motorista ajusta passa a valer antes de qualquer mudança visual; risco baixo e benefício imediato no DEV. | Árvore primeiro: tela nova sobre bugs de leitura — campo novo continuaria "não pegando" e a confiança na reformulação cai. |

Nenhuma decisão trava as Fases 0–3. As decisões 1 e 2 só precisam de resposta
antes da Fase 4; a 4, antes da Fase 3.
