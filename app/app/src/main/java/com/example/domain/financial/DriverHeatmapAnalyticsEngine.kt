package com.example.domain.financial

import com.example.core.time.RodaTime
import com.example.data.local.NeighborhoodRuleEntity
import com.example.data.local.RideEntity
import com.example.data.local.RidePlatform
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.RideRecordState
import com.example.domain.rides.SmartRideAdvisor
import com.example.domain.rides.TextNormalizer

enum class HeatmapPeriodFilter(val label: String, val days: Int?) {
    SEMANA("Semana (7d)", 7),
    MES("Mês (30d)", 30),
    TUDO("Todo histórico", null)
}

enum class HeatmapMetricMode(val label: String) {
    PER_KM("R$/km"),
    PER_HOUR("R$/hora"),
    PROFIT("Lucro R$")
}

data class HeatmapCell(
    val dayIndex: Int,      // 0 = Seg .. 6 = Dom
    val dayShort: String,
    val slotIndex: Int,     // 0..5 (4h buckets)
    val slotLabel: String,
    val ridesCount: Int,
    val totalNetProfitBrl: Double,
    val avgPerKmBrl: Double,
    val avgPerHourBrl: Double,
    val intensity: Float    // 0f..1f normalized
)

data class HourlySlotPerformance(
    val slotIndex: Int,
    val slotLabel: String,
    val ridesCount: Int,
    val totalProfitBrl: Double,
    val avgPerKmBrl: Double,
    val avgPerHourBrl: Double
)

data class NeighborhoodHeatStat(
    val name: String,
    val ridesCount: Int,
    val totalProfitBrl: Double,
    val avgProfitPerRideBrl: Double,
    val avgPerKmBrl: Double,
    val avgPerHourBrl: Double,
    val riskLevel: NeighborhoodRisk,
    val heatScore: Int      // 0..100
)

data class ComplexDriverStats(
    val analyzedRidesCount: Int,
    val touchedOffersCount: Int,
    val acceptanceRatePct: Double?,
    val avgTicketBrl: Double,
    val avgNetProfitPerRideBrl: Double,
    val avgDistanceKm: Double,
    val avgDurationMin: Double,
    val bestWeekdayLabel: String?,
    val bestWeekdayProfitBrl: Double,
    val bestPlatformLabel: String?,
    val bestPlatformPerKmBrl: Double?
)

data class DriverHeatmapReport(
    val period: HeatmapPeriodFilter,
    val metricMode: HeatmapMetricMode,
    val matrix: List<List<HeatmapCell>>, // 7 rows (Seg..Dom) x 6 cols (4h slots)
    val bestTimeSlots: List<HourlySlotPerformance>,
    val worstTimeSlots: List<HourlySlotPerformance>,
    val bestNeighborhoods: List<NeighborhoodHeatStat>,
    val worstNeighborhoods: List<NeighborhoodHeatStat>,
    val complexStats: ComplexDriverStats
)

/**
 * Motor de inteligência exclusiva do motorista (dados estritamente isolados por driverId):
 * gera mapa de calor por dia da semana x horário, ranking de melhores/piores bairros e
 * estatísticas complexas de desempenho.
 */
class DriverHeatmapAnalyticsEngine {

    fun calculate(
        allRides: List<RideEntity>,
        neighborhoodRules: List<NeighborhoodRuleEntity>,
        period: HeatmapPeriodFilter = HeatmapPeriodFilter.MES,
        metricMode: HeatmapMetricMode = HeatmapMetricMode.PER_HOUR,
        nowMillis: Long = System.currentTimeMillis()
    ): DriverHeatmapReport {
        val cutoffMillis = period.days?.let { days -> RodaTime.rollingDaysStartMillis(days, nowMillis) } ?: Long.MIN_VALUE
        val periodAll = allRides.filter { it.timestampMillis >= cutoffMillis }
        val registered = periodAll.filter { it.rideState != RideRecordState.TOCADA.name }
        val touched = periodAll.filter { it.rideState == RideRecordState.TOCADA.name }
        val statRegistered = registered.filter { SmartRideAdvisor.isCompleteForStats(it) }

        val bucketed = HashMap<Pair<Int, Int>, MutableList<RideEntity>>()
        val weekdayProfit = DoubleArray(7)

        statRegistered.forEach { ride ->
            val dayIdx = RodaTime.dayOfWeekMondayZero(ride.timestampMillis)
            val hour = RodaTime.hourOfDay(ride.timestampMillis)
            val slotIdx = (hour / 4).coerceIn(0, 5)
            bucketed.getOrPut(dayIdx to slotIdx) { mutableListOf() }.add(ride)
            weekdayProfit[dayIdx] += effectiveProfit(ride)
        }

        val rawCells = (0 until 7).map { d ->
            (0 until 6).map { s ->
                val items = bucketed[d to s].orEmpty()
                val totalProfit = items.sumOf { effectiveProfit(it) }
                val totalKm = items.sumOf { (it.distanceKm + it.pickupDistanceKm).coerceAtLeast(0.0) }
                val timed = items.filter { it.durationMinutes > 0 }
                val totalMin = timed.sumOf { it.durationMinutes }
                val timedProfit = timed.sumOf { effectiveProfit(it) }
                val perKm = if (totalKm > 0.0) totalProfit / totalKm else 0.0
                val perHour = if (totalMin > 0) timedProfit / (totalMin / 60.0) else 0.0
                HeatmapCell(
                    dayIndex = d,
                    dayShort = DAY_LABELS[d],
                    slotIndex = s,
                    slotLabel = SLOT_LABELS[s],
                    ridesCount = items.size,
                    totalNetProfitBrl = totalProfit,
                    avgPerKmBrl = perKm,
                    avgPerHourBrl = perHour,
                    intensity = 0f
                )
            }
        }

        val maxMetric = rawCells.flatten()
            .filter { it.ridesCount > 0 }
            .maxOfOrNull { cellMetricValue(it, metricMode) }
            ?.coerceAtLeast(0.01) ?: 1.0

        val normalizedMatrix = rawCells.map { row ->
            row.map { cell ->
                val raw = cellMetricValue(cell, metricMode)
                val norm = if (cell.ridesCount == 0 || raw <= 0.0) {
                    0f
                } else {
                    (raw / maxMetric).toFloat().coerceIn(0.15f, 1f)
                }
                cell.copy(intensity = norm)
            }
        }

        // Ranking de faixas horárias (melhores vs piores horários)
        val slotPerformances = (0 until 6).mapNotNull { slotIdx ->
            val slotRides = statRegistered.filter { r ->
                (RodaTime.hourOfDay(r.timestampMillis) / 4).coerceIn(0, 5) == slotIdx
            }
            if (slotRides.isEmpty()) return@mapNotNull null
            val profit = slotRides.sumOf { effectiveProfit(it) }
            val km = slotRides.sumOf { (it.distanceKm + it.pickupDistanceKm).coerceAtLeast(0.0) }
            val timed = slotRides.filter { it.durationMinutes > 0 }
            val min = timed.sumOf { it.durationMinutes }
            val timedProfit = timed.sumOf { effectiveProfit(it) }
            HourlySlotPerformance(
                slotIndex = slotIdx,
                slotLabel = SLOT_LONG_LABELS[slotIdx],
                ridesCount = slotRides.size,
                totalProfitBrl = profit,
                avgPerKmBrl = if (km > 0.0) profit / km else 0.0,
                avgPerHourBrl = if (min > 0) timedProfit / (min / 60.0) else 0.0
            )
        }

        val bestTimeSlots = slotPerformances
            .sortedByDescending { slotSortScore(it, metricMode) }
            .take(3)
        val worstTimeSlots = if (slotPerformances.size > 1) {
            slotPerformances
                .sortedBy { slotSortScore(it, metricMode) }
                .take(2)
                .filterNot { worst -> bestTimeSlots.firstOrNull()?.slotIndex == worst.slotIndex }
        } else {
            emptyList()
        }

        // Ranking de bairros (melhores vs piores bairros)
        val rulesByNormalized = neighborhoodRules.associateBy { it.normalizedName }
        val neighborhoodGroups = HashMap<String, MutableList<RideEntity>>()
        val displayNames = HashMap<String, String>()

        statRegistered.forEach { ride ->
            val rawName = ride.destinationNeighborhood.trim()
                .ifBlank { ride.originNeighborhood.trim() }
                .ifBlank { extractFallbackNeighborhood(ride.destinationText) }
                .ifBlank { extractFallbackNeighborhood(ride.originText) }
            if (rawName.isNotBlank()) {
                val key = TextNormalizer.normalize(rawName)
                if (key.isNotBlank()) {
                    neighborhoodGroups.getOrPut(key) { mutableListOf() }.add(ride)
                    displayNames.putIfAbsent(key, rawName)
                }
            }
        }

        val rawNeighborhoods = neighborhoodGroups.map { (key, list) ->
            val totalProfit = list.sumOf { effectiveProfit(it) }
            val avgProfit = totalProfit / list.size.coerceAtLeast(1)
            val totalKm = list.sumOf { (it.distanceKm + it.pickupDistanceKm).coerceAtLeast(0.0) }
            val timed = list.filter { it.durationMinutes > 0 }
            val totalMin = timed.sumOf { it.durationMinutes }
            val timedProfit = timed.sumOf { effectiveProfit(it) }
            val avgPerKm = if (totalKm > 0.0) totalProfit / totalKm else 0.0
            val avgPerHour = if (totalMin > 0) timedProfit / (totalMin / 60.0) else 0.0
            val ruleRisk = rulesByNormalized[key]?.riskLevel?.let {
                runCatching { NeighborhoodRisk.valueOf(it) }.getOrNull()
            } ?: list.firstNotNullOfOrNull {
                runCatching { NeighborhoodRisk.valueOf(it.destinationRisk) }.getOrNull()
                    ?.takeIf { r -> r != NeighborhoodRisk.DESCONHECIDO }
            } ?: NeighborhoodRisk.DESCONHECIDO

            val riskPenalty = when (ruleRisk) {
                NeighborhoodRisk.BOM -> 10.0
                NeighborhoodRisk.MEDIO -> -8.0
                NeighborhoodRisk.RUIM -> -28.0
                NeighborhoodRisk.DESCONHECIDO -> 0.0
            }
            val score = ((avgPerKm * 22.0) + (avgPerHour * 0.45) + riskPenalty)
                .toInt()
                .coerceIn(5, 100)

            NeighborhoodHeatStat(
                name = displayNames[key] ?: key,
                ridesCount = list.size,
                totalProfitBrl = totalProfit,
                avgProfitPerRideBrl = avgProfit,
                avgPerKmBrl = avgPerKm,
                avgPerHourBrl = avgPerHour,
                riskLevel = ruleRisk,
                heatScore = score
            )
        }

        val bestNeighborhoods = rawNeighborhoods
            .sortedWith(compareByDescending<NeighborhoodHeatStat> { it.heatScore }.thenByDescending { it.avgPerKmBrl })
            .take(5)

        val worstNeighborhoods = rawNeighborhoods
            .filter { stat ->
                stat.riskLevel == NeighborhoodRisk.RUIM ||
                    stat.avgPerKmBrl < 1.8 ||
                    (rawNeighborhoods.size > 1 && bestNeighborhoods.none { it.name == stat.name })
            }
            .sortedWith(compareBy<NeighborhoodHeatStat> { it.heatScore }.thenBy { it.avgPerKmBrl })
            .take(4)

        // Estatísticas complexas do motorista (unificadas em km total e ticket bruto)
        val totalCount = statRegistered.size
        val avgTicket = if (totalCount > 0) statRegistered.sumOf { it.grossAmount } / totalCount else 0.0
        val avgNetProfit = if (totalCount > 0) statRegistered.sumOf { effectiveProfit(it) } / totalCount else 0.0
        val avgDist = if (totalCount > 0) {
            statRegistered.sumOf { (it.distanceKm + it.pickupDistanceKm).coerceAtLeast(0.0) } / totalCount
        } else 0.0
        val timedCount = statRegistered.count { it.durationMinutes > 0 }
        val avgDur = if (timedCount > 0) {
            statRegistered.filter { it.durationMinutes > 0 }.sumOf { it.durationMinutes }.toDouble() / timedCount
        } else 0.0
        val totalDetectedAndReg = registered.size + touched.size
        val acceptanceRate = if (totalDetectedAndReg > 0 && touched.isNotEmpty()) {
            (registered.size.toDouble() / totalDetectedAndReg.toDouble()) * 100.0
        } else null

        val bestDayIdx = weekdayProfit.indices.maxByOrNull { weekdayProfit[it] }
            ?.takeIf { weekdayProfit[it] > 0.0 }
        val platformStats = statRegistered.groupBy { it.platform }.mapNotNull { (platKey, list) ->
            val km = list.sumOf { (it.distanceKm + it.pickupDistanceKm).coerceAtLeast(0.0) }
            val profit = list.sumOf { effectiveProfit(it) }
            if (km <= 0.0) return@mapNotNull null
            val display = runCatching { RidePlatform.valueOf(platKey).displayName }.getOrDefault(platKey)
            display to (profit / km)
        }.maxByOrNull { it.second }

        val complexStats = ComplexDriverStats(
            analyzedRidesCount = totalCount,
            touchedOffersCount = touched.size,
            acceptanceRatePct = acceptanceRate,
            avgTicketBrl = avgTicket,
            avgNetProfitPerRideBrl = avgNetProfit,
            avgDistanceKm = avgDist,
            avgDurationMin = avgDur,
            bestWeekdayLabel = bestDayIdx?.let { DAY_FULL_LABELS[it] },
            bestWeekdayProfitBrl = bestDayIdx?.let { weekdayProfit[it] } ?: 0.0,
            bestPlatformLabel = platformStats?.first,
            bestPlatformPerKmBrl = platformStats?.second
        )

        return DriverHeatmapReport(
            period = period,
            metricMode = metricMode,
            matrix = normalizedMatrix,
            bestTimeSlots = bestTimeSlots,
            worstTimeSlots = worstTimeSlots,
            bestNeighborhoods = bestNeighborhoods,
            worstNeighborhoods = worstNeighborhoods,
            complexStats = complexStats
        )
    }

    private fun effectiveProfit(ride: RideEntity): Double {
        return if (ride.estimatedNetProfitBrl != 0.0 || ride.estimatedCostBrl > 0.0) {
            ride.estimatedNetProfitBrl
        } else {
            ride.netPlatformAmount
        }
    }

    private fun cellMetricValue(cell: HeatmapCell, mode: HeatmapMetricMode): Double = when (mode) {
        HeatmapMetricMode.PER_KM -> cell.avgPerKmBrl
        HeatmapMetricMode.PER_HOUR -> cell.avgPerHourBrl
        HeatmapMetricMode.PROFIT -> cell.totalNetProfitBrl
    }

    private fun slotSortScore(slot: HourlySlotPerformance, mode: HeatmapMetricMode): Double = when (mode) {
        HeatmapMetricMode.PER_KM -> slot.avgPerKmBrl
        HeatmapMetricMode.PER_HOUR -> slot.avgPerHourBrl
        HeatmapMetricMode.PROFIT -> slot.totalProfitBrl
    }

    private fun extractFallbackNeighborhood(addressText: String): String {
        val clean = addressText.trim()
        if (clean.isBlank()) return ""
        val parts = clean.split(",", "-", "•").map { it.trim() }.filter { it.length >= 3 }
        return if (parts.size >= 2) parts[1] else parts.firstOrNull().orEmpty()
    }

    companion object {
        val DAY_LABELS = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")
        val DAY_FULL_LABELS = listOf("Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado", "Domingo")
        val SLOT_LABELS = listOf("00h", "04h", "08h", "12h", "16h", "20h")
        val SLOT_LONG_LABELS = listOf(
            "00h–04h (Madrugada)",
            "04h–08h (Início Manhã)",
            "08h–12h (Manhã)",
            "12h–16h (Almoço/Tarde)",
            "16h–20h (Pico Tarde)",
            "20h–00h (Noite)"
        )
    }
}
