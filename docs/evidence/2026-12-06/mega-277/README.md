# Mega atualização — APK 277 / 2.8.26

## Entregue nesta rodada

### Seis categorias

`PÉSSIMA`, `RUIM`, `MÉDIA`, `BOA`, `EXCELENTE` e `EXTRAORDINÁRIA`.

- Nota 0–100: 0–24 Péssima, 25–47 Ruim, 48–66 Média, 67–81 Boa,
  82–91 Excelente, 92–100 Extraordinária.
- Faixas de valor bruto por km: <1,30 Péssima; 1,30–2,19 Ruim;
  2,20–2,49 Média; 2,50–2,99 Boa; 3,00–3,49 Excelente; 3,50+ Extraordinária.
- Prejuízo nunca é BOA ou superior; valor abaixo do mínimo não sobe por tempo
  curto; R$/km usa embarque + viagem; EXTRAORDINÁRIA exige nota ≥92, valor
  ≥3,50/km e lucro/margem altos.

### Filtros do robô

Configurações → Robô & Filtros de Corrida → Regras:

- nota mínima de aceite;
- limites próprios de embarque (km/min), R$/km, lucro/hora e lucro por corrida;
- nota mínima do passageiro;
- bloqueio de bairros RUIM e não mapeados;
- exigência de distância/tempo completos;
- regra própria por plataforma (Uber, 99, RápidoCar, Urbano Norte, Urban66,
  La Move, inDrive);
- salvar configurações.

A central de Custos e Avaliação continua sendo a fonte das faixas financeiras;
os filtros do robô só decidem o aceite.

### Backup e turno

- Backend: `driver_snapshots` e `driver_shift_closures`; GET/PUT
  `/api/v1/backup`, POST `/api/v1/shifts/close`.
- Snapshot versionado com perfil, configurações, jornadas, corridas
  REGISTRADAS, abastecimentos, despesas, veículo e bairros.
- Restauração somente em banco vazio; auto-aceite é forçado para desligado.
- Encerramento de turno envia pacote e snapshot; TOCADAS só são removidas
  localmente após 2xx, e o painel mantém a base de aprendizado.
- Fila de retry em `DaySessionStore` para turno/backup; sincronização de dados a
  cada 5 minutos com o app ativo (heartbeat de kill-switch continua em 1 min).

### Overlay

Diagnóstico (read-only) encontrou:

1. screenshot com `Bitmap.copy` + JPEG + Base64 na main thread;
2. captura disparada antes do card;
3. consulta de 200 corridas por oferta para baseline;
4. 3 leituras de DataStore por oferta;
5. settle de 150 ms + retry de 300 ms em cards que ainda estão montando.

Aplicado nesta rodada:

- screenshot em executor de IO dedicado;
- captura movida para depois do post do card;
- baseline de 200 corridas removido do caminho crítico;
- mural/catálogo/pendências separados do heartbeat de 1 min e rodando a cada
  5 min;
- nenhuma chamada de rede nova no caminho de exibição.

Ainda não foi feita medição real antes/depois com Perfetto/logcat; a evidência
é o diagnóstico estático e as mudanças de código.

## Testes

- Android: **91 testes JVM, 0 falhas**; `lint`, `assembleDebug` e
  `assembleRelease` passaram.
- Painel: **15 testes, 0 falhas**; `tsc` e build passaram.
- Testes novos: seis faixas, prejuízo, embarque, dados incompletos, filtros
  próprios, regra por plataforma e round-trip do snapshot.
- Emulador: filtros do robô e regra por plataforma renderizados; corrida
  simulada BOA 93 com motivo na expansão.

## Evidências

- `01-robo-filtros.png` — nota mínima, limites próprios, passageiro e bairros.
- `02-robo-plataforma.png` — regra individual por plataforma.

## Release

- **277 / 2.8.26**
- `RodaNorte-277.apk` — 19.017.918 bytes
- SHA-256: `b5236d8196ac6ad039d122511d6a0939381dacd5faedfc6739238219d5d70c45`
- Publicada no painel em 06/12/2026.

## Pendências declaradas

- **Identidade de sync**: ainda é `(driver_id, localId)`. Reinstalação sem
  backup restaurado pode colidir com IDs antigos. Próximo passo: `clientId`
  UUID por registro, revisão/tombstones.
- **Fechamento diário**: endpoint/tabela e tela de fechamento do dia ainda não
  implementados; o encerramento de turno já está pronto.
- **Vários turnos offline**: a fila de pendências usa uma chave por motivo;
  uma outbox Room com várias linhas é o próximo passo.
- **Sincronização com app fechado**: o ciclo de 5 min roda com app ativo.
  WorkManager de 15 min com backoff é a recomendação para segundo plano.
- **RLS/Postgres**: o runtime é SQLite; o schema Postgres ainda não tem as
  novas tabelas nem políticas RLS. Não expor Postgres/PostgREST antes disso.
- **Medição do overlay**: comparar P50/P90/P99 e primeiro frame com Perfetto
  antes/depois em aparelho real.
- **Restauração completa**: contrato e serialização testados; falta teste de
  reinstalação real com dois usuários e troca de conta.
