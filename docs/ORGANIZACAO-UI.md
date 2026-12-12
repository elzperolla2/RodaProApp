# Organização da UI — RodaNorte 275

Este documento é o mapa da reorganização iniciada no APK 275 (2.8.24). O objetivo
é ter uma fonte única para cada tipo de configuração e uma navegação previsível.

## 1. Design System

| Token | Valor |
|---|---|
| Fundo principal | `#0B1021` (`MidnightBg`) |
| Surface/Card | `#131A2E` (`CardNavy`), borda `#1E293B` (`BorderNavy`), raio 16 dp |
| Input/Inner surface | `#0B1021` (`InputSurfaceNavy`), raio 12 dp |
| Primária | `#F5B800` (`RodaYellow`) com conteúdo `#0B1021` |
| Sucesso | `#10B981` (`ProfitGreen`) |
| Alerta | `#F59E0B` (`AlertAmber`) |
| Perigo | `#EF4444` (`AlertRed`) |

- Switches, sliders, abas e botões principais usam amarelo; o acento secundário
  virou azul (`RodaPurple` foi remapeado para `#3B82F6`, sem lilás).
- Botões usam `maxLines = 1` e `softWrap = false` para não quebrar rótulos.
- Telas secundárias (Configurações e sub-telas) escondem a barra inferior; a
  navegação principal continua em Início, Métricas, Corridas, Financeiro e Radar.

## 2. Início

- Cabeçalho: emblema das torres, saudação, cidade + temperatura e **somente**
  dois botões circulares de 44 dp: notificações e configurações.
- O menu em grade (“Central do Motorista”) e seu bottom sheet foram removidos.
- Corpo, nesta ordem:
  1. **Cockpit de Hoje**: bruto em destaque, líquido real, grade 2×3 compacta
     (corridas, km, ritmo, R$/km, R$/h, tempo ativo) e barra da meta com edição.
  2. **Turno & Odômetro**: badge de status, “Abrir Turno”, Pausar/Retomar,
     Encerrar (também com o turno pausado) e histórico.
  3. Atalhos iguais: **+ Gasto**, **Corridas** e **Métricas**.

## 3. Configurações (hub)

A tela principal é apenas navegação, sem formulários soltos:

### Operação & Semáforo

| Item | Subtítulo |
|---|---|
| Overlay & Semáforo | modelo • opacidade • tempo |
| Robô & Filtros de Corrida | quantidade de plataformas • regras e bloqueios |
| Bairros & Zonas | quantidade de bairros mapeados |

### Custos & Metas

| Item | Subtítulo |
|---|---|
| Custos e Avaliação de Corridas | variável R$/km • mínimo R$/km • ideal R$/km |
| Metas & Ritmo | meta/dia • dias ativos • diluição |

### Sistema

| Item | Subtítulo |
|---|---|
| Permissões do Aparelho | status/badge OK quando tudo ativo |
| Licença & Conexão | servidor • chave |

## 4. Sub-telas

### Overlay & Semáforo
- Modelos, opacidade, tamanho, tempo, posição e offsets.
- Dados do card, vibração, silêncio e modo de lucro.
- Rodapé: **Preview** + **Testar Overlay**.

### Robô & Filtros de Corrida
- **Topo**: estado do leitor em segundo plano, contadores do dia e os dois
  interruptores globais (Robô de Aceite Automático e Bolha Flutuante).
- **Plataformas**: logo + nome amigável + seletor MANUAL/AUTO. Sem package names.
- **Regras**: um cartão por robô (Curtas/Longas) com interruptor de ativação;
  tocar no cartão abre o ajuste das metas daquele robô, cada uma com slider e
  valor em destaque — R$/km, lucro/h, embarque máximo (km e min), lucro mínimo
  por corrida e nota mínima do passageiro. Bloco único de segurança (bairro RUIM, bairro não mapeado, dados
  completos), classificação mínima e regras por plataforma. A barra **Salvar
  Configurações** só fica clicável com alterações pendentes. As faixas
  financeiras continuam na central de Custos e Avaliação.
- **Log**: eventos recentes com código traduzido, ocorrências idênticas
  consecutivas agrupadas (×N) e detalhe técnico ao tocar.

### Custos e Avaliação de Corridas
- Resumo fixo do **custo real estimado por km**: combustível, manutenção,
  pneus/desgaste/depreciação, outros variáveis e custo fixo rateado por hora.
- Três abas: **Custos**, **Critérios** e **Preferências**.
- Custos: gasolina/energia, consumo, manutenção/km, pneus e desgaste/km, outros
  variáveis, fixos mensais, dias/mês, horas/dia e dados do veículo.
- Critérios: faixas de valor bruto por km (mínimo, bom e ideal), ganho mínimo
  por hora, lucro mínimo por corrida, tempo/distância máxima de embarque,
  margem desejada, valor mínimo da oferta e taxa da plataforma.
- Preferências: toggles de custos, trava de embarque, exibição do lucro, prévia
  de classificação e restauração de padrões.
- Rodapé único: **Salvar Alterações**.
- É a fonte única dos critérios e custos; Robô > Regras só bloqueia bairros.

### Metas & Ritmo
- Meta diária, meta mensal e diluição automática.
- Dias trabalhados/mês são exibidos como leitura; a edição fica em Custos e
  Avaliação de Corridas para não duplicar a configuração.
- Resumo com meta mensal, dias ativos e base de saída.
- Rodapé único: **Salvar Metas & Ritmo**.

### Bairros & Zonas
- Busca, filtros Bom/Médio/Ruim e classificação por bairro.

### Permissões do Aparelho
- Acessibilidade, sobreposição, localização, bateria e notificações, com badge
  verde quando o conjunto crítico está completo.

### Licença & Conexão
- Titular, validade, dispositivo, status do servidor e chave ativa.

## 5. Fonte única por assunto

| Assunto | Onde fica |
|---|---|
| Custo do veículo, consumo, custos fixos e dias/horas | Custos e Avaliação de Corridas |
| Pisos, faixas, critério, margem e limites de embarque | Custos e Avaliação de Corridas |
| Metas do perfil do robô (R$/km, lucro/h, embarque, lucro/corrida, nota do passageiro) e regras por plataforma | Robô & Filtros > Regras |
| Bloqueio de bairros RUIM | Robô & Filtros > Regras |
| Meta diária/mensal e diluição | Metas & Ritmo |
| Aparência, posição e dados do overlay | Overlay & Semáforo |
| Classificação de bairros | Bairros & Zonas |
| Permissões e licença | Sistema |

## 6. Pendências desta rodada

- O botão “Salvar Configurações” do Robô fica no fim da aba Regras, sem rodapé
  fixo, e grava o perfil selecionado em `config.robots` além das regras por
  plataforma. O rodapé fixo em todas as abas segue como próximo passo.
- A tela de Custos precisa de dados reais do perfil para exibir modelo,
  consumo e custo no card de resumo.
- A avaliação de ofertas está documentada em `docs/AVALIACAO-CORRIDAS.md`.
- Textos secundários usam cinza-azulado neutro (`#CBD5E1` e `#94A3B8`); não
  restam tons de roxo/lilás nos controles.
