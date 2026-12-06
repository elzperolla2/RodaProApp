# Integração app 2.0 ↔ Painel RodaPro 2.0

Documento curto do que foi ligado no app para conversar com o painel novo
(`elzperolla2/Painel-RodaPro`).

## 1. Licença → cadastro ou login com conta existente

- A tela de login (`ui/login/LoginScreen.kt`) começa pela **chave de licença**
  (`RA-XXXXX-XXXXX-XXXXX-XXXXX-XXXXX`), exibida no portal do Motorista.
- Na própria tela inicial, o botão **JÁ TENHO CONTA — ENTRAR SEM CHAVE** abre o
  login direto para quem já vinculou este celular. O servidor só aceita sem
  chave quando o `hwid` já pertence ao mesmo motorista; caso contrário responde
  `409 LICENSE_REQUIRED` e o app pede a chave.
- Ao validar a chave, o app chama `POST /api/v1/auth/license-check` e decide o
  próximo passo:
  - aparelho ainda sem conta → formulário de cadastro (nome, e-mail, WhatsApp,
    usuário e senha);
  - aparelho já vinculado e conta existente → formulário de usuário + senha;
  - aparelho vinculado a outra conta → aviso de conflito (só o ADM desvincula).
- No passo de cadastro aparece o botão **JÁ TENHO CONTA — ENTRAR COM USUÁRIO E
  SENHA**. Ele troca para o login sem perder a chave validada. É o caminho de
  quem reinstalou o app, trocou de celular com a chave liberada pelo ADM ou
  recebeu uma chave nova e já tem conta.
- O login envia `identifier`, `password`, `licenseKey` e `hwid` para
  `POST /api/v1/auth/login`; o servidor vincula a licença e o aparelho à conta
  existente. O botão **NÃO TENHO CONTA — CRIAR COM A CHAVE** volta ao cadastro.
- O campo de chave é **opcional** no app para contas ADM e de teste. Quando
  preenchido, o servidor valida formato/checksum, revogação, expiração e o
  limite de aparelhos (seats).
- `LoginRequestDto` envia:
  - `licenseKey` (quando informada)
  - `hwid` — SHA-256 hex do `ANDROID_ID` (`core/security/DeviceIdentity.kt`),
    usado para vincular a licença ao aparelho.

## 2. Heartbeat e kill-switch

- `AuthRepository.reportHeartbeat()` chama `POST /api/v1/report` a cada ~1 min
  enquanto existe sessão ativa (sessoes de teste `dev-*` ficam de fora).
- A resposta inclui `blocked`, `blockCode` e `blockMessage`.
- Quando `blocked = true`, o app troca a interface inteira pela tela
  `ui/login/AccessBlockedScreen.kt` (cadeado + motivo + código).
- A tela tem **TENTAR NOVAMENTE** (consulta na hora) e **SAIR DA CONTA**.
- Como o heartbeat continua rodando, o app **se desbloqueia sozinho** assim que
  o ADM liberar no painel.
- As rotas de dados do painel respondem `403 BLOCKED` enquanto o acesso estiver
  revogado/suspenso (defesa extra no servidor).

## 3. Motivos de bloqueio tratados

| Código | Situação |
|---|---|
| `LICENSE_REVOKED` | Licença revogada pelo ADM |
| `LICENSE_EXPIRED` | Licença vencida |
| `LICENSE_NOT_FOUND` | Licença removida |
| `DEVICE_NOT_BOUND` / `DEVICE_REVOKED` | Aparelho desvinculado/removido |
| `DEVICE_MISMATCH` | Aparelho vinculado a outra conta |
| `ACCOUNT_DISABLED` | Conta do motorista desativada |
| `SUBSCRIPTION_SUSPENDED` | Assinatura suspensa/cancelada |

## 4. Backend

- O app continua recebendo a URL em runtime (Configurações → "Conexão Backend
  HTTPS") e valida `api/v1/health`.
- Para apontar ao painel, basta colar a URL pública do serviço nesse campo.
- Nenhuma URL foi compilada no APK (continua `usesCleartextTraffic=false`).

## 5. Build

```powershell
gradle :app:assembleDebug
```

APK gerado em `app/build/outputs/apk/debug/app-debug.apk`.

## 6. Download e auto-atualização

- **Painel:** botão “Baixar app” no login e no cabeçalho; o APK é servido por
  `/api/v1/app/latest.apk` (com fallback persistente no Supabase).
- **App:** Configurações → Sistema → **Atualizações do App**.
  - consulta `/api/v1/app/latest` e compara com o `versionCode` instalado;
  - baixa o APK por HTTPS, valida SHA-256 e abre o instalador via `FileProvider`;
  - pede a permissão “Instalar apps desconhecidos” quando necessário.
- Versão atual deste build: `versionCode 273` / `versionName 2.8.22`.
- A release correspondente (`RodaNorte-273.apk`) está publicada no painel.

