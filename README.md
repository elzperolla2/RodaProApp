# RodaPro / RodaNorte

Plataforma de gestão para motoristas de aplicativo em Ji-Paraná / Rondônia, composta por um
**app Android** para o motorista e um **painel web + API** para a operação.

> Este repositório começou em 04/12/2026 a partir do conteúdo de `Desktop\RodaProApp`.
> O histórico anterior era compartilhado com a pasta de usuário do Windows e não existe mais;
> o painel foi recuperado da cópia local em `Desktop\RodaNorte\Painel-RodaPro`.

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
| Painel (back) | Node.js >= 24, Express 4, `pg` (Postgres), `node:sqlite` (fallback local), scrypt, Ed25519, AES-256-GCM |
| Rotas/geo | OSRM + OpenStreetMap em Docker |
| Deploy | Render (`painel/render.yaml`), plano free |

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
npm test                             # testes da API
npm run lint                         # tsc --noEmit
npm run build                        # build de produção em dist/
```

Sem `DATABASE_URL`/Postgres configurado, o painel usa o SQLite local em `painel/data/rodapro.db`
(ignorado pelo Git).

## Estado atual e pendências

- **Sem remoto Git.** Os repositórios no GitHub foram apagados em 04/12/2026 e ainda não há um
  novo `origin`. Este repositório é a fonte da verdade.
- **Painel em produção:** `https://painel-rodapro.onrender.com` (Render, plano free). O disco é
  efêmero: SQLite e uploads são perdidos em deploy/restart.
- **Integração incompleta:** o app chama `/api/v1/admin/*` (`overview`, `drivers`, `mural`,
  `capture-policy`) e o painel só expõe `/api/admin/*`. Ver [docs/API.md](docs/API.md).
- **Dados do painel antigo:** a base SQLite e os uploads ficaram em
  `Desktop\RodaNorte\Painel-RodaPro\data\` e **não** foram copiados para cá. Faça backup antes de
  apagar essa pasta.
- **Credenciais de debug** (`master`/`admin`) estão documentadas em `app/docs/` e devem ser
  trocadas antes de qualquer release pública.

## Documentação

| Documento | Conteúdo |
|---|---|
| [docs/ARQUITETURA.md](docs/ARQUITETURA.md) | Componentes, camadas, fluxo de dados e segurança |
| [docs/API.md](docs/API.md) | Contrato entre app e painel, rotas, licenças e bloqueios |
| [docs/AMBIENTE.md](docs/AMBIENTE.md) | Pré-requisitos, variáveis de ambiente, portas e deploy |
| [docs/CONVENCOES.md](docs/CONVENCOES.md) | Git, commits, versionamento, estilo e definição de pronto |
| [app/docs/mapeamento-app-2.0.md](app/docs/mapeamento-app-2.0.md) | Mapa funcional das telas do app |
| [app/docs/integracao-painel-app-2.0.md](app/docs/integracao-painel-app-2.0.md) | Notas da integração 2.0 |
