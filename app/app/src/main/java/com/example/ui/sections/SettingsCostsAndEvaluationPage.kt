package com.example.ui.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.RidePlatform
import com.example.data.local.VehicleProfileEntity
import com.example.data.local.VehiclePropulsionType
import com.example.domain.PtBrNumber
import com.example.domain.financial.VehicleCostPreservation
import com.example.domain.rides.ParsedRideOffer
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RideEvaluationEngine
import com.example.domain.rides.RideEvaluationResult
import com.example.domain.rides.SemaphoreGrade
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/** Modo da página: grupo 1 (carro e custos) ou grupo 2 (avaliação). */
internal enum class CostsEvaluationMode { CAR, EVALUATION }

/**
 * Grupos 1 e 2 de Ajustes (Fases D+E), sem abas e sem botão Salvar:
 * autosave por campo (debounce de 800ms + flush ao sair), validação
 * inline e gravação parcial — veículo via [onUpdateVehicleProfilePartial]
 * (só o campo editado, sem zerar vizinhos) e configuração via
 * [onUpdateOverlayConfig] (transformação sobre o valor mais recente).
 * O cabeçalho e o voltar são da casca ([SettingsScreen]).
 */
@Composable
internal fun SettingsCostsAndEvaluationPage(
    mode: CostsEvaluationMode,
    profile: VehicleProfileEntity?,
    config: RideEvaluationConfig,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    onUpdateVehicleProfilePartial: ((VehicleProfileEntity) -> VehicleProfileEntity) -> Unit,
    onUpdatePlannedWorkDays: (Int) -> Unit,
    onNavigateToGroup: (SettingsGroup) -> Unit,
    onNavigateToMaintenance: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsScreenBg)
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = SettingsBottomPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        when (mode) {
            CostsEvaluationMode.CAR -> CarCostsGroup(
                profile = profile,
                config = config,
                onUpdateOverlayConfig = onUpdateOverlayConfig,
                onUpdateVehicleProfilePartial = onUpdateVehicleProfilePartial,
                onUpdatePlannedWorkDays = onUpdatePlannedWorkDays,
                onNavigateToGroup = onNavigateToGroup,
                onNavigateToMaintenance = onNavigateToMaintenance
            )
            CostsEvaluationMode.EVALUATION -> EvaluationGroup(
                profile = profile,
                config = config,
                onUpdateOverlayConfig = onUpdateOverlayConfig,
                onNavigateToGroup = onNavigateToGroup
            )
        }
    }
}

/* ==================== GRUPO 1 · MEU CARRO E CUSTOS ==================== */

@Composable
private fun CarCostsGroup(
    profile: VehicleProfileEntity?,
    config: RideEvaluationConfig,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    onUpdateVehicleProfilePartial: ((VehicleProfileEntity) -> VehicleProfileEntity) -> Unit,
    onUpdatePlannedWorkDays: (Int) -> Unit,
    onNavigateToGroup: (SettingsGroup) -> Unit,
    onNavigateToMaintenance: () -> Unit
) {
    var propulsion by rememberSaveable(profile?.driverId) {
        mutableStateOf(vehiclePropulsionOf(profile))
    }
    LaunchedEffect(profile?.propulsionType) {
        profile?.let { propulsion = vehiclePropulsionOf(it) }
    }
    val isElectric = propulsion == VehiclePropulsionType.ELECTRIC

    // Textos hoisted para o resumo acompanhar a digitação. O preço compartilha
    // a coluna fuelPricePerLiterBrl (sem migração Room); os valores dos dois
    // tipos são lembrados na sessão e restaurados ao trocar a propulsão.
    var fuelPriceText by remember {
        mutableStateOf(settingsInput(profile?.fuelPricePerLiterBrl ?: 0.0))
    }
    var consumptionText by remember {
        mutableStateOf(
            settingsInput(VehicleCostPreservation.initialConsumption(profile), digits = 1)
        )
    }
    var maintenanceText by remember {
        mutableStateOf(settingsInput(profileMaintenancePerKm(profile)))
    }
    var tiresText by remember {
        mutableStateOf(settingsInput(profileTiresWearPerKm(profile)))
    }
    var otherVariableText by remember {
        mutableStateOf(settingsInput(config.otherVariableCostPerKmBrl, showZero = true))
    }
    var fixedMonthlyText by remember {
        mutableStateOf(
            settingsInput(profileFixedMonthly(profile, config.plannedWorkDaysPerMonth))
        )
    }
    var priceByPropulsion by remember {
        mutableStateOf<Map<VehiclePropulsionType, String>>(emptyMap())
    }

    val days = config.plannedWorkDaysPerMonth.coerceIn(1, 31)
    val hours = config.hoursWorkedPerDay.coerceAtLeast(1)
    val summary = computeVehicleCostSummary(
        fuelPrice = PtBrNumber.parseOrZero(fuelPriceText),
        consumption = PtBrNumber.parseOrZero(consumptionText),
        maintenancePerKm = PtBrNumber.parseOrZero(maintenanceText),
        tiresWearPerKm = PtBrNumber.parseOrZero(tiresText),
        otherVariablePerKm = PtBrNumber.parseOrZero(otherVariableText),
        fixedMonthly = PtBrNumber.parseOrZero(fixedMonthlyText),
        days = days,
        hoursPerDay = hours,
        config = config
    )

    fun saveAggregates(
        maintenanceDraft: Double = PtBrNumber.parseOrZero(maintenanceText),
        tiresDraft: Double = PtBrNumber.parseOrZero(tiresText),
        fixedDraft: Double = PtBrNumber.parseOrZero(fixedMonthlyText)
    ) {
        onUpdateVehicleProfilePartial { current ->
            val resolved = VehicleCostPreservation.resolve(
                profile = current,
                maintenancePerKmDraft = maintenanceDraft,
                tiresWearPerKmDraft = tiresDraft,
                fixedMonthlyDraft = fixedDraft,
                estimatedMonthlyKm = (days * hours * 30).toDouble().coerceAtLeast(100.0)
            )
            current.copy(
                maintenanceCostPerKmBrl = resolved.maintenancePerKmBrl,
                maintenanceMonthlyBrl = resolved.maintenanceMonthlyBrl,
                tireCostPerKmBrl = resolved.tireCostPerKmBrl,
                tiresYearlyBrl = resolved.tiresYearlyBrl,
                depreciationPerKmBrl = resolved.depreciationPerKmBrl,
                financingMonthlyBrl = resolved.financingMonthlyBrl,
                insuranceYearlyBrl = resolved.insuranceYearlyBrl,
                ipvaYearlyBrl = resolved.ipvaYearlyBrl,
                monthlyKm = resolved.monthlyKm,
                dailyFixedCostBrl = if (days > 0) fixedDraft / days else 0.0
            )
        }
    }

    fun switchPropulsion(next: VehiclePropulsionType) {
        if (next == propulsion) return
        priceByPropulsion = priceByPropulsion + (propulsion to fuelPriceText)
        propulsion = next
        val restoredPrice = priceByPropulsion[next]
        if (restoredPrice != null) {
            fuelPriceText = restoredPrice
        }
        consumptionText = settingsInput(
            if (next == VehiclePropulsionType.ELECTRIC) {
                profile?.referenceEfficiencyKmPerKwh ?: 6.5
            } else {
                profile?.referenceConsumptionKmPerL ?: 0.0
            },
            digits = 1
        )
        val priceToSave = restoredPrice?.let { PtBrNumber.parseOrNull(it) }
        onUpdateVehicleProfilePartial { current ->
            current.copy(
                propulsionType = next.name,
                fuelPricePerLiterBrl = priceToSave ?: current.fuelPricePerLiterBrl
            )
        }
    }

    // 1.1 Resumo do custo por km (respeita as chaves "Considerar…").
    SettingsSectionCard(
        title = "SEU CUSTO POR KM",
        borderColor = RodaYellow.copy(alpha = 0.55f),
        modifier = Modifier.testTag("evaluation_cost_summary")
    ) {
        Text(
            text = if (summary.calculable) {
                "${settingsMoney(summary.totalPerKm)}/km"
            } else {
                "—"
            },
            style = MaterialTheme.typography.headlineLarge.copy(
                fontWeight = FontWeight.ExtraBold
            ),
            color = RodaYellow
        )
        if (summary.calculable) {
            Text(
                text = "Variável ${settingsMoney(summary.variablePerKm)}/km • " +
                    "${if (isElectric) "Energia" else "Combustível"} " +
                    "${settingsMoney(summary.fuelPerKm)}/km • " +
                    "Fixo ${settingsMoney(summary.fixedPerHour)}/h",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        } else {
            Text(
                text = "Informe o preço e o consumo para ver seu custo por km.",
                style = MaterialTheme.typography.bodySmall,
                color = AlertAmber
            )
        }
        val included = buildList {
            if (config.includeFuelCost) add(if (isElectric) "energia" else "combustível")
            if (config.includeMaintenanceCost) add("manutenção e desgaste")
            if (config.includeFixedCost) add("custos fixos")
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (included.isEmpty()) {
                    "Nada entra na conta agora."
                } else {
                    "O que entra na conta: ${included.joinToString(", ")}."
                },
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = { onNavigateToGroup(SettingsGroup.EVALUATION) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("settings_car_consider_shortcut")
            ) {
                Text("Ajustar", color = RodaYellow, fontWeight = FontWeight.Bold)
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = RodaYellow,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }

    // 1.2–1.4, 1.13, 1.14 Veículo.
    SettingsSectionCard(title = "SEU CARRO") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AutosaveTextField(
                label = "Modelo",
                savedValue = profile?.vehicleModel.orEmpty(),
                onSave = { value ->
                    onUpdateVehicleProfilePartial { it.copy(vehicleModel = value) }
                },
                placeholder = "Ex.: Onix",
                maxLength = 40,
                capitalization = KeyboardCapitalization.Words,
                modifier = Modifier.weight(1.3f),
                testTag = "evaluation_vehicle_model"
            )
            AutosaveTextField(
                label = "Placa",
                savedValue = profile?.plate.orEmpty(),
                onSave = { value ->
                    onUpdateVehicleProfilePartial { it.copy(plate = value.uppercase()) }
                },
                placeholder = "ABC1D23",
                maxLength = 8,
                uppercase = true,
                capitalization = KeyboardCapitalization.Characters,
                validate = { value ->
                    if (value.isEmpty() ||
                        (value.length in 7..8 && value.all { it.isLetterOrDigit() })
                    ) {
                        null
                    } else {
                        "Placa com 7 ou 8 caracteres, letras e números."
                    }
                },
                modifier = Modifier.weight(1f),
                testTag = "evaluation_vehicle_plate"
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Propulsão",
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )
            SettingsSegmented(
                options = listOf("Combustão", "Elétrico"),
                selectedIndex = if (isElectric) 1 else 0,
                onSelect = { index ->
                    switchPropulsion(
                        if (index == 1) {
                            VehiclePropulsionType.ELECTRIC
                        } else {
                            VehiclePropulsionType.COMBUSTION
                        }
                    )
                },
                testTagPrefix = "evaluation_propulsion"
            )
            Text(
                "Trocar muda os rótulos de preço e consumo. " +
                    "Seus valores dos dois tipos ficam guardados.",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (isElectric) {
                AutosaveNumberField(
                    label = "Bateria (kWh)",
                    savedValue = (profile?.batteryCapacityKwh ?: 60.0).coerceAtLeast(1.0),
                    onSave = { value ->
                        onUpdateVehicleProfilePartial { it.copy(batteryCapacityKwh = value) }
                    },
                    validate = rangeValidator(10.0, 200.0, "kWh"),
                    digits = 1,
                    helperText = "Capacidade útil da bateria, para estimar autonomia.",
                    modifier = Modifier.weight(1f),
                    testTag = "evaluation_vehicle_tank"
                )
            } else {
                AutosaveNumberField(
                    label = "Tanque (L)",
                    savedValue = (profile?.tankCapacityLiters ?: 50.0).coerceAtLeast(1.0),
                    onSave = { value ->
                        onUpdateVehicleProfilePartial { it.copy(tankCapacityLiters = value) }
                    },
                    validate = rangeValidator(10.0, 150.0, "L"),
                    digits = 1,
                    helperText = "Capacidade do tanque, para estimar autonomia.",
                    modifier = Modifier.weight(1f),
                    testTag = "evaluation_vehicle_tank"
                )
            }
            AutosaveNumberField(
                label = "Odômetro (km)",
                savedValue = profile?.currentOdometerKm ?: 0.0,
                onSave = { value ->
                    onUpdateVehicleProfilePartial { it.copy(currentOdometerKm = value) }
                },
                validate = rangeValidator(0.0, 2_000_000.0, "km"),
                digits = 0,
                emptyAsZero = true,
                helperText = "Km atual do painel. Pode corrigir para baixo se digitou errado.",
                modifier = Modifier.weight(1f),
                testTag = "evaluation_vehicle_odometer"
            )
        }
    }

    // 1.5–1.9 Custo de rodar.
    SettingsSectionCard(title = "CUSTO DE RODAR") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AutosaveNumberField(
                label = if (isElectric) "Preço da energia (R$/kWh)" else "Preço da gasolina (R$/L)",
                text = fuelPriceText,
                onTextChange = { fuelPriceText = it },
                savedValue = profile?.fuelPricePerLiterBrl ?: 0.0,
                onSave = { value ->
                    onUpdateVehicleProfilePartial { it.copy(fuelPricePerLiterBrl = value) }
                },
                validate = rangeValidator(
                    0.0,
                    if (isElectric) 10.0 else 20.0,
                    if (isElectric) "R$/kWh" else "R$/L"
                ),
                emptyAsZero = true,
                placeholder = if (isElectric) "1,10" else "5,80",
                helperText = if (isElectric) {
                    "Quanto você paga no kWh, já com taxas."
                } else {
                    "Quanto você paga no litro. Sem isso, o app estima R$ 5,80/L."
                },
                modifier = Modifier.weight(1f),
                testTag = "evaluation_fuel_price"
            )
            AutosaveNumberField(
                label = if (isElectric) "Consumo médio (km/kWh)" else "Consumo médio (km/L)",
                text = consumptionText,
                onTextChange = { consumptionText = it },
                savedValue = if (isElectric) {
                    profile?.referenceEfficiencyKmPerKwh ?: 6.5
                } else {
                    profile?.referenceConsumptionKmPerL ?: 0.0
                },
                onSave = { value ->
                    onUpdateVehicleProfilePartial { current ->
                        if (isElectric) {
                            current.copy(referenceEfficiencyKmPerKwh = value)
                        } else {
                            current.copy(referenceConsumptionKmPerL = value)
                        }
                    }
                },
                validate = { value ->
                    when {
                        value == null -> if (isElectric) "Preencha um valor." else null
                        value == 0.0 && !isElectric -> null
                        value < 1.0 -> "Mínimo de 1,0 ${if (isElectric) "km/kWh" else "km/L"}."
                        value > if (isElectric) 15.0 else 40.0 ->
                            "Máximo de ${if (isElectric) "15,0 km/kWh" else "40,0 km/L"}."
                        else -> null
                    }
                },
                digits = 1,
                emptyAsZero = !isElectric,
                placeholder = if (isElectric) "6,5" else "8,0",
                helperText = if (isElectric) {
                    "Quantos km seu carro faz com 1 kWh."
                } else {
                    "Quantos km seu carro faz com 1 litro na cidade."
                },
                modifier = Modifier.weight(1f),
                testTag = "evaluation_consumption"
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AutosaveNumberField(
                label = "Manutenção (R$/km)",
                text = maintenanceText,
                onTextChange = { maintenanceText = it },
                savedValue = profileMaintenancePerKm(profile),
                onSave = { value -> saveAggregates(maintenanceDraft = value) },
                validate = rangeValidator(0.0, 2.0, "R$/km"),
                emptyAsZero = true,
                placeholder = "0,00",
                helperText = "Óleo, freio, revisão… Ex.: R$ 300 a cada 10.000 km = 0,03.",
                modifier = Modifier.weight(1f),
                testTag = "evaluation_maintenance"
            )
            AutosaveNumberField(
                label = "Pneus e desgaste (R$/km)",
                text = tiresText,
                onTextChange = { tiresText = it },
                savedValue = profileTiresWearPerKm(profile),
                onSave = { value -> saveAggregates(tiresDraft = value) },
                validate = rangeValidator(0.0, 2.0, "R$/km"),
                emptyAsZero = true,
                placeholder = "0,00",
                helperText = "Pneus e desvalorização do carro por km rodado.",
                modifier = Modifier.weight(1f),
                testTag = "evaluation_tires"
            )
        }
        AutosaveNumberField(
            label = "Outros custos variáveis (R$/km)",
            text = otherVariableText,
            onTextChange = { otherVariableText = it },
            savedValue = config.otherVariableCostPerKmBrl,
            onSave = { value ->
                onUpdateOverlayConfig { it.copy(otherVariableCostPerKmBrl = value) }
            },
            validate = rangeValidator(0.0, 2.0, "R$/km"),
            showZero = true,
            emptyAsZero = true,
            placeholder = "0,00",
            helperText = "Lavagem, pedágio frequente e afins, por km. Só entra se " +
                "'Considerar manutenção e desgaste' estiver ligado.",
            modifier = Modifier.fillMaxWidth(),
            testTag = "evaluation_other_variable"
        )
    }

    // 1.10–1.12 Custos fixos e ritmo.
    SettingsSectionCard(title = "CUSTOS FIXOS E RITMO") {
        val legacyMonthly = ((profile?.insuranceYearlyBrl ?: 0.0) +
            (profile?.ipvaYearlyBrl ?: 0.0)) / 12.0
        AutosaveNumberField(
            label = "Custos fixos mensais (R$/mês)",
            text = fixedMonthlyText,
            onTextChange = { fixedMonthlyText = it },
            savedValue = profileFixedMonthly(profile, config.plannedWorkDaysPerMonth),
            onSave = { value -> saveAggregates(fixedDraft = value) },
            validate = rangeValidator(0.0, 20_000.0, "R$/mês"),
            emptyAsZero = true,
            placeholder = "0,00",
            helperText = buildString {
                append(
                    "Financiamento, seguro e IPVA somados, por mês. " +
                        "O app rateia pelos seus dias e horas."
                )
                if (legacyMonthly > 0.0) {
                    append(" Inclui seguro e IPVA antigos: ${settingsMoney(legacyMonthly)}/mês.")
                }
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "evaluation_fixed_monthly"
        )
        SettingsStepperRow(
            label = "Dias trabalhados no mês",
            valueText = "$days",
            onMinus = { onUpdatePlannedWorkDays(days - 1) },
            onPlus = { onUpdatePlannedWorkDays(days + 1) },
            minusEnabled = days > 1,
            plusEnabled = days < 31,
            helperText = "Usado para ratear o custo fixo e converter suas metas. " +
                "É o mesmo campo da tela Metas.",
            testTag = "evaluation_work_days"
        )
        SettingsStepperRow(
            label = "Horas trabalhadas por dia",
            valueText = "$hours h",
            onMinus = {
                onUpdateOverlayConfig {
                    it.copy(hoursWorkedPerDay = (it.hoursWorkedPerDay - 1).coerceAtLeast(1))
                }
            },
            onPlus = {
                onUpdateOverlayConfig {
                    it.copy(hoursWorkedPerDay = (it.hoursWorkedPerDay + 1).coerceAtMost(16))
                }
            },
            minusEnabled = hours > 1,
            plusEnabled = hours < 16,
            helperText = "Sua jornada média. Usado só para ratear o custo fixo.",
            testTag = "evaluation_hours_day"
        )
        Text(
            text = "Custo fixo: ${settingsMoney(summary.fixedPerHour)}/hora • " +
                "${settingsMoney(PtBrNumber.parseOrZero(fixedMonthlyText) / days)}/dia",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
    }

    // Atalho direto para a Manutenção (condição da Fase B).
    SettingsSectionCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable { onNavigateToMaintenance() }
                .testTag("settings_car_maintenance_link"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Manutenção",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = TextPrimary
                )
                Text(
                    "Óleo, freios, pneus e revisões do carro",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = TextMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/* ==================== GRUPO 2 · AVALIAÇÃO DE CORRIDAS ==================== */

@Composable
private fun EvaluationGroup(
    profile: VehicleProfileEntity?,
    config: RideEvaluationConfig,
    onUpdateOverlayConfig: ((RideEvaluationConfig) -> RideEvaluationConfig) -> Unit,
    onNavigateToGroup: (SettingsGroup) -> Unit
) {
    var advancedExpanded by rememberSaveable { mutableStateOf(false) }
    var showRestoreDialog by rememberSaveable { mutableStateOf(false) }

    // 2.1 Faixas por km, ordem crescente validada (não grava fora de ordem).
    SettingsSectionCard(title = "VALOR POR KM (BRUTO, COM EMBARQUE)") {
        val bands = listOf(
            BandField(
                label = "Péssima abaixo de",
                savedValue = config.badPerKmBrl,
                testTag = "evaluation_bad_per_km",
                color = AlertRed,
                previous = null,
                next = config.targetPerKmBrl,
                onSave = { value -> onUpdateOverlayConfig { it.copy(badPerKmBrl = value) } }
            ),
            BandField(
                label = "Mínimo aceitável",
                savedValue = config.targetPerKmBrl,
                testTag = "evaluation_min_per_km",
                color = AlertAmber,
                previous = config.badPerKmBrl,
                next = config.goodPerKmBrl,
                onSave = { value -> onUpdateOverlayConfig { it.copy(targetPerKmBrl = value) } }
            ),
            BandField(
                label = "Bom a partir de",
                savedValue = config.goodPerKmBrl,
                testTag = "evaluation_good_per_km",
                color = ProfitGreen,
                previous = config.targetPerKmBrl,
                next = config.greatPerKmBrl,
                onSave = { value -> onUpdateOverlayConfig { it.copy(goodPerKmBrl = value) } }
            ),
            BandField(
                label = "Ideal a partir de",
                savedValue = config.greatPerKmBrl,
                testTag = "evaluation_ideal_per_km",
                color = ProfitGreen,
                previous = config.goodPerKmBrl,
                next = config.extraordinaryPerKmBrl,
                onSave = { value -> onUpdateOverlayConfig { it.copy(greatPerKmBrl = value) } }
            ),
            BandField(
                label = "Extraordinária a partir de",
                savedValue = config.extraordinaryPerKmBrl,
                testTag = "evaluation_extraordinary_per_km",
                color = Color(0xFF22D3EE),
                previous = config.greatPerKmBrl,
                next = null,
                onSave = { value ->
                    onUpdateOverlayConfig { it.copy(extraordinaryPerKmBrl = value) }
                }
            )
        )
        bands.forEach { band ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(band.color)
                )
                AutosaveNumberField(
                    label = "${band.label} (R$/km)",
                    savedValue = band.savedValue,
                    onSave = band.onSave,
                    validate = { value -> validateBand(value, band.previous, band.next) },
                    modifier = Modifier.weight(1f),
                    testTag = band.testTag
                )
            }
        }
        Text(
            "A nota nunca passa da faixa do R$/km, mesmo se o resto for bom.",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
    }

    // 2.2–2.6 Outras travas da nota.
    SettingsSectionCard(title = "OUTRAS TRAVAS DA NOTA") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AutosaveNumberField(
                label = "Ganho mínimo por hora (R$/h)",
                savedValue = config.targetPerHourBrl,
                onSave = { value -> onUpdateOverlayConfig { it.copy(targetPerHourBrl = value) } },
                validate = rangeValidator(1.0, 500.0, "R$/h"),
                digits = 0,
                helperText = "Lucro líquido por hora. Abaixo disso, a nota não passa de Média.",
                modifier = Modifier.weight(1f),
                testTag = "evaluation_min_per_hour"
            )
            AutosaveNumberField(
                label = "Lucro mínimo por corrida (R$)",
                savedValue = config.minProfitPerRideBrl,
                onSave = { value ->
                    onUpdateOverlayConfig { it.copy(minProfitPerRideBrl = value) }
                },
                validate = rangeValidator(0.0, 200.0, "R$"),
                showZero = true,
                emptyAsZero = true,
                helperText = "Lucro líquido mínimo para a corrida valer a pena.",
                modifier = Modifier.weight(1f),
                testTag = "evaluation_min_profit"
            )
        }
        AutosaveNumberField(
            label = "Margem desejada (%)",
            savedValue = config.targetProfitMarginPercent,
            onSave = { value ->
                onUpdateOverlayConfig { it.copy(targetProfitMarginPercent = value) }
            },
            validate = { value ->
                when {
                    value == null -> "Preencha um valor."
                    value < 1 -> "Mínimo de 1%."
                    value > 90 -> "Máximo de 90%."
                    else -> null
                }
            },
            digits = 0,
            helperText = "Quanto do valor da corrida você quer que sobre como lucro.",
            modifier = Modifier.fillMaxWidth(),
            testTag = "evaluation_margin"
        )
        SettingsStepperRow(
            label = "Embarque máximo",
            valueText = "${config.maxPickupMinutes} min",
            onMinus = {
                onUpdateOverlayConfig {
                    it.copy(maxPickupMinutes = (it.maxPickupMinutes - 1).coerceAtLeast(1))
                }
            },
            onPlus = {
                onUpdateOverlayConfig {
                    it.copy(maxPickupMinutes = (it.maxPickupMinutes + 1).coerceAtMost(60))
                }
            },
            minusEnabled = config.maxPickupMinutes > 1,
            plusEnabled = config.maxPickupMinutes < 60,
            helperText = "Tempo máximo até o passageiro. Acima disso a nota cai para " +
                "Média, se a chave abaixo estiver ligada.",
            testTag = "evaluation_max_pickup_minutes"
        )
        val robotForPickup = config.robots.firstOrNull { it.enabled }
            ?: config.robots.firstOrNull()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (robotForPickup != null) {
                    // Resumo pelo nome do perfil (sem número fixo): cada
                    // perfil pode ter o próprio limite de embarque.
                    "Embarque máximo: ${settingsDecimal(robotForPickup.maxPickupKm, 1)} km " +
                        "(perfil ${robotForPickup.name}; outros perfis podem " +
                        "ter limite próprio)"
                } else {
                    "Embarque máximo em km: limite definido em cada perfil do robô."
                },
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = { onNavigateToGroup(SettingsGroup.ROBOT) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("evaluation_pickup_km_shortcut")
            ) {
                Text("Ajustar", color = RodaYellow, fontWeight = FontWeight.Bold)
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = RodaYellow,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        CostToggleRow(
            title = "Rebaixar nota se o embarque passar do limite",
            subtitle = "Desligado, embarque longe não derruba a nota " +
                "(o robô continua barrando pelos limites dele).",
            checked = config.enforcePickupLimits,
            onCheckedChange = { checked ->
                onUpdateOverlayConfig { it.copy(enforcePickupLimits = checked) }
            },
            modifier = Modifier.testTag("evaluation_toggle_pickup")
        )
    }

    // 2.7 O que entra no custo (único lugar das chaves "Considerar…").
    SettingsSectionCard(title = "O QUE ENTRA NO CUSTO") {
        CostToggleRow(
            title = "Considerar combustível",
            subtitle = "Desconta gasolina/energia do lucro estimado.",
            checked = config.includeFuelCost,
            onCheckedChange = { checked ->
                onUpdateOverlayConfig { it.copy(includeFuelCost = checked) }
            },
            modifier = Modifier.testTag("evaluation_toggle_fuel")
        )
        CostToggleRow(
            title = "Considerar manutenção e desgaste",
            subtitle = "Desconta manutenção, pneus e outros custos variáveis.",
            checked = config.includeMaintenanceCost,
            onCheckedChange = { checked ->
                onUpdateOverlayConfig { it.copy(includeMaintenanceCost = checked) }
            },
            modifier = Modifier.testTag("evaluation_toggle_maintenance")
        )
        CostToggleRow(
            title = "Considerar custos fixos",
            subtitle = "Desconta financiamento, seguro e IPVA rateados por hora.",
            checked = config.includeFixedCost,
            onCheckedChange = { checked ->
                onUpdateOverlayConfig { it.copy(includeFixedCost = checked) }
            },
            modifier = Modifier.testTag("evaluation_toggle_fixed")
        )
        Text(
            "A trava de prejuízo é sempre aplicada: uma corrida com lucro " +
                "negativo nunca será Boa ou Excelente.",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
    }

    // 2.8 Prévia de classificação (simulação, não salva).
    EvaluationPreview(profile = profile, config = config)

    // 2.9 Avançado recolhido.
    SettingsExpandableSection(
        title = "Avançado",
        subtitle = "Velocidade média estimada e taxa da plataforma",
        expanded = advancedExpanded,
        onToggle = { advancedExpanded = it },
        testTag = "evaluation_advanced_header"
    ) {
        AutosaveNumberField(
            label = "Velocidade média estimada (km/h)",
            savedValue = config.estimatedTimeSpeedKmh,
            onSave = { value ->
                onUpdateOverlayConfig { it.copy(estimatedTimeSpeedKmh = value) }
            },
            validate = { value ->
                when {
                    value == null -> "Preencha um valor."
                    value < 0 -> "Mínimo de 0 km/h."
                    value > 80 -> "Máximo de 80 km/h."
                    else -> null
                }
            },
            digits = 0,
            showZero = true,
            emptyAsZero = true,
            helperText = "Para estimar o tempo quando a plataforma não mostra. " +
                "0 usa o tempo do cartão da oferta.",
            modifier = Modifier.fillMaxWidth(),
            testTag = "evaluation_estimated_speed"
        )
        AutosaveNumberField(
            label = "Taxa da plataforma (%)",
            savedValue = config.platformFeePercent,
            onSave = { value ->
                onUpdateOverlayConfig { it.copy(platformFeePercent = value) }
            },
            validate = rangeValidator(0.0, 30.0, "%"),
            digits = 1,
            showZero = true,
            emptyAsZero = true,
            helperText = "Só preencha se o valor lido for antes da taxa. Se já for " +
                "seu repasse, deixe 0 para não descontar duas vezes.",
            modifier = Modifier.fillMaxWidth(),
            testTag = "evaluation_platform_fee"
        )
    }

    // 2.10 Restaurar padrões do grupo (gravação imediata após diálogo).
    TextButton(
        onClick = { showRestoreDialog = true },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("evaluation_restore_defaults")
    ) {
        Text(
            "Restaurar padrões deste grupo",
            color = AlertRed,
            fontWeight = FontWeight.Bold
        )
    }

    if (showRestoreDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            containerColor = CardNavy,
            title = { Text("Restaurar padrões?", color = TextPrimary) },
            text = {
                Text(
                    "As faixas e travas de 'Avaliação de corridas' voltam ao padrão " +
                        "de fábrica. Custos, metas, robô e cartão não mudam.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val defaults = RideEvaluationConfig()
                        onUpdateOverlayConfig { current ->
                            current.copy(
                                badPerKmBrl = defaults.badPerKmBrl,
                                targetPerKmBrl = defaults.targetPerKmBrl,
                                goodPerKmBrl = defaults.goodPerKmBrl,
                                greatPerKmBrl = defaults.greatPerKmBrl,
                                extraordinaryPerKmBrl = defaults.extraordinaryPerKmBrl,
                                targetPerHourBrl = defaults.targetPerHourBrl,
                                minProfitPerRideBrl = defaults.minProfitPerRideBrl,
                                targetProfitMarginPercent = defaults.targetProfitMarginPercent,
                                maxPickupMinutes = defaults.maxPickupMinutes,
                                enforcePickupLimits = defaults.enforcePickupLimits,
                                includeFuelCost = defaults.includeFuelCost,
                                includeMaintenanceCost = defaults.includeMaintenanceCost,
                                includeFixedCost = defaults.includeFixedCost,
                                estimatedTimeSpeedKmh = defaults.estimatedTimeSpeedKmh,
                                platformFeePercent = defaults.platformFeePercent
                            )
                        }
                        showRestoreDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RodaYellow,
                        contentColor = MidnightBg
                    )
                ) {
                    Text("Restaurar", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreDialog = false }) {
                    Text("Cancelar", color = TextSecondary)
                }
            }
        )
    }
}

private data class BandField(
    val label: String,
    val savedValue: Double,
    val testTag: String,
    val color: Color,
    val previous: Double?,
    val next: Double?,
    val onSave: (Double) -> Unit
)

/** Ordem estritamente crescente com diferença mínima de 0,05 R$/km. */
private fun validateBand(value: Double?, previous: Double?, next: Double?): String? =
    when {
        value == null -> "Preencha um valor."
        value < 0.10 -> "Mínimo de 0,10 R$/km."
        value > 20.0 -> "Máximo de 20,00 R$/km."
        previous != null && value < previous + 0.05 && next != null ->
            "Precisa ficar entre ${settingsDecimal(previous)} e " +
                "${settingsDecimal(next)} R$/km."
        previous != null && value < previous + 0.05 ->
            "Precisa ser maior que ${settingsDecimal(previous)} R$/km."
        next != null && value > next - 0.05 && previous != null ->
            "Precisa ficar entre ${settingsDecimal(previous)} e " +
                "${settingsDecimal(next)} R$/km."
        next != null && value > next - 0.05 ->
            "Precisa ser menor que ${settingsDecimal(next)} R$/km."
        else -> null
    }

@Composable
private fun EvaluationPreview(
    profile: VehicleProfileEntity?,
    config: RideEvaluationConfig
) {
    var previewFare by rememberSaveable { mutableStateOf("22,00") }
    var previewPickupKm by rememberSaveable { mutableStateOf("1,2") }
    var previewTripKm by rememberSaveable { mutableStateOf("6,0") }

    val consumption = VehicleCostPreservation.initialConsumption(profile)
    val fuelPerKm = if (consumption > 0.0) {
        (profile?.fuelPricePerLiterBrl ?: 0.0) / consumption
    } else {
        0.0
    }
    val summary = savedVehicleCostSummary(profile, config)
    val result: RideEvaluationResult = remember(
        previewFare, previewPickupKm, previewTripKm, config, profile
    ) {
        RideEvaluationEngine().evaluateOffer(
            offer = ParsedRideOffer(
                platform = RidePlatform.UBER,
                fareBrl = PtBrNumber.parseOrZero(previewFare).coerceIn(0.0, 2000.0),
                pickupDistanceKm = PtBrNumber.parseOrZero(previewPickupKm)
                    .coerceIn(0.0, 300.0),
                tripDistanceKm = PtBrNumber.parseOrZero(previewTripKm)
                    .coerceIn(0.0, 300.0),
                durationMinutes = 0,
                originText = "Embarque da prévia",
                destinationText = "Destino da prévia"
            ),
            config = config,
            fuelCostPerKmBrl = fuelPerKm,
            maintenanceCostPerKmBrl = profileMaintenancePerKm(profile) +
                profileTiresWearPerKm(profile) + config.otherVariableCostPerKmBrl,
            dailyFixedCostPerRideBrl = 0.0,
            neighborhoodRules = emptyList(),
            fixedCostPerHourBrl = if (config.includeFixedCost) {
                summary.fixedPerHour
            } else {
                // O motor já respeita a chave; passa o valor bruto rateado.
                val fixedMonthly = profileFixedMonthly(
                    profile,
                    config.plannedWorkDaysPerMonth
                )
                if (fixedMonthly > 0.0) {
                    fixedMonthly / (
                        config.plannedWorkDaysPerMonth.coerceIn(1, 31) *
                            config.hoursWorkedPerDay.coerceAtLeast(1)
                        ).toDouble()
                } else {
                    0.0
                }
            }
        )
    }

    SettingsSectionCard(title = "TESTE UMA CORRIDA") {
        Text(
            "Simulação com as regras atuais. Nada aqui é salvo.",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PreviewField(
                label = "Valor (R$)",
                value = previewFare,
                onValueChange = { previewFare = it },
                testTag = "evaluation_preview_fare",
                modifier = Modifier.weight(1f)
            )
            PreviewField(
                label = "Embarque (km)",
                value = previewPickupKm,
                onValueChange = { previewPickupKm = it },
                testTag = "evaluation_preview_pickup",
                modifier = Modifier.weight(1f)
            )
            PreviewField(
                label = "Viagem (km)",
                value = previewTripKm,
                onValueChange = { previewTripKm = it },
                testTag = "evaluation_preview_trip",
                modifier = Modifier.weight(1f)
            )
        }
        PreviewResultCard(result = result)
    }
}

@Composable
private fun PreviewField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    androidx.compose.material3.OutlinedTextField(
        value = value,
        onValueChange = { next ->
            onValueChange(next.filter { it.isDigit() || it == ',' || it == '.' })
        },
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        singleLine = true,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
        ),
        shape = RoundedCornerShape(12.dp),
        colors = semaforoFieldColors(),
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
        color = MidnightBg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth().testTag("evaluation_preview_result")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                "${result.semaphoreGrade.label.uppercase()} • ${result.rentabilityScore}/100",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold
                ),
                color = accent
            )
            Text(
                "${settingsMoney(result.grossPerKmBrl)}/km bruto • " +
                    "${settingsMoney(result.netPerHourBrl)}/h líquido • " +
                    "lucro ${settingsMoney(result.estimatedNetProfitBrl)}",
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
    Spacer(modifier = Modifier.height(2.dp))
}
