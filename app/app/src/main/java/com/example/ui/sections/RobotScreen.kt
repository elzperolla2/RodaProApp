package com.example.ui.sections

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.security.DriverProfile
import com.example.data.local.NeighborhoodRuleEntity
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.PlatformBotMode
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RobotConfig
import com.example.domain.rides.RobotProfiles
import com.example.domain.rides.RobotRuntimeController
import com.example.domain.rides.RobotRuntimeState
import com.example.service.SystemPermissionsHelper
import com.example.ui.components.PlatformMonogramTile
import com.example.ui.components.RobotHardLockBanner
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NightNavy
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import androidx.compose.material.icons.filled.Shield
import com.example.ui.components.StatusPill
import com.example.ui.theme.ProfitGreenContainer

/**
 * Central unificada do Robô de Aceitação (4 abas: Robôs | Plataformas | Bairros | Log)
 * + editor direto do robô selecionado, no visual Obsidian-Slate + Ouro + Esmeralda.
 */
@Composable
fun RobotScreen(
    config: RideEvaluationConfig,
    robotRuntimeController: RobotRuntimeController,
    snackbarHostState: SnackbarHostState,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    onToggleFloatingBubble: (Boolean) -> Unit,
    onUnlockRobot: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onNavigateToPlatforms: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onNavigateToRules: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onNavigateToLog: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onClearFeedback: () -> Unit = {},
    onBack: () -> Unit = {},
    onClearRobotLog: () -> Unit = {},
    driver: DriverProfile? = null,
    neighborhoodRules: List<NeighborhoodRuleEntity> = emptyList(),
    onTogglePlatformMode: (String, PlatformBotMode) -> Unit = { _, _ -> },
    onUpsertNeighborhoodRule: (Long, String, NeighborhoodRisk, String) -> Unit = { _, _, _, _ -> },
    onDeleteNeighborhoodRule: (Long) -> Unit = {},
    onOpenPermissions: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var robotTab by rememberSaveable { mutableIntStateOf(0) }
    var editingRobotId by rememberSaveable { mutableStateOf<String?>(null) }
    var missingPermDialog by rememberSaveable { mutableStateOf<String?>(null) }

    var permissionsSnapshot by remember {
        mutableStateOf(SystemPermissionsHelper.checkAll(context))
    }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionsSnapshot = SystemPermissionsHelper.checkAll(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val runtime: RobotRuntimeState by robotRuntimeController.state.collectAsStateWithLifecycle(
        initialValue = RobotRuntimeState(),
        lifecycleOwner = lifecycleOwner
    )

    val captureAuthorized = config.adminScreenCaptureAuthorized

    val robots = remember(config.robots) {
        if (config.robots.isEmpty()) {
            listOf(RobotConfig.shortRidesDefault(), RobotConfig.longRidesDefault())
        } else {
            config.robots
        }
    }

    fun updateSingleRobot(robotId: String, transform: (RobotConfig) -> RobotConfig) {
        onUpdateOverlayConfig { current ->
            val base = if (current.robots.isEmpty()) {
                listOf(RobotConfig.shortRidesDefault(), RobotConfig.longRidesDefault())
            } else {
                current.robots
            }
            current.copy(
                robots = base.map { r -> if (r.id == robotId) transform(r) else r }
            )
        }
    }

    fun addCustomRobot() {
        // Teto de perfis do projeto real (múltiplos robôs): não criar além dele.
        if (robots.size >= RobotProfiles.MAX_PROFILES) return
        val nextNum = robots.size + 1
        val newRobot = RobotConfig(
            id = "robot_custom_${System.currentTimeMillis()}",
            name = "Robô $nextNum — Personalizado",
            enabled = false,
            minPerKmBrl = 2.00,
            minPerHourBrl = 40.0,
            minProfitBrl = 6.0,
            minFareBrl = 10.0,
            maxPickupKm = 3.0,
            maxPickupMinutes = 10
        )
        onUpdateOverlayConfig { current ->
            val base = if (current.robots.isEmpty()) {
                listOf(RobotConfig.shortRidesDefault(), RobotConfig.longRidesDefault())
            } else {
                current.robots
            }
            current.copy(robots = base + newRobot)
        }
        editingRobotId = newRobot.id
    }

    fun deleteCustomRobot(robotId: String) {
        onUpdateOverlayConfig { current ->
            val remaining = current.robots.filterNot { it.id == robotId }
            current.copy(
                robots = if (remaining.isEmpty()) {
                    listOf(RobotConfig.shortRidesDefault(), RobotConfig.longRidesDefault())
                } else {
                    remaining
                }
            )
        }
        editingRobotId = null
    }

    // Sub-tela de edição de UM robô específico (substitui múltiplos modais)
    val editingIndex = editingRobotId?.let { id -> robots.indexOfFirst { it.id == id } } ?: -1
    if (editingIndex >= 0) {
        val targetRobot = robots[editingIndex]
        RobotEditorSubScreen(
            robot = targetRobot,
            robotNumber = editingIndex + 1,
            canDelete = editingIndex >= 2,
            onRobotChange = { transform -> updateSingleRobot(targetRobot.id, transform) },
            onDeleteRobot = { deleteCustomRobot(targetRobot.id) },
            onBack = { editingRobotId = null }
        )
        return
    }

    Scaffold(
        containerColor = MidnightBg
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MidnightBg)
                .testTag("robot_screen")
        ) {
            // Cabeçalho fixo compacto do hub do robô
            Surface(
                color = MidnightBg,
                border = BorderStroke(0.5.dp, BorderNavy.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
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
                    Text(
                        text = "Robô de Aceitação",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (config.autoAcceptEnabled && !runtime.isHardLocked) {
                            ProfitGreen.copy(alpha = 0.14f)
                        } else if (runtime.isHardLocked) {
                            AlertRed.copy(alpha = 0.16f)
                        } else {
                            CardNavy
                        },
                        border = BorderStroke(
                            1.dp,
                            if (config.autoAcceptEnabled && !runtime.isHardLocked) ProfitGreen.copy(alpha = 0.45f)
                            else if (runtime.isHardLocked) AlertRed.copy(alpha = 0.55f)
                            else BorderNavy
                        )
                    ) {
                        Text(
                            text = when {
                                runtime.isHardLocked -> "TRAVADO"
                                config.autoAcceptEnabled -> "ATIVO"
                                else -> "MANUAL"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = when {
                                runtime.isHardLocked -> AlertRed
                                config.autoAcceptEnabled -> ProfitGreen
                                else -> TextMuted
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    IconButton(
                        onClick = onOpenPermissions,
                        modifier = Modifier.testTag("robot_permissions_shortcut")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Permissões do robô",
                            tint = if (permissionsSnapshot.accessibilityEnabled && permissionsSnapshot.overlayGranted) {
                                TextSecondary
                            } else {
                                AlertAmber
                            }
                        )
                    }
                }
            }

            // Estado da captura decidido pelo painel ADM (preservado do projeto real).
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CardNavy,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (captureAuthorized) ProfitGreen.copy(alpha = 0.55f) else AlertRed.copy(alpha = 0.65f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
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
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusPill(
                        text = if (captureAuthorized) "ATIVA · ADM" else "BLOQ. ADM",
                        dotColor = if (captureAuthorized) ProfitGreen else AlertRed,
                        containerColor = if (captureAuthorized) ProfitGreenContainer else Color(0x33FF4757),
                        textColor = if (captureAuthorized) ProfitGreen else AlertRed
                    )
                }
            }

            // Barra segmentada fixa de 4 abas (compacta em 1 linha)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                RobotSegmentedTabBar(
                    selectedIndex = robotTab,
                    onTabSelect = { robotTab = it }
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MidnightBg),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (runtime.isHardLocked) {
                    item {
                        RobotHardLockBanner(
                            runtime = runtime,
                            onUnlockClick = onUnlockRobot
                        )
                    }
                }

                when (robotTab) {
                    0 -> item {
                        RobotProfilesTabContent(
                            driver = driver,
                            config = config,
                            runtime = runtime,
                            robots = robots,
                            permissionsSnapshot = permissionsSnapshot,
                            onToggleMainSwitch = { enabled ->
                                onUpdateOverlayConfig { it.copy(autoAcceptEnabled = enabled) }
                                if (enabled && !permissionsSnapshot.accessibilityEnabled) {
                                    missingPermDialog = "accessibility"
                                }
                            },
                            onToggleBubbleSwitch = { enabled ->
                                if (enabled && !permissionsSnapshot.overlayGranted) {
                                    missingPermDialog = "overlay"
                                } else {
                                    onToggleFloatingBubble(enabled)
                                }
                            },
                            onToggleRobotEnabled = { id, enabled ->
                                updateSingleRobot(id) { it.copy(enabled = enabled) }
                            },
                            onOpenRobotEditor = { id -> editingRobotId = id },
                            onAddCustomRobot = { addCustomRobot() },
                            onOpenPermissions = onOpenPermissions
                        )
                    }

                    1 -> item {
                        RobotPlatformsTabContent(
                            config = config,
                            onUpdateOverlayConfig = onUpdateOverlayConfig,
                            onTogglePlatformMode = onTogglePlatformMode
                        )
                    }

                    2 -> item {
                        RobotNeighborhoodsTabContent(
                            rules = neighborhoodRules,
                            robots = robots,
                            onToggleBlockBad = { block ->
                                onUpdateOverlayConfig { current ->
                                    val base = if (current.robots.isEmpty()) {
                                        listOf(RobotConfig.shortRidesDefault(), RobotConfig.longRidesDefault())
                                    } else {
                                        current.robots
                                    }
                                    val anyEnabled = base.any { it.enabled }
                                    current.copy(
                                        robots = base.mapIndexed { idx, r ->
                                            if ((anyEnabled && r.enabled) || (!anyEnabled && idx == 0)) {
                                                r.copy(blockBadNeighborhood = block)
                                            } else r
                                        }
                                    )
                                }
                            },
                            onToggleBlockUnknown = { block ->
                                onUpdateOverlayConfig { current ->
                                    val base = if (current.robots.isEmpty()) {
                                        listOf(RobotConfig.shortRidesDefault(), RobotConfig.longRidesDefault())
                                    } else {
                                        current.robots
                                    }
                                    val anyEnabled = base.any { it.enabled }
                                    current.copy(
                                        robots = base.mapIndexed { idx, r ->
                                            if ((anyEnabled && r.enabled) || (!anyEnabled && idx == 0)) {
                                                r.copy(blockUnknownNeighborhood = block)
                                            } else r
                                        }
                                    )
                                }
                            },
                            onUpsertNeighborhoodRule = onUpsertNeighborhoodRule,
                            onDeleteNeighborhoodRule = onDeleteNeighborhoodRule
                        )
                    }

                    3 -> item {
                        RobotLogTabContent(
                            runtime = runtime,
                            onClearLog = onClearRobotLog
                        )
                    }
                }
            }
        }
    }

    missingPermDialog?.let { permType ->
        val isAccessibility = permType == "accessibility"
        AlertDialog(
            onDismissRequest = { missingPermDialog = null },
            containerColor = NightNavy,
            title = {
                Text(
                    text = if (isAccessibility) "Falta a acessibilidade" else "Falta permissão de sobreposição",
                    color = TextPrimary
                )
            },
            text = {
                Text(
                    text = if (isAccessibility) {
                        "Sem a acessibilidade ligada o robô não consegue ler ofertas nem tocar em aceitar. Quer ativar agora?"
                    } else {
                        "Para mostrar a bolha flutuante sobre os outros apps, ative a permissão de sobreposição."
                    },
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        missingPermDialog = null
                        if (isAccessibility) {
                            onOpenPermissions()
                        } else {
                            SystemPermissionsHelper.openOverlaySettings(context)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg)
                ) {
                    Text("Ativar agora", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { missingPermDialog = null }) {
                    Text("Depois", color = TextSecondary)
                }
            }
        )
    }
}

private data class RobotTabItem(
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

@Composable
private fun RobotSegmentedTabBar(
    selectedIndex: Int,
    onTabSelect: (Int) -> Unit
) {
    val tabs = remember {
        listOf(
            RobotTabItem("Robôs", Icons.Filled.SmartToy, "robot_tab_robots"),
            RobotTabItem("Plataformas", Icons.Filled.Widgets, "robot_tab_platforms"),
            RobotTabItem("Bairros", Icons.Filled.LocationOn, "robot_tab_neighborhoods"),
            RobotTabItem("Log", Icons.Filled.ReceiptLong, "robot_tab_log")
        )
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, BorderNavy),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            tabs.forEachIndexed { index, tab ->
                val selected = index == selectedIndex
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (selected) RodaYellow else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable { onTabSelect(index) }
                        .testTag(tab.testTag)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                            ),
                            color = if (selected) MidnightBg else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
