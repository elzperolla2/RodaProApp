# Ambiente de desenvolvimento

## Pré-requisitos

| Ferramenta | Versão | Uso |
|---|---|---|
| JDK | 21+ | Build do app (AGP 9.1.1) e testes Robolectric (SDK 36 exige 21) |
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
| `GOOGLE_MAPS_API_KEY` | não | Geocoding/Places opcional para zonas do mapa; sem chave real, o app usa Geocoder Android e OpenStreetMap/Photon |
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

### Flavors: prod (motoristas) e dev (desenvolvedor)

- `prod`: applicationId `com.aistudio.rodanorte.jiparana` — é o que recebe OTA. Release em
  `app\app\build\outputs\apk\prod\release\app-prod-release.apk` (scripts de publicação devem apontar para esse caminho).
- `dev`: applicationId `...jiparana.dev`, instala junto do prod. Loga **offline** com as
  credenciais de teste embutidas (`admin@rodanorte.dev` na aba Administração e
  `master@rodanorte.dev` na aba Motorista, senha `RodaNorte@2026`), sessão sem expiração;
  quando o túnel volta, o master troca a sessão local pelo token real e sincroniza as
  pendências sozinho. Release em `...\dev\release\app-dev-release.apk` — **nunca publicar no
  canal dos motoristas**: o dev tem canal próprio (`/api/v1/app/latest-dev`, tabela
  `app_releases_dev`, arquivos `RodaNorte-DEV-*.apk`) e o `latest`/`latest.apk` ignora esses arquivos.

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
| `RODAPRO_DATA_DIR` | não | Diretório de dados (SQLite + uploads) |
| `RODAPRO_LOG_DIR` | não | Diretório dos logs JSONL do servidor (padrão `painel/data/logs`) |
| `LOG_RETENTION_DAYS` | não | Retenção dos logs em dias (padrão `14`, mínimo `1`, máximo `365`) |
| `BACKUP_DATABASE_URL` | não | Connection string do pooler do Supabase (Postgres) para backup/restore do SQLite e APKs |
| `RESTORE_ON_BOOT` | não | `true` restaura o snapshot mais recente do Supabase ao iniciar |
| `BACKUP_INTERVAL_SECONDS` | não | Intervalo do snapshot automático (padrão `60`) |
| `GEMINI_API_KEY` / `APP_URL` | conforme uso | Recursos de IA e links absolutos |

O runtime do painel é **SQLite**. `BACKUP_DATABASE_URL` serve apenas para o backup no Supabase;
não é o banco principal da aplicação.

### Comandos

```powershell
cd painel
npm install
npm run dev      # Express + Vite em http://localhost:3000
npm run tunnel   # painel + túnel Cloudflare para testar no celular
npm test         # tsx --test tests/rodapro.test.ts tests/nav.test.ts
npm run lint     # tsc --noEmit
npm run build    # vite build -> dist/
npm start        # produção
npm run db:reset # apaga o SQLite local (pede confirmação)
```

### Banco de dados

- **Runtime:** SQLite (`node:sqlite`) em `painel/data/rodapro.db`; uploads em
  `painel/data/uploads/`. O painel **não** usa Postgres como banco principal.
- **Reset local:** `npm run db:reset` apaga `rodapro.db*`; com `-IncludeUploads`, apaga também
  `uploads/`. O script pede confirmação e **não** toca no Supabase. Se `RESTORE_ON_BOOT=true`,
  desative o restore antes, senão o snapshot remoto é restaurado no próximo boot.
- **Supabase (backup):** projeto `rodapro` (ref `grtmwrlmyjstnpptsgjm`, região `sa-east-1`).
  `painel/server/backup.ts` envia snapshots do SQLite para `rodapro_private.backups` e os APKs
  para `rodapro_private.apk_releases`, usando o usuário dedicado `rodapro_backup` (sem acesso ao
  resto do banco). O schema `rodapro_private` não é exposto pela API REST.
- **Schema Postgres futuro:** `painel/db/migrations/001_initial_schema.sql` e `painel/db/seed.sql`
  descrevem uma migração para Postgres, mas **não são aplicados pelo runtime atual**.
- **Credenciais:** a connection string fica apenas em `painel/.env` (ignorado pelo Git). Nunca
  commite esse arquivo. Para rotacionar, altere a senha de `rodapro_backup` no Supabase e atualize
  o `.env`.

### Logs do servidor

- **Formato:** um JSON por linha (`JSONL`) em `painel/data/logs/server-AAAA-MM-DD.jsonl`.
- **Retenção:** 14 dias por padrão; a poda roda no boot e a cada 6 horas.
- **Rotação:** ao passar de 8 MB, o arquivo do dia é renomeado com timestamp.
- **Conteúdo:** método, rota, status, duração, ator, papel, IP e `requestId`. Parâmetros de query
  aparecem apenas pelo nome; senha, token, cookie, chave e corpo de requisição nunca são gravados.
- **Leitura:** **Governança → Auditoria → Servidor** ou `GET /api/admin/logs/server` (ver
  `docs/API.md`).
- **Configuração:** `RODAPRO_LOG_DIR` muda o diretório e `LOG_RETENTION_DAYS` a retenção.
- `painel/data/logs/` é ignorado pelo Git, como todo `painel/data/`. Os testes usam um diretório
  temporário próprio (`painel/data/logs-test/`) e não misturam linhas com os logs reais.

## Túnel local (testar o app fora da rede)

O painel roda na sua máquina e o Cloudflare Tunnel publica uma URL HTTPS temporária para o celular
acessar.

```powershell
cd painel
npm run tunnel
```

O script inicia o painel se necessário, abre o túnel e publica a URL vigente no Supabase
(`public.app_endpoint`). O app lê esse registro no início de cada execução e assume a URL sozinho —
o motorista não digita endereço nenhum. A URL também aparece no terminal para testes com
`GET /api/v1/health`.

- Primeira execução: baixe o binário oficial do `cloudflared` para
  `painel/.tools/cloudflared.exe` (pasta ignorada pelo Git):
  `https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-windows-amd64.exe`.
- A publicação do endereço exige `RODANORTE_ENDPOINT_SECRET` no `painel/.env` (ou no ambiente).
  Sem ele o túnel sobe, mas o app não descobre a URL nova.
- O APK também carrega uma URL de fallback: a chave `RODANORTE_API_BASE_URL` em `app/.env`
  (`app/.env` vence o default do `build.gradle.kts`). Só serve para o app abrir sem depender do
  Supabase; quando o túnel muda, a descoberta do Supabase corrige sozinha.
- A porta vem de `PORT` no `painel/.env` (ou da variável de ambiente); sem ela, usa 3000. O script
  checa o health e aponta o túnel para a mesma porta. Útil quando a 3000 já está ocupada.
- Em desenvolvimento o Vite só aceita hosts conhecidos; `vite.config.ts` libera
  `.trycloudflare.com` para o túnel rápido. Em produção o frontend é servido de `dist/`.
- A URL muda a cada execução. Para uma URL fixa é preciso um túnel nomeado (conta Cloudflare +
  domínio) ou o servidor definitivo.
- O túnel é para desenvolvimento/teste, sem SLA. O painel e os dados continuam na sua máquina;
  o Supabase recebe apenas os snapshots de backup.

### Cloudflare MCP (OpenCode)

O MCP oficial da Cloudflare está configurado em `opencode.json`
(`https://mcp.cloudflare.com/mcp`, OAuth) e autenticado. Ele permite criar e gerenciar túneis, DNS e
zonas. A conta ainda **não tem domínio/zona**, então não há hostname fixo: o túnel rápido
`trycloudflare.com` é a opção atual. Quando um domínio for adicionado à Cloudflare, o túnel nomeado
pode ser criado pelo MCP e usado no lugar do túnel rápido.

## Serviço de rotas (`painel/geo`)

```powershell
cd painel/geo
docker compose up -d
```

Consome ~2 GB de RAM. Alternativas e custos em `painel/geo/README.md` (PC + Cloudflare Tunnel,
Cloud Run, VPS).

O app tenta primeiro `POST /api/v1/geo/address-route` no painel (timeout de 2 s). O painel
geocodifica e calcula a rota usando cache SQLite + OSRM. Se o painel não responder, o app cai
nas APIs públicas Nominatim/Photon/OSRM.

Para priorizar um geocoder próprio e evitar rate limit:

```powershell
cd painel/geo
docker compose up -d geocoder rotas
```

O `geocoder` é um Nominatim local com o extrato Norte do Brasil (~162 MB). O primeiro start
importa e pode levar alguns minutos; depois fica em volume local. No painel:

```powershell
$env:GEO_PREFER_LOCAL = '1'
$env:GEO_NOMINATIM_URL = 'http://localhost:8080'
$env:GEO_OSRM_URL = 'http://localhost:5000'
npm run dev
```

Photon não tem dump pronto só do Brasil; o menor dump público é o do planeta (63 GB comprimido).
Se você montar um Photon próprio, basta definir `GEO_PHOTON_URL=http://localhost:2322`.

Sem geocoder local, o cache do painel já resolve o segundo cálculo do mesmo endereço. O primeiro
endereço novo ainda depende do serviço público.

## Hospedagem

Fase atual: **local + túnel Cloudflare** para testes. O servidor definitivo será escolhido quando o
projeto estiver 100%; a hospedagem anterior foi descartada.

Requisitos de qualquer host escolhido:

- Node.js 24+ e execução de processo persistente (Express).
- Disco persistente apontado por `RODAPRO_DATA_DIR` (SQLite + uploads).
- Health check em `/api/v1/health`.
- Variáveis `ADMIN_PASSCODE` e `LICENSE_SEAL_KEY` definidas e guardadas em local seguro.

## Dados locais do painel (backup)

Tudo fica dentro desta pasta:

- `painel/data/rodapro.db` (+ `-shm`, `-wal`) — base SQLite local;
- `painel/data/uploads/` — capturas de oferta e releases (APKs);
- `painel/data/` é ignorado pelo Git — faça backup periódico em local seguro;
- `painel/server/backup.ts` envia snapshots automáticos ao Supabase
  (`BACKUP_INTERVAL_SECONDS`, padrão 60s) e restaura o mais recente no boot quando
  `RESTORE_ON_BOOT=true`;
- com `RESTORE_ON_BOOT=true`, se o restore falhar ou estourar o timeout, o servidor **não inicia**:
  aborta o boot e registra `backup.restore_failed` no log. Isso evita abrir o SQLite vazio e
  sobrescrever o snapshot remoto bom com uma base nova. Verifique a connection string/Postgres e
  tente de novo; para subir sem restore, use `RESTORE_ON_BOOT=false` de forma consciente;
- operações críticas do painel (publicar release, reset de dados) só confirmam sucesso depois que o
  snapshot pós-operação é gravado; se o backup não confirmar, a resposta é **503** e a operação de
  reset é revertida por transação. Falha de disco ao gravar APK devolve **502**;
- os APKs também são persistidos em `rodapro_private.apk_releases`, então o download sobrevive a um
  disco local apagado.
