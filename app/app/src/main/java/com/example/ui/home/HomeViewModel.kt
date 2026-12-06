package com.example.ui.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.location.DriverLocationHelper
import com.example.core.location.LiveGpsTelemetry
import com.example.core.network.FreeRouteCalculatorService
import com.example.core.network.RouteCalculationResult
import com.example.core.security.BiometricAuthHelper
import com.example.core.security.BiometricHardwareStatus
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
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
    val shouldOfferBiometricPrompt: Boolean = false,
    val serverConnectivity: ServerConnectivityUiState = ServerConnectivityUiState(),
    val routeCalculator: RouteCalculatorUiState = RouteCalculatorUiState(),
    val robotRuntime: RobotRuntimeState = RobotRuntimeState(),
    val todayRideMinutes: Int = 0,
    val feedbackMessage: String? = null,
    val feedbackIsError: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val authRepository: AuthRepository,
    private val operationsRepository: DriverOperationsRepository,
    private val biometricAuthHelper: BiometricAuthHelper,
    private val routeCalculatorService: FreeRouteCalculatorService = FreeRouteCalculatorService(),
    private val liveGpsTelemetryFlow: StateFlow<LiveGpsTelemetry> = MutableStateFlow(LiveGpsTelemetry()),
    private val robotRuntimeController: RobotRuntimeController = RobotRuntimeController
) : ViewModel() {

    private val _feedback = MutableStateFlow<Pair<String, Boolean>?>(null)
    private val _biometricPromptDismissed = MutableStateFlow(false)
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
                authRepository.isBiometricEnabledFlow,
                operationsRepository.observeOverlayRobotConfig(),
                _useRealGoalMetrics,
                _feedback,
                _biometricPromptDismissed,
                _serverConnectivity,
                _routeCalculator,
                liveGpsTelemetryFlow
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                HomeMetaBundle(
                    notifications = values[0] as List<NotificationEntity>,
                    unreadCount = values[1] as Int,
                    bioEnabled = values[2] as Boolean,
                    overlayConfig = values[3] as RideEvaluationConfig,
                    useRealGoals = values[4] as Boolean,
                    feedback = values[5] as Pair<String, Boolean>?,
                    dismissedBio = values[6] as Boolean,
                    serverConnectivity = values[7] as ServerConnectivityUiState,
                    routeCalculator = values[8] as RouteCalculatorUiState,
                    liveGpsTelemetry = values[9] as LiveGpsTelemetry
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

                val offerBio = !meta.bioEnabled && !meta.dismissedBio &&
                    biometricAuthHelper.checkHardwareStatus() == BiometricHardwareStatus.AVAILABLE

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
                    shouldOfferBiometricPrompt = offerBio,
                    serverConnectivity = meta.serverConnectivity,
                    routeCalculator = meta.routeCalculator,
                    robotRuntime = runtimeState,
                    todayRideMinutes = todayRideMins,
                    feedbackMessage = meta.feedback?.first,
                    feedbackIsError = meta.feedback?.second ?: false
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
        val bioEnabled: Boolean,
        val overlayConfig: RideEvaluationConfig,
        val useRealGoals: Boolean,
        val feedback: Pair<String, Boolean>?,
        val dismissedBio: Boolean,
        val serverConnectivity: ServerConnectivityUiState,
        val routeCalculator: RouteCalculatorUiState,
        val liveGpsTelemetry: LiveGpsTelemetry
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
                detailMessage = "Configure a URL HTTPS do seu túnel local em Configurações > Sistema.",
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
                val syncFeedback = operationsRepository.syncMuralAndNotifications(driverId)
                if (syncFeedback is OperationFeedback.Success) {
                    _feedback.value = syncFeedback.message to false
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
            operationsRepository.updateOverlayRobotConfig { curr ->
                curr.copy(
                    monthlyGoalBrl = monthlyGoalBrl,
                    plannedWorkDaysPerMonth = clampedDays,
                    dailyGoalBrl = monthlyGoalBrl / clampedDays.toDouble(),
                    enableGoalCarryover = enableCarryover
                )
            }
            _feedback.value = "Metas financeiras e diluição automática salvas." to false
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
        }
    }

    fun resumeJourney() {
        val driverId = uiState.value.driver?.id ?: return
        viewModelScope.launch {
            applyFeedback(operationsRepository.resumeJourney(driverId))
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

    fun enableBiometricsAfterLogin() {
        viewModelScope.launch {
            val ok = authRepository.setBiometricEnabled(true)
            _feedback.value = if (ok) {
                "Autenticação biométrica ativada para próximos acessos." to false
            } else {
                "Não foi possível habilitar biometria sem sessão ativa." to true
            }
        }
    }

    fun dismissBiometricOffer() {
        _biometricPromptDismissed.value = true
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
        _feedback.value = if (unlocked) {
            "Bot destravado. Ative o bot para aceitar novas corridas." to false
        } else {
            "O robô já está livre. Ative o bot para aceitar novas corridas." to false
        }
    }

    class Factory(
        private val authRepository: AuthRepository,
        private val operationsRepository: DriverOperationsRepository,
        private val biometricAuthHelper: BiometricAuthHelper,
        private val routeCalculatorService: FreeRouteCalculatorService = FreeRouteCalculatorService(),
        private val liveGpsTelemetryFlow: StateFlow<LiveGpsTelemetry> = MutableStateFlow(LiveGpsTelemetry()),
        private val robotRuntimeController: RobotRuntimeController = RobotRuntimeController
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(
                authRepository = authRepository,
                operationsRepository = operationsRepository,
                biometricAuthHelper = biometricAuthHelper,
                routeCalculatorService = routeCalculatorService,
                liveGpsTelemetryFlow = liveGpsTelemetryFlow,
                robotRuntimeController = robotRuntimeController
            ) as T
        }
    }
}
