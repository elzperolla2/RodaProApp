package com.example.ui.sections

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.time.RodaTime
import com.example.data.local.RidePlatform
import com.example.domain.financial.PeriodMetricsSummary
import com.example.domain.financial.PlatformBreakdown
import com.example.domain.rides.PlatformCatalog
import com.example.ui.components.InteractiveDriverThermometerCard
import com.example.ui.components.PlatformLogoAvatar
import com.example.ui.components.RodaFormatters
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.CardNavyElevated
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KpiCyan
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

private enum class EvolutionStyle(val label: String) {
    CURVE("Curva"),
    BARS("Barras")
}

@Composable
internal fun MetricsChartsTabContent(
    uiState: SectionsUiState,
    metrics: PeriodMetricsSummary?,
    cityLabel: String,
    onToggleRealMode: (Boolean) -> Unit,
    onOpenJourneyClick: (() -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("metrics_charts_tab"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Mode header bar (Real vs Bruto + subtitle)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = CardNavy,
            border = BorderStroke(1.dp, BorderNavy)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "COCKPIT VISUAL AVANÇADO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.7.sp
                        ),
                        color = RodaYellow
                    )
                    Text(
                        text = if (uiState.showRealMetricsMode) {
                            "Exibindo lucro real descontando custos"
                        } else {
                            "Exibindo faturamento bruto das corridas"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (uiState.showRealMetricsMode) {
                        ProfitGreen.copy(alpha = 0.16f)
                    } else {
                        KpiCyan.copy(alpha = 0.16f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (uiState.showRealMetricsMode) {
                            ProfitGreen.copy(alpha = 0.55f)
                        } else {
                            KpiCyan.copy(alpha = 0.55f)
                        }
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onToggleRealMode(!uiState.showRealMetricsMode) }
                        .testTag("metrics_charts_mode_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SwapHoriz,
                            contentDescription = "Alternar entre Lucro Real e Bruto",
                            tint = if (uiState.showRealMetricsMode) ProfitGreen else KpiCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (uiState.showRealMetricsMode) "Modo Real" else "Modo Bruto",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (uiState.showRealMetricsMode) ProfitGreen else KpiCyan
                        )
                    }
                }
            }
        }

        // 1. Cockpit Gauges (Termômetro, R$/Hora, Custos, Eficiência) adapted to Obsidian-Slate
        InteractiveDriverThermometerCard(
            metrics = metrics,
            vehicleIndicators = uiState.vehicleIndicators,
            targetPerKm = uiState.overlayRobotConfig.targetPerKmBrl,
            dailyGoalBrl = uiState.overlayRobotConfig.dailyGoalBrl,
            hasOpenJourney = uiState.hasOpenJourney,
            isRealMode = uiState.showRealMetricsMode,
            onOpenJourneyClick = onOpenJourneyClick
        )

        // 2. Evolução Financeira (Curva Bezier animada / Barras agrupadas)
        EvolutionAdvancedChartCard(
            bars = uiState.dailyChartBars,
            dailyGoalBrl = uiState.overlayRobotConfig.dailyGoalBrl,
            isRealMode = uiState.showRealMetricsMode
        )

        // 3. Distribuição por Plataforma (Donut radial animado + Barras comparativas)
        PlatformDonutAndBarsCard(
            uiState = uiState,
            metrics = metrics
        )

        // 4. Ritmo por Faixa Horária (Horário Ouro)
        HourlyRhythmChartCard(uiState = uiState)

        // 5. Raio-X do Faturamento (Lucro x Combustível x Fixos x Extras)
        FinancialXRayChartCard(uiState = uiState, metrics = metrics)

        // 6. Funil & Qualidade das Ofertas (Semáforo)
        OffersQualityRadarChartCard(uiState = uiState)

        // 7. Rentabilidade por Bairro / Zona
        NeighborhoodPerformanceChartCard(uiState = uiState, cityLabel = cityLabel)
    }
}

@Composable
private fun EvolutionAdvancedChartCard(
    bars: List<DailyChartBar>,
    dailyGoalBrl: Double,
    isRealMode: Boolean
) {
    var style by rememberSaveable { mutableStateOf(EvolutionStyle.CURVE) }
    val series = remember(bars, isRealMode) {
        bars.takeLast(10).map { bar ->
            val net = (bar.netEarningsBrl - bar.estimatedCostBrl)
            val main = if (isRealMode) net else bar.netEarningsBrl
            Triple(bar.dayLabel, main, bar.netEarningsBrl)
        }
    }

    val reveal = remember(series, style) { Animatable(0f) }
    LaunchedEffect(series, style) {
        reveal.snapTo(0f)
        reveal.animateTo(1f, tween(920, easing = FastOutSlowInEasing))
    }

    val pulseTransition = rememberInfiniteTransition(label = "evolution_pulse")
    val nodePulse by pulseTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "evolution_node_pulse"
    )

    val bestDay = series.maxByOrNull { it.second }
    val avgDay = if (series.isNotEmpty()) series.sumOf { it.second } / series.size else 0.0

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chart_evolution_advanced"),
        shape = RoundedCornerShape(20.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, BorderNavy)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(ProfitGreen.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (style == EvolutionStyle.CURVE) {
                                Icons.AutoMirrored.Filled.ShowChart
                            } else {
                                Icons.Filled.BarChart
                            },
                            contentDescription = null,
                            tint = ProfitGreen,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (isRealMode) "EVOLUÇÃO LUCRO × BRUTO" else "EVOLUÇÃO DO FATURAMENTO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.7.sp
                            ),
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Tendência diária vs meta (${RodaFormatters.brl(dailyGoalBrl)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }

                // Style switcher (Curva / Barras) with >= 48.dp touch target
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MidnightBg,
                    border = BorderStroke(1.dp, BorderNavy)
                ) {
                    Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        EvolutionStyle.entries.forEach { option ->
                            val selected = style == option
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 42.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (selected) RodaYellow.copy(alpha = 0.18f) else Color.Transparent)
                                    .clickable { style = option }
                                    .padding(horizontal = 10.dp)
                                    .testTag("metrics_evolution_${option.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                                    ),
                                    color = if (selected) RodaYellow else TextMuted
                                )
                            }
                        }
                    }
                }
            }

            if (series.isEmpty()) {
                Text(
                    text = "Complete corridas para desbloquear a curva animada de evolução diária.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            } else {
                val progress = reveal.value
                AnimatedContent(
                    targetState = style,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "evolution_chart_style"
                ) { activeStyle ->
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                    ) {
                        val topPad = 14.dp.toPx()
                        val bottomPad = 24.dp.toPx()
                        val sidePad = 10.dp.toPx()
                        val chartW = (size.width - sidePad * 2f).coerceAtLeast(1f)
                        val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                        val maxVal = maxOf(
                            series.maxOf { maxOf(it.second, it.third) },
                            dailyGoalBrl.takeIf { it > 0.0 } ?: 100.0,
                            50.0
                        ).toFloat() * 1.12f
                        val minVal = (series.minOfOrNull { it.second } ?: 0.0).coerceAtMost(0.0).toFloat()
                        val span = (maxVal - minVal).coerceAtLeast(1f)

                        fun yFor(v: Double): Float {
                            val ratio = ((v.toFloat() - minVal) / span).coerceIn(0f, 1f)
                            return topPad + chartH * (1f - ratio)
                        }

                        // Grid lines
                        val labelPaint = Paint().apply {
                            isAntiAlias = true
                            color = TextMuted.toArgb()
                            textSize = 9.5.sp.toPx()
                            textAlign = Paint.Align.CENTER
                            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        }
                        listOf(0.25f, 0.5f, 0.75f).forEach { f ->
                            val gy = topPad + chartH * f
                            drawLine(
                                color = BorderNavy.copy(alpha = 0.55f),
                                start = Offset(sidePad, gy),
                                end = Offset(sidePad + chartW, gy),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        // Dashed daily goal reference line
                        if (dailyGoalBrl > 0.0) {
                            val goalY = yFor(dailyGoalBrl)
                            drawLine(
                                color = RodaYellow.copy(alpha = 0.72f),
                                start = Offset(sidePad, goalY),
                                end = Offset(sidePad + chartW, goalY),
                                strokeWidth = 1.3.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                            )
                        }

                        val count = series.size
                        val stepX = if (count > 1) chartW / (count - 1).toFloat() else chartW / 2f

                        if (activeStyle == EvolutionStyle.CURVE) {
                            val mainPts = series.mapIndexed { idx, item ->
                                val x = if (count == 1) sidePad + chartW / 2f else sidePad + idx * stepX
                                Offset(x, yFor(item.second))
                            }
                            val grossPts = series.mapIndexed { idx, item ->
                                val x = if (count == 1) sidePad + chartW / 2f else sidePad + idx * stepX
                                Offset(x, yFor(item.third))
                            }

                            fun buildSmoothPath(pts: List<Offset>): Path {
                                return Path().apply {
                                    if (pts.isEmpty()) return@apply
                                    moveTo(pts.first().x, pts.first().y)
                                    for (i in 1 until pts.size) {
                                        val prev = pts[i - 1]
                                        val cur = pts[i]
                                        val midX = (prev.x + cur.x) / 2f
                                        cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
                                    }
                                }
                            }

                            if (mainPts.size >= 2) {
                                // Secondary gross line (subtle cyan)
                                val grossPath = buildSmoothPath(grossPts)
                                val grossMeasure = PathMeasure().apply { setPath(grossPath, false) }
                                val animatedGross = Path()
                                grossMeasure.getSegment(0f, grossMeasure.length * progress, animatedGross, true)
                                drawPath(
                                    path = animatedGross,
                                    color = KpiCyan.copy(alpha = 0.52f),
                                    style = Stroke(
                                        width = 1.8.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                                    )
                                )

                                // Main profit curve + area gradient
                                val mainPath = buildSmoothPath(mainPts)
                                val mainMeasure = PathMeasure().apply { setPath(mainPath, false) }
                                val animatedMain = Path()
                                mainMeasure.getSegment(0f, mainMeasure.length * progress, animatedMain, true)

                                val lastRevealX = sidePad + chartW * progress
                                val areaPath = Path().apply {
                                    addPath(animatedMain)
                                    lineTo(lastRevealX.coerceAtLeast(mainPts.first().x), topPad + chartH)
                                    lineTo(mainPts.first().x, topPad + chartH)
                                    close()
                                }
                                drawPath(
                                    path = areaPath,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(ProfitGreen.copy(alpha = 0.30f), Color.Transparent),
                                        startY = topPad,
                                        endY = topPad + chartH
                                    )
                                )
                                drawPath(
                                    path = animatedMain,
                                    brush = Brush.horizontalGradient(listOf(KpiCyan, ProfitGreen)),
                                    style = Stroke(
                                        width = 3.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            }

                            // Nodes + X-axis labels
                            mainPts.forEachIndexed { idx, pt ->
                                val itemReveal = ((progress * count) - idx).coerceIn(0f, 1f)
                                if (itemReveal > 0.05f) {
                                    val isLast = idx == mainPts.lastIndex
                                    val dotColor = if (series[idx].second >= 0.0) ProfitGreen else AlertRed
                                    if (isLast) {
                                        drawCircle(
                                            color = dotColor.copy(alpha = 0.25f * nodePulse),
                                            radius = 9.dp.toPx() * itemReveal,
                                            center = pt
                                        )
                                    }
                                    drawCircle(
                                        color = MidnightBg,
                                        radius = 4.2.dp.toPx() * itemReveal,
                                        center = pt
                                    )
                                    drawCircle(
                                        color = dotColor,
                                        radius = 2.8.dp.toPx() * itemReveal,
                                        center = pt
                                    )
                                }
                                drawContext.canvas.nativeCanvas.drawText(
                                    series[idx].first.take(4),
                                    pt.x,
                                    size.height - 4.dp.toPx(),
                                    labelPaint
                                )
                            }
                        } else {
                            // Grouped bars (Bruto + Lucro)
                            val slotW = chartW / count.coerceAtLeast(1).toFloat()
                            val barW = (slotW * 0.26f).coerceIn(6.dp.toPx(), 16.dp.toPx())
                            val zeroY = yFor(0.0)
                            series.forEachIndexed { idx, (label, netVal, grossVal) ->
                                val stagger = ((progress * 1.25f) - idx * 0.04f).coerceIn(0f, 1f)
                                val cx = sidePad + slotW * idx + slotW / 2f
                                val grossTop = yFor(grossVal * stagger)
                                val netTop = yFor(netVal * stagger)

                                // Gross bar
                                drawRoundRect(
                                    color = KpiCyan.copy(alpha = 0.45f),
                                    topLeft = Offset(cx - barW - 2.dp.toPx(), grossTop),
                                    size = Size(barW, (zeroY - grossTop).coerceAtLeast(3.dp.toPx())),
                                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                )
                                // Net profit bar
                                val netColor = if (netVal >= 0.0) ProfitGreen else AlertRed
                                val topBar = minOf(netTop, zeroY)
                                val barH = kotlin.math.abs(zeroY - netTop).coerceAtLeast(3.dp.toPx())
                                drawRoundRect(
                                    brush = Brush.verticalGradient(listOf(netColor, netColor.copy(alpha = 0.65f))),
                                    topLeft = Offset(cx + 2.dp.toPx(), topBar),
                                    size = Size(barW, barH),
                                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                )
                                drawContext.canvas.nativeCanvas.drawText(
                                    label.take(4),
                                    cx,
                                    size.height - 4.dp.toPx(),
                                    labelPaint
                                )
                            }
                        }
                    }
                }

                // Legend + Summary footer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        ChartLegendPill(ProfitGreen, if (isRealMode) "Lucro" else "Bruto")
                        if (isRealMode) ChartLegendPill(KpiCyan, "Bruto")
                        ChartLegendPill(RodaYellow, "Meta")
                    }
                    Text(
                        text = bestDay?.let { "Pico: ${it.first} (${RodaFormatters.brl(it.second)})" } ?: "Média: ${RodaFormatters.brl(avgDay)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = ProfitGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun PlatformDonutAndBarsCard(
    uiState: SectionsUiState,
    metrics: PeriodMetricsSummary?
) {
    val breakdowns = remember(metrics?.platformBreakdowns, uiState.registeredRides, uiState.selectedPeriod) {
        val fromMetrics = metrics?.platformBreakdowns.orEmpty()
        if (fromMetrics.isNotEmpty()) {
            fromMetrics.sortedByDescending { it.grossRevenueBrl }
        } else {
            val startMs = periodStartMillis(uiState.selectedPeriod)
            val periodRides = uiState.registeredRides.filter { it.timestampMillis >= startMs }
            val totalNet = periodRides.sumOf { it.netPlatformAmount }.coerceAtLeast(1.0)
            periodRides.groupBy { resolveRidePlatform(it.platform) }.map { (plat, list) ->
                val gross = list.sumOf { it.grossAmount }
                val net = list.sumOf { it.netPlatformAmount }
                val cost = list.sumOf { it.estimatedCostBrl }
                val profit = net - cost
                PlatformBreakdown(
                    platformKey = plat.name,
                    displayName = plat.displayName,
                    ridesCount = list.size,
                    grossRevenueBrl = gross,
                    netEarningsBrl = net,
                    estimatedCostBrl = cost,
                    realNetProfitBrl = profit,
                    sharePercent = (net / totalNet) * 100.0
                )
            }.sortedByDescending { it.netEarningsBrl }
        }
    }

    val totalValue = remember(breakdowns, uiState.showRealMetricsMode) {
        breakdowns.sumOf { item ->
            val v = if (uiState.showRealMetricsMode) item.realNetProfitBrl else item.grossRevenueBrl
            v.coerceAtLeast(0.0)
        }.coerceAtLeast(1.0)
    }

    val sweepAnim = remember(breakdowns, uiState.showRealMetricsMode) { Animatable(0f) }
    LaunchedEffect(breakdowns, uiState.showRealMetricsMode) {
        sweepAnim.snapTo(0f)
        sweepAnim.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
    }

    val leader = breakdowns.firstOrNull()
    val ptBr = Locale("pt", "BR")

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chart_platform_donut"),
        shape = RoundedCornerShape(20.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, BorderNavy)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(RodaYellow.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DonutLarge,
                            contentDescription = null,
                            tint = RodaYellow,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "PARTICIPAÇÃO POR APLICATIVO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.7.sp
                            ),
                            color = TextSecondary
                        )
                        Text(
                            text = if (uiState.showRealMetricsMode) "Fatia do lucro real por app" else "Fatia do faturamento bruto por app",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
            }

            if (breakdowns.isEmpty()) {
                Text(
                    text = "Sem corridas registradas neste período para gerar o gráfico de aplicativos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Radial Animated Donut
                    Box(
                        modifier = Modifier.size(126.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(122.dp)) {
                            val strokeW = 16.dp.toPx()
                            val inset = strokeW / 2f + 3.dp.toPx()
                            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                            val arcTopLeft = Offset(inset, inset)

                            drawArc(
                                color = Color(0xFF1A2532),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = Stroke(width = strokeW)
                            )

                            val gapDeg = if (breakdowns.size > 1) 4f else 0f
                            val availableDeg = (360f - gapDeg * breakdowns.size).coerceAtLeast(10f)
                            var startAngle = -90f
                            breakdowns.forEach { item ->
                                val plat = runCatching { RidePlatform.valueOf(item.platformKey) }.getOrNull()
                                    ?: PlatformCatalog.inferPlatform(item.platformKey, null, item.displayName)
                                val color = platformChartAccentColor(plat)
                                val itemVal = if (uiState.showRealMetricsMode) {
                                    item.realNetProfitBrl.coerceAtLeast(0.0)
                                } else {
                                    item.grossRevenueBrl.coerceAtLeast(0.0)
                                }
                                val sliceFraction = (itemVal / totalValue).toFloat().coerceIn(0.02f, 1f)
                                val sweep = (availableDeg * sliceFraction) * sweepAnim.value
                                drawArc(
                                    color = color,
                                    startAngle = startAngle,
                                    sweepAngle = sweep.coerceAtLeast(2f),
                                    useCenter = false,
                                    topLeft = arcTopLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                                )
                                startAngle += sweep + gapDeg
                            }
                        }

                        // Center Donut KPI
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = leader?.let { "%.0f%%".format(ptBr, it.sharePercent.coerceIn(0.0, 100.0)) } ?: "--",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = TextPrimary
                            )
                            Text(
                                text = leader?.displayName?.take(10) ?: "",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = RodaYellow,
                                maxLines = 1
                            )
                        }
                    }

                    // Breakdown animated bars column
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        breakdowns.take(4).forEach { item ->
                            val plat = runCatching { RidePlatform.valueOf(item.platformKey) }.getOrNull()
                                ?: PlatformCatalog.inferPlatform(item.platformKey, null, item.displayName)
                            val accent = platformChartAccentColor(plat)
                            val displayedVal = if (uiState.showRealMetricsMode) item.realNetProfitBrl else item.grossRevenueBrl
                            val barRatio = ((displayedVal.coerceAtLeast(0.0) / totalValue).toFloat() * sweepAnim.value)
                                .coerceIn(0.05f, 1f)

                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        PlatformLogoAvatar(
                                            platform = plat,
                                            platformName = item.displayName,
                                            size = 20.dp
                                        )
                                        Text(
                                            text = "${item.displayName} (${item.ridesCount})",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = RodaFormatters.brl(displayedVal),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = accent
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(Color(0xFF1A2532))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(barRatio)
                                            .clip(RoundedCornerShape(50))
                                            .background(accent)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class TimeWindowBucket(
    val label: String,
    val startHour: Int,
    val endHour: Int,
    val amountBrl: Double,
    val ridesCount: Int
)

@Composable
private fun HourlyRhythmChartCard(uiState: SectionsUiState) {
    val buckets = remember(uiState.registeredRides, uiState.hourlyEarningsPoints, uiState.selectedPeriod, uiState.showRealMetricsMode) {
        val defs = listOf(
            Triple("00-06", 0, 6),
            Triple("06-09", 6, 9),
            Triple("09-12", 9, 12),
            Triple("12-15", 12, 15),
            Triple("15-18", 15, 18),
            Triple("18-21", 18, 21),
            Triple("21-00", 21, 24)
        )
        val startMs = periodStartMillis(uiState.selectedPeriod)
        val periodRides = uiState.registeredRides.filter { it.timestampMillis >= startMs }
        val sums = DoubleArray(defs.size)
        val counts = IntArray(defs.size)

        if (periodRides.isNotEmpty()) {
            periodRides.forEach { ride ->
                val h = RodaTime.hourOfDay(ride.timestampMillis)
                val idx = defs.indexOfFirst { h in it.second until it.third }.takeIf { it >= 0 } ?: 0
                val amount = if (uiState.showRealMetricsMode) {
                    (ride.grossAmount - ride.estimatedCostBrl).coerceAtLeast(0.0)
                } else {
                    ride.grossAmount.coerceAtLeast(0.0)
                }
                sums[idx] += amount
                counts[idx] += 1
            }
        } else {
            uiState.hourlyEarningsPoints.forEach { pt ->
                val h = pt.hourLabel.takeWhile { it.isDigit() }.toIntOrNull() ?: 12
                val idx = defs.indexOfFirst { h in it.second until it.third }.takeIf { it >= 0 } ?: 0
                sums[idx] += pt.amountBrl.coerceAtLeast(0.0)
                if (pt.amountBrl > 0.0) counts[idx] += 1
            }
        }

        defs.mapIndexed { idx, (label, s, e) ->
            TimeWindowBucket(label, s, e, sums[idx], counts[idx])
        }
    }

    val totalAmount = buckets.sumOf { it.amountBrl }
    val peakBucket = buckets.maxByOrNull { it.amountBrl }?.takeIf { it.amountBrl > 0.0 }
    val maxVal = (buckets.maxOfOrNull { it.amountBrl } ?: 1.0).coerceAtLeast(1.0)

    val anim = remember(buckets) { Animatable(0f) }
    LaunchedEffect(buckets) {
        anim.snapTo(0f)
        anim.animateTo(1f, tween(840, easing = FastOutSlowInEasing))
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chart_hourly_rhythm"),
        shape = RoundedCornerShape(20.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, BorderNavy)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(KpiCyan.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = KpiCyan,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "RITMO POR FAIXA HORÁRIA",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.7.sp
                            ),
                            color = TextSecondary
                        )
                        Text(
                            text = "Descubra seu horário mais lucrativo",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }

                if (peakBucket != null) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = RodaYellow.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = "Ouro: ${peakBucket.label}h",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = RodaYellow,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (totalAmount <= 0.0) {
                Text(
                    text = "As faixas horárias serão preenchidas automaticamente conforme você registra corridas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(126.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    buckets.forEachIndexed { idx, bucket ->
                        val isPeak = peakBucket != null && bucket.label == peakBucket.label
                        val stagger = ((anim.value * 1.25f) - idx * 0.05f).coerceIn(0f, 1f)
                        val frac = ((bucket.amountBrl / maxVal).toFloat() * stagger).coerceIn(0.05f, 1f)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            Text(
                                text = if (bucket.amountBrl > 0.0) "${bucket.amountBrl.roundToInt()}" else "0",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 9.5.sp,
                                    fontWeight = if (isPeak) FontWeight.ExtraBold else FontWeight.Medium
                                ),
                                color = if (isPeak) RodaYellow else TextMuted,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.68f)
                                    .weight(1f),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(frac)
                                        .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                                        .background(
                                            if (isPeak) {
                                                Brush.verticalGradient(listOf(RodaYellow, ProfitGreen))
                                            } else if (bucket.amountBrl > 0.0) {
                                                Brush.verticalGradient(listOf(KpiCyan, KpiCyan.copy(alpha = 0.45f)))
                                            } else {
                                                Brush.verticalGradient(listOf(CardNavyElevated, CardNavyElevated))
                                            }
                                        )
                                )
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(
                                text = bucket.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = if (isPeak) FontWeight.ExtraBold else FontWeight.Medium
                                ),
                                color = if (isPeak) RodaYellow else TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartLegendPill(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
    }
}
