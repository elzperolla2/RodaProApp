package com.example

import com.example.core.ai.RodaNorteGeminiAiService
import com.example.core.network.DemandImpactLevel
import com.example.core.network.FreeRouteCalculatorService
import com.example.core.network.GeoPoint
import com.example.core.network.HourlyWeatherSlot
import com.example.core.network.HttpsClientFactory
import com.example.core.network.LicenseCheckResponseDto
import com.example.core.network.LicenseDeviceOwnerDto
import com.example.core.network.LocalEventNewsItem
import com.example.core.network.RegisterRequestDto
import com.example.core.network.WeatherAndEventsService
import com.example.core.network.WeatherConditionType
import com.example.core.security.AttemptLimitState
import com.example.core.security.AuthAttemptLimiter
import com.example.data.local.FuelingEntity
import com.example.data.local.JourneyEntity
import com.example.data.local.JourneyDistanceSource
import com.example.data.local.JourneyStatus
import com.example.data.local.MaintenanceCategory
import com.example.data.local.MaintenanceItemEntity
import com.example.data.local.MaintenanceLogEntity
import com.example.data.local.NeighborhoodRuleEntity
import com.example.data.local.RideEntity
import com.example.data.local.RidePlatform
import com.example.data.local.VehicleProfileEntity
import com.example.data.local.VehiclePropulsionType
import com.example.data.repository.AuthRepository
import com.example.domain.financial.CalendarDayStatus
import com.example.domain.financial.DriverHeatmapAnalyticsEngine
import com.example.domain.financial.FinancialEngine
import com.example.domain.financial.HeatmapMetricMode
import com.example.domain.financial.HeatmapPeriodFilter
import com.example.domain.financial.MonthlyGoalAndProjectionEngine
import com.example.domain.financial.PerformanceCalendarEngine
import com.example.domain.rides.EnrouteDecisionEngine
import com.example.domain.rides.EnroutePoint
import com.example.domain.rides.EvaluationCriterion
import com.example.domain.rides.EvaluationDataQuality
import com.example.domain.rides.ParsedRideOffer
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.RideRecordState
import com.example.domain.journey.JourneyStateMachine
import com.example.domain.journey.JourneyTransitionResult
import com.example.domain.journey.OdometerInput
import com.example.domain.maintenance.MaintenanceAlertStatus
import com.example.domain.maintenance.MaintenanceEngine
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.NotificationQuietHours
import com.example.domain.rides.OfferWindowPolicy
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RobotConfig
import com.example.domain.rides.RideEvaluationEngine
import com.example.domain.rides.SmartRideAdvisor
import com.example.domain.rides.RideTextAndRouteParser
import com.example.domain.rides.RobotRuntimeController
import com.example.domain.rides.SemaphoreGrade
import com.example.domain.rides.TextNormalizer
import com.example.ui.components.computeEffectiveDayPerKmWithNegativeZone
import com.example.ui.sections.alignSlotsFromCurrentHour
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RodaNorteDomainUnitTests {

    @Test
    fun `plataformas remotas do painel recebem o enum correto`() {
        assertEquals(
            RidePlatform.UBER,
            PlatformCatalog.inferPlatform("uber", "com.ubercab.driver", "Uber")
        )
        assertEquals(
            RidePlatform.NINE_NINE,
            PlatformCatalog.inferPlatform("99", "com.taxis99", "99 Motorista")
        )
        assertEquals(
            RidePlatform.RAPIDOC,
            PlatformCatalog.inferPlatform(
                "rapidocar",
                "br.com.devbase.rapidocar.prestador",
                "RápidoCar"
            )
        )
        assertEquals(
            RidePlatform.URBANO,
            PlatformCatalog.inferPlatform(
                "urbano-norte",
                "br.com.urbanonorte.taxi.drivermachine",
                "Urbano Norte"
            )
        )
        assertEquals(
            RidePlatform.URBAN66,
            PlatformCatalog.inferPlatform("urban66", "br.com.urban66.taxi.drivermachine", "Urban66")
        )
    }

    @Test
    fun `corrida inteligente usa a pior nota e compara com as ultimas 30`() {
        val config = RideEvaluationConfig()
        val engine = RideEvaluationEngine()
        // R$/km bom, R$/h ruim: o pior critério manda.
        assertEquals(
            SemaphoreGrade.RUIM,
            engine.gradeFor(
                perKm = 2.22,
                perHour = 25.93,
                totalMinutes = 28,
                marginPct = 60.0,
                netProfit = 12.0,
                config = config
            )
        )

        val now = System.currentTimeMillis()
        fun ride(
            id: Long,
            fare: Double,
            tripKm: Double,
            pickupKm: Double,
            minutes: Int
        ) = RideEntity(
            id = id,
            driverId = "driver",
            platform = "UBER",
            grossAmount = fare,
            platformFeeAmount = 0.0,
            netPlatformAmount = fare,
            distanceKm = tripKm,
            durationMinutes = minutes,
            pickupDistanceKm = pickupKm,
            timestampMillis = now - id * 60_000L,
            estimatedNetProfitBrl = fare * 0.7,
            destinationRisk = "BOM",
            qualityRating = "RUIM"
        )

        // Baseline baixa: R$ 1,20/km e R$ 18/h (5 ofertas).
        val baselineRides = (1L..5L).map { ride(it, 9.0, 7.5, 0.0, 30) }
        val baseline = SmartRideAdvisor.baseline(baselineRides)
        assertTrue(baseline != null)
        assertEquals(5, baseline!!.sampleSize)

        // Oferta acima da média histórica, mas ainda RUIM em números
        // absolutos: a referência não pode promover uma corrida de R$ 1,50/km.
        val offer = ride(100L, 15.0, 10.0, 0.0, 36)
        val metrics = SmartRideAdvisor.metrics(offer, config, baseline)
        assertTrue(metrics.perKm > 1.3)
        assertTrue(metrics.perHour > 18.0)
        assertEquals(SemaphoreGrade.RUIM, metrics.grade)

        val shortLong = com.example.domain.rides.SmartRideBaseline(
            sampleSize = 10,
            avgPerKm = 2.0,
            avgPerHour = 50.0,
            shortPerKm = 2.5,
            shortPerHour = 60.0,
            longPerKm = 1.8,
            longPerHour = 40.0,
            shortMaxKm = 6.0,
            longMinKm = 12.0
        )
        val shortLongConfig = RideEvaluationConfig(shortMaxKm = 6.0, longMinKm = 12.0)
        assertEquals(
            2.5,
            SmartRideAdvisor.referenceFor(shortLongConfig, shortLong, 5.0).first,
            0.01
        )
        assertEquals(
            1.8,
            SmartRideAdvisor.referenceFor(shortLongConfig, shortLong, 13.0).first,
            0.01
        )
        val middle = SmartRideAdvisor.referenceFor(shortLongConfig, shortLong, 9.0).first
        assertTrue(middle in 1.8..2.5)
    }

    @Test
    fun `automatico usa media de 7 dias e regua 90 70`() {
        val now = System.currentTimeMillis()
        fun ride(id: Long, fare: Double, km: Double, minutes: Int) = RideEntity(
            id = id,
            driverId = "driver",
            platform = "UBER",
            grossAmount = fare,
            platformFeeAmount = 0.0,
            netPlatformAmount = fare,
            distanceKm = km,
            durationMinutes = minutes,
            pickupDistanceKm = 0.0,
            timestampMillis = now - id * 60_000L,
            estimatedNetProfitBrl = fare * 0.7,
            destinationRisk = "BOM",
            qualityRating = "BOA"
        )
        val rides = (1L..4L).map { ride(it, 10.0, 5.0, 20) }
        val baseline = SmartRideAdvisor.baseline(rides, nowMillis = now)
        assertTrue(baseline != null)
        val reference = SmartRideAdvisor.automaticReferenceFor("UBER", baseline)
        assertEquals(2.0, reference.first, 0.01)
        assertEquals(50.0, reference.second, 0.01)

        val engine = RideEvaluationEngine()
        assertEquals(
            SemaphoreGrade.BOA,
            engine.gradeAutomatic(1.8, 50.0, 2.0, 50.0, RidePlatform.UBER)
        )
        assertEquals(
            SemaphoreGrade.MEDIA,
            engine.gradeAutomatic(1.4, 50.0, 2.0, 50.0, RidePlatform.UBER)
        )
        assertEquals(
            SemaphoreGrade.RUIM,
            engine.gradeAutomatic(1.3, 50.0, 2.0, 50.0, RidePlatform.UBER)
        )
        // Fora de Uber/99, o pior entre R$/km e R$/h manda.
        assertEquals(
            SemaphoreGrade.RUIM,
            engine.gradeAutomatic(2.0, 30.0, 2.0, 50.0, RidePlatform.RAPIDOC)
        )
    }

    @Test
    fun `lucro por referencia nao fura o piso de valor bruto por km`() {
        val config = RideEvaluationConfig(
            evaluationCriterion = EvaluationCriterion.PROFIT_REFERENCE,
            targetProfitMarginPercent = 30.0
        )
        val offer = ParsedRideOffer(
            platform = RidePlatform.UBER,
            fareBrl = 20.0,
            pickupDistanceKm = 0.0,
            tripDistanceKm = 10.0,
            durationMinutes = 20,
            originText = "Centro",
            destinationText = "Nova Brasília"
        )
        val evaluation = RideEvaluationEngine().evaluateOffer(
            offer = offer,
            config = config,
            fuelCostPerKmBrl = 1.0,
            maintenanceCostPerKmBrl = 0.0,
            dailyFixedCostPerRideBrl = 0.0,
            neighborhoodRules = emptyList(),
            referencePerKm = 2.0,
            referencePerHour = 50.0
        )
        // Custo = R$ 10, líquido = R$ 10; mesmo com referência de lucro, os
        // R$ 2,00/km brutos ficam abaixo do piso de R$ 2,20/km.
        assertEquals(SemaphoreGrade.RUIM, evaluation.semaphoreGrade)
    }

    @Test
    fun `silencio de notificacao atravessa a meia noite`() {
        assertTrue(NotificationQuietHours.isQuiet(23, 22, 7))
        assertTrue(NotificationQuietHours.isQuiet(2, 22, 7))
        assertFalse(NotificationQuietHours.isQuiet(7, 22, 7))
        assertFalse(NotificationQuietHours.isQuiet(12, 22, 7))
        assertFalse(NotificationQuietHours.isQuiet(12, 8, 8))
    }

    @Test
    fun `minimo por km usa as faixas novas de valor bruto`() {
        val config = RideEvaluationConfig(
            evaluationCriterion = EvaluationCriterion.MINIMUM_PER_KM
        )
        val engine = RideEvaluationEngine()
        assertEquals(
            SemaphoreGrade.RUIM,
            engine.gradeFor(1.37, 30.0, 20, 40.0, 10.0, config)
        )
        assertEquals(
            SemaphoreGrade.MEDIA,
            engine.gradeFor(2.20, 50.0, 20, 40.0, 10.0, config)
        )
        assertEquals(
            SemaphoreGrade.BOA,
            engine.gradeFor(2.50, 60.0, 20, 40.0, 10.0, config)
        )
        assertEquals(
            SemaphoreGrade.OTIMA,
            engine.gradeFor(3.00, 70.0, 20, 40.0, 10.0, config)
        )
    }

    @Test
    fun `referencia curta e longa aceita valores fixos e interpolacao`() {
        val config = RideEvaluationConfig(
            shortMaxKm = 4.0,
            longMinKm = 10.0,
            shortReferencePerKm = 2.8,
            shortReferencePerHour = 70.0,
            longReferencePerKm = 1.9,
            longReferencePerHour = 45.0
        )
        val short = SmartRideAdvisor.referenceFor(config, baseline = null, totalKm = 3.0)
        assertEquals(2.8, short.first, 0.01)
        assertEquals(70.0, short.second, 0.01)

        val long = SmartRideAdvisor.referenceFor(config, baseline = null, totalKm = 12.0)
        assertEquals(1.9, long.first, 0.01)
        assertEquals(45.0, long.second, 0.01)

        val middle = SmartRideAdvisor.referenceFor(config, baseline = null, totalKm = 7.0)
        assertTrue(middle.first in 1.9..2.8)
        assertTrue(middle.second in 45.0..70.0)
    }

    @Test
    fun `ganho por hora usa o tempo total ja somado pelo parser`() {
        val config = RideEvaluationConfig()
        val ride = RideEntity(
            id = 1L,
            driverId = "driver",
            platform = "UBER",
            grossAmount = 20.0,
            platformFeeAmount = 0.0,
            netPlatformAmount = 20.0,
            distanceKm = 8.0,
            durationMinutes = 20,
            pickupDistanceKm = 2.0,
            timestampMillis = 1L,
            estimatedNetProfitBrl = 14.0,
            destinationRisk = "BOM",
            qualityRating = "OTIMA"
        )
        val metrics = SmartRideAdvisor.metrics(ride, config, baseline = null)
        assertEquals(20, metrics.totalMinutes)
        assertEquals(60.0, metrics.perHour, 0.01)
        assertEquals(2.0, metrics.perKm, 0.01)
    }

    @Test
    fun `registro por licenca carrega os dados exigidos pelo painel`() {
        val request = RegisterRequestDto(
            licenseKey = "RA-EXAMPLE",
            hwid = "a".repeat(64),
            username = "motorista",
            password = "Senha1234",
            fullName = "Motorista RodaNorte",
            email = "motorista@example.com",
            phone = "69999990000"
        )

        assertEquals("Motorista RodaNorte", request.fullName)
        assertEquals("motorista@example.com", request.email)
        assertEquals("69999990000", request.phone)
    }

    @Test
    fun `abastecimento calcula litros pelo total pago e preco unitario`() {
        assertEquals(
            20.0,
            com.example.domain.financial.FuelingMath.amountFromTotalAndUnitPrice(100.0, 5.0)!!,
            0.001
        )
        assertEquals(
            50.0,
            com.example.domain.financial.FuelingMath.amountFromTotalAndUnitPrice(150.0, 3.0)!!,
            0.001
        )
        assertNull(com.example.domain.financial.FuelingMath.amountFromTotalAndUnitPrice(0.0, 5.0))
        assertNull(com.example.domain.financial.FuelingMath.amountFromTotalAndUnitPrice(100.0, 0.0))
        assertNull(com.example.domain.financial.FuelingMath.amountFromTotalAndUnitPrice(Double.NaN, 5.0))
    }

    @Test
    fun `abastecimento em branco usa a quantidade estimada pela referencia`() {
        // Motorista lança só o valor (R$ 150) e deixa os litros em branco:
        // a quantidade sai da referência de R$/L para não perder o gasto.
        assertEquals(
            150.0 / 5.80,
            com.example.domain.financial.FuelingMath.resolveAmount(
                typedAmount = null,
                totalPaidBrl = 150.0,
                referenceUnitPriceBrl = 5.80,
                isElectric = false
            )!!,
            0.001
        )
        // Quantidade digitada sempre vence a estimativa.
        assertEquals(
            30.0,
            com.example.domain.financial.FuelingMath.resolveAmount(
                typedAmount = 30.0,
                totalPaidBrl = 150.0,
                referenceUnitPriceBrl = 5.80,
                isElectric = false
            )!!,
            0.001
        )
        // Recarga elétrica sem kWh não é lançada com número inventado.
        assertNull(
            com.example.domain.financial.FuelingMath.resolveAmount(
                typedAmount = null,
                totalPaidBrl = 150.0,
                referenceUnitPriceBrl = 5.80,
                isElectric = true
            )
        )
        // Sem referência válida também não lança.
        assertNull(
            com.example.domain.financial.FuelingMath.resolveAmount(
                typedAmount = null,
                totalPaidBrl = 150.0,
                referenceUnitPriceBrl = 0.0,
                isElectric = false
            )
        )
    }

    @Test
    fun `trava do robo sobrevive a fotografia e restauracao`() {
        RobotRuntimeController.forceUnlock("limpeza inicial")
        RobotRuntimeController.beginRide(
            platformId = "uber",
            platformName = "Uber",
            fareBrl = 12.0,
            originText = "Origem",
            destinationText = "Destino",
            nowMillis = 1_000L
        )
        val snapshot = RobotRuntimeController.snapshotLock()
        assertNotNull(snapshot)
        assertTrue(RobotRuntimeController.isBlockedByHardLock())

        RobotRuntimeController.forceUnlock("teste")
        assertFalse(RobotRuntimeController.isBlockedByHardLock())

        RobotRuntimeController.restoreLock(snapshot)
        assertTrue(RobotRuntimeController.isBlockedByHardLock())
        assertEquals("uber", snapshot?.platformId)

        RobotRuntimeController.forceUnlock("limpeza final")
    }

    @Test
    fun `license check expoe conflito de aparelho com a conta dona`() {
        val response = LicenseCheckResponseDto(
            valid = true,
            needsRegistration = false,
            deviceConflict = true,
            deviceOwner = LicenseDeviceOwnerDto(
                username = "motorista.a",
                fullName = "Motorista A"
            )
        )

        assertTrue(response.deviceConflict)
        assertFalse(response.needsRegistration)
        assertEquals("motorista.a", response.deviceOwner?.username)
    }

    @Test
    fun `journey state machine blocks finishing directly from paused state`() {
        val sm = JourneyStateMachine()
        val started = sm.startJourney(
            current = null,
            driverId = "drv_1",
            initialOdometerKm = 12000.0,
            dailyFixedCostBrl = 40.0,
            nowMillis = 1_000L
        ) as JourneyTransitionResult.Success

        assertEquals(JourneyStatus.ACTIVE.name, started.journey.status)

        val paused = sm.pauseJourney(started.journey, nowMillis = 2_000L) as JourneyTransitionResult.Success
        assertEquals(JourneyStatus.PAUSED.name, paused.journey.status)

        val invalidFinish = sm.finishJourney(paused.journey, finalOdometerKm = 12050.0, nowMillis = 3_000L)
        assertTrue(invalidFinish is JourneyTransitionResult.InvalidTransition)

        val resumed = sm.resumeJourney(paused.journey, nowMillis = 4_000L) as JourneyTransitionResult.Success
        assertEquals(JourneyStatus.ACTIVE.name, resumed.journey.status)

        val finished = sm.finishJourney(resumed.journey, finalOdometerKm = 12085.5, nowMillis = 5_000L) as JourneyTransitionResult.Success
        assertEquals(JourneyStatus.FINISHED.name, finished.journey.status)
        assertEquals(85.5, finished.journey.distanceKm, 0.001)
    }

    @Test
    fun `financial engine separates gross, net payout without fee duplication, costs, and real profit`() {
        val engine = FinancialEngine()
        val now = 1_763_200_000_000L
        val fuelings = listOf(
            FuelingEntity(
                id = 1,
                driverId = "drv_1",
                liters = 20.0,
                totalPaid = 120.0,
                pricePerLiter = 6.0,
                odometerKm = 10000.0,
                timestampMillis = now - 86_400_000L
            ),
            FuelingEntity(
                id = 2,
                driverId = "drv_1",
                liters = 25.0,
                totalPaid = 150.0,
                pricePerLiter = 6.0,
                odometerKm = 10250.0,
                timestampMillis = now - 3_600_000L
            )
        )
        val vehicle = VehicleProfileEntity(
            driverId = "drv_1",
            tankCapacityLiters = 50.0,
            dailyFixedCostBrl = 20.0,
            maintenanceCostPerKmBrl = 0.10
        )
        val indicators = engine.calculateVehicleIndicators(fuelings, vehicle)
        assertEquals(10.0, indicators.averageConsumptionKmPerL!!, 0.01)
        assertEquals(0.70, indicators.costPerKmBrl!!, 0.001)
        assertEquals(500.0, indicators.estimatedAutonomyKm!!, 0.01)

        val rides = listOf(
            RideEntity(
                id = 1,
                driverId = "drv_1",
                platform = RidePlatform.UBER.name,
                grossAmount = 100.0,
                platformFeeAmount = 20.0,
                netPlatformAmount = 80.0,
                distanceKm = 40.0,
                durationMinutes = 60,
                timestampMillis = now
            )
        )
        val summary = engine.calculateHomeSummary(
            todayRides = rides,
            allJourneys = emptyList(),
            fuelings = fuelings,
            vehicleProfile = vehicle,
            nowMillis = now
        )
        assertEquals(100.0, summary.todayGrossRevenueBrl, 0.01)
        assertEquals(80.0, summary.todayNetRideEarningsBrl, 0.01)
        assertEquals(48.0, summary.coverage.accumulatedCostsBrl, 0.01)
        assertEquals(32.0, summary.coverage.realNetProfitBrl, 0.01)
        assertEquals(0.0, summary.coverage.amountNeededToCoverCostsBrl, 0.01)
    }

    @Test
    fun `home summary prorates the daily fixed cost by the hours actually worked`() {
        val engine = FinancialEngine()
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.DECEMBER)
            set(Calendar.DAY_OF_MONTH, 8)
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 46)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis
        val shiftStart = now - 28 * 60_000L
        val dailyFixed = 26.153846153846153

        val journey = JourneyEntity(
            id = 4,
            driverId = "drv_1",
            status = JourneyStatus.ACTIVE.name,
            startOdometerKm = 1000.0,
            startedAtMillis = shiftStart,
            fixedDailyCostBrl = dailyFixed,
            gpsDistanceKm = 6.63
        )
        val rides = listOf(
            RideEntity(
                id = 232,
                driverId = "drv_1",
                platform = RidePlatform.LAMOVE.name,
                grossAmount = 11.04,
                platformFeeAmount = 0.0,
                netPlatformAmount = 11.04,
                distanceKm = 4.64,
                pickupDistanceKm = 0.0,
                durationMinutes = 12,
                timestampMillis = now - 12 * 60_000L
            ),
            RideEntity(
                id = 237,
                driverId = "drv_1",
                platform = RidePlatform.LAMOVE.name,
                grossAmount = 11.00,
                platformFeeAmount = 0.0,
                netPlatformAmount = 11.00,
                distanceKm = 4.36,
                pickupDistanceKm = 0.0,
                durationMinutes = 10,
                timestampMillis = now - 2 * 60_000L
            )
        )
        val vehicle = VehicleProfileEntity(
            driverId = "drv_1",
            dailyFixedCostBrl = dailyFixed,
            fuelPricePerLiterBrl = 5.8,
            referenceConsumptionKmPerL = 8.5,
            maintenanceCostPerKmBrl = 0.0
        )
        val config = RideEvaluationConfig(
            includeFuelCost = true,
            includeMaintenanceCost = false,
            includeFixedCost = true,
            hoursWorkedPerDay = 8
        )

        val summary = engine.calculateHomeSummary(
            todayRides = rides,
            allJourneys = listOf(journey),
            fuelings = emptyList(),
            vehicleProfile = vehicle,
            nowMillis = now,
            costConfig = config,
            dayStartMillis = shiftStart
        )

        // 28 min de 8 h = 26,1538 * 0,05833 = 1,5256 (e não o dia inteiro).
        val expectedFixed = dailyFixed * (28.0 / 60.0) / 8.0
        val expectedVariable = (4.64 + 4.36) * (5.8 / 8.5)
        assertEquals(expectedFixed, summary.coverage.accumulatedCostsBrl - expectedVariable, 0.01)
        // Líquido positivo no início do turno: o bug era abrir em -R$ 10,25.
        assertEquals(14.37, summary.coverage.realNetProfitBrl, 0.02)
        assertTrue(summary.coverage.realNetProfitBrl > 0.0)
    }

    @Test
    fun `fixed cost is charged once per day and never exceeds the daily value`() {
        val engine = FinancialEngine()
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.DECEMBER)
            set(Calendar.DAY_OF_MONTH, 8)
            set(Calendar.HOUR_OF_DAY, 18)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis
        val journeys = listOf(
            JourneyEntity(
                id = 1,
                driverId = "drv_1",
                status = JourneyStatus.FINISHED.name,
                startOdometerKm = 1000.0,
                endOdometerKm = 1050.0,
                startedAtMillis = now - 10 * 3_600_000L,
                endedAtMillis = now - 5 * 3_600_000L,
                fixedDailyCostBrl = 26.0
            ),
            JourneyEntity(
                id = 2,
                driverId = "drv_1",
                status = JourneyStatus.FINISHED.name,
                startOdometerKm = 1050.0,
                endOdometerKm = 1100.0,
                startedAtMillis = now - 4 * 3_600_000L,
                endedAtMillis = now,
                fixedDailyCostBrl = 26.0
            )
        )
        val rides = listOf(
            RideEntity(
                id = 10,
                driverId = "drv_1",
                platform = RidePlatform.UBER.name,
                grossAmount = 300.0,
                platformFeeAmount = 0.0,
                netPlatformAmount = 300.0,
                distanceKm = 100.0,
                durationMinutes = 180,
                timestampMillis = now - 2 * 3_600_000L
            )
        )
        val vehicle = VehicleProfileEntity(driverId = "drv_1", dailyFixedCostBrl = 26.0)
        val config = RideEvaluationConfig(
            includeFuelCost = false,
            includeMaintenanceCost = false,
            includeFixedCost = true,
            hoursWorkedPerDay = 8
        )

        val metrics = engine.calculatePeriodMetrics(
            label = "Hoje",
            rides = rides,
            journeys = journeys,
            fuelings = emptyList(),
            vehicleProfile = vehicle,
            costConfig = config,
            nowMillis = now
        )

        // 9 h trabalhadas no mesmo dia: cobra o dia uma vez, limitado a R$ 26.
        assertEquals(26.0, metrics.fixedCostsAccumulatedBrl, 0.01)
        assertEquals(274.0, metrics.realNetProfitBrl, 0.01)
    }

    @Test
    fun `financial engine does not invent vehicle metrics when no data exists`() {
        val engine = FinancialEngine()
        val indicators = engine.calculateVehicleIndicators(emptyList(), null)
        assertNull(indicators.averageConsumptionKmPerL)
        assertNull(indicators.costPerKmBrl)
        assertNull(indicators.estimatedAutonomyKm)
    }

    @Test
    fun `auth attempt limiter locks out after max failures`() {
        val limiter = AuthAttemptLimiter(maxAttempts = 3, baseLockoutMillis = 30_000L)
        var state = AttemptLimitState(maxAttempts = 3)
        state = limiter.recordFailure(state, 1_000L)
        assertFalse(state.isLocked(1_000L))
        state = limiter.recordFailure(state, 2_000L)
        assertFalse(state.isLocked(2_000L))
        state = limiter.recordFailure(state, 3_000L)
        assertTrue(state.isLocked(3_000L))
        assertEquals(30L, state.remainingLockoutSeconds(3_000L))
    }

    @Test
    fun `master test credentials validate via sha256 digest`() {
        assertTrue(AuthRepository.isMasterTestIdentifier("master@rodanorte.dev"))
        assertTrue(AuthRepository.isMasterTestIdentifier("master"))
        assertFalse(AuthRepository.isMasterTestIdentifier("motorista@rodanorte.com"))
        assertTrue(AuthRepository.verifyMasterTestPassword("RodaNorte@2026"))
        assertFalse(AuthRepository.verifyMasterTestPassword("senha-errada"))
    }

    @Test
    fun `ride text parser extracts fare, pickup, trip km, duration, platform, and route`() {
        val parser = RideTextAndRouteParser()
        val raw = """
            UberX
            R$ 21,60
            1,2 km até embarque
            4,8 km • 15 min
            Origem: Av. Brasil - Nova Brasília
            Destino: Rua Amazonas - Jardim Presidencial
        """.trimIndent()

        val offer = parser.parseOffer(raw, "com.ubercab.driver")
        assertNotNull(offer)
        assertEquals(RidePlatform.UBER, offer!!.platform)
        assertEquals(21.60, offer.fareBrl, 0.01)
        assertEquals(1.2, offer.pickupDistanceKm, 0.01)
        assertEquals(4.8, offer.tripDistanceKm, 0.01)
        // O card mostra só o tempo da viagem (15 min); o deslocamento de
        // 1,2 km entra estimado (3 min), igual às plataformas que mostram as
        // duas pernas.
        assertEquals(18, offer.durationMinutes)
        assertEquals(3, offer.pickupDurationMinutes)
        assertTrue(offer.etaEstimated)
        assertTrue(offer.originText.contains("Nova Brasília"))
        assertTrue(offer.destinationText.contains("Jardim Presidencial"))
    }

    @Test
    fun `ride evaluation engine detects bad neighborhood accent-insensitively and blocks auto-accept robot`() {
        val parser = RideTextAndRouteParser()
        val engine = RideEvaluationEngine()
        val rules = listOf(
            NeighborhoodRuleEntity(
                id = 1,
                name = "Nova Brasília",
                normalizedName = TextNormalizer.normalize("Nova Brasília"),
                riskLevel = NeighborhoodRisk.BOM.name
            ),
            NeighborhoodRuleEntity(
                id = 2,
                name = "São Pedro",
                normalizedName = TextNormalizer.normalize("São Pedro"),
                riskLevel = NeighborhoodRisk.RUIM.name
            )
        )

        val config = RideEvaluationConfig(
            autoAcceptEnabled = true,
            robots = listOf(
                RobotConfig(
                    id = "robot_short",
                    name = "Robô 1 - Corridas Curtas",
                    enabled = true,
                    minPerKmBrl = 2.0,
                    minPerHourBrl = 45.0,
                    minFareBrl = 10.0,
                    maxPickupKm = 3.0,
                    blockBadNeighborhood = true
                ),
                RobotConfig.longRidesDefault().copy(enabled = false)
            )
        )

        // Great pay per km/hr, but destination is "Sao Pedro" (without accent) -> blocked!
        val badAreaOffer = parser.parseOffer(
            """
            99Pop
            R$ 24,00
            1,0 km
            5,0 km • 12 min
            Origem: Av. 2 de Abril - Nova Brasilia
            Destino: Rua X - Sao Pedro
            """.trimIndent(),
            "com.taxis99.driver"
        )!!

        val badEval = engine.evaluateOffer(
            offer = badAreaOffer,
            config = config,
            fuelCostPerKmBrl = 0.60,
            maintenanceCostPerKmBrl = 0.10,
            dailyFixedCostPerRideBrl = 0.0,
            neighborhoodRules = rules
        )
        assertEquals(NeighborhoodRisk.BOM, badEval.originNeighborhood.risk)
        assertEquals(NeighborhoodRisk.RUIM, badEval.destinationNeighborhood.risk)
        // Bairro RUIM é risco operacional: a nota fica no máximo MÉDIA e o
        // robô continua barrado.
        assertEquals(SemaphoreGrade.MEDIA, badEval.semaphoreGrade)
        assertTrue(badEval.smartAlertMessage?.contains("risco", ignoreCase = true) == true)
        assertFalse(badEval.autoAcceptApproved)

        // Good neighborhood + high R$/km & R$/h -> approved by robot!
        val goodAreaOffer = badAreaOffer.copy(
            originText = "Rua X - Sao Pedro",
            destinationText = "Av. Brasil - Nova Brasília"
        )
        val goodEval = engine.evaluateOffer(
            offer = goodAreaOffer,
            config = config,
            fuelCostPerKmBrl = 0.60,
            maintenanceCostPerKmBrl = 0.10,
            dailyFixedCostPerRideBrl = 0.0,
            neighborhoodRules = rules
        )
        assertEquals(NeighborhoodRisk.BOM, goodEval.destinationNeighborhood.risk)
        assertEquals(SemaphoreGrade.EXTRAORDINARIA, goodEval.semaphoreGrade)
        assertTrue(goodEval.autoAcceptApproved)
    }

    @Test
    fun `journey state machine supports finishing via GPS accumulated distance`() {
        val sm = JourneyStateMachine()
        val started = sm.startJourney(
            current = null,
            driverId = "drv_1",
            initialOdometerKm = 45000.0,
            dailyFixedCostBrl = 35.0,
            nowMillis = 1_000L
        ) as JourneyTransitionResult.Success

        val activeWithGps = started.journey.copy(gpsDistanceKm = 62.4, gpsPointsCount = 38)
        val finished = sm.finishJourneyWithMode(
            current = activeWithGps,
            useGpsDistance = true,
            manualFinalOdometerKm = null,
            nowMillis = 10_000L
        ) as JourneyTransitionResult.Success

        assertEquals(JourneyStatus.FINISHED.name, finished.journey.status)
        assertEquals(JourneyDistanceSource.GPS_AUTOMATICO.name, finished.journey.distanceSource)
        assertEquals(62.4, finished.journey.distanceKm, 0.001)
        assertEquals(45062.4, finished.journey.endOdometerKm!!, 0.001)
    }

    @Test
    fun `monthly goal engine dilutes missed daily target across remaining workdays`() {
        val engine = MonthlyGoalAndProjectionEngine()
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.NOVEMBER)
            set(Calendar.DAY_OF_MONTH, 15)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMillis = cal.timeInMillis
        val twoDaysAgo = nowMillis - (2L * 86_400_000L)

        // Prior days earned only R$ 400 vs expected mid-month pace -> deficit diluted across remaining workdays
        val priorRide = RideEntity(
            id = 1L,
            driverId = "drv_1",
            platform = RidePlatform.UBER.name,
            grossAmount = 400.0,
            platformFeeAmount = 0.0,
            netPlatformAmount = 400.0,
            estimatedNetProfitBrl = 400.0,
            distanceKm = 180.0,
            durationMinutes = 300,
            timestampMillis = twoDaysAgo
        )

        val carryoverConfig = RideEvaluationConfig(
            monthlyGoalBrl = 5200.0,
            plannedWorkDaysPerMonth = 26,
            enableGoalCarryover = true
        )
        val diluted = engine.calculate(
            allRegisteredRides = listOf(priorRide),
            allJourneys = emptyList(),
            config = carryoverConfig,
            useRealMode = true,
            nowMillis = nowMillis
        )
        assertEquals(200.0, diluted.baseDailyGoalBrl, 0.01)
        assertTrue(diluted.carryoverDeltaBrl > 0.0)
        assertTrue(diluted.adjustedDailyGoalTodayBrl > diluted.baseDailyGoalBrl)
        assertTrue(diluted.dailyRedistributionDeltaBrl > 0.0)
        assertTrue(diluted.todayShortfallBrl > 0.0)
        assertTrue(diluted.projectedNextDaysGoalBrl > diluted.baseDailyGoalBrl)
        assertTrue(diluted.projectedMonthEndBrl > 400.0)

        val fixedConfig = carryoverConfig.copy(enableGoalCarryover = false)
        val fixed = engine.calculate(
            allRegisteredRides = listOf(priorRide),
            allJourneys = emptyList(),
            config = fixedConfig,
            useRealMode = true,
            nowMillis = nowMillis
        )
        assertEquals(fixed.baseDailyGoalBrl, fixed.adjustedDailyGoalTodayBrl, 0.01)
        assertEquals(fixed.baseDailyGoalBrl, fixed.projectedNextDaysGoalBrl, 0.01)
    }

    @Test
    fun `monthly goal today restarts when the shift is closed`() {
        val engine = MonthlyGoalAndProjectionEngine()
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.DECEMBER)
            set(Calendar.DAY_OF_MONTH, 5)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMillis = cal.timeInMillis
        val beforeShiftClose = nowMillis - 3_600_000L
        val afterShiftClose = nowMillis - 600_000L
        val config = RideEvaluationConfig(
            monthlyGoalBrl = 5200.0,
            plannedWorkDaysPerMonth = 26,
            enableGoalCarryover = false
        )
        fun ride(id: Long, earned: Double, timestamp: Long) = RideEntity(
            id = id,
            driverId = "drv_1",
            platform = RidePlatform.UBER.name,
            grossAmount = earned,
            platformFeeAmount = 0.0,
            netPlatformAmount = earned,
            estimatedNetProfitBrl = earned,
            distanceKm = 10.0,
            durationMinutes = 30,
            timestampMillis = timestamp
        )
        val rides = listOf(
            ride(1L, 100.0, beforeShiftClose),
            ride(2L, 25.0, afterShiftClose)
        )

        val fullDay = engine.calculate(
            allRegisteredRides = rides,
            allJourneys = emptyList(),
            config = config,
            useRealMode = true,
            nowMillis = nowMillis
        )
        assertEquals(125.0, fullDay.todayEarnedBrl, 0.01)

        val newShift = engine.calculate(
            allRegisteredRides = rides,
            allJourneys = emptyList(),
            config = config,
            useRealMode = true,
            nowMillis = nowMillis,
            dayStartMillis = afterShiftClose - 60_000L
        )
        assertEquals(25.0, newShift.todayEarnedBrl, 0.01)
    }

    @Test
    fun `financial engine computes EV km per kWh battery autonomy and full cost per km`() {
        val engine = FinancialEngine()
        val now = 1_763_200_000_000L
        val evCharges = listOf(
            FuelingEntity(
                id = 1L,
                driverId = "drv_ev",
                liters = 30.0,
                totalPaid = 30.0,
                pricePerLiter = 1.00,
                odometerKm = 10000.0,
                fuelType = "Recarga EV (DC/AC)",
                timestampMillis = now - 86_400_000L,
                isElectricCharge = true
            ),
            FuelingEntity(
                id = 2L,
                driverId = "drv_ev",
                liters = 40.0,
                totalPaid = 40.0,
                pricePerLiter = 1.00,
                odometerKm = 10280.0,
                fuelType = "Recarga EV (DC/AC)",
                timestampMillis = now - 3_600_000L,
                isElectricCharge = true
            )
        )
        val evProfile = VehicleProfileEntity(
            driverId = "drv_ev",
            propulsionType = VehiclePropulsionType.ELECTRIC.name,
            batteryCapacityKwh = 60.0,
            referenceEfficiencyKmPerKwh = 6.5,
            maintenanceCostPerKmBrl = 0.06,
            tireCostPerKmBrl = 0.05,
            depreciationPerKmBrl = 0.12
        )

        val indicators = engine.calculateVehicleIndicators(evCharges, evProfile)
        assertEquals(VehiclePropulsionType.ELECTRIC, indicators.propulsionType)
        assertEquals("kWh", indicators.energyUnitLabel)
        assertEquals("km/kWh", indicators.efficiencyUnitLabel)
        // 280 km / 40 kWh = 7.0 km/kWh
        assertEquals(7.0, indicators.averageConsumptionKmPerL!!, 0.01)
        // 7.0 km/kWh * 60 kWh = 420 km
        assertEquals(420.0, indicators.estimatedAutonomyKm!!, 0.01)
        // Energy: 1.00 / 7.0 = 0.142857; + 0.06 + 0.05 + 0.12 = 0.372857
        assertEquals(0.3728, indicators.costPerKmBrl!!, 0.002)
    }

    @Test
    fun `maintenance engine evaluates live GPS odometer against intervals as EM_DIA ATENCAO and VENCIDA`() {
        val engine = MaintenanceEngine()
        val vehicle = VehicleProfileEntity(
            driverId = "drv_1",
            currentOdometerKm = 50_000.0
        )
        val items = listOf(
            MaintenanceItemEntity(
                id = 1L,
                driverId = "drv_1",
                title = "Óleo do Motor",
                category = MaintenanceCategory.MOTOR.name,
                intervalKm = 10_000.0,
                lastServiceOdometerKm = 39_500.0 // 10.500 rodados -> VENCIDA
            ),
            MaintenanceItemEntity(
                id = 2L,
                driverId = "drv_1",
                title = "Rodízio de Pneus",
                category = MaintenanceCategory.PNEUS.name,
                intervalKm = 10_000.0,
                lastServiceOdometerKm = 40_400.0 // 9.600 rodados (faltam 400 km) -> ATENCAO
            ),
            MaintenanceItemEntity(
                id = 3L,
                driverId = "drv_1",
                title = "Pastilhas de Freio",
                category = MaintenanceCategory.FREIOS.name,
                intervalKm = 20_000.0,
                lastServiceOdometerKm = 45_000.0 // 5.000 rodados -> EM_DIA
            )
        )
        val logs = listOf(
            MaintenanceLogEntity(
                id = 1L,
                driverId = "drv_1",
                maintenanceItemId = 1L,
                title = "Óleo do Motor",
                category = MaintenanceCategory.MOTOR.name,
                odometerKm = 39_500.0,
                costBrl = 420.0,
                timestampMillis = 1_760_000_000_000L
            )
        )

        val summary = engine.evaluate(items, logs, vehicle, emptyList())
        assertEquals(50_000.0, summary.liveVehicleOdometerKm, 0.01)
        assertEquals(1, summary.overdueCount)
        assertEquals(1, summary.warningCount)
        assertEquals(MaintenanceAlertStatus.VENCIDA, summary.evaluatedItems[0].status)
        assertEquals(MaintenanceAlertStatus.ATENCAO, summary.evaluatedItems[1].status)
        assertEquals(MaintenanceAlertStatus.EM_DIA, summary.evaluatedItems[2].status)
        assertEquals(0.04, summary.measuredMaintenanceCostPerKmBrl!!, 0.001)
    }

    @Test
    fun `performance calendar engine classifies month days into GOAL_MET PARTIAL NEGATIVE and NONE`() {
        val calendarEngine = PerformanceCalendarEngine()

        fun dayMillis(day: Int): Long = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.NOVEMBER)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 14)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val vehicle = VehicleProfileEntity(
            driverId = "drv_1",
            dailyFixedCostBrl = 20.0,
            maintenanceCostPerKmBrl = 0.50
        )
        val config = RideEvaluationConfig(
            dailyGoalBrl = 200.0,
            monthlyGoalBrl = 5200.0,
            plannedWorkDaysPerMonth = 26, // 200/dia
            includeFixedCost = true
        )

        // Day 5: net 280 - (40 km * 0.50 + 20 fixed = 40) = 240 -> GOAL_MET
        // Day 6: net 150 - (40 km * 0.50 + 20 fixed = 40) = 110 -> PARTIAL
        // Day 7: net 15 - (30 km * 0.50 + 20 fixed = 35) = -20 -> NEGATIVE
        val rides = listOf(
            RideEntity(
                id = 1L,
                driverId = "drv_1",
                platform = RidePlatform.UBER.name,
                grossAmount = 280.0,
                platformFeeAmount = 0.0,
                netPlatformAmount = 280.0,
                distanceKm = 40.0,
                durationMinutes = 180,
                timestampMillis = dayMillis(5)
            ),
            RideEntity(
                id = 2L,
                driverId = "drv_1",
                platform = RidePlatform.NINE_NINE.name,
                grossAmount = 150.0,
                platformFeeAmount = 0.0,
                netPlatformAmount = 150.0,
                distanceKm = 40.0,
                durationMinutes = 120,
                timestampMillis = dayMillis(6)
            ),
            RideEntity(
                id = 3L,
                driverId = "drv_1",
                platform = RidePlatform.INDRIVE.name,
                grossAmount = 15.0,
                platformFeeAmount = 0.0,
                netPlatformAmount = 15.0,
                distanceKm = 30.0,
                durationMinutes = 40,
                timestampMillis = dayMillis(7)
            )
        )

        val report = calendarEngine.buildMonthReport(
            monthOffsetFromCurrent = 0,
            allRegisteredRides = rides,
            allJourneys = emptyList(),
            fuelings = emptyList(),
            vehicleProfile = vehicle,
            config = config,
            useRealMode = true,
            nowMillis = dayMillis(15)
        )

        assertEquals(30, report.days.size)
        assertEquals(3, report.workedDaysCount)
        assertEquals(1, report.goalMetDaysCount)
        assertEquals(5, report.bestDayOfMonth)
        assertEquals(240.0, report.bestDayValueBrl, 0.01)
        assertEquals(330.0, report.totalMonthSelectedBrl, 0.01)

        assertEquals(CalendarDayStatus.GOAL_MET, report.days[4].status)
        assertEquals(CalendarDayStatus.PARTIAL, report.days[5].status)
        assertEquals(CalendarDayStatus.NEGATIVE, report.days[6].status)
        assertEquals(CalendarDayStatus.NONE, report.days[0].status)
        assertEquals(1, report.days[4].platformBreakdowns.size)
    }

    @Test
    fun `calendar day exposes journeys so the km can be corrected and clamps absurd distance`() {
        val calendarEngine = PerformanceCalendarEngine()

        fun dayMillis(day: Int): Long = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.NOVEMBER)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 14)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val journey = JourneyEntity(
            id = 10L,
            driverId = "drv_1",
            status = JourneyStatus.FINISHED.name,
            startOdometerKm = 0.0,
            endOdometerKm = 193166.0,
            startedAtMillis = dayMillis(5),
            endedAtMillis = dayMillis(5) + 3_600_000L,
            distanceKm = 193166.0,
            gpsDistanceKm = 0.0
        )

        val report = calendarEngine.buildMonthReport(
            monthOffsetFromCurrent = 0,
            allRegisteredRides = emptyList(),
            allJourneys = listOf(journey),
            fuelings = emptyList(),
            vehicleProfile = null,
            config = RideEvaluationConfig(),
            useRealMode = true,
            nowMillis = dayMillis(15)
        )

        assertEquals(1, report.days[4].journeys.size)
        assertEquals(10L, report.days[4].journeys.first().id)
        assertEquals(
            OdometerInput.MAX_PLAUSIBLE_SHIFT_DISTANCE_KM,
            report.days[4].distanceKm,
            0.01
        )
    }

    @Test
    fun `ride evaluation computes rentabilityScore returnPotential and smartAlertMessage`() {
        val engine = RideEvaluationEngine()
        val rules = listOf(
            NeighborhoodRuleEntity(
                name = "Nova Brasília",
                normalizedName = TextNormalizer.normalize("Nova Brasília"),
                riskLevel = NeighborhoodRisk.BOM.name
            ),
            NeighborhoodRuleEntity(
                name = "São Pedro",
                normalizedName = TextNormalizer.normalize("São Pedro"),
                riskLevel = NeighborhoodRisk.RUIM.name
            )
        )
        val config = RideEvaluationConfig(
            autoAcceptEnabled = true,
            robots = listOf(
                RobotConfig(
                    id = "robot_short",
                    name = "Robô 1",
                    enabled = true,
                    blockBadNeighborhood = true
                ),
                RobotConfig.longRidesDefault().copy(enabled = false)
            )
        )

        val greatOffer = com.example.domain.rides.ParsedRideOffer(
            platform = RidePlatform.UBER,
            fareBrl = 20.80,
            pickupDistanceKm = 0.9,
            tripDistanceKm = 5.3,
            durationMinutes = 14,
            originText = "Av. Brasil • Centro",
            destinationText = "Rua Paraná, 100 - Nova Brasília, Ji-Paraná"
        )
        val greatResult = engine.evaluateOffer(
            offer = greatOffer,
            config = config,
            fuelCostPerKmBrl = 0.55,
            maintenanceCostPerKmBrl = 0.10,
            dailyFixedCostPerRideBrl = 0.0,
            neighborhoodRules = rules
        )
        assertTrue(greatResult.rentabilityScore >= 75)
        assertEquals("Alto", greatResult.returnPotentialLabel)
        assertEquals("Zona favorável • Retorno alto", greatResult.smartAlertMessage)

        val riskyOffer = com.example.domain.rides.ParsedRideOffer(
            platform = RidePlatform.NINE_NINE,
            fareBrl = 9.45,
            pickupDistanceKm = 1.2,
            tripDistanceKm = 7.8,
            durationMinutes = 22,
            originText = "Centro",
            destinationText = "São Pedro"
        )
        val riskyResult = engine.evaluateOffer(
            offer = riskyOffer,
            config = config,
            fuelCostPerKmBrl = 0.55,
            maintenanceCostPerKmBrl = 0.10,
            dailyFixedCostPerRideBrl = 0.0,
            neighborhoodRules = rules
        )
        assertTrue(riskyResult.rentabilityScore < 50)
        assertEquals("Baixo", riskyResult.returnPotentialLabel)
        assertTrue(riskyResult.smartAlertMessage?.contains("risco", ignoreCase = true) == true)
    }

    @Test
    fun `https client factory detects local tunnel hosts parses json or html errors and blocks http`() {
        val factory = HttpsClientFactory { null }

        assertTrue(factory.isTunnelHost("abc123.trycloudflare.com"))
        assertTrue(factory.isTunnelHost("rodanorte.ngrok-free.app"))
        assertTrue(factory.isTunnelHost("teste.loca.lt"))
        assertTrue(factory.isTunnelHost("abc-3333.brs.devtunnels.ms"))
        assertFalse(factory.isTunnelHost("api.rodanorte.com.br"))

        assertEquals(
            "Sessão expirada",
            factory.parseErrorMessage("""{"code":"AUTH_401","message":"Sessão expirada"}""")
        )
        assertTrue(
            factory.parseErrorMessage("<!DOCTYPE html><html><body>Tunnel Offline</body></html>")
                ?.contains("HTML") == true
        )

        var rejectedHttp = false
        try {
            factory.createService("http://localhost:3333/")
        } catch (_: IllegalArgumentException) {
            rejectedHttp = true
        }
        assertTrue(rejectedHttp)
    }

    @Test
    fun `free route calculator parses nominatim photon osrm and normalizes city bias`() {
        val service = FreeRouteCalculatorService()

        assertEquals(
            "Av. Brasil, Nova Brasília, Ji-Paraná, RO, Brasil",
            service.normalizeAddressQuery("Av. Brasil, Nova Brasília", "Ji-Paraná - RO")
        )
        assertEquals(
            "Av. Paulista, 1000, São Paulo, SP",
            service.normalizeAddressQuery("Av. Paulista, 1000, São Paulo, SP", "Ji-Paraná - RO")
        )

        val nominatimJson = """
            [{"lat":"-10.8853","lon":"-61.9517","display_name":"Avenida Brasil, Nova Brasília, Ji-Paraná, Rondônia, Brasil"}]
        """.trimIndent()
        val geoA = service.parseNominatimResponse(nominatimJson)
        assertNotNull(geoA)
        assertEquals(-10.8853, geoA!!.latitude, 0.0001)
        assertEquals(-61.9517, geoA.longitude, 0.0001)
        assertEquals("Avenida Brasil, Nova Brasília, Ji-Paraná", geoA.resolvedLabel)

        val photonJson = """
            {"features":[{"geometry":{"coordinates":[-61.9381,-10.8772]},"properties":{"street":"Avenida Marechal Rondon","district":"Centro","city":"Ji-Paraná"}}]}
        """.trimIndent()
        val geoB = service.parsePhotonResponse(photonJson)
        assertNotNull(geoB)
        assertEquals(-10.8772, geoB!!.latitude, 0.0001)
        assertTrue(geoB.resolvedLabel.contains("Centro"))

        val osrmJson = """
            {"code":"Ok","routes":[{"distance":6420.5,"duration":785.0}]}
        """.trimIndent()
        val osrmResult = service.parseOsrmRouteResponse(osrmJson)
        assertNotNull(osrmResult)
        assertEquals(6.42, osrmResult!!.first, 0.01)
        assertEquals(14, osrmResult.second)

        val fallback = service.estimateUrbanHaversineRoute(
            GeoPoint(-10.8853, -61.9517, "A"),
            GeoPoint(-10.8772, -61.9381, "B")
        )
        assertTrue(fallback.first > 1.5)
        assertTrue(fallback.second >= 3)
    }

    @Test
    fun `free route calculator reverse geocodes Ji-Parana RO and creates regional viewbox`() {
        val service = FreeRouteCalculatorService()
        val reverseJson = """
            {
              "lat": "-10.8853",
              "lon": "-61.9517",
              "display_name": "Avenida Brasil, Nova Brasília, Ji-Paraná, Rondônia, Brasil",
              "address": {
                "road": "Avenida Brasil",
                "house_number": "1240",
                "suburb": "Nova Brasília",
                "city": "Ji-Paraná",
                "state": "Rondônia",
                "ISO3166-2-lvl4": "BR-RO"
              }
            }
        """.trimIndent()

        val detected = service.parseNominatimReverseResponse(reverseJson, -10.8853, -61.9517)
        assertNotNull(detected)
        assertEquals("Ji-Paraná", detected!!.city)
        assertEquals("RO", detected.stateCode)
        assertEquals("Ji-Paraná - RO", detected.cityStateLabel)
        assertEquals("Avenida Brasil, 1240, Nova Brasília", detected.bestOriginInput)

        val viewbox = service.buildRegionalViewbox(-10.8853, -61.9517, deltaDeg = 0.42)
        val parts = viewbox.split(",")
        assertEquals(4, parts.size)
        assertEquals(-62.3717, parts[0].toDouble(), 0.001)
        assertEquals(-10.4653, parts[1].toDouble(), 0.001)
        assertEquals(-61.5317, parts[2].toDouble(), 0.001)
        assertEquals(-11.3053, parts[3].toDouble(), 0.001)
    }

    @Test
    fun `weather and events service parses Open-Meteo rain surge window and local show RSS feed`() {
        val service = WeatherAndEventsService()
        val openMeteoJson = """
            {
              "current": {
                "time": "2026-11-18T14:00",
                "temperature_2m": 31.4,
                "apparent_temperature": 34.0,
                "relative_humidity_2m": 68,
                "precipitation": 0.0,
                "rain": 0.0,
                "weather_code": 2,
                "wind_speed_10m": 11.2
              },
              "hourly": {
                "time": ["2026-11-18T14:00", "2026-11-18T15:00", "2026-11-18T16:00", "2026-11-18T17:00"],
                "temperature_2m": [31.4, 30.8, 28.5, 26.2],
                "precipitation_probability": [15, 25, 80, 90],
                "precipitation": [0.0, 0.0, 3.4, 6.2],
                "weather_code": [2, 3, 63, 95]
              },
              "daily": {
                "time": ["2026-11-18", "2026-11-19"],
                "weather_code": [95, 2],
                "temperature_2m_max": [32.0, 33.1],
                "temperature_2m_min": [22.5, 23.0],
                "precipitation_probability_max": [90, 20],
                "precipitation_sum": [12.4, 0.0]
              }
            }
        """.trimIndent()

        val report = service.parseOpenMeteoResponse(openMeteoJson, "Ji-Paraná - RO", -10.8853, -61.9517)
        assertNotNull(report)
        assertEquals(WeatherConditionType.PARTLY_CLOUDY, report!!.currentCondition)
        assertTrue(report.rainDemandInsight.hasUpcomingRain)
        assertEquals("16:00", report.rainDemandInsight.nextRainHourLabel)
        assertEquals(DemandImpactLevel.ALTA, report.rainDemandInsight.impactLevel)
        assertEquals(2, report.dailyForecast.size)
        assertEquals("Hoje", report.dailyForecast[0].dayLabel)

        val rssXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0">
              <channel>
                <item>
                  <title>Show sertanejo gratuito na Praça da Bíblia em Ji-Paraná começa às 20h - Portal RO</title>
                  <link>https://example.org/show-praca</link>
                  <pubDate>Wed, 18 Nov 2026 12:30:00 GMT</pubDate>
                  <source>Portal RO</source>
                  <description>Programação cultural com expectativa de grande público a partir das 20h.</description>
                </item>
                <item>
                  <title>Feira de Agronegócio no Parque de Exposições abre neste sábado</title>
                  <link>https://example.org/feira-expo</link>
                  <pubDate>Wed, 18 Nov 2026 10:00:00 GMT</pubDate>
                  <description>Exposição regional movimenta a cidade.</description>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val events = service.parseRssFeedXml(rssXml)
        assertEquals(2, events.size)
        assertEquals("Show / Música", events[0].category)
        assertEquals("Horário citado: 20h", events[0].detectedTimeHint)
        assertEquals(DemandImpactLevel.ALTA, events[0].demandImpact)
        assertEquals("Feira / Expo", events[1].category)
        assertEquals("Agenda: Neste sábado", events[1].detectedTimeHint)
    }

    @Test
    fun `driver heatmap analytics engine computes matrix best and worst neighborhoods hours and complex stats`() {
        val engine = DriverHeatmapAnalyticsEngine()
        fun makeTs(dayOfMonth: Int, hour: Int): Long = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.NOVEMBER)
            set(Calendar.DAY_OF_MONTH, dayOfMonth)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 15)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val now = makeTs(18, 12)
        val rules = listOf(
            NeighborhoodRuleEntity(
                name = "Nova Brasília",
                normalizedName = TextNormalizer.normalize("Nova Brasília"),
                riskLevel = NeighborhoodRisk.BOM.name
            ),
            NeighborhoodRuleEntity(
                name = "São Pedro",
                normalizedName = TextNormalizer.normalize("São Pedro"),
                riskLevel = NeighborhoodRisk.RUIM.name
            )
        )

        val rides = listOf(
            // Corridas excelentes à noite em Nova Brasília (Uber)
            RideEntity(
                id = 1L, driverId = "drv_1", platform = RidePlatform.UBER.name,
                grossAmount = 32.0, platformFeeAmount = 0.0, netPlatformAmount = 32.0,
                estimatedNetProfitBrl = 28.0, distanceKm = 7.0, durationMinutes = 15,
                destinationNeighborhood = "Nova Brasília", rideState = RideRecordState.REGISTRADA.name,
                timestampMillis = makeTs(16, 21)
            ),
            RideEntity(
                id = 2L, driverId = "drv_1", platform = RidePlatform.UBER.name,
                grossAmount = 30.0, platformFeeAmount = 0.0, netPlatformAmount = 30.0,
                estimatedNetProfitBrl = 26.0, distanceKm = 6.5, durationMinutes = 14,
                destinationNeighborhood = "Nova Brasília", rideState = RideRecordState.REGISTRADA.name,
                timestampMillis = makeTs(17, 22)
            ),
            // Corrida fraca de madrugada em São Pedro (99)
            RideEntity(
                id = 3L, driverId = "drv_1", platform = RidePlatform.NINE_NINE.name,
                grossAmount = 10.0, platformFeeAmount = 0.0, netPlatformAmount = 10.0,
                estimatedNetProfitBrl = 5.0, distanceKm = 10.0, durationMinutes = 30,
                destinationNeighborhood = "São Pedro", rideState = RideRecordState.REGISTRADA.name,
                timestampMillis = makeTs(15, 2)
            ),
            // 1 oferta tocada recusada para cálculo de taxa de aceitação (3 / 4 = 75%)
            RideEntity(
                id = 4L, driverId = "drv_1", platform = RidePlatform.INDRIVE.name,
                grossAmount = 8.0, platformFeeAmount = 0.0, netPlatformAmount = 8.0,
                estimatedNetProfitBrl = 3.0, distanceKm = 9.0, durationMinutes = 25,
                destinationNeighborhood = "São Pedro", rideState = RideRecordState.TOCADA.name,
                timestampMillis = makeTs(17, 10)
            )
        )

        val report = engine.calculate(
            allRides = rides,
            neighborhoodRules = rules,
            period = HeatmapPeriodFilter.MES,
            metricMode = HeatmapMetricMode.PER_KM,
            nowMillis = now
        )

        assertEquals(7, report.matrix.size)
        assertEquals(6, report.matrix[0].size)
        assertEquals(3, report.complexStats.analyzedRidesCount)
        assertEquals(1, report.complexStats.touchedOffersCount)
        assertEquals(75.0, report.complexStats.acceptanceRatePct!!, 0.01)
        assertEquals("Nova Brasília", report.bestNeighborhoods.first().name)
        assertEquals("São Pedro", report.worstNeighborhoods.first().name)
        assertEquals("20h–00h (Noite)", report.bestTimeSlots.first().slotLabel)
        assertEquals("00h–04h (Madrugada)", report.worstTimeSlots.first().slotLabel)
        assertEquals("Uber", report.complexStats.bestPlatformLabel)
    }

    @Test
    fun `gemini ai service filters useful driver events and parses cross-analysis report json`() {
        val ai = RodaNorteGeminiAiService()
        val rawEvents = listOf(
            LocalEventNewsItem(
                id = "ev_show",
                title = "Show gratuito na Praça da Bíblia em Ji-Paraná hoje às 20h",
                source = "Portal RO",
                publishedLabel = "Hoje",
                url = "https://example.org/show",
                category = "Show / Música",
                detectedTimeHint = "20h",
                demandImpact = DemandImpactLevel.ALTA
            ),
            LocalEventNewsItem(
                id = "ev_noise",
                title = "Sessão ordinária discute pauta burocrática na câmara",
                source = "Jornal Local",
                publishedLabel = "Hoje",
                url = "https://example.org/noise",
                category = "Notícia",
                detectedTimeHint = null,
                demandImpact = DemandImpactLevel.NORMAL
            )
        )

        val prompt = ai.buildEventsFilterPrompt("Ji-Paraná - RO", "18:30", rawEvents)
        assertTrue(prompt.contains("Ji-Paraná - RO"))
        assertTrue(prompt.contains("ev_show"))
        assertTrue(prompt.contains("ev_noise"))

        val filterJson = """
            {
              "summaryHeadline": "Pico noturno na Praça da Bíblia a partir das 20h.",
              "usefulEvents": [
                {
                  "eventId": "ev_show",
                  "driverActionTip": "Posicione-se na Av. Brasil 20 min antes da saída do show.",
                  "recommendedHour": "19:30 - 23:00",
                  "impactLevel": "ALTA"
                }
              ]
            }
        """.trimIndent()

        val filtered = ai.parseEventFilterJson(filterJson, rawEvents)
        assertEquals(2, filtered.totalRawCount)
        assertEquals(1, filtered.removedCount)
        assertEquals(1, filtered.filteredEvents.size)
        assertEquals("ev_show", filtered.filteredEvents.first().id)
        assertTrue(filtered.filteredEvents.first().aiVerifiedUseful)
        assertTrue(filtered.filteredEvents.first().aiDriverTip!!.contains("Av. Brasil"))
        assertEquals("Janela IA: 19:30 - 23:00", filtered.filteredEvents.first().detectedTimeHint)

        val analyticsJson = """
            {
              "efficiencyScore": 84,
              "executiveSummary": "Boa margem líquida à noite, mas km vazio no início da manhã reduz seu retorno.",
              "strongestComboLabel": "Uber • Nova Brasília • 20h-00h",
              "leakageAlert": "Reduza deslocamentos vazios acima de 3 km.",
              "recommendations": [
                {
                  "category": "Bairro",
                  "title": "Priorize Nova Brasília após 19h",
                  "detail": "Retorno médio 28% superior à média da cidade.",
                  "expectedImpactLabel": "+R$ 0,45/km"
                }
              ]
            }
        """.trimIndent()
        val analysis = ai.parseDriverAnalysisJson(analyticsJson)
        assertEquals(84, analysis.efficiencyScore)
        assertEquals("Uber • Nova Brasília • 20h-00h", analysis.strongestComboLabel)
        assertEquals(1, analysis.recommendations.size)
        assertEquals("Bairro", analysis.recommendations.first().category)
    }

    @Test
    fun `driver thermometer computes negative zone when day is open with zero rides and positive when profitable`() {
        val indicators = com.example.domain.financial.VehicleIndicators(
            averageConsumptionKmPerL = 10.0,
            estimatedAutonomyKm = 500.0,
            costPerKmBrl = 0.72,
            latestFuelPricePerL = 6.20,
            dataOriginLabel = "Real"
        )
        val openZeroRidesMetrics = com.example.domain.financial.PeriodMetricsSummary(
            label = "Hoje",
            grossRevenueBrl = 0.0,
            netRideEarningsBrl = 0.0,
            estimatedCostsBrl = 45.0,
            realNetProfitBrl = -45.0,
            ridesCount = 0,
            totalDistanceKm = 0.0,
            totalMinutes = 0,
            earningsPerKmBrl = null,
            earningsPerHourBrl = null,
            profitMarginPercent = 0.0,
            averageConsumptionKmPerL = 10.0,
            emptyKm = 0.0,
            fixedCostsAccumulatedBrl = 45.0
        )

        val (negPerKm, negBalance) = computeEffectiveDayPerKmWithNegativeZone(
            metrics = openZeroRidesMetrics,
            vehicleIndicators = indicators,
            hasOpenJourney = true,
            isRealMode = true
        )
        assertTrue("Expected negative R$/km when day is open with 0 rides, got $negPerKm", negPerKm < 0.0)
        assertEquals(-45.0, negBalance, 0.01)

        val profitableMetrics = openZeroRidesMetrics.copy(
            grossRevenueBrl = 160.0,
            netRideEarningsBrl = 140.0,
            estimatedCostsBrl = 40.0,
            realNetProfitBrl = 100.0,
            ridesCount = 6,
            totalDistanceKm = 50.0,
            totalMinutes = 120,
            earningsPerKmBrl = 2.80
        )
        val (posPerKm, posBalance) = computeEffectiveDayPerKmWithNegativeZone(
            metrics = profitableMetrics,
            vehicleIndicators = indicators,
            hasOpenJourney = true,
            isRealMode = true
        )
        assertEquals(2.0, posPerKm, 0.01)
        assertEquals(100.0, posBalance, 0.01)
    }

    @Test
    fun `weather hourly timeline aligns sequentially starting from current device hour`() {
        val slots = listOf(
            HourlyWeatherSlot("2026-11-18T11:00", "11:00", 29.0, 10, 0.0, 1, WeatherConditionType.CLEAR, false),
            HourlyWeatherSlot("2026-11-18T12:00", "12:00", 30.5, 15, 0.0, 2, WeatherConditionType.PARTLY_CLOUDY, false),
            HourlyWeatherSlot("2026-11-18T13:00", "13:00", 31.2, 20, 0.0, 2, WeatherConditionType.PARTLY_CLOUDY, false),
            HourlyWeatherSlot("2026-11-18T14:00", "14:00", 28.0, 75, 3.2, 63, WeatherConditionType.RAIN, true)
        )
        val ordered = alignSlotsFromCurrentHour(slots, currentHourOfDay = 13)
        assertEquals(2, ordered.size)
        assertEquals("13:00", ordered[0].hourLabel)
        assertEquals("14:00", ordered[1].hourLabel)
    }

    @Test
    fun `financial engine deducts daily extra expenses from real net profit in home and period summaries`() {
        val engine = FinancialEngine()
        val now = 1_763_200_000_000L
        val rides = listOf(
            RideEntity(
                id = 1L,
                driverId = "drv_1",
                platform = RidePlatform.UBER.name,
                grossAmount = 120.0,
                platformFeeAmount = 0.0,
                netPlatformAmount = 120.0,
                distanceKm = 40.0,
                durationMinutes = 90,
                estimatedCostBrl = 20.0,
                estimatedNetProfitBrl = 100.0,
                timestampMillis = now
            )
        )
        val expenses = listOf(
            com.example.data.local.ExpenseEntity(
                id = 1L,
                driverId = "drv_1",
                category = com.example.data.local.ExpenseCategory.CAFE_LANCHE.name,
                description = "Café e salgado",
                amountBrl = 18.50,
                timestampMillis = now
            ),
            com.example.data.local.ExpenseEntity(
                id = 2L,
                driverId = "drv_1",
                category = com.example.data.local.ExpenseCategory.PNEUS.name,
                description = "Remendo pneu",
                amountBrl = 35.00,
                timestampMillis = now
            )
        )
        val vehicle = VehicleProfileEntity(
            driverId = "drv_1",
            dailyFixedCostBrl = 0.0,
            maintenanceCostPerKmBrl = 0.50
        )

        val home = engine.calculateHomeSummary(
            todayRides = rides,
            allJourneys = emptyList(),
            fuelings = emptyList(),
            vehicleProfile = vehicle,
            nowMillis = now,
            todayExpenses = expenses
        )
        assertEquals(53.50, home.todayExpensesBrl, 0.01)
        // 120.0 net - (40 km * 0.50 = 20.0) - 53.50 expenses = 46.50
        assertEquals(46.50, home.coverage.realNetProfitBrl, 0.01)

        val period = engine.calculatePeriodMetrics(
            label = "Hoje",
            rides = rides,
            journeys = emptyList(),
            fuelings = emptyList(),
            vehicleProfile = vehicle,
            nowMillis = now,
            expenses = expenses
        )
        assertEquals(53.50, period.extraExpensesBrl, 0.01)
        assertEquals(73.50, period.estimatedCostsBrl, 0.01)
        assertEquals(46.50, period.realNetProfitBrl, 0.01)
    }

    @Test
    fun `live gps tracker filters jitter teleports and poor accuracy while accepting real movement`() {
        // First fix: anchor only -> persist = true, delta = 0.0
        val first = com.example.core.location.LiveJourneyGpsTracker.evaluateGpsStepDeltaKm(
            prevLat = null, prevLon = null, newLat = -10.8853, newLon = -61.9517, accuracyMeters = 12f
        )
        assertTrue(first.shouldPersistPoint)
        assertEquals(0.0, first.deltaKm, 0.0001)

        // Poor accuracy (> 85m): rejected
        val poorAcc = com.example.core.location.LiveJourneyGpsTracker.evaluateGpsStepDeltaKm(
            prevLat = -10.8853, prevLon = -61.9517, newLat = -10.8863, newLon = -61.9517, accuracyMeters = 120f
        )
        assertFalse(poorAcc.shouldPersistPoint)
        assertEquals(0.0, poorAcc.deltaKm, 0.0001)

        // Tiny GPS jitter (< 8m): rejected
        val jitter = com.example.core.location.LiveJourneyGpsTracker.evaluateGpsStepDeltaKm(
            prevLat = -10.8853, prevLon = -61.9517, newLat = -10.88532, newLon = -61.9517, accuracyMeters = 10f
        )
        assertFalse(jitter.shouldPersistPoint)
        assertEquals(0.0, jitter.deltaKm, 0.0001)

        // Valid real street movement (~50 m in 4 s)
        val validMove = com.example.core.location.LiveJourneyGpsTracker.evaluateGpsStepDeltaKm(
            prevLat = -10.8853, prevLon = -61.9517, newLat = -10.88485, newLon = -61.9517, accuracyMeters = 15f
        )
        assertTrue(validMove.shouldPersistPoint)
        assertTrue("Expected ~50 m movement, got ${validMove.deltaKm}", validMove.deltaKm in 0.04..0.06)

        // Implausible GPS teleport (> 2 km in one 4 s tick): rejected, but the
        // new point must become the anchor so the next fixes can count again.
        val teleport = com.example.core.location.LiveJourneyGpsTracker.evaluateGpsStepDeltaKm(
            prevLat = -10.8853, prevLon = -61.9517, newLat = -10.8000, newLon = -61.9517, accuracyMeters = 15f
        )
        assertFalse(teleport.shouldPersistPoint)
        assertEquals(0.0, teleport.deltaKm, 0.0001)
        assertTrue("Teleport must re-anchor to avoid freezing the km", teleport.reanchor)

        // Noise and poor accuracy keep the anchor (accumulate small moves).
        assertFalse(poorAcc.reanchor)
        assertFalse(validMove.reanchor)
        assertFalse(jitter.reanchor)

        // After re-anchoring on the teleport point, real movement counts again.
        val afterReanchor = com.example.core.location.LiveJourneyGpsTracker.evaluateGpsStepDeltaKm(
            prevLat = -10.8000, prevLon = -61.9517, newLat = -10.79955, newLon = -61.9517,
            accuracyMeters = 15f
        )
        assertTrue(afterReanchor.shouldPersistPoint)
        assertTrue(afterReanchor.deltaKm in 0.04..0.06)

        // A 1.1 km gap is plausible after 60 s between fixes, but not after 4 s.
        val longGap = com.example.core.location.LiveJourneyGpsTracker.evaluateGpsStepDeltaKm(
            prevLat = -10.8853, prevLon = -61.9517, newLat = -10.8753, newLon = -61.9517,
            accuracyMeters = 15f, elapsedSeconds = 60.0
        )
        assertTrue(longGap.shouldPersistPoint)

        // With ±60 m accuracy, a 30 m move is drift; 60 m is a real move.
        val noisyShort = com.example.core.location.LiveJourneyGpsTracker.evaluateGpsStepDeltaKm(
            prevLat = -10.8853, prevLon = -61.9517, newLat = -10.88503, newLon = -61.9517, accuracyMeters = 60f
        )
        assertFalse(noisyShort.shouldPersistPoint)
        val noisyReal = com.example.core.location.LiveJourneyGpsTracker.evaluateGpsStepDeltaKm(
            prevLat = -10.8853, prevLon = -61.9517, newLat = -10.88476, newLon = -61.9517, accuracyMeters = 60f
        )
        assertTrue(noisyReal.shouldPersistPoint)
    }

    @Test
    fun `google maps multi stop route encodes pickup and destination`() {
        val url = com.example.core.location.GoogleMapsIntentHelper.buildMultiStopRouteUrl(
            pickup = "Rua A, 10",
            destination = "Av B, 20"
        )
        assertNotNull(url)
        assertTrue(url!!.startsWith("https://www.google.com/maps/dir/?api=1&destination="))
        assertTrue(url.contains("waypoints="))
        assertTrue(url.contains("travelmode=driving"))
        assertNull(com.example.core.location.GoogleMapsIntentHelper.buildMultiStopRouteUrl("", "Av B"))
    }

    @Test
    fun `google maps intent helper builds valid encoded search and coordinate urls`() {
        val searchUrl = com.example.core.location.GoogleMapsIntentHelper.buildSearchUrl(
            query = "Rodoviária",
            cityContext = "Ji-Paraná - RO"
        )
        assertTrue(searchUrl.startsWith("https://www.google.com/maps/search/?api=1&query="))
        assertTrue(searchUrl.contains("Ji-Paran"))

        val coordUrl = com.example.core.location.GoogleMapsIntentHelper.buildCoordinatesUrl(-10.8853, -61.9517)
        assertEquals("https://www.google.com/maps/search/?api=1&query=-10.885300,-61.951700", coordUrl)
    }

    @Test
    fun `platform catalog starts empty and is filled by the panel`() {
        val uber = com.example.domain.rides.PlatformCatalog.forPackage("com.ubercab.driver")
        val didi99 = com.example.domain.rides.PlatformCatalog.forPackage("com.didiglobal.driver")
        val indrive = com.example.domain.rides.PlatformCatalog.forPackage("sinet.startup.inDriver")
        val lamove = com.example.domain.rides.PlatformCatalog.forPackage("br.com.lamover.taxi.drivermachine")
        val rapidocar = com.example.domain.rides.PlatformCatalog.forPackage("br.com.devbase.rapidocar.prestador")
        val urban66 = com.example.domain.rides.PlatformCatalog.forPackage("br.com.urban66.taxi.drivermachine")

        // Nenhuma plataforma é embutida: o catálogo nasce vazio e só é
        // preenchido pelo que o ADM cadastrar no painel.
        assertNull(uber)
        assertNull(didi99)
        assertNull(indrive)
        assertNull(lamove)
        assertNull(rapidocar)
        assertNull(urban66)

        try {
            com.example.domain.rides.PlatformCatalog.setRemoteSpecs(
                listOf(
                    com.example.domain.rides.PlatformSpec(
                        id = "uber",
                        name = "Uber",
                        platform = RidePlatform.UBER,
                        packageName = "com.ubercab.driver",
                        keywords = listOf("uber"),
                        defaultMode = com.example.domain.rides.PlatformBotMode.MANUAL
                    ),
                    com.example.domain.rides.PlatformSpec(
                        id = "rapidocar",
                        name = "RápidoCar",
                        platform = RidePlatform.RAPIDOC,
                        packageName = "br.com.devbase.rapidocar.prestador",
                        keywords = listOf("rapidocar"),
                        defaultMode = com.example.domain.rides.PlatformBotMode.AUTO
                    )
                )
            )
            val registeredUber = com.example.domain.rides.PlatformCatalog.forPackage("com.ubercab.driver")
            val registeredRapidocar =
                com.example.domain.rides.PlatformCatalog.forPackage("br.com.devbase.rapidocar.prestador")
            assertEquals(com.example.domain.rides.PlatformBotMode.MANUAL, registeredUber?.defaultMode)
            assertEquals(com.example.domain.rides.PlatformBotMode.AUTO, registeredRapidocar?.defaultMode)
            val overridden = com.example.domain.rides.PlatformCatalog.parseOverrides("uber:AUTO,rapidocar:MANUAL")
            assertEquals(
                com.example.domain.rides.PlatformBotMode.AUTO,
                com.example.domain.rides.PlatformCatalog.effectiveMode(registeredUber!!, overridden)
            )
            assertEquals(
                com.example.domain.rides.PlatformBotMode.MANUAL,
                com.example.domain.rides.PlatformCatalog.effectiveMode(registeredRapidocar!!, overridden)
            )
        } finally {
            com.example.domain.rides.PlatformCatalog.setRemoteSpecs(emptyList())
        }
    }

    @Test
    fun `parser handles split currency nodes meters conversion rapidocar multi-leg and 30 kmh eta fallback`() {
        val parser = RideTextAndRouteParser()

        // Split R$ node + meters + multiple legs in RápidoCar
        val rcNodes = listOf(
            "R$",
            "17,02 (Motorista)",
            "800 m (2 min) até embarque",
            "5,2 km (11 min) até destino",
            "6,0 km (R$ 2,84/km)",
            "13 min (R$ 1,31/min)",
            "Aceitar Corrida"
        )
        val rcOffer = parser.parseNodes(rcNodes, "br.com.devbase.rapidocar.prestador")
        assertNotNull(rcOffer)
        assertEquals(RidePlatform.RAPIDOC, rcOffer!!.platform)
        assertEquals(17.02, rcOffer.fareBrl, 0.01)
        assertEquals(0.8, rcOffer.pickupDistanceKm, 0.01)
        assertEquals(5.2, rcOffer.tripDistanceKm, 0.01)
        assertEquals(13, rcOffer.durationMinutes)
        assertFalse(rcOffer.etaEstimated)

        // Missing ETA -> estimated at 30 km/h (6.0 km => 12 min, etaEstimated = true)
        val noEtaNodes = listOf(
            "99Pop",
            "R$ 15,80",
            "6,0 km",
            "Aceitar"
        )
        val noEtaOffer = parser.parseNodes(noEtaNodes, "com.taxis99")
        assertNotNull(noEtaOffer)
        assertEquals(12, noEtaOffer!!.durationMinutes)
        assertTrue(noEtaOffer.etaEstimated)

        // No distance and no ETA -> durationMinutes = 0, etaEstimated = false
        val onlyFare = parser.parseNodes(listOf("UberX", "R$ 19,00", "Aceitar"), "com.ubercab.driver")
        assertNotNull(onlyFare)
        assertEquals(0, onlyFare!!.durationMinutes)
        assertFalse(onlyFare.etaEstimated)
    }

    @Test
    fun `urbano norte earnings history is not read as an offer`() {
        val parser = RideTextAndRouteParser()
        val nodes = listOf(
            "Histórico de ganhos",
            "Seus ganhos neste dia",
            "R$ 21,00",
            "Ganho por km",
            "R$ 2,66",
            "Corridas",
            "2",
            "Tempo online",
            "4h 9min",
            "Horas trabalhadas",
            "28min",
            "Corridas por forma de pagamento",
            "1 corrida em Dinheiro",
            "R$ 11,25"
        )

        assertTrue(parser.isHomeOrWalletScreen(nodes))
        val gated = parser.parseAndValidateAutoOffer(
            nodes,
            "br.com.urbanonorte.taxi.drivermachine"
        )
        assertTrue(gated is com.example.domain.rides.OfferGateResult.Rejected)
    }

    @Test
    fun `trip-only time gets pickup added so hourly matches platforms that show both legs`() {
        val parser = RideTextAndRouteParser()

        // Urban66: card só com o tempo da viagem (12 min para 5,85 km); o
        // embarque de 2,75 km não tem tempo no card.
        val tripOnly = parser.parseNodes(
            listOf("R$ 15,80", "2,75 km", "5,85 km", "12 min", "Aceitar"),
            "br.com.urban66.taxi.drivermachine"
        )
        assertNotNull(tripOnly)
        // 12 da viagem + 6 do embarque a 30 km/h.
        assertEquals(18, tripOnly!!.durationMinutes)
        assertEquals(6, tripOnly.pickupDurationMinutes)
        assertTrue(tripOnly.etaEstimated)

        // Urbano Norte: o card já traz as duas pernas (5 + 16 = 21). Não pode
        // somar o embarque de novo.
        val fullTime = parser.parseNodes(
            listOf("R$ 15,97", "5 min (2,29 km)", "16 min (8,13 km)", "Aceitar"),
            "br.com.urbanonorte.taxi.drivermachine"
        )
        assertNotNull(fullTime)
        assertEquals(21, fullTime!!.durationMinutes)
        assertEquals(0, fullTime.pickupDurationMinutes)
        assertFalse(fullTime.etaEstimated)

        // La Move: card só com distâncias e um tempo (6 min) que é o da
        // viagem; o embarque de 1,48 km entra estimado (3 min).
        val laMove = parser.parseNodes(
            listOf(
                "R$ 11,67",
                "Embarque - (1,48 km)",
                "Destino - (3,10 km)",
                "6 min",
                "Aceitar"
            ),
            "br.com.lamover.taxi.drivermachine"
        )
        assertNotNull(laMove)
        assertEquals(9, laMove!!.durationMinutes)
        assertEquals(3, laMove.pickupDurationMinutes)
        assertTrue(laMove.etaEstimated)
    }

    @Test
    fun `time is standardized by distance for every platform`() {
        val engine = RideEvaluationEngine()
        val config = RideEvaluationConfig(
            includeFuelCost = false,
            includeMaintenanceCost = false,
            includeFixedCost = false
        )
        // Mesma distância, tempos de card bem diferentes (10 e 60 min).
        val laMove = ParsedRideOffer(
            platform = RidePlatform.LAMOVE,
            fareBrl = 30.0,
            pickupDistanceKm = 1.0,
            tripDistanceKm = 9.0,
            durationMinutes = 10,
            originText = "Rua A",
            destinationText = "Rua B"
        )
        val uber = ParsedRideOffer(
            platform = RidePlatform.UBER,
            fareBrl = 30.0,
            pickupDistanceKm = 1.0,
            tripDistanceKm = 9.0,
            durationMinutes = 60,
            originText = "Rua A",
            destinationText = "Rua B"
        )
        val laMoveEval = engine.evaluateOffer(laMove, config, 0.0, 0.0, 0.0, emptyList())
        val uberEval = engine.evaluateOffer(uber, config, 0.0, 0.0, 0.0, emptyList())

        // 10 km a 30 km/h = 20 min, independentemente do tempo do card.
        assertEquals(20, laMoveEval.totalMinutes)
        assertEquals(20, uberEval.totalMinutes)
        assertTrue(laMoveEval.timeEstimated)
        assertEquals(laMoveEval.earningsPerHour, uberEval.earningsPerHour, 0.01)

        // Com a regra desligada (0 km/h), volta a usar o tempo do card.
        val legacy = engine.evaluateOffer(
            uber,
            config.copy(estimatedTimeSpeedKmh = 0.0),
            0.0, 0.0, 0.0, emptyList()
        )
        assertEquals(60, legacy.totalMinutes)
    }

    @Test
    fun `stored ride with zero pickup is not capped when trip distance exists`() {
        val engine = RideEvaluationEngine()
        val ride = com.example.data.local.RideEntity(
            driverId = "driver",
            platform = "RAPIDOC",
            grossAmount = 10.99,
            platformFeeAmount = 0.0,
            netPlatformAmount = 10.99,
            distanceKm = 1.7,
            durationMinutes = 3,
            pickupDistanceKm = 0.0,
            estimatedCostBrl = 1.32,
            estimatedNetProfitBrl = 9.67,
            timestampMillis = 0L
        )
        val result = engine.classifyStoredRide(ride, RideEvaluationConfig())
        // Embarque não lido (0) com viagem conhecida não rebaixa mais: era o
        // caso da Rapidocar de R$ 50,02/3,05km marcada MÉDIA com score 94.
        assertTrue(
            "Embarque 0 com viagem conhecida não deve travar em MÉDIA",
            result.grade.ordinal >= SemaphoreGrade.BOA.ordinal
        )
    }

    @Test
    fun `three anti-false-positive gates block post-accept and home screens while allowing valid offer cards`() {
        val parser = RideTextAndRouteParser()

        // Gate 1: Post-accept screen must be rejected
        val postAccept = parser.parseAndValidateAutoOffer(
            nodes = listOf("Chegou ao local", "Iniciar viagem", "R$ 22,00", "5,0 km"),
            sourcePackage = "com.ubercab.driver"
        )
        assertTrue(postAccept is com.example.domain.rides.OfferGateResult.Rejected)

        // Gate 2: Wallet/Home summary without accept anchor must be rejected
        val homeScreen = parser.parseAndValidateAutoOffer(
            nodes = listOf("Ganhos de hoje", "Saldo disponível", "R$ 245,00", "42,0 km"),
            sourcePackage = "com.ubercab.driver"
        )
        assertTrue(homeScreen is com.example.domain.rides.OfferGateResult.Rejected)

        // Gate 3: Valid offer card with accept anchor passes
        val validOffer = parser.parseAndValidateAutoOffer(
            nodes = listOf("UberX", "R$ 19,50", "1,0 km", "5,5 km • 13 min", "Aceitar"),
            sourcePackage = "com.ubercab.driver"
        )
        assertTrue(validOffer is com.example.domain.rides.OfferGateResult.Allowed)
    }

    @Test
    fun `post-accept card with leftover accept label is still rejected`() {
        val parser = RideTextAndRouteParser()
        val nodes = listOf(
            "RápidoCar",
            "R$ 24,22",
            "2,9 km (6 min)",
            "7,4 km (12 min)",
            "Cheguei ao local",
            "Detalhes da rota",
            "Passageiro novo",
            "Aceitar"
        )

        assertTrue(parser.isPostAcceptScreen(nodes))
        val gated = parser.parseAndValidateAutoOffer(nodes, "com.rapidocar.driver")
        assertTrue(gated is com.example.domain.rides.OfferGateResult.Rejected)
    }

    @Test
    fun `offer with route details but accept anchor remains an offer`() {
        val parser = RideTextAndRouteParser()
        val nodes = listOf(
            "RápidoCar",
            "R$ 24,22",
            "2,9 km (6 min)",
            "7,4 km (12 min)",
            "Detalhes da rota",
            "ACEITAR"
        )

        assertFalse(parser.isPostAcceptScreen(nodes))
        val gated = parser.parseAndValidateAutoOffer(nodes, "com.rapidocar.driver")
        assertTrue(gated is com.example.domain.rides.OfferGateResult.Allowed)
    }

    @Test
    fun `robot runtime controller enforces hard-lock invariant where endRide is no-op until forceUnlock`() {
        val controller = com.example.domain.rides.RobotRuntimeController
        controller.forceUnlock("limpeza do teste")
        assertFalse(controller.isBlockedByHardLock())

        controller.beginRide("rapidocar", "RápidoCar", 17.02, nowMillis = 1_000L)
        assertTrue(controller.isBlockedByHardLock())
        assertEquals("RápidoCar", controller.state.value.lockedPlatformName)

        // endRide is an intentional NO-OP; screen transitions cannot unlock the bot
        controller.endRide()
        assertTrue(controller.isBlockedByHardLock())

        // Only manual forceUnlock releases the hard-lock
        val unlocked = controller.forceUnlock("Destravado na bolha", nowMillis = 2_000L)
        assertTrue(unlocked)
        assertFalse(controller.isBlockedByHardLock())

        // Ring buffer caps at MAX_RING_EVENTS (250) entries
        repeat(com.example.domain.rides.RobotRuntimeController.MAX_RING_EVENTS + 20) { i ->
            controller.recordCapture("Uber", 15.0 + i, 5.0, 10, false, "MANUAL_DETECTADA", "Teste $i", nowMillis = 3_000L + i)
        }
        assertEquals(com.example.domain.rides.RobotRuntimeController.MAX_RING_EVENTS, controller.state.value.captureEvents.size)
    }

    @Test
    fun `local calc evaluates aceitar atencao and recusar verdicts accurately`() {
        val good = com.example.domain.rides.LocalCalc.evaluate(fareBrl = 20.0, totalKm = 8.0, durationMinutes = 20)
        assertEquals("aceitar", good.verdict)
        assertEquals(2.5, good.perKm, 0.01)
        assertEquals(60.0, good.perHour, 0.01)

        val warning = com.example.domain.rides.LocalCalc.evaluate(fareBrl = 12.0, totalKm = 8.0, durationMinutes = 20)
        assertEquals("atencao", warning.verdict)

        val bad = com.example.domain.rides.LocalCalc.evaluate(fareBrl = 8.0, totalKm = 10.0, durationMinutes = 30)
        assertEquals("recusar", bad.verdict)
    }

    @Test
    fun `rapidocar card with two addresses keeps pickup and destination`() {
        val parser = RideTextAndRouteParser()
        val nodes = listOf(
            "RápidoCar",
            "(Motorista)",
            "R$ 16,11",
            "4,9 km (R$ 3,29/km)",
            "9 min (R$ 1,62/min)",
            "2,4 km (4 min)",
            "R. Uruguaí, 1642 - Mario Andreazza, Ji-Paraná - RO, 76913-078, Brasil",
            "2,5 km (5 min)",
            "Rua Camaçari - Jorge Teixeira de Oliveira, Ji-Paraná - RO",
            "ACEITAR (12)"
        )
        val offer = parser.parseNodes(nodes, "br.com.devbase.rapidocar.prestador")
        assertNotNull(offer)
        assertTrue("origin='${offer!!.originText}'", offer.originText.contains("Uruguaí", ignoreCase = true))
        assertTrue("dest='${offer.destinationText}'", offer.destinationText.contains("Camaçari", ignoreCase = true))

        // Alguns aparelhos entregam distância e endereço no mesmo nó.
        val combined = parser.parseNodes(
            listOf(
                "RápidoCar",
                "(Motorista)",
                "R$ 16,11",
                "4,9 km (R$ 3,29/km)",
                "9 min (R$ 1,62/min)",
                "2,4 km (4 min)\nR. Uruguaí, 1642 - Mario Andreazza, Ji-Paraná - RO, 76913-078, Brasil",
                "2,5 km (5 min)\nRua Camaçari - Jorge Teixeira de Oliveira, Ji-Paraná - RO",
                "ACEITAR (12)"
            ),
            "br.com.devbase.rapidocar.prestador"
        )
        assertNotNull(combined)
        assertTrue("origin='${combined!!.originText}'", combined.originText.contains("Uruguaí", ignoreCase = true))
        assertTrue("dest='${combined.destinationText}'", combined.destinationText.contains("Camaçari", ignoreCase = true))
    }

    @Test
    fun `rapidocar recover pickup from summary when accessibility misses the origin line`() {
        val parser = RideTextAndRouteParser()
        val engine = RideEvaluationEngine()

        // Card real: R$ 13,19, 7,7 km total, 7,0 km (11 min) ate o embarque e
        // 0,7 km (1 min) de viagem. O leitor perdeu a linha do embarque.
        val nodes = listOf(
            "(Motorista)",
            "R$ 13,19",
            "7,7 km (R$ 1,71/km)",
            "13 min (R$ 1,00/min)",
            "0,7 km (1 min)",
            "Fundação Universidade Federal de Rondônia - Rua Rio Amazonas, Jardim dos Migrantes, Ji-Paraná - RO"
        )

        val offer = parser.parseNodes(nodes, "br.com.devbase.rapidocar.prestador")
        assertNotNull(offer)
        assertEquals(7.0, offer!!.pickupDistanceKm, 0.01)
        assertEquals(0.7, offer.tripDistanceKm, 0.01)
        assertEquals(13, offer.durationMinutes)

        val config = RideEvaluationConfig(
            autoAcceptEnabled = true,
            robots = listOf(
                RobotConfig(
                    id = "robot_short",
                    name = "Robô 1",
                    enabled = true,
                    minPerKmBrl = 2.0,
                    minPerHourBrl = 45.0,
                    minFareBrl = 10.0,
                    maxPickupKm = 3.0
                ),
                RobotConfig.longRidesDefault().copy(enabled = false)
            )
        )
        val evaluation = engine.evaluateOffer(
            offer = offer,
            config = config,
            fuelCostPerKmBrl = 0.60,
            maintenanceCostPerKmBrl = 0.10,
            dailyFixedCostPerRideBrl = 0.0,
            neighborhoodRules = emptyList()
        )
        // 7 km de deslocamento nao pode ser aceito automaticamente.
        assertFalse(evaluation.autoAcceptApproved)
        assertTrue(evaluation.autoAcceptReason.contains("deslocamento", ignoreCase = true))
        assertTrue(evaluation.rentabilityScore < 65)
    }

    @Test
    fun `rapidocar card without summary line still parses pickup and trip`() {
        val parser = RideTextAndRouteParser()
        // Card do print do usuario (R$ 19,08) que nao mostrou o overlay:
        // sem a linha "X km (R$ y/km)", so com as duas pernas.
        val nodes = listOf(
            "(Motorista)",
            "R$ 19,08",
            "3,3 km (5 min)",
            "R. Camaçari, 503 - Jorge Teixeira, Ji-Paraná - RO, 76800-000, Brasil",
            "3,2 km (6 min)",
            "Caixa Econômica Federal - Rua Manoel Franco - Nova Brasília, Ji-Paraná - RO",
            "ACEITAR (12)",
            "RECUSAR"
        )
        val offer = parser.parseNodes(nodes, "br.com.devbase.rapidocar.prestador")
        assertNotNull(offer)
        assertEquals(19.08, offer!!.fareBrl, 0.01)
        assertEquals(3.3, offer.pickupDistanceKm, 0.01)
        assertEquals(3.2, offer.tripDistanceKm, 0.01)
        assertEquals(11, offer.durationMinutes)
    }

    @Test
    fun `long pickup compared to trip is never auto accepted`() {
        val parser = RideTextAndRouteParser()
        val engine = RideEvaluationEngine()

        // Card do print: R$ 15,12, 7,2 km total, 3,9 km (8 min) de embarque
        // e 3,3 km (8 min) de viagem.
        val nodes = listOf(
            "(Motorista)",
            "R$ 15,12",
            "7,2 km (R$ 2,10/km)",
            "16 min (R$ 0,89/min)",
            "3,9 km (8 min)",
            "Rua Barão do Rio Branco, 3459 - Valparaíso - Ji-Paraná - RO",
            "3,3 km (8 min)",
            "Rua Vinícius de Moraes, 980 - São Pedro, Ji-Paraná - RO",
            "ACEITAR (12)"
        )
        val offer = parser.parseNodes(nodes, "br.com.devbase.rapidocar.prestador")
        assertNotNull(offer)
        assertEquals(3.9, offer!!.pickupDistanceKm, 0.01)
        assertEquals(3.3, offer.tripDistanceKm, 0.01)

        // Com a remoção da "regra de ouro", a oferta é aprovada se o embarque
        // estiver dentro do limite configurado (5 km), mesmo que a viagem
        // seja menor que o deslocamento. O que importa é o R$/km configurado.
        val config = RideEvaluationConfig(
            autoAcceptEnabled = true,
            robots = listOf(
                RobotConfig(
                    id = "robot_short",
                    name = "Robô 1",
                    enabled = true,
                    minPerKmBrl = 1.5,
                    minPerHourBrl = 20.0,
                    minFareBrl = 8.0,
                    maxPickupKm = 5.0
                ),
                RobotConfig.longRidesDefault().copy(enabled = false)
            )
        )
        val evaluation = engine.evaluateOffer(
            offer = offer,
            config = config,
            fuelCostPerKmBrl = 0.60,
            maintenanceCostPerKmBrl = 0.10,
            dailyFixedCostPerRideBrl = 0.0,
            neighborhoodRules = emptyList()
        )
        // Sem a "regra de ouro", a oferta é aprovada pois:
        // - R$/km = 2.10 >= 1.5 (mínimo do robô)
        // - Embarque 3.9 km <= 5.0 km (limite do robô)
        assertTrue(evaluation.autoAcceptApproved)
        assertTrue(evaluation.autoAcceptReason.contains("Aprovada", ignoreCase = true))
    }

    @Test
    fun `overlay profit deducts fuel and full wear on total distance`() {
        val engine = RideEvaluationEngine()
        // Exemplo do usuario: R$ 28,73, 12,03 km (4,0 de embarque + 8,03 de
        // viagem), 17 min. Combustivel R$ 0,60/km e desgaste (manutencao +
        // pneus + depreciacao) R$ 0,10/km.
        val offer = ParsedRideOffer(
            platform = RidePlatform.RAPIDOC,
            fareBrl = 28.73,
            pickupDistanceKm = 4.0,
            tripDistanceKm = 8.03,
            durationMinutes = 17,
            originText = "Rua A",
            destinationText = "Rua B"
        )
        val evaluation = engine.evaluateOffer(
            offer = offer,
            config = RideEvaluationConfig(),
            fuelCostPerKmBrl = 0.60,
            maintenanceCostPerKmBrl = 0.10,
            dailyFixedCostPerRideBrl = 0.0,
            neighborhoodRules = emptyList()
        )

        assertEquals(12.03, evaluation.totalDistanceKm, 0.01)
        assertEquals(0.70, evaluation.costPerKmBrl, 0.001)
        assertEquals(8.42, evaluation.estimatedCostBrl, 0.01)
        assertEquals(20.31, evaluation.estimatedNetProfitBrl, 0.01)
        assertEquals(70.7, evaluation.profitMarginPercent, 0.5)
        assertEquals(2.39, evaluation.earningsPerKm, 0.01)
        // Tempo padronizado pela distância a 30 km/h: 12,03 km -> 25 min
        // (antes o card dizia 17 min). O R$/h bruto acompanha esse tempo.
        assertEquals(25, evaluation.totalMinutes)
        assertTrue(evaluation.timeEstimated)
        assertEquals(69.0, evaluation.earningsPerHour, 0.5)
    }

    @Test
    fun `robot rejects card when its own R per km does not match the platform`() {
        val engine = RideEvaluationEngine()
        // Leitura perdeu o deslocamento: 3,3 km de viagem num card que diz
        // 7,2 km a R$ 2,10/km (15,12 / 3,3 daria 4,58).
        val offer = ParsedRideOffer(
            platform = RidePlatform.RAPIDOC,
            fareBrl = 15.12,
            pickupDistanceKm = 0.0,
            tripDistanceKm = 3.3,
            durationMinutes = 11,
            originText = "Rua A",
            destinationText = "Rua B",
            displayedRatePerKm = 2.10
        )
        val config = RideEvaluationConfig(
            autoAcceptEnabled = true,
            robots = listOf(
                RobotConfig(
                    id = "robot_short",
                    name = "Robô 1",
                    enabled = true,
                    minPerKmBrl = 1.5,
                    minPerHourBrl = 20.0,
                    minFareBrl = 8.0,
                    maxPickupKm = 10.0
                ),
                RobotConfig.longRidesDefault().copy(enabled = false)
            )
        )
        val evaluation = engine.evaluateOffer(offer, config, 0.0, 0.0, 0.0, emptyList())
        assertFalse(evaluation.autoAcceptApproved)
        assertTrue(evaluation.autoAcceptReason.contains("não confere", ignoreCase = true))
    }

    @Test
    fun `robot accepts consistent card within configured limits`() {
        val engine = RideEvaluationEngine()
        val offer = ParsedRideOffer(
            platform = RidePlatform.RAPIDOC,
            fareBrl = 20.16,
            pickupDistanceKm = 1.0,
            tripDistanceKm = 6.2,
            durationMinutes = 16,
            originText = "Rua A",
            destinationText = "Rua B",
            displayedRatePerKm = 2.80
        )
        val config = RideEvaluationConfig(
            autoAcceptEnabled = true,
            robotMinPerKmBrl = 1.5,
            robotMinPerHourBrl = 20.0,
            robots = listOf(
                RobotConfig(
                    id = "robot_short",
                    name = "Robô 1",
                    enabled = true,
                    minFareBrl = 8.0,
                    maxPickupKm = 5.0
                ),
                RobotConfig.longRidesDefault().copy(enabled = false)
            ),
            robotBlockBadNeighborhood = false
        )
        val evaluation = engine.evaluateOffer(offer, config, 0.0, 0.0, 0.0, emptyList())
        assertTrue(evaluation.autoAcceptApproved)
    }

    @Test
    fun `local platform card legs feed the evaluation with pickup and trip, not the total`() {
        val parser = RideTextAndRouteParser()
        val engine = RideEvaluationEngine()
        // Card de plataforma local: embarque 1,09 km / 3 min e viagem
        // 6,32 km / 12 min por R$ 13,12.
        val nodes = listOf(
            "APP LOCAL",
            "Recusar",
            "R$ 13,12",
            "4,8",
            "3 min (1,09 km) Av. Brasil, N° 300 - Nova Brasília",
            "12 min (6,32 km) R. Dr. Antônio Lázaro de Moura, 578 - Jardim dos Migrantes, Ji-Paraná",
            "Local + Barato",
            "Dinheiro",
            "Aceitar (3)"
        )
        val offer = parser.parseNodes(nodes, "br.com.applocal.driver")!!
        assertEquals(13.12, offer.fareBrl, 0.01)
        assertEquals(1.09, offer.pickupDistanceKm, 0.01)
        assertEquals(6.32, offer.tripDistanceKm, 0.01)
        assertEquals(15, offer.durationMinutes)

        val evaluation = engine.evaluateOffer(offer, RideEvaluationConfig(), 0.0, 0.0, 0.0, emptyList())
        assertEquals(7.41, evaluation.totalDistanceKm, 0.01)
        assertEquals(1.77, evaluation.earningsPerKm, 0.01)
        assertEquals(52.5, evaluation.earningsPerHour, 0.5)
        assertEquals("Jardim dos Migrantes", evaluation.destinationNeighborhood.name)
    }

    @Test
    fun `local platform card with time first and meters parses pickup and trip`() {
        val parser = RideTextAndRouteParser()
        // Card local: "2 min (667m)" e "4 min (1,76 km)".
        val nodes = listOf(
            "APP LOCAL",
            "Recusar",
            "R$ 11,25",
            "4,9",
            "2 min (667m) R. Maringá, 1622 - Nova Brasília",
            "4 min (1,76 km) Casa Belle concep, R. Mis. Gunnar Vingren, 1569 - Nova Brasília, Ji-Paraná",
            "Local + Rápido",
            "Pix",
            "Aceitar (9)"
        )
        val offer = parser.parseNodes(nodes, "br.com.applocal.driver")
        assertNotNull(offer)
        assertEquals(11.25, offer!!.fareBrl, 0.01)
        assertEquals(0.667, offer.pickupDistanceKm, 0.02)
        assertEquals(1.76, offer.tripDistanceKm, 0.01)
        assertEquals(6, offer.durationMinutes)
    }

    @Test
    fun `offer window guard ignores notification shade and foreign windows`() {
        val rapidocarSpec = PlatformCatalog.forPackage("br.com.devbase.rapidocar.prestador")
        val uberSpec = PlatformCatalog.forPackage("com.ubercab.driver")
        val own = "com.aistudio.rodanorte.jiparana"

        // Caso real do bug: a plataforma publicou/atualizou notificação com a
        // barra de notificações aberta. O evento carrega o pacote da
        // plataforma, mas a janela ativa é a SystemUI — não é card de oferta.
        assertFalse(
            OfferWindowPolicy.shouldReadOffer(
                isNotificationEvent = true,
                activeWindowPackage = "com.android.systemui",
                eventPackage = "br.com.devbase.rapidocar.prestador",
                ownPackage = own,
                spec = rapidocarSpec
            )
        )
        // Mesmo sem o flag de notificação, janela de outro app não é oferta.
        assertFalse(
            OfferWindowPolicy.shouldReadOffer(
                isNotificationEvent = false,
                activeWindowPackage = "com.android.systemui",
                eventPackage = "br.com.devbase.rapidocar.prestador",
                ownPackage = own,
                spec = null
            )
        )
        // Evento de uma plataforma enquanto a janela ativa é de outra.
        assertFalse(
            OfferWindowPolicy.shouldReadOffer(
                isNotificationEvent = false,
                activeWindowPackage = "br.com.devbase.rapidocar.prestador",
                eventPackage = "com.ubercab.driver",
                ownPackage = own,
                spec = rapidocarSpec
            )
        )
        // Janela do próprio RodaNorte nunca conta como oferta.
        assertFalse(
            OfferWindowPolicy.shouldReadOffer(
                isNotificationEvent = false,
                activeWindowPackage = own,
                eventPackage = own,
                ownPackage = own,
                spec = null
            )
        )
        // Caminho feliz: card da plataforma em primeiro plano.
        assertTrue(
            OfferWindowPolicy.shouldReadOffer(
                isNotificationEvent = false,
                activeWindowPackage = "br.com.devbase.rapidocar.prestador",
                eventPackage = "br.com.devbase.rapidocar.prestador",
                ownPackage = own,
                spec = rapidocarSpec
            )
        )
        // Sem pacote de evento (fallback antigo) a janela validada basta.
        assertTrue(
            OfferWindowPolicy.shouldReadOffer(
                isNotificationEvent = false,
                activeWindowPackage = "com.ubercab.driver",
                eventPackage = "",
                ownPackage = own,
                spec = uberSpec
            )
        )
    }

    @Test
    fun `unknown package offer passes the generic gate as a platform candidate`() {
        val parser = RideTextAndRouteParser()
        val nodes = listOf(
            "APP LOCAL",
            "Recusar",
            "R$ 18,50",
            "3 min (1,2 km) Rua A, 100 - Centro",
            "12 min (5,8 km) Rua B, 200 - Nova Brasília, Ji-Paraná",
            "Aceitar"
        )
        val gated = parser.parseAndValidateAutoOffer(nodes, "br.com.applocal.driver")
        assertTrue(gated is com.example.domain.rides.OfferGateResult.Allowed)
    }

    @Test
    fun `offer window allows unknown package but blocks system windows`() {
        val own = "com.aistudio.rodanorte.jiparana"
        assertTrue(
            OfferWindowPolicy.shouldReadOffer(
                isNotificationEvent = false,
                activeWindowPackage = "br.com.applocal.driver",
                eventPackage = "br.com.applocal.driver",
                ownPackage = own,
                spec = null
            )
        )
        assertFalse(
            OfferWindowPolicy.shouldReadOffer(
                isNotificationEvent = false,
                activeWindowPackage = "com.android.systemui",
                eventPackage = "com.android.systemui",
                ownPackage = own,
                spec = null
            )
        )
        assertFalse(
            OfferWindowPolicy.shouldReadOffer(
                isNotificationEvent = false,
                activeWindowPackage = "com.google.android.apps.maps",
                eventPackage = "com.google.android.apps.maps",
                ownPackage = own,
                spec = null
            )
        )
        assertFalse(
            OfferWindowPolicy.shouldReadOffer(
                isNotificationEvent = false,
                activeWindowPackage = "com.whatsapp",
                eventPackage = "com.whatsapp",
                ownPackage = own,
                spec = null
            )
        )
        assertFalse(
            OfferWindowPolicy.shouldReadOffer(
                isNotificationEvent = false,
                activeWindowPackage = "com.android.chrome",
                eventPackage = "com.android.chrome",
                ownPackage = own,
                spec = null
            )
        )
    }

    @Test
    fun `new local platform is registered by the panel`() {
        assertNull(PlatformCatalog.forId("app-local"))
        assertNull(PlatformCatalog.forAppLabel("App Local"))

        try {
            PlatformCatalog.setRemoteSpecs(
                listOf(
                    com.example.domain.rides.PlatformSpec(
                        id = "app-local",
                        name = "App Local",
                        platform = RidePlatform.OUTRA,
                        packageName = "br.com.applocal.driver",
                        keywords = listOf("app local", "applocal"),
                        defaultMode = com.example.domain.rides.PlatformBotMode.MANUAL
                    )
                )
            )
            val remote = PlatformCatalog.forPackage("br.com.applocal.driver")
            assertEquals("app-local", remote?.id)
            assertEquals(RidePlatform.OUTRA, remote?.platform)
        } finally {
            PlatformCatalog.setRemoteSpecs(emptyList())
        }
    }

    @Test
    fun `neighborhood is matched from the bairro part and not from map labels`() {
        val parser = RideTextAndRouteParser()
        val engine = RideEvaluationEngine()
        val rules = listOf(
            NeighborhoodRuleEntity(
                id = 1,
                name = "Nova Brasília",
                normalizedName = TextNormalizer.normalize("Nova Brasília"),
                riskLevel = NeighborhoodRisk.BOM.name
            ),
            NeighborhoodRuleEntity(
                id = 2,
                name = "Valparaíso",
                normalizedName = TextNormalizer.normalize("Valparaíso"),
                riskLevel = NeighborhoodRisk.MEDIO.name
            )
        )
        // Card local: o mapa tem "Av. Brasil" escrito; nao pode virar
        // "Nova Brasília".
        val nodes = listOf(
            "APP LOCAL",
            "R$ 10,00",
            "(1,38 km) Av. São Paulo, 585 - Nova Brasília",
            "(1,59 km) R. Adeildo Moreira, 2572 - Valparaíso, Ji-Paraná",
            "Av. Brasil",
            "Nova Brasília",
            "Aceitar"
        )
        val offer = parser.parseNodes(nodes, "br.com.applocal.driver")!!
        assertTrue(offer.originText, offer.originText.contains("São Paulo"))
        assertTrue(offer.destinationText, offer.destinationText.contains("Adeildo"))

        val origin = engine.matchNeighborhood(offer.originText, rules)
        val destination = engine.matchNeighborhood(offer.destinationText, rules)
        assertEquals("Nova Brasília", origin.name)
        assertEquals("Valparaíso", destination.name)
    }

    @Test
    fun `enroute engine rejects pickup behind the current trip and accepts near dropoff`() {
        val pickup = EnroutePoint(lat = -10.900, lon = -61.950)
        val dropoff = EnroutePoint(lat = -10.880, lon = -61.950)

        // 1) Embarque 1,2 km depois do desembarque: emenda curta, aceita.
        val after = EnrouteDecisionEngine.evaluate(
            currentPickup = pickup,
            currentDropoff = dropoff,
            newPickup = EnroutePoint(lat = -10.869, lon = -61.950)
        )
        assertTrue(after.reason, after.allowed)

        // 2) Embarque atras do trajeto (sentido contrario): recusa.
        val behind = EnrouteDecisionEngine.evaluate(
            currentPickup = pickup,
            currentDropoff = dropoff,
            newPickup = EnroutePoint(lat = -10.915, lon = -61.950)
        )
        assertFalse(behind.reason, behind.allowed)

        // 3) Embarque a frente, quase na rota: aceita.
        val onRoute = EnrouteDecisionEngine.evaluate(
            currentPickup = pickup,
            currentDropoff = dropoff,
            newPickup = EnroutePoint(lat = -10.890, lon = -61.9495),
            remainingRoute = listOf(pickup, dropoff)
        )
        assertTrue(onRoute.reason, onRoute.allowed)

        // 4) Embarque muito para o lado (desvio grande): recusa.
        val farSide = EnrouteDecisionEngine.evaluate(
            currentPickup = pickup,
            currentDropoff = dropoff,
            newPickup = EnroutePoint(lat = -10.880, lon = -61.925)
        )
        assertFalse(farSide.reason, farSide.allowed)
    }

    @Test
    fun `incomplete distance card is never auto accepted`() {
        val parser = RideTextAndRouteParser()
        val engine = RideEvaluationEngine()
        val nodes = listOf("(Motorista)", "R$ 13,19", "0,7 km (1 min)")
        val offer = parser.parseNodes(nodes, "br.com.devbase.rapidocar.prestador")
        assertNotNull(offer)

        val config = RideEvaluationConfig(
            autoAcceptEnabled = true,
            robots = listOf(
                RobotConfig(
                    id = "robot_short",
                    name = "Robô 1",
                    enabled = true,
                    minPerKmBrl = 1.0,
                    minPerHourBrl = 10.0,
                    minFareBrl = 5.0,
                    maxPickupKm = 3.0
                ),
                RobotConfig.longRidesDefault().copy(enabled = false)
            )
        )
        val evaluation = engine.evaluateOffer(
            offer = offer!!,
            config = config,
            fuelCostPerKmBrl = 0.0,
            maintenanceCostPerKmBrl = 0.0,
            dailyFixedCostPerRideBrl = 0.0,
            neighborhoodRules = emptyList()
        )
        assertFalse(evaluation.autoAcceptApproved)
    }

    @Test
    fun `bairro extraction follows the card rules`() {
        val engine = RideEvaluationEngine()
        val cases = listOf(
            "Av. São Paulo, 2586 - Nova Brasília, Ji-Paraná" to "Nova Brasília",
            "R. Carlos Gomes, 1373 - Primavera, Ji-Paraná" to "Primavera",
            "R. João Goularte, 1078 - Riachuelo, Ji-Paraná - RO, 76800-000, Brasil" to "Riachuelo",
            "Auto posto Santa Rita - Avenida Edson Lima do Nascimento - Jorge Teixeira, Ji-Paraná - RO" to "Jorge Teixeira",
            "R. Cedro, 3621 - Nova Brasília" to "Nova Brasília",
            "BR-364, 3639 - São Cristovao" to "São Cristovao",
            "Av. das Seringueiras, 1201 - Cafezinho" to "Cafezinho",
            "(4,97 km) Av. São Paulo, 585 - Nova Brasília" to "Nova Brasília",
            "6 min (2,95 km) BR-364, 3639 - São Cristovao" to "São Cristovao",
            "0,4 km (1 min) R. João Goularte, 1078 - Riachuelo, Ji-Paraná" to "Riachuelo",
            "1373 - Primavera" to "Primavera"
        )
        cases.forEach { (input, expected) ->
            assertEquals(expected, engine.extractBairro(input))
        }
        assertEquals("", engine.extractBairro("Av. Brasil"))
        assertEquals("", engine.extractBairro("Ji-Paraná - RO"))
    }

    @Test
    fun `odometer input reads brazilian thousands separator instead of decimal`() {
        assertEquals(193166.0, OdometerInput.parseKm("193.166")!!, 0.001)
        assertEquals(193166.0, OdometerInput.parseKm("193,166")!!, 0.001)
        assertEquals(193166.0, OdometerInput.parseKm("193 166")!!, 0.001)
        assertEquals(1_234_567.0, OdometerInput.parseKm("1.234.567")!!, 0.001)
        assertEquals(193166.5, OdometerInput.parseKm("193.166,5")!!, 0.001)
        assertEquals(193166.5, OdometerInput.parseKm("193,166.5")!!, 0.001)
        assertEquals(45.2, OdometerInput.parseKm("45,2")!!, 0.001)
        assertEquals(45.2, OdometerInput.parseKm("45.2")!!, 0.001)
        assertEquals(386332.0, OdometerInput.parseKm("386.332")!!, 0.001)
        assertNull(OdometerInput.parseKm("abc"))
        assertNull(OdometerInput.parseKm(""))
    }

    @Test
    fun `journey finish rejects absurd distance caused by wrong odometer`() {
        val sm = JourneyStateMachine()
        val started = sm.startJourney(
            current = null,
            driverId = "drv_1",
            initialOdometerKm = OdometerInput.parseKm("193.166")!!,
            dailyFixedCostBrl = 40.0,
            nowMillis = 1_000L
        ) as JourneyTransitionResult.Success
        assertEquals(193166.0, started.journey.startOdometerKm, 0.001)

        val absurd = sm.finishJourney(
            started.journey,
            finalOdometerKm = OdometerInput.parseKm("386.332")!!,
            nowMillis = 2_000L
        )
        assertTrue(absurd is JourneyTransitionResult.InvalidTransition)

        val valid = sm.finishJourney(
            started.journey,
            finalOdometerKm = 193359.0,
            nowMillis = 3_000L
        ) as JourneyTransitionResult.Success
        assertEquals(193.0, valid.journey.distanceKm, 0.001)
    }

    @Test
    fun `journey start rejects implausible odometer`() {
        val sm = JourneyStateMachine()
        val invalid = sm.startJourney(
            current = null,
            driverId = "drv_1",
            initialOdometerKm = OdometerInput.MAX_PLAUSIBLE_ODOMETER_KM + 1.0,
            dailyFixedCostBrl = 0.0
        )
        assertTrue(invalid is JourneyTransitionResult.InvalidTransition)
    }

    @Test
    fun `finished journey odometer can be corrected without deleting it`() {
        val sm = JourneyStateMachine()
        val started = sm.startJourney(
            current = null,
            driverId = "drv_1",
            initialOdometerKm = 1000.0,
            dailyFixedCostBrl = 0.0,
            nowMillis = 1_000L
        ) as JourneyTransitionResult.Success
        val finished = sm.finishJourney(
            started.journey,
            finalOdometerKm = 1950.0,
            nowMillis = 2_000L
        ) as JourneyTransitionResult.Success
        assertEquals(950.0, finished.journey.distanceKm, 0.001)

        val corrected = sm.correctFinishedJourney(
            current = finished.journey,
            startOdometerKm = 193166.0,
            endOdometerKm = 193359.0
        ) as JourneyTransitionResult.Success
        assertEquals(193.0, corrected.journey.distanceKm, 0.001)
        assertEquals(JourneyStatus.FINISHED.name, corrected.journey.status)

        val stillAbsurd = sm.correctFinishedJourney(
            current = finished.journey,
            startOdometerKm = 0.0,
            endOdometerKm = 193166.0
        )
        assertTrue(stillAbsurd is JourneyTransitionResult.InvalidTransition)
    }

    @Test
    fun `avaliacao automatica rebaixa oferta com embarque acima do limite`() {
        val engine = RideEvaluationEngine()
        val config = RideEvaluationConfig(
            evaluationCriterion = EvaluationCriterion.AUTOMATIC,
            autoAcceptEnabled = true,
            robots = listOf(
                RobotConfig(
                    id = "robot_short",
                    name = "Robô 1",
                    enabled = true,
                    maxPickupKm = 2.0
                ),
                RobotConfig.longRidesDefault().copy(enabled = false)
            ),
            includeFuelCost = false,
            includeMaintenanceCost = false
        )
        val offer = ParsedRideOffer(
            platform = RidePlatform.RAPIDOC,
            fareBrl = 24.22,
            pickupDistanceKm = 2.9,
            tripDistanceKm = 7.4,
            durationMinutes = 19,
            originText = "Tv. da Paz, 952 - Primavera",
            destinationText = "Rua Neumayer Pereira de Souza Junior, 83"
        )
        val result = engine.evaluateOffer(
            offer = offer,
            config = config,
            fuelCostPerKmBrl = 0.0,
            maintenanceCostPerKmBrl = 0.0,
            dailyFixedCostPerRideBrl = 0.0,
            neighborhoodRules = emptyList(),
            referencePerKm = 2.0,
            referencePerHour = 50.0
        )

        // R$ 2,35/km e R$ 76,48/h são bons, mas o embarque de 2,9 km passa
        // do limite de 2,0 km: a nota cai para MÉDIA e o robô recusa.
        assertEquals(SemaphoreGrade.MEDIA, result.semaphoreGrade)
        assertFalse(result.autoAcceptApproved)
        assertTrue(result.classificationReason.contains("embarque", ignoreCase = true))
    }

    @Test
    fun `nota da lista acompanha o card e rebaixa por embarque acima do limite`() {
        val config = RideEvaluationConfig(
            evaluationCriterion = EvaluationCriterion.AUTOMATIC,
            robots = listOf(
                RobotConfig(
                    id = "robot_short",
                    name = "Robô 1",
                    enabled = true,
                    maxPickupKm = 2.0
                ),
                RobotConfig.longRidesDefault().copy(enabled = false)
            )
        )
        val ride = RideEntity(
            id = 1,
            driverId = "driver",
            platform = RidePlatform.RAPIDOC.name,
            grossAmount = 24.22,
            platformFeeAmount = 0.0,
            netPlatformAmount = 24.22,
            distanceKm = 7.4,
            durationMinutes = 19,
            pickupDistanceKm = 2.9,
            timestampMillis = System.currentTimeMillis(),
            estimatedNetProfitBrl = 14.31,
            destinationRisk = NeighborhoodRisk.BOM.name,
            qualityRating = SemaphoreGrade.BOA.name
        )

        val metrics = SmartRideAdvisor.metrics(ride, config, baseline = null)
        assertEquals(SemaphoreGrade.MEDIA, metrics.grade)
        assertEquals(2.35, metrics.perKm, 0.01)
        assertEquals(76.48, metrics.perHour, 0.01)
        assertTrue(metrics.reason.contains("embarque", ignoreCase = true))
    }

    @Test
    fun `indrive pickup distance uses tilde marker and not the suggestion chips`() {
        val parser = RideTextAndRouteParser()
        // Formato literal do card do inDrive (print de 07/12/2026, R$ 15).
        val nodes = listOf(
            "Online",
            "~570 m",
            "R$ 15",
            "Kel",
            "4.86",
            "(11)",
            "Agora mesmo",
            "A Avenida Transcontinental 1853",
            "(Riachuelo)",
            "B Rua Antônio Gomes de Amorim, 4393 (Ji-Paraná, RO)",
            "PIX",
            "Aceitar por R$ 15",
            "Ofereça sua tarifa",
            "R$ 17",
            "R$ 18",
            "Pular"
        )
        val offer = parser.parseNodes(nodes, "sinet.startup.inDriver")
        assertNotNull(offer)
        assertEquals(RidePlatform.INDRIVE, offer!!.platform)
        // "~570 m" é a distância de busca do passageiro, não a viagem.
        assertEquals(0.57, offer.pickupDistanceKm, 0.001)
        // A tarifa é o primeiro R$ do card, nunca os chips R$ 17 / R$ 18.
        assertEquals(15.0, offer.fareBrl, 0.01)
        // O inDrive não expõe a viagem como texto: fica 0 (não inventa).
        assertEquals(0.0, offer.tripDistanceKm, 0.001)
        assertTrue(offer.originText.contains("Avenida Transcontinental", ignoreCase = true))
        assertTrue(offer.destinationText.contains("Rua Antônio Gomes de Amorim", ignoreCase = true))
        // Sem tempo no card, o ETA é estimado.
        assertTrue(offer.etaEstimated)
    }

    @Test
    fun `indrive pickup with comma kilometers keeps passenger fare`() {
        val parser = RideTextAndRouteParser()
        // Print de 05/12: "~4,6 km" com vírgula decimal e oferta R$ 26.
        val nodes = listOf(
            "Online",
            "~4,6 km",
            "R$ 26",
            "stefani",
            "4.79",
            "(48)",
            "Agora mesmo",
            "A Avenida Padre Ângelo Cerri 488 (Casa Preta)",
            "B Rua Cedro, 1280 (Nova Brasília, Ji-Paraná - RO)"
        )
        val offer = parser.parseNodes(nodes, "sinet.startup.inDriver")
        assertNotNull(offer)
        assertEquals(4.6, offer!!.pickupDistanceKm, 0.01)
        assertEquals(26.0, offer.fareBrl, 0.01)
        assertEquals(0.0, offer.tripDistanceKm, 0.001)
        assertTrue(offer.originText.contains("Padre Ângelo Cerri"))
        assertTrue(offer.destinationText.contains("Rua Cedro"))
    }

    @Test
    fun `indrive map label becomes trip when exposed as text`() {
        val parser = RideTextAndRouteParser()
        val nodes = listOf(
            "Pedido de viagem",
            "9,0 km",
            "~570 m",
            "R$ 15",
            "Kel",
            "4.86",
            "(11)",
            "Agora mesmo",
            "A Avenida Transcontinental 1853",
            "(Riachuelo)",
            "B Rua Antônio Gomes de Amorim, 4393 (Ji-Paraná, RO)",
            "PIX"
        )
        val offer = parser.parseNodes(nodes, "sinet.startup.inDriver")
        assertNotNull(offer)
        assertEquals(0.57, offer!!.pickupDistanceKm, 0.001)
        // Etiqueta do mapa, quando o aparelho expõe, é a viagem.
        assertEquals(9.0, offer.tripDistanceKm, 0.01)
    }

    @Test
    fun `indrive offer without trip distance is evaluated as incomplete`() {
        val engine = RideEvaluationEngine()
        val offer = ParsedRideOffer(
            platform = RidePlatform.INDRIVE,
            fareBrl = 15.0,
            pickupDistanceKm = 0.634,
            tripDistanceKm = 0.0,
            durationMinutes = 1,
            originText = "Avenida Transcontinental 1853",
            destinationText = "Rua Antônio Gomes de Amorim, 4393"
        )
        val result = engine.evaluateOffer(
            offer = offer,
            config = RideEvaluationConfig(),
            fuelCostPerKmBrl = 0.60,
            maintenanceCostPerKmBrl = 0.10,
            dailyFixedCostPerRideBrl = 0.0,
            neighborhoodRules = emptyList(),
            fixedCostPerHourBrl = 0.0
        )
        // Sem viagem informada a avaliação é INCOMPLETA e a nota não passa
        // de MÉDIA: nunca mais R$ 23,66/km "EXTRAORDINÁRIA" sobre a busca.
        assertEquals(EvaluationDataQuality.INCOMPLETA, result.dataQuality)
        assertTrue(result.semaphoreGrade.ordinal <= SemaphoreGrade.MEDIA.ordinal)
    }

    @Test
    fun `card parcial ja sustenta o semaforo provisorio`() {
        val parser = RideTextAndRouteParser()
        // Card do inDrive ainda montando: só embarque e tarifa, sem endereços.
        // O card provisório precisa sair com isso; o resto chega depois.
        val nodes = listOf("Online", "~570 m", "R$ 15")
        val offer = parser.parseNodes(nodes, "sinet.startup.inDriver")
        assertNotNull(offer)
        assertEquals(0.57, offer!!.pickupDistanceKm, 0.001)
        assertEquals(15.0, offer.fareBrl, 0.01)
        assertTrue(offer.originText.isBlank())
        // O tempo é estimado (30 km/h) porque o card ainda não trouxe.
        assertTrue(offer.etaEstimated)
    }

    @Test
    fun `decisao completa parse mais avaliacao fica abaixo de 5ms`() {
        val parser = RideTextAndRouteParser()
        val engine = RideEvaluationEngine()
        val nodes = listOf(
            "Online",
            "~570 m",
            "R$ 15",
            "Kel",
            "4.86",
            "(11)",
            "Agora mesmo",
            "A Avenida Transcontinental 1853",
            "(Riachuelo)",
            "B Rua Antônio Gomes de Amorim, 4393 (Ji-Paraná, RO)",
            "PIX",
            "Aceitar por R$ 15",
            "Ofereça sua tarifa",
            "R$ 17",
            "R$ 18",
            "Pular"
        )
        val config = RideEvaluationConfig()

        // Aquece JIT/regex para medir regime permanente.
        repeat(30) {
            val offer = parser.parseNodes(nodes, "sinet.startup.inDriver")!!
            engine.evaluateOffer(offer, config, 0.60, 0.10, 0.0, emptyList(), 0.0)
        }
        val samplesMicros = mutableListOf<Long>()
        repeat(60) {
            val t0 = System.nanoTime()
            val offer = parser.parseNodes(nodes, "sinet.startup.inDriver")!!
            engine.evaluateOffer(offer, config, 0.60, 0.10, 0.0, emptyList(), 0.0)
            samplesMicros += (System.nanoTime() - t0) / 1_000L
        }
        val medianMicros = samplesMicros.sorted()[samplesMicros.size / 2]
        // A decisão inteira (parse + travas + nota) é submilissegundo em
        // regime: a latência do card nunca foi o cálculo, era o agendamento.
        assertTrue("mediana ${medianMicros}us acima do teto", medianMicros < 5_000L)
    }

    @Test
    fun `snapshot da conta preserva manutencao e configuracoes do robo`() {
        val moshi = com.squareup.moshi.Moshi.Builder()
            .add(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
            .build()
        val adapter = moshi.adapter(com.example.data.repository.AccountSnapshot::class.java)
        val snapshot = com.example.data.repository.AccountSnapshot(
            maintenanceItems = listOf(
                com.example.data.local.MaintenanceItemEntity(
                    driverId = "d1",
                    title = "Óleo do motor",
                    intervalKm = 10_000.0,
                    lastServiceOdometerKm = 42_000.0
                )
            ),
            maintenanceLogs = listOf(
                com.example.data.local.MaintenanceLogEntity(
                    driverId = "d1",
                    title = "Óleo do motor",
                    category = "GERAL",
                    odometerKm = 42_000.0,
                    costBrl = 180.0,
                    timestampMillis = 1_000L
                )
            ),
            config = RideEvaluationConfig(
                monitoredPlatforms = setOf("uber", "rapidocar"),
                robots = listOf(
                    RobotConfig(
                        id = "robot_short",
                        name = "Robô 1",
                        enabled = true,
                        useCustomFilters = true,
                        customMinPerKmBrl = 2.80
                    ),
                    RobotConfig.longRidesDefault().copy(enabled = false)
                )
            )
        )

        val back = adapter.fromJson(adapter.toJson(snapshot))!!
        assertEquals(1, back.maintenanceItems.size)
        assertEquals("Óleo do motor", back.maintenanceItems.first().title)
        assertEquals(1, back.maintenanceLogs.size)
        assertEquals(setOf("uber", "rapidocar"), back.config?.monitoredPlatforms)
        assertTrue(back.config?.robots?.firstOrNull()?.useCustomFilters == true)
        assertEquals(2.80, back.config?.robots?.firstOrNull()?.customMinPerKmBrl ?: 0.0, 0.001)

        // Snapshot antigo, sem os campos novos, continua desserializando.
        val legacy = adapter.fromJson("""{"schemaVersion":1,"journeys":[],"rides":[]}""")!!
        assertTrue(legacy.maintenanceItems.isEmpty())
        assertTrue(legacy.maintenanceLogs.isEmpty())
    }
}
