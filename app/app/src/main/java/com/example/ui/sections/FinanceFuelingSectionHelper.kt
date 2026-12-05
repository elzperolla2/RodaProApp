package com.example.ui.sections

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ExpenseEntity
import com.example.data.local.FuelingEntity
import com.example.ui.components.RodaFormatters
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

internal sealed interface GastosHistoryEntry {
    val sortTimestamp: Long

    data class ExtraExpense(val entity: ExpenseEntity) : GastosHistoryEntry {
        override val sortTimestamp: Long = entity.timestampMillis
    }

    data class Fueling(val entity: FuelingEntity) : GastosHistoryEntry {
        override val sortTimestamp: Long = entity.timestampMillis
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FinanceFuelingFormContent(
    isElectricVehicle: Boolean,
    defaultOdometerKm: Double?,
    onRegisterFueling: (
        litersOrKwh: Double,
        totalPaidBrl: Double,
        odometerKm: Double?,
        fuelType: String,
        stationName: String,
        isElectricCharge: Boolean
    ) -> Unit
) {
    val fuelTypes = remember(isElectricVehicle) {
        if (isElectricVehicle) listOf("Recarga EV", "Gasolina", "Etanol")
        else listOf("Gasolina", "Etanol", "Diesel", "GNV", "Recarga EV")
    }
    var selectedFuelType by rememberSaveable(isElectricVehicle) {
        mutableStateOf(if (isElectricVehicle) "Recarga EV" else "Gasolina")
    }
    var totalPaidInput by rememberSaveable { mutableStateOf("") }
    var volumeOrPriceInput by rememberSaveable { mutableStateOf("") }
    var stationInput by rememberSaveable { mutableStateOf("") }
    var odoInput by rememberSaveable(defaultOdometerKm) {
        mutableStateOf(defaultOdometerKm?.let { "%.0f".format(it) } ?: "")
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val isElectricSelected = selectedFuelType.contains("EV", ignoreCase = true)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            fuelTypes.forEach { fuel ->
                val active = selectedFuelType == fuel
                FilterChip(
                    selected = active,
                    onClick = { selectedFuelType = fuel },
                    leadingIcon = {
                        Icon(
                            imageVector = if (fuel.contains("EV", ignoreCase = true)) {
                                Icons.Filled.ElectricBolt
                            } else {
                                Icons.Filled.LocalGasStation
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(fuel, fontSize = 11.sp, maxLines = 1) },
                    modifier = Modifier.testTag("finance_fuel_type_${fuel.lowercase().replace(" ", "_")}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = RodaYellow,
                        selectedLabelColor = MidnightBg,
                        selectedLeadingIconColor = MidnightBg,
                        containerColor = MidnightBg,
                        labelColor = TextSecondary,
                        iconColor = TextMuted
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = active,
                        borderColor = BorderNavy,
                        selectedBorderColor = RodaYellow
                    )
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("50", "100", "150", "200").forEach { preset ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MidnightBg,
                    border = BorderStroke(1.dp, if (totalPaidInput == preset) RodaYellow else BorderNavy),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            totalPaidInput = preset
                            validationError = null
                        }
                        .testTag("finance_fuel_preset_$preset")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "R$ $preset",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = RodaYellow,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = totalPaidInput,
                onValueChange = {
                    totalPaidInput = it
                    validationError = null
                },
                label = { Text("Total Pago (R$)") },
                placeholder = { Text("Ex: 100,00") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                isError = validationError != null,
                modifier = Modifier
                    .weight(1f)
                    .testTag("finance_fueling_total_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RodaYellow,
                    unfocusedBorderColor = RodaPurpleBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedLabelColor = RodaYellow,
                    unfocusedLabelColor = TextMuted
                )
            )
            OutlinedTextField(
                value = volumeOrPriceInput,
                onValueChange = {
                    volumeOrPriceInput = it
                    validationError = null
                },
                label = { Text(if (isElectricSelected) "Preço kWh (R$)" else "Preço do Litro (R$)") },
                placeholder = { Text(if (isElectricSelected) "Ex: 1,45" else "Ex: 5,89") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("finance_fueling_liters_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RodaYellow,
                    unfocusedBorderColor = RodaPurpleBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedLabelColor = RodaYellow,
                    unfocusedLabelColor = TextMuted
                )
            )
        }

        // Preview calculado de litros/kWh
        val calcTotal = totalPaidInput.replace(',', '.').toDoubleOrNull() ?: 0.0
        val calcPrice = volumeOrPriceInput.replace(',', '.').toDoubleOrNull() ?: 0.0
        val computedLiters = com.example.domain.financial.FuelingMath.amountFromTotalAndUnitPrice(
            totalPaidBrl = calcTotal,
            unitPriceBrl = calcPrice
        )
        if (computedLiters != null) {
            val unitLabel = if (isElectricSelected) "kWh" else "L"
            Text(
                text = "Quantidade estimada: ${"%.2f".format(computedLiters).replace('.', ',')} $unitLabel (calculado automático)",
                style = MaterialTheme.typography.labelSmall,
                color = ProfitGreen
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = stationInput,
                onValueChange = { stationInput = it },
                label = { Text(if (isElectricSelected) "Eletroposto (opc.)" else "Posto (opcional)") },
                placeholder = { Text("Ex: Posto Shell") },
                singleLine = true,
                modifier = Modifier
                    .weight(1.1f)
                    .testTag("finance_fueling_station_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RodaYellow,
                    unfocusedBorderColor = RodaPurpleBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedLabelColor = RodaYellow,
                    unfocusedLabelColor = TextMuted
                )
            )
            OutlinedTextField(
                value = odoInput,
                onValueChange = { odoInput = it },
                label = { Text("Hodômetro km") },
                placeholder = { Text("Opcional") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .weight(0.9f)
                    .testTag("finance_fueling_odometer_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RodaYellow,
                    unfocusedBorderColor = RodaPurpleBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedLabelColor = RodaYellow,
                    unfocusedLabelColor = TextMuted
                )
            )
        }

        AnimatedVisibility(visible = validationError != null) {
            Text(
                text = validationError.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = AlertRed
            )
        }

        Button(
            onClick = {
                val total = totalPaidInput.replace(',', '.').toDoubleOrNull()
                val pricePerUnit = volumeOrPriceInput.replace(',', '.').toDoubleOrNull()
                val odo = odoInput.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
                if (total == null || total <= 0.0 || pricePerUnit == null || pricePerUnit <= 0.0) {
                    validationError = "Informe o valor total pago e o preço por ${if (isElectricSelected) "kWh" else "litro"}."
                } else {
                    val computedLiters = total / pricePerUnit
                    onRegisterFueling(
                        computedLiters,
                        total,
                        odo,
                        selectedFuelType,
                        stationInput.trim(),
                        isElectricSelected
                    )
                    totalPaidInput = ""
                    volumeOrPriceInput = ""
                    stationInput = ""
                    validationError = null
                }
            },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ProfitGreen,
                contentColor = MidnightBg
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("finance_fueling_save_button")
        ) {
            Icon(
                imageVector = if (isElectricSelected) Icons.Filled.ElectricBolt else Icons.Filled.LocalGasStation,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Confirmar e lançar em Gastos",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
            )
        }
    }
}

@Composable
internal fun FinanceFuelingHistoryRow(
    fueling: FuelingEntity,
    onDeleteFueling: (Long) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MidnightBg)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("finance_fueling_item_${fueling.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = AlertAmber.copy(alpha = 0.16f),
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (fueling.isElectricCharge) {
                        Icons.Filled.ElectricBolt
                    } else {
                        Icons.Filled.LocalGasStation
                    },
                    contentDescription = fueling.fuelType,
                    tint = AlertAmber,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = buildString {
                    append(fueling.fuelType)
                    if (fueling.stationName.isNotBlank()) {
                        append(" • ")
                        append(fueling.stationName)
                    }
                },
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val volUnit = if (fueling.isElectricCharge) "kWh" else "L"
            Text(
                text = "${"%.1f".format(fueling.liters)} $volUnit (${RodaFormatters.brl(fueling.pricePerLiter)}/$volUnit) • ${RodaFormatters.dateTime(fueling.timestampMillis)}",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = "-${RodaFormatters.brl(fueling.totalPaid)}",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = AlertAmber
        )
        IconButton(
            onClick = { onDeleteFueling(fueling.id) },
            modifier = Modifier
                .size(48.dp)
                .testTag("finance_delete_fueling_${fueling.id}")
        ) {
            Icon(
                imageVector = Icons.Filled.DeleteOutline,
                contentDescription = "Remover abastecimento",
                tint = TextMuted
            )
        }
    }
}
