# Evidências — release 271 / 2.8.20

## Build e testes

| Verificação | Resultado |
|---|---|
| `gradlew test` | Sucesso (67 testes JVM) |
| `gradlew :app:lintDebug` | Sucesso |
| `gradlew :app:assembleRelease` | Sucesso |
| `npm run lint` | Sucesso |
| `npm test` | 14/14 |
| `npm run build` | Sucesso (Vite) |
| `docker compose config` | Sucesso |
| Bateria no emulador | 23 verificações; sem FATAL/ANR |

Log bruto: `docs/evidence/2026-12-06/testes.txt`.

## APK

- Versão: **271 / 2.8.20**
- Tamanho: **19.067.070 bytes**
- SHA-256: `8978b306c8fa8f2e0d4cc68633d7d5732d775b2e74668ed0737703738c4380db`
- Endpoint: `http://127.0.0.1:3100/api/v1/app/latest`
- Download: `http://127.0.0.1:3100/api/v1/app/latest.apk`

## Rota local

- `docker compose config` validou o serviço `geocoder` (Nominatim 5.3) e o
  `rotas` (OSRM).
- O daemon do Docker está parado neste ambiente (`com.docker.service` desabilitado),
  então o import do Nominatim **não foi executado** nesta máquina.
- Quando o Docker estiver ativo:

```powershell
cd painel/geo
docker compose up -d geocoder rotas
```

- O primeiro start baixa ~162 MB do Geofabrik e importa; depois usa o volume.
- Painel: `GEO_PREFER_LOCAL=1`, `GEO_NOMINATIM_URL=http://localhost:8080`,
  `GEO_OSRM_URL=http://localhost:5000`.

## Prints

- **App:** bateria completa no emulador `rn_test_2` (Android 15/API 35).
  Veja `docs/evidence/2026-12-06/app/README.md` e a galeria
  `docs/evidence/2026-12-06/app/index.html`.
  - Licença, cadastro, permissões, Home, oferta simulada, overlay real,
    toggle de R$/km, notificações, Métricas, Financeiro, Radar e reinício.
- **Painel:** aberto em **Config do App & OTA**, mostrando a release 271 e o
  histórico. A captura foi exibida na conversa pelo navegador integrado.
- O endpoint `/api/v1/geo/health` respondeu:
  - OSRM: público (`router.project-osrm.org`)
  - Photon: público
  - Nominatim: público
  - `preferLocal`: `false` (Docker parado)

## O que foi validado por teste

- Notificação única da última oferta e limpeza da faixa antiga.
- Retorno ao Maps sem `removeFlags` (compatível com minSdk 24).
- Régua automática 90/70 e média de 7 dias.
- Lucro por referência (custo ÷ (1 - margem)).
- Silêncio de notificação atravessando a meia-noite.
- Cache de rota em memória e consulta de corridas recentes.
- Remoção do fluxo morto de engenharia reversa/engatilhado no app.
