package com.example.domain.financial

import com.example.core.time.RodaTime
import com.example.data.local.ExpenseCategory
import com.example.data.local.ExpenseEntity
import com.example.data.local.FuelingEntity
import com.example.data.local.JourneyEntity
import com.example.data.local.RideEntity
import com.example.data.local.RidePlatform
import com.example.data.local.VehicleProfileEntity
import com.example.data.local.VehiclePropulsionType
import com.example.domain.journey.OdometerInput
import com.example.domain.rides.RideEvaluationConfig

data class VehicleIndicators(
    val averageConsumptionKmPerL: Double?,
    val estimatedAutonomyKm: Double?,
    val costPerKmBrl: Double?,
    val latestFuelPricePerL: Double?,
    val dataOriginLabel: String?,
    val fuelCostPerKmBrl: Double? = null,
    val maintenanceCostPerKmBrl: Double = 0.0,
    val tireCostPerKmBrl: Double = 0.0,
    val depreciationPerKmBrl: Double = 0.0,
    val propulsionType: VehiclePropulsionType = VehiclePropulsionType.COMBUSTION,
    val energyUnitLabel: String = "L",
    val efficiencyUnitLabel: String = "km/L"
)

data class JourneyCoverageSnapshot(
    val coverageRatio: Float,
    val coveragePercent: Double,
    val accumulatedCostsBrl: Double,
    val realNetProfitBrl: Double,
    val amountNeededToCoverCostsBrl: Double,
    val hasCostBaseline: Boolean
)

data class HomeFinancialSummary(
    val todayGrossRevenueBrl: Double,
    val todayNetRideEarningsBrl: Double,
    val todayRidesCount: Int,
    val profitMarginPercent: Double?,
    val todayDistanceKm: Double,
    val vehicleIndicators: VehicleIndicators,
    val coverage: JourneyCoverageSnapshot,
    val todayExpensesBrl: Double = 0.0,
    val overlappingExpensesSavedBrl: Double = 0.0
)

data class PlatformBreakdown(
    val platformKey: String,
    val displayName: String,
    val ridesCount: Int,
    val grossRevenueBrl: Double,
    val netEarningsBrl: Double,
    val estimatedCostBrl: Double,
    val realNetProfitBrl: Double,
    val sharePercent: Double
)

data class PeriodMetricsSummary(
    val label: String,
    val grossRevenueBrl: Double,
    val netRideEarningsBrl: Double,
    val estimatedCostsBrl: Double,
    val realNetProfitBrl: Double,
    val ridesCount: Int,
    val totalDistanceKm: Double,
    val totalMinutes: Int,
    val earningsPerKmBrl: Double?,
    val earningsPerHourBrl: Double?,
    val profitMarginPercent: Double?,
    val averageConsumptionKmPerL: Double?,
    val emptyKm: Double = 0.0,
    /** Km de jornada registrados. Se for 0, nao ha base para calcular km vazio. */
    val journeyDistanceKm: Double = 0.0,
    val fixedCostsAccumulatedBrl: Double = 0.0,
    val fixedCostsCoveragePercent: Double? = null,
    val projectedMonthFixedCoveragePercent: Double? = null,
    val platformBreakdowns: List<PlatformBreakdown> = emptyList(),
    val extraExpensesBrl: Double = 0.0,
    val overlappingExpensesSavedBrl: Double = 0.0
)

data class DeduplicatedOperatingCostBreakdown(
    val variablePlusManualTotalBrl: Double,
    val manualExpensesTotalBrl: Double,
    val overlappingSavedBrl: Double,
    val effectiveVariableCostBrl: Double
)

/**
 * Core RodaNorte financial engine.
 * - Supports Combustion (km/L), Hybrid, and Electric Vehicles (km/kWh & battery autonomy).
 * - Preserves separation between gross platform fare, platform fee (already retained),
 *   net ride payout, operating costs (energy + maintenance + tires + depreciation + fixed), and real net profit.
 * - Never duplicates platform fees.
 * - Returns null for indicators when real data is absent rather than inventing figures.
 */
class FinancialEngine {

    fun startOfTodayMillis(nowMillis: Long = System.currentTimeMillis()): Long =
        RodaTime.startOfDayMillis(nowMillis)

    /**
     * Rede de seguranca para dados antigos gravados com odometro absurdo
     * (ex.: 193.166 km em um turno). Evita que o painel mostre custos negativos
     * de centenas de milhares de reais enquanto o motorista corrige o turno.
     */
    private fun plausibleDistanceKm(value: Double): Double = when {
        !value.isFinite() || value <= 0.0 -> 0.0
        value > OdometerInput.MAX_PLAUSIBLE_SHIFT_DISTANCE_KM ->
            OdometerInput.MAX_PLAUSIBLE_SHIFT_DISTANCE_KM
        else -> value
    }

    fun calculateVehicleIndicators(
        fuelings: List<FuelingEntity>,
        vehicleProfile: VehicleProfileEntity?,
        fallbackFuelPricePerL: Double? = null
    ): VehicleIndicators {
        val propulsion = vehicleProfile?.propulsionType
            ?.let { runCatching { VehiclePropulsionType.valueOf(it) }.getOrNull() }
            ?: VehiclePropulsionType.COMBUSTION

        val isElectric = propulsion == VehiclePropulsionType.ELECTRIC

        val sortedAsc = fuelings
            .filter { if (isElectric) it.isElectricCharge else true }
            .ifEmpty { fuelings }
            .sortedBy { it.timestampMillis }

        val latestFueling = sortedAsc.lastOrNull()
        val latestPrice = latestFueling?.pricePerLiter ?: fallbackFuelPricePerL?.takeIf { it > 0.0 }

        val withOdo = sortedAsc.filter { it.odometerKm != null && it.odometerKm > 0.0 && it.liters > 0.0 }
        var totalDeltaKm = 0.0
        var totalEnergyUsed = 0.0
        for (i in 1 until withOdo.size) {
            val prev = withOdo[i - 1]
            val curr = withOdo[i]
            val delta = (curr.odometerKm ?: 0.0) - (prev.odometerKm ?: 0.0)
            if (delta > 0.0) {
                totalDeltaKm += delta
                totalEnergyUsed += curr.liters
            }
        }

        val measuredEfficiency = if (totalDeltaKm > 0.0 && totalEnergyUsed > 0.0) {
            totalDeltaKm / totalEnergyUsed
        } else {
            null
        }

        val referenceEfficiency = if (isElectric) {
            vehicleProfile?.referenceEfficiencyKmPerKwh?.takeIf { it > 0.0 }
        } else {
            vehicleProfile?.referenceConsumptionKmPerL?.takeIf { it > 0.0 }
        }
        val activeEfficiency = measuredEfficiency ?: referenceEfficiency

        val dataOrigin = when {
            measuredEfficiency != null && isElectric -> "Calculado pelas recargas (km/kWh)"
            measuredEfficiency != null -> "Calculado pelos abastecimentos"
            referenceEfficiency != null && isElectric -> "Base do perfil elétrico (EV)"
            referenceEfficiency != null -> "Base do perfil do veículo"
            else -> null
        }

        val configuredPrice = vehicleProfile?.fuelPricePerLiterBrl?.takeIf { it > 0.0 }
        val activePrice = latestPrice?.takeIf { it > 0.0 } ?: configuredPrice

        val energyCostPerKm = if (activeEfficiency != null && activeEfficiency > 0.0 && activePrice != null) {
            activePrice / activeEfficiency
        } else {
            null
        }

        val monthlyKmBase = vehicleProfile?.monthlyKm?.takeIf { it > 0.0 } ?: 3000.0
        val maintenancePerKm = when {
            (vehicleProfile?.maintenanceMonthlyBrl ?: 0.0) > 0.0 ->
                (vehicleProfile?.maintenanceMonthlyBrl ?: 0.0) / monthlyKmBase
            else -> vehicleProfile?.maintenanceCostPerKmBrl?.coerceAtLeast(0.0) ?: 0.0
        }
        val tirePerKm = when {
            (vehicleProfile?.tiresYearlyBrl ?: 0.0) > 0.0 ->
                ((vehicleProfile?.tiresYearlyBrl ?: 0.0) / 12.0) / monthlyKmBase
            else -> vehicleProfile?.tireCostPerKmBrl?.coerceAtLeast(0.0) ?: 0.0
        }
        val depreciationPerKm = vehicleProfile?.depreciationPerKmBrl?.coerceAtLeast(0.0) ?: 0.0
        val extraWearPerKm = maintenancePerKm + tirePerKm + depreciationPerKm

        val totalCostPerKm = when {
            energyCostPerKm != null -> energyCostPerKm + extraWearPerKm
            extraWearPerKm > 0.0 -> extraWearPerKm
            else -> null
        }

        val capacity = if (isElectric) {
            vehicleProfile?.batteryCapacityKwh?.takeIf { it > 0.0 }
        } else {
            vehicleProfile?.tankCapacityLiters?.takeIf { it > 0.0 }
        }
        val autonomyKm = if (activeEfficiency != null && capacity != null) {
            activeEfficiency * capacity
        } else {
            null
        }

        val dataOriginFinal = when {
            dataOrigin != null -> dataOrigin
            configuredPrice != null -> "Preço do combustível configurado"
            else -> null
        }

        return VehicleIndicators(
            averageConsumptionKmPerL = activeEfficiency,
            estimatedAutonomyKm = autonomyKm,
            costPerKmBrl = totalCostPerKm,
            latestFuelPricePerL = activePrice,
            dataOriginLabel = dataOriginFinal,
            fuelCostPerKmBrl = energyCostPerKm,
            maintenanceCostPerKmBrl = maintenancePerKm,
            tireCostPerKmBrl = tirePerKm,
            depreciationPerKmBrl = depreciationPerKm,
            propulsionType = propulsion,
            energyUnitLabel = propulsion.energyUnit,
            efficiencyUnitLabel = propulsion.efficiencyUnit
        )
    }

    fun resolveCostPerKm(
        indicators: VehicleIndicators,
        costConfig: RideEvaluationConfig?
    ): Double {
        if (costConfig == null) {
            return indicators.costPerKmBrl ?: 0.0
        }
        var total = 0.0
        if (costConfig.includeFuelCost) {
            total += indicators.fuelCostPerKmBrl ?: 0.0
        }
        if (costConfig.includeMaintenanceCost) {
            total += indicators.maintenanceCostPerKmBrl +
                indicators.tireCostPerKmBrl +
                indicators.depreciationPerKmBrl +
                costConfig.otherVariableCostPerKmBrl
        }
        return total
    }

    /**
     * Custo total estimado por km (variável + fixo mensal rateado pelos km mensais planejados).
     * Útil quando a UI quiser exibir explicitamente o custo "all-in/km" sem misturar com
     * o custo variável puro usado em [resolveCostPerKm].
     */
    fun resolveTotalCostPerKmAllIn(
        indicators: VehicleIndicators,
        vehicleProfile: VehicleProfileEntity?,
        costConfig: RideEvaluationConfig?
    ): Double {
        val variablePerKm = resolveCostPerKm(indicators, costConfig)
        if (costConfig != null && !costConfig.includeFixedCost) return variablePerKm
        val monthlyKm = vehicleProfile?.monthlyKm?.takeIf { it > 0.0 } ?: return variablePerKm
        val fixedMonthly = if (costConfig != null) {
            monthlyFixedCost(vehicleProfile, costConfig)
        } else {
            val detailed = vehicleProfile.financingMonthlyBrl.coerceAtLeast(0.0) +
                (vehicleProfile.insuranceYearlyBrl.coerceAtLeast(0.0) +
                    vehicleProfile.ipvaYearlyBrl.coerceAtLeast(0.0)) / 12.0
            if (detailed > 0.0) detailed else vehicleProfile.dailyFixedCostBrl.coerceAtLeast(0.0) * 26.0
        }
        return variablePerKm + (fixedMonthly / monthlyKm)
    }

    /**
     * Evita dupla contagem entre provisão estimada por km (manutenção/pneus) e
     * lançamentos manuais nas MESMAS categorias (`MANUTENCAO` / `PNEUS`).
     *
     * Regra canônica:
     * - Quando a provisão por km da categoria está ativa (> 0) e existe gasto manual
     *   nessa mesma categoria, aplica `maxOf(provisãoEstimada, gastoManual)`.
     * - Outras categorias (`CAFE_LANCHE`, `AGUA_LAVAGEM`, `PEDAGIO_ESTAC`, `OUTROS`)
     *   e categorias sem provisão por km ativa entram sempre integralmente.
     */
    fun calculateDeduplicatedOperatingCosts(
        expenses: List<ExpenseEntity>,
        distanceKm: Double,
        indicators: VehicleIndicators,
        costConfig: RideEvaluationConfig?
    ): DeduplicatedOperatingCostBreakdown {
        val km = distanceKm.coerceAtLeast(0.0)
        val includeFuel = costConfig == null || costConfig.includeFuelCost
        val includeMaint = costConfig == null || costConfig.includeMaintenanceCost

        val fuelCost = if (includeFuel) (indicators.fuelCostPerKmBrl ?: 0.0) * km else 0.0
        val maintProvision = if (includeMaint) indicators.maintenanceCostPerKmBrl * km else 0.0
        val tireProvision = if (includeMaint) indicators.tireCostPerKmBrl * km else 0.0
        val depreciationAndOtherVar = if (includeMaint) {
            (indicators.depreciationPerKmBrl + (costConfig?.otherVariableCostPerKmBrl ?: 0.0)) * km
        } else {
            0.0
        }

        val manualMaint = expenses
            .filter { it.category == ExpenseCategory.MANUTENCAO.name }
            .sumOf { it.amountBrl.coerceAtLeast(0.0) }
        val manualTires = expenses
            .filter { it.category == ExpenseCategory.PNEUS.name }
            .sumOf { it.amountBrl.coerceAtLeast(0.0) }
        val manualOther = expenses
            .filter {
                it.category != ExpenseCategory.MANUTENCAO.name &&
                    it.category != ExpenseCategory.PNEUS.name
            }
            .sumOf { it.amountBrl.coerceAtLeast(0.0) }

        val effectiveMaint = if (maintProvision > 0.0 && manualMaint > 0.0) {
            maxOf(maintProvision, manualMaint)
        } else {
            maintProvision + manualMaint
        }
        val effectiveTires = if (tireProvision > 0.0 && manualTires > 0.0) {
            maxOf(tireProvision, manualTires)
        } else {
            tireProvision + manualTires
        }

        val rawSum = fuelCost + maintProvision + tireProvision + depreciationAndOtherVar +
            manualMaint + manualTires + manualOther
        val deduplicatedTotal = fuelCost + depreciationAndOtherVar + effectiveMaint + effectiveTires + manualOther
        val saved = (rawSum - deduplicatedTotal).coerceAtLeast(0.0)
        val rawManualTotal = manualMaint + manualTires + manualOther

        return DeduplicatedOperatingCostBreakdown(
            variablePlusManualTotalBrl = deduplicatedTotal,
            manualExpensesTotalBrl = rawManualTotal,
            overlappingSavedBrl = saved,
            effectiveVariableCostBrl = fuelCost + maintProvision + tireProvision + depreciationAndOtherVar
        )
    }

    /**
     * Custo fixo mensal do veículo. Usa os componentes detalhados quando
     * existem; senão cai no valor diário salvo por perfis antigos.
     *
     * Dias trabalhados têm fonte única (Fases D+E):
     * [RideEvaluationConfig.plannedWorkDaysPerMonth] (DataStore
     * `planned_work_days`). A coluna Room `workDaysPerMonth` é só espelho
     * legado e não é lida aqui.
     */
    fun monthlyFixedCost(
        vehicleProfile: VehicleProfileEntity?,
        config: RideEvaluationConfig
    ): Double {
        if (vehicleProfile == null) return 0.0
        val detailed = vehicleProfile.financingMonthlyBrl.coerceAtLeast(0.0) +
            (vehicleProfile.insuranceYearlyBrl.coerceAtLeast(0.0) +
                vehicleProfile.ipvaYearlyBrl.coerceAtLeast(0.0)) / 12.0
        if (detailed > 0.0) return detailed
        val days = config.plannedWorkDaysPerMonth.coerceIn(1, 31)
        return vehicleProfile.dailyFixedCostBrl.coerceAtLeast(0.0) * days
    }

    /** Rateia o custo fixo mensal pelas horas efetivamente trabalhadas. */
    fun fixedCostPerHour(
        vehicleProfile: VehicleProfileEntity?,
        config: RideEvaluationConfig
    ): Double {
        val monthly = monthlyFixedCost(vehicleProfile, config)
        if (monthly <= 0.0) return 0.0
        val days = config.plannedWorkDaysPerMonth.coerceIn(1, 31)
        val hours = config.hoursWorkedPerDay.coerceIn(1, 24)
        return monthly / (days * hours).toDouble()
    }

    private fun startOfDay(millis: Long): Long = RodaTime.startOfDayMillis(millis)

    /**
     * Tempo efetivamente trabalhado de uma jornada dentro da janela,
     * descontando pausas (inclusive a pausa em andamento).
     *
     * Visível para o dashboard financeiro reutilizar exatamente a mesma
     * conta do custo fixo rateado (R$/h sobre o tempo ativo); a fórmula
     * não muda por causa disso.
     * Como [JourneyEntity] armazena apenas o total agregado de pausas concluídas
     * (`totalPausedMillis`), quando a jornada cruza os limites da janela a pausa
     * concluída é rateada proporcionalmente ao intervalo sobreposto; já a pausa
     * em andamento (`pausedAtMillis`) é descontada pelo overlap exato.
     */
    internal fun workedMillisOf(
        journey: JourneyEntity,
        windowStartMillis: Long,
        windowEndMillis: Long
    ): Long {
        val journeyEnd = (journey.endedAtMillis ?: windowEndMillis).coerceAtLeast(journey.startedAtMillis)
        val fullElapsed = (journeyEnd - journey.startedAtMillis).coerceAtLeast(0L)
        if (fullElapsed <= 0L) return 0L

        val start = maxOf(journey.startedAtMillis, windowStartMillis)
        val end = minOf(journeyEnd, windowEndMillis)
        val overlapElapsed = (end - start).coerceAtLeast(0L)
        if (overlapElapsed <= 0L) return 0L

        val pausedAt = journey.pausedAtMillis
        val ongoingPauseFull = if (pausedAt != null && journey.endedAtMillis == null) {
            (journeyEnd - pausedAt).coerceAtLeast(0L)
        } else {
            0L
        }
        val ongoingPauseOverlap = if (pausedAt != null && journey.endedAtMillis == null) {
            val pStart = maxOf(pausedAt, windowStartMillis)
            val pEnd = minOf(journeyEnd, windowEndMillis)
            (pEnd - pStart).coerceAtLeast(0L)
        } else {
            0L
        }

        val completedPausedTotal = journey.totalPausedMillis.coerceAtLeast(0L)
        val nonPausedOverlapForProration = (overlapElapsed - ongoingPauseOverlap).coerceAtLeast(0L)
        val nonPausedFullForProration = (fullElapsed - ongoingPauseFull).coerceAtLeast(1L)
        val completedPausedOverlap = if (start == journey.startedAtMillis && end == journeyEnd) {
            completedPausedTotal
        } else {
            val ratio = (nonPausedOverlapForProration.toDouble() / nonPausedFullForProration.toDouble())
                .coerceIn(0.0, 1.0)
            (completedPausedTotal * ratio).toLong()
        }

        val totalPausedInWindow = completedPausedOverlap + ongoingPauseOverlap
        return (overlapElapsed - totalPausedInWindow).coerceAtLeast(0L)
    }

    /**
     * Custo fixo reconhecido por competência de tempo, não "tudo no primeiro
     * minuto do turno".
     *
     * O custo fixo é diário, mas debitá-lo inteiro assim que a jornada abre
     * fazia o líquido real abrir negativo (ex.: R$ -10 depois de duas corridas
     * às 8h30). Aqui ele cresce com as horas efetivamente trabalhadas e para
     * no custo fixo do dia:
     *
     *   custo = custoFixoDoDia * min(1, horasTrabalhadas / horasPlanejadasDia)
     *
     * O cap garante que uma jornada longa (ou duas jornadas no mesmo dia) não
     * cobre o dia mais de uma vez.
     */
    fun proratedDailyFixedCost(
        dailyFixedCostBrl: Double,
        dayJourneys: List<JourneyEntity>,
        hoursWorkedPerDay: Int,
        windowStartMillis: Long,
        windowEndMillis: Long
    ): Double {
        val daily = dailyFixedCostBrl.coerceAtLeast(0.0)
        if (daily <= 0.0 || dayJourneys.isEmpty()) return 0.0
        val plannedMillis = hoursWorkedPerDay.coerceIn(1, 24) * 3_600_000L
        val workedMillis = dayJourneys.sumOf { workedMillisOf(it, windowStartMillis, windowEndMillis) }
        if (workedMillis <= 0L) return 0.0
        val fraction = (workedMillis.toDouble() / plannedMillis.toDouble()).coerceIn(0.0, 1.0)
        return daily * fraction
    }

    /**
     * Custo fixo de uma janela (turno, dia, semana ou mês).
     *
     * - Um custo diário por dia com jornada, rateado pelas horas trabalhadas.
     * - Dias com corrida registrada mas sem jornada mantêm o custo diário
     *   cheio: sem jornada não existe base de tempo confiável.
     * - Jornadas do mesmo dia nunca somam o custo diário duas vezes.
     *
     * Não aplica [RideEvaluationConfig.includeFixedCost]: quem decide se o
     * valor entra no lucro é o chamador.
     */
    fun proratedFixedCostsForWindow(
        journeys: List<JourneyEntity>,
        rides: List<RideEntity>,
        vehicleProfile: VehicleProfileEntity?,
        config: RideEvaluationConfig?,
        windowStartMillis: Long,
        windowEndMillis: Long
    ): Double {
        if (journeys.isEmpty() && rides.isEmpty()) return 0.0
        val hours = config?.hoursWorkedPerDay ?: 8
        val journeysByDay = journeys.groupBy { startOfDay(it.startedAtMillis) }

        var total = 0.0
        for ((_, dayJourneys) in journeysByDay) {
            val daily = dayJourneys.maxOf { it.fixedDailyCostBrl }.coerceAtLeast(0.0)
            total += proratedDailyFixedCost(
                dailyFixedCostBrl = daily,
                dayJourneys = dayJourneys,
                hoursWorkedPerDay = hours,
                windowStartMillis = windowStartMillis,
                windowEndMillis = windowEndMillis
            )
        }

        // Dias cobertos por uma jornada não recebem o custo cheio de novo só
        // porque uma corrida foi registrada depois da meia-noite.
        val daysWithJourney = journeys.flatMap { journey ->
            val end = (journey.endedAtMillis ?: windowEndMillis)
                .coerceAtLeast(journey.startedAtMillis)
            listOfNotNull(
                startOfDay(journey.startedAtMillis),
                startOfDay(end).takeIf { it != startOfDay(journey.startedAtMillis) }
            )
        }.toSet()
        val rideDaysWithoutJourney = rides
            .map { startOfDay(it.timestampMillis) }
            .toSet() - daysWithJourney

        val fallbackDaily = vehicleProfile?.dailyFixedCostBrl?.coerceAtLeast(0.0) ?: 0.0
        return total + (rideDaysWithoutJourney.size * fallbackDaily)
    }

    fun calculateHomeSummary(
        todayRides: List<RideEntity>,
        allJourneys: List<JourneyEntity>,
        fuelings: List<FuelingEntity>,
        vehicleProfile: VehicleProfileEntity?,
        nowMillis: Long = System.currentTimeMillis(),
        costConfig: RideEvaluationConfig? = null,
        todayExpenses: List<ExpenseEntity> = emptyList(),
        dayStartMillis: Long? = null
    ): HomeFinancialSummary {
        val dayStart = dayStartMillis?.takeIf { it > 0L } ?: startOfTodayMillis(nowMillis)
        val todayJourneys = allJourneys.filter { it.startedAtMillis >= dayStart }

        val grossRevenue = todayRides.sumOf { it.grossAmount }
        val netRideEarnings = todayRides.sumOf { it.netPlatformAmount }
        val ridesDistanceKm = todayRides.sumOf {
            plausibleDistanceKm(it.distanceKm) + plausibleDistanceKm(it.pickupDistanceKm)
        }
        val journeysDistanceKm = todayJourneys.sumOf {
            plausibleDistanceKm(maxOf(it.distanceKm, it.gpsDistanceKm))
        }
        val effectiveDistanceKm = maxOf(journeysDistanceKm, ridesDistanceKm)

        val indicators = calculateVehicleIndicators(
            fuelings = fuelings,
            vehicleProfile = vehicleProfile,
            fallbackFuelPricePerL = costConfig?.referenceFuelPriceBrl
        )
        val operatingCosts = calculateDeduplicatedOperatingCosts(
            expenses = todayExpenses,
            distanceKm = effectiveDistanceKm,
            indicators = indicators,
            costConfig = costConfig
        )

        val activeOrTodayFixedCost = when {
            costConfig != null && !costConfig.includeFixedCost -> 0.0
            else -> proratedFixedCostsForWindow(
                journeys = todayJourneys,
                rides = todayRides,
                vehicleProfile = vehicleProfile,
                config = costConfig,
                windowStartMillis = dayStart,
                windowEndMillis = nowMillis
            )
        }

        val expensesTotalBrl = operatingCosts.manualExpensesTotalBrl
        val accumulatedCosts = operatingCosts.variablePlusManualTotalBrl + activeOrTodayFixedCost
        val realNetProfit = netRideEarnings - accumulatedCosts

        val profitMargin = if (netRideEarnings > 0.0) {
            (realNetProfit / netRideEarnings) * 100.0
        } else {
            null
        }

        val hasCostBaseline = accumulatedCosts > 0.0
        val rawCoveragePct = if (hasCostBaseline) {
            (netRideEarnings / accumulatedCosts) * 100.0
        } else {
            0.0
        }
        val neededToCover = (accumulatedCosts - netRideEarnings).coerceAtLeast(0.0)

        return HomeFinancialSummary(
            todayGrossRevenueBrl = grossRevenue,
            todayNetRideEarningsBrl = netRideEarnings,
            todayRidesCount = todayRides.size,
            profitMarginPercent = profitMargin,
            todayDistanceKm = effectiveDistanceKm,
            vehicleIndicators = indicators,
            coverage = JourneyCoverageSnapshot(
                coverageRatio = (rawCoveragePct / 100.0).toFloat().coerceIn(0f, 1f),
                coveragePercent = rawCoveragePct,
                accumulatedCostsBrl = accumulatedCosts,
                realNetProfitBrl = realNetProfit,
                amountNeededToCoverCostsBrl = neededToCover,
                hasCostBaseline = hasCostBaseline
            ),
            todayExpensesBrl = expensesTotalBrl,
            overlappingExpensesSavedBrl = operatingCosts.overlappingSavedBrl
        )
    }

    fun calculateRideCostAndProfit(
        netPlatformAmount: Double,
        distanceKm: Double,
        indicators: VehicleIndicators,
        costConfig: RideEvaluationConfig? = null
    ): Pair<Double, Double> {
        val costPerKm = resolveCostPerKm(indicators, costConfig)
        val cost = costPerKm * distanceKm.coerceAtLeast(0.0)
        val profit = netPlatformAmount - cost
        return cost to profit
    }

    fun calculatePeriodMetrics(
        label: String,
        rides: List<RideEntity>,
        journeys: List<JourneyEntity>,
        fuelings: List<FuelingEntity>,
        vehicleProfile: VehicleProfileEntity?,
        costConfig: RideEvaluationConfig? = null,
        nowMillis: Long = System.currentTimeMillis(),
        expenses: List<ExpenseEntity> = emptyList()
    ): PeriodMetricsSummary {
        val gross = rides.sumOf { it.grossAmount }
        val netEarnings = rides.sumOf { it.netPlatformAmount }
        val rideDistance = rides.sumOf {
            plausibleDistanceKm(it.distanceKm) + plausibleDistanceKm(it.pickupDistanceKm)
        }
        val journeyDistance = journeys.sumOf {
            plausibleDistanceKm(maxOf(it.distanceKm, it.gpsDistanceKm))
        }
        val totalDist = maxOf(rideDistance, journeyDistance)
        val emptyKm = (journeyDistance - rides.sumOf { plausibleDistanceKm(it.distanceKm) })
            .coerceAtLeast(0.0)
        val totalMinutes = rides.sumOf { it.durationMinutes }

        val indicators = calculateVehicleIndicators(
            fuelings = fuelings,
            vehicleProfile = vehicleProfile,
            fallbackFuelPricePerL = costConfig?.referenceFuelPriceBrl
        )
        val effectiveCostPerKm = resolveCostPerKm(indicators, costConfig)
        val operatingCosts = calculateDeduplicatedOperatingCosts(
            expenses = expenses,
            distanceKm = totalDist,
            indicators = indicators,
            costConfig = costConfig
        )
        val windowStartMillis = listOfNotNull(
            journeys.minOfOrNull { it.startedAtMillis },
            rides.minOfOrNull { it.timestampMillis }
        ).minOrNull() ?: nowMillis
        val fixedCostsAccumulated = proratedFixedCostsForWindow(
            journeys = journeys,
            rides = rides,
            vehicleProfile = vehicleProfile,
            config = costConfig,
            windowStartMillis = windowStartMillis,
            windowEndMillis = nowMillis
        )
        val appliedFixedCosts = if (costConfig == null || costConfig.includeFixedCost) {
            fixedCostsAccumulated
        } else {
            0.0
        }

        val extraExpensesTotal = operatingCosts.manualExpensesTotalBrl
        val totalCosts = operatingCosts.variablePlusManualTotalBrl + appliedFixedCosts
        val realProfit = netEarnings - totalCosts

        val earningsPerKm = if (totalDist > 0.0) netEarnings / totalDist else null
        val earningsPerHour = if (totalMinutes > 0) netEarnings / (totalMinutes / 60.0) else null
        val margin = if (netEarnings > 0.0) (realProfit / netEarnings) * 100.0 else null

        val fixedCoveragePct = if (fixedCostsAccumulated > 0.0) {
            (netEarnings / fixedCostsAccumulated) * 100.0
        } else {
            null
        }
        val dayOfMonth = RodaTime.dayOfMonth(nowMillis).coerceAtLeast(1)
        val daysInMonth = RodaTime.daysInMonth(nowMillis).coerceAtLeast(dayOfMonth)
        val projectedMonthCoverage = fixedCoveragePct?.let { pct ->
            (pct / dayOfMonth) * daysInMonth
        }

        val breakdowns = rides
            .groupBy { it.platform }
            .map { (platformKey, groupRides) ->
                val pGross = groupRides.sumOf { it.grossAmount }
                val pNet = groupRides.sumOf { it.netPlatformAmount }
                val pDist = groupRides.sumOf {
                    plausibleDistanceKm(it.distanceKm) + plausibleDistanceKm(it.pickupDistanceKm)
                }
                val pCost = effectiveCostPerKm * pDist
                val pProfit = pNet - pCost
                val share = if (netEarnings > 0.0) (pNet / netEarnings) * 100.0 else 0.0
                val displayName = runCatching { RidePlatform.valueOf(platformKey).displayName }
                    .getOrDefault(platformKey)
                PlatformBreakdown(
                    platformKey = platformKey,
                    displayName = displayName,
                    ridesCount = groupRides.size,
                    grossRevenueBrl = pGross,
                    netEarningsBrl = pNet,
                    estimatedCostBrl = pCost,
                    realNetProfitBrl = pProfit,
                    sharePercent = share
                )
            }
            .sortedByDescending { it.netEarningsBrl }

        return PeriodMetricsSummary(
            label = label,
            grossRevenueBrl = gross,
            netRideEarningsBrl = netEarnings,
            estimatedCostsBrl = totalCosts,
            realNetProfitBrl = realProfit,
            ridesCount = rides.size,
            totalDistanceKm = totalDist,
            totalMinutes = totalMinutes,
            earningsPerKmBrl = earningsPerKm,
            earningsPerHourBrl = earningsPerHour,
            profitMarginPercent = margin,
            averageConsumptionKmPerL = indicators.averageConsumptionKmPerL,
            emptyKm = emptyKm,
            journeyDistanceKm = journeyDistance,
            fixedCostsAccumulatedBrl = fixedCostsAccumulated,
            fixedCostsCoveragePercent = fixedCoveragePct,
            projectedMonthFixedCoveragePercent = projectedMonthCoverage,
            platformBreakdowns = breakdowns,
            extraExpensesBrl = extraExpensesTotal,
            overlappingExpensesSavedBrl = operatingCosts.overlappingSavedBrl
        )
    }
}
