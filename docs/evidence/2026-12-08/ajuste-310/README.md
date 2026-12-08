# Release 310 / 2.9.24 — abrir todas as plataformas + desligar robô e overlay

Data: 2026-12-08

## O que entrou

- **Nova seção "Plataformas & Robô" na tela do Overlay & Semáforo**:
  - Botão "Abrir todas as plataformas": lança todos os apps de plataforma instalados de uma vez (Rapidocar, Urban66, Urbanonorte, MooveCar, 99, Uber, taxis99, Lamover, Rondocar, Motonorte, inDriver). O RodaNorte apenas abre os apps; login e ficar online dependem de cada plataforma.
  - Botão "Desligar robô e overlay": desliga o auto-aceite, destrava o hard-lock (se estiver travado) e fecha o card do overlay da tela. Um toque para tudo parar.
- Inclui todas as melhorias de desempenho da 309/2.9.23 (menos varreduras de árvore, teto de 700 ms por pacote, sinal rápido em 300 ms, sem releituras repetidas em mapa/início/corrida em andamento).

## Build

- `versionCode` **310**, `versionName` **2.9.24**;
- `.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleRelease` → **BUILD SUCCESSFUL**;
- Testes: **116**, 0 falhas, 0 erros;
- R8 minify: verde;
- APK: `app/app/build/outputs/apk/release/app-release.apk`;
- Tamanho: **5.391.340 bytes**;
- SHA-256: `f4164c44d86db192d6b323707446856457ffd9a71feff6fc85fbffbbb1a961d9`;
- Assinatura: `629893e23eddeba08a137321cbb7422852a1885b12e9e42b645714c34ca143a9`.

## Publicação

- `POST /api/admin/releases` com versão 310 → **201**;
- `GET /api/v1/app/latest` → versão 310 / 2.9.24, mesmo tamanho e SHA-256;
- `GET /api/v1/app/latest.apk` → download de 5.391.340 bytes, SHA-256 **MATCH**;
- `persisted=local` / `apkPersisted=false`: backup Supabase desabilitado neste ambiente.

## Instalação no S22

- APK 310 publicado no painel mas **não instalado** no S22 nesta sessão (aparelho desconectado do adb no momento do build).
- O usuário pode instalar via painel (`/api/v1/app/latest.apk`) quando o S22 estiver conectado.

## Novos arquivos

- `app/app/src/main/java/com/example/domain/rides/PlatformLauncher.kt` — lista de pacotes conhecidos, detecção de instalados e lançamento.
- `docs/evidence/2026-12-08/ajuste-310/README.md` — esta evidência.

## Limitação

- Rapidocar não pôde ser validado via adb (activity não exportada); pode ser testado manualmente no aparelho.
- `security-auditor` indisponível por limite semanal; auditoria de segurança formal pendente.
