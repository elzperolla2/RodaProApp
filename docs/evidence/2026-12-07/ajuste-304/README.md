# Tamanho do overlay sem sumir letra — APK 304 / 2.9.18

Relato do motorista: ao diminuir o overlay, letras sumiam e elementos eram
cortados em **todos os modelos**. As tentativas anteriores reduziam a **largura**
do card e deixavam o texto "refluir"; em card estreito isso vira reticências e
texto cortado.

## Causa

- O tamanho mexia na **largura medida** do card (`MeasureSpec.EXACTLY`). Em
  largura menor, `TextView` com `maxLines` e `TruncateAt.END` cortava o texto.
- Os modelos têm colunas horizontais (valor/lucro/métricas/destino). Ao estreitar,
  cada coluna ficava menor que o próprio conteúdo e o texto desaparecia.

## Correção (vale para os 6 modelos)

1. **O card é sempre montado na largura natural do modelo** — a largura em que
   todos os elementos cabem (Compacto 322dp, Completo 336dp, Premium 304dp,
   Vertical 248dp, Inteligente 278dp, Minimalista 342dp).
2. O ajuste de tamanho (60%–110%) agora **escala o card inteiro**, de forma
   proporcional, como um zoom (`scaleX/scaleY` no conteúdo, com o layout fixado
   no tamanho natural). O texto não é reflowado nem medido em largura menor:
   **nenhuma letra some e nenhum elemento é removido**.
3. A janela acompanha o tamanho já escalado e continua crescendo após o layout
   se o conteúdo real for maior (nomes longos).
4. Textos longos ganharam folga: `ellipsize = null`, até 3 linhas por campo,
   colunas com peso (bairro/rodapé/retorno) e linhas de métricas com 2 linhas.
5. O selo da nota segue a nota final do semáforo, igual ao preview.

## O que não mudou

- Elementos de cada modelo, notas, gates, robô, auto-aceite, Hard-Lock, filtros,
  regra de tempo por distância e as otimizações de leitura (302).
- `applicationId`, `signingConfigs`, R8.

## Verificação

- Novo `OverlayAllStylesNoTruncationTest`: monta **cada um dos 6 modelos** com
  dados longos (bairro "Jardim das Esmeraldas II", rota longa, plataforma com
  acento), mede na largura natural e confere, em **todos os TextViews**:
  - nenhuma reticência (`getEllipsisCount == 0`);
  - todo o texto foi diagramado (`getLineEnd(última) == length`);
  - valor, bairro, barra de progresso e os elementos próprios de cada modelo.
- `gradlew.bat test` — **110 testes JVM, 0 falhas**.
- `lint`, `assembleDebug` e `assembleRelease` (R8) — BUILD SUCCESSFUL.
- APK: **5.391.336 bytes**.
- SHA-256: `8bb594212e2d56fa9f5327c8645507e7ec23ccc00f60d6336e7cd384d2b5eaa4`.
- Assinatura: `629893e23eddeba08a137321cbb7422852a1885b12e9e42b645714c34ca143a9`.
- Publicado no painel como versão 304 e conferido em `/api/v1/app/latest.apk`.

## Pendência

Testar no aparelho cada modelo em 60%, 67% e 100%: o card deve diminuir inteiro
(sem sumir letra nem elemento). Se algum texto ficar pequeno demais para ler em
60%, subir o percentual — o tamanho é livre de 60% a 110%.
