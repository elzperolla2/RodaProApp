# Robô em cards separados — APK 287 / 2.9.1

Continuação da auditoria de interface (286). Era a pendência mais pesada: a
página do Robô tinha um card único de ~500 linhas contendo interruptores,
abas, plataformas, regras, regras por plataforma e log — aninhamento que
poluía a leitura.

## Estrutura nova

| Item | testTag | Conteúdo |
|---|---|---|
| Banner Hard-Lock (se travado) | — | como antes |
| Status da captura de prints | `settings_capture_status_card` | como antes |
| **Robô & Bolha** | `settings_robot_card` | só os 2 interruptores |
| Faixa de abas | `settings_robot_tab_*` | fora de card, item próprio |
| **Plataformas** (aba 0) | `settings_robot_platforms_card` | descrição + lista com AUTO/MANUAL |
| **Regras do robô** (aba 1) | `settings_robot_rules_card` | filtro de aceite, nota mínima, limites próprios, bairros, dados completos |
| **Regras por plataforma** (aba 1) | `settings_robot_platform_rules_card` | chips, toggle e campos por plataforma |
| **Salvar Configurações** (aba 1) | `settings_save_robot_button` | botão de tela inteira, fora de card |
| **Log de captura** (aba 2) | `settings_robot_log_card` | eventos, vazio ou lista |

O intro "FILTRO DE ACEITE DO ROBÔ" deixou de ser um Surface com borda dentro
do card (caixa dentro de caixa): virou cabeçalho direto do card.

## O que NÃO mudou

- Mesmos `testTag`s existentes (novos cards receberam tags próprios).
- O botão Salvar continua **uma única chamada** `onUpdateOverlayConfig` que
  grava filtro central + regra da plataforma de uma vez.
- Nenhuma regra de negócio, estado, sync ou permissão foi tocada.

## Correções colaterais no caminho

- `val runtime` duplicado dentro do item antigo foi removido (o Log agora
  resolve o seu).
- Dois fechadores extras de escopo, detectados por contagem de chaves com
  script, foram corrigidos (o compilador acusava `when` não exaustivo).

## Verificação

- **94 testes JVM, 0 falhas**.
- `lint`, `assembleDebug` e `assembleRelease`: passaram.
- Estrutura conferida por varredura de escopo (branch fecha na linha
  esperada, antes de `SettingsPage.NEIGHBORHOODS`).

## Release

- **287 / 2.9.1**
- `RodaNorte-287.apk` — 19.034.298 bytes
- SHA-256: `3646722e5548e53fb441b3783cb24cf582b9a3a400e45befc83c9eee464359b8`
- Publicada no painel em 07/12/2026.

## Pendências seguintes

1. Roborazzi/Paparazzi (screenshot tests) — continua pendente de decisão de
   CI/dependências.
2. Validação visual em emulador/aparelho das páginas Robô e Atualizações.
