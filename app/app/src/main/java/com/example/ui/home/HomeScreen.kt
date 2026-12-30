package com.example.ui.home

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EvStation
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.location.DriverLocationHelper
import com.example.core.location.LiveGpsTelemetry
import com.example.core.time.RodaTime
import com.example.data.local.ExpenseCategory
import com.example.data.local.JourneyEntity
import com.example.data.local.JourneyStatus
import com.example.data.local.VehiclePropulsionType
import com.example.domain.maintenance.MaintenanceSummary
import com.example.service.RodaNorteLocationService
import com.example.service.SystemPermissionsHelper
import com.example.ui.components.AutoShrinkText
import com.example.ui.components.RodaFormatters
import com.example.ui.components.rememberReducedMotion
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
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import java.util.Calendar
import kotlinx.coroutines.delay
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Size
import com.example.ui.components.QuickActionIconBadge
import com.example.ui.components.RodaNorteCard
import com.example.ui.theme.TextSecondary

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
    onRefreshWeather: () -> Unit = {},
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
    var showWeatherDialog by remember { mutableStateOf(false) }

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
        while (uiState.journeyStatus == JourneyStatus.ACTIVE || uiState.journeyStatus == JourneyStatus.PAUSED) {
            liveNowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val openJourney = uiState.currentOpenJourney
    val openJourneyTotalPausedMs = remember(openJourney, uiState.journeyStatus, liveNowMillis) {
        if (openJourney == null) 0L else {
            val basePaused = openJourney.totalPausedMillis.coerceAtLeast(0L)
            val ongoingPause = if (uiState.journeyStatus == JourneyStatus.PAUSED) {
                val pausedAt = openJourney.pausedAtMillis
                if (pausedAt != null) (liveNowMillis - pausedAt).coerceAtLeast(0L) else 0L
            } else 0L
            basePaused + ongoingPause
        }
    }
    val openJourneyActiveMs = remember(openJourney, openJourneyTotalPausedMs, liveNowMillis) {
        if (openJourney == null) 0L else {
            (liveNowMillis - openJourney.startedAtMillis - openJourneyTotalPausedMs).coerceAtLeast(0L)
        }
    }
    val todayFinishedJourneysMs = remember(uiState.journeyHistory, uiState.dayViewStartMillis) {
        val dayStart = uiState.dayViewStartMillis.takeIf { it > 0L }
            ?: RodaTime.startOfDayMillis(System.currentTimeMillis())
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

    val pendingSetupCount = firstSteps.count { !it.done }
    val showShiftControls = uiState.journeyStatus == JourneyStatus.ACTIVE || uiState.journeyStatus == JourneyStatus.PAUSED
    val openJourneyGpsKm = maxOf(
        uiState.currentOpenJourney?.gpsDistanceKm ?: 0.0,
        uiState.liveGpsTelemetry.sessionGpsKm
    )
    val liveDistanceKm = maxOf(uiState.financialSummary.todayDistanceKm, openJourneyGpsKm)
    val manualKmAdded = ((uiState.currentOpenJourney?.distanceKm ?: 0.0) - openJourneyGpsKm).coerceAtLeast(0.0)
    val workedHours = totalTodayWorkedMs / 3_600_000.0
    val avgPerHourToday = if (workedHours >= 0.02 && uiState.financialSummary.todayNetRideEarningsBrl > 0.0) {
        uiState.financialSummary.coverage.realNetProfitBrl / workedHours
    } else 0.0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
    ) {
        // Topo fixo: cabeçalho minimalista + faixa fina de Hard-Lock (quando travado)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 6.dp)
                .testTag("home_fixed_top"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CockpitHeader(
                driverName = uiState.driver?.fullName?.substringBefore(" ") ?: "Motorista",
                roleBadge = uiState.driver?.role
                    ?.takeIf { it == com.example.core.security.UserAccountRole.ADMIN }
                    ?.displayName,
                cityLabel = uiState.driver?.city?.takeIf { it.isNotBlank() } ?: radarState.activeCity,
                journeyStatus = uiState.journeyStatus,
                unreadNotifications = uiState.unreadNotificationsCount,
                onNotificationsClick = {
                    onMarkNotificationsRead()
                    onNavigateToMural()
                }
            )

            // Faixa fina e compacta de trava do robô (somente quando realmente travado)
            if (uiState.robotRuntime.isHardLocked && uiState.driver?.robotEnabled != false) {
                com.example.ui.components.RobotHardLockBanner(
                    runtime = uiState.robotRuntime,
                    onUnlockClick = onUnlockRobot
                )
            }
        }

        // Meio rolável como rede de segurança (rodapé fixo no Scaffold)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 10.dp)
                .testTag("home_column"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            // Banner discreto de pausa automática por GPS
            if (uiState.gpsAutoPaused) {
                GpsAutoPauseBanner(
                    stoppedMinutes = uiState.gpsInactivityMinutes,
                    onResumeClick = onResumeJourney
                )
            }

            // 2. Hero Card Cockpit de Hoje com Velocímetro Radial Lucro/km e Meta
            CockpitHeroCard(
                uiState = uiState,
                totalTodayWorkedMs = totalTodayWorkedMs,
                onOpenMetrics = onNavigateToMetrics,
                onEditGoalClick = onNavigateToGoals,
                onCostPerKmClick = onNavigateToCarCosts
            )

            // 3. 4 KPIs compactos: Corridas | Rodados | Tempo Ativo | R$/Hora
            CockpitKpiGridRow(
                ridesCount = uiState.financialSummary.todayRidesCount,
                distanceKm = liveDistanceKm,
                activeWorkedMs = totalTodayWorkedMs,
                avgPerHourBrl = avgPerHourToday,
                onRidesClick = onNavigateToRides,
                onMetricsClick = onNavigateToMetrics
            )

            // 4. Turno ao vivo (GPS + Manual) + Previsão do Tempo compacta lado a lado
            CockpitShiftAndWeatherRow(
                status = uiState.journeyStatus,
                openJourney = uiState.currentOpenJourney,
                activeElapsedMillis = openJourneyActiveMs,
                totalPausedMillis = openJourneyTotalPausedMs,
                gpsKm = openJourneyGpsKm,
                manualKm = manualKmAdded,
                radarState = radarState,
                cityFallback = uiState.driver?.city?.takeIf { it.isNotBlank() } ?: radarState.activeCity,
                onEditManualKmClick = { showManualOdoDialog = true },
                onStartShiftClick = { showStartJourneyDialog = true },
                onHistoryClick = { showJourneyHistorySheet = true },
                onWeatherClick = {
                    showWeatherDialog = true
                    if (radarState.weather == null && !radarState.isLoadingWeather) {
                        onRefreshWeather()
                    }
                }
            )

            // 5. Ações rápidas minimalistas (+ Gasto | Manutenção)
            CockpitQuickActionsRow(
                maintenanceAlertCount = maintenanceSummary.overdueCount + maintenanceSummary.warningCount,
                onAddExpenseClick = { showExpenseDialog = true },
                onOpenMaintenanceClick = onNavigateToMaintenance
            )

            // 7. Atalho compacto de permissões pendentes (não polui quando concluído)
            if (!firstStepsDismissed && pendingSetupCount > 0) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AlertAmberContainer,
                    border = BorderStroke(1.dp, AlertAmber.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onNavigateToSettings() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "$pendingSetupCount permissões pendentes para o robô",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = AlertAmber,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            firstStepsDismissed = true
                            firstStepsPrefs.edit().putBoolean("first_steps_dismissed", true).apply()
                        }) {
                            Text("Ocultar", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }

        // Rodapé fixo: Pausar/Retomar | Encerrar sempre visíveis, sem
        // depender da rolagem do meio (regra da escala real do S23).
        if (showShiftControls) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 10.dp)
                    .testTag("home_fixed_footer")
            ) {
                CockpitShiftControlsRow(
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
                    onFinishClick = { showFinishJourneyDialog = true }
                )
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

    if (showWeatherDialog) {
        HomeWeatherForecastDialog(
            radarState = radarState,
            cityFallback = uiState.driver?.city?.takeIf { it.isNotBlank() } ?: radarState.activeCity,
            onRefresh = onRefreshWeather,
            onOpenFullRadar = onNavigateToRadar,
            onDismiss = { showWeatherDialog = false }
        )
    }

}


/**
 * Botões do rodapé fixo da Início (52dp, fora do scroll, acima da
 * navegação): Pausar/Retomar + Encerrar com turno aberto — mesma
 * largura (weight 1/1) e mesma altura, sem achatamento —; Abrir Turno
 * + histórico sem turno. Nunca flutuam sobre o conteúdo rolável.
 */
@Composable
fun JourneyBottomBar(
    status: JourneyStatus,
    dense: Boolean = false,
    onStartClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onPauseClick: () -> Unit,
    onResumeClick: () -> Unit,
    onFinishClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val barHeight = if (dense) 48.dp else 52.dp
    Row(
        modifier = modifier.fillMaxWidth().height(barHeight),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when (status) {
            JourneyStatus.ACTIVE, JourneyStatus.PAUSED -> {
                val isActive = status == JourneyStatus.ACTIVE
                OutlinedButton(
                    onClick = if (isActive) onPauseClick else onResumeClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(barHeight)
                        .testTag("home_pause_resume_button"),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    border = BorderStroke(
                        1.2.dp,
                        if (isActive) AlertAmber else ProfitGreen
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isActive) {
                            AlertAmberContainer.copy(alpha = 0.35f)
                        } else {
                            ProfitGreenContainer.copy(alpha = 0.55f)
                        },
                        contentColor = if (isActive) AlertAmber else ProfitGreen
                    )
                ) {
                    Icon(
                        if (isActive) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (isActive) "Pausar" else "Retomar",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            letterSpacing = 0.sp
                        ),
                        maxLines = 1
                    )
                }
                Button(
                    onClick = onFinishClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(barHeight)
                        .testTag("home_finish_button"),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AlertRed,
                        contentColor = TextPrimary
                    )
                ) {
                    Icon(
                        Icons.Filled.Stop,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Encerrar",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            letterSpacing = 0.sp
                        ),
                        maxLines = 1
                    )
                }
            }
            JourneyStatus.IDLE, JourneyStatus.FINISHED -> {
                Button(
                    onClick = onStartClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(barHeight)
                        .testTag("journey_start_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RodaYellow,
                        contentColor = MidnightBg
                    )
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        "Abrir Turno",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            letterSpacing = 0.sp
                        ),
                        maxLines = 1
                    )
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CardNavy,
                    border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.6f))
                ) {
                    IconButton(
                        onClick = onHistoryClick,
                        modifier = Modifier.size(barHeight).testTag("journey_history_button")
                    ) {
                        Icon(
                            Icons.Filled.History,
                            contentDescription = "Histórico de turnos",
                            tint = RodaPurple
                        )
                    }
                }
            }
        }
    }
}

/**
 * Pausa automática por inatividade de GPS, variante compacta de 1 linha
 * (48dp) na zona fixa do topo: texto + Retomar.
 */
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
            .height(48.dp)
            .testTag("gps_auto_pause_banner"),
        shape = RoundedCornerShape(14.dp),
        color = CardNavy,
        border = BorderStroke(1.5.dp, AlertAmber.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Pause,
                contentDescription = null,
                tint = AlertAmber,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "Turno pausado: GPS parado há $timeLabel",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                ),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onResumeClick() }
                    .semantics {
                        role = Role.Button
                        contentDescription = "Retomar turno"
                    }
                    .padding(horizontal = 12.dp)
                    .testTag("gps_auto_pause_resume_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = ProfitGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        "Retomar",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = ProfitGreen,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Atalhos Manutenção | Financeiro. Com abastecimento registrado, o
 * último abastecimento entra como terceiro tile na mesma linha (toque
 * abre o histórico); nesse modo e no compacto os subtítulos somem
 * antes de qualquer título/valor. Último bloco do meio rolável: fica
 * 100% inteiro ao rolar até o fim, sem passar sob o rodapé fixo.
 */
@Composable
private fun HomeMaintenanceFinanceRow(
    maintenanceSummary: MaintenanceSummary,
    latestFuelingLabel: String?,
    latestFuelingIsElectric: Boolean,
    compact: Boolean,
    dense: Boolean = false,
    onOpenMaintenance: () -> Unit,
    onOpenFinance: () -> Unit,
    onOpenFuelingHistory: () -> Unit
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
            "${nextItem.item.title} em " +
                RodaFormatters.km(nextItem.kmRemaining.coerceAtLeast(0.0))
        else -> "Óleo, pneus e revisões"
    }
    val showSubtitles = !compact && latestFuelingLabel == null
    // No denso o tile é horizontal e estreito: subtítulo curto que
    // nunca corta ("Faltam 1.460,0 km"); o texto completo continua na
    // semântica do tile e na tela de Manutenção.
    val maintenanceSubtitleShown = if (!dense) {
        maintenanceSubtitle
    } else {
        when {
            maintenanceSummary.overdueCount > 0 ->
                "${maintenanceSummary.overdueCount} vencida(s)"
            maintenanceSummary.warningCount > 0 ->
                "${maintenanceSummary.warningCount} próxima(s)"
            nextItem != null ->
                "Faltam ${RodaFormatters.km(nextItem.kmRemaining.coerceAtLeast(0.0))}"
            else -> "Óleo, pneus e revisões"
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth().height(
            when {
                dense -> 52.dp
                compact -> 68.dp
                else -> 72.dp
            }
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HomeShortcutTile(
            icon = Icons.Filled.Build,
            title = "Manutenção",
            subtitle = if (showSubtitles) maintenanceSubtitleShown else null,
            subtitleColor = if (alertCount > 0) AlertAmber else TextMuted,
            tint = RodaYellow,
            borderColor = when {
                maintenanceSummary.overdueCount > 0 -> AlertRed.copy(alpha = 0.65f)
                alertCount > 0 -> AlertAmber.copy(alpha = 0.65f)
                else -> BorderNavy
            },
            badgeCount = alertCount,
            badgeColor = if (maintenanceSummary.overdueCount > 0) AlertRed else AlertAmber,
            contentDescription = "Abrir Manutenção. $maintenanceSubtitle",
            onClick = onOpenMaintenance,
            dense = dense,
            modifier = Modifier.weight(1f).testTag("home_maintenance_card")
        )
        HomeShortcutTile(
            icon = Icons.Filled.CalendarMonth,
            title = "Financeiro",
            subtitle = if (showSubtitles) "Agenda, gastos e metas" else null,
            subtitleColor = TextMuted,
            tint = ProfitGreen,
            borderColor = BorderNavy,
            badgeCount = 0,
            badgeColor = AlertAmber,
            contentDescription = "Abrir Financeiro. Agenda, gastos e metas",
            onClick = onOpenFinance,
            dense = dense,
            modifier = Modifier.weight(1f).testTag("home_finance_card")
        )
        if (latestFuelingLabel != null) {
            HomeShortcutTile(
                icon = if (latestFuelingIsElectric) {
                    Icons.Filled.EvStation
                } else {
                    Icons.Filled.LocalGasStation
                },
                title = "Abastecer",
                subtitle = null,
                badgeText = if (compact) {
                    null
                } else {
                    latestFuelingLabel.substringAfter("• ").trim()
                },
                subtitleColor = TextMuted,
                tint = if (latestFuelingIsElectric) ProfitGreen else RodaYellow,
                borderColor = BorderNavy,
                badgeCount = 0,
                badgeColor = AlertAmber,
                contentDescription =
                    "Último abastecimento: $latestFuelingLabel. Abrir histórico",
                onClick = onOpenFuelingHistory,
                dense = dense,
                modifier = Modifier.weight(1f).testTag("home_latest_fueling_pill")
            )
        }
    }
}

@Composable
private fun HomeShortcutTile(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    subtitleColor: Color,
    tint: Color,
    borderColor: Color,
    badgeCount: Int,
    badgeColor: Color,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    dense: Boolean = false
) {
    Surface(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
            },
        shape = RoundedCornerShape(14.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, borderColor)
    ) {
        // Normal (462): ícone sobre o rótulo, centralizado, sem chevron.
        // Denso (463): ícone à esquerda e título+subtítulo à direita,
        // mesmos textos, para o tile cair de 72dp para 56dp sem perder
        // o subtítulo (ex.: próximo item de manutenção).
        val iconWithBadge: @Composable () -> Unit = {
            Box(contentAlignment = Alignment.TopEnd) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(if (dense) 20.dp else 22.dp)
                )
                if (badgeCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = badgeColor,
                        modifier = Modifier
                            .offset(x = 8.dp, y = (-4).dp)
                            .testTag("home_maintenance_badge")
                    ) {
                        Text(
                            text = badgeCount.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 9.sp,
                                lineHeight = 11.sp
                            ),
                            color = MidnightBg,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
        val texts: @Composable (TextAlign) -> Unit = { align ->
            AutoShrinkText(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = if (dense) 13.5.sp else 14.sp,
                    lineHeight = if (dense) 15.sp else 16.sp,
                    letterSpacing = 0.sp
                ),
                color = TextPrimary,
                textAlign = align,
                modifier = Modifier.fillMaxWidth()
            )
            if (subtitle != null) {
                AutoShrinkText(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        letterSpacing = 0.sp
                    ),
                    color = subtitleColor,
                    textAlign = align,
                    modifier = Modifier.fillMaxWidth()
                )
            } else if (badgeText != null) {
                // Último abastecimento como badge compacto sob o rótulo,
                // sem truncar o título nem o valor (auto-shrink).
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MidnightBg.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, BorderNavy)
                ) {
                    AutoShrinkText(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            lineHeight = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = subtitleColor,
                        textAlign = TextAlign.Center,
                        fillWidth = false,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }
        if (dense) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                iconWithBadge()
                Column(modifier = Modifier.weight(1f)) {
                    texts(TextAlign.Start)
                }
            }
        } else {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                iconWithBadge()
                Spacer(modifier = Modifier.height(3.dp))
                texts(TextAlign.Center)
            }
        }
    }
}
