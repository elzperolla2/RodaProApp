# Offer Simulator — bateria de teste RodaNorte

App Android minúsculo (Java) que simula cards de plataformas de corrida. Serve para testar:

- detecção de plataforma desconhecida;
- cadastro do package pelo painel;
- leitura de oferta;
- aceite manual;
- auto-aceite do robô;
- print do card aceito (`ACEITE_CONFIRMADO`);
- mensagem automática Opção B: o card pós-aceite mostra `Passageiro: <nome>` e o botão
  **Chat**, com campo de texto e **Enviar**.

## Packages

Cada flavor tem um package próprio, então o painel consegue cadastrar vários “apps” diferentes:

| Flavor | Package | Label |
|---|---|---|
| alfa | `com.rodanorte.simulador.alfa` | Plataforma Alfa |
| beta | `com.rodanorte.simulador.beta` | Plataforma Beta |
| gama | `com.rodanorte.simulador.gama` | Plataforma Gama |
| delta | `com.rodanorte.simulador.delta` | Plataforma Delta |
| omega | `com.rodanorte.simulador.omega` | Plataforma Omega |

## O que sorteia

- nome da plataforma (`URBANO NORTE`, `CIDADE MOBILE`, `RÁPIDO LOCAL`, `TAXI JIPA`, etc.);
- valor entre R$ 8 e R$ 36;
- embarque, viagem, minutos, origem, destino e pagamento;
- botões `Recusar`, `Aceitar`, `Sortear nova oferta`;
- nome do passageiro (`João Silva`, `Maria Souza`, etc.) e chat pós-aceite;
- `Oferta boa (teste robô)` com R$ 30,00 / 0,5 km / 6 km / 12 min;
- `Bateria automática`: alterna oferta ↔ aceite a cada 12 s.

## Build

A partir de `C:\Projeto RodaNorte`:

```powershell
& "C:\Projeto RodaNorte\app\gradlew.bat" -p "C:\Projeto RodaNorte\tools\offer-simulator" :app:assembleDebug
```

APKs em `tools/offer-simulator/app/build/outputs/apk/<flavor>/debug/`.

## Instalar no emulador

```powershell
$apks = Get-ChildItem tools\offer-simulator\app\build\outputs\apk -Recurse -Filter *.apk
foreach ($apk in $apks) {
  adb -s emulator-5556 install -r $apk.FullName
}
```

Depois abra qualquer flavor no emulador e use o painel em
**Plataformas → Cadastramento via Captura**.

> O BlueStacks desabilita serviços de acessibilidade de terceiros. Use um AVD Android 11+ para
> validar a leitura real; no BlueStacks o simulador serve para validar a UI e os cards.
