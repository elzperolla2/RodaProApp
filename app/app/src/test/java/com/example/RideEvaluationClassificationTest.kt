package com.example

import com.example.data.local.RideEntity
import com.example.data.local.RidePlatform
import com.example.data.local.VehicleProfileEntity
import com.example.data.repository.AccountSnapshot
import com.example.domain.financial.FinancialEngine
import com.example.domain.financial.VehicleIndicators
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.example.domain.rides.EvaluationDataQuality
import com.example.domain.rides.ParsedRideOffer
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RobotConfig
import com.example.domain.rides.RideEvaluationEngine
import com.example.domain.rides.SemaphoreGrade
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Travas do motor de avaliação: valor bruto por km é piso, não a nota inteira. */
class RideEvaluationClassificationTest {

    private val engine = RideEvaluationEngine()

    private fun offerAt(
        ratePerKm: Double,
        totalKm: Double = 10.0,
        pickupKm: Double = 1.0,
        durationMinutes: Int = 30
    ): ParsedRideOffer = ParsedRideOffer(
        platform = RidePlatform.UBER,
        fareBrl = ratePerKm * totalKm,
        pickupDistanceKm = pickupKm,
        tripDistanceKm = (totalKm - pickupKm).coerceAtLeast(0.0),
        durationMinutes = durationMinutes,
        originText = "Rua A",
        destinationText = "Rua B"
    )

    private fun evaluate(
        offer: ParsedRideOffer,
        config: RideEvaluationConfig = RideEvaluationConfig(),
        fuelPerKm: Double = 0.60,
        maintenancePerKm: Double = 0.10,
        fixedPerHour: Double = 0.0
    ) = engine.evaluateOffer(
        offer = offer,
        config = config,
        fuelCostPerKmBrl = fuelPerKm,
        maintenanceCostPerKmBrl = maintenancePerKm,
        dailyFixedCostPerRideBrl = 0.0,
        neighborhoodRules = emptyList(),
        fixedCostPerHourBrl = fixedPerHour
    )

    @Test
    fun `faixas de valor bruto por km seguem a regua configurada`() {
        val cases = listOf(
            1.37 to SemaphoreGrade.RUIM,
            1.67 to SemaphoreGrade.RUIM,
            1.87 to SemaphoreGrade.RUIM,
            2.05 to SemaphoreGrade.RUIM,
            2.36 to SemaphoreGrade.MEDIA,
            2.80 to SemaphoreGrade.BOA,
            3.50 to SemaphoreGrade.EXTRAORDINARIA
        )
        cases.forEach { (rate, expected) ->
            val result = evaluate(offerAt(rate))
            assertEquals("R$ $rate/km", expected, result.semaphoreGrade)
        }
    }

    @Test
    fun `corrida de 1_37 por km nao vira boa nem com ganho por hora alto`() {
        // 10 km em 5 min: o R$/h fica altíssimo, mas a trava do valor bruto
        // por km continua impedindo BOA/ÓTIMA.
        val result = evaluate(offerAt(1.37, durationMinutes = 5))
        assertEquals(SemaphoreGrade.RUIM, result.semaphoreGrade)
        assertTrue(result.rentabilityScore < 100)
        assertTrue(result.classificationReason.contains("abaixo do mínimo", ignoreCase = true))
    }

    @Test
    fun `valor por km usa embarque mais viagem e nao apenas a perna da viagem`() {
        val offer = ParsedRideOffer(
            platform = RidePlatform.UBER,
            fareBrl = 20.0,
            pickupDistanceKm = 5.0,
            tripDistanceKm = 5.0,
            durationMinutes = 30,
            originText = "Rua A",
            destinationText = "Rua B"
        )
        val result = evaluate(offer)
        assertEquals(10.0, result.totalDistanceKm, 0.001)
        assertEquals(2.0, result.grossPerKmBrl, 0.001)
        assertEquals(SemaphoreGrade.RUIM, result.semaphoreGrade)
    }

    @Test
    fun `prejuizo nunca pode ser boa ou otima`() {
        // R$ 3,00/km bruto, mas custo fixo altíssimo gera prejuízo.
        val result = evaluate(
            offerAt(3.00),
            config = RideEvaluationConfig(includeFixedCost = true),
            fixedPerHour = 200.0
        )
        assertTrue(result.estimatedNetProfitBrl < 0.0)
        assertEquals(SemaphoreGrade.CATASTROFE, result.semaphoreGrade)
    }

    @Test
    fun `embarque acima do limite rebaixa a classificacao`() {
        val result = evaluate(offerAt(3.50, totalKm = 10.0, pickupKm = 4.0))
        assertEquals(SemaphoreGrade.MEDIA, result.semaphoreGrade)
    }

    @Test
    fun `embarque muito distante nao derruba corrida excelente para ruim`() {
        // Caso real: R$ 54,30 a R$ 5,43/km com embarque longo aparecia RUIM 91.
        // Embarque distante rebaixa no máximo para MÉDIA; quem barra é a regra do robô.
        val result = evaluate(offerAt(3.50, totalKm = 10.0, pickupKm = 6.0))
        assertEquals(SemaphoreGrade.MEDIA, result.semaphoreGrade)
    }

    @Test
    fun `corrida curta com lucro abaixo do minimo mas por hora alto nao vira media`() {
        // Caso real: R$ 11,70 a R$ 4,45/km (lucro ~R$ 10) aparecia MÉDIA só pelo
        // lucro absoluto abaixo do mínimo, mesmo com ganho/hora altíssimo.
        val result = evaluate(
            offerAt(4.45, totalKm = 2.63, pickupKm = 0.9),
            config = RideEvaluationConfig(minProfitPerRideBrl = 15.0)
        )
        assertTrue(result.semaphoreGrade >= SemaphoreGrade.BOA)
    }

    @Test
    fun `embarque nao lido nao rebaixa corrida excelente para media`() {
        // Caso real: Rapidocar R$ 50,02, 16,4 km, embarque 0,0 km (não lido),
        // score 94 e margem 74% aparecia MÉDIA só pela trava de dado incompleto.
        val offer = ParsedRideOffer(
            platform = RidePlatform.RAPIDOC,
            fareBrl = 50.02,
            pickupDistanceKm = 0.0,
            tripDistanceKm = 16.4,
            durationMinutes = 20,
            originText = "Rua A",
            destinationText = "Rua B"
        )
        val result = evaluate(offer)
        assertTrue(result.semaphoreGrade >= SemaphoreGrade.OTIMA)
    }

    @Test
    fun `dados incompletos sao identificados e nao recebem nota alta`() {
        val offer = ParsedRideOffer(
            platform = RidePlatform.UBER,
            fareBrl = 30.0,
            pickupDistanceKm = 0.0,
            tripDistanceKm = 0.0,
            durationMinutes = 0,
            originText = "",
            destinationText = ""
        )
        val result = evaluate(offer)
        assertEquals(EvaluationDataQuality.INCOMPLETA, result.dataQuality)
        assertTrue(result.semaphoreGrade != SemaphoreGrade.OTIMA)
        assertTrue(result.semaphoreGrade != SemaphoreGrade.EXTRAORDINARIA)
        assertTrue(result.classificationReason.contains("incompletos", ignoreCase = true))
    }

    @Test
    fun `oferta boa mas com taxa de plataforma continua lucrativa sem descontar duas vezes`() {
        val result = evaluate(offerAt(3.50), config = RideEvaluationConfig(platformFeePercent = 0.0))
        assertTrue(result.estimatedNetProfitBrl > 0.0)
        assertEquals(0.0, result.platformFeeBrl, 0.001)
        assertEquals(SemaphoreGrade.EXTRAORDINARIA, result.semaphoreGrade)
    }

    @Test
    fun `custo fixo por hora rateia mensal por dias e horas`() {
        val profile = VehicleProfileEntity(
            driverId = "driver",
            financingMonthlyBrl = 520.0,
            insuranceYearlyBrl = 1200.0,
            ipvaYearlyBrl = 0.0,
            workDaysPerMonth = 26
        )
        val config = RideEvaluationConfig(plannedWorkDaysPerMonth = 26, hoursWorkedPerDay = 8)
        val expected = (520.0 + 1200.0 / 12.0) / (26.0 * 8.0)
        assertEquals(expected, FinancialEngine().fixedCostPerHour(profile, config), 0.001)
    }

    @Test
    fun `outros custos variaveis entram uma unica vez no custo por km`() {
        val indicators = VehicleIndicators(
            averageConsumptionKmPerL = 8.0,
            estimatedAutonomyKm = 400.0,
            costPerKmBrl = 0.87,
            latestFuelPricePerL = 5.60,
            dataOriginLabel = null,
            fuelCostPerKmBrl = 0.70,
            maintenanceCostPerKmBrl = 0.10,
            tireCostPerKmBrl = 0.05,
            depreciationPerKmBrl = 0.02
        )
        val config = RideEvaluationConfig(
            includeFuelCost = true,
            includeMaintenanceCost = true,
            otherVariableCostPerKmBrl = 0.03
        )
        assertEquals(0.90, FinancialEngine().resolveCostPerKm(indicators, config), 0.001)
    }

    @Test
    fun `filtro so corridas boas inclui extraordinaria`() {
        assertTrue(com.example.domain.rides.isGoodOfferGrade(SemaphoreGrade.BOA))
        assertTrue(com.example.domain.rides.isGoodOfferGrade(SemaphoreGrade.OTIMA))
        assertTrue(com.example.domain.rides.isGoodOfferGrade(SemaphoreGrade.EXTRAORDINARIA))
        assertFalse(com.example.domain.rides.isGoodOfferGrade(SemaphoreGrade.MEDIA))
        assertFalse(com.example.domain.rides.isGoodOfferGrade(SemaphoreGrade.RUIM))
        assertFalse(com.example.domain.rides.isGoodOfferGrade(SemaphoreGrade.CATASTROFE))
    }

    @Test
    fun `filtros proprios do robo podem ser mais rigidos que a central`() {
        val base = RideEvaluationConfig(
            autoAcceptEnabled = true,
            robots = listOf(
                RobotConfig(
                    id = "robot_short",
                    name = "Robô 1 - Corridas Curtas",
                    enabled = true,
                    minPassengerRating = 4.50,
                    blockUnknownNeighborhood = false,
                    requireCompleteOfferData = false
                ),
                RobotConfig.longRidesDefault().copy(enabled = false)
            )
        )
        val central = evaluate(offerAt(3.50), config = base)
        assertTrue(central.autoAcceptApproved)

        val strict = evaluate(
            offerAt(3.50),
            config = base.copy(
                robots = base.robots.map { it.copy(
                    useCustomFilters = true,
                    customMinProfitBrl = 100.0
                )}
            )
        )
        assertFalse(strict.autoAcceptApproved)
        assertTrue(strict.autoAcceptReason.contains("lucro", ignoreCase = true))
    }

    @Test
    fun `regra por plataforma sobrescreve apenas o aceite daquela plataforma`() {
        val base = RideEvaluationConfig(
            autoAcceptEnabled = true,
            robots = listOf(
                RobotConfig(
                    id = "robot_short",
                    name = "Robô 1 - Corridas Curtas",
                    enabled = true,
                    minPassengerRating = 4.50,
                    blockUnknownNeighborhood = false,
                    requireCompleteOfferData = false
                ),
                RobotConfig.longRidesDefault().copy(enabled = false)
            )
        )
        val uberStrict = evaluate(
            offerAt(3.50),
            config = base.copy(
                platformRobotFilters = mapOf(
                    "uber" to com.example.domain.rides.RobotPlatformFilter(
                        enabled = true,
                        minProfitBrl = 100.0
                    )
                )
            )
        )
        assertFalse(uberStrict.autoAcceptApproved)

        val rapidocar = evaluate(
            offerAt(3.50).copy(platform = RidePlatform.RAPIDOC),
            config = base.copy(
                platformRobotFilters = mapOf(
                    "uber" to com.example.domain.rides.RobotPlatformFilter(
                        enabled = true,
                        minProfitBrl = 100.0
                    )
                )
            )
        )
        assertTrue(rapidocar.autoAcceptApproved)
    }

    @Test
    fun `embarque nao lido nao recusa corrida boa (card carregando devagar)`() {
        // Simula o card que aparece antes de ler o deslocamento: embarque 0,0 km,
        // viagem 1,8 km, R$ 6,11/km, lucro alto. Antes da correção, o robô recusava
        // com "não foi possível ler o deslocamento até o passageiro."
        val offer = ParsedRideOffer(
            platform = RidePlatform.UBER,
            fareBrl = 10.99,
            pickupDistanceKm = 0.0,
            tripDistanceKm = 1.8,
            durationMinutes = 4,
            originText = "R. Calama, 1188 - Jotão",
            destinationText = "AmorSaúde Ji-Paraná"
        )
        val config = RideEvaluationConfig(
            autoAcceptEnabled = true,
            minProfitPerRideBrl = 5.0,
            targetPerKmBrl = 2.20,
            goodPerKmBrl = 2.50,
            greatPerKmBrl = 3.00,
            targetPerHourBrl = 40.0,
            robots = listOf(
                RobotConfig(
                    id = "robot_short",
                    name = "Robô 1 - Corridas Curtas",
                    enabled = true,
                    minPassengerRating = 4.50,
                    blockUnknownNeighborhood = false,
                    requireCompleteOfferData = false
                ),
                RobotConfig.longRidesDefault().copy(enabled = false)
            )
        )
        val result = evaluate(offer, config = config)
        assertTrue(result.autoAcceptApproved)
        assertFalse(result.autoAcceptReason.contains("deslocamento", ignoreCase = true))
        assertFalse(result.autoAcceptReason.contains("embarque", ignoreCase = true))
    }

    @Test
    fun `resposta de backup do servidor preserva snapshot como objeto`() {
        val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
        val dto = moshi.adapter(com.example.core.network.BackupResponseDto::class.java).fromJson(
            """{"schemaVersion":1,"reason":"ride","snapshot":{"rides":[],"journeys":[]}}"""
        )
        assertTrue(dto?.snapshot is Map<*, *>)
    }

    @Test
    fun `snapshot da conta serializa e devolve corridas registradas`() {
        val ride = RideEntity(
            id = 7,
            driverId = "driver",
            platform = RidePlatform.UBER.name,
            grossAmount = 20.0,
            platformFeeAmount = 0.0,
            netPlatformAmount = 20.0,
            distanceKm = 5.0,
            durationMinutes = 15,
            pickupDistanceKm = 1.0,
            timestampMillis = 1_000L,
            estimatedCostBrl = 4.0,
            estimatedNetProfitBrl = 16.0,
            rideState = "REGISTRADA"
        )
        val snapshot = AccountSnapshot(rides = listOf(ride), config = RideEvaluationConfig())
        val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter(AccountSnapshot::class.java)
        val restored = adapter.fromJson(adapter.toJson(snapshot))
        assertEquals(1, restored?.rides?.size)
        assertEquals(7L, restored?.rides?.first()?.id)
        assertEquals(
            RideEvaluationConfig().robotMinAcceptGrade,
            restored?.config?.robotMinAcceptGrade
        )
    }

    @Test
    fun `auto aceite rejeita corrida barata`() {
        val result = evaluate(
            offerAt(1.67),
            config = RideEvaluationConfig(
                autoAcceptEnabled = true,
                targetPerKmBrl = 2.20,
                goodPerKmBrl = 2.50,
                greatPerKmBrl = 3.00,
                targetPerHourBrl = 40.0,
                minProfitPerRideBrl = 5.0
            )
        )
        assertFalse(result.autoAcceptApproved)
        assertTrue(result.autoAcceptReason.contains("abaixo", ignoreCase = true))
    }
}
