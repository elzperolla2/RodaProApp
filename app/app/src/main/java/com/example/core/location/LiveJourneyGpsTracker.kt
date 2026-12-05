package com.example.core.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.util.Log
import com.example.data.local.GpsTrackPointEntity
import com.example.data.local.RodaNorteDatabase
import com.example.service.SystemPermissionsHelper
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class LiveGpsTelemetry(
    val isTracking: Boolean = false,
    val hasGpsFix: Boolean = false,
    val isProviderEnabled: Boolean = true,
    val currentSpeedKmh: Double = 0.0,
    val accuracyMeters: Float = 0f,
    val providerName: String = "Aguardando",
    val sessionGpsKm: Double = 0.0,
    val pointsCount: Int = 0,
    val lastLatitude: Double? = null,
    val lastLongitude: Double? = null,
    val lastUpdateMillis: Long = 0L,
    val statusMessage: String = "GPS em espera"
)

/**
 * Rastreador GPS em tempo real a prova de crashes para a jornada aberta:
 * - Funciona em processo (vinculado ao AppContainer) mesmo se o Android 14/15/16 atrasar
 *   ou restringir o Foreground Service, garantindo 100% de captura sem nunca fechar o app.
 * - Combina FusedLocationProviderClient + fallback LocationManager (GPS/Rede).
 * - Filtra ruído estacionário (< 8m) e saltos irreais (> 2.5km/pacote), atualizando Room
 *   e emitindo telemetria ao vivo (velocidade, precisão, satélites/pontos, km rodado).
 */
class LiveJourneyGpsTracker(
    private val context: Context,
    private val database: RodaNorteDatabase
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fusedClient: FusedLocationProviderClient? =
        runCatching { LocationServices.getFusedLocationProviderClient(context) }.getOrNull()
    private val platformLocationManager: LocationManager? =
        runCatching { context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager }.getOrNull()

    private val _telemetry = MutableStateFlow(LiveGpsTelemetry())
    val telemetry: StateFlow<LiveGpsTelemetry> = _telemetry.asStateFlow()

    @Volatile
    private var lastValidLocation: Location? = null

    @Volatile
    private var isStarted: Boolean = false

    private val fusedCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.locations.forEach { loc -> processIncomingLocation(loc) }
        }
    }

    private val platformListener = LocationListener { location ->
        processIncomingLocation(location)
    }

    @SuppressLint("MissingPermission")
    fun startTracking(): Boolean {
        val providerEnabled = DriverLocationHelper.isAnyLocationProviderEnabled(context)
        if (!SystemPermissionsHelper.hasLocationPermission(context)) {
            _telemetry.value = _telemetry.value.copy(
                isTracking = false,
                hasGpsFix = false,
                isProviderEnabled = providerEnabled,
                statusMessage = "Permissão de localização necessária para medir km via GPS"
            )
            return false
        }

        if (!providerEnabled) {
            _telemetry.value = _telemetry.value.copy(
                isTracking = false,
                hasGpsFix = false,
                isProviderEnabled = false,
                statusMessage = "GPS do aparelho desligado — ative a Localização no Android"
            )
            return false
        }

        if (isStarted) {
            return true
        }

        val hasFine = SystemPermissionsHelper.hasFineLocationPermission(context)
        val priority = if (hasFine) {
            Priority.PRIORITY_HIGH_ACCURACY
        } else {
            Priority.PRIORITY_BALANCED_POWER_ACCURACY
        }

        val request = LocationRequest.Builder(priority, 4_000L)
            .setMinUpdateIntervalMillis(2_500L)
            .setMinUpdateDistanceMeters(6f)
            .setWaitForAccurateLocation(false)
            .build()

        val fusedOk = runCatching {
            val client = fusedClient ?: return@runCatching false
            client.removeLocationUpdates(fusedCallback)
            client.requestLocationUpdates(request, fusedCallback, Looper.getMainLooper())
            // Puxa última posição conhecida para travar o ponto inicial imediatamente
            client.lastLocation.addOnSuccessListener { initialLoc ->
                if (initialLoc != null) {
                    processIncomingLocation(initialLoc)
                }
            }
            true
        }.onFailure { err ->
            Log.w(TAG, "FusedLocation indisponível, ativando LocationManager nativo", err)
        }.getOrDefault(false)

        var platformOk = false
        if (!fusedOk) {
            platformOk = runCatching {
                val mgr = platformLocationManager ?: return@runCatching false
                mgr.removeUpdates(platformListener)
                var attached = false
                if (hasFine && mgr.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    mgr.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER,
                        4_000L,
                        6f,
                        platformListener,
                        Looper.getMainLooper()
                    )
                    attached = true
                }
                if (mgr.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                    mgr.requestLocationUpdates(
                        LocationManager.NETWORK_PROVIDER,
                        5_000L,
                        10f,
                        platformListener,
                        Looper.getMainLooper()
                    )
                    attached = true
                }
                attached
            }.onFailure { err ->
                Log.w(TAG, "Falha ao registrar LocationManager nativo", err)
            }.getOrDefault(false)
        }

        isStarted = fusedOk || platformOk
        _telemetry.value = _telemetry.value.copy(
            isTracking = isStarted,
            isProviderEnabled = true,
            providerName = if (fusedOk) "GPS Alta Precisão" else if (platformOk) "GPS/Rede Nativo" else "Indisponível",
            statusMessage = if (isStarted) {
                "GPS ativo • monitorando km em tempo real"
            } else {
                "Não foi possível iniciar sensor GPS neste dispositivo"
            }
        )
        return isStarted
    }

    fun stopTracking(resetSessionCounters: Boolean = false) {
        isStarted = false
        runCatching { fusedClient?.removeLocationUpdates(fusedCallback) }
        runCatching { platformLocationManager?.removeUpdates(platformListener) }
        if (resetSessionCounters) {
            lastValidLocation = null
            _telemetry.value = LiveGpsTelemetry(
                isTracking = false,
                isProviderEnabled = DriverLocationHelper.isAnyLocationProviderEnabled(context),
                statusMessage = "GPS pausado"
            )
        } else {
            _telemetry.value = _telemetry.value.copy(
                isTracking = false,
                currentSpeedKmh = 0.0,
                statusMessage = "GPS em pausa"
            )
        }
    }

    private fun processIncomingLocation(location: Location) {
        if (location.hasAccuracy() && location.accuracy > MAX_ALLOWED_ACCURACY_METERS) {
            _telemetry.value = _telemetry.value.copy(
                isTracking = true,
                accuracyMeters = location.accuracy,
                statusMessage = "Refinando sinal GPS (±${location.accuracy.toInt()}m)..."
            )
            return
        }

        val speedKmh = if (location.hasSpeed() && location.speed >= 0f) {
            (location.speed * 3.6).coerceAtMost(220.0)
        } else {
            0.0
        }

        scope.launch {
            runCatching {
                val activeJourney = database.journeyDao().getAnyActiveJourney()
                if (activeJourney == null) {
                    _telemetry.value = _telemetry.value.copy(
                        isTracking = isStarted,
                        hasGpsFix = true,
                        currentSpeedKmh = speedKmh,
                        accuracyMeters = location.accuracy,
                        lastLatitude = location.latitude,
                        lastLongitude = location.longitude,
                        lastUpdateMillis = System.currentTimeMillis(),
                        statusMessage = "GPS pronto (sem jornada aberta)"
                    )
                    return@runCatching
                }

                val prevLat = lastValidLocation?.latitude ?: activeJourney.lastGpsLatitude
                val prevLon = lastValidLocation?.longitude ?: activeJourney.lastGpsLongitude

                val stepDecision = evaluateGpsStepDeltaKm(
                    prevLat = prevLat,
                    prevLon = prevLon,
                    newLat = location.latitude,
                    newLon = location.longitude,
                    accuracyMeters = location.accuracy
                )

                if (!stepDecision.shouldPersistPoint) {
                    // Atualiza telemetria ao vivo (velocidade/fix) sem acumular ruído parado
                    _telemetry.value = _telemetry.value.copy(
                        isTracking = true,
                        hasGpsFix = true,
                        isProviderEnabled = true,
                        currentSpeedKmh = speedKmh,
                        accuracyMeters = location.accuracy,
                        sessionGpsKm = activeJourney.gpsDistanceKm,
                        pointsCount = activeJourney.gpsPointsCount,
                        lastLatitude = location.latitude,
                        lastLongitude = location.longitude,
                        lastUpdateMillis = System.currentTimeMillis(),
                        statusMessage = "GPS fixado (±${location.accuracy.toInt()}m) • aguardando deslocamento"
                    )
                    return@runCatching
                }

                lastValidLocation = location
                val updatedTotalKm = activeJourney.gpsDistanceKm + stepDecision.deltaKm

                database.journeyDao().appendGpsDelta(
                    journeyId = activeJourney.id,
                    deltaKm = stepDecision.deltaKm,
                    lat = location.latitude,
                    lon = location.longitude
                )
                database.gpsTrackDao().insertPoint(
                    GpsTrackPointEntity(
                        journeyId = activeJourney.id,
                        latitude = location.latitude,
                        longitude = location.longitude,
                        speedMps = location.speed,
                        accuracyMeters = location.accuracy,
                        timestampMillis = System.currentTimeMillis()
                    )
                )

                val profile = database.vehicleProfileDao().getVehicleProfileOnce(activeJourney.driverId)
                val estOdo = activeJourney.startOdometerKm + updatedTotalKm
                if (profile != null && estOdo > profile.currentOdometerKm) {
                    database.vehicleProfileDao().upsertVehicleProfile(profile.copy(currentOdometerKm = estOdo))
                }

                _telemetry.value = _telemetry.value.copy(
                    isTracking = true,
                    hasGpsFix = true,
                    isProviderEnabled = true,
                    currentSpeedKmh = speedKmh,
                    accuracyMeters = location.accuracy,
                    providerName = location.provider?.uppercase() ?: _telemetry.value.providerName,
                    sessionGpsKm = updatedTotalKm,
                    pointsCount = activeJourney.gpsPointsCount + 1,
                    lastLatitude = location.latitude,
                    lastLongitude = location.longitude,
                    lastUpdateMillis = System.currentTimeMillis(),
                    statusMessage = "Gravando rota GPS (±${location.accuracy.toInt()}m)"
                )
            }
        }
    }

    data class GpsStepDecision(
        val shouldPersistPoint: Boolean,
        val deltaKm: Double
    )

    companion object {
        private const val TAG = "LiveJourneyGpsTracker"
        const val MAX_ALLOWED_ACCURACY_METERS = 85f
        const val MIN_MOVEMENT_KM = 0.008 // 8 metros — captura quarteirões sem acumular drift parado
        const val MAX_SINGLE_STEP_KM = 2.5

        fun evaluateGpsStepDeltaKm(
            prevLat: Double?,
            prevLon: Double?,
            newLat: Double,
            newLon: Double,
            accuracyMeters: Float
        ): GpsStepDecision {
            if (accuracyMeters > MAX_ALLOWED_ACCURACY_METERS) {
                return GpsStepDecision(shouldPersistPoint = false, deltaKm = 0.0)
            }
            if (prevLat == null || prevLon == null) {
                // Primeiro ponto da jornada: grava âncora inicial com delta 0
                return GpsStepDecision(shouldPersistPoint = true, deltaKm = 0.0)
            }
            val distKm = haversineKm(prevLat, prevLon, newLat, newLon)
            return when {
                distKm < MIN_MOVEMENT_KM -> GpsStepDecision(shouldPersistPoint = false, deltaKm = 0.0)
                distKm > MAX_SINGLE_STEP_KM -> GpsStepDecision(shouldPersistPoint = false, deltaKm = 0.0)
                else -> GpsStepDecision(shouldPersistPoint = true, deltaKm = distKm)
            }
        }

        fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val earthRadiusKm = 6371.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return earthRadiusKm * c
        }
    }
}
