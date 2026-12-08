# Ajuste do líquido real no início do turno — 2026-12-08

Data: 2026-12-08

## Sintoma

No snapshot real do motorista (08/12, ~08:46, UTC-3), o cockpit de Hoje mostrava
“Líquido real” de aproximadamente **-R$ 10,25** depois de duas corridas:

| Item | Valor |
|---|---|
| Corridas 232 + 237 (LAMOVE) | R$ 11,04 + R$ 11,00 = R$ 22,04 líquido |
| Distância somada | 4,64 km + 4,36 km = 9,00 km |
| Custo variável | ≈ R$ 6,14 |
| Custo fixo debitado | R$ 26,15 (dia inteiro) |
| Resultado | 22,04 − 6,14 − 26,15 ≈ **-R$ 10,25** |

A jornada tinha começado às 08:18 e o custo fixo diário inteiro era reconhecido
no primeiro minuto do turno.

## Correção

O custo fixo passou a ser reconhecido por **competência de tempo trabalhado**:

```
custo = custoFixoDoDia × min(1, horasTrabalhadas / horasPlanejadasDia)
```

- `FinancialEngine.proratedDailyFixedCost` / `proratedFixedCostsForWindow`;
- pausas não contam; jornada em andamento conta até `now`;
- o rateio é agrupado por dia-calendário: duas jornadas no mesmo dia nunca
  cobram o dia duas vezes;
- dias com corrida registrada mas sem jornada mantêm o custo diário cheio;
- `includeFixedCost` continua aplicado pelo chamador (Home e calendário zeram
  quando o toggle está desligado; métricas de período reportam o acumulado e
  aplicam só se ligado).

O cenário real agora fecha em **+R$ 14,37** (fixo de 28 min ≈ R$ 1,53, em vez
de R$ 26,15).

## Testes

`RodaNorteDomainUnitTests.kt` ganhou dois casos:

- `home summary prorates the daily fixed cost by the hours actually worked` —
  reproduz o snapshot real e exige líquido positivo;
- `fixed cost is charged once per day and never exceeds the daily value` —
  duas jornadas (5 h + 4 h) cobram R$ 26,00 uma única vez.

## Verificação

- `.\gradlew.bat :app:testDebugUnitTest` → **116 testes**, 0 falhas, 0 erros
  (83 na classe de domínio, incluindo os dois novos);
- `.\gradlew.bat :app:lintDebug` → exit 0;
- `.\gradlew.bat :app:assembleDebug` → exit 0.

## Pendências

- Validação em aparelho físico não executada nesta estação; o emulador Android
  15 (`emulator-5554`) permanece disponível.
- Release 308 / novo `versionCode` **não** foi gerado nem publicado; o ajuste
  está no código e nos testes.
