package com.example

import com.example.data.local.RideEntity
import com.example.ui.home.CockpitRitmo
import com.example.ui.home.cockpitGaugeFraction
import com.example.ui.home.cockpitRitmo
import com.example.ui.home.cockpitSparklineNormalized
import com.example.ui.home.cockpitSparklinePerHour
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cockpit da Início: escala do gauge de lucro real/km (-2..+4), limiares
 * do Ritmo contra a meta R$/km e sparkline de R$/h das últimas corridas.
 * Só exibição — não altera motor, robô nem dados.
 */
class HomeCockpitGaugeTest {

    // ---------- Gauge: fração (v + 2) / 6 com clamp ----------

    @Test
    fun `gauge mapeia a escala de menos dois a mais quatro`() {
        assertEquals(0f, cockpitGaugeFraction(-2.0), 0.0001f)
        assertEquals(0.5f, cockpitGaugeFraction(1.0), 0.0001f)
        assertEquals(1f, cockpitGaugeFraction(4.0), 0.0001f)
        assertEquals(2f / 6f, cockpitGaugeFraction(0.0), 0.0001f)
        assertEquals(4.15f / 6f, cockpitGaugeFraction(2.15), 0.0001f)
    }

    @Test
    fun `gauge trava nas pontas fora da escala`() {
        assertEquals(0f, cockpitGaugeFraction(-5.0), 0.0001f)
        assertEquals(1f, cockpitGaugeFraction(9.0), 0.0001f)
    }

    // ---------- Ritmo: limiares vs meta R$/km ----------

    @Test
    fun `ritmo segue os limiares da meta`() {
        val meta = 2.0
        assertEquals(CockpitRitmo.ALTO, cockpitRitmo(2.70, meta)) // 1,35x exato
        assertEquals(CockpitRitmo.ALTO, cockpitRitmo(3.50, meta))
        assertEquals(CockpitRitmo.BOM, cockpitRitmo(1.80, meta)) // 0,9x exato
        assertEquals(CockpitRitmo.BOM, cockpitRitmo(2.69, meta))
        assertEquals(CockpitRitmo.MEDIO, cockpitRitmo(1.20, meta)) // 0,6x exato
        assertEquals(CockpitRitmo.MEDIO, cockpitRitmo(1.79, meta))
        assertEquals(CockpitRitmo.BAIXO, cockpitRitmo(1.19, meta))
        assertEquals(CockpitRitmo.BAIXO, cockpitRitmo(0.0, meta))
        assertEquals(CockpitRitmo.BAIXO, cockpitRitmo(-1.0, meta))
    }

    @Test
    fun `ritmo sem dado ou sem meta e neutro`() {
        assertEquals(CockpitRitmo.SEM_DADO, cockpitRitmo(null, 2.20))
        assertEquals(CockpitRitmo.SEM_DADO, cockpitRitmo(2.15, 0.0))
        assertEquals(CockpitRitmo.SEM_DADO, cockpitRitmo(2.15, -1.0))
    }

    // ---------- Sparkline: pontos reais R$/h ----------

    private fun ride(
        timestampMillis: Long,
        netPlatformAmount: Double,
        durationMinutes: Int
    ) = RideEntity(
        driverId = "driver-teste",
        platform = "Uber",
        grossAmount = netPlatformAmount,
        platformFeeAmount = 0.0,
        netPlatformAmount = netPlatformAmount,
        distanceKm = 10.0,
        durationMinutes = durationMinutes,
        timestampMillis = timestampMillis
    )

    @Test
    fun `sparkline usa repasse por hora das ultimas cinco corridas`() {
        val rides = (1..7).map { i ->
            // R$ 30,00 em 30 min = R$ 60,00/h para todas, menos a última.
            ride(
                timestampMillis = i * 60_000L,
                netPlatformAmount = if (i == 7) 15.0 else 30.0,
                durationMinutes = 30
            )
        }
        val points = cockpitSparklinePerHour(rides)
        assertEquals(5, points.size)
        assertEquals(listOf(60.0, 60.0, 60.0, 60.0, 30.0), points)
    }

    @Test
    fun `sparkline ordena por horario e ignora corrida sem duracao`() {
        val rides = listOf(
            ride(timestampMillis = 300_000L, netPlatformAmount = 20.0, durationMinutes = 20),
            ride(timestampMillis = 100_000L, netPlatformAmount = 10.0, durationMinutes = 0),
            ride(timestampMillis = 200_000L, netPlatformAmount = 12.0, durationMinutes = 60)
        )
        // 12,00 em 60 min = 12/h; depois 20,00 em 20 min = 60/h.
        assertEquals(listOf(12.0, 60.0), cockpitSparklinePerHour(rides))
    }

    @Test
    fun `sparkline sem corridas nao inventa ponto`() {
        assertTrue(cockpitSparklinePerHour(emptyList()).isEmpty())
        assertTrue(cockpitSparklineNormalized(emptyList()).isEmpty())
        assertTrue(cockpitSparklineNormalized(listOf(38.50)).isEmpty())
    }

    @Test
    fun `sparkline normaliza com y invertido e serie constante no meio`() {
        val points = cockpitSparklineNormalized(listOf(20.0, 40.0, 30.0))
        assertEquals(3, points.size)
        assertEquals(0f, points[0].first, 0.0001f)
        assertEquals(1f, points[0].second, 0.0001f) // menor valor embaixo
        assertEquals(0.5f, points[1].first, 0.0001f)
        assertEquals(0f, points[1].second, 0.0001f) // maior valor no topo
        assertEquals(1f, points[2].first, 0.0001f)
        assertEquals(0.5f, points[2].second, 0.0001f)

        val flat = cockpitSparklineNormalized(listOf(38.50, 38.50, 38.50))
        assertTrue(flat.all { it.second == 0.5f })
    }
}
