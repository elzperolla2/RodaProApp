# Relatório de auditoria e correções — 2026-12-05

## Resumo executivo

Esta rodada corrigiu o bloqueio de ativação por aparelho já vinculado, endureceu o robô para
só travar/registrar depois da confirmação real da plataforma, unificou e persistiu a trava,
simplificou o cálculo do abastecimento e melhorou a responsividade da tela de login.

A auditoria de segurança não encontrou segredo de servidor versionado, SQL injection ou falha
grave de autorização. Os riscos que impedem uma publicação imediata são de **produto e
distribuição**, não de código: o uso de acessibilidade para auto-aceite (política do Google
Play), a ausência do keystore de release/R8 testado e a falta de teste do robô com ofertas
reais.

**Classificação final: NÃO pronto para publicação em produção.** Pronto para beta fechado /
sideload com ressalvas.

## 1. Visual e responsividade

### Encontrado

- A tela de login já usava `verticalScroll`, `statusBarsPadding`, `navigationBarsPadding` e
  `imePadding`, mas botões e campos tinham alturas fixas (`52.dp`, `48.dp`, `40.dp`). Com
  escala de fonte maior, o texto podia cortar.
- O número do WhatsApp estava errado (`6999317676` / `(69) 9931-7676`).
- Em tela 720x1280 (BlueStacks), o formulário de cadastro exige rolagem; os campos e o botão
  ficam alcançáveis, mas não cabem todos de uma vez.
- A comparação completa de todas as telas (dashboard, configurações, menus, diálogos) não foi
  concluída nesta rodada.

### Corrigido

- Alturas fixas da tela de login trocadas por `heightIn(min = ...)`, permitindo crescer com a
  fonte.
- WhatsApp corrigido para `69993177676` / `(69) 99317-7676`; link verificado no navegador:
  `https://wa.me/5569993177676`.
- O fluxo de cadastro foi testado em 720x1280 e 1080x2400; no BlueStacks o formulário completo
  ficou visível de uma vez.
- A foto das torres agora usa a proporção original (3:2) com corte de apenas 10%: aparece quase
  inteira na abertura e no login, com a marca no canto inferior esquerdo e gradiente suave.
  Antes ela era uma faixa de 72-160dp e cortava as caixas d'água.
- O conteúdo é centralizado no espaço disponível. Em telas baixas (360x640dp), o cadastro ocupa
  a tela, o rodapé e o link do servidor saem de cena e o botão "Criar conta e entrar" fica
  visível sem rolagem.
- O campo da chave ganhou etiqueta flutuante e, em telas estreitas, fonte 12sp sem ícone para a
  chave inteira caber. Depois de validada, vira a faixa compacta "Chave RA-... validada" com
  botão **Alterar**.
- O rodapé "Desenvolvido por Eliezer Nardi" fica fixo logo acima da curva da rodovia; é ocultado
  apenas no cadastro em telas muito baixas, para não cobrir o botão.
- A marca "RodaNorte" foi centralizada no rodapé da foto, com uma bolinha de status do servidor
  ao lado: verde quando o túnel responde, vermelha quando não responde. Tocar na bolinha abre a
  configuração do servidor. A URL longa saiu do cartão de login.
- O WhatsApp ficou só com o botão "Fale com o ADM pelo WhatsApp"; o número não aparece mais.
- Validado no BlueStacks em 720x1280 (480x853dp) e 540x960 (360x640dp): abertura, login,
  conflito de aparelho e cadastro completo sem cortes.

### Pendente

- Auditoria visual de todas as telas e componentes (botões, cards, diálogos, insets) com
  escala de fonte 1.3x/1.5x e larguras pequenas/grandes.
- Centralização definitiva de dimensões/espaçamentos em um Design System global.
- Comparação lado a lado com o celular físico usando exatamente o mesmo APK.

## 2. Robô de aceite

### Encontrado

- `RobotRuntimeController` era criado em vários lugares (container, HomeViewModel,
  AppSectionsViewModel), então a trava vista na UI podia ser diferente da trava do serviço.
- A trava era só em memória: reinício do serviço/app liberava o robô.
- O serviço chamava `beginRide` logo após o toque, antes de a plataforma confirmar a corrida.
  Se o toque falhasse ou outro motorista vencesse, havia risco de vitória falsa.
- Duas ofertas quase simultâneas podiam gerar um segundo toque enquanto a primeira aguardava
  confirmação.

### Corrigido

- `RobotRuntimeController` agora é um `object` único no processo; Home, Configurações e
  serviço compartilham o mesmo estado.
- Trava persistida em `SharedPreferences` (`RobotLockStore`) e restaurada antes de processar
  ofertas; destravamento continua manual.
- O toque do robô agora só registra `ACEITE_ENVIADO` e inicia uma sonda de confirmação. A
  trava e o registro `AUTO_ACEITA` só acontecem quando a tela de corrida/pós-aceite aparece.
- Timeout de confirmação do robô: 6 s. Sem confirmação, registra `ACEITE_NAO_CONFIRMADO`, não
  trava e permite a próxima oferta.
- `hasAutoAcceptInFlight` impede segundo toque enquanto o primeiro aguarda confirmação; a
  segunda oferta é registrada como `IGNORADA_ACEITE_EM_ANDAMENTO`.
- Lista de probes trocada por `CopyOnWriteArrayList`, evitando concorrência entre IO e main.
- Teste JVM cobre fotografia/restauração da trava; build e suíte passam.

### Pendente

- O motor novo completo do desenho (`RobotEngine`, estados, `RobotDecisionPolicy`,
  confirmação por plataforma e abas) não foi implementado nesta rodada. A prioridade foi a
  correção de segurança do fluxo existente.
- Teste com ofertas reais de Uber/99/inDrive/RápidoCar não executado: o BlueStacks não tem
  essas contas/apps configurados. A lógica foi validada por compilação e testes unitários, não
  por corrida real.

## 2.1 Atualização automática e notificações

### Implementado

- `AppUpdateManager` já baixava, validava SHA-256 e instalava; agora tem gatilho automático:
  - checagem ao abrir o app (`MainActivity.onStart`);
  - loop a cada 15 min no processo (`RodaNorteApp`).
- Quando há versão nova, `UpdateNotificationHelper` publica notificação no canal
  `rodanorte_updates`; o toque abre `UpdateActivity`, que baixa o APK pelo backend, valida
  SHA-256 e chama o instalador do Android via FileProvider.
- Deduplicação por versão em SharedPreferences: a mesma versão não notifica duas vezes.
- `versionCode` 260 / `versionName` 2.8.9.
- Teste real no BlueStacks: release temporária 999 publicada, notificação
  “Atualização RodaNorte 999 disponível” confirmada via `dumpsys notification`; release 999
  removida em seguida e dados do app limpos para não envenenar a próxima versão.

### Notificações do painel

- `PanelNotificationHelper` transforma os itens de `/api/v1/notifications` em notificações do
  sistema no canal `rodanorte_panel`, com deduplicação por `createdAtMillis`.
- O sync do painel chama o helper após gravar as notificações no Room e roda junto ao
  heartbeat, a cada ~1 min, enquanto o app está aberto.
- É polling, não FCM push. Push real exigiria Firebase Cloud Messaging e chave de servidor.

### Notificação de oferta

- `RideOfferNotifier` cria uma notificação discreta (canal `rodanorte_ofertas`, importância
  baixa) quando uma oferta é detectada. O card flutuante continua sendo o alerta principal.
- Título: “Corrida detectada • plataforma • R$ valor”; texto: km, tempo, R$/km, R$/h.
- Ao expandir: endereço de embarque, destino e valores.
- Ações: **Rota completa** (atual → embarque → destino no Google Maps), **Embarque** e
  **Destino** (busca no Maps).
- Os canais dos serviços em segundo plano (semáforo e GPS) foram para `IMPORTANCE_MIN`,
  silenciosos. O Android ainda exige a notificação do foreground service; ela fica recolhida.
- As notificações de “robô aceitou” (`AcceptNotifier`) foram removidas para acabar com o spam;
  o aceite continua visível na bolha/overlay.

### Pendente

- O app 240 atual não tem o recurso; é preciso instalar a 246 uma vez manualmente. A partir da
  247, a notificação automática funciona.
- A notificação de aviso do painel foi implementada, mas não validada manualmente com um
  motorista logado no BlueStacks.

## 2.2 GPS e estabilidade

### Corrigido

- `LiveJourneyGpsTracker` agora serializa o processamento com `Mutex`: fixes próximos não
  contam o mesmo trecho duas vezes.
- Rejeita localização simulada (`isMock`/`isFromMockProvider`).
- Rejeita fix antigo (> 90 s) para não usar `lastLocation` de horas atrás como âncora.
- Distância mínima passa a acompanhar a precisão (75% da accuracy): com ±60 m, 30 m é ruído;
  60 m é movimento.
- Salto máximo passa a acompanhar o tempo entre fixes (até 180 km/h), em vez de aceitar 2,5 km
  em um único tick.
- Testes JVM cobrem jitter, precisão ruim, teleporte, gap longo e precisão dinâmica.

### Pendente

- Teste em rua com celular físico; o BlueStacks não simula deslocamento real de GPS.
- O app ainda usa `LocationManager` como fallback; o caminho principal é Fused.

## 2.3 Painel: base de corridas para IA

- A página **Corridas & Base IA** virou uma tabela completa: data/hora, motorista, plataforma,
  bruto, taxa, líquido, embarque km, viagem km, total km, minutos, R$/km, R$/h, custo, lucro,
  bairros de origem/destino, risco, nota, auto-aceite, status e endereços completos.
- Três abas no topo: **Aceitas**, **Tocadas / não aceitas** e **Visão total**, com contadores.
  A oferta detectada sobe para o painel mesmo antes do aceite (status `tocada`); quando o
  motorista aceita, o mesmo `localId` é reenviado e vira `aceita` (upsert idempotente).
- Filtros por texto e plataforma; resumo de bruto, líquido, km, R$/km, R$/h e lucro.
- Exportações:
  - **CSV / Excel**: separador `;`, BOM UTF-8, abre no Excel em pt-BR.
  - **JSON**: base estruturada com resumo e itens, para alimentar a IA.
- O bloco “Base em texto para IA” e o botão “Copiar IA” foram removidos; CSV/JSON cobrem a
  exportação e a aba **Visão total** já mostra aceitas e não aceitas juntas.
- O banco continua sendo o SQLite do painel (`rides`), exposto por `/api/admin/rides-data`;
  o JSON/CSV é o contrato de exportação para a IA. Não foi criado um segundo banco.
- Testes: `npm run lint`, `npm run build` e `npm test` (13/13) passaram.

## 3. Segurança

### Pontos fortes confirmados

- Senhas do painel: `scrypt` com salt aleatório de 16 bytes.
- Tokens do app: Ed25519; refresh token com hash; expiração; um aparelho por conta.
- Sessão admin: cookie `httpOnly`, `sameSite=lax`, `secure` quando HTTPS; HMAC.
- Tokens no Android: criptografados com AES-256-GCM via Android Keystore.
- `allowBackup=false`; `usesCleartextTraffic=false`.
- SQL parametrizado; `driverId` vem do token, não do corpo; RBAC no servidor.
- CSRF, CORS restrito, rate limiting, error handler genérico.
- `npm audit --omit=dev`: 0 vulnerabilidades.
- Nenhum `.env`, `.jks`, `.keystore`, `local.properties` ou `painel/data/` versionado.
- Reset de aparelho agora é exclusivo do ADM (`/api/admin/devices/:hwid/unbind`); o app recebe
  403 se tentar `reset-access`.
- Conflito de aparelho é detectado no `license-check`, antes do cadastro.

### Riscos encontrados

| Risco | Classificação | Situação |
|---|---|---|
| Auto-aceite via AccessibilityService pode violar políticas do Google Play | CRÍTICO (distribuição) | Não corrigido; decisão de produto/canal |
| APK release sem R8/ofuscação (`isMinifyEnabled=false`) e sem keystore de release testado | ALTO | Pendente; precisa do keystore de produção |
| Robô sem teste com ofertas reais | ALTO | Pendente de ambiente com apps/contas |
| `google-services.json` versionado com API key Firebase do cliente | MÉDIO | Restringir a key no Google Cloud (package/SHA-1) |
| Banco Room local sem criptografia em repouso | MÉDIO | App-privado + backup off; avaliar SQLCipher |
| Auditoria visual completa não concluída | MÉDIO | Pendente |
| Abas de configuração ainda misturam assuntos | MÉDIO | Pendente |
| Auto-update via `REQUEST_INSTALL_PACKAGES` fora da Play | MÉDIO | Implementado; depende do canal de distribuição |
| Avisos do painel dependem de polling, sem FCM push | BAIXO | Implementado por sync; push real é opcional |

Nenhuma credencial de servidor foi encontrada exposta no código ou no Git. A chave do Firebase
em `app/app/google-services.json` é uma chave de cliente (não `service_role`) e deve ser
restrita no console.

## 4. Testes executados

- Painel: `npm test` — 13/13 testes passando, incluindo o novo teste de aparelho vinculado +
  unbind do ADM.
- Painel: `npm run lint` — passou.
- Painel: `npm audit --omit=dev` — 0 vulnerabilidades.
- App: `.\gradlew.bat test :app:assembleDebug` — passou (Robolectric exigiu Java 21; JDK 21
  instalado e configurado em `~/.gradle/gradle.properties`).
- APK público: release 260, 19,01 MB (build de produção otimizado), SHA-256
  `d5e4795d6dec110c07d40aa7d626faae83c592ae3628cf366b23c616b7ce682b`.
- BlueStacks 720x1280: conflito de aparelho exibido na validação da chave; botão “Validar
  novamente” liberou o cadastro após o unbind do ADM; WhatsApp abriu `+55 69 99317-7676`.
- BlueStacks 720x1280 e 540x960: abertura com a foto das torres quase inteira, bolinha verde de
  servidor ao lado da marca abrindo a configuração, cadastro completo visível (o rodapé sai de
  cena em 360x640dp) e login curto centralizado.
- BlueStacks: notificação de atualização confirmada via `dumpsys notification`
  (“Atualização RodaNorte 999 disponível”) com a release temporária 999, depois removida.
- Notificação de oferta: implementada; não validada com oferta real (BlueStacks sem apps de
  corrida). A rota multi-stop tem teste JVM.
- Não executado: corrida real com auto-aceite, build release assinado, comparação com celular
  físico, notificação de aviso do painel com motorista logado.

## 5. Comparação emulador x celular

- BlueStacks (720x1280, Android 9) e AVD (1080x2400, Android 15): a tela de login foi
  reestruturada; em 720x1280 e 540x960 o cadastro completo ficou visível, com o conteúdo
  centralizado e a foto das torres quase inteira na abertura.
- O mesmo APK foi usado nos dois ambientes.
- O celular físico ainda não foi comparado; é o próximo passo para validar fontes, margens e
  teclado em densidade real.

## 6. Autenticação e isolamento

- Login real no backend; não há autenticação fake em produção.
- Tokens e refresh protegidos; sessão admin separada do app.
- `driverId` sempre do token nas rotas `/api/v1`; admin sob RBAC no servidor.
- Testes E2E do painel cobrem RBAC, isolamento, kill-switch, licença e aparelho.
- SQLite não tem RLS; a autorização é feita no servidor. Supabase é apenas backup, não runtime.

## 7. Credenciais e produção

- `painel/.env` e `app/.env` são ignorados; não versionados.
- `app/app/google-services.json` é versionado (config Firebase do cliente).
- Keystore de release (`my-upload-key.jks`) não existe neste ambiente; não foi possível gerar
  um APK release assinado.
- R8/ofuscação desligados no release; habilitar e testar com o keystore real.
- `ADMIN_PASSCODE`, `LICENSE_SEAL_KEY` e a conexão de backup ficam no `.env` local.
- Nenhum token/senha é impresso nos logs verificados.

## 8. Prontidão para publicação

**Não pronto para produção.** Bloqueios:

1. **CRÍTICO** — política do Google Play para auto-aceite via acessibilidade. Se o canal for
   Play Store, o app pode ser rejeitado/suspenso. Definir canal (sideload/empresa) ou repensar
   o robô.
2. **ALTO** — release assinado com R8 não gerado/testado; falta o keystore de produção.
3. **ALTO** — robô sem teste com ofertas reais.
4. **MÉDIO** — auditoria visual completa e abas de configuração pendentes.
5. **MÉDIO** — restringir a API key do Firebase e avaliar criptografia do Room.

Para beta fechado/sideload, o APK atual está funcional e com as correções de segurança do
fluxo de licença e da trava do robô.

## 9. Commits desta rodada

- `a77008e` — aviso de aparelho vinculado na chave + unbind do ADM.
- `217bf53` — robô só trava/registra após confirmação da plataforma.
- `afa73c7` — runtime único e trava persistente entre reinícios.
- `fab1222` — abastecimento com litros calculados e botão único.
- `91db3b7` — alturas responsivas na tela de login.
- `df17faf` — GPS serializado, sem mock/antigo e salto limitado pelo tempo.
- `1c05622` — atualização automática com notificação/instalador e avisos do painel.
- `93cd127` — login compacto e fixo em telas de até 1000dp.
- `be7e386` — foto das torres quase inteira, marca no canto inferior e cadastro sem cortes em telas pequenas.
- `e4391f8` — marca centralizada, bolinha de status do servidor e WhatsApp sem número.
- `ed8c956` — fallback de sessão no BlueStacks, mojibake corrigido, aviso de IA e textos do perfil.
- `0a856a8` — Configurações em lista vertical com sub-telas e metas financeiras.
- `1ce6afe` — Configurações em abas, Custos & Consumo compacto, biometria/URL removidas e histórico de turnos por dia.
- `6e9bc17` — arquivamento de corridas por turno e histórico mensal no painel.
- `905bc11` — notificação de oferta com rota e canais de segundo plano silenciosos.
- `16b9646` — tabela de corridas com CSV/JSON para IA.
- `7ea6e83` — actions de mapa exclusivas por oferta.
- `c85828e` — teste da rota multi-stop.
- `682fdaa` — desenho do robô novo, abas e abastecimento (spec).

## 10. Próximos passos recomendados

1. Instalar a versão 260 uma vez (o 240 não tem o auto-update); depois a 261 já notifica.
2. Testar o APK em celular físico, mesma versão do BlueStacks.
3. Fechar a auditoria visual de todas as telas com escala de fonte e larguras diferentes.
4. Revisar os sub-painéis de Configurações com dados reais (bairros, plataformas e parâmetros do robô).
5. Concluir o `RobotEngine`/política e testar com ofertas reais em ambiente controlado.
6. Testar GPS em rua com celular físico (mock e saltos já cobertos em teste).
7. Opcional: trocar polling de notificações por FCM push.
8. Gerar release assinado com o keystore de produção, habilitar R8 e testar.
9. Revisar a política de distribuição do auto-aceite antes de qualquer publicação.

## 11. Varredura visual (2026-12-05)

Telas capturadas no BlueStacks 720x1280 com a conta de teste: Início, Métricas (Termômetro,
R$/Hora, Custos, Eficiência, Agenda, Mapa e Análises), Corridas (turno, histórico, tocadas,
registrar e ler oferta), Financeiro (Agenda, Gastos e Metas), Radar (Clima, Só Chuva e Eventos
IA), Central do Motorista, Notificações, Mural, Configurações (Overlay, Robô, Custos e Sistema),
Perfil, Manutenção, Jornadas e o preview do overlay.

### Corrigido nesta varredura

- **Login não entrava no BlueStacks:** o Keystore criptografava a sessão mas recusava
  descriptografar (`Incompatible purpose`). O novo `ResilientCryptoManager` usa o Keystore
  quando ele faz o round-trip e cai para AES-256-GCM local no armazenamento privado quando não
  faz. Teste Robolectric cobre o round-trip; fechar e abrir o app agora mantém a sessão.
- **Mojibake:** “histÃ³rico”, “Ãºltimo”, “lanÃ§ar”, “semÃ¡foro” e “RobÃ´” corrigidos em
  `HomeScreen` e `RidesScreen`.
- **Eventos IA:** o erro cru “Firebase App Check token is invalid” virou um aviso amigável
  (“Curadoria IA indisponível neste aparelho...”).
- **Perfil:** o texto de segurança dizia que a sessão era sempre vinculada ao Keystore; agora
  descreve o armazenamento privado do app, que é verdadeiro também no fallback.
- **Configurações > Robô:** o título e a legenda da bolha flutuante foram encurtados; agora
  cabem ao lado do switch sem encostar.
- **Preview do overlay:** a sub-tela de Configurações esconde a barra inferior, então o preview
  deixou de ficar atrás dela.

### Achados visuais ainda abertos

- Corridas vazia tem muito espaço em branco; pode receber dicas ou atalhos.
- No Perfil, o botão “Sair da conta” fica parcialmente sob a barra inferior na primeira dobra
  (há scroll, mas o corte visual incomoda).
- O cartão de oferta inline usa fonte pequena e os chips de modelo são cortados na borda direita.
- Gastos e Metas têm formulários longos; vale revisar o espaço acima da barra inferior.

## 12. Configurações em lista (2026-12-05)

- Substituídas as abas duplas (Overlay/Robô/Custos/Sistema + Visual/Posição/Regras) por uma
  lista vertical agrupada em **OPERAÇÃO & SEMÁFORO**, **VEÍCULO & CUSTOS** e **SISTEMA**.
- Sete sub-telas dedicadas: Overlay & Semáforo, Robô & Filtros de Corrida, Bairros & Zonas,
  Consumo & Combustível, Metas Financeiras, Permissões do Aparelho e Licença & Conexão.
- Cada linha tem ícone em quadrado arredondado, título, subtítulo dinâmico, ChevronRight e badge
  **OK/Pendente** em Permissões. A barra inferior aparece só na lista principal e desaparece nas
  sub-telas.
- O detalhe do overlay virou um menu de ajustes com seis entradas (Modelo & opacidade,
  Posição, Tempo & registro, Exibição de lucro, Custos, Preview & teste), cada uma abrindo uma
  sub-página com o botão voltar próprio. Nada mais fica escondido em painéis recolhíveis.
- A biometria saiu da tela de login e de Configurações; a URL/cliente HTTPS também não aparece
  mais para o motorista.
- Metas Financeiras usa o `updateFullGoalConfig` existente: meta mensal, dias/mês, diluição
  automática e mínimos de R$/km e R$/h.
- Visual validado no BlueStacks: lista principal com a barra inferior, abertura de Overlay, Robô,
  Bairros, Consumo, Metas, Permissões e Licença, com a barra oculta e o botão voltar funcionando.

## 13. Histórico de turnos (2026-12-05)

- Ao encerrar a jornada, o app mantém as corridas no banco, cria o vínculo com o turno
  (`journeyLocalId`), zera a visão do dia, a meta, o tempo ativo e os totais do cockpit. O próximo
  turno começa do zero sem apagar o histórico.
- O sync de corrida passou a enviar plataforma, valores, taxas, km, minutos, embarque, origem,
  destino, bairros, risco, custo, lucro, auto-aceite, observações e o turno. O painel grava tudo.
- O painel ganhou a seção **Histórico de Turnos** em três níveis: escolha do motorista, lista de
  dias com turnos fechados e detalhe do dia com todas as corridas individuais (origem/destino,
  bairros, risco, valores, km, custo, lucro e auto-aceite). **Removida da navegação em 2.8.7:**
  com milhares de motoristas, a leitura por turno ficou cara; a aba **Corridas & Base IA** cobre
  aceitas, tocadas e visão total com filtro por motorista.
- Exportações: CSV/Excel e JSON do mês para IA, **Copiar mês (IA)** e, dentro do dia,
  **Copiar dia (IA)** e **CSV do dia**.
- Endpoints: `GET /api/admin/shift-history`, `GET /api/admin/shift-history/:id` e
  `GET /api/admin/shift-history/export?format=json|csv`.
- Teste ponta a ponta no BlueStacks: turno aberto com 10.000 km, uma corrida de R$ 25,50 (taxa
  R$ 5,00), fechado com 10.012 km. O painel mostrou 1 turno, 1 corrida, R$ 20,50 líquido e 12 km;
  CSV e JSON saíram completos. Depois do teste o painel foi zerado novamente e ficou só o ADM.

## 14. Recolhíveis viraram abas (2026-12-05)

- Nenhuma tela de Configurações usa mais acordeão/recolhível. Robô & Filtros ganhou as abas
  **Plataformas / Regras / Log**; Bairros & Zonas ganhou **Mapeados / Novo bairro**; Permissões
  mostra a lista completa direto na página.
- Consumo & Combustível foi reescrita no padrão compacto: resumo fixo “Custo por km” no topo,
  abas **Combustível / Manutenção / Fixos / Veículo**, campos com rótulo acima e 48dp de altura,
  e rodapé fixo “Salvar alterações”.
- Overlay & Semáforo virou menu de seis sub-páginas com cabeçalho e botão voltar próprios, sem
  rolagem de tela gigante; o preview e o teste do overlay continuam funcionando.
- Validado no BlueStacks 720x1280: abas do Robô (plataformas, regras e log), Bairros, Custos
  (três abas + veículo), Permissões sem recolher, Metas sem crash e Preview do overlay abrindo.
- `.\gradlew.bat test :app:assembleDebug` passou; painel `npm run lint`, `npm run build` e
  `npm test` passaram.

## 15. Financeiro em três abas (2026-12-05)

- A tela **Financeiro** foi refeita com `Scaffold` escuro, topo limpo (logo + título), seletor
  fixo **Agenda / Gastos / Metas** e corpo em `LazyColumn`, sem subtítulo redundante.
- **Agenda:** hero com faturamento bruto do mês, badge de meta, saldo líquido real, barra fina e
  três mini-cards (dias ativos, corridas/km, melhor dia). O calendário perdeu a linha duplicada
  de KPIs e a instrução de duplo toque; a legenda ficou em três pontos (meta/parcial/negativo).
  Abaixo, o relatório do dia selecionado com estado vazio em uma linha.
- **Gastos:** resumo Hoje/7 dias/Mês, grid 2x3 de categorias com “Combustível / EV” (campo
  opcional de litros/kWh), atalhos R$ 20/50/100/150, valor + descrição em 56dp e histórico do mês
  com exclusão. O seletor “Despesa Extra / Gasolina EV” e o botão de metas foram removidos.
- **Metas:** meta de hoje com badge de ritmo, anel de progresso de 76dp, meta mensal com barra,
  projeção, média/dia e a pílula de redistribuição. O gráfico de blocos e o formulário longo
  saíram da tela; o ajuste rápido abre um `ModalBottomSheet` com atalhos 150/200/250/300,
  meta diária/mensal e atalho para Configurações.
- **Configurações:** os pisos de R$/km e R$/hora ficaram em **Operação & Semáforo**; dias ativos
  e o switch de diluição automática ficaram em **Financeiro & Veículo**, salvando pelo mesmo
  `updateFullGoalConfig`/DataStore. A linha “Metas Financeiras” saiu da lista.
- Validado no BlueStacks 720x1280: Agenda, Gastos (lançamento e exclusão de R$ 50), Metas, bottom
  sheet e navegação para Configurações; dias 25→26 e diluição ligada/desligada refletiram na meta
  do Home (R$ 208,00 e R$ 226,09). `gradlew test :app:assembleDebug` passou.
- Publicado como **248 / 2.7.7** no túnel; `/api/v1/app/latest` responde 248 e o app 247 no
  BlueStacks gerou a notificação “Atualização RodaNorte 248 disponível”.
- A leitura de ofertas também passou a ignorar a barra de notificações (janela ativa manda),
  evitando o segundo semáforo com dados do aviso; coberto por testes de card local.

## 16. Correções visuais e de bairros (2026-12-05)

- Agenda compactada: hero, calendário e relatório do dia cabem inteiros acima da barra inferior
  no 720x1280; células de 36dp, cabeçalho com Ontem/Hoje na mesma linha e legenda de 3 pontos.
- Configurações passou a esconder a barra inferior de verdade (flag de visibilidade da tela) e
  os campos de pisos/dias usam rótulo acima da caixa, eliminando o texto flutuante cortado.
- Bairros: a aba Mapeados explica o auto-cadastro, mostra “Não classificado” para os bairros
  lidos nos cards e permite tocar/editar para definir Bom, Médio ou Ruim sem apagar e recriar.
- Overlay: quando o bairro de destino não foi identificado, o card mostra “Destino não mapeado”;
  não usa mais o bairro de embarque como se fosse destino.
- Removido o atalho “Aceitar corrida no caminho durante a corrida (engatilhado)” das regras do
  robô; o serviço já não executava a segunda corrida.
- Publicado como **249 / 2.7.8**; a 248 no BlueStacks recebeu a notificação da 249.

## 17. Trava do bot, overlay e abastecimento (2026-12-05)

- **Hard-Lock:** o destravamento automático por tela inicial, inatividade (15s) ou tempo máximo
  foi removido. O bot continua travado durante a corrida e só sai da trava na tela de avaliação
  (fim real) ou por ação manual; `endRide` continua NO-OP.
- **Aviso de 5s:** antes de destravar aparece um overlay “BOT SERÁ DESTRAVADO” com contagem,
  barra, motivo, som (ToneGenerator) e “toque para manter travado”. A bolha vermelha também
  passa por esse aviso; tocar no cartão cancela o destravamento.
- **Overlay:** novo slider “Tamanho do overlay” (75–110%) aplicado por wrapper com escala
  uniforme, sem reflow; largura/altura da janela acompanham o tamanho. O card Compacto ganhou
  linha de destino e o Completo perdeu linhas redundantes que se sobrepunham em tela estreita.
  Destino vazio mostra “Destino não mapeado”, nunca o bairro de embarque.
- **Abastecimento:** o diálogo pede valor pago e litros/kWh (o preço por litro é opcional);
  litros são calculados automaticamente quando o preço é informado, o preço calculado aparece
  no diálogo e o lançamento entra em Gastos.
- **Encerrar turno:** botões Pausar/Encerrar com padding reduzido, ícone 16dp e texto em uma
  linha para não cortar em telas estreitas.
- Testado no BlueStacks: Hard-Lock após oferta auto-aceita, bolha vermelha, aviso de 5s com
  progresso e destravamento, preview Compacto/Completo e notificação da 250 no app 249.
- Publicado como **251 / 2.8.0**; o ajuste de tamanho passou a persistir nesta versão.
- **252 / 2.8.1:** overlay é aquecido ao abrir o app (primeiro card mais rápido), o ajuste de
  tamanho (75–110%) passou a ser salvo no DataStore e a janela ganhou folga para não cortar o
  rodapé do card; a vigilância da trava para sozinha após 4h, mas **não destrava** o bot.
- Publicado como **252 / 2.8.1**.

## 18. Performance e leitor NVIDIA (2026-12-05)

- Medição no BlueStacks: 455 frames, 50/90/95th em 5ms e 99th em 13ms na Home/rolagem; o
  “janky 71%” do emulador não se confirmou nos percentis. O gargalo real é trabalho de engine
  e rede no fluxo de estado, não desenho de frame.
- `HomeViewModel` e `AppSectionsViewModel` agora rodam `monthlyGoalEngine`, calendário, heatmap,
  manutenção e gráficos em `Dispatchers.Default` (`flowOn`), tirando o cálculo pesado da thread
  principal a cada corrida/gasto sincronizado.
- Corridas: removidos os chips **Turno atual / Histórico completo**. A tela mostra sempre o dia
  atual (desde o último fechamento); o histórico por dia fica no calendário/Financeiro.
- O overlay é aquecido ao abrir o app (mesmo sem auto-aceite); o settle caiu para 150ms e a
  reprova do gate para 600ms, reduzindo a latência do primeiro card sem afrouxar os gates.
- **NVIDIA NIM:** a chave expõe 32 modelos (não os 93 do catálogo). Testamos 13 candidatos de
  texto/chat com um card real e prompt de extração + injeção. Vencedor: **Nemotron 3.5 Bolt E4B**
  (`nvidia/nemotron-3.5-bolt-e4b`), 1,0–1,7s, JSON válido, extração correta e `injecao=true` no
  card malicioso. Laguna XS foi rápido (1,0–1,5s), mas trocou minutos e deu falso positivo de
  injeção; MiniMax/GLM/Mistral/Step/Kimi ficaram entre 5s e 45s ou não devolveram JSON; Gemma e
  Perplexity responderam 404 nessa conta.
- A IA **não decide aceitar/recusar**: o prompt só extrai valor, pickup, viagem, minutos,
  endereços, bairro e injeção. Os gates de R$/km, R$/h, embarque e risco continuam no Kotlin,
  porque os modelos pequenos erraram contas (1,83 em vez de 1,77 R$/km; bairro RUIM inventado).
- Infra de guarda no painel: `POST /api/v1/ai/offer-extract` autenticado por token, limite de
  40 leituras/hora/motorista, texto até 4000 caracteres, timeout de 4,5s, validação de schema e
  nenhuma decisão de aceite na resposta. A chave fica só em `painel/.env` (ignorado); o APK não
  carrega segredo. A chamada ainda não foi ligada ao overlay para não somar 1,6s em toda oferta;
  o uso previsto é fallback quando o parser local falhar/ficar ambíguo.
- **Build de produção:** o APK publicado passou a ser `assembleRelease` sem modo debug (18,98 MB
  contra 27,28 MB do debug), assinado com a mesma chave das versões anteriores para atualizar por
  cima. É a maior melhoria de fluidez: menos overhead de debug, recursos otimizados e sem
  `debuggable`. A chave usada é uma cópia local do `debug.keystore` com alias `upload` (mesmo
  certificado); continua **não** sendo uma chave de produção.
- Publicado como **259 / 2.8.8**. A notificação de atualização foi validada antes (256 → 257).

## 19. Painel Roda Norte, cadastro de plataformas e leitura em viagem (2026-12-05)

### Painel

- Marca unificada para **Roda Norte** (título, login, sidebar e metadados), com o logo do app e a
  foto das torres/caixa d'água como wallpaper no login e no fundo do painel.
- O botão de atualização no topo mostra **Atualização v2.8.8** (versão real + tamanho no tooltip),
  facilitando identificar o APK antes de baixar.
- “Parâmetros do cálculo” saiu da aba Ofertas: o painel não edita mais custo/R$/km/R$/h por ali;
  os valores continuam vindo da configuração e o app mantém seus próprios pisos.
- **Histórico de Turnos** saiu da navegação; a aba **Corridas & Base IA** mostra aceitas, tocadas
  e visão total com filtro por motorista/plataforma e exportação CSV/JSON.
- **Prints** agora exige escolher o cliente/motorista; a lista abre somente os prints daquele
  aparelho, sem misturar contas. Endpoint de apoio: `GET /api/admin/drivers/options`.
- **Catálogo de plataformas** começa vazio no app e no painel. Cada app é cadastrado
  individualmente pelo ADM (inclusive a partir do card detectado); nada é embutido no APK.
- Cadastro de motorista no painel e no app exige **WhatsApp com DDD**; o nome de usuário continua
  único (verificação explícita + índice `UNIQUE`).

### App / robô

- Toda oferta detectada é gravada e sincronizada como **tocada** no painel; ao confirmar o aceite
  na tela de embarque, o mesmo registro vira **aceita** imediatamente, sem esperar o fim da
  corrida. Se o motorista desistir, ele apaga manualmente.
- Corrida aceita registrada: o app abre o **Google Maps** no destino após 1,2s (quando o destino
  foi lido), deixando o motorista pronto para navegar.
- Durante a viagem, se o Google Maps esteve em primeiro plano e uma nova oferta cair por cima, o
  app espera **5s**, toca em **Recusar** (ou volta) e reabre o mapa. Se o motorista fechou o Maps
  ou trocou para outro app, a recusa automática não acontece. O ciclo continua até a corrida
  terminar; a trava do bot e o aviso de 5s no fim real continuam iguais.
- O leitor de ofertas ganhou o botão **Ler com IA** (sob demanda): a IA só extrai valor, km,
  minutos, endereços, bairro e injeção, preenche o texto e o motorista confirma em **Avaliar no
  Semáforo**. O parser local continua sendo o caminho rápido; a IA não aceita/recusa.
- Teste no BlueStacks (releases 255 e 256): “Ler com IA” devolveu R$ 18,50, 1,2 km de embarque, 5,8 km
  de viagem, 14 min, destino Centro e marcou injeção quando presente; o painel mostrou as abas
  Aceitas 5 / Tocadas 2 / Visão total 7.
- Limitação: sem apps/contas reais de Uber/99 no BlueStacks, a recusa em 5s e a abertura do Maps
  foram validadas por compilação e revisão de fluxo, não em corrida real.

### Build

- `versionCode` 260 / `versionName` 2.8.9.
- APK release: 19.013.038 bytes (19,01 MB), SHA-256
  `d5e4795d6dec110c07d40aa7d626faae83c592ae3628cf366b23c616b7ce682b`.
- `gradlew test`, `npm test` (13/13), `npm run lint` e `npm run build` passaram; release 259
  instalado no BlueStacks mantendo a sessão e a licença.

## 21. Painel mobile e bateria de teste Android (2026-12-06)

### Painel no celular

- Modal global virou bottom sheet no celular: altura máxima de `100dvh`, cabeçalho e rodapé
  fixos, corpo rolável. Os botões **Cancelar/Gerar** ficam sempre visíveis.
- **Gerar Chave** agora mostra o toggle **“Habilitar robô nesta chave” logo no topo**, em destaque;
  **Gerar Lote** tem o mesmo toggle.
- Licenças e Motoristas ganharam cartões no mobile, com status, robô on/off, cliente, HWID,
  validade, ações e paginação; a tabela larga continua no desktop.
- **Motoristas** ganhou ação **Apagar** no desktop e no mobile. O endpoint só permite
  Super Admin/Admin, remove corridas/ofertas/dispositivos/tokens em cascata, libera a licença
  vinculada e registra auditoria.
- Shell, paddings, modais e `overflow-x` foram ajustados; dashboard, plataformas, prints e
  candidatos já eram responsivos.

### Simulador de cards (bateria)

- Novo projeto em `tools/offer-simulator` com 5 APKs/flavors:
  `com.rodanorte.simulador.alfa|beta|gama|delta|omega`
  (labels “Plataforma Alfa”, “Beta”, “Gama”, “Delta”, “Omega”).
- Cada card sorteia:
  - nome da plataforma (`URBANO NORTE`, `CIDADE MOBILE`, `RÁPIDO LOCAL`, etc.);
  - valor, embarque, viagem, minutos, endereço de origem/destino e pagamento.
- Botões: **Recusar**, **Aceitar**, **Sortear nova oferta**, **Oferta boa (teste robô)** e
  **Bateria automática (oferta ↔ aceite a cada 12s)**.
- O botão “Oferta boa” gera R$ 30,00 / 0,5 km de embarque / 6 km / 12 min para validar o
  auto-aceite sem depender do sorteio.
- Evidências em `docs/evidence/2026-12-06/`.

### Teste real no Android 15 (AVD)

- O serviço de acessibilidade foi habilitado e vinculado no AVD `rn_test_2` (Android 15).
- Card aleatório **URBANO NORTE** foi lido; o candidato apareceu no painel com package
  `com.rodanorte.simulador.alfa`, nome **Plataforma Alfa**, texto e print do card.
- Depois de cadastrar `Plataforma Beta` no painel, o mesmo package passou a `registered=true`;
  novas ofertas foram registradas como corrida/tocada e o print saiu como `MANUAL_DETECTADA`.
- Com a plataforma Beta em modo **AUTO**, robô ligado e sem hard-lock, a “Oferta boa” gerou:
  - `AUTO_ACEITA` no log de capturas;
  - print `ACEITE_CONFIRMADO` do card pós-aceite;
  - corrida local `12` com `status=aceita` e `auto_accepted=1`.
- Prints ficaram agrupados por motorista, com botão **Apagar todos**.
- **Limitação:** o BlueStacks desabilita serviços de acessibilidade de terceiros
  (`BstCommandProcessor`), então o teste de leitura real foi feito no AVD Android 15; o
  BlueStacks serviu para UI, licença e release.

### Estado final

- Dados de teste removidos: **0 plataformas, 0 prints, 0 candidatos**; contas e licença de teste
  do emulador apagadas.
- APK 260 publicado e instalado.
- BlueStacks na 258 recebeu a notificação **“Atualização RodaNorte 259 disponível”**.
- `gradlew test`, `npm test` (13/13), `npm run lint` e `npm run build` passaram.

## 20. Detecção de plataformas, prints por motorista e robô por licença (2026-12-05)

### Catálogo vazio e detecção de package desconhecido

- Nenhuma plataforma é embutida no APK, no seed ou no banco: `PlatformCatalog.defaultSpecs` está
  vazio e a tabela `platforms` do painel foi zerada. Toda plataforma é cadastrada manualmente.
- O serviço de acessibilidade deixou de exigir package conhecido. Ele lê a janela ativa de
  qualquer app não sistêmico, aplica os gates de oferta e, se o package não tiver regra, cria um
  candidato com o label do app, package, texto do card, valores e print (quando autorizado).
- `POST /api/v1/platform-candidates` grava o candidato em `platform_candidates`. O painel mostra
  em **Plataformas → Cadastramento via Captura**, com imagem, package, texto e botão
  **Cadastrar via Captura**, que preenche ID, nome, package e keywords.
- Depois de cadastrar, o app recarrega `/api/v1/platforms` no heartbeat (~1 min) e passa a
  reconhecer o package sem atualizar o APK.
- Teste de API no painel: candidato `br.com.applocal.driver` apareceu como “Nova captura”; teste
  automatizado cobre o fluxo com `br.com.boraja.driver`.
- **Limitação do BlueStacks:** o host desativa serviços de acessibilidade de terceiros
  (`BstCommandProcessor` marca o componente como desabilitado), então o card real não pôde ser
  lido no BlueStacks. O fluxo de candidato foi validado por API/painel e, depois, por leitura real
  no AVD Android 15 (seção 21).

### Prints para cadastro/validação

- Além do card da oferta, o app captura o card **pós-aceite** (`ACEITE_CONFIRMADO`), para comparar
  como a plataforma mostra a corrida aceita.
- A tela **Prints** agrupa por motorista (com filtro por cliente), mostra ação, valor, km, minutos
  e hora; o botão **Apagar todos** limpa `captures` e `platform_candidates`.
- Os 66 prints antigos e os candidatos de teste foram apagados; o painel ficou com zero prints e
  zero plataformas.

### Robô habilitado por licença

- Nova coluna `robot_enabled` em `licenses` (padrão 1 para licenças antigas).
- **Gerar Chave** e **Gerar Lote** perguntam “Habilitar robô nesta chave”; a lista mostra o badge
  `Robô on/off`.
- `robotEnabled` vai no login, registro, `license-check` e heartbeat. No app:
  - sem robô, **Robô & Filtros** não aparece em Configurações;
  - auto-aceite fica bloqueado no serviço;
  - a bolha flutuante não é exibida;
  - o banner de hard-lock também é ocultado.
- Validado no BlueStacks: licença com `robot_enabled=0` fez o item **Robô & Filtros** desaparecer
  de Configurações; API `/auth/license-check` devolveu `robotEnabled=false`. A licença de teste
  foi removida e a licença real restaurada para robô ligado.

### Build

- `versionCode` 260 / `versionName` 2.8.9.
- APK release: 19.013.038 bytes (19,01 MB), SHA-256
  `d5e4795d6dec110c07d40aa7d626faae83c592ae3628cf366b23c616b7ce682b`.





## 22. Overlay somente em plataformas cadastradas (2026-12-06)

- Apps desconhecidos continuam sendo lidos apenas para cadastro: o package, o texto e o print
  viram candidato em **Plataformas -> Cadastramento via Captura**, sem card e sem corrida local.
- O overlay do semaforo e o registro de corrida agora existem somente para packages que ja estao
  no catalogo do painel (/api/v1/platforms).
- Conversas, navegador e redes sociais (WhatsApp, Telegram, Chrome, Instagram etc.) sao bloqueados
  explicitamente e nunca geram oferta.
- O motorista pode apagar ofertas TOCADA que entraram por engano no historico local.
- Build 260 / 2.8.9 publicado e instalado; APK de 19.013.038 bytes, SHA-256
  d5e4795d6dec110c07d40aa7d626faae83c592ae3628cf366b23c616b7ce682b.

## 23. Plataformas restauradas, monitoramento por motorista e Maps (2026-12-06)

### Catálogo restaurado

- O painel restaura uma única vez Uber, 99 Motorista, inDrive, La Move, RápidoCar, Urban66 e
  Urbano Norte, com os mesmos packages do app original. O marcador fica em
  `app_config.platforms_restored_2026_12`, então uma plataforma apagada pelo ADM não volta
  sozinha no restart.
- Packages duplicados criados por capturas antigas (`lamover` e `urbanonorte`) são desativados
  sem apagar histórico; o app recebe apenas um registro por package.
- A detecção/cadastro por captura continua ligada: apps desconhecidos viram candidatos no painel,
  sem overlay e sem corrida local.

### Monitoramento por motorista

- Nova tabela `driver_platforms` (`driver_id`, `platform_id`, `enabled`).
- **Motoristas → ícone Radar / aba Plataformas** mostra o catálogo com checkboxes e o modo
  (Robô Auto ou Manual). Salvar grava a seleção daquele motorista.
- `GET /api/v1/platforms` com token de motorista devolve somente as plataformas habilitadas.
  Plataforma cadastrada depois do motorista nasce desmarcada; o ADM libera caso a caso.
- Motorista novo nasce com o catálogo ativo daquele momento. Motorista antigo sem vínculos recebe
  o catálogo inteiro até o ADM salvar a primeira seleção.

### Google Maps

- Com o Maps em primeiro plano (ou usado há menos de 5 min), a bolha do robô mostra um selo azul
  do Google Maps, indicando que o motorista está em trânsito.
- Qualquer oferta que cair nesse estado é lida por 5 s e recusada automaticamente; depois o app
  volta ao Google Maps. Vale mesmo sem hard-lock ativo.
- A recusa só ocorre se o card ainda estiver na tela; se o motorista aceitar/recusar antes, o app
  respeita a ação dele.

### Build

- `versionCode` 261 / `versionName` 2.8.10.
- APK release: 19.013.042 bytes (19,01 MB), SHA-256
  `de739855cb5509b93c046469ff7c78c240bc23759a1e18ca98ee8d8a8ae2849d`.

## 24. Mensagem automática, Maps e bot sem auto-ativação (2026-12-06)

> **Removido na 264:** o envio automático de mensagens foi retirado a pedido do ADM; o motorista envia manualmente. O restante das regras de Maps e proteção do bot continua valendo.

### Mensagem automática (Opção B)

- Ao confirmar a corrida (card pós-aceite), o app monta a mensagem:
  “{Bom dia|Boa tarde|Boa noite}, {nome}! Já estou a caminho. Previsão de chegada: {N} min.
  Acompanhe minha localização em tempo real pelo GPS do aplicativo. Qualquer coisa, me chame por aqui.”
- Saudação pelo horário local; ETA de embarque estimado a 30 km/h.
- O nome só é usado quando aparece de forma explícita na tela (“Passageiro: João” ou nome composto);
  sem certeza, a mensagem sai sem nome.
- O app procura o botão **Chat**, abre a conversa, localiza o campo de texto, preenche e toca em
  **Enviar**. Funciona uma vez por corrida; falhas viram `MENSAGEM_FALHOU` no Log de Capturas e
  nunca bloqueiam a corrida.
- Validado no simulador: chat aberto, mensagem preenchida e enviada para “Pedro Rocha”, com
  retorno automático ao card da corrida.
- O envio é automático (sem os 3 s de confirmação), conforme a opção mais rápida escolhida.

### Bot nunca liga sozinho

- O auto-aceite é desligado ao confirmar qualquer corrida e também quando o processo do app inicia;
  o motorista precisa ativar de novo com ação explícita.
- Ativar/desativar mostra um aviso na tela: **BOT ATIVADO** ou **BOT DESATIVADO**.
- Ao destravar, o aviso passa a ser **BOT DESTRAVADO — ative o bot para novas corridas**.
- A abertura automática do Google Maps depois do aceite foi removida; o app permanece no card da
  plataforma para enviar a mensagem e o motorista abre o Maps quando quiser.

### Google Maps

- Maps em primeiro plano (ou usado há menos de 5 min): qualquer oferta é lida por 5 s, recusada de
  propósito e o app volta ao Google Maps.
- A bolha do robô mostra o selo azul de mapa enquanto o Maps está ativo.

### Build

- `versionCode` 262 / `versionName` 2.8.11.
- APK release: 19.013.042 bytes (19,01 MB), SHA-256
  `06faec9da60b99a9dd6f8a97f0bb60f13b9618f32573ae1a540ce6a248dbb889`.
- `gradlew test` e `gradlew :app:assembleRelease` passaram; painel com 14/14 testes.

## 25. Lista de Corridas ultra-compacta e ModalBottomSheet (2026-12-06)

### Lista

- Cabeçalho com ícone, **Corridas** (20 sp), “{N} ofertas detectadas” (12 sp) e total bruto
  acumulado (20 sp ExtraBold #10B981).
- Segmented control de 46 dp: **Aceitas (N)** e **Tocadas (N)**, aba ativa em #F5B800.
- Cada corrida virou uma pílula de **52 dp** com borda na cor do semáforo, badge de plataforma
  (84 × 28 dp), valor bruto, horário, R$/km, veredito e seta expansora.
- **8–9 corridas** cabem na tela de 1080 × 2400 sem rolagem; a 10ª exige um gesto curto.
- **FAB** amarelo (#F5B800) com “+” para registro manual.

### Detalhes

- Toque em qualquer pílula abre o **RideDetailsBottomSheet** (Material 3), com:
  - cabeçalho com plataforma, horário, veredito e fechar;
  - hero financeiro (R$/km, bruto e lucro líquido);
  - grid de distância/tempo, ganho/hora e ganho/minuto;
  - card de embarque/destino/bairro com **Classificar >** (Boa/Média/Ruim na hora);
  - **Waze** (deep link) e **Aceitar / Registrar Corrida**.
- O botão primário move a oferta TOCADA para **Aceitas** e fecha o sheet; “Apagar registro”
  remove o lançamento.

### Plataformas

- Nomes corrigidos: **Uber**, **99**, **RápidoC.**, **Urbano**, **InDrive**, **Urban66** e
  **La Move**. O painel remoto agora é convertido para o enum local correto em vez de cair
  sempre em OUTRA.
- A leitura do serviço de acessibilidade foi travada às plataformas monitoradas do Semáforo
  (quando a seleção está preenchida); apps desconhecidos continuam apenas como candidatos de
  cadastro, sem overlay.

### Build

- `versionCode` 263 / `versionName` 2.8.12.
- APK release: 19.029.426 bytes, SHA-256
  `7d301adc7b66afd91069513563fcffda39c62a5090e93e5bfd0622fc3941bb7b`.
- `gradlew test` e `gradlew :app:assembleRelease` passaram; lista, sheet, classificação e
  aceite validados no AVD.

## 26. Cálculo, corridas inteligentes, proteção do bot e Maps (2026-12-06)

### Cálculo corrigido

- A nota automática combinava R$/km e R$/h pelo `ordinal` do enum, cuja ordem não é
  CATASTROFE < RUIM < MÉDIA < BOA < ÓTIMA. Isso invertia o pior critério e deixava ofertas boas
  vermelhas. Agora existe uma função de severidade real e o pior critério manda.
- O R$/h e o R$/min usam `durationMinutes`, que o parser já preenche somando embarque + viagem.
  A lista somava o embarque outra vez, então o R$/h da tela divergia do card.
- O R$/km usa a distância total (embarque + viagem), igual ao card e ao aceite.
- A lista e o sheet recalculam a nota com a configuração atual, em vez de confiar no
  `qualityRating` gravado no momento da captura.

### Corridas inteligentes

- Nova média móvel das **últimas 30 corridas**: R$/km e R$/h.
- A oferta é comparada com essa média; se estiver 12% acima nos dois indicadores, sobe um degrau;
  se estiver 18% abaixo, desce um degrau. O comparativo aparece no cabeçalho e no sheet
  (“ACIMA DA MÉDIA”, “NA MÉDIA”, “ABAIXO DA MÉDIA” + percentuais).
- O sheet mostra a média de referência e o quanto a oferta está acima/abaixo em R$/km e R$/h.

### Bot e Google Maps

- O bot trava **imediatamente** ao executar o toque de aceite, antes de qualquer operação
  assíncrona, e desliga o auto-aceite. Uma segunda oferta não é aceita.
- Se a plataforma não confirmar em 12 s, a trava provisória é liberada e o auto-aceite continua
  desligado; o motorista decide.
- Aviso **BOT EM PROTEÇÃO — corrida aceita** ao travar.
- Maps aberto: se o bot estiver ativo e a oferta passar nas regras, ele aceita; se estiver
  desligado, fora das regras ou já houver aceite em voo, o card aparece por 5 s, é recusado e o
  Maps volta à frente (com a rota atual).
- O card do semáforo agora também é exibido no caminho de recusa do Maps; antes ele era omitido.
- Overlay ganhou aquecimento no `onServiceConnected`, repescagem de 350 ms quando o FGS está
  subindo e remoção antes do toque em Recusar para não engolir o gesto.

### Card de detalhes

- Cada endereço (embarque e destino) tem um botão de mapa padronizado de 32 dp.
- Endereços são normalizados (sem quebras de linha) para não abrir espaço vazio no card.
- Fontes do grid reduzidas para 9/11 sp; o rótulo “Distância / Tempo” e os valores não são mais
  cortados.
- “Classificar >” ficou com largura fixa e o bairro com peso, sem sumir quando o nome é longo.

### Mensagens automáticas

- Recurso removido na 264: o app não abre chat, não preenche e não envia mensagens. O motorista
  envia manualmente.

### Build

- `versionCode` 264 / `versionName` 2.8.13.
- APK release: 19.029.426 bytes, SHA-256
  `a049ef0bd9971cdfdcccab76ba34b4cc40a15db8db91461a5e9b2f3fbb34f3b6`.
- `gradlew test` passou (62 testes), incluindo a severidade do semáforo e a média das últimas 30.

## 27. Engenharia reversa do RodaPro e avaliação por referência (2026-12-06)

### Ferramentas configuradas

- REA clonado em `tools/rea` e registrado como MCP local `rea` em `opencode.json`.
- JADX 1.5.1 e jadx-headless-mcp 0.8.0 em `tools/rea-targets/tools`.
- XAPK `com.rodapro.app-75_arm64-v8a.xapk` extraído e decompilado em
  `tools/rea-targets/rodapro` (ignorado pelo Git).

### O que o RodaPro faz

- `R$/km = valor / km`, `R$/h = valor / (minutos / 60)`, `R$/min = valor / minutos`.
- Uber/99 usam a média dos últimos 7 dias; os demais usam R$ 2,00/km e R$ 50,00/h.
- Referências separadas para corrida curta e longa, interpoladas pela distância.
- Nota por razão: 100% da referência = boa; 85% = média; abaixo = ruim. Vale a pior
  entre R$/km e R$/h.

### O que foi implementado

- `SmartRideAdvisor` usa a média das **últimas 30 corridas** do RodaNorte.
- Sem histórico, usa o piso de mercado R$ 2,00/km e R$ 50,00/h.
- Referência curta (até 5 km) e longa (a partir de 15 km), com interpolação.
- Nota por razão: ÓTIMA >= 125%, BOA >= 100%, MÉDIA >= 85%, RUIM abaixo; pior critério.
- O cabeçalho mostra a média 30; o sheet mostra a referência da distância e os
  percentuais de R$/km e R$/h.
- O robô mantém os mínimos absolutos configurados para aceitar; a nota visual é
  relativa ao mercado.

### Build

- `versionCode` 265 / `versionName` 2.8.14.
- APK release: 19.029.426 bytes, SHA-256
  `2fa3ac254d1e18fd9e8ac1a4e7493e792fdd84629e645f6bea87594f3bf79ba1`.
- `gradlew test` passou com os novos testes de referência curta/longa e pior critério.
- Nenhum código do RodaPro foi copiado; a implementação é independente.

## 28. Pré-configuração, filtro de ofertas boas e margem (2026-12-06)

### Primeiros passos

- Card na Home com o checklist do RodaPro: conta, acessibilidade, bateria,
  localização, sobreposição e primeira oferta.
- Mostra progresso, próximo passo pendente e botão de ação; pode ser ocultado.
- A primeira oferta vista fica gravada em
  `rodanorte_onboarding.first_offer_seen`, então o checklist não volta depois
  de reiniciar o app.

### Regras extras do RodaPro

- **Mostrar só corridas boas** (`onlyGoodOffers`): ofertas RUIM/CATASTROFE não
  exibem card/notificação, mas continuam em Tocadas e o aceite manual ainda é
  detectado.
- **Margem de lucro desejada** (`targetProfitMarginPercent`, padrão 30%): usada
  no critério Lucro.
- **Referência única**: o overlay e a lista usam a mesma média 30 + curta/longa;
  a cor do card e da linha não divergem mais.
- O robô continua usando os mínimos absolutos configurados para aceitar.

### Build

- `versionCode` 266 / `versionName` 2.8.15.
- APK release: 19.045.810 bytes, SHA-256
  `62dacf4a9b715f0d8591ccfe82be2e0da5f30e7e7e4d61ed410f5f397143b754`.
- `gradlew test` passou; primeiros passos e configurações compilados.
- Próxima etapa: toggles de métricas do card, vibração, múltiplos overlays e
  silêncio de notificações.

## 29. Notificação única, Maps e rotas (2026-12-06)

### Notificação da oferta

- A notificação usa um **ID fixo (4700)**. A oferta nova substitui a anterior em
  vez de empilhar uma por corrida. A faixa antiga (4700–5699) é limpa uma única vez.
- O layout expandido segue o formato do RodaPro: valor, R$/km, R$/h, avaliação,
  embarque/destino e botões "Ver embarque"/"Ver destino".

### Retorno ao Maps

- O serviço não usa mais `google.navigation:` ao voltar para o Maps. Usa o launch
  intent da tarefa existente com `FLAG_ACTIVITY_BROUGHT_TO_FRONT` e remove
  `FLAG_ACTIVITY_RESET_TASK_IF_NEEDED`, então a navegação em andamento continua e
  o diálogo "Sair da navegação?" não aparece.
- O fluxo de 5 s (recusar e voltar ao Maps) foi preservado.

### Overlay

- Novos interruptores: R$/km, R$/h, lucro, R$/min e vibração.
- Lucro em percentual ou reais.
- Os interruptores valem para o card real (Views) e para o preview.
- Vibração usa `VibrationEffect` (180 ms) e a permissão `VIBRATE`.

### Rotas

- O app tenta primeiro `POST /api/v1/geo/address-route` no painel, com timeout de
  2 s. O painel geocodifica, calcula a rota e guarda cache no SQLite.
- Se o painel não responder, o app cai nas APIs públicas Nominatim/Photon/OSRM.
- O painel usa OSRM próprio quando `GEO_OSRM_URL` está configurado e pode priorizar
  Photon/Nominatim local com `GEO_PREFER_LOCAL=1`.
- Teste local: primeiro cálculo 2.749 ms; segundo (cache) 1 ms.

### Cálculo

- Novas referências curta/longa configuráveis (padrão 5/15 km; valores em branco
  usam a média das últimas 30 corridas).
- Novo critério "Mínimo por km", equivalente ao CI do RodaPro.
- O mapa completo de cálculos está em `docs/RODAPRO-CALCULOS.md`.

### Build

- `versionCode` 269 / `versionName` 2.8.18.
- APK release: 19.067.070 bytes, SHA-256
  `28a04f89c46a0af1b251c0a84f1bb4b0db54fca661054b9ec6665a8a106b6999`.
- `gradlew test` passou; `npm run lint` e `npm test` passaram (14 testes).

## 30. Geocoder local, cálculo automático e limpeza (2026-12-06)

### Geocoder local

- `painel/geo` ganhou o serviço `geocoder` com Nominatim 5.3 e o extrato
  Norte do Brasil (~162 MB). O primeiro start importa; depois usa o volume
  `./data/nominatim`.
- O painel usa `GEO_PREFER_LOCAL=1`, `GEO_NOMINATIM_URL` e `GEO_OSRM_URL`
  para resolver endereço e rota sem depender do Google.
- Photon foi avaliado: o menor dump público é o do planeta (63 GB comprimido),
  então Nominatim local é o caminho viável para Ji-Paraná/Rondônia.
- O app já chama `POST /api/v1/geo/address-route` e agora mantém cache de rota
  em memória, além do cache SQLite do painel.
- O daemon do Docker está parado neste ambiente; o compose foi validado com
  `docker compose config`, mas o import do Nominatim não foi executado aqui.

### Cálculo

- Modo automático: Uber/99 usam a média dos últimos **7 dias**; os demais usam
  o piso 2,00/km e 50,00/h. Régua **90/70** no automático.
- Novo modo **Lucro por referência**: transforma custo por km e margem em
  referências de R$/km e R$/h, como o `ReferenciaLucro` do RodaPro.
- O modo manual/curta-longa/CI/Lucro continua com a régua 100/85.
- Referências curta/longa configuráveis e "Mínimo por km" foram mantidos.

### Notificações

- Silêncio configurável para a notificação de oferta (padrão 22h–7h),
  atravessando a meia-noite. O card continua aparecendo; só a barra silencia.

### Limpeza e otimização

- Removido o fluxo morto `tryEnrouteWhileLocked`, que estava sempre bloqueado
  por `|| true`, e a configuração `enrouteEnabled`.
- Removidos DTOs e a chamada `planEnroute` do app, que não eram usados.
- `SmartRideBaseline.referenceFor` foi removido; a interpolação ficou em um
  único lugar (`SmartRideAdvisor.referenceFor`).
- O repositório passou a buscar apenas as 200 corridas mais recentes para
  calcular as referências, em vez de carregar o histórico inteiro a cada oferta.
- Cache de rota em memória (limite de 500 entradas).

### Build

- `versionCode` 271 / `versionName` 2.8.20.
- APK release: 19.067.070 bytes, SHA-256
  `8978b306c8fa8f2e0d4cc68633d7d5732d775b2e74668ed0737703738c4380db`.
- `gradlew test`, `gradlew :app:lintDebug`, `:app:assembleRelease`, `npm run lint`,
  `npm test`, `npm run build` e `docker compose config` passaram.
- Painel aberto em Config do App & OTA mostrando a release 271.
- App não pôde ser capturado: não há aparelho/AVD disponível neste ambiente.

## 31. Bateria de teste no emulador — APK 271 (2026-12-06)

### Ambiente

- AVD `rn_test_2`, Android 15 (API 35), 1080 × 2400.
- APK release 271 / 2.8.20, `minSdk 24`, `targetSdk 36`.
- Instalação por `adb install -r`: sucesso.

### Fluxo validado

- Abertura gelada: 2.677 ms na primeira vez; 1.659 ms com sessão.
- Licença: chave de teste criada no painel foi aceita.
- Cadastro: conta criada e login automático.
- Primeiros passos: 5 de 6 após acessibilidade, bateria, localização e
  sobreposição. A primeira oferta real continua pendente.
- Acessibilidade: serviço vinculado como “RodaNorte Leitor e Robô”.
- Oferta simulada UberX (R$ 18,50; 1,2 + 5,8 km; 14 min): R$ 2,64/km,
  nota **ÓTIMA**, salva em Tocadas.
- Overlay real: R$ 20,80; +R$ 16,50 (79%); R$ 3,35/km; R$ 86/h; embarque
  0,9 km; 14 min; destino Nova Brasília.
- Toggle **R$/km** desligado: o card real escondeu o R$/km e manteve R$/h e
  lucro.
- Notificações: só o foreground “RodaNorte • Semáforo” na barra; sem pilha.
- Métricas, Financeiro e Radar/Clima abriram normalmente.
- Reinício: sessão persistiu e voltou direto para a Home.
- Monkey com 120 eventos: sem FATAL/ANR.
- Memória: ~128 MB PSS / ~268 MB RSS.

### Observações

- `am force-stop` desliga o serviço de acessibilidade no Android; o checklist
  volta para 4/6. Reativando o serviço, volta para 5/6. Não é bug do app.
- O simulador salva em Tocadas, mas não dispara a notificação da barra; a
  notificação de oferta real precisa ser validada com uma oferta verdadeira.
- A navegação real no Maps e o retorno após 5 s continuam dependendo de teste
  com Uber/99 e Maps no celular físico.

### Evidências

- `docs/evidence/2026-12-06/app/README.md`
- `docs/evidence/2026-12-06/app/index.html`
- 22 capturas em `docs/evidence/2026-12-06/app/`.

## 32. Entrada com conta existente após o vínculo — APK 272 (2026-12-06)

### Fluxo

- No passo de cadastro pós-licença, o botão **JÁ TENHO CONTA — ENTRAR COM
  USUÁRIO E SENHA** troca para o login sem perder a chave validada.
- O login envia usuário, senha, chave e HWID; o painel vincula a licença e o
  aparelho à conta existente.
- O botão **NÃO TENHO CONTA — CRIAR COM A CHAVE** volta ao cadastro.
- As regras de decisão ficaram em `LoginUiState` (`showsRegistrationForm`,
  `showsCredentialForm`, `primaryAction`) e são cobertas por 5 testes JVM.

### Validação

- Cenário: ADM desvinculou o aparelho, manteve a licença ligada ao motorista e
  o app revalidou a chave. A tela mostrou cadastro + botão; o toque abriu o
  login com `teste.emulador`; a senha existente entrou na Home.
- Backend: licença voltou a `active`, `bound_devices` recebeu o HWID e
  `driver_id` permaneceu o do motorista.
- `gradlew test`: 72 testes JVM, 0 falhas. `gradlew lint` e
  `:app:assembleRelease` passaram. Painel: 14 testes e `tsc --noEmit` passaram.

### Build

- `versionCode` 272 / `versionName` 2.8.21.
- APK release: 19.067.070 bytes, SHA-256
  `464d791db7cce68365dc74e0728a3b89666be92fa91aac33423061ea3ab58d66`.
- Release publicada no painel e servida por `/api/v1/app/latest.apk`.
- Assinatura igual à 271, permitindo atualização por cima.

### Evidências

- `docs/evidence/2026-12-06/login-conta-existente/README.md`
- `docs/evidence/2026-12-06/login-conta-existente/index.html`
- 3 capturas em `docs/evidence/2026-12-06/login-conta-existente/`.

## 33. Login sem chave na tela inicial — APK 273 (2026-12-06)

### Fluxo

- A tela inicial passou a ter o botão **JÁ TENHO CONTA — ENTRAR SEM CHAVE**.
- O botão abre usuário + senha sem pedir a chave; **ATIVAR APARELHO COM CHAVE**
  volta para a ativação normal.
- O backend só aceita o login sem chave quando o `hwid` já pertence ao mesmo
  motorista. Aparelho novo/desvinculado recebe `409 LICENSE_REQUIRED` e o app
  mostra a mensagem pedindo a chave.
- A regra evita pular licença e limite de aparelhos: o vínculo continua sendo
  feito pela chave ou pelo ADM.

### Validação

- Login sem chave antes do vínculo: recusado com a mensagem de aparelho não
  vinculado; nenhum device foi criado.
- Após vincular `RA-SP289` ao `teste.emulador`, o login sem chave entrou na Home.
- Painel confirmou HWID `b1e868…c05f6` na conta e na licença, status `active`.
- `gradlew test`: 73 testes JVM, 0 falhas. `gradlew lint` e
  `:app:assembleRelease` passaram. Painel: 14 testes e `tsc --noEmit` passaram.
- O teste de login com chave do painel ganhou os casos: sem chave e sem vínculo
  → 409; depois do vínculo → 200.

### Build

- `versionCode` 273 / `versionName` 2.8.22.
- APK release: 19.067.070 bytes, SHA-256
  `1e278a4d69dfe0413f7e9223f12271807c30b0b1a8ceb96d9640927ff8682edb`.
- Release publicada no painel e servida por `/api/v1/app/latest.apk`.
- Assinatura igual à 271/272, permitindo atualização por cima.

### Evidências

- `docs/evidence/2026-12-06/login-sem-chave/README.md`
- `docs/evidence/2026-12-06/login-sem-chave/index.html`
- 4 capturas em `docs/evidence/2026-12-06/login-sem-chave/`.

## 34. Aceite, overlay, rota, avaliação e Home — APK 274 (2026-12-06)

### Correções

- **Pós-aceite:** `Cheguei ao local`, `Iniciar viagem`, `Detalhes da rota` e
  `A caminho do passageiro` são âncoras fortes. Elas vencem um “Aceitar” que
  tenha sobrado na árvore de acessibilidade, então o card aceito não é salvo
  como nova oferta.
- Quando o probe confirma o aceite, a corrida vai para **Aceitas** e o overlay
  e a notificação da oferta são fechados. Antes o app chamava o card de novo
  depois do aceite.
- **Notificação:** ID fixo da última oferta; a notificação é cancelada no
  aceite, na recusa, na expiração ou ao fechar o card. O aviso do serviço em
  segundo plano continua sendo a notificação obrigatória do Android, silenciosa
  e de importância mínima.
- **Rota completa:** o botão Waze foi trocado por **Rota completa**, que abre o
  Google Maps com localização atual → embarque → destino. Os ícones individuais
  de mapa ao lado dos endereços foram removidos.
- **Avaliação:** a nota segue apenas o critério escolhido. Bairro de risco e
  embarque acima do limite continuam como alerta e gate do robô, mas não
  rebaixam a nota. O caso R$ 24,22 / 10,3 km / 19 min / RápidoCar passou de
  **Média/ATENÇÃO** para **Boa**, igual ao RodaPro; o robô continua recusando
  pelo embarque de 2,9 km.
- **Gráfico:** o selo “Pico Xh” ficou em linha única e o subtítulo usa a largura
  inteira do card; o texto não é mais esmagado na vertical.
- **Home:** coluna compacta sem `LazyColumn` no estado normal. O clima virou
  parte da linha da cidade no cabeçalho; os cards de clima e gastos saíram da
  Home (continuam em Radar e Gastos). A rolagem só aparece em estados especiais
  (primeiros passos, biometria ou Hard-Lock).

### Validação

- `gradlew test`: **77 testes JVM**, 0 falhas. Novos testes cobrem pós-aceite
  com “Aceitar” residual, oferta com “Detalhes da rota” e a nota BOA com
  embarque acima do limite.
- `gradlew lint` e `:app:assembleRelease` passaram. Painel: 14 testes e
  `tsc --noEmit` passaram.
- Emulador: Home sem rolagem; “Pico 16h” horizontal; oferta R$ 24,22 avaliada
  como **BOA**; detalhe com **Rota completa**; registro movido de Tocadas para
  Aceitas.
- Falta validar o aceite real em RápidoCar/99/Uber no celular: confirmar que a
  corrida sai de Tocadas, entra em Aceitas e o overlay não volta na tela
  “Cheguei ao local”.

### Build

- `versionCode` 274 / `versionName` 2.8.23.
- APK release: 19.067.070 bytes, SHA-256
  `cab51bbf43a604d1ad7e3068e895817c264e9e064b2953cc84cd348c97302e41`.
- Release publicada no painel e servida por `/api/v1/app/latest.apk`.
- Assinatura igual à 271/272/273, permitindo atualização por cima.

### Evidências

- `docs/evidence/2026-12-06/ajustes-274/README.md`
- `docs/evidence/2026-12-06/ajustes-274/index.html`
- 3 capturas em `docs/evidence/2026-12-06/ajustes-274/`.
