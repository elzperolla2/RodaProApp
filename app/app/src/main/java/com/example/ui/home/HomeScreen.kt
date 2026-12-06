package com.example.ui.home

import android.Manifest
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EvStation
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import com.example.ui.components.EditMonthlyAndDailyGoalDialog
import com.example.ui.components.QuickActionIconBadge
import com.example.ui.components.RodaFormatters
import com.example.ui.components.RodaNorteCard
import com.example.ui.sections.RadarUiState
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.CardNavyElevated
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NightNavy
import com.example.ui.theme.ProfitGreen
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
    onUpdateMonthlyGoalConfig: (Double, Int, Boolean) -> Unit = { _, _, _ -> },
    onEnableBiometrics: () -> Unit,
    onDismissBiometricOffer: () -> Unit,
    onMarkNotificationsRead: () -> Unit,
    onNavigateToSettings: () -> Unit,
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
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showEditGoalDialog by remember { mutableStateOf(false) }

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

    // Inicia rastreamento GPS com segurança máxima (nunca causa crash FGS)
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
            id = "primeira_oferta",
            title = "Ver sua primeira oferta",
            tip = "Abra o app de corrida e fique online. Quando chegar uma oferta, o R$/km aparece por cima dela.",
            done = firstOfferSeen,
            actionLabel = "Ver exemplo",
            onAction = { onNavigateToRides() }
        )
    )

    val needsScroll = !firstStepsDismissed ||
        uiState.shouldOfferBiometricPrompt ||
        (uiState.robotRuntime.isHardLocked && uiState.driver?.robotEnabled != false)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
            .then(if (needsScroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 88.dp)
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
            onNotificationsClick = {
                showNotificationsSheet = true
                onMarkNotificationsRead()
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

        // Enrollment biométrico opcional
        if (uiState.shouldOfferBiometricPrompt) {
            AnimatedVisibility(
                visible = uiState.shouldOfferBiometricPrompt,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                RodaNorteCard(
                    containerColor = CardNavyElevated,
                    borderColor = RodaPurpleBorder
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        QuickActionIconBadge(
                            icon = Icons.Filled.Fingerprint,
                            tint = RodaYellow,
                            size = 40.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Ativar biometria?", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(
                                "Desbloqueie próximos acessos com digital ou face.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onDismissBiometricOffer) { Text("Depois", color = TextMuted) }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onEnableBiometrics,
                            colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg),
                            modifier = Modifier.testTag("home_enable_biometrics_button")
                        ) {
                            Text("Ativar")
                        }
                    }
                }
            }
        }

        // 2. Painel Financeiro Hero com Estatísticas Extras e Gráfico de Meta Aprimorado
        HeroTodayPanelCard(
            uiState = uiState,
            totalTodayWorkedMs = totalTodayWorkedMs,
            onOpenMetrics = onNavigateToMetrics,
            onEditGoalClick = { showEditGoalDialog = true }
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

        // 5. Último abastecimento/recarga em uma linha compacta (toque abre o histórico)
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

    if (showEditGoalDialog) {
        EditMonthlyAndDailyGoalDialog(
            currentMonthlyGoal = uiState.goalConfig.monthlyGoalBrl,
            currentPlannedWorkDays = uiState.goalConfig.plannedWorkDaysPerMonth,
            currentCarryoverEnabled = uiState.goalConfig.enableGoalCarryover,
            onConfirm = { monthlyGoal, plannedDays, carryover ->
                showEditGoalDialog = false
                onUpdateMonthlyGoalConfig(monthlyGoal, plannedDays, carryover)
            },
            onDismiss = { showEditGoalDialog = false }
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

    if (showNotificationsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNotificationsSheet = false },
            containerColor = NightNavy,
            contentColor = TextPrimary
        ) {
            NotificationsSheetContent(
                notifications = uiState.notifications,
                onOpenMuralClick = {
                    showNotificationsSheet = false
                    onNavigateToMural()
                }
            )
        }
    }
}
