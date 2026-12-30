package com.example.ui.sections

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.time.RodaTime
import com.example.data.local.RideEntity
import com.example.domain.financial.PercentageMath
import com.example.domain.financial.PeriodMetricsSummary
import com.example.domain.rides.NeighborhoodRisk
import com.example.domain.rides.SemaphoreGrade
import com.example.domain.rides.SmartRideAdvisor
import com.example.ui.components.RodaFormatters
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.CardNavyElevated
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KpiCyan
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

internal fun periodStartMillis(period: MetricsPeriod, nowMillis: Long = System.currentTimeMillis()): Long =
    when (period) {
        MetricsPeriod.DAILY -> RodaTime.startOfDayMillis(nowMillis)
        MetricsPeriod.WEEKLY -> RodaTime.rollingDaysStartMillis(7, nowMillis)
        MetricsPeriod.MONTHLY -> RodaTime.rollingDaysStartMillis(30, nowMillis)
    }

private data class XRaySlice(
    val label: String,
    val amount: Double,
    val color: Color,
    val pctOfGross: Float
)

@Composable
internal fun FinancialXRayChartCard(
    uiState: SectionsUiState,
    metrics: PeriodMetricsSummary?
) {
    val gross = (metrics?.grossRevenueBrl ?: 0.0).coerceAtLeast(0.0)
    val netProfit = metrics?.realNetProfitBrl ?: 0.0
    val totalCosts = (metrics?.estimatedCostsBrl ?: 0.0).coerceAtLeast(0.0)
    val fixedCostsRaw = (metrics?.fixedCostsAccumulatedBrl ?: 0.0).coerceAtLeast(0.0)
    val fixedCosts = if (!uiState.overlayRobotConfig.includeFixedCost) 0.0 else fixedCostsRaw
    val extraExpensesRaw = (metrics?.extraExpensesBrl ?: 0.0).coerceAtLeast(0.0)
    val overlappingSaved = (metrics?.overlappingExpensesSavedBrl ?: 0.0).coerceAtLeast(0.0)
    val extraExpenses = (extraExpensesRaw - overlappingSaved).coerceAtLeast(0.0)
    val runningCost = (totalCosts - fixedCosts - extraExpenses).coerceAtLeast(0.0)
    val totalMass = (netProfit.coerceAtLeast(0.0) + runningCost + fixedCosts + extraExpenses).coerceAtLeast(1.0)

    val slices = remember(gross, netProfit, runningCost, fixedCosts, extraExpenses, totalMass) {
        val base = if (gross > 0.0) gross else totalMass
        listOf(
            XRaySlice("Lucro Real", netProfit.coerceAtLeast(0.0), ProfitGreen, ((netProfit.coerceAtLeast(0.0) / base) * 100.0).toFloat()),
            XRaySlice("Rodagem/Comb.", runningCost, AlertAmber, ((runningCost / base) * 100.0).toFloat()),
            XRaySlice("Fixos/Veículo", fixedCosts, KpiCyan, ((fixedCosts / base) * 100.0).toFloat()),
            XRaySlice("Extras", extraExpenses, AlertRed, ((extraExpenses / base) * 100.0).toFloat())
        )
    }

    val reveal = remember(uiState.selectedPeriod, gross, totalCosts) { Animatable(0f) }
    LaunchedEffect(uiState.selectedPeriod, gross, totalCosts) {
        reveal.snapTo(0f)
        reveal.animateTo(1f, tween(850, easing = FastOutSlowInEasing))
    }

    val shimmerTransition = rememberInfiniteTransition(label = "xray_shimmer")
    val shimmerX by shimmerTransition.animateFloat(
        initialValue = -0.25f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "xray_shimmer_x"
    )
    val ptBr = Locale("pt", "BR")

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chart_financial_xray"),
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
                            .background(ProfitGreen.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountBalanceWallet,
                            contentDescription = null,
                            tint = ProfitGreen,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "RAIO-X DO FATURAMENTO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.7.sp
                            ),
                            color = TextSecondary
                        )
                        Text(
                            text = "Para onde vai cada R$ ganho no período",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
                Text(
                    text = RodaFormatters.brl(gross),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = TextPrimary
                )
            }

            if (gross <= 0.0 && totalCosts <= 0.0) {
                Text(
                    text = "Registre corridas ou despesas no período para ver a composição animada entre lucro e custos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            } else {
                // Stacked proportional bar with animated reveal + shimmer sweep
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF1A2532))
                ) {
                    val activeWidth = size.width * reveal.value
                    val gapPx = 3.dp.toPx()
                    val positiveSlices = slices.filter { it.amount > 0.0 }
                    val sumPositive = positiveSlices.sumOf { it.amount }.coerceAtLeast(1.0)
                    var cursor = 0f
                    positiveSlices.forEachIndexed { index, slice ->
                        val rawSegW = ((slice.amount / sumPositive).toFloat() * activeWidth)
                        val segW = if (index < positiveSlices.lastIndex) (rawSegW - gapPx).coerceAtLeast(4f) else (activeWidth - cursor).coerceAtLeast(4f)
                        drawRoundRect(
                            color = slice.color,
                            topLeft = Offset(cursor, 0f),
                            size = Size(segW.coerceAtMost(size.width - cursor), size.height),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                        cursor += segW + gapPx
                    }
                    // Sweeping specular light across bar
                    val beamCenter = shimmerX * size.width
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.22f), Color.Transparent),
                            startX = beamCenter - size.width * 0.18f,
                            endX = beamCenter + size.width * 0.18f
                        )
                    )
                }

                // 2x2 breakdown tiles
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    slices.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { slice ->
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    color = CardNavyElevated,
                                    border = BorderStroke(1.dp, slice.color.copy(alpha = 0.28f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(slice.color)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = slice.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = RodaFormatters.brl(slice.amount),
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.ExtraBold
                                                ),
                                                color = slice.color,
                                                maxLines = 1
                                            )
                                        }
                                        Text(
                                            text = "%.0f%%".format(ptBr, slice.pctOfGross.coerceIn(0f, 999f)),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = TextSecondary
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
}

private data class QualityTierStat(
    val label: String,
    val count: Int,
    val avgPerKm: Double,
    val color: Color
)

@Composable
internal fun OffersQualityRadarChartCard(uiState: SectionsUiState) {
    val startMs = remember(uiState.selectedPeriod) { periodStartMillis(uiState.selectedPeriod) }
    val acceptedInPeriod = remember(uiState.registeredRides, startMs) {
        uiState.registeredRides.filter { it.timestampMillis >= startMs }
    }
    val touchedInPeriod = remember(uiState.touchedRides, startMs) {
        uiState.touchedRides.filter { it.timestampMillis >= startMs }
    }
    val combinedOffers = remember(acceptedInPeriod, touchedInPeriod) {
        val byId = linkedMapOf<Long, RideEntity>()
        touchedInPeriod.forEach { byId[it.id] = it }
        acceptedInPeriod.forEach { byId[it.id] = it }
        byId.values.toList()
    }

    val baseline = remember(uiState.registeredRides, uiState.touchedRides) {
        SmartRideAdvisor.baseline(uiState.registeredRides + uiState.touchedRides)
    }
    val tiers = remember(combinedOffers, uiState.overlayRobotConfig, baseline) {
        var topCount = 0; var topGross = 0.0; var topKm = 0.0
        var goodCount = 0; var goodGross = 0.0; var goodKm = 0.0
        var medCount = 0; var medGross = 0.0; var medKm = 0.0
        var badCount = 0; var badGross = 0.0; var badKm = 0.0

        combinedOffers.forEach { ride ->
            val m = SmartRideAdvisor.metrics(ride, uiState.overlayRobotConfig, baseline)
            val includeInRate = SmartRideAdvisor.isCompleteForStats(ride)
            when (m.grade) {
                SemaphoreGrade.EXTRAORDINARIA, SemaphoreGrade.OTIMA -> {
                    topCount++
                    if (includeInRate) { topGross += ride.grossAmount; topKm += m.totalKm }
                }
                SemaphoreGrade.BOA -> {
                    goodCount++
                    if (includeInRate) { goodGross += ride.grossAmount; goodKm += m.totalKm }
                }
                SemaphoreGrade.MEDIA -> {
                    medCount++
                    if (includeInRate) { medGross += ride.grossAmount; medKm += m.totalKm }
                }
                SemaphoreGrade.RUIM, SemaphoreGrade.CATASTROFE -> {
                    badCount++
                    if (includeInRate) { badGross += ride.grossAmount; badKm += m.totalKm }
                }
            }
        }
        listOf(
            QualityTierStat("Excelente / Top", topCount, if (topKm >= 0.2) topGross / topKm else 0.0, KpiCyan),
            QualityTierStat("Boa", goodCount, if (goodKm >= 0.2) goodGross / goodKm else 0.0, ProfitGreen),
            QualityTierStat("Média", medCount, if (medKm >= 0.2) medGross / medKm else 0.0, RodaYellow),
            QualityTierStat("Ruim / Recusada", badCount, if (badKm >= 0.2) badGross / badKm else 0.0, AlertRed)
        )
    }

    val totalOffers = combinedOffers.size
    val acceptedCount = acceptedInPeriod.size
    val acceptRate = if (totalOffers > 0) (acceptedCount.toFloat() / totalOffers.toFloat()).coerceIn(0f, 1f) else 0f
    val acceptPct = PercentageMath.roundPercentInt(acceptedCount, totalOffers)
    val tierPcts = remember(tiers) { PercentageMath.largestRemainderIntPercents(tiers.map { it.count }) }

    val anim = remember(totalOffers, uiState.selectedPeriod) { Animatable(0f) }
    LaunchedEffect(totalOffers, uiState.selectedPeriod) {
        anim.snapTo(0f)
        anim.animateTo(1f, tween(780, easing = FastOutSlowInEasing))
    }
    val ptBr = Locale("pt", "BR")

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chart_offers_quality_radar"),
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
                            imageVector = Icons.Filled.Radar,
                            contentDescription = null,
                            tint = KpiCyan,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "FUNIL & QUALIDADE DAS OFERTAS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.7.sp
                            ),
                            color = TextSecondary
                        )
                        Text(
                            text = "Classificação automática do semáforo",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ProfitGreen.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, ProfitGreen.copy(alpha = 0.38f))
                ) {
                    Text(
                        text = "$acceptedCount/$totalOffers aceitas",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = ProfitGreen,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            if (totalOffers == 0) {
                Text(
                    text = "Nenhuma oferta analisada neste período ainda. Ative o robô ou registre corridas para montar o radar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            } else {
                // Robot acceptance conversion funnel bar
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Taxa de aproveitamento do robô",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(
                            text = "$acceptPct% aproveitadas",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = ProfitGreen
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF1A2532))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth((acceptRate * anim.value).coerceAtLeast(0.03f))
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.horizontalGradient(listOf(KpiCyan, ProfitGreen))
                                )
                        )
                    }
                }

                // 4 animated tier distribution rows
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    tiers.forEachIndexed { idx, tier ->
                        val ratio = (tier.count.toFloat() / totalOffers.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                        val tierPct = tierPcts.getOrElse(idx) { 0 }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(tier.color)
                                    )
                                    Text(
                                        text = tier.label,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = TextPrimary
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (tier.avgPerKm > 0.0) {
                                        Text(
                                            text = "${RodaFormatters.brl(tier.avgPerKm)}/km",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = TextMuted
                                        )
                                    }
                                    Text(
                                        text = "${tier.count} ($tierPct%)",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = tier.color
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFF1A2532))
                            ) {
                                if (tier.count > 0) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth((ratio * anim.value).coerceAtLeast(0.03f))
                                            .clip(RoundedCornerShape(50))
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(tier.color.copy(alpha = 0.72f), tier.color)
                                                )
                                            )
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

private data class NeighborhoodChartRow(
    val name: String,
    val ridesCount: Int,
    val totalBrl: Double,
    val perKmBrl: Double,
    val risk: NeighborhoodRisk
)

@Composable
internal fun NeighborhoodPerformanceChartCard(
    uiState: SectionsUiState,
    cityLabel: String
) {
    val startMs = remember(uiState.selectedPeriod) { periodStartMillis(uiState.selectedPeriod) }
    val rows = remember(uiState.registeredRides, uiState.neighborhoodRules, startMs) {
        val rulesByName = uiState.neighborhoodRules.associateBy { it.name.trim().lowercase(Locale("pt", "BR")) }
        uiState.registeredRides
            .asSequence()
            .filter { it.timestampMillis >= startMs && SmartRideAdvisor.isCompleteForStats(it) }
            .filter { it.destinationNeighborhood.isNotBlank() }
            .groupBy { it.destinationNeighborhood.trim() }
            .map { (name, list) ->
                val gross = list.sumOf { it.grossAmount }
                val km = list.sumOf { SmartRideAdvisor.totalKm(it) }.coerceAtLeast(0.1)
                val ruleRisk = rulesByName[name.lowercase(Locale("pt", "BR"))]?.riskLevel
                    ?.let { raw -> runCatching { NeighborhoodRisk.valueOf(raw) }.getOrNull() }
                    ?: list.firstNotNullOfOrNull { runCatching { NeighborhoodRisk.valueOf(it.destinationRisk) }.getOrNull() }
                    ?: NeighborhoodRisk.DESCONHECIDO
                NeighborhoodChartRow(
                    name = name,
                    ridesCount = list.size,
                    totalBrl = gross,
                    perKmBrl = gross / km,
                    risk = ruleRisk
                )
            }
            .sortedByDescending { it.perKmBrl }
            .take(5)
            .toList()
    }

    val maxPerKm = remember(rows) { (rows.maxOfOrNull { it.perKmBrl } ?: 1.0).coerceAtLeast(0.5) }
    val anim = remember(rows) { Animatable(0f) }
    LaunchedEffect(rows) {
        anim.snapTo(0f)
        anim.animateTo(1f, tween(760, easing = FastOutSlowInEasing))
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chart_neighborhood_performance"),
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
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = RodaYellow,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "RENTABILIDADE POR BAIRRO ($cityLabel)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp
                            ),
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Melhores destinos por R$/km no período",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
            }

            if (rows.isEmpty()) {
                Text(
                    text = "As corridas com bairro identificado aparecerão aqui ordenadas pelo melhor retorno por km.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEachIndexed { idx, row ->
                        val riskColor = when (row.risk) {
                            NeighborhoodRisk.BOM -> ProfitGreen
                            NeighborhoodRisk.MEDIO -> RodaYellow
                            NeighborhoodRisk.RUIM -> AlertRed
                            NeighborhoodRisk.DESCONHECIDO -> KpiCyan
                        }
                        val fillRatio = ((row.perKmBrl / maxPerKm).toFloat() * anim.value).coerceIn(0.06f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${idx + 1}.",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = if (idx == 0) RodaYellow else TextMuted
                                    )
                                    Text(
                                        text = row.name,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (row.risk == NeighborhoodRisk.RUIM) {
                                        Icon(
                                            imageVector = Icons.Filled.Shield,
                                            contentDescription = "Bairro classificado como ruim",
                                            tint = AlertRed,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = riskColor.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = if (row.risk == NeighborhoodRisk.DESCONHECIDO) "${row.ridesCount}x" else row.risk.label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = riskColor,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${RodaFormatters.brl(row.perKmBrl)}/km",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = riskColor
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Text(
                                        text = RodaFormatters.brl(row.totalBrl),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily
                                        ),
                                        color = TextMuted
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFF1A2532))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(fillRatio)
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(riskColor.copy(alpha = 0.65f), riskColor)
                                            )
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
