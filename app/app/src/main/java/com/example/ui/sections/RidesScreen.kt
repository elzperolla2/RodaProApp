package com.example.ui.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.network.RouteCalculationResult
import com.example.data.local.CaptureSource
import com.example.data.local.RideEntity
import com.example.data.local.RidePlatform
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.SmartRideAdvisor
import com.example.ui.components.RobotHardLockBanner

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
    var showAddRideDialog by remember { mutableStateOf(false) }
    var showOfferReaderDialog by remember { mutableStateOf(false) }
    var selectedRideDetail by remember { mutableStateOf<RideEntity?>(null) }
    var classifyTarget by remember { mutableStateOf<RideEntity?>(null) }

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
    val totalGross = remember(activeList) { activeList.sumOf { it.grossAmount } }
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("rides_screen"),
            contentPadding = PaddingValues(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                RidesCompactHeader(
                    totalDetected = touchedRides.size,
                    acceptedCount = registeredRides.size,
                    totalGrossBrl = totalGross,
                    baseline = smartBaseline,
                    onReaderClick = { showOfferReaderDialog = true }
                )
            }

            if (uiState.robotRuntime.isHardLocked) {
                item {
                    // Banner único, idêntico ao das outras telas (sem cor
                    // própria da Corridas, por especificação nova).
                    RobotHardLockBanner(
                        runtime = uiState.robotRuntime,
                        onUnlockClick = onUnlockRobot
                    )
                }
            }

            item {
                RidesSegmentedControl(
                    acceptedCount = registeredRides.size,
                    touchedCount = touchedRides.size,
                    acceptedSelected = selectedTab == RidesHistoryTab.REGISTRADAS,
                    onAcceptedClick = { selectedTab = RidesHistoryTab.REGISTRADAS },
                    onTouchedClick = { selectedTab = RidesHistoryTab.TOCADAS }
                )
            }

            if (activeList.isEmpty()) {
                item {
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
            } else {
                items(activeList, key = { it.id }) { ride ->
                    RideCompactRow(
                        ride = ride,
                        expanded = selectedRideDetail?.id == ride.id,
                        config = uiState.overlayRobotConfig,
                        baseline = smartBaseline,
                        onClick = { selectedRideDetail = ride }
                    )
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
        RideDetailsBottomSheet(
            ride = ride,
            config = uiState.overlayRobotConfig,
            baseline = smartBaseline,
            onDismiss = { selectedRideDetail = null },
            onAccept = {
                selectedRideDetail = null
                onAcceptTouchedRide(ride.id)
            },
            onClassify = { classifyTarget = ride },
            onDelete = {
                selectedRideDetail = null
                onDeleteRide(ride.id)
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
