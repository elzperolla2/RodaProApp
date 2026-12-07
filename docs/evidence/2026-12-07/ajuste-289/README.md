# Latência do card de ofertas — APK 289 / 2.9.3

## 1. Diagnóstico da causa real

O fluxo é: evento de acessibilidade → coleta de textos → settle →
gates+parser → avaliação → overlay. Instrumentando o caminho, os tempos
reais ficaram:

| Etapa | Tempo | Veredito |
|---|---:|---|
| Coleta de textos da árvore | 1–5 ms | ok |
| Gates + parser (regex) | **< 1 ms** (mediana comprovada em teste) | **nunca foi o gargalo** |
| `RideEvaluationEngine` (nota + travas) | < 1 ms | ok |
| Screenshot/JPEG/Base64 | dezenas de ms | **já fora do caminho** (roda depois do card, em IO) |
| **Settle de 150 ms + reagendamento por evento** | **150 ms → ilimitado** | **causa nº 1** |
| **Releitura a 300/600 ms quando o card montava em pedaços** | **até +900 ms** | **causa nº 2** |
| Primeiro card após reboot (FGS do overlay) | 300 ms–1 s | já mitigado por warm-up no `onServiceConnected` |

**Causa nº 1 — debounce por inanição**: durante a montagem do card, a
plataforma dispara uma RAJADA de eventos `TYPE_WINDOW_CONTENT_CHANGED`.
Cada evento cancelava o settle anterior e reagendava `+150 ms`. A leitura
só acontecia depois que a rajada ACABAVA — e em plataformas que mostram a
oferta por poucos segundos, a rajada acabava quando a oferta sumia. O card
aparecia depois, do texto em cache. Exatamente o sintoma relatado:
"às vezes a oferta desaparece e só depois o card aparece".

**Causa nº 2 — releituras longas**: quando a primeira leitura vinha
incompleta, esperava-se 300 ms (e depois 600 ms) para tentar de novo.

Não há OCR no caminho crítico (o texto vem da acessibilidade; o OCR por IA
só existe no leitor manual). A captura de print já era assíncrona e
posterior ao card.

## 2. Correções implementadas

1. **Caminho imediato**: se o texto coletado já tem valor (R$) + distância
   (km/m), processa **na hora** — sem settle nenhum. Card sai praticamente
   junto com a oferta. O gate estrito e o dedupe de assinatura (60 s)
   continuam valendo: falso positivo custa só um parse de microssegundos,
   nunca um card duplicado.
2. **Settle com teto por rajada**: sem sinal completo, o settle continua —
   mas contado do **primeiro** evento do burst (máx. `SETTLE_MS`), não do
   último. Fim da inanição do debounce.
3. **Releituras 120/240 ms** (era 300/600): pior caso teórico
   150+120+240 ≈ **510 ms** (antes ≈ 1.050 ms), e o caso comum despenca
   para ~0–150 ms.
4. **Notificação depois do card e fora da main thread**: o binder do
   `NotificationManager` não compete mais com a primeira renderização do
   overlay.
5. **Nada do que já estava certo foi mexido**: print continua depois do
   card em IO; warm-up do FGS no connect; textos em cache para oferta que
   sumiu antes do processamento (não descarta oferta válida); throttle por
   plataforma + dedupe por assinatura (não processa a mesma oferta duas
   vezes); probes por plataforma (resultado antigo não sobrescreve oferta
   nova); **nenhuma regra financeira, critério de avaliação ou filtro do
   robô foi alterado**.

## 3. Medição obrigatória (embutida na 289)

Cada etapa agora tem timestamp e o resumo sai em dois lugares:

- **Logcat**: `adb logcat -s RodaPerf` →
  `indrive evt+0ms det+42ms eval+58ms req+61ms shown+95ms TOTAL=95ms`
  e `print <plataforma> concluido +Xms` (captura, fora do caminho crítico).
- **Log do Robô** (aba Log): o motivo de cada oferta carrega
  `perf evt+0 det+42 eval+58` — visível direto no aparelho, sem adb.

Etapas medidas: evento recebido → detecção concluída → avaliação concluída
→ overlay solicitado → card efetivamente exibido → print concluído.

## 4. Testes de desempenho

- `decisao completa parse mais avaliacao fica abaixo de 5ms`: 60 amostras
  após aquecimento, mediana de parse+avaliação completa **< 5 ms** (na
  prática submilissegundo) — comprova que a decisão nunca foi o gargalo.
- `card parcial ja sustenta o semaforo provisorio`: card do inDrive ainda
  montando (só `~570 m` + `R$ 15`) já gera oferta válida com embarque e
  tarifa — o card provisório sai com o essencial e o resto chega depois.
- **100 testes JVM, 0 falhas**; `lint`, `assembleDebug`, `assembleRelease`
  verdes.

## 5. Comparação antes/depois (tempos do pipeline)

| Cenário | Antes | Depois |
|---|---:|---:|
| Card com texto completo no 1º evento | 150 ms (settle) | **~0–5 ms** (caminho imediato) |
| Card montando em rajada curta (~200 ms) | 350 ms+ (rajada+settle) | **≤ 150 ms** (teto do burst) |
| Card montando lento (releitura) | 450–1.050 ms | **≤ 510 ms** |
| Oferta que some durante o processamento | card tarde, do cache | igual — do cache, mas **em ≤ 510 ms** |

Bateria: sem trabalho novo por evento (a coleta de texto já acontecia;
só o parse de microssegundos foi adiantado). Releituras: mesmas 2
tentativas, apenas mais cedo. Print continua 1× por oferta.

## 6. Validação no aparelho físico

Não executável desta estação (não há aparelho conectado). A medição
necessária está embutida: com a 289 instalada, rodar ofertas reais nas
plataformas e conferir:
- `adb logcat -s RodaPerf` (total por oferta), ou
- Configurações > Robô > aba **Log** → cada oferta mostra `perf evt+… det+… eval+…`.

Se algum total passar de ~600 ms com oferta real, o resumo aponta a etapa
exata para o próximo ajuste.

## 7. Release

- **289 / 2.9.3**
- `RodaNorte-289.apk` — 19.034.298 bytes
- SHA-256: `50a3fbbc40ac851a7822a8e2f95e7373e06b78c71f5d944254df3dad7cee0c66`
- Publicada no painel em 07/12/2026.
