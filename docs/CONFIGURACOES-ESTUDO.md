# Estudo completo da aba de Configurações — inventário, problemas e proposta de reestruturação

> Pedido do Eliezer em 27/12/2026: reformulação completa da aba de Configurações,
> que hoje tem "muita função dentro de função". Este documento é o **estudo**:
> inventário item a item do que existe, mapa de problemas e proposta de nova
> estrutura. **Nada foi implementado ainda** — a implementação segue o fluxo
> combinado (implementar → testar → commit/PR/merge → deploy com backup →
> publicar DEV → Eliezer testa → só com autorização publicar a final).
>
> **Especificação técnica detalhada** (estado atual medido componente a
> componente + nova tela para programar):
> [`CONFIGURACOES-ESPECIFICACAO-TECNICA.md`](CONFIGURACOES-ESPECIFICACAO-TECNICA.md).
>
> Base: código da `main` na versão 455 (3.7.31). Evidências citadas como
> `arquivo:linha`, caminhos relativos a `app/app/src/main/java/com/example/`
> salvo indicação contrária.

## Resumo executivo (linguagem simples)

- Foram mapeados **cerca de 110 controles** (campos de digitar, botões, chaves,
  seletores e sliders) espalhados em **8 páginas** dentro de Configurações,
  algumas com abas dentro de abas. O caminho mais fundo tem **4 níveis**.
- A reclamação do Eliezer se confirma no código: há **função dentro de função**,
  entradas duplicadas, uma **busca que não busca nada**, uma página
  ("Licença e conexão") que **não configura conexão nenhuma**, e duas telas
  diferentes para o robô e para o cartão.
- Pior: **vários campos salvam mas não "pegam"** — o valor volta ao padrão
  quando o app relê a configuração (bug de leitura no DataStore). E um cartão
  inteiro de regras do robô ("Filtro de aceite") é **decorativo**: parece
  funcionar, mas o motor não usa aqueles valores.
- A proposta reorganiza tudo em **7 grupos pensando no motorista**, com cada
  configuração morando em **um lugar só**, salvamento igual em todo lugar
  (automático, com aviso), e sem perder nenhuma configuração já salva.

---

## 1. Como é hoje: mapa de navegação

### 1.1 Entrada

- Na barra inferior do celular a aba se chama **"Ajustes"** (última das 5:
  Início, Corridas, Robô, Métricas, Ajustes); dentro, o título é
  **"Configurações"** (`ui/navigation/RodaNorteNavigation.kt:221-227`,
  `ui/sections/SettingsHomeComponents.kt:136`).
- Ao entrar em Ajustes no celular, **a barra inferior some**; só sai pela seta
  voltar ou pelo botão voltar do Android (`RodaNorteNavigation.kt:597`,
  `SettingsScreen.kt:162-165`). No tablet a barra lateral permanece.
- **Nenhum atalho abre direto na página certa**: os botões "Plataformas /
  Regras / Log" da aba Robô e as linhas do Perfil (Conta, Recursos, Veículo)
  caem na tela inicial de Ajustes, e o motorista precisa navegar de novo
  (`RodaNorteNavigation.kt:738-740`, `ProfileScreen.kt:154-191`). A linha
  "Metas & Trabalho" do Perfil cai em **Métricas**, não em "Metas e ritmo".
- A tela **lembra onde o motorista parou** (página e aba interna) e reabre lá,
  em vez de voltar para o início de Configurações (`SettingsScreen.kt:167,261-262`).

### 1.2 Tela inicial de Configurações

Ordem visual real (`SettingsScreen.kt:307-387`):

1. Campo **"Buscar configuração..."** — **não filtra nada**, é decorativo
   (`SettingsScreen.kt:169,321-331`).
2. Dois cartões rápidos: **"Cartão da corrida"** e **"Robô de Corrida"** —
   duplicam entradas que também estão na lista abaixo; o selo é sempre verde,
   mesmo escrito "Pausado" (`SettingsScreen.kt:333-353,1431-1490`).
3. Título "Configurações" (abaixo da busca e dos cartões).
4. Três grupos com 8 páginas:

| Grupo | Página | O que tem dentro |
|---|---|---|
| COMO VOCÊ TRABALHA | Robô e filtros de corrida | captura, liga/desliga, plataformas, regras (2 robôs + filtro + regra por plataforma), log |
| COMO VOCÊ TRABALHA | Bairros e zonas | lista de bairros, classificar Bom/Médio/Ruim, cadastrar |
| COMO VOCÊ TRABALHA | Custos do carro | abas Custos / Critérios / Preferências (tela cheia) |
| COMO VOCÊ TRABALHA | Metas e ritmo | meta diária/mensal, diluição (tela cheia) |
| CARTÃO DA CORRIDA | Cartão da corrida | abas Aparência / Posição / Comportamento (tela cheia) |
| APLICATIVO | Permissões do aparelho | 5 permissões do Android + GPS |
| APLICATIVO | Licença e conexão | só selo de assinatura + botões Perfil/Mural |
| APLICATIVO | Atualizações do app | verificar/baixar/instalar |

### 1.3 Dois comportamentos diferentes para o mesmo gesto

- **3 páginas abrem em tela cheia** (Custos, Cartão, Metas): a tela inicial some.
- **5 páginas abrem "dentro" da inicial** (Robô, Bairros, Permissões, Licença,
  Atualizações): busca + cartões rápidos continuam no topo empurrando o
  conteúdo para baixo. É o padrão "função dentro de função"
  (`SettingsScreen.kt:272-300` × `378-387`).

### 1.4 Profundidade (quantos toques até chegar)

| Caminho | Níveis |
|---|---|
| Ajustes → qualquer página | 2 |
| Ajustes → Robô → aba Plataformas/Regras/Log | 3 |
| Ajustes → Bairros → aba Mapeados/Novo bairro | 3 |
| Ajustes → Custos do carro → aba Critérios/Preferências | 3 |
| Ajustes → Cartão da corrida → aba Posição/Comportamento | 3 |
| Ajustes → Licença → Meu Perfil → Sair da conta → diálogo | **4 (mais fundo)** |
| Aba Robô → "Regras" → Ajustes (genérico) → Robô → aba Regras | 4 toques para o que o rótulo promete em 1 |

---

## 2. Inventário item a item

Convenções: **padrão** = valor de fábrica; **salva em** = onde fica guardado
(Room = banco do app; DataStore = arquivo de preferências
`rodanorte_overlay_robot_config`); **†** = campo que salva mas **não relê**
(volta ao padrão — bug, ver seção 3).

### 2.1 Custos do carro → aba "Custos"

Tela "Custos e Avaliação de Corridas", abas Custos/Critérios/Preferências e
botão fixo **"Salvar Alterações"** que grava tudo de uma vez; salvar **não volta**
de tela (`SettingsCostsAndEvaluationPage.kt:82-86,374-449`). No topo, cartão
somente-leitura "CUSTO REAL ESTIMADO POR KM" — que **ignora as chaves**
"Considerar…" da aba Preferências, podendo mostrar custo diferente do que o
motor desconta (`SettingsCostsAndEvaluationPage.kt:923-958`).

| Campo (rótulo exato) | Unidade | Padrão | Salva em | Quem usa |
|---|---|---|---|---|
| Preço da gasolina (elétrico: Preço da energia) | R$/L ou R$/kWh | vazio (ex. 5,80) | Room `vehicle_profiles.fuelPricePerLiterBrl` | custo de combustível/km; vazio usa 5,80 oculto |
| Consumo médio (elétrico: Consumo) | km/L ou km/kWh | vazio (ex. 8,0) | Room `referenceConsumptionKmPerL` / `referenceEfficiencyKmPerKwh` | custo/km e autonomia. **Bug**: elétrico reabre mostrando o campo de combustão |
| Manutenção | R$/km | vazio | Room `maintenanceCostPerKmBrl` (zera o mensal) | custo variável/km |
| Pneus, desgaste e depreciação | R$/km | vazio | Room `tireCostPerKmBrl` (zera depreciação e pneus/ano) | custo variável/km |
| Outros custos variáveis † | R$/km | 0 | DataStore `other_variable_cost_per_km` | custo variável/km (só com a chave de manutenção ligada) |
| Custos fixos mensais | R$/mês | vazio | Room `financingMonthlyBrl` + diário derivado (zera seguro/IPVA) | custo fixo por hora |
| Dias trabalhados/mês | dias | 26 | DataStore **e** Room (dois lugares) | rateio do fixo e metas |
| Horas trabalhadas por dia † | h/dia | 8 | DataStore `hours_worked_per_day` | rateio do fixo |
| Modelo | texto | vazio | Room `vehicleModel` | exibição |
| Placa | texto (máx. 8) | vazio | Room `plate` | exibição |
| Odômetro | km | vazio | Room `currentOdometerKm` | manutenção; 0/vazio mantém o anterior (não dá para corrigir para baixo) |
| Tanque (elétrico: Bateria) | L ou kWh | 50 / 60 | Room `tankCapacityLiters` / `batteryCapacityKwh` | autonomia estimada |
| Propulsão | — | combustão | Room `propulsionType` | troca rótulos; **não dá para mudar nesta tela** |

Avisos: salvar **apaga silenciosamente** o detalhamento antigo (seguro, IPVA,
manutenção mensal, pneus por ano, depreciação) e recalcula o km mensal como
dias × horas × 30. Preço/consumo digitados **perdem** para o último
abastecimento registrado, sem aviso na tela.

### 2.2 Custos do carro → aba "Critérios" (faixas do semáforo)

| Campo | Unidade | Padrão | Salva em | Quem usa |
|---|---|---|---|---|
| Valor mínimo por km | R$/km bruto | 2,20 | DataStore `target_per_km` | abaixo = no máximo RUIM |
| Valor bom por km | R$/km bruto | 2,50 | `good_per_km` | abaixo = no máximo MÉDIA |
| Valor ideal por km | R$/km bruto | 3,00 | `great_per_km` | abaixo = no máximo BOA |
| (oculto) Extraordinária 3,50 / Péssima 1,30 | R$/km | fixos | não editável | tetos da classificação |
| Ganho mínimo por hora | R$/h líquido | 40 | `target_per_hour` | abaixo = no máximo MÉDIA |
| Lucro mínimo/corrida † | R$ líquido | 5,00 | `min_profit_per_ride` | rebaixa nota |
| Tempo máx. embarque † | min | 10 | `max_pickup_minutes` | rebaixa nota |
| Distância máx. embarque | km | 3,0 | legado do robô | **praticamente ninguém** (vale o do Robô 1) |
| Margem desejada | % | 30 | `target_profit_margin_pct` | pontos da nota |
| Valor mínimo da oferta | R$ bruto | 10,00 | legado do robô | **ninguém** na classificação |
| Taxa da plataforma † | % | 0 | `platform_fee_percent` | descontaria do bruto, mas nunca relê → sempre 0 |
| Velocidade média p/ estimar tempo † | km/h | 30 | `estimated_time_speed_kmh` | tempo estimado = distância ÷ velocidade |

Texto de ajuda desatualizado: fala em "ÓTIMA" (o nome real é "Excelente") e
omite Péssima/Extraordinária e as outras travas da nota
(`SettingsCostsAndEvaluationPage.kt:611-615`).

### 2.3 Custos do carro → aba "Preferências"

| Item | Tipo | Padrão | Salva em | Quem usa |
|---|---|---|---|---|
| Considerar combustível | chave | ligado | `include_fuel` | motor de avaliação |
| Considerar manutenção e desgaste | chave | ligado | `include_maintenance` | motor (inclui "outros variáveis") |
| Considerar custos fixos | chave | ligado | `include_fixed` | motor |
| Rebaixar embarque acima do limite † | chave | ligado | `enforce_pickup_limits` | motor; nunca relê → sempre ligado |
| Exibição de lucro: Percentual / Valor líquido | seletor | Valor líquido | `profit_display_mode` | cartão; **duplicado** no Cartão da corrida |
| Prévia de classificação (Valor/Embarque/Viagem) | simulação | 22,00 / 1,2 / 6,0 | não salva | mesmo motor do robô |
| Restaurar padrões | botão + diálogo | — | só rascunho; grava se salvar depois | critérios/preferências (não restaura dias/horas/outros) |

### 2.4 Metas e ritmo

| Item | Tipo | Padrão | Salva em | Quem usa |
|---|---|---|---|---|
| Meta diária | campo R$/dia | 200,00 | derivada da mensal | projeção, calendário, home |
| Meta mensal | campo R$/mês | 5.200,00 | `monthly_goal` | idem |
| Dias trabalhados/mês | só exibição | 26 | lê de Custos | conversão diária↔mensal |
| Diluição automática de metas | chave | ligado | `enable_goal_carryover` | redistribui saldo/déficit |
| Salvar Metas & Ritmo | botão | — | — | não volta de tela |

Bug: digitar "5.200,00" com ponto de milhar quebra a conta sem aviso
(`SettingsGoalsPage.kt:391-392`). A meta diária sempre vence no salvar.

### 2.5 Robô e filtros de corrida

Estrutura: cartão de captura (somente leitura, decisão do painel ADM), cartão
do robô, abas **Plataformas / Regras / Log** (`SettingsScreen.kt:391-1016`).
Chaves do topo salvam **na hora**; a aba Regras só grava no botão
**"Salvar Configurações"** — sair sem salvar descarta, sem aviso.

| Item | Tipo | Padrão | Salva em | Quem usa |
|---|---|---|---|---|
| Captura de Prints & Leitor + contadores | exibição | decisão ADM | `admin_screen_capture_authorized` | leitor de ofertas |
| Robô de Aceite Automático | chave | desligado | `auto_accept_enabled` | motor de aceite |
| Bolha Flutuante do Robô | chave | desligado | `floating_bot_bubble_enabled` | bolha na tela |
| Plataformas: AUTO/MANUAL por app | seletor por plataforma | padrão do painel | `platform_mode_overrides` | AUTO aceita sozinho; MANUAL só mostra |
| Robô 1 — Corridas curtas (ligado) e Robô 2 — Corridas longas (desligado), cada um com: R$/km mínimo, Lucro/h mínimo, Lucro mínimo/corrida, Tarifa mínima, Embarque máx. km/min, Nota mínima do passageiro, Bloquear bairros RUIM, Bloquear bairro não mapeado, Exigir distância e tempo completos | 10 controles × 2 robôs | R1: 2,20 / 40 / 5 / 10 / 3,5 km / 10 min / 4,50 · R2: 1,80 / 35 / 3 / 5 / 4,0 / 12 / 4,50 | JSON `robots_json` | basta um robô aprovar para aceitar |
| Cartão "FILTRO DE ACEITE DO ROBÔ": nota mínima (Média/Boa/Excelente/Extraordinária), "Usar limites próprios" + 6 campos, 3 chaves de bloqueio globais | seletores/campos/chaves | Boa / desligado | campos legados † | **ninguém — cartão decorativo** |
| Regras por plataforma: regra própria + embarque máx., R$/km mínimo, lucro mínimo, nota mínima | chave + 3 campos + seletor | desligado / 2,0 / 2,50 / 8,00 / Boa | JSON `platform_robot_filters` | substitui limites do robô (menos a nota mínima, que ninguém usa) |
| Log | exibição (10 eventos, código bruto) | — | `robot_log_json` | conferência |

Detalhes que importam:
- **Não existe "nota mínima para aceite" no motor**, apesar de dois seletores
  (global e por plataforma). Quem barra é só o conjunto de limites numéricos.
- O texto "Usando a central: embarque até…" é **falso**: o aceite usa os
  limites de cada robô, não os da central.
- Campos dos robôs **não têm trava de valor** (nota do passageiro maior que 5,
  negativos e valores absurdos gravam).
- A aba **Robô** (principal) é uma **segunda tela** para as mesmas
  configurações, com textos diferentes e log melhor (traduzido, com filtro).
  Lá, a chave de ligar/desligar plataforma está **quebrada**: não desativa o
  monitoramento, só força MANUAL. Resultado: **não dá para parar de monitorar
  uma plataforma** em nenhuma tela.

### 2.6 Bairros e zonas

Abas Mapeados / Novo bairro (`SettingsScreen.kt:1018-1226`): lista com nome e
classificação, tocar abre o formulário de classificação (Bom/Médio/Ruim +
motivo opcional), lixeira **exclui na hora, sem confirmação**. Bairros lidos
nos cartões entram sozinhos. Salva em Room `neighborhood_rules` (sem dono:
vale para o aparelho). Quem usa: classificação e bloqueios do robô.

### 2.7 Cartão da corrida

Prévia fixa no topo (chips Recusar/Atenção/Aceitar + botão "Testar na tela") e
abas Aparência / Posição / Comportamento (`CardSettingsScreen.kt:153-331`).
Tudo salva **na hora**, a cada toque e a cada passo de slider, sem botão salvar.

| Aba | Itens (padrão) |
|---|---|
| Aparência | Modelo do cartão: 6 modelos (Compacto, Completo, Premium, Vertical, Inteligente, Minimalista; padrão Vertical) · Opacidade 65–100% (94) · Tamanho 40–110% (100; na prática o cartão real não fica abaixo de 60) · Mostrar: Ganho por km, Ganho por hora, Lucro líquido (ligados), Ganho por minuto (desligado) · Exibição do lucro: Percentual/Valor líquido · Restaurar padrão (volta para Premium/85%/75% — **diferente do padrão de fábrica**) |
| Posição | 5 posições prontas (Topo, Centro, Acima Aceitar, Sup. Dir., Inf. Dir.) · arrastar numa miniatura de celular · ajuste fino X/Y 0–100% |
| Comportamento | Tempo na tela 5–60s (25) · Modo de registro: Auto-registrar / Por toque · Vibrar ao aparecer (ligado) · Horário silencioso (ligado, 22h–7h; silencia só a notificação, não o cartão) |

Existe uma **segunda tela inteira do cartão morta no código**
(`OverlaySettingsScreen.kt`, 1.380 linhas, sem nenhum uso), com faixas e
"restaurar" diferentes. Também há código morto de semáforo com sliders
tricolores (`SettingsSemaforoComponents.kt`) e de robô com sliders
(`SettingsRobotTabComponents.kt`) que não aparecem na tela.

### 2.8 Permissões, Licença, Atualizações, Perfil

- **Permissões**: Localização GPS (+ chave "Gravar distância por GPS"),
  Overlay, Background/Notificações, Bateria, Acessibilidade — botão só aparece
  se pendente; abre a tela do Android (`SettingsScreen.kt:1232-1315`).
- **Licença e conexão**: nenhum campo de servidor ou chave; só selo
  "Assinatura Ativa" (se houver) e botões "Meu Perfil" / "Mural & Avisos".
  O parâmetro de URL do servidor é recebido e **nunca usado**
  (`SettingsScreen.kt:140,1317-1382`).
- **Atualizações**: versão instalada, verificação automática ao abrir, botão
  "Verificar novamente", baixar/instalar com progresso e permissão de
  instalar apps (`AppUpdateSettingsCard.kt:54-299`).
- **Perfil** (rota própria, só leitura): nome, assinatura (duplicada da
  Licença), linhas de resumo que levam para lugares genéricos/errados,
  segurança da sessão e "Sair da conta" com diálogo de confirmação
  (`ProfileScreen.kt:61-268`).

### 2.9 Onde as configurações moram e o que sincroniza

- **Um objeto único** `RideEvaluationConfig` (domínio) gravado chave a chave
  num DataStore; veículo e bairros em Room (banco v7, 11 tabelas).
  (`domain/rides/RideEvaluationEngine.kt:214-400`,
  `data/local/OverlayRobotConfigStore.kt:28-30,128-383`)
- **Não há endpoint de configurações no painel.** A config viaja dentro do
  snapshot de backup (`PUT /api/v1/backup`), que sobe no próximo gatilho
  (ciclo de 5 min, app em segundo plano, corrida registrada) — mudar uma
  configuração **não envia na hora**. O painel guarda o JSON sem interpretar.
- **Restauração só com banco vazio** (reinstalação); auto-aceite nunca religa
  sozinho ao restaurar. Dois aparelhos na mesma conta sobrescrevem o snapshot
  inteiro, sem mesclar.
- O que o **painel manda para o app**: robô liberado pela licença, captura de
  prints autorizada, catálogo de plataformas. São **quatro interruptores de
  robô em série** (licença, captura, aceite automático, cada robô) em três
  lugares diferentes — difícil saber por que o robô não aceitou.
- Configurações globais do painel (custo/km padrão etc.) **não alimentam o
  app**: são dois sistemas de rentabilidade independentes, com padrões
  diferentes (painel 1,20/1,80/25 × app 2,20/40).

---

## 3. Mapa de problemas

### 3.1 Problemas que o motorista sente

1. **Função dentro de função**: abas dentro de páginas dentro da aba, com a
   tela inicial persistindo atrás de 5 páginas e sumindo em 3.
2. **Busca decorativa** que não busca.
3. **Entradas duplicadas**: cartão e robô aparecem 2× na inicial; robô tem
   2 telas; cartão tem 2 telas no código; assinatura em 2 lugares; metas em 3;
   exibição de lucro em 2; chaves de bloqueio com o mesmo nome em 3 lugares.
4. **Atalhos que não levam ao lugar**: Robô→Regras e Perfil→Veículo caem no
   genérico; Perfil→Metas cai em Métricas.
5. **Nomes confusos**: aba "Ajustes" × título "Configurações"; "Robô de
   Corrida" × "Robô e filtros de corrida" × "Robô de Aceite Automático";
   três "mínimos" diferentes (faixa da central, mínimo do robô, legado).
6. **Modelos de salvamento misturados**: parte salva na hora, parte exige
   botão, parte descarta em silêncio; excluir bairro é imediato sem confirmar.
7. **Página "Licença e conexão" sem conexão** e subtítulo prometendo o que
   não tem.

### 3.2 Problemas de funcionamento (bugs achados no estudo)

1. **8 campos salvam mas não relêem** († nas tabelas): horas/dia, outros
   custos variáveis, lucro mínimo/corrida, tempo máx. de embarque, taxa da
   plataforma, velocidade estimada, "rebaixar embarque" e afins voltam ao
   padrão. O motorista ajusta e o ajuste some.
   (`OverlayRobotConfigStore.kt:149-213` × `362-369`)
2. **Cartão "Filtro de aceite do robô" inteiro decorativo** + nota mínima de
   aceite inexistente no motor + texto "Usando a central" falso.
3. **Campos inócuos em Critérios**: distância máx. de embarque e valor mínimo
   da oferta (valem os do robô).
4. **Chave de plataforma quebrada** na aba Robô; impossível desligar
   monitoramento de uma plataforma.
5. **Elétrico**: consumo reabre errado; preço de energia gravado no campo
   "por litro".
6. **Metas**: ponto de milhar quebra a conta; diária sempre vence.
7. **Salvar Custos apaga detalhamento** (seguro/IPVA/etc.) e sobrescreve km
   mensal; resumo de custo ignora as chaves "Considerar…".
8. **Três "padrões" divergentes** de restaurar do cartão; restaurar não volta
   posição/duração/registro/vibração/silêncio.
9. **Tamanho do cartão 40–55%** salvável mas nunca aplicado (piso real 60%).
10. **Escrita sem trava**: cada passo de slider regrava ~70 chaves; escritas
    simultâneas (ex.: painel liberando captura enquanto o motorista mexe num
    slider) podem se sobrescrever. Falha de escrita é silenciosa.
11. **Contrato quebrado mural/notificações** pode abortar o ciclo que subiria
    o backup das configurações (detalhe fora do escopo, registrado aqui).
12. **Código morto grande**: tela de overlay (1.380 linhas), sliders de
    semáforo/robô, 28 campos legados, campos salvos que ninguém usa
    (`goodPerHourBrl`, `badPerHourBrl`, notas de passageiro de referência…).

### 3.3 Riscos ao mexer

- **Não perder o que o motorista já configurou**: DataStore e Room têm
  motoristas reais com valores salvos; toda mudança de chave/campo precisa de
  migração de leitura (ler o antigo, gravar no novo) e teste com dados de
  exemplo antigos.
- **Snapshot de backup** carrega a config inteira em JSON: mudar o formato sem
  cuidado quebra restauração em reinstalação. Manter compatibilidade de
  leitura das versões anteriores.
- **Robô é dinheiro e conta do motorista**: qualquer mudança de regra de
  aceite precisa ir primeiro ao DEV e ser testada com ofertas reais antes da
  final, como manda o fluxo combinado.
- **Banco Room v7 sem migração destrutiva**: faltar migração = app não abre.
  Mudança de tabela exige migração escrita e testada.

---

## 4. Proposta de reestruturação

### 4.1 Princípios (simples, para não repetir o problema)

1. **Cada configuração mora em um lugar só.** Sem duplicar em duas telas.
2. **No máximo 2 níveis**: Configurações → grupo → itens na mesma rolagem.
   Nada de aba dentro de aba.
3. **Salvar igual em todo lugar**: salvou na hora, com aviso discreto
   "Salvo". Sem botão salvar escondido, sem descarte silencioso.
4. **Nome pelo que o motorista entende**, não pelo nome interno: "Quanto
   custa rodar", "Quando vale a pena", "Robô que aceita sozinho".
5. **O que é do painel aparece como informação**, não como botão que não faz
   nada (captura, licença).
6. **Busca de verdade ou nenhuma busca.**
7. **Atalho leva direto ao item** (Robô→Regras abre Regras; Perfil→Veículo
   abre Veículo), com destaque temporário no item.

### 4.2 Nova árvore proposta (7 grupos)

```
Configurações
├─ 1. Meu carro e custos
│    modelo, placa, propulsão (combustão/elétrico), tanque/bateria,
│    preço do combustível/energia, consumo, manutenção R$/km,
│    pneus/desgaste R$/km, outros variáveis R$/km, custos fixos mensais,
│    dias/mês, horas/dia, odômetro
│    + cartão "Seu custo por km" (com as chaves Considerar… do lado)
├─ 2. Quando vale a pena (semáforo)
│    faixas R$/km (mínimo/bom/ideal + extraordinária/péssima visíveis),
│    ganho mínimo por hora, lucro mínimo por corrida, margem desejada,
│    embarque máximo (km e min), velocidade média estimada,
│    taxa da plataforma, chaves Considerar… (combustível/manutenção/fixos),
│    prévia de classificação
├─ 3. Metas
│    meta mensal, meta diária (sincronizadas, com dias/mês editável aqui),
│    diluição automática
├─ 4. Robô que aceita sozinho
│    estado geral (licença + captura + ligado, explicando cada trava),
│    bolha flutuante, plataformas (monitorar liga/desliga + AUTO/MANUAL),
│    Robô 1 e Robô 2 (limites e bloqueios, com trava de valores),
│    regra por plataforma (opcional, recolhida),
│    bairros e zonas (lista + classificar)
│    log do robô (o bom, traduzido e com filtro)
├─ 5. Cartão da corrida
│    prévia fixa, modelo, opacidade, tamanho, o que mostrar,
│    exibição do lucro, posição (prontas + arrastar), tempo na tela,
│    modo de registro, vibração, horário silencioso, restaurar padrão
├─ 6. Permissões do aparelho
│    as 5 permissões + GPS, com estado OK/Pendente
└─ 7. Conta e aplicativo
     perfil (nome, cidade, plano), assinatura, servidor/conexão (estado real),
     atualizações, sair da conta
```

O que muda de lugar: bairros sai de página própria e entra no grupo do robô
(é regra de aceite); exibição de lucro fica só no Cartão; dias/mês editável
em Metas e em Custos lendo/gravando **o mesmo campo**; Perfil deixa de ser
rota separada e vira o grupo 7 (com sair da conta dentro).

### 4.3 O que sai, o que vira automático, o que fica

**Sai (apagar da tela e do código):**
- Busca decorativa (ou implementar busca real — decisão do Eliezer).
- Cartões rápidos duplicados da tela inicial.
- Cartão "Filtro de aceite do robô" decorativo e seletores de nota mínima
  que o motor não usa (ou implementar a nota mínima no motor — decisão).
- Campos inócuos de Critérios (distância máx. e valor mínimo da oferta —
  valem os do robô, mostrados como informação).
- Tela morta de overlay, sliders mortos de semáforo/robô, 28 campos legados.
- Página "Licença e conexão" como está (vira parte de Conta e aplicativo,
  com estado real do servidor).

**Vira automático / some da frente do motorista:**
- Dias/mês e horas/dia com padrão sensato e edição avançada recolhida.
- Velocidade média estimada (padrão 30 km/h) em "avançado" recolhido.
- Taxa da plataforma (padrão 0) em "avançado" recolhido.
- Limiares ocultos (extraordinária/péssima) passam a **aparecer** como
  informação nas faixas, editáveis só em avançado se o Eliezer quiser.

**Fica (com conserto):**
- Todos os campos que o motor realmente usa, com os bugs † corrigidos
  (salvar e reler de verdade), travas de valor nos robôs, confirmação ao
  excluir bairro, elétrico funcionando, metas aceitando "5.200,00".
- Prévia de classificação e prévia do cartão (são boas ideias).
- Dois robôs (curtas/longas) e regra por plataforma, que são o coração do
  aceite automático.

### 4.4 Plano de implementação em fases pequenas (testáveis no DEV)

Cada fase segue o fluxo combinado e pode ir ao DEV separadamente:

- **Fase 0 — Consertos invisíveis (sem mudar a tela):** corrigir a releitura
  dos 8 campos †, chave de plataforma, elétrico, parse de metas, travas de
  valor dos robôs. Risco baixo, benefício imediato: o que o motorista ajusta
  passa a valer.
- **Fase 1 — Limpeza:** apagar código morto (tela de overlay, sliders,
  legados), busca decorativa e cartões duplicados; atalhos levando direto à
  página certa. Sem mudar onde salva nada.
- **Fase 2 — Nova árvore:** reorganizar as páginas nos 7 grupos, um grupo por
  vez, reaproveitando os controles existentes e os mesmos campos salvos
  (sem migração de dados). Salvar automático com aviso em tudo.
- **Fase 3 — Conta e aplicativo + Perfil unificados**, estado real de
  servidor/licença, sair da conta dentro de Configurações.
- **Fase 4 — Refinos:** busca real (se aprovada), nota mínima de aceite no
  motor (se aprovada), avançado recolhido, textos de ajuda reescritos.

Em todas as fases: nenhuma chave/campo salvo muda de nome sem migração de
leitura; snapshot de backup continua legível; testes do motor e do painel
passando antes do commit.

---

## 5. Decisões para o Eliezer antes de implementar

1. **Busca**: implementar busca de verdade ou tirar o campo?
2. **Nota mínima para o robô aceitar** (ex.: só aceita Boa para cima):
   implementar no motor ou tirar os seletores da tela?
3. **Dois robôs** (curtas e longas) continuam, ou simplifica para um robô só
   com regra por plataforma opcional?
4. **Perfil dentro de Configurações** (grupo Conta e aplicativo) ou continua
   tela separada?
5. **Ordem das fases**: começar pelos consertos invisíveis (Fase 0) ou já
   pela nova árvore visual?
