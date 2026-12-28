# Arquitetura

## Visão geral

```
                    ┌──────────────────────────────┐
                    │   App Android (motorista)    │
                    │   Kotlin + Jetpack Compose    │
                    └──────────────┬───────────────┘
                                   │ HTTPS (JSON, Bearer Ed25519)
                                   ▼
┌──────────────────────────────────────────────────────────────┐
│  Painel RodaPro (Node >= 24)                                 │
│                                                              │
│  React 19 + Vite  ──▶  Express 4  ──▶  node:sqlite        │
│  (src/)                (server/)       (painel/data/)      │
│                              │                             │
│                              ├──▶ Serviço de rotas (geo/) │
│                              │      OSRM + OpenStreetMap  │
│                              ├──▶ Gemini API               │
│                              └──▶ Supabase (backup/APKs)   │
└──────────────────────────────────────────────────────────────┘
```

Dois artefatos independentes, no mesmo repositório:

- `app/` — aplicativo Android do motorista (Gradle, módulo `:app`).
- `painel/` — painel administrativo web e a API REST que o app consome.

## App Android

| Pacote | Responsabilidade |
|---|---|
| `ui/` | Telas Compose: `login`, `home`, `sections` (métricas, corridas, financeiro, radar), `admin`, tema e componentes |
| `domain/` | Regras puras: `financial` (heatmap, metas, projeções), `rides` (semáforo, parser de ofertas, robô), `journey`, `maintenance` |
| `data/` | `local` (Room, DataStore) e `repository` (Auth, DriverOperations) |
| `core/` | `network` (Retrofit/OkHttp, HTTPS, clima, rotas), `security` (Keystore, HWID, sessão), `update`, `ai` (Gemini + App Check) |
| `service/` | Serviços em background: overlay flutuante, acessibilidade (leitura de ofertas), localização, notificações |

### Dados e segurança no app

- **Room** guarda corridas, abastecimentos, jornadas e sessões do dia; **DataStore** guarda
  preferências (overlay, robô, configuração de veículo).
- **Android Keystore** cifra segredos de sessão (`KeystoreCryptoManager`, `SecureSessionStore`).
  O acesso é sempre por usuário e senha; não há login biométrico (recurso removido em 2.9.6).
- **HWID**: SHA-256 do `ANDROID_ID` (`DeviceIdentity`), enviado no login para vincular a licença
  ao aparelho.
- **Rede**: toda comunicação é HTTPS; `usesCleartextTraffic=false`. A URL base vem do
  `BuildConfig.RODANORTE_API_BASE_URL` (definida no build, sem padrão) e pode ser
  trocada só nos fluxos de login/administração; Ajustes → Minha conta e aplicativo mostra o estado.
- **Atualização**: `AppUpdateManager` consulta `/api/v1/app/latest`, baixa o APK por HTTPS,
  valida SHA-256 e abre o instalador via `FileProvider`.

## Painel

### Frontend (`painel/src`)

React 19 + TypeScript + Tailwind v4, tema escuro. Páginas em `src/pages/` (Dashboard, Drivers,
Licenses, Devices, Offers, Captures, Financeiro, Mural, Platforms, Logs, AppConfig, Admins, Login),
layout em `src/components/ShellLayout.tsx` e cliente HTTP em `src/lib/api.ts`.

### Código compartilhado (`painel/shared`)

`rodapro.ts` concentra tipos, RBAC, formatadores e o cálculo de rentabilidade usados pelo
frontend (`src/`), pelo backend (`server/`) e pelos testes. Não importe de `server/` nem de `src/`
dentro desse arquivo.

### Backend (`painel/server`)

| Módulo | Responsabilidade |
|---|---|
| `app.ts` | Rotas Express: `/api/admin/*` (painel) e `/api/v1/*` (app) |
| `db.ts` | Acesso a dados SQLite (`node:sqlite`); não usa Postgres |
| `crypto.ts` | Licenças (Crockford Base32 + checksum), AES-256-GCM, Ed25519, scrypt |
| `seed.ts` | Dados iniciais do painel |
| `geo.ts` | Integração com o serviço de rotas |
| `backup.ts` | Snapshot do SQLite + APKs no Postgres do Supabase |

### Persistência

- **SQLite** (`node:sqlite`) em `painel/data/rodapro.db` — banco de runtime, com uploads em
  `painel/data/uploads/`. `painel/data/` é ignorado pelo Git.
- **Supabase (Postgres)** — apenas backup/recuperação: snapshots do SQLite em
  `rodapro_private.backups` e APKs em `rodapro_private.apk_releases`, via `BACKUP_DATABASE_URL`.
  O painel não lê nem escreve dados operacionais diretamente no Supabase.
- **Schema Postgres futuro** — `painel/db/migrations/001_initial_schema.sql` e `painel/db/seed.sql`
  descrevem uma migração futura; não são usados pelo runtime atual.

### Segurança do painel

- Sessão por cookie `httpOnly` (`ra_admin`), com verificação CSRF e rate limiting.
- Senhas com `scrypt` + salt de 16 bytes.
- **Licenças**: chave `RA-XXXXX-XXXXX-XXXXX-XXXXX-XXXXX`; só o hash SHA-256 e a versão selada
  (AES-256-GCM) são persistidos.
- **Tokens do app**: Ed25519 (rotativos), expostos via `/api/v1/public-key` para validação.
- **RBAC**: `super`, `admin`, `operator`, `finance`, `support`, `whitelabel`; auditoria em
  `panel_logs`.
- Captura de prints bloqueada por padrão (`diagnostic_on = false`), liberada por aparelho.

## Serviço de rotas (`painel/geo`)

OSRM + OpenStreetMap em Docker, sem dependência do Google. Serve para calcular se a próxima
corrida está no caminho ("robô engatilhado"). Requer ~2 GB de RAM e é hospedado separadamente
do painel. Ver `painel/geo/README.md`.

## Fluxos principais

### Login, licença e bloqueio

1. App envia `user`/`password`, `licenseKey` (opcional) e `hwid` para `/api/v1/auth/login`.
2. Servidor valida credenciais, formato/checksum da licença, revogação, expiração e limite de
   aparelhos, e devolve os tokens Ed25519.
3. O app faz heartbeat em `/api/v1/report` a cada ~1 minuto.
4. Se a resposta vier `blocked=true`, o app troca a interface por `AccessBlockedScreen`; as rotas
   de dados respondem `403 BLOCKED`. Ao liberar no painel, o app se desbloqueia sozinho no próximo
   heartbeat.

Códigos de bloqueio e demais rotas: [API.md](API.md).

### Sincronização

O app envia dados locais (Room) para o painel por `POST /api/v1/journeys/sync`,
`/fuelings/sync` e `/rides/sync`, e recebe configuração, mural, notificações e plataformas.

## Dívidas técnicas conhecidas

1. `namespace = com.example` no Gradle enquanto o `applicationId` é
   `com.aistudio.rodanorte.jiparana` — pacotes Kotlin ainda em `com.example`.
2. Endpoints `/api/v1/admin/*` chamados pelo app não existem no painel.
3. Hospedagem definitiva ainda não definida; a fase atual é local + túnel Cloudflare.
4. Sem suíte de testes de UI ponta a ponta; testes cobrem domínio (Kotlin) e API (Node).
