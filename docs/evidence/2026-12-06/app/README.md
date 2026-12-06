# Bateria de teste no emulador — APK 271 / 2.8.20

## Ambiente

- Emulador: `rn_test_2`, Android 15 (API 35), 1080 × 2400.
- APK: release `app-release.apk`, `versionCode 271`, `versionName 2.8.20`,
  `minSdk 24`, `targetSdk 36`.
- Instalação: `adb install -r` → `Success`.
- Pacote: `com.aistudio.rodanorte.jiparana`.

## Testes executados

| # | Teste | Resultado |
|---|---|---|
| 1 | Instalação do APK | Sucesso |
| 2 | Abertura gelada | 2.677 ms (primeira), 1.659 ms (com sessão) |
| 3 | Tela de licença | Abriu e aceitou a chave de teste |
| 4 | Cadastro | Conta criada e login automático |
| 5 | Primeiros passos | 5 de 6 após permissões |
| 6 | Acessibilidade | Serviço vinculado (`RodaNorte Leitor e Robô`) |
| 7 | Localização | Permissão concedida |
| 8 | Sobreposição | Permissão concedida; card real exibido |
| 9 | Bateria | Pacote incluído na whitelist do deviceidle |
| 10 | Home | Cockpit, meta e card de primeiros passos |
| 11 | Corridas | Lista vazia e botão “Ler oferta” |
| 12 | Simulador de oferta | UberX R$ 18,50; 1,2 + 5,8 km; 14 min |
| 13 | Avaliação | R$ 2,64/km, nota **ÓTIMA**, salva em Tocadas |
| 14 | Overlay real | R$ 20,80, +R$ 16,50 (79%), R$ 3,35/km, R$ 86/h |
| 15 | Toggle R$/km | Card real escondeu R$/km e manteve R$/h e lucro |
| 16 | Preview local | Chips Catástrofe/Ótima/Boa/Média/Ruim e card |
| 17 | Notificação | Apenas o foreground “Semáforo” na barra; sem pilha |
| 18 | Métricas | Tela abriu com período Hoje/7/30 dias |
| 19 | Financeiro | Agenda, gastos e metas abriram |
| 20 | Radar | Clima de Ji-Paraná e linha do tempo carregaram |
| 21 | Reinício | Sessão persistiu; voltou direto para a Home |
| 22 | Monkey | 120 eventos, sem FATAL/ANR |
| 23 | Memória | ~128 MB PSS / ~268 MB RSS |

## Observações

- Após `am force-stop`, o Android desligou o serviço de acessibilidade; o
  checklist voltou para 4/6. Reativando, voltou para 5/6. Não é bug do app.
- O simulador salva a oferta em **Tocadas**, mas não dispara a notificação da
  barra; a notificação de oferta real não pôde ser testada sem uma oferta
  verdadeira de Uber/99.
- “Ver sua primeira oferta” não é marcado pelo simulador; ele só marca oferta
  real lida pelo serviço de acessibilidade.
- O emulador não tem aparelho físico/AVD de produção; a validação final de
  navegação no Maps e notificação real continua pendente no celular.

## Capturas

- `01-login.png` — tela inicial de licença.
- `02-license-result.png` — retorno ao launcher após o primeiro toque.
- `03-license-screen.png` / `04-after-license.png` — tela de licença.
- `05-after-key.png` — chave preenchida.
- `06-key-check.png` — chave validada e cadastro.
- `07-after-register.png` — Home com primeiros passos e cockpit.
- `08-permissions.png` / `09-home-permissions.png` — checklist após permissões.
- `10-overlay-example.png` — navegação para Corridas.
- `11-offer-dialog.png` — simulador de oferta.
- `12-evaluate-offer.png` — oferta salva em Tocadas com nota ÓTIMA.
- `13-overlay-preview.png` — Corridas após avaliação.
- `14-overlay-settings.png` — configuração do overlay.
- `15-overlay-live.png` — card real do overlay.
- `16-overlay-sem-rkm.png` — card sem R$/km após desligar o toggle.
- `17-notification.png` — barra de notificações.
- `18-metrics.png` — Métricas.
- `19-financeiro.png` — Financeiro.
- `20-radar.png` — Clima & Eventos.
- `21-restart.png` — Home após reinício.
- `22-home-final.png` — Home com acessibilidade reativada (5/6).
