package com.example.ui.sections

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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Route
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.network.AiOfferExtractionDto
import com.example.core.network.RouteCalculationResult
import com.example.data.local.CaptureSource
import com.example.data.local.RideEntity
import com.example.data.local.RidePlatform
import com.example.ui.components.RodaFormatters
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NightNavy
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun AddRideDialog(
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
        title = { Text("Nova Corrida", style = MaterialTheme.typography.titleLarge, color = TextPrimary) },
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CaptureSource.entries.forEach { src ->
                        FilterChip(
                            selected = selectedSource == src,
                            onClick = { selectedSource = src },
                            label = { Text(src.displayName, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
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
                        label = { Text("Desloc. km") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = rideFieldColors()
                    )
                    OutlinedTextField(
                        value = distanceInput,
                        onValueChange = { distanceInput = it; error = null },
                        label = { Text("Viagem km") },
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
                        modifier = Modifier.weight(1f).testTag("ride_duration_input"),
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
                modifier = Modifier.height(48.dp).testTag("ride_save_button")
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Cancelar", color = TextSecondary)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OfferReaderAndSimulatorDialog(
    onParseRawText: (String) -> Unit,
    onSimulateWithAutoGates: ((String, String?) -> Unit)? = null,
    onSimulateStructured: (RidePlatform, Double, Double, Double, Int, String, String) -> Unit,
    onAiExtract: (suspend (String) -> AiOfferExtractionDto?)? = null,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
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
    var aiLoading by remember { mutableStateOf(false) }
    var aiMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightNavy,
        title = { Text("Leitor Origem/Destino & Semáforo", style = MaterialTheme.typography.titleLarge, color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Seletor simétrico entre Texto Capturado e Campos Manuais
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MidnightBg)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (useRawMode) RodaPurple else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { useRawMode = true }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Texto capturado",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (useRawMode) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (useRawMode) TextPrimary else TextSecondary
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (!useRawMode) RodaPurple else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { useRawMode = false }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Campos manuais",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (!useRawMode) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (!useRawMode) TextPrimary else TextSecondary
                            )
                        }
                    }
                }

                if (useRawMode) {
                    Text(
                        "Modelos rápidos (6 apps + cadastro pelo painel + 3 gates anti-falso-positivo):",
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (onAiExtract == null || aiLoading) return@OutlinedButton
                                scope.launch {
                                    aiLoading = true
                                    aiMessage = null
                                    val extraction = onAiExtract(rawText)
                                    if (extraction == null) {
                                        aiMessage = "IA indisponível. O leitor local continua valendo."
                                    } else {
                                        val normalized = buildString {
                                            extraction.valor?.let {
                                                appendLine("R$ ${"%.2f".format(it).replace('.', ',')}")
                                            }
                                            extraction.pickupKm?.let {
                                                appendLine("${"%.1f".format(it).replace('.', ',')} km até local de partida")
                                            }
                                            extraction.tripKm?.let {
                                                appendLine("${"%.1f".format(it).replace('.', ',')} km até destino")
                                            }
                                            extraction.minutos?.let { appendLine("$it min") }
                                            if (extraction.origem.isNotBlank()) appendLine("Origem: ${extraction.origem}")
                                            if (extraction.destino.isNotBlank()) appendLine("Destino: ${extraction.destino}")
                                            if (extraction.bairroDestino.isNotBlank()) {
                                                appendLine("Bairro destino: ${extraction.bairroDestino}")
                                            }
                                            appendLine("Aceitar")
                                        }
                                        rawText = normalized.trim()
                                        aiMessage = buildString {
                                            append("IA extraiu")
                                            extraction.valor?.let { append(" • R$ ${"%.2f".format(it).replace('.', ',')}") }
                                            extraction.bairroDestino.takeIf { it.isNotBlank() }?.let {
                                                append(" • destino $it")
                                            }
                                            if (extraction.injecao) append(" • texto suspeito (injeção)")
                                            append(". Confira e toque em Avaliar.")
                                        }
                                    }
                                    aiLoading = false
                                }
                            },
                            enabled = onAiExtract != null && !aiLoading,
                            modifier = Modifier.testTag("offer_ai_extract_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (aiLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = RodaYellow
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text("Ler com IA", color = RodaYellow, maxLines = 1)
                        }
                    }
                    aiMessage?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (it.contains("indisponível")) AlertAmber else TextSecondary,
                            maxLines = 3
                        )
                    }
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
                            modifier = Modifier.weight(1f),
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
                        modifier = Modifier.height(48.dp).testTag("offer_analyze_gates_button")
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
                    modifier = Modifier.height(48.dp).testTag("offer_analyze_button")
                ) {
                    Text("Avaliar no Semáforo")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Fechar", color = TextSecondary)
            }
        }
    )
}

@Composable
internal fun RideDetailDialog(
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
        title = { Text("Detalhamento • $platformName", style = MaterialTheme.typography.titleLarge, color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailRow("Status", if (ride.rideState == "TOCADA") "Tocada (oferta)" else "Registrada")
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
                        colors = ButtonDefaults.buttonColors(containerColor = ProfitGreen, contentColor = MidnightBg),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Aceitar")
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Fechar", color = RodaYellow)
                }
            }
        },
        dismissButton = {
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = "Excluir corrida", tint = AlertRed)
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
