package com.example

import android.Manifest
import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.location.LocationManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.example.core.location.LiveGpsTelemetry
import com.example.core.network.DemandImpactLevel
import com.example.core.network.RainDemandInsight
import com.example.core.network.WeatherConditionType
import com.example.core.network.WeatherForecastReport
import com.example.data.local.ExpenseCategory
import com.example.data.local.ExpenseEntity
import com.example.data.local.FuelingEntity
import com.example.data.local.JourneyDistanceSource
import com.example.data.local.JourneyEntity
import com.example.data.local.JourneyStatus
import com.example.data.local.MapZoneEntity
import com.example.data.local.RideEntity
import com.example.data.local.RidePlatform
import com.example.core.network.PlatformLogoCache
import com.example.domain.financial.CalendarDayStatus
import com.example.domain.financial.FinanceDashboardAggregator
import com.example.domain.financial.FinancePeriodFilter
import com.example.domain.financial.HomeFinancialSummary
import com.example.domain.financial.JourneyCoverageSnapshot
import com.example.domain.financial.PeriodMetricsSummary
import com.example.domain.financial.PlatformBreakdown
import com.example.domain.rides.MapZoneBlockMode
import com.example.domain.rides.MapZoneShape
import com.example.domain.rides.PlatformBotMode
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.PlatformSpec
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RobotConfig
import com.example.domain.rides.RobotRuntimeController
import com.example.domain.rides.RobotRuntimeState
import com.example.ui.home.HomeScreen
import com.example.ui.home.HomeUiState
import com.example.ui.navigation.RodaNorteDestination
import com.example.ui.navigation.RodaNorteDestination as NavDest
import com.example.ui.navigation.rodaNorteBottomBarDestinations
import com.example.ui.components.HourlyEarningsPoint
import com.example.ui.sections.DailyChartBar
import com.example.ui.sections.FinanceCalendarScreen
import com.example.ui.sections.MetricsScreen
import com.example.ui.sections.RadarUiState
import com.example.ui.sections.RidesScreen
import com.example.ui.sections.RobotScreen
import com.example.ui.sections.SettingsGroup
import com.example.ui.sections.SettingsScreen
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.RodaNorteTheme
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import java.io.File
import java.io.FileOutputStream
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Escala real do S23 Ultra do Eliezer, medida no print de reprovação da
 * DEV 461 (`1001876804_3_5n6h.jpg`, 955x2048 px) — fixture reutilizável
 * para prints antes/depois de QUALQUER tela (não só a Início):
 *
 * - Largura 384dp: margem dos cards 12dp = 30px (30/955 = 12/384);
 *   círculo amarelo da aba ativa 40dp x escala 1,12 = 44,8dp = 111px;
 *   emblema do cabeçalho 40dp = ~100px; respiro da barra inferior
 *   10dp = ~25px. Tudo fecha em 2,487px/dp (955/384), ou seja, o
 *   aparelho NÃO está nos 411dp da fixture antiga: está em 384dp
 *   (zoom de exibição/densidade do Samsung), e a altura proporcional
 *   é 2048/2,487 = 824dp.
 * - A tela real NÃO recebe 824dp: o Scaffold desconta a barra de
 *   status (~25dp, centro do cabeçalho de 48dp em ~55dp com o
 *   respiro de 6dp da coluna) e
 *   a barra inferior inteira (~98dp: respiros 8+8 + superfície de
 *   82dp medida no print, de 733dp a 815dp). Sobra ~701dp úteis para
 *   a Início — abaixo dos 810dp que ligam o modo compacto e muito
 *   abaixo dos 891dp livres da fixture antiga (que ainda renderizava
 *   a Início solta, sem status nem barra inferior).
 * - Fonte ampliada [FONT_SCALE] = 1,15, calibrada pelos candidatos
 *   `antes-462-escala-*`: em 384dp com fonte 1,0 a tela cabe inteira
 *   (sem sobreposição, "HOJE" visível, mini-cards iguais); com 1,3
 *   ela quebra além do print real (saudação truncada, Meta em 2
 *   linhas, Pausar/Encerrar somem). Em 360dp/fonte 1,15 também
 *   quebra além do real e em 411dp/fonte 1,15 cabe — a largura fica
 *   cercada em 384dp. Com 384x824 + fonte 1,15 + moldura, as
 *   fronteiras das seções batem com o print real a 1-2dp (Cockpit
 *   termina em 380dp nos dois, Turno 399-537dp, clima termina em
 *   649dp, Pausar/Encerrar terminam em 719dp, barra 733/734-814/815dp)
 *   e todos os defeitos reaparecem: "HOJE" cortado, "Média R$/km" em
 *   2 linhas com mini-cards desiguais e Pausar/Encerrar espremidos
 *   sobre Manutenção/Financeiro.
 *
 * Uso: `@Config(sdk = [35], qualifiers = EscalaRealS23.QUALIFIERS)`,
 * renderizar dentro de uma moldura com [STATUS_BAR_DP] no topo e a
 * barra inferior real embaixo (ver `setHomeEscalaRealContent`), com
 * `LocalDensity` em [FONT_SCALE]. Sem a moldura, o print volta a
 * mentir sobre a altura útil.
 */
internal object EscalaRealS23 {
    const val WIDTH_DP = 384
    const val HEIGHT_DP = 824
    const val STATUS_BAR_DP = 25
    const val FONT_SCALE = 1.15f
    const val QUALIFIERS = "w384dp-h824dp-xhdpi"
}

/**
 * Prints ANTES/DEPOIS da reformulação (Início, Robô, barra inferior,
 * Financeiro/Agenda e grupo 4 dos Ajustes), sem emulador: Robolectric
 * GraphicsMode NATIVE, mesmo padrão de RidesScreenshotTest e
 * SettingsScreenshotTest (411x891dp xhdpi, fonte ampliada 1.3x, prints/).
 *
 * DEPOIS (integração): dayRides alimenta a sparkline do gauge; barra
 * com selo BOT (showBotBadge) e 6 abas; Financeiro abre no Resumo
 * (hoje, últimos 7 dias e vazio, via FinanceDashboardAggregator real);
 * perfis do robô na aba Plataformas e no grupo 4; Início também sem
 * banner; Corridas com banner único e logos em fallback (sem ícone
 * do PackageManager nem logo do painel: monograma).
 * Prefixo via variável de ambiente REFORMULACAO_PRINTS_PREFIX
 * (padrão "antes-reformulacao"; os agentes da implementação geram o
 * "depois" com REFORMULACAO_PRINTS_PREFIX=depois-reformulacao e o MESMO
 * comando, com --no-daemon para o worker herdar o ambiente).
 *
 * Fixture única e consistente (pt-BR): turno ativo há 4h38, 16 corridas,
 * bruto R$ 246,90, líquido das corridas R$ 212,60, 104,3 km, gastos
 * R$ 18,00, custos acumulados R$ 86,40, líquido real R$ 108,20, meta do
 * dia R$ 285,00 (74%), Hard-Lock ligado numa corrida Uber. Financeiro e
 * grupo 4 reusam SettingsTestFixtures (mesma fixture dos prints depois-*
 * dos Ajustes), sem duplicar estado.
 *
 * Barra inferior: MenuInteligenteBottomBar é `private` em
 * RodaNorteNavigation.kt e este arquivo não pode editar produção, então
 * o composable real é invocado por reflexão com um NavController real
 * (destino selecionado de verdade) e os destinos públicos
 * rodaNorteBottomBarDestinations. Se a reflexão falhar (ex.: assinatura
 * mudou na reformulação), cai para uma casca mínima que replica os
 * valores atuais lidos do código — o log PRINT-BARRA diz qual caminho
 * foi usado; casca não prova a barra nova, só o layout dos destinos.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class ReformulacaoScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    // fontScale realmente visto dentro da composicao (prova da fixture).
    private var observedFontScale: Float = -1f

    private fun assertFontScaleApplied(expected: Float) {
        println(
            "FIXTURE-FONTSCALE esperado=$expected observado=$observedFontScale"
        )
        check(kotlin.math.abs(observedFontScale - expected) < 0.001f) {
            "fontScale da fixture nao aplicado: esperado=$expected " +
                "observado=$observedFontScale"
        }
    }

    private val prefix: String =
        System.getenv("REFORMULACAO_PRINTS_PREFIX") ?: "antes-reformulacao"

    private val outDir: File = File(
        System.getProperty("prints.dir")
            ?: File(System.getProperty("user.dir"), "../../prints").canonicalPath
    ).apply { mkdirs() }

    @Before
    fun prepareEnvironment() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // Motorista estabelecido: card de primeiros passos já dispensado.
        context.getSharedPreferences("rodanorte_onboarding", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("first_steps_dismissed", true)
            .putBoolean("first_offer_seen", true)
            .putBoolean("notification_permission_asked", true)
            .commit()
        // Turno ativo com GPS: permissões concedidas e provedor ligado,
        // para o card do turno mostrar o estado verde real (não o aviso
        // de permissão que o ambiente de teste mostraria por padrão).
        val app = context.applicationContext as Application
        Shadows.shadowOf(app).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS
        )
        val locationManager =
            context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        Shadows.shadowOf(locationManager)
            .setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        Shadows.shadowOf(locationManager)
            .setProviderEnabled(LocationManager.NETWORK_PROVIDER, true)
        seedPlatforms()
        seedRobotRuntime()
    }

    @After
    fun resetRobotRuntime() {
        // O controlador é singleton: não vazar Hard-Lock/eventos para
        // outros testes da suíte.
        RobotRuntimeController.forceUnlock()
        RobotRuntimeController.clearEvents()
    }

    private fun capture(name: String) {
        composeRule.mainClock.advanceTimeBy(500)
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val view = composeRule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(
            view.width.coerceAtLeast(1), view.height.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        view.draw(android.graphics.Canvas(bitmap))
        FileOutputStream(File(outDir, "$prefix-$name.png")).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        println("PRINT $prefix-$name ${bitmap.width}x${bitmap.height}")
    }

    private fun scrollDown(times: Int = 2) {
        repeat(times) {
            // Mira a área rolável da Início quando ela existe: swipe na
            // raiz pode começar sobre o rodapé fixo (360dp) e não rolar.
            val target = runCatching {
                composeRule.onNodeWithTag("home_scroll")
                    .fetchSemanticsNode()
                composeRule.onNodeWithTag("home_scroll")
            }.getOrNull() ?: composeRule.onRoot()
            target.performTouchInput {
                swipe(
                    start = center.copy(y = center.y + 500f),
                    end = center.copy(y = center.y - 500f),
                    durationMillis = 300
                )
            }
            composeRule.mainClock.advanceTimeBy(1000)
        }
    }

    // ---------- 1. Início ----------

    private fun setHomeContent(fontScale: Float = 1f, hardLocked: Boolean = true) {
        val sections = SettingsTestFixtures.uiState()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RodaNorteTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(density.density, fontScale)
                ) {
                    HomeScreen(
                        uiState = homeFixture(hardLocked = hardLocked),
                        snackbarHostState = remember { SnackbarHostState() },
                        onStartJourney = {},
                        onPauseJourney = {},
                        onResumeJourney = {},
                        onFinishJourney = {},
                        onRegisterFueling = { _, _, _, _, _, _, _ -> },
                        onMarkNotificationsRead = {},
                        onNavigateToSettings = {},
                        maintenanceSummary = sections.maintenanceSummary,
                        radarState = radarFixture(),
                        onClearFeedback = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
    }

    @Test
    fun captureInicioTurnoAtivoHardLock() {
        setHomeContent()
        capture("inicio")
        scrollDown(2)
        capture("inicio-rolado")
    }

    @Test
    fun captureInicioSemBanner() {
        // Sem Hard-Lock: sem banner, tudo tem que caber igual (sem rolagem).
        setHomeContent(hardLocked = false)
        capture("inicio-sem-banner")
        scrollDown(2)
        capture("inicio-sem-banner-rolado")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h800dp-xhdpi")
    fun captureInicio360dp() {
        setHomeContent()
        capture("inicio-360dp")
        scrollDown(2)
        capture("inicio-360dp-rolado")
    }

    @Test
    fun captureInicioFonteAmpliada() {
        setHomeContent(fontScale = 1.3f)
        capture("inicio-fonte-ampliada")
        scrollDown(2)
        capture("inicio-fonte-ampliada-rolado")
    }

    // ---------- 1b. Início na escala real do S23 (DEV 462) ----------
    //
    // Reprodução do print real que reprovou a 461: mesma moldura do
    // aparelho (status ~30dp + barra inferior real ~98dp descontados
    // da altura) e dados do print (R$ 37,69, 3 corridas, 22,4 km,
    // gauge R$ 1,68/km, Ritmo médio, R$ 13,47/h, meta 18%, turno
    // ativo há 2h47m55, clima 29°C, sem banner Hard-Lock).
    // Candidatos variam largura (altura proporcional ao aspecto do
    // aparelho, 824/384) e fontScale; o principal é o
    // captureInicioEscalaRealS23, na escala de EscalaRealS23.

    /**
     * Moldura do aparelho real: barra de status (respiro de
     * [EscalaRealS23.STATUS_BAR_DP]) + conteúdo com o peso restante +
     * barra inferior real — o mesmo desconto que o Scaffold faz com
     * `WindowInsets.statusBars` e o `bottomBar`. É esta altura útil
     * (~701dp em 384x824), e não a altura total, que a Início recebe.
     */
    private fun setHomeEscalaRealContent(fontScale: Float, hardLocked: Boolean = false) {
        val sections = SettingsTestFixtures.uiState()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RodaNorteTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(density.density, fontScale)
                ) {
                    val appliedDensity = LocalDensity.current
                    SideEffect { observedFontScale = appliedDensity.fontScale }
                    Column(
                        modifier = Modifier.fillMaxSize().background(MidnightBg)
                    ) {
                        Spacer(modifier = Modifier.height(EscalaRealS23.STATUS_BAR_DP.dp))
                        val navController = rememberNavController()
                        Box(modifier = Modifier.weight(1f)) {
                            NavHost(
                                navController = navController,
                                startDestination = RodaNorteDestination.Home,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                composable<RodaNorteDestination.Home> {
                                    HomeScreen(
                                        uiState = if (hardLocked) {
                                            homeFixturePrintReal().copy(
                                                robotRuntime = hardLockState()
                                            )
                                        } else {
                                            homeFixturePrintReal()
                                        },
                                        snackbarHostState = remember { SnackbarHostState() },
                                        onStartJourney = {},
                                        onPauseJourney = {},
                                        onResumeJourney = {},
                                        onFinishJourney = {},
                                        onRegisterFueling = { _, _, _, _, _, _, _ -> },
                                        onMarkNotificationsRead = {},
                                        onNavigateToSettings = {},
                                        // Sem alerta no print real: sem selo
                                        // no tile Manutenção.
                                        maintenanceSummary = sections.maintenanceSummary
                                            .copy(warningCount = 0, overdueCount = 0),
                                        radarState = radarFixturePrintReal(),
                                        onClearFeedback = {}
                                    )
                                }
                            }
                        }
                        val backStackEntry by navController.currentBackStackEntryAsState()
                        RealBottomBarOrShell(
                            currentDestination = backStackEntry?.destination,
                            startAtRides = false
                        )
                    }
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
        assertFontScaleApplied(fontScale)
    }

    @Test
    @Config(sdk = [35], qualifiers = EscalaRealS23.QUALIFIERS)
    fun captureInicioEscalaRealS23() {
        setHomeEscalaRealContent(fontScale = EscalaRealS23.FONT_SCALE)
        capture("escala-real-s23-inicio")
    }

    // ---------- Sincronização AI Studio (DEV 464): prints na escala real ----------

    @Test
    @Config(sdk = [35], qualifiers = EscalaRealS23.QUALIFIERS)
    fun captureSync464InicioHardLockS23() {
        setHomeEscalaRealContent(fontScale = EscalaRealS23.FONT_SCALE, hardLocked = true)
        capture("sync464-inicio-hardlock-s23")
    }

    @Test
    @Config(sdk = [35], qualifiers = EscalaRealS23.QUALIFIERS)
    fun captureSync464CorridasS23() {
        PlatformLogoCache.clear()
        seedPlatforms()
        val now = System.currentTimeMillis()
        val uiState = SettingsTestFixtures.uiState().copy(
            touchedRides = dayRidesFixture(now).mapIndexed { index, ride ->
                ride.copy(
                    id = 500L + index,
                    rideState = "TOCADA",
                    timestampMillis = now - index * 17 * 60_000L
                )
            },
            registeredRides = dayRidesFixture(now),
            dayViewStartMillis = 0L,
            overlayRobotConfig = robotConfig(),
            robotRuntime = hardLockState()
        )
        seedPlatforms()
        setEscalaRealContent(RodaNorteDestination.Rides) {
            Box(Modifier.fillMaxSize().background(Color(0xFF0B0A14))) {
                RidesScreen(
                    uiState = uiState,
                    snackbarHostState = remember { SnackbarHostState() },
                    onRegisterRide = { _, _, _, _, _, _, _, _, _, _ -> },
                    onAcceptTouchedRide = {},
                    onDeleteRide = {},
                    onSimulateOfferText = {},
                    onSimulateOfferStructured = { _, _, _, _, _, _, _ -> },
                    onDismissDetectedPreview = {},
                    onClearFeedback = {},
                    onUnlockRobot = {}
                )
            }
        }
        capture("sync464-corridas-s23")
    }

    @Test
    @Config(sdk = [35], qualifiers = EscalaRealS23.QUALIFIERS)
    fun captureSync464MetricasGraficosS23() {
        val now = System.currentTimeMillis()
        val uiState = SettingsTestFixtures.uiState().copy(
            overlayRobotConfig = robotConfig(),
            robotRuntime = hardLockState(),
            registeredRides = dayRidesFixture(now),
            rides = dayRidesFixture(now),
            periodMetrics = PeriodMetricsSummary(
                label = "Hoje",
                grossRevenueBrl = 246.90,
                netRideEarningsBrl = 212.60,
                estimatedCostsBrl = 86.40,
                realNetProfitBrl = 108.20,
                ridesCount = 16,
                totalDistanceKm = 104.3,
                totalMinutes = 278,
                earningsPerKmBrl = 2.04,
                earningsPerHourBrl = 45.88,
                profitMarginPercent = 43.8,
                averageConsumptionKmPerL = 11.5,
                extraExpensesBrl = 18.0
            )
        )
        setEscalaRealContent(RodaNorteDestination.Metrics) {
            MetricsScreen(
                uiState = uiState,
                onSelectPeriod = {},
                onToggleRealMode = {},
                onEditGoal = {},
                onOpenFinanceCalendar = {}
            )
        }
        composeRule.onNodeWithTag("metrics_subtab_graficos").performClick()
        composeRule.mainClock.advanceTimeBy(800)
        capture("sync464-metricas-graficos-s23")
    }

    @Test
    @Config(sdk = [35], qualifiers = EscalaRealS23.QUALIFIERS)
    fun captureSync464RoboEEditorS23() {
        setEscalaRealContent(RodaNorteDestination.Robot) {
            RobotScreen(
                config = robotConfig(),
                robotRuntimeController = RobotRuntimeController,
                snackbarHostState = remember { SnackbarHostState() },
                onUpdateOverlayConfig = {},
                onToggleFloatingBubble = {},
                onUnlockRobot = {},
                onNavigateToPlatforms = {},
                onNavigateToRules = {},
                onNavigateToLog = {},
                onClearFeedback = {}
            )
        }
        capture("sync464-robo-s23")
        composeRule.onNodeWithTag("robot_card_edit_robot_short", useUnmergedTree = true).performClick()
        composeRule.mainClock.advanceTimeBy(800)
        capture("sync464-robo-editor-s23")
    }

    @Test
    @Config(sdk = [35], qualifiers = EscalaRealS23.QUALIFIERS)
    fun captureSync465RoboZonasEEditorS23() {
        val zones = listOf(
            MapZoneEntity(
                id = 1L,
                name = "Área Central Restrita",
                shapeType = MapZoneShape.SQUARE.name,
                blockMode = MapZoneBlockMode.DROPOFF.name,
                pointsSerialized = "-10.8800,-61.9500;-10.8800,-61.9400;-10.8900,-61.9400;-10.8900,-61.9500",
                centerLat = -10.8850,
                centerLon = -61.9450,
                enabled = true
            ),
            MapZoneEntity(
                id = 2L,
                name = "Distrito Norte",
                shapeType = MapZoneShape.HEXAGON.name,
                blockMode = MapZoneBlockMode.BOTH.name,
                pointsSerialized = "-10.8600,-61.9500;-10.8600,-61.9400;-10.8700,-61.9400",
                centerLat = -10.8650,
                centerLon = -61.9450,
                enabled = false
            )
        )
        setEscalaRealContent(RodaNorteDestination.Robot) {
            RobotScreen(
                config = robotConfig(),
                robotRuntimeController = RobotRuntimeController,
                snackbarHostState = remember { SnackbarHostState() },
                onUpdateOverlayConfig = {},
                onToggleFloatingBubble = {},
                onUnlockRobot = {},
                onNavigateToPlatforms = {},
                onNavigateToRules = {},
                onNavigateToLog = {},
                onClearFeedback = {},
                mapZones = zones
            )
        }
        composeRule.onNodeWithTag("robot_tab_zones").performClick()
        composeRule.mainClock.advanceTimeBy(800)
        capture("sync465-robo-zonas-s23")
        composeRule.onNodeWithTag("robot_open_map_zones_button").performClick()
        composeRule.mainClock.advanceTimeBy(800)
        capture("sync465-editor-zonas-s23")
    }

    @Test
    @Config(sdk = [35], qualifiers = EscalaRealS23.QUALIFIERS)
    fun captureSync464FinanceiroS23() {
        val uiState = financeFixture(FinancePeriodFilter.HOJE)
        setEscalaRealContent(RodaNorteDestination.FinanceCalendar()) {
            Box(Modifier.fillMaxSize().background(Color(0xFF0B1021))) {
                FinanceCalendarScreen(
                    uiState = uiState,
                    snackbarHostState = remember { SnackbarHostState() },
                    onSelectCalendarDay = {},
                    onPreviousCalendarMonth = {},
                    onNextCalendarMonth = {}
                )
            }
        }
        capture("sync464-financeiro-s23")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w384dp-h824dp-xhdpi")
    fun captureInicioEscala384Fonte100() {
        setHomeEscalaRealContent(fontScale = 1.0f)
        capture("escala-384dp-fonte100")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w384dp-h824dp-xhdpi")
    fun captureInicioEscala384Fonte115() {
        setHomeEscalaRealContent(fontScale = 1.15f)
        capture("escala-384dp-fonte115")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w384dp-h824dp-xhdpi")
    fun captureInicioEscala384Fonte130() {
        setHomeEscalaRealContent(fontScale = 1.3f)
        capture("escala-384dp-fonte130")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h772dp-xhdpi")
    fun captureInicioEscala360Fonte115() {
        setHomeEscalaRealContent(fontScale = 1.15f)
        capture("escala-360dp-fonte115")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w411dp-h882dp-xhdpi")
    fun captureInicioEscala411Fonte115() {
        setHomeEscalaRealContent(fontScale = 1.15f)
        capture("escala-411dp-fonte115")
    }


    // ---------- 1c. DEPOIS 462 na escala real (moldura completa) ----------
    //
    // Rodar com REFORMULACAO_PRINTS_PREFIX=depois-462: os nomes saem
    // depois-462-*.png. Todas as telas na moldura do aparelho real
    // (status 25dp + barra inferior real, 384x824dp, fonte 1,15),
    // salvo as variações de largura/fonte da Início. A bolha OFF é
    // overlay de outro processo/janela: não aparece em print de
    // Compose — o que o print prova é o cabeçalho sem a bolha por
    // cima (sino e engrenagem inteiros e simétricos).

    /** Moldura escala-real genérica para qualquer tela. */
    private fun setEscalaRealContent(
        destination: RodaNorteDestination,
        fontScale: Float = EscalaRealS23.FONT_SCALE,
        content: @Composable () -> Unit
    ) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RodaNorteTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(density.density, fontScale)
                ) {
                    val appliedDensity = LocalDensity.current
                    SideEffect { observedFontScale = appliedDensity.fontScale }
                    Column(
                        modifier = Modifier.fillMaxSize().background(MidnightBg)
                    ) {
                        Spacer(modifier = Modifier.height(EscalaRealS23.STATUS_BAR_DP.dp))
                        val navController = rememberNavController()
                        Box(modifier = Modifier.weight(1f)) {
                            NavHost(
                                navController = navController,
                                startDestination = destination,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                composable<RodaNorteDestination.Home> { content() }
                                composable<RodaNorteDestination.Rides> { content() }
                                composable<RodaNorteDestination.Robot> { content() }
                                composable<RodaNorteDestination.Metrics> { content() }
                                composable<RodaNorteDestination.FinanceCalendar> { content() }
                                composable<RodaNorteDestination.Settings> { content() }
                            }
                        }
                        val backStackEntry by navController.currentBackStackEntryAsState()
                        RealBottomBarOrShell(
                            currentDestination = backStackEntry?.destination,
                            startAtRides = destination is RodaNorteDestination.Rides
                        )
                    }
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
        assertFontScaleApplied(fontScale)
    }

    @Test
    @Config(sdk = [35], qualifiers = EscalaRealS23.QUALIFIERS)
    fun captureDepois462InicioTopoERolado() {
        setHomeEscalaRealContent(fontScale = EscalaRealS23.FONT_SCALE)
        capture("inicio-topo")
        scrollDown(4)
        capture("inicio-rolado-fim")
    }

    @Test
    @Config(sdk = [35], qualifiers = EscalaRealS23.QUALIFIERS)
    fun captureDepois462InicioHardLock() {
        setHomeEscalaRealContent(
            fontScale = EscalaRealS23.FONT_SCALE, hardLocked = true
        )
        capture("inicio-hardlock")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h772dp-xhdpi")
    fun captureDepois462Inicio360dp() {
        setHomeEscalaRealContent(fontScale = EscalaRealS23.FONT_SCALE)
        capture("inicio-360dp")
    }

    @Test
    @Config(sdk = [35], qualifiers = EscalaRealS23.QUALIFIERS)
    fun captureDepois462InicioFonte130() {
        setHomeEscalaRealContent(fontScale = 1.3f)
        // Prova medida: titulo de 19sp de linha SEM auto-shrink mede
        // ~24,7dp de altura a 1,3x (seriam ~21,9dp a 1,15x e 19dp a
        // 1,0x). xhdpi: 2px por dp. Textos com auto-shrink encolhem
        // de proposito e nao servem de regua.
        val bounds = composeRule.onNodeWithText("Cockpit de Hoje")
            .fetchSemanticsNode().boundsInRoot
        val heightDp = bounds.height / 2f
        println("FIXTURE-FONTSCALE tituloTurno alturaDp=$heightDp")
        check(heightDp > 23f) {
            "titulo nao cresceu com fontScale 1,3: alturaDp=$heightDp"
        }
        capture("inicio-fonte130")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h772dp-xhdpi")
    fun captureDepois462Inicio360Fonte130() {
        setHomeEscalaRealContent(fontScale = 1.3f)
        capture("inicio-360dp-fonte130")
    }

    // ---------- 1d. Compactação 463: Início sem rolar na escala real ----------
    //
    // Rodar com REFORMULACAO_PRINTS_PREFIX=depois-463. A medição imprime
    // MEDIDA463 com alturas reais (dp) de cada zona/bloco e o estouro:
    // deslocamento máximo de rolagem = quanto o conteúdo passa da altura
    // útil do meio. Sem rolagem possível, o deslocamento é 0 e o último
    // bloco (Manutenção/Financeiro) já nasce inteiro acima do rodapé.

    private fun boundsDp(tag: String): FloatArray? = runCatching {
        val b = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
        // xhdpi: 2px por dp.
        floatArrayOf(b.top / 2f, b.bottom / 2f, b.height / 2f)
    }.getOrNull()

    private fun medirInicio463(rotulo: String) {
        fun fmt(tag: String): String {
            val b = boundsDp(tag)
            return if (b == null) "$tag=ausente"
            else "$tag[topo=%.1f fim=%.1f alt=%.1f]".format(b[0], b[1], b[2])
        }
        val turnoAntes = runCatching {
            composeRule.onNodeWithText("Turno & Odômetro")
                .fetchSemanticsNode().boundsInRoot.top / 2f
        }.getOrNull()
        println(
            "MEDIDA463 $rotulo repouso: " + listOf(
                "home_header", "robot_hard_lock_banner", "home_scroll",
                "home_financial_panel", "home_journey_card",
                "home_quick_actions_row", "home_weather_mini_card",
                "home_maintenance_card", "home_pause_resume_button"
            ).joinToString(" ") { fmt(it) }
        )
        scrollDown(6)
        val turnoDepois = runCatching {
            composeRule.onNodeWithText("Turno & Odômetro")
                .fetchSemanticsNode().boundsInRoot.top / 2f
        }.getOrNull()
        val estouro = if (turnoAntes != null && turnoDepois != null) {
            turnoAntes - turnoDepois
        } else {
            -1f
        }
        println(
            "MEDIDA463 $rotulo rolado: estouroDp=%.1f ".format(estouro) +
                listOf(
                    "home_journey_card", "home_quick_actions_row",
                    "home_weather_mini_card", "home_maintenance_card",
                    "home_finance_card", "home_pause_resume_button"
                ).joinToString(" ") { fmt(it) }
        )
    }

    @Test
    @Config(sdk = [35], qualifiers = EscalaRealS23.QUALIFIERS)
    fun medir463InicioSemBanner() {
        setHomeEscalaRealContent(fontScale = EscalaRealS23.FONT_SCALE)
        medirInicio463("sem-banner")
    }

    @Test
    @Config(sdk = [35], qualifiers = EscalaRealS23.QUALIFIERS)
    fun medir463InicioComBanner() {
        setHomeEscalaRealContent(
            fontScale = EscalaRealS23.FONT_SCALE, hardLocked = true
        )
        medirInicio463("com-banner")
    }

    @Test
    @Config(sdk = [35], qualifiers = EscalaRealS23.QUALIFIERS)
    fun captureDepois463InicioTopoEProvaSemRolagem() {
        setHomeEscalaRealContent(fontScale = EscalaRealS23.FONT_SCALE)
        capture("inicio-topo")
        // Prova de não-rolagem: tentar rolar não pode mover nada; o
        // print após a tentativa tem que ser idêntico ao do topo
        // (salvo o relógio do turno, que anda 1s por swipe simulado).
        scrollDown(4)
        capture("inicio-apos-tentar-rolar")
    }

    @Test
    @Config(sdk = [35], qualifiers = EscalaRealS23.QUALIFIERS)
    fun captureDepois463InicioHardLock() {
        setHomeEscalaRealContent(
            fontScale = EscalaRealS23.FONT_SCALE, hardLocked = true
        )
        capture("inicio-hardlock")
        scrollDown(4)
        capture("inicio-hardlock-apos-tentar-rolar")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h772dp-xhdpi")
    fun captureDepois463Inicio360Fonte130() {
        setHomeEscalaRealContent(fontScale = 1.3f)
        capture("inicio-360dp-fonte130")
        scrollDown(4)
        capture("inicio-360dp-fonte130-rolado-fim")
    }

    @Test
    @Config(sdk = [35], qualifiers = EscalaRealS23.QUALIFIERS)
    fun captureDepois462Corridas() {
        PlatformLogoCache.clear()
        seedPlatforms()
        val now = System.currentTimeMillis()
        val uiState = SettingsTestFixtures.uiState().copy(
            touchedRides = dayRidesFixture(now).mapIndexed { index, ride ->
                ride.copy(
                    id = 500L + index,
                    rideState = "TOCADA",
                    timestampMillis = now - index * 17 * 60_000L
                )
            },
            registeredRides = dayRidesFixture(now),
            dayViewStartMillis = 0L,
            overlayRobotConfig = robotConfig(),
            robotRuntime = hardLockState()
        )
        seedPlatforms()
        setEscalaRealContent(RodaNorteDestination.Rides) {
            Box(Modifier.fillMaxSize().background(Color(0xFF0B0A14))) {
                RidesScreen(
                    uiState = uiState,
                    snackbarHostState = remember { SnackbarHostState() },
                    onRegisterRide = { _, _, _, _, _, _, _, _, _, _ -> },
                    onAcceptTouchedRide = {},
                    onDeleteRide = {},
                    onSimulateOfferText = {},
                    onSimulateOfferStructured = { _, _, _, _, _, _, _ -> },
                    onDismissDetectedPreview = {},
                    onClearFeedback = {},
                    onUnlockRobot = {}
                )
            }
        }
        capture("corridas")
    }

    @Test
    @Config(sdk = [35], qualifiers = EscalaRealS23.QUALIFIERS)
    fun captureDepois462RoboRegras() {
        setEscalaRealContent(RodaNorteDestination.Robot) {
            RobotScreen(
                config = robotConfig(),
                robotRuntimeController = RobotRuntimeController,
                snackbarHostState = remember { SnackbarHostState() },
                onUpdateOverlayConfig = {},
                onToggleFloatingBubble = {},
                onUnlockRobot = {},
                onNavigateToPlatforms = {},
                onNavigateToRules = {},
                onNavigateToLog = {},
                onClearFeedback = {}
            )
        }
        composeRule.onNodeWithText("Plataformas").performClick()
        composeRule.mainClock.advanceTimeBy(500)
        capture("robo-regras")
    }

    @Test
    @Config(sdk = [35], qualifiers = EscalaRealS23.QUALIFIERS)
    fun captureDepois462FinanceiroResumo() {
        val uiState = financeFixture(FinancePeriodFilter.HOJE)
        setEscalaRealContent(RodaNorteDestination.FinanceCalendar()) {
            Box(Modifier.fillMaxSize().background(Color(0xFF0B1021))) {
                FinanceCalendarScreen(
                    uiState = uiState,
                    snackbarHostState = remember { SnackbarHostState() },
                    onSelectCalendarDay = {},
                    onPreviousCalendarMonth = {},
                    onNextCalendarMonth = {}
                )
            }
        }
        capture("financeiro-resumo")
    }

    @Test
    @Config(sdk = [35], qualifiers = EscalaRealS23.QUALIFIERS)
    fun captureDepois462FinanceiroAgenda() {
        val uiState = financeFixture(FinancePeriodFilter.HOJE)
        setEscalaRealContent(RodaNorteDestination.FinanceCalendar()) {
            Box(Modifier.fillMaxSize().background(Color(0xFF0B1021))) {
                FinanceCalendarScreen(
                    uiState = uiState,
                    snackbarHostState = remember { SnackbarHostState() },
                    onSelectCalendarDay = {},
                    onPreviousCalendarMonth = {},
                    onNextCalendarMonth = {}
                )
            }
        }
        composeRule.onNodeWithTag("finance_subtab_agenda").performClick()
        composeRule.mainClock.advanceTimeBy(500)
        capture("financeiro-agenda")
    }

    @Test
    @Config(sdk = [35], qualifiers = EscalaRealS23.QUALIFIERS)
    fun captureDepois462Metricas() {
        val now = System.currentTimeMillis()
        val uiState = SettingsTestFixtures.uiState().copy(
            overlayRobotConfig = robotConfig(),
            robotRuntime = hardLockState(),
            registeredRides = dayRidesFixture(now),
            rides = dayRidesFixture(now),
            periodMetrics = PeriodMetricsSummary(
                label = "Hoje",
                grossRevenueBrl = 246.90,
                netRideEarningsBrl = 212.60,
                estimatedCostsBrl = 86.40,
                realNetProfitBrl = 108.20,
                ridesCount = 16,
                totalDistanceKm = 104.3,
                totalMinutes = 278,
                earningsPerKmBrl = 2.04,
                earningsPerHourBrl = 45.88,
                profitMarginPercent = 43.8,
                averageConsumptionKmPerL = 11.5,
                emptyKm = 18.6,
                journeyDistanceKm = 104.3,
                platformBreakdowns = listOf(
                    PlatformBreakdown("uber", "Uber", 7, 112.40, 96.60, 38.20, 52.40, 45.5),
                    PlatformBreakdown("99", "99", 5, 78.30, 67.10, 29.60, 34.80, 31.6),
                    PlatformBreakdown("indrive", "inDrive", 4, 56.20, 48.90, 18.60, 21.00, 22.9)
                ),
                extraExpensesBrl = 18.0
            ),
            dailyChartBars = listOf(
                DailyChartBar("seg", 142.0, 58.0),
                DailyChartBar("ter", 168.5, 64.0),
                DailyChartBar("qua", 121.0, 49.0),
                DailyChartBar("qui", 189.0, 71.0),
                DailyChartBar("sex", 212.6, 86.4),
                DailyChartBar("sáb", 196.0, 78.0),
                DailyChartBar("dom", 88.0, 36.0)
            ),
            hourlyEarningsPoints = listOf(
                HourlyEarningsPoint("06h", 18.0),
                HourlyEarningsPoint("08h", 34.0),
                HourlyEarningsPoint("10h", 27.0),
                HourlyEarningsPoint("12h", 41.0),
                HourlyEarningsPoint("14h", 30.0),
                HourlyEarningsPoint("16h", 46.0),
                HourlyEarningsPoint("18h", 52.0)
            )
        )
        setEscalaRealContent(RodaNorteDestination.Metrics) {
            MetricsScreen(
                uiState = uiState,
                onSelectPeriod = {},
                onToggleRealMode = {},
                onEditGoal = {},
                onOpenFinanceCalendar = {}
            )
        }
        capture("metricas")
    }

    @Test
    @Config(sdk = [35], qualifiers = EscalaRealS23.QUALIFIERS)
    fun captureDepois462AjustesGrupo4() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val updateManager = SettingsTestFixtures.updateManager(context)
        val uiState = SettingsTestFixtures.uiState()
            .copy(robotRuntime = hardLockState(), overlayRobotConfig = robotConfig())
        seedPlatforms()
        setEscalaRealContent(RodaNorteDestination.Settings()) {
            Box(Modifier.fillMaxSize().background(Color(0xFF0B1021))) {
                SettingsScreen(
                    uiState = uiState,
                    snackbarHostState = remember { SnackbarHostState() },
                    onUpdateOverlayConfig = {},
                    onUpsertNeighborhoodRule = { _, _, _, _ -> },
                    onDeleteNeighborhoodRule = {},
                    onSaveVehicleProfile = { _, _, _, _, _, _ -> },
                    onClearFeedback = {},
                    appUpdateManager = updateManager,
                    onNavigateToMaintenance = {}
                )
            }
        }
        composeRule.onNodeWithTag(SettingsGroup.ROBOT.testTag).performClick()
        composeRule.mainClock.advanceTimeBy(500)
        capture("ajustes-grupo4")
    }

    // ---------- 2. Robô ----------

    private fun setRobotContent() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RodaNorteTheme {
                RobotScreen(
                    config = robotConfig(),
                    robotRuntimeController = RobotRuntimeController,
                    snackbarHostState = remember { SnackbarHostState() },
                    onUpdateOverlayConfig = {},
                    onToggleFloatingBubble = {},
                    onUnlockRobot = {},
                    onNavigateToPlatforms = {},
                    onNavigateToRules = {},
                    onNavigateToLog = {},
                    onClearFeedback = {}
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
    }

    @Test
    fun captureRoboPlataformas() {
        setRobotContent()
        capture("robo-plataformas")
        scrollDown(2)
        capture("robo-plataformas-rolado")
    }

    @Test
    fun captureRoboRegras() {
        setRobotContent()
        composeRule.onNodeWithText("Plataformas").performClick()
        capture("robo-regras")
    }

    @Test
    fun captureRoboLog() {
        setRobotContent()
        composeRule.onNodeWithText("Log").performClick()
        capture("robo-log")
        scrollDown(2)
        capture("robo-log-rolado")
    }

    // ---------- 3. Barra de navegação inferior ----------

    @Test
    fun captureBarraNavegacaoInicio() {
        setBottomBarContent(startAtRides = false)
        capture("barra-navegacao-inicio")
    }

    @Test
    fun captureBarraNavegacaoCorridas() {
        setBottomBarContent(startAtRides = true)
        capture("barra-navegacao-corridas")
    }

    private fun setBottomBarContent(startAtRides: Boolean) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RodaNorteTheme {
                Box(Modifier.fillMaxSize().background(MidnightBg)) {
                    val navController = rememberNavController()
                    NavHost(
                        navController = navController,
                        startDestination = if (startAtRides) {
                            RodaNorteDestination.Rides
                        } else {
                            RodaNorteDestination.Home
                        },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable<RodaNorteDestination.Home> { Box(Modifier.fillMaxSize()) }
                        composable<RodaNorteDestination.Rides> { Box(Modifier.fillMaxSize()) }
                    }
                    val backStackEntry by navController.currentBackStackEntryAsState()
                    Box(Modifier.align(Alignment.BottomCenter)) {
                        RealBottomBarOrShell(
                            currentDestination = backStackEntry?.destination,
                            startAtRides = startAtRides
                        )
                    }
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
    }

    /**
     * Invoca o MenuInteligenteBottomBar real (private) por reflexão.
     * $changed=0 (incerto) força a comparação normal do Compose na
     * primeira composição. Qualquer falha cai para a casca mínima.
     */
    @Composable
    private fun RealBottomBarOrShell(
        currentDestination: androidx.navigation.NavDestination?,
        startAtRides: Boolean
    ) {
        val composer = androidx.compose.runtime.currentComposer
        val invoked = remember(currentDestination, startAtRides) {
            runCatching {
                val clazz = Class.forName(
                    "com.example.ui.navigation.RodaNorteNavigationKt"
                )
                val method = clazz.declaredMethods.first {
                    it.name == "MenuInteligenteBottomBar"
                }
                method.isAccessible = true
                method
            }.getOrNull()
        }
        if (invoked != null) {
            val ok = runCatching {
                invoked.invoke(
                    null,
                    // Selo BOT visível na aba Robô (robô ligado/travado).
                    rodaNorteBottomBarDestinations.map { dest ->
                        if (dest.route is NavDest.Robot) {
                            dest.copy(showBotBadge = true)
                        } else {
                            dest
                        }
                    },
                    currentDestination,
                    0,
                    { _: RodaNorteDestination -> },
                    composer,
                    0
                )
            }.onFailure {
                println("PRINT-BARRA reflexao falhou: ${it.cause ?: it}")
            }.isSuccess
            if (ok) {
                println("PRINT-BARRA MenuInteligenteBottomBar real via reflexao")
                return
            }
        } else {
            println("PRINT-BARRA MenuInteligenteBottomBar nao encontrado")
        }
        BottomBarShell(startAtRides = startAtRides)
    }

    /**
     * Casca mínima (só se a reflexão falhar): replica os valores atuais
     * de MenuInteligenteBottomBar (fundo #0E0D18, raio 26dp, centro
     * Corridas em círculo #241C40/#F4D014) com os destinos públicos
     * reais. Não é o composable de produção.
     */
    @Composable
    private fun BottomBarShell(startAtRides: Boolean) {
        println("PRINT-BARRA usando casca minima (replica de teste)")
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0E0D18))
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .testTag("menu_inteligente_bottom_bar_casca"),
                shape = RoundedCornerShape(26.dp),
                color = Color(0xFF0E0D18),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp, RodaPurpleBorder.copy(alpha = 0.48f)
                ),
                tonalElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    rodaNorteBottomBarDestinations.forEach { dest ->
                        val selected = if (startAtRides) {
                            dest.route is RodaNorteDestination.Rides
                        } else {
                            dest.route is RodaNorteDestination.Home
                        }
                        val isCenterRides = dest.route is RodaNorteDestination.Rides
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable {}
                                .padding(vertical = 4.dp)
                                .testTag(dest.tag),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            if (isCenterRides) {
                                Surface(
                                    modifier = Modifier.size(36.dp),
                                    shape = CircleShape,
                                    color = if (selected) {
                                        Color(0xFFF4D014)
                                    } else {
                                        Color(0xFF241C40)
                                    },
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (selected) {
                                            Color(0xFFF4D014)
                                        } else {
                                            RodaPurpleBorder.copy(alpha = 0.45f)
                                        }
                                    )
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (selected) {
                                                dest.selectedIcon
                                            } else {
                                                dest.unselectedIcon
                                            },
                                            contentDescription = dest.label,
                                            tint = if (selected) {
                                                Color(0xFF141005)
                                            } else {
                                                TextSecondary
                                            },
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) {
                                                Color(0x26F4D014)
                                            } else {
                                                Color.Transparent
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (selected) {
                                            dest.selectedIcon
                                        } else {
                                            dest.unselectedIcon
                                        },
                                        contentDescription = dest.label,
                                        tint = if (selected) {
                                            Color(0xFFF4D014)
                                        } else {
                                            TextMuted
                                        },
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (dest.route is NavDest.Robot) {
                                Text(
                                    text = "BOT",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color(0xFF17C964),
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = dest.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) {
                                        FontWeight.Bold
                                    } else {
                                        FontWeight.Medium
                                    }
                                ),
                                color = if (selected) Color(0xFFF4D014) else TextMuted,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Box(
                                modifier = Modifier
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (selected) {
                                            Color(0xFFF4D014)
                                        } else {
                                            Color.Transparent
                                        }
                                    )
                                    .then(
                                        if (selected) {
                                            Modifier.widthIn(min = 24.dp)
                                        } else {
                                            Modifier
                                        }
                                    )
                            )
                        }
                    }
                }
            }
        }
    }

    // ---------- 4. Financeiro/Agenda + grupo 4 dos Ajustes ----------

    private fun setFinanceContent(uiState: com.example.ui.sections.SectionsUiState) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RodaNorteTheme {
                Box(Modifier.fillMaxSize().background(Color(0xFF0B1021))) {
                    FinanceCalendarScreen(
                        uiState = uiState,
                        snackbarHostState = remember { SnackbarHostState() },
                        onSelectCalendarDay = {},
                        onPreviousCalendarMonth = {},
                        onNextCalendarMonth = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
    }

    @Test
    fun captureFinanceiroResumoHoje() {
        // Sub-aba inicial é o Resumo; dashboard real do agregador (hoje).
        setFinanceContent(financeFixture(FinancePeriodFilter.HOJE))
        capture("financeiro-resumo-hoje")
        scrollDown(2)
        capture("financeiro-resumo-hoje-rolado")
    }

    @Test
    fun captureFinanceiroResumo7Dias() {
        setFinanceContent(financeFixture(FinancePeriodFilter.ULTIMOS_7_DIAS))
        capture("financeiro-resumo-7dias")
        scrollDown(2)
        capture("financeiro-resumo-7dias-rolado")
    }

    @Test
    fun captureFinanceiroResumoVazio() {
        setFinanceContent(financeEmptyFixture())
        capture("financeiro-resumo-vazio")
    }

    @Test
    fun captureFinanceiroAgenda() {
        setFinanceContent(financeFixture(FinancePeriodFilter.HOJE))
        composeRule.onNodeWithTag("finance_subtab_agenda").performClick()
        composeRule.mainClock.advanceTimeBy(500)
        capture("financeiro-agenda")
        scrollDown(2)
        capture("financeiro-agenda-rolado")
    }

    // ---------- 5. Corridas: banner único + logos em fallback ----------

    @Test
    fun captureCorridasBannerLogosFallback() {
        // Sem ícone do PackageManager (Robolectric não tem os apps) e sem
        // logo do painel: cai no monograma da plataforma.
        PlatformLogoCache.clear()
        seedPlatforms()
        val now = System.currentTimeMillis()
        val uiState = SettingsTestFixtures.uiState().copy(
            touchedRides = dayRidesFixture(now).mapIndexed { index, ride ->
                ride.copy(
                    id = 500L + index,
                    rideState = "TOCADA",
                    timestampMillis = now - index * 17 * 60_000L
                )
            },
            registeredRides = dayRidesFixture(now),
            dayViewStartMillis = 0L,
            overlayRobotConfig = robotConfig(),
            robotRuntime = hardLockState()
        )
        seedPlatforms()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RodaNorteTheme {
                Box(Modifier.fillMaxSize().background(Color(0xFF0B0A14))) {
                    RidesScreen(
                        uiState = uiState,
                        snackbarHostState = remember { SnackbarHostState() },
                        onRegisterRide = { _, _, _, _, _, _, _, _, _, _ -> },
                        onAcceptTouchedRide = {},
                        onDeleteRide = {},
                        onSimulateOfferText = {},
                        onSimulateOfferStructured = { _, _, _, _, _, _, _ -> },
                        onDismissDetectedPreview = {},
                        onClearFeedback = {},
                        onUnlockRobot = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
        capture("corridas-banner-logos-fallback")
    }

    @Test
    fun captureAjustesGrupo4Robo() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val updateManager = SettingsTestFixtures.updateManager(context)
        // Runtime semeado: contadores/log do grupo 4 iguais aos da tela
        // Robô (a fixture compartilhada traz o runtime vazio).
        val uiState = SettingsTestFixtures.uiState()
            .copy(robotRuntime = hardLockState(), overlayRobotConfig = robotConfig())
        seedPlatforms()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RodaNorteTheme {
                Box(Modifier.fillMaxSize().background(Color(0xFF0B1021))) {
                    SettingsScreen(
                        uiState = uiState,
                        snackbarHostState = remember { SnackbarHostState() },
                        onUpdateOverlayConfig = {},
                        onUpsertNeighborhoodRule = { _, _, _, _ -> },
                        onDeleteNeighborhoodRule = {},
                        onSaveVehicleProfile = { _, _, _, _, _, _ -> },
                        onClearFeedback = {},
                        appUpdateManager = updateManager,
                        onNavigateToMaintenance = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.onNodeWithTag(SettingsGroup.ROBOT.testTag).performClick()
        composeRule.mainClock.advanceTimeBy(500)
        capture("ajustes-grupo4-robo")
        scrollDown(1)
        capture("ajustes-grupo4-robo-meio")
        scrollDown(2)
        capture("ajustes-grupo4-robo-rolado")
    }

    // ---------- Fixtures ----------

    private fun seedPlatforms() {
        // Mesmo catálogo dos prints de Corridas (6 plataformas regionais).
        PlatformCatalog.setRemoteSpecs(
            listOf(
                PlatformSpec("uber", "Uber", RidePlatform.UBER, "com.ubercab.driver", listOf("uber"), PlatformBotMode.AUTO),
                PlatformSpec("99", "99", RidePlatform.NINE_NINE, "com.taxis99.driver", listOf("99"), PlatformBotMode.AUTO),
                PlatformSpec("indrive", "inDrive", RidePlatform.INDRIVE, "sinet.startup.inDriver", listOf("indrive"), PlatformBotMode.MANUAL),
                PlatformSpec("urbano", "Urbano", RidePlatform.URBANO, "br.com.urbano.driver", listOf("urbano"), PlatformBotMode.AUTO),
                PlatformSpec("rapidoc", "RápidoC", RidePlatform.RAPIDOC, "br.com.rapidoc.driver", listOf("rapidoc"), PlatformBotMode.AUTO),
                PlatformSpec("urban66", "Urban66", RidePlatform.URBAN66, "br.com.urban66.driver", listOf("urban66"), PlatformBotMode.AUTO)
            )
        )
    }

    private fun robotConfig(): RideEvaluationConfig = RideEvaluationConfig(
        autoAcceptEnabled = true,
        floatingBotBubbleEnabled = true,
        adminScreenCaptureAuthorized = true,
        dailyGoalBrl = 285.0,
        monthlyGoalBrl = 5200.0,
        plannedWorkDaysPerMonth = 26,
        // inDrive manual e Urban66 desligada: mostra os três estados.
        disabledPlatforms = setOf("urban66"),
        // Perfis: curto genérico ligado, Uber vinculado ligado, longo
        // desligado com teto de viagem (lista da aba Plataformas/grupo 4).
        robots = listOf(
            RobotConfig.shortRidesDefault(),
            RobotConfig(
                id = "robot_uber",
                name = "Robô Uber Centro",
                enabled = true,
                minPerKmBrl = 2.40,
                minPerHourBrl = 45.0,
                minProfitBrl = 6.0,
                minFareBrl = 12.0,
                maxPickupKm = 2.5,
                platformIds = setOf("uber"),
                maxTripKm = 12.0
            ),
            RobotConfig.longRidesDefault().copy(maxTripKm = 25.0)
        )
    )

    /**
     * Semeia o singleton do robô pela API pública: eventos do dia
     * (contadores derivam deles) e Hard-Lock por último, numa corrida
     * Uber em andamento. Totais resultantes: 7 vistas (barrada por meta
     * não conta como vista), 3 auto-aceitas, 2 barradas pelas metas,
     * 1 travamento.
     */
    private fun seedRobotRuntime() {
        RobotRuntimeController.forceUnlock()
        RobotRuntimeController.clearEvents()
        val now = System.currentTimeMillis()
        fun minutesAgo(minutes: Long): Long = now - minutes * 60_000L
        // recordCapture empilha no topo: registrar do mais antigo ao novo.
        RobotRuntimeController.recordCapture(
            "Uber", 18.40, 7.2, 19, false, "AUTO_ACEITA",
            "Passou nas regras do Robô 1 (R$ 2,56/km).",
            nowMillis = minutesAgo(262)
        )
        RobotRuntimeController.recordCapture(
            "99", 11.90, 6.8, 22, false, "OFERTA_FILTRADA",
            "Fora do filtro: R$ 1,75/km abaixo do mínimo.",
            nowMillis = minutesAgo(231)
        )
        RobotRuntimeController.recordCapture(
            "Uber", 24.60, 9.4, 26, false, "AUTO_ACEITA",
            "Passou nas regras do Robô 1 (R$ 2,62/km).",
            nowMillis = minutesAgo(198)
        )
        RobotRuntimeController.recordCapture(
            "inDrive", 16.00, 7.9, 24, true, "MANUAL_DETECTADA",
            "Plataforma manual: só o semáforo foi mostrado.",
            nowMillis = minutesAgo(164)
        )
        RobotRuntimeController.recordCapture(
            "99", 9.80, 5.6, 17, false, "BLOQUEADA_GATE",
            "Barrada pelas metas do dia (ritmo abaixo do planejado).",
            nowMillis = minutesAgo(137)
        )
        RobotRuntimeController.recordCapture(
            "Urbano", 21.30, 8.1, 23, false, "AUTO_ACEITA",
            "Passou nas regras do Robô 1 (R$ 2,63/km).",
            nowMillis = minutesAgo(96)
        )
        RobotRuntimeController.recordCapture(
            "Uber", 13.20, 7.4, 25, false, "PERDIDA",
            "Oferta expirou antes da confirmação.",
            nowMillis = minutesAgo(58)
        )
        RobotRuntimeController.recordCapture(
            "RápidoC", 10.50, 6.1, 20, false, "BLOQUEADA_GATE",
            "Barrada pelas metas do dia (ritmo abaixo do planejado).",
            nowMillis = minutesAgo(34)
        )
        RobotRuntimeController.recordCapture(
            "99", 19.70, 7.7, 21, false, "OFERTA_FILTRADA",
            "Fora do filtro: embarque a 3,4 km acima do limite.",
            nowMillis = minutesAgo(19)
        )
        RobotRuntimeController.beginRide(
            platformId = "uber",
            platformName = "Uber",
            fareBrl = 22.80,
            originText = "Av. Marechal Rondon, 1200 - Centro",
            destinationText = "Rua das Flores, 450 - Jardim Aurélio Bernardi",
            nowMillis = minutesAgo(12)
        )
        RobotRuntimeController.setFloatingBubbleAttached(true)
    }

    private fun hardLockState(): RobotRuntimeState =
        RobotRuntimeController.state.value

    private fun homeFixture(hardLocked: Boolean = true): HomeUiState {
        val sections = SettingsTestFixtures.uiState()
        val now = System.currentTimeMillis()
        val startedAt = now - (4 * 60 + 56) * 60_000L
        return HomeUiState(
            driver = sections.driver,
            currentOpenJourney = JourneyEntity(
                id = 41,
                driverId = "driver-print",
                status = JourneyStatus.ACTIVE.name,
                startOdometerKm = 86435.7,
                startedAtMillis = startedAt,
                totalPausedMillis = 18 * 60_000L,
                distanceKm = 103.8,
                fixedDailyCostBrl = 18.0,
                gpsDistanceKm = 104.3,
                distanceSource = JourneyDistanceSource.GPS_AUTOMATICO.name,
                gpsPointsCount = 1874
            ),
            journeyStatus = JourneyStatus.ACTIVE,
            latestFueling = FuelingEntity(
                id = 12,
                driverId = "driver-print",
                liters = 32.5,
                totalPaid = 204.43,
                pricePerLiter = 6.29,
                odometerKm = 86380.0,
                fuelType = "Gasolina Comum",
                stationName = "Posto Central",
                timestampMillis = now - 26 * 3_600_000L
            ),
            vehicleProfile = sections.vehicleProfile,
            liveVehicleOdometerKm = 86540.0,
            useGpsJourneyTracking = true,
            liveGpsTelemetry = LiveGpsTelemetry(
                isTracking = true,
                hasGpsFix = true,
                isProviderEnabled = true,
                currentSpeedKmh = 32.0,
                accuracyMeters = 6f,
                providerName = "GPS",
                sessionGpsKm = 104.3,
                pointsCount = 1874,
                lastUpdateMillis = now,
                statusMessage = "GPS ativo"
            ),
            todayExpenses = listOf(
                ExpenseEntity(
                    id = 1,
                    driverId = "driver-print",
                    category = ExpenseCategory.CAFE_LANCHE.name,
                    description = "Café e lanche",
                    amountBrl = 12.0,
                    timestampMillis = now - 3 * 3_600_000L
                ),
                ExpenseEntity(
                    id = 2,
                    driverId = "driver-print",
                    category = ExpenseCategory.AGUA_LAVAGEM.name,
                    description = "Água mineral",
                    amountBrl = 6.0,
                    timestampMillis = now - 90 * 60_000L
                )
            ),
            goalConfig = robotConfig(),
            monthlyAnalytics = sections.monthlyAnalytics?.copy(
                adjustedDailyGoalTodayBrl = 285.0,
                todayEarnedBrl = 212.60
            ),
            financialSummary = HomeFinancialSummary(
                todayGrossRevenueBrl = 246.90,
                todayNetRideEarningsBrl = 212.60,
                todayRidesCount = 16,
                profitMarginPercent = 43.8,
                todayDistanceKm = 104.3,
                vehicleIndicators = sections.vehicleIndicators,
                coverage = JourneyCoverageSnapshot(
                    coverageRatio = 2.04f,
                    coveragePercent = 203.6,
                    accumulatedCostsBrl = 86.40,
                    realNetProfitBrl = 108.20,
                    amountNeededToCoverCostsBrl = 0.0,
                    hasCostBaseline = true
                ),
                todayExpensesBrl = 18.0
            ),
            unreadNotificationsCount = 2,
            robotRuntime = if (hardLocked) hardLockState() else com.example.domain.rides.RobotRuntimeState(),
            todayRideMinutes = 246,
            dayRides = dayRidesFixture(now)
        )
    }

    /**
     * Agenda a partir da fixture compartilhada, garantindo que "hoje"
     * tenha os mesmos números da Início (a fixture marca folga a cada
     * 7 dias; sem isso o relatório de hoje sairia vazio com o turno
     * ativo). Só ajusta quando hoje está vazio, somando os totais.
     */
    /**
     * Corridas registradas de hoje (16, líquido somando R$ 212,60):
     * alimenta a sparkline do gauge (últimas 5, R$/h) e o dashboard.
     */
    private fun dayRidesFixture(now: Long): List<RideEntity> {
        val nets = listOf(
            9.80, 11.40, 14.20, 8.60, 16.90, 12.30, 10.75, 18.40,
            13.10, 9.95, 15.60, 11.85, 17.25, 12.60, 14.90, 14.20
        )
        val platforms = listOf(
            RidePlatform.UBER, RidePlatform.NINE_NINE, RidePlatform.UBER,
            RidePlatform.INDRIVE, RidePlatform.URBANO, RidePlatform.NINE_NINE,
            RidePlatform.RAPIDOC, RidePlatform.UBER, RidePlatform.URBAN66,
            RidePlatform.NINE_NINE, RidePlatform.INDRIVE, RidePlatform.UBER,
            RidePlatform.URBANO, RidePlatform.RAPIDOC, RidePlatform.UBER,
            RidePlatform.NINE_NINE
        )
        val origins = listOf(
            "Av. Marechal Rondon, 1200 - Centro" to "Rua das Flores, 450 - Jardim Aurélio Bernardi",
            "Rua Seis de Maio, 88 - Centro" to "Av. Brasil, 2100 - Bairro União",
            "Av. Transcontinental, 640 - Casa Preta" to "Rua Maringá, 312 - Jardim dos Migrantes",
            "Rua Almirante Barroso, 95 - Centro" to "Av. JK, 1800 - Parque São Pedro"
        )
        return nets.mapIndexed { index, net ->
            val minutesAgo = 278L - index * 16L
            RideEntity(
                id = 300L + index,
                driverId = "driver-print",
                journeyId = 41,
                platform = platforms[index].name,
                grossAmount = net / 0.86,
                platformFeeAmount = net / 0.86 - net,
                netPlatformAmount = net,
                distanceKm = 5.2 + (index % 5) * 0.9,
                durationMinutes = 13 + (index % 6) * 3,
                estimatedCostBrl = 4.40 + (index % 4),
                estimatedNetProfitBrl = net - 5.0,
                timestampMillis = now - minutesAgo * 60_000L,
                rideState = "REGISTRADA",
                pickupDistanceKm = 0.8 + (index % 4) * 0.5,
                originText = origins[index % origins.size].first,
                destinationText = origins[index % origins.size].second,
                originNeighborhood = "Centro",
                destinationNeighborhood = "Jardim Aurélio Bernardi",
                qualityRating = listOf("BOA", "MEDIA", "TOP", "BOA")[index % 4]
            )
        }
    }

    private fun financeDashboardFor(
        period: FinancePeriodFilter,
        base: com.example.ui.sections.SectionsUiState
    ): com.example.domain.financial.FinanceDashboardSummary {
        val now = System.currentTimeMillis()
        val today = dayRidesFixture(now)
        // Dias anteriores p/ o filtro de 7 dias e a comparação terem base.
        val past = (1..8).flatMap { daysAgo ->
            dayRidesFixture(now - daysAgo * 86_400_000L).take(12).mapIndexed { i, ride ->
                ride.copy(id = 1000L + daysAgo * 100 + i)
            }
        }
        val journeys = (0..8).map { daysAgo ->
            JourneyEntity(
                id = 40L + daysAgo,
                driverId = "driver-print",
                status = JourneyStatus.FINISHED.name,
                startOdometerKm = 86000.0 + daysAgo * 110,
                startedAtMillis = now - daysAgo * 86_400_000L - 5 * 3_600_000L,
                endedAtMillis = now - daysAgo * 86_400_000L,
                distanceKm = 104.3,
                gpsDistanceKm = 104.3,
                fixedDailyCostBrl = 18.0
            )
        }
        return FinanceDashboardAggregator().aggregate(
            period = period,
            rides = today + past,
            journeys = journeys,
            fuelings = emptyList(),
            vehicleProfile = base.vehicleProfile,
            costConfig = robotConfig(),
            expenses = listOf(
                ExpenseEntity(
                    id = 1, driverId = "driver-print",
                    category = ExpenseCategory.CAFE_LANCHE.name,
                    description = "Café e lanche", amountBrl = 12.0,
                    timestampMillis = now - 3 * 3_600_000L
                ),
                ExpenseEntity(
                    id = 2, driverId = "driver-print",
                    category = ExpenseCategory.AGUA_LAVAGEM.name,
                    description = "Água mineral", amountBrl = 6.0,
                    timestampMillis = now - 90 * 60_000L
                )
            ),
            nowMillis = now
        )
    }

    private fun financeEmptyFixture(): com.example.ui.sections.SectionsUiState {
        val base = financeFixture(FinancePeriodFilter.HOJE)
        val empty = FinanceDashboardAggregator().aggregate(
            period = FinancePeriodFilter.HOJE,
            rides = emptyList(),
            journeys = emptyList(),
            fuelings = emptyList(),
            vehicleProfile = base.vehicleProfile,
            costConfig = robotConfig(),
            expenses = emptyList(),
            nowMillis = System.currentTimeMillis()
        )
        return base.copy(financePeriod = FinancePeriodFilter.HOJE, financeDashboard = empty)
    }

    private fun financeFixture(
        period: FinancePeriodFilter = FinancePeriodFilter.HOJE
    ): com.example.ui.sections.SectionsUiState {
        val base = SettingsTestFixtures.uiState()
        val withDashboard = base.copy(
            financePeriod = period,
            financeDashboard = financeDashboardFor(period, base)
        )
        val report = base.calendarReport ?: return withDashboard
        val today = report.days.firstOrNull { it.isToday } ?: return withDashboard
        if (today.ridesCount > 0) return withDashboard
        val todayWorked = today.copy(
            ridesCount = 16,
            grossRevenueBrl = 246.90,
            netEarningsBrl = 212.60,
            estimatedCostsBrl = 86.40,
            realNetProfitBrl = 108.20,
            distanceKm = 104.3,
            workedMinutes = 278,
            earningsPerKmBrl = 2.04,
            earningsPerHourBrl = 45.88,
            dailyGoalTargetBrl = 285.0,
            selectedMetricValueBrl = 246.90,
            goalAttainmentPercent = 86.6,
            status = CalendarDayStatus.PARTIAL
        )
        return withDashboard.copy(
            calendarReport = report.copy(
                days = report.days.map { if (it.isToday) todayWorked else it },
                workedDaysCount = report.workedDaysCount + 1,
                totalMonthSelectedBrl = report.totalMonthSelectedBrl + 246.90,
                totalMonthRides = report.totalMonthRides + 16,
                totalMonthDistanceKm = report.totalMonthDistanceKm + 104.3,
                totalMonthGrossBrl = report.totalMonthGrossBrl + 246.90,
                totalMonthRealNetBrl = report.totalMonthRealNetBrl + 108.20
            )
        )
    }

    /**
     * Dados do print real da 461 no S23: bruto/líquido R$ 37,69,
     * 3 corridas (R$ 12,56/corrida), 22,4 km GPS e 0,0 manual
     * (R$ 1,68/km), turno ativo há 2h47m55 (R$ 13,47/h), custo/km
     * R$ 0,00, meta R$ 200,00 em 18% (faltam R$ 162,31), sem gastos,
     * sem último abastecimento (só Manutenção | Financeiro), sem
     * banner Hard-Lock e sem selo no sino.
     */
    private fun homeFixturePrintReal(): HomeUiState {
        val base = homeFixture(hardLocked = false)
        val now = System.currentTimeMillis()
        val workedMillis = (2 * 3600 + 47 * 60 + 55) * 1000L
        val nets = listOf(11.20, 13.49, 13.00)
        return base.copy(
            driver = base.driver?.copy(fullName = "elzperolla (Master)"),
            currentOpenJourney = base.currentOpenJourney?.copy(
                startedAtMillis = now - workedMillis,
                totalPausedMillis = 0L,
                distanceKm = 0.0,
                gpsDistanceKm = 22.4,
                fixedDailyCostBrl = 0.0
            ),
            latestFueling = null,
            liveGpsTelemetry = base.liveGpsTelemetry.copy(sessionGpsKm = 22.4),
            todayExpenses = emptyList(),
            goalConfig = robotConfig().copy(dailyGoalBrl = 200.0),
            monthlyAnalytics = base.monthlyAnalytics?.copy(
                adjustedDailyGoalTodayBrl = 200.0,
                todayEarnedBrl = 37.69
            ),
            financialSummary = base.financialSummary.copy(
                todayGrossRevenueBrl = 37.69,
                todayNetRideEarningsBrl = 37.69,
                todayRidesCount = 3,
                todayDistanceKm = 22.4,
                coverage = base.financialSummary.coverage.copy(
                    accumulatedCostsBrl = 0.0,
                    realNetProfitBrl = 37.69,
                    hasCostBaseline = true
                ),
                todayExpensesBrl = 0.0
            ),
            unreadNotificationsCount = 0,
            todayRideMinutes = 168,
            dayRides = nets.mapIndexed { index, net ->
                RideEntity(
                    id = 700L + index,
                    driverId = "driver-print",
                    journeyId = 41,
                    platform = RidePlatform.UBER.name,
                    grossAmount = net,
                    platformFeeAmount = 0.0,
                    netPlatformAmount = net,
                    distanceKm = 7.4,
                    durationMinutes = 18 + index * 4,
                    estimatedCostBrl = 0.0,
                    estimatedNetProfitBrl = net,
                    timestampMillis = now - (120L - index * 45L) * 60_000L,
                    rideState = "REGISTRADA",
                    pickupDistanceKm = 1.0,
                    originText = "Centro",
                    destinationText = "Ji-Paraná - RO",
                    originNeighborhood = "Centro",
                    destinationNeighborhood = "Centro",
                    qualityRating = "MEDIA"
                )
            }
        )
    }

    /** Clima do print real: 29°C em Ji-Paraná, chuva (gota, borda âmbar). */
    private fun radarFixturePrintReal(): RadarUiState {
        val base = radarFixture()
        return base.copy(
            weather = base.weather?.copy(
                currentTempC = 29.0,
                currentCondition = WeatherConditionType.RAIN,
                currentDescription = "Chuva"
            )
        )
    }

    private fun radarFixture(): RadarUiState = RadarUiState(
        activeCity = "Ji-Paraná - RO",
        weather = WeatherForecastReport(
            cityLabel = "Ji-Paraná - RO",
            latitude = -10.88,
            longitude = -61.95,
            currentTempC = 31.0,
            apparentTempC = 34.0,
            humidityPct = 68,
            windSpeedKmh = 9.0,
            currentRainMm = 0.0,
            currentCondition = WeatherConditionType.PARTLY_CLOUDY,
            currentDescription = "Parcialmente nublado",
            rainDemandInsight = RainDemandInsight(
                hasUpcomingRain = true,
                headline = "Chuva prevista às 17h • demanda sobe",
                detail = "Pancadas no fim da tarde aumentam os chamados no Centro.",
                nextRainHourLabel = "17h",
                peakProbabilityPct = 70,
                impactLevel = DemandImpactLevel.ALTA
            ),
            next24Hours = emptyList(),
            dailyForecast = emptyList()
        )
    )
}
