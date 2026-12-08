# Painel reformulado, auditoria e logs de servidor — 2026-12-08

## O que foi entregue

### Navegação

- Árvore **grupos → módulos** centralizada em `painel/src/lib/nav.ts`, com RBAC por papel.
- Sidebar desktop com grupos recolhíveis (preferência salva em `localStorage`) e destaque do
  módulo ativo.
- Celular: barra inferior com quatro atalhos + **Mais** (abre o menu completo em drawer).
- Busca de módulos no cabeçalho e atalho **Ctrl+K**.
- Breadcrumb “Grupo / Módulo” no cabeçalho.
- Grupos vazios desaparecem conforme o papel do administrador.

### Auditoria e logs

- Logs de servidor em JSONL por dia (`painel/data/logs/server-AAAA-MM-DD.jsonl`).
- `requestId` por requisição (`X-Request-Id`), ator, papel, IP, status e duração.
- Nenhum corpo de requisição, senha, token, cookie ou chave é gravado; parâmetros aparecem
  apenas pelo nome.
- Poda no boot e a cada 6 h; retenção padrão de 14 dias (`LOG_RETENTION_DAYS`).
- Diretório configurável por `RODAPRO_LOG_DIR`.
- Tela **Governança → Auditoria** com abas **Banco (auditoria)** e **Servidor**, filtros por
  nível/janela/texto, contadores, auto-refresh de 10 s e exportação JSONL.
- Testes usam `painel/data/logs-test/` e removem o diretório no fim, sem misturar linhas com os
  logs reais.

### Correções de bugs encontradas na auditoria

| Bug | Sintoma | Correção |
|---|---|---|
| Versão do app | Painel mostrava `2.8.55` para a release 306 (real: `2.9.20`) | `formatAppVersion`/`inferVersionNameFromChangelog` no domínio compartilhado; `/api/v1/app/latest` e `/api/admin/config` devolvem `versionName`/`version_name` |
| Paginação inválida | `?page=abc` virava `NaN` no SQLite e derrubava rotas com 500 | `queryInt`/`bodyInt` normalizam página, tamanho e limites em todas as rotas afetadas |
| Logs poluídos | Cada tecla na busca de servidor disparava uma requisição | Busca aplicada com debounce de 400 ms ou Enter |
| Assets no log | CSS/JS do Vite entravam no JSONL | Filtro de extensões e prefixos de desenvolvimento no `requestLogger` |
| Fontes bloqueadas | CSP bloqueava `fonts.googleapis.com`; painel caía no fallback | `style-src` e `font-src` liberam apenas os domínios do Google Fonts |
| Turnos órfão | Página existia, mas não estava no roteador nem no menu | `shift-history` ligado em `App.tsx` e no grupo Financeiro |
| Testes no log real | `npm test` gravava requisições em `painel/data/logs` | Diretório de log isolado por execução de teste |

## Verificação

```text
npm test        23/23 testes, 0 falhas
npm run lint    exit 0 (tsc --noEmit)
npm run build   exit 0 (dist/assets/index-CBsxpE6q.js, 485,79 kB)
```

Validação no navegador (Playwright, 1440×900 e 390×844):

- login, dashboard, grupos/submenus, busca Ctrl+K e navegação para Turnos;
- drawer mobile e barra inferior;
- Auditoria → Servidor com 300 linhas, retenção de 14 dias e exportação habilitada;
- `/api/v1/app/latest` responde `version: 306` e `versionName: "2.9.20"`.

## Evidências

| Arquivo | Tela |
|---|---|
| `01-visao-geral-desktop.png` | Dashboard em 1440×900 |
| `02-auditoria-servidor.png` | Auditoria → Servidor |
| `03-busca-ctrl-k.png` | Busca de módulos (Ctrl+K) |
| `04-visao-geral-celular.png` | Dashboard em 390×844 |
| `05-menu-celular.png` | Drawer completo no celular |
| `06-turnos.png` | Histórico de Turnos acessível pelo menu |
| `07-motoristas-celular.png` | Motoristas em 390×844 |
| `08-auditoria-servidor-celular.png` | Auditoria → Servidor em 390×844 |

## Pendências conhecidas (não alteradas nesta rodada)

- O app chama `/api/v1/admin/*` (overview, drivers, mural, capture-policy) e o painel não
  implementa essas rotas. Decisão de contrato continua pendente (ver `docs/API.md`).
- `namespace = com.example` divergente do `applicationId` `com.aistudio.rodanorte.jiparana`.
- Corrida manual com `auto_accepted = 1` em `startRideEndWatch()` (bug conhecido do app,
  fora do escopo do painel).
- Hospedagem definitiva ainda não definida; fase atual é local + túnel Cloudflare.
