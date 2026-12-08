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
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Garante que o card Premium do overlay (o que aparece na rua) tem os mesmos
 * elementos do preview: selo da nota, barras de retorno, rodapé e progresso.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OverlayPremiumBuilderTest {

    @Test
    fun premiumCardKeepsBadgeReturnFooterAndProgress() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val spec = OverlayRenderSpec(
            rideId = 1L,
            platformName = "Uber",
            fareBrl = 20.80,
            perKm = 3.35,
            perHour = 85.5,
            netProfitBrl = 16.50,
            marginPct = 79.3,
            distanceKm = 6.2,
            durationMin = 14,
            originDest = "A → B",
            neighborhoodLabel = "Nova Brasília",
            grade = SemaphoreGrade.EXTRAORDINARIA,
            risk = NeighborhoodRisk.BOM,
            durationSec = 25,
            profitMode = ProfitDisplayMode.NET_VALUE,
            regMode = OverlayRegistrationMode.AUTO_REGISTER,
            autoAccepted = false,
            style = SemaphoreOverlayStyle.PAINEL_VELOCIMETRO,
            opacityPercent = 99,
            positionXPercent = 50,
            positionYPercent = 14,
            targetPerKmBrl = 2.20,
            pickupDistanceKm = 0.9,
            rentabilityScore = 92,
            returnPotentialLabel = "Alto",
            costBrl = 3.64,
            costPerKmBrl = 0.80
        )

        val built = OverlayViewBuilders.build(context, spec) {}
        val root = built.root
        val widthPx = (304 * context.resources.displayMetrics.density).toInt()
        root.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )

        val texts = mutableListOf<String>()
        var hasProgress = false
        fun walk(view: View) {
            if (view is TextView) texts.add(view.text?.toString().orEmpty())
            if (view is ProgressBar) hasProgress = true
            if (view is ViewGroup) {
                for (i in 0 until view.childCount) walk(view.getChildAt(i))
            }
        }
        walk(root)

        assertTrue("selo da nota", texts.any { it.contains("Extraordinária") })
        assertTrue("barras + texto de retorno", texts.any { it.contains("Retorno Alto") })
        assertTrue("rodapé com embarque", texts.any { it.contains("0,9km") })
        assertTrue("bairro no rodapé", texts.any { it.contains("Nova Brasília") })
        assertTrue("barra de progresso", hasProgress)
        assertTrue("altura medida", root.measuredHeight > 0)
    }
}
