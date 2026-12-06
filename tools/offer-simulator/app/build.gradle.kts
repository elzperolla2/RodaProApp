plugins {
  id("com.android.application")
}

android {
  namespace = "com.rodanorte.simulador"
  compileSdk = 36

  defaultConfig {
    minSdk = 24
    targetSdk = 36
    versionCode = 1
    versionName = "1.0"
  }

  flavorDimensions += "cidade"
  buildFeatures {
    resValues = true
  }
  productFlavors {
    create("alfa") {
      dimension = "cidade"
      applicationId = "com.rodanorte.simulador.alfa"
      resValue("string", "app_name", "Plataforma Alfa")
    }
    create("beta") {
      dimension = "cidade"
      applicationId = "com.rodanorte.simulador.beta"
      resValue("string", "app_name", "Plataforma Beta")
    }
    create("gama") {
      dimension = "cidade"
      applicationId = "com.rodanorte.simulador.gama"
      resValue("string", "app_name", "Plataforma Gama")
    }
    create("delta") {
      dimension = "cidade"
      applicationId = "com.rodanorte.simulador.delta"
      resValue("string", "app_name", "Plataforma Delta")
    }
    create("omega") {
      dimension = "cidade"
      applicationId = "com.rodanorte.simulador.omega"
      resValue("string", "app_name", "Plataforma Omega")
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  buildTypes {
    release {
      isMinifyEnabled = false
      signingConfig = signingConfigs.getByName("debug")
    }
  }
}
