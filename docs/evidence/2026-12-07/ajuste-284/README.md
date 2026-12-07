# Configurações vinculadas à conta — APK 284 / 2.8.33

## O que já era sincronizado

O snapshot da conta (`PUT /api/v1/backup`) já levava grande parte das
configurações:

| Grupo | Onde fica | No snapshot |
|---|---|---|
| Overlay (estilo, duração, opacidade, posição, escala, métricas, vibração) | DataStore `rodanorte_overlay_robot_config` | sim |
| Robô (modo por plataforma, filtros por plataforma, aceite automático, nota mínima, limites) | idem | sim |
| Avaliação (critérios, faixas R$/km e R$/h, margem, travas) | idem | sim |
| Metas (diária, mensal, dias trabalhados, carryover) | idem | sim |
| Horário silencioso e "só boas ofertas" | idem | sim |
| Veículo (modelo, combustível, consumo, tanque) | Room `vehicle_profiles` | sim |
| Bairros e riscos | Room `neighborhood_rules` | sim |
| Abastecimentos, despesas, jornadas, corridas | Room | sim |
| Ofertas TOCADAS do turno aberto | Room | sim (a partir da 283) |

## Lacunas encontradas e corrigidas nesta versão

1. **Plataformas monitoradas** eram alteradas na tela, mas nunca gravadas no
   DataStore. Ao fechar o app, o liga/desliga voltava ao padrão e o snapshot
   não levava a escolha.
   - Nova chave `monitored_platforms`.
   - Leitura e escrita no `OverlayRobotConfigStore`.
   - Entra no snapshot junto do restante da configuração.
2. **Manutenção** (itens e registros) não estava no `AccountSnapshot`.
   - Novos campos `maintenanceItems` e `maintenanceLogs`.
   - DAO ganhou `getItemsOnce` / `getLogsOnce`.
   - Restauração grava os dois com o `driverId` da conta logada.
   - Snapshot antigo, sem esses campos, continua desserializando (defaults).

## O que continua local de propósito

| Item | Motivo |
|---|---|
| Sessão, token e biometria | segurança e vínculo com o aparelho |
| PIN do robô (`RobotLockStore`) | trava local, não deve viajar no backup |
| Chaves internas (`ResilientCryptoManager`) | material criptográfico do aparelho |
| Onboarding, aviso de atualização, dedupe de notificação | estado efêmero de UI |
| Fila de pendências (`DaySessionStore`) | operacional do aparelho |

## Quando o backup acontece

- corrida registrada ou tocada;
- corrida tocada aceita;
- alteração de qualquer configuração (marca pendência);
- encerramento de turno;
- ciclo de 5 minutos com pendência;
- ao sair do app (`ON_STOP`).

## Verificação

- **94 testes JVM, 0 falhas** (novo teste de round-trip do snapshot com
  manutenção + configurações).
- `lint`, `assembleDebug` e `assembleRelease` passaram.
- Painel: 16 testes, `tsc` limpo.

## Release

- **284 / 2.8.33**
- `RodaNorte-284.apk` — 19.034.302 bytes
- SHA-256: `a19b9f6788b148b42881d61a409e8783e584b292ef258fc9626a42ea009dff25`
- Publicada no painel em 07/12/2026.
