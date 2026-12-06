# Entrar com conta existente após vincular o celular — APK 272 / 2.8.21

## Objetivo

Validar o novo caminho do fluxo de licença: quando a chave é validada e o
aparelho ainda não tem conta, o motorista que **já possui usuário e senha** pode
entrar em vez de criar outra conta. A chave validada é vinculada ao aparelho
durante o login.

## Ambiente

- Emulador: `rn_test_2`, Android 15 (API 35), 1080 × 2400.
- APK: release `app-release.apk`, `versionCode 272`, `versionName 2.8.21`,
  `minSdk 24`, `targetSdk 36`.
- Pacote: `com.aistudio.rodanorte.jiparana`.
- Backend: painel local em `http://127.0.0.1:3100`, túnel
  `https://infectious-encryption-setup-neighbor.trycloudflare.com`.
- Licença de teste: `RA-W3S1H-41H4Z-MZH7E-XK7ZQ-Q4BFF` (prefixo `RA-W3S1H`).
- Conta de teste: `teste.emulador` / `Teste1234` (senha redefinida pelo ADM
  antes do teste).

## Cenário reproduzido

1. O ADM desvinculou o aparelho em **Dispositivos > Desvincular** (o `hwid` saiu
   da licença e o registro de `devices` foi removido). A licença continuou
   ligada ao motorista `teste.emulador`.
2. No app, a chave `RA-W3S1H` foi validada novamente. O servidor respondeu
   `needsRegistration = true` e `deviceConflict = false` — exatamente o caso de
   quem tem conta, mas o aparelho ainda não está vinculado.
3. A tela abriu o cadastro com o botão **JÁ TENHO CONTA — ENTRAR COM USUÁRIO E
   SENHA**.
4. O botão trocou para o login, com o usuário `teste.emulador` preenchido.
5. O login com a senha existente entrou na Home.
6. O painel registrou o aparelho de volta na licença e na conta.

## Resultado

| # | Passo | Resultado |
|---|---|---|
| 1 | Chave validada com aparelho desvinculado | Cadastro + botão "Já tenho conta" |
| 2 | Toque em "Já tenho conta" | Login com usuário e senha, chave preservada |
| 3 | Login com conta existente | Sucesso; Home aberta |
| 4 | Vínculo no backend | Licença `active`, `bound_devices` com o HWID do emulador, `driver_id` do `teste.emulador` |
| 5 | Instalação da release 272 sobre a 271 | `adb install -r` → `Success`; versão 272 / 2.8.21 |
| 6 | Sessão após atualização | Home abriu direto, sessão preservada |

## Verificações automatizadas

- `gradlew test`: **72 testes JVM**, 0 falhas, 0 erros.
  - 5 testes novos em `LoginFlowUnitTests` cobrem: chave não validada, aparelho
    novo, "já tenho conta", aparelho já vinculado e conflito de aparelho.
- `gradlew lint`: **BUILD SUCCESSFUL**.
- `gradlew :app:assembleRelease`: **BUILD SUCCESSFUL**.
- Release 272 publicada no painel:
  - Arquivo: `RodaNorte-272.apk` (19.067.070 bytes).
  - SHA-256: `464d791db7cce68365dc74e0728a3b89666be92fa91aac33423061ea3ab58d66`.
  - Download local servido com o mesmo hash.
- Assinatura: mesma chave da release 271
  (`CN=Android Debug`, SHA-256 `629893e23eddeba08a137321cbb7422852a1885b12e9e42b645714c34ca143a9`),
  então a atualização instala por cima sem desinstalar.

## Capturas

- `01-cadastro-com-botao-entrar.png` — cadastro pós-licença com o botão
  "JÁ TENHO CONTA — ENTRAR COM USUÁRIO E SENHA".
- `02-login-usuario-senha.png` — formulário de login com `teste.emulador`
  preenchido, botão **ENTRAR** e opção "NÃO TENHO CONTA — CRIAR COM A CHAVE".
- `03-home-apos-login.png` — Home aberta após o login com a conta existente.

## Observações

- O botão só aparece no passo de cadastro (chave validada + aparelho sem conta).
  Se o aparelho já está vinculado e tem conta, o app abre o login direto.
- Em conflito de aparelho (HWID ligado a outra conta), o app continua bloqueando
  o cadastro e o login; a liberação é feita pelo ADM em Dispositivos.
- A release 272 usa a mesma chave de assinatura da 271; o keystore de upload
  original não estava presente no ambiente, então a build usou o keystore local
  de desenvolvimento já usado nas releases anteriores.
