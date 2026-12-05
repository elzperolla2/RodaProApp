# Robô novo, configurações separadas e abastecimento simples

Data: 2026-12-05
Status: proposta para aprovação

## 1. Intenção

O robô atual funciona, mas a auditoria encontrou problemas estruturais que explicam os
sintomas relatados (aceitar outra corrida com o robô em andamento, trava que não segura,
configurações misturadas e abastecimento burocrático).

Este desenho substitui o robô de aceite por um motor novo, com decisão rápida, confirmação
real do aceite, trava persistente e regras rígidas. Também separa Configurações em abas
independentes e transforma o abastecimento em um fluxo de um botão.

## 2. Objetivos

- Robô novo, sem a orquestração antiga, com um único dono de estado.
- Decidir rápido (sem espera fixa de 200/300/900 ms) e tocar uma única vez.
- Só travar e registrar depois de detectar a tela de confirmação do aceite.
- Tratar duas ofertas quase simultâneas sem aceitar duas.
- Trava persistente, sobrevivendo a reinício do serviço e do app.
- Regras rígidas e fail-closed para valor, R$/km, R$/h, embarque, nota, bairro e plataforma.
- Configurações em abas separadas, cada assunto no seu lugar.
- Abastecimento: total pago + preço do litro → litros calculados → um botão lança em Gastos.
- Auditoria e testes cobrindo os cenários de risco.

## 3. Não objetivos

- Não usar visão/ML/OCR por LLM no robô novo.
- Não mudar `applicationId`, `signingConfigs` ou a assinatura do app.
- Não trocar o parser de texto por outro modelo de leitura.
- Não mexer no painel ou no contrato `/api/v1` além do necessário para logs.
- Não publicar em produção sem aprovação.

## 4. Anti-objetivos

- Aceitar sem confirmação visual.
- Aceitar com a trava ativa.
- Dois toques de aceite na mesma janela.
- Falhar aberto quando o parser não entende a tela.
- Configuração que salva na UI mas volta ao padrão no próximo boot.
- Trava que some quando o serviço reinicia.

## 5. Descobertas da auditoria

1. **Controladores duplicados.** `RobotRuntimeController` é criado no container do app
   (`RodaNorteApp`), no `HomeViewModel` e no `AppSectionsViewModel` (inclusive nas factories).
   O serviço de acessibilidade usa o do container; a UI mostra e destrava outra instância.
   O estado da trava não é compartilhado.
2. **Trava só em memória.** Não há persistência. Reinício do serviço/app limpa o hard-lock.
3. **Aceite registrado antes da confirmação.** O serviço chama `beginRide` logo após o toque,
   antes de a plataforma confirmar. Se o toque falha ou outro motorista vence, a corrida pode
   ser contada como aceita.
4. **Sonda longa.** `PENDING_TIMEOUT_MS` de 150 s mantém estado pendente por muito tempo.
5. **Atrasos fixos.** `SETTLE_MS` 200 ms, `RETRY_MS` 300 ms e `MIN_INTERVAL_MS` 900 ms
   adicionam latência em toda oferta.
6. **Configuração não persistida.** `robotMinPassengerRating`, `robotBlockUnknownNeighborhood` e
   `robotRequireCompleteOfferData` aparecem na UI, mas `OverlayRobotConfigStore` não lê nem grava
   esses campos; voltam ao padrão.
7. **Configurações misturadas.** A página do robô junta estilo do cartão, plataformas, regras,
   captura e log. O menu tem apenas 4 categorias e muito conteúdo por categoria.
8. **Abastecimento verboso.** O formulário já calcula litros = total ÷ preço, mas tem muitos
   campos e nenhum botão único de confirmar e lançar em Gastos.

## 6. Abordagens consideradas

- **1. Motor novo + parser puro reaproveitado (escolhida).** O serviço vira adaptador; um
  `RobotEngine` novo concentra estado, decisão, toque, confirmação e trava. Reaproveita apenas
  as funções puras de leitura/avaliação que já têm testes.
- **2. Motor novo + parser/visão novos do zero.** Mais caro, mais lento e mais falso positivo;
  contraria o requisito de zero delay.
- **3. Motor novo + visão como fallback.** Mais robusto para telas sem texto, porém adiciona
  latência e complexidade; só se houver muitos casos sem texto legível.

A escolha foi a 1: mantém a qualidade do parser/gates e troca o que está errado — orquestração,
trava, confirmação e organização.

## 7. Arquitetura do robô novo

### 7.1 Componentes

| Componente | Papel |
|---|---|
| `RobotEngine` | Dono único do estado e do fluxo; instância única no `AppContainer` |
| `RobotState` | Estados: `Idle`, `Candidate`, `Evaluating`, `Tapping`, `AwaitingConfirmation`, `Locked`, `StaleLock` |
| `RobotEvent` | `ScreenSnapshot`, `TapResult`, `ConfirmationSeen`, `AcceptFailed`, `Timeout`, `UnlockRequested`, `ConfigChanged` |
| `RobotDecisionPolicy` | Função pura: oferta + config → `Accept`, `Reject(reason)` ou `Manual(reason)` |
| `RobotConfirmationDetector` | Detecta âncoras de pós-aceite e de falha na tela |
| `RobotLockStore` | Trava persistida em DataStore |
| `RobotAuditLog` | Ring buffer de eventos e motivos, exibido na aba Robô |
| `RodaNorteAccessibilityService` | Apenas adaptador: recebe eventos, coleta textos e entrega ao engine |
| `RideTextAndRouteParser` | Reaproveitado como leitura pura |
| `RideEvaluationEngine` | Reaproveitado como cálculo puro |

### 7.2 Fluxo

1. Evento de pacote monitorado chega ao adaptador.
2. Engine ignora se `Locked`, `StaleLock` ou se já existe aceite em voo.
3. Debounce curto de 30–50 ms para o primeiro snapshot completo.
4. Parser + avaliação pura calculam oferta, R$/km, R$/h, custo, bairro e score.
5. `RobotDecisionPolicy` aplica as regras rígidas. Qualquer dado obrigatório ausente → `Reject`.
6. Se `Accept`: marca `inFlight`, fecha overlay, valida pacote ativo e toca uma única vez.
7. `AwaitingConfirmation`: observa a tela por até 4 s.
8. Confirmação detectada → persiste a trava, registra a corrida e mostra o banner.
9. Falha/expiração → não trava, registra “não confirmado” e libera `inFlight`.
10. Com trava ativa, nenhum aceite automático; só destrava por ação explícita do motorista.

### 7.3 Duas ofertas quase juntas

- Um único `inFlight` global e um `candidateQueue` de tamanho 1.
- A primeira oferta completa vira candidata; a segunda, se chegar durante decisão/confirmação,
  fica na fila e **não** é tocada.
- Se a primeira vencer, a fila é descartada (robô travado).
- Se a primeira falhar, a segunda é reavaliada na tela atual.
- Nunca dois toques na mesma janela; nunca aceitar a segunda com a primeira em confirmação.

### 7.4 Zero delay

- Sem `SETTLE_MS`/`RETRY_MS`/`MIN_INTERVAL_MS` fixos no caminho feliz.
- Primeiro snapshot completo decide; debounce 30–50 ms.
- Configuração e lista de pacotes em cache; sem I/O no caminho de decisão.
- Confirmação por mudança de tela em até 4 s; sem sonda de 150 s.
- Dedupe por assinatura/pacote, mas com janela curta e sem bloquear ofertas diferentes.

### 7.5 Regras rígidas (fail-closed)

Aceitar somente se **todas** forem verdadeiras:

- pacote pertence a uma plataforma ativa do `PlatformCatalog`;
- plataforma monitorada e em modo `AUTO`;
- valor dentro do mínimo/máximo da plataforma, quando definidos;
- `fareBrl >= robotMinFareBrl`;
- `pickupDistanceKm <= robotMaxPickupKm`;
- R$/km calculado `>= robotMinPerKmBrl`;
- R$/h calculado `>= robotMinPerHourBrl`;
- nota do passageiro `>= robotMinPassengerRating` quando a nota existir;
- bairro de destino não é `RUIM` quando `robotBlockBadNeighborhood`;
- bairro desconhecido bloqueia quando `robotBlockUnknownNeighborhood`;
- dados completos quando `robotRequireCompleteOfferData`;
- `autoAcceptEnabled` ligado;
- nenhuma trava ativa e nenhum aceite em voo.

Qualquer exceção/erro de leitura → `Manual`/`Reject`, nunca aceite.

### 7.6 Confirmação de vitória

Âncoras positivas (na mesma plataforma, após o toque):

- “corrida aceita”, “a caminho do passageiro”, “aguardando passageiro”,
  “cheguei ao local”, “iniciar viagem”, “viagem em andamento”.

Âncoras de falha:

- “outro motorista aceitou”, “corrida indisponível”, “não foi possível aceitar”,
  “corrida não está mais disponível”, ou o card de oferta continuar na tela após o timeout.

Sem confirmação positiva → não trava, não registra aceite, registra `ACEITE_NAO_CONFIRMADO`.

### 7.7 Trava persistente

- `RobotLockStore` grava: `locked`, `platformId`, `platformName`, `fareBrl`, `origin`,
  `destination`, `lockedAt`, `reason`, `schemaVersion`.
- Na inicialização, o engine carrega a trava antes de processar qualquer oferta.
- Trava só sai por `forceUnlock` explícito (bolha vermelha ou aba Robô).
- Trava com mais de 90 min vira `StaleLock`: continua bloqueando e exige confirmação manual
  para destravar; não libera sozinha.

## 8. Configurações em abas

Menu superior com 6 abas independentes; cada aba é uma `LazyColumn` de cartões, sem misturar
assuntos:

1. **Semáforo** — critérios de R$/km, R$/h, nota, cores e modo de exibição.
2. **Robô** — liga/desliga, plataformas AUTO/MANUAL, regras rígidas, limites numéricos,
   status da trava e log de auditoria.
3. **Overlay** — estilo do cartão, escala, posição, opacidade, duração e campos visíveis.
4. **Combustível** — preço de referência, tipo (gasolina/etanol/EV) e atalho de abastecimento.
5. **Veículo & Custos** — custo fixo, manutenção, inclusão de combustível no cálculo.
6. **Sistema** — servidor HTTPS, permissões, captura ADM e backup.

Padrões visuais:

- Sliders para faixas (R$/km, R$/h, nota) com valor numérico editável, como na referência.
- Botões grandes de salvar por aba, com confirmação visual.
- Nenhuma configuração do robô fica escondida em outra aba.

## 9. Abastecimento simples

Cartão “Abastecimento rápido” na Home e em Financeiro → Gastos:

- Campos principais: **Total pago (R$)** e **Preço do litro (R$)**.
- Tipo: gasolina, etanol, diesel, GNV ou recarga EV (chips).
- Opcionais: posto e odômetro.
- Cálculo ao vivo: `litros = total pago ÷ preço do litro`; exibe “X L • R$ Y/L”.
- Botão único: **Confirmar e lançar em Gastos**.
- O abastecimento é o próprio lançamento de gasto; não cria despesa duplicada.
- Sem campos extras obrigatórios; validação apenas de total > 0 e preço > 0.

## 10. Remoção do robô antigo

Remover:

- a lógica de decisão/aceite dentro de `RodaNorteAccessibilityService` (o serviço continua
  existindo como adaptador de acessibilidade);
- as múltiplas instâncias de `RobotRuntimeController`;
- `beginRide` antes da confirmação;
- a sonda de 150 s e os atrasos fixos do caminho feliz;
- os campos de configuração duplicados na UI antiga.

Manter:

- `RideTextAndRouteParser` e `RideEvaluationEngine` como funções puras;
- overlay e estilos;
- captura de prints e integração ADM;
- contrato do painel.

## 11. Testes e evidência

Testes JVM novos:

- política: cada regra aprova/rejeita, incluindo dados incompletos;
- máquina de estados: oferta válida → toque → confirmação → travado;
- toque falha → não trava e registra falha;
- duas ofertas em 100 ms → um único toque;
- segunda oferta durante confirmação → não toca;
- reinício → trava persiste;
- configuração: todos os campos salvam e voltam iguais;
- abastecimento: total/preço → litros e lançamento.

Teste manual no emulador:

- oferta boa, oferta ruim, duas quase juntas, toque falho e confirmação;
- reinício do serviço com trava ativa;
- abas de configuração e abastecimento.

## 12. Rollout

- `versionCode` novo (241 ou maior), `versionName` novo (2.7.0).
- `autoAcceptEnabled` continua desligado por padrão.
- Publicar APK de teste no painel e validar no emulador antes do 5G.
- Commits pequenos: engine, serviço adaptador, configurações, abastecimento, testes.

## 13. Decisões deixadas ao construtor

- Tempo exato do debounce (30–50 ms) e do timeout de confirmação (3–4 s).
- Lista final de âncoras por plataforma (Uber, 99, inDrive, RápidoCar).
- Ordem visual das abas e nomes finais.
- Se a trava com mais de 90 min exige confirmação em diálogo ou apenas o botão vermelho.

## 14. Critérios de aceite

- Nenhum aceite sem confirmação positiva.
- Nenhum aceite com trava ativa.
- Duas ofertas quase juntas → no máximo um toque.
- Trava sobrevive a reinício.
- Todas as regras configuradas persistem após reinício.
- Configurações separadas em 6 abas, sem mistura.
- Abastecimento em um botão, com litros calculados e gasto lançado.
- `.\gradlew.bat test` e `:app:assembleDebug` passam; evidência registrada.
