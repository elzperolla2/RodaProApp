package com.example.ui.sections

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.VehicleProfileEntity
import com.example.data.local.VehiclePropulsionType
import com.example.domain.financial.VehicleIndicators
import com.example.domain.rides.RideEvaluationConfig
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
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Resumo limpo de Custo do Veículo + Metas de ganho (R$/km, R$/h) e Eficiência (%).
 * Os 6 campos detalhados do veículo abrem em janela modal dedicada para manter a tela enxuta.
 */
@Composable
fun MetricsCostConfiguratorCard(
    vehicleProfile: VehicleProfileEntity?,
    vehicleIndicators: VehicleIndicators,
    config: RideEvaluationConfig,
    onSaveConfigurator: (
        referenceConsumption: Double,
        referenceFuelPriceBrl: Double,
        maintenancePerKm: Double,
        tireCostPerKm: Double,
        depreciationPerKm: Double,
        dailyFixedCost: Double,
        targetPerKmBrl: Double,
        targetPerHourBrl: Double,
        targetKmEfficiencyPercent: Double
    ) -> Unit
) {
    val isEv = vehicleIndicators.propulsionType == VehiclePropulsionType.ELECTRIC
    val initialCons = if (isEv) {
        vehicleProfile?.referenceEfficiencyKmPerKwh ?: vehicleIndicators.averageConsumptionKmPerL ?: 6.5
    } else {
        vehicleProfile?.referenceConsumptionKmPerL?.takeIf { it > 0.0 }
            ?: vehicleIndicators.averageConsumptionKmPerL
            ?: 11.5
    }
    val initialFuelPrice = config.referenceFuelPriceBrl
        .takeIf { it > 0.0 }
        ?: vehicleIndicators.latestFuelPricePerL
        ?: if (isEv) 1.10 else 6.10
    val initialMaint = vehicleProfile?.maintenanceCostPerKmBrl ?: vehicleIndicators.maintenanceCostPerKmBrl
    val initialTires = vehicleProfile?.tireCostPerKmBrl ?: vehicleIndicators.tireCostPerKmBrl
    val initialDeprec = vehicleProfile?.depreciationPerKmBrl ?: vehicleIndicators.depreciationPerKmBrl
    val initialFixed = vehicleProfile?.dailyFixedCostBrl ?: 0.0

    var consumptionInput by rememberSaveable { mutableStateOf(formatNum(initialCons)) }
    var fuelPriceInput by rememberSaveable { mutableStateOf(formatNum(initialFuelPrice)) }
    var maintenanceInput by rememberSaveable { mutableStateOf(formatNum(initialMaint)) }
    var tiresInput by rememberSaveable { mutableStateOf(formatNum(initialTires)) }
    var depreciationInput by rememberSaveable { mutableStateOf(formatNum(initialDeprec)) }
    var fixedDailyInput by rememberSaveable { mutableStateOf(formatNum(initialFixed)) }
    var targetPerKmInput by rememberSaveable { mutableStateOf(formatNum(config.targetPerKmBrl)) }
    var targetPerHourInput by rememberSaveable { mutableStateOf(formatNum(config.targetPerHourBrl)) }
    var targetEfficiencySlider by rememberSaveable {
        mutableFloatStateOf(config.targetKmEfficiencyPercent.toFloat().coerceIn(60f, 95f))
    }
    var showVehicleDetailDialog by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(
        vehicleProfile,
        config.referenceFuelPriceBrl,
        config.targetPerKmBrl,
        config.targetPerHourBrl,
        config.targetKmEfficiencyPercent
    ) {
        consumptionInput = formatNum(initialCons)
        fuelPriceInput = formatNum(initialFuelPrice)
        maintenanceInput = formatNum(initialMaint)
        tiresInput = formatNum(initialTires)
        depreciationInput = formatNum(initialDeprec)
        fixedDailyInput = formatNum(initialFixed)
        targetPerKmInput = formatNum(config.targetPerKmBrl)
        targetPerHourInput = formatNum(config.targetPerHourBrl)
        targetEfficiencySlider = config.targetKmEfficiencyPercent.toFloat().coerceIn(60f, 95f)
    }

    val draftCons = consumptionInput.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.1) ?: initialCons
    val draftPrice = fuelPriceInput.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: initialFuelPrice
    val draftMaint = maintenanceInput.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val draftTires = tiresInput.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val draftDeprec = depreciationInput.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val draftFixed = fixedDailyInput.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

    val draftFuelPerKm = if (draftCons > 0.0 && draftPrice > 0.0) draftPrice / draftCons else 0.0
    val draftWearPerKm = draftMaint + draftTires + draftDeprec
    val draftTotalCostPerKm = draftFuelPerKm + draftWearPerKm

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("metrics_cost_configurator_card")
    ) {
        Column(
            modifier = Modifier
                .background(Brush.verticalGradient(listOf(Color(0xFF191E46), CardNavy)))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CUSTO DO VEÍCULO & METAS",
                        style = MaterialTheme.typography.labelSmall,
                        color = RodaYellow
                    )
                    Text(
                        text = "Metas e Custo Operacional",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MidnightBg,
                    border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.55f)),
                    modifier = Modifier.testTag("metrics_live_cost_per_km_badge")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text("Custo Total", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text(
                            text = "${RodaFormatters.brl(draftTotalCostPerKm)}/km",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = RodaYellow
                        )
                    }
                }
            }

            val totalForBar = draftTotalCostPerKm.coerceAtLeast(0.01)
            val fuelShare = (draftFuelPerKm / totalForBar).toFloat().coerceIn(0.05f, 1f)
            val wearShare = (1f - fuelShare).coerceAtLeast(0.05f)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
            ) {
                Box(modifier = Modifier.weight(fuelShare).height(8.dp).background(AlertAmber))
                Box(modifier = Modifier.weight(wearShare).height(8.dp).background(RodaPurple))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CostMiniPill(
                    icon = Icons.Filled.LocalGasStation,
                    label = if (isEv) "Energia/km" else "Comb./km",
                    value = RodaFormatters.brl(draftFuelPerKm),
                    accent = AlertAmber,
                    modifier = Modifier.weight(1f)
                )
                CostMiniPill(
                    icon = Icons.Filled.Build,
                    label = "Desgaste/km",
                    value = RodaFormatters.brl(draftWearPerKm),
                    accent = RodaPurple,
                    modifier = Modifier.weight(1f)
                )
                CostMiniPill(
                    icon = Icons.Filled.Speed,
                    label = "Fixo/dia",
                    value = RodaFormatters.brl(draftFixed),
                    accent = Color(0xFF38BDF8),
                    modifier = Modifier.weight(1f)
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MidnightBg.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, BorderNavy)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isEv) {
                            "${formatNum(draftCons)} km/kWh • R$ ${formatNum(draftPrice)}/kWh"
                        } else {
                            "${formatNum(draftCons)} km/L • R$ ${formatNum(draftPrice)}/L"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    TextButton(
                        onClick = { showVehicleDetailDialog = true },
                        modifier = Modifier.testTag("metrics_edit_vehicle_costs_button")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Detalhar custos", color = RodaYellow, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            HorizontalDivider(color = BorderNavy)

            Text(
                text = "QUANTO QUERO GANHAR",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = ProfitGreen
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = targetPerKmInput,
                    onValueChange = { targetPerKmInput = it; validationError = null },
                    label = { Text("Meta R$/km") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("metrics_target_per_km_input"),
                    colors = configuratorFieldColors()
                )
                OutlinedTextField(
                    value = targetPerHourInput,
                    onValueChange = { targetPerHourInput = it; validationError = null },
                    label = { Text("Meta R$/hora") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("metrics_target_per_hour_input"),
                    colors = configuratorFieldColors()
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MidnightBg,
                border = BorderStroke(1.dp, BorderNavy),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Route, contentDescription = null, tint = Color(0xFFA78BFA), modifier = Modifier.size(16.dp))
                            Text(
                                text = "Eficiência de Km Rodado",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                        }
                        Text(
                            text = "${targetEfficiencySlider.roundToInt()}% produtivo",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = ProfitGreen
                        )
                    }
                    Slider(
                        value = targetEfficiencySlider,
                        onValueChange = { targetEfficiencySlider = it },
                        valueRange = 60f..95f,
                        steps = 6,
                        modifier = Modifier.testTag("metrics_efficiency_target_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = ProfitGreen,
                            activeTrackColor = ProfitGreen,
                            inactiveTrackColor = BorderNavy
                        )
                    )
                    Text(
                        text = "Meta de % do km rodado com passageiro para reduzir km vazio.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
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
                    val cons = consumptionInput.replace(',', '.').toDoubleOrNull()
                    val price = fuelPriceInput.replace(',', '.').toDoubleOrNull()
                    val maint = maintenanceInput.replace(',', '.').toDoubleOrNull() ?: 0.0
                    val tires = tiresInput.replace(',', '.').toDoubleOrNull() ?: 0.0
                    val deprec = depreciationInput.replace(',', '.').toDoubleOrNull() ?: 0.0
                    val fixed = fixedDailyInput.replace(',', '.').toDoubleOrNull() ?: 0.0
                    val pKm = targetPerKmInput.replace(',', '.').toDoubleOrNull()
                    val pHr = targetPerHourInput.replace(',', '.').toDoubleOrNull()

                    if (cons == null || cons <= 0.0 || price == null || price < 0.0 ||
                        pKm == null || pKm <= 0.0 || pHr == null || pHr <= 0.0
                    ) {
                        validationError = "Informe valores válidos para consumo, combustível e metas de ganho."
                    } else {
                        validationError = null
                        onSaveConfigurator(
                            cons,
                            price,
                            maint.coerceAtLeast(0.0),
                            tires.coerceAtLeast(0.0),
                            deprec.coerceAtLeast(0.0),
                            fixed.coerceAtLeast(0.0),
                            pKm,
                            pHr,
                            targetEfficiencySlider.roundToInt().toDouble()
                        )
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
                    .testTag("metrics_save_configurator_button")
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Salvar Custos, Metas e Eficiência",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
                )
            }
        }
    }

    if (showVehicleDetailDialog) {
        VehicleCostsDetailDialog(
            isEv = isEv,
            initialConsumption = consumptionInput,
            initialFuelPrice = fuelPriceInput,
            initialMaintenance = maintenanceInput,
            initialTires = tiresInput,
            initialDepreciation = depreciationInput,
            initialFixedDaily = fixedDailyInput,
            onDismiss = { showVehicleDetailDialog = false },
            onApply = { c, p, m, t, d, f ->
                consumptionInput = c
                fuelPriceInput = p
                maintenanceInput = m
                tiresInput = t
                depreciationInput = d
                fixedDailyInput = f
                showVehicleDetailDialog = false
            }
        )
    }
}

@Composable
private fun VehicleCostsDetailDialog(
    isEv: Boolean,
    initialConsumption: String,
    initialFuelPrice: String,
    initialMaintenance: String,
    initialTires: String,
    initialDepreciation: String,
    initialFixedDaily: String,
    onDismiss: () -> Unit,
    onApply: (String, String, String, String, String, String) -> Unit
) {
    var cons by remember { mutableStateOf(initialConsumption) }
    var price by remember { mutableStateOf(initialFuelPrice) }
    var maint by remember { mutableStateOf(initialMaintenance) }
    var tires by remember { mutableStateOf(initialTires) }
    var deprec by remember { mutableStateOf(initialDepreciation) }
    var fixed by remember { mutableStateOf(initialFixedDaily) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightNavy,
        title = { Text("Custos Detalhados do Veículo", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = cons,
                        onValueChange = { cons = it },
                        label = { Text(if (isEv) "Consumo (km/kWh)" else "Consumo (km/L)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("metrics_cost_consumption_input"),
                        colors = configuratorFieldColors()
                    )
                    OutlinedTextField(
                        value = price,
                        onValueChange = { price = it },
                        label = { Text(if (isEv) "Preço kWh (R$)" else "Preço comb. (R$)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("metrics_cost_fuel_price_input"),
                        colors = configuratorFieldColors()
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = maint,
                        onValueChange = { maint = it },
                        label = { Text("Manutenção R$/km") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("metrics_cost_maintenance_input"),
                        colors = configuratorFieldColors()
                    )
                    OutlinedTextField(
                        value = tires,
                        onValueChange = { tires = it },
                        label = { Text("Pneus R$/km") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("metrics_cost_tires_input"),
                        colors = configuratorFieldColors()
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = deprec,
                        onValueChange = { deprec = it },
                        label = { Text("Depreciação R$/km") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("metrics_cost_depreciation_input"),
                        colors = configuratorFieldColors()
                    )
                    OutlinedTextField(
                        value = fixed,
                        onValueChange = { fixed = it },
                        label = { Text("Custo fixo/dia (R$)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("metrics_cost_fixed_daily_input"),
                        colors = configuratorFieldColors()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(cons, price, maint, tires, deprec, fixed) }) {
                Text("Aplicar", color = ProfitGreen, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = TextMuted)
            }
        }
    )
}

@Composable
private fun CostMiniPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MidnightBg,
        border = BorderStroke(1.dp, BorderNavy),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun configuratorFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = RodaYellow,
    unfocusedBorderColor = RodaPurpleBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = RodaYellow,
    unfocusedLabelColor = TextMuted
)

private fun formatNum(value: Double): String {
    return if (value % 1.0 == 0.0) {
        value.toInt().toString()
    } else {
        String.format(Locale("pt", "BR"), "%.2f", value)
    }
}
