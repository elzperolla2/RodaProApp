package com.example.ui.sections

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.RidePlatform
import com.example.data.local.VehiclePropulsionType
import com.example.domain.financial.HeatmapMetricMode
import com.example.domain.financial.HeatmapPeriodFilter
import com.example.ui.components.AiDriverInsightsCard
import com.example.ui.components.AnimatedHourlyEarningsCurveCard
import com.example.ui.components.AnimatedWeeklyBarsCard
import com.example.ui.components.EditMonthlyAndDailyGoalDialog
import com.example.ui.components.GoalProgressDashboardCard
import com.example.ui.components.InteractiveDriverThermometerCard
import com.example.ui.components.RodaFormatters
import com.example.ui.components.RodaNorteCard
import com.example.ui.components.StatusPill
import com.example.ui.components.platformBadgeColor
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.CardNavyElevated
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private enum class MetricsMainSubTab(val label: String) {
    GERAL("Geral"),
    CALENDARIO("Agenda"),
    MAPA_CALOR("Mapa"),
    ANALISES("Análises")
}

@Composable
fun MetricsScreen(
    uiState: SectionsUiState,
    onSelectPeriod: (MetricsPeriod) -> Unit,
    onToggleRealMode: (Boolean) -> Unit,
    onUpdateDailyGoal: (Double) -> Unit,
    onUpdateMonthlyGoalConfig: (Double, Int, Boolean) -> Unit = { _, _, _ -> },
    onSelectCalendarDay: (Int) -> Unit = {},
    onPreviousCalendarMonth: () -> Unit = {},
    onNextCalendarMonth: () -> Unit = {},
    onPreviousCalendarDay: () -> Unit = {},
    onNextCalendarDay: () -> Unit = {},
    onSelectYesterday: () -> Unit = {},
    onSelectToday: () -> Unit = {},
    onSelectHeatmapPeriod: (HeatmapPeriodFilter) -> Unit = {},
    onSelectHeatmapMetricMode: (HeatmapMetricMode) -> Unit = {},
    onGenerateAiInsights: () -> Unit = {},
    onDiscoverMapsHotspots: () -> Unit = {},
    onOpenFinanceCalendar: (() -> Unit)? = null,
    onOpenJourneyClick: (() -> Unit)? = null,
    onCorrectJourneyOdometer: (Long, Double, Double) -> Unit = { _, _, _ -> }
) {
    val metrics = uiState.periodMetrics
    val config = uiState.overlayRobotConfig
    val monthly = uiState.monthlyAnalytics
    val isEv = uiState.vehicleIndicators.propulsionType == VehiclePropulsionType.ELECTRIC
    var showEditGoalDialog by remember { mutableStateOf(false) }
    var selectedMainTab by rememberSaveable { mutableStateOf(MetricsMainSubTab.GERAL) }

    val activeTotalBrl = if (uiState.showRealMetricsMode) {
        metrics?.realNetProfitBrl ?: 0.0
    } else {
        metrics?.netRideEarningsBrl ?: 0.0
    }
    val activePerKm = if (uiState.showRealMetricsMode) {
        val dist = metrics?.totalDistanceKm ?: 0.0
        if (dist > 0.0) (metrics?.realNetProfitBrl ?: 0.0) / dist else null
    } else {
        metrics?.earningsPerKmBrl
    }
    val activePerHour = if (uiState.showRealMetricsMode) {
        val mins = metrics?.totalMinutes ?: 0
        if (mins > 0) (metrics?.realNetProfitBrl ?: 0.0) / (mins / 60.0) else null
    } else {
        metrics?.earningsPerHourBrl
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
            .testTag("metrics_screen"),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Cabeçalho limpo com alternância BRUTO/REAL integrada
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Métricas",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                        StatusPill(
                            text = if (uiState.hasOpenJourney) "dia aberto" else "fechado",
                            dotColor = if (uiState.hasOpenJourney) ProfitGreen else TextMuted,
                            containerColor = if (uiState.hasOpenJourney) ProfitGreenContainer else CardNavy,
                            textColor = if (uiState.hasOpenJourney) ProfitGreen else TextSecondary
                        )
                    }
                    Text(
                        text = RodaFormatters.dateOnly(System.currentTimeMillis()),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CardNavy,
                    border = BorderStroke(1.dp, BorderNavy)
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        SegmentedToggleChip(
                            text = "BRUTO",
                            selected = !uiState.showRealMetricsMode,
                            onClick = { onToggleRealMode(false) },
                            tag = "metrics_toggle_bruto"
                        )
                        SegmentedToggleChip(
                            text = "REAL",
                            selected = uiState.showRealMetricsMode,
                            onClick = { onToggleRealMode(true) },
                            tag = "metrics_toggle_real"
                        )
                    }
                }
            }
        }

        // Navegação limpa em 3 sub-abas (Visão Geral | Calendário | Análises)
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CardNavy,
                border = BorderStroke(1.dp, BorderNavy)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MetricsMainSubTab.entries.forEach { tab ->
                        val selected = selectedMainTab == tab
                        val tabColor by animateColorAsState(
                            targetValue = if (selected) RodaYellow else Color.Transparent,
                            animationSpec = tween(150),
                            label = "metrics_tab_bg_${tab.name}"
                        )
                        val tabLabelColor by animateColorAsState(
                            targetValue = if (selected) MidnightBg else TextSecondary,
                            animationSpec = tween(150),
                            label = "metrics_tab_label_${tab.name}"
                        )
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedMainTab = tab }
                                .testTag("metrics_subtab_${tab.name.lowercase()}"),
                            shape = RoundedCornerShape(10.dp),
                            color = tabColor
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .height(40.dp)
                                    .padding(horizontal = 4.dp)
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                                    ),
                                    color = tabLabelColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "metrics_animated_subtab_container") {
            AnimatedContent(
                targetState = selectedMainTab,
                transitionSpec = {
                    val forward = targetState.ordinal >= initialState.ordinal
                    (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { if (forward) it / 8 else -it / 8 } +
                        fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { if (forward) -it / 10 else it / 10 } +
                            fadeOut(tween(170)))
                },
                label = "metrics_subtab_transition"
            ) { activeTab ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (activeTab) {
                        MetricsMainSubTab.GERAL -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MetricsPeriod.entries.forEach { period ->
                                    val selected = uiState.selectedPeriod == period
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSelectPeriod(period) },
                                        label = { Text(period.label, maxLines = 1) },
                                        modifier = Modifier.testTag("metrics_period_${period.name.lowercase()}"),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = RodaPurple,
                                            selectedLabelColor = TextPrimary,
                                            containerColor = CardNavy,
                                            labelColor = TextSecondary
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = selected,
                                            borderColor = BorderNavy,
                                            selectedBorderColor = RodaPurple
                                        )
                                    )
                                }
                            }

                            InteractiveDriverThermometerCard(
                                metrics = metrics,
                                vehicleIndicators = uiState.vehicleIndicators,
                                targetPerKm = config.targetPerKmBrl,
                                dailyGoalBrl = monthly?.adjustedDailyGoalTodayBrl ?: config.dailyGoalBrl,
                                hasOpenJourney = uiState.hasOpenJourney,
                                isRealMode = uiState.showRealMetricsMode,
                                onOpenJourneyClick = onOpenJourneyClick
                            )

                            RodaNorteCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = CircleShape,
                                            color = RodaYellow.copy(alpha = 0.16f),
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Filled.Payments, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(20.dp))
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = if (uiState.showRealMetricsMode) "LUCRO REAL (${uiState.selectedPeriod.label.uppercase()})" else "TOTAL BRUTO (${uiState.selectedPeriod.label.uppercase()})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextMuted
                                            )
                                            Text(
                                                text = RodaFormatters.brl(activeTotalBrl),
                                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                color = if (activeTotalBrl >= 0.0) TextPrimary else AlertRed
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Margem", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                        Text(
                                            text = metrics?.profitMarginPercent?.let { RodaFormatters.percent(it) } ?: "--",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if ((metrics?.profitMarginPercent ?: 0.0) >= 0.0) ProfitGreen else AlertRed
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))
                                HorizontalDivider(color = BorderNavy)
                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    CleanInlineStat(
                                        title = "Corridas",
                                        value = "${metrics?.ridesCount ?: 0}",
                                        accent = TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    CleanInlineStat(
                                        title = "Por hora",
                                        value = activePerHour?.let { RodaFormatters.brl(it) } ?: "--",
                                        accent = ProfitGreen,
                                        modifier = Modifier.weight(1f)
                                    )
                                    CleanInlineStat(
                                        title = if (isEv) "Eficiência" else "Consumo",
                                        value = metrics?.averageConsumptionKmPerL?.let {
                                            RodaFormatters.energyEfficiency(it, isEv)
                                        } ?: "--",
                                        accent = RodaYellow,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            if (monthly != null) {
                                GoalProgressDashboardCard(
                                    analytics = monthly,
                                    isRealMode = uiState.showRealMetricsMode,
                                    defaultExpandedDetails = false,
                                    onEditGoalClick = { showEditGoalDialog = true }
                                )
                            }

                            AnimatedHourlyEarningsCurveCard(
                                points = uiState.hourlyEarningsPoints
                            )

                            AnimatedWeeklyBarsCard(
                                bars = uiState.dailyChartBars,
                                comparisonDeltaPct = uiState.comparisonDeltaPct,
                                periodLabel = uiState.selectedPeriod.label
                            )
                        }

                        MetricsMainSubTab.CALENDARIO -> {
                            if (onOpenFinanceCalendar != null) {
                                OutlinedButton(
                                    onClick = onOpenFinanceCalendar,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("metrics_open_dedicated_calendar_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.6f))
                                ) {
                                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Abrir aba completa Financeiro", color = RodaYellow)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = RodaYellow, modifier = Modifier.size(16.dp))
                                }
                            }
                            val report = uiState.calendarReport
                            if (report != null) {
                                PerformanceCalendarSection(
                                    report = report,
                                    selectedDayOfMonth = uiState.selectedCalendarDay,
                                    monthOffset = uiState.calendarMonthOffset,
                                    isRealMode = uiState.showRealMetricsMode,
                                    onSelectDay = onSelectCalendarDay,
                                    onPreviousMonth = onPreviousCalendarMonth,
                                    onNextMonth = onNextCalendarMonth,
                                    onPreviousDay = onPreviousCalendarDay,
                                    onNextDay = onNextCalendarDay,
                                    onSelectYesterday = onSelectYesterday,
                                    onSelectToday = onSelectToday,
                                    onCorrectJourneyOdometer = onCorrectJourneyOdometer
                                )
                            } else {
                                RodaNorteCard(modifier = Modifier.testTag("metrics_calendar_section")) {
                                    Text(
                                        text = "Carregando calendário de desempenho...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextMuted
                                    )
                                }
                            }
                        }

                        MetricsMainSubTab.MAPA_CALOR -> {
                            val heatmap = uiState.heatmapReport
                            if (heatmap != null) {
                                val cityLabel = uiState.radarState.activeCity.ifBlank {
                                    uiState.driver?.city?.takeIf { it.isNotBlank() } ?: "Ji-Paraná - RO"
                                }
                                DriverHeatmapAnalyticsContent(
                                    report = heatmap,
                                    onSelectPeriod = onSelectHeatmapPeriod,
                                    onSelectMetricMode = onSelectHeatmapMetricMode,
                                    aiState = uiState.aiAnalyticsState,
                                    onGenerateAiInsights = onGenerateAiInsights,
                                    driverCityLabel = cityLabel,
                                    mapsHotspotsState = uiState.mapsHotspotsState,
                                    onDiscoverMapsHotspots = onDiscoverMapsHotspots
                                )
                            } else {
                                RodaNorteCard {
                                    Text(
                                        text = "Carregando mapa de calor e estatísticas do motorista...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextMuted
                                    )
                                }
                            }
                        }

                        MetricsMainSubTab.ANALISES -> {
                            AiDriverInsightsCard(
                                aiState = uiState.aiAnalyticsState,
                                onGenerateInsights = onGenerateAiInsights
                            )

                            RodaNorteCard(modifier = Modifier.testTag("metrics_details_hub_card")) {
                                Text(
                                    "Gráfico Diário (Últimos 7 dias)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                Text(
                                    "Rendimento líquido (amarelo) vs custos estimados (roxo)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                                Spacer(modifier = Modifier.height(12.dp))

                                if (uiState.dailyChartBars.isEmpty()) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(Icons.Filled.BarChart, contentDescription = null, tint = TextMuted, modifier = Modifier.size(28.dp))
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            "Sem dados de corridas registradas para plotar o gráfico.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted
                                        )
                                    }
                                } else {
                                    DailyBarsChart(bars = uiState.dailyChartBars)
                                }

                                Spacer(modifier = Modifier.height(12.dp))
                                HorizontalDivider(color = BorderNavy)
                                Spacer(modifier = Modifier.height(10.dp))

                                val delta = uiState.comparisonDeltaPct
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null, tint = RodaPurple, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (delta == null) {
                                            "Sem histórico anterior suficiente para comparativo percentual."
                                        } else {
                                            val sign = if (delta >= 0.0) "+" else ""
                                            "$sign${RodaFormatters.percent(delta)} vs período anterior (${uiState.selectedPeriod.label})"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = when {
                                            delta == null -> TextMuted
                                            delta >= 0.0 -> ProfitGreen
                                            else -> AlertAmber
                                        }
                                    )
                                }
                            }

                            RodaNorteCard {
                                PlatformsComparisonContent(metrics = metrics, isRealMode = uiState.showRealMetricsMode)
                            }

                            RodaNorteCard {
                                FixedCostsAndEmptyKmContent(metrics = metrics)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditGoalDialog) {
        EditMonthlyAndDailyGoalDialog(
            currentMonthlyGoal = config.monthlyGoalBrl,
            currentPlannedWorkDays = config.plannedWorkDaysPerMonth,
            currentCarryoverEnabled = config.enableGoalCarryover,
            onConfirm = { monthlyGoal, plannedDays, carryover ->
                showEditGoalDialog = false
                onUpdateMonthlyGoalConfig(monthlyGoal, plannedDays, carryover)
            },
            onDismiss = { showEditGoalDialog = false }
        )
    }
}

@Composable
private fun CleanInlineStat(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.Start) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = accent,
            maxLines = 1
        )
    }
}



@Composable
private fun FixedCostsAndEmptyKmContent(metrics: com.example.domain.financial.PeriodMetricsSummary?) {
    val pct = metrics?.fixedCostsCoveragePercent
    val fixedAccum = metrics?.fixedCostsAccumulatedBrl ?: 0.0
    val earned = metrics?.netRideEarningsBrl ?: 0.0
    val surplusOrNeeded = earned - fixedAccum

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("COBERTURA DE CUSTOS FIXOS", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Text("Seguro, financiamento e custos diários", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Text(
                text = pct?.let { "${"%.0f".format(it)}%" } ?: "--",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = if ((pct ?: 0.0) >= 100.0) ProfitGreen else RodaYellow
            )
        }

        val animatedFill by animateFloatAsState(
            targetValue = ((pct ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f),
            label = "fixed_coverage_bar"
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(BorderNavy)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedFill)
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if ((pct ?: 0.0) >= 100.0) ProfitGreen else RodaYellow)
            )
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CardNavyElevated,
            border = BorderStroke(1.dp, BorderNavy)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.LocalGasStation,
                    contentDescription = null,
                    tint = if (surplusOrNeeded >= 0.0) ProfitGreen else AlertRed,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = when {
                            fixedAccum <= 0.0 -> "Sem custos fixos configurados"
                            surplusOrNeeded >= 0.0 -> "Fixos cobertos!"
                            else -> "Faltam para cobrir fixos"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Text(
                        text = when {
                            fixedAccum <= 0.0 -> "Configure em Config. → Custo do Veículo"
                            surplusOrNeeded >= 0.0 -> RodaFormatters.brl(fixedAccum)
                            else -> RodaFormatters.brl(-surplusOrNeeded)
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MidnightBg,
            border = BorderStroke(1.dp, BorderNavy)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Route, contentDescription = null, tint = ProfitGreen, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Km vazio (sem passageiro)", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Text(
                    text = if ((metrics?.journeyDistanceKm ?: 0.0) > 0.0) {
                        RodaFormatters.km(metrics?.emptyKm ?: 0.0)
                    } else {
                        "—"
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = RodaYellow
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MidnightBg,
            border = BorderStroke(1.dp, BorderNavy)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = AlertRed, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Gastos extras (café, pneus, manut.)", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Text(
                    text = RodaFormatters.brl(metrics?.extraExpensesBrl ?: 0.0),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if ((metrics?.extraExpensesBrl ?: 0.0) > 0.0) AlertRed else TextSecondary
                )
            }
        }

        val proj = metrics?.projectedMonthFixedCoveragePercent
        if (proj != null) {
            Text(
                text = "Projeção mensal de cobertura de fixos: ${"%.0f".format(proj)}%",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun PlatformsComparisonContent(
    metrics: com.example.domain.financial.PeriodMetricsSummary?,
    isRealMode: Boolean
) {
    val breakdowns = metrics?.platformBreakdowns.orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("PLATAFORMAS", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Text(
                text = if (isRealMode) "VISÃO REAL" else "VISÃO BRUTA",
                style = MaterialTheme.typography.labelSmall,
                color = RodaPurple
            )
        }

        if (breakdowns.isEmpty()) {
            Text(
                "Compare as plataformas cadastradas no painel assim que corridas forem registradas.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
            ) {
                breakdowns.forEach { item ->
                    val plat = runCatching { RidePlatform.valueOf(item.platformKey) }.getOrDefault(RidePlatform.OUTRA)
                    val weight = (item.sharePercent / 100.0).toFloat().coerceAtLeast(0.05f)
                    Box(
                        modifier = Modifier
                            .weight(weight)
                            .height(10.dp)
                            .background(platformBadgeColor(plat))
                    )
                }
            }

            breakdowns.forEachIndexed { idx, item ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MidnightBg,
                    border = BorderStroke(1.dp, BorderNavy),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    item.displayName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                                if (idx == 0) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(shape = RoundedCornerShape(6.dp), color = RodaYellow) {
                                        Text(
                                            "TOP",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MidnightBg,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                "${item.ridesCount} corridas • ${"%.0f".format(item.sharePercent)}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = RodaFormatters.brl(item.netEarningsBrl),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = RodaPurple
                            )
                            Text(
                                text = "real ${RodaFormatters.brl(item.realNetProfitBrl)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (item.realNetProfitBrl >= 0.0) ProfitGreen else AlertRed
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentedToggleChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (selected) RodaPurple else Color.Transparent,
        modifier = Modifier
            .testTag(tag)
            .clickable { onClick() }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (selected) TextPrimary else TextMuted,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun DailyBarsChart(bars: List<DailyChartBar>) {
    val maxVal = bars.maxOfOrNull { maxOf(it.netEarningsBrl, it.estimatedCostBrl) }?.coerceAtLeast(1.0) ?: 1.0
    Column {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            val groupWidth = size.width / bars.size.coerceAtLeast(1)
            val barWidth = (groupWidth * 0.28f).coerceAtLeast(8.dp.toPx())
            val spacing = 4.dp.toPx()

            bars.forEachIndexed { index, bar ->
                val centerX = groupWidth * index + groupWidth / 2f
                val earnHeight = ((bar.netEarningsBrl / maxVal) * (size.height - 12.dp.toPx())).toFloat()
                val costHeight = ((bar.estimatedCostBrl / maxVal) * (size.height - 12.dp.toPx())).toFloat()

                drawRoundRect(
                    color = RodaYellow,
                    topLeft = Offset(centerX - barWidth - spacing / 2f, size.height - earnHeight),
                    size = Size(barWidth, earnHeight.coerceAtLeast(2f)),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawRoundRect(
                    color = RodaPurple,
                    topLeft = Offset(centerX + spacing / 2f, size.height - costHeight),
                    size = Size(barWidth, costHeight.coerceAtLeast(2f)),
                    cornerRadius = CornerRadius(6f, 6f)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            bars.forEach { bar ->
                Text(
                    text = bar.dayLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
        }
    }
}
