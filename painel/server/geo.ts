import crypto from 'node:crypto';
import type { RodaDb } from './db.ts';

/**
 * Servico de mapas proprio (sem Google).
 *
 * Por padrao usa instancias publicas do OpenStreetMap (Nominatim para
 * enderecos e OSRM para rotas) com cache no SQLite. Para virar 100% proprio
 * basta apontar as variaveis de ambiente para a instancia self-hosted:
 *
 *   GEO_NOMINATIM_URL=https://geo.seudominio.com  (addok/Photon/Nominatim)
 *   GEO_OSRM_URL=https://rotas.seudominio.com     (OSRM/GraphHopper)
 *
 * Projetos simples para hospedar depois:
 *   - addok (Python/Redis, busca de enderecos leve)  https://github.com/addok/addok
 *   - GraphHopper (Java, rotas, 1-2 GB p/ Rondonia) https://github.com/graphhopper/graphhopper
 *   - OSRM (C++, rotas)                               https://github.com/Project-OSRM/osrm-backend
 *   - osm2pgsql + Nominatim (completo, mais pesado)    https://github.com/osm2pgsql-dev/osm2pgsql
 */

const NOMINATIM_URL = (process.env.GEO_NOMINATIM_URL || 'https://nominatim.openstreetmap.org').replace(/\/+$/, '');
const PHOTON_URL = (process.env.GEO_PHOTON_URL || 'https://photon.komoot.io').replace(/\/+$/, '');
const OSRM_URL = (process.env.GEO_OSRM_URL || 'https://router.project-osrm.org').replace(/\/+$/, '');
const USER_AGENT = 'RodaPro-RodaNorte/2.x';
const CACHE_TTL_MS = 30 * 24 * 3600 * 1000; // 30 dias

export interface GeoPlace {
  label: string;
  lat: number;
  lon: number;
  neighborhood?: string | null;
  city?: string | null;
  type?: string | null;
}

export interface GeoRoute {
  distanceKm: number;
  durationMin: number;
  geometry?: string | null;
}

function cacheGet(db: RodaDb, key: string): string | null {
  const row = db
    .prepare('SELECT payload, created_at FROM geo_cache WHERE query_key = ?')
    .get(key) as { payload: string; created_at: string } | undefined;
  if (!row) return null;
  const age = Date.now() - new Date(row.created_at).getTime();
  if (!Number.isFinite(age) || age > CACHE_TTL_MS) return null;
  return row.payload;
}

function cachePut(db: RodaDb, key: string, payload: string): void {
  db.prepare(
    `INSERT INTO geo_cache (query_key, payload, created_at) VALUES (?, ?, ?)
     ON CONFLICT(query_key) DO UPDATE SET payload = excluded.payload, created_at = excluded.created_at`
  ).run(key, payload, new Date().toISOString());
}

function keyOf(prefix: string, parts: Array<string | number>): string {
  return `${prefix}:${crypto.createHash('sha1').update(parts.join('|')).digest('hex')}`;
}

export interface GeoProviderFailure {
  provider: string;
  error: string;
}

export interface AddressSearchResult {
  places: GeoPlace[];
  failures: GeoProviderFailure[];
}

export class GeoProviderError extends Error {
  failures: GeoProviderFailure[];

  constructor(failures: GeoProviderFailure[]) {
    super('Todos os provedores de geocodificação falharam.');
    this.name = 'GeoProviderError';
    this.failures = failures;
  }
}

/** Busca de enderecos com vies para Rondonia (Ji-Parana). */
export async function searchAddress(
  db: RodaDb,
  query: string,
  limit = 5
): Promise<GeoPlace[]> {
  const result = await searchAddressDetailed(db, query, limit);
  return result.places;
}

/**
 * Igual a `searchAddress`, mas separa "nenhum resultado" de "provedor fora".
 * A rota /geo/plan precisa disso para não devolver 422 (endereço inválido)
 * quando o problema é indisponibilidade dos provedores.
 */
export async function searchAddressDetailed(
  db: RodaDb,
  query: string,
  limit = 5
): Promise<AddressSearchResult> {
  const q = query.trim();
  if (q.length < 3) return { places: [], failures: [] };
  const cacheKey = keyOf('search', [q, limit]);
  const cached = cacheGet(db, cacheKey);
  if (cached) {
    try {
      return { places: JSON.parse(cached) as GeoPlace[], failures: [] };
    } catch {
      /* cache corrompido: segue para a consulta */
    }
  }

  const failures: GeoProviderFailure[] = [];
  const attempt = async (
    provider: string,
    fn: () => Promise<GeoPlace[]>
  ): Promise<GeoPlace[]> => {
    try {
      return await fn();
    } catch (err) {
      failures.push({
        provider,
        error: err instanceof Error ? err.message : String(err),
      });
      return [];
    }
  };

  // GEO_PREFER_LOCAL=1 inverte a ordem: usa primeiro o Photon/Nominatim
  // configurado (instância própria, sem rate limit e com baixa latência).
  const preferLocal = process.env.GEO_PREFER_LOCAL === '1';

  if (preferLocal) {
    // So tenta Photon se ele foi configurado explicitamente. Sem isso, o
    // default seria o Photon publico, que anula o ganho do Nominatim local.
    if (process.env.GEO_PHOTON_URL) {
      const viaPhoton = await attempt('photon', () => searchWithPhoton(q, limit));
      if (viaPhoton.length > 0) {
        cachePut(db, cacheKey, JSON.stringify(viaPhoton));
        return { places: viaPhoton, failures };
      }
    }
    const viaNominatim = await attempt('nominatim', () => searchWithNominatim(q, limit));
    if (viaNominatim.length > 0) {
      cachePut(db, cacheKey, JSON.stringify(viaNominatim));
      return { places: viaNominatim, failures };
    }
  }

  const places = await attempt('arcgis', () => searchWithArcGis(q, limit));
  if (places.length > 0) {
    cachePut(db, cacheKey, JSON.stringify(places));
    return { places, failures };
  }
  const viaOverpass = await attempt('overpass', () => searchWithOverpass(q, limit));
  if (viaOverpass.length > 0) {
    cachePut(db, cacheKey, JSON.stringify(viaOverpass));
    return { places: viaOverpass, failures };
  }
  const fallback = await attempt('nominatim', () => searchWithNominatim(q, limit));
  if (fallback.length > 0) {
    cachePut(db, cacheKey, JSON.stringify(fallback));
  }
  return { places: fallback, failures };
}

async function searchWithPhoton(query: string, limit: number): Promise<GeoPlace[]> {
  const url = new URL(`${PHOTON_URL}/api/`);
  url.searchParams.set('q', query);
  url.searchParams.set('limit', String(limit));
  url.searchParams.set('lang', 'pt');
  // Bounding box de Rondonia: minLon,minLat,maxLon,maxLat
  url.searchParams.set('bbox', '-66.5,-15.5,-59.5,-7.5');

  const response = await fetch(url.toString(), {
    headers: { 'User-Agent': USER_AGENT, Accept: 'application/json' },
    signal: AbortSignal.timeout(9000),
  });
  if (!response.ok) throw new Error(`Photon respondeu HTTP ${response.status}`);

  const data = (await response.json()) as {
    features?: Array<{
      properties?: Record<string, string>;
      geometry?: { coordinates?: [number, number] };
    }>;
  };

  return (data.features || [])
    .map((feature) => {
      const props = feature.properties || {};
      const coords = feature.geometry?.coordinates || [0, 0];
      const street = [props.street, props.housenumber].filter(Boolean).join(', ');
      const label = [props.name, street].filter(Boolean).join(' - ') || props.name || query;
      return {
        label: [label, props.district, props.city, props.state]
          .filter(Boolean)
          .join(' - '),
        lat: Number(coords[1] || 0),
        lon: Number(coords[0] || 0),
        neighborhood: props.district || props.locality || null,
        city: props.city || null,
        type: props.osm_value || null,
      } as GeoPlace;
    })
    .filter((place) => place.lat !== 0 || place.lon !== 0);
}

async function searchWithNominatim(q: string, limit: number): Promise<GeoPlace[]> {
  const url = new URL(`${NOMINATIM_URL}/search`);
  url.searchParams.set('q', q);
  url.searchParams.set('format', 'jsonv2');
  url.searchParams.set('addressdetails', '1');
  url.searchParams.set('countrycodes', 'br');
  url.searchParams.set('limit', String(limit));
  // Caixa aproximada de Rondonia (sul da Amazonia ocidental).
  url.searchParams.set('viewbox', '-66.5,-7.5,-59.5,-15.5');
  url.searchParams.set('bounded', '0');

  const response = await fetch(url.toString(), {
    headers: { 'User-Agent': USER_AGENT, Accept: 'application/json' },
    signal: AbortSignal.timeout(9000),
  });
  if (!response.ok) throw new Error(`Geocoder respondeu HTTP ${response.status}`);

  const raw = (await response.json()) as Array<{
    display_name?: string;
    lat?: string;
    lon?: string;
    type?: string;
    address?: Record<string, string>;
  }>;

  const places: GeoPlace[] = raw.map((item) => ({
    label: String(item.display_name || q),
    lat: Number(item.lat || 0),
    lon: Number(item.lon || 0),
    neighborhood:
      item.address?.suburb ||
      item.address?.neighbourhood ||
      item.address?.city_district ||
      null,
    city: item.address?.city || item.address?.town || item.address?.municipality || null,
    type: item.type || null,
  }));

  return places;
}

/** Rota entre dois pontos (distancia/tempo totais). */
export async function routeBetween(
  db: RodaDb,
  fromLat: number,
  fromLon: number,
  toLat: number,
  toLon: number,
  osrmBaseUrl?: string
): Promise<GeoRoute | null> {
  if (![fromLat, fromLon, toLat, toLon].every((v) => Number.isFinite(v))) return null;
  const cacheKey = keyOf('route', [fromLat, fromLon, toLat, toLon]);
  const cached = cacheGet(db, cacheKey);
  if (cached) {
    try {
      return JSON.parse(cached) as GeoRoute;
    } catch {
      /* segue */
    }
  }

  const url = `${(osrmBaseUrl || OSRM_URL).replace(/\/+$/, '')}/route/v1/driving/${fromLon},${fromLat};${toLon},${toLat}?overview=false`;
  const response = await fetch(url, {
    headers: { 'User-Agent': USER_AGENT, Accept: 'application/json' },
    signal: AbortSignal.timeout(9000),
  });
  if (!response.ok) throw new Error(`Roteador respondeu HTTP ${response.status}`);

  const data = (await response.json()) as {
    routes?: Array<{ distance?: number; duration?: number }>;
  };
  const route = data.routes?.[0];
  if (!route) return null;

  const result: GeoRoute = {
    distanceKm: Math.round(((route.distance || 0) / 1000) * 100) / 100,
    durationMin: Math.round((route.duration || 0) / 60),
  };
  cachePut(db, cacheKey, JSON.stringify(result));
  return result;
}

function withCityBias(address: string, cityBias?: string): string {
  const clean = address.trim();
  const city = (cityBias || '').trim();
  if (!clean || !city) return clean;
  const cityName = city.split(',')[0]?.trim().toLowerCase();
  if (cityName && clean.toLowerCase().includes(cityName)) return clean;
  return `${clean}, ${city}`;
}

/**
 * Geocodifica origem/destino e calcula a rota em uma única chamada.
 * O app usa isto antes de tentar Nominatim/OSRM públicos: o painel guarda
 * cache no SQLite e pode apontar para um OSRM/geocoder local (sem delay).
 */
export async function routeAddresses(
  db: RodaDb,
  originAddress: string,
  destinationAddress: string,
  cityBias?: string,
  osrmBaseUrl?: string
): Promise<{
  origin: GeoPlace;
  destination: GeoPlace;
  route: GeoRoute;
} | null> {
  const originQuery = withCityBias(originAddress, cityBias);
  const destinationQuery = withCityBias(destinationAddress, cityBias);
  if (originQuery.length < 3 || destinationQuery.length < 3) return null;

  const [originResult, destinationResult] = await Promise.all([
    searchAddressDetailed(db, originQuery, 1),
    searchAddressDetailed(db, destinationQuery, 1),
  ]);
  const origin = originResult.places[0];
  const destination = destinationResult.places[0];
  if (!origin || !destination) {
    const failures = [...originResult.failures, ...destinationResult.failures];
    const missingSideHadOutage =
      (!origin && originResult.failures.length > 0) ||
      (!destination && destinationResult.failures.length > 0);
    if (missingSideHadOutage) throw new GeoProviderError(failures);
    return null;
  }

  // Sem catch: falha de HTTP do roteador é indisponibilidade (502), não
  // "rota não encontrada" (404).
  const route = await routeBetween(
    db,
    origin.lat,
    origin.lon,
    destination.lat,
    destination.lon,
    osrmBaseUrl
  );
  if (!route) return null;

  return { origin, destination, route };
}

// ---------------------------------------------------------------------------
// Robo engatilhado: decide se a proxima oferta cabe no trajeto atual.
// ---------------------------------------------------------------------------

export interface EnrouteParams {
  currentPickup: GeoPoint;
  currentDropoff: GeoPoint;
  newPickup: GeoPoint;
  maxDetourKm?: number;
  maxAfterDropoffKm?: number;
  maxBehindKm?: number;
}

export interface EnrouteDecision {
  allowed: boolean;
  reason: string;
  detourKm: number;
  distanceToDropoffKm: number;
  behind: boolean;
}

export interface GeoPoint {
  lat: number;
  lon: number;
}

export function haversineKm(a: GeoPoint, b: GeoPoint): number {
  const r = 6371;
  const dLat = ((b.lat - a.lat) * Math.PI) / 180;
  const dLon = ((b.lon - a.lon) * Math.PI) / 180;
  const lat1 = (a.lat * Math.PI) / 180;
  const lat2 = (b.lat * Math.PI) / 180;
  const h =
    Math.sin(dLat / 2) ** 2 + Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLon / 2) ** 2;
  return 2 * r * Math.asin(Math.sqrt(Math.min(1, Math.max(0, h))));
}

export function evaluateEnroute(params: EnrouteParams): EnrouteDecision {
  const maxDetourKm = params.maxDetourKm ?? 2;
  const maxAfterDropoffKm = params.maxAfterDropoffKm ?? 2;
  const maxBehindKm = params.maxBehindKm ?? 0.5;

  const { currentPickup, currentDropoff, newPickup } = params;
  const distanceToDropoff = haversineKm(newPickup, currentDropoff);

  // Projecao sobre o trajeto atual: <0 = atras do embarque (sentido contrario).
  const ax = currentDropoff.lon - currentPickup.lon;
  const ay = currentDropoff.lat - currentPickup.lat;
  const lengthSq = ax * ax + ay * ay;
  const projection =
    lengthSq > 0
      ? ((newPickup.lon - currentPickup.lon) * ax + (newPickup.lat - currentPickup.lat) * ay) /
        lengthSq
      : 0;
  const behind = projection < 0;

  if (behind) {
    const behindKm = haversineKm(currentPickup, newPickup);
    if (behindKm > maxBehindKm) {
      return {
        allowed: false,
        reason: `Embarque ${behindKm.toFixed(1)} km atras do trajeto atual (sentido contrario).`,
        detourKm: 0,
        distanceToDropoffKm: distanceToDropoff,
        behind,
      };
    }
  }

  if (distanceToDropoff <= maxAfterDropoffKm) {
    return {
      allowed: true,
      reason: `Embarque a ${distanceToDropoff.toFixed(1)} km do desembarque atual.`,
      detourKm: 0,
      distanceToDropoffKm: distanceToDropoff,
      behind,
    };
  }

  // Sem polilinha: desvio aproximado indo ate o novo embarque e voltando.
  const detour = distanceToDropoff;
  if (detour <= maxDetourKm) {
    return {
      allowed: true,
      reason: `Embarque a frente (desvio de ${detour.toFixed(1)} km).`,
      detourKm: detour,
      distanceToDropoffKm: distanceToDropoff,
      behind,
    };
  }

  return {
    allowed: false,
    reason: `Desvio de ${detour.toFixed(1)} km acima do limite (${maxDetourKm.toFixed(1)} km).`,
    detourKm: detour,
    distanceToDropoffKm: distanceToDropoff,
    behind,
  };
}

// ---------------------------------------------------------------------------
// Fallback de geocoding via Overpass (OSM). Photon/Nominatim publicos bloqueiam
// IPs de datacenter; o Overpass costuma responder e nao precisa de chave.
// ---------------------------------------------------------------------------

const OVERPASS_URL = (process.env.GEO_OVERPASS_URL || 'https://overpass-api.de/api/interpreter').trim();

function streetFromAddress(address: string): string {
  let text = address.split(',')[0] || address;
  text = text
    .replace(/^\s*(r\.|rua|av\.?|avenida|trav\.?|travessa|rod\.?|rodovia|al\.?|alameda)\s+/i, '')
    .replace(/\b\d{1,6}\b/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
  return text;
}

export async function searchWithOverpass(query: string, limit: number): Promise<GeoPlace[]> {
  const street = streetFromAddress(query);
  if (street.length < 3) return [];
  const safe = street.replace(/["\\]/g, ' ').trim();

  // BBox de Rondonia.
  const bbox = '-15.5,-66.5,-7.5,-59.5';
  const run = async (regex: string): Promise<GeoPlace[]> => {
    const ql = `[out:json][timeout:8];(way["name"~"${regex}",i](${bbox});node["name"~"${regex}",i](${bbox}););out center ${limit};`;
    const response = await fetch(OVERPASS_URL, {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded', 'User-Agent': USER_AGENT },
      body: `data=${encodeURIComponent(ql)}`,
      signal: AbortSignal.timeout(9000),
    });
    if (!response.ok) throw new Error(`Overpass respondeu HTTP ${response.status}`);
    const data = (await response.json()) as {
      elements?: Array<{
        lat?: number;
        lon?: number;
        center?: { lat?: number; lon?: number };
        tags?: Record<string, string>;
      }>;
    };
    return (data.elements || []).map((el) => {
      const lat = el.lat ?? el.center?.lat ?? 0;
      const lon = el.lon ?? el.center?.lon ?? 0;
      const tags = el.tags || {};
      const label = [tags.name, tags['addr:street'], tags['addr:suburb'], tags['addr:city']]
        .filter(Boolean)
        .join(' - ');
      return {
        label: label || tags.name || safe,
        lat,
        lon,
        neighborhood: tags['addr:suburb'] || null,
        city: tags['addr:city'] || null,
        type: tags.highway ? 'road' : tags.amenity || null,
      } as GeoPlace;
    }).filter((p) => p.lat !== 0 || p.lon !== 0);
  };

  const exact = await run(`^${safe}$`).catch(() => [] as GeoPlace[]);
  if (exact.length > 0) return exact;
  return run(safe).catch(() => [] as GeoPlace[]);
}

// ---------------------------------------------------------------------------
// Geocoder ArcGIS World (Esri) sem chave para uso leve. Responde de datacenter
// (Photon/Nominatim publicos bloqueiam IPs de datacenter). Usado como provedor principal
// e mantido atras de variavel para trocar por instancia propria depois.
// ---------------------------------------------------------------------------

const ARCGIS_GEOCODE_URL =
  process.env.GEO_ARCGIS_URL ||
  'https://geocode.arcgis.com/arcgis/rest/services/World/GeocodeServer/findAddressCandidates';

export async function searchWithArcGis(query: string, limit: number): Promise<GeoPlace[]> {
  const url = new URL(ARCGIS_GEOCODE_URL);
  url.searchParams.set('f', 'json');
  url.searchParams.set('SingleLine', query);
  url.searchParams.set('maxLocations', String(limit));
  url.searchParams.set('outFields', 'Addr_type,Match_addr,City,Region,Subregion');
  // Vi�s para Rondonia.
  url.searchParams.set('searchExtent', '-66.5,-15.5,-59.5,-7.5');
  url.searchParams.set('location', '-61.95,-10.88');

  const response = await fetch(url.toString(), {
    headers: { 'User-Agent': USER_AGENT, Accept: 'application/json' },
    signal: AbortSignal.timeout(8000),
  });
  if (!response.ok) throw new Error(`ArcGIS respondeu HTTP ${response.status}`);

  const data = (await response.json()) as {
    candidates?: Array<{
      address?: string;
      location?: { x?: number; y?: number };
      attributes?: Record<string, string>;
    }>;
  };

  return (data.candidates || [])
    .map((candidate) => {
      const attrs = candidate.attributes || {};
      return {
        label: candidate.address || attrs.Match_addr || query,
        lat: Number(candidate.location?.y || 0),
        lon: Number(candidate.location?.x || 0),
        neighborhood: attrs.Subregion || attrs.District || null,
        city: attrs.City || null,
        type: attrs.Addr_type || null,
      } as GeoPlace;
    })
    .filter((place) => place.lat !== 0 || place.lon !== 0);
}

