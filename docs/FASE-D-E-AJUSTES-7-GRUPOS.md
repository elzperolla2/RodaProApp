# Fases D+E — Ajustes em 7 grupos (457 / 3.7.33)

Reestruturação completa da arquitetura de telas, configurações e
navegação aprovada por Eliezer em 27/12/2026, entregue primeiro no
canal DEV para teste. A versão final/prod só é publicada depois da
autorização dele. Sem mudança de identidade visual (tema atual
preservado), banco, `applicationId`, assinatura ou contratos da API.

## O que mudou

A tela de Ajustes agora abre numa inicial limpa com **exatamente 7
grupos**, cada um com subtítulo dinâmico com valores reais e selo de
estado quando faz sentido (robô ligado/desligado, permissões OK/
pendente). No máximo 2 níveis: **Configurações → Grupo → Configuração**.
Sem abas dentro de grupo, sem busca decorativa e **sem botão Salvar**:
tudo salva automaticamente com validação e o cabeçalho do grupo mostra
"✓ Salvo" a cada gravação concluída. O botão voltar do Android fecha o
grupo e volta para a inicial; a barra inferior continua sempre visível.

1. **Meu carro e custos** — veículo, placa, propulsão, consumo,
   preço do combustível/energia, custos por km e atalho para a tela de
   Manutenção.
2. **Avaliação de corridas** — pisos e faixas de R$/km e R$/h,
   critério de avaliação, limites de embarque e travas de segurança.
3. **Metas** — meta mensal, dias trabalhados, meta diária derivada e
   diluição do saldo (carryover).
4. **Robô de aceitação** — ligar/desligar, plataformas monitoradas,
   robôs (curtas/longas) com nota mínima, bairros e zonas, horário de
   silêncio e registro de decisões. O cartão decorativo "Filtro de
   aceite" foi removido.
5. **Cartão da corrida** — estilo, opacidade, posição, métricas
   exibidas e **exibição do lucro** (controle único, só neste grupo).
6. **Permissões do aparelho** — as 5 permissões com estado real e
   botões que abrem as telas do Android; o estado atualiza ao voltar.
7. **Minha conta e aplicativo** — conta, assinatura, conexão com o
   servidor, atualizações do app e sair.

Cada funcionalidade tem **um único destino oficial**: atalhos de outras
telas (Início, Financeiro, Manutenção, Robô, Corridas) abrem o grupo
exato em Ajustes, em vez de editores duplicados. Nenhuma configuração
foi perdida ou duplicada e nenhuma chave de persistência foi renomeada
sem compatibilidade; motor de avaliação, robô, painel e funcionamento
offline foram preservados.

## Condições da Fase B atendidas

- **Manutenção com acesso direto e intuitivo no celular**: atalho no
  grupo 1 (Meu carro e custos) e acesso pela navegação principal;
  "Editar veículo" na Manutenção volta exato para o grupo 1.
- **Financeiro e calendário com uma única estrutura oficial**:
  Financeiro/calendário é a tela única de agenda, gastos e leitura de
  metas; editar metas/pisos ali é atalho para os grupos 3 e 2, sem
  editores duplicados. O diálogo antigo de edição de meta
  (`EditMonthlyAndDailyGoalDialog`, sem uso) foi removido.
- **Dias trabalhados com uma única fonte de persistência**: a gravação
  passa por um único caminho (DataStore da configuração + espelho no
  perfil do veículo), e metas/diária derivam dessa fonte.
- **Navegação secundária com destino correto e retorno funcional**:
  atalhos abrem o grupo exato (`initialGroup`), voltar do Android e a
  seta do cabeçalho fecham o grupo para a inicial, e telas empilhadas
  (Manutenção/Financeiro) têm retorno próprio.

## Limitações conhecidas

- **Preço de combustível/energia em coluna compartilhada**: o preço do
  litro e o do kWh dividem a mesma coluna do perfil
  (`fuelPricePerLiterBrl`), sem migração de banco nesta fase. Ao
  alternar a propulsão, o valor exibido é o gravado nessa coluna —
  confira o preço depois de trocar combustão ↔ elétrico.
- **Última sincronização mostra "—"**: a navegação ainda não fornece o
  instante real da última sincronização ao grupo 7, então o campo
  mostra "—" em vez de um horário inventado.
- **Nota mínima por plataforma passa a valer**: a nota mínima
  configurada em cada robô e na regra por plataforma agora é aplicada
  de verdade na decisão de aceite automático. Se o robô aceitar menos
  corridas que antes, confira a nota mínima no grupo 4.
- **Busca real de configurações fica para refinamento**: a busca
  decorativa foi removida; uma busca funcional sobre os 7 grupos pode
  vir numa fase de refinamento. A busca de bairros no grupo 4 é real e
  continua.

## Prints (antes/depois)

Gerados sem emulador por `SettingsScreenshotTest.kt` (Robolectric +
Compose, estado realista de exemplo) em `prints/` na raiz do repo
(fora do Git): `antes-01..10` preservam as telas antigas e
`depois-01..10` mostram a inicial nova, os 7 grupos (topo e rolado),
Manutenção e Financeiro/calendário. São renderizações estáticas:
interação real (cliques, GPS, salvamento) se confirma no DEV no
aparelho.

## Testes

- `SettingsGroupsNavigationTest`: inicial com exatamente 7 grupos,
  abrir cada grupo e voltar fechando, atalho `initialGroup` abrindo o
  grupo exato, sem botão Salvar/"Filtro de aceite"/busca decorativa e
  exibição do lucro só no grupo 5.
- Suíte completa: **150/154 testes passando nos dois flavors** (dev e
  prod). As 4 falhas são pré-existentes do ambiente offline:
  `ExampleRobolectricTest` (SDK 36), `OverlayAllStylesNoTruncationTest`,
  `OverlayPremiumBuilderTest` e `ServiceNotificationTest` (SDK 34) —
  o jar `android-all` local é só do SDK 35. Lint não roda offline
  (dependência `androidx.test:runner` fora do espelho local).

## Roteiro de teste do Eliezer (DEV 457)

1. Instalar o DEV 457 e abrir **Ajustes**: conferir os 7 grupos, os
   subtítulos com seus valores reais e os selos do robô/permissões.
2. Abrir cada grupo, rolar até o fim e voltar com o botão voltar do
   Android: deve fechar o grupo e cair na inicial dos Ajustes.
3. Grupo 1: conferir veículo/custos e tocar no atalho de
   **Manutenção**; na Manutenção, "Editar veículo" deve voltar ao
   grupo 1. Alterar um custo e ver o "✓ Salvo" no topo.
4. Grupo 2: ajustar um piso de R$/km e reabrir o grupo para confirmar
   que o valor ficou salvo (sem botão Salvar).
5. Grupo 3: mudar meta mensal/dias trabalhados e conferir a meta
   diária recalculada; no Financeiro, a leitura de metas deve bater.
6. Grupo 4: conferir plataformas, nota mínima dos robôs e bairros;
   ligar/desligar o robô e ver o selo mudar na inicial.
7. Grupo 5: trocar a exibição do lucro e a opacidade; confirmar que
   esse controle só existe aqui.
8. Grupo 6: conferir as 5 permissões; abrir uma tela do Android pelo
   botão e voltar — o estado deve atualizar sozinho.
9. Grupo 7: conferir conta/assinatura, conexão e atualização do app;
   a última sincronização pode mostrar "—" (limitação conhecida).
10. Atalhos: da tela inicial/Financeiro/Robô, tocar nos atalhos de
    metas, custos e regras e confirmar que cada um abre o grupo certo.
11. Fechar e reabrir o app: valores alterados devem continuar salvos
    e o robô/cartão devem se comportar como antes.
