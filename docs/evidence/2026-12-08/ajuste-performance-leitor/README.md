# Desempenho do leitor de ofertas — 2026-12-08

Data: 2026-12-08

## Contexto

Relato de travamentos ao usar outros apps e ao trocar para o Google Maps com o
robô ligado. O serviço de acessibilidade atende eventos do sistema inteiro e
fazia trabalho pesado na thread principal: varredura completa da árvore por
evento, regex compilada a cada linha e IPC do `PackageManager` no vigia de fim
de corrida.

## Mudanças

- **Regex do `TextNormalizer`** compilada uma vez (eram três `Regex(...)` por
  linha normalizada, em cada gate).
- **Uma leitura por rajada:** a árvore só é varrida na hora quando o próprio
  evento traz `R$` + distância; nos demais casos o settle de 150 ms faz uma
  única leitura. Antes cada evento varria a árvore e o settle varria de novo.
- **`WINDOWS_CHANGED`** deixou de ser isento do teto por pacote (dispara por
  qualquer camada de janela, inclusive com o Maps em primeiro plano).
- **Orçamento de varredura:** no máximo 600 nós, 120 textos e profundidade 16
  por leitura.
- **Fallback com TTL:** `pendingNodeTexts` só é reutilizado se foi coletado nos
  últimos 750 ms; evita oferta fantasma de uma tela que já saiu.
- **Label de app em cache:** o vigia de fim de corrida resolvia o label via
  `PackageManager` a cada 5 s; agora resolve uma vez por package e nem tenta
  para Maps/launcher/apps bloqueados.
- **Bolha:** cores fixas resolvidas uma vez e `invalidate()` só quando o estado
  realmente muda.
- **Print:** as cópias de bitmap usadas na redução para 720 px são recicladas
  logo após a compressão, em vez de esperar o GC.

Nada disso muda regra de aceite, nota, gate, filtro ou custo.

## Verificação

- `.\gradlew.bat :app:testDebugUnitTest` → **116 testes**, 0 falhas, 0 erros;
- `.\gradlew.bat :app:lintDebug` → exit 0;
- `.\gradlew.bat :app:assembleDebug` → exit 0;
- `.\gradlew.bat :app:compileDebugKotlin` → exit 0.

## Pendências

- Validação em aparelho físico não executada nesta estação; o emulador Android
  15 (`emulator-5554`) permanece disponível.
- Release 308 / novo `versionCode` **não** foi gerado nem publicado.
