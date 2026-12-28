package com.example

import com.example.data.local.RidePlatform
import com.example.data.local.VehicleProfileEntity
import com.example.domain.financial.FinancialEngine
import com.example.domain.rides.ParsedRideOffer
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RideEvaluationEngine
import com.example.domain.rides.RobotConfig
import com.example.domain.rides.RobotPlatformFilter
import com.example.domain.rides.SemaphoreGrade
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fases D+E, Parte 1 (domínio/dados/ViewModel): nota mínima do robô e da
 * regra por plataforma, JSON antigo sem o campo novo e dias trabalhados
 * com fonte única no motor financeiro.
 */
class FaseDEParte1Test {

    private val engine = RideEvaluationEngine()

    // R$ 2,36/km bruto: nota Média, mas passa nos limites numéricos do robô
    // padrão (R$/km, lucro/h, lucro, tarifa e embarque).
    private fun mediaOffer(): ParsedRideOffer = ParsedRideOffer(
        platform = RidePlatform.UBER,
        fareBrl = 23.60,
        pickupDistanceKm = 1.0,
        tripDistanceKm = 9.0,
        durationMinutes = 30,
        originText = "Rua A",
        destinationText = "Rua B"
    )

    private fun configWith(
        robot: RobotConfig = RobotConfig.shortRidesDefault(),
        platformFilters: Map<String, RobotPlatformFilter> = emptyMap()
    ): RideEvaluationConfig = RideEvaluationConfig(
        autoAcceptEnabled = true,
        robots = listOf(robot, RobotConfig.longRidesDefault().copy(enabled = false)),
        platformRobotFilters = platformFilters
    )

    private fun evaluate(config: RideEvaluationConfig) = engine.evaluateOffer(
        offer = mediaOffer(),
        config = config,
        fuelCostPerKmBrl = 0.60,
        maintenanceCostPerKmBrl = 0.10,
        dailyFixedCostPerRideBrl = 0.0,
        neighborhoodRules = emptyList()
    )

    @Test
    fun `sem trava de nota o aceite e identico ao comportamento anterior`() {
        val result = evaluate(configWith())
        assertEquals(SemaphoreGrade.MEDIA, result.semaphoreGrade)
        assertTrue(result.autoAcceptApproved)
    }

    @Test
    fun `nota minima do robo recusa abaixo e aceita igual`() {
        val strict = evaluate(
            configWith(robot = RobotConfig.shortRidesDefault().copy(minAcceptGrade = SemaphoreGrade.BOA))
        )
        assertFalse(strict.autoAcceptApproved)
        assertTrue(
            strict.autoAcceptReason,
            strict.autoAcceptReason.contains(
                "nota Média abaixo do mínimo deste robô (Boa)"
            )
        )

        val equal = evaluate(
            configWith(robot = RobotConfig.shortRidesDefault().copy(minAcceptGrade = SemaphoreGrade.MEDIA))
        )
        assertTrue(equal.autoAcceptApproved)
    }

    @Test
    fun `nota minima da regra por plataforma so vale com a regra ligada`() {
        val permissive = RobotPlatformFilter(
            enabled = true,
            maxPickupKm = 3.5,
            maxPickupMinutes = 10,
            minPerKmBrl = 2.0,
            minProfitBrl = 5.0,
            minGrade = SemaphoreGrade.BOA
        )
        val refused = evaluate(configWith(platformFilters = mapOf("uber" to permissive)))
        assertFalse(refused.autoAcceptApproved)
        assertTrue(
            refused.autoAcceptReason,
            refused.autoAcceptReason.contains(
                "nota Média abaixo do mínimo da regra desta plataforma (Boa)"
            )
        )

        val disabled = evaluate(
            configWith(platformFilters = mapOf("uber" to permissive.copy(enabled = false)))
        )
        assertTrue(disabled.autoAcceptApproved)
    }

    @Test
    fun `regra por plataforma substitui a nota minima do robo`() {
        // Plataforma manda: robô exigiria Excelente, a regra da plataforma
        // aceita Média — a corrida Média passa.
        val result = evaluate(
            configWith(
                robot = RobotConfig.shortRidesDefault().copy(minAcceptGrade = SemaphoreGrade.OTIMA),
                platformFilters = mapOf(
                    "uber" to RobotPlatformFilter(
                        enabled = true,
                        maxPickupKm = 3.5,
                        maxPickupMinutes = 10,
                        minPerKmBrl = 2.0,
                        minProfitBrl = 5.0,
                        minGrade = SemaphoreGrade.MEDIA
                    )
                )
            )
        )
        assertTrue(result.autoAcceptReason, result.autoAcceptApproved)
    }

    @Test
    fun `robots_json antigo sem minAcceptGrade le sem trava`() {
        val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
        val type = Types.newParameterizedType(List::class.java, RobotConfig::class.java)
        val adapter = moshi.adapter<List<RobotConfig>>(type)
        // Formato gravado antes das Fases D+E: sem o campo minAcceptGrade.
        val oldJson = """
            [{"id":"robot_short","name":"Robô 1 - Corridas Curtas","enabled":true,
              "minPerKmBrl":2.2,"minPerHourBrl":40.0,"minProfitBrl":5.0,
              "minFareBrl":10.0,"maxPickupKm":3.5,"maxPickupMinutes":10,
              "minPassengerRating":4.5,"blockBadNeighborhood":true,
              "blockUnknownNeighborhood":false,"requireCompleteOfferData":true,
              "requireExactCardRead":true,"useCustomFilters":false,
              "customMinPerKmBrl":2.5,"customMinPerHourBrl":45.0,
              "customMinProfitBrl":8.0,"customMaxPickupKm":2.0,
              "customMaxPickupMinutes":8}]
        """.trimIndent()
        val robots = adapter.fromJson(oldJson)!!
        assertEquals(1, robots.size)
        assertNull(robots[0].minAcceptGrade)
        // Múltiplos perfis: JSON antigo também não tem vínculo nem teto de
        // viagem — lê genérico (todas as plataformas) e sem teto.
        assertTrue(robots[0].platformIds.isEmpty())
        assertNull(robots[0].maxTripKm)

        // Ida e volta com trava e sem trava.
        val withGrade = listOf(
            RobotConfig.shortRidesDefault().copy(minAcceptGrade = SemaphoreGrade.BOA),
            RobotConfig.longRidesDefault()
        )
        val restored = adapter.fromJson(adapter.toJson(withGrade))!!
        assertEquals(SemaphoreGrade.BOA, restored[0].minAcceptGrade)
        assertNull(restored[1].minAcceptGrade)

        // Ida e volta dos campos aditivos de múltiplos perfis.
        val withBinding = listOf(
            RobotConfig.shortRidesDefault().copy(
                platformIds = setOf("uber"),
                maxTripKm = 12.0
            )
        )
        val restoredBinding = adapter.fromJson(adapter.toJson(withBinding))!!
        assertEquals(setOf("uber"), restoredBinding[0].platformIds)
        assertEquals(12.0, restoredBinding[0].maxTripKm!!, 0.001)
    }

    @Test
    fun `perfil vinculado ignora nota minima da regra global da plataforma`() {
        // Regra global exigiria Excelente; o perfil vinculado à Uber usa
        // só as regras dele (sem trava) e aprova a corrida Média.
        val result = evaluate(
            configWith(
                robot = RobotConfig.shortRidesDefault().copy(platformIds = setOf("uber")),
                platformFilters = mapOf(
                    "uber" to RobotPlatformFilter(
                        enabled = true,
                        maxPickupKm = 3.5,
                        maxPickupMinutes = 10,
                        minPerKmBrl = 2.0,
                        minProfitBrl = 5.0,
                        minGrade = SemaphoreGrade.OTIMA
                    )
                )
            )
        )
        assertTrue(result.autoAcceptReason, result.autoAcceptApproved)
    }

    @Test
    fun `custo fixo mensal usa dias da configuracao e nao o espelho do perfil`() {
        val financial = FinancialEngine()
        // Perfil legado: fixo diário R$ 10 e espelho workDaysPerMonth velho.
        val profile = VehicleProfileEntity(
            driverId = "driver",
            dailyFixedCostBrl = 10.0,
            workDaysPerMonth = 26
        )
        val config = RideEvaluationConfig(plannedWorkDaysPerMonth = 20, hoursWorkedPerDay = 8)
        assertEquals(200.0, financial.monthlyFixedCost(profile, config), 0.001)
        assertEquals(200.0 / (20.0 * 8.0), financial.fixedCostPerHour(profile, config), 0.001)

        // Trocar o espelho não muda nada: quem manda é a configuração.
        val otherMirror = profile.copy(workDaysPerMonth = 10)
        assertEquals(200.0, financial.monthlyFixedCost(otherMirror, config), 0.001)
    }
}
