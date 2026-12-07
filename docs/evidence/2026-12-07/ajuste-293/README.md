# Notificação-card da oferta e fim das notificações extras — APK 293 / 2.9.7

Pedido do motorista: a notificação de oferta deveria ser um card completo (igual
ao overlay), aparecer em toda corrida nova substituindo a anterior, e o app
deveria parar de encher o aparelho com avisos de GPS, "ativo em segundo plano" e
do painel.

## O que mudou

| Antes | Depois |
|---|---|
| Canal `rodanorte_ofertas` (importância baixa) e `setOnlyAlertOnce(true)` | Canal `rodanorte_ofertas_v2` (importância alta), `setOnlyAlertOnce(false)` e `cancel`+`notify`: cada oferta dá heads-up |
| Layout só com valor, R$/km, R$/h e rota | Card escuro do Semáforo: valor, R$/km, R$/h, **lucro**, distância/tempo, classificação, embarque/destino e botões "Ver embarque"/"Ver destino" |
| ID fixo 4700 (já substituía), sem limpeza do passado | ID fixo 4700 + limpeza única da faixa antiga 4700–5699 |
| Silêncio 22h–7h **suprimia** a notificação | Silêncio deixa o card sem som/vibração, mas ele aparece |
| GPS: canal `rodanorte_gps_journey` com "Jornada RodaNorte • GPS Ativo" | Um único item silencioso (`ServiceStatusNotifier`, ID 4400, canal `rodanorte_servico`) |
| Overlay: canal `rodanorte_semaphore_overlay` com "Ativo em segundo plano" | Mesmo item único; canais antigos são removidos do aparelho |
| `PanelNotificationHelper` notificava avisos do painel (importância padrão) | arquivo, import, parâmetro e chamada removidos: avisos ficam só na central do app |
| `removeCurrentOverlay()` cancelava a notificação sempre | notificação só sai quando o card chegou a aparecer; sem card, ela é o card de reserva |
| `showOffer` retornava `true` só porque o serviço subiu | pedido e renderização passam a ser medidos (`lastCardRenderedAtMillis`/`lastCardError`) e a oferta que não desenha registra `CARD_FALHOU` |

## Por que o overlay não apareceu naquela oferta da Urbano Norte

A notificação apareceu e o card não porque são dois caminhos independentes:

1. `RideOfferNotifier` publica direto pelo `NotificationManager` — não depende de
   permissão de sobreposição nem de serviço em primeiro plano.
2. `RodaNorteOverlayService` precisa de `SYSTEM_ALERT_WINDOW`, precisa conseguir
   `startForeground` e precisa que a plataforma não esconda overlays.

Até a 292, quando qualquer um desses três falhava, o serviço saía sem gravar nada
(`CARD_FALHOU` só existia para "o serviço nem subiu"), então no banco não havia
rastro: as capturas daquele horário mostram apenas `RECUSANDO_EM_VIAGEM` e
`MANUAL_DETECTADA`. A partir da 293 a falha fica registrada com o motivo real:

- `Permissão de sobreposição desativada.`
- `Serviço em primeiro plano recusado pelo Android: <exceção>`
- `Falha ao adicionar o card: <exceção>`
- `A plataforma ocultou o card (proteção contra overlay).`

E a notificação, já com o card completo, fica no lugar como plano B.

## Verificação

- `.\gradlew.bat test` — **104 testes JVM, 0 falhas**.
- `:app:compileDebugKotlin` — BUILD SUCCESSFUL.
- `lint`, `assembleDebug` e `assembleRelease` (R8) — BUILD SUCCESSFUL.
- APK: **5.374.948 bytes**.
- SHA-256: `0c2232edec484515a41dbb3f739f0755370551477709da57db62634e5b447dd3`.
- Assinatura conferida com a trava: certificado
  `629893e23eddeba08a137321cbb7422852a1885b12e9e42b645714c34ca143a9`.
- Publicada no painel (versão 293) e conferida em `/api/v1/app/latest.apk`:
  mesmo tamanho e mesmo SHA-256.

## O que não mudou

Regras financeiras, critérios de avaliação, gates do robô, `applicationId`,
`signingConfigs` e `isMinifyEnabled`. Nenhuma rota do painel mudou.

## Documentação atualizada

`docs/ENGENHARIA-REVERSA.md`, `docs/RODAPRO-CALCULOS.md` e
`docs/AVALIACAO-CORRIDAS.md` (seção 7.1).

## Pendência

Validação em aparelho físico (heads-up, substituição da notificação e fallback
com overlay bloqueado) não foi executada nesta estação; o emulador disponível
não reproduz a proteção contra overlay da plataforma.
