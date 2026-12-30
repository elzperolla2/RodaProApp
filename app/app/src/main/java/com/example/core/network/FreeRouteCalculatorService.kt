package com.example.core.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionSpec
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.asin
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
    val resolvedLabel: String
)

data class DetectedDriverLocation(
    val streetAddress: String,
    val neighborhood: String,
    val city: String,
    val stateCode: String,
    val cityStateLabel: String,
    val latitude: Double,
    val longitude: Double
) {
    val bestOriginInput: String
        get() = listOf(streetAddress, neighborhood)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(", ")
            .ifBlank { cityStateLabel }
}

sealed class RouteCalculationResult {
    data class Success(
        val originLabel: String,
        val destinationLabel: String,
        val distanceKm: Double,
        val durationMinutes: Int,
        val providerLabel: String
    ) : RouteCalculationResult()

    data class Error(val message: String) : RouteCalculationResult()
}

@JsonClass(generateAdapter = true)
internal data class NominatimPlaceDto(
    @Json(name = "lat") val lat: String,
    @Json(name = "lon") val lon: String,
    @Json(name = "display_name") val displayName: String? = null
)

@JsonClass(generateAdapter = true)
internal data class NominatimAddressDto(
    @Json(name = "road") val road: String? = null,
    @Json(name = "pedestrian") val pedestrian: String? = null,
    @Json(name = "house_number") val houseNumber: String? = null,
    @Json(name = "suburb") val suburb: String? = null,
    @Json(name = "neighbourhood") val neighbourhood: String? = null,
    @Json(name = "city_district") val cityDistrict: String? = null,
    @Json(name = "city") val city: String? = null,
    @Json(name = "town") val town: String? = null,
    @Json(name = "municipality") val municipality: String? = null,
    @Json(name = "village") val village: String? = null,
    @Json(name = "state") val state: String? = null,
    @Json(name = "ISO3166-2-lvl4") val isoState: String? = null
)

@JsonClass(generateAdapter = true)
internal data class NominatimReverseDto(
    @Json(name = "lat") val lat: String? = null,
    @Json(name = "lon") val lon: String? = null,
    @Json(name = "display_name") val displayName: String? = null,
    @Json(name = "address") val address: NominatimAddressDto? = null
)

@JsonClass(generateAdapter = true)
internal data class PhotonGeometryDto(
    @Json(name = "coordinates") val coordinates: List<Double> = emptyList()
)

@JsonClass(generateAdapter = true)
internal data class PhotonPropertiesDto(
    @Json(name = "name") val name: String? = null,
    @Json(name = "street") val street: String? = null,
    @Json(name = "housenumber") val houseNumber: String? = null,
    @Json(name = "district") val district: String? = null,
    @Json(name = "locality") val locality: String? = null,
    @Json(name = "city") val city: String? = null,
    @Json(name = "county") val county: String? = null,
    @Json(name = "state") val state: String? = null
)

@JsonClass(generateAdapter = true)
internal data class PhotonFeatureDto(
    @Json(name = "geometry") val geometry: PhotonGeometryDto? = null,
    @Json(name = "properties") val properties: PhotonPropertiesDto? = null
)

@JsonClass(generateAdapter = true)
internal data class PhotonResponseDto(
    @Json(name = "features") val features: List<PhotonFeatureDto> = emptyList()
)

@JsonClass(generateAdapter = true)
internal data class OsrmRouteItemDto(
    @Json(name = "distance") val distanceMeters: Double = 0.0,
    @Json(name = "duration") val durationSeconds: Double = 0.0
)

@JsonClass(generateAdapter = true)
internal data class OsrmRouteResponseDto(
    @Json(name = "code") val code: String? = null,
    @Json(name = "routes") val routes: List<OsrmRouteItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
internal data class PanelRoutePlaceDto(
    @Json(name = "label") val label: String? = null
)

@JsonClass(generateAdapter = true)
internal data class PanelRouteInfoDto(
    @Json(name = "distanceKm") val distanceKm: Double = 0.0,
    @Json(name = "durationMin") val durationMin: Int = 0
)

@JsonClass(generateAdapter = true)
internal data class PanelAddressRouteResponseDto(
    @Json(name = "origin") val origin: PanelRoutePlaceDto? = null,
    @Json(name = "destination") val destination: PanelRoutePlaceDto? = null,
    @Json(name = "route") val route: PanelRouteInfoDto? = null,
    @Json(name = "provider") val provider: String? = null
)

@JsonClass(generateAdapter = true)
internal data class PanelAddressRouteRequestDto(
    @Json(name = "origin") val origin: String,
    @Json(name = "destination") val destination: String,
    @Json(name = "cityBias") val cityBias: String
)

/**
 * Serviço 100% gratuito (sem chave de API) para:
 *  - Geocodificação reversa via GPS (detecta rua, bairro e cidade/UF do motorista)
 *  - Foco regional por bounding box (viewbox ~45 km) ideal para cidades do interior
 *  - Geocodificação Endereço A -> Endereço B: Nominatim + Photon/Komoot (fallback)
 *  - Roteamento viário real: OSRM Project + OSM.de OSRM (fallback) + estimativa urbana
 */
class FreeRouteCalculatorService(
    /**
     * URL HTTPS do painel. Quando existe, a rota por endereço tenta primeiro
     * /api/v1/geo/address-route, que usa cache no SQLite e OSRM próprio.
     */
    private val panelBaseUrlProvider: suspend () -> String? = { null },
    private val appContext: android.content.Context? = null
) {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.COMPATIBLE_TLS))
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val panelOkHttp: OkHttpClient = okHttp.newBuilder()
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(2, TimeUnit.SECONDS)
        .callTimeout(2, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val cityCenterCache = ConcurrentHashMap<String, GeoPoint>()
    private val routeCache = ConcurrentHashMap<String, RouteCalculationResult.Success>()

    suspend fun reverseGeocode(
        latitude: Double,
        longitude: Double
    ): DetectedDriverLocation? = withContext(Dispatchers.IO) {
        // 1) Nominatim reverse (excelente cobertura de cidades e bairros no Brasil)
        queryNominatimReverse(latitude, longitude)?.let { return@withContext it }
        // 2) Fallback Photon reverse
        queryPhotonReverse(latitude, longitude)
    }

    suspend fun resolveCityCenter(cityQuery: String): GeoPoint? = withContext(Dispatchers.IO) {
        val clean = cityQuery.trim()
        if (clean.length < 2) return@withContext null
        val cacheKey = clean.lowercase()
        cityCenterCache[cacheKey]?.let { return@withContext it }

        val query = if (Regex("(,|\\s-)\\s*(brasil|brazil)(\\b|$)", RegexOption.IGNORE_CASE).containsMatchIn(clean)) {
            clean
        } else {
            "${clean.replace(" - ", ", ")}, Brasil"
        }

        val resolved = queryNominatim(query, focusCenter = null)
            ?: queryPhoton(query, focusCenter = null)
        if (resolved != null) {
            cityCenterCache[cacheKey] = resolved
        }
        resolved
    }

    suspend fun calculateRoute(
        originAddress: String,
        destinationAddress: String,
        defaultCityBias: String = "Ji-Paraná, RO",
        focusLatitude: Double? = null,
        focusLongitude: Double? = null
    ): RouteCalculationResult = withContext(Dispatchers.IO) {
        val cleanOrigin = originAddress.trim()
        val cleanDest = destinationAddress.trim()

        if (cleanOrigin.length < 3 || cleanDest.length < 3) {
            return@withContext RouteCalculationResult.Error(
                "Informe o endereço A (origem) e o endereço B (destino) para calcular a rota."
            )
        }

        val routeCacheKey = "${cleanOrigin.lowercase()}|${cleanDest.lowercase()}|${defaultCityBias.lowercase()}"
        routeCache[routeCacheKey]?.let { return@withContext it }

        try {
            // Caminho rápido: painel + OSRM próprio/cache. Se não responder em
            // 2 s, cai nas APIs públicas abaixo sem travar a tela.
            queryPanelAddressRoute(cleanOrigin, cleanDest, defaultCityBias)?.let {
                return@withContext rememberRoute(routeCacheKey, it)
            }

            // 1) Resolve coordenadas exatas via Google (Maps/Places + Android GMS) e aplica no roteador gratuito OSRM
            val originGoogle = com.example.core.location.GoogleFirstGeocoder.resolveCoordinates(
                context = appContext,
                rawAddress = cleanOrigin,
                cityBias = defaultCityBias,
                focusLat = focusLatitude,
                focusLon = focusLongitude,
                allowNetwork = true,
                timeoutMs = 3600L
            )
            val destGoogle = com.example.core.location.GoogleFirstGeocoder.resolveCoordinates(
                context = appContext,
                rawAddress = cleanDest,
                cityBias = defaultCityBias,
                focusLat = focusLatitude,
                focusLon = focusLongitude,
                allowNetwork = true,
                timeoutMs = 3600L
            )

            // Determina centro geográfico da cidade do motorista para priorizar resultados da região
            val focusCenter: GeoPoint? by lazy {
                when {
                    focusLatitude != null && focusLongitude != null ->
                        GeoPoint(focusLatitude, focusLongitude, defaultCityBias)
                    else -> null
                }
            }

            val originPoint = originGoogle
                ?: geocodeAddress(
                    cleanOrigin,
                    defaultCityBias,
                    focusCenter ?: defaultCityBias.takeIf { it.isNotBlank() }?.let { resolveCityCenter(it) }
                )
                ?: return@withContext RouteCalculationResult.Error(
                    "Não encontramos o endereço A (\"$cleanOrigin\") na região de $defaultCityBias. Tente incluir rua ou bairro."
                )

            val destPoint = destGoogle
                ?: geocodeAddress(
                    cleanDest,
                    defaultCityBias,
                    focusCenter ?: defaultCityBias.takeIf { it.isNotBlank() }?.let { resolveCityCenter(it) }
                )
                ?: return@withContext RouteCalculationResult.Error(
                    "Não encontramos o endereço B (\"$cleanDest\") na região de $defaultCityBias. Tente incluir rua ou bairro."
                )

            // 1) Tenta roteador OSRM público (malha viária real de carro)
            val osrmPrimary = queryOsrmRoute(
                baseEndpoint = "https://router.project-osrm.org/route/v1/driving",
                origin = originPoint,
                destination = destPoint
            )
            if (osrmPrimary != null) {
                return@withContext rememberRoute(
                    routeCacheKey,
                    RouteCalculationResult.Success(
                        originLabel = originPoint.resolvedLabel,
                        destinationLabel = destPoint.resolvedLabel,
                        distanceKm = osrmPrimary.first,
                        durationMinutes = osrmPrimary.second,
                        providerLabel = "OSRM • OpenStreetMap (Grátis)"
                    )
                )
            }

            // 2) Fallback OSRM oficial da comunidade OSM Alemanha
            val osrmSecondary = queryOsrmRoute(
                baseEndpoint = "https://routing.openstreetmap.de/routed-car/route/v1/driving",
                origin = originPoint,
                destination = destPoint
            )
            if (osrmSecondary != null) {
                return@withContext rememberRoute(
                    routeCacheKey,
                    RouteCalculationResult.Success(
                        originLabel = originPoint.resolvedLabel,
                        destinationLabel = destPoint.resolvedLabel,
                        distanceKm = osrmSecondary.first,
                        durationMinutes = osrmSecondary.second,
                        providerLabel = "OSRM OSM.de (Grátis)"
                    )
                )
            }

            // 3) Fallback local por Haversine + fator viário urbano caso OSRM esteja congestionado
            val estimated = estimateUrbanHaversineRoute(originPoint, destPoint)
            rememberRoute(
                routeCacheKey,
                RouteCalculationResult.Success(
                    originLabel = originPoint.resolvedLabel,
                    destinationLabel = destPoint.resolvedLabel,
                    distanceKm = estimated.first,
                    durationMinutes = estimated.second,
                    providerLabel = "Estimativa viária (OSRM indisponível)"
                )
            )
        } catch (_: IOException) {
            RouteCalculationResult.Error(
                "Sem conexão com a internet para consultar o mapa gratuito (OpenStreetMap/OSRM)."
            )
        } catch (e: Exception) {
            RouteCalculationResult.Error(
                e.localizedMessage ?: "Erro inesperado ao calcular a rota."
            )
        }
    }

    private fun rememberRoute(
        key: String,
        result: RouteCalculationResult.Success
    ): RouteCalculationResult.Success {
        if (routeCache.size > 500) routeCache.clear()
        routeCache[key] = result
        return result
    }

    private suspend fun queryPanelAddressRoute(
        origin: String,
        destination: String,
        cityBias: String
    ): RouteCalculationResult.Success? = withContext(Dispatchers.IO) {
        val baseUrl = runCatching { panelBaseUrlProvider() }
            .getOrNull()
            ?.trim()
            ?.trimEnd('/')
            ?.takeIf { it.startsWith("https://", ignoreCase = true) }
            ?: return@withContext null

        val payload = moshi.adapter(PanelAddressRouteRequestDto::class.java).toJson(
            PanelAddressRouteRequestDto(
                origin = origin,
                destination = destination,
                cityBias = cityBias
            )
        )
        val request = Request.Builder()
            .url("$baseUrl/api/v1/geo/address-route")
            .header("Accept", "application/json")
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        runCatching {
            panelOkHttp.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body?.string().orEmpty()
                val parsed = moshi.adapter(PanelAddressRouteResponseDto::class.java)
                    .fromJson(body)
                    ?: return@use null
                val route = parsed.route ?: return@use null
                val distance = route.distanceKm
                if (distance <= 0.0) return@use null
                RouteCalculationResult.Success(
                    originLabel = parsed.origin?.label?.takeIf { it.isNotBlank() } ?: origin,
                    destinationLabel = parsed.destination?.label?.takeIf { it.isNotBlank() } ?: destination,
                    distanceKm = distance,
                    durationMinutes = route.durationMin.coerceAtLeast(1),
                    providerLabel = parsed.provider?.takeIf { it.isNotBlank() }
                        ?: "RodaNorte/OSRM (cache)"
                )
            }
        }.getOrNull()
    }

    private fun geocodeAddress(
        rawAddress: String,
        defaultCityBias: String,
        focusCenter: GeoPoint?
    ): GeoPoint? {
        val biasedQuery = normalizeAddressQuery(rawAddress, defaultCityBias)

        // 1) Nominatim com viewbox regional + viés da cidade do motorista
        queryNominatim(biasedQuery, focusCenter)?.let { return it }

        // 2) Nominatim com texto original + viewbox regional (útil para pontos de referência/bairros do interior)
        if (biasedQuery != rawAddress) {
            queryNominatim(rawAddress, focusCenter)?.let { return it }
        }

        // 3) Fallback Photon (Komoot/OSM) com proximidade lat/lon
        queryPhoton(biasedQuery, focusCenter)?.let { return it }
        if (biasedQuery != rawAddress) {
            queryPhoton(rawAddress, focusCenter)?.let { return it }
        }
        return null
    }

    private fun queryNominatim(query: String, focusCenter: GeoPoint?): GeoPoint? {
        val urlBuilder = "https://nominatim.openstreetmap.org/search".toHttpUrl()
            .newBuilder()
            .addQueryParameter("format", "json")
            .addQueryParameter("limit", "1")
            .addQueryParameter("countrycodes", "br")
            .addQueryParameter("accept-language", "pt-BR")
            .addQueryParameter("q", query)

        if (focusCenter != null) {
            urlBuilder.addQueryParameter("viewbox", buildRegionalViewbox(focusCenter.latitude, focusCenter.longitude))
        }

        val request = Request.Builder()
            .url(urlBuilder.build())
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .get()
            .build()

        return runCatching {
            okHttp.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string().orEmpty()
                parseNominatimResponse(body, fallbackLabel = query)
            }
        }.getOrNull()
    }

    private fun queryPhoton(query: String, focusCenter: GeoPoint?): GeoPoint? {
        val urlBuilder = "https://photon.komoot.io/api/".toHttpUrl()
            .newBuilder()
            .addQueryParameter("limit", "1")
            .addQueryParameter("q", query)

        if (focusCenter != null) {
            urlBuilder.addQueryParameter("lat", "%.5f".format(java.util.Locale.US, focusCenter.latitude))
            urlBuilder.addQueryParameter("lon", "%.5f".format(java.util.Locale.US, focusCenter.longitude))
        }

        val request = Request.Builder()
            .url(urlBuilder.build())
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .get()
            .build()

        return runCatching {
            okHttp.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string().orEmpty()
                parsePhotonResponse(body, fallbackLabel = query)
            }
        }.getOrNull()
    }

    private fun queryNominatimReverse(lat: Double, lon: Double): DetectedDriverLocation? {
        val url = "https://nominatim.openstreetmap.org/reverse".toHttpUrl()
            .newBuilder()
            .addQueryParameter("format", "json")
            .addQueryParameter("addressdetails", "1")
            .addQueryParameter("accept-language", "pt-BR")
            .addQueryParameter("lat", "%.6f".format(java.util.Locale.US, lat))
            .addQueryParameter("lon", "%.6f".format(java.util.Locale.US, lon))
            .build()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .get()
            .build()

        return runCatching {
            okHttp.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string().orEmpty()
                parseNominatimReverseResponse(body, lat, lon)
            }
        }.getOrNull()
    }

    private fun queryPhotonReverse(lat: Double, lon: Double): DetectedDriverLocation? {
        val url = "https://photon.komoot.io/reverse".toHttpUrl()
            .newBuilder()
            .addQueryParameter("lat", "%.6f".format(java.util.Locale.US, lat))
            .addQueryParameter("lon", "%.6f".format(java.util.Locale.US, lon))
            .build()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .get()
            .build()

        return runCatching {
            okHttp.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string().orEmpty()
                parsePhotonReverseResponse(body, lat, lon)
            }
        }.getOrNull()
    }

    private fun queryOsrmRoute(
        baseEndpoint: String,
        origin: GeoPoint,
        destination: GeoPoint
    ): Pair<Double, Int>? {
        val coordinates = "${origin.longitude},${origin.latitude};${destination.longitude},${destination.latitude}"
        val url = "$baseEndpoint/$coordinates".toHttpUrl()
            .newBuilder()
            .addQueryParameter("overview", "false")
            .addQueryParameter("alternatives", "false")
            .build()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .get()
            .build()

        return runCatching {
            okHttp.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string().orEmpty()
                parseOsrmRouteResponse(body)
            }
        }.getOrNull()
    }

    /**
     * Monta uma caixa regional (~45 km de raio) no formato Nominatim: minLon,maxLat,maxLon,minLat.
     */
    internal fun buildRegionalViewbox(lat: Double, lon: Double, deltaDeg: Double = 0.42): String {
        val minLon = lon - deltaDeg
        val maxLon = lon + deltaDeg
        val minLat = lat - deltaDeg
        val maxLat = lat + deltaDeg
        return "%.4f,%.4f,%.4f,%.4f".format(java.util.Locale.US, minLon, maxLat, maxLon, minLat)
    }

    internal fun normalizeAddressQuery(rawAddress: String, defaultCityBias: String): String {
        val clean = rawAddress.trim().replace(Regex("\\s+"), " ")
        val cityClean = defaultCityBias.trim().replace(" - ", ", ")
        if (clean.isBlank() || cityClean.isBlank()) return clean
        val lower = clean.lowercase()
        val cityPrefix = cityClean.substringBefore(",").trim().lowercase()
        val hasBrasilOrState = Regex("(,|\\s-)\\s*(brasil|brazil)(\\b|$)").containsMatchIn(lower) ||
            (cityPrefix.isNotEmpty() && lower.contains(cityPrefix)) ||
            Regex(",\\s*[a-z]{2}(\\b|$)").containsMatchIn(lower)
        return if (hasBrasilOrState) clean else "$clean, $cityClean, Brasil"
    }

    internal fun parseNominatimReverseResponse(
        json: String,
        lat: Double,
        lon: Double
    ): DetectedDriverLocation? {
        if (json.isBlank()) return null
        val adapter = moshi.adapter(NominatimReverseDto::class.java)
        val parsed = runCatching { adapter.fromJson(json) }.getOrNull() ?: return null
        val addr = parsed.address ?: return null

        val roadName = addr.road?.takeIf { it.isNotBlank() }
            ?: addr.pedestrian?.takeIf { it.isNotBlank() }
            ?: ""
        val street = if (roadName.isNotBlank() && !addr.houseNumber.isNullOrBlank()) {
            "$roadName, ${addr.houseNumber}"
        } else {
            roadName
        }
        val neighborhood = addr.suburb?.takeIf { it.isNotBlank() }
            ?: addr.neighbourhood?.takeIf { it.isNotBlank() }
            ?: addr.cityDistrict?.takeIf { it.isNotBlank() }
            ?: ""
        val city = addr.city?.takeIf { it.isNotBlank() }
            ?: addr.town?.takeIf { it.isNotBlank() }
            ?: addr.municipality?.takeIf { it.isNotBlank() }
            ?: addr.village?.takeIf { it.isNotBlank() }
            ?: ""
        val stateCode = resolveBrazilUf(addr.isoState, addr.state)
        if (city.isBlank() && street.isBlank()) return null

        val cityStateLabel = when {
            city.isNotBlank() && stateCode.isNotBlank() -> "$city - $stateCode"
            city.isNotBlank() -> city
            else -> shortenDisplayName(parsed.displayName.orEmpty())
        }
        return DetectedDriverLocation(
            streetAddress = street,
            neighborhood = neighborhood,
            city = city,
            stateCode = stateCode,
            cityStateLabel = cityStateLabel,
            latitude = parsed.lat?.toDoubleOrNull() ?: lat,
            longitude = parsed.lon?.toDoubleOrNull() ?: lon
        )
    }

    internal fun parsePhotonReverseResponse(
        json: String,
        lat: Double,
        lon: Double
    ): DetectedDriverLocation? {
        if (json.isBlank()) return null
        val adapter = moshi.adapter(PhotonResponseDto::class.java)
        val props = runCatching { adapter.fromJson(json) }.getOrNull()?.features?.firstOrNull()?.properties
            ?: return null

        val street = listOfNotNull(
            props.street?.takeIf { it.isNotBlank() } ?: props.name?.takeIf { it.isNotBlank() },
            props.houseNumber?.takeIf { it.isNotBlank() }
        ).joinToString(", ")
        val neighborhood = props.district?.takeIf { it.isNotBlank() }
            ?: props.locality?.takeIf { it.isNotBlank() }
            ?: ""
        val city = props.city?.takeIf { it.isNotBlank() }
            ?: props.county?.takeIf { it.isNotBlank() }
            ?: ""
        val stateCode = resolveBrazilUf(null, props.state)
        if (city.isBlank() && street.isBlank()) return null

        val cityStateLabel = if (city.isNotBlank() && stateCode.isNotBlank()) "$city - $stateCode" else city.ifBlank { street }
        return DetectedDriverLocation(
            streetAddress = street,
            neighborhood = neighborhood,
            city = city,
            stateCode = stateCode,
            cityStateLabel = cityStateLabel,
            latitude = lat,
            longitude = lon
        )
    }

    internal fun parseNominatimResponse(json: String, fallbackLabel: String = ""): GeoPoint? {
        if (json.isBlank()) return null
        val listType = Types.newParameterizedType(List::class.java, NominatimPlaceDto::class.java)
        val adapter = moshi.adapter<List<NominatimPlaceDto>>(listType)
        val first = runCatching { adapter.fromJson(json) }.getOrNull()?.firstOrNull() ?: return null
        val lat = first.lat.toDoubleOrNull() ?: return null
        val lon = first.lon.toDoubleOrNull() ?: return null
        val label = shortenDisplayName(first.displayName ?: fallbackLabel)
        return GeoPoint(latitude = lat, longitude = lon, resolvedLabel = label)
    }

    internal fun parsePhotonResponse(json: String, fallbackLabel: String = ""): GeoPoint? {
        if (json.isBlank()) return null
        val adapter = moshi.adapter(PhotonResponseDto::class.java)
        val feature = runCatching { adapter.fromJson(json) }.getOrNull()?.features?.firstOrNull()
            ?: return null
        val coords = feature.geometry?.coordinates ?: return null
        if (coords.size < 2) return null
        val lon = coords[0]
        val lat = coords[1]
        val props = feature.properties
        val label = listOfNotNull(
            props?.name?.takeIf { it.isNotBlank() },
            props?.street?.takeIf { it.isNotBlank() }?.let { st ->
                props.houseNumber?.takeIf { it.isNotBlank() }?.let { "$st, $it" } ?: st
            },
            props?.district?.takeIf { it.isNotBlank() },
            props?.city?.takeIf { it.isNotBlank() }
        ).distinct().joinToString(" • ").ifBlank { fallbackLabel }
        return GeoPoint(latitude = lat, longitude = lon, resolvedLabel = label)
    }

    internal fun parseOsrmRouteResponse(json: String): Pair<Double, Int>? {
        if (json.isBlank()) return null
        val adapter = moshi.adapter(OsrmRouteResponseDto::class.java)
        val parsed = runCatching { adapter.fromJson(json) }.getOrNull() ?: return null
        if (!parsed.code.equals("Ok", ignoreCase = true)) return null
        val route = parsed.routes.firstOrNull() ?: return null
        val distanceKm = ((route.distanceMeters / 1000.0) * 100.0).roundToInt() / 100.0
        val durationMin = ceil(route.durationSeconds / 60.0).toInt().coerceAtLeast(1)
        return distanceKm to durationMin
    }

    internal fun estimateUrbanHaversineRoute(origin: GeoPoint, destination: GeoPoint): Pair<Double, Int> {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(destination.latitude - origin.latitude)
        val dLon = Math.toRadians(destination.longitude - origin.longitude)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(origin.latitude)) *
            cos(Math.toRadians(destination.latitude)) *
            sin(dLon / 2).pow(2)
        val straightKm = 2 * earthRadiusKm * asin(sqrt(a.coerceIn(0.0, 1.0)))
        val roadKm = ((straightKm * 1.28) * 100.0).roundToInt() / 100.0
        val durationMin = ceil((roadKm / 32.0) * 60.0).toInt().coerceAtLeast(1)
        return roadKm to durationMin
    }

    private fun resolveBrazilUf(isoCode: String?, stateName: String?): String {
        val isoClean = isoCode?.trim().orEmpty()
        if (isoClean.startsWith("BR-", ignoreCase = true) && isoClean.length == 5) {
            return isoClean.substring(3).uppercase()
        }
        val stateClean = stateName?.trim().orEmpty()
        if (stateClean.length == 2) return stateClean.uppercase()
        val normalized = java.text.Normalizer.normalize(stateClean.lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return BRAZIL_STATE_UF[normalized] ?: stateClean.take(2).uppercase()
    }

    private fun shortenDisplayName(full: String): String {
        val parts = full.split(",").map { it.trim() }.filter { it.isNotBlank() }
        return if (parts.size <= 3) full.trim() else parts.take(3).joinToString(", ")
    }

    companion object {
        private const val USER_AGENT = "RodaNorteAndroid/1.0 (https://rodanorte.app)"
        private val BRAZIL_STATE_UF = mapOf(
            "acre" to "AC",
            "alagoas" to "AL",
            "amapa" to "AP",
            "amazonas" to "AM",
            "bahia" to "BA",
            "ceara" to "CE",
            "distrito federal" to "DF",
            "espirito santo" to "ES",
            "goias" to "GO",
            "maranhao" to "MA",
            "mato grosso" to "MT",
            "mato grosso do sul" to "MS",
            "minas gerais" to "MG",
            "para" to "PA",
            "paraiba" to "PB",
            "parana" to "PR",
            "pernambuco" to "PE",
            "piaui" to "PI",
            "rio de janeiro" to "RJ",
            "rio grande do norte" to "RN",
            "rio grande do sul" to "RS",
            "rondonia" to "RO",
            "roraima" to "RR",
            "santa catarina" to "SC",
            "sao paulo" to "SP",
            "sergipe" to "SE",
            "tocantins" to "TO"
        )
    }
}
