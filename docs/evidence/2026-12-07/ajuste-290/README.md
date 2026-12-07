# Prioridades de processamento + lista de corridas legível — APK 290 / 2.9.4

## 1. Auditoria da arquitetura (antes de mudar)

| Camada | Estado encontrado |
|---|---|
| P0 detecção/avaliação/card | já isolado: settle com teto, caminho imediato, engine < 1 ms, print fora do caminho (289) |
| P1 prints | **falha de design**: upload fire-and-forget no mesmo `Dispatchers.IO`, sem persistência, sem retry — app fechado = print perdido |
| P2 sync/mural/backup | `Dispatchers.IO` sem limite de concorrência |
| Filtro dHash | **não existe** no projeto (verificado por varredura) — nenhum evento é descartado por hash |
| Decisão depende de rede? | **não** — avaliação é 100% local; upload já era pós-card |

## 2. Sistema de prioridades implementado

**P0 — tempo real (intocado):** AccessibilityService, leitura, parser,
RideEvaluationEngine, robô, overlay. Nenhuma requisição de rede no caminho.

**P1 — prints (`data/local/PrintUploadQueue.kt`, novo):**
- captura necessária continua no fluxo; o **upload** sai dele;
- JPEG gravado em `filesDir/print_queue` (json + jpg por oferta) —
  **persistente**: app fechado no meio = arquivo continua lá;
- thread ÚNICA `rn-print-upload`, `Thread.MIN_PRIORITY`;
- retentativa com backoff (5 s→60 s, 3 falhas seguidas = espera o próximo
  kick); kicks: novo print, rede voltou (NetworkMonitor flow), service
  connect, ciclo de 5 min;
- **P0 primeiro**: enquanto o robô processa uma oferta (`markP0Busy`), a
  drenagem ADIA e sai — sem polling, sem acordar a thread;
- offline: nem tenta;
- teto de disco: no máx. 200 pendentes, mais antigos descartados —
  **executado em `finally`, todo caminho de saída**.

**P2 — secundárias:** `backgroundScope` do repositório com
`Dispatchers.IO.limitedParallelism(2)` — sync, mural e backup nunca
disputam as threads entre si.

## 3. Bugs achados pelos próprios testes (e corrigidos)

1. Retenção de disco era pulada quando o dreno desistia (3 falhas) ou
   estava offline — agora roda no `finally`.
2. Dois drenos simultâneos sobre os mesmos arquivos — mutex atômico.
3. Teste do P0 revelou que a "espera educada" era um polling bloqueante
   que consumia o relógio e subia o print dentro da janela do P0 —
   trocado por ADIAR e sair (melhor para bateria também).
4. Enfileiramento automático (kick) atrapalhava o teste síncrono —
   `autoKickOnEnqueue` (default ligado; testes desligam).

## 4. Testes (concorrência, offline, sobrecarga, reinício)

`PrintUploadQueueTest` (JVM puro, determinístico):
- `prints sobrevivem ao fechamento do app e reenviam no proximo arranque`
- `sem internet a fila nao tenta e preserva os arquivos`
- `p0 ocupado suspende o envio ate o robo liberar`
- `retentativa com backoff e teto de disco` (80 jobs, falha total → ≤ 50 no disco)

**104 testes JVM, 0 falhas**; `lint`, `assembleDebug`, `assembleRelease` verdes.

## 5. Tela Corridas: valores cortados (relato do usuário + print)

O print mostrava 6 de 9 valores truncados (`R$ 13,...`, um `R$...`). Causa
matemática: as caixas fixas da linha somavam ~336 dp e o valor em R$ recebia
o que sobrasse (~24 dp ou zero). Os maiores consumidores: pílula
"EXCELENTE 96" (~90 dp sem limite) e selo "RápidoC." (68 dp).

Correções (tela estreita):
- pílula compacta: `EXC. 92` / `EXTRA 99` (nome completo segue no card expandido);
- selo com monograma: `RC`, `iD`, `U6`, `LM`, `Urb` (54 dp);
- R$/km compacto (máx. 64 dp), hora 9 sp, padding 8 dp;
- agora o valor em R$ recebe ~90-100 dp — cabe sempre;
- cabeçalho: linha da média sem "R$ " redundante (não trunca mais);
- **vale para Tocadas e Aceitas** (mesma linha de renderização).

## 6. Release

- **290 / 2.9.4**
- `RodaNorte-290.apk` — 19.050.682 bytes
- SHA-256: `3d2158214c3037625b071931ba8af4bbf3590d921efa83ca84747a21ca56d83f`
- Publicada no painel em 07/12/2026.

## 7. Validação em aparelho

Medição de P0 já embutida (RodaPerf em `adb logcat -s RodaPerf` e aba Log).
Fila de prints: `adb shell ls files/print_queue` mostra pendências; com rede,
esvazia em segundos sem tocar o robô.
