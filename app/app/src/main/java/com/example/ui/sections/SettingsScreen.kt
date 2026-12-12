package com.example.ui.sections

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.launch
import com.example.core.update.AppUpdateManager
import com.example.data.local.VehiclePropulsionType
import com.example.core.network.PlatformLogoCache
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.PlatformBotMode
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RobotPlatformFilter
import com.example.domain.rides.SemaphoreGrade
import com.example.service.SystemPermissionsHelper
import com.example.ui.components.RobotHardLockBanner
import com.example.ui.components.RodaFormatters
import com.example.ui.components.RodaNorteCard
import com.example.ui.components.StatusPill
import com.example.ui.components.neighborhoodRiskColor
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: SectionsUiState,
    snackbarHostState: SnackbarHostState,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    onUpsertNeighborhoodRule: (Long, String, NeighborhoodRisk, String) -> Unit,
    onDeleteNeighborhoodRule: (Long) -> Unit,
    onSaveVehicleProfile: (String, String, Double, Double, Double, Double) -> Unit,
    onSaveFullVehicleProfile: (
        String,
        String,
        Double,
        Double,
        Double,
        Double,
        VehiclePropulsionType,
        Double,
        Double,
        Double,
        Double,
        Double,
        Double,
        Double,
        Double,
        Double,
        Int,
        Double,
        Double,
        Double
    ) -> Unit = { m, p, t, r, df, mk, _, _, _, _, _, _, _, _, _, _, _, _, _, _ ->
        onSaveVehicleProfile(m, p, t, r, df, mk)
    },
    onUpdateHttpsUrl: (String) -> Unit,
    onClearFeedback: () -> Unit,
    onNavigateToProfile: () -> Unit = {},
    onNavigateToMural: () -> Unit = {},
    onUnlockRobot: () -> Unit = {},
    onToggleFloatingBubble: (Boolean) -> Unit = {},
    onTogglePlatformMode: (String, PlatformBotMode) -> Unit = { _, _ -> },
    onNavigateBack: () -> Unit = {},
    onUpdateFullGoalConfig: (
        monthlyGoalBrl: Double,
        plannedWorkDays: Int,
        enableCarryover: Boolean,
        targetPerKmBrl: Double,
        targetPerHourBrl: Double
    ) -> Unit = { _, _, _, _, _ -> },
    appUpdateManager: AppUpdateManager,
    onVisibilityChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val config = uiState.overlayRobotConfig

    DisposableEffect(Unit) {
        onVisibilityChanged(true)
        onDispose { onVisibilityChanged(false) }
    }

    var selectedPage by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    var permissionsSnapshot by remember { mutableStateOf(SystemPermissionsHelper.checkAll(context)) }
    var settingsSearch by remember { mutableStateOf("") }

    BackHandler(enabled = selectedPage != null) {
        selectedPage = null
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissionsSnapshot = SystemPermissionsHelper.checkAll(context)
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        permissionsSnapshot = SystemPermissionsHelper.checkAll(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionsSnapshot = SystemPermissionsHelper.checkAll(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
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
    // Duas regras editaveis (Robo 1 curtas / Robo 2 longas): antes so o editor
    // legado de uma regra existia e o Robo 2 nao podia ser ligado nem configurado.
    var robotsDraft by remember(config.robots) {
        val defaults = listOf(com.example.domain.rides.RobotConfig.shortRidesDefault(), com.example.domain.rides.RobotConfig.longRidesDefault())
        mutableStateOf(defaults.mapIndexed { idx, def ->
            config.robots.firstOrNull { it.id == def.id } ?: config.robots.getOrNull(idx) ?: def
        })
    }
    var selectedPlatformId by rememberSaveable {
        mutableStateOf(PlatformCatalog.allSpecs.firstOrNull()?.id.orEmpty())
    }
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

    var newNeighborhoodName by remember { mutableStateOf("") }
    var newNeighborhoodRisk by remember { mutableStateOf(NeighborhoodRisk.RUIM) }
    var newNeighborhoodNote by remember { mutableStateOf("") }

    var robotTab by rememberSaveable { mutableStateOf(0) }
    var neighborhoodTab by rememberSaveable { mutableStateOf(0) }
    var editingNeighborhoodId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(uiState.feedbackMessage) {
        val msg = uiState.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearFeedback()
        }
    }

    if (selectedPage == SettingsPage.VEHICLE) {
        SettingsCostsAndEvaluationPage(
            profile = uiState.vehicleProfile,
            config = config,
            onUpdateOverlayConfig = onUpdateOverlayConfig,
            onSave = onSaveFullVehicleProfile,
            onBack = { selectedPage = null }
        )
        return
    }

    if (selectedPage == SettingsPage.OVERLAY) {
        CardSettingsScreen(
            config = config,
            overlayPermissionGranted = permissionsSnapshot.overlayGranted,
            onUpdateConfig = onUpdateOverlayConfig,
            onBack = { selectedPage = null }
        )
        return
    }

    if (selectedPage == SettingsPage.METAS) {
        SettingsGoalsPage(
            config = config,
            onSave = onUpdateFullGoalConfig,
            onBack = { selectedPage = null }
        )
        return
    }

    val settingsListState = rememberLazyListState()
    LaunchedEffect(selectedPage) {
        settingsListState.scrollToItem(0)
    }

    LazyColumn(
        state = settingsListState,
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsScreenBg)
            .testTag("settings_screen"),
        contentPadding = PaddingValues(
            start = 16.dp,
            top = 8.dp,
            end = 16.dp,
            bottom = if (selectedPage == null) 96.dp else 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            OutlinedTextField(
                value = settingsSearch,
                onValueChange = { settingsSearch = it },
                label = { Text("Buscar configuração...") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_search_field"),
                colors = settingsFieldColors()
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatusQuickCard(
                    title = "Cartão da corrida",
                    subtitle = "${config.overlayStyle.shortLabel} • ${config.overlayOpacityPercent}% • ${config.overlayDurationSeconds}s",
                    chipLabel = "${config.overlayStyle.shortLabel} • ${config.overlayDurationSeconds}s",
                    onClick = { selectedPage = SettingsPage.OVERLAY },
                    modifier = Modifier.weight(1f)
                )
                StatusQuickCard(
                    title = "Robô de Corrida",
                    subtitle = "${uiState.robotRuntime.totalOffersSeenToday} ofertas hoje • ${if (config.autoAcceptEnabled) "Ativo" else "Inativo"}",
                    chipLabel = if (config.autoAcceptEnabled) "Ativo" else "Pausado",
                    onClick = { selectedPage = SettingsPage.ROBOT },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (selectedPage == null) {
            item {
                SettingsHomeHeader(onBack = onNavigateBack)
            }
            item {
                SettingsHomeSections(
                    overlaySubtitle = "${config.overlayStyle.shortLabel} • ${config.overlayOpacityPercent}% • ${config.overlayDurationSeconds}s",
                    neighborhoodCount = uiState.neighborhoodRules.size,
                    vehicleCostPerKm = uiState.vehicleIndicators.costPerKmBrl?.let { cost ->
                        cost + if (config.includeMaintenanceCost) {
                            config.otherVariableCostPerKmBrl
                        } else {
                            0.0
                        }
                    },
                    config = config,
                    permissionsOk = permissionsSnapshot.allCriticalGranted,
                    robotEnabled = uiState.driver?.robotEnabled ?: true,
                    isOnline = uiState.isOnline,
                    subscriptionStatus = uiState.driver?.subscriptionStatus,
                    onSelect = { selectedPage = it }
                )
            }
        } else {
            selectedPage?.let { page ->
                item {
                    SettingsDetailHeader(page = page, onBack = { selectedPage = null })
                }
            }
        }

        when (selectedPage) {
            null -> Unit

            SettingsPage.OVERLAY -> Unit

            SettingsPage.ROBOT -> {
                if (uiState.robotRuntime.isHardLocked) {
                    item {
                        RobotHardLockBanner(
                            runtime = uiState.robotRuntime,
                            onUnlockClick = onUnlockRobot
                        )
                    }
                }

                // Cartão dedicado da Captura de Prints (sempre ativa e controlada pelo Painel ADM)
                item {
                    val runtime = uiState.robotRuntime
                    val captureAuthorized = config.adminScreenCaptureAuthorized
                    RodaNorteCard(
                        modifier = Modifier.testTag("settings_capture_status_card"),
                        borderColor = if (captureAuthorized) ProfitGreen.copy(alpha = 0.55f) else AlertRed.copy(alpha = 0.65f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = "Captura de prints",
                                    tint = if (captureAuthorized) ProfitGreen else AlertRed
                                )
                                Column {
                                    Text(
                                        text = "Captura de Prints & Leitor",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = if (captureAuthorized) {
                                            "Sempre ativa em segundo plano • Decisão ADM"
                                        } else {
                                            "Suspensa remotamente pelo Painel ADM"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (captureAuthorized) ProfitGreen else AlertRed
                                    )
                                }
                            }
                            StatusPill(
                                text = if (captureAuthorized) "ATIVA • ADM" else "BLOQ. ADM",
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

                item {
                    RodaNorteCard(modifier = Modifier.testTag("settings_robot_card")) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.SmartToy, contentDescription = null, tint = RodaYellow)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Robô de Aceite Automático", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        if (config.autoAcceptEnabled) "Ativo para corridas dentro das metas" else "Desativado • Apenas análise visual",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (config.autoAcceptEnabled) ProfitGreen else TextMuted
                                    )
                                }
                            }
                            Switch(
                                checked = config.autoAcceptEnabled,
                                onCheckedChange = { enabled ->
                                    onUpdateOverlayConfig { it.copy(autoAcceptEnabled = enabled) }
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = MidnightBg, checkedTrackColor = ProfitGreen),
                                modifier = Modifier.testTag("settings_robot_switch")
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Bolha flutuante discreta (FloatingBot 48dp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Bolha Flutuante do Robô", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(
                                    "Verde = ativo • Vermelho = travado • Segure 3s para ocultar",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                            Switch(
                                checked = config.floatingBotBubbleEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled && !permissionsSnapshot.overlayGranted) {
                                        SystemPermissionsHelper.openOverlaySettings(context)
                                    } else {
                                        onToggleFloatingBubble(enabled)
                                    }
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = MidnightBg, checkedTrackColor = RodaYellow),
                                modifier = Modifier.testTag("settings_floating_bot_switch")
                            )
                        }

                    }
                }

            // Abas fora do card: cada aba vira um item próprio, sem card
            // gigante aninhado (auditoria 286 -> 287).
            item {
                SettingsTabStrip(
                    tabs = listOf("Plataformas", "Regras", "Log"),
                    selectedIndex = robotTab,
                    onSelect = { robotTab = it },
                    testTagPrefix = "settings_robot_tab"
                )
            }

            if (robotTab == 0) {
                item {
                    RodaNorteCard(modifier = Modifier.testTag("settings_robot_platforms_card")) {
                        Text(
                            "Escolha por app: AUTO (toca e aceita sozinho + Hard-Lock) ou MANUAL (exibe semáforo e detecta aceite).",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            PlatformCatalog.allSpecs.forEach { spec ->
                                val mode = PlatformCatalog.effectiveMode(spec, config.platformModeOverrides)
                                val isAuto = mode == PlatformBotMode.AUTO
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MidnightBg,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isAuto) ProfitGreen.copy(alpha = 0.65f) else BorderNavy
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp)
                                ) {
                                    val logo = remember(spec.packageName) {
                                        PlatformLogoCache.bitmapFor(spec.packageName)
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (logo != null) {
                                            Image(
                                                bitmap = logo.asImageBitmap(),
                                                contentDescription = null,
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                        }
                                        Text(
                                            spec.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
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
                                            modifier = Modifier.testTag("platform_mode_btn_${spec.id}"),
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = ProfitGreen,
                                                selectedLabelColor = MidnightBg,
                                                containerColor = CardNavy,
                                                labelColor = TextSecondary
                                            )
                                        )
                                    }
                                }
                            }
                    }
                }
            }

            if (robotTab == 1) {
                item {
                    RodaNorteCard(modifier = Modifier.testTag("settings_two_robots_card")) {
                        Text(
                            "ROBÔS — 2 REGRAS",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextSecondary
                        )
                        Text(
                            "Cada robô tem seus limites. Se qualquer robô habilitado aprovar a corrida, o aceite automático acontece. Salve no botão abaixo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        robotsDraft.forEachIndexed { idx, robot ->
                            RobotRuleEditor(
                                title = if (idx == 0) "Robô 1 — Corridas curtas" else "Robô 2 — Corridas longas",
                                initial = robot,
                                onRobotChange = { updated ->
                                    robotsDraft = robotsDraft.map { if (it.id == updated.id) updated else it }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (idx == 0) Spacer(modifier = Modifier.height(16.dp))
                        }
                    }
                }
            }

            if (robotTab == 1) {
                item {
                    RodaNorteCard(modifier = Modifier.testTag("settings_robot_rules_card")) {
                        Text(
                            "FILTRO DE ACEITE DO ROBÔ",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextSecondary
                        )
                        Text(
                            "A classificação e as faixas de R$/km ficam em Custos e Avaliação. Aqui o robô pode exigir uma nota mínima e limites próprios, mais rígidos que a central.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                "NOTA MÍNIMA PARA ACEITE",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextSecondary
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    SemaphoreGrade.MEDIA,
                                    SemaphoreGrade.BOA,
                                    SemaphoreGrade.OTIMA,
                                    SemaphoreGrade.EXTRAORDINARIA
                                ).forEach { grade ->
                                    FilterChip(
                                        selected = robotMinGradeDraft == grade,
                                        onClick = { robotMinGradeDraft = grade },
                                        label = { Text(grade.label, maxLines = 1, softWrap = false) },
                                        modifier = Modifier.testTag("robot_min_grade_${grade.name.lowercase()}"),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = RodaYellow,
                                            selectedLabelColor = MidnightBg,
                                            containerColor = CardNavy,
                                            labelColor = TextSecondary
                                        )
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            CostToggleRow(
                                title = "Usar limites próprios do robô",
                                checked = robotUseCustomFiltersDraft,
                                onCheckedChange = { robotUseCustomFiltersDraft = it },
                                modifier = Modifier.testTag("robot_use_custom_filters")
                            )
                            if (robotUseCustomFiltersDraft) {
                                Text(
                                    "Estes limites substituem os da central apenas no aceite automático.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = robotMaxPickupKmDraft,
                                        onValueChange = { robotMaxPickupKmDraft = it },
                                        label = { Text("Embarque máx. (km)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("robot_max_pickup_km"),
                                        colors = settingsFieldColors()
                                    )
                                    OutlinedTextField(
                                        value = robotMaxPickupMinDraft,
                                        onValueChange = { robotMaxPickupMinDraft = it.filter { ch -> ch.isDigit() }.take(2) },
                                        label = { Text("Embarque máx. (min)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("robot_max_pickup_min"),
                                        colors = settingsFieldColors()
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = robotMinPerKmDraft,
                                        onValueChange = { robotMinPerKmDraft = it },
                                        label = { Text("R$/km mínimo") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("robot_min_per_km"),
                                        colors = settingsFieldColors()
                                    )
                                    OutlinedTextField(
                                        value = robotMinPerHourDraft,
                                        onValueChange = { robotMinPerHourDraft = it },
                                        label = { Text("Lucro/h mínimo") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("robot_min_per_hour"),
                                        colors = settingsFieldColors()
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = robotMinProfitDraft,
                                        onValueChange = { robotMinProfitDraft = it },
                                        label = { Text("Lucro mínimo/corrida") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("robot_min_profit"),
                                        colors = settingsFieldColors()
                                    )
                                    OutlinedTextField(
                                        value = robotMinPassengerRatingDraft,
                                        onValueChange = { robotMinPassengerRatingDraft = it },
                                        label = { Text("Nota mín. passageiro") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("robot_min_passenger_rating"),
                                        colors = settingsFieldColors()
                                    )
                                }
                            } else {
                                Text(
                                    "Usando a central: embarque até ${"%.1f".format(config.robotMaxPickupKm).replace('.', ',')} km / ${config.maxPickupMinutes} min • R$ ${"%.2f".format(config.targetPerKmBrl).replace('.', ',')}/km • R$ ${"%.0f".format(config.targetPerHourBrl)}/h • lucro R$ ${"%.2f".format(config.minProfitPerRideBrl).replace('.', ',')}.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                                OutlinedTextField(
                                    value = robotMinPassengerRatingDraft,
                                    onValueChange = { robotMinPassengerRatingDraft = it },
                                    label = { Text("Nota mínima do passageiro") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("robot_min_passenger_rating"),
                                    colors = settingsFieldColors()
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            CostToggleRow(
                                title = "Bloquear bairros RUIM",
                                checked = blockBadNeighborhoodDraft,
                                onCheckedChange = { blockBadNeighborhoodDraft = it },
                                modifier = Modifier.testTag("settings_block_bad_neighborhood")
                            )
                            CostToggleRow(
                                title = "Bloquear bairro não mapeado",
                                checked = blockUnknownNeighborhoodDraft,
                                onCheckedChange = { blockUnknownNeighborhoodDraft = it },
                                modifier = Modifier.testTag("robot_block_unknown")
                            )
                            CostToggleRow(
                                title = "Exigir distância e tempo completos",
                                checked = requireCompleteDataDraft,
                                onCheckedChange = { requireCompleteDataDraft = it },
                                modifier = Modifier.testTag("robot_require_complete_data")
                            )
                    }
                }
            }

            // Regras por plataforma em card próprio (auditoria 286 -> 287).
            if (robotTab == 1) {
                item {
                    RodaNorteCard(modifier = Modifier.testTag("settings_robot_platform_rules_card")) {
                        Text(
                            "REGRAS POR PLATAFORMA",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PlatformCatalog.allSpecs.forEach { spec ->
                                    FilterChip(
                                        selected = selectedPlatformId == spec.id,
                                        onClick = { selectedPlatformId = spec.id },
                                        label = { Text(spec.name, maxLines = 1, softWrap = false) },
                                        modifier = Modifier.testTag("robot_platform_${spec.id}"),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = RodaYellow,
                                            selectedLabelColor = MidnightBg,
                                            containerColor = CardNavy,
                                            labelColor = TextSecondary
                                        )
                                    )
                                }
                            }
                            val selectedPlatformName = PlatformCatalog.allSpecs
                                .firstOrNull { it.id == selectedPlatformId }?.name
                                ?: selectedPlatformId
                            CostToggleRow(
                                title = "Regra própria para $selectedPlatformName",
                                checked = platformFilterEnabled,
                                onCheckedChange = { platformFilterEnabled = it },
                                modifier = Modifier.testTag("robot_platform_filter_enabled")
                            )
                            if (platformFilterEnabled) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = platformMaxKmDraft,
                                        onValueChange = { platformMaxKmDraft = it },
                                        label = { Text("Embarque máx. (km)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("robot_platform_max_km"),
                                        colors = settingsFieldColors()
                                    )
                                    OutlinedTextField(
                                        value = platformMinPerKmDraft,
                                        onValueChange = { platformMinPerKmDraft = it },
                                        label = { Text("R$/km mínimo") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("robot_platform_min_per_km"),
                                        colors = settingsFieldColors()
                                    )
                                }
                                OutlinedTextField(
                                    value = platformMinProfitDraft,
                                    onValueChange = { platformMinProfitDraft = it },
                                    label = { Text("Lucro mínimo/corrida (R$)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("robot_platform_min_profit"),
                                    colors = settingsFieldColors()
                                )
                                Text(
                                    "Nota mínima desta plataforma",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        SemaphoreGrade.BOA,
                                        SemaphoreGrade.OTIMA,
                                        SemaphoreGrade.EXTRAORDINARIA
                                    ).forEach { grade ->
                                        FilterChip(
                                            selected = platformMinGradeDraft == grade,
                                            onClick = { platformMinGradeDraft = grade },
                                            label = { Text(grade.label, maxLines = 1, softWrap = false) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = RodaYellow,
                                                selectedLabelColor = MidnightBg,
                                                containerColor = CardNavy,
                                                labelColor = TextSecondary
                                            )
                                        )
                                    }
                                }
                            }
                    }
                }
            }

            // Salvar único: grava filtro central + regra da plataforma na
            // mesma chamada de antes — agora como item próprio, fora do card.
            if (robotTab == 1) {
                item {
                    Button(
                        onClick = {
                                    onUpdateOverlayConfig { curr ->
                                        curr.copy(
                                            robots = robotsDraft,
                                            robotBlockBadNeighborhood = blockBadNeighborhoodDraft,
                                            robotBlockUnknownNeighborhood = blockUnknownNeighborhoodDraft,
                                            robotRequireCompleteOfferData = requireCompleteDataDraft,
                                            robotMinAcceptGrade = robotMinGradeDraft,
                                            robotUseCustomFilters = robotUseCustomFiltersDraft,
                                            robotMinPassengerRating = robotMinPassengerRatingDraft.replace(',', '.').toDoubleOrNull() ?: curr.robotMinPassengerRating,
                                            robotAcceptMaxPickupKm = robotMaxPickupKmDraft.replace(',', '.').toDoubleOrNull() ?: curr.robotAcceptMaxPickupKm,
                                            robotAcceptMaxPickupMinutes = robotMaxPickupMinDraft.toIntOrNull() ?: curr.robotAcceptMaxPickupMinutes,
                                            robotAcceptMinPerKmBrl = robotMinPerKmDraft.replace(',', '.').toDoubleOrNull() ?: curr.robotAcceptMinPerKmBrl,
                                            robotAcceptMinPerHourBrl = robotMinPerHourDraft.replace(',', '.').toDoubleOrNull() ?: curr.robotAcceptMinPerHourBrl,
                                            robotAcceptMinProfitBrl = robotMinProfitDraft.replace(',', '.').toDoubleOrNull() ?: curr.robotAcceptMinProfitBrl,
                                            platformRobotFilters = curr.platformRobotFilters + (
                                                selectedPlatformId to RobotPlatformFilter(
                                                    enabled = platformFilterEnabled,
                                                    maxPickupKm = platformMaxKmDraft.replace(',', '.').toDoubleOrNull()
                                                        ?: curr.robotAcceptMaxPickupKm,
                                                    maxPickupMinutes = curr.robotAcceptMaxPickupMinutes,
                                                    minPerKmBrl = platformMinPerKmDraft.replace(',', '.').toDoubleOrNull()
                                                        ?: curr.robotAcceptMinPerKmBrl,
                                                    minProfitBrl = platformMinProfitDraft.replace(',', '.').toDoubleOrNull()
                                                        ?: curr.robotAcceptMinProfitBrl,
                                                    minGrade = platformMinGradeDraft
                                                )
                                            )
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_save_robot_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RodaYellow,
                                    contentColor = MidnightBg
                                )
                            ) {
                                Text(
                                    "Salvar Configurações",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                }
            }

            if (robotTab == 2) {
                item {
                    RodaNorteCard(modifier = Modifier.testTag("settings_robot_log_card")) {
                        val runtime = uiState.robotRuntime
                        if (runtime.captureEvents.isEmpty()) {
                                Text(
                                    text = "Nenhuma captura registrada ainda. A leitura automática funciona sempre que autorizada pelo ADM.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    runtime.captureEvents.take(10).forEach { ev ->
                                        val evColor = when (ev.action) {
                                            "AUTO_ACEITA" -> ProfitGreen
                                            "BLOQUEADA_GATE", "BLOQUEADA_HARDLOCK", "BLOQUEADA_ADMIN" -> AlertRed
                                            else -> RodaYellow
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MidnightBg,
                                            border = BorderStroke(1.dp, evColor.copy(alpha = 0.4f))
                                        ) {
                                            Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = "${ev.platformName} • ${ev.action}",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = evColor
                                                    )
                                                    Text(
                                                        text = RodaFormatters.timeOnly(ev.timestampMillis),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = TextMuted
                                                    )
                                                }
                                                if (ev.fareBrl > 0.0 || ev.totalKm > 0.0) {
                                                    val durLabel = RodaFormatters.durationMinutes(ev.durationMinutes, ev.etaEstimated)
                                                    Text(
                                                        text = "${RodaFormatters.brl(ev.fareBrl)} • ${RodaFormatters.km(ev.totalKm)} • $durLabel",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = TextPrimary
                                                    )
                                                }
                                                if (ev.reason.isNotBlank()) {
                                                    Text(
                                                        text = ev.reason,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = TextSecondary,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SettingsPage.NEIGHBORHOODS -> {
                item {
                    RodaNorteCard(modifier = Modifier.testTag("settings_neighborhoods_card")) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.LocationCity, contentDescription = null, tint = ProfitGreen)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text("Áreas & Bairros", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        "${uiState.neighborhoodRules.size} bairro(s) mapeado(s)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))

                        SettingsTabStrip(
                            tabs = listOf("Mapeados", "Novo bairro"),
                            selectedIndex = neighborhoodTab,
                            onSelect = { neighborhoodTab = it },
                            testTagPrefix = "settings_neighborhood_tab"
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        if (neighborhoodTab == 1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (editingNeighborhoodId != null) {
                                        "Classificar bairro"
                                    } else {
                                        "Cadastrar novo bairro"
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (editingNeighborhoodId != null) {
                                    TextButton(
                                        onClick = {
                                            editingNeighborhoodId = null
                                            newNeighborhoodName = ""
                                            newNeighborhoodNote = ""
                                            newNeighborhoodRisk = NeighborhoodRisk.RUIM
                                        }
                                    ) {
                                        Text("Cancelar", color = TextMuted)
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = newNeighborhoodName,
                                onValueChange = { newNeighborhoodName = it },
                                label = { Text("Nome do bairro (ex: Nova Brasília)", maxLines = 1) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("settings_neighborhood_name_input"),
                                colors = settingsFieldColors()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(NeighborhoodRisk.BOM, NeighborhoodRisk.MEDIO, NeighborhoodRisk.RUIM).forEach { risk ->
                                    val riskColor = neighborhoodRiskColor(risk)
                                    FilterChip(
                                        selected = newNeighborhoodRisk == risk,
                                        onClick = { newNeighborhoodRisk = risk },
                                        label = { Text(risk.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = riskColor,
                                            selectedLabelColor = MidnightBg,
                                            containerColor = MidnightBg,
                                            labelColor = TextSecondary
                                        )
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = newNeighborhoodNote,
                                onValueChange = { newNeighborhoodNote = it },
                                label = { Text("Motivo / observação (opcional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = settingsFieldColors()
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    if (newNeighborhoodName.isNotBlank()) {
                                        onUpsertNeighborhoodRule(
                                            editingNeighborhoodId ?: 0L,
                                            newNeighborhoodName,
                                            newNeighborhoodRisk,
                                            newNeighborhoodNote
                                        )
                                        newNeighborhoodName = ""
                                        newNeighborhoodNote = ""
                                        editingNeighborhoodId = null
                                        neighborhoodTab = 0
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_add_neighborhood_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg)
                            ) {
                                Icon(Icons.Filled.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (editingNeighborhoodId != null) "Salvar bairro" else "Adicionar Bairro",
                                    maxLines = 1
                                )
                            }
                        } else {
                            Text(
                                text = "Bairros lidos nos cards entram aqui automaticamente. Toque em um bairro para classificar como Bom, Médio ou Ruim.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                            if (uiState.neighborhoodRules.isEmpty()) {
                                Text(
                                    text = "Nenhum bairro mapeado ainda. Use a aba Novo bairro para cadastrar.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                            }
                            uiState.neighborhoodRules.forEach { rule ->
                                val risk = runCatching { NeighborhoodRisk.valueOf(rule.riskLevel) }
                                    .getOrDefault(NeighborhoodRisk.DESCONHECIDO)
                                val isUnknown = risk == NeighborhoodRisk.DESCONHECIDO
                                val rColor = neighborhoodRiskColor(risk)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MidnightBg,
                                    border = BorderStroke(1.dp, rColor.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            editingNeighborhoodId = rule.id
                                            newNeighborhoodName = rule.name
                                            newNeighborhoodRisk = if (isUnknown) NeighborhoodRisk.MEDIO else risk
                                            newNeighborhoodNote = rule.notes
                                            neighborhoodTab = 1
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                rule.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = when {
                                                    isUnknown -> "Não classificado • toque para definir"
                                                    rule.notes.isNotBlank() -> "${risk.label} • ${rule.notes}"
                                                    else -> risk.label
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isUnknown) AlertAmber else rColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                editingNeighborhoodId = rule.id
                                                newNeighborhoodName = rule.name
                                                newNeighborhoodRisk = if (isUnknown) NeighborhoodRisk.MEDIO else risk
                                                newNeighborhoodNote = rule.notes
                                                neighborhoodTab = 1
                                            },
                                            modifier = Modifier.testTag("settings_edit_neighborhood_${rule.id}")
                                        ) {
                                            Icon(
                                                Icons.Filled.Edit,
                                                contentDescription = "Classificar bairro",
                                                tint = RodaYellow
                                            )
                                        }
                                        IconButton(onClick = { onDeleteNeighborhoodRule(rule.id) }) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Remover bairro", tint = AlertRed)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SettingsPage.VEHICLE -> Unit

            SettingsPage.METAS -> Unit

            SettingsPage.PERMISSIONS -> {
                item {
                    RodaNorteCard(modifier = Modifier.testTag("settings_permissions_card")) {
                        val grantedCount = listOf(
                            permissionsSnapshot.locationGranted,
                            permissionsSnapshot.overlayGranted,
                            permissionsSnapshot.backgroundNotificationsGranted,
                            permissionsSnapshot.batteryOptimizationIgnored,
                            permissionsSnapshot.accessibilityEnabled
                        ).count { it }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = if (permissionsSnapshot.allCriticalGranted) ProfitGreen else RodaYellow
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    "Permissões do Semáforo & Robô",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                                Text(
                                    "$grantedCount de 5 ativas • ${if (permissionsSnapshot.allCriticalGranted) "Pronto" else "Toque em Ativar" }",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        PermissionStatusRow(
                                label = "Localização GPS (km automático)",
                                granted = permissionsSnapshot.locationGranted,
                                actionLabel = "Permitir",
                                onAction = {
                                    locationLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                }
                            )
                            CostToggleRow(
                                title = "Gravar distância por GPS",
                                checked = config.useGpsJourneyTracking,
                                onCheckedChange = { checked ->
                                    onUpdateOverlayConfig { it.copy(useGpsJourneyTracking = checked) }
                                }
                            )
                            PermissionStatusRow(
                                label = "Overlay (sobrepor outros apps)",
                                granted = permissionsSnapshot.overlayGranted,
                                actionLabel = "Ativar",
                                onAction = { SystemPermissionsHelper.openOverlaySettings(context) }
                            )
                            PermissionStatusRow(
                                label = "Background / Notificações",
                                granted = permissionsSnapshot.backgroundNotificationsGranted,
                                actionLabel = "Ativar",
                                onAction = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        SystemPermissionsHelper.openNotificationSettings(context)
                                    }
                                }
                            )
                            PermissionStatusRow(
                                label = "Bateria (Otimização desativada)",
                                granted = permissionsSnapshot.batteryOptimizationIgnored,
                                actionLabel = "Liberar",
                                onAction = { SystemPermissionsHelper.openBatteryOptimizationSettings(context) }
                            )
                            PermissionStatusRow(
                                label = "Acessibilidade (leitura & aceite)",
                                granted = permissionsSnapshot.accessibilityEnabled,
                                actionLabel = "Configurar",
                                onAction = { SystemPermissionsHelper.openAccessibilitySettings(context) }
                            )
                    }
                }
            }

            SettingsPage.LICENSE -> {
                if (uiState.driver?.subscriptionStatus != null) {                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = ProfitGreenContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, ProfitGreen.copy(alpha = 0.65f))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = ProfitGreen)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text("Assinatura Ativa", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = ProfitGreen)
                                        Text(
                                            "Acesso completo ao RodaNorte Pro (${uiState.driver.subscriptionPlan ?: "Ativo"})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                                Surface(shape = RoundedCornerShape(50), color = ProfitGreen) {
                                    Text(
                                        "ATIVO",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = MidnightBg,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Acessos rápidos de Conta & Mural (desafoga a barra inferior)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onNavigateToProfile,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("settings_open_profile_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, RodaPurpleBorder)
                        ) {
                            Icon(Icons.Filled.Person, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Meu Perfil", color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onNavigateToMural,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("settings_open_mural_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, RodaPurpleBorder)
                        ) {
                            Icon(Icons.Filled.Campaign, contentDescription = null, tint = RodaPurple, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Mural & Avisos", color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            SettingsPage.UPDATES -> {
                item {
                    // Antes embutido no fim de "Licença & Conexão": agora tem
                    // página própria, sem misturar assinatura com instalador.
                    AppUpdateSettingsCard(manager = appUpdateManager)
                }
            }
        }
    }
}

@Composable
private fun PermissionStatusRow(
    label: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                contentDescription = null,
                tint = if (granted) ProfitGreen else AlertAmber,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "$label: ${if (granted) "OK" else "Pendente"}",
                style = MaterialTheme.typography.bodySmall,
                color = if (granted) TextPrimary else TextSecondary
            )
        }
        if (!granted) {
            TextButton(onClick = onAction) {
                Text(actionLabel, color = RodaYellow, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** Card rápido de status na tela inicial de configurações (estilo imagem de referência). */
@Composable
private fun StatusQuickCard(
    title: String,
    subtitle: String,
    chipLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(96.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, BorderNavy)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(modifier = Modifier.width(2.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                modifier = Modifier
                    .padding(start = 8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ProfitGreen.copy(alpha = 0.15f)),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, ProfitGreen.copy(alpha = 0.5f))
            ) {
                Text(
                    text = chipLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = ProfitGreen,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun settingsFieldColors() = com.example.ui.theme.rodaFieldColors()
