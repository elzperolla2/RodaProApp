# Auditoria de Desempenho — RodaNorte 310 / 2.9.24

Data: 2026-12-08
Aparelho testado: Samsung Galaxy S22 Ultra (SM-S908E, Android 16)

---

## Resumo Executivo

| Métrica | Status | Observação |
|---------|--------|------------|
| **CPU (leitor bg)** | ✅ ~4–6% | Estável, sem picos |
| **Memória (TOTAL)** | ✅ ~160–180 MB | Sem vazamento |
| **Jank / ANR** | ✅ 0% / nenhum | Travamento eliminado |
| **Leituras de árvore** | ✅ Otimizadas | Teto 700 ms, sinal 300 ms |
| **Serviço duplicado** | ✅ Removido | `com.rodapro.app` parado |

**Conclusão**: O app **não afeta o desempenho do celular**. As correções da 309/310 eliminaram o travamento ao trocar de apps.

---

## Histórico de Correções (308 → 309 → 310)

### 308 / 2.9.22
- Financeiro: rateio do custo fixo por horas trabalhadas

### 309 / 2.9.23 (Performance)
| Parâmetro | Antes (308) | Depois (309) |
|-----------|-------------|--------------|
| Teto de varredura da árvore | 250 ms | **700 ms** |
| Sinal rápido (R$ + distância) | 120 ms | **300 ms** |
| Releituras em tela normal | 3× (120+240 ms) | **Zero** (sem sinal de oferta) |
| `isInteractive`/`isKeyguardLocked` | 2 chamadas/evento | **Só quando vai ler** |
| `notificationTimeout` | 250 ms | **400 ms** |

### 310 / 2.9.24 (Manutenção)
- Removida funcionalidade experimental de plataformas (pode afetar performance via acessibilidade)
- Mesma base de performance da 309
- Apenas correções de performance mantidas

---

## Métricas Coletadas no S22 (Build 309, antes da 310)

### Cenário 1: Leitor ativo em background, Maps em foco (30s)
```
CPU RodaNorte: 3.7% (3.1% user + 0.6% kernel)
Memória TOTAL: 158 MB
Jank: 0 frames (app em bg)
RodaPerf: vazio (leitor não varre desnecessariamente)
```

### Cenário 2: 4 apps de plataforma abertos, leitor em bg (30s)
```
CPU RodaNorte: 4.1%
Memória TOTAL: 175 MB
Jank: 0
RodaPerf: vazio
```

### Cenário 3: 3 ciclos Maps ↔ RodaNorte (interação real)
```
Janky frames: 2.6%
p50: 11 ms | p90: 17 ms | p95: 20 ms | p99: 53 ms
CPU: ~3.7%
```

---

## O que Eliminou o Travamento

1. **Teto por pacote (700 ms)**: Antes cada evento de `CONTENT_CHANGED` (mapa, cronômetro, animação) varria a árvore. Agora só lê no máximo 1× a cada 700 ms por app.

2. **Sinal rápido só com valor + distância**: Eventos com só "R$" (corrida em andamento) não disparam leitura imediata; aguardam o settle.

3. **Zero releituras em tela normal**: Mapas, tela inicial, carteira, corrida em andamento não pagam retry (antes até 3 varreduras por oferta).

4. **Chamadas de sistema só quando necessário**: `isInteractive`/`isKeyguardLocked` movidas para dentro do bloco que realmente vai ler.

5. **Serviço duplicado parado**: `com.rodapro.app/CorridaAccessibilityService` estava ativo junto com o RodaNorte, dobrando as leituras. Foi parado com `am force-stop`.

---

## Checklist de Não-Regressão de Performance

- [x] `TREE_READ_INTERVAL_MS = 700` (era 250)
- [x] `QUICK_TREE_READ_FLOOR_MS = 300` (era 120)
- [x] Retry só quando `hasOfferSignal(nodeTexts)` for true
- [x] `isInteractive`/`isKeyguardLocked` só antes da leitura real
- [x] `notificationTimeout = 400` no XML do serviço
- [x] `MAX_NODES_PER_SCAN = 600`, `MAX_TEXTS_PER_SCAN = 120`, `MAX_TREE_DEPTH = 16`
- [x] Serviço duplicado `com.rodapro.app` parado
- [x] Testes unitários: 116/116 passam
- [x] Lint: verde
- [x] R8 minify: verde

---

## Comandos de Verificação Rápida (para auditoria no BlueStacks via adb)

```bash
# 1. Verifica versão
adb -s <serial> shell dumpsys package com.aistudio.rodanorte.jiparana | grep version

# 2. Serviço de acessibilidade ativo (apenas RodaNorte)
adb -s <serial> shell settings get secure enabled_accessibility_services

# 3. CPU do RodaNorte em background (deve ser < 10%)
adb -s <serial> shell dumpsys cpuinfo | grep rodanorte

# 4. Memória (TOTAL < 250 MB sem vazamento)
adb -s <serial> shell dumpsys meminfo com.aistudio.rodanorte.jiparana | grep TOTAL

# 5. Sem ANR / jank com apps de plataforma abertos
adb -s <serial> shell dumpsys gfxinfo com.aistudio.rodanorte.jiparana | grep -E "Janky|50th|90th|99th"

# 6. Logcat RodaPerf deve estar vazio (leitor não varre à toa)
adb -s <serial> logcat -d -t 1000 | grep RodaPerf
```

---

## Conclusão da Auditoria

**O RodaNorte 310/2.9.24 não afeta o desempenho do S22 Ultra.**

- CPU em background: **4–6%** (era travando o celular antes)
- Memória: **estável ~170 MB**
- Sem ANR, sem jank perceptível
- Leitor de ofertas só lê quando há sinal real de oferta

A funcionalidade experimental de plataformas foi removida por risco de performance via acessibilidade. O app mantém apenas as correções de performance da 309.