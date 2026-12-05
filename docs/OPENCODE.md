# Ambiente OpenCode

Configuração do agente de IA usado no desenvolvimento do RodaNorte. As definições de agentes,
skills e MCPs ficam no escopo global (`~/.config/opencode` e `~/.agents/skills`) para atender
também outros projetos; este documento registra o que é esperado e como verificar.

## Base

- OpenCode 2.4.5 ou superior.
- Plugin `oh-my-opencode-slim` como orquestrador único, preset `opencode-go`.
- Configuração:
  - `~/.config/opencode/opencode.json` — plugin, LSP e MCPs globais.
  - `~/.config/opencode/oh-my-opencode-slim.json` — modelos e agentes do marketplace.
  - `~/.config/opencode/agents/*.md` — agentes customizados do RodaNorte.
  - `~/.config/opencode/skills/<id>/SKILL.md` — skills nativas do RodaNorte.

## Modelos do Slim

| Papel | Modelo | Variante |
|---|---|---|
| orchestrator | `opencode-go/kimi-k3.1-pro` | high |
| oracle | `opencode-go/kimi-k3.1-pro` | max |
| explorer | `opencode-go/glm-5.3-flash` | high |
| fixer | `opencode-go/glm-5.3-flash` | high |
| designer | `opencode-go/kimi-k3.1-pro` | high |
| observer | `opencode/nemotron-3.5-super-vl-free` | high |

## Agentes

Marketplace (habilitados no Slim): `paladin`, `janitor`, `documenter`, `arbiter`, `chronicler`,
`hunter`, `proctor`.

Customizados do RodaNorte:

| Agente | Uso |
|---|---|
| `rodanorte-architect` | Decisões de estrutura, contratos e risco (read-only) |
| `android-engineer` | Implementação em `app/` (Kotlin, Compose, Room) |
| `vision-engineer` | Acessibilidade, parser, gates, overlay e robô de aceite |
| `backend-engineer` | Rotas, SQLite, RBAC, licenças e criptografia do painel |
| `ui-designer` | Telas e componentes do painel React e do app Compose |
| `qa-engineer` | Reprodução de bugs, testes de regressão e verificação |
| `security-auditor` | Revisão de sessão, tokens, uploads, RBAC e privacidade (read-only) |
| `research-agent` | Documentação oficial e APIs atuais (read-only) |

Os agentes customizados negam acesso fora do projeto e leitura de `.env`, keystore e
`local.properties`. `git push`, `reset --hard` e `clean` são negados por padrão.

## Skills

Packs instalados: Matt Pocock, Superpowers, Chris Banes, Supabase, Graphify, UI UX Pro Max,
Addy Osmani, Ponytail e Last30Days.

O gstack não foi instalado: o repositório tem cerca de 299 MB, exige `bun` (ausente neste
ambiente) e seus comandos apontam para `~/.claude/skills`, o que não se aplica ao OpenCode.
A navegação e os testes de interface ficam cobertos pelo MCP `playwright`.

No Windows, o carregador procura o nome exato `SKILL.md`. Se um pack for copiado como
`skill.md` (minúsculo), renomeie o arquivo; caso contrário a skill não aparece em `/api/skill`.

Skills nativas do projeto:

| Skill | Uso |
|---|---|
| `rodanorte-architecture` | Mapa do monorepo, fronteiras e invariantes |
| `rodanorte-vision-engine` | Pipeline de ofertas, gates e overlay |
| `rodanorte-business-rules` | Licenças, RBAC, rentabilidade e sync |
| `rodanorte-offline-sync` | Room, pendências, idempotência e recuperação |
| `rodanorte-android` | Build, versão, assinatura, Compose e testes |
| `rodanorte-quality-control` | Definição de pronto, evidência e higiene de git |

## MCPs

| Servidor | Escopo | Situação |
|---|---|---|
| `context7` | global | conectado |
| `gh_grep` | global | conectado |
| `mobile` | global | conectado (requer `adb` para device) |
| `playwright` | global | conectado (headless) |
| `youtube-transcript` | global | conectado |
| `github` | projeto | conectado, token em `~/.secrets/github-token` |
| `git` | projeto | conectado, `uvx mcp-server-git` restrito a `C:\Projeto RodaNorte` |
| `browse` | global | conectado ao Chrome real via extensão |
| `azure` | global | conectado; requer autenticação Azure antes de consultar ou criar recursos |
| `supabase` | projeto | conectado |
| `cloudflare` | projeto | precisa de login OAuth |
| `sentry` | global | conectado |
| `exa` | global | desabilitado até definir `EXA_API_KEY` |
| `render` | global | desabilitado até definir `RENDER_API_KEY` |
| `tailscale` | global | conectado (nodes locais; CLI em `C:\Program Files\Tailscale`; toolsets `local-status` e `local-serve`) |

Para autenticar OAuth, rode `/mcps` no OpenCode e escolha o servidor. Para habilitar Exa/Render,
defina a variável de ambiente e remova `"disabled": true` do servidor correspondente em
`~/.config/opencode/opencode.json`. Segredos nunca entram em arquivo versionado.

## Verificação

```powershell
npx oh-my-opencode-slim doctor
opencode mcp list
```

Também é possível conferir agentes e skills pela API local:

```powershell
opencode api get /api/agent
opencode api get /api/skill
```

## Regras

- O orquestrador é o Slim; não instale um segundo orquestrador concorrente.
- Nenhum MCP de produção recebe credencial em texto puro; use `{env:...}` ou `{file:...}`.
- Agentes read-only não editam arquivos: `rodanorte-architect`, `security-auditor`, `research-agent`.
- O repositório continua sendo a fonte de verdade; agente nenhum pode alterar `applicationId`,
  `signingConfigs` ou `versionCode` por conta própria.
