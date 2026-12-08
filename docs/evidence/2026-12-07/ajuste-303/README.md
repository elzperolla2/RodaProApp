# Tamanho sem sumir letra e sem cortar texto — APK 303 / 2.9.17

Relato do motorista: ao diminuir o overlay (67%), as letras sumiam e o texto era
cortado em **todos os modelos**, não só no Premium.

## Causa

O app reduzia o card aplicando `scaleX/scaleY` no conteúdo **e** deixava a janela
mais estreita que o layout. Resultado: a fonte encolhia junto (ilegível) e o
layout era medido numa largura menor, cortando o texto com reticências.

## Correção

O tamanho agora reduz a **largura** do card e o conteúdo **reflui** nas fontes
normais: o texto quebra linha em vez de sumir. Cada modelo tem uma largura mínima
legível:

| Modelo | Largura mínima |
|---|---|
| Compacto | 280dp |
| Completo | 280dp |
| Premium | 240dp |
| Vertical | 220dp |
| Inteligente | 220dp |
| Minimalista | 220dp |

- A janela acompanha a altura real do conteúdo (o ajuste pós-layout da 302
  continua), então rodapé/progresso não são cortados.
- Textos longos (bairro, rota, linha de R$/km) podem ocupar **2 linhas** no
  Compacto/Completo/Premium em vez de reticências.
- O slider continua até 60%, mas o card não fica menor que o mínimo legível do
  modelo — abaixo disso o texto seria ilegível. A tela explica isso.

## O que não mudou

- Elementos do card (selo, barras, rodapé, progresso), notas, robô, auto-aceite,
  Hard-Lock, filtros, regra de tempo e otimizações de leitura.

## Verificação

- `gradlew.bat test` — **109 testes JVM, 0 falhas** (inclui o card Premium com
  selo, barras, rodapé, bairro e progresso).
- `lint`, `assembleDebug` e `assembleRelease` (R8) — BUILD SUCCESSFUL.
- APK: **5.391.336 bytes**.
- SHA-256: `e2af0026809aa389244cd69637588ca5d687ff661ef21c58957f4469bad25657`.
- Assinatura: `629893e23eddeba08a137321cbb7422852a1885b12e9e42b645714c34ca143a9`.
- Publicado no painel como versão 303 e conferido em `/api/v1/app/latest.apk`.

## Pendência

Testar cada modelo em 67% e 100%: nenhum texto deve sumir; nomes longos podem
quebrar em duas linhas. Se algum modelo ainda cortar em 67%, mandar o print — o
mínimo daquele modelo pode precisar subir alguns dp.
