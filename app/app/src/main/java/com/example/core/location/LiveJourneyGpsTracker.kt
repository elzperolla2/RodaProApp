package com.example.core.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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

    /** Serializa o processamento: fixes muito próximos não podem contar o mesmo trecho duas vezes. */
    private val processMutex = Mutex()

    @Volatile
    private var isStarted: Boolean = false

    /**
     * Marca o primeiro fix depois de (re)iniciar o rastreamento como nova
     * âncora. Sem isso, ao retomar a jornada o primeiro ponto era comparado com
     * a última posição de ANTES da pausa; se o motorista tivesse andado mais que
     * o salto máximo, o passo era recusado e o ponto antigo ficava para sempre
     * como referência — o km congelava e nunca mais voltava a contar.
     */
    @Volatile
    private var reanchorOnNextFix: Boolean = false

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

        // (Re)início do rastreamento: o próximo fix vira a nova âncora, para a
        // retomada continuar contando de onde o motorista está agora.
        reanchorOnNextFix = true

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
            reanchorOnNextFix = false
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
        // Localização simulada não pode entrar no km real.
        val mocked = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            location.isMock
        } else {
            @Suppress("DEPRECATION")
            location.isFromMockProvider
        }
        if (mocked) {
            _telemetry.value = _telemetry.value.copy(
                isTracking = isStarted,
                statusMessage = "Localização simulada ignorada"
            )
            return
        }

        // Fix antigo (ex.: lastLocation de horas atrás) não pode virar âncora/km.
        val ageMs = System.currentTimeMillis() - location.time
        if (ageMs > MAX_LOCATION_AGE_MS) {
            _telemetry.value = _telemetry.value.copy(
                isTracking = isStarted,
                statusMessage = "Aguardando GPS atual (último fix antigo)"
            )
            return
        }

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
            processMutex.withLock {
            runCatching {
                val activeJourney = database.journeyDao().getAnyActiveJourney()
                if (activeJourney == null) {
                    // Sem jornada ativa (pausada ou encerrada): não soma km e
                    // deixa o próximo fix virar âncora quando retomar.
                    reanchorOnNextFix = true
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

                // Ao retomar, só uma posição ATUAL pode virar âncora. O
                // lastLocation em cache pode ser de antes da pausa e faria o
                // trecho rodado durante a pausa entrar no km.
                if (reanchorOnNextFix &&
                    System.currentTimeMillis() - location.time > REANCHOR_MAX_FIX_AGE_MS
                ) {
                    _telemetry.value = _telemetry.value.copy(
                        isTracking = isStarted,
                        hasGpsFix = false,
                        currentSpeedKmh = speedKmh,
                        accuracyMeters = location.accuracy,
                        lastUpdateMillis = System.currentTimeMillis(),
                        statusMessage = "Aguardando GPS atual"
                    )
                    return@runCatching
                }

                val elapsedSeconds = lastValidLocation?.let { previous ->
                    if (location.elapsedRealtimeNanos > previous.elapsedRealtimeNanos) {
                        (location.elapsedRealtimeNanos - previous.elapsedRealtimeNanos) / 1_000_000_000.0
                    } else {
                        4.0
                    }
                } ?: 4.0

                val stepDecision = if (reanchorOnNextFix) {
                    // Primeiro fix depois de retomar: vira a nova âncora sem
                    // somar o trecho percorrido durante a pausa.
                    reanchorOnNextFix = false
                    GpsStepDecision(shouldPersistPoint = true, deltaKm = 0.0, reanchor = true)
                } else {
                    evaluateGpsStepDeltaKm(
                        prevLat = prevLat,
                        prevLon = prevLon,
                        newLat = location.latitude,
                        newLon = location.longitude,
                        accuracyMeters = location.accuracy,
                        elapsedSeconds = elapsedSeconds
                    )
                }

                if (!stepDecision.shouldPersistPoint) {
                    if (stepDecision.reanchor) {
                        // Salto maior que o plausível (pausa longa, túnel ou
                        // drift): assume a posição atual como âncora, sem somar
                        // o trecho. Sem isso o ponto velho ficava preso como
                        // referência e TODO fix seguinte era recusado — o km
                        // congelava de vez.
                        lastValidLocation = location
                    }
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
    }

    data class GpsStepDecision(
        val shouldPersistPoint: Boolean,
        val deltaKm: Double,
        /** Salto implausível: usar este ponto como nova âncora, sem somar km. */
        val reanchor: Boolean = false
    )

    companion object {
        private const val TAG = "LiveJourneyGpsTracker"
        const val MAX_ALLOWED_ACCURACY_METERS = 85f
        const val MIN_MOVEMENT_KM = 0.008 // piso de 8 metros
        const val MAX_SINGLE_STEP_KM = 2.5 // teto absoluto de segurança
        const val MAX_SPEED_MPS = 50.0 // 180 km/h: nenhum salto acima disso é plausível
        const val MAX_LOCATION_AGE_MS = 90_000L
        /** Fix em cache mais velho que isso não serve de âncora ao retomar. */
        const val REANCHOR_MAX_FIX_AGE_MS = 10_000L

        fun evaluateGpsStepDeltaKm(
            prevLat: Double?,
            prevLon: Double?,
            newLat: Double,
            newLon: Double,
            accuracyMeters: Float,
            elapsedSeconds: Double = 4.0
        ): GpsStepDecision {
            if (accuracyMeters > MAX_ALLOWED_ACCURACY_METERS) {
                return GpsStepDecision(shouldPersistPoint = false, deltaKm = 0.0)
            }
            if (prevLat == null || prevLon == null) {
                // Primeiro ponto da jornada: grava âncora inicial com delta 0
                return GpsStepDecision(shouldPersistPoint = true, deltaKm = 0.0)
            }
            val distKm = haversineKm(prevLat, prevLon, newLat, newLon)
            // Com precisão pior, exigimos deslocamento maior para não somar drift parado.
            val minMovementKm = maxOf(MIN_MOVEMENT_KM, accuracyMeters / 1000.0 * 0.75)
            // O salto máximo acompanha o tempo real entre fixes (até 180 km/h).
            val maxStepKm = (elapsedSeconds.coerceIn(1.0, 120.0) * MAX_SPEED_MPS / 1000.0)
                .coerceIn(0.05, MAX_SINGLE_STEP_KM)
            return when {
                distKm < minMovementKm -> GpsStepDecision(shouldPersistPoint = false, deltaKm = 0.0)
                distKm > maxStepKm -> GpsStepDecision(
                    shouldPersistPoint = false,
                    deltaKm = 0.0,
                    reanchor = true
                )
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
