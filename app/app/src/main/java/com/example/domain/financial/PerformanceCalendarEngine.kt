package com.example.domain.financial

import com.example.data.local.FuelingEntity
import com.example.data.local.JourneyEntity
import com.example.data.local.RideEntity
import com.example.data.local.RidePlatform
import com.example.data.local.VehicleProfileEntity
import com.example.domain.journey.OdometerInput
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RideRecordState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class CalendarDayStatus {
    NONE,
    GOAL_MET,
    PARTIAL,
    NEGATIVE
}

data class CalendarDaySummary(
    val dayOfMonth: Int,
    val fullDateLabel: String,
    val shortDateLabel: String,
    val isToday: Boolean,
    val isFuture: Boolean,
    val ridesCount: Int,
    val grossRevenueBrl: Double,
    val netEarningsBrl: Double,
    val estimatedCostsBrl: Double,
    val realNetProfitBrl: Double,
    val distanceKm: Double,
    val workedMinutes: Int,
    val earningsPerKmBrl: Double?,
    val earningsPerHourBrl: Double?,
    val dailyGoalTargetBrl: Double,
    val selectedMetricValueBrl: Double,
    val goalAttainmentPercent: Double,
    val status: CalendarDayStatus,
    val rides: List<RideEntity>,
    val journeys: List<JourneyEntity> = emptyList(),
    val platformBreakdowns: List<PlatformBreakdown>
)

data class MonthCalendarReport(
    val year: Int,
    val monthZeroBased: Int,
    val monthTitle: String,
    val firstDaySundayOffset: Int, // 0 = Sunday .. 6 = Saturday
    val days: List<CalendarDaySummary>,
    val workedDaysCount: Int,
    val goalMetDaysCount: Int,
    val totalMonthSelectedBrl: Double,
    val totalMonthRides: Int,
    val totalMonthDistanceKm: Double,
    val bestDayOfMonth: Int?,
    val bestDayValueBrl: Double,
    val totalMonthGrossBrl: Double = 0.0,
    val totalMonthRealNetBrl: Double = 0.0
)

class PerformanceCalendarEngine(
    private val financialEngine: FinancialEngine = FinancialEngine()
) {

    /** Protege o calendario de dados antigos com km absurdo (ex.: 193.166 km). */
    private fun plausibleDistanceKm(value: Double): Double = when {
        !value.isFinite() || value <= 0.0 -> 0.0
        value > OdometerInput.MAX_PLAUSIBLE_SHIFT_DISTANCE_KM ->
            OdometerInput.MAX_PLAUSIBLE_SHIFT_DISTANCE_KM
        else -> value
    }

    fun buildMonthReport(
        monthOffsetFromCurrent: Int,
        allRegisteredRides: List<RideEntity>,
        allJourneys: List<JourneyEntity>,
        fuelings: List<FuelingEntity>,
        vehicleProfile: VehicleProfileEntity?,
        config: RideEvaluationConfig,
        useRealMode: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): MonthCalendarReport {
        val localePtBr = Locale("pt", "BR")
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val todayYear = nowCal.get(Calendar.YEAR)
        val todayMonth = nowCal.get(Calendar.MONTH)
        val todayDay = nowCal.get(Calendar.DAY_OF_MONTH)

        val targetCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, monthOffsetFromCurrent)
        }

        val targetYear = targetCal.get(Calendar.YEAR)
        val targetMonth = targetCal.get(Calendar.MONTH)
        val daysInMonth = targetCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val firstDayOffset = (targetCal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)

        val monthTitle = SimpleDateFormat("MMMM yyyy", localePtBr)
            .format(targetCal.time)
            .replaceFirstChar { it.titlecase(localePtBr) }

        val dailyGoalTarget = if (config.monthlyGoalBrl > 0.0 && config.plannedWorkDaysPerMonth > 0) {
            config.monthlyGoalBrl / config.plannedWorkDaysPerMonth.toDouble()
        } else {
            config.dailyGoalBrl.coerceAtLeast(1.0)
        }

        val indicators = financialEngine.calculateVehicleIndicators(
            fuelings = fuelings,
            vehicleProfile = vehicleProfile,
            fallbackFuelPricePerL = config.referenceFuelPriceBrl
        )
        val costPerKm = financialEngine.resolveCostPerKm(indicators, config)

        val monthStartMillis = targetCal.timeInMillis
        val nextMonthCal = (targetCal.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
        val monthEndMillis = nextMonthCal.timeInMillis

        val monthRides = allRegisteredRides.filter {
            it.rideState != RideRecordState.TOCADA.name &&
                it.timestampMillis in monthStartMillis until monthEndMillis
        }
        val monthJourneys = allJourneys.filter {
            it.startedAtMillis in monthStartMillis until monthEndMillis
        }

        val ridesByDay = monthRides.groupBy { ride ->
            Calendar.getInstance().apply { timeInMillis = ride.timestampMillis }.get(Calendar.DAY_OF_MONTH)
        }
        val journeysByDay = monthJourneys.groupBy { j ->
            Calendar.getInstance().apply { timeInMillis = j.startedAtMillis }.get(Calendar.DAY_OF_MONTH)
        }

        val fullDateFmt = SimpleDateFormat("dd 'de' MMMM 'de' yyyy", localePtBr)
        val shortDateFmt = SimpleDateFormat("dd/MM", localePtBr)

        val days = (1..daysInMonth).map { day ->
            val dayCal = (targetCal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, day) }
            val dayRides = ridesByDay[day].orEmpty().sortedByDescending { it.timestampMillis }
            val dayJourneys = journeysByDay[day].orEmpty()

            val gross = dayRides.sumOf { it.grossAmount }
            val net = dayRides.sumOf { it.netPlatformAmount }
            val rideDist = dayRides.sumOf {
                plausibleDistanceKm(it.distanceKm) + plausibleDistanceKm(it.pickupDistanceKm)
            }
            val journeyDist = dayJourneys.sumOf {
                plausibleDistanceKm(maxOf(it.distanceKm, it.gpsDistanceKm))
            }
            val totalDist = maxOf(rideDist, journeyDist)
            val totalMins = dayRides.sumOf { it.durationMinutes }

            val variableCost = costPerKm * totalDist
            val dayStartMillis = dayCal.timeInMillis
            val nextDayMillis = (dayCal.clone() as Calendar)
                .apply { add(Calendar.DAY_OF_MONTH, 1) }
                .timeInMillis
            val dayEndMillis = minOf(nowMillis, nextDayMillis)
            val fixedCost = if (!config.includeFixedCost) {
                0.0
            } else {
                financialEngine.proratedFixedCostsForWindow(
                    journeys = dayJourneys,
                    rides = dayRides,
                    vehicleProfile = vehicleProfile,
                    config = config,
                    windowStartMillis = dayStartMillis,
                    windowEndMillis = dayEndMillis
                )
            }
            val totalCosts = variableCost + fixedCost
            val realProfit = net - totalCosts
            val selectedMetric = if (useRealMode) realProfit else net

            val perKm = if (totalDist > 0.0) selectedMetric / totalDist else null
            val perHour = if (totalMins > 0) selectedMetric / (totalMins / 60.0) else null
            val attainmentPct = if (dailyGoalTarget > 0.0) {
                (selectedMetric / dailyGoalTarget) * 100.0
            } else {
                0.0
            }

            val isToday = targetYear == todayYear && targetMonth == todayMonth && day == todayDay
            val isFuture = (targetYear > todayYear) ||
                (targetYear == todayYear && targetMonth > todayMonth) ||
                (targetYear == todayYear && targetMonth == todayMonth && day > todayDay)

            val hasActivity = dayRides.isNotEmpty() || dayJourneys.isNotEmpty()
            val status = when {
                !hasActivity -> CalendarDayStatus.NONE
                selectedMetric < 0.0 -> CalendarDayStatus.NEGATIVE
                attainmentPct >= 100.0 -> CalendarDayStatus.GOAL_MET
                else -> CalendarDayStatus.PARTIAL
            }

            val breakdowns = dayRides
                .groupBy { it.platform }
                .map { (platformKey, groupRides) ->
                    val pGross = groupRides.sumOf { it.grossAmount }
                    val pNet = groupRides.sumOf { it.netPlatformAmount }
                    val pDist = groupRides.sumOf {
                        plausibleDistanceKm(it.distanceKm) + plausibleDistanceKm(it.pickupDistanceKm)
                    }
                    val pCost = costPerKm * pDist
                    val pProfit = pNet - pCost
                    val share = if (net > 0.0) (pNet / net) * 100.0 else 0.0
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

            CalendarDaySummary(
                dayOfMonth = day,
                fullDateLabel = fullDateFmt.format(Date(dayCal.timeInMillis)),
                shortDateLabel = shortDateFmt.format(Date(dayCal.timeInMillis)),
                isToday = isToday,
                isFuture = isFuture,
                ridesCount = dayRides.size,
                grossRevenueBrl = gross,
                netEarningsBrl = net,
                estimatedCostsBrl = totalCosts,
                realNetProfitBrl = realProfit,
                distanceKm = totalDist,
                workedMinutes = totalMins,
                earningsPerKmBrl = perKm,
                earningsPerHourBrl = perHour,
                dailyGoalTargetBrl = dailyGoalTarget,
                selectedMetricValueBrl = selectedMetric,
                goalAttainmentPercent = attainmentPct,
                status = status,
                rides = dayRides,
                journeys = dayJourneys.sortedByDescending { it.startedAtMillis },
                platformBreakdowns = breakdowns
            )
        }

        val activeDays = days.filter { it.ridesCount > 0 || it.distanceKm > 0.0 }
        val bestDay = activeDays.maxByOrNull { it.selectedMetricValueBrl }

        return MonthCalendarReport(
            year = targetYear,
            monthZeroBased = targetMonth,
            monthTitle = monthTitle,
            firstDaySundayOffset = firstDayOffset,
            days = days,
            workedDaysCount = activeDays.size,
            goalMetDaysCount = activeDays.count { it.status == CalendarDayStatus.GOAL_MET },
            totalMonthSelectedBrl = activeDays.sumOf { it.selectedMetricValueBrl },
            totalMonthRides = activeDays.sumOf { it.ridesCount },
            totalMonthDistanceKm = activeDays.sumOf { it.distanceKm },
            bestDayOfMonth = bestDay?.dayOfMonth,
            bestDayValueBrl = bestDay?.selectedMetricValueBrl ?: 0.0,
            totalMonthGrossBrl = activeDays.sumOf { it.grossRevenueBrl },
            totalMonthRealNetBrl = activeDays.sumOf { it.realNetProfitBrl }
        )
    }
}
