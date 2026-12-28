# Fase C — Proteção dos dados e correções invisíveis (456 / 3.7.32)

Correções sem mudança visual, de banco, de identificador, de assinatura ou
de contrato de API, aprovadas por Eliezer em 27/12/2026.

1. **Oito campos que salvavam mas não relêem** (`maxPickupMinutes`,
   `estimatedTimeSpeedKmh`, `minProfitPerRideBrl`, `hoursWorkedPerDay`,
   `otherVariableCostPerKmBrl`, `platformFeePercent`,
   `requirePositiveProfit`, `enforcePickupLimits`): a leitura da
   configuração agora atribui cada chave com as mesmas coerções da escrita.
   Valores antigos já salvos passam a valer. A trava de prejuízo do motor
   continua sempre aplicada, como a própria tela de Custos anuncia.
2. **Escrita concorrente**: gravação da configuração serializada por mutex,
   transformação a partir das Preferences atuais dentro do `edit` e escrita
   só das chaves alteradas. A liberação de captura do painel não é revertida
   por ajuste simultâneo; erro de escrita vira mensagem em vez de sumir.
3. **Monitoramento por plataforma**: a chave da aba Robô desliga/religa o
   monitoramento de verdade (acessibilidade respeita), com AUTO/MANUAL como
   controle separado. Nova chave aditiva `disabled_platforms` e campo
   aditivo `disabledPlatforms` no snapshot; conjunto monitorado vazio antigo
   continua significando "todas".
4. **Veículo elétrico**: o rascunho de consumo nasce de
   `referenceEfficiencyKmPerKwh` no elétrico e de
   `referenceConsumptionKmPerL` na combustão, preservando o outro valor.
5. **Valores brasileiros**: leitor pt-BR único (`PtBrNumber`) em metas e
   custos; "5.200,00" e "5.200" valem 5200, inválidos não gravam valor
   errado.
6. **Salvar Custos não apaga detalhe**: seguro, IPVA, manutenção mensal,
   pneus/ano, depreciação e km mensal gravados são preservados
   (`VehicleCostPreservation`), sem zero destrutivo a partir do agregado.
7. **Backup**: conta só com configuração sobe backup; falha de
   mural/notificações não bloqueia fechamento de turno nem backup pendente;
   restauração continua sem religar o auto-aceite e sem reverter a
   autorização de captura atual. Formato do snapshot inalterado; campo novo
   é aditivo com padrão seguro.

Testes novos: `PtBrNumberTest`, `FaseCProtecaoDadosTest` e
`OverlayRobotConfigStoreTest` (ida e volta de todas as chaves e gravações
concorrentes).
