import com.github.benmanes.gradle.versions.updates.DependencyUpdatesTask
import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.kover)
  alias(libs.plugins.spotless)
  alias(libs.plugins.versions)
  alias(libs.plugins.roborazzi)
  alias(libs.plugins.androidx.baselineprofile)
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.aistudio.rodanorte.jiparana"
    minSdk = 24
    targetSdk = 36
    versionCode = 465
    versionName = "3.7.41"

    // URL do backend definida no build. Sem RODANORTE_API_BASE_URL o app
    // instala sem servidor padrao e exige configuracao em Configuracoes.
    // Atencao: se app/.env tiver a chave, o plugin secrets gera o campo com o
    // valor do .env e ele vence este default.
    val defaultApiBaseUrl = System.getenv("RODANORTE_API_BASE_URL") ?: ""
    buildConfigField("String", "RODANORTE_API_BASE_URL", "\"$defaultApiBaseUrl\"")
    // Flavor "prod" (motoristas) x "dev" (desenvolvedor, offline). Ver productFlavors abaixo.
    buildConfigField("boolean", "DEV_BUILD", "false")
    buildConfigField("String", "DEV_MASTER_PASSWORD", "\"\"")

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // "prod" = app dos motoristas (applicationId intacto, recebe OTA do painel).
  // "dev" = versao separada do desenvolvedor: instala junto, loga offline com
  // credencial admin/master embutida e sincroniza quando o tunel volta.
  flavorDimensions += "edition"
  productFlavors {
    create("prod") {
      dimension = "edition"
      buildConfigField("boolean", "DEV_BUILD", "false")
    }
    create("dev") {
      dimension = "edition"
      applicationIdSuffix = ".dev"
      versionNameSuffix = "-dev"
      buildConfigField("boolean", "DEV_BUILD", "true")
      buildConfigField("String", "DEV_MASTER_PASSWORD", "\"RodaNorte@2026\"")
      resValue("string", "app_name", "RodaNorte DEV")
    }
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      // Ofuscação contra engenharia reversa: R8 renomeia classes/métodos e
      // remove código não usado. Regras de keep em proguard-rules.pro.
      isMinifyEnabled = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
    resValues = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  // implementation(libs.coil.compose)
  implementation(libs.converter.moshi)
  implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  // implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  implementation(libs.firebase.appcheck.recaptcha)
  implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.logging.interceptor)
  implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  implementation(libs.play.services.location)
  implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  testImplementation(libs.roborazzi)
  testImplementation(libs.roborazzi.compose)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  "ksp"(libs.moshi.kotlin.codegen)
  // Baseline Profile: instala o perfil de abertura quando ele existir
  // (gerado pelo módulo :baselineprofile no S23; sem perfil, sem efeito).
  implementation(libs.androidx.profileinstaller)
  baselineProfile(project(":baselineprofile"))
}

// Kover (cobertura dos testes unitários) — Grupo B, 2026-12-28.
// UI Compose e código gerado ficam fora da conta; o alvo é domain/ e afins.
// Relatório: :app:koverHtmlReportDevDebug -> app/build/reports/kover/
// Primeira medição (2026-12-28, devDebug, 166/170 testes): 28,79% de linhas
// (domain/rides 88,0%, domain/financial 94,7%; service/network/repository
// puxam a média para baixo). Piso em 25%: guarda regressão sem nascer
// quebrado. Subir conforme a cobertura crescer.
kover {
  reports {
    filters {
      excludes {
        classes("com.example.ui.*", "*Composable*")
        annotatedBy("androidx.compose.runtime.Composable")
      }
    }
    verify {
      rule { minBound(25) }
    }
  }
}

// Spotless (formatação) — Grupo B, 2026-12-28. SOMENTE verificação/relatório
// por enquanto: isEnforceCheck = false desliga o spotlessCheck do `check`,
// para não travar assemble/test enquanto o projeto não passa por um commit
// próprio só de formatação. Rodar manualmente: :app:spotlessCheck
// ktlint 1.8.0 é a versão presente no espelho local-maven (a 2.0.0 do CLI
// ainda não foi espelhada; igualar as réguas é passo futuro declarado).
spotless {
  isEnforceCheck = false
  kotlin {
    target("src/**/*.kt")
    ktlint("1.8.0")
  }
  kotlinGradle {
    target("*.gradle.kts", "../build.gradle.kts", "../settings.gradle.kts")
    ktlint("1.8.0")
  }
  format("xml") {
    target("src/**/*.xml")
    trimTrailingWhitespace()
    endWithNewline()
  }
  format("markdown") {
    target("../docs/**/*.md", "../README.md")
    trimTrailingWhitespace()
    endWithNewline()
  }
}

// Dependency Updates (bibliotecas desatualizadas) — Grupo B, 2026-12-28.
// Só relata, nunca edita versão: :app:dependencyUpdates
// Precisa de rede (consulta google()/mavenCentral()); offline não compara
// nada. Atualizar continua manual, uma biblioteca por vez, pelo fluxo
// DEV via OTA -> autorização -> final. Relatório em
// app/build/dependencyUpdates/report.txt
tasks.withType<DependencyUpdatesTask>().configureEach {
  rejectPreReleases = true
  revision = "release"
  checkForGradleUpdate = true
  outputFormatter = "plain"
  outputDir = "build/dependencyUpdates"
  reportfileName = "report"
}

// Roborazzi (regressão visual dos prints) — Grupo B, 2026-12-28.
// Baselines versionadas em src/test/screenshots/ (prints aprovados).
// Gravar referência:  :app:recordRoborazziDevDebug
// Conferir mudança:   :app:verifyRoborazziDevDebug
// Record/verify sempre na mesma máquina (fonte/renderização varia entre SOs).
// Na suíte normal (testDevDebugUnitTest) nada é gravado nem conferido:
// os testes de print só chamam captureRoboImage quando a tarefa Roborazzi
// liga as propriedades roborazzi.test.*.
roborazzi {
  outputDir.set(file("src/test/screenshots"))
}
