# Relatório: como está exatamente o projeto hoje

Data: 07/12/2026 · HEAD `1c632c0` · árvore limpa.

## 1. Ficha técnica

| Item | Estado |
|---|---|
| App Android | `versionCode 288` / `versionName 2.9.2` · minSdk 24 · target/compile 36 · `com.aistudio.rodanorte.jiparana` |
| Testes do app | **98 JVM, 0 falhas** · `lint`, `assembleDebug`, `assembleRelease` verdes |
| Painel | Node/Express + SQLite (`painel-rodapro@2.0.0`, porta 3100) · **16 testes, 0 falhas** · `tsc` limpo |
| Release vigente | `RodaNorte-288.apk` · 19.034.298 bytes · SHA-256 `7e05ce7110715f0b7091f73d8c61796c48dca4400936e2a122f2fd52185f1161` |
| Servidor local | Ativo (reinciado hoje para aplicar rotas de backup/tocadas) |
| Plataformas no painel | rapidocar, uber, 99, indrive, lamove, urban66, urbano-norte — todas habilitadas para o motorista real |

## 2. Divergências: o relatório antigo vs. o código de hoje

O texto de referência colado descreve uma versão que **não existe mais**.
Verificado por varredura no código:

| Afirmava o texto antigo | Hoje, de fato |
|---|---|
| Ícone de grade no Início → "Central do Motorista" (bottom sheet) | **Não existe.** O Início tem cabeçalho (emblema, saudação, clima, notificações, configurações), Cockpit de Hoje, Turno & Odômetro e Ações Rápidas (Gastos/Corridas/Métricas) |
| Bloco "Pisos de Desempenho" e "Ritmo e Diluição" dentro de Configurações | **Viraram páginas**: "Custos e Avaliação de Corridas" (abas Custos/Critérios/Preferências) e "Metas & Ritmo" |
| Dois botões: "Salvar referências" + "Salvar alterações" | **Um só**: "Salvar Alterações", fixo no rodapé (52dp) |
| Aba Plataformas mostrando nomes de pacotes (`com.taxis99`…) | Mostra **nome + logo/monograma** por app; pacote só internamente |
| Controles "roxos/lilás" | A paleta é azul `#3B82F6` (o "RodaPurple" é azul), ouro `#F5B800`, verde `#10B981` — sem lilás |
| Atualizações do App espremidas em Licença & Conexão | Página própria: `Sistema > Atualizações do App` |
| Card gigante do Robô com 3 abas aninhadas | Robô & Bolha, Plataformas, Regras, Regras por plataforma, Log — **cards separados** |
| "R$ 0,00 / 0 corridas / 0,0 km" como problema | Estado de sessão (banco novo/sem turno), não defeito |

## 3. Arquitetura (como está)

- Monorepo: `app/` (Gradle/Kotlin/Compose) + `painel/` (Express/React/SQLite). Supabase só backup; runtime é SQLite.
- Regra de negócio pura em `domain/` sem Android; rede só em `core/network`; ViewModel + UiState imutável; Room no app.
- Motor único `RideEvaluationEngine` para oferta ao vivo, histórico, overlay, notificação e prévia.
- Painel: rotas `/api/v1/*` autenticadas por token Ed25519; `driver_id` SEMPRE do token, nunca do corpo.

## 4. O que está funcionando (por área)

### Avaliação (consultor financeiro)
- Seis categorias: Péssima 0–24, Ruim 25–47, Média 48–66, Boa 67–81,
  Excelente 82–91, Extraordinária 92–100.
- Nota 0–100 com pesos 25/20/20/15/10/10 (R$/km, R$/h, lucro, embarque,
  tempo, margem).
- Travas: prejuízo nunca é Boa+; faixa bruta, embarque acima do limite,
  bairro ruim, ganho/h abaixo do mínimo e dados incompletos rebaixam.
- **Dados incompletos ⇒ INCOMPLETA ⇒ nota ≤ Média** (inclui inDrive sem
  viagem informada). EXTRAORDINÁRIA exige tudo completo.
- R$/km sempre sobre embarque + viagem (nunca só a perna da viagem).

### Leitura de ofertas (parser por plataforma)
- RápidoCar: pares distância/endereço; `2,4 km (4 min)` nunca vira endereço;
  embarque e destino reais ancorados no card.
- inDrive: `~570 m` / `~4,6 km` = **embarque** (corrigido hoje na 288);
  chips R$ 17/R$ 18 não viram tarifa; viagem só se o mapa expuser texto.
- Genérico para Uber/99/La Move/Urban66/Urbano; ETA estimado a 30 km/h;
  nota do passageiro lida quando o card traz.

### Overlay e robô
- 6 estilos de card; opacidade, escala, posição (X/Y + presets), duração,
  vibração, janela de silêncio 22h–7h; registro ao aceitar ou por toque.
- Robô: aceite automático com filtros próprios (nota mínima, embarque/km,
  R$/km, R$/h, lucro, nota do passageiro, bairros, dados completos) e
  regras por plataforma; Hard-Lock; bolha flutuante; captura de prints sob
  autorização do ADM; Log com diagnóstico (texto bruto quando o embarque
  não é lido).
- Leitura: throttle 300ms por plataforma + até duas releituras para cards
  lentos; screenshot em thread de IO, fora do caminho crítico.

### Backup e sincronização (vinculado à conta)
- `PUT/GET /api/v1/backup` (snapshot por motorista, 8 MB, 409 por
  `clientUpdatedAt`) e `POST /api/v1/shifts/close` (pacote imutável do
  turno, retenção de 30).
- Snapshot leva: jornadas, corridas, abastecimentos, despesas, veículo,
  bairros, **manutenção** e TODAS as configurações (robô, overlay,
  avaliação, metas, plataformas monitoradas).
- Ofertas TOCADAS do turno aberto voltam: no snapshot, no merge do painel e
  na importação única por turno ao abrir o app (dedupe + mutex). Só saem
  ao encerrar o turno com pacote e snapshot confirmados.
- Contas antigas sem snapshot: o painel monta recuperação pelas tabelas
  canônicas. Restauração força auto-aceite desligado.
- Ciclos: heartbeat/kill-switch 1 min; dados 5 min; backup ao sair do app;
  backup imediato após corrida.

### Interface (auditoria 286/287)
- Design system `RodaDimens` (botões 48/52dp, aba 40dp, espaçamentos) e
  `rodaFieldColors()` único para campos.
- Configurações: 3 grupos (OPERAÇÃO & SEMÁFORO, CUSTOS & METAS, SISTEMA) e
  **8 páginas**: Overlay & Semáforo, Robô & Filtros, Bairros & Zonas,
  Custos e Avaliação, Metas & Ritmo, Permissões, Licença & Conexão,
  Atualizações do App.
- Abas padronizadas com seleção animada; alvos de toque 48dp; barra inferior
  com 5 destinos e NavigationRail ≥600dp com 9; Corridas com ícone do Maps
  no embarque **e** no destino; rota atual → embarque → destino.
- Previews multi-dimensão (360/412/600dp, fonte 130%) sem dependências novas.

### Painel
- Catálogo de plataformas editável pelo ADM; capturas com print da oferta
  (`captures`) — foi assim que o bug do inDrive foi diagnosticado com os
  prints reais; releases de APK com hash publicado; backup global com TLS
  validado; mural e notificações por motorista.

## 5. Linha do tempo desta sessão

| Release | Entrega | Commit |
|---|---|---|
| 277/278 | Seis categorias, nota 0–100, travas, central de custos | `321a69e` e segs. |
| 279 | Pesos 25/20/20/15/10/10; embarque com Maps | `05576bb` |
| 280 | Rota atual→embarque→destino; overlay 300ms + retries | `51d3d17` |
| 281 | RápidoCar: distância não é endereço; endereços reais | `8118386` |
| 282 | Ícone do Maps também no destino | `6753f6c` |
| 283 | TOCADAS voltam com turno aberto (snapshot + painel) | `0b7061b` |
| 284 | Plataformas monitoradas persistem; manutenção no backup | `2454476` |
| 285 | Importa tocadas ao abrir o app (1x/turno) | `c4eca3e` |
| 286 | Auditoria de UI: design system, Atualizações, abas, previews | `0698f78` |
| 287 | Robô em cards separados por aba | `c230af1` |
| 288 | inDrive: km de busca lido pelo "~"; avaliação incompleta sem viagem | `1c632c0` |

## 6. Limitações e dívidas (declaradas)

1. **inDrive**: a plataforma não expõe a distância da viagem como texto
   (só no mapa renderizado). Ofertas ficam honestas: embarque conhecido,
   viagem não informada, nota ≤ Média.
2. `clientId` UUID por registro ainda não existe: reinstalação sem backup
   restaurado pode colidir `localId`s antigos.
3. Fila de fechamento pendente é uma chave por motivo, não uma outbox —
   vários turnos offline podem perder o pacote anterior.
4. Segundo plano com app fechado (WorkManager 15 min) ainda não implantado;
   o ciclo de 5 min exige app ativo.
5. App chama `/api/v1/admin/*` (overview, drivers, mural, capture-policy)
   que o painel ainda não implementa (ver `docs/API.md`).
6. Postgres/Supabase continua só backup; RLS e banco de aprendizado
   dedicado pendentes; hospedagem definitiva em aberto (local + túnel).
7. Screenshot tests automatizados (Roborazzi/Paparazzi) pendentes de
   decisão de CI/dependência; validação visual no emulador/aparelho físico
   das últimas mudanças ainda não executada.
8. `namespace com.example` diverge do `applicationId` (mantido por
   compatibilidade).

## 7. Próximos passos recomendados (ordem)

1. Validação visual no emulador/aparelho das 286–288 (Robô, Atualizações,
   inDrive) com prints antes/depois.
2. Roborazzi para screenshot tests contínuos.
3. `clientId` UUID + outbox de turnos (elimina risco de colisão e pacote
   perdido).
4. WorkManager de 15 min para backup com app fechado.
5. Implementar `/api/v1/admin/*` no painel para fechar as lacunas de
   contrato.
