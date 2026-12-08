# Auditoria de erros e correções — 2026-12-08

Rodada de auditoria focada em caminhos de erro, falhas silenciosas e perda de dados no app
Android e no painel. O levantamento inicial apontou 20 achados confirmados
(3 críticos, 7 altos, 9 médios e 1 baixo). Este documento registra o que foi corrigido,
como foi verificado e o que permanece pendente por decisão de produto.

## Correções críticas

### 1. Restore/backup podia sobrescrever o snapshot bom

- `painel/server/backup.ts` passou a devolver resultados discriminados
  (`disabled | no_snapshot | restored | failed | timeout`) em vez de um booleano ambíguo.
- `painel/server.ts` aborta o boot quando `RESTORE_ON_BOOT=true` e o restore falha ou estoura o
  timeout, registrando `backup.restore_failed`. Antes, o servidor subia com SQLite vazio e o
  snapshot automático podia substituir o backup remoto íntegro.
- Operações críticas do painel (release e reset) só respondem sucesso depois de confirmar o
  snapshot pós-operação; caso contrário devolvem 503.

### 2. Reset de dados sem atomicidade

- O reset roda em transação com checagem de `sqlite_master`, rollback em falha e registro de
  `skipped` no log.
- Falha de snapshot durante o reset desfaz a operação e devolve 503. Nada é apagado pela metade.

### 3. Release respondia 201 sem persistir o APK

- `POST /api/admin/releases` agora devolve 502 quando `saveReleaseApk` falha e 503 quando o
  snapshot não confirma. O 201 deixou de ser otimista.
- O download `/api/v1/app/latest.apk` devolve 503 quando o arquivo não existe e não pôde ser
  restaurado do backup, em vez de responder erro genérico.

## Correções altas

- **capture-policy (app):** `AdminViewModel` fazia atualização otimista e, em falha, anunciava
  sucesso. Agora reverte o estado local/config e mostra a mensagem real do erro.
- **AppConfig (painel):** a tela renderizava formulário vazio quando a configuração falhava.
  Agora tem estado `loading | ready | error`, banner com retry e `fieldset disabled` fora de
  `ready`; o salvar é bloqueado sem configuração válida.
- **RidesData (painel):** falha ao buscar configuração ou custo/km inválido zerava o custo.
  Agora a atualização é abortada, o valor anterior é preservado e há banner de erro com retry.
- **Sync parcial (app):** `flushPendingToServer` marcava sucesso mesmo quando itens individuais
  falhavam e uma exceção interrompia os demais. O envio agora é isolado por registro
  (`runCatching`), devolve `synced/failed` e o feedback distingue sincronização parcial de
  sucesso. Mural/notificações também deixaram de falhar em silêncio.
- **Fila de prints (app):** adicionado dead-letter após `MAX_JOB_ATTEMPTS` (12), com metadados
  limitados a 100 arquivos, além de limpeza de JSON corrompido e log de retenção.
- **`enqueue` silencioso (app):** `PrintUploadQueue.enqueue` devolve `Boolean` e loga falha de
  disco; o serviço de acessibilidade registra quando o print não entrou na fila.
- **Update install (app):** `AppUpdateManager.install` devolve resultado discriminado
  (`Started | PermissionRequired | Failed`). `UpdateActivity` e `AppUpdateSettingsCard` não
  confundem mais “sem permissão” com falha de FileProvider/instalador.

## Correções médias

- **LogsPage:** falha de auditoria/servidor agora tem estado de erro com retry (antes virava
  “nenhum log encontrado”). Auto-refresh silencioso não apaga o conteúdo em erro transitório.
- **Dashboard:** falha em `/stats` ou `/overview` deixava o loading perpétuo. Agora os KPIs
  mostram “Falha ao carregar”, há banner com retry e o feed vazio explica a indisponibilidade.
- **ShiftHistory:** corrida de respostas obsoletas resolvida com `useRef` de request id; a falha
  ao carregar motoristas deixou de ser silenciosa e ganhou retry.
- **Mural/Captures:** falha no seletor de motoristas agora é visível e recuperável; no Mural o
  broadcast continua disponível.
- **Express 4:** todas as rotas async passaram por `asyncHandler`, eliminando rejeições não
  tratadas que derrubavam o processo.
- **Geo:** falha de provedor deixou de ser reportada como “endereço não encontrado”; rotas de
  geocodificação/planejamento devolvem 503 `GEO_INDISPONIVEL` com cache local preservado.
- **Entradas numéricas:** `queryInt`/`bodyInt` rejeitam `NaN` e valores fora da faixa em vez de
  gravar `null`/zero silenciosamente.

## Verificação

Painel (`painel/`):

- `npm test` → **23/23** passando, 0 falhas;
- `npm run lint` (`tsc --noEmit`) → exit 0;
- `npm run build` (Vite) → exit 0.

App (`app/`):

- `.\gradlew.bat :app:testDebugUnitTest` → **114 testes**, 0 falhas, 0 erros;
- `.\gradlew.bat :app:lintDebug` → exit 0;
- novos testes em `PrintUploadQueueTest`: dead-letter após 12 tentativas e `enqueue=false`
  quando o disco recusa o trabalho.

Não houve validação visual em aparelho físico nesta rodada; o emulador Android 15
(`emulator-5554`) permanece disponível.

## Pendências e decisões

- **Rotas `/api/v1/admin/*`:** o app chama `overview`, `drivers`, `mural` e `capture-policy`,
  mas o painel não as implementa (autenticação de app é token Ed25519, diferente do cookie do
  painel). Continua sendo uma lacuna de contrato que exige alinhamento antes de implementar.
- **Corrida com `auto_accepted = 1`:** `startRideEndWatch()` ainda pode registrar aceite manual
  como automático. O comportamento não foi alterado nesta rodada.
- **Auditoria de segurança:** o subagente dedicado não concluiu por limite do provedor; a
  revisão de segurança da reformulação do painel ainda precisa ser feita.
