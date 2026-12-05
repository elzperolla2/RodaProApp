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
- O fluxo de cadastro foi testado em 720x1280 e 1080x2400; a rolagem mantém os campos e o
  botão acessíveis.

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
| Auto-update via `REQUEST_INSTALL_PACKAGES` fora da Play | MÉDIO | Depende do canal de distribuição |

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
- APK público: download pelo túnel validado, 27,28 MB, SHA-256
  `0d511505dbc3057b1add5fa4dfbb23bab5780ea9ac25defcac88e8f75b25053a`.
- BlueStacks 720x1280: conflito de aparelho exibido na validação da chave; botão “Já
  desvinculou? Validar novamente” liberou o cadastro após o unbind do ADM; WhatsApp abriu
  `+55 69 99317-7676`.
- Não executado: corrida real com auto-aceite, build release assinado, comparação com celular
  físico.

## 5. Comparação emulador x celular

- BlueStacks (720x1280, Android 9) e AVD (1080x2400, Android 15): a tela de login rola e
  mantém campos/botões alcançáveis; o formulário completo exige rolagem no BlueStacks.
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
- `682fdaa` — desenho do robô novo, abas e abastecimento (spec).

## 10. Próximos passos recomendados

1. Testar o APK em celular físico, mesma versão do BlueStacks.
2. Fechar a auditoria visual de todas as telas com escala de fonte e larguras diferentes.
3. Implementar as 6 abas de Configurações do desenho aprovado.
4. Concluir o `RobotEngine`/política e testar com ofertas reais em ambiente controlado.
5. Gerar release assinado com o keystore de produção, habilitar R8 e testar.
6. Revisar a política de distribuição do auto-aceite antes de qualquer publicação.
