# RodaPro / RodaNorte

Plataforma de gestão para motoristas de aplicativo em Ji-Paraná / Rondônia, composta por um
**app Android** para o motorista e um **painel web + API** para a operação.

> Repositório criado em 04/12/2026. O projeto é **autossuficiente**: app, painel e documentação
> vivem apenas nesta pasta, sem depender de caminhos externos.

## Estrutura

```
RodaProApp/
├── app/                 # Projeto Android (Gradle). O módulo do aplicativo é app/app/
│   ├── app/             # Código-fonte Kotlin, recursos, testes
│   ├── docs/            # Mapeamento funcional e integração app <-> painel
│   └── gradle/          # Version catalog (libs.versions.toml)
├── painel/              # Painel web (React 19) + API (Express) + SQLite/Postgres
│   ├── src/             # Frontend React (páginas, componentes, tema)
│   ├── server/          # Backend Express (db, crypto, geo, backup)
│   ├── shared/          # Tipos, RBAC, formatadores e cálculos usados por front, back e testes
│   ├── db/              # Schema PostgreSQL e seed
│   └── geo/             # Serviço de rotas próprio (OSM + OSRM, Docker)
├── docs/                # Documentação do projeto (este diretório)
├── opencode.json        # Configuração dos MCPs do OpenCode (sem segredos)
├── AGENTS.md            # Regras para agentes de IA que trabalharem aqui
└── .gitignore
```

## Stack

| Camada | Tecnologias |
|---|---|
| App | Kotlin 2.2, Jetpack Compose, Material 3, Room, Retrofit + OkHttp + Moshi, DataStore, Biometric, Firebase AI (Gemini) + App Check, AGP 9.1.1 |
| Painel (front) | React 19, TypeScript, Vite 8, Tailwind CSS v4, Lucide, Motion |
| Painel (back) | Node.js >= 24, Express 4, `node:sqlite` (runtime), `pg` (backup no Supabase), scrypt, Ed25519, AES-256-GCM |
| Rotas/geo | OSRM + OpenStreetMap em Docker |
| Persistência | SQLite local + backup automático no Supabase (Postgres) |
| Hospedagem | Local + túnel Cloudflare (servidor definitivo depois) |

Detalhes em [docs/ARQUITETURA.md](docs/ARQUITETURA.md).

## Como rodar

### App Android

Pré-requisitos: JDK 17+, Android Studio com SDK 36 e um emulador ou aparelho.

```powershell
cd app
.\gradlew.bat :app:assembleDebug     # APK em app/build/outputs/apk/debug/app-debug.apk
.\gradlew.bat test                   # testes unitários/Robolectric
```

Antes do primeiro build, crie `app\.env` (não versionado) com `GEMINI_API_KEY`. As variáveis de
assinatura (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) são opcionais em desenvolvimento.

### Painel

Pré-requisitos: Node.js 24+ e npm.

```powershell
cd painel
npm install
Copy-Item .env.example .env          # preencha o que precisar
npm run dev                          # painel em http://localhost:3000
npm run tunnel                       # painel + URL temporária para testar no celular
npm test                             # testes da API
npm run lint                         # tsc --noEmit
npm run build                        # build de produção em dist/
npm start                            # produção (cross-platform)
npm run db:reset                     # apaga o SQLite local (pede confirmação)
```

Sem `BACKUP_DATABASE_URL`, o painel funciona normalmente e não envia backup. Com a variável
configurada, o SQLite é copiado para o Supabase a cada 60s e restaurado no boot quando
`RESTORE_ON_BOOT=true`. O Supabase é backup, não o banco principal.

Para testar no celular fora da rede local, `npm run tunnel` abre uma URL
`https://*.trycloudflare.com`; cole-a em Configurações → Conexão Backend no app. Detalhes em
[docs/AMBIENTE.md](docs/AMBIENTE.md).

## Estado atual e pendências

- **Remoto Git:** `elzperolla2/RodaProApp` (privado). `main` é a linha estável; cada mudança é
  commitada e enviada ao `origin`.
- **Hospedagem do painel:** fase atual é local + túnel Cloudflare; o servidor definitivo será
  escolhido quando o projeto estiver 100%.
- **Backup:** snapshots do SQLite e APKs são enviados ao Supabase (`rodapro_private`) a cada 60s.
  A connection string fica só em `painel/.env`, nunca no Git.
- **Integração incompleta:** o app chama `/api/v1/admin/*` (`overview`, `drivers`, `mural`,
  `capture-policy`) e o painel só expõe `/api/admin/*`. Ver [docs/API.md](docs/API.md).
- **Dados locais do painel:** ficam em `painel/data/` (SQLite + uploads), ignorados pelo Git.
  Faça backup periódico dessa pasta.
- **Credenciais de debug** (`master`/`admin`) estão documentadas em `app/docs/` e devem ser
  trocadas antes de qualquer release pública.

## Documentação

| Documento | Conteúdo |
|---|---|
| [docs/ARQUITETURA.md](docs/ARQUITETURA.md) | Componentes, camadas, fluxo de dados e segurança |
| [docs/API.md](docs/API.md) | Contrato entre app e painel, rotas, licenças e bloqueios |
| [docs/AMBIENTE.md](docs/AMBIENTE.md) | Pré-requisitos, variáveis, portas, túnel local e backup |
| [docs/CONVENCOES.md](docs/CONVENCOES.md) | Git, commits, versionamento, estilo e definição de pronto |
| [docs/OPENCODE.md](docs/OPENCODE.md) | Agentes, skills, modelos e MCPs do ambiente de IA |
| [app/docs/mapeamento-app-2.0.md](app/docs/mapeamento-app-2.0.md) | Mapa funcional das telas do app |
| [app/docs/integracao-painel-app-2.0.md](app/docs/integracao-painel-app-2.0.md) | Notas da integração 2.0 |
