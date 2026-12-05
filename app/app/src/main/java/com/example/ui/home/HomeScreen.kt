package com.example.ui.home

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EvStation
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.location.DriverLocationHelper
import com.example.core.location.LiveGpsTelemetry
import com.example.core.network.WeatherConditionType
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
import com.example.ui.components.RodaNorteTowersEmblem
import com.example.ui.components.StatusPill
import com.example.ui.sections.RadarUiState
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertAmberContainer
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.CardNavyElevated
import com.example.ui.theme.MetricHeroNumberStyle
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NightNavy
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaPurpleSubtle
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale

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
    onDeleteExpense: (Long) -> Unit = {},
    onUpdateMonthlyGoalConfig: (Double, Int, Boolean) -> Unit = { _, _, _ -> },
    onEnableBiometrics: () -> Unit,
    onDismissBiometricOffer: () -> Unit,
    onMarkNotificationsRead: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToMetrics: () -> Unit = {},
    onNavigateToMural: () -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    onNavigateToRides: () -> Unit = {},
    onNavigateToMaintenance: () -> Unit = {},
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
    var showExpensesHistorySheet by remember { mutableStateOf(false) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showEditGoalDialog by remember { mutableStateOf(false) }
    var showQuickMenuSheet by remember { mutableStateOf(false) }

    var hasLocationPermission by remember {
        mutableStateOf(SystemPermissionsHelper.hasLocationPermission(context))
    }
    var isLocationProviderEnabled by remember {
        mutableStateOf(DriverLocationHelper.isAnyLocationProviderEnabled(context))
    }
    var isActivityResumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isActivityResumed = true
                    hasLocationPermission = SystemPermissionsHelper.hasLocationPermission(context)
                    isLocationProviderEnabled = DriverLocationHelper.isAnyLocationProviderEnabled(context)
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
    val todayFinishedJourneysMs = remember(uiState.journeyHistory) {
        val dayStartCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dayStart = dayStartCal.timeInMillis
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
            .testTag("home_lazy_column"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Cabeçalho limpo sem "RodaNorte" e sem "Pronto"
        item {
            HomeHeader(
                driverName = uiState.driver?.fullName ?: "Motorista",
                cityLabel = uiState.driver?.city?.takeIf { it.isNotBlank() } ?: radarState.activeCity,
                journeyStatus = uiState.journeyStatus,
                unreadNotifications = uiState.unreadNotificationsCount,
                onSettingsClick = onNavigateToSettings,
                onNotificationsClick = {
                    showNotificationsSheet = true
                    onMarkNotificationsRead()
                },
                onQuickMenuClick = { showQuickMenuSheet = true }
            )
        }

        if (uiState.robotRuntime.isHardLocked) {
            item {
                com.example.ui.components.RobotHardLockBanner(
                    runtime = uiState.robotRuntime,
                    onUnlockClick = onUnlockRobot
                )
            }
        }

        // Enrollment biométrico opcional
        if (uiState.shouldOfferBiometricPrompt) {
            item {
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
        }

        // 2. Painel Financeiro Hero com Estatísticas Extras e Gráfico de Meta Aprimorado
        item {
            HeroTodayPanelCard(
                uiState = uiState,
                totalTodayWorkedMs = totalTodayWorkedMs,
                onOpenMetrics = onNavigateToMetrics,
                onEditGoalClick = { showEditGoalDialog = true }
            )
        }

        // 2.5 Widget Compacto de Clima & Chuva integrado ao Radar
        item {
            HomeWeatherMiniCard(
                radarState = radarState,
                onOpenRadar = onNavigateToRadar
            )
        }

        // 3. Controle de Turno, Timer ao Vivo & Monitor Dual de KM
        item {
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
        }

        // 4. Ações Rápidas (Abastecer | Gastos | Corridas | Métricas)
        item {
            QuickActionsStrip(
                isEv = uiState.vehicleProfile?.propulsionType == VehiclePropulsionType.ELECTRIC.name,
                onFuelClick = { showFuelingDialog = true },
                onExpenseClick = { showExpenseDialog = true },
                onRidesClick = onNavigateToRides,
                onMetricsClick = onNavigateToMetrics
            )
        }

        // 4.5 Card de Gastos Extras de Hoje (Café, Lanche, Pneus, Manutenção...)
        item {
            DailyExpensesSummaryCard(
                todayExpensesCount = uiState.todayExpenses.size,
                todayExpensesTotalBrl = uiState.financialSummary.todayExpensesBrl,
                latestExpenseDescription = uiState.todayExpenses.firstOrNull()?.description,
                onAddExpenseClick = { showExpenseDialog = true },
                onViewAllClick = { showExpensesHistorySheet = true }
            )
        }

        // 5. Resumo sutil da última energia/abastecimento
        uiState.latestFueling?.let { latest ->
            item {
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
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (latest.isElectricCharge) Icons.Filled.EvStation else Icons.Filled.LocalGasStation,
                                contentDescription = null,
                                tint = if (latest.isElectricCharge) ProfitGreen else RodaYellow,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Último: ${latest.fuelType} • ${RodaFormatters.brl(latest.totalPaid)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${RodaFormatters.energyAmount(latest.liters, latest.isElectricCharge)} (${RodaFormatters.brl(latest.pricePerLiter)}$unitSuffix)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                        }
                        Text("Histórico", style = MaterialTheme.typography.labelSmall, color = RodaPurple)
                    }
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

    if (showQuickMenuSheet) {
        val quickMenuSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showQuickMenuSheet = false },
            sheetState = quickMenuSheetState,
            containerColor = NightNavy,
            contentColor = TextPrimary
        ) {
            HomeQuickMenuSheetContent(
                driverName = uiState.driver?.fullName ?: "Motorista",
                onProfileClick = {
                    showQuickMenuSheet = false
                    onNavigateToProfile()
                },
                onGoalsClick = {
                    showQuickMenuSheet = false
                    showEditGoalDialog = true
                },
                onExpensesClick = {
                    showQuickMenuSheet = false
                    showExpensesHistorySheet = true
                },
                onJourneysHistoryClick = {
                    showQuickMenuSheet = false
                    showJourneyHistorySheet = true
                },
                onMaintenanceClick = {
                    showQuickMenuSheet = false
                    onNavigateToMaintenance()
                },
                onMuralClick = {
                    showQuickMenuSheet = false
                    onNavigateToMural()
                },
                onSettingsClick = {
                    showQuickMenuSheet = false
                    onNavigateToSettings()
                }
            )
        }
    }

    if (showExpensesHistorySheet) {
        ModalBottomSheet(
            onDismissRequest = { showExpensesHistorySheet = false },
            containerColor = NightNavy,
            contentColor = TextPrimary
        ) {
            ExpensesHistorySheetContent(
                expenses = uiState.allExpenses,
                onAddExpenseClick = {
                    showExpensesHistorySheet = false
                    showExpenseDialog = true
                },
                onDeleteExpense = onDeleteExpense
            )
        }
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

@Composable
private fun HomeHeader(
    driverName: String,
    cityLabel: String,
    journeyStatus: JourneyStatus,
    unreadNotifications: Int,
    onSettingsClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onQuickMenuClick: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "header_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "header_dot_alpha"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_header"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            RodaNorteTowersEmblem(size = 42.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "Olá, $driverName",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    when (journeyStatus) {
                        JourneyStatus.ACTIVE -> {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .alpha(pulseAlpha)
                                    .background(ProfitGreen, CircleShape)
                            )
                            Text(
                                text = "Em turno • $cityLabel",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = ProfitGreen,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        JourneyStatus.PAUSED -> {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(AlertAmber, CircleShape)
                            )
                            Text(
                                text = "Turno pausado • $cityLabel",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = AlertAmber,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        else -> {
                            Text(
                                text = cityLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconButton(
                onClick = onNotificationsClick,
                modifier = Modifier
                    .size(48.dp)
                    .background(CardNavy, CircleShape)
                    .testTag("home_notifications_button")
            ) {
                BadgedBox(
                    badge = {
                        if (unreadNotifications > 0) {
                            Badge(containerColor = RodaYellow, contentColor = MidnightBg) {
                                Text(unreadNotifications.toString())
                            }
                        }
                    }
                ) {
                    Icon(Icons.Filled.Notifications, contentDescription = "Notificações", tint = TextPrimary)
                }
            }
            Surface(
                shape = CircleShape,
                color = CardNavy,
                border = BorderStroke(1.2.dp, RodaYellow.copy(alpha = 0.65f)),
                modifier = Modifier.size(48.dp)
            ) {
                IconButton(
                    onClick = onSettingsClick,
                    modifier = Modifier.testTag("home_settings_button")
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = "Configurações", tint = RodaYellow)
                }
            }
            IconButton(
                onClick = onQuickMenuClick,
                modifier = Modifier
                    .size(48.dp)
                    .background(CardNavy, CircleShape)
                    .testTag("home_quick_menu_button")
            ) {
                Icon(Icons.Filled.GridView, contentDescription = "Central do Motorista", tint = RodaPurple)
            }
        }
    }
}

@Composable
private fun HeroTodayPanelCard(
    uiState: HomeUiState,
    totalTodayWorkedMs: Long,
    onOpenMetrics: () -> Unit,
    onEditGoalClick: () -> Unit
) {
    val fin = uiState.financialSummary
    val netProfit = fin.coverage.realNetProfitBrl
    val dailyTarget = uiState.monthlyAnalytics?.adjustedDailyGoalTodayBrl
        ?: uiState.goalConfig.dailyGoalBrl
    val todayEarned = fin.todayGrossRevenueBrl
    val rawProgress = if (dailyTarget > 0.0) (todayEarned / dailyTarget).toFloat().coerceIn(0f, 1f) else 0f
    val animatedGoalProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "home_daily_goal_progress"
    )
    val goalPct = if (dailyTarget > 0.0) ((todayEarned / dailyTarget) * 100.0).toInt().coerceAtLeast(0) else 0

    val openJourney = uiState.currentOpenJourney
    val liveDistanceKm = maxOf(
        fin.todayDistanceKm,
        openJourney?.gpsDistanceKm ?: 0.0,
        uiState.liveGpsTelemetry.sessionGpsKm
    )
    val workedHours = totalTodayWorkedMs / 3_600_000.0
    val hasValidTime = totalTodayWorkedMs >= 60_000L
    val avgSpeedKmh = if (hasValidTime && liveDistanceKm > 0.1) liveDistanceKm / workedHours else null
    val perKmToday = if (liveDistanceKm > 0.1) fin.todayNetRideEarningsBrl / liveDistanceKm else null
    val perHourToday = if (hasValidTime && fin.todayNetRideEarningsBrl > 0.0) fin.todayNetRideEarningsBrl / workedHours else null

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_financial_panel"),
        shape = RoundedCornerShape(24.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.45f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(colors = listOf(Color(0xFF1A1F4A), CardNavy)))
                .padding(18.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.AccountBalanceWallet,
                            contentDescription = null,
                            tint = RodaYellow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Resumo de Hoje", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MidnightBg.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, BorderNavy)
                    ) {
                        Text(
                            text = "Líquido ${RodaFormatters.brl(netProfit)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("BRUTO HOJE", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = RodaFormatters.brl(fin.todayGrossRevenueBrl),
                    style = MetricHeroNumberStyle,
                    color = RodaYellow
                )
                Text(
                    text = "Líquido ${RodaFormatters.brl(netProfit)}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (netProfit >= 0.0) ProfitGreen else AlertRed
                )
                if (fin.todayExpensesBrl > 0.0) {
                    Text(
                        text = "Inclui -${RodaFormatters.brl(fin.todayExpensesBrl)} em gastos extras hoje",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFF8A9B)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Linha 1: Corridas | Km rodados | Km médio/h
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeroStatTile(
                        label = "Corridas",
                        value = fin.todayRidesCount.toString(),
                        valueColor = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    HeroStatTile(
                        label = "Km rodados",
                        value = RodaFormatters.km(liveDistanceKm),
                        valueColor = Color(0xFF38BDF8),
                        modifier = Modifier.weight(1f)
                    )
                    HeroStatTile(
                        label = "Km médio/h",
                        value = avgSpeedKmh?.let { "${"%.1f".format(Locale("pt", "BR"), it)} km/h" } ?: "--",
                        valueColor = RodaYellow,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Linha 2: Média R$/km | Média R$/hora | Tempo ativo
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeroStatTile(
                        label = "Média R$/km",
                        value = perKmToday?.let { RodaFormatters.brl(it) } ?: "--",
                        valueColor = ProfitGreen,
                        modifier = Modifier.weight(1f)
                    )
                    HeroStatTile(
                        label = "Média R$/hora",
                        value = perHourToday?.let { "${RodaFormatters.brl(it)}/h" } ?: "--",
                        valueColor = ProfitGreen,
                        modifier = Modifier.weight(1f)
                    )
                    HeroStatTile(
                        label = "Tempo hoje",
                        value = if (totalTodayWorkedMs >= 60_000L) formatShortDuration(totalTodayWorkedMs) else "--",
                        valueColor = RodaPurple,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Gráfico de Meta de Hoje Aprimorado com marcos, gradiente e percentual animado
                val shortfall = (dailyTarget - todayEarned).coerceAtLeast(0.0)
                val barAccent = if (rawProgress >= 1f) ProfitGreen else RodaYellow
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenMetrics() }
                        .testTag("home_today_goal_strip"),
                    shape = RoundedCornerShape(16.dp),
                    color = MidnightBg.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, if (rawProgress >= 1f) ProfitGreen.copy(alpha = 0.55f) else BorderNavy)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Flag, contentDescription = null, tint = barAccent, modifier = Modifier.size(15.dp))
                                Text(
                                    text = "Meta: ${RodaFormatters.brl(todayEarned)} / ${RodaFormatters.brl(dailyTarget)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = barAccent.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "$goalPct%",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = barAccent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = "Editar",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = RodaPurple,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onEditGoalClick() }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(18.dp)
                        ) {
                            val cy = size.height / 2f
                            val barH = 10.dp.toPx()
                            drawRoundRect(
                                color = BorderNavy,
                                topLeft = Offset(0f, cy - barH / 2f),
                                size = Size(size.width, barH),
                                cornerRadius = CornerRadius(barH, barH)
                            )
                            if (animatedGoalProgress > 0f) {
                                drawRoundRect(
                                    brush = Brush.horizontalGradient(listOf(RodaPurple, RodaYellow, ProfitGreen)),
                                    topLeft = Offset(0f, cy - barH / 2f),
                                    size = Size((size.width * animatedGoalProgress).coerceAtLeast(barH), barH),
                                    cornerRadius = CornerRadius(barH, barH)
                                )
                            }
                            listOf(0.25f, 0.50f, 0.75f).forEach { tick ->
                                val tx = size.width * tick
                                drawLine(
                                    color = MidnightBg.copy(alpha = 0.75f),
                                    start = Offset(tx, cy - barH / 2f),
                                    end = Offset(tx, cy + barH / 2f),
                                    strokeWidth = 1.5.dp.toPx()
                                )
                            }
                            val tipX = (size.width * animatedGoalProgress).coerceIn(5.dp.toPx(), size.width - 5.dp.toPx())
                            if (animatedGoalProgress > 0.02f) {
                                drawCircle(color = barAccent.copy(alpha = 0.3f), radius = 7.5.dp.toPx(), center = Offset(tipX, cy))
                                drawCircle(color = barAccent, radius = 4.dp.toPx(), center = Offset(tipX, cy))
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (shortfall <= 0.0) "Meta do dia batida!" else "Faltam ${RodaFormatters.brl(shortfall)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (shortfall <= 0.0) ProfitGreen else TextMuted
                            )
                            Text(
                                text = "Ver análise completa →",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFF38BDF8)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStatTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MidnightBg.copy(alpha = 0.48f),
        border = BorderStroke(1.dp, BorderNavy.copy(alpha = 0.75f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, fontSize = 10.sp)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeWeatherMiniCard(
    radarState: RadarUiState,
    onOpenRadar: () -> Unit
) {
    val weather = radarState.weather
    val rainInsight = weather?.rainDemandInsight

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onOpenRadar() }
            .testTag("home_weather_mini_card"),
        shape = RoundedCornerShape(18.dp),
        color = CardNavy,
        border = BorderStroke(
            1.dp,
            if (rainInsight?.hasUpcomingRain == true) AlertAmber.copy(alpha = 0.5f) else Color(0xFF38BDF8).copy(alpha = 0.35f)
        )
    ) {
        Column(
            modifier = Modifier
                .background(Brush.linearGradient(listOf(Color(0xFF0E1D3D), CardNavy)))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (weather != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        QuickActionIconBadge(
                            icon = weatherMiniIcon(weather.currentCondition),
                            tint = weatherMiniTint(weather.currentCondition),
                            size = 40.dp
                        )
                        Column {
                            Text(
                                text = radarState.activeCity,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF38BDF8),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${weather.currentTempC.toInt()}°C",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = TextPrimary
                                )
                                Text(
                                    text = "${weather.currentDescription} • Sens. ${weather.apparentTempC.toInt()}°C",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Filled.WaterDrop, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(12.dp))
                            Text("${weather.humidityPct}%", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Filled.Air, contentDescription = null, tint = TextMuted, modifier = Modifier.size(12.dp))
                            Text("${weather.windSpeedKmh.toInt()} km/h", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    }
                }

                if (rainInsight?.hasUpcomingRain == true) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = AlertAmberContainer.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, AlertAmber.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = rainInsight.headline,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = RodaYellow,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Alta Demanda",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold, fontSize = 10.sp),
                                color = AlertAmber
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = rainInsight?.headline ?: "Sem chuva forte nas próximas horas",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Radar completo →",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF38BDF8)
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        QuickActionIconBadge(
                            icon = Icons.Filled.Thunderstorm,
                            tint = Color(0xFF38BDF8),
                            size = 38.dp
                        )
                        Column {
                            Text(
                                text = "Clima & Chuva • ${radarState.activeCity}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (radarState.isLoadingWeather) {
                                    "Atualizando previsão por horário..."
                                } else {
                                    "Toque para ver chuva por hora e eventos"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                    if (radarState.isLoadingWeather) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color(0xFF38BDF8), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Abrir Radar",
                            tint = Color(0xFF38BDF8)
                        )
                    }
                }
            }
        }
    }
}

private fun weatherMiniIcon(type: WeatherConditionType): ImageVector = when (type) {
    WeatherConditionType.CLEAR -> Icons.Filled.WbSunny
    WeatherConditionType.PARTLY_CLOUDY -> Icons.Filled.WbCloudy
    WeatherConditionType.CLOUDY, WeatherConditionType.FOG -> Icons.Filled.Cloud
    WeatherConditionType.DRIZZLE, WeatherConditionType.RAIN, WeatherConditionType.HEAVY_RAIN -> Icons.Filled.WaterDrop
    WeatherConditionType.THUNDERSTORM -> Icons.Filled.Thunderstorm
}

private fun weatherMiniTint(type: WeatherConditionType): Color = when (type) {
    WeatherConditionType.CLEAR -> RodaYellow
    WeatherConditionType.PARTLY_CLOUDY -> Color(0xFF93C5FD)
    WeatherConditionType.CLOUDY, WeatherConditionType.FOG -> TextSecondary
    WeatherConditionType.DRIZZLE, WeatherConditionType.RAIN, WeatherConditionType.HEAVY_RAIN -> Color(0xFF38BDF8)
    WeatherConditionType.THUNDERSTORM -> RodaPurple
}

@Composable
private fun JourneyControlCard(
    status: JourneyStatus,
    openJourney: JourneyEntity?,
    activeElapsedMillis: Long,
    gpsTrackingEnabled: Boolean,
    gpsPermissionGranted: Boolean,
    isLocationProviderEnabled: Boolean,
    liveGpsTelemetry: LiveGpsTelemetry,
    onRequestGpsPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onStartClick: () -> Unit,
    onPauseClick: () -> Unit,
    onResumeClick: () -> Unit,
    onFinishClick: () -> Unit,
    onUpdateManualKmClick: () -> Unit,
    onHistoryClick: () -> Unit
) {
    RodaNorteCard(modifier = Modifier.testTag("home_journey_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp)
            ) {
                Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Turno & Odômetro",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (openJourney != null) {
                            "Odômetro inicial: ${RodaFormatters.km(openJourney.startOdometerKm)}"
                        } else {
                            "GPS ao vivo + odômetro manual"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            when (status) {
                JourneyStatus.ACTIVE -> StatusPill("Ativa", ProfitGreen, ProfitGreenContainer, ProfitGreen)
                JourneyStatus.PAUSED -> StatusPill("Pausada", AlertAmber, AlertAmberContainer, AlertAmber)
                JourneyStatus.IDLE, JourneyStatus.FINISHED -> StatusPill("Aguardando", TextMuted, MidnightBg, TextSecondary)
            }
        }

        // Cronômetro ao vivo do Turno + Monitor Dual de KM
        if (openJourney != null && (status == JourneyStatus.ACTIVE || status == JourneyStatus.PAUSED)) {
            val liveGpsKm = maxOf(openJourney.gpsDistanceKm, liveGpsTelemetry.sessionGpsKm)
            val livePoints = maxOf(openJourney.gpsPointsCount, liveGpsTelemetry.pointsCount)
            val manualKm = openJourney.distanceKm
            val elapsedHours = activeElapsedMillis / 3_600_000.0
            val shiftDistanceKm = maxOf(liveGpsKm, manualKm)
            val shiftAvgSpeed = if (activeElapsedMillis >= 60_000L && shiftDistanceKm > 0.1) {
                shiftDistanceKm / elapsedHours
            } else {
                null
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Barra de Tempo do Turno ao vivo
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("journey_live_timer_card"),
                shape = RoundedCornerShape(14.dp),
                color = MidnightBg.copy(alpha = 0.85f),
                border = BorderStroke(
                    1.dp,
                    if (status == JourneyStatus.ACTIVE) ProfitGreen.copy(alpha = 0.45f) else AlertAmber.copy(alpha = 0.45f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = if (status == JourneyStatus.ACTIVE) ProfitGreen else AlertAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Column {
                            Text(
                                text = "Início às ${RodaFormatters.timeOnly(openJourney.startedAtMillis)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = TextSecondary
                            )
                            if (shiftAvgSpeed != null) {
                                Text(
                                    text = "Média no turno: ${"%.1f".format(Locale("pt", "BR"), shiftAvgSpeed)} km/h",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = TextMuted
                                )
                            }
                        }
                    }
                    Text(
                        text = formatHmsDuration(activeElapsedMillis),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (status == JourneyStatus.ACTIVE) ProfitGreen else AlertAmber,
                        modifier = Modifier.testTag("journey_live_timer")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_dual_km_monitor"),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Box 1: Monitor KM via GPS ao vivo
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = MidnightBg,
                    border = BorderStroke(
                        1.dp,
                        if (gpsTrackingEnabled && gpsPermissionGranted && isLocationProviderEnabled && status == JourneyStatus.ACTIVE) {
                            ProfitGreen.copy(alpha = 0.6f)
                        } else {
                            AlertAmber.copy(alpha = 0.45f)
                        }
                    )
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Filled.GpsFixed,
                                contentDescription = null,
                                tint = if (gpsTrackingEnabled && gpsPermissionGranted && isLocationProviderEnabled) ProfitGreen else AlertAmber,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "KM VIA GPS",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold, fontSize = 10.sp),
                                color = if (gpsTrackingEnabled && gpsPermissionGranted) ProfitGreen else AlertAmber
                            )
                        }
                        Text(
                            text = "+${RodaFormatters.km(liveGpsKm)}",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = TextPrimary,
                            modifier = Modifier.testTag("journey_gps_km_value")
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Speed, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(12.dp))
                            Text(
                                text = if (liveGpsTelemetry.currentSpeedKmh >= 1.5) {
                                    "${liveGpsTelemetry.currentSpeedKmh.toInt()} km/h • $livePoints pts"
                                } else if (liveGpsTelemetry.accuracyMeters > 0f) {
                                    "±${liveGpsTelemetry.accuracyMeters.toInt()}m • $livePoints pts"
                                } else {
                                    "$livePoints pontos GPS"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (gpsTrackingEnabled && !gpsPermissionGranted) {
                            Text(
                                text = "Permitir GPS →",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = RodaYellow,
                                modifier = Modifier
                                    .clickable { onRequestGpsPermission() }
                                    .padding(top = 2.dp)
                            )
                        } else if (gpsTrackingEnabled && !isLocationProviderEnabled) {
                            Text(
                                text = "Ligar GPS Android →",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = RodaYellow,
                                modifier = Modifier
                                    .clickable { onOpenLocationSettings() }
                                    .padding(top = 2.dp)
                            )
                        }
                    }
                }

                // Box 2: Monitor KM Manual (Odômetro do Painel)
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onUpdateManualKmClick() }
                        .testTag("journey_manual_km_card"),
                    shape = RoundedCornerShape(14.dp),
                    color = MidnightBg,
                    border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "KM MANUAL",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold, fontSize = 10.sp),
                                color = RodaYellow
                            )
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = "Atualizar Km Manual",
                                tint = RodaYellow,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = "+${RodaFormatters.km(manualKm)}",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = TextPrimary,
                            modifier = Modifier.testTag("journey_manual_km_value")
                        )
                        Text(
                            text = "Toque p/ atualizar odômetro",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (status == JourneyStatus.PAUSED) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Turno pausado. Retome para continuar contando o tempo ou encerrar.",
                style = MaterialTheme.typography.bodySmall,
                color = AlertAmber
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        AnimatedContent(
            targetState = status,
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
            label = "journey_buttons_transition"
        ) { targetStatus ->
            when (targetStatus) {
                JourneyStatus.IDLE, JourneyStatus.FINISHED -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onStartClick,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("journey_start_button"),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg)
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Abrir Turno",
                                fontSize = 14.sp,
                                maxLines = 1,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MidnightBg,
                            border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.6f))
                        ) {
                            IconButton(
                                onClick = onHistoryClick,
                                modifier = Modifier
                                    .size(50.dp)
                                    .testTag("journey_history_button")
                            ) {
                                Icon(Icons.Filled.History, contentDescription = "Histórico de turnos", tint = RodaPurple)
                            }
                        }
                    }
                }
                JourneyStatus.ACTIVE -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onPauseClick,
                            modifier = Modifier.weight(1f).height(46.dp).testTag("journey_pause_button"),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            border = BorderStroke(1.2.dp, AlertAmber),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = AlertAmberContainer.copy(alpha = 0.35f),
                                contentColor = AlertAmber
                            )
                        ) {
                            Icon(Icons.Filled.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                "Pausar",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Button(
                            onClick = onFinishClick,
                            modifier = Modifier.weight(1f).height(46.dp).testTag("journey_finish_button"),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AlertRed, contentColor = TextPrimary)
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                "Encerrar",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MidnightBg,
                            border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.6f))
                        ) {
                            IconButton(
                                onClick = onHistoryClick,
                                modifier = Modifier
                                    .size(50.dp)
                                    .testTag("journey_history_button")
                            ) {
                                Icon(Icons.Filled.History, contentDescription = "Histórico de turnos", tint = RodaPurple)
                            }
                        }
                    }
                }
                JourneyStatus.PAUSED -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onResumeClick,
                            modifier = Modifier.weight(1.2f).height(46.dp).testTag("journey_resume_button"),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ProfitGreen, contentColor = MidnightBg)
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                "Retomar",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        OutlinedButton(
                            onClick = {},
                            enabled = false,
                            modifier = Modifier.weight(0.8f).height(46.dp).testTag("journey_finish_disabled_button"),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) {
                            Text("Encerrar", fontSize = 13.sp, color = TextMuted, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

private fun formatHmsDuration(millis: Long): String {
    val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
    val h = totalSeconds / 3600L
    val m = (totalSeconds % 3600L) / 60L
    val s = totalSeconds % 60L
    return "%02d:%02d:%02d".format(h, m, s)
}

private fun formatShortDuration(millis: Long): String {
    val totalMinutes = (millis / 60_000L).coerceAtLeast(0L)
    val h = totalMinutes / 60L
    val m = totalMinutes % 60L
    return if (h > 0L) "${h}h ${m.toString().padStart(2, '0')}m" else "${m}min"
}

@Composable
private fun DailyExpensesSummaryCard(
    todayExpensesCount: Int,
    todayExpensesTotalBrl: Double,
    latestExpenseDescription: String?,
    onAddExpenseClick: () -> Unit,
    onViewAllClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onViewAllClick() }
            .testTag("home_expenses_card"),
        shape = RoundedCornerShape(16.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, if (todayExpensesTotalBrl > 0.0) AlertRed.copy(alpha = 0.45f) else BorderNavy)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                QuickActionIconBadge(
                    icon = Icons.Filled.ReceiptLong,
                    tint = Color(0xFFFF6B81),
                    size = 40.dp
                )
                Column {
                    Text(
                        text = if (todayExpensesCount > 0) {
                            "Gastos Hoje: -${RodaFormatters.brl(todayExpensesTotalBrl)}"
                        } else {
                            "Gastos Extras do Dia"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Text(
                        text = if (todayExpensesCount > 0) {
                            "$todayExpensesCount item(ns) • Último: ${latestExpenseDescription ?: "Despesa"}"
                        } else {
                            "Café, lanche, pneu, lavagem ou manutenção rápida"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = RodaYellow,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onAddExpenseClick() }
                    .testTag("home_add_expense_quick_button")
            ) {
                Text(
                    text = "+ Gasto",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = MidnightBg,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickActionsStrip(
    isEv: Boolean,
    onFuelClick: () -> Unit,
    onExpenseClick: () -> Unit,
    onRidesClick: () -> Unit,
    onMetricsClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_quick_actions_row"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HomeQuickActionTile(
            icon = if (isEv) Icons.Filled.EvStation else Icons.Filled.LocalGasStation,
            label = if (isEv) "Recarga" else "Abastecer",
            tint = RodaYellow,
            onClick = onFuelClick,
            modifier = Modifier.weight(1f).testTag("fueling_register_button")
        )
        HomeQuickActionTile(
            icon = Icons.Filled.ReceiptLong,
            label = "Gastos",
            tint = Color(0xFFFF6B81),
            onClick = onExpenseClick,
            modifier = Modifier.weight(1f).testTag("home_quick_expense_button")
        )
        HomeQuickActionTile(
            icon = Icons.Filled.DirectionsCar,
            label = "Corridas",
            tint = Color(0xFF38BDF8),
            onClick = onRidesClick,
            modifier = Modifier.weight(1f).testTag("home_quick_rides_button")
        )
        HomeQuickActionTile(
            icon = Icons.AutoMirrored.Outlined.TrendingUp,
            label = "Métricas",
            tint = ProfitGreen,
            onClick = onMetricsClick,
            modifier = Modifier.weight(1f).testTag("home_quick_metrics_button")
        )
    }
}

@Composable
private fun HomeQuickActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, BorderNavy)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QuickActionIconBadge(icon = icon, tint = tint, size = 40.dp)
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeQuickMenuSheetContent(
    driverName: String,
    onProfileClick: () -> Unit,
    onGoalsClick: () -> Unit,
    onExpensesClick: () -> Unit,
    onJourneysHistoryClick: () -> Unit,
    onMaintenanceClick: () -> Unit,
    onMuralClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("home_quick_menu_sheet"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Central do Motorista",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = TextPrimary
                )
                Text(
                    text = "Acesso rápido • $driverName",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(shape = RoundedCornerShape(50), color = RodaPurpleSubtle) {
                Text(
                    text = "Atalhos",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = RodaYellow,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        HorizontalDivider(color = BorderNavy)

        // Destaque compacto no topo para Configurações completas (Overlay, Robô, Veículo e Sistema)
        QuickMenuRow(
            icon = Icons.Filled.Settings,
            title = "Configurações, Robô & Overlay",
            subtitle = "Semáforo, captura ADM, bairros, veículo e servidor",
            tint = RodaYellow,
            onClick = onSettingsClick
        )

        // Grade 2x3 compacta para abrir tudo fluido sem precisar arrastar
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickMenuGridTile(
                    icon = Icons.Filled.ReceiptLong,
                    title = "Gastos Extras",
                    subtitle = "Café, lanche, pneus",
                    tint = Color(0xFFFF6B81),
                    onClick = onExpensesClick,
                    modifier = Modifier.weight(1f)
                )
                QuickMenuGridTile(
                    icon = Icons.Filled.Flag,
                    title = "Minhas Metas",
                    subtitle = "Meta e diluição",
                    tint = RodaYellow,
                    onClick = onGoalsClick,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickMenuGridTile(
                    icon = Icons.Filled.Person,
                    title = "Meu Perfil",
                    subtitle = "Conta e cidade foco",
                    tint = Color(0xFF38BDF8),
                    onClick = onProfileClick,
                    modifier = Modifier.weight(1f)
                )
                QuickMenuGridTile(
                    icon = Icons.Filled.History,
                    title = "Jornadas",
                    subtitle = "Turnos e km GPS",
                    tint = RodaPurple,
                    onClick = onJourneysHistoryClick,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickMenuGridTile(
                    icon = Icons.Filled.Build,
                    title = "Manutenção",
                    subtitle = "Alertas e custo/km",
                    tint = ProfitGreen,
                    onClick = onMaintenanceClick,
                    modifier = Modifier.weight(1f)
                )
                QuickMenuGridTile(
                    icon = Icons.Filled.Campaign,
                    title = "Mural & Avisos",
                    subtitle = "Comunicados ADM",
                    tint = AlertAmber,
                    onClick = onMuralClick,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun QuickMenuGridTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        color = MidnightBg.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, BorderNavy)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            QuickActionIconBadge(icon = icon, tint = tint, size = 34.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuickMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        color = MidnightBg.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            QuickActionIconBadge(icon = icon, tint = tint, size = 36.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = TextMuted
            )
        }
    }
}
