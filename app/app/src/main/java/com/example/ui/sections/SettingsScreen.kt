package com.example.ui.sections

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.update.AppUpdateManager
import com.example.core.update.AppUpdateStatus
import com.example.ui.components.RodaNorteCard
import com.example.core.network.GeoPoint
import com.example.data.local.MapZoneEntity
import com.example.data.local.VehicleProfileEntity
import com.example.data.local.VehiclePropulsionType
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.PlatformBotMode
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.RideEvaluationConfig
import com.example.service.SystemPermissionsHelper
import com.example.service.SystemPermissionsSnapshot
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

/**
 * Casca de Ajustes (Fases D+E): tela inicial com exatamente 7 grupos,
 * cabeçalho padronizado por grupo com "✓ Salvo", voltar do Android
 * fechando o grupo para a inicial e barra inferior sempre visível
 * (nada aqui esconde a barra). Máximo de 2 níveis, sem abas dentro de
 * grupo e sem botão Salvar: tudo é autosave.
 *
 * Parâmetros novos para a navegação ligar (parte 3), todos com padrão
 * seguro para a navegação atual continuar compilando e funcionando:
 * - [savedTick]: `AppSectionsViewModel.savedTick` coletado; cada valor
 *   novo mostra "✓ Salvo" por ~2s no cabeçalho do grupo.
 * - [onUpdatePlannedWorkDays]: `AppSectionsViewModel::updatePlannedWorkDays`
 *   (fonte única DataStore + espelho Room). Sem ele, grava só a config.
 * - [onUpdateVehicleProfilePartial]:
 *   `AppSectionsViewModel::updateVehicleProfilePartial`. Sem ele, cai no
 *   salvamento completo antigo a partir do perfil atual transformado.
 * - [onNavigateToMaintenance]: abre a tela de Manutenção (atalho do grupo 1).
 * - [onNavigateToGroup]: atalho externo entre grupos; sem ele, a troca de
 *   grupo é resolvida internamente (comportamento atual).
 * - [onSignOut]: `AppSectionsViewModel::signOut` (grupo 7). Sem ele, cai
 *   no atalho antigo do Perfil, onde sair continua possível.
 * - [initialGroup]: grupo aberto na entrada (atalho/deep link); nulo abre
 *   a tela inicial. Trocar o parâmetro para um grupo abre esse grupo.
 * - [lastSyncAtMillis]: última sincronização real, se a navegação tiver;
 *   sem ele o grupo 7 mostra "—".
 */
@Composable
fun SettingsScreen(
    uiState: SectionsUiState,
    snackbarHostState: SnackbarHostState,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    @Suppress("UNUSED_PARAMETER") onUpsertNeighborhoodRule: (Long, String, NeighborhoodRisk, String) -> Unit = { _, _, _, _ -> },
    @Suppress("UNUSED_PARAMETER") onDeleteNeighborhoodRule: (Long) -> Unit = {},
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
    onUpdateHttpsUrl: (String) -> Unit = {},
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
    // Depreciado: a barra inferior não é mais escondida em Ajustes;
    // parâmetro mantido (sem uso) só para a navegação atual compilar.
    @Suppress("UNUSED_PARAMETER")
    onVisibilityChanged: (Boolean) -> Unit = {},
    savedTick: Long? = null,
    onUpdatePlannedWorkDays: ((Int) -> Unit)? = null,
    onUpdateVehicleProfilePartial: (((VehicleProfileEntity) -> VehicleProfileEntity) -> Unit)? = null,
    onNavigateToMaintenance: () -> Unit = {},
    onNavigateToGroup: ((SettingsGroup) -> Unit)? = null,
    onSignOut: (() -> Unit)? = null,
    initialGroup: SettingsGroup? = null,
    lastSyncAtMillis: Long? = null,
    onUpsertMapZone: (MapZoneEntity) -> Unit = {},
    onToggleMapZoneEnabled: (Long, Boolean) -> Unit = { _, _ -> },
    onDeleteMapZone: (Long) -> Unit = {},
    onSearchMapPlaces: suspend (Context, String) -> List<GeoPoint> = { _, _ -> emptyList() }
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val config = uiState.overlayRobotConfig
    val updateStatus by appUpdateManager.updateStatus.collectAsStateWithLifecycle()
    val availableUpdate = (updateStatus as? AppUpdateStatus.Available)?.info
    // Entrar em Ajustes recheca o OTA (com trava de 30 s no manager), para a
    // versão nova aparecer aqui sem depender só da notificação.
    LaunchedEffect(Unit) {
        runCatching { appUpdateManager.checkForUpdate() }
    }

    var selectedGroup by rememberSaveable { mutableStateOf(initialGroup) }
    var showMapZoneEditor by rememberSaveable { mutableStateOf(false) }
    var editingMapZoneId by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(initialGroup) {
        selectedGroup = initialGroup
    }

    fun openGroup(group: SettingsGroup) {
        selectedGroup = group
        onNavigateToGroup?.invoke(group)
    }

    var permissionsSnapshot by remember {
        mutableStateOf(SystemPermissionsHelper.checkAll(context))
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

    // "✓ Salvo" por ~2s a cada gravação concluída.
    var showSaved by remember { mutableStateOf(false) }
    LaunchedEffect(savedTick) {
        if (savedTick != null) {
            showSaved = true
            delay(2000)
            showSaved = false
        }
    }

    LaunchedEffect(uiState.feedbackMessage) {
        val msg = uiState.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearFeedback()
        }
    }

    BackHandler(enabled = selectedGroup != null) {
        selectedGroup = null
    }

    // Callbacks efetivos com fallback seguro até a parte 3 ligar os novos.
    val effectiveUpdatePlannedWorkDays: (Int) -> Unit = onUpdatePlannedWorkDays
        ?: { days ->
            val clamped = days.coerceIn(1, 31)
            onUpdateOverlayConfig { current ->
                current.copy(
                    plannedWorkDaysPerMonth = clamped,
                    dailyGoalBrl = current.monthlyGoalBrl / clamped.toDouble()
                )
            }
        }
    val effectiveUpdateVehiclePartial: ((VehicleProfileEntity) -> VehicleProfileEntity) -> Unit =
        onUpdateVehicleProfilePartial ?: { transform ->
            val current = uiState.vehicleProfile ?: VehicleProfileEntity(
                driverId = uiState.driver?.id.orEmpty(),
                workDaysPerMonth = config.plannedWorkDaysPerMonth
            )
            val next = transform(current)
            onSaveFullVehicleProfile(
                next.vehicleModel,
                next.plate,
                next.tankCapacityLiters,
                next.referenceConsumptionKmPerL,
                next.dailyFixedCostBrl,
                next.maintenanceCostPerKmBrl,
                vehiclePropulsionOf(next),
                next.currentOdometerKm,
                next.batteryCapacityKwh,
                next.referenceEfficiencyKmPerKwh,
                next.tireCostPerKmBrl,
                next.depreciationPerKmBrl,
                next.fuelPricePerLiterBrl,
                next.financingMonthlyBrl,
                next.insuranceYearlyBrl,
                next.ipvaYearlyBrl,
                config.plannedWorkDaysPerMonth,
                next.maintenanceMonthlyBrl,
                next.tiresYearlyBrl,
                next.monthlyKm
            )
        }
    val effectiveSignOut: () -> Unit = onSignOut ?: onNavigateToProfile

    if (showMapZoneEditor) {
        MapZoneEditorScreen(
            zones = uiState.mapZones,
            driver = uiState.driver,
            initialEditingZoneId = editingMapZoneId,
            onUpsertZone = onUpsertMapZone,
            onDeleteZone = onDeleteMapZone,
            onSearchPlaces = onSearchMapPlaces,
            onBack = {
                showMapZoneEditor = false
                editingMapZoneId = null
            }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsScreenBg)
            .testTag("settings_screen")
    ) {
        AnimatedContent(
            targetState = selectedGroup,
            transitionSpec = {
                val forward = targetState != null
                (fadeIn(tween(220)) + slideInHorizontally(tween(240)) { if (forward) it / 8 else -it / 8 }) togetherWith
                    (fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { if (forward) -it / 8 else it / 8 })
            },
            label = "settings_group_transition"
        ) { group ->
        Column(modifier = Modifier.fillMaxSize()) {
        if (group == null) {
            SettingsHomeHeader(onBack = onNavigateBack)
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxHeight()
                        .widthIn(max = 640.dp)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        top = 10.dp,
                        end = 16.dp,
                        bottom = SettingsBottomPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        val monitoredCount = PlatformCatalog.allSpecs.count { config.isPlatformMonitored(it.id) }
                        val robotLabel = if (config.autoAcceptEnabled) "Robô ativo" else "Modo manual"
                        val enabledZonesCount = uiState.mapZones.count { it.enabled }
                        SettingsHeroBanner(
                            driverName = uiState.driver?.fullName.orEmpty().ifBlank { "RodaNorte Cockpit" },
                            activeCountLabel = "$robotLabel • $monitoredCount plataformas • $enabledZonesCount zonas no mapa"
                        )
                    }
                    if (availableUpdate != null) {
                        item {
                            RodaNorteCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { openGroup(SettingsGroup.ACCOUNT) }
                                    .testTag("settings_update_banner")
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.SystemUpdate,
                                        contentDescription = null,
                                        tint = RodaYellow
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "Atualização " +
                                                availableUpdate.versionName
                                                    .ifBlank { availableUpdate.version.toString() } +
                                                " disponível",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = "Toque para atualizar em Minha conta e aplicativo",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item {
                        SettingsGroupList(
                            rows = settingsHomeRows(
                                uiState = uiState,
                                permissionsSnapshot = permissionsSnapshot,
                                availableUpdateVersion = availableUpdate?.versionName
                                    ?.ifBlank { availableUpdate.version.toString() }
                                    ?: availableUpdate?.version?.toString()
                            ),
                            onSelect = { openGroup(it) }
                        )
                    }
                }
            }
        } else {
            SettingsGroupHeader(
                title = group.title,
                showSaved = showSaved,
                onBack = { selectedGroup = null }
            )
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                ) {
                    when (group) {
                        SettingsGroup.CAR -> SettingsCostsAndEvaluationPage(
                            mode = CostsEvaluationMode.CAR,
                            profile = uiState.vehicleProfile,
                            config = config,
                            onUpdateOverlayConfig = onUpdateOverlayConfig,
                            onUpdateVehicleProfilePartial = effectiveUpdateVehiclePartial,
                            onUpdatePlannedWorkDays = effectiveUpdatePlannedWorkDays,
                            onNavigateToGroup = { openGroup(it) },
                            onNavigateToMaintenance = onNavigateToMaintenance
                        )
                        SettingsGroup.EVALUATION -> SettingsCostsAndEvaluationPage(
                            mode = CostsEvaluationMode.EVALUATION,
                            profile = uiState.vehicleProfile,
                            config = config,
                            onUpdateOverlayConfig = onUpdateOverlayConfig,
                            onUpdateVehicleProfilePartial = effectiveUpdateVehiclePartial,
                            onUpdatePlannedWorkDays = effectiveUpdatePlannedWorkDays,
                            onNavigateToGroup = { openGroup(it) },
                            onNavigateToMaintenance = onNavigateToMaintenance
                        )
                        SettingsGroup.GOALS -> SettingsGoalsPage(
                            config = config,
                            monthlyAnalytics = uiState.monthlyAnalytics,
                            onUpdateOverlayConfig = onUpdateOverlayConfig,
                            onUpdatePlannedWorkDays = effectiveUpdatePlannedWorkDays
                        )
                        SettingsGroup.ROBOT -> SettingsRobotGroupPage(
                            uiState = uiState,
                            permissionsSnapshot = permissionsSnapshot,
                            onUpdateOverlayConfig = onUpdateOverlayConfig,
                            onToggleFloatingBubble = onToggleFloatingBubble,
                            onTogglePlatformMode = onTogglePlatformMode,
                            onUnlockRobot = onUnlockRobot,
                            onNavigateToGroup = { openGroup(it) },
                            onOpenMapZones = { zoneId ->
                                editingMapZoneId = zoneId
                                showMapZoneEditor = true
                            },
                            onToggleMapZoneEnabled = onToggleMapZoneEnabled,
                            onDeleteMapZone = onDeleteMapZone
                        )
                        SettingsGroup.CARD -> CardSettingsScreen(
                            config = config,
                            overlayPermissionGranted = permissionsSnapshot.overlayGranted,
                            onUpdateConfig = onUpdateOverlayConfig,
                            onNavigateToPermissions = {
                                openGroup(SettingsGroup.PERMISSIONS)
                            }
                        )
                        SettingsGroup.PERMISSIONS -> SettingsPermissionsGroup(
                            config = config,
                            permissionsSnapshot = permissionsSnapshot,
                            onUpdateOverlayConfig = onUpdateOverlayConfig,
                            onRequestLocation = {
                                locationLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            onRequestNotifications = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationLauncher.launch(
                                        Manifest.permission.POST_NOTIFICATIONS
                                    )
                                } else {
                                    SystemPermissionsHelper
                                        .openNotificationSettings(context)
                                }
                            },
                            onOpenOverlaySettings = {
                                SystemPermissionsHelper.openOverlaySettings(context)
                            },
                            onOpenBatterySettings = {
                                SystemPermissionsHelper
                                    .openBatteryOptimizationSettings(context)
                            },
                            onOpenAccessibilitySettings = {
                                SystemPermissionsHelper
                                    .openAccessibilitySettings(context)
                            }
                        )
                        SettingsGroup.ACCOUNT -> ProfileScreen(
                            uiState = uiState,
                            onNavigateToSettings = { selectedGroup = null },
                            onSignOut = effectiveSignOut,
                            onNavigateToMural = onNavigateToMural,
                            embedded = true,
                            appUpdateManager = appUpdateManager,
                            lastSyncAtMillis = lastSyncAtMillis,
                            onNavigateToGroup = { openGroup(it) }
                        )
                    }
                }
            }
        }
        }
        }
    }
}

/** Subtítulos dinâmicos e selos da tela inicial, com valores reais. */
private fun settingsHomeRows(
    uiState: SectionsUiState,
    permissionsSnapshot: SystemPermissionsSnapshot,
    availableUpdateVersion: String? = null
): List<SettingsGroupRowData> {
    val config = uiState.overlayRobotConfig
    val profile = uiState.vehicleProfile
    val costSummary = savedVehicleCostSummary(profile, config)
    val carSubtitle = if (!costSummary.calculable) {
        "Informe preço e consumo do carro"
    } else {
        buildString {
            append("Custo ${settingsMoney(costSummary.totalPerKm)}/km")
            val model = profile?.vehicleModel?.takeIf { it.isNotBlank() }
            val plate = profile?.plate?.takeIf { it.isNotBlank() }
            if (model != null || plate != null) {
                append(" • ")
                append(listOfNotNull(model, plate).joinToString(" "))
            }
        }
    }
    val dailyGoal = config.dailyGoalBrl.takeIf { it > 0.0 }
        ?: (config.monthlyGoalBrl /
            config.plannedWorkDaysPerMonth.coerceAtLeast(1)).coerceAtLeast(0.0)
    val monitoredCount = PlatformCatalog.allSpecs
        .count { config.isPlatformMonitored(it.id) }
    val robotOn = config.autoAcceptEnabled
    val permissionsCount = listOf(
        permissionsSnapshot.locationGranted,
        permissionsSnapshot.overlayGranted,
        permissionsSnapshot.backgroundNotificationsGranted,
        permissionsSnapshot.batteryOptimizationIgnored,
        permissionsSnapshot.accessibilityEnabled
    ).count { it }
    val driverName = uiState.driver?.fullName?.takeIf { it.isNotBlank() }
        ?: "Motorista"
    val subscriptionActive = isSubscriptionActive(uiState.driver?.subscriptionStatus)

    return listOf(
        SettingsGroupRowData(
            group = SettingsGroup.CAR,
            subtitle = carSubtitle
        ),
        SettingsGroupRowData(
            group = SettingsGroup.EVALUATION,
            subtitle = "Mínimo ${settingsMoney(config.targetPerKmBrl)}/km • " +
                "Bom ${settingsMoney(config.goodPerKmBrl)}/km"
        ),
        SettingsGroupRowData(
            group = SettingsGroup.GOALS,
            subtitle = "${settingsMoney(dailyGoal)}/dia • " +
                "${settingsMoney(config.monthlyGoalBrl)}/mês"
        ),
        SettingsGroupRowData(
            group = SettingsGroup.ROBOT,
            subtitle = if (robotOn) {
                "$monitoredCount plataformas • " +
                    "${uiState.mapZones.count { it.enabled }} zonas no mapa"
            } else {
                "Desligado • $monitoredCount plataformas"
            },
            badgeText = if (robotOn) "Ligado" else "Desligado",
            badgeColor = if (robotOn) ProfitGreen else TextMuted
        ),
        SettingsGroupRowData(
            group = SettingsGroup.CARD,
            subtitle = "${config.overlayStyle.shortLabel} • ${config.overlayScalePercent}% • " +
                if (config.multiOverlayEnabled) "Multi (${config.maxVisibleOverlays})" else "1 card",
            badgeText = if (config.dragToRepositionEnabled) "Arrastável" else "Fixo",
            badgeColor = if (config.dragToRepositionEnabled) RodaYellow else TextMuted
        ),
        SettingsGroupRowData(
            group = SettingsGroup.PERMISSIONS,
            subtitle = "$permissionsCount de 5 ativas",
            badgeText = if (permissionsCount == 5) "OK" else "Pendente",
            badgeColor = if (permissionsCount == 5) ProfitGreen else AlertAmber
        ),
        SettingsGroupRowData(
            group = SettingsGroup.ACCOUNT,
            subtitle = "$driverName • Assinatura " +
                if (subscriptionActive) "ativa" else "pendente",
            badgeText = availableUpdateVersion?.let { "Atualizar $it" },
            badgeColor = RodaYellow
        )
    )
}

/* ==================== GRUPO 6 · PERMISSÕES DO APARELHO ==================== */

@Composable
private fun SettingsPermissionsGroup(
    config: RideEvaluationConfig,
    permissionsSnapshot: SystemPermissionsSnapshot,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    onRequestLocation: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit
) {
    val grantedCount = listOf(
        permissionsSnapshot.locationGranted,
        permissionsSnapshot.overlayGranted,
        permissionsSnapshot.backgroundNotificationsGranted,
        permissionsSnapshot.batteryOptimizationIgnored,
        permissionsSnapshot.accessibilityEnabled
    ).count { it }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsScreenBg)
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = SettingsBottomPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SettingsSectionCard(
            modifier = Modifier.testTag("settings_permissions_summary")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = null,
                    tint = if (grantedCount == 5) ProfitGreen else RodaYellow
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        "$grantedCount de 5 ativas",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = TextPrimary
                    )
                    Text(
                        text = if (grantedCount == 5) {
                            "Tudo pronto."
                        } else {
                            "Falta ${5 - grantedCount} para o robô funcionar completo."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
        }

        SettingsSectionCard(
            modifier = Modifier.testTag("settings_permissions_card")
        ) {
            PermissionStatusRow(
                label = "Localização GPS",
                help = "Mede os km da jornada automaticamente.",
                granted = permissionsSnapshot.locationGranted,
                actionLabel = "Permitir",
                onAction = onRequestLocation
            )
            Row(modifier = Modifier.padding(start = 16.dp)) {
                CostToggleRow(
                    title = "Gravar distância por GPS",
                    subtitle = "Usa o GPS para a distância da jornada, em vez do odômetro.",
                    checked = config.useGpsJourneyTracking,
                    onCheckedChange = { checked ->
                        onUpdateOverlayConfig { it.copy(useGpsJourneyTracking = checked) }
                    },
                    modifier = Modifier.testTag("settings_permission_gps_tracking")
                )
            }
            HorizontalDivider(color = BorderNavy.copy(alpha = 0.7f))
            PermissionStatusRow(
                label = "Sobrepor outros apps",
                help = "Mostra o cartão da corrida sobre Uber, 99 e afins.",
                granted = permissionsSnapshot.overlayGranted,
                actionLabel = "Ativar",
                onAction = onOpenOverlaySettings
            )
            HorizontalDivider(color = BorderNavy.copy(alpha = 0.7f))
            PermissionStatusRow(
                label = "Notificações",
                help = "Avisos de oferta, do robô e de atualização.",
                granted = permissionsSnapshot.backgroundNotificationsGranted,
                actionLabel = "Ativar",
                onAction = onRequestNotifications
            )
            HorizontalDivider(color = BorderNavy.copy(alpha = 0.7f))
            PermissionStatusRow(
                label = "Bateria",
                help = "Impede o Android de dormir o app com o robô ligado.",
                granted = permissionsSnapshot.batteryOptimizationIgnored,
                actionLabel = "Liberar",
                onAction = onOpenBatterySettings
            )
            HorizontalDivider(color = BorderNavy.copy(alpha = 0.7f))
            PermissionStatusRow(
                label = "Acessibilidade",
                help = "Lê as ofertas na tela e toca em aceitar pelo robô.",
                granted = permissionsSnapshot.accessibilityEnabled,
                actionLabel = "Configurar",
                onAction = onOpenAccessibilitySettings
            )
        }

        Text(
            "Os botões abrem as telas do Android. Ao voltar, o estado " +
                "atualiza sozinho.",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
    }
}

@Composable
private fun PermissionStatusRow(
    label: String,
    help: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            contentDescription = null,
            tint = if (granted) ProfitGreen else AlertAmber,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold
                ),
                color = TextPrimary
            )
            Text(
                text = help,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
        if (granted) {
            SettingsBadge(text = "OK", color = ProfitGreen)
        } else {
            TextButton(
                onClick = onAction,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    actionLabel,
                    color = RodaYellow,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }
}
