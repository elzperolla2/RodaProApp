package com.example.ui.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.network.RouteCalculationResult
import com.example.data.local.CaptureSource
import kotlinx.coroutines.launch
import com.example.data.local.RideEntity
import com.example.data.local.RidePlatform
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.SemaphoreGrade
import com.example.domain.rides.SemaphoreOverlayStyle
import com.example.service.RodaNorteOverlayService
import com.example.service.SystemPermissionsHelper
import com.example.ui.components.RobotHardLockBanner
import com.example.ui.components.RodaFormatters
import com.example.ui.components.RodaNorteCard
import com.example.ui.components.SemaphoreOverlayCard
import com.example.ui.components.neighborhoodRiskColor
import com.example.ui.components.platformBadgeColor
import com.example.ui.components.PlatformChip
import com.example.ui.components.semaphoreAccentColor
import com.example.ui.components.semaphoreContainerColor
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NightNavy
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaPurpleSubtle
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.RodaYellowSubtle
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NightNavy
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaPurpleSubtle
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private enum class RidesHistoryTab {
    REGISTRADAS,
    TOCADAS
}

@OptIn(ExperimentalLayoutApi::class)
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
    onSelectOverlayStyle: (SemaphoreOverlayStyle) -> Unit = {},
    onCalculateRoute: (suspend (String, String) -> RouteCalculationResult)? = null,
    onUnlockRobot: () -> Unit = {},
    onToggleAutoAccept: (Boolean) -> Unit = {},
    onToggleFloatingBubble: (Boolean) -> Unit = {},
    onSimulateOfferWithAutoGates: ((String, String?) -> Unit)? = null
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(RidesHistoryTab.REGISTRADAS) }
    var showFullHistory by remember { mutableStateOf(false) }
    var showAddRideDialog by remember { mutableStateOf(false) }
    var showOfferReaderDialog by remember { mutableStateOf(false) }
    var selectedRideDetail by remember { mutableStateOf<RideEntity?>(null) }

    // A visao padrao e o dia/turno atual. Ao fechar o turno a marca avanca e a
    // lista zera; o historico completo continua no banco e pode ser aberto aqui.
    val dayStart = uiState.dayViewStartMillis
    fun List<RideEntity>.scopedToDay(): List<RideEntity> =
        if (showFullHistory || dayStart <= 0L) this
        else filter { it.timestampMillis >= dayStart }

    val registeredRides = uiState.registeredRides.scopedToDay()
    val touchedRides = uiState.touchedRides.scopedToDay()
    val activeList = if (selectedTab == RidesHistoryTab.REGISTRADAS) {
        registeredRides
    } else {
        touchedRides
    }
    val totalValueBrl = remember(activeList) { activeList.sumOf { it.netPlatformAmount } }

    LaunchedEffect(uiState.feedbackMessage) {
        val msg = uiState.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearFeedback()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
            .testTag("rides_screen"),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header matching reference "Corridas de Hoje" + Total on right
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = RodaYellow)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Corridas", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    }
                    Text(
                        text = if (selectedTab == RidesHistoryTab.REGISTRADAS) {
                            "${registeredRides.size} corridas aceitas" +
                                if (showFullHistory) " (histórico)" else " desde o último turno"
                        } else {
                            "${touchedRides.size} ofertas detectadas" +
                                if (showFullHistory) " (histórico)" else " no turno"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
                Text(
                    text = RodaFormatters.brl(totalValueBrl),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = ProfitGreen
                )
            }
        }

        // Hard-Lock banner when locked by an active/accepted ride
        if (uiState.robotRuntime.isHardLocked) {
            item {
                RobotHardLockBanner(
                    runtime = uiState.robotRuntime,
                    onUnlockClick = onUnlockRobot
                )
            }
        }

        // Escopo: turno atual (zera ao fechar) ou historico completo
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !showFullHistory,
                    onClick = { showFullHistory = false },
                    label = { Text("Turno atual", fontSize = 11.sp, maxLines = 1) },
                    modifier = Modifier.weight(1f).testTag("rides_scope_current"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ProfitGreen,
                        selectedLabelColor = MidnightBg,
                        containerColor = CardNavy,
                        labelColor = TextSecondary
                    )
                )
                FilterChip(
                    selected = showFullHistory,
                    onClick = { showFullHistory = true },
                    label = { Text("Histórico completo", fontSize = 11.sp, maxLines = 1) },
                    modifier = Modifier.weight(1f).testTag("rides_scope_history"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = RodaYellow,
                        selectedLabelColor = MidnightBg,
                        containerColor = CardNavy,
                        labelColor = TextSecondary
                    )
                )
            }
        }

        // Dual tabs: Registradas vs Tocadas
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RidesTabButton(
                    title = "Aceitas (${registeredRides.size})",
                    icon = Icons.Filled.DirectionsCar,
                    selected = selectedTab == RidesHistoryTab.REGISTRADAS,
                    onClick = { selectedTab = RidesHistoryTab.REGISTRADAS },
                    modifier = Modifier.weight(1f).testTag("rides_tab_registradas")
                )
                RidesTabButton(
                    title = "Tocadas (${touchedRides.size})",
                    icon = Icons.Filled.NotificationsActive,
                    selected = selectedTab == RidesHistoryTab.TOCADAS,
                    onClick = { selectedTab = RidesHistoryTab.TOCADAS },
                    modifier = Modifier.weight(1f).testTag("rides_tab_tocadas")
                )
            }
        }

        // Action bar: Registrar + Testar Leitor/Semáforo
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { showAddRideDialog = true },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(46.dp).testTag("rides_add_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Registrar", fontSize = 13.sp, maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = { showOfferReaderDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    border = BorderStroke(1.dp, RodaPurpleBorder),
                    modifier = Modifier.weight(1.1f).height(46.dp).testTag("rides_simulate_offer_button")
                ) {
                    Icon(Icons.Filled.Traffic, contentDescription = null, tint = RodaPurple, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        "Ler oferta",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Live animated semaphore preview when an offer was just detected/tested
        uiState.latestDetectedOutcome?.let { outcome ->
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val activeConfig = uiState.overlayRobotConfig
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(SemaphoreOverlayStyle.entries) { style ->
                            val selected = activeConfig.overlayStyle == style
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectOverlayStyle(style) },
                                label = { Text(style.shortLabel, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = RodaYellow,
                                    selectedLabelColor = MidnightBg,
                                    containerColor = CardNavy,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                    }

                    SemaphoreOverlayCard(
                        platform = outcome.offer.platform,
                        fareBrl = outcome.offer.fareBrl,
                        pickupDistanceKm = outcome.offer.pickupDistanceKm,
                        durationMinutes = outcome.offer.durationMinutes,
                        originText = outcome.offer.originText,
                        destinationText = outcome.offer.destinationText,
                        evaluation = outcome.evaluation,
                        config = activeConfig,
                        onTapRegister = if (outcome.savedState.name == "TOCADA") {
                            { onAcceptTouchedRide(outcome.rideId) }
                        } else {
                            null
                        },
                        onDismiss = onDismissDetectedPreview
                    )
                    if (outcome.offer.etaEstimated) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = RodaYellowSubtle,
                            border = BorderStroke(1.dp, AlertAmber.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = "Tempo estimado automaticamente a 30 km/h (app de origem omitiu minutos).",
                                style = MaterialTheme.typography.labelSmall,
                                color = AlertAmber,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    if (SystemPermissionsHelper.checkAll(context).overlayGranted) {
                        OutlinedButton(
                            onClick = { RodaNorteOverlayService.showOffer(context, outcome.copy(config = activeConfig)) },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ProfitGreen)
                        ) {
                            Text("Exibir na janela flutuante sobre outros apps", color = ProfitGreen)
                        }
                    }
                }
            }
        }

        if (activeList.isEmpty()) {
            item {
                RodaNorteCard {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = if (selectedTab == RidesHistoryTab.REGISTRADAS) {
                                Icons.Filled.DirectionsCar
                            } else {
                                Icons.Filled.NotificationsActive
                            },
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (selectedTab == RidesHistoryTab.REGISTRADAS) {
                                "Nenhuma corrida aceita"
                            } else {
                                "Nenhuma corrida tocada registrada"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (selectedTab == RidesHistoryTab.REGISTRADAS) {
                                "Use \"Registrar\" para lançar uma corrida ou aceite ofertas detectadas pelo leitor."
                            } else {
                                "Quando o leitor de Acessibilidade ou o simulador capturar uma oferta, ela aparecerá aqui com semáforo, R$/km, R$/h e risco do bairro."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = {
                                if (selectedTab == RidesHistoryTab.REGISTRADAS) {
                                    showAddRideDialog = true
                                } else {
                                    showOfferReaderDialog = true
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selectedTab == RidesHistoryTab.REGISTRADAS) RodaYellow else RodaPurple,
                                contentColor = if (selectedTab == RidesHistoryTab.REGISTRADAS) MidnightBg else TextPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("rides_empty_cta_button")
                        ) {
                            Icon(
                                imageVector = if (selectedTab == RidesHistoryTab.REGISTRADAS) Icons.Filled.Add else Icons.Filled.Traffic,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (selectedTab == RidesHistoryTab.REGISTRADAS) {
                                    "Registrar Primeira Corrida"
                                } else {
                                    "Testar Leitor / Semáforo"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        } else {
            items(activeList, key = { it.id }) { ride ->
                RideHistorySemaphoreCard(
                    ride = ride,
                    isTouchedTab = selectedTab == RidesHistoryTab.TOCADAS,
                    onOpenDetail = { selectedRideDetail = ride },
                    onAcceptTouched = { onAcceptTouchedRide(ride.id) }
                )
            }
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
            onDismiss = { showOfferReaderDialog = false }
        )
    }

    selectedRideDetail?.let { ride ->
        RideDetailDialog(
            ride = ride,
            onAcceptTouched = {
                selectedRideDetail = null
                onAcceptTouchedRide(ride.id)
            },
            onDelete = {
                selectedRideDetail = null
                onDeleteRide(ride.id)
            },
            onDismiss = { selectedRideDetail = null }
        )
    }
}

@Composable
private fun RidesTabButton(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(44.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        color = if (selected) RodaPurple else CardNavy,
        border = BorderStroke(1.dp, if (selected) RodaPurple else BorderNavy)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) TextPrimary else TextMuted,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontSize = 12.sp,
                color = if (selected) TextPrimary else TextSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RideHistorySemaphoreCard(
    ride: RideEntity,
    isTouchedTab: Boolean,
    onOpenDetail: () -> Unit,
    onAcceptTouched: () -> Unit
) {
    val platformEnum = runCatching { RidePlatform.valueOf(ride.platform) }.getOrDefault(RidePlatform.OUTRA)
    val grade = runCatching { SemaphoreGrade.valueOf(ride.qualityRating) }.getOrDefault(SemaphoreGrade.MEDIA)
    val risk = runCatching { NeighborhoodRisk.valueOf(ride.destinationRisk) }.getOrDefault(NeighborhoodRisk.DESCONHECIDO)

    val gradeColor = semaphoreAccentColor(grade)
    val gradeContainer = semaphoreContainerColor(grade)
    val totalKm = (ride.distanceKm + ride.pickupDistanceKm).coerceAtLeast(0.0)
    val perKm = if (totalKm > 0.0) ride.netPlatformAmount / totalKm else null
    val perHour = if (ride.durationMinutes > 0) ride.netPlatformAmount / (ride.durationMinutes / 60.0) else null
    val perMin = if (ride.durationMinutes > 0) ride.netPlatformAmount / ride.durationMinutes else null

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenDetail() }
            .testTag("ride_item_${ride.id}"),
        shape = RoundedCornerShape(18.dp),
        color = CardNavy,
        border = BorderStroke(1.5.dp, gradeColor.copy(alpha = 0.78f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Top line matching screenshot: Platform badge | R$ value | time | R$/km | R$/h | R$/min | Grade badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlatformChip(platformEnum)
                    Text(
                        text = RodaFormatters.brl(ride.netPlatformAmount),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextPrimary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = RodaFormatters.timeOnly(ride.timestampMillis),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = gradeContainer,
                        border = BorderStroke(1.dp, gradeColor.copy(alpha = 0.65f))
                    ) {
                        Text(
                            text = grade.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = gradeColor,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // Metrics strip: R$/km • R$/h • R$/min • distância/tempo
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (perKm != null) {
                        Text(
                            text = "${"%.2f".format(perKm).replace('.', ',')}/km",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = gradeColor
                        )
                    }
                    if (perHour != null) {
                        Text(
                            text = "${"%.2f".format(perHour).replace('.', ',')}/h",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = ProfitGreen
                        )
                    }
                    if (perMin != null) {
                        Text(
                            text = "${"%.2f".format(perMin).replace('.', ',')}/min",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
                Text(
                    text = "${RodaFormatters.km(totalKm)} • ${RodaFormatters.durationMinutes(ride.durationMinutes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }

            // Origin -> Destination + Neighborhood risk + Auto-accepted indicator
            if (ride.originText.isNotBlank() || ride.destinationText.isNotBlank() || ride.destinationNeighborhood.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MidnightBg.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, BorderNavy)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
                        if (ride.originText.isNotBlank() || ride.destinationText.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Route, contentDescription = null, tint = RodaPurple, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${ride.originText.ifBlank { "Embarque" }} → ${ride.destinationText.ifBlank { "Destino" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (ride.destinationNeighborhood.isNotBlank() || risk != NeighborhoodRisk.DESCONHECIDO) {
                            val rColor = neighborhoodRiskColor(risk)
                            Text(
                                text = "Bairro: ${ride.destinationNeighborhood.ifBlank { "Identificado" }} • ${risk.label}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = rColor
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Lucro est.: ${RodaFormatters.brl(ride.estimatedNetProfitBrl)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (ride.estimatedNetProfitBrl >= 0.0) ProfitGreen else AlertRed
                    )
                    if (ride.autoAcceptedByRobot) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.SmartToy, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Robô", style = MaterialTheme.typography.labelSmall, color = RodaYellow)
                        }
                    }
                }

                if (isTouchedTab) {
                    Button(
                        onClick = onAcceptTouched,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ProfitGreen, contentColor = MidnightBg),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(36.dp).testTag("accept_touched_ride_${ride.id}")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Aceitar", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddRideDialog(
    onCalculateRoute: (suspend (String, String) -> RouteCalculationResult)? = null,
    onConfirm: (RidePlatform, Double, Double, Double, Double, Int, String, String, CaptureSource, String) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var selectedPlatform by remember { mutableStateOf(RidePlatform.UBER) }
    var selectedSource by remember { mutableStateOf(CaptureSource.MANUAL) }
    var grossInput by remember { mutableStateOf("") }
    var feeInput by remember { mutableStateOf("0") }
    var pickupInput by remember { mutableStateOf("0") }
    var distanceInput by remember { mutableStateOf("") }
    var durationInput by remember { mutableStateOf("") }
    var originInput by remember { mutableStateOf("") }
    var destInput by remember { mutableStateOf("") }
    var notesInput by remember { mutableStateOf("") }
    var isCalculatingRoute by remember { mutableStateOf(false) }
    var routeInfo by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightNavy,
        title = { Text("Nova Corrida", color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Plataforma", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        RidePlatform.UBER,
                        RidePlatform.NINE_NINE,
                        RidePlatform.INDRIVE,
                        RidePlatform.LAMOVE,
                        RidePlatform.RAPIDOC,
                        RidePlatform.URBAN66,
                        RidePlatform.URBANO,
                        RidePlatform.PARTICULAR
                    ).forEach { p ->
                        FilterChip(
                            selected = selectedPlatform == p,
                            onClick = { selectedPlatform = p },
                            label = { Text(p.displayName, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RodaYellow,
                                selectedLabelColor = MidnightBg,
                                containerColor = CardNavy,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CaptureSource.entries.forEach { src ->
                        FilterChip(
                            selected = selectedSource == src,
                            onClick = { selectedSource = src },
                            label = { Text(src.displayName, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RodaPurple,
                                selectedLabelColor = TextPrimary,
                                containerColor = CardNavy,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = grossInput,
                        onValueChange = { grossInput = it; error = null },
                        label = { Text("Valor (R$)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("ride_gross_input"),
                        colors = rideFieldColors()
                    )
                    OutlinedTextField(
                        value = feeInput,
                        onValueChange = { feeInput = it; error = null },
                        label = { Text("Taxa app (R$)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = rideFieldColors()
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pickupInput,
                        onValueChange = { pickupInput = it; error = null },
                        label = { Text("Desloc. (km)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = rideFieldColors()
                    )
                    OutlinedTextField(
                        value = distanceInput,
                        onValueChange = { distanceInput = it; error = null },
                        label = { Text("Viagem (km)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("ride_distance_input"),
                        colors = rideFieldColors()
                    )
                    OutlinedTextField(
                        value = durationInput,
                        onValueChange = { durationInput = it; error = null },
                        label = { Text("Min") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.8f).testTag("ride_duration_input"),
                        colors = rideFieldColors()
                    )
                }

                OutlinedTextField(
                    value = originInput,
                    onValueChange = { originInput = it; routeInfo = null },
                    label = { Text("Origem A (rua / bairro)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("ride_origin_input"),
                    colors = rideFieldColors()
                )
                OutlinedTextField(
                    value = destInput,
                    onValueChange = { destInput = it; routeInfo = null },
                    label = { Text("Destino B (rua / bairro)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("ride_destination_input"),
                    colors = rideFieldColors()
                )

                if (onCalculateRoute != null) {
                    OutlinedButton(
                        onClick = {
                            if (isCalculatingRoute) return@OutlinedButton
                            error = null
                            routeInfo = null
                            scope.launch {
                                isCalculatingRoute = true
                                when (val res = onCalculateRoute(originInput, destInput)) {
                                    is RouteCalculationResult.Success -> {
                                        distanceInput = "%.2f".format(res.distanceKm).replace('.', ',')
                                        durationInput = res.durationMinutes.toString()
                                        routeInfo = "Rota extraída (${res.providerLabel}): ${RodaFormatters.km(res.distanceKm)} • ${RodaFormatters.durationMinutes(res.durationMinutes)}"
                                    }
                                    is RouteCalculationResult.Error -> {
                                        error = res.message
                                    }
                                }
                                isCalculatingRoute = false
                            }
                        },
                        enabled = !isCalculatingRoute && originInput.isNotBlank() && destInput.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("ride_dialog_calc_route_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, RodaPurpleBorder)
                    ) {
                        if (isCalculatingRoute) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = RodaYellow, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Calculando A → B...", color = TextPrimary)
                        } else {
                            Icon(Icons.Filled.Route, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Calcular km e min (Rota A→B)", color = RodaYellow)
                        }
                    }
                    routeInfo?.let { info ->
                        Text(info, style = MaterialTheme.typography.labelSmall, color = ProfitGreen)
                    }
                }

                OutlinedTextField(
                    value = notesInput,
                    onValueChange = { notesInput = it },
                    label = { Text("Observação (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = rideFieldColors()
                )

                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = AlertRed)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val gross = grossInput.replace(',', '.').toDoubleOrNull()
                    val fee = feeInput.replace(',', '.').toDoubleOrNull() ?: 0.0
                    val pickup = pickupInput.replace(',', '.').toDoubleOrNull() ?: 0.0
                    val dist = distanceInput.replace(',', '.').toDoubleOrNull() ?: 0.0
                    val mins = durationInput.toIntOrNull() ?: 0
                    when {
                        gross == null || gross <= 0.0 -> error = "Informe um valor válido."
                        fee < 0.0 || fee > gross -> error = "Taxa inválida para o valor informado."
                        else -> onConfirm(selectedPlatform, gross, fee, pickup, dist, mins, originInput, destInput, selectedSource, notesInput)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg),
                modifier = Modifier.testTag("ride_save_button")
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OfferReaderAndSimulatorDialog(
    onParseRawText: (String) -> Unit,
    onSimulateWithAutoGates: ((String, String?) -> Unit)? = null,
    onSimulateStructured: (RidePlatform, Double, Double, Double, Int, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var useRawMode by remember { mutableStateOf(true) }
    var selectedPackageHint by remember { mutableStateOf<String?>("com.ubercab.driver") }
    var rawText by remember {
        mutableStateOf(
            "UberX\nR$ 18,50\n1,2 km até passageiro\n5,8 km • 14 min\nOrigem: Av. Brasil - Nova Brasília\nDestino: Rua Amazonas - Centro\nAceitar"
        )
    }
    var platform by remember { mutableStateOf(RidePlatform.UBER) }
    var fareInput by remember { mutableStateOf("18,50") }
    var pickupInput by remember { mutableStateOf("1,2") }
    var tripInput by remember { mutableStateOf("5,8") }
    var minsInput by remember { mutableStateOf("14") }
    var originInput by remember { mutableStateOf("Av. Brasil - Nova Brasília") }
    var destInput by remember { mutableStateOf("Rua Amazonas - Centro") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightNavy,
        title = { Text("Leitor Origem/Destino & Semáforo", color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = useRawMode,
                        onClick = { useRawMode = true },
                        label = { Text("Texto capturado") }
                    )
                    FilterChip(
                        selected = !useRawMode,
                        onClick = { useRawMode = false },
                        label = { Text("Campos manuais") }
                    )
                }

                if (useRawMode) {
                    Text(
                        "Modelos rápidos (7 apps + 3 gates anti-falso-positivo):",
                        style = MaterialTheme.typography.labelSmall,
                        color = RodaYellow
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = selectedPackageHint == "com.ubercab.driver" && rawText.contains("UberX"),
                            onClick = {
                                selectedPackageHint = "com.ubercab.driver"
                                rawText = "UberX\nR$ 18,50\n1,2 km até passageiro\n5,8 km • 14 min\nOrigem: Av. Brasil - Nova Brasília\nDestino: Rua Amazonas - Centro\nAceitar"
                            },
                            label = { Text("UberX", style = MaterialTheme.typography.labelSmall) }
                        )
                        FilterChip(
                            selected = selectedPackageHint == "br.com.devbase.rapidocar.prestador",
                            onClick = {
                                selectedPackageHint = "br.com.devbase.rapidocar.prestador"
                                rawText = "R$\n17,02 (Motorista)\n800 m até local de partida\n5,2 km até destino\n5,9 km | 13 min\nAceitar Corrida"
                            },
                            label = { Text("RápidoCar", style = MaterialTheme.typography.labelSmall) }
                        )
                        FilterChip(
                            selected = selectedPackageHint == "com.taxis99",
                            onClick = {
                                selectedPackageHint = "com.taxis99"
                                rawText = "99Pop\nR$ 15,80\n4,5 km\nAv. Marechal Rondon - Centro\nAceitar"
                            },
                            label = { Text("Sem ETA (30 km/h)", style = MaterialTheme.typography.labelSmall) }
                        )
                        FilterChip(
                            selected = rawText.contains("Chegou ao local de embarque"),
                            onClick = {
                                selectedPackageHint = "com.ubercab.driver"
                                rawText = "Em corrida\nChegou ao local de embarque\nIniciar viagem\nR$ 22,00\n5,0 km"
                            },
                            label = { Text("Gate Pós-Aceite", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    OutlinedTextField(
                        value = rawText,
                        onValueChange = { rawText = it },
                        label = { Text("Texto da oferta (nós separados por linha)") },
                        minLines = 4,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth().testTag("offer_raw_text_input"),
                        colors = rideFieldColors()
                    )
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            RidePlatform.UBER,
                            RidePlatform.NINE_NINE,
                            RidePlatform.INDRIVE,
                            RidePlatform.LAMOVE,
                            RidePlatform.RAPIDOC,
                            RidePlatform.URBAN66,
                            RidePlatform.URBANO
                        ).forEach { p ->
                            FilterChip(
                                selected = platform == p,
                                onClick = { platform = p },
                                label = { Text(p.displayName, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = fareInput,
                            onValueChange = { fareInput = it },
                            label = { Text("Valor (R$)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            colors = rideFieldColors()
                        )
                        OutlinedTextField(
                            value = minsInput,
                            onValueChange = { minsInput = it },
                            label = { Text("Min") },
                            singleLine = true,
                            modifier = Modifier.weight(0.7f),
                            colors = rideFieldColors()
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = pickupInput,
                            onValueChange = { pickupInput = it },
                            label = { Text("Embarque km") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            colors = rideFieldColors()
                        )
                        OutlinedTextField(
                            value = tripInput,
                            onValueChange = { tripInput = it },
                            label = { Text("Viagem km") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            colors = rideFieldColors()
                        )
                    }
                    OutlinedTextField(
                        value = originInput,
                        onValueChange = { originInput = it },
                        label = { Text("Origem") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = rideFieldColors()
                    )
                    OutlinedTextField(
                        value = destInput,
                        onValueChange = { destInput = it },
                        label = { Text("Destino (bairro)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = rideFieldColors()
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (useRawMode && onSimulateWithAutoGates != null) {
                    OutlinedButton(
                        onClick = { onSimulateWithAutoGates(rawText, selectedPackageHint) },
                        border = BorderStroke(1.dp, RodaPurpleBorder),
                        modifier = Modifier.testTag("offer_analyze_gates_button")
                    ) {
                        Text("Gates Auto", color = RodaPurple)
                    }
                }
                Button(
                    onClick = {
                        if (useRawMode) {
                            onParseRawText(rawText)
                        } else {
                            val fare = fareInput.replace(',', '.').toDoubleOrNull() ?: 0.0
                            val pickup = pickupInput.replace(',', '.').toDoubleOrNull() ?: 0.0
                            val trip = tripInput.replace(',', '.').toDoubleOrNull() ?: 0.0
                            val mins = minsInput.toIntOrNull() ?: 1
                            onSimulateStructured(platform, fare, pickup, trip, mins, originInput, destInput)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg),
                    modifier = Modifier.testTag("offer_analyze_button")
                ) {
                    Text("Avaliar no Semáforo")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Fechar", color = TextSecondary) }
        }
    )
}

@Composable
private fun RideDetailDialog(
    ride: RideEntity,
    onAcceptTouched: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val platformName = runCatching { RidePlatform.valueOf(ride.platform).displayName }.getOrDefault(ride.platform)
    val sourceName = runCatching { CaptureSource.valueOf(ride.captureSource).displayName }.getOrDefault(ride.captureSource)
    val totalKm = ride.distanceKm + ride.pickupDistanceKm
    val perKm = if (totalKm > 0.0) ride.netPlatformAmount / totalKm else null

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightNavy,
        title = { Text("Detalhamento • $platformName", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailRow("Status", if (ride.rideState == "TOCADA") "Tocada (oferta)" else "Aceita")
                DetailRow("Origem do registro", sourceName)
                DetailRow("Data / Hora", RodaFormatters.dateTime(ride.timestampMillis))
                HorizontalDivider(color = BorderNavy)
                DetailRow("Valor bruto", RodaFormatters.brl(ride.grossAmount))
                DetailRow("Taxa plataforma", RodaFormatters.brl(ride.platformFeeAmount))
                DetailRow("Rendimento líquido", RodaFormatters.brl(ride.netPlatformAmount))
                HorizontalDivider(color = BorderNavy)
                if (ride.pickupDistanceKm > 0.0) {
                    DetailRow("Deslocamento embarque", RodaFormatters.km(ride.pickupDistanceKm))
                }
                DetailRow("Distância viagem", RodaFormatters.km(ride.distanceKm))
                DetailRow("Tempo", RodaFormatters.durationMinutes(ride.durationMinutes))
                DetailRow("Rentabilidade", perKm?.let { "${RodaFormatters.brl(it)}/km" } ?: "--")
                DetailRow("Custo estimado", RodaFormatters.brl(ride.estimatedCostBrl))
                DetailRow("Lucro estimado", RodaFormatters.brl(ride.estimatedNetProfitBrl))
                if (ride.originText.isNotBlank() || ride.destinationText.isNotBlank()) {
                    HorizontalDivider(color = BorderNavy)
                    if (ride.originText.isNotBlank()) DetailRow("Origem", ride.originText)
                    if (ride.destinationText.isNotBlank()) DetailRow("Destino", ride.destinationText)
                    if (ride.destinationNeighborhood.isNotBlank()) {
                        DetailRow("Bairro", "${ride.destinationNeighborhood} (${ride.destinationRisk})")
                    }
                }
                if (ride.notes.isNotBlank()) {
                    HorizontalDivider(color = BorderNavy)
                    Text("Observação: ${ride.notes}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (ride.rideState == "TOCADA") {
                    Button(
                        onClick = onAcceptTouched,
                        colors = ButtonDefaults.buttonColors(containerColor = ProfitGreen, contentColor = MidnightBg)
                    ) {
                        Text("Aceitar")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Fechar", color = RodaYellow)
                }
            }
        },
        dismissButton = {
            // Corridas apenas tocadas ficam fixas no historico (nao podem ser
            // apagadas); so as corridas aceitas/confirmadas podem ser removidas.
            if (ride.rideState != "TOCADA") {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Excluir corrida", tint = AlertRed)
                }
            }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextMuted)
        Text(
            value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun rideFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = RodaYellow,
    unfocusedBorderColor = RodaPurpleBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary
)
