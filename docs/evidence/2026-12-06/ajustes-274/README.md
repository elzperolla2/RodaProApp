# Ajustes de aceite, overlay, rota, avaliação e Home — APK 274 / 2.8.23

## Objetivo

Corrigir o pós-aceite (registro e overlay), deixar a notificação apenas da última
oferta, trocar o Waze por uma rota completa no Google Maps, alinhar a avaliação
ao RodaPro, corrigir o texto do gráfico de ritmo e deixar a Home sem rolagem.

## O que mudou

### 1. Aceite e registro
- O card pós-aceite (`Cheguei ao local`, `Iniciar viagem`, `Detalhes da rota`,
  `A caminho do passageiro`) não é mais interpretado como uma nova oferta.
- Quando o probe confirma o aceite, a corrida é promovida para **Aceitas** e o
  overlay/notificação da oferta é fechado. Antes o app chamava o card de novo
  depois do aceite.
- Uma âncora forte de pós-aceite vence qualquer “Aceitar” que tenha sobrado na
  árvore de acessibilidade.
- Testes novos cobrem o card pós-aceite com “Aceitar” residual e uma oferta
  real com “Detalhes da rota”.

### 2. Notificação
- `RideOfferNotifier` continua com **ID fixo**: a oferta nova substitui a
  anterior, sem empilhar.
- A notificação é cancelada quando o card fecha, expira ou a corrida é aceita.
- O aviso “RodaNorte • Semáforo — Ativo em segundo plano” é a notificação
  obrigatória do serviço em primeiro plano (Android); ela é silenciosa e de
  importância mínima.
- A notificação “A tela capturada…” **não é gerada pelo RodaNorte**; ela vem de
  outro app/serviço de captura de tela. O RodaNorte não posta esse aviso.

### 3. Rota completa
- O botão **Waze** foi substituído por **Rota completa**.
- Abre o Google Maps com: localização atual → embarque (waypoint) → destino.
- Os ícones individuais de mapa ao lado dos endereços foram removidos; a rota é
  feita somente pelo botão.

### 4. Avaliação alinhada ao RodaPro
- A nota principal segue apenas o critério escolhido (automático, manual,
  curta/longa, lucro etc.).
- Bairro de risco e embarque acima do limite continuam como **alerta** e como
  **gate do robô**, mas não rebaixam mais a nota do card/lista.
- Caso validado: R$ 24,22; 10,3 km; 19 min; RápidoCar; 2,9 km de embarque.
  Antes aparecia **MÉDIA/ATENÇÃO**; agora aparece **BOA**, igual ao RodaPro.
  O robô continua bloqueando o aceite porque o embarque passou do limite.

### 5. Gráfico de ritmo
- O cabeçalho “Ritmo de Ganhos por Horário” ganhou peso e o selo “Pico 16h”
  ficou em linha única. O texto não é mais esmagado na vertical.
- O subtítulo ganhou a largura inteira do card.

### 6. Home sem rolagem
- A Home normal usa uma coluna compacta, sem `LazyColumn`.
- O clima saiu do card e virou parte da linha da cidade no cabeçalho.
- Os cards de clima e de gastos saíram da Home; o clima continua em **Radar** e
  os gastos em **Gastos**.
- O card de último abastecimento ficou em uma linha compacta.
- A rolagem só é usada em estados especiais (primeiros passos, biometria ou
  Hard-Lock), para não esconder conteúdo.

## Resultado no emulador

| # | Teste | Resultado |
|---|---|---|
| 1 | Home compacta | Cockpit, turno, ações rápidas e abastecimento visíveis sem rolar |
| 2 | Gráfico de ritmo | Título e “Pico 16h” na horizontal, sem texto vertical |
| 3 | Oferta R$ 24,22 / 10,3 km / 19 min | Nota **BOA** (antes MÉDIA/ATENÇÃO) |
| 4 | Detalhe da corrida | Botão **Rota completa**, sem Waze e sem ícones de mapa |
| 5 | Registro manual da oferta | Saiu de Tocadas e foi para Aceitas (1) |
| 6 | Parser pós-aceite | Card aceito rejeitado como oferta (testes unitários) |
| 7 | Instalação da release 274 | `adb install -r` → `Success` |

## Verificações automatizadas

- `gradlew test`: **77 testes JVM**, 0 falhas.
  - 2 testes novos de pós-aceite (com “Aceitar” residual e oferta com
    “Detalhes da rota”).
  - 2 testes novos da avaliação (nota BOA mesmo com embarque acima do limite;
    lista acompanha o card).
- `gradlew lint`: **BUILD SUCCESSFUL**.
- `gradlew :app:assembleRelease`: **BUILD SUCCESSFUL**.
- Painel: 14 testes e `tsc --noEmit` passaram.

## Release

- **274 / 2.8.23**
- `RodaNorte-274.apk` — 19.067.070 bytes
- SHA-256: `cab51bbf43a604d1ad7e3068e895817c264e9e064b2953cc84cd348c97302e41`
- Assinatura igual à 271/272/273, instala por cima.
- Publicada no painel em `/api/v1/app/latest.apk`.

## Capturas

- `01-home-sem-rolagem.png` — Home compacta.
- `02-grafico-ritmo-corrigido.png` — gráfico com “Pico 16h” horizontal.
- `03-rota-completa-e-avaliacao.png` — detalhe da corrida com nota BOA e botão
  “Rota completa”.

## Pendente de validação no celular

- Aceitar uma oferta real no RápidoCar/99/Uber e confirmar:
  - a corrida sai de Tocadas e entra em Aceitas;
  - o overlay não reaparece na tela “Cheguei ao local”;
  - a notificação da oferta some depois do aceite.
- A notificação “A tela capturada…” precisa ser identificada no aparelho; ela
  não faz parte do código do RodaNorte.
