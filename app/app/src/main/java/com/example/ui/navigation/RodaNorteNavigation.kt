package com.example.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.material.icons.filled.SmartToy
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.AppContainer
import com.example.core.security.AuthenticatedSession
import com.example.core.security.UserAccountRole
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
import com.example.ui.sections.RobotScreen
import com.example.ui.sections.SettingsGroup
import com.example.ui.sections.SettingsScreen
import com.example.ui.sections.WeatherEventsScreen
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NightNavy
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.RodaYellowSubtle
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.serialization.Serializable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.scale

sealed interface RodaNorteDestination {
    @Serializable
    data object Home : RodaNorteDestination

    @Serializable
    data object Rides : RodaNorteDestination

    @Serializable
    data object Robot : RodaNorteDestination

    /** Ajustes endereçável por grupo: [group] é o nome do SettingsGroup
     *  (ex.: "ROBOT") ou nulo para a tela inicial dos 7 grupos. */
    @Serializable
    data class Settings(val group: String? = null) : RodaNorteDestination

    @Serializable
    data object Metrics : RodaNorteDestination

    /** [stacked] = empilhado sobre outra tela (Métricas/Início): ganha
     *  seta de voltar e o voltar retorna à origem. */
    @Serializable
    data class FinanceCalendar(val stacked: Boolean = false) : RodaNorteDestination

    @Serializable
    data object Radar : RodaNorteDestination

    /** [stacked] = empilhado sobre Início/Ajustes (grupo 1): ganha seta
     *  de voltar e o voltar retorna à origem. */
    @Serializable
    data class Maintenance(val stacked: Boolean = false) : RodaNorteDestination

    @Serializable
    data object Mural : RodaNorteDestination

    @Serializable
    data object Profile : RodaNorteDestination
}

data class TopLevelNavItem(
    val route: RodaNorteDestination,
    val tag: String,
    val label: String,
    val railLabel: String = label,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    /** Selo BOT integrado ao ícone (só a aba Robô, quando o robô está ligado). */
    val showBotBadge: Boolean = false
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
        route = RodaNorteDestination.Rides,
        tag = "nav_rides",
        label = "Corridas",
        selectedIcon = Icons.Filled.DirectionsCar,
        unselectedIcon = Icons.Outlined.DirectionsCar
    ),
    TopLevelNavItem(
        route = RodaNorteDestination.Robot,
        tag = "nav_robot",
        label = "Robô",
        selectedIcon = Icons.Filled.SmartToy,
        unselectedIcon = Icons.Filled.SmartToy
    ),
    TopLevelNavItem(
        route = RodaNorteDestination.Metrics,
        tag = "nav_metrics",
        label = "Métricas",
        railLabel = "Métricas",
        selectedIcon = Icons.Filled.BarChart,
        unselectedIcon = Icons.Outlined.BarChart
    ),
    TopLevelNavItem(
        route = RodaNorteDestination.FinanceCalendar(),
        tag = "nav_finance_calendar",
        label = "Financeiro",
        railLabel = "Financeiro",
        selectedIcon = Icons.Filled.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth
    ),
    TopLevelNavItem(
        route = RodaNorteDestination.Settings(),
        tag = "nav_settings",
        label = "Ajustes",
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings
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
        route = RodaNorteDestination.Maintenance(),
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
        route = RodaNorteDestination.Profile,
        tag = "nav_profile",
        label = "Perfil",
        selectedIcon = Icons.Filled.Person,
        unselectedIcon = Icons.Outlined.Person
    )
)

// Barra inferior no celular (6 abas conforme nova identidade):
// Início, Corridas, Robô (BOT), Métricas, Financeiro, Ajustes.
val rodaNorteBottomBarDestinations = listOf(
    rodaNorteTopLevelDestinations[0], // Início
    rodaNorteTopLevelDestinations[1], // Corridas
    rodaNorteTopLevelDestinations[2], // Robô
    rodaNorteTopLevelDestinations[3], // Métricas
    rodaNorteTopLevelDestinations[4], // Financeiro
    rodaNorteTopLevelDestinations[5]  // Ajustes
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
    val appLifecycleOwner = LocalLifecycleOwner.current

    // Último backup ao sair do app: cobre o caso de o motorista desinstalar
    // antes do próximo ciclo de 5 minutos.
    DisposableEffect(activeSession?.driver?.id, appLifecycleOwner) {
        val session = activeSession
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP &&
                session != null &&
                !session.accessToken.startsWith("dev-")
            ) {
                blockScope.launch {
                    runCatching {
                        container.driverRepository.uploadAccountSnapshot(
                            session.driver.id,
                            reason = "app_background"
                        )
                    }
                }
            }
        }
        appLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { appLifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Heartbeat (~1 min): mantem o app em dia com o kill-switch do painel.
    // A chave e o ID do motorista (nao o token), pois o servidor rotaciona o
    // token a cada resposta e isso reiniciaria o efeito em loop.
    // Sessoes de teste (dev-*) nao possuem token real e ficam de fora.
    LaunchedEffect(activeSession?.driver?.id) {
        val session = activeSession ?: return@LaunchedEffect
        if (session.accessToken.startsWith("dev-")) return@LaunchedEffect
        while (true) {
            container.authRepository.reportHeartbeat()
            delay(60_000L)
        }
    }

    // Recupera, uma vez por turno, as ofertas TOCADAS do painel que não
    // estejam no banco local (atualização vinda de versão sem esse backup).
    LaunchedEffect(activeSession?.driver?.id) {
        val session = activeSession ?: return@LaunchedEffect
        if (session.accessToken.startsWith("dev-")) return@LaunchedEffect
        runCatching {
            container.driverRepository.importMissingTouchedRides(session.driver.id)
        }
    }

    // Dados e pendências a cada 5 min, separados do heartbeat de kill-switch.
    // O overlay nunca espera esta rotina: tudo roda em IO e em background.
    LaunchedEffect(activeSession?.driver?.id) {
        val session = activeSession ?: return@LaunchedEffect
        if (session.accessToken.startsWith("dev-")) return@LaunchedEffect
        val driverId = session.driver.id
        delay(5_000L)
        while (true) {
            runCatching { container.driverRepository.refreshPlatformLogos() }
                .onFailure { android.util.Log.w("RodaSync", "logos de plataforma: ${it.message}") }
            val syncResult = runCatching {
                container.driverRepository.syncMuralAndNotifications(driverId)
            }.getOrElse {
                android.util.Log.w("RodaSync", "sync mural/notificações: ${it.message}")
                null
            }
            if (syncResult is com.example.data.repository.OperationFeedback.Error) {
                android.util.Log.w("RodaSync", "sync parcial: ${syncResult.message}")
            }
            // P2 rearma a fila de prints (P1) a cada ciclo: cobre o caso de
            // o app reabrir sem evento de conectividade.
            container.printUploadQueue.kickDrain()
            delay(5 * 60_000L)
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
                    p < 0.72f -> "Calibrando semáforo e zonas..."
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
                        onSessionReady = { driverId ->
                            container.driverRepository.restoreAccountSnapshot(driverId)
                        }
                    )
                )
                val loginState by loginViewModel.uiState.collectAsStateWithLifecycle()

                LoginScreen(
                    uiState = loginState,
                    onIdentifierChanged = loginViewModel::onIdentifierChanged,
                    onPasswordChanged = loginViewModel::onPasswordChanged,
                    onLicenseKeyChanged = loginViewModel::onLicenseKeyChanged,
                    onTogglePasswordVisibility = loginViewModel::togglePasswordVisibility,
                    onRememberPasswordChanged = loginViewModel::onRememberPasswordChanged,
                    onSubmitLogin = loginViewModel::submitLogin,
                    onRevalidateLicense = loginViewModel::revalidateLicenseKey,
                    onRegistrationFullNameChanged = loginViewModel::onRegistrationFullNameChanged,
                    onRegistrationEmailChanged = loginViewModel::onRegistrationEmailChanged,
                    onRegistrationPhoneChanged = loginViewModel::onRegistrationPhoneChanged,
                    onRegistrationUsernameChanged = loginViewModel::onRegistrationUsernameChanged,
                    onRegistrationPasswordChanged = loginViewModel::onRegistrationPasswordChanged,
                    onRegistrationPasswordConfirmChanged = loginViewModel::onRegistrationPasswordConfirmChanged,
                    onSwitchToExistingAccountLogin = loginViewModel::switchToExistingAccountLogin,
                    onSwitchToRegistration = loginViewModel::switchToRegistration,
                    onSwitchToKeylessLogin = loginViewModel::switchToKeylessLogin,
                    onSwitchToLicenseActivation = loginViewModel::switchToLicenseActivation,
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
            routeCalculatorService = container.routeCalculatorService,
            liveGpsTelemetryFlow = container.liveJourneyGpsTracker.telemetry,
            robotRuntimeController = container.robotRuntimeController
        )
    )
    val sectionsViewModel: AppSectionsViewModel = viewModel(
        factory = AppSectionsViewModel.Factory(
            authRepository = container.authRepository,
            operationsRepository = container.driverRepository,
            routeCalculatorService = container.routeCalculatorService,
            weatherAndEventsService = container.weatherAndEventsService,
            geminiAiService = container.geminiAiService,
            _robotRuntimeController = container.robotRuntimeController
        )
    )

    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val sectionsState by sectionsViewModel.uiState.collectAsStateWithLifecycle()
    val savedTick by sectionsViewModel.savedTick.collectAsStateWithLifecycle()

    var fabExpanded by remember { mutableStateOf(false) }
    var showFabExpenseDialog by remember { mutableStateOf(false) }
    var showFabFuelingDialog by remember { mutableStateOf(false) }

    // Chave de navegação de Ajustes: cada abertura explícita (aba,
    // engrenagem ou atalho) incrementa e força uma casca nova, para a
    // aba/engrenagem sempre cair na inicial e o atalho no grupo exato,
    // sem restoreState restaurar um grupo antigo. Trocar de grupo por
    // dentro de Ajustes NÃO incrementa (onNavigateToGroup é só aviso).
    var settingsNavNonce by rememberSaveable { mutableLongStateOf(0L) }

    fun openSettingsHome() {
        fabExpanded = false
        settingsNavNonce++
        navController.navigate(RodaNorteDestination.Settings(group = null)) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = false
            }
            launchSingleTop = true
            restoreState = false
        }
    }

    // Atalho exato (ex: Editar Meta -> Metas): abre Ajustes já no grupo sobre
    // a tela de origem; tocar em qualquer aba da barra inferior limpa a pilha
    // e navega imediatamente para a aba escolhida.
    fun openSettingsGroup(group: SettingsGroup) {
        fabExpanded = false
        val previousIsSettings = navController.previousBackStackEntry
            ?.destination
            ?.hierarchy
            ?.any { it.hasRoute(RodaNorteDestination.Settings::class) } == true
        if (previousIsSettings && group == SettingsGroup.CAR) {
            navController.popBackStack()
            return
        }
        settingsNavNonce++
        navController.navigate(RodaNorteDestination.Settings(group.name)) {
            launchSingleTop = true
        }
    }

    fun navigateToTopLevel(route: RodaNorteDestination) {
        fabExpanded = false
        val leavingSettings = currentDestination?.hierarchy?.any {
            it.hasRoute(RodaNorteDestination.Settings::class) ||
                it.hasRoute(RodaNorteDestination.Profile::class) ||
                it.hasRoute(RodaNorteDestination.Maintenance::class) ||
                it.hasRoute(RodaNorteDestination.Mural::class) ||
                it.hasRoute(RodaNorteDestination.Radar::class)
        } == true

        if (route is RodaNorteDestination.Settings) {
            openSettingsHome()
            return
        }

        if (route is RodaNorteDestination.Home) {
            val popped = navController.popBackStack(
                route = RodaNorteDestination.Home,
                inclusive = false
            )
            if (!popped) {
                navController.navigate(RodaNorteDestination.Home) {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
            return
        }

        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = !leavingSettings
            }
            launchSingleTop = true
            restoreState = !leavingSettings
        }
    }

    fun popBackOrHome() {
        if (!navController.popBackStack()) {
            navigateToTopLevel(RodaNorteDestination.Home)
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
                if (!useRail) {
                    val maintenanceAlerts = sectionsState.maintenanceSummary.overdueCount +
                        sectionsState.maintenanceSummary.warningCount
                    // Selo BOT: conta liberada e ao menos um robô ligado.
                    val botActive = sectionsState.driver?.robotEnabled == true &&
                        sectionsState.overlayRobotConfig.robots.any { it.enabled }
                    MenuInteligenteBottomBar(
                        destinations = rodaNorteBottomBarDestinations.map { dest ->
                            if (dest.route is RodaNorteDestination.Robot) {
                                dest.copy(showBotBadge = botActive)
                            } else {
                                dest
                            }
                        },
                        currentDestination = currentDestination,
                        maintenanceAlertCount = maintenanceAlerts,
                        botActive = sectionsState.overlayRobotConfig.autoAcceptEnabled,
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
                                    Box(contentAlignment = Alignment.TopEnd) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            // Decorativo: o rótulo do item anuncia.
                                            contentDescription = null
                                        )
                                        if (dest.route is RodaNorteDestination.Robot &&
                                            sectionsState.driver?.robotEnabled == true &&
                                            sectionsState.overlayRobotConfig.robots.any { it.enabled }
                                        ) {
                                            BotBadgePill(
                                                modifier = Modifier.offset(x = 16.dp, y = (-7).dp)
                                            )
                                        }
                                        val maintenanceAlerts = sectionsState.maintenanceSummary.overdueCount +
                                            sectionsState.maintenanceSummary.warningCount
                                        if (dest.route is RodaNorteDestination.Maintenance && maintenanceAlerts > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(AlertRed)
                                                    .testTag("nav_maintenance_badge")
                                            )
                                        }
                                    }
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
                                onMarkNotificationsRead = homeViewModel::markNotificationsRead,
                                onNavigateToSettings = { openSettingsHome() },
                                onClearFeedback = homeViewModel::clearFeedback,
                                onNavigateToGoals = { openSettingsGroup(SettingsGroup.GOALS) },
                                onNavigateToCarCosts = { openSettingsGroup(SettingsGroup.CAR) },
                                onNavigateToMaintenance = {
                                    navController.navigate(
                                        RodaNorteDestination.Maintenance(stacked = true)
                                    ) { launchSingleTop = true }
                                },
                                maintenanceSummary = sectionsState.maintenanceSummary,
                                onNavigateToFinance = {
                                    navController.navigate(
                                        RodaNorteDestination.FinanceCalendar(stacked = true)
                                    ) { launchSingleTop = true }
                                },
                                onNavigateToMetrics = { navigateToTopLevel(RodaNorteDestination.Metrics) },
                                onNavigateToRides = { navigateToTopLevel(RodaNorteDestination.Rides) },
                                onNavigateToMural = {
                                    navController.navigate(RodaNorteDestination.Mural) { launchSingleTop = true }
                                },
                                onNavigateToRadar = {
                                    navController.navigate(RodaNorteDestination.Radar) { launchSingleTop = true }
                                },
                                radarState = sectionsState.radarState,
                                onRefreshWeather = { sectionsViewModel.refreshRadar() },
                                onRetryServerConnection = homeViewModel::retryServerConnection,
                                onUnlockRobot = homeViewModel::unlockRobot
                            )
                        }

                        composable<RodaNorteDestination.Metrics> {
                            MetricsScreen(
                                uiState = sectionsState,
                                onSelectPeriod = sectionsViewModel::selectPeriod,
                                onToggleRealMode = sectionsViewModel::toggleRealMetricsMode,
                                onEditGoal = { openSettingsGroup(SettingsGroup.GOALS) },
                                onSelectHeatmapPeriod = sectionsViewModel::selectHeatmapPeriod,
                                onSelectHeatmapMetricMode = sectionsViewModel::selectHeatmapMetricMode,
                                onGenerateAiInsights = sectionsViewModel::generateAiDriverInsights,
                                onDiscoverMapsHotspots = sectionsViewModel::discoverGoogleMapsHotspots,
                                onOpenFinanceCalendar = {
                                    navController.navigate(
                                        RodaNorteDestination.FinanceCalendar(stacked = true)
                                    ) { launchSingleTop = true }
                                },
                                onOpenJourneyClick = { navigateToTopLevel(RodaNorteDestination.Home) }
                            )
                        }

                        composable<RodaNorteDestination.Robot> {
                            RobotScreen(
                                config = sectionsState.overlayRobotConfig,
                                robotRuntimeController = sectionsViewModel.robotRuntimeController,
                                snackbarHostState = snackbarHostState,
                                onUpdateOverlayConfig = sectionsViewModel::updateOverlayConfig,
                                onToggleFloatingBubble = { enabled ->
                                    sectionsViewModel.setFloatingBotBubbleEnabled(context, enabled)
                                },
                                onUnlockRobot = { sectionsViewModel.unlockRobot() },
                                onClearFeedback = sectionsViewModel::clearFeedback,
                                onBack = { popBackOrHome() },
                                onClearRobotLog = { sectionsViewModel.clearRobotLog() },
                                driver = sectionsState.driver,
                                onTogglePlatformMode = sectionsViewModel::togglePlatformBotMode,
                                onOpenPermissions = { openSettingsGroup(SettingsGroup.PERMISSIONS) },
                                mapZones = sectionsState.mapZones,
                                onUpsertMapZone = sectionsViewModel::upsertMapZone,
                                onToggleMapZoneEnabled = sectionsViewModel::toggleMapZoneEnabled,
                                onDeleteMapZone = sectionsViewModel::deleteMapZone,
                                onSearchMapPlaces = sectionsViewModel::searchMapZonePlaces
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
                                onCalculateRoute = sectionsViewModel::calculateRouteForAddresses,
                                onUnlockRobot = { sectionsViewModel.unlockRobot() },
                                onSimulateOfferWithAutoGates = sectionsViewModel::simulateOfferWithAutoGates,
                                onAiExtractOffer = sectionsViewModel::extractOfferWithAi
                            )
                        }

                        composable<RodaNorteDestination.FinanceCalendar> { entry ->
                            val stacked = entry.toRoute<RodaNorteDestination.FinanceCalendar>().stacked
                            FinanceCalendarScreen(
                                uiState = sectionsState,
                                snackbarHostState = snackbarHostState,
                                onSelectCalendarDay = sectionsViewModel::selectCalendarDay,
                                onPreviousCalendarMonth = sectionsViewModel::previousCalendarMonth,
                                onNextCalendarMonth = sectionsViewModel::nextCalendarMonth,
                                onPreviousCalendarDay = sectionsViewModel::selectPreviousCalendarDay,
                                onNextCalendarDay = sectionsViewModel::selectNextCalendarDay,
                                onSelectYesterday = sectionsViewModel::selectYesterdayCalendarDay,
                                onSelectToday = sectionsViewModel::selectTodayCalendarDay,
                                onRegisterExpense = sectionsViewModel::registerExpense,
                                onDeleteExpense = sectionsViewModel::deleteExpense,
                                onRegisterFueling = sectionsViewModel::registerFuelingFromFinance,
                                onDeleteFueling = sectionsViewModel::deleteFueling,
                                onClearFeedback = sectionsViewModel::clearFeedback,
                                onNavigateBack = if (stacked) {
                                    { popBackOrHome() }
                                } else null,
                                onNavigateToGoalsGroup = { openSettingsGroup(SettingsGroup.GOALS) },
                                onNavigateToEvaluationGroup = {
                                    openSettingsGroup(SettingsGroup.EVALUATION)
                                },
                                onCorrectJourneyOdometer = sectionsViewModel::correctJourneyOdometer,
                                // Contrato com a frente Financeiro: período e
                                // resumo vêm do estado; troca de período volta
                                // pelo ViewModel. Mesma ligação na aba e no
                                // Financeiro empilhado (atalho Início/Métricas).
                                financePeriod = sectionsState.financePeriod,
                                financeDashboard = sectionsState.financeDashboard,
                                onSelectFinancePeriod = sectionsViewModel::selectFinancePeriod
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

                        composable<RodaNorteDestination.Maintenance> { entry ->
                            val stacked = entry.toRoute<RodaNorteDestination.Maintenance>().stacked
                            MaintenanceScreen(
                                uiState = sectionsState,
                                snackbarHostState = snackbarHostState,
                                onAddMaintenanceItem = sectionsViewModel::addMaintenanceItem,
                                onRecordMaintenanceService = sectionsViewModel::recordMaintenanceService,
                                onDeleteMaintenanceItem = sectionsViewModel::deleteMaintenanceItem,
                                onLoadSuggestedTemplates = sectionsViewModel::loadSuggestedMaintenanceTemplates,
                                onNavigateToCarGroup = { openSettingsGroup(SettingsGroup.CAR) },
                                onNavigateBack = if (stacked || !useRail) {
                                    { popBackOrHome() }
                                } else null,
                                onClearFeedback = sectionsViewModel::clearFeedback
                            )
                        }

                        composable<RodaNorteDestination.Mural> {
                            MuralScreen(
                                uiState = sectionsState,
                                snackbarHostState = snackbarHostState,
                                onSyncMural = sectionsViewModel::syncMural,
                                onClearFeedback = sectionsViewModel::clearFeedback,
                                onNavigateBack = { popBackOrHome() }
                            )
                        }

                        composable<RodaNorteDestination.Settings> { entry ->
                            val initialGroup = entry.toRoute<RodaNorteDestination.Settings>()
                                .group
                                ?.let { name ->
                                    SettingsGroup.entries.firstOrNull { it.name == name }
                                }
                            key(settingsNavNonce) {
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
                                onNavigateBack = { popBackOrHome() },
                                onUpdateFullGoalConfig = sectionsViewModel::updateFullGoalConfig,
                                appUpdateManager = container.appUpdateManager,
                                savedTick = savedTick,
                                onUpdatePlannedWorkDays = sectionsViewModel::updatePlannedWorkDays,
                                onUpdateVehicleProfilePartial =
                                    sectionsViewModel::updateVehicleProfilePartial,
                                onNavigateToMaintenance = {
                                    navController.navigate(
                                        RodaNorteDestination.Maintenance(stacked = true)
                                    ) { launchSingleTop = true }
                                },
                                // Só notificação: o grupo já trocou dentro da
                                // casca; navegar aqui duplicaria Ajustes.
                                onNavigateToGroup = { },
                                onSignOut = sectionsViewModel::signOut,
                                initialGroup = initialGroup,
                                // Sem fonte real de última sincronização ainda.
                                lastSyncAtMillis = null,
                                onUpsertMapZone = sectionsViewModel::upsertMapZone,
                                onToggleMapZoneEnabled = sectionsViewModel::toggleMapZoneEnabled,
                                onDeleteMapZone = sectionsViewModel::deleteMapZone,
                                onSearchMapPlaces = sectionsViewModel::searchMapZonePlaces
                            )
                            }
                        }

                        composable<RodaNorteDestination.Profile> {
                            // Alias do grupo 7: mesmo conteúdo de "Minha
                            // conta e aplicativo", atalhos para os grupos.
                            ProfileScreen(
                                uiState = sectionsState,
                                onNavigateToSettings = { openSettingsHome() },
                                onSignOut = sectionsViewModel::signOut,
                                onNavigateToMural = {
                                    navController.navigate(RodaNorteDestination.Mural) { launchSingleTop = true }
                                },
                                onNavigateBack = { popBackOrHome() },
                                appUpdateManager = container.appUpdateManager,
                                lastSyncAtMillis = null,
                                onNavigateToGroup = { group -> openSettingsGroup(group) }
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

/**
 * Medidas da barra inferior de 6 abas (só respiro/simetria; ordem, rotas
 * e estado ativo não mudam). Valores em dp/sp crus para o teste unitário
 * conferir a geometria sem compor a tela.
 *
 * Altura total (sem o inset da barra do sistema):
 * 2×4 (respiro externo) + 2×2 (respiro da cápsula) + 40 (ícone/círculo)
 * + 2 (círculo→rótulo) + 12sp×fontScale (rótulo) + 1 + 3 (indicador)
 * = 70dp com fonte 1,0 e 71,8dp na escala real do S23 (fontScale 1,15).
 * A aba inteira é o alvo de toque: 58dp de altura com fonte 1,0 e
 * ~55dp de largura em 360dp, sempre ≥ 48dp.
 */
internal const val NAV_BAR_OUTER_VERTICAL_PADDING_DP = 4f
internal const val NAV_BAR_ROW_VERTICAL_PADDING_DP = 2f
internal const val NAV_TAB_ICON_SLOT_DP = 40f
internal const val NAV_TAB_ICON_LABEL_GAP_DP = 2f
internal const val NAV_TAB_LABEL_INDICATOR_GAP_DP = 1f
internal const val NAV_TAB_INDICATOR_HEIGHT_DP = 3f
internal const val NAV_TAB_LABEL_BASE_FONT_SIZE_SP = 9.5f // barra sincronizada: Financeiro inteiro no S23
internal const val NAV_TAB_LABEL_MIN_FONT_SIZE_SP = 6.5f
internal const val NAV_TAB_LABEL_LINE_HEIGHT_SP = 12f

/** Reserva de cada lado do rótulo dentro do slot da aba. */
internal const val NAV_TAB_LABEL_SIDE_RESERVE_DP = 4f

/**
 * Largura útil do rótulo: slot da aba menos a reserva dos dois lados.
 * Dois rótulos vizinhos no limite ficam a 8dp um do outro (≥ 4dp),
 * então "Métricas" e "Financeiro" nunca colam.
 */
internal fun navTabLabelAvailableWidthDp(slotWidthDp: Float): Float =
    (slotWidthDp - 2f * NAV_TAB_LABEL_SIDE_RESERVE_DP).coerceAtLeast(0f)

/**
 * Fonte do rótulo: base de 10,5sp, reduzida só o necessário para o texto
 * inteiro caber na largura útil (a medição já inclui o fontScale do
 * aparelho). O piso de 7sp só aparece em tela/fonte extremas, onde o
 * tamanho efetivo continua ~9dp; abaixo disso, reticências como última
 * defesa, nunca vazamento sobre a aba vizinha.
 */
internal fun navTabLabelFontSizeSp(
    measuredWidthPx: Float,
    availableWidthPx: Float
): Float {
    if (measuredWidthPx <= 0f) return NAV_TAB_LABEL_BASE_FONT_SIZE_SP
    if (availableWidthPx <= 0f) return NAV_TAB_LABEL_MIN_FONT_SIZE_SP
    val scale = (availableWidthPx / measuredWidthPx).coerceAtMost(1f)
    return (NAV_TAB_LABEL_BASE_FONT_SIZE_SP * scale)
        .coerceAtLeast(NAV_TAB_LABEL_MIN_FONT_SIZE_SP)
}

/** Altura do alvo de toque de uma aba (coluna inteira). */
internal fun navTabTouchHeightDp(fontScale: Float): Float =
    NAV_TAB_ICON_SLOT_DP + NAV_TAB_ICON_LABEL_GAP_DP +
        NAV_TAB_LABEL_LINE_HEIGHT_SP * fontScale +
        NAV_TAB_LABEL_INDICATOR_GAP_DP + NAV_TAB_INDICATOR_HEIGHT_DP

/** Altura total da barra, sem o inset da barra de navegação do sistema. */
internal fun navBarTotalHeightDp(fontScale: Float): Float =
    2f * NAV_BAR_OUTER_VERTICAL_PADDING_DP +
        2f * NAV_BAR_ROW_VERTICAL_PADDING_DP +
        navTabTouchHeightDp(fontScale)

@Composable
private fun MenuInteligenteBottomBar(
    destinations: List<TopLevelNavItem>,
    currentDestination: androidx.navigation.NavDestination?,
    maintenanceAlertCount: Int,
    botActive: Boolean,
    onNavigate: (RodaNorteDestination) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("menu_inteligente_bottom_bar"),
        color = Color(0xFF0C1219),
        border = BorderStroke(1.dp, BorderNavy.copy(alpha = 0.7f)),
        tonalElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            // Slots iguais (weight): SpaceEvenly deixava rótulo longo
            // roubar largura e Métricas/Financeiro colavam no S23.
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            destinations.forEach { dest ->
                val selected = currentDestination?.hierarchy?.any {
                    it.hasRoute(dest.route::class)
                } == true
                val isRobot = dest.route is RodaNorteDestination.Robot
                val hasAlertDot = dest.route is RodaNorteDestination.Maintenance && maintenanceAlertCount > 0

                val iconScale by animateFloatAsState(
                    targetValue = if (selected) 1.08f else 1.0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "nav_scale_${dest.tag}"
                )
                val indicatorWidth by animateDpAsState(
                    targetValue = if (selected) 36.dp else 0.dp,
                    animationSpec = tween(220),
                    label = "nav_indicator_${dest.tag}"
                )
                val iconTint by animateColorAsState(
                    targetValue = if (selected) RodaYellow else TextMuted,
                    animationSpec = tween(180),
                    label = "nav_tint_${dest.tag}"
                )

                val interactionSource = remember { MutableInteractionSource() }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (selected) {
                                Brush.verticalGradient(
                                    colors = listOf(
                                        RodaYellow.copy(alpha = 0.20f),
                                        RodaYellow.copy(alpha = 0.04f)
                                    )
                                )
                            } else {
                                Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                            }
                        )
                        .clickable(
                            interactionSource = interactionSource,
                            indication = ripple(color = RodaYellow, bounded = true),
                            onClick = { onNavigate(dest.route) }
                        )
                        .testTag(dest.tag),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 0.dp, bottom = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .height(2.5.dp)
                                .width(indicatorWidth)
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) RodaYellow else Color.Transparent)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(contentAlignment = Alignment.TopEnd) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .scale(iconScale),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label,
                                    tint = iconTint,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            if (isRobot) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = if (botActive) Color(0xFF26D97F) else Color(0xFF334155),
                                    modifier = Modifier.padding(start = 12.dp)
                                ) {
                                    Text(
                                        text = "BOT",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = androidx.compose.ui.unit.TextUnit(
                                                7.5f,
                                                androidx.compose.ui.unit.TextUnitType.Sp
                                            ),
                                            lineHeight = androidx.compose.ui.unit.TextUnit(
                                                9f,
                                                androidx.compose.ui.unit.TextUnitType.Sp
                                            )
                                        ),
                                        color = if (botActive) MidnightBg else TextSecondary,
                                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                                    )
                                }
                            } else if (hasAlertDot) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(AlertRed)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))
                        // Rótulo inteiro na escala real: shrink medido do
                        // projeto real (Financeiro não vira "Financ...").
                        NavTabLabel(
                            label = dest.label,
                            selected = selected,
                            color = if (selected) RodaYellow else TextMuted
                        )
                    }
                }
            }
        }
    }
}

/** Pílula verde "BOT" integrada ao ícone da aba/rail Robô. Compacta
 *  para caber ancorada no canto do círculo sem invadir a aba vizinha. */
@Composable
private fun BotBadgePill(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(ProfitGreen, RoundedCornerShape(50))
            .padding(horizontal = 4.dp, vertical = 1.dp)
            .testTag("nav_robot_bot_badge")
            // O estado já vai na descrição da aba ("Robô, robô ativo");
            // a pílula em si não anuncia de novo.
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "BOT",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 8.5.sp,
                lineHeight = 10.sp,
                letterSpacing = 0.sp
            ),
            color = MidnightBg,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Rótulo da aba em 1 linha, inteiro na escala real (384dp, fonte 1,15)
 * e em 360dp: mede o texto contra a largura do slot menos a reserva de
 * 4dp de cada lado ([navTabLabelAvailableWidthDp]) e reduz a fonte de
 * 10,5sp só o necessário — a medição já inclui o fontScale do aparelho,
 * então "Financeiro" com fonte 1,3x também cabe inteiro. Sem
 * overflow visível vazando sobre a vizinha: reticências só como última
 * defesa no piso de fonte, presas à largura útil.
 *
 * Todas as abas usam a mesma altura de linha (12sp) e a baseline é
 * ancorada na mesma posição, mesmo quando um rótulo encolhe mais que o
 * vizinho.
 */
@Composable
private fun NavTabLabel(
    label: String,
    selected: Boolean,
    color: Color
) {
    val baseStyle = MaterialTheme.typography.labelSmall.copy(
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        fontSize = NAV_TAB_LABEL_BASE_FONT_SIZE_SP.sp,
        lineHeight = NAV_TAB_LABEL_LINE_HEIGHT_SP.sp,
        // Sem espaçamento extra entre letras: devolve ~1,5sp de largura
        // aos rótulos longos sem reduzir a fonte.
        letterSpacing = 0.sp
    )
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val availableDp = navTabLabelAvailableWidthDp(maxWidth.value).dp
        val availablePx = with(density) { availableDp.toPx() }
        val measuredPx = remember(label, baseStyle, density) {
            textMeasurer.measure(
                text = label,
                style = baseStyle,
                maxLines = 1,
                softWrap = false
            ).size.width.toFloat() * 1.10f // folga de medição (ver AutoShrinkText)
        }
        val finalStyle = baseStyle.copy(
            fontSize = navTabLabelFontSizeSp(measuredPx, availablePx).sp
        )
        // Baseline comum às 6 abas: desloca o texto para a baseline dele
        // cair sempre a 9,8sp do topo da caixa do rótulo.
        val baselineOffsetDp = remember(label, finalStyle, density) {
            val firstBaselinePx = textMeasurer.measure(
                text = label,
                style = finalStyle,
                maxLines = 1,
                softWrap = false
            ).firstBaseline
            val targetBaselinePx = with(density) { 9.8f.sp.toPx() }
            with(density) { (targetBaselinePx - firstBaselinePx).toDp() }
                .coerceIn((-2).dp, 2.dp)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(with(density) { NAV_TAB_LABEL_LINE_HEIGHT_SP.sp.toDp() }),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = finalStyle,
                color = color,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .widthIn(max = availableDp)
                    .offset(y = baselineOffsetDp)
            )
        }
    }
}
