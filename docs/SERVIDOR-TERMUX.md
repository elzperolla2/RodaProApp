# Servidor Termux (J5 Pro) e fluxo GitHub → deploy

Atualizado em 2026-12-27.

## Fluxo combinado

1. O código mora no GitHub (`elzperolla2/RodaProApp`) e na pasta de trabalho
   `RODANORTE` do Muse, que é um clone desse repositório.
2. Edições e commits acontecem aqui/GitHub.
3. O deploy sobe para o servidor no celular (Samsung J5 Pro, Termux,
   painel em `~/painel`, Node 24, porta 3100, health `/api/v1/health`).
   O celular só roda o serviço; não é a fonte do código.

## Sincronização de 2026-12-27

O painel que rodava no servidor era mais novo que o do GitHub
(servidor 27/12, GitHub 13/12, release do app 365/2.9.74).
Foram trazidos do servidor para o repositório, preservando o frontend
`painel/src/` e o `package.json` de desenvolvimento:

- `painel/server.ts`, `painel/server/*` (inclui `v4Routes.ts`,
  `telemetryStore.ts`, `robotPolicy.ts`, `aiService.ts`, `calibration.ts`,
  `platformCatalog.ts`, `platformCandidates.ts`, `rideAnomalyDetector.ts`,
  `systemConfig.ts`) e `painel/shared/adaptive.ts`.
- Não vieram: `.env`, banco `data/rodapro.db`, `node_modules`, logs.
- `painel/dist/` continua fora do Git (artefato de build). Atenção: o
  `dist/` que roda no celular pode ser mais novo que o `painel/src/` do
  GitHub; antes de um deploy que reconstrua o frontend, conferir se o
  `src/` acompanha o `dist/` atual.
- A release OTA publicada no painel em 2026-12-27 era a **441 / 3.7.16**,
  bem à frente do `versionCode 365` do código Android no GitHub. Não
  publicar APK compilado desse código como atualização dos motoristas sem
  antes sincronizar o código do app e a chave de assinatura.

## Conexão rápida (Muse)

```bash
./servidor/conectar.sh status   # health + processo + disco
./servidor/conectar.sh logs     # log do painel
./servidor/conectar.sh shell    # SSH no Termux
./servidor/conectar.sh pull     # snapshot do servidor em painel-servidor/
./servidor/conectar.sh deploy   # backup + envia runtime + reinicia + health
```

O deploy envia só o runtime (`server.ts`, `server/`, `shared/`, `dist/`),
sem tocar em `.env`, `data/`, `node_modules` nem no `package.json`
mínimo do celular. O caminho padrão é permanente via **Tailscale**
(rede privada do Eliezer, J5 Pro pelo nome na tailnet, SSH na porta
8022) — sem túnel temporário. Fallback, se o Tailscale cair:
`RODANORTE_SSH_VIA=pinggy` com host/porta do túnel Pinggy em
`servidor/.env.local` (fora do Git).
