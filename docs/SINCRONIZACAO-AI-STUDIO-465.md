# Sincronização AI Studio — DEV 465

Data: 2026-12-30. Versão DEV: `465 / 3.7.41-dev`.

## Origem e método

- Checkpoint do Google AI Studio: 2026-12-30 14:38.
- Comparação incremental com o ZIP sincronizado na DEV 464; somente o delta
  posterior às 11:24 foi mesclado no projeto real.
- Visual e comportamento do AI Studio preservados. Foram mantidas a estrutura
  real (`app/app` + `painel`), flavors DEV/prod, `applicationId`, assinatura
  DEV, canais OTA, API/servidor reais e backend/painel locais.
- Artefatos internos do AI Studio, cache, build, `.git`, keystores e segredos
  não entraram no repositório.

## Mudanças sincronizadas

- Zonas de bloqueio desenhadas no mapa (quadrado, hexágono e livre), com
  bloqueio de embarque, desembarque ou ambos.
- Bairro não cadastrado/ruim deixou de travar ou penalizar o robô; a trava
  geográfica passa a ser a zona desenhada pelo motorista.
- Geocoding Google opcional, com fallback para Geocoder Android e
  OpenStreetMap/Photon quando não há chave real configurada.
- Room 7 → 8 com migração aditiva da tabela `map_zones`, preservando dados.
- Dedupe/coalescência de ofertas repetidas e enriquecimento de rota em segundo
  plano, sem redisparar aceite automático.
- Ajustes de Corridas, Robô, Ajustes, Financeiro/calendário, perfil, clima e
  navegação vindos do checkpoint.

## Limites conhecidos

- Não há fallback específico por CEP no código sincronizado; o CEP apenas
  acompanha o texto do endereço na busca.
- A checagem de zona é fail-open: sem coordenada resolvida no prazo, a oferta
  não é bloqueada pela zona.
- Regras antigas de bairro RUIM ficam inertes até o motorista desenhar zonas.
- `GOOGLE_MAPS_API_KEY` é opcional e não deve ser versionada com valor real.
- A publicação desta sincronização é no canal DEV via OTA. A final/prod só
  pode subir com a assinatura original dos motoristas e autorização expressa.
