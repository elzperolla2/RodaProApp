# AvaliaÃ§Ã£o de corridas â€” APK 276 / 2.8.25

## Objetivo

Corrigir o motor que classificava quase toda oferta como BOA/Ã“TIMA e criar a
central **Custos e AvaliaÃ§Ã£o de Corridas**, com custos, critÃ©rios, preferÃªncias
e prÃ©via usando o mesmo motor do robÃ´.

## O que mudou

### Motor Ãºnico

- `RideEvaluationEngine.evaluateOffer` passou a usar distÃ¢ncia total
  (embarque + viagem), custo de combustÃ­vel, manutenÃ§Ã£o, pneus/desgaste, outros
  variÃ¡veis e custo fixo rateado por hora.
- Nota 0â€“100 com pesos 30/20/20/15/10/5 (R$/km, R$/h, lucro, embarque, tempo
  total e margem).
- Travas de seguranÃ§a:
  - valor bruto por km abaixo de R$ 2,20 nunca Ã© BOA/Ã“TIMA;
  - prejuÃ­zo nunca Ã© BOA/Ã“TIMA (trava nÃ£o desativÃ¡vel);
  - lucro abaixo do mÃ­nimo por corrida rebaixa para MÃ‰DIA;
  - embarque acima do limite rebaixa para MÃ‰DIA (1,5Ã— acima â†’ RUIM);
  - bairro RUIM rebaixa para MÃ‰DIA;
  - dados incompletos rebaixam para MÃ‰DIA.
- Faixas padrÃ£o: abaixo de 2,20 RUIM; 2,20â€“2,49 MÃ‰DIA; 2,50â€“2,99 BOA;
  3,00+ Ã“TIMA.
- `classifyStoredRide` usa o mesmo classificador no histÃ³rico, entÃ£o a lista de
  Corridas nÃ£o diverge mais do card.
- ConfiguraÃ§Ã£o antiga 1,80/2,20/2,80 Ã© migrada para 2,20/2,50/3,00
  (`config_version = 2`).

### Central de configuraÃ§Ã£o

ConfiguraÃ§Ãµes â†’ **Custos e AvaliaÃ§Ã£o de Corridas**, em trÃªs abas:

- **Custos**: gasolina/energia, consumo, manutenÃ§Ã£o/km, pneus e desgaste/km,
  outros variÃ¡veis/km, fixos mensais, dias/mÃªs, horas/dia e dados do veÃ­culo.
- **CritÃ©rios**: faixas mÃ­nima/boa/ideal por km, ganho mÃ­nimo por hora, lucro
  mÃ­nimo por corrida, tempo/distÃ¢ncia mÃ¡xima de embarque, margem desejada,
  valor mÃ­nimo da oferta e taxa da plataforma.
- **PreferÃªncias**: ativar/desativar custos, trava de embarque, exibiÃ§Ã£o do
  lucro, prÃ©via de classificaÃ§Ã£o e restauraÃ§Ã£o de padrÃµes.

O botÃ£o **Salvar AlteraÃ§Ãµes** aplica na prÃ³xima oferta lida; o serviÃ§o lÃª a
configuraÃ§Ã£o a cada oferta.

### Tela de Corridas

A linha compacta mostra plataforma, valor, R$/km, classificaÃ§Ã£o e pontuaÃ§Ã£o.
Ao expandir: valor, plataforma, embarque, viagem, total, R$/km, lucro lÃ­quido,
lucro/hora, pontuaÃ§Ã£o 0â€“100, classificaÃ§Ã£o e motivo.

## FÃ³rmulas

```
distÃ¢ncia_total = embarque + viagem
valor_bruto_por_km = valor / distÃ¢ncia_total
combustÃ­vel = distÃ¢ncia_total / consumo Ã— preÃ§o
custos_variÃ¡veis = distÃ¢ncia_total Ã— (manutenÃ§Ã£o + pneus/desgaste + outros)
custo_fixo_hora = fixos_mensais / (dias Ã— horas)
lucro = valor - taxa - combustÃ­vel - variÃ¡veis - custo_fixo_da_corrida
lucro_hora = lucro / (tempo_total / 60)
```

A taxa da plataforma comeÃ§a em 0% porque o valor lido no card normalmente jÃ¡ Ã©
o repasse; assim nada Ã© descontado duas vezes.

## Testes

- `RideEvaluationClassificationTest`: 8 casos novos, incluindo 1,37 / 1,67 /
  1,87 / 2,05 / 2,36 / 2,80 / 3,50 por km, prejuÃ­zo, embarque distante, dados
  incompletos e auto-aceite.
- SuÃ­te completa: **87 testes JVM, 0 falhas**.
- `lint`: BUILD SUCCESSFUL.
- `assembleDebug` e `assembleRelease`: BUILD SUCCESSFUL.
- Emulador: oferta simulada de R$ 18,50 / 7,0 km totais = BOA 93, com todos os
  campos e motivo na expansÃ£o.

## EvidÃªncias

- `01-hub.png` â€” hub com Custos e AvaliaÃ§Ã£o de Corridas.
- `02-custos.png` â€” aba Custos com resumo e campos.
- `03-criterios.png` â€” faixas e metas de seguranÃ§a.
- `04-preferencias-previa.png` â€” prÃ©via classificando uma oferta.
- `05-corrida-expandida.png` â€” corrida BOA 93 com motivo.
- `06-robo-regras.png` â€” Regras do robÃ´ sem configuraÃ§Ãµes duplicadas.

## Release

- **276 / 2.8.25**
- Arquivo: `RodaNorte-276.apk` (18.985.150 bytes)
- SHA-256: `c2fd28083dd73a1ebcdc4963d21a8d68c3d47258bc2f3dab63a6be1177ffbe8c`
- Publicada no painel em 06/12/2026.
- Download: `http://127.0.0.1:3100/api/v1/app/latest.apk`

## PendÃªncias

- O tempo de embarque Ã© estimado a 30 km/h quando o card nÃ£o separa as pernas;
  fica marcado como estimado.
- O histÃ³rico Ã© reclassificado com a configuraÃ§Ã£o atual.
- O custo fixo por km do resumo usa 30 km/h como referÃªncia; o motor usa o
  tempo real da oferta.
