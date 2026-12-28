package com.example

import com.example.data.local.RideEntity
import com.example.ui.home.CockpitRitmo
import com.example.ui.home.cockpitGaugeFraction
import com.example.ui.home.cockpitGaugeGeometry
import com.example.ui.home.cockpitNeedleAngleDegrees
import com.example.ui.home.cockpitRitmo
import com.example.ui.home.cockpitSparklineNormalized
import com.example.ui.home.cockpitSparklinePerHour
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cockpit da Início: escala do gauge de lucro real/km (-2..+4), geometria
 * do semicírculo (diâmetro capado, raio único, visor contido), ângulo do
 * ponteiro, limiares do Ritmo contra a meta R$/km e sparkline de R$/h
 * das últimas corridas. Só exibição — não altera motor, robô nem dados.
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

    // ---------- Geometria: semicírculo 2:1, diâmetro capado, visor ----------

    @Test
    fun `geometria capa o diametro no modo normal e no compacto`() {
        // Coluna larga: vale o teto do modo (156 normal, 124 compacto).
        assertEquals(156f, cockpitGaugeGeometry(200f, 156f).diameterDp, 0.001f)
        assertEquals(124f, cockpitGaugeGeometry(200f, 124f).diameterDp, 0.001f)
        // Coluna estreita: vale a largura disponível.
        assertEquals(140f, cockpitGaugeGeometry(140f, 156f).diameterDp, 0.001f)
        // Escala real do S23: coluna do gauge ~160dp, diâmetro de 156dp.
        assertEquals(156f, cockpitGaugeGeometry(160f, 156f).diameterDp, 0.001f)
    }

    @Test
    fun `geometria respeita o piso de 120dp do diametro`() {
        assertEquals(120f, cockpitGaugeGeometry(110f, 156f).diameterDp, 0.001f)
        assertEquals(120f, cockpitGaugeGeometry(110f, 124f).diameterDp, 0.001f)
    }

    @Test
    fun `geometria usa um unico raio derivado do diametro`() {
        val normal = cockpitGaugeGeometry(200f, 156f)
        assertEquals((156f - 12f) / 2f, normal.radiusDp, 0.001f)
        val compacto = cockpitGaugeGeometry(200f, 124f)
        assertEquals((124f - 12f) / 2f, compacto.radiusDp, 0.001f)
        // Semicírculo de verdade: altura do arco é metade do diâmetro.
        assertEquals(normal.diameterDp / 2f, normal.radiusDp + 6f, 0.001f)
    }

    @Test
    fun `visor fica abaixo de sessenta por cento do diametro`() {
        listOf(156f, 140f, 124f, 120f).forEach { diameter ->
            val geometry = cockpitGaugeGeometry(diameter, diameter)
            assertTrue(geometry.displayWidthDp <= diameter * 0.60f)
            assertEquals(diameter * 0.58f, geometry.displayWidthDp, 0.001f)
        }
    }

    @Test
    fun `ponteiro aponta o ponto exato da escala`() {
        assertEquals(180f, cockpitNeedleAngleDegrees(0f), 0.001f)
        assertEquals(135f, cockpitNeedleAngleDegrees(0.25f), 0.001f)
        assertEquals(90f, cockpitNeedleAngleDegrees(0.5f), 0.001f)
        assertEquals(0f, cockpitNeedleAngleDegrees(1f), 0.001f)
        // Fora da escala, trava nas pontas igual à fração.
        assertEquals(180f, cockpitNeedleAngleDegrees(-0.5f), 0.001f)
        assertEquals(0f, cockpitNeedleAngleDegrees(1.5f), 0.001f)
        // Lucro/km do print real (R$ 1,68): fração 3,68/6, ângulo ~69,6°.
        val angle = cockpitNeedleAngleDegrees(cockpitGaugeFraction(1.68))
        assertEquals(69.6f, angle, 0.01f)
    }
}
