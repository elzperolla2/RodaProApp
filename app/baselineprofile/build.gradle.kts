// Módulo produtor do Baseline Profile — Grupo B, 2026-12-28.
// Não vai para o APK dos motoristas: só gera o perfil de abertura rápida
// rodando a jornada crítica num aparelho conectado (S23 do Eliezer).
// Gerar (com o S23 conectado via USB/ADB, depuração ativada):
//   gradle :app:generateProdReleaseBaselineProfile
// O perfil gerado cai em app/src/main/generated/baselineProfiles/ e entra
// no próximo build release. Sem aparelho, este módulo só compila.
plugins {
  alias(libs.plugins.android.test)
  alias(libs.plugins.androidx.baselineprofile)
}

android {
  namespace = "com.example.baselineprofile"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    minSdk = 24
    targetSdk = 36
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  targetProjectPath = ":app"
}

dependencies {
  implementation(libs.androidx.benchmark.macro.junit4)
  implementation(libs.androidx.junit)
  implementation(libs.androidx.uiautomator)
}

baselineProfile {
  useConnectedDevices = true
}
