# Mapa proprio (rotas) — Rondonia

Servico de rotas baseado em OpenStreetMap + OSRM, sem Google. Serve para o
"robo engatilhado" calcular se a proxima corrida esta no caminho.

## Onde rodar

| Opcao | RAM | Custo aprox. | Observacao |
|---|---|---|---|
| **Seu PC (Docker) + Cloudflare Tunnel** | 2 GB | **R$ 0** (sem cartao) | melhor para teste; PC precisa ficar ligado |
| **Cloud Run** (southamerica-east1) | 2 GiB | US$ 10–15/mes com 1 instancia aquecida | cota gratis existe, mas exige **Blaze** (cartao) |
| VPS 2 GB (Hetzner/Contabo) | 2 GB | US$ 10–15/mes | mais simples de operar |

Firebase **Spark (gratis)** nao roda OSRM: Hosting so serve arquivos estaticos,
e Cloud Functions/Cloud Run exigem o plano **Blaze** (mesmo pagando R$ 0 dentro
da cota, precisa cadastrar cartao). Para teste sem cartao, use o PC + tunel.

## Rodar no seu PC (gratis, sem cartao)

```bash
cd geo
docker compose up -d --build
docker compose logs -f tunel     # copie a URL https://xxxx.trycloudflare.com
```

Teste local: `http://localhost:5000/route/v1/driving/-61.95,-10.88;-61.93,-10.87`

No painel, aponte:

```
GEO_OSRM_URL=https://xxxx.trycloudflare.com
```

O link do quick tunnel muda a cada reinicio do container; para URL fixa, crie um
tunel nomeado no Cloudflare (tambem gratis) com seu dominio.


## Subir no Cloud Run

```bash
gcloud auth login
gcloud config set project SEU_PROJETO
gcloud services enable run.googleapis.com cloudbuild.googleapis.com

# 1) build da imagem (baixa o extrato e monta o grafo no build)
gcloud builds submit --tag gcr.io/SEU_PROJETO/rota-ro ./geo

# 2) deploy em Sao Paulo
gcloud run deploy rota-ro \
  --image gcr.io/SEU_PROJETO/rota-ro \
  --region southamerica-east1 \
  --memory 2Gi --cpu 1 \
  --min-instances 1 \
  --port 5000 \
  --allow-unauthenticated
```

Teste:

```bash
curl "https://rota-ro-xxxxx-rj.a.run.app/route/v1/driving/-61.95,-10.88;-61.93,-10.87?overview=false"
```

## Ligar no painel

No painel, configure:

```
GEO_OSRM_URL=https://rota-ro-xxxxx-rj.a.run.app
```

O painel ja expoe `GET /api/v1/geo/route?fromLat&fromLon&toLat&toLon` e
`POST /api/v1/geo/address-route` (endereco -> coordenada -> rota) com cache no
SQLite. O app usa o endpoint por endereco primeiro e cai nas APIs publicas se o
painel nao responder em 2 s.

## Enderecos (geocoding)

O jeito pratico para Ji-Parana/Rondonia e o **Nominatim local** com o extrato
Norte do Brasil. O `docker-compose.yml` ja sobe esse servico:

```bash
docker compose up -d geocoder
```

O primeiro start baixa ~162 MB do Geofabrik e importa; os proximos usam o
volume `./data/nominatim`. O import pode levar alguns minutos e consumir ~2 GB
de RAM.

No painel:

```
GEO_NOMINATIM_URL=http://localhost:8080
GEO_OSRM_URL=http://localhost:5000
GEO_PREFER_LOCAL=1
```

Photon e uma alternativa, mas o dump publico menor e o do planeta (63 GB
comprimido); nao existe dump pronto so do Brasil/Rondonia. Se voce montar um
Photon proprio, configure `GEO_PHOTON_URL=http://localhost:2322`; com
`GEO_PREFER_LOCAL=1` o painel tenta Photon e depois Nominatim.

Com `GEO_PREFER_LOCAL=1`, o painel usa o geocoder local antes do ArcGIS/Overpass.
Para latencia minima, rode o geocoder na mesma maquina do painel.

## Ajuste do recorte

O bbox do `Dockerfile` cobre Rondonia inteira:

```
-66.5,-15.5,-59.5,-7.5   (minLon,minLat,maxLon,maxLat)
```

Para so Ji-Parana, use algo como `-62.05,-11.00,-61.80,-10.75` (grafo menor,
mais rapido ainda).
