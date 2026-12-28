# Emulador leve e prints das telas (máquina do Muse)

Notas de 27/12/2026. Sem segredos aqui.

## Prints sem emulador (caminho que funciona bem)

Renderização Compose com Robolectric (gráficos nativos), sem aparelho:

- Teste: `app/app/src/test/java/com/example/SettingsScreenshotTest.kt`
  (trazido da branch `prints/configuracoes` nas Fases D+E). Captura a inicial de Ajustes, os 7 grupos (topo/meio/rolado),
  Manutenção e Financeiro/calendário, salvando PNGs `depois-*` em
  `prints/` (ignorado pelo Git; `antes-*` preserva as telas antigas).
  Estado realista compartilhado em `SettingsTestFixtures.kt`.
- Pré-requisito único: o jar `android-all-instrumented` do Robolectric
  (192 MB) em `~/workspace/tools/robolectric-deps/`, porque o build é
  offline e o Robolectric tentaria baixar do Maven.
- Comando (a partir de `app/`, ambiente offline da VM):

```bash
env -u http_proxy -u https_proxy -u HTTP_PROXY -u HTTPS_PROXY \
  JAVA_HOME=~/workspace/tools/jdk17 \
  ANDROID_HOME=~/workspace/tools/android-sdk \
  GRADLE_USER_HOME=~/workspace/tools/gradle-home \
  GRADLE_OPTS="-Djava.net.preferIPv4Stack=true -Xmx1g" \
  JAVA_TOOL_OPTIONS="-Djava.net.preferIPv4Stack=true" \
  ~/workspace/tools/gradle-9.3.1/bin/gradle --offline --no-daemon \
  -I ~/workspace/tools/local-maven.init.gradle.kts \
  -I /tmp/robo-offline.init.gradle.kts \
  :app:testDevDebugUnitTest --tests "com.example.SettingsScreenshotTest"
```

`/tmp/robo-offline.init.gradle.kts` só aponta o Robolectric pro jar local:

```kotlin
allprojects {
    tasks.withType<Test>().configureEach {
        systemProperty("robolectric.offline", "true")
        systemProperty("robolectric.dependency.dir", "/home/hatch/workspace/tools/robolectric-deps")
        maxHeapSize = "1536m"
    }
}
```

Detalhe: `captureToImage()` trava esperando idle (animação infinita na
tela); a captura desenha a `decorView` num Bitmap manualmente.

## Emulador mais leve possível

Instalado em `~/workspace/tools/android-sdk/`:

- `emulator/` (build 17302827) e imagem
  `system-images/android-30/default/x86_64` (API 30, AOSP puro, sem
  Google APIs/Play — a mais leve que roda o app, minSdk 24).
- AVD `rodanorte-leve` em `~/.android/avd/`: 720x1280, 320dpi,
  1536 MB RAM, 2 núcleos, GPU swiftshader, sem câmera/GPS/áudio.
- Downloads feitos direto dos zips do dl.google.com (o sdkmanager não
  aceita proxy com senha).

### Limitação séria desta VM

Não há `/dev/kvm` nem vmx/svm: **sem aceleração de hardware**. O
emulador só sobe forçando emulação por software (TCG):

```bash
export ANDROID_HOME=~/workspace/tools/android-sdk
export ANDROID_I_WANT_MY_TCG=yes
$ANDROID_HOME/emulator/emulator -avd rodanorte-leve \
  -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect \
  -accel off -memory 1536 -cores 2 -no-snapshot
$ANDROID_HOME/platform-tools/adb devices
$ANDROID_HOME/platform-tools/adb install -r releases/RodaNorte-DEV-455.apk
$ANDROID_HOME/platform-tools/adb emu kill   # desligar no fim
```

Sem a variável, o erro é:
`ERROR | Software CPU emulation (-accel off) is not supported. A hardware CPU accelerator is required (or set ANDROID_I_WANT_MY_TCG=yes to force TCG software emulation).`

### Veredito do teste de boot (27/12/2026)

- Boot forçado com TCG iniciado às 00:14:56; após **~11,5 minutos**
  (até 00:26:30) o Android **não terminou de bootar**
  (`sys.boot_completed` vazio, tela preta no screencap, logcat ainda
  em `SystemServer`/aguardando `package_native`). CPU do emulador
  ~97% e RAM da VM praticamente cheia durante o boot.
- Conclusão honesta: nesta VM sem KVM o emulador **não é viável**
  para deploy/teste do dia a dia — mesmo a imagem mais leve
  (API 30 default, 720x1280, 1,5 GB) não bootou em tempo razoável.
  A instalação e o AVD ficam prontos para reuso se um dia houver
  KVM/mais RAM, mas o caminho de trabalho é o Robolectric acima
  (prints reais em ~2 min) e, para o APK de verdade, o S23 do Eliezer.
- Emulador desligado ao fim do teste (`adb emu kill`), sem processo
  comendo RAM.
