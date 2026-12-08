package com.example

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.OverlayRegistrationMode
import com.example.domain.rides.ProfitDisplayMode
import com.example.domain.rides.SemaphoreGrade
import com.example.domain.rides.SemaphoreOverlayStyle
import com.example.service.OverlayRenderSpec
import com.example.service.OverlayViewBuilders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Regressão do "letra sumindo": em TODOS os modelos, o card é montado na
 * largura natural e nenhum texto pode ser truncado (nem com reticências, nem
 * por maxLines). O tamanho é ajustado depois, escalando o card inteiro.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OverlayAllStylesNoTruncationTest {

    private fun spec(style: SemaphoreOverlayStyle) = OverlayRenderSpec(
        rideId = 1L,
        platformName = "RápidoCar",
        fareBrl = 20.80,
        perKm = 3.35,
        perHour = 85.5,
        perMinute = 0.42,
        netProfitBrl = 16.50,
        marginPct = 79.3,
        distanceKm = 6.2,
        durationMin = 14,
        originDest = "Av. Marechal Rondon, 1234 → Rua Tiradentes, 5678",
        neighborhoodLabel = "Jardim das Esmeraldas II",
        grade = SemaphoreGrade.EXTRAORDINARIA,
        risk = NeighborhoodRisk.BOM,
        durationSec = 25,
        profitMode = ProfitDisplayMode.NET_VALUE,
        regMode = OverlayRegistrationMode.AUTO_REGISTER,
        autoAccepted = true,
        style = style,
        opacityPercent = 99,
        showPerMinute = true,
        positionXPercent = 50,
        positionYPercent = 14,
        targetPerKmBrl = 2.20,
        pickupDistanceKm = 0.9,
        rentabilityScore = 92,
        returnPotentialLabel = "Alto",
        costBrl = 3.64,
        costPerKmBrl = 0.80
    )

    private fun buildMeasured(style: SemaphoreOverlayStyle): Pair<View, List<TextView>> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val built = OverlayViewBuilders.build(context, spec(style)) {}
        val widthPx = (built.widthDp * context.resources.displayMetrics.density).toInt()
        built.root.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val texts = mutableListOf<TextView>()
        fun walk(view: View) {
            if (view is TextView) texts.add(view)
            if (view is ViewGroup) {
                for (i in 0 until view.childCount) walk(view.getChildAt(i))
            }
        }
        walk(built.root)
        return built.root to texts
    }

    @Test
    fun everyStyleKeepsAllTextAndElements() {
        SemaphoreOverlayStyle.entries.forEach { style ->
            val (root, texts) = buildMeasured(style)

            assertTrue("$style: altura medida", root.measuredHeight > 0)
            assertTrue("$style: tem textos", texts.isNotEmpty())

            texts.forEach { tv ->
                val value = tv.text?.toString().orEmpty()
                val layout = tv.layout
                assertNotNull("$style: layout de \"$value\"", layout)
                if (layout == null || value.isBlank()) return@forEach

                for (line in 0 until layout.lineCount) {
                    assertEquals(
                        "$style: reticências em \"$value\"",
                        0,
                        layout.getEllipsisCount(line)
                    )
                }
                val lastEnd = layout.getLineEnd(layout.lineCount - 1)
                assertEquals(
                    "$style: texto cortado em \"$value\" (maxLines=${tv.maxLines})",
                    value.length,
                    lastEnd
                )
                assertFalse("$style: texto vazio \"$value\"", tv.measuredWidth <= 0)
            }

            assertTrue(
                "$style: barra de progresso",
                root.hasProgress()
            )
            assertTrue(
                "$style: valor da corrida",
                texts.any { it.text.contains("20,80") }
            )
            assertTrue(
                "$style: destino/bairro",
                texts.any { it.text.contains("Jardim das Esmeraldas II") }
            )
            // Cada modelo tem o seu conjunto de elementos; nenhum pode sumir.
            val expected = when (style) {
                SemaphoreOverlayStyle.PILULA_COMPACTA ->
                    listOf("Lucro", "RápidoCar", "3,35")
                SemaphoreOverlayStyle.CARD_ROTA_EXPANSIVO ->
                    listOf("/100", "Lucro:", "Destino", "Retorno:")
                SemaphoreOverlayStyle.PAINEL_VELOCIMETRO ->
                    listOf("Extraordinária", "Lucro:", "Retorno", "Custo")
                SemaphoreOverlayStyle.CLASSICO_VERTICAL ->
                    listOf("Extraordinária", "79%", "3,35")
                SemaphoreOverlayStyle.BOLHA_FLUTUANTE_MINIMAL ->
                    listOf("Lucro:", "3,35", "0,9km")
                SemaphoreOverlayStyle.FAROL_HORIZ_NEON ->
                    listOf("16,50", "3,35", "14m")
            }
            expected.forEach { fragment ->
                assertTrue(
                    "$style: elemento \"$fragment\"",
                    texts.any { it.text.contains(fragment) }
                )
            }
        }
    }

    private fun View.hasProgress(): Boolean {
        if (this is ProgressBar) return true
        if (this is ViewGroup) {
            for (i in 0 until childCount) {
                if (getChildAt(i).hasProgress()) return true
            }
        }
        return false
    }
}
