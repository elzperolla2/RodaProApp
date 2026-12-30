package com.example.core.location

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import com.example.BuildConfig
import com.example.core.network.GeoPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.ConnectionSpec
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * Resolvedor de coordenadas "Google-First":
 * 1) Google Maps Geocoding API + Places Text Search (via BuildConfig.GOOGLE_MAPS_API_KEY)
 * 2) Android Geocoder nativo (Google Play Services, sem precisar de chave extra)
 * 3) Nominatim + Photon (OpenStreetMap) com viewbox regional
 *
 * Também mantém cache em RAM e SharedPreferences para que checagens do robô
 * (zonas no mapa) e cálculo em segundo plano sejam instantâneos em endereços repetidos.
 */
object GoogleFirstGeocoder {

    private const val PREFS_NAME = "rodanorte_google_geocode_cache"
    private const val USER_AGENT = "RodaNorteAndroid/1.0 (https://rodanorte.app)"
    private const val MAX_MEMORY_CACHE = 450

    private val memoryCache = ConcurrentHashMap<String, GeoPoint>()
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.COMPATIBLE_TLS))
            .connectTimeout(3500, TimeUnit.MILLISECONDS)
            .readTimeout(4500, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun hasGoogleMapsApiKey(): Boolean {
        val key = BuildConfig.GOOGLE_MAPS_API_KEY.trim()
        return key.isNotBlank() &&
            !key.equals("YOUR_GOOGLE_MAPS_API_KEY", ignoreCase = true) &&
            !key.startsWith("YOUR_", ignoreCase = true)
    }

    /**
     * Limpa artefatos de OCR/Acessibilidade (especialmente inDrive):
     * - Prefixos "A ", "B ", "Origem:", "Destino:", "Embarque:"
     * - Reticências "..." ou "…" no final de nós truncados
     * - Abreviações "R. " / "Av. "
     */
    fun cleanRawAddress(raw: String): String {
        var text = raw.trim()
            .replace(Regex("^[•\\-→]+\\s*"), "")
            .replace(Regex("^(Origem|Destino|Embarque|Desembarque)\\s*:\\s*", RegexOption.IGNORE_CASE), "")
            .replace(Regex("^[AB]\\s+(?=[A-ZÀ-ÿ0-9])"), "")
            .replace(Regex("(\\.\\.\\.|…)\\s*$"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
        // Fecha parêntese aberto truncado pela inDrive: "Tai Max (Av. Brasil - Nova Bras"
        val openIdx = text.lastIndexOf('(')
        val closeIdx = text.lastIndexOf(')')
        if (openIdx >= 0 && closeIdx < openIdx) {
            text = "$text)"
        }
        text = text.replace(Regex("\\bR\\.\\s*", RegexOption.IGNORE_CASE), "Rua ")
            .replace(Regex("\\bAv\\.\\s*", RegexOption.IGNORE_CASE), "Avenida ")
            .replace(Regex("\\s*-\\s*\\)$"), ")")
            .trim()
        return text
    }

    /**
     * Extrai variantes de busca em ordem decrescente de precisão.
     * Trata o padrão clássico da inDrive: "Nome do Comércio (Rua X - Bairro)".
     */
    fun extractAddressSearchCandidates(rawAddress: String, cityBias: String): List<String> {
        val cleaned = cleanRawAddress(rawAddress)
        val cleanCity = cityBias.trim().replace(" - ", ", ")
        val cityShort = cleanCity.substringBefore(",").trim()

        if (cleaned.length < 3) {
            return if (cleanCity.length >= 2) listOf("$cleanCity, Brasil") else emptyList()
        }

        fun withCityAndCountry(q: String): String {
            val trimmed = q.trim().trimEnd(',', '-', ' ')
            if (trimmed.isBlank()) return ""
            val lower = trimmed.lowercase(Locale.ROOT)
            val hasCity = cityShort.isNotBlank() && lower.contains(cityShort.lowercase(Locale.ROOT))
            val hasCountry = lower.contains("brasil") || lower.contains("brazil")
            return when {
                hasCity && hasCountry -> trimmed
                hasCity -> "$trimmed, Brasil"
                cleanCity.isNotBlank() -> "$trimmed, $cleanCity, Brasil"
                else -> "$trimmed, Brasil"
            }
        }

        val candidates = ArrayList<String>(6)

        // Padrão POI (Rua / Bairro): "Tai Max Ji-Paraná (Av. Brasil - Nova Brasília)"
        val parenRegex = Regex("^(.{2,}?)\\s*\\(([^)]+)\\).*$")
        val parenMatch = parenRegex.find(cleaned)
        if (parenMatch != null) {
            val poiPart = parenMatch.groupValues[1].trim()
            val insidePart = parenMatch.groupValues[2].trim()
                .replace(" - ", ", ")
                .trimEnd(',', '-', ' ')
            if (poiPart.isNotBlank() && insidePart.length >= 4) {
                candidates.add(withCityAndCountry("$poiPart, $insidePart"))
            }
            if (poiPart.length >= 3) {
                candidates.add(withCityAndCountry(poiPart))
            }
            if (insidePart.length >= 4) {
                candidates.add(withCityAndCountry(insidePart))
            }
        } else {
            candidates.add(withCityAndCountry(cleaned))
            if (cleaned.contains(" - ")) {
                val beforeDash = cleaned.substringBefore(" - ").trim()
                val afterDash = cleaned.substringAfter(" - ").substringBefore(",").trim()
                if (beforeDash.length >= 4) {
                    candidates.add(withCityAndCountry(beforeDash))
                }
                if (afterDash.length >= 3 && !afterDash.equals(cityShort, ignoreCase = true)) {
                    candidates.add(withCityAndCountry(afterDash))
                }
            }
        }

        // Remove número da casa como fallback caso numeração esteja imprecisa no mapa
        val streetNoNum = cleaned
            .substringBefore("(")
            .substringBefore(" - ")
            .replace(Regex(",?\\s*\\d+[A-Za-z]?\\b"), "")
            .trim()
        if (streetNoNum.length >= 5) {
            candidates.add(withCityAndCountry(streetNoNum))
        }

        return candidates.filter { it.length >= 3 }.distinct()
    }

    fun getCachedOnly(
        context: Context?,
        rawAddress: String,
        cityBias: String
    ): GeoPoint? {
        val candidates = extractAddressSearchCandidates(rawAddress, cityBias)
        val keys = candidates.map { cacheKey(it) } + cacheKey(cleanRawAddress(rawAddress))
        for (k in keys.distinct()) {
            memoryCache[k]?.let { return it }
            if (context != null) {
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val stored = prefs.getString(k, null)
                if (!stored.isNullOrBlank()) {
                    parseStoredPoint(stored)?.let { pt ->
                        memoryCache[k] = pt
                        return pt
                    }
                }
            }
        }
        return null
    }

    private fun putCached(context: Context?, key: String, point: GeoPoint) {
        if (memoryCache.size > MAX_MEMORY_CACHE) {
            memoryCache.clear()
        }
        memoryCache[key] = point
        context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(key, "${point.latitude}|${point.longitude}|${point.resolvedLabel}")
            ?.apply()
    }

    private fun parseStoredPoint(raw: String): GeoPoint? {
        val parts = raw.split("|", limit = 3)
        if (parts.size < 2) return null
        val lat = parts[0].toDoubleOrNull() ?: return null
        val lon = parts[1].toDoubleOrNull() ?: return null
        val label = parts.getOrNull(2).orEmpty()
        if (!lat.isFinite() || !lon.isFinite()) return null
        return GeoPoint(lat, lon, label)
    }

    private fun cacheKey(query: String): String =
        query.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")

    /**
     * Resolve coordenadas com prioridade Google (API Google Maps -> Android Geocoder GMS -> OSM fallback).
     */
    suspend fun resolveCoordinates(
        context: Context?,
        rawAddress: String,
        cityBias: String,
        focusLat: Double? = null,
        focusLon: Double? = null,
        allowNetwork: Boolean = true,
        timeoutMs: Long = 4000L
    ): GeoPoint? = withContext(Dispatchers.IO) {
        if (rawAddress.isBlank() && cityBias.isBlank()) return@withContext null

        getCachedOnly(context, rawAddress, cityBias)?.let { return@withContext it }
        if (!allowNetwork) return@withContext null

        withTimeoutOrNull(timeoutMs) {
            val candidates = extractAddressSearchCandidates(rawAddress, cityBias)
            val focus = if (focusLat != null && focusLon != null) {
                GeoPoint(focusLat, focusLon, cityBias)
            } else {
                null
            }
            val cleaned = cleanRawAddress(rawAddress)
            val primaryKey = cacheKey(candidates.firstOrNull() ?: cleaned)
            val hasParenPoi = cleaned.contains("(")

            // 1) Google Maps (Places Text Search para comércios + Geocoding API para endereços)
            if (hasGoogleMapsApiKey()) {
                val apiKey = BuildConfig.GOOGLE_MAPS_API_KEY.trim()
                for (candidate in candidates.take(3)) {
                    val googlePoint = if (hasParenPoi && !candidate.contains(",")) {
                        queryGooglePlacesTextSearch(candidate, apiKey, focus)
                            ?: queryGoogleGeocoding(candidate, apiKey, focus)
                    } else {
                        queryGoogleGeocoding(candidate, apiKey, focus)
                            ?: queryGooglePlacesTextSearch(candidate, apiKey, focus)
                    }
                    if (googlePoint != null) {
                        putCached(context, primaryKey, googlePoint)
                        putCached(context, cacheKey(candidate), googlePoint)
                        return@withTimeoutOrNull googlePoint
                    }
                }
            }

            // 2) Android Geocoder nativo (usa Google Play Services no aparelho sem precisar de chave)
            if (context != null) {
                for (candidate in candidates.take(3)) {
                    queryAndroidGeocoder(context, candidate, focus)?.let { nativePt ->
                        putCached(context, primaryKey, nativePt)
                        putCached(context, cacheKey(candidate), nativePt)
                        return@withTimeoutOrNull nativePt
                    }
                }
            }

            // 3) Fallback aberto regional (Nominatim -> Photon)
            for (candidate in candidates.take(3)) {
                queryNominatim(candidate, focus)?.let { osmPt ->
                    putCached(context, primaryKey, osmPt)
                    putCached(context, cacheKey(candidate), osmPt)
                    return@withTimeoutOrNull osmPt
                }
            }
            for (candidate in candidates.take(2)) {
                queryPhoton(candidate, focus)?.let { phPt ->
                    putCached(context, primaryKey, phPt)
                    putCached(context, cacheKey(candidate), phPt)
                    return@withTimeoutOrNull phPt
                }
            }
            null
        }
    }

    /**
     * Consulta rápida para o portão do robô: retorna cache imediato ou tenta resolver
     * em janela curta (até [timeoutMs]) para não atrasar o clique automático.
     */
    suspend fun resolveForRobotZoneCheck(
        context: Context?,
        rawAddress: String,
        cityBias: String,
        focusLat: Double? = null,
        focusLon: Double? = null,
        timeoutMs: Long = 750L
    ): GeoPoint? {
        if (rawAddress.isBlank()) return null
        getCachedOnly(context, rawAddress, cityBias)?.let { return it }
        return resolveCoordinates(
            context = context,
            rawAddress = rawAddress,
            cityBias = cityBias,
            focusLat = focusLat,
            focusLon = focusLon,
            allowNetwork = true,
            timeoutMs = timeoutMs
        )
    }

    /**
     * Busca lista de até 5 sugestões para a barra de pesquisa do Editor de Zonas no Mapa.
     */
    suspend fun searchPlaceCandidates(
        context: Context?,
        query: String,
        cityBias: String,
        focusLat: Double? = null,
        focusLon: Double? = null
    ): List<GeoPoint> = withContext(Dispatchers.IO) {
        val clean = cleanRawAddress(query)
        if (clean.length < 2) return@withContext emptyList()
        val focus = if (focusLat != null && focusLon != null) GeoPoint(focusLat, focusLon, cityBias) else null
        val biased = extractAddressSearchCandidates(clean, cityBias).firstOrNull() ?: clean
        val out = mutableListOf<GeoPoint>()

        if (hasGoogleMapsApiKey()) {
            val apiKey = BuildConfig.GOOGLE_MAPS_API_KEY.trim()
            out.addAll(queryGooglePlacesSuggestions(biased, apiKey, focus))
            if (out.isEmpty()) {
                queryGoogleGeocoding(biased, apiKey, focus)?.let { out.add(it) }
            }
        }
        if (out.isEmpty() && context != null) {
            out.addAll(queryAndroidGeocoderList(context, biased, focus, maxResults = 5))
        }
        if (out.isEmpty()) {
            out.addAll(queryNominatimList(biased, focus, limit = 5))
        }
        if (out.isEmpty()) {
            queryPhoton(biased, focus)?.let { out.add(it) }
        }
        out.distinctBy { "%.4f,%.4f".format(Locale.US, it.latitude, it.longitude) }.take(5)
    }

    internal fun parseGoogleGeocodingResponse(json: String, fallbackLabel: String): GeoPoint? {
        if (json.isBlank()) return null
        return runCatching {
            val root = JSONObject(json)
            if (root.optString("status") != "OK") return null
            val results = root.optJSONArray("results") ?: return null
            if (results.length() == 0) return null
            // Prefere o resultado mais específico; evita retornar centro genérico da cidade se houver algo melhor.
            for (i in 0 until results.length()) {
                val item = results.getJSONObject(i)
                val types = item.optJSONArray("types")
                val typeList = (0 until (types?.length() ?: 0)).mapNotNull { types?.optString(it) }
                val isCityOnly = typeList.contains("locality") || typeList.contains("administrative_area_level_2")
                val loc = item.optJSONObject("geometry")?.optJSONObject("location") ?: continue
                val lat = loc.optDouble("lat", Double.NaN)
                val lon = loc.optDouble("lng", Double.NaN)
                if (!lat.isFinite() || !lon.isFinite()) continue
                val formatted = item.optString("formatted_address", fallbackLabel)
                if (!isCityOnly || results.length() == 1) {
                    return GeoPoint(lat, lon, formatted)
                }
            }
            null
        }.getOrNull()
    }

    internal fun parseGooglePlacesTextSearchResponse(json: String, limit: Int = 1): List<GeoPoint> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val root = JSONObject(json)
            val status = root.optString("status")
            if (status != "OK") return emptyList()
            val results = root.optJSONArray("results") ?: return emptyList()
            val out = ArrayList<GeoPoint>(minOf(results.length(), limit))
            for (i in 0 until minOf(results.length(), limit)) {
                val item = results.getJSONObject(i)
                val loc = item.optJSONObject("geometry")?.optJSONObject("location") ?: continue
                val lat = loc.optDouble("lat", Double.NaN)
                val lon = loc.optDouble("lng", Double.NaN)
                if (!lat.isFinite() || !lon.isFinite()) continue
                val name = item.optString("name", "")
                val addr = item.optString("formatted_address", "")
                val label = listOf(name, addr.substringBefore(", Brasil"))
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(" • ")
                    .ifBlank { "$lat, $lon" }
                out.add(GeoPoint(lat, lon, label))
            }
            out
        }.getOrDefault(emptyList())
    }

    private fun queryGoogleGeocoding(query: String, apiKey: String, focus: GeoPoint?): GeoPoint? {
        val urlBuilder = "https://maps.googleapis.com/maps/api/geocode/json".toHttpUrl()
            .newBuilder()
            .addQueryParameter("address", query)
            .addQueryParameter("region", "br")
            .addQueryParameter("language", "pt-BR")
            .addQueryParameter("key", apiKey)
        if (focus != null) {
            val swLat = focus.latitude - 0.35
            val swLon = focus.longitude - 0.35
            val neLat = focus.latitude + 0.35
            val neLon = focus.longitude + 0.35
            urlBuilder.addQueryParameter(
                "bounds",
                String.format(Locale.US, "%.4f,%.4f|%.4f,%.4f", swLat, swLon, neLat, neLon)
            )
        }
        val req = Request.Builder().url(urlBuilder.build()).get().build()
        return runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string().orEmpty()
                parseGoogleGeocodingResponse(body, query)
            }
        }.getOrNull()
    }

    private fun queryGooglePlacesTextSearch(query: String, apiKey: String, focus: GeoPoint?): GeoPoint? =
        queryGooglePlacesSuggestions(query, apiKey, focus, limit = 1).firstOrNull()

    private fun queryGooglePlacesSuggestions(
        query: String,
        apiKey: String,
        focus: GeoPoint?,
        limit: Int = 5
    ): List<GeoPoint> {
        val urlBuilder = "https://maps.googleapis.com/maps/api/place/textsearch/json".toHttpUrl()
            .newBuilder()
            .addQueryParameter("query", query)
            .addQueryParameter("region", "br")
            .addQueryParameter("language", "pt-BR")
            .addQueryParameter("key", apiKey)
        if (focus != null) {
            urlBuilder.addQueryParameter(
                "location",
                String.format(Locale.US, "%.5f,%.5f", focus.latitude, focus.longitude)
            )
            urlBuilder.addQueryParameter("radius", "35000")
        }
        val req = Request.Builder().url(urlBuilder.build()).get().build()
        return runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string().orEmpty()
                parseGooglePlacesTextSearchResponse(body, limit)
            }
        }.getOrDefault(emptyList())
    }

    private suspend fun queryAndroidGeocoder(
        context: Context,
        query: String,
        focus: GeoPoint?
    ): GeoPoint? = queryAndroidGeocoderList(context, query, focus, maxResults = 1).firstOrNull()

    private suspend fun queryAndroidGeocoderList(
        context: Context,
        query: String,
        focus: GeoPoint?,
        maxResults: Int
    ): List<GeoPoint> {
        if (!Geocoder.isPresent()) return emptyList()
        val geocoder = Geocoder(context, Locale("pt", "BR"))
        val minLat = focus?.let { (it.latitude - 0.45).coerceIn(-85.0, 85.0) }
        val minLon = focus?.let { (it.longitude - 0.45).coerceIn(-180.0, 180.0) }
        val maxLat = focus?.let { (it.latitude + 0.45).coerceIn(-85.0, 85.0) }
        val maxLon = focus?.let { (it.longitude + 0.45).coerceIn(-180.0, 180.0) }

        val addresses: List<Address> = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    val listener = object : Geocoder.GeocodeListener {
                        override fun onGeocode(addrs: MutableList<Address>) {
                            if (cont.isActive) cont.resume(addrs)
                        }

                        override fun onError(errorMessage: String?) {
                            if (cont.isActive) cont.resume(emptyList())
                        }
                    }
                    if (minLat != null && minLon != null && maxLat != null && maxLon != null) {
                        geocoder.getFromLocationName(query, maxResults, minLat, minLon, maxLat, maxLon, listener)
                    } else {
                        geocoder.getFromLocationName(query, maxResults, listener)
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                if (minLat != null && minLon != null && maxLat != null && maxLon != null) {
                    geocoder.getFromLocationName(query, maxResults, minLat, minLon, maxLat, maxLon).orEmpty()
                } else {
                    geocoder.getFromLocationName(query, maxResults).orEmpty()
                }
            }
        }.getOrDefault(emptyList())

        return addresses.mapNotNull { addr ->
            if (!addr.hasLatitude() || !addr.hasLongitude()) return@mapNotNull null
            val label = buildList {
                addr.featureName?.takeIf { it.isNotBlank() && !it.equals(addr.locality, true) }?.let { add(it) }
                addr.thoroughfare?.takeIf { it.isNotBlank() }?.let { add(it) }
                addr.subLocality?.takeIf { it.isNotBlank() }?.let { add(it) }
                addr.locality?.takeIf { it.isNotBlank() }?.let { add(it) }
            }.distinct().joinToString(", ").ifBlank { query }
            GeoPoint(addr.latitude, addr.longitude, label)
        }
    }

    private fun queryNominatim(query: String, focus: GeoPoint?): GeoPoint? =
        queryNominatimList(query, focus, limit = 1).firstOrNull()

    private fun queryNominatimList(query: String, focus: GeoPoint?, limit: Int): List<GeoPoint> {
        val urlBuilder = "https://nominatim.openstreetmap.org/search".toHttpUrl()
            .newBuilder()
            .addQueryParameter("format", "json")
            .addQueryParameter("limit", limit.toString())
            .addQueryParameter("countrycodes", "br")
            .addQueryParameter("accept-language", "pt-BR")
            .addQueryParameter("q", query)
        if (focus != null) {
            val d = 0.42
            urlBuilder.addQueryParameter(
                "viewbox",
                String.format(
                    Locale.US,
                    "%.4f,%.4f,%.4f,%.4f",
                    focus.longitude - d,
                    focus.latitude + d,
                    focus.longitude + d,
                    focus.latitude - d
                )
            )
        }
        val req = Request.Builder()
            .url(urlBuilder.build())
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .get()
            .build()
        return runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string().orEmpty()
                val arr = JSONArray(body)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val lat = obj.optString("lat").toDoubleOrNull() ?: continue
                        val lon = obj.optString("lon").toDoubleOrNull() ?: continue
                        val label = obj.optString("display_name", query)
                            .split(",").take(3).joinToString(",").trim()
                        add(GeoPoint(lat, lon, label))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun queryPhoton(query: String, focus: GeoPoint?): GeoPoint? {
        val urlBuilder = "https://photon.komoot.io/api/".toHttpUrl()
            .newBuilder()
            .addQueryParameter("limit", "1")
            .addQueryParameter("q", query)
        if (focus != null) {
            urlBuilder.addQueryParameter("lat", String.format(Locale.US, "%.5f", focus.latitude))
            urlBuilder.addQueryParameter("lon", String.format(Locale.US, "%.5f", focus.longitude))
        }
        val req = Request.Builder()
            .url(urlBuilder.build())
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .get()
            .build()
        return runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string().orEmpty()
                val root = JSONObject(body)
                val features = root.optJSONArray("features") ?: return null
                if (features.length() == 0) return null
                val feat = features.getJSONObject(0)
                val coords = feat.optJSONObject("geometry")?.optJSONArray("coordinates") ?: return null
                if (coords.length() < 2) return null
                val lon = coords.getDouble(0)
                val lat = coords.getDouble(1)
                val props = feat.optJSONObject("properties")
                val label = listOfNotNull(
                    props?.optString("name")?.takeIf { it.isNotBlank() },
                    props?.optString("street")?.takeIf { it.isNotBlank() },
                    props?.optString("district")?.takeIf { it.isNotBlank() },
                    props?.optString("city")?.takeIf { it.isNotBlank() }
                ).distinct().joinToString(" • ").ifBlank { query }
                GeoPoint(lat, lon, label)
            }
        }.getOrNull()
    }
}
