# API — contrato entre app e painel

Base: URL pública do painel, definida no build em `RODANORTE_API_BASE_URL` (sem padrão). Todas as
rotas são HTTPS e trafegam JSON. O app lê a URL de `BuildConfig.RODANORTE_API_BASE_URL` e permite
troca manual apenas nos fluxos de login/administração (validada via `GET /api/v1/health`); nos Ajustes (7 grupos, 457) o grupo 7 mostra o estado da conexão, sem editor de URL.

Autenticação do app: token Ed25519 no header `Authorization: Bearer <token>`, validado com a
chave publicada em `GET /api/v1/public-key`. Autenticação do painel: cookie `httpOnly` `ra_admin`
+ CSRF.

## Rotas do app (`/api/v1`)

### Sessão e licença

| Método | Rota | Descrição |
|---|---|---|
| POST | `/auth/login` | Login com `user`/`password`, `hwid` e `licenseKey` (opcional). Sem chave, só aceita aparelho já vinculado à conta; aparelho novo/desvinculado recebe `409 LICENSE_REQUIRED` |
| POST | `/auth/refresh` | Renova tokens Ed25519 |
| POST | `/auth/logout` | Encerra a sessão |
| POST | `/auth/register` | Cadastro de motorista a partir de `licenseKey`, `hwid`, `fullName`, `email`, `phone` (WhatsApp com DDD, obrigatório), `username` (único) e `password`; ao concluir, vincula licença + aparelho + motorista, cria os vínculos com o catálogo ativo de plataformas e devolve a sessão |
| POST | `/auth/password-recovery` | Recuperação de senha |
| POST | `/auth/reset-access` | Desativado (403): o desvínculo do aparelho é exclusivo do ADM no painel |
| POST | `/auth/license-check` | Valida licença sem autenticar; devolve `deviceConflict` e `deviceOwner` se o HWID já pertence a outra conta |
| POST | `/activate` | Ativação inicial do aparelho |
| GET | `/driver/me` | Perfil do motorista autenticado |

### Operação

| Método | Rota | Descrição |
|---|---|---|
| POST | `/report` | Heartbeat (~1 min); devolve `blocked`, `blockCode`, `blockMessage` e `robotEnabled` |
| POST | `/journeys/sync` | Sincroniza jornadas locais; campos aditivos opcionais `totalPausedMillis`, `gpsDistanceKm`, `distanceSource` e `fixedDailyCostBrl` são gravados e nunca apagados por reenvio antigo sem eles (COALESCE) |
| POST | `/fuelings/sync` | Sincroniza abastecimentos; campos opcionais `fuelType`, `stationName`, `isElectricCharge` e `journeyLocalId` são gravados e preservados em reenvio antigo sem eles (COALESCE) |
| POST | `/rides/sync` | Sincroniza corridas; envia `rideState` e grava `status=tocada` para oferta detectada e `aceita` após confirmação (upsert idempotente por `driverId + localId`) |
| GET | `/backup` | Restaura o último backup do motorista autenticado: `{ schemaVersion, reason, snapshot, clientUpdatedAt, updatedAt }`, ou 404 `{ error: "Nenhum backup encontrado." }` |
| PUT | `/backup` | Grava o backup do motorista: `{ schemaVersion? (inteiro ≥ 1, padrão 1), reason? (padrão "auto"), snapshot (objeto ou string JSON de objeto), clientUpdatedAt? (epoch ms) }`; upsert por `driverId` do token, limite de 8 MB; se `clientUpdatedAt` for informado e o backup já gravado for mais novo (`client_updated_at` maior), devolve 409 `{ error: "Backup mais novo já existe." }` e não altera nada; devolve `{ ok, updatedAt }` |
| POST | `/shifts/close` | Fecha o turno: `{ journeyLocalId?, summary? (objeto), snapshot? (objeto ou string JSON) }`; cria uma linha de histórico em `driver_shift_closures` (não altera o backup de `/backup`); devolve `{ ok, updatedAt }` |
| POST | `/offer` | Envia captura de oferta (offline por padrão; exige `diagnostic_on`) |
| POST | `/captures` | Envia print do card (oferta/pós-aceite) para o painel; CSV/print é usado só para cadastro/validação de plataforma |
| POST | `/platform-candidates` | Envia um card de package ainda não cadastrado (`packageName`, `appLabel`, texto, valores e print opcional). O app não mostra overlay nem registra corrida nesse caso: apenas envia o candidato para o ADM cadastrar a plataforma |
| GET | `/mural` | Mural de recados |
| GET | `/notifications` | Notificações |
| GET | `/platforms` | Catálogo dinâmico de plataformas. Com token de motorista, devolve só as habilitadas para ele em **Motoristas → Plataformas**; sem token devolve o catálogo ativo inteiro |
| POST | `/ai/offer-extract` | Extração assistida por IA (NVIDIA NIM) do texto da oferta; retorna somente `extraction` + `injecao`, nunca decisão de aceite; limite de 40/hora/motorista |
| GET | `/health` | Health check (sem autenticação) |
| GET | `/public-key` | Chave pública Ed25519 |

### Geo e rotas

| Método | Rota | Descrição |
|---|---|---|
| GET | `/geo/health` | Saúde do serviço de rotas |
| GET | `/geo/search` | Busca de endereço |
| GET | `/geo/route` | Rota entre dois pontos |
| POST | `/geo/address-route` | Rota por endereço (geocodifica + OSRM/cache) |
| POST | `/geo/plan` | Planejamento de rota |
| POST | `/geo/enroute` | Verifica se um ponto está no caminho |

Se todos os provedores de geocodificação/rota falharem (rede externa indisponível), as rotas
`/geo/search`, `/geo/address-route` e `/geo/plan` devolvem **503**
`{ error: "GEO_INDISPONIVEL" }` em vez de tratar a falha como “endereço não encontrado”. O app deve
oferecer nova tentativa; cache local continua válido.

### Distribuição do app

| Método | Rota | Descrição |
|---|---|---|
| GET | `/app/latest` | Metadados da última versão (`versionCode`, `versionName`, URL, SHA-256) |
| GET | `/app/latest.apk` | Download do APK publicado; devolve **503** se o arquivo sumiu do disco e não pôde ser restaurado do backup |
| GET | `/download/apk` | Atalho de download usada pelo painel |

## Rotas do painel (`/api/admin`)

| Método | Rota | Descrição |
|---|---|---|
| GET | `/auth-status` | Verifica se há sessão ativa / primeiro acesso |
| GET | `/me` | Dados do administrador logado |
| POST | `/bootstrap` | Criação do Super Admin no primeiro acesso |
| POST | `/login` | Login do painel (cookie `ra_admin`) |
| POST | `/logout` | Encerra a sessão |

O CRUD operacional (motoristas, licenças, aparelhos, ofertas, configuração do app, logs) é exposto
pelas demais rotas de `/api/admin/*` implementadas em `painel/server/app.ts`. Destaques:

- `POST /api/admin/drivers` exige `fullName`, `username` único, `email`, `phone` (WhatsApp com DDD)
  e `password`.
- `DELETE /api/admin/drivers/:id` apaga a conta (somente Super Admin/Admin): remove corridas,
  ofertas, dispositivos e tokens em cascata e devolve a licença para `unused`.
- `GET /api/admin/drivers/options` retorna `id`, `full_name` e `username` para o seletor de prints.
- `GET /api/admin/drivers/:id/platforms` lista o catálogo ativo com `enabled` por motorista;
  `PUT /api/admin/drivers/:id/platforms` recebe `{ platformIds: [...] }` e salva a seleção.
  Plataforma nova nasce desligada para todos: só aparece no app do motorista depois que o ADM
  marca e salva em **Motoristas → Plataformas**. O app recarrega no próximo heartbeat (~1 min).
- O catálogo restaurado (Uber, 99, inDrive, La Move, RápidoCar, Urban66 e Urbano Norte) é
  habilitado uma única vez para os motoristas existentes; packages duplicados são desativados
  sem apagar o histórico.
- `GET /api/admin/captures?driverId=...` só devolve os prints do cliente escolhido no painel;
  sem `driverId` (ou `all`) a UI agrupa por motorista.
- `DELETE /api/admin/captures` apaga todos os prints e candidatos de plataforma (botão
  “Apagar todos” em Prints).
- `GET /api/admin/platforms/captured-candidates` lista os packages detectados e ainda não
  cadastrados, com amostra do texto e imagem; `POST /api/admin/platforms` cria a regra.
- `GET /api/admin/platform-candidates/:id/image` serve o print de um candidato.
- `robotEnabled` é definido na geração da licença; login, registro e heartbeat devolvem o
  valor. Sem robô, o app esconde Robô & Filtros, não auto-aceita e não exibe a bolha.
- `GET /api/admin/rides-data` inclui `status` e `ride_state`; a UI separa **Aceitas**,
  **Tocadas / não aceitas** e **Visão total**.
- `POST /api/admin/offers/calc` e `/policy` continuam existindo para configuração, mas a edição de
  custo/R$/km/R$/h saiu da tela de Ofertas.

## Heartbeat e bloqueio

`POST /api/v1/report` é chamado a cada ~1 minuto enquanto houver sessão ativa (sessões de teste
`dev-*` são ignoradas). A resposta pode trazer `blocked=true` com um dos códigos:

| Código | Situação |
|---|---|
| `LICENSE_REVOKED` | Licença revogada pelo ADM |
| `LICENSE_EXPIRED` | Licença vencida |
| `LICENSE_NOT_FOUND` | Licença removida |
| `DEVICE_NOT_BOUND` / `DEVICE_REVOKED` | Aparelho desvinculado ou removido |
| `DEVICE_MISMATCH` | Aparelho vinculado a outra conta |
| `ACCOUNT_DISABLED` | Conta do motorista desativada |
| `SUBSCRIPTION_SUSPENDED` | Assinatura suspensa/cancelada |

Enquanto bloqueado, as rotas de dados respondem `403 BLOCKED`. O app permanece consultando o
heartbeat, então o desbloqueio feito no painel é aplicado automaticamente.

## Atualização do APK

1. O build é publicado no painel (upload de release).
2. O app consulta `/api/v1/app/latest`, compara `versionCode` e baixa o APK.
3. O download é validado por SHA-256 antes de abrir o instalador (`FileProvider`).

O nome de exibição (`versionName`, ex.: `2.9.21`) é inferido do início do changelog da release;
sem changelog versionado, cai na faixa do `versionCode` (251–285 → `2.8.x`, 286+ → `2.9.x`).

## Auditoria e logs

A tela **Governança → Auditoria** tem duas fontes complementares, ambas exigindo a permissão
da seção `logs`.

### Auditoria do banco (`GET /api/admin/logs`)

Mutações administrativas persistidas em `panel_logs`.

| Parâmetro | Padrão | Descrição |
|---|---|---|
| `page` / `pageSize` | `1` / `25` | Paginação (máximo 100); valores inválidos caem no padrão |
| `actor` | — | Filtra pelo nome do ator (LIKE) |
| `action` | — | Filtra pela ação (LIKE), ex.: `driver.update` |
| `from` / `to` | — | Data ISO (`YYYY-MM-DD`); `to` inclui o dia inteiro |

Resposta: `{ items, total, page, pageSize }`.

### Logs do servidor (`GET /api/admin/logs/server`)

Lê os arquivos JSONL de runtime (`server-YYYY-MM-DD.jsonl`), do mais novo para o mais antigo.

| Parâmetro | Padrão | Descrição |
|---|---|---|
| `level` | `all` | `info`, `warn`, `error` ou `all` |
| `q` | — | Busca em evento, mensagem, rota, ator e `requestId` |
| `sinceMinutes` | `1440` (24 h) | Janela máxima de 7 dias |
| `limit` | `200` | Máximo de 500 linhas |

Resposta: `{ items, files, truncated, generatedAt, retentionDays }`.

Cada linha é um JSON independente:

```json
{"ts":"2026-12-08T05:37:04.152Z","level":"info","event":"http.request","requestId":"a1b2c3d4","method":"GET","path":"/api/v1/health","queryKeys":[],"status":200,"durationMs":4.1,"actor":"anon","ip":"127.0.0.1","bytes":80}
```

- Eventos: `http.request`, `http.slow` (acima de 1 s), `http.unhandled_error`, `server.start`,
  `app.created` e `server.error` (falha não tratada também registrada na auditoria do banco).
- `queryKeys` guarda apenas os **nomes** dos parâmetros, nunca os valores; corpo, senha, token,
  cookie e chave são omitidos ou marcados como `[redacted]`.
- Toda resposta traz `X-Request-Id` para correlacionar a linha de log com o erro mostrado na tela.

## Divergência conhecida (ação necessária)

O app declara endpoints administrativos que **não existem** no painel atual:

| Chamado pelo app | Existe no painel? |
|---|---|
| `GET /api/v1/admin/overview` | não |
| `POST /api/v1/admin/drivers` | não |
| `POST /api/v1/admin/mural` | não |
| `POST /api/v1/admin/capture-policy` | não |

O painel expõe essas funções em `/api/admin/*` (uso do navegador, com cookie). Para o app, é
preciso decidir entre:

- criar os endpoints `/api/v1/admin/*` autenticados por token Ed25519 com papel de administrador, ou
- remover a tela de administração do app e apontar o ADM para o painel web.

Referência de implementação: `app/app/src/main/java/com/example/core/network/RodaNorteApiService.kt`.
