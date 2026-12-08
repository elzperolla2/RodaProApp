# Auditoria da oferta R$ 10,99 (RápidoCar) + correções — APK 301 / 2.9.15

O motorista enviou dois prints da **mesma oferta** com valores diferentes:
21:36 mostrava embarque **0,0 km**, total 1,7 km, 3 min, R$/km 6,46 e nota 99;
21:39 mostrava embarque **0,9 km**, total 2,6 km, 5 min, R$/km 4,23 e nota 96.
Pedido: achar o que falhou e impedir que aconteça de novo.

## O que os prints e os logs mostram

O print **do card da plataforma** no momento da falha (captura de 01:36:56Z) mostra:

- valor **R$ 10,99**;
- resumo **3,2 km (R$ 3,45/km)** e **6 min (R$ 1,76/min)**;
- **Embarque 1,5 km (3 min)** — Avenida das Seringueiras, 1266;
- **Destino 1,7 km (3 min)** — Rua Sena Madureira, 3675.

No painel, a mesma oferta gerou **três registros**:

| Registro | Embarque | Viagem | Total | Tempo | Resultado |
|---|---|---|---|---|---|
| local 214 (01:36:56) | **0,0 km** | 1,7 km | 1,7 km | 3 min | “não foi possível ler o deslocamento”; nota ao vivo MÉDIA |
| local 215 (01:36:56) | 1,5 km | 1,7 km | 3,2 km | 6 min | lido completo, robô aceitou |
| local 216 (01:39:27) | 0,9 km | 1,7 km | 2,6 km | 5 min | nova leitura depois de o motorista se aproximar |

## Causa

1. **Leitura antes de o card terminar de montar.** O caminho rápido dispara assim
   que vê “R$ + distância”. Na primeira leitura só a perna da **viagem** (1,7 km)
   estava na árvore; embarque e resumo ainda não. O parser montou uma oferta com
   embarque 0, total 1,7, tempo 3 — e ela foi exibida/registrada.
2. **Dedupe incluía o embarque.** Como o embarque muda enquanto o motorista se
   aproxima (1,5 → 0,9), cada leitura virava uma “oferta nova”. A janela era de
   60 s; as leituras estavam a 3 min.
3. **Nota do detalhe divergente.** A avaliação ao vivo marca embarque 0 como
   **INCOMPLETA** (máximo MÉDIA), mas a tela de detalhe usava “estimada” e dava
   **99/EXTRAORDINÁRIA**. Daí o 99 no print de 21:36 contra MÉDIA no registro.

## Correções

- **RápidoCar relê antes de exibir** quando o embarque não veio (até 2 tentativas,
  ~120 ms e ~240 ms). O card do RápidoCar sempre mostra embarque + viagem.
- **Dedupe sem o embarque**: assinatura = plataforma + valor + viagem + rota,
  janela de **5 min**. A mesma oferta com embarque 1,5 → 0,9 não vira outro card
  nem outro registro.
- **Embarque 0 é INCOMPLETO também no detalhe**: nota máxima MÉDIA, igual ao
  robô. O 99/EXTRAORDINÁRIA de um card sem embarque deixa de existir.
- Se após as duas releituras o embarque continuar 0 (card realmente sem essa
  informação), a oferta ainda aparece, mas marcada como incompleta e sem
  auto-aceite.

## O que continua igual

- Detecção, parser, gates, card, auto-aceite, Hard-Lock, filtros e a regra de
  tempo por distância (298).
- As otimizações de desempenho da 299/300.
- `applicationId`, assinatura e R8.

## Verificação

- Prints do card real e dos dois detalhes em
  `docs/evidence/2026-12-07/auditoria-rapidocar/`.
- `gradlew.bat test` — **108 testes JVM, 0 falhas** (novo: registro com embarque 0
  fica no máximo MÉDIA).
- `lint`, `assembleDebug` e `assembleRelease` (R8) — BUILD SUCCESSFUL.
- APK: **5.374.952 bytes**.
- SHA-256: `610a31b2fef623712044ddb20aa5c3e681714345f6c80027dcf7042697b245ae`.
- Assinatura: `629893e23eddeba08a137321cbb7422852a1885b12e9e42b645714c34ca143a9`.
- Publicado no painel como versão 301 e conferido em `/api/v1/app/latest.apk`.

## Pendência

Confirmar no aparelho: a mesma oferta deve aparecer **uma vez**, com embarque
lido, total = embarque + viagem e a mesma nota no card e no detalhe. Se o card da
plataforma mostrar o embarque só depois de ~1 s, a releitura cobre; se ainda
aparecer 0, o Log do Robô registra o motivo.
