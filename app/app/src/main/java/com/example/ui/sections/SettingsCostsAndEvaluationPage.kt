package com.example.ui.sections

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.VehicleProfileEntity
import com.example.data.local.VehiclePropulsionType
import com.example.domain.rides.ParsedRideOffer
import com.example.domain.rides.ProfitDisplayMode
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RideEvaluationEngine
import com.example.domain.rides.RideEvaluationResult
import com.example.domain.PtBrNumber
import com.example.domain.financial.VehicleCostPreservation
import com.example.domain.rides.SemaphoreGrade
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaDimens
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

// Tokens do design system: antes eram hex duplicados em quatro arquivos.
private val EvalBg = MidnightBg
private val EvalCard = CardNavy
private val EvalBorder = BorderNavy
private val EvalYellow = RodaYellow

private enum class EvalTab(val label: String) {
    COSTS("Custos"),
    CRITERIA("Critérios"),
    PREFERENCES("Preferências")
}

/** Leitor pt-BR único (Fase C): "5.200,00" e "5.200" valem 5200. */
private fun parseEvalNumber(text: String): Double = PtBrNumber.parseOrZero(text)

private fun evalInput(value: Double, digits: Int = 2): String =
    if (value > 0.0) String.format(Locale("pt", "BR"), "%.${digits}f", value) else ""

private fun evalMoney(value: Double): String =
    "R$ ${String.format(Locale("pt", "BR"), "%.2f", value)}"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsCostsAndEvaluationPage(
    profile: VehicleProfileEntity?,
    config: RideEvaluationConfig,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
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
    val br = Locale("pt", "BR")
    val propulsion = remember(profile) {
        profile?.propulsionType
            ?.let { runCatching { VehiclePropulsionType.valueOf(it) }.getOrNull() }
            ?: VehiclePropulsionType.COMBUSTION
    }
    val isElectric = propulsion == VehiclePropulsionType.ELECTRIC
    var model by rememberSaveable(profile) { mutableStateOf(profile?.vehicleModel.orEmpty()) }
    var plate by rememberSaveable(profile) { mutableStateOf(profile?.plate.orEmpty()) }
    var odometer by rememberSaveable(profile) {
        mutableStateOf(evalInput(profile?.currentOdometerKm ?: 0.0, 1))
    }
    var tankLiters by rememberSaveable(profile) {
        mutableStateOf(evalInput((profile?.tankCapacityLiters ?: 50.0).coerceAtLeast(1.0), 1))
    }
    var batteryCapacity by rememberSaveable(profile) {
        mutableStateOf(evalInput((profile?.batteryCapacityKwh ?: 60.0).coerceAtLeast(1.0), 1))
    }
    var fuelPrice by rememberSaveable(profile) {
        mutableStateOf(evalInput(profile?.fuelPricePerLiterBrl ?: 0.0))
    }
    var consumption by rememberSaveable(profile) {
        // Fase C: elétrico reabre com km/kWh, combustão com km/L.
        mutableStateOf(evalInput(VehicleCostPreservation.initialConsumption(profile)))
    }
    var maintenancePerKm by rememberSaveable(profile) {
        // Mesma precedência do motor: mensal gravado vence o valor por km.
        val monthlyKmBase = (profile?.monthlyKm ?: 0.0).takeIf { it > 0.0 } ?: 3000.0
        val fromMonthly = (profile?.maintenanceMonthlyBrl ?: 0.0)
            .takeIf { it > 0.0 }?.div(monthlyKmBase)
        mutableStateOf(evalInput(fromMonthly ?: (profile?.maintenanceCostPerKmBrl ?: 0.0)))
    }
    var tiresWearPerKm by rememberSaveable(profile) {
        // Mesma conta do motor: pneus/ano vence pneus/km; depreciação soma.
        val monthlyKmBase = (profile?.monthlyKm ?: 0.0).takeIf { it > 0.0 } ?: 3000.0
        val tirePerKm = (profile?.tiresYearlyBrl ?: 0.0)
            .takeIf { it > 0.0 }?.div(12.0)?.div(monthlyKmBase)
            ?: (profile?.tireCostPerKmBrl ?: 0.0)
        mutableStateOf(evalInput(tirePerKm + (profile?.depreciationPerKmBrl ?: 0.0)))
    }
    var otherVariablePerKm by rememberSaveable(config) {
        mutableStateOf(evalInput(config.otherVariableCostPerKmBrl))
    }
    var fixedMonthly by rememberSaveable(profile) {
        val detailed = (profile?.financingMonthlyBrl ?: 0.0) +
            ((profile?.insuranceYearlyBrl ?: 0.0) +
                (profile?.ipvaYearlyBrl ?: 0.0)) / 12.0
        val legacyDaily = (profile?.dailyFixedCostBrl ?: 0.0) *
            (profile?.workDaysPerMonth ?: 26).coerceIn(1, 31)
        mutableStateOf(evalInput(if (detailed > 0.0) detailed else legacyDaily))
    }
    var workDays by rememberSaveable(config) {
        mutableStateOf(config.plannedWorkDaysPerMonth.coerceIn(1, 31).toString())
    }
    var hoursPerDay by rememberSaveable(config) {
        mutableStateOf(config.hoursWorkedPerDay.coerceIn(1, 24).toString())
    }

    var targetPerKm by rememberSaveable(config) {
        mutableStateOf(evalInput(config.targetPerKmBrl))
    }
    var goodPerKm by rememberSaveable(config) {
        mutableStateOf(evalInput(config.goodPerKmBrl))
    }
    var greatPerKm by rememberSaveable(config) {
        mutableStateOf(evalInput(config.greatPerKmBrl))
    }
    var targetPerHour by rememberSaveable(config) {
        mutableStateOf(evalInput(config.targetPerHourBrl, 0))
    }
    var maxPickupMinutes by rememberSaveable(config) {
        mutableStateOf(config.maxPickupMinutes.toString())
    }
    var estimatedSpeed by rememberSaveable(config) {
        mutableStateOf(evalInput(config.estimatedTimeSpeedKmh, 0))
    }
    var maxPickupKm by rememberSaveable(config) {
        mutableStateOf(evalInput(config.robotMaxPickupKm, 1))
    }
    var minProfitPerRide by rememberSaveable(config) {
        mutableStateOf(evalInput(config.minProfitPerRideBrl))
    }
    var targetMargin by rememberSaveable(config) {
        mutableStateOf(evalInput(config.targetProfitMarginPercent, 0))
    }
    var minFare by rememberSaveable(config) {
        mutableStateOf(evalInput(config.robotMinFareBrl))
    }
    var platformFeePercent by rememberSaveable(config) {
        mutableStateOf(evalInput(config.platformFeePercent, 1))
    }
    var includeFuel by rememberSaveable(config) { mutableStateOf(config.includeFuelCost) }
    var includeMaintenance by rememberSaveable(config) { mutableStateOf(config.includeMaintenanceCost) }
    var includeFixed by rememberSaveable(config) { mutableStateOf(config.includeFixedCost) }
    var enforcePickupLimits by rememberSaveable(config) { mutableStateOf(config.enforcePickupLimits) }
    var profitDisplayMode by rememberSaveable(config) { mutableStateOf(config.profitDisplayMode) }

    var activeTab by rememberSaveable { mutableStateOf(EvalTab.COSTS) }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }

    var previewFare by rememberSaveable { mutableStateOf("22,00") }
    var previewPickupKm by rememberSaveable { mutableStateOf("1,2") }
    var previewTripKm by rememberSaveable { mutableStateOf("6,0") }

    val days = (workDays.toIntOrNull() ?: 26).coerceIn(1, 31)
    val hours = (hoursPerDay.toIntOrNull() ?: 8).coerceIn(1, 24)
    val fuelPerKm = if (consumption.isNotBlank()) {
        val c = parseEvalNumber(consumption)
        if (c > 0.0) parseEvalNumber(fuelPrice) / c else 0.0
    } else {
        0.0
    }
    val maintenance = parseEvalNumber(maintenancePerKm)
    val tiresWear = parseEvalNumber(tiresWearPerKm)
    val otherVariable = parseEvalNumber(otherVariablePerKm)
    val variablePerKm = fuelPerKm + maintenance + tiresWear + otherVariable
    val monthlyFixed = parseEvalNumber(fixedMonthly)
    val fixedPerHour = if (monthlyFixed > 0.0) monthlyFixed / (days * hours).toDouble() else 0.0
    val fixedPerKmAt30 = fixedPerHour / 30.0
    val totalPerKm = variablePerKm + fixedPerKmAt30

    fun safeTargetKm(): Double = parseEvalNumber(targetPerKm).coerceIn(0.5, 20.0)
    fun safeGoodKm(): Double = maxOf(parseEvalNumber(goodPerKm), safeTargetKm()).coerceIn(0.5, 30.0)
    fun safeGreatKm(): Double = maxOf(parseEvalNumber(greatPerKm), safeGoodKm()).coerceIn(0.5, 50.0)
    fun safePerHour(): Double = parseEvalNumber(targetPerHour).coerceIn(1.0, 500.0)
    fun safeMargin(): Double = parseEvalNumber(targetMargin).coerceIn(1.0, 90.0)
    fun safeFee(): Double = parseEvalNumber(platformFeePercent).coerceIn(0.0, 30.0)
    fun safeMinFare(): Double = parseEvalNumber(minFare).coerceIn(0.0, 200.0)
    fun safeMinProfit(): Double = parseEvalNumber(minProfitPerRide).coerceIn(0.0, 200.0)
    fun safeMaxPickupKm(): Double = parseEvalNumber(maxPickupKm).coerceIn(0.1, 30.0)
    fun safeMaxPickupMinutes(): Int = (maxPickupMinutes.toIntOrNull() ?: 10).coerceIn(1, 60)
    fun safeEstimatedSpeed(): Double = parseEvalNumber(estimatedSpeed).coerceIn(10.0, 80.0)

    fun draftConfig(base: RideEvaluationConfig = config): RideEvaluationConfig = base.copy(
        targetPerKmBrl = safeTargetKm(),
        goodPerKmBrl = safeGoodKm(),
        greatPerKmBrl = safeGreatKm(),
        targetPerHourBrl = safePerHour(),
        maxPickupMinutes = safeMaxPickupMinutes(),
        estimatedTimeSpeedKmh = safeEstimatedSpeed(),
        robotMaxPickupKm = safeMaxPickupKm(),
        minProfitPerRideBrl = safeMinProfit(),
        targetProfitMarginPercent = safeMargin(),
        robotMinFareBrl = safeMinFare(),
        platformFeePercent = safeFee(),
        otherVariableCostPerKmBrl = otherVariable.coerceIn(0.0, 10.0),
        hoursWorkedPerDay = hours,
        plannedWorkDaysPerMonth = days,
        includeFuelCost = includeFuel,
        includeMaintenanceCost = includeMaintenance,
        includeFixedCost = includeFixed,
        enforcePickupLimits = enforcePickupLimits,
        profitDisplayMode = profitDisplayMode
    )

    val previewConfig = draftConfig(config)
    val previewEstimatedMinutes = run {
        val km = parseEvalNumber(previewPickupKm).coerceIn(0.0, 100.0) +
            parseEvalNumber(previewTripKm).coerceIn(0.0, 500.0)
        if (km <= 0.0) 0 else kotlin.math.ceil(km * 60.0 / safeEstimatedSpeed()).toInt()
    }
    val previewResult: RideEvaluationResult = remember(
        previewFare, previewPickupKm, previewTripKm,
        previewConfig, variablePerKm, fixedPerHour
    ) {
        val pickupKm = parseEvalNumber(previewPickupKm).coerceIn(0.0, 100.0)
        val tripKm = parseEvalNumber(previewTripKm).coerceIn(0.0, 500.0)
        RideEvaluationEngine().evaluateOffer(
            offer = ParsedRideOffer(
                platform = com.example.data.local.RidePlatform.UBER,
                fareBrl = parseEvalNumber(previewFare).coerceIn(0.0, 5000.0),
                pickupDistanceKm = pickupKm,
                tripDistanceKm = tripKm,
                // O tempo é estimado pela distância dentro do motor.
                durationMinutes = 0,
                originText = "Embarque da prévia",
                destinationText = "Destino da prévia"
            ),
            config = previewConfig,
            fuelCostPerKmBrl = fuelPerKm,
            maintenanceCostPerKmBrl = maintenance + tiresWear,
            dailyFixedCostPerRideBrl = 0.0,
            neighborhoodRules = emptyList(),
            fixedCostPerHourBrl = fixedPerHour
        )
    }

    fun persist() {
        val estimatedMonthlyKm = (days * hours * 30).toDouble().coerceAtLeast(100.0)
        val consumptionValue = parseEvalNumber(consumption).coerceAtLeast(0.0)
        val combustionConsumption = if (isElectric) {
            profile?.referenceConsumptionKmPerL ?: 0.0
        } else {
            consumptionValue
        }
        val electricEfficiency = if (isElectric) {
            consumptionValue.coerceAtLeast(0.1)
        } else {
            (profile?.referenceEfficiencyKmPerKwh ?: 6.5).coerceAtLeast(0.1)
        }
        // Fase C: preservar detalhe não editado (seguro, IPVA, manutenção
        // mensal, pneus/ano, depreciação, km mensal) em vez de zerar.
        val resolvedCosts = VehicleCostPreservation.resolve(
            profile = profile,
            maintenancePerKmDraft = maintenance,
            tiresWearPerKmDraft = tiresWear,
            fixedMonthlyDraft = monthlyFixed,
            estimatedMonthlyKm = estimatedMonthlyKm
        )
        onSave(
            model.trim(),
            plate.trim().uppercase(),
            parseEvalNumber(tankLiters).coerceAtLeast(1.0),
            combustionConsumption,
            (monthlyFixed / days).coerceAtLeast(0.0),
            resolvedCosts.maintenancePerKmBrl,
            propulsion,
            parseEvalNumber(odometer),
            parseEvalNumber(batteryCapacity).coerceAtLeast(1.0),
            electricEfficiency,
            resolvedCosts.tireCostPerKmBrl,
            resolvedCosts.depreciationPerKmBrl,
            parseEvalNumber(fuelPrice).coerceAtLeast(0.0),
            resolvedCosts.financingMonthlyBrl,
            resolvedCosts.insuranceYearlyBrl,
            resolvedCosts.ipvaYearlyBrl,
            days,
            resolvedCosts.maintenanceMonthlyBrl,
            resolvedCosts.tiresYearlyBrl,
            resolvedCosts.monthlyKm
        )
        onUpdateOverlayConfig { current -> draftConfig(current) }
    }

    BackHandler { onBack() }

    Scaffold(
        containerColor = EvalBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Text(
                        text = "Custos e Avaliação de Corridas",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("evaluation_back")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar",
                            tint = TextPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = EvalBg)
            )
        },
        bottomBar = {
            Surface(color = EvalBg) {
                Button(
                    onClick = ::persist,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .height(RodaDimens.ButtonHeroHeight)
                        .testTag("evaluation_save_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EvalYellow,
                        contentColor = MidnightBg
                    )
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.width(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Salvar Alterações",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CostSummaryCard(
                variablePerKm = variablePerKm,
                fixedPerHour = fixedPerHour,
                totalPerKm = totalPerKm,
                fuelPerKm = fuelPerKm
            )

            SettingsTabStrip(
                tabs = EvalTab.entries.map { it.label },
                selectedIndex = activeTab.ordinal,
                onSelect = { activeTab = EvalTab.entries[it] },
                testTagPrefix = "evaluation_tab"
            )
            Text(
                "Salvar aplica os critérios na próxima oferta lida pelo robô.",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )

            when (activeTab) {
                EvalTab.COSTS -> {
                    EvalSection("COMBUSTÍVEL") {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            EvalNumberField(
                                label = if (isElectric) "Preço da energia (R$/kWh)" else "Preço da gasolina (R$/L)",
                                value = fuelPrice,
                                onValueChange = { fuelPrice = it },
                                placeholder = if (isElectric) "1,10" else "5,80",
                                testTag = "evaluation_fuel_price",
                                modifier = Modifier.weight(1f)
                            )
                            EvalNumberField(
                                label = if (isElectric) "Consumo (km/kWh)" else "Consumo médio (km/L)",
                                value = consumption,
                                onValueChange = { consumption = it },
                                placeholder = if (isElectric) "6,5" else "8,0",
                                testTag = "evaluation_consumption",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (fuelPerKm <= 0.0) {
                            Text(
                                "Preencha preço e consumo para o combustível entrar no cálculo.",
                                style = MaterialTheme.typography.labelSmall,
                                color = AlertAmber
                            )
                        } else {
                            Text(
                                "Combustível: ${evalMoney(fuelPerKm)}/km",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                    }

                    EvalSection("MANUTENÇÃO E DESGASTE") {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            EvalNumberField(
                                label = "Manutenção (R$/km)",
                                value = maintenancePerKm,
                                onValueChange = { maintenancePerKm = it },
                                placeholder = "0,00",
                                testTag = "evaluation_maintenance",
                                modifier = Modifier.weight(1f)
                            )
                            EvalNumberField(
                                label = "Pneus, desgaste e depreciação (R$/km)",
                                value = tiresWearPerKm,
                                onValueChange = { tiresWearPerKm = it },
                                placeholder = "0,00",
                                testTag = "evaluation_tires",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text(
                            "Esses valores são custos variáveis por quilômetro rodado.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }

                    EvalSection("OUTROS CUSTOS E ROTINA") {
                        EvalNumberField(
                            label = "Outros custos variáveis (R$/km)",
                            value = otherVariablePerKm,
                            onValueChange = { otherVariablePerKm = it },
                            placeholder = "0,00",
                            testTag = "evaluation_other_variable",
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            EvalNumberField(
                                label = "Custos fixos mensais (R$)",
                                value = fixedMonthly,
                                onValueChange = { fixedMonthly = it },
                                placeholder = "0,00",
                                testTag = "evaluation_fixed_monthly",
                                modifier = Modifier.weight(1f)
                            )
                            EvalNumberField(
                                label = "Dias trabalhados/mês",
                                value = workDays,
                                onValueChange = { workDays = it.filter { ch -> ch.isDigit() }.take(2) },
                                placeholder = "26",
                                keyboardType = KeyboardType.Number,
                                testTag = "evaluation_work_days",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        EvalNumberField(
                            label = "Horas trabalhadas por dia",
                            value = hoursPerDay,
                            onValueChange = { hoursPerDay = it.filter { ch -> ch.isDigit() }.take(2) },
                            placeholder = "8",
                            keyboardType = KeyboardType.Number,
                            testTag = "evaluation_hours_day",
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "Custo fixo: ${evalMoney(fixedPerHour)}/hora • ${evalMoney(monthlyFixed / days)}/dia",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }

                    EvalSection("DADOS DO VEÍCULO") {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            EvalNumberField(
                                label = "Modelo",
                                value = model,
                                onValueChange = { model = it },
                                placeholder = "Ex.: Onix",
                                testTag = "evaluation_vehicle_model",
                                keyboardType = KeyboardType.Text,
                                modifier = Modifier.weight(1.3f)
                            )
                            EvalNumberField(
                                label = "Placa",
                                value = plate,
                                onValueChange = { plate = it.take(8).uppercase() },
                                placeholder = "ABC1D23",
                                testTag = "evaluation_vehicle_plate",
                                keyboardType = KeyboardType.Text,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            EvalNumberField(
                                label = "Odômetro (km)",
                                value = odometer,
                                onValueChange = { odometer = it },
                                placeholder = "0",
                                testTag = "evaluation_vehicle_odometer",
                                modifier = Modifier.weight(1f)
                            )
                            EvalNumberField(
                                label = if (propulsion == VehiclePropulsionType.ELECTRIC) "Bateria (kWh)" else "Tanque (L)",
                                value = if (propulsion == VehiclePropulsionType.ELECTRIC) batteryCapacity else tankLiters,
                                onValueChange = {
                                    if (propulsion == VehiclePropulsionType.ELECTRIC) {
                                        batteryCapacity = it
                                    } else {
                                        tankLiters = it
                                    }
                                },
                                placeholder = if (propulsion == VehiclePropulsionType.ELECTRIC) "60" else "50",
                                testTag = "evaluation_vehicle_tank",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text(
                            "Esses dados não entram na nota; servem para custos e histórico.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }

                EvalTab.CRITERIA -> {
                    EvalSection("FAIXAS DE VALOR BRUTO POR KM") {
                        Text(
                            "Abaixo do mínimo = RUIM • entre mínimo e bom = MÉDIA • entre bom e ideal = BOA • ideal ou mais = ÓTIMA.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                        EvalNumberField(
                            label = "Valor mínimo por km (R$/km)",
                            value = targetPerKm,
                            onValueChange = { targetPerKm = it },
                            placeholder = "2,20",
                            testTag = "evaluation_min_per_km",
                            modifier = Modifier.fillMaxWidth()
                        )
                        EvalNumberField(
                            label = "Valor bom por km (R$/km)",
                            value = goodPerKm,
                            onValueChange = { goodPerKm = it },
                            placeholder = "2,50",
                            testTag = "evaluation_good_per_km",
                            modifier = Modifier.fillMaxWidth()
                        )
                        EvalNumberField(
                            label = "Valor ideal por km (R$/km)",
                            value = greatPerKm,
                            onValueChange = { greatPerKm = it },
                            placeholder = "3,00",
                            testTag = "evaluation_ideal_per_km",
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (safeGoodKm() <= safeTargetKm() || safeGreatKm() <= safeGoodKm()) {
                            Text(
                                "Ajuste as faixas em ordem crescente: mínimo < bom < ideal.",
                                style = MaterialTheme.typography.labelSmall,
                                color = AlertAmber
                            )
                        }
                    }

                    EvalSection("METAS E SEGURANÇA") {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            EvalNumberField(
                                label = "Ganho mínimo por hora (R$)",
                                value = targetPerHour,
                                onValueChange = { targetPerHour = it },
                                placeholder = "40",
                                digits = 0,
                                testTag = "evaluation_min_per_hour",
                                modifier = Modifier.weight(1f)
                            )
                            EvalNumberField(
                                label = "Lucro mínimo/corrida (R$)",
                                value = minProfitPerRide,
                                onValueChange = { minProfitPerRide = it },
                                placeholder = "5,00",
                                testTag = "evaluation_min_profit",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            EvalNumberField(
                                label = "Tempo máx. embarque (min)",
                                value = maxPickupMinutes,
                                onValueChange = { maxPickupMinutes = it.filter { ch -> ch.isDigit() }.take(2) },
                                placeholder = "10",
                                keyboardType = KeyboardType.Number,
                                testTag = "evaluation_max_pickup_minutes",
                                modifier = Modifier.weight(1f)
                            )
                            EvalNumberField(
                                label = "Distância máx. embarque (km)",
                                value = maxPickupKm,
                                onValueChange = { maxPickupKm = it },
                                placeholder = "3,0",
                                digits = 1,
                                testTag = "evaluation_max_pickup_km",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            EvalNumberField(
                                label = "Margem desejada (%)",
                                value = targetMargin,
                                onValueChange = { targetMargin = it },
                                placeholder = "30",
                                digits = 0,
                                testTag = "evaluation_margin",
                                modifier = Modifier.weight(1f)
                            )
                            EvalNumberField(
                                label = "Valor mínimo da oferta (R$)",
                                value = minFare,
                                onValueChange = { minFare = it },
                                placeholder = "10,00",
                                testTag = "evaluation_min_fare",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        EvalNumberField(
                            label = "Taxa da plataforma (%) — deixe 0 se o valor lido já é o repasse",
                            value = platformFeePercent,
                            onValueChange = { platformFeePercent = it },
                            placeholder = "0",
                            digits = 1,
                            testTag = "evaluation_platform_fee",
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "Ganho por hora, lucro mínimo e margem são líquidos: já descontam combustível, desgaste e custos fixos.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }

                    EvalSection("TEMPO ESTIMADO") {
                        EvalNumberField(
                            label = "Velocidade média para estimar o tempo (km/h)",
                            value = estimatedSpeed,
                            onValueChange = { estimatedSpeed = it },
                            placeholder = "30",
                            digits = 0,
                            testTag = "evaluation_estimated_speed",
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "O tempo total é calculado por distância ÷ velocidade, igual para todas as plataformas. O tempo do card não entra na conta.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }

                EvalTab.PREFERENCES -> {
                    EvalSection("CRITÉRIOS ATIVOS") {
                        CostToggleRow(
                            title = "Considerar combustível",
                            checked = includeFuel,
                            onCheckedChange = { includeFuel = it },
                            modifier = Modifier.testTag("evaluation_toggle_fuel")
                        )
                        CostToggleRow(
                            title = "Considerar manutenção e desgaste",
                            checked = includeMaintenance,
                            onCheckedChange = { includeMaintenance = it },
                            modifier = Modifier.testTag("evaluation_toggle_maintenance")
                        )
                        CostToggleRow(
                            title = "Considerar custos fixos",
                            checked = includeFixed,
                            onCheckedChange = { includeFixed = it },
                            modifier = Modifier.testTag("evaluation_toggle_fixed")
                        )
                        Text(
                            "A trava de prejuízo é sempre aplicada: uma corrida com lucro negativo nunca será BOA ou ÓTIMA.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                        CostToggleRow(
                            title = "Rebaixar embarque acima do limite",
                            checked = enforcePickupLimits,
                            onCheckedChange = { enforcePickupLimits = it },
                            modifier = Modifier.testTag("evaluation_toggle_pickup")
                        )
                    }

                    EvalSection("EXIBIÇÃO DE LUCRO") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(ProfitDisplayMode.PERCENTAGE, ProfitDisplayMode.NET_VALUE).forEach { mode ->
                                val selected = profitDisplayMode == mode
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) EvalYellow else EvalBg,
                                    border = BorderStroke(1.dp, if (selected) EvalYellow else EvalBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("evaluation_profit_${mode.name.lowercase()}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        TextButton(onClick = { profitDisplayMode = mode }) {
                                            Text(
                                                text = mode.label,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = if (selected) MidnightBg else TextSecondary,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    EvalSection("PRÉVIA DE CLASSIFICAÇÃO") {
                        Text(
                            "Simula uma oferta com os valores atuais. O resultado usa o mesmo motor do robô.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            EvalNumberField(
                                label = "Valor (R$)",
                                value = previewFare,
                                onValueChange = { previewFare = it },
                                placeholder = "22,00",
                                testTag = "evaluation_preview_fare",
                                modifier = Modifier.weight(1f)
                            )
                            EvalNumberField(
                                label = "Embarque (km)",
                                value = previewPickupKm,
                                onValueChange = { previewPickupKm = it },
                                placeholder = "1,2",
                                testTag = "evaluation_preview_pickup",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            EvalNumberField(
                                label = "Viagem (km)",
                                value = previewTripKm,
                                onValueChange = { previewTripKm = it },
                                placeholder = "6,0",
                                testTag = "evaluation_preview_trip",
                                modifier = Modifier.weight(1f)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Tempo estimado",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                                Text(
                                    "~${previewEstimatedMinutes} min (${safeEstimatedSpeed().toInt()} km/h)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                            }
                        }
                        PreviewResultCard(result = previewResult)
                    }

                    EvalSection("RESTAURAR") {
                        Text(
                            "Restaura apenas critérios e preferências de avaliação. Os custos do veículo não são alterados.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                        TextButton(
                            onClick = { showResetDialog = true },
                            modifier = Modifier.testTag("evaluation_restore_defaults")
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, tint = AlertAmber, modifier = Modifier.width(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Restaurar padrões", color = AlertAmber, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = EvalCard,
            title = { Text("Restaurar padrões?", color = TextPrimary) },
            text = {
                Text(
                    "Os critérios e preferências voltam ao padrão. Os custos do veículo continuam como estão.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val defaults = RideEvaluationConfig()
                        targetPerKm = evalInput(defaults.targetPerKmBrl)
                        goodPerKm = evalInput(defaults.goodPerKmBrl)
                        greatPerKm = evalInput(defaults.greatPerKmBrl)
                        targetPerHour = evalInput(defaults.targetPerHourBrl, 0)
                        maxPickupMinutes = defaults.maxPickupMinutes.toString()
                        maxPickupKm = evalInput(defaults.robotMaxPickupKm, 1)
                        minProfitPerRide = evalInput(defaults.minProfitPerRideBrl)
                        targetMargin = evalInput(defaults.targetProfitMarginPercent, 0)
                        minFare = evalInput(defaults.robotMinFareBrl)
                        platformFeePercent = evalInput(defaults.platformFeePercent, 1)
                        includeFuel = defaults.includeFuelCost
                        includeMaintenance = defaults.includeMaintenanceCost
                        includeFixed = defaults.includeFixedCost
                        enforcePickupLimits = defaults.enforcePickupLimits
                        profitDisplayMode = defaults.profitDisplayMode
                        showResetDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EvalYellow, contentColor = MidnightBg)
                ) {
                    Text("Restaurar", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancelar", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun CostSummaryCard(
    variablePerKm: Double,
    fixedPerHour: Double,
    totalPerKm: Double,
    fuelPerKm: Double
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = EvalCard,
        border = BorderStroke(1.dp, EvalYellow.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth().testTag("evaluation_cost_summary")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "CUSTO REAL ESTIMADO POR KM",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp),
                color = TextSecondary
            )
            Text(
                evalMoney(totalPerKm),
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = EvalYellow
            )
            Text(
                "Variável ${evalMoney(variablePerKm)}/km • Combustível ${evalMoney(fuelPerKm)}/km",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
            Text(
                "Fixo ${evalMoney(fixedPerHour)}/h • rateio estimado a 30 km/h",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
    }
}

@Composable
private fun EvalSection(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = EvalCard,
        border = BorderStroke(1.dp, EvalBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                title,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.0.sp),
                color = TextSecondary
            )
            content()
        }
    }
}

@Composable
private fun EvalNumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    testTag: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Decimal,
    digits: Int = 2
) {
    OutlinedTextField(
        value = value,
        onValueChange = { next ->
            val filtered = if (keyboardType == KeyboardType.Text) {
                next
            } else {
                val numeric = next.filter { ch -> ch.isDigit() || ch == ',' || ch == '.' }
                if (digits == 0) numeric.filter { it.isDigit() } else numeric
            }
            onValueChange(filtered)
        },
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        placeholder = { Text(placeholder, color = TextMuted) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(12.dp),
        colors = com.example.ui.theme.rodaFieldColors(),
        modifier = modifier.testTag(testTag)
    )
}

@Composable
private fun PreviewResultCard(result: RideEvaluationResult) {
    val accent = when (result.semaphoreGrade) {
        SemaphoreGrade.EXTRAORDINARIA -> Color(0xFF22D3EE)
        SemaphoreGrade.OTIMA -> ProfitGreen
        SemaphoreGrade.BOA -> ProfitGreen
        SemaphoreGrade.MEDIA -> AlertAmber
        SemaphoreGrade.RUIM, SemaphoreGrade.CATASTROFE -> AlertRed
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = EvalBg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth().testTag("evaluation_preview_result")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${result.semaphoreGrade.label.uppercase()} • ${result.rentabilityScore}/100",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = accent
                )
                Text(
                    "${result.dataQuality.name.lowercase().replaceFirstChar { it.uppercase() }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Text(
                "R$ ${"%.2f".format(Locale("pt", "BR"), result.grossPerKmBrl)}/km bruto • " +
                    "R$ ${"%.2f".format(Locale("pt", "BR"), result.netPerHourBrl)}/h líquido • " +
                    "lucro ${evalMoney(result.estimatedNetProfitBrl)}",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                textAlign = TextAlign.Start
            )
            Text(
                result.classificationReason,
                style = MaterialTheme.typography.bodySmall,
                color = accent
            )
        }
    }
}
