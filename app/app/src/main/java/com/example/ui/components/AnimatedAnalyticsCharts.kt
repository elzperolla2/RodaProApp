package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.ai.AiDriverAnalyticsReport
import com.example.ui.sections.DailyChartBar
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertAmberContainer
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaPurpleSubtle
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

data class HourlyEarningsPoint(
    val hourLabel: String,
    val amountBrl: Double
)

data class AiAnalyticsUiState(
    val isLoading: Boolean = false,
    val report: AiDriverAnalyticsReport? = null,
    val errorMessage: String? = null
)

/**
 * Gráfico animado em curva suave (Bezier + gradiente neon) dos ganhos por faixa horária.
 */
@Composable
fun AnimatedHourlyEarningsCurveCard(
    points: List<HourlyEarningsPoint>,
    title: String = "Ritmo de Ganhos por Horário",
    subtitle: String = "Evolução animada ao longo das faixas do dia"
) {
    var revealed by remember(points) { mutableStateOf(false) }
    LaunchedEffect(points) { revealed = true }
    val progress by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "hourly_curve_reveal"
    )

    RodaNorteCard(modifier = Modifier.testTag("animated_hourly_curve_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.ShowChart, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            val peak = points.maxByOrNull { it.amountBrl }
            if (peak != null && peak.amountBrl > 0.0) {
                Surface(shape = RoundedCornerShape(8.dp), color = ProfitGreenContainer) {
                    Text(
                        text = "Pico ${peak.hourLabel}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ProfitGreen,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
        Text(
            subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (points.isEmpty() || points.all { it.amountBrl <= 0.0 }) {
            Text(
                text = "Registre corridas hoje para visualizar a curva animada por horário.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        } else {
            val maxVal = points.maxOf { it.amountBrl }.coerceAtLeast(10.0)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(128.dp)
            ) {
                val padX = 12.dp.toPx()
                val padTop = 14.dp.toPx()
                val padBottom = 10.dp.toPx()
                val chartW = (size.width - padX * 2f).coerceAtLeast(1f)
                val chartH = (size.height - padTop - padBottom).coerceAtLeast(1f)

                // Linhas horizontais sutis de grade
                for (g in 0..2) {
                    val gy = padTop + (chartH / 2f) * g
                    drawLine(
                        color = BorderNavy.copy(alpha = 0.65f),
                        start = Offset(padX, gy),
                        end = Offset(size.width - padX, gy),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val coords = points.mapIndexed { idx, pt ->
                    val x = if (points.size == 1) padX + chartW / 2f
                    else padX + (chartW * idx.toFloat() / (points.size - 1).toFloat())
                    val yRatio = (pt.amountBrl / maxVal).toFloat().coerceIn(0f, 1f) * progress
                    val y = padTop + chartH * (1f - yRatio)
                    Offset(x, y)
                }

                if (coords.size >= 2) {
                    val linePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        for (i in 0 until coords.lastIndex) {
                            val curr = coords[i]
                            val next = coords[i + 1]
                            val midX = (curr.x + next.x) / 2f
                            cubicTo(midX, curr.y, midX, next.y, next.x, next.y)
                        }
                    }

                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(coords.last().x, padTop + chartH)
                        lineTo(coords.first().x, padTop + chartH)
                        close()
                    }

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF38BDF8).copy(alpha = 0.34f),
                                RodaPurple.copy(alpha = 0.04f)
                            ),
                            startY = padTop,
                            endY = padTop + chartH
                        )
                    )

                    drawPath(
                        path = linePath,
                        brush = Brush.horizontalGradient(listOf(RodaPurple, Color(0xFF38BDF8), ProfitGreen)),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                val peakIdx = points.indices.maxByOrNull { points[it].amountBrl } ?: -1
                coords.forEachIndexed { idx, pt ->
                    if (points[idx].amountBrl > 0.0) {
                        val isPeak = idx == peakIdx
                        drawCircle(
                            color = if (isPeak) RodaYellow else Color(0xFF38BDF8),
                            radius = if (isPeak) 5.5.dp.toPx() else 3.5.dp.toPx(),
                            center = pt
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                points.forEach { pt ->
                    Text(
                        text = pt.hourLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = TextMuted
                    )
                }
            }
        }
    }
}

/**
 * Gráfico animado em barras dos últimos 7 dias (Receita Líquida vs Custos Estimados).
 */
@Composable
fun AnimatedWeeklyBarsCard(
    bars: List<DailyChartBar>,
    comparisonDeltaPct: Double?,
    periodLabel: String
) {
    var revealed by remember(bars) { mutableStateOf(false) }
    LaunchedEffect(bars) { revealed = true }
    val animScale by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "weekly_bars_grow"
    )

    RodaNorteCard(modifier = Modifier.testTag("animated_weekly_bars_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Desempenho 7 Dias (Animado)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                Text("Ganhos líquidos (amarelo) × custos estimados (roxo)", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
            Icon(Icons.Filled.BarChart, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(18.dp))
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (bars.isEmpty()) {
            Text(
                text = "Sem corridas registradas nos últimos 7 dias para exibir o comparativo.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        } else {
            val maxVal = bars.maxOfOrNull { maxOf(it.netEarningsBrl, it.estimatedCostBrl) }?.coerceAtLeast(1.0) ?: 1.0
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(135.dp)
            ) {
                val groupW = size.width / bars.size.coerceAtLeast(1)
                val barW = (groupW * 0.28f).coerceAtLeast(7.dp.toPx())
                val gap = 3.dp.toPx()

                bars.forEachIndexed { idx, bar ->
                    val cx = groupW * idx + groupW / 2f
                    val earnH = ((bar.netEarningsBrl / maxVal) * (size.height - 10.dp.toPx())).toFloat() * animScale
                    val costH = ((bar.estimatedCostBrl / maxVal) * (size.height - 10.dp.toPx())).toFloat() * animScale

                    if (earnH > 1f) {
                        drawRoundRect(
                            brush = Brush.verticalGradient(listOf(RodaYellow, Color(0xFFEAB308))),
                            topLeft = Offset(cx - barW - gap / 2f, size.height - earnH),
                            size = Size(barW, earnH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                    if (costH > 1f) {
                        drawRoundRect(
                            brush = Brush.verticalGradient(listOf(RodaPurple, Color(0xFF4F46E5))),
                            topLeft = Offset(cx + gap / 2f, size.height - costH),
                            size = Size(barW, costH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                bars.forEach { bar ->
                    Text(bar.dayLabel, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = TextMuted)
                }
            }
        }

        if (comparisonDeltaPct != null) {
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = BorderNavy)
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null, tint = RodaPurple, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                val sign = if (comparisonDeltaPct >= 0.0) "+" else ""
                Text(
                    text = "$sign${RodaFormatters.percent(comparisonDeltaPct)} vs período anterior ($periodLabel)",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (comparisonDeltaPct >= 0.0) ProfitGreen else AlertAmber
                )
            }
        }
    }
}

/**
 * Painel de Análises & Recomendações Estratégicas via Google AI (Gemini):
 * cruza plataformas x bairros x horários x custos x clima do motorista.
 */
@Composable
fun AiDriverInsightsCard(
    aiState: AiAnalyticsUiState,
    onGenerateInsights: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_driver_insights_card")
    ) {
        Column(
            modifier = Modifier
                .background(Brush.verticalGradient(listOf(Color(0xFF1D1847), CardNavy)))
                .padding(16.dp),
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
                    Surface(
                        shape = CircleShape,
                        color = RodaPurpleSubtle,
                        border = BorderStroke(1.dp, RodaPurple),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(20.dp))
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Consultor IA • Cruzamento de Dados",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = TextPrimary
                        )
                        Text(
                            text = "Plataformas × Bairros × Horários × Custos",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            Button(
                onClick = onGenerateInsights,
                enabled = !aiState.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("ai_generate_insights_button"),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg)
            ) {
                if (aiState.isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = MidnightBg, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Cruzando dados...",
                        fontSize = 13.sp,
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.labelLarge
                    )
                } else {
                    Icon(
                        imageVector = if (aiState.report == null) Icons.Filled.AutoAwesome else Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (aiState.report == null) "Analisar e Gerar" else "Atualizar análise",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            aiState.errorMessage?.let { err ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AlertRedContainer,
                    border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth().testTag("ai_insights_error")
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            aiState.report?.let { report ->
                val animatedScore by animateFloatAsState(
                    targetValue = (report.efficiencyScore / 100f).coerceIn(0f, 1f),
                    animationSpec = tween(700),
                    label = "ai_score_ring"
                )
                val scoreColor = when {
                    report.efficiencyScore >= 75 -> ProfitGreen
                    report.efficiencyScore >= 50 -> RodaYellow
                    else -> AlertRed
                }

                // Placar + Resumo Executivo
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MidnightBg,
                    border = BorderStroke(1.dp, BorderNavy),
                    modifier = Modifier.fillMaxWidth().testTag("ai_insights_result")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(modifier = Modifier.size(58.dp), contentAlignment = Alignment.Center) {
                            Canvas(modifier = Modifier.size(54.dp)) {
                                drawArc(
                                    color = BorderNavy,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = scoreColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * animatedScore,
                                    useCenter = false,
                                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                            Text(
                                text = "${report.efficiencyScore}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = scoreColor
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("DIAGNÓSTICO IA", style = MaterialTheme.typography.labelSmall, color = RodaYellow)
                            Text(
                                text = report.executiveSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                        }
                    }
                }

                // Melhor combinação + Alerta de vazamento
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ProfitGreenContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, ProfitGreen.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Star, contentDescription = null, tint = ProfitGreen, modifier = Modifier.size(18.dp))
                        Column {
                            Text("COMBO MAIS LUCRATIVO", style = MaterialTheme.typography.labelSmall, color = ProfitGreen)
                            Text(report.strongestComboLabel, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AlertAmberContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, AlertAmber.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = AlertAmber, modifier = Modifier.size(18.dp))
                        Column {
                            Text("ONDE VOCÊ PERDE LUCRO", style = MaterialTheme.typography.labelSmall, color = AlertAmber)
                            Text(report.leakageAlert, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                    }
                }

                // Lista de recomendações práticas
                report.recommendations.forEach { rec ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MidnightBg,
                        border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(shape = RoundedCornerShape(6.dp), color = RodaPurpleSubtle) {
                                    Text(
                                        text = rec.category.uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = RodaPurple,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = rec.expectedImpactLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ProfitGreen,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = rec.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            Text(
                                text = rec.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
