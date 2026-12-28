package com.example

import com.example.data.local.ExpenseEntity
import com.example.data.local.FuelingEntity
import com.example.data.local.JourneyEntity
import com.example.data.local.RideEntity
import com.example.data.local.VehicleProfileEntity
import com.example.domain.financial.FinanceDashboardAggregator
import com.example.domain.financial.FinancePeriodFilter
import com.example.domain.financial.FinancialEngine
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RideRecordState
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Dashboard financeiro: janelas, agregação delegada ao motor, variação,
 * tempo ativo e paridade com [FinancialEngine.calculatePeriodMetrics].
 * "Agora" fixo: 28/12/2026 às 15h (horário local do aparelho de teste).
 */
class FinanceDashboardAggregatorTest {

    private val engine = FinancialEngine()
    private val aggregator = FinanceDashboardAggregator(engine)
    private val now = ts(day = 28, hour = 15)

    private fun ts(day: Int, hour: Int = 12, minute: Int = 0, month: Int = Calendar.DECEMBER): Long =
        Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun ride(
        timestampMillis: Long,
        gross: Double = 120.0,
        net: Double = 100.0,
        distanceKm: Double = 0.0,
        state: String = RideRecordState.REGISTRADA.name
    ) = RideEntity(
        driverId = "driver-1",
        platform = "UBER",
        grossAmount = gross,
        platformFeeAmount = gross - net,
        netPlatformAmount = net,
        distanceKm = distanceKm,
        durationMinutes = 30,
        timestampMillis = timestampMillis,
        rideState = state
    )

    private fun journey(
        startedAtMillis: Long,
        endedAtMillis: Long? = null,
        totalPausedMillis: Long = 0L,
        pausedAtMillis: Long? = null,
        fixedDailyCostBrl: Double = 0.0,
        distanceKm: Double = 0.0
    ) = JourneyEntity(
        driverId = "driver-1",
        status = if (endedAtMillis == null) "ACTIVE" else "FINISHED",
        startOdometerKm = 10_000.0,
        startedAtMillis = startedAtMillis,
        pausedAtMillis = pausedAtMillis,
        totalPausedMillis = totalPausedMillis,
        endedAtMillis = endedAtMillis,
        distanceKm = distanceKm,
        fixedDailyCostBrl = fixedDailyCostBrl
    )

    private fun expense(timestampMillis: Long, amountBrl: Double) = ExpenseEntity(
        driverId = "driver-1",
        amountBrl = amountBrl,
        timestampMillis = timestampMillis
    )

    private fun aggregate(
        period: FinancePeriodFilter,
        rides: List<RideEntity> = emptyList(),
        journeys: List<JourneyEntity> = emptyList(),
        fuelings: List<FuelingEntity> = emptyList(),
        vehicleProfile: VehicleProfileEntity? = null,
        config: RideEvaluationConfig? = RideEvaluationConfig(),
        expenses: List<ExpenseEntity> = emptyList()
    ) = aggregator.aggregate(
        period = period,
        rides = rides,
        journeys = journeys,
        fuelings = fuelings,
        vehicleProfile = vehicleProfile,
        costConfig = config,
        expenses = expenses,
        nowMillis = now
    )

    @Test
    fun `janelas de todos os periodos e comparacoes`() {
        val hoje = aggregator.windowFor(FinancePeriodFilter.HOJE, now)
        assertEquals(ts(28, 0), hoje.startMillis)
        assertEquals(now, hoje.engineNowMillis)
        assertEquals(1, hoje.daysCount)
        assertEquals(ts(27, 0), hoje.previousStartMillis)
        assertEquals(ts(28, 0), hoje.previousEngineNowMillis)
        assertEquals("ontem (dia inteiro)", hoje.previousLabel)

        val ontem = aggregator.windowFor(FinancePeriodFilter.ONTEM, now)
        assertEquals(ts(27, 0), ontem.startMillis)
        assertEquals(ts(28, 0), ontem.engineNowMillis)
        assertEquals(ts(26, 0), ontem.previousStartMillis)
        assertEquals("anteontem", ontem.previousLabel)

        val anteontem = aggregator.windowFor(FinancePeriodFilter.ANTEONTEM, now)
        assertEquals(ts(26, 0), anteontem.startMillis)
        assertEquals(ts(25, 0), anteontem.previousStartMillis)
        assertTrue(anteontem.previousLabel.contains("25/12"))

        val tres = aggregator.windowFor(FinancePeriodFilter.ULTIMOS_3_DIAS, now)
        assertEquals(ts(26, 0), tres.startMillis)
        assertEquals(3, tres.daysCount)
        assertEquals(ts(23, 0), tres.previousStartMillis)
        assertEquals(ts(26, 0), tres.previousEndExclusiveMillis)

        val sete = aggregator.windowFor(FinancePeriodFilter.ULTIMOS_7_DIAS, now)
        assertEquals(ts(22, 0), sete.startMillis)
        assertEquals(7, sete.daysCount)
        assertEquals(ts(15, 0), sete.previousStartMillis)
        assertEquals(ts(22, 0), sete.previousEndExclusiveMillis)

        val mes = aggregator.windowFor(FinancePeriodFilter.MES_ATUAL, now)
        assertEquals(ts(1, 0), mes.startMillis)
        assertEquals(28, mes.daysCount)
        assertEquals(ts(1, 0, month = Calendar.NOVEMBER), mes.previousStartMillis)
        assertEquals(ts(28, 15, month = Calendar.NOVEMBER), mes.previousEngineNowMillis)
    }

    @Test
    fun `hoje agrega so dados reais e compara com ontem inteiro`() {
        // Abastecimento antigo (fora da janela) alimenta o custo por km
        // (R$ 6,00/L a 10 km/L = R$ 0,60/km), mas os R$ 999 pagos NÃO
        // entram como caixa do período.
        val profile = VehicleProfileEntity(
            driverId = "driver-1",
            referenceConsumptionKmPerL = 10.0,
            fuelPricePerLiterBrl = 0.0
        )
        val fueling = FuelingEntity(
            driverId = "driver-1",
            liters = 166.5,
            totalPaid = 999.0,
            pricePerLiter = 6.0,
            timestampMillis = ts(20, 10, month = Calendar.NOVEMBER)
        )
        val summary = aggregate(
            period = FinancePeriodFilter.HOJE,
            rides = listOf(
                ride(ts(28, 10), gross = 120.0, net = 100.0, distanceKm = 50.0),
                // Tocada nunca entra.
                ride(
                    ts(28, 11), gross = 500.0, net = 450.0, distanceKm = 80.0,
                    state = RideRecordState.TOCADA.name
                ),
                // Ontem inteiro é a base da variação.
                ride(ts(27, 20), gross = 60.0, net = 50.0, distanceKm = 0.0)
            ),
            fuelings = listOf(fueling),
            vehicleProfile = profile,
            expenses = listOf(expense(ts(28, 9), 10.0))
        )

        assertTrue(summary.hasActivity)
        assertEquals(120.0, summary.grossRevenueBrl, 0.001)
        assertEquals(100.0, summary.netRideEarningsBrl, 0.001)
        assertEquals(1, summary.ridesCount)
        assertEquals(50.0, summary.distanceKm, 0.001)
        // Variável 0,60 x 50 km = 30; gasto extra 10; total 40.
        assertEquals(30.0, summary.variableCostsBrl, 0.001)
        assertEquals(10.0, summary.extraExpensesBrl, 0.001)
        assertEquals(0.0, summary.fixedCostsBrl, 0.001)
        assertEquals(40.0, summary.totalCostsBrl, 0.001)
        assertEquals(
            summary.totalCostsBrl,
            summary.variableCostsBrl + summary.fixedCostsBrl + summary.extraExpensesBrl,
            0.001
        )
        assertEquals(60.0, summary.realNetProfitBrl, 0.001)
        assertEquals(50.0, summary.previousRealNetProfitBrl, 0.001)
        assertEquals(20.0, summary.variationPercent!!, 0.001)
        assertEquals(1.2, summary.profitPerKmBrl!!, 0.001)
        assertEquals(60.0, summary.profitPerRideBrl!!, 0.001)
        assertEquals(1.0, summary.ridesPerDay, 0.001)
        assertEquals(60.0, summary.profitPerDayBrl, 0.001)
        // Sem turno: tempo ativo e R$/h honestamente ausentes.
        assertNull(summary.tempoAtivoMillis)
        assertNull(summary.profitPerHourBrl)
    }

    @Test
    fun `paridade com o motor na mesma janela`() {
        val rides = listOf(
            ride(ts(28, 8), gross = 90.0, net = 75.0, distanceKm = 30.0),
            ride(ts(28, 13), gross = 60.0, net = 50.0, distanceKm = 20.0)
        )
        val journeys = listOf(journey(ts(28, 7), endedAtMillis = ts(28, 14)))
        val expenses = listOf(expense(ts(28, 12), 15.0))
        val config = RideEvaluationConfig()

        val summary = aggregate(
            period = FinancePeriodFilter.HOJE,
            rides = rides,
            journeys = journeys,
            config = config,
            expenses = expenses
        )
        val metrics = engine.calculatePeriodMetrics(
            label = "Hoje",
            rides = rides,
            journeys = journeys,
            fuelings = emptyList(),
            vehicleProfile = null,
            costConfig = config,
            nowMillis = now,
            expenses = expenses
        )

        assertEquals(metrics.grossRevenueBrl, summary.grossRevenueBrl, 0.001)
        assertEquals(metrics.netRideEarningsBrl, summary.netRideEarningsBrl, 0.001)
        assertEquals(metrics.estimatedCostsBrl, summary.totalCostsBrl, 0.001)
        assertEquals(metrics.realNetProfitBrl, summary.realNetProfitBrl, 0.001)
        assertEquals(metrics.ridesCount, summary.ridesCount)
        assertEquals(metrics.totalDistanceKm, summary.distanceKm, 0.001)
        assertEquals(metrics.extraExpensesBrl, summary.extraExpensesBrl, 0.001)
    }

    @Test
    fun `tempo ativo desconta pausa e alimenta o lucro por hora`() {
        val summary = aggregate(
            period = FinancePeriodFilter.HOJE,
            rides = listOf(ride(ts(28, 10), net = 70.0)),
            journeys = listOf(
                // 8h às 12h com 30 min de pausa = 3h30 ativas.
                journey(
                    ts(28, 8),
                    endedAtMillis = ts(28, 12),
                    totalPausedMillis = 30 * 60_000L
                )
            )
        )
        assertEquals(3 * 3_600_000L + 30 * 60_000L, summary.tempoAtivoMillis)
        assertEquals(20.0, summary.profitPerHourBrl!!, 0.001)
    }

    @Test
    fun `turno aberto pausado conta so o tempo nao pausado ate agora`() {
        val summary = aggregate(
            period = FinancePeriodFilter.HOJE,
            journeys = listOf(
                // Começou 13h, pausou 14h, agora 15h: 1h ativa.
                journey(ts(28, 13), pausedAtMillis = ts(28, 14))
            )
        )
        assertEquals(3_600_000L, summary.tempoAtivoMillis)
        assertTrue(summary.hasActivity)
    }

    @Test
    fun `variacao e nula sem lucro positivo anterior`() {
        val semAnterior = aggregate(
            period = FinancePeriodFilter.HOJE,
            rides = listOf(ride(ts(28, 10), net = 100.0))
        )
        assertNull(semAnterior.variationPercent)

        val anteriorNegativo = aggregate(
            period = FinancePeriodFilter.HOJE,
            rides = listOf(ride(ts(28, 10), net = 100.0)),
            expenses = listOf(expense(ts(27, 10), 20.0))
        )
        assertEquals(-20.0, anteriorNegativo.previousRealNetProfitBrl, 0.001)
        assertNull(anteriorNegativo.variationPercent)
    }

    @Test
    fun `ultimos 7 dias usa medias por dia corrido`() {
        val summary = aggregate(
            period = FinancePeriodFilter.ULTIMOS_7_DIAS,
            rides = listOf(
                ride(ts(22, 10), net = 70.0),
                ride(ts(25, 10), net = 70.0),
                ride(ts(28, 10), net = 70.0),
                // Fora da janela (dia 21) entra só na comparação.
                ride(ts(21, 10), net = 105.0)
            )
        )
        assertEquals(3, summary.ridesCount)
        assertEquals(7, summary.daysCount)
        assertEquals(3.0 / 7.0, summary.ridesPerDay, 0.001)
        assertEquals(30.0, summary.profitPerDayBrl, 0.001)
        assertEquals(105.0, summary.previousRealNetProfitBrl, 0.001)
        assertEquals(100.0, summary.variationPercent!!, 0.001)
    }

    @Test
    fun `mes atual compara com o mesmo trecho do mes anterior`() {
        val summary = aggregate(
            period = FinancePeriodFilter.MES_ATUAL,
            rides = listOf(
                ride(ts(10, 10), net = 200.0),
                ride(ts(10, 10, month = Calendar.NOVEMBER), net = 100.0),
                // 28/11 às 16h é depois do trecho (28/11 às 15h): fora da base.
                ride(ts(28, 16, month = Calendar.NOVEMBER), net = 900.0)
            )
        )
        assertEquals(200.0, summary.realNetProfitBrl, 0.001)
        assertEquals(100.0, summary.previousRealNetProfitBrl, 0.001)
        assertEquals(100.0, summary.variationPercent!!, 0.001)
        assertEquals(28, summary.daysCount)
    }

    @Test
    fun `ontem e janela fechada e turno aberto e recortado na virada`() {
        val summary = aggregate(
            period = FinancePeriodFilter.ONTEM,
            rides = listOf(
                ride(ts(27, 10), net = 80.0),
                ride(ts(28, 9), net = 500.0)
            ),
            journeys = listOf(
                // Turno de ontem sem encerramento: tempo ativo até a virada.
                journey(ts(27, 20))
            )
        )
        assertEquals(1, summary.ridesCount)
        assertEquals(80.0, summary.realNetProfitBrl, 0.001)
        assertEquals(4 * 3_600_000L, summary.tempoAtivoMillis)
    }

    @Test
    fun `custo fixo entra na composicao so quando a configuracao inclui`() {
        val journeys = listOf(
            // 8h trabalhadas = custo fixo diário cheio de R$ 80.
            journey(ts(28, 6), endedAtMillis = ts(28, 14), fixedDailyCostBrl = 80.0)
        )
        val rides = listOf(ride(ts(28, 10), net = 200.0))

        val comFixo = aggregate(FinancePeriodFilter.HOJE, rides = rides, journeys = journeys)
        assertEquals(80.0, comFixo.fixedCostsBrl, 0.001)
        assertEquals(120.0, comFixo.realNetProfitBrl, 0.001)

        val semFixo = aggregate(
            FinancePeriodFilter.HOJE,
            rides = rides,
            journeys = journeys,
            config = RideEvaluationConfig(includeFixedCost = false)
        )
        assertEquals(0.0, semFixo.fixedCostsBrl, 0.001)
        assertEquals(200.0, semFixo.realNetProfitBrl, 0.001)
        assertEquals(
            semFixo.totalCostsBrl,
            semFixo.variableCostsBrl + semFixo.fixedCostsBrl + semFixo.extraExpensesBrl,
            0.001
        )
    }

    @Test
    fun `sem dados nao inventa numero`() {
        val summary = aggregate(FinancePeriodFilter.ULTIMOS_3_DIAS)
        assertFalse(summary.hasActivity)
        assertEquals(0, summary.ridesCount)
        assertNull(summary.tempoAtivoMillis)
        assertNull(summary.profitPerHourBrl)
        assertNull(summary.profitPerKmBrl)
        assertNull(summary.profitPerRideBrl)
        assertNull(summary.variationPercent)
        assertEquals(0.0, summary.ridesPerDay, 0.001)
        assertEquals(0.0, summary.profitPerDayBrl, 0.001)
    }
}
