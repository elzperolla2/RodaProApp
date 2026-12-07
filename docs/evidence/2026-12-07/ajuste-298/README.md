# Tempo padronizado por distância para todas as plataformas — APK 298 / 2.9.12

Pedido do motorista: padronizar o tempo por km entre todas as plataformas, sem
API do Google, para o R$/h ficar comparável.

## Regra

`minutos = ceil(distância total ÷ velocidade média)`

- Vale para **todas as plataformas** cadastradas.
- Velocidade padrão: **30 km/h**, editável em **Custos e Avaliação → Critérios →
  Tempo estimado**.
- O tempo do card da plataforma **não entra** na conta (ele varia de formato e de
  critério entre os apps).
- Ofertas sem distância usam o tempo do card como reserva.
- O card/notificação mostram o tempo estimado com `~` (ex.: `~21 min`).
- R$/km e R$/h são **brutos**; o lucro continua líquido e é o que decide nota,
  travas e filtros.

Sem Google Matrix e sem depender de rede: é uma divisão por uma velocidade média.
No futuro, a mesma função pode receber o tempo real da rota (OSRM do painel ou
Google) sem mudar o resto do app.

## Impacto com as ofertas reais do aparelho (simulação a 30 km/h)

| Plataforma | R$/h médio antes | R$/h médio com a regra |
|---|---|---|
| Urbano Norte | 65,1 | 68,2 |
| RápidoCar | 97,7 | 83,8 |
| La Move | 180,3 | 80,4 |
| Urban66 | 120,6 | 64,2 |

Urbano e RápidoCar já estavam perto de 30 km/h e mudam pouco; La Move e Urban66
caem para um valor comparável (antes o tempo de embarque não entrava).

## O que mudou no código

- `RideEvaluationEngine`: tempo total e tempo de embarque calculados pela
  distância a `estimatedTimeSpeedKmh` (padrão 30). O tempo do card fica só como
  reserva quando não há distância.
- `RideEvaluationConfig.estimatedTimeSpeedKmh` + persistência no
  `OverlayRobotConfigStore`.
- Tela **Custos e Avaliação → Critérios → Tempo estimado**: campo de velocidade.
  A prévia mostra o tempo estimado e não pede mais minutos manualmente.
- Card/notificação usam `evaluation.totalMinutes` e marcam `~` quando estimado.
- O histórico grava o mesmo tempo usado na avaliação.

## O que continua igual

- Fórmulas de lucro, custos, nota, travas e filtros do robô (só a base de tempo
  mudou, e agora é igual para todos).
- Pausa/retomada do GPS (296), notificação-card (295) e correção de base de
  tempo (297) preservadas.
- `applicationId`, assinatura e R8 intactos.

## Verificação

- `gradlew.bat test` — **107 testes JVM, 0 falhas** (novo: mesma distância com
  tempos de card diferentes gera o mesmo tempo/R$/h; regra desligada volta ao
  card).
- `lint`, `assembleDebug` e `assembleRelease` (R8) — BUILD SUCCESSFUL.
- APK: **5.374.952 bytes**.
- SHA-256: `1d0364c0ff08c4d40160e0c8380323b89fa8873c5b81b4159935bc08eb032f25`.
- Assinatura: `629893e23eddeba08a137321cbb7422852a1885b12e9e42b64571434ca143a9`.
- Publicado no painel como versão 298 e conferido em `/api/v1/app/latest.apk`.

## Pendência

Confirmar no aparelho: a mesma oferta da Urbano Norte deve continuar ~21 min
(10,42 km a 30 km/h) e a La Move/Urban66 devem mostrar `~10`/`~18 min`, com o
R$/h comparável. Ajustar a velocidade em Configurações se o trânsito local pedir
outro valor.
