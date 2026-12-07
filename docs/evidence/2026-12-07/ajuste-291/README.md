# Card transparente, inDrive completo, ofuscação — APK 291 / 2.9.5

## 1. Motivo no card flutuante

O card **Premium Animado** (o estilo usado pelo motorista) e o Completo
agora mostram a frase da trava logo abaixo do cabeçalho:

```
♛ Alta Rentabilidade        [R$ 8,70 …]
MÉDIA: lucro abaixo do mínimo por corrida.   ← NOVO
◯ 88/100   R$ 8,70   Lucro: +R$ 6,97 …
```

Fim do "88 laranja sem explicação": a frase vem do
`buildClassificationReason` (lucro mínimo, faixa de R$/km, embarque,
bairro, dados incompletos), truncada em 2 linhas.

## 2. Viagem estimada por rota (inDrive e afins)

Fluxo P0-preservado: o card sai primeiro com o essencial; se a oferta tem
endereços mas **viagem 0**, o serviço calcula embarque→destino via
`FreeRouteCalculatorService` (painel/OSRM → Nominatim/Photon) **em
segundo plano** e:

1. atualiza a corrida tocada (`updateRideTripDistance`, nota "viagem
   estimada por rota (provedor)");
2. reavalia SEM gravar (`evaluateOfferForCard`) e **reexibe o card** com a
   nota completa (marcada ESTIMADA — nunca como dado real);
3. só reexibe se a oferta ainda for recente (<10 s).

Nenhuma chamada de rede no caminho crítico — o card nunca espera.

## 3. Bairros: fim do lixo

- `isPlausibleNeighborhoodName` filtra fragmentos de endereço na extração
  automática: parênteses, "Destino/Embarque/Bairro/CEP" no início, só
  números/símbolos, siglas ("RO", "Ji-Paraná" puro), vírgulas.
- `cleanupNeighborhoodJunk` roda uma vez no arranque e apaga os
  DESCONHECIDO que entraram antes do filtro ("RO)", "Destino R.
  Garibaldi", "Bairro Centro"); **bairro classificado nunca é apagado**.

## 4. Ofuscação + trava anti reempacotamento

- **R8/minify ligado no release** (`isMinifyEnabled = true`) com regras
  de keep para o Moshi por reflexão (AccountSnapshot, entidades, config do
  robô) — DTOs de rede já usam codegen.
  - APK: **19.050.682 → 5.992.532 bytes (−69%)**.
  - `mapping.txt` gerado para retrace de crash.
- **`ReleaseSignatureGate`**: confere o SHA-256 do certificado
  (`62:98:93:E2:…:43:A9`). APK reempacotado (decompilado e reassinado)
  perde o **aceite automático** — o robô se recusa a tocar em "Aceitar";
  o app do motorista legítimo continua funcionando (não trava, não bricka).
  - Conferido: o certificado do APK assinado bate com o hash embutido
    (`apksigner verify --print-certs`).

## 5. Testes e verificação

- **104 testes JVM, 0 falhas**; `lint`, `assembleDebug`, `assembleRelease`
  verdes.
- Release ofuscado compilou com as regras; assinatura verificada contra a
  trava.

## 6. Sincronização — revisão para "subir para servidor"

Pronto hoje: backup por motorista (snapshot 8 MB + fechamento de turno),
recuperação por tabelas canônicas, tocadas do turno aberto voltam, fila de
prints persistente, heartbeat 1 min, sync 5 min, decisões 100% offline,
isolamento por `driver_id` do token (RBAC), rate limit, tokens Ed25519,
TLS validado. **Multiusuário já funciona** (duas contas convivem no mesmo
painel hoje: `eliezer` e `teste.emulador`).

Faltam para produção multiusuário:
1. `clientId` UUID (colisão de `localId` em reinstalação sem restore);
2. outbox multi-turno (vários turnos offline);
3. WorkManager 15 min (app fechado);
4. implementar ou remover `/api/v1/admin/*`;
5. segredos fora do `.env` (secret manager);
6. se a escala crescer: Postgres (schema já pronto em `painel/db/`) —
   SQLite + WAL suporta dezenas de motoristas no começo.

## 7. Hospedagem barata (pesquisa 07/12/2026)

O servidor é "só banco + API leve" (tudo pesado roda no app):

| Opção | Preço | Observação |
|---|---|---|
| **Oracle Cloud Always Free** (ARM) | **R$ 0** | Reduzido em jun/2026 para 2 OCPU/12 GB — ainda sobra muito para o painel; exige cartão e conta cuidadosa |
| **Locaweb VPS 1 GB** | **R$ 15,90/mês** (24 meses; renova R$ 23,92) | Entrada mais barata paga, suporte BR |
| **Hostinger KVM** | ~R$ 29-30/mês promo | 4 GB NVMe, renova ~R$ 78 — cuidado com renovação |
| KingHost 4 GB | R$ 32,90 (renova R$ 63,92) | — |

**Recomendação de custo mínimo**: começar **Oracle Free** (R$ 0) ou
**Locaweb 1 GB** (R$ 15,90) + **Cloudflare Tunnel** (grátis, já usado) —
o painel cabe em 1 GB tranquilamente (Node + SQLite + túnel). Latência não
importa: decisões são offline, o servidor é backup/telemetria.

## 8. Release

- **291 / 2.9.5**
- `RodaNorte-291.apk` — 5.992.532 bytes (ofuscado)
- SHA-256: `2c8b22315946417b54467949bbfd2e257feef8da1a796b0d4543ce708778f672`
- Publicada no painel em 07/12/2026.
