package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.financial.MonthlyGoalAnalytics
import com.example.domain.financial.MonthlyPaceStatus
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertAmberContainer
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.CardNavyElevated
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NightNavy
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaPurpleSubtle
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs

@Composable
fun GoalProgressDashboardCard(
    analytics: MonthlyGoalAnalytics,
    isRealMode: Boolean,
    defaultExpandedDetails: Boolean = false,
    onEditGoalClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showRedistributionDetails by rememberSaveable { mutableStateOf(defaultExpandedDetails) }

    val paceColor = when (analytics.paceStatus) {
        MonthlyPaceStatus.ACIMA_DO_RITMO -> ProfitGreen
        MonthlyPaceStatus.NO_RITMO -> RodaYellow
        MonthlyPaceStatus.ATENCAO -> AlertAmber
        MonthlyPaceStatus.ABAIXO -> AlertRed
    }
    val paceBg = when (analytics.paceStatus) {
        MonthlyPaceStatus.ACIMA_DO_RITMO -> ProfitGreenContainer
        MonthlyPaceStatus.NO_RITMO -> Color(0xFF312A0D)
        MonthlyPaceStatus.ATENCAO -> AlertAmberContainer
        MonthlyPaceStatus.ABAIXO -> AlertRedContainer
    }

    val safeDailyGoal = analytics.adjustedDailyGoalTodayBrl.coerceAtLeast(1.0)
    val dailyRatio = (analytics.todayEarnedBrl / safeDailyGoal).toFloat().coerceIn(0f, 1f)
    val animatedDailyRatio by animateFloatAsState(
        targetValue = dailyRatio,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "dashboard_daily_goal_ring"
    )
    val dailyPct = ((analytics.todayEarnedBrl / safeDailyGoal) * 100.0).toInt().coerceAtLeast(0)

    val monthEarnedSelected = if (isRealMode) analytics.monthEarnedNetRealBrl else analytics.monthEarnedGrossBrl
    val safeMonthlyGoal = analytics.monthlyGoalBrl.coerceAtLeast(1.0)
    val monthRatio = (monthEarnedSelected / safeMonthlyGoal).toFloat().coerceIn(0f, 1f)
    val animatedMonthRatio by animateFloatAsState(
        targetValue = monthRatio,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "dashboard_monthly_bar"
    )
    val projectedRatio = (analytics.projectedMonthEndBrl / safeMonthlyGoal).toFloat().coerceIn(0f, 1f)

    RodaNorteCard(
        modifier = modifier.testTag("goal_progress_dashboard_card"),
        borderColor = RodaPurpleBorder.copy(alpha = 0.6f)
    ) {
        // Cabeçalho compacto com título, ritmo e atalho de edição
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.Flag,
                    contentDescription = null,
                    tint = RodaYellow,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Metas Financeiras",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Text(
                        text = "${analytics.monthLabel} • ${if (analytics.carryoverEnabled) "Diluição ativa" else "Meta fixa"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusPill(
                    text = analytics.paceStatus.label,
                    dotColor = paceColor,
                    containerColor = paceBg,
                    textColor = paceColor
                )
                IconButton(
                    onClick = onEditGoalClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("goal_edit_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Configurar metas",
                        tint = RodaYellow,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Bloco Diário (Anel + Meta Ajustada vs Base) com visual leve sem dupla borda
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("metrics_daily_goal_card"),
            shape = RoundedCornerShape(16.dp),
            color = MidnightBg.copy(alpha = 0.55f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "META DE HOJE${if (analytics.carryoverEnabled && abs(analytics.dailyRedistributionDeltaBrl) >= 1.0) " (AJUSTADA)" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = RodaFormatters.brl(analytics.adjustedDailyGoalTodayBrl),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (analytics.todayShortfallBrl <= 0.0) {
                            "Meta batida hoje! (+${RodaFormatters.brl(analytics.todayEarnedBrl)})"
                        } else {
                            "Hoje: ${RodaFormatters.brl(analytics.todayEarnedBrl)} • Faltam ${RodaFormatters.brl(analytics.todayShortfallBrl)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (analytics.todayShortfallBrl <= 0.0) ProfitGreen else TextSecondary
                    )
                    if (analytics.carryoverEnabled) {
                        Spacer(modifier = Modifier.height(4.dp))
                        val deltaSign = if (analytics.dailyRedistributionDeltaBrl >= 0.0) "+" else ""
                        Text(
                            text = "Base ${RodaFormatters.brl(analytics.baseDailyGoalBrl)}/dia ($deltaSign${RodaFormatters.brl(analytics.dailyRedistributionDeltaBrl)} ajuste)",
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                analytics.dailyRedistributionDeltaBrl > 1.0 -> AlertAmber
                                analytics.dailyRedistributionDeltaBrl < -1.0 -> ProfitGreen
                                else -> TextMuted
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Box(modifier = Modifier.size(90.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 8.5.dp.toPx()
                        val glowStroke = 13.dp.toPx()
                        val sweep = 360f * animatedDailyRatio
                        drawArc(
                            color = BorderNavy.copy(alpha = 0.75f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                        if (sweep > 1f) {
                            drawArc(
                                color = (if (dailyPct >= 100) ProfitGreen else RodaYellow).copy(alpha = 0.22f),
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                style = Stroke(width = glowStroke, cap = StrokeCap.Round)
                            )
                            drawArc(
                                brush = Brush.sweepGradient(
                                    colors = listOf(RodaPurple, RodaYellow, ProfitGreen, RodaPurple)
                                ),
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                            val rad = Math.toRadians((-90f + sweep).toDouble())
                            val radius = (size.minDimension - stroke) / 2f
                            val tipX = (size.width / 2f) + (kotlin.math.cos(rad) * radius).toFloat()
                            val tipY = (size.height / 2f) + (kotlin.math.sin(rad) * radius).toFloat()
                            drawCircle(
                                color = if (dailyPct >= 100) ProfitGreen else RodaYellow,
                                radius = 4.5.dp.toPx(),
                                center = Offset(tipX, tipY)
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$dailyPct%",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (dailyPct >= 100) ProfitGreen else TextPrimary
                        )
                        Text(
                            text = if (dailyPct >= 100) "batida!" else "hoje",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (dailyPct >= 100) ProfitGreen else TextMuted,
                            fontSize = 9.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Bloco Mensal + Projeção visual
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("metrics_monthly_projection_card"),
            shape = RoundedCornerShape(16.dp),
            color = MidnightBg.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, BorderNavy)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = RodaPurple, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "META DO MÊS (${if (isRealMode) "REAL" else "BRUTO"})",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    Text(
                        text = "${RodaFormatters.brl(monthEarnedSelected)} / ${RodaFormatters.brl(analytics.monthlyGoalBrl)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = RodaYellow
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Gráfico mensal com marcos de 25/50/75%, projeção e brilho na ponta
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                ) {
                    val cy = size.height / 2f
                    val barH = 11.dp.toPx()
                    drawRoundRect(
                        color = BorderNavy,
                        topLeft = Offset(0f, cy - barH / 2f),
                        size = Size(size.width, barH),
                        cornerRadius = CornerRadius(barH, barH)
                    )
                    // Barra translúcida da projeção
                    if (projectedRatio > animatedMonthRatio) {
                        drawRoundRect(
                            color = paceColor.copy(alpha = 0.25f),
                            topLeft = Offset(0f, cy - barH / 2f),
                            size = Size((size.width * projectedRatio).coerceAtLeast(barH), barH),
                            cornerRadius = CornerRadius(barH, barH)
                        )
                    }
                    // Barra sólida com gradiente do acumulado atual
                    if (animatedMonthRatio > 0f) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(listOf(RodaPurple, RodaYellow, paceColor)),
                            topLeft = Offset(0f, cy - barH / 2f),
                            size = Size((size.width * animatedMonthRatio).coerceAtLeast(barH), barH),
                            cornerRadius = CornerRadius(barH, barH)
                        )
                    }
                    // Marcos de 25%, 50%, 75%
                    listOf(0.25f, 0.5f, 0.75f).forEach { tick ->
                        val tx = size.width * tick
                        drawLine(
                            color = MidnightBg.copy(alpha = 0.7f),
                            start = Offset(tx, cy - barH / 2f),
                            end = Offset(tx, cy + barH / 2f),
                            strokeWidth = 1.5.dp.toPx()
                        )
                    }
                    // Marcador de projeção com halo
                    val markerX = (size.width * projectedRatio).coerceIn(6.dp.toPx(), size.width - 6.dp.toPx())
                    drawCircle(color = paceColor.copy(alpha = 0.28f), radius = 8.dp.toPx(), center = Offset(markerX, cy))
                    drawCircle(color = paceColor, radius = 4.5.dp.toPx(), center = Offset(markerX, cy))
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Atingido: ${RodaFormatters.percent(analytics.monthAttainmentPercent)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Text(
                        text = "Projeção: ${RodaFormatters.brl(analytics.projectedMonthEndBrl)} (${"%.0f".format(analytics.projectedAttainmentPercent)}%)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = paceColor
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Dias: ${analytics.workedDaysCount}/${analytics.plannedWorkDaysPerMonth} (${analytics.remainingWorkDaysIncludingToday} rest.)",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Text(
                        text = "Média/dia: ${RodaFormatters.brl(analytics.currentDailyAverageBrl)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Sub-botão limpo para expandir/recolher a matemática da redistribuição automática
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { showRedistributionDetails = !showRedistributionDetails }
                .testTag("goal_redistribution_toggle_button"),
            shape = RoundedCornerShape(12.dp),
            color = if (analytics.carryoverEnabled) RodaPurpleSubtle else CardNavyElevated,
            border = BorderStroke(1.dp, if (analytics.carryoverEnabled) RodaPurpleBorder else BorderNavy)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = if (analytics.carryoverEnabled) RodaYellow else TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            !analytics.carryoverEnabled -> "Redistribuição automática desativada"
                            analytics.todayShortfallBrl > 0.0 && analytics.remainingWorkDaysIncludingToday > 1 ->
                                "Próx. dias: ${RodaFormatters.brl(analytics.projectedNextDaysGoalBrl)}/dia (se fechar hoje)"
                            analytics.carryoverDeltaBrl > 1.0 ->
                                "Saldo anterior diluído: +${RodaFormatters.brl(analytics.dailyRedistributionDeltaBrl.coerceAtLeast(0.0))}/dia"
                            else -> "Detalhes da redistribuição & projeção"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (showRedistributionDetails) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = "Expandir redistribuição",
                    tint = RodaYellow,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        AnimatedVisibility(visible = showRedistributionDetails) {
            RedistributionBreakdownPanel(
                analytics = analytics,
                onEditGoalClick = onEditGoalClick
            )
        }
    }
}

@Composable
private fun RedistributionBreakdownPanel(
    analytics: MonthlyGoalAnalytics,
    onEditGoalClick: () -> Unit
) {
    val upcomingDays = (analytics.remainingWorkDaysIncludingToday - 1).coerceAtLeast(0)
    val maxBar = maxOf(
        analytics.baseDailyGoalBrl,
        analytics.adjustedDailyGoalTodayBrl,
        analytics.projectedNextDaysGoalBrl,
        1.0
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .testTag("goal_redistribution_panel"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MidnightBg,
            border = BorderStroke(1.dp, BorderNavy)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "COMO O SALDO É REDISTRIBUÍDO",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = RodaYellow
                )

                // Comparativo visual em barras: Base vs Hoje vs Próximos Dias
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    RedistributionBarColumn(
                        label = "Base/dia",
                        valueBrl = analytics.baseDailyGoalBrl,
                        maxVal = maxBar,
                        barColor = RodaPurple,
                        modifier = Modifier.weight(1f)
                    )
                    RedistributionBarColumn(
                        label = "Hoje",
                        valueBrl = analytics.adjustedDailyGoalTodayBrl,
                        maxVal = maxBar,
                        barColor = RodaYellow,
                        modifier = Modifier.weight(1f)
                    )
                    RedistributionBarColumn(
                        label = if (upcomingDays > 0) "Próx. ${upcomingDays}d" else "Restante",
                        valueBrl = analytics.projectedNextDaysGoalBrl,
                        maxVal = maxBar,
                        barColor = if (analytics.projectedNextDaysGoalBrl > analytics.baseDailyGoalBrl * 1.08) AlertAmber else ProfitGreen,
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider(color = BorderNavy)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Saldo restante no mês", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    Text(
                        RodaFormatters.brl(analytics.remainingMonthlyTargetBrl),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (analytics.carryoverDeltaBrl >= 0) "Déficit de dias anteriores" else "Superávit acumulado",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                    Text(
                        text = if (analytics.carryoverDeltaBrl >= 0) {
                            RodaFormatters.brl(analytics.carryoverDeltaBrl)
                        } else {
                            "+${RodaFormatters.brl(-analytics.carryoverDeltaBrl)}"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = if (analytics.carryoverDeltaBrl > 1.0) AlertAmber else ProfitGreen
                    )
                }

                Text(
                    text = when {
                        !analytics.carryoverEnabled ->
                            "Modo fixo ativo. Ative a diluição automática para redistribuir automaticamente eventuais dias abaixo da meta."
                        upcomingDays > 0 && analytics.todayShortfallBrl > 0.0 ->
                            "Se o dia encerrar agora, os ${RodaFormatters.brl(analytics.remainingMonthlyTargetBrl)} restantes do mês serão diluídos em $upcomingDays dias úteis → ${RodaFormatters.brl(analytics.projectedNextDaysGoalBrl)}/dia."
                        else ->
                            "Excelente! Você está em dia com a meta acumulada para fechar ${RodaFormatters.brl(analytics.monthlyGoalBrl)} no mês."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )

                if (!analytics.bestDaySummary.isNullOrBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.TrendingUp, contentDescription = null, tint = ProfitGreen, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Melhor dia do mês: ${analytics.bestDaySummary}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ProfitGreen
                        )
                    }
                }
            }
        }

        Button(
            onClick = onEditGoalClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("goal_configure_modal_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = CardNavyElevated, contentColor = RodaYellow),
            border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.5f))
        ) {
            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Configurar Meta Mensal & Diluição")
        }
    }
}

@Composable
private fun RedistributionBarColumn(
    label: String,
    valueBrl: Double,
    maxVal: Double,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    val ratio = (valueBrl / maxVal).toFloat().coerceIn(0.08f, 1f)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = RodaFormatters.brl(valueBrl),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = barColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(CardNavy),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((48 * ratio).dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(barColor.copy(alpha = 0.85f))
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            fontSize = 10.sp
        )
    }
}

@Composable
fun EditMonthlyAndDailyGoalDialog(
    currentMonthlyGoal: Double,
    currentPlannedWorkDays: Int,
    currentCarryoverEnabled: Boolean,
    onConfirm: (monthlyGoalBrl: Double, plannedWorkDays: Int, enableCarryover: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var monthlyInput by remember { mutableStateOf("%.0f".format(currentMonthlyGoal)) }
    var daysInput by remember { mutableStateOf(currentPlannedWorkDays.toString()) }
    var enableCarryover by remember { mutableStateOf(currentCarryoverEnabled) }

    val parsedMonthly = monthlyInput.replace(',', '.').toDoubleOrNull()
    val parsedDays = daysInput.toIntOrNull()?.coerceIn(1, 31)
    val baseDailyPreview = if (parsedMonthly != null && parsedMonthly > 0.0 && parsedDays != null) {
        parsedMonthly / parsedDays.toDouble()
    } else null

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightNavy,
        title = { Text("Meta Mensal & Diluição", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = monthlyInput,
                    onValueChange = { monthlyInput = it },
                    label = { Text("Quanto quer faturar no mês (R$)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("monthly_goal_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RodaYellow,
                        unfocusedBorderColor = RodaPurpleBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                OutlinedTextField(
                    value = daysInput,
                    onValueChange = { daysInput = it },
                    label = { Text("Dias planejados de trabalho/mês") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("monthly_days_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RodaYellow,
                        unfocusedBorderColor = RodaPurpleBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                if (baseDailyPreview != null) {
                    Text(
                        text = "Meta base por dia: ${RodaFormatters.brl(baseDailyPreview)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ProfitGreen
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Diluir saldo automaticamente", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Text(
                            "Se não atingir a meta hoje, o restante é redistribuído nos próximos dias do mês.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    Switch(
                        checked = enableCarryover,
                        onCheckedChange = { enableCarryover = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = MidnightBg, checkedTrackColor = ProfitGreen)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val m = monthlyInput.replace(',', '.').toDoubleOrNull()
                    val d = daysInput.toIntOrNull()?.coerceIn(1, 31) ?: 26
                    if (m != null && m > 0.0) onConfirm(m, d, enableCarryover)
                },
                colors = ButtonDefaults.buttonColors(containerColor = RodaYellow, contentColor = MidnightBg),
                modifier = Modifier.testTag("save_monthly_goal_button")
            ) {
                Text("Salvar Meta")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        }
    )
}
