# Sincronização e backup por motorista

## Decisão de arquitetura

O runtime continua sendo **Room no Android + SQLite no painel**. O Supabase
continua apenas como backup de desastre do SQLite do painel. Não foi criado um
segundo banco central nem um dual-write.

O isolamento por motorista é feito pelo token Ed25519 do app: o servidor usa
sempre `req.appUser.sub`; `driverId` nunca é aceito no corpo ou na query.

## Rotas novas

Todas exigem `requireAppToken`, `denyIfBlocked`, `v1Limiter` e token de
motorista (`portalType === 'DRIVER'`).

| Rota | Função |
|---|---|
| `GET /api/v1/backup` | Devolve o snapshot mais recente do motorista autenticado. |
| `PUT /api/v1/backup` | Grava snapshot completo (máx. 8 MB) com `clientUpdatedAt`; reenvio antigo recebe 409. |
| `POST /api/v1/shifts/close` | Grava um pacote imutável do turno em `driver_shift_closures`; não substitui o snapshot. |

O `GET /backup` responde com `Cache-Control: private, no-store`.

## Tabelas

### `driver_snapshots`

Uma linha por motorista:

- `driver_id` (PK, FK para drivers, cascade)
- `schema_version`
- `reason`
- `snapshot_json`
- `client_updated_at`
- `updated_at`

### `driver_shift_closures`

Uma linha por turno fechado:

- `id` (PK)
- `driver_id`
- `journey_local_id`
- `summary_json`
- `snapshot_json`
- `closed_at`
- `created_at`

O índice único `(driver_id, journey_local_id)` torna o reenvio idempotente.
Cada motorista mantém os 30 fechamentos mais recentes.

## Snapshot do app

`AccountSnapshot` contém:

- jornadas;
- corridas **REGISTRADAS**;
- ofertas **TOCADAS enquanto houver turno aberto** (voltam na restauração);
- abastecimentos;
- despesas;
- perfil do veículo;
- bairros;
- manutenção (itens e registros);
- configurações de avaliação/robô/overlay, metas, horário silencioso e
  plataformas monitoradas.

Não contém tokens, senha, licença, Keystore ou estado de sessão.

As ofertas tocadas só saem do pacote quando o turno é encerrado. O painel
continua guardando todas as ofertas em `rides` indefinidamente para
monitoramento e base de aprendizado, mesmo depois da limpeza local.

## Frequência

- Heartbeat/kill-switch: 1 minuto (leve, sem catálogo/histórico).
- Dados pendentes, catálogo, mural e notificações: **5 minutos** enquanto o app
  está ativo.
- Encerramento de turno: imediato, com retry na fila de 5 minutos.
- Alterações de configuração: marcam backup pendente e entram no próximo ciclo.
- Recomendação para segundo plano: WorkManager de 15 minutos com backoff e
  restrição de rede. O ciclo de 5 minutos não deve rodar com app fechado.

## Encerramento de turno

1. A jornada é finalizada e `dayViewStartMillis` avança.
2. O app tenta sincronizar corridas, jornadas e abastecimentos pendentes.
3. O pacote do turno é enviado para `driver_shift_closures`.
4. O snapshot completo é enviado para `driver_snapshots`.
5. Só depois dos 2xx as ofertas TOCADAS com `syncStatus = SYNCED` são apagadas
   do histórico local.
6. Se faltar internet, as pendências permanecem em `DaySessionStore` e o ciclo
   de 5 minutos tenta de novo.

As corridas REGISTRADAS permanecem no histórico e alimentam o financeiro.

## Restauração

1. Login concluído.
2. O app consulta `GET /api/v1/backup`.
3. Se a conta ainda não tem snapshot (contas antigas), o servidor monta um
   snapshot de recuperação a partir de `rides` REGISTRADAS, **TOCADAS de turnos
   abertos**, `journeys` e `fuelings`.
4. Se já existe snapshot gravado, o servidor ainda acrescenta ao retorno as
   TOCADAS do turno aberto que estiverem faltando em `rides` — assim um snapshot
   antigo não faz o histórico desaparecer.
5. Ao abrir o app com turno aberto, uma importação única por turno traz do
   snapshot as TOCADAS que estiverem faltando localmente (dedupe por horário +
   plataforma + valor). O marcador `touched_import_journey_id` impede que uma
   tocada apagada de propósito volte a cada abertura.
6. Se o banco local estiver vazio (reinstalação), o snapshot é gravado em uma
   transação Room.
7. Configurações são reaplicadas, mas `autoAcceptEnabled` é forçado para
   `false`.
8. Se o banco local já tiver corridas/jornadas/abastecimentos/despesas, a
   restauração completa é ignorada para não duplicar (a importação de TOCADAS
   acima continua valendo).

## Limitações e riscos conhecidos

- A identidade de sincronização ainda é `(driver_id, localId)`. Uma
  reinstalação sem backup restaurado pode reiniciar IDs e sobrescrever registros
  antigos. A correção definitiva é `clientId` UUID por registro, com revisão e
  tombstones.
- A fila de fechamento pendente ainda é uma chave por motivo, não uma outbox
  com várias linhas. Vários turnos offline podem perder o pacote anterior.
- O snapshot completo fica em uma única linha e tem retenção de 7 dias no
  desenho alvo; a retenção ainda não foi implementada.
- O schema Postgres (`painel/db/migrations/001_initial_schema.sql`) ainda não
  contém RLS nem as novas tabelas. O runtime atual é SQLite; antes de expor
  Postgres/PostgREST é obrigatório adicionar políticas RLS.
- `backup.ts` passou a validar TLS (`rejectUnauthorized: true`). O backup global
  ainda contém segredos no SQLite; separar as chaves para um secret manager é a
  próxima etapa.
