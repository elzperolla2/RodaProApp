# Mapeamento app 365 (GitHub) → 441 (APK compilado)

Data: 2026-12-27. Objetivo: listar o que mudou no app Android entre o código
`versionCode 365 / 2.9.74` deste repo e o APK `441 / 3.7.16` publicado no painel,
para reaplicar as mudanças no código e voltar a compilar daqui.

## Método e limitação importante

- APK 441 descompilado com jadx 1.5.3 (`~/workspace/tools/jadx`, saída em
  `/tmp/apk441-jadx`), manifest via `aapt2`, strings do `classes.dex`,
  dependências via `META-INF/*.version`.
- **O APK é build release com R8 (minify + ofuscação).** A maioria das classes
  do app foi renomeada para `defpackage/a`, `b`, `c`... Sobreviveram com nome
  original apenas: DTOs Moshi (e adapters), entidades Room, classes do pacote
  novo `domain/zones`, componentes do manifest e `MainActivity`/`RodaNorteApp`.
- Consequência: dá para mapear com precisão **contratos** (DTOs, endpoints,
  schema Room, manifest, dependências, destinos de navegação, chaves de
  DataStore e textos de UI), mas **não** recuperar o código-fonte das telas
  Compose/ViewModels linha a linha. A reaplicação é reimplementação guiada por
  este mapa + strings de UI + comportamento do painel, não cópia.
- Nenhum segredo do APK foi transcrito aqui (só existência/tipo quando relevante).

## Resumo executivo

| Item | 365 (repo) | 441 (APK) |
|---|---|---|
| versionCode / versionName | 365 / 2.9.74 | 441 / 3.7.16 |
| compileSdk / targetSdk / minSdk | 36 / 36 / 24 | 36 / 36 / 24 (igual) |
| applicationId | `com.aistudio.rodanorte.jiparana` | igual |
| Assinatura | debug.keystore (AI Studio) / release `.jks` | Android Debug (certificado debug) |
| Banco Room | versão 7, 11 tabelas | **versão 8, 14 tabelas** |
| Endpoints `/api/v1` usados | 25 | **35 (10 novos)** |
| Destinos de navegação | 10 | **12 (+ ZoneMap, + AdminConsole)** |
| Classes nomeadas novas | — | **43 arquivos** (21 DTOs/snapshot, 10 de zonas, 3 entidades offline, ZoneStreetMapper e internas) |

Funcionalidades novas identificadas:

1. **Mapa de Zonas** (a maior): zonas vermelhas/verdes desenhadas em mapa
   (osmdroid/OpenStreetMap), perfis de zonas, bloqueio de oferta por
   embarque/desembarque, checagem por coordenada e por rua/número
   (Overpass), tela nova `ZoneMap`.
2. **Política do robô vinda do servidor** (`robot/policy`): trava/destrava,
   delay e jitter efetivos, plano do motorista; cache cifrado local.
3. **Telemetria de ofertas** (`telemetry/offers`): lote de eventos de oferta
   com decisão, resultado, scores e contexto.
4. **Calibração adaptativa/IA**: calibração por contexto (faixa de horário ×
   tipo de dia, multiplicadores), calibração do motorista via IA
   ("Calibrar minha IA", provedor citado na UI) e execução admin.
5. **Console ADM/Dev no app** (`app-admin/console`): tela nova `AdminConsole`
   com status de API, Supabase, catálogo, calibração, telemetria e política.
6. **Foto do motorista** (`driver/photo`): escolher, enviar e baixar foto.
7. **Catálogo de plataformas dinâmico** (`platforms/active` + campos novos):
   logo/ícone, cor, taxa padrão, suporte a robô, regras de parser por plataforma.
8. **Mapa offline**: tabelas `offline_places`, `offline_addresses`,
   `offline_map_meta` (lugares e endereços baixados para uso sem rede).
9. **Diagnóstico de captura/parser**: upload de diagnóstico de parse,
   detecção de loop de captura e flags de relatório (diagnóstico, auto-aceite,
   trava dura do robô).
10. **Busca geográfica no painel** (`geo/search`) e snapshot de telemetria do
    aparelho (bateria, acessibilidade, overlay, root, GPS) no relatório.

## 1. Classes novas (nomeadas, fora JsonAdapters gerados)

### `core/network` — 21 DTOs/snapshot novos

Campos JSON extraídos dos adapters Moshi:

- `AdaptiveCalibrationDto`: `dateKey, phase, sampleSize, multipliers`
- `AdaptiveCalibrationResponseDto`: `label, available, calibration`
- `AdaptiveContextDto`: `timeBlock, dayType, multiplier, label`
- `AdminCalibrationRunRequestDto`: `confirm, dryRun, force`
- `AdminCalibrationRunResponseDto`: `ok, status, error, message`
- `AdminConsoleDto`: `role, generatedAtMs, api, supabase, catalog,
  calibration, telemetry, robotPolicy, effectiveRobotDelayMs, robotUnlocked`
- `CaptureLoopSuspectedRequestDto`: `platformId, fingerprint, occurrences,
  windowMs, originSample`
- `DeviceTelemetrySnapshot`: `manufacturer, model, batteryPct, charging,
  accessibilityOk, overlayOk, isRooted, lat, lng`
- `DriverCalibrationRequestDto`: `confirmTokenSpend`
- `DriverCalibrationResponseDto`: `ok, result, error, message`
- `DriverCalibrationResultDto`: `summary, recommended_mode, reasoning,
  confidence, suggested_target_per_km_brl, suggested_target_per_hour_brl,
  suggested_min_profit_per_ride_brl`
- `DriverPhotoRequestDto`: `photoBase64`
- `GeoSearchItemDto`: `label, lat, lon`; `GeoSearchResponseDto`: `items`
- `ParseDiagUploadRequestDto`: `platformName, packageName, nodesText,
  gateResult, parsed, capturedAtMillis`
- `ReportFlagsDto`: `diagnostic, robotAutoAccept, robotHardLocked`
- `RobotPolicyDto`: `role, robotUnlocked, unlocked, lockReason, reasonCode,
  effectiveRobotDelayMs, effectiveRobotJitterMs, planId, planName,
  planPriorityRank, overrideSource, licenseRobotEnabled, factoryLockedByDefault`
- `RobotPolicyResponseDto`: `policy, generatedAtMs`
- `TelemetryBatchRequestDto`: `events`;
  `TelemetryBatchResponseDto`: `ok, inserted, ignored, total`
- `TelemetryOfferEventDto` (32 campos): `clientEventId, platformSlug,
  platformName, packageName, capturedAtMs, decisionAtMs, executedAtMs,
  offeredFareBrl, offeredPickupKm, offeredTripKm, offeredTotalKm, gpsActualKm,
  etaMin, durationMin, originText, destinationText, originNeighborhood,
  destinationNeighborhood, outcome, accepted, autoAccepted, robotId,
  robotDecision, robotReason, robotDelayPlannedMs, robotDelayAppliedMs,
  contextMultiplier, contextLabel, absoluteScore, contextualScore,
  platformFeePct, offerId`
- `ZoneStreetMapper` (classe ofuscada, internas nomeadas): busca ruas da zona
  via Overpass (`OverpassResponse/Element/Node`, `ZoneIntel`,
  `fetchZoneData`), com User-Agent próprio do app.

### `domain/zones` — pacote inteiro novo (10 classes)

`Zone`, `ZoneType`, `ZoneDirection`, `ZonePoint`, `ZoneShapes`, `ZonePolicy`,
`ZoneProfile`, `StreetNumberRange`, `ZoneEvaluator`, `ZoneCoordinateChecker`
(este com corrotinas paralelas para origem/destino: `checkOffer` resolve
coordenada de embarque e desembarque em paralelo).

Pelas strings de UI: zona tem nome, tipo (bloquear/permitir), direção
(embarque/desembarque/ambos), forma desenhada no mapa, ruas com faixas de
número, perfis alternáveis com limite, ativar/desativar por perfil, rodapé de
status no overlay ("Zonas: ON/OFF"), recusa registrada ("[Zona] Recusada:
local bloqueado / GPS dentro da zona") e modo degradado sem coordenada
("Mapa/Zonas: sem verificação", "regras originais").

### `data/local` — 3 entidades novas

`OfflinePlaceEntity`, `OfflineAddressEntity`, `OfflineMapMetaEntity`
(ver seção Banco).

### Removidas

Nenhuma classe nomeada da 365 sumiu de forma comprovável: DTOs, entidades,
serviços e activities da 365 continuam presentes com o mesmo nome. O restante
está ofuscado, então remoção de classe interna não é detectável por nome.
Sinais de possível remoção/renomeação estão nos endpoints (seção Rede).

## 2. Rede (Retrofit/endpoints)

Novos na 441 (todos já implementados no painel sincronizado — conferido nas
rotas de `painel/server/`):

| Endpoint | Uso |
|---|---|
| `api/v1/adaptive/calibration` | calibração adaptativa por contexto |
| `api/v1/adaptive/calibrate/execute` | executar calibração do motorista |
| `api/v1/app-admin/calibration/run` | rodar calibração (admin, dry-run) |
| `api/v1/app-admin/console` | dados do Console ADM/Dev |
| `api/v1/capture-loop-suspected` | reportar loop de captura |
| `api/v1/driver/photo` | enviar/baixar foto do motorista |
| `api/v1/geo/search` | busca de endereço/lugar no painel |
| `api/v1/platforms/active` | catálogo ativo de plataformas |
| `api/v1/robot/policy` | política/trava do robô |
| `api/v1/telemetry/offers` | lote de telemetria de ofertas |

DTOs existentes que ganharam campos na 441:

- `PlatformsResponseDto`: `catalog_version/catalogVersion, changed, upToDate`
  (catálogo versionado, com checagem de atualização).
- `PlatformLogoDto` (virou item completo do catálogo): `slug, shortCode,
  brandColorHex, presetIcon, logoUrl, iconUrl, defaultFeePct, supportsRobot,
  notificationParserProfile, parserRulesJson, shortName, accentColor,
  isDynamic, cardVariants`.
- `LoginResponseDto`, `ReportResponseDto`, `DriverProfileDto`:
  `robotPolicy, robotUnlocked, effectiveRobotDelayMs, printsEnabled`
  (e `photoBase64` no perfil).
- `ReportRequestDto`: passou a carregar o snapshot do aparelho
  (`manufacturer, batteryPct, charging, accessibilityOk, overlayOk, isRooted,
  lat, lng`) e provavelmente as `ReportFlagsDto`.

Não encontrados nas strings da 441 (existiam na 365): `api/v1/app/latest-dev`
(esperado: é do flavor dev; o APK 441 é prod), `api/v1/auth/password-recovery`
e `api/v1/auth/refresh`. Pode ser remoção, montagem dinâmica da URL ou
ofuscação de constante — **confirmar antes de remover** do código, pois o
painel ainda expõe as três rotas.

URLs externas novas: tiles OpenStreetMap/OpenTopoMap/Wikimedia (mapa de
zonas) e `overpass-api.de` (ruas da zona). As demais (Open-Meteo, Nominatim,
Photon, OSRM, Supabase de descoberta de endpoint) já existiam na 365.

## 3. Banco Room e preferências

- Versão do banco: **7 → 8**, com `MIGRATION_7_8` nova (as migrations 1→7
  continuam presentes).
- Tabelas novas (criadas na migration, com índices):
  - `offline_places(id, name, nameNormalized, category, lat, lng)` +
    índice em `nameNormalized`
  - `offline_addresses(id, streetNormalized, houseNumber, lat, lng)` +
    índice em `streetNormalized`
  - `offline_map_meta(id, centerLat, centerLng, radiusKm, updatedAtMillis,
    placesCount, addressesCount)`
- **As 11 tabelas existentes têm exatamente as mesmas colunas da 365**
  (conferido `CREATE TABLE` a `CREATE TABLE`: journeys, gps_track_points,
  fuelings, rides, neighborhood_rules, vehicle_profiles, maintenance_items,
  maintenance_logs, notifications, mural_posts, driver_expenses).
  Ou seja: reaplicar o schema é só adicionar as 3 tabelas + migration 7→8;
  nenhum dado existente muda de formato.
- DAOs: continuam 10 métodos abstratos no `RodaNorteDatabase`; o acesso às
  tabelas offline provavelmente entrou num DAO existente ou via queries
  diretas — decidir na reaplicação (sugestão: `OfflineMapDao` próprio, o que
  muda a contagem de DAOs mas não o schema).
- DataStores novos (nomes `rodanorte_*`): `rodanorte_zones`,
  `rodanorte_platform_catalog_v4`, `rodanorte_robot_telemetry_v4`,
  `rodanorte_osmdroid`, `rodanorte_overlay_geometry`.
- Chaves de preferência novas prováveis (strings `snake_case` sem equivalente
  na 365): `zones_json`, `zone_profiles_json`, `zone_rules_enabled`,
  `zone_status_footer_enabled`, `enc_robot_policy_v4`,
  `learn_from_rejected_offers`, `use_dynamic_demand_factor`,
  `intelligent_semaphore_mode`, `first_steps_dismissed`,
  `notification_permission_asked`, `platform_selection_configured` e o bloco
  de modo de avaliação `rodapro_evaluation_mode` + metas por faixa
  (`rodapro_short/long/manual_per_km/per_hour`, `rodapro_smart_target_per_km`).

## 4. Telas e navegação

- Destinos novos: **`ZoneMap`** (Mapa de Zonas) e **`AdminConsole`**
  (Console ADM/Dev). Os 10 destinos da 365 continuam.
- Textos de UI novos confirmam telas/seções: Mapa de Zonas com perfis, edição
  de zona (nome, tipo, direção, ruas, tamanho, desfazer ponto), Console
  ADM/Dev (atualizar, dry-run, executar calibração), foto do motorista
  (escolher/enviar/baixar), calibração IA do motorista, banner de trava de
  fábrica do robô na Home, modos de avaliação (manual/aprendizado/híbrido,
  "aprender com ofertas rejeitadas", demanda dinâmica) e ajustes avançados do
  card/overlay.
- Como as classes de UI estão ofuscadas, o desenho exato das telas novas não é
  recuperável do APK; as strings e `testTag`s (ex.: `zone_*`, `admin_console_*`,
  `driver_photo_*`, `eval_*`) servem de roteiro de reimplementação.

## 5. AndroidManifest

**Sem mudanças de componentes nem permissões** em relação à 365:

- Mesmas 13 permissões (internet, rede, biometria, localização coarse/fine,
  overlay, foreground service + specialUse + location, notificações, vibrar,
  ignorar otimização de bateria, instalar pacotes).
- Mesmos componentes do app: `MainActivity` (launcher), `UpdateActivity`,
  `RodaNorteLocationService`, `RodaNorteOverlayService` (specialUse),
  `RodaNorteAccessibilityService`, `FileProvider`.
- Diferenças são só de build: `versionCode 441`, `versionName 3.7.16` e
  entradas geradas por bibliotecas (Firebase AppCheck/AI, Room, startup,
  profileinstaller, Play Core) — as mesmas famílias já presentes na 365.
- Config de acessibilidade e recursos estão com nomes ofuscados no APK;
  nada indica mudança de `accessibility_service_config.xml`, mas isso não é
  comprovável sem o fonte. Manter o da 365.

## 6. Dependências

- Versões AndroidX/Compose/Room/DataStore/Lifecycle/Navigation **idênticas**
  às do `libs.versions.toml` da 365 (Compose BOM 2024.09.00 → UI 1.7.2,
  Material3 1.3.0, Room 2.7.0, DataStore 1.1.7, Lifecycle 2.8.7,
  Navigation 2.8.9, core-ktx 1.18.0, coroutines 1.10.2).
- Novidade: **osmdroid** (mapa de zonas; tiles OSM/OpenTopoMap/Wikimedia e
  store `rodanorte_osmdroid` no APK; a lib foi ofuscada junto com o app, sem
  `META-INF/*.version` próprio — versão exata desconhecida).
- `androidx.security:security-crypto 1.1.0-alpha03` aparece no APK e não está
  declarada na 365; pode ser transitiva ou adição direta. Verificar se algo
  usa `EncryptedSharedPreferences` antes de declarar.
- Sem CameraX, sem Coil, sem Firestore/Auth — igual à 365 (comentadas).

## 7. Segurança/assinatura (observações)

- O APK 441 é assinado com certificado **Android Debug** — ou seja, foi
  compilado como debug pelo AI Studio, não com a chave release `.jks`.
  Para publicar atualização que instale por cima nos aparelhos atuais, o
  próximo APK precisa da **mesma chave debug** (arquivo `debug.keystore` do
  projeto no AI Studio) ou todos desinstalam/reinstalam.
- Existem valores embutidos no APK (URLs, chaves públicas de Firebase/AppCheck
  e afins) — não transcritos aqui. Na reaplicação, manter o padrão atual:
  segredos via `.env`/BuildConfig, nada novo hardcoded.

## 8. Plano de reaplicação priorizado

Estimativas em sessões de trabalho (build + teste incluídos), reaproveitando
os contratos acima e as rotas já prontas no painel.

### Fase A — Contratos e dados (base de tudo) — esforço baixo/médio

1. DTOs novos + campos novos nos DTOs existentes (seção 2). **Baixo.**
2. Endpoints novos no `RodaNorteApiService` + repositório. **Baixo.**
3. Room v8: 3 entidades offline + `MIGRATION_7_8` + DAO. **Baixo.**
   Risco: baixo (schema aditivo; testar migration 7→8 com banco real).
4. DataStores/chaves novas (zonas, catálogo v4, telemetria v4, política do
   robô cifrada). **Baixo/médio.**

### Fase B — Comportamento sem tela nova — esforço médio

5. Política do robô do servidor (buscar, cachear cifrado, aplicar trava,
   delay/jitter, banner na Home). **Médio.** Risco: travar/destravar robô
   errado afeta motoristas — testar contra o painel em canal dev.
6. Telemetria de ofertas (fila local + envio em lote) e diagnóstico
   (parse-diag, loop de captura, flags no relatório). **Médio.**
7. Catálogo de plataformas dinâmico (`platforms/active`, cache v4, logo/cor/
   taxa/parser por plataforma). **Médio.**
8. Calibração adaptativa (contexto/multiplicadores no scorer) e calibração IA
   do motorista. **Médio/alto** (mexe na nota da oferta; validar com testes
   do motor de decisão).

### Fase C — Telas novas — esforço alto

9. Mapa de Zonas completo: dependência osmdroid, `domain/zones`,
   `ZoneStreetMapper` (Overpass), tela `ZoneMap` com desenho/edição/perfis,
   integração com o gate de ofertas e rodapé no overlay. **Alto** (maior item;
   é o coração da 441).
10. Console ADM/Dev (`AdminConsole`). **Médio.**
11. Foto do motorista (UI + upload/download). **Baixo/médio.**
12. Ajustes de UI correlatos (modos de avaliação, banner de trava, first
    steps, permissões). **Médio**, espalhado.

### Fase D — Fechamento

13. Subir `versionCode` para **455+** (acima da 454 instalada no aparelho do
    Eliezer; nunca reutilizar), `versionName` coerente (ex.: 3.7.31).
14. Compilar com a **mesma chave debug** das releases atuais (recuperar o
    `debug.keystore` do AI Studio) e publicar primeiro no canal dev do
    painel; só depois prod.
15. Se a chave não for recuperável: plano B é troca de assinatura com
    desinstalação/reinstalação coordenada dos motoristas — evitar se possível.

### Riscos principais

- **Assinatura**: sem a chave debug atual, nenhuma atualização instala por
  cima (441/454). É o risco nº 1 e independe do código.
- **Fidelidade das telas**: UI ofuscada não é recuperável; reimplementação
  pode divergir em detalhes do que os motoristas usam hoje. Mitigar com as
  strings/testTags deste mapa e validação do Eliezer em canal dev.
- **Motor de decisão**: calibração adaptativa + zonas mudam aceite/recusa do
  robô. Exige testes unitários novos e rollout gradual.
- **Schema**: baixo risco (aditivo), mas migration errada = app não abre.
  Testar 7→8 e instalação limpa.
- **454 > 441**: este mapa cobre até a 441. As mudanças 442→454 continuam
  desconhecidas até extrair o APK 454 do S23 e repetir a comparação —
  recomendado antes da Fase C.
