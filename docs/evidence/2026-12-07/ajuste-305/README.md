# Notificação do serviço pode ser escondida (Android 13+) — APK 305 / 2.9.19

Pedido do motorista: a notificação fixa "RodaNorte • Toque para abrir o app"
aparecia o tempo todo; ele quer ver só a notificação da oferta.

## Por que ela existe

O Semáforo/robô roda em um **serviço em primeiro plano**. O Android exige uma
notificação enquanto esse serviço está ativo — sem ela o sistema encerra o
serviço e o robô para. Não dá para simplesmente apagá-la mantendo o robô
rodando.

## O que mudou

1. **A notificação deixou de ser "fixa" (`setOngoing`)**. No **Android 13+** o
   motorista pode deslizar a notificação do serviço para o lado e escondê-la; o
   serviço continua rodando e o robô continua funcionando.
2. **Ela não volta a cada oferta.** Antes, cada card chamava
   `startForegroundService` e republicava a notificação. Agora, com o serviço
   já em primeiro plano, os novos cards usam `startService` (sem a exigência de
   `startForeground`), então a notificação escondida permanece escondida.
3. Texto atualizado: **"Monitorando ofertas • deslize para ocultar"**.

Em versões antigas (Android 12 ou abaixo) o sistema continua mantendo a
notificação do serviço fixa — é uma regra do próprio Android.

## O que não mudou

- A notificação da oferta (`RideOfferNotifier`) continua aparecendo com valor,
  R$/km, R$/h e atalhos de mapa quando uma oferta é detectada.
- Robô, auto-aceite, Hard-Lock, leitura, overlay e GPS continuam iguais.
- Serviço continua em primeiro plano (o Android não o encerra por causa do
  deslize).

## Verificação

- Novo `ServiceNotificationTest`: confere que a notificação do serviço **não**
  tem `FLAG_ONGOING_EVENT` e tem o texto de monitoramento.
- `gradlew.bat test` — **111 testes JVM, 0 falhas**.
- `lint`, `assembleDebug` e `assembleRelease` (R8) — BUILD SUCCESSFUL.
- APK: **5.391.336 bytes**.
- SHA-256: `fc6bba5c877ff7fc05b3fdb61a99895f8f3a94500142c12fc85fbd898093d1a8`.
- Assinatura: `629893e23eddeba08a137321cbb7422852a1885b12e9e42b645714c34ca143a9`.
- Publicado no painel como versão 305 e conferido em `/api/v1/app/latest.apk`.

## Pendência

No aparelho (Android 13+): deslizar a notificação "RodaNorte • Monitorando
ofertas" para o lado. Ela deve sumir e **não voltar** quando chegar uma oferta;
só a notificação da oferta deve aparecer. Se o aparelho for Android 12 ou
anterior, a notificação do serviço continuará fixa por regra do sistema.
