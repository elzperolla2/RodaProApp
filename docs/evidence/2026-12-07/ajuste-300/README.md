# Otimização final: só plataformas cadastradas, caches e leitura única — APK 300 / 2.9.14

Pedido do motorista: melhorar ainda mais o desempenho do aparelho e a velocidade
do robô, focando **somente** nas plataformas cadastradas e no Google Maps.
Plataforma não cadastrada não deve ser lida. Precisa rodar bem em aparelho fraco
(Galaxy A05 e afins), não só no S22 Ultra.

## O que mudou

### 1. Só plataforma cadastrada é lida

O catálogo de plataformas é 100% remoto (`PlatformCatalog` vem do painel). Agora
o serviço verifica o pacote **antes** de qualquer leitura da árvore:

- plataforma cadastrada e marcada no Semáforo → lê normalmente;
- plataforma cadastrada mas desmarcada → não lê;
- **qualquer outro app** (Instagram, YouTube, Clash Royale, banco, loja,
  navegador) **e plataforma não cadastrada** → não lê, não parseia, não tira
  print, não registra candidato.

O caminho de "candidato" deixou de existir na prática. Para uma plataforma nova,
cadastre o pacote no painel; o app sincroniza e passa a ler.

### 2. Tela apagada/bloqueada não lê nada

`PowerManager.isInteractive` e `KeyguardManager.isKeyguardLocked` são checados
antes de tudo. À noite, com o celular no bolso, o serviço não acorda a árvore.

### 3. Uma varredura por oferta, não duas

No caminho rápido (oferta com `R$` + distância), o texto coletado no evento é
reaproveitado no processamento. Antes o mesmo card era varrido de novo logo em
seguida. O `~` do tempo e a leitura continuam iguais.

### 4. Caches fora do caminho crítico (60 s)

- **Configuração** do robô: já chega pelo collector, sem ler DataStore por oferta.
- **Custos do veículo + perfil + regras de bairro**: 2 consultas ao Room + cálculo
  de indicadores deixam de rodar a cada oferta. Ficam em memória por 60 s; um
  abastecimento/perfil/regra novo entra no próximo minuto.
- `processDetectedOffer` aceita a config já em memória (o serviço passa a dele).

### 5. Menos trabalho do sistema

- Flags de acessibilidade não usadas removidas (`flagReportViewIds`,
  `flagRetrieveInteractiveWindows`).
- A checagem de "é plataforma?" usa só a lista de packages (comparação em
  memória), **sem `PackageManager`** por evento. A resolução por nome do app, que
  faz IPC, só acontece ao processar uma oferta de plataforma cadastrada.
- Eventos fora das plataformas morrem antes de ler texto/árvore.
- O Google Maps só atualiza o estado de navegação; não é varrido.

## O que NÃO mudou

- Detecção das plataformas, parser, gates, card, notificação, auto-aceite,
  Hard-Lock e filtros do robô.
- Regra de tempo por distância (298) e correções anteriores.
- `applicationId`, assinatura e R8.

## Verificação

- `gradlew.bat test` — **107 testes JVM, 0 falhas**.
- `lint`, `assembleDebug` e `assembleRelease` (R8) — BUILD SUCCESSFUL.
- APK: **5.391.336 bytes**.
- SHA-256: `79606e1aec2c1a6661c9b9d2d6a216385a2738be0377ad53310ab3f5d3a73185`.
- Assinatura: `629893e23eddeba08a137321cbb7422852a1885b12e9e42b645714c34ca143a9`.
- Publicado no painel como versão 300 e conferido em `/api/v1/app/latest.apk`.

## Pendência

Testar no aparelho fraco: abrir Instagram/YouTube/jogo e verificar que o aparelho
não engasga; abrir a plataforma cadastrada e confirmar que o card aparece e o
robô aceita no mesmo tempo de antes. Se ainda houver aquecimento, o próximo alvo
é a captura de print das ofertas reais (pode ser desligada pelo ADM ou espaçada).
