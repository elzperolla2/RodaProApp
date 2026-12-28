package com.example.ui.sections

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import android.content.Intent
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.security.AuthenticatedSession
import com.example.data.repository.AuthRepository
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.PlatformBotMode
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.PlatformSpec
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RobotCaptureEvent
import com.example.domain.rides.RobotRuntimeState
import com.example.data.local.RidePlatform
import com.example.domain.rides.SemaphoreGrade
import com.example.service.SystemPermissionsHelper
import com.example.ui.components.RobotHardLockBanner
import com.example.ui.components.RodaFormatters
import com.example.ui.components.RodaNorteCard
import com.example.ui.components.StatusPill
import com.example.ui.components.neighborhoodRiskColor
import com.example.ui.components.platformBadgeColor
import com.example.ui.theme.AlertAmber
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
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RobotScreen(
    config: RideEvaluationConfig,
    robotRuntimeController: com.example.domain.rides.RobotRuntimeController,
    snackbarHostState: SnackbarHostState,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    onTogglePlatformMode: (String, PlatformBotMode) -> Unit,
    onToggleFloatingBubble: (Boolean) -> Unit,
    onUnlockRobot: () -> Unit,
    onNavigateToPlatforms: () -> Unit,
    onNavigateToRules: () -> Unit,
    onNavigateToLog: () -> Unit,
    onClearFeedback: () -> Unit,
    onBack: () -> Unit = {},
    onClearRobotLog: () -> Unit = {}
) {
    val context = LocalContext.current

    var robotTab by rememberSaveable { mutableStateOf(0) }
    var selectedPlatformId by rememberSaveable { mutableStateOf(PlatformCatalog.allSpecs.firstOrNull()?.id.orEmpty()) }
    var platformFilterEnabled by rememberSaveable { mutableStateOf(false) }
    var platformMaxKmDraft by rememberSaveable { mutableStateOf("2,0") }
    var platformMinPerKmDraft by rememberSaveable { mutableStateOf("2,50") }
    var platformMinProfitDraft by rememberSaveable { mutableStateOf("8,00") }
    var platformMinGradeDraft by rememberSaveable { mutableStateOf(SemaphoreGrade.BOA) }

    LaunchedEffect(selectedPlatformId, config.platformRobotFilters) {
        val filter = config.platformRobotFilters[selectedPlatformId]
        platformFilterEnabled = filter?.enabled ?: false
        platformMaxKmDraft = "%.1f".format(filter?.maxPickupKm ?: 2.0).replace('.', ',')
        platformMinPerKmDraft = "%.2f".format(filter?.minPerKmBrl ?: 2.50).replace('.', ',')
        platformMinProfitDraft = "%.2f".format(filter?.minProfitBrl ?: 8.0).replace('.', ',')
        platformMinGradeDraft = filter?.minGrade ?: SemaphoreGrade.BOA
    }

    var blockBadNeighborhoodDraft by remember(config.robotBlockBadNeighborhood) {
        mutableStateOf(config.robotBlockBadNeighborhood)
    }
    var blockUnknownNeighborhoodDraft by remember(config.robotBlockUnknownNeighborhood) {
        mutableStateOf(config.robotBlockUnknownNeighborhood)
    }
    var requireCompleteDataDraft by remember(config.robotRequireCompleteOfferData) {
        mutableStateOf(config.robotRequireCompleteOfferData)
    }
    var robotMinGradeDraft by remember(config.robotMinAcceptGrade) {
        mutableStateOf(config.robotMinAcceptGrade)
    }
    var robotUseCustomFiltersDraft by remember(config.robotUseCustomFilters) {
        mutableStateOf(config.robotUseCustomFilters)
    }
    var robotMinPassengerRatingDraft by remember(config.robotMinPassengerRating) {
        mutableStateOf("%.2f".format(config.robotMinPassengerRating).replace('.', ','))
    }
    var robotMaxPickupKmDraft by remember(config.robotAcceptMaxPickupKm) {
        mutableStateOf("%.1f".format(config.robotAcceptMaxPickupKm).replace('.', ','))
    }
    var robotMaxPickupMinDraft by remember(config.robotAcceptMaxPickupMinutes) {
        mutableStateOf(config.robotAcceptMaxPickupMinutes.toString())
    }
    var robotMinPerKmDraft by remember(config.robotAcceptMinPerKmBrl) {
        mutableStateOf("%.2f".format(config.robotAcceptMinPerKmBrl).replace('.', ','))
    }
    var robotMinPerHourDraft by remember(config.robotAcceptMinPerHourBrl) {
        mutableStateOf("%.0f".format(config.robotAcceptMinPerHourBrl))
    }
    var robotMinProfitDraft by remember(config.robotAcceptMinProfitBrl) {
        mutableStateOf("%.2f".format(config.robotAcceptMinProfitBrl).replace('.', ','))
    }

    val runtime: com.example.domain.rides.RobotRuntimeState by robotRuntimeController.state.collectAsStateWithLifecycle(
        initialValue = com.example.domain.rides.RobotRuntimeState(),
        lifecycleOwner = LocalLifecycleOwner.current
    )

    // Feedback handling - using a local state for now
    var localFeedback by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(localFeedback) {
        val msg = localFeedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            localFeedback = null
        }
    }

    Scaffold(
        containerColor = MidnightBg,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Robô e filtros de corrida",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("robot_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar",
                            tint = TextPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MidnightBg)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MidnightBg),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card da leitura automática
            item {
                RobotStatusCard(
                    config = config,
                    runtime = runtime,
                    onToggleRobot = { enabled ->
                        onUpdateOverlayConfig { it.copy(autoAcceptEnabled = enabled) }
                    },
                    onToggleBubble = { enabled ->
                        if (enabled && !SystemPermissionsHelper.checkAll(context).overlayGranted) {
                            SystemPermissionsHelper.openOverlaySettings(context)
                        } else {
                            onToggleFloatingBubble(enabled)
                        }
                    },
                    onUnlockRobot = onUnlockRobot
                )
            }

            // Abas
            item {
                TabRowSection(
                    tabs = listOf("Plataformas", "Regras", "Log"),
                    selectedIndex = robotTab,
                    onTabChange = { robotTab = it }
                )
            }

            when (robotTab) {
                0 -> {
                    // Plataformas
                    item {
                        PlatformsTabContent(
                            config = config,
                            onUpdateOverlayConfig = onUpdateOverlayConfig,
                            onTogglePlatformMode = onTogglePlatformMode,
                            onNavigateToPlatforms = onNavigateToPlatforms
                        )
                    }
                }
                1 -> {
                    // Regras
                    item {
                        RulesTabContent(
                            config = config,
                            onNavigateToRules = onNavigateToRules
                        )
                    }
                }
                2 -> {
                    // Log
                    item {
                        LogTabContent(
                            runtime = runtime,
                            onNavigateToLog = onNavigateToLog,
                            onClearLog = onClearRobotLog
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RobotStatusCard(
    config: RideEvaluationConfig,
    runtime: RobotRuntimeState,
    onToggleRobot: (Boolean) -> Unit,
    onToggleBubble: (Boolean) -> Unit,
    onUnlockRobot: () -> Unit
) {
    val captureAuthorized = config.adminScreenCaptureAuthorized
    val isHardLocked = runtime.isHardLocked

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Card principal do robô
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (config.autoAcceptEnabled) CardNavy else CardNavy.copy(alpha = 0.7f),
            border = BorderStroke(
                width = 1.dp,
                color = if (config.autoAcceptEnabled) ProfitGreen.copy(alpha = 0.65f) else BorderNavy
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (config.autoAcceptEnabled) ProfitGreen.copy(alpha = 0.15f) else MidnightBg,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (config.autoAcceptEnabled) ProfitGreen.copy(alpha = 0.55f) else BorderNavy
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.SmartToy,
                                    contentDescription = "Robô",
                                    tint = if (config.autoAcceptEnabled) ProfitGreen else TextMuted,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Robô de Aceite Automático",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = if (config.autoAcceptEnabled) {
                                    "Ligado · aceita sozinho as corridas que passam nas regras"
                                } else {
                                    "Desligado · apenas análise visual, você decide"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (config.autoAcceptEnabled) ProfitGreen else TextMuted
                            )
                        }
                    }
                    Switch(
                        checked = config.autoAcceptEnabled,
                        onCheckedChange = onToggleRobot,
                        colors = SwitchDefaults.colors(checkedThumbColor = MidnightBg, checkedTrackColor = ProfitGreen),
                        modifier = Modifier.testTag("robot_main_switch")
                    )
                }

                // Bolha flutuante
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Bolha Flutuante do Robô", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            "Verde = ativo · Vermelho = travado · Segure 3s para ocultar",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    Switch(
                        checked = config.floatingBotBubbleEnabled,
                        onCheckedChange = onToggleBubble,
                        colors = SwitchDefaults.colors(checkedThumbColor = MidnightBg, checkedTrackColor = RodaYellow),
                        modifier = Modifier.testTag("robot_bubble_switch")
                    )
                }

                // Hard lock banner if needed
                if (isHardLocked) {
                    Spacer(modifier = Modifier.height(8.dp))
                    RobotHardLockBanner(
                        runtime = runtime,
                        onUnlockClick = onUnlockRobot
                    )
                }
            }
        }
    }

    // Captura de prints card
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CardNavy,
        border = BorderStroke(
            width = 1.dp,
            color = if (captureAuthorized) ProfitGreen.copy(alpha = 0.55f) else AlertRed.copy(alpha = 0.65f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = "Captura de prints",
                        tint = if (captureAuthorized) ProfitGreen else AlertRed,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Captura de Prints & Leitor",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Text(
                            text = if (captureAuthorized) {
                                "Sempre ativa em segundo plano · Decisão ADM"
                            } else {
                                "Suspensa remotamente pelo Painel ADM"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (captureAuthorized) ProfitGreen else AlertRed
                        )
                    }
                }
                StatusPill(
                    text = if (captureAuthorized) "ATIVA · ADM" else "BLOQ. ADM",
                    dotColor = if (captureAuthorized) ProfitGreen else AlertRed,
                    containerColor = if (captureAuthorized) ProfitGreenContainer else Color(0x33FF4757),
                    textColor = if (captureAuthorized) ProfitGreen else AlertRed
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Vistas: ${runtime.totalOffersSeenToday}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    text = "Auto-Aceitas: ${runtime.totalAutoAcceptedToday}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = ProfitGreen
                )
                Text(
                    text = "Bloq. Gate: ${runtime.totalBlockedByGatesToday}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (runtime.totalBlockedByGatesToday > 0) AlertAmber else TextMuted
                )
            }
        }
    }
}

@Composable
private fun PlatformsTabContent(
    config: RideEvaluationConfig,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    onTogglePlatformMode: (String, PlatformBotMode) -> Unit,
    onNavigateToPlatforms: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Plataformas ativas",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary
            )
            Text(
                text = "${PlatformCatalog.allSpecs.count { config.isPlatformMonitored(it.id) }} de ${PlatformCatalog.allSpecs.size}",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
        }

        PlatformCatalog.allSpecs.forEach { spec ->
            val monitored = config.isPlatformMonitored(spec.id)
            val mode = PlatformCatalog.effectiveMode(spec, config.platformModeOverrides)
            val isAuto = monitored && mode == PlatformBotMode.AUTO

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (monitored) MidnightBg else MidnightBg.copy(alpha = 0.55f),
                border = BorderStroke(
                    width = if (monitored) 1.dp else 1.dp,
                    color = if (monitored && isAuto) ProfitGreen.copy(alpha = 0.55f) else BorderNavy
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (monitored) when (spec.platform) {
                                RidePlatform.UBER -> Color(0xFF232744)
                                RidePlatform.NINE_NINE -> RodaYellow
                                RidePlatform.INDRIVE -> ProfitGreen
                                RidePlatform.LAMOVE -> Color(0xFF14B8A6)
                                RidePlatform.URBAN66 -> Color(0xFFF97316)
                                RidePlatform.RAPIDOC -> AlertRed
                                RidePlatform.URBANO -> Color(0xFF3B82F6)
                                RidePlatform.WAZE -> Color(0xFF3B82F6)
                                RidePlatform.PARTICULAR -> RodaPurple
                                RidePlatform.OUTRA -> BorderNavy
                            } else BorderNavy,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = when (spec.id) {
                                        "uber" -> "Uber"
                                        "99" -> "99"
                                        "indrive" -> "iD"
                                        "lamove" -> "LM"
                                        "rapidocar" -> "RC"
                                        "urban66" -> "U6"
                                        "urbanonorte" -> "U6"
                                        else -> "UN"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = if (spec.id == "99" || spec.id == "indrive") MidnightBg else TextPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                spec.name,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (monitored) TextPrimary else TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (monitored) {
                                    if (isAuto) "AUTO · aceita sozinho" else "MANUAL · só mostra semáforo"
                                } else {
                                    "Desativada"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (monitored) TextSecondary else TextMuted
                            )
                        }
                    }
                    Switch(
                        checked = monitored,
                        onCheckedChange = { enabled ->
                            // Fase C: a chave liga/desliga o monitoramento de
                            // verdade; AUTO/MANUAL continua no chip ao lado.
                            onUpdateOverlayConfig { it.withPlatformMonitored(spec.id, enabled) }
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = MidnightBg, checkedTrackColor = if (isAuto) ProfitGreen else RodaYellow),
                        modifier = Modifier.testTag("platform_monitored_${spec.id}")
                    )
                    if (monitored) {
                        FilterChip(
                            selected = isAuto,
                            onClick = {
                                val next = if (isAuto) PlatformBotMode.MANUAL else PlatformBotMode.AUTO
                                onTogglePlatformMode(spec.id, next)
                            },
                            label = {
                                Text(
                                    mode.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ProfitGreen,
                                selectedLabelColor = MidnightBg,
                                containerColor = CardNavy,
                                labelColor = TextSecondary
                            ),
                            modifier = Modifier.testTag("platform_mode_${spec.id}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RulesTabContent(
    config: RideEvaluationConfig,
    onNavigateToRules: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Link para tela completa de regras
        OutlinedButton(
            onClick = onNavigateToRules,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("robot_nav_rules"),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, BorderNavy)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Tune, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        "Regras de aceite",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        maxLines = 1
                    )
                    Text(
                        "Corridas curtas (Robô 1) e corridas longas (Robô 2) — nota, valores, embarque e bloqueios moram só lá, na tela Regras de aceite",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(20.dp))
            }
        }

        Text(
            text = "Nesta aba não se muda regra nenhuma: ela só leva para a tela certa. Cada configuração mora em um lugar só.",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun LogTabContent(
    runtime: RobotRuntimeState,
    onNavigateToLog: () -> Unit,
    onClearLog: () -> Unit
) {
    val context = LocalContext.current
    var filter by remember { mutableStateOf(0) }
    val events = runtime.captureEvents
    val filtered = when (filter) {
        1 -> events.filter { it.action == "AUTO_ACEITA" || it.action == "ACEITE_CONFIRMADO" }
        2 -> events.filter {
            !it.action.startsWith("BLOQUEADA") && it.action != "AUTO_ACEITA" && it.action != "ACEITE_CONFIRMADO"
        }
        3 -> events.filter {
            it.action.startsWith("BLOQUEADA") || it.action.startsWith("FALHA") || it.action == "PERDIDA"
        }
        else -> events
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (events.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CardNavy,
                border = BorderStroke(1.dp, BorderNavy),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Filled.List, contentDescription = null, tint = TextMuted, modifier = Modifier.size(48.dp))
                    Text(
                        text = "Nenhuma captura registrada ainda",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Text(
                        text = "? assim que a tela fica antes da primeira oferta do dia. O log fica salvo e continua aqui ao reabrir o app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val labels = listOf(
                    "Todas (${events.size})",
                    "Auto-aceites (${events.count { it.action == "AUTO_ACEITA" }})",
                    "Rejeitadas",
                    "Bloqueadas"
                )
                labels.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = filter == idx,
                        onClick = { filter = idx },
                        label = { Text(label, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = RodaYellow,
                            selectedLabelColor = MidnightBg,
                            containerColor = CardNavy,
                            labelColor = TextSecondary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            RobotLogCard(filtered)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val text = filtered.take(100).joinToString("\n") { ev ->
                            "${SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(ev.timestampMillis))} " +
                                "[${ev.platformName}] ${ev.action}: ${ev.reason}"
                        }
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "RodaNorte ? log do rob?")
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(Intent.createChooser(send, "Compartilhar log"))
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BorderNavy),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Compartilhar", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = RodaYellow, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onClearLog,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BorderNavy),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Limpar log", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = AlertRed, maxLines = 1)
                }
            }

            OutlinedButton(
                onClick = onNavigateToLog,
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BorderNavy)
            ) {
                Text("Ver Log completo", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = RodaYellow)
            }
        }
    }
}

@Composable
private fun TabRowSection(
    tabs: List<String>,
    selectedIndex: Int,
    onTabChange: (Int) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, BorderNavy),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            tabs.forEachIndexed { index, tab ->
                val selected = index == selectedIndex
                val tint = if (selected) RodaYellow else TextMuted

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onTabChange(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                        ),
                        color = tint,
                        maxLines = 1
                    )
                }
            }
        }
    }
}