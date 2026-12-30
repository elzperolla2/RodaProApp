package com.example.ui.sections

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.network.RouteCalculationResult
import com.example.core.time.RodaTime
import com.example.data.local.CaptureSource
import com.example.data.local.RideEntity
import com.example.data.local.RidePlatform
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.SmartRideAdvisor
import com.example.ui.components.RobotHardLockBanner
import com.example.ui.components.RodaNorteCard
import androidx.compose.ui.text.style.TextAlign
import com.example.domain.rides.PlatformCatalog
import com.example.ui.components.RodaFormatters
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.KpiCyan
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class RidesHistoryTab {
    REGISTRADAS,
    TOCADAS
}

@Composable
fun RidesScreen(
    uiState: SectionsUiState,
    snackbarHostState: SnackbarHostState,
    onRegisterRide: (RidePlatform, Double, Double, Double, Int, CaptureSource, String, Double, String, String) -> Unit,
    onAcceptTouchedRide: (Long) -> Unit,
    onDeleteRide: (Long) -> Unit,
    onSimulateOfferText: (String) -> Unit,
    onSimulateOfferStructured: (RidePlatform, Double, Double, Double, Int, String, String) -> Unit,
    onDismissDetectedPreview: () -> Unit,
    onClearFeedback: () -> Unit,
    // Sem toggles inline de overlay/robô aqui: cartão da corrida é o
    // grupo 5 e o robô é o grupo 4 de Ajustes (operação na aba Robô).
    onCalculateRoute: (suspend (String, String) -> RouteCalculationResult)? = null,
    onUnlockRobot: () -> Unit = {},
    onSimulateOfferWithAutoGates: ((String, String?) -> Unit)? = null,
    onAiExtractOffer: (suspend (String) -> com.example.core.network.AiOfferExtractionDto?)? = null,
    onClassifyNeighborhood: (String, NeighborhoodRisk) -> Unit = { _, _ -> }
) {
    var selectedTab by remember { mutableStateOf(RidesHistoryTab.TOCADAS) }
    var selectedPlatformFilter by remember { mutableStateOf<RidePlatform?>(null) }
    var showAddRideDialog by remember { mutableStateOf(false) }
    var showOfferReaderDialog by remember { mutableStateOf(false) }
    var selectedRideDetail by remember { mutableStateOf<RideEntity?>(null) }
    var classifyTarget by remember { mutableStateOf<RideEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<RideEntity?>(null) }
    var deletingRideIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var collapsingRideIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val coroutineScope = rememberCoroutineScope()

    fun triggerAnimatedDelete(rideId: Long) {
        if (rideId in deletingRideIds) return
        deletingRideIds = deletingRideIds + rideId
        coroutineScope.launch {
            delay(410L)
            collapsingRideIds = collapsingRideIds + rideId
            delay(210L)
            onDeleteRide(rideId)
            deletingRideIds = deletingRideIds - rideId
            collapsingRideIds = collapsingRideIds - rideId
        }
    }

    val dayStart = uiState.dayViewStartMillis
    fun List<RideEntity>.scopedToDay(): List<RideEntity> =
        if (dayStart <= 0L) this else filter { it.timestampMillis >= dayStart }

    val registeredRides = uiState.registeredRides.scopedToDay()
    val touchedRides = uiState.touchedRides.scopedToDay()
    val activeList = if (selectedTab == RidesHistoryTab.REGISTRADAS) {
        registeredRides
    } else {
        touchedRides
    }
    val displayedList = remember(activeList, selectedPlatformFilter) {
        val plat = selectedPlatformFilter
        if (plat == null) activeList else activeList.filter { resolveRidePlatform(it.platform) == plat }
    }
    val dayAllOffers = remember(registeredRides, touchedRides) {
        (registeredRides + touchedRides).distinctBy { it.id }
    }
    val totalGross = remember(dayAllOffers) { dayAllOffers.sumOf { it.grossAmount } }
    val totalOffersCount = dayAllOffers.size
    val allDetectedRides = remember(uiState.registeredRides, uiState.touchedRides) {
        (uiState.registeredRides + uiState.touchedRides)
            .distinctBy { it.id }
            .sortedByDescending { it.timestampMillis }
    }
    val smartBaseline = remember(allDetectedRides, uiState.overlayRobotConfig) {
        val config = uiState.overlayRobotConfig
        SmartRideAdvisor.baseline(
            rides = allDetectedRides,
            shortMaxKm = config.shortMaxKm,
            longMinKm = config.longMinKm
        )
    }

    val sparklinePoints = remember(allDetectedRides) {
        val thirtyDaysAgo = RodaTime.rollingDaysStartMillis(30)
        val valid = allDetectedRides
            .filter { it.timestampMillis >= thirtyDaysAgo && SmartRideAdvisor.isCompleteForStats(it) }
            .map { ride ->
                val km = SmartRideAdvisor.totalKm(ride)
                ride.timestampMillis to (ride.grossAmount / km).toFloat()
            }
            .sortedBy { it.first }
        if (valid.size <= 8) {
            valid.map { it.second }
        } else {
            val bucketSize = (valid.size + 7) / 8
            valid.chunked(bucketSize).map { chunk ->
                chunk.map { it.second }.average().toFloat()
            }
        }
    }

    LaunchedEffect(uiState.feedbackMessage) {
        val msg = uiState.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearFeedback()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RidesPalette.Background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag("rides_screen")
        ) {
            // Cabeçalho, resumo dourado, faixa de plataformas e abas FIXOS no topo
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, top = 2.dp, end = 10.dp, bottom = 3.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                RidesRedesignHeader(
                    driverName = uiState.driver?.fullName?.substringBefore(" ") ?: "Motorista",
                    cityLabel = uiState.driver?.city?.takeIf { it.isNotBlank() } ?: uiState.radarState.activeCity,
                    totalOffers = totalOffersCount,
                    acceptedCount = registeredRides.size,
                    totalGrossBrl = totalGross,
                    baseline = smartBaseline,
                    sparklinePoints = sparklinePoints,
                    onReaderClick = { showOfferReaderDialog = true },
                    onFilterClick = {
                        selectedTab = if (selectedTab == RidesHistoryTab.TOCADAS) {
                            RidesHistoryTab.REGISTRADAS
                        } else RidesHistoryTab.TOCADAS
                    }
                )

                if (uiState.robotRuntime.isHardLocked) {
                    RobotHardLockBanner(
                        runtime = uiState.robotRuntime,
                        onUnlockClick = onUnlockRobot
                    )
                }

                RidesPlatformStatsCard(
                    registeredRides = registeredRides,
                    touchedRides = touchedRides,
                    activeMode = if (selectedTab == RidesHistoryTab.REGISTRADAS) {
                        PlatformStatMetricMode.ACEITAS
                    } else {
                        PlatformStatMetricMode.TOCADAS
                    },
                    selectedPlatformFilter = selectedPlatformFilter,
                    onTogglePlatformFilter = { platform ->
                        selectedPlatformFilter = if (selectedPlatformFilter == platform) null else platform
                    },
                    baselinePerKm = smartBaseline?.avgPerKm
                )

                RidesRedesignSegmentedControl(
                    acceptedCount = registeredRides.size,
                    touchedCount = touchedRides.size,
                    acceptedSelected = selectedTab == RidesHistoryTab.REGISTRADAS,
                    onAcceptedClick = { selectedTab = RidesHistoryTab.REGISTRADAS },
                    onTouchedClick = { selectedTab = RidesHistoryTab.TOCADAS }
                )

                selectedPlatformFilter?.let { activeFilter ->
                    val accent = platformChartAccentColor(activeFilter)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = accent.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable { selectedPlatformFilter = null }
                                .testTag("rides_clear_platform_filter")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = "Filtro: ${activeFilter.displayName} (${displayedList.size})",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    ),
                                    color = accent
                                )
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Limpar filtro de plataforma",
                                    tint = accent,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Apenas a lista de ofertas/corridas rola abaixo do bloco fixo
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("rides_offers_list"),
                contentPadding = PaddingValues(start = 14.dp, top = 2.dp, end = 14.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (displayedList.isNotEmpty()) {
                    item {
                        Text(
                            text = "Segure uma corrida para apagar",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = TextMuted.copy(alpha = 0.78f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (displayedList.isEmpty()) {
                    item {
                        if (selectedPlatformFilter != null && activeList.isNotEmpty()) {
                            RodaNorteCard {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Nenhuma corrida de ${selectedPlatformFilter?.displayName} nesta aba.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                    TextButton(
                                        onClick = { selectedPlatformFilter = null },
                                        modifier = Modifier.testTag("rides_reset_empty_platform_filter")
                                    ) {
                                        Text("Mostrar todas as plataformas", color = KpiCyan, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        } else {
                            EmptyRidesState(
                                touchedTab = selectedTab == RidesHistoryTab.TOCADAS,
                                onAction = {
                                    if (selectedTab == RidesHistoryTab.REGISTRADAS) {
                                        showAddRideDialog = true
                                    } else {
                                        showOfferReaderDialog = true
                                    }
                                }
                            )
                        }
                    }
                } else {
                    items(displayedList, key = { it.id }) { ride ->
                        val isDeleting = ride.id in deletingRideIds
                        val isCollapsing = ride.id in collapsingRideIds
                        AnimatedVisibility(
                            visible = !isCollapsing,
                            exit = shrinkVertically(tween(200)) + fadeOut(tween(180))
                        ) {
                            RideOfferRedesignCard(
                                ride = ride,
                                config = uiState.overlayRobotConfig,
                                baseline = smartBaseline,
                                isDeleting = isDeleting,
                                onClick = { selectedRideDetail = ride },
                                onLongPress = { deleteTarget = ride }
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddRideDialog = true },
            containerColor = RidesPalette.Yellow,
            contentColor = RidesPalette.OnYellow,
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                // Portao 462: FAB no canto inferior (8/6dp), cobrindo so o
                // canto do card, nunca a faixa do badge de classificacao.
                .padding(end = 8.dp, bottom = 6.dp)
                .size(48.dp)
                .testTag("rides_fab")
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "Registrar corrida manualmente",
                modifier = Modifier.size(24.dp)
            )
        }
    }

    if (showAddRideDialog) {
        AddRideDialog(
            onCalculateRoute = onCalculateRoute,
            onConfirm = { platform, gross, fee, pickupKm, tripKm, mins, origin, dest, source, notes ->
                showAddRideDialog = false
                onRegisterRide(platform, gross, fee, tripKm, mins, source, notes, pickupKm, origin, dest)
            },
            onDismiss = { showAddRideDialog = false }
        )
    }

    if (showOfferReaderDialog) {
        OfferReaderAndSimulatorDialog(
            onParseRawText = { raw ->
                showOfferReaderDialog = false
                onSimulateOfferText(raw)
            },
            onSimulateWithAutoGates = onSimulateOfferWithAutoGates?.let { fn ->
                { raw, pkg ->
                    showOfferReaderDialog = false
                    fn(raw, pkg)
                }
            },
            onSimulateStructured = { platform, fare, pickupKm, tripKm, mins, origin, dest ->
                showOfferReaderDialog = false
                onSimulateOfferStructured(platform, fare, pickupKm, tripKm, mins, origin, dest)
            },
            onAiExtract = onAiExtractOffer,
            onDismiss = { showOfferReaderDialog = false }
        )
    }

    selectedRideDetail?.let { ride ->
        RideDetailRedesignSheet(
            ride = ride,
            config = uiState.overlayRobotConfig,
            baseline = smartBaseline,
            cityHint = uiState.driver?.city?.takeIf { it.isNotBlank() } ?: uiState.radarState.activeCity,
            onDismiss = { selectedRideDetail = null },
            onAccept = {
                selectedRideDetail = null
                onAcceptTouchedRide(ride.id)
            },
            onClassify = { classifyTarget = ride },
            onDelete = {
                selectedRideDetail = null
                triggerAnimatedDelete(ride.id)
            }
        )
    }

    classifyTarget?.let { ride ->
        NeighborhoodClassifyDialog(
            ride = ride,
            onSelect = { risk ->
                val neighborhood = ride.destinationNeighborhood.trim()
                if (neighborhood.isNotBlank()) {
                    onClassifyNeighborhood(neighborhood, risk)
                }
                selectedRideDetail = ride.copy(destinationRisk = risk.name)
                classifyTarget = null
            },
            onDismiss = { classifyTarget = null }
        )
    }

    deleteTarget?.let { ride ->
        val platformName = remember(ride.platform) {
            (runCatching { RidePlatform.valueOf(ride.platform) }.getOrNull()
                ?: PlatformCatalog.inferPlatform(null, null, ride.platform)).displayName
        }
        val timeText = remember(ride.timestampMillis) {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ride.timestampMillis))
        }
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = CardNavy,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    text = "Apagar corrida?",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    text = "Deseja mesmo apagar a oferta de ${RodaFormatters.brl(ride.grossAmount)} ($platformName • $timeText)? Essa ação não pode ser desfeita.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp)
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteTarget = null },
                    modifier = Modifier.testTag("cancel_delete_ride_button")
                ) {
                    Text("Cancelar", color = TextSecondary, fontWeight = FontWeight.SemiBold)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = ride.id
                        deleteTarget = null
                        if (selectedRideDetail?.id == id) {
                            selectedRideDetail = null
                        }
                        triggerAnimatedDelete(id)
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AlertRed,
                        contentColor = TextPrimary
                    ),
                    modifier = Modifier.testTag("confirm_delete_ride_button")
                ) {
                    Text("Apagar", fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun EmptyRidesState(touchedTab: Boolean, onAction: () -> Unit) {
    androidx.compose.material3.Surface(
        shape = RoundedCornerShape(16.dp),
        color = RidesPalette.Card,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.DirectionsCar,
                contentDescription = null,
                tint = RidesPalette.TextMuted,
                modifier = Modifier.size(34.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (touchedTab) "Nenhuma oferta detectada" else "Nenhuma corrida aceita",
                style = MaterialTheme.typography.titleMedium,
                color = RidesPalette.TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (touchedTab) {
                    "As ofertas lidas pelas plataformas monitoradas aparecem aqui."
                } else {
                    "Aceite uma oferta detectada ou registre manualmente no +."
                },
                style = MaterialTheme.typography.bodySmall,
                color = RidesPalette.TextMuted
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RidesPalette.Yellow,
                    contentColor = RidesPalette.OnYellow
                ),
                modifier = Modifier.height(48.dp)
            ) {
                Text(
                    text = if (touchedTab) "Ler oferta" else "Registrar corrida",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }
    }
}
