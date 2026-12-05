# Mapeamento do App RodaNorte 2.0 (radar de produção) — via emulador

> Documento gerado a partir de exploração ao vivo do app instalado no emulador (`emulator-5554`, AVD `rn_test`, Android 15/API 35, 1080x2400 @420dpi).
> AppId: `com.aistudio.rodanorte.jiparana` · namespace Kotlin `com.example` · APK debug `app-debug.apk` (26.7 MB).
> Credenciais DEBUG: motorista `master` / admin `admin`, senha `RodaNorte@2026` (funciona sem backend quando `BuildConfig.DEBUG`).
> Data do mapeamento: 2026-12-03.

---

## 1. Visão geral

O app 2.0 é Kotlin + Jetpack Compose, tema escuro com identidade amarelo/roxo, organizado em **5 abas na barra inferior**:

| Posição | Aba | Conteúdo |
|---|---|---|
| 1 | **Início** | Home do motorista / dashboard do dia |
| 2 | **Métricas** | Termômetro real, calendário, mapa de calor, análises |
| 3 | **Corridas** | Lista de corridas + botão `Ler / Semáforo` (robô) |
| 4 | **Financeiro** | Calendário de performance + relatório do dia |
| 5 | **Radar** | Clima, chuva e eventos (IA) |

Topo da Home: saudação (`Olá, <nome> • Ji-Paraná - RO`), sino de notificações, **engrenagem** (Configurações) e um ícone de **grade** (portal/menu — leva ao Painel ADM quando logado como admin).

---

## 2. Aba Início (Home do motorista)

- **Resumo de Hoje** — cartão principal:
  - Ganho Líquido Hoje (R$) grande; chip "Bruto R$ 0,00"
  - Grade: Corridas · Km rodados · Km médio/h · Média R$/km · Média R$/hora · Tempo hoje
  - **Meta**: `R$ 0,00 / R$ 216,67` com `0%`, barra de progresso, botão `Editar`, "Faltam R$ …", link "Ver análise completa →"
- **Clima & Chuva • Ji-Paraná - RO** — atalho que leva ao Radar; mostra resumo ("Toque para ver chuva por hora e eventos")
- **Turno & Odômetro** — estado (`Aguardando`), "GPS ao vivo + odômetro manual", botão grande **Abrir Turno** + botão de histórico (relógio)
- **Ações rápidas** (linha de atalhos com ícones): **Abastecer**, **Gastos**, **Corridas**, **Métricas**
- **Gastos Extras do Dia** — lista de lançamentos de manutenção/gastos com botão `+ Gasto`
- **FAB** amarelo `+` (ação rápida principal)

---

## 3. Aba Métricas

- Abas internas: **Geral · Calendário · Mapa Calor · Análises**
- Filtros de período: **Hoje · 7d · 30d**
- **Termômetro Real do Dia** — gauge animado com medidores: **Termômetro**, **R$/Hora**, **Custos**, **Eficiência**
  - Estado "PRONTO P/ RODAR", **R$/km real**, **custo base R$ 0,65/km**, **meta R$ 1,80/km**
- Cartões e gráficos analíticos (o app tem componentes próprios de gráficos animados)

---

## 4. Aba Corridas

- Cabeçalho `Corridas` + total em R$ (verde)
- Abas: **Registradas (n)** · **Tocadas (n)** — "Tocadas" = ofertas detectadas pelo leitor/robô
- Botões: **+ Registrar** (manual) e **Ler / Semáforo** (leitor/robô)
- Estado vazio: "Nenhuma corrida registrada — Use 'Registrar' para lançar uma corrida ou aceite ofertas detectadas pelo leitor." + CTA "Registrar Primeira Corrida"
- **FAB +**
- Quando há ofertas avaliadas, aparece a **régua de modelos do overlay**: `Compacto · Completo · Premium · Vertical · Inte…` (o modelo ativo fica destacado)

### 4.1 Diálogo "Leitor Origem/Destino & Semáforo"
- Modos: **Texto capturado** | **Campos manuais**
- **Modelos rápidos (catálogo do painel + 3 gates anti-falso-positivo):** `UberX`, `RápidoCar`, `Sem ETA (30 km/h)`, `Gate Pós-Aceite`
- Campo **"Texto da oferta (nós separados por linha)"** — exemplo:
  ```
  UberX
  R$ 18,50
  1,2 km até passageiro
  5,8 km • 14 min
  Origem: Av. Brasil - Nova Brasília
  Destino: Rua Amazonas - Centro
  ```
- Ações: **Gates Auto** · **Avaliar no Semáforo** · **Fechar**

### 4.2 Card do semáforo (resultado da avaliação)
Exemplo real (oferta do exemplo avaliada com os parâmetros padrão):
- Selo **"✓ Boa"** (verde) + indicador de sinal
- **R$ 18,50** · `+R$ 18,50 (100%)`
- **R$ 2,64/km** · **R$ 79,29/h**
- **1,2 km • 14 min • Uber**
- Destino: `Rua Amazonas - Centro`
- Toast: *"Oferta aprovada pelos gates (Boa) em Tocadas."* e o contador **Tocadas** incrementa.

> Regra observada: a oferta é classificada por **gates** (R$/km, R$/h, embarque, etc.) e registrada em "Tocadas" — exatamente a lógica do app antigo, porém reescrita.

---

## 5. Aba Financeiro

- **Calendário mensal de performance** com cores por meta (verde = meta batida, amarelo = parcial, vermelho = negativo), navegação por dia/semana
- Métricas: **Dias trab.**, **Na meta**, **Lucro mês**
- Legenda de cores + **Relatório de Hoje**

---

## 6. Aba Radar — "Clima, Chuva & Eventos"

- Abas: **Clima & Tudo · Só Chuva/Clima · Eventos IA**
- Cartão de clima ao vivo (ex.: `Ji-Paraná 25°C`, nublado, sensação 30°C, ~99% umidade, vento)
- **Linha do tempo por hora** com previsão de chuva (mm/%) e detecção de **"Demanda alta"** via IA
- Aviso-resumo: ex. "Chuva prevista às 02:00 (71%) • Alta Demanda"

---

## 7. Configurações (engrenagem da Home)

Tela `Configurações` com chip **"⚠ Permissões"** no topo e **4 abas**: `Overlay · Robô & Captura · Veículo & EV · Sistema`.

### 7.1 Aba Overlay
- **Overlay & Semáforo** — "Vertical • 94% • X:50% Y:14%"
- Sub-abas: **Visual · Posição · Regras**
- **Escolha o modelo do overlay:** `Compacto`, `Completo`, `Premium`, `Vertical` (ativo), `Inteligente`, `Minimalista`
  - Descrição do Vertical: *"Vertical Compacto — Economiza largura na tela com métricas e destino"*
- **Opacidade do overlay** — slider (94%)
- Botões: **Ver Preview** · **Ativar Overlay**

### 7.2 Aba Robô & Captura (coração do robô)
- **Captura de Prints & Leitor** — chip `● ATIVA • ADM`; "Sempre ativa em segundo plano • Decisão ADM"; contadores **Vistas**, **Auto-Aceitas**, **Bloq/Gate**; seção **Log de Capturas (n)**
- **Robô de Aceite Automático** — toggle
  - Desativado: "Apenas análise visual"
  - Ativado: **"Ativo para corridas dentro das metas"**
- **Bolha Flutuante do Robô (48dp)** — toggle; "Verde = ativo • Vermelho = travado (toque p/ destravar)"; "Segure 3s p/ ocultar"
- **Catálogo de Plataformas (Auto vs Manual)** - "Plataformas cadastradas no painel"
  - Texto: *"Escolha por app: AUTO (toca e aceita sozinho + Hard-Lock) ou MANUAL (exibe semáforo e detecta aceite)."*
  - Lista (nome + package + toggle):
    | App | Package | Modo |
    |---|---|---|
    | Uber | `com.ubercab.driver` | MANUAL |
    | 99 Motorista | `com.taxis99` | MANUAL |
    | inDrive | `sinet.startup.inDriver` | MANUAL |
    | La Move | `br.com.lamover.taxi.drivermachine` | MANUAL |
    | **RápidoCar** | `br.com.devbase.rapidocar.prestador` | **AUTO** |
    | Urban66 | `br.com.urban66.taxi.drivermachine` | MANUAL |
    | Demais apps | Cadastrados no painel (Plataformas) | Definido no painel |
- **Parâmetros mínimos do robô** — `R$ 2,00/km • R$ 50/h • Embarque 3,0km`; expandido:
  - Min. R$/km = **2.00** · Min. R$/h = **50** · Valor mín. (R$) = **10.00** · Embarque máx (km) = **3.0**
  - Toggle **"Bloquear bairros classificados como RUIM"**
  - Botão **Salvar Regras do Robô**
- **Áreas & Bairros** — "0 bairro(s) mapeado(s)"; **Cadastrar novo bairro** ("Classifique como Bom, Médio ou Ruim")

### 7.3 Aba Veículo & EV
- **Parâmetros do Veículo & EV** — "Suporte completo a Combustão, Híbrido e Veículo Elétrico (kWh) com pneus, manutenção e depreciação no custo/km."
- **Tipo de propulsão:** `Combustão` (ativo) · `Híbrido` · `Elétrico (EV)`
- Campos: **Modelo** (ex: Dolphin), **Placa**, **Odômetro atual (km)**
- **Consumo, Tanque & Bateria** (Combustão): **Tanque (L) = 50**, **Consumo ref. (km/L)**
- **Custos fixos, pneus & desgaste** — `Fixo R$ 0/dia • Manut. R$ 0/km`
- Botão **Salvar Parâmetros do Veículo**

### 7.4 Aba Sistema
- **Assinatura Ativa** (verde) — "Acesso completo ao RodaNorte Pro (Master Teste)" + chip `ATIVO`
- Botões: **Meu Perfil** · **Mural & Avisos**
- **Permissões do Semáforo & Robô — 0 de 5 ativas** ("Toque para liberar"):
  1. **Localização GPS (km automático)** — Pendente → `Permitir`
  2. **Gravar distância por GPS** — toggle ON
  3. **Overlay (sobrepor outros apps)** — Pendente → `Ativar`
  4. **Background / Notificações** — Pendente → `Ativar`
  5. **Bateria (Otimização desativada)** — Pendente → `Liberar`
  6. **Acessibilidade (leitura & aceite)** — Pendente → `Configurar`
- **Autenticação Biométrica** — toggle ("Cadastre uma biometria no Android")
- **Conexão Backend HTTPS** — "Servidor não configurado"; expandido mostra:
  - Campo **"URL HTTPS do servidor / túnel"**
  - Botão **Atualizar URL HTTPS**

> 🔑 **Ponto de integração com o painel novo:** o campo *URL HTTPS do servidor / túnel* aponta o app 2.0 ao backend. Hoje está "não configurado".

---

## 8. Permissões exigidas (5 gates)

O robô/semáforo do app 2.0 depende de **5 permissões** liberadas pelo usuário (mesma filosofia de "gates" do app antigo):

1. Localização GPS (km automático)
2. Gravar distância por GPS (toggle interno)
3. Overlay / sobrepor outros apps
4. Background + Notificações
5. Bateria (otimização desativada)
6. Acessibilidade (leitura & aceite) ← *gate do robô propriamente dito*

---

## 9. Diferenças vs. o app antigo (RodaPro `com.ride.accepter`)

| Aspecto | App antigo | App 2.0 |
|---|---|---|
| Stack | Java/Xposed-ish + engine ofuscada | Kotlin + Compose + Room |
| Robô | 3 gates + hard-lock (native) | Gates + Hard-Lock na UI, catálogo por app |
| Catálogo de plataformas | Dinâmico | 100% painel; cards de package desconhecido viram candidatos |
| Backend | Painel + Supabase | API própria `/api/v1/*` (não existe infra ainda) + `/api/admin/*` |
| Painel ADM | Embutido (simples) | `AdminPanelScreen` embutido (a evoluir) |
| Overlay | Modelos fixos | 6 modelos (Compacto/Completo/Premium/Vertical/Inteligente/Minimalista) |
| Financeiro | Básico | Calendário de performance + termômetro real |
| Clima/Eventos | Não tinha | Radar com IA (chuva + demanda) |

---

## 10. Backend do app 2.0 (contratos já no código)

- Base: `RodaNorteApiService.kt` — auth login, `driver/me`, `journeys|rides|fuelings/sync`, `admin/*`.
- Login ADMIN e DRIVER são **isolados** (portais diferentes).
- Room: 11 tabelas, todas com `driverId` (modelo multi-motorista pronto).
- `PlatformCatalog.kt` — catálogo começa vazio; plataformas vêm do painel e cards desconhecidos são enviados como candidatos.
- `AdminPanelScreen.kt` + `AdminViewModel.kt` — painel ADM embutido atual (a ser substituído/expandido pelo painel novo).
- Firebase AppCheck + Gemini + Keystore já integrados.
- `usesCleartextTraffic=false` → **HTTPS obrigatório**.

---

## 11. Notas de ambiente (emulador)

- O emulador desta máquina é **instável**: caiu 2x durante a sessão (GPU `auto` e `swiftshader_indirect`).
- Renderização por software (`-gpu swiftshader_indirect`) é mais lenta e pode disparar "System UI isn't responding" (basta tocar **Wait**).
- Navegação por **coordenadas** (Compose não expõe textos no `uiautomator dump`).
- Recomendação para uso real: device físico ou emulador com aceleração de hardware (HAXM/WHPX) e ≥4 GB RAM.
