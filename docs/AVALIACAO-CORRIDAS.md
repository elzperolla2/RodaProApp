# Avaliação de Corridas — motor único, custos e critérios

Este documento descreve o motor de avaliação de ofertas do RodaNorte depois da
correção que unificou custos, classificação e apresentação.

## 1. Onde fica cada coisa

| Assunto | Arquivo |
|---|---|
| Motor, nota 0–100, travas e motivo | `app/app/src/main/java/com/example/domain/rides/RideEvaluationEngine.kt` |
| Configuração persistida | `app/app/src/main/java/com/example/data/local/OverlayRobotConfigStore.kt` |
| Custos do veículo e custo fixo/hora | `app/app/src/main/java/com/example/domain/financial/FinancialEngine.kt` |
| Leitura da oferta | `app/app/src/main/java/com/example/domain/rides/RideTextAndRouteParser.kt` |
| Robô/overlay/notificação | `service/RodaNorteAccessibilityService.kt`, `service/RodaNorteOverlayService.kt`, `service/RideOfferNotifier.kt` |
| Histórico e lista de Corridas | `data/repository/DriverOperationsRepository.kt`, `ui/sections/RidesCompactUi.kt` |
| Central de custos/avaliação | `ui/sections/SettingsCostsAndEvaluationPage.kt` |
| Filtros do robô | `ui/sections/SettingsScreen.kt` |

Não existe um segundo motor. A lista de Corridas, o card, a notificação, o
robô e a prévia usam o mesmo `RideEvaluationEngine`.

## 2. Fórmulas

```
distância_total = distância_embarque + distância_viagem
valor_bruto_por_km = valor_bruto / distância_total

taxa_plataforma = valor_bruto * platformFeePercent / 100   (padrão 0)
valor_líquido_plataforma = valor_bruto - taxa_plataforma

combustível = distância_total / consumo_km_por_litro * preço_do_litro

custos_variáveis = distância_total *
    (manutenção_por_km + pneus_desgaste_depreciação_por_km + outros_por_km)

custo_fixo_por_hora = custos_fixos_mensais / (dias_trabalhados * horas_por_dia)
custo_fixo_da_corrida = custo_fixo_por_hora * (tempo_total_min / 60)

lucro_estimado = valor_bruto - taxa_plataforma
                 - combustível - custos_variáveis - custo_fixo_da_corrida

lucro_por_km = lucro_estimado / distância_total
lucro_por_hora = lucro_estimado / (tempo_total_min / 60)
margem_% = lucro_estimado / valor_bruto * 100
```

O valor bruto lido no card é tratado como repasse do motorista. Por isso a taxa
da plataforma começa em **0%**; preencher só faz sentido quando o valor exibido
ainda não é o repasse. Assim nenhuma taxa é descontada duas vezes.

## 3. Pontuação 0–100

| Critério | Pontos | Como é medido |
|---|---:|---|
| Rentabilidade por km | 25 | `lucro_por_km / (valor_extraordinário_por_km - custo_por_km)` |
| Ganho por hora | 20 | `lucro_por_hora / (meta_hora * 1,4)` |
| Lucro líquido estimado | 20 | `lucro_estimado / (lucro_mínimo_corrida * 2)` |
| Distância e tempo de embarque | 15 | 7,5 para distância + 7,5 para tempo |
| Tempo total da corrida | 10 | 10 pontos até 20 min; zero a partir de 90 min |
| Margem de lucro | 10 | `margem / margem_desejada` |

Cada componente é limitado ao peso máximo. A soma é limitada a 100.

## 4. Seis categorias

| Faixa de valor bruto por km | Classificação máxima |
|---|---|
| abaixo de R$ 1,30 | PÉSSIMA |
| R$ 1,30 a R$ 2,19 | RUIM |
| R$ 2,20 a R$ 2,49 | MÉDIA |
| R$ 2,50 a R$ 2,99 | BOA |
| R$ 3,00 a R$ 3,49 | EXCELENTE |
| R$ 3,50 ou mais | EXTRAORDINÁRIA |

A nota 0–100 também vira conceito:

- 92–100: EXTRAORDINÁRIA
- 82–91: EXCELENTE
- 67–81: BOA
- 48–66: MÉDIA
- 25–47: RUIM
- 0–24: PÉSSIMA

O resultado final é o **pior** entre a nota, a faixa de valor bruto e as travas
abaixo:

1. **Prejuízo nunca é BOA ou superior.** Se o lucro estimado for menor ou igual
   a zero, a classificação máxima é RUIM. Essa trava não pode ser desligada.
2. **Lucro abaixo do mínimo por corrida** rebaixa para MÉDIA.
3. **Embarque acima do limite** rebaixa para MÉDIA; acima de 1,5× o limite
   rebaixa para RUIM. O tempo de embarque usa a mesma regra.
4. **Bairro de destino RUIM** rebaixa para MÉDIA.
5. **Dados incompletos** (sem distância ou sem tempo) rebaixam para MÉDIA e a
   avaliação aparece como incompleta. Tempo estimado pela distância a 30 km/h
   aparece como estimado.
6. **EXTRAORDINÁRIA é rigorosa:** exige nota ≥ 92, valor bruto ≥ R$ 3,50/km,
   lucro positivo, margem alta e embarque dentro do limite.

Exemplos verificados em teste:

| Valor bruto por km | Resultado |
|---:|---|
| R$ 1,37 | RUIM |
| R$ 1,67 | RUIM |
| R$ 1,87 | RUIM |
| R$ 2,05 | RUIM (no máximo MÉDIA) |
| R$ 2,36 | MÉDIA |
| R$ 2,80 | BOA |
| R$ 3,50 | EXTRAORDINÁRIA |

## 5. Central de configuração

Ajustes (7 grupos, 457) → **Meu carro e custos** e **Avaliação de corridas** (sem abas, autosave):

### Custos
- Preço da gasolina ou energia.
- Consumo médio (km/L ou km/kWh).
- Manutenção por km.
- Pneus, desgaste e depreciação por km.
- Outros custos variáveis por km.
- Custos fixos mensais.
- Dias trabalhados/mês e horas/dia.
- Dados do veículo.
- Resumo do custo variável, combustível, custo fixo/hora e custo total estimado
  por km.

### Critérios
- Faixas mínima, boa, ideal e extraordinária por km.
- Ganho mínimo por hora.
- Lucro mínimo por corrida.
- Tempo e distância máxima de embarque.
- Margem desejada.
- Valor mínimo da oferta.
- Taxa da plataforma (padrão 0).

### Preferências
- Ativar/desativar combustível, manutenção e custos fixos.
- Rebaixar embarque acima do limite.
- Exibição do lucro (percentual ou líquido).
- Prévia de classificação.
- Restaurar critérios e preferências.
- Salvamento automático com validação (sem botão Salvar).

## 6. Metas do robô (aceite)

Ajustes → **Robô de aceitação** (robôs, plataformas, bairros e log no mesmo grupo):

- Perfis: cada robô tem cartão próprio (robots[0] = Corridas Curtas,
  robots[1] = Corridas Longas); tocar no cartão abre o ajuste daquele robô e o
  interruptor do cartão ativa ou desativa o robô.
- Cada meta com slider: R$/km mínimo, lucro/hora mínimo,
  embarque máximo (km e minutos), lucro mínimo por corrida e nota mínima do
  passageiro.
- Classificação mínima para aceite: MÉDIA, BOA, ÓTIMA ou EXTRAORDINÁRIA.
- Bloco de segurança: bloquear bairros RUIM, bloquear bairro não mapeado e
  exigir distância e tempo completos.
- Regras por plataforma: Uber, 99, RápidoCar, Urbano Norte, Urban66, La Move,
  inDrive e demais cadastradas.
- **Salvar Configurações** só fica clicável quando há alterações pendentes.

Os limites próprios do robô (`useCustomFilters` e `custom*`) deixaram de ser
editáveis nesta tela: o robô usa as metas do perfil e, quando existe regra ativa
da plataforma, ela substitui essas metas só naquela plataforma.

A classificação financeira continua sendo feita pela central. Os filtros do
robô são uma camada de aceite: podem ser mais rígidos sem alterar a nota
exibida. Quando um filtro por plataforma está ativo, ele substitui os limites
do robô apenas para aquela plataforma.

## 7. Apresentação na tela de Corridas

A linha compacta mostra plataforma, valor, R$/km, classificação e nota. Ao
expandir, mostra embarque, viagem, total, lucro líquido, lucro/hora, pontuação,
classificação e o motivo.

### 7.1 Card da oferta: overlay + notificação

A mesma oferta aparece em dois lugares, com o mesmo conteúdo (valor, R$/km,
R$/h, lucro, distância/tempo, rota e atalhos de mapa):

- **Overlay** (`RodaNorteOverlayService`), desenhado sobre a plataforma.
- **Notificação-card** (`RideOfferNotifier`), ID fixo 4700: a oferta nova
  substitui a anterior em vez de empilhar e o canal é de importância alta, então
  ela aparece como heads-up mesmo com a tela bloqueada.

Os dois são independentes de propósito: algumas plataformas escondem overlays
(`HIDE_OVERLAY_WINDOWS`) e o Android pode recusar o serviço em primeiro plano.
Quando o card não chega à tela, o app registra **`CARD_FALHOU`** com o motivo
real (permissão de sobreposição, FGS recusado, plataforma ocultando o card) e
diz também se a notificação pôde ser publicada (permissão negada, app ou canal
desativado). A notificação-card é o **registro da última oferta**: fica na
barra até a próxima oferta substituí-la ou até o motorista dispensá-la — fechar
o card do overlay não a apaga mais.

No Android 13+ a notificação exige `POST_NOTIFICATIONS`. A Home pede uma vez no
primeiro acesso e mantém o item **Permitir notificações** nos primeiros passos;
sem a permissão, só o overlay aparece e o `CARD_FALHOU` registra o bloqueio.

### 7.2 Leitura de eventos sem travar o aparelho

O serviço de acessibilidade recebe eventos o tempo todo. Só estes podem anunciar
oferta nova: `WINDOW_STATE_CHANGED`, `WINDOW_CONTENT_CHANGED`, `WINDOWS_CHANGED`,
`NOTIFICATION_STATE_CHANGED` e `VIEW_TEXT_CHANGED`. Eventos do próprio RodaNorte
(card, bolha, barra de progresso animada) são ignorados, e rajadas de conteúdo do
mesmo app têm no máximo **uma varredura completa a cada 250 ms** — exceto quando
o próprio evento já traz `R$` + distância, que processa na hora. O settle de
150 ms continua lendo a tela normalmente, então a latência do card não muda.

**Só plataforma cadastrada e monitorada é lida.** O serviço não varre mais
qualquer app em primeiro plano: pacotes de Instagram, YouTube, jogos (Clash
Royale e afins), bancos, lojas, navegadores — e também plataforma **não
cadastrada** — são ignorados antes de qualquer leitura da árvore. Não há mais
leitura de "candidato" nem print de app desconhecido. O Google Maps também não é
varrido: ele só atualiza o estado de navegação. Para uma plataforma nova, cadastre
o pacote no painel; o catálogo passa a reconhecê-la e o robô a lê normalmente.

**Uma leitura por rajada.** Cada evento só paga a varredura da árvore quando o
próprio evento já traz `R$` + distância; nos demais casos o settle de 150 ms faz
**uma única leitura** para toda a rajada — antes cada evento varria a árvore e o
settle varria de novo. A varredura tem orçamento duro (600 nós, 120 textos e
profundidade 16), então uma tela gigante não prende a thread principal. No
caminho rápido o texto coletado é reaproveitado, sem segunda varredura.

Com a tela apagada ou bloqueada o serviço sai antes de qualquer leitura. As
flags de acessibilidade não usadas foram removidas. Configuração, custos do
veículo, perfil e regras de bairro ficam em memória por até **60 s**, fora do
caminho crítico; um abastecimento/perfil novo entra no próximo minuto.

### 7.3 Telas que não são oferta

Telas de **histórico/ganhos** das plataformas (ex.: "Histórico de ganhos",
"Seus ganhos neste dia", "Tempo online", "Horas trabalhadas") são bloqueadas
como tela inicial/carteira: o card do semáforo não aparece e a oferta não é
registrada. Antes, a tela de ganhos da Urbano Norte podia ser lida como uma
oferta (R$ 21,00 / 37 min), gerando um R$/h sem sentido.

### 7.4 Leitura parcial e dedupe da mesma oferta

Dois cuidados contra card pela metade e registro duplicado:

- **RápidoCar**: se o card chega sem a perna de embarque (embarque 0), a leitura
  é repetida até 2 vezes (~120 ms e ~240 ms) antes de exibir/registrar. O card
  do RápidoCar sempre mostra embarque + viagem; sem o embarque a leitura está
  incompleta.
- **Dedupe**: a assinatura da oferta usa plataforma + valor + viagem + rota e
  ignora a distância de embarque, que muda enquanto o motorista se aproxima. A
  janela é de **5 minutos** — a mesma oferta lida de novo (embarque 1,5 → 0,9 km)
  não vira outro card/registro.
- **Embarque 0 é INCOMPLETO**: tanto na avaliação ao vivo quanto na tela de
  detalhe, um registro sem embarque fica no máximo MÉDIA. Antes o detalhe usava
  "estimada" e mostrava 99/EXTRAORDINÁRIA para uma oferta que o robô tratou como
  MÉDIA.

## 8. Backup, sincronização e turno

- O app envia dados pendentes em lote a cada **5 minutos** enquanto a tela está
  ativa; o heartbeat de kill-switch continua em 1 minuto.
- Ao encerrar o turno, o app tenta sincronizar tudo, envia o pacote do turno,
  envia o snapshot completo e só então remove ofertas TOCADAS já confirmadas.
- Ofertas TOCADAS pendentes permanecem até o 2xx; o painel as mantém na base de
  aprendizado.
- A restauração só acontece em banco local vazio (reinstalação) e nunca religa
  o auto-aceite.
- O snapshot inclui perfil, configurações, jornadas, corridas registradas,
  abastecimentos, despesas, veículo e bairros. Não inclui tokens/senhas.

Detalhes de endpoints e limitações: `docs/SINCRONIZACAO-BACKUP.md`.

## 9. Testes

- `RideEvaluationClassificationTest`: faixas 1,37 a 3,50, prejuízo, embarque
  distante, dados incompletos, filtros próprios do robô, regra por plataforma e
  round-trip do snapshot.
- Suíte JVM: **104 testes, 0 falhas**.
- `lint`, `assembleDebug` e `assembleRelease`: BUILD SUCCESSFUL.
- Painel: 15 testes, `tsc` e build passando.

## 10. Limitações conhecidas

- Tempo de embarque é estimado a 30 km/h quando o card não separa as pernas.
- **inDrive**: o card escreve a distância de busca com "~" ("~570 m",
  "~4,6 km") e não expõe a distância da viagem como texto (só no mapa).
  O parser lê o "~" como embarque; a viagem fica 0 e a avaliação nasce
  INCOMPLETA, com nota limitada a MÉDIA — o R$/km nunca é calculado como
  se a distância de busca fosse a viagem. Se o aparelho expuser a
  etiqueta do mapa (ex.: "9,0 km"), ela é usada como viagem e a avaliação
  completa normalmente.
- O histórico é reclassificado com a configuração atual.
- A restauração não mescla banco não vazio; nesse caso é ignorada para evitar
  duplicação.
- A identidade de sincronização ainda usa `localId` do Room; uma reinstalação
  sem backup restaurado pode colidir com IDs antigos. A correção definitiva é
  `clientId` UUID por registro, planejada para a próxima migração.
