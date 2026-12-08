# Robô só lê apps de corrida — fim da lentidão fora do expediente — APK 299 / 2.9.13

Relato do motorista: com Instagram, YouTube ou Clash Royale abertos (esperando
corrida), o Galaxy S22 Ultra engasgava. Parecia que o app "tentava extrair
informação" desses apps. A prioridade são as plataformas de corrida e o Google
Maps.

## Causa

O serviço de acessibilidade tratava **qualquer app desconhecido** como possível
plataforma candidata. Em apps que mostram valores em R$ (Instagram, YouTube,
loja de jogo/Clash Royale), o texto passava pelo sinal de oferta e o app:

1. varria a árvore inteira da tela (binder por nó);
2. tentava parsear como oferta;
3. registrava o pacote como candidato no painel;
4. tirava print e enfileirava o upload.

Nada disso vale para Instagram/YouTube/jogo — e o custo caía no aparelho.

## Correção

Agora existe um **filtro de foco antes de ler a tela** (`RideAppPolicy`):

- **Lê**: plataformas cadastradas no painel + pacotes com cara de corrida
  (`uber`, `taxi`, `driver`, `motorista`, `corrida`, `ride`, `mobilidade`,
  `passageiro`, `indrive`, `lamove`, `rapidocar`, `urban`, `simulador`).
- **Ignora e não varre**: Instagram, YouTube, Clash Royale, WhatsApp, Chrome,
  bancos, lojas e qualquer outro app fora da lista.
- **Google Maps**: não é varrido; só atualiza o estado de navegação (para a
  recusa automática durante a viagem continuar funcionando).
- Abrir um app comum encerra o estado "Maps em primeiro plano", como já
  acontecia com os apps bloqueados.
- O filtro de pacote roda **antes** de ler o texto do evento e antes de qualquer
  `rootInActiveWindow`: em Instagram/YouTube/jogo o serviço só compara o nome do
  pacote e sai.
- Também foram removidas duas flags de acessibilidade que o app não usava
  (`flagReportViewIds`, `flagRetrieveInteractiveWindows`): menos dados por nó e
  menos janelas rastreadas pelo sistema. `flagIncludeNotImportantViews` foi
  mantida para não perder texto de card das plataformas.

O caminho de detecção e auto-aceite das plataformas **não mudou**: mesmo settle,
mesmos gates, mesmos filtros, mesma captura de ofertas. Só o que não é plataforma
deixou de ser lido.

## Cadastro de plataforma nova

Se a plataforma nova tiver um pacote fora dos termos acima, cadastre o pacote no
painel (Plataformas). O catálogo passa a reconhecê-la e o robô volta a ler
normalmente. O cadastro automático por "candidato" continua para pacotes com
cara de corrida e para os apps de teste (`simulador`).

## Verificação

- `gradlew.bat test` — **108 testes JVM, 0 falhas** (novo: só pacotes de corrida
  são lidos; Instagram/YouTube/Clash/WhatsApp/Chrome ficam de fora).
- `lint`, `assembleDebug` e `assembleRelease` (R8) — BUILD SUCCESSFUL.
- APK: **5.374.952 bytes**.
- SHA-256: `4dba8899a4053b8c52cc3882920a28a158bc79e39f2e946cdf126e66de9437ec`.
- Assinatura: `629893e23eddeba08a137321cbb7422852a1885b12e9e42b645714c34ca143a9`.
- Publicado no painel como versão 299 e conferido em `/api/v1/app/latest.apk`.

## Pendência

Confirmar no aparelho: abrir Instagram/YouTube/Clash Royale e verificar que o
aparelho não engasga mais; depois abrir uma plataforma de corrida e confirmar que
o card/robô continuam iguais. Se o aparelho ainda aquecer, o próximo alvo é a
fila de prints das ofertas reais (captura de tela), não os apps comuns.
