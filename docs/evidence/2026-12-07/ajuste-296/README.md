# KM do GPS continua contando depois de retomar a jornada — APK 296 / 2.9.10

Relato do motorista: pausou a jornada (o km do GPS parou, como esperado) e, ao
retomar, o km **ficou congelado no valor** e não contou mais nada.

## Causa

`LiveJourneyGpsTracker` guarda a última posição aceita (`lastValidLocation`) para
somar só o trecho entre dois fixes. Quando um fix era recusado por ser um "salto"
maior que o limite plausível (2,5 km no máximo), o ponto antigo **continuava**
como referência. Ao retomar a jornada depois de andar mais que isso durante a
pausa, o primeiro fix era recusado — e todos os seguintes também, porque a
distância até o ponto antigo só aumentava. Resultado: o km travava para sempre.

## Correção

1. **Retomada = nova âncora.** Ao (re)iniciar o rastreamento, o primeiro fix
   atual vira a nova âncora, com delta 0: o trecho rodado durante a pausa não
   entra e a contagem continua dali.
2. **Salto grande reancora.** Se mesmo assim um fix for recusado por distância
   implausível (túnel, drift, app morto), ele passa a ser a nova âncora em vez de
   manter o ponto velho — o próximo fix já conta.
3. **Fix em cache não serve de âncora.** Na retomada, uma posição com mais de
   10 s é ignorada (`Aguardando GPS atual`); senão o `lastLocation` de antes da
   pausa faria o trecho da pausa entrar no km.
4. **Jornada pausada/ausente** também arma a reancoragem para a próxima vez que
   existir jornada ativa.

Ruído (< 8 m) e precisão ruim (> 85 m) continuam sem mexer na âncora, como antes.

## O que continua igual

- Pausar jornada para o rastreamento e não soma km.
- Limites de salto (2,5 km) e velocidade (180 km/h) seguem valendo: o salto não é
  somado, só usado como nova referência.
- Nada muda em regras financeiras, odômetro manual, Hard-Lock ou robô.

## Verificação

- `gradlew.bat test` — **104 testes JVM, 0 falhas**, incluindo o novo cenário:
  teleport reancora e o movimento seguinte volta a contar.
- `lint`, `assembleDebug` e `assembleRelease` (R8) — BUILD SUCCESSFUL.
- APK: **5.374.952 bytes**.
- SHA-256: `234f2cab045b76b78a5f79f1cc3a12f8117b1863a78eaa0b7e97f87d9ed90f0f`.
- Assinatura: `629893e23eddeba08a137321cbb7422852a1885b12e9e42b645714c34ca143a9`.
- Publicado no painel como versão 296 e conferido em `/api/v1/app/latest.apk`.

O snapshot do aparelho do motorista ajudou a confirmar o cenário: a jornada
aberta estava com **3h14min de pausa acumulada** e 76,67 km de GPS — muito mais
que o salto máximo de 2,5 km, exatamente o caso em que o ponto antigo prendia a
contagem.

## Pendência

Confirmar no aparelho físico: pausar a jornada, andar alguns quilômetros,
retomar e verificar que o km volta a subir a partir do valor em que parou.

> O trecho rodado enquanto o km estava congelado **não é recuperado
> automaticamente** (os pontos recusados não foram gravados). Depois de atualizar,
> a contagem recomeça da posição atual; para acertar o trecho perdido, use a
> correção por odômetro ao encerrar a jornada.
