package com.example.ui.sections

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.ai.AiMapsHotspotsReport
import com.example.core.ai.AiOperationResult
import com.example.core.ai.RodaNorteGeminiAiService
import com.example.core.location.DriverLocationHelper
import com.example.core.location.GoogleFirstGeocoder
import com.example.core.network.AiOfferExtractionDto
import com.example.core.network.FreeRouteCalculatorService
import com.example.core.network.GeoPoint
import com.example.core.network.LocalEventNewsItem
import com.example.core.network.RouteCalculationResult
import com.example.core.network.WeatherAndEventsService
import com.example.core.security.DriverProfile
import com.example.data.local.CaptureSource
import com.example.data.local.ExpenseCategory
import com.example.data.local.ExpenseEntity
import com.example.data.local.FuelingEntity
import com.example.data.local.JourneyEntity
import com.example.data.local.JourneyStatus
import com.example.data.local.MaintenanceCategory
import com.example.data.local.MaintenanceItemEntity
import com.example.data.local.MaintenanceLogEntity
import com.example.data.local.MapZoneEntity
import com.example.data.local.MuralPostEntity
import com.example.data.local.NeighborhoodRuleEntity
import com.example.data.local.NotificationEntity
import com.example.data.local.RideEntity
import com.example.data.local.RidePlatform
import com.example.data.local.VehicleProfileEntity
import com.example.data.local.VehiclePropulsionType
import com.example.data.repository.AuthRepository
import com.example.data.repository.DetectedOfferOutcome
import com.example.data.repository.DriverOperationsRepository
import com.example.data.repository.OperationFeedback
import com.example.domain.financial.DriverHeatmapAnalyticsEngine
import com.example.domain.financial.DriverHeatmapReport
import com.example.domain.financial.FinanceDashboardAggregator
import com.example.domain.financial.FinanceDashboardSummary
import com.example.domain.financial.FinancePeriodFilter
import com.example.domain.financial.HeatmapMetricMode
import com.example.domain.financial.HeatmapPeriodFilter
import com.example.domain.financial.MonthCalendarReport
import com.example.domain.financial.MonthlyGoalAnalytics
import com.example.domain.financial.PerformanceCalendarEngine
import com.example.domain.financial.PeriodMetricsSummary
import com.example.domain.financial.VehicleIndicators
import com.example.domain.maintenance.MaintenanceSummary
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.OfferGateResult
import com.example.domain.rides.ParsedRideOffer
import com.example.domain.rides.PlatformBotMode
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RideRecordState
import com.example.domain.rides.RobotRuntimeController
import com.example.domain.rides.RobotRuntimeState
import com.example.service.RodaNorteOverlayService
import com.example.ui.components.AiAnalyticsUiState
import com.example.ui.components.HourlyEarningsPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MetricsPeriod(val label: String, val days: Int) {
    DAILY("Hoje", 1),
    WEEKLY("7 dias", 7),
    MONTHLY("30 dias", 30)
}

data class DailyChartBar(
    val dayLabel: String,
    val netEarningsBrl: Double,
    val estimatedCostBrl: Double
)

data class MapsHotspotsUiState(
    val isLoading: Boolean = false,
    val report: AiMapsHotspotsReport? = null,
    val errorMessage: String? = null
)

data class SectionsUiState(
    val driver: DriverProfile? = null,
    val selectedPeriod: MetricsPeriod = MetricsPeriod.DAILY,
    val showRealMetricsMode: Boolean = true,
    val hasOpenJourney: Boolean = false,
    val periodMetrics: PeriodMetricsSummary? = null,
    val monthlyAnalytics: MonthlyGoalAnalytics? = null,
    val calendarReport: MonthCalendarReport? = null,
    val heatmapReport: DriverHeatmapReport? = null,
    val mapsHotspotsState: MapsHotspotsUiState = MapsHotspotsUiState(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val fuelings: List<FuelingEntity> = emptyList(),
    val radarState: RadarUiState = RadarUiState(),
    val calendarMonthOffset: Int = 0,
    val selectedCalendarDay: Int = com.example.core.time.RodaTime.dayOfMonth(System.currentTimeMillis()),
    val vehicleIndicators: VehicleIndicators = VehicleIndicators(null, null, null, null, null),
    val maintenanceSummary: MaintenanceSummary = MaintenanceSummary(0.0, 0.0, null, 0, 0, emptyList()),
    val maintenanceItems: List<MaintenanceItemEntity> = emptyList(),
    val maintenanceLogs: List<MaintenanceLogEntity> = emptyList(),
    val comparisonDeltaPct: Double? = null,
    val dailyChartBars: List<DailyChartBar> = emptyList(),
    val hourlyEarningsPoints: List<HourlyEarningsPoint> = emptyList(),
    val aiAnalyticsState: AiAnalyticsUiState = AiAnalyticsUiState(),
    val rides: List<RideEntity> = emptyList(),
    val registeredRides: List<RideEntity> = emptyList(),
    val touchedRides: List<RideEntity> = emptyList(),
    /** Inicio do dia/turno exibido em Corridas. Fechar o turno avanca essa marca. */
    val dayViewStartMillis: Long = 0L,
    val neighborhoodRules: List<NeighborhoodRuleEntity> = emptyList(),
    val mapZones: List<MapZoneEntity> = emptyList(),
    val overlayRobotConfig: RideEvaluationConfig = RideEvaluationConfig(),
    val robotRuntime: RobotRuntimeState = RobotRuntimeState(),
    val latestDetectedOutcome: DetectedOfferOutcome? = null,
    val muralPosts: List<MuralPostEntity> = emptyList(),
    val notifications: List<NotificationEntity> = emptyList(),
    val vehicleProfile: VehicleProfileEntity? = null,
    val configuredHttpsUrl: String = "",
    val isOnline: Boolean = true,
    val isSyncingMural: Boolean = false,
    val feedbackMessage: String? = null,
    val feedbackIsError: Boolean = false,
    /** Filtro e resumo do dashboard financeiro (sub-aba Resumo). */
    val financePeriod: FinancePeriodFilter = FinancePeriodFilter.HOJE,
    val financeDashboard: FinanceDashboardSummary? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class AppSectionsViewModel(
    private val authRepository: AuthRepository,
    private val operationsRepository: DriverOperationsRepository,
    private val routeCalculatorService: FreeRouteCalculatorService = FreeRouteCalculatorService(),
    private val weatherAndEventsService: WeatherAndEventsService = WeatherAndEventsService(routeCalculatorService),
    private val geminiAiService: RodaNorteGeminiAiService = RodaNorteGeminiAiService(),
    private val _robotRuntimeController: RobotRuntimeController = RobotRuntimeController
) : ViewModel() {

    val robotRuntimeController: RobotRuntimeController get() = _robotRuntimeController

    init {
        // Logos das plataformas: busca ao abrir a tela para refletir o painel.
        viewModelScope.launch { operationsRepository.refreshPlatformLogos() }
        // Log avançado do robô persistente: restaura o salvo e grava cada mudança.
        viewModelScope.launch {
            runCatching { _robotRuntimeController.restoreEvents(operationsRepository.loadRobotLog()) }
        }
        viewModelScope.launch {
            _robotRuntimeController.state
                .map { it.captureEvents }
                .distinctUntilChangedBy { events -> events.map { it.id } }
                .collect { events -> runCatching { operationsRepository.saveRobotLog(events) } }
        }
    }

    fun clearRobotLog() {
        _robotRuntimeController.clearEvents()
        viewModelScope.launch { runCatching { operationsRepository.saveRobotLog(emptyList()) } }
    }

    private val _selectedPeriod = MutableStateFlow(MetricsPeriod.DAILY)
    private val _financePeriod = MutableStateFlow(FinancePeriodFilter.HOJE)
    private val _showRealMetricsMode = MutableStateFlow(true)
    private val _calendarMonthOffset = MutableStateFlow(0)
    private val _selectedCalendarDay = MutableStateFlow(
        com.example.core.time.RodaTime.dayOfMonth(System.currentTimeMillis())
    )
    private val _heatmapPeriod = MutableStateFlow(HeatmapPeriodFilter.MES)
    private val _heatmapMetricMode = MutableStateFlow(HeatmapMetricMode.PER_HOUR)
    private val _radarState = MutableStateFlow(RadarUiState())
    private val _aiAnalyticsState = MutableStateFlow(AiAnalyticsUiState())
    private val _mapsHotspotsState = MutableStateFlow(MapsHotspotsUiState())
    private val _isSyncingMural = MutableStateFlow(false)
    private val _latestDetectedOutcome = MutableStateFlow<DetectedOfferOutcome?>(null)
    private val _feedback = MutableStateFlow<Pair<String, Boolean>?>(null)

    /**
     * Feedback "Salvo" do autosave (Fases D+E): instante (millis) da última
     * gravação concluída de configuração/veículo/metas/dias, ou `null` se
     * nada foi salvo nesta sessão. A tela observa e mostra "✓ Salvo" por
     * ~2s a cada valor novo; erro continua indo pelo feedback existente.
     */
    private val _savedTick = MutableStateFlow<Long?>(null)
    val savedTick: StateFlow<Long?> = _savedTick

    private fun markSaved() {
        val now = System.currentTimeMillis()
        // Monotônico: duas gravações no mesmo milissegundo ainda geram
        // valor novo para a tela reagir.
        _savedTick.value = maxOf(now, (_savedTick.value ?: 0L) + 1L)
    }

    private val calendarEngine = PerformanceCalendarEngine(operationsRepository.financialEngine)
    private val financeDashboardAggregator =
        FinanceDashboardAggregator(operationsRepository.financialEngine)
    private val heatmapEngine = DriverHeatmapAnalyticsEngine()
    private var cachedFuelings: List<FuelingEntity> = emptyList()

    val uiState: StateFlow<SectionsUiState> = authRepository.activeSessionFlow
        .flatMapLatest { session ->
            val driver = session?.driver ?: return@flatMapLatest flowOf(SectionsUiState())
            val driverId = driver.id
            val baseFlow = combine(
                operationsRepository.observeRides(driverId),
                operationsRepository.observeJourneys(driverId),
                operationsRepository.observeFuelings(driverId),
                operationsRepository.observeVehicleProfile(driverId),
                operationsRepository.observeMuralPosts(),
                operationsRepository.observeNotifications(driverId),
                operationsRepository.observeNeighborhoodRules(),
                operationsRepository.observeOverlayRobotConfig(),
                operationsRepository.observeDayViewStartMillis(driverId)
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                val rides = values[0] as List<RideEntity>
                @Suppress("UNCHECKED_CAST")
                val journeys = values[1] as List<JourneyEntity>
                @Suppress("UNCHECKED_CAST")
                val fuelings = values[2] as List<FuelingEntity>
                val vehicleProfile = values[3] as VehicleProfileEntity?
                @Suppress("UNCHECKED_CAST")
                val mural = values[4] as List<MuralPostEntity>
                @Suppress("UNCHECKED_CAST")
                val notifications = values[5] as List<NotificationEntity>
                @Suppress("UNCHECKED_CAST")
                val rules = values[6] as List<NeighborhoodRuleEntity>
                val config = values[7] as RideEvaluationConfig
                val dayStart = values[8] as Long
                BaseDataBundle(
                    rides, journeys, fuelings, vehicleProfile, mural, notifications, rules,
                    config, dayStart
                )
            }

            val prefsFlow = combine(
                authRepository.configuredHttpsBaseUrlFlow,
                authRepository.isOnlineFlow,
                _selectedPeriod,
                _showRealMetricsMode,
                _isSyncingMural,
                _latestDetectedOutcome,
                _feedback,
                _calendarMonthOffset,
                _selectedCalendarDay,
                _financePeriod
            ) { values ->
                PrefsBundle(
                    httpsUrl = values[0] as String,
                    isOnline = values[1] as Boolean,
                    period = values[2] as MetricsPeriod,
                    showRealMode = values[3] as Boolean,
                    syncingMural = values[4] as Boolean,
                    detectedOutcome = values[5] as DetectedOfferOutcome?,
                    feedback = @Suppress("UNCHECKED_CAST") (values[6] as Pair<String, Boolean>?),
                    calendarMonthOffset = values[7] as Int,
                    selectedCalendarDay = values[8] as Int,
                    financePeriod = values[9] as FinancePeriodFilter
                )
            }

            val maintenanceFlow = combine(
                operationsRepository.observeMaintenanceItems(driverId),
                operationsRepository.observeMaintenanceLogs(driverId),
                operationsRepository.observeExpenses(driverId),
                operationsRepository.observeMapZones()
            ) { items, logs, expenses, mapZones ->
                MaintenanceBundle(items = items, logs = logs, expenses = expenses, mapZones = mapZones)
            }

            val analyticsUiFlow = combine(
                _heatmapPeriod,
                _heatmapMetricMode,
                _radarState,
                _aiAnalyticsState,
                _mapsHotspotsState
            ) { hp, hm, radar, aiAnalytics, mapsHotspots ->
                AnalyticsUiBundle(hp, hm, radar, aiAnalytics, mapsHotspots)
            }

            combine(
                baseFlow,
                maintenanceFlow,
                prefsFlow,
                analyticsUiFlow,
                robotRuntimeController.state
            ) { base, maint, prefs, extra, runtimeState ->
                val heatmapPeriod = extra.heatmapPeriod
                val heatmapMetricMode = extra.heatmapMetricMode
                val rawRadar = extra.radar
                val aiAnalytics = extra.aiAnalytics
                cachedFuelings = base.fuelings
                val registeredRides = base.rides.filter { it.rideState != RideRecordState.TOCADA.name }
                val touchedRides = base.rides.filter { it.rideState == RideRecordState.TOCADA.name }

                val now = System.currentTimeMillis()
                val dayStart = operationsRepository.financialEngine.startOfTodayMillis(now)
                val cutoffMillis = if (prefs.period == MetricsPeriod.DAILY) {
                    dayStart
                } else {
                    com.example.core.time.RodaTime.rollingDaysStartMillis(prefs.period.days, now)
                }

                val periodRides = registeredRides.filter { it.timestampMillis >= cutoffMillis }
                val periodJourneys = base.journeys.filter { it.startedAtMillis >= cutoffMillis }
                val periodExpenses = maint.expenses.filter { it.timestampMillis >= cutoffMillis }
                val metrics = operationsRepository.financialEngine.calculatePeriodMetrics(
                    label = prefs.period.label,
                    rides = periodRides,
                    journeys = periodJourneys,
                    fuelings = base.fuelings,
                    vehicleProfile = base.vehicleProfile,
                    costConfig = base.config,
                    nowMillis = now,
                    expenses = periodExpenses
                )

                val financeDashboard = financeDashboardAggregator.aggregate(
                    period = prefs.financePeriod,
                    rides = registeredRides,
                    journeys = base.journeys,
                    fuelings = base.fuelings,
                    vehicleProfile = base.vehicleProfile,
                    costConfig = base.config,
                    expenses = maint.expenses,
                    nowMillis = now
                )

                val monthlyAnalytics = operationsRepository.monthlyGoalEngine.calculate(
                    allRegisteredRides = registeredRides,
                    allJourneys = base.journeys,
                    config = base.config,
                    useRealMode = prefs.showRealMode,
                    nowMillis = now,
                    dayStartMillis = base.dayViewStartMillis
                )

                val calendarReport = calendarEngine.buildMonthReport(
                    monthOffsetFromCurrent = prefs.calendarMonthOffset,
                    allRegisteredRides = registeredRides,
                    allJourneys = base.journeys,
                    fuelings = base.fuelings,
                    vehicleProfile = base.vehicleProfile,
                    config = base.config,
                    useRealMode = prefs.showRealMode,
                    nowMillis = now,
                    expenses = maint.expenses
                )
                val clampedDay = prefs.selectedCalendarDay.coerceIn(1, calendarReport.days.size.coerceAtLeast(1))

                val heatmapReport = heatmapEngine.calculate(
                    allRides = base.rides,
                    neighborhoodRules = base.rules,
                    period = heatmapPeriod,
                    metricMode = heatmapMetricMode,
                    nowMillis = now
                )

                val vehicleIndicators = operationsRepository.financialEngine.calculateVehicleIndicators(
                    fuelings = base.fuelings,
                    vehicleProfile = base.vehicleProfile,
                    fallbackFuelPricePerL = base.config.referenceFuelPriceBrl
                )

                val maintenanceSummary = operationsRepository.maintenanceEngine.evaluate(
                    items = maint.items,
                    logs = maint.logs,
                    vehicleProfile = base.vehicleProfile,
                    journeys = base.journeys
                )

                val prevStart = com.example.core.time.RodaTime.addDaysMillis(cutoffMillis, -prefs.period.days)
                val prevRides = registeredRides.filter { it.timestampMillis in prevStart until cutoffMillis }
                val prevNet = prevRides.sumOf { it.netPlatformAmount }
                val deltaPct = if (prevNet > 0.0 && metrics.netRideEarningsBrl > 0.0) {
                    ((metrics.netRideEarningsBrl - prevNet) / prevNet) * 100.0
                } else {
                    null
                }

                val bars = buildDailyChartBars(
                    rides = registeredRides,
                    journeys = base.journeys,
                    expenses = maint.expenses,
                    fuelings = base.fuelings,
                    vehicleProfile = base.vehicleProfile,
                    costConfig = base.config,
                    nowMillis = now
                )
                val hourlyPoints = buildHourlyEarningsPoints(periodRides)
                val hasOpen = base.journeys.any {
                    it.status == JourneyStatus.ACTIVE.name || it.status == JourneyStatus.PAUSED.name
                }

                val effectiveRadar = rawRadar.copy(
                    activeCity = driver.city.ifBlank { "Ji-Paraná - RO" },
                    detectedAddress = driver.lastDetectedAddress.ifBlank { rawRadar.detectedAddress }
                )

                SectionsUiState(
                    driver = driver,
                    selectedPeriod = prefs.period,
                    showRealMetricsMode = prefs.showRealMode,
                    hasOpenJourney = hasOpen,
                    periodMetrics = metrics,
                    monthlyAnalytics = monthlyAnalytics,
                    calendarReport = calendarReport,
                    heatmapReport = heatmapReport,
                    mapsHotspotsState = extra.mapsHotspots,
                    expenses = maint.expenses,
                    fuelings = base.fuelings,
                    radarState = effectiveRadar,
                    calendarMonthOffset = prefs.calendarMonthOffset,
                    selectedCalendarDay = clampedDay,
                    vehicleIndicators = vehicleIndicators,
                    maintenanceSummary = maintenanceSummary,
                    maintenanceItems = maint.items,
                    maintenanceLogs = maint.logs,
                    comparisonDeltaPct = deltaPct,
                    dailyChartBars = bars,
                    hourlyEarningsPoints = hourlyPoints,
                    aiAnalyticsState = aiAnalytics,
                    rides = registeredRides,
                    registeredRides = registeredRides,
                    touchedRides = touchedRides,
                    dayViewStartMillis = base.dayViewStartMillis,
                    neighborhoodRules = base.rules,
                    mapZones = maint.mapZones,
                    overlayRobotConfig = base.config,
                    robotRuntime = runtimeState,
                    latestDetectedOutcome = prefs.detectedOutcome,
                    muralPosts = base.mural,
                    notifications = base.notifications,
                    vehicleProfile = base.vehicleProfile,
                    configuredHttpsUrl = prefs.httpsUrl,
                    isOnline = prefs.isOnline,
                    isSyncingMural = prefs.syncingMural,
                    feedbackMessage = prefs.feedback?.first,
                    feedbackIsError = prefs.feedback?.second ?: false,
                    financePeriod = prefs.financePeriod,
                    financeDashboard = financeDashboard
                )
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = SectionsUiState()
        )

    private data class BaseDataBundle(
        val rides: List<RideEntity>,
        val journeys: List<JourneyEntity>,
        val fuelings: List<FuelingEntity>,
        val vehicleProfile: VehicleProfileEntity?,
        val mural: List<MuralPostEntity>,
        val notifications: List<NotificationEntity>,
        val rules: List<NeighborhoodRuleEntity>,
        val config: RideEvaluationConfig,
        val dayViewStartMillis: Long = 0L
    )

    private data class MaintenanceBundle(
        val items: List<MaintenanceItemEntity>,
        val logs: List<MaintenanceLogEntity>,
        val expenses: List<ExpenseEntity>,
        val mapZones: List<MapZoneEntity> = emptyList()
    )

    private data class PrefsBundle(
        val httpsUrl: String,
        val isOnline: Boolean,
        val period: MetricsPeriod,
        val showRealMode: Boolean,
        val syncingMural: Boolean,
        val detectedOutcome: DetectedOfferOutcome?,
        val feedback: Pair<String, Boolean>?,
        val calendarMonthOffset: Int,
        val selectedCalendarDay: Int,
        val financePeriod: FinancePeriodFilter
    )

    private data class AnalyticsUiBundle(
        val heatmapPeriod: HeatmapPeriodFilter,
        val heatmapMetricMode: HeatmapMetricMode,
        val radar: RadarUiState,
        val aiAnalytics: AiAnalyticsUiState,
        val mapsHotspots: MapsHotspotsUiState
    )

    private fun buildHourlyEarningsPoints(rides: List<RideEntity>): List<HourlyEarningsPoint> {
        val buckets = DoubleArray(6) { 0.0 }
        val labels = listOf("00h", "04h", "08h", "12h", "16h", "20h")
        rides.forEach { ride ->
            val hour = com.example.core.time.RodaTime.hourOfDay(ride.timestampMillis)
            val idx = (hour / 4).coerceIn(0, 5)
            buckets[idx] += ride.netPlatformAmount
        }
        return labels.mapIndexed { idx, label ->
            HourlyEarningsPoint(hourLabel = label, amountBrl = buckets[idx])
        }
    }

    private fun buildDailyChartBars(
        rides: List<RideEntity>,
        journeys: List<JourneyEntity>,
        expenses: List<ExpenseEntity>,
        fuelings: List<FuelingEntity>,
        vehicleProfile: VehicleProfileEntity?,
        costConfig: RideEvaluationConfig,
        nowMillis: Long
    ): List<DailyChartBar> {
        if (rides.isEmpty() && journeys.isEmpty() && expenses.isEmpty()) return emptyList()
        val todayStart = operationsRepository.financialEngine.startOfTodayMillis(nowMillis)

        return (6 downTo 0).map { offset ->
            val start = com.example.core.time.RodaTime.addDaysMillis(todayStart, -offset)
            val end = com.example.core.time.RodaTime.addDaysMillis(start, 1)
            val dayRides = rides.filter { it.timestampMillis in start until end }
            val dayJourneys = journeys.filter { it.startedAtMillis in start until end }
            val dayExpenses = expenses.filter { it.timestampMillis in start until end }
            val dayEndRef = minOf(nowMillis, end)
            val daySummary = operationsRepository.financialEngine.calculatePeriodMetrics(
                label = com.example.core.time.RodaTime.formatDayMonth(start),
                rides = dayRides,
                journeys = dayJourneys,
                fuelings = fuelings,
                vehicleProfile = vehicleProfile,
                costConfig = costConfig,
                nowMillis = dayEndRef,
                expenses = dayExpenses
            )
            DailyChartBar(
                dayLabel = daySummary.label,
                netEarningsBrl = daySummary.netRideEarningsBrl,
                estimatedCostBrl = daySummary.estimatedCostsBrl
            )
        }
    }

    fun selectPeriod(period: MetricsPeriod) {
        _selectedPeriod.value = period
    }

    fun selectFinancePeriod(filter: FinancePeriodFilter) {
        _financePeriod.value = filter
    }

    fun toggleRealMetricsMode(real: Boolean) {
        _showRealMetricsMode.value = real
    }

    fun selectCalendarDay(dayOfMonth: Int) {
        _selectedCalendarDay.value = dayOfMonth.coerceAtLeast(1)
    }

    fun selectPreviousCalendarDay() {
        val currentDay = _selectedCalendarDay.value
        if (currentDay > 1) {
            _selectedCalendarDay.value = currentDay - 1
        } else {
            val prevOffset = _calendarMonthOffset.value - 1
            val prevDays = com.example.core.time.RodaTime.daysInMonth(
                System.currentTimeMillis(),
                prevOffset
            )
            _calendarMonthOffset.value = prevOffset
            _selectedCalendarDay.value = prevDays
        }
    }

    fun selectNextCalendarDay() {
        val offset = _calendarMonthOffset.value
        val currentDay = _selectedCalendarDay.value
        val now = System.currentTimeMillis()
        if (offset == 0) {
            val todayDay = com.example.core.time.RodaTime.dayOfMonth(now)
            if (currentDay < todayDay) {
                _selectedCalendarDay.value = currentDay + 1
            }
            return
        }
        val displayedMonthStart = com.example.core.time.RodaTime.startOfMonthMillis(now, offset)
        val maxDayInMonth = com.example.core.time.RodaTime.daysInMonth(displayedMonthStart)
        if (currentDay < maxDayInMonth) {
            _selectedCalendarDay.value = currentDay + 1
        } else if (offset < 0) {
            _calendarMonthOffset.value = offset + 1
            _selectedCalendarDay.value = 1
        }
    }

    fun selectYesterdayCalendarDay() {
        val now = System.currentTimeMillis()
        val yesterday = com.example.core.time.RodaTime.addDaysMillis(now, -1)
        val monthDiff = (com.example.core.time.RodaTime.year(yesterday) - com.example.core.time.RodaTime.year(now)) * 12 +
            (com.example.core.time.RodaTime.monthZeroBased(yesterday) - com.example.core.time.RodaTime.monthZeroBased(now))
        _calendarMonthOffset.value = monthDiff
        _selectedCalendarDay.value = com.example.core.time.RodaTime.dayOfMonth(yesterday)
    }

    fun selectTodayCalendarDay() {
        _calendarMonthOffset.value = 0
        _selectedCalendarDay.value = com.example.core.time.RodaTime.dayOfMonth(System.currentTimeMillis())
    }

    fun previousCalendarMonth() {
        _calendarMonthOffset.value -= 1
        _selectedCalendarDay.value = 1
    }

    fun nextCalendarMonth() {
        if (_calendarMonthOffset.value < 0) {
            _calendarMonthOffset.value += 1
            _selectedCalendarDay.value = if (_calendarMonthOffset.value == 0) {
                com.example.core.time.RodaTime.dayOfMonth(System.currentTimeMillis())
            } else {
                1
            }
        }
    }

    fun updateDailyGoal(goalBrl: Double) {
        if (goalBrl <= 0.0) {
            _feedback.value = "Informe uma meta diária maior que zero." to true
            return
        }
        viewModelScope.launch {
            val result = operationsRepository.updateOverlayRobotConfig { curr ->
                val planned = curr.plannedWorkDaysPerMonth.coerceIn(1, 31)
                curr.copy(
                    dailyGoalBrl = goalBrl,
                    monthlyGoalBrl = goalBrl * planned
                )
            }
            if (result is OperationFeedback.Error) {
                applyFeedback(result)
            } else {
                markSaved()
                _feedback.value = "Meta diária e projeção mensal atualizadas." to false
            }
        }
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
                markSaved()
                _feedback.value = "Meta mensal e diluição automática salvas." to false
            }
        }
    }

    fun updateFullGoalConfig(
        monthlyGoalBrl: Double,
        plannedWorkDays: Int,
        enableCarryover: Boolean,
        targetPerKmBrl: Double,
        targetPerHourBrl: Double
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
                    // Pisos de R$/km e R$/h pertencem à central de Custos e
                    // Avaliação; salvar metas não pode sobrescrevê-los.
                )
            }
            if (result is OperationFeedback.Error) {
                applyFeedback(result)
            } else {
                markSaved()
                _feedback.value = "Metas diária, mensal e de diluição salvas." to false
            }
        }
    }

    /**
     * Dias trabalhados no mês (grupos 1 e 3 usam este mesmo método).
     * Fonte única: grava o DataStore canônico e o espelho Room na mesma
     * operação; a meta mensal fica e a diária recalcula pelos novos dias.
     * Autosave: sucesso é silencioso e sinalizado em [savedTick].
     */
    fun updatePlannedWorkDays(days: Int) {
        val clampedDays = days.coerceIn(1, 31)
        viewModelScope.launch {
            val result = operationsRepository.updatePlannedWorkDays(
                driverId = uiState.value.driver?.id,
                plannedWorkDays = clampedDays
            ) { curr ->
                curr.copy(dailyGoalBrl = curr.monthlyGoalBrl / clampedDays.toDouble())
            }
            if (result is OperationFeedback.Error) applyFeedback(result) else markSaved()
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

    fun registerRide(
        platform: RidePlatform,
        grossAmount: Double,
        platformFeeAmount: Double,
        distanceKm: Double,
        durationMinutes: Int,
        captureSource: CaptureSource,
        notes: String,
        pickupDistanceKm: Double = 0.0,
        originText: String = "",
        destinationText: String = ""
    ) {
        val state = uiState.value
        val driverId = state.driver?.id ?: return
        viewModelScope.launch {
            applyFeedback(
                operationsRepository.registerRide(
                    driverId = driverId,
                    platform = platform,
                    grossAmount = grossAmount,
                    platformFeeAmount = platformFeeAmount,
                    distanceKm = distanceKm,
                    durationMinutes = durationMinutes,
                    captureSource = captureSource,
                    notes = notes,
                    fuelings = cachedFuelings,
                    vehicleProfile = state.vehicleProfile,
                    pickupDistanceKm = pickupDistanceKm,
                    originText = originText,
                    destinationText = destinationText
                )
            )
        }
    }

    fun selectHeatmapPeriod(period: HeatmapPeriodFilter) {
        _heatmapPeriod.value = period
    }

    fun selectHeatmapMetricMode(mode: HeatmapMetricMode) {
        _heatmapMetricMode.value = mode
    }

    fun refreshRadar(
        cityOverride: String? = null,
        latOverride: Double? = null,
        lonOverride: Double? = null
    ) {
        val driver = uiState.value.driver
        val city = (cityOverride ?: driver?.city)?.takeIf { it.isNotBlank() } ?: "Ji-Paraná - RO"
        val lat = latOverride ?: driver?.focusLatitude
        val lon = lonOverride ?: driver?.focusLongitude

        viewModelScope.launch {
            _radarState.value = _radarState.value.copy(
                activeCity = city,
                isLoadingWeather = true,
                isLoadingEvents = true,
                weatherError = null,
                eventsError = null
            )

            // Dispara Clima (Open-Meteo) e Eventos/Shows (RSS Regional) em paralelo
            launch {
                weatherAndEventsService.fetchWeatherForCity(
                    cityLabel = city,
                    latitude = lat,
                    longitude = lon
                ).onSuccess { report ->
                    _radarState.value = _radarState.value.copy(
                        isLoadingWeather = false,
                        weather = report,
                        weatherError = null
                    )
                }.onFailure { err ->
                    _radarState.value = _radarState.value.copy(
                        isLoadingWeather = false,
                        weatherError = err.localizedMessage ?: "Não foi possível consultar a previsão do tempo."
                    )
                }
            }

            launch {
                weatherAndEventsService.fetchLocalEventsAndNews(city)
                    .onSuccess { items ->
                        val filterOn = _radarState.value.aiEventFilterEnabled
                        _radarState.value = _radarState.value.copy(
                            isLoadingEvents = false,
                            rawEvents = items,
                            events = if (filterOn) _radarState.value.events else items,
                            eventsError = null,
                            aiEventsFilterError = null
                        )
                        if (filterOn && items.isNotEmpty()) {
                            runAiEventsFilter(city, items)
                        } else if (!filterOn) {
                            _radarState.value = _radarState.value.copy(
                                isFilteringEventsWithAi = false,
                                events = items,
                                aiEventsHeadline = null,
                                aiEventsRemovedCount = 0
                            )
                        } else {
                            _radarState.value = _radarState.value.copy(
                                isFilteringEventsWithAi = false,
                                events = emptyList(),
                                aiEventsHeadline = "Nenhum evento encontrado na região no momento.",
                                aiEventsRemovedCount = 0
                            )
                        }
                    }
                    .onFailure { err ->
                        _radarState.value = _radarState.value.copy(
                            isLoadingEvents = false,
                            isFilteringEventsWithAi = false,
                            eventsError = err.localizedMessage ?: "Erro ao buscar agenda de eventos da região."
                        )
                    }
            }
        }
    }

    private suspend fun runAiEventsFilter(cityLabel: String, rawItems: List<LocalEventNewsItem>) {
        _radarState.value = _radarState.value.copy(
            isFilteringEventsWithAi = true,
            aiEventsFilterError = null
        )
        val currentHourLabel = com.example.core.time.RodaTime.formatTimeOnly(System.currentTimeMillis())
        when (val result = geminiAiService.filterDriverUsefulEvents(cityLabel, currentHourLabel, rawItems)) {
            is AiOperationResult.Success -> {
                _radarState.value = _radarState.value.copy(
                    isFilteringEventsWithAi = false,
                    events = result.data.filteredEvents,
                    aiEventsHeadline = result.data.headlineSummary,
                    aiEventsRemovedCount = result.data.removedCount,
                    aiEventsFilterError = null
                )
            }
            is AiOperationResult.Error -> {
                _radarState.value = _radarState.value.copy(
                    isFilteringEventsWithAi = false,
                    events = rawItems,
                    aiEventsFilterError = result.message
                )
            }
        }
    }

    fun toggleAiEventFilter(enabled: Boolean) {
        val current = _radarState.value
        _radarState.value = current.copy(aiEventFilterEnabled = enabled, aiEventsFilterError = null)
        if (!enabled) {
            _radarState.value = _radarState.value.copy(
                isFilteringEventsWithAi = false,
                events = current.rawEvents,
                aiEventsHeadline = null,
                aiEventsRemovedCount = 0
            )
        } else if (current.rawEvents.isNotEmpty()) {
            viewModelScope.launch {
                runAiEventsFilter(current.activeCity, current.rawEvents)
            }
        }
    }

    fun reRunAiEventFilter() {
        val current = _radarState.value
        if (current.rawEvents.isEmpty()) {
            refreshRadar()
            return
        }
        viewModelScope.launch {
            runAiEventsFilter(current.activeCity, current.rawEvents)
        }
    }

    fun generateAiDriverInsights() {
        if (_aiAnalyticsState.value.isLoading) return
        val snapshot = uiState.value
        val city = snapshot.driver?.city?.takeIf { it.isNotBlank() } ?: snapshot.radarState.activeCity
        val currentHourLabel = com.example.core.time.RodaTime.formatTimeOnly(System.currentTimeMillis())

        viewModelScope.launch {
            _aiAnalyticsState.value = _aiAnalyticsState.value.copy(
                isLoading = true,
                errorMessage = null
            )
            when (
                val res = geminiAiService.analyzeDriverPerformance(
                    cityLabel = city,
                    currentHourLabel = currentHourLabel,
                    metrics = snapshot.periodMetrics,
                    monthly = snapshot.monthlyAnalytics,
                    heatmap = snapshot.heatmapReport,
                    vehicleIndicators = snapshot.vehicleIndicators,
                    weather = snapshot.radarState.weather
                )
            ) {
                is AiOperationResult.Success -> {
                    _aiAnalyticsState.value = AiAnalyticsUiState(
                        isLoading = false,
                        report = res.data,
                        errorMessage = null
                    )
                }
                is AiOperationResult.Error -> {
                    _aiAnalyticsState.value = _aiAnalyticsState.value.copy(
                        isLoading = false,
                        errorMessage = res.message
                    )
                }
            }
        }
    }

    fun discoverGoogleMapsHotspots() {
        if (_mapsHotspotsState.value.isLoading) return
        val snapshot = uiState.value
        val city = snapshot.driver?.city?.takeIf { it.isNotBlank() } ?: snapshot.radarState.activeCity
        val currentHourLabel = com.example.core.time.RodaTime.formatTimeOnly(System.currentTimeMillis())
        val topNeighborhoods = snapshot.heatmapReport?.bestNeighborhoods?.map { it.name }.orEmpty()

        viewModelScope.launch {
            _mapsHotspotsState.value = _mapsHotspotsState.value.copy(
                isLoading = true,
                errorMessage = null
            )
            when (
                val res = geminiAiService.suggestGoogleMapsHotspots(
                    cityLabel = city,
                    currentHourLabel = currentHourLabel,
                    knownTopNeighborhoods = topNeighborhoods
                )
            ) {
                is AiOperationResult.Success -> {
                    _mapsHotspotsState.value = MapsHotspotsUiState(
                        isLoading = false,
                        report = res.data,
                        errorMessage = null
                    )
                }
                is AiOperationResult.Error -> {
                    _mapsHotspotsState.value = _mapsHotspotsState.value.copy(
                        isLoading = false,
                        errorMessage = res.message
                    )
                }
            }
        }
    }

    fun detectDriverLocationViaGps(context: Context) {
        if (_radarState.value.isDetectingGps) return
        viewModelScope.launch {
            _radarState.value = _radarState.value.copy(isDetectingGps = true)
            val coords = DriverLocationHelper.getBestCurrentCoordinates(context)
            if (coords == null) {
                _radarState.value = _radarState.value.copy(isDetectingGps = false)
                _feedback.value = "Não foi possível obter o GPS agora. Confirme se a Localização do aparelho está ligada." to true
                return@launch
            }
            val detected = DriverLocationHelper.reverseGeocodeNative(context, coords.latitude, coords.longitude)
                ?: routeCalculatorService.reverseGeocode(coords.latitude, coords.longitude)
            if (detected == null) {
                _radarState.value = _radarState.value.copy(isDetectingGps = false)
                _feedback.value = "GPS obtido (${"%.4f".format(coords.latitude)}, ${"%.4f".format(coords.longitude)}), mas sem rede para resolver o nome da cidade." to true
                return@launch
            }
            authRepository.updateDriverRegion(
                city = detected.cityStateLabel,
                latitude = detected.latitude,
                longitude = detected.longitude,
                detectedAddress = detected.bestOriginInput
            )
            _radarState.value = _radarState.value.copy(
                activeCity = detected.cityStateLabel,
                detectedAddress = detected.bestOriginInput,
                isDetectingGps = false
            )
            _feedback.value = "Cidade foco atualizada via GPS: ${detected.cityStateLabel}" to false
            refreshRadar(
                cityOverride = detected.cityStateLabel,
                latOverride = detected.latitude,
                lonOverride = detected.longitude
            )
        }
    }

    fun selectManualCity(cityLabel: String) {
        val clean = cityLabel.trim()
        if (clean.length < 2) return
        viewModelScope.launch {
            val resolved = routeCalculatorService.resolveCityCenter(clean)
            authRepository.updateDriverRegion(
                city = clean,
                latitude = resolved?.latitude,
                longitude = resolved?.longitude,
                detectedAddress = ""
            )
            _radarState.value = _radarState.value.copy(
                activeCity = clean,
                detectedAddress = ""
            )
            _feedback.value = "Região foco alterada para $clean." to false
            refreshRadar(
                cityOverride = clean,
                latOverride = resolved?.latitude,
                lonOverride = resolved?.longitude
            )
        }
    }

    suspend fun calculateRouteForAddresses(
        originAddress: String,
        destinationAddress: String
    ): RouteCalculationResult {
        val driver = uiState.value.driver
        val cityBias = driver?.city?.takeIf { it.isNotBlank() } ?: "Ji-Paraná, RO"
        return routeCalculatorService.calculateRoute(
            originAddress = originAddress,
            destinationAddress = destinationAddress,
            defaultCityBias = cityBias,
            focusLatitude = driver?.focusLatitude,
            focusLongitude = driver?.focusLongitude
        )
    }

    fun simulateOfferFromRawText(rawText: String) {
        val state = uiState.value
        val driverId = state.driver?.id ?: return
        if (!state.overlayRobotConfig.adminScreenCaptureAuthorized) {
            _feedback.value = "Captura de prints desativada pelo Painel ADM." to true
            return
        }
        val parsed = operationsRepository.rideTextParser.parseOffer(rawText)
        if (parsed == null) {
            _feedback.value = "Não foi possível identificar valor (R$) ou distância no texto." to true
            return
        }
        viewModelScope.launch {
            val outcome = operationsRepository.processDetectedOffer(
                driverId = driverId,
                offer = parsed,
                promoteImmediatelyIfRobotAccepts = true
            )
            _latestDetectedOutcome.value = outcome
            val msg = if (outcome.savedState == RideRecordState.REGISTRADA) {
                "Oferta lida (${outcome.evaluation.semaphoreGrade.label}) e aceita pelo robô em Registradas."
            } else {
                "Oferta lida (${outcome.evaluation.semaphoreGrade.label}) salva em Tocadas."
            }
            _feedback.value = msg to false
        }
    }

    fun simulateOfferStructured(
        platform: RidePlatform,
        fareBrl: Double,
        pickupKm: Double,
        tripKm: Double,
        durationMinutes: Int,
        originText: String,
        destinationText: String
    ) {
        val state = uiState.value
        val driverId = state.driver?.id ?: return
        if (!state.overlayRobotConfig.adminScreenCaptureAuthorized) {
            _feedback.value = "Captura de prints desativada pelo Painel ADM." to true
            return
        }
        if (fareBrl <= 0.0 || tripKm <= 0.0) {
            _feedback.value = "Informe valor e distância da corrida." to true
            return
        }
        viewModelScope.launch {
            val outcome = operationsRepository.processDetectedOffer(
                driverId = driverId,
                offer = ParsedRideOffer(
                    platform = platform,
                    fareBrl = fareBrl,
                    pickupDistanceKm = pickupKm.coerceAtLeast(0.0),
                    tripDistanceKm = tripKm,
                    durationMinutes = durationMinutes.coerceAtLeast(1),
                    originText = originText.trim(),
                    destinationText = destinationText.trim()
                ),
                promoteImmediatelyIfRobotAccepts = true
            )
            _latestDetectedOutcome.value = outcome
            _feedback.value = if (outcome.savedState == RideRecordState.REGISTRADA) {
                "Robô aprovou e registrou a corrida (${outcome.evaluation.semaphoreGrade.label})." to false
            } else {
                "Oferta detectada (${outcome.evaluation.semaphoreGrade.label}) salva em Tocadas." to false
            }
        }
    }

    fun dismissDetectedPreview() {
        _latestDetectedOutcome.value = null
    }

    fun acceptTouchedRide(rideId: Long) {
        viewModelScope.launch {
            val ride = uiState.value.touchedRides.firstOrNull { it.id == rideId }
                ?: uiState.value.rides.firstOrNull { it.id == rideId }
            val result = operationsRepository.acceptTouchedRide(rideId, autoAcceptedByRobot = false)
            applyFeedback(result)
            if (result is OperationFeedback.Success) {
                robotRuntimeController.beginRide(
                    platformId = ride?.platform?.lowercase().orEmpty(),
                    platformName = ride?.platform ?: "App",
                    fareBrl = ride?.grossAmount,
                    originText = ride?.originText.orEmpty(),
                    destinationText = ride?.destinationText.orEmpty()
                )
                operationsRepository.updateOverlayRobotConfig { it.copy(autoAcceptEnabled = false) }
            }
            _latestDetectedOutcome.value = null
        }
    }

    fun deleteRide(rideId: Long) {
        viewModelScope.launch {
            applyFeedback(operationsRepository.deleteRide(rideId))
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

    fun updateOverlayConfig(transform: (RideEvaluationConfig) -> RideEvaluationConfig) {
        viewModelScope.launch {
            val result = operationsRepository.updateOverlayRobotConfig(transform)
            // Sucesso é silencioso (salvamento automático) e sinalizado em
            // savedTick para o "✓ Salvo"; erro aparece no feedback.
            if (result is OperationFeedback.Error) applyFeedback(result) else markSaved()
        }
    }

    fun unlockRobot(reason: String = "Destravado manualmente no painel") {
        val unlocked = robotRuntimeController.forceUnlock(reason)
        if (unlocked) {
            // Destravar é ação explícita: bot volta ligado (bolha verde) para
            // capturar a próxima oferta, sem precisar religar na mão.
            updateOverlayConfig { it.copy(autoAcceptEnabled = true) }
        }
        _feedback.value = if (unlocked) {
            "Bot destravado e ativado. Monitorando novas ofertas." to false
        } else {
            "O robô já está livre." to false
        }
    }

    fun setFloatingBotBubbleEnabled(context: Context, enabled: Boolean) {
        viewModelScope.launch {
            val result = operationsRepository.updateOverlayRobotConfig {
                it.copy(floatingBotBubbleEnabled = enabled)
            }
            if (result is OperationFeedback.Error) {
                applyFeedback(result)
                return@launch
            }
            markSaved()
            RodaNorteOverlayService.syncFloatingBotBubble(context, enabled)
            _feedback.value = if (enabled) {
                "Bolha flutuante do robô ativada." to false
            } else {
                "Bolha flutuante do robô ocultada." to false
            }
        }
    }

    fun togglePlatformBotMode(platformId: String, mode: PlatformBotMode) {
        val cleanId = platformId.trim().lowercase()
        val label = PlatformCatalog.forId(cleanId)?.name ?: cleanId
        viewModelScope.launch {
            val result = operationsRepository.updateOverlayRobotConfig { curr ->
                val nextMap = curr.platformModeOverrides.toMutableMap().apply {
                    put(cleanId, mode)
                }
                curr.copy(platformModeOverrides = nextMap)
            }
            if (result is OperationFeedback.Error) {
                applyFeedback(result)
            } else {
                markSaved()
                _feedback.value = "$label definida para modo ${mode.label}." to false
            }
        }
    }

    fun toggleMonitoredPlatform(platformId: String) {
        val cleanId = platformId.trim().lowercase()
        val label = PlatformCatalog.forId(cleanId)?.name ?: cleanId
        viewModelScope.launch {
            var enabledNow = false
            val result = operationsRepository.updateOverlayRobotConfig { curr ->
                // Fase C: conjunto vazio antigo significa "todas"; desligar
                // uma plataforma não pode passar a monitorar só ela.
                enabledNow = !curr.isPlatformMonitored(cleanId)
                curr.withPlatformMonitored(cleanId, enabledNow)
            }
            if (result is OperationFeedback.Error) {
                applyFeedback(result)
                return@launch
            }
            markSaved()
            _feedback.value = if (enabledNow) {
                "$label ativado no Semáforo e Robô." to false
            } else {
                "$label desativado no Semáforo e Robô." to false
            }
        }
    }

    fun registerFuelingFromFinance(
        litersOrKwh: Double,
        totalPaidBrl: Double,
        odometerKm: Double?,
        fuelType: String,
        stationName: String,
        isElectricCharge: Boolean
    ) {
        val driverId = uiState.value.driver?.id ?: return
        viewModelScope.launch {
            applyFeedback(
                operationsRepository.registerFueling(
                    driverId = driverId,
                    liters = litersOrKwh,
                    totalPaid = totalPaidBrl,
                    odometerKm = odometerKm,
                    fuelType = fuelType,
                    stationName = stationName,
                    isElectricCharge = isElectricCharge
                )
            )
        }
    }

    fun deleteFueling(fuelingId: Long) {
        viewModelScope.launch {
            applyFeedback(operationsRepository.deleteFueling(fuelingId))
        }
    }

    suspend fun extractOfferWithAi(rawText: String): AiOfferExtractionDto? =
        operationsRepository.extractOfferWithAi(rawText)

    fun simulateOfferWithAutoGates(rawText: String, sourcePackage: String? = null) {
        val state = uiState.value
        val driverId = state.driver?.id ?: return
        if (!state.overlayRobotConfig.adminScreenCaptureAuthorized) {
            robotRuntimeController.recordCapture(
                platformName = PlatformCatalog.forPackage(sourcePackage)?.name ?: "Painel ADM",
                fareBrl = 0.0,
                totalKm = 0.0,
                durationMinutes = 0,
                etaEstimated = false,
                action = "BLOQUEADA_ADMIN",
                reason = "Captura de prints desativada pelo Painel ADM"
            )
            _feedback.value = "Captura de prints bloqueada pelo Painel ADM." to true
            return
        }
        if (robotRuntimeController.isBlockedByHardLock()) {
            _feedback.value = "Bloqueada pelo Hard-Lock! Destrave o robô antes de aceitar outra corrida." to true
            return
        }
        val nodes = rawText.split("\n", "|").map { it.trim() }.filter { it.isNotEmpty() }
        when (val gated = operationsRepository.rideTextParser.parseAndValidateAutoOffer(nodes, sourcePackage)) {
            is OfferGateResult.Rejected -> {
                robotRuntimeController.recordCapture(
                    platformName = PlatformCatalog.forPackage(sourcePackage)?.name ?: "Filtro Anti-Spam",
                    fareBrl = 0.0,
                    totalKm = 0.0,
                    durationMinutes = 0,
                    etaEstimated = false,
                    action = "BLOQUEADA_GATE",
                    reason = gated.reason
                )
                _feedback.value = "Bloqueada pelo filtro anti-falso-positivo: ${gated.reason}" to true
            }
            is OfferGateResult.Allowed -> {
                val spec = PlatformCatalog.forPackage(sourcePackage)
                    ?: PlatformCatalog.forPlatform(gated.offer.platform)
                // Carimba a plataforma do catálogo (spec.id), igual ao
                // serviço de acessibilidade: perfis de robô vinculados só
                // avaliam ofertas da própria plataforma. Sem spec, o motor
                // usa o fallback canônico a partir de offer.platform.
                val parsed = spec?.let { gated.offer.copy(platformId = it.id) } ?: gated.offer
                viewModelScope.launch {
                    val config = uiState.value.overlayRobotConfig
                    if (spec != null && !config.isPlatformMonitored(spec.id)) {
                        robotRuntimeController.recordCapture(
                            platformName = spec.name,
                            fareBrl = parsed.fareBrl,
                            totalKm = parsed.tripDistanceKm + parsed.pickupDistanceKm,
                            durationMinutes = parsed.durationMinutes,
                            etaEstimated = parsed.etaEstimated,
                            action = "BLOQUEADA_GATE",
                            reason = "${spec.name} desativado nas configurações do Semáforo"
                        )
                        _feedback.value = "${spec.name} está desativado no Semáforo de Valores." to true
                        return@launch
                    }
                    val mode = spec?.let { PlatformCatalog.effectiveMode(it, config.platformModeOverrides) }
                        ?: PlatformBotMode.MANUAL
                    val allowAuto = config.autoAcceptEnabled && mode == PlatformBotMode.AUTO
                    val outcome = operationsRepository.processDetectedOffer(
                        driverId = driverId,
                        offer = parsed,
                        promoteImmediatelyIfRobotAccepts = allowAuto
                    )
                    _latestDetectedOutcome.value = outcome
                    val latestRobotId = outcome.evaluation.robotId
                    if (allowAuto && outcome.evaluation.autoAcceptApproved && spec != null) {
                        robotRuntimeController.beginRide(spec.id, spec.name, parsed.fareBrl)
                        updateOverlayConfig { it.copy(autoAcceptEnabled = false) }
                        robotRuntimeController.recordCapture(
                            platformName = spec.name,
                            fareBrl = parsed.fareBrl,
                            totalKm = parsed.tripDistanceKm + parsed.pickupDistanceKm,
                            durationMinutes = parsed.durationMinutes,
                            etaEstimated = parsed.etaEstimated,
                            action = "AUTO_ACEITA",
                            reason = "Simulação auto-aceita com Hard-Lock ativado",
                            robotId = latestRobotId
                        )
                        _feedback.value = "Robô aprovou e travou em Hard-Lock (${spec.name})." to false
                    } else {
                        robotRuntimeController.recordCapture(
                            platformName = spec?.name ?: parsed.platform.displayName,
                            fareBrl = parsed.fareBrl,
                            totalKm = parsed.tripDistanceKm + parsed.pickupDistanceKm,
                            durationMinutes = parsed.durationMinutes,
                            etaEstimated = parsed.etaEstimated,
                            action = "MANUAL_DETECTADA",
                            reason = if (config.autoAcceptEnabled && !outcome.evaluation.autoAcceptApproved) {
                                outcome.evaluation.autoAcceptReason
                            } else {
                                "Oferta validada pelos 3 gates (${outcome.evaluation.semaphoreGrade.label})"
                            },
                            robotId = latestRobotId
                        )
                        _feedback.value = "Oferta aprovada pelos gates (${outcome.evaluation.semaphoreGrade.label}) em Tocadas." to false
                    }
                }
            }
        }
    }

    fun upsertNeighborhoodRule(id: Long = 0, name: String, risk: NeighborhoodRisk, notes: String = "") {
        viewModelScope.launch {
            applyFeedback(operationsRepository.upsertNeighborhoodRule(id, name, risk, notes))
        }
    }

    fun deleteNeighborhoodRule(ruleId: Long) {
        viewModelScope.launch {
            applyFeedback(operationsRepository.deleteNeighborhoodRule(ruleId))
        }
    }

    fun upsertMapZone(zone: MapZoneEntity) {
        viewModelScope.launch {
            runCatching { operationsRepository.upsertMapZone(zone) }
                .onSuccess { markSaved() }
                .onFailure { applyFeedback(OperationFeedback.Error("Não foi possível salvar a zona no mapa.")) }
        }
    }

    fun toggleMapZoneEnabled(zoneId: Long, enabled: Boolean) {
        viewModelScope.launch {
            runCatching { operationsRepository.toggleMapZoneEnabled(zoneId, enabled) }
                .onSuccess { markSaved() }
                .onFailure { applyFeedback(OperationFeedback.Error("Não foi possível atualizar a zona no mapa.")) }
        }
    }

    fun deleteMapZone(zoneId: Long) {
        viewModelScope.launch {
            runCatching { operationsRepository.deleteMapZone(zoneId) }
                .onSuccess { markSaved() }
                .onFailure { applyFeedback(OperationFeedback.Error("Não foi possível remover a zona no mapa.")) }
        }
    }

    suspend fun searchMapZonePlaces(context: Context, query: String): List<GeoPoint> {
        val driver = uiState.value.driver
        val cityBias = driver?.city?.takeIf { it.isNotBlank() }
            ?: uiState.value.radarState.activeCity.ifBlank { "Ji-Paraná, RO" }
        return GoogleFirstGeocoder.searchPlaceCandidates(
            context = context,
            query = query,
            cityBias = cityBias,
            focusLat = driver?.focusLatitude,
            focusLon = driver?.focusLongitude
        )
    }

    fun saveVehicleProfile(
        model: String,
        plate: String,
        tankLiters: Double,
        referenceConsumption: Double,
        dailyFixedCost: Double,
        maintenancePerKm: Double,
        propulsionType: VehiclePropulsionType = VehiclePropulsionType.COMBUSTION,
        currentOdometerKm: Double = 0.0,
        batteryCapacityKwh: Double = 60.0,
        referenceEfficiencyKmPerKwh: Double = 6.5,
        tireCostPerKm: Double = 0.0,
        depreciationPerKm: Double = 0.0,
        fuelPricePerLiter: Double = 0.0,
        financingMonthly: Double = 0.0,
        insuranceYearly: Double = 0.0,
        ipvaYearly: Double = 0.0,
        // null = manter os dias da fonte canônica (configuração), nunca
        // resetar para o padrão 26 ao salvar o veículo.
        workDaysPerMonth: Int? = null,
        maintenanceMonthly: Double = 0.0,
        tiresYearly: Double = 0.0,
        monthlyKm: Double = 3000.0
    ) {
        val driverId = uiState.value.driver?.id ?: return
        val existingOdo = uiState.value.vehicleProfile?.currentOdometerKm ?: 0.0
        val resolvedWorkDays = (workDaysPerMonth
            ?: uiState.value.overlayRobotConfig.plannedWorkDaysPerMonth).coerceIn(1, 31)
        viewModelScope.launch {
            val result = operationsRepository.saveVehicleProfile(
                VehicleProfileEntity(
                    driverId = driverId,
                    vehicleModel = model.trim(),
                    plate = plate.trim().uppercase(),
                    tankCapacityLiters = tankLiters.coerceAtLeast(1.0),
                    referenceConsumptionKmPerL = referenceConsumption.coerceAtLeast(0.0),
                    dailyFixedCostBrl = dailyFixedCost.coerceAtLeast(0.0),
                    maintenanceCostPerKmBrl = maintenancePerKm.coerceAtLeast(0.0),
                    propulsionType = propulsionType.name,
                    currentOdometerKm = if (currentOdometerKm > 0.0) currentOdometerKm else existingOdo,
                    batteryCapacityKwh = batteryCapacityKwh.coerceAtLeast(1.0),
                    referenceEfficiencyKmPerKwh = referenceEfficiencyKmPerKwh.coerceAtLeast(0.1),
                    tireCostPerKmBrl = tireCostPerKm.coerceAtLeast(0.0),
                    depreciationPerKmBrl = depreciationPerKm.coerceAtLeast(0.0),
                    fuelPricePerLiterBrl = fuelPricePerLiter.coerceAtLeast(0.0),
                    financingMonthlyBrl = financingMonthly.coerceAtLeast(0.0),
                    insuranceYearlyBrl = insuranceYearly.coerceAtLeast(0.0),
                    ipvaYearlyBrl = ipvaYearly.coerceAtLeast(0.0),
                    workDaysPerMonth = resolvedWorkDays,
                    maintenanceMonthlyBrl = maintenanceMonthly.coerceAtLeast(0.0),
                    tiresYearlyBrl = tiresYearly.coerceAtLeast(0.0),
                    monthlyKm = monthlyKm.coerceAtLeast(100.0)
                )
            )
            if (result is OperationFeedback.Error) {
                applyFeedback(result)
            } else {
                markSaved()
                applyFeedback(result)
            }
        }
    }

    /**
     * Autosave de um campo do veículo (grupo 1): grava só o que a
     * transformação mudar sobre o perfil atual, sem zerar vizinhos.
     * Exemplo: `updateVehicleProfilePartial { it.copy(plate = "ABC1D23") }`.
     * Para custos agregados, resolva as colunas dentro da transformação com
     * `VehicleCostPreservation.resolve(perfilAtual, ...)`. Dias trabalhados
     * não mudam por aqui — use [updatePlannedWorkDays].
     * Sucesso é silencioso e sinalizado em [savedTick]; erro vai ao feedback.
     */
    fun updateVehicleProfilePartial(
        transform: (VehicleProfileEntity) -> VehicleProfileEntity
    ) {
        val driverId = uiState.value.driver?.id ?: return
        viewModelScope.launch {
            val result = operationsRepository.updateVehicleProfilePartial(driverId, transform)
            if (result is OperationFeedback.Error) applyFeedback(result) else markSaved()
        }
    }

    fun addMaintenanceItem(
        title: String,
        category: MaintenanceCategory,
        intervalKm: Double,
        lastServiceOdometerKm: Double,
        notes: String = ""
    ) {
        val driverId = uiState.value.driver?.id ?: return
        viewModelScope.launch {
            applyFeedback(
                operationsRepository.addMaintenanceItem(
                    driverId = driverId,
                    title = title,
                    category = category,
                    intervalKm = intervalKm,
                    lastServiceOdometerKm = lastServiceOdometerKm,
                    notes = notes
                )
            )
        }
    }

    fun recordMaintenanceService(
        item: MaintenanceItemEntity,
        costBrl: Double,
        currentOdometerKm: Double,
        notes: String = ""
    ) {
        viewModelScope.launch {
            applyFeedback(
                operationsRepository.recordMaintenanceService(
                    item = item,
                    costBrl = costBrl,
                    currentOdometerKm = currentOdometerKm,
                    notes = notes
                )
            )
        }
    }

    fun deleteMaintenanceItem(itemId: Long) {
        viewModelScope.launch {
            applyFeedback(operationsRepository.deleteMaintenanceItem(itemId))
        }
    }

    fun loadSuggestedMaintenanceTemplates() {
        val state = uiState.value
        val driverId = state.driver?.id ?: return
        val propulsion = state.vehicleProfile?.propulsionType
            ?.let { runCatching { VehiclePropulsionType.valueOf(it) }.getOrNull() }
            ?: VehiclePropulsionType.COMBUSTION
        val currentOdo = state.maintenanceSummary.liveVehicleOdometerKm
        viewModelScope.launch {
            applyFeedback(
                operationsRepository.loadSuggestedMaintenanceTemplates(
                    driverId = driverId,
                    propulsionType = propulsion,
                    currentOdometerKm = currentOdo
                )
            )
        }
    }

    fun updateHttpsServerUrl(url: String) {
        viewModelScope.launch {
            runCatching { authRepository.setConfiguredHttpsBaseUrl(url) }
                .onSuccess {
                    _feedback.value = "Endereço HTTPS atualizado." to false
                }
                .onFailure { err ->
                    _feedback.value = (err.localizedMessage ?: "URL inválida.") to true
                }
        }
    }

    fun syncMural() {
        val driverId = uiState.value.driver?.id ?: return
        viewModelScope.launch {
            _isSyncingMural.value = true
            applyFeedback(operationsRepository.syncMuralAndNotifications(driverId))
            _isSyncingMural.value = false
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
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

    class Factory(
        private val authRepository: AuthRepository,
        private val operationsRepository: DriverOperationsRepository,
        private val routeCalculatorService: FreeRouteCalculatorService = FreeRouteCalculatorService(),
        private val weatherAndEventsService: WeatherAndEventsService = WeatherAndEventsService(routeCalculatorService),
        private val geminiAiService: RodaNorteGeminiAiService = RodaNorteGeminiAiService(),
        private val _robotRuntimeController: RobotRuntimeController = RobotRuntimeController
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AppSectionsViewModel(
                authRepository = authRepository,
                operationsRepository = operationsRepository,
                routeCalculatorService = routeCalculatorService,
                weatherAndEventsService = weatherAndEventsService,
                geminiAiService = geminiAiService,
                _robotRuntimeController = _robotRuntimeController
            ) as T
        }
    }
}
