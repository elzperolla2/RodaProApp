# Bateria de teste do robô — 2026-12-06

Rodada no AVD **Android 15** (`rn_test_2`), com o app **263 / 2.8.12** e o simulador
`tools/offer-simulator` (5 APKs).

## Evidências

| Arquivo | O que mostra |
|---|---|
| `simulador-oferta-urbano-norte.png` | Card aleatório **URBANO NORTE** com valor, km, origem, destino e botões |
| `simulador-aceite.png` | Mesmo card no estado **Corrida aceita**, com Cheguei/Iniciar/Cancelar |
| `painel-candidato-plataforma.png` | Painel detectou **Plataforma Alfa** sem cadastro, com print do card e botão Cadastrar via Captura |
| `painel-prints-agrupados.png` | Prints agrupados por motorista, incluindo `AUTO_ACEITA` e `ACEITE_CONFIRMADO` |
| `painel-corridas-auto-aceite.png` | Corridas aceitas/tocadas/total; a corrida auto-aceita aparece em Aceitas |
| `painel-licenca-mobile-robo.png` | Modal mobile com “Habilitar robô nesta chave” no topo e botões fixos |
| `painel-licencas-mobile.png` | Lista de licenças em cartões no celular |
| `painel-motoristas-mobile.png` | Lista de motoristas em cartões no celular |
| `painel-motoristas-delete.png` | Ação **Apagar** do motorista no cartão mobile |
| `painel-motorista-plataformas.png` | Aba **Plataformas** do motorista com monitoramento por plataforma |
| `simulador-mensagem-automatica.png` | Card pós-aceite com a mensagem Opção B enviada automaticamente ao chat |
| `corridas-compactas.png` | Lista de corridas em pílulas de 52 dp, com 8–9 itens visíveis |
| `corridas-detalhes.png` | ModalBottomSheet de detalhes com rota, bairro, Waze e Registrar |

## Resultados

- Serviço de acessibilidade vinculado no AVD Android 15.
- Card URBANO NORTE (texto do simulador, package `com.rodanorte.simulador.alfa`) detectado.
- Package desconhecido virou candidato `com.rodanorte.simulador.alfa` com nome **Plataforma Alfa**,
  texto e print.
- `Plataforma Beta` cadastrada no painel: candidato passou a `registered=true`; novas ofertas
  deixaram de ser candidatas e foram registradas como corrida.
- Com Beta em modo **AUTO** e auto-aceite ligado:
  - log `AUTO_ACEITA`;
  - print pós-aceite `ACEITE_CONFIRMADO`;
  - corrida `local_id=12`, `status=aceita`, `auto_accepted=1`.
- Print pós-aceite também foi validado em aceite manual (`ACEITE_CONFIRMADO`).
- Mensagem automática Opção B validada no simulador: o app abriu o Chat, preencheu
  “Boa noite, Pedro Rocha! Já estou a caminho. Previsão de chegada: 10 min…” e tocou em Enviar.
- O robô desliga o auto-aceite ao confirmar a corrida; para a próxima ele precisa ser ativado de novo.

## Comandos usados

```powershell
# build dos 5 APKs do simulador
& "C:\Projeto RodaNorte\app\gradlew.bat" -p "C:\Projeto RodaNorte\tools\offer-simulator" :app:assembleDebug

# instalação
adb -s emulator-5556 install -r tools\offer-simulator\app\build\outputs\apk\alfa\debug\app-alfa-debug.apk
# (repetir para beta/gama/delta/omega)

# habilitar acessibilidade no AVD
adb -s emulator-5556 shell settings put secure accessibility_enabled 1
adb -s emulator-5556 shell settings put secure enabled_accessibility_services com.aistudio.rodanorte.jiparana/com.example.service.RodaNorteAccessibilityService
```

## Limpeza

Ao final da rodada, os dados de teste foram apagados do painel: **0 plataformas, 0 prints,
0 candidatos** e as contas/licença de teste do emulador foram removidas.
