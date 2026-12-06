package com.example.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Thunderstorm
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import android.provider.Settings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.AppContainer
import com.example.core.security.AuthenticatedSession
import com.example.core.security.UserAccountRole
import com.example.service.RodaNorteOverlayService
import com.example.data.local.VehiclePropulsionType
import com.example.data.repository.AccessBlockInfo
import com.example.ui.admin.AdminPanelScreen
import com.example.ui.admin.AdminViewModel
import com.example.ui.components.RodaNorteSplashLoadingScreen
import com.example.ui.home.HomeScreen
import com.example.ui.home.HomeViewModel
import com.example.ui.home.RegisterExpenseDialog
import com.example.ui.home.RegisterFuelingDialog
import com.example.ui.login.AccessBlockedScreen
import com.example.ui.login.LoginScreen
import com.example.ui.login.LoginViewModel
import com.example.ui.sections.AppSectionsViewModel
import com.example.ui.sections.FinanceCalendarScreen
import com.example.ui.sections.MaintenanceScreen
import com.example.ui.sections.MetricsScreen
import com.example.ui.sections.MuralScreen
import com.example.ui.sections.ProfileScreen
import com.example.ui.sections.RidesScreen
import com.example.ui.sections.SettingsScreen
import com.example.ui.sections.WeatherEventsScreen
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NightNavy
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.RodaYellowSubtle
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.serialization.Serializable

sealed interface RodaNorteDestination {
    @Serializable
    data object Home : RodaNorteDestination

    @Serializable
    data object Metrics : RodaNorteDestination

    @Serializable
    data object Rides : RodaNorteDestination

    @Serializable
    data object FinanceCalendar : RodaNorteDestination

    @Serializable
    data object Radar : RodaNorteDestination

    @Serializable
    data object Maintenance : RodaNorteDestination

    @Serializable
    data object Mural : RodaNorteDestination

    @Serializable
    data object Settings : RodaNorteDestination

    @Serializable
    data object Profile : RodaNorteDestination
}

data class TopLevelNavItem(
    val route: RodaNorteDestination,
    val tag: String,
    val label: String,
    val railLabel: String = label,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

val rodaNorteTopLevelDestinations = listOf(
    TopLevelNavItem(
        route = RodaNorteDestination.Home,
        tag = "nav_home",
        label = "Início",
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home
    ),
    TopLevelNavItem(
        route = RodaNorteDestination.Metrics,
        tag = "nav_metrics",
        label = "Métricas",
        selectedIcon = Icons.Filled.BarChart,
        unselectedIcon = Icons.Outlined.BarChart
    ),
    TopLevelNavItem(
        route = RodaNorteDestination.Rides,
        tag = "nav_rides",
        label = "Corridas",
        selectedIcon = Icons.Filled.DirectionsCar,
        unselectedIcon = Icons.Outlined.DirectionsCar
    ),
    TopLevelNavItem(
        route = RodaNorteDestination.FinanceCalendar,
        tag = "nav_finance_calendar",
        label = "Financeiro",
        railLabel = "Financeiro",
        selectedIcon = Icons.Filled.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth
    ),
    TopLevelNavItem(
        route = RodaNorteDestination.Radar,
        tag = "nav_radar",
        label = "Radar",
        railLabel = "Clima & Eventos",
        selectedIcon = Icons.Filled.Thunderstorm,
        unselectedIcon = Icons.Outlined.Thunderstorm
    ),
    TopLevelNavItem(
        route = RodaNorteDestination.Maintenance,
        tag = "nav_maintenance",
        label = "Manut.",
        railLabel = "Manutenção",
        selectedIcon = Icons.Filled.Build,
        unselectedIcon = Icons.Outlined.Build
    ),
    TopLevelNavItem(
        route = RodaNorteDestination.Mural,
        tag = "nav_mural",
        label = "Mural",
        selectedIcon = Icons.Filled.Campaign,
        unselectedIcon = Icons.Outlined.Campaign
    ),
    TopLevelNavItem(
        route = RodaNorteDestination.Settings,
        tag = "nav_settings",
        label = "Config.",
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings
    ),
    TopLevelNavItem(
        route = RodaNorteDestination.Profile,
        tag = "nav_profile",
        label = "Perfil",
        selectedIcon = Icons.Filled.Person,
        unselectedIcon = Icons.Outlined.Person
    )
)

// Barra inferior enxuta no celular (5 abas principais): Agenda & Faturamento separada das Corridas; Config., Manut., Mural e Perfil ficam 1 toque no menu da Home.
val rodaNorteBottomBarDestinations = listOf(
    rodaNorteTopLevelDestinations[0], // Início
    rodaNorteTopLevelDestinations[1], // Métricas (Termômetro Interativo, Mapa de Calor & IA)
    rodaNorteTopLevelDestinations[2], // Corridas
    rodaNorteTopLevelDestinations[3], // Agenda & Faturamento (aba separada!)
    rodaNorteTopLevelDestinations[4]  // Radar (Clima, Chuva & Eventos IA)
)

private sealed interface RootUiStage {
    data object Loading : RootUiStage
    data object Login : RootUiStage
    data object Blocked : RootUiStage
    data object DriverMain : RootUiStage
    data object AdminMain : RootUiStage
}

private sealed interface SessionLoadResult {
    data object Pending : SessionLoadResult
    data class Ready(val session: AuthenticatedSession?) : SessionLoadResult
}

@Composable
fun RodaNorteRoot(
    container: AppContainer,
    showStartupAnimation: Boolean = true
) {
    var sessionLoad by remember { mutableStateOf<SessionLoadResult>(SessionLoadResult.Pending) }
    LaunchedEffect(container) {
        container.authRepository.activeSessionFlow.collect { session ->
            sessionLoad = SessionLoadResult.Ready(session)
        }
    }

    val splashProgress = remember { Animatable(if (showStartupAnimation) 0f else 1f) }
    var splashAnimationDone by remember { mutableStateOf(!showStartupAnimation) }

    LaunchedEffect(showStartupAnimation) {
        if (showStartupAnimation) {
            splashProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1750, easing = FastOutSlowInEasing)
            )
            splashAnimationDone = true
        }
    }

    val activeSession = (sessionLoad as? SessionLoadResult.Ready)?.session
    val accessBlock by container.authRepository.accessBlockFlow.collectAsStateWithLifecycle()
    var isCheckingBlock by remember { mutableStateOf(false) }
    val blockScope = rememberCoroutineScope()

    // Heartbeat (~1 min): mantem o app em dia com o kill-switch do painel.
    // A chave e o ID do motorista (nao o token), pois o servidor rotaciona o
    // token a cada resposta e isso reiniciaria o efeito em loop.
    // Sessoes de teste (dev-*) nao possuem token real e ficam de fora.
    LaunchedEffect(activeSession?.driver?.id) {
        val session = activeSession ?: return@LaunchedEffect
        if (session.accessToken.startsWith("dev-")) return@LaunchedEffect
        val driverId = session.driver.id
        container.driverRepository.refreshPlatformLogos()
        while (true) {
            container.authRepository.reportHeartbeat()
            // Catálogo pode mudar no painel (cadastro por detecção); recarrega
            // junto ao heartbeat para o app reconhecer a plataforma nova.
            runCatching { container.driverRepository.refreshPlatformLogos() }
            // Avisos do painel e mural entram junto ao heartbeat (~1 min).
            runCatching { container.driverRepository.syncMuralAndNotifications(driverId) }
            delay(60_000L)
        }
    }

    val targetStage = when {
        !splashAnimationDone || sessionLoad is SessionLoadResult.Pending -> RootUiStage.Loading
        activeSession == null -> RootUiStage.Login
        accessBlock != null -> RootUiStage.Blocked
        activeSession.driver.role == UserAccountRole.ADMIN -> RootUiStage.AdminMain
        else -> RootUiStage.DriverMain
    }

    Crossfade(
        targetState = targetStage,
        animationSpec = tween(durationMillis = 160),
        label = "root_stage_crossfade"
    ) { stage ->
        when (stage) {
            RootUiStage.Loading -> {
                val p = splashProgress.value
                val statusMsg = when {
                    p < 0.35f -> "Conectando telemetria GPS..."
                    p < 0.72f -> "Calibrando semáforo e bairros..."
                    else -> "Preparando seu painel..."
                }
                RodaNorteSplashLoadingScreen(
                    progress = p,
                    statusMessage = statusMsg
                )
            }

            RootUiStage.Login -> {
                val loginViewModel: LoginViewModel = viewModel(
                    factory = LoginViewModel.Factory(
                        authRepository = container.authRepository,
                        biometricAuthHelper = container.biometricAuthHelper
                    )
                )
                val loginState by loginViewModel.uiState.collectAsStateWithLifecycle()

                LoginScreen(
                    uiState = loginState,
                    biometricAuthHelper = container.biometricAuthHelper,
                    onIdentifierChanged = loginViewModel::onIdentifierChanged,
                    onPasswordChanged = loginViewModel::onPasswordChanged,
                    onLicenseKeyChanged = loginViewModel::onLicenseKeyChanged,
                    onTogglePasswordVisibility = loginViewModel::togglePasswordVisibility,
                    onSubmitLogin = loginViewModel::submitLogin,
                    onRevalidateLicense = loginViewModel::revalidateLicenseKey,
                    onRegistrationFullNameChanged = loginViewModel::onRegistrationFullNameChanged,
                    onRegistrationEmailChanged = loginViewModel::onRegistrationEmailChanged,
                    onRegistrationPhoneChanged = loginViewModel::onRegistrationPhoneChanged,
                    onBiometricSuccess = loginViewModel::onBiometricAuthSucceeded,
                    onBiometricError = loginViewModel::onBiometricError,
                    onBiometricNotReady = loginViewModel::onBiometricUnavailableOrNotEnabled,
                    onRegistrationUsernameChanged = loginViewModel::onRegistrationUsernameChanged,
                    onRegistrationPasswordChanged = loginViewModel::onRegistrationPasswordChanged,
                    onRegistrationPasswordConfirmChanged = loginViewModel::onRegistrationPasswordConfirmChanged,
                    onOpenResetDialog = loginViewModel::openResetDialog,
                    onCloseResetDialog = loginViewModel::closeResetDialog,
                    onResetLicenseKeyChanged = loginViewModel::onResetLicenseKeyChanged,
                    onSubmitResetAccess = loginViewModel::submitResetAccess,
                    onOpenServerConfig = loginViewModel::openServerConfigDialog,
                    onCloseServerConfig = loginViewModel::closeServerConfigDialog,
                    onServerUrlDraftChanged = loginViewModel::onServerUrlDraftChanged,
                    onSaveServerUrl = loginViewModel::saveServerUrl,
                    onTestServerUrl = loginViewModel::testServerUrl
                )
            }

            RootUiStage.Blocked -> {
                val info = accessBlock
                    ?: AccessBlockInfo("BLOCKED", "Acesso bloqueado pelo administrador RodaNorte.")
                AccessBlockedScreen(
                    info = info,
                    isChecking = isCheckingBlock,
                    onRetry = {
                        if (!isCheckingBlock) {
                            isCheckingBlock = true
                            blockScope.launch {
                                container.authRepository.reportHeartbeat()
                                isCheckingBlock = false
                            }
                        }
                    },
                    onSignOut = {
                        blockScope.launch { container.authRepository.signOut() }
                    }
                )
            }

            RootUiStage.AdminMain -> {
                val adminViewModel: AdminViewModel = viewModel(
                    factory = AdminViewModel.Factory(
                        authRepository = container.authRepository,
                        overlayRobotConfigStore = container.overlayRobotConfigStore
                    )
                )
                val adminState by adminViewModel.uiState.collectAsStateWithLifecycle()
                AdminPanelScreen(
                    uiState = adminState,
                    onRetryConnection = adminViewModel::retryConnectionAndRefresh,
                    onCreateDriver = adminViewModel::createDriver,
                    onPublishMural = adminViewModel::publishMural,
                    onSaveServerUrl = adminViewModel::saveServerUrl,
                    onSignOut = adminViewModel::signOut,
                    onClearFeedback = adminViewModel::clearFeedback,
                    onToggleGlobalCapture = adminViewModel::toggleGlobalScreenCapture,
                    onToggleDriverCapture = adminViewModel::toggleDriverScreenCapture
                )
            }

            RootUiStage.DriverMain -> {
                RodaNorteMainShell(container = container)
            }
        }
    }
}

@Composable
fun RodaNorteMainShell(container: AppContainer) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }

    val homeViewModel: HomeViewModel = viewModel(
        factory = HomeViewModel.Factory(
            authRepository = container.authRepository,
            operationsRepository = container.driverRepository,
            biometricAuthHelper = container.biometricAuthHelper,
            routeCalculatorService = container.routeCalculatorService,
            liveGpsTelemetryFlow = container.liveJourneyGpsTracker.telemetry,
            robotRuntimeController = container.robotRuntimeController
        )
    )
    val sectionsViewModel: AppSectionsViewModel = viewModel(
        factory = AppSectionsViewModel.Factory(
            authRepository = container.authRepository,
            operationsRepository = container.driverRepository,
            biometricAuthHelper = container.biometricAuthHelper,
            routeCalculatorService = container.routeCalculatorService,
            weatherAndEventsService = container.weatherAndEventsService,
            geminiAiService = container.geminiAiService,
            robotRuntimeController = container.robotRuntimeController
        )
    )

    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val sectionsState by sectionsViewModel.uiState.collectAsStateWithLifecycle()

    var fabExpanded by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var showFabExpenseDialog by remember { mutableStateOf(false) }
    var showFabFuelingDialog by remember { mutableStateOf(false) }
    fun navigateToTopLevel(route: RodaNorteDestination) {
        fabExpanded = false
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        val showSpeedDialFab = currentDestination?.hierarchy?.any { dest ->
            dest.hasRoute(RodaNorteDestination.Home::class) ||
                dest.hasRoute(RodaNorteDestination.Metrics::class) ||
                dest.hasRoute(RodaNorteDestination.Rides::class)
        } == true

        LaunchedEffect(sectionsState.driver?.id) {
            if (
                sectionsState.driver != null &&
                sectionsState.radarState.weather == null &&
                !sectionsState.radarState.isLoadingWeather
            ) {
                sectionsViewModel.refreshRadar()
            }
        }

        LaunchedEffect(currentDestination) {
            fabExpanded = false
        }

        Scaffold(
            containerColor = MidnightBg,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = if (useRail) WindowInsets.safeDrawing else WindowInsets.statusBars,
            // Botao flutuante "+" removido: poluia as telas e nao tinha funcao
            // propria (acesso rapido duplicava a barra inferior e os atalhos).
            floatingActionButton = {},
            bottomBar = {
                if (!useRail && !settingsOpen) {
                    val maintenanceAlerts = sectionsState.maintenanceSummary.overdueCount +
                        sectionsState.maintenanceSummary.warningCount
                    MenuInteligenteBottomBar(
                        destinations = rodaNorteBottomBarDestinations,
                        currentDestination = currentDestination,
                        maintenanceAlertCount = maintenanceAlerts,
                        onNavigate = ::navigateToTopLevel
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = NightNavy,
                        contentColor = TextPrimary,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        rodaNorteTopLevelDestinations.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any {
                                it.hasRoute(dest.route::class)
                            } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = {
                                    Text(dest.railLabel, style = MaterialTheme.typography.labelSmall)
                                },
                                modifier = Modifier.testTag(dest.tag),
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = RodaYellow,
                                    selectedTextColor = RodaYellow,
                                    indicatorColor = RodaYellowSubtle,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .widthIn(max = 900.dp)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = RodaNorteDestination.Home,
                        enterTransition = {
                            fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing)) +
                                slideInHorizontally(initialOffsetX = { it / 18 }, animationSpec = tween(220, easing = FastOutSlowInEasing))
                        },
                        exitTransition = {
                            fadeOut(animationSpec = tween(160, easing = FastOutSlowInEasing))
                        },
                        popEnterTransition = {
                            fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing)) +
                                slideInHorizontally(initialOffsetX = { -it / 18 }, animationSpec = tween(220, easing = FastOutSlowInEasing))
                        },
                        popExitTransition = {
                            fadeOut(animationSpec = tween(160, easing = FastOutSlowInEasing))
                        }
                    ) {
                        composable<RodaNorteDestination.Home> {
                            HomeScreen(
                                uiState = homeState,
                                snackbarHostState = snackbarHostState,
                                onStartJourney = homeViewModel::startJourney,
                                onPauseJourney = homeViewModel::pauseJourney,
                                onResumeJourney = homeViewModel::resumeJourney,
                                onFinishJourney = homeViewModel::finishJourney,
                                onFinishJourneyWithMode = homeViewModel::finishJourneyWithMode,
                                onUpdateManualOdometer = homeViewModel::updateManualOdometer,
                                onCorrectJourneyOdometer = homeViewModel::correctJourneyOdometer,
                                onSetGpsTracking = homeViewModel::setGpsJourneyTracking,
                                onRegisterFueling = homeViewModel::registerFueling,
                                onRegisterExpense = homeViewModel::registerExpense,
                                onDeleteExpense = homeViewModel::deleteExpense,
                                onEnableBiometrics = homeViewModel::enableBiometricsAfterLogin,
                                onDismissBiometricOffer = homeViewModel::dismissBiometricOffer,
                                onMarkNotificationsRead = homeViewModel::markNotificationsRead,
                                onNavigateToSettings = { navigateToTopLevel(RodaNorteDestination.Settings) },
                                onClearFeedback = homeViewModel::clearFeedback,
                                onUpdateMonthlyGoalConfig = homeViewModel::updateMonthlyGoalConfig,
                                onNavigateToMetrics = { navigateToTopLevel(RodaNorteDestination.Metrics) },
                                onNavigateToRides = { navigateToTopLevel(RodaNorteDestination.Rides) },
                                onNavigateToMaintenance = { navigateToTopLevel(RodaNorteDestination.Maintenance) },
                                onNavigateToMural = {
                                    navController.navigate(RodaNorteDestination.Mural) { launchSingleTop = true }
                                },
                                onNavigateToProfile = {
                                    navController.navigate(RodaNorteDestination.Profile) { launchSingleTop = true }
                                },
                                onNavigateToRadar = { navigateToTopLevel(RodaNorteDestination.Radar) },
                                radarState = sectionsState.radarState,
                                onRetryServerConnection = homeViewModel::retryServerConnection,
                                onUnlockRobot = homeViewModel::unlockRobot
                            )
                        }

                        composable<RodaNorteDestination.Metrics> {
                            MetricsScreen(
                                uiState = sectionsState,
                                onSelectPeriod = sectionsViewModel::selectPeriod,
                                onToggleRealMode = sectionsViewModel::toggleRealMetricsMode,
                                onUpdateDailyGoal = sectionsViewModel::updateDailyGoal,
                                onUpdateMonthlyGoalConfig = sectionsViewModel::updateMonthlyGoalConfig,
                                onSelectCalendarDay = sectionsViewModel::selectCalendarDay,
                                onPreviousCalendarMonth = sectionsViewModel::previousCalendarMonth,
                                onNextCalendarMonth = sectionsViewModel::nextCalendarMonth,
                                onPreviousCalendarDay = sectionsViewModel::selectPreviousCalendarDay,
                                onNextCalendarDay = sectionsViewModel::selectNextCalendarDay,
                                onSelectYesterday = sectionsViewModel::selectYesterdayCalendarDay,
                                onSelectToday = sectionsViewModel::selectTodayCalendarDay,
                                onSelectHeatmapPeriod = sectionsViewModel::selectHeatmapPeriod,
                                onSelectHeatmapMetricMode = sectionsViewModel::selectHeatmapMetricMode,
                                onGenerateAiInsights = sectionsViewModel::generateAiDriverInsights,
                                onDiscoverMapsHotspots = sectionsViewModel::discoverGoogleMapsHotspots,
                                onOpenFinanceCalendar = { navigateToTopLevel(RodaNorteDestination.FinanceCalendar) },
                                onOpenJourneyClick = { navigateToTopLevel(RodaNorteDestination.Home) },
                                onCorrectJourneyOdometer = sectionsViewModel::correctJourneyOdometer
                            )
                        }

                        composable<RodaNorteDestination.Rides> {
                            RidesScreen(
                                uiState = sectionsState,
                                snackbarHostState = snackbarHostState,
                                onRegisterRide = sectionsViewModel::registerRide,
                                onAcceptTouchedRide = sectionsViewModel::acceptTouchedRide,
                                onDeleteRide = sectionsViewModel::deleteRide,
                                onSimulateOfferText = sectionsViewModel::simulateOfferFromRawText,
                                onSimulateOfferStructured = sectionsViewModel::simulateOfferStructured,
                                onDismissDetectedPreview = sectionsViewModel::dismissDetectedPreview,
                                onClearFeedback = sectionsViewModel::clearFeedback,
                                onSelectOverlayStyle = { style ->
                                    sectionsViewModel.updateOverlayConfig { it.copy(overlayStyle = style) }
                                },
                                onCalculateRoute = sectionsViewModel::calculateRouteForAddresses,
                                onUnlockRobot = { sectionsViewModel.unlockRobot() },
                                onToggleAutoAccept = { enabled ->
                                    sectionsViewModel.updateOverlayConfig { it.copy(autoAcceptEnabled = enabled) }
                                    if (enabled && Settings.canDrawOverlays(context)) {
                                        RodaNorteOverlayService.warmUp(context)
                                    }
                                },
                                onToggleFloatingBubble = { enabled ->
                                    sectionsViewModel.setFloatingBotBubbleEnabled(context, enabled)
                                },
                                onSimulateOfferWithAutoGates = sectionsViewModel::simulateOfferWithAutoGates,
                                onAiExtractOffer = sectionsViewModel::extractOfferWithAi,
                                onClassifyNeighborhood = { name, risk ->
                                    sectionsViewModel.upsertNeighborhoodRule(name = name, risk = risk)
                                }
                            )
                        }

                        composable<RodaNorteDestination.FinanceCalendar> {
                            FinanceCalendarScreen(
                                uiState = sectionsState,
                                onSelectCalendarDay = sectionsViewModel::selectCalendarDay,
                                onPreviousCalendarMonth = sectionsViewModel::previousCalendarMonth,
                                onNextCalendarMonth = sectionsViewModel::nextCalendarMonth,
                                onUpdateMonthlyGoalConfig = sectionsViewModel::updateMonthlyGoalConfig,
                                onPreviousCalendarDay = sectionsViewModel::selectPreviousCalendarDay,
                                onNextCalendarDay = sectionsViewModel::selectNextCalendarDay,
                                onSelectYesterday = sectionsViewModel::selectYesterdayCalendarDay,
                                onSelectToday = sectionsViewModel::selectTodayCalendarDay,
                                onRegisterExpense = sectionsViewModel::registerExpense,
                                onDeleteExpense = sectionsViewModel::deleteExpense,
                                onUpdateFullGoalConfig = sectionsViewModel::updateFullGoalConfig,
                                onNavigateToSettings = {
                                    navigateToTopLevel(RodaNorteDestination.Settings)
                                },
                                onCorrectJourneyOdometer = sectionsViewModel::correctJourneyOdometer
                            )
                        }

                        composable<RodaNorteDestination.Radar> {
                            WeatherEventsScreen(
                                radarState = sectionsState.radarState,
                                onRefreshRadar = { sectionsViewModel.refreshRadar() },
                                onDetectGpsLocation = { sectionsViewModel.detectDriverLocationViaGps(context) },
                                onSelectManualCity = sectionsViewModel::selectManualCity,
                                onToggleAiEventFilter = sectionsViewModel::toggleAiEventFilter,
                                onReRunAiEventFilter = sectionsViewModel::reRunAiEventFilter
                            )
                        }

                        composable<RodaNorteDestination.Maintenance> {
                            MaintenanceScreen(
                                uiState = sectionsState,
                                snackbarHostState = snackbarHostState,
                                onAddMaintenanceItem = sectionsViewModel::addMaintenanceItem,
                                onRecordMaintenanceService = sectionsViewModel::recordMaintenanceService,
                                onDeleteMaintenanceItem = sectionsViewModel::deleteMaintenanceItem,
                                onLoadSuggestedTemplates = sectionsViewModel::loadSuggestedMaintenanceTemplates,
                                onNavigateToSettings = { navigateToTopLevel(RodaNorteDestination.Settings) },
                                onClearFeedback = sectionsViewModel::clearFeedback
                            )
                        }

                        composable<RodaNorteDestination.Mural> {
                            MuralScreen(
                                uiState = sectionsState,
                                snackbarHostState = snackbarHostState,
                                onSyncMural = sectionsViewModel::syncMural,
                                onClearFeedback = sectionsViewModel::clearFeedback,
                                onNavigateBack = if (!useRail) {
                                    { navController.popBackStack() }
                                } else null
                            )
                        }

                        composable<RodaNorteDestination.Settings> {
                            SettingsScreen(
                                uiState = sectionsState,
                                snackbarHostState = snackbarHostState,
                                onUpdateOverlayConfig = sectionsViewModel::updateOverlayConfig,
                                onUpsertNeighborhoodRule = sectionsViewModel::upsertNeighborhoodRule,
                                onDeleteNeighborhoodRule = sectionsViewModel::deleteNeighborhoodRule,
                                onSaveVehicleProfile = { m, p, t, r, df, mk ->
                                    sectionsViewModel.saveVehicleProfile(m, p, t, r, df, mk)
                                },
                                onSaveFullVehicleProfile = sectionsViewModel::saveVehicleProfile,
                                onToggleBiometric = sectionsViewModel::toggleBiometricSetting,
                                onUpdateHttpsUrl = sectionsViewModel::updateHttpsServerUrl,
                                onClearFeedback = sectionsViewModel::clearFeedback,
                                onNavigateToProfile = {
                                    navController.navigate(RodaNorteDestination.Profile) { launchSingleTop = true }
                                },
                                onNavigateToMural = {
                                    navController.navigate(RodaNorteDestination.Mural) { launchSingleTop = true }
                                },
                                onUnlockRobot = { sectionsViewModel.unlockRobot() },
                                onToggleFloatingBubble = { enabled ->
                                    sectionsViewModel.setFloatingBotBubbleEnabled(context, enabled)
                                },
                                onTogglePlatformMode = sectionsViewModel::togglePlatformBotMode,
                                onNavigateBack = {
                                    if (!navController.popBackStack()) {
                                        navigateToTopLevel(RodaNorteDestination.Home)
                                    }
                                },
                                onUpdateFullGoalConfig = sectionsViewModel::updateFullGoalConfig,
                                appUpdateManager = container.appUpdateManager,
                                onVisibilityChanged = { settingsOpen = it }
                            )
                        }

                        composable<RodaNorteDestination.Profile> {
                            ProfileScreen(
                                uiState = sectionsState,
                                onNavigateToSettings = { navigateToTopLevel(RodaNorteDestination.Settings) },
                                onNavigateToMetrics = { navigateToTopLevel(RodaNorteDestination.Metrics) },
                                onSignOut = sectionsViewModel::signOut,
                                onNavigateToMural = {
                                    navController.navigate(RodaNorteDestination.Mural) { launchSingleTop = true }
                                },
                                onNavigateBack = if (!useRail) {
                                    { navController.popBackStack() }
                                } else null
                            )
                        }
                    }
                }
            }
        }

        if (showFabExpenseDialog) {
            RegisterExpenseDialog(
                onConfirm = { category, amount, desc ->
                    showFabExpenseDialog = false
                    homeViewModel.registerExpense(category, amount, desc)
                },
                onDismiss = { showFabExpenseDialog = false }
            )
        }

        if (showFabFuelingDialog) {
            val isEvVehicle = homeState.vehicleProfile?.propulsionType == VehiclePropulsionType.ELECTRIC.name
            RegisterFuelingDialog(
                isElectricDefault = isEvVehicle,
                defaultOdometerKm = homeState.liveVehicleOdometerKm.takeIf { it > 0.0 },
                onConfirm = { amount, totalPaid, odo, fuelType, station, timestamp, isEv ->
                    showFabFuelingDialog = false
                    homeViewModel.registerFueling(amount, totalPaid, odo, fuelType, station, timestamp, isEv)
                },
                onDismiss = { showFabFuelingDialog = false }
            )
        }
    }
}

@Composable
private fun RodaNorteSpeedDialFab(
    expanded: Boolean,
    onToggle: () -> Unit,
    onAddExpense: () -> Unit,
    onAddFueling: () -> Unit,
    onAddRide: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "fab_rotation"
    )

    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(bottom = 4.dp)
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(180)) + expandVertically(expandFrom = Alignment.Bottom),
            exit = fadeOut(tween(140)) + shrinkVertically(shrinkTowards = Alignment.Bottom)
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FabMiniActionPill(
                    label = "Adicionar Gasto",
                    icon = Icons.Filled.ReceiptLong,
                    accent = Color(0xFFFF6B81),
                    tag = "fab_action_expense",
                    onClick = onAddExpense
                )
                FabMiniActionPill(
                    label = "Abastecer / EV",
                    icon = Icons.Filled.LocalGasStation,
                    accent = RodaYellow,
                    tag = "fab_action_fueling",
                    onClick = onAddFueling
                )
                FabMiniActionPill(
                    label = "Nova Corrida",
                    icon = Icons.Filled.DirectionsCar,
                    accent = Color(0xFF38BDF8),
                    tag = "fab_action_ride",
                    onClick = onAddRide
                )
                FabMiniActionPill(
                    label = "Configurações",
                    icon = Icons.Filled.Settings,
                    accent = RodaPurple,
                    tag = "fab_action_settings",
                    onClick = onOpenSettings
                )
            }
        }

        FloatingActionButton(
            onClick = onToggle,
            shape = CircleShape,
            containerColor = if (expanded) AlertRed else RodaYellow,
            contentColor = if (expanded) TextPrimary else MidnightBg,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 8.dp),
            modifier = Modifier
                .size(56.dp)
                .testTag("main_fab_button")
        ) {
            Icon(
                imageVector = if (expanded) Icons.Filled.Close else Icons.Filled.Add,
                contentDescription = if (expanded) "Fechar atalhos rápidos" else "Abrir atalhos rápidos",
                modifier = Modifier
                    .size(26.dp)
                    .rotate(if (expanded) 0f else rotation)
            )
        }
    }
}

@Composable
private fun FabMiniActionPill(
    label: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = NightNavy,
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.65f)),
        shadowElevation = 6.dp,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary
            )
        }
    }
}

@Composable
private fun MenuInteligenteBottomBar(
    destinations: List<TopLevelNavItem>,
    currentDestination: androidx.navigation.NavDestination?,
    maintenanceAlertCount: Int,
    onNavigate: (RodaNorteDestination) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MidnightBg.copy(alpha = 0.92f))
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .testTag("menu_inteligente_bottom_bar"),
            shape = RoundedCornerShape(26.dp),
            color = NightNavy,
            border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.48f)),
            tonalElevation = 10.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                destinations.forEach { dest ->
                    val selected = currentDestination?.hierarchy?.any {
                        it.hasRoute(dest.route::class)
                    } == true
                    val isCenterRides = dest.route is RodaNorteDestination.Rides
                    val hasAlertDot = dest.route is RodaNorteDestination.Maintenance && maintenanceAlertCount > 0

                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.12f else 1.0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "nav_scale_${dest.tag}"
                    )
                    val indicatorWidth by animateDpAsState(
                        targetValue = if (selected) 24.dp else 0.dp,
                        animationSpec = tween(220),
                        label = "nav_indicator_${dest.tag}"
                    )
                    val iconTint by animateColorAsState(
                        targetValue = when {
                            selected && isCenterRides -> MidnightBg
                            selected -> RodaYellow
                            isCenterRides -> TextSecondary
                            else -> TextMuted
                        },
                        animationSpec = tween(180),
                        label = "nav_tint_${dest.tag}"
                    )

                    val interactionSource = remember { MutableInteractionSource() }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(color = RodaYellow, bounded = true),
                                onClick = { onNavigate(dest.route) }
                            )
                            .padding(vertical = 4.dp)
                            .testTag(dest.tag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            if (isCenterRides) {
                                Surface(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .scale(iconScale),
                                    shape = CircleShape,
                                    color = if (selected) RodaYellow else Color(0xFF171D46),
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (selected) RodaYellow else RodaPurpleBorder.copy(alpha = 0.45f)
                                    )
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                            tint = iconTint,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .scale(iconScale)
                                        .clip(CircleShape)
                                        .background(if (selected) RodaYellowSubtle else Color.Transparent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                        tint = iconTint,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (hasAlertDot) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(AlertRed)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = dest.label,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) RodaYellow else TextMuted,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Box(
                            modifier = Modifier
                                .height(3.dp)
                                .width(indicatorWidth)
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) RodaYellow else Color.Transparent)
                        )
                    }
                }
            }
        }
    }
}

