# Overlay completo + otimização de leitura — APK 302 / 2.9.16

Dois pedidos do motorista:

1. O card real (no dia a dia) estava **faltando elementos** em relação ao preview
   e podia ficar um pouco menor.
2. Mais otimização de leitura/robô e menos impacto em apps comuns.

## Overlay

O card real usava o mesmo construtor do estilo **Premium**, mas o preview (Compose)
mostrava elementos que o construtor não desenhava, e o rodapé/progresso podiam
ficar fora da janela quando o texto quebrava linha.

O que mudou no Premium (`OverlayViewBuilders`):

- **Selo da nota** embaixo do anel (ex.: "Extraordinária"), como no preview.
- **Barras de Retorno** ao lado de "Retorno Alto" (antes era só texto).
- **Rodapé** com carro/embarque, relógio/tempo/viagem e pino/bairro preservado.
- **Barra de progresso** preservada.
- A janela agora **cresce depois do layout** se o conteúdo passar do tamanho
  calculado — é o que estava cortando o rodapé/progresso.
- Card ~7% menor (largura 328→304dp, anel 68→62dp, fontes/paddings reduzidos)
  **sem remover elementos**.
- O slider de tamanho agora vai até **60%** (antes o mínimo era 75%).
- R$/h do Premium com 2 casas (85,50/h), igual ao preview.

Validação automatizada: `OverlayPremiumBuilderTest` monta o card e confere selo,
barras, rodapé, bairro, progresso e altura.

## Performance

- **Uma varredura por oferta**: o settle reaproveita o texto já coletado no
  evento quando ele é fresco; antes o mesmo card era varrido duas vezes.
- **Tela ligada/bloqueada** só é checada em evento de plataforma; Instagram,
  YouTube e jogos não pagam essas chamadas.
- **Print com intervalo mínimo de 1,5 s**: em aparelho fraco, uma rajada de
  ofertas não dispara várias capturas de tela; a decisão do robô não depende de
  print.
- A releitura por **embarque 0** agora vale para todas as plataformas (não só
  RápidoCar), evitando card parcial.
- Mantidas as otimizações da 300: só plataformas cadastradas + Maps, caches de
  config/custos/regras por 60 s, sem `PackageManager` por evento.

## O que não mudou

Detecção, parser, gates, auto-aceite, Hard-Lock, filtros, regra de tempo por
distância e as correções de auditoria da 301.

## Verificação

- `gradlew.bat test` — **109 testes JVM, 0 falhas**.
- `lint`, `assembleDebug` e `assembleRelease` (R8) — BUILD SUCCESSFUL.
- APK: **5.391.332 bytes**.
- SHA-256: `bde19f012e219b05f28ca72bee961c46cb0473ec7582402b1ebde6e54ddaf527`.
- Assinatura: `629893e23eddeba08a137321cbb7422852a1885b12e9e42b645714c34ca143a9`.
- Publicado no painel como versão 302 e conferido em `/api/v1/app/latest.apk`.

## Pendência

Testar no aparelho: o card real deve ficar igual ao preview (selo, barras, rodapé
e progresso) e menor; abrir Instagram/YouTube/jogo e confirmar que não engasga;
abrir a plataforma e confirmar que o card/robô continuam rápidos.
