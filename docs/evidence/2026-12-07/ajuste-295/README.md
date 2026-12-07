# Notificação-card na barra + leitura sem travar o aparelho — APK 295 / 2.9.9

Pedido do motorista: o card da oferta **não aparecia na barra de notificação**
como no card que ele vê sobre o app de corrida, e o aparelho ficava **lento com o
robô ligado e a plataforma aberta**.

## 1. Notificação-card

O card de notificação já existia (`RideOfferNotifier`, ID fixo 4700), mas três
detalhes faziam ele "não existir" na prática:

| Problema | Causa | Correção |
|---|---|---|
| Nunca ficava na barra | era cancelado quando o card do overlay terminava (ou era aceito) | agora é o **registro da última oferta**: fica até a próxima substituí-la ou o motorista dispensar |
| Podia não aparecer no Android 13+ | faltava pedir `POST_NOTIFICATIONS` | pedido único no primeiro acesso à Home + item **Permitir notificações** nos primeiros passos |
| Podia virar texto simples em alguns fabricantes | só havia layout customizado | título/texto padrão (`Oferta • Uber`, valor e R$/km) como fallback |

O conteúdo do card é o mesmo do overlay: plataforma, nota do semáforo, valor,
R$/km, R$/h, lucro, distância/tempo, embarque, destino e os atalhos
**Ver embarque** / **Ver destino**. A rota estimada por OSRM atualiza o card da
notificação em silêncio, sem tocar de novo.

Quando o overlay falha e a notificação também está bloqueada, o registro
`CARD_FALHOU` passa a dizer o motivo (`permissão de notificação negada`,
`notificações do app desativadas`, `canal 'Ofertas de corrida' desativado`).

## 2. Lentidão com o robô ligado

O serviço de acessibilidade lia a árvore inteira da tela **em todo evento**.
Plataformas emitem dezenas de `CONTENT_CHANGED` por segundo (mapa, cronômetro,
animação) e o próprio card do RodaNorte também emite eventos — cada um custava
uma varredura completa com chamadas de binder, travando o aparelho.

Agora:

- só cinco tipos de evento podem anunciar oferta (`WINDOW_STATE_CHANGED`,
  `WINDOW_CONTENT_CHANGED`, `WINDOWS_CHANGED`, `NOTIFICATION_STATE_CHANGED`,
  `VIEW_TEXT_CHANGED`);
- eventos do próprio RodaNorte são ignorados;
- rajadas do mesmo app têm no máximo **uma varredura a cada 250 ms**;
- exceção: se o próprio evento já traz `R$` + distância, processa na hora.

O settle de 150 ms continua lendo a tela, então a latência do card não muda.

## 3. O que continua igual

- Regras financeiras, notas, gates, filtros do robô e Hard-Lock intactos.
- Aceite continua travando o bot e desligando o auto-aceite.
- `applicationId`, assinatura e R8 intactos.

## Verificação

- `gradlew.bat test` — **104 testes JVM, 0 falhas**.
- `lint` e `assembleDebug` — BUILD SUCCESSFUL.
- `assembleRelease` (R8) — BUILD SUCCESSFUL.
- APK: **5.374.948 bytes**.
- SHA-256: `5a888f2f7604e1e93da34dfaec930d6a76c413401f53c9652bc7abac97fe5569`.
- Assinatura: `629893e23eddeba08a137321cbb7422852a1885b12e9e42b645714c34ca143a9`.
- Publicado no painel como versão 295 e conferido em `/api/v1/app/latest.apk`.
- Card renderizado conferido no emulador Android 15 com o teste instrumentado
  `OfferNotificationRenderTest` (textos, métricas, rota e botões presentes).
  Print: `notificacao-295.png`.

## Pendência

Confirmar no aparelho físico: com o app de corrida aberto, a oferta deve aparecer
no overlay **e** ficar na barra de notificação; a navegação da plataforma deve
responder sem engasgo.
