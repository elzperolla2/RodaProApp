# Ambiente de desenvolvimento

## Pré-requisitos

| Ferramenta | Versão | Uso |
|---|---|---|
| JDK | 17+ | Build do app Android (AGP 9.1.1) |
| Android Studio | recente, com SDK 36 | App, emulador, inspeção |
| Node.js | 24+ | Painel (`engines` em `painel/package.json`) |
| npm | incluso no Node | Dependências do painel |
| Docker | opcional | Serviço de rotas (`painel/geo`) |
| Git | 2.40+ | Versionamento |

O projeto tem `.node-version` em `painel/` — com `fnm`/`nvm`, use a versão indicada.

## App Android

### Variáveis (`app/.env`)

O plugin *Secrets Gradle* lê `app/.env` (fallback `app/.env.example`). Nunca versione o `.env`.

| Variável | Obrigatória | Descrição |
|---|---|---|
| `GEMINI_API_KEY` | sim | Chave da API Gemini usada pelo Firebase AI |
| `RODANORTE_API_BASE_URL` | não | Sobrescreve a URL base do backend no build |
| `KEYSTORE_PATH` | só release | Caminho do `.jks` de assinatura |
| `STORE_PASSWORD` | só release | Senha do keystore |
| `KEY_PASSWORD` | só release | Senha da chave |

Em desenvolvimento o build usa `app/debug.keystore` (senha `android`), já ignorado pelo Git.

### Comandos

```powershell
cd app
.\gradlew.bat :app:assembleDebug
.\gradlew.bat test
.\gradlew.bat lint
```

APK: `app\app\build\outputs\apk\debug\app-debug.apk`.

### Emulador de referência

O mapeamento funcional em `app/docs/mapeamento-app-2.0.md` foi feito no AVD `rn_test`
(Android 15 / API 35, 1080x2400 @420dpi). O mesmo AVD serve para reproduzir as telas.

## Painel

### Variáveis (`painel/.env`)

Copie de `painel/.env.example`. Nunca versione o `.env`.

| Variável | Obrigatória | Descrição |
|---|---|---|
| `ADMIN_PASSCODE` | não | Senha mestra do painel; vazia → fluxo de primeiro acesso do Super Admin |
| `LICENSE_SEAL_KEY` | recomendada | Chave (hex de 32 bytes ou passphrase) para selar licenças com AES-256-GCM |
| `ED25519_PRIVATE_KEY_PEM` | recomendada | Chave privada Ed25519 (PEM) para assinar tokens do app; sem ela, o servidor gera e persiste um par |
| `RODAPRO_DATA_DIR` | não | Diretório de dados (SQLite + uploads). Usado no Render |
| `DATABASE_URL` | não | Conexão Postgres; sem ela, usa SQLite local |
| `GEMINI_API_KEY` / `APP_URL` | conforme uso | Recursos de IA e links absolutos |

### Comandos

```powershell
cd painel
npm install
npm run dev      # Express + Vite em http://localhost:3000
npm test         # tsx --test tests/rodapro.test.ts
npm run lint     # tsc --noEmit
npm run build    # vite build -> dist/
npm start        # produção
```

### Banco de dados

- **Local:** SQLite em `painel/data/rodapro.db` (ignorado pelo Git). Uploads em `painel/data/uploads/`.
- **Produção:** PostgreSQL; aplicar `painel/db/migrations/001_initial_schema.sql` e
  `painel/db/seed.sql`.
- **Backup:** `painel/server/backup.ts` cobre a base local. Para produção, use o backup do provedor.

## Serviço de rotas (`painel/geo`)

```powershell
cd painel/geo
docker compose up -d
```

Consome ~2 GB de RAM. Alternativas e custos em `painel/geo/README.md` (PC + Cloudflare Tunnel,
Cloud Run, VPS). Não roda no plano free do Render.

## Deploy (Render)

Blueprint em `painel/render.yaml`, serviço `painel-rodapro`, região `oregon`, health check
`/api/v1/health`. Instruções completas em `painel/docs/DEPLOY-RENDER.md`.

Pontos de atenção:

- Plano free → disco efêmero: SQLite e uploads somem a cada deploy/restart/spin-down.
- Para persistir, mude para plano pago e anexe disco em `RODAPRO_DATA_DIR`.
- `ADMIN_PASSCODE` e `LICENSE_SEAL_KEY` são gerados pelo Render (`generateValue: true`); guarde-os.

## Dados herdados (backup)

A cópia local mais antiga do painel está em
`Desktop\RodaNorte\Painel-RodaPro\`, incluindo:

- `data/rodapro.db` (+ `-shm`, `-wal`) — base SQLite com dados reais;
- `data/uploads/` — capturas de oferta e releases (ex.: `RodaPro-241.apk`).

Nada disso foi copiado para este repositório (é ignorado pelo Git). Faça backup em local seguro
antes de remover a pasta antiga.
