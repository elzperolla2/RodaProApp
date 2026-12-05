# Servico de rotas proprio (OSRM) para Rondonia
#
# Gera um grafo apenas da area de Rondonia (recorte do extrato Norte do Brasil)
# e serve via OSRM MLD. Roda em Cloud Run (2 GiB) ou em qualquer VPS 2 GB.
#
# Build local:
#   docker build -t rota-ro .
#   docker run -p 5000:5000 rota-ro
#
# Cloud Run (Sao Paulo):
#   gcloud builds submit --tag gcr.io/SEU_PROJETO/rota-ro .
#   gcloud run deploy rota-ro --image gcr.io/SEU_PROJETO/rota-ro \
#     --region southamerica-east1 --memory 2Gi --cpu 1 \
#     --min-instances 1 --port 5000 --allow-unauthenticated
#
# Depois no painel (Render) aponte:
#   GEO_OSRM_URL=https://rota-ro-xxxxx-rj.a.run.app

FROM debian:bookworm-slim AS builder
RUN apt-get update && apt-get install -y --no-install-recommends curl ca-certificates osmium-tool \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /data
# Extrato "Norte" do Brasil (~500 MB) recortado para Rondonia (~80-120 MB).
RUN curl -L --retry 3 -o norte.osm.pbf \
      https://download.geofabrik.de/south-america/brazil/norte-latest.osm.pbf \
 && osmium extract -b -66.5,-15.5,-59.5,-7.5 norte.osm.pbf -o ro.osm.pbf --overwrite \
 && rm -f norte.osm.pbf

FROM osrm/osrm-backend:latest
WORKDIR /data
COPY --from=builder /data/ro.osm.pbf /data/ro.osm.pbf
RUN osrm-extract -p /opt/car.lua /data/ro.osm.pbf \
 && osrm-partition /data/ro.osrm \
 && osrm-customize /data/ro.osrm \
 && rm -f /data/ro.osm.pbf

EXPOSE 5000
CMD ["osrm-routed", "--algorithm", "mld", "--max-table-size", "1000", "--port", "5000", "/data/ro.osrm"]
