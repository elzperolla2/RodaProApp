package com.example.ui.sections

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.time.RodaTime
import com.example.data.local.ExpenseCategory
import com.example.data.local.RidePlatform
import com.example.domain.financial.FinancialEngine
import com.example.domain.financial.PercentageMath
import com.example.domain.financial.PeriodMetricsSummary
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.PlatformCatalog
import com.example.domain.rides.SmartRideAdvisor
import com.example.ui.components.PlatformLogoAvatar
import com.example.ui.components.RodaFormatters
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.CardNavyElevated
import com.example.ui.theme.EmeraldCardStart
import com.example.ui.theme.GoldCardStart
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

private enum class MetricsViewTab(val label: String, val subtitle: String) {
    VISAO_GERAL("Visão Geral", "Resumo executivo e evolução"),
    GRAFICOS("Gráficos", "Gráficos avançados e animados"),
    EFICIENCIA("Eficiência", "Tempo, km e heatmap de ganhos"),
    PLATAFORMAS("Apps & Zonas", "Desempenho por plataforma e bairro"),
    CUSTOS("Custos", "Rentabilidade e ponto de equilíbrio")
}

@Composable
internal fun MetricsRedesignContent(
    uiState: SectionsUiState,
    onSelectPeriod: (MetricsPeriod) -> Unit,
    onToggleRealMode: (Boolean) -> Unit = {},
    onEditGoal: () -> Unit,
    onOpenFinanceCalendar: (() -> Unit)?,
    onOpenJourneyClick: (() -> Unit)? = null
) {
    var activeTab by rememberSaveable { mutableStateOf(MetricsViewTab.VISAO_GERAL) }
    val metrics = uiState.periodMetrics
    val driverFirstName = uiState.driver?.fullName?.substringBefore(" ") ?: "Motorista"
    val cityLabel = uiState.driver?.city?.takeIf { it.isNotBlank() } ?: uiState.radarState.activeCity

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
            .testTag("metrics_screen"),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (activeTab) {
                            MetricsViewTab.VISAO_GERAL -> "Métricas"
                            MetricsViewTab.GRAFICOS -> "Gráficos de Métricas"
                            MetricsViewTab.EFICIENCIA -> "Eficiência Operacional"
                            MetricsViewTab.PLATAFORMAS -> "Plataformas & Zonas"
                            MetricsViewTab.CUSTOS -> "Custos & Rentabilidade"
                        },
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 24.sp
                        ),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$driverFirstName • ${activeTab.subtitle}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1
                    )
                }
                if (onOpenFinanceCalendar != null) {
                    IconButton(onClick = onOpenFinanceCalendar) {
                        Icon(
                            imageVector = Icons.Filled.CalendarMonth,
                            contentDescription = "Abrir calendário financeiro",
                            tint = RodaYellow
                        )
                    }
                }
            }
        }

        // Period selector pills (Hoje | Últimos 7 Dias | 30 Dias)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(50),
                color = CardNavy,
                border = BorderStroke(1.dp, BorderNavy)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MetricsPeriod.entries.forEach { period ->
                        val selected = uiState.selectedPeriod == period
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (selected) {
                                        Brush.horizontalGradient(listOf(Color(0xFFF3CE5E), Color(0xFFDDA92C)))
                                    } else {
                                        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                    }
                                )
                                .clickable { onSelectPeriod(period) }
                                .testTag("metrics_period_${period.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when (period) {
                                    MetricsPeriod.DAILY -> "Hoje"
                                    MetricsPeriod.WEEKLY -> "Últimos 7 Dias"
                                    MetricsPeriod.MONTHLY -> "30 Dias"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    fontSize = 11.5.sp
                                ),
                                color = if (selected) MidnightBg else TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Sub-view chips (Visão Geral | Gráficos | Eficiência | Apps & Zonas | Custos)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricsViewTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    val isChartsTab = tab == MetricsViewTab.GRAFICOS
                    val activeTint = if (isChartsTab) RodaYellow else ProfitGreen
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) activeTint.copy(alpha = 0.16f) else CardNavy,
                        border = BorderStroke(
                            1.dp,
                            if (selected) activeTint.copy(alpha = 0.65f) else BorderNavy
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { activeTab = tab }
                            .testTag("metrics_subtab_${tab.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isChartsTab) {
                                Icon(
                                    imageVector = Icons.Filled.BarChart,
                                    contentDescription = null,
                                    tint = if (selected) RodaYellow else TextSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                                ),
                                color = if (selected) activeTint else TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Active Tab Body
        item {
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "metrics_tab_content"
            ) { tab ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (tab) {
                        MetricsViewTab.VISAO_GERAL -> OverviewMetricsSection(
                            uiState = uiState,
                            metrics = metrics,
                            onEditGoal = onEditGoal
                        )
                        MetricsViewTab.GRAFICOS -> MetricsChartsTabContent(
                            uiState = uiState,
                            metrics = metrics,
                            cityLabel = cityLabel,
                            onToggleRealMode = onToggleRealMode,
                            onOpenJourneyClick = onOpenJourneyClick
                        )
                        MetricsViewTab.EFICIENCIA -> EfficiencyMetricsSection(
                            uiState = uiState,
                            metrics = metrics
                        )
                        MetricsViewTab.PLATAFORMAS -> PlatformsAndZonesSection(
                            uiState = uiState,
                            metrics = metrics,
                            cityLabel = cityLabel
                        )
                        MetricsViewTab.CUSTOS -> CostsAndProfitabilitySection(
                            uiState = uiState,
                            metrics = metrics
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewMetricsSection(
    uiState: SectionsUiState,
    metrics: PeriodMetricsSummary?,
    onEditGoal: () -> Unit
) {
    val netProfit = metrics?.realNetProfitBrl ?: 0.0
    val gross = metrics?.grossRevenueBrl ?: 0.0
    val costs = metrics?.estimatedCostsBrl ?: 0.0
    val margin = metrics?.profitMarginPercent ?: 0.0
    val deltaPct = uiState.comparisonDeltaPct
    val perKm = metrics?.earningsPerKmBrl ?: 0.0
    val perHour = metrics?.earningsPerHourBrl ?: 0.0
    val totalKm = metrics?.totalDistanceKm ?: 0.0
    val emptyKm = metrics?.emptyKm ?: 0.0
    val paidKm = (totalKm - emptyKm).coerceAtLeast(0.0)
    val totalMin = metrics?.totalMinutes ?: 0
    val vehicleName = uiState.vehicleProfile?.vehicleModel?.takeIf { it.isNotBlank() } ?: "Veículo"
    val costPerKm = if (totalKm > 0.1) costs / totalKm else savedVehicleCostSummary(uiState.vehicleProfile, uiState.overlayRobotConfig).totalPerKm
    val ptBr = Locale("pt", "BR")

    // Hero Net Profit Card
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, ProfitGreen.copy(alpha = 0.42f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(EmeraldCardStart, CardNavy)))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "LUCRO LÍQUIDO REAL",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                ),
                color = TextMuted
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = RodaFormatters.brl(netProfit),
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 32.sp
                    ),
                    color = if (netProfit >= 0.0) ProfitGreen else AlertRed,
                    maxLines = 1
                )
                if (deltaPct != null) {
                    val positive = deltaPct >= 0.0
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = (if (positive) ProfitGreen else AlertRed).copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, (if (positive) ProfitGreen else AlertRed).copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                contentDescription = null,
                                tint = if (positive) ProfitGreen else AlertRed,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "${if (positive) "+" else ""}%.1f%%".format(ptBr, deltaPct),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (positive) ProfitGreen else AlertRed
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF0E1820),
                border = BorderStroke(1.dp, BorderNavy.copy(alpha = 0.8f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    HeroSubStat("Faturamento Bruto", RodaFormatters.brl(gross), TextPrimary)
                    HeroSubStat(
                        "Custos $vehicleName",
                        "${RodaFormatters.brl(costs)} (${RodaFormatters.brl(costPerKm)}/km)",
                        TextSecondary
                    )
                    HeroSubStat(
                        "Margem",
                        "%.1f%%".format(ptBr, margin),
                        if (margin >= 50.0) ProfitGreen else RodaYellow
                    )
                }
            }
        }
    }

    // Evolution Grouped Bar Chart
    val bars = uiState.dailyChartBars
    val dailyGoal = uiState.overlayRobotConfig.dailyGoalBrl.coerceAtLeast(50.0)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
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
                Text(
                    text = "EVOLUÇÃO DOS GANHOS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp
                    ),
                    color = TextSecondary
                )
                Text(
                    text = "--- Meta ${RodaFormatters.brl(dailyGoal)}/dia",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }

            if (bars.isEmpty()) {
                Text(
                    text = "Registre corridas para visualizar a evolução diária.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                ) {
                    val maxVal = maxOf(
                        dailyGoal * 1.15,
                        bars.maxOf { maxOf(it.netEarningsBrl, it.netEarningsBrl - it.estimatedCostBrl) }
                    ).coerceAtLeast(100.0)

                    val goalY = size.height - ((dailyGoal / maxVal).toFloat() * size.height * 0.88f)
                    drawLine(
                        color = RodaYellow.copy(alpha = 0.45f),
                        start = Offset(0f, goalY),
                        end = Offset(size.width, goalY),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                    )

                    val slotW = size.width / bars.size
                    bars.forEachIndexed { idx, bar ->
                        val grossH = ((bar.netEarningsBrl / maxVal).toFloat() * size.height * 0.88f).coerceAtLeast(4f)
                        val profitVal = (bar.netEarningsBrl - bar.estimatedCostBrl).coerceAtLeast(0.0)
                        val profitH = ((profitVal / maxVal).toFloat() * size.height * 0.88f).coerceAtLeast(4f)
                        val cx = idx * slotW + slotW / 2f
                        val barW = (slotW * 0.28f).coerceAtMost(20.dp.toPx())

                        // Lucro emerald bar
                        drawRoundRect(
                            color = ProfitGreen,
                            topLeft = Offset(cx - barW - 2.dp.toPx(), size.height - profitH),
                            size = Size(barW, profitH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                        // Bruto gold bar
                        drawRoundRect(
                            color = RodaYellow,
                            topLeft = Offset(cx + 2.dp.toPx(), size.height - grossH),
                            size = Size(barW, grossH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    bars.forEach { bar ->
                        Text(
                            text = bar.dayLabel.take(3),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(ProfitGreen, "Lucro Líquido")
                Spacer(modifier = Modifier.width(14.dp))
                LegendDot(RodaYellow, "Faturamento Bruto")
            }
        }
    }

    // 2x2 KPI Grid
    Text(
        text = "INDICADORES PRINCIPAIS",
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.7.sp
        ),
        color = TextMuted
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MetricsKpiBox(
            label = "Média por KM",
            value = "${RodaFormatters.brl(perKm)} / km",
            note = if (perKm >= uiState.overlayRobotConfig.targetPerKmBrl) "Excelente" else "Abaixo da meta",
            color = KpiCyan,
            modifier = Modifier.weight(1f)
        )
        MetricsKpiBox(
            label = "Ganho por Hora Ativo",
            value = "${RodaFormatters.brl(perHour)} / h",
            note = "${metrics?.ridesCount ?: 0} corridas",
            color = RodaYellow,
            modifier = Modifier.weight(1f)
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MetricsKpiBox(
            label = "Distância Total",
            value = "%.0f km".format(ptBr, totalKm),
            note = "%.0f pagos • %.0f vazios".format(ptBr, paidKm, emptyKm),
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        MetricsKpiBox(
            label = "Tempo em Corrida",
            value = "${totalMin / 60}h ${totalMin % 60}m",
            note = "somado no período",
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
    }

    // Weekly / Period Goal Card (no 7-day cap on MONTHLY)
    val periodGoalTarget = when (uiState.selectedPeriod) {
        MetricsPeriod.DAILY -> dailyGoal
        MetricsPeriod.WEEKLY -> dailyGoal * 7.0
        MetricsPeriod.MONTHLY -> uiState.overlayRobotConfig.monthlyGoalBrl.takeIf { it > 0.0 }
            ?: (dailyGoal * uiState.overlayRobotConfig.plannedWorkDaysPerMonth.coerceIn(1, 31))
    }.coerceAtLeast(100.0)
    val goalRatio = (netProfit / periodGoalTarget).toFloat().coerceIn(0f, 1f)
    val animGoal by animateFloatAsState(
        targetValue = goalRatio,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "metrics_goal_progress"
    )
    val goalPct = PercentageMath.roundPercentInt(netProfit, periodGoalTarget).coerceAtLeast(0)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onEditGoal),
        shape = RoundedCornerShape(18.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(GoldCardStart, CardNavy)))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(18.dp))
                    Text(
                        text = "META DO PERÍODO ($goalPct%)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = RodaYellow
                    )
                }
                Text(
                    text = "$goalPct%",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = RodaYellow
                )
            }
            Text(
                text = "${RodaFormatters.brl(netProfit)} de ${RodaFormatters.brl(periodGoalTarget)}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF1F2B38))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(animGoal.coerceAtLeast(0.02f))
                        .clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(Color(0xFFF3CE5E), Color(0xFFD9A300))))
                )
            }
            Text(
                text = if (netProfit < periodGoalTarget) {
                    "Faltam ${RodaFormatters.brl(periodGoalTarget - netProfit)} • Toque para ajustar"
                } else "Meta batida! Excelente ritmo.",
                style = MaterialTheme.typography.labelSmall,
                color = if (netProfit < periodGoalTarget) TextSecondary else ProfitGreen
            )
        }
    }
}

@Composable
private fun EfficiencyMetricsSection(
    uiState: SectionsUiState,
    metrics: PeriodMetricsSummary?
) {
    val totalKm = (metrics?.totalDistanceKm ?: 0.0).coerceAtLeast(0.0)
    val emptyKm = (metrics?.emptyKm ?: 0.0).coerceIn(0.0, totalKm)
    val paidKm = (totalKm - emptyKm).coerceAtLeast(0.0)
    val paidPct = if (totalKm > 0.1) ((paidKm / totalKm) * 100.0).toFloat() else 0f
    val emptyPct = if (totalKm > 0.1) (100f - paidPct).coerceAtLeast(0f) else 0f
    val ptBr = Locale("pt", "BR")

    // Donut Card
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, BorderNavy)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "EFICIÊNCIA DE QUILOMETRAGEM (KM RODADOS)",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                color = TextSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Box(modifier = Modifier.size(108.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 14.dp.toPx()
                        val inset = strokePx / 2f
                        val s = Size(size.width - strokePx, size.height - strokePx)
                        drawArc(
                            color = Color(0xFF283747),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = s,
                            style = Stroke(strokePx, cap = StrokeCap.Butt)
                        )
                        drawArc(
                            color = ProfitGreen,
                            startAngle = -90f,
                            sweepAngle = 360f * (paidPct / 100f),
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = s,
                            style = Stroke(strokePx, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "%.1f%%".format(ptBr, paidPct),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = ProfitGreen
                        )
                        Text(
                            text = if (paidPct >= 75f) "Eficiente" else "Atenção",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = TextMuted
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        LegendDot(ProfitGreen, "Com Passageiro")
                        Text(
                            text = "%.0f km (%.0f%%)".format(ptBr, paidKm, paidPct),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = TextPrimary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        LegendDot(AlertRed, "Deslocamento Vazio")
                        Text(
                            text = "%.0f km (%.0f%%)".format(ptBr, emptyKm, emptyPct),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }

    // Heatmap de horários (REGISTRADA no período, lucro líquido ponderado R$/h via RodaTime)
    val startMs = remember(uiState.selectedPeriod) { periodStartMillis(uiState.selectedPeriod) }
    val finEngine = remember { FinancialEngine() }
    val costPerKm = remember(uiState.vehicleIndicators, uiState.overlayRobotConfig) {
        finEngine.resolveCostPerKm(uiState.vehicleIndicators, uiState.overlayRobotConfig)
    }
    val matrix = remember(uiState.registeredRides, startMs, costPerKm) {
        val profitSums = Array(7) { DoubleArray(8) }
        val hourSums = Array(7) { DoubleArray(8) }
        uiState.registeredRides
            .asSequence()
            .filter { it.timestampMillis >= startMs && SmartRideAdvisor.isCompleteForStats(it) && it.durationMinutes > 0 }
            .forEach { r ->
                val dow = RodaTime.dayOfWeekMondayZero(r.timestampMillis)
                val hrBucket = ((RodaTime.hourOfDay(r.timestampMillis) - 6).coerceIn(0, 15)) / 2
                val km = SmartRideAdvisor.totalKm(r)
                val netProfitRide = r.netPlatformAmount - (costPerKm * km)
                profitSums[dow][hrBucket] += netProfitRide
                hourSums[dow][hrBucket] += r.durationMinutes / 60.0
            }
        Array(7) { d ->
            FloatArray(8) { h ->
                if (hourSums[d][h] > 0.0) (profitSums[d][h] / hourSums[d][h]).toFloat() else 0f
            }
        }
    }
    val dayLabels = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")
    val hourLabels = listOf("06h", "08h", "10h", "12h", "14h", "16h", "18h", "20h")
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, BorderNavy)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "HEATMAP DE HORÁRIOS MAIS LUCRATIVOS (R$/h)",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                color = TextSecondary
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Spacer(modifier = Modifier.width(34.dp))
                hourLabels.forEach { h ->
                    Text(
                        text = h,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = TextMuted,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            dayLabels.forEachIndexed { r, dLabel ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = dLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextMuted,
                        modifier = Modifier.width(30.dp)
                    )
                    for (c in 0 until 8) {
                        val valHr = matrix[r][c]
                        val cellColor = when {
                            valHr >= 70f -> ProfitGreen
                            valHr >= 45f -> RodaYellow
                            valHr > 0f -> Color(0xFF335246)
                            else -> Color(0xFF1B2632)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(18.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(cellColor)
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendDot(ProfitGreen, "R$ 70+/h (TOP)")
                LegendDot(RodaYellow, "R$ 45-70/h (BOA)")
                LegendDot(Color(0xFF1B2632), "Sem dados")
            }
        }
    }

    // Robot Acceptance Funnel (escopo do período selecionado, soma exata 100%)
    val acceptedInPeriod = remember(uiState.registeredRides, startMs) {
        uiState.registeredRides.filter { it.timestampMillis >= startMs }
    }
    val touchedInPeriod = remember(uiState.touchedRides, startMs) {
        uiState.touchedRides.filter { it.timestampMillis >= startMs }
    }
    val acceptedCount = acceptedInPeriod.size
    val totalOffers = (touchedInPeriod.size + acceptedCount).coerceAtLeast(acceptedCount)
    val refusedCount = (totalOffers - acceptedCount).coerceAtLeast(0)
    val accRatio = if (totalOffers > 0) acceptedCount.toFloat() / totalOffers else 0f
    val funnelPcts = PercentageMath.largestRemainderIntPercents(listOf(acceptedCount, refusedCount))
    val acceptedPct = funnelPcts.getOrElse(0) { 0 }
    val refusedPct = funnelPcts.getOrElse(1) { 0 }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, BorderNavy)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.SmartToy, contentDescription = null, tint = KpiCyan, modifier = Modifier.size(17.dp))
                Text(
                    text = "FUNIL DE ACEITAÇÃO DO ROBÔ",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                    color = TextSecondary
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF1E293B))
            ) {
                if (accRatio > 0f) {
                    Box(Modifier.fillMaxHeight().weight(accRatio.coerceAtLeast(0.02f)).background(ProfitGreen))
                }
                val rejRatio = (1f - accRatio).coerceAtLeast(0f)
                if (rejRatio > 0f) {
                    Box(Modifier.fillMaxHeight().weight(rejRatio.coerceAtLeast(0.02f)).background(AlertRed))
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                HeroSubStat("Ofertas", "$totalOffers", TextPrimary)
                HeroSubStat("Aceitas", "$acceptedCount ($acceptedPct%)", ProfitGreen)
                HeroSubStat("Recusadas", "$refusedCount ($refusedPct%)", AlertRed)
            }
        }
    }
}

@Composable
private fun PlatformsAndZonesSection(
    uiState: SectionsUiState,
    metrics: PeriodMetricsSummary?,
    cityLabel: String
) {
    val breakdowns = metrics?.platformBreakdowns.orEmpty()
    val ptBr = Locale("pt", "BR")

    // Ranking de Plataformas with official Google Play logos
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, BorderNavy)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "RANKING DE PLATAFORMAS (LUCRO LÍQUIDO)",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                color = TextSecondary
            )
            if (breakdowns.isEmpty()) {
                Text(
                    text = "Nenhuma corrida registrada neste período.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            } else {
                breakdowns.sortedByDescending { it.realNetProfitBrl }.forEachIndexed { idx, item ->
                    val platEnum = runCatching { RidePlatform.valueOf(item.platformKey) }.getOrNull()
                        ?: PlatformCatalog.inferPlatform(item.platformKey, null, item.displayName)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "#${idx + 1}",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = if (idx == 0) ProfitGreen else TextMuted,
                            modifier = Modifier.width(26.dp)
                        )
                        PlatformLogoAvatar(
                            platform = platEnum,
                            platformName = item.displayName,
                            size = 38.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.displayName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            Text(
                                text = "${item.ridesCount} corridas • %.0f%% do lucro".format(ptBr, item.sharePercent),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        Text(
                            text = RodaFormatters.brl(item.realNetProfitBrl),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = if (item.realNetProfitBrl >= 0.0) ProfitGreen else AlertRed
                        )
                    }
                    if (idx < breakdowns.lastIndex) {
                        HorizontalDivider(color = BorderNavy.copy(alpha = 0.55f))
                    }
                }
            }
        }
    }

    // Top Bairros / Zonas (filtrados pelo período selecionado)
    val startMs = remember(uiState.selectedPeriod) { periodStartMillis(uiState.selectedPeriod) }
    val neighborhoodStats = remember(uiState.registeredRides, uiState.neighborhoodRules, startMs) {
        uiState.registeredRides
            .filter { it.timestampMillis >= startMs && it.destinationNeighborhood.isNotBlank() && SmartRideAdvisor.isCompleteForStats(it) }
            .groupBy { it.destinationNeighborhood.trim() }
            .map { (name, list) ->
                val total = list.sumOf { it.grossAmount }
                val km = list.sumOf { SmartRideAdvisor.totalKm(it) }.coerceAtLeast(0.1)
                Triple(name, list.size, total to (total / km))
            }
            .sortedByDescending { it.third.first }
            .take(5)
    }
    val riskRules = uiState.neighborhoodRules.filter { it.riskLevel == NeighborhoodRisk.RUIM.name }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, BorderNavy)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "TOP BAIRROS & ZONAS ($cityLabel)",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                color = TextSecondary
            )
            if (neighborhoodStats.isEmpty() && riskRules.isEmpty()) {
                Text(
                    text = "Classifique bairros nas corridas ou em Ajustes → Zonas & Bairros.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            } else {
                neighborhoodStats.forEachIndexed { idx, (name, count, pair) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${idx + 1}. $name",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            Text(
                                text = "$count corridas • ${RodaFormatters.brl(pair.second)}/km",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        Text(
                            text = RodaFormatters.brl(pair.first),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = ProfitGreen
                        )
                    }
                }
                riskRules.take(3).forEach { rule ->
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
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = AlertRed, modifier = Modifier.size(15.dp))
                            Text(
                                text = "${rule.name} (Zona Vermelha)",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = AlertRed
                            )
                        }
                        Text("BLOQ.", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold), color = AlertRed)
                    }
                }
            }
        }
    }
}

@Composable
private fun CostsAndProfitabilitySection(
    uiState: SectionsUiState,
    metrics: PeriodMetricsSummary?
) {
    val totalCosts = (metrics?.estimatedCostsBrl ?: 0.0).coerceAtLeast(0.0)
    val totalKm = (metrics?.totalDistanceKm ?: 0.0).coerceAtLeast(0.0)
    val avgCostPerKm = if (totalKm > 0.1) totalCosts / totalKm else savedVehicleCostSummary(uiState.vehicleProfile, uiState.overlayRobotConfig).totalPerKm
    val startMs = remember(uiState.selectedPeriod) { periodStartMillis(uiState.selectedPeriod) }
    val periodExpenses = remember(uiState.expenses, startMs) {
        uiState.expenses.filter { it.timestampMillis >= startMs }
    }
    val periodFuelings = remember(uiState.fuelings, startMs) {
        uiState.fuelings.filter { it.timestampMillis >= startMs }
    }
    val expensesByCategory = remember(periodExpenses) {
        ExpenseCategory.entries.associateWith { cat ->
            periodExpenses.filter { it.category == cat.name }.sumOf { it.amountBrl }
        }
    }
    val fuelTotal = periodFuelings.sumOf { it.totalPaid }
    val ptBr = Locale("pt", "BR")

    // Cost Hero Card
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(GoldCardStart, CardNavy)))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "CUSTO OPERACIONAL TOTAL",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp),
                color = TextMuted
            )
            Text(
                text = RodaFormatters.brl(totalCosts),
                style = MaterialTheme.typography.displayMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 30.sp
                ),
                color = RodaYellow
            )
            Text(
                text = "Custo médio real: ${RodaFormatters.brl(avgCostPerKm)}/km",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }

    // Expense Breakdown Card
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, BorderNavy)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "DETALHAMENTO DE DESPESAS",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                color = TextSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.LocalGasStation, contentDescription = null, tint = AlertAmber, modifier = Modifier.size(18.dp))
                    Text("Combustível / Energia", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                }
                Text(
                    RodaFormatters.brl(fuelTotal),
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
            }
            expensesByCategory.filterValues { it > 0.0 }.forEach { (cat, amount) ->
                HorizontalDivider(color = BorderNavy.copy(alpha = 0.5f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(cat.displayName, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Text(
                        RodaFormatters.brl(amount),
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = TextPrimary
                    )
                }
            }
        }
    }

    // Vehicle Wear / Maintenance Projection
    val maintItems = uiState.maintenanceSummary.evaluatedItems.take(4)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, BorderNavy)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.Build, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(17.dp))
                Text(
                    text = "PROJEÇÃO DE DESGASTE DO VEÍCULO",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                    color = TextSecondary
                )
            }
            if (maintItems.isEmpty()) {
                Text(
                    text = "Adicione itens em Manutenção para acompanhar trocas de óleo, pneus e revisões.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            } else {
                maintItems.forEach { st ->
                    val frac = (1.0 - (st.kmRemaining / st.item.intervalKm.coerceAtLeast(1.0))).toFloat().coerceIn(0f, 1f)
                    val color = when {
                        st.kmRemaining <= 0.0 -> AlertRed
                        frac >= 0.8f -> AlertAmber
                        else -> ProfitGreen
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(st.item.title, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = TextPrimary)
                            Text(
                                if (st.kmRemaining > 0) "em %.0f km".format(ptBr, st.kmRemaining) else "VENCIDO",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = color
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFF1F2B38))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(frac.coerceAtLeast(0.03f))
                                    .clip(RoundedCornerShape(50))
                                    .background(color)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroSubStat(label: String, value: String, valueColor: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TextMuted)
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp
            ),
            color = valueColor,
            maxLines = 1
        )
    }
}

@Composable
private fun MetricsKpiBox(
    label: String,
    value: String,
    note: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, BorderNavy)
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp
                ),
                color = color,
                maxLines = 1
            )
            Text(note, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp), color = TextSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(modifier = Modifier.size(8.dp).background(color, CircleShape))
        Text(text, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}
