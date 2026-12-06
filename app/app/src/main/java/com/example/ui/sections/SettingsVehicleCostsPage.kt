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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.VehicleProfileEntity
import com.example.data.local.VehiclePropulsionType
import com.example.domain.rides.EvaluationCriterion
import com.example.domain.rides.ProfitDisplayMode
import com.example.domain.rides.RideEvaluationConfig
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private val CostScreenBg = Color(0xFF0B1021)
private val CostCardBg = Color(0xFF131A2E)
private val CostCardBorder = Color(0xFF1E293B)
private val CostYellow = Color(0xFFF5B800)

private enum class CostTab(val label: String, val title: String) {
    FUEL("Combustível", "Combustível & Rotina"),
    MAINTENANCE("Manutenção", "Manutenção & Pneus"),
    FIXED("Fixos", "Custos Fixos"),
    VEHICLE("Veículo", "Dados do Veículo")
}

private fun parseCostNumber(text: String): Double =
    text.replace(',', '.').toDoubleOrNull() ?: 0.0

private fun costInput(value: Double, digits: Int = 2): String =
    if (value > 0.0) String.format("%.${digits}f", value).replace('.', ',') else ""

private fun costMoney(value: Double): String =
    "R$ ${String.format("%.2f", value).replace('.', ',')}"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsVehicleCostsPage(
    profile: VehicleProfileEntity?,
    config: RideEvaluationConfig? = null,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit = {},
    onSave: (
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
    ) -> Unit,
    onBack: () -> Unit
) {
    var propulsion by remember(profile) {
        mutableStateOf(
            profile?.propulsionType
                ?.let { runCatching { VehiclePropulsionType.valueOf(it) }.getOrNull() }
                ?: VehiclePropulsionType.COMBUSTION
        )
    }
    var model by remember(profile) { mutableStateOf(profile?.vehicleModel.orEmpty()) }
    var plate by remember(profile) { mutableStateOf(profile?.plate.orEmpty()) }
    var currentOdometer by remember(profile) {
        mutableStateOf(profile?.currentOdometerKm?.takeIf { it > 0.0 }?.let { costInput(it, 1) }.orEmpty())
    }
    var tank by remember(profile) {
        mutableStateOf(profile?.tankCapacityLiters?.takeIf { it > 0.0 }?.let { costInput(it) } ?: "50")
    }
    var consumption by remember(profile) {
        mutableStateOf(profile?.referenceConsumptionKmPerL?.takeIf { it > 0.0 }?.let { costInput(it) }.orEmpty())
    }
    var fuelPrice by remember(profile) {
        mutableStateOf(profile?.fuelPricePerLiterBrl?.takeIf { it > 0.0 }?.let { costInput(it) }.orEmpty())
    }
    var monthlyKm by remember(profile) {
        mutableStateOf(profile?.monthlyKm?.takeIf { it > 0.0 }?.let { costInput(it, 0) } ?: "3000")
    }
    var workDays by remember(profile) {
        mutableStateOf((profile?.workDaysPerMonth ?: 26).coerceIn(1, 31).toString())
    }
    var maintenanceMonthly by remember(profile) {
        mutableStateOf(profile?.maintenanceMonthlyBrl?.takeIf { it > 0.0 }?.let { costInput(it) }.orEmpty())
    }
    var tiresYearly by remember(profile) {
        mutableStateOf(profile?.tiresYearlyBrl?.takeIf { it > 0.0 }?.let { costInput(it) }.orEmpty())
    }
    var financingMonthly by remember(profile) {
        mutableStateOf(profile?.financingMonthlyBrl?.takeIf { it > 0.0 }?.let { costInput(it) }.orEmpty())
    }
    var insuranceYearly by remember(profile) {
        mutableStateOf(profile?.insuranceYearlyBrl?.takeIf { it > 0.0 }?.let { costInput(it) }.orEmpty())
    }
    var ipvaYearly by remember(profile) {
        mutableStateOf(profile?.ipvaYearlyBrl?.takeIf { it > 0.0 }?.let { costInput(it) }.orEmpty())
    }
    var batteryCapacity by remember(profile) {
        mutableStateOf(profile?.batteryCapacityKwh?.takeIf { it > 0.0 }?.let { costInput(it) } ?: "60")
    }
    var batteryEfficiency by remember(profile) {
        mutableStateOf(profile?.referenceEfficiencyKmPerKwh?.takeIf { it > 0.0 }?.let { costInput(it) } ?: "6,5")
    }
    var depreciation by remember(profile) {
        mutableStateOf(profile?.depreciationPerKmBrl?.takeIf { it > 0.0 }?.let { costInput(it) }.orEmpty())
    }
    var shortMaxKm by remember(config?.shortMaxKm) {
        mutableStateOf(costInput(config?.shortMaxKm ?: 5.0, 1))
    }
    var longMinKm by remember(config?.longMinKm) {
        mutableStateOf(costInput(config?.longMinKm ?: 15.0, 1))
    }
    var shortRefKm by remember(config?.shortReferencePerKm) {
        mutableStateOf(costInput(config?.shortReferencePerKm ?: 0.0))
    }
    var longRefKm by remember(config?.longReferencePerKm) {
        mutableStateOf(costInput(config?.longReferencePerKm ?: 0.0))
    }
    var shortRefHour by remember(config?.shortReferencePerHour) {
        mutableStateOf(costInput(config?.shortReferencePerHour ?: 0.0, 0))
    }
    var longRefHour by remember(config?.longReferencePerHour) {
        mutableStateOf(costInput(config?.longReferencePerHour ?: 0.0, 0))
    }

    var activeTab by rememberSaveable { mutableStateOf(CostTab.FUEL) }

    val kmMonth = parseCostNumber(monthlyKm).takeIf { it >= 100.0 } ?: 3000.0
    val days = (workDays.toIntOrNull() ?: 26).coerceIn(1, 31)
    val fuelPerKm = if (consumption.isNotBlank()) {
        val c = parseCostNumber(consumption)
        if (c > 0.0) parseCostNumber(fuelPrice) / c else 0.0
    } else {
        0.0
    }
    val maintenancePerKm = parseCostNumber(maintenanceMonthly) / kmMonth
    val tiresPerKm = parseCostNumber(tiresYearly) / 12.0 / kmMonth
    val wearPerKm = maintenancePerKm + tiresPerKm + parseCostNumber(depreciation)
    val fixedMonthly = parseCostNumber(financingMonthly) +
        (parseCostNumber(insuranceYearly) + parseCostNumber(ipvaYearly)) / 12.0
    val fixedPerDay = fixedMonthly / days
    val fixedPerKm = fixedMonthly / kmMonth
    val totalPerKm = fuelPerKm + wearPerKm + fixedPerKm

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CostScreenBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("vehicle_costs_back")) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Voltar",
                    tint = TextPrimary
                )
            }
            Text(
                text = "Custos & Consumo",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = CostCardBg,
            border = BorderStroke(1.dp, CostYellow.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("settings_vehicle_cost_summary")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "CUSTO POR KM",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp
                    ),
                    color = TextSecondary
                )
                Text(
                    text = costMoney(totalPerKm),
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = CostYellow
                )
                Text(
                    text = "Combustível ${costMoney(fuelPerKm)} • Desgaste ${costMoney(wearPerKm)} • Fixos ${costMoney(fixedPerKm)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                Text(
                    text = "Custo fixo: ${costMoney(fixedPerDay)} por dia trabalhado",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                if (totalPerKm <= 0.0) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Preencha consumo e preço do combustível para começar.",
                        style = MaterialTheme.typography.labelSmall,
                        color = AlertAmber
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CostTabRow(active = activeTab, onSelect = { activeTab = it })

            val tabIcon = when (activeTab) {
                CostTab.FUEL -> Icons.Filled.LocalGasStation
                CostTab.MAINTENANCE -> Icons.Filled.Build
                CostTab.FIXED -> Icons.Filled.Payments
                CostTab.VEHICLE -> Icons.Filled.DirectionsCar
            }
            val tabTint = when (activeTab) {
                CostTab.FUEL -> CostYellow
                CostTab.MAINTENANCE -> Color(0xFF25D366)
                CostTab.FIXED -> Color(0xFF60A5FA)
                CostTab.VEHICLE -> Color(0xFFC084FC)
            }
            val tabSubtitle = when (activeTab) {
                CostTab.FUEL -> "Consumo, preço, km e dias trabalhados"
                CostTab.MAINTENANCE ->
                    "${costMoney(parseCostNumber(maintenanceMonthly))}/mês • ${costMoney(parseCostNumber(tiresYearly))}/ano"
                CostTab.FIXED ->
                    "${costMoney(fixedMonthly)}/mês • financiamento, seguro e IPVA"
                CostTab.VEHICLE -> listOf(model, plate).filter { it.isNotBlank() }
                    .joinToString(" • ")
                    .ifBlank { "Modelo, placa, odômetro, propulsão e tanque" }
            }

            CostOpenCard(
                icon = tabIcon,
                iconTint = tabTint,
                title = activeTab.title,
                subtitle = tabSubtitle
            ) {
                when (activeTab) {
                    CostTab.FUEL -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CostLabeledField(
                                label = "Consumo (km/L)",
                                value = consumption,
                                onValueChange = { consumption = it },
                                placeholder = "8,0",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f).testTag("settings_fuel_consumption_input")
                            )
                            CostLabeledField(
                                label = "Preço do litro (R$)",
                                value = fuelPrice,
                                onValueChange = { fuelPrice = it },
                                placeholder = "6,00",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f).testTag("settings_fuel_price_input")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CostLabeledField(
                                label = "Km por mês",
                                value = monthlyKm,
                                onValueChange = { monthlyKm = it },
                                placeholder = "3000",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f).testTag("settings_monthly_km_input")
                            )
                            CostLabeledField(
                                label = "Dias/mês",
                                value = workDays,
                                onValueChange = { next -> workDays = next.filter { it.isDigit() }.take(2) },
                                placeholder = "26",
                                keyboardType = KeyboardType.Number,
                                modifier = Modifier.weight(1f).testTag("settings_workdays_input")
                            )
                        }
                        Text(
                            text = "Valores usados para calcular o custo estimado por corrida.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }

                    CostTab.MAINTENANCE -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CostLabeledField(
                                label = "Manutenção/mês (R$)",
                                value = maintenanceMonthly,
                                onValueChange = { maintenanceMonthly = it },
                                placeholder = "0,00",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f)
                            )
                            CostLabeledField(
                                label = "Pneus/ano (R$)",
                                value = tiresYearly,
                                onValueChange = { tiresYearly = it },
                                placeholder = "0,00",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text(
                            text = "Desgaste estimado: ${costMoney(wearPerKm)} por km.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }

                    CostTab.FIXED -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CostLabeledField(
                                label = "Financiamento/mês",
                                value = financingMonthly,
                                onValueChange = { financingMonthly = it },
                                placeholder = "0,00",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f).testTag("settings_financing_input")
                            )
                            CostLabeledField(
                                label = "Seguro/ano",
                                value = insuranceYearly,
                                onValueChange = { insuranceYearly = it },
                                placeholder = "0,00",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f).testTag("settings_insurance_input")
                            )
                        }
                        CostLabeledField(
                            label = "IPVA/ano",
                            value = ipvaYearly,
                            onValueChange = { ipvaYearly = it },
                            placeholder = "0,00",
                            keyboardType = KeyboardType.Decimal,
                            modifier = Modifier.fillMaxWidth().testTag("settings_ipva_input")
                        )
                        Text(
                            text = "Custo fixo: ${costMoney(fixedPerDay)} por dia trabalhado.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }

                    CostTab.VEHICLE -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CostLabeledField(
                                label = "Modelo",
                                value = model,
                                onValueChange = { model = it },
                                placeholder = "Ex.: Onix",
                                keyboardType = KeyboardType.Text,
                                modifier = Modifier.weight(1.3f)
                            )
                            CostLabeledField(
                                label = "Placa",
                                value = plate,
                                onValueChange = { plate = it },
                                placeholder = "ABC1D23",
                                keyboardType = KeyboardType.Text,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        CostLabeledField(
                            label = "Odômetro (km)",
                            value = currentOdometer,
                            onValueChange = { currentOdometer = it },
                            placeholder = "0",
                            keyboardType = KeyboardType.Decimal,
                            modifier = Modifier.fillMaxWidth().testTag("settings_vehicle_odometer_input")
                        )
                        Text(
                            text = "PROPULSÃO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = TextMuted
                        )
                        PropulsionSegmentedRow(
                            selected = propulsion,
                            onSelect = { propulsion = it }
                        )
                        if (propulsion != VehiclePropulsionType.COMBUSTION) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CostLabeledField(
                                    label = "Bateria (kWh)",
                                    value = batteryCapacity,
                                    onValueChange = { batteryCapacity = it },
                                    placeholder = "60",
                                    keyboardType = KeyboardType.Decimal,
                                    modifier = Modifier.weight(1f).testTag("settings_ev_battery_input")
                                )
                                CostLabeledField(
                                    label = "Consumo (km/kWh)",
                                    value = batteryEfficiency,
                                    onValueChange = { batteryEfficiency = it },
                                    placeholder = "6,5",
                                    keyboardType = KeyboardType.Decimal,
                                    modifier = Modifier.weight(1f).testTag("settings_ev_efficiency_input")
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CostLabeledField(
                                label = "Tanque (L)",
                                value = tank,
                                onValueChange = { tank = it },
                                placeholder = "50",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f)
                            )
                            CostLabeledField(
                                label = "Depreciação (R$/km)",
                                value = depreciation,
                                onValueChange = { depreciation = it },
                                placeholder = "0,00",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            if (config != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CostCardBg,
                    border = BorderStroke(1.dp, CostCardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_vehicle_costs_included_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "CUSTOS CONSIDERADOS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.1.sp
                            ),
                            color = TextSecondary
                        )
                        Text(
                            text = "Custos entrando no cálculo do lucro do semáforo.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                        CostToggleRow(
                            title = "Combustível / Recarga",
                            checked = config.includeFuelCost,
                            onCheckedChange = { checked -> onUpdateOverlayConfig { it.copy(includeFuelCost = checked) } },
                            modifier = Modifier.testTag("settings_cost_toggle_fuel")
                        )
                        CostToggleRow(
                            title = "Manutenção / km",
                            checked = config.includeMaintenanceCost,
                            onCheckedChange = { checked -> onUpdateOverlayConfig { it.copy(includeMaintenanceCost = checked) } },
                            modifier = Modifier.testTag("settings_cost_toggle_maintenance")
                        )
                        CostToggleRow(
                            title = "Custos fixos diários",
                            checked = config.includeFixedCost,
                            onCheckedChange = { checked -> onUpdateOverlayConfig { it.copy(includeFixedCost = checked) } },
                            modifier = Modifier.testTag("settings_cost_toggle_fixed")
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CostCardBg,
                    border = BorderStroke(1.dp, CostCardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_vehicle_profit_display_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "EXIBIÇÃO DE LUCRO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.1.sp
                            ),
                            color = TextSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                ProfitDisplayMode.PERCENTAGE,
                                ProfitDisplayMode.NET_VALUE
                            ).forEach { mode ->
                                val selected = config.profitDisplayMode == mode
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) CostYellow else CostScreenBg,
                                    border = BorderStroke(1.dp, if (selected) CostYellow else CostCardBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clickable { onUpdateOverlayConfig { it.copy(profitDisplayMode = mode) } }
                                        .testTag("settings_profit_${mode.name.lowercase()}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = mode.label,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (selected) CostScreenBg else TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "CRITÉRIO DE AVALIAÇÃO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.1.sp
                            ),
                            color = TextSecondary
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            EvaluationCriterion.entries.forEach { criterion ->
                                FilterChip(
                                    selected = config.evaluationCriterion == criterion,
                                    onClick = { onUpdateOverlayConfig { it.copy(evaluationCriterion = criterion) } },
                                    label = { Text(criterion.label) },
                                    modifier = Modifier.testTag("settings_evaluation_criterion_${criterion.name.lowercase()}"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CostYellow,
                                        selectedLabelColor = CostScreenBg,
                                        containerColor = CostScreenBg,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }

                        Text(
                            text = "REFERÊNCIA CURTA / LONGA",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.1.sp
                            ),
                            color = TextSecondary
                        )
                        Text(
                            text = "Deixe R$ em branco para o app calcular pela média das últimas 30 corridas.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CostLabeledField(
                                label = "Curta até (km)",
                                value = shortMaxKm,
                                onValueChange = { shortMaxKm = it },
                                placeholder = "5",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f)
                            )
                            CostLabeledField(
                                label = "Longa a partir (km)",
                                value = longMinKm,
                                onValueChange = { longMinKm = it },
                                placeholder = "15",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CostLabeledField(
                                label = "Curta R$/km",
                                value = shortRefKm,
                                onValueChange = { shortRefKm = it },
                                placeholder = "auto",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f)
                            )
                            CostLabeledField(
                                label = "Longa R$/km",
                                value = longRefKm,
                                onValueChange = { longRefKm = it },
                                placeholder = "auto",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CostLabeledField(
                                label = "Curta R$/h",
                                value = shortRefHour,
                                onValueChange = { shortRefHour = it },
                                placeholder = "auto",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f)
                            )
                            CostLabeledField(
                                label = "Longa R$/h",
                                value = longRefHour,
                                onValueChange = { longRefHour = it },
                                placeholder = "auto",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Button(
                            onClick = {
                                val shortMax = parseCostNumber(shortMaxKm).coerceIn(1.0, 30.0)
                                val longMin = parseCostNumber(longMinKm)
                                    .coerceIn(shortMax + 0.1, 80.0)
                                onUpdateOverlayConfig {
                                    it.copy(
                                        shortMaxKm = shortMax,
                                        longMinKm = longMin,
                                        shortReferencePerKm = parseCostNumber(shortRefKm).coerceIn(0.0, 50.0),
                                        longReferencePerKm = parseCostNumber(longRefKm).coerceIn(0.0, 50.0),
                                        shortReferencePerHour = parseCostNumber(shortRefHour).coerceIn(0.0, 500.0),
                                        longReferencePerHour = parseCostNumber(longRefHour).coerceIn(0.0, 500.0)
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("settings_save_references_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CostYellow,
                                contentColor = CostScreenBg
                            )
                        ) {
                            Text("Salvar referências", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }

        Surface(color = CostScreenBg) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Button(
                    onClick = {
                        onSave(
                            model.trim(),
                            plate.trim().uppercase(),
                            parseCostNumber(tank).takeIf { it > 0.0 } ?: 50.0,
                            parseCostNumber(consumption),
                            fixedPerDay,
                            maintenancePerKm,
                            propulsion,
                            parseCostNumber(currentOdometer),
                            parseCostNumber(batteryCapacity).takeIf { it > 0.0 } ?: 60.0,
                            parseCostNumber(batteryEfficiency).takeIf { it > 0.0 } ?: 6.5,
                            0.0,
                            parseCostNumber(depreciation),
                            parseCostNumber(fuelPrice),
                            parseCostNumber(financingMonthly),
                            parseCostNumber(insuranceYearly),
                            parseCostNumber(ipvaYearly),
                            days,
                            parseCostNumber(maintenanceMonthly),
                            parseCostNumber(tiresYearly),
                            kmMonth
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("settings_save_vehicle_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CostYellow,
                        contentColor = CostScreenBg
                    )
                ) {
                    Text(
                        text = "Salvar alterações",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
                    )
                }
            }
        }
    }
}

@Composable
private fun CostLabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
            color = TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            ),
            cursorBrush = SolidColor(CostYellow),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            decorationBox = { innerTextField ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CostScreenBg,
                    border = BorderStroke(1.dp, BorderNavy),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (value.isBlank()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted
                            )
                        }
                        innerTextField()
                    }
                }
            }
        )
    }
}

@Composable
private fun CostOpenCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CostCardBg,
        border = BorderStroke(1.dp, CostCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CostCardHeader(icon, iconTint, title, subtitle)
            content()
        }
    }
}

@Composable
private fun CostTabRow(
    active: CostTab,
    onSelect: (CostTab) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CostCardBg,
        border = BorderStroke(1.dp, CostCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CostTab.entries.forEach { tab ->
                val selected = tab == active
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) CostYellow else Color.Transparent)
                        .clickable { onSelect(tab) }
                        .testTag("settings_cost_tab_${tab.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (selected) CostScreenBg else TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CostCardHeader(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = RoundedCornerShape(9.dp),
            color = iconTint.copy(alpha = 0.16f),
            modifier = Modifier.size(34.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.padding(8.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PropulsionSegmentedRow(
    selected: VehiclePropulsionType,
    onSelect: (VehiclePropulsionType) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        VehiclePropulsionType.entries.forEach { type ->
            val isSelected = selected == type
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = if (isSelected) CostYellow else CostScreenBg,
                border = BorderStroke(1.dp, if (isSelected) CostYellow else CostCardBorder),
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clickable { onSelect(type) }
                    .testTag("settings_propulsion_${type.name.lowercase()}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = type.displayName,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isSelected) CostScreenBg else TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
