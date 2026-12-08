# Ajuste 307 / 2.9.21 — robustez de erros no app

Data: 2026-12-08

## O que mudou

- Política de captura ADM reverte estado local e mostra erro quando o servidor não confirma
  (antes anunciava sucesso mesmo em falha).
- Sincronização de pendências isola cada registro: um erro não interrompe os demais e o app
  informa “sincronização parcial” com a quantidade que ficou na fila.
- Fila de prints ganha dead-letter após 12 tentativas (metadados limitados a 100), limpeza de
  JSON corrompido, retorno booleano no `enqueue` e logs de descarte/retenção.
- Instalador de atualização distingue `Started`, `PermissionRequired` e `Failed`; a tela não
  manda mais conceder “apps desconhecidos” quando o problema é outro.
- Sync de fundo e `HomeViewModel` registram/exibem falhas em vez de engolir resultados.

Sem mudanças em regras de aceite, notas, gates, filtros ou cálculo financeiro.

## Build

- `versionCode` **307**, `versionName` **2.9.21**;
- `.\gradlew.bat :app:testDebugUnitTest` → **114 testes**, 0 falhas, 0 erros;
- `.\gradlew.bat :app:lintDebug` → exit 0;
- `.\gradlew.bat :app:assembleRelease` (R8) → exit 0;
- APK: `app/app/build/outputs/apk/release/app-release.apk`;
- Tamanho: **5.391.336 bytes**;
- SHA-256: `0b7af0088bf62f8ee0c5401b2a2b27659ad0cb0f8e6f61138b70147b65ccef46`;
- Assinatura: `629893e23eddeba08a137321cbb7422852a1885b12e9e42b645714c34ca143a9`.

## Publicação

- `POST /api/admin/releases` com versão 307 → **201**;
- `GET /api/v1/app/latest` → versão 307, mesmo tamanho e SHA-256;
- `GET /api/v1/app/latest.apk` → download de 5.391.336 bytes, SHA-256 **MATCH**;
- `persisted=local` / `apkPersisted=false`: o backup Supabase não está habilitado neste ambiente;
  o APK e a release estão no disco local do painel (`painel/data/`).

## Limitações

- Validação em aparelho físico não executada nesta estação; o emulador Android 15
  (`emulator-5554`) permanece disponível.
- A política de captura continua dependendo do endpoint `/api/v1/admin/capture-policy`, que o
  painel ainda não implementa (lacuna de contrato registrada em `docs/API.md`). Com o servidor
  real, a UI agora mostra a falha em vez de fingir sucesso.
