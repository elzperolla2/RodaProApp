package com.example

import com.example.data.local.RidePlatform
import com.example.data.local.VehicleProfileEntity
import com.example.data.local.VehiclePropulsionType
import com.example.data.repository.AccountSnapshot
import com.example.data.repository.hasBackupContent
import com.example.domain.financial.VehicleCostPreservation
import com.example.domain.rides.ParsedRideOffer
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RideEvaluationEngine
import com.example.domain.rides.SemaphoreGrade
import com.example.domain.rides.isGoodOfferGrade
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fase C: monitoramento, elétrico, custos, backup e trava de prejuízo. */
class FaseCProtecaoDadosTest {

    @Test
    fun `conjunto vazio antigo significa todas e desligar nao inverte`() {
        val legacy = RideEvaluationConfig(monitoredPlatforms = emptySet())
        assertTrue(legacy.isPlatformMonitored("uber"))
        assertTrue(legacy.isPlatformMonitored("99"))

        val uberOff = legacy.withPlatformMonitored("uber", enabled = false)
        assertFalse(uberOff.isPlatformMonitored("uber"))
        assertTrue(uberOff.isPlatformMonitored("99"))
        assertTrue(uberOff.isPlatformMonitored("indrive"))

        val backOn = uberOff.withPlatformMonitored("uber", enabled = true)
        assertTrue(backOn.isPlatformMonitored("uber"))
    }

    @Test
    fun `subconjunto legado continua valendo`() {
        val legacy = RideEvaluationConfig(monitoredPlatforms = setOf("uber"))
        assertTrue(legacy.isPlatformMonitored("uber"))
        assertFalse(legacy.isPlatformMonitored("99"))

        val with99 = legacy.withPlatformMonitored("99", enabled = true)
        assertTrue(with99.isPlatformMonitored("99"))
        assertTrue(with99.isPlatformMonitored("uber"))
    }

    @Test
    fun `eletrico reabre km por kwh e preserva combustao`() {
        val electric = VehicleProfileEntity(
            driverId = "d1",
            propulsionType = VehiclePropulsionType.ELECTRIC.name,
            referenceConsumptionKmPerL = 8.0,
            referenceEfficiencyKmPerKwh = 6.5
        )
        assertEquals(6.5, VehicleCostPreservation.initialConsumption(electric), 0.001)

        val combustion = electric.copy(propulsionType = VehiclePropulsionType.COMBUSTION.name)
        assertEquals(8.0, VehicleCostPreservation.initialConsumption(combustion), 0.001)
    }

    @Test
    fun `salvar custos nao zera detalhe do veiculo`() {
        val profile = VehicleProfileEntity(
            driverId = "d1",
            maintenanceCostPerKmBrl = 0.10,
            maintenanceMonthlyBrl = 300.0,
            tireCostPerKmBrl = 0.05,
            tiresYearlyBrl = 1800.0,
            depreciationPerKmBrl = 0.07,
            financingMonthlyBrl = 800.0,
            insuranceYearlyBrl = 2400.0,
            ipvaYearlyBrl = 1200.0,
            monthlyKm = 3000.0
        )
        // Rascunhos agregados como a tela monta: manutenção 300/3000,
        // pneus 1800/12/3000 + depreciação, fixo 800 + (2400+1200)/12.
        val resolved = VehicleCostPreservation.resolve(
            profile = profile,
            maintenancePerKmDraft = 0.10,
            tiresWearPerKmDraft = 0.05 + 0.07,
            fixedMonthlyDraft = 1100.0,
            estimatedMonthlyKm = 6240.0
        )
        assertEquals(300.0, resolved.maintenanceMonthlyBrl, 0.001)
        assertEquals(1800.0, resolved.tiresYearlyBrl, 0.001)
        assertEquals(0.07, resolved.depreciationPerKmBrl, 0.001)
        assertEquals(800.0, resolved.financingMonthlyBrl, 0.001)
        assertEquals(2400.0, resolved.insuranceYearlyBrl, 0.001)
        assertEquals(1200.0, resolved.ipvaYearlyBrl, 0.001)
        assertEquals(3000.0, resolved.monthlyKm, 0.001)
    }

    @Test
    fun `conta so com configuracao tem conteudo de backup`() {
        assertTrue(AccountSnapshot(config = RideEvaluationConfig(dailyGoalBrl = 321.0)).hasBackupContent())
        assertFalse(AccountSnapshot(config = null).hasBackupContent())
    }

    @Test
    fun `snapshot antigo v1 restaura com padrao seguro`() {
        val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter(AccountSnapshot::class.java)
        val fixtureV1 = """
            {"schemaVersion":1,"exportedAtMillis":1735689600000,
             "journeys":[],"rides":[],"fuelings":[],"expenses":[],
             "vehicleProfile":null,"neighborhoods":[],
             "maintenanceItems":[],"maintenanceLogs":[],
             "config":{"dailyGoalBrl":321.0,"monthlyGoalBrl":8346.0,
                       "autoAcceptEnabled":true,"maxPickupMinutes":7}}
        """.trimIndent()
        val restored = adapter.fromJson(fixtureV1)!!
        assertEquals(321.0, restored.config!!.dailyGoalBrl, 0.001)
        assertEquals(7, restored.config!!.maxPickupMinutes)
        assertTrue(restored.config!!.disabledPlatforms.isEmpty())
        // Regra de restauração: auto-aceite nunca religa sozinho.
        assertFalse(restored.config!!.copy(autoAcceptEnabled = false).autoAcceptEnabled)
    }

    @Test
    fun `snapshot novo com campo aditivo e tolerado por leitor antigo`() {
        val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
        val snapshot = AccountSnapshot(
            config = RideEvaluationConfig(
                dailyGoalBrl = 250.0,
                disabledPlatforms = setOf("uber")
            )
        )
        val json = moshi.adapter(AccountSnapshot::class.java).toJson(snapshot)
        assertTrue(json.contains("disabledPlatforms"))

        // Leitor "antigo": conhece só parte dos campos e ignora o resto.
        val old = moshi.adapter(OldSnapshotView::class.java).fromJson(json)!!
        assertEquals(250.0, old.config!!.dailyGoalBrl, 0.001)

        val back = moshi.adapter(AccountSnapshot::class.java).fromJson(json)!!
        assertEquals(setOf("uber"), back.config!!.disabledPlatforms)
    }

    @Test
    fun `prejuizo nunca vira boa mesmo com requirePositiveProfit desligado`() {
        val engine = RideEvaluationEngine()
        val offer = ParsedRideOffer(
            platform = RidePlatform.UBER,
            fareBrl = 35.0,
            pickupDistanceKm = 1.0,
            tripDistanceKm = 9.0,
            durationMinutes = 30,
            originText = "Rua A",
            destinationText = "Rua B"
        )
        listOf(true, false).forEach { requirePositive ->
            val result = engine.evaluateOffer(
                offer = offer,
                config = RideEvaluationConfig(requirePositiveProfit = requirePositive),
                fuelCostPerKmBrl = 4.0,
                maintenanceCostPerKmBrl = 0.10,
                dailyFixedCostPerRideBrl = 0.0,
                neighborhoodRules = emptyList()
            )
            assertTrue(result.estimatedNetProfitBrl < 0.0)
            assertFalse(
                "requirePositiveProfit=$requirePositive",
                isGoodOfferGrade(result.semaphoreGrade)
            )
            assertTrue(
                result.semaphoreGrade == SemaphoreGrade.RUIM ||
                    result.semaphoreGrade == SemaphoreGrade.CATASTROFE ||
                    result.semaphoreGrade == SemaphoreGrade.MEDIA
            )
        }
    }
}

/** Visão parcial de uma versão antiga do app, para o teste de compatibilidade. */
private data class OldConfigView(val dailyGoalBrl: Double = 0.0)

private data class OldSnapshotView(val config: OldConfigView? = null)
