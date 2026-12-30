package com.example

import android.content.Context
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.OverlayRobotConfigStore
import com.example.domain.rides.EvaluationCriterion
import com.example.domain.rides.OverlayRegistrationMode
import com.example.domain.rides.PlatformBotMode
import com.example.domain.rides.ProfitDisplayMode
import com.example.domain.rides.RobotConfig
import com.example.domain.rides.RobotPlatformFilter
import com.example.domain.rides.SemaphoreGrade
import com.example.domain.rides.SemaphoreOverlayStyle
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Fase C: ida e volta de todas as chaves persistidas (incluindo os 8 campos
 * que salvavam mas não relêem) e gravações concorrentes sem perda.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OverlayRobotConfigStoreTest {

    private fun store(): OverlayRobotConfigStore =
        OverlayRobotConfigStore(ApplicationProvider.getApplicationContext<Context>())

    @Test
    fun `round trip de todas as chaves com valores fora do padrao`() = runBlocking {
        val store = store()
        store.update {
            it.copy(
                overlayDurationSeconds = 40,
                overlayStyle = SemaphoreOverlayStyle.PAINEL_VELOCIMETRO,
                overlayOpacityPercent = 80,
                overlayPositionXPercent = 33,
                overlayPositionYPercent = 44,
                overlayScalePercent = 90,
                overlayShowPerKm = false,
                overlayShowPerHour = false,
                overlayShowProfit = false,
                overlayShowPerMinute = true,
                overlayVibrate = false,
                shortMaxKm = 7.0,
                longMinKm = 20.0,
                shortReferencePerKm = 2.9,
                shortReferencePerHour = 55.0,
                longReferencePerKm = 2.1,
                longReferencePerHour = 44.0,
                registrationMode = OverlayRegistrationMode.TAP_TO_REGISTER,
                profitDisplayMode = ProfitDisplayMode.PERCENTAGE,
                evaluationCriterion = EvaluationCriterion.PER_HOUR,
                includeFuelCost = false,
                includeMaintenanceCost = false,
                includeFixedCost = false,
                targetPerKmBrl = 2.40,
                goodPerKmBrl = 2.80,
                greatPerKmBrl = 3.40,
                extraordinaryPerKmBrl = 4.20,
                badPerKmBrl = 1.50,
                targetPerHourBrl = 52.0,
                dailyGoalBrl = 321.0,
                monthlyGoalBrl = 8346.0,
                plannedWorkDaysPerMonth = 22,
                enableGoalCarryover = false,
                useGpsJourneyTracking = false,
                autoAcceptEnabled = true,
                onlyGoodOffers = true,
                notificationQuietEnabled = false,
                notificationQuietStartHour = 23,
                notificationQuietEndHour = 6,
                targetProfitMarginPercent = 45.0,
                maxPickupMinutes = 7,
                estimatedTimeSpeedKmh = 42.0,
                minProfitPerRideBrl = 9.50,
                hoursWorkedPerDay = 11,
                otherVariableCostPerKmBrl = 0.35,
                platformFeePercent = 12.0,
                requirePositiveProfit = false,
                enforcePickupLimits = false,
                robots = listOf(
                    RobotConfig(
                        id = "robot_short",
                        name = "Robô 1 - Corridas Curtas",
                        enabled = true,
                        minPerKmBrl = 2.60,
                        minProfitBrl = 7.0,
                        minAcceptGrade = SemaphoreGrade.BOA,
                        platformIds = setOf("uber", "99"),
                        maxTripKm = 12.5
                    ),
                    RobotConfig(
                        id = "robot_long",
                        name = "Robô 2 - Corridas Longas",
                        enabled = false
                    )
                ),
                floatingBotBubbleEnabled = true,
                monitoredPlatforms = setOf("uber", "99"),
                disabledPlatforms = setOf("indrive"),
                platformModeOverrides = mapOf("uber" to PlatformBotMode.MANUAL),
                platformRobotFilters = mapOf(
                    "uber" to RobotPlatformFilter(enabled = true, minGrade = SemaphoreGrade.OTIMA)
                )
            )
        }

        val read = store.getCurrent()
        assertEquals(40, read.overlayDurationSeconds)
        assertEquals(SemaphoreOverlayStyle.PAINEL_VELOCIMETRO, read.overlayStyle)
        assertEquals(80, read.overlayOpacityPercent)
        assertEquals(33, read.overlayPositionXPercent)
        assertEquals(44, read.overlayPositionYPercent)
        assertEquals(90, read.overlayScalePercent)
        assertFalse(read.overlayShowPerKm)
        assertFalse(read.overlayShowPerHour)
        assertFalse(read.overlayShowProfit)
        assertTrue(read.overlayShowPerMinute)
        assertFalse(read.overlayVibrate)
        assertEquals(7.0, read.shortMaxKm, 0.001)
        assertEquals(20.0, read.longMinKm, 0.001)
        assertEquals(2.9, read.shortReferencePerKm, 0.001)
        assertEquals(55.0, read.shortReferencePerHour, 0.001)
        assertEquals(2.1, read.longReferencePerKm, 0.001)
        assertEquals(44.0, read.longReferencePerHour, 0.001)
        assertEquals(OverlayRegistrationMode.TAP_TO_REGISTER, read.registrationMode)
        assertEquals(ProfitDisplayMode.PERCENTAGE, read.profitDisplayMode)
        assertEquals(EvaluationCriterion.PER_HOUR, read.evaluationCriterion)
        assertFalse(read.includeFuelCost)
        assertFalse(read.includeMaintenanceCost)
        assertFalse(read.includeFixedCost)
        assertEquals(2.40, read.targetPerKmBrl, 0.001)
        assertEquals(2.80, read.goodPerKmBrl, 0.001)
        assertEquals(3.40, read.greatPerKmBrl, 0.001)
        assertEquals(4.20, read.extraordinaryPerKmBrl, 0.001)
        assertEquals(1.50, read.badPerKmBrl, 0.001)
        assertEquals(52.0, read.targetPerHourBrl, 0.001)
        assertEquals(321.0, read.dailyGoalBrl, 0.001)
        assertEquals(8346.0, read.monthlyGoalBrl, 0.001)
        assertEquals(22, read.plannedWorkDaysPerMonth)
        assertFalse(read.enableGoalCarryover)
        assertFalse(read.useGpsJourneyTracking)
        assertTrue(read.autoAcceptEnabled)
        assertTrue(read.onlyGoodOffers)
        assertFalse(read.notificationQuietEnabled)
        assertEquals(23, read.notificationQuietStartHour)
        assertEquals(6, read.notificationQuietEndHour)
        assertEquals(45.0, read.targetProfitMarginPercent, 0.001)
        // Os 8 campos da Fase C:
        assertEquals(7, read.maxPickupMinutes)
        assertEquals(42.0, read.estimatedTimeSpeedKmh, 0.001)
        assertEquals(9.50, read.minProfitPerRideBrl, 0.001)
        assertEquals(11, read.hoursWorkedPerDay)
        assertEquals(0.35, read.otherVariableCostPerKmBrl, 0.001)
        assertEquals(12.0, read.platformFeePercent, 0.001)
        assertFalse(read.requirePositiveProfit)
        assertFalse(read.enforcePickupLimits)
        // Múltiplos perfis: os dois persistem, com vínculo e teto de viagem.
        assertEquals(2, read.robots.size)
        assertEquals(2.60, read.robots[0].minPerKmBrl, 0.001)
        assertEquals(SemaphoreGrade.BOA, read.robots[0].minAcceptGrade)
        assertEquals(setOf("uber", "99"), read.robots[0].platformIds)
        assertEquals(12.5, read.robots[0].maxTripKm!!, 0.001)
        assertEquals("robot_long", read.robots[1].id)
        assertFalse(read.robots[1].enabled)
        assertTrue(read.robots[1].platformIds.isEmpty())
        assertTrue(read.robots[1].maxTripKm == null)
        // min_profit_per_ride é do grupo 2 (9,50), não o lucro do robô (7,0):
        // a gravação dupla legada não pode sobrescrever.
        assertEquals(9.50, read.minProfitPerRideBrl, 0.001)
        assertTrue(read.floatingBotBubbleEnabled)
        assertEquals(setOf("uber", "99"), read.monitoredPlatforms)
        assertEquals(setOf("indrive"), read.disabledPlatforms)
        assertFalse(read.isPlatformMonitored("indrive"))
        assertEquals(PlatformBotMode.MANUAL, read.platformModeOverrides["uber"])
        assertTrue(read.platformRobotFilters["uber"]!!.enabled)
        assertEquals(SemaphoreGrade.OTIMA, read.platformRobotFilters["uber"]!!.minGrade)
    }

    @Test
    fun `gravacoes concorrentes nao se sobrescrevem nem revertem painel`() = runBlocking {
        val store = store()
        store.setAdminScreenCaptureAuthorized(false)
        store.update { it.copy(dailyGoalBrl = 200.0, monthlyGoalBrl = 5200.0) }

        // Painel libera captura ao mesmo tempo em que o motorista ajusta metas.
        listOf(
            async { store.setAdminScreenCaptureAuthorized(true) },
            async { store.update { it.copy(dailyGoalBrl = 333.0) } },
            async { store.update { it.copy(monthlyGoalBrl = 7777.0) } },
            async { store.update { it.copy(maxPickupMinutes = 9) } }
        ).awaitAll()

        val read = store.getCurrent()
        assertEquals(333.0, read.dailyGoalBrl, 0.001)
        assertEquals(7777.0, read.monthlyGoalBrl, 0.001)
        assertEquals(9, read.maxPickupMinutes)
        // Em build DEV a leitura força true; em prod vale o que o painel gravou.
        assertTrue(read.adminScreenCaptureAuthorized)
    }

    @Test
    fun `extraordinaria ausente le 3_50 e coage entre ideal e 50`() = runBlocking {
        val store = store()
        // Instalação sem a chave nova: padrão 3,50. Leitura direta das
        // Preferences porque o DataStore é compartilhado entre os testes.
        assertEquals(3.50, store.parsePreferences(emptyPreferences()).extraordinaryPerKmBrl, 0.001)
        // Coerção de leitura: abaixo do Ideal sobe, acima do teto desce.
        assertEquals(
            3.00,
            store.parsePreferences(
                preferencesOf(
                    doublePreferencesKey("great_per_km") to 3.00,
                    doublePreferencesKey("extraordinary_per_km") to 2.00
                )
            ).extraordinaryPerKmBrl,
            0.001
        )
        assertEquals(
            50.0,
            store.parsePreferences(
                preferencesOf(doublePreferencesKey("extraordinary_per_km") to 99.0)
            ).extraordinaryPerKmBrl,
            0.001
        )
        // Tamanho salvo 40 lê 55 já na leitura das Preferences (faixa atual: 55..135).
        assertEquals(
            55,
            store.parsePreferences(
                preferencesOf(intPreferencesKey("overlay_scale_percent") to 40)
            ).overlayScalePercent
        )

        // Abaixo do Ideal (3,00): sobe para o Ideal.
        store.update { it.copy(greatPerKmBrl = 3.00, extraordinaryPerKmBrl = 2.00) }
        assertEquals(3.00, store.getCurrent().extraordinaryPerKmBrl, 0.001)

        // Acima do teto: desce para 50.
        store.update { it.copy(extraordinaryPerKmBrl = 99.0) }
        assertEquals(50.0, store.getCurrent().extraordinaryPerKmBrl, 0.001)
    }

    @Test
    fun `tamanho do cartao salvo fora de 55_135 e coagido`() = runBlocking {
        val store = store()
        store.update { it.copy(overlayScalePercent = 40) }
        assertEquals(55, store.getCurrent().overlayScalePercent)

        store.update { it.copy(overlayScalePercent = 54) }
        assertEquals(55, store.getCurrent().overlayScalePercent)

        store.update { it.copy(overlayScalePercent = 200) }
        assertEquals(135, store.getCurrent().overlayScalePercent)
    }

    @Test
    fun `robots_json antigo e saneamento de leitura dos perfis`() {
        val store = store()
        // Backup/JSON anterior aos múltiplos perfis: sem platformIds e sem
        // maxTripKm, os dois perfis leem genéricos e sem teto.
        val oldJson = """
            [{"id":"robot_short","name":"Robô 1 - Corridas Curtas","enabled":true},
             {"id":"robot_long","name":"Robô 2 - Corridas Longas","enabled":false}]
        """.trimIndent()
        val migrated = store.parsePreferences(
            preferencesOf(stringPreferencesKey("robots_json") to oldJson)
        ).robots
        assertEquals(2, migrated.size)
        assertEquals("robot_long", migrated[1].id)
        assertFalse(migrated[1].enabled)
        migrated.forEach { robot ->
            assertTrue(robot.platformIds.isEmpty())
            assertTrue(robot.maxTripKm == null)
        }

        // Saneamento: id repetido não descarta perfil, nome vazio ganha
        // nome, vínculo é canonicalizado e teto inválido vira sem teto.
        val dirtyJson = """
            [{"id":"a","name":"Um","enabled":true,"platformIds":["UBER","uber"],
              "maxTripKm":10.0},
             {"id":"a","name":"","enabled":false,"maxTripKm":-2.0}]
        """.trimIndent()
        val clean = store.parsePreferences(
            preferencesOf(stringPreferencesKey("robots_json") to dirtyJson)
        ).robots
        assertEquals(2, clean.size)
        assertEquals(2, clean.map { it.id }.toSet().size)
        assertEquals(setOf("uber"), clean[0].platformIds)
        assertEquals(10.0, clean[0].maxTripKm!!, 0.001)
        assertTrue(clean[1].name.isNotBlank())
        assertTrue(clean[1].maxTripKm == null)

    }
}
