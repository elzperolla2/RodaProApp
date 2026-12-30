package com.example.domain.financial

import com.example.core.time.RodaTime
import com.example.data.local.JourneyEntity
import com.example.data.local.RideEntity
import com.example.domain.journey.OdometerInput
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RideRecordState
import kotlin.math.roundToInt

enum class MonthlyPaceStatus(val label: String) {
    ACIMA_DO_RITMO("Acima do ritmo"),
    NO_RITMO("No ritmo"),
    ATENCAO("Atenção"),
    ABAIXO("Abaixo da meta")
}

data class MonthlyGoalAnalytics(
    val monthLabel: String,
    val monthlyGoalBrl: Double,
    val plannedWorkDaysPerMonth: Int,
    val baseDailyGoalBrl: Double,
    val adjustedDailyGoalTodayBrl: Double,
    val carryoverDeltaBrl: Double, // > 0 = deficit carried from previous days; < 0 = surplus
    val carryoverEnabled: Boolean,
    val monthEarnedGrossBrl: Double,
    val monthEarnedNetRealBrl: Double,
    val todayEarnedBrl: Double,
    val remainingMonthlyTargetBrl: Double,
    val remainingWorkDaysIncludingToday: Int,
    val workedDaysCount: Int,
    val monthRidesCount: Int,
    val monthDistanceKm: Double,
    val monthMinutes: Int,
    val currentDailyAverageBrl: Double,
    val projectedMonthEndBrl: Double,
    val projectedAttainmentPercent: Double,
    val monthAttainmentPercent: Double,
    val averagePerKmBrl: Double?,
    val averagePerHourBrl: Double?,
    val bestDaySummary: String?,
    val paceStatus: MonthlyPaceStatus,
    val todayShortfallBrl: Double = 0.0,
    val projectedNextDaysGoalBrl: Double = 0.0,
    val dailyRedistributionDeltaBrl: Double = 0.0
)

class MonthlyGoalAndProjectionEngine {

    fun calculate(
        allRegisteredRides: List<RideEntity>,
        allJourneys: List<JourneyEntity>,
        config: RideEvaluationConfig,
        useRealMode: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
        dayStartMillis: Long = 0L
    ): MonthlyGoalAnalytics {
        val dayOfMonth = RodaTime.dayOfMonth(nowMillis).coerceAtLeast(1)
        val totalDaysInMonth = RodaTime.daysInMonth(nowMillis).coerceAtLeast(dayOfMonth)
        val monthStartMillis = RodaTime.startOfMonthMillis(nowMillis)
        val todayStartDefault = RodaTime.startOfDayMillis(nowMillis)
        // O fechamento do turno avança esta marca; a meta "de hoje" recomeça
        // no novo turno sem perder o histórico do mês.
        val todayStartMillis = dayStartMillis.takeIf { it > 0L } ?: todayStartDefault

        val monthRides = allRegisteredRides.filter {
            it.rideState != RideRecordState.TOCADA.name && it.timestampMillis >= monthStartMillis
        }
        val monthJourneys = allJourneys.filter { it.startedAtMillis >= monthStartMillis }

        fun rideValue(r: RideEntity): Double =
            if (useRealMode) r.estimatedNetProfitBrl else r.netPlatformAmount

        val monthEarnedGross = monthRides.sumOf { it.netPlatformAmount }
        val monthEarnedReal = monthRides.sumOf { it.estimatedNetProfitBrl }
        val monthEarnedSelected = monthRides.sumOf { rideValue(it) }

        val todayEarned = monthRides
            .filter { it.timestampMillis >= todayStartMillis }
            .sumOf { rideValue(it) }
        val earnedBeforeToday = (monthEarnedSelected - todayEarned).coerceAtLeast(0.0)

        val plannedDays = config.plannedWorkDaysPerMonth.coerceIn(1, totalDaysInMonth)
        val rawMonthlyGoal = config.monthlyGoalBrl
        val monthlyGoal = if (rawMonthlyGoal > 0.0) {
            rawMonthlyGoal
        } else {
            (config.dailyGoalBrl * plannedDays).coerceAtLeast(1.0)
        }
        val baseDailyGoal = if (config.dailyGoalBrl > 0.0 && rawMonthlyGoal <= 0.0) {
            config.dailyGoalBrl
        } else {
            monthlyGoal / plannedDays.toDouble()
        }

        // Pro-rate planned work days elapsed before today and remaining from today onwards
        val expectedElapsedWorkDaysBeforeToday =
            (((dayOfMonth - 1).toDouble() / totalDaysInMonth.toDouble()) * plannedDays).roundToInt()
                .coerceIn(0, plannedDays - 1)
        val remainingWorkDaysIncludingToday =
            (plannedDays - expectedElapsedWorkDaysBeforeToday).coerceAtLeast(1)

        val expectedTargetBeforeToday = baseDailyGoal * expectedElapsedWorkDaysBeforeToday
        // Positive = deficit (missed target from prior days); negative = ahead of target
        val carryoverDelta = expectedTargetBeforeToday - earnedBeforeToday

        val remainingMonthlyBeforeToday = (monthlyGoal - earnedBeforeToday).coerceAtLeast(0.0)
        val adjustedToday = if (config.enableGoalCarryover) {
            remainingMonthlyBeforeToday / remainingWorkDaysIncludingToday.toDouble()
        } else {
            baseDailyGoal
        }

        val activeDayBuckets = monthRides
            .groupBy { dayKey(it.timestampMillis) }
        val workedDaysFromJourneys = monthJourneys
            .map { dayKey(it.startedAtMillis) }
            .toSet()
        val workedDaysCount = (activeDayBuckets.keys + workedDaysFromJourneys).size

        val effectiveWorkedDaysForAvg = workedDaysCount.coerceAtLeast(1)
        val dailyAvg = if (workedDaysCount > 0) monthEarnedSelected / effectiveWorkedDaysForAvg else 0.0

        val remainingAfterTodayWorkDays = (remainingWorkDaysIncludingToday - 1).coerceAtLeast(0)
        val projectedEnd = if (workedDaysCount > 0) {
            monthEarnedSelected + (dailyAvg * remainingAfterTodayWorkDays)
        } else {
            0.0
        }

        val projectedAttainmentPct = (projectedEnd / monthlyGoal) * 100.0
        val monthAttainmentPct = (monthEarnedSelected / monthlyGoal) * 100.0
        val remainingTargetNow = (monthlyGoal - monthEarnedSelected).coerceAtLeast(0.0)

        val monthRideDist = monthRides.sumOf {
            plausibleDistanceKm(it.distanceKm) + plausibleDistanceKm(it.pickupDistanceKm)
        }
        val monthJourneyDist = monthJourneys.sumOf {
            plausibleDistanceKm(maxOf(it.distanceKm, it.gpsDistanceKm))
        }
        val totalDist = maxOf(monthRideDist, monthJourneyDist)
        val totalMinutes = monthRides.sumOf { it.durationMinutes.coerceAtLeast(0) }

        val avgPerKm = if (totalDist > 0.0) monthEarnedSelected / totalDist else null
        val avgPerHour = if (totalMinutes > 0) monthEarnedSelected / (totalMinutes / 60.0) else null

        val bestDay = activeDayBuckets.entries
            .maxByOrNull { (_, list) -> list.sumOf { rideValue(it) } }
            ?.let { (_, list) ->
                val sum = list.sumOf { rideValue(it) }
                val label = list.firstOrNull()?.let { RodaTime.formatDayMonth(it.timestampMillis) } ?: ""
                "$label (R$ ${"%.2f".format(sum).replace('.', ',')})"
            }

        val paceStatus = when {
            workedDaysCount == 0 && monthEarnedSelected <= 0.0 -> MonthlyPaceStatus.ATENCAO
            projectedAttainmentPct >= 105.0 -> MonthlyPaceStatus.ACIMA_DO_RITMO
            projectedAttainmentPct >= 92.0 -> MonthlyPaceStatus.NO_RITMO
            projectedAttainmentPct >= 75.0 -> MonthlyPaceStatus.ATENCAO
            else -> MonthlyPaceStatus.ABAIXO
        }

        val monthName = RodaTime.formatMonthYear(nowMillis)

        val todayShortfall = (adjustedToday - todayEarned).coerceAtLeast(0.0)
        val upcomingDaysAfterToday = remainingAfterTodayWorkDays
        val projectedNextDaysGoal = if (!config.enableGoalCarryover) {
            baseDailyGoal
        } else if (upcomingDaysAfterToday > 0) {
            remainingTargetNow / upcomingDaysAfterToday.toDouble()
        } else {
            remainingTargetNow
        }
        val dailyRedistributionDelta = adjustedToday - baseDailyGoal

        return MonthlyGoalAnalytics(
            monthLabel = monthName,
            monthlyGoalBrl = monthlyGoal,
            plannedWorkDaysPerMonth = plannedDays,
            baseDailyGoalBrl = baseDailyGoal,
            adjustedDailyGoalTodayBrl = adjustedToday,
            carryoverDeltaBrl = carryoverDelta,
            carryoverEnabled = config.enableGoalCarryover,
            monthEarnedGrossBrl = monthEarnedGross,
            monthEarnedNetRealBrl = monthEarnedReal,
            todayEarnedBrl = todayEarned,
            remainingMonthlyTargetBrl = remainingTargetNow,
            remainingWorkDaysIncludingToday = remainingWorkDaysIncludingToday,
            workedDaysCount = workedDaysCount,
            monthRidesCount = monthRides.size,
            monthDistanceKm = totalDist,
            monthMinutes = totalMinutes,
            currentDailyAverageBrl = dailyAvg,
            projectedMonthEndBrl = projectedEnd,
            projectedAttainmentPercent = projectedAttainmentPct,
            monthAttainmentPercent = monthAttainmentPct,
            averagePerKmBrl = avgPerKm,
            averagePerHourBrl = avgPerHour,
            bestDaySummary = bestDay,
            paceStatus = paceStatus,
            todayShortfallBrl = todayShortfall,
            projectedNextDaysGoalBrl = projectedNextDaysGoal,
            dailyRedistributionDeltaBrl = dailyRedistributionDelta
        )
    }

    private fun plausibleDistanceKm(value: Double): Double = when {
        !value.isFinite() || value <= 0.0 -> 0.0
        value > OdometerInput.MAX_PLAUSIBLE_SHIFT_DISTANCE_KM ->
            OdometerInput.MAX_PLAUSIBLE_SHIFT_DISTANCE_KM
        else -> value
    }

    private fun dayKey(millis: Long): String = RodaTime.dayKey(millis)
}
