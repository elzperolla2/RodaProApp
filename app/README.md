# App RodaNorte (Android)

Aplicativo do motorista de aplicativo em Ji-Paraná/RO: controle de jornada, corridas,
abastecimento, custos, metas e análise de ofertas, com overlay e leitor de ofertas em segundo
plano.

- **applicationId:** `com.aistudio.rodanorte.jiparana`
- **namespace Kotlin:** `com.example`
- **Versão atual:** `versionCode 240` / `versionName 2.6.10`
- **SDK:** min 24, compile/target 36
- **Stack:** Kotlin, Jetpack Compose, Room, Retrofit/OkHttp/Moshi, DataStore, Biometric,
  Firebase AI (Gemini) + App Check

## Estrutura do módulo

```
app/app/src/main/java/com/example/
├── core/      # rede, segurança (Keystore/biometria), IA, atualização
├── data/      # Room, DataStore, repositórios
├── domain/    # regras puras (financeiro, corridas, jornada, manutenção)
├── service/   # overlay, acessibilidade, localização, notificações
└── ui/        # telas Compose, tema e componentes
```

## Como rodar

Pré-requisitos: JDK 17+, Android Studio, SDK 36.

1. Crie `app/.env` com `GEMINI_API_KEY` (veja `.env.example`).
2. Abra esta pasta (`app/`) no Android Studio.
3. Compile:

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat test
```

APK gerado em `app\build\outputs\apk\debug\app-debug.apk`.

## Backend

O build aponta por padrão para `https://painel-rodapro.onrender.com`
(`BuildConfig.RODANORTE_API_BASE_URL`). Para usar outro servidor, defina
`RODANORTE_API_BASE_URL` no `app/.env` antes de compilar, ou troque em
Configurações → Conexão Backend dentro do app.

Contrato da API e códigos de bloqueio: `../docs/API.md`.

## Assinatura

- **Debug:** usa `debug.keystore` (senha `android`), gerado localmente e ignorado pelo Git.
- **Release:** `signingConfigs.release` lê `KEYSTORE_PATH`, `STORE_PASSWORD` e `KEY_PASSWORD`
  do ambiente.

Não altere as `signingConfigs` nem o `applicationId` sem alinhar: o AI Studio e a atualização
automática dos aparelhos dependem deles.

## Documentação

- `docs/mapeamento-app-2.0.md` — mapa funcional das telas
- `docs/integracao-painel-app-2.0.md` — notas de integração
- `../docs/ARQUITETURA.md`, `../docs/AMBIENTE.md`, `../docs/CONVENCOES.md`
