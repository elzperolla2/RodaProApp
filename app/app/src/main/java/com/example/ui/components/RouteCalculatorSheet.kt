package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.network.RouteCalculationResult
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaPurpleSubtle
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.example.service.SystemPermissionsHelper

data class RouteCalculatorUiState(
    val isCalculating: Boolean = false,
    val isDetectingOriginGps: Boolean = false,
    val detectedOriginAddress: String? = null,
    val result: RouteCalculationResult.Success? = null,
    val errorMessage: String? = null
)

@Composable
fun RouteCalculatorSheetContent(
    uiState: RouteCalculatorUiState,
    defaultCity: String,
    costPerKmBrl: Double?,
    onCalculate: (origin: String, destination: String) -> Unit,
    onClearResult: () -> Unit,
    onClose: () -> Unit,
    onDetectOriginViaGps: () -> Unit = {}
) {
    val context = LocalContext.current
    var originAddress by remember { mutableStateOf("") }
    var destinationAddress by remember { mutableStateOf("") }
    var estimatedFareInput by remember { mutableStateOf("") }

    androidx.compose.runtime.LaunchedEffect(uiState.detectedOriginAddress) {
        val detected = uiState.detectedOriginAddress
        if (!detected.isNullOrBlank()) {
            originAddress = detected
        }
    }

    val gpsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            onDetectOriginViaGps()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .testTag("route_calculator_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                QuickActionIconBadge(
                    icon = Icons.Filled.Route,
                    tint = Color(0xFF38BDF8),
                    size = 40.dp
                )
                Column {
                    Text(
                        text = "Calculadora de Rota A → B",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Text(
                        text = "Foco regional: $defaultCity • OpenStreetMap + OSRM",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF38BDF8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            TextButton(onClick = onClose) {
                Text("Fechar", color = TextSecondary)
            }
        }

        // Atalho GPS para puxar endereço atual + cidade automaticamente (ideal para cidades do interior)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = CardNavy,
            border = BorderStroke(1.dp, ProfitGreen.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Região foco: $defaultCity",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Puxe sua rua e cidade pelo GPS para busca regional precisa",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                TextButton(
                    onClick = {
                        if (SystemPermissionsHelper.hasLocationPermission(context)) {
                            onDetectOriginViaGps()
                        } else {
                            gpsPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    },
                    enabled = !uiState.isDetectingOriginGps,
                    modifier = Modifier.testTag("route_use_gps_button")
                ) {
                    if (uiState.isDetectingOriginGps) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), color = ProfitGreen, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.MyLocation, contentDescription = null, tint = ProfitGreen, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Usar GPS", color = ProfitGreen, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        HorizontalDivider(color = BorderNavy)

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = originAddress,
                    onValueChange = { originAddress = it },
                    label = { Text("Endereço A (Origem)") },
                    placeholder = { Text("Ex: Av. Brasil, Nova Brasília", color = TextMuted) },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.MyLocation,
                            contentDescription = null,
                            tint = ProfitGreen,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("route_origin_input"),
                    shape = RoundedCornerShape(14.dp),
                    colors = routeFieldColors()
                )
                OutlinedTextField(
                    value = destinationAddress,
                    onValueChange = { destinationAddress = it },
                    label = { Text("Endereço B (Destino)") },
                    placeholder = { Text("Ex: Av. Marechal Rondon, Centro", color = TextMuted) },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = RodaYellow,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("route_destination_input"),
                    shape = RoundedCornerShape(14.dp),
                    colors = routeFieldColors()
                )
            }

            IconButton(
                onClick = {
                    val temp = originAddress
                    originAddress = destinationAddress
                    destinationAddress = temp
                },
                modifier = Modifier
                    .size(48.dp)
                    .background(CardNavy, RoundedCornerShape(14.dp))
                    .testTag("route_swap_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.SwapVert,
                    contentDescription = "Inverter origem e destino",
                    tint = RodaPurple
                )
            }
        }

        OutlinedTextField(
            value = estimatedFareInput,
            onValueChange = { estimatedFareInput = it },
            label = { Text("Valor da corrida opcional (R$) para simular R$/km e lucro") },
            placeholder = { Text("Ex: 22,50", color = TextMuted) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("route_fare_input"),
            shape = RoundedCornerShape(14.dp),
            colors = routeFieldColors()
        )

        Button(
            onClick = { onCalculate(originAddress, destinationAddress) },
            enabled = !uiState.isCalculating && originAddress.isNotBlank() && destinationAddress.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("route_calculate_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = RodaYellow,
                contentColor = MidnightBg
            )
        ) {
            if (uiState.isCalculating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = MidnightBg,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Calculando rota viária...", style = MaterialTheme.typography.labelLarge)
            } else {
                Icon(Icons.Filled.Route, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Extrair Distância e Tempo", style = MaterialTheme.typography.labelLarge)
            }
        }

        uiState.errorMessage?.let { err ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = AlertRedContainer,
                border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.5f)),
                modifier = Modifier.testTag("route_error_banner")
            ) {
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        uiState.result?.let { route ->
            val fare = estimatedFareInput.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
            val perKm = if (fare != null && route.distanceKm > 0.0) fare / route.distanceKm else null
            val perHour = if (fare != null && route.durationMinutes > 0) {
                fare / (route.durationMinutes / 60.0)
            } else null
            val estimatedProfit = if (fare != null && costPerKmBrl != null) {
                fare - (route.distanceKm * costPerKmBrl)
            } else null

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("route_result_card"),
                shape = RoundedCornerShape(18.dp),
                color = CardNavy,
                border = BorderStroke(1.5.dp, ProfitGreen.copy(alpha = 0.65f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = ProfitGreenContainer
                        ) {
                            Text(
                                text = route.providerLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = ProfitGreen,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        TextButton(onClick = onClearResult) {
                            Text("Limpar", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            color = MidnightBg,
                            border = BorderStroke(1.dp, BorderNavy)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Route,
                                        contentDescription = null,
                                        tint = Color(0xFF38BDF8),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text("DISTÂNCIA", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                                Text(
                                    text = RodaFormatters.km(route.distanceKm),
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = Color(0xFF38BDF8)
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            color = MidnightBg,
                            border = BorderStroke(1.dp, BorderNavy)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.AccessTime,
                                        contentDescription = null,
                                        tint = RodaYellow,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text("TEMPO EST.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                                Text(
                                    text = RodaFormatters.durationMinutes(route.durationMinutes),
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = RodaYellow
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MidnightBg.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, BorderNavy)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "A: ${route.originLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "B: ${route.destinationLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (perKm != null && perHour != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = RodaPurpleSubtle.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("R$/km", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                    Text(
                                        RodaFormatters.brl(perKm),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = ProfitGreen
                                    )
                                }
                                Column {
                                    Text("R$/hora", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                    Text(
                                        RodaFormatters.brl(perHour),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color(0xFF38BDF8)
                                    )
                                }
                                estimatedProfit?.let { profit ->
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Lucro est.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                        Text(
                                            RodaFormatters.brl(profit),
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (profit >= 0.0) ProfitGreen else AlertRed
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
    }
}

@Composable
private fun routeFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = RodaYellow,
    unfocusedBorderColor = RodaPurpleBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = RodaYellow,
    unfocusedLabelColor = TextSecondary
)
