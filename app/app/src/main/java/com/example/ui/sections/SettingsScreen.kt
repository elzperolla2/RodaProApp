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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Https
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.example.core.security.BiometricHardwareStatus
import com.example.core.update.AppUpdateManager
import com.example.core.update.AppUpdateStatus
import com.example.data.local.VehiclePropulsionType
import com.example.core.network.PlatformLogoCache
import com.example.domain.rides.EvaluationCriterion
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.PlatformBotMode
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.RideEvaluationConfig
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
    onToggleBiometric: (Boolean) -> Unit,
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

    val profile = uiState.vehicleProfile
    var propulsionType by remember(profile) {
        mutableStateOf(
            profile?.propulsionType
                ?.let { runCatching { VehiclePropulsionType.valueOf(it) }.getOrNull() }
                ?: VehiclePropulsionType.COMBUSTION
        )
    }
    var model by remember(profile) { mutableStateOf(profile?.vehicleModel ?: "") }
    var plate by remember(profile) { mutableStateOf(profile?.plate ?: "") }
    var currentOdometer by remember(profile) {
        mutableStateOf(profile?.currentOdometerKm?.let { if (it > 0) "%.1f".format(it).replace(',', '.') else "" } ?: "")
    }
    var tankLiters by remember(profile) {
        mutableStateOf(profile?.tankCapacityLiters?.let { if (it > 0) it.toString() else "50" } ?: "50")
    }
    var refConsumption by remember(profile) {
        mutableStateOf(profile?.referenceConsumptionKmPerL?.let { if (it > 0) it.toString() else "" } ?: "")
    }
    var batteryCapacityKwh by remember(profile) {
        mutableStateOf(profile?.batteryCapacityKwh?.let { if (it > 0) it.toString() else "60" } ?: "60")
    }
    var refEfficiencyKwh by remember(profile) {
        mutableStateOf(profile?.referenceEfficiencyKmPerKwh?.let { if (it > 0) it.toString() else "6.5" } ?: "6.5")
    }
    var dailyFixed by remember(profile) {
        mutableStateOf(profile?.dailyFixedCostBrl?.let { if (it > 0) it.toString() else "" } ?: "")
    }
    var maintenancePerKm by remember(profile) {
        mutableStateOf(profile?.maintenanceCostPerKmBrl?.let { if (it > 0) it.toString() else "" } ?: "")
    }
    var tireCostPerKm by remember(profile) {
        mutableStateOf(profile?.tireCostPerKmBrl?.let { if (it > 0) it.toString() else "" } ?: "")
    }
    var depreciationPerKm by remember(profile) {
        mutableStateOf(profile?.depreciationPerKmBrl?.let { if (it > 0) it.toString() else "" } ?: "")
    }
    var fuelPricePerLiter by remember(profile) {
        mutableStateOf(profile?.fuelPricePerLiterBrl?.let { if (it > 0) it.toString() else "" } ?: "")
    }
    var financingMonthly by remember(profile) {
        mutableStateOf(profile?.financingMonthlyBrl?.let { if (it > 0) it.toString() else "" } ?: "")
    }
    var insuranceYearly by remember(profile) {
        mutableStateOf(profile?.insuranceYearlyBrl?.let { if (it > 0) it.toString() else "" } ?: "")
    }
    var ipvaYearly by remember(profile) {
        mutableStateOf(profile?.ipvaYearlyBrl?.let { if (it > 0) it.toString() else "" } ?: "")
    }
    var workDaysPerMonth by remember(profile) {
        mutableStateOf((profile?.workDaysPerMonth ?: 26).toString())
    }
    var maintenanceMonthly by remember(profile) {
        mutableStateOf(
            profile?.maintenanceMonthlyBrl?.let { if (it > 0) "%.0f".format(it) else "" } ?: ""
        )
    }
    var tiresYearly by remember(profile) {
        mutableStateOf(
            profile?.tiresYearlyBrl?.let { if (it > 0) "%.0f".format(it) else "" } ?: ""
        )
    }
    var monthlyKm by remember(profile) {
        mutableStateOf(
            profile?.monthlyKm?.let { if (it > 0) "%.0f".format(it) else "3000" } ?: "3000"
        )
    }
    var httpsInput by remember(uiState.configuredHttpsUrl) { mutableStateOf(uiState.configuredHttpsUrl) }

    var minPerKmDraft by remember(config.robotMinPerKmBrl) { mutableStateOf("%.2f".format(config.robotMinPerKmBrl)) }
    var minPerHourDraft by remember(config.robotMinPerHourBrl) { mutableStateOf("%.0f".format(config.robotMinPerHourBrl)) }
    var minFareDraft by remember(config.robotMinFareBrl) { mutableStateOf("%.2f".format(config.robotMinFareBrl)) }
    var maxPickupDraft by remember(config.robotMaxPickupKm) { mutableStateOf("%.1f".format(config.robotMaxPickupKm)) }
    var goodPerHourDraft by remember(config.targetPerHourBrl) { mutableStateOf("%.0f".format(config.targetPerHourBrl)) }
    var goodPerKmDraft by remember(config.greatPerKmBrl) { mutableStateOf("%.2f".format(config.greatPerKmBrl)) }
    var criterionDraft by remember(config.evaluationCriterion) { mutableStateOf(config.evaluationCriterion) }
    var shortMaxKmDraft by remember(config.shortMaxKm) { mutableStateOf("%.1f".format(config.shortMaxKm)) }
    var longMinKmDraft by remember(config.longMinKm) { mutableStateOf("%.1f".format(config.longMinKm)) }
    var shortRefKmDraft by remember(config.shortReferencePerKm) { mutableStateOf("%.2f".format(config.shortReferencePerKm)) }
    var longRefKmDraft by remember(config.longReferencePerKm) { mutableStateOf("%.2f".format(config.longReferencePerKm)) }
    var shortRefHourDraft by remember(config.shortReferencePerHour) { mutableStateOf("%.0f".format(config.shortReferencePerHour)) }
    var longRefHourDraft by remember(config.longReferencePerHour) { mutableStateOf("%.0f".format(config.longReferencePerHour)) }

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
        SettingsVehicleCostsPage(
            profile = uiState.vehicleProfile,
            config = config,
            onUpdateOverlayConfig = onUpdateOverlayConfig,
            onSave = onSaveFullVehicleProfile,
            onBack = { selectedPage = null }
        )
        return
    }

    if (selectedPage == SettingsPage.OVERLAY) {
        OverlaySettingsScreen(
            config = config,
            overlayPermissionGranted = permissionsSnapshot.overlayGranted,
            onUpdateOverlayConfig = onUpdateOverlayConfig,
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
        if (selectedPage == null) {
            item {
                SettingsHomeHeader(onBack = onNavigateBack)
            }
            item {
                SettingsHomeSections(
                    overlaySubtitle = "${config.overlayStyle.shortLabel} • ${config.overlayOpacityPercent}% • ${config.overlayDurationSeconds}s",
                    neighborhoodCount = uiState.neighborhoodRules.size,
                    consumptionKmPerLiter = profile?.referenceConsumptionKmPerL,
                    vehicleModel = profile?.vehicleModel,
                    vehicleCostPerKm = uiState.vehicleIndicators.costPerKmBrl,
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
                    val runtime = uiState.robotRuntime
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

                        Spacer(modifier = Modifier.height(14.dp))

                        SettingsTabStrip(
                            tabs = listOf("Plataformas", "Regras", "Log"),
                            selectedIndex = robotTab,
                            onSelect = { robotTab = it },
                            testTagPrefix = "settings_robot_tab"
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        if (robotTab == 0) {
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

                        if (robotTab == 1) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = minPerKmDraft,
                                    onValueChange = { minPerKmDraft = it },
                                    label = { Text("Mín. R$/km") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    colors = settingsFieldColors()
                                )
                                OutlinedTextField(
                                    value = minPerHourDraft,
                                    onValueChange = { minPerHourDraft = it },
                                    label = { Text("Mín. R$/h") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    colors = settingsFieldColors()
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = minFareDraft,
                                    onValueChange = { minFareDraft = it },
                                    label = { Text("Valor mín. (R$)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    colors = settingsFieldColors()
                                )
                                OutlinedTextField(
                                    value = maxPickupDraft,
                                    onValueChange = { maxPickupDraft = it },
                                    label = { Text("Embarque máx (km)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    colors = settingsFieldColors()
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            CostToggleRow(
                                title = "Bloquear bairros classificados como RUIM",
                                checked = config.robotBlockBadNeighborhood,
                                onCheckedChange = { checked ->
                                    onUpdateOverlayConfig { it.copy(robotBlockBadNeighborhood = checked) }
                                }
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                "SEMÁFORO: O QUE É CORRIDA BOA",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = goodPerHourDraft,
                                    onValueChange = { goodPerHourDraft = it },
                                    label = { Text("Meta R$/h") },
                                    supportingText = { Text("Ex.: 80", style = MaterialTheme.typography.labelSmall) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("settings_semaphore_per_hour"),
                                    colors = settingsFieldColors()
                                )
                                OutlinedTextField(
                                    value = goodPerKmDraft,
                                    onValueChange = { goodPerKmDraft = it },
                                    label = { Text("Meta R$/km") },
                                    supportingText = { Text("Ex.: 2,50", style = MaterialTheme.typography.labelSmall) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("settings_semaphore_per_km"),
                                    colors = settingsFieldColors()
                                )
                            }
                            Text(
                                "O semáforo cruza o R$/h e o R$/km já descontando o custo do veículo.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "CRITÉRIO DE AVALIAÇÃO",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    EvaluationCriterion.AUTOMATIC,
                                    EvaluationCriterion.PER_KM,
                                    EvaluationCriterion.PER_HOUR,
                                    EvaluationCriterion.MINIMUM_PER_KM,
                                    EvaluationCriterion.PROFIT_REFERENCE
                                ).forEach { criterion ->
                                    FilterChip(
                                        selected = criterionDraft == criterion,
                                        onClick = { criterionDraft = criterion },
                                        label = {
                                            Text(
                                                criterion.label,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        modifier = Modifier.testTag(
                                            "settings_robot_criterion_${criterion.name.lowercase()}"
                                        ),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = RodaYellow,
                                            selectedLabelColor = MidnightBg,
                                            containerColor = MidnightBg,
                                            labelColor = TextSecondary
                                        )
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "REFERÊNCIA CURTA / LONGA",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextSecondary
                            )
                            Text(
                                "Deixe em branco para calcular pela média das últimas 30 corridas.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = shortMaxKmDraft,
                                    onValueChange = { shortMaxKmDraft = it },
                                    label = { Text("Curta até (km)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    colors = settingsFieldColors()
                                )
                                OutlinedTextField(
                                    value = longMinKmDraft,
                                    onValueChange = { longMinKmDraft = it },
                                    label = { Text("Longa a partir (km)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    colors = settingsFieldColors()
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = shortRefKmDraft,
                                    onValueChange = { shortRefKmDraft = it },
                                    label = { Text("Curta R$/km") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    colors = settingsFieldColors()
                                )
                                OutlinedTextField(
                                    value = longRefKmDraft,
                                    onValueChange = { longRefKmDraft = it },
                                    label = { Text("Longa R$/km") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    colors = settingsFieldColors()
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = shortRefHourDraft,
                                    onValueChange = { shortRefHourDraft = it },
                                    label = { Text("Curta R$/h") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    colors = settingsFieldColors()
                                )
                                OutlinedTextField(
                                    value = longRefHourDraft,
                                    onValueChange = { longRefHourDraft = it },
                                    label = { Text("Longa R$/h") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    colors = settingsFieldColors()
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    onUpdateOverlayConfig { curr ->
                                        val greatKm = goodPerKmDraft.replace(',', '.').toDoubleOrNull()
                                            ?: curr.greatPerKmBrl
                                        val shortMax = (shortMaxKmDraft.replace(',', '.').toDoubleOrNull()
                                            ?: curr.shortMaxKm).coerceIn(1.0, 30.0)
                                        val longMin = (longMinKmDraft.replace(',', '.').toDoubleOrNull()
                                            ?: curr.longMinKm).coerceIn(shortMax + 0.1, 80.0)
                                        curr.copy(
                                            robotMinPerKmBrl = minPerKmDraft.replace(',', '.').toDoubleOrNull() ?: curr.robotMinPerKmBrl,
                                            robotMinPerHourBrl = minPerHourDraft.replace(',', '.').toDoubleOrNull() ?: curr.robotMinPerHourBrl,
                                            robotMinFareBrl = minFareDraft.replace(',', '.').toDoubleOrNull() ?: curr.robotMinFareBrl,
                                            robotMaxPickupKm = maxPickupDraft.replace(',', '.').toDoubleOrNull() ?: curr.robotMaxPickupKm,
                                            targetPerHourBrl = goodPerHourDraft.replace(',', '.').toDoubleOrNull() ?: curr.targetPerHourBrl,
                                            targetPerKmBrl = greatKm,
                                            greatPerKmBrl = greatKm,
                                            goodPerKmBrl = (greatKm * 0.8).coerceAtLeast(0.1),
                                            badPerKmBrl = (greatKm * 0.45).coerceAtLeast(0.1),
                                            evaluationCriterion = criterionDraft,
                                            shortMaxKm = shortMax,
                                            longMinKm = longMin,
                                            shortReferencePerKm = (shortRefKmDraft.replace(',', '.').toDoubleOrNull()
                                                ?: curr.shortReferencePerKm).coerceIn(0.0, 50.0),
                                            longReferencePerKm = (longRefKmDraft.replace(',', '.').toDoubleOrNull()
                                                ?: curr.longReferencePerKm).coerceIn(0.0, 50.0),
                                            shortReferencePerHour = (shortRefHourDraft.replace(',', '.').toDoubleOrNull()
                                                ?: curr.shortReferencePerHour).coerceIn(0.0, 500.0),
                                            longReferencePerHour = (longRefHourDraft.replace(',', '.').toDoubleOrNull()
                                                ?: curr.longReferencePerHour).coerceIn(0.0, 500.0)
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

                        if (robotTab == 2) {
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
                if (uiState.driver?.subscriptionStatus != null) {
                    item {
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


                item {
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

@Composable
private fun settingsFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = RodaYellow,
    unfocusedBorderColor = RodaPurpleBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary
)
