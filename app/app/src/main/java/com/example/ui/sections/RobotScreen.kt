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
import androidx.compose.material.icons.filled.Add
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
import com.example.domain.rides.PlatformBotMode
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RobotCaptureEvent
import com.example.domain.rides.RobotConfig
import com.example.domain.rides.RobotProfiles
import com.example.domain.rides.RobotRuntimeState
import com.example.data.local.RidePlatform
import com.example.service.SystemPermissionsHelper
import com.example.ui.components.PlatformMonogramTile
import com.example.ui.components.RobotHardLockBanner
import com.example.ui.components.RodaNorteCard
import com.example.ui.components.StatusPill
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
                        text = "Robô de aceitação",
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
            // Banner fino da trava, logo abaixo do cabeçalho.
            if (runtime.isHardLocked) {
                item {
                    RobotHardLockBanner(
                        runtime = runtime,
                        onUnlockClick = onUnlockRobot
                    )
                }
            }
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
                            onNavigateToPlatforms = onNavigateToPlatforms
                        )
                    }
                }
                1 -> {
                    // Regras
                    item {
                        RulesTabContent(
                            config = config,
                            onUpdateOverlayConfig = onUpdateOverlayConfig,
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
    onToggleBubble: (Boolean) -> Unit
) {
    val captureAuthorized = config.adminScreenCaptureAuthorized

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
                        Column(modifier = Modifier.weight(1f)) {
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
                    Spacer(modifier = Modifier.width(8.dp))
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
                            "Verde = ativo · Vermelho = travado · Arraste até o X para ocultar",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = config.floatingBotBubbleEnabled,
                        onCheckedChange = onToggleBubble,
                        colors = SwitchDefaults.colors(checkedThumbColor = MidnightBg, checkedTrackColor = RodaYellow),
                        modifier = Modifier.testTag("robot_bubble_switch")
                    )
                }

            }
        }

            // Captura de prints card (dentro da mesma Column: gap de 12dp
            // entre os dois cards, igual aos vizinhos da LazyColumn)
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
                        Column(modifier = Modifier.weight(1f)) {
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
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusPill(
                        text = if (captureAuthorized) "ATIVA · ADM" else "BLOQ. ADM",
                        dotColor = if (captureAuthorized) ProfitGreen else AlertRed,
                        containerColor = if (captureAuthorized) ProfitGreenContainer else Color(0x33FF4757),
                        textColor = if (captureAuthorized) ProfitGreen else AlertRed
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                // 3 colunas iguais (rótulo em cima, valor embaixo): antes os
                // três textos numa linha colavam uns nos outros em fonte maior.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CaptureStat(
                        label = "Vistas",
                        value = "${runtime.totalOffersSeenToday}",
                        color = TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    CaptureStat(
                        label = "Auto-Aceitas",
                        value = "${runtime.totalAutoAcceptedToday}",
                        color = ProfitGreen,
                        modifier = Modifier.weight(1f)
                    )
                    CaptureStat(
                        label = "Bloq. Gate",
                        value = "${runtime.totalBlockedByGatesToday}",
                        color = if (runtime.totalBlockedByGatesToday > 0) AlertAmber else TextMuted,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun CaptureStat(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PlatformsTabContent(
    config: RideEvaluationConfig,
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

        // Monitorar e AUTO/MANUAL moram só no grupo 4 de Ajustes; aqui é
        // só o estado atual, sem segundo editor.
        OutlinedButton(
            onClick = onNavigateToPlatforms,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("robot_nav_platforms"),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, BorderNavy)
        ) {
            Icon(Icons.Filled.Tune, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                "Gerenciar plataformas em Ajustes → Robô de aceitação",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(20.dp))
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
                    .testTag("platform_monitored_${spec.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        // Monograma compartilhado único (mesmo mapa/cor
                        // de Corridas e do grupo 4); desativada só apaga.
                        PlatformMonogramTile(
                            platform = spec.platform,
                            size = 32.dp,
                            dimmed = !monitored
                        )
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
                    if (monitored) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isAuto) ProfitGreen else CardNavy,
                            border = BorderStroke(1.dp, if (isAuto) ProfitGreen else BorderNavy),
                            modifier = Modifier.testTag("platform_mode_${spec.id}")
                        ) {
                            Text(
                                text = mode.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (isAuto) MidnightBg else TextSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RulesTabContent(
    config: RideEvaluationConfig,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    onNavigateToRules: () -> Unit
) {
    val robots = config.robots
    var pendingDeleteRobot by remember { mutableStateOf<RobotConfig?>(null) }

    fun addRobotAndOpenEditor() {
        val profile = RobotProfiles.newProfile(robots) ?: return
        RobotEditorFocus.request(profile.id)
        onUpdateOverlayConfig { current ->
            current.copy(robots = RobotProfiles.add(current.robots, profile))
        }
        onNavigateToRules()
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Perfis do robô",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${robots.count { it.enabled }} ligado(s) de ${robots.size}",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
        }
        Text(
            text = "Basta um perfil aprovar (OR) para aceitar. Ligar, " +
                "desligar e excluir dá para fazer aqui; as regras de cada " +
                "perfil moram só no editor oficial em Ajustes → Robô de " +
                "aceitação.",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted
        )

        if (robots.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CardNavy,
                border = BorderStroke(1.dp, BorderNavy),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("robot_profiles_empty")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Nenhum perfil de robô ainda.",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = TextPrimary
                    )
                    Text(
                        "Crie um perfil para o robô avaliar ofertas. Ele " +
                            "nasce desligado, valendo para todas as " +
                            "plataformas e sem limite de viagem.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }
        }

        robots.forEach { robot ->
            RobotProfileRow(
                robot = robot,
                onEnabledChange = { enabled ->
                    onUpdateOverlayConfig { current ->
                        current.copy(
                            robots = RobotProfiles.update(current.robots, robot.id) {
                                it.copy(enabled = enabled)
                            }
                        )
                    }
                },
                onEdit = {
                    RobotEditorFocus.request(robot.id)
                    onNavigateToRules()
                },
                onDelete = { pendingDeleteRobot = robot }
            )
        }

        Button(
            onClick = { addRobotAndOpenEditor() },
            enabled = RobotProfiles.canAdd(robots),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("robot_profile_new"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = RodaYellow,
                contentColor = MidnightBg
            )
        ) {
            Icon(
                Icons.Filled.Add,
                contentDescription = null,
                tint = MidnightBg,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Novo Robô", fontWeight = FontWeight.Bold)
        }
        if (!RobotProfiles.canAdd(robots)) {
            Text(
                text = "Limite de ${RobotProfiles.MAX_PROFILES} perfis " +
                    "atingido. Exclua um perfil para criar outro.",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }

        OutlinedButton(
            onClick = onNavigateToRules,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("robot_nav_rules"),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, BorderNavy)
        ) {
            Icon(
                Icons.Filled.Tune,
                contentDescription = null,
                tint = RodaYellow,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                "Abrir editor de perfis em Ajustes",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = RodaYellow,
                modifier = Modifier.size(20.dp)
            )
        }
    }

    pendingDeleteRobot?.let { robot ->
        RobotProfileDeleteDialog(
            robot = robot,
            onDismiss = { pendingDeleteRobot = null },
            onConfirm = {
                onUpdateOverlayConfig { current ->
                    current.copy(robots = RobotProfiles.remove(current.robots, robot.id))
                }
                pendingDeleteRobot = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        label = { Text(label, maxLines = 1, softWrap = false) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = RodaYellow,
                            selectedLabelColor = MidnightBg,
                            containerColor = CardNavy,
                            labelColor = TextSecondary
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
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
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text("Compartilhar", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = RodaYellow, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onClearLog,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BorderNavy),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text("Limpar log", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = AlertRed, maxLines = 1)
                }
            }

        }

        OutlinedButton(
            onClick = onNavigateToLog,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("robot_nav_log"),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, BorderNavy)
        ) {
            Text(
                "Log completo em Ajustes → Robô de aceitação",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = RodaYellow
            )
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
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onTabChange(index) }
                        .testTag("robot_tab_$index")
                        .padding(horizontal = 2.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                        ),
                        color = tint,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}