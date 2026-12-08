# RodaPro × RodaNorte — mapa dos cálculos

Documento de análise comportamental do app consolidado `com.rodapro.app` (2.6.11 / 75),
feito por engenharia reversa do APK. O objetivo é igualar o **sistema de cálculo** e a
**experiência de decisão**, sem copiar código proprietário: tudo aqui foi reescrito de
forma independente no RodaNorte.

## Como ler

- **RodaPro**: comportamento observado nas classes decompiladas (`ui.AvaliacaoLogica`,
  `util.Prefs`, `util.ReferenciaLucro`, `util.CustoKmRepositorio`, `ui.MetasLogica`,
  `ui.CustosLogica`, `ui.RitmoLogica`, `overlay.OverlayManager`, etc.).
- **RodaNorte**: o que já existe hoje no nosso código.
- **Status**: `ok` (equivalente), `parcial`, `falta`.
- Prioridade: **P0** (decisão de oferta), **P1** (rentabilidade do dia/mês), **P2**
  (conforto/operação).

## 1. Fórmulas básicas

| Conta | Fórmula | RodaPro | RodaNorte | Status |
|---|---|---|---|---|
| R$/km | `valor / km` | Sim | `RideEvaluationEngine` | ok |
| R$/h | `valor / (minutos / 60)` | Sim | `RideEvaluationEngine` | ok |
| R$/min | `valor / minutos` | Sim | `RideEvaluationEngine` + opção no card | ok |
| Valor líquido | `valor - custos` | Sim | `RideEvaluationEngine` | ok |
| Margem | `lucro / valor` | Sim | `RideEvaluationEngine` | ok |

No RodaPro o cartão mostra R$/km, R$/h, lucro e, opcionalmente, R$/min. No RodaNorte
os três primeiros já aparecem; R$/min é opcional desde a configuração do overlay.

**Tempo total (base do R$/h):** desde a versão 298, o tempo usado na avaliação é
**sempre estimado pela distância**: `minutos = ceil(distância total ÷ velocidade
média)`. A velocidade padrão é **30 km/h** e fica em *Custos e Avaliação →
Critérios → Tempo estimado*; o tempo que o card da plataforma mostra não entra na
conta. Assim o R$/h é comparável entre todas as plataformas e não depende de API
externa (Google/OSRM). Ofertas sem distância caem no tempo do card. O card e a
notificação mostram o tempo estimado com `~` (ex.: `~21 min`).

O parser ainda normaliza o tempo bruto gravado (soma embarque + viagem quando o
card mostra as duas pernas; estima o embarque quando mostra só uma), para o
histórico ficar coerente.

O card e a notificação mostram **R$/km e R$/h brutos** (valor ÷ distância/tempo),
igual à conta que o motorista faz na plataforma. O campo **Lucro** é líquido
(desconta combustível, desgaste e custo fixo) e é o valor usado na nota, nas
travas e nos filtros do robô.

## 2. Modos de avaliação

O RodaPro tem cinco modos (`Prefs.getCriterioModo()`):

| Modo | Regra | Observação |
|---|---|---|
| `manual` | Compara com R$/km e R$/h fixos (`criterio_rkm`, `criterio_rh`). Vale a pior nota. | É o padrão de fábrica: 2,00/km e 50,00/h. |
| `auto` | Uber/99: média dos **últimos 7 dias**. Demais apps: referência fixa 2,00/km e 50,00/h. | A média é do R$/km; a legenda fala só em R$/km. |
| `cl` | Curta/longa: referências separadas; corridas intermediárias são interpoladas. | Padrão 2,50/60 na curta e 1,80/50 na longa. |
| `ci` | "Corridas Inteligentes": só R$/km contra o mínimo definido nas metas. | Se não houver mínimo, cai no automático. |
| `lt` | Lucro: calcula a referência a partir do custo por km e da margem desejada. | Margem padrão 30%. |

### Nota

- `100%` da referência ou mais = **Boa**.
- `85%` a `99%` = **Média**.
- Abaixo de `85%` = **Ruim**.
- Quando há duas referências (R$/km e R$/h), vale a **pior**.
- Acima de `125%` o RodaNorte mostra **Ótima**; o RodaPro trata como "Boa" na régua
  principal, mas usa cores/destaques de "ótima" no cartão.

### Nota no RodaNorte (APK 274)

A nota do card e da lista segue apenas o critério escolhido (automático, manual,
curta/longa, lucro etc.). Bairro de risco e embarque acima do limite continuam
como alerta e como gate do robô, mas não rebaixam a nota — o RodaPro também não
muda a nota pelo bairro/embarque. Isso corrigiu o caso R$ 24,22 / 10,3 km /
19 min, que aparecia como **Média** e agora aparece **Boa**, com o robô ainda
bloqueando o aceite pelo embarque de 2,9 km.

### O que já temos

- `AUTOMATIC`, `PER_KM`, `PER_HOUR`, `NET_PROFIT`, `MINIMUM_PER_KM` e
  `PROFIT_REFERENCE`.
- Automático com média de **7 dias** para Uber/99 e piso fixo 2,00/50 para os
  demais; régua **90/70** no automático.
- Referência curta/longa com interpolação e faixas configuráveis (5/15 km por padrão).
- Margem desejada configurável (30% por padrão).
- Pior nota entre R$/km e R$/h nos modos que usam duas referências.

### O que falta

- [ ] Tela dedicada "Como avaliar cada corrida" com exemplos e validação de faixas.
- [ ] Modo "ponto zero" e metas inteligentes (ver seção 5).
- [ ] Comparar automaticamente por plataforma além de Uber/99 (ex.: 99 Food).

## 3. Referência curta/longa

RodaPro (`Prefs`):

```
cl_km_max_curta = 5       cl_km_min_longa = 15
cl_rkm_curta    = 2,50    cl_rh_curta    = 60
cl_rkm_longa    = 1,80    cl_rh_longa    = 50
```

Interpolação (`AvaliacaoLogica.referenciaCurtaLonga`):

```
se km <= curta_max: usa (rkm_curta, rh_curta)
se km >= longa_min: usa (rkm_longa, rh_longa)
senão: t = (km - curta_max) / (longa_min - curta_max)
       rkm = rkm_curta + (rkm_longa - rkm_curta) * t
       rh  = rh_curta  + (rh_longa  - rh_curta)  * t
```

No RodaNorte isso está em `SmartRideAdvisor.referenceFor`, com os mesmos limites e
interpolação. Os valores de referência podem ser fixos (campos novos) ou calculados
pela média das últimas 30 corridas quando o campo fica em branco.

## 4. Custo por km e lucro real

RodaPro separa quatro componentes (`CustoDetalhado`):

| Componente | Como o RodaPro calcula | RodaNorte |
|---|---|---|
| Combustível/energia | `preço do litro/kWh ÷ autonomia (km/L ou km/kWh)` | `FinancialEngine.calculateVehicleIndicators` |
| Manutenção | custo mensal de manutenção ÷ km rodados no mês | idem, por km |
| Pneus | custo anual ÷ 12 ÷ km/mês | idem |
| Depreciação | R$/km informado | idem |
| Fixos | (financiamento + seguro/12 + IPVA/12) ÷ km/mês | idem, com custo fixo diário |

O RodaPro chama de **operacional** a soma combustível + manutenção (sem fixos) e de
**completo** a soma com fixos. Na hora de aceitar/recusar, o RodaPro usa só
combustível + manutenção, para não recusar corrida boa em mês de pouco movimento.
No RodaNorte o robô já usa os mesmos componentes configuráveis (`includeFuelCost`,
`includeMaintenanceCost`, `includeFixedCost`), com fixos desligados por padrão.

### Custo fixo no resumo do dia

O custo fixo é diário, mas não entra inteiro no primeiro minuto do turno. O
resumo reconhece por **competência de tempo trabalhado**:

```
custoFixoDoDia × min(1, horasTrabalhadas / horasPlanejadasDia)
```

- pausas não contam; jornada em andamento conta até agora;
- duas jornadas no mesmo dia nunca cobram o dia duas vezes;
- dias com corrida registrada mas **sem jornada** mantêm o custo diário cheio —
  sem base de tempo confiável, não há o que ratear.

Sem isso, duas corridas no início do turno apareciam com “Líquido real”
negativo: o dia inteiro (ex.: R$ 26,15) era debitado antes de o motorista ter
trabalhado o equivalente.

### Referência de lucro (`ReferenciaLucro`)

```
margem = min(margem_desejada / 100, 0,90)
se custo_por_km > 0 e amostra suficiente:
    rkm_referencia = custo_por_km / (1 - margem)
    rh_referencia  = custo_por_km * velocidade_media / (1 - margem)
senão: usa os critérios manuais (R$/km e R$/h)
```

Isso é o modo `lt` ("Lucro da Corrida"). No RodaNorte agora existe
`PROFIT_REFERENCE` ("Lucro por referência"), que usa o custo por km e a margem
para gerar as duas referências. O modo `NET_PROFIT` continua sendo a margem
direta, para comparação.

## 5. Metas

RodaPro (`MetasLogica`, `Metas`):

| Tipo | Ideia | Fórmula observada/comportamento |
|---|---|---|
| `PONTO_ZERO` | Cobrir os custos do dia + reserva | gastos do dia + reserva de fixos/manutenção |
| `LUCRO_PCT` | Sober uma parte do que ganha | valor bruto = custos ÷ (1 - lucro%) |
| `RENDA_ALVO` | Quanto quer tirar por dia | custos do dia + renda desejada |
| `SALARIO_MIN` | Salário mínimo | salário ÷ dias trabalhados no mês + custos do dia |
| `POR_HORA` | Quanto quer por hora | horas trabalhadas × valor/hora + custos |

Configurações relacionadas:

- Dias de trabalho por semana (1 a 7; padrão 5 quando não definido).
- Km por mês (1 a 30.000; aviso acima de 10.000).
- Meta diária (até 10.000) e mínimo por km (até 50).
- Meta inteligente ligada/desligada e tipo escolhido.
- Cobertura de custos fixos do dia e do mês (percentual, falta, km necessário,
  projeção de fim de mês).

RodaNorte já tem meta diária, meta mensal, dias úteis, carryover e cobertura de
custos fixos (`MonthlyGoalAndProjectionEngine`, `FinancialEngine`). Falta a camada
de **metas inteligentes com os cinco tipos** e a tela de "meu ritmo" (dias/semana e
km/mês). **P1**.

## 6. Resultado do dia e do mês

RodaPro (`ResultadoDia`, `CoberturaDia`, `CoberturaMes`, `StatusDia`):

- Ganho bruto, lucro, lucro real, gastos totais.
- Provisão de fixos e de manutenção.
- Gasolina, outros custos, km rodados, km de corridas.
- KM inicial/final, fonte do KM (odômetro ou GPS), horas trabalhadas, pausa.
- Meta efetiva, % da meta, R$/km bruto, custo por km, custo real e de referência.
- Cobertura dos fixos: total do mês, margem, % coberto, falta, km necessário para
  100% e projeção de fim do mês.
- Status do dia: aberto, pausado, fechado; ganho hoje, R$/km e R$/h do dia,
  km vazio, alerta de meta em risco/batida.

RodaNorte já calcula boa parte disso em `PerformanceCalendarEngine` e
`FinancialEngine`; a diferença é a **apresentação consolidada** e os alertas de meta.
**P1**.

## 7. Abastecimento, revisões e KM

| Recurso | RodaPro | RodaNorte |
|---|---|---|
| Consumo automático | média dos últimos abastecimentos, com bootstrap manual | `FinancialEngine` usa abastecimentos + perfil |
| Preço do combustível | automático ou manual | idem |
| Revisões | óleo, pneus, freios; alerta por km/data | tela de manutenção existe; notificações ainda não |
| Correção de KM | tela "Corrigir KM de um dia" | existe ajuste por jornada/odômetro |
| KM por GPS | trajeto real, km vazio | `LiveJourneyGpsTracker` |
| Notificação de abastecimento | após N dias (padrão 4) | falta |
| Notificação de manutenção | limiar % (padrão 80%) | falta |

**Pausa/retomada do GPS:** pausar a jornada encerra o rastreamento (o km para,
como esperado). Ao retomar, a **primeira posição atual vira a nova âncora** — o
trecho rodado durante a pausa não entra — e a contagem continua dali. Saltos
maiores que o limite plausível (túnel, pausa longa, drift) também reancoram em
vez de manter o ponto antigo e congelar o km para sempre.

## 8. Notificações

RodaPro:

- Uma notificação por oferta, mas **substituindo a anterior** (não empilha).
- Canais separados: manutenção, agendamento, combustível, operacional, onboarding,
  novidades.
- Silêncio configurável entre 22h e 7h.
- Notificações de meta batida, meta em risco, dia sem corridas, revisão próxima,
  abastecimento atrasado, acesso expirado, novidades e onboarding.
- Cartão expandido com valor, R$/km, R$/h, avaliação, embarque/destino e botões
  "Ver embarque"/"Ver destino".

RodaNorte já tem:

- `RideOfferNotifier` com **ID fixo** e layout próprio (última oferta apenas).
- Card de oferta em **heads-up** (canal de importância alta) com valor, R$/km,
  R$/h, lucro, distância/tempo, rota e atalhos de mapa.
- Serviços em segundo plano com **uma única notificação** compartilhada e
  silenciosa (`ServiceStatusNotifier`); os avisos do painel não geram mais
  notificação de sistema (ficam só na central do app).
- Notificação de atualização.

Falta: categorias por tipo e notificações de meta/manutenção/abastecimento. O
silêncio 22h–7h já existe para a notificação de oferta (configurável em
Overlay & Semáforo). **P1/P2**.

## 9. Overlay / cartão

RodaPro (`AparenciaLogica`, `Prefs`):

- Estilos: vertical, compacto, flutuante, mini, torre.
- Posições: topo esquerdo/centro/direito, lado esquerdo/direito.
- Tempo: 5, 10, 15, 20, 30, 45, 60 s (padrão 15).
- Fundo: 40, 60, 80, 90, 100% (padrão 90).
- Letra: pequena, média, grande.
- Mostrar/ocultar R$/km, R$/h, lucro e R$/min.
- Lucro em percentual ou reais.
- Vibrar (padrão ligado).
- Um cartão por app ou vários cartões (multi-overlay).
- Bolha flutuante: 48/56/68 dp, opacidade 100/75/45%, arrastável.

RodaNorte já tem:

- Seis estilos, posição X/Y, opacidade, escala, tempo, modo de registro, logo.
- Agora: R$/km, R$/h, lucro, R$/min, vibração e lucro em %/R$ configuráveis.
- Bolha flutuante.

Falta: fonte pequena/média/grande, multi-overlay, um cartão por app, posições
laterais fixas e "voltar ao lugar padrão" da bolha. **P2**.

## 10. Robô e decisão

O RodaPro avalia a oferta e mostra o cartão; o aceite automático é uma decisão
separada. No RodaNorte o robô é mais conservador:

- Exige mínimo absoluto de R$/km, R$/h, valor, embarque, nota e bairro.
- Hard-lock imediato ao toque em Aceitar e ao iniciar o app.
- Auto-aceite desligado por padrão. Ao destravar (fim da corrida ou botão
  Destravar), o bot **volta ligado** já monitorando a próxima oferta.
- No Maps: espera 5 s, aceita se estiver dentro das regras; senão recusa e volta ao
  Maps sem diálogo.
- "Mostrar só corridas boas" filtra RUIM/CATASTROFE do card, mas mantém o registro.

O RodaPro não tem esse hard-lock; o RodaNorte é intencionalmente mais seguro.

## 11. Rotas e mapas

- RodaPro usa Google Maps/rotas do sistema para o cartão e o "robô engatilhado"
  (decidir se a próxima oferta está no caminho).
- RodaNorte tem `painel/geo` com **OSRM próprio** (OpenStreetMap) e cache no SQLite.
- O app agora tenta primeiro `POST /api/v1/geo/address-route` no painel (2 s de
  timeout), que geocodifica e calcula a rota com cache/OSRM local; se falhar, cai
  nas APIs públicas Nominatim/Photon/OSRM.
- Para latência praticamente zero: rode `painel/geo` (`docker compose up -d geocoder rotas`).
  O serviço `geocoder` é um Nominatim local com o extrato Norte do Brasil; o primeiro
  start importa e os próximos usam o volume. Configure `GEO_PREFER_LOCAL=1`,
  `GEO_NOMINATIM_URL=http://localhost:8080` e `GEO_OSRM_URL=http://localhost:5000`.
- Photon é alternativa, mas o menor dump público é o do planeta (63 GB comprimido),
  então Nominatim local é o caminho viável para Ji-Paraná/Rondônia.
- O app também guarda cache de rota em memória: a mesma combinação de endereços não
  consulta o painel de novo na mesma sessão.

## 12. Outros recursos do RodaPro (não são cálculo, mas afetam a operação)

- Áreas de risco e alerta no mapa.
- Câmera do carro (gravação).
- Funil de eventos e relatórios.
- Mural, avisos, assinatura/plano, suporte por WhatsApp.
- Onboarding em tela cheia e checklist de primeiros passos.
- Múltiplos aplicativos monitorados e cartões simultâneos.

## 13. Backlog sugerido

### P0 — decisão da oferta

- [x] Notificação única da última oferta no formato do RodaPro.
- [x] Voltar ao Maps sem o diálogo "Sair da navegação?".
- [x] Mostrar/ocultar R$/km, R$/h, lucro e R$/min; vibrar.
- [x] Rota por endereço via painel/OSRM com fallback público.
- [x] Critério "Mínimo por km" e referências curta/longa configuráveis.

### P1 — rentabilidade

- [x] Média de 7 dias para Uber/99 e referência fixa 2,00/50 para os demais.
- [x] Modo Lucro com `ReferenciaLucro` (custo ÷ (1 - margem)).
- [ ] Metas inteligentes (5 tipos) e tela "Meu ritmo".
- [ ] Resultado do dia/mês consolidado e cobertura de fixos.
- [x] Silêncio de notificação de oferta 22h–7h.
- [ ] Notificações de meta, manutenção e abastecimento.

### P2 — operação

- [ ] Fonte pequena/média/grande no overlay.
- [ ] Multi-overlay e um cartão por app.
- [ ] Posições laterais e restaurar bolha.
- [ ] Categorias de notificação e central de avisos.
- [ ] Relatórios/exportação e funil.

## 14. Evidências

- APK: `tools/rea-targets/rodapro/base.apk` (ignorado pelo Git).
- Fontes decompilados: `tools/rea-targets/rodapro/jadx/sources/com/rodapro/app`.
- Evidência REA: `tools/rea-targets/rodapro/evidence-package.json`.
- Achados anteriores: `docs/ENGENHARIA-REVERSA.md` e
  `docs/RELATORIO-AUDITORIA-2026-12-05.md`.

Nenhum código do RodaPro foi copiado. As fórmulas acima foram reimplementadas a
partir do comportamento observado e dos nomes/limites documentados.
