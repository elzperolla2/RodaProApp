# Release 309 / 2.9.23 — desempenho do leitor (S22 Ultra)

Data: 2026-12-08

## O que entrou

- **Desempenho do leitor de ofertas**:
  - `isInteractive`/`isKeyguardLocked` pagas apenas quando a leitura realmente vai acontecer (antes eram duas chamadas de sistema em **cada** evento, inclusive nos descartados pelo teto).
  - Teto de varredura da árvore por pacote: 250 ms → **700 ms**.
  - Sinal rápido (valor + distância no evento): 120 ms → **300 ms** (não varre a árvore a cada frame de contador animado).
  - Sem releituras repetidas (120 ms + 240 ms) em tela normal de plataforma (mapa, início, carteira, corrida em andamento): o retry só vale quando há sinal de oferta.
  - `notificationTimeout` do serviço de acessibilidade: 250 ms → **400 ms**.
- Mantém o rateio do custo fixo pelas horas trabalhadas da 308.

## Build

- `versionCode` **309**, `versionName` **2.9.23**;
- `.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleRelease` → **BUILD SUCCESSFUL** (5m27s);
- Testes: **116**, 0 falhas, 0 erros;
- R8 minify: verde;
- APK: `app/app/build/outputs/apk/release/app-release.apk`;
- Tamanho: **5.391.340 bytes**;
- SHA-256: `9a14357a38ca662e4a27e1df399b289b7318b206c4d398648d901ab9daf25463`;
- Assinatura: `629893e23eddeba08a137321cbb7422852a1885b12e9e42b645714c34ca143a9`.

## Publicação

- `POST /api/admin/releases` com versão 309 → **201**;
- `GET /api/v1/app/latest` → versão 309 / 2.9.23, mesmo tamanho e SHA-256;
- `GET /api/v1/app/latest.apk` → download de 5.391.340 bytes, SHA-256 **MATCH**;
- `persisted=local` / `apkPersisted=false`: backup Supabase desabilitado neste ambiente.

## Validação no S22 Ultra (físico, Android 16)

- APK 309 instalado com `-r` (mantendo dados e sessão do usuário);
- Serviço duplicado `com.rodapro.app` encerrado (`am force-stop`); apenas o serviço do RodaNorte permanece ativo;
- 4 apps de plataforma abertos simultaneamente (Urban66, Urbanonorte, MooveCar/movejipa, + 99/Uber/taxis99/Motonorte) com o leitor do RodaNorte ativo em segundo plano, sem aceitar corridas;
- Rapidocar não pôde ser aberto via adb (activity não exportada);
- Métricas com 4 apps de plataforma em foco + leitor em bg (30s):
  - CPU do RodaNorte: ~4,1% (estável);
  - Memória TOTAL: ~171 MB (estável, sem vazamento);
  - Sem ANR, sem FATAL EXCEPTION, sem RodaPerf (leitor não varre árvore desnecessariamente);
  - gfxinfo do app em background: 0 frames (esperado, app não visível).

## Limitação

- `security-auditor` indisponível por limite semanal; auditoria de segurança formal pendente.
- Rapidocar não pôde ser testado via adb (activity não exportada).
