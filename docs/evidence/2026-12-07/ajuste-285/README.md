# Importação automática de tocadas e configurações na conta — APK 285 / 2.8.34

Complemento da 284. A 284 já salvava plataformas monitoradas e manutenção, mas
a recuperação das TOCADAS só acontecia no login/reinstalação. Quem já estava
logado precisaria sair e entrar de novo.

## O que mudou

- O app chama `importMissingTouchedRides` ao abrir com sessão ativa.
- A importação é **uma vez por turno**: o marcador `touched_import_journey_id`
  guarda o `journeyId` já importado.
- Dedupe por `timestampMillis + plataforma + valor`; nada é sobrescrito e o
  registro importado entra como `SYNCED`.
- Mutex evita duas importações simultâneas (login + abertura do app).
- Tocada apagada de propósito não volta no próximo turno, porque o marcador
  bloqueia novas importações para o mesmo `journeyId`.

## Ordem de recuperação

1. `GET /api/v1/backup` devolve o snapshot com as TOCADAS do turno aberto
   (merge feito pelo painel, inclusive em snapshot antigo).
2. Banco vazio → restauração completa.
3. Banco com dados → importa só as TOCADAS faltantes do turno aberto.

## Conta de teste real

No painel, a conta `elzperolla` tem 43 TOCADAS ligadas ao turno `1`, que está
`ACTIVE`. Com a 285, ao abrir o app essas 43 voltam para a aba TOCADAS sem
precisar reinstalar.

## Verificação

- **94 testes JVM, 0 falhas**.
- `lint`, `assembleDebug` e `assembleRelease` passaram.
- Painel: 16 testes, `tsc` limpo.

## Release

- **285 / 2.8.34**
- `RodaNorte-285.apk` — 19.034.302 bytes
- SHA-256: `77e2d53037bc2c37bfc6c83ac5ffe0cec0eee26ecc01c74975491d9850f84a07`
- Publicada no painel em 07/12/2026.
