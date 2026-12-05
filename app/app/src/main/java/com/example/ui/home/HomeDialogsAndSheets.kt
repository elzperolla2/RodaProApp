package com.example.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalCarWash
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.TireRepair
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ExpenseCategory
import com.example.data.local.ExpenseEntity
import com.example.data.local.FuelingEntity
import com.example.data.local.JourneyEntity
import com.example.data.local.JourneyStatus
import com.example.domain.journey.OdometerInput
import com.example.data.local.NotificationEntity
import com.example.ui.components.RodaFormatters
import com.example.ui.components.RodaNorteCard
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

@Composable
fun StartJourneyDialog(
    lastOdometer: Double?,
    gpsEnabled: Boolean,
    hasLocationPermission: Boolean,
    isLocationProviderEnabled: Boolean = true,
    onRequestLocationPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit = {},
    onConfirm: (initialOdometerKm: Double, trackWithGps: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var odoInput by remember {
        mutableStateOf(lastOdometer?.let { "%.1f".format(it).replace(',', '.') } ?: "")
    }
    var trackWithGps by remember { mutableStateOf(gpsEnabled) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightNavy,
        title = { Text("Abrir Jornada do Dia", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Informe o odômetro inicial do painel. Você pode monitorar os km ao vivo via GPS e também atualizar o km manual a qualquer hora.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = odoInput,
                    onValueChange = { odoInput = it; error = null },
                    label = { Text("Odômetro atual do veículo (km)") },
                    placeholder = { Text("Ex: 45200") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = error != null,
                    modifier = Modifier.fillMaxWidth().testTag("start_journey_odometer_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RodaYellow,
                        unfocusedBorderColor = RodaPurpleBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )

                // Seletor rápido: GPS + Manual ou Somente Manual
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = trackWithGps,
                        onClick = { trackWithGps = true },
                        label = { Text("GPS + Manual", maxLines = 1, fontSize = 11.sp) },
                        modifier = Modifier.weight(1f).testTag("start_journey_mode_gps"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ProfitGreen,
                            selectedLabelColor = MidnightBg,
                            containerColor = CardNavy,
                            labelColor = TextSecondary
                        )
                    )
                    FilterChip(
                        selected = !trackWithGps,
                        onClick = { trackWithGps = false },
                        label = { Text("Só Manual", maxLines = 1, fontSize = 11.sp) },
                        modifier = Modifier.weight(1f).testTag("start_journey_mode_manual"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = RodaYellow,
                            selectedLabelColor = MidnightBg,
                            containerColor = CardNavy,
                            labelColor = TextSecondary
                        )
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MidnightBg,
                    border = BorderStroke(
                        1.dp,
                        when {
                            !trackWithGps -> BorderNavy
                            hasLocationPermission && isLocationProviderEnabled -> ProfitGreen.copy(alpha = 0.55f)
                            else -> AlertAmber.copy(alpha = 0.6f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                Icons.Filled.GpsFixed,
                                contentDescription = null,
                                tint = when {
                                    !trackWithGps -> TextMuted
                                    hasLocationPermission && isLocationProviderEnabled -> ProfitGreen
                                    else -> AlertAmber
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when {
                                    !trackWithGps -> "Modo somente odômetro manual selecionado"
                                    !hasLocationPermission -> "Permita o GPS para contabilizar km automaticamente"
                                    !isLocationProviderEnabled -> "GPS do celular está desligado no sistema"
                                    else -> "GPS pronto! Vai contabilizar km e velocidade ao vivo"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        if (trackWithGps && !hasLocationPermission) {
                            TextButton(
                                onClick = onRequestLocationPermission,
                                modifier = Modifier.testTag("start_journey_grant_gps_button")
                            ) {
                                Text("Permitir", color = RodaYellow, fontWeight = FontWeight.Bold)
                            }
                        } else if (trackWithGps && !isLocationProviderEnabled) {
                            TextButton(onClick = onOpenLocationSettings) {
                                Text("Ligar", color = RodaYellow, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = AlertRed)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = OdometerInput.parseKm(odoInput)
                    if (parsed == null) {
                        error = "Informe a quilometragem atual válida em km."
                    } else {
                        val validation = OdometerInput.validateInitialKm(parsed)
                        if (validation != null) {
                            error = validation
                        } else {
                            onConfirm(parsed, trackWithGps)
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg),
                modifier = Modifier.testTag("start_journey_confirm_button")
            ) {
                Text("Abrir Dia", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        }
    )
}

@Composable
fun UpdateManualOdometerDialog(
    startOdometerKm: Double,
    currentManualKm: Double,
    gpsDistanceKm: Double,
    onConfirm: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    val suggestedOdo = startOdometerKm + maxOf(currentManualKm, gpsDistanceKm)
    var odoInput by remember {
        mutableStateOf("%.1f".format(suggestedOdo).replace(',', '.'))
    }
    var error by remember { mutableStateOf<String?>(null) }

    val parsed = OdometerInput.parseKm(odoInput)
    val previewDelta = if (parsed != null && parsed >= startOdometerKm) parsed - startOdometerKm else null

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightNavy,
        title = { Text("Atualizar Km Manual", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Odômetro inicial: ${RodaFormatters.km(startOdometerKm)}  •  GPS: +${RodaFormatters.km(gpsDistanceKm)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = odoInput,
                    onValueChange = { odoInput = it; error = null },
                    label = { Text("Odômetro atual do painel (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = error != null,
                    modifier = Modifier.fillMaxWidth().testTag("manual_odometer_checkpoint_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RodaYellow,
                        unfocusedBorderColor = RodaPurpleBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                if (previewDelta != null) {
                    Text(
                        "Km manual computado neste turno: +${RodaFormatters.km(previewDelta)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = ProfitGreen
                    )
                }
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = AlertRed)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val value = OdometerInput.parseKm(odoInput)
                    val distanceError = value
                        ?.takeIf { it >= startOdometerKm }
                        ?.let { OdometerInput.validateShiftDistanceKm(it - startOdometerKm) }
                    if (value == null || value < startOdometerKm) {
                        error = "Informe um valor >= ${RodaFormatters.km(startOdometerKm)}."
                    } else if (distanceError != null) {
                        error = distanceError
                    } else {
                        onConfirm(value)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg),
                modifier = Modifier.testTag("manual_odometer_checkpoint_confirm")
            ) {
                Text("Salvar Km", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegisterExpenseDialog(
    onConfirm: (ExpenseCategory, Double, String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf(ExpenseCategory.CAFE_LANCHE) }
    var amountInput by remember { mutableStateOf("") }
    var descriptionInput by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightNavy,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = RodaYellow)
                Text("Adicionar Gasto do Dia", color = TextPrimary, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Descontado automaticamente do seu lucro real de hoje (café, lanche, pneu, lavagem, manutenção).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExpenseCategory.entries.forEach { cat ->
                        val active = selectedCategory == cat
                        FilterChip(
                            selected = active,
                            onClick = { selectedCategory = cat },
                            leadingIcon = {
                                Icon(
                                    imageVector = expenseCategoryIcon(cat),
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = { Text(cat.displayName, fontSize = 11.sp, maxLines = 1) },
                            modifier = Modifier.testTag("expense_cat_${cat.name.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RodaYellow,
                                selectedLabelColor = MidnightBg,
                                selectedLeadingIconColor = MidnightBg,
                                containerColor = CardNavy,
                                labelColor = TextSecondary,
                                iconColor = TextMuted
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it; error = null },
                    label = { Text("Valor gasto (R$)") },
                    placeholder = { Text("Ex: 15,00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = error != null,
                    modifier = Modifier.fillMaxWidth().testTag("expense_amount_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RodaYellow,
                        unfocusedBorderColor = RodaPurpleBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )

                // Atalhos rápidos de valores comuns
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("8", "15", "25", "50", "100").forEach { preset ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MidnightBg,
                            border = BorderStroke(1.dp, BorderNavy),
                            onClick = { amountInput = preset; error = null },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "R$$preset",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = RodaYellow,
                                modifier = Modifier.padding(vertical = 6.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = descriptionInput,
                    onValueChange = { descriptionInput = it },
                    label = { Text("Descrição (opcional)") },
                    placeholder = { Text("Ex: Café com pão de queijo, calibragem...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_description_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RodaYellow,
                        unfocusedBorderColor = RodaPurpleBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )

                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = AlertRed)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val value = amountInput.replace(',', '.').toDoubleOrNull()
                    if (value == null || value <= 0.0) {
                        error = "Informe um valor válido maior que zero."
                    } else {
                        onConfirm(selectedCategory, value, descriptionInput)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg),
                modifier = Modifier.testTag("expense_save_button")
            ) {
                Text("Salvar Gasto", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        }
    )
}

@Composable
fun ExpensesHistorySheetContent(
    expenses: List<ExpenseEntity>,
    onAddExpenseClick: () -> Unit,
    onDeleteExpense: (Long) -> Unit
) {
    val total = expenses.sumOf { it.amountBrl }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .testTag("expenses_history_sheet")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Gastos do Motorista", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Text(
                    text = "Total registrado: ${RodaFormatters.brl(total)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AlertRed
                )
            }
            Button(
                onClick = onAddExpenseClick,
                colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("+ Novo", fontWeight = FontWeight.Bold)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        if (expenses.isEmpty()) {
            Text(
                "Nenhum gasto extra lançado ainda. Use o botão acima ou o botão flutuante (+) para registrar café, lanche, pneu ou manutenção.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
                modifier = Modifier.padding(bottom = 28.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.height(340.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(expenses, key = { it.id }) { exp ->
                    val cat = runCatching { ExpenseCategory.valueOf(exp.category) }
                        .getOrDefault(ExpenseCategory.OUTROS)
                    RodaNorteCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = AlertRed.copy(alpha = 0.16f),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = expenseCategoryIcon(cat),
                                            contentDescription = null,
                                            tint = Color(0xFFFF7A8A),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = exp.description.ifBlank { cat.displayName },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "${cat.displayName} • ${RodaFormatters.dateTime(exp.timestampMillis)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "-${RodaFormatters.brl(exp.amountBrl)}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = AlertRed
                                )
                                IconButton(
                                    onClick = { onDeleteExpense(exp.id) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = "Excluir gasto",
                                        tint = TextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

fun expenseCategoryIcon(category: ExpenseCategory): ImageVector = when (category) {
    ExpenseCategory.CAFE_LANCHE -> Icons.Filled.LocalCafe
    ExpenseCategory.AGUA_LAVAGEM -> Icons.Filled.LocalCarWash
    ExpenseCategory.PNEUS -> Icons.Filled.TireRepair
    ExpenseCategory.MANUTENCAO -> Icons.Filled.Build
    ExpenseCategory.PEDAGIO_ESTAC -> Icons.Filled.LocalParking
    ExpenseCategory.OUTROS -> Icons.Filled.ReceiptLong
}

@Composable
fun FinishJourneyDialog(
    startOdometerKm: Double,
    gpsDistanceKm: Double,
    gpsPointsCount: Int,
    onConfirm: (useGpsDistance: Boolean, manualFinalOdometerKm: Double?) -> Unit,
    onDismiss: () -> Unit
) {
    var useGps by remember { mutableStateOf(gpsDistanceKm > 0.0) }
    var odoInput by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val estimatedGpsFinal = startOdometerKm + gpsDistanceKm
    val parsedManual = OdometerInput.parseKm(odoInput)
    val kmPreview = if (useGps) {
        gpsDistanceKm
    } else if (parsedManual != null && parsedManual >= startOdometerKm) {
        parsedManual - startOdometerKm
    } else {
        null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightNavy,
        title = { Text("Encerrar Jornada", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Odômetro inicial: ${RodaFormatters.km(startOdometerKm)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = useGps,
                        onClick = { useGps = true; error = null },
                        label = { Text("Usar GPS (${RodaFormatters.km(gpsDistanceKm)})") },
                        modifier = Modifier.weight(1f).testTag("finish_journey_mode_gps"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ProfitGreen,
                            selectedLabelColor = MidnightBg,
                            containerColor = CardNavy,
                            labelColor = TextSecondary
                        )
                    )
                    FilterChip(
                        selected = !useGps,
                        onClick = { useGps = false; error = null },
                        label = { Text("Digitar km manual") },
                        modifier = Modifier.weight(1f).testTag("finish_journey_mode_manual"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = RodaYellow,
                            selectedLabelColor = MidnightBg,
                            containerColor = CardNavy,
                            labelColor = TextSecondary
                        )
                    )
                }

                if (useGps) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MidnightBg,
                        border = BorderStroke(1.dp, ProfitGreen.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                            Text(
                                "Distância gravada pelo GPS: ${RodaFormatters.km(gpsDistanceKm)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = ProfitGreen
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Odômetro final estimado: ${RodaFormatters.km(estimatedGpsFinal)} ($gpsPointsCount pontos GPS)",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = odoInput,
                        onValueChange = { odoInput = it; error = null },
                        label = { Text("Quilometragem final (km)") },
                        placeholder = {
                            if (gpsDistanceKm > 0.0) {
                                Text("Sugestão GPS: ${"%.1f".format(estimatedGpsFinal)}")
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        isError = error != null,
                        modifier = Modifier.fillMaxWidth().testTag("finish_journey_odometer_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RodaYellow,
                            unfocusedBorderColor = RodaPurpleBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )
                }

                if (kmPreview != null) {
                    Text(
                        "Total rodado na jornada: ${RodaFormatters.km(kmPreview)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ProfitGreen
                    )
                }
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = AlertRed)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (useGps) {
                        onConfirm(true, null)
                    } else {
                        val parsed = OdometerInput.parseKm(odoInput)
                        val validation = parsed
                            ?.takeIf { it >= startOdometerKm }
                            ?.let { OdometerInput.validateShiftDistanceKm(it - startOdometerKm) }
                        if (parsed == null || parsed < startOdometerKm) {
                            error = "Informe uma quilometragem >= ${RodaFormatters.km(startOdometerKm)}."
                        } else if (validation != null) {
                            error = validation
                        } else {
                            onConfirm(false, parsed)
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = AlertRed, contentColor = TextPrimary),
                modifier = Modifier.testTag("finish_journey_confirm_button")
            ) {
                Text("Encerrar e Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterFuelingDialog(
    isElectricDefault: Boolean = false,
    defaultOdometerKm: Double? = null,
    onConfirm: (Double, Double, Double?, String, String, Long, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var pricePerUnitInput by remember { mutableStateOf("") }
    var totalPaidInput by remember { mutableStateOf("") }
    var litersInput by remember { mutableStateOf("") }
    var litersEdited by remember { mutableStateOf(false) }
    var odometerInput by remember {
        mutableStateOf(defaultOdometerKm?.let { "%.1f".format(it).replace(',', '.') } ?: "")
    }
    var stationInput by remember { mutableStateOf("") }
    val fuelTypes = listOf(
        "Gasolina Comum",
        "Gasolina Aditivada",
        "Etanol",
        "Diesel S10",
        "Recarga AC (EV - kWh)",
        "Recarga DC Rápida (EV - kWh)"
    )
    var selectedFuel by remember {
        mutableStateOf(if (isElectricDefault) "Recarga AC (EV - kWh)" else fuelTypes.first())
    }
    var fuelDropdownExpanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val isElectricCharge = selectedFuel.contains("kWh", ignoreCase = true) ||
        selectedFuel.contains("EV", ignoreCase = true)
    val pricePerUnitVal = pricePerUnitInput.replace(',', '.').toDoubleOrNull()
    val paidVal = totalPaidInput.replace(',', '.').toDoubleOrNull()
    val litersVal = litersInput.replace(',', '.').toDoubleOrNull()
    val computedLiters = com.example.domain.financial.FuelingMath.amountFromTotalAndUnitPrice(
        totalPaidBrl = paidVal ?: 0.0,
        unitPriceBrl = pricePerUnitVal ?: 0.0
    )
    val unit = if (isElectricCharge) "kWh" else "L"
    val computedUnitPrice = if (litersVal != null && litersVal > 0.0 && (paidVal ?: 0.0) > 0.0) {
        paidVal!! / litersVal
    } else {
        null
    }

    LaunchedEffect(computedLiters) {
        if (!litersEdited && computedLiters != null) {
            litersInput = "%.2f".format(computedLiters).replace('.', ',')
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightNavy,
        title = {
            Text(
                if (isElectricCharge) "Registrar Recarga EV" else "Registrar Abastecimento",
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExposedDropdownMenuBox(
                    expanded = fuelDropdownExpanded,
                    onExpandedChange = { fuelDropdownExpanded = !fuelDropdownExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedFuel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Energia / Combustível") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = fuelDropdownExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RodaYellow,
                            unfocusedBorderColor = RodaPurpleBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )
                    ExposedDropdownMenu(
                        expanded = fuelDropdownExpanded,
                        onDismissRequest = { fuelDropdownExpanded = false },
                        containerColor = CardNavy
                    ) {
                        fuelTypes.forEach { fuel ->
                            DropdownMenuItem(
                                text = { Text(fuel, color = TextPrimary) },
                                onClick = {
                                    selectedFuel = fuel
                                    fuelDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pricePerUnitInput,
                        onValueChange = { pricePerUnitInput = it; error = null },
                        label = {
                            Text(
                                if (isElectricCharge) "Preço por kWh (opcional)" else "Preço por litro (opcional)",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("fueling_price_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RodaYellow,
                            unfocusedBorderColor = RodaPurpleBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )
                    OutlinedTextField(
                        value = totalPaidInput,
                        onValueChange = { totalPaidInput = it; error = null },
                        label = {
                            Text(
                                "Valor pago (R$)",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("fueling_total_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RodaYellow,
                            unfocusedBorderColor = RodaPurpleBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )
                }

                OutlinedTextField(
                    value = litersInput,
                    onValueChange = {
                        litersInput = it
                        litersEdited = true
                        error = null
                    },
                    label = {
                        Text(
                            text = if (isElectricCharge) "kWh abastecidos" else "Litros abastecidos",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    placeholder = { Text("Calculado automático") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("fueling_liters_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RodaYellow,
                        unfocusedBorderColor = RodaPurpleBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )

                if (computedUnitPrice != null) {
                    Text(
                        text = "Preço calculado: R$ ${"%.2f".format(computedUnitPrice).replace('.', ',')}/$unit",
                        style = MaterialTheme.typography.labelMedium,
                        color = ProfitGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (computedLiters != null) {
                    Text(
                        text = "Quantidade calculada: ${"%.2f".format(computedLiters).replace('.', ',')} $unit",
                        style = MaterialTheme.typography.labelMedium,
                        color = ProfitGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedTextField(
                    value = odometerInput,
                    onValueChange = { odometerInput = it; error = null },
                    label = { Text("Odômetro atual (km, opcional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("fueling_odometer_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RodaYellow,
                        unfocusedBorderColor = RodaPurpleBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )

                OutlinedTextField(
                    value = stationInput,
                    onValueChange = { stationInput = it },
                    label = { Text(if (isElectricCharge) "Eletroposto / Local (opcional)" else "Posto (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RodaYellow,
                        unfocusedBorderColor = RodaPurpleBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )

                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = AlertRed)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val paid = totalPaidInput.replace(',', '.').toDoubleOrNull()
                    val liters = litersInput.replace(',', '.').toDoubleOrNull()
                        ?: computedLiters
                    when {
                        paid == null || paid <= 0.0 -> error = "Informe o valor pago."
                        liters == null || liters <= 0.0 ->
                            error = if (isElectricCharge) {
                                "Informe os kWh abastecidos (ou o preço por kWh)."
                            } else {
                                "Informe os litros abastecidos (ou o preço por litro)."
                            }
                        else -> onConfirm(
                            liters,
                            paid,
                            odometerInput.replace(',', '.').toDoubleOrNull(),
                            selectedFuel,
                            stationInput,
                            System.currentTimeMillis(),
                            isElectricCharge
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg),
                modifier = Modifier.testTag("fueling_save_button")
            ) {
                Text("Confirmar e lançar em Gastos")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        }
    )
}

@Composable
fun JourneyHistorySheetContent(
    journeys: List<JourneyEntity>,
    onCorrectJourney: ((JourneyEntity) -> Unit)? = null
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text("Histórico de Jornadas", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        Spacer(modifier = Modifier.height(12.dp))
        if (journeys.isEmpty()) {
            Text(
                "Nenhuma jornada registrada até o momento.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
                modifier = Modifier.padding(bottom = 28.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.height(320.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(journeys, key = { it.id }) { j ->
                    RodaNorteCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                RodaFormatters.dateTime(j.startedAtMillis),
                                style = MaterialTheme.typography.labelMedium,
                                color = RodaYellow
                            )
                            Text(
                                j.status,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (j.status == JourneyStatus.FINISHED.name) ProfitGreen else AlertAmber
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Inicial: ${RodaFormatters.km(j.startOdometerKm)}  •  Final: ${
                                j.endOdometerKm?.let { RodaFormatters.km(it) } ?: "Em aberto"
                            }",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        val shownDist = maxOf(j.distanceKm, j.gpsDistanceKm)
                        if (shownDist > 0.0) {
                            Text(
                                "Rodado: ${RodaFormatters.km(shownDist)} (${j.distanceSource})",
                                style = MaterialTheme.typography.titleSmall,
                                color = ProfitGreen
                            )
                        }
                        if (j.status == JourneyStatus.FINISHED.name && onCorrectJourney != null) {
                            TextButton(
                                onClick = { onCorrectJourney.invoke(j) },
                                modifier = Modifier.testTag("journey_correct_odometer_${j.id}")
                            ) {
                                Text("Corrigir km do turno", color = RodaYellow, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/**
 * Corrige os odometros de um turno ja encerrado. Usado quando o dia foi aberto
 * com km errado e o painel ficou com distancia/custos absurdos.
 */
@Composable
fun CorrectJourneyOdometerDialog(
    journey: JourneyEntity,
    onConfirm: (startOdometerKm: Double, endOdometerKm: Double) -> Unit,
    onDismiss: () -> Unit
) {
    var startInput by remember {
        mutableStateOf("%.1f".format(journey.startOdometerKm).replace(',', '.'))
    }
    var endInput by remember {
        mutableStateOf(journey.endOdometerKm?.let { "%.1f".format(it).replace(',', '.') } ?: "")
    }
    var error by remember { mutableStateOf<String?>(null) }

    val startParsed = OdometerInput.parseKm(startInput)
    val endParsed = OdometerInput.parseKm(endInput)
    val distance = if (startParsed != null && endParsed != null && endParsed >= startParsed) {
        endParsed - startParsed
    } else {
        null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightNavy,
        title = { Text("Corrigir Odômetro do Turno", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Use quando o turno foi aberto com o km errado. A distância e os custos do turno são recalculados; nada é apagado do histórico.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = startInput,
                    onValueChange = { startInput = it; error = null },
                    label = { Text("Odômetro inicial (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = error != null,
                    modifier = Modifier.fillMaxWidth().testTag("correct_journey_start_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RodaYellow,
                        unfocusedBorderColor = RodaPurpleBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                OutlinedTextField(
                    value = endInput,
                    onValueChange = { endInput = it; error = null },
                    label = { Text("Odômetro final (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = error != null,
                    modifier = Modifier.fillMaxWidth().testTag("correct_journey_end_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RodaYellow,
                        unfocusedBorderColor = RodaPurpleBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                if (distance != null) {
                    Text(
                        "Distância corrigida: ${RodaFormatters.km(distance)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = ProfitGreen
                    )
                }
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = AlertRed)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val start = OdometerInput.parseKm(startInput)
                    val end = OdometerInput.parseKm(endInput)
                    val startError = if (start == null) {
                        "Informe o odômetro inicial."
                    } else {
                        OdometerInput.validateInitialKm(start)
                    }
                    val distanceError = if (start != null && end != null && end >= start) {
                        OdometerInput.validateShiftDistanceKm(end - start)
                    } else {
                        null
                    }
                    when {
                        start == null || startError != null -> error = startError
                        end == null || end < start -> error =
                            "O odômetro final deve ser maior ou igual ao inicial."
                        distanceError != null -> error = distanceError
                        else -> onConfirm(start, end)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg),
                modifier = Modifier.testTag("correct_journey_confirm")
            ) {
                Text("Salvar Correção", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        }
    )
}

@Composable
fun FuelingHistorySheetContent(fuelings: List<FuelingEntity>) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text("Histórico de Abastecimentos & Recargas", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        Spacer(modifier = Modifier.height(12.dp))
        if (fuelings.isEmpty()) {
            Text(
                "Nenhum abastecimento ou recarga registrada.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
                modifier = Modifier.padding(bottom = 28.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.height(320.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(fuelings, key = { it.id }) { f ->
                    val unitSuffix = if (f.isElectricCharge) "/kWh" else "/L"
                    RodaNorteCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${f.fuelType}${if (f.stationName.isNotBlank()) " • ${f.stationName}" else ""}",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Text(
                                RodaFormatters.dateOnly(f.timestampMillis),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "${RodaFormatters.energyAmount(f.liters, f.isElectricCharge)}  •  Total: ${RodaFormatters.brl(f.totalPaid)}  •  ${RodaFormatters.brl(f.pricePerLiter)}$unitSuffix",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ProfitGreen
                        )
                        if (f.odometerKm != null) {
                            Text(
                                "Odômetro: ${RodaFormatters.km(f.odometerKm)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun NotificationsSheetContent(
    notifications: List<NotificationEntity>,
    onOpenMuralClick: () -> Unit = {}
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Notificações", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            TextButton(onClick = onOpenMuralClick) {
                Text("Abrir Mural", color = RodaYellow)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        if (notifications.isEmpty()) {
            Text(
                "Sem notificações no momento. Avisos enviados pela equipe RodaNorte aparecerão aqui.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
                modifier = Modifier.padding(bottom = 28.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.height(300.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(notifications, key = { it.id }) { n ->
                    RodaNorteCard {
                        Text(n.title, style = MaterialTheme.typography.titleSmall, color = RodaYellow)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(n.body, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(RodaFormatters.dateTime(n.createdAtMillis), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
