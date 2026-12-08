# Gastos e abastecimento gravando pela aba Gastos — APK 306 / 2.9.20

Relato do motorista: "os módulos de gastos não estão gravando; hoje abasteci
150 e não gravou no dia".

## Causa raiz (perda de dados real)

Na tela **Financeiro → Gastos**, a categoria **"Combustível / EV"** chamava
`onRegisterFueling`, mas essa callback **nunca foi ligada** em
`RodaNorteNavigation.kt`: a tela usava o valor padrão vazio
(`{ _, _, _, _, _, _ -> }`).Resultado: ao escolher combustível e tocar em
"Salvar Gasto" (inclusive no atalho de R$ 150), **nada era gravado** — nem
abastecimento, nem gasto — e nenhuma mensagem aparecia. O `registerFuelingFromFinance`
existia no ViewModel desde o início do projeto, mas não era chamado por ninguém.

O caminho de **gasto comum** (café, pneus etc.) estava ligado e gravava, mas o
feedback também não era exibido nessa tela, então dava a mesma sensação de
"não salvou".

## O que mudou

1. **Ligação dos callbacks** em `RodaNorteNavigation.kt`:
   - `onRegisterFueling = sectionsViewModel::registerFuelingFromFinance`
   - `onDeleteFueling = sectionsViewModel::deleteFueling`
   - `onClearFeedback = sectionsViewModel::clearFeedback`
2. **Feedback na tela**: a aba Gastos agora mostra a mensagem de sucesso/erro
   (snackbar) que antes ficava só no ViewModel. Se algo for recusado, o
   motorista vê o motivo em vez de achar que gravou.
3. **Litros opcionais de verdade**: o campo dizia "Litros (opcional)", mas o
   repositório recusava quantidade zero. Agora, para combustão, se o motorista
   informar só o valor (ex.: R$ 150), a quantidade é estimada pela
   **referência de R$/L já configurada no app** (a mesma usada no custo por km)
   e o gasto é lançado. A tela avisa: "Sem os litros, a quantidade é estimada
   pela média de R$ 5,80/L".
   - **Recarga elétrica** não tem preço de referência por kWh, então continua
     exigindo os kWh, com aviso claro no campo.
4. A regra da estimativa virou função pura `FuelingMath.resolveAmount` (testada),
   com null = "não lance", nunca um número inventado.

## O que NÃO mudou

- Nenhuma regra financeira, nota, gate, filtro de oferta, `applicationId`,
  `signingConfigs` ou R8.
- O abastecimento continua entrando no custo por km (preço médio do litro) e no
  histórico/pílula "Último abastecimento". Ele **não** é somado em
  "Gastos Hoje" do card da Home, que lista gastos avulsos (café, pneus,
  lavagem...). O resumo "Hoje / 7 dias / No mês" da aba Gastos soma os dois.
- Expense comum (café, pneus etc.) já funcionava e continua igual.

## Como testar no aparelho

1. Financeiro → Gastos → **Combustível / EV** → toque no atalho **R$ 150** →
   **Salvar Gasto** (sem preencher litros).
2. Deve aparecer o snackbar de sucesso, o resumo "Hoje" deve ficar em
   **R$ 150,00** e o item deve aparecer no **Histórico**.
3. Na Home, a pílula "Último: Gasolina Comum • R$ 150,00 • ≈25,9 L" deve
   aparecer.
4. Testar também um gasto comum e a exclusão pelo histórico.

## Verificação

- Novo teste em `RodaNorteDomainUnitTests`: quantidade digitada vence a
  estimativa, estimativa por referência, recarga elétrica sem kWh não lança e
  referência inválida não lança.
- `gradlew.bat test` — **112 testes JVM, 0 falhas**.
- `lint`, `assembleDebug` e `assembleRelease` (R8) — BUILD SUCCESSFUL.
- APK: **5.391.336 bytes**.
- SHA-256: `13fbea111e67d856ff560ddd6d37fd9b96ee1b501cd3ce51d94a892bd10c3848`.
- Assinatura: `629893e23eddeba08a137321cbb7422852a1885b12e9e42b645714c34ca143a9`.
- Publicado no painel como versão 306 e conferido em `/api/v1/app/latest.apk`.
