# AGENTS.md

Instruções para agentes de IA que trabalharem neste repositório. Leia antes de editar.

## Regra máxima

**Nunca leia, copie, execute ou grave nada fora desta pasta.** Nenhuma tarefa justifica acessar
`Desktop\RodaNorte`, o perfil do Windows ou qualquer caminho externo. Se algo parecer faltar,
pare e pergunte — não vá procurar em outro lugar.

## Contexto

RodaPro/RodaNorte: app Android (motorista) + painel web/API (operação), para Ji-Paraná/RO.
Monorepo em dois projetos independentes: `app/` (Gradle/Kotlin) e `painel/` (Node/React/Express).
O painel roda em SQLite local; o Supabase é apenas backup (snapshots do SQLite e APKs).

Este projeto é **autossuficiente**: tudo que ele usa está dentro desta pasta. Não leia nem grave
fora dela. A única exceção é `~/.secrets/github-token`, usado apenas pelo OpenCode.

## Mapa rápido

| Caminho | O que é |
|---|---|
| `app/app/src/main/java/com/example/` | Código Kotlin do app |
| `app/app/build.gradle.kts` | Versão, SDK, assinatura, dependências |
| `app/gradle/libs.versions.toml` | Version catalog |
| `app/docs/` | Mapeamento funcional e integração |
| `painel/server/app.ts` | Todas as rotas HTTP |
| `painel/server/crypto.ts` | Licenças, tokens Ed25519, hashing |
| `painel/shared/rodapro.ts` | Tipos, RBAC e cálculos compartilhados (front, back e testes) |
| `painel/src/` | Frontend React |
| `painel/scripts/tunnel.ps1` | Painel local + túnel Cloudflare |
| `painel/db/` | Schema Postgres futuro (não usado em runtime) |
| `docs/` | Arquitetura, API, ambiente, convenções |

## Regras invioláveis

1. **Não altere** `signingConfigs` nem a atribuição de `signingConfig` em `app/app/build.gradle.kts`
   sem pedido explícito — o AI Studio depende delas.
2. **Não altere** `applicationId` (`com.aistudio.rodanorte.jiparana`) — quebra instalação e
   atualização dos aparelhos existentes.
3. **`versionCode` só cresce.** Nunca reutilize nem diminua.
4. **Nunca** versione `.env`, `.jks`, `.keystore`, `local.properties`, `painel/data/`.
5. Não apague `painel/data/` sem confirmação — contém a base SQLite, uploads e releases do painel.
6. Textos de UI e documentação em **português**; identificadores de código em inglês.

## Comandos

```powershell
# App (a partir de app/)
.\gradlew.bat :app:assembleDebug
.\gradlew.bat test
.\gradlew.bat lint

# Painel (a partir de painel/)
npm install
npm run dev
npm run tunnel
npm test
npm run lint
npm run build
```

## Invariantes de arquitetura

- Regra de negócio pura fica em `domain/` (app) e não depende de Android.
- Acesso a rede só via `core/network` (Retrofit/OkHttp); nada de HTTP ad-hoc em telas.
- Estado de tela em ViewModel + `UiState` imutável; Composable não acessa repositório direto.
- No painel, toda rota nova do app entra em `/api/v1`, autenticada por token Ed25519.
- Persistência: Room (app) e SQLite (painel). Postgres/Supabase é apenas backup; não troque o
  banco de runtime nem introduza outro banco sem discussão.

## Lacunas conhecidas (não “conserte” sem alinhar)

- App chama `/api/v1/admin/*` (overview, drivers, mural, capture-policy) e o painel não implementa.
  Ver `docs/API.md`.
- `namespace = com.example` divergente do `applicationId`.
- Hospedagem definitiva ainda não definida; a fase atual é local + túnel Cloudflare.

## Definição de pronto

Antes de dizer que terminou: build passa, testes/lint passam, docs afetadas atualizadas
(`docs/API.md` para contratos, `docs/AMBIENTE.md` para ambiente) e `git status` sem segredos ou
artefatos.
