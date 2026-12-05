# Integração app 2.0 ↔ Painel RodaPro 2.0

Documento curto do que foi ligado no app para conversar com o painel novo
(`elzperolla2/Painel-RodaPro`).

## 1. Login: usuário + senha + chave de licença

- Tela de login (`ui/login/LoginScreen.kt`) agora tem três campos:
  - **Usuário ou e-mail**
  - **Senha**
  - **Chave de licença** (`RA-XXXXX-XXXXX-XXXXX-XXXXX-XXXXX`) — exibida no
    portal do Motorista.
- O campo de chave é **opcional** no app (contas ADM e contas de teste não usam
  licença). Quando preenchido, o servidor valida formato/checksum, revogação,
  expiração e o limite de aparelhos (seats).
- `LoginRequestDto` passou a enviar:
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
- Para apontar ao painel novo no Render, basta colar a URL pública do serviço
  (`https://painel-rodapro.onrender.com`, por exemplo) nesse campo.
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
- Versão atual deste build: `versionCode 205` / `versionName 2.0.5`.
- A release correspondente (`RodaPro-205.apk`) está publicada no painel.

