# Release 308 / 2.9.22 — financeiro e desempenho do leitor

Data: 2026-12-08

## O que entrou

- **Financeiro**: o custo fixo do dia passa a ser debitado por competência de tempo trabalhado
  (`custoFixoDoDia × horasTrabalhadas / horasPlanejadas`, com cap em 1 dia). Antes o dia inteiro
  era debitado no primeiro minuto, produzindo líquido negativo no início do turno.
- **Desempenho do leitor**: uma leitura de árvore por rajada de eventos (settle de 150 ms), regex
  pré-compiladas, orçamento de 600 nós / 120 textos / 16 níveis, cache de rótulo e reciclagem de
  bitmaps na captura.
- Inclui também as correções de robustez já publicadas na 307.

## Build

- `versionCode` **308**, `versionName` **2.9.22**;
- `.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleRelease` → **BUILD SUCCESSFUL**
  (5m39s);
- Testes: **116**, 0 falhas, 0 erros;
- APK: `app/app/build/outputs/apk/release/app-release.apk`;
- Tamanho: **5.391.336 bytes**;
- SHA-256: `21a15de6d2a362fe39d5bb48707a74492e23bcfa0866e88307ab2069c5beb833`;
- Assinatura: `629893e23eddeba08a137321cbb7422852a1885b12e9e42b645714c34ca143a9`.

## Publicação

- `POST /api/admin/releases` com versão 308 → **201**;
- `GET /api/v1/app/latest` → versão 308 / 2.9.22, mesmo tamanho e SHA-256;
- `GET /api/v1/app/latest.apk` → download de 5.391.336 bytes, SHA-256 **MATCH**;
- `persisted=local` / `apkPersisted=false`: backup Supabase desabilitado neste ambiente; APK e
  release ficam no disco local do painel.

## Validação

- Cenário financeiro validado no BlueStacks com cópia do banco e snapshot real: líquido
  **+R$ 8,91** (antes ≈ −R$ 10,25). Ver `docs/evidence/2026-12-08/validacao-bluestacks/`.
- Desempenho no BlueStacks: cold start 1,9 s; p50 5 ms / p90 6 ms / p99 38 ms; app em segundo
  plano com Chrome em foco em 0,0% de CPU; sem crash/ANR. O emulador não mantém serviço de
  acessibilidade de terceiros ativo, então o leitor real não foi exercitado nele.
- **Pendente**: perfil de desempenho no aparelho físico (S22 Ultra) com o serviço de
  acessibilidade ativo, troca para o Google Maps e captura de jank/CPU/ANR.
