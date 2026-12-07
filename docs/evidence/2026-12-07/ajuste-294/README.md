# Destravar volta o bot ao monitoramento — APK 294 / 2.9.8

Pedido do motorista: quando o robô está travado (bolha vermelha) e ele destrava —
pelo aviso de 5 segundos no fim da corrida ou pelo botão Destravar — o bot
voltava para **OFF (cinza)** e era preciso ligar de novo na mão. Ele quer que o
destravamento já devolva o bot **ligado (verde), monitorando**, para o card
aparecer e a próxima oferta ser capturada.

## Causa

`autoAcceptEnabled` é desligado no aceite (regra de segurança) e nada o religava
ao destravar. A bolha é pintada por três estados:

| Estado | Regra |
|---|---|
| Verde | `autoAcceptEnabled = true` |
| Vermelho | `isHardLocked = true` |
| Cinza (OFF) | `autoAcceptEnabled = false` |

Como o aceite desliga o auto-aceite, o `forceUnlock` deixava `isHardLocked =
false` e `autoAcceptEnabled = false` → cinza. O app até avisava "ative o bot para
novas corridas".

## O que mudou

- Novo `RobotUnlock.unlockAndMonitor(context, reason)`: destrava **e** religa o
  auto-aceite, devolvendo a bolha ao verde.
- Usado no fim do aviso de 5s (`RodaNorteOverlayService`), nos caminhos de
  emergência (sem permissão de sobreposição, falha ao montar o aviso, serviço
  recusado), na corrida perdida ("outro motorista ficou com a corrida") e nos
  botões **Destravar** da Home e do painel do app.
- O aviso de 5s agora diz "Toque para manter travado. Sem toque, o bot volta a
  monitorar." e o retorno mostra **BOT ATIVADO** (o observador de configuração já
  dispara o aviso verde).
- Se não havia trava, nada é ligado: `unlockAndMonitor` só age quando
  `forceUnlock` realmente libera o Hard-Lock.

## O que continua igual

- Aceite (manual ou robô) **continua** travando o bot e desligando o auto-aceite.
- O auto-aceite **continua nascendo desligado** quando o app abre.
- Regras financeiras, gates, R$/km, nota, `applicationId`, assinatura e R8
  intactos.

## Verificação

- `.\gradlew.bat test` — **104 testes JVM, 0 falhas**.
- `assembleDebug` e `assembleRelease` (R8) — BUILD SUCCESSFUL.
- APK: **5.374.948 bytes**.
- SHA-256: `891aefd087cb59e68a96fba7ecfe9877f43b79eff4d96afdd2f96334ad3b133f`.
- Assinatura conferida com a trava:
  `629893e23eddeba08a137321cbb7422852a1885b12e9e42b645714c34ca143a9`.
- Publicada no painel (versão 294) e conferida em `/api/v1/app/latest.apk`: mesmo
  tamanho e mesmo SHA-256.

## Pendência

Confirmar no aparelho físico: terminar uma corrida → aviso de 5s → bolha volta
verde → próxima oferta gera card/aceite sem tocar em nada.
