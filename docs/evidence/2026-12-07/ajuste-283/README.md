# Corridas tocadas após reinstalação — APK 283 / 2.8.32

## Sintoma relatado

Desinstalar e reinstalar o app, logar na mesma conta com o turno aberto:
jornada voltava, corridas registradas voltavam, mas o histórico de
**corridas TOCADAS** vinha vazio. O turno ainda estava aberto, então nada
deveria ter sido apagado.

## Causa

Duas camadas descartavam as tocadas:

1. `buildAccountSnapshot` (app) filtrava só `REGISTRADA`, então o snapshot
   enviado ao painel nunca continha tocadas.
2. A recuperação do painel (`GET /api/v1/backup` sem snapshot) também só
   consultava corridas REGISTRADAS.

Na restauração, o app gravava exatamente o que vinha no snapshot — sem tocadas.

## Correção no app

`buildAccountSnapshot` agora inclui as TOCADAS sempre que existe turno aberto
(`ACTIVE` ou `PAUSED`). Sem turno aberto, o snapshot continua levando apenas
REGISTRADAS — isso evita ressuscitar tocadas de um turno já encerrado.

Cada oferta tocada também marca `touched_ride` como backup pendente, para o
próximo ciclo de 5 minutos levar o snapshot atualizado.

## Correção no painel

- `GET /api/v1/backup` com snapshot antigo gravado acrescenta ao retorno as
  TOCADAS do turno aberto que estiverem em `rides` e faltarem no snapshot.
  Não altera o snapshot gravado (PUT seguinte continua sendo do app).
- Recuperação de conta sem snapshot inclui `ride_state = 'TOCADA'` de jornadas
  com `status IN ('ACTIVE','PAUSED')` e `ended_at IS NULL`.
- `snapshotRideFromPanelRow` centraliza o mapeamento e preserva o
  `rideState` real (`TOCADA`/`REGISTRADA`).

O painel continua sem apagar corridas: `driver_shift_closures` só remove
fechamentos antigos (retenção de 30) e não toca em `rides`.

## Regra final

| Evento | App (histórico local) | Painel |
|---|---|---|
| Oferta tocada | fica em TOCADAS | grava em `rides` |
| Desinstalar/reinstalar com turno aberto | TOCADAS voltam | mantém |
| Encerrar turno + snapshot confirmado | TOCADAS são limpas localmente | mantém para aprendizado |

## Verificação

- App: **93 testes JVM, 0 falhas**; lint, `assembleDebug` e `assembleRelease`
  passaram.
- Painel: **16 testes, 0 falhas** (novo teste
  `Backup devolve TOCADAS do turno aberto e ignora as de turno encerrado`),
  `tsc --noEmit` limpo.
- Servidor do painel reiniciado para aplicar as rotas.

## Release

- **283 / 2.8.32**
- `RodaNorte-283.apk` — 19.017.918 bytes
- SHA-256: `7a488709168489296f76f12a6f1d705064d7646ee8640bbf68b3ff4864f2a320`
- Publicada no painel em 07/12/2026.
