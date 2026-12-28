package com.example.ui.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.location.DriverLocationHelper
import com.example.core.location.LiveGpsTelemetry
import com.example.core.network.FreeRouteCalculatorService
import com.example.core.network.RouteCalculationResult
import com.example.core.security.DriverProfile
import com.example.data.local.ExpenseCategory
import com.example.data.local.ExpenseEntity
import com.example.data.local.FuelingEntity
import com.example.data.local.JourneyEntity
import com.example.data.local.JourneyStatus
import com.example.data.local.NotificationEntity
import com.example.data.local.RideEntity
import com.example.data.local.VehicleProfileEntity
import com.example.data.repository.AuthRepository
import com.example.data.repository.DriverOperationsRepository
import com.example.data.repository.OperationFeedback
import com.example.domain.financial.HomeFinancialSummary
import com.example.domain.financial.JourneyCoverageSnapshot
import com.example.domain.financial.MonthlyGoalAnalytics
import com.example.domain.financial.VehicleIndicators
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RideRecordState
import com.example.domain.rides.RobotRuntimeController
import com.example.domain.rides.RobotRuntimeState
import com.example.ui.components.ApiConnectivityStatus
import com.example.ui.components.RouteCalculatorUiState
import com.example.ui.components.ServerConnectivityUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.net.URI

data class HomeUiState(
    val driver: DriverProfile? = null,
    val currentOpenJourney: JourneyEntity? = null,
    val journeyStatus: JourneyStatus = JourneyStatus.IDLE,
    val journeyHistory: List<JourneyEntity> = emptyList(),
    val dayViewStartMillis: Long = 0L,
    val latestFueling: FuelingEntity? = null,
    val fuelingHistory: List<FuelingEntity> = emptyList(),
    val vehicleProfile: VehicleProfileEntity? = null,
    val liveVehicleOdometerKm: Double = 0.0,
    val useGpsJourneyTracking: Boolean = true,
    val liveGpsTelemetry: LiveGpsTelemetry = LiveGpsTelemetry(),
    val todayExpenses: List<ExpenseEntity> = emptyList(),
    val allExpenses: List<ExpenseEntity> = emptyList(),
    val goalConfig: RideEvaluationConfig = RideEvaluationConfig(),
    val monthlyAnalytics: MonthlyGoalAnalytics? = null,
    val useRealGoalMetrics: Boolean = true,
    val financialSummary: HomeFinancialSummary = HomeFinancialSummary(
        todayGrossRevenueBrl = 0.0,
        todayNetRideEarningsBrl = 0.0,
        todayRidesCount = 0,
        profitMarginPercent = null,
        todayDistanceKm = 0.0,
        vehicleIndicators = VehicleIndicators(null, null, null, null, null),
        coverage = JourneyCoverageSnapshot(0f, 0.0, 0.0, 0.0, 0.0, false),
        todayExpensesBrl = 0.0
    ),
    val notifications: List<NotificationEntity> = emptyList(),
    val unreadNotificationsCount: Int = 0,
    val serverConnectivity: ServerConnectivityUiState = ServerConnectivityUiState(),
    val routeCalculator: RouteCalculatorUiState = RouteCalculatorUiState(),
    val robotRuntime: RobotRuntimeState = RobotRuntimeState(),
    val todayRideMinutes: Int = 0,
    // Corridas do dia (mesma janela da visão do dia), em ordem cronológica:
    // alimenta o sparkline de R$/h do Cockpit com pontos reais.
    val dayRides: List<RideEntity> = emptyList(),
    val feedbackMessage: String? = null,
    val feedbackIsError: Boolean = false,
    // Minutos consecutivos com GPS parado (velocidade ≈ 0) enquanto o turno está ativo.
    val gpsInactivityMinutes: Int = 0,
    // Se o turno foi pausado automaticamente por inatividade de GPS.
    val gpsAutoPaused: Boolean = false,
)

/** Estado isolado de inatividade GPS (monitora minutos parados sem criar ciclo com uiState). */
data class GpsInactivityState(
    val stoppedMinutes: Int = 0,
    val autoPaused: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val authRepository: AuthRepository,
    private val operationsRepository: DriverOperationsRepository,
    private val routeCalculatorService: FreeRouteCalculatorService = FreeRouteCalculatorService(),
    private val liveGpsTelemetryFlow: StateFlow<LiveGpsTelemetry> = MutableStateFlow(LiveGpsTelemetry()),
    private val robotRuntimeController: RobotRuntimeController = RobotRuntimeController
) : ViewModel() {

    private val _feedback = MutableStateFlow<Pair<String, Boolean>?>(null)
    private val _useRealGoalMetrics = MutableStateFlow(true)
    private val _serverConnectivity = MutableStateFlow(ServerConnectivityUiState())
    private val _routeCalculator = MutableStateFlow(RouteCalculatorUiState())

    init {
        viewModelScope.launch {
            combine(
                authRepository.configuredHttpsBaseUrlFlow,
                authRepository.isOnlineFlow
            ) { url, isOnline -> url.trim() to isOnline }
                .distinctUntilChanged()
                .collect { (url, isOnline) ->
                    evaluateConnectivity(baseUrl = url, hasNetwork = isOnline, flushPendingIfOnline = false)
                }
        }
    }

    /** Estado isolado de inatividade GPS (evita ciclo com uiState). */
    private val _gpsInactivity = MutableStateFlow(GpsInactivityState())
    val gpsInactivity: StateFlow<GpsInactivityState> = _gpsInactivity.asStateFlow()

    /** Pausa automática por inatividade de GPS: monitora velocidade e pausa o
     *  turno se o celular ficar parado por mais do que o limite (padrão: 2h).
     *  Não encerra o turno, apenas coloca em PAUSADO para não cair em ofertas. */
    private val gpsInactivityLimitMinutes = 120
    init {
        viewModelScope.launch {
            var stoppedSince: Long? = null
            combine(
                authRepository.activeSessionFlow
                    .map { session -> session?.driver?.id ?: "" }
                    .distinctUntilChanged()
                    .flatMapLatest { driverId ->
                        if (driverId.isBlank()) flowOf<JourneyEntity?>(null)
                        else operationsRepository.observeCurrentOpenJourney(driverId)
                    },
                liveGpsTelemetryFlow
            ) { journey, telemetry ->
                journey to telemetry
            }
            .collect { (journey, telemetry) ->
                val journeyActive = journey != null && journey.status == JourneyStatus.ACTIVE.name
                val isStopped = telemetry.currentSpeedKmh <= 0.5 && telemetry.isTracking && telemetry.hasGpsFix
                val now = System.currentTimeMillis()

                when {
                    journeyActive && isStopped -> {
                        stoppedSince = stoppedSince ?: now
                        val stoppedMinutes = (now - stoppedSince!!) / 60_000L
                        if (stoppedMinutes >= gpsInactivityLimitMinutes && !_gpsInactivity.value.autoPaused) {
                            _gpsInactivity.value = _gpsInactivity.value.copy(
                                stoppedMinutes = stoppedMinutes.toInt(),
                                autoPaused = true
                            )
                            pauseJourney()
                        } else if (!_gpsInactivity.value.autoPaused) {
                            _gpsInactivity.value = _gpsInactivity.value.copy(
                                stoppedMinutes = stoppedMinutes.toInt()
                            )
                        }
                    }
                    else -> {
                        stoppedSince = null
                        if (_gpsInactivity.value.stoppedMinutes > 0 || _gpsInactivity.value.autoPaused) {
                            _gpsInactivity.value = GpsInactivityState()
                        }
                    }
                }
            }
        }
    }

    val uiState: StateFlow<HomeUiState> = authRepository.activeSessionFlow
        .flatMapLatest { session ->
            val driver = session?.driver ?: return@flatMapLatest flowOf(HomeUiState())
            val driverId = driver.id
            val baseOperationsFlow = combine(
                operationsRepository.observeCurrentOpenJourney(driverId),
                operationsRepository.observeJourneys(driverId),
                operationsRepository.observeFuelings(driverId),
                operationsRepository.observeRides(driverId),
                operationsRepository.observeVehicleProfile(driverId),
                operationsRepository.observeTodayExpenses(driverId),
                operationsRepository.observeExpenses(driverId),
                operationsRepository.observeDayViewStartMillis(driverId)
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                HomeOperationsBundle(
                    openJourney = values[0] as JourneyEntity?,
                    journeys = values[1] as List<JourneyEntity>,
                    fuelings = values[2] as List<FuelingEntity>,
                    allRides = values[3] as List<RideEntity>,
                    vehicleProfile = values[4] as VehicleProfileEntity?,
                    todayExpenses = values[5] as List<ExpenseEntity>,
                    allExpenses = values[6] as List<ExpenseEntity>,
                    dayStartMillis = values[7] as Long
                )
            }
            val metaFlow = combine(
                operationsRepository.observeNotifications(driverId),
                operationsRepository.observeUnreadNotificationsCount(driverId),
                operationsRepository.observeOverlayRobotConfig(),
                _useRealGoalMetrics,
                _feedback,
                _serverConnectivity,
                _routeCalculator,
                liveGpsTelemetryFlow
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                HomeMetaBundle(
                    notifications = values[0] as List<NotificationEntity>,
                    unreadCount = values[1] as Int,
                    overlayConfig = values[2] as RideEvaluationConfig,
                    useRealGoals = values[3] as Boolean,
                    feedback = values[4] as Pair<String, Boolean>?,
                    serverConnectivity = values[5] as ServerConnectivityUiState,
                    routeCalculator = values[6] as RouteCalculatorUiState,
                    liveGpsTelemetry = values[7] as LiveGpsTelemetry,
                    gpsInactivityState = _gpsInactivity.value
                )
            }

            combine(baseOperationsFlow, metaFlow, robotRuntimeController.state) { ops, meta, runtimeState ->
                val status = operationsRepository.journeyStateMachine.parseStatus(ops.openJourney?.status)
                // A visao do dia comeca no ultimo fechamento de turno. Assim,
                // encerrar o turno zera a lista e os numeros do dia sem apagar
                // nada do banco.
                val dayRides = ops.allRides.filter { ride ->
                    ride.rideState != RideRecordState.TOCADA.name &&
                        (ops.dayStartMillis <= 0L || ride.timestampMillis >= ops.dayStartMillis)
                }
                val dayExpenses = ops.todayExpenses.filter { expense ->
                    ops.dayStartMillis <= 0L || expense.timestampMillis >= ops.dayStartMillis
                }
                val summary = operationsRepository.financialEngine.calculateHomeSummary(
                    todayRides = dayRides,
                    allJourneys = ops.journeys,
                    fuelings = ops.fuelings,
                    vehicleProfile = ops.vehicleProfile,
                    costConfig = meta.overlayConfig,
                    todayExpenses = dayExpenses,
                    dayStartMillis = ops.dayStartMillis
                )
                val liveOdo = operationsRepository.maintenanceEngine.computeLiveOdometerKm(
                    vehicleProfile = ops.vehicleProfile,
                    journeys = ops.journeys
                )
                val monthlyAnalytics = operationsRepository.monthlyGoalEngine.calculate(
                    allRegisteredRides = ops.allRides,
                    allJourneys = ops.journeys,
                    config = meta.overlayConfig,
                    useRealMode = meta.useRealGoals,
                    dayStartMillis = ops.dayStartMillis
                )

                val todayRideMins = dayRides.sumOf { it.durationMinutes.coerceAtLeast(0) }

                HomeUiState(
                    driver = driver,
                    currentOpenJourney = ops.openJourney,
                    journeyStatus = status,
                    journeyHistory = ops.journeys,
                    dayViewStartMillis = ops.dayStartMillis,
                    latestFueling = ops.fuelings.firstOrNull(),
                    fuelingHistory = ops.fuelings,
                    vehicleProfile = ops.vehicleProfile,
                    liveVehicleOdometerKm = liveOdo,
                    useGpsJourneyTracking = meta.overlayConfig.useGpsJourneyTracking,
                    liveGpsTelemetry = meta.liveGpsTelemetry,
                    todayExpenses = ops.todayExpenses,
                    allExpenses = ops.allExpenses,
                    goalConfig = meta.overlayConfig,
                    monthlyAnalytics = monthlyAnalytics,
                    useRealGoalMetrics = meta.useRealGoals,
                    financialSummary = summary,
                    notifications = meta.notifications,
                    unreadNotificationsCount = meta.unreadCount,
                    serverConnectivity = meta.serverConnectivity,
                    routeCalculator = meta.routeCalculator,
                    robotRuntime = runtimeState,
                    todayRideMinutes = todayRideMins,
                    dayRides = dayRides.sortedBy { it.timestampMillis },
                    feedbackMessage = meta.feedback?.first,
                    feedbackIsError = meta.feedback?.second ?: false,
                    gpsInactivityMinutes = meta.gpsInactivityState.stoppedMinutes,
                    gpsAutoPaused = meta.gpsInactivityState.autoPaused
                )
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = HomeUiState()
        )

    private data class HomeOperationsBundle(
        val openJourney: JourneyEntity?,
        val journeys: List<JourneyEntity>,
        val fuelings: List<FuelingEntity>,
        val allRides: List<RideEntity>,
        val vehicleProfile: VehicleProfileEntity?,
        val todayExpenses: List<ExpenseEntity>,
        val allExpenses: List<ExpenseEntity>,
        val dayStartMillis: Long
    )

    private data class HomeMetaBundle(
        val notifications: List<NotificationEntity>,
        val unreadCount: Int,
        val overlayConfig: RideEvaluationConfig,
        val useRealGoals: Boolean,
        val feedback: Pair<String, Boolean>?,
        val serverConnectivity: ServerConnectivityUiState,
        val routeCalculator: RouteCalculatorUiState,
        val liveGpsTelemetry: LiveGpsTelemetry,
        val gpsInactivityState: GpsInactivityState
    )

    fun retryServerConnection() {
        viewModelScope.launch {
            val url = authRepository.configuredHttpsBaseUrlFlow.first().trim()
            val hasNetwork = authRepository.isOnlineFlow.first()
            evaluateConnectivity(baseUrl = url, hasNetwork = hasNetwork, flushPendingIfOnline = true)
        }
    }

    private suspend fun evaluateConnectivity(
        baseUrl: String,
        hasNetwork: Boolean,
        flushPendingIfOnline: Boolean
    ) {
        if (baseUrl.isBlank()) {
            _serverConnectivity.value = ServerConnectivityUiState(
                status = ApiConnectivityStatus.NOT_CONFIGURED,
                serverUrl = "",
                hostLabel = "",
                latencyMs = null,
                detailMessage = "URL do servidor não configurada neste aparelho.",
                lastCheckedMillis = System.currentTimeMillis()
            )
            return
        }

        val hostLabel = extractHostLabel(baseUrl)
        if (!hasNetwork) {
            _serverConnectivity.value = ServerConnectivityUiState(
                status = ApiConnectivityStatus.OFFLINE,
                serverUrl = baseUrl,
                hostLabel = hostLabel,
                latencyMs = null,
                detailMessage = "Dispositivo sem internet. Toque em Tentar quando reconectar.",
                lastCheckedMillis = System.currentTimeMillis()
            )
            return
        }

        _serverConnectivity.value = ServerConnectivityUiState(
            status = ApiConnectivityStatus.CHECKING,
            serverUrl = baseUrl,
            hostLabel = hostLabel,
            latencyMs = null,
            detailMessage = "Testando $hostLabel...",
            lastCheckedMillis = System.currentTimeMillis()
        )

        val ping = authRepository.testServerConnection(baseUrl)
        _serverConnectivity.value = ServerConnectivityUiState(
            status = if (ping.reachable) ApiConnectivityStatus.ONLINE else ApiConnectivityStatus.OFFLINE,
            serverUrl = baseUrl,
            hostLabel = hostLabel,
            latencyMs = ping.latencyMs.takeIf { ping.reachable },
            detailMessage = ping.message,
            lastCheckedMillis = System.currentTimeMillis()
        )

        if (ping.reachable && flushPendingIfOnline) {
            val driverId = uiState.value.driver?.id
            if (!driverId.isNullOrBlank()) {
                when (val syncFeedback = operationsRepository.syncMuralAndNotifications(driverId)) {
                    is OperationFeedback.Success -> _feedback.value = syncFeedback.message to false
                    is OperationFeedback.Error -> _feedback.value = syncFeedback.message to true
                }
            }
        }
    }

    private fun extractHostLabel(url: String): String {
        return runCatching { URI(url).host.orEmpty() }.getOrDefault("").ifBlank { url }
    }

    fun detectDriverOriginViaGps(context: Context) {
        if (_routeCalculator.value.isDetectingOriginGps) return
        viewModelScope.launch {
            _routeCalculator.value = _routeCalculator.value.copy(
                isDetectingOriginGps = true,
                errorMessage = null
            )
            val coords = DriverLocationHelper.getBestCurrentCoordinates(context)
            if (coords == null) {
                _routeCalculator.value = _routeCalculator.value.copy(
                    isDetectingOriginGps = false,
                    errorMessage = "Não foi possível obter o GPS agora. Verifique se o GPS está ligado e a permissão concedida."
                )
                return@launch
            }
            val detected = DriverLocationHelper.reverseGeocodeNative(context, coords.latitude, coords.longitude)
                ?: routeCalculatorService.reverseGeocode(coords.latitude, coords.longitude)
            if (detected == null) {
                _routeCalculator.value = _routeCalculator.value.copy(
                    isDetectingOriginGps = false,
                    errorMessage = "GPS localizado, mas não foi possível resolver o nome da rua/cidade sem internet."
                )
                return@launch
            }
            authRepository.updateDriverRegion(
                city = detected.cityStateLabel,
                latitude = detected.latitude,
                longitude = detected.longitude,
                detectedAddress = detected.bestOriginInput
            )
            _routeCalculator.value = _routeCalculator.value.copy(
                isDetectingOriginGps = false,
                detectedOriginAddress = detected.bestOriginInput,
                errorMessage = null
            )
            _feedback.value = "Região atualizada via GPS: ${detected.cityStateLabel}" to false
        }
    }

    fun calculateRoute(originAddress: String, destinationAddress: String) {
        if (_routeCalculator.value.isCalculating) return
        val driver = uiState.value.driver
        val cityBias = driver?.city?.takeIf { it.isNotBlank() } ?: "Ji-Paraná, RO"
        viewModelScope.launch {
            _routeCalculator.value = _routeCalculator.value.copy(
                isCalculating = true,
                result = null,
                errorMessage = null
            )
            when (
                val res = routeCalculatorService.calculateRoute(
                    originAddress = originAddress,
                    destinationAddress = destinationAddress,
                    defaultCityBias = cityBias,
                    focusLatitude = driver?.focusLatitude,
                    focusLongitude = driver?.focusLongitude
                )
            ) {
                is RouteCalculationResult.Success -> {
                    _routeCalculator.value = _routeCalculator.value.copy(
                        isCalculating = false,
                        result = res,
                        errorMessage = null
                    )
                }
                is RouteCalculationResult.Error -> {
                    _routeCalculator.value = _routeCalculator.value.copy(
                        isCalculating = false,
                        result = null,
                        errorMessage = res.message
                    )
                }
            }
        }
    }

    fun clearRouteCalculation() {
        _routeCalculator.value = RouteCalculatorUiState()
    }

    fun toggleGoalMode(useReal: Boolean) {
        _useRealGoalMetrics.value = useReal
    }

    fun updateMonthlyGoalConfig(
        monthlyGoalBrl: Double,
        plannedWorkDays: Int,
        enableCarryover: Boolean
    ) {
        if (monthlyGoalBrl <= 0.0) {
            _feedback.value = "Informe uma meta mensal maior que zero." to true
            return
        }
        val clampedDays = plannedWorkDays.coerceIn(1, 31)
        viewModelScope.launch {
            // Dias pela fonte única: DataStore canônico + espelho Room.
            val result = operationsRepository.updatePlannedWorkDays(
                driverId = uiState.value.driver?.id,
                plannedWorkDays = clampedDays
            ) { curr ->
                curr.copy(
                    monthlyGoalBrl = monthlyGoalBrl,
                    dailyGoalBrl = monthlyGoalBrl / clampedDays.toDouble(),
                    enableGoalCarryover = enableCarryover
                )
            }
            if (result is OperationFeedback.Error) {
                applyFeedback(result)
            } else {
                _feedback.value = "Metas financeiras e diluição automática salvas." to false
            }
        }
    }

    fun startJourney(initialOdometerKm: Double) {
        val state = uiState.value
        val driverId = state.driver?.id ?: return
        val dailyFixedCost = state.vehicleProfile?.dailyFixedCostBrl ?: 0.0
        viewModelScope.launch {
            applyFeedback(
                operationsRepository.startJourney(
                    driverId = driverId,
                    initialOdometerKm = initialOdometerKm,
                    dailyFixedCostBrl = dailyFixedCost
                )
            )
        }
    }

    fun pauseJourney() {
        val driverId = uiState.value.driver?.id ?: return
        viewModelScope.launch {
            applyFeedback(operationsRepository.pauseJourney(driverId))
            // Pausa manual: não é pausa automática por inatividade.
            _gpsInactivity.value = _gpsInactivity.value.copy(autoPaused = false, stoppedMinutes = 0)
        }
    }

    fun resumeJourney() {
        val driverId = uiState.value.driver?.id ?: return
        viewModelScope.launch {
            applyFeedback(operationsRepository.resumeJourney(driverId))
            // Retomada manual: limpa estado de inatividade.
            _gpsInactivity.value = GpsInactivityState()
        }
    }

    fun finishJourney(finalOdometerKm: Double) {
        finishJourneyWithMode(useGpsDistance = false, manualFinalOdometerKm = finalOdometerKm)
    }

    fun finishJourneyWithMode(useGpsDistance: Boolean, manualFinalOdometerKm: Double?) {
        val driverId = uiState.value.driver?.id ?: return
        viewModelScope.launch {
            applyFeedback(
                operationsRepository.finishJourneyWithMode(
                    driverId = driverId,
                    useGpsDistance = useGpsDistance,
                    manualFinalOdometerKm = manualFinalOdometerKm
                )
            )
        }
    }

    fun updateManualOdometer(currentOdometerKm: Double) {
        val driverId = uiState.value.driver?.id ?: return
        viewModelScope.launch {
            applyFeedback(
                operationsRepository.updateJourneyManualOdometer(
                    driverId = driverId,
                    currentOdometerKm = currentOdometerKm
                )
            )
        }
    }

    fun correctJourneyOdometer(journeyId: Long, startOdometerKm: Double, endOdometerKm: Double) {
        val driverId = uiState.value.driver?.id ?: return
        viewModelScope.launch {
            applyFeedback(
                operationsRepository.correctJourneyOdometer(
                    driverId = driverId,
                    journeyId = journeyId,
                    startOdometerKm = startOdometerKm,
                    endOdometerKm = endOdometerKm
                )
            )
        }
    }

    fun setGpsJourneyTracking(enabled: Boolean) {
        viewModelScope.launch {
            operationsRepository.updateOverlayRobotConfig { curr ->
                curr.copy(useGpsJourneyTracking = enabled)
            }
        }
    }

    fun registerExpense(
        category: ExpenseCategory,
        amountBrl: Double,
        description: String
    ) {
        val driverId = uiState.value.driver?.id ?: return
        viewModelScope.launch {
            applyFeedback(
                operationsRepository.registerExpense(
                    driverId = driverId,
                    category = category,
                    amountBrl = amountBrl,
                    description = description
                )
            )
        }
    }

    fun deleteExpense(expenseId: Long) {
        viewModelScope.launch {
            applyFeedback(operationsRepository.deleteExpense(expenseId))
        }
    }

    fun registerFueling(
        liters: Double,
        totalPaid: Double,
        odometerKm: Double?,
        fuelType: String,
        stationName: String,
        timestampMillis: Long,
        isElectricCharge: Boolean = false
    ) {
        val driverId = uiState.value.driver?.id ?: return
        viewModelScope.launch {
            applyFeedback(
                operationsRepository.registerFueling(
                    driverId = driverId,
                    liters = liters,
                    totalPaid = totalPaid,
                    odometerKm = odometerKm,
                    fuelType = fuelType,
                    stationName = stationName,
                    timestampMillis = timestampMillis,
                    isElectricCharge = isElectricCharge
                )
            )
        }
    }

    fun markNotificationsRead() {
        val driverId = uiState.value.driver?.id ?: return
        viewModelScope.launch {
            operationsRepository.markAllNotificationsRead(driverId)
        }
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    private fun applyFeedback(result: OperationFeedback) {
        _feedback.value = when (result) {
            is OperationFeedback.Success -> result.message to false
            is OperationFeedback.Error -> result.message to true
        }
    }

    fun unlockRobot() {
        val unlocked = robotRuntimeController.forceUnlock("Destravado manualmente na tela inicial")
        if (unlocked) {
            // Destravar é ação explícita: o bot volta ligado para capturar a
            // próxima oferta em vez de ficar em OFF.
            viewModelScope.launch {
                operationsRepository.updateOverlayRobotConfig { it.copy(autoAcceptEnabled = true) }
            }
        }
        _feedback.value = if (unlocked) {
            "Bot destravado e ativado. Monitorando novas corridas." to false
        } else {
            "O robô já está livre." to false
        }
    }

    class Factory(
        private val authRepository: AuthRepository,
        private val operationsRepository: DriverOperationsRepository,
        private val routeCalculatorService: FreeRouteCalculatorService = FreeRouteCalculatorService(),
        private val liveGpsTelemetryFlow: StateFlow<LiveGpsTelemetry> = MutableStateFlow(LiveGpsTelemetry()),
        private val robotRuntimeController: RobotRuntimeController = RobotRuntimeController
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(
                authRepository = authRepository,
                operationsRepository = operationsRepository,
                routeCalculatorService = routeCalculatorService,
                liveGpsTelemetryFlow = liveGpsTelemetryFlow,
                robotRuntimeController = robotRuntimeController
            ) as T
        }
    }
}
