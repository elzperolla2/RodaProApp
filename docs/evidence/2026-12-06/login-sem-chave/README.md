# Entrar sem chave na tela inicial — APK 273 / 2.8.22

## Objetivo

Permitir que o motorista que **já vinculou o celular** entre com usuário e senha
direto na tela inicial, sem digitar a chave de licença. O backend só aceita esse
login quando o HWID já pertence à conta; aparelho novo ou desvinculado continua
sendo obrigado a informar a chave.

## Ambiente

- Emulador: `rn_test_2`, Android 15 (API 35), 1080 × 2400.
- APK: release `app-release.apk`, `versionCode 273`, `versionName 2.8.22`,
  `minSdk 24`, `targetSdk 36`.
- Pacote: `com.aistudio.rodanorte.jiparana`.
- Backend: painel local em `http://127.0.0.1:3100`, túnel
  `https://infectious-encryption-setup-neighbor.trycloudflare.com`.
- Conta de teste: `teste.emulador` / `Teste1234`.
- Licença de teste: `RA-SP289-76D5R-TZGBH-XMM76-YVFRC`.

## Fluxo validado

1. A tela inicial passou a mostrar, abaixo de **VERIFICAR CHAVE**, o botão
   **JÁ TENHO CONTA — ENTRAR SEM CHAVE**.
2. O botão abre o formulário **Entrar na sua conta**, com usuário, senha,
   **ENTRAR** e a opção **ATIVAR APARELHO COM CHAVE**.
3. Antes de vincular o aparelho, a tentativa de login sem chave foi recusada
   pelo servidor com a mensagem: “Este aparelho ainda não está vinculado à sua
   conta. Informe a chave de licença para ativá-lo.”
4. O aparelho foi vinculado usando a chave `RA-SP289` e a opção **JÁ TENHO
   CONTA** do passo de cadastro.
5. Depois de limpar os dados do app, a tela inicial voltou a abrir. O login
   **sem chave** com `teste.emulador` / `Teste1234` entrou na Home.
6. O painel confirmou o HWID `b1e868…c05f6` vinculado à conta e à licença
   `RA-SP289`, com status `active`.

## Resultado

| # | Passo | Resultado |
|---|---|---|
| 1 | Tela inicial | Botão "Entrar sem chave" visível |
| 2 | Toque no botão | Formulário de usuário + senha, sem campo de licença |
| 3 | Login sem chave antes do vínculo | Recusado com mensagem e sem criar device |
| 4 | Vínculo pela chave | Licença + HWID + conta vinculados |
| 5 | Login sem chave após o vínculo | Sucesso; Home abriu |
| 6 | Instalação da release 273 por cima da 272 | `adb install -r` → `Success`; versão 273 / 2.8.22 |

## Verificações automatizadas

- `gradlew test`: **73 testes JVM**, 0 falhas, 0 erros.
  - Novo teste: `login sem chave mostra credenciais sem pedir licenca`.
- `gradlew lint`: **BUILD SUCCESSFUL**.
- `gradlew :app:assembleRelease`: **BUILD SUCCESSFUL**.
- Painel: **14 testes** e `tsc --noEmit` passaram.
  - O teste de login com chave agora também verifica: sem chave e sem vínculo
    → `409 LICENSE_REQUIRED`; depois do vínculo → `200`.
- Release 273 publicada no painel:
  - Arquivo: `RodaNorte-273.apk` (19.067.070 bytes).
  - SHA-256: `1e278a4d69dfe0413f7e9223f12271807c30b0b1a8ceb96d9640927ff8682edb`.
  - Download local servido com o mesmo hash.
- Assinatura: mesma chave da 271/272
  (`CN=Android Debug`, SHA-256 `629893e23eddeba08a137321cbb7422852a1885b12e9e42b645714c34ca143a9`),
  então a atualização instala por cima.

## Capturas

- `01-tela-inicial-com-login-sem-chave.png` — tela inicial com o novo botão.
- `02-formulario-login-sem-chave.png` — formulário sem campo de licença.
- `03-login-recusado-aparelho-nao-vinculado.png` — proteção do backend antes do
  vínculo.
- `04-home-apos-login-sem-chave.png` — Home após entrar com a conta existente.

## Observações

- O login sem chave não remove a exigência de licença: ele só funciona para um
  HWID já vinculado ao mesmo motorista. Para trocar de aparelho, o ADM precisa
  desvincular o antigo e o motorista informa a chave no celular novo.
- Ao reiniciar o painel para aplicar a proteção do backend, o servidor restaurou
  o snapshot de produção; os dados de teste anteriores não estavam nele. A
  validação criou uma conta e uma licença novas (`teste.emulador` / `RA-SP289`).
- A base atual do painel contém a conta real `elzperolla`; ela não foi alterada.
- A validação em celular físico com Uber/99 real continua pendente.
