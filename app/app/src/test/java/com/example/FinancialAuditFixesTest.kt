package com.example

import com.example.core.time.RodaTime
import com.example.data.local.CaptureSource
import com.example.data.local.ExpenseCategory
import com.example.data.local.ExpenseEntity
import com.example.data.local.JourneyEntity
import com.example.data.local.JourneyStatus
import com.example.data.local.RideEntity
import com.example.data.local.RidePlatform
import com.example.data.local.VehicleProfileEntity
import com.example.domain.financial.DriverHeatmapAnalyticsEngine
import com.example.domain.financial.FinancialEngine
import com.example.domain.financial.HeatmapPeriodFilter
import com.example.domain.financial.MonthlyGoalAndProjectionEngine
import com.example.domain.financial.PercentageMath
import com.example.domain.financial.PerformanceCalendarEngine
import com.example.domain.financial.VehicleIndicators
import com.example.domain.rides.NotificationQuietHours
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RideRecordState
import com.example.domain.rides.RideTextAndRouteParser
import com.example.domain.rides.SmartRideAdvisor
import com.example.ui.sections.PlatformRankCriterion
import com.example.ui.sections.PlatformStatMetricMode
import com.example.ui.sections.computeRidesPlatformStats
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class FinancialAuditFixesTest {

    private val engine = FinancialEngine()
    private val originalTimeZone: TimeZone = TimeZone.getDefault()

    @Before
    fun setUp() {
        RodaTime.activeTimeZone = TimeZone.getTimeZone("America/Porto_Velho")
    }

    @After
    fun tearDown() {
        RodaTime.activeTimeZone = originalTimeZone
    }

    private fun makeRide(
        id: Long,
        gross: Double,
        net: Double = gross,
        tripKm: Double = 5.0,
        pickupKm: Double = 1.0,
        durationMin: Int = 15,
        costBrl: Double = 3.0,
        profitBrl: Double = net - costBrl,
        timestampMillis: Long = System.currentTimeMillis(),
        platform: String = RidePlatform.URBANO.name,
        state: RideRecordState = RideRecordState.REGISTRADA,
        destination: String = "Centro"
    ): RideEntity = RideEntity(
        id = id,
        driverId = "driver_audit",
        journeyId = 1L,
        platform = platform,
        grossAmount = gross,
        platformFeeAmount = (gross - net).coerceAtLeast(0.0),
        netPlatformAmount = net,
        distanceKm = tripKm,
        durationMinutes = durationMin,
        captureSource = CaptureSource.AUTO_CAPTURE.name,
        estimatedCostBrl = costBrl,
        estimatedNetProfitBrl = profitBrl,
        timestampMillis = timestampMillis,
        rideState = state.name,
        pickupDistanceKm = pickupKm,
        originText = "Origem",
        destinationText = destination
    )

    private fun makeJourney(
        id: Long,
        startedAt: Long,
        endedAt: Long? = null,
        pausedAt: Long? = null,
        totalPaused: Long = 0L,
        distanceKm: Double = 0.0,
        gpsDistanceKm: Double = 0.0,
        fixedDailyCostBrl: Double = 100.0
    ): JourneyEntity = JourneyEntity(
        id = id,
        driverId = "driver_audit",
        startedAtMillis = startedAt,
        endedAtMillis = endedAt,
        pausedAtMillis = pausedAt,
        totalPausedMillis = totalPaused,
        distanceKm = distanceKm,
        gpsDistanceKm = gpsDistanceKm,
        fixedDailyCostBrl = fixedDailyCostBrl,
        status = if (endedAt != null) JourneyStatus.FINISHED.name else if (pausedAt != null) JourneyStatus.PAUSED.name else JourneyStatus.ACTIVE.name,
        startOdometerKm = 0.0
    )

    private fun millisAt(year: Int, monthZero: Int, day: Int, hour: Int, minute: Int = 0): Long =
        Calendar.getInstance(RodaTime.activeTimeZone).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZero)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test
    fun `RodaTime supports configurable timezone and year-safe day keys`() {
        val instant = millisAt(2025, Calendar.DECEMBER, 31, 23, 30) // 23:30 UTC-4 -> 03:30 UTC next year
        assertEquals("2025-12-31", RodaTime.dayKey(instant))
        assertEquals(2025, RodaTime.year(instant))
        assertEquals("31/12", RodaTime.formatDayMonth(instant))
        assertEquals("23:30", RodaTime.formatTimeOnly(instant))

        val dayStart = RodaTime.startOfDayMillis(instant)
        assertEquals(0, RodaTime.hourOfDay(dayStart))

        val sevenDaysStart = RodaTime.rollingDaysStartMillis(7, instant)
        assertEquals("2025-12-25", RodaTime.dayKey(sevenDaysStart))

        // Switch timezone dynamically -> same epoch instant crosses into 2026 in UTC
        RodaTime.activeTimeZone = TimeZone.getTimeZone("UTC")
        assertEquals("2026-01-01", RodaTime.dayKey(instant))
        assertEquals(2026, RodaTime.year(instant))
    }

    @Test
    fun `PercentageMath rounds accurately and largestRemainder sums to 100`() {
        assertEquals(33, PercentageMath.roundPercentInt(1, 3))
        assertEquals(67, PercentageMath.roundPercentInt(2, 3))
        assertEquals(0, PercentageMath.roundPercentInt(5, 0))
        assertEquals(99, PercentageMath.roundPercentInt(0.986, 1.0))

        val equal = PercentageMath.largestRemainderPercents(listOf(1.0, 1.0, 1.0))
        assertEquals(100, equal.sum())
        assertEquals(listOf(34, 33, 33), equal)

        val zeros = PercentageMath.largestRemainderPercents(listOf(0.0, 0.0, 0.0))
        assertEquals(listOf(0, 0, 0), zeros)

        val skewed = PercentageMath.largestRemainderPercents(listOf(2.0, 3.0, 5.0, 1.0))
        assertEquals(100, skewed.sum())
    }

    @Test
    fun `FinancialEngine separates variable cost per km from all-in cost per km`() {
        val indicators = VehicleIndicators(
            averageConsumptionKmPerL = 10.0,
            estimatedAutonomyKm = 500.0,
            costPerKmBrl = 0.80,
            latestFuelPricePerL = 5.0,
            dataOriginLabel = "TEST",
            fuelCostPerKmBrl = 0.50,
            maintenanceCostPerKmBrl = 0.20,
            tireCostPerKmBrl = 0.10,
            depreciationPerKmBrl = 0.0
        )
        val profile = VehicleProfileEntity(
            driverId = "driver_audit",
            financingMonthlyBrl = 900.0,
            insuranceYearlyBrl = 0.0,
            ipvaYearlyBrl = 0.0,
            monthlyKm = 3000.0
        )
        val config = RideEvaluationConfig(
            includeFuelCost = true,
            includeMaintenanceCost = true,
            includeFixedCost = true,
            otherVariableCostPerKmBrl = 0.05
        )
        val variablePerKm = engine.resolveCostPerKm(indicators, config)
        val allInPerKm = engine.resolveTotalCostPerKmAllIn(indicators, profile, config)

        assertEquals(0.85, variablePerKm, 0.0001)
        assertEquals(1.15, allInPerKm, 0.0001) // 0.85 + 900/3000

        val noFixed = config.copy(includeFixedCost = false)
        assertEquals(0.85, engine.resolveTotalCostPerKmAllIn(indicators, profile, noFixed), 0.0001)
    }

    @Test
    fun `FinancialEngine deduplicates overlapping maintenance and tire expenses per category`() {
        val indicators = VehicleIndicators(
            averageConsumptionKmPerL = 10.0,
            estimatedAutonomyKm = 500.0,
            costPerKmBrl = 0.80,
            latestFuelPricePerL = 5.0,
            dataOriginLabel = "TEST",
            fuelCostPerKmBrl = 0.50,
            maintenanceCostPerKmBrl = 0.20, // 100 km -> R$ 20
            tireCostPerKmBrl = 0.10,        // 100 km -> R$ 10
            depreciationPerKmBrl = 0.0
        )
        val config = RideEvaluationConfig(
            includeFuelCost = true,
            includeMaintenanceCost = true,
            otherVariableCostPerKmBrl = 0.0
        )
        val expenses = listOf(
            ExpenseEntity(driverId = "driver_audit", category = ExpenseCategory.MANUTENCAO.name, amountBrl = 50.0), // > R$ 20 -> takes 50
            ExpenseEntity(driverId = "driver_audit", category = ExpenseCategory.PNEUS.name, amountBrl = 5.0),       // < R$ 10 -> takes 10
            ExpenseEntity(driverId = "driver_audit", category = ExpenseCategory.CAFE_LANCHE.name, amountBrl = 15.0) // always added
        )
        val breakdown = engine.calculateDeduplicatedOperatingCosts(
            expenses = expenses,
            distanceKm = 100.0,
            indicators = indicators,
            costConfig = config
        )
        // Fuel 50 + effectiveMaint max(20,50)=50 + effectiveTires max(10,5)=10 + other 15 = 125
        assertEquals(125.0, breakdown.variablePlusManualTotalBrl, 0.001)
        assertEquals(70.0, breakdown.manualExpensesTotalBrl, 0.001)
        // Raw sum was 50+20+10+50+5+15 = 150 -> saved 25 (20 maint provision + 5 tire manual)
        assertEquals(25.0, breakdown.overlappingSavedBrl, 0.001)
    }

    @Test
    fun `FinancialEngine prorates fixed cost and completed pause overlap across midnight`() {
        // Journey: Day 1 22:00 -> Day 2 02:00 (4h total), 1h completed pause total
        val start = millisAt(2026, Calendar.MARCH, 10, 22, 0)
        val end = millisAt(2026, Calendar.MARCH, 11, 2, 0)
        val day1End = millisAt(2026, Calendar.MARCH, 11, 0, 0)
        val journey = makeJourney(
            id = 1L,
            startedAt = start,
            endedAt = end,
            totalPaused = 3_600_000L, // 1h paused out of 4h
            fixedDailyCostBrl = 100.0
        )
        // Window is Day 1 22:00..24:00 (2h = 50% of journey -> 0.5h pause -> 1.5h worked out of 10h planned = 15% of 100 = R$ 15)
        val fixed = engine.proratedDailyFixedCost(
            dailyFixedCostBrl = 100.0,
            dayJourneys = listOf(journey),
            hoursWorkedPerDay = 10,
            windowStartMillis = start,
            windowEndMillis = day1End
        )
        assertEquals(15.0, fixed, 0.01)
    }

    @Test
    fun `MonthlyGoalAndProjectionEngine falls back to dailyGoal when monthlyGoal is zero`() {
        val monthlyEngine = MonthlyGoalAndProjectionEngine()
        val now = millisAt(2026, Calendar.JUNE, 15, 12, 0)
        val config = RideEvaluationConfig(
            monthlyGoalBrl = 0.0,
            dailyGoalBrl = 250.0,
            plannedWorkDaysPerMonth = 20
        )
        val report = monthlyEngine.calculate(
            allRegisteredRides = emptyList(),
            allJourneys = emptyList(),
            config = config,
            useRealMode = false,
            nowMillis = now
        )
        assertEquals(5000.0, report.monthlyGoalBrl, 0.001)
        assertEquals(250.0, report.baseDailyGoalBrl, 0.001)
    }

    @Test
    fun `PerformanceCalendarEngine includes expenses and marks expense-only days active`() {
        val calEngine = PerformanceCalendarEngine(engine)
        val now = millisAt(2026, Calendar.MAY, 10, 14, 0)
        val expenseTime = millisAt(2026, Calendar.MAY, 5, 9, 0)
        val expense = ExpenseEntity(
            driverId = "driver_audit",
            category = ExpenseCategory.CAFE_LANCHE.name,
            amountBrl = 22.50,
            timestampMillis = expenseTime
        )
        val report = calEngine.buildMonthReport(
            monthOffsetFromCurrent = 0,
            allRegisteredRides = emptyList(),
            allJourneys = emptyList(),
            fuelings = emptyList(),
            vehicleProfile = null,
            config = RideEvaluationConfig(includeFixedCost = false),
            useRealMode = true,
            nowMillis = now,
            expenses = listOf(expense)
        )
        val day5 = report.days.first { it.dayOfMonth == 5 }
        assertEquals(22.50, day5.estimatedCostsBrl, 0.001)
        assertEquals(-22.50, day5.realNetProfitBrl, 0.001)
        assertEquals(1, report.workedDaysCount)
    }

    @Test
    fun `SmartRideAdvisor rejects incomplete outliers and computes weighted averages`() {
        val now = millisAt(2026, Calendar.JULY, 20, 15, 0)
        val completeShort = makeRide(1, gross = 10.0, tripKm = 4.0, pickupKm = 1.0, durationMin = 15, timestampMillis = now - 3_600_000L) // 5km, 15m -> 2.00/km
        val completeLong = makeRide(2, gross = 30.0, tripKm = 14.0, pickupKm = 1.0, durationMin = 45, timestampMillis = now - 7_200_000L) // 15km, 45m -> 2.00/km
        val completeThird = makeRide(3, gross = 40.0, tripKm = 9.0, pickupKm = 1.0, durationMin = 30, timestampMillis = now - 10_800_000L) // 10km, 30m -> 4.00/km
        val zeroKm = makeRide(4, gross = 20.0, tripKm = 0.0, pickupKm = 0.0, durationMin = 0, timestampMillis = now - 1_000L)
        val outlier = makeRide(5, gross = 100.0, tripKm = 0.5, pickupKm = 0.0, durationMin = 5, timestampMillis = now - 2_000L) // 200/km
        val tooOld = makeRide(6, gross = 200.0, tripKm = 50.0, pickupKm = 0.0, durationMin = 60, timestampMillis = now - 40L * 86_400_000L)

        assertFalse(SmartRideAdvisor.isCompleteForStats(zeroKm))
        assertFalse(SmartRideAdvisor.isCompleteForStats(outlier))
        assertTrue(SmartRideAdvisor.isCompleteForStats(completeShort))
        assertEquals(0, SmartRideAdvisor.totalMinutes(zeroKm))

        val baseline = SmartRideAdvisor.baseline(
            rides = listOf(completeShort, completeLong, completeThird, zeroKm, outlier, tooOld),
            nowMillis = now
        )
        assertNotNull(baseline)
        // Total gross = 80, total km = 30 -> weighted avg = 2.6667 (simple avg would be (2+2+4)/3 = 2.6667; test hours: 80 / 1.5h = 53.333)
        assertEquals(3, baseline!!.sampleSize)
        assertEquals(80.0 / 30.0, baseline.avgPerKm, 0.001)
        assertEquals(80.0 / 1.5, baseline.avgPerHour, 0.01)
    }

    @Test
    fun `DriverHeatmapAnalyticsEngine filters outliers and uses pickup km and gross ticket`() {
        val now = millisAt(2026, Calendar.AUGUST, 10, 14, 0)
        val r1 = makeRide(1, gross = 20.0, net = 16.0, tripKm = 4.0, pickupKm = 1.0, durationMin = 0, costBrl = 4.0, profitBrl = 12.0, timestampMillis = now)
        val outlier = makeRide(2, gross = 50.0, net = 50.0, tripKm = 0.0, pickupKm = 0.0, durationMin = 0, costBrl = 0.0, profitBrl = 50.0, timestampMillis = now)

        val report = DriverHeatmapAnalyticsEngine().calculate(
            allRides = listOf(r1, outlier),
            neighborhoodRules = emptyList(),
            period = HeatmapPeriodFilter.MES,
            nowMillis = now
        )
        assertEquals(1, report.complexStats.analyzedRidesCount)
        assertEquals(20.0, report.complexStats.avgTicketBrl, 0.001)
        assertEquals(5.0, report.complexStats.avgDistanceKm, 0.001) // trip 4 + pickup 1
        assertEquals(0.0, report.complexStats.avgDurationMin, 0.001) // 0 not forced to 1
    }

    @Test
    fun `RideTextAndRouteParser parses localized numbers safely`() {
        val parser = RideTextAndRouteParser()
        assertEquals(1200.0, parser.parseLocalizedNumber("1.200")!!, 0.001)
        assertEquals(1200.50, parser.parseLocalizedNumber("1.200,50")!!, 0.001)
        assertEquals(12.50, parser.parseLocalizedNumber("12,50")!!, 0.001)
        assertEquals(1200.50, parser.parseLocalizedNumber("1,200.50")!!, 0.001)
        assertEquals(1.2, parser.parseLocalizedNumber("1.2")!!, 0.001)
        assertNull(parser.parseLocalizedNumber("abc"))
    }

    @Test
    fun `computeRidesPlatformStats excludes incomplete rides from avgPerKm while preserving volume share`() {
        val good = makeRide(1, gross = 24.0, tripKm = 5.0, pickupKm = 1.0, platform = RidePlatform.URBANO.name, state = RideRecordState.TOCADA) // 4.00/km
        val incomplete = makeRide(2, gross = 30.0, tripKm = 0.0, pickupKm = 0.0, platform = RidePlatform.URBANO.name, state = RideRecordState.TOCADA)
        val other = makeRide(3, gross = 12.0, tripKm = 5.0, pickupKm = 1.0, platform = RidePlatform.RAPIDOC.name, state = RideRecordState.TOCADA) // 2.00/km

        val summary = computeRidesPlatformStats(
            registeredRides = emptyList(),
            touchedRides = listOf(good, incomplete, other),
            mode = PlatformStatMetricMode.TOCADAS,
            criterion = PlatformRankCriterion.BEST_PER_KM
        )
        val urbano = summary.stats.first { it.platform == RidePlatform.URBANO }
        assertEquals(2, urbano.activeCount)
        assertEquals(4.00, urbano.avgPerKmBrl, 0.001) // incomplete excluded from R$/km
        assertEquals(100f, summary.stats.sumOf { it.sharePercent.toDouble() }.toFloat(), 0.01f)
    }

    @Test
    fun `NotificationQuietHours wraps across midnight cleanly`() {
        assertTrue(NotificationQuietHours.isQuiet(23, 22, 7))
        assertTrue(NotificationQuietHours.isQuiet(6, 22, 7))
        assertFalse(NotificationQuietHours.isQuiet(14, 22, 7))
        assertFalse(NotificationQuietHours.isQuiet(22, 22, 22))
    }
}
