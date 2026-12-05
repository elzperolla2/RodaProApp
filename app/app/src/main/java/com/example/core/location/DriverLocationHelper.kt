package com.example.core.location

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import com.example.core.network.DetectedDriverLocation
import com.example.service.SystemPermissionsHelper
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

data class DeviceCoordinates(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float = 0f,
    val provider: String = "GPS"
)

/**
 * Leitor ultra-confiável de coordenadas GPS/Rede + Geocoder nativo + Deep Links do Google Maps:
 *  1) Tenta Google Play Services FusedLocationProviderClient (alta precisão + lastLocation)
 *  2) Fallback para LocationManagerCompat (GPS_PROVIDER -> NETWORK_PROVIDER -> PASSIVE_PROVIDER)
 *  3) Geocoder nativo do Android como fallback/reforço para endereço exato e cidade/UF
 *  4) Abertura direta de bairros, pontos quentes e rotas no aplicativo Google Maps
 */
object DriverLocationHelper {

    fun isAnyLocationProviderEnabled(context: Context): Boolean {
        val mgr = runCatching {
            context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        }.getOrNull() ?: return false
        return runCatching {
            LocationManagerCompat.isLocationEnabled(mgr) ||
                mgr.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                mgr.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    suspend fun getBestCurrentCoordinates(
        context: Context,
        timeoutMillis: Long = 7_500L
    ): DeviceCoordinates? {
        if (!SystemPermissionsHelper.hasLocationPermission(context)) return null

        val locationManager = runCatching {
            context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        }.getOrNull()

        // 1) Tenta FusedLocationProviderClient (mais rápido e preciso no Android com Google Play Services)
        val fusedFresh = withTimeoutOrNull(timeoutMillis / 2) {
            requestFusedCurrentLocation(context)
        }
        if (fusedFresh != null) {
            return DeviceCoordinates(
                latitude = fusedFresh.latitude,
                longitude = fusedFresh.longitude,
                accuracyMeters = fusedFresh.accuracy,
                provider = fusedFresh.provider ?: "FusedGPS"
            )
        }

        // 2) Verifica último ponto recente do Fused ou LocationManager (até 5 min)
        val fusedLast = withTimeoutOrNull(1_500L) { requestFusedLastLocation(context) }
        val platformCached = locationManager?.let { getBestLastKnownLocation(it) }
        val freshestCached = listOfNotNull(fusedLast, platformCached).maxByOrNull { it.time }
        val isCacheFresh = freshestCached != null &&
            (System.currentTimeMillis() - freshestCached.time) <= 5 * 60_000L
        if (freshestCached != null && isCacheFresh) {
            return DeviceCoordinates(
                latitude = freshestCached.latitude,
                longitude = freshestCached.longitude,
                accuracyMeters = freshestCached.accuracy,
                provider = freshestCached.provider ?: "CacheGPS"
            )
        }

        // 3) Tenta leitura fresca via LocationManagerCompat (GPS -> Network)
        if (locationManager != null) {
            val providersToTry = buildList {
                if (SystemPermissionsHelper.hasFineLocationPermission(context) &&
                    runCatching { locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)
                ) {
                    add(LocationManager.GPS_PROVIDER)
                }
                if (runCatching { locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)) {
                    add(LocationManager.NETWORK_PROVIDER)
                }
            }

            for (provider in providersToTry) {
                val fresh = withTimeoutOrNull(timeoutMillis / 2) {
                    requestSingleLocation(context, locationManager, provider)
                }
                if (fresh != null) {
                    return DeviceCoordinates(
                        latitude = fresh.latitude,
                        longitude = fresh.longitude,
                        accuracyMeters = fresh.accuracy,
                        provider = fresh.provider ?: provider
                    )
                }
            }
        }

        // 4) Fallback final: qualquer última localização conhecida no aparelho
        val fallback = freshestCached ?: return null
        return DeviceCoordinates(
            latitude = fallback.latitude,
            longitude = fallback.longitude,
            accuracyMeters = fallback.accuracy,
            provider = fallback.provider ?: "LastKnown"
        )
    }

    /**
     * Reverse geocoding nativo via Android Geocoder (Google Play Services), usado como reforço
     * caso Nominatim/Photon estejam lentos ou indisponíveis.
     */
    suspend fun reverseGeocodeNative(
        context: Context,
        latitude: Double,
        longitude: Double
    ): DetectedDriverLocation? = withContext(Dispatchers.IO) {
        if (!runCatching { Geocoder.isPresent() }.getOrDefault(false)) return@withContext null
        val geocoder = runCatching { Geocoder(context, Locale("pt", "BR")) }.getOrNull()
            ?: return@withContext null

        val address: Address? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            withTimeoutOrNull(4_500L) {
                suspendCancellableCoroutine { cont ->
                    runCatching {
                        geocoder.getFromLocation(latitude, longitude, 1) { list ->
                            if (cont.isActive) cont.resume(list.firstOrNull())
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        } else {
            @Suppress("DEPRECATION")
            runCatching { geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull() }.getOrNull()
        }

        val addr = address ?: return@withContext null
        val street = listOfNotNull(
            addr.thoroughfare?.takeIf { it.isNotBlank() },
            addr.subThoroughfare?.takeIf { it.isNotBlank() }
        ).joinToString(", ")
        val neighborhood = addr.subLocality?.takeIf { it.isNotBlank() }.orEmpty()
        val city = addr.locality?.takeIf { it.isNotBlank() }
            ?: addr.subAdminArea?.takeIf { it.isNotBlank() }
            ?: ""
        val stateCode = resolveUf(addr.adminArea)
        if (city.isBlank() && street.isBlank()) return@withContext null

        val cityStateLabel = when {
            city.isNotBlank() && stateCode.isNotBlank() -> "$city - $stateCode"
            city.isNotBlank() -> city
            else -> addr.getAddressLine(0).orEmpty().take(48)
        }
        DetectedDriverLocation(
            streetAddress = street,
            neighborhood = neighborhood,
            city = city,
            stateCode = stateCode,
            cityStateLabel = cityStateLabel,
            latitude = latitude,
            longitude = longitude
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestFusedCurrentLocation(context: Context): Location? =
        suspendCancellableCoroutine { cont ->
            val tokenSource = CancellationTokenSource()
            cont.invokeOnCancellation { runCatching { tokenSource.cancel() } }
            runCatching {
                val client = LocationServices.getFusedLocationProviderClient(context)
                val priority = if (SystemPermissionsHelper.hasFineLocationPermission(context)) {
                    Priority.PRIORITY_HIGH_ACCURACY
                } else {
                    Priority.PRIORITY_BALANCED_POWER_ACCURACY
                }
                client.getCurrentLocation(priority, tokenSource.token)
                    .addOnSuccessListener { loc ->
                        if (cont.isActive) cont.resume(loc)
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume(null)
                    }
                    .addOnCanceledListener {
                        if (cont.isActive) cont.resume(null)
                    }
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
        }

    @SuppressLint("MissingPermission")
    private suspend fun requestFusedLastLocation(context: Context): Location? =
        suspendCancellableCoroutine { cont ->
            runCatching {
                val client = LocationServices.getFusedLocationProviderClient(context)
                client.lastLocation
                    .addOnSuccessListener { loc ->
                        if (cont.isActive) cont.resume(loc)
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume(null)
                    }
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
        }

    @SuppressLint("MissingPermission")
    private fun getBestLastKnownLocation(locationManager: LocationManager): Location? {
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        return providers.mapNotNull { provider ->
            runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleLocation(
        context: Context,
        locationManager: LocationManager,
        provider: String
    ): Location? = suspendCancellableCoroutine { cont ->
        val cancellationSignal = CancellationSignal()
        cont.invokeOnCancellation { cancellationSignal.cancel() }
        runCatching {
            LocationManagerCompat.getCurrentLocation(
                locationManager,
                provider,
                cancellationSignal,
                ContextCompat.getMainExecutor(context)
            ) { location ->
                if (cont.isActive) cont.resume(location)
            }
        }.onFailure {
            if (cont.isActive) cont.resume(null)
        }
    }

    private fun resolveUf(adminArea: String?): String {
        val raw = adminArea?.trim().orEmpty()
        if (raw.length == 2) return raw.uppercase()
        val norm = java.text.Normalizer.normalize(raw.lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return UF_MAP[norm] ?: raw.take(2).uppercase()
    }

    private val UF_MAP = mapOf(
        "acre" to "AC", "alagoas" to "AL", "amapa" to "AP", "amazonas" to "AM",
        "bahia" to "BA", "ceara" to "CE", "distrito federal" to "DF", "espirito santo" to "ES",
        "goias" to "GO", "maranhao" to "MA", "mato grosso" to "MT", "mato grosso do sul" to "MS",
        "minas gerais" to "MG", "para" to "PA", "paraiba" to "PB", "parana" to "PR",
        "pernambuco" to "PE", "piaui" to "PI", "rio de janeiro" to "RJ", "rio grande do norte" to "RN",
        "rio grande do sul" to "RS", "rondonia" to "RO", "roraima" to "RR", "santa catarina" to "SC",
        "sao paulo" to "SP", "sergipe" to "SE", "tocantins" to "TO"
    )
}

/**
 * Helper para abrir bairros, pontos quentes, endereços e rotas diretamente no Google Maps.
 */
object GoogleMapsIntentHelper {

    fun buildSearchUrl(query: String, cityContext: String = ""): String {
        val fullQuery = buildString {
            append(query.trim())
            if (cityContext.isNotBlank() && !query.contains(cityContext.substringBefore("-").trim(), ignoreCase = true)) {
                append(", ")
                append(cityContext.trim())
            }
            if (!this.toString().contains("Brasil", ignoreCase = true)) {
                append(", Brasil")
            }
        }
        val encoded = java.net.URLEncoder.encode(fullQuery, "UTF-8").replace("+", "%20")
        return "https://www.google.com/maps/search/?api=1&query=$encoded"
    }

    /**
     * Rota atual -> embarque -> destino. O origin é omitido de propósito para o
     * Google Maps usar a localização atual do motorista.
     */
    fun buildMultiStopRouteUrl(pickup: String, destination: String): String? {
        if (pickup.isBlank() || destination.isBlank()) return null
        val waypoint = java.net.URLEncoder.encode(pickup.trim(), "UTF-8").replace("+", "%20")
        val dest = java.net.URLEncoder.encode(destination.trim(), "UTF-8").replace("+", "%20")
        return "https://www.google.com/maps/dir/?api=1&destination=$dest&waypoints=$waypoint&travelmode=driving"
    }

    fun buildCoordinatesUrl(latitude: Double, longitude: Double, label: String = ""): String {
        val coords = "%.6f,%.6f".format(Locale.US, latitude, longitude)
        return if (label.isNotBlank()) {
            val encoded = java.net.URLEncoder.encode("$coords ($label)", "UTF-8").replace("+", "%20")
            "https://www.google.com/maps/search/?api=1&query=$encoded"
        } else {
            "https://www.google.com/maps/search/?api=1&query=$coords"
        }
    }

    fun openPlaceInGoogleMaps(
        context: Context,
        placeQuery: String,
        cityContext: String = ""
    ): Boolean {
        val fullQuery = if (cityContext.isNotBlank() && !placeQuery.contains(cityContext.substringBefore("-").trim(), ignoreCase = true)) {
            "$placeQuery, $cityContext, Brasil"
        } else {
            "$placeQuery, Brasil"
        }
        val geoUri = Uri.parse("geo:0,0?q=${Uri.encode(fullQuery)}")
        val mapsAppIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openedApp = runCatching {
            context.startActivity(mapsAppIntent)
            true
        }.getOrDefault(false)
        if (openedApp) return true

        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(buildSearchUrl(placeQuery, cityContext))).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(webIntent)
            true
        }.getOrDefault(false)
    }

    fun openCoordinatesInGoogleMaps(
        context: Context,
        latitude: Double,
        longitude: Double,
        label: String = "Posição do Motorista"
    ): Boolean {
        val coords = "%.6f,%.6f".format(Locale.US, latitude, longitude)
        val geoUri = Uri.parse("geo:$coords?q=$coords(${Uri.encode(label)})")
        val mapsAppIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openedApp = runCatching {
            context.startActivity(mapsAppIntent)
            true
        }.getOrDefault(false)
        if (openedApp) return true

        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse(buildCoordinatesUrl(latitude, longitude, label))
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(webIntent)
            true
        }.getOrDefault(false)
    }
}
