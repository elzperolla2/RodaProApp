# Km de busca do passageiro no inDrive — APK 288 / 2.9.2

## Sintoma

No card do RodaNorte, ofertas do inDrive mostravam **Embarque 0,0 km**. Todas
as outras plataformas liam o embarque normalmente.

## Investigação (com dados, não palpite)

Painel, conta do motorista, ofertas por plataforma com embarque lido:

| Plataforma | Ofertas | Com embarque |
|---|---:|---:|
| Urbano | 16 | 16 |
| RápidoCar | 33 | 28 |
| La Move | 6 | 6 |
| Urban66 | 4 | 4 |
| Uber | 2 | 2 |
| **inDrive** | **7** | **0** |

Os tempos lidos eram sempre `km × 2 min` (ETA a 30 km/h) — sinal de que o
card do inDrive só expõe **uma** distância em texto.

Os prints tirados no momento das ofertas estão na tabela `captures` do
painel. Extraímos 3 screenshots reais do inDrive (R$ 15 e R$ 26) e a leitura
visual transcreveu o card linha a linha:

```
Online
~634 m            ← distância de BUSCA do passageiro (til!)
R$ 15             ← oferta do passageiro
Kel               ← nome
4.86              ← nota
(11)              ← avaliações
Agora mesmo
A Avenida Transcontinental 1853
(Riachuelo)
B Rua Antônio Gomes de Amorim, 4393 (Ji-Paraná, RO)
PIX
```

Variante com mapa: `Pedido de viagem / 9,0 km / B / 1 min / 570 m` e no card
`~570 m` + `Aceitar por R$ 15` + chips `R$ 17 | R$ 18`.

## Causa raiz

O parser genérico via a distância do "~" como a única perna e a regra
"uma perna = viagem, embarque 0" gravava a **busca como se fosse viagem**.
Por isso o R$/km saía absurdo (R$ 15 / 0,634 km = R$ 23,66/km,
"EXTRAORDINÁRIA") e o card exibia Embarque 0,0 km.

## Correção

1. **`parseIndrive`** (novo, em `RideTextAndRouteParser`):
   - distância com `~` ("~570 m", "~4,6 km") = **embarque**;
   - fallback: sem o `~`, a primeira distância do card é o embarque;
   - qualquer OUTRA distância (ex.: "9,0 km" do mapa, quando acessível) =
     viagem; eco igual ao embarque (balão) é descartado;
   - tarifa = primeiro `R$` do card (nunca os chips R$ 17/R$ 18);
   - marcadores `A `/`B ` do inDrive são removidos dos endereços;
   - sem viagem em texto, `tripDistanceKm = 0` — o app não inventa número.
2. **Motor** (`RideEvaluationEngine`): viagem não informada
   (`tripDistanceKm <= 0`) ⇒ avaliação **INCOMPLETA**, nota limitada a
   MÉDIA. O R$/km nunca mais é calculado sobre a distância de busca como se
   fosse viagem.
3. **Log do Robô**: quando o embarque não for lido, o motivo anexa o texto
   bruto do card (`EMBARQUE NÃO LIDO — texto: …`) para autodiagnóstico.

## Testes (formatos literais dos prints)

- `indrive pickup distance uses tilde marker and not the suggestion chips`
- `indrive pickup with comma kilometers keeps passenger fare`
- `indrive map label becomes trip when exposed as text`
- `indrive offer without trip distance is evaluated as incomplete`

**98 testes JVM, 0 falhas**; `lint`, `assembleDebug` e `assembleRelease`
passaram.

## Limitação declarada

O inDrive não expõe a distância da viagem como texto acessível (só no mapa
renderizado, que a acessibilidade normalmente não enxerga). Ofertas do
inDrive ficam honestamente "embarque conhecido, viagem não informada" — o
que já era o total usado antes da correção, agora com o rótulo correto e a
nota travada em MÉDIA.

## Release

- **288 / 2.9.2**
- `RodaNorte-288.apk` — 19.034.298 bytes
- SHA-256: `7e05ce7110715f0b7091f73d8c61796c48dca4400936e2a122f2fd52185f1161`
- Publicada no painel em 07/12/2026.
