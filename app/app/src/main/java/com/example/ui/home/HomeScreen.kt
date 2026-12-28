package com.example.ui.home

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EvStation
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.location.DriverLocationHelper
import com.example.core.location.LiveGpsTelemetry
import com.example.data.local.ExpenseCategory
import com.example.data.local.JourneyEntity
import com.example.data.local.JourneyStatus
import com.example.data.local.VehiclePropulsionType
import com.example.service.RodaNorteLocationService
import com.example.service.SystemPermissionsHelper
import com.example.ui.components.QuickActionIconBadge
import com.example.ui.components.RodaFormatters
import com.example.ui.components.RodaNorteCard
import com.example.domain.maintenance.MaintenanceSummary
import com.example.ui.sections.RadarUiState
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertAmberContainer
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NightNavy
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    snackbarHostState: SnackbarHostState,
    onStartJourney: (Double) -> Unit,
    onPauseJourney: () -> Unit,
    onResumeJourney: () -> Unit,
    onFinishJourney: (Double) -> Unit,
    onFinishJourneyWithMode: (Boolean, Double?) -> Unit = { useGps, manual ->
        if (!useGps && manual != null) onFinishJourney(manual)
    },
    onUpdateManualOdometer: (Double) -> Unit = {},
    onCorrectJourneyOdometer: (Long, Double, Double) -> Unit = { _, _, _ -> },
    onSetGpsTracking: (Boolean) -> Unit = {},
    onRegisterFueling: (Double, Double, Double?, String, String, Long, Boolean) -> Unit,
    onRegisterExpense: (ExpenseCategory, Double, String) -> Unit = { _, _, _ -> },
    onMarkNotificationsRead: () -> Unit,
    onNavigateToSettings: () -> Unit,
    // Atalhos exatos para os grupos de Ajustes (editor único mora lá).
    onNavigateToGoals: () -> Unit = {},
    onNavigateToCarCosts: () -> Unit = {},
    onNavigateToMaintenance: () -> Unit = {},
    maintenanceSummary: MaintenanceSummary =
        MaintenanceSummary(0.0, 0.0, null, 0, 0, emptyList()),
    onNavigateToFinance: () -> Unit = {},
    onNavigateToMetrics: () -> Unit = {},
    onNavigateToMural: () -> Unit = {},
    onNavigateToRides: () -> Unit = {},
    onNavigateToRadar: () -> Unit = {},
    radarState: RadarUiState = RadarUiState(),
    onRetryServerConnection: () -> Unit = {},
    onUnlockRobot: () -> Unit = {},
    onClearFeedback: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showStartJourneyDialog by remember { mutableStateOf(false) }
    var showFinishJourneyDialog by remember { mutableStateOf(false) }
    var showManualOdoDialog by remember { mutableStateOf(false) }
    var showJourneyHistorySheet by remember { mutableStateOf(false) }
    var journeyToCorrect by remember { mutableStateOf<JourneyEntity?>(null) }
    var showFuelingDialog by remember { mutableStateOf(false) }
    var showFuelingHistorySheet by remember { mutableStateOf(false) }
    var showExpenseDialog by remember { mutableStateOf(false) }

    var hasLocationPermission by remember {
        mutableStateOf(SystemPermissionsHelper.hasLocationPermission(context))
    }
    var isLocationProviderEnabled by remember {
        mutableStateOf(DriverLocationHelper.isAnyLocationProviderEnabled(context))
    }
    var isActivityResumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    var permissionsSnapshot by remember {
        mutableStateOf(SystemPermissionsHelper.checkAll(context))
    }
    val firstStepsPrefs = remember {
        context.getSharedPreferences("rodanorte_onboarding", Context.MODE_PRIVATE)
    }
    var firstStepsDismissed by remember {
        mutableStateOf(firstStepsPrefs.getBoolean("first_steps_dismissed", false))
    }
    var firstOfferSeen by remember {
        mutableStateOf(firstStepsPrefs.getBoolean("first_offer_seen", false))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isActivityResumed = true
                    hasLocationPermission = SystemPermissionsHelper.hasLocationPermission(context)
                    isLocationProviderEnabled = DriverLocationHelper.isAnyLocationProviderEnabled(context)
                    permissionsSnapshot = SystemPermissionsHelper.checkAll(context)
                    firstOfferSeen = firstStepsPrefs.getBoolean("first_offer_seen", false)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    isActivityResumed = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasLocationPermission = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            SystemPermissionsHelper.hasLocationPermission(context)
        isLocationProviderEnabled = DriverLocationHelper.isAnyLocationProviderEnabled(context)
    }

    fun requestLocationPermissionsSafely() {
        runCatching {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        permissionsSnapshot = SystemPermissionsHelper.checkAll(context)
    }

    fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            SystemPermissionsHelper.openNotificationSettings(context)
            return
        }
        val asked = firstStepsPrefs.getBoolean("notification_permission_asked", false)
        if (!asked) {
            firstStepsPrefs.edit().putBoolean("notification_permission_asked", true).apply()
            runCatching { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        } else {
            SystemPermissionsHelper.openNotificationSettings(context)
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !permissionsSnapshot.backgroundNotificationsGranted &&
            !firstStepsPrefs.getBoolean("notification_permission_asked", false)
        ) {
            firstStepsPrefs.edit().putBoolean("notification_permission_asked", true).apply()
            runCatching {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(
        uiState.journeyStatus,
        uiState.useGpsJourneyTracking,
        hasLocationPermission,
        isLocationProviderEnabled,
        isActivityResumed
    ) {
        if (isActivityResumed &&
            uiState.journeyStatus == JourneyStatus.ACTIVE &&
            uiState.useGpsJourneyTracking &&
            hasLocationPermission &&
            isLocationProviderEnabled
        ) {
            delay(180L)
            RodaNorteLocationService.start(context)
        }
    }

    var liveNowMillis by remember(uiState.currentOpenJourney?.id, uiState.journeyStatus) {
        mutableLongStateOf(System.currentTimeMillis())
    }
    LaunchedEffect(uiState.journeyStatus, uiState.currentOpenJourney?.id) {
        while (uiState.journeyStatus == JourneyStatus.ACTIVE) {
            liveNowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val openJourney = uiState.currentOpenJourney
    val openJourneyActiveMs = remember(openJourney, uiState.journeyStatus, liveNowMillis) {
        if (openJourney == null) 0L else {
            val endRef = if (uiState.journeyStatus == JourneyStatus.PAUSED) {
                openJourney.pausedAtMillis ?: liveNowMillis
            } else {
                liveNowMillis
            }
            (endRef - openJourney.startedAtMillis - openJourney.totalPausedMillis).coerceAtLeast(0L)
        }
    }
    val todayFinishedJourneysMs = remember(uiState.journeyHistory, uiState.dayViewStartMillis) {
        val dayStartCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dayStart = uiState.dayViewStartMillis.takeIf { it > 0L } ?: dayStartCal.timeInMillis
        uiState.journeyHistory
            .filter { it.endedAtMillis != null && it.startedAtMillis >= dayStart }
            .sumOf { ((it.endedAtMillis ?: it.startedAtMillis) - it.startedAtMillis - it.totalPausedMillis).coerceAtLeast(0L) }
    }
    val totalTodayWorkedMs = (todayFinishedJourneysMs + openJourneyActiveMs)
        .takeIf { it > 0L } ?: (uiState.todayRideMinutes.coerceAtLeast(0) * 60_000L)

    LaunchedEffect(uiState.feedbackMessage) {
        val msg = uiState.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearFeedback()
        }
    }

    val firstSteps = listOf(
        FirstStepItem(
            id = "conta",
            title = "Conta criada",
            tip = "",
            done = true
        ),
        FirstStepItem(
            id = "acessibilidade",
            title = "Ativar acessibilidade",
            tip = "Sem isso o app não enxerga a oferta. Toque em RodaNorte e ligue a chave.",
            done = permissionsSnapshot.accessibilityEnabled,
            actionLabel = "Ligar",
            onAction = { SystemPermissionsHelper.openAccessibilitySettings(context) }
        ),
        FirstStepItem(
            id = "bateria",
            title = "Tirar a restrição de bateria",
            tip = "Na tela que abrir, escolha \"Sem restrições\" para o RodaNorte.",
            done = permissionsSnapshot.batteryOptimizationIgnored,
            actionLabel = "Liberar",
            onAction = { SystemPermissionsHelper.openBatteryOptimizationSettings(context) }
        ),
        FirstStepItem(
            id = "localizacao",
            title = "Permitir a localização",
            tip = "Serve para calcular a distância até o passageiro.",
            done = permissionsSnapshot.locationGranted,
            actionLabel = "Permitir",
            onAction = { requestLocationPermissionsSafely() }
        ),
        FirstStepItem(
            id = "sobreposicao",
            title = "Permitir sobreposição",
            tip = "O card do semáforo precisa aparecer sobre o app da plataforma.",
            done = permissionsSnapshot.overlayGranted,
            actionLabel = "Liberar",
            onAction = { SystemPermissionsHelper.openOverlaySettings(context) }
        ),
        FirstStepItem(
            id = "notificacoes",
            title = "Permitir notificações",
            tip = "A última oferta fica na barra de notificação com valor, R$/km e atalhos de mapa.",
            done = permissionsSnapshot.backgroundNotificationsGranted,
            actionLabel = "Permitir",
            onAction = { requestNotificationPermission() }
        ),
        FirstStepItem(
            id = "primeira_oferta",
            title = "Ver sua primeira oferta",
            tip = "Abra o app de corrida e fique online. Quando chegar uma oferta, o R$/km aparece por cima dela.",
            done = firstOfferSeen,
            actionLabel = "Ver exemplo",
            onAction = { onNavigateToRides() }
        )
    )

    val needsScroll = !firstStepsDismissed ||
        (uiState.robotRuntime.isHardLocked && uiState.driver?.robotEnabled != false)

    val showJourneyBottomBar = uiState.journeyStatus == JourneyStatus.ACTIVE || uiState.journeyStatus == JourneyStatus.PAUSED

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = if (showJourneyBottomBar) 120.dp else 88.dp)
                .then(if (needsScroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .testTag("home_column"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
        // 1. Cabeçalho limpo sem "RodaNorte" e sem "Pronto"
        HomeHeader(
            driverName = uiState.driver?.fullName ?: "Motorista",
            cityLabel = buildString {
                append(uiState.driver?.city?.takeIf { it.isNotBlank() } ?: radarState.activeCity)
                radarState.weather?.let { weather ->
                    append(" • ")
                    append(weather.currentTempC.toInt())
                    append("°C")
                }
            },
            journeyStatus = uiState.journeyStatus,
            unreadNotifications = uiState.unreadNotificationsCount,
            onSettingsClick = onNavigateToSettings,
            // Sino abre o Mural direto (destino único de avisos).
            onNotificationsClick = {
                onMarkNotificationsRead()
                onNavigateToMural()
            }
        )

        if (uiState.robotRuntime.isHardLocked && uiState.driver?.robotEnabled != false) {
            com.example.ui.components.RobotHardLockBanner(
                runtime = uiState.robotRuntime,
                onUnlockClick = onUnlockRobot
            )
        }

        if (!firstStepsDismissed) {
            HomeFirstStepsCard(
                steps = firstSteps,
                onDismiss = {
                    firstStepsDismissed = true
                    firstStepsPrefs.edit().putBoolean("first_steps_dismissed", true).apply()
                }
            )
        }

        // Banner de pausa automática por inatividade GPS.
        if (uiState.gpsAutoPaused) {
            GpsAutoPauseBanner(
                stoppedMinutes = uiState.gpsInactivityMinutes,
                onResumeClick = onResumeJourney
            )
        }

        // 2. Painel Financeiro Hero com Estatísticas Extras e Gráfico de Meta Aprimorado
        HeroTodayPanelCard(
            uiState = uiState,
            totalTodayWorkedMs = totalTodayWorkedMs,
            onOpenMetrics = onNavigateToMetrics,
            onEditGoalClick = onNavigateToGoals,
            onCostPerKmClick = onNavigateToCarCosts
        )

        // 3. Controle de Turno, Timer ao Vivo & Monitor Dual de KM
        JourneyControlCard(
            status = uiState.journeyStatus,
            openJourney = uiState.currentOpenJourney,
            activeElapsedMillis = openJourneyActiveMs,
            gpsTrackingEnabled = uiState.useGpsJourneyTracking,
            gpsPermissionGranted = hasLocationPermission,
            isLocationProviderEnabled = isLocationProviderEnabled,
            liveGpsTelemetry = uiState.liveGpsTelemetry,
            onRequestGpsPermission = ::requestLocationPermissionsSafely,
            onOpenLocationSettings = { SystemPermissionsHelper.openLocationSettings(context) },
            onStartClick = { showStartJourneyDialog = true },
            onPauseClick = {
                RodaNorteLocationService.stop(context, resetCounters = false)
                onPauseJourney()
            },
            onResumeClick = {
                onResumeJourney()
                if (uiState.useGpsJourneyTracking && hasLocationPermission && isLocationProviderEnabled) {
                    RodaNorteLocationService.start(context)
                }
            },
            onFinishClick = { showFinishJourneyDialog = true },
            onUpdateManualKmClick = { showManualOdoDialog = true },
            onHistoryClick = { showJourneyHistorySheet = true }
        )

        // 4. Ações Rápidas (Gastos | Corridas | Métricas)
        QuickActionsStrip(
            isEv = uiState.vehicleProfile?.propulsionType == VehiclePropulsionType.ELECTRIC.name,
            onFuelClick = { showFuelingDialog = true },
            onExpenseClick = { showExpenseDialog = true },
            onRidesClick = onNavigateToRides,
            onMetricsClick = onNavigateToMetrics
        )

        // 4b. Radar de clima e demanda por cidade
        HomeWeatherMiniCard(
            radarState = radarState,
            onOpenRadar = onNavigateToRadar
        )

        // 4c. Manutenção e Financeiro com caminho direto no celular
        // (não estão na barra inferior).
        HomeMaintenanceFinanceRow(
            maintenanceSummary = maintenanceSummary,
            onOpenMaintenance = onNavigateToMaintenance,
            onOpenFinance = onNavigateToFinance
        )

        // 5. Gastos extras do dia (só mostra quando há lançamento)
        uiState.todayExpenses.takeIf { it.isNotEmpty() }?.let { expenses ->
            val total = expenses.sumOf { it.amountBrl }
            DailyExpensesSummaryCard(
                todayExpensesCount = expenses.size,
                todayExpensesTotalBrl = total,
                latestExpenseDescription = expenses.lastOrNull()?.description,
                onAddExpenseClick = { showExpenseDialog = true },
                onViewAllClick = { showExpenseDialog = true }
            )
        }

        // 6. Último abastecimento/recarga em uma linha compacta (toque abre o histórico)
        uiState.latestFueling?.let { latest ->
            val unitSuffix = if (latest.isElectricCharge) "/kWh" else "/L"
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showFuelingHistorySheet = true }
                    .testTag("home_latest_fueling_pill"),
                shape = RoundedCornerShape(14.dp),
                color = CardNavy.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, BorderNavy)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (latest.isElectricCharge) Icons.Filled.EvStation else Icons.Filled.LocalGasStation,
                            contentDescription = null,
                            tint = if (latest.isElectricCharge) ProfitGreen else RodaYellow,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Último: ${latest.fuelType} • ${RodaFormatters.brl(latest.totalPaid)} • " +
                                RodaFormatters.energyAmount(latest.liters, latest.isElectricCharge),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text("Histórico", style = MaterialTheme.typography.labelSmall, color = RodaPurple)
                }
            }
        }
        }

        // Barra fixa de controle de turno no rodapé (fora da Column rolável)
        if (showJourneyBottomBar) {
            JourneyBottomBar(
                status = uiState.journeyStatus,
                onPauseClick = {
                    RodaNorteLocationService.stop(context, resetCounters = false)
                    onPauseJourney()
                },
                onResumeClick = {
                    onResumeJourney()
                    if (uiState.useGpsJourneyTracking && hasLocationPermission && isLocationProviderEnabled) {
                        RodaNorteLocationService.start(context)
                    }
                },
                onFinishClick = { showFinishJourneyDialog = true },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    if (showStartJourneyDialog) {
        StartJourneyDialog(
            lastOdometer = uiState.liveVehicleOdometerKm.takeIf { it > 0.0 }
                ?: uiState.journeyHistory.firstOrNull()?.endOdometerKm
                ?: uiState.latestFueling?.odometerKm,
            gpsEnabled = uiState.useGpsJourneyTracking,
            hasLocationPermission = hasLocationPermission,
            isLocationProviderEnabled = isLocationProviderEnabled,
            onRequestLocationPermission = ::requestLocationPermissionsSafely,
            onOpenLocationSettings = { SystemPermissionsHelper.openLocationSettings(context) },
            onConfirm = { initialKm, trackWithGps ->
                showStartJourneyDialog = false
                onSetGpsTracking(trackWithGps)
                onStartJourney(initialKm)
                if (trackWithGps && !hasLocationPermission) {
                    requestLocationPermissionsSafely()
                }
            },
            onDismiss = { showStartJourneyDialog = false }
        )
    }

    if (showManualOdoDialog && uiState.currentOpenJourney != null) {
        val openJourney = uiState.currentOpenJourney
        UpdateManualOdometerDialog(
            startOdometerKm = openJourney.startOdometerKm,
            currentManualKm = openJourney.distanceKm,
            gpsDistanceKm = openJourney.gpsDistanceKm,
            onConfirm = { newOdo ->
                showManualOdoDialog = false
                onUpdateManualOdometer(newOdo)
            },
            onDismiss = { showManualOdoDialog = false }
        )
    }

    if (showFinishJourneyDialog && uiState.currentOpenJourney != null) {
        val openJourney = uiState.currentOpenJourney
        FinishJourneyDialog(
            startOdometerKm = openJourney.startOdometerKm,
            gpsDistanceKm = openJourney.gpsDistanceKm,
            gpsPointsCount = openJourney.gpsPointsCount,
            onConfirm = { useGps, manualFinalKm ->
                showFinishJourneyDialog = false
                RodaNorteLocationService.stop(context, resetCounters = true)
                onFinishJourneyWithMode(useGps, manualFinalKm)
            },
            onDismiss = { showFinishJourneyDialog = false }
        )
    }

    if (showFuelingDialog) {
        val isEvVehicle = uiState.vehicleProfile?.propulsionType == VehiclePropulsionType.ELECTRIC.name
        RegisterFuelingDialog(
            isElectricDefault = isEvVehicle,
            defaultOdometerKm = uiState.liveVehicleOdometerKm.takeIf { it > 0.0 },
            onConfirm = { amount, totalPaid, odo, fuelType, station, timestamp, isEv ->
                showFuelingDialog = false
                onRegisterFueling(amount, totalPaid, odo, fuelType, station, timestamp, isEv)
            },
            onDismiss = { showFuelingDialog = false }
        )
    }

    if (showExpenseDialog) {
        RegisterExpenseDialog(
            onConfirm = { category, amount, desc ->
                showExpenseDialog = false
                onRegisterExpense(category, amount, desc)
            },
            onDismiss = { showExpenseDialog = false }
        )
    }


    if (showJourneyHistorySheet) {
        ModalBottomSheet(
            onDismissRequest = { showJourneyHistorySheet = false },
            containerColor = NightNavy,
            contentColor = TextPrimary
        ) {
            JourneyHistorySheetContent(
                journeys = uiState.journeyHistory,
                onCorrectJourney = { journeyToCorrect = it }
            )
        }
    }

    journeyToCorrect?.let { journey ->
        CorrectJourneyOdometerDialog(
            journey = journey,
            onConfirm = { startKm, endKm ->
                onCorrectJourneyOdometer(journey.id, startKm, endKm)
                journeyToCorrect = null
            },
            onDismiss = { journeyToCorrect = null }
        )
    }

    if (showFuelingHistorySheet) {
        ModalBottomSheet(
            onDismissRequest = { showFuelingHistorySheet = false },
            containerColor = NightNavy,
            contentColor = TextPrimary
        ) {
            FuelingHistorySheetContent(fuelings = uiState.fuelingHistory)
        }
    }

}

/** Barra persistente de controle de turno no rodapé da tela. */
@Composable
fun JourneyBottomBar(
    status: JourneyStatus,
    onPauseClick: () -> Unit,
    onResumeClick: () -> Unit,
    onFinishClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pauseEnabled = status == JourneyStatus.ACTIVE || status == JourneyStatus.PAUSED
    val pauseLabel = when (status) {
        JourneyStatus.ACTIVE -> "Pausar"
        JourneyStatus.PAUSED -> "Retomar"
        else -> ""
    }
    val pauseColor = when (status) {
        JourneyStatus.ACTIVE -> AlertAmber
        JourneyStatus.PAUSED -> ProfitGreen
        else -> TextMuted
    }
    val pauseIcon = when (status) {
        JourneyStatus.ACTIVE -> Icons.Filled.Pause
        JourneyStatus.PAUSED -> Icons.Filled.PlayArrow
        else -> Icons.Filled.PlayArrow
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, BorderNavy),
        shadowElevation = 8.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (pauseEnabled) {
                    OutlinedButton(
                        onClick = if (status == JourneyStatus.ACTIVE) onPauseClick else onResumeClick,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        border = BorderStroke(1.2.dp, pauseColor),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (status == JourneyStatus.ACTIVE) AlertAmberContainer.copy(alpha = 0.35f) else ProfitGreen.copy(alpha = 0.35f),
                            contentColor = pauseColor
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(pauseIcon, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(pauseLabel, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
                Button(
                    onClick = onFinishClick,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AlertRed, contentColor = TextPrimary)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Encerrar", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** Banner de pausa automática por inatividade de GPS.
 *  Aparece quando o turno está ativo e o celular fica parado (velocidade ≈ 0)
 *  por mais do que o limite configurado (padrão: 2 horas). */
@Composable
fun GpsAutoPauseBanner(
    stoppedMinutes: Int,
    onResumeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hours = stoppedMinutes / 60
    val mins = stoppedMinutes % 60
    val timeLabel = if (hours > 0) "$hours h $mins min" else "$mins min"

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("gps_auto_pause_banner"),
        shape = RoundedCornerShape(16.dp),
        color = CardNavy,
        border = BorderStroke(1.5.dp, AlertAmber.copy(alpha = 0.7f))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Filled.Pause,
                        contentDescription = null,
                        tint = AlertAmber,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Turno pausado automaticamente",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Text(
                            text = "GPS parado há $timeLabel sem ofertas • o celular não se moveu",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            Button(
                onClick = onResumeClick,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ProfitGreen,
                    contentColor = MidnightBg
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Retomar turno", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}
/**
 * Acesso direto no celular à Manutenção (com resumo/alertas) e ao
 * Financeiro, que não cabem na barra inferior.
 */
@Composable
private fun HomeMaintenanceFinanceRow(
    maintenanceSummary: MaintenanceSummary,
    onOpenMaintenance: () -> Unit,
    onOpenFinance: () -> Unit
) {
    val alertCount = maintenanceSummary.overdueCount + maintenanceSummary.warningCount
    val nextItem = maintenanceSummary.evaluatedItems.minByOrNull { it.kmRemaining }
    val maintenanceSubtitle = when {
        maintenanceSummary.overdueCount > 0 ->
            "${maintenanceSummary.overdueCount} vencida(s)" +
                if (maintenanceSummary.warningCount > 0) {
                    " • ${maintenanceSummary.warningCount} próxima(s)"
                } else {
                    ""
                }
        maintenanceSummary.warningCount > 0 ->
            "${maintenanceSummary.warningCount} próxima(s) do limite"
        nextItem != null ->
            "${nextItem.item.title} em ${RodaFormatters.km(nextItem.kmRemaining.coerceAtLeast(0.0))}"
        else -> "Óleo, pneus e revisões"
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .clickable { onOpenMaintenance() }
                .testTag("home_maintenance_card"),
            shape = RoundedCornerShape(16.dp),
            color = CardNavy,
            border = BorderStroke(
                1.dp,
                if (maintenanceSummary.overdueCount > 0) {
                    AlertRed.copy(alpha = 0.65f)
                } else if (alertCount > 0) {
                    AlertAmber.copy(alpha = 0.65f)
                } else {
                    BorderNavy
                }
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    Icon(
                        imageVector = Icons.Filled.Build,
                        contentDescription = null,
                        tint = RodaYellow,
                        modifier = Modifier.size(22.dp)
                    )
                    if (alertCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (maintenanceSummary.overdueCount > 0) AlertRed else AlertAmber,
                            modifier = Modifier.testTag("home_maintenance_badge")
                        ) {
                            Text(
                                text = alertCount.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = MidnightBg,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Manutenção",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = TextPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = maintenanceSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (alertCount > 0) AlertAmber else TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = "Abrir Manutenção",
                    tint = TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Surface(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .clickable { onOpenFinance() }
                .testTag("home_finance_card"),
            shape = RoundedCornerShape(16.dp),
            color = CardNavy,
            border = BorderStroke(1.dp, BorderNavy)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CalendarMonth,
                    contentDescription = null,
                    tint = ProfitGreen,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Financeiro",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = TextPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = "Agenda, gastos e metas",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = "Abrir Financeiro",
                    tint = TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
