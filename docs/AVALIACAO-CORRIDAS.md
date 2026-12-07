# AvaliaÃ§Ã£o de Corridas â€” motor Ãºnico, custos e critÃ©rios

Este documento descreve o motor de avaliaÃ§Ã£o de ofertas do RodaNorte depois da
correÃ§Ã£o que unificou custos, classificaÃ§Ã£o e apresentaÃ§Ã£o. A fonte de verdade Ã©
o app Android; o painel continua recebendo as corridas e o histÃ³rico.

## 1. Onde fica cada coisa

| Assunto | Arquivo |
|---|---|
| Motor, nota 0â€“100, travas e motivo | `app/app/src/main/java/com/example/domain/rides/RideEvaluationEngine.kt` |
| ConfiguraÃ§Ã£o persistida (DataStore) | `app/app/src/main/java/com/example/data/local/OverlayRobotConfigStore.kt` |
| Custos do veÃ­culo e custo fixo/hora | `app/app/src/main/java/com/example/domain/financial/FinancialEngine.kt` |
| Leitura da oferta (valor, pernas, tempos) | `app/app/src/main/java/com/example/domain/rides/RideTextAndRouteParser.kt` |
| Uso no robÃ´/overlay/notificaÃ§Ã£o | `service/RodaNorteAccessibilityService.kt`, `service/RodaNorteOverlayService.kt`, `service/RideOfferNotifier.kt` |
| HistÃ³rico e lista de Corridas | `data/repository/DriverOperationsRepository.kt`, `ui/sections/RidesCompactUi.kt`, `ui/sections/RidesScreen.kt` |
| Central de configuraÃ§Ã£o | `ui/sections/SettingsCostsAndEvaluationPage.kt` |

NÃ£o existe um segundo motor. A lista de Corridas, o card, a notificaÃ§Ã£o, o
robÃ´ e a prÃ©via da central usam o mesmo `RideEvaluationEngine`.

## 2. FÃ³rmulas

```
distÃ¢ncia_total = distÃ¢ncia_embarque + distÃ¢ncia_viagem
valor_bruto_por_km = valor_bruto / distÃ¢ncia_total (nunca sÃ³ a perna da viagem)

taxa_plataforma = valor_bruto * platformFeePercent / 100   (padrÃ£o 0)
valor_lÃ­quido_plataforma = valor_bruto - taxa_plataforma

combustÃ­vel = distÃ¢ncia_total / consumo_km_por_litro * preÃ§o_do_litro
             = distÃ¢ncia_total * (preÃ§o_do_litro / consumo_km_por_litro)

custos_variÃ¡veis = distÃ¢ncia_total *
    (manutenÃ§Ã£o_por_km + pneus_desgaste_depreciaÃ§Ã£o_por_km + outros_por_km)

custo_fixo_por_hora = custos_fixos_mensais / (dias_trabalhados * horas_por_dia)
custo_fixo_da_corrida = custo_fixo_por_hora * (tempo_total_min / 60)

lucro_estimado = valor_bruto - taxa_plataforma
                 - combustÃ­vel - custos_variÃ¡veis - custo_fixo_da_corrida

lucro_por_km = lucro_estimado / distÃ¢ncia_total
lucro_por_hora = lucro_estimado / (tempo_total_min / 60)
margem_% = lucro_estimado / valor_bruto * 100
```

O valor bruto lido no card Ã© tratado como repasse do motorista. Por isso a taxa
da plataforma comeÃ§a em **0%**; preencher esse campo sÃ³ faz sentido quando o
valor exibido pela plataforma ainda nÃ£o Ã© o repasse. Assim nenhuma taxa Ã©
descontada duas vezes.

## 3. PontuaÃ§Ã£o 0â€“100

| CritÃ©rio | Pontos | Como Ã© medido |
|---|---:|---|
| Rentabilidade por km | 30 | `lucro_por_km / (valor_ideal_por_km - custo_por_km)` |
| Ganho por hora | 20 | `lucro_por_hora / (meta_hora * 1,4)` |
| Lucro lÃ­quido estimado | 20 | `lucro_estimado / (lucro_mÃ­nimo_corrida * 2)` |
| DistÃ¢ncia e tempo de embarque | 15 | 7,5 para distÃ¢ncia + 7,5 para tempo, caindo atÃ© o dobro do limite |
| Tempo total da corrida | 10 | 10 pontos atÃ© 20 min; zero a partir de 90 min |
| Margem de lucro | 5 | `margem / margem_desejada` |

Cada componente Ã© limitado entre 0 e o peso mÃ¡ximo. A soma Ã© limitada a 100.

## 4. ClassificaÃ§Ã£o e travas de seguranÃ§a

Faixas padrÃ£o do valor bruto por km total (editÃ¡veis):

| Valor bruto por km | ClassificaÃ§Ã£o mÃ¡xima |
|---|---|
| abaixo de R$ 2,20 | RUIM |
| R$ 2,20 a R$ 2,49 | MÃ‰DIA |
| R$ 2,50 a R$ 2,99 | BOA |
| R$ 3,00 ou mais | Ã“TIMA |

A nota 0â€“100 tambÃ©m Ã© convertida em conceito:

- 85â€“100: Ã“TIMA
- 65â€“84: BOA
- 45â€“64: MÃ‰DIA
- 20â€“44: RUIM
- 0â€“19: CATÃSTROFE

O resultado final Ã© o **pior** entre a nota, a faixa de valor bruto e as travas
abaixo:

1. **PrejuÃ­zo nunca Ã© BOA/Ã“TIMA.** Se o lucro estimado for menor ou igual a
   zero, a classificaÃ§Ã£o mÃ¡xima Ã© RUIM. Essa trava nÃ£o pode ser desligada.
2. **Lucro abaixo do mÃ­nimo por corrida** rebaixa para MÃ‰DIA.
3. **Embarque acima do limite** rebaixa para MÃ‰DIA; acima de 1,5Ã— o limite
   rebaixa para RUIM. O tempo de embarque usa a mesma regra.
4. **Bairro de destino RUIM** rebaixa para MÃ‰DIA.
5. **Dados incompletos** (sem distÃ¢ncia ou sem tempo) rebaixam para MÃ‰DIA e a
   avaliaÃ§Ã£o aparece como incompleta. Tempo estimado pela distÃ¢ncia a 30 km/h
   aparece como estimado.

Exemplos verificados em teste:

| Valor bruto por km | Resultado |
|---:|---|
| R$ 1,37 | RUIM |
| R$ 1,67 | RUIM |
| R$ 1,87 | RUIM |
| R$ 2,05 | RUIM (no mÃ¡ximo MÃ‰DIA) |
| R$ 2,36 | MÃ‰DIA |
| R$ 2,80 | BOA |
| R$ 3,50 | Ã“TIMA |

## 5. Central de configuraÃ§Ã£o

ConfiguraÃ§Ãµes â†’ **Custos e AvaliaÃ§Ã£o de Corridas**, com trÃªs abas:

### Custos
- PreÃ§o da gasolina (ou energia, se o veÃ­culo for elÃ©trico).
- Consumo mÃ©dio (km/L ou km/kWh).
- ManutenÃ§Ã£o por km.
- Pneus, desgaste e depreciaÃ§Ã£o por km.
- Outros custos variÃ¡veis por km.
- Custos fixos mensais.
- Dias trabalhados/mÃªs.
- Horas trabalhadas/dia.
- Dados do veÃ­culo (modelo, placa, odÃ´metro e tanque/bateria).
- Resumo fixo: custo variÃ¡vel/km, combustÃ­vel/km, custo fixo/hora e custo
  total estimado/km (rateio a 30 km/h).

### CritÃ©rios
- Faixas de valor bruto por km: mÃ­nimo, bom e ideal.
- Ganho mÃ­nimo por hora (lÃ­quido).
- Lucro mÃ­nimo por corrida.
- Tempo mÃ¡ximo de embarque.
- DistÃ¢ncia mÃ¡xima de embarque.
- Margem desejada.
- Valor mÃ­nimo da oferta.
- Taxa da plataforma (padrÃ£o 0).

### PreferÃªncias
- Ativar/desativar combustÃ­vel, manutenÃ§Ã£o/desgaste e custos fixos.
- Rebaixar embarque acima do limite.
- ExibiÃ§Ã£o do lucro (percentual ou valor lÃ­quido).
- PrÃ©via de classificaÃ§Ã£o usando o mesmo motor.
- Restaurar critÃ©rios e preferÃªncias (nÃ£o altera os custos do veÃ­culo).
- Salvar alteraÃ§Ãµes.

O botÃ£o **Salvar AlteraÃ§Ãµes** grava o perfil do veÃ­culo e a configuraÃ§Ã£o de
avaliaÃ§Ã£o. O serviÃ§o de acessibilidade lÃª a configuraÃ§Ã£o a cada oferta, entÃ£o a
mudanÃ§a vale imediatamente para a prÃ³xima oferta lida; nÃ£o Ã© necessÃ¡rio
reiniciar o robÃ´.

## 6. ApresentaÃ§Ã£o na tela de Corridas

A linha compacta mostra plataforma, valor, R$/km, classificaÃ§Ã£o e pontuaÃ§Ã£o.
Ao expandir, a oferta mostra:

- valor da oferta e plataforma;
- distÃ¢ncia de embarque, da viagem e total;
- valor por km;
- lucro lÃ­quido estimado;
- lucro por hora;
- pontuaÃ§Ã£o 0â€“100;
- classificaÃ§Ã£o final;
- motivo da classificaÃ§Ã£o, por exemplo:
  `RUIM: valor por quilÃ´metro abaixo do mÃ­nimo (1,37/km), embarque distante e baixa rentabilidade.`

O histÃ³rico usa `classifyStoredRide`, que aplica exatamente as mesmas travas e
faixas sobre os dados salvos.

## 7. MigraÃ§Ã£o de configuraÃ§Ãµes antigas

A configuraÃ§Ã£o ganhou `config_version = 2`. InstalaÃ§Ãµes que ainda estavam com
as faixas antigas **1,80 / 2,20 / 2,80** sÃ£o migradas para **2,20 / 2,50 /
3,00**. Faixas personalizadas sÃ£o preservadas. O custo fixo passa a ser
considerado por padrÃ£o em configuraÃ§Ãµes antigas; o motorista pode desligar na
aba PreferÃªncias.

## 8. Testes

Arquivo novo: `app/app/src/test/java/com/example/RideEvaluationClassificationTest.kt`.

Casos:

- faixas 1,37 / 1,67 / 1,87 / 2,05 / 2,36 / 2,80 / 3,50;
- 1,37/km com ganho por hora alto continua RUIM;
- distÃ¢ncia total inclui embarque + viagem;
- prejuÃ­zo com valor bruto alto continua RUIM;
- embarque acima do limite rebaixa para MÃ‰DIA;
- dados incompletos sÃ£o identificados;
- taxa de plataforma em 0 nÃ£o desconta duas vezes;
- auto-aceite rejeita corrida barata.

Resultado: **87 testes JVM, 0 falhas**. `lint` e `assembleDebug` passaram.
ValidaÃ§Ã£o manual no emulador: oferta simulada de R$ 18,50 com 7,0 km totais
apareceu como **BOA 93**, com embarque 1,2 km, viagem 5,8 km, lucro/hora e
motivo na expansÃ£o.

## 9. LimitaÃ§Ãµes conhecidas

- O tempo de embarque Ã© lido quando o card separa as pernas; quando nÃ£o, Ã©
  estimado a 30 km/h e marcado como estimado.
- O histÃ³rico Ã© reclassificado com a configuraÃ§Ã£o atual; mudar critÃ©rios muda a
  leitura de corridas antigas, o que Ã© intencional para manter a mesma rÃ©gua.
- O custo fixo por km no resumo usa 30 km/h como referÃªncia; o motor usa o
  tempo real da oferta.
- A taxa de plataforma deve ficar em 0% quando o valor do card jÃ¡ Ã© o repasse.
