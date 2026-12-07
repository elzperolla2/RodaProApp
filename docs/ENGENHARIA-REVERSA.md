# Engenharia reversa — RodaPro (com.rodapro.app 2.6.11 / 75)

## Objetivo

Entender o sistema de cálculo e avaliação de corridas do app consolidado RodaPro e
reimplementar as ideias no RodaNorte, sem copiar código proprietário.

## Ferramentas

- **REA** (`https://github.com/morluto/rea`) clonado em `tools/rea` e registrado como
  servidor MCP local `rea` em `opencode.json`.
- **JADX 1.5.1** em `tools/rea-targets/tools/jadx-1.5.1`.
- **jadx-headless-mcp 0.8.0** em
  `tools/rea-targets/tools/jadx-headless-mcp-0.8.0-all.jar`
  (SHA-256 `4b9a01c23845c123c217840182d2b5f2c26a7ca20dec3d08810b310fc80a2372`).
- XAPK extraído em `tools/rea-targets/rodapro` (`base.apk`, splits, manifest).
- Fontes decompiladas em `tools/rea-targets/rodapro/jadx` (3.119 classes, 13 erros de
  decompilação). Esses diretórios são ignorados pelo Git.

O build do REA a partir do fonte exige Node 24.22.1 (`.nvmrc`); o ambiente atual tem
Node 26.13.1. O CLI publicado `npx -y rea-agents@7.0.0` funciona e foi usado para a
inspeção. O MCP local usa o mesmo pacote.

Evidência da inspeção do APK: `ev_86fe8c178917f09e9ec348779021b7856d6346d8bbc6acca46b184488c7aa380`
(bundle em `tools/rea-targets/rodapro/evidence-package.json`). A assinatura não foi
verificada pelo REA; a análise é estática e não executou o APK.

## O que o app analisado faz

Classes relevantes:

| Classe | Papel |
|---|---|
| `ui.AvaliacaoLogica` | Réguas de nota, referências curta/longa e pior nota |
| `model.ResultadoCalculo` | R$/km, R$/h, R$/min, valor, km, tempo e avaliação |
| `model.DadosCorrida` | Dados lidos do card |
| `service.CorridaAccessibilityService` | Leitura, cálculo local, card e notificação |
| `overlay.OverlayManager` | Referências, comparação e exibição do semáforo |
| `ui.CustosLogica` / `model.CustoDetalhado` | Custo por km, combustível, manutenção e fixos |

### Cálculo

- `R$/km = valor / km`
- `R$/h = valor / (tempoMin / 60)`
- `R$/min = valor / tempoMin`
- A referência pode ser uma média histórica ou valores fixos.
- Uber e 99 usam a média dos últimos **7 dias**; os demais usam referência fixa de
  **R$ 2,00/km** e **R$ 50,00/h**.
- Há referências separadas para corrida curta e longa, interpoladas pela distância.

### Nota

- `razão = indicador / referência`
- `razão >= 1,00` → **Boa**
- `razão >= 0,85` → **Média**
- `razão < 0,85` → **Ruim**
- Quando existem R$/km e R$/h, vale a **pior** nota.
- O modo “CI” olha só o R$/km.

## O que foi implementado no RodaNorte

- `SmartRideAdvisor` passou a usar a **média das últimas 30 corridas** como referência.
- Sem histórico, usa a referência de mercado **R$ 2,00/km** e **R$ 50,00/h**.
- Referências separadas para curta (até 5 km) e longa (a partir de 15 km), com
  interpolação entre as faixas.
- Nota por razão: **ÓTIMA** a partir de 125%, **BOA** a partir de 100%, **MÉDIA** a
  partir de 85% e **RUIM** abaixo disso; vale a pior entre R$/km e R$/h.
- O sheet mostra a média 30, a referência para a distância da corrida e os percentuais
  de R$/km e R$/h.
- O R$/h usa `durationMinutes`, que o parser já preenche com embarque + viagem.
- O robô continua usando os mínimos absolutos configurados para aceitar; a nota visual
  é relativa ao mercado.

## Etapa 2 — pré-configuração e regras extras

- **Primeiros passos** na Home: conta, acessibilidade, bateria, localização,
  sobreposição e primeira oferta. O card mostra o progresso, o próximo passo e
  pode ser ocultado; a primeira oferta fica gravada em
  `rodanorte_onboarding.first_offer_seen`.
- **Mostrar só corridas boas** (`onlyGoodOffers`): quando ligado, ofertas RUIM ou
  CATASTROFE não exibem card/notificação, mas continuam em Tocadas e o aceite
  manual ainda é detectado.
- **Margem de lucro desejada** (`targetProfitMarginPercent`, padrão 30%): usada no
  critério Lucro para calcular a nota.
- O card do overlay e a lista agora usam a **mesma referência** (média 30 +
  curta/longa), então a cor do card e a cor da linha não divergem.
- O robô continua aceitando pelos mínimos absolutos; a nota visual é de mercado.

## Etapa 3 — notificação única, Maps e rotas

- A notificação da oferta usa **um ID fixo** (4700): a nova substitui a anterior
  em vez de empilhar. A faixa antiga (4700–5699) é limpa uma única vez.
- O canal novo (`rodanorte_ofertas_v2`) tem importância alta: cada oferta aparece
  como **heads-up** com o card escuro do app, mesmo quando a plataforma bloqueia
  overlays. Cancelar+publicar o mesmo ID garante o alerta em toda oferta.
- O layout expandido segue o card do Semáforo: valor, R$/km, R$/h, lucro,
  distância/tempo, embarque/destino e botões "Ver embarque"/"Ver destino".
- Se o card não chega à tela, o app registra `CARD_FALHOU` com o motivo real
  (permissão, FGS recusado ou plataforma ocultando overlay) e a notificação-card
  permanece como reserva.
- Ao recusar a oferta no Maps, o app volta para a tarefa existente do Maps com
  `getLaunchIntentForPackage` + `FLAG_ACTIVITY_BROUGHT_TO_FRONT`; não usa mais
  `google.navigation:`, que abria o diálogo "Sair da navegação?".
- O overlay ganhou os interruptores do RodaPro: R$/km, R$/h, lucro, R$/min,
  vibração e lucro em percentual/reais.
- Rota por endereço: o app tenta `POST /api/v1/geo/address-route` no painel
  (cache + OSRM próprio) por 2 s; se falhar, usa Nominatim/Photon/OSRM públicos.
- Referências curta/longa configuráveis (padrão 5/15 km) e critério
  "Mínimo por km" (equivalente ao CI do RodaPro).
- Modo automático com média de 7 dias para Uber/99, piso 2,00/50 para os demais
  e régua 90/70.
- Modo "Lucro por referência": custo por km e margem viram referência de R$/km
  e R$/h.
- Silêncio de notificação de oferta entre 22h e 7h, configurável (o card continua
  aparecendo, mas sem som/vibração).
- Geocoder local: `painel/geo` ganhou um serviço Nominatim com o extrato Norte
  do Brasil; Photon não tem dump pequeno do Brasil (o menor é o planeta, 63 GB).
- O mapa completo de cálculos está em `docs/RODAPRO-CALCULOS.md`.

## Limitações e próximos passos

- As referências curta/longa agora aparecem em Configurações > Custos & Consumo;
  em branco, continuam sendo calculadas pela média 30.
- Próxima etapa: média de 7 dias por plataforma, metas inteligentes, múltiplos
  overlays e silêncio de notificações (22h–7h), como no RodaPro.
- O app analisado tem 4.536 classes declaradas e 3.119 decompiladas; 13 classes não
  puderam ser decompiladas. Nenhuma delas foi necessária para o cálculo.
- O RodaPro usa minSdk 32; o RodaNorte continua minSdk 24.
- Nenhum código do RodaPro foi copiado. A implementação é independente, baseada no
  comportamento observado.
