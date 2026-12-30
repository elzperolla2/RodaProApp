package com.example.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.annotation.DrawableRes
import com.example.R
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.OverlayRegistrationMode
import com.example.domain.rides.ProfitDisplayMode
import com.example.domain.rides.SemaphoreGrade
import com.example.domain.rides.SemaphoreOverlayStyle

internal data class OverlayRenderSpec(
    val rideId: Long,
    val platformName: String,
    val fareBrl: Double,
    val perKm: Double,
    val perHour: Double,
    val perMinute: Double = 0.0,
    val netProfitBrl: Double,
    val marginPct: Double,
    val distanceKm: Double,
    val durationMin: Int,
    val originDest: String,
    val neighborhoodLabel: String,
    val grade: SemaphoreGrade,
    val risk: NeighborhoodRisk,
    val durationSec: Int,
    val profitMode: ProfitDisplayMode,
    val regMode: OverlayRegistrationMode,
    val autoAccepted: Boolean,
    val style: SemaphoreOverlayStyle,
    val opacityPercent: Int,
    val showPerKm: Boolean = true,
    val showPerHour: Boolean = true,
    val showProfit: Boolean = true,
    val showPerMinute: Boolean = false,
    val scalePercent: Int = 100,
    val positionXPercent: Int,
    val positionYPercent: Int,
    val targetPerKmBrl: Double,
    val pickupDistanceKm: Double = 0.9,
    val rentabilityScore: Int = 72,
    val returnPotentialLabel: String = "Médio",
    val smartAlertMessage: String? = null,
    val etaEstimated: Boolean = false,
    val costBrl: Double = 0.0,
    val costPerKmBrl: Double = 0.0,
    val logoBitmap: android.graphics.Bitmap? = null,
    val dragEnabled: Boolean = true,
    val cardKey: String = ""
)

internal data class BuiltOverlayViews(
    val root: View,
    val pulseTarget: View,
    val progressBar: ProgressBar,
    val widthDp: Int
)

internal object OverlayViewBuilders {

    private fun costLineText(spec: OverlayRenderSpec): String =
        if (spec.costPerKmBrl > 0.0) {
            "Custo R$ ${"%.2f".format(spec.costBrl).replace('.', ',')} • R$ ${"%.2f".format(spec.costPerKmBrl).replace('.', ',')}/km"
        } else {
            "Custo não configurado"
        }

    private fun costLineColor(spec: OverlayRenderSpec): Int =
        if (spec.costPerKmBrl > 0.0) Color.parseColor("#8FA1B3") else Color.parseColor("#F2A93B")

    private fun rateTexts(spec: OverlayRenderSpec): List<String> = buildList {
        if (spec.showPerKm) {
            add("R$ ${"%.2f".format(spec.perKm).replace('.', ',')}/km")
        }
        if (spec.showPerHour) {
            add(if (spec.perHour > 0.0) "R$ ${"%.0f".format(spec.perHour)}/h" else "—/h")
        }
        if (spec.showPerMinute) {
            add(if (spec.perMinute > 0.0) "R$ ${"%.2f".format(spec.perMinute).replace('.', ',')}/min" else "—/min")
        }
    }

    private fun rateLine(spec: OverlayRenderSpec, separator: String = " • "): String =
        rateTexts(spec).joinToString(separator)

    fun build(
        context: Context,
        spec: OverlayRenderSpec,
        onClose: () -> Unit
    ): BuiltOverlayViews {
        val accentColor = when (spec.grade) {
            SemaphoreGrade.CATASTROFE -> Color.parseColor("#D9383A")
            SemaphoreGrade.EXTRAORDINARIA -> Color.parseColor("#38BDF8")
            SemaphoreGrade.OTIMA -> Color.parseColor("#26D97F")
            SemaphoreGrade.BOA -> Color.parseColor("#34D399")
            SemaphoreGrade.MEDIA -> Color.parseColor("#F0C449")
            SemaphoreGrade.RUIM -> Color.parseColor("#F05A5B")
        }
        val bgColor = Color.parseColor("#101720")
        val profitStr = if (spec.profitMode == ProfitDisplayMode.PERCENTAGE) {
            "${if (spec.marginPct >= 0) "+" else ""}${"%.0f".format(spec.marginPct)}%"
        } else {
            "${if (spec.netProfitBrl >= 0) "+" else ""}R$ ${"%.2f".format(spec.netProfitBrl).replace('.', ',')}"
        }
        val profitColor = if (spec.netProfitBrl >= 0) Color.parseColor("#26D97F") else Color.parseColor("#F05A5B")

        val built = when (spec.style) {
            SemaphoreOverlayStyle.PILULA_COMPACTA -> buildCompactAnimated(
                context, spec, accentColor, bgColor, profitStr, profitColor, onClose
            )
            SemaphoreOverlayStyle.CARD_ROTA_EXPANSIVO -> buildCompleteAnimated(
                context, spec, accentColor, bgColor, profitStr, profitColor, onClose
            )
            SemaphoreOverlayStyle.PAINEL_VELOCIMETRO -> buildPremiumAnimated(
                context, spec, accentColor, profitStr, profitColor, onClose
            )
            SemaphoreOverlayStyle.CLASSICO_VERTICAL -> buildVerticalCompact(
                context, spec, accentColor, bgColor, profitStr, profitColor, onClose
            )
            SemaphoreOverlayStyle.BOLHA_FLUTUANTE_MINIMAL -> buildSmartAlert(
                context, spec, accentColor, bgColor, profitStr, profitColor, onClose
            )
            SemaphoreOverlayStyle.FAROL_HORIZ_NEON -> buildMinimalistBar(
                context, spec, accentColor, bgColor, profitStr, profitColor, onClose
            )
        }
        if (spec.dragEnabled && built.root is LinearLayout) {
            val handleWrap = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(0, 0, 0, dp(context, 4))
            }
            val pill = View(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(context, 34), dp(context, 3))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#3B4D61"))
                    cornerRadius = dp(context, 50).toFloat()
                }
            }
            handleWrap.addView(pill)
            built.root.addView(handleWrap, 0)
        }
        return built
    }

    /**
     * 1. Compacto Animado: anel pulsante com nota, valor grande, R$/km • R$/h, lucro lateral e linha carro.
     */
    private fun buildCompactAnimated(
        ctx: Context,
        spec: OverlayRenderSpec,
        accentColor: Int,
        bgColor: Int,
        profitStr: String,
        profitColor: Int,
        onClose: () -> Unit
    ): BuiltOverlayViews {
        val root = createContainer(ctx, bgColor, accentColor, cornerDp = 22, padH = 14, padV = 11)
        val mainRow = row(ctx, Gravity.CENTER_VERTICAL)

        val beacon = CompactBeaconRingView(ctx, spec.grade.label, accentColor).apply {
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 56), dp(ctx, 56)).apply {
                marginEnd = dp(ctx, 10)
            }
        }
        mainRow.addView(beacon)

        val centerCol = col(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.3f)
        }
        centerCol.addView(
            text(ctx, "R$ ${"%.2f".format(spec.fareBrl).replace('.', ',')}", accentColor, 21f, true)
        )
        val rateSummary = rateLine(spec)
        if (rateSummary.isNotBlank()) {
            centerCol.addView(
                text(
                    ctx,
                    rateSummary,
                    Color.parseColor("#E3E5F5"),
                    11.5f,
                    true,
                    padTopDp = 1,
                    maxLines = 2
                )
            )
        }
        mainRow.addView(centerCol)

        if (spec.showProfit) {
            val profitBox = createProfitBox(
                ctx,
                accentColor,
                profitStr,
                profitColor,
                "",
                costLineColor(spec),
                showCost = false
            )
            mainRow.addView(profitBox)
        }
        mainRow.addView(closeButton(ctx, onClose))
        root.addView(mainRow)

        val tripDist = (spec.distanceKm - spec.pickupDistanceKm).coerceAtLeast(0.0)
        val durLabel = formatDurationLabel(spec.durationMin, spec.etaEstimated, compact = false)
        val destColor = riskColor(spec.risk)
        val destRow = row(ctx, Gravity.CENTER_VERTICAL, padTopDp = 6)
        destRow.addView(hudIcon(ctx, R.drawable.ic_hud_pin, destColor, 12))
        destRow.addView(
            text(
                ctx,
                " ${spec.neighborhoodLabel.ifBlank { "Destino não mapeado" }}",
                destColor,
                10.5f,
                true,
                maxLines = 2
            ).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
        )
        root.addView(destRow)
        val perHourLabel = if (spec.perHour > 0.0) "R$ ${"%.0f".format(spec.perHour)}/h" else "—/h"
        val footer = row(ctx, Gravity.CENTER_VERTICAL, padTopDp = 7)
        footer.addView(hudIcon(ctx, R.drawable.ic_hud_car, Color.parseColor("#C7C9E2"), 13))
        footer.addView(
            text(
                ctx,
                " ${"%.1f".format(spec.pickupDistanceKm).replace('.', ',')} km • $durLabel • ${"%.1f".format(tripDist).replace('.', ',')} km",
                Color.parseColor("#C7C9E2"),
                11f,
                false
            ).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
        )
        footer.addView(platformPill(ctx, spec))
        root.addView(footer)

        val progress = progressBar(ctx, heightDp = 3, padTopDp = 6)
        root.addView(progress)
        return BuiltOverlayViews(root, beacon, progress, widthDp = 322)
    }

    /**
     * 2. Completo Animado: Score /100, métricas detalhadas com ícones, box Destino + Potencial de Retorno.
     */
    private fun buildCompleteAnimated(
        ctx: Context,
        spec: OverlayRenderSpec,
        accentColor: Int,
        bgColor: Int,
        profitStr: String,
        profitColor: Int,
        onClose: () -> Unit
    ): BuiltOverlayViews {
        val root = createContainer(ctx, bgColor, accentColor, cornerDp = 20, padH = 13, padV = 11)
        val header = row(ctx, Gravity.CENTER_VERTICAL)
        val badge = gradeBadge(ctx, spec.grade, spec.autoAccepted, accentColor)
        header.addView(badge)
        header.addView(hudIcon(ctx, R.drawable.ic_hud_star, Color.parseColor("#FFC800"), 13).apply {
            (layoutParams as? LinearLayout.LayoutParams)?.marginStart = dp(ctx, 8)
        })
        header.addView(
            text(ctx, " ${spec.rentabilityScore}/100", Color.WHITE, 12f, true).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
        )
        header.addView(platformPill(ctx, spec))
        header.addView(closeButton(ctx, onClose))
        root.addView(header)

        val mid = row(ctx, Gravity.CENTER_VERTICAL, padTopDp = 8)
        val leftCol = col(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f)
        }
        leftCol.addView(text(ctx, "R$ ${"%.2f".format(spec.fareBrl).replace('.', ',')}", accentColor, 20f, true, maxLines = 2))
        if (spec.showProfit) {
            leftCol.addView(text(ctx, "Lucro: $profitStr", profitColor, 11.5f, true, padTopDp = 2, maxLines = 2))
            leftCol.addView(text(ctx, "Margem ${"%.0f".format(spec.marginPct)}%", Color.parseColor("#9DA2C7"), 10f, false, maxLines = 2))
        }
        mid.addView(leftCol)

        val telCol = col(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.05f).apply {
                marginStart = dp(ctx, 6)
            }
        }
        val tripDist = (spec.distanceKm - spec.pickupDistanceKm).coerceAtLeast(0.0)
        val durShort = formatDurationLabel(spec.durationMin, spec.etaEstimated, compact = true)
        if (spec.showPerKm) {
            telCol.addView(iconMetricRow(ctx, R.drawable.ic_hud_fuel, "R$ ${"%.2f".format(spec.perKm).replace('.', ',')}/km", Color.WHITE))
        }
        if (spec.showPerHour) {
            val perHourStr = if (spec.perHour > 0.0) "R$ ${"%.0f".format(spec.perHour)}/h" else "—/h"
            telCol.addView(iconMetricRow(ctx, R.drawable.ic_hud_clock, perHourStr, Color.WHITE))
        }
        if (spec.showPerMinute) {
            val perMinuteStr = if (spec.perMinute > 0.0) "R$ ${"%.2f".format(spec.perMinute).replace('.', ',')}/min" else "—/min"
            telCol.addView(iconMetricRow(ctx, R.drawable.ic_hud_clock, perMinuteStr, Color.WHITE))
        }
        telCol.addView(iconMetricRow(ctx, R.drawable.ic_hud_car, "Emb: ${"%.1f".format(spec.pickupDistanceKm).replace('.', ',')}km", Color.parseColor("#C7C9E2")))
        telCol.addView(iconMetricRow(ctx, R.drawable.ic_hud_clock, "${"%.1f".format(tripDist).replace('.', ',')}km ($durShort)", Color.parseColor("#C7C9E2")))
        mid.addView(telCol)

        val riskTint = riskColor(spec.risk)
        val destBox = col(ctx).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.9f).apply {
                marginStart = dp(ctx, 6)
            }
            background = GradientDrawable().apply {
                setColor(applyOpacity(Color.parseColor("#070817"), 90))
                cornerRadius = dp(ctx, 12).toFloat()
                setStroke(dp(ctx, 1), applyOpacity(riskTint, 60))
            }
            setPadding(dp(ctx, 6), dp(ctx, 7), dp(ctx, 6), dp(ctx, 7))
        }
        val destLabelRow = row(ctx, Gravity.CENTER)
        destLabelRow.addView(hudIcon(ctx, R.drawable.ic_hud_pin, riskTint, 11))
        destLabelRow.addView(text(ctx, " Destino", riskTint, 10f, true))
        destBox.addView(destLabelRow)
        destBox.addView(
            text(ctx, spec.neighborhoodLabel.ifBlank { "Monitorado" }, Color.WHITE, 11f, true, padTopDp = 2).apply {
                gravity = Gravity.CENTER
                maxLines = 2
            }
        )
        destBox.addView(
            text(ctx, "Retorno: ${spec.returnPotentialLabel}", riskTint, 10f, true, padTopDp = 4).apply {
                gravity = Gravity.CENTER
            }
        )
        mid.addView(destBox)
        root.addView(mid)

        val progress = progressBar(ctx, heightDp = 3, padTopDp = 6)
        root.addView(progress)
        appendTapHintIfNeeded(ctx, root, spec)
        return BuiltOverlayViews(root, badge, progress, widthDp = 336)
    }

    /**
     * 3. Premium Animado: Borda dourada/destaque, coroa + anel circular Rentabilidade 0–100 + painel direito.
     */
    private fun buildPremiumAnimated(
        ctx: Context,
        spec: OverlayRenderSpec,
        accentColor: Int,
        profitStr: String,
        profitColor: Int,
        onClose: () -> Unit
    ): BuiltOverlayViews {
        val goldAccent = Color.parseColor("#F0C449")
        val borderTint = if (spec.grade == SemaphoreGrade.RUIM || spec.grade == SemaphoreGrade.CATASTROFE) accentColor else goldAccent
        val darkHudBg = Color.parseColor("#0D141C")
        // Card um pouco mais compacto que o anterior, mantendo todos os
        // elementos do preview (selo, barras de retorno, rodapé e progresso).
        val root = createContainer(ctx, darkHudBg, borderTint, cornerDp = 20, padH = 12, padV = 10)

        val header = row(ctx, Gravity.CENTER_VERTICAL)
        header.addView(hudIcon(ctx, R.drawable.ic_hud_crown, goldAccent, 14))
        header.addView(
            text(
                ctx,
                if (spec.rentabilityScore >= 75) " Alta Rentabilidade" else " ${spec.grade.label} Rentabilidade",
                goldAccent,
                11.5f,
                true
            ).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
        )
        header.addView(platformPill(ctx, spec))
        header.addView(closeButton(ctx, onClose))
        root.addView(header)

        val body = row(ctx, Gravity.CENTER_VERTICAL, padTopDp = 7)
        val ringCol = col(ctx).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val scoreRing = ScoreRingGaugeView(ctx, spec.rentabilityScore, accentColor).apply {
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 62), dp(ctx, 62))
        }
        ringCol.addView(scoreRing)
        // Selo da nota embaixo do anel, como no preview.
        val gradeBadge = TextView(ctx).apply {
            text = spec.grade.label
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
            setTextColor(Color.parseColor("#0A0D22"))
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            maxLines = 1
            setPadding(dp(ctx, 7), dp(ctx, 2), dp(ctx, 7), dp(ctx, 2))
            background = GradientDrawable().apply {
                setColor(goldAccent)
                cornerRadius = dp(ctx, 50).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(ctx, 3)
            }
        }
        ringCol.addView(gradeBadge)
        body.addView(ringCol)

        val midCol = col(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.15f).apply {
                marginStart = dp(ctx, 9)
            }
        }
        midCol.addView(text(ctx, "R$ ${"%.2f".format(spec.fareBrl).replace('.', ',')}", Color.WHITE, 18f, true))
        if (spec.showProfit) {
            midCol.addView(text(ctx, "Lucro: $profitStr", profitColor, 11f, true, padTopDp = 1))
        }
        val returnRow = row(ctx, Gravity.CENTER_VERTICAL, padTopDp = 2)
        returnRow.addView(
            ReturnBarsView(ctx, spec.returnPotentialLabel, accentColor).apply {
                layoutParams = LinearLayout.LayoutParams(dp(ctx, 16), dp(ctx, 11))
            }
        )
        returnRow.addView(
            text(ctx, " Retorno ${spec.returnPotentialLabel}", accentColor, 10f, true, maxLines = 2)
        )
        midCol.addView(returnRow)
        midCol.addView(text(ctx, costLineText(spec), costLineColor(spec), 8.5f, false, padTopDp = 1))
        body.addView(midCol)

        val rightCol = col(ctx).apply {
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.9f)
        }
        if (spec.showPerKm) {
            rightCol.addView(text(ctx, "R$ ${"%.2f".format(spec.perKm).replace('.', ',')}/km", accentColor, 12f, true))
        }
        if (spec.showPerHour) {
            rightCol.addView(text(ctx, if (spec.perHour > 0.0) "R$ ${"%.2f".format(spec.perHour).replace('.', ',')}/h" else "—/h", Color.parseColor("#C7C9E2"), 11f, true, padTopDp = 2))
        }
        if (spec.showPerMinute) {
            rightCol.addView(text(ctx, if (spec.perMinute > 0.0) "R$ ${"%.2f".format(spec.perMinute).replace('.', ',')}/min" else "—/min", Color.parseColor("#C7C9E2"), 10.5f, true, padTopDp = 2))
        }
        body.addView(rightCol)
        root.addView(body)

        val tripDist = (spec.distanceKm - spec.pickupDistanceKm).coerceAtLeast(0.0)
        val durShort = formatDurationLabel(spec.durationMin, spec.etaEstimated, compact = true)
        val footer = row(ctx, Gravity.CENTER_VERTICAL, padTopDp = 6)
        footer.addView(hudIcon(ctx, R.drawable.ic_hud_car, Color.parseColor("#C7C9E2"), 11))
        footer.addView(
            text(
                ctx,
                " ${"%.1f".format(spec.pickupDistanceKm).replace('.', ',')}km • $durShort • ${"%.1f".format(tripDist).replace('.', ',')}km",
                Color.parseColor("#C7C9E2"),
                10f,
                false,
                maxLines = 2
            ).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
        )
        if (spec.neighborhoodLabel.isNotBlank()) {
            footer.addView(hudIcon(ctx, R.drawable.ic_hud_pin, riskColor(spec.risk), 11))
            footer.addView(text(ctx, " ${spec.neighborhoodLabel}", riskColor(spec.risk), 10f, true, maxLines = 2))
        }
        root.addView(footer)

        val progress = progressBar(ctx, heightDp = 3, padTopDp = 5)
        root.addView(progress)
        return BuiltOverlayViews(root, scoreRing, progress, widthDp = 304)
    }

    /**
     * 4. Vertical Compacto: Card estreito vertical que economiza largura na tela.
     */
    private fun buildVerticalCompact(
        ctx: Context,
        spec: OverlayRenderSpec,
        accentColor: Int,
        bgColor: Int,
        profitStr: String,
        profitColor: Int,
        onClose: () -> Unit
    ): BuiltOverlayViews {
        val root = createContainer(ctx, bgColor, accentColor, cornerDp = 22, padH = 12, padV = 10)
        val top = row(ctx, Gravity.CENTER_VERTICAL)
        val badge = gradeBadge(ctx, spec.grade, spec.autoAccepted, accentColor).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        top.addView(badge)
        top.addView(closeButton(ctx, onClose))
        root.addView(top)

        root.addView(
            text(ctx, "R$ ${"%.2f".format(spec.fareBrl).replace('.', ',')}", Color.WHITE, 22f, true, padTopDp = 6).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
        )
        if (spec.showProfit) {
            root.addView(
                text(ctx, "$profitStr (${"%.0f".format(spec.marginPct)}%)", profitColor, 12f, true, padTopDp = 1).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                }
            )
        }

        val metricsCol = col(ctx).apply {
            setPadding(dp(ctx, 4), dp(ctx, 6), dp(ctx, 4), dp(ctx, 4))
        }
        val durLabel = formatDurationLabel(spec.durationMin, spec.etaEstimated, compact = false)
        if (spec.showPerKm) {
            metricsCol.addView(iconMetricRow(ctx, R.drawable.ic_hud_fuel, "R$ ${"%.2f".format(spec.perKm).replace('.', ',')}/km", Color.WHITE))
        }
        if (spec.showPerHour) {
            metricsCol.addView(iconMetricRow(ctx, R.drawable.ic_hud_clock, if (spec.perHour > 0.0) "R$ ${"%.0f".format(spec.perHour)}/h" else "—/h", Color.WHITE))
        }
        if (spec.showPerMinute) {
            metricsCol.addView(iconMetricRow(ctx, R.drawable.ic_hud_clock, if (spec.perMinute > 0.0) "R$ ${"%.2f".format(spec.perMinute).replace('.', ',')}/min" else "—/min", Color.WHITE))
        }
        metricsCol.addView(
            iconMetricRow(
                ctx,
                R.drawable.ic_hud_car,
                "${"%.1f".format(spec.pickupDistanceKm).replace('.', ',')} km • $durLabel",
                Color.parseColor("#C7C9E2")
            )
        )
        root.addView(metricsCol)

        if (spec.neighborhoodLabel.isNotBlank()) {
            val destPill = row(ctx, Gravity.CENTER, padTopDp = 4).apply {
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#18222F"))
                    cornerRadius = dp(ctx, 50).toFloat()
                    setStroke(dp(ctx, 1), Color.parseColor("#2A3B4F"))
                }
                setPadding(dp(ctx, 8), dp(ctx, 5), dp(ctx, 8), dp(ctx, 5))
            }
            destPill.addView(hudIcon(ctx, R.drawable.ic_hud_pin, riskColor(spec.risk), 12))
            destPill.addView(text(ctx, " ${spec.neighborhoodLabel}", Color.WHITE, 11f, true))
            root.addView(destPill)
        }

        val progress = progressBar(ctx, heightDp = 3, padTopDp = 6)
        root.addView(progress)
        appendTapHintIfNeeded(ctx, root, spec)
        return BuiltOverlayViews(root, badge, progress, widthDp = 248)
    }

    /**
     * 5. Inteligente Animado: Alerta dinâmico de risco/demanda/deslocamento + ação rápida.
     */
    private fun buildSmartAlert(
        ctx: Context,
        spec: OverlayRenderSpec,
        accentColor: Int,
        bgColor: Int,
        profitStr: String,
        profitColor: Int,
        onClose: () -> Unit
    ): BuiltOverlayViews {
        val alertTint = when {
            spec.grade == SemaphoreGrade.CATASTROFE -> Color.parseColor("#B71C1C")
            spec.grade == SemaphoreGrade.RUIM || spec.risk == NeighborhoodRisk.RUIM -> Color.parseColor("#FF5252")
            spec.grade == SemaphoreGrade.MEDIA -> Color.parseColor("#FFB300")
            else -> accentColor
        }
        val root = createContainer(ctx, bgColor, alertTint, cornerDp = 22, padH = 13, padV = 11)
        val top = row(ctx, Gravity.CENTER_VERTICAL)
        val headerBadge = gradeBadge(ctx, spec.grade, spec.autoAccepted, alertTint).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        top.addView(headerBadge)
        top.addView(platformPill(ctx, spec))
        top.addView(closeButton(ctx, onClose))
        root.addView(top)

        root.addView(
            text(ctx, "R$ ${"%.2f".format(spec.fareBrl).replace('.', ',')}", Color.WHITE, 21f, true, padTopDp = 5).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
        )
        val summaryParts = buildList {
            if (spec.showProfit) add("Lucro: $profitStr")
            if (spec.showPerKm) add("R$ ${"%.2f".format(spec.perKm).replace('.', ',')}/km")
            if (spec.showPerHour) add(if (spec.perHour > 0.0) "R$ ${"%.0f".format(spec.perHour)}/h" else "—/h")
            if (spec.showPerMinute) add(if (spec.perMinute > 0.0) "R$ ${"%.2f".format(spec.perMinute).replace('.', ',')}/min" else "—/min")
        }
        if (summaryParts.isNotEmpty()) {
            root.addView(
                text(ctx, summaryParts.joinToString(" • "), profitColor, 11.5f, true).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                }
            )
        }
        root.addView(
            text(ctx, costLineText(spec), costLineColor(spec), 9f, false, padTopDp = 1).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
        )

        val alertMsg = spec.smartAlertMessage ?: when {
            spec.risk == NeighborhoodRisk.RUIM -> "Área de risco (${spec.neighborhoodLabel})"
            spec.grade == SemaphoreGrade.CATASTROFE -> "Catástrofe: paga para trabalhar"
            spec.grade == SemaphoreGrade.OTIMA -> "Zona favorável • Retorno alto"
            else -> "Destino: ${spec.neighborhoodLabel.ifBlank { "Monitorado" }}"
        }
        val alertBox = row(ctx, Gravity.CENTER, padTopDp = 6).apply {
            background = GradientDrawable().apply {
                setColor(applyOpacity(alertTint, 22))
                cornerRadius = dp(ctx, 10).toFloat()
                setStroke(dp(ctx, 1), applyOpacity(alertTint, 65))
            }
            setPadding(dp(ctx, 8), dp(ctx, 6), dp(ctx, 8), dp(ctx, 6))
        }
        alertBox.addView(text(ctx, "⚠ $alertMsg", alertTint, 11f, true).apply {
            gravity = Gravity.CENTER
        })
        root.addView(alertBox)

        val durLabel = formatDurationLabel(spec.durationMin, spec.etaEstimated, compact = false)
        val infoRow = row(ctx, Gravity.CENTER, padTopDp = 6)
        infoRow.addView(hudIcon(ctx, R.drawable.ic_hud_car, Color.parseColor("#C7C9E2"), 12))
        infoRow.addView(text(ctx, " ${"%.1f".format(spec.pickupDistanceKm).replace('.', ',')}km  •  ", Color.parseColor("#C7C9E2"), 11f, false))
        infoRow.addView(hudIcon(ctx, R.drawable.ic_hud_clock, Color.parseColor("#C7C9E2"), 12))
        infoRow.addView(text(ctx, " $durLabel", Color.parseColor("#C7C9E2"), 11f, false))
        root.addView(infoRow)

        val progress = progressBar(ctx, heightDp = 3, padTopDp = 6)
        root.addView(progress)
        appendTapHintIfNeeded(ctx, root, spec)
        return BuiltOverlayViews(root, alertBox, progress, widthDp = 278)
    }

    /**
     * 6. Minimalista Barra: Linha única horizontal limpa sem poluição visual.
     */
    private fun buildMinimalistBar(
        ctx: Context,
        spec: OverlayRenderSpec,
        accentColor: Int,
        bgColor: Int,
        profitStr: String,
        profitColor: Int,
        onClose: () -> Unit
    ): BuiltOverlayViews {
        val root = createContainer(ctx, bgColor, accentColor, cornerDp = 26, padH = 12, padV = 8)
        val strip = row(ctx, Gravity.CENTER_VERTICAL)

        val badge = gradeBadge(ctx, spec.grade, spec.autoAccepted, accentColor)
        strip.addView(badge)

        val fareCol = col(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(ctx, 8)
            }
        }
        fareCol.addView(text(ctx, "R$ ${"%.2f".format(spec.fareBrl).replace('.', ',')}", Color.WHITE, 14f, true))
        if (spec.showPerKm) {
            fareCol.addView(text(ctx, "R$ ${"%.2f".format(spec.perKm).replace('.', ',')}/km", accentColor, 10.5f, true))
        }
        strip.addView(fareCol)

        val profitCol = col(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.9f)
        }
        val durShort = formatDurationLabel(spec.durationMin, spec.etaEstimated, compact = true)
        if (spec.showProfit) {
            profitCol.addView(text(ctx, profitStr, profitColor, 12.5f, true))
        }
        if (spec.showPerMinute && spec.perMinute > 0.0) {
            profitCol.addView(text(ctx, "R$ ${"%.2f".format(spec.perMinute).replace('.', ',')}/min", Color.parseColor("#C7C9E2"), 10f, false))
        }
        profitCol.addView(text(ctx, "${"%.1f".format(spec.pickupDistanceKm).replace('.', ',')}km • $durShort", Color.parseColor("#C7C9E2"), 10f, false))
        strip.addView(profitCol)

        if (spec.neighborhoodLabel.isNotBlank()) {
            strip.addView(
                text(ctx, spec.neighborhoodLabel, riskColor(spec.risk), 11f, true).apply {
                    maxLines = 2
                    setPadding(dp(ctx, 4), 0, dp(ctx, 4), 0)
                    layoutParams = LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1f
                    )
                }
            )
        }
        strip.addView(closeButton(ctx, onClose))
        root.addView(strip)

        val progress = progressBar(ctx, heightDp = 2, padTopDp = 5)
        root.addView(progress)
        return BuiltOverlayViews(root, badge, progress, widthDp = 342)
    }

    private fun iconMetricRow(ctx: Context, @DrawableRes iconRes: Int, label: String, color: Int): LinearLayout {
        return row(ctx, Gravity.CENTER_VERTICAL, padTopDp = 2).apply {
            addView(hudIcon(ctx, iconRes, Color.parseColor("#9DA2C7"), 12))
            addView(text(ctx, " $label", color, 11f, true).apply { maxLines = 2 })
        }
    }

    private fun hudIcon(ctx: Context, @DrawableRes resId: Int, tint: Int, sizeDp: Int): ImageView {
        return ImageView(ctx).apply {
            setImageResource(resId)
            setColorFilter(tint)
            layoutParams = LinearLayout.LayoutParams(dp(ctx, sizeDp), dp(ctx, sizeDp))
        }
    }

    private fun platformPill(ctx: Context, spec: OverlayRenderSpec): View {
        val logo = spec.logoBitmap
        if (logo != null) {
            return ImageView(ctx).apply {
                setImageBitmap(logo)
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(dp(ctx, 26), dp(ctx, 26))
                contentDescription = spec.platformName
            }
        }
        return TextView(ctx).apply {
            text = spec.platformName
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1D2047"))
                cornerRadius = dp(ctx, 8).toFloat()
            }
            setPadding(dp(ctx, 7), dp(ctx, 3), dp(ctx, 7), dp(ctx, 3))
        }
    }

    private fun createProfitBox(
        ctx: Context,
        accentColor: Int,
        profitStr: String,
        profitColor: Int,
        costText: String,
        costColor: Int,
        showCost: Boolean = true
    ): LinearLayout {
        return col(ctx).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#131C26"))
                cornerRadius = dp(ctx, 12).toFloat()
                setStroke(dp(ctx, 1), applyOpacity(accentColor, 65))
            }
            setPadding(dp(ctx, 9), dp(ctx, 5), dp(ctx, 9), dp(ctx, 5))
            addView(text(ctx, "Lucro", Color.parseColor("#94A3B8"), 9.5f, false, maxLines = 1))
            addView(text(ctx, profitStr, profitColor, 13.5f, true, maxLines = 1))
            if (showCost && costText.isNotBlank()) {
                addView(text(ctx, costText, costColor, 8f, false, maxLines = 1))
            }
        }
    }

    private fun gradeBadge(ctx: Context, grade: SemaphoreGrade, autoAccepted: Boolean, accentColor: Int): TextView {
        return TextView(ctx).apply {
            text = if (autoAccepted) "✓ ${grade.label} • AUTO" else "✓ ${grade.label}"
            setTextColor(accentColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                setColor(applyOpacity(accentColor, 20))
                cornerRadius = dp(ctx, 50).toFloat()
                setStroke(dp(ctx, 1), accentColor)
            }
            setPadding(dp(ctx, 9), dp(ctx, 3), dp(ctx, 9), dp(ctx, 3))
        }
    }

    private fun closeButton(ctx: Context, onClose: () -> Unit): TextView {
        return TextView(ctx).apply {
            text = "  ✕"
            setTextColor(Color.parseColor("#8C90B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setOnClickListener { onClose() }
        }
    }

    private fun progressBar(ctx: Context, heightDp: Int = 4, padTopDp: Int = 6): ProgressBar {
        return ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000
            progress = 1000
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, heightDp)).apply {
                topMargin = dp(ctx, padTopDp)
            }
        }
    }

    private fun appendTapHintIfNeeded(ctx: Context, root: LinearLayout, spec: OverlayRenderSpec) {
        if (spec.regMode == OverlayRegistrationMode.TAP_TO_REGISTER && spec.rideId > 0L && !spec.autoAccepted) {
            root.addView(
                text(ctx, "Toque no cartão para aceitar e registrar", Color.parseColor("#FFC800"), 10.5f, false, padTopDp = 4)
            )
        }
    }

    private fun createContainer(
        ctx: Context,
        bgColor: Int,
        borderColor: Int,
        cornerDp: Int,
        padH: Int,
        padV: Int
    ): LinearLayout {
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(bgColor)
                cornerRadius = dp(ctx, cornerDp).toFloat()
                setStroke(dp(ctx, 2), borderColor)
            }
            setPadding(dp(ctx, padH), dp(ctx, padV), dp(ctx, padH), dp(ctx, padV))
            elevation = dp(ctx, 10).toFloat()
        }
    }

    private fun row(ctx: Context, gravityVal: Int, padTopDp: Int = 0, padBottomDp: Int = 0): LinearLayout {
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = gravityVal
            if (padTopDp > 0 || padBottomDp > 0) {
                setPadding(0, dp(ctx, padTopDp), 0, dp(ctx, padBottomDp))
            }
        }
    }

    private fun col(ctx: Context): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
    }

    private fun text(
        ctx: Context,
        value: String,
        color: Int,
        sp: Float,
        bold: Boolean,
        padTopDp: Int = 0,
        maxLines: Int = 3
    ): TextView {
        return TextView(ctx).apply {
            text = value
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
            if (bold) typeface = Typeface.DEFAULT_BOLD
            this.maxLines = maxLines
            // Sem reticências: o card é montado na largura natural do modelo e
            // só depois reduzido por inteiro. Textos longos quebram linha e
            // permanecem visíveis; nada de letra "sumindo" com "...".
            ellipsize = null
            if (padTopDp > 0) setPadding(0, dp(ctx, padTopDp), 0, 0)
        }
    }

    private fun riskColor(risk: NeighborhoodRisk): Int = when (risk) {
        NeighborhoodRisk.BOM -> Color.parseColor("#26D97F")
        NeighborhoodRisk.MEDIO -> Color.parseColor("#F0C449")
        NeighborhoodRisk.RUIM -> Color.parseColor("#F05A5B")
        NeighborhoodRisk.DESCONHECIDO -> Color.parseColor("#94A3B8")
    }

    private fun applyOpacity(color: Int, opacityPercent: Int): Int {
        val alpha = ((opacityPercent.coerceIn(10, 100) / 100f) * 255f).toInt().coerceIn(0, 255)
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    }

    private fun formatDurationLabel(durationMin: Int, estimated: Boolean, compact: Boolean): String {
        if (durationMin <= 0) return "—"
        val suffix = if (compact) "m" else " min"
        return if (estimated) "~${durationMin}$suffix" else "${durationMin}$suffix"
    }

    private fun dp(ctx: Context, value: Int): Int =
        (value * ctx.resources.displayMetrics.density).toInt()
}

private class ReturnBarsView(
    context: Context,
    label: String,
    fillColor: Int
) : View(context) {

    private val level = when (label.trim().lowercase()) {
        "alto" -> 3
        "médio", "medio" -> 2
        else -> 1
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor }
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2A2F55") }
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val bars = 3
        val gap = width * 0.16f
        val barWidth = (width - gap * (bars - 1)) / bars
        val heights = floatArrayOf(0.45f, 0.72f, 1f)
        for (i in 0 until bars) {
            val left = i * (barWidth + gap)
            val top = height - height * heights[i]
            rect.set(left, top, left + barWidth, height.toFloat())
            canvas.drawRoundRect(rect, barWidth / 2f, barWidth / 2f, if (i < level) fill else track)
        }
    }
}

private class ScoreRingGaugeView(
    context: Context,
    private val score: Int,
    private val accentColor: Int
) : View(context) {

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#233242")
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = accentColor
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#9DA2C7")
        textAlign = Paint.Align.CENTER
    }
    private val arcRect = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val density = resources.displayMetrics.density
        val stroke = 6f * density
        trackPaint.strokeWidth = stroke
        fillPaint.strokeWidth = stroke

        val size = width.coerceAtMost(height) - stroke
        val left = (width - size) / 2f
        val top = (height - size) / 2f
        arcRect.set(left, top, left + size, top + size)

        canvas.drawArc(arcRect, -90f, 360f, false, trackPaint)
        canvas.drawArc(arcRect, -90f, 360f * (score.coerceIn(0, 100) / 100f), false, fillPaint)

        textPaint.textSize = 18f * density
        subPaint.textSize = 9f * density
        canvas.drawText("$score", width / 2f, (height / 2f) + (3f * density), textPaint)
        canvas.drawText("/100", width / 2f, (height / 2f) + (14f * density), subPaint)
    }
}

private class CompactBeaconRingView(
    context: Context,
    private val gradeLabel: String,
    private val accentColor: Int
) : View(context) {

    private val fillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(32, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
    }
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = accentColor
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accentColor
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val arcRect = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val density = resources.displayMetrics.density
        val stroke = 4.5f * density
        arcPaint.strokeWidth = stroke

        val size = width.coerceAtMost(height) - stroke
        val left = (width - size) / 2f
        val top = (height - size) / 2f
        arcRect.set(left, top, left + size, top + size)

        canvas.drawCircle(width / 2f, height / 2f, size / 2f, fillBgPaint)
        canvas.drawArc(arcRect, 125f, 290f, false, arcPaint)

        textPaint.textSize = 11.5f * density
        canvas.drawText(gradeLabel, width / 2f, (height / 2f) + (4f * density), textPaint)
    }
}
