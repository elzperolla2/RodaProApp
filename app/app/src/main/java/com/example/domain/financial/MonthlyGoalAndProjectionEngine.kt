package com.example.domain.financial

import com.example.data.local.JourneyEntity
import com.example.data.local.RideEntity
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RideRecordState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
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
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val currentMonth = cal.get(Calendar.MONTH)
        val currentYear = cal.get(Calendar.YEAR)
        val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        val totalDaysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(dayOfMonth)

        val monthStartCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val monthStartMillis = monthStartCal.timeInMillis

        val todayStartCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        // O fechamento do turno avança esta marca; a meta "de hoje" recomeça
        // no novo turno sem perder o histórico do mês.
        val todayStartMillis = dayStartMillis.takeIf { it > 0L } ?: todayStartCal.timeInMillis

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
        val monthlyGoal = config.monthlyGoalBrl.coerceAtLeast(1.0)
        val baseDailyGoal = if (config.dailyGoalBrl > 0.0 && config.monthlyGoalBrl <= 0.0) {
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

        val monthRideDist = monthRides.sumOf { it.distanceKm + it.pickupDistanceKm }
        val monthJourneyDist = monthJourneys.sumOf { it.distanceKm }
        val totalDist = maxOf(monthRideDist, monthJourneyDist)
        val totalMinutes = monthRides.sumOf { it.durationMinutes }

        val avgPerKm = if (totalDist > 0.0) monthEarnedSelected / totalDist else null
        val avgPerHour = if (totalMinutes > 0) monthEarnedSelected / (totalMinutes / 60.0) else null

        val bestDay = activeDayBuckets.entries
            .maxByOrNull { (_, list) -> list.sumOf { rideValue(it) } }
            ?.let { (key, list) ->
                val sum = list.sumOf { rideValue(it) }
                "$key (R$ ${"%.2f".format(sum).replace('.', ',')})"
            }

        val paceStatus = when {
            workedDaysCount == 0 && monthEarnedSelected <= 0.0 -> MonthlyPaceStatus.ATENCAO
            projectedAttainmentPct >= 105.0 -> MonthlyPaceStatus.ACIMA_DO_RITMO
            projectedAttainmentPct >= 92.0 -> MonthlyPaceStatus.NO_RITMO
            projectedAttainmentPct >= 75.0 -> MonthlyPaceStatus.ATENCAO
            else -> MonthlyPaceStatus.ABAIXO
        }

        val monthName = SimpleDateFormat("MMMM yyyy", Locale("pt", "BR"))
            .format(Date(nowMillis))
            .replaceFirstChar { it.titlecase(Locale("pt", "BR")) }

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

    private fun dayKey(millis: Long): String {
        return SimpleDateFormat("dd/MM", Locale("pt", "BR")).format(Date(millis))
    }
}
